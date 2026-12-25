#include "ima/optimizer.hpp"
#include "ima/bitpack.hpp"
#include <algorithm>
#include <cmath>

namespace ima {

OptimizerKind optimizerFromString(const std::string& s) {
    if (s == "pbf" || s == "PBF" || s == "IMA-PBF") return OptimizerKind::Pbf;
    if (s == "sgdat" || s == "SGDAT" || s == "IMA-SGDAT") return OptimizerKind::Sgdat;
    return OptimizerKind::Diode;
}

const char* optimizerName(OptimizerKind k) {
    switch (k) {
        case OptimizerKind::Diode: return "IMA-Diode";
        case OptimizerKind::Pbf: return "IMA-PBF";
        case OptimizerKind::Sgdat: return "IMA-SGDAT";
    }
    return "IMA-Diode";
}

static inline uint64_t xoshiroNext(uint64_t rng[4]) {
    auto rotl = [](uint64_t x, int k) { return (x << k) | (x >> (64 - k)); };
    const uint64_t result = rotl(rng[1] * 5, 7) * 9;
    const uint64_t t = rng[1] << 17;
    rng[2] ^= rng[0];
    rng[3] ^= rng[1];
    rng[1] ^= rng[2];
    rng[0] ^= rng[3];
    rng[2] ^= t;
    rng[3] = rotl(rng[3], 45);
    return result;
}

// Random mask with density theta: 8 independent lanes of 8 bits. Each lane
// draws a uniform 16-bit number and passes when it is below theta*8*65536, so
// the expected density per parameter bit is exactly theta (8-bit lane granularity).
static inline uint64_t stochasticMask(uint64_t rng[4], float theta) {
    if (theta <= 0.0f) return 0ULL;
    if (theta >= 1.0f) return ~0ULL;
    uint32_t t16 = static_cast<uint32_t>(static_cast<double>(theta) * 65536.0 + 0.5);
    if (t16 >= 65536u) return ~0ULL;
    if (t16 == 0u) t16 = 1u; // keep stochastic exploration alive for tiny nonzero thresholds
    uint64_t hi = xoshiroNext(rng);
    uint64_t lo = xoshiroNext(rng);
    uint64_t spread = 0ULL;
    for (int b = 0; b < 8; ++b) {
        uint32_t u = (static_cast<uint32_t>((hi >> (b * 8)) & 0xFFULL) << 8) |
                     static_cast<uint32_t>((lo >> (b * 8)) & 0xFFULL);
        if (u < t16) spread |= (0xFFULL << (b * 8));
    }
    return spread;
}

BinaryOptimizer::BinaryOptimizer() { configure(OptimizerKind::Diode, 256); }

void BinaryOptimizer::configure(OptimizerKind kind, int tensorCount) {
    kind_ = kind;
    std::vector<float> oldBase = base_;
    theta_.assign(static_cast<size_t>(tensorCount), 0.0f);
    base_.assign(static_cast<size_t>(tensorCount), 1.0f / 512.0f);
    for (int i = 0; i < tensorCount && i < static_cast<int>(oldBase.size()); ++i) base_[static_cast<size_t>(i)] = oldBase[static_cast<size_t>(i)];
    flipRate_.assign(static_cast<size_t>(tensorCount), 0.0f);
    diode_.assign(static_cast<size_t>(tensorCount), 0.0f);
    lastFlips_.assign(static_cast<size_t>(tensorCount), 0ULL);
    step_ = 0;
    totalFlips_ = 0;
    totalProposals_ = 0;
    for (int i = 0; i < tensorCount; ++i) theta_[static_cast<size_t>(i)] = base_[static_cast<size_t>(i)];
}

void BinaryOptimizer::setBase(int tensorId, float baseTheta) {
    if (tensorId < 0 || tensorId >= static_cast<int>(base_.size())) return;
    base_[static_cast<size_t>(tensorId)] = baseTheta;
    theta_[static_cast<size_t>(tensorId)] = baseTheta;
}

float BinaryOptimizer::base(int tensorId) const {
    if (tensorId < 0 || tensorId >= static_cast<int>(base_.size())) return 0.0f;
    return base_[static_cast<size_t>(tensorId)];
}

void BinaryOptimizer::reset() {
    int n = static_cast<int>(theta_.size());
    configure(kind_, n);
}

double BinaryOptimizer::threshold(int tensorId) const {
    if (tensorId < 0 || tensorId >= static_cast<int>(theta_.size())) return 0.0;
    return theta_[static_cast<size_t>(tensorId)];
}

uint64_t BinaryOptimizer::updateBlob(uint64_t* wBlob, uint64_t* mBlob, uint64_t bitOffset,
                                     uint64_t nbits, const uint64_t* gradWords, int tensorId,
                                     uint64_t rng[4], OptimizerStats* stats) {
    if (tensorId < 0 || tensorId >= static_cast<int>(theta_.size())) return 0;
    float theta = theta_[static_cast<size_t>(tensorId)];
    uint64_t flips = 0;
    uint64_t proposals = 0;
    uint64_t momOnes = 0;
    const uint64_t chunks = (nbits + 63) / 64;
    for (uint64_t k = 0; k < chunks; ++k) {
        unsigned len = static_cast<unsigned>(std::min<uint64_t>(64, nbits - k * 64));
        uint64_t mask = (len == 64) ? ~0ULL : ((1ULL << len) - 1ULL);
        uint64_t pos = bitOffset + k * 64;
        uint64_t w = load64(wBlob, pos) & mask;
        uint64_t m = load64(mBlob, pos) & mask;
        uint64_t g = gradWords[k] & mask;
        uint64_t disagree = (~(w ^ g)) & mask;      // weight differs from desired sign
        uint64_t agreeMom = (~(m ^ g)) & mask;      // momentum agrees with desired sign
        proposals += static_cast<uint64_t>(popcount64(disagree));
        uint64_t flip = 0;
        switch (kind_) {
            case OptimizerKind::Diode: {
                uint64_t pass = stochasticMask(rng, theta);
                flip = disagree & pass;
                break;
            }
            case OptimizerKind::Pbf:
            case OptimizerKind::Sgdat: {
                uint64_t pass = stochasticMask(rng, theta);
                flip = disagree & agreeMom & pass;
                break;
            }
        }
        if (flip) {
            store_bits(wBlob, pos, w ^ flip, len);
            flips += static_cast<uint64_t>(popcount64(flip));
        }
        store_bits(mBlob, pos, g, len);
        momOnes += static_cast<uint64_t>(popcount64(g));
    }

    float flipRate = nbits ? static_cast<float>(flips) / static_cast<float>(nbits) : 0.0f;
    float& fr = flipRate_[static_cast<size_t>(tensorId)];
    fr = 0.9f * fr + 0.1f * flipRate;
    switch (kind_) {
        case OptimizerKind::Diode: {
            // Diode conductance: per-tensor base threshold modulated by the sign-disagreement rate.
            float cond = diode_[static_cast<size_t>(tensorId)];
            float proposalRate = nbits ? static_cast<float>(proposals) / static_cast<float>(nbits) : 0.0f;
            cond = 0.99f * cond + 0.01f * proposalRate;
            diode_[static_cast<size_t>(tensorId)] = cond;
            float b = base_[static_cast<size_t>(tensorId)];
            theta = std::clamp(b * (0.5f + cond), b * 0.25f, b * 4.0f);
            theta_[static_cast<size_t>(tensorId)] = theta;
            break;
        }
        case OptimizerKind::Sgdat: {
            // Servo the threshold toward the base flip rate for this tensor.
            float b = base_[static_cast<size_t>(tensorId)];
            float target = 0.5f * b;
            float err = target - flipRate;
            theta = std::clamp(theta + 0.25f * err, b * 0.125f, b * 8.0f);
            theta_[static_cast<size_t>(tensorId)] = theta;
            break;
        }
        case OptimizerKind::Pbf:
            break;
    }
    if (stats) {
        stats->proposals += proposals;
        stats->flips += flips;
        stats->momentumOnes += momOnes;
        stats->momentumBits += nbits;
        stats->conductance = theta;
        stats->meanAbsGrad = nbits ? static_cast<double>(momOnes) / static_cast<double>(nbits) : 0.0;
    }
    totalFlips_ += flips;
    totalProposals_ += proposals;
    lastFlips_[static_cast<size_t>(tensorId)] = flips;
    return flips;
}

uint64_t BinaryOptimizer::lastFlips(int tensorId) const {
    if (tensorId < 0 || tensorId >= static_cast<int>(lastFlips_.size())) return 0;
    return lastFlips_[static_cast<size_t>(tensorId)];
}

void BinaryOptimizer::beginStep() {
    std::fill(lastFlips_.begin(), lastFlips_.end(), 0ULL);
}

void BinaryOptimizer::observeLoss(bool improved, bool regressed) {
    if (kind_ != OptimizerKind::Pbf) return;
    // PBF: adaptive threshold. Regressions raise exploration, improvements lower it.
    float mul = improved ? 0.9f : (regressed ? 1.25f : 1.0f);
    if (mul == 1.0f) return;
    for (size_t i = 0; i < theta_.size(); ++i) {
        theta_[i] = std::clamp(theta_[i] * mul, base_[i] * 0.125f, base_[i] * 8.0f);
    }
}

void BinaryOptimizer::endStep() { ++step_; }

std::vector<float> BinaryOptimizer::exportThresholds() const { return theta_; }

void BinaryOptimizer::importThresholds(const std::vector<float>& t) {
    if (t.size() == theta_.size()) theta_ = t;
}

} // namespace ima
