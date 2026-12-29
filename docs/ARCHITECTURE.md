# IMA Trainer — Architecture

This document describes the architecture of the actual source tree: modules, interfaces, data
flow and decisions. It is kept in sync with the code; when a module changes, update this file in
the same commit. User-facing behaviour, output text and measured values are in the README and
`docs/TESTING.md`.

## Layers

```
Android app (Kotlin, package com.iqmax.ima)
  ├─ JNI ──► C++17 engine   (libima_engine.so)     model, training, inference, checkpoints, platform
  └─ JNI ──► Rust tokenizer (libima_tokenizer.so)  byte-level BPE trainer, vocabulary, encode/decode
```

* `minSdk 29` (Android 10), `targetSdk 36`, `compileSdk 36`, JDK 17, AGP 9.5, Gradle 9.6.
* Native libraries are prebuilt for `arm64-v8a` (primary target) and `x86_64` (emulator) and stored
  in `app/src/main/jniLibs/<abi>/`.
* All persistent learned state is 1 bit per parameter: model weights, optimizer momentum and KV
  cache. Floating point exists only in transient arithmetic.

## Repository layout

The top-level source map (`engine/` C++ files, `appcore/` and `tokenizer/` Rust files, `app/`, `tools/`,
`docs/`, `dist/`) is in the README section "What's in this repository". App source roles:

```
app/src/main/java/com/iqmax/ima/
  Native.kt                 JNI declarations for engine and tokenizer
  CoreNative.kt             JNI declarations for the Rust core (libima_core.so); loads the host build when ima.core.dir is set (v1.35.0) (v1.49.10: fail-safe `eval*` wrappers; v1.49.11: reference value as a JNI `double`; v1.49.12: fail-safe `proto*` wrappers and `evalArmMaskNote`; v1.49.13: stream-choice and refusal `proto*` wrappers; v1.49.14: report text `protoReport*` wrappers, 104 JNI functions; v1.49.41: `historyCsv`, 105 JNI functions) (v1.36.0: also `FileHash`, `sha256File`, `sha256Fd`, `verifyManifest`; v1.37.0: `TreeFile`, `parseTree`, `firstFile`; v1.38.0: `SearchRow`, `searchRows`, `metaJson` (`metaFields` returning `List<String>` since v1.41.0); v1.39.0: saved Datasets JSON wrappers; 30 JNI functions; v1.41.0: typed `Meta` fields; v1.42.0: fail-safe download status line wrappers `downloadBegin`, `downloadProgress`, `downloadFailed`, `downloadFinished`, `downloadFixed`; v1.43.0: config/split resolution wrappers `configSplitFixed`, `configSplitResolve`, `configSplitLabel`, `configSplitTag`, `configSplitIsDataName`; v1.44.0: spinner index wrapper `restoreIndex`; v1.45.0: sidecar wrappers `streamIdentityParse`, `streamIdentityJson`; v1.50.0: `historyMerge` wrapper)
  Engine.kt                 Engine: native session controller, training, generation; since v1.49.45 `init` binds the app and `warmUp()` builds the session on a worker thread
  EngineStart.kt            pure start-up status rule of the engine session: `pendingStatus(cached)` = cached status with state `starting` while the worker builds the session (v1.49.45; 2 host tests)
  Storage.kt                Storage (budgets, SAF root, settings) and ProfileStore
  Datasets.kt               Datasets: Hugging Face catalogue, API access, resumable verified downloads, manifest; get() catches IOException and returns code 0 on a network error (v1.31.1), disconnects in finally (v1.31.2); since v1.36.0 `sha256File` and the SAF verify step of `download` use the Rust core (`CoreNative.sha256File` / `sha256Fd` through a detached descriptor); since v1.39.0 `search` returns the raw body (`DatasetsResults.fromSearch` maps it, `searchRowsOf` builds the display rows)
  DatasetsForm.kt           saved Datasets-tab inputs: Form (query, datasetId, selected), clamped, toJson/fromJson, keepListed (v1.31.1), load/save in prefs key datasets_form_json (v1.31.0)
  DatasetsResults.kt        saved Datasets-tab search results: Results (query, savedAt, rows), Row (id, downloads, likes), clamped, fromSearch(query, body, savedAt), toJson/fromJson, load/save in prefs key datasets_results_json (v1.32.0; since v1.39.0 fromSearch and the JSON functions call the Rust core `appcore/src/prefs.rs`)
  DatasetsDownloads.kt      process-wide Datasets download batch state: running, status, attached screen Ui (downloadStatus, downloadDone), begin(text): Boolean (false while running; owns the busy check, v1.33.1), post, finish (v1.33.0)
  DownloadText.kt           pure status lines of a Datasets download batch: IDLE, BUSY, begin, progress, failed, finished (v1.33.0)
  SystemChecks.kt           thin Kotlin wrapper (same API) over the Rust core: Check(title, chip, detail, percent, level), Level, title constants; every function calls CoreNative (v1.34.0; wrapper since v1.35.0)
  HfAuth.kt                 Hugging Face token checks: Status (VALID, REJECTED, NO_ACCESS, NOT_CHECKED), Result(status, text), fromResponse, fromError, check(token) against https://huggingface.co/api/whoami-v2, checkAccess(token, id, sha) (first tree file, one-byte ranged resolve request, no redirects), accessResponse, accessError, firstFile (v1.34.0; v1.34.1: typed status and gated access check)
  DatasetSummary.kt         saved Datasets-tab facts for the card: Summary (prefs key datasets_summary_json: id, files, bytes, gated, savedAt), Meta (prefs key datasets_meta_json: id, gated, sha), Stored (verified manifest files in total and the internal-storage part appFiles/appBytes), fromTree, toJson/fromJson, metaOf, verifiedIn, allVerified (v1.34.0; v1.34.1: storage split and meta; v1.39.0: toJson/fromJson/metaToJson/metaFromJson call the Rust core `appcore/src/prefs.rs`)
  CpuSampler.kt             app process CPU percent of one core between two refreshes from Process.getElapsedCpuTime(); MAX_WINDOW_MS 4000 (longer gap gives -1, v1.34.1) (v1.34.0)
  NetError.kt               NetError.TEXT and text(e): one network error text for Datasets requests; pure Kotlin (v1.31.2); since v1.49.6 the exception type is classified here and the text comes from the Rust core (`netError`)
  Tokenizer.kt              Tokenizer: native handle management, streaming and parallel tokenization
  Experiments.kt            TokenSrc, Experiments: runner and file I/O of the controlled experiments (run, streamMask, streamVocabMask, results.json)
  ExperimentDefs.kt         catalog (no Android classes): Arm, ExperimentDef, ExperimentDefs (13 definitions, cfg, CHUNK_TOKENS, describe, needsTwoFiles, label, chunkTokensIndex) (v1.29.0)
  ExperimentForm.kt         saved Experiments-tab setup: Form (expId, chunks, chunkTokens, fileA, fileB), clamped, toJson/fromJson, load/save in prefs key exp_form_json (v1.29.0)
  ExperimentReport.kt       plain-text report of the recorded experiments: header, body, runBlock (arm metric lines plus saved config), armSummary (shared with the Experiments card), report(ctx); host-tested (v1.46.0, v1.46.1)
  ReportEnv.kt              app(ctx) and device(): app version/package and device/Android/ABI header values shared by PrototypeReport and ExperimentReport (v1.46.1)
  RestoreIndex.kt           restoreIndex: spinner index after a rebuild or Rescan (key match, else previous position clamped), thin wrapper over the Rust core since v1.44.0, host-tested (v1.29.1)
  CheckpointStore.kt        CheckpointStore: listing, verify, list/delete, export and import archives; since v1.36.0 `verifyManifest` delegates the manifest rules and file hashing to the Rust core
  Auto.kt                   AutoPrototype: one-tap pipeline, unseen evaluation, checks, samples, manual check
  PrototypeStore.kt         PrototypeStore: only writer of prototype.json, prototype_history.json, manual_check.json; internal File overloads for host tests; since v1.49.8 history seed and append JSON through the Rust core (the test-only `historyEntry` wrapper removed in v1.49.9)
  PrototypeFormat.kt        PrototypeFormat: pure helpers shared by pipeline, Dashboard and report (UNIFORM_NLL, unseenSummary, f3, pct, fmtEta, floats, offsetError, shortStreamError, streamMismatchError, continueHint; custom budget: clampCustomChunks, autoCustomLabel, CUSTOM_CHUNKS_MIN/MAX/DEFAULT; stream choice: minStreamTokens, pickStream, isCheckpointStream; v1.47.2: Long math in minStreamTokens, explicit tie key in findTokenStream; v1.48.0: isCheckpointStream, pickStream −1 when no stream fits, tokenStreams/StreamFile, newestTokenStream, continueCheckpoint; v1.49.0: budgetPrefKey/budgetPrefIndex, customChunksFromTyped, trainMoreLabel; since v1.49.10 normalizeMask, lossMask, vocabMask, evalMask, vocabLabel and idsFromLabel run in the Rust core, unseenSummary gets its reference pair from the core; number text stays Kotlin `String.format`; since v1.49.11 the reference value crosses as a JNI `double`; since v1.49.12 the rate, budget, label and ETA rules and texts, `armMaskNote` and `groupInt` run in the core (`protoformat.rs`, `protoeval.rs`); since v1.49.13 the stream-choice rules and refusal texts run in the core (`protostream.rs`), while `f3`, `pct` and `floats` stay Kotlin)
  PrototypeReport.kt        PrototypeReport: plain-text report and specSummary (JSON to text; since v1.49.14 `specSummary` calls the core `protoreport.rs`; since v1.49.33 card state and history text moved to PrototypeCard.kt and PrototypeHistoryText.kt)
  PrototypeCard.kt          PrototypeCard: Dashboard card state and cache (CardState, SampleRow, CheckRow, CardEntry, nested CardCache, cardFresh, clearCardCache, cardState), detail and sample builders, and the no-result card (NO_RESULT_DETAIL, noneCard) (v1.49.33; since v1.49.14 `startLine`, `sampleSummary`, `longSampleMeta`, `longSampleBlock`, `manualLine`, `boundaryHit` and `checkRows` call the core `protoreport.rs`)
  PrototypeHistoryText.kt   PrototypeHistoryText (internal, pure JSON-to-text): historyHeading, historyViewKey, formatHistory, repeatOfNewest, sameResult, previousLine, budgetLabel (v1.49.33)
  PrototypePrefs.kt         saved Dashboard choices (budget index 0..3 with 3 = Custom, custom budget chunks, start mode, Continue checkpoint, manual-check length and boundary switch)
  TrainingForm.kt           saved Training-tab Configuration form: Form (domain values), option lists, clamped, index helpers, toJson/fromJson, configJson (engine keys + flipScale), load/save in prefs key train_form_json (v1.28.0; domain values and configJson since v1.28.1)
  TrainingExtras.kt         saved Training-tab inputs outside the Configuration form: Form (tokenKey, prompt, scope, domain, maxTokens), clamped, toJson/fromJson, load/save in prefs key train_extras_json (v1.30.0)
  VocabularyForm.kt         saved Vocabulary-tab inputs: Form (sourceKey, sampleIndex), SAMPLE_MB (8/32/64/128 MB), clamped, toJson/fromJson, load/save in prefs key vocab_form_json (v1.30.0)
  PrefsJson.kt              shared prefs JSON helper for the saved forms: load(ctx, key), save(ctx, key, json), str(obj, key, maxLen) (v1.30.1)
  StreamIdentity.kt         StreamIdentity: token-stream fingerprint (name, bytes, tokens, SHA-256) and the checkpoint sidecar stream.json; since v1.36.0 `hash(File)` uses the Rust core file hash; since v1.45.0 `parse` / `toJson` of the sidecar use the Rust core
  ConfigSplit.kt            ConfigSplitIndex: dataset config/split resolver, thin wrapper over the Rust core (v1.43.0)
  Ui.kt                     Palette, reusable views, LineChartView, BarHistView, spinner helpers; fmtBytes (Locale.US byte sizes)
  Fmt.kt                    pure text helpers (no Android types): fmtUs (Locale.US number text; the only String.format call in app/src/main) and fmtStamp (Locale.US MMdd_HHmmss names, v1.49.40)
  ChartText.kt              chart rules and text: line(name, series), bars(name, labels, values), rowLabel, rowValue, row, lineState, total, hasBars, NO_DATA, NOT_FINITE, LOSS_NEXT_TITLE (v1.49.35; shared row text v1.49.36; drawn edge states and one loss title v1.49.37; one state rule and a title drawn in every state v1.49.38)
  MainActivity.kt           Screen base class, 8-tab activity, 1.5 s refresh ticker, SAF pickers
  DashboardScreen.kt        Dashboard screen
  DatasetsScreen.kt         Datasets screen
  VocabularyScreen.kt       Vocabulary screen
  TrainingScreen.kt         Training screen
  HardwareScreen.kt         Hardware screen
  ExperimentsScreen.kt      Experiments screen
  CheckpointsScreen.kt      Checkpoints screen and CheckpointJobs (process-wide job state)
  SettingsScreen.kt         Settings screen
  TrainingService.kt        foreground service (dataSync) with notification controls
  UpdateVersion.kt          top-level `versionNewer(remote, local)`: the update release compare through the Rust core (v1.49.6)
  UpdateCache.kt            `cachedApkHit` / `cachedApkVerified` / `cachedApkNeedsHash` / `cachedApkDecision`: pure reuse rule for a cached update APK, named hit codes `CACHE_MISS` / `CACHE_SIZE_VERIFIED` / `CACHE_SHA256_VERIFIED`, one private `cachedSizeMatches` (v1.49.7; named codes v1.49.8; lazy-hash decision v1.49.9)
  Update.kt                 GitHub Releases update check, download, SHA-256 verify, installer intent; since v1.49.6 `isNewer` compares versions through the core (`UpdateVersion.kt`) and the cached-APK hash uses `CoreNative.sha256File` (unreadable file = cache miss); since v1.49.7 the reuse decision is `cachedApkHit` / `cachedApkVerified`; since v1.49.9 `cachedApkDecision` runs the rule with `{ cachedSha256(cached) }` and reads the cached hash only when `cachedApkNeedsHash` says it can decide
app/src/main/AndroidManifest.xml
tools/device_probe.sh       adb hardware/software probe (no root)
docs/                       project documentation (this directory)
dist/                       current release APK
```

## App layer

### MainActivity and Screen

`MainActivity` owns a header, an 8-cell `GridLayout` tab bar (Dashboard, Datasets, Vocabulary,
Training, Hardware, Experiments, Checkpoints, Settings) and a content `FrameLayout`. Each tab is a
`Screen` subclass with `build()`, `refresh()` and an optional `onPick(action, uri, arg)` for
document-picker results. `selectTab(i)` rebuilds the screen and starts a 1.5 s ticker (`Handler`)
that calls `refresh()` on the current tab; `onPause` stops the ticker and `onResume` restarts it.
SAF folder/file pickers use `startActivityForResult` with persistable URI permissions.
`createDoc(name, screen, action, arg, mime)` handles `ACTION_CREATE_DOCUMENT` (vocabulary export
uses the default `application/octet-stream`, checkpoint export uses `application/zip`),
`pickOpenFile(screen, action, mime, arg)` handles `ACTION_OPEN_DOCUMENT` (default `*/*`;
checkpoint import passes `application/zip`) and `pickTree(screen, action, arg)` handles
`ACTION_OPEN_DOCUMENT_TREE`. The request in flight (`PickRequest(code, tab, action, arg)`) and the
current tab are stored in the saved instance state (`onSaveInstanceState`: `ima_pick`, `ima_tab`),
so after an activity recreation or process death while a picker is open, `onCreate` restores the
tab (a saved tab wins over the notification `open_tab` extra) and `onActivityResult` selects the
request's tab if needed and calls `Screen.onPick` on it (`uri` is null when the user cancels).
The action names are constants in `PickAction` (MainActivity.kt); a handler that gets an unknown
action shows `Unknown picker action: <action>`. `pickOpenFile`, `pickTree` and `createDoc` return
`false` (and clear `pendingPick`, with a toast) when no picker activity can start.
`Screen.onDestroy()` is an open no-op; the activity
calls it for every screen in `MainActivity.onDestroy()`, and a screen clears process-wide callbacks
that point at it there. Notification permission is requested on API 33+.

`build()` runs again on every tab switch and creates new views, so per-view caches are reset at the
start of `build()` (or the view is redrawn from a long-lived field) and the next `refresh()` refills
it: Dashboard (signature caches, Continue selector), Vocabulary (raw source list; chosen source kept
by path/URI, `lastSourceScan` 5 s throttle), Training (token stream list; chosen stream kept by
file name), Experiments (token file A/B and the definition description; chosen files kept by
path/URI), Hardware (GPU probe text redrawn when `hwShownOn !== gpuText`; last benchmark in
`benchLast`), Checkpoints (list signature over name/modified/bytes/valid; `listSig` is null until
the first draw, so the empty-directory message is drawn too; cards rebuilt only when it changes; the `verify:` line lives in the screen instance, so it
survives tab switches but is cleared by a recreation; import/export progress, result and busy
flags live in the process-wide `CheckpointJobs` object and are drawn by `updateStatus()`).
The three restored lists share `restoreIndex(items, key, prevKey, prevPos)` (Ui.kt): the item
whose key matches `prevKey` if it still exists, else `prevPos` clamped (0 when empty). Datasets
detail view and generated text are transient and not restored.

### Engine (Engine.kt)

`Engine` is a singleton controller for one native session pointer (`Native.create()`), guarded by a
`ReentrantReadWriteLock`: short JNI calls take the read lock through `withSession { }`, and
`resetSession()` builds a new session off the lock, swaps the pointer under the write lock, then
destroys the old session. Training start takes the write lock to set `training` and read the
pointer, so a reset and a training start never interleave. `refreshStatus()` uses `tryLock()`: if a
swap is in progress it returns the last saved status instead of waiting.

* `refreshStatus()` / `setConfig()` / `configJson()` call JNI. Since v1.27.0 `setConfig` also
  caches the accepted `flipScale` in `liveFlipScale` (reset to 1.0 by `resetSession()`), which the
  Training-tab rate spinner reads without a JNI call. Since v1.27.1 `setConfig` is `@Synchronized`
  and the cache write runs under the same read lock as the native call.
* `resetSession()` gives the session fresh deterministic weights (used by the prototype "fresh
  weights" start) and returns null on success or a short failure reason. `schedulerJson()` and
  `benchCpu(rows, cols, iters)` serve the Hardware screen.
* `loadCheckpoint`, `saveCheckpoint` and `generate` run through `withModelIfIdle`: if `training` is
  true they return a JSON error (`ok:false` with the busy message; generation returns an empty
  `tokens` array) and touch nothing. Otherwise they hold the read lock for the call, so a training
  start (write lock) waits until they finish and a checkpoint load/save or generation can never
  overlap a training run.
* `startTraining(tokenFile, ...)` and `startTrainingUri(uri, ...)` (`startTrainingSource`) open the
  token stream (plain file or SAF `ParcelFileDescriptor`), seek to `resumeTokens × 4` bytes
  (`Os.lseek`) when `resumeTokens > 0`, then run `Native.trainSession(...)` on a background
  thread.
  `training` is true while that thread runs; `statusJson` and `phase` hold the last native result;
  `onDone` and `onTrainingEnd` callbacks run on the main thread. Both take an optional
  `stream: StreamIdentity? = null`: the automatic prototype passes the stream it trained on, the
  Training tab passes nothing. When the run ends `done` or `stopped`, the thread writes
  `vocab.lock` and (for a non-null identity) `stream.json` into the checkpoint directory, and
  sets `sessionStream` to that identity (null for the Training tab) before `training` becomes
  false; an error run clears it.
* `generate(prompt, maxTokens, scope, domain, vocabMin, vocabMax, stopAtBoundary = true)` calls
  `Native.generate` (since v1.20.0 with the boundary-stop flag; false lets the completion pass an
  ACL scope boundary, and `firstBoundaryStep` still records where a boundary fired).
* `evaluateFile(file, startToken, maxChunks, chunkTokens)` and `evaluateUri(uri, ...)` call
  `Native.evaluateFile` through `withModelIfIdle` (read lock; refused while training): the stream
  is opened, seeks to `startToken × 4` bytes (int32 LE ids) and the native evaluator scores up to
  `maxChunks` chunks of up to `chunkTokens` tokens (forward pass only: no weight, optimizer or
  checkpoint change; the sequence is reset per chunk). Result
  `{"ok":true,"nll":…,"tokens":…,"chunks":…}` or `{"ok":false,"error":…}`. The native evaluator
  closes the descriptor it receives.
* `saveCheckpoint(name)` writes a checkpoint directory under `filesDir/checkpoints/<name>` and a
  `vocab.lock` sidecar with the tokenizer lock hash, plus `stream.json` with the session's token
  stream identity when it is known (`sessionStream`; an old sidecar of that directory is deleted
  otherwise). `loadCheckpoint(dir)` loads one and sets `sessionStream` from its `stream.json`
  (null when absent or invalid). `resetSession()` clears `sessionStream`.

`Engine.init(ctx)` binds the application context and starts the session on a worker thread (v1.49.45:
`warmUp()`, thread `ima-engine-warmup`; the worker calls `ensure()` and then applies the saved scheduler
profile and excluded core). `Engine.init` used to call `ensure()` on the UI thread inside
`MainActivity.onCreate`, so the first launch after an install could hit the 5 s input timeout
(`IMA Trainer isn't responding`). `refreshStatus()` never builds the session on the caller's thread:
while `ptr == 0` it calls `warmUp()` and returns `EngineStart.pendingStatus(statusJson)` (cached status,
state `starting`). A failed creation stays marked as warming, so the 1.5 s UI ticker does not retry it.

### AutoPrototype (Auto.kt), PrototypeStore, PrototypeFormat, StreamIdentity, PrototypeCard, PrototypeHistoryText and PrototypeReport

The automatic prototype is split into six objects with one-way dependencies (since v1.49.33):
`AutoPrototype` (pipeline), `PrototypeCard` (card state and cache), `PrototypeHistoryText` (pure
history text) and `PrototypeReport` (report and spec summary) use `PrototypeStore` (saved files)
and `PrototypeFormat` (pure text helpers); `PrototypeCard` also reads the live run state and two
constants from `AutoPrototype`, and `PrototypeReport` calls `PrototypeCard` and
`PrototypeHistoryText`. No object calls back into the pipeline layer.

* `AutoPrototype` (`Auto.kt`): the one-tap pipeline, the automatic checks, sampling,
  `evaluateUnseen`, `maskedCompletion`, the checkpoint choice labels, `manualCheck`, the shared run
  state (`running`, `cancelRequested`, `step`, `progress`, `progressPm`, `prevSummary`) and the
  constants `DATASET_ID`, `DATASET_FILE`, `CHUNK_TOKENS`, `SAMPLE_TOKENS`, `EVAL_CHUNKS`,
  `SAMPLE_VOCAB_MIN` (the `BUDGETS` list and the `learnScale` wrapper of v1.27.0–v1.28.0 were
  removed in v1.28.1: the Dashboard reads `PrototypeFormat.AUTO_BUDGETS` and the run reads
  `PrototypeFormat.autoLearnScale` directly).
* `PrototypeStore` (`PrototypeStore.kt`): the only writer of the three saved files in
  `Engine.logsDir()`: `prototype.json` (`load`, `persist`), `prototype_history.json`
  (`loadHistory`, `saveHistory`, `appendHistory`, `historyEntry`,
  `historyBeforeRun`; the cap is `MAX = 32` in `protohistory.rs` since v1.49.26, 12 in v1.49.8–v1.49.25) and `manual_check.json`
  (`loadManualCheck`, `saveManualCheck`). The unused path helpers `stateFile`, `historyFile` and
  `manualCheckFile` were removed in v1.49.19. `load` caches the result with the directory it came from
  and the file stamp of `prototype.json` (v1.49.29, `fileStamp`: `none`, or `lastModified:length`;
  one immutable `ResultEntry(dir, stamp, value)` since v1.49.30, read and written only under the
  `@Synchronized` methods since v1.49.31 (the overlapping `@Volatile` was dropped; the card cache
  keeps its `@Volatile` entry); `persist` publishes only after a successful write (v1.49.31); the
  cache never crosses directories, an external rewrite or a deleted file is seen, `clearCache()`
  drops it in tests) and turns a leftover `running` status into `interrupted`
  (status only, no run fields); `loadHistory` seeds a single entry from a saved ready result on
  first use; `historyBeforeRun` also writes those seeded entries on first use; nothing is
  invented. Since v1.49.8 `loadHistory` and `appendHistory` get the seed and the appended array
  from the Rust core (`protohistory.rs`); the test-only `historyEntry` wrapper was removed in
  v1.49.9 (the `JSONException` text on a non-finite number stays in `appendHistory`). The internal
  `File` overloads take the directory directly, so the file rules run in host JVM tests
  (`PrototypeStoreTest`, 10 tests in a temporary directory; `CoreHistoryTest`, 11 tests through the core
  since v1.49.41).
* `StreamIdentity` (`StreamIdentity.kt`): identity of a token stream: `name`, `bytes`, `tokens`
  (`bytes / 4`) and `sha256` of the whole stream file. `hash(file)` / `hash(ctx, uri, name)` /
  `hash(InputStream, name)` compute it; `toJson` / `parse` / `read(dir)` /
  `write(dir, id)` handle the checkpoint sidecar `stream.json` (version 1, at most 4,096 bytes;
  `tokens` must equal `bytes / 4`, `sha256` 64 lowercase hex digits; an absent, too large or
  invalid file is an unknown stream). Since v1.45.0 (migration step 4e) `parse` and `toJson` run
  in the Rust core (`appcore/src/streamidentity.rs`) with the org.json 20240303 field rules;
  `StreamIdentity.kt` keeps the data class, `short()`, `read`, `write` and the hash helpers.
  `short()` is the one-line Checkpoints label. Plain file and stream code, host tests in
  `StreamIdentityTest` (7 tests).
* `PrototypeFormat` (`PrototypeFormat.kt`): pure helpers with no files and no Android calls:
  `VOCAB_SIZE` (256,000), `VOCAB_LABEL` ("256,000"), `MASK_MIN` (2), `normalizeMask` (2..256,000 =
  mask, else 0; the engine rule), `normalizeScale` (non-finite or <= 0 → 1.0, else clamped to
  0.0625..16: the engine flipScale rule; since v1.24.0; limits owned by the core since v1.49.12), `RATE_CHOICES` (1.0,
  0.5, 0.25, 0.125, 2.0, 4.0), `RATE_EXPERIMENT` (the subset 1.0, 0.5, 0.25), `RATE_CHOICE_LABELS`,
  `rateChoiceLabel`, `rateArmLabel`, `rateChoiceIndex` (the nearest choice after `normalizeScale`;
  one owner for the offered rates, used by the Training-tab spinner and experiment 13; since
  v1.25.0), `armMaskNote(result)` (the arm row's mask note: `· loss masked to N ids`, `· NOT
  masked (all 256,000 ids: <maskError>)`, or empty without `vocabMaskHi`; since v1.26.0),
  `lossMask(result)`, `vocabMask(vocabSize, minVocab)`,
  `evalMask(evaluator result)`, `vocabLabel(mask)` (all since v1.22.1: one owner for the mask rule
  and label; since v1.23.0 `vocabMask` returns 0 for a vocabulary of 256,000 ids or more,
  `idsFromLabel(label)` parses a `"11,262"`-style label back to its id count or 0, and
  `rateLabel(scale)` prints a `flipScale` like `0.5` or `0.25`, `rateNote(scale)` returns `""` for 1.0 and ` · learning rate ×<rateLabel>` otherwise, one owner for the note text since v1.27.1), `AUTO_BUDGETS` (`AutoBudget(name, chunks, rate)`: Quick 32/1.0, Standard 128/0.5, Long 512/0.5), `autoBudget(chunks)`, `autoBudgetName(chunks)`, `autoLearnScale(chunks)` (the rate of the largest budget with chunks ≤ input, else 1.0) and `autoBudgetLabel(b, chunkTokens)` (`Standard: 128 chunks × 16 tokens (2,048 tokens)`, token total with `Locale.US` grouping; all since v1.28.0: the single owner of budget names, chunks and rates; replaces `AUTO_STANDARD_CHUNKS`), `UNIFORM_NLL` (ln 256,000, the default label for results saved before v1.22.0), `unseenSummary`, `f3`, `pct`, `fmtEta`, `floats`, `offsetError`
  (error text when the processed-token count reaches or passes the stream end),
  `shortStreamError` (error text when fewer than `(budget − 1) × chunkTokens + 2` tokens are left
  from the start position), `streamMismatchError` (error text when the checkpoint's recorded
  stream SHA-256 and the selected stream's SHA-256 differ; null when they match or either side is
  unknown), `unreadableStreamError(name)` (v1.49.2: error text when the selected token stream cannot be read; names the stream and the likely causes) and `continueHint` (the Dashboard hint under the start-mode spinners: the checkpoint
  Continue will load, its processed-token count as the start token, the short-stream refusal and,
  since v1.19.1 only when the checkpoint records a stream (`streamRecorded`), the different-stream
  refusal). Shared by the pipeline (`unseen` check text, train progress
  numbers, `evalUniformNll`, the stream checks), the Dashboard and the report text.
  Since v1.49.10 `normalizeMask`, `lossMask`, `vocabMask`, `evalMask`, `vocabLabel` and
  `idsFromLabel` call `CoreNative.eval*` (core `protoeval.rs`); `unseenSummary` gets the
  reference value and ln label from `CoreNative.evalReference` (since v1.49.11 a JNI `double` and
  the label text) and keeps the number text in Kotlin `String.format(Locale.US, …)` (tie rounding of `%.3f` /
  `%.2f` belongs to the platform formatter).
  Since v1.49.12 `normalizeScale`, the rate texts (`rateLabel`, `rateNote`, `rateChoiceLabel`,
  `rateArmLabel`), `rateChoiceIndex`, the budget rules and labels (`autoBudgetLabel` → core
  `budget_label`, `autoBudgetName`, `autoLearnScale` → core `budget_learn_scale`, `clampCustomChunks`,
  `autoCustomLabel` → core `custom_label`, `trainMoreLabel`), `budgetPrefKey` / `budgetPrefIndex`,
  `customChunksFromTyped`, `fmtEta` and `armMaskNote` call `CoreNative.proto*` / `evalArmMaskNote`
  (core `protoformat.rs`, `protoeval.rs::arm_mask_note`); `SCALE_MIN` / `SCALE_MAX` live only in
  the core, `AUTO_BUDGET_PREF_KEYS` is built with `budgetPrefKey`, and `autoBudget` stays a list
  lookup. `f3`, `pct` (platform `Formatter` tie rounding) and `floats` (`JSONArray` accessor)
  stay Kotlin.
  Since v1.49.13 `offsetError`, `minStreamTokens`, `pickStream`, `pickReadableStream`,
  `savedStreamIndex`, `skippedUnreadable`, `skippedUnreadableNote`, `isCheckpointStream`,
  `shortStreamError`, `streamMismatchError`, `unreadableStreamError` and `continueHint` call
  `CoreNative.proto*` (core `protostream.rs`); the three nullable refusal functions turn an
  empty core text into null; the list rules convert to `LongArray` / `BooleanArray` /
  `Array<String>` at the call.
* `PrototypeCard` (`PrototypeCard.kt`, v1.49.33, 314 lines): the Dashboard card state (`cardState(ctx,
  live)` / `cardState(dir, live)` with its cache, `CardState`, `SampleRow`, `CheckRow`, `CardEntry`
  with a wrapped KDoc, the `CardCache` holder, `cardFresh`, `clearCardCache`) and the detail and
  sample builders (`readyDetail`, `otherDetail`, `stoppedDetail`, `startLine`, `sampleRows`,
  `sampleMeta`, `sampleSummary`, `longSampleRow`, `longSampleMeta`, `longSampleBlock`, `manualLine`,
  `boundaryHit`, `checkRows`). The no-result text has one owner: `NO_RESULT_DETAIL` and private
  `noneCard(detail, rows, total)`. Inputs: saved data from `PrototypeStore`, the live run state
  (`AutoPrototype.running`, `step`, `progress`, `progressPm`), `Engine.refreshStatus()` during a
  run and runtime info (package and device data). Since v1.49.14 `startLine`, `sampleSummary`,
  `longSampleMeta`, `longSampleBlock`, `manualLine`, `boundaryHit` and `checkRows` call
  `CoreNative.protoReport*` (core `protoreport.rs`); `cardState`, `readyDetail`, `otherDetail`,
  `stoppedDetail`, `sampleRows`, `longSampleRow` and `sampleMeta` stay Kotlin by decision (float
  formats, dates, `isLetterOrDigit` parity).
* `PrototypeHistoryText` (`PrototypeHistoryText.kt`, v1.49.33, 179 lines, `internal object`, pure):
  the history lines (`formatHistory`, `historyHeading`, `historyViewKey`, private `HISTORY_SHOWN =
  6`), `repeatOfNewest`, `sameResult`, `previousLine` (with the v1.22.0 loss-mask rules below) and
  `budgetLabel` (plus private `budgetName`, `lossRange`).
* `PrototypeReport` (`PrototypeReport.kt`, v1.49.33, 100 lines): the plain-text report (`report`)
  and `specSummary`, calling `PrototypeCard` and `PrototypeHistoryText`. The report's
  `token stream:` line prints the storage as `microSD` (`saf`), `SAF folder` (`saf_folder`) or
  `internal` (any other value). Inputs: saved data from `PrototypeStore`, the live run state and
  runtime info (`Native.specJson()`, package and device data). Since v1.49.14 `specSummary` calls
  `CoreNative.protoReport*` (core `protoreport.rs`), where it skips a non-object `components`
  element; the report's own text stays Kotlin by decision (float formats, dates).

The pipeline steps of `AutoPrototype.run` (user-facing behaviour, result text and measured
values are described in the README; this is the call structure):

1. **Data, vocabulary, tokenize**: reuse an existing `.tokens` stream when one can fill the budget
   (`findTokenStream`): a continued run first takes the stream its checkpoint recorded
   (`isCheckpointStream`), whether or not it fits; otherwise the newest stream that fits
   (`pickStream`, −1 when none fits; since v1.49.4 a fresh choice skips streams that cannot be opened for reading, `pickReadableStream`, and names them on the run card). When no stream fits, reuse an existing raw file
   (`findRaw`) and tokenize it; when no raw file exists either and a vocabulary is loaded, reuse
   the newest stream (`newestTokenStream`) so the short-stream check refuses it; with no data at
   all, download `Trelis/tiny-shakespeare/input.txt` through `Datasets`; reuse the loaded
   `filesDir/vocab/ima_256k.imavocab`, else train it from the raw source (32 MB sample budget);
   stream raw → `auto_<date>_<time>.tokens` on the active target. The stream identity is computed
   once (`StreamIdentity.hash`, `streamSha256` in the result; its byte length is used for
   `streamTokens` when known). `findTokenStream` (v1.49.4) probes readability with `canRead` (open/close, no read) for a fresh choice and stores skipped names under `unreadableStreams` (card data line `· skipped unreadable: …`). Since v1.49.5 the selection rules are pure helpers (`savedStreamIndex`, `skippedUnreadable`, `skippedUnreadableNote`); a fresh run with streams but none readable and no raw file stops with `unreadableStreamError` naming the newest stream, and the short-stream refusal appends `Skipped unreadable streams: …`. Since v1.49.2 a null identity (the stream cannot be read) stops the run here with `PrototypeFormat.unreadableStreamError(name)`, before the start-weights step, so no checkpoint is loaded and no run directory is created; the identity is non-null from the hash on (v1.49.3: the dead null branches are gone). Result key `tokenStreamStorage`: `saf` (removable SAF storage,
   the microSD card), `saf_folder` (a SAF folder on non-removable storage, since v1.19.1) or
   `app` (internal storage).
2. **Starting weights** (`start(ctx, maxChunks, continueFromCheckpoint, fromCheckpoint = null)`):
   `AutoPrototype.run` refuses while `Engine.training` is true. Since v1.48.0 the continued run's
   checkpoint is resolved at the data step (`continueCheckpoint`), so the run can prefer its
   recorded stream; a missing or invalid checkpoint is reported before any data work. Fresh weights reset the session
   (`Engine.resetSession()`); Continue loads the latest valid checkpoint or the named valid one
   (`validCheckpoints`, `Engine.loadCheckpoint`) after comparing its `vocab.lock` with the loaded
   vocabulary hash and, when both are known, its recorded stream identity (`Info.stream` from
   `stream.json`) with the selected stream: `PrototypeFormat.streamMismatchError` refuses a
   different stream before the checkpoint is loaded. The result stores `startWeights`,
   `streamOffset` (0 fresh; for Continue the
   model's `modelProcessedTokens` after the load) and, for a continued run, `resumedFrom` and
   `resumedTokens`. `PrototypeFormat.offsetError` and `PrototypeFormat.shortStreamError` refuse a
   stream that ends at or before the offset, or has fewer than
   `(budgetChunks - 1) × chunkTokens + 2` tokens left from it. On the Dashboard the start-mode
   spinner chooses fresh weights or Continue; while Continue is selected, a second spinner lists
   `Latest valid: <name>` plus `<name> · <n> tokens` per valid checkpoint
   (`AutoPrototype.checkpointChoiceLabel`). `showCkptChoices` rebuilds the list only when the
   labels change and sets `loadingChoices` while repopulating, so spinner callbacks during the
   rebuild (or while the name list is empty) are ignored; the listeners write a preference only
   when the value differs. The budget, start mode and chosen checkpoint live in `Storage.prefs`
   (`proto_budget` and, since v1.49.0, the stable key `proto_budget_key`; `proto_start_mode`,
   `proto_continue_ckpt` via `PrototypePrefs`);
   `DashboardScreen` restores them in `build()`, shows `PrototypeFormat.continueHint` under the
   spinners, and clears a chosen checkpoint that is no longer in the valid list (falling back to
   latest valid). The button `Train more (continue, N chunks)` (`startMore`; label from `PrototypeFormat.trainMoreLabel`, refreshed with the budget since v1.49.0; compared and set per tick since v1.49.1) is visible only
   while a valid checkpoint exists and the saved state is not `running`; it sets the Continue
   mode with `Latest valid` (`selectedCkpt = null`) and calls `AutoPrototype.start(ctx, chunks,
   true, null)` with the budget spinner's chunk count.
3. **Train**: configure the engine (optimizer diode, recurrent depth, adaptive depth, Engram, MTP,
   ACL, binary KV) and call `Engine.startTraining` with chunk 16, the selected budget (32 / 128 /
   512 chunks), `streamOffset` and the stream identity; checkpoint only at the end as
   `proto_<date>_<time>`, with `stream.json` written next to it. Since v1.22.0 `AutoPrototype.train`
   also sets `vocabMaskHi = vocabSize` (the built vocabulary, 11,262 in the current data) in the
   engine config, so the loss, top-1, sampled softmax, MTP sampled loss and evaluation cover only
   ids `[0, vocabSize)`; the run result stores `vocabLossMask`. Since v1.23.0 the same config
   carries `flipScale` and the result stores it as `flipScale`; since v1.27.0 its value comes from
   `PrototypeFormat.autoLearnScale(chunks)` (v1.27.0–v1.28.0 through the removed `AutoPrototype.learnScale`/`BUDGETS` wrappers; 1.0 for
   Quick at 32 chunks, 0.5 for Standard at 128 and Long at 512), and the Dashboard budget labels
   append `PrototypeFormat.rateNote(...)` (` · learning rate ×0.5`) for Standard and Long; since
   v1.28.0 the labels are `b.label + PrototypeFormat.rateNote(b.rate.toDouble())` and `b.label`
   comes from `PrototypeFormat.autoBudgetLabel` (`Standard: 128 chunks × 16 tokens (2,048 tokens) ·
   learning rate ×0.5`).
   Since v1.47.0 the Dashboard budget spinner has a fourth entry, Custom, whose chunk count comes
   from a number field (1..4,096 chunks, `PrototypeFormat.CUSTOM_CHUNKS_MIN`..`CUSTOM_CHUNKS_MAX`;
   default `CUSTOM_CHUNKS_DEFAULT` = 1,024); `PrototypeFormat.clampCustomChunks` clamps typed
   values, `PrototypePrefs.customChunks`/`setCustomChunks` store the last valid count
   (`proto_custom_chunks`), `PrototypePrefs.budget` stores index 0..3 (Custom = `AUTO_BUDGETS.size`), saved since v1.49.0 as the stable key
   `proto_budget_key` (`quick`, `standard`, `long`, `custom`; `PrototypeFormat.budgetPrefKey`/`budgetPrefIndex`, which returns −1 for an unknown key since v1.49.1) next to
   the old index for older versions (read when no key exists or the key is unknown),
   and `PrototypeFormat.autoCustomLabel(chunks, 16)` prints `Custom: N chunks × 16 tokens (X tokens)`
   plus `rateNote(autoLearnScale(N))` in the info line under the field. `DashboardScreen.budgetChunks()`
   feeds `startAuto` and `startMore`; since v1.49.0 `normalizeCustomEdit()` writes the clamped count back into the
   field when editing ends (`customChunksFromTyped`: out of range → 1 or 4,096, empty or non-numeric → last valid) and
   `currentBudgetChunks()` reads the budget without touching the field (used for the `Train more` label, set per tick when
   the text differs since v1.49.1; the chunk count is not in the checkpoint-scan refresh key); since v1.49.1 the text
   watcher and `normalizeCustomEdit()` save through `applyCustomChunks(c)` (clamp, save, info line: the one writer of
   `customChunksValid`); a Custom run uses the same `autoLearnScale(maxChunks)` rate
   rule (1.0 below 128 chunks, 0.5 from 128 chunks up), has no entry in `AUTO_BUDGETS`, and (unless the
   count is 32, 128 or 512) is shown as `N chunks` in history, detail, report and the vs-previous line
   (`formatHistory` builds one `budgetText`, so an unnamed budget prints its count once).
   Since v1.47.1 `AutoPrototype.findTokenStream(ctx, needTokens, saved)` merges the internal and
   microSD (SAF) `.tokens` streams (`tokenStreams`: positive length; tokens = bytes / 4), sorts them
   newest first (`lastModified` newest first, then microSD first on a tie as an explicit sort key
   since v1.47.2) and calls `PrototypeFormat.pickStream(tokens, need)` with
   `need = PrototypeFormat.minStreamTokens(maxChunks, 16)`. Since v1.48.0 `pickStream` returns the
   newest stream that fits, or −1 when none fits; a continued run first takes the stream its
   checkpoint recorded (`saved`; the same SHA-256, else the same name;
   `PrototypeFormat.isCheckpointStream`) when present, whether or not it fits, so the checkpoint's
   token position stays valid; since v1.49.4 a continued run keeps the stream with the recorded name even when it cannot be read (hash null), so it stops with the unreadable-stream error that names it. On −1 the run falls back to an existing raw file and tokenizes it,
   or, when no raw file exists, reuses the newest stream (`newestTokenStream`) so the short-stream
   refusal names it. `continueCheckpoint` resolves the continued run's checkpoint at the data step
   (`StreamFile` and `tokenStreams` hold the shared stream list). `minStreamTokens` = (chunks − 1) ×
   chunkTokens + 2 is the one owner of the need (computed in Long since v1.47.2, so any Int chunk
   count is safe) and is also used by `PrototypeFormat.shortStreamError`; a newer but too-short
   stream is skipped when an older stream can fill the budget.
   `AutoPrototype.train` stores the same start index in `Storage.prefs` as `train_resume_tokens`
   (with `train_max_chunks`, `train_chunk_tokens`, `train_ckpt_every`, `train_ckpt_name`,
   `train_token_file` / `train_token_uri`), which `TrainingService` reads back for its start call.
4. **Sample**: three prompts through `maskedCompletion(promptIds, 24, 16, vocabSize)` (one
   `Engine.generate` with the `[16, vocabSize)` mask and the boundary stop on, text cleaning,
   readable count, `inMask`); candidates are sorted best first (readable characters, then text
   length). Since v1.20.0 the best prompt is generated again for `LONG_SAMPLE_TOKENS = 64` tokens
   with `stopAtBoundary = false` into result keys `longSample` / `longSampleMax` (`ids` holds the
   first 24 ids; the Dashboard card shows the `LONGER` row and the report a `LONG SAMPLE` block).
5. **Unseen evaluation**: `evaluateUnseen(tk, streamOffset + trainedTokens)` calls
   `Engine.evaluateFile` or `Engine.evaluateUri` with `EVAL_CHUNKS = 8` chunks of
   `CHUNK_TOKENS = 16`; the result stores `evalNll`, `evalTokens`, `evalChunks`, `evalStartToken`,
   `evalMs` and `evalUniformNll`, or `evalError` when the evaluator fails or returns no tokens.
   Since v1.22.0 the evaluator JSON reports the mask it scored with (`vocabMaskHi`);
   `PrototypeFormat.evalMask` normalizes it (2..256,000 = mask, else 0, as the engine does) and
   the run stores `evalUniformLabel` (for example `9.329 (ln 11,262)`; v1.22.0 also stored
   `evalUniformNll = ln(mask)`; the form key `evalMaskHi` was dropped in v1.22.1; since v1.23.0
   `AutoPrototype` writes only the label), and `unseenSummary` derives the uniform NLL from the
   label through `idsFromLabel` (label wins when valid, else the stored `evalUniformNll`, else
   `UNIFORM_NLL`); when the evaluator returned 0 (or for a run saved before v1.22.0) the label
   is `256,000`. Edge (no released result has this shape): if a stored label is invalid but a
   masked `evalUniformNll` exists, the line prints that stored NLL with the `ln 256,000` label
   (follow-up: derive label and NLL from the same fallback).
6. **Checks**: `AutoPrototype.buildChecks` adds a check only from a measured value or file
   (`data`, `vocabulary`, `training`, `checkpoint`, `mask`, `samples`, plus `unseen` when `evalNll`
   exists); the `training` check accepts EOS-truncated chunks (`chunks == budget`,
   `0 < tokens <= chunks × chunkTokens`).
7. **Save and history**: `PrototypeStore.persist` writes `prototype.json` (result, per-chunk loss
   curves, candidates, checks, `finishedAt`, `previous`); a `ready` run is appended to
   `prototype_history.json` first (`appendHistory`, at most `MAX = 32` entries in `protohistory.rs` since v1.49.26 (12 before), newest
   first; `historyBeforeRun` seeds one entry from a saved ready result on first use).

`start()` captures the key numbers of the last finished `ready` run in `prevSummary` (budget,
loss EMA, next-token loss, tokens/s, top-1 accuracy, unseen NLL, and since v1.22.0
`vocabLossMask`); the new result stores them as `previous`, and the Dashboard builds the
"vs previous run" line from them (`previousLine`: next-token loss, loss EMA, top-1 accuracy,
unseen NLL, speed; a value missing in either run, for example unseen NLL in a run saved before
v1.14.0, is left out). Since v1.22.0 the four loss values are printed only when both runs have
the same `vocabLossMask` (absent = 0, the old full-256,000 scoring); otherwise `previousLine`
prints `loss not compared (previous run scored all 256,000 ids, this run scored 11,262 vocabulary
ids)` and only the speed delta. The history entry (`historyEntry` in `protohistory.rs`) also stores `vocabLossMask`, and
`formatHistory` appends `· loss masked to N ids` for masked entries; `readyDetail` appends
`· loss masked to N of 256,000 ids` to its training line. Since v1.23.0 it also appends
`· learning rate ×<value>` (via `PrototypeFormat.rateLabel`) when the result stores a
`flipScale` other than 1.0; older results and the default print no note. The stored value is read
through `PrototypeFormat.normalizeScale` (since v1.24.0), so an out-of-range stored value shows
the rate the engine would use; the absent key defaults to 1.0 (no `has` guard needed). Since v1.22.1 all of these normalize
the stored value through `PrototypeFormat.lossMask` (2..256,000, else 0), like the engine. The history entry (`historyEntry`
in `protohistory.rs`) stores the same unseen NLL as `evalNll` (−1 when not measured); `formatHistory`
prints it as `eval` (or `–`). `previousLine` and `formatHistory` live in `PrototypeHistoryText` (moved from `PrototypeReport` in v1.49.33);
the history file is written by `PrototypeStore` and the entry rule lives in `protohistory.rs`. A run interrupted by process death is reported as
`interrupted` on the next load (`PrototypeStore.load`).

`manualCheck(ctx, prompt, maxTokens=24, stopAtBoundary=true)` runs one masked completion through
`maskedCompletion` with the typed prompt (`maxTokens` clamped to 1..128 since v1.20.0), stores it
in `filesDir/experiments/manual_check.json` (`PrototypeStore.saveManualCheck`) and returns the
prompt, the session used, text, ids, mask bounds, in-mask flag, readable count, boundary flag,
`maxTokens` (saved, not printed), `stopAtBoundary`, `firstBoundaryStep` and time. The Dashboard
`Length: 24 / 64 / 128 tokens` spinner and `Stop at ACL boundary` switch are saved in
`Storage.prefs` since v1.21.0 (`proto_manual_len` = 0..2 into `PrototypePrefs.MANUAL_LENGTHS`, default
0 = 24 tokens; `proto_manual_boundary` = 1 stop / 0 pass, default 1) via `PrototypePrefs`;
`DashboardScreen.build()` restores them, their listeners save a changed value, and
`runManualCheck` saves both again before the check. A new app process starts with fresh
weights: when `Engine.refreshStatus()` reports 0 `modelProcessedTokens`, it loads the latest valid
checkpoint (`CheckpointStore.list`, `Engine.loadCheckpoint`) first and records the session it
used (`loaded checkpoint <name>`, else `current session (untrained: ...)`). It refuses to run
while `AutoPrototype.running` or `Engine.training` is true, and never changes `prototype.json`.

`PrototypeCard.cardState(ctx, live)` converts the saved result (or live status while running)
into a `CardState`: state, badge, progress, loss series, detail text, sample rows, sample summary,
check rows and the longer sample row (`longSample`, since v1.20.0). The built state is cached against the directory (v1.49.30), the saved result object and the history-file stamp (`PrototypeStore.historyStamp`: `none`, or `lastModified:length` of `prototype_history.json`; v1.49.28, `cardFresh`; the stamp blind spot is named in `PrototypeStore.fileStamp`) in one immutable `CardEntry` behind one `@Volatile` field (v1.49.29) that also carries its directory (v1.49.30); `cardFresh(entry, r, dir, stamp)` compares the entry's own fields since v1.49.31 and takes a nullable result since v1.49.32 (the no-result card caches on the same entry), so a concurrent reader never sees a torn result/stamp pair and the 1.5 s Dashboard ticker does not
rebuild strings every tick. Saved results from v1.1.0 (no `inMask`/`readable` candidate fields, no
`checks`) are shown with the v1.1.0 ranking rule (longest text first) and a note that the mask was
not re-checked.

`PrototypeReport.specSummary(spec)` formats the `Native.specJson()` component lines and the
`vocab · hidden · heads` line for the Dashboard spec card and the report. `PrototypeCard.otherDetail(r)` is the
detail text for a saved non-ready result (`error`, `stopped`, `interrupted`, fallback `none`),
shared by `cardState` and `report`. Since v1.49.31 a `NOT RUN YET` card (no saved result) lists the stored rows and count like the report; since v1.49.32 the history is read once on the cache path and the no-result card is cached like every other state (null result object). `cardState()` loads the history once (`PrototypeStore.loadHistory(ctx)`), formats the newest `HISTORY_SHOWN` (6) rows with the pure `formatHistory(entries, 6)` (three lines per entry) and stores the stored count in `CardState.historyTotal` (0 when none; v1.49.27; the preformatted `CardState.historyHeading` and the private `historyLines` wrapper were removed). `report` calls `formatHistory(hist, hist.length())` and prints every stored run (up to 32 since v1.49.26, 12 before). `historyHeading(shown, total)` (v1.49.26) builds the Dashboard history label from `history.size` and `historyTotal`: `RUN HISTORY — newest 6 of 13 runs` when more stored runs exist than the 6 shown, `RUN HISTORY — newest first (N run(s))` when every stored run is shown, `""` for none. `historyViewKey(heading, rows)` (v1.49.27) = `heading|row|row…` is the redraw key of the history block in `DashboardScreen.refreshAuto` (heading and rows together). The key is computed from `CardState`, whose cache keys on the directory (v1.49.30), the saved result object and the history-file stamp (v1.49.28, `cardFresh`), so a history-file change alone — or a rewritten saved result (v1.49.29, `fileStamp`) — rebuilds the card on the next tick: the same six rows, the new `historyTotal`, the new heading and the new key. A card without a saved result is cached the same way, keyed on a null result object (v1.49.32).

`PrototypeReport.report(ctx)` builds the plain-text report from saved files and native spec data
only: app and device header (`ReportEnv.app(ctx)` / `ReportEnv.device()` since v1.46.1: `PackageManager`, `Build`, `SUPPORTED_ABIS`; plus time),
`Native.specJson()` with `specSummary`, the saved result (for `running` the live `step` /
`progress`; for non-ready results `otherDetail`; a fixed sentence when no result is saved), the
automatic checks, samples, the saved manual check and `RUN HISTORY` from
`PrototypeStore.loadHistory` + `formatHistory(hist, hist.length())`. `DashboardScreen.showReport()`
shows it in an `AlertDialog` with a selectable monospace `TextView` in a `ScrollView` and Copy
(`ClipboardManager.setPrimaryClip`), Share (`ACTION_SEND` `text/plain` chooser) and Close; the
report is built when the dialog opens and changes no state.

### Storage (Storage.kt)

`Storage` keeps settings in `SharedPreferences("ima_settings")`. `safTree(ctx)` is the optional SAF
folder chosen by the user; when set and granted, raw datasets live in `<tree>/ima/raw_<dataset>/`
and token streams in `<tree>/ima/tokenized/`; otherwise internal app storage is used
(`getExternalFilesDir/raw/<dataset>/`, `filesDir/tokenized/`). `target(ctx)` reports label, free
space (statvfs for removable volumes) and permission state. `usage(ctx)` sums datasets, checkpoints,
tokenized streams and logs.

### Datasets (Datasets.kt)

`Datasets` talks to the public Hugging Face API: `search`, `fetchMeta` (revision, license, gated
flag, last modified, plus `configs`, `splits` and `configFiles` from the card's
`configs[].data_files` globs and the datasets-server `splits?dataset=<id>` list; a typed
`Datasets.Meta` object with nested `ConfigFile` since v1.41.0, built from the core's flat
`metaFields` fields),
`fetchTree` (real file sizes, LFS sha256, pagination via Link header),
resumable `download` (HTTP Range, `.part` file, size check, SHA-256 verification when an LFS oid is
present), manifest in `filesDir/datasets/manifest.json` with cross-dataset dedup by SHA-256, and the
catalogue of 23 curated datasets. Each manifest entry records `id`, `revision`, `path`, `size`,
`expectedSha256`, `sha256`, `category`, `license`, `config`, `split`, `storage`, `file`/`uri`,
`status`, `downloadedAt`, `dedup` and `tokens` (both storage paths share the `manifestEntry` and
`recordEntry` helpers). `Datasets.configSplitIndex(meta)` builds a `ConfigSplitIndex`
(ConfigSplit.kt, a thin wrapper over the Rust core since v1.43.0, with JVM unit tests in `app/src/test/.../ConfigSplitIndexTest.kt` that run through the host library);
the prototype text layer has its own host tests in `app/src/test/.../PrototypeTextTest.kt` and the
prototype store in `app/src/test/.../PrototypeStoreTest.kt`;
the stream identity sidecar in `app/src/test/.../StreamIdentityTest.kt`;
`resolve(path)` gives the config/split of a repository file: the most specific `configFiles` glob
wins; else, for a data-file name (known data extension, optional `.gz`/`.zst`/`.zip`/`.tar`/
`.xz`/`.bz2` suffix), the split is the longest served split name that the file name starts with
(`train-…`, `test.csv`) or a folder equal to a served split name, and the config is a folder equal
to a served config name or the only config of the dataset. Scripts, markdown and files without an
extension never give a split. A part that the rules do not identify is stored as `""` (the
Datasets screen shows `?` and `config/split unknown` through `ConfigSplitIndex.label`/`tag`; old
entries without the keys show the same). Globs support `*`, `**` and `?` only. The Datasets screen
shows `Configs (N)` / `Splits (N)` on the dataset card, which now stays above the file list, and
adds `· config/split` to each file row when known.

The Datasets tab remembers its inputs since v1.31.0 in `DatasetsForm` (prefs key
`datasets_form_json`): the search query (up to 200 characters), the inspected dataset id (up to
200 characters) and the selected file paths (up to 200 paths of up to 512 characters; trimmed,
de-duplicated in order). `DatasetsScreen.build()` restores them: the query goes back into the
search field and a saved dataset id is inspected again (metadata and tree from the Hugging Face
API); when the file list arrives, `loadTree()` calls `DatasetsForm.keepListed` with the 60
listed rows, keeps only saved paths that are listed, checks those boxes before attaching their
listeners and saves the trimmed set if it changed. The form is saved on query edits, on a fresh
`Inspect` (which clears the selection), on checkbox changes, on `Clear` (one save; the boxes are
unchecked with `silentChecks`) and when the listed rows drop a saved path. `inspect(id,
restoreSelection)` ignores a late metadata or tree response whose id is no longer the current
id (v1.31.0); the selection of a restored inspection stays in `selected` (v1.31.1).

Network errors do not throw since v1.31.1: `Datasets.get()` catches `IOException` and returns
code 0 with an empty body (no connection, DNS failure, timeout); since v1.31.2 the catch is
`IOException` only and the connection is closed in `finally`. `fetchMeta` and `fetchTree`
return `Datasets.NET_ERROR` (= `NetError.TEXT`, `network unavailable (no connection or
timeout)`) for code 0, `search` returns an empty list, and the screens show these results in
their status line, so offline Search, Inspect and the automatic restore of a saved dataset show
an error instead of closing the app. `download()` and `downloadToFile()` return
`NetError.text(e)` on failure: `NetError.TEXT` for network exceptions (`UnknownHostException`,
`SocketException`, `SocketTimeoutException`), the exception message otherwise (v1.31.2). Since
v1.49.6 `NetError.text` classifies the exception type (1 unknown host, 2 socket, 3 timeout, 0 other)
and the text comes from the core (`CoreNative.netError`). Other
codes keep their text (gated/unauthorized hint, `HTTP <code>`).

Since v1.32.0 the last search results are saved too in `DatasetsResults` (prefs key
`datasets_results_json`): the query, the time and up to 20 rows (id, downloads, likes) of the
last search that returned rows. `DatasetsScreen.build()` renders them with the caption `Saved
results for "<query>" · <time> — tap Search to refresh`; a search with rows replaces them and
shows live rows without a caption; a search with no rows (`No results or network unavailable.`)
leaves the saved rows in place. The rows come from `DatasetsResults.fromSearch` (trim, drop
empty and repeated ids, clamp counts to `0..1,000,000,000`, at most 20; a row needs a string
id). `Datasets.search` passes the raw counts on as `Long` so the clamp also covers real rows
(v1.32.1). `inspect(..., scroll = ...)` sets `pendingScroll`: a restored inspection does not
scroll to the dataset card when saved results are shown, so the tab opens on the saved results
with the restored dataset card below them (v1.32.1); a fresh Inspect still scrolls to it.

Since v1.33.0 a `Download selected` batch runs one at a time and its status is process-wide
(`DatasetsDownloads`): `DatasetsScreen` refuses a second start while a batch runs (toast `A
download is already running`), shows the batch's progress and result in its own `downloadText`
label under the status line (`DownloadText` lines; hidden until a batch ran in this process),
so inspect, search and restore notes do not overwrite it and a rebuilt tab shows the last line
again; the manifest line refreshes when the batch ends. The worker calls `Datasets.download` with
the application context (v1.33.1), so a recreated activity is not held by a running batch; the
`.part` resume and the storage folder read per file are unchanged (a folder change mid-batch
affects the remaining files while the batch line keeps the target named at the start).

Since v1.34.0 the Hardware tab starts with a `System checks` card (`HardwareScreen`, values from
`SystemChecks`): storage target (from `Storage.usage`: `targetLabel`, `targetOk`,
`targetSaf`, `targetRemovable`, free bytes; bar = free percent; verified manifest bytes split
by the manifest `storage` field: files in internal app storage turn the row to PARTLY
INTERNAL / IN INTERNAL), last inspected dataset share (the summary saved by `DatasetsScreen`
after each successful listing via `DatasetSummary`, plus the inspected metadata saved by
`renderMeta` as `DatasetSummary.Meta` so a gated dataset is known even when its listing
failed; compared with the verified manifest bytes; bar = verified ÷ all bytes), Hugging Face
token (`Test token`: for an inspected gated dataset `HfAuth.checkAccess` sends a one-byte
ranged resolve request for the first tree file — 2xx or a redirect = OK, 401/403 → NO ACCESS;
otherwise `HfAuth.check` whoami-v2 — 401 → REJECTED, 403 → NO ACCESS, network error → NOT
CHECKED; a result belongs to the token it was made with; the detail names Settings → Hugging
Face access and the gated dataset), Vulkan stages
(loader, devices, compute backend: 0/33/66/100), OpenCL stages (loader, device, kernel build,
kernel result: 0/25/50/75/100), app CPU (`CpuSampler`: `Process.getElapsedCpuTime()` per wall
time since the last refresh, a window over 4 s gives -1 and the row reads `SAMPLING`; Android
8+ blocks `/proc/stat` for apps, so whole-device load is not available) and RAM used percent
(native telemetry). The card refreshes with the screen
tick (about 1.5 s); the GPU rows update when `Native.hardwareJson()` returns. Since v1.35.0 the
row texts and numbers come from the Rust core (`appcore/`, `CoreNative`), see "Rust core
(appcore/)" below.

### Rust core (appcore/)

`appcore/` is the Rust core crate (`ima_core` 0.25.1, cdylib `libima_core.so`; plan and
evaluation in `docs/RUST_MIGRATION.md`). Step 1 (v1.35.0) moved the System checks logic
(`SystemChecks`) into it; step 2 (v1.36.0) added `src/hash.rs` (streaming SHA-256 and
`verify_manifest`); step 3a (v1.37.0, audit fixes v1.37.1) added `src/hf.rs` (Hugging Face
tree JSON parsing); step 3b (v1.38.0) added `src/hfmeta.rs` (Hugging Face search rows and
dataset metadata; step 4a in v1.41.0 changed the metadata read to the typed `Meta` struct and
the flat `meta_fields` JNI form); step 3c (v1.39.0, audit fixes v1.39.1) added `src/prefs.rs` (saved Datasets
results, summary and metadata JSON); step 3d (v1.40.0) added `src/forms.rs` (saved screen-form
JSON: DatasetsForm, TrainingForm with its engine config JSON, TrainingExtras, VocabularyForm,
ExperimentForm); step 4b (v1.42.0) added `src/download.rs` (Datasets download status lines of
`DownloadText`); step 4c (v1.43.0, audit fixes v1.43.1) added `src/configsplit.rs` (dataset config/split
resolution of `ConfigSplitIndex`, dynamic-programming glob matcher, no `Index` type, literal
non-BMP glob characters match as one character); step 4d (v1.44.0) added `src/restoreindex.rs`
(spinner index restore of `RestoreIndex`); step 4e (v1.45.0) added `src/streamidentity.rs`
(token-stream sidecar `stream.json` of `StreamIdentity`); step 4f (v1.45.1) added `src/jsonfields.rs`
(shared org.json 20240303-compatible field readers, moved from `forms.rs` and `hf.rs`); step 4g
(v1.49.6) added `src/netupdate.rs` (update version compare and Datasets network-error text; since
v1.49.7 with the Kotlin-exact trim and digit rules); step 4h (v1.49.8) added
`src/protohistory.rs` (run-history JSON of the automatic prototype); step 4i (v1.49.10) added
`src/protoeval.rs` (mask and evaluation rules of the automatic prototype):

* `appcore/src/lib.rs`: pure functions, no Android or JNI types — `Check { title, chip,
  detail, percent, level }`, `Level` (Ok 0, Warn 1, Bad 2, Info 3; `from_ordinal`, other →
  Info), `version`, `fmt_fixed` (Java-compatible half-up rounding), `fmt_bytes`, `percent_of`,
  `bar`, `mask_token` (UTF-16 code units like Kotlin `String.length`/`take`/`takeLast`),
  `gated`, `gated_note`, `storage(label, saf, removable, ok, freeKnown, freeBytes,
  totalBytes, dsFiles, dsBytes, appFiles, appBytes)`, `dataset`, `token(token, gatedId,
  gated)`, `token_testing`, `with_result(c, status, text)` (status 0..3; unknown → NOT
  CHECKED; a VALID result keeps the base level and percent), `gpu_no_data`, `vulkan`,
  `opencl`, `cpu`, `ram`; 8 host unit tests (since v1.49.18: `fmt_bytes_promotes_before_1024`).
* `appcore/src/hash.rs`: streaming SHA-256 (`sha256_bytes`, `sha256_reader`, `sha256_file`,
  `sha256_fd` — Unix, takes ownership of a detached descriptor; 64 KiB buffer; crate `sha2`
  0.10.9) and `verify_manifest(dir, text)` with the checkpoint rules of
  `Model::loadCheckpoint` (line format, UTF-16 `take(60)`, plain names, duplicate check,
  per-file SHA-256, five blob sizes, non-empty `state.json`, `IMAEIDX1` magic, 64 KiB text
  cap enforced in Rust since v1.36.1); 7 host unit tests run on Windows, 8 on Unix hosts. Kotlin callers: `Datasets.sha256File`, the SAF verify step of `Datasets.download`,
  `CheckpointStore.verifyManifest` (keeps its 64 KB cap and throws `BadArchive`; the Kotlin
  wrapper `verifyManifest` is fail-safe),
  `StreamIdentity.hash(File)`.
* `appcore/src/hf.rs` (v1.37.0, audit fixes v1.37.1; `serde_json` 1.0.157): `parse_tree(body)`
  (file rows of one HF tree API page: `type == "file"` only, LFS size/oid or plain size,
  non-object element stops the page, invalid body → no rows), `first_file(body)` (first file
  path, Kotlin `String.trim()` set incl. U+00A0/U+2007/U+202F, 512 UTF-16 units; a cut
  surrogate pair ends in U+FFFD), `tree_row_fields` (4 strings: path, size decimal text,
  sha256, `1`/`0`); 5 host unit tests. Kotlin callers: `Datasets.fetchTree` (per page) and
  `HfAuth.firstFile`.
* `appcore/src/hfmeta.rs` (v1.38.0, audit fixes v1.38.1; metadata read typed in step 4a, v1.41.0; `serde_json` 1.0.157): `search_rows(body)` (`SearchRow`
  `id`, `downloads`, `likes` of each object row of a catalogue search response; a non-object
  stops the page; an invalid body → no rows), `search_row_fields` (3 strings per row: id,
  downloads decimal text, likes decimal text), `meta(id, body, splits_body) -> Option<Meta>` (the
  metadata of `Datasets.fetchMeta` as a `Meta` struct with `ConfigFile` items; `None` = the body
  is not a JSON object: `cardData.configs[].data_files[]` patterns as `configFiles`,
  `cardData.dataset_info` object or array, served config/split names first then card names,
  `license` as JSON text or `(not declared in cardData)`, `sha` with `lastModified` fallback,
  `gated` text default `"false"`, `lastModified`, `downloads`; an invalid splits body adds no
  served names), `meta_fields(&Meta) -> Vec<String>` (flat JNI form: id, sha, license, gated,
  lastModified, downloads, config count + configs, split count + splits, config file count +
  config, split, path triples; the old `meta_json` text function was removed in v1.41.0); 4 host
  unit tests. Kotlin callers: `Datasets.search` (via `searchRowsOf`) and `Datasets.fetchMeta`
  (via `CoreNative.metaFields` → `Datasets.metaFromFields` → `Datasets.Meta`; the GET order stays
  in Kotlin: since v1.38.1 the core parses the metadata body before the splits request, so every
  invalid body gives `parse error` with no splits request, and the pre-fetched fields are used
  when the splits request fails).
  Deliberate difference: serde_json is strict on malformed JSON.
* `appcore/src/prefs.rs` (v1.39.0, audit fixes v1.39.1; `serde_json` 1.0.157):
  `results_from_search(query, body, saved_at)` maps the rows of `hfmeta::search_rows` (id as
  JSON text when not a string, counts through the 64-bit reader with numeric strings, a
  non-object stops the page; composed path since v1.39.1, v1.39.0 parsed the body itself),
  reads each count through a double, clamped to 0..1,000,000,000 and truncated (the old
  `intOf` on the `Long`), duplicate ids keep the first place, at most 20 rows,
  `results_from_json` / `results_to_json` read and write the stored object (`query`, `savedAt`,
  `rows` with `id`, `downloads`, `likes`; query and ids trimmed and cut to 200 UTF-16 units,
  `savedAt` at least 0, a stored `savedAt` must be a JSON integer in `i64` range else 0),
  `results_fields` / `results_json` are the flat JNI forms (id, downloads decimal text, likes
  decimal text); `summary_from_json` / `summary_to_json` (`id`, `files`, `bytes`, `gated`,
  `savedAt`) and `meta_from_json` / `meta_to_json` (`id`, `gated`, `sha`) need a JSON string
  `id` (else the default), read `gated` / `sha` only as JSON strings, clamp `files`, `bytes`,
  `savedAt` to at least 0 (stored numeric strings follow the `json_int` / `json_long` rules of
  `hf.rs`) and trim / cut strings (id 200, gated 20, sha 64); `to_json` applies the same clamps;
  4 host unit tests (v1.39.1 adds the U+FFFD surrogate cut and stored edge cases). Kotlin callers: `DatasetsResults.fromSearch` / `toJson` / `fromJson` and
  `DatasetSummary.toJson` / `fromJson` / `metaToJson` / `metaFromJson` (`fromTree`, `metaOf` and
  `countVerified` stay in Kotlin). Deliberate difference: serde_json is strict on malformed JSON.
* `appcore/src/forms.rs` (v1.40.0, step 3d; `serde_json` 1.0.157 with `arbitrary_precision`):
  `DatasetsForm` (`query`, `dataset_id`, `selected`), `TrainingForm` (`optimizer`,
  `chunk_tokens`, `max_chunks`, `fixed_cycles`, `ckpt_every`, eight switches), `TrainingExtras`
  (`token_key`, `prompt`, `scope`, `domain`, `max_tokens`), `VocabularyForm` (`source_key`,
  `sample_index`), `ExperimentForm` (`exp_id`, `chunks`, `chunk_tokens`, `file_a`, `file_b`),
  each with `clamped`, `from_json`, `to_json` and flat JNI `*_fields` / `*_from_fields`;
  `training_config_json(form, flip_scale)` builds the engine config keys (`optimizer`,
  `flipScale` written as a JSON number, 1.0 → `1.0`, non-finite → 1.0, `recurrentEnabled`,
  `adaptiveDepth`, `fixedCycles`, `maxCycles` 4, `engramEnabled`, gated `engramNgramEnabled` /
  `engramAssocEnabled`, `mtpEnabled`, `aclEnabled`, `binaryKvCache`). Clamps and defaults of
  the v1.39.1 Kotlin objects (Datasets 200/200/512/200, Training offered values and
  `maxChunks` 0..1,000,000 with stored negative → 4, raw switch keys first and the v1.28.0
  keys as the fallback when the raw key is absent, extras key 1,024 / prompt 2,048 not trimmed /
  scope 0..5 / domain 0..1 / length 1..64 with stored below 1 → 8, Vocabulary key 1,024 /
  index 0..3 else 1, Experiment ids 1..13 mirroring `ExperimentDefs.DEFS`, chunks 1..256 with
  stored below 1 → 4, chunk tokens 8/16/24/32, file keys 1,024). Field readers follow org.json
  20240303 as the old code used it: `str_field` (JSON string only, trimmed and cut with
  `hf::trim_kotlin` / `hf::take_utf16`), `opt_int` (number text read like
  `BigDecimal.intValue()`: integer part truncated toward zero, low 32 bits, `16.9` → 16,
  `5000000000` → 705032704, `1e30` → 1073741824, `1e32` → 0; a string value follows
  org.json's string-to-number rule since v1.40.1: a plain integer string must be
  `-?(0|[1-9][0-9]*)`, a string with `.` or an exponent is a decimal (trailing dot and
  leading zeros allowed), and a decimal scale beyond an `i32` retries `Double`: a huge
  negative exponent → 0, a huge positive exponent → fallback), `opt_bool`
  (a boolean, or `"true"` / `"false"` ignoring case). `hf::parse_finite` keeps the rule of
  `hf.rs` / `hfmeta.rs` / `prefs.rs` that a number outside the finite `f64` range (`1e400`)
  makes the body invalid (they call it since v1.40.0). Deliberate differences: serde_json is
  strict on malformed JSON; an object with a duplicate key keeps the last value while org.json
  20240303 throws (the old code gave the defaults). 8 host unit tests. Kotlin callers:
  `DatasetsForm`, `TrainingForm`, `TrainingExtras`, `VocabularyForm`, `ExperimentForm`
  (`toJson` / `fromJson` / `configJson` call the core; `clamped` = `fromJson(toJson(f))`;
  data classes, constants, spinner helpers, `DatasetsForm.keepListed` and prefs glue stay).
* `appcore/src/download.rs` (v1.42.0, step 4b): `IDLE` = `"Idle."`, `BUSY` = `"A download is
  already running"`, `begin(files, target)` (`"Downloading N file(s) → target…"`),
  `progress(index, files, target, path, have, total)` (`"Downloading i/N → target: path\n"` +
  `fmt_bytes(have)` + `" / "` + `fmt_bytes(total)`), `failed(path, error)` (`"Failed path:
  error"`) and `finished(ok, files, target)` (`"Download finished: ok/N files verified →
  target."`); counts, Unicode and newlines pass through unchanged; 2 host unit tests. Kotlin
  caller: `DownloadText` (thin wrapper; `DatasetsScreen`). `Ui.fmtBytes` formats with `Locale.US`
  since v1.42.1, the same `.` decimal separator as `fmt_bytes`, so UI sizes and core sizes match
  on every locale. Since v1.49.18 both pick the unit from the rounded value, with the same
  whole-byte thresholds (switch at 1_048_525 B and 1_073_689_396 B: 1 MiB − 51 B reads `1.0 MB`,
  1 GiB − 52,428 B reads `1.00 GB`), so no size text reads `1024.0 KB` or `1024.0 MB`. The
  switch points are the named constants `BYTES_KB`, `BYTES_MB_SWITCH` and `BYTES_GB_SWITCH` in
  `fmt_bytes` and the same private constants in `fmtBytes` (v1.49.19). Since v1.49.34 `Ui.fmtUs(pattern, vararg args)`
  (`String.format(Locale.US, pattern, *args)`) is the one helper for the converted screen number text: `fmtBytes`, the
  `LineChartView` / `BarHistView` labels and the 44 screen call sites that used default-locale `String.format`
  (Dashboard 9, Training 15, Hardware 7, TrainingService 5, Checkpoints 2, Vocabulary 2, Settings 1, Ui.kt 3)
  call it, so every converted screen number matches `fmt_bytes`, the report and the prompt-format text on every phone
  language (before, an app with the locale de-DE showed `0,00e+00`, `0,0 s` and `0,000 tok/s` on the Dashboard
  next to the core's dot decimals; seen on the emulator). `FmtBytesTest.screenNumbersUseTheUsLocale` checks it
  under `Locale.GERMANY`. Since v1.49.39 `fmtUs` is the only direct `String.format` call in `app/src/main`: the 40 calls
  (`Auto.kt` 8, `PrototypeCard.kt` 11, `PrototypeFormat.kt` 10, `PrototypeHistoryText.kt` 10,
  `ExperimentReport.kt` 1) and the two hex `"%02x".format(it)` fingerprints (`StreamIdentity.kt`,
  `Update.kt`) call it; `FmtBytesTest.usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone`
  checks ASCII digits, grouping and hex under `ar-EG` and `hi-IN-u-nu-deva`. Since v1.49.40 `Fmt.kt`
  (plain Java types, no Android imports) holds both helpers: `fmtUs(pattern, vararg args)` (moved
  from `Ui.kt`) and `fmtStamp(pattern, ms)` = `SimpleDateFormat(pattern, Locale.US).format(Date(ms))`
  for the six generated names (`Auto.kt` `proto_` / `auto_….tokens`, `CheckpointsScreen.kt`,
  `DashboardScreen.kt` and `TrainingScreen.kt` `manual_` / `run_`); `DateFormat.format` no longer
  appears in `app/src/main`, and `FmtBytesTest.generatedNamesStayAsciiUnderNonAsciiDigitLocales`
  checks the ASCII name under `ar-EG`, `fa-IR` and `hi-IN-u-nu-deva`.
  Since v1.49.35 `ChartText.kt` gives the six chart views their `contentDescription` (`LineChartView` /
  `BarHistView` setters and `init`, `BarHistView.title` text only); the numbers come from `fmtUs`.
  Since v1.49.36 `BarHistView.onDraw` calls `ChartText.rowLabel` / `rowValue` (one row rule), a zero
  total reads `no data yet`, a non-finite series value reads `not a finite value`, the Training
  histogram headings are one literal each, and the Experiments chart title is `loss next-token per chunk`.
  Since v1.49.37 both views draw through `ChartText` rules too: `BarHistView.onDraw` draws `NO_DATA`
  when `hasBars` is false, `LineChartView.onDraw` draws `NOT_FINITE` when `allFinite` is false, and
  `LOSS_NEXT_TITLE` (`next-token loss per chunk`) is the title of the loss charts on Dashboard,
  Training and Experiments.
  Since v1.49.38 `lineState` is the one state rule (`EMPTY` / `NOT_FINITE` / `DATA`), the title is
  drawn in the corner in every state, and `total` / `hasBars(total)` are one rule for the
  histogram total.
* `appcore/src/configsplit.rs` (v1.43.0, audit fixes v1.43.1): `Pattern { path, config, split }`,
  `patterns_from_fields` (flat triples), `normalize` (non-empty, first position kept),
  `fixed_fields` (`[config count, configs…, split count, splits…]`), `is_data_name`, `label`,
  `tag`, `compile_glob` (tokens `Lit`, `One`, `Seg` = `[^/]*`, `Any` = `.*` without DOTALL, no
  regex crate), `glob_match` (dynamic programming over the token positions, `O(tokens ×
  characters)`, no recursion or backtracking) and `resolve(configs, splits, patterns, path) ->
  (config, split)` (the single entry point; the globs are compiled for the call): the card glob
  with the most literal characters wins (UTF-16 code units; a tie keeps the earlier pattern);
  globs `*`, `**` (no line terminator) and `?` (no `/`), other characters literal; then the
  split from a data-file name prefix or a split folder, and the config from a folder or the only
  config. A literal non-BMP glob character matches as one character (a deliberate difference:
  the old Kotlin `Regex.escape` per UTF-16 half never matched it). 4 host unit tests. Kotlin
  caller: `ConfigSplitIndex` (thin wrapper: `configSplitFixed` → `parseConfigSplitFixed`, flat
  pattern triples; `resolve`, `isDataName`, `label`, `tag` delegate; `Datasets.configSplitIndex`,
  `DatasetsScreen`).
* `appcore/src/restoreindex.rs` (v1.44.0, step 4d): `restore_index(keys: &[String],
  prev_key: Option<&str>, prev_pos: i64) -> usize`: an empty list gives 0; the first key equal
  to `prev_key` wins in list order (`None` never searches, `""` is a key); else `prev_pos`
  clamped to `0..=len-1`. 3 host unit tests. Kotlin caller: `restoreIndex(items, key,
  prevKey, prevPos)` (`RestoreIndex.kt`) maps the items to their keys through `key` and
  delegates to `CoreNative.restoreIndex` (fail-safe: 0 on failure or an out-of-range result;
  `TrainingScreen`, `VocabularyScreen`, `ExperimentsScreen`).
* `appcore/src/streamidentity.rs` (v1.45.0, step 4e; cleanup v1.45.1): `parse(text) -> Option<Identity>` and
  `to_json(&Identity) -> String` of the prototype checkpoint's `stream.json` sidecar
  (`Identity { name, bytes, sha256 }`, `tokens()` = `bytes / 4`, `fields` = `String[3]`). Rules:
  a JSON object with `version` 1 (`opt_int`), `name` (`opt_string`) non-empty and at most 200
  UTF-16 units, `bytes` (`opt_long`) at least 0, `tokens` (`opt_long`) equal to `bytes / 4`,
  `sha256` (`opt_string`) 64 lowercase hex digits; anything else is `None` (unknown stream).
  `to_json` writes the fields as given and uses `Identity::tokens()`. The org.json 20240303
  field rules live in `jsonfields.rs` (`opt_int`, `opt_long`, `opt_string`, since v1.45.1).
  Deliberate differences: strict serde JSON; a duplicate key keeps the last value; a JSON number
  used as `name` takes the core's number text; an object or array used as `name` takes sorted
  keys where org.json keeps insertion order. 4 host unit tests (the duplicate-key last-wins rule
  and the sorted object-name text are pinned). Kotlin caller: `StreamIdentity`
  (`StreamIdentity.kt`: data class, `short()`, `read`, `write` and `hash*` stay Kotlin; `parse`
  and `toJson` call `CoreNative.streamIdentityParse` / `streamIdentityJson`).
* `appcore/src/jsonfields.rs` (v1.45.1, cleanup step 4f): the shared org.json 20240303-compatible
  field readers `opt_int` (`optInt`), `opt_long` (`optLong`), `opt_bool` (`optBoolean`) and
  `opt_string` (`optString`), moved from `forms.rs` and `hf.rs` without behavior change;
  `decimal_low::<BITS>` (const generic, 32 or 64 bits) is the number core. 2 host unit tests.
  Used by `forms.rs`, `hf.rs`, `hfmeta.rs`, `streamidentity.rs`, `protohistory.rs`, `protoeval.rs`
  and `protoreport.rs`.
* `appcore/src/netupdate.rs` (v1.49.6, step 4g): `version_newer(remote, local)` (the `Updates.isNewer`
  rule: trim, one leading `v`, then one leading `V`, cut at the first `-`, then the first `+`,
  numeric dot parts as 32-bit numbers, a missing or non-numeric part counts as 0, equal is not
  newer) and `net_error(kind, message)` (`NET_ERROR_TEXT` = `network unavailable (no connection or
  timeout)` for kinds 1 unknown host, 2 socket error and 3 socket timeout, else the message).
  4 host unit tests. Used by `CoreNative.versionNewer` (`UpdateVersion.versionNewer`,
  `Updates.isNewer`) and `CoreNative.netError` (`NetError.text`). Since v1.49.7 `kotlin_space`
  trims the 28 characters of Kotlin `Char.isWhitespace` (NBSP included; U+0085, U+180E and U+FEFF
  kept) and `parse_part` parses dot parts like Kotlin `toIntOrNull()` (optional sign, decimal
  digits of the 36 BMP Unicode `Nd` blocks, Int range); 6 host unit tests.
* `appcore/src/protohistory.rs` (v1.49.8, step 4h): `entry_json(result_json, fallback_time)`
  (history entry of 17 fields since v1.49.25 — 13 in v1.49.8 — with the four probe fields kept via the org.json readers; a non-finite double returns None),
  `append_json(old_json, result_json, now)` (new entry first, then the first 31 old entries
  unchanged; `MAX = 32` since v1.49.26, 12 before), `seed_json(result_json)` (one entry only when `status` is `"ready"`,
  `time` = `optLong("finishedAt", optLong("time", 0))`). Since v1.49.41 `csv(history_json)` turns a history
  array into the CSV text of the Dashboard `Export history (CSV)` button: `CSV_HEADER` (17 columns),
  one row per object entry with the same org.json readers and defaults, empty cells for not-measured
  values, RFC 4180 quoting for text cells with `,`, `"`, CR or LF, non-object entries skipped, header
  only for no object entry or invalid text. Since v1.49.42 every cell is built from one `CSV_COLUMNS`
  table (`CsvKind` with reader and default; `csv_measured` / `csv_rate`; a test pins the columns to
  [CSV_HEADER] and the keys to the 17 fields of `entry_value`). Since v1.49.43 `import_csv` reads that
  CSV back (`csv_records`: RFC 4180 cells, BOM skipped, blank lines dropped; the header must equal the
  [CSV_COLUMNS] names; 17 fields per row; at most 32 rows; `Run N: …` error texts) and returns the
  history array JSON text. Since v1.49.44 every whole-number column starts at 0 (`import_int` has only
  an upper bound, negative gives `cannot be negative`) and one `import_cell` match of `CSV_COLUMNS`
  reads every cell kind. 12 host unit tests. Used by
  `CoreNative.historyEntry` (host tests and the append rule; the `PrototypeStore` wrapper was
  removed in v1.49.9), `CoreNative.historyAppend` (`PrototypeStore.appendHistory`) and
  `CoreNative.historySeed` (`PrototypeStore.loadHistory`). Since v1.49.41 `CoreNative.historyCsv`
  (`PrototypeReport.historyCsv` → `PrototypeHistoryText.csvText`) feeds the Dashboard `Export history (CSV)`
  dialog (`historyCsvDialog`); its `Save file…` button opens the system document picker (`createDoc`,
  `text/csv`, `PickAction.EXPORT_HISTORY_CSV`) and `DashboardScreen.onPick` writes the CSV text (v1.49.42).
  Since v1.49.43 `CoreNative.historyImportCsv` (`PrototypeHistoryText.importCsv`) reads a picked `.csv`
  file back (`pickOpenFile`, `PickAction.IMPORT_HISTORY_CSV`); `DashboardScreen.importHistory` reads at
  most 256 KiB UTF-8, asks in the `Import run history` dialog and writes the imported array through
  `PrototypeStore.replaceHistory` (the history stamp change rebuilds the card). Since v1.49.44 the read,
  the strict UTF-8 decode and the core call run on a worker thread, the dialog and the write on the UI
  thread; `PrototypeHistoryImport` holds the 256 KiB cap, the decode, the busy text and every text of the
  dialog and the toasts (`PrototypeHistoryImportTest`, 6 host tests; every import text since v1.49.45); the busy state is checked again in
  `showImportConfirm` and on `Replace` / `Import`; the empty block reads `RUN HISTORY — no runs stored
  yet` with a hint. Since v1.50.0 the dialog adds the neutral `Merge` button when runs are stored:
  `DashboardScreen.mergeImported` reads the stored history again, merges it with the imported array in
  the core (`protohistory::merge_json` via `CoreNative.historyMerge` → `PrototypeHistoryText.merge`:
  stored entries kept, an imported entry equal to a kept entry skipped, newest first by `time`, equal
  times keep the stored entry first, at most 32 entries) and writes the merged array through
  `PrototypeStore.replaceHistory`; texts `mergeButton()` / `mergedToast(added, total)` in
  `PrototypeHistoryImport` (7 host tests; since v1.50.1 an imported entry matches a kept entry by its
  canonical 17 fields, the dialog ends `A run that is already stored is skipped.` and a failed merge call
  toasts `Could not merge the run history`).
  `jsonfields.rs` gains `opt_double` = org.json `optDouble` (2 new tests; hex float strings are
  the documented difference).
* `appcore/src/protoeval.rs` (v1.49.10, step 4i; audit follow-up v1.49.11): `normalize_mask(mask)` (2..256,000 else 0),
  `vocab_mask(vocab_size, min_vocab)` (above min and below 256,000 else 0), `vocab_label(mask)`
  ("256,000" for a normalized mask of 0, else Java `%,d` grouping), `ids_from_label(label)` (commas
  and spaces removed, Kotlin `String.trim()` set, digits of the 36 BMP `Nd` blocks like
  `Char.isDigit()`, `Int` range, then the mask rule; an astral digit is not a digit),
  `loss_mask(result_json)` (`optInt("vocabLossMask", 0)` then the mask rule), `eval_mask(eval_json)`
  (`optBoolean("ok", false)` then `optInt("vocabMaskHi", 0)`), and `reference()` with the
  accessors `eval_reference_value(result_json)` (`f64`) and `eval_reference_label(result_json)`
  (`String`) (a valid label → ln ids + label text; else a stored `evalUniformNll` within 5e-4 of
  ln 256,000 → full head; else a positive stored NLL alone → value without ln suffix; else full
  head), and `arm_mask_note(result_json)` (v1.49.12: "" without `vocabMaskHi`, " · loss masked to
  N ids" through `vocab_label`, or " · NOT masked (all 256,000 ids: <maskError>)"; reads the arm
  object once). 5 host unit tests (4 before v1.49.12). Used by
  `CoreNative.evalNormalizeMask` / `evalVocabMask` / `evalVocabLabel` / `evalIdsFromLabel` /
  `evalLossMask` / `evalMask` / `evalReference` / `evalArmMaskNote` (`PrototypeFormat.normalizeMask` /
  `lossMask` / `vocabMask` / `evalMask` / `vocabLabel` / `idsFromLabel`, `unseenSummary` and
  `armMaskNote`). Reuses the org.json readers of `jsonfields.rs`, `hf::trim_kotlin`, `netupdate::nd_digit`
  and `protoformat::group_int` (moved from this module in v1.49.12; both `pub(crate)`).
* `appcore/src/protoformat.rs` (v1.49.12, step 4j, 498 lines; `group_long` since v1.49.13): the rate, budget and label rules of
  the automatic prototype. Constants `SCALE_MIN` (0.0625), `SCALE_MAX` (16), `CUSTOM_CHUNKS_MIN` (1),
  `CUSTOM_CHUNKS_MAX` (4,096), `RATE_CHOICES` (1.0, 0.5, 0.25, 0.125, 2.0, 4.0), `AUTO_BUDGETS`
  (Quick 32 / Standard 128 / Long 512 chunks; rate 1.0, 0.5, 0.5) and `BUDGET_PREF_KEYS` (`quick`,
  `standard`, `long`, `custom`). `group_int(n)` and `group_long(n)` (Java `%,d` grouping for an
  `Int` / a `Long`; shared with `protoeval.rs`, `protostream.rs` and `protoreport.rs`),
  `normalize_scale(scale)` (non-finite or <= 0 → 1.0, else clamped: the engine rule),
  `rate_label(scale)` (BigDecimal-style plain text of the normalized scale: 0.5 → "0.5", 2.0 → "2"),
  `rate_note(scale)` (" · learning rate ×<rate>" for a scale other than 1.0, else ""),
  `rate_choice_label(scale)` ("1.0× (default)" or "<rate>×"), `rate_arm_label(scale)` ("×1.0
  (default)" or "×<rate>"), `rate_choice_index(scale)` (nearest offer after `normalize_scale`, a tie
  keeps the earlier offer, out-of-range values clamp), `budget_name(chunks)` ("Quick", "Standard",
  "Long", else ""), `budget_learn_scale(budget_chunks)` (rate of the largest budget with at most
  that many chunks, else the first budget rate: 1.0 below 128 chunks, 0.5 from 128 up),
  `budget_label(name, chunks, chunk_tokens)` ("<name>: <chunks> chunks × <chunkTokens> tokens
  (<total> tokens)"), `clamp_custom_chunks(chunks)` (1..4,096), `custom_label(chunks, chunk_tokens)`
  ("Custom: N chunks × K tokens (X tokens)" plus the rate note of `budget_learn_scale`),
  `train_more_label(chunks)` ("Train more (continue, N chunks)" with clamped grouped count),
  `budget_pref_key(index)` (clamped to the four keys), `budget_pref_index(key)` (-1 for an unknown
  key), `custom_chunks_from_typed(typed, last_valid)` (Kotlin `trim()`, `toLongOrNull()` sign and
  Unicode-digit rules, `Long` range, then the clamp) and `fmt_eta(sec)` ("m:ss" below one hour, else
  "h:mm:ss", for non-negative seconds). 5 host unit tests. Used by `CoreNative.nativeProto*`
  (`PrototypeFormat` wrappers). `f3`, `pct` and `floats` stay Kotlin by decision.
* `appcore/src/protostream.rs` (v1.49.13, step 4k, 381 lines): the stream-choice rules and
  refusal texts of the automatic prototype. `min_stream_tokens(chunks, chunk_tokens)` =
  `(chunks − 1) × chunk_tokens + 2` in 64-bit math (any `i32` pair is safe; 1 chunk or less gives
  2); `pick_stream(tokens, need)` (first stream with at least `need` tokens, -1 when none fits or
  the list is empty; kept as a tested helper without a production caller, because the fresh-run
  choice calls `pick_readable_stream`); `pick_readable_stream(tokens, readable, need)` (first
  readable stream that fits, -1 on no fit or a length mismatch); `is_checkpoint_stream(cand_sha,
  cand_name, saved_sha, saved_name)` (the recorded SHA-256 wins, else the recorded name, else
  false);
  `saved_stream_index(names, shas, saved_sha, saved_name)` (the recorded stream, else an
  unreadable candidate with the recorded name, -1 on no match or a length mismatch);
  `skipped_unreadable(tokens, readable, need, chosen)` (indices before `chosen`, all when
  negative, of unreadable candidates that would fit); `skipped_unreadable_note(names)`
  (`" · skipped unreadable: a, b"`, "" when none); `offset_error(checkpoint, processed_tokens,
  stream_tokens, stream_name)` (text when the processed count is at or past the stream end, ""
  when usable or the length is unknown); `short_stream_error(stream_name, start_token,
  stream_tokens, budget_chunks, chunk_tokens)` (remaining tokens below `min_stream_tokens`,
  clamped at 0, wrapping subtraction, "" when it fits or an input is unknown);
  `stream_mismatch_error(checkpoint, saved_stream, saved_sha, stream_name, stream_sha)`
  (fingerprints are the first 12 chars, "" when equal or unknown); `unreadable_stream_error(stream_name)`
  (Kotlin `trim`, blank name gives "The selected token stream"); `continue_hint(load_name,
  processed_tokens, chosen, stream_recorded)` (chosen or latest valid checkpoint, known / zero /
  negative / unknown count, the different-stream clause only when a stream is recorded). 5 host
  unit tests. Used by `CoreNative.nativeProto*` (`PrototypeFormat` wrappers); counts grouped with
  `protoformat::group_long`; fingerprint cut with `hf::take_utf16`.
* `appcore/src/protoreport.rs` (v1.49.14, step 4l, 445 lines): the pure text helpers of
  `PrototypeCard` and `PrototypeReport` that need no float formatting or dates. `boundary_hit(step)` ("ACL boundary
  hit after N tokens" / "ACL boundary hit: none"); `start_line(text)` (fresh weights or
  continued checkpoint with the resumed count grouped by `protoformat::group_long`; "" for
  older results); `sample_summary(text)` (counts `inMask` and `readable > 0` candidates, "" when
  a candidate lacks `inMask` or the list is empty); `long_sample_meta(text)` /
  `long_sample_meta_map` (meta line of the longer sample) and `long_sample_block(text)` (the
  `LONG SAMPLE (ACL boundary stop off, up to N tokens)` block, `longSampleMax` default 64,
  newlines written as a backslash and `n`); `manual_line(text)` (old saved checks print without
  the boundary-stop fields); `spec_summary(text)` (`%-16s %,12d / %,12d  ok|MISMATCH` rows with
  the name padded to 16 UTF-16 code units and the counts padded to 12 characters, plus the
  `vocab … · hidden … · heads …×…` shape line); `check_rows(text)` (`CheckRow { name, ok,
  detail }`). Field readers follow org.json 20240303 (`jsonfields.rs`); non-object array
  elements are skipped; an invalid input text counts as an empty object. One deliberate
  difference: `spec_summary` skips a non-object `components` element (the old Kotlin
  `getJSONObject(i)` threw). 6 host unit tests. Used by `CoreNative.nativeProtoReport*`
  (`PrototypeCard` and `PrototypeReport` wrappers).
* `appcore/src/bridge.rs`: JNI exports for `com.iqmax.ima.CoreNative` (105 functions since v1.49.41
  (`nativeHistoryCsv`); 104 functions since v1.49.14: 8 `nativeProtoReport*` functions for `protoreport.rs` (`nativeProtoReportBoundaryHit`,
  `nativeProtoReportStartLine`, `nativeProtoReportSampleSummary`, `nativeProtoReportLongSampleMeta`,
  `nativeProtoReportLongSampleBlock`, `nativeProtoReportManualLine`, `nativeProtoReportSpecSummary`
  and `nativeProtoReportCheckRows`, which returns flat name, "1" / "0", detail triples through
  `str_array`); 96 since
  v1.49.13: 12 `nativeProto*` functions for `protostream.rs` (`nativeProtoMinStreamTokens`,
  `nativeProtoPickStream`, `nativeProtoPickReadableStream`, `nativeProtoSavedStreamIndex`,
  `nativeProtoSkippedUnreadable` (returns an `int[]`), `nativeProtoSkippedUnreadableNote`,
  `nativeProtoIsCheckpointStream`, `nativeProtoOffsetError`, `nativeProtoShortStreamError`,
  `nativeProtoStreamMismatchError`, `nativeProtoUnreadableStreamError`,
  `nativeProtoContinueHint`) and new `long[]` / `boolean[]` / `int[]` helpers; 84 since
  v1.49.12: 16 `nativeProto*` functions for `protoformat.rs` (`nativeProtoRateScale`,
  `nativeProtoRateLabel`, `nativeProtoRateNote`, `nativeProtoRateChoiceLabel`,
  `nativeProtoRateArmLabel`, `nativeProtoRateChoiceIndex`, `nativeProtoBudgetName`,
  `nativeProtoBudgetScale`, `nativeProtoBudgetLabel`, `nativeProtoCustomLabel`,
  `nativeProtoClampCustomChunks`, `nativeProtoTrainMoreLabel`, `nativeProtoBudgetPrefKey`,
  `nativeProtoBudgetPrefIndex`, `nativeProtoCustomChunksFromTyped`, `nativeProtoFmtEta`) and
  `nativeEvalArmMaskNote(armJson)`; 67 since
  v1.49.11: `nativeEvalReferenceValue(resultJson)` returns the uniform reference as a JNI
  `double` and `nativeEvalReferenceLabel(resultJson)` its ln label (null on a failed allocation);
  66 since v1.49.10: `nativeEvalNormalizeMask(mask)`, `nativeEvalVocabMask(vocabSize, minVocab)`,
  `nativeEvalVocabLabel(mask)`, `nativeEvalIdsFromLabel(label)`, `nativeEvalLossMask(resultJson)`
  and `nativeEvalMask(evalJson)` return numbers or text; 59 since
  v1.49.8: `nativeHistoryEntry(resultJson, fallbackTime)`, `nativeHistoryAppend(oldJson, resultJson, now)`
  and `nativeHistorySeed(resultJson)` return the entry, the new array or the seed array (null on a
  refused entry); 56 since
  v1.49.6: `nativeVersionNewer(remote, local)` returns a boolean and `nativeNetError(kind, message)`
  returns the error text; 54 since
  v1.45.0: `nativeStreamIdentityParse(text)` returns `String[3]` = name, bytes decimal text,
  sha256 (null when the text is not a valid version-1 identity) and
  `nativeStreamIdentityJson(name, bytes, sha256)` returns the sidecar JSON text (unchanged in
  v1.45.1); 52 since
  v1.44.0: `nativeRestoreIndex(keys, prevKey, prevPos)` returns the index to select, a null
  `prevKey` skips the key search; 51 since v1.43.0: `nativeConfigSplitFixed` (normalized lists as flat fields), `nativeConfigSplitResolve`
  (`String[2]` = config, split), `nativeConfigSplitLabel`, `nativeConfigSplitTag` and
  `nativeConfigSplitIsDataName`; 46 since v1.42.0: `nativeDownloadBegin`, `nativeDownloadProgress`, `nativeDownloadFailed`,
  `nativeDownloadFinished` (texts) and `nativeDownloadFixed` (`String[2]` = idle, busy); 41 since
  v1.40.0: `nativeDatasetsFormFromJson`, `nativeDatasetsFormJson`,
  `nativeTrainingFormFromJson`, `nativeTrainingFormJson`, `nativeTrainingConfigJson`,
  `nativeTrainingExtrasFromJson`, `nativeTrainingExtrasJson`, `nativeVocabularyFormFromJson`,
  `nativeVocabularyFormJson`, `nativeExperimentFormFromJson`, `nativeExperimentFormJson` with
  flat `String[]` fields, switches as `1`/`0`; 30 since
  v1.39.0: `nativeResultsFromJson`, `nativeResultsFromSearch`, `nativeResultsJson`,
  `nativeSummaryFromJson`, `nativeSummaryJson`, `nativeMetaSavedFromJson`, `nativeMetaSavedJson`
  with flat `String[]` rows; 23 since
  v1.38.0: `nativeSearchRows` (a flat `String[]`, 3 strings per row from `search_row_fields`)
  and `nativeMetaJson` (metadata JSON text; replaced in v1.41.0 by `nativeMetaFields`, flat fields); 21 since
  v1.37.0 (flat since v1.37.1): `nativeParseTree` (a flat `String[]`, 4 strings per row from
  `tree_row_fields`) and `nativeFirstFile`;
  since v1.36.0 `nativeSha256File`, `nativeSha256Fd`, `nativeVerifyManifest`; hash results cross
  as `String[3]` = hex, bytes, error, the manifest check as one `String` with empty = valid); a
  `Check` crosses as `String[5]` (title, chip, detail, percent decimal text, level ordinal
  text), simple values as primitives, booleans as `jboolean`. `nativeWithResult` takes the
  base `level` as well, so a VALID result returns the row unchanged (v1.35.1).
* `appcore/examples/bench.rs`: host benchmark of the pure functions (no JNI) and of the
  step 2 workloads (64 MiB SHA-256, one `verify_manifest`) and the step 3a tree bench
  (`IMA_TREE_BENCH`) and the step 3b workloads (`IMA_META_BENCH`: search rows and metadata) and the step 3c saved
  results (`IMA_SAVED_BENCH`) and the step 3d saved screen forms (`IMA_FORMS_BENCH=1`);
  `tools/HashBench.java`, `tools/TreeBench.java`, `tools/MetaBench.java`, `tools/SavedBench.java`
  and `tools/FormsBench.java` are the Java baselines, `tools/CoreBench.java` the JNI harness
  (`-Dima.tree=`, `-Dima.meta=`, `-Dima.saved=`, `-Dima.forms=1`).
* Kotlin: `CoreNative.kt` (one object, `System.loadLibrary("ima_core")`, fallback to
  `ima.core.dir` + `System.mapLibraryName("ima_core")` for host JVM tests) and the
  `SystemChecks.kt` wrapper. `withResult` maps `HfAuth.Status` to the number explicitly and
  passes the base level ordinal; the wrapper parses percent and level fail-safe (bad values →
  0 / INFO). Only the two GPU labels (`VULKAN_TITLE`, `OPENCL_TITLE`) stay in Kotlin for the
  pre-probe rows. Since v1.36.0 `CoreNative.kt` also carries `FileHash`, fail-safe `fileHash`,
  `sha256File`, `sha256Fd` and `verifyManifest`; since v1.37.0 `TreeFile`, fail-safe `parseTree`
  and `firstFile`; since v1.38.0 `SearchRow`, fail-safe `searchRows` and the metadata reader (`metaFields` returning `List<String>` since v1.41.0, when the typed `Datasets.Meta` was added; `metaJson` until v1.40.1); since v1.39.0 fail-safe
  `resultsFromJson`, `resultsFromSearch`, `resultsJson`, `summaryFromJson`, `summaryJson`,
  `metaSavedFromJson` and `metaSavedJson`; since v1.40.0 the fail-safe `datasetsFormFromJson` /
  `datasetsFormJson`, `trainingFormFromJson` / `trainingFormJson` / `trainingConfigJson`,
  `trainingExtrasFromJson` / `trainingExtrasJson`, `vocabularyFormFromJson` /
  `vocabularyFormJson`, `experimentFormFromJson` / `experimentFormJson`; since v1.42.0 the
  fail-safe download status line wrappers `downloadBegin`, `downloadProgress`, `downloadFailed`,
  `downloadFinished` and `downloadFixed` (`DownloadText` wraps them). Since v1.43.0 the fail-safe
  config/split resolution wrappers `configSplitFixed`, `configSplitResolve`, `configSplitLabel`,
  `configSplitTag` and `configSplitIsDataName` (`ConfigSplitIndex` wraps them).
* Host tests: Gradle task `buildCoreHost` (`cargo build --release --locked --lib` in
  `appcore/`; `--locked` since v1.35.1, no `--offline`, so a fresh clone can fetch the crates
  once and `Cargo.lock` stays exact) runs before `testDebugUnitTest` and sets `ima.core.dir` to
  `appcore/target/release`; on JDK 24+ the test JVM (the Gradle JVM: no Java toolchain is
  configured) gets `--enable-native-access=ALL-UNNAMED`. `SystemChecksTest` (6 tests; v1.35.1
  adds level assertions to `tokenRowAndResult`) is the parity test of the Rust code; since
  v1.36.0 `CoreHashTest` (3 tests: known SHA-256 values, error results, a generated checkpoint
  manifest verified and fault messages; v1.36.1 adds cap and UTF-16 assertions) calls `sha256File` and `verifyManifest` through
  `CoreNative`; since v1.37.0 `CoreHfTest` (3 tests: parity with the replaced tree loop and the
  old-Kotlin `firstFile` oracle, flat 4-field row layout, non-breaking-space trim and the
  512-unit cut) calls `parseTree` and `firstFile`; since v1.38.0 `CoreMetaTest` (5 tests since v1.41.1, incl. the `metaFromFields` fail-safe lists
  since v1.41.0: search rows and typed metadata against the replaced Kotlin oracles, parse
  errors, the typed metadata read by `configSplitIndex`, the flat JNI field layout) calls
  `searchRows` and `metaFields`; since v1.39.0
  `CoreSavedTest` (3 tests: saved results from search bodies and stored JSON, summary and
  metadata JSON against the replaced Kotlin oracles, invalid bodies and stored values) calls
  the saved-JSON functions; since v1.40.0 `CoreFormsTest` (8 tests since v1.40.1: the five
  saved screen forms, the engine config JSON and clamps against the v1.39.1 org.json code
  with its clamp bodies inlined, every Kotlin choice list and default pinned through the
  core, numeric-string rules, duplicate-key difference, `null` input) calls the form
  functions; `StreamIdentityTest.hashFile*` runs
  the Rust file hash, and since v1.45.0 `StreamIdentityTest` (7 tests: the 6 v1.19.0 tests
  unchanged, odd field types and UTF-16 name bounds) calls `streamIdentityParse` /
  `streamIdentityJson`; since v1.42.0 `DownloadTextTest` (4 tests since v1.42.1: the batch status lines against
  the v1.33.0 texts, byte units against `fmtBytes`, flat fixed list, unit sizes under
  `Locale.GERMANY`) calls the download functions; since v1.43.0 `ConfigSplitIndexTest` (12 tests:
  the 9 v1.11.0 resolver tests unchanged, normalized lists and fail-safe field parsing, tie/glob
  edge rules, data-name edges) calls the config/split functions; since v1.44.0 `RestoreIndexTest`
  (7 tests: the 4 v1.29.1 tests unchanged, duplicate/empty keys, extreme positions, exact
  Unicode/case/digit keys) calls `restoreIndex`. 163 JVM tests in 23 classes (since v1.41.0 `CoreMetaTest` compares the
  typed `Datasets.Meta` with the org.json oracle and pins the flat JNI layout; since v1.40.0 `CoreFormsTest` compares the
  five saved forms with the v1.39.1 org.json code; v1.40.1 inlines the old clamp bodies in
  the oracle and pins the Kotlin lists; `CoreSavedTest` compares the saved rows with
  the v1.38.1 composed path `searchRowsOf` → `fromSearch`). The JNI benchmark harness is `tools/CoreBench.java`; `tools/HashBench.java`,
  `tools/TreeBench.java`, `tools/MetaBench.java`, `tools/SavedBench.java` and `tools/FormsBench.java` are the Java baselines of steps 2, 3a, 3b, 3c and 3d.
* Android libraries: prebuilt `libima_core.so` for `arm64-v8a` (829,880 B) and `x86_64`
  (929,016 B) since v1.50.1 (`ima_core` 0.25.1; 828,648 / 927,272 B in v1.50.0; 802,576 / 903,784 B in v1.49.44–v1.49.45; 799,792 / 900,992 B in v1.49.43; 788,920 / 887,560 B in v1.49.42; 791,528 / 891,816 B in v1.49.41; 782,712 / 879,656 B in v1.49.25–v1.49.40; 780,224 / 878,408 B in v1.49.19–v1.49.24), NDK 28.2.13676358, Android 29, 107 JNI exports.
  Dependencies `jni` 0.21, `sha2` 0.10.9 and
  `serde_json` 1.0.157 (with serde 1.0.230; feature `arbitrary_precision` since v1.40.0 for the
  exact form decimals); the
  aarch64 build enables the crate's SHA-2 extension backend (runtime detected, software
  fallback, built with NDK clang/llvm-ar), x86_64 uses the built-in SHA-NI backend. The engine
  and tokenizer libraries and their JNI interfaces are unchanged.

### Tokenizer (Tokenizer.kt)

`Tokenizer` loads `filesDir/vocab/ima_256k.imavocab` via `TokNative.nativeLoad` and exposes
`encode`, `decode`, `info`. `tokenizeStream` / `tokenizeStreamTo` write int32 LE token ids: `<bos>`
(1) first, `<eos>` (2) every 512 emitted ids, `<eos>` at the end, optional `<|code|>` (7) and
`<|/code|>` (8) for code-domain streams. Input is processed in 256 KiB chunks, split at whitespace
so a word is not split across chunks. Since v1.49.15 both take the vocabulary file path and open
their own native vocabulary handle for the job (`TokNative.nativeLoad`, freed in `finally`), not
the shared `Tokenizer.handle`, and a `cancelled: () -> Boolean` callback asked before each 256 KiB
read and before the final piece (cancel → error `cancelled`, `.tmp` removed, output untouched).
`encodeFileParallel(ctx, input, outFile, codeDomain, onProgress, cancelled)` is the parallel path
for internal files: it calls `TokNative.nativeEncodeFileCancellable` with
`min(4, availableProcessors)` threads and `eosEvery = 512`; the Rust encoder writes the same stream
layout and calls `EncodeProgressCancel.onProgress(read, written)` on the calling thread after each
encoded piece (pieces are returned in batches of up to the thread count); `false` stops the encode
(`{ok:false, error:"cancelled"}`, `.tmp` removed). It returns `{ok, bytes, tokens, ms, threads,
file}` and removes the `.tmp` file on failure. SAF documents cannot be passed as paths, so those
streams use `tokenizeStreamTo`. `TokenizeJob` (`TokenizeJob.kt`, typed `Phase` since v1.49.17, one `State` snapshot since
v1.49.18, `isRunning(state)` rule since v1.49.21; v1.49.15) holds the state of the single Training-tab tokenization job outside the
screen: one immutable `data class State(phase, label, bytes, tokens, total, cancelRequested, note)` in a
private-set `@Volatile var state` that the `@Synchronized` mutators (`begin`, `progress`,
`requestCancel`, `end`) replace as a whole (`begin(label, total)` also stores the source size in
`total` since v1.49.20); `isRunning(s)` is the one rule for the `RUNNING` phase since v1.49.21
(`active` is `isRunning()`); `cancelRequested` reads one snapshot, `progress` and
`requestCancel` do nothing unless `isRunning(s)`, `end(Phase.IDLE)` resets
to the empty snapshot, `doneNote(tokens, outName, via)` builds the DONE note and the toast text,
and `statusLine(s: State = state)` formats a given snapshot (v1.49.19), so a tab switch or
activity recreation keeps the job state, the job line and the Cancel button;
`TrainingScreen.tokenizeRaw()` shows `Cancel tokenization` only while a job runs, disables the
`Tokenize raw file…` button while a job runs (v1.49.20; both from `TokenizeJob.isRunning(job)`
since v1.49.21) and refuses a second job (`Tokenization is already running`). Since v1.49.16 the job's progress, result and error text is the Token stream card's
own `tokenJobText` label below the Cancel button, written only by `refresh()` from
`TokenizeJob.statusLine()` (formatted from one `state` snapshot; since v1.49.19 `refresh()` takes
`TokenizeJob.state` once and uses it for the Cancel button and for `statusLine(job)`): the
private `runningLine()` while a job runs (`Tokenizing <file>:
<read> / <size> → <tokens> text tokens` when the source size is known since v1.49.20, else
`<read>`; plus ` · cancelling…`), then `Tokenized <file>: <note>`,
`Tokenization cancelled: <file> (<read> read, <tokens> text tokens)` or `Tokenization failed:
<file>: <error>` (the counts are text tokens; the stream adds the markers); the line stays after
the job ends until the next job starts or the app process restarts. The Run control card's
`stateText` is the training state only. `AutoPrototype` passes the run's `cancelRequested` flag as
`cancelled` in its tokenize step, so Stop ends a run in that step as `stopped` with the note
`Stopped by user at step: tokenize`.

Held-out probe (v1.49.24): before the training step `AutoPrototype.run()` sets the run's
engine config (`autoConfig(vocabMaskHi, flipScale)`, the same JSON `train()` sends) so the
evaluator's mask is the training vocabulary mask, then scores the probe window
`probeStart = streamOffset + budget × CHUNK_TOKENS` with `evaluateUnseen(tk, probeStart)`
(`Engine.evaluateFile`/`evaluateUri` → `Native.evaluateFile`: a forward pass over
`EVAL_CHUNKS × CHUNK_TOKENS` = 128 tokens, no weight change). After the run the same window
is scored again on the trained session: the unseen evaluation result is reused when its
`startToken` equals `probeStart` (no chunk ended early at EOS), else a second forward pass
runs. The result stores `probeStartToken`, `probeTokens`, `probeBeforeNll`, `probeAfterNll`,
or `probeError`; `PrototypeFormat.probeLine()` turns them into the `probe:` line appended
after the `unseen:` line by `PrototypeCard.readyDetail()` (card and report). The running
card shows the step name `probe` while the before score runs.

Probe in the history entry and the comparison line (v1.49.25): every history entry now keeps
the four probe fields (`entry_json` in `appcore/src/protohistory.rs`, 17 fields, `ima_core`
0.22.0); `PrototypeHistoryText.formatHistory()` appends `PrototypeFormat.probeHistoryNote(h)`
(` · probe <before>→<after>`) after the loss-range note and before the repeat marker, and
`PrototypeHistoryText.previousLine()` adds `probe gain ±0.000` (this run's gain minus the previous
run's, `PrototypeFormat.probeGain`) inside the same-loss-range branch when both gains are
finite. `PrototypeFormat.probe(r)` is the one validity rule (`Probe`: no `probeError`, both
NLLs ≥ 0, `probeStartToken` ≥ 0, `probeTokens` > 0), shared by `probeLine`, `probeHistoryNote`
and `probeGain`. In `AutoPrototype.run()` the probe start comes from `probeWindowStart(streamOffset,
maxChunks, CHUNK_TOKENS)`, the `Engine.setConfig` result is checked (a rejected config records
`probeError = "the engine did not accept the run config"` and no probe numbers), the before,
unseen and after evaluations all call `scoreWindow(tk, start, emptyText)` (`ok`, `tokens`,
`startToken`, `nll` or `error`), `probeReuseWindow(ev, probeStart)` decides the reuse of the
unseen evaluation, and `prevSummary` carries the four probe fields of the older result into
`previous`. `sameResult` does not compare probe fields.

Repeat marker (v1.49.23): `PrototypeHistoryText.repeatOfNewest(arr)` and `sameResult(a, b)`
(`PrototypeHistoryText.kt`, host-tested in `PrototypeTextTest`) compare the newest history entry
with the older ones: equal `budgetChunks`, `startWeights`, `resumedFrom`, `resumedTokens`,
`trainedTokens` (> 0), `vocabLossMask`, and exact equality of `loss`, `lossNext`, `top1Acc`
and `evalNll`, each present on both sides (`time`, `tokensPerSec` and `checkpoint` differ
between runs and are left out). `formatHistory(arr, max)` appends ` · same numbers as #N` to
the newest row only when the first matching older index lies inside `1 until minOf(len, max)`.
The marker is plain text in the existing history rows (card and report); the stored history
JSON keeps its fields and no extra marker key (13 in v1.49.23; 17 since v1.49.25 with the four probe fields). `TrainingScreen.deleteStream()` now calls
`saveExtras()` after `refreshTokens(next)`: `refreshTokens()` swaps the adapter with
`loadingExtras = true`, so its `select()` does not save; the explicit save persists the
post-delete selection for the next tab switch or restart, and the dialog body lives in
`showDeleteDialog(key, f)`.

Delete stream (v1.49.22): `TokenStreams` (`TokenStreams.kt`) holds the rules of the Token stream
card's `Delete stream…` button and is host-tested (`TokenStreamsTest`):
`disabledReason(tokenizing, training, hasStream)` (a tokenization job first, then a training
run, then no stream), `notDeletableReason(internal)`, `nextKeyAfterDelete(keys, removedPos)`
(the next older stream, else the newer one, null when none remains), `deleteMessage(name,
sizeText)` and `deletedNote(name)`. `TrainingScreen.confirmDeleteStream()` shows the `Delete
token stream` dialog (`Delete` / `Cancel`) or the rules' toast; `deleteStream(key, f)` deletes
the internal `File` (never a microSD/SAF document) and calls `refreshTokens(next)` with the next
key, so the spinner moves to the next stream or to `(no tokenized files yet)`, and calls
`saveExtras()` so a tab switch or restart keeps that selection (v1.49.23); a failed delete
shows `Delete failed: <name>` and refreshes the list. `refresh()` sets `deleteTokBtn.isEnabled`
from the same rule with the tick's one `TokenizeJob.isRunning(job)` snapshot. A continued
automatic run whose checkpoint recorded the deleted stream is refused by the stream identity
check (`AutoPrototype.findTokenStream` finds no match, the fresh choice picks another stream,
and `PrototypeFormat.streamMismatchError` names both).

### Training tab saved inputs (TrainingForm.kt, TrainingExtras.kt)

Since v1.28.0 the rest of the Configuration form is restored in `TrainingScreen.build()` from
`TrainingForm.load(act)` and saved on every change (and before a run) in prefs key
`train_form_json`; the spinner is not part of that form. Since v1.28.1 the form fields are domain
values, `TrainingForm.configJson(form, flipScale)` is the one builder of the engine config for
`Apply config` and `Start training`, `Reset defaults` shows and saves the defaults, and the
max-chunks field saves only a valid number.

Since v1.30.0 the rest of the Training-tab inputs are saved by `TrainingExtras` in prefs key
`train_extras_json`: the token stream key (file path or SAF URI; `restoreIndex` selects it, else
the previous position clamped — the first file after a rebuild), the generation prompt (up to
2048 characters), the scope spinner (0..5), the domain spinner (0..1) and the generation length
(1..64; the field keeps the last valid number while it is empty and shows the clamped count on
`Generate`, which saves the clamped inputs again). `TrainingScreen` restores them in `build()`
under a `loadingExtras` guard and saves on every change; `refreshTokens()` does not save while it
rebuilds the spinner. Stored invalid values fall back to the defaults (no key, "The quick brown
fox", Auto, General, 8); a stored length over 64 clamps to 64, below 1 falls back to 8.

Since v1.30.1 `refreshTokens(preferKey)` takes the key of the new stream (the path or URI that
`tokenizeRaw` just wrote, not the file name); `TrainingExtras.SCOPE_LABELS` and `DOMAIN_LABELS`
are the one owner of the spinner labels (`SCOPE_COUNT` / `DOMAIN_COUNT` follow their sizes);
`Generate` writes the clamped prompt and length back to both fields. The token-stream picker saves
only outside the `loadingExtras` guard; `refreshTokens()` selects the saved or new key with
`select(idx)` and sets `selectedTokenKey` right after the adapter swap, so later callbacks report
the saved position (a position guard added in v1.30.1 was a no-op and is removed in v1.30.2).
Since v1.30.2 `onPick` for an imported `.tokens` file passes the imported file's path to
`refreshTokens`, so the imported stream becomes the selected one.

### Vocabulary tab saved inputs (VocabularyForm.kt)

Since v1.30.0 `VocabularyForm` saves the Vocabulary-tab inputs in prefs key `vocab_form_json`:
the raw source key (file path or SAF URI) and the sample-budget spinner position (`SAMPLE_MB` =
8/32/64/128 MB, default 32 MB, the one owner of the choices). `VocabularyScreen` restores them in
`build()` under a `loadingForm` guard and saves on every change; `refreshSources()` selects the
listed source with the saved key, else the previous position clamped (`restoreIndex`). The source
picker saves only outside the `loadingForm` guard; `refreshSources()` selects the saved key with
`select(idx)` right after the adapter swap (v1.30.1 added a position guard here; it was a no-op
and is removed in v1.30.2).

### Experiments (ExperimentDefs.kt, Experiments.kt, ExperimentForm.kt, ExperimentReport.kt)

`ExperimentDefs.DEFS` (in `ExperimentDefs.kt`, no Android classes, host-tested since v1.29.0) defines the
13 controlled experiments, the default arm config, the chunk-token choices (8/16/24/32, default
16) and the description text (`describe`). `Experiments.run` creates a fresh
`Native.create()` session for each arm (same deterministic initial weights), applies the arm
configuration, trains on the selected token stream and appends the result to
`filesDir/experiments/results.json`. Experiment 7 is recorded as `not-run` because it needs an
external floating-point reference. Since v1.24.0 an arm with `maskToStream` (experiment 13:
`Learning rate ×1.0 vs ×0.5 vs ×0.25`) gets `vocabMaskHi` added to its config at run time:
`Experiments.streamMask(InputStream)` reads the first 2,000,000 int32 LE tokens of the stream
and returns highest id + 1 when it is in 2..255,999 (else 0), `streamVocabMask(ctx, tf)`
opens an internal file or a SAF document for it; the arm result stores `vocabMaskHi` and,
when it is 0, `maskError` ("stream unreadable or id range not maskable"). Since v1.26.0
`PrototypeFormat.armMaskNote(result)` builds the row's mask note (`· loss masked to N ids`
through `vocabLabel`, `· NOT masked (all 256,000 ids: <maskError>)` when the mask is 0, or
nothing without `vocabMaskHi`) and `armSummary` formats its numbers with `Locale.US`. The
arm config JSON itself (shown in the description) carries only `flipScale`. Since v1.25.0
experiment 13's arms come from `PrototypeFormat.RATE_EXPERIMENT` (a subset of `RATE_CHOICES`),
so the spinner and the experiment share one rate list; since v1.27.0 the Training-tab spinner
starts at `rateChoiceIndex(Engine.liveFlipScale)` (a cache set by an accepted `Engine.setConfig`
and reset with a fresh session), so it shows the rate the native session holds after an `Apply
config` and a tab switch without a JNI read in `build()`. Since v1.26.0 `runExp` accepts
1..256 chunks (was 1..64), so Standard-size (128×16 = 2,048 tokens per arm) and Long-size
(256×32 = 8,192) budgets can run as experiments; since v1.27.1 a visible label above the row
reads `Chunks per arm (1..256), then tokens per chunk` (the placeholder stays `1..256 chunks`).
Since v1.29.0 `ExperimentsScreen` remembers its setup: `ExperimentForm` (expId, chunks 1..256,
chunkTokens 8/16/24/32, file keys A/B) is restored in `build()` and saved on every change and
before a run (prefs key `exp_form_json`, `Storage.prefs`); the chunks field keeps the last valid
number while it is empty and shows the clamped count (1..256) when `Run experiment` starts; the
`loadingForm` guard keeps the restore and `refreshFiles()` from saving half-restored values; a
stored file key is the internal path or the SAF URI; `restoreIndex` (`RestoreIndex.kt`,
host-tested in `RestoreIndexTest` since v1.29.1; the rule runs in the Rust core since v1.44.0) selects the listed file with that key, else the
previous position clamped (the first file after a rebuild).

Since v1.46.0 `ExperimentReport` (`ExperimentReport.kt`, host-tested in `ExperimentReportTest`)
builds the plain-text report of the recorded experiments: `report(ctx)` prints the header
(`IMA Trainer — experiment report`, app/device/generated; the same style as `PrototypeReport`)
and `body(results)` lists the newest 12 rows of `results.json` newest first (`newest 12 of N runs`
when older runs exist; a message when none exist). `runBlock` prints `#id title · time · status`,
`question:`, `error:`, `setup:` (chunks × tokens per chunk, files A/B), one `armSummary` per arm
and `note:`; `armSummary` lives here (moved from `ExperimentsScreen`) and formats an arm's
metrics and `PrototypeFormat.armMaskNote` for both the card row and the report. The Recorded
results card's `Report (view, copy, share)` button opens `MainActivity.textReportDialog`
(`Ui.kt`: selectable mono text, `Copy` / `Share` / `Close`), which the Dashboard's automatic
prototype report uses too.

Since v1.46.1 each finished arm's saved engine config (`config`, stored by `Experiments.run`) follows
its two metric lines as `   config: <json>` (no line for failed, no-data or empty-config arms);
`body()` counts only JSON object entries as runs, so the header count, the newest-12 cap and the
printed blocks always agree; `REPORT_MAX` is also the card list limit in
`ExperimentsScreen.showResults`; the `app:` and `device:` header values come from `ReportEnv`
(shared with `PrototypeReport.report`) and the header format stays in `ExperimentReport.header`.

### CheckpointStore (CheckpointStore.kt)

Lists checkpoint directories with validity (`manifest.sha256` present and `weights.bin` =
32,000,000 bytes), total bytes, `state.json` summary, `vocab.lock` and `stream` (`Info.stream`,
from `StreamIdentity.read(dir)`; null when not recorded). The Checkpoints card shows the stream
as `<name> · <first 12 hex>… · <n> tokens` or `not recorded`.
`exportZip(info, openOut, onProgress)` writes a valid checkpoint directory as a zip archive: a
folder entry `<name>/` plus one `STORED` entry `<name>/<file>` per regular file (sorted; size and
CRC32 computed before each entry), counting the archive size through a private `CountingOut`
stream. It snapshots the listing (name, size, timestamp) before writing and checks it again
before returning `ok`, so a checkpoint rewritten during the export is reported as an error.
`CheckpointJobs` (CheckpointsScreen.kt) holds the process-wide job state: the `@Volatile`
`importing` / `exporting` flags, progress and result strings, and `ui`, the `Ui` callback
(`jobStatus(reload)`, `jobToast(msg)`) of the current screen (registered in `build()`, cleared in
`onDestroy()`; `postStatus` / `postDone` call it on the main thread). `exportCheckpoint` opens
`createDoc("ima_ckpt_<name>.zip", this, PickAction.EXPORT_CHECKPOINT, name, mime =
"application/zip")`; `runExport(uri, name)` sets the flag, re-reads the directory
(`checkpoint <name> is no longer complete` when it vanished while the picker was open), runs
`exportZip` on a worker thread and, on failure, calls `failExport(uri, msg)`
(`DocumentsContract.deleteDocument`; the status line appends `(partial file removed)` or
`(partial file could not be removed)`). Workers use `applicationContext.contentResolver`; export
ticks call `updateStatus(refreshEngine = false)` to reuse the cached engine line.

`importZip(openIn, onProgress)` streams a checkpoint archive into `<checkpoints>/.import_<millis>`,
accepts only plain `<name>/<file>` entries (no leading `/`, `..`, backslash, nested paths or
duplicates) within the limits listed in the README (at most 32 files and 256 MB, `manifest.sha256`
at most 64 KB), refuses an existing name as soon as the top folder is read, and requires the six
files the engine loads. `verifyManifest` mirrors `Model::loadCheckpoint`
(engine/src/checkpoint.cpp): exact `<64 lowercase hex>  <name>` lines, no duplicates, SHA-256 of
every listed file, the fixed blob sizes (`weights.bin` 32,000,000, `optimizer.bin` 32,000,000,
`kv.bin` 3,096,576, `engram_index.bin` 125,008 with magic `IMAEIDX1`, `optimizer_meta.bin` 768)
and a listed non-empty `state.json`. Success renames the temp folder to `<name>`, any error
deletes it; `CheckpointStore.list` skips directories that start with `.`. `importCheckpoint` opens
`pickOpenFile(this, PickAction.IMPORT_CHECKPOINT, mime = "application/zip")`; `runImport(uri)` runs
`importZip` on a worker thread, posts progress and result through `CheckpointJobs` and refreshes
the card list on success. Because the flags and results live in `CheckpointJobs`, a recreated
screen shows a running job and refuses a second import or export until it ends.

### TrainingService and Update

`TrainingService` is a foreground service (`dataSync`) that shows training progress (chunks, loss,
next-token loss, ETA) in a notification with pause/resume and stop actions; training itself runs in
the `Engine` thread, and the service stops itself when `Engine.training` becomes false.
`Update` checks `api.github.com/repos/kengineerog/phonetrainerapp/releases/latest`, downloads a newer
APK in the background (size + GitHub SHA-256 digest), posts a notification, and hands the APK to the
package installer from Settings. Since v1.49.6 the version comparison runs in the core
(`CoreNative.versionNewer` via `UpdateVersion.versionNewer`) and the cached-APK hash comes from
`CoreNative.sha256File` (`Updates.cachedSha256`); a cached APK that cannot be read is a cache miss
(the check succeeds and offers the download again). Since v1.49.7 the reuse decision is the pure
helper `cachedApkHit` / `cachedApkVerified` (`UpdateCache.kt`): 2 = size and SHA-256 match, 1 = size
only (release lists no digest), 0 = miss; the hash is read only when the release lists a digest
(with no digest an unreadable cached file with the right size shows `size verified`; before
v1.49.7 the always-computed hash failed the check there). Since v1.49.8 the hit codes are named
constants (`CACHE_MISS`, `CACHE_SIZE_VERIFIED`, `CACHE_SHA256_VERIFIED`); since v1.49.9
`Updates.check` calls `cachedApkDecision(cachedLen, assetSize, assetSha256) { cachedSha256(cached) }`
and compares `hit != CACHE_MISS` (the hash lambda runs only when `cachedApkNeedsHash` says the hash
can decide; one private `cachedSizeMatches` serves all cache helpers).

## Native engine

### Model and spec

`ModelSpec` builds the tensor table (190 tensors) and validates every component total:
256,000,000 parameters = 32,000,000 packed bytes, Engram 64,000,000, transformer 148,100,000,
embeddings 32,768,000, memory adapters 5,500,000, MTP 2,100,000, ACL 500,000, controller 250,000,
other 2,782,000.

### Forward pass and causality

`Model::forwardToken` runs the factorized embedding, Engram retrieval, 2 initial blocks, 1–4
recurrent cycles through 3 shared blocks (learned halting controller), 2 final blocks, ACL
scope-conditioned adapters, 4 output-mixing layers, the tied factorized output head, the boundary
head and the MTP-1..3 heads.

Attention in `Model::forwardBlock` is causal: at position `curPos = pos_ - 1`, `L = min(pos_, 2048)`
and the loop attends to positions `startPos .. curPos` (`startPos = pos_ - L`), i.e. past and
current tokens only. Scores use popcount XNOR similarity with ALiBi slopes. The 256 global summary
slots are projections of learned `summary.slots` parameters, not of future tokens. KV entries are
stored bit-packed (1 bit per element).

### Objective and training loop

`Model::trainStep` computes `L = L_next + α·L_MTP + β·L_halt + γ·L_ponder + δ·L_scope + ε·L_boundary`,
where `L_next` is full-vocabulary cross-entropy against the real next token. Since v1.22.0
`ModelConfig.vocabMaskHi` (normalized in `Model::setConfig`: 0 or out of range = off = the old
path; 2 .. 256,000 = on) limits the loss to output ids `[0, vocabMaskHi)`: `Model::vocabLimit()`
returns the limit, `outputPath` runs the output softmax over `vocabLimit()` logits and zeroes
`probs_` beyond the mask, `trainStep` and `evaluateChunk` use those probabilities, `forwardToken`
picks top-1 over `vocabLimit()`, and `sampleTokens`, `sampledEmbeddingError`, `sampledNll` and
`backwardMtp` draw their sampled negatives and top-K positives from `[0, limit)`. With mask 0
the code takes the unchanged full-256,000 path; the weights, the 256,000,000-parameter spec and
the MTP-head logits are unchanged. `jni.cpp` `applyConfig` reads `vocabMaskHi` (absent key = 0,
so Training-tab and experiments 1–12 keep the full-vocab loss; experiment 13 adds `vocabMaskHi` at
run time) and `modelConfigJson` reports it.
Since v1.23.0 `ModelConfig.flipScale` (default 1.0; `Model::setConfig` maps non-finite or <= 0
to 1.0 and clamps to 0.0625..16) multiplies every per-tensor base flip probability:
`Model::applyLearnRates()` computes the bases from the tensor names (emb.codebook 1/16, emb.up
1/64, out_mix./mtp./acl./mem. 1/128, ctrl. 1/256, else 1/512) times `cfg_.flipScale` and calls
the optimizer's `setBase`. It runs in the constructor; since v1.24.0 `setConfig` calls it only
when the optimizer or `flipScale` changed (a `setConfig` with the same values keeps the
adaptive threshold `theta_`; `BinaryOptimizer::setBase` sets `theta_ = base`), so 1.0
reproduces the old bases and a mid-session `Apply config` no longer resets the adaptation.
`Model::learnBase(tensorId)` and `Model::learnThreshold(tensorId)` return the effective base
and the current adaptive threshold. `jni.cpp` reads `flipScale` (absent = 1.0) and reports it
in `modelConfigJson`. `PrototypeFormat.rateLabel`/`normalizeScale` apply the same clamp to a
displayed value (since v1.24.0). MTP heads predict the
next 1–3 tokens as an auxiliary objective (`mtpTargets` = tokens `i+2 .. i+4`). `runChunk(tokens)`
calls `forwardToken(tokens[i])` and `trainStep(tokens[i+1], ...)` for `i = 0 .. size-2`, so the
model input never contains a future token; future tokens appear only as targets.

`jni.cpp trainSession` reads int32 LE tokens from the file descriptor with a sliding buffer. Each
chunk reads up to `chunk+1` tokens (17 for chunk 16), truncates at the first `<eos>` so a chunk never
trains across independent documents, and advances the offset by `toks.size() - 1`. Therefore a run
can train fewer tokens than `chunks × chunkTokens` when a chunk ends at EOS (for example 2,004 of
2,048 tokens in 128 chunks). Status JSON (chunks done/target, tokens this run, losses, EMAs,
accuracies, histograms, per-chunk loss series, session ms, tokens/s, checkpoint info) is updated
under the session mutex after each chunk.

### Generation

`Model::generate(prompt, hints, maxNewTokens, vocabMin, vocabMax)`:

1. resets the sequence and forwards the prompt tokens through the causal model;
2. restricts greedy picks to `[lo, hi)` (`lo = vocabMin`, `hi = vocabMax` when valid, else the full
   256,000 ids) with `lo + argmax(logits[lo..hi))`;
3. checks the ACL boundary head after the first token and stops at an end-of-scope boundary;
4. checks the MTP draft against the same masked greedy pick;
5. returns tokens, scope, boundary, cycles, draft checks, accepted drafts, acceptance rate,
   `stoppedByBoundary`, `scopeConf`, `vocabMin`, `vocabMax`.

The JNI `generate` clamps inputs and stores the JSON in the session.

### Held-out evaluation

`jni.cpp evaluateFile(ptr, fd, maxChunks, chunkTokens)` reads int32 LE tokens from the descriptor
and scores up to `maxChunks` chunks of up to `chunkTokens + 1` tokens (clamped to 8..256) with
`Model::evaluateChunk`: for each chunk the sequence is reset, the model is forwarded token by token
and `-ln p(next token)` is averaged over the chunk's `tokens.size() − 1` targets. It does not train
and changes no weight, optimizer state or checkpoint; the sequence is reset at the end of each
chunk. The result is `{"ok":true,"nll":…,"tokens":…,"chunks":…,"vocabMaskHi":…}` with `nll` weighted
by the token count of each chunk; since v1.22.0 it also carries the mask the session scored with
(0 = all 256,000 ids, otherwise the softmax covered ids `[0, vocabMaskHi)`). The evaluator does
not cut chunks at EOS and closes the descriptor. The mask must cover every token id the
stream can contain (the automatic run masks to the stream's vocabulary size): a target id at or
beyond `vocabMaskHi` has probability 0 in `probs_` and scores as the 1e-12 floor (NLL 27.63),
so a hand-set mask smaller than the largest token id would report that floor.

### Checkpoints

`checkpoint.cpp` writes `weights.bin` (32,000,000 bytes), `optimizer.bin` (32,000,000 bytes),
`kv.bin`, `engram_index.bin`, `optimizer_meta.bin`, `state.json`, and finally `manifest.sha256`
(SHA-256 of every blob). Loading verifies the manifest before restoring parameters.

### JNI session

`Session` holds the `Model`, config, status fields, last generation/eval JSON and a mutex. JNI
functions (see `Native.kt`): `specJson`, `hardwareJson`, `telemetryJson`, `create`, `destroy`,
`setConfig`, `configJson`, `saveCheckpoint`, `loadCheckpoint`, `trainSession`, `evaluateFile`,
`generate`, `layerFlipJson`, `metricsJson`, `statusJson`, `requestPause`, `requestStop`,
`setSchedulerProfile`, `schedulerRefresh`, `schedulerJson`, `benchCpu`.

## Rust tokenizer

`tokenizer/src/lib.rs` implements byte-level BPE compatible with the Gigatoken design: 16 special
tokens, 256 byte tokens, up to 255,728 merges (256,000 total). The trainer counts word frequencies
and merges the most frequent pair in a loop, with a bounded unique-word table; it stops and reports
when the sample is exhausted before the target. The vocabulary file (`IMAVOCAB1`) ends with a
SHA-256 trailer, exposed as the lock hash. JNI entry points: `nativeLoad`, `nativeFree`, `nativeInfo`,
`nativeEncode`, `nativeDecode`, `nativePinThread`, `nativeTrainerCreate`, `nativeTrainerStep`,
`nativeTrainerFinish`, `nativeTrainerFree`, `nativeEncodeFile`, `nativeEncodeFileCancellable`.
The parallel file encoder (`encode_file_streaming_fmt`, 1 MiB pieces cut at whitespace, up to 8
threads) writes the app stream layout when called from JNI: `<bos>` (1), optional `<|code|>` (7),
an `<eos>` (2) after every `eosEvery` text tokens, `<|/code|>` (8) for the code domain and a final
`<eos>`; the token total counts text ids only. Its `progress` callback returns `bool` since
v1.49.15: `false` returns `Err("cancelled")` and the error path removes the `.tmp` file and
leaves the output untouched. `nativeEncodeFile(input, output, vocab, threads, cpus, codeDomain,
eosEvery, progress)` calls `progress.onProgress(read, written)` (`(JJ)V`) on the calling thread
once per encoded 1 MiB piece (after each batch of up to the thread count) and never cancels;
`nativeEncodeFileCancellable(...)` calls `progress.onProgress(read, written)` (`(JJ)Z`) and stops
when it returns false; both share `encode_file_jni` (12 Java exports). `Native.kt` binds only
`nativeEncodeFileCancellable` since v1.49.16 (`EncodeProgress` and the `nativeEncodeFile` binding
were removed; the library keeps both exports). The host CLI
`encode_file_streaming` keeps ids-only output. Host tests `stream_tests` in `tokenizer/src/lib.rs`
check the layout against the Kotlin reference on a > 9 MiB input for 1, 2 and 4 threads and both
code-domain values, the per-piece progress calls, the `.tmp` cleanup and the cancel path
(`cancelled_encode_stops_and_removes_partial_tmp`, 3 host tests).

## Data flow: automatic prototype

```
raw file / HF download ──► tokenizer trainer ──► vocab file (filesDir/vocab/ima_256k.imavocab)
raw file ──► streaming (SAF) or parallel (internal) encoder ──► .tokens stream (internal or SAF ima/tokenized/)
.tokens ──► jni trainSession ──► binary model session ──► checkpoint (filesDir/checkpoints/proto_*)
model session ──► generate with mask [16, vocabSize) ──► 3 samples (best first, boundary stop on)
model session ──► generate, boundary stop off (up to 64 tokens) ──► 1 longer sample (best prompt)
result + checks + per-chunk loss curves ──► filesDir/experiments/prototype.json
Dashboard ──► PrototypeCard.cardState() ──► auto card, checks, samples, manual check
```

## Design decisions

* **Vocabulary mask for generation**: output logits cover all 256,000 ids, but a vocabulary built
  from 1.1 MB has 11,262 tokens. Ids ≥ vocabSize are untrained/unmapped and ids 0–15 are specials.
  Masking picks to `[16, vocabSize)` guarantees that every generated id decodes to text bytes with
  the loaded vocabulary. The MTP draft check uses the same mask. This applies to automatic samples,
  the manual check and the Training-tab probe.
* **Honest tiny-budget reporting**: Quick (512 token steps), Standard (~2,048) and Long (~8,192) are
  prototype budgets; the app shows measured losses and says the samples are word-like but not
  fluent, not a trained model. Since v1.22.0 the automatic run masks the loss and the evaluation
  to the built vocabulary (`vocabMaskHi`), so its uniform reference is ln(vocabSize) = 9.329
  (ln 11,262) and the fresh Quick run measured next-token 9.081 and unseen 9.051; the Training
  tab and experiments 1–12 keep the full head (uniform ln 256,000 = 12.453; the Training tab's
  Live metrics card notes this since v1.22.1), while experiment 13 masks at run time to the
  stream's observed id range + 1 (11,259 in the emulator run, uniform ln 11,259 = 9.329). Since v1.22.1 `mtpForward` also records a metric
  top-1 over `vocabLimit()` (`lastMtpMetricTop1_`) that `trainStep` reports as `mtpTop1`, so
  `MTP top-1` in a masked run is on the masked scale; `lastMtpTop1_` stays the full-head argmax
  for the draft check, which re-picks inside `[lo, hi)` when masked.
* **Chunk EOS truncation**: a chunk never trains across EOS, so the trained token count can be less
  than `chunks × chunkTokens`; the checks and detail text report the real count and the maximum.
* **Persistent prototype state**: `prototype.json` keeps the last result across restarts; old
  results render with a compatibility path instead of invented fields.
* **One-way prototype result layer**: `PrototypeStore` (saved files), `PrototypeFormat` (pure
  helpers), `PrototypeCard` and `PrototypeHistoryText` (card and history text), `PrototypeReport` (report
text) and `AutoPrototype` (pipeline) depend in one
  direction only; no layer calls back into the pipeline. `PrototypeTextTest`
  (`app/src/test/.../PrototypeTextTest.kt`, real `org.json` test dependency) covers the
  JSON-to-text strings and `PrototypeStoreTest` (temporary directories through the internal `File`
  overloads) covers the store's file rules, without an emulator.
* **SAF storage**: Android 10+ has no direct microSD path for apps, so raw datasets and tokenized
  streams use a user-picked SAF tree; checkpoints stay in internal storage.
* **No floating-point masters**: all persistent model, optimizer and KV bits are binary; the only
  FP cache is the transient experiment-11 reference window.
