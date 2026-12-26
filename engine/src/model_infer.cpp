// IMA inference: autocomplete generation with ACL scope/boundary control and
// MTP draft verification. All persistent KV state remains bit-packed.
#include "ima/model.hpp"
#include <algorithm>
#include <chrono>
#include <cmath>

namespace ima {

GenerationResult Model::generate(const std::vector<int>& prompt, const CursorHints& hints,
                                 int maxNewTokens, int vocabMin, int vocabMax, bool stopAtBoundary) {
    const auto t0 = std::chrono::steady_clock::now();
    GenerationResult res;
    maxNewTokens = std::clamp(maxNewTokens, 1, 256);
    resetSequence();
    if (prompt.empty()) return res;

    // Optional vocabulary mask: only ids in [lo, hi) can be picked, so a model trained on a
    // smaller vocabulary never emits ids that cannot decode with that vocabulary.
    const int lo = std::clamp(vocabMin, 0, kVocab - 1);
    const int hi = (vocabMax <= lo || vocabMax > kVocab) ? kVocab : vocabMax;
    auto pickToken = [&]() {
        if (lo == 0 && hi == kVocab) return argmax(logits_.data(), kVocab);
        return lo + argmax(logits_.data() + lo, hi - lo);
    };

    for (size_t i = 0; i < prompt.size(); ++i) forwardToken(prompt[i], hints);

    auto pickScope = [&]() {
        int s = argmax(scopeProbs_.data(), kScopes);
        if (hints.explicitScope >= 1 && hints.explicitScope <= 5) s = hints.explicitScope - 1;
        return s;
    };
    int scope = pickScope();
    res.scope = scope;
    double confSum = 0.0;
    int confN = 0;

    for (int step = 0; step < maxNewTokens; ++step) {
        // The ACL scope controller may change its decision during generation.
        scope = pickScope();
        res.scope = scope;
        float conf = 0.0f;
        for (int s = 0; s < kScopes; ++s) conf = std::max(conf, scopeProbs_[s]);
        confSum += conf;
        confN++;

        int bpred = argmax(lastBoundLogits_, kBoundaryClasses);
        res.boundary = bpred;
        if (step > 0) {
            bool endOfScope = false;
            switch (scope) {
                case ScopeWord: endOfScope = (bpred == BoundWord); break;
                case ScopePhrase: endOfScope = (bpred == BoundPhrase); break;
                case ScopeSentence: endOfScope = (bpred == BoundSentence); break;
                case ScopeParagraph: endOfScope = (bpred == BoundParagraph); break;
                case ScopeBlock:
                    endOfScope = (bpred == BoundFunction || bpred == BoundClass || bpred == BoundBlock);
                    break;
            }
            if (endOfScope) {
                // Record the first boundary even when the stop is off, so the caller can say
                // after how many tokens the ACL boundary would have ended the completion.
                if (res.firstBoundaryStep < 0) res.firstBoundaryStep = step;
                if (stopAtBoundary) {
                    res.stoppedByBoundary = true;
                    break;
                }
            }
        }

        int next = pickToken();
        if (cfg_.mtpEnabled && mtpCached_) {
            int k = step % kMtpPositions;
            res.draftChecks++;
            // Measure the draft under the same vocabulary mask as the greedy pick.
            int draft = lastMtpTop1_[k];
            if (lo != 0 || hi != kVocab) {
                const float* lg = lastMtpLogits_.data() + static_cast<size_t>(k) * kVocab;
                draft = lo + argmax(lg + lo, hi - lo);
            }
            if (draft == next) res.acceptedDrafts++;
        }
        res.tokens.push_back(next);
        forwardToken(next, hints);
    }

    res.cycles = lastCycles_;
    res.acceptanceRate = res.draftChecks ? static_cast<double>(res.acceptedDrafts) / res.draftChecks : 0.0;
    res.scopeConf = confN ? confSum / confN : 0.0;
    res.ms = std::chrono::duration<double, std::milli>(std::chrono::steady_clock::now() - t0).count();
    resetSequence();
    return res;
}

} // namespace ima
