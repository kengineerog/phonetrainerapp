// Atomic binary checkpointing for IMA: weights, binary optimizer state, binary
// KV cache, Engram index metadata and integrity manifests (SHA-256).
#include "ima/model.hpp"
#include <cstdio>
#include <cstring>
#include <filesystem>
#include <fstream>
#include <iomanip>
#include <sstream>

#ifdef _WIN32
#include <io.h>
#include <fcntl.h>
#else
#include <fcntl.h>
#include <unistd.h>
#endif

namespace ima {

namespace {

// --- Compact SHA-256 (FIPS 180-4) -----------------------------------------
struct Sha256 {
    uint32_t h[8] = {0x6a09e667, 0xbb67ae85, 0x3c6ef372, 0xa54ff53a,
                     0x510e527f, 0x9b05688c, 0x1f83d9ab, 0x5be0cd19};
    uint64_t total = 0;
    uint8_t buf[64];
    size_t bufLen = 0;

    static inline uint32_t rotr(uint32_t x, int n) { return (x >> n) | (x << (32 - n)); }

    void block(const uint8_t* p) {
        static const uint32_t K[64] = {
            0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
            0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
            0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
            0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
            0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
            0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
            0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
            0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2};
        uint32_t w[64];
        for (int i = 0; i < 16; ++i) {
            w[i] = (static_cast<uint32_t>(p[i * 4]) << 24) | (static_cast<uint32_t>(p[i * 4 + 1]) << 16) |
                   (static_cast<uint32_t>(p[i * 4 + 2]) << 8) | static_cast<uint32_t>(p[i * 4 + 3]);
        }
        for (int i = 16; i < 64; ++i) {
            uint32_t s0 = rotr(w[i - 15], 7) ^ rotr(w[i - 15], 18) ^ (w[i - 15] >> 3);
            uint32_t s1 = rotr(w[i - 2], 17) ^ rotr(w[i - 2], 19) ^ (w[i - 2] >> 10);
            w[i] = w[i - 16] + s0 + w[i - 7] + s1;
        }
        uint32_t a = h[0], b = h[1], c = h[2], d = h[3], e = h[4], f = h[5], g = h[6], hh = h[7];
        for (int i = 0; i < 64; ++i) {
            uint32_t S1 = rotr(e, 6) ^ rotr(e, 11) ^ rotr(e, 25);
            uint32_t ch = (e & f) ^ (~e & g);
            uint32_t t1 = hh + S1 + ch + K[i] + w[i];
            uint32_t S0 = rotr(a, 2) ^ rotr(a, 13) ^ rotr(a, 22);
            uint32_t maj = (a & b) ^ (a & c) ^ (b & c);
            uint32_t t2 = S0 + maj;
            hh = g; g = f; f = e; e = d + t1; d = c; c = b; b = a; a = t1 + t2;
        }
        h[0] += a; h[1] += b; h[2] += c; h[3] += d; h[4] += e; h[5] += f; h[6] += g; h[7] += hh;
    }

    void update(const uint8_t* data, size_t len) {
        total += len;
        while (len > 0) {
            size_t take = std::min(len, 64 - bufLen);
            std::memcpy(buf + bufLen, data, take);
            bufLen += take;
            data += take;
            len -= take;
            if (bufLen == 64) { block(buf); bufLen = 0; }
        }
    }

    std::string hex() {
        uint64_t bits = total * 8;
        uint8_t pad = 0x80;
        update(&pad, 1);
        uint8_t zero = 0;
        while (bufLen != 56) update(&zero, 1);
        uint8_t lenBytes[8];
        for (int i = 0; i < 8; ++i) lenBytes[i] = static_cast<uint8_t>(bits >> (56 - i * 8));
        update(lenBytes, 8);
        std::ostringstream os;
        for (int i = 0; i < 8; ++i) os << std::hex << std::setw(8) << std::setfill('0') << h[i];
        return os.str();
    }
};

std::string sha256File(const std::filesystem::path& p) {
    std::ifstream f(p, std::ios::binary);
    if (!f) return "";
    Sha256 s;
    std::vector<char> buf(1 << 16);
    while (f) {
        f.read(buf.data(), static_cast<std::streamsize>(buf.size()));
        std::streamsize n = f.gcount();
        if (n > 0) s.update(reinterpret_cast<const uint8_t*>(buf.data()), static_cast<size_t>(n));
    }
    return s.hex();
}

bool writeFileAtomic(const std::filesystem::path& path, const void* data, size_t size) {
    std::filesystem::path tmp = path;
    tmp += ".tmp";
    {
        std::ofstream f(tmp, std::ios::binary | std::ios::trunc);
        if (!f) return false;
        f.write(reinterpret_cast<const char*>(data), static_cast<std::streamsize>(size));
        f.flush();
        if (!f) return false;
    }
#ifndef _WIN32
    {
        int fd = ::open(tmp.c_str(), O_RDONLY);
        if (fd >= 0) { ::fsync(fd); ::close(fd); }
    }
#else
    {
        int fd = _open(tmp.string().c_str(), _O_RDONLY | _O_BINARY);
        if (fd >= 0) { _commit(fd); _close(fd); }
    }
#endif
    std::error_code ec;
    std::filesystem::rename(tmp, path, ec);
    if (ec) {
        std::filesystem::remove(path, ec);
        ec.clear();
        std::filesystem::rename(tmp, path, ec);
    }
    return !ec;
}

} // namespace

bool Model::saveCheckpoint(const std::string& dir, const std::string& tag, std::string* error) {
    namespace fs = std::filesystem;
    std::error_code ec;
    fs::path root(dir);
    fs::create_directories(root, ec);
    if (ec) {
        if (error) *error = "cannot create checkpoint directory: " + ec.message();
        return false;
    }
    // Invalidate any old manifest first so a crash mid-write cannot look complete.
    fs::remove(root / "manifest.sha256", ec);

    if (!writeFileAtomic(root / "weights.bin", params_.raw(), 32000000)) {
        if (error) *error = "failed to write weights.bin";
        return false;
    }
    if (!writeFileAtomic(root / "optimizer.bin", optim_.raw(), 32000000)) {
        if (error) *error = "failed to write optimizer.bin";
        return false;
    }

    // Binary KV cache (local + global summary caches).
    {
        std::vector<uint8_t> kv;
        auto append = [&](const BitBlob& b) {
            size_t bytes = static_cast<size_t>((b.nbits() + 7) / 8);
            size_t base = kv.size();
            kv.resize(base + bytes);
            std::memcpy(kv.data() + base, b.raw(), bytes);
        };
        for (const auto& b : kvK_) append(b);
        for (const auto& b : kvV_) append(b);
        for (const auto& b : kvGK_) append(b);
        for (const auto& b : kvGV_) append(b);
        if (!writeFileAtomic(root / "kv.bin", kv.data(), kv.size())) {
            if (error) *error = "failed to write kv.bin";
            return false;
        }
    }

    // Engram index metadata (non-learned 16-bit fingerprints) + optimizer thresholds.
    {
        std::vector<uint8_t> idx(8 + ngramTags_.size() * 2);
        std::memcpy(idx.data(), "IMAEIDX1", 8);
        std::memcpy(idx.data() + 8, ngramTags_.data(), ngramTags_.size() * 2);
        if (!writeFileAtomic(root / "engram_index.bin", idx.data(), idx.size())) {
            if (error) *error = "failed to write engram_index.bin";
            return false;
        }
        std::vector<float> th = opt_.exportThresholds();
        std::vector<uint8_t> meta(8 + th.size() * 4);
        std::memcpy(meta.data(), "IMAOPTM1", 8);
        if (!th.empty()) std::memcpy(meta.data() + 8, th.data(), th.size() * 4);
        if (!writeFileAtomic(root / "optimizer_meta.bin", meta.data(), meta.size())) {
            if (error) *error = "failed to write optimizer_meta.bin";
            return false;
        }
    }

    // Human-readable state metadata.
    {
        std::ostringstream js;
        js << "{\"format\":\"IMA-CKPT-1\"";
        js << ",\"tag\":\"" << tag << "\"";
        js << ",\"optimizer\":\"" << optimizerName(opt_.kind()) << "\"";
        js << ",\"processedTokens\":" << processedTokens_;
        js << ",\"steps\":" << stepCount_;
        js << ",\"flipsTotal\":" << flipsTotal_;
        js << ",\"lastNll\":" << (lastNll_ > 0.0 ? lastNll_ : 0.0);
        js << ",\"lastCycles\":" << lastCycles_;
        js << ",\"position\":" << pos_;
        js << ",\"paramBits\":" << kTotalParams;
        js << ",\"engramBits\":" << kEngramParams;
        js << ",\"weightsBytes\":32000000,\"optimizerBytes\":32000000";
        js << ",\"kvBytes\":" << kvBytes();
        js << ",\"vocab\":256000,\"hidden\":768,\"heads\":12,\"headDim\":64}";
        std::string s = js.str();
        if (!writeFileAtomic(root / "state.json", s.data(), s.size())) {
            if (error) *error = "failed to write state.json";
            return false;
        }
    }

    // Integrity manifest is written last: its presence marks a complete checkpoint.
    {
        const char* files[] = {"weights.bin", "optimizer.bin", "kv.bin", "engram_index.bin",
                               "optimizer_meta.bin", "state.json"};
        std::ostringstream mf;
        for (const char* f : files) {
            std::string h = sha256File(root / f);
            if (h.empty()) {
                if (error) *error = std::string("failed to hash ") + f;
                return false;
            }
            mf << h << "  " << f << "\n";
        }
        std::string s = mf.str();
        if (!writeFileAtomic(root / "manifest.sha256", s.data(), s.size())) {
            if (error) *error = "failed to write manifest.sha256";
            return false;
        }
    }
    return true;
}

bool Model::loadCheckpoint(const std::string& dir, std::string* error) {
    namespace fs = std::filesystem;
    fs::path root(dir);
    auto fail = [&](const std::string& msg) {
        if (error) *error = msg;
        return false;
    };
    std::ifstream mf(root / "manifest.sha256");
    if (!mf) return fail("manifest missing: checkpoint is incomplete");
    std::string line;
    int checked = 0;
    while (std::getline(mf, line)) {
        if (line.size() < 68) continue;
        std::string expected = line.substr(0, 64);
        std::string name = line.substr(66);
        while (!name.empty() && (name.back() == '\r' || name.back() == '\n')) name.pop_back();
        std::string actual = sha256File(root / name);
        if (actual.empty()) return fail("missing checkpoint file: " + name);
        if (actual != expected) return fail("integrity check failed for " + name);
        checked++;
    }
    if (checked < 6) return fail("manifest incomplete");

    auto readBlob = [&](const char* name, void* dst, size_t size) -> bool {
        std::ifstream f(root / name, std::ios::binary);
        if (!f) return false;
        f.read(reinterpret_cast<char*>(dst), static_cast<std::streamsize>(size));
        return static_cast<size_t>(f.gcount()) == size;
    };
    if (!readBlob("weights.bin", params_.raw(), 32000000)) return fail("cannot read weights.bin");
    if (!readBlob("optimizer.bin", optim_.raw(), 32000000)) return fail("cannot read optimizer.bin");
    // Guard words stay zero.
    {
        uint64_t words = (kTotalParams + 63) / 64;
        params_.words()[words] = 0;
        params_.words()[words + 1] = 0;
        optim_.words()[words] = 0;
        optim_.words()[words + 1] = 0;
    }

    {
        std::vector<uint8_t> kv(kvBytes());
        if (!readBlob("kv.bin", kv.data(), kv.size())) return fail("cannot read kv.bin");
        size_t off = 0;
        auto load = [&](std::vector<BitBlob>& blobs) {
            for (auto& b : blobs) {
                size_t bytes = static_cast<size_t>((b.nbits() + 7) / 8);
                std::memcpy(b.raw(), kv.data() + off, bytes);
                off += bytes;
            }
        };
        load(kvK_);
        load(kvV_);
        load(kvGK_);
        load(kvGV_);
    }

    {
        std::vector<uint8_t> idx(8 + ngramTags_.size() * 2);
        if (!readBlob("engram_index.bin", idx.data(), idx.size())) return fail("cannot read engram_index.bin");
        if (std::memcmp(idx.data(), "IMAEIDX1", 8) != 0) return fail("engram index magic mismatch");
        std::memcpy(ngramTags_.data(), idx.data() + 8, ngramTags_.size() * 2);
    }
    {
        std::vector<uint8_t> meta(8 + tref_.size() * 4);
        if (!readBlob("optimizer_meta.bin", meta.data(), meta.size())) return fail("cannot read optimizer_meta.bin");
        if (std::memcmp(meta.data(), "IMAOPTM1", 8) == 0) {
            std::vector<float> th(tref_.size());
            std::memcpy(th.data(), meta.data() + 8, th.size() * 4);
            opt_.importThresholds(th);
        }
    }
    // Restore run counters from state.json (informational; weights come only from the verified blobs).
    {
        std::ifstream sf(root / "state.json");
        if (sf) {
            std::string s;
            std::getline(sf, s, '\0');
            auto num = [&](const char* key, uint64_t dflt) -> uint64_t {
                std::string pat = std::string("\"") + key + "\"";
                size_t p = s.find(pat);
                if (p == std::string::npos) return dflt;
                p = s.find(':', p + pat.size());
                if (p == std::string::npos) return dflt;
                ++p;
                while (p < s.size() && (s[p] == ' ' || s[p] == '\t')) ++p;
                uint64_t v = 0;
                bool any = false;
                for (; p < s.size() && s[p] >= '0' && s[p] <= '9'; ++p) {
                    v = v * 10 + static_cast<uint64_t>(s[p] - '0');
                    any = true;
                }
                return any ? v : dflt;
            };
            processedTokens_ = num("processedTokens", processedTokens_);
            stepCount_ = num("steps", stepCount_);
            flipsTotal_ = num("flipsTotal", flipsTotal_);
        }
    }
    rebuildEmbUpT();
    globalKvDirty_ = true;
    assocKprojDirty_ = true;
    resetSequence();
    return true;
}

bool Model::loadWeightsOnly(const std::vector<uint8_t>& weights) {
    if (weights.size() != 32000000) return false;
    std::memcpy(params_.raw(), weights.data(), 32000000);
    uint64_t words = (kTotalParams + 63) / 64;
    params_.words()[words] = 0;
    params_.words()[words + 1] = 0;
    std::fill(optim_.words(), optim_.words() + optim_.wordCount(), 0ULL);
    std::fill(ngramTags_.begin(), ngramTags_.end(), 0);
    rebuildEmbUpT();
    assocKprojDirty_ = true;
    resetSequence();
    return true;
}

} // namespace ima
