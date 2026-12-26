// IMA RE-256 binary model: recurrent-depth binary transformer with hybrid
// attention, Engram memory, multi-token prediction and adaptive completion
// length controllers. All persistent model, optimizer and KV state is one bit
// per element; floating point is used only for transient arithmetic.
#pragma once
#include "ima/bitpack.hpp"
#include "ima/rng.hpp"
#include "ima/spec.hpp"
#include "ima/optimizer.hpp"
#include <cstdint>
#include <string>
#include <vector>

namespace ima {

struct CursorHints {
    int domain = 0;          // 0..7 domain tag
    int explicitScope = 0;   // 0 = auto, 1..5 explicit scope instruction
    int flags = 0;           // bit0 inWord, bit1 inSentence, bit2 inCodeBlock, bit3 lineStart, bit4 clauseBoundary
    int indent = 0;
    int scopeLabel = -1;     // 0..4 training label, -1 none
    int boundaryLabel = -1;  // 0..6 training label, -1 none
};

enum ScopeKind : int { ScopeWord = 0, ScopePhrase = 1, ScopeSentence = 2, ScopeParagraph = 3, ScopeBlock = 4 };
enum BoundaryKind : int {
    BoundWord = 0, BoundPhrase = 1, BoundSentence = 2, BoundParagraph = 3,
    BoundFunction = 4, BoundClass = 5, BoundBlock = 6
};

struct ModelConfig {
    OptimizerKind optimizer = OptimizerKind::Diode;
    bool engramEnabled = true;
    bool engramNgramEnabled = true;
    bool engramAssocEnabled = true;
    bool recurrentEnabled = true;
    bool adaptiveDepth = true;
    int fixedCycles = 2;
    bool mtpEnabled = true;
    bool aclEnabled = true;
    bool binaryKvCache = true;
    // Vocabulary mask for the loss and the sampled softmax (since v1.22.0): 0 = all kVocab output
    // ids (the old behaviour); 2..kVocab = the softmax, NLL, top-1, sampled negatives and the
    // held-out evaluation use only ids [0, vocabMaskHi). Weights, spec and generation are unchanged.
    int vocabMaskHi = 0;
    // Learning-rate multiplier for the per-tensor flip bases (since v1.23.0): every tensor's base
    // flip probability is multiplied by flipScale (normalized to 0.0625..16; non-finite or <= 0
    // becomes 1.0). 1.0 = the original per-tensor bases, unchanged.
    float flipScale = 1.0f;
    float alpha = 0.5f;
    float beta = 0.05f;
    float gamma = 0.02f;
    float delta = 0.2f;
    float epsilon = 0.2f;
    int maxCycles = kMaxCycles;
};

struct StepMetrics {
    double loss = 0.0;
    double lossNext = 0.0, lossMtp = 0.0, lossHalt = 0.0, lossPonder = 0.0;
    double lossScope = 0.0, lossBoundary = 0.0;
    uint64_t flips = 0, proposals = 0, weightBits = 0;
    double flipRate = 0.0, momentumDensity = 0.0;
    int cycles = 0, top1 = 0;
    bool top1Correct = false;
    int scopePred = 0, boundaryPred = 0;
    double scopeConf = 0.0;
    int mtpTop1[3] = {0, 0, 0};
    int engramHits = 0, engramCollisions = 0;
    double engramConfidence = 0.0;
    double ms = 0.0;
};

struct ChunkAggregate {
    int tokens = 0;
    double loss = 0.0, lossNext = 0.0, lossMtp = 0.0, lossHalt = 0.0;
    double lossPonder = 0.0, lossScope = 0.0, lossBoundary = 0.0;
    double avgCycles = 0.0;
    uint64_t flips = 0, proposals = 0, weightBits = 0;
    double flipRate = 0.0, momentumDensity = 0.0;
    double top1Acc = 0.0, mtpTop1Acc = 0.0;
    double scopeAcc = 0.0, boundaryAcc = 0.0;
    double engramHitRate = 0.0, engramCollisions = 0.0, engramConfidence = 0.0;
    double kvRefCosine = 0.0;
    double ms = 0.0;
    int depthHist[5] = {0, 0, 0, 0, 0};
    int scopeHist[5] = {0, 0, 0, 0, 0};
    double lossBefore = -1.0, lossAfter = -1.0;
};

struct GenerationResult {
    std::vector<int> tokens;
    int scope = 0;
    int boundary = 0;
    int cycles = 0;
    int draftChecks = 0, acceptedDrafts = 0;
    double acceptanceRate = 0.0;
    double ms = 0.0;
    bool stoppedByBoundary = false;
    // Step (number of tokens already generated) at which the ACL boundary check first fired,
    // or -1 when it never fired. Recorded even when stopAtBoundary is off.
    int firstBoundaryStep = -1;
    double scopeConf = 0.0;
};

struct ErrVec {
    std::vector<uint64_t> w;
    uint32_t nbits = 0;
    void init(uint32_t n) {
        nbits = n;
        w.assign((n + 63) / 64, 0ULL);
    }
    void clear() { std::fill(w.begin(), w.end(), 0ULL); }
    bool get(uint32_t i) const { return (w[i >> 6] >> (i & 63)) & 1ULL; }
    void set(uint32_t i, bool v) {
        if (v) w[i >> 6] |= (1ULL << (i & 63)); else w[i >> 6] &= ~(1ULL << (i & 63));
    }
    const uint64_t* data() const { return w.data(); }
    uint64_t* data() { return w.data(); }
};

class Model {
public:
    explicit Model(uint64_t seed = 0x494D4131ULL);
    ~Model();

    const ModelSpec& spec() const { return ModelSpec::get(); }
    const SpecReport& specReport() const { return spec().report; }

    /** Applies cfg. The per-tensor learning-rate bases are re-applied only when the optimizer or
     *  flipScale changes (v1.24.0): BinaryOptimizer::setBase sets theta = base, so re-applying the
     *  same bases on every call would reset the adaptive threshold of a running session. */
    void setConfig(const ModelConfig& cfg);
    const ModelConfig& config() const { return cfg_; }
    /** Output-id limit used by the loss and the sampled softmax: the configured mask or all kVocab ids. */
    int vocabLimit() const { return (cfg_.vocabMaskHi >= 2 && cfg_.vocabMaskHi <= kVocab) ? cfg_.vocabMaskHi : kVocab; }
    /** Base flip probability (learning rate) of tensor [tensorId] after flipScale, for checks/monitoring. */
    float learnBase(int tensorId) const { return opt_.base(tensorId); }
    /** Current adaptive flip threshold of tensor [tensorId] (Diode/PBF/SGDAT); equals the base before any step. */
    float learnThreshold(int tensorId) const { return opt_.threshold(tensorId); }

    void initializeWeights(uint64_t seed);
    void resetSequence();
    void resetOptimizer();

    // Processes one input token at the current position. Updates caches needed by
    // the next trainStep / evaluate and leaves the vocab logits in logits().
    StepMetrics forwardToken(int tokenId, const CursorHints& hints);

    // Computes the full IMA objective against the targets and, when update is
    // true, performs the binary sign-gradient update of all learned tensors.
    StepMetrics trainStep(int target, const int mtpTargets[3], const CursorHints& hints, bool update);

    // Runs a full training chunk over a token sequence (positions 0..n-2).
    ChunkAggregate runChunk(const std::vector<int>& tokens, const std::vector<CursorHints>& hints,
                            bool update, bool probeLoss = false);

    // Evaluates average NLL on a chunk without modifying any state.
    double evaluateChunk(const std::vector<int>& tokens, const std::vector<CursorHints>& hints);

    // Autoregressive completion with ACL scope/boundary control and MTP draft
    // verification. Resets the sequence state first. Greedy picks are masked to
    // [vocabMin, vocabMax); 0/0 means the full 256K output range. With
    // stopAtBoundary false an ACL scope boundary does not end generation (the
    // result still records the step of the first boundary).
    GenerationResult generate(const std::vector<int>& prompt, const CursorHints& hints,
                              int maxNewTokens, int vocabMin = 0, int vocabMax = 0,
                              bool stopAtBoundary = true);

    // Checkpoints (atomic write + integrity verification + crash-safe load).
    bool saveCheckpoint(const std::string& dir, const std::string& tag, std::string* error = nullptr);
    bool loadCheckpoint(const std::string& dir, std::string* error = nullptr);
    bool loadWeightsOnly(const std::vector<uint8_t>& weights);

    // Monitoring helpers.
    std::string metricsJson() const;
    std::string layerFlipJson() const;
    uint64_t processedTokens() const { return processedTokens_; }
    uint64_t stepCount() const { return stepCount_; }
    uint64_t flipsTotal() const { return flipsTotal_; }
    uint64_t proposalsTotal() const { return proposalsTotal_; }
    int currentPosition() const { return pos_; }
    int paramBytes() const { return 32000000; }
    int optimizerBytes() const { return 32000000; }
    int kvBytes() const;
    size_t stateRamBytes() const;
    const float* logits() const { return logits_.data(); }
    const float* probs() const { return probs_.data(); }
    double lastNll() const { return lastNll_; }

    const BitBlob& params() const { return params_; }
    const BitBlob& optimizerState() const { return optim_; }
    const std::vector<uint16_t>& engramTags() const { return ngramTags_; }

    bool kvCacheIsBinary() const { return true; }
    size_t kvBitCount() const;

private:
    struct TRef {
        int id = -1;
        uint32_t rows = 0, cols = 0;
        uint64_t off = 0, nbits = 0;
        float scale = 1.0f;
        bool ok = false;
    };
    struct BlockCache {
        std::vector<uint64_t> xn;   // 768 bits: input to q/k/v
        std::vector<uint64_t> ctx;  // 768 bits: attention context (input to o)
        std::vector<uint64_t> xn2;  // 768 bits: input to mlp gate/up
        std::vector<uint64_t> act;  // h bits: input to mlp down
    };
    struct MtpCache {
        std::vector<uint64_t> hIn;      // 768 bits
        std::vector<uint64_t> d;        // 780 bits
        std::vector<uint64_t> e;        // 128 bits
        std::vector<uint64_t> verifyIn; // 992 bits
    };
    struct CtrlCall {
        std::vector<uint64_t> in;   // 800 bits
        std::vector<uint64_t> hid;  // 299 bits
        float target = 0.0f;        // halting target (continue usefulness)
    };

    const TRef& T(const std::string& name);
    void buildTensorRefs();

    // arithmetic helpers
    void rmsnorm(const float* x, float* y, int n) const;
    void matvec(const TRef& w, const TRef* bias, const uint64_t* xBits, float* out) const;
    static void packSigns(const float* x, int n, uint64_t* out);
    void rebuildEmbUpT();
    void prepareGlobalKv();
    static float silu(float x) { return x / (1.0f + std::exp(-x)); }
    static float sigmoid(float x) { return 1.0f / (1.0f + std::exp(-x)); }
    int argmax(const float* v, int n) const;
    double logSumExp(const float* v, int n) const;
    double softmaxInPlace(float* v, int n) const;
    static double cosine(const float* a, const float* b, int n);

    // forward sub-modules
    void forwardBlock(int kvLayer, int blockIdx, const std::vector<float>& engramVec, bool useEngramCond);
    void retrieveEngram(int tokenId, const float* hEmbed);
    void engramWriteNgrams(const uint64_t* targetBits);
    float controllerForward(const float* h, int cyclesDone, float lastDelta, float engramConf);
    void aclForward(const float* h, const CursorHints& hints, bool withAdapters, std::vector<float>& hOut);
    void outputPath(const float* h, std::vector<float>& hFinal);
    void mtpForward(const float* h);
    void fillFeature27(const CursorHints& hints, float* f) const;
    void fillFeature25(const CursorHints& hints, float* f) const;
    void fillFeatures32(int cyclesDone, float lastDelta, float engramConf, float* f) const;

    // backward sub-modules
    ErrVec feedback(const ErrVec& in, uint32_t nOut, uint64_t seedTag);
    void combine(ErrVec& a, const ErrVec& b);
    ErrVec sampledEmbeddingError(const float* logits, const float* probs, int target, uint64_t seed, double* nllOut);
    double sampledNll(const float* logits, int target, uint64_t seed, int* top1Out = nullptr);
    int sampleTokens(const float* logits, int target, uint64_t seed, int out[33]) const;
    void backwardHead(int target, ErrVec& e128Out);
    void updateLinear(const TRef& w, const TRef* bias, const uint64_t* inBits, uint32_t nIn,
                      const ErrVec& eOut);
    void updateBiasTensor(const TRef* bias, const ErrVec& eOut);
    void backwardBlock(int kvLayer, int blockIdx, ErrVec& eH);
    void backwardOutputPath(ErrVec& eH0);
    void backwardMtp(const ErrVec& eH, const int mtpTargets[3], StepMetrics& m);
    void backwardAcl(const ErrVec& eH, const CursorHints& hints, StepMetrics& m, bool& didUpdate);
    void backwardEngram(const ErrVec& eH);
    void backwardEmbedding(const ErrVec& eH0);
    ErrVec embeddingFeedback(const ErrVec& e128);
    void backwardBlockOuter(int blockIdx, ErrVec& eH);
    void backwardAll(int target, const int mtpTargets[3], const CursorHints& hints, StepMetrics& m);
    void backwardRecSharedPass(ErrVec& eH, int cycles);
    void ensureGrad(size_t words) { if (gradWords_.size() < words + 2) gradWords_.assign(words + 2, 0ULL); std::fill(gradWords_.begin(), gradWords_.begin() + words + 2, 0ULL); }

    // state
    ModelConfig cfg_;
    std::vector<TRef> tref_;
    std::vector<std::string> blockNames_;
    int blockHidden_[7] = {0};
    bool blockQkvBias_[7] = {false}, blockOBias_[7] = {false}, blockGate_[7] = {false};
    bool blockSink_[7] = {false}, blockMlpDownBias_[7] = {false}, blockMlpGateOut_[7] = {false};
    bool blockMlpBiasGate_[7] = {false}, blockMlpBiasUp_[7] = {false};

    BitBlob params_;
    BitBlob optim_;
    BinaryOptimizer opt_;
    uint64_t optRng_[4] = {0x1111ULL, 0x2222ULL, 0x3333ULL, 0x4444ULL};
    uint64_t fbBase_ = 0xABCDEF12345ULL;
    Rng fbRng_{0x5EED1234ULL};
    std::vector<uint64_t> gradWords_;

    // Engram index metadata (non-learned fingerprints, 16 bits per slot) and cache.
    std::vector<uint16_t> ngramTags_;
    BitBlob assocKproj_;
    bool assocKprojDirty_ = true;

    // Binary KV caches: 7 layers (2 init + 3 recurrent + 2 final).
    std::vector<BitBlob> kvK_, kvV_;
    std::vector<BitBlob> kvGK_, kvGV_;
    int pos_ = 0;
    bool globalKvDirty_ = true;
    std::vector<float> refK_, refV_; // transient FP reference for the KV experiment only
    int refPos_ = 0;
    double kvRefCosSum_ = 0.0;
    int kvRefCount_ = 0;

    // scratch buffers
    std::vector<float> h_, xn_, tmp768_, y768_, gate_, up_, act_, ctx_, logits_, probs_;
    std::vector<float> logitsMtp_; // scratch vocab logits
    std::vector<float> hiddenFinal_;
    std::vector<float> engramE_, engramEVec_, engGateOut_;
    std::vector<float> scopeProbs_, boundLogits_, adapterMix_;
    std::vector<float> ctrlPolicy_, ctrlValue_;
    std::vector<uint64_t> bits768_, bitsEmb_, bitsH_, embUpT_, bitsTmp_;
    std::vector<uint64_t> qBits_, kBits_, vBits_, gBits_, fBits_;
    std::vector<BlockCache> bc_;
    std::vector<MtpCache> mc_;
    std::vector<uint64_t> outMixIn_[4];
    std::vector<uint64_t> e128Bits_;
    std::vector<uint64_t> scopeIn_, scopeHid_, scopeH2In_, boundIn_, boundHid_, aclHInBits_;
    std::vector<uint64_t> adapterHIn_[5], adapterDown_[5];
    std::vector<uint64_t> ctrlIn_, ctrlHid_;
    std::vector<uint64_t> engGateIn_, engConfIn_, engConfHid_, engNgramRaw_, engDownBits_, engAssocQ_;
    int engHits_ = 0, engCollisions_ = 0, engQueries_ = 0;
    float engConf_ = 0.0f;
    bool engramVecValid_ = false;

    // controller calls recorded during the last forward
    std::vector<CtrlCall> ctrlCalls_;
    std::vector<float> ctrlCallLogits_;
    int ctrlDecisions_ = 0;

    // per-tensor flip accumulator for the current step
    std::vector<uint64_t> tensorFlips_;
    uint64_t stepFlips_ = 0;
    uint64_t stepProposals_ = 0;
    uint64_t stepWeightBits_ = 0;
    uint64_t stepMomentumOnes_ = 0;
    uint64_t stepMomentumBits_ = 0;

    // sequence state
    std::vector<int> history_;
    std::vector<int> currentHintsFlags_;
    double lastNll_ = 0.0;
    float lossEma_ = -1.0f;
    int lastCycles_ = 0;
    bool cachesValid_ = false;

    // counters
    uint64_t processedTokens_ = 0;
    uint64_t stepCount_ = 0;
    uint64_t flipsTotal_ = 0;
    uint64_t proposalsTotal_ = 0;
    uint64_t lastStepMs_ = 0;

    // ACL / MTP outputs of the last forward
    float lastScopeProbs_[5] = {0.2f, 0.2f, 0.2f, 0.2f, 0.2f};
    float lastBoundLogits_[7] = {0, 0, 0, 0, 0, 0, 0};
    std::vector<float> lastMtpProbs_; // 3 * vocab (only when mtp enabled)
    std::vector<float> lastMtpLogits_; // 3 * vocab
    int lastMtpTop1_[3] = {0, 0, 0};
    int lastMtpMetricTop1_[3] = {0, 0, 0}; // top-1 over vocabLimit(), reported MTP accuracy metric (v1.22.1)
    bool mtpCached_ = false;
    bool lastHintsValid_ = false;
    CursorHints lastHints_;
    double lastKvRefCosine_ = 0.0;

    void applyLearnRates(); // per-tensor flip bases from the tensor names times cfg_.flipScale
    void resetStepAccumulators();
    void refreshAssocKproj();
    static uint16_t ngramTag(uint64_t key);
    void ngramLocate(int order, uint64_t key, int& slot0, int& slot1, uint16_t& tag) const;
    uint64_t ngramKey(int order) const;
    void addFlipStats(int tensorId, uint64_t flips, uint64_t proposals, uint64_t weightBits);
};

} // namespace ima
