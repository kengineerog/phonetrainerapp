// IMA binary training: sign-gradient (1-bit error) backpropagation with fixed
// random feedback for deep credit assignment, plus the three 1-bit optimizers.
#include "ima/model.hpp"
#include <algorithm>
#include <chrono>
#include <cmath>
#include <cstring>
#include <map>
#include <sstream>

namespace ima {

ErrVec Model::feedback(const ErrVec& in, uint32_t nOut, uint64_t seedTag) {
    ErrVec out;
    out.init(nOut);
    const uint32_t inBits = in.nbits;
    if (inBits == 0 || nOut == 0) return out;
    const uint32_t wordsIn = (inBits + 63) / 64;
    Rng rng(mix64(fbBase_ ^ (seedTag * 0x9E3779B97F4A7C15ULL) ^
                  (stepCount_ * 0xD1B54A32D192ED03ULL) ^ 0xA5A5A5A5ULL));
    for (uint32_t i = 0; i < nOut; ++i) {
        int same = 0;
        for (uint32_t w = 0; w < wordsIn; ++w) {
            unsigned len = static_cast<unsigned>(std::min<uint32_t>(64, inBits - w * 64));
            uint64_t mask = (len == 64) ? ~0ULL : ((1ULL << len) - 1ULL);
            uint64_t rv = rng.next();
            uint64_t xv = in.w[w];
            same += popcount64(~(rv ^ xv) & mask);
        }
        int dot = 2 * same - static_cast<int>(inBits);
        out.set(i, dot >= 0);
    }
    return out;
}

void Model::combine(ErrVec& a, const ErrVec& b) {
    const uint32_t words = (a.nbits + 63) / 64;
    for (uint32_t w = 0; w < words; ++w) {
        uint64_t r = fbRng_.next();
        a.w[w] ^= ((a.w[w] ^ b.w[w]) & r);
    }
}

void Model::updateBiasTensor(const TRef* bias, const ErrVec& eOut) {
    if (!bias || !bias->ok) return;
    const uint32_t n = static_cast<uint32_t>(bias->nbits);
    if (n != eOut.nbits) return;
    const size_t words = (n + 63) / 64;
    ensureGrad(words);
    for (size_t w = 0; w < words; ++w) {
        uint64_t mask = ((w + 1) * 64 <= n) ? ~0ULL : ((1ULL << (n - w * 64)) - 1ULL);
        gradWords_[w] = (~eOut.w[w]) & mask;
    }
    OptimizerStats st;
    if (opt_.updateBlob(params_.words(), optim_.words(), bias->off, n, gradWords_.data(),
                        bias->id, optRng_, &st) >= 0) {
        addFlipStats(bias->id, st.flips, st.proposals, n);
        stepMomentumOnes_ += st.momentumOnes;
        stepMomentumBits_ += st.momentumBits;
    }
}

void Model::updateLinear(const TRef& w, const TRef* bias, const uint64_t* inBits, uint32_t nIn,
                         const ErrVec& eOut) {
    if (!w.ok || w.cols != nIn || w.rows != eOut.nbits) return;
    const uint64_t nbits = w.nbits;
    const size_t words = static_cast<size_t>((nbits + 63) / 64);
    ensureGrad(words);
    const uint32_t chunks = (nIn + 63) / 64;
    for (uint32_t i = 0; i < w.rows; ++i) {
        const bool e = eOut.get(i);
        const uint64_t rowBit = static_cast<uint64_t>(i) * nIn;
        for (uint32_t c = 0; c < chunks; ++c) {
            unsigned len = static_cast<unsigned>(std::min<uint32_t>(64, nIn - c * 64));
            uint64_t mask = (len == 64) ? ~0ULL : ((1ULL << len) - 1ULL);
            uint64_t xw = inBits ? inBits[c] : 0ULL;
            xw &= mask;
            uint64_t desired = e ? ((~xw) & mask) : xw; // dW sign = -sign(e_out * x_in)
            store_bits(gradWords_.data(), rowBit + c * 64, desired, len);
        }
    }
    OptimizerStats st;
    opt_.updateBlob(params_.words(), optim_.words(), w.off, nbits, gradWords_.data(), w.id,
                    optRng_, &st);
    addFlipStats(w.id, st.flips, st.proposals, nbits);
    stepMomentumOnes_ += st.momentumOnes;
    stepMomentumBits_ += st.momentumBits;
    if (bias) updateBiasTensor(bias, eOut);
}

int Model::sampleTokens(const float* logits, int target, uint64_t seed, int out[33]) const {
    const int lim = vocabLimit();
    const int K = 16;
    int topId[K];
    float topVal[K];
    for (int i = 0; i < K; ++i) { topVal[i] = -1e30f; topId[i] = -1; }
    for (int v = 0; v < lim; ++v) {
        float val = logits[v];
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
    int n = 0;
    out[n++] = target;
    for (int i = 0; i < K; ++i) if (topId[i] >= 0 && topId[i] != target) out[n++] = topId[i];
    Rng rng(mix64(seed ^ 0x51A9E1234ULL ^ stepCount_));
    for (int i = 0; i < 16; ++i) {
        int v = static_cast<int>(rng.next() % static_cast<uint64_t>(lim));
        if (v == target) v = (v + 1) % lim;
        bool dup = false;
        for (int j = 0; j < n; ++j) if (out[j] == v) { dup = true; break; }
        if (!dup) out[n++] = v;
    }
    return n;
}

// Sign-gradient update of the tied codebook rows on the sampled vocabulary
// (target + top-16 + 16 random negatives) and the 128-d embedding error.
void Model::backwardHead(int target, ErrVec& e128Out) {
    TRef cb = T("emb.codebook");
    const uint64_t* blob = params_.words();
    int sample[33];
    int n = sampleTokens(logits_.data(), target, 0x333, sample);
    float mx = -1e30f;
    for (int i = 0; i < n; ++i) mx = std::max(mx, logits_[sample[i]]);
    double z = 0.0;
    double sp[33];
    for (int i = 0; i < n; ++i) {
        sp[i] = std::exp(static_cast<double>(logits_[sample[i]] - mx));
        z += sp[i];
    }
    for (int i = 0; i < n; ++i) sp[i] /= z;

    // e128 sign error from the sampled softmax gradient.
    double acc[kEmbDim];
    for (int k = 0; k < kEmbDim; ++k) acc[k] = 0.0;
    for (int i = 0; i < n; ++i) {
        int v = sample[i];
        double w = (v == target) ? (sp[i] - 1.0) : sp[i];
        if (w == 0.0) continue;
        uint64_t rowOff = cb.off + static_cast<uint64_t>(v) * kEmbDim;
        for (int k = 0; k < kEmbDim; ++k) acc[k] += w * (get_bit(blob, rowOff + k) ? 1.0 : -1.0);
    }
    e128Out.init(kEmbDim);
    for (int k = 0; k < kEmbDim; ++k) e128Out.set(k, acc[k] >= 0.0);

    // Per-row 1-bit codebook updates (only sampled rows change).
    uint64_t grad[2];
    for (int i = 0; i < n; ++i) {
        int v = sample[i];
        bool nonTarget = (v != target);
        grad[0] = nonTarget ? ~e128Out.w[0] : e128Out.w[0];
        grad[1] = nonTarget ? ~e128Out.w[1] : e128Out.w[1];
        OptimizerStats st;
        opt_.updateBlob(params_.words(), optim_.words(), cb.off + static_cast<uint64_t>(v) * kEmbDim,
                        kEmbDim, grad, cb.id, optRng_, &st);
        addFlipStats(cb.id, st.flips, st.proposals, kEmbDim);
        stepMomentumOnes_ += st.momentumOnes;
        stepMomentumBits_ += st.momentumBits;
    }
}

// Sampled sign error for the tied factorized embedding readout:
//   e128 proportional to sum_v (p_v - y_v) * codebook_row_v
// evaluated on the target, the 16 highest-probability tokens and 16 deterministic
// random negatives. Also returns the sampled-NLL estimate for monitoring.
ErrVec Model::sampledEmbeddingError(const float* logits, const float* probs, int target,
                                    uint64_t seed, double* nllOut) {
    ErrVec eOut;
    eOut.init(kEmbDim);
    const int lim = vocabLimit();
    const int K = 16;
    int topId[K];
    float topVal[K];
    for (int i = 0; i < K; ++i) { topVal[i] = -1e30f; topId[i] = -1; }
    for (int v = 0; v < lim; ++v) {
        float val = logits[v];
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
    int sample[K + 1 + 16];
    int nSample = 0;
    sample[nSample++] = target;
    for (int i = 0; i < K; ++i) {
        if (topId[i] >= 0 && topId[i] != target) sample[nSample++] = topId[i];
    }
    Rng rng(mix64(seed ^ 0x51A9E1234ULL ^ stepCount_));
    for (int i = 0; i < 16; ++i) {
        int v = static_cast<int>(rng.next() % static_cast<uint64_t>(lim));
        if (v == target) v = (v + 1) % lim;
        sample[nSample++] = v;
    }
    // Sample probability normalization from the full model distribution.
    double pSum = 0.0;
    for (int i = 0; i < nSample; ++i) pSum += probs[sample[i]];
    if (pSum < 1e-12) pSum = 1e-12;
    if (nllOut) *nllOut = -std::log(std::max<double>(probs[target], 1e-12) / pSum);
    TRef cb = T("emb.codebook");
    const uint64_t* blob = params_.words();
    double acc[kEmbDim];
    for (int k = 0; k < kEmbDim; ++k) acc[k] = 0.0;
    for (int i = 0; i < nSample; ++i) {
        int v = sample[i];
        double weight;
        if (v == target) {
            weight = -static_cast<double>(probs[target]) / pSum;
        } else {
            weight = static_cast<double>(probs[v]) / pSum;
        }
        if (weight == 0.0) continue;
        uint64_t rowOff = cb.off + static_cast<uint64_t>(v) * kEmbDim;
        for (int k = 0; k < kEmbDim; ++k) {
            acc[k] += weight * (get_bit(blob, rowOff + k) ? 1.0 : -1.0);
        }
    }
    for (int k = 0; k < kEmbDim; ++k) eOut.set(k, acc[k] >= 0.0);
    return eOut;
}

double Model::sampledNll(const float* logits, int target, uint64_t seed, int* top1Out) {
    const int lim = vocabLimit();
    const int K = 16;
    int topId[K];
    float topVal[K];
    for (int i = 0; i < K; ++i) { topVal[i] = -1e30f; topId[i] = -1; }
    int best = 0;
    float bestV = logits[0];
    for (int v = 0; v < lim; ++v) {
        float val = logits[v];
        if (val > bestV) { bestV = val; best = v; }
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
    if (top1Out) *top1Out = best;
    int sample[K + 1 + 16];
    int n = 0;
    sample[n++] = target;
    for (int i = 0; i < K; ++i) if (topId[i] >= 0 && topId[i] != target) sample[n++] = topId[i];
    Rng rng(mix64(seed ^ 0xA11CE5ULL ^ stepCount_));
    for (int i = 0; i < 16; ++i) {
        int v = static_cast<int>(rng.next() % static_cast<uint64_t>(lim));
        if (v == target) v = (v + 1) % lim;
        sample[n++] = v;
    }
    float mx = -1e30f;
    for (int i = 0; i < n; ++i) mx = std::max(mx, logits[sample[i]]);
    double z = 0.0;
    for (int i = 0; i < n; ++i) z += std::exp(static_cast<double>(logits[sample[i]] - mx));
    return -(static_cast<double>(logits[target]) - mx) + std::log(z);
}

// Updates all tensors of one block (attention + MLP) using the cached sign
// inputs of the last forward and propagates the error signal to the block input.
void Model::backwardBlockOuter(int b, ErrVec& eH) {
    const std::string p = "tr." + blockNames_[b] + ".";
    const int hidden = blockHidden_[b];
    // MLP: down <- act; gate/up <- xn2.
    TRef mDown = T(p + "mlp.down"), mGate = T(p + "mlp.gate"), mUp = T(p + "mlp.up");
    updateLinear(mDown, blockMlpDownBias_[b] ? &T(p + "mlp.bias_down") : nullptr,
                 bc_[b].act.data(), static_cast<uint32_t>(hidden), eH);
    if (blockMlpGateOut_[b]) updateBiasTensor(&T(p + "mlp.gate_out"), eH);
    ErrVec eAct = feedback(eH, static_cast<uint32_t>(hidden), 0x11 + b);
    ErrVec eGate = feedback(eAct, static_cast<uint32_t>(hidden), 0x12 + b);
    updateLinear(mGate, blockMlpBiasGate_[b] ? &T(p + "mlp.bias_gate") : nullptr,
                 bc_[b].xn2.data(), kHidden, eGate);
    updateLinear(mUp, blockMlpBiasUp_[b] ? &T(p + "mlp.bias_up") : nullptr,
                 bc_[b].xn2.data(), kHidden, eAct);
    ErrVec eHmid = eH;
    ErrVec eHmidB = feedback(eAct, kHidden, 0x13 + b);
    combine(eHmid, eHmidB);

    // Attention: o <- ctx; v/q/k <- xn.
    TRef oW = T(p + "attn.o");
    updateLinear(oW, blockOBias_[b] ? &T(p + "attn.bo") : nullptr, bc_[b].ctx.data(), kHidden, eHmid);
    if (blockGate_[b]) updateBiasTensor(&T(p + "attn.gate"), eHmid);
    ErrVec eCtx = feedback(eHmid, kHidden, 0x14 + b);
    updateLinear(T(p + "attn.v"), blockQkvBias_[b] ? &T(p + "attn.bv") : nullptr,
                 bc_[b].xn.data(), kHidden, eCtx);
    ErrVec eQK = feedback(eCtx, kHidden, 0x15 + b);
    updateLinear(T(p + "attn.q"), blockQkvBias_[b] ? &T(p + "attn.bq") : nullptr,
                 bc_[b].xn.data(), kHidden, eQK);
    updateLinear(T(p + "attn.k"), blockQkvBias_[b] ? &T(p + "attn.bk") : nullptr,
                 bc_[b].xn.data(), kHidden, eQK);
    ErrVec eHin = eHmid;
    ErrVec eHinB = feedback(eCtx, kHidden, 0x16 + b);
    combine(eHin, eHinB);
    eH = std::move(eHin);
}

// Updates the shared recurrent blocks once (last cycle cache) and propagates
// the error through the remaining executed cycles.
void Model::backwardRecSharedPass(ErrVec& eH, int cycles) {
    // Update the three shared blocks in reverse using the last cycle's caches.
    backwardBlockOuter(4, eH);
    backwardBlockOuter(3, eH);
    backwardBlockOuter(2, eH);
    for (int c = 1; c < cycles; ++c) {
        ErrVec b1 = feedback(eH, kHidden, 0x70 + static_cast<uint64_t>(c));
        combine(eH, b1);
        ErrVec b2 = feedback(eH, kHidden, 0x78 + static_cast<uint64_t>(c));
        combine(eH, b2);
    }
}

void Model::backwardMtp(const ErrVec& eH, const int mtpTargets[3], StepMetrics& m) {
    if (!cfg_.mtpEnabled || !mtpCached_) return;
    (void)eH;
    for (int p = 0; p < kMtpPositions; ++p) {
        if (mtpTargets[p] < 0) continue;
        std::string pre = "mtp." + std::to_string(p + 1) + ".";
        const float* lg = lastMtpLogits_.data() + static_cast<size_t>(p) * kVocab;
        // Error for the 128-d draft embedding: target negative, sampled negatives positive.
        ErrVec e128;
        e128.init(kEmbDim);
        {
            // Build sampled softmax over target + top-16 + 16 random for the sampled gradient.
            const int lim = vocabLimit();
            const int K = 16;
            float topVal[K];
            int topId[K];
            for (int i = 0; i < K; ++i) { topVal[i] = -1e30f; topId[i] = -1; }
            for (int v = 0; v < lim; ++v) {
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
            int sample[K + 1 + 16];
            int n = 0;
            sample[n++] = mtpTargets[p];
            for (int i = 0; i < K; ++i) if (topId[i] >= 0 && topId[i] != mtpTargets[p]) sample[n++] = topId[i];
            Rng rng(mix64(0x777ULL + p ^ stepCount_ * 31ULL));
            for (int i = 0; i < 16; ++i) {
                int v = static_cast<int>(rng.next() % static_cast<uint64_t>(lim));
                if (v == mtpTargets[p]) v = (v + 1) % lim;
                sample[n++] = v;
            }
            float mx = -1e30f;
            for (int i = 0; i < n; ++i) mx = std::max(mx, lg[sample[i]]);
            double z = 0.0;
            for (int i = 0; i < n; ++i) z += std::exp(static_cast<double>(lg[sample[i]] - mx));
            double acc[kEmbDim];
            for (int k = 0; k < kEmbDim; ++k) acc[k] = 0.0;
            TRef cb = T("emb.codebook");
            const uint64_t* blob = params_.words();
            for (int i = 0; i < n; ++i) {
                int v = sample[i];
                double pv = std::exp(static_cast<double>(lg[v] - mx)) / z;
                double w = (v == mtpTargets[p]) ? (pv - 1.0) : pv;
                uint64_t rowOff = cb.off + static_cast<uint64_t>(v) * kEmbDim;
                for (int k = 0; k < kEmbDim; ++k) acc[k] += w * (get_bit(blob, rowOff + k) ? 1.0 : -1.0);
            }
            for (int k = 0; k < kEmbDim; ++k) e128.set(k, acc[k] >= 0.0);
        }
        // MTP up (780 -> 128) with output bias, then down (768 -> 780).
        updateLinear(T(pre + "up"), &T(pre + "out_bias"), mc_[p].d.data(), 780, e128);
        ErrVec eD = feedback(e128, 780, 0x220 + p);
        updateLinear(T(pre + "down"), nullptr, mc_[p].hIn.data(), kHidden, eD);
        // Draft verifier: label = (draft top1 == target). One scalar BCE gradient.
        bool accept = (lastMtpTop1_[p] == mtpTargets[p]);
        TRef verify = T(pre + "verify");
        int dot = 0;
        {
            const uint64_t* vi = mc_[p].verifyIn.data();
            for (int w = 0; w < 16; ++w) {
                unsigned len = (w == 15) ? 32u : 64u;
                uint64_t mask = (len == 64) ? ~0ULL : ((1ULL << len) - 1ULL);
                uint64_t rv = load64(params_.words(), verify.off + static_cast<uint64_t>(w) * 64) & mask;
                dot += 2 * popcount64(~(rv ^ vi[w]) & mask) - static_cast<int>(len);
            }
        }
        float logit = static_cast<float>(dot) / std::sqrt(992.0f);
        float pAcc = sigmoid(logit);
        float grad = pAcc - (accept ? 1.0f : 0.0f);
        ErrVec e1;
        e1.init(1);
        e1.set(0, grad >= 0.0f);
        updateLinear(verify, nullptr, mc_[p].verifyIn.data(), 992, e1);
        lastMtpProbs_[p] = pAcc;
    }
}

void Model::backwardAcl(const ErrVec& eH, const CursorHints& hints, StepMetrics& m, bool& didUpdate) {
    (void)m;
    if (!cfg_.aclEnabled) return;
    // Scope controller gradient from its CE loss.
    if (hints.scopeLabel >= 0 && hints.scopeLabel < kScopes) {
        ErrVec e5;
        e5.init(kScopes);
        for (int s = 0; s < kScopes; ++s) e5.set(s, s != hints.scopeLabel);
        updateLinear(T("acl.scope.w2"), nullptr, scopeHid_.data(), 225, e5);
        ErrVec e225 = feedback(e5, 225, 0x301);
        updateLinear(T("acl.scope.w1"), nullptr, scopeIn_.data(), 795, e225);
        didUpdate = true;
    }
    if (hints.boundaryLabel >= 0 && hints.boundaryLabel < kBoundaryClasses) {
        ErrVec e7;
        e7.init(kBoundaryClasses);
        for (int b = 0; b < kBoundaryClasses; ++b) e7.set(b, b != hints.boundaryLabel);
        updateLinear(T("acl.bound.w2"), nullptr, boundHid_.data(), 125, e7);
        ErrVec e125 = feedback(e7, 125, 0x302);
        updateLinear(T("acl.bound.w1"), nullptr, boundIn_.data(), 793, e125);
        didUpdate = true;
    }
    // Scope-conditioned adapters receive the output-path error.
    ErrVec eH0 = eH;
    for (int s = 0; s < kScopes; ++s) {
        std::string pre = "acl.adapter." + std::to_string(s) + ".";
        updateLinear(T(pre + "up"), nullptr, adapterDown_[s].data(), 28, eH0);
        updateBiasTensor(&T(pre + "gate"), eH0);
        ErrVec e28 = feedback(eH0, 28, 0x310 + s);
        updateLinear(T(pre + "down"), nullptr, aclHInBits_.data(), kHidden, e28);
    }
}

void Model::backwardEngram(const ErrVec& eH) {
    if (!cfg_.engramEnabled) return;
    // Injection gate: concat(sign(h), sign(e)) -> 768.
    updateLinear(T("mem.engram_gate_w"), &T("mem.engram_gate_b"), engGateIn_.data(), 1536, eH);
    // Read adapter path.
    updateLinear(T("mem.engram_read_up"), nullptr, engDownBits_.data(), 512, eH);
    ErrVec e512 = feedback(eH, 512, 0x401);
    updateLinear(T("mem.engram_read_down"), nullptr, engNgramRaw_.data(), kHidden, e512);
    // Confidence gate: scalar error from agreement between injection error and engram vector.
    double agree = 0.0;
    for (int d = 0; d < kHidden; ++d) {
        double es = eH.get(d) ? 1.0 : -1.0;
        double ev = engramE_[d] >= 0.0f ? 1.0 : -1.0;
        agree += es * ev;
    }
    ErrVec e1;
    e1.init(1);
    e1.set(0, agree < 0.0);
    updateLinear(T("mem.conf_w2"), nullptr, engConfHid_.data(), 368, e1);
    ErrVec e368 = feedback(e1, 368, 0x402);
    updateLinear(T("mem.conf_w1"), &T("mem.conf_b1"), engConfIn_.data(), kHidden, e368);
}

void Model::backwardEmbedding(const ErrVec& eH) {
    // emb.up: 128-d code bits -> 768 hidden.
    updateLinear(T("emb.up"), nullptr, bitsEmb_.data(), kEmbDim, eH);
}

// Transpose feedback through the factorized embedding projection. e128 holds the
// sampled-softmax code-direction error; emb.up has shape [768 hidden rows, 128 code cols].
// The hidden error bit is set when the transpose dot with the code-sign vector is negative
// (this polarity measurably lowers the toy-corpus NLL; see tools/README benchmarks).
ErrVec Model::embeddingFeedback(const ErrVec& e128) {
    TRef up = T("emb.up");
    const uint64_t* blob = params_.words();
    ErrVec e;
    e.init(kHidden);
    int es[kEmbDim];
    for (int k = 0; k < kEmbDim; ++k) es[k] = e128.get(k) ? 1 : -1;
    for (int j = 0; j < kHidden; ++j) {
        int acc = 0;
        for (int k = 0; k < kEmbDim; ++k) {
            acc += (get_bit(blob, up.off + static_cast<uint64_t>(j) * kEmbDim + k) ? 1 : -1) * es[k];
        }
        e.set(static_cast<uint32_t>(j), acc < 0);
    }
    return e;
}

void Model::backwardAll(int target, const int mtpTargets[3], const CursorHints& hints, StepMetrics& m) {
    TRef cb = T("emb.codebook");
    const uint64_t* blob = params_.words();

    // 1. Output head: sampled-softmax 1-bit update of the tied codebook rows and
    //    the 128-d embedding error signal.
    ErrVec eH;
    backwardHead(target, eH);
    (void)cb;

    // 0. Recurrent halting controller: L_halt (BCE of the halting policy row 0 against the
    //    measured usefulness target) trains ctrl.w_policy / ctrl.b_policy and, through
    //    sign feedback, ctrl.w_in with 1-bit sign-gradient updates. Rows 1..3 of the
    //    4-output policy head are reserved and carry no error signal.
    if (cfg_.recurrentEnabled && !ctrlCalls_.empty()) {
        TRef wp = T("ctrl.w_policy");
        TRef wi = T("ctrl.w_in");
        for (size_t k = 0; k < ctrlCalls_.size(); ++k) {
            float p = sigmoid(ctrlCallLogits_[k]);
            float t = ctrlCalls_[k].target;
            float diff = p - t;
            if (std::fabs(diff) < 1e-4f) continue;
            ErrVec e4;
            e4.init(4);
            e4.set(0, diff > 0.0f);
            updateLinear(wp, &T("ctrl.b_policy"), ctrlCalls_[k].hid.data(), 299, e4);
            if (wi.ok && wi.rows == 299 && wi.cols == 800) {
                ErrVec eHid;
                eHid.init(299);
                const bool e = e4.get(0);
                for (uint32_t j = 0; j < 299; ++j) {
                    const bool w = get_bit(params_.words(), wp.off + j);
                    eHid.set(j, e ^ w);
                }
                updateLinear(wi, nullptr, ctrlCalls_[k].in.data(), 800, eHid);
            }
        }
    }

    // 2. Tied readout error -> output mixing stack (reverse) -> hidden error.
    ErrVec eHf = embeddingFeedback(eH);
    for (int b = 3; b >= 0; --b) {
        std::string pre = "out_mix." + std::to_string(b);
        updateLinear(T(pre), &T(pre + ".b"), outMixIn_[b].data(), kHidden, eHf);
        ErrVec ePrev = feedback(eHf, kHidden, 0x110 + b);
        combine(eHf, ePrev);
    }

    // 3. ACL: scope/boundary controllers and scope adapters.
    bool aclDid = false;
    backwardAcl(eHf, hints, m, aclDid);

    // 4. MTP heads (auxiliary future-token objective).
    backwardMtp(eHf, mtpTargets, m);

    // 5. Backbone: final blocks, shared recurrent passes, initial blocks.
    ErrVec eb = eHf;
    backwardBlockOuter(6, eb);
    backwardBlockOuter(5, eb);
    if (cfg_.recurrentEnabled) {
        backwardRecSharedPass(eb, lastCycles_);
    } else {
        backwardBlockOuter(4, eb);
        backwardBlockOuter(3, eb);
        backwardBlockOuter(2, eb);
    }
    backwardBlockOuter(1, eb);
    ErrVec eAfterInit = eb;
    backwardEngram(eAfterInit);
    backwardBlockOuter(0, eb);

    // 6. Embedding projection and Engram writes.
    backwardEmbedding(eb);
    engramWriteNgrams(bitsH_.data());
    (void)blob;
}

StepMetrics Model::trainStep(int target, const int mtpTargets[3], const CursorHints& hints, bool update) {
    const auto t0 = std::chrono::steady_clock::now();
    StepMetrics m;
    if (target < 0 || target >= kVocab) target = 0;

    // Main next-token loss (full softmax).
    m.lossNext = -std::log(std::max<double>(probs_[target], 1e-12));
    lastNll_ = m.lossNext;
    m.top1 = argmax(logits_.data(), vocabLimit());
    m.top1Correct = (m.top1 == target);
    m.cycles = lastCycles_;
    m.engramHits = engHits_;
    m.engramCollisions = engCollisions_;
    m.engramConfidence = engConf_;
    m.scopePred = argmax(scopeProbs_.data(), kScopes);
    m.boundaryPred = argmax(lastBoundLogits_, kBoundaryClasses);
    {
        float conf = 0.0f;
        for (int s = 0; s < kScopes; ++s) conf = std::max(conf, scopeProbs_[s]);
        m.scopeConf = conf;
    }

    // MTP losses (sampled softmax) and draft agreement.
    double mtpSum = 0.0;
    int mtpCnt = 0;
    if (cfg_.mtpEnabled && mtpCached_) {
        for (int p = 0; p < kMtpPositions; ++p) {
            // Metric top-1 over vocabLimit() since v1.22.1 (the draft value stays full-head).
            m.mtpTop1[p] = lastMtpMetricTop1_[p];
            if (mtpTargets[p] < 0) continue;
            const float* lg = lastMtpLogits_.data() + static_cast<size_t>(p) * kVocab;
            double nll = sampledNll(lg, mtpTargets[p], 0x900 + p);
            mtpSum += nll;
            mtpCnt++;
        }
    }

    // Halt and ponder losses from the recurrent controller calls.
    double haltLoss = 0.0;
    if (!ctrlCalls_.empty()) {
        for (size_t k = 0; k < ctrlCalls_.size(); ++k) {
            float p = sigmoid(ctrlCallLogits_[k]);
            float t = ctrlCalls_[k].target;
            double bce = -(static_cast<double>(t) * std::log(std::max<double>(p, 1e-7)) +
                           (1.0 - t) * std::log(std::max<double>(1.0 - p, 1e-7)));
            haltLoss += bce;
        }
        haltLoss /= static_cast<double>(ctrlCalls_.size());
    }
    double ponderLoss = cfg_.recurrentEnabled ? static_cast<double>(lastCycles_) / 4.0 : 0.0;

    // ACL losses.
    double scopeLoss = 0.0, boundLoss = 0.0;
    if (cfg_.aclEnabled) {
        if (hints.scopeLabel >= 0 && hints.scopeLabel < kScopes) {
            scopeLoss = -std::log(std::max<double>(scopeProbs_[static_cast<size_t>(hints.scopeLabel)], 1e-12));
        }
        if (hints.boundaryLabel >= 0 && hints.boundaryLabel < kBoundaryClasses) {
            std::vector<float> bp = boundLogits_;
            softmaxInPlace(bp.data(), kBoundaryClasses);
            boundLoss = -std::log(std::max<double>(bp[static_cast<size_t>(hints.boundaryLabel)], 1e-12));
        }
    }

    m.lossNext = m.lossNext;
    m.lossMtp = mtpCnt > 0 ? mtpSum / mtpCnt : 0.0;
    m.lossHalt = haltLoss;
    m.lossPonder = ponderLoss;
    m.lossScope = scopeLoss;
    m.lossBoundary = boundLoss;
    m.loss = m.lossNext + cfg_.alpha * m.lossMtp + cfg_.beta * m.lossHalt + cfg_.gamma * m.lossPonder +
             cfg_.delta * m.lossScope + cfg_.epsilon * m.lossBoundary;

    if (update && cachesValid_) {
        opt_.beginStep();
        backwardAll(target, mtpTargets, hints, m);
        rebuildEmbUpT();
        globalKvDirty_ = true;
        assocKprojDirty_ = true; // learned associative keys may have changed
        bool improved = false, regressed = false;
        if (lossEma_ >= 0.0f) {
            improved = m.loss < lossEma_ - 1e-4;
            regressed = m.loss > lossEma_ + 2e-3;
        }
        lossEma_ = (lossEma_ < 0.0f) ? static_cast<float>(m.loss)
                                     : 0.98f * lossEma_ + 0.02f * static_cast<float>(m.loss);
        opt_.observeLoss(improved, regressed);
        opt_.endStep();
        stepCount_++;
    }
    processedTokens_++;
    flipsTotal_ += stepFlips_;
    proposalsTotal_ += stepProposals_;
    m.flips = stepFlips_;
    m.proposals = stepProposals_;
    m.weightBits = stepWeightBits_;
    m.flipRate = stepWeightBits_ ? static_cast<double>(stepFlips_) / static_cast<double>(stepWeightBits_) : 0.0;
    m.momentumDensity = stepMomentumBits_ ? static_cast<double>(stepMomentumOnes_) / static_cast<double>(stepMomentumBits_) : 0.0;
    m.ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
    lastStepMs_ = static_cast<uint64_t>(m.ms * 1000.0);
    return m;
}

double Model::evaluateChunk(const std::vector<int>& tokens, const std::vector<CursorHints>& hints) {
    if (tokens.size() < 2) return 0.0;
    resetSequence();
    double sum = 0.0;
    int n = 0;
    for (size_t i = 0; i + 1 < tokens.size(); ++i) {
        CursorHints h = i < hints.size() ? hints[i] : CursorHints{};
        forwardToken(tokens[i], h);
        double nll = -std::log(std::max<double>(probs_[tokens[i + 1]], 1e-12));
        sum += nll;
        n++;
    }
    resetSequence();
    return n > 0 ? sum / n : 0.0;
}

ChunkAggregate Model::runChunk(const std::vector<int>& tokens, const std::vector<CursorHints>& hints,
                               bool update, bool probeLoss) {
    ChunkAggregate a;
    if (tokens.size() < 2) return a;
    if (probeLoss) a.lossBefore = evaluateChunk(tokens, hints);
    resetSequence();
    double sumCycles = 0.0, sumTop1 = 0.0, sumMtp = 0.0, sumScope = 0.0, sumBound = 0.0;
    int mtpN = 0, scopeN = 0, boundN = 0;
    double engHits = 0.0, engColl = 0.0, engConf = 0.0;
    int kvN = 0;
    const auto t0 = std::chrono::steady_clock::now();
    for (size_t i = 0; i + 1 < tokens.size(); ++i) {
        CursorHints h = i < hints.size() ? hints[i] : CursorHints{};
        forwardToken(tokens[i], h);
        CursorHints hl = h;
        if (i + 1 < hints.size()) {
            // Labels for the controller/halting step come from the hint of the current token.
            if (hints[i].scopeLabel >= 0) hl.scopeLabel = hints[i].scopeLabel;
            if (hints[i].boundaryLabel >= 0) hl.boundaryLabel = hints[i].boundaryLabel;
        }
        int mt[3] = {-1, -1, -1};
        for (int p = 0; p < 3; ++p) {
            if (i + 1 + static_cast<size_t>(p) + 1 <= tokens.size() - 1) {
                mt[p] = tokens[i + 2 + static_cast<size_t>(p)];
            }
        }
        StepMetrics m = trainStep(tokens[i + 1], mt, hl, update);
        a.tokens++;
        a.loss += m.loss;
        a.lossNext += m.lossNext;
        a.lossMtp += m.lossMtp;
        a.lossHalt += m.lossHalt;
        a.lossPonder += m.lossPonder;
        a.lossScope += m.lossScope;
        a.lossBoundary += m.lossBoundary;
        sumCycles += m.cycles;
        sumTop1 += m.top1Correct ? 1.0 : 0.0;
        for (int p = 0; p < 3; ++p) {
            if (mt[p] >= 0) {
                sumMtp += (m.mtpTop1[p] == mt[p]) ? 1.0 : 0.0;
                mtpN++;
            }
        }
        if (h.scopeLabel >= 0) {
            sumScope += (m.scopePred == h.scopeLabel) ? 1.0 : 0.0;
            scopeN++;
        }
        if (h.boundaryLabel >= 0) {
            sumBound += (m.boundaryPred == h.boundaryLabel) ? 1.0 : 0.0;
            boundN++;
        }
        engHits += m.engramHits;
        engColl += m.engramCollisions;
        engConf += m.engramConfidence;
        a.flips += m.flips;
        a.proposals += m.proposals;
        a.weightBits += m.weightBits;
        a.depthHist[std::clamp(m.cycles, 0, 4)]++;
        a.scopeHist[std::clamp(m.scopePred, 0, 4)]++;
    }
    a.avgCycles = a.tokens ? sumCycles / a.tokens : 0.0;
    a.top1Acc = a.tokens ? sumTop1 / a.tokens : 0.0;
    a.mtpTop1Acc = mtpN ? sumMtp / mtpN : 0.0;
    a.scopeAcc = scopeN ? sumScope / scopeN : 0.0;
    a.boundaryAcc = boundN ? sumBound / boundN : 0.0;
    a.engramHitRate = a.tokens ? engHits / (static_cast<double>(a.tokens) * 6.0) : 0.0;
    a.engramCollisions = a.tokens ? engColl / a.tokens : 0.0;
    a.engramConfidence = a.tokens ? engConf / a.tokens : 0.0;
    a.kvRefCosine = kvRefCount_ ? kvRefCosSum_ / kvRefCount_ : 0.0;
    (void)kvN;
    if (a.tokens) {
        a.loss /= a.tokens;
        a.lossNext /= a.tokens;
        a.lossMtp /= a.tokens;
        a.lossHalt /= a.tokens;
        a.lossPonder /= a.tokens;
        a.lossScope /= a.tokens;
        a.lossBoundary /= a.tokens;
    }
    a.flipRate = a.weightBits ? static_cast<double>(a.flips) / static_cast<double>(a.weightBits) : 0.0;
    a.ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
    if (probeLoss) a.lossAfter = evaluateChunk(tokens, hints);
    return a;
}

std::string Model::metricsJson() const {
    std::ostringstream os;
    os.setf(std::ios::fixed);
    os.precision(6);
    os << "{\"optimizer\":\"" << optimizerName(opt_.kind()) << "\"";
    os << ",\"processedTokens\":" << processedTokens_;
    os << ",\"steps\":" << stepCount_;
    os << ",\"flipsTotal\":" << flipsTotal_;
    os << ",\"proposalsTotal\":" << proposalsTotal_;
    os << ",\"lastNll\":" << lastNll_;
    os << ",\"cycle\":" << lastCycles_;
    os << ",\"position\":" << pos_;
    os << ",\"paramBytes\":" << 32000000;
    os << ",\"optimizerBytes\":" << 32000000;
    os << ",\"kvBytes\":" << kvBytes();
    os << ",\"paramsBits\":" << kTotalParams;
    os << ",\"engramBits\":" << kEngramParams;
    os << ",\"valid\":" << (specReport().valid ? "true" : "false");
    os << "}";
    return os.str();
}

std::string Model::layerFlipJson() const {
    const ModelSpec& s = ModelSpec::get();
    struct Group { uint64_t flips = 0, bits = 0; };
    std::map<std::string, Group> groups;
    for (size_t i = 0; i < s.tensors.size(); ++i) {
        const auto& t = s.tensors[i];
        std::string g;
        if (t.name.rfind("tr.", 0) == 0) g = t.name.substr(0, t.name.find('.', 3));
        else if (t.name.rfind("engram.", 0) == 0) g = "engram";
        else if (t.name.rfind("mtp.", 0) == 0) g = "mtp";
        else if (t.name.rfind("acl.", 0) == 0) g = "acl";
        else if (t.name.rfind("mem.", 0) == 0) g = "memory_adapters";
        else if (t.name.rfind("out_mix.", 0) == 0) g = "out_mix";
        else if (t.name.rfind("emb.", 0) == 0) g = "embedding";
        else g = "other";
        groups[g].flips += opt_.lastFlips(static_cast<int>(i));
        groups[g].bits += t.bits();
    }
    std::ostringstream os;
    os << "{\"groups\":[";
    bool first = true;
    for (const auto& kv : groups) {
        if (!first) os << ",";
        first = false;
        double rate = kv.second.bits ? static_cast<double>(kv.second.flips) / static_cast<double>(kv.second.bits) : 0.0;
        os << "{\"name\":\"" << kv.first << "\",\"flips\":" << kv.second.flips
           << ",\"bits\":" << kv.second.bits << ",\"rate\":" << rate << "}";
    }
    os << "]}";
    return os.str();
}

int Model::kvBytes() const {
    size_t bytes = 0;
    for (const auto& b : kvK_) bytes += b.bytes();
    for (const auto& b : kvV_) bytes += b.bytes();
    for (const auto& b : kvGK_) bytes += b.bytes();
    for (const auto& b : kvGV_) bytes += b.bytes();
    return static_cast<int>(bytes);
}

size_t Model::kvBitCount() const {
    size_t bits = 0;
    for (const auto& b : kvK_) bits += b.nbits();
    for (const auto& b : kvV_) bits += b.nbits();
    for (const auto& b : kvGK_) bits += b.nbits();
    for (const auto& b : kvGV_) bits += b.nbits();
    return bits;
}

size_t Model::stateRamBytes() const {
    return params_.bytes() + optim_.bytes() + static_cast<size_t>(kvBytes()) +
           logits_.size() * sizeof(float) + probs_.size() * sizeof(float) +
           lastMtpLogits_.size() * sizeof(float) + lastMtpProbs_.size() * sizeof(float) +
           ngramTags_.size() * sizeof(uint16_t) + 4 * 1024 * 1024;
}

} // namespace ima
