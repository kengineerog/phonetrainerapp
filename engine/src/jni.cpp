// JNI bridge for IMA Trainer: model session, streaming binary training loop,
// checkpointing, generation, hardware probing and scheduler control.
#include "ima/model.hpp"
#include "ima/platform.hpp"
#include "ima/gpu.hpp"
#include "ima/optimizer.hpp"
#include <jni.h>
#include <algorithm>
#include <atomic>
#include <chrono>
#include <condition_variable>
#include <cstdio>
#include <cstring>
#include <fcntl.h>
#include <memory>
#include <mutex>
#include <sstream>
#include <string>
#include <thread>
#include <unistd.h>
#include <vector>

using namespace ima;

namespace {

std::string jstr(JNIEnv* env, jstring s) {
    if (!s) return std::string();
    const char* c = env->GetStringUTFChars(s, nullptr);
    std::string out(c ? c : "");
    if (c) env->ReleaseStringUTFChars(s, c);
    return out;
}

jstring toJstr(JNIEnv* env, const std::string& s) {
    return env->NewStringUTF(s.c_str());
}

// Minimal JSON helpers for flat config objects.
bool jsonFindKey(const std::string& json, const std::string& key, size_t& valPos) {
    std::string pat = "\"" + key + "\"";
    size_t p = json.find(pat);
    if (p == std::string::npos) return false;
    p = json.find(':', p + pat.size());
    if (p == std::string::npos) return false;
    p++;
    while (p < json.size() && (json[p] == ' ' || json[p] == '\t' || json[p] == '\n')) p++;
    valPos = p;
    return true;
}

bool jsonBool(const std::string& json, const std::string& key, bool def) {
    size_t p;
    if (!jsonFindKey(json, key, p)) return def;
    if (json.compare(p, 4, "true") == 0) return true;
    if (json.compare(p, 5, "false") == 0) return false;
    return def;
}

int jsonInt(const std::string& json, const std::string& key, int def) {
    size_t p;
    if (!jsonFindKey(json, key, p)) return def;
    return std::atoi(json.c_str() + p);
}

float jsonFloat(const std::string& json, const std::string& key, float def) {
    size_t p;
    if (!jsonFindKey(json, key, p)) return def;
    return static_cast<float>(std::atof(json.c_str() + p));
}

std::string jsonStr(const std::string& json, const std::string& key, const std::string& def) {
    size_t p;
    if (!jsonFindKey(json, key, p)) return def;
    if (p >= json.size() || json[p] != '"') return def;
    size_t e = json.find('"', p + 1);
    if (e == std::string::npos) return def;
    return json.substr(p + 1, e - p - 1);
}

struct Session {
    std::unique_ptr<Model> model;
    mutable std::mutex mu;
    std::condition_variable cv;
    std::atomic<bool> pauseReq{false};
    std::atomic<bool> stopReq{false};
    std::string state = "idle";
    std::string error;
    std::string lastCheckpoint;
    int checkpointCount = 0;
    long chunksDone = 0, chunksTarget = 0;
    long tokensThisRun = 0;
    double lossEma = -1.0, lossNextEma = -1.0, lossMtpEma = -1.0, lossHaltEma = -1.0;
    double lossPonderEma = -1.0, lossScopeEma = -1.0, lossBoundaryEma = -1.0;
    double avgCycles = 0.0, top1Acc = 0.0, mtpTop1Acc = 0.0, scopeAcc = 0.0, boundaryAcc = 0.0;
    double engramHitRate = 0.0, engramConfidence = 0.0, flipRate = 0.0;
    double tokensPerSec = 0.0;
    int depthHist[5] = {0, 0, 0, 0, 0};
    int scopeHist[5] = {0, 0, 0, 0, 0};
    long totalDepth[5] = {0, 0, 0, 0, 0};
    double sessionMs = 0.0;
    long totalChunksRun = 0;
    long totalTokensRun = 0;
    Scheduler scheduler;
    Telemetry telemetry;
    int excludedOverride = -1;
    int pinOk = -1;
    std::string lastGenerate = "{}";
    std::string evalResult = "{}";
    std::vector<double> lossSeries;
    std::vector<double> lossNextSeries;
    bool seriesResetPending = true;

    Session() : model(new Model(0x494D4131ULL)) {
        ModelConfig cfg = model->config();
        cfg.optimizer = OptimizerKind::Diode;
        cfg.adaptiveDepth = true;
        cfg.maxCycles = kMaxCycles;
        model->setConfig(cfg);
        sessionMs = 0.0;
    }
};

void resetStats(Session& s) {
    s.chunksDone = 0;
    s.tokensThisRun = 0;
    s.lossEma = s.lossNextEma = s.lossMtpEma = s.lossHaltEma = -1.0;
    s.lossPonderEma = s.lossScopeEma = s.lossBoundaryEma = -1.0;
    s.avgCycles = s.top1Acc = s.mtpTop1Acc = s.scopeAcc = s.boundaryAcc = 0.0;
    s.engramHitRate = s.engramConfidence = s.flipRate = 0.0;
    s.tokensPerSec = 0.0;
    for (int i = 0; i < 5; ++i) { s.depthHist[i] = 0; s.scopeHist[i] = 0; }
}

std::string modelConfigJson(const ModelConfig& c) {
    std::ostringstream os;
    os << "{\"optimizer\":\"" << optimizerName(c.optimizer) << "\",\"engramEnabled\":" << (c.engramEnabled ? "true" : "false")
       << ",\"engramNgramEnabled\":" << (c.engramNgramEnabled ? "true" : "false")
       << ",\"engramAssocEnabled\":" << (c.engramAssocEnabled ? "true" : "false")
       << ",\"recurrentEnabled\":" << (c.recurrentEnabled ? "true" : "false")
       << ",\"adaptiveDepth\":" << (c.adaptiveDepth ? "true" : "false")
       << ",\"fixedCycles\":" << c.fixedCycles << ",\"maxCycles\":" << c.maxCycles
       << ",\"mtpEnabled\":" << (c.mtpEnabled ? "true" : "false")
       << ",\"aclEnabled\":" << (c.aclEnabled ? "true" : "false")
       << ",\"binaryKvCache\":" << (c.binaryKvCache ? "true" : "false")
       << ",\"vocabMaskHi\":" << c.vocabMaskHi << ",\"flipScale\":" << c.flipScale << "}";
    return os.str();
}

std::string statusJson(const Session& s) {
    std::lock_guard<std::mutex> lk(s.mu);
    std::ostringstream os;
    const Model& m = *s.model;
    auto ema = [](double v) { return v < 0 ? -1.0 : v; };
    os << "{\"state\":\"" << s.state << "\",\"paused\":" << (s.pauseReq.load() ? "true" : "false")
       << ",\"error\":\"" << jsonEscape(s.error) << "\""
       << ",\"chunksDone\":" << s.chunksDone << ",\"chunksTarget\":" << s.chunksTarget
       << ",\"tokensThisRun\":" << s.tokensThisRun
       << ",\"tokensPerSec\":" << s.tokensPerSec
       << ",\"loss\":" << ema(s.lossEma) << ",\"lossNext\":" << ema(s.lossNextEma)
       << ",\"lossMtp\":" << ema(s.lossMtpEma) << ",\"lossHalt\":" << ema(s.lossHaltEma)
       << ",\"lossPonder\":" << ema(s.lossPonderEma) << ",\"lossScope\":" << ema(s.lossScopeEma)
       << ",\"lossBoundary\":" << ema(s.lossBoundaryEma)
       << ",\"avgCycles\":" << s.avgCycles << ",\"top1Acc\":" << s.top1Acc
       << ",\"mtpTop1Acc\":" << s.mtpTop1Acc << ",\"scopeAcc\":" << s.scopeAcc
       << ",\"boundaryAcc\":" << s.boundaryAcc << ",\"engramHitRate\":" << s.engramHitRate
       << ",\"engramConfidence\":" << s.engramConfidence << ",\"flipRate\":" << s.flipRate
       << ",\"sessionMs\":" << s.sessionMs << ",\"chunksTotal\":" << s.totalChunksRun
       << ",\"tokensTotal\":" << s.totalTokensRun
       << ",\"modelProcessedTokens\":" << m.processedTokens() << ",\"modelSteps\":" << m.stepCount()
       << ",\"flipsTotal\":" << m.flipsTotal()
       << ",\"depthHist\":[";
    for (int i = 0; i < 5; ++i) { if (i) os << ","; os << s.depthHist[i]; }
    os << "],\"scopeHist\":[";
    for (int i = 0; i < 5; ++i) { if (i) os << ","; os << s.scopeHist[i]; }
    os << "],\"lossSeries\":[";
    for (size_t i = 0; i < s.lossSeries.size(); ++i) { if (i) os << ","; os << s.lossSeries[i]; }
    os << "],\"lossNextSeries\":[";
    for (size_t i = 0; i < s.lossNextSeries.size(); ++i) { if (i) os << ","; os << s.lossNextSeries[i]; }
    os << "]";
    os << ",\"lastCheckpoint\":\"" << jsonEscape(s.lastCheckpoint) << "\",\"checkpointCount\":" << s.checkpointCount
       << ",\"schedulerProfile\":\"" << s.scheduler.profileId() << "\",\"pinOk\":" << s.pinOk
       << ",\"ramBytes\":" << m.stateRamBytes() << ",\"kvBytes\":" << m.kvBytes()
       << ",\"paramBytes\":" << m.paramBytes() << ",\"optimizerBytes\":" << m.optimizerBytes()
       << ",\"steps\":" << m.stepCount()
       << ",\"config\":" << modelConfigJson(m.config()) << "}";
    return os.str();
}

void applyConfig(Model& m, const std::string& json) {
    ModelConfig cfg = m.config();
    std::string opt = jsonStr(json, "optimizer", optimizerName(cfg.optimizer));
    cfg.optimizer = optimizerFromString(opt);
    cfg.engramEnabled = jsonBool(json, "engramEnabled", cfg.engramEnabled);
    cfg.engramNgramEnabled = jsonBool(json, "engramNgramEnabled", cfg.engramNgramEnabled);
    cfg.engramAssocEnabled = jsonBool(json, "engramAssocEnabled", cfg.engramAssocEnabled);
    cfg.recurrentEnabled = jsonBool(json, "recurrentEnabled", cfg.recurrentEnabled);
    cfg.adaptiveDepth = jsonBool(json, "adaptiveDepth", cfg.adaptiveDepth);
    cfg.fixedCycles = jsonInt(json, "fixedCycles", cfg.fixedCycles);
    cfg.maxCycles = jsonInt(json, "maxCycles", cfg.maxCycles);
    cfg.mtpEnabled = jsonBool(json, "mtpEnabled", cfg.mtpEnabled);
    cfg.aclEnabled = jsonBool(json, "aclEnabled", cfg.aclEnabled);
    cfg.binaryKvCache = jsonBool(json, "binaryKvCache", cfg.binaryKvCache);
    // Loss vocabulary mask: absent in the JSON means off (full 256,000 ids). The automatic
    // prototype sends its vocabulary size and experiment 13 sends the stream's observed id
    // range + 1 at run time (v1.24.0); the Training tab and experiments 1-12 do not send it.
    cfg.vocabMaskHi = jsonInt(json, "vocabMaskHi", 0);
    // Learning-rate multiplier (v1.23.0): absent means 1.0 (the original per-tensor flip bases).
    cfg.flipScale = jsonFloat(json, "flipScale", 1.0f);
    cfg.alpha = jsonFloat(json, "alpha", cfg.alpha);
    cfg.beta = jsonFloat(json, "beta", cfg.beta);
    cfg.gamma = jsonFloat(json, "gamma", cfg.gamma);
    cfg.delta = jsonFloat(json, "delta", cfg.delta);
    cfg.epsilon = jsonFloat(json, "epsilon", cfg.epsilon);
    if (!cfg.engramEnabled) { cfg.engramNgramEnabled = false; cfg.engramAssocEnabled = false; }
    m.setConfig(cfg);
}

// Token stream reader for little-endian int32 token files.
class TokenReader {
public:
    explicit TokenReader(int fd) : fd_(fd) {}
    ~TokenReader() { if (fd_ >= 0) ::close(fd_); }
    // Fills buf until at least need tokens are present or EOF. Returns false on EOF with no new data.
    bool fill(std::vector<int>& buf, size_t need) {
        while (buf.size() < need && !eof_) {
            uint8_t tmp[16384];
            ssize_t n = ::read(fd_, tmp, sizeof(tmp));
            if (n <= 0) { eof_ = true; break; }
            const size_t count = static_cast<size_t>(n);
            size_t off = 0;
            // Finish a token split across the previous read before taking new tokens.
            if (!rem_.empty()) {
                size_t take = std::min<size_t>(4 - rem_.size(), count);
                rem_.insert(rem_.end(), tmp, tmp + take);
                off = take;
                if (rem_.size() == 4) {
                    int32_t v;
                    std::memcpy(&v, rem_.data(), 4);
                    buf.push_back(v);
                    rem_.clear();
                }
            }
            const size_t full = (count - off) / 4;
            for (size_t i = 0; i < full; ++i) {
                int32_t v;
                std::memcpy(&v, tmp + off + i * 4, 4);
                buf.push_back(v);
            }
            // Keep remainder bytes (rare partial token across reads).
            const size_t used = off + full * 4;
            if (used < count) rem_.insert(rem_.end(), tmp + used, tmp + count);
        }
        return !buf.empty();
    }
    bool eof() const { return eof_; }
    std::vector<uint8_t> rem_;

private:
    int fd_;
    bool eof_ = false;
};

constexpr int kEos = 2;
constexpr int kCodeStart = 7;
constexpr int kCodeEnd = 8;

// Derives cursor hints from the token stream: completion scope from the
// distance to the next document/sentence boundary (EOS), boundary label when
// the next token ends a sentence or code block, and the domain from <code> tags.
void buildHints(const std::vector<int>& buf, int chunkStart, int chunkLen, int domainStart,
                std::vector<CursorHints>& hints, int& domainEnd) {
    hints.assign(static_cast<size_t>(chunkLen), CursorHints{});
    int dom = domainStart;
    for (int i = 0; i < chunkLen; ++i) {
        int pos = chunkStart + i;
        CursorHints h;
        h.domain = dom;
        int next = (pos + 1 < static_cast<int>(buf.size())) ? buf[static_cast<size_t>(pos + 1)] : -1;
        if (next == kEos) {
            h.scopeLabel = ScopeSentence;
            h.boundaryLabel = BoundSentence;
        } else if (next == kCodeEnd) {
            h.scopeLabel = ScopeBlock;
            h.boundaryLabel = BoundBlock;
        } else {
            h.boundaryLabel = 0; // no boundary
            int dist = 64;
            for (int d = 1; d <= 64 && pos + 1 + d < static_cast<int>(buf.size()); ++d) {
                if (buf[static_cast<size_t>(pos + 1 + d)] == kEos) { dist = d + 1; break; }
            }
            if (dist <= 2) h.scopeLabel = ScopeWord;
            else if (dist <= 4) h.scopeLabel = ScopePhrase;
            else if (dist <= 16) h.scopeLabel = ScopeSentence;
            else if (dist <= 48) h.scopeLabel = ScopeParagraph;
            else h.scopeLabel = ScopeBlock;
            if (dist == 1) h.scopeLabel = ScopeWord;
        }
        if (buf[static_cast<size_t>(pos)] == kCodeStart) dom = 1;
        if (buf[static_cast<size_t>(pos)] == kEos) dom = 0;
        hints[static_cast<size_t>(i)] = h;
    }
    // Advance domain for tokens consumed after this chunk's last input token.
    int last = chunkStart + chunkLen - 1;
    if (last >= 0 && last < static_cast<int>(buf.size())) {
        int t = buf[static_cast<size_t>(last)];
        if (t == kCodeStart) dom = 1;
        if (t == kEos) dom = 0;
    }
    domainEnd = dom;
}

void pinTrainingThread(Session& s) {
    const auto& prof = s.scheduler.current();
    std::vector<int> cpus = prof.tokenizerPrimary;
    if (cpus.empty()) cpus = s.scheduler.topology.primaryWorkers;
    s.pinOk = pinCurrentThread(cpus) ? 1 : 0;
}

} // namespace

extern "C" {

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_specJson(JNIEnv* env, jobject) {
    return toJstr(env, ModelSpec::get().report.toJson());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_hardwareJson(JNIEnv* env, jobject) {
    CpuTopology t = discoverTopology();
    GpuProbeResult g = probeGpu();
    Telemetry tel;
    SystemTelemetry s1 = tel.sample();
    std::this_thread::sleep_for(std::chrono::milliseconds(150));
    SystemTelemetry s2 = tel.sample();
    std::ostringstream os;
    os << "{\"cpu\":" << t.toJson() << ",\"gpu\":" << g.toJson() << ",\"telemetry\":" << s2.toJson()
       << ",\"cpuCores\":" << t.possibleCpus << ",\"cpuOnline\":" << t.onlineCpus << "}";
    (void)s1;
    return toJstr(env, os.str());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_telemetryJson(JNIEnv* env, jobject) {
    Telemetry tel;
    tel.sample();
    std::this_thread::sleep_for(std::chrono::milliseconds(120));
    return toJstr(env, tel.sample().toJson());
}

JNIEXPORT jlong JNICALL Java_com_iqmax_ima_Native_create(JNIEnv*, jobject) {
    try {
        Session* s = new Session();
        return reinterpret_cast<jlong>(s);
    } catch (...) {
        return 0;
    }
}

JNIEXPORT void JNICALL Java_com_iqmax_ima_Native_destroy(JNIEnv*, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return;
    s->stopReq = true;
    s->cv.notify_all();
    delete s;
}

JNIEXPORT jboolean JNICALL Java_com_iqmax_ima_Native_setConfig(JNIEnv* env, jobject, jlong ptr, jstring json) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return JNI_FALSE;
    std::string j = jstr(env, json);
    std::lock_guard<std::mutex> lk(s->mu);
    try {
        applyConfig(*s->model, j);
        return JNI_TRUE;
    } catch (...) {
        return JNI_FALSE;
    }
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_configJson(JNIEnv* env, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{}");
    std::lock_guard<std::mutex> lk(s->mu);
    return toJstr(env, modelConfigJson(s->model->config()));
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_saveCheckpoint(JNIEnv* env, jobject, jlong ptr,
                                                                   jstring dir, jstring name) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{\"ok\":false,\"error\":\"no session\"}");
    std::string d = jstr(env, dir), n = jstr(env, name);
    std::string err;
    bool ok;
    {
        std::lock_guard<std::mutex> lk(s->mu);
        ok = s->model->saveCheckpoint(d, n, &err);
        if (ok) {
            s->lastCheckpoint = d + "/" + n;
            s->checkpointCount++;
        }
    }
    std::ostringstream os;
    os << "{\"ok\":" << (ok ? "true" : "false") << ",\"error\":\"" << jsonEscape(err)
       << "\",\"dir\":\"" << jsonEscape(d) << "\",\"name\":\"" << jsonEscape(n) << "\"}";
    return toJstr(env, os.str());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_loadCheckpoint(JNIEnv* env, jobject, jlong ptr,
                                                                   jstring dir) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{\"ok\":false,\"error\":\"no session\"}");
    std::string d = jstr(env, dir);
    std::string err;
    bool ok;
    {
        std::lock_guard<std::mutex> lk(s->mu);
        ok = s->model->loadCheckpoint(d, &err);
    }
    std::ostringstream os;
    os << "{\"ok\":" << (ok ? "true" : "false") << ",\"error\":\"" << jsonEscape(err)
       << "\",\"metrics\":" << (ok ? s->model->metricsJson() : std::string("{}")) << "}";
    return toJstr(env, os.str());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_trainSession(JNIEnv* env, jobject, jlong ptr, jint fd,
                                                                    jint maxChunks, jint chunkTokens,
                                                                    jint checkpointEveryChunks, jstring ckptDir,
                                                                    jstring name) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{\"state\":\"error\",\"error\":\"no session\"}");
    std::string dir = jstr(env, ckptDir), tag = jstr(env, name);
    const int chunk = std::max(8, std::min(chunkTokens, 512));
    auto t0 = std::chrono::steady_clock::now();
    {
        std::lock_guard<std::mutex> lk(s->mu);
        resetStats(*s);
        s->lossSeries.clear();
        s->lossNextSeries.clear();
        s->seriesResetPending = false;
        s->state = "running";
        s->error.clear();
        s->chunksTarget = maxChunks > 0 ? maxChunks : 0;
    }
    s->pauseReq = false;
    s->stopReq = false;
    pinTrainingThread(*s);
    try {
        s->model->resetSequence();
        TokenReader reader(fd);
        std::vector<int> buf;
        size_t offset = 0;
        int domain = 0;
        const size_t lookahead = 64;
        long chunks = 0;
        while (maxChunks < 0 || chunks < maxChunks) {
            // Pause handling.
            if (s->pauseReq.load()) {
                {
                    std::lock_guard<std::mutex> lk(s->mu);
                    s->state = "paused";
                }
                std::unique_lock<std::mutex> lk(s->mu);
                s->cv.wait(lk, [&] { return !s->pauseReq.load() || s->stopReq.load(); });
                if (s->stopReq.load()) break;
                s->state = "running";
            }
            if (s->stopReq.load()) break;
            if (!reader.fill(buf, offset + static_cast<size_t>(chunk) + 2 + lookahead)) break;
            if (buf.size() < offset + 2) break;
            size_t avail = buf.size() - offset;
            size_t len = std::min<size_t>(static_cast<size_t>(chunk) + 1, avail);
            if (len < 2) break;
            std::vector<int> toks(buf.begin() + static_cast<ptrdiff_t>(offset),
                                  buf.begin() + static_cast<ptrdiff_t>(offset + len));
            // Truncate at EOS so a chunk never trains across independent documents.
            for (size_t i = 0; i + 1 < toks.size(); ++i) {
                if (toks[i] == kEos) {
                    toks.resize(i + 2);
                    break;
                }
            }
            if (toks.size() < 2) { offset += len; continue; }
            std::vector<CursorHints> hints;
            int domEnd = domain;
            buildHints(buf, static_cast<int>(offset), static_cast<int>(toks.size()),
                       domain, hints, domEnd);
            domain = domEnd;
            ChunkAggregate a = s->model->runChunk(toks, hints, true, false);
            offset += toks.size() - 1;
            if (offset > 4096) {
                buf.erase(buf.begin(), buf.begin() + static_cast<ptrdiff_t>(offset));
                offset = 0;
            }
            chunks++;
            if (a.tokens > 0) {
                std::lock_guard<std::mutex> lk(s->mu);
                auto upd = [](double& ema, double v) { ema = ema < 0 ? v : 0.9 * ema + 0.1 * v; };
                upd(s->lossEma, a.loss);
                upd(s->lossNextEma, a.lossNext);
                upd(s->lossMtpEma, a.lossMtp);
                upd(s->lossHaltEma, a.lossHalt);
                upd(s->lossPonderEma, a.lossPonder);
                upd(s->lossScopeEma, a.lossScope);
                upd(s->lossBoundaryEma, a.lossBoundary);
                double w = static_cast<double>(a.tokens);
                double oldT = static_cast<double>(s->tokensThisRun);
                auto blend = [&](double& dst, double v) { dst = (dst * oldT + v * w) / (oldT + w); };
                blend(s->avgCycles, a.avgCycles);
                blend(s->top1Acc, a.top1Acc);
                blend(s->mtpTop1Acc, a.mtpTop1Acc);
                blend(s->scopeAcc, a.scopeAcc);
                blend(s->boundaryAcc, a.boundaryAcc);
                blend(s->engramHitRate, a.engramHitRate);
                blend(s->engramConfidence, a.engramConfidence);
                s->flipRate = a.flipRate;
                s->lossSeries.push_back(a.loss);
                s->lossNextSeries.push_back(a.lossNext);
                if (s->lossSeries.size() > 256) {
                    s->lossSeries.erase(s->lossSeries.begin());
                    s->lossNextSeries.erase(s->lossNextSeries.begin());
                }
                s->tokensThisRun += a.tokens;
                s->chunksDone = chunks;
                for (int i = 0; i < 5; ++i) {
                    s->depthHist[i] += a.depthHist[i];
                    s->scopeHist[i] += a.scopeHist[i];
                }
                s->totalChunksRun++;
                s->totalTokensRun += a.tokens;
                double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
                s->sessionMs = ms;
                s->tokensPerSec = ms > 0 ? s->tokensThisRun / (ms / 1000.0) : 0.0;
            }
            if (checkpointEveryChunks > 0 && (chunks % checkpointEveryChunks) == 0 && !dir.empty()) {
                std::string err;
                bool ok;
                {
                    std::lock_guard<std::mutex> lk(s->mu);
                    ok = s->model->saveCheckpoint(dir, tag, &err);
                    if (ok) {
                        s->lastCheckpoint = dir + "/" + tag;
                        s->checkpointCount++;
                    } else {
                        s->error = "checkpoint failed: " + err;
                    }
                }
            }
        }
        // Final checkpoint on normal exit or stop (never for an empty/never-run session).
        std::string err;
        bool ok = true;
        if (!dir.empty() && chunks > 0) {
            std::lock_guard<std::mutex> lk(s->mu);
            ok = s->model->saveCheckpoint(dir, tag, &err);
            if (ok) {
                s->lastCheckpoint = dir + "/" + tag;
                s->checkpointCount++;
            }
        }
        {
            std::lock_guard<std::mutex> lk(s->mu);
            s->state = s->stopReq.load() ? "stopped" : "done";
            if (!ok) s->error = "final checkpoint failed: " + err;
            s->sessionMs = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
        }
    } catch (const std::exception& e) {
        std::lock_guard<std::mutex> lk(s->mu);
        s->state = "error";
        s->error = e.what();
    } catch (...) {
        std::lock_guard<std::mutex> lk(s->mu);
        s->state = "error";
        s->error = "native training exception";
    }
    return toJstr(env, statusJson(*s));
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_evaluateFile(JNIEnv* env, jobject, jlong ptr, jint fd,
                                                                 jint maxChunks, jint chunkTokens) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{\"ok\":false}");
    const int chunk = std::max(8, std::min(chunkTokens, 256));
    TokenReader reader(fd);
    std::vector<int> buf;
    size_t offset = 0;
    int domain = 0, chunks = 0;
    double sum = 0.0;
    long nt = 0;
    while (maxChunks <= 0 || chunks < maxChunks) {
        if (!reader.fill(buf, offset + static_cast<size_t>(chunk) + 66)) break;
        if (buf.size() < offset + 2) break;
        size_t len = std::min<size_t>(static_cast<size_t>(chunk) + 1, buf.size() - offset);
        std::vector<int> toks(buf.begin() + static_cast<ptrdiff_t>(offset), buf.begin() + static_cast<ptrdiff_t>(offset + len));
        std::vector<CursorHints> hints;
        int domEnd = domain;
        buildHints(buf, static_cast<int>(offset), static_cast<int>(toks.size()), domain, hints, domEnd);
        domain = domEnd;
        double nll;
        {
            std::lock_guard<std::mutex> lk(s->mu);
            nll = s->model->evaluateChunk(toks, hints);
        }
        sum += nll * static_cast<double>(toks.size() - 1);
        nt += static_cast<long>(toks.size() - 1);
        offset += toks.size() - 1;
        if (offset > 4096) { buf.erase(buf.begin(), buf.begin() + static_cast<ptrdiff_t>(offset)); offset = 0; }
        chunks++;
    }
    int maskHi = 0;
    {
        std::lock_guard<std::mutex> lk(s->mu);
        maskHi = s->model->config().vocabMaskHi;
    }
    std::ostringstream os;
    os << "{\"ok\":true,\"nll\":" << (nt ? sum / static_cast<double>(nt) : 0.0) << ",\"tokens\":" << nt
       << ",\"chunks\":" << chunks << ",\"vocabMaskHi\":" << maskHi << "}";
    {
        std::lock_guard<std::mutex> lk(s->mu);
        s->evalResult = os.str();
    }
    return toJstr(env, os.str());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_generate(JNIEnv* env, jobject, jlong ptr, jintArray prompt_,
                                                              jint maxTokens, jint scope, jint boundary,
                                                              jint domain, jint vocabMin, jint vocabMax,
                                                              jboolean stopAtBoundary) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{\"error\":\"no session\"}");
    jsize pn = env->GetArrayLength(prompt_);
    std::vector<int> prompt(static_cast<size_t>(pn));
    if (pn > 0) env->GetIntArrayRegion(prompt_, 0, pn, prompt.data());
    CursorHints h;
    h.domain = std::max(0, std::min(domain, 7));
    h.explicitScope = std::max(0, std::min(scope, 5)); // 0 auto, 1..5 explicit scope instruction
    h.scopeLabel = -1;
    h.boundaryLabel = -1;
    (void)boundary;
    const int vLo = std::max(0, std::min(vocabMin, kVocab - 1));
    const int vHi = (vocabMax <= vLo || vocabMax > kVocab) ? kVocab : vocabMax;
    GenerationResult g;
    {
        std::lock_guard<std::mutex> lk(s->mu);
        g = s->model->generate(prompt, h, std::max(1, std::min(maxTokens, 128)), vLo, vHi,
                               stopAtBoundary != JNI_FALSE);
    }
    std::ostringstream os;
    os << "{\"tokens\":[";
    for (size_t i = 0; i < g.tokens.size(); ++i) { if (i) os << ","; os << g.tokens[i]; }
    os << "],\"scope\":" << g.scope << ",\"boundary\":" << g.boundary << ",\"cycles\":" << g.cycles
       << ",\"draftChecks\":" << g.draftChecks << ",\"acceptedDrafts\":" << g.acceptedDrafts
       << ",\"acceptanceRate\":" << g.acceptanceRate << ",\"ms\":" << g.ms
       << ",\"stoppedByBoundary\":" << (g.stoppedByBoundary ? "true" : "false")
       << ",\"stopAtBoundary\":" << (stopAtBoundary != JNI_FALSE ? "true" : "false")
       << ",\"firstBoundaryStep\":" << g.firstBoundaryStep
       << ",\"scopeConf\":" << g.scopeConf
       << ",\"vocabMin\":" << vLo << ",\"vocabMax\":" << vHi << "}";
    std::string out = os.str();
    {
        std::lock_guard<std::mutex> lk(s->mu);
        s->lastGenerate = out;
    }
    return toJstr(env, out);
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_layerFlipJson(JNIEnv* env, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{}");
    std::lock_guard<std::mutex> lk(s->mu);
    return toJstr(env, s->model->layerFlipJson());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_metricsJson(JNIEnv* env, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{}");
    std::lock_guard<std::mutex> lk(s->mu);
    return toJstr(env, s->model->metricsJson());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_statusJson(JNIEnv* env, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{}");
    return toJstr(env, statusJson(*s));
}

JNIEXPORT void JNICALL Java_com_iqmax_ima_Native_requestPause(JNIEnv*, jobject, jlong ptr, jboolean pause) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return;
    s->pauseReq = pause;
    if (!pause) s->cv.notify_all();
}

JNIEXPORT void JNICALL Java_com_iqmax_ima_Native_requestStop(JNIEnv*, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return;
    s->stopReq = true;
    s->pauseReq = false;
    s->cv.notify_all();
}

JNIEXPORT void JNICALL Java_com_iqmax_ima_Native_setSchedulerProfile(JNIEnv*, jobject, jlong ptr, jint p) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return;
    s->scheduler.setProfile(p);
}

JNIEXPORT void JNICALL Java_com_iqmax_ima_Native_schedulerRefresh(JNIEnv*, jobject, jlong ptr, jint excludeCore) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return;
    s->excludedOverride = excludeCore;
    CpuTopology t = discoverTopology();
    applyExclusion(t, excludeCore);
    s->scheduler.topology = t;
    if (s->scheduler.profile >= s->scheduler.numProfiles()) s->scheduler.profile = 0;
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_schedulerJson(JNIEnv* env, jobject, jlong ptr) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{}");
    return toJstr(env, s->scheduler.toJson());
}

JNIEXPORT jstring JNICALL Java_com_iqmax_ima_Native_benchCpu(JNIEnv* env, jobject, jlong ptr, jint rows,
                                                               jint cols, jint iters) {
    Session* s = reinterpret_cast<Session*>(ptr);
    if (!s) return toJstr(env, "{}");
    const int R = std::max(64, std::min(rows, 32768));
    const int C = std::max(64, std::min(cols, 8192));
    if (C % 64 != 0) return toJstr(env, "{\"ok\":false}");
    std::vector<uint64_t> w(static_cast<size_t>((static_cast<uint64_t>(R) * C + 63) / 64) + 2);
    uint64_t st = 0xABCDEF1234ULL;
    for (auto& v : w) v = splitmix64(st);
    uint64_t x[128];
    for (int i = 0; i < C / 64 && i < 128; ++i) x[i] = splitmix64(st);
    volatile int acc = 0;
    // Warm up, then time.
    for (int r = 0; r < 64; ++r) acc += dot_bin_row(w.data(), static_cast<uint64_t>(r) * C, x, C);
    auto t0 = std::chrono::steady_clock::now();
    for (int it = 0; it < iters; ++it) {
        for (int r = 0; r < R; ++r) acc += dot_bin_row(w.data(), static_cast<uint64_t>(r) * C, x, C);
    }
    auto t1 = std::chrono::steady_clock::now();
    double ms = std::chrono::duration<double, std::milli>(t1 - t0).count();
    double ops = static_cast<double>(R) * C * iters;
    std::ostringstream os;
    os << "{\"ok\":true,\"rows\":" << R << ",\"cols\":" << C << ",\"iters\":" << iters
       << ",\"ms\":" << ms << ",\"gops\":" << (ms > 0 ? ops / (ms * 1e6) : 0.0)
       << ",\"minorPageFaults\":0,\"acc\":" << acc << "}";
    return toJstr(env, os.str());
}

} // extern "C"
