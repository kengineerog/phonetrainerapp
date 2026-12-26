# Rust-first migration: evaluation, plan and step 1 record

Updated: 2026-12-26 (v1.35.1: step 1 with audit fixes).

The goal is a Rust-dominant application with a thin Kotlin Android interface — not a risky
rewrite. Kotlin stays where Android needs it (UI, navigation, lifecycle, permissions, SAF and
pickers, SharedPreferences glue, foreground service). Core logic moves to Rust in small,
tested steps, one step per release, with parity tests and measurements before any claim.

## Where the code is (v1.35.0)

| Part | Language | Size | Runs on | Built by |
|---|---|---|---|---|
| UI, screens, lifecycle, Android glue (`app/src/main/java/com/iqmax/ima/*.kt`) | Kotlin | 43 files, 8,617 lines | ART (JVM) | Gradle |
| Host JVM unit tests (`app/src/test/java/com/iqmax/ima/*.kt`) | Kotlin | 18 files, 2,253 lines, 132 tests | Desktop JVM (Gradle) | Gradle |
| Rust core (`appcore/`: `src/lib.rs`, `src/bridge.rs`, `examples/bench.rs`; JNI benchmark `tools/CoreBench.java`, Java) | Rust | 961 lines + 52-line benchmark | arm64-v8a, x86_64, host | `cargo` (Android libs prebuilt into `jniLibs`) |
| Rust tokenizer (`tokenizer/`: byte-level BPE, trainer, streaming encode, host CLI) | Rust | 1,254 lines | arm64-v8a, x86_64, host | `cargo` (Android libs prebuilt into `jniLibs`) |
| Binary engine (`engine/src/*.cpp`, `engine/include/ima/*.hpp`) | C++17 | 9 sources + 7 headers, 5,388 lines | arm64-v8a, x86_64, host | CMake/NDK (prebuilt into `jniLibs`) |

Prebuilt libraries in `app/src/main/jniLibs/{arm64-v8a,x86_64}/` (sizes as packaged in the
APK; the engine files on disk are unstripped, 12,098,608 / 11,234,040 bytes, and AGP strips
them when it builds the APK):

| Library | arm64-v8a | x86_64 | Since |
|---|---:|---:|---|
| `libima_engine.so` | 1,218,008 B | 1,243,624 B | v1.22.1 (unchanged) |
| `libima_tokenizer.so` | 548,896 B | 605,584 B | v1.10.0 (unchanged) |
| `libima_core.so` | 373,336 B | 408,720 B | v1.35.0 (0.1.1 in v1.35.1) |

## Criteria: what goes to Rust and what stays

A component moves to Rust when all of these hold:

1. It is core logic (data processing, parsing, dataset management, orchestration rules,
   numerical work) rather than Android platform code.
2. It has a stable, narrow interface (strings, numbers, byte buffers, files).
3. Parity can be checked by tests against known answers, preferably the existing tests.
4. There is a real gain: speed on a measured workload, less duplicated logic, or more of the
   core in one language. "Rust is faster" is not assumed — it is measured (see Benchmarks).

It stays Kotlin when it needs Android APIs (Activity, Views, SAF `DocumentFile`, pickers,
`SharedPreferences`, `NotificationManager`, `Service`, `Process.getElapsedCpuTime()`), when it
is the thin JNI wrapper, or when moving it would add JNI calls for no measurable benefit.

## Component evaluation (v1.35.0)

| Component | Where | Decision | Reason / step |
|---|---|---|---|
| Screens and UI views (8 screens, `Ui.kt`, `MainActivity.kt`) | Kotlin | Stay Kotlin | Android UI and lifecycle; no gain from moving |
| Storage SAF access, token prefs, pickers (`Storage.kt`, `DatasetsScreen` pickers) | Kotlin | Stay Kotlin | Android platform APIs; tiny logic around them |
| Tokenizer: encode, decode, parallel file encode, BPE trainer, vocab format | Rust | Already Rust | Moved in v1.10.0; host CLI and tests; measured in earlier rounds |
| System checks texts and numbers (`SystemChecks`) | **Rust since v1.35.0** | **Moved (step 1)** | Pure deterministic logic, 6 existing JUnit tests as parity oracle, visible on the Hardware tab; small and safe first step |
| Form and result parsing (`DatasetsForm`, `DatasetsResults`, `TrainingForm`, `TrainingExtras`, `VocabularyForm`, `ExperimentForm`, `DownloadText`, `ConfigSplit`, `RestoreIndex`, `PrototypeStore`, `StreamIdentity`, `NetError`) | Kotlin | Candidate, step 2 | Pure logic with existing host tests; port module by module and keep the tests as the parity oracle through the host library. Measure the JSON parsing and text building before keeping it |
| HF dataset metadata, tree and search JSON (`Datasets.kt`, `HfAuth.kt` parsing, `DatasetSummary`) | Kotlin + `org.json` | Candidate, step 3 | Real data processing (parse large JSON, build rows, totals); batch the parse into one JNI call per response so the boundary cost is paid once |
| Manifest scan, verification and SHA-256 hashing of downloaded files (`Datasets.kt`) | Kotlin + `MessageDigest` | Candidate, step 4 | Streaming I/O and hashing with `sha2` in Rust; benchmark against Java `MessageDigest` on the same files before switching |
| Dataset download loop and `.part` resume (`Datasets.kt`) | Kotlin | Later | Network + SAF, Android-bound; keep until the parsing and hashing parts are in Rust |
| Training orchestration (`TrainingService.kt`, `Auto.kt`) | Kotlin | Later | Tied to the foreground service and engine handle; move only pure planning rules |
| Engine JNI surface (21 `Native_*` functions) | C++ (`jni.cpp`) | Unchanged | Existing interface stays; any port keeps these names and signatures |
| Engine spec validation (`spec.cpp`, 293 lines) | C++ | Candidate, step 5 | Pure deterministic validation with a fixed JSON answer; port with golden-vector tests only if the parity test is cheap |
| Engine checkpoint format and manifest (`checkpoint.cpp`, `model` save/load) | C++ | Candidate, step 5 | Byte-format logic is testable, but the format must stay identical; needs golden checkpoint files as fixtures |
| Engine numerical kernels (`model.cpp`, `model_train.cpp`, `model_infer.cpp`, `optimizer.cpp`) | C++ | Stay C++ until proven | 1-bit packed weights, binary optimizer and training loops are performance-critical; a Rust port needs bit-exact parity vectors and a benchmark on the phone before replacing anything |
| Engine platform probes and GPU (`platform.cpp`, `gpu.cpp`) | C++ | Stay C++ for now | Linux/Android and Vulkan/OpenCL APIs; keep as is |
| Engine toolchain (`CMakeLists.txt`, NDK build) | CMake | Unchanged | No engine source change in step 1 |

## Step 1 (v1.35.0, audit fixes v1.35.1): Rust core crate and System checks

New crate `appcore/` (package `ima_core`, version 0.1.1 since v1.35.1, cdylib + rlib):

* `src/lib.rs` — pure core functions, no Android or JNI types, with 7 host unit tests:
  `version`, `fmt_bytes`, `fmt_fixed`, `percent_of`, `bar`, `mask_token`, `gated`,
  `gated_note`, `storage`, `dataset`, `token`, `token_testing`, `with_result`, `gpu_no_data`,
  `vulkan`, `opencl`, `cpu`, `ram`, `Check::fields`. `mask_token` counts UTF-16 code units like
  Kotlin (`String.length`, `take`, `takeLast`); `Level::from_ordinal` maps the Kotlin ordinal
  (0 OK, 1 WARN, 2 BAD, 3 INFO; other → INFO); `with_result` takes the base level and a VALID
  result keeps it (v1.35.1). `mask_token` counts UTF-16 code units like
  Kotlin (`String.length`, `take`, `takeLast`); `Level::from_ordinal` maps the Kotlin ordinal
  (0 OK, 1 WARN, 2 BAD, 3 INFO; other → INFO); `with_result` takes the base level and a VALID
  result keeps it (v1.35.1). `mask_token` counts UTF-16 code units like
  Kotlin (`String.length`, `take`, `takeLast`); `Level::from_ordinal` maps the Kotlin ordinal
  (0 OK, 1 WARN, 2 BAD, 3 INFO; other → INFO); `with_result` takes the base level and a VALID
  result keeps it (v1.35.1).
* `src/bridge.rs` — JNI exports for `com.iqmax.ima.CoreNative` (16 functions). A `Check` crosses
  as `String[5]` (title, chip, detail, percent decimal text, level ordinal text); simple values
  cross as primitives; `nativeWithResult` also takes the base level (v1.35.1).
* `examples/bench.rs` — host benchmark (pure Rust, no JNI).
* Kotlin side: new `CoreNative.kt` (library loading + external declarations) and
  `SystemChecks.kt` becomes a thin wrapper (101 lines, was 157) with the same API, so
  `HardwareScreen` and all callers are unchanged. The System checks card subtitle now shows
  the active Rust core (`Computed by the Rust core: ima_core 0.1.1 (Rust).`). The wrapper
  parses percent and level fail-safe (bad values → 0 / INFO); only `VULKAN_TITLE` and
  `OPENCL_TITLE` stay in Kotlin for the pre-probe rows.
* Host JVM tests: the Gradle task `buildCoreHost` runs `cargo build --release --locked --lib`
  in `appcore/` (`--locked`, no `--offline` since v1.35.1, so a fresh clone can fetch the
  crates once and `Cargo.lock` stays exact) and sets the system property `ima.core.dir`;
  `CoreNative` loads the host library when `System.loadLibrary("ima_core")` fails (desktop
  JVM). The six existing `SystemChecksTest` tests therefore run against the Rust code through
  JNI — the former Kotlin tests became the parity tests (v1.35.1 adds level assertions to
  `tokenRowAndResult`). 132 JVM tests in 18 classes, 0 failed.
* Android libraries: built for `aarch64-linux-android` and `x86_64-linux-android` with the NDK
  28.2.13676358 clang wrappers (Android 29 / Android 10), stripped, copied to
  `app/src/main/jniLibs/`. minSdk 29, both ABIs, data formats and the engine/tokenizer JNI
  interfaces are unchanged.

## Benchmarks (step 1)

Host only: Windows x86_64, Rust 1.100.1 (`opt-level = 3`, thin LTO), JDK 25, one process per
row group. Pure Rust: 1,000,000 iterations after 100,000 warm-up (`cargo run --release
--example bench` in `appcore/`). Through JNI: 100,000 iterations after 20,000 warm-up,
`tools/CoreBench.java` (compiled with `javac` against the debug classes and the Kotlin
stdlib jar, run with `-Dima.core.dir=appcore/target/release`; commands in the file header),
calling the same host library the unit tests load. These are desktop numbers; they were not
measured on the phone.

| Operation | Pure Rust | Through JNI from Java | Difference |
|---|---:|---:|---:|
| `percentOf` | ~1 ns (inlined arithmetic) | 65 ns | JNI call ~60 ns for primitives |
| `bar` | ~1 ns | 90 ns | |
| `maskToken` | ~40 ns (one string) | 3,009 ns | one `String` in + one out |
| storage row | 2,089 ns | 9,189 ns | ~7 µs boundary cost |
| dataset row | 1,570 ns | 7,380 ns | |
| token row | 1,179 ns | 9,588 ns | |
| `withResult` | 1,256 ns | 7,580 ns | |
| Vulkan row | 250 ns | 6,220 ns | |
| OpenCL row | 207 ns | 4,875 ns | |
| CPU row | 745 ns | 4,708 ns | |
| RAM row | 1,167 ns | 5,735 ns | |
| whole card refresh (7 rows + 2 bar values) | 7,937 ns | 47,505 ns | 6.0× slower through JNI |

Reading:

* The Rust core costs about 8 µs per full card refresh; through JNI the card costs about
  47.5 µs. The card refreshes every 1.5 s, so both are far below 0.01% of the tick. The old
  Kotlin code formatted the same strings with `String.format` and was of the same order
  (thousands of ns per row) — **this step is not a speed win**, and the notes say so.
* Every JNI crossing that passes strings or returns a `String[]` costs about 4–8 µs on this
  host (4.0 µs for the CPU row to 8.4 µs for the token row). Small helpers (`percentOf`, `bar`) are cheap; string-heavy calls should do real work
  per call. Rule for later steps: batch data (one call per response, file or screen refresh),
  keep byte buffers for large data, and benchmark the Kotlin version and the Rust version on
  the same workload before switching.
* The gain of step 1 is architectural: the core row logic is now Rust, one implementation,
  tested by both `cargo test` and the existing JVM tests through JNI, with a stable JNI
  boundary for later modules.

### v1.35.1 audit fixes

* `nativeWithResult` takes the base `level` (the v1.35.0 bridge rebuilt the row with
  `level = OK` and would have lost a WARN/BAD/INFO level on a VALID result); `Level::from_ordinal`
  + Rust tests for WARN/BAD/INFO bases + Kotlin level assertions in `tokenRowAndResult`.
* `mask_token` counts UTF-16 code units like Kotlin (emoji test).
* `SystemChecks.check` parses percent and level fail-safe; four dead Kotlin title constants
  removed.
* `buildCoreHost` uses `cargo build --release --locked --lib` (portable for a fresh clone).
* `tools/CoreBench.java` committed; the boundary cost is stated as the measured 4–8 µs range.
* Roadmap reordered: step 2 is now the dataset workload with a recorded Kotlin baseline, not
  another formatter.

## Roadmap (each step is one release: code, build, emulator check, docs, push)

1. **v1.35.0 (done)** — Rust core crate, JNI bridge, `SystemChecks` in Rust, host test path,
   benchmarks, this document.
2. **Next: dataset data processing with a real workload** — manifest scan/verify and streaming
   SHA-256 hashing of downloaded dataset files in `ima_core` (files are MB to GB sized, so the
   work per JNI call is large). First record the Kotlin `MessageDigest` baseline on the same
   files, then port the hash and verification step, compare speed and check that the manifest
   JSON stays byte-compatible. This is the step that tests whether Rust brings a measurable
   gain; the System checks step did not (see Benchmarks).
3. **HF dataset parsing** — metadata/tree/search JSON parsing and manifest totals in
   `ima_core` (one call per response, batched), replacing the `org.json` loops; measure the
   parse of a real tree response against the Kotlin baseline.
4. **Pure parsing and form modules** — `DownloadText`, `ConfigSplit`, `RestoreIndex`,
   `DatasetsResults`, `DatasetsForm` and the remaining form modules one at a time, keeping
   their JUnit tests as the parity oracle through the host library; these small modules move
   for one core in Rust, not for speed.
5. **C++ engine evaluation by module** — start with `spec.cpp` (golden JSON vectors) and
   `checkpoint.cpp` (golden files) only if parity is cheap; numerical kernels stay C++ unless
   a Rust port is bit-exact and faster on the phone. The engine JNI names and data formats do
   not change in any case.

## Compatibility and rollback

* minSdk 29 (Android 10), `arm64-v8a` and `x86_64` only, unchanged.
* Data formats unchanged: vocabulary `IMAVOCAB1`, manifest JSON, prefs keys (`datasets_*`,
  `hf_token`, `datasets_form_json`, `datasets_summary_json`, `datasets_meta_json`), checkpoints.
* JNI interfaces unchanged: `Native.*` (engine, 21 functions) and `TokNative.*` (tokenizer).
  New interface: `CoreNative.*` in `libima_core.so`.
* The APK carries one new library (`libima_core.so`: 373,336 B arm64-v8a, 408,720 B x86_64 in v1.35.1).
* Rollback of step 1: restore the previous `SystemChecks.kt` (pure Kotlin) and drop
  `CoreNative.kt`, `appcore/` and the two `libima_core.so` files; no data or engine interface
  depends on the Rust library. Each later step is similarly reversible because the Kotlin
  caller and the JNI function names stay the same.

## Build and test commands (step 1)

```bash
# host unit tests + benchmark of the Rust core (in appcore/)
cargo test --release
cargo run --release --example bench

# Android libraries (per ABI, NDK 28.2.13676358)
CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=<ndk>/toolchains/llvm/prebuilt/windows-x86_64/bin/aarch64-linux-android29-clang.cmd \
  cargo build --release --lib --target aarch64-linux-android
CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER=<ndk>/toolchains/llvm/prebuilt/windows-x86_64/bin/x86_64-linux-android29-clang.cmd \
  cargo build --release --lib --target x86_64-linux-android
<ndk>/toolchains/llvm/prebuilt/windows-x86_64/bin/llvm-strip --strip-unneeded \
  target/aarch64-linux-android/release/libima_core.so target/x86_64-linux-android/release/libima_core.so
cp target/aarch64-linux-android/release/libima_core.so ../app/src/main/jniLibs/arm64-v8a/
cp target/x86_64-linux-android/release/libima_core.so ../app/src/main/jniLibs/x86_64/

# APK + host JVM tests (the test task runs the host Rust core build first)
./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest
```
