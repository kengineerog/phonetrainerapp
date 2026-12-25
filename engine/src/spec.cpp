#include "ima/spec.hpp"
#include <sstream>
#include <algorithm>
#include <map>

namespace ima {

namespace {

struct Builder {
    ModelSpec spec;
    std::map<std::string, uint64_t> targets;

    Builder() {
        targets["embeddings"] = kEmbeddingParams;
        targets["engram"] = kEngramParams;
        targets["transformer"] = kTransformerParams;
        targets["mtp"] = kMtpParams;
        targets["controller"] = kControllerParams;
        targets["memory_adapters"] = kMemoryAdapterParams;
        targets["other"] = kOtherParams;
        targets["acl"] = kAclParams;
    }

    void add(const std::string& name, const std::string& comp, uint32_t rows, uint32_t cols) {
        TensorSpec t;
        t.name = name;
        t.component = comp;
        t.rows = rows;
        t.cols = cols;
        spec.index[name] = static_cast<int>(spec.tensors.size());
        spec.tensors.push_back(t);
    }

    // Adds a binary linear layer with optional 1-bit bias (bias has `out` bits).
    void linear(const std::string& prefix, const std::string& comp, uint32_t in, uint32_t out,
                bool bias, const std::string& biasName = "") {
        add(prefix, comp, out, in);
        if (bias) add(biasName.empty() ? prefix + ".b" : biasName, comp, 1, out);
    }
};

struct BlockFlags {
    bool qkvBias;
    bool oBias;
    bool attnGate;
    bool mlpDownBias;
    bool mlpOutGate;
    bool attnSink;
    int mlpHiddenBiases; // 0..2 (gate bias, up bias)
};

void addTransformerBlock(Builder& b, const std::string& name, int hidden, const BlockFlags& f) {
    const std::string c = "transformer";
    const std::string p = "tr." + name + ".";
    b.add(p + "attn.q", c, kHidden, kHidden);
    b.add(p + "attn.k", c, kHidden, kHidden);
    b.add(p + "attn.v", c, kHidden, kHidden);
    b.add(p + "attn.o", c, kHidden, kHidden);
    if (f.qkvBias) {
        b.add(p + "attn.bq", c, 1, kHidden);
        b.add(p + "attn.bk", c, 1, kHidden);
        b.add(p + "attn.bv", c, 1, kHidden);
    }
    if (f.oBias) b.add(p + "attn.bo", c, 1, kHidden);
    if (f.attnGate) b.add(p + "attn.gate", c, 1, kHidden);
    if (f.attnSink) b.add(p + "attn.sink", c, 1, kHidden);
    b.add(p + "mlp.gate", c, hidden, kHidden);
    b.add(p + "mlp.up", c, hidden, kHidden);
    b.add(p + "mlp.down", c, kHidden, hidden);
    if (f.mlpHiddenBiases >= 1) b.add(p + "mlp.bias_gate", c, 1, hidden);
    if (f.mlpHiddenBiases >= 2) b.add(p + "mlp.bias_up", c, 1, hidden);
    if (f.mlpDownBias) b.add(p + "mlp.bias_down", c, 1, kHidden);
    if (f.mlpOutGate) b.add(p + "mlp.gate_out", c, 1, kHidden);
}

void buildSpec(ModelSpec& spec) {
    Builder b;
    b.spec = spec;

    // 1. Factorized token embeddings: 256,000 x 128 = 32,768,000 bits.
    b.add("emb.codebook", "embeddings", kVocab, kEmbDim);

    // 2. Engram memory: 48,000,000 hashed n-gram + 16,000,000 associative.
    auto ngramTable = [&](const std::string& name, int slots) {
        b.add("engram.ngram." + name + ".h0", "engram", slots, kHidden);
        b.add("engram.ngram." + name + ".h1", "engram", slots, kHidden);
    };
    ngramTable("bi", kEngramBiSlots);
    ngramTable("tri", kEngramTriSlots);
    ngramTable("quad", kEngramQuadSlots);
    b.add("engram.assoc.keys", "engram", kAssocSlots, kHidden);
    b.add("engram.assoc.values", "engram", kAssocSlots, kHidden);
    b.add("engram.assoc.gates", "engram", kAssocSlots, kAssocGateBits);

    // 3. Transformer blocks: 2 initial + 3 shared recurrent + 2 final.
    // Widths and flags were solved so the 7 blocks total exactly 148,100,000 bits.
    BlockFlags initF{false, false, true, true, true, true, 1};
    BlockFlags recF{false, true, true, true, true, true, 2};
    BlockFlags finF{true, true, true, true, true, true, 2};
    addTransformerBlock(b, "init0", 8080, initF);
    addTransformerBlock(b, "init1", 8080, initF);
    addTransformerBlock(b, "rec0", 8192, recF);
    addTransformerBlock(b, "rec1", 8192, recF);
    addTransformerBlock(b, "rec2", 8192, recF);
    addTransformerBlock(b, "fin0", 8160, finF);
    addTransformerBlock(b, "fin1", 8160, finF);

    // 4. MTP heads (MTP-1..MTP-3): 3 x 700,000 = 2,100,000 bits.
    for (int p = 1; p <= kMtpPositions; ++p) {
        std::string pre = "mtp." + std::to_string(p) + ".";
        b.add(pre + "down", "mtp", 780, kHidden);
        b.add(pre + "up", "mtp", kEmbDim, 780);
        b.add(pre + "verify", "mtp", 1, 992);
        b.add(pre + "out_bias", "mtp", 1, kEmbDim);
    }

    // 5. Recurrent controller: 800 -> 299 -> {4 policy, 32 value}.
    b.add("ctrl.w_in", "controller", 299, 800);
    b.add("ctrl.w_policy", "controller", 4, 299);
    b.add("ctrl.b_policy", "controller", 1, 4);
    b.add("ctrl.w_value", "controller", 32, 299);
    b.add("ctrl.b_value", "controller", 1, 32);

    // 6. Memory adapters and gates.
    b.add("mem.engram_gate_w", "memory_adapters", kHidden, 2 * kHidden);
    b.add("mem.engram_gate_b", "memory_adapters", 1, kHidden);
    b.add("mem.engram_read_down", "memory_adapters", 512, kHidden);
    b.add("mem.engram_read_up", "memory_adapters", kHidden, 512);
    b.linear("mem.engram_key_w", "memory_adapters", kHidden, 192, true, "mem.engram_key_b");
    b.linear("mem.engram_query_w", "memory_adapters", kHidden, 192, true, "mem.engram_query_b");
    b.linear("mem.summary_q_w", "memory_adapters", kHidden, kHidden, true, "mem.summary_q_b");
    b.linear("mem.summary_k_w", "memory_adapters", kHidden, kHidden, true, "mem.summary_k_b");
    b.linear("mem.summary_v_w", "memory_adapters", kHidden, kHidden, true, "mem.summary_v_b");
    b.linear("mem.summary_o_w", "memory_adapters", kHidden, kHidden, true, "mem.summary_o_b");
    b.linear("mem.bridge_w", "memory_adapters", kHidden, kHidden, true, "mem.bridge_b");
    b.add("mem.type_gate", "memory_adapters", 2, kHidden);
    b.add("mem.conf_w1", "memory_adapters", 368, kHidden);
    b.add("mem.conf_b1", "memory_adapters", 1, 368);
    b.add("mem.conf_w2", "memory_adapters", 1, 368);

    // 7. Other learned components.
    b.add("emb.up", "other", kHidden, kEmbDim);
    b.add("summary.slots", "other", kSummarySlots, kHidden);
    b.add("cycle_emb", "other", kMaxCycles, kHidden);
    b.add("scope_emb", "other", kScopes, kHidden);
    b.add("domain_emb", "other", kDomains, kHidden);
    b.add("boundary_emb", "other", kBoundaryClasses, kHidden);
    b.add("special_emb", "other", kSpecialTokens, kHidden);
    b.add("bos_state", "other", 1, kHidden);
    for (int i = 0; i < 4; ++i) {
        std::string pre = "out_mix." + std::to_string(i);
        b.linear(pre, "other", kHidden, kHidden, true, pre + ".b");
    }
    b.add("byte_emb_in", "other", 256, kEmbDim);
    b.add("byte_emb_out", "other", 256, kEmbDim);
    b.add("char_class_proj", "other", 36, kHidden);
    b.add("summary_head_gate", "other", 1, 48);

    // 8. ACL controllers.
    b.add("acl.scope.w1", "acl", 225, 795);
    b.add("acl.scope.w2", "acl", kScopes, 225);
    b.add("acl.bound.w1", "acl", 125, 793);
    b.add("acl.bound.w2", "acl", kBoundaryClasses, 125);
    for (int s = 0; s < kScopes; ++s) {
        std::string pre = "acl.adapter." + std::to_string(s);
        b.add(pre + ".down", "acl", 28, kHidden);
        b.add(pre + ".up", "acl", kHidden, 28);
        b.add(pre + ".gate", "acl", 1, kHidden);
    }
    b.add("acl.adapter.router1", "acl", 112, kScopes);
    b.add("acl.adapter.router2", "acl", kScopes, 112);

    // Lay out tensors contiguously, bit offset in declaration order.
    uint64_t off = 0;
    for (auto& t : b.spec.tensors) {
        t.bitOffset = off;
        off += t.bits();
    }

    // Validate component totals.
    SpecReport rep;
    std::map<std::string, ComponentTotal> totals;
    for (const auto& kv : b.targets) {
        ComponentTotal ct;
        ct.name = kv.first;
        ct.target = kv.second;
        totals[kv.first] = ct;
    }
    for (const auto& t : b.spec.tensors) {
        auto& ct = totals[t.component];
        ct.actual += t.bits();
        ct.tensorCount += 1;
    }
    for (const auto& kv : totals) rep.components.push_back(kv.second);

    rep.totalParams = off;
    rep.engramParams = totals["engram"].actual;
    rep.payloadBytes = (off + 7) / 8;
    rep.valid = true;
    for (const auto& kv : totals) {
        if (kv.second.actual != kv.second.target) {
            rep.valid = false;
            std::ostringstream os;
            os << "component " << kv.first << " has " << kv.second.actual
               << " bits, expected " << kv.second.target;
            rep.errors.push_back(os.str());
        }
    }
    if (rep.totalParams != kTotalParams) {
        rep.valid = false;
        rep.errors.push_back("total parameter count " + std::to_string(rep.totalParams) +
                             " != 256000000");
    }
    if (rep.payloadBytes != 32000000ULL) {
        rep.valid = false;
        rep.errors.push_back("payload bytes " + std::to_string(rep.payloadBytes) +
                             " != 32000000");
    }
    if (rep.engramParams != kEngramParams) {
        rep.valid = false;
        rep.errors.push_back("Engram parameter count must be exactly 64,000,000");
    }
    // ACL sub-budgets.
    uint64_t aclScope = 0, aclBound = 0, aclAdapter = 0;
    for (const auto& t : b.spec.tensors) {
        if (t.component != "acl") continue;
        if (t.name.rfind("acl.scope.", 0) == 0) aclScope += t.bits();
        else if (t.name.rfind("acl.bound.", 0) == 0) aclBound += t.bits();
        else if (t.name.rfind("acl.adapter.", 0) == 0) aclAdapter += t.bits();
    }
    if (aclScope != kAclScopeParams) { rep.valid = false; rep.errors.push_back("ACL scope controller must be 180000 bits"); }
    if (aclBound != kAclBoundaryParams) { rep.valid = false; rep.errors.push_back("ACL boundary predictor must be 100000 bits"); }
    if (aclAdapter != kAclAdapterParams) { rep.valid = false; rep.errors.push_back("ACL scope adapters must be 220000 bits"); }
    // Every tensor must be non-empty and the payload must be byte aligned.
    for (const auto& t : b.spec.tensors) {
        if (t.rows == 0 || t.cols == 0) { rep.valid = false; rep.errors.push_back("empty tensor " + t.name); }
    }
    if ((off % 8) != 0) { rep.valid = false; rep.errors.push_back("payload is not byte aligned"); }

    b.spec.report = rep;
    spec = b.spec;
}

} // namespace

const ModelSpec& ModelSpec::get() {
    static ModelSpec spec = [] {
        ModelSpec s;
        buildSpec(s);
        return s;
    }();
    return spec;
}

int ModelSpec::find(const std::string& name) const {
    auto it = index.find(name);
    return it == index.end() ? -1 : it->second;
}

const TensorSpec& ModelSpec::tensor(const std::string& name) const {
    int i = find(name);
    if (i < 0) {
        static TensorSpec missing;
        return missing;
    }
    return tensors[static_cast<size_t>(i)];
}

std::string SpecReport::toJson() const {
    std::ostringstream os;
    os << "{\"valid\":" << (valid ? "true" : "false");
    os << ",\"totalParams\":" << totalParams;
    os << ",\"payloadBytes\":" << payloadBytes;
    os << ",\"engramParams\":" << engramParams;
    os << ",\"vocab\":256000,\"hidden\":768,\"heads\":12,\"headDim\":64";
    os << ",\"components\":[";
    for (size_t i = 0; i < components.size(); ++i) {
        const auto& c = components[i];
        if (i) os << ",";
        os << "{\"name\":\"" << c.name << "\",\"target\":" << c.target
           << ",\"actual\":" << c.actual << ",\"tensors\":" << c.tensorCount << "}";
    }
    os << "],\"errors\":[";
    for (size_t i = 0; i < errors.size(); ++i) {
        if (i) os << ",";
        os << "\"" << errors[i] << "\"";
    }
    os << "]}";
    return os.str();
}

} // namespace ima
