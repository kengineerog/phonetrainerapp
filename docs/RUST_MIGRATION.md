# Rust-first migration: evaluation, plan and step record (steps 1–4l, audit fixes)

Updated: 2026-12-28 (v1.50.1: `ima_core` 0.25.1, 107 JNI exports, `libima_core.so` 829,880 / 929,016 B (rebuilt, field-based merge duplicates); tokenizer crate unchanged; Rust core 8,977 lines, 96 tests on Windows (run in v1.50.1); Kotlin 55 files / 10,963 lines, 308 tests in 37 classes).

The goal is a Rust-dominant application with a thin Kotlin Android interface — not a risky
rewrite. Kotlin stays where Android needs it (UI, navigation, lifecycle, permissions, SAF and
pickers, SharedPreferences glue, foreground service). Core logic moves to Rust in small,
tested steps, one step per release, with parity tests and measurements before any claim.

## Where the code is (v1.50.1)

| Part | Language | Size | Runs on | Built by |
|---|---|---|---|---|
| UI, screens, lifecycle, Android glue (`app/src/main/java/com/iqmax/ima/*.kt`) | Kotlin | 55 files, 10,963 lines | ART (JVM) | Gradle |
| Host JVM unit tests (`app/src/test/java/com/iqmax/ima/*.kt`) | Kotlin | 37 files, 6,740 lines, 308 tests | Desktop JVM (Gradle) | Gradle |
| Rust core (`appcore/`: `src/lib.rs`, `src/bridge.rs`, `src/hash.rs`, `src/hf.rs`, `src/hfmeta.rs`, `src/prefs.rs`, `src/forms.rs`, `src/download.rs`, `src/configsplit.rs`, `src/restoreindex.rs`, `src/streamidentity.rs`, `src/jsonfields.rs`, `src/netupdate.rs`, `src/protohistory.rs`, `src/protoeval.rs`, `src/protoformat.rs`, `src/protostream.rs`, `src/protoreport.rs`, `examples/bench.rs`; benchmarks `tools/CoreBench.java` JNI and `tools/HashBench.java`, `tools/TreeBench.java`, `tools/MetaBench.java`, `tools/SavedBench.java`, `tools/FormsBench.java` Java baselines) | Rust | 8,977 lines + 416-line bench, 407/86/84/191/146/245-line Java harnesses | arm64-v8a, x86_64, host | `cargo` (Android libs prebuilt into `jniLibs`) |
| Rust tokenizer (`tokenizer/`: byte-level BPE, trainer, streaming encode, host CLI) | Rust | 1,364 lines | arm64-v8a, x86_64, host | `cargo` (Android libs prebuilt into `jniLibs`) |
| Binary engine (`engine/src/*.cpp`, `engine/include/ima/*.hpp`) | C++17 | 9 sources + 7 headers, 5,388 lines | arm64-v8a, x86_64, host | CMake/NDK (prebuilt into `jniLibs`) |

Prebuilt libraries in `app/src/main/jniLibs/{arm64-v8a,x86_64}/` (sizes as packaged in the
APK; the engine files on disk are unstripped, 12,098,608 / 11,234,040 bytes, and AGP strips
them when it builds the APK):

| Library | arm64-v8a | x86_64 | Since |
|---|---:|---:|---|
| `libima_engine.so` | 1,218,008 B | 1,243,624 B | v1.22.1 (unchanged) |
| `libima_tokenizer.so` | 549,888 B | 607,696 B | v1.10.0; rebuilt in v1.49.15 (cancellable parallel encoder) |
| `libima_core.so` | 829,880 B | 929,016 B | v1.35.0 (0.1.1 in v1.35.1, 0.2.0 in v1.36.0, 0.2.1 in v1.36.1, 0.3.0 in v1.37.0, 0.3.1 in v1.37.1, 0.4.0 in v1.38.0, 0.5.0 in v1.39.0, 0.5.1 in v1.39.1, 0.6.0 in v1.40.0, 0.6.1 in v1.40.1, 0.7.0 in v1.41.0, 0.7.1 in v1.41.1, 0.8.0 in v1.42.0, 0.9.0 in v1.43.0, 0.9.1 in v1.43.1, 0.10.0 in v1.44.0, 0.11.0 in v1.45.0, 0.12.0 in v1.45.1, 0.13.0 in v1.49.6, 0.14.0 in v1.49.7, 0.15.0 in v1.49.8 and v1.49.9, 0.16.0 in v1.49.10, 0.17.0 in v1.49.11, 0.18.0 in v1.49.12, 0.19.0 in v1.49.13, 0.20.0 in v1.49.14, 0.21.0 in v1.49.18, 0.21.1 in v1.49.19, unchanged in v1.49.20–v1.49.24, 0.22.0 in v1.49.25, 0.23.0 in v1.49.26, 0.24.0 in v1.49.41, 0.24.1 in v1.49.42, 0.24.2 in v1.49.43, 0.24.3 in v1.49.44, 0.25.0 in v1.50.0, 0.25.1 in v1.50.1) |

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

## Component evaluation (v1.35.0, updated in v1.36.0, v1.36.1, v1.37.0, v1.37.1, v1.38.0, v1.39.0, v1.39.1, v1.40.0, v1.40.1, v1.41.0, v1.41.1, v1.42.0, v1.42.1 and v1.43.0)

| Component | Where | Decision | Reason / step |
|---|---|---|---|
| Screens and UI views (8 screens, `Ui.kt`, `MainActivity.kt`) | Kotlin | Stay Kotlin | Android UI and lifecycle; no gain from moving |
| Storage SAF access, token prefs, pickers (`Storage.kt`, `DatasetsScreen` pickers) | Kotlin | Stay Kotlin | Android platform APIs; tiny logic around them |
| Tokenizer: encode, decode, parallel file encode, BPE trainer, vocab format | Rust | Already Rust | Moved in v1.10.0; host CLI and tests; measured in earlier rounds |
| System checks texts and numbers (`SystemChecks`) | **Rust since v1.35.0** | **Moved (step 1)** | Pure deterministic logic, 6 existing JUnit tests as parity oracle, visible on the Hardware tab; small and safe first step |
| Form and result parsing (`DatasetsForm`, `DatasetsResults`, `TrainingForm`, `TrainingExtras`, `VocabularyForm`, `ExperimentForm`, `PrototypeStore`, `NetError`) | Kotlin | Candidate, step 2 | Pure logic with existing host tests; port module by module and keep the tests as the parity oracle through the host library. Measure the JSON parsing and text building before keeping it |
| HF tree JSON parsing (`Datasets.fetchTree` page rows, `HfAuth.firstFile`) | **Rust since v1.37.0** | **Moved (step 3a; audit fixes v1.37.1)** | `appcore/src/hf.rs` with `serde_json`: rules of the replaced Kotlin loops (trim set incl. non-breaking spaces since v1.37.1), flat 4-string row array per file; one JNI call per page; host, same session: fineweb page 2 21.97 ms (org.json) vs 4.05 ms pure, 7.70 ms through JNI (excl. JSONObject build); equal row checksums |
| HF metadata and search JSON parsing (`Datasets.fetchMeta` pure part, `Datasets.search` rows) | **Rust since v1.38.0** | **Moved (step 3b)** | `appcore/src/hfmeta.rs` (`serde_json`): cardData configs/data_files, dataset_info object or array, served splits first, license/sha/gated/lastModified/downloads rules; search rows id/downloads/likes; baseline recorded first (org.json 20240303): search 8.38 ms → 0.49 ms pure / 1.14 ms JNI, wikitext metadata 1.63 → 0.15 / 0.14 ms, github-code 8.65 → 1.17 / 1.69 ms (host, same session); equal digests; step 4a (v1.41.0): typed `Meta`/`ConfigFile`, `meta` → `Option<Meta>`, `meta_fields` flat JNI form, `nativeMetaFields` replaces `nativeMetaJson`, Kotlin `Datasets.Meta` from flat fields (host 2026-12-27: wikitext 1.024 → 0.13 → 0.21 ms mean, equal field digests) | Audit fixes v1.41.1: `meta_fields` preallocates the exact field count (same output; `ima_core` 0.7.1); `Datasets.metaFromFields` fail-safe lists pinned in `CoreMetaTest` (5 tests) and exact KDoc; README release record, bench notes and JNI timeline corrected.
| Saved Datasets JSON (`DatasetsResults` from the search body and stored JSON, stored dataset summary and metadata facts) | **Rust since v1.39.0; audit fixes v1.39.1** | **Moved (step 3c)** | `appcore/src/prefs.rs` (`serde_json`): results from a raw search body through `hfmeta::search_rows` (id as JSON text when not a string, counts via the 64-bit reader, non-object stops the page; v1.39.1 — v1.39.0 parsed the body itself), counts clamped 0..1e9, dedupe, 20 rows; stored results JSON (query and ids trimmed and cut, `savedAt` integer), summary (`id`, `files`, `bytes`, `gated`, `savedAt`) and metadata (`id`, `gated`, `sha`), old clamps; baseline recorded first (`tools/SavedBench.java`, org.json 20240303): saved `fineweb` response 2.325 ms → 0.395 ms pure / 0.731 ms JNI (v1.39.0 session), v1.39.1 session 2.810 → 0.565 / 0.822 ms; digest equal in all three |
| Saved screen-form JSON (`DatasetsForm`, `TrainingForm` incl. engine `configJson`, `TrainingExtras`, `VocabularyForm`, `ExperimentForm`) | **Rust since v1.40.0** | **Moved (step 3d)** | `appcore/src/forms.rs` (`serde_json` 1.0.157 with `arbitrary_precision`): clamps, defaults, `from_json` / `to_json` and the Training engine config with the old org.json 20240303 field rules (`optInt` = `BigDecimal.intValue()`: `1e30` → 1073741824, `1e32` → 0; numeric strings strict, no spaces or `+`; `optBoolean` strings `"true"`/`"false"`); baseline recorded first (`tools/FormsBench.java`, org.json 20240303): fixed five-form workload host one session 1.649 / 0.901 ms → 0.067 / 0.058 ms pure / 0.582 / 0.282 ms JNI; digest `159e8f75…` equal in all three |
| Datasets download status lines (`DownloadText`) | **Rust since v1.42.0** | **Moved (step 4b)** | `appcore/src/download.rs`: `IDLE`/`BUSY`, `begin`, `progress` (with `fmt_bytes`), `failed`, `finished`; 5 JNI exports (`nativeDownloadFixed` = `String[2]`), 46 in total; `CoreNative.download*` fail-safe wrappers, `DownloadText` thin wrapper; `DownloadTextTest` 3 tests as the parity oracle; no benchmark (text formatting far below one progress tick) |
| Dataset config/split resolution (`ConfigSplit`) | **Rust since v1.43.0** | **Moved (step 4c, audit fixes v1.43.1)** | `appcore/src/configsplit.rs`: resolver rules (card globs, longest split prefix or folder, config folder or single config), globs `*` / `**` / `?` as tokens (no regex crate; `**` keeps the Java `.` line-terminator rule, literal count in UTF-16 code units) matched by a dynamic-programming matcher (no backtracking; literal non-BMP glob characters match as one character, one documented difference), `is_data_name`, `label`, `tag`, `fixed_fields`, `patterns_from_fields`, `resolve` as the single entry point; 5 JNI exports (51 in total); `CoreNative.configSplit*` fail-safe wrappers, `ConfigSplitIndex` thin wrapper; `ConfigSplitIndexTest` 12 tests as the parity oracle; host-JNI parity probe 219,929 checks, 0 differences + 4 documented non-BMP cases; no benchmark (60 rows per screen) |
| Spinner index restore (`RestoreIndex`) | **Rust since v1.44.0** | **Moved (step 4d)** | `appcore/src/restoreindex.rs`: `restore_index(keys, prev_key: Option<&str>, prev_pos: i64)` — empty list 0; first key equal to `prev_key` (None never matches, `""` is a key); else `prev_pos` clamped to `0..=len-1`; 1 JNI export (52 in total) `nativeRestoreIndex`; `CoreNative.restoreIndex` fail-safe wrapper, `RestoreIndex.kt` thin wrapper; `RestoreIndexTest` 7 tests as the parity oracle; host-JNI parity probe 300,016 checks, 0 differences; no benchmark (once per spinner rebuild) |
| Token-stream sidecar (`StreamIdentity`) | **Rust since v1.45.0** | **Moved (step 4e)** | `appcore/src/streamidentity.rs`: `parse` (JSON object, `version` 1 via `optInt`, `name` 1–200 UTF-16 units, `bytes` ≥ 0, `tokens` = `bytes / 4`, `sha256` 64 lowercase hex digits, all via `optString`/`optLong`), `to_json` (fields as given), `fields`; org.json 20240303 rules with the shared `opt_long` / `decimal_low_ex` in `forms.rs`; 2 JNI exports (54 in total) `nativeStreamIdentityParse`, `nativeStreamIdentityJson`; `CoreNative` fail-safe wrappers, `StreamIdentity.kt` thin wrapper; `StreamIdentityTest` 7 tests as the parity oracle; host-JNI parity probe 60,048 parse checks + 2,000 `toJson` checks, 0 differences; no benchmark (once per checkpoint shown) |
| Screen-reader text of the charts (`ChartText`) | Kotlin | **Stays Kotlin (decided v1.49.35)** | `line(name, series)` and `bars(name, labels, values)` build the chart views' `contentDescription` from the same fields (and the same rounding and label fallback) that `LineChartView` / `BarHistView` draw on the canvas; they are called on each view update (about every 1.5 s during a run) for two short strings. A Rust step would add a JNI call per refresh for no measured gain, and the drawing side stays in the view anyway, so sharing the rule in Kotlin keeps one owner. Not queued as a Rust step |
| Remaining prefs glue (`PrefsJson` load/save, `PrototypePrefs` primitives) | Kotlin | **Stays Kotlin (decided v1.45.1)** | `PrefsJson.load` / `save` are `SharedPreferences.getString` / `putString`; `PrototypePrefs` stores primitive flags and spinner indexes (`getInt` / `putInt`, one `getString`); there is no JSON and no rule logic to move, so a JNI call would add nothing. `PrefsJson.str` is gone since v1.40.0; `DatasetsResults` / `DatasetSummary` JSON moved in step 3c; the metadata `JSONObject(text)` read moved in step 4a (v1.41.0); `DownloadText` moved in step 4b (v1.42.0); `ConfigSplit` moved in step 4c (v1.43.0); `RestoreIndex` moved in step 4d (v1.44.0); `StreamIdentity` moved in step 4e (v1.45.0); the shared field readers moved in step 4f (v1.45.1) |
| Shared org.json field readers (`opt_int`, `opt_long`, `opt_bool`, `opt_string`) | **Rust since v1.45.1** | **Moved (step 4f, cleanup)** | `appcore/src/jsonfields.rs` (245 lines): the generic org.json 20240303 field readers moved from `forms.rs` / `hf.rs` with no rule change; `decimal_low::<BITS>` const generic; 2 tests; `streamidentity.rs` cleanup (`to_json(&Identity)`, private constants, 4 tests, duplicate-key last-wins pinned); JNI unchanged (54 exports); 50 Rust tests on Windows, 163 JVM tests; no benchmark (no behavior change) |

| Manifest verification and file SHA-256 (`Datasets.sha256File`, SAF verify step of `Datasets.download`, `CheckpointStore.verifyManifest`, `StreamIdentity.hash(File)`) | **Rust since v1.36.0** | **Moved (step 2)** | Streaming `sha2` hashing of files and detached SAF descriptors plus the checkpoint manifest rules in `appcore/src/hash.rs`; Java baseline recorded first (124–134 ms vs 85–96 ms per 64 MiB, host); `MessageDigest` remains in `StreamIdentity.hash(InputStream)` and in `Update.kt` (see its row) |
| Checkpoint archive manifest check (`CheckpointStore.verifyManifest`) | **Rust since v1.36.0** | **Moved (step 2)** | Rules and hashing of `manifest.sha256` (same messages as before) in `appcore/src/hash.rs`; the 64 KiB cap is enforced in Rust since v1.36.1 too; Kotlin keeps its own cap as the first check, the manifest read, zip extraction and `BadArchive` |
| APK update hash (`Update.kt`: `MessageDigest` while downloading and `sha256Hex(File)`) | Kotlin | Candidate, step 3 | One update download per release; the size and SHA-256 check of the downloaded APK is security-relevant and cannot be triggered on the emulator without a newer version. Listed in the inventory since the v1.36.1 audit; move only with a testable update path |
| Dataset download loop and `.part` resume (`Datasets.kt`) | Kotlin | Later | Network + SAF, Android-bound; keep until the parsing and hashing parts are in Rust |
| Training orchestration (`TrainingService.kt`, `Auto.kt`) | Kotlin | Later | Tied to the foreground service and engine handle; move only pure planning rules |
| Engine JNI surface (21 `Native_*` functions) | C++ (`jni.cpp`) | Unchanged | Existing interface stays; any port keeps these names and signatures |
| Engine spec validation (`spec.cpp`, 293 lines) | C++ | Candidate, step 5 | Pure deterministic validation with a fixed JSON answer; port with golden-vector tests only if the parity test is cheap |
| Engine checkpoint format and manifest (`checkpoint.cpp`, `model` save/load) | C++ | Candidate, step 5 | Byte-format logic is testable, but the format must stay identical; needs golden checkpoint files as fixtures |
| Engine numerical kernels (`model.cpp`, `model_train.cpp`, `model_infer.cpp`, `optimizer.cpp`) | C++ | Stay C++ until proven | 1-bit packed weights, binary optimizer and training loops are performance-critical; a Rust port needs bit-exact parity vectors and a benchmark on the phone before replacing anything |
| Engine platform probes and GPU (`platform.cpp`, `gpu.cpp`) | C++ | Stay C++ for now | Linux/Android and Vulkan/OpenCL APIs; keep as is |
| Engine toolchain (`CMakeLists.txt`, NDK build) | CMake | Unchanged | No engine source change in step 1 |

## Step 1 (v1.35.0, audit fixes v1.35.1): Rust core crate and System checks

New crate `appcore/` (package `ima_core`: 0.1.1 since v1.35.1, 0.2.0 since v1.36.0, 0.2.1 since v1.36.1, 0.3.0 since v1.37.0, 0.4.0 since v1.38.0; cdylib + rlib):

* `src/lib.rs` — pure core functions, no Android or JNI types, with 7 host unit tests:
  `version`, `fmt_bytes`, `fmt_fixed`, `percent_of`, `bar`, `mask_token`, `gated`,
  `gated_note`, `storage`, `dataset`, `token`, `token_testing`, `with_result`, `gpu_no_data`,
  `vulkan`, `opencl`, `cpu`, `ram`, `Check::fields`. `mask_token` counts UTF-16 code units like
  Kotlin (`String.length`, `take`, `takeLast`); `Level::from_ordinal` maps the Kotlin ordinal
  (0 OK, 1 WARN, 2 BAD, 3 INFO; other → INFO); `with_result` takes the base level and a VALID
  result keeps it (v1.35.1).
* `src/bridge.rs` — JNI exports for `com.iqmax.ima.CoreNative` (16 functions in v1.35.x; 19
  since v1.36.0: `nativeSha256File`, `nativeSha256Fd`, `nativeVerifyManifest`). A `Check` crosses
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

## Step 2 (v1.36.0): streaming SHA-256 and checkpoint manifest verification

The first Rust module with a real I/O workload: files are MB to GB sized, so one JNI call does
seconds or milliseconds of work. New file `appcore/src/hash.rs` (crate `sha2` 0.10.9):

* `sha256_bytes`, `sha256_reader<R: Read>` (64 KiB buffer; retries `Interrupted`; returns hex
  and bytes read), `sha256_file(path)`, `sha256_fd(fd)` (Unix; takes ownership of an open
  descriptor and always closes it, also on error). A SAF document is hashed from the descriptor
  Kotlin detaches (`openFileDescriptor(uri, "r").detachFd()`): the file is read once through the
  provider and never copied.
* `verify_manifest(dir, text)`: the complete checkpoint manifest check with the rules and error
  messages of the replaced Kotlin function (which mirrored `Model::loadCheckpoint`): line format
  `<64 lowercase hex>  <name>`, UTF-16 length and `take(60)` for a bad line, plain-name rule, no
  duplicate names, every listed file present with that SHA-256, the five blob sizes
  (`weights.bin` 32,000,000; `optimizer.bin` 32,000,000; `kv.bin` 3,096,576; `engram_index.bin`
  125,008; `optimizer_meta.bin` 768 bytes), listed non-empty `state.json`, `IMAEIDX1` magic.
  Kotlin `CheckpointStore.verifyManifest` keeps the 64 KB size cap, reads the manifest text and
  throws `BadArchive` with the returned message.
* Bridge: `nativeSha256File(path)`, `nativeSha256Fd(fd)`, `nativeVerifyManifest(dir, text)` —
  hash results cross as `String[3]` (hex, bytes, error; empty error = ok), the manifest check as
  one `String` (empty = valid). 19 JNI functions in total. `CoreNative.kt` adds `FileHash`,
  fail-safe `fileHash`, `sha256File`, `sha256Fd`, `verifyManifest`.
* Kotlin callers now using the core: `Datasets.sha256File(File)` (throws `IOException` with the
  Rust error text), the SAF verify step of `Datasets.download` (`hashDocument`) and
  `StreamIdentity.hash(File)`. `MessageDigest` remains in `StreamIdentity.hash(InputStream)`
  (a stream without a descriptor) and in `Update.kt` (APK update hash, see the inventory and the
  v1.36.1 audit fixes). Dead Kotlin `HEX64_RE` and `BLOB_SIZES` were removed.
* AArch64 hardware SHA-256: the `sha2` crate's SHA-2 extension backend is enabled for `aarch64`
  targets only (`asm-aarch64` feature in `appcore/Cargo.toml`; runtime detected with
  `cpufeatures`, software fallback). x86_64 host and emulator builds use the crate's built-in
  SHA-NI backend and need no C compiler. The aarch64 Android build compiles `sha2-asm` 0.6.4
  with the NDK clang and `llvm-ar` (see build commands). `llvm-objdump` shows
  `sha256h`/`sha256su0`/`sha256su1` in the arm64 library and `sha256rnds2`/`sha256msg1` in the
  x86_64 library.
* Tests: 8 Rust tests in `hash.rs` (7 run on Windows; the Unix descriptor test runs on Unix
  hosts, so the crate has 14 tests on Windows and 15 on Unix): known SHA-256 vectors, empty
  file, trickling reader, `Interrupted` retry, read error, missing file and directory,
  descriptor ownership and fd closed (Unix), valid and CRLF manifests, bad lines (UTF-16
  `take(60)`, emoji cut at a surrogate pair, non-ASCII name), duplicates, missing file, hash
  mismatch, blob size, empty `state.json`, engram magic, short engram file, the manifest cap
  boundary (65,537 / 65,536 bytes) and the constants. New host JVM test `CoreHashTest` (3 tests
  through `CoreNative`): known values, error results, a generated 67 MB checkpoint folder
  verified plus fault messages, cap and UTF-16 cases. `StreamIdentityTest.hashFile*` runs the
  Rust file hash. 135 JVM tests in 19 classes.
* Harness fix: `tools/CoreBench.java` had not compiled since v1.35.1 changed
  `nativeWithResult` (it passed six arguments instead of seven); it now passes the base level
  and adds the step 2 benchmarks.

### v1.36.1 audit fixes (step 2)

* `verify_manifest` enforces the 64 KiB cap itself (`manifest.sha256 is too large`, checked
  before any file access; the Rust constant was test-only before). Tests: 65,537 bytes → too
  large, 65,536 → checked as a manifest.
* `CoreNative.verifyManifest` is fail-safe: a native failure or a null/broken result becomes
  an error text, never "valid".
* Test gaps closed: emoji bad line cut at 60 UTF-16 code units (lossy U+FFFD, the same text as
  Kotlin `take(60)`), non-ASCII name refused, fd-closed check in `/proc/self/fd`; stale
  "256 KiB read" comment corrected; `CoreHashTest` repeats cap and UTF-16 through JNI.
* Error text note: an unreadable listed file now reports `cannot read <name>: cannot open
  <path>: <os error>` (Rust) instead of the Kotlin `IOException` text; still a `BadArchive`
  message for the user.
* Docs corrections: `MessageDigest` remains in `StreamIdentity.hash(InputStream)` and in
  `Update.kt` (now in the inventory, step-3 candidate); only the native paths of the 135 JVM
  tests call through JNI; test counts are 8 in `hash.rs` (7 on Windows, one Unix-only) and 14
  on Windows / 15 on Unix in the crate.
* Sizes: `libima_core.so` 416,728 B (arm64-v8a), 458,224 B (x86_64); APK 12,239,889 B.
* Not done (judged optional): splitting `hash.rs` into hashing and checkpoint manifest
  modules; an engine-produced golden manifest (the engine host harness was not extended);
  moving the `Update.kt` APK hash (needs a testable update path).

## Step 3a (v1.37.0): Hugging Face tree JSON parsing

The first slice of step 3 (HF dataset JSON parsing): the tree page parser and the first-file
helper. New file `appcore/src/hf.rs` (crate `serde_json` 1.0.157, serde 1.0.230; added to
`Cargo.lock`; about +100 KB per ABI):

* `parse_tree(body) -> Vec<TreeFile>` (`path`, `size`, `sha256`, `lfs`): the file rows of one
  `/api/datasets/<id>/tree/<rev>?recursive=true` page, with the rules of the replaced
  `Datasets.fetchTree` loop: entries with `"type":"file"` only; `size` = the `lfs.size` when an
  `lfs` object exists and is numeric, else the outer `size`, else 0 (numbers, numeric strings
  and doubles like org.json `optLong`); `sha256` = `lfs.oid` or ""; `lfs` = an `lfs` object is
  present; a non-object array element stops the page and keeps the rows before it; an invalid
  body or a non-array gives no rows; non-string field values become their JSON text like
  org.json `optString` on the JVM.
* `first_file(body) -> String`: replaces `HfAuth.firstFile` — non-object elements skipped,
  `"type":"file"`, the path must be a string, trimmed with the Kotlin `String.trim()` set
  (v1.37.1 adds U+00A0, U+2007 and U+202F, proven against the old Kotlin by `CoreHfTest`),
  empty paths skipped, cut to 512 UTF-16 code units; a cut surrogate pair ends in U+FFFD (the
  old Kotlin `take(512)` kept a lone high surrogate — deliberate difference, as is strict
  serde_json on malformed JSON); invalid body → "".
* `tree_row_fields` (v1.37.1): the JNI form of one row is 4 strings (path, size decimal text,
  sha256, `1`/`0`); the bridge returns them flat, four elements per row, so tabs, newlines and
  backslashes need no escaping (the v1.37.0 escaped `path \t size \t sha256 \t lfs` text and
  Kotlin `unescape` were removed).
* Bridge: `nativeParseTree(body) -> String[]` (flat, 4 strings per row since v1.37.1),
  `nativeFirstFile(body) -> String` (21 functions in total). `CoreNative.kt`: `TreeFile`,
  fail-safe `parseTree` (a malformed row is skipped, never a made-up row), `firstFile`. `Datasets.fetchTree` builds the rows of the existing
  JSONArray from the core per page; `HfAuth.firstFile` calls the core. `org.json` remains for
  `fetchMeta`, `search`, `DatasetsResults`, `DatasetSummary` and prefs JSON (step 3b).
* Tests: 5 new Rust tests in `hf.rs` (19 in the crate on Windows: 7 System checks + 7 hash +
  5 hf; 20 on Unix hosts). New host JVM test `CoreHfTest` (3 tests through `CoreNative`:
  parity with the replaced Kotlin loop on 8 bodies including invalid and partial ones, flat
  row layout with tab/newline/backslash in a path, first file against the replaced Kotlin
  oracle on 11 bodies incl. U+00A0/U+2007/U+202F and the 512-unit cut with an emoji);
  `HfAuthTest.firstFileOfTree` and 3 more HfAuth tests run through Rust. 138 JVM tests in 20
  classes. `DatasetSummary.fromTree` (totals) is unchanged; on the device the totals of the
  parsed rows are the same ("0 of 1132 files on disk · 0 B of 301.72 GB verified (0%)").
* Benchmarks: `tools/TreeBench.java` (new; org.json 20240303, the replaced loop),
  `tools/CoreBench.java` (`-Dima.tree=`; JNI plus the Kotlin row decode),
  `appcore/examples/bench.rs` (`IMA_TREE_BENCH=`) — numbers below.
* Sizes: v1.37.0 `libima_core.so` 514,032 B (arm64-v8a, +97,304), 570,792 B (x86_64,
  +112,568), APK 12,348,105 B (+108,216); v1.37.1 512,352 B and 569,864 B, APK 12,346,365 B
  (the measured growth includes `hf.rs`; `serde_json` alone was not measured separately).
* Dependency note: the local cargo cache had serde_json 1.0.154 with serde 1.0.229, which is
  yanked; the first resolution ran online and pinned serde 1.0.230 / serde_json 1.0.157 in
  `Cargo.lock`. Later builds use `--offline --locked`.
* Not done: the gated-access path (`HfAuth.checkAccess` → `firstFile`) was not triggered on
  the emulator (no token saved); `HuggingFaceFW/fineweb` Inspect did not finish within a 117 s
  emulator wait (its tree has more than 25 pages; the fetch loop stops at 20 pages — old
  behaviour, not a crash); no phone benchmark.

### v1.37.1 audit fixes (step 3a)

The independent audit found one behavioural difference and several doc gaps; all were fixed:

* `kotlin_ws` lacked U+00A0, U+2007 and U+202F (Kotlin `trim()` removes them, Java's
  `Character.isWhitespace` does not, so the first port copied the wrong set): through host
  JNI, `firstFile` returned `\u00A0a.txt\u00A0` where the old Kotlin returned `a.txt`. Fixed
  and covered by an old-Kotlin oracle in `CoreHfTest`.
* The escaped row text format was replaced by a flat `String[]` (4 strings per row); no
  format to keep in sync across Rust and Kotlin.
* Cleanups: shared `tree_array` helper, no redundant `is_finite` on JSON numbers, no UTF-16
  buffer for paths of at most 512 bytes.
* The U+FFFD surrogate cut and serde_json strictness are documented deviations.
* Docs: 8 sample bodies (not 10), JNI benchmark scope (no JSONObject build), speedup ranges
  from the logs, `TESTING.md` overview (20 classes, 19 Rust tests, `CoreHfTest`,
  `TreeBench.java`), step 3a rollback line.

## Step 3b (v1.38.0, audit fixes v1.38.1): Hugging Face metadata and search JSON parsing

The second slice of step 3: the search row extraction of `Datasets.search` and the pure part
of `Datasets.fetchMeta`. New file `appcore/src/hfmeta.rs` (same `serde_json` 1.0.157; no new
crate):

* `search_rows(body) -> Vec<SearchRow>` (`id`, `downloads: i64`, `likes: i64`): every object
  element of the catalogue search response; `id` follows org.json `optString` (empty when
  absent or null; non-string values become their JSON text), counts use the 64-bit reader
  `json_long` (JSON integer as is with saturation above `i64::MAX`, decimals truncated, strings
  trimmed and parsed as `i64` or a finite `f64`; exact rule and known differences from
  org.json 20240303 in `hf.rs`); a non-object element stops the page and keeps the rows before
  it; an invalid body or non-array → no rows. `search_row_fields` is the JNI form: 3 strings per row (id, downloads
  decimal text, likes decimal text).
* `meta_json(id, body, splits_body) -> String`: the metadata object of `Datasets.fetchMeta`
  built with the rules of the replaced Kotlin code — `cardData.configs[].data_files[]`
  patterns as `configFiles` entries `{config, split, path}` (only when config and path are
  non-empty; split names are collected even with an empty path), `cardData.dataset_info` as
  an object or an array (array entries merged in order), served configs and splits from the
  `/splits` body first with card names filling gaps (deduplicated, first-seen order), license
  as the compact JSON text of a non-string value (e.g. `["cc-by-sa-3.0","gfdl"]`) or
  `(not declared in cardData)` when empty, `sha` with `lastModified` as fallback, `gated`
  text (default `"false"`), `lastModified`, `downloads` (default 0; 32-bit `json_int` reader:
  a JSON integer's low 32 bits, a string truncated and saturated). An invalid metadata body
  returns "" (Kotlin answers `{"ok":false,"error":"parse error"}` without a splits request);
  an invalid splits body adds no served names. Keys are written in alphabetical order by the
  serde map; the Kotlin callers read keys by name. Deliberate difference: serde_json is strict
  on malformed JSON (no single quotes, trailing commas or trailing text); Hugging Face serves
  strict JSON.
* Bridge: `nativeSearchRows(body) -> String[]` (flat) and `nativeMetaJson(id, body,
  splits_body) -> String` (23 functions in total). `CoreNative.kt`: `SearchRow`, fail-safe
  `searchRows` (a malformed row is skipped), `metaJson`.
* Kotlin callers: `Datasets.search` builds the existing JSONArray rows from `searchRowsOf`;
  `Datasets.fetchMeta` keeps the HTTP order and the error object; since v1.38.1 it parses the
  metadata body in the core (`metaJson(id, body, "")`) before the splits request, so every
  invalid body gives `parse error` without a splits request (v1.38.0 checked only the first
  character), and builds the JSONObject from `metaFromBodies(id, body, splits)` (or from the
  pre-built text when the splits request fails). Tree row JSON, the metadata object keys, the
  manifest JSON and the prefs keys are unchanged.
* Tests: 4 new Rust tests in `hfmeta.rs` since v1.38.1 (23 host tests on Windows: 7 System
  checks + 7 hash + 5 hf + 4 hfmeta; 24 on Unix hosts). New host JVM test `CoreMetaTest` (3 tests):
  `searchRowsOf` against the replaced Kotlin row loop on the saved `fineweb` response and
  invalid/partial bodies; `metaFromBodies` against the replaced Kotlin metadata code on 11
  cases (the five saved real shapes, array dataset_info, empty license, gated strings, numeric
  strings, missing fields) plus parse errors; `configSplitIndex` on the Rust-built metadata
  (4 configs, 3 splits, 12 configFiles). 141 JVM tests in 21 classes.
* Benchmarks: `tools/MetaBench.java` (new; org.json 20240303, the replaced Kotlin code),
  `tools/CoreBench.java` (`-Dima.meta=`; JNI search field digest and metadata text digest),
  `appcore/examples/bench.rs` (`IMA_META_BENCH`) — numbers below.
* Sizes: `libima_core.so` 534,408 B (arm64-v8a, +22,056), 594,512 B (x86_64, +24,648);
  APK 12,366,397 B (+20,032); build 511, 58s, 0 warnings; v1.38.1: APK 12,366,773 B, build
  512, 3m 50s, libraries unchanged.
* Not done: the gated metadata path was not triggered on the emulator (no token saved); the
  `JSONObject(text)` read of the returned metadata text stays in Kotlin; `DatasetsResults`,
  `DatasetSummary` JSON and prefs JSON stay in Kotlin (step 3c); the search status line count
  was not captured as a UI node by the emulator script (the rows rendered); no phone
  benchmark.

### v1.38.1 audit fixes (step 3b)

The independent audit found one behavioural difference and several documentation gaps; all
were fixed:

* `fetchMeta` request order: the old Kotlin code parsed the metadata body before the splits
  request, but v1.38.0 only checked that the body starts with `{`, so a `{`-prefixed malformed
  body still sent the splits request. Since v1.38.1 `Datasets.fetchMeta` calls
  `CoreNative.metaJson(id, body, "")` first; an invalid body returns `parse error` at once and
  a failed splits request reuses the pre-built text. The result object is unchanged.
* Numeric rules: `search_rows` counts use the 64-bit `json_long` reader and `meta_json`
  `downloads` the 32-bit `json_int` reader. `hf.rs` now states the exact rules and the known
  differences from org.json 20240303 (padded or signed numeric strings such as `" 12 "` and
  `"+5"` give 0 there; numeric strings beyond 64-bit range wrap to the low bits there;
  `1e400` reads as 0 there and is an invalid body here). New Rust test
  `counts_pin_the_documented_numeric_rule`; no non-test Rust code changed, so the libraries
  are unchanged (534,408 B / 594,512 B).
* Docs corrected: the swapped 32-bit/64-bit sentence above; the digest claim (field digests
  equal for Java org.json and pure Rust; the JNI search digest equals both; the JNI metadata
  text digest equals the pure Rust text digest — the JNI metadata harness prints a text digest
  only); the v1.38.0 emulator evidence (search: 20 rows in the saved response, 14 visible;
  metadata: one loaded row captured, manifest and Hardware "1 of 16 files on disk"; Storage
  `PARTLY INTERNAL`, percent not captured in build 511). The v1.38.0 release body is PATCHed.
* Left optional (audit's design notes, no behaviour gain): splitting `meta_json` into
  card/served/assembly helpers, merging `json_long` / `json_int`, CoreNative per-domain
  facades.

## Step 3c (v1.39.0, audit fixes v1.39.1): saved Datasets JSON (search results, summary, metadata)

The last Datasets-tab JSON slice of step 3: the saved search results and the stored dataset
summary / metadata facts. New file `appcore/src/prefs.rs` (same `serde_json` 1.0.157; no new
crate):

* `Results`, `Row` (`query`, `saved_at`, rows `id`, `downloads`, `likes`).
  `results_from_search(query, body, saved_at)` maps the rows of `hfmeta::search_rows(body)`
  (since v1.39.1: the same parser as the display rows — id as JSON text when not a string,
  counts through the 64-bit reader with numeric strings, a non-object stops the page; v1.39.0
  parsed the raw body itself with string-only ids and JSON-number-only counts), reads each
  `i64` count through a double, clamps it to 0..1,000,000,000 and truncates (the old `intOf`
  on the `Long`), then applies the result clamps; ids are trimmed and cut to 200 UTF-16 units,
  duplicate ids keep the first place, at most 20 rows; an invalid body gives no rows. `results_from_json` / `results_to_json` read and write the stored object
  `{query, savedAt, rows}` (keys written alphabetically by the serde map, read by name); query
  trimmed and cut to 200, `savedAt` at least 0 (a stored `savedAt` must be a JSON integer in
  `i64` range, else 0, as in the old `when`), ids trimmed and cut to 200, empty ids dropped,
  duplicate ids keep the first place, 20 rows. `results_fields` (flat 3 strings per row: id,
  downloads decimal text, likes decimal text) and `results_json(query, saved_at, fields)` are
  the JNI forms; `count_text` writes integers and decimal values without a lossy `i32` cast.
* `Summary` (`id`, `files`, `bytes`, `gated`, `saved_at`) and `Meta` (`id`, `gated`, `sha`):
  `summary_from_json` / `meta_from_json` need a JSON string `id` (else the default), read
  `gated` / `sha` only as JSON strings, clamp `files`, `bytes`, `savedAt` to at least 0 through
  `json_int` / `json_long` and trim / cut strings (id 200, gated 20, sha 64) with
  `hf::trim_kotlin` / `hf::take_utf16` (now `pub(crate)`). `summary_to_json` /
  `meta_to_json` apply the same clamps (the old writer stored the fields as given;
  `fromTree`, `metaOf` and `fromJson` already clamped them). `summary_fields` / `meta_fields`
  are `String[5]` / `String[3]`, `summary_json` / `meta_json` build the text from them.
* Deliberate differences (as in steps 3a/3b): serde_json is strict on malformed JSON; numeric
  strings in `files` / `bytes` follow the `json_int` / `json_long` rules of `hf.rs` (org.json
  `optInt` / `optLong` differ for padded, signed or out-of-range strings).
* Bridge: 7 new functions (30 in total): `nativeResultsFromJson` (flat `String[]`: query,
  savedAt, row count, then id, downloads, likes per row), `nativeResultsFromSearch`,
  `nativeResultsJson` (flat rows in, JSON text out), `nativeSummaryFromJson` (`String[5]`),
  `nativeSummaryJson`, `nativeMetaSavedFromJson` (`String[3]`), `nativeMetaSavedJson`; helper
  `jstrs`. `CoreNative.kt` adds fail-safe `resultsFromJson`, `resultsFromSearch`, `resultsJson`,
  `summaryFromJson`, `summaryJson`, `metaSavedFromJson`, `metaSavedJson`.
* Kotlin callers: `DatasetsResults.fromSearch(query, body, savedAt)` takes the raw body
  (`Datasets.search` returns it, "" on a non-200 answer; `DatasetsScreen.doSearch` builds the
  display rows with `searchRowsOf` as before), `toJson` / `fromJson` call the core, `clamped`
  is `fromJson(toJson(r))`; org.json was removed from `DatasetsResults.kt`.
  `DatasetSummary.toJson` / `fromJson` / `metaToJson` / `metaFromJson` call the core;
  `fromTree`, `metaOf`, `countVerified` stay in Kotlin. Stored JSON shapes and prefs keys
  (`datasets_results_json`, `datasets_summary_json`, `datasets_meta_json`) are unchanged; the
  summary JSON written by v1.38.1 is read by the Rust core (emulator check).
* Tests: 4 Rust tests in `prefs.rs` since v1.39.1 (27 host tests on Windows: 7 System checks +
  7 hash + 5 hf + 4 hfmeta + 4 prefs; 28 on Unix hosts): row rules of the composed path (`"5"`
  row, `"12"` → 12, `" 3 "` → 3, decimals, non-object stops the page, invalid bodies),
  `utf16_cuts_end_in_replacement_char` (U+FFFD), stored JSON round trip, defaults and edge
  cases (`rows` non-array, `savedAt` above `i64`, `5.5` → 0), summary / metadata clamps. New
  host JVM test `CoreSavedTest` (3 tests): `resultsFromSearchMatchesTheOldKotlin` (10 bodies ×
  3 queries against the v1.38.1 composed path `oldFromSearch(q, Datasets.searchRowsOf(body), …)`
  since v1.39.1), `resultsJsonMatchesTheOldKotlin` (13 stored JSON cases and round trips;
  quotes and newlines survive), `summaryAndMetaJsonMatchTheOldKotlin` (9 summary + 8 metadata
  stored JSON cases).
  `DatasetsResultsTest` inputs are raw bodies; 144 JVM tests in 22 classes.
* Benchmarks: `tools/SavedBench.java` (new; org.json 20240303, the replaced Kotlin code),
  `tools/CoreBench.java` (`-Dima.saved=`; JNI `resultsFromSearch` -> `resultsJson` ->
  `resultsFromJson` with the Kotlin list decode), `appcore/examples/bench.rs` (`IMA_SAVED_BENCH`)
  — numbers below.
* Sizes: v1.39.0 `libima_core.so` 565,816 B (arm64-v8a, +31,408), 633,416 B (x86_64,
  +38,904); APK 12,394,653 B (+27,880); build 513, 54s; v1.39.1: 563,224 B and 629,720 B
  (30 exports), APK 12,391,577 B, build 514, 3m 44s; 0 warnings in both., 0 warnings.
* Not done: the other prefs JSON (`datasets_form_json`, training, experiment and vocabulary
  forms through `PrefsJson`, `PrototypePrefs`) and the `JSONObject(text)` read of the metadata
  text stay in Kotlin for a later step; no phone benchmark.

### v1.39.1 audit fixes (step 3c)

The independent audit found one behavioural difference and smaller gaps; all were fixed:

* Saved-row parity: v1.38.1 saved the rows built by `Datasets.search` → `searchRowsOf`
  (`hfmeta::search_rows`) → `DatasetsResults.fromSearch(JSONArray)`. v1.39.0's
  `results_from_search` parsed the raw body itself, so `{"id":5}` was saved as `"5"` before and
  dropped, numeric-string counts (`"12"`) were read before and gave 0, and a non-object element
  stopped the page before but was skipped. Since v1.39.1 `results_from_search` maps
  `hfmeta::search_rows` and clamps each `i64` count through a double (the old `intOf` on the
  `Long`): one owner for search rows, the v1.38.1 saved output is restored for every body.
* Tests: `prefs.rs` 4 tests (new `utf16_cuts_end_in_replacement_char`; stored `rows` non-array
  and `savedAt` above `i64`); `CoreSavedTest` oracle is the composed v1.38.1 path;
  `DatasetsResultsTest` expects the `"5"` row. `tools/SavedBench.java` prints UTF-8 bytes
  (50,198, was 50,080 chars); stale comments fixed (`CoreNative.kt`, `Datasets.kt`,
  `DatasetsResults.kt`); `TESTING.md` overclaim about which `prefs.rs` tests cover quotes,
  newlines, emoji and 200-unit cuts corrected.
* Sizes and bench: libraries 563,224 B / 629,720 B (−2,592 / −3,696; the composed parser
  removes the duplicate body parsing), APK 12,391,577 B, build 514, 3m 44s, 0 warnings, `ima_core`
  0.5.1; bench one session mean / best Java 2.810 / 2.343 ms, pure Rust 0.565 / 0.397 ms, JNI
  0.822 / 0.688 ms, digest `66eacf65…1ff28` equal in all three.
* Emulator (build 514 over v1.39.0 data): `ima_core 0.5.1 (Rust)`, updater before `latest
  release: v1.39.0` (17:04:37), `fineweb` rows, saved caption and 14 rows again after a tab
  switch, wikitext metadata and row, updater after `latest release: v1.39.1` (17:11:10),
  0 crash lines. The v1.39.0 release body is PATCHed with a correction note.
* Left optional (audit design notes, no behaviour gain): dropping the test-only
  `DatasetsResults.clamped` round-trip wrapper; removing the double clamp in `results_json`.

## Step 3d (v1.40.0, audit fixes v1.40.1): saved screen-form JSON (Datasets, Training, Training extras, Vocabulary, Experiments)

The last org.json form code of step 3. New file `appcore/src/forms.rs` (1,142 lines in v1.40.0,
1,215 lines in v1.40.1, same
`serde_json` 1.0.157 now with the `arbitrary_precision` feature; no new crate):

* `DatasetsForm` (`query`, `dataset_id`, `selected`), `TrainingForm` (`optimizer`,
  `chunk_tokens`, `max_chunks`, `fixed_cycles`, `ckpt_every`, the eight raw switches),
  `TrainingExtras` (`token_key`, `prompt`, `scope`, `domain`, `max_tokens`), `VocabularyForm`
  (`source_key`, `sample_index`) and `ExperimentForm` (`exp_id`, `chunks`, `chunk_tokens`,
  `file_a`, `file_b`): each has `clamped`, `from_json`, `to_json` and the flat JNI
  `*_fields` / `*_from_fields`. Clamps and defaults are those of the v1.39.1 Kotlin objects:
  Datasets query / id 200, paths 512, empty dropped, de-duplicated in order, at most 200,
  only JSON strings; Training offered optimizer / chunk tokens / cycles / checkpoint interval,
  `maxChunks` 0..1,000,000 (a stored negative falls back to 4), switch keys: the raw name
  first and the v1.28.0 engine-like key only when the raw key is absent; Training extras key
  trimmed and cut to 1,024, prompt only cut to 2,048 (spaces stay, an empty stored prompt
  stays empty), scope 0..5, domain 0..1, stored length below 1 → 8, over 64 → 64, live 1..64;
  Vocabulary key 1,024, sample index 0..3 else 1; Experiment id in 1..13 (an exact mirror of
  `ExperimentDefs.DEFS`, pinned by `ExperimentFormTest.storedIdsMatchTheCatalog`), chunks
  1..256 (stored below 1 → 4), chunk tokens 8/16/24/32, file keys JSON strings only, trimmed
  and cut to 1,024. `training_config_json(form, flip_scale)` is the one owner of the engine
  config keys of `Apply config` / `Start training`: `optimizer`, `flipScale` (a JSON number;
  1.0 is written `1.0`, read by the engine's `strtod`; a non-finite value becomes 1.0 — the
  old org.json call threw), `recurrentEnabled`, `adaptiveDepth`, `fixedCycles`, `maxCycles` 4,
  `engramEnabled`, `engramNgramEnabled = engram && ngram`,
  `engramAssocEnabled = engram && ngram && assoc`, `mtpEnabled`, `aclEnabled`, `binaryKvCache`.
* org.json 20240303 field rules, probed against the real jar: `optInt` reads a number as
  `BigDecimal.intValue()` (integer part truncated toward zero, low 32 bits: `16.9` → 16,
  `5000000000` → 705032704, `1e30` → 1073741824, `1e32` and larger → 0; negative like
  `-16.9` → -16). A string value follows org.json 20240303 `JSONObject.stringToValue`
  (corrected in v1.40.1; the v1.40.0 text claimed a strict JSON-number check): a plain
  integer string (no `.`, `e`, `E`, not `"-0"`) must be `-?(0|[1-9][0-9]*)`, so `"04"`,
  `"00"`, `"-04"` and `"-00"` stay strings and give the fallback; a string with `.` or an
  exponent is read as a decimal, including `"5."` → 5, `"4.e1"` → 40, `"04.5"` → 4,
  `"-04.5"` → -4, `"01e1"` → 10, `"004e1"` → 40, `"45.e-1"` → 4, `"0."` → 0, `"-0"` → 0,
  `"1e02"` → 100, `"1e000000000000000000000000002"` → 100. When `BigDecimal` fails because
  the scale (`frac - exp`) does not fit an `i32` (exponent beyond about 2.1 billion),
  org.json retries `Double.valueOf`: a non-zero value with a huge positive exponent becomes
  Infinity and gives the fallback (`"1e3000000000"`, `"1e2147483649"`), a huge negative
  exponent underflows to 0 (`"1e-3000000000"`, `"4e-3000000000"`, `"1e-2147483648"`,
  `"1e-99999999999999999999"`), a zero mantissa stays 0 (`"0e3000000000"`); `"1e2147483648"`
  still fits the scale and gives 0. `" 4"`, `"+4"`, `"0x1"`, `".4"`, `"4.e"`, `"4e+"`,
  `"64 MB"`, `"NaN"` give the fallback. `decimal_int_ex(text, string_value)` implements both
  paths; `opt_int` reads `Number::as_str()` (available with `arbitrary_precision`) and
  string values through it; `optBoolean` takes a boolean or the strings `"true"` / `"false"`
  ignoring case; only an exact optimizer name string counts. `hf::parse_finite` (new) restores the old rule of `hf.rs`, `hfmeta.rs` and
  `prefs.rs` that a number outside the finite `f64` range (`1e400`) makes the body invalid:
  enabling `arbitrary_precision` makes serde_json accept such numbers, so those three modules
  call `parse_finite` and keep their behavior (their 27 earlier tests pass unchanged).
* Deliberate differences (as in steps 3a-3c): serde_json is strict on malformed JSON; an
  object with a duplicate key keeps the last value here while org.json 20240303 throws (the
  old code gave the defaults). No form the app writes has duplicate keys. Stored JSON
  shapes and prefs keys (`datasets_form_json`, `train_form_json`, `train_extras_json`,
  `vocab_form_json`, `exp_form_json`) are unchanged; keys are written in alphabetical order by
  the serde map and read by name; JSON written by v1.39.1 loads in the core (emulator check).
* Bridge: 11 new functions (41 in total): `nativeDatasetsFormFromJson`,
  `nativeDatasetsFormJson`, `nativeTrainingFormFromJson`, `nativeTrainingFormJson`,
  `nativeTrainingConfigJson(fields, flipScale)`, `nativeTrainingExtrasFromJson`,
  `nativeTrainingExtrasJson`, `nativeVocabularyFormFromJson`, `nativeVocabularyFormJson`,
  `nativeExperimentFormFromJson`, `nativeExperimentFormJson`; forms cross as flat
  `String[]`, switches as `1` / `0`. `CoreNative.kt` adds fail-safe wrappers.
* Kotlin callers: the five form objects keep their data classes, constants, spinner helpers
  (`TrainingForm.*Index`), `DatasetsForm.keepListed` and prefs glue `load` / `save`; `toJson`
  and `fromJson` call the core, `TrainingForm.configJson` calls `trainingConfigJson`,
  `clamped(f)` is `fromJson(toJson(f))`; org.json was removed from all five files;
  `PrefsJson.str` is removed (`PrefsJson` keeps `load` / `save`). `PrototypePrefs` stays
  Kotlin (primitives, not JSON).
* Tests: 8 Rust tests in `forms.rs` (35 host tests on Windows: 7 System checks + 7 hash +
  5 hf + 4 hfmeta + 4 prefs + 8 forms; 36 on Unix hosts): old rules and round trips per form,
  engine config keys and gating, org.json number/string rules pinned, UTF-16 cut test. New
  host JVM test `CoreFormsTest` (7 tests in v1.40.0, 8 since v1.40.1): the v1.39.1 org.json
  code is the oracle over a corpus of tricky stored bodies (with the v1.40.1 numeric-string
  bodies added), stored-text field equality (numbers by value), round trips, `clamped`,
  catalog ids, non-finite scale, duplicate-key difference, `null` input; since v1.40.1 the
  old clamp bodies are inlined in the oracle (`old*Clamped`, so `toJson` and `clamped` are
  checked against independent code) and `kotlinChoiceListsAndDefaultsArePinnedByTheCore`
  round-trips every Kotlin optimizer, chunk-token, cycle, checkpoint-interval, scope, domain,
  sample-index, experiment-id and chunk-token choice and default through the core. 152 JVM
  tests in 23 classes; the five existing form test classes are unchanged.
* Benchmarks: `tools/FormsBench.java` (new; org.json 20240303, the replaced Kotlin code),
  `tools/CoreBench.java` (`-Dima.forms=1`; JNI through the `CoreNative` wrappers, 16 calls per
  run), `appcore/examples/bench.rs` (`IMA_FORMS_BENCH=1`) — numbers below.
* v1.40.1 audit fixes (found by the v1.40.0 audit): (1) the org.json numeric-string rule
  above (leading-zero integer strings stay strings; trailing-dot/leading-zero decimals and
  the `i32` scale overflow → `Double` path were missing); `forms.rs` test asserts 35 new
  pinned string cases, `CoreFormsTest` corpus adds 32 bodies; (2) the `CoreFormsTest` oracle
  was partly circular for four forms (`old*ToJson` called the new `clamped`), now it calls
  inlined v1.39.1 clamp bodies; (3) the Kotlin spinner lists and defaults had no pin against
  the core constants — the new test covers them; (4) docs wording ("strict JSON-number
  check", oracle claim, stale `PROJECT_STATUS.md` status row) corrected. 152 JVM tests in 23
  classes, 35 Rust tests on Windows, `ima_core` 0.6.1, libraries 649,848 / 726,320 B (41
  exports), APK 12,469,809 B `04fa17d1…255dab7`, build 516 (1m 27s incremental after the
  failed first run, 0 warnings). No behavior change for JSON numbers or for any JSON the app
  writes.

## Step 4a (v1.41.0): dataset metadata read in the core (typed `Meta`, flat fields)

The first item of roadmap 4: the `Datasets.metaFromBodies` `JSONObject(text)` read. `appcore/src/hfmeta.rs`:

* New structs `ConfigFile { config, split, path }` and `Meta { id, sha, license, gated,
  last_modified, downloads, configs, splits, config_files }`. `meta(id, body, splits_body) ->
  Option<Meta>` replaces `meta_json -> String`; `None` = the metadata body is not a JSON object
  (Kotlin gives `ok=false`, `error="parse error"`). Every rule is unchanged: `cardData.configs[]`
  config names and `data_files[]` patterns, `cardData.dataset_info` object or array, served
  config/split names first and card names that are not already present, license text or
  `"(not declared in cardData)"`, `sha` with `lastModified` fallback, `gated` default `"false"`,
  32-bit `downloads` reader, strict serde_json, invalid splits body adds no served names.
* `meta_fields(&Meta) -> Vec<String>`: id, sha, license, gated, lastModified, downloads (decimal
  text), config count, configs…, split count, splits…, config file count, then config, split,
  path per config file. Thin bridge `nativeMetaFields` returns it as a flat `String[]` (empty
  array on `None`) and replaces `nativeMetaJson`; 41 JNI exports (unchanged count).
* Kotlin: `CoreNative.metaFields(id, body, splitsBody): List<String>` (fail-safe); new
  `Datasets.Meta` data class (`ok = false`, `error = ""`, `id`, `sha`, `license`, `gated =
  "false"`, `lastModified`, `downloads = 0`, `configs`, `splits`, `configFiles: List<ConfigFile>`,
  nested `ConfigFile(config, split, path)`); `fetchMeta` and `metaFromBodies` return `Meta`
  (the first request parses with `metaFields(id, body, "")`; an empty list is "parse error"
  before the splits request; a failed splits request reads the pre-fetched fields);
  `Datasets.metaFromFields` reads the flat list: fewer than 6 fields → parse error, missing items
  stay defaults, counts are capped to the list size, loops/odd lists never throw;
  `configSplitIndex(meta: Meta)` builds the same `ConfigSplitIndex`; `DatasetSummary.metaOf(id,
  meta: Datasets.Meta)`; `DatasetsScreen` (`currentMeta: Datasets.Meta?`, `renderMeta`,
  `loadTree`, `beginDownload`) and `Auto.downloadDefault` use the typed fields.
* Removed: `hfmeta::meta_json`, `nativeMetaJson`, `CoreNative.metaJson`, `Datasets.metaFromText`
  and the metadata `JSONObject(text)` read. No stored data changes: manifest, saved-meta JSON,
  form JSON and prefs keys are unchanged.
* Tests: `CoreMetaTest` 4 tests — the org.json oracle `oldMeta` stays and is compared with the
  typed result through `metaView(Meta)`; spot checks on id, sha, license, gated, lastModified,
  downloads, configs, splits and `configFiles[0]`; new `metaFieldsPinTheFlatJniLayout` checks
  the flat field list through `CoreNative.metaFields` (20 fields for a small body, empty list
  for invalid bodies, header defaults and zero counts). `DatasetSummaryTest` builds
  `Datasets.Meta`. Rust tests in `hfmeta.rs` (4) are rewritten against `Meta` / `meta_fields`.
* Bench tools: `examples/bench.rs` times `meta` + `meta_fields`; `tools/CoreBench.java` calls
  `CoreNative.metaFields` and prints the same canonical field digest as `tools/MetaBench.java`
  (org.json baseline, unchanged). Results in the Benchmarks section (Step 4a).
* Checks: build 517 (4m 34s, 0 warnings, 153 JVM tests in 23 classes), 35 Rust tests on Windows
  (36 on Unix), libraries 645,056 / 722,928 B, APK 12,473,901 B `1d324407…27d0a2`, `ima_core`
  0.7.0, versionCode 71; emulator: `Salesforce/wikitext` metadata card (4 configs, 3 splits,
  license, gated false, last modified), file rows with config/split tags, saved inspection
  restored, 0 crash lines; updater before `latest release: v1.40.1`, after `v1.41.0`.
* Audit fixes (v1.41.1): `CoreMetaTest` 5 tests — new `metaFromFieldsIsFailSafeOnShortAndOddLists` calls `Datasets.metaFromFields` directly (0..5 fields → parse error; absent, negative or non-numeric counts → 0; huge counts capped to the list size; truncated triples and extra tail fields never throw), KDoc exact; `meta_fields` preallocates `9 + …` (same output, `ima_core` 0.7.1); README install/Releases record, CHANGELOG dates, bench counts and wording, the 85-byte splits note and the JNI timeline corrected. Build 518 (4m 59s, 0 warnings, 154 JVM tests), libraries 645,056 / 722,944 B, APK 12,473,897 B `14405f8f…d3a2fa02`, versionCode 72; emulator: install over v1.41.0 data, `ima_core 0.7.1 (Rust)`, restored typed metadata card, 0 crash lines; benches not re-run (output unchanged).

## Step 4b (v1.42.0): Datasets download status lines (`DownloadText`)

The Rust migration roadmap item 4 lists the remaining small pure modules one at a time;
`DownloadText` is the first. The Kotlin object built four status lines and two fixed texts for
the Datasets-tab download batch (v1.33.0); the strings are UI text only and no data format
depends on them. Moving them puts all Datasets-tab text in the core and keeps the existing
`DownloadTextTest` as the parity oracle through the host library.

- `appcore/src/download.rs` (99 lines): `IDLE` = `"Idle."`, `BUSY` = `"A download is already
  running"`; `begin(files, target)` = `"Downloading N file(s) → target…"`;
  `progress(index, files, target, path, have, total)` = `"Downloading i/N → target: path\n"` +
  `fmt_bytes(have)` + `" / "` + `fmt_bytes(total)` (the shared `fmt_bytes` of `lib.rs`, the same
  sizes as the manifest text and UI `fmtBytes`; aligned to `Locale.US` in v1.42.1); `failed(path, error)` = `"Failed path: error"`;
  `finished(ok, files, target)` = `"Download finished: ok/N files verified → target."`. Counts
  are `i32` and sizes `i64`, matching the Kotlin signatures; counts, Unicode (arrow, ellipsis,
  emoji) and newlines pass through unchanged; the core does not clamp caller numbers. 2 host
  unit tests.
- `appcore/src/bridge.rs`: 5 new exports (46 in total): `nativeDownloadBegin(files, target)`,
  `nativeDownloadProgress(index, files, target, path, have, total)`,
  `nativeDownloadFailed(path, error)`, `nativeDownloadFinished(ok, files, target)` return the
  text; `nativeDownloadFixed()` returns `String[2]` = idle, busy.
- Kotlin: `CoreNative.kt` adds fail-safe wrappers (`downloadBegin`, `downloadProgress`,
  `downloadFailed`, `downloadFinished` → `""` on a failed call; `downloadFixed` → empty list);
  `DownloadText.kt` becomes a thin wrapper: `IDLE`/`BUSY` read lazily from the core (`""` on a
  failed call), the four functions delegate. `DatasetsScreen` is unchanged.
- Tests: `DownloadTextTest` (3 tests; 4 since v1.42.1: adds `byteSizesIgnoreTheDefaultLocale` under `Locale.GERMANY`) — the two v1.33.0 tests are unchanged and now run through
  JNI; new `byteUnitsAndFixedLinesComeFromTheCore` checks the flat fixed list, unit boundaries
  0 B / 1 B / 1023 B / 1024 B / 2.0 KB / 1 MB / 1.50 GB against the UI `fmtBytes`, a literal
  `1.00 GB / 1.0 KB`, Unicode/emoji/newline pass-through and a zero count. Rust tests in
  `download.rs` (2) pin the same lines; 37 Rust tests on Windows (38 on Unix).
- Audit fixes **v1.42.1**: `Ui.fmtBytes` uses `Locale.US` (same `.` as the core `fmt_bytes` on
  decimal-comma locales); build 520 (3m 35s, 0 warnings, 156 JVM tests), APK 12,480,481 B
  `ab7b4875…50514842d`, versionCode 74; `ima_core` stays 0.8.0, libraries unchanged.
- No benchmark: the four status lines are plain text formatting (microseconds at most) and run
  at most once per progress tick (120 ms throttle) per file; the step is for one core in Rust,
  not for speed.
- Checks: build 519 (4m 43s, 0 warnings, 155 JVM tests in 23 classes), 37 Rust tests on Windows
  (38 on Unix), libraries 651,384 / 729,880 B (46 exports each), APK 12,480,461 B
  `ef2af695…08b6951e`, `ima_core` 0.8.0, versionCode 73; emulator: install over v1.41.1 data,
  subtitle `ima_core 0.8.0 (Rust)`, restored Datasets card, a real download of
  `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB) showed `Download finished: 1/1
  files verified → microSD (SDCARD).` from the core, the progress line was too fast to capture in a UI dump, manifest `5 verified files · 2.9 MB · 0 duplicates`, 0 crash lines; updater before
  `latest release: v1.41.1`, after `v1.42.0`. No behavior change; stored data, prefs keys and
  the engine interface are unchanged.

## Step 4c (v1.43.0, audit fixes v1.43.1): dataset config/split resolution (`ConfigSplit`)

The Rust migration roadmap item 4 lists the remaining small pure modules one at a time;
`ConfigSplit` is next after `DownloadText`. The Kotlin class `ConfigSplitIndex` (v1.11.0) maps a
repository file path to its dataset config and split: card globs, split names in file names and
folders, config folders, the single-config rule, data-file names and the `label` / `tag` display
texts; `DatasetsScreen` calls it for each shown file row (60 rows), for the manifest text and
for the dataset card. The rules moved to the core; `ConfigSplitIndexTest` (9 tests, v1.11.0)
stays the parity oracle through the host library.

- `appcore/src/configsplit.rs` (491 lines since v1.43.1): `Pattern { path, config, split }`,
  `patterns_from_fields` (three flat fields each; a short tail gives `""`), `normalize` (empty
  names dropped, duplicates keep their first position), `fixed_fields` (`[config count, configs…,
  split count, splits…]`), `is_data_name` (lower case, one compression suffix stripped, a known
  data extension before the last dot; `.csv` and `file.gz` are not data names), `label` (`?` for
  an unknown part, `config/split unknown` for both), `tag` (`  · config/split`), `compile_glob`,
  `glob_match` and `resolve(configs, splits, patterns, path)`. The replaced Kotlin `glob` built
  a Java regex (`*` → `[^/]*`, `**` → `.*`, `?` → `[^/]`, `Regex.escape` for the rest); the core
  matches the same tokens directly (no regex crate, no new dependency): `**` keeps the Java rule
  that `.` does not match a line terminator (`\n`, `\r`, U+0085, U+2028, U+2029), `*` and `?`
  do not cross `/`, every other character is literal. `glob_match` is a dynamic program over
  the token positions (`O(tokens × characters)` time, `O(tokens)` memory, no recursion, no
  backtracking), so a card glob with many `*` / `**` tokens cannot take exponential time on a
  long file name (v1.43.1; the v1.43.0 code used recursive matching with backtracking). Literal
  characters are counted in UTF-16 code units like Kotlin `String.length`; a tie keeps the
  earlier pattern. One deliberate difference from the old Kotlin code: a literal non-BMP
  character in a glob (for example an emoji) matches that character as one character; the old
  `Regex.escape` quoted each UTF-16 half separately (`\Q…\E\Q…\E`), so such a glob never
  matched. 4 host unit tests (v1.43.1 added `non_bmp_literals_and_many_stars`). The unused
  `Index` type of v1.43.0 is gone: `resolve` is the single entry point and compiles the globs
  for the call (the JNI bridge resolves one path per call).
- `appcore/src/bridge.rs`: 5 new exports (51 in total): `nativeConfigSplitFixed(configs, splits)`
  returns the normalized lists as flat fields; `nativeConfigSplitResolve(configs, splits,
  patterns, path)` returns `String[2]` = config, split; `nativeConfigSplitLabel(config, split)`
  and `nativeConfigSplitTag(config, split)` return the display texts; `nativeConfigSplitIsDataName(base)`
  returns a boolean.
- Kotlin: `CoreNative.kt` adds fail-safe wrappers (`configSplitFixed` and `configSplitResolve`
  return an empty list on a failed call; `configSplitLabel` / `configSplitTag` return `""`;
  `configSplitIsDataName` returns `false`). `ConfigSplit.kt` (87 lines) is a thin wrapper: the
  normalized `configs` / `splits` come from `configSplitFixed` through the fail-safe
  `parseConfigSplitFixed` (counts clamped to the available items, a non-numeric count reads as 0;
  short and odd lists never throw); `resolve` passes the flat pattern triples and returns
  `Pair(r[0], r[1])`; `isDataName`, `label` and `tag` delegate to `CoreNative`.
  `Datasets.configSplitIndex` and `DatasetsScreen` are unchanged.
- Tests: `ConfigSplitIndexTest` 12 tests — the 9 v1.11.0 tests are unchanged and now run through
  the host library; new `normalizedListsAndFixedFieldsComeFromTheCore` (normalization, flat field
  layout, fail-safe parsing of short/odd/negative/huge counts), `tieAndEdgeRulesComeFromTheCore`
  (equal-literal tie, ignored patterns, slash trim, `*` / `**` / `?`, line terminator, regex
  metacharacters, longest split prefix, last config folder) and `dataNameEdgeRulesComeFromTheCore`
  (upper-case extensions, compression suffixes, dot edges). Rust tests in `configsplit.rs` (4
  since v1.43.1) pin the same rules; 41 Rust tests on Windows (42 on Unix).
- Parity probe on the host JVM (temporary Java file, not in the repo): a Java translation of the
  old Kotlin rules (Java regex globs built the way `ConfigSplit.kt` built them, Kotlin list rules)
  against the new core through the host library: 219,926 checks (40,000 random cases plus hand
  cases; random configs, splits, glob patterns with `*`, `**`, `?` and regex metacharacters, paths
  with slashes, Unicode and newlines; fixed fields, resolve, label, tag, isDataName), 0
  differences; plus 7 non-BMP cases added in v1.43.1: 4 differ as documented (old no match, core
  match), 3 match in both, 0 unexpected (`checks=219929 diffs=0 deliberateNonBmp=4 of 7
  unexpected=0`).
- No benchmark: the rules run once per shown file row (60 rows) and once per manifest entry; the
  step is for one core in Rust, not for speed.
- Checks: build 521 (4m 24s, 0 warnings, 159 JVM tests in 23 classes), 40 Rust tests on Windows
  (41 on Unix), libraries 678,664 / 759,896 B (51 exports each), APK 12,518,265 B
  `4a2218ff…9dc541a`, `ima_core` 0.9.0, versionCode 75; emulator: install over v1.42.1 data,
  subtitle `ima_core 0.9.0 (Rust)`, restored Datasets card intact; file row tag `· wikitext-2-v1/validation`;
  manifest labels `[default/test]` / `[default/train]` / `[config/split unknown]`; 0 crash lines.
  Audit fixes v1.43.1: build 522 (3m 9s, 0 warnings, 159 JVM tests), 41 Rust tests on Windows
  (42 on Unix), libraries 678,952 / 760,640 B (51 exports each), APK 12,519,197 B `70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`,
  `ima_core` 0.9.1, versionCode 76; emulator: install over v1.43.0 data, subtitle `ima_core 0.9.1
  (Rust)`, restored Datasets card intact; file row tag `· wikitext-2-v1/validation`; manifest labels `[default/test]` / `[default/train]` / `[config/split unknown]`; 0 crash lines; docs: ARCHITECTURE "pure Kotlin" notes fixed,
  `CoreNative.kt` KDoc example 0.9.1, v1.43.0 release note correction line.

## Step 4d (v1.44.0): spinner index restore (`RestoreIndex`)

The Rust migration roadmap item 4 lists the remaining small pure modules one at a time;
`RestoreIndex` is next after `ConfigSplit`. The Kotlin `restoreIndex` (v1.29.1) chooses the
spinner item after a list rebuild or a Rescan in the Training, Vocabulary and Experiments file
pickers: the item whose key equals the saved key if it is still listed, else the previous
position clamped to the list (0 when the list is empty). `ExperimentsScreen` passes `tokenKey`,
the other pickers the file key, and a rebuilt spinner passes 0. The rule moved to the core;
`RestoreIndexTest` (4 tests, v1.29.1) stays the parity oracle through the host library.

- `appcore/src/restoreindex.rs` (87 lines): `restore_index(keys: &[String], prev_key:
  Option<&str>, prev_pos: i64) -> usize`. Rules: an empty list gives 0; the first key equal
  to `prev_key` wins in list order (`None` never searches; an empty key is a key); otherwise
  `prev_pos` clamped to `0..=len-1` (`i64::clamp`, so `Int.MIN_VALUE` / `Int.MAX_VALUE` land
  in the list). 3 host unit tests (the v1.29.1 cases; duplicate, empty, Unicode and digit
  keys; extreme positions and an empty list).
- `appcore/src/bridge.rs`: 1 new export (52 in total): `nativeRestoreIndex(keys, prevKey,
  prevPos) -> Int`; a null `prevKey` skips the key search (checked on the raw `jstring`
  pointer), an empty one searches for `""`.
- Kotlin: `CoreNative.kt` adds the fail-safe wrapper `restoreIndex(keys, prevKey, prevPos)`
  (0 when the call fails or the result is not a valid index). `RestoreIndex.kt` (15 lines) is
  a thin wrapper: `restoreIndex(items, key, prevKey, prevPos)` maps the items to their keys
  once (`Array(items.size) { key(items[it]) }`) and delegates; the three callers are unchanged.
- Tests: `RestoreIndexTest` 7 tests — the 4 v1.29.1 tests are unchanged and now run through
  the host library; new `duplicateAndEmptyKeysPickTheFirstMatch`,
  `extremePositionsAndSingleItemListsStayInRange` and
  `keysMatchExactlyAcrossUnicodeCaseAndDigits`. 3 Rust tests in `restoreindex.rs` pin the
  same rules; 44 Rust tests on Windows (45 on Unix).
- Parity probe on the host JVM (temporary Java file, not in the repo): a Java translation of
  the old Kotlin rule against the new core through the host library: 300,016 checks (16 hand
  cases + 300,000 random cases: list sizes 0–12 with duplicates and empty, Unicode and digit
  keys; `null`, missing and listed stored keys; positions from -3 to 13, `Int.MIN_VALUE`,
  `Int.MAX_VALUE` and random ints), 0 differences. The keys in the probe are valid Unicode: a key
  with an unpaired UTF-16 surrogate fails `get_string` in `jstr` and reaches the core as an
  empty string (file and SAF names are valid Unicode).
- No benchmark: the rule runs once per spinner rebuild over a few items; the step is for one
  core in Rust, not for speed.
- Checks: build 523 (3m 32s, 0 warnings, 162 JVM tests in 23 classes), 44 Rust tests on
  Windows (45 on Unix), libraries 679,736 / 761,568 B (52 exports each), APK 12,520,089 B
  `6d911c7e…`, `ima_core` 0.10.0, versionCode 77; emulator: install over v1.43.1 data,
  subtitle `ima_core 0.10.0 (Rust)`, restored Datasets card intact; file row tag `· wikitext-2-v1/validation`; manifest labels `[default/test]` / `[default/train]` / `[config/split unknown]`; token picker kept after `Rescan files`; 0 crash lines.

## Step 4e (v1.45.0): token-stream sidecar (`StreamIdentity`)

The Rust migration roadmap item 4 lists the remaining small pure modules. `PrototypePrefs`
holds SharedPreferences primitives (clamps and 0/1 flags) where a JNI call adds nothing;
`StreamIdentity` still used `org.json` for the checkpoint sidecar `stream.json` (`parse` and
`toJson`), a real codec with rules worth pinning in the core and six host tests as the parity
oracle. Moving it first removes `org.json` from the stream-identity path.

- `appcore/src/streamidentity.rs` (226 lines): `Identity { name, bytes, sha256 }`, `tokens()`,
  `parse(text) -> Option<Identity>`, `to_json(name, bytes, sha256) -> String`, `fields`. Rules:
  a JSON object with `version` 1 (`optInt`, default 0); `name` = `optString("name", "")`,
  non-empty and at most 200 UTF-16 units; `bytes` = `optLong("bytes", -1)` at least 0; `tokens`
  = `optLong("tokens", -1)` equal to `bytes / 4`; `sha256` = `optString("sha256", "")` of 64
  lowercase hex digits. `to_json` writes version 1, name, bytes, tokens, sha256 as given; keys
  are alphabetical (serde map) since readers use names. 3 host unit tests.
- `appcore/src/forms.rs`: `decimal_int_ex` generalized to `decimal_low_ex(text, string_value,
  bits)` (low 32 or 64 bits of the BigDecimal value, wrapping; `string_value` gate for plain
  integer strings; huge exponents through the Double fallback); `opt_int` public in the crate
  and new `opt_long` share it, so `bytes` / `tokens` follow org.json 20240303 `optLong`
  (`16.9` → 16, `"16"` → 16, `"04"` / `" 16 "` → default, `5000000000` → 5000000000, `1e30` →
  5076944270305263616, `1e64` / `1e400` → 0, `9223372036854775808` → `i64::MIN`). Form
  behavior unchanged.
- `appcore/src/bridge.rs`: 2 new exports (54 in total): `nativeStreamIdentityParse(text) ->
  String[3]` = name, bytes decimal text, sha256 (null when the text is not a valid version-1
  identity) and `nativeStreamIdentityJson(name, bytes, sha256) -> String`.
- Kotlin: `CoreNative.kt` adds fail-safe wrappers `streamIdentityParse` (null on failure or a
  result that is not 3 fields) and `streamIdentityJson` (`""` on failure). `StreamIdentity.kt`
  (84 lines): `parse` and `toJson` call the core; `org.json` import, `NAME_MAX` and `SHA_RE`
  removed; the data class, `short()`, `read`, `write` and the hash helpers are unchanged.
- Tests: `StreamIdentityTest` 7 tests — the 6 v1.19.0 tests are unchanged and now run through
  the host library; new `oddFieldTypesFollowTheCoreRules`. 3 Rust tests pin the same rules; 47
  Rust tests on Windows (48 on Unix).
- Parity probe on the host JVM (temporary Java file with org.json 20240303, not in the repo):
  60,048 parse checks (48 hand cases + 60,000 random bodies) and 2,000 `toJson` checks, 0
  differences; 1,818 parse checks accepted an identity.
- Deliberate differences from org.json 20240303: serde_json is strict on malformed JSON (no
  single quotes, unquoted keys, trailing commas or trailing text); an object with a duplicate
  key keeps the last value here where org.json throws; a JSON number used as `name` takes the
  core's number text (`1e2` → `1e+2`) where org.json prints `1E+2`; an object or array used as
  `name` takes its compact JSON text with sorted keys here where org.json keeps insertion order.
  No sidecar written by the app hits these cases.
- No benchmark: the sidecar is read once per checkpoint shown; the step is for one core in
  Rust, not for speed.
- Checks: build 524 (3m 28s, 0 warnings, 163 JVM tests in 23 classes), 47 Rust tests on
  Windows (48 on Unix), libraries 686,544 / 770,400 B (54 exports each), APK 12,523,361 B
  `9f1c49e5…`, `ima_core` 0.11.0, versionCode 78; emulator: install over v1.44.0 data,
  subtitle `ima_core 0.11.0 (Rust)`, Checkpoints cards show the stream identity from the core (`stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` on two cards, `stream: not recorded` on two), 0 crash lines.

## Step 4f (v1.45.1): shared org.json field readers (`jsonfields.rs`) and `streamidentity` cleanup

The v1.45.0 audit named three maintenance gaps: the generic org.json 20240303 readers lived in
feature modules (`opt_int` / `opt_long` / `opt_bool` in `forms.rs`, `opt_string` in `hf.rs`),
`streamidentity.rs` had test-only public API, and a duplicate-key test case that never tested a
duplicate key. The last roadmap candidate (prefs glue) is SharedPreferences access only
(`getString` / `putString`, `getInt` / `putInt`), so it stays Kotlin. This step moves code with
no behavior change; the JNI surface is unchanged (54 functions).

- `appcore/src/jsonfields.rs` (new, 245 lines, crate-private): `opt_int`, `opt_long`, `opt_bool`
  and `opt_string` with the org.json 20240303 rules unchanged; `decimal_low_ex(text,
  string_value, bits)` → `decimal_low<const BITS: u32>(text, string_value)`; 2 tests
  (`number_readers_follow_org_json`, `bool_and_string_readers_follow_org_json`).
- `appcore/src/forms.rs` (1,068 lines): moved readers removed, imports from `jsonfields`;
  behavior unchanged (`CoreFormsTest` 8 tests pass). `appcore/src/hf.rs` (331 lines): local
  `opt_string` removed, `json_string` uses the shared one. `hfmeta.rs` imports from `jsonfields`.
- `appcore/src/streamidentity.rs` (248 lines): readers from `jsonfields`; `VERSION`, `NAME_MAX`
  and `SHA_LEN` private; `to_json(id: &Identity)` (uses `Identity::tokens()`); test helper
  builds maps without duplicate keys; `assert!` instead of `assert_eq!(…, true)`; new
  `duplicate_keys_keep_the_last_value`; the object-as-`name` case pins `{"a":2,"b":1}`.
  4 Rust tests (was 3).
- `appcore/src/bridge.rs`: `nativeStreamIdentityJson` calls `to_json(&id)`; names and parameters
  unchanged. `appcore/src/lib.rs`: `mod jsonfields;`, version test `ima_core 0.12.0 (Rust)`;
  `Cargo.toml` / `Cargo.lock` 0.12.0 (crate API: `to_json` takes `&Identity`, constants private).
- Kotlin: `CoreNative.kt` doc example `ima_core 0.12.0 (Rust)` and a v1.45.1 note only;
  no wrapper or caller change. 163 JVM tests in 23 classes, 0 failed.
- No new parity probe: the readers moved without edits, and `CoreFormsTest`,
  `StreamIdentityTest`, `CoreHfTest`, `CoreMetaTest` plus the Rust tests cover the moved code.
- No benchmark: no behavior change.
- Checks: build 525 (5m 7s, 0 warnings, 163 JVM tests), 50 Rust tests on Windows (51 on
  Unix), libraries 688,008 / 770,216 B (54 exports each), APK 12,525,469 B `d2b1bd28…`,
  `ima_core` 0.12.0, versionCode 79; emulator: install over v1.45.0 data, subtitle
  `ima_core 0.12.0 (Rust)`, Checkpoints cards show the stream identity from the core (`stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` on two cards, `stream: not recorded` on three), 0 crash lines.

## Step 4g (v1.49.6): update version compare and network-error text (`netupdate.rs`), cached APK hash via the core

The roadmap named `NetError` and the `Update` hash as candidates. This step moves the two pure
rules of the in-app updater and the Datasets network error text into the core, and replaces the
Kotlin copy of the file hash for the cached update APK with the core `sha256File`. The exception
classification stays in Kotlin (it needs the Java exception types).

- `appcore/src/netupdate.rs` (new, 116 lines): `NET_ERROR_TEXT`, `version_parts(s)` (trim, drop
  one leading `v` then one leading `V`, cut at the first `-`, then the first `+`, split `.`,
  every part a 32-bit decimal number, empty or non-numeric = 0, the Kotlin `toIntOrNull() ?: 0`
  rule), `version_newer(remote, local)` (compare over the longer list, a missing part is 0,
  equal is not newer) and `net_error(kind, message)` (kinds 1 unknown host, 2 socket error,
  3 socket timeout → `NET_ERROR_TEXT`, any other kind → `message`). 4 tests:
  `newer_release_wins_part_by_part`, `missing_or_non_numeric_parts_count_as_zero`,
  `prefixes_suffixes_and_spaces_are_handled`, `network_error_kinds_pick_the_text`.
- `appcore/src/bridge.rs`: `nativeVersionNewer(remote, local)` (jboolean) and
  `nativeNetError(kind, message)` (jstring); 56 exports (was 54, v1.45.0).
- `appcore/src/lib.rs`: `pub mod netupdate;`, module doc bullet, version test
  `ima_core 0.13.0 (Rust)`; `Cargo.toml` / `Cargo.lock` 0.13.0.
- Kotlin: `CoreNative.versionNewer` (fail-safe false) and `CoreNative.netError` (fail-safe
  message), KDoc example `ima_core 0.13.0 (Rust)`; `NetError.text(e)` maps `UnknownHostException`
  → 1, `SocketException` → 2, `SocketTimeoutException` → 3, else 0 and returns
  `CoreNative.netError(kind, e.message ?: e.toString())`; new `UpdateVersion.kt` top-level
  `fun versionNewer(remote, local): Boolean = CoreNative.versionNewer(remote, local)` and
  `Updates.isNewer` calls it; `Updates.sha256Hex(File)` removed, `cachedSha256(f): String?` uses
  `CoreNative.sha256File` and returns null when the core cannot hash the file; `check()` treats
  null as a cache miss (the check still succeeds and offers the download again) instead of
  failing with the hash error.
- Tests: new `UpdateVersionTest` (4 tests); `NetErrorTest` 2 tests unchanged; 189 JVM tests in
  25 classes, 0 failed.
- Known difference (found by the v1.49.6 audit): the core trims with `c.is_whitespace() &&
  c != '\u{00A0}'` (Unicode White_Space minus NBSP) while Kotlin `trim()` uses
  `Character.isWhitespace || Character.isSpaceChar`: NBSP and U+001C–U+001F are trimmed by Kotlin
  and kept by the core, U+0085 is trimmed by the core and kept by Kotlin. No real tag or version
  name uses these characters. Fixed in v1.49.7 (see the audit follow-up below).
- No new parity probe: the Rust tests cover the rules, and `UpdateVersionTest` / `NetErrorTest`
  call the core through JNI on the host. No benchmark: the rules run once per update check.
- Checks: build 538 (2m 31s, 0 warnings, 189 JVM tests), 54 Rust tests on Windows (55 on Unix
  hosts), libraries 692,168 / 774,640 B (56 exports each), APK 12,545,861 B `76c41e1a…`,
  `ima_core` 0.13.0, versionCode 92; emulator: release APK over v1.49.5 data: versionCode 92 / 1.49.6; fresh Custom 1 chunk → READY 20 s → `proto_1227_074544` (16 tokens, 3.08 tok/s, 6,640 ms/chunk, EMA 13.866; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); System checks card `Computed by the Rust core: ima_core 0.13.0 (Rust).`; Settings → Check now before the release was published: `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.6 (latest release: v1.49.5).` / `Last check: 2026-12-27 07:47:58`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off, reset to Quick/fresh; crash buffer 0 lines;
  installed over 1.49.5: `Up to date: v1.49.6 (latest release: v1.49.6).`; the update download and
  cached-APK flow on the device ran in the v1.49.5 app (installed fresh after an uninstall; its
  Kotlin code), so the core's newer-release (true) branch and `cachedSha256` were not exercised on
  the device.

### Step 4g audit follow-up (v1.49.7): Kotlin-exact trim and digits, pure cached-APK rule

The v1.49.6 audit named the trim difference and the untested cached-APK decision. This follow-up
replaces the core trim predicate with the Kotlin `String.trim()` set and the ASCII-only part
parse with the Kotlin `toIntOrNull()` rules, and moves the cached-APK decision into pure
helpers with host tests.

- `appcore/src/netupdate.rs` (202 lines): `kotlin_space(c)` = the 28 characters of Kotlin
  `Char.isWhitespace` (`Character.isWhitespace || Character.isSpaceChar`): U+0009–U+000D,
  U+001C–U+001F, U+0020, U+00A0, U+1680, U+2000–U+200A, U+2028, U+2029, U+202F, U+205F, U+3000;
  U+0085, U+180E and U+FEFF are kept. `ND_ZEROS` (36 BMP Unicode `Nd` block starts) + `nd_digit`
  + `parse_part`: optional single `+`/`-`, then decimal digits (BMP Nd digits included;
  supplementary-plane digits count as non-numeric because Kotlin reads UTF-16 chars), Int range
  check. 2 new Rust tests (56 on Windows, 57 on Unix hosts).
- Kotlin: `UpdateCache.kt` (new): `cachedApkHit(cachedSize, assetSize, cachedSha, assetSha)` →
  2 (size and SHA-256 match), 1 (size only, the release lists no digest), 0 (cache miss), and
  `cachedApkVerified(hit)` → `SHA-256 verified` / `size verified` / empty; `Updates.check` uses
  them and calls `cachedSha256` (core `sha256File`) only when the release lists a digest and
  the size matches. `UpdateCacheTest` 6 tests; `UpdateVersionTest` gains
  `trimMatchesKotlinStringTrimForEveryBmpChar` (core against the replaced Kotlin rule for all
  65,536 BMP characters, before and after the numbers).
- The parity test found a second difference the audit had not named: Kotlin `toIntOrNull()`
  parses Unicode decimal digits (`Character.digit(c, 10)`), Rust `parse::<i32>()` accepted ASCII
  only (720 cases over the BMP, U+0660 onwards). The digit rule was implemented in the core.
- No JNI or format change: 56 exports, `ima_core` 0.14.0. No benchmark: rule-only change.
- Checks: build 539 (first run failed the parity test; rerun after the digit rule: BUILD
  SUCCESSFUL in 45 s, 0 warnings, 196 JVM tests in 26 classes), 56 Rust tests, libraries
  692,328 / 774,336 B, APK 12,548,397 B `29fcb28d…`, versionCode 93. Emulator (main AVD with
  v1.49.6 installed): v1.49.6 (versionCode 92) installed; with v1.49.7 published, the v1.49.6 app's launch check at 08:39:08 compared 1.49.7 with 1.49.6 in its core (true), auto-downloaded the APK and showed `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.7 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now at 08:41:19 showed the same ready text in 2.6 s with no download: the cached-APK branch, hash from `CoreNative.sha256File` in the core; Hardware card in v1.49.6: `ima_core 0.13.0 (Rust).`; `adb install -r` of the v1.49.7 release APK over v1.49.6 (versionCode 93), Check now at 08:43:38: `Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.7 (latest release: v1.49.7).`; Hardware card: `Computed by the Rust core: ima_core 0.14.0 (Rust).`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off; crash buffer 0 lines.

### Step 4h (v1.49.8): run-history JSON of the automatic prototype in the core

The v1.49.7 audit named `PrototypeStore` history JSON as the next small module.
Since v1.49.25 the entry has 17 fields: `entry_json` also keeps the four held-out probe fields
(`probeStartToken`, `probeTokens`, `probeBeforeNll`, `probeAfterNll`, `ima_core` 0.22.0), so
history rows show the probe.
Since v1.49.26 `MAX` is 32: `append_json` keeps the new entry plus the first 31 old entries
(`ima_core` 0.23.0).

- Core: new `appcore/src/protohistory.rs` (275 lines): `entry_json(result_json, fallback_time)`
  (13 fields read with the org.json readers; a non-finite double returns `None`), `append_json(old,
  result_json, now)` (new entry first + first 31 old entries unchanged; `MAX = 32` since v1.49.26, 12 before) and
  `seed_json(result_json)` (one entry only for status `"ready"`, `time` = `optLong("finishedAt",
  optLong("time", 0))`). `jsonfields.rs` (469 lines) gains `opt_double` = org.json 20240303
  `optDouble` (`stringToNumber`: gate, BigDecimal decimal notation with the exponent range, Java
  `Double.valueOf` fallback with a suffix and spaces ≤ U+0020, integer leading-zero rule). A
  hexadecimal float string (`"0x1.8p1"`) is the documented difference (org.json reads it through
  `Double.valueOf`). 7 new Rust tests (63 on Windows, 64 on Unix hosts).
- JNI: 3 new functions `nativeHistoryEntry`, `nativeHistoryAppend`, `nativeHistorySeed` (59 exports).
  `PrototypeStore.kt` delegates to them; `HISTORY_MAX` moves to `protohistory::MAX`.
- Kotlin: `CoreNative.kt` wrappers; `PrototypeStore.kt`; `CoreHistoryTest` 8 tests; `UpdateCache.kt`
  named hit codes and `cachedApkNeedsHash`; `UpdateVersionTest.multiDigitInputsMatchKotlinToIntOrNull`.
- Checks: build 540 (first run failed the test compile on `JSONObject.keySet()`; replaced by
  `names()`; second run failed the `CoreHistoryTest` `JSONObject` equals compare; now field by
  field; third run: BUILD SUCCESSFUL in 45 s, 0 warnings, 206 JVM tests in 27 classes), 63 Rust
  tests, libraries 709,208 / 794,216 B, APK 12,562,573 B `8caf017a…`, versionCode 94. Emulator
  (main AVD with v1.49.7 installed): v1.49.7 (versionCode 93) installed; with v1.49.8 published, the v1.49.7 app's launch check at 09:36:26 found v1.49.8 and auto-downloaded the APK (`Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.8 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 09:45:22 and 09:45:27 showed `Update v1.49.8 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.4 s each with no download: the cached-APK branch of the v1.49.7 app (its inline size guard + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.8 release APK over v1.49.7 (versionCode 94); launch check at 09:45:49 and Check now at 09:46:55: `Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.8 (latest release: v1.49.8).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Custom 16 run on fresh AVD data (no token stream or vocabulary yet: from input.txt (Trelis/tiny-shakespeare) the run built vocabulary 11,262 tokens and stream auto_1227_094921.tokens with 480,812 tokens): READY in 84 s → checkpoint `proto_1227_094922` (256 tokens, EMA 14.693, next 9.364, top-1 1.6%, eval 8.602, 3.79 tok/s); Dashboard card `RUN HISTORY — newest first (1 run)` and report dialog `RUN HISTORY (newest first, 1 run)` with the same entry `#1  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` (the history entry built and appended through the core; the seed path was not reached, no saved result existed before the run); crash buffer 0 lines. Audit notes: the v1.49.8 cached-APK
  branch (`cachedApkNeedsHash` in `Updates.check`) and the history seed ran on the host only;
  `PrototypeStore.historyEntry` (test seam) and the shared size guard are named follow-ups.

### Step 4h audit follow-up (v1.49.9): cached-APK decision with a lazy hash, one size rule, dead wrapper removed

The v1.49.8 audit named three code cleanups and one test gap.

- `UpdateCache.kt` (66 lines): `cachedApkDecision(cachedSize, assetSize, assetSha, sha: () -> String?)`
  calls the hash lambda at most once, only when `cachedApkNeedsHash` says the hash can decide, then
  returns the `cachedApkHit` code; `Updates.check` passes `{ cachedSha256(cached) }`. One private
  `cachedSizeMatches` is shared by `cachedApkHit`, `cachedApkNeedsHash` and `cachedApkDecision`.
  `UpdateCacheTest` 9 tests (new `decisionHashesOnlyWhenTheHashCanDecide` with a counting lambda
  and `decisionFollowsTheHashOutcome`, an explicit expected-hit table with the number of hash
  readings).
- `PrototypeStore.historyEntry` (test callers only, fallback parameter) removed; `PrototypeTextTest`
  calls `CoreNative.historyEntry` through a private helper.
- `jsonfields.rs` (465 lines): module docs describe `opt_double` in four lines and point to the
  function docs (comment-only edit; `ima_core` stays 0.15.0, 59 exports; rebuilt libraries have the
  same sizes, binaries differ from v1.49.8 in 9 bytes only: the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical)).
- Checks: build 541 (BUILD SUCCESSFUL in 2m 32s, 0 warnings, 208 JVM tests in 27 classes), 63 Rust
  tests, libraries 709,208 / 794,216 B, APK 12,562,977 B `35cc734c…`, versionCode 95. Audit
  follow-up (test only): `decisionFollowsTheHashOutcome` rewritten as the explicit table;
  `:app:testDebugUnitTest` rerun → BUILD SUCCESSFUL in 43s, 208 tests in 27 classes, 0 failed,
  0 warnings; the release APK is unchanged. Emulator
  (main AVD with v1.49.8 installed and its data): v1.49.8 (versionCode 94) installed with its data; with v1.49.9 published, the v1.49.8 app's launch check at 10:34:57 found v1.49.9 and auto-downloaded the APK (`Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.9 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 10:36:10 and 10:36:16 showed `Update v1.49.9 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.9 s and 2.3 s with no download: the cached-APK branch of the v1.49.8 app (`cachedApkNeedsHash` + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.9 release APK over v1.49.8 (versionCode 95); launch check at 10:36:29 and Check now at 10:37:46: `Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.9 (latest release: v1.49.9).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 148 s → checkpoint `proto_1227_103855` (512 tokens, 3.87 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (2 runs)` and report `RUN HISTORY (newest first, 2 runs)` with the new `#1  12-27 10:41 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.87 tok/s · proto_1227_103855 · loss masked to 11,262 ids` first and the earlier `#2  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` second (the history file grew from one entry to two through the core `historyAppend`); crash buffer 0 lines.

### Step 4i (v1.49.10): mask and evaluation rules of the automatic prototype in the core

`appcore/src/protoeval.rs` (338 lines, new) holds the rule logic of `PrototypeFormat`'s mask and
held-out evaluation helpers; the 64 host tests of `PrototypeTextTest` and the new `CoreEvalTest`
are the parity oracle.

- Core: `normalize_mask(mask)` (2..256,000 else 0), `vocab_mask(vocab_size, min_vocab)` (above
  `min_vocab` and below 256,000 else 0), `vocab_label(mask)` ("256,000" for a normalized mask of
  0, else Java `%,d` grouping), `ids_from_label(label)` (commas and spaces removed, Kotlin
  `String.trim()` set of `hf.rs`, digits of the 36 BMP `Nd` blocks of `netupdate.rs` (`nd_digit`
  now `pub(crate)`), `Int` range, then the mask rule; an astral digit is not a digit),
  `loss_mask(result_json)`, `eval_mask(eval_json)` and `eval_reference(result_json)` (label → ln
  ids + label text; stored `evalUniformNll` within 5e-4 of ln 256,000 → full head; positive
  stored NLL alone → value without ln suffix; else full head). 4 new Rust tests.
- Bridge: 7 new exports (59 → 66): `nativeEvalNormalizeMask(mask)`,
  `nativeEvalVocabMask(vocabSize, minVocab)`, `nativeEvalVocabLabel(mask)`,
  `nativeEvalIdsFromLabel(label)`, `nativeEvalLossMask(resultJson)`, `nativeEvalMask(evalJson)` and
  `nativeEvalReference(resultJson)` (`String[2]` = uniform `f64` bits as decimal text, ln label).
  `CoreNative.eval*` wrappers are fail-safe (`evalReference` returns `Pair<Double, String>?`).
- Kotlin: `PrototypeFormat.normalizeMask`, `lossMask`, `vocabMask`, `evalMask`, `vocabLabel` and
  `idsFromLabel` delegate to the core (`PrototypeFormat.kt`, 466 lines; `CoreNative.kt`, 453
  lines); `unseenSummary` formats the reference from `CoreNative.evalReference` with
  `String.format(Locale.US, …)`; the constants `VOCAB_SIZE`, `MASK_MIN`, `VOCAB_LABEL` and
  `UNIFORM_NLL` stay Kotlin.
- Number text stays Kotlin: a host probe showed JDK 21 `String.format("%.3f", 1.0005)` gives
  `1.001` (shortest decimal text) while older JDK / Android libcore Formatter code rounds the
  binary value (`1.000`); the platform formatter keeps that decision and the core returns the
  exact reference bits.
- Checks: Rust 67 passed on Windows (68 on Unix hosts); build 542 (BUILD SUCCESSFUL in 1m 57s, 0
  warnings, 214 JVM tests in 28 classes); libraries 716,248 / 802,336 B (66 exports each);
  APK 12,571,193 B `0af31f3b…`, versionCode 96. Emulator v1.49.9 (versionCode 95) installed with its data; with v1.49.10 published, the v1.49.9 app's launch check at 11:29:27 found v1.49.10 and auto-downloaded the APK (`Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.10 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 11:31:18 and 11:31:24 showed `Update v1.49.10 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.7 s and 2.6 s with no download: the cached-APK branch of the v1.49.9 app (`cachedApkDecision` with `{ cachedSha256(cached) }` and core `sha256File`; the first device run of `cachedApkDecision`); `adb install -r` of the v1.49.10 release APK over v1.49.9 (versionCode 96); the v1.49.10 launch check at 11:31:38 and Check now at 11:32:57: `Installed: v1.49.10 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.10 (latest release: v1.49.10).`; Hardware card: `Computed by the Rust core: ima_core 0.16.0 (Rust).`; the saved v1.49.9 result card, shown by the v1.49.10 app through the core rules: `loss masked to 11,262 of 256,000 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` (the same unseen line in the report); fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 150 s → checkpoint `proto_1227_113436` (512 tokens, 3.76 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (3 runs)` and report `RUN HISTORY (newest first, 3 runs)` with the new `#1  12-27 11:37 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.76 tok/s · proto_1227_113436 · loss masked to 11,262 ids` first and the earlier `#2` and `#3` entries after it; crash buffer 0 lines (no am_anr or am_crash entry for com.iqmax.ima).

### Step 4i audit follow-up (v1.49.11): JNI double reference value, single-rule docs, locked constants, full ln sweep

The v1.49.10 audit named small gaps only; behaviour stays the same.

- `appcore/src/protoeval.rs` (334 lines, was 338): `eval_reference` is replaced by
  `eval_reference_value(result_json) -> f64` and `eval_reference_label(result_json) -> String`,
  both from the one rule `reference()`; `stored` is `opt_double(o, "evalUniformNll", -1.0)`
  without the redundant `has` check; the module header points to the function docs and keeps only
  the decisions (constants mirror the Kotlin spec values and are locked by `CoreEvalTest`; number
  text stays Kotlin; JSON input is strict `serde_json`).
- `appcore/src/bridge.rs`: `nativeEvalReference(resultJson)` (`String[2]` bit text) is replaced
  by `nativeEvalReferenceValue(resultJson): jdouble` (exact IEEE-754) and
  `nativeEvalReferenceLabel(resultJson): jstring`; 66 → 67 exports. `CoreNative.evalReference`
  calls both under `runCatching` (`CoreNative.kt`, 456 lines); no bit-text decoding.
- `appcore/src/jsonfields.rs` header lists `protoeval.rs` (comment only); `lib.rs` version test
  and `Cargo.toml` / `Cargo.lock` 0.17.0.
- `CoreEvalTest` (7 tests): `specConstantsMatchTheCoreRules` locks `VOCAB_SIZE`, `MASK_MIN`,
  `VOCAB_LABEL`, `UNIFORM_NLL` to the core rules;
  `uniformReferenceFormatsLikeMathLogForEveryId` replaces the 561-id sample with all ids
  2..256,000 (4.0 s).
- Checks: Rust 67 passed on Windows (68 on Unix hosts); build 543 (BUILD SUCCESSFUL in 2m 34s, 0
  warnings, 215 JVM tests in 28 classes); libraries 718,560 / 804,192 B (67 exports each);
  APK 12,570,701 B `ed36c695…`, versionCode 97. Emulator: the v1.49.11 release APK (versionCode 97) was installed with `adb install -r` over the v1.49.10 app (versionCode 96) on its data (3 history entries, checkpoint proto_1227_113436); the v1.49.11 launch check at 12:10:15 and Check now at 12:11:07 showed `Installed: v1.49.11 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.11 (latest release: v1.49.11).`; Hardware card: `Computed by the Rust core: ima_core 0.17.0 (Rust).`; the saved v1.49.10 result card shown by the v1.49.11 app carried the core rules `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 161 s → checkpoint `proto_1227_121250` (512 tokens, 3.48 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (4 runs)` and report `RUN HISTORY (newest first, 4 runs)` with the new `#1  12-27 12:15 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.48 tok/s · proto_1227_121250 · loss masked to 11,262 ids` first and the earlier `#2`–`#4` entries after it; no am_anr or am_crash entry for com.iqmax.ima, but the crash buffer held two `uiautomator` FATAL entries (PID 3542 at 12:02:40 and PID 5659 at 12:06:30) from diagnostic dumps made by hand that collided with the automation, which also lost the Settings screen of the v1.49.10 app after its first open, so the v1.49.10 app's own update flow to v1.49.11 was not captured in a UI dump this round; a retry pass was blocked because Android refuses a version downgrade (`INSTALL_FAILED_VERSION_DOWNGRADE` on `adb install -r -d` and on reinstall after `pm uninstall -k`), and the v1.49.11 reinstall over the kept data showed the 4 history entries intact; the updater's download and cached-APK branches were therefore not exercised on the device in v1.49.11 — their code is unchanged since v1.49.10, where the device run covered them.

### Step 4j (v1.49.12): rate, budget and label rules and texts of the automatic prototype

New module `appcore/src/protoformat.rs` (487 lines, 5 Rust tests) plus `arm_mask_note` in
`protoeval.rs` (364 lines, 5 tests). Behaviour is unchanged.

- `protoformat.rs`: constants `SCALE_MIN` (0.0625), `SCALE_MAX` (16), `CUSTOM_CHUNKS_MIN` (1),
  `CUSTOM_CHUNKS_MAX` (4,096), `RATE_CHOICES` (1.0, 0.5, 0.25, 0.125, 2.0, 4.0), `AUTO_BUDGETS`
  (Quick 32 / Standard 128 / Long 512 chunks; rate 1.0, 0.5, 0.5), `BUDGET_PREF_KEYS` (`quick`,
  `standard`, `long`, `custom`); functions `group_int` (moved from `protoeval.rs`)
  `normalize_scale`, `rate_label`, `rate_note`, `rate_choice_label`, `rate_arm_label`,
  `rate_choice_index`, `budget_name`, `budget_learn_scale`, `budget_label`, `clamp_custom_chunks`,
  `custom_label`, `train_more_label`, `budget_pref_key`, `budget_pref_index`,
  `custom_chunks_from_typed`, `fmt_eta`.
- `protoeval.rs`: `arm_mask_note(result_json)`; `object_of` reusable; `group_long` removed (no
  caller).
- `bridge.rs` (880 lines): 16 `nativeProto*` functions + `nativeEvalArmMaskNote(armJson)`; 67 →
  84 exports. `lib.rs` version test and `Cargo.toml` / `Cargo.lock` 0.18.0.
- `CoreNative.kt` (551 lines): fail-safe `proto*` wrappers + `evalArmMaskNote`;
  `PrototypeFormat.kt` (442 lines) delegates (`SCALE_MIN` / `SCALE_MAX` removed from Kotlin;
  `AUTO_BUDGET_PREF_KEYS` built with `budgetPrefKey`; `f3`, `pct`, `floats` stay Kotlin).
- `CoreProtoTest` (3 tests): spec tables locked to the core rules, rate texts against a
  `BigDecimal` oracle, `customChunksFromTyped` against the replaced Kotlin parsing.
- Checks: Rust 73 passed on Windows (74 on Unix hosts); build 544 (BUILD SUCCESSFUL in 2m 4s, 0
  warnings, 218 JVM tests in 29 classes); libraries 731,712 / 818,792 B (84 exports each);
  APK 12,585,277 B `3036940e…`, versionCode 98. Emulator: the v1.49.12 release APK (versionCode 98) was installed with `adb install -r` over the v1.49.11 app (versionCode 97) on its data (4 history entries, checkpoint proto_1227_121250); the v1.49.11 launch check at 12:51:17 downloaded v1.49.12 (`Update v1.49.12 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 12:52:05 and 12:52:15 served the cached APK (`Update v1.49.12 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.12 launch check at 12:52:46 and Check now at 12:54:04 showed `Installed: v1.49.12 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.12 (latest release: v1.49.12).`; Hardware card: `Computed by the Rust core: ima_core 0.18.0 (Rust).`; the saved v1.49.11 result card shown by the v1.49.12 app carried `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 167 s → checkpoint `proto_1227_125546` (512 tokens, 3.44 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (5 runs)` and report `RUN HISTORY (newest first, 5 runs)` with the new `#1  12-27 12:58 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.44 tok/s · proto_1227_125546 · loss masked to 11,262 ids` first and the earlier `#2`–`#5` entries after it; the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

### Step 4l (v1.49.14): report text helpers of the automatic prototype

New module `appcore/src/protoreport.rs` (445 lines, 6 Rust tests). Behaviour is unchanged
except that `spec_summary` skips a non-object `components` element (the old Kotlin
`getJSONObject(i)` threw; the engine never emits one).

- `protoreport.rs`: `boundary_hit`, `start_line`, `sample_summary`, `long_sample_meta`
  (+`long_sample_meta_map`), `long_sample_block`, `manual_line`, `spec_summary`, `check_rows`
  (+`CheckRow { name, ok, detail }`); helpers `object_of`, `array` / `object`, `pad_right` /
  `pad_left`; constants `SAMPLE_VOCAB_MIN = 16`, `LONG_SAMPLE_TOKENS = 64`; counts grouped with
  `protoformat::group_long`; field readers from `jsonfields.rs`.
- `bridge.rs` (1,122 lines): 8 `nativeProtoReport*` functions (`nativeProtoReportBoundaryHit`,
  `nativeProtoReportStartLine`, `nativeProtoReportSampleSummary`,
  `nativeProtoReportLongSampleMeta`, `nativeProtoReportLongSampleBlock`,
  `nativeProtoReportManualLine`, `nativeProtoReportSpecSummary`,
  `nativeProtoReportCheckRows` returning flat name / flag / detail triples through `str_array`);
  96 → 104 exports. `lib.rs` (777 lines) version test and `Cargo.toml` / `Cargo.lock` 0.20.0.
- `CoreNative.kt` (685 lines): 8 fail-safe `protoReport*` wrappers; `PrototypeReport.kt` (411
  lines) delegates the 8 helpers; `cardState`, `report`, `readyDetail`, `otherDetail`,
  `stoppedDetail`, `previousLine`, `formatHistory`, `sampleRows`, `longSampleRow` and
  `sampleMeta` stay Kotlin by decision (float formats, dates, `isLetterOrDigit` parity).
- `CoreReportTest` (5 tests): the replaced Kotlin code as the oracle for the boundary-hit and
  start line, the sample summary, the longer-sample meta line and block, the manual-check line,
  the spec summary and the check rows.
- Checks: Rust 84 passed on Windows (85 on Unix hosts); build 546 (BUILD SUCCESSFUL in 50s, 0
  warnings, 227 JVM tests in 31 classes); libraries 780,208 / 878,408 B (104 exports each);
  APK 12,626,789 B `e28398be…`, versionCode 100. Emulator: the v1.49.14 release APK (versionCode 100) was installed with `adb install -r` over the v1.49.13 app (versionCode 99) on its data (6 history entries, checkpoint proto_1227_134902, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.13 launch check at 14:38:15 downloaded v1.49.14 (`Update v1.49.14 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 14:40:59 and 14:41:08 served the cached APK (`Update v1.49.14 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.14 launch check at 14:41:41 and Check now at 14:43:01 showed `Installed: v1.49.14 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.14 (latest release: v1.49.14).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the saved v1.49.13 result card shown by the v1.49.14 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 171 s → checkpoint `proto_1227_144456` (512 tokens, 3.41 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); the report (4,919 characters, 84 lines) showed the core texts: `MODEL SPEC (reported by the engine)` rows of `specSummary` (`acl 500,000 / 500,000 ok` … `transformer 148,100,000 / 148,100,000 ok`, `vocab 256000 · hidden 768 · heads 12×64`), `AUTOMATIC CHECKS (7 / 7 passed)` rows of `checkRows`, the `SAMPLES (best first)` summary `3 prompts · all ids inside mask [16, 11262): 3/3 · with readable text: 3/3`, the `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block with meta `64 tokens · mask [16, 11262): all ids inside · readable chars: 299 · stopped by boundary: false · ACL boundary hit after 24 tokens`, `start: fresh weights (same deterministic start every run)` and `RUN HISTORY (newest first, 7 runs)` with `#1  12-27 14:47 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.41 tok/s · proto_1227_144456 · loss masked to 11,262 ids` first; the Dashboard card showed `RUN HISTORY — newest first (6 runs)`; no `LAST MANUAL CHECK` section appeared (the AVD has no saved manual check, so the manual-check text was not on the device) and the run's long sample reported a boundary hit, so `ACL boundary hit: none` did not appear; the crash buffer was cleared at the start of the device session and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

### Step 4k (v1.49.13): stream-choice rules and refusal texts of the automatic prototype

New module `appcore/src/protostream.rs` (381 lines, 5 Rust tests) plus `group_long` in
`protoformat.rs` (498 lines, 5 tests). Behaviour is unchanged.

- `protostream.rs`: `min_stream_tokens` ((chunks − 1) × chunk_tokens + 2 in 64-bit math; 1 chunk
  or less gives 2), `pick_stream`, `pick_readable_stream`, `is_checkpoint_stream`,
  `saved_stream_index`, `skipped_unreadable`, `skipped_unreadable_note`, `offset_error`,
  `short_stream_error`, `stream_mismatch_error`, `unreadable_stream_error`, `continue_hint`; the
  three refusal texts return "" when the run may start; counts grouped with
  `protoformat::group_long`; the fingerprint cut uses `hf::take_utf16`.
- `protoformat.rs`: `group_long(n: i64)` (`pub(crate)`, `%,d` for a Long, same `group_digits`
  helper as `group_int`); the grouping test covers Long values.
- `bridge.rs` (1,068 lines): `long[]` / `boolean[]` / `int[]` helpers and 12 `nativeProto*`
  functions (`nativeProtoMinStreamTokens`, `nativeProtoPickStream`,
  `nativeProtoPickReadableStream`, `nativeProtoSavedStreamIndex`, `nativeProtoSkippedUnreadable`,
  `nativeProtoSkippedUnreadableNote`, `nativeProtoIsCheckpointStream`, `nativeProtoOffsetError`,
  `nativeProtoShortStreamError`, `nativeProtoStreamMismatchError`,
  `nativeProtoUnreadableStreamError`, `nativeProtoContinueHint`); 84 → 96 exports. `lib.rs`
  version test and `Cargo.toml` / `Cargo.lock` 0.19.0.
- `CoreNative.kt` (640 lines): 12 fail-safe `proto*` wrappers; `PrototypeFormat.kt` (411 lines)
  delegates and the Kotlin stream rules and texts are removed (`offsetError`, `shortStreamError`,
  `streamMismatchError` map an empty core text to null).
- `CoreStreamTest` (4 tests): the replaced Kotlin code as the oracle for the choice rules, the
  skipped-unreadable list and note, and the refusal and hint texts.
- `pick_stream` has no production caller (the fresh-run choice calls `pick_readable_stream`);
  `saved_stream_index` / `is_checkpoint_stream` (continued runs) were not exercised on the device
  (the run used `Start: fresh weights`); both are host-tested only.
- Checks: Rust 78 passed on Windows (79 on Unix hosts); build 545 (BUILD SUCCESSFUL in 4m 17s, 0
  warnings, 222 JVM tests in 30 classes); libraries 753,616 / 844,736 B (96 exports each);
  APK 12,604,945 B `12dcbd68…`, versionCode 99. Emulator: the v1.49.13 release APK (versionCode 99) was installed with `adb install -r` over the v1.49.12 app (versionCode 98) on its data (5 history entries, checkpoint proto_1227_125546, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.12 launch check at 13:39:21 downloaded v1.49.13 (`Update v1.49.13 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 13:45:46 and 13:45:51 served the cached APK (`Update v1.49.13 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.13 launch check at 13:46:04 and Check now at 13:47:20 showed `Installed: v1.49.13 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.13 (latest release: v1.49.13).`; Hardware card: `Computed by the Rust core: ima_core 0.19.0 (Rust).`; the saved v1.49.12 result card shown by the v1.49.13 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; the automatic-prototype Continue hint (core `continue_hint`) read `Fresh: reset the session to the same deterministic weights before training. Continue (latest valid checkpoint): load proto_1227_125546 (512 tokens trained) first, then train the selected budget on the next part of the token stream` before the run and named `proto_1227_134902` after it; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 151 s → checkpoint `proto_1227_134902` (512 tokens, 3.69 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (6 runs)` and report `RUN HISTORY (newest first, 6 runs)` (4,738 characters, 81 lines) with the new `#1  12-27 13:51 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.69 tok/s · proto_1227_134902 · loss masked to 11,262 ids` first and the earlier entries `#2`–`#5` after it in the report (`#1`–`#6` on the Dashboard card); the short-stream, offset, mismatch and unreadable-stream refusal texts and the skipped-unreadable note did not occur in this run (host-tested only); the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

## Benchmarks



### Step 1 (System checks)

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

### Step 2 (hashing and manifest verification, v1.36.0)

Recorded first: `tools/HashBench.java` reproduces the replaced Kotlin code (`MessageDigest`
"SHA-256", 64 KiB buffer, `"%02x".format(byte)` hex). Same machine (Windows x86_64, Rust 1.100.1
release, JDK 25), same generated 64 MiB file (`<temp>/ima-bench-64m.bin`, SHA-256
`a271990038660ae044c9d479cc40f7c49602c732551943b85244b27b685d1687`), three runs each:

| Workload | Java `MessageDigest` (replaced code) | Rust `ima_core` (pure) | Rust through JNI | SHA-256 equal |
|---|---:|---:|---:|---|
| `sha256_file`, 64 MiB | 124–134 ms (500–542 MB/s) | 85–96 ms (696–788 MB/s) | 90.0 ms best (746 MB/s) | yes (`a27199…`) |
| checkpoint `verify_manifest`, 67,222,364 B in 6 files | — (same hash loop, not timed separately) | 88–93 ms | 88.2 ms best | valid |
| buffer sweep 64 KiB / 128 KiB / 256 KiB / 512 KiB / 1 MiB | — | 79–104 ms, within noise | — | equal |

Reading:

* On this host the Rust core is about 1.4–1.5× faster than the Java code it replaced on a
  64 MiB file. One 64 MiB JNI call costs 4–8 µs of boundary time once, so the boundary is
  irrelevant for file-sized work (the step 1 rule holds: one call per file, not per chunk).
* The read buffer size makes no measurable difference here (64 KiB–1 MiB within noise); 64 KiB
  was kept. A single `verify_manifest` is one JNI call and its cost is dominated by hashing, so
  checkpoint import speed follows the hash speed.
* What is NOT measured: a phone. The host and x86_64 libraries contain the SHA-NI code and the
  arm64 library contains the SHA-2 extension code (`llvm-objdump`), but the speed on a target
  device is unknown. ARM64 devices without the SHA-2 extension use the crate's software hash,
  which was not timed. The emulator check confirms correctness on device (a 603.3 KB LFS file
  downloaded over SAF was verified against the Hugging Face SHA-256 by the Rust descriptor
  hash), not speed.

### Step 3a (HF tree parsing, v1.37.0; numbers from v1.37.1, flat rows)

Host only: Windows x86_64, Rust 1.100.1 release, JDK 25, org.json 20240303 (the JSON library
of the host JVM tests). Real saved tree API pages: fineweb page 1 (299,548 bytes: 115
directories + 885 files), fineweb page 2 via the Link cursor (324,739 bytes: 1,000 LFS
parquet files), Trelis/tiny-shakespeare (881 bytes: 9 files). Each tool parses the page
repeatedly (4 warm-up, 7 runs Java; 3 warm-up, 15 runs Rust/JNI), all three in one session:

| Page | Java org.json (replaced `fetchTree`), mean / best | Rust `hf::parse_tree` (pure), mean / best | `CoreNative.parseTree` through JNI (flat rows, incl. Kotlin field decode), mean / best | Rows | Row checksum |
|---|---:|---:|---:|---:|---|
| fineweb page 1 | 24.73 / 23.28 ms (12.9 MB/s) | 3.55 / 3.00 ms (99.7 MB/s) | 6.41 / 5.43 ms (55.2 MB/s) | 885 | `484be455…` equal |
| fineweb page 2 | 21.97 / 18.90 ms (17.2 MB/s) | 4.05 / 3.37 ms (96.3 MB/s) | 7.70 / 6.52 ms (49.8 MB/s) | 1,000 | `88933c56…` equal |
| Trelis tree | 0.09 / 0.08 ms | 0.01 / 0.01 ms | 0.07 / 0.06 ms | 9 | `1ea47f8e…` equal |

The row checksum is SHA-256 over `path|size|sha256|lfs\n` of every parsed row, printed by all
three harnesses; equality means the Java baseline, the pure Rust parser and the JNI path with
the Kotlin field decode produced the same rows in the same order. Pure Rust is about 5.4–7.0×
faster than the replaced loop (mean: 6.97× and 5.42×); through JNI 2.9–3.9× (mean: 3.86× and
2.85×). The JNI time covers the call, the return of the flat array and the Kotlin field
decode; the `JSONObject` row build in `Datasets.fetchTree` is not included, so the gain in
the screen's real loop is somewhat lower. Host load moves these numbers: the v1.37.0 run of
the same tools measured org.json 31.84 / 34.27 ms, Rust pure 3.80 / 4.02 ms and JNI 10.37 /
10.11 ms (with the escaped row text of that version); the ratios quoted in v1.37.0 docs were
corrected here (pure 8.4–9.5×, JNI 3.1–4.0×, mean 3.07–3.39×). `hf::first_file` also parses
the whole page (like the old Kotlin function): best 2.91 ms and 2.76 ms pure on the two
fineweb pages, 0.01 ms on the Trelis page. No phone benchmark exists.

### Step 3b (HF metadata and search, v1.38.0)

Host only: Windows x86_64, Rust 1.100.1 release, JDK 25, org.json 20240303; one session, all
three tools on the same saved real API responses. `tools/MetaBench.java` reproduces the
replaced Kotlin code, `examples/bench.rs` (`IMA_META_BENCH`) the pure Rust core,
`tools/CoreBench.java` (`-Dima.meta=`) the JNI path. Mean / best of repeated calls:

| Workload | Java org.json (replaced Kotlin), mean / best | Rust pure, mean / best | JNI `CoreNative`, mean / best | Digest check |
|---|---:|---:|---:|---|
| search `fineweb` (50,198 B, 20 rows) | 8.38 / 5.51 ms | 0.49 / 0.44 ms | 1.14 / 0.72 ms | field digest `7d761687…` equal in all three |
| meta `Salesforce/wikitext` (5,052 + 989 B; 4 configs, 3 splits, 12 configFiles) | 1.63 / 1.51 ms | 0.15 / 0.09 ms | 0.14 / 0.13 ms | field `0033eee8…` equal; JNI text `38c48ffc…` = pure text |
| meta `codeparrot/github-code` (57,629 + 1,110 B; no configs) | 8.65 / 7.97 ms | 1.17 / 1.00 ms | 1.69 / 1.40 ms | field `f2c02b8e…` equal; JNI text `dbe8af21…` = pure text |
| meta `lmsys/lmsys-chat-1m` (3,687 + 85 B; gated `auto`) | 0.74 / 0.68 ms | 0.07 / 0.05 ms | 0.11 / 0.10 ms | field `38e7b55f…` equal; JNI text `3c67b950…` = pure text |
| meta `Trelis/tiny-shakespeare` (1,335 + 85 B) | 0.30 / 0.24 ms | 0.02 / 0.02 ms | 0.06 / 0.05 ms | field `760776f8…` equal; JNI text `b66eaf1e…` = pure text |
| meta `allenai/dolma` (2,061 + 85 B) | 0.35 / 0.30 ms | 0.02 / 0.02 ms | 0.03 / 0.03 ms | field `51df07c1…` equal; JNI text `37b239c9…` = pure text |

The search field digest is SHA-256 over the rows joined as `id|downloads|likes`; the metadata
field digest is SHA-256 over the canonical fields (`id`, `sha`, `license`, `gated`,
`lastModified`, `downloads`, configs, splits, `configFiles` as `config|split|path`); the JNI
metadata check hashes the returned JSON text bytes, which the bridge passes through unchanged
and the Rust bench prints for its own output. Reading: in this session pure Rust is about
7–17× faster than the replaced org.json code (mean 17.1× search, 10.9× wikitext, 7.4×
github-code, 8.6–17.5× on the small inputs) and through JNI about 5–12× (mean 7.3× search,
11.6× wikitext, 5.1× github-code, 5.0–11.7× small inputs). The JNI search time covers the
call, the flat array and the Kotlin field decode; the JNI metadata time covers the call and the
returned text — the `JSONObject(text)` read in `Datasets.metaFromBodies` is not included, so
the gain in the real `fetchMeta` path is smaller. Sub-millisecond inputs are noisy on this
host; no phone benchmark exists.

### Step 3c (saved Datasets JSON, v1.39.0)

Host only: Windows x86_64, Rust 1.100.1 release, JDK 25, org.json 20240303; one session, all
three tools on the same saved real `fineweb` search response (50,198 bytes, 20 rows).
`tools/SavedBench.java` reproduces the replaced Kotlin `fromSearch -> toJson -> fromJson`;
`examples/bench.rs` (`IMA_SAVED_BENCH`) runs the pure Rust core; `tools/CoreBench.java`
(`-Dima.saved=`) the JNI path (`CoreNative.resultsFromSearch` -> `resultsJson` ->
`resultsFromJson`, including the flat-array conversions and the Kotlin list decode). Mean /
best of repeated calls:

| Workload | Java org.json (replaced Kotlin), mean / best | Rust pure, mean / best | JNI `CoreNative`, mean / best | Digest check |
|---|---:|---:|---:|---|
| saved results `fineweb` (50,198 B, 20 rows) | 2.325 / 1.793 ms | 0.395 / 0.352 ms | 0.731 / 0.665 ms | `66eacf65…1ff28` equal in all three |

The digest is SHA-256 over `query`, `savedAt`, the row count and the rows `id|downloads|likes`.
Reading: in this session pure Rust is about 5.9× faster than the replaced org.json code and
through JNI 3.2× (single small workload, noisy). The v1.39.1 audit-fix session on the same
response measured Java 2.810 / 2.343 ms, pure Rust 0.565 / 0.397 ms and JNI 0.822 / 0.688 ms
(about 5.0× pure, 3.4× through JNI; same digest `66eacf65…1ff28`); `SavedBench` now prints
the UTF-8 size, 50,198 bytes. The JNI time covers three calls and the
Kotlin mapping; the step is for one core in Rust, not for speed — this JSON is read once per
tab open or screen refresh. No phone benchmark exists.

### Step 3d (saved screen forms, v1.40.0)

Host only: Windows x86_64, Rust 1.100.1 release, JDK 25, org.json 20240303; one session, 200
runs after 40 warm-up, all three tools with the same fixed realistic stored set of the five
forms. Workload per run: `fromJson` → `toJson` → `fromJson` of each form plus
`trainingConfigJson(form, 0.5)`; `tools/FormsBench.java` reproduces the replaced Kotlin
org.json code, `examples/bench.rs` (`IMA_FORMS_BENCH=1`) the pure Rust core,
`tools/CoreBench.java` (`-Dima.forms=1`) the JNI path through the `CoreNative` wrappers (16
calls per run, flat-array conversions and Kotlin list decode included). Mean / best:

| Workload | Java org.json (replaced Kotlin), mean / best | Rust pure, mean / best | JNI `CoreNative`, mean / best | Digest check |
|---|---:|---:|---:|---|
| five saved forms + engine config JSON | 1.649 / 0.901 ms | 0.067 / 0.058 ms | 0.582 / 0.282 ms | `159e8f75…7b509c` equal in all three |

The digest is SHA-256 over six canonical field lines (datasets, training, engine config,
extras, vocabulary, experiment). Reading: about 24× faster pure and 2.8× through JNI in this
session (single small workload, noisy; not a speed claim — the step is for one core in Rust).
The JNI time covers 16 calls; each form is read and written once per action. No phone
benchmark exists.

### Step 4a (dataset metadata read, v1.41.0)

Same saved API responses as step 3b, one host session 2026-12-27 (Windows x86_64; pure Rust and
JNI 3 warm-up + 15 runs, Java org.json 4 warm-up + 7 runs). Field digest = SHA-256 over the
canonical fields (id, sha, license, gated, lastModified, downloads, configs, splits,
configFiles); it is equal in all three paths and equal to the v1.38.0 field digests. Search
digest `7d761687…` equal in all three.

| Workload (bytes, configs / splits / configFiles) | Java org.json (replaced Kotlin), mean / best | Rust pure `meta` + `meta_fields`, mean / best | JNI `CoreNative.metaFields`, mean / best | Fields | Digest |
|---|---|---|---|---|---|
| `Salesforce/wikitext` (5,052 + 989; 4 / 3 / 12) | 1.024 / 0.931 ms | 0.13 / 0.11 ms | 0.21 / 0.19 ms | 52 | `0033eee8…` equal |
| `codeparrot/github-code` (57,629 + 1,110; 0 / 0 / 0) | 4.833 / 3.973 ms | 1.25 / 0.99 ms | 1.17 / 0.68 ms | 9 | `f2c02b8e…` equal |
| `lmsys/lmsys-chat-1m` (3,687 + 85; 1 / 1 / 1) | 0.384 / 0.363 ms | 0.04 / 0.04 ms | 0.13 / 0.11 ms | 14 | `38e7b55f…` equal |
| `Trelis/tiny-shakespeare` (1,335 + 85; 0 / 0 / 0) | 0.177 / 0.151 ms | 0.01 / 0.01 ms | 0.04 / 0.03 ms | 9 | `760776f8…` equal |
| `allenai/dolma` (2,061 + 85; 0 / 0 / 0) | 0.224 / 0.154 ms | 0.02 / 0.02 ms | 0.05 / 0.05 ms | 9 | `51df07c1…` equal |

The Java numbers are from this session (the v1.38.0 table had 1.627 / 8.654 / 0.736 / 0.296 /
0.346 ms mean); compare within the table. The 85-byte splits body is the saved `{"error": ...}`
response of `allenai/dolma` (viewer disabled), reused for lmsys-chat-1m and
Trelis/tiny-shakespeare as a same-length error input (no served names, result unaffected). The
JNI path returns the flat field array the Kotlin `Meta` is built from (the old JSON text output
and its byte count are gone); the JNI time covers the call, the `String[]` and the Kotlin `List`
copy, not the `Meta` decode. Small inputs are noisy; host only, no phone benchmark exists.
Reading: in this session wikitext was 7.9× faster pure and 4.9× through JNI, github-code 3.9×
and 4.1×; the small inputs were 9-18× pure (noisy); the step is for one core in Rust.

## Roadmap (each step is one release: code, build, emulator check, docs, push)

1. **v1.35.0 (done)** — Rust core crate, JNI bridge, `SystemChecks` in Rust, host test path,
   benchmarks, this document.
2. **v1.36.0 (done)** — file SHA-256 hashing and checkpoint manifest verification in
   `ima_core` (`hash.rs`), Java baseline recorded first: about 1.4–1.5× faster on the host, and
   the on-device SAF download verified a 603.3 KB LFS file against its Hugging Face SHA-256.
   The manifest JSON stays byte-compatible (hash and status fields unchanged). Audit fixes
   in **v1.36.1** (cap in Rust, fail-safe wrapper, UTF-16/cap/fd tests, doc corrections);
   `Update.kt` APK hashing is a step-3 candidate. Step 3 is split: **3a (v1.37.0, done)**
   tree page parsing and `firstFile` in Rust (v1.37.1: about 5.4–7.0× faster pure, 2.9–3.9×
   through JNI on host; audit fixes v1.37.1); **3b (v1.38.0, done)** `fetchMeta` metadata and `search` rows in Rust (`hfmeta.rs`): host
   search 8.38 ms → 0.49 ms pure / 1.14 ms JNI, wikitext metadata 1.63 → 0.15 / 0.14 ms, equal
   digests; emulator: `fineweb` search rows and `Salesforce/wikitext` metadata; audit fixes
   **v1.38.1**: `fetchMeta` parses the body before the splits request for every invalid body,
   numeric rules pinned and documented, docs corrected; **3c (v1.39.0, done)** saved Datasets
   JSON in `prefs.rs`: host Java org.json 2.325 ms → 0.395 ms pure / 0.731 ms JNI (same
   digest), 30 JNI functions, `CoreSavedTest`, 144 JVM tests; emulator verified; audit fixes
   **v1.39.1**: saved rows use `hfmeta::search_rows` (one parser, v1.38.1 output restored),
   U+FFFD cut test, 4 `prefs.rs` tests (27 Rust tests on Windows), libraries 563,224 / 629,720
   B, APK 12,391,577 B. Step 3d **v1.40.0**: saved screen-form JSON in `forms.rs` (11 JNI
   functions, 41 in total, 8 Rust tests — 35 on Windows —, `CoreFormsTest`, 151 JVM tests,
   `ima_core` 0.6.0, libraries 649,176 / 725,616 B, APK 12,468,985 B; emulator verified).
   Audit fixes **v1.40.1**: org.json numeric-string gate (leading zeros, trailing dot, `i32`
   scale → `Double`), `CoreFormsTest` oracle clamps inlined, Kotlin choice lists pinned
   through the core, docs wording; 8 `CoreFormsTest` tests, 152 JVM tests, `ima_core` 0.6.1,
   libraries 649,848 / 726,320 B, APK 12,469,809 B.
   Step 4a **v1.41.0**: dataset metadata read in `hfmeta.rs` as a typed `Meta` with flat JNI
   fields; `nativeMetaFields` replaces `nativeMetaJson` (41 exports), Kotlin `Datasets.Meta`;
   `CoreMetaTest` 4 tests, 153 JVM tests, 35 Rust tests on Windows, `ima_core` 0.7.0, libraries
   645,056 / 722,928 B, APK 12,473,901 B; emulator verified; field digests equal to v1.38.0.
   Audit fixes **v1.41.1**: `CoreMetaTest` 5 tests (`metaFromFields` fail-safe lists), exact KDoc, exact `meta_fields` preallocation (same output), README release record, bench counts/wording, JNI timeline; `ima_core` 0.7.1, 154 JVM tests, libraries 645,056 / 722,944 B, APK 12,473,897 B.
   Step 4b **v1.42.0**: `DownloadText` download status lines in `download.rs` (5 JNI exports, 46 in total, `DownloadTextTest` 3 tests, 155 JVM tests, 37 Rust tests on Windows, `ima_core` 0.8.0, libraries 651,384 / 729,880 B, APK 12,480,461 B; emulator verified with a real download). Audit fixes **v1.42.1**: `fmtBytes` locale-independent (`Locale.US`), locale test, doc artifacts. **Next**: `RestoreIndex`.
3. **v1.37.0 (done, step 3a)** — Hugging Face tree JSON parsing in `ima_core`
   (`appcore/src/hf.rs`): page rows for `Datasets.fetchTree` and `firstFile` for
   `HfAuth.firstFile`, one JNI call per page; baseline recorded first (v1.37.0 host: 29.5–29.0 ms
   org.json vs 3.1–3.4 ms Rust pure, 7.4–8.5 ms through JNI; v1.37.1 same-session: 24.73 /
   21.97 ms vs 3.55 / 4.05 ms pure, 6.41 / 7.70 ms through JNI, equal row checksums; emulator:
   wikitext 16 rows in 5.2 s). Audit fixes **v1.37.1**: trim set, flat rows, docs. Step 3b
   **v1.38.0**: `fetchMeta` card metadata (configs, `data_files` patterns, `dataset_info`,
   served splits) and `Datasets.search` in `hfmeta.rs` (23 JNI functions in total, 23 Rust
   tests since v1.38.1, `CoreMetaTest`, 141 JVM tests; emulator verified). Step 3c **v1.39.0**:
   saved Datasets JSON in `prefs.rs` (30 JNI functions, 26 Rust tests on Windows, `CoreSavedTest`,
   144 JVM tests; emulator verified); audit fixes **v1.39.1** (composed `hfmeta::search_rows`
   saved rows, 4 `prefs.rs` tests — 27 on Windows —, `ima_core` 0.5.1). Form modules moved in step 3d
   (v1.40.0) and the metadata read in step 4a (v1.41.0); the remaining prefs glue is listed under
   item 4.
4. **v1.41.0 (step 4a), v1.42.0 (step 4b), v1.43.0 (step 4c), v1.44.0 (step 4d), v1.45.0 (step 4e) and the remaining prefs glue** — the dataset
   metadata read moved in **v1.41.0** (typed `Datasets.Meta` from the core's flat fields; the
   `JSONObject(text)` read is gone); the Datasets download status lines (`DownloadText`) moved
   in **v1.42.0** (`appcore/src/download.rs`, 5 JNI exports, 46 in total, `DownloadText` thin
   wrapper, `DownloadTextTest` 3 tests, 37 Rust tests on Windows, 155 JVM tests, `ima_core`
   0.8.0, libraries 651,384 / 729,880 B, APK 12,480,461 B; emulator verified with a real
   download; audit fixes **v1.42.1**: `fmtBytes` `Locale.US`, locale test, doc artifacts, 156 JVM
   tests, APK 12,480,481 B). Step 4c **v1.43.0**: `ConfigSplit` config/split resolution in
   `configsplit.rs` (5 JNI exports, 51 in total, `ConfigSplitIndexTest` 12 tests, 159 JVM tests,
   40 Rust tests on Windows, `ima_core` 0.9.0, libraries 678,664 / 759,896 B, APK 12,518,265 B;
   emulator verified; host-JNI parity probe 219,926 checks, 0 differences). Audit fixes
   **v1.43.1**: dynamic-programming glob matcher (`O(tokens × characters)`, no backtracking),
   `Index` removed (`resolve` is the single entry point), split prefix check without
   per-candidate allocation, literal non-BMP glob characters match as one character (documented
   difference; Rust test), `ima_core` 0.9.1, libraries 678,952 / 760,640 B (51 exports each),
   41 Rust tests on Windows (42 on Unix), APK 12,519,197 B `70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`; emulator verified; parity
   probe 219,929 checks, 0 differences + 4 of 7 non-BMP cases as documented; ARCHITECTURE /
   KDoc / release-note corrections. Step 4d **v1.44.0**: `RestoreIndex` spinner index restore
   in `restoreindex.rs` (1 JNI export, 52 in total, `RestoreIndexTest` 7 tests, 162 JVM tests,
   44 Rust tests on Windows, `ima_core` 0.10.0, libraries 679,736 / 761,568 B, APK 12,520,089 B;
   emulator verified; host-JNI parity probe 300,016 checks, 0 differences). Step 4e **v1.45.0**:
   `StreamIdentity` token-stream sidecar `stream.json` parse/write in `streamidentity.rs` (2 JNI
   exports, 54 in total, `StreamIdentityTest` 7 tests, 163 JVM tests, 47 Rust tests on Windows,
   `ima_core` 0.11.0, libraries 686,544 / 770,400 B, APK 12,523,361 B;
   emulator verified; host-JNI parity probe 60,048 parse checks + 2,000 `toJson` checks, 0
   differences). Step 4f **v1.45.1**: shared org.json field readers in `jsonfields.rs` and
   `streamidentity.rs` cleanup (2 + 1 new Rust tests, 50 Rust tests on Windows, 163 JVM tests,
   `ima_core` 0.12.0, libraries 688,008 / 770,216 B, APK 12,525,469 B `d2b1bd28…`, versionCode 79;
   emulator verified; JNI unchanged at 54 exports). Step 4g **v1.49.6**: update version compare and
   network-error text in `netupdate.rs`, cached update APK hash via the core `sha256File` (2 JNI
   exports, 56 in total, 4 new Rust tests, 54 Rust tests on Windows (55 on Unix hosts), 189 JVM
   tests in 25 classes, `ima_core` 0.13.0, libraries 692,168 / 774,640 B, APK 12,545,861 B
   `76c41e1a…`, versionCode 92; emulator verified: the v1.49.6 app compared versions through the
   core and showed the core error text; the download/cached flow on the device ran in the v1.49.5
   app). Audit follow-up **v1.49.7**: Kotlin-exact trim and `toIntOrNull()` digits in `netupdate.rs`,
   pure cached-APK rule `cachedApkHit` with `UpdateCacheTest` (56 Rust tests on Windows, 57 on Unix
   hosts, 196 JVM tests in 26 classes, `ima_core` 0.14.0, libraries 692,328 / 774,336 B, APK
   12,548,397 B `29fcb28d…`, versionCode 93; emulator: the installed v1.49.6 app found and
   downloaded v1.49.7 through the core compare and re-verified the cached APK through the core
   hash; v1.49.7 reported up to date). Step 4h **v1.49.8**: run-history JSON in `protohistory.rs` and
   `optDouble` in `jsonfields.rs` (3 JNI exports, 59 in total, 7 new Rust tests, 63 Rust tests on
   Windows (64 on Unix hosts), 206 JVM tests in 27 classes, `ima_core` 0.15.0, libraries 709,208 /
   794,216 B, APK 12,562,573 B `8caf017a…`, versionCode 94; emulator: the installed v1.49.7 app found
   and downloaded v1.49.8 and served the cached APK through its own cached-APK rule; v1.49.8 ran a
   fresh Custom 16 run and showed its history line through the core). Audit follow-up **v1.49.9**: `cachedApkDecision` with a lazy hash,
   one private size rule, `PrototypeStore.historyEntry` removed, `opt_double` docs in one place (3
   test changes, 208 JVM tests in 27 classes, `ima_core` 0.15.0 unchanged, Rust 6,029 lines,
   libraries 709,208 / 794,216 B, APK 12,562,977 B `35cc734c…`, versionCode 95; emulator: the
   v1.49.8 app found and downloaded v1.49.9 and served the cached APK twice; v1.49.9 added a second
   history entry through the core). Step 4i **v1.49.10**: mask and evaluation rules of
   `PrototypeFormat` in `protoeval.rs` (7 JNI exports, 66 in total, `ima_core` 0.16.0; 4 new Rust
   tests, 67 Rust tests on Windows / 68 on Unix hosts; 6 new JVM tests in `CoreEvalTest`, 214 JVM
   tests in 28 classes; Rust 6,416 lines; libraries 716,248 / 802,336 B; APK 12,571,193 B
   `0af31f3b…`, versionCode 96; emulator: the v1.49.9 app found and downloaded v1.49.10 and served
   the cached APK twice; v1.49.10 showed the saved result detail through the core and added a third
   history entry). Audit follow-up **v1.49.11**: `eval_reference` → `eval_reference_value` (`f64`)
   + `eval_reference_label` (`String`) from one rule, redundant `has` check removed, trimmed
   module header, `jsonfields.rs` consumer list; JNI `nativeEvalReferenceValue` (`jdouble`) +
   `nativeEvalReferenceLabel` replace `nativeEvalReference` (67 exports, `ima_core` 0.17.0);
   `CoreEvalTest` 7 tests (`specConstantsMatchTheCoreRules`, all-id `Math.log` text sweep); 215
   JVM tests in 28 classes, 67 Rust tests on Windows (68 on Unix hosts), Rust 6,420 lines,
   libraries 718,560 / 804,192 B, APK 12,570,701 B `ed36c695…`, versionCode 97; emulator: v1.49.11 installed over v1.49.10 data,
   reported `Up to date: v1.49.11` at 12:10:15 and 12:11:07, showed the saved result detail through
   the core (`ima_core 0.17.0 (Rust)`) and added a fourth history entry; the v1.49.10 app's update
   download and cached-APK checks were not captured this round (see TESTING). Step 4j **v1.49.12**: rate, budget and label rules and texts of
   `PrototypeFormat` in `protoformat.rs` (16 JNI exports) plus `arm_mask_note` in `protoeval.rs`
   (1 export), 84 in total, `ima_core` 0.18.0; 5 + 1 new Rust tests, 73 Rust tests on Windows (74 on
   Unix hosts); 3 new JVM tests in `CoreProtoTest`, 218 JVM tests in 29 classes; Rust 7,054
   lines; libraries 731,712 / 818,792 B; APK 12,585,277 B `3036940e…`, versionCode 98; emulator: the v1.49.12 release APK (versionCode 98) was installed with `adb install -r` over the v1.49.11 app (versionCode 97) on its data (4 history entries, checkpoint proto_1227_121250); the v1.49.11 launch check at 12:51:17 downloaded v1.49.12 (`Update v1.49.12 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 12:52:05 and 12:52:15 served the cached APK (`Update v1.49.12 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.12 launch check at 12:52:46 and Check now at 12:54:04 showed `Installed: v1.49.12 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.12 (latest release: v1.49.12).`; Hardware card: `Computed by the Rust core: ima_core 0.18.0 (Rust).`; the saved v1.49.11 result card shown by the v1.49.12 app carried `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 167 s → checkpoint `proto_1227_125546` (512 tokens, 3.44 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (5 runs)` and report `RUN HISTORY (newest first, 5 runs)` with the new `#1  12-27 12:58 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.44 tok/s · proto_1227_125546 · loss masked to 11,262 ids` first and the earlier `#2`–`#5` entries after it; the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested. Step 4k **v1.49.13**: stream-choice rules and refusal texts of
   `PrototypeFormat` in `protostream.rs` (12 JNI exports) and `group_long` in `protoformat.rs`,
   96 in total, `ima_core` 0.19.0; 5 new Rust tests, 78 Rust tests on Windows (79 on Unix hosts);
   4 new JVM tests in `CoreStreamTest`, 222 JVM tests in 30 classes; Rust 7,639 lines;
   libraries 753,616 / 844,736 B; APK 12,604,945 B `12dcbd68…`, versionCode 99; emulator: the v1.49.13 release APK (versionCode 99) was installed with `adb install -r` over the v1.49.12 app (versionCode 98) on its data (5 history entries, checkpoint proto_1227_125546, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.12 launch check at 13:39:21 downloaded v1.49.13 (`Update v1.49.13 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 13:45:46 and 13:45:51 served the cached APK (`Update v1.49.13 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.13 launch check at 13:46:04 and Check now at 13:47:20 showed `Installed: v1.49.13 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.13 (latest release: v1.49.13).`; Hardware card: `Computed by the Rust core: ima_core 0.19.0 (Rust).`; the saved v1.49.12 result card shown by the v1.49.13 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; the automatic-prototype Continue hint (core `continue_hint`) read `Fresh: reset the session to the same deterministic weights before training. Continue (latest valid checkpoint): load proto_1227_125546 (512 tokens trained) first, then train the selected budget on the next part of the token stream` before the run and named `proto_1227_134902` after it; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 151 s → checkpoint `proto_1227_134902` (512 tokens, 3.69 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (6 runs)` and report `RUN HISTORY (newest first, 6 runs)` (4,738 characters, 81 lines) with the new `#1  12-27 13:51 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.69 tok/s · proto_1227_134902 · loss masked to 11,262 ids` first and the earlier entries `#2`–`#5` after it in the report (`#1`–`#6` on the Dashboard card); the short-stream, offset, mismatch and unreadable-stream refusal texts and the skipped-unreadable note did not occur in this run (host-tested only); the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested. Step 4l **v1.49.14**: report text helpers of
   `PrototypeReport` in `protoreport.rs` (8 JNI exports), 104 in total, `ima_core` 0.20.0; 6 new
   Rust tests, 84 Rust tests on Windows (85 on Unix hosts); 5 new JVM tests in `CoreReportTest`,
   227 JVM tests in 31 classes; Rust 8,143 lines; libraries 780,208 / 878,408 B; APK 12,626,789 B
   `e28398be…`, versionCode 100; emulator: the v1.49.14 release APK (versionCode 100) was installed with `adb install -r` over the v1.49.13 app (versionCode 99) on its data (6 history entries, checkpoint proto_1227_134902, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.13 launch check at 14:38:15 downloaded v1.49.14 (`Update v1.49.14 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 14:40:59 and 14:41:08 served the cached APK (`Update v1.49.14 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.14 launch check at 14:41:41 and Check now at 14:43:01 showed `Installed: v1.49.14 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.14 (latest release: v1.49.14).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the saved v1.49.13 result card shown by the v1.49.14 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 171 s → checkpoint `proto_1227_144456` (512 tokens, 3.41 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); the report (4,919 characters, 84 lines) showed the core texts: `MODEL SPEC (reported by the engine)` rows of `specSummary` (`acl 500,000 / 500,000 ok` … `transformer 148,100,000 / 148,100,000 ok`, `vocab 256000 · hidden 768 · heads 12×64`), `AUTOMATIC CHECKS (7 / 7 passed)` rows of `checkRows`, the `SAMPLES (best first)` summary `3 prompts · all ids inside mask [16, 11262): 3/3 · with readable text: 3/3`, the `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block with meta `64 tokens · mask [16, 11262): all ids inside · readable chars: 299 · stopped by boundary: false · ACL boundary hit after 24 tokens`, `start: fresh weights (same deterministic start every run)` and `RUN HISTORY (newest first, 7 runs)` with `#1  12-27 14:47 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.41 tok/s · proto_1227_144456 · loss masked to 11,262 ids` first; the Dashboard card showed `RUN HISTORY — newest first (6 runs)`; no `LAST MANUAL CHECK` section appeared (the AVD has no saved manual check, so the manual-check text was not on the device) and the run's long sample reported a boundary hit, so `ACL boundary hit: none` did not appear; the crash buffer was cleared at the start of the device session and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested. Next candidates: the
   text helpers left in Kotlin by decision (`readyDetail`, `previousLine`, `formatHistory`,
   `sampleMeta`; float formats and dates); `PrefsJson`
   and `PrototypePrefs` stay Kotlin (SharedPreferences calls without JSON or rule logic). These
   small modules move for one core in Rust, not for speed.
5. **C++ engine evaluation by module** — start with `spec.cpp` (golden JSON vectors) and
   `checkpoint.cpp` (golden files) only if parity is cheap; numerical kernels stay C++ unless
   a Rust port is bit-exact and faster on the phone. The engine JNI names and data formats do
   not change in any case.

## Compatibility and rollback

* minSdk 29 (Android 10), `arm64-v8a` and `x86_64` only, unchanged.
* Data formats unchanged: vocabulary `IMAVOCAB1`, manifest JSON, prefs keys (`datasets_*`,
  `hf_token`, `datasets_form_json`, `datasets_summary_json`, `datasets_meta_json`,
  `train_form_json`, `train_extras_json`, `vocab_form_json`, `exp_form_json`), checkpoints.
* JNI interfaces: `Native.*` (engine, 21 functions) unchanged; `TokNative.*` (tokenizer) keeps its 11 exports unchanged and gains `nativeEncodeFileCancellable` in v1.49.15 (12 exports; `nativeEncodeFile` stays in the library). Kotlin binds only `nativeEncodeFileCancellable` since v1.49.16 (`EncodeProgress` and the `nativeEncodeFile` binding were removed).
  New interface: `CoreNative.*` in `libima_core.so`. Core JNI change in v1.41.0:
  `nativeMetaJson(id, body, splits) -> String` is replaced by `nativeMetaFields(id, body, splits)
  -> String[]` (flat fields); only `CoreNative.kt` calls it (41 exports, unchanged count).
  Core JNI change in v1.42.0: 5 new functions `nativeDownloadBegin`, `nativeDownloadProgress`,
  `nativeDownloadFailed`, `nativeDownloadFinished`, `nativeDownloadFixed` (46 exports; only
  `CoreNative.kt` calls them).
  Core JNI change in v1.43.0: 5 new functions `nativeConfigSplitFixed`, `nativeConfigSplitResolve`,
  `nativeConfigSplitLabel`, `nativeConfigSplitTag`, `nativeConfigSplitIsDataName` (51 exports;
  only `CoreNative.kt` calls them).
  Core JNI change in v1.44.0: 1 new function `nativeRestoreIndex` (52 exports; only
  `CoreNative.kt` calls it).
  Core JNI change in v1.45.0: 2 new functions `nativeStreamIdentityParse`,
  `nativeStreamIdentityJson` (54 exports; only `CoreNative.kt` calls them).
  JNI change in v1.45.1: none (54 exports, same names and parameters).
  Core JNI change in v1.49.6: 2 new functions `nativeVersionNewer`, `nativeNetError` (56 exports;
  only `CoreNative.kt` calls them).
  JNI change in v1.49.7: none (56 exports, same names and parameters; rule-only change).
  JNI change in v1.49.8: 3 new functions `nativeHistoryEntry`, `nativeHistoryAppend`, `nativeHistorySeed`
  (59 exports; only `CoreNative.kt` calls them).
  JNI change in v1.49.9: none (59 exports, same names and parameters; no core code change).
  JNI change in v1.49.10: 7 new functions `nativeEvalNormalizeMask`, `nativeEvalVocabMask`,
  `nativeEvalVocabLabel`, `nativeEvalIdsFromLabel`, `nativeEvalLossMask`, `nativeEvalMask`,
  `nativeEvalReference` (66 exports; only `CoreNative.kt` calls them).
  JNI change in v1.49.11: `nativeEvalReference` (`String[2]` bit text) is replaced by
  `nativeEvalReferenceValue` (`jdouble`) and `nativeEvalReferenceLabel` (`jstring`) (67 exports;
  only `CoreNative.kt` calls them).
  JNI change in v1.49.12: 17 new functions, 16 `nativeProto*` for `protoformat.rs`
  (`nativeProtoRateScale`, `nativeProtoRateLabel`, `nativeProtoRateNote`,
  `nativeProtoRateChoiceLabel`, `nativeProtoRateArmLabel`, `nativeProtoRateChoiceIndex`,
  `nativeProtoBudgetName`, `nativeProtoBudgetScale`, `nativeProtoBudgetLabel`,
  `nativeProtoCustomLabel`, `nativeProtoClampCustomChunks`, `nativeProtoTrainMoreLabel`,
  `nativeProtoBudgetPrefKey`, `nativeProtoBudgetPrefIndex`, `nativeProtoCustomChunksFromTyped`,
  `nativeProtoFmtEta`), plus `nativeEvalArmMaskNote(armJson)` (84 exports; only `CoreNative.kt`
  calls them).
  JNI change in v1.49.13: 12 new functions, all `nativeProto*` for `protostream.rs`
  (`nativeProtoMinStreamTokens`, `nativeProtoPickStream`, `nativeProtoPickReadableStream`,
  `nativeProtoSavedStreamIndex`, `nativeProtoSkippedUnreadable`, `nativeProtoSkippedUnreadableNote`,
  `nativeProtoIsCheckpointStream`, `nativeProtoOffsetError`, `nativeProtoShortStreamError`,
  `nativeProtoStreamMismatchError`, `nativeProtoUnreadableStreamError`,
  `nativeProtoContinueHint`) (96 exports; only `CoreNative.kt` calls them).
  JNI change in v1.49.14: 8 new functions, all `nativeProtoReport*` for `protoreport.rs`
  (`nativeProtoReportBoundaryHit`, `nativeProtoReportStartLine`, `nativeProtoReportSampleSummary`,
  `nativeProtoReportLongSampleMeta`, `nativeProtoReportLongSampleBlock`,
  `nativeProtoReportManualLine`, `nativeProtoReportSpecSummary`, `nativeProtoReportCheckRows`)
  (104 exports; only `CoreNative.kt` calls them).
* v1.46.0 is an application feature release, not a migration step: the Rust core, its JNI
  surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin grew to 44 files /
  8871 lines with 172 tests in 24 classes (`ExperimentReport.kt`, `ExperimentReportTest`).
* v1.46.1 (audit fixes) is also an application release: the Rust core, its JNI surface (54 exports)
  and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files / 8891 lines with 175 tests in
  24 classes (`ReportEnv.kt`, 3 new tests in `ExperimentReportTest`).
* v1.47.0 (custom Automatic prototype budget) is also an application release: the Rust core, its
  JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files / 8977 lines
  with 176 tests in 24 classes (`PrototypeTextTest` 55 tests).
* v1.47.1 (automatic stream choice + audit fixes) is also an application release: the Rust core, its
  JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files / 9013 lines
  with 177 tests in 24 classes (`PrototypeTextTest` 56 tests).
* v1.47.2 (stream-choice and helper polish) is also an application release: the Rust core, its
  JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files / 9010 lines
  with 177 tests in 24 classes (`PrototypeTextTest` 56 tests).
* v1.48.0 (checkpoint-aware stream choice and raw fallback) is also an application release: the
  Rust core, its JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files /
  9061 lines with 178 tests in 24 classes (`PrototypeTextTest` 57 tests).
* v1.49.7 (step 4g audit follow-up: Kotlin-exact trim and digit parsing, pure cached-APK rule) is a
  migration follow-up: `ima_core` 0.14.0, 56 JNI exports, Rust core 5,476 lines with 56 Rust tests on
  Windows (57 on Unix hosts), Kotlin 47 files / 9332 lines with 196 tests in 26 classes
  (`UpdateCacheTest` 6 tests, `UpdateVersionTest` 5 tests); libraries 692,328 / 774,336 B; APK
  12,548,397 B; stored data and formats unchanged.
* v1.50.1 (audit follow-up: field-based merge duplicates `canonical_entry` / `already_kept` in
  `protohistory.rs` + 1 test, shared `array_of`; `mergeFailedToast`, dialog skip sentence, KDocs and
  doc corrections; `ima_core` 0.25.1). Rust core 8,977 lines (was 8,930), 96 tests on Windows (was
  95); `libima_core.so` 829,880 / 929,016 B (was 828,648 / 927,272); Kotlin 55 files / 10,963 lines,
  tests 37 files / 6,740 lines / 308 tests in 37 classes.
* v1.50.0 (run-history merge: `protohistory::merge_json` + 3 tests, JNI `nativeHistoryMerge`, 106 → 107
  exports; `CoreNative.historyMerge`, `PrototypeHistoryText.merge`, `PrototypeHistoryImport`
  `mergeButton` / `mergedToast`, `DashboardScreen.mergeImported`; `ima_core` 0.25.0). Rust core 8,930
  lines (was 8,789), 95 tests on Windows (was 92); `libima_core.so` 828,648 / 927,272 B (was 802,576 /
  903,784); Kotlin 55 files / 10,957 lines, tests 37 files / 6,712 lines / 307 tests in 37 classes.
* v1.49.45 (no Rust change: the engine session starts on a worker thread — `Engine.kt` `warmUp()`, new
  pure `EngineStart.kt` + 2 tests; last inline import toasts in `PrototypeHistoryImport` + 1 test;
  v1.49.44 doc statements corrected). Kotlin 55 files / 10,876 lines (was 54 / 10,792), tests 37 files /
  6,629 lines / 304 tests in 37 classes (was 36 / 6,588 / 301 in 36); `ima_core` 0.24.3, 106 JNI exports
  and `libima_core.so` (802,576 / 903,784 B) unchanged.
* v1.49.44 (audit follow-up: `import_int` lower bound 0 for every whole-number column, `import_opt_int`,
  one `import_cell` match over `CSV_COLUMNS`; `DashboardScreen.importHistory` reads / decodes / parses on
  a worker thread, busy re-checks in `showImportConfirm` and on `Replace` / `Import`; new
  `PrototypeHistoryImport` + `PrototypeHistoryImportTest` (5 tests); empty block heading + hint;
  `the core returned an unreadable history` text) raises `ima_core` 0.24.2 → 0.24.3; `libima_core.so`
  rebuilt for `arm64-v8a` 802,576 B (was 799,792) and `x86_64` 903,784 B (was 900,992); 92 Rust tests,
  Rust core 18 files / 8,789 lines (was 8,776). Kotlin 54 files / 10,792 lines (was 53 / 10,720) with
  301 tests in 36 classes, tests 36 files / 6,588 lines (was 35 / 6,510). JNI interface unchanged.
* v1.49.43 (run-history CSV import: `import_csv` + `csv_records` in `protohistory.rs`, JNI
  `nativeHistoryImportCsv` `String[2]` = ok + history JSON / error + reason, 106 exports;
  `CoreNative.historyImportCsv`; `PrototypeHistoryText.ImportedHistory` / `importCsv`;
  `PrototypeStore.replaceHistory`; Dashboard `Import history (CSV)…` button +
  `PickAction.IMPORT_HISTORY_CSV`; `Import run history` confirm dialog) raises `ima_core` 0.24.1 →
  0.24.2; `libima_core.so` rebuilt for `arm64-v8a` 799,792 B (was 788,920) and `x86_64` 900,992 B
  (was 887,560); 92 Rust tests on Windows, Rust core 18 files / 8,776 lines (was 8,431). Kotlin 53
  files / 10,720 lines (was 10,599) with 296 tests in 35 classes, tests 35 files / 6,510 lines (was
  6,411). The history entry format (17 fields), the history cap (32), the CSV columns and the engine
  interface unchanged.
* v1.49.42 (audit follow-up: `CSV_COLUMNS` table + `CsvKind` + `csv_cell`, `csv_measured` / `csv_rate`,
  schema test; `historyCsvDialog` with Copy / Save file… / Close; SAF `createDoc` + `onPick` writes
  `ima_run_history_MMDD_HHMMSS.csv` as `text/csv`; `PickAction.EXPORT_HISTORY_CSV`) changes
  `protohistory.rs` and raises `ima_core` 0.24.0 → 0.24.1 (105 JNI exports unchanged); `libima_core.so`
  rebuilt for `arm64-v8a` 788,920 B (was 791,528) and `x86_64` 887,560 B (was 891,816); 89 Rust tests on
  Windows, Rust core 18 files / 8,431 lines (was 8,356). Kotlin 53 files / 10,599 lines (was 10,549) with
  293 tests in 35 classes, tests 35 files / 6,411 lines (unchanged). The CSV text format, history entry
  format (17 fields), history cap (32), checkpoints, token streams and the engine interface unchanged.
* v1.49.41 (run-history CSV export: `protohistory::csv`, `CSV_HEADER`, JNI `nativeHistoryCsv`,
  `CoreNative.historyCsv`, `PrototypeHistoryText.csvText`, `PrototypeReport.historyCsv`, Dashboard
  `Export history (CSV)` button; 3 Rust tests) raises `ima_core` 0.23.0 → 0.24.0 and the JNI exports
  104 → 105; `libima_core.so` rebuilt for `arm64-v8a` 791,528 B (was 782,712) and `x86_64` 891,816 B
  (was 879,656); 88 Rust tests on Windows, Rust core 18 files / 8,356 lines (was 8,223). Kotlin 53
  files / 10,549 lines (was 10,499) with 293 tests in 35 classes, tests 35 files / 6,411 lines (was
  6,361). History entry format (17 fields), history cap (32), checkpoints, token streams and the engine
  interface unchanged.
* v1.49.40 (new `Fmt.kt` with `fmtUs` + `fmtStamp`, six generated names, `FmtBytesTest` 7)
  changes no Rust file: `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 /
  879,656 B unchanged, 85 Rust tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 53
  files / 10,499 lines (was 52 / 10,488) with 290 tests in 35 classes, tests 35 files / 6,361 lines
  (was 35 / 6,337); the native libraries in the APK are byte-identical to v1.49.39; stored data and
  formats unchanged.
* v1.49.39 (`fmtUs` for the 40 remaining direct calls and the two hex fingerprints, `FmtBytesTest` 6)
  changes no Rust file: `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 /
  879,656 B unchanged, 85 Rust tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 52
  files / 10,488 lines (was 52 / 10,485) with 289 tests in 35 classes, tests 35 files / 6,337 lines
  (was 35 / 6,314); the native libraries in the APK are byte-identical to v1.49.38; stored data and
  formats unchanged.
* v1.49.38 (`ChartText.lineState` / `total` / `hasBars(total)`, the title drawn in every state)
  changes no Rust file: `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 /
  879,656 B unchanged, 85 Rust tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 52
  files / 10,485 lines (was 52 / 10,460) with 288 tests in 35 classes (`ChartTextTest` 9), tests
  35 files / 6,314 lines (was 35 / 6,310); the native libraries in the APK are byte-identical to
  v1.49.37; stored data and formats unchanged.
* v1.49.37 (`ChartText.hasBars` / `allFinite` and the words `NO_DATA` / `NOT_FINITE` drawn by the views,
  the one name `LOSS_NEXT_TITLE`) changes no Rust file: `ima_core` stays 0.23.0, 104 JNI exports,
  `libima_core.so` 782,712 / 879,656 B unchanged, 85 Rust tests on Windows (run in v1.49.30), Rust
  core 8,223 lines. Kotlin 52 files / 10,460 lines (was 52 / 10,424) with 288 tests in 35 classes
  (`ChartTextTest` 9), tests 35 files / 6,310 lines (was 35 / 6,277); the native libraries in the APK
  are byte-identical to v1.49.36; stored data and formats unchanged.
* v1.49.36 (`ChartText.rowLabel` / `rowValue` as the one histogram row rule, `no data yet` for a zero
  total, `not a finite value` for non-finite series values, Experiments title `loss next-token per
  chunk`) changes no Rust file: `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 /
  879,656 B unchanged, 85 Rust tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 52
  files / 10,421 lines (was 52 / 10,401) with 286 tests in 35 classes (`ChartTextTest` 7), tests 35
  files / 6,269 lines (was 35 / 6,246); the native libraries in the APK are byte-identical to
  v1.49.35; stored data and formats unchanged.
* v1.49.35 (`ChartText.kt`: screen-reader text of the charts) changes no Rust file: `ima_core` stays
  0.23.0, 104 JNI exports, `libima_core.so` 782,712 / 879,656 B unchanged, 85 Rust tests on Windows
  (run in v1.49.30), Rust core 8,223 lines. Kotlin 52 files / 10,401 lines (was 51 / 10,331) with
  284 tests in 35 classes (`ChartTextTest` 5); the native libraries in the APK are byte-identical
  to v1.49.34; stored data and formats unchanged.
* v1.49.34 (`fmtUs`: the screen number format with `Locale.US`) changes no Rust file: as in v1.49.33,
  `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 / 879,656 B unchanged, 85 Rust
  tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 51 files / 10,331 lines (was
  51 / 10,318) with 279 tests in 34 classes (`FmtBytesTest` 5); the native libraries in the APK are
  byte-identical to v1.49.33; stored data and formats unchanged.
* v1.49.33 (`PrototypeCard.kt` and `PrototypeHistoryText.kt` split out of `PrototypeReport.kt`) changes
  no Rust file: as in v1.49.32, `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 /
  879,656 B unchanged, 85 Rust tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 51
  files / 10,318 lines (was 49 / 10,255) with 278 tests in 34 classes (`PrototypeTextTest` 83,
  `PrototypeStoreTest` 13); the native libraries in the APK are byte-identical to v1.49.32; stored
  data and formats unchanged.
* v1.49.32 (no-result card cached on the `CardEntry` path) changes no Rust file: as in v1.49.31,
  `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` 782,712 / 879,656 B unchanged,
  85 Rust tests on Windows (run in v1.49.30), Rust core 8,223 lines. Kotlin 49 files / 10,255
  lines with 278 tests in 34 classes (`PrototypeTextTest` 83, `PrototypeStoreTest` 13); the
  native libraries in the APK are byte-identical to v1.49.31; stored data and formats unchanged.
* v1.49.31 (history on a no-result card, publish after write, entry-based card cache check) changes
  no Rust file: `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` unchanged (782,712 /
  879,656 B, `39cf78a7…` / `97842837…`), 85 Rust tests on Windows (run in v1.49.30), Rust core
  8,223 lines. Kotlin 49 files / 10,253 lines with 277 tests in 34 classes (`PrototypeTextTest` 82,
  `PrototypeStoreTest` 13), Rust tokenizer 1,364 lines with 3 host tests, APK 12,652,501 B
  `bea2031c…`, versionCode 117; history entry format (17 fields) and cap (32) unchanged,
  checkpoints and streams unchanged.
* v1.49.30 (directory-aware card cache, one immutable result cache entry) changes no Rust file:
  `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` unchanged (782,712 / 879,656 B,
  `39cf78a7…` / `97842837…`), 85 Rust tests on Windows, Rust core 8,223 lines. Kotlin 49 files
  / 10,238 lines with 276 tests in 34 classes (`PrototypeTextTest` 82, `PrototypeStoreTest` 12),
  Rust tokenizer 1,364 lines with 3 host tests, APK 12,652,473 B `010bb356…`, versionCode 116;
  history entry format (17 fields) and cap (32) unchanged, checkpoints and streams unchanged.
* v1.49.29 (stamped result cache, one immutable card-cache entry) changes no Rust file:
  `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` unchanged (782,712 / 879,656 B,
  `39cf78a7…` / `97842837…`), 85 Rust tests on Windows, Rust core 8,223 lines. Kotlin 49 files
  / 10,244 lines with 275 tests in 34 classes (`PrototypeTextTest` 81, `PrototypeStoreTest` 12),
  Rust tokenizer 1,364 lines with 3 host tests, APK 12,651,533 B `3692f8c2…`, versionCode 115;
  history entry format (17 fields) and cap (32) unchanged, checkpoints and streams unchanged.
* v1.49.28 (history-file stamp in the card cache) changes no Rust file:
  `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` unchanged (782,712 / 879,656 B,
  `39cf78a7…` / `97842837…`), 85 Rust tests on Windows, Rust core 8,223 lines. Kotlin 49 files
  / 10,214 lines with 273 tests in 34 classes (`PrototypeTextTest` 80, `PrototypeStoreTest` 11),
  Rust tokenizer 1,364 lines with 3 host tests, APK 12,650,225 B `3854f50d…`, versionCode 114;
  history entry format (17 fields) and cap (32) unchanged, checkpoints and streams unchanged.
* v1.49.27 (history redraw key, single owner for the stored run count) changes no Rust file:
  `ima_core` stays 0.23.0, 104 JNI exports, `libima_core.so` unchanged (782,712 / 879,656 B,
  `39cf78a7…` / `97842837…`), 85 Rust tests on Windows, Rust core 8,223 lines. Kotlin 49 files
  / 10,184 lines with 270 tests in 34 classes (`PrototypeTextTest` 78), Rust tokenizer 1,364
  lines with 3 host tests, APK 12,649,141 B `d053616b…`, versionCode 113; history entry
  format (17 fields) and cap (32) unchanged, checkpoints and streams unchanged.
* v1.49.26 (32-run history, stored count in the Dashboard heading, probe helper cleanup) changes
  the Rust core: `protohistory.rs` (305 lines, was 303) `MAX` 12 → 32, `ima_core` 0.22.0 →
  0.23.0, 104 JNI exports unchanged, 85 Rust tests on Windows (renamed
  `append_keeps_thirty_two_newest_first`), Rust core 8,223 lines; `libima_core.so` rebuilt
  (same sizes, new hashes: `39cf78a7…` / `97842837…`). Kotlin 49 files / 10,177 lines with
  269 tests in 34 classes (`PrototypeTextTest` 77, `CoreHistoryTest` 8), Rust tokenizer 1,364
  lines with 3 host tests, APK 12,649,373 B `f92c075a…`, versionCode 112; the history entry
  format is unchanged (17 fields), checkpoints and streams unchanged.
* v1.49.25 (probe gain in the history rows and the vs-previous line) changes the Rust core:
  `protohistory.rs` (303 lines, was 275) keeps the four held-out probe fields in every history
  entry (17 fields), `ima_core` 0.21.1 → 0.22.0, 104 JNI exports unchanged, 85 Rust tests on
  Windows, 86 on Unix hosts (unchanged; probe cases added inside three existing tests), Rust
  core 8,221 lines; `libima_core.so` rebuilt: 782,712 /
  879,656 B. Kotlin 49 files / 10,159 lines with 268 tests in 34 classes (`PrototypeTextTest`
  76, `CoreHistoryTest` 8), Rust tokenizer 1,364 lines with 3 host tests, APK 12,648,425 B
  `3ec47cc6…`, versionCode 111; the history entry gains four fields (old entries read with the
  "no probe" defaults), checkpoints and streams unchanged.
* v1.49.21 (one TokenizeJob.isRunning rule, tokenize failure line on the device) changes no
  Rust code: `ima_core` stays 0.21.1, `libima_core.so` 780,224 / 878,408 B unchanged, Rust core
  8,191 lines with 85 tests on Windows, 104 JNI exports; Kotlin 48 files / 9812 lines with 246
  tests in 33 classes (`TokenizeJobTest` 15, `FmtBytesTest` 4), Rust tokenizer 1,364 lines
  with 3 host tests, APK 12,637,421 B `398fad47…`, versionCode 107; stored data and formats
  unchanged.
* v1.49.20 (tokenize job display) changes no Rust code: `ima_core` stays 0.21.1, `libima_core.so`
  780,224 / 878,408 B unchanged, Rust core 8,191 lines with 85 tests on Windows, 104 JNI
  exports; Kotlin 48 files / 9801 lines with 245 tests in 33 classes (`TokenizeJobTest` 14,
  `FmtBytesTest` 4), Rust tokenizer 1,364 lines with 3 host tests, APK 12,637,245 B `32cc9b0a…`,
  versionCode 106; stored data and formats unchanged.
* v1.49.19 (cleanup after the v1.49.18 audit) changes the Rust core without behaviour change:
  `fmt_bytes` uses the named constants `BYTES_KB`, `BYTES_MB_SWITCH` and `BYTES_GB_SWITCH`
  (`appcore/src/lib.rs`, 825 lines), `ima_core` 0.21.0 → 0.21.1, 104 JNI exports, 85 Rust tests
  on Windows, Rust core 8,191 lines; `libima_core.so` rebuilt: 780,224 / 878,408 B. Kotlin 48
  files / 9781 lines with 244 tests in 33 classes (`TokenizeJobTest` 13, `FmtBytesTest` 4),
  dead helpers `fmtNum`, `stateFile`, `historyFile`, `manualCheckFile` removed, Rust tokenizer
  1,364 lines with 3 host tests, APK 12,636,477 B `14ae0e61…`, versionCode 105; stored data and
  formats unchanged.
* v1.49.18 (byte-size boundary, tokenize job snapshot) changes the Rust core: `fmt_bytes` in
  `appcore/src/lib.rs` picks the unit from the rounded value (switch at 1_048_525 and
  1_073_689_396 bytes), `ima_core` 0.20.0 → 0.21.0, 104 JNI exports, one new Rust test (84 → 85
  on Windows), Rust core 8,175 lines; `libima_core.so` rebuilt: 780,224 / 878,408 B. Kotlin 48
  files / 9785 lines with 244 tests in 33 classes (`TokenizeJobTest` 12, `FmtBytesTest` 5),
  Rust tokenizer 1,364 lines with 3 host tests, APK 12,637,081 B `0f2b3261…`, versionCode 104;
  stored data and formats unchanged.
* v1.49.17 (tokenize job cleanup) is an application release: core unchanged (`ima_core`
  0.20.0, 104 JNI exports), libraries unchanged, Kotlin 48 files / 9737 lines with 236 tests in
  32 classes (`TokenizeJobTest` 9), Rust tokenizer 1,364 lines with 3 host tests, APK 12,634,261 B
  `71415f8a…`, versionCode 103; stored data and formats unchanged.
* v1.49.16 (tokenize job status line) is an application release: core unchanged (`ima_core`
  0.20.0, 104 JNI exports), libraries unchanged, Kotlin 47 files / 9724 lines with 234 tests in
  32 classes (`TokenizeJobTest` 7), Rust tokenizer 1,364 lines with 3 host tests, APK 12,632,657 B
  `089ac239…`, versionCode 102; stored data and formats unchanged.
* v1.49.15 (cancellable tokenization) is an application release: core unchanged (`ima_core`
  0.20.0, 104 JNI exports), tokenizer crate rebuilt (12 exports, `nativeEncodeFileCancellable`,
  `libima_tokenizer.so` 549,888 / 607,696 B), Kotlin 47 files / 9692 lines with 231 tests in
  32 classes (`TokenizeJobTest` 4), Rust tokenizer 1,364 lines with 3 host tests, APK 12,632,673 B
  `4ead9fe2…`, versionCode 101; stored data and formats unchanged.
* v1.49.14 (step 4l: report text helpers of the automatic prototype in `protoreport.rs`) is a
  migration step: `ima_core` 0.20.0, 104 JNI exports, Rust core 8,143 lines with 84 Rust tests
  on Windows (85 on Unix hosts), Kotlin 47 files / 9579 lines with 227 tests in 31 classes
  (`CoreReportTest` 5), libraries 780,208 / 878,408 B, APK 12,626,789 B `e28398be…`, versionCode
  100; behaviour, stored data and formats unchanged (one deliberate difference: `specSummary`
  skips a non-object component element).
* v1.49.13 (step 4k: stream-choice rules and refusal texts of the automatic prototype in
  `protostream.rs`, `group_long` in `protoformat.rs`) is a migration step: `ima_core` 0.19.0, 96
  JNI exports, Rust core 7,639 lines with 78 Rust tests on Windows (79 on Unix hosts), Kotlin 47
  files / 9580 lines with 222 tests in 30 classes (`CoreStreamTest` 4), libraries 753,616 /
  844,736 B, APK 12,604,945 B `12dcbd68…`, versionCode 99; behaviour, stored data and formats
  unchanged.
* v1.49.12 (step 4j: rate, budget and label rules of the automatic prototype in `protoformat.rs`,
  `arm_mask_note` in `protoeval.rs`) is a migration step: `ima_core` 0.18.0, 84 JNI exports, Rust
  core 7,054 lines with 73 Rust tests on Windows (74 on Unix hosts), Kotlin 47 files / 9522 lines
  with 218 tests in 29 classes (`CoreProtoTest` 3), libraries 731,712 / 818,792 B, APK 12,585,277 B
  `3036940e…`, versionCode 98; behaviour, stored data and formats unchanged.
* v1.49.11 (step 4i audit follow-up: JNI `double` reference value via `nativeEvalReferenceValue` +
  `nativeEvalReferenceLabel`, one-rule `protoeval.rs` docs, spec constants locked by test, full
  `Math.log` text sweep) is a migration follow-up: `ima_core` 0.17.0, 67 JNI exports, Rust core
  6,420 lines with 67 Rust tests on Windows (68 on Unix hosts), Kotlin 47 files / 9451 lines with
  215 tests in 28 classes (`CoreEvalTest` 7), libraries 718,560 / 804,192 B, APK 12,570,701 B
  `ed36c695…`, versionCode 97; behaviour, stored data and formats unchanged.
* v1.49.10 (step 4i: mask and evaluation rules of the automatic prototype in `protoeval.rs`; 7 new
  JNI exports, `ima_core` 0.16.0, 66 in total, Rust core 6,416 lines with 67 Rust tests on Windows
  (68 on Unix hosts), Kotlin 47 files / 9448 lines with 214 tests in 28 classes (`CoreEvalTest` 6),
  libraries 716,248 / 802,336 B, APK 12,571,193 B `0af31f3b…`, versionCode 96; stored data and
  formats unchanged).
* v1.49.9 (step 4h audit follow-up: `cachedApkDecision` with a lazy hash, one size rule, test-only
  `PrototypeStore.historyEntry` removed, `opt_double` docs in one place) is a migration follow-up:
  `ima_core` 0.15.0, 59 JNI exports, Rust core 6,029 lines with 63 Rust tests on Windows (64 on Unix
  hosts), Kotlin 47 files / 9395 lines with 208 tests in 27 classes (`UpdateCacheTest` 9 tests);
  libraries 709,208 / 794,216 B; APK 12,562,977 B; stored data and formats unchanged.
* v1.49.8 (step 4h: run-history JSON in the Rust core, org.json `optDouble`, cached-APK rule owner) is
  a migration release: `ima_core` 0.15.0, 59 JNI exports, Rust core 6,033 lines with 63 Rust tests on
  Windows (64 on Unix hosts), Kotlin 47 files / 9393 lines with 206 tests in 27 classes
  (`CoreHistoryTest` 8 tests, `UpdateCacheTest` 7 tests, `UpdateVersionTest` 6 tests); libraries
  709,208 / 794,216 B; APK 12,562,573 B; stored data and formats unchanged.
* v1.49.6 (step 4g: update version compare, network-error text, cached APK hash via the core) is a
  migration release: `ima_core` 0.13.0, 56 JNI exports, Rust core 5,389 lines with 54 Rust tests on
  Windows (55 on Unix hosts), Kotlin 46 files / 9298 lines with 189 tests in 25 classes
  (`UpdateVersionTest` 4 tests); libraries 692,168 / 774,640 B; APK 12,545,861 B; stored data and
  formats unchanged.
* v1.49.5 (unreadable-stream helpers, no-readable-stream stop) is also an application release: the
  Rust core, its JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files /
  9270 lines with 185 tests in 24 classes (`PrototypeTextTest` 64 tests).
* v1.49.4 (fresh-run fallback past an unreadable token stream) is also an application release:
  the Rust core, its JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45
  files / 9218 lines with 183 tests in 24 classes (`PrototypeTextTest` 62 tests).
* v1.49.3 (dead null branches removed after the unreadable-stream check) is also an application
  release: the Rust core, its JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin
  is 45 files / 9173 lines with 182 tests in 24 classes (`PrototypeTextTest` 61 tests).
* v1.49.2 (unreadable stream error and stream-sidecar edge cases) is also an application release:
  the Rust core, its JNI surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45
  files / 9172 lines with 182 tests in 24 classes (`PrototypeTextTest` 61 tests).
* v1.49.1 (audit follow-up to v1.49.0) is also an application release: the Rust core, its JNI
  surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files / 9157 lines with
  181 tests in 24 classes (`PrototypeTextTest` 60 tests).
* v1.49.0 (Dashboard budget polish) is also an application release: the Rust core, its JNI
  surface (54 exports) and `ima_core` 0.12.0 are unchanged; Kotlin is 45 files / 9152 lines with
  181 tests in 24 classes (`PrototypeTextTest` 60 tests).
* The APK carries one new library (`libima_core.so`: 688,008 B arm64-v8a, 770,216 B x86_64 in v1.45.1 (686,544 / 770,400 B in v1.45.0, 679,736 / 761,568 B in v1.44.0, 678,952 / 760,640 B in v1.43.1, 678,664 / 759,896 B in v1.43.0, 651,384 / 729,880 B in v1.42.0, 645,056 / 722,944 B in v1.41.1, 645,056 / 722,928 B in v1.41.0, 649,848 / 726,320 B in v1.40.1, 649,176 / 725,616 B in v1.40.0), 54 JNI exports; dependencies `jni` 0.21, `sha2` 0.10.9 and `serde_json` 1.0.157 with the `arbitrary_precision` feature).
* Rollback of step 1: restore the previous `SystemChecks.kt` (pure Kotlin) and drop
  `CoreNative.kt`, `appcore/` and the two `libima_core.so` files; no data or engine interface
  depends on the Rust library. Each later step is similarly reversible because the Kotlin
  caller and the JNI function names stay the same. Step 2 rollback: restore the Kotlin
  `MessageDigest` loops in `Datasets.kt`, `CheckpointStore.kt` and `StreamIdentity.kt`; the Rust
  library can stay, because no data format or engine interface depends on the hash code.
  Step 3a rollback: restore the two Kotlin `JSONArray` loops in `Datasets.fetchTree` and
  `HfAuth.firstFile` (they are reproduced in `CoreHfTest`); the tree row JSON shape is
  unchanged; the Rust library can stay. Step 3b rollback: restore the Kotlin `search` row
  loop and the pure part of `fetchMeta` (both reproduced in `CoreMetaTest`); the tree row JSON,
  the metadata object keys and all data formats are unchanged; the Rust library can stay.
  Step 3c rollback: restore the Kotlin org.json code of `DatasetsResults.fromSearch` / `toJson`
  / `fromJson` and `DatasetSummary.toJson` / `fromJson` / `metaToJson` / `metaFromJson`
  (reproduced in `CoreSavedTest` and `tools/SavedBench.java`); the stored JSON shapes and prefs
  keys are unchanged, so the Rust library can stay. v1.39.1 only changes `results_from_search`
  to the composed `hfmeta::search_rows` path; rolling back step 3c also restores the v1.38.1
  Kotlin path. Step 3d rollback: restore the Kotlin org.json code of the five form objects
  (reproduced in `CoreFormsTest` and `tools/FormsBench.java`); stored JSON shapes and prefs
  keys are unchanged, so the Rust library can stay. `hf::parse_finite` and the
  `arbitrary_precision` feature can stay for the other modules (their behavior is unchanged).
  Step 4a rollback: restore `hfmeta::meta_json` / `nativeMetaJson` and the Kotlin
  `CoreNative.metaJson` + `metaFromText` `JSONObject` read of `fetchMeta` (the v1.40.1 code; the
  org.json oracle is still in `CoreMetaTest.oldMeta`); metadata keys, stored data and the
  manifest are unchanged, so the Rust library can stay.
  Step 4b rollback: restore the pure Kotlin `DownloadText` object (the v1.41.1 code, reproduced
  in `DownloadTextTest`) and drop the five `nativeDownload*` exports; the texts are UI text only
  and no data format, stored key or engine interface depends on them, so the Rust library can
  stay.
  Step 4c rollback: restore the pure Kotlin `ConfigSplitIndex` (the v1.42.1 code; the temporary
  Java parity probe follows the old rules) and drop the five `nativeConfigSplit*` exports; the
  manifest `config`/`split` keys, stored data and the engine interface are unchanged, so the Rust
  library can stay.
  Step 4d rollback: restore the pure Kotlin `restoreIndex` (the v1.43.1 code in `RestoreIndex.kt`)
  and drop the `nativeRestoreIndex` export; the file keys, stored prefs and the engine interface
  are unchanged, so the Rust library can stay.
  Step 4e rollback: restore `StreamIdentity.parse` / `toJson` with org.json (the v1.44.0 code:
  `JSONObject` text with the `optInt`/`optLong`/`optString` rules and the name/sha checks) and
  drop `nativeStreamIdentityParse` / `nativeStreamIdentityJson`; the sidecar format, stored
  data and the engine interface are unchanged, so the Rust library can stay.
  Step 4f rollback: move `opt_int` / `opt_long` / `opt_bool` back to `forms.rs` and `opt_string`
  back to `hf.rs`, and restore `to_json(name, bytes, sha256)`; the JNI surface and behavior do
  not change.
  Step 4g rollback: restore `Updates.isNewer` (the version compare), `NetError.text` (the message
  rule) and `Updates.sha256Hex` (MessageDigest over the cached APK) in Kotlin and drop the
  `nativeVersionNewer` / `nativeNetError` exports; the JNI surface returns to 54 exports; stored
  data, formats and the engine interface are unchanged.
  Step 4g follow-up (v1.49.7) rollback: revert the commit (rule-only change; no JNI or format change).
  Step 4h (v1.49.8) rollback: revert the commit; `prototype_history.json` written by v1.49.8 is read by
  v1.49.7 with the same values; stored formats and the engine interface are unchanged.
  Step 4h follow-up (v1.49.9) rollback: revert the commit (Kotlin-only rule change; no JNI, format or
  engine change; the rebuilt libraries differ only in recorded panic-site line numbers in
  `jsonfields.rs`).
  Step 4i (v1.49.10) rollback: revert the commit; the JNI surface returns to 59 exports (`ima_core`
  0.15.0) and the Kotlin rules of `PrototypeFormat` are back; stored formats, stored JSON and the
  engine interface are unchanged.
  Step 4i follow-up (v1.49.11) rollback: revert the commit; the JNI surface returns to 66 exports
  (`ima_core` 0.16.0, `nativeEvalReference` with the bit text); stored formats, stored JSON and
  the engine interface are unchanged.
  Step 4j (v1.49.12) rollback: revert the commit; the JNI surface returns to 67 exports
  (`ima_core` 0.17.0) and the Kotlin rules of `PrototypeFormat` are back; stored formats, stored
  JSON and the engine interface are unchanged.
  Step 4k (v1.49.13) rollback: revert the commit; the JNI surface returns to 84 exports
  (`ima_core` 0.18.0) and the Kotlin stream rules and texts of `PrototypeFormat` are back; stored
  formats, stored JSON and the engine interface are unchanged.
  Step 4l (v1.49.14) rollback: revert the commit; the JNI surface returns to 96 exports
  (`ima_core` 0.19.0) and the eight report text helpers return to Kotlin in `PrototypeReport`;
  stored formats, stored JSON and the engine interface are unchanged.
  v1.49.15 (tokenizer JNI) rollback: revert the commit; `TokNative` returns to 11 exports
  (`libima_tokenizer.so` 548,896 / 605,584 B) and the Training-tab tokenization has no cancel;
  stored formats and the engine interface are unchanged.
  v1.49.16 (tokenize job line) rollback: revert the commit; nothing native changed; the job text
  returns to the Run control card's state line and `Native.kt` regains the two unused bindings.
  v1.49.17 (tokenize job cleanup) rollback: revert the commit; nothing native changed;
  `TokenizeJob` returns into `Tokenizer.kt`, the failure line loses the file name and the counts
  say `tokens` again.
  v1.49.18 (fmt_bytes boundary, TokenizeJob snapshot) rollback: revert the commit; no JNI
  signature changed, so the old `libima_core.so` (0.20.0) still loads and the old and new core
  libraries are interchangeable for the app; byte sizes just below 1 MiB / 1 GiB read
  `1024.0 KB` / `1024.0 MB` again and `TokenizeJob` returns to six separate `@Volatile` fields
  without `doneNote()`.
  v1.49.19 (dead helpers, named switch constants, one job snapshot) rollback: revert the commit; no
  JNI signature changed, so the old `libima_core.so` (0.21.0) still loads and the old and new core
  libraries are interchangeable for the app; `fmtNum` and the three `PrototypeStore` path helpers
  return, `statusLine()` takes no argument again and the Training tab reads the `active` /
  `cancelRequested` getters again.
  v1.49.20 (tokenize job running line, disabled Tokenize button) rollback: revert the commit; no
  JNI signature, data or library change; `TokenizeJob.begin` takes no `total` parameter again and
  `State` has no `total` field, the running line drops the `/ <size>` part and the button stays
  enabled (the toast guard remains).
  v1.49.21 (one TokenizeJob.isRunning rule) rollback: revert the commit; `isRunning` is removed
  again, `active`, `progress` and `requestCancel` compare `state.phase` directly, `refresh()`
  uses `job.phase == TokenizeJob.Phase.RUNNING` for the Cancel button and
  `job.phase != TokenizeJob.Phase.RUNNING` for the Tokenize button, and the raw picker's source
  size is the `if`/`else` expression. Behaviour is the same in both directions.

## Build and test commands (steps 1–4l)

```bash
# host unit tests + benchmarks of the Rust core (in appcore/)
cargo test --release --locked
cargo run --release --example bench        # System checks rows + 64 MiB SHA-256 + verify_manifest
# IMA_TREE_BENCH=<tree.json>[;<tree.json>] adds the HF tree parse bench
# IMA_META_BENCH="search|<search.json>;meta|<id>|<meta.json>|<splits.json>;..." adds the step 3b bench
# IMA_SAVED_BENCH=<search.json> adds the step 3c saved-results bench
# IMA_FORMS_BENCH=1 adds the step 3d saved-forms bench

# Java baseline of the replaced tree JSON parse (saved tree API pages; see tools/TreeBench.java)
JSON=$(ls ~/.gradle/caches/modules-2/files-2.1/org.json/json/20240303/*/json-20240303.jar)
"$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/TreeBench.java
"$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" TreeBench <tree.json> [...]

# Java baseline of the replaced search/second metadata parse (saved API responses; tools/MetaBench.java)
"$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/MetaBench.java
"$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" MetaBench "search|<search.json>;meta|<id>|<meta.json>|<splits.json>;..."

# Java baseline of the replaced saved Datasets JSON code (saved search response; tools/SavedBench.java)
"$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/SavedBench.java
"$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" SavedBench <search.json>

# Java baseline of the replaced screen-form JSON code (tools/FormsBench.java)
"$JAVA_HOME/bin/javac" -cp "$JSON" -d /tmp/imatest/bench tools/FormsBench.java
"$JAVA_HOME/bin/java" -cp "/tmp/imatest/bench;$JSON" FormsBench

# Java baseline (same 64 MiB file as the Rust benchmark, <temp>/ima-bench-64m.bin)
"$JAVA_HOME/bin/javac" -d /tmp/imatest/bench tools/HashBench.java
"$JAVA_HOME/bin/java" -cp /tmp/imatest/bench HashBench 64 3

# Android libraries (per ABI, NDK 28.2.13676358)
NDK=<ndk>/toolchains/llvm/prebuilt/windows-x86_64/bin
# aarch64 enables sha2's SHA-2 extension backend, so sha2-asm needs the NDK clang and llvm-ar
CC_aarch64_linux_android=$NDK/aarch64-linux-android29-clang.cmd \
AR_aarch64_linux_android=$NDK/llvm-ar.exe \
CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=$NDK/aarch64-linux-android29-clang.cmd \
  cargo build --release --locked --lib --target aarch64-linux-android
CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER=$NDK/x86_64-linux-android29-clang.cmd \
  cargo build --release --locked --lib --target x86_64-linux-android
$NDK/llvm-strip --strip-unneeded \
  target/aarch64-linux-android/release/libima_core.so target/x86_64-linux-android/release/libima_core.so
cp target/aarch64-linux-android/release/libima_core.so ../app/src/main/jniLibs/arm64-v8a/
cp target/x86_64-linux-android/release/libima_core.so ../app/src/main/jniLibs/x86_64/

# APK + host JVM tests (the test task runs the host Rust core build first)
./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest

# JNI benchmark: commands in tools/CoreBench.java header (needs the debug Kotlin classes
# app/build/intermediates/built_in_kotlinc/debug/compileDebugKotlin/classes and kotlin-stdlib)
```
