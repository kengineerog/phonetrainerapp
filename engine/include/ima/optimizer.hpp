// Experimental pure 1-bit optimizers for IMA.
//
// All three optimizers keep exactly ONE bit of persistent state per parameter
// (a binary momentum / agreement bit) plus a few scalar layer statistics.
// They never allocate floating-point master weights or momentum buffers.
//
//   IMA-Diode : gradient-sign driven flips. A weight flips when the incoming
//               sign-gradient disagrees with the current bit and a stochastic
//               "diode" conductance (adapted per tensor from sign agreement)
//               passes the proposal. Momentum records the last gradient sign.
//   IMA-PBF   : probabilistic binary flipping with an adaptive threshold. A
//               weight is eligible only when momentum agrees with the new
//               gradient sign; eligible weights flip with probability theta.
//               theta rises after loss regressions and falls after improvements.
//   IMA-SGDAT : adaptive-threshold comparison. Momentum bits are compared with
//               the proposal; the layer threshold is servoed toward a target
//               flip rate so every tensor stays within a compute budget.
//
// These are IMA research variants, not re-implementations of published methods.
#pragma once
#include <cstdint>
#include <string>
#include <vector>

namespace ima {

enum class OptimizerKind : int { Diode = 0, Pbf = 1, Sgdat = 2 };

OptimizerKind optimizerFromString(const std::string& s);
const char* optimizerName(OptimizerKind k);

struct OptimizerStats {
    uint64_t proposals = 0;   // weight bits where the gradient sign disagreed with the weight
    uint64_t flips = 0;
    uint64_t momentumOnes = 0;
    uint64_t momentumBits = 0;
    double conductance = 0.0; // current adaptive threshold of the last tensor
    double meanAbsGrad = 0.0; // momentum density (gradient persistence proxy)
};

class BinaryOptimizer {
public:
    BinaryOptimizer();
    void configure(OptimizerKind kind, int tensorCount);
    OptimizerKind kind() const { return kind_; }

    // Applies one gradient-sign update to a tensor stored at an arbitrary bit
    // offset inside the weight and momentum blobs.
    //   gradWords : word-aligned desired-sign proposal (bit=1 -> desired weight +1)
    // Returns the number of flipped parameters.
    uint64_t updateBlob(uint64_t* wBlob, uint64_t* mBlob, uint64_t bitOffset, uint64_t nbits,
                        const uint64_t* gradWords, int tensorId, uint64_t rng[4],
                        OptimizerStats* stats);

    // Loss feedback used by PBF and SGDAT adaptive thresholds.
    void observeLoss(bool improved, bool regressed);
    void endStep();
    void reset();

    double threshold(int tensorId) const;
    std::vector<float> exportThresholds() const;
    void importThresholds(const std::vector<float>& t);
    // Flips recorded during the most recent updateBlob call for each tensor.
    uint64_t lastFlips(int tensorId) const;
    void beginStep();
    void setBase(int tensorId, float baseTheta);
    float base(int tensorId) const;

private:
    OptimizerKind kind_ = OptimizerKind::Diode;
    std::vector<float> theta_;
    std::vector<float> base_;
    std::vector<float> flipRate_;
    std::vector<float> diode_;
    std::vector<uint64_t> lastFlips_;
    uint64_t step_ = 0;
    uint64_t totalFlips_ = 0;
    uint64_t totalProposals_ = 0;
};

} // namespace ima
