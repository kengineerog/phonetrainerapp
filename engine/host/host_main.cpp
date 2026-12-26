// Host validation and benchmark harness for the IMA binary engine.
// Build (desktop): g++ -O2 -std=c++17 -I engine/include engine/src/*.cpp engine/host/host_main.cpp
#include "ima/model.hpp"
#include <chrono>
#include <cmath>
#include <cstdio>
#include <filesystem>
#include <cstring>
#include <iostream>
#include <vector>

using namespace ima;

static std::vector<int> makeTokens(int n, int vocabSpan, uint64_t seed) {
    Rng rng(seed);
    std::vector<int> t(n);
    for (int i = 0; i < n; ++i) t[i] = static_cast<int>(rng.next() % static_cast<uint64_t>(vocabSpan));
    return t;
}

static std::vector<CursorHints> makeHints(int n) {
    std::vector<CursorHints> h(n);
    for (int i = 0; i < n; ++i) {
        h[i].domain = 1;
        h[i].scopeLabel = (i % 5);
        h[i].boundaryLabel = (i % 7);
        h[i].flags = 1 | 2 | ((i % 8 == 0) ? 8 : 0);
    }
    return h;
}

int main(int argc, char** argv) {
    std::string mode = argc > 1 ? argv[1] : "selftest";
    const ModelSpec& spec = ModelSpec::get();
    if (!spec.report.valid) {
        std::cerr << "SPEC INVALID: " << spec.report.toJson() << "\n";
        return 1;
    }
    if (mode == "validate") {
        std::cout << spec.report.toJson() << "\n";
        return 0;
    }
    if (mode == "ctrl") {
        // Adaptive-depth check: the halting controller is trained by L_halt while cycles are chosen at runtime.
        int n = argc > 2 ? std::atoi(argv[2]) : 48;
        int rounds = argc > 3 ? std::atoi(argv[3]) : 3;
        ModelConfig cc;
        cc.optimizer = OptimizerKind::Diode;
        cc.adaptiveDepth = true;
        cc.recurrentEnabled = true;
        cc.maxCycles = 4;
        cc.mtpEnabled = false;
        cc.aclEnabled = false;
        Model cm(2024);
        cm.setConfig(cc);
        int pattern[8] = {65, 130, 201, 77, 512, 33, 900, 1000};
        std::vector<int> toks(n);
        std::vector<CursorHints> hints(n);
        for (int i = 0; i < n; ++i) { toks[i] = pattern[i % 8]; hints[i].domain = 0; }
        auto ctrlBits = [&]() {
            std::vector<uint8_t> v;
            for (const auto& t : cm.spec().tensors) {
                if (t.name.rfind("ctrl.", 0) != 0) continue;
                for (uint64_t b = 0; b < t.bits(); ++b) v.push_back(cm.params().get(t.bitOffset + b) ? 1 : 0);
            }
            return v;
        };
        auto before = ctrlBits();
        std::cout << "ctrl n=" << n << " rounds=" << rounds << " ctrlBits=" << before.size() << "\n";
        for (int r = 0; r < rounds; ++r) {
            auto agg = cm.runChunk(toks, hints, true, false);
            auto now = ctrlBits();
            size_t changed = 0;
            for (size_t i = 0; i < before.size() && i < now.size(); ++i) changed += (before[i] != now[i]);
            std::cout << "round " << r << " lossNext=" << agg.lossNext << " lossHalt=" << agg.lossHalt
                      << " lossPonder=" << agg.lossPonder << " avgCycles=" << agg.avgCycles
                      << " depthHist=" << agg.depthHist[1] << "," << agg.depthHist[2] << "," << agg.depthHist[3] << "," << agg.depthHist[4]
                      << " ctrlChangedBits=" << changed << " ms=" << agg.ms << "\n" << std::flush;
        }
        return 0;
    }

    if (mode == "learn") {
        int n = argc > 2 ? std::atoi(argv[2]) : 120;
        int rounds = argc > 3 ? std::atoi(argv[3]) : 3;
        std::string optName = argc > 4 ? argv[4] : "diode";
        int maskHi = argc > 5 ? std::atoi(argv[5]) : 0;
        float flipScale = argc > 6 ? static_cast<float>(std::atof(argv[6])) : 1.0f;
        ModelConfig lc;
        lc.optimizer = optimizerFromString(optName);
        lc.adaptiveDepth = false;
        lc.fixedCycles = 1;
        lc.mtpEnabled = true;
        lc.aclEnabled = true;
        lc.vocabMaskHi = maskHi;
        lc.flipScale = flipScale;
        Model lm(2024);
        lm.setConfig(lc);
        int pattern[8] = {65, 130, 201, 77, 512, 33, 900, 1000};
        std::vector<int> toks(n);
        for (int i = 0; i < n; ++i) toks[i] = pattern[i % 8];
        std::vector<CursorHints> hints(n);
        for (int i = 0; i < n; ++i) {
            hints[i].domain = 0;
            hints[i].scopeLabel = i % 5;
            hints[i].boundaryLabel = i % 7;
        }
        std::cout << "learn n=" << n << " rounds=" << rounds << " opt=" << optimizerName(lc.optimizer)
                  << " vocabMaskHi=" << lm.config().vocabMaskHi << " flipScale=" << lm.config().flipScale << "\n";
        for (int r = 0; r < rounds; ++r) {
            auto agg = lm.runChunk(toks, hints, true, false);
            std::cout << "round " << r << " lossNext=" << agg.lossNext << " loss=" << agg.loss
                      << " flips=" << agg.flips << " flipRate=" << agg.flipRate
                      << " top1=" << agg.top1Acc << " mtpTop1=" << agg.mtpTop1Acc
                      << " avgCycles=" << agg.avgCycles << " ms=" << agg.ms << "\n" << std::flush;
        }
        std::cout << "evalNll=" << lm.evaluateChunk(toks, hints) << "\n";
        std::cout << "flipsByGroup: " << lm.layerFlipJson() << "\n";
        return 0;
    }

    ModelConfig cfg;
    cfg.optimizer = OptimizerKind::Diode;
    cfg.adaptiveDepth = true;
    cfg.mtpEnabled = true;
    cfg.aclEnabled = true;
    Model model(12345);
    model.setConfig(cfg);
    std::cout << "spec ok: params=" << spec.report.totalParams
              << " payload=" << spec.report.payloadBytes
              << " engram=" << spec.report.engramParams << "\n";

    // 1. Single-token forward latency.
    {
        auto t0 = std::chrono::steady_clock::now();
        StepMetrics m = model.forwardToken(42, CursorHints{});
        double ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
        std::cout << "forwardToken ms=" << ms << " cycles=" << m.cycles << " top1=" << m.top1 << "\n";
    }

    // 2. Short training chunk with loss probe.
    {
        int n = argc > 2 ? std::atoi(argv[2]) : 24;
        auto tokens = makeTokens(n, 4096, 777);
        auto hints = makeHints(n);
        auto agg = model.runChunk(tokens, hints, true, true);
        std::cout << "train tokens=" << agg.tokens << " loss=" << agg.loss
                  << " lossNext=" << agg.lossNext << " lossMtp=" << agg.lossMtp
                  << " lossHalt=" << agg.lossHalt << " lossPonder=" << agg.lossPonder
                  << " lossScope=" << agg.lossScope << " lossBoundary=" << agg.lossBoundary
                  << " avgCycles=" << agg.avgCycles << " flips=" << agg.flips
                  << " flipRate=" << agg.flipRate << " top1=" << agg.top1Acc
                  << " mtpTop1=" << agg.mtpTop1Acc << " scopeAcc=" << agg.scopeAcc
                  << " boundaryAcc=" << agg.boundaryAcc << " engramHit=" << agg.engramHitRate
                  << " lossBefore=" << agg.lossBefore << " lossAfter=" << agg.lossAfter
                  << " ms=" << agg.ms << "\n";
        std::cout << "flipsByGroup: " << model.layerFlipJson() << "\n";
    }

    // 3. Checkpoint save/load round trip.
    {
        std::string dir = (std::filesystem::temp_directory_path() / "ima_ckpt_test").string();
        if (argc > 3) dir = argv[3];
        std::string err;
        bool ok = model.saveCheckpoint(dir, "selftest", &err);
        std::cout << "saveCheckpoint=" << ok << (err.empty() ? "" : (" err=" + err)) << "\n";
        if (!ok) return 2;
        Model loaded(999);
        loaded.setConfig(cfg);
        std::string err2;
        bool ok2 = loaded.loadCheckpoint(dir, &err2);
        std::cout << "loadCheckpoint=" << ok2 << (err2.empty() ? "" : (" err=" + err2)) << "\n";
        if (!ok2) return 3;
        bool same = std::memcmp(model.params().raw(), loaded.params().raw(), 32000000) == 0 &&
                    std::memcmp(model.optimizerState().raw(), loaded.optimizerState().raw(), 32000000) == 0;
        std::cout << "checkpoint blobs identical=" << (same ? "yes" : "no") << "\n";
        if (!same) return 4;
    }

    // 4. Generation with ACL + MTP, and the boundary-stop flag (v1.20.0).
    {
        auto prompt = makeTokens(8, 4096, 31);
        CursorHints h;
        h.domain = 1;
        auto g = model.generate(prompt, h, 8);
        std::cout << "generated=" << g.tokens.size() << " scope=" << g.scope
                  << " boundary=" << g.boundary << " cycles=" << g.cycles
                  << " draftAccept=" << g.acceptanceRate << " ms=" << g.ms
                  << " stoppedByBoundary=" << (g.stoppedByBoundary ? "yes" : "no")
                  << " firstBoundaryStep=" << g.firstBoundaryStep << "\n";
        // stopAtBoundary=false must never stop early: the run fills maxNewTokens, keeps the same
        // greedy prefix as the stop-on run, and applies the vocabulary mask. When the boundary
        // fires with the stop on, it ends right at firstBoundaryStep; the stop-off run reports
        // the same firstBoundaryStep.
        const int want = 32;
        auto off = model.generate(prompt, h, want, 0, 0, false);
        auto offMask = model.generate(prompt, h, want, 16, 4096, false);
        bool ok = !off.stoppedByBoundary && static_cast<int>(off.tokens.size()) == want &&
                  !offMask.stoppedByBoundary && static_cast<int>(offMask.tokens.size()) == want;
        bool inMask = true;
        for (int t : offMask.tokens) inMask = inMask && t >= 16 && t < 4096;
        size_t prefix = std::min(g.tokens.size(), off.tokens.size());
        bool samePrefix = true;
        for (size_t i = 0; i < prefix; ++i) samePrefix = samePrefix && g.tokens[i] == off.tokens[i];
        bool onOk = g.stoppedByBoundary ? (g.firstBoundaryStep == static_cast<int>(g.tokens.size()))
                                        : (g.firstBoundaryStep == -1);
        bool stepOk = (g.firstBoundaryStep < 0 || off.firstBoundaryStep == g.firstBoundaryStep) &&
                      (off.firstBoundaryStep < 0 || off.firstBoundaryStep <= want);
        bool pass = ok && inMask && samePrefix && onOk && stepOk;
        std::cout << "boundaryStopOff tokens=" << off.tokens.size() << " stoppedByBoundary="
                  << (off.stoppedByBoundary ? "yes" : "no") << " firstBoundaryStep="
                  << off.firstBoundaryStep << " maskTokens=" << offMask.tokens.size()
                  << " inMask=" << (inMask ? "yes" : "no") << " samePrefix="
                  << (samePrefix ? "yes" : "no") << " check=" << (pass ? "ok" : "FAIL") << "\n";
        if (!pass) return 5;
    }
    // 5. Vocabulary-masked loss (v1.22.0; hardened in v1.22.1): a mask limits the loss, top-1,
    //    the MTP metric top-1, the sampled softmax and the held-out evaluation to ids
    //    [0, vocabMaskHi). 0/1 or > kVocab is normalized to off (the full range); kVocab is on
    //    with the full range. Thresholds compare against ln(mask) and boundary masks are checked.
    {
        auto invalid = [&](int v) {
            ModelConfig c = cfg; c.vocabMaskHi = v; Model m(4242); m.setConfig(c);
            return m.config().vocabMaskHi == 0 && m.vocabLimit() == kVocab;
        };
        bool invalidOff = invalid(0) && invalid(1) && invalid(kVocab + 1) && invalid(-5);
        ModelConfig fullOnCfg = cfg; fullOnCfg.vocabMaskHi = kVocab;
        Model fullOn(4242); fullOn.setConfig(fullOnCfg);
        bool fullOnOk = fullOn.config().vocabMaskHi == kVocab && fullOn.vocabLimit() == kVocab;
        const int mask = 2000;
        const double unif = std::log(static_cast<double>(mask));
        ModelConfig mc = cfg;
        mc.vocabMaskHi = mask;
        Model masked(4242);
        masked.setConfig(mc);
        Model full(4242);
        full.setConfig(cfg);
        auto toks = makeTokens(16, mask, 31415);   // ids 0..1999: all inside the mask
        auto hs = makeHints(16);
        double maskedEval = masked.evaluateChunk(toks, hs);
        double fullEval = full.evaluateChunk(toks, hs);
        auto agg = masked.runChunk(toks, hs, true, false);
        // MTP metric top-1 after a masked forward must stay inside the mask (one step, no update).
        masked.forwardToken(toks[0], hs[0]);
        int mt[3] = {toks[2], toks[3], toks[4]};
        StepMetrics sm = masked.trainStep(toks[1], mt, hs[1], false);
        bool mtpMasked = sm.mtpTop1[0] >= 0 && sm.mtpTop1[0] < mask && sm.mtpTop1[1] >= 0 &&
                         sm.mtpTop1[1] < mask && sm.mtpTop1[2] >= 0 && sm.mtpTop1[2] < mask;
        // A chunk with ids at or beyond the mask must not crash or produce NaN: out-of-mask
        // targets score the 1e-12 floor, so the evaluation is above the uniform value.
        auto wide = makeTokens(16, kVocab, 2718);
        double wideEval = masked.evaluateChunk(wide, hs);
        auto wideAgg = masked.runChunk(wide, hs, true, false);
        bool wideOk = std::isfinite(wideEval) && wideEval > unif && std::isfinite(wideAgg.lossNext) &&
                      std::isfinite(wideAgg.loss) && wideAgg.lossNext > unif;
        bool finite = std::isfinite(maskedEval) && std::isfinite(agg.lossNext) && std::isfinite(agg.loss) &&
                      agg.top1Acc >= 0.0 && agg.top1Acc <= 1.0;
        bool pass = invalidOff && fullOnOk && masked.vocabLimit() == mask && full.vocabLimit() == kVocab &&
                    finite && maskedEval > 0.0 && maskedEval < unif + 1.0 && fullEval > maskedEval + 2.0 &&
                    mtpMasked && wideOk;
        std::cout << "vocabMask invalidOff=" << (invalidOff ? "yes" : "no") << " fullOn=" << (fullOnOk ? "yes" : "no")
                  << " limit=" << masked.vocabLimit() << " uniform=" << unif
                  << " maskedEvalNll=" << maskedEval << " fullEvalNll=" << fullEval
                  << " maskedLossNext=" << agg.lossNext << " maskedTop1=" << agg.top1Acc
                  << " mtpMasked=" << (mtpMasked ? "yes" : "no") << " wideEvalNll=" << wideEval
                  << " check=" << (pass ? "ok" : "FAIL") << "\n";
        if (!pass) return 6;
    }
    // 6. Learning-rate scale (v1.23.0): each tensor's base flip probability times flipScale;
    //    1.0 (or absent/0/NaN) is the original base, values clamp to 0.0625..16.
    {
        int cb = -1;
        for (size_t i = 0; i < model.spec().tensors.size(); ++i)
            if (model.spec().tensors[i].name == "emb.codebook") cb = static_cast<int>(i);
        Model m1(4242); m1.setConfig(cfg);
        ModelConfig c4 = cfg; c4.flipScale = 4.0f;
        Model m4(4242); m4.setConfig(c4);
        ModelConfig cz = cfg; cz.flipScale = 0.0f;
        Model mz(4242); mz.setConfig(cz);
        ModelConfig cb1 = cfg; cb1.flipScale = 100.0f;
        Model mb(4242); mb.setConfig(cb1);
        ModelConfig cn = cfg; cn.flipScale = std::nanf("");
        Model mn(4242); mn.setConfig(cn);
        bool one = cb >= 0 && std::fabs(m1.learnBase(cb) - 1.0f / 16.0f) < 1e-6f && m1.config().flipScale == 1.0f;
        bool four = cb >= 0 && std::fabs(m4.learnBase(cb) - 4.0f / 16.0f) < 1e-6f && m4.config().flipScale == 4.0f;
        bool zero = cb >= 0 && std::fabs(mz.learnBase(cb) - 1.0f / 16.0f) < 1e-6f && mz.config().flipScale == 1.0f;
        bool nanok = cb >= 0 && std::fabs(mn.learnBase(cb) - 1.0f / 16.0f) < 1e-6f && mn.config().flipScale == 1.0f;
        bool clamp = std::fabs(mb.config().flipScale - 16.0f) < 1e-6f && cb >= 0 && std::fabs(mb.learnBase(cb) - 16.0f / 16.0f) < 1e-6f;
        // v1.24.0: a setConfig with the same rate keeps the adaptive threshold (Diode moves theta to
        // base*(0.5+cond) on the first step); a changed rate re-applies the bases and resets it.
        Model mt(4242); mt.setConfig(cfg);
        auto tchunk = makeTokens(16, 2000, 77); auto thints = makeHints(16);
        mt.runChunk(tchunk, thints, true, false);
        float thBefore = cb >= 0 ? mt.learnThreshold(cb) : 0.0f;
        float baseBefore = cb >= 0 ? mt.learnBase(cb) : 0.0f;
        bool moved = std::fabs(thBefore - baseBefore) > 1e-4f;
        mt.setConfig(cfg);
        bool kept = cb >= 0 && std::fabs(mt.learnThreshold(cb) - thBefore) < 1e-7f &&
                    std::fabs(mt.learnBase(cb) - baseBefore) < 1e-7f;
        ModelConfig ch = cfg; ch.flipScale = 0.5f;
        mt.setConfig(ch);
        bool reset = cb >= 0 && std::fabs(mt.learnThreshold(cb) - 0.5f * baseBefore) < 1e-7f &&
                     std::fabs(mt.learnBase(cb) - 0.5f * baseBefore) < 1e-7f;
        bool pass6 = one && four && zero && nanok && clamp && moved && kept && reset;
        std::cout << "flipScale base=" << m1.learnBase(cb) << " scaled=" << m4.learnBase(cb)
                  << " one=" << (one ? "yes" : "no")
                  << " four=" << (four ? "yes" : "no") << " zeroOk=" << (zero ? "yes" : "no")
                  << " nanOk=" << (nanok ? "yes" : "no") << " clamp=" << mb.config().flipScale
                  << " thetaMoved=" << (moved ? "yes" : "no") << " thetaKept=" << (kept ? "yes" : "no")
                  << " thetaReset=" << (reset ? "yes" : "no")
                  << " check=" << (pass6 ? "ok" : "FAIL") << "\n";
        if (!pass6) return 7;
    }
    std::cout << "metrics: " << model.metricsJson() << "\n";
    return 0;
}
