#include "ima/model.hpp"
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstring>
#include <limits>
#include <sstream>

namespace ima {

static const int kLayers = 7; // 2 initial + 3 recurrent + 2 final

static inline uint64_t loadWordAt(const BitBlob& b, uint64_t bit) {
    return load64(b.words(), bit);
}

Model::Model(uint64_t seed) {
    const ModelSpec& s = ModelSpec::get();
    params_.resize(kTotalParams);
    optim_.resize(kTotalParams);
    tref_.resize(s.tensors.size());
    blockNames_ = {"init0", "init1", "rec0", "rec1", "rec2", "fin0", "fin1"};
    int hiddens[7] = {8080, 8080, 8192, 8192, 8192, 8160, 8160};
    bool qkv[7] = {false, false, false, false, false, true, true};
    bool ob[7] = {false, false, true, true, true, true, true};
    bool ag[7] = {true, true, true, true, true, true, true};
    bool sk[7] = {true, true, true, true, true, true, true};
    bool mdb[7] = {true, true, true, true, true, true, true};
    bool mgo[7] = {true, true, true, true, true, true, true};
    bool mbg[7] = {true, true, true, true, true, true, true};
    bool mbu[7] = {false, false, true, true, true, true, true};
    for (int i = 0; i < 7; ++i) {
        blockHidden_[i] = hiddens[i];
        blockQkvBias_[i] = qkv[i];
        blockOBias_[i] = ob[i];
        blockGate_[i] = ag[i];
        blockSink_[i] = sk[i];
        blockMlpDownBias_[i] = mdb[i];
        blockMlpGateOut_[i] = mgo[i];
        blockMlpBiasGate_[i] = mbg[i];
        blockMlpBiasUp_[i] = mbu[i];
    }
    buildTensorRefs();
    opt_.configure(cfg_.optimizer, static_cast<int>(s.tensors.size()));
    ngramTags_.assign(kEngramSlotTotal, 0);
    assocKproj_.resize(static_cast<uint64_t>(kAssocSlots) * 192);

    for (int l = 0; l < kLayers; ++l) {
        BitBlob k(static_cast<uint64_t>(kLocalWindow) * kHidden);
        BitBlob v(static_cast<uint64_t>(kLocalWindow) * kHidden);
        kvK_.push_back(std::move(k));
        kvV_.push_back(std::move(v));
        BitBlob gk(static_cast<uint64_t>(kSummarySlots) * kHidden);
        BitBlob gv(static_cast<uint64_t>(kSummarySlots) * kHidden);
        kvGK_.push_back(std::move(gk));
        kvGV_.push_back(std::move(gv));
    }
    refK_.assign(128 * 768, 0.0f);
    refV_.assign(128 * 768, 0.0f);

    h_.assign(kHidden, 0.0f);
    xn_.assign(kHidden, 0.0f);
    tmp768_.assign(kHidden, 0.0f);
    y768_.assign(kHidden, 0.0f);
    gate_.assign(8192 + 16, 0.0f);
    up_.assign(8192 + 16, 0.0f);
    act_.assign(8192 + 16, 0.0f);
    ctx_.assign(kHidden, 0.0f);
    logits_.assign(kVocab, 0.0f);
    probs_.assign(kVocab, 0.0f);
    logitsMtp_.assign(kVocab, 0.0f);
    hiddenFinal_.assign(kHidden, 0.0f);
    engramE_.assign(kHidden, 0.0f);
    engramEVec_.assign(kHidden, 0.0f);
    engGateOut_.assign(kHidden, 0.0f);
    scopeProbs_.assign(kScopes, 0.2f);
    boundLogits_.assign(kBoundaryClasses, 0.0f);
    adapterMix_.assign(kScopes, 0.2f);
    ctrlPolicy_.assign(4, 0.0f);
    ctrlValue_.assign(32, 0.0f);
    bits768_.assign(12, 0ULL);
    bitsEmb_.assign(2, 0ULL);
    bitsH_.assign(12, 0ULL);
    bitsTmp_.assign(16, 0ULL);
    embUpT_.assign(static_cast<size_t>(kEmbDim) * (kHidden / 64), 0ULL);
    qBits_.assign(12, 0ULL);
    kBits_.assign(12, 0ULL);
    vBits_.assign(12, 0ULL);
    gBits_.assign(16, 0ULL);
    fBits_.assign(16, 0ULL);
    e128Bits_.assign(2, 0ULL);
    bc_.resize(7);
    for (auto& c : bc_) {
        c.xn.assign(12, 0ULL);
        c.ctx.assign(12, 0ULL);
        c.xn2.assign(12, 0ULL);
        c.act.assign(0, 0ULL);
    }
    mc_.resize(3);
    for (auto& c : mc_) {
        c.hIn.assign(12, 0ULL);
        c.d.assign(13, 0ULL);
        c.e.assign(2, 0ULL);
        c.verifyIn.assign(16, 0ULL);
    }
    for (int i = 0; i < 4; ++i) outMixIn_[i].assign(12, 0ULL);
    scopeIn_.assign(13, 0ULL);
    scopeHid_.assign(4, 0ULL);
    scopeH2In_.assign(2, 0ULL);
    boundIn_.assign(13, 0ULL);
    boundHid_.assign(2, 0ULL);
    aclHInBits_.assign(12, 0ULL);
    for (int s = 0; s < 5; ++s) {
        adapterHIn_[s].assign(12, 0ULL);
        adapterDown_[s].assign(1, 0ULL);
    }
    ctrlIn_.assign(13, 0ULL);
    ctrlHid_.assign(5, 0ULL);
    engGateIn_.assign(24, 0ULL);
    engConfIn_.assign(12, 0ULL);
    engConfHid_.assign(6, 0ULL);
    engNgramRaw_.assign(12, 0ULL);
    engDownBits_.assign(8, 0ULL);
    engAssocQ_.assign(3, 0ULL);
    lastMtpLogits_.assign(static_cast<size_t>(3) * kVocab, 0.0f);
    lastMtpProbs_.assign(static_cast<size_t>(3) * kVocab, 0.0f);
    tensorFlips_.assign(s.tensors.size(), 0ULL);
    for (int i = 0; i < 7; ++i) {
        bc_[i].act.assign(static_cast<size_t>(blockHidden_[i] + 63) / 64, 0ULL);
    }
    // Per-tensor learning-rate bases (flip probability per disagreeing bit at step 0), times
    // cfg_.flipScale (v1.23.0). Small tensors on the direct output/embedding path adapt faster.
    applyLearnRates();
    initializeWeights(seed);
}

void Model::applyLearnRates() {
    const float scale = cfg_.flipScale;
    for (size_t i = 0; i < tref_.size(); ++i) {
        const std::string& n = ModelSpec::get().tensors[i].name;
        float b = 1.0f / 512.0f;
        if (n == "emb.codebook") b = 1.0f / 16.0f;
        else if (n == "emb.up") b = 1.0f / 64.0f;
        else if (n.rfind("out_mix.", 0) == 0) b = 1.0f / 128.0f;
        else if (n.rfind("mtp.", 0) == 0) b = 1.0f / 128.0f;
        else if (n.rfind("acl.", 0) == 0) b = 1.0f / 128.0f;
        else if (n.rfind("ctrl.", 0) == 0) b = 1.0f / 256.0f;
        else if (n.rfind("mem.", 0) == 0) b = 1.0f / 128.0f;
        opt_.setBase(static_cast<int>(i), b * scale);
    }
}

Model::~Model() = default;

void Model::buildTensorRefs() {
    const ModelSpec& s = ModelSpec::get();
    tref_.resize(s.tensors.size());
    for (size_t i = 0; i < s.tensors.size(); ++i) {
        const auto& t = s.tensors[i];
        TRef r;
        r.id = static_cast<int>(i);
        r.rows = t.rows;
        r.cols = t.cols;
        r.off = t.bitOffset;
        r.nbits = t.bits();
        r.scale = 1.0f / std::sqrt(static_cast<float>(t.cols));
        r.ok = true;
        tref_[i] = r;
    }
}

const Model::TRef& Model::T(const std::string& name) {
    int idx = ModelSpec::get().find(name);
    if (idx < 0) {
        static TRef missing;
        return missing;
    }
    return tref_[static_cast<size_t>(idx)];
}

void Model::setConfig(const ModelConfig& cfg) {
    const float oldScale = cfg_.flipScale;
    cfg_ = cfg;
    // A mask outside 2..kVocab (0, 1 or too large) means the full output range.
    if (cfg_.vocabMaskHi < 2 || cfg_.vocabMaskHi > kVocab) cfg_.vocabMaskHi = 0;
    // Learning-rate multiplier: non-finite or <= 0 means 1.0 (the original bases); clamp 0.0625..16.
    if (!(cfg_.flipScale > 0.0f) || !std::isfinite(cfg_.flipScale)) cfg_.flipScale = 1.0f;
    cfg_.flipScale = std::clamp(cfg_.flipScale, 0.0625f, 16.0f);
    const bool optimizerChanged = cfg_.optimizer != opt_.kind();
    if (optimizerChanged) opt_.configure(cfg_.optimizer, static_cast<int>(tref_.size()));
    // Only a changed learning rate re-applies the bases: setBase resets theta to base, so doing it
    // on every setConfig would reset the adaptive threshold of a running session (v1.24.0).
    if (optimizerChanged || cfg_.flipScale != oldScale) applyLearnRates();
    if (!cfg_.engramEnabled) {
        cfg_.engramNgramEnabled = false;
        cfg_.engramAssocEnabled = false;
    }
    globalKvDirty_ = true;
}

void Model::resetOptimizer() {
    std::fill(optim_.words(), optim_.words() + optim_.wordCount(), 0ULL);
    opt_.configure(cfg_.optimizer, static_cast<int>(tref_.size()));
    for (uint64_t& w : optRng_) (void)w;
}

void Model::initializeWeights(uint64_t seed) {
    Rng rng(seed ^ 0x9E3779B97F4A7C15ULL);
    uint64_t* w = params_.words();
    const uint64_t words = (kTotalParams + 63) / 64;
    for (uint64_t i = 0; i < words; ++i) w[i] = rng.next();
    // Mask bits past the parameter payload so no stray learned bits exist.
    const unsigned rem = static_cast<unsigned>(kTotalParams % 64);
    if (rem) w[words - 1] &= ((1ULL << rem) - 1ULL);
    w[words] = 0ULL;
    w[words + 1] = 0ULL;
    std::fill(optim_.words(), optim_.words() + optim_.wordCount(), 0ULL);
    std::fill(ngramTags_.begin(), ngramTags_.end(), 0);
    opt_.configure(cfg_.optimizer, static_cast<int>(tref_.size()));
    {
        uint64_t s = seed ^ 0xC0FFEE1234567ULL;
        for (int i = 0; i < 4; ++i) optRng_[i] = splitmix64(s) | 1ULL;
    }
    fbBase_ = seed ^ 0xF00DBAAD55ULL;
    processedTokens_ = 0;
    stepCount_ = 0;
    flipsTotal_ = 0;
    proposalsTotal_ = 0;
    lossEma_ = -1.0f;
    assocKprojDirty_ = true;
    rebuildEmbUpT();
    resetSequence();
}

void Model::resetSequence() {
    pos_ = 0;
    history_.clear();
    refPos_ = 0;
    cachesValid_ = false;
    mtpCached_ = false;
    engramVecValid_ = false;
    kvRefCosSum_ = 0.0;
    kvRefCount_ = 0;
    lastKvRefCosine_ = 0.0;
    resetStepAccumulators();
    globalKvDirty_ = true;
    if (assocKprojDirty_) refreshAssocKproj();
    prepareGlobalKv();
}

void Model::resetStepAccumulators() {
    stepFlips_ = 0;
    stepProposals_ = 0;
    stepWeightBits_ = 0;
    stepMomentumOnes_ = 0;
    stepMomentumBits_ = 0;
    std::fill(tensorFlips_.begin(), tensorFlips_.end(), 0ULL);
    engHits_ = 0;
    engCollisions_ = 0;
    engQueries_ = 0;
    engConf_ = 0.0f;
    ctrlCalls_.clear();
    ctrlCallLogits_.clear();
    ctrlDecisions_ = 0;
}

void Model::addFlipStats(int tensorId, uint64_t flips, uint64_t proposals, uint64_t weightBits) {
    if (tensorId >= 0 && tensorId < static_cast<int>(tensorFlips_.size())) {
        tensorFlips_[static_cast<size_t>(tensorId)] += flips;
    }
    stepFlips_ += flips;
    stepProposals_ += proposals;
    stepWeightBits_ += weightBits;
}

void Model::rmsnorm(const float* x, float* y, int n) const {
    double ms = 0.0;
    for (int i = 0; i < n; ++i) ms += static_cast<double>(x[i]) * x[i];
    float inv = 1.0f / std::sqrt(static_cast<float>(ms / n) + 1e-5f);
    for (int i = 0; i < n; ++i) y[i] = x[i] * inv;
}

void Model::packSigns(const float* x, int n, uint64_t* out) {
    ima::pack_signs(x, n, out);
}

void Model::matvec(const TRef& w, const TRef* bias, const uint64_t* xBits, float* out) const {
    const uint64_t* blob = params_.words();
    const bool hasBias = bias && bias->ok;
    const uint64_t* bw = params_.words();
    for (uint32_t i = 0; i < w.rows; ++i) {
        int c = dot_bin_row(blob, w.off + static_cast<uint64_t>(i) * w.cols, xBits, static_cast<int>(w.cols));
        float v = static_cast<float>(c) * w.scale;
        if (hasBias) v += get_bit(bw, bias->off + i) ? 1.0f : -1.0f;
        out[i] = v;
    }
}

void Model::rebuildEmbUpT() {
    // emb.up is [768, 128]: row i maps hidden dim i from 128-d embedding codes.
    // The tied output readout needs the transpose [128, 768] packed row-wise.
    TRef up = T("emb.up");
    const uint64_t* blob = params_.words();
    for (int k = 0; k < kEmbDim; ++k) {
        uint64_t* row = embUpT_.data() + static_cast<size_t>(k) * (kHidden / 64);
        for (int w = 0; w < kHidden / 64; ++w) row[w] = 0ULL;
    }
    for (int i = 0; i < kHidden; ++i) {
        uint64_t rowBits = load64(blob, up.off + static_cast<uint64_t>(i) * kEmbDim);
        for (int k = 0; k < kEmbDim; ++k) {
            if ((rowBits >> k) & 1ULL) {
                embUpT_[static_cast<size_t>(k) * (kHidden / 64) + (i >> 6)] |= (1ULL << (i & 63));
            }
        }
    }
}

void Model::prepareGlobalKv() {
    TRef slots = T("summary.slots");
    TRef kw = T("mem.summary_k_w"), kb = T("mem.summary_k_b");
    TRef vw = T("mem.summary_v_w"), vb = T("mem.summary_v_b");
    for (int l = 0; l < kLayers; ++l) {
        for (int s = 0; s < kSummarySlots; ++s) {
            // Pack the binary summary slot (768 bits) into 12 words.
            for (int w = 0; w < 12; ++w) {
                bits768_[w] = loadWordAt(params_, slots.off + static_cast<uint64_t>(s) * kHidden + w * 64);
            }
            matvec(kw, &kb, bits768_.data(), tmp768_.data());
            for (int w = 0; w < 12; ++w) {
                uint64_t word = 0;
                for (int b = 0; b < 64; ++b) {
                    if (tmp768_[w * 64 + b] >= 0.0f) word |= (1ULL << b);
                }
                store_bits(kvGK_[l].words(), static_cast<uint64_t>(s) * kHidden + w * 64, word, 64);
            }
            matvec(vw, &vb, bits768_.data(), tmp768_.data());
            for (int w = 0; w < 12; ++w) {
                uint64_t word = 0;
                for (int b = 0; b < 64; ++b) {
                    if (tmp768_[w * 64 + b] >= 0.0f) word |= (1ULL << b);
                }
                store_bits(kvGV_[l].words(), static_cast<uint64_t>(s) * kHidden + w * 64, word, 64);
            }
        }
    }
    globalKvDirty_ = false;
}

double Model::cosine(const float* a, const float* b, int n) {
    double dot = 0, na = 0, nb = 0;
    for (int i = 0; i < n; ++i) {
        dot += static_cast<double>(a[i]) * b[i];
        na += static_cast<double>(a[i]) * a[i];
        nb += static_cast<double>(b[i]) * b[i];
    }
    if (na <= 0 || nb <= 0) return 0.0;
    return dot / std::sqrt(na * nb);
}

double Model::softmaxInPlace(float* v, int n) const {
    float mx = v[0];
    for (int i = 1; i < n; ++i) mx = std::max(mx, v[i]);
    double sum = 0.0;
    for (int i = 0; i < n; ++i) {
        float e = std::exp(v[i] - mx);
        v[i] = e;
        sum += e;
    }
    float inv = static_cast<float>(1.0 / (sum > 0 ? sum : 1.0));
    for (int i = 0; i < n; ++i) v[i] *= inv;
    return sum;
}

double Model::logSumExp(const float* v, int n) const {
    float mx = v[0];
    for (int i = 1; i < n; ++i) mx = std::max(mx, v[i]);
    double sum = 0.0;
    for (int i = 0; i < n; ++i) sum += std::exp(static_cast<double>(v[i] - mx));
    return static_cast<double>(mx) + std::log(sum);
}

int Model::argmax(const float* v, int n) const {
    int best = 0;
    float bv = v[0];
    for (int i = 1; i < n; ++i) {
        if (v[i] > bv) { bv = v[i]; best = i; }
    }
    return best;
}

// ---------------------------------------------------------------------------
// Engram memory
// ---------------------------------------------------------------------------

static const int kOrderBase[3] = {0, 24000, 48000};
static const int kOrderSlots[3] = {kEngramBiSlots, kEngramTriSlots, kEngramQuadSlots};

uint16_t Model::ngramTag(uint64_t key) {
    uint16_t t = static_cast<uint16_t>(key >> 48);
    return t == 0 ? 1 : t;
}

void Model::ngramLocate(int order, uint64_t key, int& slot0, int& slot1, uint16_t& tag) const {
    int oi = order - 2;
    if (oi < 0 || oi > 2) oi = 0;
    int base = kOrderBase[oi];
    int slots = kOrderSlots[oi];
    slot0 = base + static_cast<int>(mix64(key ^ 0xA1A1A1A1ULL) % static_cast<uint64_t>(slots));
    slot1 = base + slots + static_cast<int>(mix64(key ^ 0xB2B2B2B2ULL) % static_cast<uint64_t>(slots));
    tag = ngramTag(key);
}

static uint64_t hashTokens(const int* toks, int n) {
    uint64_t h = 0x243F6A8885A308D3ULL ^ static_cast<uint64_t>(n);
    for (int i = 0; i < n; ++i) {
        h = mix64(h ^ (static_cast<uint64_t>(static_cast<uint32_t>(toks[i])) + 0x9E3779B97F4A7C15ULL));
    }
    return h;
}

void Model::refreshAssocKproj() {
    TRef keys = T("engram.assoc.keys");
    TRef kw = T("mem.engram_key_w"), kb = T("mem.engram_key_b");
    std::vector<float> out(192);
    std::vector<uint64_t> kb3(3);
    for (int s = 0; s < kAssocSlots; ++s) {
        for (int w = 0; w < 12; ++w) {
            bits768_[w] = loadWordAt(params_, keys.off + static_cast<uint64_t>(s) * kHidden + w * 64);
        }
        matvec(kw, &kb, bits768_.data(), out.data());
        for (int w = 0; w < 3; ++w) {
            uint64_t word = 0;
            for (int b = 0; b < 64; ++b) {
                if (out[w * 64 + b] >= 0.0f) word |= (1ULL << b);
            }
            kb3[w] = word;
            store_bits(assocKproj_.words(), static_cast<uint64_t>(s) * 192 + w * 64, word, 64);
        }
    }
    assocKprojDirty_ = false;
}

void Model::retrieveEngram(int tokenId, const float* hEmbed) {
    engramVecValid_ = false;
    std::fill(engramE_.begin(), engramE_.end(), 0.0f);
    std::fill(engramEVec_.begin(), engramEVec_.end(), 0.0f);
    if (!cfg_.engramEnabled) return;

    float acc[kHidden];
    std::fill(acc, acc + kHidden, 0.0f);
    int hits = 0;
    if (cfg_.engramNgramEnabled) {
        int toks[4];
        // History holds previous tokens; the current token completes each n-gram.
        int have = static_cast<int>(history_.size());
        for (int order = 2; order <= 4; ++order) {
            if (have < order - 1) continue;
            toks[order - 1] = tokenId;
            for (int k = 0; k < order - 1; ++k) {
                toks[k] = history_[history_.size() - (order - 1) + k];
            }
            uint64_t key = hashTokens(toks, order);
            int s0, s1;
            uint16_t tag;
            ngramLocate(order, key, s0, s1, tag);
            int slots[2] = {s0, s1};
            for (int si = 0; si < 2; ++si) {
                int slot = slots[si];
                engQueries_++;
                uint16_t stored = ngramTags_[static_cast<size_t>(slot)];
                if (stored == tag) {
                    hits++;
                    uint64_t rowOff = 0;
                    // locate the row pointer: table base + local slot * 768
                    int oi = order - 2;
                    int base = kOrderBase[oi];
                    int local = slot - base;
                    const char* table = oi == 0 ? "engram.ngram.bi" : (oi == 1 ? "engram.ngram.tri" : "engram.ngram.quad");
                    int perTable = kOrderSlots[oi];
                    const char* hname = local < perTable ? ".h0" : ".h1";
                    int row = local < perTable ? local : local - perTable;
                    TRef tr = T(std::string(table) + hname);
                    rowOff = tr.off + static_cast<uint64_t>(row) * kHidden;
                    for (int w = 0; w < 12; ++w) {
                        uint64_t word = load64(params_.words(), rowOff + w * 64);
                        for (int b = 0; b < 64; ++b) {
                            acc[w * 64 + b] += ((word >> b) & 1ULL) ? 1.0f : -1.0f;
                        }
                    }
                } else if (stored != 0) {
                    engCollisions_++;
                }
            }
        }
    }
    engHits_ = hits;

    // e_ngram = read_up(sign(read_down(sign(mean of retrieved rows)))).
    std::vector<float> eNgram(kHidden, 0.0f);
    if (hits > 0) {
        packSigns(acc, kHidden, engNgramRaw_.data());
        std::vector<float> d(512);
        matvec(T("mem.engram_read_down"), nullptr, engNgramRaw_.data(), d.data());
        std::vector<uint64_t> dbits(8, 0ULL);
        packSigns(d.data(), 512, dbits.data());
        for (int w = 0; w < 8; ++w) engDownBits_[w] = dbits[w];
        matvec(T("mem.engram_read_up"), nullptr, dbits.data(), eNgram.data());
    } else {
        std::fill(engNgramRaw_.begin(), engNgramRaw_.end(), 0ULL);
        std::fill(engDownBits_.begin(), engDownBits_.end(), 0ULL);
    }

    // Associative read: learned keys (cached binary projections) -> top-8 softmax -> gated values.
    std::vector<float> eAssoc(kHidden, 0.0f);
    if (cfg_.engramAssocEnabled) {
        TRef qw = T("mem.engram_query_w"), qb = T("mem.engram_query_b");
        packSigns(hEmbed, kHidden, bits768_.data());
        std::vector<float> qf(192);
        matvec(qw, &qb, bits768_.data(), qf.data());
        packSigns(qf.data(), 192, engAssocQ_.data());
        if (assocKprojDirty_) refreshAssocKproj();
        const int K = 8;
        int topIdx[K];
        int topSim[K];
        for (int i = 0; i < K; ++i) { topIdx[i] = -1; topSim[i] = -1000000; }
        const uint64_t* kp = assocKproj_.words();
        for (int s = 0; s < kAssocSlots; ++s) {
            uint64_t rowOff = static_cast<uint64_t>(s) * 192;
            int sim = 0;
            for (int w = 0; w < 3; ++w) {
                uint64_t kw = load64(kp, rowOff + w * 64);
                sim += 2 * popcount64(~(kw ^ engAssocQ_[w])) - 64;
            }
            if (sim > topSim[K - 1]) {
                int pos = K - 1;
                while (pos > 0 && sim > topSim[pos - 1]) {
                    topSim[pos] = topSim[pos - 1];
                    topIdx[pos] = topIdx[pos - 1];
                    pos--;
                }
                topSim[pos] = sim;
                topIdx[pos] = s;
            }
        }
        float wts[K];
        float mx = -1e30f;
        for (int i = 0; i < K; ++i) {
            wts[i] = topIdx[i] >= 0 ? static_cast<float>(topSim[i]) * 0.1443f : -1e30f;
            mx = std::max(mx, wts[i]);
        }
        double sum = 0.0;
        for (int i = 0; i < K; ++i) {
            wts[i] = topIdx[i] >= 0 ? std::exp(wts[i] - mx) : 0.0f;
            sum += wts[i];
        }
        float inv = static_cast<float>(1.0 / (sum > 0 ? sum : 1.0));
        TRef values = T("engram.assoc.values");
        TRef gates = T("engram.assoc.gates");
        const uint64_t* blob = params_.words();
        for (int i = 0; i < K; ++i) {
            if (topIdx[i] < 0) continue;
            float w = wts[i] * inv;
            int s = topIdx[i];
            uint64_t vOff = values.off + static_cast<uint64_t>(s) * kHidden;
            uint64_t gOff = gates.off + static_cast<uint64_t>(s) * kAssocGateBits;
            uint64_t gateWord = load64(blob, gOff);
            for (int d = 0; d < kHidden; ++d) {
                float v = get_bit(blob, vOff + d) ? 1.0f : -1.0f;
                float g = ((gateWord >> (d / 12)) & 1ULL) ? 1.0f : -1.0f;
                eAssoc[d] += w * v * g;
            }
        }
    }

    // Learned type gates and conditional confidence gate.
    TRef tg = T("mem.type_gate");
    uint64_t tg0 = load64(params_.words(), tg.off);
    uint64_t tg1 = load64(params_.words(), tg.off + kHidden);
    for (int d = 0; d < kHidden; ++d) {
        float g0 = ((tg0 >> (d & 63)) & 1ULL) ? 1.0f : -1.0f;
        float g1 = ((tg1 >> (d & 63)) & 1ULL) ? 1.0f : -1.0f;
        engramE_[d] = g0 * eNgram[d] + g1 * eAssoc[d];
    }

    packSigns(hEmbed, kHidden, engConfIn_.data());
    std::vector<float> h1(368);
    matvec(T("mem.conf_w1"), &T("mem.conf_b1"), engConfIn_.data(), h1.data());
    packSigns(h1.data(), 368, engConfHid_.data());
    std::vector<float> h2(1);
    matvec(T("mem.conf_w2"), nullptr, engConfHid_.data(), h2.data());
    engConf_ = sigmoid(h2[0]);

    for (int d = 0; d < kHidden; ++d) engramEVec_[d] = engramE_[d] * engConf_;

    // Injection gate: concat(sign(h), sign(e)) -> 1536 -> 768.
    packSigns(hEmbed, kHidden, engGateIn_.data());
    for (int w = 0; w < 12; ++w) {
        uint64_t word = 0;
        const int base = w * 64;
        for (int b = 0; b < 64; ++b) {
            if (engramE_[base + b] >= 0.0f) word |= (1ULL << b);
        }
        engGateIn_[12 + w] = word;
    }
    matvec(T("mem.engram_gate_w"), &T("mem.engram_gate_b"), engGateIn_.data(), engGateOut_.data());
    engramVecValid_ = true;
}

void Model::engramWriteNgrams(const uint64_t* targetBits) {
    if (!cfg_.engramEnabled || !cfg_.engramNgramEnabled) return;
    int have = static_cast<int>(history_.size());
    if (have < 2) return;
    Rng rng(mix64(static_cast<uint64_t>(pos_) * 0x9E3779B97F4A7C15ULL ^ fbBase_));
    const uint64_t* blob = params_.words();
    for (int order = 2; order <= 4; ++order) {
        if (have < order) continue;
        int toks[4];
        for (int k = 0; k < order; ++k) toks[k] = history_[history_.size() - order + k];
        uint64_t key = hashTokens(toks, order);
        int s0, s1;
        uint16_t tag;
        ngramLocate(order, key, s0, s1, tag);
        int oi = order - 2;
        int base = kOrderBase[oi];
        int perTable = kOrderSlots[oi];
        const char* tname = oi == 0 ? "engram.ngram.bi" : (oi == 1 ? "engram.ngram.tri" : "engram.ngram.quad");
        int chosen = -1;
        if (ngramTags_[static_cast<size_t>(s0)] == tag) chosen = s0;
        else if (ngramTags_[static_cast<size_t>(s0)] == 0) chosen = s0;
        else if (ngramTags_[static_cast<size_t>(s1)] == tag) chosen = s1;
        else if (ngramTags_[static_cast<size_t>(s1)] == 0) chosen = s1;
        else {
            engCollisions_++;
            continue; // double collision: skip write
        }
        bool isNew = ngramTags_[static_cast<size_t>(chosen)] != tag;
        ngramTags_[static_cast<size_t>(chosen)] = tag;
        int local = chosen - base;
        const char* hname = local < perTable ? ".h0" : ".h1";
        int row = local < perTable ? local : local - perTable;
        TRef tr = T(std::string(tname) + hname);
        uint64_t rowOff = tr.off + static_cast<uint64_t>(row) * kHidden;
        for (int w = 0; w < 12; ++w) {
            uint64_t cur = load64(blob, rowOff + w * 64);
            uint64_t tgt = targetBits[w];
            uint64_t next;
            if (isNew) next = tgt;
            else next = cur ^ ((cur ^ tgt) & rng.nextMask()); // stochastic majority step
            store_bits(params_.words(), rowOff + w * 64, next, 64);
        }
    }
}

// ---------------------------------------------------------------------------
// Transformer block forward
// ---------------------------------------------------------------------------

void Model::forwardBlock(int kvLayer, int blockIdx, const std::vector<float>& engramVec, bool useEngramCond) {
    const std::string p = "tr." + blockNames_[blockIdx] + ".";
    TRef qW = T(p + "attn.q"), kW = T(p + "attn.k"), vW = T(p + "attn.v"), oW = T(p + "attn.o");
    TRef gateA = T(p + "attn.gate"), sink = T(p + "attn.sink");
    TRef mGate = T(p + "mlp.gate"), mUp = T(p + "mlp.up"), mDown = T(p + "mlp.down");
    TRef mgo = T(p + "mlp.gate_out");
    const int64_t curPos = pos_ - 1;
    const int L = static_cast<int>(std::min<int64_t>(pos_, kLocalWindow));
    const int startPos = static_cast<int>(pos_) - L;

    // Attention projections on the normalized residual stream.
    rmsnorm(h_.data(), xn_.data(), kHidden);
    packSigns(xn_.data(), kHidden, bc_[blockIdx].xn.data());
    const uint64_t* xnBits = bc_[blockIdx].xn.data();

    matvec(qW, blockQkvBias_[blockIdx] ? &T(p + "attn.bq") : nullptr, xnBits, y768_.data());
    if (useEngramCond) {
        for (int i = 0; i < kHidden; ++i) y768_[i] += 0.5f * engramVec[i];
    }
    packSigns(y768_.data(), kHidden, qBits_.data());
    matvec(kW, blockQkvBias_[blockIdx] ? &T(p + "attn.bk") : nullptr, xnBits, tmp768_.data());
    if (!cfg_.binaryKvCache) {
        int rslot = static_cast<int>(curPos % 128);
        for (int i = 0; i < kHidden; ++i) refK_[rslot * kHidden + i] = tmp768_[i];
    }
    packSigns(tmp768_.data(), kHidden, kBits_.data());
    matvec(vW, blockQkvBias_[blockIdx] ? &T(p + "attn.bv") : nullptr, xnBits, gate_.data());
    if (!cfg_.binaryKvCache) {
        int rslot = static_cast<int>(curPos % 128);
        for (int i = 0; i < kHidden; ++i) refV_[rslot * kHidden + i] = gate_[i];
    }
    packSigns(gate_.data(), kHidden, vBits_.data());

    // Persist K,V in the strictly binary local KV cache (one bit per element).
    {
        int slot = static_cast<int>(curPos % kLocalWindow);
        uint64_t off = static_cast<uint64_t>(slot) * kHidden;
        for (int w = 0; w < 12; ++w) {
            store_bits(kvK_[kvLayer].words(), off + w * 64, kBits_[w], 64);
            store_bits(kvV_[kvLayer].words(), off + w * 64, vBits_[w], 64);
        }
    }

    // ALiBi slopes (fixed, non-learned): 2^(-8*h/12).
    static float slopes[kHeads];
    static bool slopesInit = false;
    if (!slopesInit) {
        for (int h = 0; h < kHeads; ++h) {
            slopes[h] = std::pow(2.0f, -8.0f * static_cast<float>(h + 1) / static_cast<float>(kHeads));
        }
        slopesInit = true;
    }
    const uint64_t* blob = params_.words();
    std::vector<float> scores(static_cast<size_t>(L) + kSummarySlots + 1);
    const uint64_t* kvkW = kvK_[kvLayer].words();
    const uint64_t* kvVW = kvV_[kvLayer].words();
    const uint64_t* gkW = kvGK_[kvLayer].words();
    const uint64_t* gVW = kvGV_[kvLayer].words();
    uint64_t sinkOff = sink.ok ? sink.off : 0;

    for (int hh = 0; hh < kHeads; ++hh) {
        const uint64_t qw = qBits_[hh];
        const float slope = slopes[hh];
        for (int jj = 0; jj < L; ++jj) {
            int slot = (startPos + jj) % kLocalWindow;
            uint64_t kw = load64(kvkW, static_cast<uint64_t>(slot) * kHidden + hh * 64);
            int dot = 2 * popcount64(~(qw ^ kw)) - 64;
            float score = static_cast<float>(dot) * 0.125f - slope * static_cast<float>(curPos - (startPos + jj));
            scores[static_cast<size_t>(jj)] = score;
        }
        for (int s = 0; s < kSummarySlots; ++s) {
            uint64_t kw = load64(gkW, static_cast<uint64_t>(s) * kHidden + hh * 64);
            int dot = 2 * popcount64(~(qw ^ kw)) - 64;
            scores[static_cast<size_t>(L + s)] = static_cast<float>(dot) * 0.125f;
        }
        float sinkScore = -1e9f;
        if (blockSink_[blockIdx]) {
            uint64_t sw = load64(blob, sinkOff + hh * 64);
            int dot = 2 * popcount64(~(qw ^ sw)) - 64;
            sinkScore = static_cast<float>(dot) * 0.125f;
        }
        scores[static_cast<size_t>(L + kSummarySlots)] = sinkScore;
        const int total = L + kSummarySlots + 1;
        softmaxInPlace(scores.data(), total);

        float* c = ctx_.data() + hh * 64;
        for (int d = 0; d < 64; ++d) c[d] = 0.0f;
        for (int jj = 0; jj < L; ++jj) {
            float w = scores[static_cast<size_t>(jj)];
            if (w < 1e-8f) continue;
            int slot = (startPos + jj) % kLocalWindow;
            uint64_t vw = load64(kvVW, static_cast<uint64_t>(slot) * kHidden + hh * 64);
            for (int d = 0; d < 64; ++d) c[d] += w * (((vw >> d) & 1ULL) ? 1.0f : -1.0f);
        }
        for (int s = 0; s < kSummarySlots; ++s) {
            float w = scores[static_cast<size_t>(L + s)];
            if (w < 1e-8f) continue;
            uint64_t vw = load64(gVW, static_cast<uint64_t>(s) * kHidden + hh * 64);
            for (int d = 0; d < 64; ++d) c[d] += w * (((vw >> d) & 1ULL) ? 1.0f : -1.0f);
        }

        // Experimental reference: float KV attention over the last 128 positions
        // (transient only, never persisted). Used to measure binary cache error.
        if (!cfg_.binaryKvCache) {
            int Lr = static_cast<int>(std::min<int64_t>(pos_, 128));
            int startR = static_cast<int>(pos_) - Lr;
            std::vector<float> rs(static_cast<size_t>(Lr) + 1);
            for (int jj = 0; jj < Lr; ++jj) {
                int pj = startR + jj;
                int rslot = pj % 128;
                float sc = 0.0f;
                for (int d = 0; d < 64; ++d) {
                    uint64_t qb = (qw >> d) & 1ULL;
                    sc += (qb ? 1.0f : -1.0f) * refK_[rslot * kHidden + hh * 64 + d];
                }
                rs[static_cast<size_t>(jj)] = sc * 0.125f - slope * static_cast<float>(curPos - pj);
            }
            rs[static_cast<size_t>(Lr)] = sinkScore;
            softmaxInPlace(rs.data(), Lr + 1);
            float rc[64];
            for (int d = 0; d < 64; ++d) rc[d] = 0.0f;
            for (int jj = 0; jj < Lr; ++jj) {
                float w = rs[static_cast<size_t>(jj)];
                if (w < 1e-8f) continue;
                int rslot = (startR + jj) % 128;
                for (int d = 0; d < 64; ++d) rc[d] += w * refV_[rslot * kHidden + hh * 64 + d];
            }
            kvRefCosSum_ += cosine(c, rc, 64);
            kvRefCount_++;
        }
    }

    // Output projection + gate + residual.
    packSigns(ctx_.data(), kHidden, bc_[blockIdx].ctx.data());
    matvec(oW, blockOBias_[blockIdx] ? &T(p + "attn.bo") : nullptr, bc_[blockIdx].ctx.data(), y768_.data());
    if (blockGate_[blockIdx]) {
        uint64_t gOff = gateA.off;
        for (int i = 0; i < kHidden; ++i) {
            if (!get_bit(blob, gOff + i)) y768_[i] = -y768_[i];
        }
    }
    for (int i = 0; i < kHidden; ++i) h_[i] += y768_[i];
    rmsnorm(h_.data(), h_.data(), kHidden);

    // Gated MLP.
    packSigns(h_.data(), kHidden, bc_[blockIdx].xn2.data());
    matvec(mGate, blockMlpBiasGate_[blockIdx] ? &T(p + "mlp.bias_gate") : nullptr,
           bc_[blockIdx].xn2.data(), gate_.data());
    matvec(mUp, blockMlpBiasUp_[blockIdx] ? &T(p + "mlp.bias_up") : nullptr,
           bc_[blockIdx].xn2.data(), up_.data());
    const int hidden = blockHidden_[blockIdx];
    for (int i = 0; i < hidden; ++i) act_[i] = silu(gate_[i]) * up_[i];
    packSigns(act_.data(), hidden, bc_[blockIdx].act.data());
    matvec(mDown, blockMlpDownBias_[blockIdx] ? &T(p + "mlp.bias_down") : nullptr,
           bc_[blockIdx].act.data(), y768_.data());
    if (blockMlpGateOut_[blockIdx]) {
        uint64_t gOff = mgo.off;
        for (int i = 0; i < kHidden; ++i) {
            if (!get_bit(blob, gOff + i)) y768_[i] = -y768_[i];
        }
    }
    for (int i = 0; i < kHidden; ++i) h_[i] += y768_[i];
    rmsnorm(h_.data(), h_.data(), kHidden);
}

// ---------------------------------------------------------------------------
// Controller, ACL, output path, MTP
// ---------------------------------------------------------------------------

void Model::fillFeatures32(int cyclesDone, float lastDelta, float engramConf, float* f) const {
    for (int i = 0; i < 32; ++i) f[i] = 0.0f;
    f[0] = static_cast<float>(cyclesDone) / 4.0f;
    f[1] = lastDelta;
    f[2] = engramConf;
    f[3] = 1.0f - std::min(1.0f, lastDelta);
    for (int g = 0; g < 4; ++g) {
        double s = 0.0;
        for (int i = g * 192; i < (g + 1) * 192; ++i) s += std::fabs(h_[i]);
        f[4 + g] = static_cast<float>(std::min(2.0, s / 192.0 * 4.0) * 0.25);
    }
    for (int g = 0; g < 8; ++g) {
        double s = 0.0;
        for (int i = g * 96; i < (g + 1) * 96; ++i) s += h_[i];
        f[8 + g] = static_cast<float>(s / 96.0 * 0.5);
    }
    for (int s = 0; s < 5; ++s) f[16 + s] = lastScopeProbs_[s];
    for (int c = 1; c <= 4; ++c) f[21 + (c - 1)] = (cyclesDone == c) ? 1.0f : 0.0f;
    f[25] = cfg_.engramEnabled ? 1.0f : 0.0f;
    f[26] = cfg_.recurrentEnabled ? 1.0f : 0.0f;
    f[27] = lastDelta * lastDelta;
    f[28] = static_cast<float>(engHits_) / 6.0f;
    f[29] = static_cast<float>(pos_ % 64) / 64.0f;
    f[30] = static_cast<float>(cfg_.maxCycles) / 4.0f;
    f[31] = 1.0f;
}

float Model::controllerForward(const float* h, int cyclesDone, float lastDelta, float engramConf) {
    std::vector<float> in(800, 0.0f);
    for (int i = 0; i < kHidden; ++i) in[i] = h[i];
    float f[32];
    fillFeatures32(cyclesDone, lastDelta, engramConf, f);
    for (int i = 0; i < 32; ++i) in[kHidden + i] = f[i];
    packSigns(in.data(), 800, ctrlIn_.data());
    std::vector<float> pre(299);
    matvec(T("ctrl.w_in"), nullptr, ctrlIn_.data(), pre.data());
    packSigns(pre.data(), 299, ctrlHid_.data());
    matvec(T("ctrl.w_policy"), &T("ctrl.b_policy"), ctrlHid_.data(), ctrlPolicy_.data());
    matvec(T("ctrl.w_value"), &T("ctrl.b_value"), ctrlHid_.data(), ctrlValue_.data());
    CtrlCall call;
    call.in = ctrlIn_;
    call.hid = ctrlHid_;
    call.target = (lastDelta > 0.1f) ? 1.0f : 0.0f;
    ctrlCalls_.push_back(std::move(call));
    ctrlCallLogits_.push_back(ctrlPolicy_[0]);
    return ctrlPolicy_[0];
}

void Model::fillFeature27(const CursorHints& hints, float* f) const {
    for (int i = 0; i < 27; ++i) f[i] = 0.0f;
    f[0] = (hints.flags & 1) ? 1.0f : 0.0f;
    f[1] = (hints.flags & 2) ? 1.0f : 0.0f;
    f[2] = (hints.flags & 4) ? 1.0f : 0.0f;
    f[3] = (hints.flags & 8) ? 1.0f : 0.0f;
    f[4] = (hints.flags & 16) ? 1.0f : 0.0f;
    int ind = std::max(0, hints.indent);
    f[5] = ind == 0 ? 1.0f : 0.0f;
    f[6] = (ind > 0 && ind <= 4) ? 1.0f : 0.0f;
    f[7] = (ind > 4 && ind <= 8) ? 1.0f : 0.0f;
    f[8] = ind > 8 ? 1.0f : 0.0f;
    int dom = hints.domain;
    f[9] = dom == 0 ? 1.0f : 0.0f;
    f[10] = dom == 1 ? 1.0f : 0.0f;
    f[11] = dom == 2 ? 1.0f : 0.0f;
    f[12] = dom >= 3 ? 1.0f : 0.0f;
    if (hints.explicitScope >= 1 && hints.explicitScope <= 5) f[13 + hints.explicitScope - 1] = 1.0f;
    for (int s = 0; s < 5; ++s) f[18 + s] = lastScopeProbs_[s];
    f[23] = ind > 0 ? 1.0f : 0.0f;
    f[24] = ((hints.flags & 4) && (hints.flags & 2)) ? 1.0f : 0.0f;
    f[25] = (hints.flags & 8) ? 1.0f : 0.0f;
    f[26] = static_cast<float>(lastCycles_) / 4.0f;
}

void Model::fillFeature25(const CursorHints& hints, float* f) const {
    for (int i = 0; i < 25; ++i) f[i] = 0.0f;
    for (int s = 0; s < 5; ++s) f[s] = scopeProbs_[s];
    f[5] = (hints.flags & 1) ? 1.0f : 0.0f;
    f[6] = (hints.flags & 2) ? 1.0f : 0.0f;
    f[7] = (hints.flags & 4) ? 1.0f : 0.0f;
    f[8] = (hints.flags & 8) ? 1.0f : 0.0f;
    int ind = std::max(0, hints.indent);
    f[9] = ind == 0 ? 1.0f : 0.0f;
    f[10] = (ind > 0 && ind <= 4) ? 1.0f : 0.0f;
    f[11] = (ind > 4 && ind <= 8) ? 1.0f : 0.0f;
    f[12] = ind > 8 ? 1.0f : 0.0f;
    int cyc = std::clamp(lastCycles_, 1, 4);
    f[12 + cyc] = 1.0f; // indices 13..16
    float conf = 0.0f;
    for (int s = 0; s < 5; ++s) conf = std::max(conf, scopeProbs_[s]);
    f[17] = conf > 0.5f ? 1.0f : 0.0f;
    f[18] = conf > 0.7f ? 1.0f : 0.0f;
    f[19] = conf > 0.9f ? 1.0f : 0.0f;
    f[20] = (hints.explicitScope >= 1 && hints.explicitScope <= 5) ? 1.0f : 0.0f;
    f[21] = (hints.flags & 16) ? 1.0f : 0.0f;
    f[22] = (hints.flags & 8) ? 1.0f : 0.0f;
    f[23] = ((hints.flags & 2) && !(hints.flags & 1)) ? 1.0f : 0.0f;
    f[24] = 1.0f;
}

void Model::aclForward(const float* h, const CursorHints& hints, bool withAdapters, std::vector<float>& hOut) {
    hOut.assign(h, h + kHidden);
    if (!cfg_.aclEnabled) {
        for (int s = 0; s < kScopes; ++s) scopeProbs_[s] = 0.2f;
        for (int s = 0; s < kScopes; ++s) adapterMix_[s] = 0.2f;
        return;
    }
    // Completion-scope controller.
    float f27[27];
    fillFeature27(hints, f27);
    std::vector<float> in(795);
    for (int i = 0; i < kHidden; ++i) in[i] = h[i];
    for (int i = 0; i < 27; ++i) in[kHidden + i] = f27[i];
    packSigns(in.data(), 795, scopeIn_.data());
    std::vector<float> hid(225);
    matvec(T("acl.scope.w1"), nullptr, scopeIn_.data(), hid.data());
    packSigns(hid.data(), 225, scopeHid_.data());
    std::vector<float> sl(kScopes);
    matvec(T("acl.scope.w2"), nullptr, scopeHid_.data(), sl.data());
    scopeProbs_.assign(sl.begin(), sl.end());
    softmaxInPlace(scopeProbs_.data(), kScopes);
    for (int s = 0; s < kScopes; ++s) lastScopeProbs_[s] = scopeProbs_[s];
    if (!withAdapters) return;

    // Scope-conditioned adapters routed by a learned mixer over the scope choice.
    int best = argmax(scopeProbs_.data(), kScopes);
    for (int w = 0; w < fBits_.size(); ++w) fBits_[w] = 0ULL;
    fBits_[0] = 1ULL << best;
    packSigns(h, kHidden, aclHInBits_.data());
    std::vector<float> r1(112);
    matvec(T("acl.adapter.router1"), nullptr, fBits_.data(), r1.data());
    packSigns(r1.data(), 112, scopeH2In_.data());
    std::vector<float> r2(kScopes);
    matvec(T("acl.adapter.router2"), nullptr, scopeH2In_.data(), r2.data());
    adapterMix_.assign(r2.begin(), r2.end());
    softmaxInPlace(adapterMix_.data(), kScopes);

    for (int s = 0; s < kScopes; ++s) {
        std::string pre = "acl.adapter." + std::to_string(s);
        adapterHIn_[s] = aclHInBits_;
        std::vector<float> d(28);
        matvec(T(pre + ".down"), nullptr, aclHInBits_.data(), d.data());
        packSigns(d.data(), 28, adapterDown_[s].data());
        matvec(T(pre + ".up"), nullptr, adapterDown_[s].data(), y768_.data());
        TRef g = T(pre + ".gate");
        float mix = adapterMix_[s] * 0.25f;
        for (int i = 0; i < kHidden; ++i) {
            float gs = get_bit(params_.words(), g.off + i) ? 1.0f : -1.0f;
            hOut[i] += mix * gs * y768_[i];
        }
    }
}

void Model::outputPath(const float* h, std::vector<float>& hFinal) {
    std::vector<float> cur(h, h + kHidden);
    for (int b = 0; b < 4; ++b) {
        rmsnorm(cur.data(), tmp768_.data(), kHidden);
        packSigns(tmp768_.data(), kHidden, outMixIn_[b].data());
        std::string pre = "out_mix." + std::to_string(b);
        matvec(T(pre), &T(pre + ".b"), outMixIn_[b].data(), y768_.data());
        for (int i = 0; i < kHidden; ++i) cur[i] += 0.25f * y768_[i];
    }
    hFinal = cur;
    packSigns(cur.data(), kHidden, bitsH_.data());

    // Tied factorized output: e128 = emb.up^T * sign(h), logits = codebook * e128.
    TRef up = T("emb.up");
    (void)up;
    float e128f[kEmbDim];
    for (int k = 0; k < kEmbDim; ++k) {
        int c = dot_bin_row(embUpT_.data(), static_cast<uint64_t>(k) * kHidden, bitsH_.data(), kHidden);
        e128f[k] = static_cast<float>(c) / std::sqrt(static_cast<float>(kHidden));
    }
    packSigns(e128f, kEmbDim, e128Bits_.data());
    TRef cb = T("emb.codebook");
    const uint64_t* blob = params_.words();
    const float scale = 1.0f / std::sqrt(static_cast<float>(kEmbDim));
    for (int v = 0; v < kVocab; ++v) {
        int c = dot_bin_row(blob, cb.off + static_cast<uint64_t>(v) * kEmbDim, e128Bits_.data(), kEmbDim);
        logits_[v] = static_cast<float>(c) * scale;
    }
    // Vocabulary-masked softmax (since v1.22.0): with cfg_.vocabMaskHi set, probabilities are
    // normalized over ids [0, lim) and ids >= lim get probability 0, so the NLL, top-1, sampled
    // softmax and evaluation measure the vocabulary the model was given. lim == kVocab is the
    // exact old full-vocab path.
    const int lim = vocabLimit();
    for (int v = 0; v < lim; ++v) probs_[v] = logits_[v];
    softmaxInPlace(probs_.data(), lim);
    for (int v = lim; v < kVocab; ++v) probs_[v] = 0.0f;
}

void Model::mtpForward(const float* h) {
    mtpCached_ = false;
    if (!cfg_.mtpEnabled) return;
    TRef cb = T("emb.codebook");
    const uint64_t* blob = params_.words();
    const float scale = 1.0f / std::sqrt(static_cast<float>(kEmbDim));
    for (int p = 0; p < kMtpPositions; ++p) {
        std::string pre = "mtp." + std::to_string(p + 1) + ".";
        rmsnorm(h, tmp768_.data(), kHidden);
        packSigns(tmp768_.data(), kHidden, mc_[p].hIn.data());
        matvec(T(pre + "down"), nullptr, mc_[p].hIn.data(), gate_.data());
        packSigns(gate_.data(), 780, mc_[p].d.data());
        matvec(T(pre + "up"), &T(pre + "out_bias"), mc_[p].d.data(), y768_.data());
        packSigns(y768_.data(), kEmbDim, mc_[p].e.data());
        float* lg = lastMtpLogits_.data() + static_cast<size_t>(p) * kVocab;
        for (int v = 0; v < kVocab; ++v) {
            int c = dot_bin_row(blob, cb.off + static_cast<uint64_t>(v) * kEmbDim, mc_[p].e.data(), kEmbDim);
            lg[v] = static_cast<float>(c) * scale;
        }
        int top = argmax(lg, kVocab);
        lastMtpTop1_[p] = top;
        // v1.22.1: the reported MTP top-1 metric honours vocabMaskHi; lastMtpTop1_ stays the
        // full-head argmax (the generation draft check re-picks inside [lo, hi) when masked).
        const int lim = vocabLimit();
        lastMtpMetricTop1_[p] = (lim < kVocab) ? argmax(lg, lim) : top;
        // Top-32 logits for draft-quality features and top-1 probability estimate.
        const int K = 32;
        float topVal[K];
        int topId[K];
        for (int i = 0; i < K; ++i) { topVal[i] = -1e9f; topId[i] = 0; }
        for (int v = 0; v < kVocab; ++v) {
            float val = lg[v];
            if (val > topVal[K - 1]) {
                int pos = K - 1;
                while (pos > 0 && val > topVal[pos - 1]) {
                    topVal[pos] = topVal[pos - 1];
                    topId[pos] = topId[pos - 1];
                    pos--;
                }
                topVal[pos] = val;
                topId[pos] = v;
            }
        }
        double z = 0.0;
        for (int i = 0; i < K; ++i) z += std::exp(static_cast<double>(topVal[i] - topVal[0]));
        float tp[K];
        for (int i = 0; i < K; ++i) tp[i] = static_cast<float>(std::exp(static_cast<double>(topVal[i] - topVal[0])) / z);

        // 64 draft-quality features.
        float feat[64];
        for (int i = 0; i < 32; ++i) feat[i] = (i < K) ? tp[i] : 0.0f;
        for (int i = 32; i < 40; ++i) feat[i] = 0.0f;
        int bin = std::clamp(static_cast<int>(tp[0] * 8.0f), 0, 7);
        feat[32 + bin] = 1.0f;
        for (int i = 40; i < 48; ++i) feat[i] = ((topId[i - 40] >> (i - 40)) & 1) ? 1.0f : -1.0f;
        for (int i = 48; i < 56; ++i) feat[i] = std::clamp(tp[0] - tp[i - 48], -1.0f, 1.0f);
        feat[56] = p == 0 ? 1.0f : 0.0f;
        feat[57] = p == 1 ? 1.0f : 0.0f;
        feat[58] = p == 2 ? 1.0f : 0.0f;
        feat[59] = 1.0f;
        feat[60] = 0.5f;
        feat[61] = 0.25f;
        feat[62] = 0.75f;
        feat[63] = 0.125f;

        // 32 acceptance features.
        float acc[32];
        for (int s = 0; s < 5; ++s) acc[s] = lastScopeProbs_[s];
        for (int b = 0; b < 7; ++b) acc[5 + b] = std::tanh(lastBoundLogits_[b]);
        for (int c = 0; c < 4; ++c) acc[12 + c] = (lastCycles_ == c + 1) ? 1.0f : 0.0f;
        acc[16] = engConf_;
        acc[17] = 1.0f - engConf_;
        for (int g = 0; g < 8; ++g) {
            double s = 0.0;
            for (int i = g * 96; i < (g + 1) * 96; ++i) s += h[i];
            acc[18 + g] = static_cast<float>(s / 96.0 * 0.5);
        }
        for (int i = 26; i < 32; ++i) acc[i] = (i % 2 == 0) ? 1.0f : 0.5f;

        std::vector<float> vin(992);
        for (int i = 0; i < kHidden; ++i) vin[i] = h[i];
        for (int i = 0; i < kEmbDim; ++i) vin[kHidden + i] = y768_[i];
        for (int i = 0; i < 64; ++i) vin[kHidden + kEmbDim + i] = feat[i];
        for (int i = 0; i < 32; ++i) vin[kHidden + kEmbDim + 64 + i] = acc[i];
        packSigns(vin.data(), 992, mc_[p].verifyIn.data());
    }
    mtpCached_ = true;
}

// ---------------------------------------------------------------------------
// Forward token
// ---------------------------------------------------------------------------

StepMetrics Model::forwardToken(int tokenId, const CursorHints& hints) {
    const auto t0 = std::chrono::steady_clock::now();
    resetStepAccumulators();
    StepMetrics m;
    if (tokenId < 0) tokenId = 0;
    if (tokenId >= kVocab) tokenId = kVocab - 1;
    pos_++; // pos_ is now current_position + 1; forwardBlock uses curPos = pos_ - 1
    lastHints_ = hints;
    lastHintsValid_ = true;
    mtpCached_ = false;
    const uint64_t* blob = params_.words();

    // Factorized embedding: codebook row (128 bits) -> emb.up (768) -> norm.
    TRef cb = T("emb.codebook");
    uint64_t rowOff = cb.off + static_cast<uint64_t>(tokenId) * kEmbDim;
    bitsEmb_[0] = load64(blob, rowOff);
    bitsEmb_[1] = load64(blob, rowOff + 64);
    matvec(T("emb.up"), nullptr, bitsEmb_.data(), h_.data());
    TRef de = T("domain_emb");
    int dom = std::clamp(hints.domain, 0, kDomains - 1);
    for (int j = 0; j < kHidden; ++j) {
        float s = get_bit(blob, de.off + static_cast<uint64_t>(dom) * kHidden + j) ? 1.0f : -1.0f;
        h_[j] += 0.25f * s;
    }
    rmsnorm(h_.data(), h_.data(), kHidden);

    // Engram retrieval (n-gram + associative) and confidence gate.
    retrieveEngram(tokenId, h_.data());

    // Initial processing blocks (engram-conditioned queries).
    forwardBlock(0, 0, engramEVec_, engramVecValid_);
    forwardBlock(1, 1, engramEVec_, engramVecValid_);

    if (engramVecValid_) {
        for (int j = 0; j < kHidden; ++j) h_[j] += engGateOut_[j] * engConf_;
        rmsnorm(h_.data(), h_.data(), kHidden);
    }

    // Recurrent depth with learned controller (adaptive or fixed).
    static const std::vector<float> kNoVec;
    lastCycles_ = 0;
    if (cfg_.recurrentEnabled) {
        int cycles = 0;
        float lastDelta = 0.0f;
        int maxC = std::clamp(cfg_.maxCycles, 1, kMaxCycles);
        while (cycles < maxC) {
            std::vector<float> before(h_.begin(), h_.begin() + kHidden);
            // Rec0, rec1, rec2 are three shared-parameter blocks in one cycle.
            forwardBlock(2, 2, kNoVec, false);
            forwardBlock(3, 3, kNoVec, false);
            forwardBlock(4, 4, kNoVec, false);
            cycles++;
            float cos = static_cast<float>(cosine(before.data(), h_.data(), kHidden));
            lastDelta = 1.0f - cos;
            if (cycles >= maxC) break;
            if (!cfg_.adaptiveDepth) {
                if (cycles >= std::clamp(cfg_.fixedCycles, 1, kMaxCycles)) break;
                continue;
            }
            float contLogit = controllerForward(h_.data(), cycles, lastDelta, engConf_);
            ctrlDecisions_++;
            if (sigmoid(contLogit) <= 0.5f) break;
        }
        lastCycles_ = cycles;
    } else {
        // Non-recurrent control: one pass through the shared blocks.
        forwardBlock(2, 2, kNoVec, false);
        forwardBlock(3, 3, kNoVec, false);
        forwardBlock(4, 4, kNoVec, false);
        lastCycles_ = 0;
    }

    // Final processing blocks.
    forwardBlock(5, 5, kNoVec, false);
    forwardBlock(6, 6, kNoVec, false);

    // ACL: scope controller + scope-conditioned adapters, then output path.
    std::vector<float> hAdapted;
    aclForward(h_.data(), hints, true, hAdapted);
    outputPath(hAdapted.data(), hiddenFinal_);

    // Boundary predictor.
    if (cfg_.aclEnabled) {
        float f25[25];
        fillFeature25(hints, f25);
        std::vector<float> in(793);
        for (int i = 0; i < kHidden; ++i) in[i] = hiddenFinal_[i];
        for (int i = 0; i < 25; ++i) in[kHidden + i] = f25[i];
        packSigns(in.data(), 793, boundIn_.data());
        std::vector<float> hid(125);
        matvec(T("acl.bound.w1"), nullptr, boundIn_.data(), hid.data());
        packSigns(hid.data(), 125, boundHid_.data());
        boundLogits_.assign(kBoundaryClasses, 0.0f);
        matvec(T("acl.bound.w2"), nullptr, boundHid_.data(), boundLogits_.data());
        for (int b = 0; b < kBoundaryClasses; ++b) lastBoundLogits_[b] = boundLogits_[b];
    } else {
        for (int b = 0; b < kBoundaryClasses; ++b) lastBoundLogits_[b] = 0.0f;
    }

    // Multi-token prediction heads.
    mtpForward(hiddenFinal_.data());

    history_.push_back(tokenId);
    cachesValid_ = true;

    m.cycles = lastCycles_;
    m.engramHits = engHits_;
    m.engramCollisions = engCollisions_;
    m.engramConfidence = engConf_;
    m.top1 = argmax(logits_.data(), vocabLimit());
    m.scopePred = argmax(scopeProbs_.data(), kScopes);
    m.boundaryPred = argmax(lastBoundLogits_, kBoundaryClasses);
    lastStepMs_ = static_cast<uint64_t>(
        std::chrono::duration_cast<std::chrono::microseconds>(std::chrono::steady_clock::now() - t0).count());
    m.ms = static_cast<double>(lastStepMs_) / 1000.0;
    return m;
}

} // namespace ima

