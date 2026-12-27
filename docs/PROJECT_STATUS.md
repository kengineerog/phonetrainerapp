# IMA Trainer — Project Status

Updated: 2026-12-27 (v1.47.2).

## Build status

| Item | State |
|---|---|
| Source | `main` on `github.com/kengineerog/phonetrainerapp` |
| Current version | 1.47.2 (versionCode 84) |
| Release build | `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL (Gradle 9.6, AGP 9.5, JDK 17); 177 host JVM tests in 24 classes (12 ExperimentReportTest + 56 PrototypeTextTest + 12 ConfigSplitIndexTest + 10 PrototypeStoreTest + 8 CoreFormsTest + 7 RestoreIndexTest + 7 StreamIdentityTest + 6 SystemChecksTest + 5 CoreMetaTest + 5 DatasetsFormTest + 5 ExperimentDefsTest + 5 TrainingExtrasTest + 5 TrainingFormTest + 4 DownloadTextTest + 4 ExperimentFormTest + 4 HfAuthTest + 3 CoreHashTest + 3 CoreHfTest + 3 CoreSavedTest + 3 DatasetsResultsTest + 3 DatasetSummaryTest + 3 VocabularyFormTest + 2 CpuSamplerTest + 2 NetErrorTest), 0 failed in build 530 (BUILD SUCCESSFUL in 3m 15s, 0 warnings; `testDebugUnitTest` builds the host Rust core first via `buildCoreHost` with `cargo build --release --locked --lib`, so `SystemChecksTest`, `CoreHashTest`, `CoreHfTest`, `CoreMetaTest`, `DownloadTextTest`, `CoreSavedTest`, `CoreFormsTest` and `StreamIdentityTest` run the Rust code through JNI), 0 failed; `cargo test --release --offline --locked` in `appcore/`: 50 passed on Windows (51 on Unix hosts); v1.42.0 (Rust migration step 4b): the Datasets download status lines (`DownloadText`) are built in the core (`appcore/src/download.rs`: `IDLE`, `BUSY`, `begin`, `progress` with `fmt_bytes`, `failed`, `finished`; 2 Rust tests), 5 new JNI exports (`nativeDownloadBegin`, `nativeDownloadProgress`, `nativeDownloadFailed`, `nativeDownloadFinished`, `nativeDownloadFixed` `String[2]`; 46 exports total), `CoreNative` fail-safe wrappers `downloadBegin` / `downloadProgress` / `downloadFailed` / `downloadFinished` / `downloadFixed`, `DownloadText` thin wrapper (`IDLE`/`BUSY` from the core), `DownloadTextTest` 3 tests (unit boundaries vs `fmtBytes`, Unicode/newline pass-through, flat fixed list), 37 Rust tests on Windows (38 on Unix), 155 JVM tests in 23 classes, `ima_core` 0.8.0, libraries 651,384 / 729,880 B (46 exports each), APK 12,480,461 B `ef2af695…08b6951e`, versionCode 73, build 519 (4m 43s, 0 warnings); emulator: install over v1.41.1 data, `ima_core 0.8.0 (Rust)`, restored Datasets card, selected `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`) and tapped `Download selected`: transfer status `Download finished: 1/1 files verified → microSD (SDCARD).` (built by `DownloadText.finished` in the core), manifest `5 verified files · 2.9 MB · 0 duplicates` (the progress line was too fast to capture), 0 crash lines; updater before `latest release: v1.41.1` (20:11:49), after publish attempt 0 (20:14:50) still v1.41.1 (lag), attempt 1 (20:15:19) `latest release: v1.42.0`; v1.47.2 (stream-choice and helper polish): `PrototypeFormat.minStreamTokens` computes in Long (`Int.MIN_VALUE` → 2, `Int.MAX_VALUE` → 34,359,738,338) and its orphaned old doc comment is removed; `AutoPrototype.findTokenStream` sorts with an explicit tie key (newest `lastModified` first, then microSD) instead of relying on sort stability; README walkthrough step (1) names the budget-aware stream rule; `PrototypeTextTest` 56 tests (2 new asserts), 177 JVM tests in 24 classes, build 530 (3m 15s, 0 warnings), no Rust/JNI/engine change (`ima_core` 0.12.0), APK 12,535,385 B `284dbeace85ad69cee3c3ac099f8e30d9e11d9975b6790489d893677a939e779`, versionCode 84; emulator: install Success over v1.47.1 data, versionCode 84 / 1.47.2; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made the new newest stream `[microSD] probe_short.txt_56952.tokens` (324 B, ~81 tokens); Dashboard Custom 16 (field `16`, info `Custom: 16 chunks × 16 tokens (256 tokens)`, no rate note) → READY in 127 s using `input.txt_32010.tokens` (480,812 tokens, microSD; the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 · 2.62 tok/s · 6324 ms/chunk · loss masked to 11,262 of 256,000 ids` (no rate note, ×1.0), EMA 14.693, next 9.364, MTP 6.749, top-1 1.6%, unseen NLL 8.602, checkpoint `proto_1227_023218`, 7/7 checks ✓, `vs previous run (16 chunks)` line, history `#1  12-27 02:34 · 16 chunks · fresh weights` once, report 6,068-char body / 103 lines (`app: 1.47.2 (versionCode 84)`, `budget: 16 chunks`, no rate line), spinner set back to Quick, 0 crash lines; updater before `latest release: v1.47.1` (stored 02:37:18, Check now 02:37:18), after attempt 1 (02:39:51) `latest release: v1.47.2`; v1.47.1 (stream choice + audit fixes): `PrototypeFormat.minStreamTokens(chunks, chunkTokens)` = (chunks − 1) × chunkTokens + 2 and `pickStream(tokens, need)` choose the newest internal or microSD `.tokens` stream that can fill the budget (`AutoPrototype.findTokenStream(ctx, needTokens)`; a newer too-short stream is skipped, none fitting → newest stream and the short-stream refusal); `shortStreamError` shares the need; v1.47.0 docs corrected (history count since v1.15.0, preset names for counts 32/128/512, README row, repeated crash-line text, `×1.0` note typo); `PrototypeTextTest` 56 tests, 177 JVM tests in 24 classes, build 529 (3m 23s, 0 warnings), no Rust/JNI/engine change (`ima_core` 0.12.0), APK 12,534,665 B `1e1a395ebecf5e64a9a945286948b8486fe44e4eccfd43ab913a9cfa28942e2c`, versionCode 83; emulator: install Success over v1.47.0 data, versionCode 83 / 1.47.1; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made the new newest stream `[microSD] probe_short.txt_87556.tokens` (324 B, ~81 tokens); Dashboard Custom 16 (field `1` → `16`, info `Custom: 16 chunks × 16 tokens (256 tokens)`, no rate note) → READY in 93 s using `input.txt_32010.tokens` (480,812 tokens, microSD; the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 · 3.48 tok/s · 4684 ms/chunk · loss masked to 11,262 of 256,000 ids` (no rate note, ×1.0), EMA 14.693, next 9.364, MTP 6.749, top-1 1.6%, unseen NLL 8.602, checkpoint `proto_1227_020929`, 7/7 checks ✓, `vs previous run (136 chunks)` line, history `#1  12-27 02:10 · 16 chunks · fresh weights` once, report 6,049-char body / 103 lines (`app: 1.47.1 (versionCode 83)`, `budget: 16 chunks`, no rate line), spinner set back to Quick, 0 crash lines; updater before `latest release: v1.47.0` (stored 02:14:11, Check now 02:14:11), after attempt 0 (02:17:23) `latest release: v1.47.1`; v1.47.0 (custom Automatic prototype budget): the Dashboard budget spinner has a fourth entry, Custom, with a number field (1..4,096 chunks of 16 tokens = 16..65,536 tokens, default 1,024; all valid numbers saved at once, clamped 1..4,096 and written back on Start); an info line shows `Custom: N chunks × 16 tokens (X tokens)` plus the rate note (` · learning rate ×0.5` from 128 chunks up); `startAuto` and `startMore` use the same `autoLearnScale` rule; custom counts other than 32, 128 and 512 show as `N chunks` in history, detail, report and vs-previous; `formatHistory` no longer prints `N chunks N chunks` for budgets without a preset name; `PrototypeTextTest` 55 tests, 176 JVM tests in 24 classes, build 528 (2m 42s, 0 warnings), no Rust/JNI/engine change (`ima_core` 0.12.0), APK 12,532,897 B `4fddccd9cc3938a9ba2bb80736611a129f7285d06fad68076ebab5c05a09bcb3`, versionCode 82; emulator: install over v1.46.1 data, Dashboard starts with Quick and no Custom row; dropdown lists Quick/Standard/Long/`Custom budget (set chunks below)`; Custom showed field `1024` and `Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5`; typed 128 → `… (2,048 tokens) · learning rate ×0.5`, 0 → field 0 and line `Custom: 1 chunks × 16 tokens (16 tokens)`, 5000 → field 5000 and line `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, 24 → `Custom: 24 chunks × 16 tokens (384 tokens)` (no note); Settings → Dashboard kept Custom, field `24` and line; Quick hid the row, Custom showed it again; Custom 136: first Start refused on the 86-token probe stream (`The token stream ima_probe.txt_57363.tokens has only 86 tokens left from token 0; the 136-chunk budget needs at least 2,162 tokens. …`), then Training `Tokenize raw file…` → `[microSD] input.txt_32010.tokens` (1.8 MB, ~480,812 tokens) and Start → READY in 805 s: `budget: 136 chunks`, `start: fresh weights (same deterministic start every run)`, `training: 136 chunks · 2,117 tokens of max 2,176 (chunks stop at EOS) · 2.73 tok/s · 5714 ms/chunk · loss masked to 11,262 of 256,000 ids · learning rate ×0.5`, `loss: EMA 15.009 · next-token 8.901 · MTP 6.704`, top-1 6.0%, `unseen: NLL 8.826 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_004128`, 7/7 checks ✓ (`training: 136 / 136 chunks`), history `#1  12-27 00:54 · 136 chunks · fresh weights / 2,117 tokens · EMA 15.009 · next 8.901 · top-1 6.0% · eval 8.826 / 2.73 tok/s · proto_1227_004128 · loss masked to 11,262 ids`; report dialog `Automatic prototype report` 5,750-char body, 102 lines (`app: 1.47.0 (versionCode 82) · package com.iqmax.ima`, `budget: 136 chunks`, training line with ` · learning rate ×0.5`); spinner set back to Quick; 0 crash lines; updater before `latest release: v1.46.1` (01:02:45, stored and Check now), after attempt 1 (01:05:45) `latest release: v1.47.0`; v1.46.1 (experiment report audit fixes): each finished arm prints its saved `config` JSON as `   config: <json>`; run counts and the 12-run cap count only JSON object entries; `ExperimentReport.REPORT_MAX` also sizes the card list; new `ReportEnv.kt` holds the `app:`/`device:` header values for both reports (prototype report text unchanged); `ExperimentReportTest` 12 tests, 175 JVM tests in 24 classes, build 527 (5m 5s, 0 warnings), no Rust/JNI/engine change (`ima_core` 0.12.0), APK 12,529,805 B `ea7c654de6e6509c07a5782653a854f39629d52a94c13f2d0c39844a641c3253`, versionCode 81; emulator: install over v1.46.0 data, Experiments `Report (view, copy, share)` opened the `Experiment report` dialog (8,661-character body, 62 lines: `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, 12 arm lines and 12 `   config:` lines), `COPY` dismissed it; Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body, 103 lines, `app: 1.46.1 (versionCode 81)`), 0 crash lines; updater before `latest release: v1.46.0` (00:05:42 (stored), 00:10:04 (Check now)), after attempt 1 (00:12:43) `latest release: v1.46.1`; docs: `experiments/results.json` path fixed, Share sentence fixed; v1.46.0 (experiment report): the Experiments tab Recorded results card has a `Report (view, copy, share)` button; new `ExperimentReport.kt` (118 lines: `report`, `header`, `body`, `runBlock`, shared `armSummary`; newest 12 runs, `newest 12 of N runs` when older exist), shared `MainActivity.textReportDialog` in `Ui.kt` (Copy / Share / Close, also used by the prototype report), `ExperimentReportTest` 9 tests, 172 JVM tests in 24 classes, build 526 (3m 49s, 0 warnings), no Rust/JNI/engine change (`ima_core` 0.12.0, libraries 688,008 / 770,216 B, 54 exports), APK 12,529,885 B `da6447a51d7d860642429bd2e92f2f6ed1ce642e4a204518666c3facc61561fc`, versionCode 80; emulator: install over v1.45.1 data, Experiments `Report (view, copy, share)` opened the report dialog (5,486-character body: `app: 1.46.0 (versionCode 80) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, #12 and three #13 runs, 12 arm lines; buttons `SHARE` / `CLOSE` / `COPY`), `COPY` dismissed it, Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body), 0 crash lines; updater before `latest release: v1.45.1` (23:36:52 (stored), 23:43:26 (Check now)), after attempt 1 (23:46:39) `latest release: v1.46.0`; v1.45.1 (Rust core cleanup, step 4f): the shared org.json 20240303 field readers moved to `appcore/src/jsonfields.rs` (245 lines: `opt_int`, `opt_long`, `opt_bool`, `opt_string`; const-generic `decimal_low::<BITS>`; 2 tests) with no behavior change, `forms.rs` 1,068 and `hf.rs` 331 lines, `streamidentity.rs` 248 lines (`to_json(&Identity)`, private constants, 4 tests incl. duplicate-key last-wins), JNI surface unchanged (54), 50 Rust tests on Windows (51 on Unix), 163 JVM tests in 23 classes, `ima_core` 0.12.0, libraries 688,008 / 770,216 B, APK 12,525,469 B `d2b1bd2800549e22a21114402c6c185819e30a292e146a8233a10f9e1ebaa264`, versionCode 79, build 525 (5m 7s, 0 warnings); emulator: install over v1.45.0 data, `ima_core 0.12.0 (Rust)` (subtitle `ima_core 0.12.0 (Rust)`, Checkpoints cards still show the stream identity from the core (`stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` on two cards, `stream: not recorded` on three), 0 crash lines); updater before `latest release: v1.45.0` (23:10:08, 23:12:31), after attempt 1 (23:14:55) `latest release: v1.45.1`; prefs glue (`PrefsJson`, `PrototypePrefs`) stays Kotlin; benches not re-run; v1.45.0 (Rust migration step 4e): the token-stream sidecar `stream.json` (`StreamIdentity`) is parsed and written in the core (`appcore/src/streamidentity.rs`: version 1, name 1–200 UTF-16 units, bytes ≥ 0, tokens = bytes / 4, sha256 64 lowercase hex; org.json 20240303 field rules, shared `opt_long` in `forms.rs`; 3 Rust tests), 2 new JNI exports `nativeStreamIdentityParse`, `nativeStreamIdentityJson` (54 exports total), `CoreNative` fail-safe wrappers, `StreamIdentity.kt` thin wrapper (`parse`/`toJson`; allocation-free, `org.json` gone from the file), `StreamIdentityTest` 7 tests (the 6 v1.19.0 tests unchanged + `oddFieldTypesFollowTheCoreRules`), 47 Rust tests on Windows (48 on Unix), 163 JVM tests in 23 classes, `ima_core` 0.11.0, libraries 686,544 / 770,400 B (54 exports each), APK 12,523,361 B `9f1c49e5d4923a00b17406ec03f0f36210a8e2e5185201318243ab7a36f01fc8`, versionCode 78, build 524 (3m 28s, 0 warnings); host-JNI parity probe (temporary Java file, org.json 20240303) 60,048 parse checks + 2,000 `toJson` checks, 0 differences; emulator: install over v1.44.0 data, `ima_core 0.11.0 (Rust)`, Checkpoints cards show the stream identity (two cards `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` read from `stream.json` by the core, two `stream: not recorded`), 0 crash lines; updater before `latest release: v1.44.0` (22:39:52, 22:42:09, 22:42:37, 22:43:06, 22:43:35), after attempt 1 (22:46:14) `latest release: v1.45.0`; benches not re-run; v1.44.0 (Rust migration step 4d): the spinner index restore (`RestoreIndex`) is built in the core (`appcore/src/restoreindex.rs`: stored key match in list order, else previous position clamped, empty list 0; 3 Rust tests), 1 new JNI export `nativeRestoreIndex` (52 exports total; a null `prevKey` skips the key search), `CoreNative` fail-safe wrapper `restoreIndex`, `RestoreIndex.kt` thin wrapper (maps the items to their keys), `RestoreIndexTest` 7 tests (the 4 v1.29.1 tests unchanged + duplicate/empty keys, extreme positions, exact Unicode/case/digit keys), 44 Rust tests on Windows (45 on Unix), 162 JVM tests in 23 classes, `ima_core` 0.10.0, libraries 679,736 / 761,568 B (52 exports each), APK 12,520,089 B `6d911c7e0bbc50d023b57c3ef4b76468688478a97cb8c691caaa2a0bf558974f`, versionCode 77, build 523 (3m 32s, 0 warnings); host-JNI parity probe (temporary Java file) 300,016 checks, 0 differences; emulator: install over v1.43.1 data, `ima_core 0.10.0 (Rust)`, restored Datasets card intact, file row and manifest config/split tags from the core (install Success; versionCode 77 / 1.44.0; subtitle `ima_core 0.10.0 (Rust)`; restored card intact; download finished; token picker kept after `Rescan files`; 0 crash lines); updater before `latest release: v1.43.1` (22:02:32, 22:03:03, 22:03:31, 22:04:02), after attempt 1 (22:06:28) `latest release: v1.44.0`; benches not re-run; v1.43.1 (audit fixes for step 4c): `configsplit.rs` matches glob tokens with a dynamic-programming matcher (no recursion/backtracking), the unused `Index` type is removed (`resolve` is the single entry point), the split prefix check no longer allocates per candidate, a literal non-BMP character in a glob matches as one character (the one deliberate difference from the old Kotlin `Regex.escape` per UTF-16 half; Rust test `non_bmp_literals_and_many_stars`; parity probe 219,929 checks, 0 differences + 4 of 7 non-BMP cases differ as documented), 4 Rust tests in `configsplit.rs` (41 Rust tests on Windows, 42 on Unix), `ima_core` 0.9.1, libraries 678,952 / 760,640 B (51 exports each), APK 12,519,197 B `70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`, versionCode 76, build 522 (3m 9s, 0 warnings, 159 JVM tests); `CoreNative.kt` KDoc example 0.9.1; ARCHITECTURE "pure Kotlin" notes fixed; emulator: install over v1.43.0 data, `ima_core 0.9.1 (Rust)`, restored Datasets card intact, download and manifest labels from the core (install Success; versionCode 76 / 1.43.1; subtitle `ima_core 0.9.1 (Rust)`; restored card intact; download finished; 0 crash lines); updater before `latest release: v1.43.0` (21:38:10, 21:38:38, 21:39:07, 21:39:36), after attempt 1 (21:42:05) `latest release: v1.43.1`; benches not re-run; v1.43.0 (Rust migration step 4c): the dataset config/split resolution (`ConfigSplit`) is built in the core (`appcore/src/configsplit.rs`: card globs `*` / `**` / `?` as tokens, tie to the earlier pattern, split from the data-file name or folder, config folder or single config, `is_data_name`, `label`, `tag`, normalized lists as flat fields; 3 Rust tests), 5 new JNI exports (`nativeConfigSplitFixed`, `nativeConfigSplitResolve`, `nativeConfigSplitLabel`, `nativeConfigSplitTag`, `nativeConfigSplitIsDataName`; 51 exports total), `CoreNative` fail-safe wrappers `configSplitFixed` / `configSplitResolve` / `configSplitLabel` / `configSplitTag` / `configSplitIsDataName`, `ConfigSplitIndex` thin wrapper (`parseConfigSplitFixed`), `ConfigSplitIndexTest` 12 tests (the 9 v1.11.0 tests unchanged + normalized lists/field parsing, tie/glob edges, data-name edges), 40 Rust tests on Windows (41 on Unix), 159 JVM tests in 23 classes, `ima_core` 0.9.0, libraries 678,664 / 759,896 B (51 exports each), APK 12,518,265 B `4a2218ff…9dc541a`, versionCode 75, build 521 (4m 24s, 0 warnings); host-JNI parity probe (temporary Java file) 219,926 checks, 0 differences; emulator: install over v1.42.1 data, `ima_core 0.9.0 (Rust)`, restored Datasets inspection card intact, file row and manifest config/split tags from the core (install Success; versionCode 75 / 1.43.0; subtitle `ima_core 0.9.0 (Rust)`; restored card intact; download finished; 0 crash lines); updater before `latest release: v1.42.1` (20:45:35), after attempt 0 (21:10:28) `latest release: v1.43.0`; benches not re-run; v1.42.1 (audit fixes for step 4b): `Ui.fmtBytes` now uses `Locale.US` (the same `.` decimal separator as the core `fmt_bytes` on decimal-comma locales; before, `String.format` without a locale printed `,`), `DownloadTextTest.byteSizesIgnoreTheDefaultLocale` under `Locale.GERMANY` (`fmtBytes` and `DownloadText.progress` through the core; `DownloadTextTest` 4 tests, 156 JVM tests in 23 classes), doc artifacts fixed (README layout with `src/forms.rs`, `src/download.rs`, `tools/FormsBench.java`; roadmap "Next" lines; `CoreNative` KDoc `ima_core 0.8.0`; `DownloadText` KDoc; duplicated words), no Rust change (`ima_core` 0.8.0, 46 exports), build 520 (3m 35s, 0 warnings, 156 tests), APK 12,480,481 B `ab7b4875…50514842d`, versionCode 74; emulator: install over v1.42.0 data, `ima_core 0.8.0 (Rust)`, restored Datasets inspection card intact, download of `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB) showed `Download finished: 1/1 files verified → microSD (SDCARD).` from the core, manifest `5 verified files · 2.9 MB · 0 duplicates` (progress line not captured), 0 crash lines; updater before `latest release: v1.42.0`, after attempt 0 (20:40:21) still v1.42.0 (publish lag), attempt 1 (20:40:49) `latest release: v1.42.1`; benches not re-run (no new benchmark); benches not re-run (no new benchmark: text formatting far below one progress tick); v1.41.1 (audit fixes for step 4a): `Datasets.metaFromFields` fail-safe paths covered by `CoreMetaTest.metaFromFieldsIsFailSafeOnShortAndOddLists` (0..5 fields -> parse error; absent, negative or non-numeric counts -> 0; huge counts capped to the list size and bounded; truncated triples and extra tail fields never throw), exact KDoc (`CoreMetaTest` 5 tests, 154 JVM tests in 23 classes), `hfmeta::meta_fields` preallocates `9 + ...` (same output, `ima_core` 0.7.1, libraries 645,056 / 722,944 B, 41 exports each), APK 12,473,897 B `14405f8f…d3a2fa02`, build 518 (4m 59s, 0 warnings); emulator: install over v1.41.0 data, `ima_core 0.7.1 (Rust)`, restored `Salesforce/wikitext` typed metadata card, 0 crash lines; README install/Releases record, CHANGELOG dates, bench run counts/wording, 85-byte splits note and ARCHITECTURE JNI timeline corrected; benches not re-run; v1.41.0 (Rust migration step 4a): dataset metadata read in the core as a typed `Datasets.Meta`: `hfmeta::meta` -> `Option<Meta>` (`ConfigFile`, `Meta` structs) replaces `meta_json` text, `meta_fields` flat JNI form, `nativeMetaFields` replaces `nativeMetaJson` (41 exports), `CoreNative.metaFields` fail-safe, `Datasets.metaFromFields` (fewer than 6 fields -> parse error, counts capped), `configSplitIndex(Meta)`, `DatasetSummary.metaOf(id, Meta)`, `DatasetsScreen` and `Auto.downloadDefault` use the typed fields, metadata `JSONObject(text)` read removed; `CoreMetaTest` 4 tests incl. flat JNI layout pin, `DatasetSummaryTest` uses `Datasets.Meta`, Rust `hfmeta.rs` tests on `Meta`/`meta_fields`; 35 Rust tests on Windows (36 on Unix), 153 JVM tests in 23 classes, `ima_core` 0.7.0, libraries 645,056 / 722,928 B (41 exports), APK 12,473,901 B `1d324407…27d0a2`, build 517 (4m 34s, 0 warnings); bench one session mean/best wikitext Java org.json 1.024/0.931 ms -> pure Rust `meta`+`meta_fields` 0.13/0.11 ms -> JNI `metaFields` 0.21/0.19 ms (52 fields), github-code 4.833/3.973 -> 1.25/0.99 -> 1.17/0.68 ms, field digests equal to v1.38.0 in all three paths; emulator: install over v1.40.1 data, `ima_core 0.7.0 (Rust)`, `Salesforce/wikitext` inspect shows the typed metadata card (4 configs, 3 splits), file rows with config/split tags, saved inspection restored, updater before `latest release: v1.40.1` (19:15:46), after attempt 0 `latest release: v1.41.0` (19:22:35), 0 crash lines; v1.40.1 (audit fixes for step 3d): the numeric-string `optInt` rule of org.json 20240303 is exact (`"04"`, `"00"`, `"-04"` stay strings; `"5."` → 5, `"4.e1"` → 40, `"04.5"` → 4; a decimal scale beyond an `i32` retries `Double`: `"1e-3000000000"` → 0, `"1e3000000000"` → fallback, `"0e3000000000"` → 0, `"1e2147483648"` → 0), 35 new pinned string asserts in `forms.rs`, 32 new `CoreFormsTest` corpus bodies, the oracle inlines the v1.39.1 clamp bodies, a new test pins every Kotlin choice list and default through the core (`CoreFormsTest` 8 tests, 152 JVM tests in 23 classes), docs wording corrected; `ima_core` 0.6.1, libraries 649,848 / 726,320 B (41 exports), APK 12,469,809 B `04fa17d1…255dab7`, build 516 (1m 27s, 0 warnings); emulator: install over v1.40.0 data, `ima_core 0.6.1 (Rust)`, stored forms load, Training max chunks 4 → 6 survives tab switch and relaunch (restored 4), updater before `latest release: v1.40.0` (18:49:10), after attempt 0 lagged (18:51:17), attempt 1 `latest release: v1.40.1` (18:51:44), 0 crash lines; benches not re-run (JSON-number path unchanged); v1.40.0 (Rust migration step 3d): the saved JSON of the five screen forms is in the Rust core (`appcore/src/forms.rs`): `DatasetsForm`, `TrainingForm` (stored form and engine `configJson`), `TrainingExtras`, `VocabularyForm` and `ExperimentForm` clamps, defaults, `fromJson`, `toJson` and `configJson` with the org.json 20240303 field rules (`optInt` = `BigDecimal.intValue()`: `1e30` → 1073741824, `1e32` → 0, `5000000000` → 705032704, numeric strings strict; `optBoolean` strings `"true"`/`"false"` ignoring case); `serde_json` `arbitrary_precision` keeps exact number text and `hf::parse_finite` keeps the old finite-number rule of hf/hfmeta/prefs; 11 new JNI functions (41 in total); `PrefsJson.str` removed; deliberate differences: strict JSON, duplicate keys keep the last value (org.json throws); `forms.rs` 8 tests (35 Rust tests on Windows, 36 on Unix), `CoreFormsTest` 7 tests (v1.39.1 org.json oracle), 151 JVM tests in 23 classes, `ima_core` 0.6.0, libraries 649,176 / 725,616 B (41 exports), APK 12,468,985 B `5b3eca7c…daa1a0`, build 515 (0 warnings; test run 10m 32s); bench one session mean/best Java org.json 1.649/0.901 ms → pure Rust 0.067/0.058 ms → JNI 0.582/0.282 ms, digest `159e8f75…7b509c` equal; emulator: `ima_core 0.6.0 (Rust)`, stored forms load, saved form JSON survives tab switch and relaunch (Training max chunks 4 → 7, n-gram switch off, Vocabulary spinner 64 MB, Experiments chunks 3, Datasets query wikitext), updater before `latest release: v1.39.1`, after attempt 1 `latest release: v1.40.0` (attempt 0 lagged), 0 crash lines; v1.39.1 (audit fixes for step 3c): `prefs::results_from_search` now maps `hfmeta::search_rows` (one parser for display and saved rows; restores the v1.38.1 saved output for numeric ids, numeric-string counts and a non-object element), each count clamped through a double to 0..1,000,000,000 as the old `intOf` on the `Long`; `prefs.rs` 4 tests (U+FFFD surrogate cut, stored `rows` non-array, `savedAt` above `i64`); `CoreSavedTest` oracle = the v1.38.1 composed path; `SavedBench` prints UTF-8 bytes; `ima_core` 0.5.1, libraries 563,224 / 629,720 B, APK 12,391,577 B `7d76562b…`, build 514 (3m 44s), 0 warnings, 144 tests, 27 Rust tests; emulator: `ima_core 0.5.1 (Rust)`, updater before (latest release v1.39.0), `fineweb` rows, saved caption after a tab switch, wikitext metadata, 0 crash lines; v1.39.0 (Rust migration step 3c): saved Datasets JSON in the Rust core (`appcore/src/prefs.rs`, `serde_json` 1.0.157): `DatasetsResults.fromSearch(query, body, savedAt)` maps the raw search body (rows need a JSON string id, counts JSON numbers clamped 0..1,000,000,000, dedupe, 20 rows), `DatasetsResults.toJson` / `fromJson` and `DatasetSummary.toJson` / `fromJson` / `metaToJson` / `metaFromJson` call the core (7 new JNI functions, 30 in total; query/id 200, gated 20, sha 64, files/bytes/savedAt ≥ 0); baseline first `tools/SavedBench.java` (org.json 20240303) on the saved `fineweb` response (50,198 B, 20 rows), host one session mean/best: Java 2.325/1.793 ms → pure Rust 0.395/0.352 ms → JNI 0.731/0.665 ms, digest `66eacf65…` equal in all three; `ima_core` 0.5.0, libraries 565,816 / 633,416 B, APK 12,394,653 B `a30c9e04…`, build 513 (54s), 0 warnings, 144 tests, 26 Rust tests; emulator: `ima_core 0.5.0 (Rust)`, v1.38.1 summary JSON read by the Rust core, `fineweb` rows, saved caption after a tab switch, wikitext metadata, 0 crash lines; v1.38.1 (audit fixes for step 3b): `Datasets.fetchMeta` parses the metadata body in the core (`metaJson(id, body, "")`) before the splits request, so every invalid body gives `parse error` without a splits request (v1.38.0 checked only the first character) and a failed splits request reuses the pre-built text; numeric count rules of `json_long` / `json_int` documented in `hf.rs` and pinned by a new Rust test (no Rust code change, libraries unchanged); `ima_core` 0.4.0, libraries 534,408 / 594,512 B, APK 12,366,773 B `808d6f75…`, build 512 (3m 50s), 0 warnings, 141 tests, 23 Rust tests; emulator: `ima_core 0.4.0 (Rust)`, updater before (lag on first check after publish) and after, wikitext metadata and row, 0 crash lines; v1.38.0 (Rust migration step 3b): Hugging Face metadata and search JSON parsing in the Rust core (`appcore/src/hfmeta.rs`, `serde_json` 1.0.157); `Datasets.search` rows and the pure part of `Datasets.fetchMeta` call it through 2 new JNI functions (23 in total); baseline recorded first with `tools/MetaBench.java` (org.json 20240303), host one session (mean): search 8.38 ms → 0.49 ms pure / 1.14 ms JNI; wikitext metadata 1.63 → 0.15 / 0.14; github-code 8.65 → 1.17 / 1.69; lmsys 0.74 → 0.07 / 0.11; Trelis 0.30 → 0.02 / 0.06; dolma 0.35 → 0.02 / 0.03; field digests equal in Java, pure and JNI, JNI metadata text digests equal pure text; `ima_core` 0.4.0, libraries 534,408 / 594,512 B, APK 12,366,397 B `04d48c07…`, build 511 (58s), 0 warnings, 141 tests, 22 Rust tests; emulator: `ima_core 0.4.0 (Rust)`, `fineweb` search rows, `Salesforce/wikitext` metadata 4 configs / 3 splits, file rows loaded, updater before/after; v1.37.1 (audit fixes for step 3a): `firstFile` trim set now includes U+00A0, U+2007, U+202F (parity with Kotlin `trim()` proven by an old-Kotlin oracle test); `nativeParseTree` returns a flat `String[]` (4 fields per row), escaped row text removed; surrogate cut and serde strictness documented; host benchmarks in one session: fineweb pages org.json 24.73 / 21.97 ms → Rust pure 3.55 / 4.05 ms → JNI 6.41 / 7.70 ms (equal checksums; JNI excludes the JSONObject build); `ima_core` 0.3.1, libraries 512,352 / 569,864 B, APK 12,346,365 B `196253a7…`, build 510 (3m 50s), 0 warnings, 138 tests, 19 Rust tests; emulator: wikitext 16 rows in 5.2 s, updater before/after; v1.37.0 (Rust migration step 3a): Hugging Face tree JSON parsing in the Rust core (`appcore/src/hf.rs`, `serde_json` 1.0.157); `Datasets.fetchTree` and `HfAuth.firstFile` call it through 2 new JNI functions (21 in total); host baseline 29.5–29.0 ms org.json vs 3.1–3.4 ms Rust pure and 7.4–8.5 ms through JNI (fineweb tree pages; corrected in v1.37.1: pure 8.4–9.5×, JNI 3.1–4.0×), equal row checksums; `tools/TreeBench.java` added, `CoreBench.java` and the Rust bench extended; `ima_core` 0.3.0, libraries 514,032 / 570,792 B, APK 12,348,105 B `bc3608f3…`, build 509 (9m 47s), 0 warnings, 138 tests; emulator: wikitext 16 rows, codeparrot/github-code 1,132 files over 2 pages; v1.36.1 (audit fixes for step 2): `verify_manifest` enforces the 64 KiB manifest cap itself (`manifest.sha256 is too large`), `CoreNative.verifyManifest` is fail-safe, tests cover the cap boundary, an emoji cut at 60 UTF-16 code units and the closed descriptor; `ima_core` 0.2.1, libraries 416,728 / 458,224 B, APK 12,239,889 B `11f39267…`, build 508 (4m 13s), 0 warnings, 135 tests; docs corrected (`Update.kt` still hashes the APK with `MessageDigest`, step-3 candidate); v1.36.0 (Rust migration step 2): streaming SHA-256 (files and detached SAF descriptors) and the checkpoint manifest verification in the Rust core (`hash.rs`, `sha2` 0.10.9); `Datasets.sha256File`, the SAF verify step of `Datasets.download`, `CheckpointStore.verifyManifest` and `StreamIdentity.hash(File)` call it; Java baseline 124–134 ms vs Rust 85–96 ms per 64 MiB (host), through JNI 90.0 ms, one `verify_manifest` 88.2 ms; emulator: LFS file download over SAF verified against the HF SHA-256, `ima_core 0.2.0 (Rust)`; `tools/CoreBench.java` fixed (7-argument `nativeWithResult`) and extended, `tools/HashBench.java` added; v1.35.1 (audit fixes for step 1): `withResult` carries the base level across JNI (`Level::from_ordinal`), `maskToken` counts UTF-16 units, fail-safe row parsing, dead labels removed, portable `--locked` host build, `tools/CoreBench.java` committed, roadmap reordered (v1.35.0: build 505, 2m 30s, `ima_core` 0.1.0; builds: 4m 2s, 2m 10s, 2m 57s, 2m 30s; v1.35.0: new `appcore/` crate, System checks in Rust, `CoreNative.kt`, `SystemChecks.kt` thin wrapper, card subtitle names the Rust core, host benchmark 7.9 µs pure / 47.5 µs via JNI per card refresh); v1.34.1: build 504, second run 1m 9s, 0 warnings; gated dataset access check (`HfAuth.checkAccess`), storage provenance split (PARTLY INTERNAL / IN INTERNAL), typed token status, 4 s CPU window, `App CPU` title; first run of build 504, 3m 26s, failed one new test expectation; v1.34.0: build 503, 2m 58s, 0 warnings; Hardware System checks card (`SystemChecks`, `HfAuth`, `DatasetSummary`, `CpuSampler`), 12 new tests; earlier builds of 1.34.0: 3m 47s, 3m 11s, 2m 53s; v1.33.1: build 502, 3m 34s, `DatasetsDownloads.begin` returns false while a batch runs and owns the busy check, the worker uses the application context; v1.33.0: build 501, first run 3m 13s then rerun 3m 4s after the batch got its own line, one Datasets download batch at a time, process-wide download status line (`DatasetsDownloads`, `DownloadText`), `DownloadTextTest` 2 tests; v1.32.1: build 500, 3m 57s, a restored inspection scrolls to the dataset card only when no saved results are shown, `Datasets.search` passes counts as `Long`, `fromSearch` needs a string id; v1.32.0: build 499, 2m 22s after a first run that failed 2 new test expectations, saved Datasets search results (`DatasetsResults`, `datasets_results_json`), `DatasetsResultsTest` 3 tests; v1.31.2: build 498, 112 tests, 3m 20s, `NetError` text for all Datasets failures incl. `Download selected`, `get()` catches `IOException` only with `finally` disconnect, `NetErrorTest` 2 tests; v1.31.1: build 497, 110 tests, 3m 18s, `Datasets.get()` returns code 0 on network errors, readable `network unavailable (no connection or timeout)` status for Search/Inspect/restore, `DatasetsForm.keepListed` host-tested; v1.31.0: build 496, 109 tests, 3m 36s, `DatasetsForm`, saved Datasets query/inspected dataset/selected files, late-inspection response ignored; v1.30.2: build 495, 105 tests, 3m 49s, no-op spinner guard removed, imported stream selected by key, comment/alias/assert tidy; v1.30.1: build 494, 105 tests, 3m 31s, `PrefsJson` helper, label owners, clamped write-back, token stream key; v1.30.0: build 493, 104 tests, 3m 51s, `TrainingExtras` and `VocabularyForm`; v1.29.1: build 492, 97 tests, `restoreIndex` moved to `RestoreIndex.kt`, `RestoreIndexTest` 4 tests; v1.29.0: build 491, 93 tests, 3m 32s; v1.28.1: build 490, 84 tests, 3m 41s; v1.28.0: build 488 — first run 3m 34s failed only the new `TrainingFormTest` clamp expectation, fixed, rerun 1m 2s — and build 489 adding `autoBudgetLabel` with `Locale.US` grouping, 3m 28s, 83 tests; v1.28.1: domain-value form, `configJson`, `Reset defaults`, 84 tests) |
| Native libraries | `arm64-v8a` and `x86_64` prebuilt `libima_engine.so` (rebuilt in v1.20.0, v1.22.0 and v1.22.1 from `engine/` with NDK 28.2.13676358, CMake 3.31.6, `-DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release`: v1.22.1 x86_64 11,230,592 B (sha256 `a37bd466…`), arm64-v8a 12,092,984 B (sha256 `005b8480…`), 21 `Native_*` each; v1.22.0 added the `vocabMaskHi` config and evaluation field, v1.22.1 the masked MTP top-1 metric, v1.23.0 `flipScale`/`applyLearnRates`/`learnBase`: x86_64 11,233,712 B (sha256 `34938f9d…`), arm64-v8a 12,098,296 B (sha256 `4f6c5a62…`), 21 `Native_*` each; v1.24.0 `setConfig` applies the bases only when needed, `learnThreshold`: x86_64 11,233,992 B (sha256 `39f48c72…`), arm64-v8a 12,098,576 B (sha256 `eec76474…`), 21 `Native_*` each; v1.25.0 comment-only rebuild of `jni.cpp`: x86_64 11,234,040 B (sha256 `74e885ac…`), arm64-v8a 12,098,608 B (sha256 `05b1ef13…`), 21 `Java_*` each; unchanged in v1.26.0, v1.27.0, v1.27.1, v1.28.0, v1.28.1, v1.29.0, v1.29.1, v1.30.0, v1.30.1, v1.30.2, v1.31.0, v1.31.1, v1.31.2, v1.32.0, v1.32.1, v1.33.0, v1.33.1, v1.34.0, v1.34.1, v1.35.0, v1.35.1 and v1.36.0, no engine source change; v1.35.0 adds `libima_core.so` (v1.35.1: 373,336 B arm64-v8a / 408,720 B x86_64, ima_core 0.1.1; v1.36.0: 416,840 B / 458,192 B, ima_core 0.2.0, dependency `sha2` 0.10.9, aarch64 SHA-2 extension backend enabled), NDK 28.2.13676358, Android 29) |
| APK | Signed with the release key (cert SHA-256 `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`), size and SHA-256 in the README Releases table |
| Emulator check | Android emulator API 37, `x86_64`, 4 cores: v1.47.2 (build 530, installed over v1.47.1 data; crash buffer cleared): install Success, versionCode 84 / 1.47.2; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made the new newest stream `[microSD] probe_short.txt_56952.tokens` (324 B, ~81 tokens); Dashboard Custom 16 (field `16`, info `Custom: 16 chunks × 16 tokens (256 tokens)`, no rate note) → READY in 127 s using `input.txt_32010.tokens` (480,812 tokens, microSD; the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 · 2.62 tok/s · 6324 ms/chunk · loss masked to 11,262 of 256,000 ids` (no rate note, ×1.0), EMA 14.693, next 9.364, MTP 6.749, top-1 1.6%, unseen NLL 8.602, checkpoint `proto_1227_023218`, 7/7 checks ✓, `vs previous run (16 chunks)` line, history `#1  12-27 02:34 · 16 chunks · fresh weights` once, report 6,068-char body / 103 lines (`app: 1.47.2 (versionCode 84)`, `budget: 16 chunks`, no rate line), spinner set back to Quick; updater: before `latest release: v1.47.1`, attempt 0 (02:39:25) still v1.47.1 (lag), attempt 1 (02:39:51) `latest release: v1.47.2`; v1.47.1 (build 529, installed over v1.47.0 data; crash buffer cleared): install Success, versionCode 83 / 1.47.1; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made the new newest stream `[microSD] probe_short.txt_87556.tokens` (324 B, ~81 tokens); Dashboard Custom 16 (field `1` → `16`, info `Custom: 16 chunks × 16 tokens (256 tokens)`, no rate note) → READY in 93 s using `input.txt_32010.tokens` (480,812 tokens, microSD; the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 · 3.48 tok/s · 4684 ms/chunk · loss masked to 11,262 of 256,000 ids` (no rate note, ×1.0), EMA 14.693, next 9.364, MTP 6.749, top-1 1.6%, unseen NLL 8.602, checkpoint `proto_1227_020929`, 7/7 checks ✓, `vs previous run (136 chunks)` line, history `#1  12-27 02:10 · 16 chunks · fresh weights` once, report 6,049-char body / 103 lines (`app: 1.47.1 (versionCode 83)`, `budget: 16 chunks`, no rate line), spinner set back to Quick; updater: before `latest release: v1.47.0`, after attempt 0 (02:17:23) `latest release: v1.47.1`; v1.47.0 (build 528, installed over v1.46.1 data; crash buffer cleared): Dashboard starts with Quick and no Custom row; dropdown lists Quick/Standard/Long/`Custom budget (set chunks below)`; Custom showed field `1024` and `Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5`; typed 128 → `… (2,048 tokens) · learning rate ×0.5`, 0 → field 0 and line `Custom: 1 chunks × 16 tokens (16 tokens)`, 5000 → field 5000 and line `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, 24 → `Custom: 24 chunks × 16 tokens (384 tokens)` (no note); Settings → Dashboard kept Custom, field `24` and line; Quick hid the row, Custom showed it again; Custom 136: first Start refused on the 86-token probe stream (`The token stream ima_probe.txt_57363.tokens has only 86 tokens left from token 0; the 136-chunk budget needs at least 2,162 tokens. …`), then Training `Tokenize raw file…` → `[microSD] input.txt_32010.tokens` (1.8 MB, ~480,812 tokens) and Start → READY in 805 s: `budget: 136 chunks`, `start: fresh weights (same deterministic start every run)`, `training: 136 chunks · 2,117 tokens of max 2,176 (chunks stop at EOS) · 2.73 tok/s · 5714 ms/chunk · loss masked to 11,262 of 256,000 ids · learning rate ×0.5`, `loss: EMA 15.009 · next-token 8.901 · MTP 6.704`, top-1 6.0%, `unseen: NLL 8.826 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_004128`, 7/7 checks ✓ (`training: 136 / 136 chunks`), history `#1  12-27 00:54 · 136 chunks · fresh weights / 2,117 tokens · EMA 15.009 · next 8.901 · top-1 6.0% · eval 8.826 / 2.73 tok/s · proto_1227_004128 · loss masked to 11,262 ids`; report dialog `Automatic prototype report` 5,750-char body, 102 lines (`app: 1.47.0 (versionCode 82) · package com.iqmax.ima`, `budget: 136 chunks`, training line with ` · learning rate ×0.5`); spinner set back to Quick; 0 crash lines; updater: before `latest release: v1.46.1`, after attempt 1 (01:05:45) `Up to date: v1.47.0 (latest release: v1.47.0). / Last check: 2026-12-27 01:05:45`; 0 crash lines; now; v1.46.1 (build 527, installed over v1.46.0 data; crash buffer cleared): Experiments `Report (view, copy, share)` opened the `Experiment report` dialog (8,661-character body, 62 lines: `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, 12 arm lines and 12 `   config:` lines), `COPY` dismissed it; Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body, 103 lines, `app: 1.46.1 (versionCode 81)`), 0 crash lines; updater: before `latest release: v1.46.0`, after attempt 1 (00:12:43) `Up to date: v1.46.1 (latest release: v1.46.1). / Last check: 2026-12-27 00:12:43`; 0 crash lines; now `latest release: v1.46.1`; v1.46.0 (build 526, installed over v1.45.1 data; crash buffer cleared): install over v1.45.1 data, Experiments `Report (view, copy, share)` opened the report dialog (5,486-character body: `app: 1.46.0 (versionCode 80) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, #12 and three #13 runs, 12 arm lines; buttons `SHARE` / `CLOSE` / `COPY`), `COPY` dismissed it, Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body), 0 crash lines; updater: before `latest release: v1.45.1`, after attempt 1 (23:46:39) `Up to date: v1.46.0 (latest release: v1.46.0). / Last check: 2026-12-26 23:46:39`; 0 crash lines; now; v1.45.1 (build 525, installed over v1.45.0 data; crash buffer cleared): subtitle `ima_core 0.12.0 (Rust)`, Checkpoints cards still show the stream identity from the core (`stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` on two cards, `stream: not recorded` on three), 0 crash lines; updater: before `latest release: v1.45.0`, after attempt 1 (23:14:55) `Up to date: v1.45.1 (latest release: v1.45.1). / Last check: 2026-12-26 23:14:55`; 0 crash lines `latest release: v1.45.1`; v1.45.0 (build 524, installed over v1.44.0 data; crash buffer cleared): two cards `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` read from `stream.json` by the core, two `stream: not recorded`; updater: before `latest release: v1.44.0`, after attempt 1 (22:46:14) `Up to date: v1.45.0 (latest release: v1.45.0). / Last check: 2026-12-26 22:46:14`; 0 crash lines `latest release: v1.45.0`; v1.44.0 (build 523, installed over v1.43.1 data; crash buffer cleared): install Success; `dumpsys package` versionCode 77 / versionName 1.44.0; Hardware subtitle `Computed by the Rust core: ima_core 0.10.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact; file row tag `· wikitext-2-v1/validation`, download `Download finished: 1/1 files verified → microSD (SDCARD).`, manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`; Training tab token picker `input.txt_82186.tokens` before and after `Rescan files`; Experiments tab token picks listed; 0 `iqmax` lines in `logcat -b crash`; updater: before `latest release: v1.43.1`, after attempt 1 (22:06:28) `Up to date: v1.44.0 (latest release: v1.44.0). / Last check: 2026-12-26 22:06:28`; 0 crash lines `latest release: v1.44.0`; v1.43.1 (build 522, installed over v1.43.0 data; crash buffer cleared): install Success; `dumpsys package` versionCode 76 / versionName 1.43.1; Hardware subtitle `Computed by the Rust core: ima_core 0.9.1 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact; file row tag `· wikitext-2-v1/validation`, download `Download finished: 1/1 files verified → microSD (SDCARD).`, manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`; 0 `iqmax` lines in `logcat -b crash`; updater: before `latest release: v1.43.0`, after attempt 1 (21:42:05) `Up to date: v1.43.1 (latest release: v1.43.1). / Last check: 2026-12-26 21:42:05`; 0 crash lines `latest release: v1.43.1`; v1.43.0 (build 521, installed over v1.42.1 data; crash buffer cleared): install Success; `dumpsys package` versionCode 75 / versionName 1.43.0; Hardware subtitle `Computed by the Rust core: ima_core 0.9.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact; file row tag `· wikitext-2-v1/validation`, download `Download finished: 1/1 files verified → microSD (SDCARD).`, manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`; 0 `iqmax` lines in `logcat -b crash`; updater: before `latest release: v1.42.1`, after attempt 0 (21:10:28) `Up to date: v1.43.0 (latest release: v1.43.0). / Last check: 2026-12-26 21:10:28`; 0 crash lines `latest release: v1.43.0`; v1.42.1 (build 520, installed over v1.42.0 data; crash buffer cleared): install Success; `dumpsys package` versionCode 74 / versionName 1.42.1; Hardware subtitle `Computed by the Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact; install Success; `dumpsys package` versionCode 74 / versionName 1.42.1; Hardware subtitle `Computed by the Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact (Revision `b08601e0…`, license `["cc-by-sa-3.0","gfdl"]`, gated false, last modified `2024-01-04T16:49:18.000Z`, Configs (4), Splits (3)); selected `wikitext-2-v1/validation-00000-of-00001.parquet  603.3 KB  [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`) and tapped `Download selected`: transfer status `Download finished: 1/1 files verified → microSD (SDCARD).` (built by `DownloadText.finished` in the core), manifest `5 verified files · 2.9 MB · 0 duplicates` (the progress line was not captured); 0 `iqmax` lines in `logcat -b crash`; updater: before `latest release: v1.42.0`, attempt 0 (20:40:21) still v1.42.0 (publish lag), attempt 1 (20:40:49) `latest release: v1.42.1`; v1.42.0 (build 519, installed over v1.41.1 data; crash buffer cleared): install Success; `dumpsys package` versionCode 73 / versionName 1.42.0; Hardware subtitle `Computed by the Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact; selected `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`) and tapped `Download selected`: transfer status `Download finished: 1/1 files verified → microSD (SDCARD).` (built by `DownloadText.finished` in the core), manifest `5 verified files · 2.9 MB · 0 duplicates` (the progress line was too fast to capture); 0 `iqmax` lines in `logcat -b crash`; v1.41.1 (build 518, installed over v1.41.0 data; crash buffer cleared): install Success; `dumpsys package` versionCode 72 / versionName 1.41.1; Hardware subtitle `Computed by the Rust core: ima_core 0.7.1 (Rust).`; restored Datasets inspection `Salesforce/wikitext` shows the typed metadata card (revision `b08601e0…`, license `["cc-by-sa-3.0","gfdl"]`, gated false, last modified 2024-01-04T16:49:18.000Z, Configs (4), Splits (3)); 0 `iqmax` lines in `logcat -b crash`; updater check: before the release, stored last check 2026-12-26 19:44:05 `Up to date: v1.41.1 (latest release: v1.41.0). / Last check: 2026-12-26 19:44:05`; after publish attempt 0 (19:51:38) `Up to date: v1.41.1 (latest release: v1.41.1). / Last check: 2026-12-26 19:51:38`; v1.41.0 (build 517, installed over v1.40.1 data; crash buffer cleared): install Success; `dumpsys package` versionCode 71 / versionName 1.41.0; Hardware subtitle "Computed by the Rust core: ima_core 0.7.0 (Rust)."; Datasets inspect of `Salesforce/wikitext` shows the typed metadata card (`Revision: b08601e04326c79dfdd32d625aee71d232d685c3`, license `["cc-by-sa-3.0","gfdl"]`, gated false, last modified `2024-01-04T16:49:18.000Z`, Configs (4), Splits (3)), file rows with config/split tags (`wikitext-2-v1/train`, `wikitext-103-v1/train`), saved inspection restored with the same card, updater before `latest release: v1.40.1` (19:15:46), after attempt 0 `latest release: v1.41.0` (19:22:35), 0 crash lines; v1.40.1 (build 516, installed over v1.40.0 data; crash buffer cleared): install Success; `dumpsys package` versionCode 70 / versionName 1.40.1; Hardware subtitle "Computed by the Rust core: ima_core 0.6.1 (Rust)."; stored forms load through the Rust core (Training `TRAINING ENGINE`, Optimizer `IMA-Diode`, Chunk tokens 16, Max chunks 4, Fixed cycles 2, Checkpoint every 2, switches listed; Vocabulary 32 MB and the `[internal] input.txt` key; Experiments experiment 12 `12. IMA-Diode vs IMA-PBF vs IMA-SGDAT` chunks 1; Datasets query `fineweb`); saved form JSON: Training max chunks 4 → 6 → 6 after tab switch → 6 after force-stop relaunch (restored 4) → 4 after tab switch; Settings before `Installed: v1.40.1 · Up to date: v1.40.1 (latest release: v1.40.0). / Last check: 2026-12-26 18:49:10`; updater after publish attempt 0 (18:51:17) still `latest release: v1.40.0` (publish lag), attempt 1 (18:51:44) `Up to date: v1.40.1 (latest release: v1.40.1). / Last check: 2026-12-26 18:51:44`; 0 crash lines; before that: v1.40.0 (build 515, installed over v1.39.1 data; crash buffer cleared): install Success; `dumpsys package` versionCode 69 / versionName 1.40.0; Hardware subtitle "Computed by the Rust core: ima_core 0.6.0 (Rust)."; the v1.39.1 stored forms load through the Rust core (Datasets query `fineweb` and its saved results caption; Training `IMA-Diode`, 16, 4, 2, 2, six switches on; Vocabulary `[internal] input.txt (1.1 MB)`, `32 MB`; Experiments experiment 12, chunks 1, tokens 8, both token files); saved form JSON written by the Rust core survives a tab switch and a force-stop relaunch: Training max chunks 4 → 7 → 7 after tab switch → 7 after relaunch (restored 4), `Engram hashed n-grams (48M)` switch on → off → off after tab switch → off after relaunch (restored on), Vocabulary spinner 32 MB → 64 MB → 64 MB after tab switch (restored 32 MB), Experiments chunks 1 → 3 → 3 after tab switch (restored 1), Datasets query fineweb → wikitext → wikitext after tab switch (restored fineweb); Settings before this release `Installed: v1.40.0 · Up to date: v1.40.0 (latest release: v1.39.1). / Last check: 2026-12-26 18:06:16`; updater after publish attempt 0 still `latest release: v1.39.1` (publish lag), attempt 1 `Up to date: v1.40.0 (latest release: v1.40.0). / Last check: 2026-12-26 18:09:08`; 0 crash lines; before that: v1.39.1 (build 514, installed over v1.39.0 data; crash buffer cleared): install Success (a first attempt printed only "Performing Streamed Install"; a second install and `dumpsys package` confirmed versionCode 68 / versionName 1.39.1); Hardware subtitle "Computed by the Rust core: ima_core 0.5.1 (Rust)."; saved summary `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated"; Settings Check now before the release `Installed: v1.39.1 · Up to date: v1.39.1 (latest release: v1.39.0). / Last check: 2026-12-26 17:04:37`; Datasets search `fineweb` → rows (`anisoleai/fineweb-tokenized` ↓990558 ♥26, `HuggingFaceFW/fineweb-edu` ↓815743 ♥1540, `HuggingFaceFW/fineweb` ↓523436 ♥4039, `epfml/FineWeb-HQ` ↓515092 ♥18; 14 rows in the visible window), then a tab switch and back → caption `Saved results for "fineweb" · 2026-12-26 17:08 — tap Search to refresh` and 14 rows again (count and first three rows compared); Add by ID `Salesforce/wikitext` → metadata (4 configs, 3 splits) and row loaded; Hardware after unchanged; updater after publish attempt 0 `Up to date: v1.39.1 (latest release: v1.39.1). / Last check: 2026-12-26 17:11:10`; 0 crash lines; before that: v1.39.0 (build 513, installed over v1.38.1 data; crash buffer cleared): install Success; Hardware subtitle "Computed by the Rust core: ima_core 0.5.0 (Rust)."; the summary JSON saved by v1.38.1 is read by the Rust core: `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated"; Settings Check now before the release `Installed: v1.39.0 · Up to date: v1.39.0 (latest release: v1.38.1). / Last check: 2026-12-26 16:28:40`; Datasets search `fineweb` → rows (`anisoleai/fineweb-tokenized` ↓990558 ♥26, `HuggingFaceFW/fineweb-edu` ↓815743 ♥1540, `HuggingFaceFW/fineweb` ↓523436 ♥4037, `epfml/FineWeb-HQ` ↓515092 ♥18; 14 rows in the visible window), then a tab switch and back → caption `Saved results for "fineweb" · 2026-12-26 16:29 — tap Search to refresh` and the same rows (saved results JSON written and read by the Rust core); Add by ID `Salesforce/wikitext` → metadata (4 configs, 3 splits) and row loaded; Hardware after unchanged; updater after publish attempt 0 `Up to date: v1.39.0 (latest release: v1.39.0). / Last check: 2026-12-26 16:33:15`; 0 crash lines; before that: v1.38.1 (build 512, installed over v1.38.0 data; crash buffer cleared): install Success; Hardware subtitle "Computed by the Rust core: ima_core 0.4.0 (Rust)."; Settings Check now before the release `Installed: v1.38.1 · Up to date: v1.38.1 (latest release: v1.38.0). / Last check: 2026-12-26 15:45:28`; Add by ID `Salesforce/wikitext` → Rust metadata "Revision: b08601e0… / License: ["cc-by-sa-3.0","gfdl"] / Gated: false / Last modified: 2024-01-04T16:49:18.000Z / Configs (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 / Splits (3): test, train, validation", row `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation`; Hardware after `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated"; updater after publish attempt 0 (15:48:36) still `latest release: v1.38.0` (lag), attempt 1 `Up to date: v1.38.1 (latest release: v1.38.1). / Last check: 2026-12-26 15:49:03`; 0 crash lines; before that: v1.38.0 (build 511, installed over v1.37.1 data; crash buffer cleared): install Success; Hardware subtitle "Computed by the Rust core: ima_core 0.4.0 (Rust).", Storage `PARTLY INTERNAL` (percent not captured in build 511)); Settings Check now before the release `Installed: v1.38.0 · Up to date: v1.38.0 (latest release: v1.37.1). / Last check: 2026-12-26 15:14:04`; Datasets search `fineweb` → real result rows from the Rust row parser (20 results, 14 in the visible window: `anisoleai/fineweb-tokenized` ↓990558 ♥26, `HuggingFaceFW/fineweb-edu` ↓815743 ♥1540, `HuggingFaceFW/fineweb` ↓523436 ♥4030, `epfml/FineWeb-HQ` ↓515092 ♥18, `HuggingFaceFW/fineweb-2` ↓491442 ♥1283); Add by ID `Salesforce/wikitext` → Rust metadata "Revision: b08601e0… / License: ["cc-by-sa-3.0","gfdl"] / Gated: false / Last modified: 2024-01-04T16:49:18.000Z / Configs (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 / Splits (3): test, train, validation" and the row `wikitext-2-v1/validation-00000-of-00001.parquet` loaded (manifest: 1 of 16 files on disk); Hardware after `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated"; updater after publish `Up to date: v1.38.0 (latest release: v1.38.0). / Last check: 2026-12-26 15:20:24`; 0 crash lines; before that: v1.37.1 (build 510, installed over v1.37.0 data; crash buffer cleared): install Success; Hardware subtitle "Computed by the Rust core: ima_core 0.3.1 (Rust).", Storage `PARTLY INTERNAL` 99% (free 508.0 MB of 510.0 MB, 5 files 2.9 MB, 2 files 1.2 MB internal); Datasets Add by ID `Salesforce/wikitext` → 16 distinct rows in 5.2 s (flat rows, git and LFS sizes with config/split), manifest "5 verified files · 2.9 MB · 0 duplicates", Hardware after `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated"; updater before `Up to date: v1.37.1 (latest release: v1.37.0)` (14:37:27), after `Up to date: v1.37.1 (latest release: v1.37.1)` (14:42:03); 0 crash lines; before that: v1.37.0 (build 509, installed over v1.36.1 data; crash buffer cleared): Hardware subtitle "Computed by the Rust core: ima_core 0.3.0 (Rust).", Storage target `PARTLY INTERNAL` 99% (5 files 2.9 MB); Datasets Add by ID `Salesforce/wikitext` → 16 tree rows parsed by the Rust core (git and LFS sizes), Add by ID `codeparrot/github-code` → rows in 5.1 s, Hardware `Dataset: codeparrot/github-code` "0 of 1132 files on disk · 0 B of 301.72 GB verified (0%)" (2-page tree); updater before `Up to date: v1.37.0 (latest release: v1.36.1)` (13:53:32), after `Up to date: v1.37.0 (latest release: v1.37.0)` (14:03:58); 0 crash lines; before that: v1.36.1 (build 508, installed over v1.36.0 data; crash buffer cleared): Hardware subtitle "Computed by the Rust core: ima_core 0.2.1 (Rust).", Storage target `PARTLY INTERNAL` 99% (5 files 2.9 MB), Dataset `Salesforce/wikitext` 1 of 16 files verified (0%), RAM used 1.82 GB of 3.82 GB; SAF re-download of `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB) → "Download finished: 1/1 files verified → microSD (SDCARD).", manifest 5 verified files · 2.9 MB · 0 duplicates; updater before `Up to date: v1.36.1 (latest release: v1.36.0)` (13:04:50), after `Up to date: v1.36.1 (latest release: v1.36.1)` (13:25:58); 0 crash lines; before that: v1.36.0 (build 507, installed over v1.35.1 data; crash buffer cleared; state at start: Trelis/tiny-shakespeare inspected with `.gitignore` selected, manifest 4 verified files (2 on microSD, 2 in internal storage), microSD SAF folder, online): Hardware → System checks subtitle "Computed by the Rust core: ima_core 0.2.0 (Rust)." (new Rust library loaded); before the downloads: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to the microSD card)"), Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"), token `NOT SET`, Vulkan `PROBE ONLY`, OpenCL `NO LOADER`, `App CPU`, RAM "used 1.80 GB of 3.82 GB · available 2.03 GB". Datasets → re-downloaded `Trelis/tiny-shakespeare/.gitignore` (8 B) to the microSD SAF folder: "Download finished: 1/1 files verified → microSD (SDCARD)." Add by ID `Salesforce/wikitext`, file `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB, [LFS sha256]) downloaded to the microSD SAF folder: "Download finished: 1/1 files verified → microSD (SDCARD)." — verified means the Rust descriptor hash (`sha256Fd`) of the SAF document equals the Hugging Face LFS oid; manifest "5 verified files · 2.9 MB · 0 duplicates". Hardware after: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.0 MB of 510.0 MB (99% free) · stored datasets: 5 file(s) · 2.9 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to the microSD card)"), Dataset `Dataset: Salesforce/wikitext` `0%` ("1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated"), token `NOT SET`, RAM "used 1.81 GB of 3.82 GB · available 2.01 GB"; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.36.0 (latest release: v1.35.1). / Last check: 2026-12-26 12:40:11`, after publish 2026-12-26 12:42:11 still `latest release: v1.35.1` (endpoint lag), then `Up to date: v1.36.0 (latest release: v1.36.0). / Last check: 2026-12-26 12:43:14`; v1.35.1 (build 506, installed over v1.35.0 data; crash buffer cleared; Trelis inspected with `.gitignore` selected, manifest 4 verified files (2 on microSD, 2 in internal storage), microSD SAF folder, online): Hardware → System checks subtitle "Computed by the Rust core: ima_core 0.1.1 (Rust)." (new Rust library loaded); rows: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to the microSD card)"), Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"), token `NOT SET`, RAM "used 1.82 GB of 3.82 GB · available 2.00 GB"; Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` → `Test token` → chip `REJECTED`, "Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens." (base level crosses into Rust `withResult`); Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.1 (latest release: v1.35.0). / Last check: 2026-12-26 12:00:16`, after publish 2026-12-26 12:01:45 still `latest release: v1.35.0` (lag), then `Up to date: v1.35.1 (latest release: v1.35.1). / Last check: 2026-12-26 12:03:24`; v1.35.0 (build 505, installed over v1.34.1 data; crash buffer cleared; Trelis inspected with `.gitignore` selected, manifest 4 verified files (2 on microSD, 2 in internal storage), microSD SAF folder, online): Hardware → System checks subtitle ends "Computed by the Rust core: ima_core 0.1.0 (Rust)." (Rust library loaded on the device); rows: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to the microSD card)"), Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"), token `NOT SET`, Vulkan `PROBE ONLY`, OpenCL `NO LOADER`, `App CPU`, RAM `46%` ("used 1.76 GB of 3.82 GB · available 2.06 GB"); Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` → `Test token` → chip `REJECTED`, "Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens." (typed result into Rust `with_result`); Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.0 (latest release: v1.34.1). / Last check: 2026-12-26 11:44:52`, after publish 2026-12-26 11:46:51 still `latest release: v1.34.1` (lag), then `Up to date: v1.35.0 (latest release: v1.35.0). / Last check: 2026-12-26 11:48:35`; v1.34.1 (build 504, installed over v1.34.0 data; crash buffer cleared; Trelis inspected with `.gitignore` selected, manifest 4 verified files (2 on microSD, 2 in internal storage), microSD SAF folder, online): Hardware → System checks: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to the microSD card)"), Dataset `Dataset: Trelis/tiny-shakespeare` 99% ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"), token `NOT SET`, Vulkan `PROBE ONLY`, OpenCL `NO LOADER`, `App CPU` `8%` / `7%` ("7% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps)."), RAM `47%` ("used 1.83 GB of 3.82 GB · available 1.99 GB"); Datasets → Add by ID `lmsys/lmsys-chat-1m` → "Gated: auto", listing 8 files; Hardware: Dataset `Dataset: lmsys/lmsys-chat-1m` `0%` ("0 of 8 files on disk · 0 B of 1.39 GB verified (0%) · gated: auto (a token may be needed)"), token row adds "Inspected dataset lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether the token can open it."; Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` → `Test token` → chip `NO ACCESS`, bar empty, "Access to the gated dataset: no access (HTTP 401). The token is invalid, or this account has not accepted the dataset's terms. Check the token, and accept the terms on the dataset's huggingface.co page."; Clear token → `NOT SET`; Datasets → Add by ID `Trelis/tiny-shakespeare`, tick `.gitignore` → `Selected: 1 files · 8 B`, search field back to `fineweb`; Hardware: Dataset Trelis `99%` not gated, token `NOT SET` without the gated line; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.34.1 (latest release: v1.34.0). / Last check: 2026-12-26 11:15:04`, after publish 2026-12-26 11:17:06 still `latest release: v1.34.0` (lag), then `Up to date: v1.34.1 (latest release: v1.34.1). / Last check: 2026-12-26 11:17:49`; v1.34.0 (build 503, installed over v1.33.1 data; crash buffer cleared; Trelis inspected, manifest 4 verified files, microSD SAF folder, online): Hardware → System checks: Storage target `MICROSD` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB"), Dataset `Dataset: Trelis/tiny-shakespeare` 99% ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"), Hugging Face token `NOT SET` with instructions, Vulkan GPU `PROBE ONLY` ("Vulkan loader: yes · devices: 1 · Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no (probe only in v1; training and inference run on the CPU backend)."), OpenCL GPU `NO LOADER`, CPU load `5%` / `8%` ("App CPU: 8% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps)."), RAM `45%` / `46%` ("used 1.78 GB of 3.82 GB · available 2.04 GB"); Datasets tab re-inspected Trelis → `Loaded 9 files…`, back to Hardware → the Dataset row above; Settings → dummy token `hf_invalidtoken123` → Save token → row `SET` ("Saved token hf_inva…n123 …"), `Test token` → chip `REJECTED`, bar empty, "Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens."; Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.34.0 (latest release: v1.33.1). / Last check: 2026-12-26 10:53:08`, after publish 2026-12-26 10:54:12 still `latest release: v1.33.1` (lag), then `Up to date: v1.34.0 (latest release: v1.34.0). / Last check: 2026-12-26 10:54:40`; v1.33.1 (build 502, installed over v1.33.0 data; crash buffer cleared; Trelis with `.gitignore` selected, manifest 4 verified files, online): fresh process → Datasets: `Loaded 9 files…`, no download line, manifest `4 verified files · 2.3 MB · 0 duplicates`, `Selected: 1 files · 8 B`; tick `train.csv` (`Selected: 2 files · 1.2 MB`), `Download selected` → `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`; second tap 0.4 s later → toast `A download is already running`; Dashboard → Datasets (the batch finished while Dashboard was open) → `Download finished: 2/2 files verified → microSD (SDCARD).` above the manifest `4 verified files · 2.3 MB · 0 duplicates`; untick `train.csv`, force-stop, relaunch → no download line (new process), manifest 4 verified files, `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.33.1 (latest release: v1.33.0). / Last check: 2026-12-26 10:11:00`, after publish 2026-12-26 10:13:59 still `latest release: v1.33.0` (lag), then `Up to date: v1.33.1 (latest release: v1.33.1). / Last check: 2026-12-26 10:14:20`; v1.33.0 (build 501, installed over v1.32.1 data; crash buffer cleared; saved results for `fineweb`, Trelis with `.gitignore` + `train.csv` selected, manifest 4 verified files, online): fresh process → Datasets: no download line, `Loaded 9 files for Trelis/tiny-shakespeare`, manifest `4 verified files · 2.3 MB · 0 duplicates`; `Download selected` → `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`; second tap 0.4 s later → toast `A download is already running`, batch not restarted; Dashboard → Datasets (the batch finished while Dashboard was open) → `Download finished: 2/2 files verified → microSD (SDCARD).` above the manifest `4 verified files · 2.3 MB · 0 duplicates` (input.txt, test.csv, .gitignore, train.csv); untick `train.csv` → `Selected: 1 files · 8 B`, download line stays; force-stop, relaunch → no download line (new process), manifest 4 verified files, `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.33.0 (latest release: v1.32.1). / Last check: 2026-12-26 09:52:48`, after publish 2026-12-26 09:56:30 still `latest release: v1.32.1` (lag), then `Up to date: v1.33.0 (latest release: v1.33.0). / Last check: 2026-12-26 09:58:29`; v1.32.1 (build 500, installed over v1.32.0 data; crash buffer cleared; saved results for `fineweb` at 08:55, Trelis selected, online): relaunch → Datasets opens at the top on `Saved results for "fineweb" · 2026-12-26 08:55 — tap Search to refresh` (no swipes), 14 rows above the fold; scroll to the bottom → `Files (9)`, `.gitignore` checked, `Selected: 1 files · 8 B`, `Loaded 9 files for Trelis/tiny-shakespeare`; scroll to the top, Search online → live rows, no caption, counts unchanged (first `anisolai/fineweb-tokenized ↓990558 · ♥25`), saved results replaced (new time 09:21); 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.32.1 (latest release: v1.32.0). / Last check: 2026-12-26 09:19:29`, after publish 09:23:23 still `latest release: v1.32.0` (lag), then `Up to date: v1.32.1 (latest release: v1.32.1). / Last check: 2026-12-26 09:24:19`; v1.32.0 (build 499, installed over v1.31.2 data; crash buffer cleared): Search `fineweb` online → the 20-row result list (14 rows visible above the fold; first `anisolai/fineweb-tokenized ↓990558 · ♥25`), no caption; relaunch → Datasets: saved rows with `Saved results for "fineweb" · 2026-12-26 08:55 — tap Search to refresh`, dataset restored (`.gitignore` checked, `Selected: 1 files · 8 B`); airplane mode (ping `unknown host`), relaunch → saved rows visible offline, no crash; offline Search → `No results or network unavailable.`, no crash; relaunch offline → saved rows shown again; online again, relaunch → saved rows at the top, `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.32.0 (latest release: v1.31.2). / Last check: 2026-12-26 09:01:45`, after `Up to date: v1.32.0 (latest release: v1.32.0). / Last check: 2026-12-26 09:05:42`; v1.31.2 (build 498, installed over v1.31.1 data; crash buffer cleared; offline parts in airplane mode with ping `unknown host`): online relaunch → Datasets tab: `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; offline `Download selected` for `.gitignore`: `Download finished: 0/1 files verified → microSD (SDCARD).`, no crash (the interim `Failed .gitignore: …` line is replaced by this summary at once; the error text is host-tested in `NetErrorTest`); offline relaunch → Datasets tab: `Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`, no crash; online again, relaunch: `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.31.2 (latest release: v1.31.1). / Last check: 2026-12-26 08:35:14`, after `Up to date: v1.31.2 (latest release: v1.31.2). / Last check: 2026-12-26 08:39:48` (08:37:37 still `latest release: v1.31.1`, endpoint lag); v1.31.1 (build 497, installed over v1.31.0 data; crash buffer cleared; offline part in airplane mode with ping `unknown host`; the emulator host was low on free memory, so the emulator was rebooted before the run, animations set to 0 and error dialogs hidden on the emulator only): offline relaunch → Datasets tab: no crash, `Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`, query `fineweb`; offline Search: `No results or network unavailable.`; offline fresh `Inspect` on `HuggingFaceFW/fineweb`: `HuggingFaceFW/fineweb: network unavailable (no connection or timeout)`; online again, relaunch: `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; fresh `Inspect` cleared the selection, checked `.gitignore`: `Selected: 1 files · 8 B`, kept after a relaunch with query `fineweb`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.31.1 (latest release: v1.31.0). / Last check: 2026-12-26 08:10:49`, after `Up to date: v1.31.1 (latest release: v1.31.1). / Last check: 2026-12-26 08:13:20` (08:12:28 still `latest release: v1.31.0`); v1.31.0 (build 496, installed over v1.30.2 data): Datasets tab `Inspect` on `Trelis/tiny-shakespeare`: `Loaded 9 files for Trelis/tiny-shakespeare`; checked `download.py` (401 B): `Selected: 1 files · 401 B`; query typed `fineweb`; after Dashboard → Datasets and after a relaunch the dataset was inspected again and showed `Loaded 9 files for Trelis/tiny-shakespeare` with `download.py` checked, `Selected: 1 files · 401 B`, query `fineweb`; `Clear`: `Selected: 0 files · 0 B`, no box checked after a relaunch; checked `.gitignore` (8 B): `Selected: 1 files · 8 B`, and after a relaunch `.gitignore` checked, `Selected: 1 files · 8 B`, query `fineweb`; 0 app crashes online (the audit then found that the offline restore closes the app; fixed in v1.31.1; two old uiautomator helper crashes, not the app); updater before `Up to date: v1.31.0 (latest release: v1.30.2)` (07:17:23), after `Up to date: v1.31.0 (latest release: v1.31.0). / Last check: 2026-12-26 07:20:45`; v1.30.2 (build 495, installed over v1.30.1 data): fresh raw tokenization of a 165-byte probe `ima_probe.txt` gave `[microSD] ima_probe.txt_57363.tokens (344 B · ~86 tokens)`, selected by the token-stream spinner and kept after a relaunch; the prompt field filled to 2095 characters showed 2048 after `Generate`; token stream set back to `[internal] input.txt_82186.tokens`, prompt to `Hello_IMA_trainer`; restored after a relaunch with Sentence, Code, length 12, max chunks 4; Vocabulary source `[internal] input.txt (1.1 MB)` (probe raw file deleted, `Rescan sources` kept it); 0 app crashes (two old uiautomator helper crashes, not the app); updater before `Up to date: v1.30.2 (latest release: v1.30.1)` (06:55:57), after `Up to date: v1.30.2 (latest release: v1.30.2). / Last check: 2026-12-26 07:01:41`; v1.30.1 (build 494, installed over v1.30.0 data): Training inputs restored from v1.30.0 (prompt `Hello_IMA_trainer`, `Sentence`, `Code`, length 12, max chunks 4); typed 0 in the generation length then `Generate`: completion with 1 token (`tokens: 2053`), `scope: sentence`, mask [16, 11262), all ids inside mask true, `draft checks: 1`, 1104 ms, and the length field then showed 1; Vocabulary source switched to a probe raw file `[internal] ima_probe.txt (165 B)` (from `[internal] input.txt (1.1 MB)`), kept after Dashboard → Vocabulary and after a relaunch; the probe file was deleted, `Rescan sources` fell back to `[internal] input.txt (1.1 MB)`, also after a relaunch; 0 app crashes (two uiautomator helper crashes, not the app); updater before `Up to date: v1.30.1 (latest release: v1.30.0)` (05:59:50), after (06:03:28, 38 s after publish) `Up to date: v1.30.1 (latest release: v1.30.1)`; v1.30.0 (build 493, installed over v1.29.1 data): Vocabulary sample budget 32 MB → 64 MB, kept after a relaunch, back to 32 MB; Training token stream test.csv_95402.tokens, prompt "The quick brown fox", Auto, General, 8 → input.txt_82186.tokens, prompt Hello_IMA_trainer, Sentence, Code, 12, kept after Dashboard → Training and after a relaunch; `Generate` after the relaunch (restored inputs): 12 tokens, scope sentence, mask [16, 11262), all ids inside mask true, 12 draft checks, 1536 ms, no error; 0 app crashes (two uiautomator helper crashes, not the app); updater before `Up to date: v1.30.0 (latest release: v1.29.1)` (05:27:31), after (05:30:50, 27 s after publish) `Up to date: v1.30.0 (latest release: v1.30.0)`; v1.29.1 (build 492, installed over v1.29.0 data): the Experiments tab restored the saved setup by file key at launch (experiment 12, chunks 1, tokens per chunk 8, file A `input.txt_82186.tokens`, file B `test.csv_95402.tokens`); chunks set to 3 stayed 3 after a tab switch and a relaunch, then set back to 1; 0 app crashes; updater before `Up to date: v1.29.1 (latest release: v1.29.0)` (05:05:25), 34 s after publish (05:06:40) still `latest release: v1.29.0`, later `Up to date: v1.29.1 (latest release: v1.29.1)`; v1.29.0 (build 491, installed over v1.28.1 data): Experiments setup starts at experiment 1, 4 chunks, 16 tokens per chunk and the first internal token file; edited to experiment 12, 8 chunks, 24 tokens per chunk — kept after a tab switch and a relaunch; experiment 12 smoke run (3 arms × 1 chunk × 8 tokens = 24 tokens, 19 s) appended result #12 `2026-12-26 04:37 · done` with IMA-Diode 17.5796 / next 13.8147, IMA-PBF 16.4977 / 12.8433, IMA-SGDAT 17.4336 / 13.6385 (full-vocab loss, tiny budget, smoke test only) and read back after a relaunch; chunks 1 and tokens per chunk 8 also kept after the relaunch; file A changed from `test.csv_95402.tokens` to `input.txt_82186.tokens` — kept after a tab switch and a relaunch while file B stayed `test.csv_95402.tokens`; 0 app crashes; updater before `Up to date: v1.29.0 (latest release: v1.28.1)` (04:41:53); 30 s after publish (04:43:48) still `latest release: v1.28.1`; 04:45:34 `Up to date: v1.29.0 (latest release: v1.29.0)`; v1.28.1 (build 490): Training form edited to IMA-PBF, 3 fixed cycles, checkpoint every 8, max 2 chunks — saved at once, kept after a tab switch and a relaunch; a 2 × 16 = 32-token run from the restored form wrote `RUN_1226_040757` (IMA-PBF, tokens 32, steps 32, last NLL 13.8354, cycles(last) 4, flips 4,716,232, VALID LAYOUT); max chunks 0 saved and restored after a tab switch; `Reset defaults` restored `IMA-Diode`, `1.0× (default)`, 16, 4, 2, 2 and all 8 switches, also after a relaunch; `Apply config` did not change the form; labels `Quick: 32 chunks × 16 tokens (512 tokens)`, `Standard: 128 chunks × 16 tokens (2,048 tokens) · learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192 tokens) · learning rate ×0.5`; 0 app crashes; updater before `Up to date: v1.28.1 (latest release: v1.28.0)`, after `Up to date: v1.28.1 (latest release: v1.28.1)`; v1.28.0 (builds 488/489): Training Configuration form restored after install and relaunch on build 488 and again on build 489 (`IMA-SGDAT`, `1.0× (default)`, 32, max 6, 2, 2; 8 switches), two switches turned off persisted across a tab switch and a relaunch (build 489), a 6 × 32 = 192-token run from the restored form on build 488 finished in 66 s and wrote `RUN_1226_032715` (IMA-SGDAT, tokens 192, steps 192, last NLL 13.8263, VALID LAYOUT), defaults restored through the UI and kept after a tab switch (build 489), budget labels with `(2,048 tokens)` / `(8,192 tokens)` (build 489), 0 app crashes; updater before `Up to date: v1.28.0 (latest release: v1.27.1)`, after `Up to date: v1.28.0 (latest release: v1.28.0)`; v1.27.1 saved Standard result (from v1.27.0) reads on build 42 (`app: 1.27.1 (versionCode 42)`) with `learning rate ×0.5` via `rateNote`; Experiments label `Chunks per arm (1..256), then tokens per chunk` present; budget labels Quick plain, Standard/Long `· learning rate ×0.5`; fresh Quick run (512 tokens, rate 1.0, 182 s): EMA 15.495, next 9.081, MTP 7.515, top-1 3.7%, 3.33 cycles, flips 1.11e-03, unseen 9.051 vs 9.329, 3.23 tok/s, checks 7/7, `proto_1226_025842`, no rate note, vs previous Standard: next +0.148, EMA +0.177, top-1 +0.7%, unseen +0.035, 0 FATAL; updater before `Up to date: v1.27.1 (latest release: v1.27.0)`, after `Up to date: v1.27.1 (latest release: v1.27.1)`; v1.27.0 release body corrected to T+184 s; v1.27.0 saved result unchanged (app 1.27.0 (versionCode 41), EMA 15.495, next-token 9.081, top-1 3.7%, unseen 9.051 vs 9.329, no rate note), fresh Quick run reproduces the earlier Quick numbers (EMA 15.495, next 9.081, MTP 7.515, top-1 3.7%, MTP top-1 0.0%, 3.33 cycles, flips 1.11e-03, unseen 9.051, checks 7/7, `proto_1226_021028`, no rate note, vs previous +0.000), Dashboard budget labels show `· learning rate ×0.5` for Standard and Long, fresh Standard run at 0.5× (128 chunks, 2,004 tokens of max 2,048, 659 s): EMA 15.318, next 8.933, MTP 7.387, top-1 3.0%, MTP top-1 0.1%, 3.30 cycles, flips 5.56e-04, unseen 9.016 (13.01 bits/token) vs 9.329 (ln 11,262), 3.12 tok/s, 5,039 ms/chunk, checks 7/7, `proto_1226_022006` (64.1 MB, weights 32,000,000 B + manifest ok), report `learning rate ×0.5`, vs previous Quick: next −0.148, EMA −0.177, top-1 −0.7%, unseen −0.035, 0 FATAL; Training-tab rate cache: 0.5× → `Apply config` → tab switch → 0.5×, restored 1.0× (default); updater first check 02:37:48 (29 s after publish) still read `latest release: v1.26.0`, second check `Up to date: v1.27.0 (latest release: v1.27.0)`; v1.26.0 saved result unchanged (app 1.26.0 (versionCode 40), EMA 15.495, next-token 9.081, top-1 3.7%, unseen 9.051 vs 9.329, no rate note), experiment 13 at 128×16 = 2,048 tokens per arm (Standard budget, 1,820 s, masked to 11,259 ids): ×1.0 15.7224/9.0803/3.3%, ×0.5 15.4197/8.8233/2.3%, ×0.25 15.4928/8.9681/5.7% (loss/next/top-1), flips 1.11e-03/5.54e-04/2.79e-04, 0 FATAL, all three #13 results read back after a relaunch, updater `Up to date: v1.26.0 (latest release: v1.26.0)`; v1.25.0 saved result unchanged (app 1.25.0 (versionCode 39), EMA 15.495, next-token 9.081, top-1 3.7%, unseen 9.051 vs 9.329, no rate note), Training-tab spinner restores the session rate after `Apply config` + tab switch (0.5× → 0.5×; reset → 1.0× (default)), experiment 13 at 32×16 = 512 tokens per arm (466 s, masked to 11,259 ids): ×1.0 15.2047/9.0706/3.5%, ×0.5 15.0106/9.1319/3.3%, ×0.25 14.6814/9.1955/5.7% (loss/next/top-1), flips 1.11e-03/5.56e-04/2.78e-04, 0 FATAL, results read back after a relaunch, updater `Up to date: v1.25.0 (latest release: v1.25.0)`; v1.24.0 saved result unchanged (app 1.24.0, EMA 15.495, next-token 9.081, top-1 3.7%, unseen 9.051 vs 9.329, no rate note), Training-tab `Learning-rate scale` spinner set to 0.5× (run done in 29 s: EMA 17.2416, next-token 13.2228, flip rate 3.965e-04), experiment 13 on `test.csv_9331.tokens` (16×16, masked to 11,259 ids: ×1.0 15.0296/9.2594/1.6%, ×0.5 14.5433/9.3235/2.3%, ×0.25 14.0160/9.3363/4.3% loss/next/top-1), updater `Up to date: v1.24.0 (latest release: v1.24.0)`; v1.23.0 saved 0.5 test-build result prints `· learning rate ×0.5`, saved v1.22.1 result unchanged, final build 482 fresh Quick run reproduces v1.22.x (next-token 9.081, top-1 3.7%, MTP top-1 0.0%, unseen 9.051 vs 9.329 (ln 11,262), checks 7/7, no rate note), Training-tab Start (EMA 18.9041, next-token 12.4075, top-1 1.56%), updater `Up to date: v1.23.0 (latest release: v1.23.0)`; v1.22.1 saved v1.22.0 result unchanged, Training-tab mask note, Training-tab Start on the new library (4 chunks, 64 tokens, full-vocab loss: EMA 17.5645, next-token 13.0427, top-1 1.56%) and a fresh masked Quick run (READY in 164 s: next-token 9.081, top-1 3.7%, MTP top-1 0.0%, unseen NLL 9.051 vs 9.329 (ln 11,262), checks 7/7, masked-to-masked comparison); v1.22.0 old unmasked report unchanged, fresh masked Quick run and `Train more` (498 tokens: next-token 9.097, top-1 4.2%, unseen 9.109, checks 7/7); earlier v1.21.0 saved manual-check choices across a tab switch and a relaunch, `Check now` 64 tokens with the boundary stop off; Quick, Standard and Long budget runs, checks, samples, manual checkpoint, report, export, history, updater (see `docs/TESTING.md`) |
| Physical phone | Not available; arm64 library not run. `tools/device_probe.sh` waits for a phone |

## Implemented functionality

* **Model**: exact 256,000,000-parameter, 1-bit RE-256 recurrent-depth transformer with causal local
  attention, 64M Engram, MTP-1..3, ACL scope/boundary controllers, binary KV cache. Spec validated
  at runtime (190 tensors, 32,000,000 packed bytes).
* **Training**: sign-gradient binary training with IMA-Diode / PBF / SGDAT, recurrent depth,
  adaptive halting, ACL labels from the token stream, chunked streaming from plain files or SAF,
  pause/stop, foreground service, per-chunk metrics and loss curves, checkpoints with SHA-256
  manifests.
* **Generation**: greedy decoding masked to the built vocabulary `[16, vocabSize)`, ACL boundary
  stop, MTP draft check under the same mask.
* **Tokenizer**: pure-Rust byte-level BPE (16 specials + 256 byte tokens + up to 255,728 merges),
  vocabulary lock hash, streaming int32 LE token streams. Internal raw files are tokenized by the
  parallel Rust encoder (up to 4 threads, same `<bos>` / `<eos>` / code-marker layout); SAF paths
  use the single-thread streaming encoder.
* **Automatic prototype** (Dashboard): one tap runs data → vocabulary → tokenize → starting weights
  → train → checkpoint → 3 masked samples (best first) + 1 longer sample (best prompt, up to 64 tokens, ACL boundary stop off) → held-out evaluation on unseen tokens → automatic checks, with a state chip,
  progress bar, live loss chart, saved result, "vs previous run" comparison, manual check box. The
  start mode is chosen on the card: fresh weights (session reset to the same deterministic weights
  every run) or continue from a checkpoint: the latest valid one or a chosen valid checkpoint
  picked from a spinner (`Latest valid: <name>` plus `<name> · <n> tokens` per valid checkpoint;
  refused when the chosen checkpoint is not valid or gone, or on a vocabulary-lock mismatch);
  each prototype run also records the identity of its token stream (SHA-256 of the whole stream,
  name, bytes, tokens; `streamSha256` in the result) in the checkpoint's `stream.json` sidecar,
  and a continued run refuses a checkpoint whose recorded stream differs from the selected
  stream before loading it (checkpoints without the sidecar, such as older, Training-tab or
  imported ones, are accepted as before; the Checkpoints cards show `stream: …` or
  `not recorded`); the
  result records the start it used. A continued run also continues in the data: training reads
  the token stream from the checkpoint's processed-token count (a clear error when the stream
  ends there), the result records `streamOffset` and the detail line shows `starts at token N`,
  and the unseen evaluation starts after the part the run trained (`streamOffset + trained
  tokens`). A stream with fewer tokens left from the start position than the budget needs (at
  least `(budget − 1) × chunk + 2`) is refused before training, for fresh and continued runs
  alike. After the samples, the run scores the trained session on the next 8 chunks × 16 tokens
  of the same stream after the part this run trained (forward pass only: no weight, optimizer or
  checkpoint change); since v1.22.0 the automatic run scores it over the same masked
  vocabulary as training, so the detail line reads for example `unseen: NLL 9.051 (13.06
  bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` (an
  unmasked result saved before v1.22.0 keeps `12.453 (ln 256,000)`), showing the held-out NLL
  next to the uniform-guess value; the `unseen` check is added when tokens were scored, the run history stores `eval`, and the vs-previous line adds `unseen NLL` when both
  runs have it. The budget, start mode and chosen checkpoint are saved in the
  app settings and restored after a tab switch, an activity recreation or a new process; a chosen
  checkpoint that no longer exists falls back to `Latest valid`. The button `Train more (continue, same budget)`
  (shown while a valid checkpoint exists) picks Continue with `Latest valid` and starts the run in one tap (since
  v1.21.0). Finished ready runs are appended to a run history
  (`logs/prototype_history.json`, last 12 kept) and the card shows the last 6 with finish time,
  budget, start mode, tokens, loss EMA, next-token loss, top-1, speed and checkpoint. The manual check
  loads the latest valid checkpoint when the app process has no trained tokens yet, and shows the
  session it used; since v1.20.0 it has a `Length: 24 / 64 / 128 tokens` spinner and a
  `Stop at ACL boundary` switch (default on; since v1.21.0 both are saved in `PrototypePrefs` and restored after
  a tab switch, an activity recreation and a new app process) and shows `boundary stop: on/off` plus
  `ACL boundary hit after N tokens` or `ACL boundary hit: none`, and the report prints a
  `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block and the same manual fields. Below it, **Report (view, copy, share)** opens a dialog with a selectable
  plain-text report: app version and device, the engine model spec, the saved result (status,
  time, result lines) with the automatic checks and samples, the last manual check when saved,
  and every saved run in the history (up to 12); Copy puts it on the clipboard and Share opens
  Android's share sheet with it as text. The spec lines use the same formatter as the Dashboard
  spec card.
* **Screens**: Dashboard, Datasets (HF API, verified downloads, dedup, manifest with config/split per entry), Vocabulary, Training
  (metrics, charts, histograms, causal/mask explanation, probe), Hardware (CPU topology,
  scheduler, benchmark, GPU probe, telemetry), Experiments (12 definitions; 11 runnable), Checkpoints
  (list, verify, load, delete, export .zip, import .zip), Settings (SAF storage folder, HF token, scheduler, storage, updates).
  A tab switch rebuilds a screen; lists and descriptions refill from disk or the screen cache
  (Training token streams, Vocabulary raw sources, Experiments file pickers and description,
  Hardware GPU probe and last benchmark) and the chosen files stay selected while they exist. The
  Checkpoints card list redraws only when a checkpoint changed. Document-picker results reach the
  screen that opened the picker even when Android recreated the activity or killed the app
  process while the picker was open: the pending request and the current tab are saved in   the instance state and dispatched to `Screen.onPick(action, uri, arg)`. Checkpoint import/export
  job state (progress, result, busy flags) lives in the process-wide `CheckpointJobs` object, so a
  recreated activity shows a running job and refuses a second import or export until it ends.
* **Updates**: in-app GitHub Releases check, background download, size + SHA-256 verification,
  installer intent.
* **Documentation**: README plus `docs/` (architecture, features, status, changelog, development
  log, testing).

## Known limitations

* No physical Redmi Note 7 Pro is available to this project; all device checks run on the Android
  emulator (`x86_64`). The `arm64-v8a` engine library is built from the same source but has not
  been run on ARM in this cycle.
* Prototype budgets are tiny: Quick 32 chunks (about 512 token steps), Standard 128 chunks (about
  2,048), Long 512 chunks (about 8,192). Loss stays near the uniform-guess value at these budgets
  and the text is word-like but not fluent, not a trained model. Since v1.22.0 the automatic run
  scores its loss only over the built vocabulary (11,262 ids in the emulator runs): the fresh
  Quick run (512 tokens) gave next-token 9.081, unseen NLL 9.051 against uniform 9.329 (ln
  11,262), top-1 3.7%, and the samples read as word tokens
  (`confoundssleepsoundsavoidhuntsmen…`); runs saved before v1.22.0 scored all 256,000 ids
  (unseen 11.764–12.453 on that scale) and were near chance. The boundary-stopped samples still
  end early when the ACL head fires, and the longer sample (boundary stop off, up to 64 tokens)
  shows the output beyond that boundary (v1.22.0 fresh run: 64 tokens, 298 readable characters,
  no boundary hit). Full 256B-token pretraining cannot finish on a phone.
* Held-out evaluation scores 8 chunks × 16 tokens (up to 128 stream tokens) right after the trained
  part, without cutting chunks at EOS; since v1.22.0 the automatic run scores it over the same
  masked vocabulary as training and prints the uniform reference ln(vocabSize) = 9.329 (ln
  11,262). On the measured masked Quick runs the unseen NLL was 9.051 and 9.109 against 9.329
  (about 0.4 bits/token better than uniform at best), so the model has real but small signal.
  Results saved before v1.14.0 have no unseen line or `unseen` check and show `eval –` in the
  history.
* A chunk stops at EOS, so trained tokens can be fewer than `chunks × chunkTokens` (2,004 of 2,048
  in the measured Standard run); the UI and checks report the real count.
* Continue from checkpoint trains the selected budget from the stream token index equal to the
  checkpoint's processed-token count (since v1.17.0), so repeated Continue runs walk through the
  token stream and the unseen evaluation scores the tokens after the trained part. Checkpoints
  saved before v1.17.0 can have a processed-token count larger than the data they trained on (the
  old continued runs re-read the stream from token 0); continuing from them starts at that count.
  Since v1.19.0 a prototype checkpoint records the token stream it trained on (SHA-256 of the
  whole stream file, name, bytes, token count) in its `stream.json` sidecar; a continued run
  refuses a checkpoint whose recorded stream differs from the selected stream before loading it.
  Checkpoints without the sidecar — older versions, the Training tab (always from token 0),
  imported archives, and manual saves made when the session stream is unknown — are accepted for
  any stream, and the `starts at token N` line shows the position that was used; a manual save
  after a prototype run or after loading a checkpoint with `stream.json` carries that identity.
  The same stream bytes under another name count as the same stream. Since v1.19.1 the Dashboard
  hint names the different-stream refusal only when the checkpoint records a stream; checkpoints
  without `stream.json` are accepted on any stream and their hint says only that a short stream
  is refused. The mismatch check also needs an identity for the selected stream: if that stream
  cannot be read (no hash), the run is accepted. The report names the stream storage: `microSD` for removable SAF storage, `SAF
  folder` for a SAF folder on non-removable storage (since v1.19.1), `internal` otherwise. A stream that cannot fill
  the budget after the start position is refused before training. The budget, start mode and
  chosen Continue checkpoint are saved in the app settings (since v1.12.0); a tab switch, an
  activity recreation and a new app process keep them. A chosen checkpoint that no longer exists
  falls back to `Latest valid`.
* The two pre-training stream checks (`offsetError`, `shortStreamError`) are skipped when the
  token stream length is unknown (0); an empty or unreadable stream then fails inside training
  with the trainer's error instead of a refusal before training. The Dashboard Continue hint
  ("refused before training") describes the normal case.
* Several declared tensors are fixed (not trained): about 3.6M parameters (`ctrl.w_value`,
  `ctrl.b_value`, `mem.*` projections, ACL adapter routers, summary slots, head gate, attention
  sink, cycle/scope/domain/boundary embeddings, byte embeddings, char-class projection).
* OpenCL is a probe plus a synthetic binary-matvec experiment; training and inference use the CPU
  backend. Vulkan is probe only.
* Experiment 7 (binary vs higher-precision reference) is not run in-app; it needs an external
  floating-point reference.
* SAF (microSD) raw inputs and microSD token outputs still use the single-thread Kotlin streaming
  encoder; tokenization has no cancel button (progress arrives once per encoded 1 MiB piece,
  after each batch of up to the thread count).
* Dataset manifest config/split comes from public Hugging Face metadata (card `configs` globs and the datasets-server splits list). A dataset the viewer does not serve and whose card declares no configs (/e.g. `allenai/dolma`, datasets-server HTTP 501) records config and split as unknown; unknown parts are stored as an empty string and shown as `?` or `config/split unknown`. Resolution is path based (card globs, file-name prefix, folder names); unusual file names can give an unknown part. A download through the SAF/microSD path was not exercised with config/split on the emulator.
* The Datasets-tab search query, inspected dataset id and selected file paths are saved since
  v1.31.0 (`datasets_form_json`, `DatasetsForm`) and restored when the tab is built: the saved
  dataset is inspected again with network requests (metadata, file tree) and its file list is
  shown again; offline the restore, Search and Inspect now show the error `network unavailable (no
  connection or timeout)` instead of closing the app (v1.31.1), and `Download selected` failures
  use the same network message (`NetError`, host-tested) since v1.31.2; the search results list is saved since v1.32.0 (`datasets_results_json`,
  `DatasetsResults`; the last search with rows, shown again with a saved caption; a search with
  no rows keeps the saved rows). Since v1.32.1 the tab opens on the saved results after a
  relaunch: a restored inspection scrolls to the dataset card only when no saved results are
  shown. Since v1.33.0 a `Download selected` batch runs one at a time (`DatasetsDownloads`
  refuses a second start with the toast `A download is already running`) and its progress and
  result have their own line under the status note, kept across tab switches and not
  overwritten by inspect, search or restore notes (`DownloadText`, host-tested). If the app
  process dies during a batch the worker dies with it; the next `Download selected` resumes from
  the `.part` file. Changing the storage folder during a batch lets `Datasets.download` read the
  new folder for the remaining files while the batch line keeps the target named at the start.
  A tap in the short gap between the worker's end and the main-thread `finish()` can show the
  busy toast once (v1.33.1). The System checks card (v1.34.0) shows the app process CPU only
  (Android 8+ blocks `/proc/stat` for apps; whole-device load is not available), the last
  inspected dataset only (the summary is saved on a successful listing; the row reads `Dataset
  NONE` until then) and checks the token against whoami-v2 only (a gated dataset download still
  answers 401/403 without access; a valid real token and a gated download with it were not run
  on the device). Since v1.34.1 the gated check sends a one-byte ranged download request for
  the first file of the inspected gated dataset with the saved token (2xx or a redirect = OK,
  401/403 = NO ACCESS; the HTTP 200/307 path with a valid token and accepted terms is
  host-tested only — the device run proved the 401 NO ACCESS path), the storage row splits
  verified manifest bytes by the manifest `storage` field (internal files → PARTLY INTERNAL /
  IN INTERNAL), and the app CPU row ignores sample windows over 4 s. Since v1.35.0 the System
  checks rows are computed by the Rust core (`appcore/`, `libima_core.so`); the host benchmark
  is desktop-only (Windows x86_64: card refresh 7.9 µs pure Rust, 47.5 µs through JNI) and no
  phone benchmark exists; the JNI benchmark harness is `tools/CoreBench.java`; steps 2–5 of
  `docs/RUST_MIGRATION.md` are planned, not done (step 4e done in v1.45.0: the `StreamIdentity`
  sidecar `stream.json` is parsed and written in the core; step 4f done in v1.45.1: the shared
  org.json field readers live in `jsonfields.rs`; `PrefsJson` load/save and `PrototypePrefs`
  primitives stay Kotlin (SharedPreferences calls without JSON or rule logic); step 4d done in
  v1.44.0: the spinner index
  restore `RestoreIndex` is built in the core; step 4c done in v1.43.0, audit fixes v1.43.1:
  the config/split resolution `ConfigSplit` is built in the core with a dynamic-programming
  glob matcher; step 4b done in v1.42.0: the download status lines `DownloadText` are built in
  the core; step 4a done in v1.41.0: the dataset metadata read is in the core with a typed
  `Datasets.Meta`; next candidates: `PrototypeFormat` text formatting, `PrototypeStore` history
  JSON, `NetError`, the `Update` hash), and the C++ engine is unchanged. The Experiments setup
  (experiment, chunks,
  tokens per chunk, file A/B keys) is saved since v1.29.0; since v1.30.0 the Training token stream,
  generation prompt/scope/domain/length (`train_extras_json`) and the Vocabulary raw source and
  sample budget (`vocab_form_json`) are saved too. If a selected file disappears, the selector
  falls back to the previous position clamped (the first file after a rebuild).
* A saved file key that is not listed when the tab is built (for example a microSD file before
  the card is ready) is replaced by the listed fallback file, and the next file change saves that
  key over the stored one; the old key is not kept. This applies to the Experiments A/B keys
  (v1.29.0) and to the Training token-stream key and Vocabulary source key (v1.30.0).
* The Dashboard report was verified on the emulator for READY results (without and with a saved
  manual check), a stopped run, a running run, a fresh install with no saved result, Copy and
  Share. A report of an `error` or `interrupted` result and a report with more than 6 saved runs
  were not exercised (they use the same `otherDetail` text as the card and format every entry of
  the loaded history array).
* Checkpoint export writes a stored (uncompressed) zip of the checkpoint directory (about 64 MB
  per prototype run) through Android's document picker. Verified on the emulator: the archive was
  saved to the virtual SD card's Download folder, passed `unzip -t`, and all six manifest entries
  matched `sha256sum -c`. A name that already exists in the folder gets a ` (1)` suffix from the
  picker (no overwrite prompt). The directory listing is re-checked before the export reports
  success. Not exercised: export of an incomplete checkpoint (refused before the picker), a
  write failure (partial document deletion and failure text), and a checkpoint changed during
  the export (the listing re-check).
* Checkpoint import accepts only archives with one top folder and plain `<name>/<file>` entries
  (at most 32 files, 256 MB; manifest at most 64 KB), enforces the engine's load contract (exact
  `<64 lowercase hex>  <name>` manifest lines, SHA-256 of every listed file, blob sizes
  32,000,000 / 32,000,000 / 3,096,576 / 125,008 with magic `IMAEIDX1` / 768, non-empty
  `state.json`), and refuses a checkpoint name that already exists as soon as the top folder is
  read (delete the old one first; there is no overwrite or rename on import). Verified on the
  emulator: duplicate-name refusal, a junk archive, a manifest mismatch, a one-space manifest, a
  partial archive missing the other blobs, a 31,999,999-byte `weights.bin`, a valid deflated
  archive under a new name (imported in 15,958 ms, then verified and loaded by the engine: 512
  steps / 512 tokens). Not exercised: path traversal, duplicate or truncated archive entries, a
  non-zip file, picker cancel, a magic mismatch, and a manifest over 64 KB.
* If Android recreates the activity while a system picker is open, the pending request and the
  current tab are restored and the result is delivered (verified by killing the app process with
  the picker on top). Screen state that is not saved in the app settings is rebuilt fresh (for
  example the catalogue scroll position), and the Datasets
  download-dialog folder picker saves the folder without resuming the download. If the activity
  is recreated while an import or export worker is running, the new screen shows the job's
  progress and result and refuses a second import or export until the job ends (verified on
  build 40). The `verify:` line stays in the screen instance: it survives tab switches but is
  cleared by an activity recreation, while import/export results stay. The job state lives in
  process memory only: if
  Android kills the app process while a worker runs, the worker dies with it (no resume) and an
  unfinished export document is not deleted.
* App updates are checked at app start and on "Check now" only.
* microSD SAF storage was verified on the emulator with a virtual SD card, not on a physical phone;
  the permission-lost path and the stats-failure path were not exercised on a device.
* In-app experiments use small budgets; treat comparisons as preliminary, not proof.
* Scheduler profiles change the reported policy and affinity target only; the training thread is
  pinned to the primary workers.
* The unseen evaluation always scores the 128 tokens after the trained part, so a continued run
  scores a different token window than the run before it; small changes in unseen NLL across runs
  are not a like-for-like comparison (v1.21.0: 12.326 vs 11.833 on another window; v1.22.0: 9.051
  vs 9.109 on the masked scale).
* Since v1.22.0 automatic loss numbers are measured over the built vocabulary (11,262 ids in the
  emulator runs) and are not comparable with results saved before v1.22.0 (all 256,000 ids; the
  old uniform reference was 12.453). `previousLine` leaves the loss out when two runs scored
  different id sets and the report names the mask; the Training tab and experiments 1–12 still use
  the full 256,000-id loss (the Training tab's Live metrics card says so), experiment 13 masks
  each arm at run time to the stream's observed id range + 1 (11,259 in the emulator run), and
  the mask includes the 16 special ids (0–15) as possible targets. Since v1.22.1 `MTP top-1` is scored over the same
  masked ids as `top-1` (the generation draft check keeps the full-head value internally). A
  target id at or beyond the mask scores as the 1e-12 floor (the automatic run masks to the
  stream's vocabulary size, so it cannot hit this; a hand-set smaller mask would).

## Current development priorities

1. Verify the release build on a physical Redmi Note 7 Pro (arm64): automatic prototype, SAF
   microSD storage, foreground service, scheduler, timings.
2. Improve prototype sample quality further: the v1.22.0 vocabulary mask made the loss an honest
   over-the-vocabulary number and the samples word-like, but the model is still far from useful
   text. Fresh Quick run (512 tokens, mask 11,262, uniform 9.329): next-token 9.081, loss EMA
   15.495, top-1 3.7% (chance 0.009%), unseen NLL 9.051 (13.06 bits/token), checks 7/7, samples
   `confoundssleepsoundsavoidhuntsmen…` (24-token samples no longer stopped at the ACL boundary;
   the 64-token longer sample had 298 readable characters); one `Train more` pass (498 tokens from
   `proto_1225_213124`, masked to masked) gave next-token 9.097 (+0.017), loss EMA 15.349
   (−0.146), top-1 4.2% (+0.5%), unseen NLL 9.109 (+0.058, next window), speed 3.64 tok/s. So the
   mask fixed the measurement, not the learning: at these budgets the loss stays close to uniform
   and more passes over the same 512-token budget do not lower it much. The next lever is the
   learning itself: learning-rate or weight-update rule and schedule, target/context construction,
   or more trained tokens per run (for example a larger token budget with the masked loss), not
   more display options. Smaller follow-up: the longer sample uses the best prompt only (other
   prompts: use the manual check).
3. Train the remaining declared tensors or remove them from the learned count with a documented
   decision (spec change must be explicit).
4. Cover the last two checkpoint/stream edge cases with an instrumentation test or a debuggable
   test build, because app storage is private on the release build: a corrupted or oversized
   `stream.json` (ignored → checkpoint treated as unbound) and an unreadable selected stream
   (identity null → accepted), checked through the Checkpoints card and Continue. Then move to
   priority 3 (declared tensors) or back to priority 2 (lower loss at small budgets).

Done in v1.23.0: the v1.22.1 audit follow-ups and the priority-2 learning lever. Engine
`ModelConfig.flipScale` (default 1.0, clamped to 0.0625..16) multiplies every per-tensor base flip
probability through `Model::applyLearnRates()` (constructor and `setConfig`); `Model::learnBase`
reports a tensor's base; JNI reads/reports `flipScale` (absent = 1.0); host `learn` takes a 6th
argument and selftest block 6 checks the default, scaling, 0/NaN → 1 and the clamp. Study (full
table in `docs/TESTING.md` §v1.23.0): on the host's repeating 8-token pattern ×0.5 (evalNll 7.860),
×0.25 (7.987), ×0.125 (8.049) and IMA-SGDAT ×1.0 (8.026) ended below the uniform 8.318, ×1.0
(8.336), IMA-PBF (8.338) and ×4 (8.493) did not, ×16 (9.240) was worse; on the device fresh Quick
run (512 real tokens, uniform 9.329) the 0.5 probe build 481 lowered the total EMA (15.495 →
14.842) and auxiliary losses but not the next-token loss (9.081 → 9.084), with top-1 2.3% (from
3.7%) and unseen NLL 9.183 (from 9.051). So a lower rate learns a tiny repeating pattern on the
host but gives no next-token gain on real text at 512 tokens: the automatic default stays 1.0
(`AutoPrototype.LEARN_SCALE`), the result records `flipScale`, and `readyDetail`/report print
`· learning rate ×<value>` only when it is not 1.0. Kotlin: `vocabMask(256000)` → 0, `lossRange`
uses `normalizeMask`, `unseenSummary` derives the uniform NLL from `evalUniformLabel` via
`idsFromLabel` (label wins, then stored `evalUniformNll`, then `UNIFORM_NLL`), `AutoPrototype`
writes only `evalUniformLabel`. Host tests: 71 (PrototypeTextTest 46), 0 failed, 0 warnings.
Verified on builds 481/482; released as v1.23.0 (release id 498151790, build 482, `531584cf…`,
asset 11,721,840 B).

Done in v1.24.0: the v1.23.0 audit follow-ups. Training tab: `Learning-rate scale (flipScale;
1.0 = original bases)` spinner (1.0×, 0.5×, 0.25×, 0.125×, 2×, 4×) in `buildConfigJson`; the
duplicate `setConfig` in `startTraining` is removed. Experiments: experiment 13 `Learning rate
×1.0 vs ×0.5 vs ×0.25`, `Arm.maskToStream` sets `vocabMaskHi` at run time to the stream's
observed id range + 1 (`Experiments.streamMask` / `streamVocabMask`, valid 2..255,999), arm
summary adds `· loss masked to N ids`. Engine: `Model::setConfig` re-applies the bases only when
the optimizer or `flipScale` changes (new `Model::learnThreshold`; host selftest block 6:
`thetaMoved=yes thetaKept=yes thetaReset=yes check=ok`); 1.0 behavior identical (host `learn 8 1
diode 4096`: lossNext 8.97663, flips 702274, evalNll 8.73243). Kotlin: `PrototypeFormat.
normalizeScale` shared by `rateLabel` and `readyDetail`, `unseenSummary` single-source fallback,
redundant guard removed. Tests: 75 (PrototypeTextTest 50, +4), 0 failed, 0 warnings; `.so`
rebuilt: x86_64 11,233,992 B (sha256 `39f48c72…`), arm64-v8a 12,098,576 B (sha256 `eec76474…`).
Device: build 483 saved result unchanged; Training-tab 0.5× run done in 29 s (EMA 17.2416,
next-token 13.2228, flip rate 3.965e-04, 2.3760 tok/s); experiment 13 on `test.csv_9331.tokens`
(16×16, masked to 11,259 ids): total EMA 15.0296 → 14.5433 → 14.0160, next-token 9.2594 →
9.3235 → 9.3363, top-1 1.6% → 2.3% → 4.3%, flips 1.07e-03 → 5.32e-04 → 2.70e-04, MTP top-1
0.0% (full table: `docs/TESTING.md` §v1.24.0; 0 FATAL). Released as v1.24.0 (release id 498186769,
build 483, `9d60fa86…`, asset 11,726,100 B).

Done in v1.25.0: the v1.24.0 audit follow-ups and the 512-token measurement. Training tab: the
`Learning-rate scale` spinner starts at the rate the native session holds
(`Engine.configJson().flipScale` → `PrototypeFormat.rateChoiceIndex`), so an applied rate
survives a tab switch (device: 0.5× → `Apply config` → tab switch → 0.5×; reset → 1.0× (default)).
`PrototypeFormat` owns the offered rates: `RATE_CHOICES` (1.0, 0.5, 0.25, 0.125, 2.0, 4.0),
`RATE_EXPERIMENT` (1.0, 0.5, 0.25), `RATE_CHOICE_LABELS`, `rateChoiceLabel`, `rateArmLabel`,
`rateChoiceIndex`; `TrainingScreen.SCALE_VALUES`/`SCALE_LABELS` and experiment 13's hard-coded
arm list are removed (spinner labels 2×, 4×). `armSummary` prints `· loss masked to 11,259 ids`
(`vocabLabel`); an arm whose mask is 0 stores `maskError` and prints `· NOT masked (all 256,000
ids: …)`. Experiment 13's note names the quoted Dashboard run (512 tokens, mask 11,262, 32×16).
`unseenSummary` reduced to one `when` expression. `jni.cpp` comment fixed (comment only; `.so`
rebuilt: x86_64 11,234,040 B `74e885ac…`, arm64-v8a 12,098,608 B `05b1ef13…`). Tests: 76
(PrototypeTextTest 51; +1), 0 failed, 0 warnings. Device build 484: experiment 13 at 512 tokens
per arm (32×16, masked to 11,259 ids, 466 s): total 15.2047 → 15.0106 → 14.6814, next 9.0706 →
9.1319 → 9.1955, top-1 3.5% → 3.3% → 5.7%, flips 1.11e-03 → 5.56e-04 → 2.78e-04 (full table:
`docs/TESTING.md` §v1.25.0). Next-token is best at ×1.0 at 512 tokens too, so the automatic
default stays 1.0. Released as v1.25.0 (release id 498216858, build 484, `d56493b3…`, asset
11,727,092 B).

Done in v1.26.0: the v1.25.0 audit code items and the Standard-budget measurement. Experiments:
the chunks field accepts 1..256 chunks (was 1..64), so 128×16 = 2,048 tokens per arm (Standard)
or 256×32 = 8,192 (Long) can run as experiments. `PrototypeFormat.armMaskNote(result)` (new, one
owner for the arm row's mask note: masked / NOT masked with or without `maskError` / empty
without `vocabMaskHi`); `ExperimentsScreen.armSummary` uses it and formats with `Locale.US`;
the stored `maskError` is shortened to "stream unreadable or id range not maskable";
`rateChoiceIndex` uses `minByOrNull` (ties: 3.0 → 2×, 0.375 → 0.5×). Tests: 77 (PrototypeTextTest
52; +1 `armMaskNoteCoversAllArmKinds`), 0 failed, 0 warnings. Device build 485: experiment 13 at
128×16 = 2,048 tokens per arm (masked to 11,259 ids, 1,820 s): total 15.7224 → 15.4197 →
15.4928, next 9.0803 → 8.8233 → 8.9681, top-1 3.3% → 2.3% → 5.7%, flips 1.11e-03 → 5.54e-04 →
2.79e-04 (full table: `docs/TESTING.md` §v1.26.0). At the Standard budget ×0.5 gives the best
next-token loss (0.257 nats below ×1.0, 0.145 below ×0.25) and the lowest total loss with half
the flip rate, but its top-1 is lower (2.3% vs 3.3% at ×1.0); ×0.25 gives the best top-1 (5.7%),
the lowest MTP (7.5488) and a quarter of the flip rate; MTP is highest at ×0.5 (7.6953). The
automatic Dashboard default stays 1.0 in this release. Released as v1.26.0 (release id 498258882,
build 485, `659a9d87…`, asset 11,727,416 B).

Done in v1.27.0: the v1.26.0 audit's top item (apply the Standard-budget learning-rate finding to
the automatic prototype) and three small audit code items. `PrototypeFormat.autoLearnScale(chunks)`
/ `AUTO_STANDARD_CHUNKS = 128` (new, unit-tested) own the rule: 1.0 for Quick (32 chunks) and 0.5
for Standard (128) and Long (512). `AutoPrototype.learnScale(maxChunks)` replaces the fixed
`LEARN_SCALE`; `run()` records the budget's rate in `flipScale` for fresh runs and `Train more`.
The Dashboard budget spinner labels show `· learning rate ×0.5` for Standard and Long and the
card text names the rates. `Engine.liveFlipScale` caches the `flipScale` of the last accepted
`setConfig` (reset to 1.0 by `resetSession()`); `TrainingScreen.build()` reads the cache, so no
blocking `Engine.configJson()` JNI read remains on the UI thread. The Experiments chunks field
hint reads `1..256 chunks`. Tests: 78 (PrototypeTextTest 53; +1
`automaticLearnScaleIsOneForQuickAndHalfForStandardAndLong`), 0 failed, 0 warnings. Device build
486: fresh Quick run (512 tokens, rate 1.0, 184 s) reproduces the earlier Quick numbers (EMA
15.495, next 9.081, MTP 7.515, top-1 3.7%, 3.33 cycles, flips 1.11e-03, unseen 9.051 vs 9.329,
checks 7/7, `proto_1226_021028`, no rate note); fresh Dashboard Standard run (128 chunks, 2,004
tokens of max 2,048, rate ×0.5, 659 s): EMA 15.318, next 8.933, MTP 7.387, top-1 3.0%, MTP top-1
0.1%, 3.30 cycles, flips 5.56e-04, unseen 9.016 (13.01 bits/token) vs 9.329 (ln 11,262), 3.12
tok/s, checks 7/7, `proto_1226_022006` (64.1 MB, weights 32,000,000 B + manifest ok), report
`learning rate ×0.5`, flip rate half of Quick's; vs previous Quick run (different budget):
next −0.148, EMA −0.177, top-1 −0.7%, unseen −0.035. Training-tab spinner: 0.5× → `Apply
config` → tab switch → 0.5×; restored 1.0× (default). 0 FATAL. Released as v1.27.0 (release id
498298161, build 486, `2f9822b5…`, asset 11,728,128 B). Full result: `docs/TESTING.md` §v1.27.0.

Audit pass notes (v1.26.0; docs and two code comments only — the released v1.26.0 APK was not
rebuilt): fixed the ×0.5-vs-×0.25 delta (0.145), the MTP/top-1 wording, the tie-rule comment, the
×0.5 top-1 caveat and the v1.26.0 release body.

Audit pass notes (v1.27.0; SPEC 8, DESIGN 6, CORRECTNESS 7, QUALITY 7; v1.27.1 fixes the
items below): the v1.27.0 docs and release body said the build-486 fresh Quick run reached READY
at T+176 s; the log shows T+184 s (last RUNNING poll T+167 s). The chunks limit was only a
placeholder. The rate-note text was built in two places. `Engine.setConfig` wrote the cache
outside the synchronized native call. Still open from the v1.27.0 audit: the budget facts live
in `AutoPrototype.BUDGETS`, `PrototypeFormat.AUTO_STANDARD_CHUNKS` and `PrototypeReport.budgetName`
(one `Budget(label, chunks, rate)` entry owner is a follow-up); `AutoPrototype.learnScale` is a
one-line wrapper around `PrototypeFormat.autoLearnScale`.

Done in v1.27.1: the v1.27.0 audit follow-ups and the T+184 s correction. Experiments: visible
label `Chunks per arm (1..256), then tokens per chunk` above the chunks row (the placeholder
stays `1..256 chunks`). `PrototypeFormat.rateNote(scale)` (new, tested: "" at 1.0/0/NaN,
` · learning rate ×0.5`, `×0.25`, `×2`, `×0.0625`, `×16`) owns the rate note text;
`PrototypeReport.readyDetail` and the Dashboard budget labels use it. `Engine.setConfig` is
`@Synchronized` and writes `liveFlipScale` under the session read lock with the native call.
Tests: 79 (PrototypeTextTest 54; +1 `rateNoteIsEmptyAtOneAndNamesOtherRates`), 0 failed, 0
warnings, build 487 (3m 25s). Device build 487 (installed over v1.27.0 data): the saved Standard
result reads on build 42 with `learning rate ×0.5` (through `rateNote`); Experiments label
present; budget labels unchanged (Quick plain, Standard/Long `· learning rate ×0.5`); fresh
Quick run (512 tokens, rate 1.0, READY at T+182 s): EMA 15.495, next 9.081, MTP 7.515, top-1
3.7%, MTP top-1 0.0%, 3.33 cycles, flips 1.11e-03, unseen 9.051 vs 9.329, 3.23 tok/s, checks
7/7, `proto_1226_025842`, no rate note, vs previous Standard run next +0.148, EMA +0.177, top-1
+0.7%, unseen +0.035; 0 FATAL. Updater: before `Up to date: v1.27.1 (latest release: v1.27.0)`,
after `Up to date: v1.27.1 (latest release: v1.27.1)`; v1.27.0 release body corrected (T+184 s).
Docs corrected: T+184 s in the v1.27.0 records (README, CHANGELOG, PROJECT_STATUS, TESTING,
DEVELOPMENT_LOG) and the v1.27.0 release body. Released as v1.27.1 (release id 498320407, build
487, `08f0f693…`, asset 11,728,292 B). Full result: `docs/TESTING.md` §v1.27.1.

Open after v1.27.1 (v1.27.0 audit: SPEC 8, DESIGN 6, CORRECTNESS 7, QUALITY 7):
- Single owner for the budget facts: `AutoPrototype.BUDGETS` (label + chunks),
  `PrototypeFormat.AUTO_STANDARD_CHUNKS` (rate threshold) and `PrototypeReport.budgetName`
  (budget name) can drift; a `Budget(label, chunks, rate)` entry list that derives the rate and
  the labels (and a test that reads the real budgets) is the next refactor. `AutoPrototype.
  learnScale` is a one-line wrapper around `PrototypeFormat.autoLearnScale`.
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1 (rate rule
  unchanged; the saved Standard result reads with its rate note and `rateNote` is unit-tested).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0) —
  unit-tested through `PrototypeFormat.armMaskNote` but not triggered on a device; a stream whose
  max id is 0, 1, 255,999 or larger on a device; two concurrent `Engine.setConfig` calls (the
  `@Synchronized` change is by inspection and unit tests only).
- Open notes: split the static experiment definitions from the I/O in `Experiments`
  (`streamMask`, `loadResults`); the other Training-tab settings are still not restored after a
  tab switch (only the rate is); the arm numbers repeat in several docs (canonical table in
  `docs/TESTING.md` §v1.26.0); a Long-size experiment (256×32) was not run; experiments 1–12
  were not re-run on the new library; the `arm64-v8a` library not run; no physical phone.

Done in v1.28.0: the v1.27.0 audit open item "single owner for the budget facts" and a remembered
Training-tab Configuration form. `PrototypeFormat.AUTO_BUDGETS` (`AutoBudget(name, chunks, rate)`:
Quick 32/1.0, Standard 128/0.5, Long 512/0.5), `autoBudget`, `autoBudgetName`, `autoLearnScale`
(rate of the largest budget with chunks ≤ input, else 1.0) and `autoBudgetLabel(b, chunkTokens)`
(`Locale.US` grouping) own the budget names, chunks and rates; `AUTO_STANDARD_CHUNKS` is removed;
`AutoPrototype.BUDGETS` is derived from the table, `PrototypeReport.budgetName` delegates to
`autoBudgetName`, the Dashboard labels are `b.label + rateNote(b.rate)`. New `TrainingForm.kt`
holds the Training-tab Configuration form (option lists, defaults, `clamped`, `toJson`/`fromJson`,
`load`/`save` in `Storage.prefs` key `train_form_json`); `TrainingScreen` restores it in
`build()`, saves it on every change and before a run, notes the behaviour in the card and
`Save as default` toasts `Saved as default`; the rate spinner is not part of the form (it shows
the live session rate from `Engine.liveFlipScale`). Tests: 83 (`TrainingFormTest` 4 new;
`PrototypeTextTest` 54 with `automaticBudgetsOwnNameChunksRateAndRule` replacing
`automaticLearnScaleIsOneForQuickAndHalfForStandardAndLong` and three `autoBudgetLabel` asserts),
0 failed, 0 warnings. Build 488: first run (3m 34s) failed only the new clamp test (the test
expected the wrong checkpoint default index); fixed; rerun 1m 2s. Device build 488 showed the
derived labels lost the thousands separator (`(2048 tokens)`); `autoBudgetLabel` restored
`2,048` / `8,192`. Device build 488: Training form restored after install and relaunch
(`IMA-SGDAT`, `1.0× (default)`, `32`, max `6`, cycles `2`, ckpt `2`, 8 switches on) and the
6 × 32 = 192-token run from that restored form (66 s, `RUN_1226_032715`: IMA-SGDAT, tokens 192,
steps 192, last NLL 13.8263, cycles(last) 1, flips 31,996,640, 64.1 MB, VALID LAYOUT). Build 489
(3m 28s): labels `Quick … (512 tokens)`, `Standard: 128 chunks × 16 tokens (2,048 tokens) ·
learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192 tokens) · learning rate ×0.5`; form
`IMA-SGDAT`, `1.0× (default)`, `32`, max `6`, `2`, `2`, 8 switches on; two switches off saved at
once and kept after a tab switch and a relaunch; defaults restored through the UI (`IMA-Diode`,
`1.0× (default)`, `16`, `4`, `2`, `2`, 8 switches on) and kept after a tab switch; 0 app
crashes; updater before `Up to date: v1.28.0 (latest release: v1.27.1)`, after `Up to date:
v1.28.0 (latest release: v1.28.0)`. Released as v1.28.0 (release id 498352707, build 489,
`6fa6c0e7…`, asset 11,744,636 B; release body corrected in v1.28.1: the run was on build 488).
Full result: `docs/TESTING.md` §v1.28.0.

Open after v1.28.0 (items remaining from the v1.27.0 audit and this round):
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1 or v1.28.0 (rate
  rule unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0) —
  unit-tested through `PrototypeFormat.armMaskNote` but not triggered on a device; a stream whose
  max id is 0, 1, 255,999 or larger on a device; two concurrent `Engine.setConfig` calls (the
  `@Synchronized` change is by inspection and unit tests only); the `Apply config` / `Save as
  default` buttons and the `Saved as default` toast text on build 489 (toasts are not in the UI
  dump); a training run on build 489 itself (the same form code ran 192 tokens on build 488);
  Standard or Long chosen as the saved budget in this round (the dropdown was opened and the
  current Quick entry re-picked, no automatic run was made with this APK).
- Open notes: split the static experiment definitions from the I/O in `Experiments`
  (`streamMask`, `loadResults`); the Training tab's non-Configuration inputs (token file,
  generation prompt/scope/domain/length, checkpoint name) are not saved; the arm numbers repeat
  in several docs (canonical table in `docs/TESTING.md` §v1.26.0); a Long-size experiment
  (256×32) was not run; experiments 1–12 were not re-run on the new library; the `arm64-v8a`
  library not run; no physical phone.

Audit pass notes (v1.28.0; SPEC 8, DESIGN 6, CORRECTNESS 8, QUALITY 7; v1.28.1 fixes the items
below): the device records put the 192-token run under build 489; it ran on build 488 (build 489
changed only the budget label grouping; corrected here, in CHANGELOG, DEVELOPMENT_LOG, TESTING
and the v1.28.0 release body). `TrainingForm.Form` stored spinner indices under value-like names
while the JSON stored domain values, and `TrainingScreen.buildConfigJson()` encoded the engine
config a second time. `Save as default` saved nothing extra once the form auto-saved. `fromJson`
narrowed a negative `maxChunks` to 0 (= all available). The max-chunks field could show one value
while another was saved, and an empty field saved the default 4. `AutoPrototype.Budget` /
`BUDGETS` / `learnScale` duplicated `PrototypeFormat.AUTO_BUDGETS` / `autoLearnScale`. The
cycles and checkpoint spinner save paths and max chunks 0 had not been exercised on a device.

Done in v1.28.1: the v1.28.0 audit follow-ups. `TrainingForm.Form` holds domain values
(`optimizer` name, `chunkTokens`, `maxChunks`, `fixedCycles`, `ckptEvery`); `clamped` falls back
per field; `optimizerIndex` / `chunkTokensIndex` / `cyclesIndex` / `ckptEveryIndex` give the
spinner positions. Saved JSON keys: `optimizer`, `chunkTokens`, `maxChunks`, `fixedCycles`,
`checkpointEvery` and the raw switches `recurrent`, `adaptive`, `engram`, `ngram`, `assoc`, `mtp`,
`acl`, `binaryKv` (the v1.28.0 keys `recurrentEnabled` … are read as a fallback). New
`TrainingForm.configJson(form, flipScale)` is the one builder of the engine config (`optimizer`,
`flipScale`, `recurrentEnabled`, `adaptiveDepth`, `fixedCycles`, `maxCycles`, `engramEnabled`,
gated `engramNgramEnabled` / `engramAssocEnabled`, `mtpEnabled`, `aclEnabled`, `binaryKvCache`);
`TrainingScreen` calls it for `Apply config` and `Start training`. `Reset defaults` replaces
`Save as default`: it shows the defaults in the widgets, saves them and toasts `Defaults
restored`. The max-chunks field saves only a valid number, keeps the last valid count while the
field is empty and writes the clamped count back on `Start training`; a stored negative
`maxChunks` falls back to 4 (not 0). `AutoPrototype.Budget`, `AutoPrototype.BUDGETS` and
`AutoPrototype.learnScale` are removed; the run reads `PrototypeFormat.autoLearnScale(maxChunks)`
and the Dashboard spinners/start read `PrototypeFormat.AUTO_BUDGETS` with `autoBudgetLabel` +
`rateNote`. Tests: 84 (`TrainingFormTest` 5: + `configJsonOwnsTheEngineKeysAndGatingRules`, old-key
and negative-input cases), 0 failed, 0 warnings, build 490 (3m 41s). Device build 490 (installed
over v1.28.0 data): form edited to IMA-PBF, 3 fixed cycles, checkpoint every 8, max 2 chunks —
saved at once and kept after a tab switch and a relaunch; the 2 × 16 = 32-token run from that
restored form wrote `RUN_1226_040757` (IMA-PBF, tokens 32, steps 32, last NLL 13.8354,
cycles(last) 4, flips 4,716,232, 64.1 MB, VALID LAYOUT); max chunks 0 saved and restored after a
tab switch; `Reset defaults` restored `IMA-Diode`, `1.0× (default)`, `16`, `4`, `2`, `2` and all 8
switches, also after a relaunch; `Apply config` did not change the form; Dashboard budget labels
unchanged (`Quick: 32 chunks × 16 tokens (512 tokens)`, `Standard: 128 chunks × 16 tokens (2,048
tokens) · learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192 tokens) · learning rate
×0.5`); 0 app crashes. Updater: before `Up to date: v1.28.1 (latest release: v1.28.0)`; 04:14:13
(37 s after publish) still `latest release: v1.28.0`; 04:15:23 `Up to date: v1.28.1 (latest
release: v1.28.1)`. Released as v1.28.1 (release id 498376258, build 490, `4ac726f1…`, asset
11,744,376 B). Full result: `docs/TESTING.md` §v1.28.1.

Open after v1.28.1 (remaining from the v1.28.0 audit and this round):
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1, v1.28.0 or
  v1.28.1 (rate rule unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0) —
  unit-tested through `PrototypeFormat.armMaskNote` but not triggered on a device; a stream whose
  max id is 0, 1, 255,999 or larger on a device; two concurrent `Engine.setConfig` calls (the
  `@Synchronized` change is by inspection and unit tests only); a run with max chunks 0 (0 = all
  available was saved, restored and tab-switched, not started); the toasts `Defaults restored` /
  `Configuration applied` (toasts are not in the UI dump); a stream with fewer tokens than the
  requested chunks (the engine's short-stream refusal is unchanged); a malformed stored
  `train_form_json` on a device (host tests only).
- Open notes: split the static experiment definitions from the I/O in `Experiments`
  (`streamMask`, `loadResults`); the Training tab's non-Configuration inputs (token file,
  generation prompt/scope/domain/length, checkpoint name) are not saved; the arm numbers repeat
  in several docs (canonical table in `docs/TESTING.md` §v1.26.0); a Long-size experiment
  (256×32) was not run; experiments 1–12 were not re-run on the new library; the `arm64-v8a`
  library not run; no physical phone.

Done in v1.47.2: stream-choice and helper polish from the v1.47.1 audit. `PrototypeFormat.minStreamTokens(chunks, chunkTokens)` = `(chunks.toLong() - 1).coerceAtLeast(0) * chunkTokens + 2` (Long math, so any Int chunk count is safe; 1 or less gives 2; `Int.MIN_VALUE` → 2, `Int.MAX_VALUE` → 34,359,738,338) and the orphaned old `shortStreamError` doc comment above it is removed. `AutoPrototype.findTokenStream` sorts candidates with `compareByDescending { it.modified }.thenBy { if (it.isSaf) 0 else 1 }` (an `isSaf` flag on `Cand`), so the microSD-first tie rule is an explicit sort key. README Automatic-prototype walkthrough step (1) now names the budget-aware rule. `PrototypeTextTest` stays 56 tests (2 new asserts), 177 JVM tests in 24 classes, 0 failed; build 530 (3m 15s, 0 warnings); no Rust/JNI/engine/storage/prefs format change (`ima_core` 0.12.0, libraries 688,008 / 770,216 B, 50 Rust tests on Windows, 51 on Unix). APK 12,535,385 B `284dbeace85ad69cee3c3ac099f8e30d9e11d9975b6790489d893677a939e779`, versionCode 84. Emulator over v1.47.1 data: install Success, versionCode 84 / 1.47.2; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made the new newest stream `[microSD] probe_short.txt_56952.tokens` (324 B, ~81 tokens); Dashboard Custom 16 (field `16`, info `Custom: 16 chunks × 16 tokens (256 tokens)`, no rate note) → READY in 127 s using `input.txt_32010.tokens` (480,812 tokens, microSD; the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 · 2.62 tok/s · 6324 ms/chunk · loss masked to 11,262 of 256,000 ids` (no rate note, ×1.0), EMA 14.693, next 9.364, MTP 6.749, top-1 1.6%, unseen NLL 8.602, checkpoint `proto_1227_023218`, 7/7 checks ✓, `vs previous run (16 chunks)` line, history `#1  12-27 02:34 · 16 chunks · fresh weights` once, report 6,068-char body / 103 lines (`app: 1.47.2 (versionCode 84)`, `budget: 16 chunks`, no rate line), spinner set back to Quick; updater before `latest release: v1.47.1`, attempt 0 (02:39:25) still v1.47.1 (lag), attempt 1 (02:39:51) `latest release: v1.47.2`. Next pass (named by the v1.47.1 audit, not done here): continued runs do not yet prefer the checkpoint's recorded stream, and when no stream fits the run does not fall through to raw/tokenize.

Done in v1.47.1: automatic stream choice and v1.47.0 doc corrections. `PrototypeFormat` adds `minStreamTokens(chunks, chunkTokens)` = `(chunks − 1) × chunkTokens + 2` (one owner, also used by `shortStreamError`) and `pickStream(tokens, need)`: from stream token counts listed newest first, the newest stream with at least `need` tokens; when none has enough, index 0 (the newest stream, so the refusal names it and its counts); −1 for an empty list. `AutoPrototype.findTokenStream(ctx, needTokens)` merges microSD (SAF) and internal `.tokens` streams (positive length, tokens = bytes / 4; SAF first on a `lastModified` tie), sorts newest first and returns the stream at `pickStream` with `need = minStreamTokens(maxChunks, 16)`; a newer stream too short for the budget is skipped when an older stream fits. `autoCustomLabel` computes the rate once. `PrototypeTextTest` 55 → 56 (`automaticStreamChoiceSkipsTooShortNewestStreams`; preset-name asserts for custom counts 32 and 128), 177 JVM tests in 24 classes, 0 failed; focused `PrototypeTextTest` run passed (2m 17s); build 529 (3m 23s, 0 warnings); no Rust/JNI/engine/storage/prefs format change (`ima_core` 0.12.0, libraries 688,008 / 770,216 B, 50 Rust tests on Windows, 51 on Unix). APK 12,534,665 B `1e1a395ebecf5e64a9a945286948b8486fe44e4eccfd43ab913a9cfa28942e2c`, versionCode 83. Emulator over v1.47.0 data: install Success, versionCode 83 / 1.47.1; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made the new newest stream `[microSD] probe_short.txt_87556.tokens` (324 B, ~81 tokens); Dashboard Custom 16 (field `1` → `16`, info `Custom: 16 chunks × 16 tokens (256 tokens)`, no rate note) → READY in 93 s using `input.txt_32010.tokens` (480,812 tokens, microSD; the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 · 3.48 tok/s · 4684 ms/chunk · loss masked to 11,262 of 256,000 ids` (no rate note, ×1.0), EMA 14.693, next 9.364, MTP 6.749, top-1 1.6%, unseen NLL 8.602, checkpoint `proto_1227_020929`, 7/7 checks ✓, `vs previous run (136 chunks)` line, history `#1  12-27 02:10 · 16 chunks · fresh weights` once, report 6,049-char body / 103 lines (`app: 1.47.1 (versionCode 83)`, `budget: 16 chunks`, no rate line), spinner set back to Quick; updater before `latest release: v1.47.0`, after attempt 0 (02:17:23) `latest release: v1.47.1`. v1.47.0 docs corrected: doubled history count named since v1.15.0 (host test since v1.16.0), naming rule qualified (custom counts 32/128/512 use the preset names Quick/Standard/Long; other counts show `N chunks`), README measured row no longer repeats "installed over v1.46.1 data", status page repeated "0 crash lines" and nested updater time fixed, features row `×1.0` typo fixed and the prototype row lists Custom; the v1.47.0 release body is patched the same way.

Done in v1.47.0: Custom budget for the Automatic prototype. `PrototypeFormat` has `CUSTOM_CHUNKS_MIN` (1), `CUSTOM_CHUNKS_MAX` (4096), `CUSTOM_CHUNKS_DEFAULT` (1024), `clampCustomChunks(chunks)` and `autoCustomLabel(chunks, chunkTokens)` (`Custom: 136 chunks × 16 tokens (2,176 tokens) · learning rate ×0.5`; chunk counts not grouped, the token total grouped; rate note from `autoLearnScale`: none below 128 chunks, ×0.5 from 128 chunks up); `AUTO_BUDGETS` stays the three presets. `PrototypePrefs` adds `proto_custom_chunks` (`customChunks`/`setCustomChunks`, clamped 1..4,096) and accepts budget index 0..3 (Custom = `AUTO_BUDGETS.size`). Dashboard: the budget spinner has the fourth item `Custom budget (set chunks below)`; a field row (shown only while Custom is selected) saves each valid number, keeps the last valid count during an empty or partial edit, shows the info line and writes the clamped value back on Start (`budgetChunks()`, used by `Start` and `Train more`). Custom runs use the preset rate rule (`flipScale` from `autoLearnScale`); a custom count other than 32, 128 or 512 is shown as `N chunks` in history, detail, report and the vs-previous line; `PrototypeReport.formatHistory` prints an unnamed budget once (`64 chunks`, not `64 chunks 64 chunks`). `PrototypeTextTest` 54 → 55 (`customBudgetLimitsLabelAndRateRule`), 176 JVM tests in 24 classes, 0 failed; build 528 (2m 42s, 0 warnings); no Rust/JNI/engine/storage/prefs format change (`ima_core` 0.12.0, libraries 688,008 / 770,216 B, 50 Rust tests on Windows, 51 on Unix). APK 12,532,897 B `4fddccd9cc3938a9ba2bb80736611a129f7285d06fad68076ebab5c05a09bcb3`, versionCode 82. Emulator over v1.46.1 data: Dashboard starts with Quick and no Custom row; dropdown lists Quick/Standard/Long/`Custom budget (set chunks below)`; Custom showed field `1024` and `Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5`; typed 128 → `… (2,048 tokens) · learning rate ×0.5`, 0 → field 0 and line `Custom: 1 chunks × 16 tokens (16 tokens)`, 5000 → field 5000 and line `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, 24 → `Custom: 24 chunks × 16 tokens (384 tokens)` (no note); Settings → Dashboard kept Custom, field `24` and line; Quick hid the row, Custom showed it again; Custom 136: first Start refused on the 86-token probe stream (`The token stream ima_probe.txt_57363.tokens has only 86 tokens left from token 0; the 136-chunk budget needs at least 2,162 tokens. …`), then Training `Tokenize raw file…` → `[microSD] input.txt_32010.tokens` (1.8 MB, ~480,812 tokens) and Start → READY in 805 s: `budget: 136 chunks`, `start: fresh weights (same deterministic start every run)`, `training: 136 chunks · 2,117 tokens of max 2,176 (chunks stop at EOS) · 2.73 tok/s · 5714 ms/chunk · loss masked to 11,262 of 256,000 ids · learning rate ×0.5`, `loss: EMA 15.009 · next-token 8.901 · MTP 6.704`, top-1 6.0%, `unseen: NLL 8.826 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_004128`, 7/7 checks ✓ (`training: 136 / 136 chunks`), history `#1  12-27 00:54 · 136 chunks · fresh weights / 2,117 tokens · EMA 15.009 · next 8.901 · top-1 6.0% · eval 8.826 / 2.73 tok/s · proto_1227_004128 · loss masked to 11,262 ids`; report dialog `Automatic prototype report` 5,750-char body, 102 lines (`app: 1.47.0 (versionCode 82) · package com.iqmax.ima`, `budget: 136 chunks`, training line with ` · learning rate ×0.5`); spinner set back to Quick; 0 crash lines; updater before `latest release: v1.46.1`, after attempt 1 (01:05:45) `Up to date: v1.47.0 (latest release: v1.47.0). / Last check: 2026-12-27 01:05:45`; 0 crash lines; now.

Done in v1.46.1: experiment report audit fixes. `ExperimentReport.runBlock` prints `   config: <config>` under an arm's two metric lines when the arm saved its engine config (finished arms with a non-empty `config` string only; `Experiments.run` stores the config JSON of every arm). `body(results)` collects the JSON object entries first: non-object entries are skipped and count neither as runs nor toward the cap; an array without objects reads `No recorded experiments. Run one on the Experiments tab first.`; counts and printed blocks always agree. `REPORT_MAX` (12) is now also used by the Experiments card list (`ExperimentsScreen.showResults`); `report(ctx)` calls `Experiments.loadResults` directly (fail-safe; the redundant `runCatching` is removed). New `ReportEnv.kt` (29 lines): `app(ctx)` and `device()` build the `app:`/`device:` header values for both `ExperimentReport.report` and `PrototypeReport.report` (prototype report text unchanged); the header format stays in `ExperimentReport.header`. `ExperimentReportTest` 9 → 12 tests (saved config line only when present; non-object arm entries skipped; non-object run entries not counted, empty-result and 13-run cap cases), 175 JVM tests in 24 classes, 0 failed. Build 527 (5m 5s, 0 warnings); no Rust/JNI/engine/storage/prefs change (`ima_core` 0.12.0, libraries 688,008 / 770,216 B, 50 Rust tests on Windows, 51 on Unix). APK 12,529,805 B `ea7c654de6e6509c07a5782653a854f39629d52a94c13f2d0c39844a641c3253`, versionCode 81. Emulator over v1.46.0 data: Experiments `Report (view, copy, share)` opened the `Experiment report` dialog (8,661-character body, 62 lines: `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, 12 arm lines and 12 `   config:` lines), `COPY` dismissed it; Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body, 103 lines, `app: 1.46.1 (versionCode 81)`), 0 crash lines; updater before `latest release: v1.46.0`, after attempt 1 (00:12:43) `Up to date: v1.46.1 (latest release: v1.46.1). / Last check: 2026-12-27 00:12:43`; 0 crash lines; now. Docs corrected: `logs/results.json` → `experiments/results.json` in `CHANGELOG.md` and `FEATURES.md`, the garbled Share sentence of the v1.46.0 changelog entry, the stale test comment; README source list names `ExperimentDefs.kt`, `ExperimentForm.kt`, `ExperimentReport.kt`, `ReportEnv.kt`.

Done in v1.46.0: experiment report (Experiments tab). New `ExperimentReport.kt` (118 lines): `report(ctx)` = header (`IMA Trainer — experiment report`, app, device, generated) + `body(results)` (newest first: newest 12 runs, `newest 12 of N runs` when older runs exist, `No recorded experiments. Run one on the Experiments tab first.` when empty), `runBlock` (`#id title · time · status`, `question:`, `error:`, `setup:` chunks × tokens and files A/B, one arm summary per arm, `note:`) and `armSummary` moved from `ExperimentsScreen` (one formatter for the card row and the report; empty arm `no data`, failed arm `error <text>`, else the two-line metrics block plus `PrototypeFormat.armMaskNote`). The Recorded results card has a `Report (view, copy, share)` button; the dialog is the new shared `MainActivity.textReportDialog` in `Ui.kt` (Copy / Share / Close), now also used by the automatic prototype report with unchanged title, clipboard label, share subject and toasts (`DashboardScreen.kt` 571 → 542 lines, `ExperimentsScreen.kt` 306 → 252 lines, `Ui.kt` 338 → 373 lines). New `ExperimentReportTest` 9 tests (header, empty body, newest-first order, newest-12 cap, run block line order and defaults, arm summary cases, every-arm output); 172 JVM tests in 24 classes, 0 failed. Build 526 (3m 49s, 0 warnings); no Rust, JNI, engine, model, storage or prefs change (`ima_core` 0.12.0, libraries 688,008 / 770,216 B, 50 Rust tests on Windows, 51 on Unix). APK 12,529,885 B `da6447a51d7d860642429bd2e92f2f6ed1ce642e4a204518666c3facc61561fc`, versionCode 80. Emulator: install over v1.45.1 data, Experiments `Report (view, copy, share)` opened the report dialog (5,486-character body: `app: 1.46.0 (versionCode 80) · package com.iqmax.ima`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, #12 and three #13 runs, 12 arm lines; buttons `SHARE` / `CLOSE` / `COPY`), `COPY` dismissed it, Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body), 0 crash lines; updater before `latest release: v1.45.1`, after attempt 1 (23:46:39) `Up to date: v1.46.0 (latest release: v1.46.0). / Last check: 2026-12-26 23:46:39`; 0 crash lines; now. `results.json` is still never trimmed: the card and the report show the newest 12.

Done in v1.45.1: Rust core cleanup (step 4f). New `appcore/src/jsonfields.rs` (245 lines): the generic org.json 20240303 field readers `opt_int`, `opt_long`, `opt_bool` and `opt_string` moved there from `forms.rs` and `hf.rs` without rule changes; `decimal_low_ex(text, string_value, bits)` became the const-generic `decimal_low::<BITS>(text, string_value)`; 2 unit tests. `forms.rs` 1,230 → 1,068 lines, `hf.rs` 340 → 331 lines (imports updated; `hfmeta.rs` imports `opt_string` from `jsonfields`), Rust core 5,240 lines in 12 files, no behavior change (`CoreFormsTest` 8 tests pass). `streamidentity.rs` (248 lines): `to_json(&Identity)` uses `Identity::tokens()`, `VERSION` / `NAME_MAX` / `SHA_LEN` are private, the test helper builds maps without duplicate keys and the tests use `assert!`; new `duplicate_keys_keep_the_last_value` and the object-as-`name` sorted-key assertion; 4 Rust tests (was 3). `bridge.rs` calls `to_json(&id)`; JNI names and parameters unchanged (54 exports). `ima_core` 0.12.0 (crate API only), `CoreNative.kt` doc example 0.12.0, versionCode 79. 50 Rust tests on Windows (51 on Unix), 163 JVM tests in 23 classes, 0 failed. Build 525 (5m 7s, 0 warnings), libraries 688,008 / 770,216 B (54 exports each), APK 12,525,469 B `d2b1bd2800549e22a21114402c6c185819e30a292e146a8233a10f9e1ebaa264`. Emulator: install over v1.45.0 data, subtitle `ima_core 0.12.0 (Rust)`, Checkpoints cards still show the stream identity from the core, 0 crash lines; updater before `latest release: v1.45.0`, after attempt 1 (23:14:55) `Up to date: v1.45.1 (latest release: v1.45.1). / Last check: 2026-12-26 23:14:55`; 0 crash lines; now `latest release: v1.45.1`; release id `499279436`. The prefs glue (`PrefsJson` load/save, `PrototypePrefs` primitives) stays Kotlin: SharedPreferences calls without JSON or rule logic. `RUST_MIGRATION.md` also corrects the v1.45.0 library size note (686,544 / 770,400 B).

Done in v1.45.0: Rust migration step 4e (token-stream sidecar `stream.json` in the core). New `appcore/src/streamidentity.rs` (226 lines): `parse(text) -> Option<Identity>` (JSON object with `version` 1 via `optInt`, `name` via `optString` non-empty and at most 200 UTF-16 units, `bytes` at least 0, `tokens` equal to `bytes / 4`, `sha256` 64 lowercase hex digits), `to_json(name, bytes, sha256) -> String` (fields as given) and `fields` (`String[3]`); 3 Rust tests. `forms.rs`: `decimal_int_ex` generalized to `decimal_low_ex(text, string_value, bits)` (32 or 64 bits) and the shared `opt_long` added; form behavior unchanged (`CoreFormsTest` 8 tests). 2 new JNI exports (54 in total): `nativeStreamIdentityParse(text) -> String[3]` (null when invalid) and `nativeStreamIdentityJson(name, bytes, sha256) -> String`. `CoreNative.kt`: fail-safe wrappers `streamIdentityParse`, `streamIdentityJson`, KDoc example `ima_core 0.11.0 (Rust)`. `StreamIdentity.kt` (84 lines): `parse` and `toJson` call the core, `org.json` import removed; data class, `short()`, `read`, `write` and `hash*` unchanged. `StreamIdentityTest` 7 tests (the 6 v1.19.0 tests unchanged plus `oddFieldTypesFollowTheCoreRules`); 163 JVM tests in 23 classes, 47 Rust tests on Windows (48 on Unix). Host-JNI parity probe with org.json 20240303 (temporary Java file, not in the repo): 60,048 parse checks + 2,000 `toJson` checks, 0 differences (1,818 parse checks accepted an identity). Build 524 (3m 28s, 0 warnings, 163 tests), `ima_core` 0.11.0, libraries 686,544 / 770,400 B (54 exports each), APK 12,523,361 B `9f1c49e5d4923a00b17406ec03f0f36210a8e2e5185201318243ab7a36f01fc8`, versionCode 78; emulator: install over v1.44.0 data, subtitle `ima_core 0.11.0 (Rust)`, Checkpoints cards show the stream identity from the core (`stream: …` / `not recorded`), 0 crash lines; updater before `latest release: v1.44.0`, after attempt 1 (22:46:14) `Up to date: v1.45.0 (latest release: v1.45.0). / Last check: 2026-12-26 22:46:14`; 0 crash lines; now `latest release: v1.45.0`; release id `499260306`.

Done in v1.44.0: Rust migration step 4d (spinner index restore in the core). New `appcore/src/restoreindex.rs` (87 lines): `restore_index(keys: &[String], prev_key: Option<&str>, prev_pos: i64) -> usize`; an empty list gives 0; the first key equal to `prev_key` wins in list order (`None` never searches, an empty key is a key); else `prev_pos` clamped to `0..=len-1`; 3 Rust tests. 1 new JNI export (52 in total): `nativeRestoreIndex(keys, prevKey, prevPos) -> Int` (a null `prevKey` skips the key search). `CoreNative.kt`: fail-safe wrapper `restoreIndex` (0 on failure or an out-of-range result), KDoc example `ima_core 0.10.0 (Rust)`. `RestoreIndex.kt` (20 lines) is a thin wrapper: maps the items to their keys once and calls the core; `TrainingScreen`, `VocabularyScreen` and `ExperimentsScreen` unchanged. `RestoreIndexTest` 7 tests (the 4 v1.29.1 tests unchanged plus `duplicateAndEmptyKeysPickTheFirstMatch`, `extremePositionsAndSingleItemListsStayInRange`, `keysMatchExactlyAcrossUnicodeCaseAndDigits`); 162 JVM tests in 23 classes, 44 Rust tests on Windows (45 on Unix). Host-JNI parity probe (temporary Java translation of the old rule, not in the repo): 300,016 checks (16 hand cases + 300,000 random cases), 0 differences. Build 523 (3m 32s, 0 warnings, 162 tests), `ima_core` 0.10.0, libraries 679,736 / 761,568 B (52 exports each), APK 12,520,089 B `6d911c7e0bbc50d023b57c3ef4b76468688478a97cb8c691caaa2a0bf558974f`, versionCode 77; emulator: install over v1.43.1 data, subtitle `ima_core 0.10.0 (Rust)`, restored Datasets inspection card intact (Configs (4), Splits (3)), file row `wikitext-2-v1/validation-00000-of-00001.parquet … · wikitext-2-v1/validation`, download status `Download finished: 1/1 files verified → microSD (SDCARD).`, manifest entries with `[wikitext-2-v1/validation]` / `[default/test]` labels from the core, 0 crash lines; updater before `latest release: v1.43.1`, after attempt 1 (22:06:28) `Up to date: v1.44.0 (latest release: v1.44.0). / Last check: 2026-12-26 22:06:28`; 0 crash lines `latest release: v1.44.0`; release id `499234873`.

Done in v1.43.1: audit fixes for step 4c. `appcore/src/configsplit.rs` (491 lines): `glob_match` dynamic-programming matcher (O(tokens × characters), no recursion, no backtracking) replaces the recursive matcher; the unused `Index` type is removed (`resolve(configs, splits, patterns, path)` is the single entry point and compiles the globs for the call); `starts_with_split` replaces the per-candidate `format!` allocations; `compile_glob` walks the characters once; module doc states the one deliberate difference from the old Kotlin code: a literal non-BMP character in a card glob matches that character as one character (the old `Regex.escape` quoted each UTF-16 half, so such a glob never matched; literal count stays in UTF-16 code units); new Rust test `non_bmp_literals_and_many_stars` (4 Rust tests in the module, 41 Rust tests on Windows, 42 on Unix). `ima_core` 0.9.1; libraries rebuilt 678,952 / 760,640 B (51 exports each); APK 12,519,197 B `70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`, versionCode 76, build 522 (3m 9s, 0 warnings, 159 JVM tests; `ConfigSplitIndexTest` 12 unchanged). Parity probe (temporary, not in the repo; 7 non-BMP cases added): `checks=219929 diffs=0 deliberateNonBmp=4 of 7 unexpected=0`. `CoreNative.kt` KDoc example `ima_core 0.9.1 (Rust)` (no Kotlin logic change). Docs: `docs/ARCHITECTURE.md` layout line and Datasets note now say `ConfigSplitIndex` wraps the Rust core, wrapper list includes the five config/split wrappers, configsplit bullet and `ima_core` 0.9.1 / sizes updated; README bullet and counts; RUST_MIGRATION Step 4c final text and the double period fixed; v1.43.0 release note correction line. Emulator: install over v1.43.0 data, `ima_core 0.9.1 (Rust)`, restored Datasets card intact, file row tag `· wikitext-2-v1/validation`, download `Download finished: 1/1 files verified → microSD (SDCARD).`, manifest labels `[default/test]`, `[default/train]`, `[config/split unknown]`, 0 crash lines; updater before `latest release: v1.43.0`, after attempt 1 (21:42:05) `Up to date: v1.43.1 (latest release: v1.43.1). / Last check: 2026-12-26 21:42:05`; 0 crash lines `latest release: v1.43.1`; release id `499219337`.

Done in v1.43.0: Rust migration step 4c (dataset config/split resolution in the core). New `appcore/src/configsplit.rs` (481 lines): `Pattern`, `patterns_from_fields`, `normalize` (empty names dropped, duplicates keep the first position), `fixed_fields` (`[config count, configs…, split count, splits…]`), `is_data_name`, `label`, `tag`, `Index::new` / `resolve` and `resolve(...)`; card globs `*` (`[^/]*`), `**` (`.*` without DOTALL: no line terminator) and `?` (`[^/]`) matched as tokens (no regex crate, no new dependency), all other characters literal; the most literal characters win (UTF-16 code units; a tie keeps the earlier pattern); split from the data-file name prefix or a split folder; config from a folder or the only config; 3 Rust tests. 5 new JNI exports (51 in total): `nativeConfigSplitFixed`, `nativeConfigSplitResolve` (`String[2]` = config, split), `nativeConfigSplitLabel`, `nativeConfigSplitTag` and `nativeConfigSplitIsDataName`. `CoreNative.kt`: fail-safe wrappers `configSplitFixed`, `configSplitResolve`, `configSplitLabel`, `configSplitTag`, `configSplitIsDataName`. `ConfigSplit.kt` (87 lines) is a thin wrapper (`configs`/`splits` from `configSplitFixed` through the fail-safe `parseConfigSplitFixed`; flat pattern triples; `isDataName`, `label`, `tag` delegate); `Datasets.configSplitIndex` and `DatasetsScreen` unchanged. `ConfigSplitIndexTest` 12 tests (the 9 v1.11.0 tests unchanged plus `normalizedListsAndFixedFieldsComeFromTheCore`, `tieAndEdgeRulesComeFromTheCore`, `dataNameEdgeRulesComeFromTheCore`); 159 JVM tests in 23 classes, 40 Rust tests on Windows (41 on Unix). Host-JNI parity probe (temporary Java translation of the old Kotlin rules with Java regex globs, not in the repo): 219,926 checks (40,000 random cases + hand cases), 0 differences. Build 521 (4m 24s, 0 warnings, 159 tests), `ima_core` 0.9.0, libraries 678,664 / 759,896 B (51 exports each), APK 12,518,265 B `4a2218ff…9dc541a`, versionCode 75; emulator: install over v1.42.1 data, subtitle `ima_core 0.9.0 (Rust)`, restored Datasets inspection card intact (Configs (4), Splits (3)), file row `wikitext-2-v1/validation-00000-of-00001.parquet … · wikitext-2-v1/validation` (tag from the core), download status `Download finished: 1/1 files verified → microSD (SDCARD).`, manifest entries with `[wikitext-2-v1/validation]` / `[default/test]` labels from the core, 0 crash lines; updater before `latest release: v1.42.1`, after attempt 0 (21:10:28) `Up to date: v1.43.0 (latest release: v1.43.0). / Last check: 2026-12-26 21:10:28`; 0 crash lines `latest release: v1.43.0`; release id `499199654`. No second audit (one audit per round).

Done in v1.42.1: audit fixes for step 4b. `Ui.fmtBytes` uses `Locale.US` (before, `String.format` without a locale printed `,` on decimal-comma locales, while the core `fmt_bytes` always uses `.`); `DownloadTextTest.byteSizesIgnoreTheDefaultLocale` sets `Locale.GERMANY`, checks `fmtBytes` (`1.1 MB`, `200.0 KB`, `1.50 GB`) and `DownloadText.progress` through the core (`0 B / 1.1 MB`, `1.50 GB / 200.0 KB`), and restores the default locale; `DownloadTextTest` 4 tests, 156 JVM tests in 23 classes. KDoc: `DownloadText.kt` keeps the throttled-progress sentence, `CoreNative.kt` example `ima_core 0.8.0 (Rust)`. Docs: README layout adds `src/forms.rs`, `src/download.rs`, `tools/FormsBench.java`; duplicated words fixed in the v1.42.0 record ("updater updater", "restored Datasets card" twice) and the v1.41.1 record ("Updater: Updater:"); `docs/RUST_MIGRATION.md` "Next" lines updated. No Rust change (`ima_core` 0.8.0, 46 exports, libraries 651,384 / 729,880 B unchanged); build 520 (3m 35s, 0 warnings, 156 tests), APK 12,480,481 B `ab7b4875…50514842d`, versionCode 74; emulator: install over v1.42.0 data, subtitle `ima_core 0.8.0 (Rust)`, restored Datasets inspection card intact, install Success; `dumpsys package` versionCode 74 / versionName 1.42.1; Hardware subtitle `Computed by the Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact (Revision `b08601e0…`, license `["cc-by-sa-3.0","gfdl"]`, gated false, last modified `2024-01-04T16:49:18.000Z`, Configs (4), Splits (3)); selected `wikitext-2-v1/validation-00000-of-00001.parquet  603.3 KB  [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`) and tapped `Download selected`: transfer status `Download finished: 1/1 files verified → microSD (SDCARD).` (built by `DownloadText.finished` in the core), manifest `5 verified files · 2.9 MB · 0 duplicates` (the progress line was not captured), 0 crash lines; updater before `latest release: v1.42.0`, attempt 0 (20:40:21) still v1.42.0 (publish lag), attempt 1 (20:40:49) `latest release: v1.42.1`; release id `499180363`. No second audit (one audit per round).

Done in v1.42.0: Rust migration step 4b (Datasets download status lines in the core). New `appcore/src/download.rs`: `IDLE` = `"Idle."`, `BUSY` = `"A download is already running"`, `begin(files, target)`, `progress(index, files, target, path, have, total)` (uses the shared `fmt_bytes`), `failed(path, error)`, `finished(ok, files, target)`; the exact texts of `DownloadText` (v1.33.0); counts, Unicode and newlines pass through unchanged; 2 Rust tests. 5 new JNI exports (46 in total): `nativeDownloadBegin`, `nativeDownloadProgress`, `nativeDownloadFailed`, `nativeDownloadFinished` (text) and `nativeDownloadFixed` (`String[2]` = idle, busy). `CoreNative.kt`: fail-safe wrappers `downloadBegin`, `downloadProgress`, `downloadFailed`, `downloadFinished` (`""` on failure) and `downloadFixed` (empty list on failure). `DownloadText.kt` is a thin wrapper (`IDLE`/`BUSY` read lazily from the core; the four functions delegate); `DatasetsScreen` unchanged. `DownloadTextTest` 3 tests (the two v1.33.0 tests unchanged plus `byteUnitsAndFixedLinesComeFromTheCore`: flat fixed list, unit boundaries against `fmtBytes`, literal `1.00 GB / 1.0 KB`, Unicode/emoji/newline pass-through, zero count); 155 JVM tests in 23 classes, 37 Rust tests on Windows (38 on Unix). Build 519 (4m 43s, 0 warnings, 155 tests), `ima_core` 0.8.0, libraries 651,384 / 729,880 B (46 exports each), APK 12,480,461 B `ef2af695…08b6951e`, versionCode 73; emulator: install over v1.41.1 data, subtitle `ima_core 0.8.0 (Rust)`, restored Datasets card, selected `wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`) and tapped `Download selected`: transfer status `Download finished: 1/1 files verified → microSD (SDCARD).` (built by `DownloadText.finished` in the core), manifest `5 verified files · 2.9 MB · 0 duplicates` (the progress line was too fast to capture), 0 crash lines; updater before `latest release: v1.41.1` (20:11:49), after publish attempt 0 (20:14:50) still v1.41.1 (lag), attempt 1 (20:15:19) `latest release: v1.42.0`. No behavior change; stored data, prefs keys and the engine interface are unchanged. No new benchmark (the four status lines are text formatting far below one progress tick; the step is for one core in Rust).

Done in v1.41.1: audit fixes for step 4a. `CoreMetaTest.metaFromFieldsIsFailSafeOnShortAndOddLists` calls `Datasets.metaFromFields` directly (0..5 fields -> `Meta(ok = false, error = "parse error")`; header only -> ok with defaults; non-numeric downloads/counts -> 0; negative counts -> 0; a huge count (`999999999`) capped to the list size; truncated config-file triples and an extra tail field never throw), `CoreMetaTest` 5 tests / 154 JVM tests in 23 classes; `Datasets.metaFromFields` KDoc made exact (a list truncated before a count slot reads that slot as an item, safe and bounded); `hfmeta::meta_fields` preallocates `9 + configs + splits + 3 * config_files` instead of `16 + ... + 4 * config_files` (same output, `ima_core` 0.7.1, libraries 645,056 / 722,944 B, 41 exports each); README install section and Releases table (`dist/IMA-Trainer-1.41.1.apk`, version 1.41.1 / versionCode 72, v1.41.0 row, 154 tests, `hfmeta.rs` description), CHANGELOG intro dates, bench run counts (pure Rust 3 + 15, Java 4 + 7), speed wording, 85-byte splits note, `docs/ARCHITECTURE.md` JNI timeline (`nativeMetaJson` v1.38.0, `nativeMetaFields` v1.41.0); build 518 (4m 59s, 0 warnings, 154 tests), APK 12,473,897 B `14405f8f…d3a2fa02`, emulator check and updater check as above; release id `499147384`, asset `IMA-Trainer-1.41.1.apk` 12,473,897 B. No behavior change; benches not re-run. No second audit (one audit per round).

Done in v1.41.0: Rust migration step 4a (dataset metadata read in the core). `appcore/src/hfmeta.rs`: `ConfigFile` and `Meta` structs; `meta(id, body, splits_body) -> Option<Meta>` replaces `meta_json -> String` (rules unchanged: served names first, card names fill gaps, `configs[].data_files[]` patterns, `dataset_info`, license fallback `(not declared in cardData)`, `sha` fallback `lastModified`, `gated` default `"false"`, 32-bit `downloads`, strict serde_json, invalid splits ignored, invalid metadata body → `None`); `meta_fields(&Meta) -> Vec<String>` flat JNI form (header 6 fields, then count + items for configs, splits, config files as config/split/path triples); `nativeMetaFields` replaces `nativeMetaJson` (41 exports). Kotlin: `CoreNative.metaFields` fail-safe; `Datasets.Meta` data class (`ok`, `error`, `id`, `sha`, `license`, `gated="false"`, `lastModified`, `downloads`, `configs`, `splits`, `configFiles: List<ConfigFile>`); `fetchMeta` and `metaFromBodies` return `Meta`; `metaFromFields` (fewer than 6 fields → `Meta(ok=false, error="parse error")`; short/odd lists never throw; counts capped to the list size); `configSplitIndex(Meta)`, `DatasetSummary.metaOf(id, Meta)`, `DatasetsScreen` and `Auto.downloadDefault` use the typed fields; the metadata JSON text and its `JSONObject(text)` read are gone. Tests: `CoreMetaTest` 4 tests (`metaFieldsPinTheFlatJniLayout` pins the flat JNI layout, empty result and zero counts; typed `metaView(Meta)` against the org.json oracle), `DatasetSummaryTest` uses `Datasets.Meta`, Rust `hfmeta.rs` tests on `Meta`/`meta_fields` (flat 30-field layout, empty fields, invalid bodies). Checks: `cargo test --release --offline --locked` 35 passed on Windows (36 on Unix), 0 warnings; build 517 `:app:testDebugUnitTest :app:assembleRelease` BUILD SUCCESSFUL in 4m 34s, 0 warnings, 153 JVM tests in 23 classes, 0 failed; `ima_core` 0.7.0, libraries 645,056 / 722,928 B (41 exports), APK 12,473,901 B `1d324407…27d0a2` (versionCode 71, cert unchanged); bench: same field digests as v1.38.0; emulator (API 37 x86_64 over v1.40.1 data): install Success, `ima_core 0.7.0 (Rust)`, `Salesforce/wikitext` metadata card (4 configs, 3 splits), file rows with config/split tags, saved inspection restored, updater before `latest release: v1.40.1` and after `v1.41.0`, 0 crash lines. Open notes: `hfmeta`/`Datasets` no longer carry metadata JSON text; the Automatic prototype download path was not re-run on the emulator; no phone benchmark.

Done in v1.40.1: audit fixes for step 3d. `forms.rs`: `decimal_int_ex(text, string_value)` adds the probed org.json 20240303 string-to-number rules (plain integer strings must be `-?(0|[1-9][0-9]*)`; strings with `.`/exponent are decimals with leading zeros and trailing dot allowed; a decimal scale beyond an `i32` retries `Double`: huge negative exponent → 0, huge positive → fallback, zero mantissa → 0); 35 new pinned string assertions, 32 new `CoreFormsTest` corpus bodies. `CoreFormsTest`: v1.39.1 clamp bodies inlined as `old*Clamped` (oracle no longer calls the new `clamped`); new `kotlinChoiceListsAndDefaultsArePinnedByTheCore` pins every Kotlin spinner value and default against the core (8 tests, 152 JVM tests in 23 classes; the first run failed one wrong expectation of the new test: `VocabularyForm.clamped(sampleIndex = size)` clamps to `size - 1`). Docs corrections: "strict JSON-number check" and overstated oracle wording removed from README/ARCHITECTURE/RUST_MIGRATION/TESTING/FEATURES; the stale top row here (144 tests, build 514) replaced. `ima_core` 0.6.1, libraries 649,848 / 726,320 B (41 exports), APK 12,469,809 B `04fa17d1…255dab7`, versionCode 70, build 516 (1m 27s incremental, 0 warnings; 35 Rust tests on Windows / 36 Unix, 152 JVM tests). Emulator: install over v1.40.0 data, `ima_core 0.6.1 (Rust)`, stored forms load, Training max chunks 4 → 6 survives tab switch and relaunch (restored 4), updater before `latest release: v1.40.0` (18:49:10), after attempt 0 lagged (18:51:17), attempt 1 `latest release: v1.40.1` (18:51:44), 0 crash lines; release 499110033, body PATCHed with the updater line. Benchmarks not re-run (JSON-number and stored-form paths unchanged). Not checked: arm64 device, phone benchmark, gated-access path.

Done in v1.40.0: Rust-first migration step 3d (saved screen-form JSON). New `appcore/src/forms.rs` (1,142 lines): `DatasetsForm`, `TrainingForm` (stored form and `training_config_json` = the engine config keys with `engramNgramEnabled = engram && ngram`, `engramAssocEnabled = engram && ngram && assoc`), `TrainingExtras`, `VocabularyForm`, `ExperimentForm`; clamps, defaults and the old org.json 20240303 field rules (probed against the real jar); 11 new JNI functions (41 total); `CoreNative.kt` fail-safe wrappers; the five Kotlin form objects keep their data classes, constants, spinner helpers and prefs glue, `clamped` = `fromJson(toJson())`, `PrefsJson.str` removed. `serde_json` enables `arbitrary_precision` (exact decimal text: `1e30` → 1073741824, `1e32` → 0); new `hf::parse_finite` keeps the old finite-number rule of hf/hfmeta/prefs. Deliberate differences: strict JSON; duplicate keys keep the last value (org.json throws). 8 Rust tests in `forms.rs` (35 Windows / 36 Unix), `CoreFormsTest` 7 tests (v1.39.1 org.json code as oracle), 151 JVM tests in 23 classes, `ima_core` 0.6.0, libraries 649,176 / 725,616 B (41 exports), APK 12,468,985 B `5b3eca7c…daa1a0`, build 515 (10m 32s test run, 0 warnings). Bench one session mean/best Java org.json 1.649/0.901 ms → pure Rust 0.067/0.058 ms → JNI 0.582/0.282 ms (16 calls per run), digest `159e8f75…7b509c` equal in `FormsBench.java`, `bench.rs` and `CoreBench.java -Dima.forms=1`. Emulator: install over v1.39.1 data, `ima_core 0.6.0 (Rust)`, stored forms load through the core, saved form JSON survives tab switches and a relaunch (Training max chunks and n-gram switch, Vocabulary spinner, Experiments chunks, Datasets query), updater before `latest release: v1.39.1`, after attempt 1 `latest release: v1.40.0`, 0 crash lines; release 499081414, body PATCHed with the updater line. Not checked: arm64 device, phone benchmark, gated-access path.

Done in v1.39.1: audit fixes for Rust core step 3c. `prefs::results_from_search` maps
`hfmeta::search_rows(body)` (the display-row parser: id as JSON text when not a string, counts
through the 64-bit reader with numeric strings, a non-object stops the page) and clamps each
`i64` count through a double to 0..1,000,000,000 (the old `intOf` on the `Long`), then applies
`results_clamped`: one owner for search rows, and the v1.38.1 saved output is restored for
every search body (v1.39.0 had dropped `{"id":5}`, read numeric-string counts as 0 and skipped
a non-object). `prefs.rs` now has 4 tests (27 Rust tests on Windows, 28 on Unix): U+FFFD
surrogate cut at 200 UTF-16 units, stored `rows` non-array, stored `savedAt` above `i64`.
`CoreSavedTest` compares with the v1.38.1 composed path; `DatasetsResultsTest` expects the
`"5"` row. `SavedBench` prints UTF-8 bytes. `ima_core` 0.5.1, libraries 563,224 / 629,720 B
(30 exports), APK 12,391,577 B `7d76562b…ec373b`, build 514 (3m 44s, 0 warnings), 144 JVM
tests, 27 Rust tests; bench one session mean/best Java org.json 2.810/2.343 ms → pure Rust
0.565/0.397 ms → JNI 0.822/0.688 ms, digest `66eacf65…` equal; emulator: `ima_core 0.5.1
(Rust)`, updater before `latest release: v1.39.0`, `fineweb` rows, saved caption and 14 rows
after a tab switch, wikitext metadata and row, updater after `latest release: v1.39.1`, 0
crash lines; release 499043413; v1.39.0 release body PATCHed with a correction note. Not
checked: arm64 device, phone benchmark, gated-access path.

Done in v1.39.0: Rust-first migration step 3c (saved Datasets JSON). New `appcore/src/prefs.rs`:
`DatasetsResults.fromSearch(query, body, savedAt)` maps the raw search body (rows need a JSON
string id; counts count only as JSON numbers, clamped 0..1,000,000,000; dedupe; 20 rows);
`results_from_json` / `results_to_json` read and write the stored results object (query and
ids trimmed and cut to 200, savedAt at least 0); `summary_from_json` / `summary_to_json` (id,
files, bytes, gated, savedAt) and `meta_from_json` / `meta_to_json` (id, gated, sha) keep the
old clamps. 7 new JNI functions (30 total); `DatasetsResults` keeps its data classes and prefs
glue, `DatasetSummary` JSON calls the core, `Datasets.search` returns the raw body. Baseline
first `tools/SavedBench.java`: saved `fineweb` response 50,198 B, 20 rows, host one session
mean/best Java org.json 2.325/1.793 ms → pure Rust 0.395/0.352 ms → JNI 0.731/0.665 ms,
digest `66eacf65…1ff28` equal in all three. Rust 26 tests on Windows (27 Unix), `CoreSavedTest`
3 tests, 144 JVM tests in 22 classes, `ima_core` 0.5.0, libraries 565,816 / 633,416 B (30
exports), APK 12,394,653 B `a30c9e04…bcbabe`, build 513 (54s, 0 warnings); emulator: install
over v1.38.1 data, `ima_core 0.5.0 (Rust)`, the v1.38.1 summary JSON read by the Rust core,
updater before `latest release: v1.38.1`, `fineweb` rows, saved caption and rows after a tab
switch, wikitext metadata and row, updater after `latest release: v1.39.0`, 0 crash lines;
release 499016995. Not checked: arm64 device, phone benchmark, gated-access path.

Done in v1.38.1: audit fixes for Rust core step 3b. `Datasets.fetchMeta` parses the metadata
body in the core (`metaJson(id, body, "")`) before the splits request: every invalid metadata
body gives `parse error` with no splits request (v1.38.0 checked only the first character) and
a failed splits request reuses the pre-built metadata text. `hf.rs` comments state the exact
`json_long` / `json_int` rules and the known differences from org.json 20240303 (padded or
signed numeric strings, out-of-range numeric strings, `1e400`), pinned by the new Rust test
`counts_pin_the_documented_numeric_rule` (no non-test Rust code changed; libraries unchanged).
Docs and both release bodies corrected (64-bit search counts vs 32-bit metadata downloads,
exact digest claim, measured emulator evidence). Rust 23 tests on Windows (24 Unix), 141 JVM
tests in 21 classes, `ima_core` 0.4.0, libraries 534,408 / 594,512 B, APK 12,366,773 B
`808d6f75…c9ad`, build 512 (3m 50s, 0 warnings); emulator: `ima_core 0.4.0 (Rust)`, updater
before/after (first check after publish lagged once), wikitext metadata and row, 0 crash
lines; release 498985122. Not checked: invalid-body path against a live server, arm64 device,
phone benchmark, gated metadata path.

Done in v1.38.0: Rust-first migration step 3b (Hugging Face metadata and search JSON parsing).
New `appcore/src/hfmeta.rs`: `search_rows` (search rows id/downloads/likes; non-object stops the
page; invalid body → none) and `meta_json` (metadata object: cardData configs/data_files
patterns, dataset_info object or array, served splits first, license/sha/gated/lastModified/
downloads rules); JNI `nativeSearchRows` (flat 3 strings per row) and `nativeMetaJson` (JSON
text), 23 functions in total; `Datasets.search`/`fetchMeta` call the core (`searchRowsOf`,
`metaFromBodies`; `fetchMeta` keeps its request order). Baseline recorded first: `MetaBench.java`
(org.json 20240303) on real saved search/metadata responses; host one session (mean): search
8.38 ms → 0.49 ms pure / 1.14 ms JNI, wikitext metadata 1.63 → 0.15 / 0.14, github-code 8.65 →
1.17 / 1.69, lmsys 0.74 → 0.07 / 0.11, Trelis 0.30 → 0.02 / 0.06, dolma 0.35 → 0.02 / 0.03;
field digests equal in Java, pure Rust and JNI; JNI metadata text equals pure Rust text. Rust
22 tests, `CoreMetaTest` 3 tests, 141 JVM tests in 21 classes; `ima_core` 0.4.0; libraries
534,408 / 594,512 B; APK 12,366,397 B `04d48c07…1180ec`; build 511 (58s, 0 warnings);
emulator: `ima_core 0.4.0 (Rust)`, `fineweb` search rows, `Salesforce/wikitext` metadata
(4 configs, 3 splits, 12 configFiles, 16 rows), updater before/after, 0 crash lines; release
498964602. Not checked: arm64 device, phone benchmark, gated metadata path; search status
count not captured as a node.

Done in v1.37.1: audit fixes for Rust core step 3a. `hf.rs` `kotlin_ws` now includes U+00A0,
U+2007 and U+202F (Kotlin `String.trim()` trims them; v1.37.0 kept them), and `CoreHfTest`
compares `HfAuth.firstFile` with a reproduced old-Kotlin oracle (org.json + `trim()` +
`take(512)`) on 11 bodies including the non-breaking spaces; `nativeParseTree` returns a flat
`String[]` (path, size text, sha256, `1`/`0` per row), the escaped row text and Kotlin
`unescape` are gone; `tree_array` helper, no `is_finite` on JSON numbers, `take_utf16` fast
path; the U+FFFD surrogate cut and serde_json strictness are documented as deliberate
differences. Docs corrected (8 sample bodies, JNI benchmark excludes the JSONObject build,
speedup ranges follow the logs, TESTING overview 20 classes / 19 Rust tests / CoreHfTest /
TreeBench, step 3a rollback line). Host, one session (mean / best): fineweb page 1 org.json
24.73 / 23.28 ms → Rust pure 3.55 / 3.00 ms → JNI 6.41 / 5.43 ms; page 2 21.97 / 18.90 →
4.05 / 3.37 → 7.70 / 6.52 ms; Trelis 0.09 / 0.08 → 0.01 / 0.01 → 0.07 / 0.06 ms; checksums
equal; pure about 5.4–7.0×, JNI 2.9–3.9× (host load moves the ratios). Rust tests 19 passed;
build 510: BUILD SUCCESSFUL in 3m 50s, 0 warnings, 138 JVM tests in 20 classes, 0 failed;
libraries `libima_core.so` 512,352 B (arm64-v8a) and 569,864 B (x86_64), 21 exports each; APK
12,346,365 B `196253a72a6f1d4f981b5374a471e4d95590aecb3a5d2da77bfafeebab44d7b1`, versionCode
64; emulator: install Success, `ima_core 0.3.1 (Rust)`, wikitext 16 distinct rows in 5.2 s,
updater before/after, 0 crash lines; GitHub release v1.37.1 (498935604).

Done in v1.37.0: Rust-first migration step 3a (Hugging Face tree JSON parsing). New
`appcore/src/hf.rs` (crate `ima_core` 0.3.0, `serde_json` 1.0.157): `parse_tree(body)` returns
the file rows of one tree API page with the rules of the replaced `Datasets.fetchTree` loop
(only `"type":"file"`, LFS size and oid when an `lfs` object exists, plain size otherwise,
numeric strings and doubles like org.json `optLong`, a non-object element stops the page and
keeps earlier rows, an invalid body gives no rows); `first_file(body)` replaces
`HfAuth.firstFile` (trim like Kotlin, 512 UTF-16 code units); rows cross JNI as
`path \t size \t sha256 \t lfs` (escaped). 2 new JNI functions (`nativeParseTree`,
`nativeFirstFile`, 21 in total); `CoreNative.kt` adds `TreeFile`, fail-safe `parseTree` and
`firstFile`; `Datasets.fetchTree` and `HfAuth.firstFile` call the core. `org.json` remains for
metadata, search, manifest and prefs JSON (step 3b). Baseline first: `tools/TreeBench.java`
(org.json 20240303) on real fineweb pages: page 1 31.84 / 29.50 ms, page 2 34.27 / 28.96 ms;
Rust pure 3.80 / 3.10 and 4.02 / 3.38 ms (about 8.6–9.5× faster); through JNI with the Kotlin
row decode 10.37 / 7.41 and 10.11 / 8.46 ms (about 3.4–4.0× faster); the row checksum is equal
in the three implementations. Tests: 5 new Rust tests in `hf.rs` (19 in the crate on Windows,
20 on Unix hosts); new host JVM test `CoreHfTest` (3 tests); `HfAuthTest` 4 tests run through
Rust; 138 JVM tests in 20 classes. Build 509: BUILD SUCCESSFUL in 9m 47s, 0 warnings, 0 failed;
libraries `libima_core.so` 514,032 B (arm64-v8a) and 570,792 B (x86_64); APK 12,348,105 B,
SHA-256 `bc3608f3106889c16b51145eabbf6f7f7cd713da5898075293a44db0c5a6df98`, versionCode 63;
emulator verified (subtitle `ima_core 0.3.0 (Rust).`, wikitext 16 rows, codeparrot/github-code
1,132 files over 2 pages, updater before/after, 0 crash lines); GitHub release v1.37.0
(498905546). Still open: `org.json` for `fetchMeta`/search/manifest/prefs JSON (step 3b), the
gated-access path not triggered on the emulator (no token), `Update.kt` APK hash stays Kotlin,
no phone benchmark.

Done in v1.36.1: audit fixes for Rust core step 2 (no new feature, no data-format or interface
change). `verify_manifest` in `appcore/src/hash.rs` now enforces the 64 KiB `manifest.sha256`
cap itself, before any file access, with the Kotlin message `manifest.sha256 is too large`
(Kotlin keeps its check as the first line of defence); `CoreNative.verifyManifest` is a
fail-safe wrapper (a native failure or broken result becomes an error text, never "valid");
the manifest tests cover the cap boundary (65,537 / 65,536 bytes), an emoji cut at 60 UTF-16
code units (lossy U+FFFD, the same text as Kotlin `take(60)`) and a non-ASCII name, and the
Unix descriptor test asserts the core closed the fd (`/proc/self/fd`); `CoreHashTest` repeats
the cap and UTF-16 cases through JNI. Crate `ima_core` 0.2.1. Documentation corrected: the
claim that `MessageDigest` remains only in `StreamIdentity.hash(InputStream)` was wrong
(`Update.kt` still hashes the APK: stream hash while downloading and `sha256Hex(File)`; it is
now in the component inventory as a step-3 candidate), the README no longer says all 135 JVM
tests call through JNI (only the native paths do), Rust test counts are 14 on Windows / 15 on
Unix hosts, and an unreadable listed checkpoint file now reports the Rust error text
(`cannot read <name>: cannot open …`). Build 508: BUILD SUCCESSFUL in 4m 13s, 0 warnings, 135
host JVM tests in 19 classes, 0 failed; `cargo test --release --offline --locked` 14 passed;
libraries `libima_core.so` 416,728 B (arm64-v8a) and 458,224 B (x86_64); APK 12,239,889 B,
SHA-256 `11f39267f330184dd3e3f0699051c897403737c687d71cc924c56c21e59e864b`, versionCode 62;
emulator verified (subtitle `ima_core 0.2.1 (Rust).`, SAF parquet re-download verified by the
Rust descriptor hash, updater before/after, 0 crash lines); GitHub release v1.36.1
(498875001). Still open: `hash.rs` holds hashing and the manifest rules in one module
(optional split), no engine-produced golden manifest yet, `Update.kt` hash stays Kotlin for
now, no phone benchmark.

Done in v1.36.0: Rust-first migration step 2. New `appcore/src/hash.rs` (crate `ima_core` 0.2.0, `sha2` 0.10.9): streaming SHA-256 of files, readers and detached file descriptors (64 KiB buffer) and `verify_manifest(dir, text)` with the checkpoint manifest rules and messages of the replaced Kotlin code. JNI: 3 new exports (19 total: `nativeSha256File`, `nativeSha256Fd`, `nativeVerifyManifest`); `CoreNative.kt` adds `FileHash`, fail-safe parsing, `sha256File`, `sha256Fd`, `verifyManifest`. Kotlin callers: `Datasets.sha256File(File)`, the SAF verify step of `Datasets.download` (hashes the detached SAF descriptor; no copy), `CheckpointStore.verifyManifest` (keeps the 64 KB cap, throws `BadArchive`), `StreamIdentity.hash(File)`; `MessageDigest` remains only in `StreamIdentity.hash(InputStream)`; dead Kotlin `HEX64_RE` and `BLOB_SIZES` removed. aarch64 targets enable the `sha2` SHA-2 extension backend (runtime detected; software fallback; aarch64 build needs NDK clang and `llvm-ar`); `llvm-objdump` shows `sha256h`/`sha256su0`/`sha256su1` in arm64 and SHA-NI instructions in x86_64. Java baseline recorded first (`tools/HashBench.java`): 64 MiB file, Java 124–134 ms (500–542 MB/s) vs Rust 85–96 ms (696–788 MB/s), through JNI 90.0 ms, one `verify_manifest` (67,222,364 B) 88–93 ms pure / 88.2 ms JNI; `tools/CoreBench.java` fixed (7-argument `nativeWithResult`) and extended. Tests: 7 new Rust tests (14 total), new `CoreHashTest` (3), 135 JVM tests in 19 classes. Build 507: 3m 55s, 0 warnings; APK 12,239,749 bytes, SHA-256 `7f148360a5da270fa312da6007cd0fa9b22bc832bd0271e58e49b4d07c381fa1`, versionCode 61; `libima_core.so` arm64-v8a 416,840 B, x86_64 458,192 B. Emulator: `ima_core 0.2.0 (Rust)` subtitle; `Trelis/tiny-shakespeare/.gitignore` and `Salesforce/wikitext` `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB, LFS sha256) downloaded to the microSD SAF folder, both "Download finished: 1/1 files verified → microSD (SDCARD)." (Rust descriptor hash equals the HF LFS oid); manifest 5 verified files · 2.9 MB · 0 duplicates; 0 crash lines.

Open after v1.36.0:
- Same open items as v1.35.1 below. New in this pass: the 64 MiB benchmark is host-only (no phone benchmark; the ARM64 hardware SHA-2 path and the ARM64 software fallback are untimed); checkpoint archive import through the UI was not exercised on the emulator (`verify_manifest` is covered by `cargo test` and host JVM tests); a valid Hugging Face token on the device remains untested; steps 3–5 of the migration are planned, not done.

Done in v1.35.1: audit fixes for the Rust core step 1. `CoreNative.nativeWithResult(title, chip, detail, percent, level, status, text)` passes the base level (`Level::from_ordinal`: 0 OK, 1 WARN, 2 BAD, 3 INFO, other → INFO), so a VALID result keeps chip, percent and level and failed results still turn the row to WARN with percent 0; Rust tests cover WARN/BAD/INFO bases and `tokenRowAndResult` gains level assertions; `mask_token` counts UTF-16 code units like Kotlin (emoji test); `SystemChecks.check` parses percent and level fail-safe (bad → 0 / INFO) and the four dead Kotlin title constants are removed (only `VULKAN_TITLE`, `OPENCL_TITLE` stay); `buildCoreHost` runs `cargo build --release --locked --lib`; `tools/CoreBench.java` committed as the JNI benchmark harness and the boundary cost stated as the measured 4–8 µs range; roadmap reordered (next: dataset manifest scan/verify + SHA-256 with the Kotlin baseline recorded first). `ima_core` 0.1.1; `libima_core.so` arm64-v8a 373,336 B, x86_64 408,720 B. Build 506: BUILD SUCCESSFUL in 3m 24s, 0 warnings, 132 JVM tests in 18 classes 0 failed, `cargo test --release` 7 passed; APK 12,193,737 bytes, SHA-256 `a9dbda6406bf60d6c5192549ee155898f12236780f9a2f2054f580793d3e023e`, versionCode 60; packaged libs: core 373,336 / 408,720 B, engine and tokenizer unchanged. Emulator API 37 x86_64, build 506 over v1.35.0 data, crash buffer cleared: System checks subtitle "Computed by the Rust core: ima_core 0.1.1 (Rust)."; Storage target `PARTLY INTERNAL` 99%; Dataset `Dataset: Trelis/tiny-shakespeare` `99%` not gated; token `NOT SET`; RAM "used 1.82 GB of 3.82 GB · available 2.00 GB"; dummy token `hf_invalidtoken123` → Save token → `SET` → `Test token` → chip `REJECTED` ("Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens."); Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.1 (latest release: v1.35.0). / Last check: 2026-12-26 12:00:16`, after publish 2026-12-26 12:01:45 still `latest release: v1.35.0` (lag), then `Up to date: v1.35.1 (latest release: v1.35.1). / Last check: 2026-12-26 12:03:24`.

Open after v1.35.1:
- Same open items as v1.35.0 below. New in this pass: a valid Hugging Face token / accepted dataset terms on the device (host-tested only); device benchmarks (host only); arm64 library not run on a device.

Done in v1.35.0: Rust-first migration step 1. New Rust crate `appcore/` (package `ima_core` 0.1.0, cdylib `libima_core.so`, dependency `jni` 0.21 only): `src/lib.rs` (pure System checks functions, 7 host unit tests), `src/bridge.rs` (16 JNI exports for `com.iqmax.ima.CoreNative`; a row crosses as `String[5]`), `examples/bench.rs` (host benchmark); `Cargo.lock` committed. Kotlin: new `CoreNative.kt` (loads `ima_core` from the APK, or the host build via `-Dima.core.dir` and `System.mapLibraryName`), `SystemChecks.kt` rewritten as a 101-line thin wrapper with the same API; `HardwareScreen` card subtitle shows "Computed by the Rust core: ima_core 0.1.0 (Rust)."; `app/build.gradle.kts` adds `buildCoreHost` (`cargo build --release --offline --lib`) and sets `ima.core.dir` for `testDebugUnitTest`, plus `--enable-native-access=ALL-UNNAMED` on JDK 24+; version 1.35.0, versionCode 59. Android libraries `libima_core.so`: arm64-v8a 372,872 B, x86_64 408,112 B (NDK 28.2.13676358, Android 29; `llvm-strip --strip-unneeded`). Host benchmark (Windows x86_64, Rust 1.100.1 release, JDK 25): pure Rust card refresh 7,937 ns; through JNI 47,505 ns (7 rows + 2 bars); JNI boundary ~4–7 µs per call that passes strings or returns a `String[]`; the step is an architecture gain, not a speed gain. Build 505: (a) 4m 2s, 132 tests, one Gradle deprecation warning; (b) 2m 10s; (c) 2m 57s subtitle wording; (d, final) 2m 30s, 0 warnings, 132 JVM tests in 18 classes 0 failed, `cargo test --release` 7 passed; APK 12,193,217 bytes, SHA-256 `4847b62c7e40e8f36446b2917ee0c14b96bcd833f6aaee710be5f8076786ae98`, versionCode 59; packaged libs: engine 1,218,008 / 1,243,624 B and tokenizer 548,896 / 605,584 B unchanged, core 372,872 / 408,112 B. Emulator API 37 x86_64, build 505 over v1.34.1 data, crash buffer cleared: System checks subtitle "Computed by the Rust core: ima_core 0.1.0 (Rust)."; Storage target `PARTLY INTERNAL` 99%; Dataset `Dataset: Trelis/tiny-shakespeare` `99%` not gated; token `NOT SET`; Vulkan `PROBE ONLY`; OpenCL `NO LOADER`; `App CPU`; RAM `46%` ("used 1.76 GB of 3.82 GB · available 2.06 GB"); dummy token `hf_invalidtoken123` → Save token → `SET` → `Test token` → chip `REJECTED` ("Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens."); Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.0 (latest release: v1.34.1). / Last check: 2026-12-26 11:44:52`, after publish 2026-12-26 11:46:51 still `latest release: v1.34.1` (lag), then `Up to date: v1.35.0 (latest release: v1.35.0). / Last check: 2026-12-26 11:48:35`. New `docs/RUST_MIGRATION.md`: inventory, criteria, per-component decisions, step 1, benchmarks, roadmap steps 2–5, compatibility and rollback.

Open after v1.35.0:
- Same open items as v1.34.1 below. New in this pass: benchmarks are host-only (Windows x86_64), not measured on the phone; the arm64 library was built but not run on a device; steps 2–5 of the Rust migration (pure parsing/forms, dataset parsing, manifest hashing, engine module evaluation) are planned, not done.

Done in v1.34.1: audit fixes for the v1.34.0 System checks card. `HfAuth` is typed (`Status` VALID / REJECTED / NO_ACCESS / NOT_CHECKED, `Result(status, text)`; `check(token)` without `Context`) and adds `checkAccess(token, id, sha)`: first file of the top-level tree (`firstFile`), one-byte ranged resolve request without redirects (`accessResponse`: 200/206/301/302/303/307/308 = access, 401/403 = no access, else not checked). `SystemChecks.token(token, gatedId, gated)` adds the inspected-gated-dataset note, `tokenTesting`, `withResult(c, HfAuth.Result)` switches on the status, title constants (`STORAGE_TITLE`, `TOKEN_TITLE`, `VULKAN_TITLE`, `OPENCL_TITLE`, `CPU_TITLE` = "App CPU", `RAM_TITLE`), storage rows take `appFiles`/`appBytes` and turn to `PARTLY INTERNAL` / `IN INTERNAL` when verified files are in internal app storage. `DatasetSummary.Stored` splits verified manifest bytes by the manifest `storage` field; `DatasetSummary.Meta` (id, gated, sha) is saved in `datasets_meta_json` by `DatasetsScreen.renderMeta`. `CpuSampler.MAX_WINDOW_MS` 4000 (longer gap → -1). `HardwareScreen`: result tied to the token tested, `showTokenRow`, `showGpuNoData`, `checkAccess` used when the inspected dataset is gated, Live telemetry text "device CPU load unavailable …". Tests: `HfAuthTest` 4, `DatasetSummaryTest` 3, `SystemChecksTest` 6, `CpuSamplerTest` 2 → 132 in 18 classes. Build 504: first run 3m 26s failed one new test expectation (permission-lost case carried internal files in test data); rerun BUILD SUCCESSFUL in 1m 9s, 0 warnings, 132 tests, 0 failed; APK 11,818,876 bytes, SHA-256 `366a9cf6b689e13f32498d2772913855ee299c9073aa329ef650c28a5d40a03c`, versionCode 58; packaged libs unchanged. Emulator API 37 x86_64, build 504 over v1.34.0 data, crash buffer cleared: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in internal app storage (download them again to move them to the microSD card)"); Dataset `Dataset: Trelis/tiny-shakespeare` `99%` (not gated); token `NOT SET`; `App CPU` `8%` / `7%`; RAM `47%`; Datasets → Add by ID `lmsys/lmsys-chat-1m` → "Gated: auto", 8 files (1.39 GB); Hardware: Dataset `Dataset: lmsys/lmsys-chat-1m` `0%` ("0 of 8 files on disk · 0 B of 1.39 GB verified (0%) · gated: auto (a token may be needed)"), token row adds "Inspected dataset lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether the token can open it."; dummy token `hf_invalidtoken123` → Save token → `SET` → `Test token` → chip `NO ACCESS`, bar empty, detail adds "Access to the gated dataset: no access (HTTP 401). The token is invalid, or this account has not accepted the dataset's terms. Check the token, and accept the terms on the dataset's huggingface.co page."; Clear token → `NOT SET`; Datasets → Add by ID `Trelis/tiny-shakespeare`, tick `.gitignore` → `Selected: 1 files · 8 B`, search field back to `fineweb`; Hardware: Dataset Trelis `99%` not gated, token `NOT SET` without the gated line; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.34.1 (latest release: v1.34.0). / Last check: 2026-12-26 11:15:04`, after publish 2026-12-26 11:17:06 still `latest release: v1.34.0` (lag), then `Up to date: v1.34.1 (latest release: v1.34.1). / Last check: 2026-12-26 11:17:49`.

Open after v1.34.1:
- Same open items as v1.34.0 below. New in this pass: a valid Hugging Face token with accepted terms (the HTTP 200/307 access path is host-tested only; the device run proved the 401 NO ACCESS path of the gated access check).

Done in v1.34.0: Hardware tab System checks card with percentage bars. New pure `SystemChecks` (one `Check` per row: title, chip, detail, percent 0..100, level) with `storage`, `dataset`, `gatedNote`, `token`, `withResult`, `gpuNoData`, `vulkan`, `opencl`, `cpu`, `ram`, `percentOf`, `bar`, `maskToken`; new `HfAuth` (token check against `https://huggingface.co/api/whoami-v2`; 401 → REJECTED, 403 → NO ACCESS, network error → NOT CHECKED; failed checks turn the row to WARN with an empty bar); new `DatasetSummary` (prefs key `datasets_summary_json`: id, files, bytes, gated, savedAt; `verifiedIn` / `allVerified` over the manifest) saved by `DatasetsScreen` after each successful listing; new `CpuSampler` (app CPU percent of one core from `Process.getElapsedCpuTime()` per wall time). `Storage.usage` adds `targetOk`. `HardwareScreen` builds the card at the top of the tab (`storageCheck`, `datasetCheck`, `tokenCheckRow` + `Test token`, `vulkanCheck`, `openclCheck`, `cpuCheck`, `ramCheck`; `ProgressBar` max 1000, value = percent × 10) and refreshes it on the screen tick; the Live telemetry CPU text now says "unavailable (Android 8+ blocks /proc/stat for apps)". Tests: `SystemChecksTest` 6, `HfAuthTest` 2, `DatasetSummaryTest` 2, `CpuSamplerTest` 2 → 129 in 18 classes. Build 503 (final for this version): BUILD SUCCESSFUL in 2m 58s, 0 warnings, 129 tests, 0 failed; APK 11,808,172 bytes, SHA-256 `e862274fa0b9c4b5d21197a4afeed04408b9c8cee14ec0d53973dac9b938f709`, versionCode 57; packaged libs unchanged. Emulator API 37 x86_64, final build over v1.33.1 data, crash buffer cleared: Storage target `MICROSD` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB"); Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"); Hugging Face token `NOT SET` with "Put a read token in Settings → Hugging Face access (field hf_…), tap Save token, then tap Test token here."; Vulkan GPU `PROBE ONLY` ("Vulkan loader: yes · devices: 1 · Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no (probe only in v1; training and inference run on the CPU backend)."); OpenCL GPU `NO LOADER`; CPU load `5%` / `8%` ("App CPU: 8% of one core since the last refresh (Android 8+ blocks whole-device CPU load for apps)."); RAM `45%` / `46%`; Datasets tab re-inspected Trelis → `Loaded 9 files for Trelis/tiny-shakespeare`, back to Hardware → the Dataset row above; Settings → dummy token → Save token → Hardware row `SET` ("Saved token hf_inva…n123 (app-private preferences, sent only to huggingface.co). Tap Test token to check it."), `Test token` → chip `REJECTED`, bar empty, detail adds "Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens."; Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.34.0 (latest release: v1.33.1). / Last check: 2026-12-26 10:53:08`, after publish 2026-12-26 10:54:12 still `latest release: v1.33.1` (endpoint lag), then `Up to date: v1.34.0 (latest release: v1.34.0). / Last check: 2026-12-26 10:54:40`.

Open after v1.34.0:
- Same open items as v1.33.1 below. New in this pass: a valid Hugging Face token (device check used a dummy token only; HTTP 200 parsing is host-tested only), a gated dataset with access and its gated note on the device, GPU compute backends (emulator has no OpenCL; Vulkan is probe only), the free-space and dataset bars on a full microSD card, a permission-lost storage folder on the device, whole-device CPU load (not available to apps since Android 8).

Done in v1.33.1: audit fixes for v1.33.0. `DatasetsDownloads.begin(text)` returns false while a batch runs and owns the busy check (`beginDownload()` toasts `A download is already running` on false; `startDownload()` keeps an early `running` check only to avoid the folder dialog). The download worker calls `Datasets.download` with `act.applicationContext`, so a recreated activity is not held by a running batch. Docs: TESTING arithmetic fixed (`117 tests (115 + DownloadTextTest 2, 14 classes)`); process-death and storage-folder-change behavior of a batch stated in the limits. Build 502: BUILD SUCCESSFUL in 3m 34s, 0 warnings, 117 tests in 14 classes, 0 failed; APK 11,781,960 bytes, SHA-256 `bbdf9a3e97aef6e732a6582a89b7fea57a838f90929d57b2b32fd97bc09ca8ff`, versionCode 56. Emulator build 502 over v1.33.0 data (crash buffer cleared): fresh process → Datasets: `Loaded 9 files…`, no download line, manifest `4 verified files · 2.3 MB · 0 duplicates`, `Selected: 1 files · 8 B`; tick `train.csv`, `Download selected` → `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`; second tap 0.4 s later → toast `A download is already running`; Dashboard → Datasets → `Download finished: 2/2 files verified → microSD (SDCARD).` above manifest `4 verified files · 2.3 MB · 0 duplicates`; untick `train.csv`, force-stop, relaunch → no download line (new process), manifest 4 verified files, `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.33.1 (latest release: v1.33.0). / Last check: 2026-12-26 10:11:00`, after publish 2026-12-26 10:13:59 still `latest release: v1.33.0` (endpoint lag), then `Up to date: v1.33.1 (latest release: v1.33.1). / Last check: 2026-12-26 10:14:20`.

Open after v1.33.1:
- Same open items as v1.33.0 below. New in this pass: a recreated activity during a batch (the application-context worker is by inspection and compile only), process death during a batch (resume from `.part` unchanged from earlier rounds), a storage-folder change during a batch, and a tap in the short end-of-batch gap showing the busy toast once.

Done in v1.33.0: Datasets downloads run one batch at a time and keep their own status line. New `DatasetsDownloads` (process-wide, like `CheckpointJobs`): `running`, last `status`, attached screen (`Ui.downloadStatus` / `Ui.downloadDone`). `Download selected` refuses a second start while a batch runs (toast `A download is already running`); the batch posts progress and its final line through it; `DatasetsScreen` shows that line in its own `downloadText` label under the status line (hidden until a batch runs in this process), so inspect / search / restore notes do not overwrite it and the last result is shown again after a tab switch; the manifest refreshes when the batch ends. New pure `DownloadText` (`IDLE`, `BUSY`, `begin`, `progress`, `failed`, `finished`) with `DownloadTextTest` (2 tests). Docs: removed a duplicated v1.32.1 section in `CHANGELOG` and a duplicated v1.32.1 sentence in `PROJECT_STATUS` left by the v1.32.1 doc script rerun. Build 501: first run 3m 13s; the emulator run showed the restore note overwrote the download text on the shared status line, so the batch got its own line; rerun 3m 4s, 0 warnings, 117 tests in 14 classes, 0 failed; APK 11,781,904 bytes, SHA-256 `a4d7af1791f846c6fc10cd422922013503fb64374fa7b37279752a3610a761ef`, versionCode 55. Emulator build 501 over v1.32.1 data (crash buffer cleared): fresh process → Datasets: no download line, `Loaded 9 files…`, manifest 4 verified files; `Download selected` (`.gitignore` 8 B, `train.csv` 1.2 MB) → `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`; second tap 0.4 s later → toast `A download is already running`, no restart; Dashboard → Datasets (batch finished while away) → `Download finished: 2/2 files verified → microSD (SDCARD).` above manifest `4 verified files · 2.3 MB · 0 duplicates`; untick `train.csv` → `Selected: 1 files · 8 B`, download line stays; force-stop, relaunch → no download line (new process), manifest 4 verified files, selection restored; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.33.0 (latest release: v1.32.1). / Last check: 2026-12-26 09:52:48`, after publish 2026-12-26 09:56:30 still `latest release: v1.32.1` (endpoint lag), then `Up to date: v1.33.0 (latest release: v1.33.0). / Last check: 2026-12-26 09:58:29`.

Open after v1.33.0:
- Same open items as v1.32.1 below. New in this pass: the progress line after a tab switch while a batch is still running was not captured (the batch finished while the Dashboard tab was open; the rebuilt tab showed its final line); a failed file inside a batch (`Failed <path>: <error>` line, host-tested in `DownloadTextTest`; the offline failure text was verified in v1.31.2); activity recreation during a batch; a batch with the microSD folder lost mid-run; internal-storage target.

Done in v1.32.1: audit fixes for v1.32.0. A restored inspection scrolls to the dataset card only when no saved search results are shown (`inspect(..., scroll = ...)`, `pendingScroll`), so the Datasets tab opens on the saved results after a relaunch with the dataset restored below. `Datasets.search` passes downloads/likes as `Long` (`optLong`) so `DatasetsResults.intOf` clamps above-range counts instead of wrapping to 0; `fromSearch` needs a string id like `fromJson`; `intOf` and `Row` trimmed. Docs corrected (false `NetErrorTest` sentence in `DEVELOPMENT_LOG`, stale example in `PROJECT_STATUS`, duplicate timestamp, "20 live rows" wording). Build 500: BUILD SUCCESSFUL in 3m 57s, 0 warnings, 115 tests in 13 classes, 0 failed; APK 11,779,156 bytes, SHA-256 `3445f51bdf3c57f382b484adf154fa7b4ed4773fae6dc057bd33dc9096c9b2b4`, versionCode 54. Emulator build 500 over v1.32.0 data (crash buffer cleared): relaunch → Datasets opens at the top on `Saved results for "fineweb" · 2026-12-26 08:55 — tap Search to refresh` (no swipes), 14 rows above the fold; scroll to the bottom → `Files (9)`, `.gitignore` checked, `Selected: 1 files · 8 B`, `Loaded 9 files for Trelis/tiny-shakespeare`; scroll to the top, Search online → live rows, no caption, counts unchanged, saved results replaced (new time 09:21); 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.32.1 (latest release: v1.32.0). / Last check: 2026-12-26 09:19:29`, after publish 09:23:23 still `latest release: v1.32.0` (endpoint lag), then `Up to date: v1.32.1 (latest release: v1.32.1). / Last check: 2026-12-26 09:24:19`.

Open after v1.32.1:
- Same open items as v1.32.0 below. New in this pass: the scroll of a fresh Inspect after the `scroll` parameter change and a live search count above 2^31 were not exercised on a device (host test for the `Long` clamp in `fromSearch`; real API counts are far below 2^31); the offline flows were not repeated (code unchanged, verified in v1.32.0).

Done in v1.32.0: the Datasets tab remembers the last search results. New `DatasetsResults.kt` (prefs key `datasets_results_json`) saves the query, the time and up to 20 rows (id, downloads, likes) of the last search that returned rows; query and ids are trimmed (200 characters), empty and repeated ids dropped, counts clamped to 0..1,000,000,000 (any JSON number read through Double), at most 20 rows. `DatasetsScreen` renders the saved rows in `build()` with the caption `Saved results for "<query>" · <time> — tap Search to refresh`; a search with rows replaces them (live rows have no caption), a search with no rows (no hits or offline) keeps them. `DatasetsResultsTest` adds 3 host tests. Build 499: first run failed 2 new test expectations (`optInt` on a `Long`/`BigDecimal` count), fixed; rerun 2m 22s, 0 warnings; APK 11,779,452 bytes, SHA-256 `e36e8f724f645ba254fe92afbbc0a41a8abffccec2431fe328ef02ebb772db37`, versionCode 53. Emulator build 499 (over v1.31.2 data; crash buffer cleared): Search `fineweb` → the 20-row result list (14 rows visible above the fold); relaunch → saved rows with the caption and the dataset restored (`.gitignore` checked, `Selected: 1 files · 8 B`; the restore scrolled to the dataset card above the saved rows; fixed in v1.32.1); airplane mode on, relaunch → saved rows visible offline, no crash; offline Search → `No results or network unavailable.`; relaunch offline → saved rows shown again; online again, relaunch → saved rows at the top, `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.32.0 (latest release: v1.31.2). / Last check: 2026-12-26 09:01:45`, after `Up to date: v1.32.0 (latest release: v1.32.0). / Last check: 2026-12-26 09:05:42`.

Open after v1.32.0:
- The same open items as v1.31.2 below; a search with zero real hits online was not exercised (an offline empty result was); an Inspect tap on a saved result row offline was not exercised (same Inspect as the catalogue; offline Inspect shows the network message, verified in v1.31.1); malformed stored `datasets_results_json` on a device (host tests only); the saved results show the download/like counts of the search time, not live counts (the caption says `Saved results … tap Search to refresh`).

Done in v1.31.2: the v1.31.1 audit hardening. `Datasets.get()` catches `IOException` only and disconnects the connection in `finally`; the redundant `runCatching` around the splits request in `fetchMeta` is removed. New `NetError.kt` (pure Kotlin, `NetErrorTest`): `NetError.TEXT` = `network unavailable (no connection or timeout)`; `NetError.text(e)` gives `TEXT` for `UnknownHostException`, `SocketException` and `SocketTimeoutException`, otherwise the exception message. `Datasets.NET_ERROR` = `NetError.TEXT`; `download()` and `downloadToFile()` (`Download selected`) return `NetError.text(e)` on failure instead of the raw exception message. The `DatasetsForm.keepListed` comment now says that it clamps (sanitises) its input. README correction: the v1.31.0 emulator row now says `0 app crashes online (offline restore crashed; fixed in v1.31.1)`. Tests: new `NetErrorTest` (2 tests); 112 host tests in 12 classes, 0 failed. Build 498: 3m 20s, 0 warnings; APK 11,772,180 bytes, SHA-256 `f54d89760e0b3e89e758d596d9e2568b49056374e9292f3b46b38e36ab3322c5`, versionCode 52. Emulator build 498 (over v1.31.1 data; crash buffer cleared; airplane mode for the offline parts): online relaunch → Datasets: `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; offline `Download selected`: `Download finished: 0/1 files verified → microSD (SDCARD).`, no crash; offline relaunch → Datasets: `Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`, no crash; online again, relaunch: restored `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.31.2 (latest release: v1.31.1). / Last check: 2026-12-26 08:35:14` (08:35:14), after `Up to date: v1.31.2 (latest release: v1.31.2). / Last check: 2026-12-26 08:39:48` (08:37:37 still `latest release: v1.31.1`, endpoint lag).

Open after v1.31.2:
- The same open items as v1.31.1 below; an offline `Download selected` message was not captured on screen (the summary line replaces it at once; the mapping is host-tested in `NetErrorTest`), and a slow connect timeout was still not exercised on a device.

Done in v1.31.1: the v1.31.0 audit fix. `Datasets.get()` catches network errors (no connection, DNS failure, timeout) and returns code 0 with an empty body; `fetchMeta` and `fetchTree` return `Datasets.NET_ERROR` = `network unavailable (no connection or timeout)` for code 0 and other HTTP codes keep their text. Search, Inspect and the automatic restore of a saved dataset now show this message offline instead of closing the app (v1.31.0: `FATAL EXCEPTION: Thread-3`, `UnknownHostException`). `DatasetsForm.keepListed(saved, listed)` holds the listed-path filter of a restored selection (clamped, saved order, only listed paths) and is host-tested (`keepListedKeepsOnlyListedPathsInOrder`); `inspect(id, restoreSelection)` keeps the restored selection without a second assignment; `currentForm()` builds the form for `saveForm()`. Doc corrections: TESTING "and" before `VocabularyFormTest`; DEVELOPMENT_LOG and the v1.31.0 entries now say the offline restore crashed (found in the audit) and that "0 app crashes" was the online run only. Tests: 110 host tests (DatasetsFormTest 5), 0 failed. Build 497: 3m 18s, 0 warnings; APK 11,771,752 bytes, SHA-256 `0ba0b7da17bf93ccbcf3877c4c6cbd3cbe9c02af9bd8d8ad87d11892101aab73`, versionCode 51. Emulator build 497 (over v1.31.0 data; crash buffer cleared; airplane mode for the offline part): offline relaunch → Datasets tab: no crash, `Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`, query `fineweb`; offline Search: `No results or network unavailable.`; offline fresh `Inspect` on `HuggingFaceFW/fineweb`: `HuggingFaceFW/fineweb: network unavailable (no connection or timeout)`; online relaunch: `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; fresh `Inspect` cleared the selection, checked `.gitignore`: `Selected: 1 files · 8 B`, kept after a relaunch; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.31.1 (latest release: v1.31.0). / Last check: 2026-12-26 08:10:49` (08:10:49), after `Up to date: v1.31.1 (latest release: v1.31.1). / Last check: 2026-12-26 08:13:20` (08:12:28 still `latest release: v1.31.0`, endpoint lag).

Open after v1.31.1:
- The same open items as v1.31.0 below, except that the offline Datasets restore is now verified (no crash; error shown) and the listed-path filter is host-tested; a saved path outside the 60 listed rows is still not exercised on a device; a slow network failure (connect timeout rather than "no route") was not exercised offline on a device.

Done in v1.31.0: the Datasets-tab inputs are remembered. New `DatasetsForm.kt` (prefs key `datasets_form_json`) saves the search query (≤200 characters), the inspected dataset id (≤200 characters) and the selected file paths (≤200 paths of ≤512 characters; trimmed, de-duplicated in order); invalid stored fields fall back to the defaults. `DatasetsScreen.build()` restores the query and inspects the saved dataset again (metadata and tree from the Hugging Face API); `loadTree()` keeps only saved paths that are among the 60 listed rows, checks those boxes before attaching their listeners, and saves the trimmed set when it changed. The form is saved on query edits, on a fresh `Inspect` (clears the selection), on checkbox changes, on `Clear` (one save) and when the listed rows drop a saved path. `inspect(id, restoreSelected)` ignores a late metadata or tree response whose id is no longer current. Tests: new `DatasetsFormTest` (4 tests); 109 host tests, 0 failed. Build 496: 3m 36s, 0 warnings; APK 11,771,032 bytes, SHA-256 `8c5a907a9c611de776fd2152318cecc1817043b613db6357e3edbe3722c78f6d`, versionCode 50. Emulator build 496 (over v1.30.2 data): `Inspect` on `Trelis/tiny-shakespeare` → `Loaded 9 files`; checked `download.py` (401 B) → `Selected: 1 files · 401 B`; query `fineweb`; after Dashboard → Datasets and after a relaunch the dataset was inspected again with `download.py` checked, `Selected: 1 files · 401 B` and query `fineweb`; `Clear` → `Selected: 0 files · 0 B`, no box checked after a relaunch; checked `.gitignore` (8 B) → `Selected: 1 files · 8 B`, and after a relaunch `.gitignore` checked, `Selected: 1 files · 8 B`, query `fineweb`; 0 app crashes online (the audit then found that the offline restore closes the app; fixed in v1.31.1); updater before `Up to date: v1.31.0 (latest release: v1.30.2)` (07:17:23), after `Up to date: v1.31.0 (latest release: v1.31.0). / Last check: 2026-12-26 07:20:45`.

Open after v1.31.0:
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1–v1.31.0 (rate rule
  unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0);
  a stream whose max id is 0, 1, 255,999 or larger; a run with max chunks 0 (0 = all available
  was saved, restored and tab-switched, not started); a malformed stored `exp_form_json`,
  `train_form_json`, `train_extras_json`, `vocab_form_json` or `datasets_form_json` on a device
  (host tests only); the Datasets restore when the network is unavailable at tab open (in v1.31.0 this crashed the
  app — found in the audit and fixed and verified offline in v1.31.1); a restored Datasets path
  that is not among the 60 smallest files on a device (the `retainAll` code was not host-tested
  in v1.31.0; moved to `DatasetsForm.keepListed` and host-tested in v1.31.1; not run on a
  device); `Import .tokens via SAF` selecting the imported stream on a device (the import picker
  was not driven; the change is a call-site key argument like the verified tokenization one);
  the microSD entries of the Experiments and Training pickers (below the first popup page); the
  fallback for a saved Training token-stream or Experiments file key that is deleted on a device
  (deleted-file fallback was exercised for the Vocabulary raw source only; `restoreIndex` is
  host-tested in `RestoreIndexTest`); activity recreation; a microSD key missing at launch;
  toasts (not in the UI dump).
- Open notes: the Training tab keeps two prefs keys `train_form_json` and `train_extras_json`
  (two objects, `TrainingForm` and `TrainingExtras`); they could be folded into one form in a
  later round (a format change, so it needs its own migration); the adapter swap + `restoreIndex`
  + `select(idx)` + key assignment + save rule is still repeated in `TrainingScreen.refreshTokens`,
  `VocabularyScreen.refreshSources` and `ExperimentsScreen.refreshFiles` (one helper could own
  it); the Datasets search results list is not saved (only the query; saved since v1.32.0); the Training
  `tokenizeNote` line is transient; `ExperimentDefs.cfg` keeps its own config key list next to
  `TrainingForm.configJson` (different schema: no `flipScale`); the arm numbers repeat in several
  docs (canonical table in `docs/TESTING.md` §v1.26.0); a Long-size experiment (256×32) was not
  run; experiments 1–12 were not re-run on the new library; the `arm64-v8a` library not run; no
  physical phone.

Done in v1.30.2: honesty cleanup of the v1.30.1 spinner guard plus two small fixes. The position guard in the Training token-stream picker and the Vocabulary source picker is removed: `AdapterView.fireOnSelected()` passes `getSelectedItemPosition()` as the position, so the check was always false and ignored nothing; the saved key is protected by the loading guard and by `select(idx)` plus the key assignment right after the adapter swap (true since v1.30.0). `Import .tokens via SAF` now calls `refreshTokens(dst.absolutePath)`, so the imported file is selected. Comments in `TrainingScreen` / `VocabularyScreen`, the `TrainingExtras` KDoc and `TrainingExtrasTest` say a typed 0 is used as 1 and written back on `Generate`; the `ExperimentForm.fileKey` alias is removed; `TrainingExtrasTest.scopeAndDomainLabelsMatchTheCounts` keeps only the two label-list checks; every "queued position-0 callbacks are ignored" sentence is corrected in the docs and in the v1.30.0 / v1.30.1 release notes. Build 495: 3m 49s, 0 warnings, 105 host tests, 0 failed; APK 11,765,560 bytes, SHA-256 `c505927395e1c7242e3184ec12cffbf31053e87f5fd101fbc7cd91a0bf459aef`, versionCode 49. Emulator build 495 (over v1.30.1 data): fresh raw tokenization of a 165-byte probe `ima_probe.txt` gave `[microSD] ima_probe.txt_57363.tokens (344 B · ~86 tokens)`, selected by the token-stream spinner and kept after a relaunch; prompt field filled to 2095 characters showed 2048 after `Generate`; token stream set back to `[internal] input.txt_82186.tokens`, prompt to `Hello_IMA_trainer`; restored after a relaunch with Sentence, Code, length 12, max chunks 4; Vocabulary source `[internal] input.txt (1.1 MB)`; 0 app crashes; updater before `Up to date: v1.30.2 (latest release: v1.30.1)` (06:55:57), after `Up to date: v1.30.2 (latest release: v1.30.2). / Last check: 2026-12-26 07:01:41`.

Open after v1.30.2:
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1–v1.30.2 (rate rule
  unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0);
  a stream whose max id is 0, 1, 255,999 or larger; a run with max chunks 0 (0 = all available
  was saved, restored and tab-switched, not started); a malformed stored `exp_form_json`,
  `train_form_json`, `train_extras_json` or `vocab_form_json` on a device (host tests only);
  `Import .tokens via SAF` selecting the imported stream on a device (the import picker was not
  driven; the change is a call-site key argument like the verified tokenization one); the
  microSD entries of the Experiments and Training pickers (below the first popup page); the
  fallback for a saved Training token-stream or Experiments file key that is deleted on a device
  (deleted-file fallback was exercised for the Vocabulary raw source only; `restoreIndex` is
  host-tested in `RestoreIndexTest`); activity recreation; a microSD key missing at launch;
  toasts (not in the UI dump).
- Open notes: the Training tab keeps two prefs keys `train_form_json` and `train_extras_json`
  (two objects, `TrainingForm` and `TrainingExtras`); they could be folded into one form in a
  later round (a format change, so it needs its own migration); the adapter swap + `restoreIndex`
  + `select(idx)` + key assignment + save rule is still repeated in `TrainingScreen.refreshTokens`,
  `VocabularyScreen.refreshSources` and `ExperimentsScreen.refreshFiles` (one helper could own
  it); the Datasets-tab inspected dataset and selected files stay memory-only; the Training
  `tokenizeNote` line is transient; `ExperimentDefs.cfg` keeps its own config key list next to
  `TrainingForm.configJson` (different schema: no `flipScale`); the arm numbers repeat in several
  docs (canonical table in `docs/TESTING.md` §v1.26.0); a Long-size experiment (256×32) was not
  run; experiments 1–12 were not re-run on the new library; the `arm64-v8a` library not run; no
  physical phone.

Done in v1.30.1: v1.30.0 audit follow-ups. `tokenizeRaw` passes the new stream's key (path or URI) to `refreshTokens(preferKey)` instead of its file name; `TrainingExtras.SCOPE_LABELS` / `DOMAIN_LABELS` own the spinner labels (`SCOPE_COUNT` / `DOMAIN_COUNT` follow them); `Generate` writes the clamped prompt (≤2048 characters) and length (1..64) back to both fields; the Training token-stream picker and the Vocabulary source picker got a position guard on `onItemSelected` (found to be a no-op: `AdapterView.fireOnSelected` always passes the current position; removed in v1.30.2); new `PrefsJson.kt` (`load`, `save`, `str`) is shared by `TrainingForm`, `TrainingExtras`, `ExperimentForm` and `VocabularyForm` with no format change. Tests: `TrainingExtrasTest` 5 (new `scopeAndDomainLabelsMatchTheCounts`); 105 host tests, 0 failed. Build 494: 3m 31s, 0 warnings; APK 11,765,728 bytes, SHA-256 `1becc4ea0a4e0178e64c0f7318d57bd54a62b50d2edc24f5311899971a7ab57b`, versionCode 48. Emulator build 494 (over v1.30.0 data): Training inputs restored (prompt `Hello_IMA_trainer`, `Sentence`, `Code`, 12, max chunks 4); typed 0 then `Generate` gave 1 token (`tokens: 2053`, `draft checks: 1`, scope sentence, mask [16, 11262), 1104 ms) and the field showed 1; Vocabulary source switched to a probe raw file `[internal] ima_probe.txt (165 B)`, kept after a tab switch and a relaunch; after deleting the probe file, `Rescan sources` fell back to `[internal] input.txt (1.1 MB)`, also after a relaunch; 0 app crashes; updater before `Up to date: v1.30.1 (latest release: v1.30.0)` (05:59:50), after `Up to date: v1.30.1 (latest release: v1.30.1)` (06:03:28, 38 s after publish). Docs: the v1.30.0 wording "no Android classes" for `TrainingExtras` and `VocabularyForm` is corrected.

Open after v1.30.1:
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1–v1.30.1 (rate rule
  unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0);
  a stream whose max id is 0, 1, 255,999 or larger; a run with max chunks 0 (0 = all available
  was saved, restored and tab-switched, not started); a malformed stored `exp_form_json`,
  `train_form_json`, `train_extras_json` or `vocab_form_json` on a device (host tests only); the
  `tokenizeRaw` key fix on a device (a fresh raw tokenization was not run; the change is a
  call-site key argument); the prompt-over-2048 write-back on a device (host test of the clamp
  only); the microSD entries of the Experiments and Training pickers (below the first popup
  page); the fallback for a saved Training token-stream or Experiments file key that is deleted
  on a device (deleted-file fallback was exercised for the Vocabulary raw source only;
  `restoreIndex` is host-tested in `RestoreIndexTest`); activity recreation; a microSD key
  missing at launch; toasts (not in the UI dump).
- Open notes: the Training tab keeps two prefs keys `train_form_json` and `train_extras_json`
  (two objects, `TrainingForm` and `TrainingExtras`); they could be folded into one form in a
  later round (a format change, so it needs its own migration); the Datasets-tab inspected
  dataset and selected files stay memory-only; the Training `tokenizeNote` line is transient;
  `ExperimentDefs.cfg` keeps its own config key list next to `TrainingForm.configJson`
  (different schema: no `flipScale`); the arm numbers repeat in several docs (canonical table in
  `docs/TESTING.md` §v1.26.0); a Long-size experiment (256×32) was not run; experiments 1–12
  were not re-run on the new library; the `arm64-v8a` library not run; no physical phone.

Done in v1.30.0: the rest of the Training-tab inputs and the Vocabulary-tab inputs are saved.
`TrainingExtras.kt` (prefs key `train_extras_json`) stores the token stream key (path or SAF
URI), the generation prompt (≤2048 characters), the scope (0..5) and domain (0..1) spinner
positions and the generation length (1..64); `VocabularyForm.kt` (prefs key `vocab_form_json`)
stores the raw source key and the sample-budget position (`SAMPLE_MB` = 8/32/64/128 MB, default
32 MB, the one owner of the choices). Both keep their form logic (parse, clamp, toJson/fromJson)
free of Android calls (only `org.json`); `load`/`save` use `Storage.prefs(ctx)` with the Android
`Context` (shared in `PrefsJson` since v1.30.1). They are restored in `build()` under a loading
guard, saved on every change and before a generation; stored invalid values fall back per field;
the Training token stream key is now a path/URI instead of a name.
Tests: `TrainingExtrasTest` (4) and `VocabularyFormTest` (3); 104 host tests. Emulator build 493:
Vocabulary sample 32 → 64 MB kept after a relaunch, back to 32 MB; Training token stream
`test.csv_95402.tokens` → `input.txt_82186.tokens`, prompt `Hello_IMA_trainer`, Sentence, Code,
12 kept after a tab switch and a relaunch; `Generate` with the restored inputs returned 12
tokens, scope sentence, mask [16, 11262), all inside, 12 draft checks, 1536 ms; 0 app crashes.

Open after v1.30.0:
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1–v1.30.0 (rate rule
  unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0);
  a stream whose max id is 0, 1, 255,999 or larger; a run with max chunks 0 (0 = all available
  was saved, restored and tab-switched, not started); a malformed stored `exp_form_json`,
  `train_form_json`, `train_extras_json` or `vocab_form_json` on a device (host tests only); the
  microSD entries of the Experiments and Training pickers (below the first popup page) and the
  Vocabulary source picker (one source listed, so switching the raw source was not exercised);
  the fallback to the previous position when a saved file is deleted on a device (the
  `restoreIndex` rule is host-tested in `RestoreIndexTest`; tab switch and relaunch were
  exercised, activity recreation was not); the length field's clamp on `Generate` with a typed
  value outside 1..64 on a device (host tests only; 12 was used); toasts (not in the UI dump).
- Open notes: the Datasets-tab inspected dataset and selected files stay memory-only; the
  Training `tokenizeNote` line is transient; `ExperimentDefs.cfg` keeps its own config key list
  next to `TrainingForm.configJson` (different schema: no `flipScale`); the arm numbers repeat
  in several docs (canonical table in `docs/TESTING.md` §v1.26.0); a Long-size experiment
  (256×32) was not run; experiments 1–12 were not re-run on the new library; the `arm64-v8a`
  library not run; no physical phone.

Done in v1.29.1: v1.29.0 audit follow-ups. `restoreIndex()` moved from `Ui.kt` to
`RestoreIndex.kt` (pure Kotlin) with `RestoreIndexTest` (4 tests: key wins, deleted/unknown key →
previous position clamped, shorter-list clamp, empty list 0); `ExperimentForm` KDoc states the
two fallback rules (stored invalid → default; live form/run clamps chunks to 1..256);
`ExperimentFormTest` covers numeric and boolean file keys; `chunkTokensIndex` simplified and
duplicate assertions removed in `ExperimentDefsTest`; docs corrected (fallback wording, no
"pure Kotlin" for `ExperimentDefs`, accurate test description, README v1.29.0/v1.29.1 emulator
rows, ARCHITECTURE TrainingForm section moved out of Experiments, "activity recreation" not
claimed as verified, microSD-at-launch limitation added). 97 host tests; emulator build 492
restored the v1.29.0 setup by file key, chunks 3 kept across a tab switch and a relaunch, 0 app
crashes.

Open after v1.29.1:
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1–v1.29.1 (rate rule
  unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0);
  a stream whose max id is 0, 1, 255,999 or larger; a run with max chunks 0 (0 = all available
  was saved, restored and tab-switched, not started); a malformed stored `exp_form_json` or
  `train_form_json` on a device (host tests only); the microSD file entries of the Experiments
  pickers (below the first popup page); the deleted-file fallback in the pickers on a device
  (the `restoreIndex` rule is host-tested in `RestoreIndexTest`; tab switch and relaunch were
  exercised, activity recreation was not); toasts (not in the UI dump).
- Open notes: the Training-tab non-Configuration inputs (token file, generation
  prompt/scope/domain/length, checkpoint name) and the Vocabulary/Training token-stream pickers
  are not saved; `ExperimentDefs.cfg` keeps its own config key list next to
  `TrainingForm.configJson` (different schema: no `flipScale`); the arm numbers repeat in several
  docs (canonical table in `docs/TESTING.md` §v1.26.0); a Long-size experiment (256×32) was not
  run; experiments 1–12 were not re-run on the new library; the `arm64-v8a` library not run; no
  physical phone.

Done in v1.29.0: the Experiments setup is remembered and the catalog is in `ExperimentDefs` (no Android classes).
`ExperimentDefs.kt` holds `Arm`, `ExperimentDef`, the 13 definitions `DEFS`, `cfg`, the chunk
choices `CHUNK_TOKENS = [8, 16, 24, 32]` (default 16), `MAX_CHUNKS = 256`, `DEFAULT_EXP_ID`,
`DEFAULT_CHUNKS`, `def`, `label`, `needsTwoFiles`, `describe` and `chunkTokensIndex`;
`Experiments.kt` keeps only `TokenSrc`, the cancel flag and the runner/file I/O;
`ExperimentForm.kt` stores `Form(expId, chunks, chunkTokens, fileA, fileB)` in prefs key
`exp_form_json` with per-field fallback (file keys only JSON strings, trimmed, ≤1024 characters).
`ExperimentsScreen` restores the form in `build()`, saves on every change and before a run, keeps
the last valid chunks number while the field is empty and shows the clamped count on run;
`refreshFiles()` is guarded by `loadingForm`; a saved file key that is not listed falls back to
the previous position clamped (the first file after a rebuild). Tests: `ExperimentDefsTest` (5)
and `ExperimentFormTest` (4), 93 host tests total.
Emulator build 491: default setup on first open, exp 12 / 8 chunks / 24 tokens per chunk kept
across a tab switch and a relaunch, smoke run result #12 (24 tokens, 3 arms, done) read back
after a relaunch, file A changed to `input.txt_82186.tokens` and kept across a tab switch and a
relaunch, 0 app crashes.

Open after v1.29.0:
- Measurement gaps: a Dashboard Standard run at 1.0 was not measured (the control is experiment
  13's 2,048-token ×1.0 arm: next 8.8233, mask 11,259 ids, eval on another split); the Long
  budget at 0.5 is a setting choice, not measured (8,192 tokens about 44 minutes at 3.1 tok/s);
  the 0.1% masked MTP top-1 in the Standard run is a single result; a rate schedule (warm-up or
  decay) is untested in the app; the Standard run was not repeated on v1.27.1–v1.29.0 (rate rule
  unchanged).
- Robustness not exercised on a device: the `NOT masked` path (`streamVocabMask` returning 0);
  a stream whose max id is 0, 1, 255,999 or larger; a run with max chunks 0 (0 = all available
  was saved, restored and tab-switched, not started); a malformed stored `exp_form_json` or
  `train_form_json` on a device (host tests only); the microSD file entries of the Experiments
  pickers (below the first popup page); the fallback to the previous position when a saved token
  file was deleted (the `restoreIndex` rule is host-tested in `RestoreIndexTest` since v1.29.1;
  not exercised on a device); toasts (not in the UI dump).
- Open notes: the Training-tab non-Configuration inputs (token file, generation
  prompt/scope/domain/length, checkpoint name) and the Vocabulary/Training token-stream pickers
  are not saved; the arm numbers repeat in several docs (canonical table in `docs/TESTING.md`
  §v1.26.0); a Long-size experiment (256×32) was not run; experiments 1–12 were not re-run on
  the new library; the `arm64-v8a` library not run; no physical phone.

Done in v1.22.1: the v1.22.0 audit follow-ups. `Model::mtpForward` records a metric top-1 over
`vocabLimit()` (`lastMtpMetricTop1_`, reported by `trainStep` as `mtpTop1`; `lastMtpTop1_` stays
the full-head draft value), so `MTP top-1` is on the masked scale. `PrototypeFormat` owns the
mask rule and label (`VOCAB_SIZE`, `VOCAB_LABEL`, `MASK_MIN`, `normalizeMask`, `lossMask`,
`vocabMask`, `evalMask`, `vocabLabel`, matching the engine 2..256,000); `AutoPrototype` and
`PrototypeReport` use them; the unused `evalMaskHi` key is removed. The Training tab's Live
metrics card notes that its loss covers all 256,000 output ids (uniform 12.453). Host selftest
block 5 hardened (ln(mask) thresholds, boundary masks, masked MTP metric, out-of-mask chunk:
`mtpMasked=yes wideEvalNll=27.631 check=ok`). `libima_engine.so` rebuilt (x86_64 11,230,592 B,
arm64-v8a 12,092,984 B). Host tests: 69 (PrototypeTextTest 44), 0 failed, 0 warnings. Verified on
build 480: Training-tab Start on the new library (4 chunks, 64 tokens, full-vocab loss: EMA
17.5645, next-token 13.0427, top-1 1.56%), fresh masked Quick run (same numbers as v1.22.0:
next-token 9.081, top-1 3.7%, MTP top-1 0.0%, unseen 9.051 vs 9.329, checks 7/7), old result
unchanged (see `docs/TESTING.md` §v1.22.1); released as v1.22.1 (release id 498113420, build 480,
`5b28d83b…`).

Done in v1.22.0: vocabulary-masked training loss and evaluation for the automatic prototype.
`ModelConfig.vocabMaskHi` (0 = off) limits the output softmax, next-token NLL, top-1, sampled
softmax negatives, MTP sampled loss and evaluation to output ids `[0, mask)`; JNI `setConfig`
reads it (absent = 0), `modelConfigJson` reports it and `evaluateFile` returns the mask it scored
with. `AutoPrototype.train` sets `vocabMaskHi = vocabSize`, stores `vocabLossMask`, sets
`evalUniformNll = ln(mask)` with `evalUniformLabel`, names the mask in the ready detail and the
history, and `previousLine` compares loss values only when both runs scored the same ids (else
`loss not compared (…)` + speed delta). Old results render unchanged. `libima_engine.so` rebuilt
for both ABIs (x86_64 11,229,504 B, arm64-v8a 12,092,456 B); host harness selftest/learn extended
(`vocabMask … check=ok`). Host tests: 64 (PrototypeTextTest 39), 0 failed, 0 warnings. Verified on
build 479 (see `docs/TESTING.md` §v1.22.0); released as v1.22.0 (release id 498085740, build 479,
`39d53adc…`).

Done in v1.21.0: the manual-check `Length: 24 / 64 / 128 tokens` spinner and `Stop at ACL boundary`
switch are saved in `PrototypePrefs` (`proto_manual_len`, `proto_manual_boundary`; defaults 24
tokens / on) and restored after a tab switch, an activity recreation and a new app process; the
Dashboard adds `Train more (continue, same budget)` (shown while a valid checkpoint exists), which
sets Continue with `Latest valid` and starts the run. No engine, tokenizer, JNI or native library
change. Host tests: 59 (PrototypeTextTest 34), 0 failed, 0 warnings. Verified on build 478 (see
`docs/TESTING.md` §v1.21.0); released as v1.21.0 (release id 498063659, build 478, `8a219cee…`).

Done in v1.20.0: the engine can pass an ACL scope boundary instead of stopping at it
(`Model::generate(..., stopAtBoundary)`, `GenerationResult.firstBoundaryStep`; JNI
`Native.generate` takes the flag; `libima_engine.so` rebuilt for arm64-v8a and x86_64 after build
476 showed the old prebuilt library was still packaged; the host harness `engine/host/host_main.cpp`
checks the stop-off run after the audit: `boundaryStopOff tokens=32 stoppedByBoundary=no
firstBoundaryStep=2 maskTokens=32 inMask=yes samePrefix=yes check=ok`). The automatic run adds one longer sample
of the best prompt (up to 64 tokens, boundary stop off) and the manual check gets a 24/64/128-token
length spinner and a Stop at ACL boundary switch; the Dashboard card, report and manual output
show the boundary stop state and after how many tokens the ACL boundary fired. Host tests: 59
(PrototypeTextTest 34). Verified on build 477 (see `docs/TESTING.md` §v1.20.0); released as
v1.20.0 (release id 498039660, build 477, `3186aece…`).

Done (post-v1.19.1 verification, no app change): the remaining v1.19.1 priority 4 items were
exercised on build 474 with a virtual SD card. The 512 MB card (`sdcard.img` + its overlay
`sdcard.img.qcow2` in `~/.android/avd/ima_test.avd/`) now mounts on plain emulator starts, so the
storage folder is `ima_sd` on the card (Settings `microSD (SDCARD)`). On the card: tokenized
`test.csv` (`test.csv_9331.tokens`, full SHA-256 `fb0efecebfaf…`, identical to
`test.csv_63105.tokens`); continued Quick run from bound `proto_1225_183855` on the SD stream
(same bytes, other name) READY 139 s at token 2,020, report `token stream: test.csv_9331.tokens
(52,347 tokens, microSD)` (the removable-SAF report branch), checkpoint `proto_1225_191506`;
manual save after loading unbound `proto_1225_144823` (`MANUAL_1225_192056`, `stream: not
recorded`, hint without the clause, deleted again); fresh-weights Quick run READY 156 s,
checkpoint `proto_1225_192310`. Card files, persisted SAF permission and target survived a cold
reboot. Details: `docs/TESTING.md` "v1.19.1 post-release verification".
Done in v1.19.1: the Dashboard Continue hint names the different-stream refusal only when the
checkpoint records a stream (`PrototypeFormat.continueHint` takes `streamRecorded`;
`DashboardScreen` passes `load.stream != null`), and the report prints `SAF folder` instead of
`microSD` for a SAF folder on non-removable storage (`tokenStreamStorage` = `saf_folder`).
Priority 4 was mostly exercised on builds 473/474: a SAF-folder token stream (`test.csv_63105.tokens`,
52,347 tokens), continued Quick runs on it from an unbound and from a bound checkpoint (the
identity over a SAF document and the SAF descriptor seek), a mismatch refusal on the SAF stream,
the hint in both variants, and export then re-import of a bound checkpoint with `stream.json`
(Verify `manifest + blobs verified, loaded`; imported copy deleted again). `PrototypeTextTest`
now has 30 tests (55 host tests in total). Verified on builds 473/474; released as v1.19.1
(GitHub release id 497973367). A test-and-docs audit follow-up simplified one test assertion
and corrected the SAF-stream wording (12-hex fingerprint match, not a full hash comparison);
`dist/` and the release asset keep the emulator-verified build 474 (a rebuild differs only in
the embedded VCS-info entry). See the build status table and `docs/TESTING.md` §v1.19.1.
Done in v1.19.0: continued prototype runs check the token stream the checkpoint trained on —
`StreamIdentity` (SHA-256 of the whole stream file, name, bytes, tokens) is written into the
checkpoint sidecar `stream.json` by every prototype run (and into manual saves while the session
stream is known), and a continued run refuses a checkpoint whose recorded stream differs from the
selected stream before loading it (`PrototypeFormat.streamMismatchError`, host-tested;
`StreamIdentityTest` 6 tests, `PrototypeTextTest` 29 tests). Checkpoints cards show
`stream: <name> · <sha12>… · <tokens> tokens` or `stream: not recorded`; the result stores
`streamSha256`; the Dashboard hint names the different-stream refusal. Verified on build 472;
released as v1.19.0 (GitHub release id 497943820). See the build status table and
`docs/TESTING.md` §v1.19.0.
Done (documentation maintenance after v1.18.1): `docs/ARCHITECTURE.md` trimmed from 563 to 499
lines where it repeated the README — the prototype pipeline steps (now the call structure with
method and key names; behaviour, text and measured values stay in the README), the checkpoint
export/import job paragraphs (limits referenced from the README; interface and job-state details
kept) and the app-side held-out evaluation repetition; a header sentence states the split
between README (behaviour, text, measurements) and ARCHITECTURE (structure, interfaces, data
flow, decisions); the repository layout points to the README for the engine and tokenizer map
and keeps only the app source roles; interface facts that only ARCHITECTURE recorded stay (the
`Os.lseek` stream seek to `resumeTokens × 4` bytes, `train_resume_tokens` and the other `train_*`
settings read back by `TrainingService`, the `showCkptChoices`/`loadingChoices` rebuild guard,
the `Engine.training` pre-check); the stale `PrototypeTextTest` count (24) was removed. The large
Kotlin files
were split in v1.13.0 (`Core.kt`, `ScreensA.kt`, `ScreensB.kt` removed); `Auto.kt` was split in
v1.15.0 and v1.17.1 (`AutoPrototype` 666 lines, `PrototypeReport` 390 lines, `PrototypeStore`
137 lines, `PrototypeFormat` 89 lines). No code, build or release change.
Done in v1.18.1 (v1.18.0 audit pass): the `PrototypeFormat` header comment names the Dashboard
and plain-field inputs; `continueHint` formats the token count once (same strings, hint read on
the device); the `Latest valid` branch was observed on the emulator on build 471
(`Latest valid: proto_1225_161931`, hint `Continue (latest valid checkpoint): … from token
1,523 …`) and the chosen checkpoint was restored and kept across a relaunch; documentation
consistency fixes (CHANGELOG dates follow its UTC convention — v1.18.0 and v1.18.1 work is
2026-12-26 UTC; `./gradlew` build command; line counts; README wrap; the unknown-length stream
guard case is documented as a known limitation).
Done in v1.18.0: the Dashboard hint under the start-mode spinners is correct again — since
v1.17.0 it still said a continued run trains "again from the start of the token stream" — and it
now comes from the pure helper `PrototypeFormat.continueHint`: it names the checkpoint Continue
will load, its processed-token count as the start token (`from token N`), and that a stream that
cannot fill the budget from there is refused before training (host-tested in `PrototypeTextTest`,
now 28 tests). Verified on build 470; the `Latest valid` branch was observed on build 471.
Done in v1.17.1 (v1.17.0 audit pass): `PrototypeFormat.shortStreamError` refuses a stream that
cannot fill the chosen budget from the start position (fewer than `(budget − 1) × chunk + 2`
tokens left) before training, for fresh and continued runs alike; the two stream checks are
public pure helpers with host tests (`PrototypeTextTest` 27 tests); the v1.17.0 docs are
corrected (measured unseen range, held-out text, file map, "not exercised" list) and the
checkpoint/stream caveat is documented. Verified on build 469, including a continued Quick run
from the pre-v1.17.0 continued checkpoint `proto_1225_144823` (`starts at token 1,024`).
Done in v1.17.0: continued prototype runs train the next part of the token stream — the stream
offset is the checkpoint's processed-token count, recorded as `streamOffset` and shown as
` · starts at token N`, with a clear error when the stream ends there; the unseen evaluation
starts at `streamOffset + trained tokens` (fixing the overlap with already trained tokens that
continued runs had before). Verified on build 468.
Done in v1.16.1 (v1.16.0 audit next pass): `PrototypeStore` is the only writer of `prototype.json`,
`prototype_history.json` and `manual_check.json` — `saveManualCheck` and `historyBeforeRun` (the
single first-use seeding rule) replace the direct file writes in `Auto.kt`, the result cache is
keyed by directory, and internal `File` overloads let 10 host JVM tests (`PrototypeStoreTest`)
cover the store rules in temporary directories; verified on build 467, including the first
fresh-weights Quick run through the new layers.
Done in v1.16.0 (v1.15.0 review priority 5): the prototype result layer is one-way — files in
`PrototypeStore`, pure helpers in `PrototypeFormat`, text in `PrototypeReport`, pipeline in
`AutoPrototype`, no call back into the pipeline — and 24 host JVM tests (`PrototypeTextTest`,
real `org.json` test dependency) cover the JSON-to-text mapping; verified on build 466.
Done in v1.15.0: the prototype's result text, report, run history and manual-check file moved
out of `AutoPrototype` (`Auto.kt`, 1,116 → 674 lines) into `PrototypeReport` (`PrototypeReport.kt`,
460 lines); file formats, JSON keys, output text and the other screens' entry points unchanged;
verified on build 464. Done in v1.3.0: checkpoint resume for the automatic prototype (fresh weights
/ continue from the latest valid checkpoint, recorded in the result). Done in v1.3.1: Dashboard run history (last 12
runs saved, last 6 shown) and the Long budget measured on the emulator (fresh weights: 512 chunks,
7,968 tokens, 6/6 checks; budget comparison table in `docs/DEVELOPMENT_LOG.md`). Done in v1.4.0:
choose the checkpoint for Continue (latest valid or a chosen valid checkpoint from a spinner).
Done in v1.4.1: loaded screen data restored after a tab switch (Training token list, Vocabulary
source list, Experiments file pickers and description, Hardware GPU probe and benchmark), and the
Checkpoints list no longer redraws on every 1.5 s tick. Done in v1.5.0: plain-text Dashboard
report (view, copy, share). Done in v1.6.0: checkpoint export as a zip archive through Android's
document picker, and corrected Settings About text. Done in v1.7.0: checkpoint import from a zip
archive (document picker, manifest and size checks, existing name refused). Done in v1.8.0:
document-picker results and the current tab survive activity recreation or process death while a
picker is open (pending request and tab saved in the instance state, dispatched to
`Screen.onPick`). Done in v1.9.0: checkpoint import/export job state (progress, result, busy
flags) moved to the process-wide `CheckpointJobs` object; a recreated activity shows a running
job and refuses a second import or export until it ends. Done in v1.10.0: the app calls the
parallel Rust file encoder (`nativeEncodeFile`, rebuilt `libima_tokenizer.so`) for internal raw
files in Training "Tokenize raw file…" and in the Automatic prototype tokenize step, with the
same stream layout as the Kotlin encoder; the new stream becomes the selected token stream and
the last tokenization result stays on the Training Run control line while idle. Done in v1.11.0:
the dataset manifest records the config and split of each downloaded file (`config`, `split`
from the dataset card globs and the served splits, resolved by `ConfigSplitIndex` in
`ConfigSplit.kt`, built by `Datasets.configSplitIndex`, with 9 host JVM tests); the
Datasets screen shows the config/split names on the dataset card, tags each file row, keeps the
dataset card above the file list, and lists `[config/split]` in the Transfer status manifest;
old entries show `config/split unknown`. Done in v1.12.0: the Dashboard prototype's budget, start
mode and Continue checkpoint choice are saved in the app settings (`proto_budget`,
`proto_start_mode`, `proto_continue_ckpt`, through `PrototypePrefs` in `PrototypePrefs.kt`) and
restored after a tab switch, an activity recreation and a new app process; a chosen checkpoint
that no longer exists falls back to `Latest valid` (verified on the emulator, build 455,
including a continued run from the restored chosen checkpoint). Done in v1.14.0: the automatic
prototype scores the trained session on unseen tokens after the trained part (`Engine.evaluateFile`
/ `evaluateUri` → `Native.evaluateFile`, forward pass only), stores `evalNll`, `evalTokens`,
`evalChunks`, `evalStartToken`, `evalMs`, `evalUniformNll` or `evalError` in the result, and shows
the `unseen:` detail line, the `unseen` check, the report line and the history `eval` value; the
vs-previous line adds `unseen NLL`; verified on builds 459–462 (five Quick runs, checks 7 / 7
passed; final build 462). Done in v1.13.0: `Core.kt`,
`ScreensA.kt` and `ScreensB.kt` were split into one file per object or screen (`Engine.kt`,
`Storage.kt` with `ProfileStore`, `Datasets.kt`, `Tokenizer.kt`, `Experiments.kt`,
`CheckpointStore.kt`, `DashboardScreen.kt`, `DatasetsScreen.kt`, `VocabularyScreen.kt`,
`TrainingScreen.kt`, `HardwareScreen.kt`, `ExperimentsScreen.kt`, `CheckpointsScreen.kt` with
`CheckpointJobs`, `SettingsScreen.kt`); the spinner helpers moved to `Ui.kt`; unused imports and
the old section banners removed in build 458; verified on build 458 (all eight tabs opened).

## Important outstanding issues

* v1.15.1: build 465 has 0 compiler warnings (`Auto.kt` `findTokenStream` dead `d.uri != null`
  test removed; `PrototypeReport` KDoc/visibility notes), 9 host tests pass, and the emulator
  showed the same checks, history, report and Settings text as build 464. Documentation of
  v1.15.0 corrected (one warning in build 464, complete "not exercised" lists, README measured
  row moved into its table, line wraps fixed). Not exercised: no new Quick run on build 465
  (pipeline unchanged apart from the removed SAF-path condition) and a physical phone.
* v1.15.0 split: verified on build 464 (compile with one warning `Condition is always 'true'` in
  `Auto.kt` `findTokenStream`, fixed in v1.15.1; 9 host tests; emulator: restored Dashboard choices
  and READY result, checks 7 / 7, history, report dialog, Settings, a continued Quick run to READY
  with 7 / 7 checks and a new history entry, manual check printed in the report). Not exercised on
  build 464: non-ready results in `otherDetail`/`report` (`stopped`/`error`/`interrupted`/`none`),
  the v1.1.0 compatibility ranking in `sampleRows`, the first-use `saveHistory` seeding,
  `historyLines` for entries without `eval`/start data, the report dialog button labels, the
  pipeline branches the move did not touch (download, vocabulary build, tokenization, SAF paths),
  the inline manual-check box text, and a physical phone. The `docs/ARCHITECTURE.md` trim
  (priority 4) was done later (see the docs-maintenance Done paragraph).
* v1.14.0 held-out evaluation: verified on builds 459–462 with five Quick runs (continue, fresh,
  continue, continue, continue; checks 7 / 7 passed, unseen NLL 12.344 / 11.953 / 12.344 / 12.344
  / 12.344 on 128 tokens, vs-previous deltas +0.391, +0.000, +0.000). Not exercised: evaluation of an SAF/microSD stream (`evaluateUri`),
  a stream that ends at the trained part (`evalError`), an evaluator failure, and the Dashboard
  display of a result saved before v1.14.0 (the branch is a `has()` test on the saved fields; the
  history showed `eval –` for the older runs). The held-out sample is 128 tokens, chunks are not
  cut at EOS, and the measured values stay near the uniform reference 12.453.
* v1.13.0 refactor: build 458 was checked by the compile (0 warnings), the 9 host tests and an
  emulator sweep of all eight tabs (build 457 with a Datasets inspect). Not exercised after the
  move: a training run, a dataset download, an experiment run and checkpoint import/export;
  their code was not changed by the move. `Auto.kt` was later split in v1.15.0.

* v1.12.0 paths not exercised on the emulator: a fresh install (no saved keys; the upgrade with
  missing keys showed the old defaults), a saved Continue mode with no valid checkpoint, and
  checkpoint lists with many entries. Verified on builds 454 and 455 (see `docs/TESTING.md`):
  saved choices kept across a tab switch, a force-stop + relaunch and font-scale activity
  recreations; fallback to `Latest valid` after the chosen checkpoint was deleted, kept across a
  relaunch; a fresh Quick run passed 6/6 checks; on build 455 the restored choice drove a Quick
  continued run from `proto_1225_110754` (checkpoint `proto_1225_114052`, 6/6 checks, history 4
  runs) and a new checkpoint in the list did not replace the chosen one. Emulator state after
  these checks: checkpoints `proto_1225_114052` (1,024 tokens) and `proto_1225_110754` (512
  tokens), Dashboard choices `Quick`, Continue, chosen `proto_1225_110754`, run history 4 runs.
* v1.11.0 paths not exercised on the emulator: a download through the SAF/microSD path with
  config/split (the manifest entry builder is shared with the internal path), the Automatic
  prototype's fresh-state download (it passes the resolved `default` / unknown for `input.txt`),
  and path matching for datasets other than tiny-shakespeare, wikipedia and dolma. Verified on
  build 453 (see `docs/TESTING.md`): tiny-shakespeare card and file rows (non-data files without
  a tag), `test.csv` download stored `[default/test]`, old `input.txt` entry `[config/split
  unknown]`, wikipedia card and file tags, dolma `not reported` state; host JVM unit tests 9/9.
* None known in the v1.5.0 scope. The four tab-switch defects (Training token stream spinner,
  Vocabulary source spinner, Experiments file pickers and description, Hardware GPU probe) were
  reproduced on the v1.4.0 release build and fixed in v1.4.1. The v1.1.0-era display bug for old saved results (candidates
  showing "ids outside" / "readable 0") and the wrong training-check rule were found and fixed in
  v1.2.0. The fresh-process manual check (it used fresh weights) was fixed in v1.2.0 too. The
  silent start-weights dependency on process state was removed in v1.3.0 (explicit, recorded
  start mode).
* v1.3.0 paths not triggered on the emulator: Continue with no valid checkpoint, Continue with a
  vocabulary-lock mismatch, and the Hardware benchmark wrapper on the final build (the scheduler
  section loads through `Engine.schedulerJson()` on the first v1.3.0 build; the benchmark button
  was not pressed).
* `continueFromCheckpoint` cases and audit fixes are recorded in `docs/DEVELOPMENT_LOG.md`
  (v1.3.0 entry, sections 7 and 8).
* v1.4.0 paths not triggered on the emulator: a chosen checkpoint that becomes invalid or is
  deleted before Start, and the vocabulary-lock mismatch error for a chosen checkpoint.
* v1.4.1 paths not triggered on the emulator: a selected token stream / raw source / experiment
  file that is deleted before the next scan (fallback to the clamped previous position), and the
  Vocabulary source list during an active vocabulary build (on the 1.1 MB corpus the build finishes
  in under 2 s, too fast to switch tabs into). The empty Checkpoints message after a rebuild, the
  Training token list during an active run and the Checkpoints redraw after a new checkpoint were
  verified on the final build (see `docs/TESTING.md`).
* v1.9.0 paths not triggered on the emulator: recreation during the export-failure path (partial
  file deletion and its text), a tab switch away from and back to Checkpoints during a running
  job, a job running while a tab other than Checkpoints is restored, process death during a
  worker, and the `always_finish_activities` developer option (it did not destroy the activity
  on this emulator image; recreation was tested with a night-mode or font-scale relaunch).
  Verified on build 40 (see `docs/TESTING.md`): import and export during a night-mode or
  font-scale relaunch showed progress/result on the restored Checkpoints tab, a second job
  during the run was refused (no picker), the same Import tap opened the picker after the import
  job, export archives passed `unzip -t`, `Verify` loaded the imported checkpoint (512 steps /
  512 tokens), and an in-process duplicate import was refused. On build 42 (final APK): tab
  switch kept the verify line and job results, an activity relaunch cleared only the verify
  line, the Export tap after the job opened the picker, cancel kept the status, duplicate
  import refused.
* v1.10.0 paths not exercised on the emulator: the Automatic prototype's parallel branch (it
  reuses an existing token stream; a fresh state with no `.tokens` file is needed), a code-domain
  raw file (the host layout test covers `<|code|>` / `<|/code|>`), SAF/microSD raw input or
  microSD token output (unchanged single-thread path), cancel during tokenization (none
  exists), and the arm64 library on a physical phone. Verified on build 43 (see
  `docs/TESTING.md`): host tokenizer tests (multi-piece > 9 MiB input, 1/2/4 threads, code
  domain on/off, per-piece progress), Training "Tokenize raw file…" for internal `input.txt`
  (480,812 ids, 1.8 MB, `parallel, 4 threads, 1311 ms`) and a 3.2 MB raw file (1,442,432 ids,
  5.5 MB, 3344 ms, four 1 MiB pieces), new stream selected in the picker, and 4-chunk training
  runs on the new streams (valid checkpoints, 64 steps / 64 tokens).
* v1.8.0 paths not triggered on the emulator: the Datasets download-dialog folder picker and
  its download continuation after a recreation, export when the checkpoint vanished while the
  picker was open (and the `(partial file removed)` text), and the `always_finish_activities`
  developer option (it did not destroy the activity on this emulator image; recreation was
  tested with a process kill and a font-scale relaunch). Verified on builds 38 and 39 (see `docs/TESTING.md`): process killed
  while the picker was open → import (valid archive and duplicate refusal), export, cancel,
  Vocabulary text import, Settings and Datasets storage-folder tree pickers and Training token
  import delivered on the restored tab; font-scale relaunch kept the Settings tab; in-process
  cancel, duplicate import, export and Verify worked as before.
* v1.7.0 paths not triggered on the emulator: path traversal and duplicate archive entries, a
  truncated archive, a non-zip file, picker cancel, an `engram_index.bin` magic mismatch, and a
  manifest larger than 64 KB. Verified on the final build (see `docs/TESTING.md`): duplicate-name
  refusal (7 s), a junk archive, a manifest mismatch, a one-space manifest, a partial archive
  missing the other blobs, a 31,999,999-byte `weights.bin`, a valid archive under a new name
  (imported, verified and loaded by the engine) and the resulting card list.
* v1.6.0 paths not triggered on the emulator: export of an incomplete checkpoint (the button
  refuses before opening the picker), a write failure (partial document deletion and failure
  text), and a checkpoint changed during the export (the listing re-check; deleting a checkpoint
  mid-export could not be timed before the write finished, and filling the virtual SD card did
  not make the write fail). Picker cancel, re-export after cancel, duplicate name (` (1).zip`),
  progress, final result, tab-switch persistence and archive integrity were verified on the
  final build (see `docs/TESTING.md`).
* v1.5.0 paths not triggered on the emulator: report of an `error` or `interrupted` run and a
  history with more than 6 saved runs; the Clipboard toast text was not visible in the UI dump
  (the clipboard content itself was verified by pasting it into the Datasets search field). The
  no-result, RUNNING and STOPPED reports, Copy and Share were verified on the final build (see
  `docs/TESTING.md`).
