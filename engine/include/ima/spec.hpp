// IMA RE-256 parameter specification. Every persistent learned tensor is declared
// here with an exact shape and component budget. The validator proves that the
// packed payload is exactly 32,000,000 bytes (256,000,000 one-bit parameters).
#pragma once
#include <cstdint>
#include <string>
#include <vector>
#include <unordered_map>

namespace ima {

struct TensorSpec {
    std::string name;
    std::string component;
    uint32_t rows = 0;
    uint32_t cols = 0;
    uint64_t bitOffset = 0;
    uint64_t bits() const { return static_cast<uint64_t>(rows) * cols; }
};

struct ComponentTotal {
    std::string name;
    uint64_t target = 0;
    uint64_t actual = 0;
    int tensorCount = 0;
};

struct SpecReport {
    bool valid = false;
    uint64_t totalParams = 0;
    uint64_t payloadBytes = 0;
    uint64_t engramParams = 0;
    std::vector<ComponentTotal> components;
    std::vector<std::string> errors;
    std::string toJson() const;
};

// Canonical component budgets.
constexpr uint64_t kTotalParams = 256000000ULL;
constexpr uint64_t kEmbeddingParams = 32768000ULL;
constexpr uint64_t kEngramParams = 64000000ULL;
constexpr uint64_t kTransformerParams = 148100000ULL;
constexpr uint64_t kMtpParams = 2100000ULL;
constexpr uint64_t kControllerParams = 250000ULL;
constexpr uint64_t kMemoryAdapterParams = 5500000ULL;
constexpr uint64_t kOtherParams = 2782000ULL;
constexpr uint64_t kAclParams = 500000ULL;
constexpr uint64_t kAclScopeParams = 180000ULL;
constexpr uint64_t kAclBoundaryParams = 100000ULL;
constexpr uint64_t kAclAdapterParams = 220000ULL;

constexpr int kVocab = 256000;
constexpr int kEmbDim = 128;
constexpr int kHidden = 768;
constexpr int kHeads = 12;
constexpr int kHeadDim = 64;
constexpr int kRecurrentBlocks = 3;
constexpr int kInitialBlocks = 2;
constexpr int kFinalBlocks = 2;
constexpr int kLocalWindow = 2048;
constexpr int kSummarySlots = 256;
constexpr int kMaxCycles = 4;
constexpr int kMtpPositions = 3; // MTP-1..MTP-3; main head is tied
constexpr int kScopes = 5;
constexpr int kBoundaryClasses = 7;
constexpr int kDomains = 8;
constexpr int kSpecialTokens = 16;
constexpr int kEngramBiSlots = 12000;
constexpr int kEngramTriSlots = 12000;
constexpr int kEngramQuadSlots = 7250;
constexpr int kEngramSlotTotal = 2 * (kEngramBiSlots + kEngramTriSlots + kEngramQuadSlots); // 62,500
constexpr int kAssocSlots = 10000;
constexpr int kAssocGateBits = 64;

struct ModelSpec {
    std::vector<TensorSpec> tensors;
    std::unordered_map<std::string, int> index;
    SpecReport report;

    static const ModelSpec& get();
    int find(const std::string& name) const;
    const TensorSpec& tensor(const std::string& name) const;
};

} // namespace ima
