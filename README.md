# IMA Trainer — Iq-Max-Autocomplete

Standalone Android app (Kotlin UI, C++ engine, Rust tokenizer, JNI) for developing, training,
monitoring and evaluating **IMA (Iq-Max-Autocomplete)**, a 256,000,000-parameter, strictly 1-bit
recurrent-depth transformer built on the RE-256 architecture.

> Research honesty: the target pretraining campaign is 256 billion processed tokens. A Redmi
> Note 7 Pro (Snapdragon 675, Adreno 612, 4 GB RAM, Android 10) is a development, preprocessing and
> experimental-training device, not a machine on which that run can finish. The app reports measured
> numbers only. Nothing in the UI fabricates progress, sizes, licenses or results.

## What's in this repository

```
engine/                     C++17 binary engine + JNI bridge
  include/ima/              spec, bitpack, rng, optimizer, model, platform, gpu
  src/
    spec.cpp                exact tensor table: 190 tensors, 256,000,000 bits, 32,000,000 bytes
    optimizer.cpp           IMA-Diode, IMA-PBF, IMA-SGDAT (1-bit weights + 1-bit momentum)
    model.cpp               forward: recurrent blocks, hybrid attention, binary KV, Engram, ACL, MTP
    model_train.cpp         sign-gradient training objective, sampled softmax head, monitoring
    model_infer.cpp         generation with ACL boundary stop and MTP draft verification
    checkpoint.cpp          atomic checkpoints + SHA-256 manifests + integrity-checked load
    platform.cpp            runtime CPU topology, scheduler profiles, affinity, telemetry
    gpu.cpp                 OpenCL/Vulkan runtime probes + OpenCL binary-matvec kernel experiment
    jni.cpp                 session, streaming training loop, checkpoints, generation, JNI API
  host/host_main.cpp        desktop validation harness (spec, micro-training, checkpoint roundtrip)
tokenizer/                  pure-Rust byte-level BPE (Android-portable Gigatoken-compatible design)
  src/lib.rs                trainer, vocabulary format + version-lock hash, streaming encode, JNI
  src/bin/ima_tok.rs        host CLI (train / info / encode / roundtrip)
app/                        Android application (Kotlin, AGP 9.5, built-in Kotlin, compileSdk 36, minSdk 29)
  src/main/java/com/iqmax/ima/
    Native.kt Engine.kt Storage.kt Datasets.kt Tokenizer.kt Experiments.kt CheckpointStore.kt Auto.kt
    PrototypeStore.kt PrototypeFormat.kt PrototypeReport.kt PrototypePrefs.kt ConfigSplit.kt Ui.kt
    MainActivity.kt DashboardScreen.kt DatasetsScreen.kt
    VocabularyScreen.kt TrainingScreen.kt HardwareScreen.kt ExperimentsScreen.kt
    CheckpointsScreen.kt SettingsScreen.kt TrainingService.kt Update.kt
  src/main/jniLibs/         prebuilt libima_engine.so + libima_tokenizer.so (arm64-v8a, x86_64)
tools/device_probe.sh       adb hardware/software probe for the Redmi (no root)
docs/                       architecture, features, project status, changelog, development log, testing
```

Project documentation is in [`docs/`](docs/):
[ARCHITECTURE](docs/ARCHITECTURE.md), [FEATURES](docs/FEATURES.md),
[PROJECT_STATUS](docs/PROJECT_STATUS.md), [CHANGELOG](docs/CHANGELOG.md),
[DEVELOPMENT_LOG](docs/DEVELOPMENT_LOG.md), [TESTING](docs/TESTING.md).

## Model specification (validated at runtime)

`ModelSpec` builds the tensor table and checks every shape and component total before the engine
starts. The Dashboard shows `Native.specJson()`:

| Component | Parameters |
|---|---:|
| Factorized token embeddings (`emb.codebook [256000,128]`) | 32,768,000 |
| Engram: hashed n-gram memory 48,000,000 + associative memory 16,000,000 | 64,000,000 |
| Transformer: 2 initial + 3 shared recurrent + 2 final blocks | 148,100,000 |
| MTP heads (MTP-1..3 × 700,000) | 2,100,000 |
| Recurrent controller | 250,000 |
| Memory adapters and gates | 5,500,000 |
| Other learned components | 2,782,000 |
| ACL: scope 180,000 + boundary 100,000 + adapters 220,000 | 500,000 |
| **Total** | **256,000,000** (32,000,000 packed bytes) |

* Every persistent learned parameter, optimizer bit (momentum), and KV-cache entry is one bit.
  Floating point exists only in transient arithmetic accumulators.
* Tensor bit offsets are contiguous with no row padding, so the payload is exactly 32,000,000 bytes.
* KV blobs: `kvK_`/`kvV_` 7 × 2048 × 768 bits, `kvGK_`/`kvGV_` 7 × 256 × 768 bits (3,096,576 bytes total).
  An optional transient FP reference cache (last 128 positions, `binaryKvCache=false`) exists only for
  experiment 11; it is never persisted and checkpoint `kv.bin` is always the binary cache.

## Binary engine

* **Forward**: factorized embedding → `emb.up` → RMSNorm → Engram retrieval (two independent hash
  functions per n-gram order for bigrams/trigrams/4-grams, 16-bit non-learned fingerprints for
  collision detection, associative memory over 10,000 key/value slots with 64-bit gates) → 2 initial
  blocks (Engram-conditioned queries) → 1–4 recurrent cycles through 3 shared blocks with a learned
  controller (halting by hidden-state cosine delta + controller policy) → 2 final blocks → ACL scope
  controller + scope-conditioned adapters → 4 residual output-mixing layers → tied factorized output
  head (`emb.codebook` × `sign(emb.upᵀ sign(h))`) → boundary predictor → MTP-1..3 heads (780→128
  projections, tied output head, binary verifier over 992 features).
* **Attention**: local causal binary attention over a 2,048-token window, 256 learned global summary
  slots compressed and reused across cycles, and Engram-conditioned queries. Similarity is binary
  popcount XNOR; values are binary.
* **Training objective**:
  `L = L_next + α·L_MTP + β·L_halt + γ·L_ponder + δ·L_scope + ε·L_boundary`.
  Next-token loss is full-vocabulary cross-entropy; gradients are computed with sign error vectors,
  fixed random feedback (feedback alignment) for deep credit assignment, true transpose feedback
  from the tied factorization for `emb.up`, sampled softmax (target + top-16 + 16 random negatives)
  for the 256K codebook, sampled NLL for MTP, BCE for halting/draft verification, CE for scope and
  boundary controllers. Halted controller calls receive a usefulness target based on the actual
  hidden-state delta across cycles.
* **Recurrent controller training**: every adaptive-depth decision records its input (800 bits),
  hidden layer (299 bits) and logit. `L_halt` is the BCE of that logit against the usefulness
  target (`hidden delta > 0.1`). The sign error updates `ctrl.w_policy` row 0, `ctrl.b_policy`
  and, through sign feedback (`e_out XOR w_policy[0]`), the 800→299 `ctrl.w_in` with the same
  1-bit optimizer. Rows 1..3 of the 4-output policy head and the 32-output value head are not
  trained yet.
* **Optimizers** (experimental, 1-bit state):
  * **IMA-Diode**: sign-gradient flips gated by per-tensor conductance (EMA of sign disagreement) with
    a per-tensor base flip threshold.
  * **IMA-PBF**: probabilistic binary flipping requiring momentum agreement, with the threshold
    adapted from observed loss improvements/regressions.
  * **IMA-SGDAT**: adaptive threshold servoed toward a target flip rate per tensor.
  These are IMA's own implementations; the app does not claim equivalence to published methods.

## Tokenizer (Gigatoken integration)

`https://github.com/tarekziade/gigatoken` is not reachable (404); the real project is
`github.com/marcelroed/gigatoken`, a Rust + PyO3 crate whose Python extension cannot be installed on
Android. IMA ships a pure-Rust port of the same ideas in `tokenizer/`:

* byte-level BPE: 16 special tokens + 256 byte tokens + up to 255,728 merges = **256,000** tokens;
* word-frequency training with incremental pair priority queues, skip-file style streaming ingest,
  bounded unique-word table; the trainer **stops and says so** when the sample is exhausted before
  256K (it never relabels a smaller vocabulary as 256K);
* immutable vocabulary file `IMAVOCAB1` with a SHA-256 trailer = version lock hash (`vocab.lock`);
* bounded-memory streaming encoding (256 KiB buffers, split at whitespace, int32 LE token stream)
  and parallel file encoding (`nativeEncodeFile`, used by the app for internal raw files: up to 4
  threads, same `<bos>` / `<eos>` every 512 text tokens / code-marker layout); JNI methods for
  Android plus a host CLI (`ima_tok`); host stream-layout tests (`cargo test --release`).

## Android app

Eight screens: Dashboard, Datasets, Vocabulary, Training, Hardware, Experiments, Checkpoints,
Settings. Dark technical UI, compact charts (loss curve, recurrent depth histogram, ACL scope
histogram), foreground training service with notification actions (pause/resume/stop).

* **Dashboard → Automatic prototype (one tap)**: press Start to go from an empty install to a
  trained checkpoint and a sample completion with no other input. The card has a budget spinner
  (Quick: 32 chunks = 512 tokens, the default; Standard: 128 chunks = 2,048 tokens; Long: 512 chunks
  = 8,192 tokens), a start-mode spinner, a checkpoint spinner and Start and Stop. Start mode **fresh
  weights** (default) resets the session to the same deterministic weights before every run;
  **continue from a checkpoint** loads the valid checkpoint picked in the second spinner (off while
  fresh weights are selected): `Latest valid: <name>` (the default) or a chosen checkpoint
  `<name> · <n> tokens`. The hint under the spinners names the checkpoint Continue will load; the
  chosen checkpoint stays selected while it exists. The budget, start mode and checkpoint choice
  are saved in the app settings, so they survive a tab switch, an activity recreation and a new
  app process (a chosen checkpoint that no longer exists falls back to `Latest valid`). Then the
  selected budget trains again from the
  start of the token stream; continuing is refused when no valid checkpoint exists, the chosen
  checkpoint is not valid or gone, or its vocabulary lock differs. Each result
  shows its start (`start: fresh weights (same deterministic start every run)` or `start: continued
  from proto_… (N tokens trained before this run)`). Steps: (1) data: reuse an existing token stream (microSD first,
  then internal), else reuse an existing raw file (plain-text-like files first, then the largest),
  else download `Trelis/tiny-shakespeare/input.txt` (1,115,394 bytes, public) from Hugging Face;
  (2) reuse the loaded vocabulary or build one from the raw source; (3) tokenize to
  `auto_<date>_<time>.tokens` on the active storage target (microSD `ima/tokenized/` or internal);
  (4) train with optimizer diode, adaptive depth (fixed cycles 2, max 4), Engram, MTP, ACL and
  binary KV on, chunk 16, checkpoint only at the end, named `proto_<date>_<time>`; (5) make sample
  completions for the three prompts ("The ", "First Citizen:\n", "All:\n") and show all three in
  the sample box, best first (most letters and digits, then longest text); (6) score the trained
  session on unseen tokens: the next 8 chunks of 16 tokens of the same stream, after the tokens
  training consumed (forward pass only, no weight or checkpoint change), giving the unseen NLL,
  bits per token, token count and the uniform reference ln 256,000 = 12.453; (7) run automatic
  checks and show them with the result. Generation is masked to the built vocabulary: only ids from 16
  (first byte token; 0–15 are specials) to the vocabulary size can be picked, so every generated
  id decodes to text bytes (the model still has 256,000 output ids, but a vocabulary built from
  1.1 MB has about 11,000). The card shows a colored state chip (NOT RUN YET / RUNNING / READY /
  STOPPED / INTERRUPTED / ERROR), a progress bar and a live per-chunk loss curve while it runs.
  After the run it shows the details (budget, data, vocabulary, token stream, chunks, trained tokens
  of max chunks × chunk size, tokens/s, ms per chunk, loss EMA and its components next-token / MTP /
  ACL scope / boundary / halt / ponder, top-1 / MTP / scope / boundary accuracy and Engram hit rate,
  recurrent depth and flip rate, checkpoint, the unseen-token line: NLL, bits per token, token
  count and the uniform reference 12.453, or why it was not measured), a line that compares the
  run with the previous finished run (next-token loss, loss EMA, top-1 accuracy, unseen NLL, speed),
  the automatic checks (data, vocabulary, training, checkpoint, unseen (only when the evaluation
  produced tokens), mask, samples — each measured on real files or values, with a passed count),
  the run history (the last 6 finished runs, newest first, with finish time, budget,
  start mode, trained tokens, loss EMA, next-token loss, top-1 accuracy, unseen NLL (`eval`; `–`
  for runs saved before v1.14.0), speed and checkpoint;
  entries recorded before v1.3.1, and a seeded entry from such a result, show the run start time;
  kept in `logs/prototype_history.json`, last 12 runs; on first use seeded from the saved result and
  written to disk when the next run starts), the
  loss curve and the sample box with all three completions (each with prompt, token count, mask
  range, all-ids-inside flag, readable characters and boundary stop). A chunk
  stops at an EOS token, so a run can train fewer tokens than chunks × chunk size (for example
  2,004 of 2,048 in the Standard run); the check and the detail line report the real count and the
  maximum. Below the sample box is a manual check: type a prompt, press Check now, and the app
  makes one masked completion with the current model and shows the session used, text, all returned
  ids, mask, in-mask result, readable characters, boundary flag and time; when the app process has
  no trained tokens yet (for example right after a restart) it first loads the latest valid
  checkpoint, so the check uses the last trained model, not fresh weights. It does not change the
  saved automatic result and is refused while a training run is active. Below the manual check is
  **Report (view, copy, share)**: it opens a dialog with a selectable plain-text report of the app
  version and device, the model spec reported by the engine, the saved result (status, time and
  result lines), the automatic checks with a passed count, the samples best first, the last manual
  check when one is saved, and the run history (every saved run in `prototype_history.json`, up to
  12, while the card shows the newest 6). Copy puts the report on the clipboard; Share opens
  Android's share sheet with the report as plain text. A run that is active prints its live step
  and progress; a stopped, interrupted or failed run prints the card detail text instead of result
  lines; when no result is saved the report says so. The report only prints saved or measured
  values; the spec lines use the same formatter as the Dashboard spec card. The result (including the per-chunk loss curves) is
  saved to `logs/prototype.json` and shown again after a restart; a result saved by v1.1.0 has no
  check fields and is shown with longest-text ranking and a note that the mask was not re-checked.
  Each run records its start: the default fresh-weights mode resets the session to the same
  deterministic weights, and the continue mode loads the latest valid checkpoint or the chosen valid
  checkpoint first (see the start-mode and checkpoint spinners above). The budget is tiny: this gives a functional prototype (valid checkpoint, real
  generation), not a trained model. With the Quick budget the next-token loss stays near the
  uniform-guess value (12.01 against 12.45 for a uniform guess over 256,000 ids), so the sample is
  short readable gibberish; use Standard or Long for more training tokens.

* **Datasets**: Hugging Face search, metadata/license/revision inspection via the HF API, per-file
  tree listing with real sizes, individual shard selection, resumable HTTP Range downloads
  (`.part` + append), size and SHA-256 verification (LFS `oid` when present), cross-dataset
  deduplication by SHA-256, manifest in app storage, storage budgets (100/20/15/10/25 GB) with free
  space checks. **Dataset storage on the microSD card**: Settings → "Dataset storage (microSD via
  SAF)" → "Choose storage folder" opens Android's folder picker; pick a folder on the microSD card
  (Android 10 also allows the card's root, newer Android versions require a folder). The chosen
  SAF tree gets a persistent URI permission and becomes the single target for raw datasets and
  tokenized streams: downloads go to `<folder>/ima/raw_<dataset>/` and tokenized streams to
  `<folder>/ima/tokenized/`. When no folder is set, a download asks "Save datasets to microSD?"
  ("Choose microSD folder" / "Use internal storage"); the app does not remember the internal choice,
  so every download without a folder asks again. "Use internal storage" keeps the app-private
  external files directory. Switching to internal storage releases the persisted permission on the
  old folder. If the folder is set but its permission is lost, downloads
  stop with an error instead of silently falling back. The card and the Hardware screen show the
  active target (microSD or internal) and its free space. Gated datasets require a token saved in
  Settings; unknown licenses are flagged before download. The dataset card shows the config and
  split names from the dataset card and the Hugging Face datasets-server (`Configs (N): …`,
  `Splits (N): …`, or `not reported by Hugging Face metadata`), each file row shows the
  config/split it belongs to when the Hugging Face metadata identifies it (card file patterns; for
  data-file names, the split from the file name or a split folder, the config from a folder or
  the only config of the dataset; `?` for an unknown part), and every download stores `config` and
  `split` in its manifest entry (shown as `[config/split]` in Transfer status; old entries show
  `config/split unknown`). A part that those rules do not identify stays empty.
* **Vocabulary**: builds the 256K vocabulary incrementally from a raw text source with a sample
  budget, shows merges/progress/elapsed/best-pair count, freezes the file and reloads it, shows the
  lock hash, supports encode/decode roundtrip and fragmentation stats, and exports via SAF. The
  source list includes internal raw files and `[microSD]` raw files from the chosen SAF folder; for
  a microSD source the trainer copies at most the sample budget into app cache, trains from that
  copy, then deletes it. The source list is scanned when the tab opens and after a tab switch; the
  chosen source stays selected while it exists.
* **Training**: optimizer/depth/engram/MTP/ACL/KV switches, chunk length, max chunks, checkpoint
  interval, tokenized stream picker (internal and `[microSD]` `.tokens` files; rescanned when the
  tab opens or after a tab switch, and the chosen stream stays selected while it exists),
  "Tokenize raw
  file…" (lists internal and `[microSD]` raw files; an internal raw file with internal storage is
  encoded by the parallel Rust encoder with up to 4 threads and the toast plus the Run control
  line show `parallel, N threads, X ms`; the new stream becomes the selected token stream; with a
  microSD folder set the `.tokens` stream is written to `<folder>/ima/tokenized/` on the card by
  the single-thread streaming encoder), foreground service, live metrics,
  checkpoint load/save, generation probe with scope/domain control. Training reads the selected
  token stream through its SAF file descriptor when it lives on the microSD card. Checkpoints stay
  in internal app storage. A "Causal training and masked generation" card explains what is masked:
  each position sees only past tokens (attention covers previous positions only), the next-token
  target is the real next token, the MTP heads predict the next 1–3 tokens as an auxiliary
  training task, and generation with a loaded vocabulary picks only ids in [16, vocabulary size).
  The generation probe reports the mask and whether all returned ids are inside it.
* **Hardware**: runtime CPU topology (online, max frequency, capacity, cluster) classified at
  runtime, P/E split, one E-core excluded from IMA affinity, three scheduler profiles (tokenizer
  priority, balanced, training priority), CPU binary-matvec Gbit-ops benchmark, OpenCL/Vulkan probe
  (OpenCL kernel build/run/verify attempt; Vulkan probe only), live RAM/load/thermal/frequency
  telemetry, storage budgets. The cached GPU probe text and the last benchmark result stay visible
  after a tab switch.
* **Experiments**: the 12 required controlled experiments. Each arm starts from a fresh
  deterministic model (same seed). Experiment 7 (binary vs higher-precision reference) is marked
  **not run in-app** because the engine refuses to silently substitute floating-point weights;
  experiment 11 covers the binary KV cache vs the transient FP reference KV path. The token file
  pickers list internal and `[microSD]` `.tokens` streams; a microSD stream is opened through its
  SAF file descriptor, and "Rescan" re-reads the list. The definition text and the file pickers are
  filled when the tab opens and after a tab switch; the chosen files stay selected while they
  exist. Results are saved with configurations,
  budgets, token files and measured metrics.
* **Checkpoints**: atomic checkpoint directories (`weights.bin`, `optimizer.bin`, `kv.bin`,
  `engram_index.bin`, `optimizer_meta.bin`, `state.json`, `manifest.sha256` written last), verified
  load, per-checkpoint load/verify/delete. **Export .zip…** on a valid checkpoint opens Android's
  document picker (`ima_ckpt_<name>.zip`) and writes the whole directory as a zip archive (stored
  entries under a top folder named after the checkpoint, manifest inside). The status line shows
  progress and the last result; a failed export asks the document provider to delete the partial
  document and says in the status line whether that succeeded. The checkpoint directory is
  re-checked at the end of the write, so a checkpoint that changed meanwhile (a training run
  rewriting it) is reported as a failure. **Import .zip…** in the Actions card reads such an
  archive from the document picker back into app storage: only entries named `<name>/<file>`
  (one top folder, plain file names, no nested paths or duplicates, at most 32 files and 256 MB)
  are accepted, and the archive must pass the same checks the engine applies on load (manifest
  lines exactly `<64 lowercase hex>  <name>`, at most 64 KB; every listed file matches its
  SHA-256; `weights.bin` 32,000,000, `optimizer.bin` 32,000,000, `kv.bin` 3,096,576,
  `engram_index.bin` 125,008 with magic `IMAEIDX1`, `optimizer_meta.bin` 768, non-empty
  `state.json`). A name that already exists is refused as soon as the top folder is read.
* **App updates**: Settings shows the installed version and checks the latest GitHub Release of
  `kengineerog/phonetrainerapp`. "Auto-download new versions" is on by default: each app start
  asks GitHub for the latest release and, if the release version is newer, downloads the APK in
  the background; a notification opens Settings to install it. The download is checked against
  the release asset size and the SHA-256 digest GitHub publishes. Check now / Download / Install
  are also available by hand. Install hands the APK to the Android package installer, which always
  asks the user to confirm and needs the one-time "Install unknown apps" permission.

## CPU allocation policy

Linux CPU ids are discovered from `/sys/devices/system/cpu` (frequency, capacity, cluster). P-cores
are those within 75% of the top frequency/capacity; up to two P-cores become the primary tokenizer
(Gigatoken-style) workers; the highest-numbered E-core is excluded from IMA affinity masks (reserved
for Android — the app cannot enforce exclusive ownership without root); remaining E-cores form the
dynamic support pool split by the active scheduler profile. The training thread is pinned to the
primary workers via `sched_setaffinity`; the result is reported (`pinOk`).

## Build

Requirements: Android SDK with platform 36, NDK 28.2.13676358, CMake 3.31.6, JDK 17+ (Android
Studio JBR works), Rust with `aarch64-linux-android` and `x86_64-linux-android` targets.

```bash
# 1. Engine (per ABI)
cmake -S engine -B build/arm64 -G Ninja \
  -DCMAKE_TOOLCHAIN_FILE=$ANDROID_HOME/ndk/28.2.13676358/build/cmake/android.toolchain.cmake \
  -DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release
cmake --build build/arm64
cp build/arm64/libima_engine.so app/src/main/jniLibs/arm64-v8a/

# 2. Tokenizer (per ABI)
cd tokenizer
CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=$ANDROID_HOME/ndk/28.2.13676358/toolchains/llvm/prebuilt/windows-x86_64/bin/aarch64-linux-android29-clang.cmd \
  cargo build --release --lib --target aarch64-linux-android
cargo test --release   # host stream-layout and .tmp cleanup tests
$ANDROID_HOME/ndk/28.2.13676358/toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-strip --strip-unneeded \
  target/aarch64-linux-android/release/libima_tokenizer.so
cp target/aarch64-linux-android/release/libima_tokenizer.so ../app/src/main/jniLibs/arm64-v8a/

# 3. APK
./gradlew assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease   # signed with keystore/ima-release.jks (passwords in keystore.properties)
./gradlew testDebugUnitTest # host JVM unit tests (ConfigSplitIndexTest, PrototypeTextTest, PrototypeStoreTest)
```

Installable build for the phone: `dist/IMA-Trainer-1.16.1.apk`
([download the latest release](https://github.com/kengineerog/phonetrainerapp/releases/latest))
(release build, signed with APK
Signature Scheme v2, package `com.iqmax.ima`, version 1.16.1, versionCode 26, minSdk 29, native code for
`arm64-v8a` and `x86_64`). Copy it to the phone, allow install from unknown sources, and open it;
or run `adb install -r dist/IMA-Trainer-1.16.1.apk`. Version 1.0.1 and later check GitHub Releases
for updates inside the app (see Releases below). A phone that still runs 1.0.0 must install 1.0.1
(or a newer release) once by hand, because 1.0.0 has no updater. Uninstall any earlier debug IMA build first: a debug
APK is signed with a different key, so Android rejects the release APK as an update over it. The signing keystore and `keystore.properties`
are local files: keep them if you want future builds to install as updates over this one, and do
not share the passwords.

## Releases

APKs are published as GitHub Releases with a SHA-256 digest. The in-app updater reads the latest
release from `api.github.com/repos/kengineerog/phonetrainerapp/releases/latest`.

| Release | APK | Size | SHA-256 |
|---|---|---:|---|
| [v1.16.1](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.16.1) | `IMA-Trainer-1.16.1.apk` | 11,699,112 bytes | `4aa05d9717ac8572a80daef0487df3b37aaa39bf141d9a2766bfece9781999f7` |
| [v1.16.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.16.0) | `IMA-Trainer-1.16.0.apk` | 11,697,432 bytes | `e05fc52b1b6e0286ecea97eb0455c81022c69f4cc3efd9d63febd0364d66d44a` |
| [v1.15.1](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.15.1) | `IMA-Trainer-1.15.1.apk` | 11,695,652 bytes | `44ef772ff4f91f3ddaa40ca7192e4472225741fe366154ac6b29fe9b87e64dc3` |
| [v1.15.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.15.0) | `IMA-Trainer-1.15.0.apk` | 11,695,668 bytes | `7be2f38d0f395d1dad536c34554ce4907f393afb39717db05086fe83b11a0884` |
| [v1.14.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.14.0) | `IMA-Trainer-1.14.0.apk` | 11,694,752 bytes | `ce6a6b5479022982f3322d06e8c9b452b31fa07828db5dc45bf1cb7e4d22c414` |
| [v1.13.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.13.0) | `IMA-Trainer-1.13.0.apk` | 11,690,724 bytes | `eb39af5dc160527540be5d9076b2e7f9a55669a26060b2abba86204819ecc8e0` |
| [v1.12.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.12.0) | `IMA-Trainer-1.12.0.apk` | 11,691,108 bytes | `fae6155fba8e23b9b8256fdfb8530257a0df5be92077fc5a7433eacca231a931` |
| [v1.11.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.11.0) | `IMA-Trainer-1.11.0.apk` | 11,688,820 bytes | `81a5c5095591a0521c0cbe30a2d61368938b9a20f86042cdb7f64dc42b6e3453` |
| [v1.10.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.10.0) | `IMA-Trainer-1.10.0.apk` | 11,677,064 bytes | `4cc133883640f6223ede5b6e9296ee4a981cb7bbc3b5bc734b7f4f3d22c3aa9c` |
| [v1.9.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.9.0) | `IMA-Trainer-1.9.0.apk` | 11,631,296 bytes | `ad46f43ad1d595abd85f29b752576de8d201f2400ebee1e7a349580158684caf` |
| [v1.8.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.8.0) | `IMA-Trainer-1.8.0.apk` | 11,629,716 bytes | `e32091f9b510d8bcb5221c69f28d2e70f31f5eb44ed041092bebb53d83ebf6af` |
| [v1.7.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.7.0) | `IMA-Trainer-1.7.0.apk` | 11,627,428 bytes | `47622621d4aff842abab8819f4724e2fe4ed03182927a58711b466941e074d6c` |
| [v1.6.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.6.0) | `IMA-Trainer-1.6.0.apk` | 11,615,060 bytes | `910ae03ac9530df5e8ea45950a6a895d60aefda99f5d83e5e40708e4d24d4680` |
| [v1.5.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.5.0) | `IMA-Trainer-1.5.0.apk` | 11,603,532 bytes | `9fb69099db256af4375298225b79111ebcc2bb7c1e1b946de779aa2a8de6dd74` |
| [v1.4.1](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.4.1) | `IMA-Trainer-1.4.1.apk` | 11,597,064 bytes | `2c318f2a22fd6991c4c20adbd02da6e8905e58aa3b372fb7c895ff7768037d2a` |
| [v1.4.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.4.0) | `IMA-Trainer-1.4.0.apk` | 11,591,716 bytes | `06c076e0af3691ada8100e2d8e336c9d152a7a459507a778fb4f7cfee0765b77` |
| [v1.3.1](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.3.1) | `IMA-Trainer-1.3.1.apk` | 11,588,184 bytes | `5d62bef80b707a613bc8f0b11f35b000ce8bd925aaf1e1f67241e674c541f938` |
| [v1.3.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.3.0) | `IMA-Trainer-1.3.0.apk` | 11,583,648 bytes | `26a7ec0e654220716b71b9a52f930c487986e3e829b37deb49f0cd0171743b87` |
| [v1.2.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.2.0) | `IMA-Trainer-1.2.0.apk` | 11,577,532 bytes | `0cfab60973afa5c5490960e1efa7ba6424ef40251009448a4b245d32767285ba` |
| [v1.1.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.1.0) | `IMA-Trainer-1.1.0.apk` | 11,553,984 bytes | `b06a4fece944eb7f8f3298b7f0cccd227d1f763fd9feabc5e703d17a8eb69b53` |
| [v1.0.5](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.0.5) | `IMA-Trainer-1.0.5.apk` | 11,537,320 bytes | `789df50828780a6a9b0ec87d26f3558640e4b991e69f144a84d0f72af33c1036` |
| [v1.0.4](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.0.4) | `IMA-Trainer-1.0.4.apk` | 11,537,268 bytes | `6375656fab3ec0b8d04f3e54b5829ec77e84d8e374b443ae709f5ca6a82a2917` |
| [v1.0.3](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.0.3) | `IMA-Trainer-1.0.3.apk` | 11,511,660 bytes | `c7d230d966b885db974d963a054b56dd3ce07dea28f01853fa867e8ab68005e4` |
| [v1.0.2](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.0.2) | `IMA-Trainer-1.0.2.apk` | 11,508,572 bytes | `cc305cec3ce0ffa0cd3ca78191c5f617253c8ebdff1b2d424df6bbaadef9482f` |
| [v1.0.1](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.0.1) | `IMA-Trainer-1.0.1.apk` | 11,485,184 bytes | `10d8ae4b58e108b11d4017e5d48b4afead3f9143f4fc3dfa0304b133c377a447` |
| [v1.0.0](https://github.com/kengineerog/phonetrainerapp/releases/tag/v1.0.0) | `IMA-Trainer-1.0.0.apk` | 11,465,004 bytes | `d885d05564ed8aece429465c04a93e415cc0b51fcd5d5407c99d0927d120fe87` |

All twenty-six are signed with the same key (certificate SHA-256
`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`), so newer releases install as
updates over older ones and keep app data. Future releases must use the same key; Android rejects
an update signed with a different key. Version 1.0.0 has no updater, so a phone on 1.0.0 must
install 1.0.1 once by hand; later releases arrive in the app.

### Releasing a new version

Every update goes to GitHub as a Release with the APK asset, because the in-app updater reads the
latest Release. For a new version (for example 1.8.1):

1. Bump `versionCode` (increase it) and `versionName` in `app/build.gradle.kts`.
2. Build the signed release with `./gradlew assembleRelease` and copy
   `app/build/outputs/apk/release/app-release.apk` to `dist/IMA-Trainer-<version>.apk`. Remove the
   previous APK from `dist/` (it stays on its own Release).
3. Update the Releases table above with the version, size and `sha256sum` of the APK.
4. Commit and push `main` to `github.com/kengineerog/phonetrainerapp`.
5. Create a GitHub Release tagged `v<version>` on `main` and upload the APK as the asset, for
   example `gh release create v<version> dist/IMA-Trainer-<version>.apk --title "IMA Trainer <version>" --notes-file notes.md`.
   GitHub shows the asset's `sha256:` digest; the app verifies it during download.
6. Keep `keystore/ima-release.jks` and `keystore.properties` private and unchanged: an APK signed
   with another key is rejected as an update.
7. Check the release on a phone: Settings → App updates → Check now must offer the new version.

Desktop harness: `g++ -O2 -std=c++17 -I engine/include engine/src/{spec,optimizer,model,model_train,model_infer,checkpoint}.cpp engine/host/host_main.cpp -o ima_host`
or `cmake -S engine -B build/host -DIMA_BUILD_HOST=ON && cmake --build build/host`.

## Measured so far (real runs, not claims)

| Check | Result |
|---|---|
| Spec validation (host + emulator Dashboard) | 256,000,000 params, 32,000,000 payload bytes, Engram 64,000,000, all 8 component totals exact |
| Host micro-training, 8-token repeating toy pattern, 64-token chunks, IMA-Diode, 1 fixed cycle | next-token NLL ≈ 12.7–13.4 → **11.72** after 4 rounds (~300 steps); per-token ~165–190 ms on the desktop CPU used |
| Host checkpoint roundtrip | save + load + byte-identical 32 MB weights and 32 MB optimizer blobs |
| Tokenizer host CLI | trained 2,079-token BPE on 97 KB sample, roundtrip exact, 46,735 tokens encoded from 97 KB |
| Host adaptive-depth controller check (`ima_host ctrl 48 3`) | 3 rounds × 47 steps with adaptive depth: 12,141 of 250,000 controller bits changed from initialisation; `lossHalt` 0.0182 → 4.8e-5 → 0.080; avg cycles 3.96 → 4.0 |
| Emulator (x86_64 API 37, 4 cores, 2 GB, software GPU), 4 chunks × 16 tokens, adaptive depth | runs completed: before controller training 64 tokens at 3.59 and 4.13 tok/s (1.16 tok/s in the first heavily loaded run), flips 7,035,495; after controller training 64 tokens at 4.52 tok/s (221.4 ms/step), loss EMA 17.31 (next-token 12.87, MTP 6.72, halt 0.0071, ponder 1.0, scope 2.96, boundary 2.32), avg depth 4.0 cycles, 7,044,823 flips; checkpoint files written with `weights.bin` = 32,000,000 bytes, `lastNll` 13.4824 in `state.json`, `vocab.lock` sidecar = tokenizer lock hash |
| Emulator Checkpoints screen | lists per-run checkpoints with last NLL, last cycles, flips and vocab lock; Verify re-hashed `manifest.sha256` against all blobs and loaded the checkpoint; the loaded session then reported the restored 64 steps / 64 tokens from `state.json` |
| Emulator Datasets screen | inspected `HuggingFaceFW/fineweb` from the live HF API: revision/license card and real tree of 19,885 files with sizes and LFS sha256 markers; no download started automatically |
| Emulator Experiments screen | experiment 1 (Recurrent vs non-recurrent), 4 chunks × 16 tokens per arm, finished and saved `files/experiments/results.json`; Recurrent arm: next-token loss 12.67, avg cycles 3.80, 4.13 tok/s, 64 steps |
| GPU probe | run on device at runtime; Android 10 usually has no app-visible OpenCL |
| Emulator with a virtual SD card (512 MB, `public:253,80` mounted `0000-0000`, API 37), v1.0.2 | Settings → "Choose storage folder" → SDCARD → Documents → ALLOW reported `Storage target: microSD (SDCARD) · free 509.9 MB of 510.0 MB`; dataset `anezatra/dailydialog`, file `data/test-00000-of-00001.parquet` (315.6 KB) downloaded with `Download finished: 1/1 files verified → microSD (SDCARD)`; `adb shell ls` showed `/storage/0000-0000/Documents/ima/raw_anezatra_dailydialog/data_test-00000-of-00001.parquet` = 323,170 bytes; Vocabulary → Rescan listed `[microSD] data_test-00000-of-00001.parquet (315.6 KB)` and built from it: `Corpus exhausted: saved 3547 tokens — target 256,000 NOT reached (3275 merges)` (the 315.6 KB parquet is not a text corpus), lock hash `c8bb3ac445b5e825…`; Training → "Tokenize raw file…" listed the `[microSD]` raw file and wrote `/storage/0000-0000/Documents/ima/tokenized/data_test-00000-of-00001.par_83790.tokens` (1,168,664 bytes = 292,166 tokens, shown as `~292166 tokens`); Training from the `[microSD]` `.tokens` stream with 4 chunks × 16 tokens finished `State: done`, 64 tokens, 4/4 chunks, 2.94 tok/s (340.5 ms/step), loss EMA 17.03, next-token 12.63, checkpoint session `64 steps / 64 tokens`, vocab lock `c8bb3ac445b5e825…`; "Use internal storage" switched Settings to `Storage target: internal app storage`, the same download then reported `→ internal app storage` and wrote nothing to the SD card; re-picking the Documents folder restored the microSD target (508.5 MB free) |
| Emulator bug fix (v1.0.2) | "Build vocabulary" in 1.0.0/1.0.1 crashed with `UninitializedPropertyAccessException: lateinit property buildBtn has not been initialized`; `ScreensA.kt` now assigns `buildBtn` to the button; the rebuild above built a vocabulary from the microSD source without a crash |
| Emulator, v1.0.3 first build (`a582939c…`, versionCode 4) | Dashboard counted the SD token stream: `tokenized 1.1 MB` (before: `0 B`); Experiments token file pickers listed `[microSD] data_test-00000-of-00001.par_83790.tokens (292166 tokens)`; experiment 1 run on it with 2 chunks × 16 tokens finished `done`: Recurrent loss 16.8458 (next 12.6382, MTP 6.5584, 4.00 cycles, 3.230 tok/s) vs Non-recurrent loss 17.3978 (next 13.0819, MTP 6.6452, 0.00 cycles, 3.727 tok/s), file `data_test-00000-of-00001.par_83790.tokens`; Training → "Tokenize raw file…" from the `[microSD]` raw file again wrote `data_test-00000-of-00001.par_45262.tokens` (1,168,664 bytes) to `ima/tokenized/` on the card |
| Emulator, v1.0.3 release APK (`c7d230d9…`, versionCode 4) | rebuilt after adding a 5 s throttle for token-file rescans; after a restart, Experiments token file pickers listed `[microSD] data_test-00000-of-00001.par_45262.tokens (292166 tokens)` with no crash |
| Emulator, v1.0.4 build (`c75b47a7…`, versionCode 5, microSD data present) | Dashboard → `Quick` → Start reported `PROTOTYPE READY ✓`: reused `data_test-00000-of-00001.par_45262.tokens` (microSD, 292,166 tokens) and the existing 3,547-token vocabulary, trained 32 chunks × 16 = 512 tokens at 2.22 tok/s, loss EMA 18.707 (next-token 12.710), checkpoint `proto_1224_185250` (Checkpoints listed `PROTO_1224_185250 · VALID LAYOUT`, 512 steps / 512 tokens, NLL 11.7119), sample ("The "): `ilt` |
| Emulator, v1.0.4 build (`c75b47a7…`, fresh state after `pm clear`, internal storage) | Start downloaded `Trelis/tiny-shakespeare/input.txt` (1,115,394 bytes, saved as app external file `raw/Trelis_tiny-shakespeare/input.txt`), built an 11,262-token vocabulary (`target 256,000 not reached: corpus exhausted`), tokenized `auto_1224_190503.tokens` (480,812 tokens, internal), trained 32 chunks × 16 = 512 tokens at 3.52 tok/s, loss EMA 18.529 (next-token 12.012), saved `proto_1224_190503`, `PROTOTYPE READY ✓`; the sample output was blank, so the sample step now tries three prompts and shows token ids when no text decodes |
| Emulator, v1.0.4 release APK (`6375656f…`, versionCode 5) | installed over the internal data from the previous row (raw `input.txt`, 11,262-token vocabulary, `auto_1224_190503.tokens`); Stop after ~12 s showed `Last automatic run stopped: Training ended with state 'stopped' / Press Start to run again.` (Current session state `stopped`, 48 tokens); after a restart the card showed the saved state; a new Start run reported `PROTOTYPE READY ✓` with data `auto_1224_190503.tokens`, vocabulary `11,262 tokens (reused existing)`, token stream `auto_1224_190503.tokens (480,812 tokens, internal)`, 32 chunks × 16 = 512 tokens at 3.59 tok/s, loss EMA 18.529 (next-token 12.012), checkpoint `proto_1224_192229`, and sample ("The "): `no printable text: 1 tokens generated, ids [162103], stopped by boundary: true` with the note that the model predicts ids above the built vocabulary (11,262 of 256,000 ids) |
| Emulator, v1.0.5 release APK (`789df508…`, versionCode 6, raw file only) | fresh app state after `pm clear` with only `raw/Trelis_tiny-shakespeare/input.txt` (1,115,394 bytes) in app storage (no vocabulary, no token stream, no SAF folder): Start reused the raw file without a download (`data: input.txt`, no dataset label), built an 11,262-token vocabulary (`target 256,000 not reached: corpus exhausted`), tokenized `auto_1224_195847.tokens` (480,812 tokens, internal), trained 32 chunks × 16 = 512 tokens at 3.54 tok/s, loss EMA 18.529 (next-token 12.012), checkpoint `proto_1224_195848`, `PROTOTYPE READY ✓`, sample: `no printable text: tokens generated: 1, ids [162103], stopped by boundary: true`; with a manual Training-tab run active (`State: running`, 4 chunks), the card's Stop button showed the toast `No automatic run active` and the manual run went on to `State: done` |
| Emulator, v1.14.0 release APK (build 462 `ce6a6b54…`, versionCode 22) | installed over the v1.13.0 data (builds 459, 460 and 461 over it). Five Quick runs: Continue from `proto_1225_110754` (checkpoint `proto_1225_123854`, 512 tokens, 2.34 tok/s) → `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL 12.344 …`, history `#1 … eval 12.344` and `eval –` for older runs, Report `app: 1.14.0 (versionCode 22)`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`; fresh weights (`proto_1225_124759`, 2.28 tok/s) → `start: fresh weights`, `unseen: NLL 11.953 (17.24 bits/token) on 128 tokens after the trained part · uniform reference 12.453`, checks 7 / 7 passed, history 6 runs (`eval 11.953`, `eval 12.344`, older `eval –`); the `vs previous` line of that run lacked unseen NLL (fixed in build 460: `prevSummary` copies `evalNll`). Build 460 continue run (`proto_1225_125838`, 2.36 tok/s) → `vs previous Quick run (32 chunks): next-token loss +0.029 · loss EMA +0.191 · top-1 accuracy +0.6% · unseen NLL +0.391 · speed +0.07 tok/s`, checks 7 / 7 passed. Build 461 (before the review pass): Dashboard restored the saved Continue choice and the READY result; Settings `Installed: v1.14.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.14.0 (latest release: v1.13.0). / Last check: 2026-12-25 13:09:32`; Quick continue run (`proto_1225_131010`, 512 tokens, 2.29 tok/s) → `unseen: NLL 12.344 …`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.07 tok/s`, `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)` (`#1 … eval 12.344`, `#2 … eval 12.344`, `#3 … eval 11.953`, older `eval –`). Build 462 (final; shared `unseenSummary` helper, `unseen` check requires a finite positive NLL): Dashboard restored the saved Continue choice and the READY result; Settings `Installed: v1.14.0 … Up to date: v1.14.0 (latest release: v1.13.0). / Last check: 2026-12-25 13:29:38`; Quick continue run (`proto_1225_133019`, 512 tokens, 2.30 tok/s) → `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed +0.01 tok/s`, `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)` (`#1 … eval 12.344` `proto_1225_133019`, `#2 … eval 12.344`, `#3 … eval 12.344`). No app FATAL EXCEPTION. `gradle testDebugUnitTest` 9 tests, 0 failed. Not exercised: evaluation of an SAF/microSD stream, a stream ending at the trained part (`evalError`), an evaluator failure, the Dashboard display of a pre-v1.14 saved result (code review only). Published as release `v1.14.0` (id 497749523, tag and `main` at `2e1a7e8`); GitHub API `/releases/latest` showed tag `v1.14.0`, asset 11,694,752 bytes, digest `sha256:ce6a6b54…`; the in-app updater then reported `Up to date: v1.14.0 (latest release: v1.14.0).` (`Last check: 2026-12-25 13:39:45`) |
| Emulator, v1.13.0 release APK (build 458 `eb39af5d…`, versionCode 21) | installed over the v1.12.0 data (build 457 first, then build 458 over it); all eight tabs opened on both builds: Dashboard restored the saved choices (`Quick`, `Start: continue from a checkpoint`, `proto_1225_110754 · 512 tokens`) and the continued READY result (`start: continued from proto_1225_110754 (512 tokens trained before this run)`); Datasets `HUGGING FACE DATASET MANAGER` / `IMA DATASET CATALOGUE`, Inspect `Trelis/tiny-shakespeare` → `Configs (1): default`, `Splits (2): train, test`, `test.csv  116.4 KB  [git]  · default/test`, `input.txt  1.1 MB  [git]  · default/?`; Vocabulary `CONSTRUCT VOCABULARY (256,000 TOKENS)`; Training `Tokenize raw file…`; Hardware CPU topology (`possible 4 · online 4 / P-cores: [0,1] · E-cores: [2,3]`); Experiments `Q: Does shared recurrent depth improve loss per token?` and `[internal] input.txt_82186.tokens (480812 tokens)`; Checkpoints `PROTO_1225_114052 · VALID LAYOUT`, `PROTO_1225_110754 · VALID LAYOUT`; Settings update check `Installed: v1.13.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.13.0 (latest release: v1.12.0).` (before the release). No app FATAL EXCEPTION. `gradle testDebugUnitTest` 9 tests, 0 failed. Not exercised after the move: a training run, a dataset download, an experiment run, checkpoint import/export (unchanged code). Published as release `v1.13.0` (id 497694110, tag and `main` at `5e70827`); GitHub API `/releases/latest` showed tag `v1.13.0`, asset 11,690,724 bytes, digest `sha256:eb39af5d…`; the in-app updater then reported `Up to date: v1.13.0 (latest release: v1.13.0).` (`Last check: 2026-12-25 12:24:52`) |
| Emulator, v1.12.0 release APK (build 455 `fae6155f…`, versionCode 20) | installed over the v1.11.0 data (checkpoint `PROTO_1225_034336`, run history 2 runs): first Dashboard build after the upgrade showed `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: fresh weights`, `Latest valid: proto_1225_034336`; a fresh Quick run on build 454 finished READY with `AUTOMATIC CHECKS 6 / 6 passed` and saved `proto_1225_110754` (run history 3 runs); selected `Standard: 128 chunks × 16 tokens (2,048 tokens)`, `Start: continue from a checkpoint` and checkpoint `proto_1225_034336 · 512 tokens` (hint `Continue (chosen checkpoint): load proto_1225_034336 (512 tokens trained) first, …`): kept after a tab switch (Datasets → Dashboard), after `am force-stop com.iqmax.ima` + relaunch, and across font-scale 1.15 / 1.0 activity recreations; after deleting `PROTO_1225_034336` in Checkpoints the Dashboard showed `Latest valid: proto_1225_110754` (hint `Continue (latest valid checkpoint): load proto_1225_110754 …`) and that fallback survived a relaunch; `Start: fresh weights` survived a relaunch too. on build 455 the Dashboard restored that state and the restored `Quick` + `Continue` + chosen `proto_1225_110754` drove a Quick continued run: READY, `start: continued from proto_1225_110754 (512 tokens trained before this run)`, checkpoint `proto_1225_114052`, `AUTOMATIC CHECKS 6 / 6 passed`, run history 4 runs; afterwards the Continue spinner listed `proto_1225_114052 · 1,024 tokens` and `proto_1225_110754 · 512 tokens` and the Dashboard still showed the chosen `proto_1225_110754 · 512 tokens`. No app FATAL EXCEPTION. `gradle testDebugUnitTest` 9 tests, 0 failed. Not exercised: a fresh install (no saved keys), a saved Continue mode with no valid checkpoint, checkpoint lists with many entries. Published as release `v1.12.0` (id 497666836, tag and `main` at `4163fd6`); GitHub API `/releases/latest` showed tag `v1.12.0`, asset 11,691,108 bytes, digest `sha256:fae6155f…`; the in-app updater then reported `Up to date: v1.12.0 (latest release: v1.12.0).` (`Last check: 2026-12-25 11:49:08`) |
| Emulator, v1.11.0 release APK (build 453 `81a5c509…`, versionCode 19) | installed over the v1.10.0 state (checkpoint `PROTO_1225_034336`, vocabulary 11,262 tokens, old manifest entry for `input.txt` without config/split keys): `Trelis/tiny-shakespeare` → Inspect: dataset card `Configs (1): default`, `Splits (2): train, test`; file rows `test.csv  116.4 KB  [git]  · default/test`, `train.csv  1.2 MB  [git]  · default/train`, `input.txt  1.1 MB  [git]  · default/?`; `.gitignore`, `download.py`, `README.md`, `LICENSE`, `create_dataset.py`, `.gitattributes` have no tag (non-data files); selected `test.csv` → Download selected → `USE INTERNAL STORAGE` → `Download finished: 1/1 files verified → internal app storage.`; manifest text `· Trelis/tiny-shakespeare/input.txt [config/split unknown] — 1.1 MB — verified — unique` (old entry) and `· Trelis/tiny-shakespeare/test.csv [default/test] — 116.4 KB — verified — unique`; raw `test.csv` 119,222 bytes. `wikimedia/wikipedia` → Inspect: `Configs (323): 20231101.ab, 20231101.ace, 20231101.ady, 20231101.af … (+319 more)`, `Splits (1): train`; `FILES (557)`, rows `20231101.cr/train-00000-of-00001.parquet  35.2 KB  [LFS sha256]  · 20231101.cr/train` (no download). `allenai/dolma` → Inspect (datasets-server HTTP 501): `Configs: not reported by Hugging Face metadata`, `Splits: not reported by Hugging Face metadata`, `FILES (11)`. No app FATAL EXCEPTION. Host: `gradle testDebugUnitTest` → `ConfigSplitIndexTest` 9 tests, 0 failed; matching rules also mirrored in Python against live metadata for 5 datasets (tiny-shakespeare, codeparrot-clean, fineweb, wikipedia, dolma). Not exercised: SAF/microSD download with config/split, Automatic prototype fresh-state download, path matching for other datasets. Published as release `v1.11.0` (id 497627567, tag and `main` at `47caf83`); GitHub API `/releases/latest` showed tag `v1.11.0`, asset 11,688,820 bytes, digest `sha256:81a5c509…`; the in-app updater then reported `Up to date: v1.11.0 (latest release: v1.11.0).` (`Last check: 2026-12-25 10:57:48`) |
| Emulator, v1.10.0 release APK (build 43 `c0754503…`, build 44 `4cc13388…`, versionCode 18) | installed over the v1.9.0 state (checkpoint `PROTO_1225_034336`, vocabulary 11,262 tokens `69afe6f2…`, raw `input.txt` 1,115,394 bytes, no microSD folder); Training → "Tokenize raw file…" → `[internal] input.txt (1.1 MB)`: token picker `input.txt_83218.tokens (1.8 MB · ~480812 tokens)`, second run `input.txt_80669.tokens (1.8 MB · ~480812 tokens)` selected; Run control `State: idle · tokenized 479873 tokens · parallel, 4 threads, 1443 ms` (479,873 text tokens + 937 `<eos>` + `<bos>` + final `<eos>` = 480,812 ids = 1,923,248 bytes, same id count as the earlier single-thread stream `auto_1224_195847.tokens` from the same raw file and vocabulary). Build 44 (final APK): 3.2 MB raw file `big_shakespeare.txt` (3 × `input.txt`) → picker `big_shakespeare.txt_35035.tokens (5.5 MB · ~1442432 tokens)`, `State: idle · tokenized 1439619 tokens · parallel, 4 threads, 3344 ms` (1,439,619 text tokens + 2,811 `<eos>` + `<bos>` + final `<eos>` = 1,442,432 ids, four 1 MiB pieces); `input.txt` → picker `input.txt_82186.tokens (1.8 MB · ~480812 tokens)`, `tokenized 479873 tokens · parallel, 4 threads, 1311 ms`; training on the new stream (4 chunks × 16 tokens) `State: running` → `State: done`, checkpoint `RUN_1225_091941 · VALID LAYOUT` 64.1 MB (64 steps, last NLL 13.8365, flips 7049516) on build 43 and `RUN_1225_094709 · VALID LAYOUT` 64.1 MB (64 steps, last NLL 13.8365, vocab lock 69afe6f2…) on build 44, both deleted afterwards (only `PROTO_1225_034336` left); no app FATAL EXCEPTION. Host: `cargo test --release` 2 passed in 19.81 s (layout equals the Kotlin reference on a > 9 MiB input for code_domain false/true and 1/2/4 threads with per-piece progress; failed encode leaves no `.tmp`). Not exercised: Automatic prototype parallel branch (needs a fresh state with no token stream), SAF/microSD tokenization (unchanged), code-domain raw file on the emulator, cancel (none exists), physical phone. Published as release `v1.10.0` (id 497578043, tag and `main` at `f336aa5`); GitHub API `/releases/latest` showed tag `v1.10.0`, asset 11,677,064 bytes, digest `sha256:4cc13388…`; the in-app updater then reported `Up to date: v1.10.0 (latest release: v1.10.0).` (`Last check: 2026-12-25 09:54:57`) |
| Emulator, v1.9.0 release APK (build 40 `7eec732e…`, build 42 `ad46f43a…`, versionCode 17) | installed over the v1.8.0 state (checkpoint `proto_1225_034336`; SD file `import_new.zip`). Activity relaunch during export (font-scale change; logcat relaunch `Window{11e641d …} 1626ms`): the restored Checkpoints tab showed `export: writing ima_ckpt_proto_1225_034336.zip: 54.8 MB / 64.1 MB`, a tap on `Export .zip…` during the write opened no picker, final `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 16831 ms`, archive 67,224,461 bytes passed `unzip -t`. Relaunch during import (font-scale change): `import: imp_test_1225 · 64.1 MB · 8 files · 13300 ms` and card `IMP_TEST_1225 · VALID LAYOUT` on the restored tab. Night-mode relaunch (`cmd uimode night yes`; relaunch logged) during import: top stayed MainActivity at t=4.4 s, `Import .zip…` tapped at t=6.1 s opened no picker, dump showed `import: imp_test_1225 · 64.1 MB · 8 files · 10502 ms` with cards `IMP_TEST_1225` and `PROTO_1225_034336`, the same tap after the job opened the picker (the night-mode reset was issued while the picker was on top). Night-mode relaunch during export: tap on `Export .zip…` during the 9.2 s job opened no picker, `export: ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files · 9242 ms`, archive 67,224,389 bytes passed `unzip -t`, result stayed after the second relaunch. In-process duplicate: `import: failed — a checkpoint named imp_test_1225 already exists — delete it first` (t=4.7 s). `Verify`: `imp_test_1225: manifest + blobs verified, loaded`, 512 steps / 512 tokens. Cleanup: card deleted, SD files removed (Download empty, 504 MB free), night mode no, font_scale 1.0, `always_finish_activities` 0; no `FATAL EXCEPTION` from `com.iqmax.ima` (emulator: media provider killed for a background ANR on the dirsync SD card during heavy pushes, app killed with it, emulator rebooted with system-process ANRs; DocumentsUI Downloads root stale, SDCARD → Download used). Build 42 checks (night-mode relaunch): export relaunch logged 08:10:19.203, a second Export tap opened no picker, export result 12,979 ms stayed after the second relaunch 08:10:34.409, archive 67,224,461 bytes passed `unzip -t`; import relaunch logged 08:11:14.858, a second Import tap opened no picker, import result 7,555 ms on the restored screen with cards `IMP_TEST_1225` and `PROTO_1225_034336`, the Import tap opened the picker after the job; tab switch kept the `verify:` line and job results; `Verify` loaded `imp_test_1225`; an activity relaunch cleared only the `verify:` line; Export tap after the job opened the picker and cancel kept the status; duplicate import refused; no app FATAL EXCEPTION. Published as release `v1.9.0` (id 497496353, tag and `main` at `a006b61`; rebased on the user's `ef87f49` LICENSE and `76cb894` README heading commits after a non-fast-forward push was rejected); GitHub API `/releases/latest` showed tag `v1.9.0`, asset 11,631,296 bytes, digest `sha256:ad46f43a…`; the in-app updater then reported `Up to date: v1.9.0 (latest release: v1.9.0).` (`Last check: 2026-12-25 08:18:29`). Not exercised: recreation during export-failure path, a tab switch during a job, a job running while another tab is restored, process death during a worker |
| Emulator, v1.8.0 release APK (build 38 `2bc8b665…`, build 39 `e32091f9…`, versionCode 16) | Build 38: installed over the v1.7.0 state (checkpoint `proto_1225_034336`, 2-run history). Activity-recreation tests with a picker open: `am kill-all` killed the app process (pid 7583 / 9056 / 9306 / 9827 / 10735 → none) while DocumentsUI was on top. `Import .zip…` → `import_new.zip`: new process 9056, activity recreated on the Checkpoints tab, `import: imp_test_1225 · 64.1 MB · 8 files · 14181 ms`, cards `IMP_TEST_1225 · VALID LAYOUT` and `PROTO_1225_034336 · VALID LAYOUT`. `Export .zip…` on `imp_test_1225` → SAVE: new process 9306, Checkpoints tab, `export: writing ima_ckpt_imp_test_1225.zip: 59.9 MB / 64.1 MB` → `export: ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files · 10203 ms`; the file (67,224,389 bytes) was pulled, `unzip -t` reported `No errors detected`, 9 entries (folder + 8 files). Back in the import picker after a kill: new process 9506 recreated on Checkpoints with no import line, and a second `Import .zip…` opened the picker again. `Import text via SAF` (Vocabulary) with `note.txt`: new process 9827, source list `[imported] imported_1798207567179.txt (94 B)`. Settings → `Choose storage folder` tree picker (folder `ima180` created on the SD card): new process 10735, Settings tab restored, `Storage target: microSD (SDCARD) · free 345.4 MB of 510.0 MB / SAF root: content://com.android.externalstorage.documents/tree/0000-0000%3Aima180 / … ✓ Datasets and tokenized streams are written to microSD`; `Use internal storage` then showed `Storage target: internal app storage`. `settings put global always_finish_activities 1` did not destroy the activity on this emulator image (same activity record and screen state after the picker), so recreation was triggered by `am kill-all` and by `settings put system font_scale 1.2` (logcat `WindowManager: finishDrawing of relaunch: Window{… com.iqmax.ima/com.iqmax.ima.MainActivity} 1411ms`), after which the app stayed on the Settings tab (and again after font 1.0). Without recreation: Back in the import picker returned to Checkpoints, a second tap opened the picker again, and `import_dup.zip` failed with `import: failed — a checkpoint named proto_1225_034336 already exists — delete it first`; `Verify` on the imported card loaded it (`512 steps / 512 tokens`). The imported card was deleted and the test files and folder `ima180` were removed from the SD card (Download empty, 504 MB free); no new FATAL EXCEPTION. Build 39 (review-pass fixes: `failExport` also deletes the empty document when the checkpoint vanished after the picker; action names are `PickAction` constants with an `Unknown picker action` toast; screen index computed once): `import_new.zip` in-process → `import: imp_test_1225 · 64.1 MB · 8 files · 20763 ms`; process killed while the picker was open (`am kill-all` plus `am kill com.iqmax.ima` when needed) → `import_dup.zip`: new process 12908, Checkpoints tab, `import: failed — a checkpoint named proto_1225_034336 already exists — delete it first`; in-process export → `export: ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files · 10504 ms` (pulled, 67,224,389 bytes, `unzip -t` `No errors detected`); in-process cancel → Checkpoints with no new import line, second tap opened the picker again, duplicate failed at t≈6 s, `Verify` loaded `512 steps / 512 tokens`; process killed while the picker was open → Training `Import .tokens via SAF` → new process 13857, Training tab restored, token list `[internal] imported_1798209710703.tokens (128 B · ~32 tokens)`; process killed while the picker was open → Datasets `Storage folder (SAF)` → `ima180b` on the SD card → new process 14323, Datasets tab restored, `Target: microSD (SDCARD) · free 345.4 MB of 510.0 MB / SAF root: content://com.android.externalstorage.documents/tree/0000-0000%3Aima180b / manifest: 1 verified files · 1.1 MB · 0 duplicates`; `Use internal storage` back to internal; imported card deleted, test files and `ima180b` removed (Download empty, 504 MB free); no new FATAL EXCEPTION. Build 39 is the final APK. Published as release `v1.8.0` (id 497420952, tag and `main` at `5a21dd3`); GitHub API `/releases/latest` showed tag `v1.8.0`, asset 11,629,716 bytes, digest `sha256:e32091f9…`; the in-app updater then reported `Up to date: v1.8.0 (latest release: v1.8.0).` (`Last check: 2026-12-25 06:50:22`). Not exercised: Datasets download-dialog folder picker and its download continuation after a recreation, export when the checkpoint vanished while the picker was open (and the `(partial file removed)` text), an activity recreated while an import/export worker is running, and `always_finish_activities`-triggered destruction (it did not trigger on this emulator image) |
| Emulator, v1.7.0 release APK (build 36 `d2f2dcda…`, build 37 `47622621…`, versionCode 15) | Build 36: installed over the v1.6.0 state (checkpoint `proto_1225_034336`, 2-run history): the Checkpoints Actions card showed `Refresh` / `Save checkpoint now` / `Import .zip…`; `Import .zip…` opened the system document picker filtered to zip files on the emulator's SD card (test archives in Download); `import_dup.zip` (a copy of the exported `proto_1225_034336` archive) failed with `import: failed — a checkpoint named proto_1225_034336 already exists — delete it first`; `import_junk.zip` (`hello.txt`) failed with `unexpected archive entry: hello.txt`; `import_bad.zip` (same files, `state.json` changed by one byte) failed with `manifest mismatch: state.json`; after each failure the card list still showed only `PROTO_1225_034336 · VALID LAYOUT`; `import_new.zip` (deflated archive, top folder renamed to `imp_test_1225`) reported `import: imp_test_1225 · 64.1 MB · 8 files · 17098 ms` and the list then showed `IMP_TEST_1225 · VALID LAYOUT` and `PROTO_1225_034336 · VALID LAYOUT`; `Verify` on the imported card reported `verify: imp_test_1225: manifest + blobs verified, loaded` and the status line ended `engine: current session has 512 steps / 512 tokens`; the imported card was then deleted (`cards: PROTO_1225_034336 · VALID LAYOUT`); the intermediate `import: reading archive…` progress text was not captured in the UI dumps (they landed before or after the read); no FATAL EXCEPTION; test archives were removed from the SD card (Download empty again, 504 MB free). Build 35 failed to compile (missing `return` in `importZip`); build 36 was the first verified build. Build 37 (review-pass fixes: import enforces the engine's manifest format and blob sizes, `manifest.sha256` capped at 64 KB, existing name refused as soon as the top folder is read, unique temp folder, `Save checkpoint` label) returned `failed — manifest does not list optimizer.bin` for `import_partial.zip` (only `weights.bin`), `failed — bad manifest line: 9823348b…` for `import_badfmt.zip` (one-space manifest), `failed — weights.bin is 31999999 bytes, expected 32000000` for `import_short.zip`, `failed — manifest mismatch: state.json` for `import_bad.zip`, `failed — a checkpoint named proto_1225_034336 already exists — delete it first` for `import_dup.zip` (7 s, refused before extraction ended), and `import: imp_test_1225 · 64.1 MB · 8 files · 15958 ms` for `import_new.zip`; `Verify` loaded the imported checkpoint (`512 steps / 512 tokens`), it was then deleted; the Actions buttons were `Refresh` (66–365), `Save checkpoint` (382–681), `Import .zip…` (698–997) at y 965–1070 (the primary button bounds 956–1080, one line); no FATAL EXCEPTION. Build 37 is the final APK. Not exercised: path traversal, duplicate or truncated entries, a non-zip file, picker cancel, a magic mismatch, a manifest over 64 KB, and the `import: reading archive…` progress text in UI dumps; Settings → Check now after the release: `Installed: v1.7.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.7.0 (latest release: v1.7.0).`, `Last check: 2026-12-25 05:39:16` (GitHub API `/releases/latest`: release id 497361323, asset `IMA-Trainer-1.7.0.apk` 11,627,428 bytes, digest `sha256:47622621…`; README on main has the same hash and size) |
| Emulator, v1.6.0 release APK (`910ae03a…`, versionCode 14, build 34) | installed over the v1.5.0 state (checkpoints `proto_1225_033349` and `proto_1225_034336`, 2-run history, no manual check): on build 33 each Checkpoints card showed two button rows (`Load` / `Verify`, `Export .zip…` / `Delete`); `Export .zip…` opened the system save picker on the emulator's SD card with the name `ima_ckpt_proto_1225_034336.zip`; Back in the picker returned to Checkpoints (`exporting` reset) and a second `Export .zip…` opened the picker again; saving into Download showed `export: writing ima_ckpt_proto_1225_034336.zip: 186.1 KB / 64.1 MB` → `3.1 MB` → `49.3 MB` and the final `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 18168 ms`, still shown after Dashboard → Checkpoints; the file `/storage/0000-0000/Download/ima_ckpt_proto_1225_034336.zip` was 67,224,461 bytes (`adb pull` 9.9 MB/s), passed `unzip -t` (`No errors detected`), held the folder entry `proto_1225_034336/` plus 8 files (weights.bin and optimizer.bin 32,000,000 bytes each, kv.bin 3,096,576, engram_index.bin 125,008, optimizer_meta.bin 768, state.json 340, vocab.lock 65, manifest.sha256 476), and `sha256sum -c manifest.sha256` on the extracted files reported `OK` for all 6 entries; Settings → About read `Checkpoints → Export .zip writes a binary checkpoint (weights, optimizer, KV cache, manifest) as a zip archive for backup or a larger system; tokenized streams stay in the selected storage target.` Build 34 (review-pass fixes: directory listing re-checked before `ok`, one failure helper that reports whether the partial file was removed, list re-read on tap, cached engine session line) exported `proto_1225_034336` again: `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 20034 ms`, the pulled 67,224,461-byte archive passed `unzip -t` and all 6 manifest hashes; exporting a name that already existed in Download created `ima_ckpt_… (1).zip` without a prompt (no overwrite); deleting the second checkpoint while its zip was being written could not be timed before the write finished, and filling the SD card (`df` showed 12 MB, then 2.0 KB free) did not make an export fail, so the failure text, partial-file deletion and the `checkpoint changed during export` guard were not exercised on the emulator; no FATAL EXCEPTION. Build 32 failed to compile (a local `crc` was shadowed by `ZipEntry.crc`), build 33 was the first verified build and build 34 is the final APK. Settings → Check now after the release: `Installed: v1.6.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.6.0 (latest release: v1.6.0).`, `Last check: 2026-12-25 04:48:57`. Not exercised: export of an incomplete checkpoint (refused before the picker), a write failure, a checkpoint changed during export |
| Emulator, v1.5.0 release APK (`9fb69099…`, versionCode 13, build 31) | installed over the v1.4.1-based build 30 data (saved Quick result `proto_1225_024003`, 1-run history, saved manual check): Dashboard → `Report (view, copy, share)` opened the dialog `Automatic prototype report` with selectable text of 2,859 characters (header `app: 1.5.0 (versionCode 13) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64+arm64-v8a`; MODEL SPEC with parameters 256000000, payload 32000000 bytes, Engram 64000000, `valid: true`, the 8 components `ok` and `vocab 256000 hidden 768 heads 12×64`, identical to the Dashboard spec card; RESULT READY with the same lines as the card; `AUTOMATIC CHECKS (6 / 6 passed)`; `SAMPLES (best first)`; `LAST MANUAL CHECK (not part of the automatic result)`; `RUN HISTORY (newest first, 1 run)`); a new Quick run (checkpoint `proto_1225_032109`) gave a READY report of 2,959 characters with `RUN HISTORY (newest first, 2 runs)`; Copy → `KEYCODE_PASTE` into the Datasets search field pasted 2,959 characters equal to the dialog text except the `generated:` timestamp (the toast was not visible in the UI dump); Share → system share sheet `Sharing text` with the report preview and targets (Quick Share, Chrome, Gemini, Drive, Messages); Stop after 3 chunks → report `status: STOPPED` with `Last automatic run stopped: Training ended with state 'stopped'`, `progress: 3 chunks · 48 tokens · loss EMA 17.339 · next-token 13.107`, unchanged manual check and history; after `pm clear` (fresh state) the report (851 characters) showed only header, spec and `RESULT / No automatic prototype result is saved yet. Press Start on the Dashboard to make one.`; during a fresh Quick run the report showed `status: RUNNING`, `Run in progress at step: train`, `chunks 6 / 32 · 96 tokens · 1.98 tok/s · loss EMA 17.502 · next-token 12.870 · MTP 6.931 · ETA 3:29` and the previous 1-run history; that run completed (checkpoint `proto_1225_034336`, 6/6 checks) and its READY report (2,862 characters) listed 2 runs; no new FATAL EXCEPTION. Build 30 was the first build; a review pass then shared the spec formatter with the Dashboard, took non-ready detail from the saved result object and made the history section print every saved run; build 31 is the final APK; Settings → Check now after the release: `Installed: v1.5.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.5.0 (latest release: v1.5.0).`, `Last check: 2026-12-25 03:52:24`. Not exercised: report of an `error` or `interrupted` result, and a history with more than 6 runs |
| Emulator, v1.4.1 release APK (`2c318f2a…`, versionCode 12) | installed over the v1.4.0 data: Training, Vocabulary, Experiments and Hardware showed their loaded data on first open and after a tab switch (token stream `[internal] auto_1224_195847.tokens (1.8 MB · ~480812 tokens)`, raw source `[internal] input.txt (1.1 MB)`, experiment file A/B and description `Q: Does shared recurrent depth improve loss per token? …`, GPU card `selected backend: cpu / OpenCL loader: false … Vulkan loader: true …`; v1.4.0 showed `(no tokenized files yet)`, `(no raw text files found)`, `(none)` with no description and `Probing…`); "Tokenize raw file…" → `input.txt` created `input.txt_10615.tokens` (1.8 MB · ~480812 tokens) and the selection was kept by name across a tab switch; a 4-chunk manual Training run showed `State: running` with the token stream list after Dashboard → Training and wrote `run_1225_023331`, which Checkpoints listed and Verify loaded (`manifest + blobs verified, loaded`, 64 steps / 64 tokens); after `pm clear` (fresh state) Checkpoints showed `No checkpoints yet. Start a training run; checkpoints are written every N chunks and at the end.` on open and after Dashboard → Checkpoints; Quick fresh run from the fresh state: downloaded `input.txt`, built the 11,262-token vocabulary, tokenized `auto_1225_023957.tokens` (480,812 tokens), 32 chunks · 512 tokens of max 512 · 2.63 tok/s · 6170 ms/chunk, loss EMA 18.529, next-token 12.012, checkpoint `proto_1225_024003`, `AUTOMATIC CHECKS 6 / 6 passed`, `RUN HISTORY — newest first (1 run)`; Checkpoints then listed `PROTO_1225_024003 · VALID LAYOUT` (512 tokens, NLL 12.4196) and Verify loaded it (`512 steps / 512 tokens`); Training listed the new stream; no FATAL EXCEPTION; Settings → Check now after the release: `Up to date: v1.4.1 (latest release: v1.4.1).` (`Last check: 2026-12-25 02:48:35`) |
| Emulator, v1.4.0 release APK (`06c076e0…`, versionCode 11) | installed over the v1.3.1 data (saved continue result and 5-run history): the saved result rendered READY; under `Start: fresh weights` the checkpoint spinner was disabled and showed `Latest valid: proto_1225_005343`; the hint read `Continue (latest valid checkpoint): load proto_1225_005343 (512 tokens trained) first, …`. Start mode → `Start: continue from a checkpoint` enabled the selector; it listed `Latest valid: proto_1225_005343` plus 12 valid checkpoints (`proto_1225_005343 · 512 tokens`, `proto_1224_235410 · 7,968 tokens`, `proto_1224_235013 · 512 tokens`, `run_1224_233140 · 1,168 tokens`, `proto_1224_232712 · 1,024 tokens`, `proto_1224_232348 · 512 tokens`, `proto_1224_230457 · 512 tokens`, `proto_1224_230135 · 1,024 tokens`, `proto_1224_225802 · 512 tokens`, `proto_1224_221711 · 2,004 tokens`, `proto_1224_215348 · 2,004 tokens`, `proto_1224_204006 · 512 tokens`). Chose `proto_1224_232348 · 512 tokens`: the hint changed to `Continue (chosen checkpoint): load proto_1224_232348 (512 tokens trained) first, …`. Quick, continue with that chosen (older) checkpoint (checkpoint-name time 01:14:24, READY read at 01:17:50, `proto_1225_011424`): `start: continued from proto_1224_232348 (512 tokens trained before this run)` (not the latest `proto_1225_005343`), 32 chunks · 512 tokens of max 512 · 3.03 tok/s · 5337 ms/chunk, loss EMA 18.719 (next-token 12.041, MTP 8.461, ACL scope 6.437, boundary 5.517, halt 0.913, ponder 0.578), top-1 2.1% / MTP 0.0% / scope 0.4% / boundary 0.0% / Engram hit 43.8%, 2.31 cycles, flip rate 1.11e-03, Engram confidence 0.434, `vs previous Quick run (32 chunks): next-token loss +0.029 · loss EMA +0.191 · top-1 accuracy +0.6% · speed +0.24 tok/s`, `AUTOMATIC CHECKS 6 / 6 passed` (training 32 / 32 chunks · 512 tokens of max 512; checkpoint `proto_1225_011424` · 64.1 MB · weights 32,000,000 B + manifest ok; mask 3 / 3; samples 3 / 3 readable); `RUN HISTORY — newest first (5 runs)` showed `#1 12-25 01:17 · Quick 32 chunks · from proto_1224_232348 (512 tokens before)` / `512 tokens · EMA 18.719 · next 12.041 · top-1 2.1%` / `3.03 tok/s · proto_1225_011424`, then #2 Quick fresh (`proto_1225_005343`), #3 Long fresh and two older runs. After the run the selector still showed the chosen `proto_1224_232348 · 512 tokens` and the hint stayed on it; reopening the list showed the new `Latest valid: proto_1225_011424` and `proto_1225_011424 · 1,024 tokens` at the top. Chose `Latest valid: proto_1225_011424`: the hint changed to `Continue (latest valid checkpoint): load proto_1225_011424 (1,024 tokens trained) first, …`. Back to `Start: fresh weights`: the selector was disabled (dimmed) and the hint returned to the latest-valid text; no crash in logcat. Not exercised: a chosen checkpoint that becomes invalid or is deleted before Start (`The chosen checkpoint … is not valid or no longer exists…`), the vocabulary-lock mismatch error with a chosen checkpoint, and the `Latest valid` Continue path on this build (unchanged code, verified on v1.3.0 and v1.3.1). Final build after the test fix (`06c076e0…`): installed over the data; Dashboard → Training → Dashboard kept the READY card with `AUTOMATIC CHECKS 6 / 6 passed`, the 5-run history and the sample rows (before the fix they were missing after a tab switch); switching to Continue and opening the selector listed `Latest valid: proto_1225_011424` plus the valid checkpoints again. Chose `proto_1224_232348 · 512 tokens` again and ran Quick, continue (checkpoint-name time 01:43:05, READY read at 01:46:33, `proto_1225_014305`): `start: continued from proto_1224_232348 (512 tokens trained before this run)`, 32 chunks · 512 tokens of max 512 · 3.01 tok/s · 5408 ms/chunk, the same deterministic values as the earlier run from that base (loss EMA 18.719, next-token 12.041, MTP 8.461, scope 6.437, boundary 5.517, halt 0.913, ponder 0.578, top-1 2.1%, Engram hit 43.8%, 2.31 cycles, confidence 0.434), `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · speed −0.02 tok/s`, 6/6 checks; `RUN HISTORY — newest first (6 runs)` showed the new run (#1, `proto_1225_014305`), the earlier continue run from the same base (#2), the Quick fresh run (#3), the Long run (#4) and two older runs; samples 3/3 readable (best: 3 tokens, readable chars 12, boundary stop true); app process stayed alive, no `FATAL EXCEPTION`; Settings → Check now after the release: `Up to date: v1.4.0 (latest release: v1.4.0).` (`Last check: 2026-12-25 01:50:04`), and the GitHub API `/releases/latest` returned tag `v1.4.0` with asset digest `sha256:06c076e0…` |
| Emulator, v1.3.1 release APK (`5d62bef8…`, versionCode 10) | installed over the v1.3.0 data: saved continue result rendered READY and `RUN HISTORY — newest first (1 run)` showed the seeded entry for it (start `from proto_1224_232348 (512 tokens before)`). Quick, fresh (default; checkpoint-name time 23:50:13, READY at 23:53:18, `proto_1224_235013`): `start: fresh weights`, 32 chunks · 512 tokens of max 512 · 3.28 tok/s · 4918 ms/chunk, loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder 0.788), top-1 1.6% / MTP 0.0% / scope 1.0% / boundary 1.0% / Engram hit 10.0%, 3.53 cycles, flip rate 1.11e-03, Engram confidence 0.499, `vs previous Quick run (32 chunks): next-token loss −0.056 · loss EMA −0.229 · top-1 accuracy +0.2% · speed −0.06 tok/s`, 6/6 checks; `RUN HISTORY — newest first (2 runs)` then showed `#1 12-24 23:52 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 18.529 · next 12.012 · top-1 1.6%` / `3.28 tok/s · proto_1224_235013` and the seeded `#2` continue run. Long, fresh (checkpoint-name time 23:54:10, READY at 00:38:37, `proto_1224_235410`, about 44 min): `start: fresh weights (same deterministic start every run)`, 512 chunks · 7,968 tokens of max 8,192 (chunks stop at EOS) · 3.01 tok/s · 5171 ms/chunk, loss EMA 18.759 (next-token 11.999, MTP 8.458, ACL scope 6.842, boundary 5.522, halt 0.919, ponder 0.593), top-1 1.7% / MTP 0.0% / scope 0.9% / boundary 0.2% / Engram hit 16.8%, 2.48 cycles, flip rate 1.12e-03, Engram confidence 0.505, `vs previous Quick run (32 chunks): next-token loss −0.013 · loss EMA +0.230 · top-1 accuracy +0.2% · speed −0.27 tok/s`, `AUTOMATIC CHECKS 6 / 6 passed` (training 512 / 512 chunks · 7,968 tokens of max 8,192; checkpoint 64.1 MB · weights 32,000,000 B + manifest ok; mask 3 / 3; samples 3 / 3 readable); samples best first: `The ` → `Wherein` ×15 (15 tokens, readable 105, boundary stop true), `All:\n` → `Wherein` ×15 (105, boundary stop true), `First Citizen:\n` → `ileebbDuke` + `Wherein` ×11 (14 tokens, readable 87, boundary stop true), all ids inside mask [16, 11262); `RUN HISTORY — newest first (3 runs)` showed the Long run (#1), the Quick fresh run (#2) and the Quick continue run (#3). The Long samples repeat one word; the loss stays near the uniform-guess value. Final build after the audit fixes (history file already present): history reloaded as 3 runs; Quick, fresh again (checkpoint-name time 00:53:43, READY read at 00:57:24, `proto_1225_005343`): 2.80 tok/s · 5815 ms/chunk, same deterministic values as the earlier Quick fresh runs (loss EMA 18.529, next-token 12.012, top-1 1.6%, 3.53 cycles, Engram confidence 0.499), `vs previous Long run (512 chunks): next-token loss +0.013 · loss EMA −0.230 · top-1 accuracy −0.2% · speed −0.22 tok/s`, 6/6 checks; samples best first: `mantlebegaccusationAEdiles` (4 tokens, readable 26, boundary stop true), `accusationAEdiles` (2 tokens, readable 17, boundary stop true), `AEdiles` (1 token, readable 7, boundary stop true); `RUN HISTORY — newest first (4 runs)` showed the new Quick run (#1), the Long run (#2), the earlier Quick fresh run (#3) and the Quick continue run (#4); Settings → Check now after the release: `Up to date: v1.3.1 (latest release: v1.3.1).` Not exercised: the seed-persist change (history file missing, next run stopped/error; the emulator build is not rootable, so the history file could not be removed), a stopped or error run appending nothing |
| Emulator, v1.3.0 final APK after the audit fixes (`26a7ec0e…`, versionCode 9) | installed over the first v1.3.0 run data: the saved Quick result rendered READY; the hint named `load proto_1224_230457 (512 tokens trained)`. Quick, fresh (default; checkpoint-name time 23:23:48, READY at 23:26:55, `proto_1224_232348`): `start: fresh weights (same deterministic start every run)`, 32 chunks · 512 tokens of max 512 · 3.14 tok/s · 5144 ms/chunk, loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder 0.788), top-1 1.6% / MTP 0.0% / scope 1.0% / boundary 1.0% / Engram hit 10.0%, 3.53 cycles, flip rate 1.11e-03, Engram confidence 0.499, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · speed −0.15 tok/s`, 6/6 checks. Quick, continue (checkpoint-name time 23:27:12, READY at 23:30:18, `proto_1224_232712`): `start: continued from proto_1224_232348 (512 tokens trained before this run)`, 32 chunks · 512 tokens of max 512 · 3.34 tok/s · 4869 ms/chunk, loss EMA 18.757 (next-token 12.069, MTP 8.403, scope 6.286, boundary 5.873, halt 0.889, ponder 0.566), top-1 1.4% / scope 0.6% / boundary 0.0% / Engram hit 43.8%, 2.31 cycles, confidence 0.557, `vs previous Quick run (32 chunks): next-token loss +0.056 · loss EMA +0.229 · top-1 accuracy −0.2% · speed +0.20 tok/s`, 6/6 checks; hint then showed 1,024 trained tokens. Training guard: a manual Training-tab run (40 chunks) was active (state running, 3 / 40 chunks) when Dashboard → Save checkpoint was pressed; the toast showed `Save failed: A training run is active. Wait for it to end or stop it first.`, the app stayed alive and the run went on; the manual run was then stopped and its foreground service ended. Hardware screen not re-opened on this build (scheduler section was opened on the first v1.3.0 build: topology and `active profile: balanced` rendered through `Engine.schedulerJson()`; the benchmark button was not pressed) |
| Emulator, v1.3.0 first build before the audit fixes (`a4f15686…`, versionCode 9) | installed over the v1.2.0 state (saved Standard result and `proto_1224_221711`): the saved result rendered READY with `AUTOMATIC CHECKS 6 / 6 passed` and no `start:` line (the field is new in 1.3.0); the new start-mode spinner showed `Start: fresh weights` and the hint named `load proto_1224_221711 (2004 tokens trained)`. Quick, fresh (default; checkpoint-name time 22:58:02, READY at 23:00:57, checkpoint `proto_1224_225802`): `start: fresh weights (same deterministic start every run)`, 32 chunks · 512 tokens of max 512 · 3.24 tok/s · 4999 ms/chunk, loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder 0.788), top-1 1.6% / MTP 0.0% / scope 1.0% / boundary 1.0% / Engram hit 10.0%, 3.53 cycles, flip rate 1.11e-03, Engram confidence 0.499, `vs previous Standard run (128 chunks): next-token loss +0.081 · loss EMA −0.309 · top-1 accuracy −0.2% · speed +0.07 tok/s`, 6/6 checks — the loss and accuracy values equal the fresh-process v1.1.0 Quick baseline (same seed, same stream). Quick, continue from latest checkpoint (checkpoint-name time 23:01:35, READY at 23:04:15, checkpoint `proto_1224_230135`): `start: continued from proto_1224_225802 (512 tokens trained before this run)`, 32 chunks · 512 tokens of max 512 · 3.32 tok/s · 4878 ms/chunk, loss EMA 18.757 (next-token 12.069, MTP 8.403, scope 6.286, boundary 5.873, halt 0.889, ponder 0.566), top-1 1.4% / scope 0.6% / boundary 0.0% / Engram hit 43.8%, 2.31 cycles, confidence 0.557, `vs previous Quick run (32 chunks): next-token loss +0.056 · loss EMA +0.229 · top-1 accuracy −0.2% · speed +0.08 tok/s`, 6/6 checks; the hint then named `proto_1224_230135 (1024 tokens trained)` (512 + 512 processed by the model). More steps on the same slice did not lower the loss in this check. Quick, fresh again after the trained session (READY at 23:08:07, checkpoint `proto_1224_230457`): `start: fresh weights`, 32 chunks · 512 tokens of max 512 · 3.29 tok/s · 4901 ms/chunk, loss EMA 18.529 / next-token 12.012 / MTP 8.406 / scope 5.957 / boundary 5.244 / halt 1.155 / ponder 0.788, top-1 1.6% / MTP 0.0% / scope 1.0% / boundary 1.0% / Engram hit 10.0%, 3.53 cycles, confidence 0.499 — identical to the first fresh run, so the reset replaces a trained session with the same fresh weights; `vs previous Quick run (32 chunks): next-token loss −0.056 · loss EMA −0.229 · top-1 accuracy +0.2% · speed −0.03 tok/s`, 6/6 checks. Not exercised: Continue with no valid checkpoint, Continue with a vocabulary-lock mismatch (error paths in code) |
| Emulator, v1.2.0 build before the audit fix (versionCode 8) | installed over v1.1.0 data (internal raw `input.txt`, 11,262-token vocabulary, `auto_1224_195847.tokens`): the saved v1.1.0 Quick result rendered with the compatibility path (BEST `"First Citizen:\n"` `mantlebegaccusationAEdiles` · 4 tokens · mask [16, 11262) · readable chars 26 · boundary stop; #2 `accusationAEdiles` (17); #3 `AEdiles` (7); note "saved by v1.1.0, mask not re-checked"); Standard run #1 (fresh process started 21:53:49, READY read 22:05:12): 128 chunks · 2,004 tokens of max 2,048 (chunks stop at EOS) · 3.05 tok/s · 5156 ms/chunk, loss EMA 18.837 (next-token 11.932, MTP 8.450, ACL scope 7.425, boundary 5.697, halt 0.892, ponder 0.602), top-1 1.8% / MTP 0.0% / scope 1.0% / boundary 0.3% / Engram hit 13.1%, 2.70 cycles, flip rate 1.11e-03, Engram confidence 0.449, checkpoint `proto_1224_215348`; comparison line `vs previous Quick run (32 chunks): next-token loss −0.081 · loss EMA +0.309 · top-1 accuracy +0.2% · speed −0.42 tok/s` (Quick baseline: 32 chunks · 512 tokens · 3.47 tok/s · loss EMA 18.529 · next-token 12.012 · top-1 1.6% · boundary 1.0%); samples best first: `"All:\n"` → `esarfold         unless` (24 tokens, readable 14), `"The "` → `abhor Mercutio` (24 tokens, 13), `"First Citizen:\n"` → `Mercutio` (24 tokens, 8), all ids inside mask [16, 11262), boundary stop false; checks 5/6 (the new training check wrongly required exactly 2,048 tokens; fixed); manual check while training: `Error: A training run is active. Wait for it to end, then check.`; on READY: prompt `The ` → `abhor Mercutio` (same as sample #2), 24 tokens, first ids 48, all ids inside, 1300 ms; Training tab: causal card visible, probe `The quick brown fox` → 8 tokens id 48, vocab mask [16, 11262), all ids inside mask true, 1269 ms |
| Emulator, v1.2.0 final APK after the audit fix (`0cfab609…`, versionCode 8) | Standard run #2 (fixed check, fresh process started 22:17:11, READY read 22:28:14): 128 chunks · 2,004 tokens of max 2,048 · 3.17 tok/s · 4954 ms/chunk, same deterministic losses and accuracies (EMA 18.837, next-token 11.932, top-1 1.8%, boundary 0.3%, Engram hit 13.1%), checkpoint `proto_1224_221711`, `AUTOMATIC CHECKS 6 / 6 passed`, comparison line `vs previous Standard run (128 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · speed +0.12 tok/s`, same three sample texts (all ids inside mask, readable 14/13/8); fresh-process manual check (force-stop, relaunch): `session: loaded checkpoint proto_1224_221711`, prompt `The ` → `abhor Mercutio`, 24 tokens, all 24 ids shown (48 × 18, 4029, 48, 2941, 48), mask [16, 11262), all ids inside true, readable 13, 1054 ms; refactored Training probe: 8 tokens id 48, vocab mask [16, 11262), all ids inside mask true, 1057 ms |
| Emulator, v1.1.0 release APK (`b06a4fec…`, versionCode 7) | installed over the 1.0.5 state (internal raw `input.txt`, 11,262-token vocabulary, `auto_1224_195847.tokens`): a saved state rendered with the new card (STOPPED chip with partial progress and a partial curve, READY chip, sample box; `–` for fields an old file lacks); Start on Quick showed the RUNNING chip, progress bar (7/32 filled), `chunks 7 / 32 · 112 tokens · 3.35 tok/s · loss EMA 17.639 · next-token 12.873 · MTP 6.969 · ETA 1:59` and the live next-token loss curve (13.273 → 11.822); the run finished READY: 32 chunks × 16 = 512 tokens at 3.47 tok/s · 4656 ms/chunk, loss EMA 18.529 (next-token 12.012, MTP 8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder 0.788), accuracy top-1 1.6% / MTP top-1 0.0% / scope 1.0% / boundary 1.0% / Engram hit 10.0%, 3.53 cycles, flip rate 1.11e-03, Engram confidence 0.499, checkpoint `proto_1224_204006`; sample box (`prompt: "First Citizen:\n"`): `mantlebegaccusationAEdiles` · `4 tokens · mask [16, 11262) · stopped by boundary: true`; Training tab showed the new loss EMA total-loss curve beside the next-token curve, depth and scope histograms, and the generation probe with prompt `The quick brown fox` returned `tokens: 48` inside `vocab mask: [16, 11262) (byte tokens + merges)`, `draft checks: 1 · accepted: 0`, `stopped by boundary: true · 860 ms` |
| Emulator in-app update flow | v1.0.0 build with the updater: Check now reported `Up to date: v1.0.0 (latest release: v1.0.0)`; after `v1.0.1` was published, Check now auto-downloaded `IMA-Trainer-1.0.1.apk` (11.0 MB) and reported `SHA-256 verified`; notification `IMA Trainer update v1.0.1 downloaded` posted; Install opened the system "Install unknown apps" screen; after allowing it, the package installer asked `Update this app?` and Play Protect asked `Install without scanning`; the update installed (`versionCode=2`, `versionName=1.0.1`) and the next start reported `Up to date: v1.0.1 (latest release: v1.0.1)`; starting the app with the notification extra (`open_tab=7`) opened the Settings tab |
| Emulator, v1.15.0 release APK (build 464 `7be2f38d…`, versionCode 23) | installed over the v1.14.0 data (9 saved runs, 7 checkpoints, saved choices). Dashboard at launch restored `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: continue from a checkpoint` and `proto_1225_110754 · 512 tokens`, and showed the saved READY result `proto_1225_133019` with `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed`, `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL 12.344 …`, and `RUN HISTORY — newest first (6 runs)` with `#1 12-25 13:34 … eval 12.344 … proto_1225_133019`. Report dialog (`Report (view, copy, share)`): `IMA Trainer — automatic prototype report`, `app: 1.15.0 (versionCode 23) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64+arm64-v8a`, `MODEL SPEC (reported by the engine)`, `status: READY`, `budget: Quick (32 chunks)`, `unseen: NLL 12.344 …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `RUN HISTORY (newest first, 9 runs)` (`#1 12-25 13:34 …`, `#2 12-25 13:14 …`); closed with BACK. Settings: `Installed: v1.15.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.15.0 (latest release: v1.14.0). / Last check: 2026-12-25 13:59:37`. Quick run, Continue from `proto_1225_110754` (246 s): checkpoint `proto_1225_140008`, `32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.39 tok/s · 6776 ms/chunk`, `unseen: NLL 12.344 …`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed +0.09 tok/s`, `AUTOMATIC CHECKS  7 / 7 passed` (data, vocabulary, training, checkpoint, unseen, mask, samples), `RUN HISTORY — newest first (6 runs)` (`#1 12-25 14:04 … eval 12.344 … 2.39 tok/s · proto_1225_140008`). Manual check after a relaunch (`Check now`, prompt left empty): the report showed `LAST MANUAL CHECK (not part of the automatic result)`, `prompt: "The " · session: loaded checkpoint proto_1225_140008`, `text: "MIRANavofast" · 3 tokens · readable 12 · all ids inside true · stopped by boundary true`. No app FATAL EXCEPTION. Not exercised: the pipeline branches the v1.15.0 move did not touch (download, vocabulary build, tokenization, SAF paths), the inline manual-check box text, and a physical phone. The build log had one compiler warning (`Condition is always 'true'` in `findTokenStream`), fixed in v1.15.1. Published as release `v1.15.0` (id 497772435, tag and `main` at `6735a37`); GitHub API `/releases/latest` showed tag `v1.15.0`, asset 11,695,668 bytes, digest `sha256:7be2f38d…`; the in-app updater then reported `Up to date: v1.15.0 (latest release: v1.15.0).` (`Last check: 2026-12-25 14:10:40`) |
| Emulator, v1.15.1 release APK (build 465 `44ef772f…`, versionCode 24) | installed over the build 464 data. Dashboard: `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL 12.344 …`, `✓ mask: …`, `✓ samples: …`, `RUN HISTORY — newest first (6 runs)` (`#1 12-25 14:04 … eval 12.344 … proto_1225_140008`). Report dialog: `app: 1.15.1 (versionCode 24) · package com.iqmax.ima`, `status: READY`, unseen line, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `LAST MANUAL CHECK (not part of the automatic result)`, `RUN HISTORY (newest first, 10 runs)`; closed with BACK. Settings: `Installed: v1.15.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.15.1 (latest release: v1.15.0). / Last check: 2026-12-25 14:27:11`. Build log: 0 compiler warnings (`grep -c '^w: '` = 0). Not exercised: no new Quick run (only the removed dead `d.uri != null` SAF-path condition changed in the pipeline); the report dialog button labels; the build 464 "not exercised" list stays open; no physical phone. Published as release `v1.15.1` (id 497787574, tag and `main` at `62a79f8`); GitHub API `/releases/latest` showed tag `v1.15.1`, asset 11,695,652 bytes, digest `sha256:44ef772f…`; the in-app updater then reported `Up to date: v1.15.1 (latest release: v1.15.1).` (`Last check: 2026-12-25 14:31:41`) |
| Emulator, v1.16.0 release APK (build 466 `e05fc52b…`, versionCode 25) | installed over the build 465 data. Host tests: `PrototypeTextTest` 24 tests + `ConfigSplitIndexTest` 9 tests, 0 failed; build log: 0 compiler warnings. Dashboard restored the saved READY result (`start: continued from proto_1225_110754 (512 tokens trained before this run)`), `AUTOMATIC CHECKS  7 / 7 passed`, `RUN HISTORY — newest first (6 runs)`. Report dialog: `app: 1.16.0 (versionCode 25) · package com.iqmax.ima`, `status: READY`, the unseen line, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `LAST MANUAL CHECK (not part of the automatic result)`, `RUN HISTORY (newest first, 10 runs)`; closed with BACK. Quick run (continued from `proto_1225_110754`, 261 s): `READY`, `32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.29 tok/s · 7112 ms/chunk`, checkpoint `proto_1225_144823`, `vs previous Quick run (32 chunks): … speed −0.10 tok/s`, checks 7/7, history `#1  12-25 14:52 · Quick 32 chunks · from proto_1225_110754 (512 tokens before) / 512 tokens · EMA 18.719 · next 12.041 · top-1 2.1% · eval 12.344 / 2.29 tok/s · proto_1225_144823`. Settings: `Installed: v1.16.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.16.0 (latest release: v1.15.1). / Last check: 2026-12-25 14:46:38`. Not exercised: a fresh-weights run on the emulator with the new layers (the Quick run continued from a checkpoint; the fresh path calls the same store and format functions), the report of an `error` or `interrupted` result, the report dialog button labels, no physical phone. Published as release `v1.16.0` (id 497805293, tag and `main` at `487d98d`); GitHub API `/releases/latest` showed tag `v1.16.0`, asset 11,697,432 bytes, digest `sha256:e05fc52b…`; the in-app updater then reported `Up to date: v1.16.0 (latest release: v1.16.0).` (`Last check: 2026-12-25 14:56:42`) |
| Emulator, v1.16.1 release APK (build 467 `4aa05d97…`, versionCode 26) | installed over the build 466 data. Host tests: `ConfigSplitIndexTest` 9 + `PrototypeTextTest` 24 + `PrototypeStoreTest` 10 = 43 tests, 0 failed; build log: 0 compiler warnings. Dashboard restored the saved READY result (`start: continued from proto_1225_110754 (512 tokens trained before this run)`, checkpoint `proto_1225_144823`), checks 7/7, `RUN HISTORY — newest first (6 runs)`; report dialog `app: 1.16.1 (versionCode 26)`, `status: READY`, unseen line, checks 7/7, `LAST MANUAL CHECK`, `RUN HISTORY (newest first, 11 runs)`. Fresh-weights Quick run (spinner switched to `Start: fresh weights`, 263 s): `READY`, `start: fresh weights (same deterministic start every run)`, `32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.13 tok/s · 7605 ms/chunk`, `loss: EMA 18.529 · next-token 12.012 · MTP 8.406`, `accuracy: top-1 1.6%`, `depth: 3.53 cycles`, checkpoint `proto_1225_151401`, `unseen: NLL 11.953 (17.24 bits/token) …`, `vs previous Quick run (32 chunks): next-token loss −0.029 · loss EMA −0.191 · top-1 accuracy −0.6% · unseen NLL −0.391 · speed −0.16 tok/s`, checks 7/7, history `#1  12-25 15:18 · Quick 32 chunks · fresh weights / 512 tokens · EMA 18.529 · next 12.012 · top-1 1.6% · eval 11.953 / 2.13 tok/s · proto_1225_151401`; no app FATAL EXCEPTION. Settings: `Installed: v1.16.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.16.1 (latest release: v1.16.0). / Last check: 2026-12-25 15:13:35`. Not exercised: a manual check on build 467 (`saveManualCheck` covered by the host test only), the report of an `error` or `interrupted` result, the report dialog button labels, no physical phone. Published as release `v1.16.1` (id 497822905, tag and `main` at `97ca626`); GitHub API `/releases/latest` showed tag `v1.16.1`, asset 11,699,112 bytes, digest `sha256:4aa05d97…`; the in-app updater then reported `Up to date: v1.16.1 (latest release: v1.16.1).` (`Last check: 2026-12-25 15:21:57`) |

No physical Redmi Note 7 Pro was connected during this build. Run `bash tools/device_probe.sh` with
the phone attached (USB debugging) to capture its real topology, thermal zones, storage and GPU
loader availability; the app repeats the same discovery at runtime.

## Known limits

* Full 256B-token pretraining cannot complete on a phone. At the emulator's best measured 4.52 tok/s,
  256B tokens would take ~1,800 years of continuous compute (longer under load); the Settings screen computes this
  estimate from the device's own last measured throughput.
* The automatic prototype (Dashboard → Start) needs a network connection only when no token
  stream and no raw file exist (it then downloads the 1.1 MB Tiny Shakespeare text from Hugging
  Face). Quick (about 512 token steps), Standard (about 2,048) and Long (about 8,192) are tiny
  budgets: the checkpoint is valid and generation runs, but the loss stays high and the sample text
  is short gibberish. A chunk stops at an EOS token, so the trained token count can be slightly
  below chunks × chunk size (2,004 of 2,048 in the Standard run). Generation in the app is masked
  to the built vocabulary (byte tokens and learned merges), so the picked ids always decode to
  text; ids above the vocabulary and special ids 0–15 are never picked. The sample box shows all
  three completions best first, the automatic checks verify data, vocabulary, training, checkpoint,
  unseen (when the stream has tokens after the trained part), mask and samples, and the manual check
  in the card makes one masked completion with a typed
  prompt (it is refused while a training run is active). If the app is closed during a run, the
  next start shows the state `interrupted`.
* In-app experiments use small token budgets (a few chunks); treat differences as preliminary
  measurements, not validated architectural conclusions.
* The 256K vocabulary requires a large diverse corpus. On a small sample the trainer stops when no
  pair occurs twice and reports that the target was not reached.
* Android 10 gives apps no fixed filesystem path to the microSD card, so dataset storage uses an
  SAF folder that the user picks once (root of the card is allowed on Android 10; Android 11+
  requires a folder). Free space is read with `statvfs` on the card's volume path; if the device
  does not expose it, the Dashboard and Hardware screens show `free space on target: unknown` and
  the download still proceeds. The permission-lost path and the stats failure path were not
  exercised on a device. On an SD card, checkpoints stay in internal app storage (datasets and token streams go
  to the card). Vocabulary/Tokenize read SAF raw files through `ContentResolver` (the vocabulary
  trainer copies at most the sample budget into app cache first, then deletes the copy). A
  microSD end-to-end run was verified only on the Android emulator with a virtual SD card, not on
  a physical Redmi Note 7 Pro.
* Dataset position on resume is approximated at chunk boundaries (a resumed run continues from the
  start of the token file with loaded weights unless the caller provides a token offset).
* OpenCL GPU compute is experimental (probe + synthetic binary-matvec kernel); training and
  inference run on the CPU backend with honest fallback reporting. Vulkan is probe-only in v1.
* Experiment 7 needs an external floating-point research reference; it is not simulated in-app.
* Other declared tensors are initialised random and fixed (no update rule yet): `ctrl.w_value` and
  `ctrl.b_value`, memory summary/bridge/Engram-gate projections (`mem.*`), ACL adapter routers,
  summary slots and head gate, attention sink, cycle/scope/domain/boundary embedding tables, byte
  embeddings and the char-class projection (about 3.6M parameters). They count in the exact 256M
  budget and run in the forward pass, but they are not trained.
* Scheduler profiles change the reported policy and affinity target only; the training thread is
  pinned to the primary workers in every profile. Internal raw files are tokenized by the parallel
  Rust encoder (up to 4 threads, same stream layout); SAF (microSD) raw inputs and microSD token
  outputs still use the single-thread streaming encoder. Tokenization has no cancel button; the
  progress text updates once per encoded 1 MiB piece (after each batch of up to the thread count).
* The dataset manifest records repository id, revision, path, real size, expected and actual
  SHA-256, category, license, config and split, storage target and status; an unknown config or
  split part stays empty and shows as `?` or `config/split unknown`.
* If Android recreates the activity while a system picker is open, the pending request and the
  current tab are restored and the result is delivered (verified on the emulator by killing the
  app process with the picker on top). Screen state that lives in memory only is rebuilt fresh
  (inspected dataset and selected files, chosen token stream or raw source), and the Datasets
  download-dialog folder picker saves the folder without resuming
  the download. If the activity is recreated while an import or export worker is running, the new
  screen shows the job's progress and result and refuses a second import or export until the job
  ends (verified on build 40). The `verify:` line stays in the screen instance: it survives tab
  switches but is cleared by an activity recreation, while import/export results stay. The job
  state lives in process memory only: if Android kills the app process while a worker runs, the worker dies with it and an
  unfinished export document is not deleted.
* In-app updates check GitHub only when the app starts or when Check now is tapped; there is no
  background checker while the app is closed. The check uses the unauthenticated GitHub API
  (60 requests per hour per IP; a rate-limit reply is shown as an error). Install always needs the
  user to confirm in Android's dialog, plus the one-time "Install unknown apps" permission. If a
  release publishes no asset digest, only the APK size is checked (all current releases publish
  a SHA-256 digest). Auto-download defaults to ON and can be switched off in Settings.

## External-scale pretraining

The binary checkpoint format (`weights.bin` 32,000,000 bytes, `optimizer.bin`, `kv.bin`,
`state.json`, `manifest.sha256`) plus the tokenized int32 LE streams are portable. A larger system can
load the exact same 256M-parameter binary model and continue training without changing the IMA
specification. In the app, Checkpoints → Export .zip… writes a valid checkpoint directory as a zip
archive (stored entries under a top folder named after the checkpoint, manifest inside) through
Android's document picker, for backup or transfer to another device, and Import .zip… reads such
an archive back into app storage after checking its manifest.
