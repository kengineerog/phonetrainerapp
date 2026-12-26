# IMA Trainer — Architecture

This document describes the architecture of the actual source tree. It is kept in sync with the
code; when a module changes, update this file in the same commit.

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

```
engine/                     C++17 engine + JNI bridge
  include/ima/              spec, bitpack, rng, optimizer, model, platform, gpu
  src/
    spec.cpp                exact tensor table: 190 tensors, 256,000,000 bits, 32,000,000 bytes
    optimizer.cpp           IMA-Diode, IMA-PBF, IMA-SGDAT (1-bit weights + 1-bit momentum)
    model.cpp               forward pass: recurrent blocks, causal attention, binary KV, Engram, ACL, MTP
    model_train.cpp         objective, sign-gradient updates, chunk loop, evaluateChunk, metrics
    model_infer.cpp         generation with vocabulary mask, ACL boundary stop, MTP draft check
    checkpoint.cpp          atomic checkpoints, SHA-256 manifests, verified load
    platform.cpp            CPU topology, scheduler profiles, affinity, telemetry
    gpu.cpp                 OpenCL/Vulkan probes + OpenCL binary-matvec experiment
    jni.cpp                 session object, streaming training loop, JNI entry points
  host/host_main.cpp        desktop harness (spec, micro-training, checkpoint roundtrip)
tokenizer/                  pure-Rust byte-level BPE
  src/lib.rs                trainer, IMAVOCAB1 format + lock hash, streaming encode, JNI
  src/bin/ima_tok.rs        host CLI (train / info / encode / roundtrip)
app/src/main/java/com/iqmax/ima/
  Native.kt                 JNI declarations for engine and tokenizer
  Engine.kt                 Engine: native session controller, training, generation
  Storage.kt                Storage (budgets, SAF root, settings) and ProfileStore
  Datasets.kt               Datasets: Hugging Face catalogue, API access, resumable verified downloads, manifest
  Tokenizer.kt              Tokenizer: native handle management, streaming and parallel tokenization
  Experiments.kt            TokenSrc, Arm, ExperimentDef, Experiments: the 12 controlled experiments
  CheckpointStore.kt        CheckpointStore: listing, verify, list/delete, export and import archives
  Auto.kt                   AutoPrototype: one-tap pipeline, unseen evaluation, checks, samples, manual check
  PrototypeStore.kt         PrototypeStore: only writer of prototype.json, prototype_history.json, manual_check.json; internal File overloads for host tests
  PrototypeFormat.kt        PrototypeFormat: pure helpers shared by pipeline, Dashboard and report (UNIFORM_NLL, unseenSummary, f3, pct, fmtEta, floats, offsetError, shortStreamError, continueHint)
  PrototypeReport.kt        PrototypeReport: card state, plain-text report, detail formatters and history lines (JSON to text)
  PrototypePrefs.kt         saved Dashboard prototype choices (budget, start mode, Continue checkpoint)
  ConfigSplit.kt            ConfigSplitIndex: dataset config/split resolver (pure Kotlin)
  Ui.kt                     Palette, reusable views, LineChartView, BarHistView, spinner helpers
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
  Update.kt                 GitHub Releases update check, download, SHA-256 verify, installer intent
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

* `refreshStatus()` / `setConfig()` / `configJson()` call JNI.
* `resetSession()` gives the session fresh deterministic weights (used by the prototype "fresh
  weights" start) and returns null on success or a short failure reason. `schedulerJson()` and
  `benchCpu(rows, cols, iters)` serve the Hardware screen.
* `loadCheckpoint`, `saveCheckpoint` and `generate` run through `withModelIfIdle`: if `training` is
  true they return a JSON error (`ok:false` with the busy message; generation returns an empty
  `tokens` array) and touch nothing. Otherwise they hold the read lock for the call, so a training
  start (write lock) waits until they finish and a checkpoint load/save or generation can never
  overlap a training run.
* `startTraining(tokenFile, ...)` and `startTrainingUri(uri, ...)` open the token stream (plain file
  or SAF `ParcelFileDescriptor`), then run `Native.trainSession(...)` on a background thread.
  `training` is true while that thread runs; `statusJson` and `phase` hold the last native result;
  `onDone` and `onTrainingEnd` callbacks run on the main thread.
* `generate(prompt, maxTokens, scope, domain, vocabMin, vocabMax)` calls `Native.generate`.
* `evaluateFile(file, startToken, maxChunks, chunkTokens)` and `evaluateUri(uri, ...)` call
  `Native.evaluateFile` through `withModelIfIdle` (read lock; refused while training): the stream
  is opened, seeks to `startToken × 4` bytes (int32 LE ids) and the native evaluator scores up to
  `maxChunks` chunks of up to `chunkTokens` tokens (forward pass only: no weight, optimizer or
  checkpoint change; the sequence is reset per chunk). Result
  `{"ok":true,"nll":…,"tokens":…,"chunks":…}` or `{"ok":false,"error":…}`. The native evaluator
  closes the descriptor it receives.
* `saveCheckpoint(name)` writes a checkpoint directory under `filesDir/checkpoints/<name>` and a
  `vocab.lock` sidecar with the tokenizer lock hash. `loadCheckpoint(dir)` loads one.

`Engine.init(ctx)` applies the saved scheduler profile and excluded core.

### AutoPrototype (Auto.kt), PrototypeStore, PrototypeFormat and PrototypeReport

The automatic prototype is split into four objects with one-way dependencies: `AutoPrototype`
(pipeline) and `PrototypeReport` (card and report text) both use `PrototypeStore` (saved files)
and `PrototypeFormat` (pure text helpers); `PrototypeReport` also reads the live run state and two
constants from `AutoPrototype`. No object calls back into the pipeline layer.

* `AutoPrototype` (`Auto.kt`): the one-tap pipeline, the automatic checks, sampling,
  `evaluateUnseen`, `maskedCompletion`, the checkpoint choice labels, `manualCheck`, the shared run
  state (`running`, `cancelRequested`, `step`, `progress`, `progressPm`, `prevSummary`) and the
  constants `DATASET_ID`, `DATASET_FILE`, `CHUNK_TOKENS`, `SAMPLE_TOKENS`, `EVAL_CHUNKS`,
  `SAMPLE_VOCAB_MIN` and `BUDGETS`.
* `PrototypeStore` (`PrototypeStore.kt`): the only writer of the three saved files in
  `Engine.logsDir()`: `prototype.json` (`stateFile`, `load`, `persist`), `prototype_history.json`
  (`historyFile`, `loadHistory`, `saveHistory`, `appendHistory`, `historyEntry`,
  `historyBeforeRun`, private `HISTORY_MAX = 12`) and `manual_check.json` (`manualCheckFile`,
  `loadManualCheck`, `saveManualCheck`). `load` caches the result with the directory it came from
  (the cache never crosses directories) and turns a leftover `running` status into `interrupted`
  (status only, no run fields); `loadHistory` seeds a single entry from a saved ready result on
  first use; `historyBeforeRun` also writes those seeded entries on first use; nothing is
  invented. The internal `File` overloads take the directory directly, so the file rules run in
  host JVM tests (`PrototypeStoreTest`, 10 tests in a temporary directory).
* `PrototypeFormat` (`PrototypeFormat.kt`): pure helpers with no files and no Android calls:
  `UNIFORM_NLL` (ln 256,000), `unseenSummary`, `f3`, `pct`, `fmtEta`, `floats`, `offsetError`
  (error text when the processed-token count reaches or passes the stream end) and
  `shortStreamError` (error text when fewer than `(budget − 1) × chunkTokens + 2` tokens are left
  from the start position) and `continueHint` (the Dashboard hint under the start-mode spinners:
  the checkpoint Continue will load, its processed-token count as the start token and the
  short-stream refusal). Shared by the pipeline (`unseen` check text, train progress numbers,
  `evalUniformNll`, the stream checks), the Dashboard and the report text.
* `PrototypeReport` (`PrototypeReport.kt`): the Dashboard card state (`cardState` with its cache,
  `CardState`, `SampleRow`, `CheckRow`), the plain-text report (`report`), `specSummary`, the
  detail formatters (`readyDetail`, `otherDetail`, `stoppedDetail`, `startLine`, `previousLine`,
  `sampleRows`, `sampleMeta`, `sampleSummary`, `checkRows`, `budgetName`, `budgetLabel`) and the
  history lines (`historyLines`, `formatHistory`, private `HISTORY_SHOWN = 6`). Inputs: saved data
  from `PrototypeStore`, the live run state (`AutoPrototype.running`, `step`, `progress`,
  `progressPm`), `Engine.refreshStatus()` during a run and runtime info (`Native.specJson()`,
  package and device data).

The pipeline steps of `AutoPrototype`:

1. **Data**: reuse the newest non-empty `.tokens` stream (microSD via SAF first when newer, then
   internal), else an existing raw file (plain-text-like files first, then the largest, internal and
   SAF), else download `Trelis/tiny-shakespeare/input.txt` through `Datasets`.
2. **Vocabulary**: reuse the loaded vocabulary file `filesDir/vocab/ima_256k.imavocab`, else train
   one from the raw source with `TokNative.nativeTrainer*` (sample budget 32 MB).
3. **Tokenize**: stream raw → `auto_<date>_<time>.tokens` on the active storage target.
4. **Starting weights**: `start(ctx, maxChunks, continueFromCheckpoint, fromCheckpoint = null)`
   records the mode. Fresh (default): `Engine.resetSession()` replaces the session with fresh
   deterministic weights. Continue: a valid checkpoint (`AutoPrototype.validCheckpoints(ctx)`,
   newest first) is loaded with `Engine.loadCheckpoint`: the latest valid one when `fromCheckpoint`
   is null, else the valid checkpoint with that name. If no valid checkpoint exists, the chosen
   name is not valid or no longer exists, or its `vocab.lock` differs from the loaded vocabulary
   hash, the run fails with a clear error. `Engine.training` is checked before choosing the
   starting weights. The result stores `startWeights` (`fresh` / `checkpoint`), `streamOffset` (0
   for fresh weights; for a continued run the model's `modelProcessedTokens` after the load, the
   stream token index where training reads) and, for a continued run, `resumedFrom` and
   `resumedTokens` (the same processed-token count). A continued run that cannot read at that
   index because the token stream ends there or earlier fails before training with the
   `PrototypeFormat.offsetError` text (`The checkpoint <name> has processed … tokens, but the
   token stream <name> has only … tokens. Pick another checkpoint or token stream, or use fresh
   weights.`).
   On the Dashboard the start-mode spinner chooses fresh weights or Continue; while Continue is
   selected, a second spinner lists `Latest valid: <name>` plus one line per valid checkpoint
   (`<name> · <n> tokens`, `AutoPrototype.checkpointChoiceLabel`). The list is rebuilt only when the
   run state, the checkpoint directory or the selection changes; `showCkptChoices` ignores spinner
   selection callbacks while it rebuilds the list (`loadingChoices`) and while the list is empty.
   The budget index, start mode and chosen checkpoint name are saved in `Storage.prefs`
   (`proto_budget`, `proto_start_mode`, `proto_continue_ckpt`, through the `PrototypePrefs`
   object in `PrototypePrefs.kt`) and restored in `DashboardScreen.build()`, so a tab switch, an
   activity recreation and a new app process keep them; the listeners write only when a value
   differs from the saved one. A chosen checkpoint that is not in the valid list is cleared
   (with its saved name) and the selector falls back to `Latest valid`. The hint under the
   spinners (`PrototypeFormat.continueHint`) names the checkpoint Continue will load, its
   processed-token count as the start token of the next run, and that a stream too short from
   there is refused before training.
5. **Train**: configure the engine (optimizer diode, recurrent depth, adaptive depth, Engram with
   n-gram and associative memory, MTP, ACL, binary KV), run `Engine.startTraining` with chunk 16
   and the selected budget (Quick 32 / Standard 128 / Long 512 chunks) from stream token
   `streamOffset` (0 for fresh weights, the model's processed-token count for a continued run):
   `Engine.startTraining` seeks the stream file to `streamOffset × 4` bytes and the preference
   `train_resume_tokens` holds the same value. Checkpoint only at the end as `proto_<date>_<time>`.
   Before training starts, `PrototypeFormat.shortStreamError` refuses a stream with fewer than
   `(budget − 1) × chunkTokens + 2` tokens left from `streamOffset` (the smallest remaining count
   that can always fill the budget: a chunk consumes at most `chunkTokens` tokens, less when it
   stops at EOS); this applies to fresh and continued runs alike.
6. **Sample**: three prompts (`"The "`, `"First Citizen:\n"`, `"All:\n"`), each generated through
   `maskedCompletion(promptIds, 24, 16, vocabSize)` so every picked id is in the built vocabulary.
   The helper calls `Engine.generate`, cleans the text (control bytes become `·`, newlines become
   spaces), counts readable characters (letters and digits) and computes `inMask` (all returned ids
   inside `[maskMin, maskMax)`). The three candidates are sorted best first (readable characters,
   then text length). The manual check and the Training-tab probe call the same helper.
7. **Unseen evaluation**: `evaluateUnseen(tk, evalStart)` calls `Engine.evaluateFile` (internal
   stream) or `Engine.evaluateUri` (SAF stream) with `startToken = streamOffset + trainedTokens`
   (the first stream token after the part this run trained), `EVAL_CHUNKS = 8` chunks of
   `CHUNK_TOKENS = 16` tokens. The result
   stores `evalNll`, `evalTokens`, `evalChunks`, `evalStartToken`, `evalMs` and `evalUniformNll`
   (ln 256,000 = 12.453, the uniform-guess cross-entropy over the 256,000 output ids), or
   `evalError` (with `evalTokens` 0) when the evaluator returns no tokens (the stream ends at the
   trained part) or fails. No weight, optimizer state or checkpoint changes.
8. **Checks**: `AutoPrototype.buildChecks` records measured checks: data, vocabulary, training,
   checkpoint, mask and samples, plus `unseen` (NLL, bits/token, token count and the uniform
   reference, from `PrototypeFormat.unseenSummary(r)`) when `evalNll` exists. Each check is a real
   file or value test; the card and the report show them with ✓/✗ and a passed count. The
   training check accepts EOS-truncated chunks (`chunks == budget` and
   `0 < tokens <= chunks × chunkTokens`).
9. **Save**: `PrototypeStore.persist(ctx, out)` caches the result and writes
   `filesDir/experiments/prototype.json` (including per-chunk loss curves, candidates, checks,
   `finishedAt` and the key numbers of the previous finished run).
10. **History**: when a run ends `ready`, `PrototypeStore.appendHistory(ctx, before, out)` writes
   the run summary to `filesDir/experiments/prototype_history.json` (newest first, at most
   `HISTORY_MAX = 12`) before the result object changes, so a card built for the new result already
   includes the run. `PrototypeStore.loadHistory(ctx)` returns the file, or on first use a single
   entry seeded from the saved ready result (`finishedAt`, else `time`); nothing is invented.
   `PrototypeReport.cardState` adds up to `HISTORY_SHOWN = 6` formatted entries (`historyLines`)
   to `CardState.history`; the Dashboard shows them in the `RUN HISTORY — newest first` list.
   Entry time is `finishedAt`; a seeded entry from a result saved before 1.3.1 uses `time`
   (start). On first use `start()` calls `PrototypeStore.historyBeforeRun(ctx)`, which writes
   the seeded entries before the running state replaces the result, so a stopped/error run cannot
   drop the last ready run.

`start()` captures the key numbers of the last finished `ready` run in `prevSummary` (budget,
loss EMA, next-token loss, tokens/s, top-1 accuracy, unseen NLL); the new result stores them as
`previous`, and the Dashboard builds the "vs previous run" line from them (`previousLine`:
next-token loss, loss EMA, top-1 accuracy, unseen NLL, speed; a value missing in either run, for
example unseen NLL in a run saved before v1.14.0, is left out). The history entry (`historyEntry`)
stores the same unseen NLL as `evalNll` (−1 when not measured); `historyLines` prints it as
`eval` (or `–`). `previousLine` and `historyLines` live in `PrototypeReport`; `historyEntry` and
`historyFile` live in `PrototypeStore`. A run interrupted by process death is reported as
`interrupted` on the next load (`PrototypeStore.load`).

`manualCheck(ctx, prompt, maxTokens=24)` runs one masked completion through `maskedCompletion` with
the typed prompt, stores it in `filesDir/experiments/manual_check.json`
(`PrototypeStore.saveManualCheck`), and returns the prompt, the session used, text, all returned
ids, mask bounds, in-mask flag, readable count, boundary flag and time. A new app process starts
with fresh weights: when `Engine.refreshStatus()` reports 0
`modelProcessedTokens`, `manualCheck` loads the latest valid checkpoint (`CheckpointStore.list`,
`Engine.loadCheckpoint`) first and records `session = "loaded checkpoint <name>"`; with no valid
checkpoint it records `current session (untrained: ...)`. It refuses to run while
`AutoPrototype.running` or `Engine.training` is true, and never changes `prototype.json`.

`PrototypeReport.cardState(ctx, live)` converts the saved result (or live status while running)
into a `CardState`: state, badge, progress, loss series, detail text, sample rows, sample summary
and check rows. The
built state is cached against the saved result object, so the 1.5 s Dashboard ticker does not
rebuild strings every tick. Saved results from v1.1.0 (no `inMask`/`readable` candidate fields, no
`checks`) are shown with the v1.1.0 ranking rule (longest text first) and a note that the mask was
not re-checked.

`PrototypeReport.specSummary(spec)` formats the `Native.specJson()` component lines and the
`vocab · hidden · heads` line for both the Dashboard spec card and the report. `otherDetail(r)` is
the detail text for a saved non-ready result (`error`, `stopped`, `interrupted`, fallback `none`),
shared by
`cardState` and `report` so the text never depends on the live `running` flag. `historyLines(ctx,
max = HISTORY_SHOWN, loaded = null)` loads the history (or uses an already-loaded array) and calls
the pure `formatHistory(entries, max)`, which returns three lines per entry; the card uses the
default 6, the report passes its loaded array and its length so every saved run (the store keeps
up to 12) is printed.

`PrototypeReport.report(ctx)` builds the plain-text report: a header (app version and versionCode
from
`PackageManager`, package name, `Build` manufacturer/model, Android release and API level,
`SUPPORTED_ABIS`, time), `Native.specJson()` totals with `specSummary(spec)`, the saved result
(`readyDetail`, checks from `checkRows`, samples from `sampleRows`/`sampleSummary`; for `running`
the live `step`/`progress`; for `stopped`, `error` or `interrupted` `otherDetail(r)`; a fixed
sentence when `PrototypeStore.load(ctx)` is null), the saved manual check
(`PrototypeStore.loadManualCheck`) and `RUN HISTORY` from `PrototypeStore.loadHistory` +
`historyLines(ctx, n, history)`. The Dashboard's `showReport()`
shows the
report in an `AlertDialog` with a selectable monospace `TextView` in a `ScrollView` and buttons
Copy (`ClipboardManager.setPrimaryClip`), Share (`ACTION_SEND` `text/plain` chooser) and Close.
The report is built when the dialog opens; it reads saved files and native spec data only and
changes no state.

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
`configs[].data_files` globs and the datasets-server `splits?dataset=<id>` list),
`fetchTree` (real file sizes, LFS sha256, pagination via Link header),
resumable `download` (HTTP Range, `.part` file, size check, SHA-256 verification when an LFS oid is
present), manifest in `filesDir/datasets/manifest.json` with cross-dataset dedup by SHA-256, and the
catalogue of 23 curated datasets. Each manifest entry records `id`, `revision`, `path`, `size`,
`expectedSha256`, `sha256`, `category`, `license`, `config`, `split`, `storage`, `file`/`uri`,
`status`, `downloadedAt`, `dedup` and `tokens` (both storage paths share the `manifestEntry` and
`recordEntry` helpers). `Datasets.configSplitIndex(meta)` builds a `ConfigSplitIndex`
(ConfigSplit.kt, a pure Kotlin class with JVM unit tests in `app/src/test/.../ConfigSplitIndexTest.kt`);
the prototype text layer has its own host tests in `app/src/test/.../PrototypeTextTest.kt` and the
prototype store in `app/src/test/.../PrototypeStoreTest.kt`;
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

### Tokenizer (Tokenizer.kt)

`Tokenizer` loads `filesDir/vocab/ima_256k.imavocab` via `TokNative.nativeLoad` and exposes
`encode`, `decode`, `info`. `tokenizeStream` / `tokenizeStreamTo` write int32 LE token ids: `<bos>`
(1) first, `<eos>` (2) every 512 emitted ids, `<eos>` at the end, optional `<|code|>` (7) and
`<|/code|>` (8) for code-domain streams. Input is processed in 256 KiB chunks, split at whitespace
so a word is not split across chunks. `encodeFileParallel(ctx, input, outFile, codeDomain,
progress)` is the parallel path for internal files: it calls `TokNative.nativeEncodeFile` with
`min(4, availableProcessors)` threads and `eosEvery = 512`; the Rust encoder writes the same stream
layout and calls `EncodeProgress.onProgress(read, written)` on the calling thread after each
encoded piece (pieces are returned in batches of up to the thread count). It returns `{ok, bytes,
tokens, ms, threads, file}` and removes the `.tmp` file on failure. SAF documents cannot be passed as paths, so those streams use `tokenizeStreamTo`.

### Experiments (Experiments.kt)

`Experiments.DEFS` defines the 12 controlled experiments. `Experiments.run` creates a fresh
`Native.create()` session for each arm (same deterministic initial weights), applies the arm
configuration, trains on the selected token stream and appends the result to
`filesDir/experiments/results.json`. Experiment 7 is recorded as `not-run` because it needs an
external floating-point reference.

### CheckpointStore (CheckpointStore.kt)

Lists checkpoint directories with validity (`manifest.sha256` present and `weights.bin` =
32,000,000 bytes), total bytes, `state.json` summary and `vocab.lock`.
`exportZip(info, openOut, onProgress)` writes a valid checkpoint directory as a zip archive: a
folder entry `<name>/` plus one `STORED` entry `<name>/<file>` per regular file (sorted; size and
CRC32 computed before each entry), with the archive size counted through a private `CountingOut`
stream. It snapshots the directory listing (name, size, timestamp) before writing and checks it
again before returning `ok`, so a checkpoint rewritten during the export is reported as an error.
`CheckpointJobs` (CheckpointsScreen.kt) holds the process-wide import/export job state: the `@Volatile`
flags `importing` / `exporting`, progress and result strings, and `ui`, the `Ui` callback
(`jobStatus(reload)`, `jobToast(msg)`) of the Checkpoints screen that currently shows it. A new
`CheckpointsScreen` registers its callback in `build()` and clears it in `onDestroy()`;
`postStatus()` / `postDone(msg)` run the callback on the main thread.
`CheckpointsScreen.exportCheckpoint` checks `CheckpointJobs.exporting`, re-reads the list on tap
and opens `createDoc("ima_ckpt_<name>.zip", this, PickAction.EXPORT_CHECKPOINT, name, mime =
"application/zip")`; `onPick` clears the flag on cancel or calls `runExport(uri, name)`, which
sets the flag and re-reads the checkpoint directory (and reports `checkpoint <name> is no longer
complete` if it vanished while the picker was open), runs `exportZip` on a worker thread, posts
progress / the result through `CheckpointJobs` and, when the result is not ok, calls
`failExport(uri, msg)`: `deletePartialDocument` asks `DocumentsContract.deleteDocument` to remove
the partial or empty document and the status line appends `(partial file removed)` or
`(partial file could not be removed)`. The workers use `applicationContext.contentResolver`, so
they do not depend on the activity instance. Export ticks call `updateStatus(refreshEngine =
false)`, which reuses the cached engine session line instead of calling `Engine.refreshStatus()`.

`importZip(openIn, onProgress)` reads a checkpoint archive (as written by `exportZip`) from an
`InputStream`: it streams entries into the hidden folder `<checkpoints>/.import_<millis>`, accepts
only `<name>/<file>` entries with plain names (no leading `/`, `..`, backslash, nested paths or
duplicates; at most 32 files and 256 MB; `manifest.sha256` at most 64 KB), refuses an existing
checkpoint name as soon as the top folder is read, and requires the six files the engine loads.
`verifyManifest` mirrors `Model::loadCheckpoint` (engine/src/checkpoint.cpp): exact
`<64 lowercase hex>  <name>` lines (the engine reads `line[0..63]` and `line[66..]`), no duplicate
entries, SHA-256 of every listed file, the blobs `weights.bin` 32,000,000, `optimizer.bin`
32,000,000, `kv.bin` 3,096,576, `engram_index.bin` 125,008 (magic `IMAEIDX1`) and
`optimizer_meta.bin` 768 with those exact sizes, and a listed non-empty `state.json`. On success
the temp folder is renamed to `<name>`; on any error it is deleted. `CheckpointStore.list` skips
directories that start with `.`. `CheckpointsScreen.importCheckpoint` checks
`CheckpointJobs.importing` and opens the picker (`pickOpenFile(this, PickAction.IMPORT_CHECKPOINT,
mime = "application/zip")`); `onPick` clears the flag on cancel or calls `runImport(uri)`, which
runs `importZip` on a worker thread, posts `import: reading archive…` / `import: reading archive:
<size>` and the result through `CheckpointJobs`, and refreshes the card list on success. Because
the flags and results live in `CheckpointJobs`, a screen recreated while a job runs shows its
progress and result and refuses a second import or export until the job ends.

### TrainingService and Update

`TrainingService` is a foreground service (`dataSync`) that shows training progress (chunks, loss,
next-token loss, ETA) in a notification with pause/resume and stop actions; training itself runs in
the `Engine` thread, and the service stops itself when `Engine.training` becomes false.
`Update` checks `api.github.com/repos/kengineerog/phonetrainerapp/releases/latest`, downloads a newer
APK in the background (size + GitHub SHA-256 digest), posts a notification, and hands the APK to the
package installer from Settings.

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
where `L_next` is full-vocabulary cross-entropy against the real next token. MTP heads predict the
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
chunk. The result is `{"ok":true,"nll":…,"tokens":…,"chunks":…}` with `nll` weighted by the token
count of each chunk. The evaluator does not cut chunks at EOS and closes the descriptor. The app
seeks the stream to `(streamOffset + trainedTokens) × 4` bytes (the first token after the part the
run trained; `streamOffset` is 0 for fresh weights) and evaluates the next `EVAL_CHUNKS = 8`
chunks of 16 tokens as a held-out sample; the uniform reference is ln(256,000) = 12.453.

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
`nativeTrainerFinish`, `nativeTrainerFree`, `nativeEncodeFile`. The parallel file encoder
(`encode_file_streaming_fmt`, 1 MiB pieces cut at whitespace, up to 8 threads) writes the app
stream layout when called from JNI: `<bos>` (1), optional `<|code|>` (7), an `<eos>` (2) after
every `eosEvery` text tokens, `<|/code|>` (8) for the code domain and a final `<eos>`; the token
total counts text ids only. `nativeEncodeFile(input, output, vocab, threads, cpus, codeDomain,
eosEvery, progress)` calls `progress.onProgress(read, written)` on the calling thread once per
encoded 1 MiB piece (after each batch of up to the thread count). The host CLI
`encode_file_streaming` keeps ids-only output. Host tests `stream_tests` in `tokenizer/src/lib.rs`
check the layout against the Kotlin reference on a > 9 MiB input for 1, 2 and 4 threads and both
code-domain values, the per-piece progress calls and the `.tmp` cleanup.

## Data flow: automatic prototype

```
raw file / HF download ──► tokenizer trainer ──► vocab file (filesDir/vocab/ima_256k.imavocab)
raw file ──► streaming (SAF) or parallel (internal) encoder ──► .tokens stream (internal or SAF ima/tokenized/)
.tokens ──► jni trainSession ──► binary model session ──► checkpoint (filesDir/checkpoints/proto_*)
model session ──► generate with mask [16, vocabSize) ──► 3 samples (best first)
result + checks + per-chunk loss curves ──► filesDir/experiments/prototype.json
Dashboard ──► PrototypeReport.cardState() ──► auto card, checks, samples, manual check
```

## Design decisions

* **Vocabulary mask for generation**: output logits cover all 256,000 ids, but a vocabulary built
  from 1.1 MB has 11,262 tokens. Ids ≥ vocabSize are untrained/unmapped and ids 0–15 are specials.
  Masking picks to `[16, vocabSize)` guarantees that every generated id decodes to text bytes with
  the loaded vocabulary. The MTP draft check uses the same mask. This applies to automatic samples,
  the manual check and the Training-tab probe.
* **Honest tiny-budget reporting**: Quick (512 token steps), Standard (~2,048) and Long (~8,192) are
  prototype budgets; the app shows measured losses and says the sample is short gibberish, not a
  trained model. Uniform-guess cross-entropy over 256,000 ids is 12.45; the Quick next-token loss
  stays near it.
* **Chunk EOS truncation**: a chunk never trains across EOS, so the trained token count can be less
  than `chunks × chunkTokens`; the checks and detail text report the real count and the maximum.
* **Persistent prototype state**: `prototype.json` keeps the last result across restarts; old
  results render with a compatibility path instead of invented fields.
* **One-way prototype result layer**: `PrototypeStore` (saved files), `PrototypeFormat` (pure
  helpers), `PrototypeReport` (card and report text) and `AutoPrototype` (pipeline) depend in one
  direction only; no layer calls back into the pipeline. `PrototypeTextTest` (24 host JVM tests,
  `app/src/test/.../PrototypeTextTest.kt`, real `org.json` test dependency) covers the
  JSON-to-text strings and `PrototypeStoreTest` (10 host JVM tests, temporary directories through
  the internal `File` overloads) covers the store's file rules, without an emulator.
* **SAF storage**: Android 10+ has no direct microSD path for apps, so raw datasets and tokenized
  streams use a user-picked SAF tree; checkpoints stay in internal storage.
* **No floating-point masters**: all persistent model, optimizer and KV bits are binary; the only
  FP cache is the transient experiment-11 reference window.
