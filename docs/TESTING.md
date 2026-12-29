# IMA Trainer — Testing

This file records the checks that exist and the results of completed runs. Results are copied from
real command output or emulator UI dumps; nothing here is estimated.

## Test types

| Type | What it covers | How to run |
|---|---|---|
| Release build | Kotlin compile, resources, lint vital, signing, APK packaging | `gradle --no-daemon assembleRelease` (or `./gradlew assembleRelease`) |
| Host engine harness | Spec validation, micro-training, checkpoint roundtrip | `g++ -O2 -std=c++17 -I engine/include engine/src/{spec,optimizer,model,model_train,model_infer,checkpoint}.cpp engine/host/host_main.cpp -o ima_host`, then `./ima_host` (or the CMake host build) |
| Tokenizer host CLI | BPE training, vocabulary info, encode, roundtrip | `cargo run --release --bin ima_tok -- <train/info/encode/roundtrip> ...` in `tokenizer/` |
| Tokenizer host tests | Formatted parallel encoder stream layout, `.tmp` cleanup, cancel at a progress report | `cargo test --release --offline` in `tokenizer/` (added in v1.10.0; cancel test in v1.49.15) |
| App JVM unit tests | `ConfigSplitIndex` path/config/split resolver, the prototype text layer, the prototype store, the stream identity sidecar, the saved Training-tab form and extra inputs, the Vocabulary-tab inputs, the experiment catalog, the saved Experiments-tab setup and the spinner restore rule (`app/src/test/.../ConfigSplitIndexTest.kt`, `PrototypeTextTest.kt`, `PrototypeStoreTest.kt`, `StreamIdentityTest.kt`, `TrainingFormTest.kt`, `ExperimentDefsTest.kt`, `ExperimentFormTest.kt`, `RestoreIndexTest.kt`, `TrainingExtrasTest.kt`, `VocabularyFormTest.kt`, `DatasetsFormTest.kt`, `NetErrorTest.kt`, `DatasetsResultsTest.kt`, `DownloadTextTest.kt`, `FmtBytesTest.kt`) | `gradle --no-daemon testDebugUnitTest` (added in v1.11.0; prototype text tests in v1.16.0; store tests in v1.16.1; stream identity tests in v1.19.0; training-form tests in v1.28.0; experiment catalog and form tests in v1.29.0; restore-index tests in v1.29.1; training-extras and vocabulary-form tests in v1.30.0; saved Datasets-tab form tests in v1.31.0; network error text tests in v1.31.2; saved Datasets-tab search result tests in v1.32.0; Datasets download status line tests in v1.33.0) |
| Emulator UI | Real app behavior on Android emulator API 37 (`x86_64`) | `adb install -r`, `uiautomator dump`, `screencap`, `input tap/swipe` |
| Device probe script | Hardware/software facts on a connected physical phone | `bash tools/device_probe.sh` |

The Android app module has thirty-five JVM unit-test classes since v1.49.35 (thirty-four since v1.49.25, thirty-four since v1.49.23, thirty-three since v1.49.18, thirty-two since v1.49.15, thirty-one since v1.49.14, thirty since v1.49.13, twenty-nine since v1.49.12, twenty-eight since v1.49.10, twenty-seven since v1.49.8, twenty-six since v1.49.7, twenty-five since v1.49.6, twenty-four since v1.46.0, twenty-three since v1.40.0, twenty-two since v1.39.0, twenty-one since v1.38.0, twenty since v1.37.0, nineteen since v1.36.0, eighteen since v1.34.0): `ConfigSplitIndexTest`
(12 tests since v1.43.0, added in v1.11.0, pure Kotlin), `PrototypeTextTest` (83 tests since v1.49.32, 82 tests since v1.49.30, 81 since v1.49.29, 80 since v1.49.28, 78 since v1.49.27, 77 since v1.49.26, 76 since v1.49.25, 72 since v1.49.24, 68 since v1.49.23, 64 since v1.49.5, added in v1.16.0: since v1.49.32 `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` (v1.49.33: 4th-run stamp step); since v1.49.30 `cardStateDoesNotCrossDirectories`; since v1.49.29 `cardStateRebuildsWhenTheSavedResultFileChanges`; since v1.49.28 `cardStateRebuildsWhenOnlyTheHistoryFileChanges`, `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` (renamed in v1.49.31 to `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp`); since v1.49.27 `historyViewKeyIncludesTheHeading`; since v1.49.26 `historyHeadingNamesTheShownAndStoredRuns`; since v1.49.25 `probeWindowStartAndReuseRule`, `probeRuleNeedsAllFourValuesForEveryOutput`, `historyRowsShowTheProbeBeforeAndAfter`, `previousLineShowsTheProbeGainDelta`; since v1.49.24 the held-out probe line `PrototypeFormat.probeLine` (lower / higher / no change, grouping, missing and non-numeric values, the not-measured text) and its place after the unseen line in `readyDetail`; since v1.49.23 the repeat marker `PrototypeReport.repeatOfNewest` / `sameResult` and the ` · same numbers as #N` suffix of `formatHistory` for both shown ranges),
`ChartTextTest` (9 tests since v1.49.37, 7 in v1.49.36, 5 in v1.49.35: the screen-reader text of the charts — line with data (points, last, min, max), 1 point / no data / `Line chart` fallback, every histogram row, rounding + index fallback label + zero total + `Histogram` fallback, and `Locale.GERMANY` keeps the dot decimal; since v1.49.36 `rowTextIsOneRuleForDrawingAndDescription` (`rowLabel` / `rowValue`), `lineWithNonFiniteValueSaysSo` (NaN, +∞, −∞) and the zero-total case reads `no data yet`; since v1.49.37 `nonFiniteSeriesFailsTheDrawableCheck` (`allFinite`) and `zeroTotalHistogramHasNoBarsToDraw` (`hasBars`, the shared words and title) plus `lineWithDataNamesPointsLastMinMax` uses `LOSS_NEXT_TITLE`; since v1.49.38 `lineStateTellsEmptyNonFiniteAndData` replaces the `allFinite` check and `zeroTotalHistogramHasNoBarsToDraw` pins `total()` / `hasBars(total)`),
`FmtBytesTest` (7 tests since v1.49.40, 6 in v1.49.39, 5 in v1.49.34, class added in v1.49.18: 0/1/1023 B and the last KB value, the KB/MB switch, the MB/GB switch, and a scan around both switch points with no `1024.` text; since v1.49.34 `screenNumbersUseTheUsLocale`: `Locale.GERMANY`, restored in `finally`, checks `fmtUs` for `%.2e`, `%.1f s`, `%.3f` / `%.0f`, `%,d`, `%.4f`, `%-3d`, `%.1f%%` and `fmtBytes(1_200_000)`; since v1.49.39 `usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone`: `ar-EG` and `hi-IN-u-nu-deva`, restored in `finally`, check `%,d` = `5,483`, `%.1f%%` = `12.5%`, `%02x` = `ab` and `%02x%02x` = `00ff`, all ASCII; premise asserted on `DecimalFormatSymbols.getZeroDigit()` since v1.49.40); since v1.49.40 `generatedNamesStayAsciiUnderNonAsciiDigitLocales`: `ar-EG`, `fa-IR` and `hi-IN-u-nu-deva`, restored in `finally`, assert that the default `SimpleDateFormat("MMdd_HHmmss", locale)` prints a non-ASCII digit, then check `fmtStamp("MMdd_HHmmss", 0L)` matches `[0-9]{4}_[0-9]{6}` and equals the `Locale.US` formatter),
`ExperimentReportTest` (12 tests since v1.46.1, added in v1.46.0: header lines, empty and capped
bodies, newest-first order, run blocks with question/error/setup/arms/note and defaults, arm summary
with metrics, mask notes and error arms; since v1.46.1: saved arm config line, non-object arm
entries skipped, non-object run entries not counted),
`TokenStreamsTest` (10 tests, new in v1.49.22: `TokenStreams.disabledReason` for idle with a stream, the tokenization job named first when both are busy, a training run, and no stream; `notDeletableReason` internal-only; `nextKeyAfterDelete` middle / newest / oldest / single / empty / invalid positions; `deleteMessage` text and size; `deletedNote`), `TokenizeJobTest` (15 tests since v1.49.21, added in v1.49.15, line texts since v1.49.16, typed `Phase` and text-token unit since v1.49.17, one `State` snapshot and `doneNote()` since v1.49.18, `statusLine(state)` since v1.49.19, source size in the running line since v1.49.20, the `isRunning(state)` rule since v1.49.21: the Training-tab tokenization job state — one job at a time, reset on a new job, progress values, cancel request ignored when idle, progress and cancel ignored after the end, `begin("")` refused, `end(Phase.RUNNING)` refused, `end(phase, note)`, `doneNote()` with and without the parallel part; and the job line texts: running progress with and without the cancel tap, the byte boundary (`1_048_575` B → `1.0 MB`), the source size (`0 B / 25.5 MB` … `8.0 MB / 25.5 MB`; a negative size counts as unknown), done notes (parallel and streaming), cancelled with and without progress, failed with the file name and with or without error text, idle/cleared, a captured snapshot keeps its own text; no native code loaded), `FmtBytesTest` (4 tests since v1.49.19, added in v1.49.18: the UI byte-size text at the unit boundaries — 0/1/1023 B, `1_048_524` → `1023.9 KB`, `1_048_525` and `1_048_575` → `1.0 MB`, `1_073_689_395` → `1023.9 MB`, `1_073_689_396` and `1_073_741_823` → `1.00 GB`, and scans around both boundaries in which no text starts with `1024.`; pure Kotlin; the away-from-the-boundary values 200.0 KB, 1.1 MB, 1.50 GB, 12.0 MB and 2.50 GB sit in the two switch tests), `PrototypeStoreTest` (13 tests since v1.49.31, 12 tests since v1.49.29, 11 since v1.49.28, 10 tests added in v1.16.1, temporary directories through the internal
`File` overloads of `PrototypeStore`), `CoreHistoryTest` (11 tests since v1.49.41 (3 CSV export tests), 8 in v1.49.8–v1.49.40 (probe fields since v1.49.25, 32-run append since v1.49.26): the history entry,
62 string forms of org.json `optDouble`, the hex float difference, the non-finite refusal, the append
rule, the seed rule and `PrototypeStore` history through the core; since v1.49.41 `PrototypeHistoryText.csvText` → `CoreNative.historyCsv`: header + rows built with `historyAppend`, empty and non-object arrays with zero values kept, RFC 4180 quoting, reader rules, a quoted newline), `CoreEvalTest` (7 tests since
v1.49.11, new in v1.49.10: mask rules against the replaced Kotlin rule, labels, `idsFromLabel` over
every BMP character and 33 fixed labels, org.json mask reads, the reference choice on 20 result
shapes and the `%.3f` text against `Math.log`; added in v1.49.11: `specConstantsMatchTheCoreRules`
and the `Math.log` text sweep over every id 2..256,000 in place of the 561-id sample), `CoreProtoTest` (3 tests, added in v1.49.12: the Kotlin spec tables locked to the core rules (`RATE_CHOICES`, `AUTO_BUDGETS`, `AUTO_BUDGET_PREF_KEYS`, the Custom budget limits, the engine rate range), the rate texts against a `BigDecimal` oracle over the engine range, and `customChunksFromTyped` against the replaced Kotlin parsing on 43 texts × 7 last-valid values), `CoreReportTest` (5 tests, added in v1.49.14: the replaced Kotlin report helpers as the oracle — the boundary-hit and start line, the sample summary, the longer-sample meta line and report block, the manual-check line, the spec summary and the check rows, with invalid JSON as an empty object), `CoreStreamTest` (4 tests, added in v1.49.13: the replaced Kotlin rules and texts as the oracle — the budget need and stream choice, the readable / saved-stream choice, the skipped-unreadable list and note, and the offset, short-stream, mismatch, unreadable and Continue-hint texts, with `Long.MIN_VALUE` / `Long.MAX_VALUE` counts), `StreamIdentityTest` (7 tests since v1.45.0, added in v1.19.0,
temporary directories and stream files for the `stream.json` sidecar and the SHA-256
calculation) and `TrainingFormTest` (5 tests since v1.28.1, added in v1.28.0: defaults, stored-form round trip,
engine config JSON `configJson` with the gating rules, max chunks 0 = all, clamping and
per-field fallback including v1.28.0 keys and negative counts), `ExperimentDefsTest` (5 tests,
added in v1.29.0: 13 unique experiment ids, the default experiment exists, each description
text is not empty, `needsTwoFiles` equals "any arm uses file B", `chunkTokensIndex` maps only
the four chunk-token choices) and `ExperimentFormTest` (4 tests, added in v1.29.0: defaults,
JSON round trip, clamping and per-field fallback including non-string file keys and the
1024-character limit, stored experiment ids checked against the catalog) and `RestoreIndexTest`
(7 tests since v1.44.0, added in v1.29.1: a listed key wins over the previous position; a deleted or unknown
key falls back to the previous position clamped, the first item after a rebuild; a shorter list
clamps; an empty list gives 0), `TrainingExtrasTest` (5 tests since v1.30.1, added in v1.30.0: defaults and
per-field fallback including non-string values and an intentionally empty prompt, round trip,
live clamps, stored bad values; `scopeAndDomainLabelsMatchTheCounts` added in v1.30.1) and `VocabularyFormTest` (3 tests, added in v1.30.0: defaults and
fallback, round trip, choices and clamp) and `DatasetsFormTest` (5 tests since v1.31.1, added in v1.31.0:
defaults and per-field fallback including non-string values, round trip, live clamps with
trimming, de-duplication and bounds, stored bad values; `keepListedKeepsOnlyListedPathsInOrder`
added in v1.31.1: a saved list keeps only listed paths in saved order, trimmed and
de-duplicated), `UpdateCacheTest` (9 tests since v1.49.9, added in v1.49.7: `sizeAndDigestMatchIsAReusableDownload`,
`sizeMismatchOrOtherDigestIsAMiss`, `unreadableOrMissingHashIsAMissWhenTheReleaseListsADigest`,
`noReleaseDigestNeedsOnlyASizeMatch`, `verifiedTextFollowsTheHit`,
`hashIsNeededOnlyWhenTheDigestCanDecide` (added in v1.49.8: named codes and `cachedApkNeedsHash`),
`decisionHashesOnlyWhenTheHashCanDecide` and `decisionFollowsTheHashOutcome` (added in v1.49.9:
`cachedApkDecision` with a counting lambda and an explicit expected-hit table), and
`coreHashOfACachedFileFeedsTheDecision` with a temp file hashed by `CoreNative.sha256File`),
`UpdateVersionTest` (6 tests since v1.49.8; `newerReleaseWinsPartByPart`,
`missingOrNonNumericPartsCountAsZero`, `prefixesSuffixesAndSpacesAreHandled` through
`CoreNative.versionNewer`, and `networkErrorKindsThroughTheCore` for kinds 1, 2, 3 and another kind
through `CoreNative.netError`, added in v1.49.6; and `trimMatchesKotlinStringTrimForEveryBmpChar`,
added in v1.49.7: the core rule against the replaced Kotlin rule for all 65,536 BMP characters,
before and after the numbers; it found 720 differences from the ASCII-only digit parse; and
`multiDigitInputsMatchKotlinToIntOrNull`, added in v1.49.8: 22 multi-digit pairs against the replaced
Kotlin rule, incl. an astral digit), `NetErrorTest` (2 tests, added in v1.31.2; since v1.49.6 the text
comes from the core `netError`: `UnknownHostException`,
`ConnectException`, `NoRouteToHostException` and `SocketTimeoutException` give `NetError.TEXT` =
`network unavailable (no connection or timeout)`; an `IOException` with another message, a
`RuntimeException` and an exception without a message keep their own text), `DatasetsResultsTest` (3 tests, added in v1.32.0: a search API array becomes the saved rows with trim, dropped empty/repeated ids and bounds; 20-row cap, 200-character id cut and JSON round trip; bad stored values fall back and a 3,000,000,000 count clamps to `MAX_COUNT` instead of wrapping; a row with a missing or numeric id is dropped in `fromSearch` (v1.32.1)), `DownloadTextTest` (2 tests, added in v1.33.0: `begin`, `progress` with the byte sizes, `failed` and `finished` lines; the `IDLE` and `BUSY` texts), `SystemChecksTest` (6 tests, added in v1.34.0; since v1.35.0 these six tests call the Rust core through JNI — the host build of `libima_core.so` built by the Gradle task `buildCoreHost` (`cargo build --release --locked --lib` since v1.35.1) — so they are the parity tests of the Rust port; v1.35.1 adds level assertions for `withResult` on WARN/INFO base rows: `percentOf`, `bar` and `maskToken`; storage rows for microSD, internal, not microSD and unknown free space, the internal-storage split (`PARTLY INTERNAL` / `IN INTERNAL`) and permission lost; dataset rows for none, partial, half, complete, empty, gated / auto / false; token rows for unset, set, testing, valid, rejected, no access and not checked, the gated-dataset note and typed results; Vulkan and OpenCL stages with full device names; `App CPU` and RAM rows; v1.34.1 adds the provenance chips, the gated note and `withResult(c, HfAuth.Result)`), `HfAuthTest` (4 tests since v1.34.1, added in v1.34.0: 200 answer with user name and role, bare JSON and non-JSON; 401, 403, 503 and network error texts; v1.34.1 adds the `Status` of every answer, the gated access codes 200/206/301/302/303/307/308/401/403/500, `firstFile` on a top-level tree and the empty-token answers before any request), `DatasetSummaryTest` (3 tests since v1.34.1, added in v1.34.0: tree totals, JSON round trip, empty and bad values; verified manifest bytes per dataset and in total, negative sizes clamped, the internal-storage split `appFiles`/`appBytes`; v1.34.1 adds the inspected meta round trip) and `CpuSamplerTest` (2 tests since v1.34.1, added in v1.34.0: app CPU percent between refreshes, 0 %, 100 % clamp and unusable samples; v1.34.1 adds the 4 s window limit). `ConfigSplitIndexTest` and `RestoreIndexTest` are pure
Kotlin; the other classes use the real `org.json` classes through
`testImplementation("org.json:json:20240303")`. All run with
`gradle --no-daemon testDebugUnitTest`. The test classes use no Android classes; the form
classes under test (`TrainingForm`, `TrainingExtras`, `ExperimentForm`, `VocabularyForm`,
`DatasetsForm`) import
`android.content.Context` for `load`/`save` only, and since v1.30.1 these call `PrefsJson`
(`Storage.prefs`); the parse, clamp and JSON code they test runs on the host JVM.
Since v1.35.0 the Rust core crate `appcore/` has host unit tests (`cargo test --release` in
`appcore/`): 50 since v1.45.1 (35 since v1.40.0, 27 since v1.39.1, 26 since v1.39.0, 23 since v1.38.1, 22 since v1.38.0, 19 since v1.37.1, 14 since v1.36.0) — 7 system-check tests
(`lib.rs`; numbers and mask, storage targets, dataset share, token row and result, GPU stages,
CPU and RAM, JNI field order), 7 hash and manifest (8 on Unix hosts, where the descriptor test
also runs), 5 HF tree, 4 HF metadata/search, 4 saved Datasets JSON tests, 8 saved screen-form
tests (`forms.rs`), 2 download status tests, 4 config/split tests, 3 restore-index tests,
4 streamidentity tests and 2 shared field-reader tests (`jsonfields.rs`). The `hash.rs` tests
cover known SHA-256 vectors, trickling and interrupted readers, error results, descriptor ownership,
valid/CRLF manifest, bad lines, duplicates, missing file, hash mismatch, blob sizes, empty
`state.json`, engram magic; the `forms.rs` tests add the org.json numeric-string gate cases in
v1.40.1 and run through the moved `jsonfields.rs` readers since v1.45.1. The Gradle task `buildCoreHost` builds the host library before
`testDebugUnitTest`; the host benchmarks are `cargo run --release --example bench` in `appcore/`
(pure Rust, including the 64 MiB SHA-256 and `verify_manifest` workloads, the tree bench with
`IMA_TREE_BENCH`, the metadata/search bench with `IMA_META_BENCH` and the saved-results bench
with `IMA_SAVED_BENCH` and the saved-forms bench with `IMA_FORMS_BENCH=1`), `tools/HashBench.java`
(Java `MessageDigest` baseline), `tools/TreeBench.java` (org.json baseline of the tree parse
replaced in v1.37.0), `tools/MetaBench.java` (org.json baseline of the search rows and
metadata replaced in v1.38.0), `tools/SavedBench.java` (org.json baseline of the saved
results, summary and metadata JSON replaced in v1.39.0), `tools/FormsBench.java` (org.json
baseline of the five saved screen forms replaced in v1.40.0) and `tools/CoreBench.java` (through
JNI, `-Dima.tree=`, `-Dima.meta=`, `-Dima.saved=`, `-Dima.forms=1`; commands in its header; fixed in v1.36.0 for the 7-argument
`nativeWithResult`). Since v1.36.0 `CoreHashTest`
(3 tests, in the twenty-three classes: known SHA-256 values, error results, a generated checkpoint
folder verified with fault messages) calls `sha256File` and `verifyManifest` through
`CoreNative`; since v1.37.0 `CoreHfTest` (3 tests: parity with the replaced `fetchTree` loop,
flat row layout, `firstFile` against the replaced Kotlin oracle incl. non-breaking spaces and
the 512-unit cut) calls `parseTree` and `firstFile`; since v1.38.0 `CoreMetaTest` (5 tests
since v1.41.1: `searchRowsOf` and typed `metaFromBodies` against the replaced Kotlin oracles
with org.json on 11 metadata cases and invalid bodies, `configSplitIndex` on the typed
metadata, the flat JNI field layout through `metaFields`, and `metaFromFields` fail-safe
lists) calls `searchRows` and
`metaFields` (the flat `Meta` fields since v1.41.0; `metaJson` text until v1.40.1); since v1.42.0 `DownloadTextTest`
(4 tests since v1.42.1: the batch status lines and byte units through `CoreNative.download*`, flat fixed list, unit sizes under `Locale.GERMANY`)
calls the download functions; since v1.43.0 `ConfigSplitIndexTest` (12 tests: the 9 v1.11.0
resolver tests unchanged, normalized lists and fail-safe field parsing, tie/glob edge rules,
data-name edges) calls the config/split functions; since v1.44.0 `RestoreIndexTest` (7 tests:
the 4 v1.29.1 tests unchanged, duplicate/empty keys, extreme positions, exact Unicode/case/digit
keys) calls `restoreIndex`; since v1.45.0 `StreamIdentityTest` (7 tests: the 6 v1.19.0 tests
unchanged, odd field types and UTF-16 name bounds) calls `streamIdentityParse` /
`streamIdentityJson`; since v1.39.0 `CoreSavedTest` (3 tests: `resultsFromSearch`
against the v1.38.1 composed path `oldFromSearch(q, Datasets.searchRowsOf(body), …)` since
v1.39.1 (numeric ids, numeric-string counts, non-object stop) on 10 search bodies × 3 queries,
`resultsJson` and `resultsFromJson` against the replaced Kotlin code with org.json on stored
results JSON, `summaryFromJson` / `summaryJson` / `metaSavedFromJson` / `metaSavedJson` on
stored summary and metadata cases, invalid bodies and stored values) calls the saved-JSON
functions; since v1.40.0 `CoreFormsTest` (8 tests since v1.40.1: the five saved screen forms,
the Training engine config JSON and clamps against the v1.39.1 org.json code with its clamp
bodies inlined in the oracle, a corpus of tricky stored bodies incl. the numeric-string
rules, every Kotlin choice list and default pinned through the core, non-finite scale → 1.0,
duplicate keys keep the last value, `null` input) calls the form functions; and
`StreamIdentityTest.hashFile*` runs
the Rust file hash.
The tokenizer crate has two host tests (`cargo test --release` in `tokenizer/`, added in v1.10.0);
other verification relies on the build, the host harness/CLI, and emulator runs.

## Build commands (Windows host, Git Bash)

```bash
# Release APK (signed with keystore/ima-release.jks via keystore.properties)
gradle --no-daemon assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk

# Host JVM unit tests (ConfigSplitIndexTest, PrototypeTextTest)
gradle --no-daemon testDebugUnitTest

# Native engine (per ABI; only needed when engine sources change)
cmake -S engine -B build/arm64 -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE=$ANDROID_HOME/ndk/28.2.13676358/build/cmake/android.toolchain.cmake \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release
cmake --build build/arm64
cp build/arm64/libima_engine.so app/src/main/jniLibs/arm64-v8a/
```

## v1.2.0 checks (2026-12-25)

### Build

* `gradle --no-daemon assembleRelease` → **BUILD SUCCESSFUL** (three builds during the task: 7m41s,
  2m46s, 2m47s; the middle and last ones after Kotlin-only changes).
* No native source changes in v1.2.0: `libima_engine.so` / `libima_tokenizer.so` are the v1.1.0
  builds for both ABIs.
* Installed on emulator API 37 (`x86_64`): `versionCode 8`, `versionName 1.2.0`, over the v1.1.0
  app data (raw `input.txt`, 11,262-token vocabulary, `auto_1224_195847.tokens`).

### Saved-result compatibility (v1.1.0 Quick result on v1.2.0)

The saved v1.1.0 Quick result (no `inMask`/`readable` candidate fields) rendered with the fallback:
* BEST `prompt: "First Citizen:\n"` → `mantlebegaccusationAEdiles` · 4 tokens · mask [16, 11262) ·
  readable chars: 26 · stopped by boundary: true · saved by v1.1.0, mask not re-checked
* #2 `prompt: "The "` → `accusationAEdiles` · 2 tokens · readable chars: 17
* #3 `prompt: "All:\n"` → `AEdiles` · 1 token · readable chars: 7

### Standard run #1 (fresh process started 21:53:49, finished 22:05:12)

| Item | Result |
|---|---|
| Data | `auto_1224_195847.tokens` (480,812 tokens, internal), vocabulary 11,262 tokens (reused) |
| Training | 128 chunks · **2,004 tokens of max 2,048** (chunks stop at EOS) · 3.05 tok/s · 5156 ms/chunk |
| Loss | EMA 18.837 · next-token 11.932 · MTP 8.450 · ACL scope 7.425 · boundary 5.697 · halt 0.892 · ponder 0.602 |
| Accuracy | top-1 1.8% · MTP top-1 0.0% · scope 1.0% · boundary 0.3% · Engram hit 13.1% |
| Depth | 2.70 cycles · flip rate 1.11e-03 · Engram confidence 0.449 |
| Checkpoint | `proto_1224_215348` (64.1 MB · weights 32,000,000 B + manifest ok) |
| Comparison line | `vs previous Quick run (32 chunks): next-token loss −0.081 · loss EMA +0.309 · top-1 accuracy +0.2% · speed −0.42 tok/s` |
| Samples | BEST `"All:\n"` → `esarfold         unless` (24 tokens, readable 14); #2 `"The "` → `abhor Mercutio` (24 tokens, readable 13); #3 `"First Citizen:\n"` → `Mercutio` (24 tokens, readable 8); all 3: mask [16, 11262), all ids inside, stopped by boundary false |
| Checks | **5 / 6 passed** — the new `training` check failed (expected exactly `chunks × 16` = 2,048, run trained 2,004). Bug in the check, not in training; fixed and verified in run #2. |

Quick baseline for comparison (v1.1.0 release build, same native libraries and config, fresh
weights): 32 chunks · 512 tokens · 3.47 tok/s · 4656 ms/chunk · loss EMA 18.529 (next-token 12.012,
MTP 8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder 0.788) · top-1 1.6% · MTP top-1 0.0%
· scope 1.0% · boundary 1.0% · Engram hit 10.0% · 3.53 cycles · flip rate 1.11e-03 · Engram
confidence 0.499.

### Standard run #2 after the check fix (fresh process started 22:17:11; READY read at 22:28:14; build with the fixed check)

| Item | Result |
|---|---|
| Training | 128 chunks · 2,004 tokens of max 2,048 (chunks stop at EOS) · 3.17 tok/s · 4954 ms/chunk |
| Loss | EMA 18.837 · next-token 11.932 · MTP 8.450 · ACL scope 7.425 · boundary 5.697 · halt 0.892 · ponder 0.602 (same as run #1: fresh process, same seed, same data and config → deterministic) |
| Accuracy | top-1 1.8% · MTP top-1 0.0% · scope 1.0% · boundary 0.3% · Engram hit 13.1% · 2.70 cycles · Engram confidence 0.449 |
| Checkpoint | `proto_1224_221711` (64.1 MB · weights 32,000,000 B + manifest ok) |
| Checks | **6 / 6 passed**: data, vocabulary, training (2,004 of max 2,048), checkpoint, mask (3/3 prompts inside [16, 11262)), samples (3/3 returned tokens, readable text 3/3) |
| Comparison line | `vs previous Standard run (128 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · speed +0.12 tok/s` (run #1 comparison against Quick: next-token −0.081, loss EMA +0.309, top-1 +0.2%, speed −0.42 tok/s) |
| Samples | same text as run #1: BEST `"All:\n"` → `esarfold         unless` (readable 14); #2 `"The "` → `abhor Mercutio` (readable 13); #3 `"First Citizen:\n"` → `Mercutio` (readable 8); all 24 tokens, all ids inside mask, stopped by boundary false |
| Detail text | `training: 128 chunks · 2,004 tokens of max 2,048 (chunks stop at EOS) · 3.17 tok/s · 4954 ms/chunk` |

### Manual check

* While the Standard run was training: "Check now" showed `Error: A training run is active. Wait
  for it to end, then check.` and training continued (75 → 78 chunks).
* On the READY Standard session with prompt `The `: completion `abhor Mercutio` (same as automatic
  sample #2, as expected for deterministic greedy decoding), tokens 24, ids (first 16 all 48 =
  space byte token; merges follow), mask [16, 11262), all ids inside true, readable chars 13,
  stopped by boundary false, 1300 ms, draft checks 24, accepted 0. Saved to
  `logs/manual_check.json` and shown again when the Dashboard is rebuilt. On the final build
  after the check fix, the same manual check returned the same completion in 1280 ms.
* Fresh-process manual check (after the audit fix): see "Audit-fix verification" below.

### Audit-fix verification (final v1.2.0 build, fresh process)

After the audit fix (manual check loads the latest valid checkpoint when the session has no trained
tokens, shows the session used and all returned ids; one shared `maskedCompletion` helper):
* Installed the final build (`versionCode 8`) over the app data and launched a fresh process
  (pid 13678); the saved Standard result rendered READY with `AUTOMATIC CHECKS 6 / 6 passed`.
* Manual check on the fresh process with prompt `The `: `session: loaded checkpoint
  proto_1224_221711`; completion `abhor Mercutio`; tokens 24 · ids 48 × 18, 4029, 48, 2941, 48
  (all 24 ids shown); mask [16, 11262) · all ids inside: true · readable chars: 13; stopped by
  boundary: false · 1054 ms · draft checks: 24 · accepted: 0. Before this fix the audit found the
  same action returned a fresh-weight completion (`lazy`, 1 token) because a new process starts
  with fresh weights.
* Training-tab probe after the refactor (prompt `The quick brown fox`): tokens 48 × 8, vocab mask
  [16, 11262) (byte tokens + merges), `all ids inside mask: true`, scope phrase, boundary paragraph,
  cycles 1, draft checks 8, accepted 0, stopped by boundary false, 1057 ms.
* Not repeated on this final build: a full Standard run (the training/engine path is unchanged from
  run #2; the saved Standard result is shown and was used by the manual check).
* In-app updater after the v1.2.0 release was published: Settings → Check now on the final build
  reported `Up to date: v1.2.0 (latest release: v1.2.0)` (last check 2026-12-24 22:46:33 local
  emulator time), so the app reads the new Release from `/releases/latest`.

### Training tab probe and causal card

* "Causal training and masked generation" card visible and readable (past-tokens-only attention,
  real next-token target, MTP next 1–3 tokens as auxiliary task, generation picks only ids in
  [16, vocab size)).
* Probe with prompt `The quick brown fox`: completion 8 spaces (tokens 48 × 8), `vocab mask: [16,
  11262) (byte tokens + merges)`, `all ids inside mask: true`, scope phrase, boundary paragraph,
  cycles 1, draft checks 8, accepted 0, stopped by boundary false, 1269 ms.
* Metrics shown on the Training tab after the Standard run: top-1 1.80%, scope 1.00%, boundary
  0.30%, Engram hit 13.10%, confidence 0.449, flip rate 1.115e-03 (total flips 339,069,337), avg
  depth 2.702; depth histogram 1 cycle 637 (32%), 2 cycles 280 (14%), 3 cycles 131 (7%), 4 cycles
  956 (48%); scope histogram word 577, phrase 513, sentence 426, paragraph 486, block 2.

### Not tested in v1.2.0

* Physical Redmi Note 7 Pro (`arm64-v8a` runtime), see below.
* Long budget (512 chunks) on the emulator.
* Offline automatic prototype (download-failure path) and the permission-lost SAF path.

## Earlier checks (summary)

| Version | Result |
|---|---|
| v1.0.0 | Host spec 256,000,000 params / 32,000,000 bytes exact; host checkpoint roundtrip byte-identical; tokenizer CLI training + roundtrip; emulator training and checkpoint verify |
| v1.0.1 | Emulator in-app update v1.0.0 → v1.0.1: download, size + SHA-256 verified, installer, next start `Up to date` |
| v1.0.2 | Emulator with virtual SD card: microSD SAF download, vocabulary build from card raw file, token stream on card, switch to internal storage |
| v1.0.3 | Emulator: SD tokenized bytes counted on Dashboard (`tokenized 1.1 MB`), experiment 1 on SD stream, tokenize raw → card |
| v1.0.4 | Emulator fresh state: download Tiny Shakespeare, build 11,262-token vocabulary, tokenize, Quick READY, checkpoint |
| v1.0.5 | Emulator: raw-only reuse, vocabulary build, Quick READY; Stop scoping with manual run active |
| v1.1.0 | Emulator: masked sample `mantlebegaccusationAEdiles` with mask [16, 11262), probe masked, RUNNING/STOPPED/READY states, new charts and histograms |

## Tests that need physical hardware (not done)

* `arm64-v8a` library runtime on a Redmi Note 7 Pro (Snapdragon 675, Adreno 612, 4 GB RAM,
  Android 10): real tokens/s, thermal behavior, process survival in background, microSD SAF folder
  on real storage, scheduler affinity on real big.LITTLE cores.
* `tools/device_probe.sh` output for the phone (topology, thermal zones, storage, GPU loaders).

### v1.3.0 prototype start mode (emulator API 37, x86_64, final build)

Installed the final build (`versionCode 9`, `versionName 1.3.0`) over the v1.2.0 app data (saved
Standard result and `proto_1224_221711`). Fresh app process.

* Saved v1.2.0 result: rendered READY with `AUTOMATIC CHECKS 6 / 6 passed` and no `start:` line (the
  result predates the field). The new start-mode spinner showed `Start: fresh weights`; the hint
  named `load proto_1224_221711 (2004 tokens trained)`.
* Quick, fresh (default; name time 22:58:02, READY at 23:00:57, checkpoint `proto_1224_225802`):
  `start: fresh weights (same deterministic start every run)`; 32 chunks · 512 tokens of max 512 ·
  3.24 tok/s · 4999 ms/chunk; loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957,
  boundary 5.244, halt 1.155, ponder 0.788); top-1 1.6% · MTP 0.0% · scope 1.0% · boundary 1.0% ·
  Engram hit 10.0%; 3.53 cycles · flip rate 1.11e-03 · Engram confidence 0.499;
  `vs previous Standard run (128 chunks): next-token loss +0.081 · loss EMA −0.309 · top-1 accuracy
  −0.2% · speed +0.07 tok/s`; 6/6 checks. Loss and accuracy equal the fresh-process v1.1.0 Quick
  baseline (same seed, same stream), so the fresh reset gives the same starting weights.
* Quick, continue from latest checkpoint (name time 23:01:35, READY at 23:04:15, checkpoint
  `proto_1224_230135`): `start: continued from proto_1224_225802 (512 tokens trained before this
  run)`; 32 chunks · 512 tokens of max 512 · 3.32 tok/s · 4878 ms/chunk; loss EMA 18.757 (next-token
  12.069, MTP 8.403, scope 6.286, boundary 5.873, halt 0.889, ponder 0.566); top-1 1.4% · scope 0.6%
  · boundary 0.0% · Engram hit 43.8%; 2.31 cycles · flip rate 1.12e-03 · Engram confidence 0.557;
  `vs previous Quick run (32 chunks): next-token loss +0.056 · loss EMA +0.229 · top-1 accuracy
  −0.2% · speed +0.08 tok/s`; 6/6 checks. The hint then named `proto_1224_230135 (1024 tokens
  trained)`, so the model counted 512 + 512 processed tokens. In this check, more steps on the same
  512-token slice did not lower the loss.
* Quick, fresh again after the trained session (READY at 23:08:07, checkpoint `proto_1224_230457`):
  `start: fresh weights`; 32 chunks · 512 tokens of max 512 · 3.29 tok/s · 4901 ms/chunk; loss EMA
  18.529 / next-token 12.012 / MTP 8.406 / scope 5.957 / boundary 5.244 / halt 1.155 / ponder 0.788;
  top-1 1.6% · MTP 0.0% · scope 1.0% · boundary 1.0% · Engram hit 10.0%; 3.53 cycles · flip rate
  1.11e-03 · Engram confidence 0.499 — identical to the first fresh run, so the reset replaces a
  trained session with the same fresh weights; `vs previous Quick run (32 chunks): next-token loss
  −0.056 · loss EMA −0.229 · top-1 accuracy +0.2% · speed −0.03 tok/s`; 6/6 checks.
* Hardware screen on the first v1.3.0 build: the scheduler section loaded through the new
  `Engine.schedulerJson()` wrapper (topology and `active profile: balanced …` rendered, no
  exception); the benchmark button (`Engine.benchCpu`) was not pressed.
* Not exercised in this round: Continue with no valid checkpoint, Continue with a vocabulary-lock
  mismatch (both are code paths that return a clear error).

### v1.3.0 final build after the audit fixes (emulator API 37, x86_64)

The audit pass on the first build found that the Continue path loaded a checkpoint before checking
`Engine.training` (a race with a manual training run), and the Dashboard Save checkpoint button had
no guard. Fixes: `Engine.loadCheckpoint`, `saveCheckpoint` and `generate` run only when no training
is active (error JSON otherwise) and hold the session read lock for the call; `resetSession()`
returns a reason on failure; `AutoPrototype.latestValidCheckpoint` is shared; the Dashboard hint is
cached (no per-tick checkpoint scan). Final APK rebuilt (`gradle --no-daemon assembleRelease` →
BUILD SUCCESSFUL in 2m 53s; 11,583,648 bytes, SHA-256
`26a7ec0e654220716b71b9a52f930c487986e3e829b37deb49f0cd0171743b87`, versionCode 9, same key).

* Installed over the earlier v1.3.0 data; saved Quick result rendered READY and the hint named
  `load proto_1224_230457 (512 tokens trained)`.
* Quick, fresh (default; checkpoint-name time 23:23:48, READY at 23:26:55, `proto_1224_232348`):
  `start: fresh weights (same deterministic start every run)`; 32 chunks · 512 tokens of max 512 ·
  3.14 tok/s · 5144 ms/chunk; loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957,
  boundary 5.244, halt 1.155, ponder 0.788); top-1 1.6% · MTP 0.0% · scope 1.0% · boundary 1.0% ·
  Engram hit 10.0%; 3.53 cycles · flip rate 1.11e-03 · Engram confidence 0.499;
  `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy
  +0.0% · speed −0.15 tok/s`; 6/6 checks (same deterministic values as before).
* Quick, continue (checkpoint-name time 23:27:12, READY at 23:30:18, `proto_1224_232712`):
  `start: continued from proto_1224_232348 (512 tokens trained before this run)`; 32 chunks ·
  512 tokens of max 512 · 3.34 tok/s · 4869 ms/chunk; loss EMA 18.757 (next-token 12.069, MTP
  8.403, scope 6.286, boundary 5.873, halt 0.889, ponder 0.566); top-1 1.4% · scope 0.6% · boundary
  0.0% · Engram hit 43.8%; 2.31 cycles · confidence 0.557; `vs previous Quick run (32 chunks):
  next-token loss +0.056 · loss EMA +0.229 · top-1 accuracy −0.2% · speed +0.20 tok/s`; 6/6 checks;
  the hint then showed `proto_1224_232712 (1024 tokens trained)`.
* Training guard: started a manual Training-tab run (max chunks 40); at `State: running`, 3 / 40
  chunks (model 1078 tokens), pressed Dashboard → Save checkpoint. The toast showed
  `Save failed: A training run is active. Wait for it to end or stop it first.`, the app process
  stayed alive and the run continued. The manual run was then stopped from the Training tab; the
  foreground service ended.
* In-app updater after the v1.3.0 release was published: Settings → Check now reported
  `Up to date: v1.3.0 (latest release: v1.3.0)` (last check 2026-12-24 23:35:26 local emulator time),
  so the app reads the new Release from `/releases/latest`.
* Not exercised on the final build: Continue with no valid checkpoint, Continue with a vocabulary-lock
  mismatch, the Hardware screen (including the benchmark wrapper), and the Continue-refused-while-
  training path (the Save checkpoint guard above exercises the same `withModelIfIdle` check).

### v1.3.1 run history and Long budget (emulator API 37, x86_64)

Final build (`versionCode 10`, `versionName 1.3.1`) installed over the v1.3.0 data.

* Saved v1.3.0 continue result rendered READY; `RUN HISTORY — newest first (1 run)` showed the
  seeded entry: `#1 12-24 23:27 · Quick 32 chunks · from proto_1224_232348 (512 tokens before)` /
  `512 tokens · EMA 18.757 · next 12.069 · top-1 1.4%` / `3.34 tok/s · proto_1224_232712`. (The
  first build's header said "last 1 runs"; the wording was fixed and the APK rebuilt.)
* Quick, fresh (default; checkpoint-name time 23:50:13, READY at 23:53:18, `proto_1224_235013`):
  `start: fresh weights (same deterministic start every run)`; 32 chunks · 512 tokens of max 512 ·
  3.28 tok/s · 4918 ms/chunk; loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957,
  boundary 5.244, halt 1.155, ponder 0.788); top-1 1.6% · MTP 0.0% · scope 1.0% · boundary 1.0% ·
  Engram hit 10.0%; 3.53 cycles · flip rate 1.11e-03 · Engram confidence 0.499;
  `vs previous Quick run (32 chunks): next-token loss −0.056 · loss EMA −0.229 · top-1 accuracy
  +0.2% · speed −0.06 tok/s`; 6/6 checks. `RUN HISTORY — newest first (2 runs)` then showed
  `#1 12-24 23:52 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 18.529 · next 12.012 ·
  top-1 1.6%` / `3.28 tok/s · proto_1224_235013`, followed by the seeded `#2` continue run.
* Long budget run, fresh weights (checkpoint-name time 23:54:10, READY at 00:38:37, checkpoint
  `proto_1224_235410`, about 44 minutes): `start: fresh weights (same deterministic start every
  run)`; 512 chunks · 7,968 tokens of max 8,192 (chunks stop at EOS) · 3.01 tok/s · 5171 ms/chunk;
  loss EMA 18.759 (next-token 11.999, MTP 8.458, ACL scope 6.842, boundary 5.522, halt 0.919,
  ponder 0.593); top-1 1.7% · MTP 0.0% · scope 0.9% · boundary 0.2% · Engram hit 16.8%; 2.48 cycles ·
  flip rate 1.12e-03 · Engram confidence 0.505; `vs previous Quick run (32 chunks): next-token loss
  −0.013 · loss EMA +0.230 · top-1 accuracy +0.2% · speed −0.27 tok/s`; `AUTOMATIC CHECKS 6 / 6
  passed` (training: 512 / 512 chunks · 7,968 tokens of max 8,192; checkpoint: `proto_1224_235410` ·
  64.1 MB · weights 32,000,000 B + manifest ok; mask: 3 / 3 prompts · all ids inside [16, 11262);
  samples: 3 / 3 prompts returned tokens · readable text: 3 / 3).
* Long samples, best first: BEST prompt `The ` → `Wherein` ×15 (15 tokens, readable chars 105,
  stopped by boundary: true); #2 prompt `All:\n` → `Wherein` ×15 (same); #3 prompt `First Citizen:\n`
  → `ileebbDuke` + `Wherein` ×11 (14 tokens, readable chars 87, stopped by boundary: true). All ids
  are inside mask [16, 11262). The Long samples repeat one word and stop at the ACL boundary, and
  the loss stays near the uniform-guess value: more tokens on this small slice did not produce
  readable sentences.
* `RUN HISTORY — newest first (3 runs)` after the Long run: #1 `12-25 00:38 · Long 512 chunks ·
  fresh weights` / `7,968 tokens · EMA 18.759 · next 11.999 · top-1 1.7%` / `3.01 tok/s ·
  proto_1224_235410`; #2 the Quick fresh run (`proto_1224_235013`); #3 the seeded Quick continue
  run (`proto_1224_232712`).
* Audit fixes then rebuilt the APK (build 25, 3m 31s; the final release APK) and installed it over
  the app data: history reloaded as 3 runs. Quick, fresh again (checkpoint-name time 00:53:43,
  READY read at 00:57:24, checkpoint `proto_1225_005343`): 32 chunks · 512 tokens of max 512 ·
  2.80 tok/s · 5815 ms/chunk; the same deterministic values as the earlier fresh Quick runs (loss
  EMA 18.529, next-token 12.012, MTP 8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder
  0.788; top-1 1.6% · MTP 0.0% · scope 1.0% · boundary 1.0% · Engram hit 10.0%; 3.53 cycles; flip
  rate 1.11e-03; Engram confidence 0.499); `vs previous Long run (512 chunks): next-token loss
  +0.013 · loss EMA −0.230 · top-1 accuracy −0.2% · speed −0.22 tok/s`; 6/6 checks. Samples best
  first: `mantlebegaccusationAEdiles` (4 tokens, readable 26, boundary stop true), `accusationAEdiles`
  (2 tokens, readable 17, boundary stop true), `AEdiles` (1 token, readable 7, boundary stop true);
  all ids inside mask [16, 11262). `RUN HISTORY — newest first (4 runs)` showed the new Quick run
  (#1), the Long run (#2), the earlier Quick fresh run (#3) and the Quick continue run (#4).
* Not exercised: the seed-persist change (history file missing, then a stopped/error run); `adb
  root` is refused on this production build, so the history file cannot be removed without wiping
  app data. A stopped or error run appending nothing was not re-triggered on this build.
* In-app updater after the v1.3.1 release was published: Settings → Check now reported
  `Up to date: v1.3.1 (latest release: v1.3.1).` (`Last check: 2026-12-25 01:01:08`). The GitHub
  API `/releases/latest` returned tag `v1.3.1`, release id 497132391, asset `IMA-Trainer-1.3.1.apk`
  11,588,184 bytes with digest `sha256:5d62bef8…`; the raw README on main holds the same hash.

Final v1.3.1 APK after the audit fixes: 11,588,184 bytes, SHA-256
`5d62bef80b707a613bc8f0b11f35b000ce8bd925aaf1e1f67241e674c541f938`, versionCode 10, versionName
1.3.1, same key (`apksigner verify --print-certs`: `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`);
`aapt2 dump badging`: native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK.

### v1.4.0 checkpoint choice for Continue (emulator API 37, x86_64)

Build (`gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 34s), installed over the
v1.3.1 data (saved continue result and 5-run history).

* Saved v1.3.1 result rendered READY. Under `Start: fresh weights` the checkpoint spinner was
  disabled and showed `Latest valid: proto_1225_005343`; the hint read `Fresh: reset the session to
  the same deterministic weights before training. Continue (latest valid checkpoint): load
  proto_1225_005343 (512 tokens trained) first, then train the selected budget again from the start
  of the token stream.`
* Start mode → `Start: continue from a checkpoint` enabled the selector. Its list: `Latest valid:
  proto_1225_005343` plus 12 valid checkpoints: `proto_1225_005343 · 512 tokens`,
  `proto_1224_235410 · 7,968 tokens`, `proto_1224_235013 · 512 tokens`,
  `run_1224_233140 · 1,168 tokens`, `proto_1224_232712 · 1,024 tokens`,
  `proto_1224_232348 · 512 tokens`, `proto_1224_230457 · 512 tokens`,
  `proto_1224_230135 · 1,024 tokens`, `proto_1224_225802 · 512 tokens`,
  `proto_1224_221711 · 2,004 tokens`, `proto_1224_215348 · 2,004 tokens`,
  `proto_1224_204006 · 512 tokens`.
* Chose `proto_1224_232348 · 512 tokens` (an older checkpoint, not the latest): the spinner showed
  it and the hint changed to `Continue (chosen checkpoint): load proto_1224_232348 (512 tokens
  trained) first, then train the selected budget again from the start of the token stream.`
* Quick, continue with the chosen checkpoint (checkpoint-name time 01:14:24, READY read at 01:17:50,
  `proto_1225_011424`): `start: continued from proto_1224_232348 (512 tokens trained before this
  run)` — not the latest `proto_1225_005343`; 32 chunks · 512 tokens of max 512 · 3.03 tok/s ·
  5337 ms/chunk; loss EMA 18.719 (next-token 12.041, MTP 8.461, ACL scope 6.437, boundary 5.517,
  halt 0.913, ponder 0.578); top-1 2.1% · MTP 0.0% · scope 0.4% · boundary 0.0% · Engram hit 43.8%;
  2.31 cycles · flip rate 1.11e-03 · Engram confidence 0.434; `vs previous Quick run (32 chunks):
  next-token loss +0.029 · loss EMA +0.191 · top-1 accuracy +0.6% · speed +0.24 tok/s`;
  `AUTOMATIC CHECKS 6 / 6 passed` (training 32 / 32 chunks · 512 tokens of max 512; checkpoint
  `proto_1225_011424` · 64.1 MB · weights 32,000,000 B + manifest ok; mask 3 / 3; samples 3 / 3
  readable).
* `RUN HISTORY — newest first (5 runs)` showed `#1 12-25 01:17 · Quick 32 chunks · from
  proto_1224_232348 (512 tokens before)` / `512 tokens · EMA 18.719 · next 12.041 · top-1 2.1%` /
  `3.03 tok/s · proto_1225_011424`; #2 the Quick fresh run (`proto_1225_005343`); #3 the Long run
  (`proto_1224_235410`); then the two older runs.
* After the run the selector still showed the chosen `proto_1224_232348 · 512 tokens` and the hint
  stayed on it. Reopened, the list had `Latest valid: proto_1225_011424` and `proto_1225_011424 ·
  1,024 tokens` at the top (the new checkpoint). Chose `Latest valid: proto_1225_011424`: the
  spinner showed it and the hint changed to `Continue (latest valid checkpoint): load
  proto_1225_011424 (1,024 tokens trained) first, …`.
* Back to `Start: fresh weights`: the selector was disabled (dimmed), the hint returned to the
  latest-valid text, the READY result stayed, the app process stayed alive and logcat showed no
  `FATAL EXCEPTION`.
* Not exercised: a chosen checkpoint that becomes invalid or is deleted before Start (`The chosen
  checkpoint … is not valid or no longer exists…`), the vocabulary-lock mismatch error with a
  chosen checkpoint, and the `Latest valid` Continue path on this build (unchanged code; verified
  on v1.3.0 and v1.3.1).

* Reproduced on the first v1.4.0 build and fixed before the release: after a tab switch
  (Dashboard → Training → Dashboard) the READY card lost the AUTOMATIC CHECKS lines, the RUN
  HISTORY block and the sample rows (header only), and the Continue selector stayed with its
  single initial item, so no checkpoint could be chosen. Cause: `DashboardScreen.build()` created
  new views but the per-view signature caches (including the new `ckptSig`) survived, so the
  rebuild skipped filling the new holders. Fix: `build()` resets `startHintKey`, `ckptSig`,
  `ckptChoiceNames`, `selectedCkpt`, `checksSig`, `historySig` and `samplesSig` first.
* Final build after that fix (build 27, BUILD SUCCESSFUL in 3m 15s; the release APK) installed
  over the data: Dashboard → Training → Dashboard kept the READY card with `AUTOMATIC CHECKS 6 /
  6 passed`, the 5-run history and the sample rows; switching to Continue and opening the selector
  listed `Latest valid: proto_1225_011424` plus the valid checkpoints again. Chose
  `proto_1224_232348 · 512 tokens` and ran Quick, continue (checkpoint-name time 01:43:05, READY
  read at 01:46:33, `proto_1225_014305`): `start: continued from proto_1224_232348 (512 tokens
  trained before this run)`, 32 chunks · 512 tokens of max 512 · 3.01 tok/s · 5408 ms/chunk, the
  same deterministic values as the earlier run from that base (loss EMA 18.719, next-token 12.041,
  MTP 8.461, ACL scope 6.437, boundary 5.517, halt 0.913, ponder 0.578; top-1 2.1% · MTP 0.0% ·
  scope 0.4% · boundary 0.0% · Engram hit 43.8%; 2.31 cycles; flip rate 1.11e-03; Engram confidence
  0.434); `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1
  accuracy +0.0% · speed −0.02 tok/s`; 6/6 checks (checkpoint `proto_1225_014305` · 64.1 MB ·
  weights 32,000,000 B + manifest ok). `RUN HISTORY — newest first (6 runs)` showed the new run
  (#1, `proto_1225_014305`), the earlier continue run from the same base (#2, `proto_1225_011424`),
  the Quick fresh run (#3), the Long run (#4) and two older runs. Samples: 3 prompts, 3/3 readable
  (best: 3 tokens, readable chars 12, boundary stop true). App process stayed alive; logcat showed
  no `FATAL EXCEPTION`.
* In-app updater after the v1.4.0 release was published: Settings → Check now reported
  `Installed: v1.4.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.4.0 (latest
  release: v1.4.0).`, `Last check: 2026-12-25 01:50:04`. (A check made before the release was
  published had shown `Up to date: v1.4.0 (latest release: v1.3.1).` because the installed build
  was newer than the latest release at that time.) The GitHub API `/releases/latest` returned tag
  `v1.4.0`, release id 497173013, asset `IMA-Trainer-1.4.0.apk` 11,591,716 bytes with digest
  `sha256:06c076e0…`; the raw README on main holds the same hash.

Final v1.4.0 APK: 11,591,716 bytes, SHA-256
`06c076e0af3691ada8100e2d8e336c9d152a7a459507a778fb4f7cfee0765b77`, versionCode 11, versionName
1.4.0, same key (`apksigner verify --print-certs`:
`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `aapt2 dump badging`:
native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK.

### v1.4.1 screen data after a tab switch (emulator API 37, x86_64)

Build 28 (`gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 44s) fixed the four defects;
a review pass then found three gaps, fixed in build 29 (BUILD SUCCESSFUL in 3m 29s, the release
APK): the empty Checkpoints list had the same signature as the "not drawn yet" state (no `No
checkpoints yet…` message), the Training rescan was skipped while a training run was active and
the Vocabulary rescan while a build was active. Build 29, installed over the v1.4.0 data (16
checkpoints, raw `input.txt`, two token streams), fresh app process:

* Tab-switch data (all verified): Training → `[internal] input.txt_10615.tokens (1.8 MB · ~480812
  tokens)` on first open and after Dashboard → Training; Vocabulary → `[internal] input.txt
  (1.1 MB)`; Experiments → token file A/B `[internal] input.txt_10615.tokens (480812 tokens)` and
  the description `Q: Does shared recurrent depth improve loss per token? Arms: …`; Hardware (after
  scrolling) → `selected backend: cpu / OpenCL loader: false · device: false / kernel build: false
  · ran: false · correct: false · matvec: -1.00 ms / Vulkan loader: true · devices: 1 Goldfish
  GFXStream (SwiftShader Device (LLVM 10.0.0)) / Vulkan compute backend: false (probe only in v1)`.
  On the v1.4.0 release build the same states showed `(no tokenized files yet)`, `(no raw text
  files found)`, `(none)` with an empty description, and `Probing…`.
* Training → "Tokenize raw file…" → `[internal] input.txt (1.1 MB)` (build 28; build 29 applies the
  same list restore through `restoreIndex`): created `input.txt_10615.tokens` and kept the earlier
  selection `auto_1224_195847.tokens`; choosing the new stream and switching Dashboard → Training
  kept `input.txt_10615.tokens` selected.
* Training during an active run: started a manual run (4 chunks × 16 tokens, `State: running`,
  `running · service active`), switched Dashboard → Training: the token stream spinner showed
  `[internal] input.txt_10615.tokens (1.8 MB · ~480812 tokens)` (build 28 code skipped this scan and
  would show the placeholder). The run finished and wrote `run_1225_023331`; Checkpoints listed a
  card for it and Verify reported `run_1225_023331: manifest + blobs verified, loaded`, engine
  session `64 steps / 64 tokens`.
* Checkpoints on the old data: cards rendered (`PROTO_1225_014305 · VALID LAYOUT` … with Load /
  Verify / Delete); Verify on `proto_1225_011424` (build 28) reported `manifest + blobs verified,
  loaded`, session `1024 steps / 1024 tokens`.
* After `pm clear` (fresh state; the notification permission dialog was allowed): Checkpoints
  showed `No checkpoints yet. Start a training run; checkpoints are written every N chunks and at
  the end.` on first open and after Dashboard → Checkpoints (build 28 code left this blank);
  Training showed `(no tokenized files yet)`, Vocabulary `(no raw text files found)` and
  `loaded: false — no vocabulary file yet …` without a crash.
* Fresh-state Quick run (Dashboard → Start, default Quick fresh): downloaded `input.txt`
  (Trelis/tiny-shakespeare), built the 11,262-token vocabulary (corpus exhausted), tokenized
  `auto_1225_023957.tokens` (480,812 tokens, internal), trained 32 chunks · 512 tokens of max 512
  at 2.63 tok/s · 6170 ms/chunk, loss EMA 18.529, next-token 12.012 (same deterministic values as
  earlier fresh runs), checkpoint `proto_1225_024003`, `AUTOMATIC CHECKS 6 / 6 passed`, `RUN HISTORY
  — newest first (1 run)`, card READY. Checkpoints then listed `PROTO_1225_024003 · VALID LAYOUT`
  (512 tokens, NLL 12.4196) — the redraw path after a new checkpoint — and Verify reported
  `proto_1225_024003: manifest + blobs verified, loaded` (512 steps / 512 tokens). Training listed
  the new stream `auto_1225_023957.tokens`.
* Note: right after the install the emulator showed one ANR dialog (`IMA Trainer isn't responding`;
  system log reason `Input dispatching timed out (Application does not have a focused window)`
  during the package-update dialog transition). The process was not blocked (main thread sleeping,
  0% CPU, no second `am_anr` event), and after HOME and a relaunch the app ran normally; all checks
  above ran on that process. No `FATAL EXCEPTION` in logcat.
* Not exercised: fallback when a selected token stream / raw source / experiment file is deleted
  before the next scan; the Vocabulary source list during an active vocabulary build (on the
  1.1 MB corpus the build finishes in under 2 s, too fast to switch tabs into); the 5 s rescan for
  an empty list.
* In-app updater after the v1.4.1 release was published: Settings → Check now reported
  `Installed: v1.4.1 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.4.1 (latest
  release: v1.4.1).`, `Last check: 2026-12-25 02:48:35`. (Before the check, the stored status still
  named `latest release: v1.4.0` from the pre-release check.) The GitHub API `/releases/latest`
  returned tag `v1.4.1`, release id 497222278, asset `IMA-Trainer-1.4.1.apk` 11,597,064 bytes with
  digest `sha256:2c318f2a…`; the raw README on main holds the same hash.

Final v1.4.1 APK: 11,597,064 bytes, SHA-256
`2c318f2a22fd6991c4c20adbd02da6e8905e58aa3b372fb7c895ff7768037d2a`, versionCode 12, versionName
1.4.1, same key (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `aapt2 dump
badging`: native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK.

### v1.5.0 Dashboard report (emulator API 37, x86_64)

Build 30 (`gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 4s) first verified the
feature. A review pass then changed the report (shared spec formatter, non-ready detail taken from
the saved result object, all saved runs in the history section) and build 31 (`gradle --no-daemon
assembleRelease` → BUILD SUCCESSFUL in 3m 17s) is the final APK. The checks below are from build 31
unless marked.

* Report of a saved READY result (build 31 installed over the build 30 data: saved Quick result
  `proto_1225_024003`, 1-run history, saved manual check): Dashboard → `Report (view, copy,
  share)` opened the dialog `Automatic prototype report` with a selectable text of 2,859
  characters: `IMA Trainer — automatic prototype report`; `app: 1.5.0 (versionCode 13) · package
  com.iqmax.ima`; `device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64+arm64-v8a`;
  `generated: 2026-12-25 03:18:56`; `MODEL SPEC (reported by the engine)` with `parameters:
  256000000 · packed payload: 32000000 bytes · Engram: 64000000 · valid: true`, the eight
  component lines (`acl 500,000 / 500,000 ok` … `transformer 148,100,000 / 148,100,000 ok`, printed
  by the same `specSummary` as the Dashboard spec card, whose text matched) and `vocab 256000 ·
  hidden 768 · heads 12×64`; `RESULT` / `status: READY` / `time: 2026-12-25 02:43:25` with the
  same lines as the card (`budget: Quick (32 chunks)`, `start: fresh weights (same deterministic
  start every run)`, `data: input.txt (Trelis/tiny-shakespeare)`, `vocabulary: 11,262 tokens
  (target 256,000 not reached: corpus exhausted)`, `token stream: auto_1225_023957.tokens
  (480,812 tokens, internal)`, `training: 32 chunks · 512 tokens of max 512 (chunks stop at EOS) ·
  2.63 tok/s · 6170 ms/chunk`, `loss: EMA 18.529 · next-token 12.012 · MTP 8.406`, `ACL scope
  5.957 · boundary 5.244 · halt 1.155 · ponder 0.788`, accuracy and depth lines, `checkpoint:
  proto_1225_024003 (see Checkpoints)`) — no `(N older runs kept in …)` note; `AUTOMATIC CHECKS (6
  / 6 passed)` with all six detail lines (data, vocabulary hash `69afe6f26e40`, training,
  checkpoint `64.1 MB · weights 32,000,000 B + manifest ok`, mask, samples); `SAMPLES (best
  first)` with the summary and the three prompts (`First Citizen:\n` →
  `mantlebegaccusationAEdiles`, `The ` → `accusationAEdiles`, `All:\n` → `AEdiles`) with token
  counts, mask, readable chars and boundary stop; `LAST MANUAL CHECK (not part of the automatic
  result)` (prompt `The `, session `loaded checkpoint proto_1225_024003`, text
  `accusationAEdiles`, 2 tokens, readable 17, all ids inside, boundary stop true); `RUN HISTORY
  (newest first, 1 run)` with `#1 12-25 02:43 · Quick 32 chunks · fresh weights`, `512 tokens ·
  EMA 18.529 · next 12.012 · top-1 1.6%`, `2.63 tok/s · proto_1225_024003`. Dialog buttons
  `SHARE`, `CLOSE`, `COPY`.
* READY report after a new run (build 31, 2-run history, 2,959 characters): `status: READY`,
  `time: 2026-12-25 03:24:32`, `32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.58
  tok/s`, `checkpoint: proto_1225_032109 (see Checkpoints)`, `AUTOMATIC CHECKS (6 / 6 passed)`,
  `SAMPLES (best first)`, `RUN HISTORY (newest first, 2 runs)` with `#1 12-25 03:24 · Quick 32
  chunks · fresh weights … 2.58 tok/s · proto_1225_032109` and `#2 12-25 02:43 … 2.63 tok/s ·
  proto_1225_024003`.
* Copy: `COPY` closed the dialog; the clipboard held the report — `KEYCODE_PASTE` (keyevent 279)
  into the Datasets search field pasted 2,959 characters starting `IMA Trainer — automatic
  prototype report`, with one title, `app: 1.5.0 (versionCode 13) · package com.iqmax.ima`,
  `AUTOMATIC CHECKS (6 / 6 passed)`, `RUN HISTORY (newest first, 2 runs)` and `LAST MANUAL
  CHECK`; compared with the dialog text, the only difference was the `generated:` timestamp (the
  report is built when the dialog opens). The toast `Report copied to clipboard` was not visible
  in the UI dump (the paste proves the clipboard content). Test-script note: one earlier attempt
  tapped the report button while the live run layout was still shifting, landed on the manual
  prompt field and then swiped across the on-screen keyboard, which typed text into the prompt
  field; a restart reset the field. A test accident, not an app fault.
* Share: `SHARE` opened the system share sheet (`Sharing text`) with the report preview (`IMA
  Trainer — automatic prototype report` / `app: 1.5.0 (versionCode 13) ·…`) and targets Quick
  Share, Chrome, Gemini, Drive, Messages. Back returned; the app process stayed alive; logcat
  showed no new `FATAL EXCEPTION`.
* STOPPED report (build 31): started a Quick fresh run and pressed Stop after 3 chunks. The card
  showed `STOPPED` with `Last automatic run stopped: Training ended with state 'stopped'`; the
  report had `status: STOPPED`, `time: 2026-12-25 03:19:35`, `Last automatic run stopped:
  Training ended with state 'stopped'`, `Press Start to run again.`, `start: fresh weights (same
  deterministic start every run)`, `progress: 3 chunks · 48 tokens · loss EMA 17.339 · next-token
  13.107`, `MTP 6.672 · ACL scope 2.400 · boundary 1.977`, then the unchanged manual check and the
  1-run history.
* RUNNING report (build 31, fresh state after `pm clear`): started a fresh Quick run and opened
  Report while the card showed `RUNNING` (chunks 6 / 32): the report (1,111 characters) had
  `status: RUNNING`, `time: 2026-12-25 03:43:32`, `Run in progress at step: train`, `chunks 6 / 32
  · 96 tokens · 1.98 tok/s · loss EMA 17.502 · next-token 12.870 · MTP 6.931 · ETA 3:29`, no
  checks or samples sections (not finished) and the 1-run history of the previous run.
* Fresh install with no saved result (build 31, after `pm clear`): the report (851 characters) had
  the header, the model spec, and `RESULT` / `No automatic prototype result is saved yet. Press
  Start on the Dashboard to make one.`; no checks, samples, manual check or history sections.
* The fresh-state Quick run then completed: 32 chunks · 512 tokens of max 512 · 2.45 tok/s · 6641
  ms/chunk, checkpoint `proto_1225_034336`, `AUTOMATIC CHECKS (6 / 6 passed)`; its report (2,862
  characters) had `status: READY`, `time: 2026-12-25 03:47:10` and `RUN HISTORY (newest first, 2
  runs)`.
* Build 30 (first build): report dialog for the saved READY result (2,659 characters, spec
  component lines indented by two spaces), manual-check section after a fresh-process manual
  check (2,875 characters), Copy (2,659 characters pasted into the Datasets search field) and
  Share (`Sharing text`) were verified.
* Not exercised: a report of an `error` or `interrupted` result (they use the same `otherDetail`
  text the card shows for those states), and a report with more than 6 saved runs (the report now
  formats every entry from the loaded history array; the emulator had 2 runs).

* In-app updater after the v1.5.0 release was published: Settings → Check now reported
  `Installed: v1.5.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.5.0 (latest
  release: v1.5.0).`, `Last check: 2026-12-25 03:52:24`. The GitHub API `/releases/latest` returned
  tag `v1.5.0`, release id 497272548, asset `IMA-Trainer-1.5.0.apk` 11,603,532 bytes with digest
  `sha256:9fb69099…`; the raw README on main holds the same hash and size.

Final v1.5.0 APK (build 31): 11,603,532 bytes, SHA-256
`9fb69099db256af4375298225b79111ebcc2bb7c1e1b946de779aa2a8de6dd74`, versionCode 13, versionName
1.5.0, same key (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `aapt2 dump
badging`: native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK.

### v1.6.0 checkpoint export (emulator API 37, x86_64)

Build 32 (`gradle --no-daemon assembleRelease`) failed to compile: inside `ZipEntry(...).apply`
the local `crc` (`CRC32`) was shadowed by `ZipEntry.crc`. The local was renamed `crc32`; build 33
(`gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 49s) was the first verified build.
A review pass then changed the code (directory listing re-checked before `ok`, one failure helper
that reports whether the partial file was removed, checkpoint list re-read on tap, cached engine
session line for export ticks, `sourceBytes` removed); build 34 (`gradle --no-daemon
assembleRelease` → BUILD SUCCESSFUL in 4m 8s) is the final APK. The checks below are from build
33 unless marked build 34; both were installed over the v1.5.0 state (checkpoints
`proto_1225_033349` and `proto_1225_034336`, 2-run history, no manual check).

* Checkpoints screen: card description ended `... Export .zip writes the whole directory as a zip
  archive (entries stored byte for byte, top folder = checkpoint name) through Android's document
  picker.` Each `PROTO_… · VALID LAYOUT` card showed two button rows: `Load` (66–523) / `Verify`
  (540–997) and `Export .zip…` (66–523) / `Delete` (540–997).
* `Export .zip…` on `proto_1225_034336` opened the system document picker (`DocumentsUI`) with the
  name field `ima_ckpt_proto_1225_034336.zip` and a `SAVE` button. In this emulator the picker's
  `SDCARD` root is the virtual SD card `0000-0000`.
* Cancel path: Back in the picker returned to the Checkpoints screen; `Export .zip…` tapped again
  opened the picker again with the same default name (the in-progress flag was reset, no stuck
  toast), and Back closed it again back to the app.
* Export: after choosing `Download` and tapping `SAVE`, the picker closed and the status line
  showed `export: writing ima_ckpt_proto_1225_034336.zip: 186.1 KB / 64.1 MB` (t+7 s), `3.1 MB /
  64.1 MB` (t+12 s), `49.3 MB / 64.1 MB` (t+19 s), then `export:
  ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 18168 ms` (t+24 s). After a Dashboard →
  Checkpoints tab round trip the status line still showed the same export line. (Toasts were not
  visible in the UI dumps.)
* Saved file: `/storage/0000-0000/Download/ima_ckpt_proto_1225_034336.zip` = 67,224,461 bytes
  (`ls -l`; the MediaStore row reported a stale `_size` 52,781,056 while `is_pending=0`). `adb
  pull` copied 67,224,461 bytes at 9.9 MB/s; host `sha256sum`
  `6e7cbf92f5bf755be046e50dfa73c838e3438df84b7fdefd622c356970be3ccc`. `unzip -l`: folder entry
  `proto_1225_034336/` and 8 files — `engram_index.bin` 125,008, `kv.bin` 3,096,576,
  `manifest.sha256` 476, `optimizer.bin` 32,000,000, `optimizer_meta.bin` 768, `state.json` 340,
  `vocab.lock` 65, `weights.bin` 32,000,000 (67,223,233 bytes total). `unzip -t`: `No errors
  detected in compressed data of ima_ckpt_proto_1225_034336.zip.` After `unzip -q`,
  `sha256sum -c manifest.sha256` reported `OK` for `weights.bin`, `optimizer.bin`, `kv.bin`,
  `engram_index.bin`, `optimizer_meta.bin` and `state.json` (exit 0); `state.json` tag
  `proto_1225_034336`, processedTokens 512, parameter bits 256,000,000, Engram bits 64,000,000;
  `vocab.lock` = `69afe6f26e40759ade4b43bc4a525a89aff60b546d669702f68376c2449ef08b` (the hash shown
  on the card).
* Settings → About (after scrolling): `Full 256B-token pretraining is not achievable on the Redmi
  Note 7 Pro. Checkpoints → Export .zip writes a binary checkpoint (weights, optimizer, KV cache,
  manifest) as a zip archive for backup or a larger system; tokenized streams stay in the selected
  storage target.`
* No new `FATAL EXCEPTION` in logcat; the app process stayed alive. The exported test file was
  removed from the emulator afterwards (`rm /storage/0000-0000/Download/ima_ckpt_…zip`; the folder
  was empty again).
* Build 34 (review-pass fixes): installed over the build 33 state. `Export .zip…` on
  `proto_1225_034336` reported `export: writing ima_ckpt_proto_1225_034336.zip: 186.1 KB / 64.1 MB`
  (t+7 s), `3.1 MB` (t+12 s), `62.7 MB` (t+18 s) and `export: ima_ckpt_proto_1225_034336.zip ·
  64.1 MB · 8 files · 20034 ms` (t+24 s). The pulled archive was 67,224,461 bytes (host SHA-256
  `fb7bf605bd1d22b7342220f01dcfb6bd4abb1e05c976b6c6a0f769f3902914f7`, entry times = export
  time); `unzip -t` reported no errors and `sha256sum -c manifest.sha256` reported OK for all 6
  entries.
* Duplicate name (build 34): exporting `proto_1225_033349` again into Download created
  `ima_ckpt_proto_1225_033349 (1).zip` (and later `… (2).zip`); exporting `proto_1225_034336`
  again created `ima_ckpt_proto_1225_034336 (1).zip`. The picker did not ask to overwrite; each
  export was a separate 67,224,461-byte file.
* Failure path attempts (build 34): (1) tapped `Delete` on the card whose zip was being written
  right after the picker closed, twice; the export finished first (`· 64.1 MB · 8 files ·
  11183 ms` in the first attempt, then the dialog was cancelled; `· 64.1 MB · 8 files ·
  11833 ms` in the second, after which the confirmed delete removed `proto_1225_033349` and
  Checkpoints listed only `proto_1225_034336`). (2) Filled the virtual SD card with `dd` of 492 MB to
  `/storage/0000-0000/Download/fill.bin` (`df` showed 12 MB free, then 2.0 KB free after an
  export); two exports still completed and verified as 67,224,461-byte files. So a write failure,
  the `failed — … (partial file removed)` status line, the failure toast and the `checkpoint
  changed during export` guard were not triggered on the emulator. The filler file and test zips
  were removed afterwards (Download empty again, 504 MB free).
* Not exercised: export of an incomplete checkpoint (the button refuses before the picker), a
  write failure, a checkpoint changed during export, and a cloud-provider destination.
* In-app updater after the v1.6.0 release was published: Settings → Check now reported
  `Installed: v1.6.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.6.0 (latest
  release: v1.6.0).`, `Last check: 2026-12-25 04:48:57`. The GitHub API `/releases/latest`
  returned tag `v1.6.0`, release id 497318551, asset `IMA-Trainer-1.6.0.apk` 11,615,060 bytes
  with digest `sha256:910ae03a…`; the raw README on main holds the same hash and size.

Final v1.6.0 APK (build 34): 11,615,060 bytes, SHA-256
`910ae03ac9530df5e8ea45950a6a895d60aefda99f5d83e5e40708e4d24d4680`, versionCode 14, versionName
1.6.0, same key (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `aapt2 dump
badging`: native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK. Build 33 (first
verified build): 11,613,736 bytes, SHA-256
`2c637c47ed81bfd52ea633a9b14ff9b1128b4db1d6cf198342a8f780b07276d8`.

### v1.7.0 checkpoint import (emulator API 37, x86_64)

Build 35 (`gradle --no-daemon assembleRelease`) failed to compile: `importZip` had a `try` block
without `return` (`Missing return statement`); fixed to `return try {`. Build 36 (`gradle
--no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 41s) was the first verified build. A review
pass then changed the code (import enforces the engine's manifest format and blob sizes,
`manifest.sha256` capped at 64 KB, an existing name refused as soon as the top folder is read,
unique temp folder `.import_<millis>`, `Save checkpoint` label); build 37 (`gradle --no-daemon
assembleRelease` → BUILD SUCCESSFUL in 3m 38s) is the final APK. The checks below are from build
36 unless marked build 37; both were installed over the v1.6.0 state (checkpoint
`proto_1225_034336`, 2-run history). Test archives were made on the host from the exported
`proto_1225_034336` archive and pushed to `/storage/0000-0000/Download/`.

* Actions card: `Refresh` / `Save checkpoint now` / `Import .zip…` (button bounds (698, 986, 997,
  1091)); `Import .zip…` opened DocumentsUI filtered to `application/zip`, and the Download folder
  listed `import_bad.zip`, `import_dup.zip`, `import_junk.zip`, `import_new.zip`.
* `import_dup.zip` (copy of the exported archive, same top folder `proto_1225_034336`):
  `import: failed — a checkpoint named proto_1225_034336 already exists — delete it first`;
  cards stayed `PROTO_1225_034336 · VALID LAYOUT`.
* `import_junk.zip` (`hello.txt` only): `import: failed — unexpected archive entry: hello.txt`;
  cards unchanged.
* `import_bad.zip` (same 8 files, `state.json` with one extra byte): `import: failed — manifest
  mismatch: state.json`; cards unchanged.
* `import_new.zip` (deflated entries, top folder `imp_test_1225`): `import: imp_test_1225 · 64.1
  MB · 8 files · 17098 ms`; cards became `IMP_TEST_1225 · VALID LAYOUT` and `PROTO_1225_034336 ·
  VALID LAYOUT`.
* `Verify` on the imported card: `verify: imp_test_1225: manifest + blobs verified, loaded`, and
  the status text read `verify: imp_test_1225: manifest + blobs verified, loaded / import:
  imp_test_1225 · 64.1 MB · 8 files · 17098 ms / directory:
  /data/user/0/com.iqmax.ima/files/checkpoints / engine: current session has 512 steps / 512
  tokens` (the engine accepts the imported folder; `state.json` still carries the original `tag`).
* The imported card was deleted through its `Delete` dialog (`Delete imp_test_1225?`); cards then
  showed `PROTO_1225_034336 · VALID LAYOUT` only.
* No `FATAL EXCEPTION` in logcat; app process alive. Test archives were removed from the SD card
  (Download empty, 504 MB free).
* Not exercised on build 36: path traversal (`..`), duplicate entries, a truncated archive, a
  picker cancel, and a non-zip file chosen. The intermediate `import: reading archive…` progress
  text was not captured in the UI dumps (the dumps landed before or after the read; the import
  took 17 s for 64.1 MB).
* Build 37 (review-pass fixes). On the emulator the system showed a "Process system isn't
  responding" dialog once after installing build 37 and pushing the test archives; `Wait` was
  tapped and the app ran normally (same app process, no `FATAL EXCEPTION`).
  * Actions row: `Refresh` (66–365), `Save checkpoint` (382–681), `Import .zip…` (698–997) at
    y 965–1070; the primary `Save checkpoint` button had bounds (382, 956, 681, 1080) — one line
    (on build 36, `Save checkpoint now` wrapped to two lines, 166 px tall).
  * `import_partial.zip` (only `weights.bin`, one-line manifest): `import: failed — manifest
    does not list optimizer.bin`; cards unchanged (`PROTO_1225_034336 · VALID LAYOUT`).
  * `import_badfmt.zip` (manifest lines with one space): `import: failed — bad manifest line:
    9823348bd6f19322c66408e3a0c52d8ef474bb55818656de1381c9b3cba6`; cards unchanged.
  * `import_short.zip` (`weights.bin` 31,999,999 bytes, hashes matching): `import: failed —
    weights.bin is 31999999 bytes, expected 32000000`; cards unchanged.
  * `import_bad.zip` (`state.json` + one byte): `import: failed — manifest mismatch: state.json`.
  * `import_dup.zip` (top folder already exists): `import: failed — a checkpoint named
    proto_1225_034336 already exists — delete it first` at t≈7 s (refused as soon as the top
    folder was read; on build 36 the same archive failed only after the full extraction, t≈15 s).
  * `import_new.zip`: `import: imp_test_1225 · 64.1 MB · 8 files · 15958 ms`; cards
    `IMP_TEST_1225 · VALID LAYOUT`, `PROTO_1225_034336 · VALID LAYOUT`.
  * `Verify` on the imported card: `verify: imp_test_1225: manifest + blobs verified, loaded`,
    status ended `engine: current session has 512 steps / 512 tokens`; the card was then deleted
    (`PROTO_1225_034336 · VALID LAYOUT`). Test archives were removed (Download empty, 504 MB
    free); no new `FATAL EXCEPTION`.
  * Not exercised: path traversal (`..`), duplicate archive entries, a truncated archive, a
    non-zip file, a picker cancel, an `engram_index.bin` magic mismatch, and a manifest over
    64 KB. The intermediate `import: reading archive…` progress text was not captured in the UI
    dumps.
* In-app updater after the v1.7.0 release was published: Settings → Check now reported
  `Installed: v1.7.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.7.0
  (latest release: v1.7.0).`, `Last check: 2026-12-25 05:39:16`. The GitHub API `/releases/latest`
  returned tag `v1.7.0`, release id 497361323, asset `IMA-Trainer-1.7.0.apk` 11,627,428 bytes
  with digest `sha256:47622621…`; the README on main (API contents endpoint) holds the same
  hash and size.

Final v1.7.0 APK (build 37): 11,627,428 bytes, SHA-256
`47622621d4aff842abab8819f4724e2fe4ed03182927a58711b466941e074d6c`, versionCode 15, versionName
1.7.0, same key (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `aapt2 dump
badging`: native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK. Build 36 (first
verified build): 11,625,772 bytes, SHA-256
`d2f2dcdaa54bcf579aa89894fec106ccc47cc5948be54bb6661945b90b640bab`. Build 35: compile failed.

### v1.20.0 Longer sample and manual-check controls (emulator API 37, x86_64, build 477)

* Why: PROJECT_STATUS priority 2 — automatic samples stopped at the ACL boundary after a few
  tokens (`stopped by boundary: true`), so a 64-token longer sample of the best prompt with the
  boundary stop off and manual-check length / boundary-stop controls were added.
* Engine and JNI: `Model::generate(..., bool stopAtBoundary = true)`; `GenerationResult` gains
  `firstBoundaryStep` (the step at which the ACL scope boundary check first fired, recorded with
  the stop on or off; −1 = never). `Native.generate` takes `jboolean stopAtBoundary` as its last
  argument and returns `stopAtBoundary` and `firstBoundaryStep`. `libima_engine.so` was rebuilt
  from `engine/` with NDK 28.2.13676358 and CMake 3.31.6 (Ninja,
  `-DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release`) for `x86_64` (11,224,584 B) and
  `arm64-v8a` (12,085,200 B); both export 769 defined dynamic symbols (21 `Native_*`), as before.
* Kotlin: `Engine.generate` / `AutoPrototype.maskedCompletion` pass `stopAtBoundary`;
  `AutoPrototype.sample` adds the longer sample (`longSample`, `longSampleMax = 64`);
  `AutoPrototype.manualCheck(ctx, prompt, maxTokens = 24, stopAtBoundary = true)` (clamped to
  1..128; before 1..64) records `stopAtBoundary`, `maxTokens` (not printed by the UI or report),
  `firstBoundaryStep`; `longSample.ids` holds the first 24 token ids;
  `PrototypeReport` gains `longSampleRow`, `longSampleMeta`, `longSampleBlock`, `manualLine`,
  `boundaryHit`; the Dashboard has `Length: 24 / 64 / 128 tokens`, `Stop at ACL boundary` and the
  `LONGER` sample row.
* Host build: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → build 476, BUILD
  SUCCESSFUL in 3m 40s, 0 `w:` lines, 0 failed, 59 host tests (ConfigSplitIndexTest 9 +
  PrototypeStoreTest 10 + PrototypeTextTest 34 + StreamIdentityTest 6).
* Host engine harness (audit fix; `engine/host/host_main.cpp`, not part of the APK): the harness
  prints `firstBoundaryStep` and adds a boundary-stop check. Built with `g++ -O2 -std=c++17
  -I engine/include engine/src/{spec,optimizer,model,model_train,model_infer,checkpoint,platform}.cpp
  engine/host/host_main.cpp` and run as `ima_host.exe selftest 16` (exit 0): `spec ok:
  params=256000000 payload=32000000 engram=64000000`, `saveCheckpoint=1`, `loadCheckpoint=1`,
  `checkpoint blobs identical=yes`, `generated=2 scope=0 boundary=0 cycles=4 draftAccept=0 ms=1066.41
  stoppedByBoundary=yes firstBoundaryStep=2`, `boundaryStopOff tokens=32 stoppedByBoundary=no
  firstBoundaryStep=2 maskTokens=32 inMask=yes samePrefix=yes check=ok`.
* First install of build 476 (over the v1.19.1 data): the manual check showed `boundary stop: off`
  but still `stopped by boundary: true · ACL boundary hit: none` — Gradle packages the prebuilt
  `app/src/main/jniLibs/*/libima_engine.so` and does not build `engine/`, so the APK still had the
  old JNI signature. After the engine rebuild and copy, the rebuild was BUILD SUCCESSFUL in 43 s
  (build 477, APK 11,714,572 B, SHA-256 `3186aece6c6b1db29b49dbd912bc2fb29b43f56e0a01ed2b24463333b1bed7e1`,
  0 `w:` lines, 59 tests) and installed with `adb install -r`.
* Manual check on build 477 (new app process; latest valid checkpoint `proto_1225_192310` loaded):

  | Length | Stop at ACL boundary | Result | Text / notes |
  |---|---|---|---|
  | 24 tokens (default) | on (default) | 12 tokens, `stopped by boundary: true · 727 ms · draft checks: 12 · accepted: 0`, `boundary stop: on · ACL boundary hit after 12 tokens` | `swoln swoln youthswoln youthswolnsteward youth`, readable 42, session `loaded checkpoint proto_1225_192310` |
  | 24 tokens | off | 24 tokens, `stopped by boundary: false · 1405 ms`, `boundary stop: off · ACL boundary hit after 12 tokens` | `swoln swoln youthswoln youthswolnsteward youthhichswoln measattended swolngentle Isabel`, readable 80, session `current session (512 tokens processed)` |
  | 64 tokens | off | 64 tokens, `stopped by boundary: false · 3074 ms`, hit after 12 tokens | readable 275; `… GONZALOyouthattendedtonguegentlemeasdeceived tonguemeasattendedswolnheavilyattended` |
  | 128 tokens | off | 128 tokens, `stopped by boundary: false · 5717 ms`, hit after 12 tokens | readable 283 |
  | 128 tokens | on | 12 tokens, `stopped by boundary: true · 799 ms`, hit after 12 tokens | same 12 tokens as the 24-token check |

  Every check: `mask: [16, 11262) · all ids inside: true`.
* Automatic run (build 477, start mode switched to `Start: fresh weights`): READY in 171 s:
  `budget: Quick (32 chunks)`, fresh weights, `data: test.csv_9331.tokens`, `vocabulary: 11,262
  tokens (reused existing)`, `token stream: test.csv_9331.tokens (52,347 tokens, microSD)`,
  `training: 32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 3.40 tok/s · 4742 ms/chunk`,
  `loss: EMA 18.616 · next-token 11.997 · MTP 8.344`, `ACL scope 6.475 · boundary 5.360 · halt
  1.274 · ponder 0.804`, `top-1 3.3% · MTP top-1 0.0%`, `scope 1.4% · boundary 1.6% · engram hit
  8.1%`, `depth: 3.63 cycles · flip rate 1.11e-03 · engram confidence 0.545`, checkpoint
  `proto_1225_201839`, `unseen: NLL 11.833 (17.07 bits/token) on 128 tokens after the trained part
  · uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss
  +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.42 tok/s` (same
  loss values as the v1.19.1 fresh run; speed differs under host load), checks 7 / 7.
* Samples in the report: 1. `All:\n` `attendedswoln shrewtongue shrewattended  tongueattendedMargaretopGod`
  (16 tokens, readable 64, stopped by boundary true); 2. `First Citizen:\n` `attended    swoln
  gentlegentle thyattended wan swoln` (16 tokens, readable 44, boundary true); 3. `The ` `swoln
  swoln youthswoln youthswolnsteward youth` (12 tokens, readable 42, boundary true).
  `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)`: prompt `All:\n`, text `attendedswoln
  shrewtongue shrewattended  tongueattendedMargaretopGod Margaretattended attended attended
  attended attended swolnhichMargarethichaffectedgentleattendedtongueboun
  tongueattendedINGSKatestabhichattendedtongueattendedmeasattendedattendedattended stabthyINGS
  gentleHORTENSIO rightSET dagger`, `64 tokens · mask [16, 11262): all ids inside · readable
  chars: 285 · stopped by boundary: false · ACL boundary hit after 16 tokens`; the Dashboard card
  shows the `LONGER` row with ` prompt: "All:\n" · ACL boundary stop off` and that meta line.
* `LAST MANUAL CHECK` in the report: `prompt: "The " · session: current session (512 tokens
  processed)`, `text: "swoln swoln youthswoln youthswolnsteward youth" · 12 tokens · readable 42
  · all ids inside true · stopped by boundary true · boundary stop on · ACL boundary hit after 12
  tokens`; `RUN HISTORY` #1 `12-25 20:21 · Quick 32 chunks · fresh weights / 512 tokens · EMA
  18.616 · next 11.997 · top-1 3.3% · eval 11.833 / 3.40 tok/s · proto_1225_201839`.
* Checkpoints card: `PROTO_1225_201839 · VALID LAYOUT`, `2026-12-25 20:21 · 64.1 MB`, `optimizer:
  IMA-Diode · tokens: 512 · steps: 512`, `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347
  tokens`; automatic check `checkpoint: proto_1225_201839 · 64.1 MB · weights 32,000,000 B +
  manifest ok`.
* Report header from the dialog: `app: 1.20.0 (versionCode 33) · package com.iqmax.ima`; the
  report opened with `Report (view, copy, share)` and closed with `CLOSE`.
* Updater after the release: before `Check now` it showed `Up to date: v1.20.0 (latest release:
  v1.19.1). / Last check: 2026-12-25 20:10:06` (a check from before the release existed); after
  `Check now`: `Installed: v1.20.0 · source: github.com/kengineerog/phonetrainerapp / Up to date:
  v1.20.0 (latest release: v1.20.0). / Last check: 2026-12-25 20:30:48`.
* Crash buffer: 0 FATAL lines for `com.iqmax.ima`.
* Not exercised: the rebuilt `arm64-v8a` library on a phone; a 256-token manual check (the UI
  offers 24/64/128 and the native clamp is 128); the `LONG SAMPLE` when no boundary fires within
  64 tokens (the `ACL boundary hit: none` text is covered by a host test only). The manual-check
  length and `Stop at ACL boundary` choice are not saved: they return to 24 tokens / on when the
  Dashboard is rebuilt.

- Audit follow-up (v1.49.22, docs and the release body only — no app code or APK change): the
  audit (SPEC 8, DESIGN 6, CORRECTNESS 7, QUALITY 6) found no defect on the exercised path and
  re-checked every quoted device value against `emu1522.log`, `probe1522.log` and
  `crash1522.txt`. Corrected: the README release count (108 rows), the launch ANR sentence (the
  log only shows the `Close app` tap; the process is not recorded) and the crash-buffer sentence
  (two `com.android.commands.uiautomator` dump-process crashes at 22:00:28 and 22:00:54). Queued
  (need a new version and APK): `saveExtras()` after a delete, the dead `if (pick == null)
  return` line, the `TokenStreams.kt` KDoc first sentence, two filler assertions, and the
  `TrainingScreen` split. No test was added, removed or changed.

### v1.50.1 Audit follow-up: field-based merge duplicates (canonical_entry, already_kept), merge failure toast, dialog sentence, doc corrections, build 579

* Rust: `cargo test --release --offline --locked` in `appcore/` → 96 tests passed, 0 failed (1 new: `merge_matches_legacy_thirteen_field_entries_by_fields`); `ima_core` 0.25.1; Rust core 18 files / 8,977 lines (was 8,930); `libima_core.so` arm64-v8a 829,880 B (`9a94b3ab…`), x86_64 929,016 B (`30b77c60…`), 107 JNI exports each.
* Host JVM: 308 tests in 37 classes, 0 failed (`CoreHistoryTest` 17: `mergeMatchesLegacyThirteenFieldEntries`; `PrototypeHistoryImportTest` 7: updated `confirmTextsNameBothCounts`, `failureToastsNameTheReason`). Kotlin 55 files / 10,963 lines (was 10,957); tests 37 / 6,740 lines (was 6,712).
* Build 579: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` → BUILD SUCCESSFUL in
  6m 50s, `grep -c '^w: '` = 0 (`g1501_build.log`); the tool call that started the build was cut at 295 s while the test task ran, the shell `EXIT=` line was not written.
* APK: 12,719,109 B (was 12,717,397), SHA-256 `9e3a257718ea333cf62bad532ac879393f0b691f32c619898ec7a189179da2a1`, versionCode 133 / 1.50.1, 891 entries;
  changed vs v1.50.0 (6): `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,439 → 2,438 B), `classes.dex` (9,063,052 → 9,063,200 B),
  `lib/arm64-v8a/libima_core.so`, `lib/x86_64/libima_core.so`; `libima_engine.so`,
  `libima_tokenizer.so` and `assets/dexopt/baseline.profm` byte-identical.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores; v1.50.1 installed over the v1.50.0 data with 3 stored runs): `ima_test` AVD (API 37, x86_64; `emu1501.py`, `emu1501b.py`, `emu1501c.py` and the scroll pass in `emu1501c.py`, outside the repo). A fresh AVD boot showed `Application Not Responding` dialogs (`Wait`); `hide_error_dialogs` was set to 1 on the AVD to stop them. v1.50.1 (versionCode 133) was installed with `adb install -r` over the v1.50.0 data (no data clear; 3 stored runs in Replace file order: `imp_1228_one`, `merge_new_a`, `merge_new_b`), `merge_three.csv` (those 3 rows) and `merge_four.csv` (the 3 rows plus `merge_new_c` at 1798507200000) were pushed to `/sdcard/Download/` and `/storage/0000-0000/ima_sd/`. `am start` → Dashboard on screen at t=14.6 s; history block `RUN HISTORY — newest first (3 runs)` (A ok). Import of `merge_three.csv` was not completed on the device: the harness picker helper tapped the `ima_sd` breadcrumb instead of scrolling the file list, so the script did not reach the file below the fold (the helper scrolls after the fix; a CSV whose rows are all stored was merged in step D instead). Import of `merge_four.csv` → dialog `Import run history` with `Replace the stored run history (3 runs) with the 4 runs in this CSV file, or merge the 4 runs into it? A run that is already stored is skipped.` and buttons `MERGE`, `CANCEL`, `REPLACE` (screenshot `shot1501_c_dialog.png`) → `MERGE` → history block `RUN HISTORY — newest first (4 runs)` (screenshot `shot1501_c_after.png`) → export dialog 4 rows, 627 chars, checkpoints `merge_new_c`, `merge_new_b`, `merge_new_a`, `imp_1228_one`, newest first (C ok). Import of `merge_four.csv` again (all 4 runs already stored) → dialog `Replace the stored run history (4 runs) with the 4 runs in this CSV file, or merge the 4 runs into it? A run that is already stored is skipped.` → `MERGE` → history block still `RUN HISTORY — newest first (4 runs)`, export dialog 4 rows, 627 chars, the same CSV text (no run added; D ok). Scroll pass (`emu1501c.py`): heading `RUN HISTORY — newest first (4 runs)`, rows #1 `12-28 17:20 · Quick 32 chunks · from merge_new_b (512 tokens before)`, #2 `16:20 … from merge_new_a`, #3 and #4 fresh weights, and both buttons `Import history (CSV)…` / `Export history (CSV)` (E ok). 0 app crash lines; harness verdict `EMU1501C_VERDICT ok=True`. Toasts (2 s) were not caught in a dump. `hide_error_dialogs` was set back to 0 after the run.
* Not exercised: - the `merge_three.csv` import through the picker in this run: the harness picker helper did not scroll to the file (that file was merged on the device in v1.50.0; a merge with all rows already stored was checked in step D instead);
- a legacy 13-field history on the device (covered by the Rust test `merge_matches_legacy_thirteen_field_entries_by_fields` and the host test `mergeMatchesLegacyThirteenFieldEntries`);
- the `Merged … stored` / `No new runs` / `Could not merge the run history` toasts on the screen (2 s toasts, not caught in a dump; pinned by host tests);
- a merge that fills the 32-run cap on the device, a failed native merge call, a merge while a run is active (busy guard);
- the updater card in this run, `Install update` and the system installer;
- TalkBack, a physical phone and arm64.
* Updater: The updater card was not opened in this run. The updater code did not change since v1.49.45, where the card read `Installed: v1.49.45 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.45 (latest release: v1.49.45).`, `Last check: 2026-12-28 17:28:27` after `Check now`; `Install update` and the system installer were not exercised on a newer release.
* Harness (outside the repo): `run1501.sh` started the AVD; `settle1501.py` tapped `Wait` on the recurring `Application Not Responding` dialogs and was stopped; `settings put global hide_error_dialogs 1` then stopped the dialogs. `emu1501.py` installed the APK, pushed the CSV files, launched the app (Dashboard at t=14.6 s) and read A (`newest first (3 runs)`, `A ok=True`); its picker helper tapped the `ima_sd` breadcrumb instead of scrolling the file list, so the `merge_three.csv` import did not happen in that script (`B` printed the picker texts). `emu1501b.py` closed the picker, picked `merge_four.csv` and opened the dialog (`[C] confirm: title=True …, buttons=['CANCEL', 'MERGE', 'REPLACE']`); the script was stopped while that dialog was open. `emu1501c.py` tapped `MERGE` in the open dialog (C), imported `merge_four.csv` again (D) and ran the scroll pass (E): `EMU1501C_VERDICT ok=True`. Screenshots: `shot1501_c_dialog.png`, `shot1501_c_after.png`.

### v1.50.0 Merge option for the run-history CSV import (protohistory::merge_json, nativeHistoryMerge, Merge button, mergedToast), build 578

* Rust: `cargo test --release --offline --locked` in `appcore/` → 95 tests passed, 0 failed (3 new: `merge_adds_imported_runs_newest_first_without_duplicates`, `merge_caps_at_thirty_two_and_counts_only_kept_imports`, `merge_keeps_loose_values_last_and_counts_file_duplicates_once`); `ima_core` 0.25.0; Rust core 18 files / 8,930 lines (was 8,789); `libima_core.so` arm64-v8a 828,648 B (`e411f127…`), x86_64 927,272 B (`d8f99406…`), 107 JNI exports each (was 106).
* Host JVM: 307 tests in 37 classes, 0 failed (`CoreHistoryTest` 16: `mergeAddsImportedRunsNewestFirstWithoutDuplicates`, `mergeCapsAtThirtyTwoAndReportsNoNewRunsForOlderRows`; `PrototypeHistoryImportTest` 7: `mergedToastNamesTheAddedAndStoredCounts`, updated `confirmTextsNameBothCounts`). Kotlin 55 files / 10,957 lines (was 10,876); tests 37 / 6,712 lines (was 6,629).
* Build 578: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` → BUILD SUCCESSFUL in
  2m 58s, EXIT=0, `grep -c '^w: '` = 0 (`g1500_build.log`).
* APK: 12,717,397 B (was 12,691,873), SHA-256 `2ba8f4dd3e5e957906f9a465465b299f62639974e645a9ee9cce96bcf721c4e2`, versionCode 132 / 1.50.0, 891 entries;
  changed vs v1.49.45: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,449 → 2,439 B), `assets/dexopt/baseline.profm` (229 B; content changed, size unchanged),
  `classes.dex` (9,060,260 → 9,063,052 B), `lib/arm64-v8a/libima_core.so`, `lib/x86_64/libima_core.so`;
  `libima_engine.so` and `libima_tokenizer.so` byte-identical.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores; v1.50.0 installed over the v1.49.45 data with its 2 imported runs): `ima_test` AVD (`emu1500.py`, outside the repo): v1.50.0 (versionCode 132) installed with `adb install -r` over the v1.49.45 data (the stored history held the 2 runs imported in v1.49.45: `imp_1228_one`, `imp_1228_two`); `merge_three.csv` (3 runs: a copy of `imp_1228_one` plus new `merge_new_a` at 1798500000000 and `merge_new_b` at 1798503600000) pushed to `/sdcard/Download/` and `/storage/0000-0000/ima_sd/`; no data clear. `am start` → Dashboard on screen (texts include `Start`), history block `RUN HISTORY — newest first (2 runs)` (one row was visible in that dump; the import/export buttons were below the fold. Rows and both buttons were re-read in a scroll pass after step D, in the 3-run state). `Import history (CSV)…` → picker → `merge_three.csv` → dialog `Import run history` / `Replace the stored run history (2 runs) with the 3 runs in this CSV file, or merge the 3 runs into it?` with buttons `MERGE`, `CANCEL`, `REPLACE` (screenshot `shot1500_b_dialog.png`) → `MERGE` → history block `RUN HISTORY — newest first (4 runs)` (screenshot `shot1500_b_after.png`, row `#1 12-28 16:20 · Quick 32 chunks · from merge_new_a (512 tokens before)`) → export dialog 4 rows, 653 chars, checkpoints in order `merge_new_b`, `merge_new_a`, `imp_1228_one`, `imp_1228_two` (B). Second import of the same file → dialog names the 4 stored runs → `MERGE` → history block still `RUN HISTORY — newest first (4 runs)`, export dialog 4 rows, 653 chars, the same CSV text (duplicates skipped; C). Third import → `REPLACE` → `RUN HISTORY — newest first (3 runs)`, export dialog 3 rows, 518 chars, checkpoints `imp_1228_one`, `merge_new_a`, `merge_new_b` (file order, as `Replace` documents); `peek1500.py` then read the 3 rows and both buttons in the scroll pass (D). 0 app crash lines. Harness `EMU1500_VERDICT ok=False`: its A check wanted the import/export buttons in the same dump as the heading (they sit below the rows) and its D check expected time order after `Replace` (Replace keeps the file order); B and C printed `ok=True`. Toasts are 2 s long and were not caught in a dump (their texts are pinned by `PrototypeHistoryImportTest`). On this fresh AVD boot the guest load average rose to 30 and the system showed `Pixel Launcher isn't responding` and `System UI isn't responding` dialogs; the launcher dialog was closed with `Close app`, the System UI dialog with `Wait`, and the harness started when the load average fell below 1.5 (49 × 6 s).
* Not exercised: a merge that fills the 32-run cap on the device (host test `mergeCapsAtThirtyTwoAndReportsNoNewRunsForOlderRows`), the `Merged … stored` and `No new runs` toast texts on the screen (pinned by `PrototypeHistoryImportTest`), a merge while a run is active (busy guard, unchanged code path), a run that finishes while the import dialog is open (the stored history is read again on `Merge`), a non-UTF-8 / >256 KiB / bad CSV file (unchanged v1.49.44 paths), the updater card in this run, `Install update` and the system installer screen (installed with `adb install -r`), TalkBack, a physical phone, arm64.
* Updater: The updater card was not opened in this run. The updater code did not change since v1.49.45, where the card read `Installed: v1.49.45 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.45 (latest release: v1.49.45).`, `Last check: 2026-12-28 17:28:27` after `Check now`.
* Harness (outside the repo): `emu1500.py` (outside the repo) installed the release APK with `adb install -r`, pushed `merge_three.csv` and drove steps A–D through `uiautomator dump` taps. Step A expected the import/export buttons in the same dump as the history heading; the heading `RUN HISTORY — newest first (2 runs)` was read with one row visible and the buttons below the fold, so A printed `ok=False`. Step D expected `Replace` to sort by time; `Replace` keeps the CSV file order by design (`Run 1`…`Run 3`), so D printed `ok=False` with the exported checkpoints `imp_1228_one`, `merge_new_a`, `merge_new_b`. B and C passed (`B ok=True (rows=4 chars=653)`, `C ok=True (rows=4 chars=653 same_csv=True)`). `emu1500.py` wrote `shot1500_a_before.png`, `shot1500_b_dialog.png` and `shot1500_b_after.png`; `peek1500.py` scrolled the history block again (heading `RUN HISTORY — newest first (3 runs)`, rows #1–#3, both buttons). `run1500.sh` waited for the booted AVD load average to fall below 1.5 before the harness started.

### v1.49.45 Cold-start fix: engine session off the UI thread (Engine.warmUp, EngineStart, `starting`), import toasts in PrototypeHistoryImport, build 577

* Host JVM: 304 tests in 37 classes, 0 failed (new `EngineStartTest` 2: `pendingStatus` keeps cached fields and sets `starting`, empty / invalid cached text gives `{"state":"starting"}`; `PrototypeHistoryImportTest` 6 with `failureToastsNameTheReason`).
  Kotlin 55 files / 10,876 lines (was 54 / 10,792); tests 37 files / 6,629 lines (was 36 / 6,588).
* Build 577: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` → BUILD SUCCESSFUL in
  2m 54s, EXIT=0, `grep -c '^w: '` = 0 (`g1545_build.log`).
* Rust: unchanged (`ima_core` 0.24.3, 92 tests passed in v1.49.44); `libima_core.so` arm64-v8a 802,576 B /
  x86_64 903,784 B, 106 JNI exports each, byte-identical to v1.49.44.
* APK: 12,691,873 B (was 12,689,997), SHA-256 `ff02cd3463117b6ce39d4ccb6f1f2ee4fbed9e89ce054285bcc2dd222fe54bf5`, versionCode 131 / 1.49.45, 891 entries;
  changed vs v1.49.44: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,443 → 2,449 B), `assets/dexopt/baseline.profm` (228 → 229 B),
  `classes.dex` (9,058,388 → 9,060,260 B); the six `.so` files byte-identical.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores, `pm clear` + `pm grant POST_NOTIFICATIONS`): On the API 37 x86_64 AVD (v1.49.44 → v1.49.45 installed, versionCode 130 → 131; `pm clear com.iqmax.ima` and `pm grant com.iqmax.ima android.permission.POST_NOTIFICATIONS` before the measured launch, so the permission dialog did not cover it): first launch after the data wipe at 17:22 — `am start` → `MainActivity` focused, the focus polled every 0.3 s for 25 s saw no `isn't responding` dialog (`dumpsys activity lastanr` was empty), InputDispatcher: `7226380 com.iqmax.ima/com.iqmax.ima.MainActivity spent 3655ms processing FocusEvent(hasFocus=true)` (v1.49.44 on the same AVD: `spent 13563ms` and the `IMA Trainer isn't responding` dialog); the Dashboard showed the empty run-history block and a scroll pass read state `idle`, `0 / ∞ · session 0.0 s` and the RAM row `75.9 MB (params 32 MB + optimizer 32 MB + KV 3.0 MB)` — the worker thread built the session (the state text `starting` was not caught in a dump: the state row is below the fold and each dump takes seconds; the rule is pinned by `EngineStartTest`); 0 app crash lines. (B) `Import history (CSV)…` → picker in its last folder `ima_sd` → `imp_two.csv` → dialog `Import run history` / `Load the 2 runs from this CSV file into the run history?` (`IMPORT` / `CANCEL`) → `IMPORT` → `RUN HISTORY — newest first (2 runs)` and export dialog 2 rows, 468 chars (first row `1798496585508,32,fresh,,0,512,15.3133,…`). The first harness start (`emu1545.py`, right after the emulator boot) ran while the guest was overloaded (load average 15): the system showed `System UI isn't responding` and later the POST_NOTIFICATIONS `Allow` dialog; that run was stopped and the checks above ran after the load fell (load 0.69).
* Not exercised: Not checked on a device: the state text `starting` between launch and the built session (the state row is below the fold and dumps take seconds; the rule is pinned by `EngineStartTest`), a failed session creation (`Native.create()` returning 0), the other screens in the first seconds while the worker builds the session, a launch that shows the POST_NOTIFICATIONS dialog together with the start (the permission was pre-granted for the measured launch), the import toasts, the refused import while a run is active, non-UTF-8 / >256 KiB / 33-run files, RFC 4180 quoting, CRLF and BOM files, a `.csv` opened from another app, `Install update` and the system installer screen (installed with `adb install -r`), TalkBack, a physical phone, arm64.
* Updater: v1.49.45 Settings card read `Installed: v1.49.45 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.45 (latest release: v1.49.44).`, `Last check: 2026-12-28 17:21:57` before the v1.49.45 release existed; after release 501713961 was created, a tap on `Check now` refreshed the card to `Up to date: v1.49.45 (latest release: v1.49.45).`, `Last check: 2026-12-28 17:28:27`
* Harness (outside the repo): `emu1545.py` (install v1.49.45 → `pm clear` → launch watch → empty block → import → updater) started on the freshly booted AVD; the guest was overloaded (load average 15), the system showed `System UI isn't responding`, the script's focus watch counted that dialog, and the script was stopped. `fresh1545.py` (`pm clear`, `pm grant POST_NOTIFICATIONS`, `am start`, focus polled every 0.3 s for 25 s, Dashboard dumps, scroll pass, `dumpsys activity lastanr`, the InputDispatcher line from logcat) and `rest1545.py` (empty block, import of `imp_two.csv` → `IMPORT` → export dialog, Settings updater card, then `Check now` after the release was created) ran on the same emulator after the load fell.

### v1.49.44 Audit follow-up: import off the UI thread, 0+ whole-number counters, PrototypeHistoryImport, empty-history hint, build 576

* Rust: `cargo test --release --offline` in `appcore/` → 92 tests passed, 0 failed; `ima_core` 0.24.3;
  Rust core 18 files / 8,789 lines (was 8,776); 0 warnings in both Android library builds.
* Host JVM: 301 tests in 36 classes, 0 failed (new `PrototypeHistoryImportTest` 5: read cap, strict
  UTF-8 decode, busy text, dialog texts, toast; `CoreHistoryTest` 14 with three negative-counter cases).
  Kotlin 54 files / 10,792 lines (was 53 / 10,720), tests 36 files / 6,588 lines (was 35 / 6,510).
* Build 576: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` → BUILD SUCCESSFUL in
  2m 28s, EXIT=0, `grep -c '^w: '` = 0 (`g1544_build.log`).
* APK: 12,689,997 B (was 12,685,509), SHA-256 `0f8cb930c6e9ca8717543e7f0b87264c3709c6aa7b6066057cc2c801bd2d1e15`, versionCode 130 / 1.49.44, 891 entries;
  changed vs v1.49.43: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,178 → 2,443 B), `assets/dexopt/baseline.profm` (228 B), `classes.dex`
  (9,056,180 → 9,058,388 B), `lib/arm64-v8a/libima_core.so` (799,792 → 802,576 B),
  `lib/x86_64/libima_core.so` (900,992 → 903,784 B); the other four `.so` byte-identical.
* Android libraries rebuilt with NDK 28.2.13676358 (`llvm-strip --strip-unneeded`): arm64-v8a 802,576 B,
  x86_64 903,784 B, 106 JNI exports each.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores, `pm clear` before the launch): On the API 37 x86_64 AVD with fresh app data (`pm clear com.iqmax.ima` before the launch; v1.49.44 installed, versionCode 130 / versionName 1.49.44; `imp_two.csv` (468 B) in `/sdcard/Download/` and `ima_sd`, `bad_two.csv` (462 B) and the saved 28-run `ima_run_history_1228_141902.csv` (3,827 B) in `ima_sd`): the first launch after the data wipe was slow — the system showed `IMA Trainer isn't responding` (InputDispatcher: `spent 13563ms processing FocusEvent(hasFocus=true)`; the AVD had booted a few minutes earlier and the POST_NOTIFICATIONS `Allow` dialog was on screen); after that dialog was cleared the app was responsive. Cold starts in the next quarter of an hour (the app restarted by the locale script while the emulator was still settling) also met that dialog; the 16:36 cold start (`am force-stop` → `monkey`) opened the Dashboard in 3 s without a dialog. (A) Dashboard run-history block with no stored run: heading `RUN HISTORY — no runs stored yet`, hint `Import a run-history CSV file to start with an earlier history.`, the `Import history (CSV)…` button and no `Export history (CSV)` button. (B) `Import history (CSV)…` opened the system document picker in its last folder `ima_sd` (listed `bad_two.csv`, `ima_run_history_1228_141902.csv`, `imp_two.csv`); a tap on `imp_two.csv` returned to the app with the dialog `Import run history` / `Load the 2 runs from this CSV file into the run history?` and buttons `IMPORT` / `CANCEL`; `IMPORT` gave `RUN HISTORY — newest first (2 runs)` (row `#1 12-28 14:23 … imp_1228_one`) and the export dialog showed 2 rows, 468 chars (the `imp_two.csv` text, first row `1798496585508,32,fresh,,0,512,15.3133,…`). (C) Import of the saved 28-run file gave the dialog `Replace the stored run history (2 runs) with the 28 runs in this CSV file?` with `REPLACE` / `CANCEL`; `REPLACE` gave `RUN HISTORY — newest 6 of 28 runs` and the export dialog showed 28 rows, 3,827 chars (first row `1798493330554,32,fresh,,0,512,15.3133,…`); a scroll pass over that Dashboard read the six rows `#1 12-28 13:28 … proto_1228_132612`, `#2 12-28 12:13 … proto_1228_121023`, `#3 12-28 11:16 … proto_1228_111304`, `#4 12-28 10:37 … proto_1228_103335`, `#5 12-28 09:48 … proto_1228_094531`, `#6 12-28 09:05 … proto_1228_090231` and both buttons `Import history (CSV)…` and `Export history (CSV)`. (D) A tap on `bad_two.csv` (loss cell `x`) showed no dialog and left the history at 28 runs (`RUN HISTORY — newest 6 of 28 runs`); the crash buffer had 0 app entries (its FATAL lines are `com.android.commands.uiautomator` dumps that could not connect to UiAutomation while the ANR dialog was up). The harness printed `EMU1544_VERDICT ok=False` only from its row check: after the heading it stopped at the first visible row (1 instead of 2 / 6 rows) and so did not see the buttons below the fold; the scroll pass and the export dialogs (2 rows / 468 chars, 28 rows / 3,827 chars) confirm checks B, C and D.
* Locale check (`loc1544.py`, outside the repo): `loc1544.py` printed `LOCALE_VERDICT dash_de=True vocab_11_262=True train_de=True hw_de=True exp_de=True ckpt_de=False vocab_de=True settings_de=True cleared_dot=True ar_ascii_name=True bad=0 ok=False` and exited 3: under `de-DE` 348 texts over seven tabs (Dashboard 78, Training 98, Hardware 62, Experiments 29, Checkpoints 18, Vocabulary 32, Settings 31) with no decimal comma and no non-ASCII digit; locale cleared → rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00`; under `ar-EG` the manual save name was `MANUAL_1228_165208` (ASCII); the Settings tab under `de-DE` held `Up to date: v1.49.44`; locale cleared again. The only false check, `ckpt_de` (`VALID LAYOUT` among the Checkpoints texts), is a data-state effect: the de-DE pass ran on fresh app data (`pm clear`) before any checkpoint existed, so the Checkpoints tab showed 18 texts and no `VALID LAYOUT` line; the manual checkpoint saved later under `ar-EG` reads `MANUAL_1228_165208 · VALID LAYOUT` on the Checkpoints tab (re-read after the locale was cleared)
* Not exercised: Not checked on a device: the toast texts (`Imported 2 runs`, `Import cancelled`, `CSV not imported: <reason>`, `Could not save the run history`, `A run is active. Import the history after it ends.`) because toasts are not in the UI tree; the refused import while a run is active and the busy re-check on `Replace` / `IMPORT`; a bad, non-UTF-8, empty, >256 KiB or 33-run file (the bad-CSV device check saw no dialog and an unchanged history, not the toast); RFC 4180 quoting (a checkpoint name with a comma, quote or newline), CRLF and BOM files (Rust and host JVM tests only; the AVD names hold no such characters); a `.csv` opened from another app (`ACTION_VIEW`); `Install update` and the system installer screen (installed with `adb install -r`); TalkBack; a physical phone; arm64.
* Screenshots: `shot1544_a_empty.png` (372,467 B): the empty run-history block `RUN HISTORY — no runs stored yet` with the hint `Import a run-history CSV file to start with an earlier history.` and the `Import history (CSV)…` button, no Export button; `shot1544_b_empty_confirm.png` (270,004 B): the dialog `Import run history` / `Load the 2 runs from this CSV file into the run history?` with `CANCEL` and `IMPORT`; `shot1544_c_two_runs.png` (379,338 B): `RUN HISTORY — newest first (2 runs)` with row `#1 … imp_1228_one`; `shot1544_d_restored_28.png` (379,065 B): `RUN HISTORY — newest 6 of 28 runs` with row `#1 … proto_1228_132612`; `shot1544_e_bad_nochange.png` (379,015 B): the same 28-run heading after `bad_two.csv` was refused.

### v1.49.43 Run-history CSV import (protohistory::import_csv, Dashboard button), build 575

* Rust: `cargo test --release --offline` in `appcore/` → 92 tests passed (was 89), 0 failed; new
  `import_csv_round_trips_the_exported_history`, `import_csv_accepts_crlf_bom_spaces_and_quoted_cells`,
  `import_csv_explains_what_is_wrong`; `ima_core` 0.24.2; Rust core 18 files / 8,776 lines (was 8,431).
* Host JVM: 296 tests in 35 classes, 0 failed (`CoreHistoryTest` 14: + `importCsvRoundTripsTheExportedText`,
  `importCsvRejectsBadFilesWithTheReason`, `replaceHistoryWritesTheImportedArray`).
* Build 575: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` → first run
  (`g1543_first.log`) failed at 2 of the 3 new host tests (wrong row order in the round-trip test; a
  seeded history expected before `persist` in the replace test); tests corrected, no app code changed;
  second run (`g1543_second.log`) BUILD SUCCESSFUL in 1m 2s (incremental), EXIT=0, `grep -c '^w: '` = 0 on both logs.
* APK: 12,685,509 B (was 12,668,777), SHA-256 `04b592ae44e65f375f6a4f9f77c5492ecaeb27964e0672d52d70db038548bd9a`, versionCode 129 / 1.49.43, 891 entries;
  changed vs v1.49.42: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,441 → 2,178 B), `assets/dexopt/baseline.profm` (229 → 228 B), `classes.dex`
  (9,051,336 → 9,056,180 B), `lib/arm64-v8a/libima_core.so` (788,920 → 799,792 B),
  `lib/x86_64/libima_core.so` (887,560 → 900,992 B); the other four `.so` byte-identical.
* Android libraries rebuilt with NDK 28.2.13676358 (`llvm-strip --strip-unneeded`): arm64-v8a 799,792 B,
  x86_64 900,992 B, 106 JNI exports.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores): On the API 37 x86_64 AVD with the 29 stored runs of v1.49.42 (install over v1.49.42: versionCode 128 → 129, versionName 1.49.42 → 1.49.43): (A) Dashboard run-history block `RUN HISTORY — newest 6 of 29 runs`, rows #1 `12-28 14:23 … proto_1228_142025` to #6 `12-28 09:48 … proto_1228_094531`, with the `Import history (CSV)…` and `Export history (CSV)` buttons. (B) `Import history (CSV)…` opened the system document picker, which opened in its last folder `ima_sd` on the SD card and listed `imp_two.csv` (468 B: two crafted runs, `imp_1228_one` fresh 15.3133 and `imp_1228_two` checkpoint 15.0574) and `ima_run_history_1228_141902.csv`; a tap on `imp_two.csv` returned to the app with the dialog `Import run history` / `Replace the stored run history (29 runs) with the 2 runs in this CSV file?` and buttons `REPLACE` / `CANCEL`; `CANCEL` closed the dialog and the history still held the 29 stored runs (rows `#2 … proto_1228_132612 …` to `#6 …`, and the next dialog still named 29 stored runs). (C) The same import with `REPLACE`: the block read `RUN HISTORY — newest first (2 runs)` with `#1 12-28 14:23 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.71 tok/s · imp_1228_one · loss masked to 11,262 ids · probe 10.039→9.015` and `#2 12-28 13:28 · Quick 32 chunks · from imp_1228_one (512 tokens before) / 497 tokens · EMA 15.057 · next 8.836 · top-1 7.0% · eval 9.427 / 2.96 tok/s · imp_1228_two · loss masked to 11,262 ids · probe 8.770→9.197`; the `Export history (CSV)` dialog text had 468 characters (2 rows, 17 columns, first row `1798496585508,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71053,9.01485,11262,imp_1228_one,10.0393,9.01485,128,512`), and `CLOSE` closed it. (D) Import of the saved `ima_run_history_1228_141902.csv` (3,827 B from v1.49.42) from the same folder: dialog `Replace the stored run history (2 runs) with the 28 runs in this CSV file?` → `REPLACE` → rows `#1 12-28 13:28 … proto_1228_132612` to `#6 12-28 09:05 … proto_1228_090231`; the CSV dialog text had 3,827 characters — the same length as the saved file — and the first row `1798493330554,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_1228_132612,10.0393,9.01485,128,512`, the same first row as the v1.49.42 export. (E) A fresh Quick run (`Start: fresh weights`, 512 tokens) reached `READY` with checkpoint `proto_1228_153618`; the rows were `#1 12-28 15:38 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 · 3.81 tok/s · proto_1228_153618 · loss masked to 11,262 ids · probe 10.039→9.015 · same numbers as #2` and `#2 12-28 13:28 … proto_1228_132612`, so the new run was appended on top of the 28 imported runs; the CSV dialog text had 3,947 characters (header + 29 rows, first row `1798501133860,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.80648,9.01485,11262,pr…`), the same length as the 29-run export of v1.49.42. The crash buffer held 0 lines after the harness cleared it. Harness checks: `a_ok=True b_ok=False c_ok=False d_ok=False e_ok=False`, `ok=False`; the four false values come from the harness, not from the app: after `Cancel` / `Replace` the dump started below the heading (`heading=''`, so `stored=-1`; the rows and the next dialog message show the stored count), the run rows show `EMA 15.313` where a text check looked for `15.3133`, and the export row counter counted `\n` in a dialog text that ends with a newline, so it read 3, 29 and 30 for 2, 28 and 29 rows (the character counts 468, 3,827 and 3,947 and the first rows confirm 2, 28 and 29 rows).
* Locale check (`loc1543.py`, outside the repo): `loc1543.py` exited 0 (`LOCALE_VERDICT ... ok=True`): under `de-DE` 408 texts over seven tabs (Dashboard 102, Training 98, Hardware 64, Experiments 29, Checkpoints 53, Vocabulary 31, Settings 31) with no decimal comma and no non-ASCII digit; locale cleared → rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00`; under `ar-EG` the manual save name was `MANUAL_1228_154704` (ASCII) and the Checkpoints list read `MANUAL_1228_154704`, `PROTO_1228_153618`, `MANUAL_1228_143037`, `PROTO_1228_142025`, `PROTO_1228_132612`, `MANUAL_1228_132104` (all `VALID LAYOUT`); the Settings tab under `de-DE` held `Up to date: v1.49.43`; locale cleared again.
* Not exercised: Not checked on a device: the toast texts (`Imported N runs`, `Import cancelled`, `CSV not imported: <reason>`, `Could not save the run history`, `A run is active. Import the history after it ends.`) because toasts are not in the UI tree; the refused import while a run is active; importing from an empty history (`Load the N runs from this CSV file into the run history?` dialog, `IMPORT` button); importing a bad, non-UTF-8, empty, >256 KiB or 33-run file; RFC 4180 quoting (a checkpoint name with a comma, quote or newline), CRLF and BOM files (Rust and host JVM tests only; the AVD names hold no such characters); a `.csv` opened from another app (`ACTION_VIEW`); `Install update` and the system installer screen (installed with `adb install -r`); TalkBack; a physical phone; arm64.
* Screenshots: `shot1543_a_history.png` (373,727 B): the Dashboard history block `RUN HISTORY — newest 6 of 29 runs` with the `Export history (CSV)` and `Import history (CSV)…` buttons; `shot1543_b_confirm.png` (301,118 B): the dialog `Import run history` / `Replace the stored run history (29 runs) with the 2 runs in this CSV file?` with `CANCEL` and `REPLACE`; `shot1543_c_two_runs.png` (341,942 B): `RUN HISTORY — newest first (2 runs)` with rows `imp_1228_one` and `imp_1228_two`; `shot1543_d_restored_28.png` (373,159 B): the 28 restored rows, first `proto_1228_132612`; `shot1543_e_after_run.png` (386,650 B): the Dashboard after the fresh Quick run `proto_1228_153618`.

### v1.49.42 Audit follow-up: CSV schema table, .csv save (SAF), CSV dialog, build 574

* Rust: `cargo test --release --offline` in `appcore/` → 89 tests passed (was 88), 0 failed; new
  `csv_columns_match_the_header_and_the_entry_fields`; the 3 CSV tests unchanged; `ima_core` 0.24.1;
  Rust core 18 files / 8,431 lines (was 8,356).
* Host JVM: 293 tests in 35 classes, 0 failed (`CoreHistoryTest` 11, unchanged).
* Build 574: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` → BUILD SUCCESSFUL in
  6m 55s on the first run, EXIT=0, `grep -c '^w: '` = 0; log `g1542_first.log`.
* APK: 12,668,777 B (was 12,667,953), SHA-256 `5812e2c72ecd33e24740448c91c9a6d390a43d3147828dd20b8f30490409d0c8`, versionCode 128 / 1.49.42, 891 entries;
  changed vs v1.49.41: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,178 → 2,441 B), `assets/dexopt/baseline.profm`, `classes.dex`
  (9,048,664 → 9,051,336 B), `lib/arm64-v8a/libima_core.so` (791,528 → 788,920 B),
  `lib/x86_64/libima_core.so` (891,816 → 887,560 B); the other four `.so` byte-identical.
* Android libraries rebuilt with NDK 28.2.13676358 (`llvm-strip --strip-unneeded`): arm64-v8a 788,920 B,
  x86_64 887,560 B, 105 JNI exports.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores): On the API 37 x86_64 AVD with the 28 stored runs of v1.49.41 (install over v1.49.41: versionCode 127 → 128, versionName 1.49.42; pass 2 installed the same APK again): (1) Settings `Check now` stayed on `Up to date: v1.49.42`. (2) Dashboard history holder `RUN HISTORY — newest 6 of 28 runs` with the `Export history (CSV)` button → dialog `Run history (CSV)` with `COPY` / `SAVE FILE…` / `CLOSE`: the dialog text has 3,827 characters, 17 columns, 28 rows, every row 17 cells, first row `1798493330554,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_1228_132612,10.0393,9.01485,128,512` (screenshot `shot1542b_csv_before.png`). (3) `SAVE FILE…` opened the system document picker with the name `ima_run_history_1228_141902.csv` and its `SAVE` button; the app returned to the Dashboard; the file is at `/storage/0000-0000/ima_sd/ima_run_history_1228_141902.csv`, 3,827 bytes (same length as the dialog text), read back on the host: header 17 columns, 28 rows, 10 `fresh` and 18 `checkpoint` rows, first `proto_1228_132612`, last `proto_1227_170825`. (4) `COPY` closed the dialog (standard AlertDialog button; the toast text is not visible to the harness). (5) A fresh Quick run (`Start: fresh weights`, 512 tokens) reached `READY` at t=160 s with checkpoint `proto_1228_142025`; card `#1  12-28 14:23 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.71 tok/s · proto_1228_142025 · loss masked to 11,262 ids · probe 10.039→9.015 · same numbers as #2`. (6) The history holder read `newest 6 of 29 runs`; the CSV dialog had 3,947 characters and 29 rows with the new run first: `1798496585508,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71053,9.01485,11262,proto_1228_142025,10.0393,9.01485,128,512` (screenshot `shot1542b_csv_after.png`); `CLOSE` closed the dialog (screenshot `shot1542b_dash_after.png`). The crash buffer held 1,065 lines from the harness's own `uiautomator` launcher (`IllegalStateException: UiAutomationService` under load), 0 `com.iqmax.ima` entries.
* Locale check (`loc1542.py`, outside the repo): `loc1542.py` exited 0 (`LOCALE_VERDICT ... ok=True`): under `de-DE` 404 texts over seven tabs (Dashboard 101, Training 98, Hardware 63, Experiments 29, Checkpoints 51, Vocabulary 31, Settings 31) with no decimal comma and no non-ASCII digit; locale cleared → rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00` (dot rows); under `ar-EG` the manual save name was `MANUAL_1228_143037` (ASCII) and the Checkpoints list read `MANUAL_1228_143037`, `PROTO_1228_142025`, `PROTO_1228_132612`, `MANUAL_1228_132104`, `MANUAL_1228_123019`, `MANUAL_1228_122314`; locale cleared again.
* Not exercised: Not checked on a device: the clipboard text and the toast behind `Copy` (the dialog closes like any AlertDialog button and toasts are not in the UI tree); opening the saved `.csv` in another app or a spreadsheet; the cancelled picker path (`CSV not saved`); RFC 4180 quoting (a checkpoint name with a comma, quote or newline) and the 32-row export limit (Rust and host JVM tests only; the AVD names hold no such characters); `Install update` and the system installer screen (installed with `adb install -r`); TalkBack; a physical phone; arm64.
* Screenshots: `shot1542b_csv_before.png` (396,875 B): the `Run history (CSV)` dialog over the Dashboard, monospace header and 28 rows, buttons `SAVE FILE…`, `CLOSE`, `COPY` in accent green; `shot1542b_csv_after.png` (398,652 B): the same dialog with 29 rows, first row `1798496585508,32,fresh,,0,512,15.3133,...,proto_1228_142025,...`; `shot1542b_dash_after.png` (385,723 B): the Dashboard after `CLOSE` with `Latest valid: proto_1228_142025`, `512 tokens trained`, `Start: fresh weights`, `READY`.

### v1.49.41 Run-history CSV export (protohistory::csv, Dashboard button), build 573

* Rust: `cargo test --release --offline` in `appcore/` → 88 tests passed (was 85), 0 failed; 3 new CSV
  tests (rows + header, quoting, non-object skip and reader rules); `ima_core` 0.24.0; Rust core 18
  files / 8,356 lines (was 8,223).
* Host JVM: 293 tests in 35 classes, 0 failed; `CoreHistoryTest` 11 tests (3 new CSV tests through
  the host Rust library).
* Build 573: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`; first attempt failed
  at Kotlin compile (`nativeHistoryCsv` returns `String?`; fixed with `getOrNull() ?: ""`), then
  BUILD SUCCESSFUL in 2m 21s, EXIT=0, `grep -c '^w: '` = 0; log `g1541_first.log`.
* APK: 12,667,953 B (was 12,657,865), SHA-256 `e718ecd0a0a3793541cf8153458b33ae42cdc696336adaade2a0c9b99fc5a87f`, versionCode 127 / 1.49.41, 891 entries;
  changed vs v1.49.40: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`,
  `assets/dexopt/baseline.prof` (2,177 → 2,178 B), `assets/dexopt/baseline.profm`, `classes.dex`
  (9,047,324 → 9,048,664 B), `lib/arm64-v8a/libima_core.so` (782,712 → 791,528 B),
  `lib/x86_64/libima_core.so` (879,656 → 891,816 B); the other four `.so` byte-identical.
* Android libraries rebuilt with NDK 28.2.13676358 (`llvm-strip --strip-unneeded`; `llvm-nm` shows
  `nativeHistoryCsv`): arm64-v8a 791,528 B, x86_64 891,816 B, 105 JNI exports.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores): install 1.49.40 → 1.49.41 on v1.49.40 data, versionCode 126 → 127; the AVD held 27 stored runs (`RUN HISTORY — newest 6 of 27 runs`); Dashboard history card → `Export history (CSV)` → dialog `Run history (CSV)` with `SHARE` / `CLOSE` / `COPY` and a CSV text of 27 rows (3,707 chars): header of 17 columns, every row 17 cells, first row `1798488812764,32,checkpoint,proto_1228_111304,…,proto_1228_121023,8.77023,9.19728,128,9474` (time, start, probe fields; checkpoint `proto_1228_121023` = row #1 on the card), dot-decimal numbers; `CLOSE` dismissed the dialog; then one fresh Quick run (`Start: fresh weights`, 32 chunks, 512 tokens, READY at t=165 s; card row `#1  12-28 13:28 · Quick 32 chunks · fresh weights`, `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015`, `3.71 tok/s · proto_1228_132612 · loss masked to 11,262 ids · probe 10.039→9.015`); the heading became `RUN HISTORY — newest 6 of 28 runs` and the export gave 28 rows (3,827 chars), the new row first: `1798493330554,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_1228_132612,10.0393,9.01485,128,512` (empty `resumed_from`, `start_weights` fresh), the old first row second; crash buffer 0
* Locale check (`loc1541.py`, outside the repo): `loc1541.py` exited 0: under `de-DE` the seven tabs were read (Dashboard 101, Training 98, Hardware 63, Experiments 29, Checkpoints 53, Vocabulary 31, Settings 31; 406 texts, comma-decimal hits `[]`, non-ASCII digit texts 0), the cleared locale showed dot decimals (`0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00`), and `ar-EG` saved a manual checkpoint named `MANUAL_1228_132104 · VALID LAYOUT` (ASCII, no non-ASCII manual name); `LOCALE_VERDICT dash_de=True vocab_11_262=True train_de=True hw_de=True exp_de=True ckpt_de=True vocab_de=True settings_de=True cleared_dot=True ar_ascii_name=True bad=0 ok=True`
* Not exercised: `Copy` / `Share` of the CSV dialog (the three buttons were seen; clipboard and share sheet were not tapped), importing the CSV into another app, a checkpoint or resumed name with a comma, quote or newline on the device (RFC 4180 quoting is covered by Rust and host JVM checks only), the 32-entry cap in the CSV export on the device (27 → 28 rows; the cap is Rust-tested), `Install update` and the system installer screen (installed with `adb install -r`), TalkBack speech (the accessibility tree is read with `uiautomator dump`), a physical phone and arm64
* Screenshots: `shot1541b_csv_after.png` (dialog `Run history (CSV)`, header and 28 rows, first row `…fresh,,0,512,15.3133,9.16246,…proto_1228_132612,10.0393,9.01485,128,512`, `SHARE` / `CLOSE` / `COPY`), `shot1541b_csv_before.png` (27 rows), `shot1541b_dash_after.png` (Dashboard after READY); first-pass copies `shot1541_csv_before.png` / `shot1541_csv_after.png` (same 27-row dialog) / `shot1541_dash_after.png`

### v1.49.40 Generated names use ASCII digits (fmtStamp, Fmt.kt), v1.49.39 record corrected, build 572

* Host JVM: 290 tests in 35 classes, 0 failed; `FmtBytesTest` 7 tests (new:
  `generatedNamesStayAsciiUnderNonAsciiDigitLocales`; premise asserted in the v1.49.39 test too).
* Build 572: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 34s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0;
  log `g1540_first.log`.
* APK: 12,657,865 B (was 12,657,577), SHA-256 `7d4c191ff52f7d85da1ba07c3b937c07b626bc2d8d675ee7e808aeacecba736e`, versionCode 126 / 1.49.40, 891 entries;
  changed vs v1.49.39: `AndroidManifest.xml`, `classes.dex`, `assets/dexopt/baseline.prof`,
  `assets/dexopt/baseline.profm`, `META-INF/version-control-info.textproto`; all six `.so` byte-identical.
* No Rust change: 85 Rust tests (last run in v1.49.30); Rust core 8,223 lines.
* `ar-EG` device check (`ar_before.py`, `loc1540.py`): the `ar-EG` save on v1.49.39 was not obtained: the first attempt (`ar_before.py`, right after the cold boot) did not find the `Save checkpoint` button (a `System UI isn't responding` dialog was on screen; `save button found after 11 swipes: False`), and after the update the AVD refused the v1.49.39 APK (`INSTALL_FAILED_VERSION_DOWNGRADE: Update version code 125 is older than current 126`, with `-r -d`), so the v1.49.39 defect itself was not reproduced on the device; its premise (the default `SimpleDateFormat("MMdd_HHmmss", locale)` prints non-ASCII digits on `ar-EG`, `fa-IR`, `hi-IN-u-nu-deva`) is asserted in `FmtBytesTest`, and the fix is shown on the device by the `ar-EG` name on v1.49.40 (`MANUAL_1228_123019 · VALID LAYOUT`)
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores): On the emulator (main AVD `ima_test`, API 37, x86_64, 4 cores; the AVD held v1.49.39 (versionCode 125) and its data) `adb install -r` over v1.49.39 gave v1.49.40 (versionCode 126); the Settings tab read `Installed: v1.49.40 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.40 (latest release: v1.49.40).` / `Last check: 2026-12-28 12:03:38` (launch check 6.1 s) and Check now read `Last check: 2026-12-28 12:04:41` (5.7 s, `saw Downloading=False`, Settings re-opened 0 times); the Dashboard chart `content-desc` read `next-token loss per chunk: 32 points, last 8.547, min 6.061, max 9.663` on the saved result, `next-token loss per chunk: 11 points, last 9.264, min 8.271, max 9.264` then `12 points, last 8.754, min 8.271, max 9.264` while the Quick run was `RUNNING` (t=48 s), and `READY` came at t=191 s; the run continued from `proto_1228_111304` (8,962 tokens trained before), trained 497 tokens of max 512 and saved checkpoint `proto_1228_121023` (64.1 MB), unseen NLL 9.427 on 128 tokens after the trained part (uniform 9.329); after `READY` the Dashboard and Training charts read `next-token loss per chunk: 32 points, last 9.892, min 8.126, max 9.892`, `loss EMA: 32 points, last 15.766, min 9.929, max 16.159`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 201 (40%), 2 cycles: 68 (14%), 3 cycles: 37 (7%), 4 cycles: 191 (38%)` and `ACL scope distribution: word: 302 (61%), phrase: 139 (28%), sentence: 35 (7%), paragraph: 21 (4%), block: 0 (0%)`; the Training charts read `no data yet` (4 nodes) and the Experiments chart `no data yet` before the run; the crash buffer was empty (`crash buffer lines: 0 | app entries: 0`, no FATAL); `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`
* Locale and name check (`loc1540.py`, outside the repo): `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`; one script (`loc1540.py`, exit 0) restarted the app and read all seven tabs with `uiautomator dump` plus swipes (Dashboard 100 texts, Training 98, Hardware 64, Experiments 29, Checkpoints 57, Vocabulary 31, Settings 31; 410 texts in total): no comma-decimal number and no non-ASCII digit on any tab (`bad []`). The checks: Dashboard dot rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token` and a `0.00e+00` text, and `✓ vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`; Training `1.0× (default)`, `0.000e+00`, `0.00%`; Hardware `kHz` and `GB` rows; Experiments `Chunks per arm (1..256), then tokens per chunk`; Checkpoints `VALID LAYOUT` entries; Vocabulary `CONSTRUCT VOCABULARY (256,000 TOKENS)` and `Target is fixed at 256,000 …`; Settings `Up to date: v1.49.40 (latest release: v1.49.40)`; `LOCALE_VERDICT dash_de=True vocab_11_262=True train_de=True hw_de=True exp_de=True ckpt_de=True vocab_de=True settings_de=True cleared_dot=True ar_ascii_name=True bad=0 ok=True`. Clearing the locale (`--locales ""` → `[]`) and restarting read the Dashboard rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00` (`cleared_dot=True`). With the app locale `ar-EG` (`[ar-EG]`) and a restart, the Dashboard `Save checkpoint` button was found after 5 swipes; the Checkpoints tab then listed `MANUAL_1228_123019 · VALID LAYOUT` (a name generated on the phone under `ar-EG`, ASCII digits) and no non-ASCII manual name; the locale was cleared (`[]`) at the end. An earlier run of the same script read the same seven tabs (`bad []`, 410 texts) but returned `dash_de=False` because it also required an `Engine memory 75.9 MB` text that was not in the dump; that check now tests the dot rows only, and the run above exits 0
* Drawn charts: the harness screenshots (`shot1540_dash_before.png`, `shot1540_train_before.png`, `shot1540_exp.png`, `shot1540_dash_mid.png`, `shot1540_dash_after.png`, `shot1540_train_after.png`, all outside the repo) show the top of each screen; v1.49.40 changes no drawn text, so no new chart screenshot was taken this round (the chart states were seen in v1.49.38, see that release); the locale and `ar-EG` name checks read the screen text and names from `uiautomator dump`, not from screenshots
* Not exercised: a spoken TalkBack session (the accessibility tree was read with `uiautomator dump`, not heard); phones with non-ASCII digits other than the emulator `ar-EG` check (the `ar-EG`, `fa-IR` and `hi-IN-u-nu-deva` protection is host-tested in `FmtBytesTest`; on the device the `ar-EG` check covers the manual checkpoint name only — `proto_`, `auto_` and `run_` names were not generated under `ar-EG`, `proto_` and `auto_` were seen on the emulator with the default locale); a series value that is NaN or infinite on the device; the Experiments chart with data; a 320dp view of the longer chart title; accessibility focus order and TalkBack gesture navigation; arm64 libraries and a physical phone; the `Install update` button and the system installer screen (the runner installs the released APK with `adb install -r`); the remaining not-exercised paths in TESTING

### v1.49.39 One fmtUs formatter for every number and hex fingerprint, seven screens under de-DE, build 571

* Host JVM: 289 tests in 35 classes, 0 failed; `FmtBytesTest` 6 tests (new:
  `usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone`).
* Build 571: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 32s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0;
  log `g1539_first.log`.
* APK: 12,657,577 B (was 12,658,637), SHA-256 `a1ac35d06447abf35bb87265191f0bf67742b12d28385a3ce1ecb561290686be`, versionCode 125 / 1.49.39, 891 entries;
  changed vs v1.49.38: `AndroidManifest.xml`, `classes.dex`, `assets/dexopt/baseline.prof`,
  `META-INF/version-control-info.textproto`; all six `.so` files and `baseline.profm` byte-identical.
* No Rust change: 85 Rust tests (last run in v1.49.30); Rust core 8,223 lines.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores):
  the AVD held v1.49.38 (versionCode 124) and its data (latest valid checkpoint proto_1228_103335, 8,465 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 68 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=125` / `versionName=1.49.39`; **Settings tab:** attempt 1 read the open notification shade (`Display brightness`, `Wi-Fi` …), attempt 2 opened Settings, which already showed `Installed: v1.49.39 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.39 (latest release: v1.49.39).` / `Last check: 2026-12-28 11:04:23` (launch check wait 5.0 s); Check now read the same line (`Last check: 2026-12-28 11:07:12`, 5.2 s, `saw Downloading=False`, Settings re-opened 0 times); **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.978, min 8.061, max 10.767` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_103335`; `RUNNING` at t=16 s; the mid-run probe at t=48 s read `next-token loss per chunk: 10 points, last 9.258, min 8.702, max 9.553`; `READY` at t=215 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_103335 (8,465 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` · 2.75 tok/s · 5687 ms/chunk / `checkpoint: proto_1228_111304 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 8.547 (12.33 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.547, min 6.061, max 9.663`, and the Training tab read `next-token loss per chunk: 32 points, last 8.547, min 6.061, max 9.663`, `loss EMA: 32 points, last 15.810, min 8.675, max 16.799`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 192 (39%), 2 cycles: 80 (16%), 3 cycles: 53 (11%), 4 cycles: 172 (35%)` and `ACL scope distribution: word: 195 (39%), phrase: 134 (27%), sentence: 21 (4%), paragraph: 147 (30%), block: 0 (0%)`; the first history row read `#1 12-28 11:16 · Quick 32 chunks · from proto_1228_103335 (8,465 tokens before) / 497 tokens · EMA 15.680 · next 9.060 · top-1 1.6% · eval 8.547 / 2.75 tok/s · proto_1228_111304 · loss masked to 11,262 ids · probe 9.120→8.644` (heading `RUN HISTORY — newest 6 of 26 runs`); `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, 0 app entries, no FATAL
* Locale check (`loc1539.py`, outside the repo): `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`; after a force-stop and restart the tabs were opened and their texts read with `uiautomator dump` plus one or two swipes. `loc1539.py` read six tabs (Dashboard 35 texts, Training 69, Hardware 50, Experiments 29, Checkpoints 42, Vocabulary 31) and was cut off by the tool time limit before Settings and before clearing the locale; `loc1539b.py` then read Settings (29 texts: `Installed: v1.49.39 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.39 (latest release: v1.49.39)`) and cleared the locale, and `loc1539c.py`…`loc1539e.py` plus a scroll diagnostic repeated the checks with stricter scroll stops (their verdict lines read ok=False because the session card was scrolled past, not because of a bad number; no comma-decimal or non-ASCII digit was found in any pass). No comma-decimal number and no non-ASCII digit appeared on any tab; the only comma hits on Hardware were CPU core index lists (`P-cores: [0,1] · E-cores: [2,3]`, `primary workers (Gigatoken): [0,1]`, `tokenizer primary [0,1] · overflow [2]`), not decimal numbers. The values read with dots: Dashboard `✓ vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`, `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00% · MTP top-1 0.00%` / `scope 0.0% · boundary 0.0% · conf 0.00`, `0.000 tok/s · 0 ms/token`; Training `Learning-rate scale (flipScale; 1.0 = original bases)` with `1.0× (default)`, idle live metrics `0.000e+00` and `0.00%`; Hardware `free 4.28 GB of 9.70 GB`, `RAM total 3.82 GB · available 2.20 GB`, `used 1.60 GB of 3.82 GB`, `core freq kHz: [2307282,2245954,2395281,2194597]`; Experiments `Chunks per arm (1..256), then tokens per chunk`; Checkpoints `PROTO_1228_111304 · VALID LAYOUT`; Vocabulary `CONSTRUCT VOCABULARY (256,000 TOKENS)` and `Target is fixed at 256,000 (16 special + 256 byte tokens + 255,728 merges)`; Settings `Up to date: v1.49.39 (latest release: v1.49.39)`; a second scan of 173 texts (Dashboard and Training only, `loc1539d.py`) found 0 comma-decimals and 0 non-ASCII digits; clearing the locale (`--locales ""` → `[]`) and restarting read the Dashboard dot rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token` and `0.00e+00`
* Drawn charts: the harness screenshots (`shot1539_dash_before.png`, `shot1539_train_before.png`, `shot1539_exp.png`, `shot1539_dash_mid.png`, `shot1539_dash_after.png`, `shot1539_train_after.png`, all outside the repo) show the top of each screen; v1.49.39 changes no drawn text, so no new chart screenshot was taken this round (the chart states were seen in v1.49.38, see that release); the de-DE check read the screen text from `uiautomator dump`, not from screenshots
* Not exercised: a spoken TalkBack session (the accessibility tree was read with `uiautomator dump`, not heard); phones with non-ASCII digits (the `ar-EG` and `hi-IN-u-nu-deva` protection is host-tested in `FmtBytesTest`; the emulator ran with de-DE only); a series value that is NaN or infinite on the device; the Experiments chart with data; a 320dp view of the longer chart title; accessibility focus order and TalkBack gesture navigation; arm64 libraries and a physical phone; the `Install update` button and the system installer screen (the runner installs the released APK with `adb install -r`); the remaining not-exercised paths in TESTING

### v1.49.38 Chart title drawn in every state, one state rule, build 570

* Host JVM: 288 tests in 35 classes, 0 failed; `ChartTextTest` 9 tests (count unchanged; the 8th
  is `lineStateTellsEmptyNonFiniteAndData`, the 9th pins `total()` / `hasBars(total)`).
* Build 570: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 42s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0;
  log `g1538_first.log`.
* APK: 12,658,637 B (was 12,657,289), SHA-256 `7a13fa89788963394a0aeee1d8203864d1b9f4f28223c983b34609e115f4d0a4`, versionCode 124 / 1.49.38, 891 entries;
  changed vs v1.49.37: `AndroidManifest.xml`, `classes.dex`, `assets/dexopt/baseline.prof`,
  `assets/dexopt/baseline.profm`, `META-INF/version-control-info.textproto`; all six `.so` files
  byte-identical.
* No Rust change: 85 Rust tests (last run in v1.49.30); Rust core 8,223 lines.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores; the AVD had v1.49.37 and its data):
  the AVD held v1.49.37 (versionCode 123) and its data (latest valid checkpoint proto_1228_094531, 7,968 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 68 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=124` / `versionName=1.49.38`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_094531`; `RUNNING` at t=7 s; the mid-run probe at t=48 s read `next-token loss per chunk: 9 points, last 8.403, min 8.403, max 10.155`, then `10 points, last 8.669, min 8.403, max 10.155` and `11 points, last 9.313, min 8.403, max 10.155`; `READY` at t=233 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_094531 (7,968 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` · 2.58 tok/s · 6053 ms/chunk / `checkpoint: proto_1228_103335 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.428 (13.60 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.978, min 8.061, max 10.767`, and the Training tab read `next-token loss per chunk: 32 points, last 8.978, min 8.061, max 10.767`, `loss EMA: 32 points, last 15.341, min 12.603, max 17.123`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 204 (41%), 2 cycles: 89 (18%), 3 cycles: 35 (7%), 4 cycles: 169 (34%)` and `ACL scope distribution: word: 251 (51%), phrase: 18 (4%), sentence: 122 (25%), paragraph: 106 (21%), block: 0 (0%)`; the first history row read `#1 12-28 10:37 · Quick 32 chunks · from proto_1228_094531 (7,968 tokens before) / 497 tokens · EMA 15.450 · next 9.224 · top-1 3.8% · eval 9.428 / 2.58 tok/s · proto_1228_103335 · loss masked to 11,262 ids · probe 9.252→9.331` (screen heading: newest 6 of 25 runs); `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, 0 app entries, no FATAL
* Drawn charts: the harness screenshots (`shot1538_dash_before.png`, `shot1538_train_before.png`, `shot1538_exp.png`, `shot1538_dash_mid.png`, `shot1538_dash_after.png`, `shot1538_train_after.png`, all outside the repo) show the top of each screen; follow-up scripts (outside the repo) scrolled to the charts: `shot1538_train_live.png` and `shot1538_train_hists.png` (after the run) show the drawn corner titles `next-token loss per chunk` (axis `10.767` / `8.061`) and `loss EMA` (axis `17.123` / `12.603`) with the plotted lines, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 204 (41%)`, `2 cycles 89 (18%)`, `3 cycles 35 (7%)`, `4 cycles 169 (34%)` with bars; `shot1538_empty_hists.png` (fresh process, Training tab) shows the two empty line charts drawn `no data yet` with the corner titles `next-token loss per chunk` and `loss EMA` above them (in v1.49.37 the empty Training charts drew no title) and the histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution`; `shot1538_exp_empty.png` (fresh process, Experiments tab) shows the card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet` with the corner title `next-token loss per chunk` above it (in v1.49.37 it drew no title: the regression); `shot1538_empty_live.png` (Dashboard after the relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD)
* Not exercised: a spoken TalkBack session (the accessibility tree was read with `uiautomator dump`, not heard); a series value that is NaN or infinite on the device (no NaN result could be placed on the AVD; `ChartTextTest` covers `lineState` and the `not a finite value` text, and the drawn text rests on the same `lineState` rule by code review); a 1-point chart; the Experiments chart with data (no recorded experiments on the AVD, so it read `next-token loss per chunk: no data yet`; its drawn corner title with data was not seen); the Dashboard chart drawn `no data yet` (the card has a saved result on the AVD); a 320dp view of the title `next-token loss per chunk` (the AVD runs 1080x2340 at 420dpi); accessibility focus order and TalkBack gesture navigation; arm64 libraries and a physical phone; the `Install update` button and the system installer screen (the runner installs the released APK with `adb install -r`); the remaining not-exercised paths in TESTING

### v1.49.37 Drawn charts use the same empty and non-finite words, one loss-series name, build 569

* Host JVM: 288 tests in 35 classes, 0 failed; `ChartTextTest` 9 tests (was 7, +2:
  `nonFiniteSeriesFailsTheDrawableCheck`, `zeroTotalHistogramHasNoBarsToDraw`), every other class
  unchanged.
* Build 569: the first attempt failed at test compile (`ChartTextTest.kt:102`, `assertTrue(...) ==
  false`; fixed to `assertFalse(...)`); the fixed `./gradlew --no-daemon :app:testDebugUnitTest
  :app:assembleRelease` → BUILD SUCCESSFUL in 57 s, EXIT=0, `grep -c 'warning:'` = 0,
  `grep -c '^w: '` = 0; logs `g1537_first.log`, `g1537_second.log`.
* APK: 12,657,289 B (was 12,656,729), SHA-256 `3c722ddb7852ad83a449d6b7646fda6d3e91e3012d929877476933b14ad17420`, versionCode 123 / 1.49.37, 891 entries;
  changed vs v1.49.36: `AndroidManifest.xml`, `classes.dex`, `assets/dexopt/baseline.prof`,
  `META-INF/version-control-info.textproto`; all six `.so` files byte-identical.
* No Rust change: 85 Rust tests (last run in v1.49.30); Rust core 8,223 lines.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores; the AVD had v1.49.36 and its data):
  the AVD held v1.49.36 (versionCode 122) and its data (latest valid checkpoint proto_1228_090231, 7,471 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=123` / `versionName=1.49.37`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet` (was `loss next-token: no data yet`), `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet` (was `loss next-token per chunk: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_090231`; `RUNNING` at t=3 s; the mid-run probe at t=50 s read `next-token loss per chunk: 12 points, last 9.857, min 8.592, max 9.857` and `next-token loss per chunk: 13 points, last 9.705, min 8.592, max 9.857`; `READY` at t=196 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_090231 (7,471 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_094531 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.081 (13.10 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857`, and the Training tab read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` (was `loss next-token: …`), `loss EMA: 32 points, last 15.872, min 10.754, max 16.588`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 210 (42%), 2 cycles: 87 (18%), 3 cycles: 53 (11%), 4 cycles: 147 (30%)` and `ACL scope distribution: word: 121 (24%), phrase: 189 (38%), sentence: 89 (18%), paragraph: 98 (20%), block: 0 (0%)`; the new #1 history row was `12-28 09:48 · Quick 32 chunks · from proto_1228_090231 (7,471 tokens before)` / `497 tokens · EMA 15.466 · next 9.102 · top-1 2.2% · eval 9.081` / `2.99 tok/s · proto_1228_094531 · loss masked to 11,262 ids · probe 8.876→9.016`; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.37 (versionCode 123) (the runner printed the new #1 history row above the rows that were #1–#5 before; it does not print a total count), latest valid checkpoint proto_1228_094531 (7,968 tokens trained) and app locale []; emulator killed, qemu 0
* Drawn charts: the harness screenshots (`shot1537_dash_before.png`, `shot1537_train_before.png`, `shot1537_exp.png`, `shot1537_dash_mid.png`, `shot1537_dash_after.png`, `shot1537_train_after.png`, all outside the repo) show the top of each screen; two follow-up scripts and direct `adb` taps scrolled to the charts: `shot1537_train_live.png` (after the run) shows the drawn corner titles `next-token loss per chunk` and `loss EMA` with the axis values `9.857` / `8.592` and `16.588` / `10.754`, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 210 (42%)`, `2 cycles 87 (18%)` with bars; `shot1537_empty_hists2.png` (fresh process, Training tab) shows both histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution` (before: ten `0 (0%)` rows) and the two line charts drawn `no data yet`; `shot1537_train_empty_live.png` (Dashboard after that relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; `shot1537_exp.png` shows the Experiments card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD)
* Not exercised: a spoken TalkBack session (the accessibility tree was read with `uiautomator dump`, not heard); a series value that is NaN or infinite on the device (no NaN result could be placed on the AVD; `ChartTextTest` covers `not a finite value`, and the drawn text rests on the same `allFinite` rule by code review); a 1-point chart; the Experiments chart with data (no recorded experiments on the AVD, so it read `next-token loss per chunk: no data yet`; its drawn corner title with data was not seen); the Dashboard chart drawn `no data yet` (the card has a saved result on the AVD); a 320dp view of the title `next-token loss per chunk` (the AVD runs 1080x2340 at 420dpi); accessibility focus order and TalkBack gesture navigation; arm64 libraries and a physical phone; the `Install update` button and the system installer screen (the runner installs the released APK with `adb install -r`); the remaining not-exercised paths in TESTING

### v1.49.36 Single-owner chart row text, honest empty and non-finite texts, Experiments title, build 568

* Host JVM: 286 tests in 35 classes, 0 failed; `ChartTextTest` 7 tests (was 5, +2:
  `rowTextIsOneRuleForDrawingAndDescription`, `lineWithNonFiniteValueSaysSo`), every other class
  unchanged.
* Build 568: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 34s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0;
  first-run log `g1536_first.log`.
* APK: 12,656,729 B (was 12,656,133), SHA-256 `726b2974cfdcfc59a334ff69ff47f70e4dd35a980609b3693072e9af37519c7b`, versionCode 122 / 1.49.36, 891 entries;
  changed vs v1.49.35: `AndroidManifest.xml`, `classes.dex`, `assets/dexopt/baseline.prof`,
  `META-INF/version-control-info.textproto`; all six `.so` files byte-identical.
* No Rust change: 85 Rust tests (last run in v1.49.30); Rust core 8,223 lines.
* Emulator (main AVD `ima_test`, API 37, `x86_64`, 4 cores; the AVD had v1.49.35 and its data):
  the AVD held v1.49.35 (versionCode 121) and its data (latest valid checkpoint proto_1228_082111, 6,974 tokens trained; 22 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 56 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=122` / `versionName=1.49.36`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet` (before: ten `0 (0%)` rows); the Experiments tab read `loss next-token per chunk: no data yet` (before: `arm A: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_082111`; `RUNNING` at t=9 s; the mid-run probe at t=48 s read `next-token loss per chunk: 9 points, last 8.821, min 8.796, max 9.363` and `next-token loss per chunk: 10 points, last 8.658, min 8.658, max 9.363`; `READY` at t=215 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_082111 (6,974 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_090231 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 8.891 (12.83 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012`, and the Training tab read `loss next-token: 32 points, last 8.713, min 8.289, max 10.012`, `loss EMA: 32 points, last 15.477, min 9.976, max 16.862`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 202 (41%), 2 cycles: 77 (15%), 3 cycles: 50 (10%), 4 cycles: 168 (34%)` and `ACL scope distribution: word: 107 (22%), phrase: 173 (35%), sentence: 139 (28%), paragraph: 78 (16%), block: 0 (0%)`; the new #1 history row was `12-28 09:05 · Quick 32 chunks · from proto_1228_082111 (6,974 tokens before)` / `497 tokens · EMA 15.744 · next 9.025 · top-1 3.2% · eval 8.891` / `2.88 tok/s · proto_1228_090231 · loss masked to 11,262 ids · probe 9.172→8.893` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.36 (versionCode 122) with the new #1 history row (the runner prints rows #1–#6 only, not a total count), latest valid checkpoint proto_1228_090231 (7,471 tokens trained) and app locale []; emulator killed, qemu 0
* Audit fixes after the release (no behaviour change; the APK stays the 592dbb0 build): `ChartText.row`
  added, `bars()` joins `row()`, `line()` uses `min()` / `max()`; `ChartTextTest` 7 tests pass
  (`g1536_auditfix.log`, 0 warnings); Kotlin 52 files / 10,424 lines, tests 35 / 6,277 lines;
  the release APK was not rebuilt.
* Not exercised: a spoken TalkBack session (the accessibility tree was read with `uiautomator dump`, not heard); a series value that is NaN or infinite on the device (no NaN result could be placed on the AVD; `ChartTextTest` covers `not a finite value`); a chart with exactly 1 point and the Dashboard `no data yet` text on the device (the Dashboard chart is hidden while the card has no series and the AVD card had a saved result; `ChartTextTest` covers `1 point, …` and `no data yet`); the Experiments chart with data (no recorded experiments on the AVD, so it read `loss next-token per chunk: no data yet`); accessibility focus order and TalkBack gesture navigation; the chart drawing beyond the new Experiments corner title; arm64 libraries and a physical phone; the `Install update` button and the system installer screen (the runner installs the released APK with `adb install -r`); the remaining not-exercised paths in TESTING

### v1.49.35 Chart text for screen readers (ChartText), build 567

* Host JVM: 284 tests in 35 classes, 0 failed; new `ChartTextTest` 5 tests, `PrototypeTextTest` 83
  tests (unchanged), `FmtBytesTest` 5 tests (unchanged).
* `ChartTextTest` (new class): `lineWithDataNamesPointsLastMinMax` (`loss next-token: 3 points,
  last 9.100, min 9.000, max 9.200`); `lineWithOnePointOrNoData` (`loss EMA: 1 point, 15.412`,
  `loss EMA: no data yet`, `Line chart: no data yet`); `barsNameEveryRowWithCountAndShare` (five
  rows, `fixed/0: 0 (0%), 1 cycle: 512 (100%), …`);
  `barsRoundSharesUseTheIndexAsFallbackLabelAndHandleAZeroTotal` (`word: 1 (33%), 1: 2 (67%)`,
  zero total `word: 0 (0%), 1: 0 (0%)`, `Histogram: no data yet`); `germanDefaultLocaleKeepsDotDecimals`
  (sets `Locale.GERMANY`, restored in `finally`; dot decimal in the line summary and the shares).
* Build 567: BUILD SUCCESSFUL in 3m 3s on the first run, 284 tests run, 0 failed,
  `grep -c 'warning:'` = 0 and `grep -c '^w: '` = 0 in the first-run log, kept as
  `g1535_first.log`.
* APK: 12,656,133 B, SHA-256 `f027aeb461c3fc8ab346252894b20b4d48e1d7c185b229c4da9993c3449b5fc0`, versionCode 121, 891 entries; the six `.so` files
  byte-identical to v1.49.34 (changed: `AndroidManifest.xml`, `classes.dex`,
  `assets/dexopt/baseline.prof`, `assets/dexopt/baseline.profm`,
  `META-INF/version-control-info.textproto`).
* Emulator (main AVD `ima_test`, API 37, x86_64): the AVD held v1.49.34 (versionCode 120) and its data (latest valid checkpoint proto_1228_072848, 6,477 tokens trained; 21 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=121` / `versionName=1.49.35`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.164, min 8.256, max 9.604` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 0 (0%), 2 cycles: 0 (0%), 3 cycles: 0 (0%), 4 cycles: 0 (0%)` and `ACL scope distribution: word: 0 (0%), phrase: 0 (0%), sentence: 0 (0%), paragraph: 0 (0%), block: 0 (0%)`; the Experiments tab read `arm A: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_072848`; `RUNNING` at t=3 s; the mid-run probe at t=49 s read `next-token loss per chunk: 13 points, last 9.954, min 8.200, max 9.954`; `READY` at t=195 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_072848 (6,477 tokens trained before this run)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_082111 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.132 (13.17 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075`, and the Training tab read `loss next-token: 32 points, last 9.230, min 8.200, max 10.075`, `loss EMA: 32 points, last 15.292, min 11.738, max 16.447`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 193 (39%), 2 cycles: 84 (17%), 3 cycles: 43 (9%), 4 cycles: 177 (36%)` and `ACL scope distribution: word: 178 (36%), phrase: 110 (22%), sentence: 96 (19%), paragraph: 113 (23%), block: 0 (0%)`; the new #1 history row was `12-28 08:24 · Quick 32 chunks · from proto_1228_072848 (6,477 tokens before)` / `497 tokens · EMA 15.360 · next 9.081 · top-1 3.8% · eval 9.132` / `3.00 tok/s · proto_1228_082111 · loss masked to 11,262 ids · probe 9.186→9.109` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.35 (versionCode 121) with 22 history entries, latest valid checkpoint proto_1228_082111 (6,974 tokens trained) and app locale []; emulator killed, qemu 0.
* Harness: The v1.49.35 run passed in one pass (boot 64 s; `EMU1535_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The new step reads `descs(xml)` from each `uiautomator dump` (the `content-desc` attribute) and scrolls each screen (`collect_descs`) until all descriptions are seen. The launch dialog loop tapped `Close app` once at cold start; every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty. The mid-run probe scrolled the Dashboard at t=49 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=3 s and `READY` at t=195 s.

### v1.49.34 Screen numbers with Locale.US (fmtUs), build 566

* Host JVM: 279 tests in 34 classes, 0 failed; `FmtBytesTest` 5 tests (new
  `screenNumbersUseTheUsLocale`), `PrototypeTextTest` 83 tests (unchanged).
* `FmtBytesTest.screenNumbersUseTheUsLocale` sets `Locale.GERMANY` (the old default locale is
  restored in `finally`) and checks `fmtUs`: `%.2e` → `0.00e+00`, `%.1f s` → `0.0 s`,
  `%.3f tok/s · %.0f ms/token` → `0.000 tok/s · 0 ms/token`, `%,d` → `5,483`,
  `%.4f  (next-token %.4f)` → `9.0810  (next-token 9.0810)`, `%-3d|` → `7  |`, `%.1f%%` → `3.7%`,
  and `fmtBytes(1_200_000)` → `1.1 MB`. The other four tests are unchanged.
* Build 566: BUILD SUCCESSFUL in 2m 49s on the first run, 279 tests run, 0 failed,
  `grep -c 'warning:'` = 0 and `grep -c '^w: '` = 0 in the first-run log, kept as
  `g1534_first.log`.
* APK: 12,653,521 B, SHA-256 `29bf4087e011e4e706786566edbe450c3698b19802ec31de731a02cf0d4b4501`, versionCode 120, 891 entries; the six `.so` files
  byte-identical to v1.49.33 (changed: `AndroidManifest.xml`, `classes.dex`,
  `assets/dexopt/baseline.prof`, `META-INF/version-control-info.textproto`).
* Emulator (main AVD `ima_test`, API 37, x86_64): the AVD held v1.49.33 (versionCode 119) and its data (latest valid checkpoint proto_1228_062421, 5,980 tokens trained; 20 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 60 s; at cold start the script's launch dialog loop tapped `Close app` once; **L1 (v1.49.33, app locale de-DE):** `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`, the app was force-stopped and restarted, the Dashboard `CURRENT SESSION` card read (9 rows up to `Flip rate / step`) showed the comma decimals — `State idle`, `0 / ∞ · session 0,0 s`, `engram hit 0,0%`, `top-1 0,00% · MTP top-1 0,00%` / `scope 0,0% · boundary 0,0% · conf 0,00`, `0,000 tok/s · 0 ms/token`, `0,00e+00` (`comma decimals = True`); clearing the locale (`--locales ""` → `[]`) and restarting the same app read `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00%`, `0.000 tok/s · 0 ms/token`, `0.00e+00` and `Engine memory 75.9 MB (params 32 MB + optimizer 32 MB + KV 3.0 MB)` (10 rows, `dot decimals = True`); the app's own launch check at that restart found release v1.49.34 (`Last check: 2026-12-28 07:18:53`); the Settings tab (attempt 1) read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.34 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, Check now re-verified the cached APK (5.9 s, same line, `Last check: 2026-12-28 07:21:36`), `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=120` / `versionName=1.49.34`; the v1.49.34 launch check (4.7 s) read `Up to date: v1.49.34 (latest release: v1.49.34).` (`Last check: 2026-12-28 07:21:53`), Check now (4.6 s) read it again (`07:23:13`), and the Hardware tab read `ima_core 0.23.0 (Rust)`; **L2 (v1.49.34, app locale de-DE):** after the same locale change and restart the `CURRENT SESSION` card (10 rows) read `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00% · MTP top-1 0.00%` / `scope 0.0% · boundary 0.0% · conf 0.00`, `0.000 tok/s · 0 ms/token`, `0.00e+00` and `Engine memory 75.9 MB` (`dot decimals = True`), and the locale was cleared again (`[]`); the runner printed `LOCALE_VERDICT old_de_comma=True old_default_dot=True new_de_dot=True ok=True`; on the Dashboard the history heading was `RUN HISTORY — newest 6 of 20 runs`, the budget spinner was `Quick: 32 chunks × 16 tokens (512 tokens)`, Start mode `continue from a checkpoint` with `Latest valid: proto_1228_062421`; the Quick run went `RUNNING` at t=8 s and `READY` at t=157 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_062421 (5,980 tokens trained before this run)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_072848 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.076 (13.09 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` / `probe: same 128 tokens at token 6,492: NLL 8.794 before training → 9.119 after (0.325 higher)` / `vs previous Quick run (32 chunks): next-token loss +0.012 · loss EMA +0.177 · top-1 accuracy −2.0% · unseen NLL +0.252 · probe gain −0.399 · speed −0.06 tok/s`); the heading moved to `RUN HISTORY — newest 6 of 21 runs`, the new #1 row was `12-28 07:31 · Quick 32 chunks · from proto_1228_062421 (5,980 tokens before)` / `497 tokens · EMA 15.508 · next 8.867 · top-1 2.4% · eval 9.076` / `3.88 tok/s · proto_1228_072848 · loss masked to 11,262 ids · probe 8.794→9.119`, and #2–#6 are the rows that were #1–#5 before; the report dialog opened after 5 swipes (`Automatic prototype report`, 7,896 chars, 127 lines) with `RUN HISTORY (newest first, 21 runs)` and 21 rows; the Dashboard came back with `Latest valid: proto_1228_072848`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.34 (versionCode 120) with 21 history entries, latest valid checkpoint proto_1228_072848, history 21 of 32 and app locale []; emulator killed, qemu 0.
* Harness: The v1.49.34 run passed in one pass (boot 60 s; `EMU1534_EXIT=0`; `LOCALE_VERDICT old_de_comma=True old_default_dot=True new_de_dot=True ok=True`). The new L1/L2 steps set the app locale with `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` and clear it with `--locales ""` (each change checked with `cmd locale get-app-locales`: `[de-DE]` / `[]`), force-stop and restart the app, scroll to the Dashboard `CURRENT SESSION` card and pair each label with the next text; the first L1 read collected 9 rows (the screen with `Flip rate / step` did not yet show `Engine memory`), the other three reads collected 10 rows. The launch dialog loop tapped `Close app` once at cold start (the app was then started again by `launch_sleep`); no `Allow` dialog and no `isn't responding` dialog appeared during the locale restarts (`no_anr` did nothing). Every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`. The B banner named 20 runs before and 21 after, and the measured lines matched (`newest 6 of 20 runs` → `newest 6 of 21 runs`; report `RUN HISTORY (newest first, 21 runs)`).

### v1.49.33 PrototypeCard and PrototypeHistoryText split out of PrototypeReport, build 565

* Host JVM: 278 tests in 34 classes, 0 failed; `PrototypeTextTest` 83 tests (no new method),
  `PrototypeStoreTest` 13 tests, `CoreReportTest` 5 tests.
* `PrototypeTextTest.kt` (1,431 → 1,451 lines), `CoreReportTest.kt` and the Dashboard call sites
  now name `PrototypeCard.*` and `PrototypeHistoryText.*` (176 and 10 references remapped); the
  test methods and assertions are otherwise unchanged.
* `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` adds a 4th stored run while the no-result
  card is cached (a non-`none` → non-`none` stamp change): the card is a new instance (`e`, not
  the same as the 3-run card `b`), state `none`, badge `NOT RUN YET`, total 4, 4 rows, redraw key
  starting `RUN HISTORY — newest first (4 runs)|` and different from the 3-run key, cached again
  (`assertSame`); persisting a ready result gives a different card (`c`, state `ready`, total 4);
  deleting `prototype.json` returns a card equal to `e` (`assertEquals(e, d)`, state `none`,
  total 4) with the same redraw key, cached again.
* Build 565: BUILD SUCCESSFUL in 2m 50s on the first run, 278 tests run, 0 failed,
  `grep -c 'warning:'` = 0 and `grep -c '^w: '` = 0 in the first-run log, kept as
  `g1533_first.log`.
* APK: 12,654,545 B, SHA-256 `3375fa2154efb11ea5c0ee7410088b42832725694bbd50b14a5994548bc0de0c`, versionCode 119, 891 entries; the six `.so` files
  byte-identical to v1.49.32 (changed: `AndroidManifest.xml`, `classes.dex`,
  `assets/dexopt/baseline.prof`, `assets/dexopt/baseline.profm`,
  `META-INF/version-control-info.textproto`).
* Emulator (main AVD `ima_test`, API 37, x86_64): the AVD held v1.49.32 (versionCode 118) and its data (latest valid checkpoint proto_1228_054726, 5,483 tokens trained; 19 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 60 s; at cold start the script's launch dialog loop tapped `Close app` three times (no `system ui isn't responding` this time); the v1.49.32 Settings tab opened on attempt 1 and its update card already read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.33 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 06:17:34` — the old app's own launch check after boot had found release v1.49.33 and downloaded it before the runner looked (the polls saw `Downloading=False`, Settings re-opened 0 times); Check now re-verified the cached APK (`cachedApkDecision` + core `sha256File`, 5.2 s) and read the same downloaded line with `Last check: 2026-12-28 06:20:05`; `adb install -r` printed `Performing Streamed Install` / `Success` and the installed app read `versionCode=119` / `versionName=1.49.33`; the v1.49.33 launch check (5.3 s) read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.33 (latest release: v1.49.33).` / `Last check: 2026-12-28 06:20:24`, and Check now (4.7 s) read the same with `Last check: 2026-12-28 06:21:42`; the Hardware tab read `ima_core 0.23.0 (Rust)`; on the Dashboard the history heading was `RUN HISTORY — newest 6 of 19 runs` with `Latest valid: proto_1228_054726`, mode `Start: continue from a checkpoint`, budget `Quick: 32 chunks × 16 tokens (512 tokens)`; Start ran to READY in 164 s: checkpoint `proto_1228_062421` (5,980 tokens trained = 5,483 + 497), card `unseen: NLL 8.824 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,995: NLL 8.868 before training → 8.794 after (0.074 lower)`, `vs previous Quick run (32 chunks): next-token loss −0.088 · loss EMA −0.314 · top-1 accuracy +0.8% · unseen NLL +0.164 · probe gain +0.123 · speed +0.26 tok/s`; the heading then read `RUN HISTORY — newest 6 of 20 runs`, #1 `12-28 06:26 · Quick 32 chunks · from proto_1228_054726 (5,483 tokens before)` and #2–#6 the five rows that were #1–#5 before; Report opened after 7 swipes (7,889 chars, 124 lines): `RUN HISTORY (newest first, 20 runs)` with 20 rows — #1 `497 tokens · EMA 15.331 · next 8.856 · top-1 4.4% · eval 8.824` / `3.94 tok/s · proto_1228_062421 · loss masked to 11,262 ids · probe 8.868→8.794`, #20 `12-27 17:10 · Quick 32 chunks · fresh weights` (`proto_1227_170825`); the Dashboard reopened on attempt 1; crash buffer 0, app entries 0, uiautomator crash lines 0, FATAL []; the AVD now holds v1.49.33 (versionCode 119) with 20 history entries and latest valid checkpoint proto_1228_062421; emulator killed, qemu 0.
* The stamp blind spot (an equal-length rewrite of a saved file inside one filesystem timestamp
  tick) is named once, in the `PrototypeStore.fileStamp` KDoc; ARCHITECTURE and this section point
  to it.
* Harness: The v1.49.33 run passed in one pass (boot 60 s; `adb install -r` version check read `versionCode=119` / `versionName=1.49.33`; `EMU1533_EXIT=0`). The new `wait_status` logic (log the first screen-text change, and re-open Settings when no status line is visible) was not needed this round: the v1.49.32 Settings tab stayed on screen, so every poll read the update card directly (each wait that logs it printed `Settings re-opened=0`) and the screen did not change during the waits. The B banner line of the harness copy says `(20 stored runs)` both before and after, from a chained replace in the banner text only; the measured lines are `RUN HISTORY — newest 6 of 19 runs` before and `... 20 runs` after, as expected. No `system ui isn't responding` dialog appeared this round (the launch dialog loop tapped `Close app` three times).

### v1.49.32 No-result card cached on the CardEntry path, build 564

* Host JVM: 278 tests in 34 classes, 0 failed; `PrototypeTextTest` 83 tests (+1:
  `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges`), `PrototypeStoreTest` 13 tests
  (unchanged).
* `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` (new): an empty directory returns the
  `NOT RUN YET` card (total 0, no rows) and the same instance on the second call; after a
  3-entry history file is written the card is a new instance with the 3 rows, total 3 and a
  redraw key starting `RUN HISTORY — newest first (3 runs)|`, and is cached again; saving a
  ready result replaces the entry; deleting `prototype.json` returns the cached no-result card
  equal to the earlier one, with the same rows, total and key.
* `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp` adds a `CardEntry` with a null result:
  `cardFresh(eNoResult, null, "/d1", "none")` is true; the wrong stamp `"none:1"`, another
  directory, an object result against that entry and `cardFresh(null, null, "/d1", "none")`
  are false; an entry with an object result is false against a null result.
* `cardStateRebuildsWhenTheSavedResultFileChanges`: the delete path adds the `historyViewKey`
  equality with the card before the delete (3 history rows on `NOT RUN YET` stay the same rows
  and heading after the delete) and `assertSame(c, cardState(dir))` for the cached card.
* Build 564: BUILD SUCCESSFUL in 2m 35s on the first run, 278 tests run, 0 failed,
  `grep -c 'warning:'` = 0 and `grep -c '^w: '` = 0 in the first-run log, kept as
  `g1532_first.log`; the changed classes were not re-run separately.
* APK: 12,652,325 B, SHA-256 `7b8ee6b7cbc8c27307fc0657c800a8920596e76129469b79f5197424ff346838`, versionCode 118, 891 entries; the
  six `.so` files byte-identical to v1.49.31.
* Emulator (main AVD `ima_test`, API 37): the AVD held v1.49.31 (versionCode 117) and its data (latest valid checkpoint proto_1228_050730, 4,986 tokens trained; 18 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 72 s; at cold start the script's launch dialog loop tapped `Close app` once and `no_anr` tapped `Close app` for `system ui isn't responding`; the v1.49.31 Settings tab opened on attempt 1 (`settings open on attempt 1`), but the status polls (240 s and 63 s) then found the screen on the Dashboard tab — the new timeout diagnostics printed the visible texts: the 8 tabs, `AUTOMATIC PROTOTYPE (ONE TAP)`, `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: continue from a checkpoint`, `Latest valid: proto_1228_050730`, `Start`, `Stop` — so the v1.49.31 update card and its check/download of v1.49.32 were not read (the crash buffer was cleared again at the start of the resume run, so the pre-install segment has no crash-buffer read); the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); the system restarted the app right after the install (package-update kill, new process at 05:40:22) and its launch check at 05:40:25 read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).`; the first runner then exited on its own post-install version check (it required versionName and versionCode in one line; `version after: ['versionCode=118 minSdk=29 targetSdk=36', 'versionName=1.49.32']` was read correctly), so a resume run checked the installed version and continued; the v1.49.32 Settings tab opened on attempt 1 and read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:40:25`, and Check now at 05:44:50 read `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:44:50`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`; the Dashboard opened on attempt 1 (`[dashboard] open on attempt 1`); before the run it showed Latest valid `proto_1228_050730` (4,986 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 18 runs` with rows #1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` to #6 `12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)`; one continue Quick run reached READY in 171 s (start text: `load proto_1228_050730 (4,986 tokens trained) first, then train the selected budget ...`), the result card showed `checkpoint: proto_1228_054726 · 64.1 MB · weights 32,000,000 B + manifest ok` (5,483 tokens trained after the run), `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.68 tok/s · 4249 ms/chunk · starts at token 4,986 · loss masked to 11,262 of 256,000 ids`, `unseen: NLL 8.660 (12.49 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,498: NLL 8.596 before training → 8.646 after (0.050 higher)` and `vs previous Quick run (32 chunks): next-token loss −0.304 · loss EMA −0.233 · top-1 accuracy +1.8% · unseen NLL +0.191 · probe gain +0.355 · speed +0.12 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 19 runs` with rows #1 `12-28 05:50 · Quick 32 chunks · from proto_1228_050730 (4,986 tokens before)` to #6 `12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)`, and Latest valid `proto_1228_054726`; the report dialog showed 7,434 characters in 121 lines, `RUN HISTORY (newest first, 19 runs)` and all 19 rows (#1 `12-28 05:50 · Quick 32 chunks · from proto_1228_050730 (4,986 tokens before)` / `497 tokens · EMA 15.645 · next 8.944 · top-1 3.6% · eval 8.660` / `3.68 tok/s · proto_1228_054726 · loss masked to 11,262 ids · probe 8.596→8.646`; #19 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825), found after 6 swipes; after closing it the Dashboard opened on attempt 1 again; the crash buffer (cleared at the start of the resume run) at the end held 0 lines; the AVD now holds v1.49.32 (versionCode 118) with 19 history entries and latest valid checkpoint proto_1228_054726; emulator killed, qemu 0.
* Harness: the runner `emu1532.py` (outside the repo) prints the visible screen texts when a
  status wait times out and checks `versionName` before the update flow (expects v1.49.31) and
  after the install (expects 1.49.32, versionCode 118), exiting with `VERSION_MISMATCH`
  otherwise — the diagnostics the v1.49.31 audit named; its A1 wait grew from 150 s to 240 s.

### v1.49.31 History on a no-result card, publish after write, entry-based card cache check, build 563

* Host JVM: 277 tests in 34 classes, 0 failed; `PrototypeTextTest` 82 tests (one renamed, two
  extended), `PrototypeStoreTest` 13 tests (+1: `failedPersistKeepsTheCachedResultAndTheFile`).
* `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp` (renamed from
  `cardFreshNeedsTheSameResultAndTheSameHistoryStamp`) builds `CardEntry` objects and checks
  `cardFresh(entry, r, dir, stamp)` for the same entry, a different stamp, a different result
  object, a different directory and `null`.
* `cardStateDoesNotCrossDirectories` writes two history files of the same length with the same
  timestamp (equal stamps, different rows `proto_1228_0400/0401` and `proto_1228_0405/0406`):
  `cardState(a)` cached; `persist(b, r)`; `load(b)` is `r`; `cardState(b)` is a new card with b's
  rows, not a's; switching back rebuilds a's card with equal content.
* `cardStateRebuildsWhenTheSavedResultFileChanges` delete path: after deleting `prototype.json`,
  `load` is `null`, the card is `NOT RUN YET` with the exact detail, 3 history rows and
  `historyTotal` 3 (equal to the rows before the delete), and the history file still holds 3.
* `PrototypeStoreTest.failedPersistKeepsTheCachedResultAndTheFile`: `persist(dir, r1)`;
  `prototype.json` set read-only; `persist(dir, r2)` fails silently → `load` returns `r1` (same
  instance), the file stamp is unchanged, the file still holds `r1`; after the file is writable,
  `persist(dir, r2)` publishes `r2`.
* Rust: no Rust file changed (85 tests, last run in v1.49.30); `libima_core.so`,
  `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.30.
* Build 563: the first full run compiled all code, ran 277 tests, and failed only
  `cardStateDoesNotCrossDirectories` on a wrong expectation of the test itself (fixed: persist
  into `b` again before `cardState(b)`); the two changed classes passed in 55s; the final full
  build `./gradlew --no-daemon testDebugUnitTest assembleRelease`: BUILD SUCCESSFUL in 45s
  (incremental, 69 tasks up-to-date), EXIT=0; the first full run's log was overwritten by this
  incremental run, so the Kotlin warning count of build 563 is not recorded.
* APK: 12,652,501 B, SHA-256 `bea2031cd2d663cf8f06a872b6f42d9d491a4db75fe9fae52bff78a3ce72348b`, versionCode 117 / 1.49.31, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.30; changed: `AndroidManifest.xml`,
  `classes.dex` (9,041,692 B, was 9,041,664), `assets/dexopt/baseline.prof` (2,446 B, content
  changed), `META-INF/version-control-info.textproto`; all six `.so` files byte-identical.
* Not exercised on the device: the no-result card with stored history (it needs a deleted or
  failed-save `prototype.json` inside the app's private directory; the AVD image
  `google_apis_playstore` has no `adb root` and the release app is not debuggable, so `run-as`
  is refused; host tests with real files cover it), and the pre-existing not-exercised list of
  v1.49.30.
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1531.log`, `EMU1531_EXIT=0`): the AVD held v1.49.30 (versionCode 116) and its data (latest valid checkpoint proto_1228_042307, 4,489 tokens trained; 17 stored runs; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens (hash 69afe6f26e40) recorded in the v1.49.28 run, unchanged); boot 88 s; at cold start the script's launch dialog loop tapped `Close app` once (after two `launch:` lines; the log does not record the process name); the v1.49.30 Settings tab opened on attempt 1 (`settings open on attempt 1`), but after the tap its update card showed none of the status texts for about 218 s (`Check now` not found; the crash buffer holds 2 uiautomator dump crashes at 05:03:15 and 05:03:21 and no `com.iqmax.ima` entry, so the reason is not established), so the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); afterwards `versionCode=117 minSdk=29 targetSdk=36`, `versionName=1.49.31`; the v1.49.31 Settings tab opened on attempt 1 as well; the launch check at 05:03:39 read `Installed: v1.49.31 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.31 (latest release: v1.49.31).` / `Last check: 2026-12-28 05:03:39`, Check now at 05:04:56 read `Up to date: v1.49.31 (latest release: v1.49.31).` / `Last check: 2026-12-28 05:04:56`; in a retry, which first tried `adb install -r -d` with the v1.49.30 APK and did not downgrade the non-debuggable app (version stayed 117), the Settings tab opened on attempt 1 again and Check now at 05:15:34 and the launch check at 05:15:56 read `Up to date: v1.49.31`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`; the Dashboard opened on attempt 1 (`[dashboard] open on attempt 1`); before the run it showed Latest valid `proto_1228_042307` (4,489 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 17 runs` with rows #1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` to #6 `12-28 00:51`; one continue Quick run reached READY in 173 s (start text: `load proto_1228_042307 (4,489 tokens trained) ... from token 4,489`), the result card showed checkpoint `proto_1228_050730` (64.1 MB, weights 32,000,000 B + manifest ok; 4,986 tokens trained), `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.56 tok/s · 4394 ms/chunk · starts at token 4,489 · loss masked to 11,262 of 256,000 ids`, `unseen: NLL 8.469 (12.22 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,001: NLL 8.173 before training → 8.578 after (0.405 higher)` and `vs previous Quick run (32 chunks): next-token loss +0.003 · loss EMA −0.007 · top-1 accuracy −0.4% · unseen NLL +0.382 · probe gain −0.828 · speed −0.54 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 18 runs` with rows #1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` and Latest valid `proto_1228_050730`; the report dialog showed 7,409 characters in 118 lines, `RUN HISTORY (newest first, 18 runs)` and 18 rows (#1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` / `497 tokens · EMA 15.879 · next 9.248 · top-1 1.8% · eval 8.469` / `3.56 tok/s · proto_1228_050730 · loss masked to 11,262 ids · probe 8.173→8.578`; #18 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825), found after 6 swipes; after closing it the Dashboard opened on attempt 1 again; the crash buffer at the end held 113 lines, 0 from `com.iqmax.ima`, 12 uiautomator lines (two uiautomator dump processes crashed at 05:03:15 and 05:03:21); the AVD now holds v1.49.31 (versionCode 117) with 18 history entries and latest valid checkpoint proto_1228_050730; emulator killed, qemu 0.

### v1.49.30 Directory-aware card cache and one immutable result cache entry, build 562

* Host JVM: 276 tests in 34 classes, 0 failed; `PrototypeTextTest` 82 tests (+1:
  `cardStateDoesNotCrossDirectories`), `PrototypeStoreTest` 12 tests (unchanged).
* `cardStateDoesNotCrossDirectories` uses two real temporary directories and the real core
  through JNI: the same result object persisted in both (history stamps `none`): `cardState(a)`
  cached and returned as the same instance; saving the same object in `b`; `cardState(b)`
  returns a new card, not `a`'s cached one, with equal state and history rows, cached for `b`;
  `cardState(a)` rebuilds `a`'s card with equal content (the single entry held `b`'s card).
  `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` also checks a different directory.
* `cardStateRebuildsWhenTheSavedResultFileChanges` now ends with deleting `prototype.json`:
  `load` is `null`, the card is `NOT RUN YET` with the exact no-result detail and no history
  rows, and the history file still holds 3 entries.
* Rust: `cargo test --release --offline --locked` in `appcore/`: 85 passed, 0 failed (no Rust
  file changed); `libima_core.so` unchanged (arm64-v8a 782,712 B sha256 `39cf78a7…`, x86_64
  879,656 B sha256 `97842837…`; 104 JNI exports each); `tokenizer/` unchanged (3 host tests,
  last run in v1.49.15).
* Build 562: `./gradlew --no-daemon testDebugUnitTest assembleRelease`: BUILD SUCCESSFUL in
  2m 11s, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0.
* APK: 12,652,473 B, SHA-256 `010bb3566f358a14da8312296c587c3030fcda85755ddab4f9796617b2e29fd5`, versionCode 116 / 1.49.30, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.29; `AndroidManifest.xml`,
  `classes.dex` (9,041,664 B, was 9,040,728), `assets/dexopt/baseline.prof` (2,446 B, was
  2,441), `assets/dexopt/baseline.profm`, `META-INF/version-control-info.textproto` differ;
  `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.29.
* Not exercised on the device: an external rewrite of `prototype.json` (the AVD image
  `google_apis_playstore` has no `adb root` and the release app is not debuggable, so `run-as`
  is refused and the runner cannot write the app's private files; the log records the probe;
  host tests cover the path with real files), and the pre-existing not-exercised list of
  v1.49.29 (the `Install update` button, a fresh-weights run, a full 32-entry history file and
  the 32-entry trim).
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1530.log`, `EMU1530_EXIT=0`): the AVD held v1.49.29 (versionCode 115) and its data (latest valid checkpoint proto_1228_034721, 3,992 tokens trained; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens recorded in the v1.49.28 run, unchanged); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` on a dialog three times (twice after the first `am start`, once after the second; the log does not record the process name); with the new `am start` at the start of each Settings attempt the v1.49.29 Settings tab opened on attempt 1; it read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.30 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 04:16:45` (the first read after this already showed the ready text, so the `Downloading` state was not observed and the notification text was not read), Check now at 04:18:58 read the cached `Update v1.49.30 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=116 minSdk=29 targetSdk=36`, `versionName=1.49.30`; the Settings tab of v1.49.30 opened on attempt 1 as well; the launch check at 04:19:15 and Check now at 04:20:33 read `Installed: v1.49.30 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.30 (latest release: v1.49.30).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private `prototype.json`; the Dashboard before the run showed Latest valid `proto_1228_034721` (3,992 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 16 runs` with rows #1 `12-28 03:50 · Quick 32 chunks · from proto_1228_030757 (3,495 tokens before)` to #6 `12-28 00:45 · Quick 32 chunks · from proto_1227_234107 (1,010 tokens before)`; one continue Quick run then reached READY in 149 s (start text named `load proto_1228_034721 (3,992 tokens trained)`), the result card showed checkpoint `proto_1228_042307` (64.1 MB, weights 32,000,000 B + manifest ok; 4,489 tokens trained), `unseen: NLL 8.086 (11.67 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 4,504: NLL 8.577 before training → 8.154 after (0.423 lower)` and `vs previous Quick run (32 chunks): next-token loss +0.326 · loss EMA +0.306 · top-1 accuracy −0.2% · unseen NLL −0.522 · probe gain +0.190 · speed +0.66 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 17 runs` with rows #1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` to #6 `12-28 00:51`, Latest valid `proto_1228_042307`; the report dialog showed 6,871 characters in 115 lines, `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 4.10 tok/s · 3811 ms/chunk · starts at token 3,992 · loss masked to 11,262 of 256,000 ids`, `RUN HISTORY (newest first, 17 runs)` and 17 rows (#1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` / `497 tokens · EMA 15.886 · next 9.245 · top-1 2.2% · eval 8.086` / `4.10 tok/s · proto_1228_042307 · loss masked to 11,262 ids · probe 8.577→8.154`; #17 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825); the crash buffer was empty at the end of the run; the AVD now holds v1.49.30 (versionCode 116) with 17 history entries and latest valid checkpoint proto_1228_042307; emulator killed, qemu 0.

### v1.49.29 Stamped result cache and one immutable card-cache entry, build 561

* Host JVM: 275 tests in 34 classes, 0 failed; `PrototypeTextTest` 81 tests (+1:
  `cardStateRebuildsWhenTheSavedResultFileChanges`), `PrototypeStoreTest` 12 tests (+1:
  `resultCacheRereadsAnExternallyChangedResultFile`). Teardown resets the static caches:
  `PrototypeStore.clearCache()` in `PrototypeStoreTest.removeDirs()`,
  `PrototypeReport.clearCardCache()` + `PrototypeStore.clearCache()` in
  `PrototypeTextTest.restoreDefaults()`.
* `cardStateRebuildsWhenTheSavedResultFileChanges` uses a real temporary directory and the real
  core through JNI: a ready result and 3 history entries → state ready, total 3, 3 rows; an
  external rewrite of `prototype.json` to stopped → state stopped, badge STOPPED, the same
  history rows and redraw key; the next call returns the same card instance.
* `resultCacheRereadsAnExternallyChangedResultFile`: `fileStamp` is `none` before the file
  exists; a stopped file loads and a second `load` returns the same object; a rewritten
  ready+trainedTokens file gives a new object and a different stamp; `persist` stores the
  object and a second `load` returns it; an external error file is read; a deleted file reads
  as `null`; a new file after that is read.
* Rust: `cargo test --release --offline --locked` in `appcore/`: 85 passed, 0 failed (no Rust
  file changed); `libima_core.so` unchanged (arm64-v8a 782,712 B sha256 `39cf78a7…`, x86_64
  879,656 B sha256 `97842837…`; 104 JNI exports each); `tokenizer/` unchanged (3 host tests,
  last run in v1.49.15).
* Build 561: `./gradlew --no-daemon testDebugUnitTest assembleRelease`: BUILD SUCCESSFUL in
  2m 6s, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0.
* APK: 12,651,533 B, SHA-256 `3692f8c2e19b37dd4ad802065c96a4ecfa790a33b67f705b8e36f98760d4862c`, versionCode 115 / 1.49.29, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.28; `AndroidManifest.xml`,
  `classes.dex` (9,040,728 B, was 9,039,404), `assets/dexopt/baseline.prof` (2,441 B, was
  2,458), `assets/dexopt/baseline.profm`, `META-INF/version-control-info.textproto` differ;
  `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.28.
* Not exercised on the device: an external rewrite of `prototype.json` (the AVD image
  `google_apis_playstore` has no `adb root` and the release app is not debuggable, so `run-as`
  is refused and the runner cannot write the app's private files; the log records the probe;
  host tests cover the path with real files), and the pre-existing not-exercised list of
  v1.49.28 (the `Install update` button, a fresh-weights run, a full 32-entry history file and
  the 32-entry trim).
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1529.log`, `EMU1529_EXIT=0`): the AVD held v1.49.28 (versionCode 114) and its data (latest valid checkpoint proto_1228_030757, 3,495 tokens trained; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens recorded in the v1.49.28 run, unchanged); boot 76 s; at cold start the script's launch dialog loop tapped `Close app` once on a dialog (the log does not record the process name); the notification shade was open on the first Settings attempt (`tab=False`; the runner read `Display brightness`, `Wi-Fi`, …; the update notification text itself was not read this time and the script tapped no tab), then the runner's dialog loop closed a `system ui isn't responding` dialog with `Close app`, and attempts 2–6 read Settings' Safety Center page (`Device may be at risk` / `See alerts` / `Device unlock` / `Set a screen lock`; the log does not record what opened it — a host `dumpsys window` check named `com.android.settings/.Settings$SafetyCenterActivity`); the runner was then given `adb shell am start -n com.iqmax.ima/.MainActivity` (`Activity not started, its current task has been brought to the front`) from the host, and the app's Settings tab opened on attempt 7; the v1.49.28 Settings tab then read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.29 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:37:35` (the first read after this already showed the ready text, so the `Downloading` state was not observed), Check now at 03:43:07 read the cached `Update v1.49.29 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=115 minSdk=29 targetSdk=36`, `versionName=1.49.29`; the v1.49.29 launch check at 03:43:30 and Check now at 03:44:42 read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.29 (latest release: v1.49.29).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private `prototype.json`; the Dashboard before the run showed Latest valid `proto_1228_030757` (3,495 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 15 runs` with rows #1 `12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` to #6 `12-27 23:43 · Quick 32 chunks · from proto_1227_233203 (512 tokens before)`; one continue Quick run then reached READY in 175 s (start text named `load proto_1228_030757 (3,495 tokens trained)`), the result card showed checkpoint `proto_1228_034721` (3,992 tokens trained), `unseen: NLL 8.608 (12.42 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 4,007: NLL 8.852 before training → 8.619 after (0.233 lower)` and `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA −0.062 · top-1 accuracy −1.6% · unseen NLL −0.219 · probe gain +0.314 · speed −0.15 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 16 runs` with rows #1 `12-28 03:50 · Quick 32 chunks · from proto_1228_030757 (3,495 tokens before)`, #2 `12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` to #6 `12-28 00:45`; the report dialog showed 6,801 characters in 112 lines, `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.44 tok/s · 4555 ms/chunk · starts at token 3,495 · loss masked to 11,262 of 256,000 ids`, `RUN HISTORY (newest first, 16 runs)` and 16 rows (#16 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825); the crash buffer was empty at the end of the run; the AVD now holds v1.49.29 (versionCode 115) with 16 history entries and latest valid checkpoint proto_1228_034721; emulator killed, qemu 0.

### v1.49.28 History-file stamp in the card cache, build 560

* Host JVM: 273 tests in 34 classes, 0 failed; `PrototypeTextTest` 80 tests (+2:
  `cardFreshNeedsTheSameResultAndTheSameHistoryStamp`, `cardStateRebuildsWhenOnlyTheHistoryFileChanges`),
  `PrototypeStoreTest` 11 tests (+1: `historyStampFollowsTheHistoryFile`).
* `cardStateRebuildsWhenOnlyTheHistoryFileChanges` uses a real temporary directory and the real
  core through JNI: a ready result and 13 history entries → `historyTotal` 13, 6 rows, heading
  `RUN HISTORY — newest 6 of 13 runs`; a second call returns the same cached card; rewriting the
  history file with its first 7 entries → same 6 rows, `historyTotal` 7, heading `RUN HISTORY —
  newest 6 of 7 runs`, different `historyViewKey`; deleting the file → the history is seeded
  from the saved result: 1 run, `RUN HISTORY — newest first (1 run)`.
* Rust: `cargo test --release --offline --locked` in `appcore/`: 85 passed, 0 failed (no Rust
  file changed); `libima_core.so` unchanged (arm64-v8a 782,712 B sha256 `39cf78a7…`, x86_64
  879,656 B sha256 `97842837…`; 104 JNI exports each); `tokenizer/` unchanged (3 host tests,
  last run in v1.49.15).
* Build 560: `./gradlew --no-daemon testDebugUnitTest assembleRelease`: first run: BUILD
  SUCCESSFUL in 3m 11s, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0.
* APK: 12,650,225 B, SHA-256 `3854f50dd0dfec6ba7bb5cee4ba242acdb12c449dc6abb5a4f9a0d3a2146d7d4`, versionCode 114 / 1.49.28, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.27; `AndroidManifest.xml`,
  `classes.dex` (9,039,404 B, was 9,038,332), `assets/dexopt/baseline.prof` (2,458 B, was
  2,446), `META-INF/version-control-info.textproto` differ; `libima_core.so`,
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.27.
* Not exercised on the device: an external history-file trim (the AVD image
  `google_apis_playstore` has no `adb root` and the release app is not debuggable, so `run-as`
  is refused and the runner cannot write the app's private history file; the log records the
  probe; host tests cover the path with real files), and the pre-existing not-exercised list of
  v1.49.27 (the `Install update` button, a fresh-weights run, a full 32-entry history file and
  the 32-entry trim); also the equal-length rewrite of the history file inside one timestamp
  tick (not detected by the `lastModified:length` stamp) and the notification-shade close
  (done with `adb` outside the logged script; `emu1528.py` has no shade close yet).
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1528.log`, `EMU1528_EXIT=0`): the AVD held v1.49.27 (versionCode 113) and its data (latest valid checkpoint proto_1228_022253, 2,998 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 76 s; at cold start the script's launch dialog loop tapped `Close app` once on a dialog (the log does not record the process name) and the v1.49.27 app's update notification (`IMA Trainer update v1.49.28` / `Verified. Tap to open Settings`) was in the open notification shade, so the Settings-tab loop read the shade on attempts 1–4 and the Settings tab opened on attempt 5 (the shade was collapsed and the activity started again with `adb` outside the logged script — the script has no shade close; a harness fix is queued); the v1.49.27 Settings tab then read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:01:45` (the first read after this already showed the ready text, so the `Downloading` state was not observed), Check now at 03:03:46 read the cached `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=114 minSdk=29 targetSdk=36`, `versionName=1.49.28`; the v1.49.28 launch check at 03:04:10 and Check now at 03:05:23 read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.28 (latest release: v1.49.28).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private history file; the AVD data stream stayed input.txt_72666.tokens (480,812 tokens) and the vocabulary 11,262 tokens; the Dashboard before the run (14 stored runs) read heading `RUN HISTORY — newest 6 of 14 runs` with rows #1–#6 from `#1  12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)` to `#6  12-27 23:34 · Quick 32 chunks · fresh weights`, Start mode `continue from a checkpoint`, latest valid proto_1228_022253 (2,998 tokens); one Quick run (continue from proto_1228_022253) reached READY at t=171 s: 32 chunks · 497 tokens, 3.59 tok/s, 4367 ms/chunk, starts at token 2,998, checkpoint proto_1228_030757 (3,495 tokens; 64.1 MB; weights 32,000,000 B + manifest ok), unseen NLL 8.828 (12.74 bits/token) on 128 tokens, probe `same 128 tokens at token 3,510: NLL 8.875 before training → 8.956 after (0.081 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss −0.194 · loss EMA −0.139 · top-1 accuracy −0.8% · unseen NLL −0.045 · probe gain +0.031 · speed −0.37 tok/s`; after the run (15 stored runs) the heading read `RUN HISTORY — newest 6 of 15 runs`, #1 `#1  12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` / `497 tokens · EMA 15.642 · next 8.918 · top-1 4.0% · eval 8.828` / `3.59 tok/s · proto_1228_030757 · loss masked to 11,262 ids · probe 8.875→8.956`, rows #3–#6 as read by the scroll dump (#2 was missed by the dump; the report lists it); the report (opened with `Report (view, copy, share)` after 5 swipes) was 6,495 chars / 109 lines, `RUN HISTORY (newest first, 15 runs)`, and listed all 15 rows (#15 `12-27 17:10 · Quick 32 chunks · fresh weights`, `proto_1227_170825`, still stored); the crash buffer held 113 lines, 0 from `com.iqmax.ima` (the two `FATAL EXCEPTION` lines are the uiautomator dump tool's own `UiAutomationService … already registered!`, 12 uiautomator lines); the emulator was then killed.

### v1.49.27 History redraw key and one owner for the stored count, build 559

* Host JVM: 270 tests in 34 classes, 0 failed; `PrototypeTextTest` 78 tests (+1:
  `historyViewKeyIncludesTheHeading`).
* Rust: `cargo test --release --offline --locked` in `appcore/`: 85 passed, 0 failed (no Rust
  file changed); `libima_core.so` unchanged (arm64-v8a 782,712 B sha256 `39cf78a7…`, x86_64
  879,656 B sha256 `97842837…`; 104 JNI exports each); `tokenizer/` unchanged (3 host tests,
  last run in v1.49.15).
* Build 559: `./gradlew --no-daemon testDebugUnitTest assembleRelease`: first run: BUILD
  SUCCESSFUL in 3m 7s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0.
* APK: 12,649,141 B, SHA-256 `d053616bf659a40f7c4ed397053acfb947e53163b8676f2fce95742374fcc74b`, versionCode 113 / 1.49.27, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.26; `AndroidManifest.xml`,
  `classes.dex` (9,038,332 B, was 9,038,568), `assets/dexopt/baseline.prof` (2,446 B, content
  differs), `META-INF/version-control-info.textproto` differ; `libima_core.so`,
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.26.
* Not exercised on the device: a heading-only redraw — not reachable today: `cardState()`
  caches its `CardState` on the saved result object, so an external history-file change with an
  unchanged saved result keeps the old rows and total until the card state rebuilds (the pure
  key helper is covered by `historyViewKeyIncludesTheHeading`; a history-file stamp in the card
  cache key is queued for the next code pass); and the pre-existing not-exercised list of
  v1.49.26 (the `Install update` button, a fresh-weights run, a full 32-entry history file and
  the 32-entry trim).
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1527.log`, `EMU1527_EXIT=0`): the AVD held v1.49.26 (versionCode 112) and its data (latest valid checkpoint proto_1228_014317, 2,501 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 60 s; the script's launch dialog loop tapped `Close app` three times on dialogs at cold start (the log does not record the process name), then the next launch opened the app and the Settings tab opened on attempt 1; the network was up this time, so the v1.49.26 launch check at 2026-12-28 02:16:34 downloaded the v1.49.27 APK (`Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.27 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 02:16:34`; the first Settings read already showed the ready text, so the `Downloading` state was not observed), Check now at 02:18:45 read `Update v1.49.27 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=113 minSdk=29 targetSdk=36`, `versionName=1.49.27`; the v1.49.27 launch check at 02:18:58 read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.27 (latest release: v1.49.27).` / `Last check: 2026-12-28 02:18:58` and Check now at 02:20:16 the same text with `Last check: 2026-12-28 02:20:16`; Hardware card: `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so the run continued from proto_1228_014317: 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 2,501, READY at 159 s, 3.96 tok/s, 3967 ms/chunk, checkpoint `proto_1228_022253` (2,998 tokens trained), unseen NLL 8.873 on the 128 tokens after the trained part (token 2,998), card and report probe line `probe: same 128 tokens at token 3,013: NLL 8.880 before training → 8.993 after (0.112 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss +0.033 · loss EMA +0.462 · top-1 accuracy +2.8% · unseen NLL −0.086 · probe gain +0.156 · speed +0.18 tok/s`; Dashboard history before the run (13 stored runs): heading `RUN HISTORY — newest 6 of 13 runs`, rows #1–#6 from `#1  12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)` to `#6  12-27 22:50 · Quick 32 chunks · fresh weights`; after the run (14 stored runs): heading `RUN HISTORY — newest 6 of 14 runs`, #1 `#1  12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)` / `497 tokens · EMA 15.781 · next 9.111 · top-1 4.8% · eval 8.873` / `3.96 tok/s · proto_1228_022253 · loss masked to 11,262 ids · probe 8.880→8.993`, #2–#6 as before (probe notes on #2–#4, none on #5–#6); the report (opened with `Report (view, copy, share)` after 6 swipes) was 6,302 chars / 106 lines, `RUN HISTORY (newest first, 14 runs)`, and listed all 14 rows (#14 `proto_1227_170825`, 12-27 17:10, still stored); the crash buffer held 0 lines.

### v1.49.26 32-run history, stored count in the Dashboard heading, build 558

* Host JVM: 269 tests in 34 classes, 0 failed; `PrototypeTextTest` 77 tests (+1:
  `historyHeadingNamesTheShownAndStoredRuns`); `CoreHistoryTest` 8 tests and
  `PrototypeStoreTest` 10 tests (append tests: 33 old entries → 32 kept).
* Rust: `cargo test --release --offline --locked` in `appcore/`: 85 passed, 0 failed
  (renamed `append_keeps_thirty_two_newest_first`); `libima_core.so` rebuilt: arm64-v8a
  782,712 B sha256 `39cf78a7…`, x86_64 879,656 B sha256 `97842837…`; 104 JNI exports each;
  `tokenizer/` unchanged (3 host tests, last run in v1.49.15).
* Build 558: `./gradlew --no-daemon testDebugUnitTest assembleRelease`: first run: BUILD
  SUCCESSFUL in 10m38s (the test worker spent most of the time in the 32 MB checkpoint writes
  of the existing `CoreHashTest` on the Windows temp drive), EXIT=0, `grep -c 'warning'` = 0,
  `grep -c '^w: '` = 0.
* APK: 12,649,373 B, SHA-256 `f92c075a0947c4ed7438d8103bc942d3eb1a3142ed9a81e3de33b1958774f99d`, versionCode 112 / 1.49.26, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.25; `AndroidManifest.xml`,
  `classes.dex` (9,038,568 B, was 9,037,600), `assets/dexopt/baseline.prof` (2,446 B, was
  2,458), `META-INF/version-control-info.textproto` and both `libima_core.so` files differ;
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.25.
* Not exercised on the device: the Dashboard heading before the run (12 stored runs →
  `RUN HISTORY — newest 6 of 12 runs`: the script's heading probe read only the top of the
  screen and the history block was below the fold; the heading was read after the run:
  `newest 6 of 13 runs`), a full 32-entry history file and the 32-entry trim (the device
  history had 13 entries after this round; host-tested), the heading `newest 6 of 32 runs`
  (host test), and a heading change from an older non-ready card state (the Dashboard result
  was READY).
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1526.log`, `EMU1526_EXIT=0`): the AVD held v1.49.25 (versionCode 111) and its data (latest valid checkpoint proto_1228_004824, 2,004 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 68 s; the script's launch dialog loop tapped `Close app` on an ANR dialog once at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1; the emulator network was not yet up after the cold boot, so the v1.49.25 launch check read `Update check failed: Unable to resolve host "api.github.com": No address associated with hostname` (no `Last check` line) and the Settings tab showed the same text; Check now at 2026-12-28 01:39:17 then downloaded the v1.49.26 APK in that check (`Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.26 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 01:39:17`; the `Downloading` state was seen); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=112 minSdk=29 targetSdk=36`, `versionName=1.49.26`; the v1.49.26 launch check at 01:39:42 read `Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.26 (latest release: v1.49.26).` / `Last check: 2026-12-28 01:39:42` and Check now at 01:40:59 the same text with `Last check: 2026-12-28 01:40:59`; Hardware card: `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so the run continued from proto_1228_004824: 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 2,004, READY at 170 s, 3.78 tok/s, 4159 ms/chunk, checkpoint `proto_1228_014317` (2,501 tokens trained), unseen NLL 8.959 on the 128 tokens after the trained part (token 2,501), card and report probe line `probe: same 128 tokens at token 2,516: NLL 8.804 before training → 9.073 after (0.269 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss +0.091 · loss EMA −0.494 · top-1 accuracy −2.0% · unseen NLL −0.118 · probe gain −0.439 · speed +0.30 tok/s`; Dashboard history (12 stored runs before the run, 13 after): #1 `#1  12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)` / `497 tokens · EMA 15.319 · next 9.078 · top-1 2.0% · eval 8.959` / `3.78 tok/s · proto_1228_014317 · loss masked to 11,262 ids · probe 8.804→9.073`, #2 and #3 with their probe notes (`probe 9.266→9.096`, `probe 9.071→9.125`), #4–#6 without a probe note; the Dashboard history heading read `RUN HISTORY — newest 6 of 13 runs` (13 stored runs, 6 shown rows; read in a follow-up pass on the live app after the script, the app was left on the Dashboard with the 13-run history); the report (opened with `Report (view, copy, share)` after 6 swipes) was 6,386 chars / 103 lines, `RUN HISTORY (newest first, 13 runs)`, and listed all 13 rows: #12 `proto_1227_180004` (12-27 18:02) and #13 `proto_1227_170825` (12-27 17:10) were both still stored (the v1.49.25 core's 12-entry cap would have dropped #13 on this append), #4–#13 without a probe note; the crash buffer held 0 lines.

### v1.49.25 Probe gain in the history rows and the vs-previous line, build 557

* Host JVM: 268 tests in 34 classes, 0 failed; `PrototypeTextTest` 76 tests (+4);
  `CoreHistoryTest` 8 tests (probe fields added to the existing tests).
* Rust: `cargo test --release --offline --locked` in `appcore/`: 85 passed, 0 failed
  (`protohistory.rs`: probe cases added inside three existing tests; 85 on Windows, 86 on Unix
  hosts); `libima_core.so` rebuilt: arm64-v8a 782,712 B sha256
  `eb98a4e4…`, x86_64 879,656 B sha256 `d870ad98…`; 104 JNI exports each; `tokenizer/` unchanged
  (3 host tests, last run in v1.49.15).
* Build 557: `./gradlew --no-daemon testDebugUnitTest assembleRelease`: run 1 (10m 41s) and
  run 2 (1m 8s) failed the one new test `previousLineShowsTheProbeGainDelta` (the test's
  `previous` object lacked `budgetChunks`, then `vocabLossMask`); after fixing the test data,
  run 3: BUILD SUCCESSFUL in 57s (incremental), EXIT=0, `grep -c 'warning'` = 0,
  `grep -c '^w: '` = 0.
* APK: 12,648,425 B, SHA-256 `3ec47cc66964729a699803eca3c65ccfb8cde883e9ea070aeebf11c3ed74ddb9`, versionCode 111 / 1.49.25, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.24; `AndroidManifest.xml`,
  `classes.dex` (9,037,600 B, was 9,035,232), `assets/dexopt/baseline.prof` (2,458 B, was
  2,446), `assets/dexopt/baseline.profm` (229 B, differs),
  `META-INF/version-control-info.textproto` and both `libima_core.so` files differ;
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.24.
* Not exercised on the device: a fresh-weights run this round (the Start mode was `continue
  from a checkpoint`, kept from the previous session), `probe: not measured` (evaluator
  failure, empty window, window mismatch, the engine rejecting the run config), a `probe
  gain` left out because one run has no valid probe, the repeat marker on a row with a probe
  note, a Stop during the `probe` step and the `step: probe` card text, and a probe on a
  Standard or Long budget.
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1525.log`, `EMU1525_EXIT=0`): the AVD held v1.49.24 (versionCode 110) and its data (latest valid checkpoint proto_1227_234107, 1,010 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 64 s, then the script's launch dialog loop tapped `Close app` on an ANR dialog once at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1; update flow from v1.49.24: the v1.49.24 launch check at 2026-12-28 00:37:29 downloaded the v1.49.25 APK (`Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`; the `Downloading` state was not observed — the first Settings read already showed the ready text), Check now at 00:39:15 read `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=111 minSdk=29 targetSdk=36`, `versionName=1.49.25`; the v1.49.25 launch check at 00:39:40 read `Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.25 (latest release: v1.49.25).` and Check now at 00:41:04 the same text; Hardware card: `Computed by the Rust core: ima_core 0.22.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so both runs of this round continued from the latest valid checkpoint and no fresh-weights run was made; first run (continue from proto_1227_234107): 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 1,010, READY at 158 s, 3.90 tok/s, 4053 ms/chunk, checkpoint `proto_1228_004232` (1,507 tokens trained), unseen NLL 8.965 on the 128 tokens after the trained part (token 1,507), card and report probe line `probe: same 128 tokens at token 1,522: NLL 9.071 before training → 9.125 after (0.054 higher)` (the probe went up; the probe window at token 1,522 differed from the unseen window at token 1,507 because the pass trained 497 of the 512 planned tokens), `vs previous Quick run (32 chunks): next-token loss +0.002 · loss EMA +0.629 · top-1 accuracy +1.4% · unseen NLL −0.307 · probe gain −0.145 · speed −0.04 tok/s` (−0.054 − 0.091 = −0.145, against the v1.49.24 Train more run's gain 0.091), history `#1  12-28 00:45 · Quick 32 chunks · from proto_1227_234107 (1,010 tokens before) / 497 tokens · EMA 15.832 · next 9.067 · top-1 3.2% · eval 8.965 / 3.90 tok/s · proto_1228_004232 · loss masked to 11,262 ids · probe 9.071→9.125` (no repeat marker), `#2` = the v1.49.24 Train more entry (`proto_1227_234107`, saved before v1.49.25) ends with `loss masked to 11,262 ids` and no probe note; the report (6,106 characters, 100 lines, `RUN HISTORY (newest first, 12 runs)`) shows the `probe:` line after `unseen:` and before the `vs previous` line, the `vs previous` line carries `probe gain −0.145`, its `#1` row ends with ` · probe 9.071→9.125` and its `#2` row has no probe note; Train more (continue from proto_1228_004232): READY at 176 s, 32 chunks · 497 tokens of max 512 (EOS-short), starts at token 1,507, 3.48 tok/s, 4509 ms/chunk, checkpoint `proto_1228_004824` (2,004 tokens trained); unseen NLL 9.077 at token 2,004; probe line on the card and in the report `probe: same 128 tokens at token 2,019: NLL 9.266 before training → 9.096 after (0.170 lower)`; `vs previous Quick run (32 chunks): next-token loss −0.080 · loss EMA −0.019 · top-1 accuracy +0.8% · unseen NLL +0.112 · probe gain +0.224 · speed −0.42 tok/s` (+0.170 − (−0.054) = +0.224); history `#1` ends `loss masked to 11,262 ids · probe 9.266→9.096`, `#2` ends `loss masked to 11,262 ids · probe 9.071→9.125`, `#3` (the v1.49.24 Train more run, proto_1227_234107) and `#4` (the v1.49.24 fresh Quick run, proto_1227_233203) have no probe note; the report shows the same lines and rows; crash buffer 0 lines; emulator killed (`qemu` 0).

### v1.49.24 Held-out probe: the same 128 tokens scored before and after training, build 556

* Host JVM: 264 tests in 34 classes, 0 failed; `PrototypeTextTest` 72 tests (+4).
* Build 556: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 42s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run passed).
* Rust: no Rust file changed since v1.49.19 (not re-run); `appcore/` 85 host tests, `ima_core`
  0.21.1; `tokenizer/` 3 host tests.
* APK: 12,643,945 B, SHA-256 `35ba48e40e6bc90389566412740a3eba84fdecef87441d7f7c59f725254cacc9`, versionCode 110 / 1.49.24, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.23; `AndroidManifest.xml`,
  `classes.dex` (9,035,232 B, was 9,033,084), `baseline.prof` (2,446 B, was 2,451) and
  `META-INF/version-control-info.textproto` differ; `baseline.profm` and all six library files
  byte-identical to v1.49.23.
* Not exercised on the device: a probe that cannot run (`probe: not measured`), a Stop
  during the `probe` step, the running-card text `step: probe` (the before score is a short
  forward pass and no dump caught it), and the probe on a Standard or Long run.
* Emulator (main AVD `ima_test`, API 37, x86_64; logs `emu1524.log` — the run script stopped on a
  reporting-helper `TypeError` after the fresh Quick result card was on screen, `EMU1524_EXIT=1` —
  and `probe1524.log`, `PROBE1524_DONE`, which read the card and report lines and ran the Train
  more pass on the same live emulator): the AVD held v1.49.23 (versionCode 109) and its data (latest valid checkpoint proto_1227_224816, data stream input.txt_72666.tokens 480,812 tokens, vocabulary 11,262 tokens); boot 64 s, then the script's launch dialog loop tapped `Close app` on an ANR dialog twice at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1 (the system Settings safety screen of v1.49.23 did not appear); update flow from v1.49.23: the v1.49.23 launch check at 23:26:45 downloaded the v1.49.24 APK (`Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.24 downloaded (12.1 MB, SHA-256 verified). Tap Install update.`; a relaunch 2.5 s later read the same ready text, no `Downloading` state seen), Check now at 23:29:18 read `Update v1.49.24 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=110 minSdk=29 targetSdk=36`, `versionName=1.49.24`; the v1.49.24 launch check at 23:29:31 read `Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.24 (latest release: v1.49.24).` and Check now at 23:30:47 the same text; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; fresh Quick run (17th history entry): 32 chunks · 512 tokens, READY at 174 s, 3.38 tok/s, 4760 ms/chunk, checkpoint `proto_1227_233203`, unseen NLL 9.015, checks data / vocabulary / training / checkpoint / unseen all ✓; card lines after the unseen line: `probe: same 128 tokens at token 512: NLL 10.039 before training → 9.015 after (1.024 lower)` (the after score is the unseen evaluation itself — same window); history `#1  12-27 23:34 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.38 tok/s · proto_1227_233203 · loss masked to 11,262 ids · same numbers as #2`; report (5,939 characters, `RUN HISTORY (newest first, 12 runs)`): `probe:` line directly after the `unseen:` line and before `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% …`; Train more (continue from proto_1227_233203): READY at 152 s, 32 chunks · 498 tokens of max 512 (a chunk ended early at EOS), starts at token 512, 3.93 tok/s, 3987 ms/chunk, checkpoint `proto_1227_234107` (1,010 tokens trained); unseen NLL 9.272 on 128 tokens after the trained part (token 1,010); probe line on the card and in the report: `probe: same 128 tokens at token 1,024: NLL 9.282 before training → 9.191 after (0.091 lower)` — the probe window (token 1,024) differed from the unseen window (token 1,010), so this pass took the second forward pass; report `vs previous Quick run (32 chunks): next-token loss −0.098 · loss EMA −0.110 · top-1 accuracy −0.1% …`; history `#1` is the continued run (498 tokens, EMA 15.204, next 9.064, top-1 1.8%, eval 9.272, 3.93 tok/s, proto_1227_234107, no repeat marker) and `#2` the fresh run (proto_1227_233203, no marker now); the emulator run script stopped on a reporting-helper script bug (`TypeError` in `emu1524.py`, `EMU1524_EXIT=1`) after the fresh Quick result card was on screen, so the probe lines on the card and in the report and the Train more pass were read by a follow-up script (`probe1524.py`, `PROBE1524_DONE`) on the same live emulator; crash buffer 0 lines; emulator killed (`qemu` 0).

### v1.49.23 Post-delete selection saved and repeat marker on the newest history row, build 555

* Host JVM: 260 tests in 34 classes, 0 failed; `PrototypeTextTest` 68 tests (+4),
  `TokenStreamsTest` 10 tests (two filler assertions removed). `PrototypeTextTest` calls the
  host `ima_core` through `CoreNative.historyEntry`; `TokenStreamsTest` loads no native code.
* Build 555: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 40s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0. The first run had 2
  `Condition is always 'true'` warnings at `TrainingScreen.kt:315`; the redundant `pick != null`
  check was removed and the second run passed clean.
* Rust: no Rust file changed since v1.49.19 (not re-run); `appcore/` 85 host tests, `ima_core`
  0.21.1; `tokenizer/` 3 host tests.
* APK: 12,641,805 B, SHA-256 `c12fda2ecac3f052d107c59b163b90d506ed2fb6420aea081aabc203c9055627`, versionCode 109 / 1.49.23, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.22; `AndroidManifest.xml`,
  `classes.dex` (9,033,084 B, was 9,032,220), `baseline.prof` (2,451 B, was 2,442) and
  `META-INF/version-control-info.textproto` differ; `baseline.profm` and all six library files
  byte-identical to v1.49.22.
* Not exercised on the device this round: a process restart after a delete (a tab switch and a
  second tab round-trip were exercised; a restart reads the same `saveExtras()` selection), a
  repeat marker on a continued run or with the matching row outside the shown range (host-tested
  only), the dialog `CANCEL` path this round (v1.49.22), the delete-flow toasts, arm64 and a
  physical phone.
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1523.log`, `EMU1523_EXIT=0`): the v1.49.23 release APK (versionCode 109, 12,641,805 B) was installed with `adb install -r` over the v1.49.22 app (versionCode 108) on its data (latest valid checkpoint proto_1227_220106, 10 token streams incl. `big_cancel.txt_26549.tokens` (44.0 MB · ~11539448 tokens; the second 44.0 MB stream, `big_cancel.txt_2317.tokens`, was deleted in v1.49.22), vocabulary 11,262 tokens); at cold boot the script's launch dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name), then the system Settings safety screen (`com.android.settings/.Settings$SafetyCenterActivity`, `Device may be at risk`) stayed in front for A0 attempts 1–7; the runner closed `com.android.settings` (`adb shell am force-stop com.android.settings`) and brought the app task to the front, and attempt 8 opened the app's Settings tab; the v1.49.22 launch check had already downloaded v1.49.23 (`Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.23 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 22:38:30`; A1's 2.3 s wait saw no `Downloading` state because that ready text was already on screen), Check now at 22:45:31 served the cached APK (same ready text, no new download); the v1.49.23 launch check at 22:45:46 and Check now at 22:47:00 showed `Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.23 (latest release: v1.49.23).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; fresh Quick run (16th history entry): data `input.txt_72666.tokens` (480,812 tokens), vocabulary 11,262 reused, 32 chunks · 512 tokens, READY at 156 s, 3.74 tok/s, 4315 ms/chunk, EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015, 7/7 automatic checks, checkpoint `proto_1227_224816` (64.1 MB); Dashboard history `RUN HISTORY — newest first (6 runs)` with `#1  12-27 22:50 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.74 tok/s · proto_1227_224816 · loss masked to 11,262 ids · same numbers as #2`, while `#2` (22:03, proto_1227_220106, 3.35 tok/s), `#3` (21:11), `#4` and `#5` had no marker; the report (5,847 chars, 99 lines) listed `RUN HISTORY (newest first, 12 runs)` and its only ` · same numbers as` text was on row `#1` (` · same numbers as #2`); Training tab: spinner `input.txt_86849.tokens` (the key saved in v1.49.22), 10 entries, `Delete stream…` enabled; picking `big_cancel.txt_26549.tokens (44.0 MB · ~11539448 tokens)` and tapping `Delete stream…` opened the `Delete token stream` dialog (buttons `CANCEL` / `DELETE`); after `DELETE` the dialog closed, the entry was gone (9 entries), the spinner showed the next older stream `input.txt_86849.tokens` and `Delete stream…` stayed enabled; after Dashboard→Training and Settings→Training the spinner still showed `input.txt_86849.tokens` with 9 entries (the stream shown after the delete, not the newest `input.txt_72666.tokens`); crash buffer 0 lines (`adb logcat -b crash -d`); `EMU1523_EXIT=0`.

### v1.49.22 Delete stream: remove an internal token stream from the Training tab, build 554

* Host JVM: 256 tests in 34 classes, 0 failed; `TokenStreamsTest` 10 tests (new). No native
  code is loaded by `TokenStreamsTest`.
* Build 554: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  7m 23s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0.
* Rust: no Rust file changed since v1.49.19 (not re-run); `appcore/` 85 host tests, `ima_core`
  0.21.1; `tokenizer/` 3 host tests.
* APK: 12,640,929 B, SHA-256 `e1516f0f30d67ddc1b3fedfceaa9af1b9c1a9086c146a48d9e9e3224fc237ebb`, versionCode 108 / 1.49.22, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.21; `AndroidManifest.xml`,
  `classes.dex` (9,032,220 B, was 9,028,692), `baseline.prof` (2,442 B, was 2,459),
  `baseline.profm` (229 B, was 228) and `META-INF/version-control-info.textproto` differ; all
  six library files byte-identical to v1.49.21.
* Emulator (main AVD `ima_test`, API 37, x86_64; log `emu1522.log`, `EMU1522_EXIT=0`): the v1.49.22 release APK (versionCode 108, 12,640,929 B) was installed with `adb install -r` over the v1.49.21 app (versionCode 107) on its data (latest valid checkpoint proto_1227_210851, 10 token streams: input.txt_29528.tokens, input.txt_95819.tokens, input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens (44.0 MB · ~11539448 tokens each), input.txt_86849.tokens and auto_1227_094921.tokens (1.8 MB · ~480812 tokens each), vocabulary 11,262 tokens); the v1.49.21 launch check at 21:50:10 downloaded v1.49.22 (the card then read `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 21:50:10`), Check now at 21:52:52 served the cached APK (`Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.22 launch check at 21:53:08 and Check now at 21:54:38 showed `Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.22 (latest release: v1.49.22).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; at launch the script's dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name) and Settings opened on attempt 1; Training tab, Token stream card before any job: `Tokenize raw file…` enabled, `Delete stream…` present and enabled, no `Cancel tokenization` button and no job line, 10 streams listed with `input.txt_29528.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was on the device; `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens` (script t=4.5 s) and both `Tokenize raw file…` and `Delete stream…` read `enabled=false` during the job; a tap on the disabled `Tokenize raw file…` button at t=10.9 s opened no picker and the job continued with `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`; `Cancel tokenization` was tapped: the job line became `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 text tokens)`, the Cancel button was gone 4.5 s after the tap, `Tokenize raw file…` and `Delete stream…` read `enabled=true` again, the spinner still listed its 10 entries with the selected stream unchanged (`input.txt_29528.tokens`) and no big_cancel stream was added; the Run control card's state line read `State: idle`; a normal tokenize of `input.txt` (1.1 MB) added `input.txt_72666.tokens` with the job line `Tokenized input.txt: 479873 text tokens → input.txt_72666.tokens · parallel, 4 threads, 1068 ms` (spinner then 11 entries, new stream selected, `Delete stream…` enabled); `big_cancel.txt_2317.tokens` (44.0 MB) was then picked from the spinner (the spinner showed it, `Delete stream…` enabled) and `Delete stream…` was tapped: the dialog `Delete token stream` read `Delete big_cancel.txt_2317.tokens (44.0 MB)?` / `This removes the internal token stream file permanently.` / `A continued run from a checkpoint that recorded this stream is refused with a clear error.` with buttons `CANCEL` and `DELETE`; on the follow-up probe `CANCEL` closed the dialog and left the spinner and its 11 entries unchanged (target present); `DELETE` closed the dialog, the spinner moved to the next older stream `[internal] input.txt_86849.tokens (1.8 MB · ~480812 tokens)`, the list then had 10 entries without `big_cancel.txt_2317.tokens`, `Delete stream…` stayed enabled and the job line was unchanged (`Tokenized input.txt: 479873 text tokens → input.txt_72666.tokens · parallel, 4 threads, 1068 ms`); the v1.49.22 app then ran a fresh Quick run on `input.txt_72666.tokens` (480,812 tokens, internal): READY at T+175 s, 32 chunks · 512 tokens · 3.35 tok/s · 4816 ms/chunk, EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015 (13.01 bits/token) vs uniform 9.329, checks 7/7, checkpoint `proto_1227_220106`, history #1 `12-27 22:03` (15th run of the device; the report read `RUN HISTORY (newest first, 12 runs)`, the card `RUN HISTORY — newest first (6 runs)`); the main script's crash buffer held 113 lines from two `uiautomator` dump-process crashes (`com.android.commands.uiautomator`; `UiAutomationService … already registered!`; at 22:00:28 and 22:00:54) and no `com.iqmax.ima` entry; the crash buffer was cleared before the probe and held 0 lines after it.

### v1.49.21 One TokenizeJob.isRunning rule, tokenize failure line proven on the device, build 553

- Rust: no Rust file changed since v1.49.19 (not re-run); `appcore/` stays at 85 host tests
  (`ima_core` 0.21.1); `tokenizer/` unchanged (3 host tests, last run in v1.49.15).
- Host JVM: 246 tests in 33 classes, 0 failed; `TokenizeJobTest` 15 tests (was 14; new
  `isRunningIsTrueOnlyForTheRunningPhase`), `FmtBytesTest` 4, `DownloadTextTest` 4. No native
  code is loaded by `TokenizeJobTest` or `FmtBytesTest`.
- Build 553: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 27s, EXIT=0; `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run passed).
- APK: 12,637,421 B, SHA-256 `398fad479b965bacb4093dd586055a687d2445e2d5a97a59d2835fc022c6934f`,
  versionCode 107 / 1.49.21, minSdk 29, targetSdk 36, cert unchanged; 891 entries like
  v1.49.20 (none added or removed); `AndroidManifest.xml`, `classes.dex` (9,028,692 B, was
  9,028,532), `baseline.prof` (2,459 B, was 2,445) and `META-INF/version-control-info.textproto`
  differ from the v1.49.20 APK; all six library files are byte-identical to v1.49.20.
- Emulator (main AVD `ima_test`, API 37): the v1.49.21 release APK (versionCode 107, 12,637,421 B) was installed with `adb install -r` over the v1.49.20 app (versionCode 106) on its data (checkpoint proto_1227_202129, 9 token streams: input.txt_95819.tokens, input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.20 launch check at 20:57:56 downloaded v1.49.21 (the card then read `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.21 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 20:57:56`), Check now at 21:02:02 served the cached APK (`Update v1.49.21 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.21 launch check at 21:02:30 and Check now at 21:03:49 showed `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.21 (latest release: v1.49.21).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the first Settings attempt met the boot-time ANR dialogs of Pixel Launcher and System UI (the script tapped `Close app` on both) and Settings opened on attempt 2; Training tab, Token stream card before any job (fresh app process): `Tokenize raw file…` enabled, no `Cancel tokenization` button and no job line, 9 streams listed with `input.txt_95819.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was on the device; `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 4.0 MB / 25.5 MB → 1803330 text tokens` (script t=6.2 s) and `Tokenize raw file…` read `enabled=false` during the job; a tap on the disabled button at t=10.6 s opened no picker (dialog absent) and the job continued with `Tokenizing big_cancel.txt: 12.0 MB / 25.5 MB → 5412105 text tokens`; `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)`, the Cancel button was gone 3.7 s after the tap, `Tokenize raw file…` read `enabled=true` again, the spinner still listed its 9 entries with the selected stream unchanged (`[internal] input.txt_95819.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_29528.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_29528.tokens · parallel, 4 threads, 961 ms`, the spinner then listed 10 entries (the new stream first), `Tokenize raw file…` stayed enabled and no Cancel button was shown after the jobs; the v1.49.21 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 167 s, 3.55 tok/s, 4559 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_210851` (64.1 MB), history entry #1 `12-27 21:11` (the 14th run on the device; the stored history keeps the newest 12), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; the failure path was then provoked on the device in a follow-up probe on the same session: the main script's failed-tokenize block first found no `probe_fail.txt` in the picker (its boot-time push had failed while the storage was not ready yet — `adb shell ls` returned nothing at that moment), so the probe pushed a 4096-byte raw file `probe_fail.txt` again (`push rc 0`, `1 file pushed, 0 skipped … (4096 bytes)`), `Tokenize raw file…` then listed `[internal] input.txt (1.1 MB)`, `[internal] big_cancel.txt (25.5 MB)` and `[internal] probe_fail.txt (4.0 KB)`, the file was removed from the raw folder while the picker was open (`rm` → `removed`), its listed item was tapped and at t=3.3 s the job line read `Tokenization failed: probe_fail.txt: open /storage/emulated/0/Android/data/com.iqmax.ima/files/raw/probe_fail.txt: No such file or directory (os error 2)` with `Tokenize raw file… enabled='true'`, no Cancel button, the spinner still 10 entries with the selected stream unchanged (`input.txt_29528.tokens`), no probe_fail stream and no new stream entry, the Run control card's state line read `State: done` (training state only) and the crash buffer 0 lines; no `Tokenizing probe_fail.txt: 0 B → 0 text tokens` running line was captured for the failing job (it had already failed at the first dump, t=3.3 s; the `0 B` form without a total was captured in v1.49.19 and is host-tested); arm64 and a physical phone were not tested.
- Not exercised: the running line of a failing job (`Tokenizing probe_fail.txt: 0 B → 0 text tokens`) on the device (the job had already failed at the first dump; the `0 B` form without a total was captured in v1.49.19 and is host-tested); the `Tokenization failed: …` and `Tokenized: …` toasts in the UI dumps; the `Tokenization is already running` toast (a guard only since v1.49.20, the button is disabled while a job runs; host-tested); the ` · cancelling…` job-line suffix on the device (host-tested; the `Cancelling…` button text was captured in v1.49.20); the automatic prototype's Stop during its tokenize step and the SAF streaming cancel path (`tokenizeStreamTo`) on the device (unchanged since v1.49.15; code-reviewed only); tapping `Install update` through the Android system installer; arm64; a physical phone.

- Audit follow-up (v1.49.21, docs and the release body only — no app code or APK change): the
  audit found no defect in the changed code and re-ran `:app:testDebugUnitTest` (246 tests in
  33 classes, 0 failed). Corrected in the docs and the release body: the `FEATURES.md` row 63
  seam (`host-tested only). ; v1.49.21: v1.49.21:` → `host-tested only); v1.49.21:`), the
  "the `0 B` form was captured in v1.49.20" claim (v1.49.20 captured `0 B / 25.5 MB → 0 text
  tokens`; the total-less `0 B → 0 text tokens` line was captured in v1.49.19), and the
  boot-time ANR sentence (the app was launched first; the first Settings attempt met the Pixel
  Launcher and System UI ANR dialogs — `Close app` on both — and Settings opened on attempt 2).
  No test was added, removed or changed.

### v1.49.20 Tokenize job running line with the source size, Tokenize button disabled during a job, build 552

- Rust: no Rust file changed since v1.49.19 (not re-run); `appcore/` stays at 85 host tests
  (`ima_core` 0.21.1); `tokenizer/` unchanged (3 host tests, last run in v1.49.15).
- Host JVM: 245 tests in 33 classes, 0 failed; `TokenizeJobTest` 14 tests (was 13; new
  `runningLineShowsTheReadBytesAndTheSourceSize`), `FmtBytesTest` 4, `DownloadTextTest` 4. No
  native code is loaded by `TokenizeJobTest` or `FmtBytesTest`.
- Build 552: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 42s, EXIT=0; `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run passed).
- APK: 12,637,245 B, SHA-256 `32cc9b0a276d615571faacd016cb99dd9909d806815c4853aa28f4b3bb1c15b8`,
  versionCode 106 / 1.49.20, minSdk 29, targetSdk 36, cert unchanged; 891 entries like
  v1.49.19 (none added or removed); `AndroidManifest.xml`, `classes.dex` (9,028,532 B, was
  9,027,760), `baseline.prof` (2,445 B, was 2,447) and `META-INF/version-control-info.textproto`
  differ from the v1.49.19 APK; all four prebuilt libraries are byte-identical to v1.49.19.
- Emulator (main AVD `ima_test`, API 37): the v1.49.20 release APK (versionCode 106, 12,637,245 B) was installed with `adb install -r` over the v1.49.19 app (versionCode 105) on its data (checkpoint proto_1227_192947, 8 token streams: input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.19 launch check at 20:12:13 downloaded v1.49.20 (the card then read `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.20 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 20:12:13`), Check now at 20:15:13 served the cached APK (`Update v1.49.20 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.20 launch check at 20:15:31 and Check now at 20:16:47 showed `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.20 (latest release: v1.49.20).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the script tapped `Close app` on two boot-time ANR dialogs right after the second boot (as on the earlier boots; the crash buffer (`logcat -b crash`) had 0 lines at the end); Training tab, Token stream card before any job (fresh app process): `Tokenize raw file…` enabled, no `Cancel tokenization` button and no job line, 8 streams listed with `input.txt_92727.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder by the script and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens` (script t=5.6 s) and `Tokenize raw file…` read `enabled=false` during the job; a tap on the disabled button at t=10.6 s opened no picker (dialog absent) and the job continued with `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`; `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 text tokens)`, the Cancel button was gone 4.3 s after the tap, `Tokenize raw file…` read `enabled=true` again, the spinner still listed its 8 entries with the selected stream unchanged (`[internal] input.txt_92727.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_95819.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_95819.tokens · parallel, 4 threads, 928 ms`, the spinner then listed 9 entries (the new stream first), `Tokenize raw file…` stayed enabled and no Cancel button was shown after the jobs; the v1.49.20 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 154 s, 3.70 tok/s, 4385 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_202129` (64.1 MB), history entry #1 `12-27 20:24` (the 13th run on the device; the stored history keeps the newest 12), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens` line: it showed the button text `Cancelling…` after its Cancel tap (t=13.5 s) and `Tokenization cancelled: big_cancel.txt (17.0 MB read, 7669024 text tokens)` with the cancel button gone (the probe's cancel arrived at 17.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested; the first cold boot after the publish hit a boot storm (ANR dialogs for System UI and IMA Trainer — `Input dispatching timed out (d9a8e54 com.iqmax.ima/com.iqmax.ima.MainActivity is not responding. Waited 5012ms for FocusEvent(hasFocus=true))`; in that boot the phone process failed to complete startup, `com.google.android.as` ANR'd, and GMS and Settings were killed during startup); the emulator was restarted with a 45 s post-boot settle and the second boot (described above) was clean.
- Not exercised: the failure line with the file name on the device (no tokenize failure
  provoked; host-tested); the `Tokenization is already running` toast (a guard only since
  v1.49.20, the button is disabled while a job runs); the ` · cancelling…` job-line suffix and
  the toasts in the UI dumps; the automatic prototype's Stop during its tokenize step and the
  SAF streaming cancel path (code-reviewed only); tapping `Install update` through the Android
  system installer; arm64; a physical phone.
- Audit follow-up (v1.49.20, docs and the release body only — no app code or APK change): the
  audit found no defect in the changed code and re-ran `:app:testDebugUnitTest` (245 tests in
  33 classes, 0 failed); it checked the APK, the library hashes and every quoted device value
  against the emulator log. Corrected in the docs and the release body: `FEATURES.md` row 63
  (stray `). ;`; stale `Not captured on the device:` list — the probe captured the
  `Cancelling…` button text, and the second-start refusal is now only the toast guard), the
  DEVELOPMENT_LOG §1 attribution (the v1.49.19 audit named device evidence for the unexercised
  paths; the display change was this round's choice), the "no `FATAL EXCEPTION` in the log"
  claim (the script reads only the crash buffer, `logcat -b crash`: 0 lines) and the boot-storm
  note (logcat: the phone process failed to complete startup, `com.google.android.as` ANR'd,
  GMS and Settings were killed during startup), and the `HISTORY_MAX = 12` drift in
  `ARCHITECTURE.md` (the cap is `MAX = 12` in `appcore/src/protohistory.rs`). No test was
  added, removed or changed.

### v1.49.19 Cleanup: dead helpers removed, named byte switch constants, one job snapshot in refresh, build 551

- Rust: `cargo test --release --offline` in `appcore/`: 85 passed, 0 failed on the Windows host
  (`ima_core` 0.21.1); `fmt_bytes_promotes_before_1024` also checks `BYTES_KB`,
  `BYTES_MB_SWITCH` and `BYTES_GB_SWITCH` against the values `fmt_bytes` switches at.
  `tokenizer/` unchanged (3 host tests, last run in v1.49.15).
- Host JVM: 244 tests in 33 classes, 0 failed; `TokenizeJobTest` 13 tests (was 12; new
  `statusLineFormatsTheGivenSnapshot`), `FmtBytesTest` 4 tests (was 5), `DownloadTextTest` 4
  tests. No native code is loaded by `TokenizeJobTest` or `FmtBytesTest`.
- Build 551: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 52s, EXIT=0; `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run passed).
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.21.1 (NDK 28.2.13676358, `llvm-strip
  --strip-unneeded`): arm64-v8a 780,224 B (same size as v1.49.18), sha256 `0c882c7c7b0fce70…`;
  x86_64 878,408 B (same size), sha256 `9e4dfd3d103537ad…`; both match the copies in the APK.
  `libima_engine.so` and `libima_tokenizer.so` inside the APK are byte-identical to v1.49.18.
- APK: 12,636,477 B, SHA-256 `14ae0e61f8a3d5fa9353c379cbc4aa9329c4a36960e71128dfa8375134a3831d`,
  versionCode 105 / 1.49.19, minSdk 29, targetSdk 36, cert unchanged; 891 entries like
  v1.49.18 (none added or removed); `AndroidManifest.xml`, `classes.dex` (9,027,760 B, was
  9,028,384), `baseline.prof` (2,447 B, was 2,442), `META-INF/version-control-info.textproto`
  and the two `libima_core.so` files differ from the v1.49.18 APK.
- Emulator (main AVD `ima_test`, API 37): the v1.49.19 release APK (versionCode 105, 12,636,477 B) was installed with `adb install -r` over the v1.49.18 app (versionCode 104) on its data (checkpoint proto_1227_184601, 7 token streams: input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.18 launch check at 19:20:34 downloaded v1.49.19 (the card then read `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 19:20:34`), Check now at 19:23:34 served the cached APK (`Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.19 launch check at 19:23:49 and Check now at 19:25:07 showed `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.19 (latest release: v1.49.19).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the script tapped `Close app` twice on the first launch after boot and once on a `System UI isn't responding` dialog during boot-time settings navigation (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; the 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder by the script and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=5.1 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 3.4 s after the tap, the spinner still listed its 7 entries with the selected stream unchanged (`[internal] input.txt_68638.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_92727.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_92727.tokens · parallel, 4 threads, 1022 ms`, the spinner then listed 8 entries (the new stream first) and no Cancel button was shown after the jobs; the v1.49.19 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 152 s, 3.76 tok/s, 4297 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_192947` (64.1 MB), history entry #1 `12-27 19:32` (the 12th run on the device), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 8.0 MB → 3607940 text tokens` line: `Tokenization cancelled: big_cancel.txt (17.0 MB read, 7669024 text tokens)`, cancel button gone (the probe's cancel arrived at 17.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested.
- Not exercised: the failure line with the file name on the device (no tokenize failure
  provoked; host-tested); the automatic run's Stop during its tokenize step and the SAF
  streaming cancel path (code-reviewed only); the `Cancelling…` button text, the ` · cancelling…`
  job-line suffix and the toasts in the UI dumps; the second-start refusal; tapping
  `Install update` through the Android system installer; arm64; a physical phone.
- Audit follow-up (v1.49.19, test file and docs — APK unchanged): the audit found that the
  build-551 `FmtBytesTest` trim had dropped the 12.0 MB and 2.50 GB assertions; both are
  restored inside the existing tests (`FmtBytesTest` stays 4 tests; `12.0 MB` and `2.50 GB` in
  `mibDoesNotRoundTo1024`, `200.0 KB` and `1.1 MB` in `kibDoesNotRoundTo1024`, the sub-KiB test
  renamed `bytesAndLastKbValue`), the KDoc corrected, and `./gradlew --no-daemon
  :app:testDebugUnitTest` was re-run: BUILD SUCCESSFUL in 53s, 244 tests in 33 classes, 0
  failed, 0 warnings. The APK and the tag `v1.49.19` (code commit `55334eb`) are unchanged; the
  test file on `main` is newer than the tag.

### v1.49.18 Byte-size 1024 boundary fix (core + UI), single-snapshot TokenizeJob, build 550

- Rust: `cargo test --release --offline` in `appcore/`: 85 passed, 0 failed on the Windows
  host (84 → 85: `fmt_bytes_promotes_before_1024`: `1_048_523`/`1_048_524` → `1023.9 KB`,
  `1_048_525`/`1_048_576` → `1.0 MB`, `1_073_689_395` → `1023.9 MB`, `1_073_689_396`/
  `1_073_741_824` → `1.00 GB`, and scans of 1 MiB ± 4 KiB and 1 GiB ± 4 MiB in which no text
  starts with `1024.`). `tokenizer/` unchanged (3 host tests, last run in v1.49.15).
- Host JVM: 244 tests in 33 classes, 0 failed; `TokenizeJobTest` 12 tests (was 9), new
  `FmtBytesTest` 5 tests, `DownloadTextTest` 4 tests. No native code is loaded by
  `TokenizeJobTest` or `FmtBytesTest`.
- Build 550: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease`: first run
  failed in 2m 48s (243 tests, 1 failed: `TokenizeJobTest.runningLineShowsProgressAndTheCancelRequest`
  — the new boundary assertion called `beginJob()` while the first job was still active); the
  assertion moved into its own test `runningLineUsesTheFixedByteBoundary`; second run BUILD
  SUCCESSFUL in 57s, EXIT=0; `grep -c 'warning'` = 0, `grep -c '^w: '` = 0.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.21.0 (NDK 28.2.13676358, `llvm-strip
  --strip-unneeded`): arm64-v8a 780,224 B (was 780,208), sha256 `31ae4093f2712cdb…`; x86_64
  878,408 B (same size as v1.49.17), sha256 `55ecbb986c7cd962…`; both match the copies in the
  APK. `libima_engine.so` and `libima_tokenizer.so` inside the APK are byte-identical to
  v1.49.17.
- APK: 12,637,081 B, SHA-256 `0f2b3261203d7c613ce549eba78f2525d36d5bc0eee89e9d4a54414b077e0d47`,
  versionCode 104 / 1.49.18, minSdk 29, targetSdk 36, cert unchanged; 891 entries like
  v1.49.17 (none added or removed); `AndroidManifest.xml`, `classes.dex` (9,028,384 B, was
  9,025,488), `baseline.prof`, `baseline.profm`, `META-INF/version-control-info.textproto` and
  the two `libima_core.so` files differ from the v1.49.17 APK.
- Emulator (main AVD `ima_test`, API 37): the v1.49.18 release APK (versionCode 104, 12,637,081 B) was installed with `adb install -r` over the v1.49.17 app (versionCode 103) on its data (checkpoint proto_1227_180004, 6 token streams: input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.17 launch check at 18:36:51 downloaded v1.49.18 (the card then read `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 18:36:51`), Check now at 18:40:02 served the cached APK (`Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.18 launch check at 18:40:18 and Check now at 18:41:33 showed `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.18 (latest release: v1.49.18).`; Hardware card: `Computed by the Rust core: ima_core 0.21.0 (Rust).`; the script tapped one `Close app` dialog button during the first launch after boot (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=3.9 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 3.6 s after the tap, the spinner still listed its 6 entries with the selected stream unchanged (`[internal] input.txt_8635.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_68638.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_68638.tokens · parallel, 4 threads, 810 ms`, the spinner then listed 7 entries (the new stream first) and no Cancel button was shown after the jobs; the v1.49.18 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 167 s, 3.41 tok/s, 4757 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_184601` (64.1 MB), history entry #1 `12-27 18:48` (the 11th run on the device), the report read `RUN HISTORY (newest first, 11 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 4.0 MB → 1803330 text tokens` line: `Tokenization cancelled: big_cancel.txt (9.0 MB read, 4058427 text tokens)`, cancel button gone (the probe's cancel arrived at 9.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested.
- Not exercised: the failure line with the file name on the device (no tokenize failure
  provoked; host-tested); the automatic run's Stop during its tokenize step and the SAF
  streaming cancel path (code-reviewed only); the `Cancelling…` button text, the ` · cancelling…`
  job-line suffix and the toasts in the UI dumps; the second-start refusal; tapping
  `Install update` through the Android system installer; arm64; a physical phone.

- Audit follow-up (v1.49.18, docs only): the CHANGELOG and release body now say
  `DownloadTextTest` adds six boundary values to the parity loop (not four), and the
  DEVELOPMENT_LOG §7 no longer claims the byte boundary was verified on the emulator (host
  tests only; the job line is verified on host and device). Queued for the next code pass
  (minor, none blocking): named constants for the two switch thresholds, one
  `TokenizeJob.state` read in `TrainingScreen.refresh()`, and merging the two `FmtBytesTest`
  cases that repeat `DownloadTextTest` values. No code, APK or tag change.

### v1.49.17 Tokenize job cleanup: typed Phase, file name in the failure line, text-token unit, build 549

- Host JVM: 236 tests in 32 classes, 0 failed; `TokenizeJobTest` 9 tests (was 7):
  `beginClaimsTheJobOnceAndClearsTheLastResult`, `beginNeedsAFileName`,
  `cancelRequestNeedsAnActiveJob`, `endRefusesTheRunningPhase`,
  `runningLineShowsProgressAndTheCancelRequest`, `statusLineIsEmptyWhenIdleOrCleared`,
  `statusLineShowsTheDoneResult`, `statusLineShowsCancelledWithTheProgressReached`,
  `statusLineShowsTheFailureTextWithTheFileName`. No native code is loaded by this class.
- Build 549: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 50s, EXIT=0; `grep -c 'warning'` = 0. The first run failed one new test
  (`beginNeedsAFileName`: `end()` without an outcome kept the last label); `end(Phase.IDLE)` now
  clears label, bytes and tokens, and the rerun passed.
- APK: 12,634,261 B, SHA-256 `71415f8a52094eb6267964ba6a44bfb2d46f580a9e1316f5f7da96a90dd36333`,
  versionCode 103 / 1.49.17, cert unchanged; `libima_engine.so`, `libima_core.so` and
  `libima_tokenizer.so` inside the APK are byte-identical to v1.49.16; packaged `libima_core.so`
  780,208 / 878,408 B and `libima_tokenizer.so` 549,888 / 607,696 B match `jniLibs`.
- Emulator (main AVD `ima_test`, API 37): the v1.49.17 release APK (versionCode 103, 12,634,261 B) was installed with `adb install -r` over the v1.49.16 app (versionCode 102) on its data (checkpoint proto_1227_170825, 5 token streams: input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.16 launch check at 17:50:51 downloaded v1.49.17 (the card then read `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 17:50:51`), Check now at 17:52:58 served the cached APK (`Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.17 launch check at 17:53:16 and Check now at 17:55:00 showed `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.17 (latest release: v1.49.17).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the script tapped two `Close app` dialog buttons during the first launch after boot (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=5.0 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 4.8 s after the tap, the spinner still listed its 5 entries with the selected stream unchanged (`[internal] input.txt_10648.tokens`) and no new `big_cancel` stream was added; the Run control card's state line read `State: idle` (the training state only); two follow-up probes (transcripts in `docs/TESTING.md` §v1.49.17) showed the running line with a non-zero progress value: `Tokenizing big_cancel.txt: 0 B → 0 text tokens` at 3.6 s, `Tokenizing big_cancel.txt: 12.0 MB → 5412105 text tokens` at 7.9 s, Cancel tapped at 8.1 s → `Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)` at 13.8 s with the Cancel button gone (the first probe tapped Cancel at 4.0 s: `Tokenization cancelled: big_cancel.txt (1024.0 KB read, 450796 text tokens)`); a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_8635.tokens (1.8 MB · ~480812 tokens)` and selected it (t=3.5 s; spinner then 6 entries) with the job line `Tokenized input.txt: 479873 text tokens → input.txt_8635.tokens · parallel, 4 threads, 915 ms`; the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_8635.tokens`, `token stream: input.txt_8635.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 153 s → checkpoint `proto_1227_180004` (512 tokens, 3.73 tok/s, 4331 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_180004 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,455 characters, 93 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 10 runs)` with `#1  12-27 18:02 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.73 tok/s · proto_1227_180004 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_180004`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts were not captured in the dumps, no tokenize failure was provoked (the failure line with the file name is host-tested), the pushed raw file was removed from the AVD's raw folder, tapping `Install update` through the Android system installer was not exercised, the state line with a non-idle training state after a job was not captured (`State: idle` only), arm64 and a physical phone were not tested.
- Not exercised: the failure line with the file name on the device (no tokenize failure
  provoked; host-tested); the automatic run's Stop during its tokenize step and the SAF
  streaming cancel path (code-reviewed only); the `Cancelling…` button text, the ` · cancelling…`
  job-line suffix and the toasts in the UI dumps; the second-start refusal; the state line with a
  non-idle training state after a job; tapping `Install update` through the Android system
  installer; arm64; a physical phone.
- Follow-up probes (same device session, after the script; transcripts):
  ```
  raw pick: [internal] big_cancel.txt (25.5 MB)
    t=  3.7s JOB LINE | 'Tokenizing big_cancel.txt: 0 B → 0 text tokens'
    t=  4.0s tapped Cancel tokenization on the progress line
    t=  9.7s JOB LINE | 'Tokenization cancelled: big_cancel.txt (1024.0 KB read, 450796 text tokens)'
  ```
  and
  ```
  raw pick: [internal] big_cancel.txt (25.5 MB)
    t=  3.6s JOB LINE | 'Tokenizing big_cancel.txt: 0 B → 0 text tokens'
    t=  7.9s JOB LINE | 'Tokenizing big_cancel.txt: 12.0 MB → 5412105 text tokens'
    t=  8.1s tapped Cancel tokenization on the progress line
    t= 13.8s JOB LINE | 'Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)'
    t= 13.8s cancel button after cancel: []
  ```
  The first probe tapped Cancel early (`1024.0 KB read`) and shows a `fmtBytes` boundary: bytes
  just below 1 MiB print as `1024.0 KB` instead of `1.0 MB` (fix queued for v1.49.18).
- Audit follow-up (v1.49.17, docs only): the updater quote was corrected to the captured
  `Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` (`Last check:
  2026-12-27 17:50:51`), not the `downloaded (` text; `TokenizeJob.kt` is 76 lines (not 74);
  FEATURES row 63 now lists the v1.49.17 evidence; the probe transcripts are quoted above. Open
  for v1.49.18: the `fmtBytes` boundary, a single-snapshot `TokenizeJob` state (replaces the six
  `@Volatile` fields and the `begin()`/`end()` write ordering, and covers `progress()` /
  `requestCancel()`), one `doneNote()` helper for the job note and the toast prefix, `begin("")`
  now throws `IllegalArgumentException` on the UI path (not reachable from the picker; keep or
  drop), and the failure line with the file name is host-tested only. No code, APK or tag change.

### v1.49.16 Tokenize job status line in the Token stream card, build 548

- Host JVM: 234 tests in 32 classes, 0 failed; `TokenizeJobTest` 7 tests (was 4):
  `beginClaimsTheJobOnceAndClearsTheLastResult`, `cancelRequestNeedsAnActiveJob`,
  `runningLineShowsProgressAndTheCancelRequest`, `statusLineIsEmptyWhenIdleOrCleared`,
  `statusLineShowsTheDoneResult`, `statusLineShowsCancelledWithTheProgressReached`,
  `statusLineShowsTheFailureText`. No native code is loaded by this class.
- Build 548: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 10m 49s, EXIT=0; `grep -c 'warning'` = 0. The test task stalled about 7 minutes
  on a host disk I/O hang inside `CoreHashTest` (unchanged test; the thread dump showed a 32 MB
  `writeBytes` blocked at 0 bytes on the C: drive; a plain 64 MiB write test then ran at
  725 MB/s); the build finished afterwards, and a second run of the same command reported BUILD
  SUCCESSFUL in 36 s with all tasks up to date.
- APK: 12,632,657 B, SHA-256 `089ac23904a78cb7ec346665f6f06a706e21d7cd09f2ce47563782772ee78ab8`,
  versionCode 102 / 1.49.16, cert unchanged; `libima_engine.so`, `libima_core.so` and
  `libima_tokenizer.so` inside the APK are byte-identical to v1.49.15; packaged `libima_core.so`
  780,208 / 878,408 B and `libima_tokenizer.so` 549,888 / 607,696 B match `jniLibs`.
- Emulator (main AVD `ima_test`, API 37): the v1.49.16 release APK (versionCode 102, 12,632,657 B) was installed with `adb install -r` over the v1.49.15 app (versionCode 101) on its data (checkpoint proto_1227_155827, 4 token streams: big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.15 launch check at 16:59:08 downloaded v1.49.16 (`Update v1.49.16 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 17:01:54 served the cached APK (`Update v1.49.16 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.16 launch check at 17:02:10 and Check now at 17:03:30 showed `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.16 (latest release: v1.49.16).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the emulator boot showed the usual System UI and Pixel Launcher "isn't responding" dialogs (closed by the script; none from `com.iqmax.ima`); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line right below the Cancel button: `Tokenizing big_cancel.txt: 0 B → 0 tokens` (script t=6.1 s; a follow-up probe: same line at 3.6 s, then `Tokenizing big_cancel.txt: 8.0 MB → 3607940 tokens` at 8.4 s); `Cancel tokenization` was tapped (script t=6.1 s; probe t=9.0 s): the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (2.0 MB read, 901263 tokens)` (probe: `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 tokens)`), the Cancel button was gone 5.5 s after the tap, the spinner still listed its 4 entries with the selected stream unchanged (`[internal] big_cancel.txt_26549.tokens`) and no new `big_cancel` stream was added; the Run control card's state line read `State: idle` (the training state only); a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_10648.tokens (1.8 MB · ~480812 tokens)` and selected it (t=4.1 s; spinner then 5 entries) with the job line `Tokenized input.txt: 479873 tokens → input.txt_10648.tokens · parallel, 4 threads, 1208 ms`; the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_10648.tokens`, `token stream: input.txt_10648.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 151 s → checkpoint `proto_1227_170825` (512 tokens, 3.77 tok/s, 4315 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_170825 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,276 characters, 90 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 9 runs)` with `#1  12-27 17:10 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.77 tok/s · proto_1227_170825 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_170825`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts were not captured in the dumps, the Run control card's state line was read only as `State: idle` (a non-idle training state after a job is code-reviewed only), no tokenize failure was provoked (the failure line is host-tested), the pushed raw file was removed from the AVD's raw folder, tapping `Install update` through the Android system installer was not exercised, arm64 and a physical phone were not tested.
- Not exercised: the failure line on the device (no tokenize failure provoked; host-tested); the
  automatic run's Stop during its tokenize step and the SAF streaming cancel path (code-reviewed
  only); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts in the UI dumps; the second-start refusal; the Run control card's state line with a non-idle training state after a job (the device read `State: idle` only);
  tapping `Install update` through the Android system installer; arm64; a physical phone.
- Audit follow-up (v1.49.16, docs only): the release body's "Not exercised" bullet and FEATURES
  row 63 were corrected (the probe did capture `Tokenizing big_cancel.txt: 8.0 MB → 3607940
  tokens` at 8.4 s; the Run control card's state line was read only as `State: idle`); the
  ` · cancelling…` job-line suffix was not seen in a dump (host-tested); the probe printed to
  the terminal only and the emulator script's poll loop matched the static `Tokenized file
  (.tokens, int32 LE):` label (the quoted done line is from the `[T2 after normal tokenize]`
  dump); `Tokenization failed:` drops the file name, the done line counts text ids (`479873
  tokens`) while the spinner counts stream ids (`~480812 tokens`), `TokenizeJob` keeps `active`
  beside `phase`, `begin()` sets `active` before clearing the old text, and `Native.kt:34` has
  a merged KDoc — queued for the next code release. No code, APK or tag change.

### v1.49.15 Cancellable tokenization: Training-tab Cancel button, cancellable Rust file encoder, build 547

- Rust tokenizer: `cargo test --release --offline --locked` in `tokenizer/` → 3 passed, 0 failed
  (new `cancelled_encode_stops_and_removes_partial_tmp`: 3 MiB input on 2 threads, cancel at the
  first progress report → `Err("cancelled")`, one report, bytes below the input size, no output,
  no `.tmp`; the same input with a never-cancelling callback writes the whole stream).
- Host JVM: 231 tests in 32 classes, 0 failed; `TokenizeJobTest` 4 tests (new):
  `beginClaimsTheJobOnceAndEndReleasesIt`, `endWithoutNoteKeepsThePreviousNote`,
  `cancelRequestNeedsAnActiveJob`, `cancelledErrorTextIsSharedWithTheRustEncoder`. No native
  code is loaded by this class.
- Build 547: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 29s, EXIT=0; `grep -c 'warning'` = 0.
- Libraries: `libima_tokenizer.so` rebuilt from the tokenizer crate (NDK 28.2.13676358):
  549,888 B arm64-v8a (+992), 607,696 B x86_64 (+2,112), 12 Java exports each
  (`nativeEncodeFileCancellable` new; `llvm-nm -D`). `libima_engine.so` and `libima_core.so`
  unchanged.
- APK: 12,632,673 B, SHA-256 `4ead9fe2b94f2885b45f65bd910127981d13a2f29df935107f97aeeca86e3b44`,
  versionCode 101 / 1.49.15, cert unchanged, packaged `libima_tokenizer.so` 549,888 / 607,696 B
  and `libima_core.so` 780,208 / 878,408 B (byte-identical to `jniLibs`).
- Emulator (main AVD `ima_test`, API 37): the v1.49.15 release APK (versionCode 101, 12,632,673 B) was installed with `adb install -r` over the v1.49.14 app (versionCode 100) on its data (checkpoint proto_1227_144456, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.14 launch check at 15:45:24 downloaded v1.49.15 (`Update v1.49.15 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 15:46:24 served the cached APK (`Update v1.49.15 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.15 launch check at 15:46:42 and Check now at 15:48:01 showed `Installed: v1.49.15 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.15 (latest release: v1.49.15).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; Training tab, token stream spinner: one entry `[internal] auto_1227_094921.tokens (1.8 MB · ~480812 tokens)`, no `Cancel tokenization` button before any job; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the `Cancel tokenization` button (script t=4.3 s, tapped at t=4.8 s; in a follow-up probe visible at 3.9 s, tapped at 4.1 s, gone at 8.6 s, 4.5 s after the tap): the job stopped, the spinner still listed only `[internal] auto_1227_094921.tokens` and kept it selected, no `big_cancel` stream was added; a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_86849.tokens (1.8 MB · ~480812 tokens)` and selected it (t=4.1 s; spinner then 2 entries); the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_86849.tokens`, `token stream: input.txt_86849.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 153 s → checkpoint `proto_1227_155827` (512 tokens, 3.70 tok/s, 4365 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_155827 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,096 characters, 87 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 8 runs)` with `#1  12-27 16:01 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.70 tok/s · proto_1227_155827 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_155827`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); follow-up probes: two unplanned full tokenizations of big_cancel.txt with the parallel encoder completed during probe attempts (the 25.5 MB file tokenizes in under ~12 s on the AVD), each wrote a 44.0 MB, ~11,539,448-token stream (`big_cancel.txt_2317.tokens`, `big_cancel.txt_26549.tokens`), so the spinner then listed 4 entries; these two streams stayed in the app's internal storage (no root on the AVD, no delete action) and the pushed raw file was removed from the AVD's raw folder; the `Tokenizing …` progress line, the `Cancelling…` button text, the `State: idle · tokenization cancelled` line and the toast were not captured in the dumps (the state line sits in the control card below the Token stream card, and on the next 1.5 s refresh it showed the stored training state `State: done` again); tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- Not exercised: the automatic run's Stop during its tokenize step on the device (the AVD
  always had a fitting stream, so the run never tokenized; the flag goes to the same three
  encoder paths the Training-tab cancel used, and the Rust cancel path is host-tested); the
  SAF streaming cancel path (`tokenizeStreamTo`) on the device (the AVD's storage target was
  internal, so the parallel native encoder was used); the second-start refusal toast and the
  `Cancelling…` button state; tapping `Install update` through the Android system installer;
  arm64; a physical phone.
- Audit follow-up (v1.49.15, docs only): the progress and result text is the Run control card's
  state line, below the Token stream card (not beside the Cancel button), and the stored training
  state returns on the next 1.5 s refresh unless that state is `idle`; the automatic tokenize
  step's Stop check (`Auto.kt`) and the Kotlin streaming cancel (`Tokenizer.encodeTo`,
  `tokenizeStreamTo`) have no host test (code-reviewed only); `TokenizeJobTest` covers the job
  state and `begin`'s refusal; `TokNative.nativeEncodeFile` / `EncodeProgress` stay in `Native.kt`
  without an app caller; `TokenizeJobTest.cancelledErrorTextIsSharedWithTheRustEncoder` checks
  the Kotlin constant only.

### v1.49.14 Rust core migration step 4l: report text helpers of the automatic prototype, build 546

- Rust: `cargo test --release --locked --offline` in `appcore/` → 84 passed on Windows (85 on Unix
  hosts), 0 failed (6 tests in `protoreport.rs`, 5 in `protoformat.rs`, 5 in `protoeval.rs`, 5 in
  `protostream.rs`, no warnings).
- Host JVM: 227 tests in 31 classes, 0 failed; `CoreReportTest` 5 tests (new):
  `boundaryHitAndStartLineMatchTheReplacedKotlinRules` (negative, zero and extreme steps; fresh,
  checkpoint, older, missing and non-string fields; `Long.MIN_VALUE` / `Long.MAX_VALUE` and
  string counts), `sampleSummaryMatchesTheReplacedKotlinRule` (mask counts, missing `inMask`,
  non-object elements, field coercions, defaults),
  `longSampleMetaAndBlockMatchTheReplacedKotlinRules` (meta line, block, the default 64-token
  sample, empty and missing samples, `longSampleMax` defaults and coercions, newline escaping),
  `manualLineMatchesTheReplacedKotlinRule` (old saved checks without the new fields, boundary
  stop on/off, boundary hit and none, non-string fields),
  `specSummaryAndCheckRowsMatchTheReplacedKotlinRules` (row padding with long ASCII names and a
  non-BMP name, grouped extremes, shape-line coercions, check rows with non-object elements and
  missing fields, the flat triples from the core). `PrototypeTextTest` (64 tests) passes
  unchanged through the core.
- Build 546: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 50s, EXIT=0; `grep -c '^w: '` = 0. The first test runs failed on the new test
  itself (invalid-JSON assertions; the core treats an invalid text as an empty object); fixed
  in the test, no production change.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.20.0 (NDK 28.2.13676358): 780,208 B
  arm64-v8a (+26,592), 878,408 B x86_64 (+33,672), 104 Java exports each (8 `nativeProtoReport*`
  new; `llvm-nm -D`). Engine and tokenizer unchanged.
- APK: 12,626,789 B, SHA-256 `e28398beff648dbb7d1f25d1f43047f0e624b24fa2830f545470db2d4032446c`,
  versionCode 100 / 1.49.14, cert unchanged, packaged `libima_core.so` 780,208 / 878,408 B
  (byte-identical to `jniLibs`).
- Emulator (main AVD `ima_test`, API 37): the v1.49.14 release APK (versionCode 100) was installed with `adb install -r` over the v1.49.13 app (versionCode 99) on its data (6 history entries, checkpoint proto_1227_134902, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.13 launch check at 14:38:15 downloaded v1.49.14 (`Update v1.49.14 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 14:40:59 and 14:41:08 served the cached APK (`Update v1.49.14 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.14 launch check at 14:41:41 and Check now at 14:43:01 showed `Installed: v1.49.14 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.14 (latest release: v1.49.14).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the saved v1.49.13 result card shown by the v1.49.14 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 171 s → checkpoint `proto_1227_144456` (512 tokens, 3.41 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); the report (4,919 characters, 84 lines) showed the core texts: `MODEL SPEC (reported by the engine)` rows of `specSummary` (`acl 500,000 / 500,000 ok` … `transformer 148,100,000 / 148,100,000 ok`, `vocab 256000 · hidden 768 · heads 12×64`), `AUTOMATIC CHECKS (7 / 7 passed)` rows of `checkRows`, the `SAMPLES (best first)` summary `3 prompts · all ids inside mask [16, 11262): 3/3 · with readable text: 3/3`, the `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block with meta `64 tokens · mask [16, 11262): all ids inside · readable chars: 299 · stopped by boundary: false · ACL boundary hit after 24 tokens`, `start: fresh weights (same deterministic start every run)` and `RUN HISTORY (newest first, 7 runs)` with `#1  12-27 14:47 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.41 tok/s · proto_1227_144456 · loss masked to 11,262 ids` first; the Dashboard card showed `RUN HISTORY — newest first (6 runs)`; no `LAST MANUAL CHECK` section appeared (the AVD has no saved manual check, so the manual-check text was not on the device) and the run's long sample reported a boundary hit, so `ACL boundary hit: none` did not appear; the crash buffer was cleared at the start of the device session and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- Not exercised: the last-manual-check text on the device (the AVD has no saved manual check,
  so no `LAST MANUAL CHECK` section appeared; host-tested); the `ACL boundary hit: none` branch
  on the device (the run's long sample printed `ACL boundary hit after 24 tokens`; both
  branches host-tested); the Dashboard longer-sample row text in the device log (the report's
  `LONG SAMPLE` block printed the meta line of the same helper); the `CoreNative.protoReport*`
  failure fallbacks (the JNI calls succeed on the device path; the Kotlin rules are host-tested,
  the fallbacks are not provoked); `specSummary` skipping a non-object component on the device
  (host-tested; the engine never emits one); tapping `Install update` through the Android
  system installer; arm64; a physical phone.

### v1.49.13 Rust core migration step 4k: stream-choice rules and refusal texts of the automatic prototype, build 545

- Rust: `cargo test --release --locked --offline` in `appcore/` → 78 passed on Windows (79 on Unix
  hosts), 0 failed (5 tests in `protostream.rs`, 5 in `protoformat.rs`, 5 in `protoeval.rs`, no
  warnings).
- Host JVM: 222 tests in 30 classes, 0 failed; `CoreStreamTest` 4 tests (new):
  `minStreamTokensAndPickStreamMatchTheReplacedKotlinRules` (`Int.MIN_VALUE` / `Int.MAX_VALUE`
  chunks and chunk sizes; nine token lists × seven needs),
  `readableAndSavedStreamChoiceMatchTheReplacedKotlinRules` (six token / readable sets; length
  mismatches; recorded SHA-256 against the recorded name; name-only sidecars),
  `skippedUnreadableListAndNoteMatchTheReplacedKotlinRules` (negative and past-the-end choices),
  `refusalTextsMatchTheReplacedKotlinRules` (offset, short, mismatch, unreadable and hint texts;
  `Long.MIN_VALUE` / `Long.MAX_VALUE` and negative counts grouped like Java `%,d`; blank, NBSP
  and space names; the wrapper's null for an empty core text). `PrototypeTextTest` (64 tests)
  passes unchanged through the core.
- Build 545: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 4m 17s, EXIT=0; `grep -c '^w: '` = 0.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.19.0 (NDK 28.2.13676358): 753,616 B
  arm64-v8a (+21,904), 844,736 B x86_64 (+25,944), 96 Java exports each (12 `nativeProto*` new;
  `llvm-nm -D`). Engine and tokenizer unchanged.
- APK: 12,604,945 B, SHA-256 `12dcbd683cedf666a9409a4bc3aab77caeda372f1223eaa21f776ec2b193c628`,
  versionCode 99 / 1.49.13, cert unchanged, packaged `libima_core.so` 753,616 / 844,736 B.
- Emulator (main AVD `ima_test`, API 37): the v1.49.13 release APK (versionCode 99) was installed with `adb install -r` over the v1.49.12 app (versionCode 98) on its data (5 history entries, checkpoint proto_1227_125546, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.12 launch check at 13:39:21 downloaded v1.49.13 (`Update v1.49.13 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 13:45:46 and 13:45:51 served the cached APK (`Update v1.49.13 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.13 launch check at 13:46:04 and Check now at 13:47:20 showed `Installed: v1.49.13 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.13 (latest release: v1.49.13).`; Hardware card: `Computed by the Rust core: ima_core 0.19.0 (Rust).`; the saved v1.49.12 result card shown by the v1.49.13 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; the automatic-prototype Continue hint (core `continue_hint`) read `Fresh: reset the session to the same deterministic weights before training. Continue (latest valid checkpoint): load proto_1227_125546 (512 tokens trained) first, then train the selected budget on the next part of the token stream` before the run and named `proto_1227_134902` after it; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 151 s → checkpoint `proto_1227_134902` (512 tokens, 3.69 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (6 runs)` and report `RUN HISTORY (newest first, 6 runs)` (4,738 characters, 81 lines) with the new `#1  12-27 13:51 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.69 tok/s · proto_1227_134902 · loss masked to 11,262 ids` first and the earlier entries `#2`–`#5` after it in the report (`#1`–`#6` on the Dashboard card); the short-stream, offset, mismatch and unreadable-stream refusal texts and the skipped-unreadable note did not occur in this run (host-tested only); the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- Not exercised: the continued-run choice of the recorded stream (`savedStreamIndex` /
  `isCheckpointStream`; the run used `Start: fresh weights`, so the saved-stream branch did not
  run) and `pickStream` (no production caller; the fresh choice calls `pickReadableStream`), both
  host-tested only; the short-stream, offset, mismatch and unreadable-stream refusal texts on the
  device (host-tested; the device run had no refusal); `skippedUnreadableNote` with a skipped
  stream on the device (host-tested); the `CoreNative.proto*` failure fallbacks (the JNI calls
  succeed on the device path; the rules are host-tested in `CoreStreamTest` and
  `PrototypeTextTest`, the fallbacks are not provoked); tapping `Install update` through the
  Android system installer; arm64; a physical phone. `f3`, `pct` and `floats` stay Kotlin by
  decision (not part of this step); the `PrototypeReport` text helpers stay Kotlin for now.

### v1.49.12 Rust core migration step 4j: rate, budget and label rules of the automatic prototype, build 544

- Rust: `cargo test --release --locked --offline` in `appcore/` → 73 passed on Windows (74 on Unix
  hosts), 0 failed (5 tests in `protoformat.rs`, 5 in `protoeval.rs`, no warnings).
- Host JVM: 218 tests in 29 classes, 0 failed; `CoreProtoTest` 3 tests (new):
  `specTablesMatchTheCoreRules` (Kotlin `RATE_CHOICES`, `AUTO_BUDGETS`, `AUTO_BUDGET_PREF_KEYS`,
  the Custom budget limits and the engine rate range 0.0625..16 against the core rules; a tie
  keeps the earlier offer), `rateLabelMatchesBigDecimalForTheEngineRange` (`rateLabel`, `rateNote`,
  `rateChoiceLabel` and `rateArmLabel` against a `BigDecimal` oracle on 28 scales inside and
  outside the range), `customChunksFromTypedMatchesKotlinParsing` (oracle = the replaced Kotlin
  rule; 43 texts × 7 last-valid values, plus null typed text and Unicode digits).
  `PrototypeTextTest` 64 tests pass unchanged through the core.
- Build 544: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 4s, EXIT=0; `grep -c '^w: '` = 0.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.18.0 (NDK 28.2.13676358): 731,712 B
  arm64-v8a (+13,152), 818,792 B x86_64 (+14,600), 84 Java exports each (16 `nativeProto*` +
  `nativeEvalArmMaskNote` new; `llvm-nm` verified). Engine and tokenizer unchanged.
- APK: 12,585,277 B, SHA-256 `3036940e5e3422cab0b44fc71acbc3f6047ee8d85a4ac2bb45d4d4b56c200473`,
  versionCode 98 / 1.49.12, cert unchanged, packaged `libima_core.so` 731,712 / 818,792 B.
- Emulator (main AVD `ima_test`, API 37): the v1.49.12 release APK (versionCode 98) was installed with `adb install -r` over the v1.49.11 app (versionCode 97) on its data (4 history entries, checkpoint proto_1227_121250); the v1.49.11 launch check at 12:51:17 downloaded v1.49.12 (`Update v1.49.12 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 12:52:05 and 12:52:15 served the cached APK (`Update v1.49.12 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.12 launch check at 12:52:46 and Check now at 12:54:04 showed `Installed: v1.49.12 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.12 (latest release: v1.49.12).`; Hardware card: `Computed by the Rust core: ima_core 0.18.0 (Rust).`; the saved v1.49.11 result card shown by the v1.49.12 app carried `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 167 s → checkpoint `proto_1227_125546` (512 tokens, 3.44 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (5 runs)` and report `RUN HISTORY (newest first, 5 runs)` with the new `#1  12-27 12:58 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.44 tok/s · proto_1227_125546 · loss masked to 11,262 ids` first and the earlier `#2`–`#5` entries after it; the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- Not exercised: `armMaskNote` / `nativeEvalArmMaskNote` on the device (used only by the
  experiment report; the emulator flow did not open Experiments; host-tested through
  `PrototypeTextTest` and `CoreProtoTest`); the rate texts on the Training tab and in experiment
  13 and custom rates other than the offered choices on the device (host-tested); the
  `CoreNative.proto*` failure fallbacks (the JNI calls succeed on the device path; the rules and
  tables are host-tested in `CoreProtoTest` and `PrototypeTextTest`, the fallbacks are not
  provoked); `f3`, `pct`, `floats`, the stream-choice rules and the offset / stream error texts
  stay Kotlin until step 4k; tapping `Install update` through the Android system installer;
  arm64; a physical phone.

### v1.49.11 Step 4i audit follow-up: JNI double reference value, single-rule core docs, full ln sweep, build 543

- Rust: `cargo test --release --locked --offline` in `appcore/` → 67 passed on Windows (68 on Unix
  hosts), 0 failed (4 tests in `protoeval.rs`, rewritten for the value/label accessors).
- Host JVM: 215 tests in 28 classes, 0 failed; `CoreEvalTest` 7 tests (4.0 s): new
  `specConstantsMatchTheCoreRules` (Kotlin `VOCAB_SIZE`, `MASK_MIN`, `VOCAB_LABEL`, `UNIFORM_NLL`
  against the core rules, exact bits of `evalReference("{}")`);
  `uniformReferenceFormatsLikeMathLogForEveryId` (the `%.3f` text of the core value equals
  `String.format("%.3f", Math.log(id))` for every id 2..256,000, `evalIdsFromLabel` every 4096
  ids); the parity tests against the replaced Kotlin rules are unchanged.
- Build 543: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 34s, EXIT=0; `grep -c '^w: '` = 0, no `warning` lines.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.17.0 (NDK 28.2.13676358): 718,560 B
  arm64-v8a (+2,312), 804,192 B x86_64 (+1,856), 67 Java exports each
  (`nativeEvalReferenceValue`, `nativeEvalReferenceLabel` replace `nativeEvalReference`). Engine
  and tokenizer unchanged.
- APK: 12,570,701 B, SHA-256 `ed36c695eb598488766a682e17f862517c25d80653c506782e5f3194f3b157ca`,
  versionCode 97 / 1.49.11, cert unchanged, packaged `libima_core.so` 718,560 / 804,192 B.
- Emulator (main AVD `ima_test`, API 37): the v1.49.11 release APK (versionCode 97) was installed with `adb install -r` over the v1.49.10 app (versionCode 96) on its data (3 history entries, checkpoint proto_1227_113436); the v1.49.11 launch check at 12:10:15 and Check now at 12:11:07 showed `Installed: v1.49.11 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.11 (latest release: v1.49.11).`; Hardware card: `Computed by the Rust core: ima_core 0.17.0 (Rust).`; the saved v1.49.10 result card shown by the v1.49.11 app carried the core rules `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 161 s → checkpoint `proto_1227_121250` (512 tokens, 3.48 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (4 runs)` and report `RUN HISTORY (newest first, 4 runs)` with the new `#1  12-27 12:15 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.48 tok/s · proto_1227_121250 · loss masked to 11,262 ids` first and the earlier `#2`–`#4` entries after it; no am_anr or am_crash entry for com.iqmax.ima, but the crash buffer held two `uiautomator` FATAL entries (PID 3542 at 12:02:40 and PID 5659 at 12:06:30) from diagnostic dumps made by hand that collided with the automation, which also lost the Settings screen of the v1.49.10 app after its first open, so the v1.49.10 app's own update flow to v1.49.11 was not captured in a UI dump this round; a retry pass was blocked because Android refuses a version downgrade (`INSTALL_FAILED_VERSION_DOWNGRADE` on `adb install -r -d` and on reinstall after `pm uninstall -k`), and the v1.49.11 reinstall over the kept data showed the 4 history entries intact; the updater's download and cached-APK branches were therefore not exercised on the device in v1.49.11 — their code is unchanged since v1.49.10, where the device run covered them.
- Not exercised: the reference fallback paths and the `CoreNative` null fallbacks on the device
  (host-tested); the value against `Math.log` bit for bit on ids other than 11262 and 256,000
  (the shown `%.3f` text is compared for all ids; a 1-ulp difference in the value is possible);
  tapping `Install update` through the Android system installer; the v1.49.10 app's update download
  and cached-APK checks this round (the automation lost the Settings screen after its first open; a
  downgrade retry was blocked with `INSTALL_FAILED_VERSION_DOWNGRADE`); arm64; a physical phone.

### v1.49.10 Mask and evaluation rules of the prototype in the Rust core, build 542

- Rust: `cargo test --release --locked --offline` in `appcore/` → 67 passed on Windows (68 on Unix
  hosts), 0 failed (4 new tests in `protoeval.rs`: mask rules and labels, parsing, org.json mask
  reads, reference choice).
- Host JVM: 214 tests in 28 classes, 0 failed; new `CoreEvalTest` 6 tests: mask rules against the
  replaced Kotlin rule, labels, `idsFromLabel` against the replaced Kotlin rule for all 65,536 BMP
  characters plus 33 fixed labels (Arabic-Indic, fullwidth, Devanagari, astral digit, NBSP / tab /
  NEL), org.json mask reads, the reference choice on 20 result shapes, and the uniform reference's
  `%.3f` text against `Math.log` on 561 ids.
- Build 542: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 1m 57s, EXIT=0; `grep -c '^w: '` = 0, no `warning` lines.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.16.0 (NDK 28.2.13676358): 716,248 B
  arm64-v8a, 802,336 B x86_64, 66 Java exports each. Engine and tokenizer unchanged.
- APK: 12,571,193 B, SHA-256 `0af31f3b4ac62858371705e2ca192b77792cd9471611015cc9b3fad2743b9aa4`,
  versionCode 96 / 1.49.10, cert unchanged, packaged `libima_core.so` 716,248 / 802,336 B.
- Emulator (main AVD `ima_test`, API 37): v1.49.9 (versionCode 95) installed with its data; with v1.49.10 published, the v1.49.9 app's launch check at 11:29:27 found v1.49.10 and auto-downloaded the APK (`Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.10 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 11:31:18 and 11:31:24 showed `Update v1.49.10 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.7 s and 2.6 s with no download: the cached-APK branch of the v1.49.9 app (`cachedApkDecision` with `{ cachedSha256(cached) }` and core `sha256File`; the first device run of `cachedApkDecision`); `adb install -r` of the v1.49.10 release APK over v1.49.9 (versionCode 96); the v1.49.10 launch check at 11:31:38 and Check now at 11:32:57: `Installed: v1.49.10 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.10 (latest release: v1.49.10).`; Hardware card: `Computed by the Rust core: ima_core 0.16.0 (Rust).`; the saved v1.49.9 result card, shown by the v1.49.10 app through the core rules: `loss masked to 11,262 of 256,000 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` (the same unseen line in the report); fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 150 s → checkpoint `proto_1227_113436` (512 tokens, 3.76 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (3 runs)` and report `RUN HISTORY (newest first, 3 runs)` with the new `#1  12-27 11:37 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.76 tok/s · proto_1227_113436 · loss masked to 11,262 ids` first and the earlier `#2` and `#3` entries after it; crash buffer 0 lines (no am_anr or am_crash entry for com.iqmax.ima).
- Not exercised: the reference fallback paths on the device (stored-only NLL without a label, a
  missing or invalid label; host-tested in `CoreEvalTest` and `PrototypeTextTest`); the
  `CoreNative` wrapper null fallbacks; the `%.3f` / `%.2f` text at an exact tie is the platform
  Formatter's (JDK 21 against older JDK / Android libcore, documented); tapping `Install update`
  through the Android system installer; arm64; a physical phone.

### v1.49.9 Cached-APK decision with a lazy hash, one size rule, dead history wrapper removed, build 541

- Rust: `cargo test --release --locked --offline` in `appcore/` → 63 passed on Windows (64 on Unix
  hosts), 0 failed (comment-only edit in `jsonfields.rs`).
- Host JVM: 208 tests in 27 classes, 0 failed; `UpdateCacheTest` 9 tests (new
  `decisionHashesOnlyWhenTheHashCanDecide` with a counting lambda: the hash is called once
  when the size matches and the release lists a digest, never for a wrong size, an empty
  cache or no digest; new `decisionFollowsTheHashOutcome`: explicit expected-hit table — null,
  empty and other hashes are misses, an uppercase digest matches, a wrong size is a miss
  without reading the hash — with the number of hash readings asserted for each case).
- Audit follow-up (test only, after the audit): `decisionFollowsTheHashOutcome` rewritten as
  the explicit expected-hit table; `./gradlew --no-daemon :app:testDebugUnitTest` → BUILD
  SUCCESSFUL in 43s, EXIT=0, 208 tests in 27 classes, 0 failed, `grep -c '^w: '` = 0, no
  `warning` lines; main sources unchanged, release APK 12,562,977 B `35cc734c…` unchanged;
  tests 27 files / 4437 lines.
- Build 541: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 32s, EXIT=0; `grep -c '^w: '` = 0, no `warning` lines.
- Libraries: `libima_core.so` rebuilt from the same `ima_core` 0.15.0 source (NDK
  28.2.13676358): 709,208 B arm64-v8a, 794,216 B x86_64, 59 Java exports each; `cmp` against
  the v1.49.8 libraries: 9 bytes differ in each (the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical)). Engine and tokenizer unchanged.
- APK: 12,562,977 B, SHA-256 `35cc734c7f4c1cb9a0515b67e6320493fa691275332ab601da4619bbbc689897`,
  versionCode 95 / 1.49.9, cert unchanged, packaged `libima_core.so` 709,208 / 794,216 B.
- Emulator (main AVD `ima_test`, API 37; v1.49.8 installed with its data, then v1.49.9): v1.49.8 (versionCode 94) installed with its data; with v1.49.9 published, the v1.49.8 app's launch check at 10:34:57 found v1.49.9 and auto-downloaded the APK (`Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.9 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 10:36:10 and 10:36:16 showed `Update v1.49.9 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.9 s and 2.3 s with no download: the cached-APK branch of the v1.49.8 app (`cachedApkNeedsHash` + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.9 release APK over v1.49.8 (versionCode 95); launch check at 10:36:29 and Check now at 10:37:46: `Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.9 (latest release: v1.49.9).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 148 s → checkpoint `proto_1227_103855` (512 tokens, 3.87 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (2 runs)` and report `RUN HISTORY (newest first, 2 runs)` with the new `#1  12-27 10:41 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.87 tok/s · proto_1227_103855 · loss masked to 11,262 ids` first and the earlier `#2  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` second (the history file grew from one entry to two through the core `historyAppend`); crash buffer 0 lines.
- Not exercised: the v1.49.9 cached-APK decision (`cachedApkDecision` in `Updates.check`) on a
  device: v1.49.9 saw only `up to date`; the two cached checks ran the v1.49.8 app's rule
  (`cachedApkNeedsHash` + `cachedApkHit`); the decision is host-tested (`UpdateCacheTest`);
  the history 12-entry cap on a device (the run added a second entry); tapping `Install
  update` through the Android system installer; a cached APK that becomes unreadable or
  has the wrong size on the device (host-tested); arm64; a physical phone.

### v1.49.8 Run-history JSON in the Rust core, build 540

- Rust: `cargo test --release --locked` in `appcore/` → 63 passed on Windows (64 on Unix hosts), 0 failed
  (new `protohistory.rs` tests: `entry_keeps_the_key_numbers_and_defaults`,
  `entry_fields_follow_org_json_coercion`, `non_finite_numbers_refuse_the_entry`,
  `append_keeps_twelve_newest_first`, `seed_needs_a_ready_result_and_uses_saved_times`; new
  `jsonfields.rs` tests: `double_reader_follows_org_json`,
  `double_string_exponents_follow_big_decimal_then_double`). The first run failed one new test
  (the test compared `entry("not json", 7)` with `entry("{}", 1000)`, two different fallback
  times); the test was corrected.
- Host JVM: 206 tests in 27 classes, 0 failed; new `CoreHistoryTest` 8 tests
  (`entryMatchesOrgJsonOnATypicalResult`, `entryMatchesOrgJsonOnEveryFieldType`,
  `doubleStringsMatchOrgJson` with 62 string forms, `hexFloatStringsAreTheDocumentedDifference`,
  `nonFiniteNumbersAreRefusedLikeOrgJson`, `appendMatchesTheOldArrayRule`,
  `seedMatchesTheOldSeedRule`, `storeHistoryGoesThroughTheCore`); `UpdateCacheTest` 7 tests (new
  `hashIsNeededOnlyWhenTheDigestCanDecide`: named codes and `cachedApkNeedsHash`);
  `UpdateVersionTest` 6 tests (new `multiDigitInputsMatchKotlinToIntOrNull`, 22 pairs incl. the
  astral digit U+1D7CF; the three rule tests keep a short JNI smoke set, the full cases stay in
  the Rust tests).
- Build 540: the first run failed the test compile (`JSONObject.keySet()` is not in the Android
  test classpath; replaced by `names()`); the second run failed
  `CoreHistoryTest.entryMatchesOrgJsonOnATypicalResult` (it compared two `JSONObject`s with
  `equals`, which is identity in org.json; now compared field by field); the third run:
  `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 45 s,
  EXIT=0; `grep -c '^w: '` = 0, no `warning` lines.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.15.0 (NDK 28.2.13676358): 709,208 B
  arm64-v8a, 794,216 B x86_64, 59 Java exports each. Engine and tokenizer unchanged.
- APK: 12,562,573 B, SHA-256 `8caf017ae1acf22e98d52c88481512225be69f0d469ab7382bc8d94038b516a4`,
  versionCode 94 / 1.49.8, cert unchanged, packaged `libima_core.so` 709,208 / 794,216 B.
- Emulator (main AVD `ima_test`, API 37; v1.49.7 installed, then v1.49.8): v1.49.7 (versionCode 93) installed; with v1.49.8 published, the v1.49.7 app's launch check at 09:36:26 found v1.49.8 and auto-downloaded the APK (`Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.8 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 09:45:22 and 09:45:27 showed `Update v1.49.8 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.4 s each with no download: the cached-APK branch of the v1.49.7 app (its inline size guard + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.8 release APK over v1.49.7 (versionCode 94); launch check at 09:45:49 and Check now at 09:46:55: `Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.8 (latest release: v1.49.8).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Custom 16 run on fresh AVD data (no token stream or vocabulary yet: from input.txt (Trelis/tiny-shakespeare) the run built vocabulary 11,262 tokens and stream auto_1227_094921.tokens with 480,812 tokens): READY in 84 s → checkpoint `proto_1227_094922` (256 tokens, EMA 14.693, next 9.364, top-1 1.6%, eval 8.602, 3.79 tok/s); Dashboard card `RUN HISTORY — newest first (1 run)` and report dialog `RUN HISTORY (newest first, 1 run)` with the same entry `#1  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` (the history entry built and appended through the core; the seed path was not reached, no saved result existed before the run); crash buffer 0 lines.
- Not exercised: tapping `Install update` through the Android system installer; a cached APK
  that becomes unreadable or has the wrong size on the device (host-tested); the v1.49.8
  cached-APK branch (`cachedApkNeedsHash` in `Updates.check`) and the history seed on a device
  (both host-tested); a history file with hand-edited non-finite or exotic string numbers on the
  device (host-tested: 62 forms); arm64; a physical phone.

### v1.49.7 Kotlin-exact version parsing, pure cached update APK rule, build 539

- Rust: `cargo test --release --locked` in `appcore/` → 56 passed, 0 failed (new `trim_matches_kotlin_string_trim`:
  NBSP, U+001C–U+001F, VT/FF, U+2000–U+200A, U+202F, U+3000, U+2028, U+205F trimmed; U+0085, U+180E
  and U+FEFF kept; new `parts_parse_like_kotlin_to_int_or_null`: Arabic-Indic, fullwidth, Devanagari
  and Kannada digits, an astral digit and a superscript two as non-numeric). One run failed the
  Kannada test on a wrong expectation (U+0CE7 is Kannada 1; 7 is U+0CED); the test was corrected.
- Host JVM: 196 tests in 26 classes, 0 failed; new `UpdateCacheTest` 6 tests
  (`sizeAndDigestMatchIsAReusableDownload`, `sizeMismatchOrOtherDigestIsAMiss`,
  `unreadableOrMissingHashIsAMissWhenTheReleaseListsADigest`, `noReleaseDigestNeedsOnlyASizeMatch`,
  `verifiedTextFollowsTheHit`, `coreHashOfACachedFileFeedsTheDecision` with a temp file hashed by
  `CoreNative.sha256File`); new `UpdateVersionTest.trimMatchesKotlinStringTrimForEveryBmpChar`
  (the core against the replaced Kotlin rule for all 65,536 BMP characters, before and after the
  numbers).
- Build 539: the first run compiled with 0 Kotlin warnings and failed the new parity test: 720
  differences over the BMP (U+0660 onwards) because Kotlin `toIntOrNull()` parses Unicode Nd digits
  and Rust `parse::<i32>()` accepted ASCII only; the core digit rule was implemented; rerun:
  `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 45 s,
  EXIT=0; `grep -c '^w: '` = 0, no `warning` lines.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.14.0 (NDK 28.2.13676358): 692,328 B
  arm64-v8a, 774,336 B x86_64, 56 Java exports each.
- APK: 12,548,397 B, SHA-256 `29fcb28de39d38614db017a8a8d77615477c544f4197ec7d54e84eab2ad50747`,
  versionCode 93 / 1.49.7, cert unchanged, packaged `libima_core.so` 692,328 / 774,336 B.
- Emulator (main AVD `ima_test`, API 37; v1.49.6 installed, then v1.49.7): v1.49.6 (versionCode 92) installed; with v1.49.7 published, the v1.49.6 app's launch check at 08:39:08 compared 1.49.7 with 1.49.6 in its core (true), auto-downloaded the APK and showed `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.7 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now at 08:41:19 showed the same ready text in 2.6 s with no download: the cached-APK branch, hash from `CoreNative.sha256File` in the core; Hardware card in v1.49.6: `ima_core 0.13.0 (Rust).`; `adb install -r` of the v1.49.7 release APK over v1.49.6 (versionCode 93), Check now at 08:43:38: `Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.7 (latest release: v1.49.7).`; Hardware card: `Computed by the Rust core: ima_core 0.14.0 (Rust).`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off; crash buffer 0 lines.
- Not exercised: a training run on v1.49.7 (the AVD data was fresh from the v1.49.6 uninstall; the
  changed code is the update and network-error path); tapping `Install update` through the Android
  system installer; a cached APK that becomes unreadable on the device (cache-miss branch,
  host-tested now); arm64; a physical phone.

### v1.49.6 update version compare, network-error text and cached APK hash in the core, build 538

- Rust: `cargo test --release --locked` in `appcore/` → 54 passed, 0 failed (4 new `netupdate` tests:
  `newer_release_wins_part_by_part`, `missing_or_non_numeric_parts_count_as_zero`,
  `prefixes_suffixes_and_spaces_are_handled`, `network_error_kinds_pick_the_text`).
- Host JVM: 189 tests in 25 classes, 0 failed; new `UpdateVersionTest` 4 tests
  (`newerReleaseWinsPartByPart`, `missingOrNonNumericPartsCountAsZero`,
  `prefixesSuffixesAndSpacesAreHandled` through `CoreNative.versionNewer`;
  `networkErrorKindsThroughTheCore` for kinds 1, 2, 3 and another kind through
  `CoreNative.netError`); `NetErrorTest` 2 tests unchanged, now through the core.
- Build 538: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 31s, EXIT=0; `grep -c '^w: '` = 0, no `warning` lines.
- Libraries: `libima_core.so` rebuilt from `ima_core` 0.13.0 (NDK 28.2.13676358): 692,168 B
  arm64-v8a, 774,640 B x86_64, 56 Java exports each.
- APK: 12,545,861 B, SHA-256 `76c41e1ace489bd4ec5599259ff6a4a1c8e5af30195cb1b2c098220417fee408`,
  versionCode 92 / 1.49.6, cert unchanged, packaged `libima_core.so` 692,168 / 774,640 B.
- Release APK over v1.49.5 data (main AVD `ima_test`, versionCode 92 / 1.49.6): versionCode 92 / 1.49.6; fresh Custom 1 chunk → READY 20 s → `proto_1227_074544` (16 tokens, 3.08 tok/s, 6,640 ms/chunk, EMA 13.866; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); System checks card `Computed by the Rust core: ima_core 0.13.0 (Rust).`; Settings → Check now before the release was published: `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.6 (latest release: v1.49.5).` / `Last check: 2026-12-27 07:47:58`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off, reset to Quick/fresh; crash buffer 0 lines.
- Release APK after `adb install -r` over v1.49.5 (versionCode 92): Check now → `Up to date: v1.49.6 (latest release: v1.49.6).`; reset to Quick/fresh; crash buffer 0 lines.
- Update flow on the device was run by the v1.49.5 app (installed fresh after an uninstall, because the platform refuses a release-APK downgrade): 07:56:53 `Update v1.49.6 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now again 07:56:58 same text in 2.4 s, no download (cached APK). That run used the v1.49.5 Kotlin `isNewer` / `sha256Hex`, not the core.
- Not exercised: the v1.49.6 `cachedSha256` path on the device (the v1.49.6 app saw only equal and older releases) and the newer-release (true) branch of the core compare on the device (both covered on the host: the compare through `UpdateVersionTest`, `cachedSha256` by no test yet); a cached APK that becomes unreadable on the device (cache-miss branch; no host test either); the exact Kotlin `trim()` set (audit note: the core trim predicate differs from Kotlin `trim()` for NBSP, U+001C–U+001F and U+0085; fix planned for v1.49.7); tapping `Install update` through the Android system installer; arm64; a physical phone.

### v1.49.5 unreadable-stream helpers, no-readable-stream stop, build 537

- Host JVM: 185 tests in 24 classes, 0 failed; `PrototypeTextTest` 64 tests (new
  `savedStreamIndexTakesTheRecordedStream`: recorded SHA-256 wins, same bytes under another name,
  recorded name with no hash, readable same name with other bytes → −1, name-only sidecar, length
  mismatch; new `skippedUnreadableListsNewerUnreadableFittingStreams`: fitting unreadable streams
  before the chosen one, none chosen, too short not listed, length mismatch, note text). The first
  build run failed `savedStreamIndexTakesTheRecordedStream` on one wrong expectation; the test data
  was corrected, the source was not changed.
- Build 537: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` (rerun) → BUILD
  SUCCESSFUL in 59 s, EXIT=0; `grep -c '^w: '` = 0, no `warning` lines. Debug build
  (`assembleDebug`): BUILD SUCCESSFUL in 34 s, 0 warnings; `application-debuggable`.
- Rust unchanged: 50 passed on Windows (51 on Unix hosts); `ima_core` 0.12.0.
- APK: 12,542,417 B, SHA-256 `e0cdd57b16d402474632444e64a03f12dadad292e71644fc127906a39ea51898`,
  versionCode 91 / 1.49.5, cert unchanged, packaged `libima_core.so` 688,008 / 770,216 B.
- Debug build (`ima_test2`, API 37, `run-as`, versionCode 91 / 1.49.5): versionCode 91 / 1.49.5 `install -r` over the debug v1.49.4 build's data; all three `files/tokenized` streams chmod 000 and `files/imported/tiny.txt` moved out, fresh Custom 1 → ERROR `The token stream auto_1227_062141.tokens cannot be read (no read permission, or the file or document is missing). …` (newest stream), no new checkpoint; readable 2-token `zz_short.tokens` plus the three unreadable 163-token streams and no raw file, fresh Custom 2 → ERROR `The token stream zz_short.tokens has only 2 tokens left from token 0; the 2-chunk budget needs at least 18 tokens. Pick another token stream or checkpoint, or use a larger dataset. Skipped unreadable streams: auto_1227_062141.tokens, zz_check_1494.tokens, auto_1227_050340.tokens.`; streams restored to 644, `zz_short.tokens` removed, raw file back → fresh Custom 1 READY 23 s, `proto_1227_065957`, card `token stream auto_1227_062141.tokens · 163 tokens` (no skipped note); reset Quick/fresh; crash buffer 0 lines.
- Release APK (main AVD `ima_test`, versionCode 91 / 1.49.5, installed over v1.49.4 data): versionCode 91 / 1.49.5; Custom 1 chunk, Continue from `proto_1227_063715` (304 tokens) → READY 25 s → `proto_1227_071208` (320 tokens, starts at token 304, 2.08 tok/s, 9,982 ms/chunk, EMA 15.324); card `✓ data: token stream input.txt_74793.tokens · 480,812 tokens` (no skipped note); reset to Quick/fresh; crash buffer 0 lines (one System UI ANR "Close app" on cold boot).
- Not exercised: a SAF/microSD stream that becomes unreadable while the tree permission still
  checks as valid, arm64, a physical phone.

### v1.49.4 fresh-run fallback past an unreadable token stream, build 536

- Host JVM: 183 tests in 24 classes, 0 failed; `PrototypeTextTest` 62 tests (new
  `pickReadableStreamSkipsUnreadableStreams`: readable and fitting chosen; unreadable fitting skipped;
  unreadable and too-short skipped; all unreadable → −1; readable but too short → −1; exact fit;
  length mismatch and empty → −1). The first build run failed this test on one wrong expectation (a
  list whose first entry fit was expected to give −1); the test data was corrected, the source was
  not changed.
- Build 536: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` (rerun) → BUILD
  SUCCESSFUL in 57 s, EXIT=0; `grep -c '^w: '` = 0, no `warning` lines. Debug build
  (`assembleDebug`): BUILD SUCCESSFUL in 34 s, 0 warnings; `application-debuggable`.
- Rust unchanged: `cargo test --release --offline --locked` → 50 passed on Windows (51 on Unix
  hosts); `ima_core` 0.12.0.
- APK: 12,541,153 B, SHA-256 `a0fc51d3511096721a4f057a453a278eeefc9d5363eb26574c8b1c00ab822d64`,
  versionCode 90 / 1.49.4, cert unchanged, packaged `libima_core.so` 688,008 / 770,216 B.
- Debug build (`ima_test2`, API 37, `run-as`, versionCode 90 / 1.49.4, `install -r` over the earlier debug build's data): `files/tokenized` held `auto_1227_050340.tokens` (652 B, 163 tokens) and a newer copy `zz_check_1494.tokens` made unreadable (`chmod 000`). Fresh Custom 1 chunk: READY in 20 s using the older readable `auto_1227_050340.tokens` (163 tokens, internal; 3.18 tok/s, 6,175 ms/chunk, EMA 10.312, next-token 6.701; vocabulary 357 reused; checkpoint `proto_1227_062037`), card data line `token stream auto_1227_050340.tokens · 163 tokens · skipped unreadable: zz_check_1494.tokens`. Both streams `chmod 000`: fresh run tokenized the raw `tiny.txt` into `auto_1227_062141.tokens` (163 tokens) → READY in 24 s (3.49 tok/s, 6,192 ms/chunk, EMA 10.312, next-token 6.701; checkpoint `proto_1227_062142`), data line `token stream auto_1227_062141.tokens · 163 tokens · skipped unreadable: zz_check_1494.tokens, auto_1227_050340.tokens`. Continued run with the recorded stream `auto_1227_062141.tokens` `chmod 000` while two readable streams fit: Continue → ERROR `Last automatic run failed: The token stream auto_1227_062141.tokens cannot be read (no read permission, or the file or document is missing). The run cannot train on it: restore read access, tokenize the file again, or pick another stream.` (it did not switch to another stream). `chmod 644` → Continue READY in 26 s → `proto_1227_062728` (`continued from proto_1227_062142 (16 tokens trained before this run)`, `starts at token 16`, 3.44 tok/s, 5,563 ms/chunk, EMA 10.475, next-token 6.177), data line without a skipped note. 0 crash lines.
- Release APK (main AVD `ima_test`, versionCode 90 / 1.49.4, installed over v1.49.3 data): Custom 1 chunk, Continue from `proto_1227_060325` (288 tokens trained) → READY in 27 s → `proto_1227_063715` (304 tokens, `starts at token 288`, 2.75 tok/s, 7,321 ms/chunk, EMA 15.104, next-token 9.235; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok), data line without a skipped note; spinners reset to Quick / fresh weights; crash buffer 0 lines (cold boot on the slow AVD showed a System UI ANR dialog, dismissed with "Close app").
- Not exercised: a SAF/microSD stream that becomes unreadable while the tree permission still
  checks as valid, arm64, a physical phone.

### v1.49.3 remove the dead null branches after the unreadable-stream check, build 535

- Host JVM: 182 tests in 24 classes, 0 failed (`PrototypeTextTest` 61); no test change.
- Build 535: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 24s, EXIT=0; `grep -c '^w: '` on the log = 0 and no `warning` lines (build 534
  had one: `Auto.kt:192:13 Condition is always 'true'`, a dead always-true null check left after the
  v1.49.2 throw; the earlier check only matched `warning:` lines).
- Rust unchanged (`cargo test --release --offline --locked`: 50 passed on Windows, 51 on Unix
  hosts); `ima_core` 0.12.0.
- APK: 12,539,357 B, SHA-256 `a5ad06238567210e3cd9b4d5eb36f878e39fdd07d0423a93c8bea8ef084c1348`,
  versionCode 89 / 1.49.3, cert unchanged, packaged `libima_core.so` 688,008 / 770,216 B.
- Release APK (main AVD `ima_test`, installed over v1.49.2 data): installed over v1.49.2 data (versionCode 89 / 1.49.3); Custom 1 chunk, Continue from `proto_1227_054155` (272 tokens trained) → READY in 23 s → `proto_1227_060325` (288 tokens, `starts at token 272`, 3.12 tok/s, 6,494 ms/chunk, EMA 14.311, next-token 8.460; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); spinners reset to Quick / fresh weights; crash buffer: 0 lines (cold boot on the slow AVD showed System UI and Pixel Launcher ANR dialogs, dismissed with "Close app").
- Not exercised: arm64, a physical phone.

### v1.49.2 unreadable stream error and stream-sidecar edge cases, build 534

- Host JVM: 182 tests in 24 classes, 0 failed; `PrototypeTextTest` 61 tests (new
  `unreadableStreamErrorNamesTheStream`: message names the stream, blank name → `The selected token
  stream`, spaces trimmed).
- Build 534: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 11s, 182 tests. Debug build (`assembleDebug`): BUILD SUCCESSFUL in 46 s
  (rebuilt in 2m after the change); `application-debuggable`. Both logs had one Kotlin compiler
  warning, `Auto.kt:192:13 Condition is always 'true'`, missed by the warning check at the time
  (it only matched `warning:` lines, not Kotlin's `w: ` lines); fixed in v1.49.3.
- Rust unchanged: `cargo test --release --offline --locked` in `appcore/` → 50 passed on
  Windows (51 on Unix hosts).
- APK: 12,539,301 B, SHA-256 `f85bf5b7dff04e98c6233140e678269f06da2d35c775d4769c479097e3d2a698`,
  versionCode 88 / 1.49.2, cert unchanged, packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator debug build (`ima_test2`, API 37, installed after `adb uninstall`; `tiny.txt` 401 B
  copied to `files/imported` with `run-as`): fresh Custom 1-chunk run → READY in 20 s: vocabulary
  357 tokens (`target 256,000 not reached: corpus exhausted`), stream `auto_1227_050340.tokens`
  (163 tokens, internal), `loss masked to 357 of 256,000 ids`, checkpoint `proto_1227_050341`,
  `stream.json` `{"bytes":652,"name":"auto_1227_050340.tokens","sha256":"1ed1021fab05…","tokens":163,"version":1}`;
  Checkpoints card `stream: auto_1227_050340.tokens · 1ed1021fab05… · 163 tokens`, Continue hint
  with `, or is not the stream the checkpoint trained on,`. Corrupted `stream.json` → card
  `stream: not recorded`, hint without the clause, Continue READY in 25 s (`starts at token 16`)
  → `proto_1227_050704` with a valid sidecar. Oversized `stream.json` (valid JSON padded to
  4,348 bytes) → `stream: not recorded`, Continue READY in 19 s → `proto_1227_050953`. Stream
  `chmod 000` (checkpoint `proto_1227_050953`): card still shows the recorded stream (sidecar
  readable); the pre-fix flow accepted the unknown identity (no different-stream refusal) and
  ended `ERROR — Last automatic run failed: open failed: EACCES (Permission denied)`, leaving the
  empty directory `proto_1227_051154` (INCOMPLETE card); `chmod 644` → Continue READY in 26 s
  (`starts at token 48`) → `proto_1227_051258`. Rebuilt debug APK (88 / 1.49.2, `install -r`)
  with `chmod 000` again: `ERROR — Last automatic run failed: The token stream
  auto_1227_050340.tokens cannot be read (no read permission, or the file or document is missing).
  The run cannot train on it: restore read access, tokenize the file again, or pick another
  stream.`, no new checkpoint directory; `chmod 644` → Continue READY in 19 s (`starts at token
  64`) → `proto_1227_052003`, its card shows the stream. 0 crash lines.
- Release APK (main AVD `ima_test`, installed over v1.49.1 data; versionCode 88 / 1.49.2): Custom 1 chunk, Continue from `proto_1227_040716` (256 tokens trained) → READY in 26 s → `proto_1227_054155` (272 tokens, `starts at token 256`, 2.86 tok/s, 7,512 ms/chunk, EMA 14.936, next-token 8.721; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); spinners reset to Quick / fresh weights; crash buffer: 1 `uiautomator` FATAL (`UiAutomationService already registered`, overlapping dumps while a System UI ANR dialog was up on the slow AVD), no app crash lines.
- Not exercised: the unreadable-stream error on the release APK (needs a permission change in
  private app storage), a SAF/microSD stream that becomes unreadable, a Custom run with
  `Train more`, arm64, a physical phone.

### v1.49.1 audit follow-up, build 533

- Host JVM: 181 tests in 24 classes, 0 failed; `PrototypeTextTest` 60 tests (key test renamed
  `budgetPrefKeysAreStableAndUnknownKeysGiveMinusOne`, mapping asserts −1 for `null`, `""`,
  `"Standard"`, `"custom "`; `customFieldAfterEditClampsAndKeepsLastValidOnNonNumbers` adds
  `+99999999999999999999` → 4,096, `+16` → 16 and `١٢٣` → 123).
- Build 533: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 42s, 0 warnings, 181 tests.
- Rust unchanged: `cargo test --release --offline --locked` in `appcore/` → 50 passed on
  Windows (51 on Unix hosts).
- APK: 12,539,069 B, SHA-256 `d8b2e47cdd76cf0ce6dd8d997022a59aee6b72d25ed55c5a935c08203dd55fb1`,
  versionCode 87 / 1.49.1, cert unchanged, packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.49.1 over v1.49.0 data; crash buffer cleared): install Success, versionCode
  87 / 1.49.1. Quick after upgrade (`Train more (continue, 32 chunks)`); Custom → field `16`,
  `Train more (continue, 16 chunks)`; typed `99999` → info `Custom: 4096 chunks × 16 tokens
  (65,536 tokens) · learning rate ×0.5`, button `Train more (continue, 4,096 chunks)`; Enter
  key on the field (`keyevent 66`) → field `4096` (editor-action path verified); during the
  next step the emulator's System UI stopped responding under host load (ANR dialog, not the
  app), the emulator was rebooted and the state was intact (Custom, field `4096`); typed `0`
  + focus loss → field `1`, `Train more (continue, 1 chunk)`; typed `16` + focus loss → field
  `16`, `Train more (continue, 16 chunks)`; tab switch and restart kept Custom, field `16`;
  Quick again → `Train more (continue, 32 chunks)`; 0 app crash lines (one system Bluetooth
  abort during boot and one `uiautomator` dump command exception from an overlapping dump).
- Updater: stored check 04:44:12 `latest release: v1.49.0`; attempt 0 (04:47:21) still
  v1.49.0 (publish lag); attempt 1 (04:47:47) `Up to date: v1.49.1 (latest release: v1.49.1). /
  Last check: 2026-12-27 04:47:47`.
- Not exercised: reading the prefs keys from the device file (private app storage; host tests
  cover the key mapping and fallback), a custom `Train more` run, arm64, a physical phone.
- No new benchmark: helper and refresh-key changes only.

### v1.49.0 Dashboard budget polish, build 532

- Host JVM: 181 tests in 24 classes, 0 failed; `PrototypeTextTest` 60 tests (3 new:
  `budgetPrefKeysAreStableAndUnknownKeysGiveQuick` (renamed `…GiveMinusOne` in v1.49.1), `customFieldAfterEditClampsAndKeepsLastValidOnNonNumbers`
  with `Long.MAX_VALUE`, one above it, a long digit string and a negative overflow,
  `trainMoreLabelNamesTheBudgetChunks`).
- Build 532: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 8m 13s, 0 warnings, 181 tests. The first run of this build failed the new overflow assert
  (`9223372036854775808` gave the last valid count instead of 4,096); the helper was corrected to
  clamp a digit string above `Long.MAX_VALUE`. The passing run stalled about six minutes in
  `CoreHashTest` on a 32 MB temp-file write while the host had about 150 MB free memory with the
  emulator open; the write completed after the emulator was stopped.
- Rust: unchanged; `cargo test --release --offline --locked` in `appcore/` → 50 passed on Windows (51 on Unix hosts); no new parity probe or benchmark (no core change).
- APK: 12,539,125 B, SHA-256 `9a5cf6f193fddeb9bee0fa5bf3030f8c3599a078ad8448b06ba7211f19e7ae95`, versionName 1.49.0, versionCode 86, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.49.0 over v1.48.0 data; crash buffer cleared): install Success, versionCode 86 / 1.49.0; `proto_budget` held Custom (index 3) from v1.48.0 and the saved Custom count was 9. After the upgrade the Dashboard showed `Custom budget (set chunks below)`, field `9`, `Custom: 9 chunks × 16 tokens (144 tokens)`, `Train more (continue, 9 chunks)` (old int index read; button label follows the budget). Quick → `Train more (continue, 32 chunks)` (Custom row hidden); Custom again → the key is written. Typing `99999`: field text `99999`, info `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, button `Train more (continue, 4,096 chunks)`; after focus moved to the manual-check prompt field the field text became `4096`. Clearing the field left it empty with info and button at 4,096; after focus loss the field became `4096`. Typing `0`: info `Custom: 1 chunks × 16 tokens (16 tokens)`, button `Train more (continue, 1 chunk)`; after focus loss the field became `1`. Typing `16`: info `Custom: 16 chunks × 16 tokens (256 tokens)`, button `Train more (continue, 16 chunks)`; after focus loss the field stayed `16`. Tab switch (Dashboard → Training → Dashboard) and app restart both kept Custom, field `16`, button `Train more (continue, 16 chunks)`. A fresh Custom 16 run on the new build: RUNNING at 3 s → READY at 82 s: `budget: 16 chunks`, `start: fresh weights (same deterministic start every run)`, `data: input.txt_74793.tokens`, `vocabulary: 11,262 tokens (reused existing)`, `token stream: input.txt_74793.tokens (480,812 tokens, microSD)`, `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.83 tok/s · 4248 ms/chunk · loss masked to 11,262 of 256,000 ids`, EMA 14.693, next 9.364, top-1 1.6%, unseen NLL 8.602 (12.41 bits/token; same values as the v1.47.2 run on the same stream content), checkpoint `proto_1227_040716`, 7/7 checks ✓, history `#1  12-27 04:08 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 3.83 tok/s · proto_1227_040716 · loss masked to 11,262 ids`; the card showed `Train more (continue, 16 chunks)`. Spinner reset to Quick: `Train more (continue, 32 chunks)`, Custom row hidden; 0 crash lines.
- Updater: before publish the stored auto check (04:06:20, made when the app opened on v1.49.0) read `Up to date: v1.49.0 (latest release: v1.48.0).`; after publish `Check now` attempt 0 (04:12:07) read `Up to date: v1.49.0 (latest release: v1.49.0). / Last check: 2026-12-27 04:12:07`; 0 crash lines.
- Not exercised on the emulator: the editor-action path of `normalizeCustomEdit` (the digits-only
  field has no IME action), reading `proto_budget_key` from the device prefs file (app storage is
  private on the release build; host tests cover the mapping), a custom `Train more` run, an arm64
  device, a physical phone.
- No new benchmark: one settings key, one clamp helper and one label.

### v1.48.0 Checkpoint-aware stream choice and raw fallback, build 531

- Host JVM: 178 tests in 24 classes, 0 failed; `PrototypeTextTest` 57 tests (the `pickStream`
  none-fits asserts now expect −1; new `continuedRunPrefersTheCheckpointStream` covers
  `isCheckpointStream`: SHA match under another name, different SHA and name, name-only record,
  empty record).
- Build 531: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 9m 41s, 0 warnings, 178 tests.
- Rust: unchanged; `cargo test --release --offline --locked` in `appcore/` → 50 passed on Windows (51 on Unix hosts); no new parity probe or benchmark (no core change).
- APK: 12,536,585 B, SHA-256 `095c916f8aef2dc397585d709ab32f5abe33acff010766aaedb08e889c80f906`, versionName 1.48.0, versionCode 85, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.48.0 over v1.47.2 data; crash buffer cleared): install Success, versionCode 85 / 1.48.0; Training `Tokenize raw file…` → `[internal] input.txt (1.1 MB)` made the new newest stream `[microSD] input.txt_74793.tokens` (1.8 MB, ~480,812 tokens) in 3 s; Dashboard budget spinner at Quick → `Custom budget (set chunks below)` (field `16`, `Custom: 16 chunks × 16 tokens (256 tokens)`); start spinner → `Start: continue from a checkpoint`; checkpoint spinner `Latest valid: proto_1227_023218`, hint `Continue (latest valid checkpoint): load proto_1227_023218 (256 tokens trained) first, then tra…`; `Start` → RUNNING at 3 s → READY at 84 s: `start: continued from proto_1227_023218 (256 tokens trained before this run)`, `data: input.txt_74793.tokens`, `vocabulary: 11,262 tokens (reused existing)`, `token stream: input.txt_74793.tokens (480,812 tokens, microSD)`, `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.82 tok/s · 4261 ms/chunk · starts at token 256 · loss masked to 11,262 of 256,000 ids`, `loss: EMA 15.062 · next-token 8.964 · MTP 7.085`, top-1 5.1%, `unseen: NLL 8.758 (12.64 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_030145`, 7/7 checks ✓ (`data: token stream input.txt_74793.tokens · 480,812 tokens`, `vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`), `vs previous run (16 chunks): next-token loss −0.399 · loss EMA +0.369 · top-1 accuracy +3.5% · unseen NLL +0.156 · speed +1.20 tok/s`; history `#1  12-27 03:03 · 16 chunks · from proto_1227_023218 (256 tokens before) / 256 tokens · EMA 15.062 · next 8.964 · top-1 5.1% · eval 8.758 / 3.82 tok/s · proto_1227_030145 · loss masked to 11,262 ids` once (#2 is the 03:05 fresh run). The checkpoint recorded `input.txt_32010.tokens` (SHA-256 69afe6f2…); the newer `input.txt_74793.tokens` holds the same Trelis content with the same SHA-256, so `isCheckpointStream` matched it by SHA-256 (newest first) over the older same-name stream, and the recorded position 256 stayed valid. Next, the three large microSD streams (`input.txt_32010.tokens`, `input.txt_74793.tokens`, `test.csv_9331.tokens`) were moved to a backup folder on the same card, leaving `ima_probe.txt_57363.tokens` (86 tokens) and two `probe_short.txt_*.tokens` (81 tokens); a fresh Custom 16 run found no microSD stream that fits and chose the older fitting internal stream `test.csv_95402.tokens (52,347 tokens, internal)` → RUNNING at 2 s → READY at 80 s: `start: fresh weights (same deterministic start every run)`, `data: test.csv_95402.tokens`, `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.70 tok/s · 4385 ms/chunk`, `loss: EMA 15.100 · next-token 9.159 · MTP 6.864`, top-1 3.9%, unseen NLL 8.867, checkpoint `proto_1227_030417`, 7/7 checks ✓, history `#1  12-27 03:05 · 16 chunks · fresh weights / 256 tokens · EMA 15.100 · next 9.159 · top-1 3.9% · eval 8.867 / 3.70 tok/s · proto_1227_030417 · loss masked to 11,262 ids`; streams restored after the run; spinner set back to Quick; 0 crash lines.
- Fresh AVD (`ima_test2`, API 37, x86_64, first install, one 401-byte raw file `tiny.txt` pushed
  to the app raw folder): install Success, versionCode 85 / 1.48.0; notification permission dialog allowed; budget `Custom budget (set chunks below)` (field `1024` → `16`, `Custom: 16 chunks × 16 tokens (256 tokens)`). First run: no vocabulary, the raw folder holds only `tiny.txt` (401 B) → `ERROR` at 8 s: `Last automatic run failed: The token stream auto_1227_032551.tokens has only 163 tokens left from token 0; the 16-chunk budget needs at least 242 tokens. Pick another token stream or checkpoint, or use a larger dataset.` (vocabulary built from the raw file, raw tokenized to `auto_1227_032551.tokens`, then the short-stream check refused). Second run (vocabulary exists; that 163-token stream is the only stream and does not fit 242 tokens): `ERROR` at 4 s naming the NEW stream `auto_1227_032707.tokens` (`has only 163 tokens left from token 0; the 16-chunk budget needs at least 242 tokens`) — no stream fit, so `findTokenStream` returned null (pickStream −1), the run fell back to raw `tiny.txt` and tokenized it again (second `auto_…tokens` stream; storage shows `tokenized 1.3 KB` for the two 163-token streams); 0 crash lines.
- Updater: the stored check from the v1.47.2 session (02:39:51) was `Up to date: v1.47.2 (latest release: v1.47.2).`; after publish, the first check on the rebooted emulator (03:32:46, Settings opened) read `Up to date: v1.48.0 (latest release: v1.48.0). / Last check: 2026-12-27 03:32:46`; `Check now` attempt 0 (03:33:44) read `Up to date: v1.48.0 (latest release: v1.48.0). / Last check: 2026-12-27 03:33:44`; 0 crash lines.
- Not exercised on the emulator: the name-only fallback of `isCheckpointStream`, the "no fitting
  stream and no raw file exists" reuse-newest sub-branch, an arm64 device, a physical phone.
- No new benchmark: stream lookup and one fallback branch.

### v1.47.2 Stream-choice and helper polish, build 530

- Host JVM: 177 tests in 24 classes, 0 failed; `PrototypeTextTest` 56 tests (two new asserts in
  `automaticStreamChoiceSkipsTooShortNewestStreams`: `minStreamTokens(Int.MIN_VALUE, 16)` = 2 and
  `minStreamTokens(Int.MAX_VALUE, 16)` = 34,359,738,338, pinning the Long math).
- Build 530: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 3m 15s, 0 warnings, 177 tests.
- Rust: unchanged; 50 passed on Windows (51 on Unix hosts); `ima_core` 0.12.0, 54 JNI exports,
  libraries 688,008 / 770,216 B unchanged.
- APK: 12,535,385 B, SHA-256 `284dbeace85ad69cee3c3ac099f8e30d9e11d9975b6790489d893677a939e779`, versionName 1.47.2, versionCode 84, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.47.2 over v1.47.1 data; crash buffer cleared): install Success, versionCode 84 / 1.47.2; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made a new newest stream `[microSD] probe_short.txt_56952.tokens (324 B · ~81 tokens)` (2 s); Dashboard spinner at Quick, picked `Custom budget (set chunks below)` (field `16`), info `Custom: 16 chunks × 16 tokens (256 tokens)` (no rate note, ×1.0), `Start` (fresh weights) → RUNNING at 8 s → READY at 127 s: `budget: 16 chunks`, `data: input.txt_32010.tokens`, `token stream: input.txt_32010.tokens (480,812 tokens, microSD)` (the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 2.62 tok/s · 6324 ms/chunk · loss masked to 11,262 of 256,000 ids` (no `learning rate ×0.5` note), `loss: EMA 14.693 · next-token 9.364 · MTP 6.749` (same values as the v1.47.1 run: deterministic), top-1 1.6%, `unseen: NLL 8.602 (12.41 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_023218`, 7/7 checks ✓ (`training: 16 / 16 chunks`), `vs previous run (16 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.86 tok/s`; history `#1  12-27 02:34 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 2.62 tok/s · proto_1227_023218 · loss masked to 11,262 ids` (count once; #2 is the 02:10 16-chunk run); report dialog `Automatic prototype report` 6,068-char body, 103 lines (`app: 1.47.2 (versionCode 84) · package com.iqmax.ima`, `budget: 16 chunks`, no rate line, training line without rate note); spinner set back to Quick; 0 crash lines.
- Updater: before publish the stored check (02:37:18) read `Up to date: v1.47.2 (latest release: v1.47.1).`; after publish attempt 0 (02:39:25) still `latest release: v1.47.1` (publish lag), attempt 1 (02:39:51) `Up to date: v1.47.2 (latest release: v1.47.2). / Last check: 2026-12-27 02:39:51`; 0 crash lines.
- Not exercised on the emulator: the microSD-first tie rule (needs two streams with the same
  modification time), a continued run, an arm64 device, a physical phone.
- No new benchmark: one comparator change and one Long product.

### v1.47.1 Automatic stream choice + v1.47.0 doc corrections, build 529

- Host JVM: 177 tests in 24 classes, 0 failed; `PrototypeTextTest` 56 tests (new
  `automaticStreamChoiceSkipsTooShortNewestStreams`: `minStreamTokens` 2 at 1 chunk and at 0,
  242 at 16, 498 at 32, 2,034 at 128, 2,162 at 136, 65,522 at 4,096 chunks; `pickStream` newest
  fits → 0, newest too short → 1, 2,033 vs 2,034 → 2, exact fit → 0, none fits → 0 (newest), the
  emulator 86-token probe stream vs 16 chunks → 0 alone and → 1 next to 480,812 tokens, empty
  list → −1; the custom budget test pins `autoBudgetName(32)` = `Quick` and
  `autoBudgetName(128)` = `Standard`).
- Focused `./gradlew --no-daemon :app:testDebugUnitTest --tests "com.iqmax.ima.PrototypeTextTest"`
  → BUILD SUCCESSFUL in 2m 17s.
- Build 529: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 3m 23s, 0 warnings, 177 tests.
- Rust: unchanged; 50 passed on Windows (51 on Unix hosts); `ima_core` 0.12.0, 54 JNI exports,
  libraries 688,008 / 770,216 B unchanged.
- APK: 12,534,665 B, SHA-256 `1e1a395ebecf5e64a9a945286948b8486fe44e4eccfd43ab913a9cfa28942e2c`, versionName 1.47.1, versionCode 83, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.47.1 over v1.47.0 data; crash buffer cleared): install Success, versionCode 83 / 1.47.1; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made a new newest stream `[microSD] probe_short.txt_87556.tokens (324 B · ~81 tokens)` (3 s); Dashboard spinner at Quick, picked `Custom budget (set chunks below)` (field `1`), typed `16` → info `Custom: 16 chunks × 16 tokens (256 tokens)` (no rate note, ×1.0), `Start` (fresh weights) → RUNNING at 8 s → READY at 93 s: `budget: 16 chunks`, `data: input.txt_32010.tokens`, `token stream: input.txt_32010.tokens (480,812 tokens, microSD)` (the newer 81-token stream was skipped; before v1.47.1 it was refused), `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.48 tok/s · 4684 ms/chunk · loss masked to 11,262 of 256,000 ids` (no `learning rate ×0.5` note), `loss: EMA 14.693 · next-token 9.364 · MTP 6.749`, top-1 1.6%, `unseen: NLL 8.602 (12.41 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_020929`, 7/7 checks ✓ (`training: 16 / 16 chunks`), `vs previous run (136 chunks): next-token loss +0.463 · loss EMA −0.316 · top-1 accuracy −4.5% · unseen NLL −0.224 · speed +0.75 tok/s`; history `#1  12-27 02:10 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 3.48 tok/s · proto_1227_020929 · loss masked to 11,262 ids` (count once; #2 is the 136-chunk run); report dialog `Automatic prototype report` 6,049-char body, 103 lines (`app: 1.47.1 (versionCode 83) · package com.iqmax.ima`, `budget: 16 chunks`, no rate line, training line without rate note); spinner set back to Quick; 0 crash lines.
- Updater: before publish the stored check (02:14:11) and one `Check now` tap (02:14:11) read `Up to date: v1.47.1 (latest release: v1.47.0).`; after publish attempt 0 (02:17:23) `Up to date: v1.47.1 (latest release: v1.47.1). / Last check: 2026-12-27 02:17:23`; 0 crash lines.
- Not exercised: custom `Train more`, a custom count equal to a preset on the emulator, the
  system share sheet target choice, an arm64 device, a physical phone.
- No new benchmark: one sort of a few file candidates before a run.

### v1.47.0 Custom Automatic prototype budget, build 528

- Host JVM: 176 tests in 24 classes, 0 failed; `PrototypeTextTest` 55 tests (new
  `customBudgetLimitsLabelAndRateRule`: limits 1..4,096 and default 1,024; `clampCustomChunks` for
  0, −500, `Int.MIN_VALUE`, 24, 4,097 and `Int.MAX_VALUE`; `autoLearnScale` 1.0 at 1, 24 and 127
  chunks and 0.5 at 128 and 4,096; `autoCustomLabel` at 24, 127, 128, 1024, clamped 4096 and
  clamped 1; `autoBudgetName` empty and `autoBudget` null for custom counts). The
  `formatHistoryPrintsThreeLinesPerRun` expectation for the unnamed 64-chunk run changed from
  `64 chunks 64 chunks` to `64 chunks`.
- First v1.47.0 build failed `customBudgetLimitsLabelAndRateRule` (`expected:<Custom: 1[,]024 chunks…>`
  but was `1[]024`): `autoBudgetLabel` does not group the chunk count, only the token total. The
  test and the KDoc were corrected to `1024 chunks`; the focused
  `./gradlew --no-daemon :app:testDebugUnitTest --tests "com.iqmax.ima.PrototypeTextTest"` run passed
  (BUILD SUCCESSFUL in 1m 24s) and the full build was repeated.
- Build 528: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 2m 42s, 0 warnings, 176 tests.
- Rust: unchanged; 50 passed on Windows (51 on Unix hosts); `ima_core` 0.12.0, 54 JNI exports,
  libraries 688,008 / 770,216 B unchanged.
- APK: 12,532,897 B, SHA-256 `4fddccd9cc3938a9ba2bb80736611a129f7285d06fad68076ebab5c05a09bcb3`, versionName 1.47.0, versionCode 82, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.47.0 over v1.46.1 data; crash buffer cleared): install Success; versionCode 82 / 1.47.0; Dashboard starts with Quick and no Custom row; dropdown lists Quick/Standard/Long/`Custom budget (set chunks below)`; Custom showed field `1024` and `Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5`; typed 128 → `… (2,048 tokens) · learning rate ×0.5`, 0 → field 0 and line `Custom: 1 chunks × 16 tokens (16 tokens)`, 5000 → field 5000 and line `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, 24 → `Custom: 24 chunks × 16 tokens (384 tokens)` (no note); Settings → Dashboard kept Custom, field `24` and line; Quick hid the row, Custom showed it again; Custom 136: first Start refused on the 86-token probe stream (`The token stream ima_probe.txt_57363.tokens has only 86 tokens left from token 0; the 136-chunk budget needs at least 2,162 tokens. …`), then Training `Tokenize raw file…` → `[microSD] input.txt_32010.tokens` (1.8 MB, ~480,812 tokens) and Start → READY in 805 s: `budget: 136 chunks`, `start: fresh weights (same deterministic start every run)`, `training: 136 chunks · 2,117 tokens of max 2,176 (chunks stop at EOS) · 2.73 tok/s · 5714 ms/chunk · loss masked to 11,262 of 256,000 ids · learning rate ×0.5`, `loss: EMA 15.009 · next-token 8.901 · MTP 6.704`, top-1 6.0%, `unseen: NLL 8.826 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_004128`, 7/7 checks ✓ (`training: 136 / 136 chunks`), history `#1  12-27 00:54 · 136 chunks · fresh weights / 2,117 tokens · EMA 15.009 · next 8.901 · top-1 6.0% · eval 8.826 / 2.73 tok/s · proto_1227_004128 · loss masked to 11,262 ids`; report dialog `Automatic prototype report` 5,750-char body, 102 lines (`app: 1.47.0 (versionCode 82) · package com.iqmax.ima`, `budget: 136 chunks`, training line with ` · learning rate ×0.5`); spinner set back to Quick; 0 crash lines The vs-previous line was absent because the saved previous result was the refused run (ERROR).
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-27 01:02:45 read `Up to date: v1.47.0 (latest release: v1.46.1)`; one `Check now` tap before publishing (01:02:45) still `latest release: v1.46.1`; after publish attempt 0 (01:05:16) still `latest release: v1.46.1` (publish lag), attempt 1 (01:05:45) `Up to date: v1.47.0 (latest release: v1.47.0). / Last check: 2026-12-27 01:05:45`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: a custom run below 128 chunks on the emulator (rate ×1.0: host test and Quick
  runs), a custom `Train more (continue, same budget)` run on the emulator, the system share sheet
  target choice, an arm64 device, a physical phone.
- No new benchmark: one extra spinner item and one hidden field row on the Dashboard.

### v1.46.1 Experiment report audit fixes, build 527

- Host JVM: 175 tests in 24 classes, 0 failed; `ExperimentReportTest` 12 tests (3 new:
  `runBlockPrintsTheSavedConfigOnlyForArmsThatHaveOne` — config line for a finished arm with a
  config, none for a failed arm, a no-data arm or an empty config string;
  `runBlockSkipsNonObjectArmEntries` — one arm line for valid arms, non-object arm entries
  ignored; `bodyCountsOnlyJsonObjectRuns` — `[run, "junk", run, 7]` reads `2 runs` with two
  blocks, an array without objects reads the no-experiments message, 13 runs plus 2 non-object
  entries read `newest 12 of 13 runs`).
- Build 527: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 5m 5s, 0 warnings, 175 tests.
- Rust: unchanged; 50 passed on Windows (51 on Unix hosts); `ima_core` 0.12.0, 54 JNI exports,
  libraries 688,008 / 770,216 B unchanged.
- APK: 12,529,805 B, SHA-256 `ea7c654de6e6509c07a5782653a854f39629d52a94c13f2d0c39844a641c3253`, versionName 1.46.1, versionCode 81, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.46.1 over v1.46.0 data; crash buffer cleared): install Success; versionCode 81 / 1.46.1; Experiments: `Report (view, copy, share)` opened the `Experiment report` dialog with an 8,661-character body (62 lines): `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64+arm64-v8a`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, 12 arm lines and 12 `   config: {...}` lines (one under every arm, e.g. `{"optimizer":"diode","engramEnabled":true,"engramNgramEnabled":true,…}` and `…"flipScale":0.25,"vocabMaskHi":11259}`); buttons `SHARE`, `CLOSE`, `COPY`; tapping `COPY` dismissed the dialog; the Recorded results card still listed the newest saved run. Dashboard: `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body, 103 lines) headed `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, device and generated lines; 0 `iqmax` / `FATAL` lines in `logcat -b crash`. The card list and the dialog are bounded to 12 runs; the saved results were 4 runs.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-27 00:05:42 `Installed: v1.46.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.46.1 (latest release: v1.46.0). / Last check: 2026-12-27 00:05:42`; one `Check now` tap before publishing (00:10:04) read `latest release: v1.46.0`; after publish attempt 0 (00:12:13) still `latest release: v1.46.0` (publish lag), attempt 1 (00:12:43) `Up to date: v1.46.1 (latest release: v1.46.1). / Last check: 2026-12-27 00:12:43`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: the system share sheet target choice, the clipboard content itself, an arm64
  device, a physical phone.
- No new benchmark: one extra line per arm when the report dialog opens.

### v1.46.0 Experiment report (view, copy, share), build 526

- Host JVM: 172 tests in 24 classes, 0 failed; new `ExperimentReportTest` 9 tests (header lines;
  empty body; one- and two-run bodies with newest-first order; 15-run input capped to the newest
  12 with `newest 12 of 15 runs`, #3 and #1 absent, 12 runs without a cap line; `runBlock` line
  order with question, setup, arm and note, a not-run record and an empty record; arm summary
  with all metrics + mask note, no-data and error arms, default metrics, mask 0 with and without
  `maskError`; two-arm output keeps both arms once each).
- Build 526: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 3m 49s, 0 warnings, 172 tests.
- Rust: unchanged; `cargo test --release --offline --locked` → 50 passed on Windows (51 on Unix
  hosts); `ima_core` 0.12.0, 54 JNI exports, libraries 688,008 / 770,216 B unchanged.
- APK: 12,529,885 B, SHA-256 `da6447a51d7d860642429bd2e92f2f6ed1ce642e4a204518666c3facc61561fc`, versionName 1.46.0, versionCode 80, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.46.0 over v1.45.1 data; crash buffer cleared): install Success; versionCode 80 / 1.46.0; Experiments `Report (view, copy, share)` opened the `Experiment report` dialog with a 5,486-character body (`app: 1.46.0 (versionCode 80) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, #12 and three #13 runs, 12 arm lines, `SHARE` / `CLOSE` / `COPY`), tapping `COPY` dismissed it; Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body); 0 crash lines.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 23:36:52 `Installed: v1.46.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.46.0 (latest release: v1.45.1). / Last check: 2026-12-26 23:36:52`; one `Check now` tap before publishing (23:43:26) read `latest release: v1.45.1`; after publish attempt 0 (23:46:09) still `latest release: v1.45.1` (publish lag), attempt 1 (23:46:39) `Up to date: v1.46.0 (latest release: v1.46.0). / Last check: 2026-12-26 23:46:39`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: the system share sheet target choice (Share opens the chooser only), the
  clipboard content itself (the Copy call path and its toast are not asserted), an arm64 device,
  a physical phone.
- No new benchmark: text formatting only, bounded to 12 runs when the report is opened.

### v1.45.1 Rust core cleanup: shared org.json readers (`jsonfields.rs`), build 525

- Rust: `cargo test --release --offline --locked` in `appcore/` → 50 passed on Windows (51 on Unix
  hosts), 0 warnings; new `jsonfields.rs` 2 tests; `streamidentity.rs` 4 tests (new
  `duplicate_keys_keep_the_last_value`; object-as-`name` key order pinned); `forms.rs` 8, `hf.rs`
  5 and the other tests unchanged; `lib.rs` version test `ima_core 0.12.0 (Rust)`.
- No new parity probe: the readers moved without rule changes and the `bits` parameter became a
  const generic; the existing host tests (`CoreFormsTest` 8, `StreamIdentityTest` 7,
  `CoreHfTest`, `CoreMetaTest`) and Rust tests run the moved code.
- Host JVM: 163 tests in 23 classes, 0 failed (unchanged; no Kotlin logic change).
- Build 525: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 5m 7s, 0 warnings, 163 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 54 JNI exports each, unchanged
  names): `libima_core.so` arm64-v8a 688,008 B, x86_64 770,216 B.
- APK: 12,525,469 B, SHA-256 `d2b1bd2800549e22a21114402c6c185819e30a292e146a8233a10f9e1ebaa264`, versionName 1.45.1, versionCode 79, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 688,008 / 770,216 B.
- Emulator (v1.45.1 over v1.45.0 data; crash buffer cleared): install Success; versionCode 79 / 1.45.1; Hardware subtitle `ima_core 0.12.0 (Rust)`; Checkpoints tab listed five checkpoints read through the core: three `stream: not recorded` and two `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` parsed from `stream.json`; 0 crash lines.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 23:10:08 `Installed: v1.45.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.45.1 (latest release: v1.45.0). / Last check: 2026-12-26 23:10:08`; one `Check now` tap before publishing (23:12:31) read `latest release: v1.45.0`; after publish attempt 0 (23:14:27) still `latest release: v1.45.0` (publish lag), attempt 1 (23:14:55) `Up to date: v1.45.1 (latest release: v1.45.1). / Last check: 2026-12-26 23:14:55`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: arm64 device, physical phone, phone-side benchmark, gated-access path.
- No new benchmark: the step moves code and hardens tests; behavior is unchanged.

### v1.45.0 Rust core step 4e: token-stream sidecar (`StreamIdentity`, emulator API 37, x86_64, build 524)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 47 passed on Windows (48 on Unix
  hosts), 0 warnings; `streamidentity.rs` 3 tests (round trip and JSON shape, the v1.19.0
  invalid-sidecar edits, org.json field rules); `forms.rs` tests unchanged after the 64-bit
  generalization; `lib.rs` version test `ima_core 0.11.0 (Rust)`.
- Host JVM: 163 tests in 23 classes, 0 failed (`StreamIdentityTest` 7 tests: the 6 v1.19.0 tests
  unchanged through JNI plus `oddFieldTypesFollowTheCoreRules`; `CoreFormsTest` 8,
  `RestoreIndexTest` 7 unchanged).
- Host-JNI parity probe (temporary Java file, not in the repo): the old Kotlin code with
  org.json 20240303 against the new core through the host library: 60,048 parse checks (48 hand
  cases + 60,000 random bodies: valid fields and mistyped fields, numbers, numeric strings,
  exponents, wrapping 64-bit values, Unicode names, 200/201-unit names) and 2,000 `toJson`
  checks (JSON objects compared), 0 differences; 1,818 parse checks accepted an identity.
- Build 524: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 3m 28s, 0 warnings, 163 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 54 JNI exports each,
  `nativeStreamIdentityParse` and `nativeStreamIdentityJson` present): `libima_core.so` arm64-v8a
  686,544 B, x86_64 770,400 B; stripped with `llvm-strip --strip-unneeded`.
- APK: 12,523,361 B, SHA-256 `9f1c49e5d4923a00b17406ec03f0f36210a8e2e5185201318243ab7a36f01fc8`, versionName 1.45.0, versionCode 78, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 686,544 / 770,400 B.
- Emulator (v1.45.0 over v1.44.0 data; crash buffer cleared): install Success; versionCode 78 / 1.45.0; Hardware subtitle `ima_core 0.11.0 (Rust)`; Checkpoints tab listed four checkpoints read through the core: two `stream: not recorded` (no sidecar) and two `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` parsed from `stream.json`; 0 crash lines.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 22:39:52 `Installed: v1.45.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.45.0 (latest release: v1.44.0). / Last check: 2026-12-26 22:39:52`; four `Check now` taps before publishing (22:42:09, 22:42:37, 22:43:06, 22:43:35) all read `latest release: v1.44.0`; after publish attempt 0 (22:45:41) still `latest release: v1.44.0` (publish lag), attempt 1 (22:46:14) `Up to date: v1.45.0 (latest release: v1.45.0). / Last check: 2026-12-26 22:46:14`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: arm64 device, physical phone, phone-side benchmark, gated-access path.
- No new benchmark: the sidecar is read once per checkpoint shown; the step is for one core in
  Rust.

### v1.44.0 Rust core step 4d: spinner index restore (`RestoreIndex`, emulator API 37, x86_64, build 523)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 44 passed on Windows (45 on Unix
  hosts), 0 warnings; `restoreindex.rs` 3 tests (the v1.29.1 cases, duplicate/empty/Unicode/digit
  keys, extreme positions and an empty list); `lib.rs` version test `ima_core 0.10.0 (Rust)`.
- Host JVM: 162 tests in 23 classes, 0 failed (`RestoreIndexTest` 7 tests: the 4 v1.29.1 tests
  unchanged through JNI plus `duplicateAndEmptyKeysPickTheFirstMatch`,
  `extremePositionsAndSingleItemListsStayInRange`, `keysMatchExactlyAcrossUnicodeCaseAndDigits`;
  `ConfigSplitIndexTest` 12 and `DownloadTextTest` 4 unchanged).
- Host-JNI parity probe (temporary Java file, not in the repo): a Java translation of the old
  Kotlin rule against the new core through the host library: 300,016 checks (16 hand cases +
  300,000 random cases: list sizes 0–12 with duplicates and empty, Unicode and digit keys; `null`,
  missing and listed stored keys; positions from -3 to 13, `Int.MIN_VALUE`, `Int.MAX_VALUE` and
  random ints), 0 differences.
- Build 523: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 3m 32s, 0 warnings, 162 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 52 JNI exports each, `nativeRestoreIndex`
  present): `libima_core.so` arm64-v8a 679,736 B, x86_64 761,568 B; stripped with
  `llvm-strip --strip-unneeded`.
- APK: 12,520,089 B, SHA-256 `6d911c7e0bbc50d023b57c3ef4b76468688478a97cb8c691caaa2a0bf558974f`, versionName 1.44.0, versionCode 77, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 679,736 / 761,568 B.
- Emulator (v1.44.0 over v1.43.1 data; crash buffer cleared): install Success; versionCode 77 / 1.44.0; Hardware subtitle `ima_core 0.10.0 (Rust)`; restored Datasets inspection card intact; file row tag `· wikitext-2-v1/validation`; download `Download finished: 1/1 files verified → microSD (SDCARD).`; manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`; Training tab token picker `input.txt_82186.tokens` before and after `Rescan files`; Experiments tab token picks listed; 0 crash lines.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 21:54:22 `Installed: v1.44.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.44.0 (latest release: v1.43.1). / Last check: 2026-12-26 21:54:22`; four `Check now` taps (22:02:32, 22:03:03, 22:03:31, 22:04:02) all `latest release: v1.43.1`; after publish attempt 0 (22:06:00) still `latest release: v1.43.1` (publish lag), attempt 1 (22:06:28) `Up to date: v1.44.0 (latest release: v1.44.0). / Last check: 2026-12-26 22:06:28`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: a device with very long file lists (the probe covers 0–12 items and a 120-item
  test); arm64 device, physical phone, phone-side benchmark, gated-access path.
- No new benchmark: the rule runs once per spinner rebuild over a few items; the step is for one
  core in Rust.

### v1.43.1 Audit fixes for Rust core step 4c: non-BMP literals, matcher, single entry point (emulator API 37, x86_64, build 522)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 41 passed on Windows (42 on Unix
  hosts), 0 warnings; `configsplit.rs` 4 tests (new `non_bmp_literals_and_many_stars`: literal
  emoji in a glob, `?` / `*` on an emoji, UTF-16 literal-count tie, a pattern with ten `**`
  tokens against 80 characters); `lib.rs` version test `ima_core 0.9.1 (Rust)`.
- Host-JNI parity probe (temporary, not in the repo; re-run with the new host library):
  `checks=219929 diffs=0 deliberateNonBmp=4 of 7 unexpected=0` — the 40,000 random cases and hand
  cases still agree with the old Kotlin rules; of the 7 added non-BMP cases, 4 are the
  documented difference (old no match, core match) and 3 match in both.
- Host JVM: 159 tests in 23 classes, 0 failed (`ConfigSplitIndexTest` 12 unchanged).
- Build 522: BUILD SUCCESSFUL in 3m 9s, 0 warnings, 159 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 51 JNI exports each): arm64-v8a
  678,952 B, x86_64 760,640 B; stripped with `llvm-strip --strip-unneeded`.
- APK: 12,519,197 B, SHA-256 `70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`, versionName 1.43.1, versionCode 76, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 678,952 / 760,640 B.
- Emulator (v1.43.1 over v1.43.0 data; crash buffer cleared): install Success; versionCode 76 / 1.43.1; Hardware subtitle `ima_core 0.9.1 (Rust)`; restored Datasets inspection card intact; file row tag `· wikitext-2-v1/validation`; download `Download finished: 1/1 files verified → microSD (SDCARD).`; manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`; 0 crash lines.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 21:34:33 `Installed: v1.43.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.43.1 (latest release: v1.43.0). / Last check: 2026-12-26 21:34:33`; four `Check now` taps (21:38:10, 21:38:38, 21:39:07, 21:39:36) all `latest release: v1.43.0`; after publish attempt 0 (21:41:34) still `latest release: v1.43.0` (publish lag), attempt 1 (21:42:05) `Up to date: v1.43.1 (latest release: v1.43.1). / Last check: 2026-12-26 21:42:05`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: the same limits as v1.43.0 (more than the 60 shown file rows, arm64 device,
  physical phone, phone-side benchmark, gated-access path). No new benchmark.

### v1.43.0 Rust core step 4c: config/split resolution (`ConfigSplit`, emulator API 37, x86_64, build 521)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 40 passed on Windows (41 on Unix
  hosts), 0 warnings; `configsplit.rs` 3 tests (card globs and the v1.11.0 rules, wildcards, tie,
  trim, line terminator and metacharacter edges, data names, labels, tags, flat fields, short
  pattern triples); `lib.rs` version test `ima_core 0.9.0 (Rust)`.
- Host JVM: 159 tests in 23 classes, 0 failed (`ConfigSplitIndexTest` 12 tests: the 9 v1.11.0
  tests unchanged through JNI plus `normalizedListsAndFixedFieldsComeFromTheCore`,
  `tieAndEdgeRulesComeFromTheCore`, `dataNameEdgeRulesComeFromTheCore`; `DownloadTextTest` 4
  unchanged).
- Host-JNI parity probe (temporary Java file, not in the repo): a Java translation of the old
  Kotlin rules (Java regex globs built like `ConfigSplit.kt`) against the new core through the
  host library: 219,926 checks (40,000 random cases plus hand cases; randomized configs, splits,
  glob patterns with `*`, `**`, `?` and regex metacharacters, paths with slashes, Unicode and
  newlines; fixed lists, resolve, label, tag, isDataName), 0 differences.
- Build 521: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 4m 24s, 0 warnings, 159 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 51 JNI exports each, the five
  `nativeConfigSplit*` present): `libima_core.so` arm64-v8a 678,664 B, x86_64 759,896 B; stripped
  with `llvm-strip --strip-unneeded`.
- APK: 12,518,265 B, SHA-256 `4a2218ff5add95a85b63c75f7fe1c8d901d690403b52ac31f8222b7df9dc541a`,
  versionName 1.43.0, versionCode 75, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` sizes 678,664 / 759,896 B.
- Emulator (v1.43.0 over v1.42.1 data; crash buffer cleared): install Success; versionCode 75 / 1.43.0; Hardware subtitle `ima_core 0.9.0 (Rust)`; restored Datasets inspection card intact; file row tag `· wikitext-2-v1/validation`; download `Download finished: 1/1 files verified → microSD (SDCARD).`; manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`; 0 crash lines.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 21:01:38 `Up to date: v1.43.0 (latest release: v1.42.1)`; four `Check now` taps (21:07:33, 21:08:04, 21:08:32, 21:09:02) all `latest release: v1.42.1`; after publish attempt 0 (21:10:28) `Up to date: v1.43.0 (latest release: v1.43.0). / Last check: 2026-12-26 21:10:28`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Not exercised: a device with more than the 60 shown file rows; arm64 device, physical phone,
  phone-side benchmark, gated-access path.
- No new benchmark: the config/split rules run once per shown file row (60 rows) and once per
  manifest entry; the step is for one core in Rust.

### v1.42.1 Audit fixes for Rust core step 4b (emulator API 37, x86_64, build 520)

- Host JVM: 156 tests in 23 classes, 0 failed (`DownloadTextTest` 4 tests: the two v1.33.0 tests
  and `byteUnitsAndFixedLinesComeFromTheCore` unchanged, plus `byteSizesIgnoreTheDefaultLocale`
  which sets `Locale.GERMANY`, checks `fmtBytes` (`1.1 MB`, `200.0 KB`, `1.50 GB`) and
  `DownloadText.progress` through the core (`0 B / 1.1 MB`, `1.50 GB / 200.0 KB`), and restores
  the default locale).
- Build 520: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 3m 35s, 0 warnings, 156 tests.
- Rust: unchanged (37 tests on Windows, 38 on Unix hosts); `ima_core` 0.8.0; Android libraries
  unchanged (arm64-v8a 651,384 B, x86_64 729,880 B, 46 exports each), not rebuilt.
- APK: 12,480,481 B, SHA-256 `ab7b4875a135c5edd8d820bcb0a2431678d7e4cdc3189a09a15875e50514842d`,
  versionName 1.42.1, versionCode 74, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` sizes 651,384 / 729,880 B.
- Emulator (v1.42.1 over v1.42.0 data; crash buffer cleared): install Success, `dumpsys package` versionCode 74 / versionName 1.42.1; Hardware subtitle `Computed by the Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` shows the typed metadata card (revision `b08601e0…`, license `["cc-by-sa-3.0","gfdl"]`, gated false, last modified 2024-01-04T16:49:18.000Z, Configs (4), Splits (3)); selected `wikitext-2-v1/validation-00000-of-00001.parquet  603.3 KB  [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`), tapped `Download selected`: the transfer status line read `Download finished: 1/1 files verified → microSD (SDCARD).` (the `DownloadText.finished` text built by the Rust core; captured after the poll loop), manifest `5 verified files · 2.9 MB · 0 duplicates`; the progress line was not captured; 0 crash-buffer lines.
- Updater: before the release, the stored check (2026-12-26 20:31:17) read `Installed: v1.42.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.42.1 (latest release: v1.42.0).`; four `Check now` taps before publishing (20:36:33, 20:37:04, 20:37:33, 20:38:01) all read `latest release: v1.42.0`. After publishing: attempt 0 (20:40:21) still `latest release: v1.42.0` (publish lag); attempt 1 (20:40:49) `Up to date: v1.42.1 (latest release: v1.42.1). / Last check: 2026-12-26 20:40:49`; 0 crash lines.
- Not exercised: the `Failed path: error` line on a device, the `BUSY` toast; a device with a
  decimal-comma locale (the locale rule is host-tested in `DownloadTextTest`); arm64 device,
  physical phone, gated-access path.

### v1.42.0 Rust core step 4b: download status lines (`DownloadText`, emulator API 37, x86_64, build 519)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 37 passed on Windows (38 on Unix
  hosts), 0 warnings; `download.rs` 2 tests (batch lines of the v1.33.0 Kotlin object, fixed
  texts, byte units, negative size as plain bytes, emoji/newline pass-through, zero counts);
  `lib.rs` version test `ima_core 0.8.0 (Rust)`.
- Host JVM: 155 tests in 23 classes, 0 failed (`DownloadTextTest` 3 tests: the two v1.33.0 tests
  unchanged through JNI plus `byteUnitsAndFixedLinesComeFromTheCore`: flat fixed list
  `[Idle., A download is already running]`, unit boundaries 0 B / 1 B / 1023 B / 1024 B / 2.0 KB
  / 1 MB / 1.50 GB against the UI `fmtBytes`, literal `1.00 GB / 1.0 KB`, Unicode/emoji/newline
  pass-through, zero count; `ConfigSplitIndexTest` 9 unchanged).
- Build 519: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 4m 43s, 0 warnings, 155 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 46 JNI exports each, the five
  `nativeDownload*` present): `libima_core.so` arm64-v8a 651,384 B, x86_64 729,880 B; stripped
  with `llvm-strip --strip-unneeded`.
- APK: 12,480,461 B, SHA-256 `ef2af69531306ee20bfe4ec61637e264a6f384ec3cc10daf7bc670af08b6951e`,
  versionName 1.42.0, versionCode 73, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` sizes 651,384 / 729,880 B.
- Emulator (v1.42.0 over v1.41.1 data; crash buffer cleared): install Success, `dumpsys package`
  versionCode 73 / versionName 1.42.0; Hardware subtitle `Computed by the Rust core: ima_core
  0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` shows the typed metadata
  card `Revision: b08601e04326c79dfdd32d625aee71d232d685c3 | License: ["cc-by-sa-3.0","gfdl"] |
  Gated: false | Last modified: 2024-01-04T16:49:18.000Z | Configs (4): wikitext-103-raw-v1,
  wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 | Splits (3): test, train, validation`.
  Selected `wikitext-2-v1/validation-00000-of-00001.parquet  603.3 KB  [LFS sha256] ·
  wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`), tapped `Download selected`: the
  transfer status showed `Download finished: 1/1 files verified → microSD (SDCARD).` (the
  `DownloadText.finished` text built by the Rust core), then the manifest card `Target: microSD
  (SDCARD) · free 508.0 MB of 510.0 MB | manifest: 5 verified files · 2.9 MB · 0 duplicates`
  with the file row verified; the `Downloading …` progress line of the 603.3 KB file was too
  fast to capture in a UI dump (begin and progress run in the same batch); 0 crash-buffer lines.
- Updater: before the release, the stored check (2026-12-26 20:06:30) read `Installed: v1.42.0 ·
  source: github.com/kengineerog/phonetrainerapp / Up to date: v1.42.0 (latest release: v1.41.1).`;
  four `Check now` taps before publishing (20:10:09, 20:10:38, 20:11:13, 20:11:49) all read
  `latest release: v1.41.1`. After publishing: attempt 0 (20:14:50) still `latest release: v1.41.1`
  (publish lag); attempt 1 (20:15:19) `Up to date: v1.42.0 (latest release: v1.42.0). / Last check:
  2026-12-26 20:15:19`; 0 crash lines.
- Not exercised: the `Failed path: error` line on a device (host-tested in `DownloadTextTest`
  through the core), the `BUSY` toast; arm64 device, physical phone, phone-side benchmark,
  gated-access path.
- No new benchmark: the four status lines are plain text formatting, far below one progress
  tick (120 ms throttle per file); the step is for one core in Rust, not for speed.

### v1.41.1 Audit fixes for Rust core step 4a (emulator API 37, x86_64, build 518)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 35 passed on Windows (36 on Unix
  hosts), 0 warnings; `lib.rs` version test `ima_core 0.7.1 (Rust)`; `hfmeta.rs` 4 tests
  unchanged (`meta_fields` preallocates `9 + …`, output identical).
- Host JVM: 154 tests in 23 classes, 0 failed (`CoreMetaTest` 5 tests: the four v1.41.0 tests
  plus `metaFromFieldsIsFailSafeOnShortAndOddLists` — 0..5 fields → `Meta(ok = false, error =
  "parse error")`; header only → ok with defaults; non-numeric downloads/counts → 0; negative
  counts → 0; huge count capped to the list size and bounded; truncated config-file triples and
  an extra tail field never throw; `ConfigSplitIndexTest` 9 tests unchanged).
- Build 518: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 4m 59s, 0 warnings, 154 tests. No behavior change; benches not re-run (`meta_fields` output
  identical, the v1.41.0 table and digests stay the reference).
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 41 JNI exports each,
  `nativeMetaFields` present): `libima_core.so` arm64-v8a 645,056 B, x86_64 722,944 B; stripped
  with `llvm-strip --strip-unneeded`.
- APK: 12,473,897 B, SHA-256 `14405f8f126d2b977fc3f5611dfb8e3d1ca7757c912840b01ccc9e34d3a2fa02`,
  versionName 1.41.1, versionCode 72, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` sizes 645,056 / 722,944 B.
- Emulator (v1.41.1 over v1.41.0 data; crash buffer cleared): install Success, `dumpsys package`
  versionCode 72 / versionName 1.41.1; restored saved Datasets inspection `Salesforce/wikitext`
  shows the typed metadata card `Revision: b08601e04326c79dfdd32d625aee71d232d685c3 | License:
  ["cc-by-sa-3.0","gfdl"] | Gated: false | Last modified: 2024-01-04T16:49:18.000Z | Configs (4):
  wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 | Splits (3): test, train,
  validation`; Hardware subtitle `Computed by the Rust core: ima_core 0.7.1 (Rust).` (the first
  scripted Hardware tap missed; a direct second tap read it); 0 crash-buffer lines.
- Updater: before `Check now` the stored check (2026-12-26 19:44:05) read `Installed: v1.41.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.41.1 (latest release: v1.41.0). / Last check: 2026-12-26 19:44:05`; after attempt 0 (19:51:38) `Up to date: v1.41.1 (latest release: v1.41.1). / Last check: 2026-12-26 19:51:38`; 0 crash lines..
- Not exercised: arm64 device, physical phone, phone-side benchmark, gated-access path; the
  Automatic prototype download path was not re-run on the emulator.

### v1.41.0 Rust core step 4a (emulator API 37, x86_64, build 517)

- Rust: `cargo test --release --offline --locked` in `appcore/` → 35 passed on Windows (36 on Unix
  hosts), 0 warnings. `hfmeta.rs` has 4 tests, rewritten against `Meta` / `meta_fields` (flat
  30-field layout, empty-fields defaults, invalid bodies); `lib.rs` version test
  `ima_core 0.7.0 (Rust)`.
- Host JVM: 153 tests in 23 classes, 0 failed (`CoreMetaTest` 4 tests: the three parity tests now
  compare the typed `Datasets.Meta` with the org.json oracle through `metaView(Meta)`, plus the
  new `metaFieldsPinTheFlatJniLayout` through `CoreNative.metaFields`; `DatasetSummaryTest` uses
  `Datasets.Meta`; `ConfigSplitIndexTest` 9 tests unchanged).
- Build 517: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
  in 4m 34s, 0 warnings, 153 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 41 JNI exports each,
  `nativeMetaFields` present): `libima_core.so` arm64-v8a 645,056 B, x86_64 722,928 B; stripped
  with `llvm-strip --strip-unneeded`.
- APK: 12,473,901 B, SHA-256 `1d3244071c51391c5fd52d8232ad261907c010267380e7c6d61cddbd1a27d0a2`,
  versionName 1.41.0, versionCode 71, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` sizes 645,056 / 722,928 B.
- Benchmarks (host Windows x86_64, one session 2026-12-27; pure Rust 3 warm-up + 15 runs, Java
  org.json 4 + 7, JNI 3 + 15; saved responses of step 3b; world readable, `CoreNative.metaFields`
  through JNI against the host library). Field digest SHA-256 equal in Java org.json
  (`tools/MetaBench.java`), pure Rust (`examples/bench.rs`, `IMA_META_BENCH`) and JNI
  (`tools/CoreBench.java`, `-Dima.meta=`): wikitext `0033eee8…`, github-code `f2c02b8e…`,
  lmsys-chat-1m `38e7b55f…`, tiny-shakespeare `760776f8…`, dolma `51df07c1…` (all equal to the
  v1.38.0 field digests); search digest `7d761687…` equal in all three.

  | Workload (bytes, configs / splits / configFiles) | Java org.json mean / best | Rust pure `meta` + `meta_fields` mean / best | JNI `metaFields` mean / best | Fields |
  |---|---|---|---|---|
  | `Salesforce/wikitext` (5,052 + 989; 4 / 3 / 12) | 1.024 / 0.931 ms | 0.13 / 0.11 ms | 0.21 / 0.19 ms | 52 |
  | `codeparrot/github-code` (57,629 + 1,110; 0 / 0 / 0) | 4.833 / 3.973 ms | 1.25 / 0.99 ms | 1.17 / 0.68 ms | 9 |
  | `lmsys/lmsys-chat-1m` (3,687 + 85; 1 / 1 / 1) | 0.384 / 0.363 ms | 0.04 / 0.04 ms | 0.13 / 0.11 ms | 14 |
  | `Trelis/tiny-shakespeare` (1,335 + 85; 0 / 0 / 0) | 0.177 / 0.151 ms | 0.01 / 0.01 ms | 0.04 / 0.03 ms | 9 |
  | `allenai/dolma` (2,061 + 85; 0 / 0 / 0) | 0.224 / 0.154 ms | 0.02 / 0.02 ms | 0.05 / 0.05 ms | 9 |

  The Java numbers are from this session, not the v1.38.0 one (1.627 / 8.654 / 0.736 / 0.296 /
  0.346 ms mean there); compare within the table. The JNI path now returns the flat fields the
  Kotlin `Meta` is built from; the old JSON text output is gone. Host only; no phone benchmark.
- Emulator (v1.41.0 over v1.40.1 data; crash buffer cleared): install Success, `dumpsys package`
  versionCode 71 / versionName 1.41.0; Hardware subtitle "... Computed by the Rust core: ima_core
  0.7.0 (Rust)."; Datasets typed `Salesforce/wikitext` in the query field and tapped Add by ID:
  metadata card `Revision: b08601e04326c79dfdd32d625aee71d232d685c3 | License:
  ["cc-by-sa-3.0","gfdl"] | Gated: false | Last modified: 2024-01-04T16:49:18.000Z | Configs (4):
  wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 | Splits (3): test, train,
  validation`; file rows `wikitext-2-v1/train-00000-of-00001.parquet 5.8 MB [LFS sha256] ·
  wikitext-2-v1/train` and `wikitext-103-v1/train-… · wikitext-103-v1/train` (typed `Meta`
  through `configSplitIndex`); reopening the Datasets tab restored the saved inspection with the
  same card (typed `Meta` on the restore path); 0 crash-buffer lines.
- Updater: before `Check now` the stored check (2026-12-26 19:15:46) read `Installed: v1.41.0 ·
  source: github.com/kengineerog/phonetrainerapp / Up to date: v1.41.0 (latest release: v1.40.1).`;
  after attempt 0 (19:22:35) `Up to date: v1.41.0 (latest release: v1.41.0). / Last check: 2026-12-26
  19:22:35`; 0 crash lines.
- Not exercised: arm64 device, physical phone, phone-side benchmark, gated-access path; the
  Automatic prototype download path was not re-run on the emulator.

### v1.40.1 Audit fixes for Rust core step 3d (emulator API 37, x86_64, build 516)

- What the audit found: the docs commit was not yet on the remote (pushed before this patch:
  `63be9dd`); `optInt` on string values differed from the real org.json 20240303 jar
  (`JSONObject.stringToValue`); the `CoreFormsTest` `old*ToJson` oracle called the new
  `clamped` functions for four forms; the Kotlin spinner lists and defaults had no pin against
  the core constants; `docs/PROJECT_STATUS.md` line 11 still showed 144 tests / build 514; the
  docs said "strict JSON-number check" and overstated the oracle.
- org.json 20240303 probe (`JSONObject.stringToValue` + `optInt("k", -777)`, real jar, 44
  strings): plain integer strings with leading zeros stay strings (`"04"`, `"00"`, `"-04"`,
  `"-00"`, `"01"`, `"00000000000000000005"`); strings with `.` or `e`/`E` (or `"-0"`) use
  `BigDecimal` (`"5."` → 5, `"4.e1"` → 40, `"04.5"` → 4, `"-04.5"` → -4, `"01e1"` → 10,
  `"004e1"` → 40, `"45.e-1"` → 4, `"0."` → 0, `"-0"` → 0, `"1e02"` → 100,
  `"1e000000000000000000000000002"` → 100); when the scale (`frac - exp`) does not fit an
  `i32` it retries `Double.valueOf`: `"1e3000000000"`, `"4.0e3000000000"`, `"1e2147483649"`,
  `"1e99999999999999999999"` → fallback (Infinity), `"1e-3000000000"`, `"4e-3000000000"`,
  `"1e-2147483648"`, `"1e-99999999999999999999"` → 0 (underflow), `"0e3000000000"` → 0,
  `"1e2147483648"` → 0 (scale still fits); `" 4"`, `"+4"`, `"0x4"`, `".4"`, `"4.e"`, `"4e+"`,
  `"64 MB"` → fallback.
- Rust host tests: `cargo test --release --offline --locked` → 35 passed on Windows (36 on
  Unix hosts); `forms.rs` still 8 tests, the rules test now has 35 new pinned string
  assertions (`decimal_int_ex` with the string gate, trailing-dot fractions, exponent
  overflow clamp, `i32` scale check, `Double` fallback).
- Host JVM tests: 152 in 23 classes, 0 failed. `CoreFormsTest` now 8 tests: v1.39.1 clamp
  bodies inlined (`old*Clamped`) for the four forms, `clamped(f)` checked as
  `oldFromJson(oldToJson(f))`, 32 new corpus bodies, new
  `kotlinChoiceListsAndDefaultsArePinnedByTheCore` (optimizers, chunk tokens, cycles,
  checkpoint intervals, `maxChunks` 0 / 1,000,000 / limit + 1, scope and domain counts,
  lengths 1 / 8 / 64 / 65, sample-budget indices and index = size, catalog experiment ids
  and 14, experiment chunk tokens and 20, chunks 0 / 257, Datasets limits 200 / 200 / 512 /
  200).
- Build 516: first run (test before assemble) failed the new test at `CoreFormsTest.kt:351`
  (`VocabularyForm.clamped(sampleIndex = SAMPLE_MB.size)` is `coerceIn(0, size - 1)` → 3, not
  the default 1); the test was corrected and the hung run stopped. Second run
  `:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 1m 27s (incremental),
  0 warnings, 152 tests. Android libraries rebuilt (NDK 28.2.13676358, 41 exports each):
  649,848 B arm64-v8a, 726,320 B x86_64.
- APK: 12,469,809 B, SHA-256
  `04fa17d1882338d5eccc825786613114f7c1e25927f9e1e3fdd836081255dab7`, versionName 1.40.1,
  versionCode 70, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` 649,848 / 726,320 B.
- Emulator (v1.40.1 over v1.40.0 data; crash buffer cleared): install Success, `dumpsys
  package` versionName 1.40.1 / versionCode 70; Hardware subtitle "Computed by the Rust
  core: ima_core 0.6.1 (Rust)."; stored forms load through the Rust core: Training
  `TRAINING ENGINE`, Optimizer `IMA-Diode`, Chunk tokens `16`, Max chunks `4`, Fixed cycles
  `2`, Checkpoint every `2`, switches listed; Vocabulary `32 MB` and `[internal] input.txt
  (1.1 MB)`; Experiments experiment 12 `12. IMA-Diode vs IMA-PBF vs IMA-SGDAT` with chunks
  `1`; Datasets query `fineweb`. Saved form JSON written by the Rust core: Training max
  chunks `4` → `6` → tab switch `6` → force-stop relaunch `6` (restored `4`) → tab switch
  `4`. Crash buffer: 0 `iqmax` / `FATAL` lines.
- Benchmarks: not re-run (JSON numbers and stored forms unchanged; the v1.40.0 numbers and
  digest stay the reference).
- Updater: before the release (18:49:10) `Installed: v1.40.1 · Up to date: v1.40.1 (latest
  release: v1.40.0). / Last check: 2026-12-26 18:49:10`; after publish attempt 0 (18:51:17)
  still `latest release: v1.40.0` (publish lag), attempt 1 `Up to date: v1.40.1 (latest
  release: v1.40.1). / Last check: 2026-12-26 18:51:44`; 0 crash lines.
- Not checked: arm64 device, physical phone, phone benchmark, gated-access path.

### v1.40.0 Rust migration step 3d: saved screen-form JSON (emulator API 37, x86_64, build 515)

- Rust host tests: `cargo test --release --offline --locked` → 35 passed on Windows (36 on
  Unix hosts; 8 new in `forms.rs`: old rules and round trips of each form, engine config keys
  and gating, org.json number/string rules pinned incl. `1e30` → 1073741824, `1e32` → 0,
  `1e400` → fallback, `5000000000` wrap, `4294967297` wrap, `"4"` / `" 4"` / `"+4"`, `4.9`,
  `"TRUE"`, UTF-16 cut ending in U+FFFD).
- org.json 20240303 probe (real jar, host): `optInt` on numeric strings and decimals follows
  `BigDecimal.intValue()` (truncate toward zero, low 32 bits), no trim and no `+`; booleans
  accept `"true"` / `"false"` ignoring case; `JSONObject` throws on a duplicate key.
- Host JVM tests: 151 in 23 classes, 0 failed (run 2; run 1 failed 2 `CoreFormsTest` parity
  cases: `1e30` low bits and the duplicate-key body). New `CoreFormsTest` (7 tests): v1.39.1
  org.json code as oracle for all five forms over a corpus of tricky stored bodies (numbers,
  numeric strings, exponents, booleans, wrong types, 600-character strings), stored-text field
  equality (numbers by value; key order alphabetical in the core), `clamped` = stored round
  trip, catalog ids 1..13, scales 1.0 / 0.5 / 0.0625 / 16.0 / 3.3 / 0.25, non-finite scale →
  1.0, duplicate-key difference, `null` input. The five form test classes are unchanged and
  pass through the JNI wrappers.
- Build 515: first run `:app:assembleRelease :app:testDebugUnitTest` → BUILD FAILED (2 tests,
  5m 52s); after the fix (`serde_json` `arbitrary_precision`, exact `decimal_int`,
  `hf::parse_finite`, corpus update) second run BUILD SUCCESSFUL in 10m 32s (low free memory),
  0 warnings, 151 tests. Android libraries rebuilt with NDK 28.2.13676358 (41 exports each):
  649,176 B arm64-v8a, 725,616 B x86_64; `:app:assembleRelease` again → BUILD SUCCESSFUL in
  40s, 0 warnings.
- APK: 12,468,985 B, SHA-256 `5b3eca7c9a321ba5d24ffc2612e8fbd1a71c258de1056c250ae998d5e2daa1a0`,
  versionName 1.40.0, versionCode 69, cert `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`,
  ABIs arm64-v8a + x86_64, packaged `libima_core.so` sizes 649,176 / 725,616 B.
- Benchmarks (host Windows x86_64, one session, 200 runs after 40 warm-up): fixed five-form
  workload (`fromJson` → `toJson` → `fromJson` per form plus `trainingConfigJson(form, 0.5)`):
  Java org.json 1.649 / 0.901 ms (mean / best), Rust pure 0.067 / 0.058 ms, JNI through the
  `CoreNative` wrappers 0.582 / 0.282 ms (16 calls per run); digest
  `159e8f754ded6f926e248474b5e61cfe084caf1fd3d9852aa04fc995fc7b509c` equal in
  `tools/FormsBench.java`, `examples/bench.rs` and `tools/CoreBench.java -Dima.forms=1`.
- Emulator (v1.40.0 over v1.39.1 data; crash buffer cleared): install Success, `dumpsys
  package` versionName 1.40.0 / versionCode 69; Hardware subtitle "Vulkan and OpenCL GPU, CPU
  load and RAM. Computed by the Rust core: ima_core 0.6.0 (Rust)."; stored forms saved by
  v1.39.1 load through the Rust core: Datasets query `fineweb` with the saved caption
  `Saved results for "fineweb" · 2026-12-26 17:08 — tap Search to refresh`, Training
  `IMA-Diode`, `16`, `4`, `2`, `2` and six switches; Vocabulary `[internal] input.txt (1.1 MB)`,
  `32 MB`; Experiments `12. IMA-Diode vs IMA-PBF vs IMA-SGDAT`, chunks `1`, tokens `8`, files
  `[internal] input.txt_82186.tokens (480812 tokens)` and `[internal] test.csv_95402.tokens
  (52347 tokens)`.
- Saved form JSON written by the Rust core (each change saved at once, value read back from a
  rebuilt screen): Training max chunks `4` → `7`; after Dashboard → Training `7`; after
  force-stop and relaunch `7` (restored `4`). Training `Engram hashed n-grams (48M)` switch
  on → off (after tap checked=false, other five switches unchanged); after Dashboard →
  Training off; after relaunch off (restored on). Vocabulary sample spinner `32 MB` → `64 MB`;
  after Dashboard → Vocabulary `64 MB` (restored `32 MB`). Experiments chunks `1` → `3`; after
  Dashboard → Experiments `3` (restored `1`). Datasets query `fineweb` → `wikitext`; after
  Dashboard → Datasets `wikitext` (restored `fineweb`).
- Settings → Check now before the release (18:06:16): `Installed: v1.40.0 · source:
  github.com/kengineerog/phonetrainerapp / Up to date: v1.40.0 (latest release: v1.39.1). /
  Last check: 2026-12-26 18:06:16`.
- Settings → Check now after publish: attempt 0 (18:08:40) still `latest release: v1.39.1`
  (GitHub publish lag); attempt 1: `Up to date: v1.40.0 (latest release: v1.40.0). / Last
  check: 2026-12-26 18:09:08`.
- Crash buffer: 0 `iqmax` / `FATAL` lines (`logcat -b crash`) after every check.
- Not checked: arm64 device, physical phone, phone benchmark, gated-access path.

### v1.39.1 Audit fixes for Rust core step 3c (emulator API 37, x86_64, build 514)

- What the audit found: `prefs::results_from_search` parsed the raw body itself, unlike the
  v1.38.1 composed path (`Datasets.search` → `searchRowsOf` → `fromSearch`): `{"id":5}` gave
  `"5"` before and was dropped; numeric-string counts gave 12 before and 0; a non-object
  stopped the page before and was skipped. Fixed: `results_from_search` maps
  `hfmeta::search_rows` and clamps each `i64` count through a double to `0..MAX_COUNT` (the old
  `intOf` on the `Long`).
- Rust host tests: `cargo test --release --offline --locked` → 27 passed, 0 failed on Windows
  (28 on Unix hosts); 4 tests in `prefs.rs`: updated row-rules test (`"5"` row, `"12"` → 12,
  `" 3 "` → 3, decimals, non-object stops the page), new `utf16_cuts_end_in_replacement_char`
  (199 characters + emoji cut at 200 UTF-16 units → U+FFFD for query and id; short pair kept),
  stored `rows` non-array → no rows, stored `savedAt` above `i64` → 0.
- Host JVM tests: 144 in 22 classes, 0 failed. `CoreSavedTest.resultsFromSearchMatchesTheOldKotlin`
  compares with the v1.38.1 composed path (`oldFromSearch(q, Datasets.searchRowsOf(body), …)`)
  plus numeric-string counts and `{"id":7}` → `"7"`; `DatasetsResultsTest` expects the `"5"`
  row.
- Benchmarks (host, one session, mean / best): saved `fineweb` response: Java org.json
  2.810 / 2.343 ms, pure Rust 0.565 / 0.397 ms, JNI 0.822 / 0.688 ms; digest `66eacf65…1ff28`
  equal in all three; `SavedBench` now prints the UTF-8 size (50,198 bytes, was 50,080 chars).
- Build 514: BUILD SUCCESSFUL in 3m 44s, 0 warnings, 144 tests; APK 12,391,577 B, SHA-256
  `7d76562bb3d34c65fb14aa684109892b20dc882bffa7382993285ab19fec373b`, versionCode 68,
  versionName 1.39.1, cert SHA-256 `ee3194a2…40853`; `libima_core.so` in the APK 563,224 B
  (arm64-v8a) and 629,720 B (x86_64), 30 exports each.
- Emulator (install `Success` over v1.39.0 data, crash buffer cleared):
  - The first script run installed nothing at once (`adb install` printed only "Performing
    Streamed Install"); a second install returned `Success`, `dumpsys package` showed
    versionCode 68 / versionName 1.39.1. In the next run the typed query came out as `finee`
    (dropped input), so the search step was repeated (`/tmp/imatest/hw1391b.txt`).
  - Hardware subtitle "...Computed by the Rust core: ima_core 0.5.1 (Rust)."; saved summary
    `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%)
    · not gated".
  - Settings → Check now before the release: `Installed: v1.39.1 · Up to date: v1.39.1
    (latest release: v1.39.0). / Last check: 2026-12-26 17:04:37`.
  - Datasets → Search `fineweb`: 14 rows in the visible window (`anisoleai/fineweb-tokenized`
    ↓990558 ♥26, `HuggingFaceFW/fineweb-edu` ↓815743 ♥1540, `HuggingFaceFW/fineweb` ↓523436
    ♥4039, `epfml/FineWeb-HQ` ↓515092 ♥18); Tab switch to Hardware and back → caption `Saved
    results for "fineweb" · 2026-12-26 17:08 — tap Search to refresh` and 14 rows again (count
    and first three rows compared).
  - Add by ID `Salesforce/wikitext`: metadata (4 configs, 3 splits) and row
    `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation`;
    Hardware after unchanged.
  - Settings → Check now after the release (attempt 0, 17:11:10): `Up to date: v1.39.1 (latest
    release: v1.39.1). / Last check: 2026-12-26 17:11:10`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: arm64 device, phone benchmark, gated-access path.

### v1.39.0 Rust migration step 3c: saved Datasets JSON (emulator API 37, x86_64, build 513)

- Rust host tests: `cargo test --release --offline --locked` → 26 passed, 0 failed on Windows
  (27 tests exist on Unix hosts). The 3 new `prefs.rs` tests covered the stored results JSON
  round trip and defaults, count clamps (3,000,000,000 → `MAX_COUNT`, decimals truncated,
  negatives → 0), dedupe and the 20-row cap, invalid bodies, the flat rows writer, the summary
  / metadata defaults and clamps (id 200, gated 20, gated strings only, string-only sha) and
  the `to_json` clamps. Quotes, newlines, emoji, 200-unit cuts and the saved-row rules of the
  old composed path were covered by the JVM `CoreSavedTest` and `DatasetsResultsTest`; the
  `prefs.rs` search-body rules changed in v1.39.1 (see below).
- Host JVM tests: 144 in 22 classes, 0 failed. New `CoreSavedTest` (3 tests, old-Kotlin oracles
  with org.json 20240303): search rows, stored results JSON cases and round trips, summary and
  metadata stored JSON cases. `DatasetsResultsTest` (3 tests) passes with raw-body inputs
  (expectations updated in v1.39.1).
- Benchmarks (host, one session, mean / best): saved `fineweb` search response (50,198 B,
  20 rows): Java org.json 2.325 / 1.793 ms, pure Rust 0.395 / 0.352 ms, JNI 0.731 / 0.665 ms;
  digest `66eacf65…1ff28` equal in all three.
- Build 513: BUILD SUCCESSFUL in 54s, 0 warnings, 144 tests; APK 12,394,653 B,
  SHA-256 `a30c9e042a0cad38249fd7f9a577ee2d6aba3971e4c61d9c6203ff09c0bcbabe`, versionCode 67,
  versionName 1.39.0, cert SHA-256 `ee3194a2…40853`; `libima_core.so` in the APK 565,816 B
  (arm64-v8a) and 633,416 B (x86_64), 30 exports each.
- Emulator (install `Success` over v1.38.1 data, crash buffer cleared):
  - Hardware subtitle "...Computed by the Rust core: ima_core 0.5.0 (Rust)."; the summary JSON
    saved by v1.38.1 is read by the Rust core: `Dataset: Salesforce/wikitext` "1 of 16 files on
    disk · 603.3 KB of 613.9 MB verified (0%) · not gated".
  - Settings → Check now before the release: `Installed: v1.39.0 · Up to date: v1.39.0
    (latest release: v1.38.1). / Last check: 2026-12-26 16:28:40`.
  - Datasets → Search `fineweb` (typed after clearing the old query): 14 rows in the visible
    window (`anisoleai/fineweb-tokenized` ↓990558 ♥26, `HuggingFaceFW/fineweb-edu` ↓815743
    ♥1540, `HuggingFaceFW/fineweb` ↓523436 ♥4037, `epfml/FineWeb-HQ` ↓515092 ♥18); Tab switch
    to Hardware and back → caption `Saved results for "fineweb" · 2026-12-26 16:29 — tap Search
    to refresh` and 14 rows again (count and first three rows compared; saved results JSON
    written and read by the Rust core).
  - Add by ID `Salesforce/wikitext`: metadata "Revision: b08601e0… / License:
    ["cc-by-sa-3.0","gfdl"] / Gated: false / Last modified: 2024-01-04T16:49:18.000Z /
    Configs (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 /
    Splits (3): test, train, validation"; row `wikitext-2-v1/validation-00000-of-00001.parquet
    603.3 KB [LFS sha256] · wikitext-2-v1/validation`; Hardware after: `Dataset:
    Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not
    gated".
  - Settings → Check now after the release (attempt 0, 16:33:15): `Up to date: v1.39.0 (latest
    release: v1.39.0). / Last check: 2026-12-26 16:33:15`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: arm64 device, phone benchmark, gated-access path.

### v1.38.1 Audit fixes for Rust core step 3b (emulator API 37, x86_64, build 512)

- Rust host tests: `cargo test --release --offline --locked` → 23 passed, 0 failed on Windows
  (24 tests exist on Unix hosts). New `hfmeta.rs` test `counts_pin_the_documented_numeric_rule`:
  search counts keep 64 bits (`5000000000`, `" 12 "` → 12, `"+5"` → 5, `"-1.9"` → -1,
  `"99999999999999999999"` → `i64::MAX`, `true` → 0), metadata `downloads`
  `"99999999999999999999"` → 2147483647 and `5000000000` → 705032704 (low 32 bits), `1e400`
  invalid body (no rows / ""). No non-test Rust code changed; libraries unchanged.
- Host JVM tests: 141 in 21 classes, 0 failed (the `fetchMeta` order change is Kotlin network
  flow, not host-testable; `CoreMetaTest` unchanged).
- Build 512: BUILD SUCCESSFUL in 3m 50s, 0 warnings, 141 tests; APK 12,366,773 B (+376 B),
  SHA-256 `808d6f75afaa2b838b4332b78334ffcc92c23b512eda80eebee80aa12f85c9ad`, versionCode 66,
  versionName 1.38.1, cert SHA-256 `ee3194a2…40853`; `libima_core.so` in the APK 534,408 B
  (arm64-v8a) and 594,512 B (x86_64), 23 exports each (unchanged).
- Emulator (install `Success` over v1.38.0 data, crash buffer cleared):
  - Hardware subtitle "...Computed by the Rust core: ima_core 0.4.0 (Rust).".
  - Settings → Check now before the release: `Installed: v1.38.1 · Up to date: v1.38.1
    (latest release: v1.38.0). / Last check: 2026-12-26 15:45:28`.
  - Datasets → Add by ID `Salesforce/wikitext` (typed after clearing the old query): metadata
    "Revision: b08601e0… / License: ["cc-by-sa-3.0","gfdl"] / Gated: false / Last modified:
    2024-01-04T16:49:18.000Z / Configs (4): wikitext-103-raw-v1, wikitext-103-v1,
    wikitext-2-raw-v1, wikitext-2-v1 / Splits (3): test, train, validation"; loaded row
    `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation`;
    Hardware after: `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of
    613.9 MB verified (0%) · not gated".
  - Settings → Check now after the release: attempt 0 (15:48:36) still `latest release:
    v1.38.0` (endpoint lag); attempt 1 `Up to date: v1.38.1 (latest release: v1.38.1). / Last
    check: 2026-12-26 15:49:03`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: the invalid-body path against a live server, arm64 device, phone benchmark,
  gated-access metadata path.

### v1.38.0 Rust migration step 3b (emulator API 37, x86_64, build 511)

- Rust host tests: `cargo test --release --offline --locked` → 22 passed, 0 failed on Windows
  (23 tests exist on Unix hosts). `hfmeta.rs` tests: search rows with mixed values and a
  non-object stop; metadata built from an object card (configs, dataFiles, dataset_info,
  served splits, license array, gated, sha fallback, downloads) and from an array
  dataset_info; invalid metadata body → "", invalid splits body ignored, empty license text,
  configFiles only with name and path, split names with empty paths, numeric string counts.
- Host JVM tests: 141 in 21 classes, 0 failed. `CoreMetaTest` (3 tests):
  `searchRowsOf` matches the replaced `Datasets.search` row loop (org.json) on the saved
  `fineweb` response and on invalid/partial bodies; `metaFromBodies` matches the replaced
  `fetchMeta` object code on 11 cases (real wikitext, code, lmsys, Trelis and dolma shapes,
  array dataset_info, empty license, gated strings, numeric strings, missing fields) plus
  parse errors; `configSplitIndex` reads the Rust-built object (4 configs in served order
  `wikitext-103-v1, wikitext-2-v1, …`, 3 splits, 12 configFiles; `resolve` returns
  `wikitext-2-v1/train` and `wikitext-2-v1/test`).
- Benchmarks (host, one session: Windows x86_64, Rust 1.100.1 release, JDK 25, org.json
  20240303), mean / best:

  | Workload (saved real responses) | Java org.json (replaced Kotlin) | Rust pure | JNI `CoreNative` | Result |
  |---|---:|---:|---:|---|
  | search `fineweb` (50,198 B, 20 rows) | 8.38 / 5.51 ms | 0.49 / 0.44 ms | 1.14 / 0.72 ms | field digest `7d761687…` equal |
  | meta `Salesforce/wikitext` (5,052 + 989 B) | 1.63 / 1.51 ms | 0.15 / 0.09 ms | 0.14 / 0.13 ms | field digest `0033eee8…` equal; JNI text `38c48ffc…` = pure |
  | meta `codeparrot/github-code` (57,629 + 1,110 B) | 8.65 / 7.97 ms | 1.17 / 1.00 ms | 1.69 / 1.40 ms | field digest `f2c02b8e…` equal; JNI text `dbe8af21…` = pure |
  | meta `lmsys/lmsys-chat-1m` (3,687 + 85 B) | 0.74 / 0.68 ms | 0.07 / 0.05 ms | 0.11 / 0.10 ms | field digest `38e7b55f…` equal; JNI text `3c67b950…` = pure |
  | meta `Trelis/tiny-shakespeare` (1,335 + 85 B) | 0.30 / 0.24 ms | 0.02 / 0.02 ms | 0.06 / 0.05 ms | field digest `760776f8…` equal; JNI text `b66eaf1e…` = pure |
  | meta `allenai/dolma` (2,061 + 85 B) | 0.35 / 0.30 ms | 0.02 / 0.02 ms | 0.03 / 0.03 ms | field digest `51df07c1…` equal; JNI text `37b239c9…` = pure |

  The field digest is SHA-256 over canonical fields; the JNI metadata text digest over the
  returned JSON text bytes (the text passes through unchanged). The JNI search time covers the
  call, the flat array and the Kotlin field decode; the JNI metadata time excludes the
  `JSONObject(text)` read in `Datasets.metaFromBodies` (v1.38.0; step 4a in v1.41.0 replaced
  the JSON text with flat fields and the Kotlin object with `Datasets.Meta`). Small inputs are
  noisy; pure Rust is about 7–17× faster and JNI 5–12× in this session.
- Android libraries rebuilt: arm64-v8a 534,408 B, x86_64 594,512 B; 23 JNI exports each.
- Build 511: BUILD SUCCESSFUL in 58s, 0 warnings, 141 tests; APK 12,366,397 B, SHA-256
  `04d48c070f15d460a5bf348e78cccf5b1e26dc203894fbdfb4b0ce18fb1180ec`, versionCode 65,
  versionName 1.38.0, cert SHA-256 `ee3194a2…40853`.
- Emulator (install `Success` over v1.37.1 data, crash buffer cleared):
  - Hardware subtitle "...Computed by the Rust core: ima_core 0.4.0 (Rust)."; Storage
    `PARTLY INTERNAL` 99%.
  - Settings → Check now before the release: `Installed: v1.38.0 · Up to date: v1.38.0
    (latest release: v1.37.1). / Last check: 2026-12-26 15:14:04`.
  - Datasets search `fineweb` (EditText cleared, typed, keyboard hidden, Search tapped): real
    rows from the Rust parser, e.g. `anisoleai/fineweb-tokenized ↓990558 ♥26`,
    `HuggingFaceFW/fineweb-edu ↓815743 ♥1540`, `HuggingFaceFW/fineweb ↓523436 ♥4030`,
    `epfml/FineWeb-HQ ↓515092 ♥18`, `HuggingFaceFW/fineweb-2 ↓491442 ♥1283`; 14 rows in the
    visible window (the status line count was not captured as a node).
  - Add by ID `Salesforce/wikitext`: metadata built by the Rust core: "Revision: b08601e0… /
    License: ["cc-by-sa-3.0","gfdl"] / Gated: false / Last modified: 2024-01-04T16:49:18.000Z /
    Configs (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 /
    Splits (3): test, train, validation"; file rows loaded; Hardware after: `Dataset:
    Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not
    gated".
  - Settings → Check now after the release: `Up to date: v1.38.0 (latest release: v1.38.0). /
    Last check: 2026-12-26 15:20:24`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: arm64 device, phone benchmark, gated-access metadata path (no token saved).

### v1.37.1 Audit fixes for Rust core step 3a (emulator API 37, x86_64, build 510)

- Rust host tests: `cargo test --release --offline --locked` → 19 passed, 0 failed on Windows
  (20 tests exist on Unix hosts). `hf.rs` tests: file rows, size/LFS fallbacks, bad and
  partial bodies, `firstFile` rules incl. U+00A0/U+2007/U+202F and the emoji cut, flat row
  fields.
- Host JVM tests: 138 in 20 classes, 0 failed. `CoreHfTest` (3 tests) now compares
  `HfAuth.firstFile` with the replaced Kotlin function (org.json + `trim()` + `take(512)`) on
  11 bodies (including NBSP, figure space, narrow NBSP), checks `parseTree` against the old
  loop on 8 bodies, the flat 4-field row layout with tabs/newlines/backslashes, and that a
  cut surrogate pair gives U+FFFD where the old `take(512)` gave a lone high surrogate.
- Benchmarks (host, one session: Windows x86_64, Rust 1.100.1 release, JDK 25), mean / best:

  | Page | org.json (replaced loop) | Rust pure | `CoreNative.parseTree` via JNI | rows, checksum |
  |---|---:|---:|---:|---|
  | fineweb page 1 (299,548 B) | 24.73 / 23.28 ms | 3.55 / 3.00 ms | 6.41 / 5.43 ms | 885, `484be455…` equal |
  | fineweb page 2 (324,739 B) | 21.97 / 18.90 ms | 4.05 / 3.37 ms | 7.70 / 6.52 ms | 1,000, `88933c56…` equal |
  | Trelis tree (881 B) | 0.09 / 0.08 ms | 0.01 / 0.01 ms | 0.07 / 0.06 ms | 9, `1ea47f8e…` equal |

  The JNI time covers `CoreNative.parseTree` (parse, return, Kotlin field decode); the
  `JSONObject` row build in `Datasets.fetchTree` is not included. Pure Rust about 5.4–7.0×
  faster, JNI 2.9–3.9× in this session; host load moves these numbers (v1.37.0 run: 29.5–29.0
  ms org.json).
- Android libraries rebuilt: arm64-v8a 512,352 B, x86_64 569,864 B; 21 JNI exports each.
- Build 510: BUILD SUCCESSFUL in 3m 50s, 0 warnings, 138 tests; APK 12,346,365 B, SHA-256
  `196253a72a6f1d4f981b5374a471e4d95590aecb3a5d2da77bfafeebab44d7b1`, versionCode 64,
  versionName 1.37.1, cert SHA-256 `ee3194a2…40853`.
- Emulator (install `Success` over v1.37.0 data, crash buffer cleared):
  - Hardware subtitle "...Computed by the Rust core: ima_core 0.3.1 (Rust)."; Storage
    `PARTLY INTERNAL` 99% (free 508.0 MB of 510.0 MB, 5 files 2.9 MB, 2 files 1.2 MB
    internal).
  - Datasets → Add by ID `Salesforce/wikitext` (typed after clearing the old query): 16
    distinct rows in 5.2 s (flat rows: `.gitattributes 1.1 KB [git]`, `README.md 10.2 KB
    [git]`, `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] ·
    wikitext-2-v1/validation`, train shards 148.6–149.8 MB); manifest "5 verified files ·
    2.9 MB · 0 duplicates"; Hardware after: `Dataset: Salesforce/wikitext` "1 of 16 files on
    disk · 603.3 KB of 613.9 MB verified (0%) · not gated".
  - Settings → Check now before the release: `Installed: v1.37.1 · Up to date: v1.37.1
    (latest release: v1.37.0). / Last check: 2026-12-26 14:37:27`; after the release:
    `Up to date: v1.37.1 (latest release: v1.37.1). / Last check: 2026-12-26 14:42:03`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: arm64 device, phone benchmark, gated-access path, fineweb Inspect (unchanged
  from v1.37.0).

### v1.37.0 Rust migration step 3a: Hugging Face tree JSON parsing (emulator API 37, x86_64, build 509)

- Rust host tests: `cargo test --release --offline --locked` in `appcore/` → 19 passed,
  0 failed on Windows (7 System checks + 7 hash/manifest + 5 `hf`; 20 tests exist on Unix
  hosts, where the fd test also runs).
- Host JVM tests: 138 in 20 classes, 0 failed. New `CoreHfTest` (3 tests: parity with the
  replaced `fetchTree` loop on 8 sample bodies, row decode, `firstFile` rules and the
  512-unit cut); `HfAuthTest` 4 tests now run through the Rust `firstFile`.
- Benchmarks (host: Windows x86_64, Rust 1.100.1 release, JDK 25; real saved tree API pages;
  mean / best): `tools/TreeBench.java` (org.json 20240303, replaced code) vs Rust pure vs
  `tools/CoreBench.java` through JNI (`CoreNative.parseTree`, includes the Kotlin row decode):

  | Page | org.json | Rust pure | JNI | rows, checksum |
  |---|---:|---:|---:|---|
  | fineweb page 1 (299,548 B) | 31.84 / 29.50 ms | 3.80 / 3.10 ms | 10.37 / 7.41 ms | 885, `484be455…` equal |
  | fineweb page 2 (324,739 B) | 34.27 / 28.96 ms | 4.02 / 3.38 ms | 10.11 / 8.46 ms | 1,000, `88933c56…` equal |
  | Trelis tree (881 B) | 0.09 / 0.08 ms | 0.01 / 0.01 ms | 0.08 / 0.07 ms | 9, `1ea47f8e…` equal |

- Android libraries rebuilt: arm64-v8a 514,032 B, x86_64 570,792 B; 21 JNI exports each.
- Build 509 (`:app:assembleRelease :app:testDebugUnitTest`): BUILD SUCCESSFUL in 9m 47s,
  0 warnings, 138 JVM tests in 20 classes, 0 failed. APK 12,348,105 B, SHA-256
  `bc3608f3106889c16b51145eabbf6f7f7cd713da5898075293a44db0c5a6df98`, versionCode 63,
  versionName 1.37.0, cert SHA-256 `ee3194a2…40853`.
- Emulator (installed over v1.36.1 data, crash buffer cleared):
  - Hardware → subtitle "...Computed by the Rust core: ima_core 0.3.0 (Rust)."; Storage
    `PARTLY INTERNAL` 99% (free 508.0 MB of 510.0 MB, 5 files 2.9 MB, 2 files 1.2 MB
    internal); at start Dataset `Salesforce/wikitext` 1 of 16 files, 603.3 KB of 613.9 MB
    verified (0%).
  - Datasets → Add by ID `Salesforce/wikitext`: 16 distinct file rows of the tree parsed on
    device by the Rust core (`.gitattributes 1.1 KB [git]`, `README.md 10.2 KB [git]`,
    `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256]`, train shards
    148.6–149.8 MB); "Selected: 0 files · 0 B"; manifest "5 verified files · 2.9 MB ·
    0 duplicates".
  - Datasets → Add by ID `codeparrot/github-code` (2 pages, 1,132 files): rows in 5.1 s;
    Hardware after: `Dataset: codeparrot/github-code` "0 of 1132 files on disk · 0 B of
    301.72 GB verified (0%) · not gated" — page 2 (Link header) parsed by the Rust core too.
  - Settings → Check now before the release: `Up to date: v1.37.0 (latest release: v1.36.1).
    / Last check: 2026-12-26 13:53:32`; after the release: `Up to date: v1.37.0 (latest
    release: v1.37.0). / Last check: 2026-12-26 14:03:58`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: `HuggingFaceFW/fineweb` Inspect (more than 25 pages; did not finish within a
  117 s wait, loop capped at 20 pages); the gated-access path (`HfAuth.checkAccess` →
  `firstFile`, no token saved); arm64 device run; phone benchmark.

### v1.36.1 Audit fixes for Rust core step 2 (emulator API 37, x86_64, build 508)

- Rust host tests: `cargo test --release --offline --locked` in `appcore/` → 14 passed,
  0 failed on Windows (7 System checks + 7 hash/manifest; the Unix descriptor test is
  `#[cfg(unix)]`, so 15 tests exist on Unix hosts).
- New assertions: cap boundary (`"a".repeat(65_537)` → `manifest.sha256 is too large`;
  65,536 bytes → checked as a manifest, bad-line message), emoji bad line (60 UTF-16 code
  units, cut surrogate pair → U+FFFD), non-ASCII name refused, fd-closed check in
  `/proc/self/fd`.
- Android libraries rebuilt (NDK 28.2.13676358, aarch64 with NDK clang + llvm-ar):
  arm64-v8a 416,728 B (56 SHA-256 hash instructions, 19 JNI exports), x86_64 458,224 B.
- Build 508 (`:app:assembleRelease :app:testDebugUnitTest`): BUILD SUCCESSFUL in 4m 13s,
  0 warnings, 135 JVM tests in 19 classes, 0 failed. `CoreHashTest` 3 tests (cap and UTF-16
  assertions added through JNI). APK 12,239,889 B, SHA-256
  `11f39267f330184dd3e3f0699051c897403737c687d71cc924c56c21e59e864b`, versionCode 62,
  versionName 1.36.1, cert SHA-256 `ee3194a2…40853`.
- Emulator (installed over v1.36.0 data, crash buffer cleared):
  - Hardware → subtitle "...Computed by the Rust core: ima_core 0.2.1 (Rust)."; Storage
    `PARTLY INTERNAL` 99% (free 508.0 MB of 510.0 MB, 5 files 2.9 MB, 2 files 1.2 MB
    internal); Dataset `Salesforce/wikitext` 1 of 16 files, 603.3 KB of 613.9 MB verified
    (0%); token NOT SET; Vulkan probe only; OpenCL no loader; RAM used 1.82 GB of 3.82 GB.
  - Datasets → `Salesforce/wikitext` inspected (search field cleared and typed with the
    soft keyboard hidden), selected `wikitext-2-v1/validation-00000-of-00001.parquet`
    (603.3 KB, [LFS sha256]) and downloaded it to the microSD SAF folder: "Download finished:
    1/1 files verified → microSD (SDCARD)."; manifest "5 verified files · 2.9 MB ·
    0 duplicates".
  - Settings → Check now before the release: `Up to date: v1.36.1 (latest release: v1.36.0).
    / Last check: 2026-12-26 13:04:50`; after the release: `Up to date: v1.36.1 (latest
    release: v1.36.1). / Last check: 2026-12-26 13:25:58`.
  - 0 `iqmax`/FATAL lines in `logcat -b crash`.
- Not checked: the cap and UTF-16 rules through a checkpoint zip import on the emulator
  (covered in Rust and host JNI tests); the `Update.kt` APK hash path (no newer version
  available); arm64 device run; phone benchmark.

### v1.36.0 Rust migration step 2: SHA-256 hashing and checkpoint manifest verification (emulator API 37, x86_64, build 507)

* Host: `cargo test --release --locked` in `appcore/` → 14 passed, 0 failed (7 hash tests
  added: known SHA-256 vectors; empty file; trickling reader; `Interrupted` retry; read error;
  missing file and directory; descriptor ownership; valid/CRLF manifests; bad lines with UTF-16
  `take(60)`; duplicates; missing file; hash mismatch; blob sizes; empty `state.json`; engram
  magic; short engram file; constants).
* Android libraries rebuilt for `aarch64-linux-android` (with `CC_aarch64_linux_android` /
  `AR_aarch64_linux_android` set for `sha2-asm`) and `x86_64-linux-android` (NDK
  28.2.13676358, Android 29, `llvm-strip --strip-unneeded`): `libima_core.so` arm64-v8a
  416,840 B, x86_64 458,192 B; 19 `Java_com_iqmax_ima_CoreNative_*` exports each.
  `llvm-objdump -d`: 56 `sha256h`/`sha256su0`/`sha256su1` instructions in the arm64 library, 44
  `sha256rnds2`/`sha256msg1` instructions in the x86_64 library (the hardware backends are
  compiled in; runtime-detected).
* Host baseline (`tools/HashBench.java`, 64 MiB file `<temp>/ima-bench-64m.bin`, SHA-256
  `a271990038660ae044c9d479cc40f7c49602c732551943b85244b27b685d1687`): run 1 best 134.2 ms
  (500 MB/s), runs 2–3 best 124.1 ms / 123.8 ms (541–542 MB/s).
* Host Rust benchmark (`cargo run --release --example bench`): `sha256_file` 64 MiB 85.2–96.4 ms
  (696–788 MB/s); buffer sweep 64 KiB–1 MiB 79–104 ms (within noise, 64 KiB kept);
  `verify_manifest` of 67,222,364 bytes in six files 88.2–93.2 ms best across runs; a bad
  manifest line is rejected in 0.002 ms without reading files.
* Host JNI benchmark (`tools/CoreBench.java`): `sha256File` 64 MiB 90.0 / 93.0 / 100.7 ms (best
  90.0 ms, 746 MB/s; SHA-256 equal to the Java baseline); `verifyManifest` 88.2 / 93.8 / 89.6 ms
  (best 88.2 ms); JNI card refresh 49,509.6 ns (unchanged order, test payload with base level
  0). Earlier v1.35.1 numbers are in the step 1 section below.
* Host build 507 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`): BUILD
  SUCCESSFUL in 3m 55s, 0 warnings, 135 JVM tests in 19 classes, 0 failed (`CoreHashTest` 3,
  `StreamIdentityTest` 6, `SystemChecksTest` 6, the rest as in v1.35.1); `buildCoreHost` ran
  `cargo build --release --locked --lib`; packaged libraries: core 416,840 / 458,192 B, engine
  1,218,008 / 1,243,624 B and tokenizer 548,896 / 605,584 B unchanged; APK 12,239,749 bytes,
  SHA-256 `7f148360a5da270fa312da6007cd0fa9b22bc832bd0271e58e49b4d07c381fa1`, versionCode 61.
* Emulator (API 37, `x86_64`, build 507 over v1.35.1 data, crash buffer cleared): before the
  downloads, Hardware → System checks subtitle "Computed by the Rust core: ima_core 0.2.0
  (Rust)."; rows: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free
  508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are
  in internal app storage (download them again to move them to the microSD card)"), Dataset
  `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified
  (99%) · not gated"), token `NOT SET`, Vulkan `PROBE ONLY`, OpenCL `NO LOADER`, `App CPU`, RAM
  "used 1.80 GB of 3.82 GB · available 2.03 GB".
* Datasets → re-downloaded `Trelis/tiny-shakespeare/.gitignore` (8 B, [git]) to the microSD SAF
  folder: "Download finished: 1/1 files verified → microSD (SDCARD)." (Rust descriptor hash
  path).
* Datasets → Add by ID `Salesforce/wikitext`; selected the smallest LFS file
  `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB, [LFS sha256]); download to the
  microSD SAF folder: "Download finished: 1/1 files verified → microSD (SDCARD)." The batch
  counts a file as verified only when the SHA-256 of the SAF document (hashed by Rust
  `sha256_fd` from the detached descriptor) equals the Hugging Face LFS oid in the tree entry,
  so this confirms the on-device Rust SHA-256 of a 603 KB SAF document is correct. Manifest
  text: "5 verified files · 2.9 MB · 0 duplicates".
* Hardware after: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free
  508.0 MB of 510.0 MB (99% free) · stored datasets: 5 file(s) · 2.9 MB · 2 file(s) · 1.2 MB are
  in internal app storage (download them again to move them to the microSD card)"), Dataset
  `Dataset: Salesforce/wikitext` `0%` ("1 of 16 files on disk · 603.3 KB of 613.9 MB verified
  (0%) · not gated"), token `NOT SET`, RAM "used 1.81 GB of 3.82 GB · available 2.01 GB"; 0
  `iqmax`/FATAL lines in `logcat -b crash`.
* Updater: before publish `Up to date: v1.36.0 (latest release: v1.35.1). / Last check:
  2026-12-26 12:40:11`; after publish 12:42:11 still `latest release: v1.35.1` (endpoint lag);
  then `Up to date: v1.36.0 (latest release: v1.36.0). / Last check: 2026-12-26 12:43:14` (0
  FATAL).
* Not verified: benchmarks on the phone or on an arm64 device (host only); the ARM64 SHA-2
  hardware backend and the ARM64 software fallback at runtime; checkpoint archive import
  through the UI on the emulator (`verify_manifest` is tested in `cargo test` and
  `CoreHashTest`); a valid Hugging Face token on the device.

### v1.35.1 Audit fixes for the Rust core step 1 (emulator API 37, x86_64, build 506)

* Host: `cargo test --release` in `appcore/` → 7 passed, 0 failed (two `mask_token` assertions
  with emoji UTF-16 units and `version()` 0.1.1 added to `numbers_and_mask`; WARN/BAD/INFO base
  rows, `Level::from_ordinal`, `with_result` level/percent checks and unknown-status handling
  added to `token_row_and_result`). Android libraries `libima_core.so` rebuilt for
  `aarch64-linux-android` and `x86_64-linux-android` (NDK 28.2.13676358, Android 29, stripped):
  arm64-v8a 373,336 B, x86_64 408,720 B.
* Host build 506 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`): BUILD
  SUCCESSFUL in 3m 24s, 0 warnings, 132 JVM tests (18 classes), 0 failed; `buildCoreHost` ran
  `cargo build --release --locked --lib`; `SystemChecksTest` passed through the host DLL
  (including the new `withResult` level assertions in `tokenRowAndResult`). APK 12,193,737
  bytes, SHA-256
  `a9dbda6406bf60d6c5192549ee155898f12236780f9a2f2054f580793d3e023e`, versionCode 60;
  packaged libs: core 373,336 / 408,720 B, engine 1,218,008 / 1,243,624 B and tokenizer
  548,896 / 605,584 B unchanged.
* Emulator build 506, installed over v1.35.0 data; `adb logcat -b crash -c` first. State:
  Trelis/tiny-shakespeare inspected with `.gitignore` selected, manifest 4 verified files
  (2 on microSD, 2 in internal app storage), microSD SAF folder, online.
* Hardware → System checks subtitle "Computed by the Rust core: ima_core 0.1.1 (Rust)." (new
  library loaded on the device); rows: Storage target `PARTLY INTERNAL` 99% ("microSD card:
  microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) ·
  2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to
  the microSD card)"), Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk
  · 2.3 MB of 2.4 MB verified (99%) · not gated"), token `NOT SET` ("No token saved. …"),
  RAM "used 1.82 GB of 3.82 GB · available 2.00 GB".
* Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` → `Test token` →
  chip `REJECTED`, detail adds "Token rejected (HTTP 401). Check the token, or make a new read
  token on huggingface.co/settings/tokens." (base level now crosses into Rust `withResult`);
  Clear token → `NOT SET` without the gated line.
* 0 `iqmax` lines in `logcat -b crash`.
* Updater: before the release, installed v1.35.1 read `Up to date: v1.35.1 (latest release: v1.35.0). / Last check: 2026-12-26 12:00:16`; after publish, 2026-12-26 12:01:45 still
  `latest release: v1.35.0` (endpoint lag); then `Up to date: v1.35.1 (latest release: v1.35.1). / Last check: 2026-12-26 12:03:24`.
* Not verified: benchmarks on the phone (host only); the arm64 library on a device; a physical
  phone; a valid Hugging Face token / accepted dataset terms on the device (host-tested only);
  steps 2–5 of the migration.

### v1.35.0 Rust-first step 1: System checks in Rust (emulator API 37, x86_64, build 505)

* Host: `cargo test --release` in `appcore/` → 7 passed, 0 failed (host Windows x86_64, Rust
  1.100.1); `cargo build --release --lib --target aarch64-linux-android` and
  `--target x86_64-linux-android` with the NDK 28.2.13676358 clang wrappers succeeded and the
  libraries were stripped (`llvm-strip --strip-unneeded`).
* Host benchmark (`cargo run --release --example bench`, 1,000,000 iterations after 100,000
  warm-up): storage row 2,088.7 ns, dataset 1,569.6 ns, token 1,178.5 ns, `withResult`
  1,255.8 ns, Vulkan 250.0 ns, OpenCL 207.4 ns, CPU 745.4 ns, RAM 1,167.4 ns, card refresh
  (7 rows + 2 bar values) 7,937.2 ns. Through JNI from a small Java harness against the same
  host library (100,000 iterations after 20,000 warm-up): `percentOf` 65.2 ns, `bar` 90.3 ns,
  `maskToken` 3,008.7 ns, storage 9,189.2 ns, dataset 7,379.8 ns, token 9,588.4 ns,
  `withResult` 7,579.5 ns, Vulkan 6,219.9 ns, OpenCL 4,875.3 ns, CPU 4,707.6 ns, RAM
  5,734.8 ns, card 47,504.6 ns. Desktop only; no phone measurement.
* Host build 505 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`):
  final run BUILD SUCCESSFUL in 2m 30s, 0 warnings, 132 JVM tests (18 classes), 0 failed; the
  `buildCoreHost` task ran `cargo build --release --offline --lib` first and
  `SystemChecksTest` passed through the host DLL. Earlier runs of this version: (a) 4m 2s,
  132 tests, one Gradle deprecation warning (`registering(Exec::class)`); (b) 2m 10s, JDK 25
  test JVM restricted-method warning for `System.loadLibrary` (fixed in (d) with
  `--enable-native-access=ALL-UNNAMED` for Java 24+); (c) 2m 57s subtitle wording. APK
  12,193,217 bytes, SHA-256
  `4847b62c7e40e8f36446b2917ee0c14b96bcd833f6aaee710be5f8076786ae98`, versionCode 59;
  packaged libs: engine 1,218,008 B arm64-v8a / 1,243,624 B x86_64 (unchanged), tokenizer
  548,896 / 605,584 B (unchanged), core 372,872 / 408,112 B.
* Emulator build 505, installed over v1.34.1 data; `adb logcat -b crash -c` first. State:
  Trelis/tiny-shakespeare inspected with `.gitignore` selected, manifest 4 verified files
  (2 on microSD, 2 in internal app storage), microSD SAF folder, online.
* Hardware → System checks subtitle ends "Computed by the Rust core: ima_core 0.1.0 (Rust)."
  — the Rust library loaded and produced the rows on the device. Rows unchanged from v1.34.1:
  Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of
  510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in
  internal app storage (download them again to move them to the microSD card)"); Dataset
  `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified
  (99%) · not gated"); token `NOT SET`; `App CPU`; RAM `46%` / `46%` ("used 1.76 GB of
  3.82 GB · available 2.06 GB").
* Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` → `Test token` →
  chip `REJECTED`, detail adds "Token rejected (HTTP 401). Check the token, or make a new read
  token on huggingface.co/settings/tokens." (typed result crossed into Rust `with_result`);
  Clear token → `NOT SET` without the gated line.
* 0 `iqmax` lines in `logcat -b crash`.
* Updater: before the release, installed v1.35.0 read `Up to date: v1.35.0 (latest release: v1.34.1). / Last check: 2026-12-26 11:44:52`; after publish, 2026-12-26 11:46:51 still
  `latest release: v1.34.1` (endpoint lag); then `Up to date: v1.35.0 (latest release: v1.35.0). / Last check: 2026-12-26 11:48:35`.
* Not verified: benchmarks on the phone; the arm64 library on a device; a physical phone; GPU
  compute backends (emulator has no OpenCL; Vulkan is probe only); steps 2–5 of the migration.

### v1.34.1 Audit fixes for the System checks card (emulator API 37, x86_64, build 504)

* Host build 504 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`): first
  run 3m 26s, FAILED — 132 tests, 1 failed: `SystemChecksTest.storageTargets` (the new
  permission-lost case passed 1 internal file, 8 B in the test data, so the row correctly
  added " · 1 file(s) · 8 B are in internal app storage"); fixed the test data (0 files);
  rerun BUILD SUCCESSFUL in 1m 9s, 0 warnings, 132 tests (18 classes), 0 failed. APK
  11,818,876 bytes, SHA-256
  `366a9cf6b689e13f32498d2772913855ee299c9073aa329ef650c28a5d40a03c`, versionCode 58;
  packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Emulator build 504, installed over v1.34.0 data; `adb logcat -b crash -c` first. State:
  Trelis/tiny-shakespeare inspected with `.gitignore` selected, manifest 4 verified files
  (2 on microSD, 2 in internal app storage), microSD SAF folder, online.
* Fresh process → Hardware → System checks: Storage target `PARTLY INTERNAL` 99% ("microSD
  card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) ·
  2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to
  the microSD card)") — the v1.34.0 row said `MICROSD`; Dataset `Dataset:
  Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) ·
  not gated"); Hugging Face token `NOT SET` (no gated line); Vulkan GPU `PROBE ONLY`;
  OpenCL GPU `NO LOADER`; `App CPU` `8%` / `7%` ("7% of one core since the last refresh
  (Android 8+ blocks whole-device CPU load for apps)."); RAM `47%` / `47%` ("used 1.83 GB of
  3.82 GB · available 1.99 GB").
* Datasets → search field `lmsys/lmsys-chat-1m` → `Add by ID`: metadata "Revision:
  200748d9d3cddcc9d782887541057aca0b18c5da · License: (not declared in cardData) · Gated:
  auto", licence warning, listing 8 files (1.39 GB), `Selected: 0 files · 0 B`. Back to
  Hardware: Dataset `Dataset: lmsys/lmsys-chat-1m` `0%` ("0 of 8 files on disk · 0 B of 1.39 GB
  verified (0%) · gated: auto (a token may be needed)"); token row `NOT SET` adds "Inspected
  dataset lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether
  the token can open it."
* Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` with "Saved token
  hf_inva…n123 (app-private preferences, sent only to huggingface.co). Tap Test token to
  check it." and the same gated line → `Test token` → 2 s later the detail already shows the
  access result; chip `NO ACCESS` (warn colour), bar empty, detail adds "Access to the gated
  dataset: no access (HTTP 401). The token is invalid, or this account has not accepted the
  dataset's terms. Check the token, and accept the terms on the dataset's huggingface.co
  page." (the dataset tree listing is public; the one-byte ranged download request for
  `.gitattributes` with the dummy token answered 401).
* Settings → Clear token → Hardware `NOT SET` with the gated line; Datasets → Add by ID
  `Trelis/tiny-shakespeare` → listing restored, tick `.gitignore` → `Selected: 1 files · 8 B`;
  search field back to `fineweb` (saved results caption unchanged); Hardware: Dataset Trelis
  `99%` not gated, token `NOT SET` without the gated line.
* 0 `iqmax` lines in `logcat -b crash`.
* Updater: before the release, installed v1.34.1 read `Up to date: v1.34.1 (latest release: v1.34.0). / Last check: 2026-12-26 11:15:04`; after publish, 2026-12-26 11:17:06 still
  `latest release: v1.34.0` (endpoint lag); then `Up to date: v1.34.1 (latest release: v1.34.1). / Last check: 2026-12-26 11:17:49`.
* Not verified: a valid Hugging Face token or accepted dataset terms (the HTTP 200/307 access
  path is host-tested only; the device run proved the 401 `NO ACCESS` path); a physical
  phone; the arm64 library; GPU compute backends (emulator has no OpenCL; Vulkan is probe
  only); the free-space and dataset bars on a full microSD card; a permission-lost storage
  folder on the device; whole-device CPU load (not available to apps since Android 8).

### v1.34.0 Hardware System checks card (emulator API 37, x86_64, final build 503)

* Host build 503 (final for v1.34.0; `./gradlew --no-daemon :app:assembleRelease
  :app:testDebugUnitTest`): BUILD SUCCESSFUL in 2m 58s, 0 warnings, 129 tests (18 classes), 0
  failed. APK 11,808,172 bytes, SHA-256
  `e862274fa0b9c4b5d21197a4afeed04408b9c8cee14ec0d53973dac9b938f709`, versionCode 57; packaged
  libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B). Earlier builds of this version:
  3m 47s (127 tests), 3m 11s and 2m 53s (129 tests).
* Emulator final build, installed over v1.33.1 data; `adb logcat -b crash -c` first. State:
  Trelis/tiny-shakespeare inspected, manifest 4 verified files, microSD SAF folder, online.
* Hardware → System checks: Storage target `MICROSD` 99% ("microSD card: microSD (SDCARD) ·
  free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB"); Dataset
  `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified
  (99%) · not gated"); Hugging Face token `NOT SET` ("No token saved. Put a read token in
  Settings → Hugging Face access (field hf_…), tap Save token, then tap Test token here. Gated
  datasets (for example lmsys) need it."); Vulkan GPU `PROBE ONLY` 66% ("Vulkan loader: yes ·
  devices: 1 · Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no
  (probe only in v1; training and inference run on the CPU backend)."); OpenCL GPU `NO LOADER`
  ("OpenCL loader: no — this device has no OpenCL loader library."); CPU load `5%` / `8%`
  ("App CPU: 8% of one core since the last refresh (Android 8+ blocks whole-device CPU load
  for apps)."); RAM `45%` / `46%` ("used 1.78 GB of 3.82 GB · available 2.04 GB").
* Datasets tab: saved state restored, Trelis re-inspected → `Loaded 9 files for
  Trelis/tiny-shakespeare` (the listing saves the `DatasetSummary`); back to Hardware → the
  Dataset row above (before the first listing the row reads `Dataset` `NONE`).
* Settings → dummy token `hf_invalidtoken123` → Save token → Hardware row `SET` ("Saved token
  hf_inva…n123 (app-private preferences, sent only to huggingface.co). Tap Test token to check
  it."); tap `Test token` → chip `REJECTED` (warn colour), bar empty, detail adds "Token
  rejected (HTTP 401). Check the token, or make a new read token on
  huggingface.co/settings/tokens." (real whoami-v2 request from the device).
* Settings → Clear token → Hardware row back to `NOT SET`.
* 0 `iqmax` lines in `logcat -b crash`.
* Earlier builds of 1.34.0: build (a) 3m 47s showed the Vulkan name cut at 48 characters and
  CPU load "SAMPLING" for ever — the native telemetry sampler takes two samples only 120 ms
  apart (its own failure cause was not isolated), and the first `/proc/stat` sampler (1.5 s
  window) read nothing because Android 8+ blocks `/proc/stat` for apps with SELinux and hides
  the denial (`dontaudit untrusted_app_all proc_stat:file read`, issue 37140047; the second
  sampler showed this on the device); build (b) 3m 11s kept `SAMPLING`; build (c) 2m 53s
  showed `App CPU: 5%` and the dummy-token 401 path but kept the green `SET` chip after a
  rejected token; the final build (d) 2m 58s adds the `REJECTED` chip and was re-checked on the
  device.
* Updater: before the release, installed v1.34.0 read `Up to date: v1.34.0 (latest release: v1.33.1). / Last check: 2026-12-26 10:53:08`; after publish, 2026-12-26 10:54:12
  still `latest release: v1.33.1` (endpoint lag); then `Up to date: v1.34.0 (latest release: v1.34.0). / Last check: 2026-12-26 10:54:40`.
* Not verified: a physical phone; the arm64 library; a valid Hugging Face token (HTTP 200
  parsing is host-tested only); a gated dataset with access (the gated note is host-tested; the
  device showed "not gated" for Trelis only); GPU compute backends (emulator has no OpenCL;
  Vulkan is probe only); the free-space and dataset bars on a full microSD card; a
  permission-lost storage folder on the device; whole-device CPU load (not available to apps
  since Android 8).

### v1.33.1 Audit fixes for the Datasets download batch (emulator API 37, x86_64, build 502)

* Host build 502 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`): BUILD
  SUCCESSFUL in 3m 34s, 0 warnings, 117 tests (14 classes), 0 failed. APK 11,781,960 bytes,
  SHA-256 `bbdf9a3e…`, versionCode 56; packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a
  1,218,008 B).
* Emulator build 502, installed over v1.33.0 data; `adb logcat -b crash -c` first. State:
  Trelis/tiny-shakespeare with `.gitignore` selected, manifest 4 verified files, online.
* Fresh process → Datasets, scroll to the bottom: `Loaded 9 files for Trelis/tiny-shakespeare`,
  no download line, manifest `4 verified files · 2.3 MB · 0 duplicates`, `Selected: 1 files ·
  8 B`.
* Tick `train.csv` (`Selected: 2 files · 1.2 MB`), tap `Download selected`: the line shows
  `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`; a second tap 0.4 s later
  shows the toast `A download is already running`.
* Dashboard → Datasets (the batch finished while Dashboard was open), scroll to the bottom:
  `Download finished: 2/2 files verified → microSD (SDCARD).` above the manifest `4 verified
  files · 2.3 MB · 0 duplicates`.
* Untick `train.csv` (`Selected: 1 files · 8 B`); force-stop, relaunch → Datasets: no download
  line (new process), `Loaded 9 files…`, manifest `4 verified files · 2.3 MB · 0 duplicates`,
  `.gitignore` checked, `Selected: 1 files · 8 B`.
* 0 `iqmax` lines in `logcat -b crash` during the run.
* Updater: before the release, installed v1.33.1 read `Up to date: v1.33.1 (latest release: v1.33.0). / Last check: 2026-12-26 10:11:00`; after publish, 2026-12-26 10:13:59
  still `latest release: v1.33.0` (endpoint lag); then `Up to date: v1.33.1 (latest release: v1.33.1). / Last check: 2026-12-26 10:14:20`.
* Not verified: a physical phone; the arm64 library; a recreated activity during a batch (the
  application-context worker is by inspection and compile only); process death during a batch
  (resume from `.part` unchanged from earlier rounds); a storage-folder change during a batch;
  a failed file inside a batch on a device; progress after a tab switch while the batch is
  still running.

### v1.33.0 One Datasets download batch at a time with its own status line (emulator API 37, x86_64, build 501)

* Host build 501 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`): the
  first run was BUILD SUCCESSFUL in 3m 13s, 0 warnings, 117 tests (14 classes), 0 failed, but
  its download text shared the `Transfer status` line (see below). After the `downloadText`
  change the rerun was BUILD SUCCESSFUL in 3m 4s, 0 warnings, 117 tests (115 + `DownloadTextTest`
  2; 14 classes), 0 failed. APK 11,781,904 bytes, SHA-256 `a4d7af17…`, versionCode 55; packaged libs
  unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Emulator build 501, installed over v1.32.1 data; `adb logcat -b crash -c` first. State:
  saved results for `fineweb`, Trelis/tiny-shakespeare with `.gitignore` + `train.csv`
  selected, manifest 4 verified files (input.txt, test.csv, .gitignore, train.csv), online.
* Fresh process → Datasets, scroll to the bottom: status `Loaded 9 files for
  Trelis/tiny-shakespeare`, no download line (hidden until a batch runs in this process),
  manifest `4 verified files · 2.3 MB · 0 duplicates`.
* `Download selected` (2 files: `.gitignore` 8 B, `train.csv` 1.2 MB re-download): the line
  under the status shows `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`.
* Second tap on `Download selected` 0.4 s later: toast `A download is already running`; the
  batch is not restarted.
* Switch to Dashboard, wait 2 s, back to Datasets, scroll to the bottom: the download line
  shows `Download finished: 2/2 files verified → microSD (SDCARD).` above the manifest (the
  batch finished while Dashboard was open); manifest `4 verified files · 2.3 MB · 0
  duplicates` (input.txt, test.csv, .gitignore, train.csv).
* Untick `train.csv` (`Selected: 1 files · 8 B`); the download line stays.
* Force-stop, relaunch → Datasets, scroll to the bottom: `Loaded 9 files for
  Trelis/tiny-shakespeare`, no download line (new process), manifest `4 verified files · 2.3
  MB · 0 duplicates`, `.gitignore` checked, `Selected: 1 files · 8 B`.
* 0 `iqmax` lines in `logcat -b crash` during the whole run.
* Updater: before the release, installed v1.33.0 read `Up to date: v1.33.0 (latest release: v1.32.1). / Last check: 2026-12-26 09:52:48`; after publish, 2026-12-26 09:56:30
  still `latest release: v1.32.1` (endpoint lag); then `Up to date: v1.33.0 (latest release: v1.33.0). / Last check: 2026-12-26 09:58:29`.
* The first build of v1.33.0 put the download text on the shared `Transfer status` line; in the
  emulator run the restore note `Loaded 9 files for Trelis/tiny-shakespeare` replaced the
  finished line, so the batch got its own `downloadText` label and the same flow was repeated
  on the rerun build with the results above.
* Not verified: a physical phone; the arm64 library; the progress line after a tab switch while
  the batch is still running (the batch finished while Dashboard was open); a failed file
  inside a batch on a device (`Failed <path>: <error>` is host-tested in `DownloadTextTest`;
  the offline failure text was verified in v1.31.2); activity recreation during a batch; a
  batch with the microSD folder lost mid-run; internal-storage target.

### v1.32.1 Audit fixes for the saved Datasets search results (emulator API 37, x86_64, build 500)

* Host build 500 (`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`): BUILD
  SUCCESSFUL in 3m 57s, 0 warnings, 115 tests (13 classes), 0 failed (`DatasetsResultsTest`
  has the numeric-id drop row added to `fromSearchMapsRowsAndClamps`). APK 11,779,156 bytes,
  SHA-256 `3445f51b…`, versionCode 54; packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a
  1,218,008 B).
* Emulator build 500, installed over v1.32.0 data; `adb logcat -b crash -c` first. State: saved
  results for `fineweb` at 08:55, Trelis/tiny-shakespeare with `.gitignore` selected, online.
* Relaunch → Datasets, no swipes: the tab opens at the top on `Saved results for "fineweb" ·
  2026-12-26 08:55 — tap Search to refresh` with 14 rows above the fold.
* Scroll to the bottom: `Files (9)`, `.gitignore` checked, `Selected: 1 files · 8 B`, `Loaded
  9 files for Trelis/tiny-shakespeare`.
* Scroll to the top, tap Search online: live result rows, no caption, counts unchanged
  (`anisolai/fineweb-tokenized ↓990558 · ♥25`, `HuggingFaceFW/fineweb-edu ↓815743 · ♥1540`, …);
  the saved results are replaced (new time 09:21).
* 0 `iqmax` lines in `logcat -b crash` during the run.
* Updater: before the release, installed v1.32.1 read `Up to date: v1.32.1 (latest release: v1.32.0). / Last check: 2026-12-26 09:19:29`; after publish 09:23:23 still
  `latest release: v1.32.0` (endpoint lag); then `Up to date: v1.32.1 (latest release: v1.32.1). / Last check: 2026-12-26 09:24:19`.
* Not verified: a physical phone; the arm64 library; the scroll of a fresh Inspect on a device
  after this change (`scroll` defaults to true; the restore scroll without saved results was
  verified in v1.31.0–v1.32.0); a live search count above 2^31 on a device (host test only;
  real API counts are far below the limit); offline flows again (code unchanged, verified in
  v1.32.0).

### v1.32.0 Remembered Datasets search results (emulator API 37, x86_64, build 499)

* Host build 499: the first run failed 2 of the new `DatasetsResultsTest` expectations
  (`JSONObject.optInt` returned 0 for a `Long`/`BigDecimal` count in the host `org.json`).
  `intOf` now reads any JSON number through `Double` and clamps it to `0..MAX_COUNT`; the
  rerun `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` was BUILD
  SUCCESSFUL in 2m 22s, 0 warnings, 115 tests (13 classes: ConfigSplitIndexTest 9 +
  DatasetsFormTest 5 + DatasetsResultsTest 3 + ExperimentDefsTest 5 + ExperimentFormTest 4 +
  NetErrorTest 2 + PrototypeStoreTest 10 + PrototypeTextTest 54 + RestoreIndexTest 4 +
  StreamIdentityTest 6 + TrainingExtrasTest 5 + TrainingFormTest 5 + VocabularyFormTest 3), 0
  failed. APK 11,779,452 bytes, SHA-256 `e36e8f72…`, versionCode 53, packaged libs unchanged
  (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Emulator build 499, installed over v1.31.2 data; `adb logcat -b crash -c` first. Datasets
  tab, Search `fineweb` online: the result list (limit 20; 14 rows visible above the fold) starts
  with `anisolai/fineweb-tokenized ↓990558 · ♥25`,
  `HuggingFaceFW/fineweb-edu ↓815743 · ♥1540`, …), no caption.
* Relaunch → Datasets: the saved rows are shown again with `Saved results for "fineweb" ·
  2026-12-26 08:55 — tap Search to refresh`; the saved dataset was restored (`.gitignore`
  checked, `Selected: 1 files · 8 B`). The restore scrolls to the dataset card; the saved rows
  are at the top of the tab.
* `cmd connectivity airplane-mode enable` (ping `unknown host huggingface.co`), relaunch →
  Datasets: the saved rows are visible offline with the caption; no crash.
* Offline Search: `No results or network unavailable.`; relaunch offline → the saved rows are
  shown again (the empty search did not erase them); no crash.
* `cmd connectivity airplane-mode disable` (ping ok), relaunch → Datasets: saved rows at the
  top; `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files ·
  8 B`.
* 0 `iqmax` lines in `logcat -b crash` during the whole run.
* Updater: before the release, installed v1.32.0 read `Up to date: v1.32.0 (latest release: v1.31.2). / Last check: 2026-12-26 09:01:45`; after publish `Up to date: v1.32.0 (latest release: v1.32.0). / Last check: 2026-12-26 09:05:42`.
* Not verified: a physical phone; the arm64 library; an Inspect tap on a saved result row
  offline (the same Inspect as the catalogue; offline Inspect shows the network message,
  verified in v1.31.1); a search with zero real hits online (offline empty result verified);
  activity recreation; malformed stored `datasets_results_json` on a device (host tests only);
  a saved path dropped by `keepListed` on a device.

### v1.31.2 One network error text for all Datasets requests (emulator API 37, x86_64, build 498)

* Host build 498: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 20s, 0 warnings, 112 tests (12 classes: ConfigSplitIndexTest 9 + DatasetsFormTest
  5 + ExperimentDefsTest 5 + ExperimentFormTest 4 + NetErrorTest 2 + PrototypeStoreTest 10 +
  PrototypeTextTest 54 + RestoreIndexTest 4 + StreamIdentityTest 6 + TrainingExtrasTest 5 +
  TrainingFormTest 5 + VocabularyFormTest 3), 0 failed. APK 11,772,180 bytes, SHA-256
  `f54d8976…`, versionCode 52, packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Findings from the v1.31.1 audit applied: `Download selected` reported the raw exception text
  offline instead of the network message; `Datasets.get()` caught every `Throwable` and did not
  disconnect after an exception; the splits `get()` was wrapped in a second `runCatching`; the
  README v1.31.0 row still said `0 app crashes` without the online qualifier.
* Emulator build 498, installed over v1.31.1 data; `adb logcat -b crash -c` first. Online
  relaunch → Datasets tab: `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked,
  `Selected: 1 files · 8 B`.
* `cmd connectivity airplane-mode enable` (ping `unknown host huggingface.co`), then `Download
  selected` for `.gitignore`: the status card showed `Download finished: 0/1 files verified →
  microSD (SDCARD).` and the app stayed up (0 `iqmax` crash lines). The interim `Failed
  .gitignore: network unavailable (no connection or timeout)` line is replaced by the summary at
  once; the mapping itself is covered by `NetErrorTest` and the error comes from
  `NetError.text`.
* Offline relaunch → Datasets tab: `Trelis/tiny-shakespeare: network unavailable (no connection
  or timeout)`; no crash (the new `IOException`-only catch path).
* `cmd connectivity airplane-mode disable` (ping ok), relaunch → Datasets tab: `Loaded 9 files
  for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`.
* 0 `iqmax` lines in `logcat -b crash` during the whole run.
* Updater: before the release, installed v1.31.2 read `Up to date: v1.31.2 (latest release: v1.31.1). / Last check: 2026-12-26 08:35:14`; after publish,
  08:37:37 still `latest release: v1.31.1` (endpoint lag); then `Up to date: v1.31.2 (latest release: v1.31.2). / Last check: 2026-12-26 08:39:48`.
* Not verified: a physical phone; the arm64 library; an offline `Download selected` error line
  captured on screen; a slow connect timeout; a tree fetch failing between metadata and tree
  (same `get()` path); activity recreation; a microSD key missing at launch; a saved path dropped
  by `keepListed` on a device (host tests only).

### v1.31.1 Offline Datasets requests return an error instead of closing the app (emulator API 37, x86_64, build 497)

* Host build 497: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 18s, 0 warnings, 110 tests (11 classes: ConfigSplitIndexTest 9 + DatasetsFormTest
  5 + ExperimentDefsTest 5 + ExperimentFormTest 4 + PrototypeStoreTest 10 + PrototypeTextTest 54
  + RestoreIndexTest 4 + StreamIdentityTest 6 + TrainingExtrasTest 5 + TrainingFormTest 5 +
  VocabularyFormTest 3), 0 failed. APK 11,771,752 bytes, SHA-256 `0ba0b7da…`, versionCode 51,
  packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* The v1.31.0 audit found that opening the Datasets tab offline closed the app (reproduced
  twice: `FATAL EXCEPTION: Thread-3`, `UnknownHostException` from `Datasets.get()` during the
  automatic restore; the same path existed for offline Search and Inspect).
* Emulator build 497, installed over v1.31.0 data; `adb logcat -b crash -c` first. The emulator
  host was low on free memory and the emulator became very slow ("isn't responding" dialogs
  for the launcher and System UI). The emulator was rebooted, animations were set to 0 and
  `settings put global hide_error_dialogs 1` was set on the emulator so error dialogs did not
  block the taps. Network off with `cmd connectivity airplane-mode enable` (ping:
  `unknown host huggingface.co`).
* Offline relaunch → Datasets tab: no crash; the status card showed `Trelis/tiny-shakespeare:
  network unavailable (no connection or timeout)`; the search field showed the saved query
  `fineweb`. A second offline relaunch showed the same status, no crash.
* Offline Search (`fineweb`): `No results or network unavailable.`; no crash.
* Offline fresh `Inspect` on `HuggingFaceFW/fineweb`: `HuggingFaceFW/fineweb: network
  unavailable (no connection or timeout)`; no crash. (A fresh Inspect clears the saved
  selection and saves the new dataset id, as in v1.31.0.)
* Network back on (`cmd connectivity airplane-mode disable`, ping ok), relaunch → Datasets:
  `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`:
  the saved selection had survived the offline period and the failed restores.
* Online fresh `Inspect` on `Trelis/tiny-shakespeare`: `Loaded 9 files`, `Selected: 0 files ·
  0 B`; checked `.gitignore` → `Selected: 1 files · 8 B`; after a relaunch `.gitignore`
  checked, `Selected: 1 files · 8 B`, `Loaded 9 files for Trelis/tiny-shakespeare`.
* 0 `iqmax` lines in `logcat -b crash` during the whole run.
* Updater: before the release, installed v1.31.1 read `Up to date: v1.31.1 (latest release: v1.31.0). / Last check: 2026-12-26 08:10:49`; after publish,
  08:12:28 still `latest release: v1.31.0` (endpoint lag); then `Up to date: v1.31.1 (latest release: v1.31.1). / Last check: 2026-12-26 08:13:20`.
* Not verified: a physical phone; the arm64 library; activity recreation; a microSD key missing
  at launch; malformed stored JSON on a device (host tests only); a saved path dropped by
  `keepListed` on a device (host test only); a slow or partial network failure (the offline
  test fails fast with no route; a long connect timeout was not exercised).

### v1.31.0 Remembered Datasets query, inspected dataset and selected files (emulator API 37, x86_64, build 496)

* Host build 496: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 36s, 0 warnings, 109 tests (11 classes: ConfigSplitIndexTest 9 + DatasetsFormTest
  4 + ExperimentDefsTest 5 + ExperimentFormTest 4 + PrototypeStoreTest 10 + PrototypeTextTest 54
  + RestoreIndexTest 4 + StreamIdentityTest 6 + TrainingExtrasTest 5 + TrainingFormTest 5 +
  VocabularyFormTest 3), 0 failed. APK 11,771,032 bytes, SHA-256 `8c5a907a…`, versionCode 50,
  packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Emulator build 496, installed over v1.30.2 data. Datasets tab: `Inspect` on the catalogue
  entry `Trelis/tiny-shakespeare` → `Loaded 9 files for Trelis/tiny-shakespeare`; file rows
  `.gitignore`, `download.py`, `README.md`, `LICENSE`, `create_dataset.py`, `.gitattributes`,
  `test.csv`, `input.txt`, `train.csv`. Checked `download.py` (401 B): `Selected: 1 files ·
  401 B`. Search field typed `fineweb`.
* Dashboard → Datasets: the dataset was inspected again (`Fetching metadata…` then `Loaded 9
  files for Trelis/tiny-shakespeare`), `download.py` checked, `Selected: 1 files · 401 B`.
  After a force-stop and relaunch: the same restored state (dataset loaded, `download.py`
  checked, `Selected: 1 files · 401 B`).
* `Clear`: `Selected: 0 files · 0 B`, every box unchecked; after a relaunch the dataset was
  restored with no box checked.
* Checked `.gitignore` (8 B): `Selected: 1 files · 8 B`; after a relaunch `.gitignore` checked,
  `Selected: 1 files · 8 B`, `Revision: 2225a5674b252d623cfb151ef099d179629c2f49` card shown, and
  the search field showed `fineweb` at the top of the tab.
* 0 app crashes online: `logcat -b crash` has no `iqmax` lines; two entries are old `uiautomator`
  helper crashes, not the app. (The v1.31.0 audit then found that the Datasets restore offline
  closes the app; fixed and verified offline in v1.31.1.)
* Updater: before the release, installed v1.31.0 read `Up to date: v1.31.0 (latest release:
  v1.30.2)` (07:17:23); 26 s after publish (07:19:47) still `latest release: v1.30.2` (endpoint
  lag); then `Up to date: v1.31.0 (latest release: v1.31.0). / Last check: 2026-12-26 07:20:45`.
* Not verified: a physical phone; the arm64 library; the Datasets restore when the network is
  unavailable at tab open — the v1.31.0 audit then reproduced this as an app crash
  (`FATAL EXCEPTION: Thread-3`; `Datasets.get()` let `UnknownHostException` escape), fixed and
  verified offline in v1.31.1; a restored path that is not among the 60 smallest files on a
  device (the `retainAll` code was not host-tested in v1.31.0; moved to `DatasetsForm.keepListed`
  and host-tested in v1.31.1); activity recreation; a microSD key missing at launch; malformed
  stored JSON on a device (host tests only).

### v1.30.2 Honesty cleanup (no-op spinner guard removed, imported stream selected by key) (emulator API 37, x86_64, build 495)

* Host build 495: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 49s, 0 warnings, 105 tests (10 classes: 9 + 5 + 4 + 10 + 54 + 4 + 6 + 5 + 5 +
  3), 0 failed. APK 11,765,560 bytes, SHA-256 `c5059273…`, versionCode 49, packaged libs unchanged
  (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* The v1.30.1 position guard was dead code: `AdapterView.fireOnSelected()` passes
  `getSelectedItemPosition()` as the position, the same value as `Spinner.selectedItemPosition`.
  It is removed; the loading guard and `select(idx)` after the adapter swap remain.
* Emulator build 495, installed over v1.30.1 data. Fresh raw tokenization: a 165-byte raw file
  `ima_probe.txt` was pushed to `/sdcard/Android/data/com.iqmax.ima/files/raw/`; Training →
  `Tokenize raw file…` → `[internal] ima_probe.txt (165 B)`; after tokenization the token-stream
  spinner showed `[microSD] ima_probe.txt_57363.tokens (344 B · ~86 tokens)` (output on the
  removable storage target, key = SAF URI); it was still selected after a force-stop and
  relaunch (saved key restored). Stream then set back to `[internal] input.txt_82186.tokens`,
  kept after a relaunch.
* Prompt over 2048 characters: prompt field typed up to 2095 characters (`adb shell input text`
  delivers characters in lossy bursts; the field length was read back between batches: 62 → 139
  → 224 → ... → 1901 → 2095), `Generate` tapped: the prompt field then showed 2048 characters
  (clamped write-back; `completion:` text was not captured by the dump because the label sat
  below the visible area — the write-back runs after the generation call). The prompt was cleared
  (`input keycombination 113 29` then DEL; length 0) and set back to `Hello_IMA_trainer`.
* After a relaunch: token stream `[internal] input.txt_82186.tokens`, prompt `Hello_IMA_trainer`,
  `Sentence`, `Code`, length `12`, max chunks `4`; vocabulary source `[internal] input.txt
  (1.1 MB)`; probe raw file deleted and `Rescan sources` kept `input.txt`. 0 app crashes (two old
  `uiautomator` helper crashes, not the app).
* Updater: before the release, installed v1.30.2 read `Up to date: v1.30.2 (latest release:
  v1.30.1)` (06:55:57); after `Up to date: v1.30.2 (latest release: v1.30.2). / Last check: 2026-12-26 07:01:41`.
* Not verified: a physical phone; the arm64 library; `Import .tokens via SAF` selecting the
  imported stream on a device (import picker not driven); activity recreation; a microSD key
  missing at launch; malformed stored JSON on a device (host tests only).

### v1.30.1 Audit follow-ups (token stream key, label owners, clamped write-back, PrefsJson) (emulator API 37, x86_64, build 494)

* Host build 494: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 31s, 0 warnings, 105 tests (ConfigSplitIndexTest 9 + ExperimentDefsTest 5 +
  ExperimentFormTest 4 + PrototypeStoreTest 10 + PrototypeTextTest 54 + RestoreIndexTest 4 +
  StreamIdentityTest 6 + TrainingExtrasTest 5 + TrainingFormTest 5 + VocabularyFormTest 3), 0
  failed. APK 11,765,728 bytes, SHA-256 `1becc4ea…`, versionCode 48, packaged libs unchanged
  (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Emulator build 494, installed over v1.30.0 data. Training tab restored: prompt
  `Hello_IMA_trainer`, `Sentence`, `Code`, length `12`, max chunks `4`.
* Typed `0` in the generation length, then `Generate`: completion shown, `tokens: 2053` (one
  id), `vocab mask: [16, 11262) (byte tokens + merges)`, `all ids inside mask: true`, `scope:
  sentence`, `draft checks: 1 · accepted: 0`, `stopped by boundary: false`, `1104 ms`; the
  length field then showed `1` (clamped write-back). Length set back to `12`, max chunks back to
  `4`; both kept after a relaunch.
* Vocabulary source switch: a 165-byte file `ima_probe.txt` was pushed to the app's external
  `raw` folder (`/sdcard/Android/data/com.iqmax.ima/files/raw/`); `Rescan sources` then listed
  `[internal] ima_probe.txt (165 B)`; selected it (before: `[internal] input.txt (1.1 MB)`) —
  kept after Dashboard → Vocabulary and after a force-stop and relaunch. Then the probe file
  was deleted: after `Rescan sources` the source fell back to `[internal] input.txt (1.1 MB)`,
  also after a relaunch (saved key now that file).
* 0 app crashes: `logcat -b crash` has no `iqmax` lines; two entries are `uiautomator` helper
  crashes, not the app.
* Updater: before the release, installed v1.30.1 read `Up to date: v1.30.1 (latest release:
  v1.30.0)` (05:59:50); 38 s after publish (06:03:28) `Up to date: v1.30.1 (latest release:
  v1.30.1)`.
* Not verified: a physical phone; the arm64 library; the `tokenizeRaw` key fix on a device (no
  fresh raw tokenization was run); the prompt-over-2048 write-back on a device (host clamp test
  only); activity recreation; a microSD key missing at launch; malformed stored JSON on a
  device (host tests only).
  (The raw tokenization and prompt-over-2048 device gaps were closed in the v1.30.2 run, build
  495.)

### v1.30.0 Remembered Training generation inputs, token stream and Vocabulary sample budget (emulator API 37, x86_64, build 493)

* Host build 493: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 51s, 0 warnings, 104 tests (9 + 54 + 10 + 6 + 5 + 5 + 4 + 4 + 4 + 3), 0 failed.
  APK 11,764,592 bytes, SHA-256 `af028b5b…`, versionCode 47, packaged libs unchanged.
* Emulator build 493, installed over v1.29.1 data. Vocabulary tab: sample budget showed
  `32 MB`; set to `64 MB` — kept after a force-stop and relaunch; set back to `32 MB`. (One raw
  source is listed, so switching the source was not exercised.)
* Training tab: started with token stream `[internal] test.csv_95402.tokens (204.5 KB · ~52347
  tokens)`, prompt `The quick brown fox`, scope `Auto`, domain `General`, length `8`. Edited to
  `[internal] input.txt_82186.tokens (1.8 MB · ~480812 tokens)`, prompt `Hello_IMA_trainer`,
  `Sentence`, `Code`, `12` — kept after Dashboard → Training and after a force-stop and relaunch.
* `Generate` on the relaunched app with the restored inputs: completion shown, `tokens:` 12 ids,
  `vocab mask: [16, 11262) (byte tokens + merges)`, `all ids inside mask: true`, `scope:
  sentence`, `draft checks: 12 · accepted: 0`, `1536 ms`, no error. Fresh untrained session: the
  text is not a quality result.
* 0 app crashes: `logcat -b crash` has no `iqmax` lines; two entries are `uiautomator` helper
  crashes (03:22:47 and 05:21:01, the second from two UI dumps overlapping), not the app.
* Updater: before the release, installed v1.30.0 read `Up to date: v1.30.0 (latest release:
  v1.29.1)` (05:27:31); 27 s after publish (05:30:50) `Up to date: v1.30.0 (latest release:
  v1.30.0)`.
* Not verified: a physical phone; the arm64 library; switching the Vocabulary raw source on a
  device (one source listed); the deleted-file fallback in the pickers on a device (the
  `restoreIndex` rule is host-tested); activity recreation; a microSD key missing at launch; the
  generation length clamp with a typed value outside 1..64 on a device (host tests only).

### v1.29.1 Audit follow-ups (restoreIndex in pure Kotlin, docs made exact) (emulator API 37, x86_64, build 492)

* Host build 492: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 4m 46s, 0 warnings, 97 tests (9 + 54 + 10 + 6 + 5 + 5 + 4 + 4), 0 failed. APK
  11,752,884 bytes, SHA-256 `6606e960…`, versionCode 46, packaged libs unchanged.
* Emulator build 492, installed over v1.29.0 data: Experiments restored the saved setup by file
  key at launch — experiment 12, chunks 1, tokens per chunk 8, file A `input.txt_82186.tokens`,
  file B `test.csv_95402.tokens`. Chunks set to `3`: kept after Dashboard → Experiments and after
  a force-stop and relaunch (with the same files), then set back to `1`. 0 app crashes.
* Updater: before the release, installed v1.29.1 read `Up to date: v1.29.1 (latest release:
  v1.29.0)` (05:05:25); 34 s after publish (05:06:40) still `latest release: v1.29.0`; later
  `Up to date: v1.29.1 (latest release: v1.29.1)` (see the release body).
* Not verified: a physical phone; the arm64 library; the deleted-file fallback in the pickers on
  a device (the rule is host-tested in `RestoreIndexTest`); activity recreation; a microSD file
  key missing at launch.

### v1.29.0 Remembered Experiments setup, catalog split (emulator API 37, x86_64, build 491)

* Host build 491: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 32s, 0 warnings, 93 tests (`ConfigSplitIndexTest` 9 + `ExperimentDefsTest` 5 +
  `ExperimentFormTest` 4 + `PrototypeTextTest` 54 + `PrototypeStoreTest` 10 + `StreamIdentityTest` 6
  + `TrainingFormTest` 5), 0 failed. APK 11,752,564 bytes, SHA-256 `6ebdf278…`, versionCode 45,
  packaged libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B).
* Emulator build 491, installed over v1.28.1 data: Experiments setup on first open — experiment 1
  (`1. Recurrent vs non-recurrent`), 4 chunks, 16 tokens per chunk, file A and B
  `[internal] test.csv_95402.tokens (52347 tokens)`.
* Edited to experiment 12 (`12. IMA-Diode vs IMA-PBF vs IMA-SGDAT`), 8 chunks, 24 tokens per
  chunk — kept after a tab switch (Dashboard → Experiments) and after a force-stop and relaunch.
* Smoke run: experiment 12, 1 chunk × 8 tokens per arm (3 arms, 24 tokens), started from the
  restored setup; `Finished: done · IMA-Diode vs IMA-PBF vs IMA-SGDAT` after 19 s; new result
  `#12 IMA-Diode vs IMA-PBF vs IMA-SGDAT · 2026-12-26 04:37 · done`, `files:
  A=test.csv_95402.tokens B=test.csv_95402.tokens · budget 1×8`; arms (full-vocab loss / next /
  MTP): IMA-Diode 17.5796 / 13.8147 / 6.0132; IMA-PBF 16.4977 / 12.8433 / 5.9846; IMA-SGDAT
  17.4336 / 13.6385 / 5.9125; top-1 0.0% for IMA-Diode; cycles 4.00. Tiny budget: a smoke test
  of the saved setup and the runner, not a model comparison. The result card read the same after
  a relaunch, and the setup after the relaunch was experiment 12, 1 chunk, 8 tokens per chunk.
* File A changed to `[internal] input.txt_82186.tokens (480812 tokens)` (second popup item; the
  popup items are `CheckedTextView` rows) — kept after a tab switch and after a relaunch, file B
  stayed `test.csv_95402.tokens`.
* 0 app crashes (`logcat -b crash`: no `iqmax` lines; only the old `uiautomator` helper crash of
  03:22:47).
* Updater: before the release, installed v1.29.0 read `Up to date: v1.29.0 (latest release:
  v1.28.1)` (04:41:53); 30 s after publish (04:43:48) `/releases/latest` still returned v1.28.1;
  04:45:34 `Up to date: v1.29.0 (latest release: v1.29.0)` (last check 04:45:34).
* Not verified: a physical phone; the arm64 library; the microSD entries of the Experiments file
  popups (not in the first popup page); a saved file that was deleted (the fallback rule is
  host-tested in `RestoreIndexTest` since v1.29.1; not exercised on a device); activity
  recreation; a malformed stored `exp_form_json` on a device.

### v1.28.1 Audit follow-ups (domain-value form, configJson owner, Reset defaults) (emulator API 37, x86_64, build 490)

* Host build 490: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 41s, 0 warnings, 84 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 54,
  `PrototypeStoreTest` 10, `StreamIdentityTest` 6, `TrainingFormTest` 5), 0 failed. APK
  11,744,376 B, sha256 `4ac726f1d7aa477190c1491127fb907237d779287edf01345aaea2cf04dabefc`,
  versionName 1.28.1, versionCode 44; packaged native libraries unchanged (x86_64 1,243,624 B,
  arm64-v8a 1,218,008 B).
* Device, build 490 installed over v1.28.0 data. Start form: `IMA-Diode`, `1.0× (default)`, chunk
  tokens `16`, max chunks `4`, cycles `2`, checkpoint every `2`, all 8 switches on (defaults from
  the v1.28.0 run).
* Edits saved at once (`EDITED`): optimizer `IMA-PBF`, fixed cycles `3`, checkpoint every `8`,
  max chunks `2`; the same values after Dashboard → Training and after a force-stop/relaunch
  (`AFTER_TAB_SWITCH`, `AFTER_RELAUNCH`) — the cycles and checkpoint spinner save paths are now
  exercised on a device.
* Run from the restored form: `Start training` with 2 chunks × 16 tokens = 32 tokens, IMA-PBF,
  checkpoint every 8 (only at the end), started through `TrainingForm.configJson`; Checkpoints
  tab: `RUN_1226_040757` · `2026-12-26 04:08` · 64.1 MB · `optimizer: IMA-PBF · tokens: 32 ·
  steps: 32 / last NLL: 13.8354 · cycles(last): 4 · flips: 4716232`, `VALID LAYOUT`.
* Max chunks `0`: typed and saved; after a tab switch the form read max `0` with `IMA-PBF`, `16`,
  cycles `3`, ckpt `8` (`MAX_ZERO_AFTER_TAB`); a 0 = all-available run was not started.
* `Reset defaults` pressed: form read `IMA-Diode`, `1.0× (default)`, `16`, `4`, `2`, `2`, 8
  switches on (`AFTER_RESET`), the same after a force-stop/relaunch (`DEFAULTS_AFTER_RELAUNCH`).
* `Apply config` pressed on the defaults: form unchanged, no crash (`AFTER_APPLY`).
* Dashboard budget dropdown: `Quick: 32 chunks × 16 tokens (512 tokens)`, `Standard: 128 chunks ×
  16 tokens (2,048 tokens) · learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192 tokens) ·
  learning rate ×0.5`; Quick re-picked.
* 0 app crashes: the crash buffer holds only the `uiautomator` helper crash of 03:22:47 (no line
  names `iqmax`).
* Updater: before `Up to date: v1.28.1 (latest release: v1.28.0). / Last check: 2026-12-26
  04:11:29`; 04:14:13 (37 s after the 04:13:36 publish) still `latest release: v1.28.0`; 04:15:23
  `Up to date: v1.28.1 (latest release: v1.28.1). / Last check: 2026-12-26 04:15:23`; release
  v1.28.1 id 498376258 published 12:13:36Z, asset `IMA-Trainer-1.28.1.apk` 11,744,376 B, digest
  `sha256:4ac726f1…`.
* Record correction: the 192-token run `RUN_1226_032715` and the first form restore happened on
  build 488 (v1.28.0), not build 489; corrected in CHANGELOG, PROJECT_STATUS, DEVELOPMENT_LOG
  and the v1.28.0 release body.
* Not run: a run with max chunks 0; a malformed stored `train_form_json` on a device (host tests
  only); toasts are not read (not in the UI dump); a Dashboard Standard run at 1.0.

### v1.28.0 Remembered Training configuration and single budget table (emulator API 37, x86_64, build 489)

* Host build 489: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 28s, 0 warnings, 83 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 54,
  `PrototypeStoreTest` 10, `StreamIdentityTest` 6, `TrainingFormTest` 4), 0 failed. APK
  11,744,636 B, sha256 `6fa6c0e76b803ddd805f0ff56d908168000e8b1d46dfb6e5bdcdc3c3d0016192`,
  versionName 1.28.0, versionCode 43; packaged native libraries unchanged (x86_64 1,243,624 B,
  arm64-v8a 1,218,008 B). Build 488 (first v1.28.0 build with the training form): first run
  3m 34s failed only `TrainingFormTest.outOfRangeValuesClampOrFallBackPerField` (wrong test
  expectation for the checkpoint default index); fixed, rerun BUILD SUCCESSFUL in 1m 2s,
  0 warnings, 83 tests, 0 failed. Build 489 adds `PrototypeFormat.autoBudgetLabel` (`Locale.US`
  grouping) and three label asserts; the build-488 device run had shown `(2048 tokens)` without
  the comma.
* Device, build 489 installed over v1.27.1 data: Dashboard budget dropdown:
  `Quick: 32 chunks × 16 tokens (512 tokens)`, `Standard: 128 chunks × 16 tokens (2,048 tokens) ·
  learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192 tokens) · learning rate ×0.5`; the
  current budget (Quick) was re-picked without change.
* Training tab, form restored after install and relaunch (`PERSISTED_ON_489`): `IMA-SGDAT`,
  `1.0× (default)`, chunk tokens `32`, max chunks `6`, fixed cycles `2`, checkpoint every `2`;
  all 8 switches checked (the values saved during the build-488 script run: optimizer, chunk,
  max chunks `6`; the other fields were never changed from their defaults).
* Switch changes saved at once: `Engram hashed n-grams (48M)` and `Strict binary KV cache (off =
  FP reference)` → unchecked (`checked="false"` in the dump); after Dashboard → Training and
  after a force-stop/relaunch the form read `IMA-SGDAT`, `1.0× (default)`, `32`, `6`, `2`, `2`,
  the two switches off and the other 6 on.
* Run from the restored form (build 488, started 03:27:15 from `AFTER_RELAUNCH` state: IMA-SGDAT,
  32 tokens, max 6, every 2 chunks, binary KV): foreground service 03:27:15–03:28:21 (66 s),
  checkpoint `RUN_1226_032715` on the Checkpoints tab: `optimizer: IMA-SGDAT · tokens: 192 ·
  steps: 192 / last NLL: 13.8263 · cycles(last): 1 · flips: 31996640`, 64.1 MB, `VALID LAYOUT`
  (192 = 6 chunks × 32 tokens).
* Defaults restored through the UI: `IMA-Diode`, `1.0× (default)`, `16`, `4`, `2`, `2`, all 8
  switches on; same values after a tab switch (`DEFAULTS_AFTER_TAB`).
* 0 app crashes (`FATAL: []`; the crash buffer holds one `uiautomator` process crash at 03:22:47,
  "UiAutomationService already registered", from two overlapping UI dumps, not the app).
* Updater: before publish `Up to date: v1.28.0 (latest release: v1.27.1). / Last check:
  2026-12-26 03:38:15`; after publish `Up to date: v1.28.0 (latest release: v1.28.0). / Last
  check: 2026-12-26 03:45:37`; release v1.28.0 id 498352707 published 11:45:08Z, asset
  `IMA-Trainer-1.28.0.apk` 11,744,636 B, digest `sha256:6fa6c0e7…`.
* Not run in this round: a Dashboard automatic run (automatic prototype code path unchanged
  except the label builder), a Training run on build 489 (the same form code as build 488 ran
  192 tokens), the `Apply config` / `Save as default` buttons and the `Saved as default` toast
  (toasts are not part of the UI dump), a rate spinner change followed by a tab switch (v1.27.1
  check, code unchanged).

### v1.27.1 Audit follow-ups (visible chunks label, rateNote, synchronized config cache) (emulator API 37, x86_64, build 487)

* Host build 487: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 25s, 0 warnings, 79 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 54,
  `PrototypeStoreTest` 10, `StreamIdentityTest` 6), 0 failed. APK 11,728,292 B, sha256
  `08f0f693f4f3c7c189ef6919ea8cce299996a9ed8dbae7fb705a30284688e843`, versionName 1.27.1,
  versionCode 42, cert `ee3194a2…`; packaged libs 1,243,624 (`x86_64`) / 1,218,008 (`arm64-v8a`)
  bytes, unchanged from v1.25.0–v1.27.0 (no engine source change); `adb install -r` Success over
  v1.27.0 data (`versionName=1.27.1`).
* New unit test `rateNoteIsEmptyAtOneAndNamesOtherRates`: `rateNote` "" for 1.0, 0.0 and NaN;
  ` · learning rate ×0.5`, `×0.25`, `×2`, `×0.0625` (0.01) and `×16` (100.0).
* Correction to the v1.27.0 records: the fresh Quick run on build 486 reached READY at T+184 s
  (last RUNNING poll at T+167 s), not T+176 s. The v1.27.0 release body on GitHub and the v1.27.0
  sections of the docs now say T+184 s; the v1.27.0 APK is unchanged.
* Emulator build 487, installed over v1.27.0 data. Saved Standard result (from v1.27.0) reads on
  build 42: `app: 1.27.1 (versionCode 42)`, 128 chunks, 2,004 tokens of max 2,048, 3.12 tok/s,
  5,039 ms/chunk, loss masked to 11,262 of 256,000 ids, `learning rate ×0.5` (through
  `rateNote`), EMA 15.318, next 8.933, MTP 7.387, top-1 3.0%, MTP top-1 0.1%, 3.30 cycles, flips
  5.56e-04, engram 0.367, unseen 9.016 (13.01 bits/token) vs 9.329, checks 7/7.
* Experiments tab: the visible label above the chunks row reads `Chunks per arm (1..256), then
  tokens per chunk` (first seen on a device in this round).
* Dashboard budget labels: `Quick: 32 chunks × 16 tokens (512 tokens)`; `Standard: 128 chunks × 16
  tokens (2,048 tokens) · learning rate ×0.5`; `Long: 512 chunks × 16 tokens (8,192 tokens) ·
  learning rate ×0.5`.
* Fresh Quick run (512 tokens, rate 1.0, READY at T+182 s; last RUNNING poll T+170 s): EMA
  15.495, next 9.081, MTP 7.515, top-1 3.7%, MTP top-1 0.0%, 3.33 cycles, flips 1.11e-03, engram
  0.535, unseen 9.051 vs 9.329 (ln 11,262), 3.23 tok/s, 5,002 ms/chunk, checks 7/7, checkpoint
  `proto_1226_025842`, no `learning rate` line in the report; vs previous Standard run (128
  chunks): `next-token loss +0.148 · loss EMA +0.177 · top-1 accuracy +0.7% · unseen NLL +0.035 ·
  speed +0.11 tok/s`; history #1 `12-26 03:01 · Quick 32 chunks · fresh weights / 512 tokens ·
  EMA 15.495 · next 9.081 · top-1 3.7% · eval 9.051 / 3.23 tok/s · proto_1226_025842`, #2
  Standard `02:31`, #3 Quick `02:13`, #4 Quick `12-25 23:21`. 0 FATAL.
* Updater: before `Installed: v1.27.1 · source: github.com/kengineerog/phonetrainerapp / Up to
  date: v1.27.1 (latest release: v1.27.0). / Last check: 2026-12-26 02:56:53`; after `Up to
  date: v1.27.1 (latest release: v1.27.1). / Last check: 2026-12-26 03:05:35`; 0 FATAL. GitHub
  release v1.27.1: id 498320407, created 2026-12-26T11:04:35Z, published 2026-12-26T11:04:57Z,
  asset `IMA-Trainer-1.27.1.apk` 11,728,292 bytes, digest
  `sha256:08f0f693f4f3c7c189ef6919ea8cce299996a9ed8dbae7fb705a30284688e843`, state uploaded.
* Not exercised on v1.27.1: a Standard or Long run (rate rule unchanged; the saved Standard
  result reads with its rate note and `rateNote` is unit-tested); the Training-tab rate cache on
  this build; two concurrent `Engine.setConfig` calls (by inspection and unit tests only); the
  `arm64-v8a` library on a phone; no physical phone.

### v1.27.0 Budget-dependent automatic learning rate (Quick 1.0, Standard/Long 0.5) and live rate cache (emulator API 37, x86_64, build 486)

* Host build 486: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 4m 7s, 0 warnings, 78 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 53,
  `PrototypeStoreTest` 10, `StreamIdentityTest` 6), 0 failed. APK 11,728,128 B, sha256
  `2f9822b5e2c7523eb6c93c66d3099621e6b84ba517f851a538099fe57d661b46`, versionName 1.27.0,
  versionCode 41, cert `ee3194a2…`; packaged libs 1,243,624 (`x86_64`) / 1,218,008 (`arm64-v8a`)
  bytes, unchanged from v1.25.0/v1.26.0 (no engine source change; host selftest not re-run);
  `adb install -r` Success over v1.26.0 data (`versionName=1.27.0`).
* New unit test `automaticLearnScaleIsOneForQuickAndHalfForStandardAndLong`: `AUTO_STANDARD_CHUNKS
  == 128`, `autoLearnScale` 1.0 for 0, 32 (Quick) and 64 chunks, 0.5 for 128 (Standard) and 512
  (Long).
* Emulator build 486, installed over v1.26.0 data. Dashboard saved result from the earlier
  version unchanged: `app: 1.27.0 (versionCode 41) · package com.iqmax.ima`, EMA 15.495,
  next-token 9.081, MTP 7.515, top-1 3.7%, MTP top-1 0.0%, 3.33 cycles, flip rate 1.11e-03,
  unseen 9.051 vs 9.329 (ln 11,262), checks 7/7, checkpoint `proto_1225_231823`, no rate note.
* Budget spinner labels: `Quick: 32 chunks × 16 tokens (512 tokens)` (no suffix), `Standard: 128
  chunks × 16 tokens (2,048 tokens) · learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192
  tokens) · learning rate ×0.5`.
* Fresh Quick run (budget Quick, `Start: fresh weights`, data `test.csv_9331.tokens` on the
  virtual SD card, vocabulary 11,262 reused, READY at T+184 s; last RUNNING poll T+167 s): EMA
  15.495, next-token 9.081,
  MTP 7.515, top-1 3.7%, MTP top-1 0.0%, 3.33 cycles, flip rate 1.11e-03, engram confidence
  0.535, unseen NLL 9.051 vs 9.329 (ln 11,262), 3.18 tok/s, checks 7/7, checkpoint
  `proto_1226_021028`, loss masked to 11,262 ids, no `learning rate` line in the report; vs
  previous Quick run: `next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen
  NLL +0.000 · speed −0.30 tok/s`. Same numbers as the v1.23.0 fresh Quick run: the Quick path
  keeps 1.0.
* Fresh Standard run (budget Standard, `Start: fresh weights`, same stream and vocabulary, rate
  ×0.5, READY at T+659 s): training line `128 chunks · 2,004 tokens of max 2,048 (chunks stop at
  EOS) · 3.12 tok/s · 5039 ms/chunk · loss masked to 11,262 of 256,000 ids · learning rate ×0.5`;
  loss `EMA 15.318 · next-token 8.933 · MTP 7.387`; accuracy `top-1 3.0% · MTP top-1 0.1%`;
  depth `3.30 cycles · flip rate 5.56e-04 · engram confidence 0.367`; unseen `NLL 9.016 (13.01
  bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`;
  checks 7/7 (`data`, `vocabulary` 11,262 tokens hash 69afe6f26e40, `training` 128/128 chunks,
  `checkpoint` `proto_1226_022006` 64.1 MB weights 32,000,000 B + manifest ok, `unseen`, `mask`
  3/3 prompts inside [16, 11262), `samples` 3/3 readable); vs previous Quick run (32 chunks):
  `next-token loss −0.148 · loss EMA −0.177 · top-1 accuracy −0.7% · unseen NLL −0.035 · speed
  −0.07 tok/s`; run history #1 `12-26 02:31 · Standard 128 chunks · fresh weights / 2,004 tokens
  · EMA 15.318 · next 8.933 · top-1 3.0% · eval 9.016 / 3.12 tok/s · proto_1226_022006 · loss
  masked to 11,262 ids` above #2 Quick `02:13` (`proto_1226_021028`) and #3 Quick `12-25 23:21`.
  The flip rate is half of the Quick value (1.11e-03 → 5.56e-04), so the engine applied 0.5; the
  3 samples are all inside the mask with readable text (short completions stopped by the
  boundary, e.g. prompt "The " → "successes", 1 token). 0 FATAL.
* Reading: in the full Dashboard pipeline Standard at ×0.5 is 0.148 nats better than Quick on
  next-token and 0.035 better on unseen NLL, with a lower EMA and MTP, but top-1 is 3.0% vs 3.7%
  (one run each; a Dashboard Standard run at 1.0 was not measured — experiment 13's ×1.0 arm at
  2,048 tokens, next 8.8233 with mask 11,259 ids, is the control).
* Training-tab rate cache (no JNI read in `build()`): after a relaunch the live session is fresh,
  so the spinner shows `1.0× (default)`; selecting `0.5×` and pressing `Apply config`, then
  switching Dashboard → Training, shows `0.5×`; restoring `1.0× (default)` and applying shows
  `1.0× (default)`. 0 FATAL.
* Updater: the first `Check now` at 02:37:48 (29 s after the release was published at 02:37:19
  local / 10:37:19Z) still read `Up to date: v1.27.0 (latest release: v1.26.0)` (the GitHub
  `releases/latest` endpoint lagged); the next check at 02:38:13 read `Up to date: v1.27.0
  (latest release: v1.27.0)`; 0 FATAL. GitHub release v1.27.0: id 498298161, created
  2026-12-26T10:37:02Z, published 2026-12-26T10:37:19Z, asset `IMA-Trainer-1.27.0.apk` 11,728,128
  bytes, digest `sha256:2f9822b5e2c7523eb6c93c66d3099621e6b84ba517f851a538099fe57d661b46`, state
  uploaded.
* Not exercised in this round: a Dashboard Standard run at 1.0 (control is experiment 13); the
  Long budget (8,192 tokens, about 44 minutes) and `Train more` on Standard; the Experiments
  chunks hint on screen; the `NOT masked` path on a device; the `arm64-v8a` library on a phone;
  no physical phone.

### v1.26.0 Experiment 13 at the Standard budget (128×16 = 2,048 tokens per arm), tested armMaskNote, chunks up to 256 (emulator API 37, x86_64, build 485)

* Host build 485: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 38s, 0 warnings, 77 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 52,
  `PrototypeStoreTest` 10, `StreamIdentityTest` 6), 0 failed. APK 11,727,416 B, sha256
  `659a9d8716a4478f1e581b0b148affc689dbcd577fdfd8f03876b4e75a438d2b`, versionName 1.26.0,
  versionCode 40, cert `ee3194a2…`; packaged libs 1,243,624 (`x86_64`) / 1,218,008 (`arm64-v8a`)
  bytes, unchanged from v1.25.0 (no engine source change; the host selftest was not re-run);
  `adb install -r` Success over v1.25.0 data (`versionName=1.26.0`).
* New unit test `armMaskNoteCoversAllArmKinds`: masked arm (`· loss masked to 11,259 ids`), mask
  0 with the v1.26.0 reason, mask 0 without a reason (a v1.24.0 failed-mask result), an older
  long reason printed as stored, and no note without `vocabMaskHi` (experiments 1–12). The rate
  test now loops over `RATE_CHOICES` and checks the ties (3.0 → 2×, 0.375 → 0.5×), 0/NaN → 1.0,
  0.0625 → 0.125×, 16 → 4×.
* Emulator build 485, installed over v1.25.0 data. Dashboard saved result unchanged: `app: 1.26.0
  (versionCode 40) · package com.iqmax.ima`, EMA 15.495, next-token 9.081, MTP 7.515, top-1
  3.7%, MTP top-1 0.0%, unseen 9.051 vs 9.329 (ln 11,262).
* Experiment 13 on `test.csv_9331.tokens` via the virtual SD card (microSD, 52,347 tokens),
  chunks field `128` (accepted by the new 1..256 cap; the old cap was 64) × 16 tokens = 2,048
  tokens per arm (the Standard budget), fresh deterministic start, loss masked at run time to
  11,259 ids (uniform ln(11,259) = 9.329), `Finished: done` at T+1,820 s:

  | Arm | Total loss | Next-token | MTP | Cycles | tok/s | Flip rate | Top-1 | MTP top-1 | Scope | Boundary |
  |---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
  | ×1.0 (default) | 15.7224 | 9.0803 | 7.6410 | 2.75 | 3.595 | 1.11e-03 | 3.3% | 0.0% | 0.5% | 0.7% |
  | ×0.5 | 15.4197 | 8.8233 | 7.6953 | 3.62 | 2.963 | 5.54e-04 | 2.3% | 0.0% | 3.3% | 1.1% |
  | ×0.25 | 15.4928 | 8.9681 | 7.5488 | 4.00 | 3.468 | 2.79e-04 | 5.7% | 0.0% | 1.4% | 0.9% |

  Each arm row reads `· loss masked to 11,259 ids` (new `armMaskNote` path) and `chunks 128×16`;
  the recorded list shows the new result (`#13 … 2026-12-26 01:11 · done`) above the v1.25.0
  32×16 result (`00:38`) and the v1.24.0 16×16 result (`00:00`); after a force-stop and relaunch
  all three result cards read correctly with their masked arm lines and old notes. 0 FATAL.
  Reading: at the Standard budget the lower rates work where 256 and 512 tokens showed no
  next-token gain. ×0.5 gives the best next-token loss (8.8233, 0.257 below ×1.0 and 0.145 below
  ×0.25) and the lowest total loss (15.4197) with half the flip rate, but its top-1 is lower
  (2.3% vs 3.3% at ×1.0); ×0.25 gives the best top-1 (5.7%), the lowest MTP (7.5488) and a
  quarter of the flip rate; ×1.0 has the highest total loss, and MTP is highest at ×0.5 (7.6953)
  (×1.0 ran 2.75 cycles). The automatic Dashboard default stays 1.0 in this build; a Dashboard
  Standard run at 0.5× is the next check.
* Updater: before `Check now` `Installed: v1.26.0 · source: github.com/kengineerog/phonetrainerapp
  / Up to date: v1.26.0 (latest release: v1.25.0). / Last check: 2026-12-26 01:44:16`; after
  `Up to date: v1.26.0 (latest release: v1.26.0). / Last check: 2026-12-26 01:47:55`; 0 FATAL.
  GitHub release v1.26.0: id 498258882, created 2026-12-26T09:47:18Z, published
  2026-12-26T09:47:30Z, asset `IMA-Trainer-1.26.0.apk` 11,727,416 bytes, digest
  `sha256:659a9d8716a4478f1e581b0b148affc689dbcd577fdfd8f03876b4e75a438d2b`, state uploaded.
* Not exercised in this round: the `NOT masked` path on a device (an arm whose `streamVocabMask`
  returns 0; unit test only); the chunks cap above 128 (256 chunks, Long-size budget); experiments
  1–12 on the new library (configs unchanged; 7 not run in-app); the `arm64-v8a` library on a
  phone; no physical phone.
* v1.26.0 audit pass (docs and two code comments only; the released APK was not rebuilt): the
  auditor re-ran `PrototypeTextTest` (52 tests, 0 failed) and confirmed the commit contents, the
  unchanged engine libraries, the APK (versionCode 40, packaged libs 1,243,624 / 1,218,008 B),
  the release asset and digest, the experiment and updater logs, `armMaskNote` (all arm kinds),
  `Locale.US` in `armSummary`, the shorter `maskError` and the 1..256 chunks cap on the device
  at 128. Scores: SPEC 7, DESIGN 6, CORRECTNESS 6, QUALITY 7. Fixed in this pass: the
  ×0.5-vs-×0.25 delta (0.145, was 0.112), the "highest MTP" sentence (MTP is highest at ×0.5:
  7.6953), the tie-rule comment (a tie keeps the earlier offer in `RATE_CHOICES`), the ×0.5
  top-1 caveat, and the v1.26.0 release body on GitHub. Gaps recorded in
  `docs/PROJECT_STATUS.md` (apply the finding to the automatic prototype; split the `Experiments`
  static defs from the I/O; blocking `Engine.configJson()` read in `TrainingScreen.build()`; no
  visible hint for the 1..256 chunks limit; repeated arm numbers trimmed to this table).

### v1.25.0 Audit follow-ups and experiment 13 at 512 tokens per arm (emulator API 37, x86_64, build 484)

* Host build 484: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD
  SUCCESSFUL in 3m 57s, 0 warnings, 76 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 51,
  `PrototypeStoreTest` 10, `StreamIdentityTest` 6), 0 failed. APK 11,727,092 B, sha256
  `d56493b32a1074d6904f1141b0ad5f13895eee0029290dac2f49e839637b6c1b`, versionName 1.25.0,
  versionCode 39, cert `ee3194a2…`; packaged libs 1,243,624 (`x86_64`) / 1,218,008 (`arm64-v8a`)
  bytes; `adb install -r` Success over v1.24.0 data (`versionCode=39`, `versionName=1.25.0`).
* Engine libraries rebuilt for the `jni.cpp` comment change only (SDK CMake 3.31.6, NDK 28.2,
  android-29, Release): x86_64 11,234,040 B (sha256 `74e885acbdbd…`), arm64-v8a 12,098,608 B
  (sha256 `05b1ef13aa80…`), 21 `Java_*` symbols each (21 `JNIEXPORT` in `engine/src/jni.cpp`;
  checked by the auditor with `llvm-nm`). No engine logic changed, so the host selftest was not re-run; the v1.24.0 selftest and
  golden `learn 8 1 diode 4096` numbers stand for the same engine code.
* New unit test `rateChoicesHaveOneOwnerAndRestoreFromTheEngineConfig`: `RATE_CHOICES`,
  `RATE_EXPERIMENT` subset, spinner and arm labels, `rateChoiceIndex` for every offer, 0/NaN →
  index 0, 0.0625 → 0.125, 16 → 4×, 3 → 2×; the experiment-13 test also checks the arm labels
  and that the note names the Dashboard run.
* Emulator build 484, installed over v1.24.0 data. Dashboard saved result unchanged: `app: 1.25.0
  (versionCode 39) · package com.iqmax.ima`, EMA 15.495, next-token 9.081, MTP 7.515, top-1
  3.7%, MTP top-1 0.0%, unseen 9.051 vs 9.329 (ln 11,262), no learning-rate note. Training tab:
  fresh spinner `1.0× (default)` → pick `0.5×` → `Apply config` → Dashboard → Training → spinner
  shows `0.5×` → pick `1.0× (default)` → `Apply config` → Dashboard → Training → spinner shows
  `1.0× (default)`.
* Experiment 13 on `test.csv_9331.tokens` via the virtual SD card (microSD, 52,347 tokens),
  32 chunks × 16 tokens = 512 tokens per arm, fresh deterministic start, loss masked at run time
  to 11,259 ids (uniform ln(11,259) = 9.329), `Finished: done` at T+466 s:

  | Arm | Total loss | Next-token | MTP | Cycles | tok/s | Flip rate | Top-1 | MTP top-1 | Scope | Boundary |
  |---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---:|
  | ×1.0 (default) | 15.2047 | 9.0706 | 7.3887 | 3.48 | 3.406 | 1.11e-03 | 3.5% | 0.0% | 0.2% | 2.9% |
  | ×0.5 | 15.0106 | 9.1319 | 7.3943 | 4.00 | 3.316 | 5.56e-04 | 3.3% | 0.0% | 4.7% | 4.3% |
  | ×0.25 | 14.6814 | 9.1955 | 7.0138 | 4.00 | 3.406 | 2.78e-04 | 5.7% | 0.0% | 2.1% | 3.5% |

  Each arm row reads `· loss masked to 11,259 ids`; the recorded list shows the new result
  (`#13 … 2026-12-26 00:38 · done`) above the v1.24.0 16×16 result (`00:00`), which keeps its old
  note text. After a force-stop and relaunch both result cards read correctly (both `#13` rows
  and their `· loss masked to 11,259 ids` arm lines); the note texts were read in the session
  that ran the experiment. 0 FATAL.
  Reading: the flip rate halves and quarters with the rate, lower rates cut the total EMA (mostly
  MTP) and ×0.25 gave the best top-1 (5.7%), but the next-token loss is best at ×1.0 at 512
  tokens too (as at 256), so `AutoPrototype.LEARN_SCALE` stays 1.0.
* Updater: before `Check now` `Installed: v1.25.0 · source: github.com/kengineerog/phonetrainerapp
  / Up to date: v1.25.0 (latest release: v1.24.0). / Last check: 2026-12-26 00:49:59`; after
  `Up to date: v1.25.0 (latest release: v1.25.0). / Last check: 2026-12-26 00:53:43`; 0 FATAL.
  GitHub release v1.25.0: id 498216858, created 2026-12-26T08:52:52Z, published
  2026-12-26T08:53:16Z, asset `IMA-Trainer-1.25.0.apk` 11,727,092 bytes, digest
  `sha256:d56493b32a1074d6904f1141b0ad5f13895eee0029290dac2f49e839637b6c1b`, state uploaded.
* v1.25.0 audit pass (docs only; the released APK was not rebuilt): the auditor confirmed the
  build log (3m 57s, 76 tests, 0 failed, 0 warnings), the `.so` sizes/hashes and 21 exported
  `Java_*` symbols each, the APK (versionCode 39, cert `ee3194a2…`, packaged libs 1,243,624 /
  1,218,008 B), the live release asset and digest, every experiment, relaunch and updater number,
  the spinner restore both ways, that old results 1–12 print no mask note and that
  `unseenSummary` is output-equivalent for every branch. Scores: SPEC 7, DESIGN 7, CORRECTNESS 6,
  QUALITY 7. Gaps recorded in `docs/PROJECT_STATUS.md` (measurement stops at 512 tokens per arm;
  the `NOT masked` branch is untested and was not exercised on a device; mask note to move into
  a tested `PrototypeFormat` helper; `maskError` wording repeats the full-head text;
  `armSummary` without `Locale.US`; relaunch wording corrected here).
* Not exercised in this round: the `NOT masked` fallback on a device (an arm whose
  `streamVocabMask` returns 0 on a read failure or an id range outside 2..255,999; only
  `streamMask` returning 0 for empty/invalid ranges is unit-tested, and the row branch itself
  has no test yet); budgets above 512 tokens per arm; experiments 1–12 on the new library
  (configs unchanged; 7 not run in-app); the `arm64-v8a` library on a phone; no physical phone.

### v1.24.0 Learning-rate scale control, experiment 13 with a stream-masked loss, setConfig threshold fix (emulator API 37, x86_64, build 483)

* Host harness (`/tmp/imatest/ima_host5.exe`, g++ -O2 -std=c++17): `selftest 16` exit 0; block 5
  `vocabMask … check=ok`; block 6 `flipScale base=0.0625 scaled=0.25 one=yes four=yes zeroOk=yes
  nanOk=yes clamp=16 thetaMoved=yes thetaKept=yes thetaReset=yes check=ok` (Diode theta after one
  chunk differs from the base; a repeated `setConfig` with the same rate keeps it; a changed rate
  resets base and theta to 0.5×). `learn 8 1 diode 4096`: `lossNext=8.97663 loss=12.5287
  flips=702274 evalNll=8.73243` — identical to v1.23.0 / v1.22.0.
* Engine libraries rebuilt (SDK CMake 3.31.6, NDK 28.2, android-29, Release): x86_64 11,233,992 B
  (sha256 `39f48c726e47…`), arm64-v8a 12,098,576 B (sha256 `eec764741773…`), 21 `Native_*` each.
* Host build 483: `./gradlew --no-daemon testDebugUnitTest assembleRelease` BUILD SUCCESSFUL,
  0 warnings, 75 tests (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 50, `PrototypeStoreTest` 10,
  `StreamIdentityTest` 6), 0 failed. APK 11,726,100 B, sha256
  `9d60fa86150518775d0d378f4d892758ece795088721ca59d84ff967d13dc985`, versionName 1.24.0,
  versionCode 38, cert `ee3194a2…`; `adb install -r` Success over v1.23.0 data.
* Notes on the build: two earlier build attempts ran at the same time against the same
  `app/build` directory (a stopped background command kept its Gradle build alive). They failed
  without producing a release APK — Kotlin reported `IC_FAILED_TO_COMPILE_INCREMENTALLY`,
  `Detected multiple Kotlin daemon sessions`, bogus `Unresolved reference` errors in
  `Experiments.kt` and `NoSuchFileException` under `app/build/test-results/.../in-progress-*`.
  After both ended, a single build succeeded (the log `g1240b.log`; `app/build` outputs were
  rewritten, test XMLs and the APK have fresh timestamps). No source change was needed for that.
* Training tab on build 483 (`x1.py`, `x3.py`; `x1.log`, `x3.log`): `Learning-rate scale (flipScale;
  1.0 = original bases)` label and `1.0× (default)` spinner present; switched to `0.5×`;
  `Start training` (4 chunks × 16, 64 tokens, full 256,000-id loss): `State done` at T+29 s,
  `Chunks 4 / 4 (total 4)`, `Tokens (run) 64 (model 64)`, `Loss (EMA) 17.2416`, `Loss next-token
  13.2228`, `Flip rate 3.965e-04 · total flips 3522030`, `Tokens/s 2.3760 tok/s · 420.9 ms/token`,
  `Top-1 acc 0.00%`, 0 FATAL.
* Experiments tab on build 483 (`x1.py`, `x2.py`; `x1.log`, `x2.log`): experiment 13 selected from
  the spinner (`13. Learning rate ×1.0 vs ×0.5 vs ×0.25`), description shows the three arms with
  `"flipScale":1`, `0.5`, `0.25` and the note; chunks edit 4 → 16, chunk tokens 16; token file A
  switched from `[internal] test.csv_95402.tokens (52347 tokens)` to `[microSD]
  test.csv_9331.tokens (52347 tokens)` (SAF path of `streamVocabMask`); `Run experiment`: arms
  ran 16×16 = 256 tokens each (progress `… : ×1.0 (default)`, `… : ×0.5`, `… : ×0.25`), `Finished:
  done` at T+327 s. Recorded result `#13 Learning rate ×1.0 vs ×0.5 vs ×0.25 · 2026-12-26 00:00 ·
  done` (shown again after a relaunch from `experiments/results.json`):
    * `• ×1.0 (default): loss 15.0296 · next 9.2594 · mtp 7.1140 · cycles 3.93 · 2.200 tok/s ·
      flips 1.07e-03 / top1 1.6% · mtp-top1 0.0% · scope 0.0% · boundary 5.9% · chunks 16×16 ·
      file test.csv_9331.tokens · loss masked to 11259 ids`
    * `• ×0.5: loss 14.5433 · next 9.3235 · mtp 6.6500 · cycles 4.00 · 2.172 tok/s · flips
      5.32e-04 / top1 2.3% · mtp-top1 0.0% · scope 0.8% · boundary 8.2% · chunks 16×16 · file
      test.csv_9331.tokens · loss masked to 11259 ids`
    * `• ×0.25: loss 14.0160 · next 9.3363 · mtp 6.3971 · cycles 4.00 · 3.139 tok/s · flips
      2.70e-04 / top1 4.3% · mtp-top1 0.0% · scope 1.2% · boundary 7.0% · chunks 16×16 · file
      test.csv_9331.tokens · loss masked to 11259 ids`
    * `files: A=test.csv_9331.tokens B=test.csv_95402.tokens · budget 16×16`; the note explains
      `flipScale` and the run-time mask. Mask 11,259 = stream max id 11,258 + 1 (the built
      vocabulary has 11,262 ids; ln(11,259) = 9.329). Lower rates cut the flip rate (~1/2, ~1/4),
      the total EMA (MTP 7.1140 → 6.6500 → 6.3971) and raised top-1 (1.6% → 2.3% → 4.3%), but
      next-token was best at ×1.0 (9.2594 vs 9.3235 vs 9.3363).
* Dashboard saved result on build 483 (`x3.py`): `app: 1.24.0 (versionCode 38)`, EMA 15.495,
  next-token 9.081, MTP 7.515, top-1 3.7%, MTP top-1 0.0%, `unseen: NLL 9.051 (13.06 bits/token)
  on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, no `learning rate`
  text; 0 FATAL.
* Updater after the release (`upd2.py`, `upd1240.log`): before `Check now`: `Installed: v1.24.0 ·
  source: github.com/kengineerog/phonetrainerapp / Up to date: v1.24.0 (latest release: v1.23.0). /
  Last check: 2026-12-26 00:09:55`; after: `Up to date: v1.24.0 (latest release: v1.24.0). / Last
  check: 2026-12-26 00:14:02`. GitHub release v1.24.0: id 498186769, created 2026-12-26T07:33:15Z,
  published 2026-12-26T08:13:15Z, asset `IMA-Trainer-1.24.0.apk` 11,726,100 bytes, digest
  `sha256:9d60fa86150518775d0d378f4d892758ece795088721ca59d84ff967d13dc985`, state uploaded.
* v1.24.0 audit pass (docs only; the released APK was not rebuilt): the auditor confirmed the
  selftest (`thetaMoved=yes thetaKept=yes thetaReset=yes check=ok`), the 1.0 golden numbers, the
  APK contents (versionCode 38, packaged libs 1,243,624 / 1,218,008 B, new strings present),
  75 tests and all documented device numbers. Scores: SPEC 8, DESIGN 7, CORRECTNESS 8, QUALITY
  6. Gaps recorded in `docs/PROJECT_STATUS.md` (budget still 256 tokens; spinner not synced with
  the session config after a tab switch; silent unmasked fallback if the stream read fails;
  offered rates in two places; stale wording fixed in this pass).
* Not exercised in this round: experiments 1–12 on the new library (configs unchanged; 7 not run
  in-app); the Training-tab spinner choices other than 0.5×; an experiment-13 run on an internal
  token file (the SAF path ran); a stream whose max id is 0, 1, 255,999 or larger on a device
  (unit tests only); a stream read failure in `streamVocabMask` (returns 0, the arm then scores all
  256,000 ids; not exercised on a device); a mid-session `Apply config` on a device (host selftest only); the
  `arm64-v8a` library on a phone; no physical phone.

### v1.23.0 Learning-rate multiplier (flipScale), learning-rate study and mask fixes (emulator API 37, x86_64, builds 481 and 482)

* Host harness (`/tmp/imatest/ima_host4.exe`, g++ -O2 -std=c++17): `selftest 16` exit 0;
  block 6: `flipScale base=0.0625 scaled=0.25 one=yes four=yes zeroOk=yes nanOk=yes clamp=16 check=ok`;
  block 5: `vocabMask invalidOff=yes fullOn=yes limit=2000 uniform=7.6009 maskedEvalNll=8.40878
  fullEvalNll=13.2452 maskedLossNext=8.13403 maskedTop1=0 mtpMasked=yes wideEvalNll=27.631 check=ok`.
* Host learning runs (`learn 120 3 diode 4096 <flipScale>`, 120 tokens × 3 rounds = 357 steps,
  loss masked to 4096 ids, uniform NLL ln 4096 = 8.318; logs `learn_fs*.log`, `learn_pbf.log`,
  `learn_sgdat.log`):
    * ×1.0 (old): 8.292 → 8.097 → 8.466, evalNll 8.336 (earlier `host2_learn_mask.log`)
    * ×0.5: 8.572 → 7.756 → 8.074, evalNll 7.860
    * ×0.25: 8.756 → 8.263 → 8.041, evalNll 7.987
    * ×0.125: 8.866 → 8.468 → 8.262, evalNll 8.049
    * ×4: 8.629 → 9.045 → 9.343, evalNll 8.493
    * ×16: 11.145 → 13.361 → 10.993, evalNll 9.240
    * IMA-PBF ×1.0: 8.796 → 9.329 → 9.959, evalNll 8.338
    * IMA-SGDAT ×1.0: 8.221 → 8.475 → 8.576, evalNll 8.026
* Engine libraries rebuilt (SDK CMake 3.31.6, NDK 28.2, android-29, Release): x86_64 11,233,712 B
  (sha256 `34938f9d61b8…`), arm64-v8a 12,098,296 B (sha256 `4f6c5a626053…`), 21 `Native_*` each.
* Host build 481 (probe build with `LEARN_SCALE = 0.5`, not released): `./gradlew --no-daemon
  testDebugUnitTest assembleRelease` BUILD SUCCESSFUL in 2m 33s, 0 warnings, 71 tests, 0 failed
  (first run had failed `readyDetailShowsTheLearningRateOnlyWhenItIsNotOne`: `%.4g` printed
  `0.5000`; `rateLabel` now uses `BigDecimal.stripTrailingZeros`). APK 11,721,856 B, sha256
  `26c38ac1…`, cert `ee3194a2…`, installed over v1.22.1 data. `d1.py` (`d1.log`):
    * Saved v1.22.1 result unchanged: `app: 1.23.0 (versionCode 37)`, EMA 15.495, next-token 9.081,
      MTP 7.515, top-1 3.7%, unseen 9.051 vs 9.329 (ln 11,262, now derived from the label), 7/7 checks.
    * Fresh Quick run with 0.5: READY at T+167 s, checkpoint `proto_1225_230400`: `loss masked to
      11,262 of 256,000 ids · learning rate ×0.5`; EMA 14.842, next-token 9.084, MTP 7.129, ACL
      scope 5.071, boundary 5.480, halt 1.263, ponder 1.000, top-1 2.3%, MTP top-1 0.1%, depth 4.00
      cycles, flip rate 5.57e-04, unseen NLL 9.183 (13.25 bits/token) vs 9.329, checks 7/7; vs
      previous: next-token +0.003, EMA −0.653, top-1 −1.4%, unseen +0.132, speed −0.14 tok/s;
      best sample `hersseventeengamutDisstomachwainthrownmock…` (eight `mock` in a row).
    * Training tab on the new library (no `flipScale` key = 1.0): note `Loss covers all 256,000
      output ids (uniform guess ln 256,000 = 12.453)…`; `Start training` done in ~25 s, 4 / 4 chunks,
      64 tokens, EMA 18.9041, next-token 12.4075, top-1 1.56%, MTP top-1 0.00%, 2.8128 tok/s
      (355.5 ms/token); 0 FATAL.
* Final build 482 (`LEARN_SCALE = 1.0`): BUILD SUCCESSFUL, 0 warnings, tests 71
  (`ConfigSplitIndexTest` 9, `PrototypeTextTest` 46, `PrototypeStoreTest` 10, `StreamIdentityTest`
  6), 0 failed. APK 11,721,840 B, sha256 `531584cf3bc97786bd3e683bc7da6138d61d68876bf7b65e2554c6d55f109034`,
  versionName 1.23.0, versionCode 37, cert `ee3194a2…`; `adb install -r` Success over build 481.
  `e2.py`/`e3.py` (`e2.log`, `e3.log`, `rep_saved05.txt`, `rep_auto1230final.txt`):
    * Saved 0.5 result (`proto_1225_230400`) opens with `loss masked to 11,262 of 256,000 ids ·
      learning rate ×0.5`, EMA 14.842, next-token 9.084, top-1 2.3%, unseen 9.183, 7/7 checks (the
      stored `flipScale` note renders on read-back; history line `loss masked to 11,262 ids`).
    * Dashboard fresh Quick run with the default 1.0: READY at T+176 s, checkpoint
      `proto_1225_231823`, 3.48 tok/s · 4633 ms/chunk: EMA 15.495, next-token 9.081, MTP 7.515,
      top-1 3.7%, MTP top-1 0.0%, unseen NLL 9.051 (13.06 bits/token) vs 9.329 (ln 11,262), checks
      7/7, no `learning rate` text; vs previous (the 0.5 run): next-token −0.003, EMA +0.653,
      top-1 +1.4%, unseen −0.132, speed +0.04 tok/s; 0 FATAL.
* Updater after the release (`upd2.py`, `upd1230.log`): before `Check now`: `Installed: v1.23.0 ·
  source: github.com/kengineerog/phonetrainerapp / Up to date: v1.23.0 (latest release: v1.22.1). /
  Last check: 2026-12-25 23:17:58`; after: `Up to date: v1.23.0 (latest release: v1.23.0). / Last
  check: 2026-12-25 23:23:36`. GitHub release v1.23.0: id 498151790, created 2026-12-26T06:32:29Z,
  published 2026-12-26T07:22:45Z, asset `IMA-Trainer-1.23.0.apk` 11,721,840 bytes, digest
  `sha256:531584cf3bc97786bd3e683bc7da6138d61d68876bf7b65e2554c6d55f109034`, state uploaded.
* v1.23.0 audit pass (docs only; the released APK was not rebuilt): the auditor confirmed the
  old-vs-new equivalence at 1.0 (`ima_host3.exe` vs `ima_host4.exe`, `learn 8 1 diode 4096`:
  `lossNext=8.97663 loss=12.5287 flips=702274 evalNll=8.73243`; at 0.5 `flips=351927`), the
  packaged `.so` files in the APK contain the `flipScale` string, `dist/` holds only the v1.23.0
  APK and its sha256 matches, and the documented numbers match the logs. Gaps recorded in
  `docs/PROJECT_STATUS.md` (no in-app `flipScale` control yet; `setConfig` resets adaptive
  theta; `unseenSummary` mixed-source edge; `rateLabel` display clamp). Scores: SPEC 6,
  DESIGN 7, CORRECTNESS 7, QUALITY 7.
* Not exercised in this round: the `arm64-v8a` library on a phone; the Experiments tab with the
  new library; multipliers other than 0.5 on the device (0.25, 0.125, 4, 16 and the optimizer
  alternatives ran on the host only); a masked Standard/Long run at a lower rate; process death
  during a run; no physical phone.

### v1.22.1 Masked MTP top-1 metric, mask helper and Training-tab note (emulator API 37, x86_64, build 480)

* Engine (host build, g++ -O2 -std=c++17, `/tmp/imatest/ima_host3.exe`): `selftest 16` exit 0; the
  hardened block 5 prints `vocabMask invalidOff=yes fullOn=yes limit=2000 uniform=7.6009
  maskedEvalNll=8.40878 fullEvalNll=13.2452 maskedLossNext=8.13403 maskedTop1=0 mtpMasked=yes
  wideEvalNll=27.631 check=ok`; earlier lines unchanged (spec ok 256000000 / 32000000 / 64000000,
  save/load, checkpoint blobs identical=yes, boundaryStopOff check=ok). The host `learn` harness
  was not rerun (the loss path did not change; only the MTP metric).
* Libraries rebuilt (SDK CMake 3.31.6, NDK 28.2.13676358, android-29 Release): x86_64 11,230,592 B
  (sha256 a37bd466e9de…), arm64-v8a 12,092,984 B (sha256 005b8480d1d9…), 21 `Native_*` each.
* Host build 480: `./gradlew --no-daemon testDebugUnitTest assembleRelease` BUILD SUCCESSFUL in
  2m 22s, 0 warnings; 69 host tests (ConfigSplitIndexTest 9 + PrototypeStoreTest 10 +
  PrototypeTextTest 44 + StreamIdentityTest 6), 0 failed. New PrototypeTextTest cases: lossMask
  normalization (absent, 0, 1, negative, 300000 → 0; 2, 11262, 256000 kept), vocabMask threshold
  (17 → 17, 16 → 0, 0 → 0, 300000 → 0), evalMask (ok + 11262 → 11262; absent, 1, 300000 or not ok
  → 0), vocabLabel (0/1 → 256,000; 11262 → 11,262; 2 → 2; 300000 → 256,000), and mask 1 treated
  as the full head by previousLine and readyDetail. First run: 69 tests, 1 failed
  (evalMask(300000) was not capped at the head); the helper was changed to `normalizeMask`
  2..256,000 like the engine, then green.
* Install: APK 11,720,444 B, sha256 `5b28d83be6e6bf38a15ed7cce324d958d86acc7b313f7980e7deae927635596f`,
  cert `ee3194a2…`; `adb install -r` Success over v1.22.0 data; report header `app: 1.22.1
  (versionCode 36)`.
* Emulator (c1.log, c2.log; rep_auto1221.txt): the saved v1.22.0 masked result (`proto_1225_213534`)
  renders unchanged: `loss: EMA 15.349 · next-token 9.097 · MTP 7.479`, `top-1 4.2% · MTP top-1
  0.0%`, `unseen: NLL 9.109 (13.14 bits/token) · uniform reference 9.329 (ln 11,262)`, `vs
  previous Quick run (32 chunks): next-token loss +0.017 · loss EMA −0.146 · top-1 accuracy +0.5%
  · unseen NLL +0.058 · speed +0.16 tok/s`, checks 7/7.
* Training tab (c2.log): the note is shown: `Loss covers all 256,000 output ids (uniform guess ln
  256,000 = 12.453). The automatic prototype on the Dashboard masks its loss to the built
  vocabulary.` `Start training` pressed with the defaults (4 max chunks, chunk 16; the config
  JSON has no mask key): `State: running` / `running · service active` at T+13 s, `done` at
  T+30 s; `State: done`, `Chunks: 4 / 4 (total 4)`, `Tokens (run): 64 (model 64)`, `Loss (EMA):
  17.5645`, `Loss next-token: 13.0427`, `Loss MTP: 6.7413`, `Top-1 acc: 1.56%`, `MTP top-1 acc:
  0.00%`, `Tokens/s: 2.7383 tok/s · 365.2 ms/token`. The loss is on the full 256,000-id scale
  (uniform 12.453): the Training tab still trains unmasked, as designed.
* Dashboard fresh Quick run on build 480 (c2.log): READY at T+164 s, checkpoint
  `proto_1225_221907`: `loss: EMA 15.495 · next-token 9.081 · MTP 7.515`, `accuracy: top-1 3.7% ·
  MTP top-1 0.0%`, `unseen: NLL 9.051 (13.06 bits/token) · uniform reference 9.329 (ln 11,262)`,
  checks 7/7, ready detail `loss masked to 11,262 of 256,000 ids`; `vs previous Quick run (32
  chunks): next-token loss −0.017 · loss EMA +0.146 · top-1 accuracy −0.5% · unseen NLL −0.058 ·
  speed −0.06 tok/s` (masked → masked); 0 FATAL. The numbers equal the v1.22.0 fresh run (only the
  MTP metric changed). `MTP top-1 0.0%` is measured over the 11,262 masked ids now; the host
  selftest checks that the metric value stays inside the mask.
* Updater after the release: before `Check now`: `Installed: v1.22.1 · source:
  github.com/kengineerog/phonetrainerapp / Up to date: v1.22.1 (latest release: v1.22.0). / Last
  check: 2026-12-25 22:15:12`; after: `Up to date: v1.22.1 (latest release: v1.22.1). / Last
  check: 2026-12-25 22:25:08`. GitHub release v1.22.1: id 498113420, created
  2026-12-26T06:23:39Z, published 06:24:09Z, asset `IMA-Trainer-1.22.1.apk` 11,720,444 bytes,
  digest `sha256:5b28d83be6e6bf38a15ed7cce324d958d86acc7b313f7980e7deae927635596f`, state uploaded.
* Not exercised in this round: the Experiments tab on a device with the new library (same
  absent-key JNI path as the Training tab, which was run); the rebuilt `arm64-v8a` library on a
  phone; a masked MTP top-1 value above 0.0% on the device (the host selftest covers the range
  rule); MTP draft agreement during masked generation with the new library (the draft path is
  unchanged and the `generate` selftest line is unchanged).

### v1.22.0 Vocabulary-masked loss and evaluation (emulator API 37, x86_64, build 479)

* Engine (host build, g++ -O2 -std=c++17, `/tmp/imatest/ima_host2.exe`): `selftest 16` exit 0 with
  the new block 5 `vocabMask invalidOff=yes limit=2000 maskedEvalNll=8.40878 fullEvalNll=13.2452
  maskedLossNext=8.13403 maskedTop1=0 check=ok` and all earlier selftest lines unchanged (spec ok,
  save/load, checkpoint identical, boundaryStopOff check=ok). `learn` on the host's 8-token pattern
  (120 tokens × 3 rounds, seed 2024): full mask 0 lossNext 12.218 → 11.851 → 11.980, evalNll
  11.963, top1 0; mask 4096 (uniform ln 4096 = 8.318) lossNext 8.292 → 8.097 → 8.466, evalNll
  8.336, top1 0.8% once. Both stay near the uniform value: no learning claim from the host run.
* Native libraries rebuilt with SDK CMake 3.31.6 / NDK 28.2.13676358 (android-29, Release):
  `x86_64/libima_engine.so` 11,229,504 B (sha256 5d693514…), `arm64-v8a/libima_engine.so`
  12,092,456 B (sha256 b9025ca3…); 769 defined dynamic symbols and 21 `Native_*` in each.
* Host build: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → build 479, BUILD
  SUCCESSFUL in 4m 5s, 0 warnings; 64 host tests (ConfigSplitIndexTest 9 + PrototypeStoreTest 10 +
  PrototypeTextTest 39 + StreamIdentityTest 6), 0 failed. New PrototypeTextTest cases: masked
  `unseenSummary` (`uniform reference 9.329 (ln 11,262)`), old label default (`256,000`),
  `previousLine` mask mismatch (`loss not compared (previous run scored all 256,000 ids, this run
  scored 11,262 vocabulary ids)` + speed only), numeric compare when both are masked, history
  suffix `loss masked to 11,262 ids`.
* Install: APK build 479 (`app/build/outputs/apk/release/app-release.apk` 11,719,796 B, sha256
  `39d53adca80e46fa8e1590ea1ab52e2d6d81c744de96e5ff19dd9228c44dcab6`, cert SHA-256 `ee3194a2…`),
  `adb install -r` Success over v1.21.0 data, `versionName=1.22.0`, `versionCode=35`; report
  header `app: 1.22.0 (versionCode 35)`.
* Old saved result (unmasked, `proto_1225_205851`): renders exactly as before — `loss: EMA 18.652 ·
  next-token 11.997 · MTP 8.283`, `unseen: NLL 12.326 (17.78 bits/token) on 128 tokens after the
  trained part · uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks):
  next-token loss −0.001 · loss EMA +0.036 · top-1 accuracy −2.1% · unseen NLL +0.493 · speed
  −0.12 tok/s`, checks 7/7.
* Fresh masked Quick run (start mode `Start: fresh weights`, budget Quick; build 479): READY at
  T+174 s, checkpoint `proto_1225_213124`, 32 / 32 chunks · 512 tokens,
  `loss: EMA 15.495 · next-token 9.081 · MTP 7.515`, `accuracy: top-1 3.7% · MTP top-1 0.0%`,
  `unseen: NLL 9.051 (13.06 bits/token) on 128 tokens after the trained part · uniform reference
  9.329 (ln 11,262)`, checks 7/7 (`✓ training: 32 / 32 chunks · 512 tokens …` with the ready
  detail line `· loss masked to 11,262 of 256,000 ids`), `vs previous Quick run (32 chunks): loss
  not compared (previous run scored all 256,000 ids, this run scored 11,262 vocabulary ids) ·
  speed +0.19 tok/s`. Samples: 3 prompts, all ids inside mask [16, 11262), 3/3 readable, each 24
  tokens, none stopped by boundary (`confoundssleepsoundsavoidhuntsmencloghuntsmenButappears…`,
  `confoundsenemyittanyButappearsperchancehuntsmen…`, `replensleepsoundsavoidhuntsmenhildrat…`);
  longer sample 64 tokens, 298 readable characters, `ACL boundary hit: none`. The text is
  word-like but not fluent.
* `Train more` from `proto_1225_213124` (continue, same Quick budget, masked → masked): READY at
  T+162 s, checkpoint `proto_1225_213534`, 32 / 32 chunks · 498 tokens, `loss: EMA 15.349 ·
  next-token 9.097 · MTP 7.479`, `accuracy: top-1 4.2%`, `unseen: NLL 9.109 (13.14 bits/token) ·
  uniform reference 9.329 (ln 11,262)`, `vs previous Quick run (32 chunks): next-token loss +0.017
  · loss EMA −0.146 · top-1 accuracy +0.5% · unseen NLL +0.058 · speed +0.16 tok/s` (like-for-like
  for the training losses; the unseen NLL is the next 128-token window), checks 7/7, samples
  word-like (e.g. `The ` → `foilpassingreckon·quish`, 5 tokens, stopped by boundary). History: `#1
  … · loss masked to 11,262 ids` and `#2 … · loss masked to 11,262 ids`; older entries unchanged
  (no suffix). Checkpoints: `proto_1225_213534 · VALID LAYOUT`, `proto_1225_213124 · VALID
  LAYOUT`. 0 FATAL.
* Updater after the release: before `Check now`: `Installed: v1.22.0 · source:
  github.com/kengineerog/phonetrainerapp / Up to date: v1.22.0 (latest release: v1.21.0). / Last
  check: 2026-12-25 21:29:55`; after `Check now`: `Up to date: v1.22.0 (latest release: v1.22.0).
  / Last check: 2026-12-25 21:42:04`. GitHub release v1.22.0: id 498085740, created
  2026-12-26T05:41:09Z, published 05:41:38Z, asset `IMA-Trainer-1.22.0.apk` 11,719,796 bytes,
  digest `sha256:39d53adca80e46fa8e1590ea1ab52e2d6d81c744de96e5ff19dd9228c44dcab6`, state uploaded.
* Note: in v1.22.0 `MTP top-1 0.0%` in the accuracy line was still an argmax over all 256,000 ids
  (the MTP draft check needs picks inside `[lo, hi)`); only `top-1` and the MTP sampled loss were
  masked. Fixed in v1.22.1: the metric is now over `vocabLimit()` (see §v1.22.1).
* Not exercised in this round: a Training-tab or experiment Start on the emulator with the new
  library (the mask key is absent there = 0, the old path; the host selftest covers mask 0 and an
  invalid mask, and the JNI code reads the key with default 0; the Training-tab Start ran on
  build 480 in v1.22.1, the experiments tab was not), the rebuilt
  `arm64-v8a` library on a phone, a masked run whose evaluator returns `vocabMaskHi` 0 or fails
  (handled by the old label branch, unit-tested only), a masked run against a previous masked run
  with a different vocabulary (same-id comparison required for loss values; only the 11,262 →
  11,262 case ran), process death during a masked run, export of a masked report/checkpoint (same
  code as before).

### v1.21.0 Saved manual-check options and Train more (emulator API 37, x86_64, build 478)

* Why: v1.20.0 follow-ups — the manual-check length and `Stop at ACL boundary` choice reset to
  24 tokens / on when the Dashboard was rebuilt (tab switch or activity recreation), and a
  continued run needed two spinner changes and a Start press. `Train more` makes repeated
  continuation one tap so the `vs previous` line shows the change per pass (priority 2).
* Code: `PrototypePrefs` gains `MANUAL_LENGTHS` (`intArrayOf(SAMPLE_TOKENS, 64,
  MAX_CHECK_TOKENS)` = 24 / 64 / 128), `manualLenIndex` / `setManualLenIndex`
  (`proto_manual_len`, default 0; coerced to 0..2) and `manualStopBoundary` /
  `setManualStopBoundary` (`proto_manual_boundary`, default true). `DashboardScreen.build()`
  restores the spinner and the switch; the spinner's `onSelect` and the switch's
  `OnCheckedChangeListener` save a changed value, and `runManualCheck` saves both again before
  the check. The `Train more (continue, same budget)` button (`startMore`) is created hidden and
  shown in the hint block only when `AutoPrototype.validCheckpoints` is not empty and the card
  state is not `running`; pressing it clears a chosen checkpoint, selects Continue + `Latest
  valid`, saves the start mode and calls `AutoPrototype.start(ctx, chunks, true, null)` with the
  budget spinner's chunk count (it does not go through the spinner callback timing). No engine,
  tokenizer, JNI or native library change; `libima_engine.so` is the v1.20.0 build; 59 host
  tests unchanged (no new pure helper).
* Host build: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → build 478, BUILD
  SUCCESSFUL in 2m 53s, 0 `w:` lines, 59 host tests (ConfigSplitIndexTest 9 + PrototypeStoreTest
  10 + PrototypeTextTest 34 + StreamIdentityTest 6), 0 failed. APK 11,717,784 B, SHA-256
  `8a219cee44b0569f17a5e907cf010cbba24868e30e376298f4a353b2e3e855ca`, signed with the same key
  (cert SHA-256 `ee3194a2…`); installed with `adb install -r` over the v1.20.0 data
  (`versionName=1.21.0`, `versionCode=34`).
* Saved manual-check options (`a1.log`, fresh app process): at launch `Length: 24 tokens` and the
  switch `checked="true"`; set to `Length: 64 tokens` and off -> after a Checkpoints tab switch
  and back: `Length: 64 tokens`, `checked="false"` -> after `am force-stop` and a new app
  process: `64 tokens`, `false`. `Check now`: `prompt: "The " · session: loaded checkpoint
  proto_1225_201839`, 64 tokens, `stopped by boundary: false · 3069 ms · draft checks: 64 ·
  accepted: 0`, `boundary stop: off · ACL boundary hit after 12 tokens`, `mask: [16, 11262) · all
  ids inside: true · readable chars: 275`, text `swoln swoln youthswoln youthswolnsteward
  youthhichswoln measattended swolngentle Isabel  attendedattendedyouthattended swolnued  Taste
  attendedidlyMargaret  drawsKateattendedsoftINGSattendedINGSsurprisemelted GONZALOyouthattended
  tonguegentlemeasdeceived tonguemeasattendedswolnheavilyattended`. Set back to `24 tokens` / on
  -> after a tab switch: `24 tokens`, `true`.
* `Train more` (`a2.log`): button `Train more (continue, same budget)`; before the press the
  result badge was `READY` and the hint `Continue (latest valid checkpoint): load proto_1225_201839
  (512 tokens trained) first, then train the se…`. After the press the badge was `RUNNING`
  (`step: train`; `chunks 3 / 32 · 34 tokens · 3.50 tok/s`, loss EMA 16.545 · next-token 11.764 at
  T+11 s) and `READY` at T+166 s: `budget: Quick (32 chunks)`, `start: continued from
  proto_1225_201839 (512 tokens trained before this run)`, `data: test.csv_9331.tokens`;
  training `32 / 32 chunks · 498 tokens of max 512 (chunks stop at EOS) · 3.28 tok/s`; loss
  `EMA 18.652 · next-token 11.997 · MTP 8.283`, top-1 accuracy 1.2%; checkpoint `proto_1225_205851 · 64.1 MB · weights
  32,000,000 B + manifest ok`; `unseen: NLL 12.326 (17.78 bits/token) on 128 tokens after the
  trained part · uniform reference 12.453 (ln 256,000)`; checks `7 / 7 passed`; samples
  `gavestinfer` (2 tokens, boundary true), `gavest` (1), `infer` (1); `LONG SAMPLE (ACL boundary
  stop off, up to 64 tokens)`: prompt `All:\n`, 64 tokens, readable 280, `stopped by boundary:
  false · ACL boundary hit after 2 tokens`; `LAST MANUAL CHECK` prints the 64-token/off check
  above (`64 tokens · readable 275 · all ids inside true · stopped by boundary false · boundary
  stop off · ACL boundary hit after 12 tokens`); `vs previous Quick run (32 chunks): next-token
  loss −0.001 · loss EMA +0.036 · top-1 accuracy −2.1% · unseen NLL +0.493 · speed −0.12 tok/s`.
  The previous run's unseen NLL (11.833) was on tokens 512–639; this run's (12.326) is on tokens
  1,024–1,151, a different window, so the +0.493 is not like-for-like. Next-token 11.997 →
  11.997 and loss EMA 18.616 → 18.652 show that 498 more tokens did not lower the loss
  materially (documented as the v1.21.0 priority-2 finding).
* Checkpoints tab: `PROTO_1225_205851 · VALID LAYOUT` and `PROTO_1225_201839 · VALID LAYOUT`,
  read in a follow-up UI dump after the report dialog was closed with Back (`a2b.log` ran while
  the dialog was still open, so its Checkpoints scan logged `CKPT: []` and only the report text
  was read there). Report header `app: 1.21.0 (versionCode 34) · package com.iqmax.ima`; the
  dialog was closed with Back this time (not with `CLOSE`).
* Updater after the release: before `Check now`: `Installed: v1.21.0 · source:
  github.com/kengineerog/phonetrainerapp / Up to date: v1.21.0 (latest release: v1.20.0). / Last
  check: 2026-12-25 20:58:23`; after `Check now`: `Up to date: v1.21.0 (latest release: v1.21.0).
  / Last check: 2026-12-25 21:07:37`. GitHub release v1.21.0: id 498063659, created
  2026-12-26T05:06:44Z, published 05:07:02Z, asset `IMA-Trainer-1.21.0.apk` 11,717,784 bytes,
  digest `sha256:8a219cee44b0569f17a5e907cf010cbba24868e30e376298f4a353b2e3e855ca`, state uploaded.
* Crash buffer: 0 FATAL lines for `com.iqmax.ima`.
* Not exercised: the `Train more` toast paths (`no valid checkpoint`, `run already active`) and
  its hidden state after the last valid checkpoint is deleted (visibility is updated in the hint
  block with the valid list); `Train more` with the Standard or Long budget; a physical phone
  (arm64 library not run).

### v1.19.1 post-release verification (2026-12-26): virtual SD card, same-bytes continue, manual save without a stream, fresh weights (build 474, emulator API 37, x86_64)

* Why: the v1.19.1 audit and PROJECT_STATUS priority 4 named the remaining unverified edges:
  removable microSD storage (the `tokenStreamStorage = "saf"` → report `microSD` branch and the
  removable-volume detection), a checkpoint continued on the same stream bytes under another
  name, a manual save made while the session stream is unknown, and a fresh-weights run on the
  current build. No app code changed in this pass (build 474, 55 host tests unchanged).
* Virtual SD card: `mksdcard.exe 512M …/sdcard.img`; the first emulator start with
  `-sdcard …/sdcard.img` wrote an overlay `sdcard.img.qcow2` next to the base image (the base
  `sdcard.img` is the blank image written by `mksdcard`; guest writes go to the overlay — a card
  built from the base file alone showed no `ima_sd`), so both files were copied into
  `~/.android/avd/ima_test.avd/`. Plain starts (`emulator -avd ima_test -no-window -no-audio
  -no-boot-anim -no-snapshot -gpu swiftshader_indirect`, no `-sdcard`) then mount the card as
  `public:253,80 mounted 0000-0000` at `/storage/0000-0000`.
  * The first boot after adding the card showed a `System UI isn't responding` dialog (dismissed
    with `Wait`); the next boots did not show it. The app showed no ANR dialog and no FATAL line
    in the crash buffer.
  * Storage folder: Settings → `Choose storage folder` → picker drawer → `SDCARD` root (blocked:
    `Can't use this folder`) → `CREATE NEW FOLDER` → `ima_sd` → `USE THIS FOLDER` → `ALLOW`.
    Settings showed `Storage target: microSD (SDCARD) · free 510.0 MB of 510.0 MB / SAF root:
    content://com.android.externalstorage.documents/tree/0000-0000%3Aima_sd / Layout:
    ima/raw_<dataset>/ (raw files) · ima/tokenized/ (token streams) / ✓ Datasets and tokenized
    streams are written to microSD.`
* SAF token stream on the card: Training tab → `Tokenize raw file…` → `[internal] test.csv
  (116.4 KB)` wrote `/storage/0000-0000/ima_sd/ima/tokenized/test.csv_9331.tokens` (209,388
  bytes, 52,347 tokens). `adb shell sha256sum` of that file and of the primary-storage SAF file
  `test.csv_63105.tokens` gave the same full SHA-256
  `fb0efecebfaf9e74fd85433598d1f0af9b49a2c345fe60004f192b47326e739c` (the internal
  `test.csv_95402.tokens` stays unreadable on the release build).
* Same bytes under another name (continued run on the SD stream): Dashboard,
  `Latest valid: proto_1225_183855` (2,020 tokens, bound to `test.csv_63105.tokens`), hint `…
  from token 2,020. A stream that cannot fill the budget from there, or is not the stream the
  checkpoint trained on, is refused before training.` Start: accepted (the identities match),
  READY in 139 s: `continued from proto_1225_183855 (2,020 tokens trained before this run)`,
  `data: test.csv_9331.tokens`, `token stream: test.csv_9331.tokens (52,347 tokens, microSD)`,
  `starts at token 2,020`, `32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.96 tok/s ·
  3957 ms/chunk`, `EMA 19.232 · next-token 11.958`, `top-1 2.8%`, `unseen: NLL 11.713 (16.90
  bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`,
  `vs previous Quick run (32 chunks): next-token loss −0.106 · loss EMA +0.285 · top-1 accuracy
  +1.6% · unseen NLL −0.439 · speed +0.16 tok/s`, checks 7 / 7, checkpoint `proto_1225_191506`
  (2,517 tokens, card `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens`); history
  `#1  12-25 19:17 · Quick 32 chunks · from proto_1225_183855 (2,020 tokens before) / 497 tokens
  · EMA 19.232 · next 11.958 · top-1 2.8% · eval 11.713 / 3.96 tok/s · proto_1225_191506`.
* Manual save without a known session stream: Checkpoints → `Load` on `PROTO_1225_144823` (no
  `stream.json`) → top action `Save checkpoint` → `MANUAL_1225_192056 · VALID LAYOUT` with
  `tokens: 1024 · steps: 1024 / last NLL: 13.6547 … / stream: not recorded`. Dashboard spinner
  `Latest valid: manual_1225_192056` (the newest valid checkpoint): hint `Continue (latest valid
  checkpoint): load manual_1225_192056 (1,024 tokens trained) first, … from token 1,024. A
  stream that cannot fill the budget from there is refused before training.` (no different-stream
  clause). The manual checkpoint was deleted again.
* Fresh-weights run on build 474: start-mode spinner → `Start: fresh weights`; Start → READY in
  156 s: `start: fresh weights (same deterministic start every run)`, `data:
  test.csv_9331.tokens`, `token stream: test.csv_9331.tokens (52,347 tokens, microSD)`, `32
  chunks · 512 tokens of max 512 (chunks stop at EOS) · 3.83 tok/s · 4226 ms/chunk`, `EMA 18.616
  · next-token 11.997`, `top-1 3.3%`, `unseen: NLL 11.833 (17.07 bits/token) on 128 tokens after
  the trained part`, `vs previous Quick run (32 chunks): next-token loss +0.040 · loss EMA
  −0.615 · top-1 accuracy +0.5% · unseen NLL +0.121 · speed −0.13 tok/s`, checks 7 / 7,
  checkpoint `proto_1225_192310` (512 tokens, `stream: test.csv_9331.tokens · fb0efecebfaf… ·
  52,347 tokens`); history `#1  12-25 19:25 · Quick 32 chunks · fresh weights / 512 tokens · EMA
  18.616 · next 11.997 · top-1 3.3% · eval 11.833 / 3.83 tok/s · proto_1225_192310`. The start
  mode was switched back to `Start: continue from a checkpoint`; the spinner shows `Latest valid:
  proto_1225_192310` with the different-stream clause in its hint.
* After a cold reboot (same plain emulator command): `public:253,80 mounted 0000-0000`,
  `/storage/0000-0000/ima_sd/ima/tokenized/test.csv_9331.tokens` present, Settings still showed
  `Storage target: microSD (SDCARD) … ✓ Datasets and tokenized streams are written to
  microSD.`, Dashboard restored `READY`, `Start: continue from a checkpoint`, `Latest valid:
  proto_1225_192310`; the post-reboot hint probe was cut at 240 characters (`… from tok`), and
  the next pre-reboot capture of the same state ended `… from token 512. A stream that cannot
  fill the budget from there, or is not the stream the checkpoint trained on, is refused before
  training.`; updater `Installed:
  v1.19.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.19.1 (latest release:
  v1.19.1). / Last check: 2026-12-25 19:38:49`.
* Crash buffer: 0 FATAL lines for `com.iqmax.ima`.
* Not exercised: a corrupted or oversized `stream.json` on the device and an unreadable stream
  (app storage is private on the release build; host tests cover parse/read), and anything on a
  physical phone.

### v1.19.1 Precise Continue hint, `SAF folder` report label, SAF continued runs and export/import (emulator API 37, x86_64)

* Why: the v1.19.0 audit named a hint overclaim (the Dashboard hint named the different-stream
  refusal even for checkpoints without `stream.json`, which are accepted on any stream), and the
  SAF-folder continued run showed the report calling a non-removable SAF folder `microSD`
  (PROJECT_STATUS priority 4: continued prototype run on a SAF token stream).
* Code: `PrototypeFormat.kt` (`continueHint(loadName, processedTokens, chosen, streamRecorded)`:
  the clause `, or is not the stream the checkpoint trained on,` appears only when
  `streamRecorded` is true; KDoc updated); `DashboardScreen.kt` (passes `load.stream != null`);
  `Auto.kt` (`tokenStreamStorage` = `saf` when the SAF document is on removable storage,
  `saf_folder` on non-removable storage, `app` for internal storage); `PrototypeReport.kt`
  (prints `microSD`, `SAF folder` or `internal`; unknown/absent value → `internal` as before);
  `PrototypeTextTest.kt` (new test `continueHintNamesTheDifferentStreamRefusalOnlyWhenAStreamIsRecorded`,
  the existing hint calls pass `true`, one report assertion for `saf_folder`; 30 tests);
  `app/build.gradle.kts` (version 1.19.1, versionCode 32). No engine, tokenizer, JNI or
  checkpoint-layout change.
* Host JVM tests: build 473 `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 4m 1s (first compile of the round), 0 `w:` lines, 55 tests (`ConfigSplitIndexTest`
  9, `PrototypeStoreTest` 10, `PrototypeTextTest` 30, `StreamIdentityTest` 6), 0 skipped, 0
  failed, 0 errors. Build 474 (after the `saf_folder` label change) → BUILD SUCCESSFUL in 2m 36s,
  0 `w:` lines, same 55 tests, 0 failed.
* Release build 474 (final): APK 11,709,272 bytes, SHA-256
  `24025597e3dc378df6dd81f222e012606e0ad21af5673cf64aba6647b7d5c1bf`, versionCode 32, versionName
  1.19.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). First build 473 (before
  the label fix): 11,709,212 bytes, SHA-256
  `e96bf63d93b7667b32f704c352462e1370303db7259f1a7ca02f8e88aa50d73a`. `dist/` holds only the
  build 474 APK (`dist/IMA-Trainer-1.19.1.apk`).
* Emulator: API 37, `x86_64`, 4 cores; the AVD has no SD card (`/storage` holds `emulated` and
  `self` only; `sm list-volumes all` lists no public volume), so the storage folder is
  `Documents/ima_saf` on primary storage (folder created with `adb shell mkdir -p`, chosen in
  Settings with the SAF tree picker: Documents → ima_saf → USE THIS FOLDER → ALLOW). Settings then
  showed `Storage target: SAF folder · free 6.74 GB of 9.70 GB / SAF root:
  content://com.android.externalstorage.documents/tree/primary%3ADocuments%2Fima_saf`.
  * SAF token stream: Training tab → `Tokenize raw file…` → `[internal] test.csv (116.4 KB)`
    wrote `/sdcard/Documents/ima_saf/ima/tokenized/test.csv_63105.tokens` (209,388 bytes =
    52,347 tokens; `adb shell sha256sum` gives
    `fb0efecebfaf9e74fd85433598d1f0af9b49a2c345fe60004f192b47326e739c`, whose first 12 hex digits
    `fb0efecebfaf…` equal the fingerprint the v1.19.0 mismatch error showed for the internal
    `test.csv_95402.tokens`. The full hash of the internal file was not read on the release
    build, so content equality is not proven; the names differ).
  * Build 473, Dashboard with `Latest valid: proto_1225_174926` (bound to
    `input.txt_82186.tokens`): hint ended `… from token 2,020. A stream that cannot fill the
    budget from there, or is not the stream the checkpoint trained on, is refused before
    training.` Start: ERROR after 6 s: `The checkpoint proto_1225_174926 was trained on the token
    stream input.txt_82186.tokens (fingerprint 9a079d600eb3…); the selected token stream
    test.csv_63105.tokens is a different stream (fingerprint fb0efecebfaf…). Its processed-token
    count belongs to the stream it trained on. Pick another checkpoint or use fresh weights.` No
    job started and no checkpoint was added: the mismatch was computed over the SAF document.
  * Build 473, spinner → `proto_1225_144823 · 1,024 tokens` (unbound): hint ended `… from token
    1,024. A stream that cannot fill the budget from there is refused before training.` (no
    different-stream clause). Start: READY in 147 s, `continued from proto_1225_144823 (1,024
    tokens trained before this run)`, `data: test.csv_63105.tokens`, `starts at token 1,024`,
    `32 chunks · 499 tokens of max 512 (chunks stop at EOS) · 3.80 tok/s`, `EMA 19.233 ·
    next-token 12.116`, `top-1 0.4%`, `unseen: NLL 11.939 (17.22 bits/token) on 128 tokens after
    the trained part · uniform reference 12.453 (ln 256,000)`, checks 7 / 7, checkpoint
    `proto_1225_182647`; the report still printed `token stream: test.csv_63105.tokens (52,347
    tokens, microSD)` (the wrong label this round fixes); the new card showed `stream:
    test.csv_63105.tokens · fb0efecebfaf… · 52,347 tokens`, and the older cards showed `stream:
    input.txt_82186.tokens · 9a079d600eb3… · 480,812 tokens` or `stream: not recorded`.
  * Build 474 (`versionName=1.19.1`), restored chosen `proto_1225_144823` (unbound): hint `…
    from token 1,024. A stream that cannot fill the budget from there is refused before
    training.` (no clause). Spinner → `Latest valid: proto_1225_182647` (bound, SAF stream):
    hint `… load proto_1225_182647 (1,523 tokens trained) first, … from token 1,523. A stream
    that cannot fill the budget from there, or is not the stream the checkpoint trained on, is
    refused before training.` Start: READY in 152 s, `continued from proto_1225_182647 (1,523
    tokens trained before this run)`, `token stream: test.csv_63105.tokens (52,347 tokens, SAF
    folder)`, `starts at token 1,523`, `497 tokens … 3.80 tok/s · 4123 ms/chunk`, `EMA 18.947 ·
    next-token 12.064`, `top-1 1.2%`, `unseen: NLL 12.151 (17.53 bits/token) on 128 tokens after
    the trained part`, `vs previous Quick run (32 chunks): next-token loss −0.052 · loss EMA
    −0.286 · top-1 accuracy +0.8% · unseen NLL +0.213 · speed −0.00 tok/s`, checkpoint
    `proto_1225_183855`; history `#1  12-25 18:41 · Quick 32 chunks · from proto_1225_182647
    (1,523 tokens before) / 497 tokens · EMA 18.947 · next 12.064 · top-1 1.2% · eval 12.151 /
    3.80 tok/s · proto_1225_183855`; cards: `proto_1225_183855` and `proto_1225_182647` show
    `stream: test.csv_63105.tokens · fb0efecebfaf… · 52,347 tokens`, `proto_1225_174926` and
    `proto_1225_174356` show `stream: input.txt_82186.tokens · 9a079d600eb3… · 480,812 tokens`,
    `proto_1225_161931` shows `stream: not recorded`.
  * Export: Checkpoints → `Export .zip…` on `PROTO_1225_183855` → the picker opened in `ima_saf`
    with `ima_ckpt_proto_1225_183855.zip` → SAVE wrote 67,224,749 bytes (`export: … 64.1 MB · 9
    files · 5190 ms`). `adb pull` + zip listing: 9 files under `proto_1225_183855/`, including
    `stream.json` 151 bytes: `{"version":1,"name":"test.csv_63105.tokens","bytes":209388,
    "tokens":52347,"sha256":"fb0efecebfaf9e74fd85433598d1f0af9b49a2c345fe60004f192b47326e739c"}`.
  * Import: a copy of the zip with the folder renamed `proto_imp_test` was pushed to the SAF
    folder and imported with Checkpoints → `Import .zip…` (`import: proto_imp_test · 64.1 MB · 9
    files · 3535 ms`); the card `PROTO_IMP_TEST · VALID LAYOUT` showed `stream:
    test.csv_63105.tokens · fb0efecebfaf… · 52,347 tokens`; `Verify` reported `verify:
    proto_imp_test: manifest + blobs verified, loaded`; then `Delete` → `Delete proto_imp_test?`
    → DELETE removed the card.
  * Crash buffer: 0 FATAL lines for `com.iqmax.ima`.
* Release record: published as GitHub release `v1.19.1` (id 497973367, tag and `main` at commit
  `2e84c01`, created 2026-12-26T02:50:18Z, published 2026-12-26T02:50:28Z); `/releases/latest`
  returned the asset `IMA-Trainer-1.19.1.apk` 11,709,272 bytes with digest
  `sha256:24025597e3dc378df6dd81f222e012606e0ad21af5673cf64aba6647b7d5c1bf` (state `uploaded`),
  tag ref `v1.19.1` (annotated tag `9b98e22c0985`) = commit `2e84c01f99f7`; the in-app updater on
  build 474 then reported `Installed: v1.19.1 · source: github.com/kengineerog/phonetrainerapp /
  Up to date: v1.19.1 (latest release: v1.19.1).` (`Last check: 2026-12-25 18:50:59`).
* Not exercised in v1.19.1: removable microSD storage (the AVD has no SD card; the SAF folder is
  on primary storage and Settings marks it "not on removable storage" as designed; the
  `tokenStreamStorage = "saf"` → report `microSD` branch is covered only by the host test), a
  manual save with no known session stream, a fresh-weights run on build 474, a continued run of
  a checkpoint on the same stream bytes under another name, an unreadable stream, a corrupted or
  oversized `stream.json` on the device, and anything on a physical phone. (Later covered in the
  "v1.19.1 post-release verification" section above: virtual SD card / removable microSD, same
  bytes under another name, manual save without a known stream, fresh weights.)
* Audit follow-up (test and docs only, APK unchanged): the `saf_folder` report assertion in
  `PrototypeTextTest` was simplified to a direct `folder[3]` check, and the SAF stream wording
  now says only what was measured (the 12-hex fingerprint matches the v1.19.0 fingerprint of
  internal `test.csv_95402.tokens`; the full internal hash was not read). Host tests after the
  change: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 1m 3s,
  0 `w:` lines, 55 tests, 0 failed. `assembleRelease` rebuilt the APK because AGP embeds
  `META-INF/version-control-info.textproto`: the rebuilt file (`50a6110a6efd…`, 11,709,276
  bytes) differs from build 474 (`24025597e3dc…`, 11,709,272 bytes) only in that entry — all 888
  other zip entries have identical CRCs. `dist/` and the GitHub release keep the
  emulator-verified build 474.

### v1.19.0 Token-stream identity in checkpoints (emulator API 37, x86_64)

* Why: a continued prototype run starts at token N = the checkpoint's processed-token count. That
  count is a position in the stream the checkpoint trained on, but the checkpoint did not record
  its stream, so a new tokenization or another stream silently started at token N of the wrong
  stream (PROJECT_STATUS priority 4).
* Code: new `StreamIdentity.kt` (SHA-256 of the whole stream file with name, bytes and tokens;
  sidecar `stream.json` version 1, at most 4,096 bytes; `hash`, `parse`, `toJson`, `read`,
  `write`, `short`); `Engine.kt` (`sessionStream`; `stream: StreamIdentity? = null` on
  `startTraining`/`startTrainingUri`; `stream.json` written on `done`/`stopped` runs and manual
  saves, read on `loadCheckpoint`, cleared by `resetSession`, Training-tab and error runs);
  `Auto.kt` (`streamId` in step 3, `streamSha256` in the result, mismatch refusal before
  `Engine.loadCheckpoint`, `stream` passed to training); `CheckpointStore.kt` (`Info.stream`);
  `PrototypeFormat.kt` (`streamMismatchError`, hint text); `CheckpointsScreen.kt` (stream line,
  card description); `app/build.gradle.kts` (version 1.19.0, versionCode 31). No engine,
  tokenizer or JNI change.
* Host JVM tests: final `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 48 s (assembleRelease up-to-date from the same sources). 0 `w:` lines;
  `ConfigSplitIndexTest` 9, `PrototypeStoreTest` 10, `PrototypeTextTest` 29,
  `StreamIdentityTest` 6 → 54 tests, 0 skipped, 0 failed, 0 errors. Earlier attempts of build 472
  failed before this pass: first a compile error in `TrainingService.kt` (the optional `stream`
  parameter was placed after `onDone`, so the trailing-lambda calls no longer resolved; it was
  moved before `onDone`), then test-only assertion failures in `StreamIdentityTest` (`JSONObject`
  key order is alphabetical, so field checks replaced a fixed prefix check; `bytes = 17` with
  `tokens = 4` is valid integer division, so the mismatch case became `bytes = 20`). Some of
  those failed build logs were overwritten by an overlapping Gradle run, so their timings are
  not recorded here.
* Release build 472: APK 11,709,120 bytes, SHA-256
  `8cb07571fa1e047d7177e548b14e511de48323bcc8b5d31b12687ca5698b4eb5`, versionCode 31, versionName
  1.19.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`).
* Emulator: API 37, `x86_64`, 4 cores; build 472 installed over the v1.18.1 data
  (`versionName=1.19.0`).
  * Checkpoints created before build 472 (for example `proto_1225_161931`, `proto_1225_155923`,
    `proto_1225_153558`, `proto_1225_151401`, `proto_1225_144823`) showed `stream: not
    recorded`.
  * Dashboard hint for the restored chosen checkpoint: `Fresh: reset the session to the same
    deterministic weights before training. Continue (chosen checkpoint): load proto_1225_144823
    (1,024 tokens trained) first, then train the selected budget on the next part of the token
    stream, from token 1,024. A stream that cannot fill the budget from there, or is not the
    stream the checkpoint trained on, is refused before training.`
  * Continued run 1 (unbound checkpoint, identity unknown): `proto_1225_144823` (1,024 tokens) on
    the internal stream `input.txt_82186.tokens` (480,812 tokens) → READY after 148 s: `budget:
    Quick (32 chunks) / start: continued from proto_1225_144823 (1,024 tokens trained before this
    run) / … / token stream: input.txt_82186.tokens (480,812 tokens, internal) / training: 32
    chunks · 499 tokens of max 512 (chunks stop at EOS) · 3.82 tok/s · 4124 ms/chunk · starts at
    token 1,024 / … / unseen: NLL 12.348 (17.81 bits/token) on 128 tokens after the trained part`
    `· uniform reference 12.453 (ln 256,000) / vs previous Quick run (32 chunks): next-token loss
    +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed +1.65 tok/s`,
    checks `7 / 7 passed`, `✓ checkpoint: proto_1225_174356 · 64.1 MB · weights 32,000,000 B +
    manifest ok`, run history `6 runs` (`#1 12-25 17:46 · Quick 32 chunks · from proto_1225_144823
    (1,024 tokens before) / 499 tokens · EMA 18.678 · next 11.911 · top-1 1.6% · eval 12.348 /
    3.82 tok/s · proto_1225_174356`). Checkpoints tab: `PROTO_1225_174356` (tokens 1523, steps
    1523) showed `vocab lock: 69afe6f26e40759a… / stream: input.txt_82186.tokens ·
    9a079d600eb3… · 480,812 tokens`; older checkpoints showed `stream: not recorded`.
  * Continued run 2 (bound checkpoint, same stream): the spinner popup opened on `proto_1225_161931
    · 1,523 tokens` …; one swipe down inside the popup showed `Latest valid: proto_1225_174356`;
    choosing it showed the hint `… Continue (latest valid checkpoint): load proto_1225_174356
    (1,523 tokens trained) first, then train the selected budget on the next part of the token
    stream, from token 1,523. A stream that cannot fill the budget from there, or is not the
    stream the checkpoint trained on, is refused before training.` Start → READY after 144 s:
    `start: continued from proto_1225_174356 (1,523 tokens trained before this run)`, `starts at
    token 1,523`, 32 chunks · 497 tokens, 3.86 tok/s, 4054 ms/chunk, unseen NLL 11.982 on 128
    tokens, checks `7 / 7 passed`, `✓ checkpoint: proto_1225_174926 · 64.1 MB`. Checkpoints tab:
    `PROTO_1225_174926` (tokens 2020) and `PROTO_1225_174356` (tokens 1523) both showed
    `stream: input.txt_82186.tokens · 9a079d600eb3… · 480,812 tokens`.
  * Manual save in the Checkpoints tab (Actions → Save checkpoint) after run 2:
    `MANUAL_1225_180227 · VALID LAYOUT`, `tokens: 2020 · steps: 2020 … / stream:
    input.txt_82186.tokens · 9a079d600eb3… · 480,812 tokens` (the session stream carried over);
    deleted again with the card's Delete button (`Delete manual_1225_180227?` → DELETE); the
    newest checkpoint returned to `PROTO_1225_174926`.
  * Tokenize another raw file (Training tab → Tokenize raw file… → `[internal] test.csv (116.4
    KB)`): new stream `[internal] test.csv_95402.tokens (204.5 KB · ~52,347 tokens)`.
  * Continued run 3 (bound checkpoint, different stream): Dashboard hint `… Continue (latest valid
    checkpoint): load proto_1225_174926 (2,020 tokens trained) first, … from token 2,020. …`; Start
    → after 5 s the card showed `ERROR` and `Last automatic run failed: The checkpoint
    proto_1225_174926 was trained on the token stream input.txt_82186.tokens (fingerprint
    9a079d600eb3…); the selected token stream test.csv_95402.tokens is a different stream
    (fingerprint fb0efecebfaf…). Its processed-token count belongs to the stream it trained on.
    Pick another checkpoint or use fresh weights. / Press Start to try again.` Checkpoints tab
    after the refusal: the newest checkpoint was still `PROTO_1225_174926`; no checkpoint was
    added, no training started.
  * Updater before this release: `Installed: v1.19.0 · source:
    github.com/kengineerog/phonetrainerapp / Up to date: v1.19.0 (latest release: v1.18.1). /
    Last check: 2026-12-25 18:00:14`.
  * `adb logcat -d -b crash`: two FATAL EXCEPTION entries from the `uiautomator` dump process
    (`UiAutomationService … already registered!`, `com.android.uiautomator.core.UiAutomationShellWrapper`),
    none from `com.iqmax.ima` (crash-buffer lines with `com.iqmax.ima`: 0).
* Release record: published as GitHub release `v1.19.0` (id 497943820, tag and `main` at commit
  `916fc4b`, created 2026-12-26T02:07:37Z); `/releases/latest` returned the asset
  `IMA-Trainer-1.19.0.apk` 11,709,120 bytes with digest
  `sha256:8cb07571fa1e047d7177e548b14e511de48323bcc8b5d31b12687ca5698b4eb5` (state `uploaded`),
  tag ref `v1.19.0` = commit `916fc4b18d01`; the in-app updater on build 472 then reported `Up to
  date: v1.19.0 (latest release: v1.19.0).` (`Last check: 2026-12-25 18:08:20`); the README on
  `main` (contents API) holds the v1.19.0 row with the same size and SHA-256.
* Not exercised in v1.19.0: a fresh-weights run on build 472, a manual save without a known
  session stream, export then import of a checkpoint with `stream.json` on the device, a
  continued run on a microSD/SAF token stream (the identity over a SAF document and the SAF
  descriptor seek), an unreadable stream (`StreamIdentity.hash` returns null → accepted), the
  same stream bytes under another name on the device, a corrupted or oversized `stream.json` on
  the device (host tests cover parse/read), the report dialog on build 472, and anything on a
  physical phone.

### v1.18.1 audit pass: helper tidy, `Latest valid` branch and doc consistency fixes (emulator API 37, x86_64)

* Why: the v1.18.0 audit named small gaps: the `PrototypeFormat` header comment described only
  the pipeline and the report and said all helpers take JSON values; `continueHint` tested the
  null count twice and formatted the number twice; the `Latest valid` branch had not been
  observed on the device; the CHANGELOG states UTC dates but v1.18.0 was dated 2026-12-25 (commit
  `73d2dbe` is 2026-12-26T00:30Z); PROJECT_STATUS still had `PrototypeFormat` 71 lines and
  `gradle` instead of `./gradlew`; README had one 128-column line; `docs/ARCHITECTURE.md` had a
  double "and"; the guards skip an unknown stream length (0), which the hint does not mention.
* Code: `PrototypeFormat.kt` (90 → 89 lines): header comment corrected (pipeline, Dashboard and
  report; JSON values or plain fields); `continueHint` computes
  `val n = processedTokens?.let { String.format(Locale.US, "%,d", it) }` once and branches on `n`;
  the returned strings are unchanged. `app/build.gradle.kts`: version 1.18.1, versionCode 30. No
  other source change.
* Host JVM tests: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  3m 11s; 0 `w:` lines; `ConfigSplitIndexTest` 9 tests, `PrototypeStoreTest` 10 tests,
  `PrototypeTextTest` 28 tests (the unchanged exact-string hint test passes with the tidied
  helper) → 47 tests, 0 skipped, 0 failed, 0 errors.
* Release build: APK 11,701,228 bytes, SHA-256
  `2f8ae75308645c7a881e14f4c89921801cbc2aa0fd5a360a69d764f79b00a976`, versionCode 30, versionName
  1.18.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`).
* Emulator environment: after the build 470 checks the emulator guest shell stopped answering (a
  `uiautomator dump` issued outside the test scripts hung); `adb reboot` and `adb emu kill` timed
  out, so the emulator process was ended and the AVD `ima_test` was cold-booted (`-no-snapshot`,
  headless). App data survived: `versionName=1.18.0` before the install, chosen checkpoint,
  checkpoints and 12-run history intact. The first launch after the cold boot showed a `System UI
  isn't responding` dialog (dismissed with Wait); the app was not involved.
* Emulator (API 37, `x86_64`), build 471 installed over the build 470 data
  (`versionName=1.18.1`):
  * Dashboard, restored chosen checkpoint `proto_1225_144823 · 1,024 tokens`: hint `Fresh: reset
    the session to the same deterministic weights before training. Continue (chosen checkpoint):
    load proto_1225_144823 (1,024 tokens trained) first, then train the selected budget on the
    next part of the token stream, from token 1,024. A stream that cannot fill the budget from
    there is refused before training.`
  * Checkpoint spinner popup: opened showing `proto_1225_161931 · 1,523 tokens` down to
    `proto_1225_110754 · 512 tokens`; one swipe down inside the popup (540,1400 → 540,1900,
    800 ms) brought `Latest valid: proto_1225_161931` to the top (bounds 66,1153–882,1245).
    Chose it: hint `Fresh: reset the session to the same deterministic weights before training.
    Continue (latest valid checkpoint): load proto_1225_161931 (1,523 tokens trained) first,
    then train the selected budget on the next part of the token stream, from token 1,523. A
    stream that cannot fill the budget from there is refused before training.` After a
    force-stop and relaunch the spinner showed `Latest valid: proto_1225_161931` and the same
    hint.
  * Chose `proto_1225_144823 · 1,024 tokens`: spinner `proto_1225_144823 · 1,024 tokens`, hint
    `Continue (chosen checkpoint): … from token 1,024 …`; after a force-stop and relaunch the
    same spinner and hint (the saved choice survives).
  * Report dialog: `app: 1.18.1 (versionCode 30) · package com.iqmax.ima`, `status: READY`,
    `RUN HISTORY (newest first, 12 runs)`; closed with BACK.
  * Settings → Check now before the v1.18.1 release was published: `Installed: v1.18.1 · source:
    github.com/kengineerog/phonetrainerapp / Up to date: v1.18.1 (latest release: v1.18.0). /
    Last check: 2026-12-25 17:09:20`.
  * No app FATAL EXCEPTION (`logcat -b crash` has no `FATAL` line); `/sdcard/ui.xml` removed.
* Not exercised in v1.18.1: a training run on build 471 (the source change is the helper body
  used by the hint and a comment; the returned hint strings were read on the device and the 47
  host tests pass), the `(trained token count unknown)` branch on a device (no real checkpoint
  lacks `processedTokens`), a fresh-weights run, the short-stream and offset refusals, a
  continued run on a microSD/SAF token stream, a manual check, the report of an `error` or
  `interrupted` result, the report dialog button labels, and anything on a physical phone.
* Release record: published as GitHub release `v1.18.1` (id 497904558, tag and `main` at commit
  `9b3f4ac`, created 2026-12-26T01:11:39Z). GitHub API `/releases/latest` returned tag `v1.18.1`,
  draft false, prerelease false, asset `IMA-Trainer-1.18.1.apk` 11,701,228 bytes, digest
  `sha256:2f8ae75308645c7a881e14f4c89921801cbc2aa0fd5a360a69d764f79b00a976`, state `uploaded`; the
  tag ref points to `9b3f4ac`; the README on `main` (contents API) holds the v1.18.1 row and
  `All thirty`.
* In-app updater after the v1.18.1 release was published: Settings → Check now reported
  `Installed: v1.18.1 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.18.1
  (latest release: v1.18.1).`, `Last check: 2026-12-25 17:13:47`. (A check seconds earlier, at
  17:13:11, still saw `latest release: v1.18.0`.)

### v1.18.0 Dashboard Continue hint corrected and moved to a pure helper (emulator API 37, x86_64)

* Why: the hint under the start-mode spinners still said a continued run trains the selected
  budget "again from the start of the token stream". Since v1.17.0 a continued run trains the
  next part of the stream from the checkpoint's processed-token count, so the hint was wrong. It
  is now built by `PrototypeFormat.continueHint(loadName, processedTokens, chosen)` and names the
  start token and the short-stream refusal.
* Host JVM tests: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  3m 12s; 0 `w:` lines; `ConfigSplitIndexTest` 9 tests, `PrototypeStoreTest` 10 tests,
  `PrototypeTextTest` 28 tests (one new: `continueHintNamesTheStartTokenAndTheShortStreamRefusal`
  covers the chosen checkpoint with 1,024 tokens, the latest-valid branch with an unknown count,
  0 tokens and 8,192 tokens) → 47 tests, 0 skipped, 0 failed, 0 errors.
* Release build: APK 11,701,240 bytes, SHA-256
  `20c5243c199733ee4629ecc5128d942266845c6ee936bba2b910d363c2ffd02c`, versionCode 29, versionName
  1.18.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). No native or tokenizer
  source changed.
* Emulator (API 37, `x86_64`), build 470 installed over the build 469 data (`adb install -r` →
  `Success`, `versionName=1.18.0`):
  * Dashboard, restored chosen checkpoint `proto_1225_144823 · 1,024 tokens`; hint: `Fresh: reset
    the session to the same deterministic weights before training. Continue (chosen checkpoint):
    load proto_1225_144823 (1,024 tokens trained) first, then train the selected budget on the
    next part of the token stream, from token 1,024. A stream that cannot fill the budget from
    there is refused before training.`
  * Checkpoint spinner popup (build 470): `proto_1225_161931 · 1,523 tokens`, `proto_1225_155923
    · 1,523 tokens`, `proto_1225_153558 · 1,010 tokens`, `proto_1225_151401 · 512 tokens`, ….
    Choosing `proto_1225_161931 · 1,523 tokens`: spinner showed it, hint `Continue (chosen
    checkpoint): load proto_1225_161931 (1,523 tokens trained) first, then train the selected
    budget on the next part of the token stream, from token 1,523. A stream that cannot fill the
    budget from there is refused before training.` Choosing `proto_1225_144823 · 1,024 tokens`
    again restored the first hint. (On build 470 the popup opened on the chosen entry and listed
    entries from `proto_1225_161931` down, so the `Latest valid:` entry was not reached in that
    check; it was reached on build 471 — see §v1.18.1.)
  * Continued Quick run from `proto_1225_144823` (READY after 260 s): `start: continued from
    proto_1225_144823 (1,024 tokens trained before this run)`; `training: 32 chunks · 499 tokens
    of max 512 (chunks stop at EOS) · 2.18 tok/s · 7255 ms/chunk · starts at token 1,024`; `loss:
    EMA 18.678 · next-token 11.911 · MTP 8.443`; `accuracy: top-1 1.6%`; `checkpoint:
    proto_1225_161931 (see Checkpoints)`; `unseen: NLL 12.348 (17.81 bits/token) on 128 tokens
    after the trained part · uniform reference 12.453 (ln 256,000)`; `vs previous Quick run (32
    chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000
    · speed −0.02 tok/s` (same values as the 16:03 run from the same checkpoint: the fresh start
    and the training path are deterministic; only the speed differs); `AUTOMATIC CHECKS  7 / 7
    passed` (`✓ training: 32 / 32 chunks · 499 tokens of max 512 (chunks stop at EOS)`, `✓
    checkpoint: proto_1225_161931 · 64.1 MB · weights 32,000,000 B + manifest ok`, `✓ unseen: NLL
    12.348 …`, `✓ samples: 3 / 3 prompts returned tokens · readable text: 3 / 3`); `RUN HISTORY —
    newest first (6 runs)`: `#1  12-25 16:23 · Quick 32 chunks · from proto_1225_144823 (1,024
    tokens before) / 499 tokens · EMA 18.678 · next 11.911 · top-1 1.6% · eval 12.348 / 2.18
    tok/s · proto_1225_161931`, `#2` the 16:03 run. The hint after the run still names `from
    token 1,024`.
  * Report dialog: `app: 1.18.0 (versionCode 29) · package com.iqmax.ima`, `status: READY`,
    `AUTOMATIC CHECKS (7 / 7 passed)`, `LAST MANUAL CHECK (not part of the automatic result)`,
    `RUN HISTORY (newest first, 12 runs)`, `#1  12-25 16:23 · Quick 32 chunks · from
    proto_1225_144823 (1,024 tokens before)`; closed with BACK.
  * No app FATAL EXCEPTION (`logcat -b crash` has no `FATAL` line); `/sdcard/ui.xml` removed.
* Not exercised in v1.18.0: a fresh-weights run on build 470, the short-stream and offset
  refusals, a continued run on a microSD/SAF token stream, a manual check on build 470, the
  report of an `error` or `interrupted` result, the report dialog button labels, and anything on
  a physical phone. The `Latest valid` wording was observed on build 471 (see §v1.18.1).
* Release record: published as GitHub release `v1.18.0` (id 497871980, tag and `main` at commit
  `73d2dbe`). GitHub API `/releases/latest` returned tag `v1.18.0`, draft false, prerelease false,
  asset `IMA-Trainer-1.18.0.apk` 11,701,240 bytes, digest
  `sha256:20c5243c199733ee4629ecc5128d942266845c6ee936bba2b910d363c2ffd02c`, state `uploaded`; the
  tag ref points to `73d2dbe`; the README on `main` (contents API) holds the v1.18.0 row and
  `All twenty-nine`.
* In-app updater after the v1.18.0 release was published: Settings → Check now reported
  `Installed: v1.18.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.18.0
  (latest release: v1.18.0).`, `Last check: 2026-12-25 16:31:36`.

### v1.17.1 short-stream refusal and audit doc fixes (emulator API 37, x86_64)

* Host JVM tests: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  3m 32s; 0 `w:` lines; `ConfigSplitIndexTest` 9 tests, `PrototypeStoreTest` 10 tests,
  `PrototypeTextTest` 27 tests (one new) → 46 tests, 0 skipped, 0 failed, 0 errors. New in
  `PrototypeTextTest`: `shortStreamErrorUsesTheSmallestRemainingCountThatFillsTheBudget` checks
  the boundary `(budget − 1) × chunk + 2` for Quick (498: null at 498 left, error at 497; null for
  fresh 300 → error text with `300 tokens left from token 0`), Standard (2,034: error at 2,033)
  and Long (8,178: `0 tokens left from token 1,024`), the formatted error texts and null for an
  unknown stream length (0) or a zero budget / chunk size.
* Release build: APK 11,700,452 bytes, SHA-256
  `10e63ebf8bd693d0c3811759569810f0b77632a641ba2ccd3aa1a32ad2380a58`, versionCode 28, versionName
  1.17.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). No native or tokenizer
  source changed.
* Emulator (API 37, `x86_64`), build 469 installed over the build 468 data (`adb install -r` →
  `Success`, `versionName=1.17.1`):
  * Dashboard: the build 468 continued run restored with the new training line (`training: 32
    chunks · 498 tokens of max 512 (chunks stop at EOS) · 2.26 tok/s · 6971 ms/chunk · starts at
    token 512`), `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)` (`#1
    12-25 15:39 …`, `#2 12-25 15:18 …`). Report dialog: `app: 1.17.1 (versionCode 28) · package
    com.iqmax.ima`, `status: READY`, `unseen: NLL 11.764 …`, `AUTOMATIC CHECKS (7 / 7 passed)`,
    `LAST MANUAL CHECK (not part of the automatic result)`, `RUN HISTORY (newest first, 12 runs)`;
    closed with BACK. Settings: `Installed: v1.17.1 · source:
    github.com/kengineerog/phonetrainerapp / Up to date: v1.17.1 (latest release: v1.17.0). /
    Last check: 2026-12-25 15:57:20`.
  * Continued Quick run from the pre-v1.17.0 continued checkpoint `proto_1225_144823`: the
    checkpoint spinner listed `Latest valid: proto_1225_153558`, `proto_1225_153558 · 1,010
    tokens`, `proto_1225_151401 · 512 tokens`, `proto_1225_144823 · 1,024 tokens`, `proto_1225_140008
    · 1,024 tokens`, …; `proto_1225_144823 · 1,024 tokens` chosen; Start; READY after 257 s:
    * `start: continued from proto_1225_144823 (1,024 tokens trained before this run)`
    * `training: 32 chunks · 499 tokens of max 512 (chunks stop at EOS) · 2.20 tok/s · 7166
      ms/chunk · starts at token 1,024`
    * `loss: EMA 18.678 · next-token 11.911 · MTP 8.443`; `accuracy: top-1 1.6% · MTP top-1
      0.0%`; `depth: 2.32 cycles · flip rate 1.11e-03 · engram confidence 0.460`
    * `checkpoint: proto_1225_155923 (see Checkpoints)`
    * `unseen: NLL 12.348 (17.81 bits/token) on 128 tokens after the trained part · uniform
      reference 12.453 (ln 256,000)` (start token 1,024 + 499 = 1,523 by arithmetic; not shown)
    * `vs previous Quick run (32 chunks): next-token loss +0.151 · loss EMA −0.171 · top-1
      accuracy −2.4% · unseen NLL +0.584 · speed −0.06 tok/s`
    * `AUTOMATIC CHECKS  7 / 7 passed` (`✓ training: 32 / 32 chunks · 499 tokens of max 512
      (chunks stop at EOS)`, `✓ checkpoint: proto_1225_155923 · 64.1 MB · weights 32,000,000 B +
      manifest ok`, `✓ unseen: NLL 12.348 …`, `✓ samples: 3 / 3 prompts returned tokens ·
      readable text: 3 / 3`)
    * `RUN HISTORY — newest first (6 runs)`: `#1  12-25 16:03 · Quick 32 chunks · from
      proto_1225_144823 (1,024 tokens before) / 499 tokens · EMA 18.678 · next 11.911 · top-1
      1.6% · eval 12.348 / 2.20 tok/s · proto_1225_155923`; `#2` the 15:39 run.
  * No app FATAL EXCEPTION (`logcat -b crash` has no `FATAL` line); `/sdcard/ui.xml` removed.
* Not exercised in v1.17.1: the short-stream and offset refusals on the emulator (they need a
  stream shorter than the budget; the host tests cover both pure rules and each call site is one
  line in `AutoPrototype.run`), a continued run on a microSD/SAF token stream, a fresh-weights
  run on build 469, a manual check on build 469, the report of an `error` or `interrupted`
  result, the report dialog button labels, and anything on a physical phone.
* Release record: published as GitHub release `v1.17.1` (id 497853289, tag and `main` at commit
  `916f15c`). GitHub API `/releases/latest` returned tag `v1.17.1`, draft false, prerelease false,
  asset `IMA-Trainer-1.17.1.apk` 11,700,452 bytes, digest
  `sha256:10e63ebf8bd693d0c3811759569810f0b77632a641ba2ccd3aa1a32ad2380a58`, state `uploaded`; the
  tag ref points to `916f15c`; the README on `main` (contents API) holds the v1.17.1 row and
  `All twenty-eight`.
* In-app updater after the v1.17.1 release was published: Settings → Check now reported
  `Installed: v1.17.1 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.17.1
  (latest release: v1.17.1).`, `Last check: 2026-12-25 16:06:23`.

### v1.17.0 continued runs train the next token segment (emulator API 37, x86_64)

* Host JVM tests: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  4m 27s; 0 `w:` lines; `ConfigSplitIndexTest` 9 tests, `PrototypeStoreTest` 10 tests,
  `PrototypeTextTest` 26 tests (two new) → 45 tests, 0 skipped, 0 failed, 0 errors. New in
  `PrototypeTextTest`: `readyDetailShowsWhereAContinuedRunStartedInTheStream` (continued result
  with `streamOffset` 512 → the training line ends `· starts at token 512`; a fresh result and a
  result with `streamOffset` 0 show no offset) and
  `offsetErrorOnlyWhenTheStreamEndsAtOrBeforeTheProcessedTokens` (null for 512 of 480,812, null
  for 480,811 of 480,812, null when the stream length is unknown 0; the exact error text when the
  processed tokens equal 480,812 or exceed 512).
* Release build: APK 11,699,944 bytes, SHA-256
  `6f6b3e8cda7afa2a2e90d27b8e1cca0d3134a91b18c7ab2bd1266aa0a6b99d2f`, versionCode 27, versionName
  1.17.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). No native or tokenizer
  source changed.
* Emulator (API 37, `x86_64`), build 468 installed over the build 467 data (`adb install -r` →
  `Success`, `versionName=1.17.0`):
  * Dashboard: the build 467 fresh run restored (`start: fresh weights (same deterministic start
    every run)`, `2.13 tok/s · 7605 ms/chunk`, checkpoint `proto_1225_151401`, no
    `starts at token`), `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)`
    (`#1  12-25 15:18 · Quick 32 chunks · fresh weights … proto_1225_151401`). Report dialog:
    `app: 1.17.0 (versionCode 27) · package com.iqmax.ima`, `status: READY`, `unseen: NLL 11.953
    …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `LAST MANUAL CHECK (not part of the automatic
    result)`, `RUN HISTORY (newest first, 12 runs)`; closed with BACK. Settings: `Installed:
    v1.17.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.17.0 (latest
    release: v1.16.1). / Last check: 2026-12-25 15:34:02`.
  * Continued Quick run: start-mode spinner tapped (options `Start: fresh weights`,
    `Start: continue from a checkpoint`), continue chosen; Dashboard showed `Start: continue from
    a checkpoint`, `proto_1225_110754 · 512 tokens`; Start; READY after 255 s:
    * `start: continued from proto_1225_110754 (512 tokens trained before this run)`
    * `training: 32 chunks · 498 tokens of max 512 (chunks stop at EOS) · 2.26 tok/s · 6971
      ms/chunk · starts at token 512`
    * `loss: EMA 18.849 · next-token 11.760 · MTP 8.473`; `accuracy: top-1 4.0% · MTP top-1
      0.0%`; `depth: 2.42 cycles · flip rate 1.11e-03 · engram confidence 0.629`
    * `checkpoint: proto_1225_153558 (see Checkpoints)`
    * `unseen: NLL 11.764 (16.97 bits/token) on 128 tokens after the trained part · uniform
      reference 12.453 (ln 256,000)` (start token 512 + 498 = 1010 by arithmetic; the UI does not
      show `evalStartToken`)
    * `vs previous Quick run (32 chunks): next-token loss −0.252 · loss EMA +0.321 · top-1
      accuracy +2.5% · unseen NLL −0.189 · speed +0.13 tok/s`
    * `AUTOMATIC CHECKS  7 / 7 passed` (`✓ training: 32 / 32 chunks · 498 tokens of max 512
      (chunks stop at EOS)`, `✓ checkpoint: proto_1225_153558 · 64.1 MB · weights 32,000,000 B +
      manifest ok`, `✓ unseen: NLL 11.764 …`, `✓ mask: 3 / 3 prompts …`, `✓ samples: 3 / 3
      prompts …`)
    * `RUN HISTORY — newest first (6 runs)`: `#1  12-25 15:39 · Quick 32 chunks · from
      proto_1225_110754 (512 tokens before) / 498 tokens · EMA 18.849 · next 11.760 · top-1 4.0%
      · eval 11.764 / 2.26 tok/s · proto_1225_153558`; `#2` the 15:18 fresh run.
  * No app FATAL EXCEPTION (`logcat -b crash` has no `FATAL` line); `/sdcard/ui.xml` removed.
* Not exercised in v1.17.0: the pre-training offset error on the emulator (it needs a checkpoint
  whose processed-token count reaches the stream end; the host test covers `offsetError` and the
  call site is one line in `AutoPrototype.run`), a fresh-weights run on build 468 (fresh keeps
  offset 0 and was run on build 467), a continued run on a microSD/SAF token stream (the
  prototype now seeks a SAF descriptor before training; no SAF tree is set on this emulator
  data), a manual check on build 468, the report of an `error` or `interrupted` result, the
  report dialog button labels, and anything on a physical phone.
* Release record: published as GitHub release `v1.17.0` (id 497838151, tag and `main` at commit
  `cebaa3f`). GitHub API `/releases/latest` returned tag `v1.17.0`, draft false, prerelease false,
  asset `IMA-Trainer-1.17.0.apk` 11,699,944 bytes, digest
  `sha256:6f6b3e8cda7afa2a2e90d27b8e1cca0d3134a91b18c7ab2bd1266aa0a6b99d2f`, state `uploaded`; the
  tag ref points to `cebaa3f`; the README on `main` (contents API) holds the v1.17.0 row and
  `All twenty-seven`.
* In-app updater after the v1.17.0 release was published: Settings → Check now reported
  `Installed: v1.17.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.17.0
  (latest release: v1.17.0).`, `Last check: 2026-12-25 15:43:39`.

### v1.16.1 single-writer PrototypeStore and host store tests (emulator API 37, x86_64)

* Host JVM tests, first pass: `gradle --no-daemon testDebugUnitTest` → BUILD FAILED in 2m 14s,
  43 tests, 3 failed — all three were wrong expectations in the new tests, not app defects:
  `appendHistoryKeepsTwelveNewestFirst` expected `trainedTokens` 10 for the oldest kept entry
  (the 11th old entry has 110), `loadTurnsLeftoverRunningIntoInterrupted` expected
  `budgetChunks` on the interrupted object (the store returns the status only, as before) and
  `specSummaryFormatsComponentsAndShape` had a typo (`vocal` instead of `vocab`) in its regex.
  The tests were corrected; no app code changed for them.
* Host JVM tests, final: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 3m 0s; 0 `w:` lines; `ConfigSplitIndexTest` 9 tests, `PrototypeTextTest` 24
  tests, `PrototypeStoreTest` 10 tests → 43 tests, 0 skipped, 0 failed, 0 errors. The 10 store
  tests run against fresh temporary directories through the internal `File` overloads:
  `persist` writes `prototype.json` and `load` returns the cached object; a leftover `running`
  status loads as `interrupted` (status only, file bytes unchanged); missing or broken files
  read as null / empty; the cache does not cross directories; `appendHistory` keeps the 12
  newest entries (newest first, `[99, 1 … 11]`) and writes the file; missing `finishedAt` uses
  the wall clock; `loadHistory` seeds one entry from a saved ready result without writing and
  seeds nothing for `error` results or broken history; `historyBeforeRun` writes the seeded entry
  once and seeds nothing without a result; `manual_check.json` round-trip. In `PrototypeTextTest`
  the default-locale test now also checks `startLine` (no JDK-only assertion) and the
  `specSummary` test asserts the full layout of the ok and MISMATCH lines by regex.
* Release build: APK 11,699,112 bytes, SHA-256
  `4aa05d9717ac8572a80daef0487df3b37aaa39bf141d9a2766bfece9781999f7`, versionCode 26, versionName
  1.16.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). No native or tokenizer
  source changed.
* Emulator (API 37, `x86_64`), build 467 installed over the build 466 data (`adb install -r` →
  `Success`, `versionName=1.16.1`):
  * Dashboard: saved READY result restored (`start: continued from proto_1225_110754 (512 tokens
    trained before this run)`, checkpoint `proto_1225_144823`, `2.29 tok/s · 7112 ms/chunk`),
    `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)` with `#1  12-25 14:52
    … proto_1225_144823`.
  * Report dialog: `app: 1.16.1 (versionCode 26) · package com.iqmax.ima`, `status: READY`,
    `unseen: NLL 12.344 (17.81 bits/token) …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: …`,
    `LAST MANUAL CHECK (not part of the automatic result)`, `RUN HISTORY (newest first, 11 runs)`;
    closed with BACK.
  * Settings: `Installed: v1.16.1 · source: github.com/kengineerog/phonetrainerapp / Up to date:
    v1.16.1 (latest release: v1.16.0). / Last check: 2026-12-25 15:13:35`.
  * Fresh-weights Quick run (start-mode spinner tapped, `Start: fresh weights` chosen, Start;
    263 s): `READY`; `start: fresh weights (same deterministic start every run)`; `training: 32
    chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.13 tok/s · 7605 ms/chunk`; `loss: EMA
    18.529 · next-token 12.012 · MTP 8.406`; `accuracy: top-1 1.6% · MTP top-1 0.0%`; `depth: 3.53
    cycles`; `checkpoint: proto_1225_151401 (see Checkpoints)`; `unseen: NLL 11.953 (17.24
    bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`;
    `vs previous Quick run (32 chunks): next-token loss −0.029 · loss EMA −0.191 · top-1 accuracy
    −0.6% · unseen NLL −0.391 · speed −0.16 tok/s` (negative deltas, U+2212); `AUTOMATIC CHECKS
    7 / 7 passed` (`✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)`,
    `✓ checkpoint: proto_1225_151401 · 64.1 MB · weights 32,000,000 B + manifest ok`, `✓ unseen:
    NLL 11.953 …`, `✓ mask: 3 / 3 prompts …`, `✓ samples: 3 / 3 prompts …`); `RUN HISTORY —
    newest first (6 runs)` with `#1  12-25 15:18 · Quick 32 chunks · fresh weights / 512 tokens ·
    EMA 18.529 · next 12.012 · top-1 1.6% · eval 11.953 / 2.13 tok/s · proto_1225_151401` and `#2`
    the 14:52 continued run.
  * No app FATAL EXCEPTION; `/sdcard/ui.xml` removed.
* Not exercised in v1.16.1: a manual check on the emulator (`PrototypeStore.saveManualCheck` is
  covered by the host test; the saved check from earlier builds still shows), the report of an
  `error` or `interrupted` result, the report dialog button labels, and anything on a physical
  phone.
* Release record: published as GitHub release `v1.16.1` (id 497822905, tag and `main` at commit
  `97ca626`). GitHub API `/releases/latest` returned tag `v1.16.1`, draft false, prerelease false,
  asset `IMA-Trainer-1.16.1.apk` 11,699,112 bytes, digest
  `sha256:4aa05d9717ac8572a80daef0487df3b37aaa39bf141d9a2766bfece9781999f7`, state `uploaded`; the
  tag ref points to `97ca626`; the README on `main` (contents API) holds the v1.16.1 row, the
  v1.16.0 row and `All twenty-six`.
* In-app updater after the v1.16.1 release was published: Settings → Check now reported
  `Installed: v1.16.1 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.16.1
  (latest release: v1.16.1).`, `Last check: 2026-12-25 15:21:57`.

### v1.16.0 one-way prototype result layer and host text tests (emulator API 37, x86_64)

* Host JVM tests: `gradle --no-daemon testDebugUnitTest` → BUILD SUCCESSFUL in 2m 5s;
  `PrototypeTextTest` 24 tests, `ConfigSplitIndexTest` 9 tests, 0 skipped, 0 failed, 0 errors
  (`app/build/test-results/testDebugUnitTest/*.xml`); 0 `w:` lines. The 24 tests call
  `PrototypeFormat` and `PrototypeReport` on the JVM with real `org.json` objects:
  `UNIFORM_NLL` / `unseenSummary` (with and without `evalUniformNll`), `f3` / `pct` / `fmtEta` /
  `floats` (including `–` for missing values and a non-US default locale), `startLine`,
  `previousLine` (five deltas, U+2212 minus sign, omitted missing values, unknown budget, no
  previous run), `otherDetail` / `stoppedDetail` (error, stopped, interrupted, none), `readyDetail`
  (full READY result, `evalError`, a pre-v1.14 result, a continued run), `checkRows`, `sampleRows`
  (verified fields, v1.1.0 ranking with `saved by v1.1.0, mask not re-checked`, old single sample,
  no printable text), `sampleSummary`, `specSummary`, `PrototypeStore.historyEntry` and
  `PrototypeReport.formatHistory` (three lines per run, 1 / 12 limits, old entries).
* Release build: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 51s; 0 `w:` lines; APK 11,697,432 bytes, SHA-256
  `e05fc52b1b6e0286ecea97eb0455c81022c69f4cc3efd9d63febd0364d66d44a`, versionCode 25, versionName
  1.16.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). No native or tokenizer
  source changed.
* Emulator (API 37, `x86_64`), build 466 installed over the build 465 data (`adb install -r` →
  `Success`, `versionName=1.16.0`):
  * Dashboard: `AUTOMATIC PROTOTYPE (ONE TAP)`, saved choices restored (`Quick: 32 chunks × 16
    tokens (512 tokens)`, `Start: continue from a checkpoint`, `proto_1225_110754 · 512 tokens`),
    saved result `READY` with `budget: Quick (32 chunks)`, `start: continued from
    proto_1225_110754 (512 tokens trained before this run)`, `training: 32 chunks · 512 tokens of
    max 512 (chunks stop at EOS) · 2.39 tok/s · 6776 ms/chunk`, the loss, accuracy, depth, unseen
    and vs-previous lines; `AUTOMATIC CHECKS  7 / 7 passed`; `RUN HISTORY — newest first (6 runs)`
    with `#1  12-25 14:04 …` and `#2  12-25 13:34 …`.
  * Report dialog: `app: 1.16.0 (versionCode 25) · package com.iqmax.ima`, `status: READY`,
    `unseen: NLL 12.344 (17.81 bits/token) …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: …`,
    `LAST MANUAL CHECK (not part of the automatic result)`, `RUN HISTORY (newest first, 10 runs)`;
    closed with BACK.
  * Settings: `Installed: v1.16.0 · source: github.com/kengineerog/phonetrainerapp / Up to date:
    v1.16.0 (latest release: v1.15.1). / Last check: 2026-12-25 14:46:38` (before the release
    was published).
  * Quick run (continued from `proto_1225_110754`, 261 s): `READY`; `training: 32 chunks · 512
    tokens of max 512 (chunks stop at EOS) · 2.29 tok/s · 7112 ms/chunk`; `loss: EMA 18.719 ·
    next-token 12.041 · MTP 8.461`; `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the
    trained part · uniform reference 12.453 (ln 256,000)`; `checkpoint: proto_1225_144823 (see
    Checkpoints)`; `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 ·
    top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.10 tok/s`; `AUTOMATIC CHECKS  7 / 7
    passed` (`✓ training: 32 / 32 chunks · 512 tokens …`, `✓ checkpoint: proto_1225_144823 · 64.1
    MB …`, `✓ unseen: …`, `✓ mask: 3 / 3 prompts …`, `✓ samples: 3 / 3 prompts …`); `RUN HISTORY
    — newest first (6 runs)` with `#1  12-25 14:52 · Quick 32 chunks · from proto_1225_110754 (512
    tokens before) / 512 tokens · EMA 18.719 · next 12.041 · top-1 2.1% · eval 12.344 / 2.29
    tok/s · proto_1225_144823` (entry written by `PrototypeStore.appendHistory`, history lines
    built by `PrototypeReport.formatHistory`).
  * No app FATAL EXCEPTION (`logcat -b crash` has no `FATAL` line); `/sdcard/ui.xml` removed.
* Not exercised in v1.16.0: a fresh-weights run on the emulator (the Quick run continued from a
  checkpoint; the fresh path calls the same store and format functions; the host tests cover the
  format functions and, since v1.16.1, the store's file rules, not the on-device fresh path), the
  report of an `error` or `interrupted` result, the report dialog button labels (Copy/Share/Close
  were not found in `uiautomator` dumps in earlier rounds), and anything on a physical phone.
* Release record: published as GitHub release `v1.16.0` (id 497805293, tag and `main` at commit
  `487d98d`). GitHub API `/releases/latest` returned tag `v1.16.0`, draft false, prerelease false,
  asset `IMA-Trainer-1.16.0.apk` 11,697,432 bytes, digest
  `sha256:e05fc52b1b6e0286ecea97eb0455c81022c69f4cc3efd9d63febd0364d66d44a`, state `uploaded`;
  the tag ref points to `487d98d`; the README on `main` (contents API) holds the v1.16.0 row and
  `All twenty-five`.
* In-app updater after the v1.16.0 release was published: Settings → Check now reported
  `Installed: v1.16.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.16.0
  (latest release: v1.16.0).`, `Last check: 2026-12-25 14:56:42`.

### v1.15.1 warning-free rebuild and documentation corrections (emulator API 37, x86_64)

* Build 465: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 30s;
  `grep -c '^w: '` in the build log: **0**; APK 11,695,652 bytes, SHA-256
  `44ef772ff4f91f3ddaa40ca7192e4472225741fe366154ac6b29fe9b87e64dc3`, versionCode 24, versionName
  1.15.1, `aapt2`: native-code `arm64-v8a` + `x86_64`, same key
  (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `ConfigSplitIndexTest` 9
  tests, 0 skipped, 0 failed, 0 errors.
* Installed over the build 464 data (10 runs in `prototype_history.json`, 8 checkpoints, last
  manual check saved).
* Dashboard: `AUTOMATIC CHECKS  7 / 7 passed`, `✓ unseen: NLL 12.344 (17.81 bits/token) on 128
  tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `✓ mask: 3 / 3 prompts ·
  all ids inside [16, 11262) · mask applied`, `✓ samples: 3 / 3 prompts returned tokens · readable
  text: 3 / 3`, `RUN HISTORY — newest first (6 runs)` (`#1 12-25 14:04 · Quick 32 chunks · from
  proto_1225_110754 (512 tokens before) / 512 tokens · EMA 18.719 · next 12.041 · top-1 2.1% ·
  eval 12.344 / 2.39 tok/s · proto_1225_140008`, `#2 … proto_1225_133019`).
* Report dialog: `app: 1.15.1 (versionCode 24) · package com.iqmax.ima`, `status: READY`, `unseen:
  NLL 12.344 …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `LAST MANUAL CHECK
  (not part of the automatic result)`, `RUN HISTORY (newest first, 10 runs)`, `#1 12-25 14:04 …`;
  closed with BACK.
* Settings: `Installed: v1.15.1 · source: github.com/kengineerog/phonetrainerapp / Up to date:
  v1.15.1 (latest release: v1.15.0). / Last check: 2026-12-25 14:27:11`.
* No app FATAL EXCEPTION; `/sdcard/ui.xml` removed.
* Not exercised on build 465: no new Quick run (pipeline code unchanged apart from the removed
  dead condition in `findTokenStream`, a SAF-path check; SAF is not available on this emulator
  data); the report dialog button labels; the build 464 "not exercised" list stays open.

* Release record: published as GitHub release `v1.15.1` (id 497787574, tag and `main` at
  `62a79f8`, asset `IMA-Trainer-1.15.1.apk` 11,695,652 bytes, digest
  `sha256:44ef772ff4f91f3ddaa40ca7192e4472225741fe366154ac6b29fe9b87e64dc3`, state `uploaded`);
  the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.15.1 release was published: Settings → Check now reported
  `Installed: v1.15.1 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.15.1
  (latest release: v1.15.1).`, `Last check: 2026-12-25 14:31:41`.

### v1.15.0 PrototypeReport split (emulator API 37, x86_64)

* Build 463: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD FAILED in 2m 6s:
  `Auto.kt` called members of `PrototypeReport` that were still `private` (`f3`, `fmtEta`,
  `saveHistory`, `appendHistory`, `UNIFORM_NLL`, `unseenSummary`). Made them public; no other
  change.
* Build 464 (final release build): `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 3m 41s, APK 11,695,668 bytes, SHA-256
  `7be2f38d0f395d1dad536c34554ce4907f393afb39717db05086fe83b11a0884`, versionCode 23, versionName
  1.15.0, `aapt2 dump badging`: native-code `arm64-v8a` + `x86_64`, same key
  (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `ConfigSplitIndexTest` 9
  tests, 0 skipped, 0 failed, 0 errors; build log: one compiler warning (`Auto.kt` `Condition is
  always 'true'` in `findTokenStream`, twice: debug and release; fixed in v1.15.1).
* Installed over the v1.14.0 data (9 runs in `prototype_history.json`, 7 checkpoints, saved choices
  Quick / Continue / `proto_1225_110754`, saved READY result `proto_1225_133019`).
* Dashboard after launch: restored `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: continue
  from a checkpoint`, `proto_1225_110754 · 512 tokens`; card `READY` with `budget: Quick (32
  chunks) / start: continued from proto_1225_110754 (512 tokens trained before this run) / … /
  checkpoint: proto_1225_133019 (see Checkpoints) / unseen: NLL 12.344 (17.81 bits/token) on 128
  tokens after the trained part · uniform reference 12.453 (ln 256,000) / vs previous Quick run
  (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000
  · speed`; `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL 12.344 …`, `✓ mask: 3 / 3 prompts
  · all ids inside [16, 11262) · mask applied`, `✓ samples: 3 / 3 prompts returned tokens ·
  readable text: 3 / 3`; `RUN HISTORY — newest first (6 runs)` with `#1 12-25 13:34 · Quick 32
  chunks · from proto_1225_110754 (512 tokens before) / 512 tokens · EMA 18.719 · next 12.041 ·
  top-1 2.1% · eval 12.344 / 2.30 tok/s · proto_1225_133019`.
* Report dialog (`Report (view, copy, share)`): `IMA Trainer — automatic prototype report`, `app:
  1.15.0 (versionCode 23) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 · Android
  17 (API 37) · x86_64+arm64-v8a`, `MODEL SPEC (reported by the engine)`, `status: READY`, `budget:
  Quick (32 chunks)`, `unseen: NLL 12.344 …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL
  12.344 …`, `RUN HISTORY (newest first, 9 runs)` with `#1 12-25 13:34 …` and `#2 12-25 13:14 …`;
  closed with BACK. The dialog button labels were not captured in the dump.
* Settings: `Installed: v1.15.0 · source: github.com/kengineerog/phonetrainerapp / Up to date:
  v1.15.0 (latest release: v1.14.0). / Last check: 2026-12-25 13:59:37`.
* Quick run, Continue from `proto_1225_110754`, 246 s to READY: checkpoint `proto_1225_140008`,
  `32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.39 tok/s · 6776 ms/chunk`, `unseen:
  NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln
  256,000)`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1
  accuracy +0.0% · unseen NLL +0.000 · speed +0.09 tok/s`, `AUTOMATIC CHECKS  7 / 7 passed` (data,
  vocabulary, training, checkpoint, unseen, mask, samples), `RUN HISTORY — newest first (6 runs)`
  with `#1 12-25 14:04 · Quick 32 chunks · from proto_1225_110754 (512 tokens before) / 512 tokens
  · EMA 18.719 · next 12.041 · top-1 2.1% · eval 12.344 / 2.39 tok/s · proto_1225_140008`, `#2 …
  proto_1225_133019`, `#3 … proto_1225_131010`.
* Manual check after a relaunch (`Check now`, prompt left empty → `"The "`): the Dashboard report
  showed `LAST MANUAL CHECK (not part of the automatic result)`, `prompt: "The " · session: loaded
  checkpoint proto_1225_140008`, `text: "MIRANavofast" · 3 tokens · readable 12 · all ids inside
  true · stopped by boundary true` (the inline manual box text was not captured in the dump).
* No app FATAL EXCEPTION in the crash log; `/sdcard/ui.xml` removed. Emulator state after these
  checks: history file 10 runs (card shows the newest 6), 8 checkpoints (newest
  `proto_1225_140008`), saved choices unchanged, last manual check saved.
* Not exercised on build 464: branches of the moved code — non-ready saved results
  (`otherDetail`/`report` for `stopped`, `error`, `interrupted`, `none`), the v1.1.0 compatibility
  ranking in `sampleRows`, the first-use `saveHistory` seeding in `start()`, and `historyLines`
  for entries without `eval`/start data; the report dialog button labels (not captured in the
  dump); the pipeline branches this change did not touch (download, vocabulary build,
  tokenization, SAF paths) and a physical phone.

* Release record: published as GitHub release `v1.15.0` (id 497772435, tag and `main` at
  `6735a37`, asset `IMA-Trainer-1.15.0.apk` 11,695,668 bytes, digest
  `sha256:7be2f38d0f395d1dad536c34554ce4907f393afb39717db05086fe83b11a0884`, state `uploaded`);
  the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.15.0 release was published: Settings → Check now reported
  `Installed: v1.15.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.15.0
  (latest release: v1.15.0).`, `Last check: 2026-12-25 14:10:40`.

### v1.14.0 held-out evaluation on unseen tokens (emulator API 37, x86_64)

* Build 459: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 4m 21s,
  APK 11,694,880 bytes, SHA-256 `44a06f1cbb940691de6c218913d54e377e1e88aec03c871a2e214363ee39960e`;
  `ConfigSplitIndexTest` 9 tests, 0 failed.
* Installed over the v1.13.0 data. Dashboard description: `… score the model on unseen tokens
  that follow the trained part …`.
* Quick run, Continue from `proto_1225_110754` (checkpoint `proto_1225_123854`, 32 chunks, 512
  tokens, 2.34 tok/s): `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained
  part · uniform reference 12.453 (ln 256,000)`; `AUTOMATIC CHECKS  7 / 7 passed` with `✓
  unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference
  12.453 (ln 256,000)`, `✓ mask: 3 / 3 prompts · all ids inside [16, 11262) · mask applied`,
  `✓ samples: 3 / 3 prompts returned tokens · readable text: 3 / 3`; `RUN HISTORY — newest first
  (5 runs)` with `#1 … eval 12.344` and `eval –` for older runs; Report dialog `app: 1.14.0
  (versionCode 22)`, `unseen: NLL 12.344 …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL
  12.344 …`, `RUN HISTORY (newest first, 5 runs)` with the eval values.
* Start mode switched to `Start: fresh weights`; Quick fresh run (checkpoint `proto_1225_124759`,
  32 chunks, 512 tokens, 2.28 tok/s): `start: fresh weights (same deterministic start every run)`,
  `unseen: NLL 11.953 (17.24 bits/token) on 128 tokens after the trained part · uniform reference
  12.453 (ln 256,000)`, checks 7 / 7 passed, history 6 runs (`#1 … eval 11.953`, `#2 … eval
  12.344`, older `eval –`). Found: the `vs previous` line did not include unseen NLL
  (`prevSummary` did not copy `evalNll`).
* Build 460 (fix: `prevSummary` copies `evalNll`): same command → BUILD SUCCESSFUL in 3m 29s, APK
  11,694,904 bytes, SHA-256 `aa81c8f5870d5d94ac5ec9e693be66c8462368d7b90653f1e6e82d19eec21bee`;
  9 tests, 0 failed. Installed; start mode switched back to `Start: continue from a checkpoint`
  (saved choice `proto_1225_110754 · 512 tokens`); Quick continue run (`proto_1225_125838`, 32
  chunks, 512 tokens, 2.36 tok/s): `unseen: NLL 12.344 …`, `vs previous Quick run (32 chunks):
  next-token loss +0.029 · loss EMA +0.191 · top-1 accuracy +0.6% · unseen NLL +0.391 · speed
  +0.07 tok/s`, checks 7 / 7 passed.
* Build 461 (before the review pass; the unseen line is shown only when the result has `evalNll`
  or `evalError`):
  same command → BUILD SUCCESSFUL in 3m 36s, APK 11,694,952 bytes, SHA-256
  `c46406c4c729fdadd0dae5f1894fa3a63e7c335f0fb02b7fe6119a55a03c6306`, versionCode 22,
  versionName 1.14.0, native-code `arm64-v8a` + `x86_64`, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed. Installed over the build 460 data; Dashboard restored
  the saved Continue choice and the READY result; Settings `Installed: v1.14.0 · source:
  github.com/kengineerog/phonetrainerapp / Up to date: v1.14.0 (latest release: v1.13.0). / Last
  check: 2026-12-25 13:09:32`; Quick continue run (`proto_1225_131010`, 32 chunks, 512 tokens,
  2.29 tok/s): `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part ·
  uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss
  +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.07 tok/s`,
  `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)` (`#1 … eval 12.344`
  `proto_1225_131010`, `#2 … eval 12.344` `proto_1225_125838`, `#3 … eval 11.953`
  `proto_1225_124759`, older entries `eval –`); no app `FATAL EXCEPTION`; `ui.xml` removed from
  `/sdcard`.
* Build 462 (final; shared `unseenSummary` helper, `unseen` check requires a finite positive NLL):
  same command → BUILD SUCCESSFUL in 3m 59s, APK 11,694,752 bytes, SHA-256
  `ce6a6b5479022982f3322d06e8c9b452b31fa07828db5dc45bf1cb7e4d22c414`, versionCode 22,
  versionName 1.14.0, native-code `arm64-v8a` + `x86_64`, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed. Installed over the build 461 data; Dashboard restored
  the saved Continue choice and the READY result (`unseen: NLL 12.344 (17.81 bits/token) on 128
  tokens after the trained part · uniform reference 12.453 (ln 256,000)`); Settings `Installed:
  v1.14.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.14.0 (latest release:
  v1.13.0). / Last check: 2026-12-25 13:29:38`; Quick continue run (`proto_1225_133019`, 32
  chunks, 512 tokens, 2.30 tok/s): `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after
  the trained part · uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks):
  next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed
  +0.01 tok/s`, `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL 12.344 (17.81 bits/token)
  on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `✓ mask: 3 / 3
  prompts · all ids inside [16, 11262) · mask applied`, `✓ samples: 3 / 3 prompts returned
  tokens · readable text: 3 / 3`, `RUN HISTORY — newest first (6 runs)` (`#1 … eval 12.344`
  `proto_1225_133019`, `#2 … eval 12.344` `proto_1225_131010`, `#3 … eval 12.344`
  `proto_1225_125838`); no app `FATAL EXCEPTION`; `ui.xml` removed from `/sdcard`.
* Not exercised: evaluation of an SAF/microSD token stream (`evaluateUri`), a stream that ends at
  the trained part (`evalError`), an evaluator failure, and a saved result from before v1.14.0
  shown on the Dashboard (branch checked by code review; old history entries show `eval –`).

* Release record: published as GitHub release `v1.14.0` (id 497749523, tag and `main` at
  `2e1a7e8`, asset `IMA-Trainer-1.14.0.apk` 11,694,752 bytes, digest
  `sha256:ce6a6b5479022982f3322d06e8c9b452b31fa07828db5dc45bf1cb7e4d22c414`, state
  `uploaded`); the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.14.0 release was published: Settings → Check now reported
  `Installed: v1.14.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.14.0
  (latest release: v1.14.0).`, `Last check: 2026-12-25 13:39:45`.

### v1.13.0 Kotlin files split (emulator API 37, x86_64)

* Build 456 (all three splits done, before `ProfileStore` moved to `Storage.kt`): `gradle
  --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 51s, APK 11,690,720
  bytes, SHA-256 `f9d196e74a96841faefc680ad210d8f7f17a28d2ab95745b4e9f3bfa037f76f3`.
* Build 457 (before the review pass: unused imports and section banners still in the new files):
  same command → BUILD SUCCESSFUL in 3m 17s, APK 11,690,716 bytes, SHA-256
  `0dba5f37c9b8622f55d24f5de4eac41e4f3c70836c4fe70e37ab2efc5b9b37b9`. The sweep below ran on
  build 457.
* Build 458 (final, after the review pass: imports 371 → 168, section banners removed): same
  command → BUILD SUCCESSFUL in 3m 22s, APK 11,690,724 bytes, SHA-256
  `eb39af5dc160527540be5d9076b2e7f9a55669a26060b2abba86204819ecc8e0`, versionCode 21,
  versionName 1.13.0, native-code `arm64-v8a` + `x86_64`, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed. Installed over the build 457 data and the eight tabs
  opened again: Dashboard `Quick`, `Start: continue from a checkpoint`, `proto_1225_110754 · 512
  tokens`, READY; Datasets `HUGGING FACE DATASET MANAGER`, `IMA DATASET CATALOGUE`; Vocabulary
  `CONSTRUCT VOCABULARY (256,000 TOKENS)`; Training `Tokenize raw file…`; Hardware `CPU TOPOLOGY
  & SCHEDULER` (`possible 4 · online 4 / P-cores: [0,1] · E-cores: [2,3]`); Experiments
  `CONTROLLED EXPERIMENTS`, `Q: Does shared recurrent depth improve loss per token?`;
  Checkpoints `PROTO_1225_114052 · VALID LAYOUT`, `PROTO_1225_110754 · VALID LAYOUT`; Settings
  `Installed: v1.13.0 … Up to date: v1.13.0 (latest release: v1.12.0).`; no app `FATAL
  EXCEPTION`.
* Installed over the v1.12.0 data; all eight tabs opened on build 457:
  * Dashboard: saved choices restored (`Quick`, `Start: continue from a checkpoint`,
    `proto_1225_110754 · 512 tokens`), last result READY (`budget: Quick (32 chunks) / start:
    continued from proto_1225_110754 (512 tokens trained before this run) …`).
  * Datasets: `HUGGING FACE DATASET MANAGER`, `IMA DATASET CATALOGUE`; Inspect
    `Trelis/tiny-shakespeare`: `Configs (1): default`, `Splits (2): train, test`, `FILES (9)`,
    `test.csv  116.4 KB  [git]  · default/test`, `input.txt  1.1 MB  [git]  · default/?`.
  * Vocabulary: page text and `CONSTRUCT VOCABULARY (256,000 TOKENS)` card.
  * Training: `Tokenize raw file…`, `Optimizer`, `State:` line.
  * Hardware: CPU topology (`possible 4 · online 4 / P-cores: [0,1] · E-cores: [2,3] …`) and
    the benchmark card.
  * Experiments: `CONTROLLED EXPERIMENTS`, `Q: Does shared recurrent depth improve loss per
    token? / Arms: / • Recurrent: …`, token picker `[internal] input.txt_82186.tokens (480812
    tokens)`.
  * Checkpoints: `PROTO_1225_114052 · VALID LAYOUT`, `PROTO_1225_110754 · VALID LAYOUT`.
  * Settings: storage text; update check at app start `Installed: v1.13.0 · source:
    github.com/kengineerog/phonetrainerapp / Up to date: v1.13.0 (latest release: v1.12.0). /
    Last check: 2026-12-25 12:04:19` (the v1.13.0 release did not exist yet).
  * No app `FATAL EXCEPTION`; `ui.xml` removed from `/sdcard`.
  * Not exercised on build 457: a training run, a dataset download, an experiment run,
    checkpoint import/export (unchanged code).
* Release record: published as GitHub release `v1.13.0` (id 497694110, tag and `main` at
  `5e70827`, asset `IMA-Trainer-1.13.0.apk` 11,690,724 bytes, digest
  `sha256:eb39af5dc160527540be5d9076b2e7f9a55669a26060b2abba86204819ecc8e0`, state
  `uploaded`); the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.13.0 release was published: Settings → Check now reported
  `Installed: v1.13.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.13.0
  (latest release: v1.13.0).`, `Last check: 2026-12-25 12:24:52`.

### v1.12.0 automatic prototype choices are saved (emulator API 37, x86_64)

* Build 454 (before the review pass): `gradle --no-daemon testDebugUnitTest assembleRelease` →
  BUILD SUCCESSFUL in 3m 29s, APK 11,690,536 bytes, SHA-256
  `cf3996bba10b64cda4c873ba4b80c287f5f4ef0cf2c610064c45ce38ab511ec3`. The checks below ran on
  build 454.
* Build 455 (final, after the review pass: `PrototypePrefs.kt`, write-only-on-change):
  `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 46s, APK
  11,691,108 bytes, SHA-256
  `fae6155fba8e23b9b8256fdfb8530257a0df5be92077fc5a7433eacca231a931`, versionCode 20,
  versionName 1.12.0, native-code `arm64-v8a` + `x86_64`, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed.
* Build 455 on the emulator: installed over build 454 data; the Dashboard restored `Standard`,
  `Start: continue from a checkpoint`, chosen `proto_1225_110754 · 512 tokens`, hint `Continue
  (chosen checkpoint): load proto_1225_110754 (512 tokens trained) first, …`. Chose `Quick: 32
  chunks × 16 tokens (512 tokens)` and pressed Start: RUNNING at 2/32 chunks after 28 s … 30/32
  after 210 s (2.26–2.46 tok/s) → READY, `budget: Quick (32 chunks) / start: continued from
  proto_1225_110754 (512 tokens trained before this run) / … / checkpoint: proto_1225_114052`,
  `AUTOMATIC CHECKS 6 / 6 passed`, `RUN HISTORY — newest first (4 runs)` (`#1 12-25 11:44 · Quick
  32 chunks · from proto_1225_110754 (512 tokens before) / 512 tokens · EMA 18.719 · next 12.041 ·
  top-1 2.1%`). Afterwards the Continue spinner listed `proto_1225_114052 · 1,024 tokens` and
  `proto_1225_110754 · 512 tokens`; the Dashboard still showed the chosen `proto_1225_110754 · 512
  tokens` and the `(chosen checkpoint)` hint.
* Installed over the v1.11.0 data (one valid checkpoint `PROTO_1225_034336`, 512 steps, run
  history 2 runs). First Dashboard build after the upgrade (no saved keys): `Quick: 32 chunks × 16
  tokens (512 tokens)`, `Start: fresh weights`, `Latest valid: proto_1225_034336` — the old
  defaults.
* Fresh Quick run on build 454 (Start pressed): RUNNING at 3/32 chunks after 23 s … 30/32 after
  206 s (2.19–2.42 tok/s) → READY; `AUTOMATIC CHECKS 6 / 6 passed` (`data: token stream
  input.txt_82186.tokens · 480,812 tokens`, `vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`,
  `training: 32 / 32 chunks · 512 tokens of max 512`, `checkpoint: proto_1225_110754 · 64.1 MB ·
  weights 32,000,000 B + manifest ok`, `mask: 3 / 3 prompts · all ids inside [16, 11262)`,
  `samples: 3 / 3 prompts returned tokens · readable text: 3 / 3`); `RUN HISTORY — newest first (3
  runs)`. Checkpoints then held `PROTO_1225_110754` and `PROTO_1225_034336`, both `VALID LAYOUT`.
* Saved choices:
  * Set budget `Standard: 128 chunks × 16 tokens (2,048 tokens)`, start mode `Start: continue from
    a checkpoint`, Continue checkpoint `proto_1225_034336 · 512 tokens` (the spinner listed
    `Latest valid: proto_1225_110754`, `proto_1225_110754 · 512 tokens`, `proto_1225_034336 · 512
    tokens`); hint `Continue (chosen checkpoint): load proto_1225_034336 (512 tokens trained)
    first, …`.
  * Tab switch Datasets → Dashboard: same three selections and hint.
  * Force-stop (`am force-stop com.iqmax.ima`) and relaunch: same three selections and hint.
  * Checkpoints → Delete on `PROTO_1225_034336` (dialog `Delete proto_1225_034336? This removes
    the checkpoint directory permanently.` → DELETE): the list then held only `PROTO_1225_110754`.
    Dashboard then showed `Latest valid: proto_1225_110754`, `Start: continue from a checkpoint`,
    `Standard: …`, hint `Continue (latest valid checkpoint): load proto_1225_110754 (512 tokens
    trained) first, …` (fallback); force-stop + relaunch kept that fallback state.
  * Chose `Start: fresh weights`, force-stop + relaunch: `Start: fresh weights` and `Standard`
    kept.
  * `adb shell settings put system font_scale 1.15` (activity recreated): `Standard`, `Start:
    fresh weights`, `Latest valid: proto_1225_110754` kept; chose Continue + `proto_1225_110754 ·
    512 tokens`, set font scale back to 1.0 (activity recreated): `Standard`, `Start: continue
    from a checkpoint`, `proto_1225_110754 · 512 tokens`, hint `Continue (chosen checkpoint):
    load proto_1225_110754 …`.
  * Emulator state after all checks (build 455): two checkpoints `proto_1225_114052` (1,024
    tokens) and `proto_1225_110754` (512 tokens); Dashboard choices `Quick`, Continue, chosen
    `proto_1225_110754`; run history 4 runs; font scale 1.0.
  * No app `FATAL EXCEPTION`; `ui.xml` removed from `/sdcard`.
  * Not exercised: a fresh install on the emulator (no saved keys; the upgrade with missing keys
    showed the old defaults), a saved Continue mode with no valid checkpoint at all, checkpoint
    lists with many entries.
* Release record: published as GitHub release `v1.12.0` (id 497666836, tag and `main` at
  `4163fd6`, asset `IMA-Trainer-1.12.0.apk` 11,691,108 bytes, digest
  `sha256:fae6155fba8e23b9b8256fdfb8530257a0df5be92077fc5a7433eacca231a931`, state
  `uploaded`); the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.12.0 release was published: Settings → Check now reported
  `Installed: v1.12.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.12.0
  (latest release: v1.12.0).`, `Last check: 2026-12-25 11:49:08`.

### v1.11.0 dataset config/split in the manifest (emulator API 37, x86_64)

* Unit test: `gradle --no-daemon testDebugUnitTest` → `ConfigSplitIndexTest`: 9 tests, 0 failed,
  0.371 s. (First run: 9 tests, 2 failed — two test expectations were wrong: the test helper
  returns `config + "/" + split`, so both-empty is `/`, not `""`; fixed in the test; the
  implementation was not changed for them.)
* Builds: build 45 failed to compile (`Unresolved reference 'it_'` in `Core.kt`), fixed; build
  451 → BUILD SUCCESSFUL in 3m 1s (11,685,624 bytes); after keeping the dataset card above the
  file list, build 452 → BUILD SUCCESSFUL in 2m 57s (11,685,552 bytes, `18695df7…`). After the
  review pass (data-file rule, `ConfigSplit.kt`, unit test, shared `get`/`manifestEntry`/
  `recordEntry`), build 453: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 3m 27s, APK 11,688,820 bytes, SHA-256
  `81a5c5095591a0521c0cbe30a2d61368938b9a20f86042cdb7f64dc42b6e3453`, versionCode 19,
  versionName 1.11.0, native-code `arm64-v8a` + `x86_64`, certificate `ee3194a2…`; installed
  over the v1.10.0 data (checkpoint `PROTO_1225_034336`, vocabulary 11,262 tokens, old manifest
  entry for `input.txt`).
* Matching algorithm check on the host before the build: Python mirror of the matcher run against
  live `/api/datasets/<id>` and datasets-server splits for tiny-shakespeare, codeparrot-clean,
  fineweb, wikipedia and dolma; test paths resolved as expected (dolma splits HTTP 501 → unknown).
* Emulator build 452: tiny-shakespeare card and file rows (non-data files then showed
  `default/?` and `default/train`), `test.csv` download stored `[default/test]`, old `input.txt`
  entry `[config/split unknown]`, wikipedia card and file tags, dolma `not reported`;
  screenshots checked.
* Emulator build 453 (final APK):
  * `Trelis/tiny-shakespeare` → Inspect: `Configs (1): default`, `Splits (2): train, test`;
    `FILES (9)` rows `.gitignore  8 B  [git]`, `download.py  401 B  [git]`, `README.md  497 B
    [git]`, `LICENSE  1.0 KB  [git]`, `create_dataset.py  1.8 KB  [git]`, `.gitattributes  2.3 KB
    [git]` (no tag: non-data files), `test.csv  116.4 KB  [git]  · default/test`, `input.txt  1.1
    MB  [git]  · default/?`, `train.csv  1.2 MB  [git]  · default/train`.
  * Selected `test.csv` (`Selected: 1 files · 116.4 KB`) → Download selected → `USE INTERNAL
    STORAGE` → `Download finished: 1/1 files verified → internal app storage.` (the refactored
    `manifestEntry`/`recordEntry` path); manifest text `manifest: 2 verified files · 1.2 MB · 0
    duplicates / · Trelis/tiny-shakespeare/input.txt [config/split unknown] — 1.1 MB — verified —
    unique / · Trelis/tiny-shakespeare/test.csv [default/test] — 116.4 KB — verified — unique`;
    raw `test.csv` 119,222 bytes.
  * `wikimedia/wikipedia` → Inspect: `Configs (323): 20231101.ab, 20231101.ace, 20231101.ady,
    20231101.af … (+319 more)`, `Splits (1): train`; `FILES (557)`, rows
    `20231101.cr/train-00000-of-00001.parquet  35.2 KB  [LFS sha256]  · 20231101.cr/train` (no
    download).
  * `allenai/dolma` → Inspect (datasets-server HTTP 501): `Configs: not reported by Hugging Face
    metadata`, `Splits: not reported by Hugging Face metadata`; `FILES (11)`.
  * No app `FATAL EXCEPTION`; test screenshots and `ui.xml` removed from `/sdcard`.
  * Not exercised: SAF/microSD download with config/split, the Automatic prototype's fresh-state
    download, path matching for other datasets.
* Release record: published as GitHub release `v1.11.0` (id 497627567, tag and `main` at
  `47caf83`, asset `IMA-Trainer-1.11.0.apk` 11,688,820 bytes, digest
  `sha256:81a5c5095591a0521c0cbe30a2d61368938b9a20f86042cdb7f64dc42b6e3453`, state
  `uploaded`); the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.11.0 release was published: Settings → Check now reported
  `Installed: v1.11.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.11.0
  (latest release: v1.11.0).`, `Last check: 2026-12-25 10:57:48`.

### v1.10.0 parallel tokenizer in the app (emulator API 37, x86_64)

* Host tokenizer tests (`cd tokenizer && cargo test --release`): 2 passed, 0 failed in 19.81 s
  (build 44 tree, after the review fixes; the build 43 tree ran the same two tests in 1.28 s).
  `stream_tests::formatted_stream_matches_kotlin_layout` trains a 420-token vocabulary on a
  ~220 KB sample, then encodes a > 9 MiB input (nine 1 MiB pieces) with `code_domain` false and
  true and 1, 2 and 4 threads, so multiple pieces, the parallel batches of 2 and 4 pieces, the
  `<eos>` carry across pieces, output order and the per-piece progress reports (at least 9
  strictly increasing calls ending at the full byte and text-token totals) are compared
  byte-for-byte with the Kotlin-layout reference (`<bos>`, optional `<|code|>`, text ids, `<eos>`
  after every 512 ids, `<|/code|>` for the code domain, final `<eos>`); the plain
  `encode_file_streaming` output stays ids-only. `stream_tests::failed_encode_removes_stale_tmp`
  checks that a failed encode leaves no `.tmp` file.
* Android library builds (NDK 28.2 clang, Android 29): build 43 tree x86_64 22.46 s, aarch64
  22.93 s; build 44 tree (per-piece progress) x86_64 21.76 s, aarch64 21.65 s; stripped with
  `llvm-strip --strip-unneeded`: x86_64 605,584 bytes, arm64-v8a 548,896 bytes; `llvm-nm -D`
  lists 11 `Java_com_iqmax_ima_TokNative_*` exports including `nativeEncodeFile`.
* Release build 43 (first verified build; `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL
  in 4m 7s): 11,676,964 bytes, SHA-256
  `c0754503c19fb76f9edf863174a37201594f3e1356e41b571cbbe81fb019e5d1`. Build 44 (review-pass
  fixes: progress per encoded piece, multi-piece host test, stale-`.tmp` test; `gradle --no-daemon
  assembleRelease` → BUILD SUCCESSFUL in 3m 19s) is the final APK: 11,677,064 bytes, SHA-256
  `4cc133883640f6223ede5b6e9296ee4a981cb7bbc3b5bc734b7f4f3d22c3aa9c`, versionCode 18,
  versionName 1.10.0; `aapt2 dump badging`: `arm64-v8a` + `x86_64`, tokenizer library sizes in
  the APK 548,896 and 605,584; `apksigner verify --print-certs`: certificate SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853` (same release key). `dist/`
  holds only this APK. The checks below are from build 43 unless marked build 44.
* Installed over the v1.9.0 state (checkpoint `PROTO_1225_034336`, vocabulary 11,262 tokens, lock
  hash `69afe6f2…`, 232.5 KB, internal raw `raw/Trelis_tiny-shakespeare/input.txt` 1,115,394
  bytes, no microSD storage folder). Emulator settings: night mode `no`, font scale 1.0.
* Build 43: Training → `Tokenize raw file…` → `[internal] input.txt (1.1 MB)` (internal raw →
  internal output, parallel path): the token picker then held `[internal] input.txt_83218.tokens
  (1.8 MB · ~480812 tokens)`; a second run created `input.txt_80669.tokens (1.8 MB · ~480812 tokens)` and
  the top of the Training tab showed it selected. Run control line: `State: idle · tokenized
  479873 tokens · parallel, 4 threads, 1443 ms`. Check: 479,873 text tokens + 937 `<eos>`
  boundaries (one per 512 text tokens) + `<bos>` + final `<eos>` = 480,812 ids = 1,923,248 bytes;
  the single-thread Kotlin stream from the same raw file and vocabulary recorded earlier
  (`auto_1224_195847.tokens`, 480,812 tokens) held 480,812 ids, so the parallel stream has the
  same id count and size.
* Build 43: Training on the parallel stream (`input.txt_80669.tokens` selected, default 4 chunks ×
  16 tokens): `State: running` at 6.8 s → `State: done` at 43.7 s; checkpoint `RUN_1225_091941 ·
  VALID LAYOUT` 64.1 MB (`optimizer: IMA-Diode · tokens: 64 · steps: 64 / last NLL: 13.8365 ·
  cycles(last): 4 · flips: 7049516 · vocab lock: 69afe…`); engine session `64 steps / 64
  tokens`. The test checkpoint was deleted; Checkpoints shows only `PROTO_1225_034336 · VALID
  LAYOUT`.
* Build 44 (final APK), installed over the build 43 data (checkpoint `PROTO_1225_034336`,
  vocabulary 11,262 tokens):
  * A 3.2 MB raw file `big_shakespeare.txt` (3,346,182 bytes = 3 × `input.txt`) was written to
    `raw/Trelis_tiny-shakespeare/` with `adb shell "cat > …"` (`adb push` reported success on
    this emulator image but the file did not appear in `ls`; a shell `echo`/`cat` write did).
    `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal]
    big_shakespeare.txt (3.2 MB)`. Picking the 3.2 MB file: token picker selected `[internal]
    big_shakespeare.txt_35035.tokens (5.5 MB · ~1442432 tokens)`; Run control `State: idle ·
    tokenized 1439619 tokens · parallel, 4 threads, 3344 ms`. Check: 1,439,619 = 3 × 479,873 text
    tokens; + 2,811 `<eos>` (one per 512 text tokens) + `<bos>` + final `<eos>` = 1,442,432 ids =
    5,769,728 bytes (5.5 MB). This run took the multi-piece path (four 1 MiB pieces).
  * Picking `[internal] input.txt (1.1 MB)` next: Run control `State: idle · tokenized 479873
    tokens · parallel, 4 threads, 1311 ms`; token picker selected `[internal]
    input.txt_82186.tokens (1.8 MB · ~480812 tokens)`.
  * Training on the selected new stream (default 4 chunks × 16 tokens): checkpoint
    `RUN_1225_094709 · VALID LAYOUT` 64.1 MB (`optimizer: IMA-Diode · tokens: 64 · steps: 64 /
    last NLL: 13.8365 · cycles(last): 4 · flips: 7049516 / vocab lock: 69afe6f26e40759a…`). The
    test checkpoint was deleted; Checkpoints shows only `PROTO_1225_034336 · VALID LAYOUT`.
  * Cleanup: `big_shakespeare.txt` removed from `raw/` (only `input.txt` left); a stale
    `ima_ckpt_proto_1225_034336.zip` entry in the emulated internal `Download` folder was removed
    (`/sdcard/Download` empty); night mode `no`, `font_scale` 1.0, `always_finish_activities` 0;
    no app `FATAL EXCEPTION`.
* No `FATAL EXCEPTION` from `com.iqmax.ima` in logcat; the `FATAL EXCEPTION: main` lines are
  system processes from the 07:19 reboot incident and the `uiautomator dump` command itself at
  08:57:35 (UiAutomation already registered during an `events` capture), not the app.
* Not exercised: the Automatic prototype's parallel branch (it reuses an existing token stream;
  a fresh app state with no `.tokens` file is needed), SAF/microSD raw input and microSD token
  output (unchanged single-thread Kotlin path), a code-domain raw file on the emulator (the host
  layout test covers `<|code|>` / `<|/code|>`), cancel during tokenization (none exists), and a
  physical phone (arm64 library not run).
* Release record: published as GitHub release `v1.10.0` (id 497578043, tag and `main` at
  `f336aa5`, asset `IMA-Trainer-1.10.0.apk` 11,677,064 bytes, digest
  `sha256:4cc133883640f6223ede5b6e9296ee4a981cb7bbc3b5bc734b7f4f3d22c3aa9c`, state
  `uploaded`); the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.10.0 release was published: Settings → Check now reported
  `Installed: v1.10.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.10.0
  (latest release: v1.10.0).`, `Last check: 2026-12-25 09:54:57`.

### v1.9.0 checkpoint job state across activity recreation (emulator API 37, x86_64)

Build 40 (`gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 18s; incremental rebuild
`compileReleaseKotlin UP-TO-DATE`, 44 s) was the first verified build: 11,631,060 bytes, SHA-256
`7eec732eafaf181225308d46fd5ed6bb23fef3b3ec4b5bc231d4dfdcac9f7c93`. Build 42 (review-pass fixes:
one `finally` per worker flag, single finished-state post, picker helpers return `false` when no
picker can start; `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 55s) is the final
APK: 11,631,296 bytes, SHA-256
`ad46f43ad1d595abd85f29b752576de8d201f2400ebee1e7a349580158684caf`, versionCode 17, versionName
1.9.0, native-code `arm64-v8a` + `x86_64`, same key
(`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`). `dist/` holds only this APK.
The checks below are from build 40 unless marked build 42.

* Installed over the v1.8.0 state (checkpoint `PROTO_1225_034336`). Test file on the SD card:
  `import_new.zip` (32.3 MB deflated archive, top folder `imp_test_1225`).
* Emulator environment: the virtual SD card is mounted with `dirsync`. After two large `adb push`
  operations and the export writes, `android.process.media` (DownloadStorageProvider) was killed
  by ActivityManager for a background ANR and the app process, which depended on that provider,
  was killed with it (no app crash; no `FATAL EXCEPTION` from `com.iqmax.ima`). The emulator was
  rebooted; a `system_server` fatal exception and SystemUI / launcher ANR dialogs followed (system
  processes only). DocumentsUI's "Downloads" root kept a stale 0-byte entry of the interrupted
  export and did not list the pushed file; Show roots → SDCARD → Download showed the real file
  (used for the tests).
* Export with a font-scale relaunch (`settings put system font_scale 1.2`, 1.2 s after SAVE):
  relaunch `WindowManager: finishDrawing of relaunch: Window{11e641d … MainActivity} 1626ms`;
  recreated Checkpoints tab showed `export: writing ima_ckpt_proto_1225_034336.zip: 54.8 MB /
  64.1 MB`; tapping `Export .zip…` during the write opened no picker (top stayed MainActivity);
  final `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 16831 ms`; pulled archive
  67,224,461 bytes, `unzip -t` `No errors detected`.
* Import with a font-scale relaunch: relaunch logged at 07:43:12.288 during the import; restored
  tab showed `import: imp_test_1225 · 64.1 MB · 8 files · 13300 ms` and card `IMP_TEST_1225 · VALID
  LAYOUT`.
* Import with a night-mode relaunch (`adb shell cmd uimode night yes`, same layout sizes):
  relaunch logged at 07:47:43.401 (`Window{bbc7f22 …}`), pid unchanged (in-process recreation, top
  MainActivity at t=4.4 s); `Import .zip…` tapped at (847, 1017) at t=6.1 s (import ended at
  10.5 s) opened no picker; the first dump after the job showed `import: imp_test_1225 · 64.1 MB ·
  8 files · 10502 ms` on the Checkpoints tab with cards `IMP_TEST_1225` and `PROTO_1225_034336`;
  the same tap after the job opened the picker. The night-mode reset (`cmd uimode night no`) was
  issued while the DocumentsUI picker was still on top (no second iqmax relaunch in logcat); the
  dump after Back still showed the import result.
* Export with a night-mode relaunch: relaunch logged at 07:48:52.776; tapping `Export .zip…` at
  (294, 1868) during the 9.2 s job opened no picker; final `export: ima_ckpt_imp_test_1225.zip ·
  64.1 MB · 8 files · 9242 ms`; after the second relaunch (07:49:06) the result stayed; pulled
  archive 67,224,389 bytes, `unzip -t` `No errors detected`.
* In-process duplicate import: `import: failed — a checkpoint named imp_test_1225 already exists —
  delete it first` at t=4.7 s; cards unchanged.
* `Verify` on `IMP_TEST_1225`: `verify: imp_test_1225: manifest + blobs verified, loaded`; engine
  session 512 steps / 512 tokens.
* Cleanup: `IMP_TEST_1225` deleted (only `PROTO_1225_034336 · VALID LAYOUT` left); SD test files
  removed (Download empty, 504 MB free); night mode `no`, `font_scale` 1.0,
  `always_finish_activities` 0; no `FATAL EXCEPTION` from `com.iqmax.ima`.
* Build 42 (installed over the build 40 state with `PROTO_1225_034336`):
  * Export with a night-mode relaunch: start pid 9432, card PROTO; `Export .zip…` at
    (294, 1748) → SAVE → night yes 0.8 s later; relaunch logged at 08:10:19.203
    (`Window{3ebe9e9 …}`); after the relaunch pid 9432, top MainActivity; a tap on
    `Export .zip…` during the 12,979 ms job opened no picker; status `export:
    ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 12979 ms`; after night no (relaunch
    08:10:34.409) the result stayed; archive 67,224,461 bytes passed `unzip -t`.
  * Import with a night-mode relaunch: start pid 9432, card PROTO; `Import .zip…` at
    (847, 1017) → `import_new.zip` → night yes; relaunch logged at 08:11:14.858
    (`Window{17718ea …}`); a tap on `Import .zip…` during the 7,555 ms job opened no picker;
    status `import: imp_test_1225 · 64.1 MB · 8 files · 7555 ms`, cards `IMP_TEST_1225` and
    `PROTO_1225_034336`; the same tap after the job opened DocumentsUI.
  * Tab switch Checkpoints → Dashboard → Checkpoints: `verify:`, export and import lines and the
    cards stayed. `Verify` → `verify: imp_test_1225: manifest + blobs verified, loaded`, engine
    512 steps / 512 tokens. An activity relaunch (night yes 08:12:56.618, night no
    08:13:03.254) cleared the `verify:` line while the export and import results and cards
    stayed.
  * `Export .zip…` after the job opened DocumentsUI; Back returned to MainActivity with the
    status unchanged. Duplicate import: `Import .zip…` listed `import_new.zip` in the Downloads
    root, picking it returned `import: failed — a checkpoint named imp_test_1225 already exists —
    delete it first`; cards unchanged.
  * Cleanup: `IMP_TEST_1225` deleted (only `PROTO_1225_034336 · VALID LAYOUT` left); SD files
    removed (Download empty, 504 MB free); night mode `no`, `font_scale` 1.0,
    `always_finish_activities` 0; no `FATAL EXCEPTION` from `com.iqmax.ima`.
* Not exercised: recreation during the export-failure path (partial file deletion and its text),
  a tab switch away from and back to Checkpoints during a running job, a job running while a tab
  other than Checkpoints is restored, process death during a worker, and
  `always_finish_activities`-triggered destruction (did not trigger on this emulator image).
* Final v1.9.0 APK (build 42): 11,631,296 bytes, SHA-256
  `ad46f43ad1d595abd85f29b752576de8d201f2400ebee1e7a349580158684caf`, versionCode 17, versionName
  1.9.0; build 40 (first verified build): 11,631,060 bytes, SHA-256
  `7eec732eafaf181225308d46fd5ed6bb23fef3b3ec4b5bc231d4dfdcac9f7c93`.
* Release record: published as `v1.9.0` (release id 497496353, tag and `main` at commit
  `a006b61`, rebased on the user's `ef87f49` LICENSE and `76cb894` README heading commits; the
  first push was rejected as non-fast-forward and nothing was forced). GitHub API
  `/releases/latest` returned tag `v1.9.0`, release id 497496353, asset
  `IMA-Trainer-1.9.0.apk` 11,631,296 bytes, digest
  `sha256:ad46f43ad1d595abd85f29b752576de8d201f2400ebee1e7a349580158684caf`, state `uploaded`;
  the README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.9.0 release was published: Settings → Check now reported
  `Installed: v1.9.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.9.0
  (latest release: v1.9.0).`, `Last check: 2026-12-25 08:18:29`.

### v1.8.0 activity recreation and picker results (emulator API 37, x86_64)

Build 38 (`gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 22s) was the first verified
build; build 39 (review-pass fixes: `failExport` deletes the empty document when the checkpoint
vanished after the picker, `PickAction` constants, screen index computed once; `gradle --no-daemon
assembleRelease` → BUILD SUCCESSFUL in 4m 17s) is the final APK. The checks below are from build 38
unless marked build 39.

* Installed over the v1.7.0 state (checkpoint `proto_1225_034336`, 2-run history). Test files on
  the SD card: `import_new.zip` (valid deflated archive of `imp_test_1225`), `import_dup.zip`
  (top folder `proto_1225_034336`), `note.txt`.
* Emulator note: `settings put global always_finish_activities 1` (the "Don't keep activities"
  option) did not destroy the activity on this image — after returning from a picker the same
  activity record (`ActivityRecord{2002428 …}`) and the same screen instance (previous
  import/verify lines still in the status) were present — and plain `am kill` did not kill the
  process while the picker was on top. `am kill-all` with DocumentsUI on top did kill it (pid →
  none), so recreation was tested by process death (`am kill-all`) and by the in-process relaunch
  from a font-scale change (`settings put system font_scale 1.2`; logcat `WindowManager:
  finishDrawing of relaunch: Window{… com.iqmax.ima/com.iqmax.ima.MainActivity} 1411ms`).
* Process killed while the picker is open (`am kill-all`; pid gone, DocumentsUI still on top):
  * Import: `Import .zip…` → `import_new.zip` → new process 9056, activity recreated on the
    Checkpoints tab, `import: imp_test_1225 · 64.1 MB · 8 files · 14181 ms`; cards
    `IMP_TEST_1225 · VALID LAYOUT`, `PROTO_1225_034336 · VALID LAYOUT`.
  * Export: `Export .zip…` on `imp_test_1225` → SAVE → new process 9306, Checkpoints tab,
    `export: writing ima_ckpt_imp_test_1225.zip: 59.9 MB / 64.1 MB` → `export:
    ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files · 10203 ms`; the saved file (67,224,389 bytes)
    was pulled; `unzip -t` reported `No errors detected`; 9 entries (folder `imp_test_1225/` +
    8 files).
  * Cancel: Back in the import picker after a kill → new process 9506 recreates on Checkpoints
    with no `import:` line; a second `Import .zip…` opens the picker again.
  * Vocabulary: `Import text via SAF` → `note.txt` → new process 9827; the source list showed
    `[imported] imported_1798207567179.txt (94 B)`.
  * Settings: `Choose storage folder` → tree picker → folder `ima180` created on the SD card →
    USE THIS FOLDER → ALLOW → new process 10735, Settings tab restored, `Storage target:
    microSD (SDCARD) · free 345.4 MB of 510.0 MB / SAF root:
    content://com.android.externalstorage.documents/tree/0000-0000%3Aima180 / … ✓ Datasets and
    tokenized streams are written to microSD`; `Use internal storage` then showed `Storage
    target: internal app storage`.
* In-process relaunch: on the Settings tab, `font_scale 1.2` (relaunch logged) and back to `1.0`:
  the app stayed on the Settings tab after both relaunches (`Choose storage folder` visible).
* Without recreation: Back in the import picker returned to Checkpoints with no import line; a
  second tap opened the picker; `import_dup.zip` → `import: failed — a checkpoint named
  proto_1225_034336 already exists — delete it first` (t≈6 s); cards unchanged; `Verify` on
  `IMP_TEST_1225` loaded it (`512 steps / 512 tokens`).
* Build 39 (review-pass fixes; `am kill-all` sometimes left the process alive while the picker
  was open and `am kill com.iqmax.ima` then killed it, pid → none, so the tests checked the pid
  before continuing):
  * In-process import: `import_new.zip` → `import: imp_test_1225 · 64.1 MB · 8 files · 20763 ms`;
    cards `IMP_TEST_1225`, `PROTO_1225_034336`.
  * Process death while the import picker was open → `import_dup.zip`: new process 12908,
    Checkpoints tab restored, `import: failed — a checkpoint named proto_1225_034336 already
    exists — delete it first`; cards unchanged.
  * In-process export: `Export .zip…` on `imp_test_1225` → `export: ima_ckpt_imp_test_1225.zip ·
    64.1 MB · 8 files · 10504 ms`; the pulled file (67,224,389 bytes) passed `unzip -t`
    (`No errors detected`).
  * In-process cancel: Back returned to Checkpoints with no new import line; a second tap opened
    the picker again; `import_dup.zip` → duplicate refusal at t≈6 s; `Verify` on `IMP_TEST_1225`
    → `manifest + blobs verified, loaded`, `512 steps / 512 tokens`.
  * Process death while the Training import picker was open → `t.tokens` (128 bytes): new process
    13857, Training tab restored (`TRAINING ENGINE` visible); the token spinner lists `[internal]
    imported_1798209710703.tokens (128 B · ~32 tokens)`.
  * Process death while the Datasets `Storage folder (SAF)` tree picker was open → `ima180b` on
    the SD card → new process 14323, Datasets tab restored, manifest text `Target: microSD
    (SDCARD) · free 345.4 MB of 510.0 MB / SAF root:
    content://com.android.externalstorage.documents/tree/0000-0000%3Aima180b / manifest: 1
    verified files · 1.1 MB · 0 duplicates / · Trelis/tiny-shakespeare/input.txt — 1.1 MB —
    verified — unique`; Settings → `Use internal storage` then showed `Storage target: internal
    app storage`.
* Not exercised: the Datasets download-dialog folder picker and its download continuation after a
  recreation, export when the checkpoint vanished while the picker was open (and the `(partial
  file removed)` text), an activity recreated while an import/export worker is running, and
  `always_finish_activities`-triggered destruction (it did not trigger on this emulator image).
  Vocabulary text import and the Settings storage-folder picker were verified on build 38 and not
  repeated after the action-constant change (their handlers did not change).
* Cleanup: the imported card was deleted; test zips, `note.txt`, `t.tokens`, the exported zip and
  `ima180` / `ima180b` were removed from the SD card (Download empty, 504 MB free);
  `always_finish_activities` set back to 0 and `font_scale` to 1.0. Logcat held one old `FATAL
  EXCEPTION` from 2026-12-24 21:38 (the `uiautomator` dump tool, not the app); no new `FATAL
  EXCEPTION`.

Final v1.8.0 APK (build 39): 11,629,716 bytes, SHA-256
`e32091f9b510d8bcb5221c69f28d2e70f31f5eb44ed041092bebb53d83ebf6af`, versionCode 16, versionName
1.8.0, same key (`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`); `aapt2 dump
badging`: native-code `arm64-v8a` + `x86_64`. `dist/` holds only this APK. Build 38 (first verified
build): 11,629,152 bytes, SHA-256
`2bc8b6653a24960616bc6743e575e1be62573f1767da3a606c79406a3f2c500f`.
* Release record: published as `v1.8.0` (release id 497420952, tag and `main` at commit `5a21dd3`).
  GitHub API `/releases/latest` returned tag `v1.8.0`, release id 497420952, asset
  `IMA-Trainer-1.8.0.apk` 11,629,716 bytes, digest
  `sha256:e32091f9b510d8bcb5221c69f28d2e70f31f5eb44ed041092bebb53d83ebf6af`, state `uploaded`; the
  README on `main` (contents API) holds the same size and hash.
* In-app updater after the v1.8.0 release was published: Settings → Check now reported
  `Installed: v1.8.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.8.0
  (latest release: v1.8.0).`, `Last check: 2026-12-25 06:50:22`.

## Known failures

* None in the final v1.9.0 build (versionCode 17). Four pre-existing tab-switch defects were
  reproduced on the v1.4.0 release build and fixed in v1.4.1 (Training token stream spinner,
  Vocabulary source spinner, Experiments file pickers and description, Hardware GPU probe text).
  On the first v1.3.1 build the history header
  read `RUN HISTORY — newest first (last 1 runs)`; fixed to `(1 run)` and rebuilt. Two failures were
  found and fixed during v1.2.0: (1) the first
  Standard run reported the `training` check as failed because the rule required exactly
  `chunks × 16` tokens (chunks stop at EOS); (2) the audit found that a manual check on a fresh
  process used fresh random weights while the card showed the READY trained samples. Both fixes
  were rebuilt and verified (run #2: 6/6 checks; fresh-process manual check loaded the latest
  checkpoint and returned `abhor Mercutio`).
