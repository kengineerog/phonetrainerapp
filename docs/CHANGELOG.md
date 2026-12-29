# IMA Trainer — Changelog

Chronological record of meaningful application changes. Dates are UTC dates from the commit
history (2026-12-24 for 1.0.0–1.1.0; 2026-12-25 for the v1.2.0, v1.3.0, v1.3.1, v1.4.0, v1.4.1,
v1.5.0, v1.6.0, v1.7.0, v1.8.0, v1.9.0, v1.10.0, v1.11.0, v1.12.0, v1.13.0, v1.14.0, v1.15.0, v1.15.1, v1.16.0, v1.16.1, v1.17.0 and v1.17.1 work;
2026-12-26 for the v1.18.0, v1.18.1, v1.19.0, v1.19.1, v1.20.0, v1.21.0, v1.22.0, v1.22.1, v1.23.0, v1.24.0, v1.25.0, v1.26.0, v1.27.0, v1.27.1, v1.28.0, v1.28.1, v1.29.0, v1.29.1, v1.30.0, v1.30.1, v1.30.2, v1.31.0, v1.31.1, v1.31.2, v1.32.0, v1.32.1, v1.33.0, v1.33.1, v1.34.0, v1.34.1, v1.35.0, v1.35.1, v1.36.0, v1.36.1, v1.37.0, v1.37.1, v1.38.0, v1.38.1, v1.39.0, v1.39.1 and v1.40.0 work;
2026-12-27 for the v1.40.1, v1.41.0, v1.41.1, v1.42.0, v1.42.1, v1.43.0, v1.43.1, v1.44.0, v1.45.0, v1.45.1, v1.46.0, v1.46.1, v1.47.0, v1.47.1, v1.47.2, v1.48.0, v1.49.0, v1.49.1, v1.49.2, v1.49.3, v1.49.4, v1.49.5, v1.49.6, v1.49.7, v1.49.8, v1.49.9, v1.49.10, v1.49.11, v1.49.12, v1.49.13, v1.49.14, v1.49.15, v1.49.16, v1.49.17, v1.49.18, v1.49.19, v1.49.20, v1.49.21, v1.49.22, v1.49.23 and v1.49.24 work; 2026-12-28 for the v1.49.25, v1.49.26, v1.49.27, v1.49.28, v1.49.29, v1.49.30, v1.49.31, v1.49.32, v1.49.33, v1.49.34, v1.49.35, v1.49.36, v1.49.37, v1.49.38, v1.49.39, v1.49.40, v1.49.41, v1.49.42, v1.49.43, v1.49.44, v1.49.45, v1.50.0 and v1.50.1 work).

## v1.50.1 — 2026-12-28

**Audit follow-up to v1.50.0: field-based merge duplicates, merge failure toast, dialog text, doc corrections (v1.50.1).** The single read-only audit of the v1.50.0 work (SPEC 8/10, DESIGN 7/10, CORRECTNESS 7/10, QUALITY 7/10) found that `merge_json` compared entries by exact JSON value: a stored entry saved before v1.49.25 (13 fields, no probe fields) exported with `csv()` and merged back was never equal to its imported 17-field row, so Merge duplicated legacy runs, and `9` did not match `9.0`. Since v1.50.1 an imported entry is dropped when its canonical 17-field form (`entry_value` readers, time fallback 0) equals a kept entry's; the stored entry stays unchanged. A failed or unusable merge call now toasts `Could not merge the run history` instead of the save-failure text; the dialog ends `A run that is already stored is skipped.`; two stale KDocs are fixed; `RUST_MIGRATION.md` lists the Rust core as 8,977 lines; the v1.50.0 emulator A-step wording and the `baseline.profm` wording are corrected. `ima_core` 0.25.1, `libima_core.so` rebuilt (829,880 / 929,016 B, 107 exports), versionCode 133. History entry format (17 fields), CSV format, checkpoints, token streams, settings keys and the engine are unchanged.

- **`protohistory.rs`.** New `canonical_entry(v)` / `already_kept(kept, a)` helpers: objects compare by their canonical 17 fields (`entry_value(o, 0)`), non-objects by JSON value; one shared `array_of(text)` helper now does the history-array parse for `append_json`, `csv` and `merge_json`. 1 new Rust test `merge_matches_legacy_thirteen_field_entries_by_fields` (96 Rust tests).
- **`PrototypeHistoryImport.kt`.** `confirmMessage(stored, incoming)` with stored runs now ends `…or merge the N runs into it? A run that is already stored is skipped.`; new `mergeFailedToast()` = `Could not merge the run history`.
- **`DashboardScreen.kt`.** `mergeImported` toasts `mergeFailedToast()` when `PrototypeHistoryText.merge` returns no history; KDocs of `importHistory`, `showImportConfirm` and `mergeImported` updated (the busy re-checks are guards; `mergeImported` re-reads the stored history as a guard); the `PrototypeHistoryImport` header names `mergeImported`.
- **`app/build.gradle.kts`.** versionCode 132 → 133, versionName 1.50.0 → 1.50.1. `ima_core` 0.25.0 → 0.25.1 (version test in `lib.rs` follows).
- **Emulator harness (outside the repo).** `run1501.sh` started the AVD; `settle1501.py` tapped `Wait` on the recurring `Application Not Responding` dialogs and was stopped; `settings put global hide_error_dialogs 1` then stopped the dialogs. `emu1501.py` installed the APK, pushed the CSV files, launched the app (Dashboard at t=14.6 s) and read A (`newest first (3 runs)`, `A ok=True`); its picker helper tapped the `ima_sd` breadcrumb instead of scrolling the file list, so the `merge_three.csv` import did not happen in that script (`B` printed the picker texts). `emu1501b.py` closed the picker, picked `merge_four.csv` and opened the dialog (`[C] confirm: title=True …, buttons=['CANCEL', 'MERGE', 'REPLACE']`); the script was stopped while that dialog was open. `emu1501c.py` tapped `MERGE` in the open dialog (C), imported `merge_four.csv` again (D) and ran the scroll pass (E): `EMU1501C_VERDICT ok=True`. Screenshots: `shot1501_c_dialog.png`, `shot1501_c_after.png`.
- **Emulator (main AVD, API 37, v1.50.1 over the v1.50.0 data):** `ima_test` AVD (API 37, x86_64; `emu1501.py`, `emu1501b.py`, `emu1501c.py` and the scroll pass in `emu1501c.py`, outside the repo). A fresh AVD boot showed `Application Not Responding` dialogs (`Wait`); `hide_error_dialogs` was set to 1 on the AVD to stop them. v1.50.1 (versionCode 133) was installed with `adb install -r` over the v1.50.0 data (no data clear; 3 stored runs in Replace file order: `imp_1228_one`, `merge_new_a`, `merge_new_b`), `merge_three.csv` (those 3 rows) and `merge_four.csv` (the 3 rows plus `merge_new_c` at 1798507200000) were pushed to `/sdcard/Download/` and `/storage/0000-0000/ima_sd/`. `am start` → Dashboard on screen at t=14.6 s; history block `RUN HISTORY — newest first (3 runs)` (A ok). Import of `merge_three.csv` was not completed on the device: the harness picker helper tapped the `ima_sd` breadcrumb instead of scrolling the file list, so the script did not reach the file below the fold (the helper scrolls after the fix; a CSV whose rows are all stored was merged in step D instead). Import of `merge_four.csv` → dialog `Import run history` with `Replace the stored run history (3 runs) with the 4 runs in this CSV file, or merge the 4 runs into it? A run that is already stored is skipped.` and buttons `MERGE`, `CANCEL`, `REPLACE` (screenshot `shot1501_c_dialog.png`) → `MERGE` → history block `RUN HISTORY — newest first (4 runs)` (screenshot `shot1501_c_after.png`) → export dialog 4 rows, 627 chars, checkpoints `merge_new_c`, `merge_new_b`, `merge_new_a`, `imp_1228_one`, newest first (C ok). Import of `merge_four.csv` again (all 4 runs already stored) → dialog `Replace the stored run history (4 runs) with the 4 runs in this CSV file, or merge the 4 runs into it? A run that is already stored is skipped.` → `MERGE` → history block still `RUN HISTORY — newest first (4 runs)`, export dialog 4 rows, 627 chars, the same CSV text (no run added; D ok). Scroll pass (`emu1501c.py`): heading `RUN HISTORY — newest first (4 runs)`, rows #1 `12-28 17:20 · Quick 32 chunks · from merge_new_b (512 tokens before)`, #2 `16:20 … from merge_new_a`, #3 and #4 fresh weights, and both buttons `Import history (CSV)…` / `Export history (CSV)` (E ok). 0 app crash lines; harness verdict `EMU1501C_VERDICT ok=True`. Toasts (2 s) were not caught in a dump. `hide_error_dialogs` was set back to 0 after the run.
- **Checks.** Rust: 96 tests pass (was 95); Rust core 8,977 lines (was 8,930). Host JVM: 308 tests in 37 classes, 0 failed (`CoreHistoryTest` 17, +1 `mergeMatchesLegacyThirteenFieldEntries`; `PrototypeHistoryImportTest` 7, updated texts); build 579: BUILD SUCCESSFUL in 6m 50s, `grep -c '^w: '` = 0 (`g1501_build.log`; the tool call was cut at 295 s while the test task ran, Gradle finished and logged BUILD SUCCESSFUL, no `EXIT=` line). APK 12,719,109 B (was 12,717,397), SHA-256 `9e3a257718ea333cf62bad532ac879393f0b691f32c619898ec7a189179da2a1`; 891 entries; 6 changed vs v1.50.0: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`, `assets/dexopt/baseline.prof` 2,439 → 2,438 B, `classes.dex` 9,063,052 → 9,063,200 B and both `libima_core.so`; `libima_engine.so`, `libima_tokenizer.so`, `assets/dexopt/baseline.profm` identical. Kotlin 55 files / 10,963 lines (was 10,957); tests 37 / 6,740 (was 6,712).
- **Updater:** The updater card was not opened in this run. The updater code did not change since v1.49.45, where the card read `Installed: v1.49.45 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.45 (latest release: v1.49.45).`, `Last check: 2026-12-28 17:28:27` after `Check now`; `Install update` and the system installer were not exercised on a newer release.
- **Compatibility.** History entry format (17 fields), CSV format, checkpoints, token streams, settings keys, the engine and the other 106 JNI exports unchanged; rollback = revert the v1.50.1 commits (`02c120e`, `b5a088a`, docs).

## v1.50.0 — 2026-12-28

**Merge option for the run-history CSV import (v1.50.0).** When the stored history already holds runs, the `Import run history` dialog now offers `Merge` next to `Replace` and `Cancel`. `Merge` keeps the stored runs and adds the new imported runs: an imported run equal to a kept run (a stored one or an earlier imported one) is skipped, the result is ordered newest first by `time` (an equal time keeps the stored run first) and holds at most 32 runs (the oldest are dropped). Merging the same CSV file twice adds nothing. The rule is in the Rust core (`protohistory::merge_json`, new JNI export `nativeHistoryMerge`): `ima_core` 0.24.3 → 0.25.0, `libima_core.so` rebuilt for `arm64-v8a` (802,576 → 828,648 B) and `x86_64` (903,784 → 927,272 B), 106 → 107 JNI exports. `Replace` / `Import` are unchanged (they keep the CSV file order). History entry format (17 fields), CSV format, checkpoints, token streams, settings keys and the engine are unchanged; versionCode 132. A history merged by v1.50.0 stays readable by v1.49.45.

- **`protohistory.rs`.** New `merge_json(stored_array_json, imported_array_json) -> (String, usize)`: stored entries are kept unchanged; an imported entry is dropped when its canonical 17-field form equals a kept entry's (a stored entry or an earlier imported entry; JSON value equality in v1.50.0, field-based since v1.50.1, so an export → import round trip of the same runs — also legacy 13-field ones — adds nothing); stable sort by `time` (`opt_long(o, "time", 0)`; non-objects and timeless entries count as time 0 and go last) newest first; capped at `MAX` = 32; returns the array text and the number of imported entries in the result. Invalid or non-array inputs count as empty, like `append_json`. 3 Rust tests (`merge_adds_imported_runs_newest_first_without_duplicates`, `merge_caps_at_thirty_two_and_counts_only_kept_imports`, `merge_keeps_loose_values_last_and_counts_file_duplicates_once`).
- **JNI.** `bridge.rs`: `nativeHistoryMerge(stored, imported)` → `String[2]` = merged array JSON text, added count text (107 exports); the `lib.rs` version test follows 0.25.0; `CoreNative.historyMerge(storedJson, importedJson)` fail-safe wrapper.
- **`PrototypeHistoryText.kt`.** New `MergedHistory(history, added)` and `merge(stored, imported)`: parses the two core strings; null history on a failed or unusable answer.
- **`PrototypeHistoryImport.kt`.** `confirmMessage(stored, incoming)` with stored runs now reads `Replace the stored run history (29 runs) with the 2 runs in this CSV file, or merge the 2 runs into it?`; new `mergeButton()` = `Merge`; new `mergedToast(added, total)` = `Merged 2 runs: 4 runs stored`, or `No new runs: every imported run is already stored or older than the newest 32 runs`.
- **`DashboardScreen.kt`.** `showImportConfirm` adds the neutral `Merge` button when runs are stored; new `importBusy()`, `replaceImported(arr, n)` and `mergeImported(arr)`. `mergeImported` reads the stored history again when `Merge` is tapped (a run can finish while the dialog is open) and writes the merged array through `PrototypeStore.replaceHistory`.
- **`app/build.gradle.kts`.** versionCode 131 → 132, versionName 1.49.45 → 1.50.0.
- **Emulator harness (outside the repo).** `emu1500.py` (outside the repo) installed the release APK with `adb install -r`, pushed `merge_three.csv` and drove steps A–D through `uiautomator dump` taps. Step A expected the import/export buttons in the same dump as the history heading; the heading `RUN HISTORY — newest first (2 runs)` was read with one row visible and the buttons below the fold, so A printed `ok=False`. Step D expected `Replace` to sort by time; `Replace` keeps the CSV file order by design (`Run 1`…`Run 3`), so D printed `ok=False` with the exported checkpoints `imp_1228_one`, `merge_new_a`, `merge_new_b`. B and C passed (`B ok=True (rows=4 chars=653)`, `C ok=True (rows=4 chars=653 same_csv=True)`). `emu1500.py` wrote `shot1500_a_before.png`, `shot1500_b_dialog.png` and `shot1500_b_after.png`; `peek1500.py` scrolled the history block again (heading `RUN HISTORY — newest first (3 runs)`, rows #1–#3, both buttons). `run1500.sh` waited for the booted AVD load average to fall below 1.5 before the harness started.
- **Emulator (main AVD, API 37, v1.50.0 over the v1.49.45 data):** `ima_test` AVD (`emu1500.py`, outside the repo): v1.50.0 (versionCode 132) installed with `adb install -r` over the v1.49.45 data (the stored history held the 2 runs imported in v1.49.45: `imp_1228_one`, `imp_1228_two`); `merge_three.csv` (3 runs: a copy of `imp_1228_one` plus new `merge_new_a` at 1798500000000 and `merge_new_b` at 1798503600000) pushed to `/sdcard/Download/` and `/storage/0000-0000/ima_sd/`; no data clear. `am start` → Dashboard on screen (texts include `Start`), history block `RUN HISTORY — newest first (2 runs)` (one row was visible in that dump; the import/export buttons were below the fold. Rows and both buttons were re-read in a scroll pass after step D, in the 3-run state). `Import history (CSV)…` → picker → `merge_three.csv` → dialog `Import run history` / `Replace the stored run history (2 runs) with the 3 runs in this CSV file, or merge the 3 runs into it?` with buttons `MERGE`, `CANCEL`, `REPLACE` (screenshot `shot1500_b_dialog.png`) → `MERGE` → history block `RUN HISTORY — newest first (4 runs)` (screenshot `shot1500_b_after.png`, row `#1 12-28 16:20 · Quick 32 chunks · from merge_new_a (512 tokens before)`) → export dialog 4 rows, 653 chars, checkpoints in order `merge_new_b`, `merge_new_a`, `imp_1228_one`, `imp_1228_two` (B). Second import of the same file → dialog names the 4 stored runs → `MERGE` → history block still `RUN HISTORY — newest first (4 runs)`, export dialog 4 rows, 653 chars, the same CSV text (duplicates skipped; C). Third import → `REPLACE` → `RUN HISTORY — newest first (3 runs)`, export dialog 3 rows, 518 chars, checkpoints `imp_1228_one`, `merge_new_a`, `merge_new_b` (file order, as `Replace` documents); `peek1500.py` then read the 3 rows and both buttons in the scroll pass (D). 0 app crash lines. Harness `EMU1500_VERDICT ok=False`: its A check wanted the import/export buttons in the same dump as the heading (they sit below the rows) and its D check expected time order after `Replace` (Replace keeps the file order); B and C printed `ok=True`. Toasts are 2 s long and were not caught in a dump (their texts are pinned by `PrototypeHistoryImportTest`). On this fresh AVD boot the guest load average rose to 30 and the system showed `Pixel Launcher isn't responding` and `System UI isn't responding` dialogs; the launcher dialog was closed with `Close app`, the System UI dialog with `Wait`, and the harness started when the load average fell below 1.5 (49 × 6 s).
- **Checks.** Rust: 95 tests pass (was 92); Rust core 8,930 lines (was 8,789). Host JVM: 307 tests in 37 classes, 0 failed (`CoreHistoryTest` 16, +2; `PrototypeHistoryImportTest` 7, +1); build 578: BUILD SUCCESSFUL in 2m 58s, EXIT=0, `grep -c '^w: '` = 0 (`g1500_build.log`). APK 12,717,397 B (was 12,691,873), SHA-256 `2ba8f4dd3e5e957906f9a465465b299f62639974e645a9ee9cce96bcf721c4e2`; 891 entries; 7 changed vs v1.49.45: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`, `assets/dexopt/baseline.prof` 2,449 → 2,439 B, `assets/dexopt/baseline.profm` 229 B (content changed, size unchanged), `classes.dex` 9,060,260 → 9,063,052 B and the two `libima_core.so` files; `libima_engine.so` and `libima_tokenizer.so` identical. Kotlin 55 files / 10,957 lines (was 10,876); tests 37 / 6,712 (was 6,629).
- **Updater:** The updater card was not opened in this run. The updater code did not change since v1.49.45, where the card read `Installed: v1.49.45 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.45 (latest release: v1.49.45).`, `Last check: 2026-12-28 17:28:27` after `Check now`..
- **Compatibility.** History entry format (17 fields), CSV format, checkpoints, token streams, settings keys, the engine and the other 106 JNI exports unchanged; rollback = revert the v1.50.0 commits (`96a76cf`, `cd088db`, docs).

## v1.49.45 — 2026-12-28

**Cold-start fix: the engine session now starts on a worker thread (v1.49.45).** The single read-only audit of the v1.49.44 completion (scores SPEC 7/10, DESIGN 6/10, CORRECTNESS 6/10, QUALITY 5/10) named the one user-visible defect of the fresh-data emulator pass: `Engine.init` called `ensure()` (`Native.create()` → new `Model`, 256M parameters) on the UI thread inside `MainActivity.onCreate`, so the first launch after an install could take longer than the 5 s input timeout and show the system dialog `IMA Trainer isn't responding` (InputDispatcher: `spent 13563ms processing FocusEvent(hasFocus=true)`). `Engine.init(ctx)` now only binds the application context and starts `Engine.warmUp()` (worker thread `ima-engine-warmup`: `ensure()`, then the saved scheduler profile and excluded core); `Engine.refreshStatus()` never builds the session on the caller's thread and reports the cached status with state `starting` (`EngineStart.pendingStatus`) until it exists. On the API 37 AVD the first launch after `pm clear` showed no ANR dialog (InputDispatcher: `spent 3655ms processing FocusEvent(hasFocus=true)`) and the session was built (`75.9 MB (params 32 MB + optimizer 32 MB + KV 3.0 MB)`). The last inline CSV-import toasts moved into `PrototypeHistoryImport` with a test; the v1.49.44 doc statements named by the audit are corrected. Kotlin only: `ima_core` stays 0.24.3, `libima_core.so` identical, versionCode 131; history entry format, CSV text format, checkpoints, token streams, settings keys, the engine and the 106 JNI exports are unchanged.

- **`Engine.kt`.** `init(ctx)` = `app = ctx.applicationContext` + `warmUp()`; new `warmUp()` (guarded by `warming` / `warmLock`) starts a worker thread (`ima-engine-warmup`) that calls `ensure()` and then applies the saved scheduler profile and excluded core; a failed creation (`Native.create()` returned 0) stays marked as warming, so the 1.5 s UI ticker does not retry it. `refreshStatus()`: when `ptr == 0` it calls `warmUp()` and returns `EngineStart.pendingStatus(statusJson)` (cached status with state `starting`), never `ensure()` on the caller's thread.
- **`EngineStart.kt` (new).** Pure rule `pendingStatus(cached)`: the cached status JSON with state `starting` (`{}` when the cached text is not a JSON object). `EngineStartTest` (2 host tests).
- **`PrototypeHistoryImport.kt`.** New `cancelToast()`, `readErrorToast()`, `notUtf8Toast()`, `coreErrorToast(reason)` and `saveFailedToast()`; `DashboardScreen` calls them instead of inline strings. `PrototypeHistoryImportTest` adds `failureToastsNameTheReason` (5 → 6 tests).
- **`app/build.gradle.kts`.** versionCode 130 → 131, versionName 1.49.44 → 1.49.45.
- **Docs corrections (v1.49.44 statements).** The harness text names the script that did each part, the CSV locations say which files were in `ima_sd` only, cold starts in the next 15 minutes are named (the 16:36 cold start opened the Dashboard in 3 s), and `PROJECT_STATUS` records the locale run as `exit 3` (all checks true except `ckpt_de`).
- **Emulator harness (outside the repo).** `emu1545.py` (install v1.49.45 → `pm clear` → launch watch → empty block → import → updater) started on the freshly booted AVD; the guest was overloaded (load average 15), the system showed `System UI isn't responding`, the script's focus watch counted that dialog, and the script was stopped. `fresh1545.py` (`pm clear`, `pm grant POST_NOTIFICATIONS`, `am start`, focus polled every 0.3 s for 25 s, Dashboard dumps, scroll pass, `dumpsys activity lastanr`, the InputDispatcher line from logcat) and `rest1545.py` (empty block, import of `imp_two.csv` → `IMPORT` → export dialog, Settings updater card, then `Check now` after the release was created) ran on the same emulator after the load fell.
- **Emulator (main AVD, API 37, fresh app data):** On the API 37 x86_64 AVD (v1.49.44 → v1.49.45 installed, versionCode 130 → 131; `pm clear com.iqmax.ima` and `pm grant com.iqmax.ima android.permission.POST_NOTIFICATIONS` before the measured launch, so the permission dialog did not cover it): first launch after the data wipe at 17:22 — `am start` → `MainActivity` focused, the focus polled every 0.3 s for 25 s saw no `isn't responding` dialog (`dumpsys activity lastanr` was empty), InputDispatcher: `7226380 com.iqmax.ima/com.iqmax.ima.MainActivity spent 3655ms processing FocusEvent(hasFocus=true)` (v1.49.44 on the same AVD: `spent 13563ms` and the `IMA Trainer isn't responding` dialog); the Dashboard showed the empty run-history block and a scroll pass read state `idle`, `0 / ∞ · session 0.0 s` and the RAM row `75.9 MB (params 32 MB + optimizer 32 MB + KV 3.0 MB)` — the worker thread built the session (the state text `starting` was not caught in a dump: the state row is below the fold and each dump takes seconds; the rule is pinned by `EngineStartTest`); 0 app crash lines. (B) `Import history (CSV)…` → picker in its last folder `ima_sd` → `imp_two.csv` → dialog `Import run history` / `Load the 2 runs from this CSV file into the run history?` (`IMPORT` / `CANCEL`) → `IMPORT` → `RUN HISTORY — newest first (2 runs)` and export dialog 2 rows, 468 chars (first row `1798496585508,32,fresh,,0,512,15.3133,…`). The first harness start (`emu1545.py`, right after the emulator boot) ran while the guest was overloaded (load average 15): the system showed `System UI isn't responding` and later the POST_NOTIFICATIONS `Allow` dialog; that run was stopped and the checks above ran after the load fell (load 0.69)..
- **Checks.** Host JVM: 304 tests in 37 classes, 0 failed (`EngineStartTest` 2, `PrototypeHistoryImportTest` 6); build 577: BUILD SUCCESSFUL in 2m 54s, EXIT=0, `grep -c '^w: '` = 0 (`g1545_build.log`); Rust unchanged (92 tests passed in v1.49.44). APK 12,691,873 B (was 12,689,997), SHA-256 `ff02cd3463117b6ce39d4ccb6f1f2ee4fbed9e89ce054285bcc2dd222fe54bf5`; 891 entries; 5 changed vs v1.49.44: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`, `assets/dexopt/baseline.prof` 2,443 → 2,449 B, `assets/dexopt/baseline.profm` 228 → 229 B, `classes.dex` 9,058,388 → 9,060,260 B; the six `.so` files identical. Kotlin 55 files / 10,876 lines (was 54 / 10,792); tests 37 / 6,629 (was 36 / 6,588).
- **Updater:** v1.49.45 Settings card read `Installed: v1.49.45 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.45 (latest release: v1.49.44).`, `Last check: 2026-12-28 17:21:57` before the v1.49.45 release existed; after release 501713961 was created, a tap on `Check now` refreshed the card to `Up to date: v1.49.45 (latest release: v1.49.45).`, `Last check: 2026-12-28 17:28:27`.
- **Compatibility.** History entry format (17 fields), CSV text format, checkpoints, token streams, settings keys, the engine and the 106 JNI exports are unchanged; rollback = revert the v1.49.45 commits (`9469aeb`, `a82faab`, docs).

## v1.49.44 — 2026-12-28

**Run-history CSV import audit follow-up: the import runs off the UI thread, negative counters are refused, the import texts are tested, and the empty history block explains itself (v1.49.44).** The single audit of v1.49.43 (scores SPEC 8/10, DESIGN 7/10, CORRECTNESS 7/10, QUALITY 6/10) named the gaps fixed here: the picker result read, decoded and parsed the CSV on the UI thread; negative whole-number cells (`time_ms`, `budget_chunks`, `resumed_tokens`, `trained_tokens`, `vocab_loss_mask`) passed validation; the busy state was not checked again on `Replace`; the dialog and toast texts had no test; the empty run-history block showed only the import button; and the `ok`-without-array branch of `PrototypeHistoryText.importCsv` gave a misleading text. `ima_core` 0.24.2 → 0.24.3, `libima_core.so` rebuilt, versionCode 130. The history entry format (17 fields), the history cap (32), the CSV columns and order, checkpoints, token streams, settings keys and the JNI interface are unchanged.

- **`DashboardScreen.kt`.** `importHistory` reads the file, decodes it and calls the core on a worker thread (`thread { … act.runOnUiThread { … } }`); the dialog and the write run on the UI thread. The busy guard (`A run is active. Import the history after it ends.`) is checked before the read, again before the dialog opens and again on `Replace` / `Import`. The confirmation dialog moved into `showImportConfirm(arr)`. With no stored run the block shows `RUN HISTORY — no runs stored yet` and `Import a run-history CSV file to start with an earlier history.` above the button. `MAX_CSV_BYTES` and `readCsvBytes` are removed.
- **`PrototypeHistoryImport.kt` (new).** Pure Kotlin rules of the import: `MAX_BYTES` = 256 KiB and `read(ins)` (null when the stream fails or exceeds the cap), `decode(bytes)` (strict UTF-8), `busyMessage(running, training)`, `confirmMessage(stored, incoming)` (`Replace the stored run history (29 runs) with the 2 runs in this CSV file?` / `Load the 2 runs from this CSV file into the run history?`), `confirmButton(stored)` (`Replace` / `Import`), `importedToast(n)` (`Imported 2 runs`).
- **`PrototypeHistoryImportTest.kt` (new).** 5 host JVM tests: read cap (exactly 256 KiB accepted, 256 KiB + 1 refused, a failing stream gives null), strict UTF-8 decode, the busy text, the dialog texts with both counts and the toast.
- **Rust `protohistory.rs`.** `import_int` takes only an upper bound: every whole-number column starts at 0, so `Run N: <column> cannot be negative` now applies to `time_ms`, `budget_chunks`, `resumed_tokens`, `trained_tokens`, `vocab_loss_mask`, `probe_tokens` and `probe_start_token`. New `import_opt_int` (empty cell = 0 for `probe_tokens`, -1 for `probe_start_token`) and `import_cell(cell, run, col, kind)` — the one `match kind` that reads every column of `CSV_COLUMNS` into its JSON value (duplicate empty-cell branches and the unreachable `Number::from_f64` guards are gone). `import_csv_explains_what_is_wrong` adds five negative-counter cases. `ima_core` 0.24.3.
- **`PrototypeHistoryText.kt`.** `importCsv` returns `the core returned an unreadable history` when the core answers `ok` without a usable history array.
- **`app/build.gradle.kts`.** versionCode 129 → 130, versionName 1.49.43 → 1.49.44.
- **Emulator harness (outside the repo).** `emu1544.py` (fresh-data pass) pushed `imp_two.csv` to `/sdcard/Download/` and `ima_sd` and `bad_two.csv` to `ima_sd`, installed v1.49.44 and ran `pm clear`; on the `pm clear` launch the AVD showed `IMA Trainer isn't responding`, and the script waited on that dialog until it was stopped (it wrote no check and no screenshot). `emu1544b.py` (same checks A–D, no prep: it closes the picker, opens the Dashboard of the running app and accepts export text lengths 468 / 469 and 3,827 / 3,828) ran on the warm app and wrote the five `shot1544_*.png` files; its row check stops at the first row below the heading (no further scroll), so `peek1544.py` scrolled that Dashboard from top to bottom and read the heading, all six rows and both buttons. `loc1544.py` is `loc1543.py` with `Up to date: v1.49.44`.
- **Locale check after the update (outside the repo, `loc1544.py`).** `loc1544.py` printed `LOCALE_VERDICT dash_de=True vocab_11_262=True train_de=True hw_de=True exp_de=True ckpt_de=False vocab_de=True settings_de=True cleared_dot=True ar_ascii_name=True bad=0 ok=False` and exited 3: under `de-DE` 348 texts over seven tabs (Dashboard 78, Training 98, Hardware 62, Experiments 29, Checkpoints 18, Vocabulary 32, Settings 31) with no decimal comma and no non-ASCII digit; locale cleared → rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00`; under `ar-EG` the manual save name was `MANUAL_1228_165208` (ASCII); the Settings tab under `de-DE` held `Up to date: v1.49.44`; locale cleared again. The only false check, `ckpt_de` (`VALID LAYOUT` among the Checkpoints texts), is a data-state effect: the de-DE pass ran on fresh app data (`pm clear`) before any checkpoint existed, so the Checkpoints tab showed 18 texts and no `VALID LAYOUT` line; the manual checkpoint saved later under `ar-EG` reads `MANUAL_1228_165208 · VALID LAYOUT` on the Checkpoints tab (re-read after the locale was cleared)
- **Emulator (main AVD, API 37, fresh app data):** On the API 37 x86_64 AVD with fresh app data (`pm clear com.iqmax.ima` before the launch; v1.49.44 installed, versionCode 130 / versionName 1.49.44; `imp_two.csv` (468 B) in `/sdcard/Download/` and `ima_sd`, `bad_two.csv` (462 B) and the saved 28-run `ima_run_history_1228_141902.csv` (3,827 B) in `ima_sd`): the first launch after the data wipe was slow — the system showed `IMA Trainer isn't responding` (InputDispatcher: `spent 13563ms processing FocusEvent(hasFocus=true)`; the AVD had booted a few minutes earlier and the POST_NOTIFICATIONS `Allow` dialog was on screen); after that dialog was cleared the app was responsive. Cold starts in the next quarter of an hour (the app restarted by the locale script while the emulator was still settling) also met that dialog; the 16:36 cold start (`am force-stop` → `monkey`) opened the Dashboard in 3 s without a dialog. (A) Dashboard run-history block with no stored run: heading `RUN HISTORY — no runs stored yet`, hint `Import a run-history CSV file to start with an earlier history.`, the `Import history (CSV)…` button and no `Export history (CSV)` button. (B) `Import history (CSV)…` opened the system document picker in its last folder `ima_sd` (listed `bad_two.csv`, `ima_run_history_1228_141902.csv`, `imp_two.csv`); a tap on `imp_two.csv` returned to the app with the dialog `Import run history` / `Load the 2 runs from this CSV file into the run history?` and buttons `IMPORT` / `CANCEL`; `IMPORT` gave `RUN HISTORY — newest first (2 runs)` (row `#1 12-28 14:23 … imp_1228_one`) and the export dialog showed 2 rows, 468 chars (the `imp_two.csv` text, first row `1798496585508,32,fresh,,0,512,15.3133,…`). (C) Import of the saved 28-run file gave the dialog `Replace the stored run history (2 runs) with the 28 runs in this CSV file?` with `REPLACE` / `CANCEL`; `REPLACE` gave `RUN HISTORY — newest 6 of 28 runs` and the export dialog showed 28 rows, 3,827 chars (first row `1798493330554,32,fresh,,0,512,15.3133,…`); a scroll pass over that Dashboard read the six rows `#1 12-28 13:28 … proto_1228_132612`, `#2 12-28 12:13 … proto_1228_121023`, `#3 12-28 11:16 … proto_1228_111304`, `#4 12-28 10:37 … proto_1228_103335`, `#5 12-28 09:48 … proto_1228_094531`, `#6 12-28 09:05 … proto_1228_090231` and both buttons `Import history (CSV)…` and `Export history (CSV)`. (D) A tap on `bad_two.csv` (loss cell `x`) showed no dialog and left the history at 28 runs (`RUN HISTORY — newest 6 of 28 runs`); the crash buffer had 0 app entries (its FATAL lines are `com.android.commands.uiautomator` dumps that could not connect to UiAutomation while the ANR dialog was up). The harness printed `EMU1544_VERDICT ok=False` only from its row check: after the heading it stopped at the first visible row (1 instead of 2 / 6 rows) and so did not see the buttons below the fold; the scroll pass and the export dialogs (2 rows / 468 chars, 28 rows / 3,827 chars) confirm checks B, C and D..
- **Checks.** Rust: `cargo test --release --offline` → 92 tests passed, 0 failed; Rust core 18 files / 8,789 lines (was 8,776); 0 warnings in both Android library builds. Build 576: BUILD SUCCESSFUL in 2m 28s, EXIT=0, `grep -c '^w: '` = 0 (`g1544_build.log`); 301 tests in 36 classes. Android libraries: arm64-v8a 802,576 B (was 799,792), x86_64 903,784 B (was 900,992), 106 JNI exports each. APK 12,689,997 B (was 12,685,509), SHA-256 `0f8cb930…`; 891 entries; changed vs v1.49.43: `AndroidManifest.xml`, `META-INF/version-control-info.textproto`, `assets/dexopt/baseline.prof` 2,443 B, `assets/dexopt/baseline.profm` 228 B, `classes.dex` 9,058,388 B, `lib/arm64-v8a/libima_core.so`, `lib/x86_64/libima_core.so`; the other four `.so` identical. Kotlin 54 files / 10,792 lines (was 53 / 10,720); tests 36 / 6,588 (was 35 / 6,510).
- **Updater:** v1.49.44 Settings card read `Installed: v1.49.44 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.44 (latest release: v1.49.44).`, `Last check: 2026-12-28 16:53:50`; a tap on `Check now` refreshed the card to `Last check: 2026-12-28 16:54:08` with the same `Up to date: v1.49.44 (latest release: v1.49.44).`; the de-DE pass of `loc1544.py` also held `Up to date: v1.49.44` (`settings_de=True`).
- **Compatibility.** History entry format, history cap, CSV columns and order, checkpoints, token streams, settings keys and the 106 JNI exports are unchanged; rollback = revert the v1.49.44 commit (returns to the on-UI-thread import, accepts negative whole-number cells again, removes `PrototypeHistoryImport` and its tests, the empty-history heading and hint and the busy re-checks).

## v1.49.43 — 2026-12-28

**Run-history CSV import: an exported `.csv` file can be loaded back as the stored run history (v1.49.43).** v1.49.41 and v1.49.42 made the run history exportable as CSV text and as a real `.csv` file; the file could not come back into the app. Now the Dashboard run-history block has an `Import history (CSV)…` button (shown even when no run is stored, beside `Export history (CSV)` or alone), the system document picker selects a `.csv` file, the Rust core parses and checks it (`protohistory::import_csv`, JNI `nativeHistoryImportCsv`, 106 JNI exports), a confirmation dialog names the stored runs and the runs in the file, and `Replace` writes the imported entries as the stored run history through `PrototypeStore.replaceHistory`. Imported rows show on the card, in the report and in the CSV export again; the next run appends on top of them. `ima_core` 0.24.1 → 0.24.2, `libima_core.so` rebuilt, versionCode 129. The history entry format (17 fields), the history cap (32), the CSV columns and order, checkpoints, token streams and the engine are unchanged.

- **Rust core `protohistory.rs`.** `import_csv(text) -> Result<String, String>`: `csv_records` parses RFC 4180 cells (`,` separator, LF / CRLF / CR records, quoted cells with commas, `""` quotes and line breaks, a byte-order mark skipped, blank lines dropped); the first record must be the `CSV_COLUMNS` names in order (spaces around names ignored); each row needs 17 fields and is read with the same kinds the export writes (`Long`, `Int`, `Text`, `Measured` with empty = `-1.0`, `Rate` with empty = `0.0`, `Positive` probe tokens with empty = 0, `Index` probe start with empty = `-1`); rows stay in file order; at most `MAX` = 32 rows. Error texts name the problem (`The file is empty`, `The first row is not the run-history CSV header (17 columns, time_ms first)`, `The file holds no runs`, `The file holds 33 runs; the run history keeps at most 32`, `Run 2: 3 fields found, 17 are needed`, `Run 1: loss "x" is not a number`, `Run 1: loss cannot be negative`, `Run 1: budget_chunks "1.5" is not a whole number`, `Run 1: time_ms is empty`); a bad cell longer than 24 characters is cut in the message. `csv(import_csv(csv(h)))` gives the same CSV text again. 3 new Rust tests (92 total). `ima_core` 0.24.2.
- **JNI `bridge.rs`.** `nativeHistoryImportCsv(csv)` returns `String[2]`: `ok` and the imported history array JSON text, or `error` and the reason text (106 JNI exports in both ABIs).
- **`CoreNative.kt`.** `historyImportCsv(csv): Array<String>?` wrapper.
- **`PrototypeHistoryText.kt`.** `ImportedHistory(history, error)` and `importCsv(text)`: passes the core result through (`ok` → `JSONArray`; `error` → reason text; a failed native call → `the core did not answer`).
- **`PrototypeStore.kt`.** `replaceHistory(ctx, arr): Boolean` and the internal `File` overload write the whole history array and report the write result; `saveHistory` delegates to it.
- **`DashboardScreen.kt`, `MainActivity.kt`.** New `PickAction.IMPORT_HISTORY_CSV`; the run-history block always shows `Import history (CSV)…` (alone when no run is stored, beside `Export history (CSV)` otherwise); `onPick` dispatches save and import; `importHistory(uri)` reads at most 256 KiB (`readCsvBytes`), decodes UTF-8 strictly, runs `PrototypeHistoryText.importCsv`, refuses while a run is active (`A run is active. Import the history after it ends.`) and shows the `Import run history` dialog (`Replace the stored run history (29 runs) with the 2 runs in this CSV file?` with `Replace` / `Cancel`, or `Load the N runs from this CSV file into the run history?` when nothing is stored); `Replace` calls `PrototypeStore.replaceHistory` and toasts `Imported N runs` (`Could not save the run history` on a failed write); a bad file toasts `CSV not imported: <reason>`; a cancelled picker toasts `Import cancelled`.
- **`app/build.gradle.kts`.** versionCode 128 → 129, versionName 1.49.42 → 1.49.43.
- **Emulator harness (outside the repo).** `emu1543.py` is `emu1542b.py` plus the v1.49.43 checks (A history block with both buttons; B import of a 2-run CSV → confirm dialog → `CANCEL`; C same import → `REPLACE`; D import of the saved 28-run `.csv` → `REPLACE`; E fresh Quick run, export row counts); its prep pushed `imp_two.csv` to `/sdcard/Download/`, installed v1.49.43 over v1.49.42 and read the versions. The Cloud runner restarted while pass 1 was at check A (v1.49.43 installed, Dashboard open); the old harness process kept running and met the new one in the document picker, so both were stopped and the emulator stayed up. `emu1543b.py` (same checks, skips the install, accepts the installed v1.49.43, calls `goto_dashboard()` in check E where `emu1543.py` called an undefined name, clears an `isn't responding` dialog in every UI dump, and taps the `ima_sd` folder when the picker shows the SD-card root) ran the checks on the same AVD. The picker opened in its last folder `ima_sd` and the harness found no `Show roots` button in the picker's drawer, so `imp_two.csv` was also pushed to `/storage/0000-0000/ima_sd/imp_two.csv` (468 B) and the picker showed it directly. Verdict `ok=False` from harness-side checks only (see the emulator paragraph); screenshots `shot1543_a_history.png` (373,727 B), `shot1543_b_confirm.png` (301,118 B), `shot1543_c_two_runs.png` (341,942 B), `shot1543_d_restored_28.png` (373,159 B), `shot1543_e_after_run.png` (386,650 B).
- **Locale check after the update (outside the repo, `loc1543.py`).** `loc1543.py` exited 0 (`LOCALE_VERDICT ... ok=True`): under `de-DE` 408 texts over seven tabs (Dashboard 102, Training 98, Hardware 64, Experiments 29, Checkpoints 53, Vocabulary 31, Settings 31) with no decimal comma and no non-ASCII digit; locale cleared → rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00`; under `ar-EG` the manual save name was `MANUAL_1228_154704` (ASCII) and the Checkpoints list read `MANUAL_1228_154704`, `PROTO_1228_153618`, `MANUAL_1228_143037`, `PROTO_1228_142025`, `PROTO_1228_132612`, `MANUAL_1228_132104` (all `VALID LAYOUT`); the Settings tab under `de-DE` held `Up to date: v1.49.43`; locale cleared again.
- **Emulator (main AVD, API 37):** On the API 37 x86_64 AVD with the 29 stored runs of v1.49.42 (install over v1.49.42: versionCode 128 → 129, versionName 1.49.42 → 1.49.43): (A) Dashboard run-history block `RUN HISTORY — newest 6 of 29 runs`, rows #1 `12-28 14:23 … proto_1228_142025` to #6 `12-28 09:48 … proto_1228_094531`, with the `Import history (CSV)…` and `Export history (CSV)` buttons. (B) `Import history (CSV)…` opened the system document picker, which opened in its last folder `ima_sd` on the SD card and listed `imp_two.csv` (468 B: two crafted runs, `imp_1228_one` fresh 15.3133 and `imp_1228_two` checkpoint 15.0574) and `ima_run_history_1228_141902.csv`; a tap on `imp_two.csv` returned to the app with the dialog `Import run history` / `Replace the stored run history (29 runs) with the 2 runs in this CSV file?` and buttons `REPLACE` / `CANCEL`; `CANCEL` closed the dialog and the history still held the 29 stored runs (rows `#2 … proto_1228_132612 …` to `#6 …`, and the next dialog still named 29 stored runs). (C) The same import with `REPLACE`: the block read `RUN HISTORY — newest first (2 runs)` with `#1 12-28 14:23 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.71 tok/s · imp_1228_one · loss masked to 11,262 ids · probe 10.039→9.015` and `#2 12-28 13:28 · Quick 32 chunks · from imp_1228_one (512 tokens before) / 497 tokens · EMA 15.057 · next 8.836 · top-1 7.0% · eval 9.427 / 2.96 tok/s · imp_1228_two · loss masked to 11,262 ids · probe 8.770→9.197`; the `Export history (CSV)` dialog text had 468 characters (2 rows, 17 columns, first row `1798496585508,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71053,9.01485,11262,imp_1228_one,10.0393,9.01485,128,512`), and `CLOSE` closed it. (D) Import of the saved `ima_run_history_1228_141902.csv` (3,827 B from v1.49.42) from the same folder: dialog `Replace the stored run history (2 runs) with the 28 runs in this CSV file?` → `REPLACE` → rows `#1 12-28 13:28 … proto_1228_132612` to `#6 12-28 09:05 … proto_1228_090231`; the CSV dialog text had 3,827 characters — the same length as the saved file — and the first row `1798493330554,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_1228_132612,10.0393,9.01485,128,512`, the same first row as the v1.49.42 export. (E) A fresh Quick run (`Start: fresh weights`, 512 tokens) reached `READY` with checkpoint `proto_1228_153618`; the rows were `#1 12-28 15:38 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 · 3.81 tok/s · proto_1228_153618 · loss masked to 11,262 ids · probe 10.039→9.015 · same numbers as #2` and `#2 12-28 13:28 … proto_1228_132612`, so the new run was appended on top of the 28 imported runs; the CSV dialog text had 3,947 characters (header + 29 rows, first row `1798501133860,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.80648,9.01485,11262,pr…`), the same length as the 29-run export of v1.49.42. The crash buffer held 0 lines after the harness cleared it. Harness checks: `a_ok=True b_ok=False c_ok=False d_ok=False e_ok=False`, `ok=False`; the four false values come from the harness, not from the app: after `Cancel` / `Replace` the dump started below the heading (`heading=''`, so `stored=-1`; the rows and the next dialog message show the stored count), the run rows show `EMA 15.313` where a text check looked for `15.3133`, and the export row counter counted `\n` in a dialog text that ends with a newline, so it read 3, 29 and 30 for 2, 28 and 29 rows (the character counts 468, 3,827 and 3,947 and the first rows confirm 2, 28 and 29 rows)..
- **Checks.** Rust: `cargo test --release --offline` → 92 tests passed (was 89), 0 failed; Rust core 18 files / 8,776 lines (was 8,431). Build 575: the first run (`g1543_first.log`) compiled the release code and failed at 2 of the 3 new host tests (`importCsvRoundTripsTheExportedText` expected the wrong row order, `replaceHistoryWritesTheImportedArray` expected a seeded history that exists only after `persist`); the tests were corrected (no app code changed) and the second run (`g1543_second.log`) was BUILD SUCCESSFUL in 1m 2s (incremental, EXIT=0), 0 warnings (`grep -c '^w: '` = 0) on both logs; 296 tests in 35 classes. APK 12,685,509 B, SHA-256 `04b592ae…`; 891 entries; changed vs v1.49.42: `AndroidManifest.xml`, `classes.dex` 9,056,180 B, `assets/dexopt/baseline.prof` 2,178 B, `assets/dexopt/baseline.profm` 228 B, `META-INF/version-control-info.textproto`, `lib/arm64-v8a/libima_core.so`, `lib/x86_64/libima_core.so`; the other four `.so` identical. Kotlin 53 files / 10,720 lines (was 10,599); tests 35 / 6,510 (was 6,411).
- **Updater:** v1.49.43 Settings card read `Installed: v1.49.43 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.43 (latest release: v1.49.43).`, `Last check: 2026-12-28 15:49:35`; the de-DE pass of `loc1543.py` also held `Up to date: v1.49.43` (`settings_de=True`), and after a tap on `Check now` the card still showed `Up to date: v1.49.43 (latest release: v1.49.43).`.
- **Compatibility.** History entry format (17 fields), history file cap (32), CSV columns and order, checkpoints, token streams, settings keys, engine interface and the 105 existing JNI exports are unchanged; rollback = revert the commit (removes the import button, `IMPORT_HISTORY_CSV`, `import_csv`, `nativeHistoryImportCsv`, `historyImportCsv`, `PrototypeHistoryText.importCsv`, `PrototypeStore.replaceHistory` and `ima_core` 0.24.2; the history block is hidden again when no run is stored).

## v1.49.42 — 2026-12-28

**Audit follow-up to v1.49.41: the run-history CSV export writes a real `.csv` file, its Rust schema lives in one table, and the CSV dialog has its own buttons and toast (v1.49.42).** The audit of v1.49.41 (SPEC 7 / DESIGN 7 / CORRECTNESS 8 / QUALITY 7) named three worth-making gaps: the CSV text only left the app as plain text or clipboard text (no file); the 17-field CSV schema was listed twice in `protohistory.rs` plus the header string; and the shared report dialog said `Report copied to clipboard` for the CSV and `No run history saved yet` when the CSV build failed. Now `protohistory::csv` builds every row from one `CSV_COLUMNS` table (column name, entry key, kind with reader and default) with named `csv_measured` / `csv_rate` helpers, and a test pins the table to `CSV_HEADER` and to the 17 fields of `entry_value`; the Dashboard CSV dialog is `historyCsvDialog` with **Copy** (toast `CSV copied to clipboard`), **Save file…** (system document picker, `text/csv`, file `ima_run_history_MMDD_HHMMSS.csv`, written through the existing SAF `createDoc` / `onPick` path) and **Close**; the failure toast says `Could not build the run history CSV`. `ima_core` 0.24.0 → 0.24.1, `libima_core.so` rebuilt, versionCode 128. The CSV text format, stored formats, checkpoints, token streams and the engine are unchanged.

- **Rust core `protohistory.rs`.** `CSV_COLUMNS: [(&str, &str, CsvKind); 17]` is the one schema list; `CsvKind` (`Long(default)`, `Int(default)`, `Text`, `Measured`, `Rate`, `Positive`, `Index`) carries each reader and default; `csv_cell` reads one field; `csv` writes the header then the cells of each object entry in table order. `csv_number(v, bool)` is replaced by `csv_measured(v)` (empty below 0 or not finite) and `csv_rate(v)` (empty only when not finite). New test `csv_columns_match_the_header_and_the_entry_fields`: 88 → 89 Rust tests; the 3 existing CSV tests pass without edits. `ima_core` 0.24.1 (`Cargo.toml`, `Cargo.lock`, `lib.rs` version test).
- **`Ui.kt`.** Private `reportTextScroll(text)` helper; `textReportDialog` gains `copiedToast: String = "Report copied to clipboard"`; new `historyCsvDialog(csv, onSave)`: title `Run history (CSV)`, Copy (clipboard label `IMA Trainer run history (CSV)`, toast `CSV copied to clipboard`), `Save file…` (`onSave`), `Close`. Report dialogs keep Copy / Share / Close.
- **`DashboardScreen.kt`, `MainActivity.kt`.** `showHistoryCsv()` opens `historyCsvDialog(csv) { saveHistoryCsv() }` and toasts `Could not build the run history CSV` when the CSV is empty; `saveHistoryCsv()` calls `act.createDoc("ima_run_history_MMdd_HHmmss.csv", this, PickAction.EXPORT_HISTORY_CSV, name, mime = "text/csv")` (new `PickAction.EXPORT_HISTORY_CSV`); `onPick` writes the current CSV text as UTF-8 and toasts `Saved <name> (<bytes>)` or `CSV not saved`.
- **`CoreNative.kt`.** `historyCsv` KDoc names the header via `CSV_HEADER` instead of repeating the 17 column names.
- **Native libraries.** `libima_core.so` rebuilt for `arm64-v8a` (788,920 B, was 791,528) and `x86_64` (887,560 B, was 891,816) with NDK 28.2.13676358; 105 JNI exports (`llvm-nm`); `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.41.
- **`app/build.gradle.kts`.** versionCode 127 → 128, versionName 1.49.41 → 1.49.42.
- **Emulator harness (outside the repo).** `emu1542.py` is `emu1541b.py` plus the v1.49.42 CSV checks (dialog title and buttons, Save file…, Copy, Close, CSV columns and numbers, new run row) and it cleared the crash buffer before the install. Pass 1 installed v1.49.42 over v1.49.41 and read the Settings card (`Up to date: v1.49.42`, 14:03:32); after the runner restart `uiautomator dump` stalled on the loaded AVD (load average about 9, `UiAutomationService` IllegalStateException in the crash buffer), so the emulator was killed and `emu1542b.py` (same checks, accepts an already-installed v1.49.42, screenshots `shot1542b_*`) ran on a fresh boot (boot 64 s). `emu1542b.py` ended with `EMU1542B_VERDICT ok=False` only from three harness-side checks: the file search looked in `/sdcard/Download` while the system picker saved to its last folder on the SD card (`/storage/0000-0000/ima_sd/ima_run_history_1228_141902.csv`, read back by hand: 3,827 bytes, header + 28 rows, 17 columns, first row `proto_1228_132612`), the Copy check expected the dialog to stay open (the `COPY` button of the AlertDialog closes the dialog), and the crash count counted the `uiautomator` launcher entries (1,065 lines, 0 `com.iqmax.ima`). The CSV dialog checks passed (28 rows before, 29 rows after the run, `COPY` / `SAVE FILE…` / `CLOSE`, dialog closed).
- **Locale check after the update (outside the repo, `loc1542.py`).** `loc1542.py` exited 0 (`LOCALE_VERDICT ... ok=True`): under `de-DE` 404 texts over seven tabs (Dashboard 101, Training 98, Hardware 63, Experiments 29, Checkpoints 51, Vocabulary 31, Settings 31) with no decimal comma and no non-ASCII digit; locale cleared → rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00` (dot rows); under `ar-EG` the manual save name was `MANUAL_1228_143037` (ASCII) and the Checkpoints list read `MANUAL_1228_143037`, `PROTO_1228_142025`, `PROTO_1228_132612`, `MANUAL_1228_132104`, `MANUAL_1228_123019`, `MANUAL_1228_122314`; locale cleared again.
- **Emulator (main AVD, API 37):** On the API 37 x86_64 AVD with the 28 stored runs of v1.49.41 (install over v1.49.41: versionCode 127 → 128, versionName 1.49.42; pass 2 installed the same APK again): (1) Settings `Check now` stayed on `Up to date: v1.49.42`. (2) Dashboard history holder `RUN HISTORY — newest 6 of 28 runs` with the `Export history (CSV)` button → dialog `Run history (CSV)` with `COPY` / `SAVE FILE…` / `CLOSE`: the dialog text has 3,827 characters, 17 columns, 28 rows, every row 17 cells, first row `1798493330554,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_1228_132612,10.0393,9.01485,128,512` (screenshot `shot1542b_csv_before.png`). (3) `SAVE FILE…` opened the system document picker with the name `ima_run_history_1228_141902.csv` and its `SAVE` button; the app returned to the Dashboard; the file is at `/storage/0000-0000/ima_sd/ima_run_history_1228_141902.csv`, 3,827 bytes (same length as the dialog text), read back on the host: header 17 columns, 28 rows, 10 `fresh` and 18 `checkpoint` rows, first `proto_1228_132612`, last `proto_1227_170825`. (4) `COPY` closed the dialog (standard AlertDialog button; the toast text is not visible to the harness). (5) A fresh Quick run (`Start: fresh weights`, 512 tokens) reached `READY` at t=160 s with checkpoint `proto_1228_142025`; card `#1  12-28 14:23 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.71 tok/s · proto_1228_142025 · loss masked to 11,262 ids · probe 10.039→9.015 · same numbers as #2`. (6) The history holder read `newest 6 of 29 runs`; the CSV dialog had 3,947 characters and 29 rows with the new run first: `1798496585508,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71053,9.01485,11262,proto_1228_142025,10.0393,9.01485,128,512` (screenshot `shot1542b_csv_after.png`); `CLOSE` closed the dialog (screenshot `shot1542b_dash_after.png`). The crash buffer held 1,065 lines from the harness's own `uiautomator` launcher (`IllegalStateException: UiAutomationService` under load), 0 `com.iqmax.ima` entries..
- **Checks.** Rust: `cargo test --release --offline` → 89 tests passed (was 88), 0 failed; Rust core 18 files / 8,431 lines (was 8,356). Build 574: BUILD SUCCESSFUL in 6m 55s on the first run, EXIT=0, 0 warnings (`grep -c '^w: '` = 0); 293 tests in 35 classes. APK 12,668,777 B, SHA-256 `5812e2c7…`; 891 entries; changed vs v1.49.41: `AndroidManifest.xml`, `classes.dex` 9,051,336 B, `assets/dexopt/baseline.prof` 2,441 B, `assets/dexopt/baseline.profm` 229 B, `META-INF/version-control-info.textproto`, `lib/arm64-v8a/libima_core.so`, `lib/x86_64/libima_core.so`; the other four `.so` identical. Kotlin 53 files / 10,599 lines (was 10,549); tests 35 / 6,411 (unchanged).
- **Updater:** v1.49.42 Settings card: `Installed: v1.49.42 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.49.42 (latest release: v1.49.42).`, `Last check: 2026-12-28 14:15:55` after launch (6.5 s, no Settings re-open), and `Last check: 2026-12-28 14:17:04` after a tap on `Check now` (10.6 s, no Settings re-open). The first pass (before the emulator restart) read the same card at 14:03:32 after one Settings re-open..
- **Compatibility.** History entry format (17 fields), history file cap (32), CSV columns and order, checkpoints, token streams, settings keys, engine interface and the 105 JNI exports are unchanged; rollback = revert the commit (restores the two-list `csv`, `ima_core` 0.24.0 and the Copy / Share / Close CSV dialog).

## v1.49.41 — 2026-12-28

**The Dashboard run-history card can export the full stored run history as CSV (v1.49.41).** A new `Export history (CSV)` button under the six history rows opens the existing selectable Copy / Share / Close dialog with the history array as CSV text: a header line and one row per stored run, newest first (all stored runs up to 32, not only the shown six). The text is built in the Rust core: new `protohistory::csv` with `CSV_HEADER` (17 columns: `time_ms`, `budget_chunks`, `start_weights`, `resumed_from`, `resumed_tokens`, `trained_tokens`, `loss`, `loss_next`, `top1_acc`, `tokens_per_sec`, `eval_nll`, `vocab_loss_mask`, `checkpoint`, `probe_before_nll`, `probe_after_nll`, `probe_tokens`, `probe_start_token`), the same org.json readers and defaults as the history rows, empty cells for not-measured values, dot-decimal numbers and RFC 4180 quoting for text cells with commas, quotes or line breaks; non-object entries are skipped and an invalid or entry-less text gives the header line only. New JNI export `nativeHistoryCsv` (104 → 105), `CoreNative.historyCsv`, `PrototypeHistoryText.csvText` and `PrototypeReport.historyCsv`; `ima_core` 0.23.0 → 0.24.0. On the emulator the dialog showed 27 rows for 27 stored runs, then after one fresh Quick run 28 rows with the new run first. Stored formats, checkpoints, token streams and the engine are unchanged; versionCode 127.

- **Rust core `protohistory.rs`.** `CSV_HEADER` and `pub fn csv(history_json) -> String`: header, then one row per object entry in stored order; non-object entries skipped; invalid, non-array or entry-less text gives the header line only; `loss`, `lossNext`, `top1Acc`, `evalNll`, `probeBeforeNll`, `probeAfterNll` below 0, `probeTokens` ≤ 0 and `probeStartToken` below 0 are empty cells; text cells quoted (`"` with doubled inner quotes) when they hold `,`, `"`, CR or LF; numbers via `format!("{}", v)`. 3 new tests (rows with an empty minimal entry and zero values kept; quoting; non-object skip and reader rules): 85 → 88 Rust tests. `ima_core` 0.24.0 (`Cargo.toml`, `Cargo.lock`, `lib.rs` version test).
- **JNI and Kotlin.** `bridge.rs` export `Java_com_iqmax_ima_CoreNative_nativeHistoryCsv` (105 exports); `CoreNative.historyCsv(historyJson)` (`""` on failure); `PrototypeHistoryText.csvText(arr)` (`""` for an empty array or a header-only text); `PrototypeReport.historyCsv(ctx)` reads `PrototypeStore.loadHistory(ctx)` and returns the CSV text.
- **Dashboard.** The history block adds `autoHistoryHolder.addRow(act.button("Export history (CSV)") { showHistoryCsv() })`; `showHistoryCsv()` opens `act.textReportDialog("Run history (CSV)", csv, "IMA Trainer run history (CSV)")` (buttons render `SHARE` / `CLOSE` / `COPY`), or shows the toast `No run history saved yet` when no row exists (the button is hidden while no history exists).
- **Tests.** `CoreHistoryTest` 8 → 11 (host JVM, host Rust library): header + rows built with `historyAppend`; empty and non-object arrays with zero values kept; RFC 4180 quoting and the org.json reader rules; a newline inside a quoted checkpoint. 293 host JVM tests in 35 classes.
- **Native libraries.** `libima_core.so` rebuilt for `arm64-v8a` (791,528 B, was 782,712) and `x86_64` (891,816 B, was 879,656) with NDK 28.2.13676358 (`llvm-strip --strip-unneeded`; `llvm-nm` shows `nativeHistoryCsv`); `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.40.
- **`app/build.gradle.kts`.** versionCode 126 → 127, versionName 1.49.40 → 1.49.41.
- **Emulator harness (outside the repo).** `emu1541.py` = `emu1540.py` with the v1.49.41 version checks and a CSV section; its first pass read the dialog (title, 27 rows, 17 columns) but its button check expected `Copy`/`Share`/`Close` while the AlertDialog renders `COPY`/`SHARE`/`CLOSE`, so it did not dismiss the dialog or start the run (`EMU1541_EXIT=3`); the corrected pass `emu1541b.py` (upper-case buttons, `Start: fresh weights`, repeat install of the same APK) exited 0 with `EMU1541B_VERDICT ok=True`
- **Locale check after the update (outside the repo, `loc1541.py`).** `loc1541.py` exited 0: under `de-DE` the seven tabs were read (Dashboard 101, Training 98, Hardware 63, Experiments 29, Checkpoints 53, Vocabulary 31, Settings 31; 406 texts, comma-decimal hits `[]`, non-ASCII digit texts 0), the cleared locale showed dot decimals (`0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00`), and `ar-EG` saved a manual checkpoint named `MANUAL_1228_132104 · VALID LAYOUT` (ASCII, no non-ASCII manual name); `LOCALE_VERDICT dash_de=True vocab_11_262=True train_de=True hw_de=True exp_de=True ckpt_de=True vocab_de=True settings_de=True cleared_dot=True ar_ascii_name=True bad=0 ok=True`
- **Emulator (main AVD, API 37):** install 1.49.40 → 1.49.41 on v1.49.40 data, versionCode 126 → 127; the AVD held 27 stored runs (`RUN HISTORY — newest 6 of 27 runs`); Dashboard history card → `Export history (CSV)` → dialog `Run history (CSV)` with `SHARE` / `CLOSE` / `COPY` and a CSV text of 27 rows (3,707 chars): header of 17 columns, every row 17 cells, first row `1798488812764,32,checkpoint,proto_1228_111304,…,proto_1228_121023,8.77023,9.19728,128,9474` (time, start, probe fields; checkpoint `proto_1228_121023` = row #1 on the card), dot-decimal numbers; `CLOSE` dismissed the dialog; then one fresh Quick run (`Start: fresh weights`, 32 chunks, 512 tokens, READY at t=165 s; card row `#1  12-28 13:28 · Quick 32 chunks · fresh weights`, `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015`, `3.71 tok/s · proto_1228_132612 · loss masked to 11,262 ids · probe 10.039→9.015`); the heading became `RUN HISTORY — newest 6 of 28 runs` and the export gave 28 rows (3,827 chars), the new row first: `1798493330554,32,fresh,,0,512,15.3133,9.16246,0.0195312,3.71408,9.01485,11262,proto_1228_132612,10.0393,9.01485,128,512` (empty `resumed_from`, `start_weights` fresh), the old first row second; crash buffer 0.
- **Checks.** Rust: `cargo test --release --offline` → 88 tests passed (was 85), 0 failed; Rust core 18 files / 8,356 lines (was 8,223). Build 573: BUILD SUCCESSFUL in 2m 21s, EXIT=0, 0 warnings (`grep -c '^w: '` = 0) after one Kotlin compile error in the new `CoreNative.historyCsv` wrapper was fixed (`getOrNull() ?: ""`); 293 tests in 35 classes. APK 12,667,953 B, SHA-256 `e718ecd0…`; 891 entries; changed vs v1.49.40: `AndroidManifest.xml`, `classes.dex` 9,048,664 B, `assets/dexopt/baseline.prof` 2,178 B, `assets/dexopt/baseline.profm` 229 B, `META-INF/version-control-info.textproto`, `lib/arm64-v8a/libima_core.so`, `lib/x86_64/libima_core.so`; the other four `.so` identical. Kotlin 53 files / 10,549 lines (was 10,499); tests 35 / 6,411 (was 6,361).
- **Updater:** on v1.49.41 the Settings card read `Installed: v1.49.41 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.41 (latest release: v1.49.41).` / `Last check: 2026-12-28 13:08:01` (4.6 s, 0 Settings re-opens) and `Check now` gave `Last check: 2026-12-28 13:09:56` (5.5 s, 0 re-opens); second pass: 13:22:42 in 4.9 s, `Check now` 13:23:37 in 4.7 s.
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the existing 104 JNI exports are unchanged; rollback = revert the commit (removes the button and `nativeHistoryCsv`, restores `ima_core` 0.23.0).

## v1.49.40 — 2026-12-28

**Generated checkpoint and stream names use ASCII digits on every phone, and `fmtUs` / `fmtStamp` live in one pure file (v1.49.40).** The v1.49.39 audit found that the one-formatter rule stopped before six generated names: `android.text.format.DateFormat.format("MMdd_HHmmss", …)` at `Auto.kt` (`proto_`, `auto_`), `CheckpointsScreen.kt`, `DashboardScreen.kt` and `TrainingScreen.kt` (`manual_`, `run_`) zero-pads with the phone's digits, so Arabic, Persian and Devanagari phones got non-ASCII digits in checkpoint and stream names while the timestamps stayed ASCII. Now a new `Fmt.kt` (no Android types) holds `fmtUs` (moved from `Ui.kt`) and `fmtStamp(pattern, ms)`, and the six name builders call `fmtStamp`. On the emulator a manual checkpoint saved under the app locale `ar-EG` got the ASCII name `MANUAL_1228_123019` on v1.49.40; the v1.49.39 defect itself was not reproduced on the device (premise host-tested). The v1.49.39 record lines are corrected. Stored values, checkpoints and the native libraries are unchanged; on phones with ASCII digits every name is the same as before.

- **`Fmt.kt` (new, 53rd Kotlin file, 31 lines).** `fmtUs(pattern, vararg args)` = `String.format(Locale.US, pattern, *args)` and `fmtStamp(pattern, ms)` = `SimpleDateFormat(pattern, Locale.US).format(Date(ms))`; KDocs state the rule only. Plain Java types, so host tests run them without Android.
- **`Ui.kt`.** The `fmtUs` KDoc and function moved to `Fmt.kt`; `import java.util.Locale` removed. Callers are unchanged (same package).
- **The six generated names.** `Auto.kt` (`proto_`, `auto_….tokens`), `CheckpointsScreen.kt` (`manual_`), `DashboardScreen.kt` (`manual_`), `TrainingScreen.kt` (`run_`, `manual_`) call `fmtStamp("MMdd_HHmmss", System.currentTimeMillis())`; no `DateFormat.format` call remains in `app/src/main`.
- **Tests.** `FmtBytesTest` 6 → 7: new `generatedNamesStayAsciiUnderNonAsciiDigitLocales` (`ar-EG`, `fa-IR`, `hi-IN-u-nu-deva`; asserts the premise on the default `SimpleDateFormat`, then `fmtStamp("MMdd_HHmmss", 0L)` matches `[0-9]{4}_[0-9]{6}` and equals the `Locale.US` formatter); `usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone` now asserts its premise on `DecimalFormatSymbols`; 290 JVM tests in 35 classes.
- **`app/build.gradle.kts`.** versionCode 125 → 126, versionName 1.49.39 → 1.49.40.
- **Record corrections (v1.49.39).** The v1.49.39 release notes and the docs said `loc1539.py` read all seven tabs and cleared the locale (it read six; `loc1539b.py` read Settings and cleared it), did not say that the 173-text scan covered Dashboard and Training only, said a hex fingerprint could print non-ASCII digits (Java's `%x` is ASCII in every locale), named FEATURES as a doc that listed the 40 calls (it listed the six unverified screens), said "the AVD held" twice, and missed the Hardware comma hit `tokenizer primary [0,1] · overflow [2]`. All corrected.
- **Emulator harness (outside the repo).** The v1.49.40 run passed in one pass (boot 72 s; `EMU1540_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The script is `emu1539.py` with the v1.49.40 version checks (before 1.49.39 / 125, after 1.49.40 / 126), the same expected chart texts and `shot1540_*` screenshots via `adb exec-out screencap -p` after each description collection (Dashboard before/mid/after, Training before/after, Experiments; those show the top of each screen). The launch dialog loop tapped `Close app` once on a system dialog at cold start; Settings opened on attempt 1; every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty (0 lines, 0 app entries, no FATAL). The mid-run probe scrolled the Dashboard at t=48 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=9 s and `READY` at t=191 s, checkpoint `proto_1228_121023`. The emulator was kept running for `loc1540.py`, then stopped (`adb emu kill`, qemu 0).
- **`ar-EG` device name check (outside the repo, `ar_before.py`, `loc1540.py`).** The `ar-EG` save on v1.49.39 was not obtained: the first attempt (`ar_before.py`, right after the cold boot) did not find the `Save checkpoint` button (a `System UI isn't responding` dialog was on screen; `save button found after 11 swipes: False`), and after the update the AVD refused the v1.49.39 APK (`INSTALL_FAILED_VERSION_DOWNGRADE: Update version code 125 is older than current 126`, with `-r -d`), so the v1.49.39 defect itself was not reproduced on the device; its premise (the default `SimpleDateFormat("MMdd_HHmmss", locale)` prints non-ASCII digits on `ar-EG`, `fa-IR`, `hi-IN-u-nu-deva`) is asserted in `FmtBytesTest`, and the fix is shown on the device by the `ar-EG` name on v1.49.40 (`MANUAL_1228_123019 · VALID LAYOUT`)
- **Locale and name check after the update (outside the repo, `loc1540.py`).** `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`; one script (`loc1540.py`, exit 0) restarted the app and read all seven tabs with `uiautomator dump` plus swipes (Dashboard 100 texts, Training 98, Hardware 64, Experiments 29, Checkpoints 57, Vocabulary 31, Settings 31; 410 texts in total): no comma-decimal number and no non-ASCII digit on any tab (`bad []`). The checks: Dashboard dot rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token` and a `0.00e+00` text, and `✓ vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`; Training `1.0× (default)`, `0.000e+00`, `0.00%`; Hardware `kHz` and `GB` rows; Experiments `Chunks per arm (1..256), then tokens per chunk`; Checkpoints `VALID LAYOUT` entries; Vocabulary `CONSTRUCT VOCABULARY (256,000 TOKENS)` and `Target is fixed at 256,000 …`; Settings `Up to date: v1.49.40 (latest release: v1.49.40)`; `LOCALE_VERDICT dash_de=True vocab_11_262=True train_de=True hw_de=True exp_de=True ckpt_de=True vocab_de=True settings_de=True cleared_dot=True ar_ascii_name=True bad=0 ok=True`. Clearing the locale (`--locales ""` → `[]`) and restarting read the Dashboard rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token`, `0.00e+00` (`cleared_dot=True`). With the app locale `ar-EG` (`[ar-EG]`) and a restart, the Dashboard `Save checkpoint` button was found after 5 swipes; the Checkpoints tab then listed `MANUAL_1228_123019 · VALID LAYOUT` (a name generated on the phone under `ar-EG`, ASCII digits) and no non-ASCII manual name; the locale was cleared (`[]`) at the end. An earlier run of the same script read the same seven tabs (`bad []`, 410 texts) but returned `dash_de=False` because it also required an `Engine memory 75.9 MB` text that was not in the dump; that check now tests the dot rows only, and the run above exits 0
- **Emulator (main AVD, API 37):** On the emulator (main AVD `ima_test`, API 37, x86_64, 4 cores; the AVD held v1.49.39 (versionCode 125) and its data) `adb install -r` over v1.49.39 gave v1.49.40 (versionCode 126); the Settings tab read `Installed: v1.49.40 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.40 (latest release: v1.49.40).` / `Last check: 2026-12-28 12:03:38` (launch check 6.1 s) and Check now read `Last check: 2026-12-28 12:04:41` (5.7 s, `saw Downloading=False`, Settings re-opened 0 times); the Dashboard chart `content-desc` read `next-token loss per chunk: 32 points, last 8.547, min 6.061, max 9.663` on the saved result, `next-token loss per chunk: 11 points, last 9.264, min 8.271, max 9.264` then `12 points, last 8.754, min 8.271, max 9.264` while the Quick run was `RUNNING` (t=48 s), and `READY` came at t=191 s; the run continued from `proto_1228_111304` (8,962 tokens trained before), trained 497 tokens of max 512 and saved checkpoint `proto_1228_121023` (64.1 MB), unseen NLL 9.427 on 128 tokens after the trained part (uniform 9.329); after `READY` the Dashboard and Training charts read `next-token loss per chunk: 32 points, last 9.892, min 8.126, max 9.892`, `loss EMA: 32 points, last 15.766, min 9.929, max 16.159`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 201 (40%), 2 cycles: 68 (14%), 3 cycles: 37 (7%), 4 cycles: 191 (38%)` and `ACL scope distribution: word: 302 (61%), phrase: 139 (28%), sentence: 35 (7%), paragraph: 21 (4%), block: 0 (0%)`; the Training charts read `no data yet` (4 nodes) and the Experiments chart `no data yet` before the run; the crash buffer was empty (`crash buffer lines: 0 | app entries: 0`, no FATAL); `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`.
- **Drawn charts (screenshots, outside the repo).** the harness screenshots (`shot1540_dash_before.png`, `shot1540_train_before.png`, `shot1540_exp.png`, `shot1540_dash_mid.png`, `shot1540_dash_after.png`, `shot1540_train_after.png`, all outside the repo) show the top of each screen; v1.49.40 changes no drawn text, so no new chart screenshot was taken this round (the chart states were seen in v1.49.38, see that release); the locale and `ar-EG` name checks read the screen text and names from `uiautomator dump`, not from screenshots
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.39. Build 572: BUILD SUCCESSFUL in 3m 34s on the first run, 290 tests in 35 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,657,865 B, SHA-256 `7d4c191f…`; 891 entries; changed (`AndroidManifest.xml`, `classes.dex` 9,047,324 B, `assets/dexopt/baseline.prof` 2,177 B, `assets/dexopt/baseline.profm` 229 B, `META-INF/version-control-info.textproto`); all six `.so` identical. Kotlin 53 files / 10,499 lines (was 52 / 10,488); tests 35 / 6,361 (was 35 / 6,337).
- **Updater:** the v1.49.40 app (versionCode 126, installed with `adb install -r` over v1.49.39) opened Settings on attempt 1 and already showed the launch check result — `Installed: v1.49.40 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.40 (latest release: v1.49.40).` / `Last check: 2026-12-28 12:03:38` (wait 6.1 s, `saw Downloading=False`, Settings re-opened 0 times); Check now read the same line (`Last check: 2026-12-28 12:04:41`, 5.7 s); the `Install update` button and the system installer screen were not tapped (the runner installs the release APK with `adb install -r`), and no update download was needed because the app was already v1.49.40
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; on phones with ASCII digits every generated name and formatted number is the same. Rollback = revert the commit.

## v1.49.39 — 2026-12-28

**One formatter for every number and fingerprint in the app, and all seven screens checked under de-DE (v1.49.39).** Since v1.49.34 the screen numbers use `fmtUs` (`Locale.US`), but 40 direct `String.format(Locale.US, …)` calls (the pipeline detail lines, the automatic card, the run history, the experiment result block, `f3` / `pct`) and two `"%02x".format(it)` hex fingerprints (`StreamIdentity`, `Update`) still formatted on their own. Now they call `fmtUs` too, so `Ui.fmtUs` is the only `String.format` call in `app/src/main`. On the emulator the app locale was set to de-DE and every screen was read: Dashboard, Training, Hardware, Experiments, Checkpoints, Vocabulary and Settings show dot decimals, comma grouping and ASCII digits, with no comma-decimal number. The screen text, stored values, checkpoints and the native libraries are unchanged.

- **`Ui.kt`.** `fmtUs` KDoc: it is the only direct `String.format` call in `app/src/main` (`Locale.US`: `.` decimals, `,` grouping, ASCII digits and hex). The helper body is unchanged.
- **The 40 call sites.** `Auto.kt` 8, `PrototypeCard.kt` 11, `PrototypeFormat.kt` 10, `PrototypeHistoryText.kt` 10, `ExperimentReport.kt` 1 call `fmtUs(...)`; the `import java.util.Locale` in `Auto.kt`, `PrototypeCard.kt` and `PrototypeFormat.kt` is removed (no other use). `ExperimentReport.kt` and `PrototypeHistoryText.kt` keep it for their `SimpleDateFormat(..., Locale.US)`.
- **Hex fingerprints.** `StreamIdentity.kt` and `Update.kt`: `"%02x".format(it)` → `fmtUs("%02x", it)` (output unchanged; Java's `%x` is ASCII in every locale, and the call no longer depends on the default locale).
- **`PrototypeFormat.kt` KDoc.** `f3` / `pct` and `unseenSummary` name `fmtUs` instead of `String.format(Locale.US, ...)`.
- **Tests.** `FmtBytesTest` 5 → 6: `usLocaleFormattingKeepsAsciiDigitsAndHexOnALocalizedPhone` sets `Locale.forLanguageTag("ar-EG")` and `"hi-IN-u-nu-deva"` (restored in `finally`) and checks `fmtUs("%,d", 5483)` = `5,483`, `%.1f%%` = `12.5%`, `%02x` = `ab` and `%02x%02x` = `00ff`, all ASCII. 289 JVM tests in 35 classes.
- **`app/build.gradle.kts`.** versionCode 124 → 125, versionName 1.49.38 → 1.49.39.
- **Emulator harness (outside the repo).** The v1.49.39 run passed in one pass (boot 68 s; `EMU1539_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The script is `emu1538.py` with the v1.49.39 version checks (before 1.49.38 / 124, after 1.49.39 / 125), the same expected chart texts and `shot1539_*` screenshots via `adb exec-out screencap -p` after each description collection (Dashboard before/mid/after, Training before/after, Experiments; those show the top of each screen). The launch dialog loop tapped `Close app` once at cold start; the Settings tab opened on attempt 2 (attempt 1 read the open notification shade); every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty (0 lines, 0 app entries, no FATAL). The mid-run probe scrolled the Dashboard at t=48 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=16 s and `READY` at t=215 s. The emulator was kept running for the locale check (`loc1539.py` and follow-up scripts `loc1539b..e.py`, `locdiag.py`, outside the repo, which set the app locale de-DE, read the seven tabs and clear it) and killed afterwards (`adb emu kill`, 0 qemu processes).
- **Locale check (outside the repo, `loc1539.py`).** `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`; after a force-stop and restart the tabs were opened and their texts read with `uiautomator dump` plus one or two swipes. `loc1539.py` read six tabs (Dashboard 35 texts, Training 69, Hardware 50, Experiments 29, Checkpoints 42, Vocabulary 31) and was cut off by the tool time limit before Settings and before clearing the locale; `loc1539b.py` then read Settings (29 texts: `Installed: v1.49.39 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.39 (latest release: v1.49.39)`) and cleared the locale, and `loc1539c.py`…`loc1539e.py` plus a scroll diagnostic repeated the checks with stricter scroll stops (their verdict lines read ok=False because the session card was scrolled past, not because of a bad number; no comma-decimal or non-ASCII digit was found in any pass). No comma-decimal number and no non-ASCII digit appeared on any tab; the only comma hits on Hardware were CPU core index lists (`P-cores: [0,1] · E-cores: [2,3]`, `primary workers (Gigatoken): [0,1]`, `tokenizer primary [0,1] · overflow [2]`), not decimal numbers. The values read with dots: Dashboard `✓ vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`, `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00% · MTP top-1 0.00%` / `scope 0.0% · boundary 0.0% · conf 0.00`, `0.000 tok/s · 0 ms/token`; Training `Learning-rate scale (flipScale; 1.0 = original bases)` with `1.0× (default)`, idle live metrics `0.000e+00` and `0.00%`; Hardware `free 4.28 GB of 9.70 GB`, `RAM total 3.82 GB · available 2.20 GB`, `used 1.60 GB of 3.82 GB`, `core freq kHz: [2307282,2245954,2395281,2194597]`; Experiments `Chunks per arm (1..256), then tokens per chunk`; Checkpoints `PROTO_1228_111304 · VALID LAYOUT`; Vocabulary `CONSTRUCT VOCABULARY (256,000 TOKENS)` and `Target is fixed at 256,000 (16 special + 256 byte tokens + 255,728 merges)`; Settings `Up to date: v1.49.39 (latest release: v1.49.39)`; a second scan of 173 texts (Dashboard and Training only, `loc1539d.py`) found 0 comma-decimals and 0 non-ASCII digits; clearing the locale (`--locales ""` → `[]`) and restarting read the Dashboard dot rows `0 / ∞ · session 0.0 s`, `0.000 tok/s · 0 ms/token` and `0.00e+00`
- **Emulator (main AVD, API 37):** the AVD held v1.49.38 (versionCode 124) and its data (latest valid checkpoint proto_1228_103335, 8,465 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 68 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=125` / `versionName=1.49.39`; **Settings tab:** attempt 1 read the open notification shade (`Display brightness`, `Wi-Fi` …), attempt 2 opened Settings, which already showed `Installed: v1.49.39 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.39 (latest release: v1.49.39).` / `Last check: 2026-12-28 11:04:23` (launch check wait 5.0 s); Check now read the same line (`Last check: 2026-12-28 11:07:12`, 5.2 s, `saw Downloading=False`, Settings re-opened 0 times); **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.978, min 8.061, max 10.767` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_103335`; `RUNNING` at t=16 s; the mid-run probe at t=48 s read `next-token loss per chunk: 10 points, last 9.258, min 8.702, max 9.553`; `READY` at t=215 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_103335 (8,465 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` · 2.75 tok/s · 5687 ms/chunk / `checkpoint: proto_1228_111304 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 8.547 (12.33 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.547, min 6.061, max 9.663`, and the Training tab read `next-token loss per chunk: 32 points, last 8.547, min 6.061, max 9.663`, `loss EMA: 32 points, last 15.810, min 8.675, max 16.799`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 192 (39%), 2 cycles: 80 (16%), 3 cycles: 53 (11%), 4 cycles: 172 (35%)` and `ACL scope distribution: word: 195 (39%), phrase: 134 (27%), sentence: 21 (4%), paragraph: 147 (30%), block: 0 (0%)`; the first history row read `#1 12-28 11:16 · Quick 32 chunks · from proto_1228_103335 (8,465 tokens before) / 497 tokens · EMA 15.680 · next 9.060 · top-1 1.6% · eval 8.547 / 2.75 tok/s · proto_1228_111304 · loss masked to 11,262 ids · probe 9.120→8.644` (heading `RUN HISTORY — newest 6 of 26 runs`); `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, 0 app entries, no FATAL.
- **Drawn charts (screenshots, outside the repo).** the harness screenshots (`shot1539_dash_before.png`, `shot1539_train_before.png`, `shot1539_exp.png`, `shot1539_dash_mid.png`, `shot1539_dash_after.png`, `shot1539_train_after.png`, all outside the repo) show the top of each screen; v1.49.39 changes no drawn text, so no new chart screenshot was taken this round (the chart states were seen in v1.49.38, see that release); the de-DE check read the screen text from `uiautomator dump`, not from screenshots
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.38. Build 571: BUILD SUCCESSFUL in 3m 32s on the first run, 289 tests in 35 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,657,577 B, SHA-256 `a1ac35d0…`; 891 entries; changed (`AndroidManifest.xml`, `classes.dex` 9,047,032 B, `assets/dexopt/baseline.prof` 2,181 B, `META-INF/version-control-info.textproto`); all six `.so` identical. Kotlin 52 files / 10,488 lines (was 52 / 10,485); tests 35 / 6,337 (was 35 / 6,314).
- **Updater:** the v1.49.39 app (versionCode 125, installed with `adb install -r` over v1.49.38) opened the Settings tab on attempt 2 (attempt 1 read the open notification shade: `Display brightness`, `Wi-Fi` …) and already showed the launch check result — `Installed: v1.49.39 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.39 (latest release: v1.49.39).` / `Last check: 2026-12-28 11:04:23` (wait 5.0 s, `saw Downloading=False`, Settings re-opened 0 times); Check now read the same line (`Last check: 2026-12-28 11:07:12`, 5.2 s); the `Install update` button and the system installer screen were not tapped (the runner installs the release APK with `adb install -r`), and no update download was needed because the app was already v1.49.39
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; the screen, card, report and fingerprint text is the same. Rollback = revert the commit.

## v1.49.38 — 2026-12-28

**The empty and non-finite charts now show their name, and one rule decides each state (v1.49.38).** The v1.49.37 audit found a regression in that release: `LineChartView.onDraw` drew the chart title only when a series had data, so an empty chart spoke `next-token loss per chunk: no data yet` but drew only `no data yet`; the Experiments card heading had already dropped the metric, so a fresh install named no series on that card. Now `ChartText.lineState(series)` (EMPTY / NOT_FINITE / DATA) is the one state rule for `ChartText.line` and `LineChartView.onDraw`, the title is drawn in the corner in every state, and the histogram total and empty rule come from `ChartText.total(values)` / `ChartText.hasBars(total)` for both `bars()` and `BarHistView.onDraw`. Stored values, checkpoints, the report text and the native libraries are unchanged.

- **`ChartText.kt`.** New `LineState` enum and `lineState(series)`; `line()` switches on it (same text as v1.49.37). New `total(values)` and `hasBars(total)`; `bars()` uses them. `allFinite` is removed (its job is now `lineState`); `NO_DATA`, `NOT_FINITE` and `LOSS_NEXT_TITLE` stay public.
- **`Ui.kt`.** `LineChartView.onDraw`: the title is drawn at the top right before the state branch, in every state (before: only with a plot); the state comes from `ChartText.lineState`. `BarHistView.onDraw`: `val total = ChartText.total(values)`; `if (!ChartText.hasBars(total))` draws `no data yet` and returns; the share divides by that total (the view's `coerceAtLeast(1)` is gone; `ChartText.rowValue` still treats a 0 total as 1 for direct calls).
- **Screens.** No change: Dashboard, Training and Experiments still use `ChartText.LOSS_NEXT_TITLE`; the Experiments card heading stays `Latest result curves` and its empty chart now draws the series name in the corner; the Training live charts do the same.
- **Tests.** `ChartTextTest` 9 tests (count unchanged): `lineStateTellsEmptyNonFiniteAndData` replaces `nonFiniteSeriesFailsTheDrawableCheck`; `zeroTotalHistogramHasNoBarsToDraw` now pins `total()` / `hasBars(total)`, the three constants and the `bars()` / `line()` edge texts. 288 JVM tests in 35 classes.
- **`app/build.gradle.kts`.** versionCode 123 → 124, versionName 1.49.37 → 1.49.38.
- **Emulator harness (outside the repo).** The v1.49.38 run passed in one pass (boot 68 s; `EMU1538_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The script is `emu1537.py` with the v1.49.38 version checks (before 1.49.37 / 123, after 1.49.38 / 124), the same expected chart texts and `shot1538_*` screenshots via `adb exec-out screencap -p` after each description collection (Dashboard before/mid/after, Training before/after, Experiments; those show the top of each screen). The launch dialog loop tapped `Close app` once at cold start; every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty (0 lines, 0 app entries, no FATAL). The mid-run probe scrolled the Dashboard at t=48 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=7 s and `READY` at t=233 s. Follow-up scripts (outside the repo) scrolled to the charts for the drawn-state screenshots and force-stopped and relaunched the app for the fresh-process Training and Experiments screenshots; the emulator was then killed (`adb emu kill`, 0 qemu processes).
- **Emulator (main AVD, API 37):** the AVD held v1.49.37 (versionCode 123) and its data (latest valid checkpoint proto_1228_094531, 7,968 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 68 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=124` / `versionName=1.49.38`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_094531`; `RUNNING` at t=7 s; the mid-run probe at t=48 s read `next-token loss per chunk: 9 points, last 8.403, min 8.403, max 10.155`, then `10 points, last 8.669, min 8.403, max 10.155` and `11 points, last 9.313, min 8.403, max 10.155`; `READY` at t=233 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_094531 (7,968 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` · 2.58 tok/s · 6053 ms/chunk / `checkpoint: proto_1228_103335 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.428 (13.60 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.978, min 8.061, max 10.767`, and the Training tab read `next-token loss per chunk: 32 points, last 8.978, min 8.061, max 10.767`, `loss EMA: 32 points, last 15.341, min 12.603, max 17.123`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 204 (41%), 2 cycles: 89 (18%), 3 cycles: 35 (7%), 4 cycles: 169 (34%)` and `ACL scope distribution: word: 251 (51%), phrase: 18 (4%), sentence: 122 (25%), paragraph: 106 (21%), block: 0 (0%)`; the first history row read `#1 12-28 10:37 · Quick 32 chunks · from proto_1228_094531 (7,968 tokens before) / 497 tokens · EMA 15.450 · next 9.224 · top-1 3.8% · eval 9.428 / 2.58 tok/s · proto_1228_103335 · loss masked to 11,262 ids · probe 9.252→9.331` (screen heading: newest 6 of 25 runs); `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, 0 app entries, no FATAL.
- **Drawn charts (screenshots, outside the repo).** the harness screenshots (`shot1538_dash_before.png`, `shot1538_train_before.png`, `shot1538_exp.png`, `shot1538_dash_mid.png`, `shot1538_dash_after.png`, `shot1538_train_after.png`, all outside the repo) show the top of each screen; follow-up scripts (outside the repo) scrolled to the charts: `shot1538_train_live.png` and `shot1538_train_hists.png` (after the run) show the drawn corner titles `next-token loss per chunk` (axis `10.767` / `8.061`) and `loss EMA` (axis `17.123` / `12.603`) with the plotted lines, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 204 (41%)`, `2 cycles 89 (18%)`, `3 cycles 35 (7%)`, `4 cycles 169 (34%)` with bars; `shot1538_empty_hists.png` (fresh process, Training tab) shows the two empty line charts drawn `no data yet` with the corner titles `next-token loss per chunk` and `loss EMA` above them (in v1.49.37 the empty Training charts drew no title) and the histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution`; `shot1538_exp_empty.png` (fresh process, Experiments tab) shows the card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet` with the corner title `next-token loss per chunk` above it (in v1.49.37 it drew no title: the regression); `shot1538_empty_live.png` (Dashboard after the relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD)
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.37. Build 570: BUILD SUCCESSFUL in 2m 42s on the first run, 288 tests in 35 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,658,637 B, SHA-256 `7a13fa89…`; 891 entries; 5 changed (`AndroidManifest.xml`, `classes.dex` 9,048,088 B, `assets/dexopt/baseline.prof` 2,186 B, `assets/dexopt/baseline.profm` 229 B, `META-INF/version-control-info.textproto`); all six `.so` identical. Kotlin 52 files / 10,485 lines (was 52 / 10,460); tests 35 / 6,314 (was 35 / 6,310).
- **Updater:** the v1.49.38 app (versionCode 124, installed with `adb install -r` over v1.49.37) opened the Settings tab on attempt 1 and already showed the launch check result — `Installed: v1.49.38 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.38 (latest release: v1.49.38).` / `Last check: 2026-12-28 10:25:26` (wait 7.4 s, `saw Downloading=False`, Settings re-opened 0 times); Check now read the same line (`Last check: 2026-12-28 10:27:43`, 6.0 s); the `Install update` button and the system installer screen were not tapped (the runner installs the release APK with `adb install -r`), and no update download was needed because the app was already v1.49.38
- **Docs cleanup.** The doubled `---` separator before the v1.49.36 DEVELOPMENT_LOG entry (left by the v1.49.37 docs dedupe) is removed.
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; stored values and the report text are unchanged. Visible change: the drawn corner titles on empty and non-finite charts (before: none). Rollback = revert the commit; v1.49.37 then builds and runs with the same stored data.

## v1.49.37 — 2026-12-28

**The drawn charts and their screen-reader text now tell the same story (v1.49.37).** In v1.49.36 an all-zero histogram read `no data yet` to TalkBack but still drew ten `0 (0%)` rows, and a series with a NaN or infinite value read `not a finite value` but drew NaN axis labels. Now `ChartText` owns both decisions (`ChartText.hasBars`, `ChartText.allFinite`) and the words (`ChartText.NO_DATA`, `ChartText.NOT_FINITE`): `BarHistView.onDraw` draws `no data yet` for a zero total, `LineChartView.onDraw` draws `not a finite value` for a non-finite series, and the descriptions use the same words. The next-token loss series now has one name, `next-token loss per chunk` (`ChartText.LOSS_NEXT_TITLE`), on the Dashboard, the Training tab (was `loss next-token`) and the Experiments tab (was `loss next-token per chunk`); the Experiments card heading is `Latest result curves` so the title is not repeated. Stored values, checkpoints, the report text and the native libraries are unchanged.

- **`ChartText.kt`.** New public constants `NO_DATA = "no data yet"`, `NOT_FINITE = "not a finite value"` and `LOSS_NEXT_TITLE = "next-token loss per chunk"`; new predicates `allFinite(series)` (every value is finite; true for an empty list) and `hasBars(values)` (values present and total above 0). `line()` and `bars()` use them.
- **`Ui.kt`.** `LineChartView.onDraw`: after the frame and grid, an empty series draws `ChartText.NO_DATA`; a series where `allFinite` is false draws `ChartText.NOT_FINITE` and returns (before: NaN axis labels, no line). `BarHistView.onDraw`: when `hasBars` is false it draws `ChartText.NO_DATA` at the left, vertically centred, and returns (before: ten `0 (0%)` rows and empty bars). The plot and the drawn rows of a non-zero histogram are unchanged.
- **`DashboardScreen.kt`, `TrainingScreen.kt`, `ExperimentsScreen.kt`.** All three loss charts set `title = ChartText.LOSS_NEXT_TITLE`. The Training line chart title and description change from `loss next-token: …` to `next-token loss per chunk: …`; the Experiments chart title from `loss next-token per chunk` to `next-token loss per chunk`, and its card heading from `Latest result curves (loss next-token per chunk)` to `Latest result curves`. The Dashboard text is unchanged.
- **`app/build.gradle.kts`.** versionCode 122 → 123, versionName 1.49.36 → 1.49.37.
- **Tests.** `ChartTextTest` 7 → 9 tests: `nonFiniteSeriesFailsTheDrawableCheck`, `zeroTotalHistogramHasNoBarsToDraw`; `lineWithDataNamesPointsLastMinMax` now uses `ChartText.LOSS_NEXT_TITLE`. 288 JVM tests in 35 classes.
- **Emulator harness (outside the repo).** The v1.49.37 run passed in one pass (boot 64 s; `EMU1537_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The script is `emu1536.py` with one changed expected text (the Training line chart `next-token loss per chunk: …`, was `loss next-token: …`) and `shot()` screenshots via `adb exec-out screencap -p` after each description collection (Dashboard before/mid/after, Training before/after, Experiments; those show the top of each screen). The launch dialog loop tapped `Close app` once at cold start; every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty. The mid-run probe scrolled the Dashboard at t=50 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=3 s and `READY` at t=196 s. Two follow-up scripts (outside the repo) scrolled to the charts for the drawn-state screenshots and force-stopped and relaunched the app for the fresh-process Training screenshots; the emulator was then killed.
- **Emulator (main AVD, API 37):** the AVD held v1.49.36 (versionCode 122) and its data (latest valid checkpoint proto_1228_090231, 7,471 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=123` / `versionName=1.49.37`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet` (was `loss next-token: no data yet`), `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet` (was `loss next-token per chunk: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_090231`; `RUNNING` at t=3 s; the mid-run probe at t=50 s read `next-token loss per chunk: 12 points, last 9.857, min 8.592, max 9.857` and `next-token loss per chunk: 13 points, last 9.705, min 8.592, max 9.857`; `READY` at t=196 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_090231 (7,471 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_094531 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.081 (13.10 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857`, and the Training tab read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` (was `loss next-token: …`), `loss EMA: 32 points, last 15.872, min 10.754, max 16.588`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 210 (42%), 2 cycles: 87 (18%), 3 cycles: 53 (11%), 4 cycles: 147 (30%)` and `ACL scope distribution: word: 121 (24%), phrase: 189 (38%), sentence: 89 (18%), paragraph: 98 (20%), block: 0 (0%)`; the new #1 history row was `12-28 09:48 · Quick 32 chunks · from proto_1228_090231 (7,471 tokens before)` / `497 tokens · EMA 15.466 · next 9.102 · top-1 2.2% · eval 9.081` / `2.99 tok/s · proto_1228_094531 · loss masked to 11,262 ids · probe 8.876→9.016`; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.37 (versionCode 123) (the runner printed the new #1 history row above the rows that were #1–#5 before; it does not print a total count), latest valid checkpoint proto_1228_094531 (7,968 tokens trained) and app locale []; emulator killed, qemu 0.
- **Drawn charts (screenshots, outside the repo).** the harness screenshots (`shot1537_dash_before.png`, `shot1537_train_before.png`, `shot1537_exp.png`, `shot1537_dash_mid.png`, `shot1537_dash_after.png`, `shot1537_train_after.png`, all outside the repo) show the top of each screen; two follow-up scripts and direct `adb` taps scrolled to the charts: `shot1537_train_live.png` (after the run) shows the drawn corner titles `next-token loss per chunk` and `loss EMA` with the axis values `9.857` / `8.592` and `16.588` / `10.754`, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 210 (42%)`, `2 cycles 87 (18%)` with bars; `shot1537_empty_hists2.png` (fresh process, Training tab) shows both histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution` (before: ten `0 (0%)` rows) and the two line charts drawn `no data yet`; `shot1537_train_empty_live.png` (Dashboard after that relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; `shot1537_exp.png` shows the Experiments card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD)
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.36. Build 569: the first attempt failed at test compile (one `assertTrue(...) == false` typing slip in the new test, fixed at once; log `g1537_first.log`); the fixed build gave BUILD SUCCESSFUL in 57 s, 288 tests in 35 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,657,289 B, SHA-256 `3c722ddb…`; 891 entries; all six `.so` identical. Kotlin 52 files / 10,460 lines (was 52 / 10,424); tests 35 / 6,310 (was 35 / 6,277).
- **Updater:** the v1.49.37 app (versionCode 123, installed with `adb install -r` over v1.49.36) opened the Settings tab on attempt 1 and already showed the launch check result — `Installed: v1.49.37 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.37 (latest release: v1.49.37).` / `Last check: 2026-12-28 09:38:28` (wait 4.7 s, `saw Downloading=False`, Settings re-opened 0 times); Check now read the same line (`Last check: 2026-12-28 09:39:50`, 4.6 s); the `Install update` button and the system installer screen were not tapped (the runner installs the release APK with `adb install -r`), and no update download was needed because the app was already v1.49.37
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; stored values and the report text are unchanged. Visible changes: the zero/non-finite charts, the drawn corner titles (Training `loss next-token` → `next-token loss per chunk`, Experiments `loss next-token per chunk` → `next-token loss per chunk`) and the Experiments card heading `Latest result curves`. Rollback = revert the commit; v1.49.36 then builds and runs with the same stored data.

## v1.49.36 — 2026-12-28

**The chart text got three fixes (v1.49.36).** The v1.49.35 audit found that `ChartText` and the histogram drawing built the same row text twice, that all-zero histograms (the state of the Training views before a run) read as ten `0 (0%)` rows, and that the Experiments chart text (`arm A: …`) named no metric. Now `BarHistView.onDraw` and `ChartText.bars` use one row rule (`ChartText.rowLabel` and `ChartText.rowValue`), a histogram with a zero total reads `no data yet`, a series with a NaN or infinite value reads `not a finite value` instead of a raw `NaN`, each histogram heading is one literal, and the Experiments chart title is `loss next-token per chunk`. The drawn chart text is unchanged except the Experiments chart's corner title (it is the chart title); stored values, checkpoints, the report text and the native libraries are unchanged.

- **`ChartText.kt`.** New `rowLabel(labels, i)` and `rowValue(count, total)` (`%d (%.0f%%)` in `Locale.US`) — the row rule used by both `bars()` and `BarHistView.onDraw`. `bars()`: an empty array or a total of 0 reads `<title>: no data yet` (before: five `0 (0%)` rows). `line()`: a NaN or infinite value anywhere in the series reads `<title>: N points, not a finite value` (`1 point` for one value).
- **`Ui.kt`.** `BarHistView.onDraw` calls `ChartText.rowLabel` and `ChartText.rowValue`; drawn output unchanged.
- **`TrainingScreen.kt`.** `depthHeading` and `scopeHeading` are one literal each, shared by the visible label and the view title.
- **`ExperimentsScreen.kt`.** The chart title is `loss next-token per chunk` (the series is the newest run's `lossNextSeries`); before `arm A`, which named no metric and assumed the arm. The title is drawn in the chart corner, so the drawn corner label changes too.
- **`app/build.gradle.kts`.** versionCode 121 → 122, versionName 1.49.35 → 1.49.36.
- **Tests.** `ChartTextTest` 5 → 7 tests: `rowTextIsOneRuleForDrawingAndDescription`, `lineWithNonFiniteValueSaysSo`; the zero-total case now asserts `no data yet`. 286 JVM tests in 35 classes (was 284 in 35).
- **Emulator harness (outside the repo).** The same `content-desc` check: Dashboard before a run, Training tab before a run (now four `no data yet` texts), Experiments tab (now `loss next-token per chunk: no data yet`), the Dashboard during and after one Quick run, and the Training tab after it; `A11Y_VERDICT` (a failed verdict exits with code 3). The v1.49.36 run passed in one pass (boot 56 s; `EMU1536_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The script is `emu1535.py` with the new texts: four `no data yet` Training descriptions before the run (no `0 (0%)` rows), `loss next-token per chunk: no data yet` on the Experiments tab, and the Training histograms after the run must start with a bucket label and must not be the all-zero rows. The launch dialog loop tapped `Close app` once at cold start; every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty. The mid-run probe scrolled the Dashboard at t=48 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=9 s and `READY` at t=215 s.
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.35. Build 568: BUILD SUCCESSFUL in 2m 34s on the first run, 286 tests in 35 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,656,729 B, SHA-256 `726b2974…`; 891 entries; all six `.so` identical. Kotlin 52 files / 10,421 lines (was 52 / 10,401); tests 35 / 6,269 (was 35 / 6,246).
- **Emulator (main AVD, API 37):** the AVD held v1.49.35 (versionCode 121) and its data (latest valid checkpoint proto_1228_082111, 6,974 tokens trained; 22 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 56 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=122` / `versionName=1.49.36`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet` (before: ten `0 (0%)` rows); the Experiments tab read `loss next-token per chunk: no data yet` (before: `arm A: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_082111`; `RUNNING` at t=9 s; the mid-run probe at t=48 s read `next-token loss per chunk: 9 points, last 8.821, min 8.796, max 9.363` and `next-token loss per chunk: 10 points, last 8.658, min 8.658, max 9.363`; `READY` at t=215 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_082111 (6,974 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_090231 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 8.891 (12.83 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012`, and the Training tab read `loss next-token: 32 points, last 8.713, min 8.289, max 10.012`, `loss EMA: 32 points, last 15.477, min 9.976, max 16.862`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 202 (41%), 2 cycles: 77 (15%), 3 cycles: 50 (10%), 4 cycles: 168 (34%)` and `ACL scope distribution: word: 107 (22%), phrase: 173 (35%), sentence: 139 (28%), paragraph: 78 (16%), block: 0 (0%)`; the new #1 history row was `12-28 09:05 · Quick 32 chunks · from proto_1228_082111 (6,974 tokens before)` / `497 tokens · EMA 15.744 · next 9.025 · top-1 3.2% · eval 8.891` / `2.88 tok/s · proto_1228_090231 · loss masked to 11,262 ids · probe 9.172→8.893` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.36 (versionCode 122) with the new #1 history row (the runner prints rows #1–#6 only, not a total count), latest valid checkpoint proto_1228_090231 (7,471 tokens trained) and app locale []; emulator killed, qemu 0.
- **Updater:** the v1.49.36 app (versionCode 122, installed with `adb install -r` over v1.49.35) opened the Settings tab on attempt 1 and already showed the launch check result — `Installed: v1.49.36 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.36 (latest release: v1.49.36).` / `Last check: 2026-12-28 08:55:06` (wait 5.8 s, `saw Downloading=False`, Settings re-opened 0 times); Check now read the same line (`Last check: 2026-12-28 08:56:44`, 5.1 s); the `Install update` button and the system installer screen were not tapped (the runner installs the release APK with `adb install -r`), and no update download was needed because the app was already v1.49.36
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; the drawn text elsewhere, stored values and the report text are unchanged. Rollback = revert the commit; v1.49.35 then builds and runs with the same stored data (zero histograms as `0 (0%)` rows, the `arm A` title, raw `NaN`).

## v1.49.35 — 2026-12-28

**The six charts have screen-reader text (v1.49.35).** `LineChartView` and `BarHistView` drew their labels and numbers on a canvas, and no view in the app set a content description, so TalkBack read nothing for the loss curves and the depth/scope histograms (Dashboard 1 chart, Training 4, Experiments 1). Now each view sets its `contentDescription` from the same fields it draws: a line chart reads `next-token loss per chunk: 32 points, last 9.081, min 8.950, max 9.512` (or `1 point, 9.081` / `no data yet`), a histogram reads `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 512 (100%), …`. The text comes from the new pure helper `ChartText` and uses `fmtUs` (`Locale.US`). Drawing, stored values, the report text and the native libraries are unchanged.

- **`ChartText.kt` (new, 52nd Kotlin file).** `object ChartText`: `line(name, series)` and `bars(name, labels, values)` — pure functions (no Android types, host-testable), numbers via `fmtUs`, the drawn rounding `%d (%.0f%%)`, the index fallback label, a zero total counted as 1, and the fallback names `Line chart` / `Histogram`.
- **`Ui.kt`.** `LineChartView.series` / `.title` and `BarHistView.values` / `.labels` / new `.title` call a private `refreshDescription()`, `init` sets `no data yet`; `BarHistView.title` is used only for the screen-reader text (the Training screen shows its own heading).
- **`TrainingScreen.kt`.** The two histograms get their headings as titles (`Recurrent depth distribution`, `ACL scope distribution`); the line charts keep their drawn titles.
- **`app/build.gradle.kts`.** versionCode 120 → 121, versionName 1.49.34 → 1.49.35.
- **Tests.** New `ChartTextTest` (5 tests): line with data, 1 point / no data / `Line chart` fallback, every bar row, rounding + index fallback + zero total + `Histogram` fallback, and `Locale.GERMANY` keeps the dot decimal. 284 JVM tests in 35 classes (was 279 in 34).
- **Emulator harness (outside the repo).** New check: read the `content-desc` attributes of the UI tree (`uiautomator dump`) on the Dashboard before a run, the Training tab before a run, the Experiments tab, and the Dashboard and The Training tab after one Quick run; the runner prints each description and an `A11Y_VERDICT` line (a failed verdict exits with code 3). The v1.49.35 run passed in one pass (boot 64 s; `EMU1535_EXIT=0`; `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`). The new step reads `descs(xml)` from each `uiautomator dump` (the `content-desc` attribute) and scrolls each screen (`collect_descs`) until all descriptions are seen. The launch dialog loop tapped `Close app` once at cold start; every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`; the crash buffer was empty. The mid-run probe scrolled the Dashboard at t=49 s and returned to the top before the next badge read; the run loop logged `RUNNING` at t=3 s and `READY` at t=195 s.
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.34. Build 567: BUILD SUCCESSFUL in 3m 3s on the first run, 284 tests in 35 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,656,133 B, SHA-256 `f027aeb4…`; 891 entries; all six `.so` identical. Kotlin 52 files / 10,401 lines (was 51 / 10,331); tests 35 / 6,246 (was 34 / 6,185).
- **Emulator (main AVD, API 37):** the AVD held v1.49.34 (versionCode 120) and its data (latest valid checkpoint proto_1228_072848, 6,477 tokens trained; 21 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=121` / `versionName=1.49.35`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.164, min 8.256, max 9.604` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 0 (0%), 2 cycles: 0 (0%), 3 cycles: 0 (0%), 4 cycles: 0 (0%)` and `ACL scope distribution: word: 0 (0%), phrase: 0 (0%), sentence: 0 (0%), paragraph: 0 (0%), block: 0 (0%)`; the Experiments tab read `arm A: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_072848`; `RUNNING` at t=3 s; the mid-run probe at t=49 s read `next-token loss per chunk: 13 points, last 9.954, min 8.200, max 9.954`; `READY` at t=195 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_072848 (6,477 tokens trained before this run)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_082111 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.132 (13.17 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075`, and the Training tab read `loss next-token: 32 points, last 9.230, min 8.200, max 10.075`, `loss EMA: 32 points, last 15.292, min 11.738, max 16.447`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 193 (39%), 2 cycles: 84 (17%), 3 cycles: 43 (9%), 4 cycles: 177 (36%)` and `ACL scope distribution: word: 178 (36%), phrase: 110 (22%), sentence: 96 (19%), paragraph: 113 (23%), block: 0 (0%)`; the new #1 history row was `12-28 08:24 · Quick 32 chunks · from proto_1228_072848 (6,477 tokens before)` / `497 tokens · EMA 15.360 · next 9.081 · top-1 3.8% · eval 9.132` / `3.00 tok/s · proto_1228_082111 · loss masked to 11,262 ids · probe 9.186→9.109` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.35 (versionCode 121) with 22 history entries, latest valid checkpoint proto_1228_082111 (6,974 tokens trained) and app locale []; emulator killed, qemu 0.
- **Updater:** the v1.49.35 app (versionCode 121, installed with `adb install -r` over v1.49.34) opened the Settings tab on attempt 1 and already showed the launch check result — `Installed: v1.49.35 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.35 (latest release: v1.49.35).` / `Last check: 2026-12-28 08:13:57` (wait 5.2 s, `saw Downloading=False`, Settings re-opened 0 times); Check now read the same line (`Last check: 2026-12-28 08:15:32`, 5.3 s); the `Install update` button and the system installer screen were not tapped (the runner installs the release APK with `adb install -r`), and no update download was needed because the app was already v1.49.35
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; drawing, stored values and report text are unchanged. Rollback = revert the commit; v1.49.34 then builds and runs with the same stored data (the charts have no screen-reader text).

## v1.49.34 — 2026-12-28

**The screen number formats that used the phone's locale now use `Locale.US` through one helper (v1.49.34).** The screen formats other than `fmtBytes` (fixed in v1.42.1) called `String.format` without a locale, so a decimal-comma phone (for example German) showed `0,00e+00`, `0,0 s`, `0,000 tok/s` and `5.483` on the Dashboard and the other screens, while the automatic card, the report, the run history and the Rust core showed `0.00e+00`, `0.0 s`, `3.94 tok/s` and `5,483` on the same screen. `Ui.kt` now has one helper, `fmtUs(pattern, vararg args)`, that formats with `Locale.US`; the 44 remaining default-locale calls go through it, and `fmtBytes` and the chart labels use it too. Only screen text changes: stored values, checkpoint files, the history entry format and the report text are the same.

- **`Ui.kt`.** New `fmtUs(pattern, vararg args): String = String.format(Locale.US, pattern, *args)` with a KDoc; `fmtBytes` calls it for its three decimal branches (output unchanged); the `LineChartView` axis labels (`%.3f`) and the `BarHistView` labels (`%d (%.0f%%)`) use it.
- **The 44 call sites.** `DashboardScreen.kt` 9, `TrainingScreen.kt` 15, `HardwareScreen.kt` 7, `TrainingService.kt` 5, `CheckpointsScreen.kt` 2, `VocabularyScreen.kt` 2, `SettingsScreen.kt` 1. No `String.format` in `app/src/main` uses the default locale any more.
- **`app/build.gradle.kts`.** versionCode 119 → 120, versionName 1.49.33 → 1.49.34.
- **Tests.** 279 JVM tests in 34 classes (was 278): `FmtBytesTest.screenNumbersUseTheUsLocale` sets `Locale.GERMANY` (restored in `finally`) and checks `fmtUs` and `fmtBytes`.
- **Emulator harness (outside the repo).** New L1/L2 locale steps and a `LOCALE_VERDICT` line (a failed verdict exits with code 3). The v1.49.34 run passed in one pass (boot 60 s; `EMU1534_EXIT=0`; `LOCALE_VERDICT old_de_comma=True old_default_dot=True new_de_dot=True ok=True`). The new L1/L2 steps set the app locale with `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` and clear it with `--locales ""` (each change checked with `cmd locale get-app-locales`: `[de-DE]` / `[]`), force-stop and restart the app, scroll to the Dashboard `CURRENT SESSION` card and pair each label with the next text; the first L1 read collected 9 rows (the screen with `Flip rate / step` did not yet show `Engine memory`), the other three reads collected 10 rows. The launch dialog loop tapped `Close app` once at cold start (the app was then started again by `launch_sleep`); no `Allow` dialog and no `isn't responding` dialog appeared during the locale restarts (`no_anr` did nothing). Every Settings wait logged `Settings re-opened=0` and `saw Downloading=False`. The B banner named 20 runs before and 21 after, and the measured lines matched (`newest 6 of 20 runs` → `newest 6 of 21 runs`; report `RUN HISTORY (newest first, 21 runs)`).
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.33. Build 566: BUILD SUCCESSFUL in 2m 49s on the first run, 279 tests in 34 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,653,521 B, SHA-256 `29bf4087…`; 891 entries; all six `.so` identical. Kotlin 51 files / 10,331 lines (was 51 / 10,318); tests 34 / 6,185 (was 34 / 6,163).
- **Emulator (main AVD, API 37):** the AVD held v1.49.33 (versionCode 119) and its data (latest valid checkpoint proto_1228_062421, 5,980 tokens trained; 20 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 60 s; at cold start the script's launch dialog loop tapped `Close app` once; **L1 (v1.49.33, app locale de-DE):** `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`, the app was force-stopped and restarted, the Dashboard `CURRENT SESSION` card read (9 rows up to `Flip rate / step`) showed the comma decimals — `State idle`, `0 / ∞ · session 0,0 s`, `engram hit 0,0%`, `top-1 0,00% · MTP top-1 0,00%` / `scope 0,0% · boundary 0,0% · conf 0,00`, `0,000 tok/s · 0 ms/token`, `0,00e+00` (`comma decimals = True`); clearing the locale (`--locales ""` → `[]`) and restarting the same app read `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00%`, `0.000 tok/s · 0 ms/token`, `0.00e+00` and `Engine memory 75.9 MB (params 32 MB + optimizer 32 MB + KV 3.0 MB)` (10 rows, `dot decimals = True`); the app's own launch check at that restart found release v1.49.34 (`Last check: 2026-12-28 07:18:53`); the Settings tab (attempt 1) read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.34 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, Check now re-verified the cached APK (5.9 s, same line, `Last check: 2026-12-28 07:21:36`), `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=120` / `versionName=1.49.34`; the v1.49.34 launch check (4.7 s) read `Up to date: v1.49.34 (latest release: v1.49.34).` (`Last check: 2026-12-28 07:21:53`), Check now (4.6 s) read it again (`07:23:13`), and the Hardware tab read `ima_core 0.23.0 (Rust)`; **L2 (v1.49.34, app locale de-DE):** after the same locale change and restart the `CURRENT SESSION` card (10 rows) read `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00% · MTP top-1 0.00%` / `scope 0.0% · boundary 0.0% · conf 0.00`, `0.000 tok/s · 0 ms/token`, `0.00e+00` and `Engine memory 75.9 MB` (`dot decimals = True`), and the locale was cleared again (`[]`); the runner printed `LOCALE_VERDICT old_de_comma=True old_default_dot=True new_de_dot=True ok=True`; on the Dashboard the history heading was `RUN HISTORY — newest 6 of 20 runs`, the budget spinner was `Quick: 32 chunks × 16 tokens (512 tokens)`, Start mode `continue from a checkpoint` with `Latest valid: proto_1228_062421`; the Quick run went `RUNNING` at t=8 s and `READY` at t=157 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_062421 (5,980 tokens trained before this run)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_072848 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.076 (13.09 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` / `probe: same 128 tokens at token 6,492: NLL 8.794 before training → 9.119 after (0.325 higher)` / `vs previous Quick run (32 chunks): next-token loss +0.012 · loss EMA +0.177 · top-1 accuracy −2.0% · unseen NLL +0.252 · probe gain −0.399 · speed −0.06 tok/s`); the heading moved to `RUN HISTORY — newest 6 of 21 runs`, the new #1 row was `12-28 07:31 · Quick 32 chunks · from proto_1228_062421 (5,980 tokens before)` / `497 tokens · EMA 15.508 · next 8.867 · top-1 2.4% · eval 9.076` / `3.88 tok/s · proto_1228_072848 · loss masked to 11,262 ids · probe 8.794→9.119`, and #2–#6 are the rows that were #1–#5 before; the report dialog opened after 5 swipes (`Automatic prototype report`, 7,896 chars, 127 lines) with `RUN HISTORY (newest first, 21 runs)` and 21 rows; the Dashboard came back with `Latest valid: proto_1228_072848`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.34 (versionCode 120) with 21 history entries, latest valid checkpoint proto_1228_072848, history 21 of 32 and app locale []; emulator killed, qemu 0.
- **Updater:** the v1.49.33 app on the AVD (versionCode 119) read its update card in the Settings tab, opened on attempt 1: the card was already in the downloaded state — `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.34 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 07:18:53` — because the app's own launch check after the L1 locale restart (default locale) found release v1.49.34 and downloaded it before the A section read the card (`Downloading` was not seen: `saw Downloading=False`, Settings re-opened 0 times); Check now re-verified the cached APK (`cachedApkDecision` + core `sha256File`, 5.9 s) and read the same downloaded line with `Last check: 2026-12-28 07:21:36`; `adb install -r` printed `Performing Streamed Install` / `Success` and the installed app read `versionCode=120` / `versionName=1.49.34`; the v1.49.34 launch check (4.7 s) read `Installed: v1.49.34 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.34 (latest release: v1.49.34).` / `Last check: 2026-12-28 07:21:53`, and Check now (4.6 s) read the same line with `Last check: 2026-12-28 07:23:13` (the downloaded card), while the `Install update` button and the system installer screen were not tapped (the runner installs with `adb install -r`)
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; stored values and report text are unchanged. Rollback = revert the commit; v1.49.33 then builds and runs with the same stored data (on decimal-comma phones the screen numbers return to the default-locale format).

## v1.49.33 — 2026-12-28

**`PrototypeReport.kt` is split into three objects (v1.49.33) — the code item the v1.49.32 audit queued and the last structural gap named by the audits.** The old object (533 lines) held the Dashboard card state with its cache, the report assembly, the detail and sample formatters and the pure history lines. It is now `PrototypeCard` (`PrototypeCard.kt`, 314 lines: `CardState`, `SampleRow`, `CheckRow`, `CardEntry` with a wrapped KDoc, the `CardCache` holder, `cardFresh`, `clearCardCache`, `cardState`, the detail and sample builders and one owner for the no-result card, `NO_RESULT_DETAIL` + `noneCard`), `PrototypeHistoryText` (`PrototypeHistoryText.kt`, 179 lines, `internal object`, pure: `historyHeading`, `historyViewKey`, `formatHistory`, `repeatOfNewest`, `sameResult`, `previousLine`, `budgetLabel`) and `PrototypeReport` (`PrototypeReport.kt`, 100 lines: `report(ctx)`, `specSummary(spec)`).

- **`PrototypeReport.kt` (533 → 100 lines).** `object PrototypeReport` keeps `report(ctx)` and `specSummary(spec)` only and calls `PrototypeCard.*` and `PrototypeHistoryText.formatHistory`.
- **Callers and KDoc.** `DashboardScreen.kt`: `cardState` and `boundaryHit` from `PrototypeCard`, `historyHeading` and `historyViewKey` from `PrototypeHistoryText`; KDoc pointers in `Auto.kt`, `PrototypeStore.kt` (`CardCache`), `PrototypeFormat.kt`, `CoreNative.kt` and the two test headers.
- **`app/build.gradle.kts`.** versionCode 118 → 119, versionName 1.49.32 → 1.49.33.
- **Tests.** 278 JVM tests in 34 classes, no new test method (`PrototypeTextTest` 83, `PrototypeStoreTest` 13). `PrototypeTextTest.kt` 1,431 → 1,451 lines (176 references remapped), `CoreReportTest.kt` (10 references). `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` adds a 4th stored run while the no-result card is cached: a non-`none` → non-`none` stamp change rebuilds the card (new instance, 4 rows, total 4, key `RUN HISTORY — newest first (4 runs)|…`, cached again) and the saved/deleted round trip returns the same 4-row card and key.
- **Emulator harness (outside the repo).** `wait_status` logs the first screen-text change and re-opens Settings (rate-limited) when no status line is visible; the v1.49.32 Settings tab stayed open this round, so the update card was read directly and the re-open path did not run.
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.32. Build 565: BUILD SUCCESSFUL in 2m 50s on the first run, 278 tests in 34 classes, 0 failed, 0 warnings (`grep -c '^w: '` = 0). APK 12,654,545 B, SHA-256 `3375fa21…`; 891 entries; all six `.so` identical. Kotlin 51 files / 10,318 lines (was 49 / 10,255); tests 34 / 6,163 (was 34 / 6,143).
- **Emulator (main AVD, API 37):** the AVD held v1.49.32 (versionCode 118) and its data (latest valid checkpoint proto_1228_054726, 5,483 tokens trained; 19 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 60 s; at cold start the script's launch dialog loop tapped `Close app` three times (no `system ui isn't responding` this time); the v1.49.32 Settings tab opened on attempt 1 and its update card already read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.33 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 06:17:34` — the old app's own launch check after boot had found release v1.49.33 and downloaded it before the runner looked (the polls saw `Downloading=False`, Settings re-opened 0 times); Check now re-verified the cached APK (`cachedApkDecision` + core `sha256File`, 5.2 s) and read the same downloaded line with `Last check: 2026-12-28 06:20:05`; `adb install -r` printed `Performing Streamed Install` / `Success` and the installed app read `versionCode=119` / `versionName=1.49.33`; the v1.49.33 launch check (5.3 s) read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.33 (latest release: v1.49.33).` / `Last check: 2026-12-28 06:20:24`, and Check now (4.7 s) read the same with `Last check: 2026-12-28 06:21:42`; the Hardware tab read `ima_core 0.23.0 (Rust)`; on the Dashboard the history heading was `RUN HISTORY — newest 6 of 19 runs` with `Latest valid: proto_1228_054726`, mode `Start: continue from a checkpoint`, budget `Quick: 32 chunks × 16 tokens (512 tokens)`; Start ran to READY in 164 s: checkpoint `proto_1228_062421` (5,980 tokens trained = 5,483 + 497), card `unseen: NLL 8.824 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,995: NLL 8.868 before training → 8.794 after (0.074 lower)`, `vs previous Quick run (32 chunks): next-token loss −0.088 · loss EMA −0.314 · top-1 accuracy +0.8% · unseen NLL +0.164 · probe gain +0.123 · speed +0.26 tok/s`; the heading then read `RUN HISTORY — newest 6 of 20 runs`, #1 `12-28 06:26 · Quick 32 chunks · from proto_1228_054726 (5,483 tokens before)` and #2–#6 the five rows that were #1–#5 before; Report opened after 7 swipes (7,889 chars, 124 lines): `RUN HISTORY (newest first, 20 runs)` with 20 rows — #1 `497 tokens · EMA 15.331 · next 8.856 · top-1 4.4% · eval 8.824` / `3.94 tok/s · proto_1228_062421 · loss masked to 11,262 ids · probe 8.868→8.794`, #20 `12-27 17:10 · Quick 32 chunks · fresh weights` (`proto_1227_170825`); the Dashboard reopened on attempt 1; crash buffer 0, app entries 0, uiautomator crash lines 0, FATAL []; the AVD now holds v1.49.33 (versionCode 119) with 20 history entries and latest valid checkpoint proto_1228_062421; emulator killed, qemu 0.
- **Updater:** the v1.49.32 app on the AVD (versionCode 118) read its update card in the Settings tab, opened on attempt 1: the card was already in the downloaded state — `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.33 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 06:17:34` — because the app's own launch check after boot found release v1.49.33 and downloaded it before the runner looked (the `Downloading` state was not seen: `saw Downloading=False`); Check now re-verified the cached APK (`cachedApkDecision` + core `sha256File`, 5.2 s) and read the same downloaded line with `Last check: 2026-12-28 06:20:05`, and a second read matched; after `adb install -r` the v1.49.33 app's launch check read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.33 (latest release: v1.49.33).` / `Last check: 2026-12-28 06:20:24` and its Check now read the same with `Last check: 2026-12-28 06:21:42`; the updater code is unchanged since v1.49.10; this is the first round since v1.49.30 whose update card was visible to the runner, and the automatic download of v1.49.33 by the v1.49.32 launch check is shown by its result (the downloaded card), while the `Install update` button and the system installer screen were not tapped (the runner installs with `adb install -r`)
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged; the screen texts are the same. Rollback = revert the commit; v1.49.32 then builds and runs with the same stored data.

## v1.49.32 — 2026-12-28

**The `NOT RUN YET` card is cached on the same `CardEntry` path as every other card state (v1.49.32) — closing the code item the v1.49.31 audit queued. In the no-result state `cardState` re-read `prototype_history.json`, formatted six rows and built a fresh `CardState` on every 1.5 s Dashboard tick, through a second copy of the history read/format block. `CardEntry.forResult` is now nullable and `cardFresh(entry, r: JSONObject?, dir, stamp)` compares it; `cardState` reads the history once after the cache check and builds the no-result card as one branch that is then cached, so the ticker does not re-read or re-format the history file, nor rebuild the card, while the directory, the result object (null or not) and the history stamp stay the same (it still loads the result file and the history stamp on each tick). `PrototypeTextTest` 82 → 83; 278 JVM tests in 34 classes. `ima_core` stays 0.23.0; the native libraries are byte-identical to v1.49.31.**

- **`PrototypeReport.kt` (533 lines, was 531).** `CardEntry(dir, forResult: JSONObject?, stamp, value)`; `cardFresh(entry: CardEntry?, r: JSONObject?, dir: String, stamp: String)` = `entry != null && entry.forResult === r && entry.dir == dir && entry.stamp == stamp`. `cardState(dir)`: `load(dir)` → history stamp → cache check → one `loadHistory`/`formatHistory` block → `if (r == null) CardState("none", "NOT RUN YET", …)` else the status branches → publish `CardEntry(dir.path, r, stamp, cs)`. The early-return branch and the second history read are gone.
- **`app/build.gradle.kts`.** versionCode 117 → 118, versionName 1.49.31 → 1.49.32.
- **Tests.** `PrototypeTextTest` 82 → 83 (lines 1,372 → 1,431): `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp` adds null-result cases (matching entry and null result, different stamp, different directory, null vs object, no entry); new `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` (empty directory: `NOT RUN YET` cached, same instance; history file written: new card with 3 rows and total 3, redraw key starting `RUN HISTORY — newest first (3 runs)|`, cached; saving a result replaces the entry; deleting `prototype.json` returns the cached no-result card with the same rows, total and key); the delete path of `cardStateRebuildsWhenTheSavedResultFileChanges` now also checks the `historyViewKey` and that the no-result card is cached. `PrototypeStoreTest` 13 (unchanged). 278 JVM tests in 34 classes (+1).
- **Emulator harness (outside the repo).** `wait_status` now prints the visible screen texts when it times out; the runner checks `versionName` before the update flow and after the install (`VERSION_MISMATCH` exits instead of running version-specific steps on the wrong app); the A1 wait grew from 150 s to 240 s.
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.31 (Rust 85 tests, last run in v1.49.30). Build 564: BUILD SUCCESSFUL in 2m 35s on the first run, 278 tests in 34 classes, 0 warnings (`grep -c 'warning:'` = 0, `grep -c '^w: '` = 0; the first-run log is kept); APK 12,652,325 B `7b8ee6b7…`, versionCode 118, 891 entries; 118 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.31 (versionCode 117) and its data (latest valid checkpoint proto_1228_050730, 4,986 tokens trained; 18 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 72 s; at cold start the script's launch dialog loop tapped `Close app` once and `no_anr` tapped `Close app` for `system ui isn't responding`; the v1.49.31 Settings tab opened on attempt 1 (`settings open on attempt 1`), but the status polls (240 s and 63 s) then found the screen on the Dashboard tab — the new timeout diagnostics printed the visible texts: the 8 tabs, `AUTOMATIC PROTOTYPE (ONE TAP)`, `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: continue from a checkpoint`, `Latest valid: proto_1228_050730`, `Start`, `Stop` — so the v1.49.31 update card and its check/download of v1.49.32 were not read (the crash buffer was cleared again at the start of the resume run, so the pre-install segment has no crash-buffer read); the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); the system restarted the app right after the install (package-update kill, new process at 05:40:22) and its launch check at 05:40:25 read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).`; the first runner then exited on its own post-install version check (it required versionName and versionCode in one line; `version after: ['versionCode=118 minSdk=29 targetSdk=36', 'versionName=1.49.32']` was read correctly), so a resume run checked the installed version and continued; the v1.49.32 Settings tab opened on attempt 1 and read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:40:25`, and Check now at 05:44:50 read `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:44:50`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`; the Dashboard opened on attempt 1 (`[dashboard] open on attempt 1`); before the run it showed Latest valid `proto_1228_050730` (4,986 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 18 runs` with rows #1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` to #6 `12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)`; one continue Quick run reached READY in 171 s (start text: `load proto_1228_050730 (4,986 tokens trained) first, then train the selected budget ...`), the result card showed `checkpoint: proto_1228_054726 · 64.1 MB · weights 32,000,000 B + manifest ok` (5,483 tokens trained after the run), `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.68 tok/s · 4249 ms/chunk · starts at token 4,986 · loss masked to 11,262 of 256,000 ids`, `unseen: NLL 8.660 (12.49 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,498: NLL 8.596 before training → 8.646 after (0.050 higher)` and `vs previous Quick run (32 chunks): next-token loss −0.304 · loss EMA −0.233 · top-1 accuracy +1.8% · unseen NLL +0.191 · probe gain +0.355 · speed +0.12 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 19 runs` with rows #1 `12-28 05:50 · Quick 32 chunks · from proto_1228_050730 (4,986 tokens before)` to #6 `12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)`, and Latest valid `proto_1228_054726`; the report dialog showed 7,434 characters in 121 lines, `RUN HISTORY (newest first, 19 runs)` and all 19 rows (#1 `12-28 05:50 · Quick 32 chunks · from proto_1228_050730 (4,986 tokens before)` / `497 tokens · EMA 15.645 · next 8.944 · top-1 3.6% · eval 8.660` / `3.68 tok/s · proto_1228_054726 · loss masked to 11,262 ids · probe 8.596→8.646`; #19 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825), found after 6 swipes; after closing it the Dashboard opened on attempt 1 again; the crash buffer (cleared at the start of the resume run) at the end held 0 lines; the AVD now holds v1.49.32 (versionCode 118) with 19 history entries and latest valid checkpoint proto_1228_054726; emulator killed, qemu 0.
- **Updater:** the v1.49.31 app on the AVD (versionCode 117) opened its Settings tab on attempt 1, but the status polls 240 s and 63 s later found the screen on the Dashboard tab (the timeout diagnostics printed the Dashboard texts), so its update card and the automatic download of v1.49.32 were not read this round; the v1.49.32 app (installed with `adb install -r`; the system restarted it and it ran its launch check at 05:40:25) read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:40:25`, and Check now at 05:44:50 read `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:44:50`; the updater code is unchanged since v1.49.10, and the download path v1.49.31 → v1.49.32 was not exercised on the device this round
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged. Rollback = revert the commit; v1.49.31 then builds a fresh `NOT RUN YET` card on every 1.5 s tick (same rows and count) and `cardFresh` does not accept a null result: the screen texts are the same.

## v1.49.31 — 2026-12-28

**The Dashboard card keeps the stored run history when no saved result exists, a failed result write no longer publishes a mismatched cache entry, and the card-cache check takes the entry itself (v1.49.31) — closing the code items the v1.49.30 audit queued. Deleting `prototype.json` used to hide the stored runs on the card (`NOT RUN YET`, empty history block) while the report still listed them; `cardState(dir)` now reads the history before the no-result return, so the card lists the same stored rows and count as the report. `PrototypeStore.persist` published the new result object even when its write failed, with the stamp of the old file; it now publishes only after a successful write. `PrototypeStore.cache` keeps only its `@Synchronized` monitor (the overlapping `@Volatile` is removed), and `cardFresh(entry, r, dir, stamp)` takes the `CardEntry` itself. `PrototypeTextTest` 82 (one test renamed, two extended), `PrototypeStoreTest` 13 (+1); 277 JVM tests in 34 classes. `ima_core` stays 0.23.0; the native libraries are byte-identical to v1.49.30.**

- **`PrototypeReport.kt` (531 lines, was 521).** `cardState(dir)` reads `PrototypeStore.loadHistory(dir)` before the no-result return: a `NOT RUN YET` card now carries `formatHistory(hist, 6)` rows and `historyTotal` from the stored history (not cached: no result object to key on). `CardEntry` is `internal`; `cardFresh(entry: CardEntry?, r: JSONObject, dir: String, stamp: String)` = `entry != null && entry.forResult === r && entry.dir == dir && entry.stamp == stamp`; the cache check calls `cardFresh(it, r, dir.path, stamp)`.
- **`PrototypeStore.kt` (163 lines, was 158).** `persist(dir, jo)` publishes `ResultEntry` only when `writeText` succeeds; a failed write keeps the previous cache entry. `cache` is a plain field read and written only under the `@Synchronized` methods (`load`, `persist`, `clearCache`); the overlapping `@Volatile` is removed. Class and entry KDoc updated.
- **`app/build.gradle.kts`.** versionCode 116 → 117, versionName 1.49.30 → 1.49.31.
- **Tests.** `PrototypeTextTest` 82 (lines 1,346 → 1,372): `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` renamed to `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp` and rewritten with `CardEntry` objects; `cardStateDoesNotCrossDirectories` now writes two history files of the same length and the same timestamp (equal stamps, different rows) so the directory alone separates the cards; `cardStateRebuildsWhenTheSavedResultFileChanges` delete path now expects 3 history rows and total 3 on the `NOT RUN YET` card (same rows as before the delete). `PrototypeStoreTest` 12 → 13 (lines 211 → 235): new `failedPersistKeepsTheCachedResultAndTheFile` (read-only `prototype.json`: the write fails, `load` returns the old cached object, the file keeps the old content; after the file is writable, `persist` publishes the new object). 277 JVM tests in 34 classes (+1).
- **Emulator harness (outside the repo).** `goto_dashboard` now prints `[dashboard] open on attempt N`, the Dashboard evidence the v1.49.30 audit found missing.
- **Checks.** Rust: no Rust file changed; `libima_core.so`, `libima_engine.so`, `libima_tokenizer.so` byte-identical to v1.49.30 (Rust 85 tests, last run in v1.49.30). Build 563: the first full run compiled all code and ran 277 tests; the new cross-directory test failed on one wrong expectation of the test itself (it assumed the store cache still held `r` for `b` after `cardState(a)` replaced it), fixed in the test; the two changed classes passed in 55 s; the final full run was BUILD SUCCESSFUL in 45 s (incremental, 69 tasks up-to-date), 277 tests in 34 classes; the first full run's log was overwritten by that final run, so the Kotlin warning count of build 563 is not recorded; APK 12,652,501 B `bea2031c…`, versionCode 117, 891 entries; 117 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.30 (versionCode 116) and its data (latest valid checkpoint proto_1228_042307, 4,489 tokens trained; 17 stored runs; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens (hash 69afe6f26e40) recorded in the v1.49.28 run, unchanged); boot 88 s; at cold start the script's launch dialog loop tapped `Close app` once (after two `launch:` lines; the log does not record the process name); the v1.49.30 Settings tab opened on attempt 1 (`settings open on attempt 1`), but after the tap its update card showed none of the status texts for about 218 s (`Check now` not found; the crash buffer holds 2 uiautomator dump crashes at 05:03:15 and 05:03:21 and no `com.iqmax.ima` entry, so the reason is not established), so the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); afterwards `versionCode=117 minSdk=29 targetSdk=36`, `versionName=1.49.31`; the v1.49.31 Settings tab opened on attempt 1 as well; the launch check at 05:03:39 read `Installed: v1.49.31 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.31 (latest release: v1.49.31).` / `Last check: 2026-12-28 05:03:39`, Check now at 05:04:56 read `Up to date: v1.49.31 (latest release: v1.49.31).` / `Last check: 2026-12-28 05:04:56`; in a retry, which first tried `adb install -r -d` with the v1.49.30 APK and did not downgrade the non-debuggable app (version stayed 117), the Settings tab opened on attempt 1 again and Check now at 05:15:34 and the launch check at 05:15:56 read `Up to date: v1.49.31`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`; the Dashboard opened on attempt 1 (`[dashboard] open on attempt 1`); before the run it showed Latest valid `proto_1228_042307` (4,489 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 17 runs` with rows #1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` to #6 `12-28 00:51`; one continue Quick run reached READY in 173 s (start text: `load proto_1228_042307 (4,489 tokens trained) ... from token 4,489`), the result card showed checkpoint `proto_1228_050730` (64.1 MB, weights 32,000,000 B + manifest ok; 4,986 tokens trained), `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.56 tok/s · 4394 ms/chunk · starts at token 4,489 · loss masked to 11,262 of 256,000 ids`, `unseen: NLL 8.469 (12.22 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,001: NLL 8.173 before training → 8.578 after (0.405 higher)` and `vs previous Quick run (32 chunks): next-token loss +0.003 · loss EMA −0.007 · top-1 accuracy −0.4% · unseen NLL +0.382 · probe gain −0.828 · speed −0.54 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 18 runs` with rows #1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` and Latest valid `proto_1228_050730`; the report dialog showed 7,409 characters in 118 lines, `RUN HISTORY (newest first, 18 runs)` and 18 rows (#1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` / `497 tokens · EMA 15.879 · next 9.248 · top-1 1.8% · eval 8.469` / `3.56 tok/s · proto_1228_050730 · loss masked to 11,262 ids · probe 8.173→8.578`; #18 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825), found after 6 swipes; after closing it the Dashboard opened on attempt 1 again; the crash buffer at the end held 113 lines, 0 from `com.iqmax.ima`, 12 uiautomator lines (two uiautomator dump processes crashed at 05:03:15 and 05:03:21); the AVD now holds v1.49.31 (versionCode 117) with 18 history entries and latest valid checkpoint proto_1228_050730; emulator killed, qemu 0.
- **Updater:** the v1.49.30 app on the AVD (versionCode 116) opened its Settings tab on attempt 1, but after the tap its update card showed none of the status texts for about 218 s (`Check now` not found; the crash buffer holds 2 uiautomator dump crashes and no app entry, so the reason is not established), so the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); the v1.49.31 app then read `Installed: v1.49.31 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.31 (latest release: v1.49.31).` at its launch check (05:03:39) and at Check now (05:04:56), and again in a retry (Check now 05:15:34, launch check 05:15:56); the retry first tried `adb install -r -d` with the v1.49.30 APK, which did not downgrade the non-debuggable app (version stayed 117), so the download path v1.49.30 → v1.49.31 was not exercised on the device this round; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged. Rollback = revert the commit; v1.49.30 then hides the history rows on a card without `prototype.json` again (the report still lists them), caches a failed result write under the old file's stamp, and takes six positional arguments in `cardFresh`: normal in-app runs show the same screens.

## v1.49.30 — 2026-12-28

**The Dashboard card cache is now directory-aware, the saved-result cache is one immutable entry, and the cache tests cover the cross-directory and deleted-result paths — closing the code items the v1.49.29 audit queued. `CardEntry` carried only the saved result object and the history stamp, so the same `JSONObject` saved in two directories with the same (empty) history stamp could reuse the other directory's card; it now carries `dir` too, and `cardFresh(cachedFor, cachedDir, cachedStamp, r, dir, stamp)` compares it. `PrototypeStore`'s three `@Volatile` fields `cachedDir/cachedStamp/cachedResult` became one immutable `ResultEntry(dir, stamp, value)` behind one `@Volatile` field, the same publication pattern as the card cache. `PrototypeTextTest` 81 → 82; 276 JVM tests in 34 classes. `ima_core` stays 0.23.0; `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.29 (Rust 85 tests, re-run).**

- **`PrototypeStore.kt` (158 lines, was 166).** `private class ResultEntry(val dir: String, val stamp: String, val value: JSONObject)` + `@Volatile private var cache: ResultEntry? = null`. `load(dir)` returns `entry.value` only when `entry.dir == dir.path && entry.stamp == stamp`; on a missing file for the cached directory it calls `clearCache()`; it publishes `ResultEntry(dir.path, stamp, fixed)`. `persist(dir, jo)` writes first, then publishes `ResultEntry(dir.path, fileStamp(...), jo)`. `clearCache()` is one assignment. Class KDoc names the single entry.
- **`PrototypeReport.kt` (521 lines, was 519).** `CardEntry(val dir: String, val forResult: JSONObject, val stamp: String, val value: CardState)`; `cardFresh(cachedFor: JSONObject?, cachedDir: String, cachedStamp: String, r: JSONObject, dir: String, stamp: String)` = same object, same directory, same stamp; `cardState(dir)` passes `it.dir` and `dir.path` and publishes `CardEntry(dir.path, r, stamp, cs)`.
- **`app/build.gradle.kts`.** versionCode 115 → 116, versionName 1.49.29 → 1.49.30.
- **Tests.** `PrototypeTextTest` 81 → 82 (+1: `cardStateDoesNotCrossDirectories` — the same result object persisted in two directories, both history stamps `none`: `cardState(b)` returns a new card, not the cached card of `a`, and switching back rebuilds `a`'s card with equal content; `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` now also checks a different directory; `cardStateRebuildsWhenTheSavedResultFileChanges` now ends with deleting `prototype.json` → `load` is `null`, the card is `NOT RUN YET` with the exact no-result detail and no history rows, the history file still holds 3 entries). `PrototypeStoreTest` 12 (unchanged). 276 JVM tests in 34 classes (+1).
- **Harness note.** The emulator runner now starts each Settings / Dashboard attempt with `am start -n com.iqmax.ima/.MainActivity` before `cmd statusbar collapse`, the fix queued after the v1.49.29 run needed a host-side `am start`. In this run the Settings tab opened on attempt 1 for the v1.49.29 app and for v1.49.30 (`settings open on attempt 1` twice in the log), and the Dashboard opened (`goto_dashboard` returned True) without host help.
- **Checks.** Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed; no Rust file changed; `libima_core.so` unchanged (782,712 / 879,656 B). Build 562: BUILD SUCCESSFUL in 2m 11s, 276 tests in 34 classes, 0 warnings; APK 12,652,473 B `010bb356…`, versionCode 116, 891 entries; 116 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.29 (versionCode 115) and its data (latest valid checkpoint proto_1228_034721, 3,992 tokens trained; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens recorded in the v1.49.28 run, unchanged); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` on a dialog three times (twice after the first `am start`, once after the second; the log does not record the process name); with the new `am start` at the start of each Settings attempt the v1.49.29 Settings tab opened on attempt 1; it read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.30 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 04:16:45` (the first read after this already showed the ready text, so the `Downloading` state was not observed and the notification text was not read), Check now at 04:18:58 read the cached `Update v1.49.30 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=116 minSdk=29 targetSdk=36`, `versionName=1.49.30`; the Settings tab of v1.49.30 opened on attempt 1 as well; the launch check at 04:19:15 and Check now at 04:20:33 read `Installed: v1.49.30 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.30 (latest release: v1.49.30).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private `prototype.json`; the Dashboard before the run showed Latest valid `proto_1228_034721` (3,992 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 16 runs` with rows #1 `12-28 03:50 · Quick 32 chunks · from proto_1228_030757 (3,495 tokens before)` to #6 `12-28 00:45 · Quick 32 chunks · from proto_1227_234107 (1,010 tokens before)`; one continue Quick run then reached READY in 149 s (start text named `load proto_1228_034721 (3,992 tokens trained)`), the result card showed checkpoint `proto_1228_042307` (64.1 MB, weights 32,000,000 B + manifest ok; 4,489 tokens trained), `unseen: NLL 8.086 (11.67 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 4,504: NLL 8.577 before training → 8.154 after (0.423 lower)` and `vs previous Quick run (32 chunks): next-token loss +0.326 · loss EMA +0.306 · top-1 accuracy −0.2% · unseen NLL −0.522 · probe gain +0.190 · speed +0.66 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 17 runs` with rows #1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` to #6 `12-28 00:51`, Latest valid `proto_1228_042307`; the report dialog showed 6,871 characters in 115 lines, `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 4.10 tok/s · 3811 ms/chunk · starts at token 3,992 · loss masked to 11,262 of 256,000 ids`, `RUN HISTORY (newest first, 17 runs)` and 17 rows (#1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` / `497 tokens · EMA 15.886 · next 9.245 · top-1 2.2% · eval 8.086` / `4.10 tok/s · proto_1228_042307 · loss masked to 11,262 ids · probe 8.577→8.154`; #17 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825); the crash buffer was empty at the end of the run; the AVD now holds v1.49.30 (versionCode 116) with 17 history entries and latest valid checkpoint proto_1228_042307; emulator killed, qemu 0.
- **Updater:** the v1.49.29 app on the AVD (versionCode 115) found v1.49.30 at its launch check (`Last check: 2026-12-28 04:16:45`) and downloaded it; the Settings tab read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.30 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 04:16:45` (the first Settings read already showed the ready text, so the `Downloading` state was not observed); Check now at 04:18:58 served the cached file: `Update v1.49.30 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download; after `adb install -r` of the v1.49.30 APK (versionCode 116, versionName 1.49.30), the v1.49.30 launch check at 04:19:15 and Check now at 04:20:33 showed `Installed: v1.49.30 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.30 (latest release: v1.49.30).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Settings tab of both app versions opened on attempt 1 with the new `am start` harness step; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged. Rollback = revert the commit; v1.49.29 then keys the card cache on the saved result object and the history stamp only and keeps the result cache in three fields under the same lock: for normal in-app runs the screen texts are the same; only a second directory with the same result object and the same history stamp could see the other directory's cached card.

## v1.49.29 — 2026-12-28

**The saved-result cache now keys on the file stamp of `prototype.json`, and the Dashboard card cache is one immutable entry — the follow-up the v1.49.28 audit queued. `PrototypeStore.load(dir)` cached the saved result per directory path only, so an external rewrite of `prototype.json` was never read again in the same process. The new shared `PrototypeStore.fileStamp(dir, name)` (`none`, or `lastModified:length`) keys both the result cache (`prototype.json`) and the card cache (`prototype_history.json`, v1.49.28), so a rewritten result is read again, a deleted result reads as `null` and the card rebuilds for the new result; `historyStamp(dir)` delegates to it. `PrototypeReport` keeps its cached card in one immutable `CardEntry(forResult, stamp, value)` instead of three `@Volatile` fields. `PrototypeTextTest` 80 → 81, `PrototypeStoreTest` 11 → 12; 275 JVM tests in 34 classes. `ima_core` stays 0.23.0; `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.28 (Rust 85 tests, re-run).**

- **`PrototypeStore.kt` (166 lines, was 138).** Shared synchronized `fileStamp(dir: File, name: String)` (v1.49.29); `historyStamp(dir)` delegates to it. `load(dir)` keys the cache on the directory path plus the stamp of `prototype.json` (`cachedStamp`), stores the stamp with the result and, when the file is missing, calls `clearCache()` and returns `null`. `persist(dir, jo)` writes first, then stores the result and its stamp. `clearCache()` drops the in-memory cache for host-test teardown. KDoc names the blind spot: an equal-length rewrite inside one filesystem timestamp tick is not detected.
- **`PrototypeReport.kt` (519 lines, was 517).** `private class CardEntry(val forResult: JSONObject, val stamp: String, val value: CardState)` + `@Volatile private var cardCache: CardEntry?`; `cardFresh(cachedFor: JSONObject?, cachedStamp: String, r: JSONObject, stamp: String)`; `cardState(dir)` reads the entry once, returns `cached.value` when fresh, else publishes a new entry; `clearCardCache()`.
- **`app/build.gradle.kts`.** versionCode 114 → 115, versionName 1.49.28 → 1.49.29.
- **Tests.** `PrototypeTextTest` 80 → 81 (+1: `cardStateRebuildsWhenTheSavedResultFileChanges` — ready result + 3-entry history → ready, total 3, rows 3; external rewrite of `prototype.json` to stopped → state stopped, badge STOPPED, the same history and redraw key; the next call returns the same card instance); `PrototypeStoreTest` 11 → 12 (+1: `resultCacheRereadsAnExternallyChangedResultFile` — stopped → ready+trainedTokens → persist → external error → delete → new file; `fileStamp` values; a cache hit returns the same object). Teardown clears the static caches: `PrototypeStore.clearCache()` in `PrototypeStoreTest.removeDirs()`; `PrototypeReport.clearCardCache()` and `PrototypeStore.clearCache()` in `PrototypeTextTest.restoreDefaults()`. 275 JVM tests in 34 classes (+2).
- **Harness note.** The emulator runner now starts each Settings / Dashboard attempt with `cmd statusbar collapse`. In this run the first Settings attempt still found the notification shade open (`tab=False`, so no tab was tapped), the dialog loop then closed a `system ui isn't responding` dialog with `Close app`, and attempts 2–6 read Settings' Safety Center page (`Settings$SafetyCenterActivity` per a host `dumpsys window` check; the log does not record what opened it); a host-side `am start -n com.iqmax.ima/.MainActivity` brought the app to the front and the Settings tab opened on attempt 7. Next harness change: start each Settings / Dashboard attempt with `am start`.
- **Checks.** Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed; no Rust file changed; `libima_core.so` unchanged (782,712 / 879,656 B). Build 561: BUILD SUCCESSFUL in 2m 6s, 275 tests in 34 classes, 0 warnings; APK 12,651,533 B `3692f8c2…`, versionCode 115, 891 entries; 115 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.28 (versionCode 114) and its data (latest valid checkpoint proto_1228_030757, 3,495 tokens trained; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens recorded in the v1.49.28 run, unchanged); boot 76 s; at cold start the script's launch dialog loop tapped `Close app` once on a dialog (the log does not record the process name); the notification shade was open on the first Settings attempt (`tab=False`; the runner read `Display brightness`, `Wi-Fi`, …; the update notification text itself was not read this time and the script tapped no tab), then the runner's dialog loop closed a `system ui isn't responding` dialog with `Close app`, and attempts 2–6 read Settings' Safety Center page (`Device may be at risk` / `See alerts` / `Device unlock` / `Set a screen lock`; the log does not record what opened it — a host `dumpsys window` check named `com.android.settings/.Settings$SafetyCenterActivity`); the runner was then given `adb shell am start -n com.iqmax.ima/.MainActivity` (`Activity not started, its current task has been brought to the front`) from the host, and the app's Settings tab opened on attempt 7; the v1.49.28 Settings tab then read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.29 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:37:35` (the first read after this already showed the ready text, so the `Downloading` state was not observed), Check now at 03:43:07 read the cached `Update v1.49.29 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=115 minSdk=29 targetSdk=36`, `versionName=1.49.29`; the v1.49.29 launch check at 03:43:30 and Check now at 03:44:42 read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.29 (latest release: v1.49.29).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private `prototype.json`; the Dashboard before the run showed Latest valid `proto_1228_030757` (3,495 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 15 runs` with rows #1 `12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` to #6 `12-27 23:43 · Quick 32 chunks · from proto_1227_233203 (512 tokens before)`; one continue Quick run then reached READY in 175 s (start text named `load proto_1228_030757 (3,495 tokens trained)`), the result card showed checkpoint `proto_1228_034721` (3,992 tokens trained), `unseen: NLL 8.608 (12.42 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 4,007: NLL 8.852 before training → 8.619 after (0.233 lower)` and `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA −0.062 · top-1 accuracy −1.6% · unseen NLL −0.219 · probe gain +0.314 · speed −0.15 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 16 runs` with rows #1 `12-28 03:50 · Quick 32 chunks · from proto_1228_030757 (3,495 tokens before)`, #2 `12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` to #6 `12-28 00:45`; the report dialog showed 6,801 characters in 112 lines, `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.44 tok/s · 4555 ms/chunk · starts at token 3,495 · loss masked to 11,262 of 256,000 ids`, `RUN HISTORY (newest first, 16 runs)` and 16 rows (#16 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825); the crash buffer was empty at the end of the run; the AVD now holds v1.49.29 (versionCode 115) with 16 history entries and latest valid checkpoint proto_1228_034721; emulator killed, qemu 0.
- **Updater:** the v1.49.28 app on the AVD (versionCode 114) found v1.49.29 at its launch check (`Last check: 2026-12-28 03:37:35`) and downloaded it; the Settings tab read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.29 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:37:35` (the first Settings read already showed the ready text, so the `Downloading` state was not observed); Check now at 03:43:07 served the cached file: `Update v1.49.29 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download; after `adb install -r` of the v1.49.29 APK (versionCode 115, versionName 1.49.29), the v1.49.29 launch check at 03:43:30 and Check now at 03:44:42 showed `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.29 (latest release: v1.49.29).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged. Rollback = revert the commit; v1.49.28 then keys the card cache on the saved result object and the history stamp only and the result cache on the directory only: for normal in-app runs the screen texts are the same; an external rewrite of `prototype.json` waits for a process restart.

## v1.49.28 — 2026-12-28

**An external change of the Dashboard run-history file now reaches the card — the gap the v1.49.27 audit named. `cardState()` cached its `CardState` on the saved result object only (`cardCacheFor === r`), and `PrototypeStore.load` caches the result per directory, so a history trim that kept the same six shown rows left the old heading and stored count on screen. `PrototypeStore.historyStamp(ctx)` (`none`, or `lastModified:length` of `prototype_history.json`) now keys the card cache together with the result object (`cardFresh`), so the next tick (1.5 s) rebuilds the card: the same rows, the new `historyTotal`, the new heading (`RUN HISTORY — newest 6 of 7 runs`) and the new redraw key (`historyViewKey`). `PrototypeTextTest` 78 → 80, `PrototypeStoreTest` 10 → 11; 273 JVM tests in 34 classes. `ima_core` stays 0.23.0; `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.27 (Rust 85 tests, re-run).**

- **`PrototypeStore.kt` (138 lines, was 125).** `historyStamp(ctx: Context)` and the synchronized `historyStamp(dir: File)` (v1.49.28): `none` when `prototype_history.json` does not exist, else `lastModified:length`. Class KDoc names the stamp.
- **`PrototypeReport.kt` (517 lines, was 500).** `import java.io.File`; `cardCacheStamp: String`; pure `cardFresh(cachedFor: Any?, cachedStamp: String, r: Any, stamp: String)` = the same saved result object and the same stamp; `cardState(ctx, live)` delegates to the internal `cardState(dir: File, live)`; the stamp is read before `loadHistory` and stored with the card, so a change between the two reads causes one extra rebuild, never a stale card.
- **`app/build.gradle.kts`.** versionCode 113 → 114, versionName 1.49.27 → 1.49.28.
- **Tests.** `PrototypeTextTest` 78 → 80 (+2: `cardFreshNeedsTheSameResultAndTheSameHistoryStamp`, `cardStateRebuildsWhenOnlyTheHistoryFileChanges` — a real temp directory and the real core through JNI: 13 stored runs → total 13 and heading `RUN HISTORY — newest 6 of 13 runs`; a second call returns the same cached card; an external trim to 7 entries → the same 6 rows, total 7, heading `RUN HISTORY — newest 6 of 7 runs`, different `historyViewKey`; the file removed → the history is seeded from the saved result, 1 run, `RUN HISTORY — newest first (1 run)`); new imports `assertSame`, `java.io.File`, `java.nio.file.Files`. `PrototypeStoreTest` 10 → 11 (+1: `historyStampFollowsTheHistoryFile` — `none` when absent, `lastModified:length` with the file length, a different stamp after a rewrite, `none` after delete); new import `assertNotEquals`. 273 JVM tests in 34 classes (+3).
- **Checks.** Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed; no Rust file changed; `libima_core.so` unchanged (782,712 / 879,656 B). Build 560: BUILD SUCCESSFUL in 3m 11s, first run, 273 tests in 34 classes, 0 warnings; APK 12,650,225 B `3854f50d…`, versionCode 114, 891 entries; 114 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.27 (versionCode 113) and its data (latest valid checkpoint proto_1228_022253, 2,998 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 76 s; at cold start the script's launch dialog loop tapped `Close app` once on a dialog (the log does not record the process name) and the v1.49.27 app's update notification (`IMA Trainer update v1.49.28` / `Verified. Tap to open Settings`) was in the open notification shade, so the Settings-tab loop read the shade on attempts 1–4 and the Settings tab opened on attempt 5 (the shade was collapsed and the activity started again with `adb` outside the logged script — the script has no shade close; a harness fix is queued); the v1.49.27 Settings tab then read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:01:45` (the first read after this already showed the ready text, so the `Downloading` state was not observed), Check now at 03:03:46 read the cached `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=114 minSdk=29 targetSdk=36`, `versionName=1.49.28`; the v1.49.28 launch check at 03:04:10 and Check now at 03:05:23 read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.28 (latest release: v1.49.28).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private history file; the AVD data stream stayed input.txt_72666.tokens (480,812 tokens) and the vocabulary 11,262 tokens; the Dashboard before the run (14 stored runs) read heading `RUN HISTORY — newest 6 of 14 runs` with rows #1–#6 from `#1  12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)` to `#6  12-27 23:34 · Quick 32 chunks · fresh weights`, Start mode `continue from a checkpoint`, latest valid proto_1228_022253 (2,998 tokens); one Quick run (continue from proto_1228_022253) reached READY at t=171 s: 32 chunks · 497 tokens, 3.59 tok/s, 4367 ms/chunk, starts at token 2,998, checkpoint proto_1228_030757 (3,495 tokens; 64.1 MB; weights 32,000,000 B + manifest ok), unseen NLL 8.828 (12.74 bits/token) on 128 tokens, probe `same 128 tokens at token 3,510: NLL 8.875 before training → 8.956 after (0.081 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss −0.194 · loss EMA −0.139 · top-1 accuracy −0.8% · unseen NLL −0.045 · probe gain +0.031 · speed −0.37 tok/s`; after the run (15 stored runs) the heading read `RUN HISTORY — newest 6 of 15 runs`, #1 `#1  12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` / `497 tokens · EMA 15.642 · next 8.918 · top-1 4.0% · eval 8.828` / `3.59 tok/s · proto_1228_030757 · loss masked to 11,262 ids · probe 8.875→8.956`, rows #3–#6 as read by the scroll dump (#2 was missed by the dump; the report lists it); the report (opened with `Report (view, copy, share)` after 5 swipes) was 6,495 chars / 109 lines, `RUN HISTORY (newest first, 15 runs)`, and listed all 15 rows (#15 `12-27 17:10 · Quick 32 chunks · fresh weights`, `proto_1227_170825`, still stored); the crash buffer held 113 lines, 0 from `com.iqmax.ima` (the two `FATAL EXCEPTION` lines are the uiautomator dump tool's own `UiAutomationService … already registered!`, 12 uiautomator lines); the emulator was then killed.
- **Updater:** the v1.49.27 app on the AVD (versionCode 113) found v1.49.28 at its launch check (`Last check: 2026-12-28 03:01:45`) and posted the notification `IMA Trainer update v1.49.28` / `Verified. Tap to open Settings`; the Settings tab read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:01:45` (the first Settings read already showed the ready text, so the `Downloading` state was not observed); Check now at 03:03:46 served the cached file: `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download; after `adb install -r` of the v1.49.28 APK (versionCode 114, versionName 1.49.28), the v1.49.28 launch check at 03:04:10 and Check now at 03:05:23 showed `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.28 (latest release: v1.49.28).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged. Rollback = revert the commit; v1.49.27 then keys the card cache on the saved result object only, so an external history change waits for a new saved result or a process restart; for normal in-app runs the screen texts are the same.

## v1.49.27 — 2026-12-28

**The stored run count has one owner and the Dashboard's history redraw key now covers the heading (the two code notes left by the v1.49.26 audit; no reachable behavior change — see the note below). `PrototypeReport.CardState` drops the preformatted `historyHeading` string for `historyTotal: Int` (the stored count behind `history`); `cardState()` reads `PrototypeStore.loadHistory(ctx)` once (it was read twice per cache miss), formats the newest 6 rows with `formatHistory(history, HISTORY_SHOWN)` and stores `history?.length() ?: 0`. New pure `historyViewKey(heading, rows)` = `heading|row|row…` is the redraw key of the history block: `DashboardScreen.refreshAuto` builds `hh = historyHeading(cs.history.size, cs.historyTotal)` and `hSig = historyViewKey(hh, cs.history)`. In v1.49.26 `hSig` covered only the rows; the heading is now part of the key, and `historyViewKeyIncludesTheHeading` covers the key helper. Note: `cardState()` caches its `CardState` on the saved result object (`cardCacheFor === r`) and `PrototypeStore.load` caches the result per directory, so a change of the history file alone (an external trim, 13 → 7 entries with the same six shown rows) is not picked up until `cardState()` rebuilds; adding a history-file stamp to that cache key is queued for the next code pass. The private `historyLines` wrapper is removed (`report()` calls `formatHistory(hist, hn)` directly). `PrototypeTextTest` 77 → 78 (`historyViewKeyIncludesTheHeading`); 270 JVM tests in 34 classes. `ima_core` stays 0.23.0; `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.26 (Rust 85 tests, re-run).**

- **`PrototypeReport.kt` (500 lines, was 494).** `CardState.historyHeading: String = ""` → `historyTotal: Int = 0` (KDoc: the stored run count behind `history`). `cardState()`: `val history = runCatching { PrototypeStore.loadHistory(ctx) }.getOrNull()`; `rows = if (history == null) emptyList() else formatHistory(history, HISTORY_SHOWN)`; `histTotal = history?.length() ?: 0`; every branch passes `rows` / `historyTotal` (ready branch positionally, the other four named). `report()`: `if (hist != null && hist.length() > 0) { val hn = hist.length(); … for (l in formatHistory(hist, hn)) … }`. Private `historyLines(ctx, max, loaded)` removed. New pure `historyViewKey(heading, rows): String = heading + "|" + rows.joinToString("|")`.
- **`DashboardScreen.kt` (625 lines, was 624).** `refreshAuto`: `val hh = PrototypeReport.historyHeading(cs.history.size, cs.historyTotal)`; `val hSig = PrototypeReport.historyViewKey(hh, cs.history)`; the heading label uses `hh` instead of `cs.historyHeading`.
- **Tests.** `PrototypeTextTest` 77 → 78 (+1: `historyViewKeyIncludesTheHeading` — a different heading with the same rows gives a different key, the same heading and rows give the same key, the key text is heading + rows, and an added stored run changes the key when all stored runs are shown); new import `assertNotEquals`. 270 JVM tests in 34 classes (+1).
- **Checks.** Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed; no Rust file changed; `libima_core.so` unchanged (782,712 / 879,656 B). Build 559: BUILD SUCCESSFUL in 3m 7s, first run, 270 tests in 34 classes, 0 warnings; APK 12,649,141 B `d053616b…`, versionCode 113, 891 entries; 113 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.26 (versionCode 112) and its data (latest valid checkpoint proto_1228_014317, 2,501 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 60 s; the script's launch dialog loop tapped `Close app` three times on dialogs at cold start (the log does not record the process name), then the next launch opened the app and the Settings tab opened on attempt 1; the network was up this time, so the v1.49.26 launch check at 2026-12-28 02:16:34 downloaded the v1.49.27 APK (`Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.27 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 02:16:34`; the first Settings read already showed the ready text, so the `Downloading` state was not observed), Check now at 02:18:45 read `Update v1.49.27 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=113 minSdk=29 targetSdk=36`, `versionName=1.49.27`; the v1.49.27 launch check at 02:18:58 read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.27 (latest release: v1.49.27).` / `Last check: 2026-12-28 02:18:58` and Check now at 02:20:16 the same text with `Last check: 2026-12-28 02:20:16`; Hardware card: `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so the run continued from proto_1228_014317: 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 2,501, READY at 159 s, 3.96 tok/s, 3967 ms/chunk, checkpoint `proto_1228_022253` (2,998 tokens trained), unseen NLL 8.873 on the 128 tokens after the trained part (token 2,998), card and report probe line `probe: same 128 tokens at token 3,013: NLL 8.880 before training → 8.993 after (0.112 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss +0.033 · loss EMA +0.462 · top-1 accuracy +2.8% · unseen NLL −0.086 · probe gain +0.156 · speed +0.18 tok/s`; Dashboard history before the run (13 stored runs): heading `RUN HISTORY — newest 6 of 13 runs`, rows #1–#6 from `#1  12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)` to `#6  12-27 22:50 · Quick 32 chunks · fresh weights`; after the run (14 stored runs): heading `RUN HISTORY — newest 6 of 14 runs`, #1 `#1  12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)` / `497 tokens · EMA 15.781 · next 9.111 · top-1 4.8% · eval 8.873` / `3.96 tok/s · proto_1228_022253 · loss masked to 11,262 ids · probe 8.880→8.993`, #2–#6 as before (probe notes on #2–#4, none on #5–#6); the report (opened with `Report (view, copy, share)` after 6 swipes) was 6,302 chars / 106 lines, `RUN HISTORY (newest first, 14 runs)`, and listed all 14 rows (#14 `proto_1227_170825`, 12-27 17:10, still stored); the crash buffer held 0 lines.
- **Updater:** the v1.49.26 app on the AVD (versionCode 112) found v1.49.27 at its launch check (`Last check: 2026-12-28 02:16:34`) and downloaded the APK in that check: the Settings tab read `Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.27 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 02:16:34` (the `Downloading` state was not observed — the first Settings read already showed the ready text); Check now at 02:18:45 served the cached file: `Update v1.49.27 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download; after `adb install -r` of the v1.49.27 APK (versionCode 113, versionName 1.49.27), the v1.49.27 launch check at 02:18:58 and Check now at 02:20:16 showed `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.27 (latest release: v1.49.27).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the history entry format (17 fields), the history file cap (32), the engine interface and the JNI exports are unchanged. Rollback = revert the commit; v1.49.26 then stores the heading in `CardState.historyHeading` and leaves it out of the block's redraw key (a heading-only change waits for another redraw event); on screen the texts are the same.

## v1.49.26 — 2026-12-28

**The run history file now keeps the newest 32 runs instead of 12, and the Dashboard history heading names how many runs are stored (Rust core `ima_core` 0.22.0 → 0.23.0, `MAX` 12 → 32 in `appcore/src/protohistory.rs`, both `libima_core.so` files rebuilt, 104 JNI exports unchanged, entry format still 17 fields). The heading reads `RUN HISTORY — newest 6 of 13 runs` when more than the 6 shown rows are stored, and keeps the old `RUN HISTORY — newest first (N runs)` when every stored run is shown (new pure `PrototypeReport.historyHeading(shown, total)`, `CardState.historyHeading` filled in `cardState()`). Audit follow-ups from v1.49.25: `PrototypeFormat.probeGain` returns `Double?` (null instead of NaN when the record is not a valid probe), the `probeError` check lives in one helper (`probeNotMeasured`) used by the probe line and the validity rule, and the validity rule is stated once on `probe(r)`. Tests: `PrototypeTextTest` 76 → 77 (`historyHeadingNamesTheShownAndStoredRuns`); `CoreHistoryTest` and `PrototypeStoreTest` append tests now use 33 old entries → 32 kept (new entry + 31 old); 269 JVM tests in 34 classes; Rust 85 tests (renamed `append_keeps_thirty_two_newest_first`). No engine or tokenizer change: `libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.25.**

- **Rust core `appcore/src/protohistory.rs` (305 lines, was 303), `ima_core` 0.23.0.** `pub const MAX: usize = 32` (was 12; 12 from v1.49.8 to v1.49.25). `append_json` still puts the new entry first and copies the first `MAX - 1` (31) old entries unchanged, so the file keeps the newest 32 runs. Test `append_keeps_twelve_newest_first` → `append_keeps_thirty_two_newest_first`: 33 old entries → 32 kept (new entry + times 1..=31, `out[31]` `trainedTokens` 310). `Cargo.toml`, `Cargo.lock` and the `lib.rs` version test move to 0.23.0; `libima_core.so` rebuilt for both ABIs (same sizes, new hashes); `bridge.rs` / `lib.rs` docs say "at most 32". Rust tests 85 (same count).
- **`PrototypeReport.kt` (494 lines, was 478).** New pure `historyHeading(shown, total)`: `RUN HISTORY — newest 6 of 13 runs` when `total > shown`, `RUN HISTORY — newest first (N run/runs)` when all stored runs are shown, `""` when `total <= 0`. `CardState` gains `historyHeading: String = ""`; `cardState()` reads the stored count with `PrototypeStore.loadHistory(ctx)` (falls back to the shown count) when the history is not empty and passes the heading to every `CardState` branch. `previousLine` tests `probeGain(r)` / `probeGain(p)` against null instead of `isFinite()`.
- **`DashboardScreen.kt` (624 lines).** The history block label uses `cs.historyHeading` instead of building `RUN HISTORY — newest first (N runs)` inline.
- **`PrototypeFormat.kt` (504 lines, was 502).** `probeGain(r)` returns `Double?` (`probe(r)?.gain`; null when the record is not a valid probe). New private `probeNotMeasured(r)`: the `probe: not measured: <why>` text when the record has `probeError` (empty → `no probe result`), else null; `probeLine` prints it and `probe(r)` returns null when it is set, so `r.has("probeError")` appears once. The validity rule is stated once on `probe(r)`; `probeLine`, `probeHistoryNote`, `probeGain` point to it. Behavior unchanged.
- **`PrototypeStore.kt` (125 lines), `CoreNative.kt` (687 lines).** KDoc: history keeps at most 32 runs, `appendHistory` takes up to 31 old entries.
- **Tests.** `PrototypeTextTest` 76 → 77 (+1: `historyHeadingNamesTheShownAndStoredRuns`; `probeGain` asserts use `!!` and `assertNull`); `CoreHistoryTest` (8 tests): append test 33 old → 32 kept, entry 31 `trainedTokens` 310; `PrototypeStoreTest` (10 tests): `appendHistoryKeepsThirtyTwoNewestFirst` — 33 old → 32 on disk (times `99, 1..31`). 269 JVM tests in 34 classes (+1).
- **Checks.** Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed. Build 558: BUILD SUCCESSFUL in 10m38s, 269 tests in 34 classes, 0 warnings; APK 12,649,373 B `f92c075a…`, versionCode 112, 891 entries; 112 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.25 (versionCode 111) and its data (latest valid checkpoint proto_1228_004824, 2,004 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 68 s; the script's launch dialog loop tapped `Close app` on an ANR dialog once at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1; the emulator network was not yet up after the cold boot, so the v1.49.25 launch check read `Update check failed: Unable to resolve host "api.github.com": No address associated with hostname` (no `Last check` line) and the Settings tab showed the same text; Check now at 2026-12-28 01:39:17 then downloaded the v1.49.26 APK in that check (`Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.26 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 01:39:17`; the `Downloading` state was seen); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=112 minSdk=29 targetSdk=36`, `versionName=1.49.26`; the v1.49.26 launch check at 01:39:42 read `Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.26 (latest release: v1.49.26).` / `Last check: 2026-12-28 01:39:42` and Check now at 01:40:59 the same text with `Last check: 2026-12-28 01:40:59`; Hardware card: `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so the run continued from proto_1228_004824: 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 2,004, READY at 170 s, 3.78 tok/s, 4159 ms/chunk, checkpoint `proto_1228_014317` (2,501 tokens trained), unseen NLL 8.959 on the 128 tokens after the trained part (token 2,501), card and report probe line `probe: same 128 tokens at token 2,516: NLL 8.804 before training → 9.073 after (0.269 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss +0.091 · loss EMA −0.494 · top-1 accuracy −2.0% · unseen NLL −0.118 · probe gain −0.439 · speed +0.30 tok/s`; Dashboard history (12 stored runs before the run, 13 after): #1 `#1  12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)` / `497 tokens · EMA 15.319 · next 9.078 · top-1 2.0% · eval 8.959` / `3.78 tok/s · proto_1228_014317 · loss masked to 11,262 ids · probe 8.804→9.073`, #2 and #3 with their probe notes (`probe 9.266→9.096`, `probe 9.071→9.125`), #4–#6 without a probe note; the Dashboard history heading read `RUN HISTORY — newest 6 of 13 runs` (13 stored runs, 6 shown rows; read in a follow-up pass on the live app after the script, the app was left on the Dashboard with the 13-run history); the report (opened with `Report (view, copy, share)` after 6 swipes) was 6,386 chars / 103 lines, `RUN HISTORY (newest first, 13 runs)`, and listed all 13 rows: #12 `proto_1227_180004` (12-27 18:02) and #13 `proto_1227_170825` (12-27 17:10) were both still stored (the v1.49.25 core's 12-entry cap would have dropped #13 on this append), #4–#13 without a probe note; the crash buffer held 0 lines.
- **Updater:** the v1.49.25 app on the AVD (versionCode 111) read `Update check failed: Unable to resolve host "api.github.com": No address associated with hostname` at its cold-start launch check and in the Settings tab (the emulator network was not yet up after boot; no `Last check` line); Check now at 01:39:17 then downloaded the APK in that check: `Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.26 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 01:39:17` (the `Downloading` state was seen); after `adb install -r` of the v1.49.26 APK (versionCode 112, versionName 1.49.26), the v1.49.26 launch check at 01:39:42 and Check now at 01:40:59 showed `Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.26 (latest release: v1.49.26).` (with `Last check: 2026-12-28 01:39:42` and `01:40:59`); the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the engine interface, the JNI exports and the 17-field history entry are unchanged. The history file keeps up to 32 entries (v1.49.25's core reads them unchanged). Rollback = revert the commit; v1.49.25's core then trims the file back to 12 entries on the next append and the Dashboard heading returns to `newest first (N runs)`.

## v1.49.25 — 2026-12-28

**The held-out probe now shows in the run history and in the comparison line: history rows of a run that measured a probe add ` · probe 10.039→9.015` after the loss-range note (before ` · same numbers as #N` when the row has one) — before → after NLL on the same tokens — and the `vs previous …` line adds `probe gain ±0.000` (this run's gain, before − after, minus the previous run's). On the device: a continued run scored its probe window at token 1,522 as 9.071 → 9.125 (0.054 higher, gain −0.054) and its vs-previous line read `probe gain −0.145` against the v1.49.24 Train more run (gain 0.091); the next Train more pass scored 9.266 → 9.096 (0.170 lower) and read `probe gain +0.224` (+0.170 − (−0.054)). History rows saved before v1.49.25 keep their old text (no probe note). History entries now keep the four probe fields (17 fields in `protohistory.rs`, `ima_core` 0.21.1 → 0.22.0, both `libima_core.so` rebuilt, 104 JNI exports unchanged). Hardening: one named validity rule for every probe output (`Probe` / `probe(r)`), named `probeWindowStart` and `probeReuseWindow` helpers, one `scoreWindow` helper for the three window evaluations, and a rejected `Engine.setConfig` now records `probe: not measured: the engine did not accept the run config`. Four new tests in `PrototypeTextTest` (72 → 76; 268 JVM tests in 34 classes). No engine or tokenizer change (`libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.24).**

- **Rust core `appcore/src/protohistory.rs` (303 lines, was 275), `ima_core` 0.22.0.** `entry_json` keeps four held-out probe fields: `probeStartToken` (`optLong(..., -1)`), `probeTokens` (`optInt(..., 0)`), `probeBeforeNll` and `probeAfterNll` (`optDouble(..., -1.0)`; a non-finite double refuses the entry, like the other doubles). The entry has 17 fields; results saved before v1.49.24 read with the defaults. `Cargo.toml`, `Cargo.lock` and the `lib.rs` version test move to 0.22.0; `libima_core.so` rebuilt (arm64-v8a 782,712 B, was 780,224; x86_64 879,656 B, was 878,408; 104 JNI exports each, unchanged). Rust tests: 85 passed, 0 failed (unchanged count: 85 on Windows, 86 on Unix hosts; the probe cases were added inside three existing `protohistory.rs` tests).
- **`PrototypeFormat.kt` (502 lines, was 441).** New `Probe(start, tokens, before, after)` with `gain = before − after` and `probe(r)`, the one validity rule every probe output uses: both NLLs ≥ 0, `probeStartToken` ≥ 0, `probeTokens` > 0, no `probeError`. `probeLine` builds on it; new `probeHistoryNote(r)` → ` · probe <before>→<after>`; new `probeGain(r)` (NaN when invalid); new `probeWindowStart(streamOffset, chunks, chunkTokens)` (`streamOffset + chunks × chunkTokens`) and `probeReuseWindow(ev, probeStart)` (`ok`, `tokens` > 0 and `startToken == probeStart`).
- **`PrototypeReport.kt` (478 lines, was 461).** `formatHistory` appends the probe note after the loss-range note and before the repeat marker; `previousLine` adds `probe gain ±0.000` (U+2212 minus) inside the same-loss-range branch after the unseen NLL delta, only when both runs have a valid probe; `sameResult` still ignores the probe fields (documented).
- **`Auto.kt` (908 lines, was 876).** Probe start from `probeWindowStart`; the `Engine.setConfig` result is checked (a rejected config records `probeError = "the engine did not accept the run config"`); the before, unseen and after evaluations call one new `scoreWindow(tk, start, emptyText)` helper; `probeReuseWindow` decides the reuse of the unseen evaluation; `prevSummary` copies the four probe fields from the older result; KDoc updated.
- **`CoreNative.kt`, `PrototypeStore.kt`.** KDoc: history entry 17 fields, including the probe.
- **Tests.** `PrototypeTextTest` 72 → 76 (+4: `probeWindowStartAndReuseRule`, `probeRuleNeedsAllFourValuesForEveryOutput`, `historyRowsShowTheProbeBeforeAndAfter`, `previousLineShowsTheProbeGainDelta`); `CoreHistoryTest` (8 tests): probe fields in the field-type lists, a 17-field entry, the defaults, coercion and non-finite refusal. 268 JVM tests in 34 classes (+4).
- **Checks.** Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed. Build 557: runs 1 and 2 failed the one new test `previousLineShowsTheProbeGainDelta` (the test's `previous` object lacked `budgetChunks`, then `vocabLossMask`); after the test-data fix run 3: BUILD SUCCESSFUL in 57s (incremental), 268 tests in 34 classes, 0 warnings; APK 12,648,425 B `3ec47cc6…`, versionCode 111, 891 entries; 111 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.24 (versionCode 110) and its data (latest valid checkpoint proto_1227_234107, 1,010 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 64 s, then the script's launch dialog loop tapped `Close app` on an ANR dialog once at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1; update flow from v1.49.24: the v1.49.24 launch check at 2026-12-28 00:37:29 downloaded the v1.49.25 APK (`Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`; the `Downloading` state was not observed — the first Settings read already showed the ready text), Check now at 00:39:15 read `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=111 minSdk=29 targetSdk=36`, `versionName=1.49.25`; the v1.49.25 launch check at 00:39:40 read `Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.25 (latest release: v1.49.25).` and Check now at 00:41:04 the same text; Hardware card: `Computed by the Rust core: ima_core 0.22.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so both runs of this round continued from the latest valid checkpoint and no fresh-weights run was made; first run (continue from proto_1227_234107): 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 1,010, READY at 158 s, 3.90 tok/s, 4053 ms/chunk, checkpoint `proto_1228_004232` (1,507 tokens trained), unseen NLL 8.965 on the 128 tokens after the trained part (token 1,507), card and report probe line `probe: same 128 tokens at token 1,522: NLL 9.071 before training → 9.125 after (0.054 higher)` (the probe went up; the probe window at token 1,522 differed from the unseen window at token 1,507 because the pass trained 497 of the 512 planned tokens), `vs previous Quick run (32 chunks): next-token loss +0.002 · loss EMA +0.629 · top-1 accuracy +1.4% · unseen NLL −0.307 · probe gain −0.145 · speed −0.04 tok/s` (−0.054 − 0.091 = −0.145, against the v1.49.24 Train more run's gain 0.091), history `#1  12-28 00:45 · Quick 32 chunks · from proto_1227_234107 (1,010 tokens before) / 497 tokens · EMA 15.832 · next 9.067 · top-1 3.2% · eval 8.965 / 3.90 tok/s · proto_1228_004232 · loss masked to 11,262 ids · probe 9.071→9.125` (no repeat marker), `#2` = the v1.49.24 Train more entry (`proto_1227_234107`, saved before v1.49.25) ends with `loss masked to 11,262 ids` and no probe note; the report (6,106 characters, 100 lines, `RUN HISTORY (newest first, 12 runs)`) shows the `probe:` line after `unseen:` and before the `vs previous` line, the `vs previous` line carries `probe gain −0.145`, its `#1` row ends with ` · probe 9.071→9.125` and its `#2` row has no probe note; Train more (continue from proto_1228_004232): READY at 176 s, 32 chunks · 497 tokens of max 512 (EOS-short), starts at token 1,507, 3.48 tok/s, 4509 ms/chunk, checkpoint `proto_1228_004824` (2,004 tokens trained); unseen NLL 9.077 at token 2,004; probe line on the card and in the report `probe: same 128 tokens at token 2,019: NLL 9.266 before training → 9.096 after (0.170 lower)`; `vs previous Quick run (32 chunks): next-token loss −0.080 · loss EMA −0.019 · top-1 accuracy +0.8% · unseen NLL +0.112 · probe gain +0.224 · speed −0.42 tok/s` (+0.170 − (−0.054) = +0.224); history `#1` ends `loss masked to 11,262 ids · probe 9.266→9.096`, `#2` ends `loss masked to 11,262 ids · probe 9.071→9.125`, `#3` (the v1.49.24 Train more run, proto_1227_234107) and `#4` (the v1.49.24 fresh Quick run, proto_1227_233203) have no probe note; the report shows the same lines and rows; crash buffer 0 lines; emulator killed (`qemu` 0).
- **Updater:** the v1.49.24 app on the AVD (versionCode 110) found v1.49.25 at its launch check (`Last check: 2026-12-28 00:37:29`) and downloaded the APK in that check: the Settings tab read `Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (the `Downloading` state itself was not observed); Check now at 00:39:15 served the cached file: `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download; after `adb install -r` of the v1.49.25 APK (versionCode 111, versionName 1.49.25), the v1.49.25 launch check at 00:39:40 and Check now at 00:41:04 showed `Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.25 (latest release: v1.49.25).`; the Hardware card read `Computed by the Rust core: ima_core 0.22.0 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Checkpoints, token streams, settings keys, the engine interface and the JNI exports are unchanged. The history entry gains four fields (17 in total); results and entries saved before v1.49.25 read with the "no probe" defaults, and entries written by v1.49.25 are read by v1.49.24's core with its 13 fields unchanged. Rollback = revert the commit; history rows and the comparison line then lose the probe note and probe gain.

## v1.49.24 — 2026-12-27

**Held-out probe: each automatic prototype run now scores the same 128 tokens twice — once on the starting weights before training and once on the trained session at the end — and prints the result as `probe: same 128 tokens at token 512: NLL 10.039 before training → 9.015 after (1.024 lower)` on the card and in the report. The probe window starts right after the planned trained part (`streamOffset + budget × 16`) and is scored with the training vocabulary mask; it is a forward pass only (no weight, optimizer or checkpoint change). It answers the measurement gap the docs recorded since v1.21.0: the unseen NLL of a continued run sits on a window that moves with every pass, so `vs previous` is not like-for-like; the probe measures before and after on identical tokens. When training ends exactly at the planned token count the after score is the unseen evaluation itself (no second forward pass); when a chunk ended early at EOS the probe window is scored once more. A probe that cannot run records `probe: not measured: <why>`. Four new tests in `PrototypeTextTest` (68 → 72; 264 JVM tests in 34 classes). No engine, tokenizer or core change (all six library files in the APK are byte-identical to v1.49.23).**

- **`PrototypeFormat.kt` (441 lines, was 411).** New `probeLine(r)` (internal, pure JSON-to-text): the probe line with `lower`, `higher` or `no change` (difference below 0.0005), three decimals with `Locale.US` and comma-grouped token count and start position; `probe: not measured: <why>` when `probeError` is present; empty for results saved before v1.49.24 and for missing, negative or non-numeric values.
- **`Auto.kt` (876 lines, was 829).** New `autoConfig(vocabMaskHi, flipScale)` owns the engine config `train()` built inline. In `run()` the probe window starts at `streamOffset + budget × 16`: the session config is set, the evaluator scores that window on the starting weights before any training step (new step `probe`, shown as `step: probe` in the running card), and after training the same window is scored again on the trained session. The unseen evaluation is reused when both score the same window. Result fields: `probeStartToken`, `probeTokens`, `probeBeforeNll`, `probeAfterNll`, or `probeError`.
- **`PrototypeReport.kt` (461 lines, was 458).** `readyDetail()` appends the probe line after the unseen line when `probeLine()` is not empty (card and report RESULT section).
- **`DashboardScreen.kt` (624 lines, was 623).** The Automatic prototype card description names the probe line.
- **Tests.** `PrototypeTextTest` 68 → 72 (+4: lower/higher/no change and grouping, missing/negative/non-numeric values, the not-measured text, the probe line after the unseen line in `readyDetail`). 264 JVM tests in 34 classes (+4).
- **Checks.** Rust: no Rust file changed since v1.49.19 (not re-run; `appcore/` stays at 85 host tests, `ima_core` 0.21.1); build 556: BUILD SUCCESSFUL in 2m 42s, 264 tests in 34 classes, 0 warnings (first run passed); all six library files in the APK byte-identical to v1.49.23; APK 12,643,945 B `35ba48e4…`, versionCode 110, 891 entries; 110 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the AVD held v1.49.23 (versionCode 109) and its data (latest valid checkpoint proto_1227_224816, data stream input.txt_72666.tokens 480,812 tokens, vocabulary 11,262 tokens); boot 64 s, then the script's launch dialog loop tapped `Close app` on an ANR dialog twice at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1 (the system Settings safety screen of v1.49.23 did not appear); update flow from v1.49.23: the v1.49.23 launch check at 23:26:45 downloaded the v1.49.24 APK (`Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.24 downloaded (12.1 MB, SHA-256 verified). Tap Install update.`; a relaunch 2.5 s later read the same ready text, no `Downloading` state seen), Check now at 23:29:18 read `Update v1.49.24 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=110 minSdk=29 targetSdk=36`, `versionName=1.49.24`; the v1.49.24 launch check at 23:29:31 read `Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.24 (latest release: v1.49.24).` and Check now at 23:30:47 the same text; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; fresh Quick run (17th history entry): 32 chunks · 512 tokens, READY at 174 s, 3.38 tok/s, 4760 ms/chunk, checkpoint `proto_1227_233203`, unseen NLL 9.015, checks data / vocabulary / training / checkpoint / unseen all ✓; card lines after the unseen line: `probe: same 128 tokens at token 512: NLL 10.039 before training → 9.015 after (1.024 lower)` (the after score is the unseen evaluation itself — same window); history `#1  12-27 23:34 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.38 tok/s · proto_1227_233203 · loss masked to 11,262 ids · same numbers as #2`; report (5,939 characters, `RUN HISTORY (newest first, 12 runs)`): `probe:` line directly after the `unseen:` line and before `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% …`; Train more (continue from proto_1227_233203): READY at 152 s, 32 chunks · 498 tokens of max 512 (a chunk ended early at EOS), starts at token 512, 3.93 tok/s, 3987 ms/chunk, checkpoint `proto_1227_234107` (1,010 tokens trained); unseen NLL 9.272 on 128 tokens after the trained part (token 1,010); probe line on the card and in the report: `probe: same 128 tokens at token 1,024: NLL 9.282 before training → 9.191 after (0.091 lower)` — the probe window (token 1,024) differed from the unseen window (token 1,010), so this pass took the second forward pass; report `vs previous Quick run (32 chunks): next-token loss −0.098 · loss EMA −0.110 · top-1 accuracy −0.1% …`; history `#1` is the continued run (498 tokens, EMA 15.204, next 9.064, top-1 1.8%, eval 9.272, 3.93 tok/s, proto_1227_234107, no repeat marker) and `#2` the fresh run (proto_1227_233203, no marker now); the emulator run script stopped on a reporting-helper script bug (`TypeError` in `emu1524.py`, `EMU1524_EXIT=1`) after the fresh Quick result card was on screen, so the probe lines on the card and in the report and the Train more pass were read by a follow-up script (`probe1524.py`, `PROBE1524_DONE`) on the same live emulator; crash buffer 0 lines; emulator killed (`qemu` 0).
- **Updater:** the v1.49.23 app on the AVD (versionCode 109) found v1.49.24 at its launch check (`Last check: 2026-12-27 23:26:45`) and downloaded the APK in that check: the Settings tab read `Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.24 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (the `Downloading` state itself was not observed; a relaunch 2.5 s later read the same ready text); Check now at 23:29:18 served the cached file: `Update v1.49.24 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download; after `adb install -r` of the v1.49.24 APK (versionCode 110, versionName 1.49.24), the v1.49.24 launch check at 23:29:31 and Check now at 23:30:47 showed `Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.24 (latest release: v1.49.24).`; the Hardware card read `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the history entry fields, the engine interface and the JNI exports are unchanged. Rollback = revert the commit; new results lose the probe fields and the probe line, and a run no longer spends the extra pre-training forward pass.

## v1.49.23 — 2026-12-27

**Delete stream follow-up and a repeat marker in the run history. `deleteStream()` now calls `saveExtras()` after `refreshTokens(next)`, so the tab switch or restart keeps the stream shown after a delete instead of falling back to the newest one; `confirmDeleteStream()` drops the redundant `pick == null` check and moves the dialog to `showDeleteDialog(key, f)`. The newest Dashboard run-history row ends with ` · same numbers as #N` when it repeats the result of an older shown run (`PrototypeReport.repeatOfNewest` / `sameResult`: equal budget, start mode, trained tokens, loss mask and four measured numbers); fresh weights are deterministic and the device history held six identical fresh Quick runs. `TokenStreams` KDoc rewritten with the real numbers; two filler assertions leave `TokenStreamsTest`. Four new tests in `PrototypeTextTest` (64 → 68; 260 JVM tests in 34 classes). No engine, tokenizer or core change (all six library files in the APK are byte-identical to v1.49.22).**

- **`PrototypeReport.kt` (458 lines, was 411).** New `repeatOfNewest(arr)` (0-based index of the first entry after the newest one with the same result, else -1) and `sameResult(a, b)`. Equal fields: `budgetChunks`, `startWeights`, `resumedFrom`, `resumedTokens`, `trainedTokens` (> 0), `vocabLossMask` and the four measured numbers `loss`, `lossNext`, `top1Acc`, `evalNll`, which must exist on both sides; `time`, `tokensPerSec` and `checkpoint` are left out. `formatHistory()` appends ` · same numbers as #N` to the newest row when the matching row is inside the shown range (card 6 rows, report 12).
- **`TrainingScreen.kt` (674 lines, was 665).** `deleteStream()` calls `saveExtras()` after `refreshTokens(next)` (whose `select()` does not save because the adapter swap sets `loadingExtras = true`); the next-stream index is found by key at the `Delete` tap. `confirmDeleteStream()` drops the unreachable second `pick == null` check; the dialog moved to `showDeleteDialog(key, f)`.
- **`TokenStreams.kt` (59 lines, was 58, KDoc only).** The opening sentence now states the facts (ten streams on the device, two 44.0 MB streams from the 25.5 MB raw file `big_cancel.txt`).
- **Tests.** `PrototypeTextTest` 64 → 68 (+4: the repeat marker and the shown-range rule, the budget/start-mode/mask rules, missing measured numbers, missing entries and the first match); `TokenStreamsTest` drops two filler assertions (10 tests). 260 JVM tests in 34 classes (+4).
- **Checks.** Rust: no Rust file changed since v1.49.19 (not re-run; `appcore/` stays at 85 host tests, `ima_core` 0.21.1); build 555: BUILD SUCCESSFUL in 2m 40s, 260 tests in 34 classes, 0 warnings (the first run had 2 `Condition is always 'true'` warnings at `TrainingScreen.kt:315`; the redundant check was removed); all six library files in the APK byte-identical to v1.49.22; APK 12,641,805 B `c12fda2e…`, versionCode 109, 891 entries; 109 consecutive releases from the same key.
- **Emulator (main AVD, API 37):** the v1.49.23 release APK (versionCode 109, 12,641,805 B) was installed with `adb install -r` over the v1.49.22 app (versionCode 108) on its data (latest valid checkpoint proto_1227_220106, 10 token streams incl. `big_cancel.txt_26549.tokens` (44.0 MB · ~11539448 tokens; the second 44.0 MB stream, `big_cancel.txt_2317.tokens`, was deleted in v1.49.22), vocabulary 11,262 tokens); at cold boot the script's launch dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name), then the system Settings safety screen (`com.android.settings/.Settings$SafetyCenterActivity`, `Device may be at risk`) stayed in front for A0 attempts 1–7; the runner closed `com.android.settings` (`adb shell am force-stop com.android.settings`) and brought the app task to the front, and attempt 8 opened the app's Settings tab; the v1.49.22 launch check had already downloaded v1.49.23 (`Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.23 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 22:38:30`; A1's 2.3 s wait saw no `Downloading` state because that ready text was already on screen), Check now at 22:45:31 served the cached APK (same ready text, no new download); the v1.49.23 launch check at 22:45:46 and Check now at 22:47:00 showed `Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.23 (latest release: v1.49.23).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; fresh Quick run (16th history entry): data `input.txt_72666.tokens` (480,812 tokens), vocabulary 11,262 reused, 32 chunks · 512 tokens, READY at 156 s, 3.74 tok/s, 4315 ms/chunk, EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015, 7/7 automatic checks, checkpoint `proto_1227_224816` (64.1 MB); Dashboard history `RUN HISTORY — newest first (6 runs)` with `#1  12-27 22:50 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.74 tok/s · proto_1227_224816 · loss masked to 11,262 ids · same numbers as #2`, while `#2` (22:03, proto_1227_220106, 3.35 tok/s), `#3` (21:11), `#4` and `#5` had no marker; the report (5,847 chars, 99 lines) listed `RUN HISTORY (newest first, 12 runs)` and its only ` · same numbers as` text was on row `#1` (` · same numbers as #2`); Training tab: spinner `input.txt_86849.tokens` (the key saved in v1.49.22), 10 entries, `Delete stream…` enabled; picking `big_cancel.txt_26549.tokens (44.0 MB · ~11539448 tokens)` and tapping `Delete stream…` opened the `Delete token stream` dialog (buttons `CANCEL` / `DELETE`); after `DELETE` the dialog closed, the entry was gone (9 entries), the spinner showed the next older stream `input.txt_86849.tokens` and `Delete stream…` stayed enabled; after Dashboard→Training and Settings→Training the spinner still showed `input.txt_86849.tokens` with 9 entries (the stream shown after the delete, not the newest `input.txt_72666.tokens`); crash buffer 0 lines (`adb logcat -b crash -d`); `EMU1523_EXIT=0`.
- **Updater:** the v1.49.22 app on the AVD (versionCode 108) found v1.49.23 at its launch check (`Last check: 2026-12-27 22:38:30`) and its download was ready when the Settings tab was first read: `Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.23 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (the `Downloading` state itself was not observed); Check now at 22:45:31 served the cached file: same ready text, no new download; after `adb install -r` of the v1.49.23 APK, the v1.49.23 launch check at 22:45:46 and Check now at 22:47:00 showed `Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.23 (latest release: v1.49.23).`; the Hardware card read `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the history entry fields, the engine interface and the JNI exports are unchanged. Rollback = revert the commit; the history rows lose the ` · same numbers as #N` suffix and the spinner falls back to the newest stream after a delete and a tab switch.

## v1.49.22 — 2026-12-27

**Delete stream: the Training tab can now remove an internal token stream. A new `Delete stream…` button in the Token stream card deletes the selected internal stream after a confirmation dialog (name and size) and moves the spinner to the next stream; it is disabled while a tokenization job or a training run can read the stream, and microSD/SAF streams are left alone. New host tests `TokenStreamsTest` (10 tests; 256 JVM tests in 34 classes). No engine, tokenizer or core change (all six library files in the APK are byte-identical to v1.49.21).**

- **`TokenStreams.kt` (new, 58 lines).** Host-tested rules of the action: `disabledReason(tokenizing, training, hasStream)` (tokenization job → training run → no stream), `notDeletableReason(internal)`, `nextKeyAfterDelete(keys, removedPos)` (next older stream, else the newer one, null when none remains), `deleteMessage(name, sizeText)` and `deletedNote(name)`.
- **`TrainingScreen.kt` (665 lines, was 627).** The Token stream card has a new row with `Delete stream…` (`deleteTokBtn`). `confirmDeleteStream()` shows the `Delete token stream` dialog (`Delete` / `Cancel`), or the rules' toast when the button is blocked or the stream is not internal. `deleteStream(key, f)` checks the busy rules again at the `Delete` tap, deletes the internal `File`, shows `Deleted token stream <name>` and calls `refreshTokens(next)` with the next key. `refresh()` sets `deleteTokBtn.isEnabled` from the same `TokenStreams.disabledReason` rule, with the one `TokenizeJob.isRunning(job)` snapshot of the tick.
- **Tests.** New `TokenStreamsTest` (10 tests): the blocked states and their order, internal-only, the next-key cases, the dialog text and the toast text. 256 JVM tests in 34 classes (+10).
- **Checks.** Rust: no Rust file changed since v1.49.19 (not re-run; `appcore/` stays at 85 host tests, `ima_core` 0.21.1); build 554: BUILD SUCCESSFUL in 7m 23s, 256 tests in 34 classes, 0 warnings; all six library files in the APK byte-identical to v1.49.21; APK 12,640,929 B `e1516f0f…`, versionCode 108, 891 entries.
- **Emulator (main AVD, API 37):** the v1.49.22 release APK (versionCode 108, 12,640,929 B) was installed with `adb install -r` over the v1.49.21 app (versionCode 107) on its data (latest valid checkpoint proto_1227_210851, 10 token streams: input.txt_29528.tokens, input.txt_95819.tokens, input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens (44.0 MB · ~11539448 tokens each), input.txt_86849.tokens and auto_1227_094921.tokens (1.8 MB · ~480812 tokens each), vocabulary 11,262 tokens); the v1.49.21 launch check at 21:50:10 downloaded v1.49.22 (the card then read `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 21:50:10`), Check now at 21:52:52 served the cached APK (`Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.22 launch check at 21:53:08 and Check now at 21:54:38 showed `Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.22 (latest release: v1.49.22).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; at launch the script's dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name) and Settings opened on attempt 1; Training tab, Token stream card before any job: `Tokenize raw file…` enabled, `Delete stream…` present and enabled, no `Cancel tokenization` button and no job line, 10 streams listed with `input.txt_29528.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was on the device; `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens` (script t=4.5 s) and both `Tokenize raw file…` and `Delete stream…` read `enabled=false` during the job; a tap on the disabled `Tokenize raw file…` button at t=10.9 s opened no picker and the job continued with `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`; `Cancel tokenization` was tapped: the job line became `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 text tokens)`, the Cancel button was gone 4.5 s after the tap, `Tokenize raw file…` and `Delete stream…` read `enabled=true` again, the spinner still listed its 10 entries with the selected stream unchanged (`input.txt_29528.tokens`) and no big_cancel stream was added; the Run control card's state line read `State: idle`; a normal tokenize of `input.txt` (1.1 MB) added `input.txt_72666.tokens` with the job line `Tokenized input.txt: 479873 text tokens → input.txt_72666.tokens · parallel, 4 threads, 1068 ms` (spinner then 11 entries, new stream selected, `Delete stream…` enabled); `big_cancel.txt_2317.tokens` (44.0 MB) was then picked from the spinner (the spinner showed it, `Delete stream…` enabled) and `Delete stream…` was tapped: the dialog `Delete token stream` read `Delete big_cancel.txt_2317.tokens (44.0 MB)?` / `This removes the internal token stream file permanently.` / `A continued run from a checkpoint that recorded this stream is refused with a clear error.` with buttons `CANCEL` and `DELETE`; on the follow-up probe `CANCEL` closed the dialog and left the spinner and its 11 entries unchanged (target present); `DELETE` closed the dialog, the spinner moved to the next older stream `[internal] input.txt_86849.tokens (1.8 MB · ~480812 tokens)`, the list then had 10 entries without `big_cancel.txt_2317.tokens`, `Delete stream…` stayed enabled and the job line was unchanged (`Tokenized input.txt: 479873 text tokens → input.txt_72666.tokens · parallel, 4 threads, 1068 ms`); the v1.49.22 app then ran a fresh Quick run on `input.txt_72666.tokens` (480,812 tokens, internal): READY at T+175 s, 32 chunks · 512 tokens · 3.35 tok/s · 4816 ms/chunk, EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015 (13.01 bits/token) vs uniform 9.329, checks 7/7, checkpoint `proto_1227_220106`, history #1 `12-27 22:03` (15th run of the device; the report read `RUN HISTORY (newest first, 12 runs)`, the card `RUN HISTORY — newest first (6 runs)`); the main script's crash buffer held 113 lines from two `uiautomator` dump-process crashes (`com.android.commands.uiautomator`; `UiAutomationService … already registered!`; at 22:00:28 and 22:00:54) and no `com.iqmax.ima` entry; the crash buffer was cleared before the probe and held 0 lines after it.
- **Updater:** the v1.49.21 app on the AVD (versionCode 107) checked on launch at 21:50:10 and downloaded v1.49.22 (`Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 21:50:10`); Check now at 21:52:52 served the cached file: `Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.22 APK, the v1.49.22 launch check at 21:53:08 and Check now at 21:54:38 showed `Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.22 (latest release: v1.49.22).`; the Hardware card read `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the JNI exports are unchanged. Rollback = revert the commit.

## v1.49.21 — 2026-12-27

**One tokenize-job rule and a proven failure path: `TokenizeJob.isRunning(state)` is the single rule for the running phase, the raw picker's source size is a plain null-safe chain, and the `PrototypeStore` KDoc names the real 12-run history cap. New host test `isRunningIsTrueOnlyForTheRunningPhase` (`TokenizeJobTest` 15 tests; 246 JVM tests in 33 classes). No engine, tokenizer or core change (all six library files in the APK are byte-identical to v1.49.20). On the emulator the tokenize failure line was provoked for the first time.**

- **`TokenizeJob.kt` (136 lines, was 127).** New `fun isRunning(s: State = state): Boolean = s.phase == Phase.RUNNING` — the one-job rule; `active` is `isRunning()`; `progress()` and `requestCancel()` use `isRunning(s)` on their snapshot.
- **`TrainingScreen.kt` (627 lines, was 626).** `refresh()` reads `val running = TokenizeJob.isRunning(job)` once from its `job` snapshot and uses it for the Cancel button and `tokenizeRawBtn.isEnabled = !running`; the raw picker's source size is `(srcFile?.length() ?: srcDoc?.length() ?: 0L).coerceAtLeast(0L)`. `tokenizeRaw()` keeps its `TokenizeJob.active` guard.
- **`PrototypeStore.kt` (124 lines, was 123, KDoc only).** The class comment names the 12-run history cap (`MAX` in `appcore/src/protohistory.rs`) instead of the removed `HISTORY_MAX` name.
- **Tests.** `TokenizeJobTest` 14 → 15 tests (new `isRunningIsTrueOnlyForTheRunningPhase`). 246 JVM tests in 33 classes (+1).
- **Checks.** Rust: no Rust file changed since v1.49.19 (not re-run; `appcore/` stays at 85 host tests, `ima_core` 0.21.1); build 553: BUILD SUCCESSFUL in 2m 27s, 246 tests in 33 classes, 0 warnings; all six library files in the APK byte-identical to v1.49.20; APK 12,637,421 B `398fad47…`, versionCode 107, 891 entries.
- **Emulator (main AVD, API 37):** the v1.49.21 release APK (versionCode 107, 12,637,421 B) was installed with `adb install -r` over the v1.49.20 app (versionCode 106) on its data (checkpoint proto_1227_202129, 9 token streams: input.txt_95819.tokens, input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.20 launch check at 20:57:56 downloaded v1.49.21 (the card then read `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.21 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 20:57:56`), Check now at 21:02:02 served the cached APK (`Update v1.49.21 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.21 launch check at 21:02:30 and Check now at 21:03:49 showed `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.21 (latest release: v1.49.21).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the first Settings attempt met the boot-time ANR dialogs of Pixel Launcher and System UI (the script tapped `Close app` on both) and Settings opened on attempt 2; Training tab, Token stream card before any job (fresh app process): `Tokenize raw file…` enabled, no `Cancel tokenization` button and no job line, 9 streams listed with `input.txt_95819.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was on the device; `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 4.0 MB / 25.5 MB → 1803330 text tokens` (script t=6.2 s) and `Tokenize raw file…` read `enabled=false` during the job; a tap on the disabled button at t=10.6 s opened no picker (dialog absent) and the job continued with `Tokenizing big_cancel.txt: 12.0 MB / 25.5 MB → 5412105 text tokens`; `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)`, the Cancel button was gone 3.7 s after the tap, `Tokenize raw file…` read `enabled=true` again, the spinner still listed its 9 entries with the selected stream unchanged (`[internal] input.txt_95819.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_29528.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_29528.tokens · parallel, 4 threads, 961 ms`, the spinner then listed 10 entries (the new stream first), `Tokenize raw file…` stayed enabled and no Cancel button was shown after the jobs; the v1.49.21 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 167 s, 3.55 tok/s, 4559 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_210851` (64.1 MB), history entry #1 `12-27 21:11` (the 14th run on the device; the stored history keeps the newest 12), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; the failure path was then provoked on the device in a follow-up probe on the same session: the main script's failed-tokenize block first found no `probe_fail.txt` in the picker (its boot-time push had failed while the storage was not ready yet — `adb shell ls` returned nothing at that moment), so the probe pushed a 4096-byte raw file `probe_fail.txt` again (`push rc 0`, `1 file pushed, 0 skipped … (4096 bytes)`), `Tokenize raw file…` then listed `[internal] input.txt (1.1 MB)`, `[internal] big_cancel.txt (25.5 MB)` and `[internal] probe_fail.txt (4.0 KB)`, the file was removed from the raw folder while the picker was open (`rm` → `removed`), its listed item was tapped and at t=3.3 s the job line read `Tokenization failed: probe_fail.txt: open /storage/emulated/0/Android/data/com.iqmax.ima/files/raw/probe_fail.txt: No such file or directory (os error 2)` with `Tokenize raw file… enabled='true'`, no Cancel button, the spinner still 10 entries with the selected stream unchanged (`input.txt_29528.tokens`), no probe_fail stream and no new stream entry, the Run control card's state line read `State: done` (training state only) and the crash buffer 0 lines; no `Tokenizing probe_fail.txt: 0 B → 0 text tokens` running line was captured for the failing job (it had already failed at the first dump, t=3.3 s; the `0 B` form without a total was captured in v1.49.19 and is host-tested); arm64 and a physical phone were not tested.
- **Updater:** the v1.49.20 app on the AVD (versionCode 106) checked on launch at 20:57:56 and downloaded v1.49.21 (the card then read `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.21 downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 20:57:56`); Check now at 21:02:02 served the cached file: `Update v1.49.21 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.21 APK, the v1.49.21 launch check at 21:02:30 and Check now at 21:03:49 showed `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.21 (latest release: v1.49.21).`; the Hardware card read `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the JNI exports are unchanged. Rollback = revert the commit.

## v1.49.20 — 2026-12-27

**Tokenization job clarity: the running job line shows the read bytes and the source size when it is known (`Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`), and the `Tokenize raw file…` button is disabled while a job runs. No engine, tokenizer or core change (all four prebuilt libraries are byte-identical to v1.49.19).**

- **`TokenizeJob.kt` (127 lines, was 115).** `State` gains `total: Long = 0L` (source size in bytes; 0 = unknown). `begin(label, total = 0L)` stores `total.coerceAtLeast(0L)` so a negative size counts as unknown. `runningLine()` shows `<read> / <total>` when the total is known and keeps `<read>` when it is 0; the done, cancelled and failed lines are unchanged.
- **`TrainingScreen.kt` (626 lines, was 618).** The Token stream card keeps its `Tokenize raw file…` button in `tokenizeRawBtn`; the picker passes the source size (`srcFile.length()` or `srcDoc.length()`) to `TokenizeJob.begin`; `refresh()` sets `tokenizeRawBtn.isEnabled = job.phase != TokenizeJob.Phase.RUNNING` from the same `TokenizeJob.state` snapshot as the Cancel button and the job line. `tokenizeRaw()` keeps its toast guard (`Tokenization is already running`) for a tap in the same frame.
- **Tests.** `TokenizeJobTest` 13 → 14 tests (new `runningLineShowsTheReadBytesAndTheSourceSize`; `beginClaimsTheJobOnceAndClearsTheLastResult` also checks that `total` is set by `begin` and cleared by the next job). 245 JVM tests in 33 classes (+1).
- **Checks.** Rust: no Rust file changed since v1.49.19 (not re-run; `appcore/` stays at 85 host tests, `ima_core` 0.21.1); build 552: BUILD SUCCESSFUL in 2m 42s, 245 tests in 33 classes, 0 warnings; all four prebuilt libraries byte-identical to v1.49.19; APK 12,637,245 B `32cc9b0a…`, versionCode 106, 891 entries.
- **Emulator (main AVD, API 37):** the v1.49.20 release APK (versionCode 106, 12,637,245 B) was installed with `adb install -r` over the v1.49.19 app (versionCode 105) on its data (checkpoint proto_1227_192947, 8 token streams: input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.19 launch check at 20:12:13 downloaded v1.49.20 (the card then read `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.20 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 20:12:13`), Check now at 20:15:13 served the cached APK (`Update v1.49.20 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.20 launch check at 20:15:31 and Check now at 20:16:47 showed `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.20 (latest release: v1.49.20).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the script tapped `Close app` on two boot-time ANR dialogs right after the second boot (as on the earlier boots; the crash buffer (`logcat -b crash`) had 0 lines at the end); Training tab, Token stream card before any job (fresh app process): `Tokenize raw file…` enabled, no `Cancel tokenization` button and no job line, 8 streams listed with `input.txt_92727.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder by the script and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens` (script t=5.6 s) and `Tokenize raw file…` read `enabled=false` during the job; a tap on the disabled button at t=10.6 s opened no picker (dialog absent) and the job continued with `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`; `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 text tokens)`, the Cancel button was gone 4.3 s after the tap, `Tokenize raw file…` read `enabled=true` again, the spinner still listed its 8 entries with the selected stream unchanged (`[internal] input.txt_92727.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_95819.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_95819.tokens · parallel, 4 threads, 928 ms`, the spinner then listed 9 entries (the new stream first), `Tokenize raw file…` stayed enabled and no Cancel button was shown after the jobs; the v1.49.20 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 154 s, 3.70 tok/s, 4385 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_202129` (64.1 MB), history entry #1 `12-27 20:24` (the 13th run on the device; the stored history keeps the newest 12), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens` line: it showed the button text `Cancelling…` after its Cancel tap (t=13.5 s) and `Tokenization cancelled: big_cancel.txt (17.0 MB read, 7669024 text tokens)` with the cancel button gone (the probe's cancel arrived at 17.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested; the first cold boot after the publish hit a boot storm (ANR dialogs for System UI and IMA Trainer — `Input dispatching timed out (d9a8e54 com.iqmax.ima/com.iqmax.ima.MainActivity is not responding. Waited 5012ms for FocusEvent(hasFocus=true))`; in that boot the phone process failed to complete startup, `com.google.android.as` ANR'd, and GMS and Settings were killed during startup); the emulator was restarted with a 45 s post-boot settle and the second boot (described above) was clean.
- **Updater:** the v1.49.19 app on the AVD (versionCode 105) checked on launch at 20:12:13 and downloaded v1.49.20 (the card then read `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.20 downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 20:12:13`); Check now at 20:15:13 served the cached file: `Update v1.49.20 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.20 APK, the v1.49.20 launch check at 20:15:31 and Check now at 20:16:47 showed `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.20 (latest release: v1.49.20).` (last checks 20:15:31 and 20:16:47); the Hardware card read `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the JNI exports are unchanged. Rollback = revert the commit.

## v1.49.19 — 2026-12-27

**Cleanup after the v1.49.18 audit: four unused helpers removed (`fmtNum` in `Ui.kt`; `stateFile`, `historyFile`, `manualCheckFile` in `PrototypeStore.kt`), the byte-size switch points named as constants in `fmtBytes` and in the Rust core `fmt_bytes` (`ima_core` 0.21.1, libraries rebuilt), the Training tab fills the Cancel button and the job line from one `TokenizeJob.state` snapshot (`statusLine(state)`), and `FmtBytesTest` is merged from five tests to four with no value lost. No behaviour change.**

- **`Ui.kt` (379 lines, was 377).** Removed the unused `fmtNum` (no callers in the app or the tests; it also still read `999,960` as `1000.0K`). `fmtBytes` uses private constants `BYTES_KB = 1024L`, `BYTES_MB_SWITCH = 1_048_525L`, `BYTES_GB_SWITCH = 1_073_689_396L`.
- **`appcore/src/lib.rs` (825 lines, was 809; `ima_core` 0.21.1).** `fmt_bytes` uses `BYTES_KB = 1024`, `BYTES_MB_SWITCH = 1_048_525`, `BYTES_GB_SWITCH = 1_073_689_396`; `fmt_bytes_promotes_before_1024` also checks that each constant is the value the function switches at (one byte below reads the lower unit); `version()` expects `ima_core 0.21.1 (Rust)`; `appcore/Cargo.toml`, `appcore/Cargo.lock` 0.21.0 → 0.21.1. 85 host tests, 104 JNI exports unchanged.
- **`TokenizeJob.kt` (115 lines, was 117).** `statusLine(s: State = state)` formats the given snapshot (default: the current state); `TokenizeJobTest` gains `statusLineFormatsTheGivenSnapshot` (12 → 13 tests).
- **`TrainingScreen.kt` (618 lines, was 614).** `refresh()` reads `val job = TokenizeJob.state` once for the Cancel button (visibility, enabled, `Cancelling…`) and the job line (`TokenizeJob.statusLine(job)`).
- **`PrototypeStore.kt` (123 lines, was 131).** Removed the unused path helpers `stateFile`, `historyFile` and `manualCheckFile` (no callers in the app or the tests; the store uses `Engine.logsDir()` directly); the files, names and cache are unchanged.
- **Tests.** `FmtBytesTest` 5 → 4 tests: `valuesAwayFromTheBoundariesKeepTheirUnit` is merged into the two switch tests (200.0 KB and 1.1 MB into `kibDoesNotRoundTo1024`; 12.0 MB and 2.50 GB into `mibDoesNotRoundTo1024`, which already held 1.50 GB), and the sub-KiB test (renamed `bytesAndLastKbValue`) also holds the last KB value `1_048_524` → `1023.9 KB`. Build 551 shipped this trim without the 12.0 MB and 2.50 GB assertions; the audit follow-up restored them inside the same four tests (test file only, APK unchanged). 244 JVM tests in 33 classes (same total).
- **Checks.** Rust: 85 passed on Windows (`appcore/`); build 551: BUILD SUCCESSFUL in 2m 52s, 244 tests in 33 classes, 0 warnings; `libima_core.so` rebuilt (780,224 B arm64-v8a, 878,408 B x86_64); APK 12,636,477 B `14ae0e61…`, versionCode 105.
- **Emulator (main AVD, API 37):** the v1.49.19 release APK (versionCode 105, 12,636,477 B) was installed with `adb install -r` over the v1.49.18 app (versionCode 104) on its data (checkpoint proto_1227_184601, 7 token streams: input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.18 launch check at 19:20:34 downloaded v1.49.19 (the card then read `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 19:20:34`), Check now at 19:23:34 served the cached APK (`Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.19 launch check at 19:23:49 and Check now at 19:25:07 showed `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.19 (latest release: v1.49.19).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the script tapped `Close app` twice on the first launch after boot and once on a `System UI isn't responding` dialog during boot-time settings navigation (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; the 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder by the script and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=5.1 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 3.4 s after the tap, the spinner still listed its 7 entries with the selected stream unchanged (`[internal] input.txt_68638.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_92727.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_92727.tokens · parallel, 4 threads, 1022 ms`, the spinner then listed 8 entries (the new stream first) and no Cancel button was shown after the jobs; the v1.49.19 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 152 s, 3.76 tok/s, 4297 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_192947` (64.1 MB), history entry #1 `12-27 19:32` (the 12th run on the device), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 8.0 MB → 3607940 text tokens` line: `Tokenization cancelled: big_cancel.txt (17.0 MB read, 7669024 text tokens)`, cancel button gone (the probe's cancel arrived at 17.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested.
- **Updater:** the v1.49.18 app on the AVD (versionCode 104) checked on launch at 19:20:34 and downloaded v1.49.19 (the card then read `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 19:20:34`); Check now at 19:23:34 served the cached file: `Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.19 APK, the v1.49.19 launch check at 19:23:49 and Check now at 19:25:07 showed `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.19 (latest release: v1.49.19).` (last checks 19:23:49 and 19:25:07); the Hardware card read `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the JNI exports are unchanged. Rollback = revert the commit.

## v1.49.18 — 2026-12-27

**Byte-size text fix and tokenize job state cleanup: `fmt_bytes` (Rust core `ima_core` 0.21.0) and `fmtBytes` choose the unit from the rounded value, so no size reads `1024.0 KB` or `1024.0 MB` (1 MiB − 51 B → `1.0 MB`, 1 GiB − 52,428 B → `1.00 GB`); `TokenizeJob` keeps one immutable `State` snapshot and `doneNote()` builds the result text for the job line and the toast. Android core libraries rebuilt; `FmtBytesTest` new (5 tests), `TokenizeJobTest` 12 tests, 244 JVM tests in 33 classes.**

- **`appcore/src/lib.rs` (809 lines, was 777; `ima_core` 0.21.0).** `fmt_bytes` switches at `1_073_689_396` bytes (GB), `1_048_525` bytes (MB) and `1024` (KB): the points where one decimal would round to 1024.0 (1023.95 × 1024 = 1_048_524.8 and 1023.95 × 1 MiB = 1_073_689_395.2, rounded up to whole bytes). New test `fmt_bytes_promotes_before_1024` (boundary values, a ± 4 KiB scan around 1 MiB and a ± 4 MiB scan around 1 GiB); the `version()` assertion expects `ima_core 0.21.0 (Rust)`. 84 → 85 host tests; 104 JNI exports, no signature changed.
- **`appcore/Cargo.toml`, `appcore/Cargo.lock`.** Version 0.20.0 → 0.21.0 (only the `ima_core` lock entry changes).
- **`Ui.kt` (377 lines, was 373).** `fmtBytes` uses the same two thresholds (`1_073_689_396L` → `%.2f GB`, `1_048_525L` → `%.1f MB`, `1024L` → `%.1f KB`, else `N B`); KDoc states the rule.
- **`TokenizeJob.kt` (117 lines, was 76).** One `@Volatile var state: State` (private set) replaces the six `@Volatile` fields: `data class State(phase, label, bytes, tokens, cancelRequested, note)` with the empty `Phase.IDLE` default. `begin`, `progress`, `requestCancel` and `end` are `@Synchronized` and replace the whole snapshot; `active` and `cancelRequested` are getters over one snapshot; `statusLine()` formats one snapshot (`val s = state`). `progress` and `requestCancel` are ignored unless the phase is `RUNNING`; `end(Phase.IDLE)` resets to the empty default snapshot; new `doneNote(tokens, outName, via = "")` returns `N text tokens → <out file>` plus the parallel part; the `begin("")` require stays and the KDoc names the picker's `"raw"` fallback.
- **`TrainingScreen.kt` (614 lines, was 611).** `tokenizeRaw()` computes the picked name as `(file?.name ?: doc?.name ?: "").ifEmpty { "raw" }`, so the name passed to `TokenizeJob.begin()` is never empty; the DONE note and the `Tokenized: …` toast both come from `TokenizeJob.doneNote(tokens, outName, via)` (the toast still adds ` on <storage>` for a SAF output).
- **Tests.** New `FmtBytesTest` (5 tests: 0/1/1023 B, `1_048_524` → `1023.9 KB`, `1_048_525` and `1_048_575` → `1.0 MB`, `1_073_689_395` → `1023.9 MB`, `1_073_689_396` and `1_073_741_823` → `1.00 GB`, values away from the boundaries, scans around both boundaries); `TokenizeJobTest` 9 → 12 tests (`runningLineUsesTheFixedByteBoundary`, `progressAndCancelAfterTheEndAreIgnored`, `doneNoteBuildsTheNoteAndTheToastText`; reads `TokenizeJob.state` snapshots); `DownloadTextTest` adds six values (the two switch points and their neighbours: `1_048_524`, `1_048_525`, `1_073_689_395`, `1_073_689_396`, `1_073_741_823`, `1_073_741_824`) to the core/UI parity loop and two explicit core lines. 236 → 244 JVM tests in 32 → 33 classes.
- **Checks.** Rust: 85 passed on Windows (`appcore/`); build 550: first run failed one new test (`runningLineShowsProgressAndTheCancelRequest` started a second job while the first was active; the assertion moved into its own test `runningLineUsesTheFixedByteBoundary`), second run BUILD SUCCESSFUL, 244 tests in 33 classes, 0 warnings; `libima_core.so` rebuilt (780,224 B arm64-v8a, 878,408 B x86_64); APK 12,637,081 B `0f2b3261…`, versionCode 104.
- **Emulator (main AVD, API 37):** the v1.49.18 release APK (versionCode 104, 12,637,081 B) was installed with `adb install -r` over the v1.49.17 app (versionCode 103) on its data (checkpoint proto_1227_180004, 6 token streams: input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.17 launch check at 18:36:51 downloaded v1.49.18 (the card then read `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 18:36:51`), Check now at 18:40:02 served the cached APK (`Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.18 launch check at 18:40:18 and Check now at 18:41:33 showed `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.18 (latest release: v1.49.18).`; Hardware card: `Computed by the Rust core: ima_core 0.21.0 (Rust).`; the script tapped one `Close app` dialog button during the first launch after boot (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=3.9 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 3.6 s after the tap, the spinner still listed its 6 entries with the selected stream unchanged (`[internal] input.txt_8635.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_68638.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_68638.tokens · parallel, 4 threads, 810 ms`, the spinner then listed 7 entries (the new stream first) and no Cancel button was shown after the jobs; the v1.49.18 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 167 s, 3.41 tok/s, 4757 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_184601` (64.1 MB), history entry #1 `12-27 18:48` (the 11th run on the device), the report read `RUN HISTORY (newest first, 11 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 4.0 MB → 1803330 text tokens` line: `Tokenization cancelled: big_cancel.txt (9.0 MB read, 4058427 text tokens)`, cancel button gone (the probe's cancel arrived at 9.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested.
- **Updater:** the v1.49.17 app on the AVD (versionCode 103) checked on launch at 18:36:51 and downloaded v1.49.18 (the card then read `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 18:36:51`); Check now at 18:40:02 served the cached file: `Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.18 APK, the v1.49.18 launch check at 18:40:18 and Check now at 18:41:33 showed `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.18 (latest release: v1.49.18).` (last checks 18:40:18 and 18:41:33); the Hardware card read `Computed by the Rust core: ima_core 0.21.0 (Rust).`; the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the JNI exports are unchanged. Rollback = revert the commit.

## v1.49.17 — 2026-12-27

**Tokenize job cleanup: `TokenizeJob` moves to its own file `TokenizeJob.kt` with a typed `Phase` (`IDLE`, `RUNNING`, `DONE`, `CANCELLED`, `FAILED`), the job line counts text tokens (`Tokenizing … → N text tokens`, `Tokenized …: N text tokens → …`, `Tokenization cancelled: … (… read, N text tokens)`) and the failure line names the file (`Tokenization failed: <file>: <error>`). `TokenizeJobTest` 9 tests; the merged `EncodeProgressCancel` KDoc in `Native.kt` is fixed. No library, core, engine or storage change.**

- **`TokenizeJob.kt` (new, 76 lines).** The job state is moved out of `Tokenizer.kt`: `enum class Phase { IDLE, RUNNING, DONE, CANCELLED, FAILED }`; `phase`, `label`, `bytes`, `tokens`, `cancelRequested`, `note`; `active` is derived (`phase == Phase.RUNNING`); `begin(label)` refuses an empty name and clears the last job's text before `phase = RUNNING`; `end(phase, note)` refuses `RUNNING` and `Phase.IDLE` clears label, bytes, tokens and note; `runningLine()` is private; `statusLine()` texts: `Tokenizing <file>: <read> → <tokens> text tokens` (+ ` · cancelling…`), `Tokenized <file>: <note>`, `Tokenization cancelled: <file> (<read> read, <tokens> text tokens)`, `Tokenization failed: <file>: <error>` (or `Tokenization failed: <file>`), `""` when idle.
- **`Tokenizer.kt` (189 lines, was 253).** The `TokenizeJob` object is removed; `encodeFileParallel` is unchanged.
- **`TrainingScreen.kt` (611 lines, was 610).** `tokenizeRaw()` uses `TokenizeJob.Phase.DONE` / `CANCELLED` / `FAILED`; the done note and the toast say `text tokens`; one comment line added. `refresh()` is unchanged.
- **`Native.kt` (58 lines).** The KDoc of `EncodeProgressCancel` is rewritten (the two old comments had been merged into one garbled sentence); no code change.
- **Tests (`TokenizeJobTest`, 9 tests, was 7).** Rewritten for `Phase`, with a `@Before` reset and a `beginJob()` helper; new `beginNeedsAFileName` and `endRefusesTheRunningPhase`; the failure test expects `Tokenization failed: x.txt: open failed: EACCES`, `Tokenization failed: y.txt` and `Tokenization failed: z.txt: cannot create z.txt_123.tokens on the storage folder`; all lines use `text tokens`. 234 → 236 JVM tests in 32 classes.
- **Checks.** Build 549: BUILD SUCCESSFUL in 2m 50s (a first run failed `beginNeedsAFileName` because `end()` kept the last label; `end(Phase.IDLE)` now clears the label and progress), 236 tests in 32 classes, 0 warnings; APK 12,634,261 B `71415f8a…`, versionCode 103; libraries unchanged (byte-identical to v1.49.16 inside the APK).
- **Emulator (main AVD, API 37):** the v1.49.17 release APK (versionCode 103, 12,634,261 B) was installed with `adb install -r` over the v1.49.16 app (versionCode 102) on its data (checkpoint proto_1227_170825, 5 token streams: input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.16 launch check at 17:50:51 downloaded v1.49.17 (the card then read `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 17:50:51`), Check now at 17:52:58 served the cached APK (`Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.17 launch check at 17:53:16 and Check now at 17:55:00 showed `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.17 (latest release: v1.49.17).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the script tapped two `Close app` dialog buttons during the first launch after boot (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=5.0 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 4.8 s after the tap, the spinner still listed its 5 entries with the selected stream unchanged (`[internal] input.txt_10648.tokens`) and no new `big_cancel` stream was added; the Run control card's state line read `State: idle` (the training state only); two follow-up probes (transcripts in `docs/TESTING.md` §v1.49.17) showed the running line with a non-zero progress value: `Tokenizing big_cancel.txt: 0 B → 0 text tokens` at 3.6 s, `Tokenizing big_cancel.txt: 12.0 MB → 5412105 text tokens` at 7.9 s, Cancel tapped at 8.1 s → `Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)` at 13.8 s with the Cancel button gone (the first probe tapped Cancel at 4.0 s: `Tokenization cancelled: big_cancel.txt (1024.0 KB read, 450796 text tokens)`); a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_8635.tokens (1.8 MB · ~480812 tokens)` and selected it (t=3.5 s; spinner then 6 entries) with the job line `Tokenized input.txt: 479873 text tokens → input.txt_8635.tokens · parallel, 4 threads, 915 ms`; the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_8635.tokens`, `token stream: input.txt_8635.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 153 s → checkpoint `proto_1227_180004` (512 tokens, 3.73 tok/s, 4331 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_180004 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,455 characters, 93 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 10 runs)` with `#1  12-27 18:02 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.73 tok/s · proto_1227_180004 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_180004`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts were not captured in the dumps, no tokenize failure was provoked (the failure line with the file name is host-tested), the pushed raw file was removed from the AVD's raw folder, tapping `Install update` through the Android system installer was not exercised, the state line with a non-idle training state after a job was not captured (`State: idle` only), arm64 and a physical phone were not tested.
- **Updater:** the v1.49.16 app on the AVD (versionCode 102) checked on launch at 17:50:51 and downloaded v1.49.17 (the card then read `Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 17:50:51`); Check now at 17:52:58 served the cached file: `Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.17 APK, the v1.49.17 launch check at 17:53:16 and Check now at 17:55:00 showed `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.17 (latest release: v1.49.17).` (last checks 17:53:16 and 17:55:00); the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the library exports are unchanged. Rollback = revert the commit.

## v1.49.16 — 2026-12-27

**Tokenize job status line in the Token stream card: the Training-tab raw-file tokenization job now shows its progress, result and error text in the Token stream card right below the `Cancel tokenization` button (`TokenizeJob.phase` / `note`, `runningLine()`, `statusLine()`), written only by `refresh()` and kept after the job ends; the Run control card's state line shows the training state only again. `TokenizeJobTest` 7 tests; the unused `EncodeProgress` / `nativeEncodeFile` Kotlin bindings are removed (the library keeps 12 exports). No library, core, engine or storage change.**

- **`Tokenizer.kt` (253 lines, was 224).** `TokenizeJob` gains the outcome constants `IDLE`, `RUNNING`, `DONE`, `CANCELLED`, `FAILED`, the fields `phase` and `note`, `runningLine()` (`Tokenizing <file>: <read> → <tokens> tokens`, plus ` · cancelling…` after a cancel tap) and `statusLine()`: the running line while a job is active, else `Tokenized <file>: <note>`, `Tokenization cancelled: <file> (<read> read, <tokens> tokens)` (the progress part only when bytes or tokens were reported), `Tokenization failed: <error>` (or the file name when the error text is empty), or an empty text when idle. `end(outcome, note)` replaces the old `lastNote` argument; `begin()` clears the previous outcome and note.
- **`TrainingScreen.kt` (610 lines, was 602).** New `tokenJobText` label in the Token stream card below the Cancel button, hidden while idle; `refresh()` writes it from `TokenizeJob.statusLine()` (the old `tokenizeLine()` helper is gone). `tokenizeRaw()` stores `DONE` with `<tokens> tokens → <out file>` + ` · parallel, N threads, X ms` (parallel encoder), `CANCELLED` on the cancel error and `FAILED` with the error message otherwise; it calls `refresh()` right after `begin` and after the job ends; progress goes to `TokenizeJob.progress` only. `stateText` is the Run control card's training state only again.
- **`Native.kt` (58 lines, was 63).** The unused `EncodeProgress` interface and `TokNative.nativeEncodeFile` binding are removed; the app calls only `nativeEncodeFileCancellable`. `libima_tokenizer.so` still contains both exports (12).
- **Tests (`TokenizeJobTest`, 7 tests, was 4).** The state tests are rewritten for `end(outcome, note)`; new tests cover `runningLine()` / `statusLine()` for running (with and without the cancel tap), done (parallel and streaming notes), cancelled (with and without progress), failed (with and without error text), and idle/cleared. 231 → 234 JVM tests in 32 classes.
- **Checks.** Build 548: BUILD SUCCESSFUL in 10m 49s (the test task stalled about 7 minutes on a host disk I/O hang inside the unchanged `CoreHashTest`, then finished; a second run was up to date in 36 s), 234 tests in 32 classes, 0 warnings; APK 12,632,657 B `089ac23904a78cb7ec346665f6f06a706e21d7cd09f2ce47563782772ee78ab8`, versionCode 102; libraries unchanged (byte-identical to v1.49.15 inside the APK).
- **Emulator (main AVD, API 37):** the v1.49.16 release APK (versionCode 102, 12,632,657 B) was installed with `adb install -r` over the v1.49.15 app (versionCode 101) on its data (checkpoint proto_1227_155827, 4 token streams: big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.15 launch check at 16:59:08 downloaded v1.49.16 (`Update v1.49.16 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 17:01:54 served the cached APK (`Update v1.49.16 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.16 launch check at 17:02:10 and Check now at 17:03:30 showed `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.16 (latest release: v1.49.16).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the emulator boot showed the usual System UI and Pixel Launcher "isn't responding" dialogs (closed by the script; none from `com.iqmax.ima`); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line right below the Cancel button: `Tokenizing big_cancel.txt: 0 B → 0 tokens` (script t=6.1 s; a follow-up probe: same line at 3.6 s, then `Tokenizing big_cancel.txt: 8.0 MB → 3607940 tokens` at 8.4 s); `Cancel tokenization` was tapped (script t=6.1 s; probe t=9.0 s): the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (2.0 MB read, 901263 tokens)` (probe: `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 tokens)`), the Cancel button was gone 5.5 s after the tap, the spinner still listed its 4 entries with the selected stream unchanged (`[internal] big_cancel.txt_26549.tokens`) and no new `big_cancel` stream was added; the Run control card's state line read `State: idle` (the training state only); a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_10648.tokens (1.8 MB · ~480812 tokens)` and selected it (t=4.1 s; spinner then 5 entries) with the job line `Tokenized input.txt: 479873 tokens → input.txt_10648.tokens · parallel, 4 threads, 1208 ms`; the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_10648.tokens`, `token stream: input.txt_10648.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 151 s → checkpoint `proto_1227_170825` (512 tokens, 3.77 tok/s, 4315 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_170825 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,276 characters, 90 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 9 runs)` with `#1  12-27 17:10 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.77 tok/s · proto_1227_170825 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_170825`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts were not captured in the dumps, the Run control card's state line was read only as `State: idle` (a non-idle training state after a job is code-reviewed only), no tokenize failure was provoked (the failure line is host-tested), the pushed raw file was removed from the AVD's raw folder, tapping `Install update` through the Android system installer was not exercised, arm64 and a physical phone were not tested.
- **Updater:** the v1.49.15 app on the AVD (versionCode 101) checked on launch at 16:59:08 and downloaded v1.49.16: `Update v1.49.16 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now at 17:01:54 served the cached file: `Update v1.49.16 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.16 APK, the v1.49.16 launch check at 17:02:10 and Check now at 17:03:30 showed `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.16 (latest release: v1.49.16).` (last checks 17:02:10 and 17:03:30); the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the library exports are unchanged. Rollback = revert the commit.

## v1.49.15 — 2026-12-27

**Cancellable tokenization: the Training tab gets a `Cancel tokenization` button while a raw file is tokenized, the automatic prototype's tokenize step now honours Stop, and the Rust file encoder can stop at a progress report and remove its `.tmp` file (new JNI `nativeEncodeFileCancellable`, 12 tokenizer exports). Streaming tokenization opens its own vocabulary handle per job. New `TokenizeJobTest` (4 tests); `ima_core` 0.20.0 (104 exports) and the C++ engine are unchanged.**

- **Tokenizer crate (`tokenizer/src/lib.rs`, 1,230 lines, was 1,120; 3 host tests).** `encode_file_streaming_fmt`'s `progress` callback now returns `bool`: `false` stops the encode, removes the `.tmp` file, leaves the output untouched and returns `Err("cancelled")`. `encode_file_streaming` (host CLI) keeps its void callback; `nativeEncodeFile` keeps its `(JJ)V` callback and behaviour. New JNI `nativeEncodeFileCancellable(input, output, vocab, threads, cpus, codeDomain, eosEvery, progress)` with a boolean `progress.onProgress(read, written)`; both exports share `encode_file_jni`. New host test `cancelled_encode_stops_and_removes_partial_tmp` (3 MiB input, 2 threads: cancel at the first report → `Err("cancelled")`, one report, no output, no `.tmp`; the same input with a never-cancelling callback writes the whole stream).
- **Kotlin JNI (`Native.kt`, 63 lines, was 52).** `EncodeProgressCancel` interface (`onProgress(read, written): Boolean`); new `TokNative.nativeEncodeFileCancellable`; 11 → 12 Java exports in `libima_tokenizer.so`.
- **`Tokenizer.kt` (224 lines, was 163).** `tokenizeStream` / `tokenizeStreamTo` take the vocabulary file path and open their own native vocabulary handle (`TokNative.nativeLoad`, freed in `finally`) instead of the shared `Tokenizer.handle`; both take `cancelled: () -> Boolean = { false }`, asked before each 256 KiB read and before the final piece (cancel → error `cancelled`, `.tmp` removed, output untouched). `encodeFileParallel` calls `nativeEncodeFileCancellable` and asks `cancelled` at every progress report. New `TokenizeJob` object (`active`, `label`, `bytes`, `tokens`, `cancelRequested`, `lastNote`; `begin`, `progress`, `requestCancel`, `end`): one job at a time; the state survives tab switches and activity recreation. `Tokenizer.CANCELLED = "cancelled"`.
- **`TrainingScreen.kt` (602 lines, was 567).** New `Cancel tokenization` button in the Token stream card, visible only while a job is active (`Cancelling…` once tapped). `tokenizeRaw()` refuses a second job; the worker passes `cancelled = { TokenizeJob.cancelRequested }` to all three encoder paths, reports progress through `TokenizeJob`, and ends with `TokenizeJob.end(note)`: success keeps the `· tokenized N tokens…` state note (now in `TokenizeJob.lastNote`), cancel shows `State: idle · tokenization cancelled` and the toast `Tokenization cancelled`, with no manifest change and no `.tokens` entry. While a job runs the Run control card's state line (below the Token stream card, not beside the Cancel button) shows `Tokenizing <file>: <read> → <tokens> tokens` (the 1.5 s refresh no longer overwrites it with `State: idle`); after the job the refresh shows `State: idle` + the note only while the engine state is `idle`, otherwise the stored training state returns on the next tick and the toast is the feedback.
- **`Auto.kt` (829 lines, was 823).** The automatic prototype's tokenize step passes `cancelled = { cancelRequested }` to the parallel encoder and both streaming paths, opens its own vocabulary handle for the streaming paths, and turns a cancelled encode into the run's usual `stopped` result (note `Stopped by user at step: tokenize`) instead of an error. The vocabulary-build loop already called `checkCancel()`.
- **Tests (`TokenizeJobTest`, 4 tests).** Host JVM tests of the job state (one job at a time, reset on a new job, progress values, cancel request ignored when idle, note kept on `end(null)`, shared `cancelled` text). 227 → 231 JVM tests in 32 classes.
- **Checks.** Tokenizer `cargo test --release --offline --locked`: 3 passed; build 547: BUILD SUCCESSFUL in 3m 29s, 0 warnings, 231 tests in 32 classes; `libima_tokenizer.so` 549,888 / 607,696 B (12 exports), APK 12,632,673 B `4ead9fe2b94f2885b45f65bd910127981d13a2f29df935107f97aeeca86e3b44`, versionCode 101; `ima_core` 0.20.0 and the engine unchanged.
- **Emulator (main AVD, API 37):** the v1.49.15 release APK (versionCode 101, 12,632,673 B) was installed with `adb install -r` over the v1.49.14 app (versionCode 100) on its data (checkpoint proto_1227_144456, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.14 launch check at 15:45:24 downloaded v1.49.15 (`Update v1.49.15 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 15:46:24 served the cached APK (`Update v1.49.15 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.15 launch check at 15:46:42 and Check now at 15:48:01 showed `Installed: v1.49.15 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.15 (latest release: v1.49.15).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; Training tab, token stream spinner: one entry `[internal] auto_1227_094921.tokens (1.8 MB · ~480812 tokens)`, no `Cancel tokenization` button before any job; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the `Cancel tokenization` button (script t=4.3 s, tapped at t=4.8 s; in a follow-up probe visible at 3.9 s, tapped at 4.1 s, gone at 8.6 s, 4.5 s after the tap): the job stopped, the spinner still listed only `[internal] auto_1227_094921.tokens` and kept it selected, no `big_cancel` stream was added; a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_86849.tokens (1.8 MB · ~480812 tokens)` and selected it (t=4.1 s; spinner then 2 entries); the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_86849.tokens`, `token stream: input.txt_86849.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 153 s → checkpoint `proto_1227_155827` (512 tokens, 3.70 tok/s, 4365 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_155827 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,096 characters, 87 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 8 runs)` with `#1  12-27 16:01 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.70 tok/s · proto_1227_155827 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_155827`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); follow-up probes: two unplanned full tokenizations of big_cancel.txt with the parallel encoder completed during probe attempts (the 25.5 MB file tokenizes in under ~12 s on the AVD), each wrote a 44.0 MB, ~11,539,448-token stream (`big_cancel.txt_2317.tokens`, `big_cancel.txt_26549.tokens`), so the spinner then listed 4 entries; these two streams stayed in the app's internal storage (no root on the AVD, no delete action) and the pushed raw file was removed from the AVD's raw folder; the `Tokenizing …` progress line, the `Cancelling…` button text, the `State: idle · tokenization cancelled` line and the toast were not captured in the dumps (the state line sits in the control card below the Token stream card, and on the next 1.5 s refresh it showed the stored training state `State: done` again); tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- **Updater:** the v1.49.14 app on the AVD (versionCode 100) checked on launch at 15:45:24 and downloaded v1.49.15: `Update v1.49.15 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now at 15:46:24 served the cached file: `Update v1.49.15 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` (no new download); after `adb install -r` of the v1.49.15 APK, the v1.49.15 launch check at 15:46:42 and Check now at 15:48:01 showed `Installed: v1.49.15 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.15 (latest release: v1.49.15).` (last checks 15:46:42 and 15:48:01); the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the stored JSON formats and the engine interface are unchanged. Rollback = revert the commits; `TokNative` returns to 11 exports (`libima_tokenizer.so` without `nativeEncodeFileCancellable`).

## v1.49.14 — 2026-12-27

**Rust core migration step 4l: the eight pure text helpers of `PrototypeReport` run in the Rust core (new `appcore/src/protoreport.rs`). `ima_core` 0.20.0, 104 JNI exports (8 new `nativeProtoReport*` functions); new `CoreReportTest` (5 tests). Behaviour, stored data and formats are unchanged (one deliberate difference: `specSummary` skips a non-object component element).**

- **Core (`appcore/src/protoreport.rs`, new, 445 lines, 6 Rust tests).** `boundary_hit(step)` (`ACL boundary hit after N tokens` / `ACL boundary hit: none`), `start_line(text)` (fresh weights or continued checkpoint with the resumed count grouped by `protoformat::group_long`; `""` for older results), `sample_summary(text)` (`inMask` and `readable > 0` counts; `""` when a candidate lacks `inMask` or the list is empty), `long_sample_meta(text)` / `long_sample_meta_map` and `long_sample_block(text)` (the `LONG SAMPLE (ACL boundary stop off, up to N tokens)` block, `longSampleMax` default 64, newlines written as a backslash and `n`), `manual_line(text)` (old saved checks print without the boundary-stop fields), `spec_summary(text)` (`%-16s %,12d / %,12d  ok|MISMATCH` rows with the name padded to 16 UTF-16 code units and the counts padded to 12 characters, plus the `vocab … · hidden … · heads …×…` shape line) and `check_rows(text)` (`CheckRow { name, ok, detail }`). Field readers follow org.json 20240303 (`jsonfields.rs`); non-object array elements are skipped; an invalid input text counts as an empty object. One deliberate difference: `spec_summary` skips a non-object `components` element where the old Kotlin `getJSONObject(i)` threw (the engine never emits one).
- **Bridge and Kotlin.** 96 → 104 JNI exports: 8 new `nativeProtoReport*` functions — `nativeProtoReportBoundaryHit(jint)`, `nativeProtoReportStartLine`, `nativeProtoReportSampleSummary`, `nativeProtoReportLongSampleMeta`, `nativeProtoReportLongSampleBlock`, `nativeProtoReportManualLine`, `nativeProtoReportSpecSummary` and `nativeProtoReportCheckRows` (flat name, `"1"` / `"0"`, detail triples through the existing `str_array`; `bridge.rs`, 1,122 lines, was 1,068). `CoreNative.kt` (685 lines, was 640) adds 8 fail-safe `protoReport*` wrappers (the Kotlin rule for `protoReportBoundaryHit`, `""` for the text functions, an empty array for `protoReportCheckRows`). `PrototypeReport.kt` (411 lines, was 457) keeps the same API and delegates; `cardState`, `report`, `readyDetail`, `otherDetail`, `stoppedDetail`, `previousLine`, `formatHistory`, `sampleRows`, `longSampleRow` and `sampleMeta` stay Kotlin by decision (float formats, dates, `isLetterOrDigit` parity).
- **Tests (`CoreReportTest`, 5 tests).** The oracle is the replaced Kotlin code: `boundaryHitAndStartLineMatchTheReplacedKotlinRules` (negative, zero and extreme steps; fresh, checkpoint, older, missing and non-string fields; `Long.MIN_VALUE` / `Long.MAX_VALUE` and string counts), `sampleSummaryMatchesTheReplacedKotlinRule` (mask counts, missing `inMask`, non-object elements, field coercions, defaults), `longSampleMetaAndBlockMatchTheReplacedKotlinRules` (meta line, block, the default 64-token sample, empty and missing samples, `longSampleMax` defaults and coercions, newline escaping), `manualLineMatchesTheReplacedKotlinRule` (old saved checks without the new fields, boundary stop on/off, boundary hit and none, non-string fields), `specSummaryAndCheckRowsMatchTheReplacedKotlinRules` (row padding with long ASCII names and a non-BMP name, grouped extremes, shape-line coercions, check rows with non-object elements and missing fields, the flat triples from the core). `PrototypeTextTest` (64 tests) passes unchanged through the core.
- **Checks.** Rust 84 passed on Windows (85 on Unix hosts); build 546: BUILD SUCCESSFUL in 50s, 0 warnings, 227 tests in 31 classes; APK 12,626,789 B `e28398beff648dbb7d1f25d1f43047f0e624b24fa2830f545470db2d4032446c`, versionCode 100, `libima_core.so` 780,208 / 878,408 B (104 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** the v1.49.14 release APK (versionCode 100) was installed with `adb install -r` over the v1.49.13 app (versionCode 99) on its data (6 history entries, checkpoint proto_1227_134902, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.13 launch check at 14:38:15 downloaded v1.49.14 (`Update v1.49.14 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 14:40:59 and 14:41:08 served the cached APK (`Update v1.49.14 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.14 launch check at 14:41:41 and Check now at 14:43:01 showed `Installed: v1.49.14 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.14 (latest release: v1.49.14).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the saved v1.49.13 result card shown by the v1.49.14 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 171 s → checkpoint `proto_1227_144456` (512 tokens, 3.41 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); the report (4,919 characters, 84 lines) showed the core texts: `MODEL SPEC (reported by the engine)` rows of `specSummary` (`acl 500,000 / 500,000 ok` … `transformer 148,100,000 / 148,100,000 ok`, `vocab 256000 · hidden 768 · heads 12×64`), `AUTOMATIC CHECKS (7 / 7 passed)` rows of `checkRows`, the `SAMPLES (best first)` summary `3 prompts · all ids inside mask [16, 11262): 3/3 · with readable text: 3/3`, the `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block with meta `64 tokens · mask [16, 11262): all ids inside · readable chars: 299 · stopped by boundary: false · ACL boundary hit after 24 tokens`, `start: fresh weights (same deterministic start every run)` and `RUN HISTORY (newest first, 7 runs)` with `#1  12-27 14:47 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.41 tok/s · proto_1227_144456 · loss masked to 11,262 ids` first; the Dashboard card showed `RUN HISTORY — newest first (6 runs)`; no `LAST MANUAL CHECK` section appeared (the AVD has no saved manual check, so the manual-check text was not on the device) and the run's long sample reported a boundary hit, so `ACL boundary hit: none` did not appear; the crash buffer was cleared at the start of the device session and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- **Updater:** the v1.49.13 app's launch check at 14:38:15 downloaded v1.49.14 (`Update v1.49.14 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 14:40:59 and 14:41:08 served the cached APK (`Update v1.49.14 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the installed v1.49.14 app reported `Up to date: v1.49.14 (latest release: v1.49.14).` at its launch check (`Last check: 2026-12-27 14:41:41`) and at Check now (`Last check: 2026-12-27 14:43:01`); the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the stored JSON formats and the engine interface are unchanged. Rollback = revert the commits; the JNI surface returns to 96 exports (`ima_core` 0.19.0).

## v1.49.13 — 2026-12-27

**Rust core migration step 4k: the stream-choice rules and refusal texts of the automatic prototype run in the Rust core (new `appcore/src/protostream.rs`), and the 64-bit grouping (`group_long`) joins `protoformat.rs`. `ima_core` 0.19.0, 96 JNI exports (12 new `nativeProto*` functions); new `CoreStreamTest` (4 tests). Behaviour, stored data and formats are unchanged.**

- **Core (`appcore/src/protostream.rs`, new, 381 lines, 5 Rust tests).** `min_stream_tokens` (`(chunks − 1) × chunk_tokens + 2` in 64-bit math; 1 chunk or less gives 2), `pick_stream`, `pick_readable_stream`, `is_checkpoint_stream`, `saved_stream_index`, `skipped_unreadable`, `skipped_unreadable_note`, `offset_error`, `short_stream_error`, `stream_mismatch_error`, `unreadable_stream_error` and `continue_hint`. `protoformat.rs` (498 lines, was 487) adds `group_long` (`%,d` for a Long on the same `group_digits` helper; the grouping test covers Long values).
- **Bridge and Kotlin.** 84 → 96 JNI exports: 12 new `nativeProto*` functions (`nativeProtoMinStreamTokens`, `nativeProtoPickStream`, `nativeProtoPickReadableStream`, `nativeProtoSavedStreamIndex`, `nativeProtoSkippedUnreadable` (returns an `int[]`), `nativeProtoSkippedUnreadableNote`, `nativeProtoIsCheckpointStream`, `nativeProtoOffsetError`, `nativeProtoShortStreamError`, `nativeProtoStreamMismatchError`, `nativeProtoUnreadableStreamError`, `nativeProtoContinueHint`) and `long[]` / `boolean[]` / `int[]` helpers (`bridge.rs`, 1,068 lines, was 880). `CoreNative.kt` (640 lines, was 551) adds 12 fail-safe `proto*` wrappers (the Kotlin rules for the choice functions, `""` for the text functions; `protoContinueHint` turns a null count into a `hasCount` flag). `PrototypeFormat.kt` (411 lines, was 442) delegates; the Kotlin stream rules and texts are removed; `offsetError`, `shortStreamError` and `streamMismatchError` turn an empty core text into null.
- **Tests (`CoreStreamTest`, 4 tests).** The oracle is the replaced Kotlin code: `minStreamTokensAndPickStreamMatchTheReplacedKotlinRules` (including `Int.MIN_VALUE` / `Int.MAX_VALUE` chunks and chunk sizes), `readableAndSavedStreamChoiceMatchTheReplacedKotlinRules` (length mismatches, recorded SHA-256 against the recorded name, name-only sidecars), `skippedUnreadableListAndNoteMatchTheReplacedKotlinRules` (negative and past-the-end choices), `refusalTextsMatchTheReplacedKotlinRules` (offset, short, mismatch, unreadable and hint texts; `Long.MIN_VALUE` / `Long.MAX_VALUE` and negative counts grouped like Java `%,d`; blank, NBSP and space names; the wrapper's null for an empty core text). `PrototypeTextTest` (64 tests) passes unchanged through the core.
- **Checks.** Rust 78 passed on Windows (79 on Unix hosts); build 545: BUILD SUCCESSFUL in 4m 17s, 0 warnings, 222 tests in 30 classes; APK 12,604,945 B `12dcbd683cedf666a9409a4bc3aab77caeda372f1223eaa21f776ec2b193c628`, versionCode 99, `libima_core.so` 753,616 / 844,736 B (96 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** the v1.49.13 release APK (versionCode 99) was installed with `adb install -r` over the v1.49.12 app (versionCode 98) on its data (5 history entries, checkpoint proto_1227_125546, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.12 launch check at 13:39:21 downloaded v1.49.13 (`Update v1.49.13 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 13:45:46 and 13:45:51 served the cached APK (`Update v1.49.13 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.13 launch check at 13:46:04 and Check now at 13:47:20 showed `Installed: v1.49.13 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.13 (latest release: v1.49.13).`; Hardware card: `Computed by the Rust core: ima_core 0.19.0 (Rust).`; the saved v1.49.12 result card shown by the v1.49.13 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; the automatic-prototype Continue hint (core `continue_hint`) read `Fresh: reset the session to the same deterministic weights before training. Continue (latest valid checkpoint): load proto_1227_125546 (512 tokens trained) first, then train the selected budget on the next part of the token stream` before the run and named `proto_1227_134902` after it; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 151 s → checkpoint `proto_1227_134902` (512 tokens, 3.69 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (6 runs)` and report `RUN HISTORY (newest first, 6 runs)` (4,738 characters, 81 lines) with the new `#1  12-27 13:51 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.69 tok/s · proto_1227_134902 · loss masked to 11,262 ids` first and the earlier entries `#2`–`#5` after it in the report (`#1`–`#6` on the Dashboard card); the short-stream, offset, mismatch and unreadable-stream refusal texts and the skipped-unreadable note did not occur in this run (host-tested only); the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- **Updater:** the v1.49.12 app's launch check at 13:39:21 downloaded v1.49.13 (`Update v1.49.13 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 13:45:46 and 13:45:51 served the cached APK (`Update v1.49.13 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the installed v1.49.13 app reported `Up to date: v1.49.13 (latest release: v1.49.13).` at its launch check (`Last check: 2026-12-27 13:46:04`) and at Check now (`Last check: 2026-12-27 13:47:20`); the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the stored JSON formats and the engine interface are unchanged. Rollback = revert the commits; the JNI surface returns to 84 exports (`ima_core` 0.18.0).

## v1.49.12 — 2026-12-27

**Rust core migration step 4j: the rate, budget and label rules and texts of the automatic prototype run in the Rust core (new `appcore/src/protoformat.rs`), and the arm mask note (`protoeval.rs::arm_mask_note`) joins step 4i. `ima_core` 0.18.0, 84 JNI exports (16 new `nativeProto*` functions + `nativeEvalArmMaskNote`); new `CoreProtoTest` (3 tests). Behaviour, stored data and formats are unchanged.**

- **Core (`appcore/src/protoformat.rs`, new, 487 lines, 5 Rust tests).** `normalize_scale`, `rate_label`, `rate_note`, `rate_choice_label`, `rate_arm_label`, `rate_choice_index`, `budget_name`, `budget_learn_scale`, `budget_label`, `custom_label`, `clamp_custom_chunks`, `train_more_label`, `budget_pref_key`, `budget_pref_index`, `custom_chunks_from_typed`, `fmt_eta` and `group_int` (moved from `protoeval.rs`, `pub(crate)`, shared with `ids_from_label`); constants `SCALE_MIN` / `SCALE_MAX`, `CUSTOM_CHUNKS_MIN` / `CUSTOM_CHUNKS_MAX`, `RATE_CHOICES`, `AUTO_BUDGETS`, `BUDGET_PREF_KEYS`. `protoeval.rs` (364 lines, 5 tests) adds `arm_mask_note` (the arm row's mask note) and makes `object_of` reusable; `jsonfields.rs` untouched.
- **Bridge and Kotlin.** 67 → 84 JNI exports: 16 new `nativeProto*` functions (`nativeProtoRateScale`, `nativeProtoRateLabel`, `nativeProtoRateNote`, `nativeProtoRateChoiceLabel`, `nativeProtoRateArmLabel`, `nativeProtoRateChoiceIndex`, `nativeProtoBudgetName`, `nativeProtoBudgetScale`, `nativeProtoBudgetLabel`, `nativeProtoCustomLabel`, `nativeProtoClampCustomChunks`, `nativeProtoTrainMoreLabel`, `nativeProtoBudgetPrefKey`, `nativeProtoBudgetPrefIndex`, `nativeProtoCustomChunksFromTyped`, `nativeProtoFmtEta`) and `nativeEvalArmMaskNote(armJson)` (`bridge.rs`, 880 lines). `CoreNative.kt` (551 lines) gains 16 fail-safe `proto*` wrappers (fallbacks: 1.0 for the two scales, 0 for `protoRateChoiceIndex`, the Kotlin Custom limits for `protoClampCustomChunks`, `"quick"` for `protoBudgetPrefKey`, -1 for `protoBudgetPrefIndex`, clamped `lastValid` for `protoCustomChunksFromTyped`, "" for the text functions) and `evalArmMaskNote`. `PrototypeFormat.kt` (442 lines) delegates `normalizeScale`, `rateLabel`, `rateNote`, `rateChoiceLabel`, `rateArmLabel`, `rateChoiceIndex`, `armMaskNote`, `autoBudgetLabel` (`budgetLabel`), `autoBudgetName`, `autoLearnScale` (`protoBudgetScale`), `clampCustomChunks`, `autoCustomLabel` (`customLabel`), `trainMoreLabel`, `budgetPrefKey`, `budgetPrefIndex`, `customChunksFromTyped`, `fmtEta`; `SCALE_MIN` / `SCALE_MAX` are removed from Kotlin; `AUTO_BUDGET_PREF_KEYS` is built with `budgetPrefKey`; `autoBudget` stays a list lookup; `f3` and `pct` stay Kotlin (platform Formatter tie rounding), `floats` stays Kotlin (`JSONArray` accessor).
- **Tests (`CoreProtoTest`, 3 tests).** `specTablesMatchTheCoreRules`: `RATE_CHOICES`, `AUTO_BUDGETS`, `AUTO_BUDGET_PREF_KEYS`, the Custom budget limits and the engine rate range 0.0625..16 agree with the core rules (a tie keeps the earlier offer). `rateLabelMatchesBigDecimalForTheEngineRange`: `rateLabel`, `rateNote`, `rateChoiceLabel` and `rateArmLabel` equal a `BigDecimal` oracle on 28 scales inside and outside the range. `customChunksFromTypedMatchesKotlinParsing`: core equals the replaced Kotlin parsing on 43 texts × 7 last-valid values, plus null typed text and Unicode digits. `PrototypeTextTest` (64 tests) passes unchanged through the core.
- **Checks.** Rust 73 passed on Windows (74 on Unix hosts); build 544: BUILD SUCCESSFUL in 2m 4s, 0 warnings, 218 tests in 29 classes; APK 12,585,277 B `3036940e5e3422cab0b44fc71acbc3f6047ee8d85a4ac2bb45d4d4b56c200473`, versionCode 98, `libima_core.so` 731,712 / 818,792 B (84 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** the v1.49.12 release APK (versionCode 98) was installed with `adb install -r` over the v1.49.11 app (versionCode 97) on its data (4 history entries, checkpoint proto_1227_121250); the v1.49.11 launch check at 12:51:17 downloaded v1.49.12 (`Update v1.49.12 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 12:52:05 and 12:52:15 served the cached APK (`Update v1.49.12 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.12 launch check at 12:52:46 and Check now at 12:54:04 showed `Installed: v1.49.12 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.12 (latest release: v1.49.12).`; Hardware card: `Computed by the Rust core: ima_core 0.18.0 (Rust).`; the saved v1.49.11 result card shown by the v1.49.12 app carried `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 167 s → checkpoint `proto_1227_125546` (512 tokens, 3.44 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (5 runs)` and report `RUN HISTORY (newest first, 5 runs)` with the new `#1  12-27 12:58 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.44 tok/s · proto_1227_125546 · loss masked to 11,262 ids` first and the earlier `#2`–`#5` entries after it; the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.
- **Updater:** the v1.49.11 app's launch check at 12:51:17 downloaded v1.49.12 (`Update v1.49.12 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 12:52:05 and 12:52:15 served the cached APK (`Update v1.49.12 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the installed v1.49.12 app reported `Up to date: v1.49.12 (latest release: v1.49.12).` at its launch check (`Last check: 2026-12-27 12:52:46`) and at Check now (`Last check: 2026-12-27 12:54:04`); the updater code is unchanged since v1.49.10
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the stored JSON formats and the engine interface are unchanged. Rollback = revert the commits; the JNI surface returns to 67 exports (`ima_core` 0.17.0).

## v1.49.11 — 2026-12-27

**Audit follow-up to v1.49.10: the held-out reference value crosses the JNI bridge as a JNI `double` (exact IEEE-754) and the label as a string, the reference rule reads its fields once, the `protoeval.rs` module header states only decisions, `jsonfields.rs` lists `protoeval.rs` as a consumer, and `CoreEvalTest` locks the Kotlin spec constants to the core rules and compares the `ln` text with `Math.log` for every id 2..256,000. `ima_core` 0.17.0, 67 JNI exports (`nativeEvalReferenceValue` + `nativeEvalReferenceLabel` replace `nativeEvalReference`). Behaviour, stored data and formats are unchanged.**

- **Core (`appcore/src/protoeval.rs`, 334 lines, was 338).** `eval_reference` is replaced by `eval_reference_value(result_json) -> f64` and `eval_reference_label(result_json) -> String`, both from the one rule `reference()`; the redundant `has("evalUniformNll")` check is removed (`opt_double(o, "evalUniformNll", -1.0)` already returns the fallback for a missing key). The module header points to the function docs and keeps only the decisions: the constants mirror the Kotlin spec values and are locked by `CoreEvalTest`; number text stays Kotlin because tie rounding of `%.3f` / `%.2f` belongs to the platform Formatter; JSON input is strict `serde_json` (`JSONObject.toString()` writes it). `jsonfields.rs` header: `protoeval.rs` added to the consumer list (comment only).
- **Bridge and Kotlin.** 66 → 67 JNI exports: `nativeEvalReference(resultJson)` (`String[2]` of `f64` bit text and label) is replaced by `nativeEvalReferenceValue(resultJson): jdouble` and `nativeEvalReferenceLabel(resultJson): jstring`; `CoreNative.evalReference` calls both under `runCatching` (`CoreNative.kt`, 456 lines; the `toLongOrNull()` / `Double.fromBits` decoding is gone). `PrototypeFormat.unseenSummary` is unchanged in behaviour (466 lines).
- **Tests (`CoreEvalTest`, 7 tests, was 6).** New `specConstantsMatchTheCoreRules`: `VOCAB_SIZE`, `MASK_MIN`, `VOCAB_LABEL` and `UNIFORM_NLL` agree with the core rules (including the exact bits of `evalReference("{}")`). `uniformReferenceFormatsLikeMathLogForEveryId`: the `%.3f` text of the core value equals `String.format("%.3f", Math.log(id))` for every id 2..256,000 (was 561 sampled ids), with `evalIdsFromLabel` checks every 4096 ids. The parity tests against the replaced Kotlin rules are unchanged.
- **Checks.** Rust 67 passed on Windows (68 on Unix hosts); build 543: BUILD SUCCESSFUL in 2m 34s, 0 Kotlin warnings, 215 tests in 28 classes (`CoreEvalTest` 7, 4.0 s); APK 12,570,701 B `ed36c695eb598488766a682e17f862517c25d80653c506782e5f3194f3b157ca`, versionCode 97, `libima_core.so` 718,560 / 804,192 B (67 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** the v1.49.11 release APK (versionCode 97) was installed with `adb install -r` over the v1.49.10 app (versionCode 96) on its data (3 history entries, checkpoint proto_1227_113436); the v1.49.11 launch check at 12:10:15 and Check now at 12:11:07 showed `Installed: v1.49.11 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.11 (latest release: v1.49.11).`; Hardware card: `Computed by the Rust core: ima_core 0.17.0 (Rust).`; the saved v1.49.10 result card shown by the v1.49.11 app carried the core rules `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 161 s → checkpoint `proto_1227_121250` (512 tokens, 3.48 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (4 runs)` and report `RUN HISTORY (newest first, 4 runs)` with the new `#1  12-27 12:15 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.48 tok/s · proto_1227_121250 · loss masked to 11,262 ids` first and the earlier `#2`–`#4` entries after it; no am_anr or am_crash entry for com.iqmax.ima, but the crash buffer held two `uiautomator` FATAL entries (PID 3542 at 12:02:40 and PID 5659 at 12:06:30) from diagnostic dumps made by hand that collided with the automation, which also lost the Settings screen of the v1.49.10 app after its first open, so the v1.49.10 app's own update flow to v1.49.11 was not captured in a UI dump this round; a retry pass was blocked because Android refuses a version downgrade (`INSTALL_FAILED_VERSION_DOWNGRADE` on `adb install -r -d` and on reinstall after `pm uninstall -k`), and the v1.49.11 reinstall over the kept data showed the 4 history entries intact; the updater's download and cached-APK branches were therefore not exercised on the device in v1.49.11 — their code is unchanged since v1.49.10, where the device run covered them.
- **Updater:** the installed v1.49.11 app reported `Up to date: v1.49.11 (latest release: v1.49.11).` at its launch check (`Last check: 2026-12-27 12:10:15`) and at Check now (`Last check: 2026-12-27 12:11:07`); the v1.49.10 app's launch-check download of v1.49.11 and its cached-APK checks were not captured in a UI dump this round (the automation lost the Settings screen after its first open), and a retry pass was blocked because Android refuses a version downgrade (`INSTALL_FAILED_VERSION_DOWNGRADE` on `adb install -r -d` and on reinstall after `pm uninstall -k`); the updater code is unchanged since v1.49.10, whose device run exercised the download and cached-APK branches.
- **Audit notes (v1.49.11, docs-only follow-up; the APK and tag are unchanged).** `docs/RUST_MIGRATION.md` wrongly said the v1.49.10 app found and downloaded v1.49.11 and served the cached APK twice; it now states the recorded result (up to date at 12:10:15 and 12:11:07, saved result detail through the core, fourth history entry; the v1.49.10 app's update download and cached-APK checks were not captured this round). The missing colon before the emulator text in `RUST_MIGRATION.md`, the Device checks sentence of the release body and the TESTING Not exercised list are fixed. Accepted for a later core pass: `CoreNative.evalReference` makes two JNI calls per call (each parses the result JSON once; the pair is not atomic; fold into one export if the bridge is touched again); the spec constants stay in Kotlin and Rust, locked by `specConstantsMatchTheCoreRules`.
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the stored JSON formats and the engine interface are unchanged. Rollback = revert the commits; the JNI surface returns to 66 exports (`ima_core` 0.16.0).

## v1.49.10 — 2026-12-27

**Rust core migration step 4i: the mask and evaluation rules of the automatic prototype live in the core (`appcore/src/protoeval.rs`): the vocabulary mask rule, the label text and its parsing, the org.json mask reads and the held-out reference choice. Seven new JNI functions (`ima_core` 0.16.0, 66 exports). `unseenSummary` keeps its number text in Kotlin `String.format`, because tie rounding of `%.3f` / `%.2f` belongs to the platform formatter. Stored data and formats are unchanged; the release APK installs over v1.49.9.**

- **Core module (`appcore/src/protoeval.rs`, 338 lines, new).** `normalize_mask(mask)` (2..256,000 is a mask, else 0), `vocab_mask(vocab_size, min_vocab)` (above the minimum and below 256,000, else 0), `vocab_label(mask)` ("256,000" for mask 0, else Java `%,d` grouping), `ids_from_label(label)` (commas and spaces removed, Kotlin `String.trim()` set, digits like `Char.isDigit()` of the 36 BMP `Nd` blocks, `Int` range, then the mask rule; an astral digit is not a digit), `loss_mask(result_json)` (`optInt("vocabLossMask", 0)` through the mask rule), `eval_mask(eval_json)` (`optBoolean("ok", false)` then `optInt("vocabMaskHi", 0)`) and `eval_reference(result_json)` (a valid label gives ln ids and its label text; else a stored `evalUniformNll` within 5e-4 of ln 256,000 gives the full head; else a positive stored NLL alone gives a value with no ln suffix; else the full head) returning `[uniform f64 bits as decimal text, ln label]`. It reuses the org.json readers of `jsonfields.rs`, the Kotlin trim set of `hf.rs` and the Unicode digit table of `netupdate.rs` (`nd_digit` is now `pub(crate)`). Four new Rust tests.
- **Why the number text stays Kotlin.** A host probe showed JDK 21 `String.format("%.3f", 1.0005)` gives `1.001` (it rounds the shortest decimal text), while older JDK and Android libcore Formatter code rounds the binary value (`1.000`). A Rust formatter would have to pick one, so the platform `Formatter` keeps that text and the core returns the exact reference value bits.
- **Bridge and Kotlin.** Seven JNI exports (`nativeEvalNormalizeMask`, `nativeEvalVocabMask`, `nativeEvalVocabLabel`, `nativeEvalIdsFromLabel`, `nativeEvalLossMask`, `nativeEvalMask`, `nativeEvalReference` = `String[2]`; 59 → 66 functions); `CoreNative.eval*` fail-safe wrappers (`CoreNative.kt`, 453 lines); `PrototypeFormat.normalizeMask`, `lossMask`, `vocabMask`, `evalMask`, `vocabLabel` and `idsFromLabel` delegate to the core (`PrototypeFormat.kt`, 466 lines), and `unseenSummary` takes the reference pair from `CoreNative.evalReference` and formats the line with `String.format(Locale.US, …)` as before. The constants `VOCAB_SIZE`, `MASK_MIN`, `VOCAB_LABEL` and `UNIFORM_NLL` stay Kotlin (spec values).
- **Tests.** New `CoreEvalTest` (6 tests): mask rules against the replaced Kotlin rule, labels, `idsFromLabel` against the replaced Kotlin rule for all 65,536 BMP characters plus 33 fixed labels (Arabic-Indic, fullwidth, Devanagari, astral digit, NBSP / tab / NEL), org.json mask reads, the reference choice on 20 result shapes, and the uniform reference's `%.3f` text against `Math.log` on 561 ids. 214 host JVM tests in 28 classes, 0 failed; 67 Rust tests on Windows (68 on Unix hosts).
- **Checks.** Build 542: BUILD SUCCESSFUL in 1m 57s, 0 Kotlin warnings; APK 12,571,193 B `0af31f3b4ac62858371705e2ca192b77792cd9471611015cc9b3fad2743b9aa4`, versionCode 96, `libima_core.so` 716,248 / 802,336 B (66 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** v1.49.9 (versionCode 95) installed with its data; with v1.49.10 published, the v1.49.9 app's launch check at 11:29:27 found v1.49.10 and auto-downloaded the APK (`Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.10 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 11:31:18 and 11:31:24 showed `Update v1.49.10 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.7 s and 2.6 s with no download: the cached-APK branch of the v1.49.9 app (`cachedApkDecision` with `{ cachedSha256(cached) }` and core `sha256File`; the first device run of `cachedApkDecision`); `adb install -r` of the v1.49.10 release APK over v1.49.9 (versionCode 96); the v1.49.10 launch check at 11:31:38 and Check now at 11:32:57: `Installed: v1.49.10 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.10 (latest release: v1.49.10).`; Hardware card: `Computed by the Rust core: ima_core 0.16.0 (Rust).`; the saved v1.49.9 result card, shown by the v1.49.10 app through the core rules: `loss masked to 11,262 of 256,000 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` (the same unseen line in the report); fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 150 s → checkpoint `proto_1227_113436` (512 tokens, 3.76 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (3 runs)` and report `RUN HISTORY (newest first, 3 runs)` with the new `#1  12-27 11:37 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.76 tok/s · proto_1227_113436 · loss masked to 11,262 ids` first and the earlier `#2` and `#3` entries after it; crash buffer 0 lines (no am_anr or am_crash entry for com.iqmax.ima).
- **Updater:** the installed v1.49.9 app found and downloaded v1.49.10 from the published release (`Last check: 2026-12-27 11:29:27`), then served the cached APK twice through `cachedApkDecision` with the core hash (`Last check: 2026-12-27 11:31:18` and `2026-12-27 11:31:24`) — the first device run of `cachedApkDecision`; the installed v1.49.10 app reported `Up to date: v1.49.10 (latest release: v1.49.10).` (`Last check: 2026-12-27 11:31:38` and `2026-12-27 11:32:57`).
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the stored JSON formats and the engine interface are unchanged. Rollback = revert the commits; the JNI surface returns to 59 exports (`ima_core` 0.15.0).

## v1.49.9 — 2026-12-27

**Audit follow-up to v1.49.8: the cached update APK decision is one pure call with a lazy hash (`cachedApkDecision`, host-tested), one private size rule serves all cache helpers, the test-only `PrototypeStore.historyEntry` wrapper is removed, and the `jsonfields.rs` docs describe `opt_double` in one place. The release APK installs over v1.49.8 and runs the same core (`ima_core` 0.15.0, 59 JNI functions).**

- **Cached-APK decision (`UpdateCache.kt`, 66 lines).** New `cachedApkDecision(cachedSize, assetSize, assetSha, sha: () -> String?)`: calls the hash lambda at most once, only when `cachedApkNeedsHash` says the hash can decide (release digest listed and cached size usable), then returns the `cachedApkHit` code. `Updates.check` calls `cachedApkDecision(cachedLen, assetSize, assetSha256) { cachedSha256(cached) }`, so the line that the v1.49.8 audit found covered only by inspection is now pure and host-tested. One private `cachedSizeMatches(cachedSize, assetSize)` is shared by `cachedApkHit`, `cachedApkNeedsHash` and `cachedApkDecision` (the guard was written twice since v1.49.8).
- **Dead wrapper removed (`PrototypeStore.kt`, 131 lines).** `PrototypeStore.historyEntry` had only test callers and its `finishedAt` parameter was a fallback time. It is removed; `PrototypeTextTest` builds the history entry through a private test helper that calls `CoreNative.historyEntry` (same `JSONException` text on a non-finite number). Production history calls (`loadHistory` → `historySeed`, `appendHistory` → `historyAppend`) are unchanged.
- **Core docs (`appcore/src/jsonfields.rs`, 465 lines).** The module header describes `opt_double` in four lines and points to the function docs; the detailed rules, examples and the hex-float difference stay at `opt_double` / `string_to_number_f64`. Comment-only change: `ima_core` stays 0.15.0, 59 JNI functions; the rebuilt Android libraries have the same sizes (709,208 / 794,216 B) and differ from v1.49.8 in 9 bytes only: the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical).
- **Tests.** `UpdateCacheTest` 9 tests (new `decisionHashesOnlyWhenTheHashCanDecide` with a counting lambda, new `decisionFollowsTheHashOutcome`: explicit expected-hit table); 208 host JVM tests in 27 classes, 0 failed; 63 Rust tests on Windows (64 on Unix hosts).
- **Checks.** Rust 63 passed; build 541: BUILD SUCCESSFUL in 2m 32s, 0 Kotlin warnings, 208 tests in 27 classes; APK 12,562,977 B `35cc734c7f4c1cb9a0515b67e6320493fa691275332ab601da4619bbbc689897`, versionCode 95, `libima_core.so` 709,208 / 794,216 B (59 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** v1.49.8 (versionCode 94) installed with its data; with v1.49.9 published, the v1.49.8 app's launch check at 10:34:57 found v1.49.9 and auto-downloaded the APK (`Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.9 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 10:36:10 and 10:36:16 showed `Update v1.49.9 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.9 s and 2.3 s with no download: the cached-APK branch of the v1.49.8 app (`cachedApkNeedsHash` + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.9 release APK over v1.49.8 (versionCode 95); launch check at 10:36:29 and Check now at 10:37:46: `Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.9 (latest release: v1.49.9).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 148 s → checkpoint `proto_1227_103855` (512 tokens, 3.87 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (2 runs)` and report `RUN HISTORY (newest first, 2 runs)` with the new `#1  12-27 10:41 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.87 tok/s · proto_1227_103855 · loss masked to 11,262 ids` first and the earlier `#2  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` second (the history file grew from one entry to two through the core `historyAppend`); crash buffer 0 lines.
- **Updater:** the installed v1.49.8 app found and downloaded v1.49.9 from the published release, then served the cached APK twice through its cached-APK rule; the installed v1.49.9 app reported `Up to date: v1.49.9 (latest release: v1.49.9).`
- **Audit notes (v1.49.9).** The 9 differing library bytes are the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical), not a build id; the module bullet is four lines, not three. `UpdateCacheTest.decisionFollowsTheHashOutcome` now uses an explicit expected-hit table that also asserts the number of hash readings (test-only, no main-source change: the release APK is unchanged; `./gradlew --no-daemon :app:testDebugUnitTest` rerun → BUILD SUCCESSFUL in 43s, 208 tests in 27 classes, 0 failed, 0 warnings; tests 27 files / 4437 lines). `cachedApkHit` is public for tests only (production reaches it through `cachedApkDecision`; candidate for `internal` in the next source release). The release body lists the v1.49.9 cached-APK branch (`cachedApkDecision`) as host-tested only; the emulator paragraph repeats in six docs.
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and the JNI surface (`ima_core` 0.15.0, 59 exports) are unchanged. Rollback = revert the commits.

## v1.49.8 — 2026-12-27

**Rust core migration step 4h: the run-history rules of the automatic prototype (`PrototypeStore.historyEntry`, the first-use seeding and the append rule) move to the core (`appcore/src/protohistory.rs`); the shared org.json readers gain `optDouble`; the cached update APK rule gets named hit codes and one owner for the hash decision; the device run shows the installed v1.49.7 app downloading v1.49.8, then serving it from the cache through its own cached-APK rule, then v1.49.8 reporting up to date and writing its run history through the core.**

- **Core (`protohistory.rs`, new, 275 lines; `ima_core` 0.15.0).** `entry_json(result_json, fallback_time)`: a history entry of 13 fields read with the org.json readers (`time` = `optLong("finishedAt", fallback)`, `budgetChunks`/`vocabLossMask` = `optInt(..., 0)`, `resumedTokens`/`trainedTokens` = `optLong(..., 0)`, `loss`/`lossNext`/`top1Acc`/`evalNll` = `optDouble(..., -1.0)`, `tokensPerSec` = `optDouble(..., 0.0)`, `startWeights`/`resumedFrom`/`checkpoint` = `optString(..., "")`); a non-finite double returns None (Kotlin throws `JSONException("JSON does not allow non-finite numbers.")`, like the old `JSONObject.put`). `append_json(old, result_json, now)`: new entry first, then the first 11 old entries unchanged (`MAX = 12`). `seed_json(result_json)`: one entry only when `status` is `"ready"`, `time` = `optLong("finishedAt", optLong("time", 0))`. Keys are written in alphabetical order (serde map; readers use names); a double reads back as a `BigDecimal` in org.json with the same values.
- **Shared readers (`jsonfields.rs`, 469 lines).** New `opt_double` = org.json 20240303 `optDouble` (number → f64; string → `stringToNumber`: first character an ASCII digit or `-`; decimal notation → Java `BigDecimal(String)` when the syntax fits and the exponent is in −2,147,483,647..=2,147,483,648, else Java `Double.valueOf` with a finite result and up to one trailing `d`/`f`/`D`/`F` and spaces ≤ U+0020; integer notation → leading-zero rule, digits only); other values give the fallback. Deliberate difference: a hexadecimal float string such as `"0x1.8p1"` (read by org.json through `Double.valueOf` as 3.0) gives the fallback.
- **Kotlin (`PrototypeStore.kt`, `CoreNative.kt`).** `historyEntry`/`loadHistory`/`appendHistory` go through `CoreNative.historyEntry/historySeed/historyAppend`; `HISTORY_MAX` is removed from Kotlin (now `protohistory::MAX`); 3 new JNI functions, 59 exports. One difference in an unreachable case: a saved ready result with a non-finite number now seeds nothing (before, `loadHistory` threw there and its callers showed an empty list).
- **v1.49.7 audit cleanups.** `UpdateCache.kt`: named codes `CACHE_MISS` = 0, `CACHE_SIZE_VERIFIED` = 1, `CACHE_SHA256_VERIFIED` = 2 and `cachedApkNeedsHash(cachedSize, assetSize, assetSha)`; `Updates.check` uses it (`hit != CACHE_MISS`); `UpdateCacheTest` 7 tests. `UpdateVersionTest`: short JNI smoke asserts + new `multiDigitInputsMatchKotlinToIntOrNull` (22 pairs, astral digit); 6 tests. `netupdate.rs` comments name `trimMatchesKotlinStringTrimForEveryBmpChar`.
- **Tests.** New `CoreHistoryTest` (8 tests); `UpdateCacheTest` 7; `UpdateVersionTest` 6; 206 JVM tests in 27 classes; 63 Rust tests on Windows (64 on Unix hosts).
- **Checks.** Rust 63 passed; build 540 (first run: `JSONObject.keySet()` not in the test classpath → `names()`; second run: `CoreHistoryTest` compared `JSONObject`s with `equals` → field-by-field compare; third run: BUILD SUCCESSFUL in 45 s, 0 Kotlin warnings, 206 tests in 27 classes); APK 12,562,573 B `8caf017ae1acf22e98d52c88481512225be69f0d469ab7382bc8d94038b516a4`, versionCode 94, `libima_core.so` 709,208 / 794,216 B (59 exports each); engine and tokenizer unchanged.
- **Emulator (main AVD, API 37):** v1.49.7 (versionCode 93) installed; with v1.49.8 published, the v1.49.7 app's launch check at 09:36:26 found v1.49.8 and auto-downloaded the APK (`Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.8 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 09:45:22 and 09:45:27 showed `Update v1.49.8 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.4 s each with no download: the cached-APK branch of the v1.49.7 app (its inline size guard + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.8 release APK over v1.49.7 (versionCode 94); launch check at 09:45:49 and Check now at 09:46:55: `Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.8 (latest release: v1.49.8).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Custom 16 run on fresh AVD data (no token stream or vocabulary yet: from input.txt (Trelis/tiny-shakespeare) the run built vocabulary 11,262 tokens and stream auto_1227_094921.tokens with 480,812 tokens): READY in 84 s → checkpoint `proto_1227_094922` (256 tokens, EMA 14.693, next 9.364, top-1 1.6%, eval 8.602, 3.79 tok/s); Dashboard card `RUN HISTORY — newest first (1 run)` and report dialog `RUN HISTORY (newest first, 1 run)` with the same entry `#1  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` (the history entry built and appended through the core; the seed path was not reached, no saved result existed before the run); crash buffer 0 lines.
- **Updater:** the installed v1.49.7 app found and downloaded v1.49.8 from the published release (`Last check: 2026-12-27 09:36:26`), then served the cached APK twice through its own cached-APK rule (`Last check: 2026-12-27 09:45:22` and `2026-12-27 09:45:27`); the installed v1.49.8 app reported `Up to date: v1.49.8 (latest release: v1.49.8).` (`Last check: 2026-12-27 09:46:55`).
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the engine interface and `prototype.json` / `manual_check.json` are unchanged; the JNI surface grows by 3 functions (59 exports); `prototype_history.json` written by v1.49.8 is read by v1.49.7 with the same values. Rollback = revert the commit.

## v1.49.7 — 2026-12-27

**Audit follow-up to v1.49.6: the version rule in the Rust core matches Kotlin exactly (`String.trim()` with NBSP, `toIntOrNull()` Unicode digits), the cached update APK reuse rule is a pure helper with host tests, and the device run shows the installed v1.49.6 app updating to v1.49.7 through the core compare and the core cached hash.** VersionCode 93. `ima_core` 0.14.0, 56 JNI exports (unchanged). No engine, model, tokenizer or storage change.

- **Core (`netupdate.rs`, 202 lines).** Trim = Kotlin `String.trim()` (`Char.isWhitespace` = Java `Character.isWhitespace || isSpaceChar`): 28 characters — U+0009–U+000D, U+001C–U+001F, U+0020, U+00A0 (NBSP), U+1680, U+2000–U+200A, U+2028, U+2029, U+202F, U+205F, U+3000; U+0085, U+180E and U+FEFF are kept (v1.49.6 kept NBSP and trimmed U+0085). Dot parts parse like Kotlin `toIntOrNull()`: an optional single leading `+`/`-`, then decimal digits of any BMP Unicode Nd block (36 blocks: Arabic-Indic, Devanagari, fullwidth and 33 more); a supplementary-plane digit counts as non-numeric (Kotlin reads UTF-16 chars); a non-numeric part or a value outside the Int range is 0. New Rust tests `trim_matches_kotlin_string_trim` and `parts_parse_like_kotlin_to_int_or_null`; 56 Rust tests on Windows (57 on Unix hosts).
- **Cached APK rule (`UpdateCache.kt`, new).** `cachedApkHit(cachedSize, assetSize, cachedSha, assetSha)`: 2 = size and SHA-256 match, 1 = size only (release lists no digest), 0 = cache miss (no cached file, wrong size, hash missing or different); `cachedApkVerified(hit)`: `SHA-256 verified` / `size verified` / empty. `Updates.check` uses them; the cached hash still comes from `CoreNative.sha256File` and is computed only when the release lists a digest and the size matches. With no release digest an unreadable cached file with the right size now shows `size verified`; before v1.49.7 the hash was always computed, so an unreadable cache failed the whole check.
- **Tests.** New `UpdateCacheTest` (6 tests); new `UpdateVersionTest.trimMatchesKotlinStringTrimForEveryBmpChar` (core `versionNewer` against the replaced Kotlin rule for all 65,536 BMP characters, before and after the numbers; it found 720 differences from the ASCII-only digit parse). 196 JVM tests in 26 classes.
- **Checks.** Rust 56 passed; build 539 (first run failed the new parity test; after the digit rule was extended: 45 s rerun, 0 Kotlin warnings, 196 tests); APK 12,548,397 B `29fcb28d…ad50747`, versionCode 93, `libima_core.so` 692,328 / 774,336 B (56 exports each).
- **Emulator (main AVD, API 37; v1.49.6 installed, then v1.49.7):** v1.49.6 (versionCode 92) installed; with v1.49.7 published, the v1.49.6 app's launch check at 08:39:08 compared 1.49.7 with 1.49.6 in its core (true), auto-downloaded the APK and showed `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.7 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now at 08:41:19 showed the same ready text in 2.6 s with no download: the cached-APK branch, hash from `CoreNative.sha256File` in the core; Hardware card in v1.49.6: `ima_core 0.13.0 (Rust).`; `adb install -r` of the v1.49.7 release APK over v1.49.6 (versionCode 93), Check now at 08:43:38: `Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.7 (latest release: v1.49.7).`; Hardware card: `Computed by the Rust core: ima_core 0.14.0 (Rust).`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off; crash buffer 0 lines.
- **Updater:** the installed v1.49.6 app found and downloaded v1.49.7 from the published release (`Last check: 2026-12-27 08:39:08`); the installed v1.49.7 app reported `Up to date: v1.49.7 (latest release: v1.49.7).` (`Last check: 2026-12-27 08:43:38`).
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats, the JNI surface and the engine interface are unchanged. Rollback = revert the commit.

## v1.49.6 — 2026-12-27

**Rust core migration step 4g: the update version comparison and the Datasets network-error text are built in the core (`appcore/src/netupdate.rs`), and the update APK file hash comes from the core `sha256File`.** VersionCode 92. `ima_core` 0.13.0, 56 JNI exports. No engine, model, tokenizer or storage change.

- **Core (`netupdate.rs`, new, 116 lines).** `version_newer(remote, local)` follows the `Updates.isNewer` rule (trim, one leading `v`, then one leading `V`, cut at the first `-`, then the first `+`, numeric dot parts as 32-bit numbers, a missing or non-numeric part counts as 0, equal is not newer). `net_error(kind, message)` returns `NET_ERROR_TEXT` (`network unavailable (no connection or timeout)`) for kind 1 (unknown host), 2 (socket error) and 3 (socket timeout), otherwise the message. 4 new Rust tests (54 on Windows, 55 on Unix hosts).
- **JNI.** `nativeVersionNewer(remote, local)` → boolean, `nativeNetError(kind, message)` → string; 56 exports (was 54, v1.45.0).
- **Kotlin.** `CoreNative.versionNewer` (fail-safe false) and `CoreNative.netError` (fail-safe message); `NetError.text(e)` classifies the exception (1 `UnknownHostException`, 2 `SocketException`, 3 `SocketTimeoutException`, else 0) and asks the core; `Updates.isNewer` calls the new top-level `versionNewer` in `UpdateVersion.kt`; `Updates.sha256Hex` (a `MessageDigest` copy of the core hash) is replaced by `cachedSha256(f)` over `CoreNative.sha256File`, and an unreadable cached APK is now a cache miss (the check succeeds and offers the download again; before, a read error failed the whole update check).
- **Tests.** New `UpdateVersionTest` (4 tests: core version compare plus the core network kinds through JNI); `NetErrorTest` (2 tests) unchanged and now passing through the core. 189 JVM tests in 25 classes.
- **Checks.** Rust 54 passed; build 538 (2m 31s, 0 Kotlin warnings, 189 tests); APK 12,545,861 B `76c41e1a…fee408`, versionCode 92, `libima_core.so` 692,168 / 774,640 B (56 exports each).
- **Emulator, release APK over v1.49.5 data (main AVD):** versionCode 92 / 1.49.6; fresh Custom 1 chunk → READY 20 s → `proto_1227_074544` (16 tokens, 3.08 tok/s, 6,640 ms/chunk, EMA 13.866; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); System checks card `Computed by the Rust core: ima_core 0.13.0 (Rust).`; Settings → Check now before the release was published: `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.6 (latest release: v1.49.5).` / `Last check: 2026-12-27 07:47:58`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off, reset to Quick/fresh; crash buffer 0 lines.
- **Emulator, v1.49.6 app after `adb install -r` over v1.49.5 (main AVD):** Check now → `Up to date: v1.49.6 (latest release: v1.49.6).` (equal versions: the core compare returns false on the device); reset to Quick/fresh; crash buffer 0 lines.
- **Update path (published v1.49.6, main AVD), run by the v1.49.5 app:** the platform refuses a release-APK downgrade (`-d` is debuggable-only), so the app was uninstalled (this removed the test AVD's app data) and v1.49.5 installed fresh. That v1.49.5 app (old Kotlin code) ran the flow: first launch 07:56:53 `Installed: v1.49.5 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.6 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now again 07:56:58 the same text in 2.4 s with no download (cached APK). The v1.49.6 `cachedSha256` path and the newer-release (true) branch of the core compare were not exercised on the device.
- **Audit note (same day).** The first version of the v1.49.6 notes attributed that device run to the core; it ran in the v1.49.5 app and is corrected here and in the release body. The audit also found that the core trim predicate differs from Kotlin `trim()` for NBSP, U+001C–U+001F and U+0085 (fix planned for v1.49.7) and that the cache-miss branch has no host test.
- **Compatibility.** Stored data, settings keys, checkpoint and stream formats and the engine interface are unchanged. A checkpoint written by v1.49.6 loads in v1.49.5 and earlier. Rollback = revert the commit (54 exports).

## v1.49.5 — 2026-12-27

**Follow-up to v1.49.4: stop when streams exist but none can be read, name skipped streams in the short-stream refusal, move the stream-selection rules into pure helpers with host tests.** VersionCode 91. No engine, model, storage, JNI or Rust change.

- **No readable stream + no raw file.** When streams exist, none can be read, and no raw file exists, a fresh run now stops with `PrototypeFormat.unreadableStreamError(newest stream name)` instead of downloading the default dataset under the "No data yet" label. The default dataset is downloaded only when there is no stream at all (and no raw file). This corrects the v1.49.4 fallback wording and closes the only new unexercised branch of that release.
- **Short-stream refusal names skipped streams.** When a fresh run skipped unreadable streams and the fallback is a readable stream that is too short for the budget, the error text ends `Skipped unreadable streams: <names>.`
- **Pure helpers with host tests.** `PrototypeFormat.savedStreamIndex(names, shas, savedSha, savedName)` (a candidate with the checkpoint's SHA-256 wins; otherwise a candidate with the recorded name whose SHA-256 is empty is the checkpoint's unreadable own stream, so the run stops with the unreadable-stream error naming it; a recorded name alone matches by name), `skippedUnreadable(tokens, readable, need, chosen)` and `skippedUnreadableNote(names)`. `findTokenStream` uses them and probes candidates one by one (open/close; no read) until the first readable stream that fills the budget, so streams after it are not probed. `buildChecks` uses the note helper.
- **Tests.** New `savedStreamIndexTakesTheRecordedStream` and `skippedUnreadableListsNewerUnreadableFittingStreams` (64 tests in `PrototypeTextTest`, 185 JVM tests in 24 classes). The first build run failed `savedStreamIndexTakesTheRecordedStream` on one wrong expectation (two candidate lines did not match the intended "no SHA-256 match" data); the test data was corrected, the source was not changed.
- **Docs.** Fixed the duplicated lead-in text of the v1.49.4 emulator lines in README, CHANGELOG, DEVELOPMENT_LOG, TESTING and PROJECT_STATUS, and added the v1.49.4 correction note in CHANGELOG.
- **Checks.** Host JVM 185 tests in 24 classes, 0 failed. Build 537: the first run compiled the code with 0 Kotlin warnings and failed one new test on a wrong test expectation (source unchanged; the test was corrected); rerun: BUILD SUCCESSFUL in 59 s, 0 Kotlin warnings (`grep -c '^w: '` = 0), 185 tests; debug build 34 s, 0 warnings. Rust unchanged (50 passed on Windows, 51 on Unix hosts). APK 12,542,417 B `e0cdd57b…9ea51898`, versionCode 91, cert unchanged; packaged `libima_core.so` 688,008 / 770,216 B. Debug-build emulator checks (same source): versionCode 91 / 1.49.5 `install -r` over the debug v1.49.4 build's data; all three `files/tokenized` streams chmod 000 and `files/imported/tiny.txt` moved out, fresh Custom 1 → ERROR `The token stream auto_1227_062141.tokens cannot be read (no read permission, or the file or document is missing). …` (newest stream), no new checkpoint; readable 2-token `zz_short.tokens` plus the three unreadable 163-token streams and no raw file, fresh Custom 2 → ERROR `The token stream zz_short.tokens has only 2 tokens left from token 0; the 2-chunk budget needs at least 18 tokens. Pick another token stream or checkpoint, or use a larger dataset. Skipped unreadable streams: auto_1227_062141.tokens, zz_check_1494.tokens, auto_1227_050340.tokens.`; streams restored to 644, `zz_short.tokens` removed, raw file back → fresh Custom 1 READY 23 s, `proto_1227_065957`, card `token stream auto_1227_062141.tokens · 163 tokens` (no skipped note); reset Quick/fresh; crash buffer 0 lines. Release APK over v1.49.4 data: versionCode 91 / 1.49.5; Custom 1 chunk, Continue from `proto_1227_063715` (304 tokens) → READY 25 s → `proto_1227_071208` (320 tokens, starts at token 304, 2.08 tok/s, 9,982 ms/chunk, EMA 15.324); card `✓ data: token stream input.txt_74793.tokens · 480,812 tokens` (no skipped note); reset to Quick/fresh; crash buffer 0 lines (one System UI ANR "Close app" on cold boot). Release id `499684726`.

## v1.49.4 — 2026-12-27

**A fresh run skips an unreadable token stream and falls back instead of stopping.** VersionCode 90. No engine, model, storage, JNI or Rust change.

- **Fresh-run fallback.** `AutoPrototype.findTokenStream` now probes each candidate stream with a cheap open/close check (`canRead`: `FileInputStream` for an internal file, `openFileDescriptor(uri, "r")` for a SAF document; no token is read) and picks with the new pure helper `PrototypeFormat.pickReadableStream(tokens, readable, need)`: the newest readable stream that can fill the budget. A fresh run whose newest fitting stream cannot be read now takes an older readable stream that fits, else falls back to a raw file (tokenized), else to the default dataset, instead of stopping with the unreadable-stream error. `newestTokenStream` (the short-stream refusal path) also skips unreadable streams, so with no readable stream and no raw file the run downloads and tokenizes the default dataset.
- **Recorded, not silent.** The skipped stream names go into the result (`unreadableStreams`) and the run card's data line shows `· skipped unreadable: <names>`.
- **Continued run.** A continued run still takes the checkpoint's recorded stream. Since v1.49.4 a stream that carries the recorded name but cannot be hashed is still taken, so the run stops with `PrototypeFormat.unreadableStreamError(name)` naming it; before, such a stream could lose the size-based pick to a newer readable stream and end in the different-stream refusal instead.
- **Tests.** New `PrototypeTextTest.pickReadableStreamSkipsUnreadableStreams` (62 tests in the class, 183 JVM tests in 24 classes).
- **Checks.** Host JVM 183 tests in 24 classes, 0 failed. Build 536: the first run compiled the code with 0 Kotlin warnings and failed one new test on a wrong test expectation (source unchanged; the test was corrected); the rerun: BUILD SUCCESSFUL in 57 s, 0 Kotlin warnings (`grep -c '^w: '` = 0), 183 tests; debug build 34 s, 0 warnings. Rust unchanged (50 passed on Windows, 51 on Unix hosts). APK 12,541,153 B `a0fc51d3…ab822d64`, versionCode 90, cert unchanged; packaged `libima_core.so` 688,008 / 770,216 B. Debug-build emulator checks (same source, versionCode 90 / 1.49.4, `install -r` over the earlier debug build's data): `files/tokenized` held `auto_1227_050340.tokens` (652 B, 163 tokens) and a newer copy `zz_check_1494.tokens` made unreadable (`chmod 000`). Fresh Custom 1 chunk: READY in 20 s using the older readable `auto_1227_050340.tokens` (163 tokens, internal; 3.18 tok/s, 6,175 ms/chunk, EMA 10.312, next-token 6.701; vocabulary 357 reused; checkpoint `proto_1227_062037`), card data line `token stream auto_1227_050340.tokens · 163 tokens · skipped unreadable: zz_check_1494.tokens`. Both streams `chmod 000`: fresh run tokenized the raw `tiny.txt` into `auto_1227_062141.tokens` (163 tokens) → READY in 24 s (3.49 tok/s, 6,192 ms/chunk, EMA 10.312, next-token 6.701; checkpoint `proto_1227_062142`), data line `token stream auto_1227_062141.tokens · 163 tokens · skipped unreadable: zz_check_1494.tokens, auto_1227_050340.tokens`. Continued run with the recorded stream `auto_1227_062141.tokens` `chmod 000` while two readable streams fit: Continue → ERROR `Last automatic run failed: The token stream auto_1227_062141.tokens cannot be read (no read permission, or the file or document is missing). The run cannot train on it: restore read access, tokenize the file again, or pick another stream.` (it did not switch to another stream). `chmod 644` → Continue READY in 26 s → `proto_1227_062728` (`continued from proto_1227_062142 (16 tokens trained before this run)`, `starts at token 16`, 3.44 tok/s, 5,563 ms/chunk, EMA 10.475, next-token 6.177), data line without a skipped note. 0 crash lines. Release APK (main AVD, versionCode 90 / 1.49.4, installed over v1.49.3 data): Custom 1 chunk, Continue from `proto_1227_060325` (288 tokens trained) → READY in 27 s → `proto_1227_063715` (304 tokens, `starts at token 288`, 2.75 tok/s, 7,321 ms/chunk, EMA 15.104, next-token 9.235; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok), data line without a skipped note; spinners reset to Quick / fresh weights; crash buffer 0 lines (cold boot on the slow AVD showed a System UI ANR dialog, dismissed with "Close app"). Release id `499650046`.

- **Correction (v1.49.5).** The fallback wording above said "else to the default dataset … with no readable stream and no raw file the run downloads and tokenizes the default dataset". That path was not exercised in v1.49.4; v1.49.5 replaces it: with streams but none readable and no raw file, a fresh run stops with the unreadable-stream error naming the newest stream. The default dataset is downloaded only when there is no stream at all.

## v1.49.3 — 2026-12-27

**Follow-up to v1.49.2: fix the one Kotlin compiler warning it left (a dead null check), correct the v1.49.2 "0 warnings" record, update the stale README install block.** VersionCode 89. No behaviour change; engine, model, storage, JNI and Rust unchanged.

- **Build 534 had one Kotlin warning, missed at the time.** `Auto.kt:192:13 Condition is always 'true'`: after the v1.49.2 check throws on a null stream identity, `if (streamId != null) res.put("streamSha256", …)`, `streamId?.bytes`, the byte-count fallback chain and `streamId?.sha256 ?: ""` in the stream-mismatch call were dead. The old warning check only matched `warning:` lines, not Kotlin's `w: ` lines; the check now counts `^w: ` (build 535: 0). The "0 warnings" statements in the v1.49.2 changelog entry, dev log, test record, README row, PROJECT_STATUS, commit message and release notes were wrong; the documents are corrected in place and the v1.49.2 release notes carry a correction line.
- **Change.** The hash result goes straight through: `(if (tk.file != null) StreamIdentity.hash(tk.file, tk.name) else StreamIdentity.hash(ctx, tk.uri!!, tk.name)) ?: throw RuntimeException(PrototypeFormat.unreadableStreamError(tk.name))`; then `streamId.bytes`, `res.put("streamSha256", streamId.sha256)` and `streamId.sha256` in the mismatch check. `AutoPrototype.train` takes a non-null `StreamIdentity` (the Engine API keeps `StreamIdentity? = null` for the Training tab, which records no identity).
- **README.** The install block still named `dist/IMA-Trainer-1.49.0.apk` (version 1.49.0, versionCode 86); it now names `dist/IMA-Trainer-1.49.3.apk` (version 1.49.3, versionCode 89).
- **TESTING.** The repeated "installed over v1.49.1 data" in the v1.49.2 release-APK line is removed.
- **Tests.** No test change (182 JVM tests in 24 classes; `PrototypeTextTest` 61).
- **Checks.** Host JVM 182 tests in 24 classes, 0 failed; build 535: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 2m 24s, 0 Kotlin warnings (`grep -c '^w: '` = 0, no `warning` lines), 182 tests; Rust unchanged (50 passed on Windows, 51 on Unix hosts); APK 12,539,357 B `a5ad0623…084c1348`, versionCode 89, cert unchanged; release APK emulator over v1.49.2 data: installed over v1.49.2 data (versionCode 89 / 1.49.3); Custom 1 chunk, Continue from `proto_1227_054155` (272 tokens trained) → READY in 23 s → `proto_1227_060325` (288 tokens, `starts at token 272`, 3.12 tok/s, 6,494 ms/chunk, EMA 14.311, next-token 8.460; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); spinners reset to Quick / fresh weights; crash buffer: 0 lines (cold boot on the slow AVD showed System UI and Pixel Launcher ANR dialogs, dismissed with "Close app"); release id `499617668`.

## v1.49.2 — 2026-12-27

**Unreadable token-stream error, and the last checkpoint/stream edge cases verified on a debuggable test build.** VersionCode 88. No engine, model, storage, JNI or Rust change.

- **Clear error when the token stream cannot be read.** `PrototypeFormat.unreadableStreamError(streamName)` returns `The token stream <name> cannot be read (no read permission, or the file or document is missing). The run cannot train on it: restore read access, tokenize the file again, or pick another stream.` (a blank name gives `The selected token stream`). `AutoPrototype.run` throws it right after the stream identity is computed when `StreamIdentity.hash` returns null. Before, the unknown identity was accepted, Continue loaded the checkpoint and the native trainer failed with `open failed: EACCES (Permission denied)`, and the failed start left an empty checkpoint directory that stayed as an INCOMPLETE card. Now no checkpoint is loaded and no run directory is made; a fresh run that selects an unreadable stream stops with the same message.
- **Priority 4 done (device edge cases, debuggable test build).** On the API 37 emulator with the debug APK (`application-debuggable`, same source) and `run-as`: a fresh Custom 1-chunk run from `tiny.txt` (vocabulary 357 tokens, stream `auto_1227_050340.tokens` 163 tokens, checkpoint `proto_1227_050341`) → valid `stream.json` shown on the Checkpoints card (`stream: auto_1227_050340.tokens · 1ed1021fab05… · 163 tokens`) and the Continue hint includes the stream-mismatch clause. Corrupted `stream.json` → card `stream: not recorded`, hint without the clause, Continue accepted → READY in 25 s (`starts at token 16`, new checkpoint with a valid sidecar). Oversized `stream.json` (valid JSON padded to 4,348 bytes, cap 4,096) → `stream: not recorded`, Continue accepted → READY in 19 s. Unreadable stream (`chmod 000` of the recorded `.tokens`): the card still shows the recorded stream; the old flow accepted the unknown identity and failed with `open failed: EACCES (Permission denied)` plus the empty `proto_1227_051154`; with this release's check the run ends at once with the new message naming the stream and makes no directory; `chmod 644` → Continue READY in 19 s (`starts at token 64`), checkpoint `proto_1227_052003` with a valid sidecar. 0 crash lines.
- **Tests.** New `PrototypeTextTest.unreadableStreamErrorNamesTheStream`; 61 tests in the class, 182 JVM tests in 24 classes.
- **Checks.** Host JVM 182 tests in 24 classes, 0 failed; build 534: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 2m 11s (one Kotlin compiler warning `Auto.kt:192:13 Condition is always 'true'`, missed by the warning check at the time; corrected in v1.49.3); Rust unchanged (`cargo test --release --offline --locked`: 50 passed on Windows, 51 on Unix hosts); APK 12,539,301 B `f85bf5b7…a698`, versionCode 88, cert unchanged; release APK emulator over v1.49.1 data: installed over v1.49.1 data (versionCode 88 / 1.49.2); Custom 1 chunk, Continue from `proto_1227_040716` (256 tokens trained) → READY in 26 s → `proto_1227_054155` (272 tokens, `starts at token 256`, 2.86 tok/s, 7,512 ms/chunk, EMA 14.936, next-token 8.721; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); spinners reset to Quick / fresh weights; crash buffer: 1 `uiautomator` FATAL (`UiAutomationService already registered`, overlapping dumps while a System UI ANR dialog was up on the slow AVD), no app crash lines; release id `499597351`, asset `IMA-Trainer-1.49.2.apk`.

## v1.49.1 — 2026-12-27

**Audit follow-up to v1.49.0: an unknown budget key falls back to the old index, signed and Unicode digit strings clamp consistently, the Train more label no longer triggers a checkpoint scan, and the Custom field has one writer.** VersionCode 87. No engine, model, storage, JNI or Rust change; the settings keys are unchanged from v1.49.0.

- **Unknown budget key.** `PrototypeFormat.budgetPrefIndex(key)` returns −1 for a null or unknown key (v1.49.0 returned 0 = Quick); `PrototypePrefs.budget` then falls back to the old index key `proto_budget` (clamped 0..3), so a key written by a newer version after a downgrade keeps the saved choice. Test renamed `budgetPrefKeysAreStableAndUnknownKeysGiveMinusOne`.
- **Consistent clamp.** `customChunksFromTyped` accepts a leading `+` and Unicode digits in the overflow branch, like `toLongOrNull` (`+99999999999999999999` → 4,096, `+16` → 16, `١٢٣` → 123; negative overflow → 1; other text → last valid).
- **No checkpoint scan while typing.** The chunk count is removed from the `hintKey` that gates `AutoPrototype.validCheckpoints`; the `Train more` label is built per tick from `currentBudgetChunks()` and set only when the text differs.
- **One writer.** `DashboardScreen.applyCustomChunks(c)` clamps, saves and updates the info line; the text watcher and `normalizeCustomEdit()` both call it.
- **Checks.** Host JVM 181 tests in 24 classes, 0 failed (`PrototypeTextTest` 60 tests); build 533: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 2m 42s, 0 warnings; Rust unchanged (`cargo test --release --offline --locked`: 50 passed on Windows, 51 on Unix hosts); APK 12,539,069 B `d8b2e47c…5fb1`, versionCode 87, cert unchanged; emulator (v1.49.1 over v1.49.0 data; crash buffer cleared): install Success, versionCode 87 / 1.49.1; Quick after upgrade (`Train more (continue, 32 chunks)`); Custom → field `16`, `Train more (continue, 16 chunks)`; typed `99999` → info 4,096, button `4,096 chunks`; Enter key on the field (`keyevent 66`, editor action) → field `4096`; emulator System UI ANR during the next step (host load, not the app), reboot, state kept (Custom, field `4096`); typed `0` + focus loss → field `1`, button `1 chunk`; typed `16` + focus loss → field `16`, button `Train more (continue, 16 chunks)`; tab switch and restart kept Custom 16; spinner Quick → `Train more (continue, 32 chunks)`; 0 app crash lines; updater before `latest release: v1.49.0` (stored 04:44:12), attempt 0 (04:47:21) still v1.49.0 (lag), attempt 1 (04:47:47) `latest release: v1.49.1`; release id `499544226`, asset `IMA-Trainer-1.49.1.apk`.

## v1.49.0 — 2026-12-27

**Dashboard budget polish: the budget choice is saved as a stable key, the Custom number field is clamped when editing ends, and the Train more button names its chunk count.** VersionCode 86. No engine, model, storage, JNI or Rust change; one added settings key `proto_budget_key` (the old index key is still written, so older versions and downgrades keep working).

- **Stable budget key.** `PrototypeFormat.AUTO_BUDGET_PREF_KEYS` = `quick`, `standard`, `long`, `custom`; `budgetPrefKey(index)` and `budgetPrefIndex(key)` (unknown or null → Quick, 0; −1 and fallback to the old index since v1.49.1). `PrototypePrefs.setBudget` writes the key `proto_budget_key` next to the old index `proto_budget`; `budget()` reads the key when present and falls back to the old index (an install from v1.47.0–v1.48.0). A future preset inserted before Custom cannot turn a saved Custom choice into that preset.
- **Custom field clamp when editing ends.** `PrototypeFormat.customChunksFromTyped(typed, lastValid)`: the typed number clamped to 1..4,096 (a digit string above `Long.MAX_VALUE` gives 4,096, a negative one below `Long.MIN_VALUE` gives 1); empty, blank or non-numeric text gives the last valid count (clamped). `DashboardScreen.normalizeCustomEdit()` runs on focus loss and on the editor action, writes the clamped count into the field, saves it and updates the info line; the text watcher now also clamps a digit string that overflows `Int` (before, it kept the old valid count until Start).
- **Train more names the budget.** `PrototypeFormat.trainMoreLabel(chunks)`: `Train more (continue, 16 chunks)`, `1 chunk` (singular), `4,096 chunks` (grouped with `Locale.US`); the button text is set at build and refreshed with the budget (`refreshAuto`). `currentBudgetChunks()` reads the budget without touching the field (v1.49.1: the label is compared and set per tick and the chunk count is not in the refresh key).
- **Tests.** `PrototypeTextTest` 57 → 60 tests: `budgetPrefKeysAreStableAndUnknownKeysGiveQuick` (renamed `…GiveMinusOne` in v1.49.1), `customFieldAfterEditClampsAndKeepsLastValidOnNonNumbers`, `trainMoreLabelNamesTheBudgetChunks`. 181 JVM tests in 24 classes.
- **Checks.** Host JVM 181 tests in 24 classes, 0 failed (`PrototypeTextTest` 60 tests; 3 new); build 532: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 8m 13s, 0 warnings (the first run failed the new `Long.MAX_VALUE`+1 assert; the helper was fixed; the passing run waited ~6 min in `CoreHashTest` on a 32 MB temp write while the host had ~150 MB free memory with the emulator open); Rust unchanged (`cargo test --release --offline --locked`: 50 passed on Windows, 51 on Unix hosts); APK 12,539,125 B `9a5cf6f1…ae95`, versionCode 86, cert unchanged; emulator (v1.49.0 over v1.48.0 data): old int index read (Custom, 9 chunks), typed `99999` → field `4096` after focus loss, cleared field → `4096`, typed `0` → `1` / `1 chunk`, `16` → `Train more (continue, 16 chunks)`, tab switch and restart kept Custom 16, fresh Custom 16 run READY in 82 s with 7/7 checks ✓, history once; 0 crash lines.

## v1.48.0 — 2026-12-27

**Checkpoint-aware stream choice and raw fallback: a continued run takes the token stream its checkpoint recorded when it is present, and a run with no fitting stream falls back to an existing raw file (tokenize) instead of refusing.** VersionCode 85. No engine, model, storage, prefs format, JNI or Rust change.

- **Checkpoint-aware stream choice.** New `PrototypeFormat.isCheckpointStream(candSha, candName, savedSha, savedName)`: the same SHA-256 when the checkpoint recorded a SHA-256, else the same name when it recorded a name, else false. `AutoPrototype.findTokenStream(ctx, needTokens, saved: StreamIdentity? = null)` tries the checkpoint's stream first (`streamSha` hashes candidates newest first) and returns it when present, whether or not it fits the budget (a too-short recorded stream is then refused by name); otherwise the newest stream that fits (v1.47.1 rule).
- **Continue resolves its checkpoint at the data step.** New `AutoPrototype.continueCheckpoint(ctx, fromCheckpoint)` returns the named valid checkpoint or the latest valid one, or throws the existing no-valid-checkpoint error before any data work. Step 4 uses the resolved checkpoint (`contInfo`).
- **No-fit fallback to raw.** `PrototypeFormat.pickStream` now returns −1 when no stream fits (before, the newest stream was the fallback); `findTokenStream` then returns null, and the data step reuses an existing raw file (`findRaw`) and tokenizes it, recording `dataSource` = raw name and `tokenReused: false`. When no raw file exists either and a vocabulary is loaded, `newestTokenStream(ctx)` reuses the newest stream so the short-stream refusal still names it and its token counts; with no vocabulary the run downloads the default dataset as before.
- **Shared stream list.** `StreamFile(src, modified, tokens, isSaf)` and `tokenStreams(ctx)` (newest first: `lastModified`, then microSD first on a tie) are used by `findTokenStream`, `newestTokenStream` and `continueCheckpoint`; `newestTokenStream` replaces `pickStream`'s old index-0 fallback.
- **Tests.** `PrototypeTextTest` 56 → 57 tests: the `pickStream` none-fits cases now expect −1; new `continuedRunPrefersTheCheckpointStream` covers `isCheckpointStream` (SHA match under another name, different SHA and name, name-only record, empty record). 178 JVM tests in 24 classes.
- **Checks.** Host JVM 178 tests in 24 classes, 0 failed (`PrototypeTextTest` 57 tests; new `continuedRunPrefersTheCheckpointStream`; pickStream none-fits cases now expect −1); build 531: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 9m 41s, 0 warnings; Rust unchanged (`cargo test --release --offline --locked`: 50 passed on Windows, 51 on Unix hosts); APK 12,536,585 B `095c916f…f906`, versionCode 85, cert unchanged; emulator (v1.48.0 over v1.47.2 data): continued run READY in 84 s on the checkpoint stream (SHA match), fresh run READY in 80 s on the internal `test.csv_95402.tokens`, 7/7 checks each; fresh AVD: second run with no fitting stream fell back to raw `tiny.txt` and tokenized it (`auto_1227_032707.tokens`, 163 tokens), short-stream refusal; 0 crash lines.

## v1.47.2 — 2026-12-27

**Helper and stream-choice polish from the v1.47.1 audit: overflow-safe `minStreamTokens`, an explicit tie sort key, the orphaned doc comment removed and the README walkthrough corrected.** VersionCode 84. No behavior change expected on the device; no engine, model, storage, prefs format, JNI or Rust change.

- **`PrototypeFormat.minStreamTokens` computes in `Long`.** `(chunks.toLong() - 1).coerceAtLeast(0) * chunkTokens + 2`; before, `(chunks - 1)` was computed in `Int`, so `Int.MIN_VALUE` wrapped to a huge need. Not reachable from the UI (chunks are clamped 1..4,096), but the function is public. The orphaned doc comment of the old `shortStreamError` that sat above the `minStreamTokens` doc comment is removed; the remaining comment names the Long math.
- **Explicit tie rule in `AutoPrototype.findTokenStream`.** Candidates sort with `compareByDescending { it.modified }.thenBy { if (it.isSaf) 0 else 1 }` instead of relying on sort stability and the append order, so "microSD first on a tie" no longer depends on loop order.
- **README walkthrough.** Step (1) of the Automatic prototype walkthrough now describes the budget-aware stream rule (newest stream that fits; a newer too-short stream is skipped; when none fits, the newest stream is reused and the short-stream check refuses) instead of "microSD first, then internal".
- **Tests.** `PrototypeTextTest` stays 56 tests: two asserts added to `automaticStreamChoiceSkipsTooShortNewestStreams` (`minStreamTokens(Int.MIN_VALUE, 16)` = 2, `minStreamTokens(Int.MAX_VALUE, 16)` = 34,359,738,338). 177 JVM tests in 24 classes.
- **Checks.** Host JVM 177 tests in 24 classes, 0 failed (`PrototypeTextTest` 56, two new asserts: `Int.MIN_VALUE` → 2, `Int.MAX_VALUE` → 34,359,738,338); build 530: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 3m 15s, 0 warnings; Rust unchanged (50 tests on Windows, 51 on Unix); APK 12,535,385 B `284dbeace85ad69cee3c3ac099f8e30d9e11d9975b6790489d893677a939e779`, versionCode 84, cert unchanged; emulator (v1.47.2 over v1.47.1 data): install Success, versionCode 84 / 1.47.2; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made a new newest stream `[microSD] probe_short.txt_56952.tokens (324 B · ~81 tokens)` (2 s); Dashboard spinner at Quick, picked `Custom budget (set chunks below)` (field `16`), info `Custom: 16 chunks × 16 tokens (256 tokens)` (no rate note, ×1.0), `Start` (fresh weights) → RUNNING at 8 s → READY at 127 s: `budget: 16 chunks`, `data: input.txt_32010.tokens`, `token stream: input.txt_32010.tokens (480,812 tokens, microSD)` (the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 2.62 tok/s · 6324 ms/chunk · loss masked to 11,262 of 256,000 ids` (no `learning rate ×0.5` note), `loss: EMA 14.693 · next-token 9.364 · MTP 6.749` (same values as the v1.47.1 run: deterministic), top-1 1.6%, `unseen: NLL 8.602 (12.41 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_023218`, 7/7 checks ✓ (`training: 16 / 16 chunks`), `vs previous run (16 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.86 tok/s`; history `#1  12-27 02:34 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 2.62 tok/s · proto_1227_023218 · loss masked to 11,262 ids` (count once; #2 is the 02:10 16-chunk run); report dialog `Automatic prototype report` 6,068-char body, 103 lines (`app: 1.47.2 (versionCode 84) · package com.iqmax.ima`, `budget: 16 chunks`, no rate line, training line without rate note); spinner set back to Quick; 0 crash lines.

## v1.47.1 — 2026-12-27

**Automatic stream choice that fits the budget, plus v1.47.0 documentation corrections.** VersionCode 83. No engine, model, storage, prefs format, JNI or Rust change; the run result format is unchanged.

- **The automatic run skips token streams that are too short.** `AutoPrototype.findTokenStream(ctx, needTokens)` now merges the internal and microSD (SAF) `.tokens` streams (positive length; tokens = bytes / 4), sorts them newest first (`lastModified`, microSD first on a tie) and calls `PrototypeFormat.pickStream(tokens, need)`, where `need = PrototypeFormat.minStreamTokens(maxChunks, 16)` = (chunks − 1) × 16 + 2. `pickStream` returns the newest stream that has at least `need` tokens; when none has enough it returns the newest stream, so the existing short-stream refusal still names it and its counts. `minStreamTokens` is the one owner of the need, also used by `PrototypeFormat.shortStreamError`. Before v1.47.1 only the newest stream was used, so a newer 86-token probe stream refused a 136-chunk run although a 480,812-token stream was present. Custom budgets (1–4,096 chunks) make this common.
- **v1.47.0 documentation corrections.** The doubled history count is named as since v1.15.0 (when `formatHistory` got the fallback name that already held the count; the host test pinned it since v1.16.0). The naming rule is qualified: a custom count that equals a preset keeps that preset's name (naming is by chunk count: 32 Quick, 128 Standard, 512 Long; other counts show `N chunks`). The v1.47.0 README measured row no longer repeats "installed over v1.46.1 data"; the status page drops repeated "0 crash lines" and the nested updater time; the features row fixes the `×1.0` note typo and the main prototype row lists Custom.
- **Tests.** `PrototypeTextTest` 55 → 56: `automaticStreamChoiceSkipsTooShortNewestStreams` covers `minStreamTokens` (1, 16, 32, 128, 136, 0 and 4,096 chunks), `pickStream` (newest fits, newest too short, one token short, exact fit, none fits → newest, the emulator 86-token stream vs 16 chunks, empty list); the custom budget test now also pins that custom counts equal to a preset (32, 128) use the preset name. 177 JVM tests in 24 classes, 0 failed.
- **Checks.** Host JVM 177 tests in 24 classes, 0 failed (`PrototypeTextTest` 56); focused `PrototypeTextTest` run BUILD SUCCESSFUL in 2m 17s; build 529: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 3m 23s, 0 warnings; Rust unchanged (50 tests on Windows, 51 on Unix); APK 12,534,665 B `1e1a395ebecf5e64a9a945286948b8486fe44e4eccfd43ab913a9cfa28942e2c`, versionCode 83, cert unchanged; emulator (v1.47.1 over v1.47.0 data): install Success, versionCode 83 / 1.47.1; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made a new newest stream `[microSD] probe_short.txt_87556.tokens (324 B · ~81 tokens)` (3 s); Dashboard spinner at Quick, picked `Custom budget (set chunks below)` (field `1`), typed `16` → info `Custom: 16 chunks × 16 tokens (256 tokens)` (no rate note, ×1.0), `Start` (fresh weights) → RUNNING at 8 s → READY at 93 s: `budget: 16 chunks`, `data: input.txt_32010.tokens`, `token stream: input.txt_32010.tokens (480,812 tokens, microSD)` (the newer 81-token stream was skipped; before v1.47.1 it was refused), `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.48 tok/s · 4684 ms/chunk · loss masked to 11,262 of 256,000 ids` (no `learning rate ×0.5` note), `loss: EMA 14.693 · next-token 9.364 · MTP 6.749`, top-1 1.6%, `unseen: NLL 8.602 (12.41 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_020929`, 7/7 checks ✓ (`training: 16 / 16 chunks`), `vs previous run (136 chunks): next-token loss +0.463 · loss EMA −0.316 · top-1 accuracy −4.5% · unseen NLL −0.224 · speed +0.75 tok/s`; history `#1  12-27 02:10 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 3.48 tok/s · proto_1227_020929 · loss masked to 11,262 ids` (count once; #2 is the 136-chunk run); report dialog `Automatic prototype report` 6,049-char body, 103 lines (`app: 1.47.1 (versionCode 83) · package com.iqmax.ima`, `budget: 16 chunks`, no rate line, training line without rate note); spinner set back to Quick; 0 crash lines.

## v1.47.0 — 2026-12-27

**Custom budget for the Automatic prototype: any 1–4,096 chunks (16–65,536 tokens), with the shared rate rule and a fixed history line for budgets without a preset name.** VersionCode 82. No engine, model, storage, prefs format, JNI or Rust change.

- **Custom budget entry.** The Dashboard budget spinner (owned by `PrototypeFormat.AUTO_BUDGETS`, three presets unchanged) gets a fourth entry, `Custom budget (set chunks below)`. When it is selected, a number field sets the chunk count: 1..4,096 chunks of 16 tokens (`PrototypeFormat.CUSTOM_CHUNKS_MIN`..`CUSTOM_CHUNKS_MAX`, default `CUSTOM_CHUNKS_DEFAULT` = 1,024). The field saves every valid number at once (`PrototypePrefs.customChunks`/`setCustomChunks`, key `proto_custom_chunks`); an empty or partial edit keeps the last valid count; on Start the clamped value (1..4,096) is written back into the field. An info line under the field shows `Custom: 136 chunks × 16 tokens (2,176 tokens) · learning rate ×0.5` via the new pure helper `PrototypeFormat.autoCustomLabel` and `PrototypeFormat.clampCustomChunks`; the presets show no field. `PrototypePrefs.budget` now accepts index 0..3 (Custom = `AUTO_BUDGETS.size`).
- **Rate rule shared with the presets.** A custom run reads its rate from `PrototypeFormat.autoLearnScale(maxChunks)` exactly like a preset: ×1.0 below 128 chunks (Quick's rate), ×0.5 from 128 chunks up (Standard/Long rate). The run stores it as `flipScale`; the info line, the report line and the Training session use the same value. `Start` and `Train more (continue, same budget)` both use the spinner budget (`DashboardScreen.budgetChunks()`), so a custom budget works for fresh and continued runs.
- **No preset name for custom counts.** A custom chunk count other than 32, 128 or 512 is not in `AUTO_BUDGETS`, so history, result detail (`budget: N chunks`), the report and the vs-previous line (`vs previous run (N chunks)`) name it `N chunks`; presets keep Quick/Standard/Long.
- **History line fix.** `PrototypeReport.formatHistory` printed the count twice for a run without a preset name (`64 chunks 64 chunks`) since v1.15.0; it now prints `64 chunks` (one `budgetText` value). The v1.16.0 host test that had pinned the doubled text is corrected.
- **Card text.** The Automatic prototype card description explains the Custom entry, the range and the rate rule, and says that a large custom run can take hours on the phone.
- **Tests.** `PrototypeTextTest` 54 → 55: `customBudgetLimitsLabelAndRateRule` covers the limits and clamp (0, negative, `Int.MIN_VALUE`, 4,097, `Int.MAX_VALUE`), the rate rule at 1, 24, 127, 128 and 4,096 chunks, the label with and without the rate note (including clamped input) and that custom counts keep `autoBudgetName` empty. 176 JVM tests in 24 classes, 0 failed.
- **Checks.** Build 528 (2m 42s, 0 warnings, 176 tests in 24 classes, `PrototypeTextTest` 55); Rust unchanged (50 tests on Windows, 51 on Unix); libraries 688,008 / 770,216 B (54 exports each); APK 12,532,897 B `4fddccd9…09bcb3`, versionCode 82; emulator: install over v1.46.1 data, Custom budget entry (info line, 128 → ×0.5, 0 → `1 chunks`, 5000 → `4096 chunks`, 24 → no note, tab switch kept Custom 24, Quick hid the row), Custom 136 refused on an 86-token stream, then READY in 805 s on a new 480,812-token stream (2,117 tokens of max 2,176, 2.73 tok/s, `learning rate ×0.5`, 7/7 checks, history `136 chunks` once, report 5,750-char body), 0 crash lines; updater before `latest release: v1.46.1`, after `v1.47.0`.

## v1.46.1 — 2026-12-27

**Audit fixes for the experiment report: arm configs in the report, exact run counts, one cap owner and a shared report header.** VersionCode 81. No engine, model, storage, prefs, JNI or Rust change; the v1.46.0 report format gains one optional line per arm.

- **Arm config lines.** `ExperimentReport.runBlock` prints `   config: <config>` under an arm's two metric lines when the arm saved its engine config (`Experiments.run` stores the config JSON of every finished arm: optimizer, switches, `flipScale`, `vocabMaskHi`); failed arms, no-data arms and an empty config string print no config line. A copied or shared report now records what each arm ran.
- **Counts match the blocks.** `body()` first collects the JSON object entries of `experiments/results.json`; non-object entries are skipped and count neither as runs nor toward the cap, and an array without objects reads `No recorded experiments. Run one on the Experiments tab first.`
- **One cap owner, shared header values.** `ExperimentReport.REPORT_MAX` (12) is now also used by the Experiments card list (was the literal `12`); `armSummary` was already shared. `report(ctx)` calls `Experiments.loadResults` directly (it is already fail-safe). New `ReportEnv.kt` (`app(ctx)`, `device()`) builds the `app:`/`device:` header values for `ExperimentReport.report` and `PrototypeReport.report`; the automatic prototype report text is unchanged and the header format stays in `ExperimentReport.header`.
- **Tests.** `ExperimentReportTest` 9 → 12 tests: saved config printed for a finished arm only, non-object arm entries skipped, non-object run entries not counted (empty result and 13-run cap cases). 175 JVM tests in 24 classes, 0 failed.
- **Docs.** `logs/results.json` corrected to `experiments/results.json` in `CHANGELOG.md` and `FEATURES.md`; the garbled Share sentence of the v1.46.0 entry fixed; README source list names `ExperimentDefs.kt`, `ExperimentForm.kt`, `ExperimentReport.kt` and `ReportEnv.kt`.
- **Checks.** Build 527 (5m 5s, 0 warnings, 175 tests in 24 classes, `ExperimentReportTest` 12); Rust unchanged (50 tests on Windows, 51 on Unix); libraries 688,008 / 770,216 B (54 exports each); APK 12,529,805 B `ea7c654d…c3253`, versionCode 81; emulator: install over v1.46.0 data, Experiments report dialog (8,661-character body, 4 runs, 12 arm lines, 12 `   config:` lines), `COPY` dismissed it, Dashboard report dialog still opens (6,409-character body), 0 crash lines.

## v1.46.0 — 2026-12-27

**Experiment report: view, copy and share the recorded experiment results.** The Experiments tab now has a `Report (view, copy, share)` button on the Recorded results card. It opens a selectable plain-text report of the saved runs (newest first, at most the newest 12 of the entries in `experiments/results.json`), with the same three actions as the automatic prototype report (Copy to clipboard, Share as text, Close). No engine, model, storage, prefs, JNI or Rust change; versionCode 80.

- **New `ExperimentReport.kt` (118 lines).** `report(ctx)` builds the header (`IMA Trainer — experiment report`, app version and package, device/Android/ABIs, generated time; same style as the automatic prototype report) and appends `body(results)`: the section title `RECORDED EXPERIMENTS (newest first, N runs)`, `newest 12 of N runs` when older runs exist, or `No recorded experiments. Run one on the Experiments tab first.` for an empty file. Each `runBlock` prints `#id title · time · status` (time through `CheckpointStore.fmtTime`), then `question:`, `error:` and `setup:` (chunks × tokens per chunk, files A/B; an empty side of the file pair reads `–`) when present, one `armSummary` per arm in saved order and `note:` when present. `armSummary` moved from `ExperimentsScreen` so the card row and the report share one formatter (empty arm `no data`, failed arm `error <text>`, else the two-line metrics block plus `PrototypeFormat.armMaskNote`). Missing fields print their defaults; nothing is invented.
- **Shared report dialog.** The Dashboard report dialog is now `MainActivity.textReportDialog(title, text, subject)` in `Ui.kt` (selectable mono text in a scroll view; `Copy` with the subject as clipboard label and toast `Report copied to clipboard`, `Share` through `Intent.createChooser` with `subject` as the share subject (`EXTRA_SUBJECT`) and chooser title, `Close`); the automatic prototype report and the experiment report both call it. The Dashboard dialog title, clipboard label, share subject and toast texts are unchanged (`DashboardScreen.kt` 571 → 542 lines).
- **Experiments screen.** The Recorded results card has the new button above the list; the list itself is unchanged apart from calling the shared `ExperimentReport.armSummary` (`ExperimentsScreen.kt` 306 → 252 lines, `java.util.Locale` import gone from the screen).
- **Tests.** New `ExperimentReportTest` (9 host tests): header lines, empty body, one/two-run bodies and newest-first order, the newest-12 cap with the older-run count, run block line order with a note-only (not-run) and an empty record, arm summary metrics/mask notes/no-data/error cases, and two-arm output. 172 JVM tests in 24 classes, 0 failed; 50 Rust tests on Windows (unchanged).
- **Checks.** Build 526 (3m 49s, 0 warnings, 172 tests in 24 classes, `ExperimentReportTest` 9); Rust unchanged (50 tests on Windows, 51 on Unix); libraries 688,008 / 770,216 B (54 exports each); APK 12,529,885 B `da6447a5…61561fc`, versionCode 80; emulator: install over v1.45.1 data, Experiments report dialog (`app: 1.46.0 (versionCode 80)`, 4 runs, 12 arm lines), `COPY` dismissed it, Dashboard report dialog still opens (6,409-character body), 0 crash lines.

## v1.45.1 — 2026-12-27

**Rust core cleanup (step 4f): shared org.json 20240303-compatible field readers in one crate module, and `streamidentity.rs` hardening.** `ima_core` 0.12.0, versionCode 79. No behavior change: the JNI surface (54 functions), stored JSON shapes, prefs keys, the sidecar format, the engine and the model specification are unchanged. The prefs glue (`PrefsJson` load/save, `PrototypePrefs` primitives) is now documented as staying Kotlin.

- **New `appcore/src/jsonfields.rs` (245 lines).** The generic field readers `opt_int` (`optInt`), `opt_long` (`optLong`), `opt_bool` (`optBoolean`) and `opt_string` (`optString`) moved from `forms.rs` and `hf.rs` into one module with no rule change; all callers import from there. `decimal_low_ex(text, string_value, bits)` became the const-generic `decimal_low::<BITS>(text, string_value)` (32 or 64 bits). 2 new host tests (`number_readers_follow_org_json`, `bool_and_string_readers_follow_org_json`).
- **Smaller feature modules.** `forms.rs` 1,230 → 1,068 lines; `hf.rs` 340 → 331 lines; the Rust core is 5,240 lines in 12 files. `forms.rs` behavior is unchanged (`CoreFormsTest` 8 tests; `hf.rs` tests unchanged).
- **`streamidentity.rs` cleanup (248 lines).** `to_json(&Identity)` takes the identity (so `Identity::tokens()` has a production caller), `VERSION`, `NAME_MAX` and `SHA_LEN` are private, the test helper builds a map without duplicate keys and the tests use `assert!`. New `duplicate_keys_keep_the_last_value` pins the documented rule (`{"version":2,…,SHA,"version":1}` is accepted, the reverse is not); the object-as-`name` case now pins the sorted-key text `{"a":2,"b":1}`. 4 Rust tests (was 3). No JNI change: `nativeStreamIdentityJson(name, bytes, sha256)` is the same.
- **Documentation.** `RUST_MIGRATION.md` closes the prefs-glue candidate as "Stays Kotlin" (SharedPreferences `getString`/`putString` and primitive `getInt`/`putInt` calls without JSON or rule logic) and lists the remaining candidates (`PrototypeFormat` text formatting, `PrototypeStore` history JSON, `NetError`, the `Update` hash). It also corrects the v1.45.0 library size note.
- **Checks.** Build 525 (5m 7s, 0 warnings, 163 tests); Rust 50 tests on Windows (51 on Unix); libraries 688,008 / 770,216 B (54 exports each); APK 12,525,469 B `d2b1bd28…1ebaa264`, versionCode 79; emulator: install over v1.45.0 data, `ima_core 0.12.0 (Rust)`, Checkpoints cards show the stream identity from the core (`stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` on two cards, `stream: not recorded` on three), 0 crash lines.

## v1.45.0 — 2026-12-27

**Rust core step 4e: token-stream sidecar `stream.json` (`StreamIdentity`) in the core.** `ima_core` 0.11.0, versionCode 78. No change to the model specification, weights, checkpoints, sidecar fields, dataset downloads, stored JSON shapes, prefs keys or the JNI names of earlier steps.

- **Rust core (`appcore/src/streamidentity.rs`, new, 226 lines).** The `org.json` code of `StreamIdentity.parse` and `StreamIdentity.toJson` (v1.19.0): `parse(text) -> Option<Identity>` (the text must be a JSON object with `version` 1 via `optInt`, `name` via `optString` non-empty and at most 200 UTF-16 units, `bytes` via `optLong` at least 0, `tokens` via `optLong` equal to `bytes / 4`, `sha256` via `optString` matching `[0-9a-f]{64}`; anything else is `None`, an unknown stream), `to_json(name, bytes, sha256) -> String` (version, name, bytes, tokens, sha256; fields written as given, no clamping), `fields` (`String[3]` = name, bytes decimal text, sha256). 3 Rust tests.
- **Shared 64-bit org.json reader (`appcore/src/forms.rs`).** The 32-bit BigDecimal reader `decimal_int_ex` is generalized to `decimal_low_ex(text, string_value, bits)` (32 or 64 bits); `opt_int` and the new `opt_long` share it, so `bytes` and `tokens` follow org.json 20240303 `optLong` exactly (`16.9` → 16, `"16"` → 16, `"04"` and `" 16 "` → default, `5000000000` → 5000000000, `1e30` → 5076944270305263616, `1e64` and `1e400` → 0, `9223372036854775808` → `i64::MIN`). Form behavior is unchanged (`CoreFormsTest` 8 tests pass).
- **JNI (`appcore/src/bridge.rs`, 54 exports, +2).** `nativeStreamIdentityParse(text) -> String[3]` (null when the text is not a valid version-1 identity) and `nativeStreamIdentityJson(name, bytes, sha256) -> String`.
- **Kotlin.** `CoreNative.kt` adds fail-safe wrappers `streamIdentityParse` (null on failure or a result that is not 3 fields) and `streamIdentityJson` (`""` on failure). `StreamIdentity.kt` (84 lines) keeps its data class, `short()`, `read`, `write` and the hash helpers (`hash(File)` is the Rust file hash since v1.36.0); `parse` and `toJson` now call the core. `org.json` is gone from the file. Callers are unchanged.
- **Tests.** `StreamIdentityTest` 7 tests: the 6 v1.19.0 tests are unchanged and now run through the host library; new `oddFieldTypesFollowTheCoreRules` (numeric strings and decimals for version/bytes/tokens, null and booleans, a non-string name taking its text, emoji counted as two UTF-16 units, a non-string sha256). 163 JVM tests in 23 classes.
- **Parity probe (temporary, not in the repo).** A Java translation of the old Kotlin code with org.json 20240303 against the new core through the host library: 60,048 parse checks (48 hand cases + 60,000 random bodies: valid and mistyped fields, numbers, numeric strings, exponents, wrapping 64-bit values, Unicode and 200/201-unit names) and 2,000 `toJson` checks (JSON objects compared), 0 differences; 1,818 parse checks accepted an identity.
- **No new benchmark.** The sidecar is read once per checkpoint shown; the step is for one core in Rust, not for speed.
- **Checks.** Build 524 (3m 28s, 0 warnings, 163 tests); Rust 47 tests on Windows (48 on Unix); libraries 686,544 / 770,400 B (54 exports each); APK 12,523,361 B `9f1c49e5…f01fc8`, versionCode 78; emulator: install over v1.44.0 data, `ima_core 0.11.0 (Rust)`, Checkpoints cards show the stream identity from the core (`stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` on two cards, `stream: not recorded` on two), 0 crash lines.

## v1.44.0 — 2026-12-27

**Rust core step 4d: spinner index restore (`RestoreIndex`) in the core.** `ima_core` 0.10.0, versionCode 77. No change to the model specification, weights, checkpoints, dataset downloads, stored JSON shapes, prefs keys or the JNI names of earlier steps.

- **Rust core (`appcore/src/restoreindex.rs`, new, 87 lines).** The rule of the Kotlin `restoreIndex` (v1.29.1): `restore_index(keys: &[String], prev_key: Option<&str>, prev_pos: i64) -> usize`. An empty list gives 0; the first key equal to `prev_key` wins in list order (`None` never searches, an empty key is a key); otherwise `prev_pos` clamped to `0..=len-1`. 3 Rust tests (44 Rust tests on Windows, 45 on Unix hosts).
- **JNI (`appcore/src/bridge.rs`, 52 exports, +1).** `nativeRestoreIndex(keys, prevKey, prevPos) -> Int` returns the index to select; a null `prevKey` skips the key search.
- **Kotlin.** `CoreNative.kt` adds the fail-safe wrapper `restoreIndex(keys, prevKey, prevPos)` (0 on failure or an out-of-range result). `RestoreIndex.kt` is a thin wrapper: `restoreIndex(items, key, prevKey, prevPos)` maps the items to their keys through `key` and delegates; the three callers (`TrainingScreen`, `VocabularyScreen`, `ExperimentsScreen`) are unchanged.
- **Tests.** `RestoreIndexTest` 7 tests: the 4 v1.29.1 tests are unchanged and now run through the host library, plus `duplicateAndEmptyKeysPickTheFirstMatch`, `extremePositionsAndSingleItemListsStayInRange` and `keysMatchExactlyAcrossUnicodeCaseAndDigits`. 162 JVM tests in 23 classes.
- **Parity probe.** Temporary Java translation of the old Kotlin rule against the core through the host library: 300,016 checks (16 hand cases + 300,000 random cases), 0 differences. Not in the repo.
- **No new benchmark.** The rule runs once per spinner rebuild over a few items; the step is for one core in Rust.
- **Checks.** Build 523 (3m 32s, 0 warnings, 162 tests); Rust 44 tests on Windows (45 on Unix); libraries 679,736 / 761,568 B (52 exports); APK 12,520,089 B `6d911c7e…f558974f`, versionCode 77; emulator: install over v1.43.1 data, subtitle `ima_core 0.10.0 (Rust)`, restored card intact, file row tag `· wikitext-2-v1/validation`, download finished `1/1 files verified → microSD (SDCARD)`, manifest labels from the core, token picker kept after `Rescan files`, 0 crash lines.

## v1.43.1 — 2026-12-27

**Audit fixes for v1.43.0: non-BMP glob literals, non-backtracking matcher, single entry point, docs.** `ima_core` 0.9.1, versionCode 76. No change to the model specification, weights, checkpoints, dataset downloads, stored JSON shapes, prefs keys or JNI names (51 exports unchanged).

- **Non-BMP glob literals (`appcore/src/configsplit.rs`).** A literal non-BMP character in a card glob (for example an emoji) matches that character as one character in the core; the replaced Kotlin `Regex.escape` quoted each UTF-16 half separately (`\Q…\E\Q…\E`), so such a glob never matched. This is the one deliberate difference from the old rules (literal characters still count in UTF-16 code units for the tie rule; `?`, `*` and `**` behave the same). New Rust test `non_bmp_literals_and_many_stars`; the parity probe adds 7 non-BMP cases: 4 differ as documented, 3 match in both, 0 unexpected.
- **Matcher (`configsplit.rs`).** `glob_match` is a dynamic-programming matcher (`O(tokens × characters)`, `O(tokens)` memory; no recursion, no backtracking), so a card glob with many `*` / `**` tokens cannot take exponential time on a long file name. Results are unchanged: the 219,926-check probe still reports 0 differences, plus the 4 deliberate non-BMP matches (219,929 checks in all).
- **One entry point (`configsplit.rs`).** The unused `Index` type (used only by the free function) is removed; `resolve(configs, splits, patterns, path)` compiles the globs and resolves one path per call (the JNI bridge path). The split prefix check (`-`, `.`, `_`) no longer allocates a format string per candidate; `compile_glob` walks the characters once.
- **KDoc and docs.** `CoreNative.kt` KDoc example `ima_core 0.9.1 (Rust)`; `docs/ARCHITECTURE.md` layout and Datasets notes now say `ConfigSplitIndex` wraps the Rust core, and the fail-safe wrapper list includes the five config/split wrappers; `docs/RUST_MIGRATION.md` Step 4c describes the final matcher and API; README, CHANGELOG and TESTING qualify the parity claim with the one non-BMP difference; the double period in the Step 4c record is fixed; the v1.43.0 release note gets a correction line.
- **Tests.** 159 JVM tests in 23 classes (`ConfigSplitIndexTest` 12 unchanged); Rust 41 tests on Windows (42 on Unix hosts). No new benchmark.
- **Checks.** Build 522 (3m 9s, 0 warnings, 159 tests); Rust 41 tests on Windows (42 on Unix); libraries 678,952 / 760,640 B (51 exports); APK 12,519,197 B `70d92320…6553be6`, versionCode 76; emulator: install over v1.43.0 data, subtitle `ima_core 0.9.1 (Rust)`, restored card intact, file row tag `· wikitext-2-v1/validation`, download finished `1/1 files verified → microSD (SDCARD)`, manifest labels from the core, 0 crash lines; release id 499219337; the v1.43.0 release note gets a correction line.

## v1.43.0 — 2026-12-27

**Rust core step 4c: dataset config/split resolution (`ConfigSplit`) in the core.** `ima_core`
0.9.0, versionCode 75. No change to the model specification, weights, checkpoints, dataset
downloads, stored JSON shapes, prefs keys or the JNI names of earlier steps.

- **Rust core (`appcore/src/configsplit.rs`, new, 481 lines).** The rules of the Kotlin
  `ConfigSplitIndex` (v1.11.0): `Pattern { path, config, split }`, `patterns_from_fields` (flat
  triples), `normalize` (empty names dropped, duplicates keep their first position),
  `fixed_fields` (`[config count, configs…, split count, splits…]`), `is_data_name`, `label`,
  `tag`, `Index::new` / `resolve` and `resolve(...)`. Card globs: the match with the most literal
  characters wins (UTF-16 code units; a tie keeps the earlier pattern); `*` = `[^/]*`, `**` =
  `.*` without DOTALL (no line terminator) and `?` = `[^/]` as tokens (no regex crate, no new
  dependency), all other characters literal. A data-file name gives the split from the longest
  served split prefix or a split folder; the config comes from a folder or the only config. 3 Rust
  tests (40 Rust tests on Windows, 41 on Unix hosts).
- **JNI (`appcore/src/bridge.rs`, 51 exports, +5).** `nativeConfigSplitFixed(configs, splits)`
  returns the normalized lists as flat fields; `nativeConfigSplitResolve(configs, splits,
  patterns, path)` returns `String[2]` = config, split; `nativeConfigSplitLabel` and
  `nativeConfigSplitTag` return the display texts; `nativeConfigSplitIsDataName` returns a
  boolean.
- **Kotlin.** `CoreNative.kt` adds fail-safe wrappers (`configSplitFixed` / `configSplitResolve`:
  empty list on failure; `configSplitLabel` / `configSplitTag`: `""`; `configSplitIsDataName`:
  `false`). `ConfigSplit.kt` becomes a thin wrapper: `configs` / `splits` come from
  `configSplitFixed` through the fail-safe `parseConfigSplitFixed`; `resolve` returns
  `Pair(r[0], r[1])`; `isDataName`, `label` and `tag` delegate. `Datasets.configSplitIndex` and
  `DatasetsScreen` are unchanged.
- **Tests.** `ConfigSplitIndexTest`: the 9 v1.11.0 tests are unchanged through the host library,
  plus `normalizedListsAndFixedFieldsComeFromTheCore` (normalization, flat layout, short/odd/
  negative/huge count lists), `tieAndEdgeRulesComeFromTheCore` (equal-literal tie, ignored
  patterns, slash trim, `*` / `**` / `?`, line terminator, regex metacharacters, longest split
  prefix, last config folder) and `dataNameEdgeRulesComeFromTheCore` (upper case, compression
  suffixes, dot edges). 12 tests, 159 JVM tests in 23 classes.
- **Parity probe.** Temporary Java translation of the old Kotlin rules (Java regex globs) against
  the core through the host library: 219,926 checks (40,000 random cases + hand cases), 0
  differences. Not in the repo.
- **Checks.** Build 521 (4m 24s, 0 warnings, 159 tests); Rust 40 tests on Windows (41 on Unix); libs 678,664 / 759,896 B (51 exports); APK 12,518,265 B `4a2218ff…9dc541a`, versionCode 75; emulator: install over v1.42.1 data, subtitle `ima_core 0.9.0 (Rust)`, restored card intact, file row tag `· wikitext-2-v1/validation`, download finished `1/1 files verified → microSD (SDCARD)`, manifest labels from the core, 0 crash lines; release id 499199654.

## v1.42.1 — 2026-12-27

**Audit fixes for v1.42.0: locale-independent `fmtBytes`, doc artifacts.** `ima_core` stays
0.8.0, versionCode 74. The Android libraries are unchanged. No change to the model
specification, weights, checkpoints, dataset downloads, stored JSON shapes, prefs keys or JNI
names.

- **Locale alignment (`Ui.kt`).** `Ui.fmtBytes` called `String.format` without a locale, so on a
  decimal-comma locale (for example German) it printed `1,2 MB`, while the core `fmt_bytes`
  (manifest text, download status lines since v1.42.0) always prints `1.2 MB`. `fmtBytes` now
  uses `Locale.US`; UI sizes and core sizes match on every locale. This is the one place where
  the v1.42.0 note "No behavior change" was not exact; aligned here.
  `DownloadTextTest.byteSizesIgnoreTheDefaultLocale` sets `Locale.GERMANY`, checks `fmtBytes`
  (`1.1 MB`, `200.0 KB`, `1.50 GB`) and `DownloadText.progress` through the core
  (`0 B / 1.1 MB`, `1.50 GB / 200.0 KB`), then restores the default locale. 4 tests in
  `DownloadTextTest`, 156 JVM tests in 23 classes.
- **Docs.** README repository layout lists `src/forms.rs`, `src/download.rs` and
  `tools/FormsBench.java`; the duplicated words of the v1.42.0 record ("updater updater",
  "restored Datasets card" twice) and of the v1.41.1 record ("Updater: Updater:") are fixed;
  `docs/RUST_MIGRATION.md` "Next" lines updated (step 4b recorded, `ConfigSplit` and
  `RestoreIndex` next); `CoreNative.kt` version example `ima_core 0.8.0 (Rust)`; the
  `DownloadText.kt` KDoc keeps the throttled-progress sentence.
- **Checks.** Build 520 `:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in
  3m 35s, 0 warnings, 156 tests; Rust unchanged (37 tests on Windows, 38 on Unix hosts); APK
  12,480,481 B `ab7b4875…50514842d`, versionCode 74, cert unchanged, ABIs arm64-v8a + x86_64,
  libraries unchanged 651,384 / 729,880 B; emulator (API 37, x86_64, over v1.42.0 data): install Success, versionCode 74 / 1.42.1, subtitle `ima_core 0.8.0 (Rust)`, restored Datasets inspection card intact, a download of `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB) showed `Download finished: 1/1 files verified → microSD (SDCARD).` from the core, manifest `5 verified files · 2.9 MB · 0 duplicates`, 0 crash lines;
  updater before `latest release: v1.42.0`, after publish attempt 0 (20:40:21) still `latest release: v1.42.0` (publish lag), attempt 1 (20:40:49) `latest release: v1.42.1`.

## v1.42.0 — 2026-12-27

**Rust core step 4b: Datasets download status lines (`DownloadText`) built in the core.**
`ima_core` 0.8.0, versionCode 73. No change to the model specification, weights, checkpoints,
dataset downloads, stored JSON shapes, prefs keys or the JNI names of earlier steps.

- **Rust core (`appcore/src/download.rs`, new).** `IDLE` (`"Idle."`), `BUSY` (`"A download is
  already running"`), `begin(files, target)`, `progress(index, files, target, path, have, total)`
  (uses `fmt_bytes`, the shared byte-size text), `failed(path, error)` and `finished(ok, files,
  target)`: the exact texts of the Kotlin object `DownloadText` (v1.33.0). Counts, Unicode
  (arrow, ellipsis, emoji) and newlines pass through unchanged; the core does not clamp caller
  numbers. 2 Rust tests (`download.rs`; 37 Rust tests on Windows, 38 on Unix hosts).
- **JNI (`appcore/src/bridge.rs`, 46 exports, +5).** `nativeDownloadBegin`,
  `nativeDownloadProgress`, `nativeDownloadFailed`, `nativeDownloadFinished` return the text
  (`String`); `nativeDownloadFixed` returns `String[2]` = idle, busy.
- **Kotlin.** `CoreNative.kt` adds fail-safe wrappers (`downloadBegin`, `downloadProgress`,
  `downloadFailed`, `downloadFinished` return `""` on a failed call; `downloadFixed` returns an
  empty list); `DownloadText.kt` becomes a thin wrapper (`IDLE`/`BUSY` read lazily from the core;
  the four functions delegate). `DatasetsScreen` is unchanged.
- **Tests.** `DownloadTextTest` stays the parity oracle through the host library: the two
  v1.33.0 tests are unchanged, plus `byteUnitsAndFixedLinesComeFromTheCore` (flat fixed list;
  unit boundaries 0 B / 1 B / 1023 B / 1024 B / 2.0 KB / 1 MB / 1.50 GB against the UI
  `fmtBytes`; literal `1.00 GB / 1.0 KB`; Unicode, emoji and newline pass-through; zero
  count). 3 tests, 155 JVM tests in 23 classes.
- **Checks.** 37 Rust tests on Windows (38 Unix), 0 warnings; build 519
  `:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 4m 43s, 0 warnings, 155
  tests; libraries 651,384 / 729,880 B (46 exports each); APK 12,480,461 B
  `ef2af695…08b6951e`, versionCode 73, cert unchanged; emulator (API 37, x86_64, over v1.41.1
  data): install Success, subtitle `ima_core 0.8.0 (Rust)`, restored Datasets card intact, a real download of `wikitext-2-v1/validation-00000-of-00001.parquet` (603.3 KB) showed `Download finished: 1/1 files verified → microSD (SDCARD).` from the core, 0 crash lines; updater
  before `latest release: v1.41.1`, after `v1.42.0`. No new benchmark (text formatting far below
  one progress tick; the step is for one core in Rust).

## v1.41.1 — 2026-12-27

**Audit fixes for Rust core step 4a: `metaFromFields` fail-safe test, exact KDoc, README release
record, bench/doc corrections.** `ima_core` 0.7.1, versionCode 72. No change to the model
specification, weights, checkpoints, dataset downloads, stored JSON shapes, prefs keys or JNI
names; the only core change is the exact preallocation in `hfmeta::meta_fields` (output
identical).

- **`metaFromFields` fail-safe paths tested (`CoreMetaTest.kt`, `Datasets.kt`).** New test
  `metaFromFieldsIsFailSafeOnShortAndOddLists` calls `Datasets.metaFromFields` directly: 0..5
  fields → `Meta(ok = false, error = "parse error")`; header-only → ok with defaults and empty
  lists; non-numeric downloads/counts → 0; negative counts → 0; a huge count (`999999999`) is
  capped to the list size and bounded; a list truncated inside the config-file triples and an
  extra tail field never throw. `CoreMetaTest` 5 tests, 154 JVM tests in 23 classes. The KDoc
  now states the exact behaviour (absent, negative or non-numeric count reads 0; counts capped
  to the list size; a list truncated before a count slot reads that slot as an item, safe and
  bounded).
- **README release record.** Install section names `dist/IMA-Trainer-1.41.1.apk` (version
  1.41.1, versionCode 72, 154 tests); Releases table adds v1.41.1 and the missing v1.41.0 row;
  project layout line describes `hfmeta.rs` as "HF search and typed metadata"; CHANGELOG intro
  dates include 2026-12-27 (v1.40.1, v1.41.0, v1.41.1).
- **Bench and doc corrections.** Pure Rust bench runs are 3 warm-up + 15 runs (was 7); speed
  wording matches the table (wikitext 7.9× pure / 4.9× JNI, github-code 3.9× / 4.1×, small
  inputs 9-18× pure, noisy); the 85-byte splits body is described as the dolma viewer-disabled
  error reused for lmsys and Trelis as a same-length input; `docs/ARCHITECTURE.md` puts
  `nativeMetaJson` at v1.38.0 and `nativeMetaFields` at v1.41.0.
- **Core nit.** `hfmeta::meta_fields` preallocates `9 + …` instead of `16 + …`; `ima_core` 0.7.1,
  libraries 645,056 / 722,944 B.
- **Checks.** 35 Rust tests on Windows (36 on Unix), 0 warnings; build 518
  `:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 4m 59s, 0 warnings, 154
  tests; APK 12,473,897 B `14405f8f…d3a2fa02` (versionCode 72, cert unchanged); emulator (API 37,
  x86_64, over v1.41.0 data): install Success, subtitle `ima_core 0.7.1 (Rust)`, restored
  `Salesforce/wikitext` typed metadata card, 0 crash lines; updater before `latest release:
  v1.41.0`, after `v1.41.1`.

## v1.41.0 — 2026-12-27

**Rust migration step 4a: dataset metadata read in the Rust core as a typed `Datasets.Meta`.**
`ima_core` 0.7.0, versionCode 71. No change to the model specification, weights, checkpoints,
dataset downloads, stored JSON shapes, prefs keys or the engine/tokenizer JNI names.

- **Core (`appcore/src/hfmeta.rs`).** New `ConfigFile` and `Meta` structs; `meta(id, body,
  splits_body) -> Option<Meta>` replaces `meta_json -> String`; `meta_fields(&Meta) -> Vec<String>`
  is the flat JNI form (id, sha, license, gated, lastModified, downloads, config count, configs…,
  split count, splits…, config file count, then config, split, path per file). Rules unchanged:
  served names first, card names fill gaps, license fallback `"(not declared in cardData)"`, `sha`
  fallback `lastModified`, `gated` default `"false"`, 32-bit `downloads` reader, strict
  serde_json, invalid splits body ignored, invalid metadata body → `None`.
- **JNI (`appcore/src/bridge.rs`).** `nativeMetaFields` replaces `nativeMetaJson` (same 41
  exports); empty array = parse error.
- **Kotlin.** `CoreNative.metaFields` (fail-safe); `Datasets.Meta` data class with nested
  `ConfigFile`; `Datasets.fetchMeta` and `metaFromBodies` return `Meta`; `metaFromFields` reads
  the flat list (fewer than 6 fields → `ok=false`, `error="parse error"`; short or odd lists never
  throw; counts capped to list size); `configSplitIndex(meta: Meta)`, `DatasetSummary.metaOf(id,
  meta: Meta)`, `DatasetsScreen` and `Auto.downloadDefault` use the typed fields. The metadata
  JSON text and the `JSONObject(text)` read are gone. Compatibility: no stored data changes;
  `configSplitIndex`, the manifest and saved-meta JSON are unchanged.
- **Tests and bench.** `CoreMetaTest` 4 tests (new `metaFieldsPinTheFlatJniLayout`; typed
  `metaView(Meta)` against the org.json oracle); `DatasetSummaryTest` uses `Datasets.Meta`;
  Rust `hfmeta.rs` tests rewritten against `Meta`/`meta_fields`; 153 JVM tests in 23 classes,
  35 Rust tests on Windows (36 on Unix); `examples/bench.rs` and `tools/CoreBench.java`
  (`CoreNative.metaFields`) print the same field digests as `tools/MetaBench.java` on five saved
  responses.
- **Checks.** Build 517 (`:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in
  4m 34s, 0 warnings); libraries 645,056 / 722,928 B; APK 12,473,901 B, SHA-256 `1d324407…`;
  emulator (API 37, x86_64, over v1.40.1 data): install Success, subtitle `ima_core 0.7.0 (Rust)`,
  `Salesforce/wikitext` inspect shows the metadata card (revision, license, gated, last modified,
  Configs (4), Splits (3)), file rows with config/split tags, saved inspection restored, 0 crash
  lines; updater before `latest release: v1.40.1`, after attempt 0 `Up to date: v1.41.0 (latest
  release: v1.41.0).`.

## v1.40.1 — 2026-12-27

**Audit fixes for Rust core step 3d: exact org.json numeric-string rule, independent form
oracle, pinned Kotlin choice lists, docs corrections.** `ima_core` 0.6.1, versionCode 70. No
change to the model specification, weights, checkpoints, stored JSON shapes, prefs keys or the
engine/tokenizer JNI names; JSON numbers and every form the app writes behave as in v1.40.0.

- **`forms.rs` numeric strings in `optInt`.** org.json 20240303 converts a string value with
  `JSONObject.stringToValue` before `optInt` reads it. New `decimal_int_ex(text, string_value)`
  (JSON numbers pass `false`) adds the probed jar rules: a plain integer string (no `.`, `e`,
  `E`, not `"-0"`) must be `-?(0|[1-9][0-9]*)`, so `"04"`, `"00"`, `"-04"`, `"-00"`, `"01"`,
  `"00000000000000000005"` stay strings and give the fallback; a string with `.` or an
  exponent is a decimal with leading zeros and a trailing dot allowed (`"5."` → 5, `"4.e1"` →
  40, `"04.5"` → 4, `"-04.5"` → -4, `"01e1"` → 10, `"004e1"` → 40, `"45.e-1"` → 4, `"0."` → 0,
  `"-0"` → 0, `"1e02"` → 100); when the decimal scale (`frac - exp`) does not fit an `i32`
  (exponent beyond about 2.1 billion) org.json retries `Double.valueOf`, so a non-zero value
  with a huge positive exponent gives the fallback (`"1e3000000000"`, `"4.0e3000000000"`,
  `"1e2147483649"`, `"1e99999999999999999999"`), a huge negative exponent underflows to 0
  (`"1e-3000000000"`, `"4e-3000000000"`, `"1e-2147483648"`, `"1e-99999999999999999999"`), and a
  zero mantissa stays 0 (`"0e3000000000"`, `"1e2147483648"` → 0). The v1.40.0 text ("strict
  JSON-number check") and the "numeric string with an exponent beyond `i64` falls back"
  difference were wrong; both are corrected in the module docs. 35 new pinned string
  assertions in the existing `forms.rs` rules test, 32 new `CoreFormsTest` corpus bodies.
- **`CoreFormsTest` oracle made independent.** `oldTrainingToJson`, `oldExtrasToJson`,
  `oldVocabToJson`, `oldExperimentToJson` and `oldConfigJson` called the new `clamped`
  functions; the four v1.39.1 clamp bodies are now inlined as `old*Clamped`, so `toJson` and
  `clamped(f)` = `fromJson(toJson(f))` are checked against `oldFromJson(oldToJson(f))`.
- **Kotlin choice lists and defaults pinned.** New test
  `kotlinChoiceListsAndDefaultsArePinnedByTheCore` round-trips every spinner value and default
  through the core: optimizers, chunk tokens, cycles, checkpoint intervals, `maxChunks` 0 /
  1,000,000 / limit + 1, scope and domain counts, lengths 1 / 8 / 64 / 65, sample-budget
  indices, catalog experiment ids and 14, experiment chunk tokens and 20, chunks 0 / 257,
  `DatasetsForm` limits 200 / 200 / 512 / 200. `CoreFormsTest` now has 8 tests (152 JVM tests
  in 23 classes).
- **Docs.** Removed "strict JSON-number check" and the overstated oracle wording from
  `README.md`, `docs/ARCHITECTURE.md`, `docs/RUST_MIGRATION.md`, `docs/TESTING.md` and
  `docs/FEATURES.md`; `docs/PROJECT_STATUS.md` current rows now show v1.40.1 / versionCode 70 /
  152 tests / build 516 (the top row still showed 144 tests and build 514). The v1.40.0 entries
  stay as the release record.
- **Checks and build.** Rust `cargo test --release --offline --locked` → 35 passed on Windows
  (36 on Unix hosts); 152 JVM tests in 23 classes, 0 failed (the first run failed the new test
  on a wrong expectation of the test itself: `VocabularyForm.clamped(sampleIndex = size)`
  clamps to `size - 1`); build 516 `:app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 1m 27s (incremental), 0 warnings; libraries 649,848 B / 726,320 B (41 exports);
  APK 12,469,809 B `04fa17d1882338d5eccc825786613114f7c1e25927f9e1e3fdd836081255dab7`,
  versionCode 70, cert unchanged; emulator (API 37, x86_64, over v1.40.0 data): install
  Success, `ima_core 0.6.1 (Rust)`, stored forms load, Training max chunks 4 → 6 survives a tab
  switch and a relaunch (restored 4), 0 crash lines; updater before `latest release: v1.40.0`
  (18:49:10), after publish attempt 0 lagged (18:51:17), attempt 1 `latest release: v1.40.1`
  (18:51:44); release 499110033, body PATCHed with the updater line. Benchmarks were not re-run
  (JSON-number and stored-form paths are unchanged).

## v1.40.0 — 2026-12-26

**Rust-first migration step 3d: the saved JSON of the five screen forms moves to the Rust
core.** `DatasetsForm`, `TrainingForm` (stored form and the engine config JSON),
`TrainingExtras`, `VocabularyForm` and `ExperimentForm` keep their data classes, constants,
spinner helpers and prefs glue in Kotlin; the clamps, defaults, readers and writers are in the
new `appcore/src/forms.rs`. `ima_core` 0.6.0, versionCode 69. No change to the model
specification, weights, checkpoints, stored JSON shapes, prefs keys or the engine/tokenizer
JNI names.

- **One owner for the form rules.** For each form the core has `clamped`, `from_json`,
  `to_json` and the flat JNI `fields` / `from_fields`, with every rule of the v1.39.1 Kotlin
  code: Datasets query / id cut to 200, paths cut to 512, empty dropped, de-duplicated in
  order, at most 200; Training offered values, `maxChunks` 0..1,000,000 (a stored negative
  falls back to 4), raw switch keys first and the v1.28.0 engine-like keys only as the
  fallback when the raw key is absent, `training_config_json(form, flipScale)` as the one owner
  of the engine config keys with the gating `engramNgramEnabled = engram && ngram`,
  `engramAssocEnabled = engram && ngram && assoc`; Training extras key trimmed and cut to
  1,024, prompt only cut to 2,048 (spaces stay, an empty stored prompt stays empty), scope
  0..5, domain 0..1, length 1..64 (stored below 1 → 8, over 64 → 64); Vocabulary key 1,024,
  sample index 0..3 else 1; Experiment id in `ExperimentDefs.DEFS` (1..13), chunks 1..256
  (stored below 1 → 4), chunk tokens 8/16/24/32, file keys JSON strings only, trimmed and cut
  to 1,024. A non-finite `flipScale` becomes 1.0 (the old org.json call threw); `1.0` is
  written `1.0` (the engine reads it with `strtod`).
- **org.json 20240303 field rules kept and probed against the real jar.** `optInt` reads a
  number like `BigDecimal.intValue()`: integer part truncated toward zero, low 32 bits
  (`16.9` → 16, `5000000000` → 705032704, `1e30` → 1073741824, `1e32` and larger → 0), a
  numeric string after a strict JSON-number check (`"4"` → 4; `" 4"`, `"+4"`, `"0x1"`,
  `"64 MB"` → fallback); `optBoolean` takes a boolean or the strings `"true"` / `"false"`
  ignoring case; only an exact optimizer name string counts. `serde_json` now enables
  `arbitrary_precision` so JSON decimals keep their text (exact, not `f64`). The new
  `hf::parse_finite` restores the old finite-number rule of `hf.rs`, `hfmeta.rs` and
  `prefs.rs` (a number outside the finite `f64` range, `1e400`, invalidates the body), so
  their behavior is unchanged.
- **Deliberate differences:** serde_json is strict on malformed JSON (no single quotes,
  trailing commas or trailing text); an object with a duplicate key keeps the last value here
  while org.json 20240303 throws (the old code gave the defaults). No form the app writes has
  duplicate keys.
- **Bridge and Kotlin:** 11 new JNI functions (41 in total): `nativeDatasetsFormFromJson` /
  `nativeDatasetsFormJson`, `nativeTrainingFormFromJson` / `nativeTrainingFormJson` /
  `nativeTrainingConfigJson(fields, flipScale)`, `nativeTrainingExtrasFromJson` /
  `nativeTrainingExtrasJson`, `nativeVocabularyFormFromJson` / `nativeVocabularyFormJson`,
  `nativeExperimentFormFromJson` / `nativeExperimentFormJson`; forms cross as flat `String[]`,
  switches as `1` / `0`. `CoreNative.kt` adds fail-safe wrappers; `clamped(f)` is the round
  trip `fromJson(toJson(f))`; `PrefsJson.str` is removed; org.json was removed from all five
  form files. Stored JSON shapes and prefs keys are unchanged; keys are written in
  alphabetical order and read by name; JSON written by v1.39.1 loads in the Rust core.
- **Tests:** 8 new Rust tests in `forms.rs` (35 on Windows, 36 on Unix hosts); new
  `CoreFormsTest` (7 tests) keeps the v1.39.1 org.json code as the parity oracle over a corpus
  of tricky stored bodies, round trips, `clamped`, catalog ids and the duplicate-key
  difference; 151 JVM tests in 23 classes; the five existing form test classes are unchanged
  and pass through the host JNI library.
- **Benchmarks (one host session, mean / best):** Java org.json 1.649 / 0.901 ms, pure Rust
  0.067 / 0.058 ms, JNI 0.582 / 0.282 ms (16 calls per run); digest `159e8f75…` equal in
  `tools/FormsBench.java`, `bench.rs` (`IMA_FORMS_BENCH=1`) and `CoreBench.java`
  (`-Dima.forms=1`). Small workload, noisy; not a speed claim.
- **Build and emulator:** build 515, 0 warnings; libraries 649,176 B (arm64-v8a) / 725,616 B
  (x86_64), 41 JNI exports each; APK 12,468,985 B
  `5b3eca7c9a321ba5d24ffc2612e8fbd1a71c258de1056c250ae998d5e2daa1a0`, versionCode 69; emulator
  (API 37, x86_64, over v1.39.1 data): `ima_core 0.6.0 (Rust)`, the stored forms load through
  the Rust core, saved form JSON survives tab switches and a force-stop relaunch (Training max
  chunks and the n-gram switch, Vocabulary spinner, Experiments chunks, Datasets query), 0
  crash lines; updater before `latest release: v1.39.1`, after publish attempt 1 (attempt 0
  lagged) `latest release: v1.40.0`.

Compatibility: stored form JSON shapes and prefs keys unchanged; model spec, weights,
checkpoints, engine/tokenizer JNI names unchanged.

## v1.39.1 — 2026-12-26

**Audit-fix release for Rust migration step 3c: the saved search rows use the same parser as
the display rows (`hfmeta::search_rows`), so shown and saved rows always agree and the v1.38.1
saved output is restored for every search body.** No change to the model spec, weights,
checkpoints, stored JSON shapes, prefs keys, the dataset manifest JSON or the engine/tokenizer
JNI names. Version code 68, `ima_core` 0.5.1.

What the audit found and what changed:
- **One owner for search rows.** v1.38.1 saved the rows that `Datasets.search` had built
  through `hfmeta::search_rows` (`searchRowsOf` → `DatasetsResults.fromSearch(JSONArray)`).
  v1.39.0's `prefs::results_from_search` parsed the raw body itself with narrower rules, so
  edge inputs got a different saved result than v1.38.1: `{"id":5}` was saved as `"5"` before
  and dropped; a numeric-string count (`"downloads":"12"`) was saved as 12 before and 0;
  a non-object element stopped the page before and was skipped in v1.39.0 (later rows kept).
  Real Hugging Face responses were not affected, but the v1.39.0 notes did not list this
  deviation as deliberate. Since v1.39.1 `results_from_search(query, body, saved_at)` maps
  the rows of `hfmeta::search_rows(body)` and clamps each count through a double to
  `0..1,000,000,000` (the old `intOf` on the `Long`), then applies `results_clamped`.
- **Tests.** `prefs.rs` now has 4 tests (27 host tests on Windows, 28 on Unix hosts): updated
  row-rules test (`"5"` row, `"12"` → 12, `" 3 "` → 3, decimals truncated, non-object stops the
  page), new `utf16_cuts_end_in_replacement_char` (199 characters + emoji cut at 200 UTF-16
  units ends in U+FFFD for query and id; a short pair is kept), stored `rows` non-array → no
  rows, stored `savedAt` above `i64` → 0. `CoreSavedTest.resultsFromSearchMatchesTheOldKotlin`
  now compares with the v1.38.1 composed path (`oldFromSearch(q, Datasets.searchRowsOf(body),
  …)`) plus numeric-string counts; `DatasetsResultsTest` expects the `"5"` row. 144 JVM tests
  in 22 classes.
- **Cleanups.** `tools/SavedBench.java` printed UTF-16 length (50,080) as "bytes"; it now
  prints the UTF-8 size (50,198). Stale comments fixed (`CoreNative.kt` example, `Datasets.kt`
  `searchRowsOf` comment, `DatasetsResults.kt` docs), the `ARCHITECTURE.md` row for
  `DatasetSummary.kt`, and the `TESTING.md` overclaim about which `prefs.rs` tests cover
  quotes, newlines, emoji and 200-unit cuts.

Checks: Rust host tests 27 passed on Windows (28 on Unix hosts); build 514 `BUILD SUCCESSFUL
in 3m 44s`, 0 warnings, 144 JVM tests in 22 classes, 0 failed; libraries 563,224 B
(arm64-v8a, −2,592) and 629,720 B (x86_64, −3,696), 30 JNI exports each; APK 12,391,577 B
`7d76562bb3d34c65fb14aa684109892b20dc882bffa7382993285ab19fec373b`, versionCode 68, cert
`ee3194a2…40853`; bench in one host session (mean / best): Java org.json 2.810 / 2.343 ms,
pure Rust 0.565 / 0.397 ms, JNI 0.822 / 0.688 ms, digest `66eacf65…` equal in all three;
emulator (API 37, x86_64, build 514 over v1.39.0 data): `ima_core 0.5.1 (Rust)`, updater
before `Installed: v1.39.1 · Up to date: v1.39.1 (latest release: v1.39.0)` (17:04:37),
search `fineweb` rows, a tab switch and back showed the saved caption and 14 rows again,
Add by ID `Salesforce/wikitext` metadata and row, Hardware after unchanged, updater after
`Up to date: v1.39.1 (latest release: v1.39.1)` (17:11:10), 0 crash lines; release 499043413;
the v1.39.0 release body is PATCHed with a correction note and the v1.39.1 body with the
updater line. Not checked: arm64 device, phone benchmark, gated-access path.

Components: `appcore/src/prefs.rs`, `appcore/src/lib.rs`, `appcore/Cargo.toml`,
`appcore/Cargo.lock`, `CoreNative.kt`, `Datasets.kt`, `DatasetsResults.kt`,
`app/build.gradle.kts`, `tools/SavedBench.java`, tests, libraries, `dist/`, docs.
Compatibility: stored JSON, prefs keys and JNI names unchanged.

## v1.39.0 — 2026-12-26

**Rust migration step 3c: the saved Datasets-tab JSON moves to the Rust core (`appcore/src/prefs.rs`) —
the saved search results (`DatasetsResults`), the stored dataset summary and the saved metadata
facts (`DatasetSummary`).** Stored JSON shapes, prefs keys, the dataset manifest JSON, the model
spec, weights, checkpoints and the engine/tokenizer JNI names are unchanged. Version code 67,
`ima_core` 0.5.0.

What changed and why:
- **One core in Rust for the whole Datasets-tab JSON path.** New `appcore/src/prefs.rs` (same
  `serde_json` 1.0.157, no new crate):
  - `results_from_search(query, body, saved_at)`: raw search API bodies; a row needs a JSON
    string `id`; counts count only as JSON numbers (through a double, clamped to
    0..1,000,000,000; strings, booleans and missing counts are 0); non-object rows and rows
    without a string id are skipped; an invalid body gives no rows.
  - `results_from_json` / `results_to_json`: the stored object `{query, savedAt, rows}`
    (`rows`: `id`, `downloads`, `likes`); query trimmed and cut to 200 UTF-16 units, ids
    trimmed and cut to 200, empty ids dropped, duplicate ids keep the first place, at most 20
    rows, `savedAt` at least 0 (a stored `savedAt` must be a JSON integer in `i64` range, else
    0). `results_fields` / `results_json` are the flat JNI forms (id, downloads decimal text,
    likes decimal text).
  - `summary_from_json` / `summary_to_json` (`id`, `files`, `bytes`, `gated`, `savedAt`) and
    `meta_from_json` / `meta_to_json` (`id`, `gated`, `sha`): `from_json` needs a JSON string
    `id` (else the default), reads `gated` / `sha` only as JSON strings, clamps `files`,
    `bytes`, `savedAt` to at least 0 and trims / cuts strings (id 200, gated 20, sha 64);
    `to_json` applies the same clamps. `fromTree`, `metaOf` and `countVerified` stay in Kotlin.
  - Deliberate differences: strict serde_json on malformed JSON; numeric strings in `files` /
    `bytes` follow the `json_int` / `json_long` rules of `hf.rs`.
- **JNI and Kotlin.** 7 new functions (30 in total): `nativeResultsFromJson`,
  `nativeResultsFromSearch`, `nativeResultsJson`, `nativeSummaryFromJson`, `nativeSummaryJson`,
  `nativeMetaSavedFromJson`, `nativeMetaSavedJson`. `CoreNative.kt` adds fail-safe list/text
  wrappers. `DatasetsResults.fromSearch(query, body, savedAt)` takes the raw body;
  `Datasets.search` returns it ("" on a non-200 answer) and `DatasetsScreen` builds the display
  rows with `searchRowsOf` as before. `DatasetSummary.toJson` / `fromJson` / `metaToJson` /
  `metaFromJson` call the core. `org.json` was removed from `DatasetsResults.kt`.
- **Baseline first.** `tools/SavedBench.java` (new) reproduces the old Kotlin code with
  org.json 20240303. Host, same session, saved real `fineweb` response (50,198 B, 20 rows),
  mean / best: Java org.json 2.325 / 1.793 ms; pure Rust 0.395 / 0.352 ms; JNI
  `CoreNative.resultsFromSearch` → `resultsJson` → `resultsFromJson` 0.731 / 0.665 ms (three
  calls, flat arrays and Kotlin list decode included). Digest `66eacf65…1ff28` equal in all
  three. This step is for one core in Rust; these stores are read rarely.
- **Tests.** 3 new Rust tests in `prefs.rs` (26 host tests on Windows, 27 on Unix hosts). New
  host JVM test `CoreSavedTest` (3 tests) with old-Kotlin oracles: search bodies × queries
  including string, decimal, boolean and huge counts, 25 rows, long and emoji ids and invalid
  bodies; stored results JSON cases and round trips; summary and metadata cases; 144 JVM tests
  in 22 classes. `DatasetsResultsTest` inputs are now raw bodies.

Checks: build 513 `BUILD SUCCESSFUL in 54s`, 0 warnings, 144 tests, 0 failed; libraries
565,816 B (arm64-v8a, +31,408) and 633,416 B (x86_64, +38,904), 30 JNI exports each; APK
12,394,653 B `a30c9e04…0bcbabe`, versionCode 67, cert `ee3194a2…40853`; emulator (API 37,
x86_64, build 513 over v1.38.1 data): install Success, `ima_core 0.5.0 (Rust)`, the v1.38.1
summary JSON read by the Rust core (`Dataset: Salesforce/wikitext`, "1 of 16 files on disk"),
updater before `Installed: v1.39.0 · Up to date: v1.39.0 (latest release: v1.38.1)`
(16:28:40), search `fineweb` rows, a tab switch and back showed the saved caption and rows,
Add by ID `Salesforce/wikitext` metadata and row, Hardware after unchanged, updater after
`Up to date: v1.39.0 (latest release: v1.39.0)` (16:33:15), 0 crash lines; release 499016995.
Not checked: arm64 device, phone benchmark, gated-access path.

Components: `appcore/src/prefs.rs` (new), `appcore/src/hf.rs`, `appcore/src/lib.rs`,
`appcore/src/bridge.rs`, `appcore/examples/bench.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`CoreNative.kt`, `DatasetsResults.kt`, `DatasetSummary.kt`, `Datasets.kt`, `DatasetsScreen.kt`,
`app/build.gradle.kts`, `tools/SavedBench.java` (new), `tools/CoreBench.java`, tests, libraries,
`dist/`, docs. Compatibility: stored JSON, prefs keys, manifest JSON and engine/tokenizer JNI
unchanged; 7 new JNI functions.

## v1.38.1 — 2026-12-26

**Audit-fix release for Rust migration step 3b (Hugging Face metadata and search JSON
parsing): the `fetchMeta` request order is restored for every invalid metadata body, the
numeric count rules are stated exactly and pinned by a test, and the v1.38.0 release notes and
docs are corrected.** No change to the model spec, weights, checkpoints, data formats, dataset
manifest JSON, the Rust libraries or the engine/tokenizer JNI names. Version code 66,
`ima_core` 0.4.0.

What changed and why:
- **`fetchMeta` request order.** The old Kotlin code parsed the metadata body before the
  datasets-server splits request, so a broken body gave `parse error` with no splits request.
  v1.38.0 checked only that the body starts with `{`; a malformed body like `{...` still sent
  the splits request before the core answered `parse error`. Since v1.38.1 `Datasets.fetchMeta`
  parses the metadata body in the core (`CoreNative.metaJson(id, body, "")`) before the splits
  request; an invalid body returns `parse error` at once and a failed splits request reuses the
  pre-built metadata text (no second parse). `metaFromBodies` delegates to a private
  `metaFromText`; the result object is unchanged.
- **Numeric count rules pinned and documented.** New Rust test
  `counts_pin_the_documented_numeric_rule`: search counts use the 64-bit reader (strings
  trimmed and parsed, `"+5"` accepted, out-of-range strings saturate, JSON integers keep 64
  bits), metadata `downloads` the 32-bit reader (JSON integer low 32 bits, strings saturated),
  and `1e400` is an invalid body. `hf.rs` now states the exact `json_long` / `json_int` rules
  and the known differences from org.json 20240303 (padded or signed numeric strings such as
  `" 12 "` and `"+5"` give 0 there; numeric strings beyond 64-bit range wrap to the low bits
  there; `1e400` reads as 0 there). No behaviour change; Hugging Face sends plain integers.
- **Docs and release notes corrected** (audit findings): `RUST_MIGRATION.md` says search counts
  use the 64-bit reader and metadata `downloads` the 32-bit reader (it had swapped them); the
  digest claim is exact (field digests equal for Java org.json and pure Rust, the JNI search
  digest equals both, the JNI metadata text digest equals the pure Rust text digest — the JNI
  metadata harness prints a text digest only); the v1.38.0 emulator evidence is stated as
  measured (search: 20 rows in the saved response, 14 rows in the visible window; metadata:
  one loaded row captured, manifest and Hardware "1 of 16 files on disk"; Storage `PARTLY
  INTERNAL`, percent not captured in build 511 — 99% is from v1.37.1). The v1.38.0 GitHub
  release body is PATCHed with the same corrections.

Checks: Rust host tests 23 passed on Windows (24 on Unix hosts); build 512 `BUILD SUCCESSFUL
in 3m 50s`, 0 warnings, 141 JVM tests in 21 classes, 0 failed; libraries unchanged (534,408 B
arm64-v8a, 594,512 B x86_64); APK 12,366,773 B `808d6f75…f85c9ad`, versionCode 66, cert
`ee3194a2…40853`; emulator (API 37, x86_64, build 512 over v1.38.0 data): install Success,
`ima_core 0.4.0 (Rust)`, updater before `Up to date: v1.38.1 (latest release: v1.38.0)`
(15:45:28), Add by ID `Salesforce/wikitext` metadata and row, Hardware after "1 of 16 files
on disk · 603.3 KB of 613.9 MB verified (0%) · not gated", updater after attempt 0 still
`latest release: v1.38.0` (15:48:36, lag), attempt 1 `Up to date: v1.38.1 (latest release:
v1.38.1)` (15:49:03), 0 crash lines; release 498985122. Not checked: the invalid-body path
against a live server, arm64 device, phone benchmark, gated metadata path.

Components: `Datasets.kt`, `appcore/src/hf.rs` (comments), `appcore/src/hfmeta.rs` (comments
and one test), `app/build.gradle.kts`, `dist/`, docs. Compatibility: data formats, JNI
functions and libraries unchanged; APK +376 B.

## v1.38.0 — 2026-12-26

**Rust migration step 3b: Hugging Face dataset metadata and catalogue search JSON parsing move
to the Rust core (`appcore/src/hfmeta.rs`).** The Java org.json baseline was recorded first; the
output is unchanged. No change to the model spec, weights, checkpoints, data formats, dataset
manifest JSON or the engine/tokenizer JNI names. Version code 65, `ima_core` 0.4.0.

What changed and why:
- **`appcore/src/hfmeta.rs`** (new, `serde_json` 1.0.157): `search_rows(body)` replaces the
  `Datasets.search` row loop (`id`, `downloads`, `likes` of every object element; a non-object
  stops the page; an invalid body gives no rows; counts follow org.json `optLong` rules) and
  `meta_json(id, body, splits_body)` replaces the pure part of `Datasets.fetchMeta` (cardData
  `configs[].data_files[]` patterns as `configFiles`, `dataset_info` object or array, served
  config and split names first with card names filling gaps, license as JSON text or
  `(not declared in cardData)`, `sha` with `lastModified` fallback, `gated` default `"false"`,
  `lastModified`, `downloads` default 0, configFiles only for non-empty name and path, split
  names kept even with an empty path). An invalid metadata body gives "" and Kotlin answers
  `{"ok":false,"error":"parse error"}`; an invalid splits body adds no served names, like the
  old `runCatching`. One deliberate difference: serde_json is strict on malformed JSON (no
  single quotes, trailing commas or text after the value); Hugging Face serves strict JSON.
- **2 new JNI functions (23 in total):** `nativeSearchRows(body) -> String[]` (flat, 3 strings
  per row: id, downloads, likes) and `nativeMetaJson(id, body, splitsBody) -> String`.
  `CoreNative.kt` adds `SearchRow`, fail-safe `searchRows` (a malformed row is skipped) and
  `metaJson`. `Datasets.search` and `Datasets.fetchMeta` call the core through the internal
  pure helpers `searchRowsOf(body)` and `metaFromBodies(id, body, splitsBody)`. `fetchMeta`
  keeps the old request order: the metadata body is checked to start with `{` before the
  splits request is made. Tree row JSON and metadata object keys are unchanged.
- **Baselines and harnesses:** new `tools/MetaBench.java` (org.json 20240303 reproduces the
  replaced Kotlin code on real saved API responses); `appcore/examples/bench.rs` gains
  `bench_meta` (`IMA_META_BENCH`); `tools/CoreBench.java` gains `-Dima.meta=` (JNI search field
  digest and metadata text digest).
- **Tests:** 3 new Rust tests in `hfmeta.rs` (22 host tests on Windows, 23 on Unix hosts); new
  `CoreMetaTest` (3 tests: `searchRowsOf` and `metaFromBodies` against the replaced Kotlin
  oracles with org.json on 11 metadata cases and invalid bodies, `configSplitIndex` on the
  Rust-built metadata). 141 JVM tests in 21 classes.

Baseline recorded first (host: Windows x86_64, Rust 1.100.1 release, JDK 25; one session,
mean / best): search `fineweb` (50,198 B, 20 rows) org.json 8.38 / 5.51 ms → Rust pure 0.49 /
0.44 ms → JNI 1.14 / 0.72 ms; `Salesforce/wikitext` metadata 1.63 / 1.51 → 0.15 / 0.09 →
0.14 / 0.13 ms; `codeparrot/github-code` 8.65 / 7.97 → 1.17 / 1.00 → 1.69 / 1.40 ms;
`lmsys/lmsys-chat-1m` 0.74 / 0.68 → 0.07 / 0.05 → 0.11 / 0.10 ms; `Trelis/tiny-shakespeare`
0.30 / 0.24 → 0.02 / 0.02 → 0.06 / 0.05 ms; `allenai/dolma` 0.35 / 0.30 → 0.02 / 0.02 → 0.03 /
0.03 ms. Field digests are equal for Java and pure Rust; the JNI search digest equals both and
the JNI metadata text digest equals the pure Rust text digest for all five cases. In this session pure Rust is about 7–17× faster and
through JNI 5–12× (small inputs are noisy; the JNI time excludes the `JSONObject(text)` read
in `Datasets.metaFromBodies`). Libraries: `libima_core.so` 534,408 B arm64-v8a (+22,056),
594,512 B x86_64 (+24,648). Build 511: BUILD SUCCESSFUL in 58s, 0 warnings, 141 tests, 0
failed; APK 12,366,397 B `04d48c07…1180ec`. Emulator (API 37, x86_64, installed over v1.37.1
data): `ima_core 0.4.0 (Rust)`; search `fineweb` rows rendered; `Salesforce/wikitext` metadata
(4 configs, 3 splits, file rows loaded); updater before `latest release: v1.37.1`, after `v1.38.0`.

Components: `appcore/src/hfmeta.rs` (new), `appcore/src/hf.rs` (shared JSON helpers),
`appcore/src/lib.rs`, `appcore/src/bridge.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`appcore/examples/bench.rs`, `CoreNative.kt`, `Datasets.kt`, `CoreMetaTest.kt`,
`libima_core.so` (both ABIs), `tools/MetaBench.java` (new), `tools/CoreBench.java`,
`app/build.gradle.kts`, docs. Compatibility: data formats and engine/tokenizer interfaces
unchanged; new JNI functions only added.

## v1.37.1 — 2026-12-26

**Audit-fix release for Rust migration step 3a (Hugging Face tree JSON parsing): trim parity
with Kotlin, a simpler JNI row layout, and corrected measurements in the docs.** No change to
the model spec, weights, checkpoints, data formats, dataset manifest JSON or the
engine/tokenizer JNI names. Version code 64, `ima_core` 0.3.1.

What changed and why:
- **`firstFile` trim set fixed.** The Kotlin `String.trim()` whitespace set in `hf.rs` lacked
  U+00A0 (NBSP), U+2007 (figure space) and U+202F (narrow NBSP), which Kotlin removes but
  Java's `Character.isWhitespace` does not. The v1.37.0 Rust code kept them at both ends of a
  path; measured through host JNI, `firstFile` returned ` a.txt ` where the old
  Kotlin returned `a.txt`. All three are now trimmed. `CoreHfTest` compares `HfAuth.firstFile`
  with a reproduced old-Kotlin oracle (org.json + `trim()` + `take(512)`) on 11 bodies
  including the non-breaking spaces.
- **Flat JNI row layout.** `nativeParseTree` returns a flat `String[]`, 4 strings per row
  (path, size decimal text, sha256, `1`/`0`). The custom escaped `path \t size \t sha256 \t
  lfs` text format (`encode_tree_row`, Kotlin `unescape`/split) is removed, about 60 lines of
  cross-language contract gone; JNI strings carry tabs, newlines and backslashes unchanged.
  `Datasets.fetchTree` and the row JSON keys (`path`, `size`, `sha256`, `lfs`) are unchanged.
- **Deliberate differences documented.** A path cut at 512 UTF-16 units inside a surrogate
  pair ends in U+FFFD (the old Kotlin `take(512)` kept a lone high surrogate); serde_json is
  strict on malformed JSON (no single quotes or trailing commas) where org.json was lenient.
  Both are stated in `hf.rs`, `HfAuth.kt` and `docs/RUST_MIGRATION.md`.
- Small cleanups in `hf.rs`: shared `tree_array` helper, no redundant `is_finite` on JSON
  numbers, `take_utf16` returns short and ASCII paths without a UTF-16 buffer.
- **Docs corrected** (the audit found the v1.37.0 text overstated the measurements):
  `CoreHfTest` parity uses 8 sample bodies (not 10); the JNI benchmark times
  `CoreNative.parseTree` only and excludes the `JSONObject` row build; speedup wording now
  follows the logs (v1.37.0: pure 8.4–9.5×, JNI 3.1–4.0×); `TESTING.md` overview updated to 20
  classes, 19 Rust tests, `CoreHfTest`, `TreeBench.java`; a step 3a rollback line added to
  `RUST_MIGRATION.md`.
- `serde_json` size attribution softened: the measured growth is +97,304 B (arm64-v8a) and
  +112,568 B (x86_64) for v1.37.0 including `hf.rs`; v1.37.1 is 512,352 B / 569,864 B
  (smaller than v1.37.0 by 1,680 / 928 B after the flat-row change).

Measurements (host: Windows x86_64, Rust 1.100.1 release, JDK 25; one session, mean / best):
fineweb page 1 (299,548 B, 885 rows) org.json 24.73 / 23.28 ms → Rust pure 3.55 / 3.00 ms →
`CoreNative.parseTree` through JNI 6.41 / 5.43 ms; fineweb page 2 (324,739 B, 1,000 rows)
21.97 / 18.90 → 4.05 / 3.37 → 7.70 / 6.52 ms; Trelis tree (881 B, 9 rows) 0.09 / 0.08 → 0.01 /
0.01 → 0.07 / 0.06 ms. Row checksums equal in all three tools. Ratios vary with host load
(the v1.37.0 baseline run measured 29.5–29.0 ms org.json); in this session pure Rust is about
5.4–7.0× faster and through JNI 2.9–3.9×.

Components: `appcore/src/hf.rs`, `appcore/src/bridge.rs`, `appcore/src/lib.rs`,
`appcore/Cargo.toml`, `appcore/Cargo.lock`, `CoreNative.kt`, `HfAuth.kt`, `CoreHfTest.kt`,
`libima_core.so` (both ABIs), `app/build.gradle.kts`, docs. Compatibility: data formats and
engine/tokenizer interfaces unchanged; `CoreNative.nativeParseTree` returns a flat `String[]`
(4 elements per row, same array type); tree row JSON unchanged.

Checks: `cargo test --release --offline --locked` 19 passed; build 510 `BUILD SUCCESSFUL in
3m 50s`, 0 warnings, 138 JVM tests in 20 classes, 0 failed; APK 12,346,365 bytes `196253a7…d7b1`,
versionCode 64, cert `ee3194a2…40853`; emulator (API 37, x86_64, build 510 over v1.37.0 data):
`ima_core 0.3.1 (Rust)`, `Salesforce/wikitext` 16 rows in 5.2 s, updater before
`Up to date: v1.37.1 (latest release: v1.37.0)`, after `Up to date: v1.37.1 (latest release:
v1.37.1)`, 0 crash lines; release 498935604.

## v1.37.0 — 2026-12-26

**Rust-first migration step 3a: Hugging Face tree JSON parsing moves to the Rust core, with the
Kotlin `org.json` baseline recorded first and host benchmarks.** No change to the model spec,
weights, checkpoints, data formats, dataset manifest JSON or the engine/tokenizer JNI names.
Version code 63, `ima_core` 0.3.0.

What changed and why:
- New `appcore/src/hf.rs` (`serde_json` 1.0.157): `parse_tree(body)` returns the file rows of one
  tree API page with the rules of the replaced `Datasets.fetchTree` loop (only `"type":"file"`,
  LFS size and oid when an `lfs` object exists, plain size otherwise, numeric strings and
  doubles like org.json `optLong`, a non-object element stops the page and keeps earlier rows,
  an invalid body gives no rows); `first_file(body)` replaces `HfAuth.firstFile` (non-object
  elements skipped, string path trimmed like Kotlin, cut to 512 UTF-16 code units);
  `encode_tree_row` is the JNI row text (`path \t size \t sha256 \t lfs`, escaped). Why: the
  tree parse is the bulk JSON work of the Datasets tab (up to 1,000 files per page, several
  pages) and the roadmap step named HF JSON parsing next.
- JNI: 2 new exports (21 in total): `nativeParseTree`, `nativeFirstFile`. `CoreNative.kt` adds
  `TreeFile`, fail-safe `parseTree` (decodes the escaped row text; a broken row is skipped) and
  `firstFile`. `Datasets.fetchTree` asks the core for each page and only builds the JSON rows;
  `HfAuth.firstFile` calls the core. `org.json` remains for metadata, search, manifest and
  prefs JSON (step 3b).
- Baseline first: `tools/TreeBench.java` (new) reproduces the replaced loop with org.json
  20240303 on real saved API pages. Host (Windows x86_64, Rust 1.100.1, JDK 25), mean / best:
  fineweb page 1 (299,548 B, 885 files) 31.84 / 29.50 ms → Rust pure 3.80 / 3.10 ms, JNI
  10.37 / 7.41 ms; fineweb page 2 (324,739 B, 1,000 LFS files) 34.27 / 28.96 ms → 4.02 / 3.38 ms,
  JNI 10.11 / 8.46 ms; Trelis tree (881 B, 9 files) 0.09 / 0.08 ms → 0.01 / 0.01 ms. Pure Rust
  about 8.6–9.5× faster, through JNI with the Kotlin row decode about 3.4–4.0× faster; the row
  checksum (SHA-256 over `path|size|sha256|lfs` of every row) is equal in the three
  implementations. `tools/CoreBench.java` (`-Dima.tree=`) and `examples/bench.rs`
  (`IMA_TREE_BENCH=`) extended.
- Tests: 5 new Rust tests in `hf.rs` (19 in the crate on Windows, 20 on Unix hosts); new host
  JVM test `CoreHfTest` (3 tests: parity with the replaced Kotlin loop on 10 sample bodies,
  escaped row decode, first-file rules and the 512-unit cut); `HfAuthTest` keeps its 4 tests
  through Rust. 138 JVM tests in 20 classes.
- Sizes and dependency: `libima_core.so` arm64-v8a 514,032 B (+97,304), x86_64 570,792 B
  (+112,568, mostly serde_json); APK 12,348,105 B (+108,216); `serde_json` 1.0.157 + serde
  1.0.230 in `Cargo.lock` (the cached serde 1.0.229 is yanked, so the first resolution used the
  network; later builds work `--offline --locked`).

Components: `appcore/` (`hf.rs`, `lib.rs`, `bridge.rs`, `Cargo.toml`, `Cargo.lock`,
`examples/bench.rs`), `CoreNative.kt`, `Datasets.kt`, `HfAuth.kt`, `CoreHfTest.kt`,
`libima_core.so` (both ABIs), `tools/TreeBench.java`, `tools/CoreBench.java`. Compatibility:
data formats and engine/tokenizer interfaces unchanged; `CoreNative` gains two functions; the
tree row JSON keys and their order (`path`, `size`, `sha256`, `lfs`) are unchanged.

Checks: `cargo test --release --offline --locked` 19 passed; build 509 `BUILD SUCCESSFUL in
9m 47s`, 0 warnings, 138 JVM tests in 20 classes, 0 failed; APK 12,348,105 bytes
`bc3608f3…6df98`, versionCode 63, cert `ee3194a2…40853`; emulator (API 37, x86_64, build 509
over v1.36.1 data): `ima_core 0.3.0 (Rust)`, `Salesforce/wikitext` 16 rows, `codeparrot/
github-code` 1,132 files over 2 pages (Hardware: "0 of 1132 files on disk · 0 B of
301.72 GB verified (0%)"), updater before `Up to date: v1.37.0 (latest release: v1.36.1)`,
after `Up to date: v1.37.0 (latest release: v1.37.0)`, 0 crash lines.

## v1.36.1 — 2026-12-26

**Audit fixes for Rust-first migration step 2: one core version, cap and UTF-16 checks in the
manifest verifier, corrected documentation.** No new feature; no change to the model spec,
weights, checkpoints, data formats, dataset manifest JSON or JNI interfaces (still 19 core
functions). Version code 62, `ima_core` 0.2.1.

What changed and why:
- `appcore/src/hash.rs`: `verify_manifest` enforces the 64 KiB `manifest.sha256` cap itself
  (`manifest.sha256 is too large`, before any file access), the same message as Kotlin. Why:
  the Rust copy of the cap was checked only by a test, so the two copies of the rule could
  drift. Tests: cap boundary (65,537 bytes → too large; 65,536 → checked as a manifest), a bad
  line with an emoji cut at 60 UTF-16 code units (lossy U+FFFD, the same text as Kotlin
  `take(60)`), a non-ASCII name, and the Unix descriptor test now asserts that `sha256_fd`
  closed the fd (`/proc/self/fd`).
- `CoreNative.verifyManifest` (Kotlin): fail-safe wrapper; a native failure or a broken result
  becomes an error text, never "valid".
- `CoreHashTest`: the cap and UTF-16 cases also run through JNI (still 3 test methods).
- Docs: corrected the statement that `MessageDigest` remains only in
  `StreamIdentity.hash(InputStream)` — `Update.kt` still hashes the APK (stream hash while
  downloading, `sha256Hex(File)`); it is now in the component inventory as a step-3 candidate.
  Corrected the README claim that all 135 host JVM tests call through JNI (only the native
  paths do) and the Rust test counts (8 tests in `hash.rs`: 7 on Windows, the Unix fd test on
  Unix hosts; 14 on Windows / 15 on Unix in the crate). Documented that an unreadable listed
  checkpoint file now reports the Rust error text (`cannot read <name>: cannot open …`).

Components: `appcore/` (`hash.rs`, `Cargo.toml`, `Cargo.lock`, lib version test),
`CoreNative.kt`, `CoreHashTest.kt`, `libima_core.so` (both ABIs), docs. Compatibility: data
formats, engine/tokenizer interfaces and JNI names unchanged; the only observable difference
is one more error text for an unreadable file listed in a checkpoint manifest.

Checks: `cargo test --release --offline --locked` 14 passed on Windows; build 508 `BUILD
SUCCESSFUL in 4m 13s`, 0 warnings, 135 host JVM tests in 19 classes, 0 failed; APK 12,239,889
bytes `11f39267f330184dd3e3f0699051c897403737c687d71cc924c56c21e59e864b`, versionCode 62, cert
SHA-256 `ee3194a2…40853`; emulator (API 37, x86_64, build 508 over v1.36.0 data): `ima_core
0.2.1 (Rust)`, SAF re-download of the 603.3 KB wikitext parquet verified by the Rust descriptor
hash, manifest 5 verified files · 2.9 MB, 0 crash lines; updater before `Up to date: v1.36.1
(latest release: v1.36.0)`, after `Up to date: v1.36.1 (latest release: v1.36.1)`.

## v1.36.0 — 2026-12-26

**Rust-first migration step 2: streaming SHA-256 hashing and checkpoint manifest verification
in the Rust core, with the Kotlin/Java baseline recorded first and host benchmarks.** No change
to the model spec, weights, checkpoints, data formats, dataset manifest JSON or the
engine/tokenizer JNI interfaces.

- **Rust core `ima_core` 0.2.0** — new `appcore/src/hash.rs` (crate `sha2` 0.10.9): streaming
  SHA-256 of a file, a byte reader and an open file descriptor (`sha256_fd` takes ownership and
  always closes the descriptor; 64 KiB buffer) and `verify_manifest(dir, text)` with the full
  checkpoint manifest rules and error messages of the replaced Kotlin code (line format
  `<64 lowercase hex>  <name>`, UTF-16 length and `take(60)`, plain names, no duplicate names,
  every listed file present with that SHA-256, the five blob sizes, listed non-empty
  `state.json`, `IMAEIDX1` magic). 7 new Rust tests (14 total).
- **JNI**: 3 new exports (19 in total): `nativeSha256File`, `nativeSha256Fd`,
  `nativeVerifyManifest`; hash results cross as `String[3]` (hex, bytes, error). `CoreNative.kt`
  adds `FileHash`, fail-safe parsing, `sha256File(path)`, `sha256Fd(fd)`,
  `verifyManifest(dir, text)`.
- **Kotlin callers**: `Datasets.sha256File(File)` and the SAF verify step of `Datasets.download`
  call Rust; a SAF document is hashed through a detached file descriptor
  (`openFileDescriptor(uri, "r")` → `detachFd()`), read once and never copied. `CheckpointStore.verifyManifest`
  keeps the 64 KB size cap, reads the manifest and throws `BadArchive` with the Rust message
  (dead Kotlin `HEX64_RE` and `BLOB_SIZES` removed). `StreamIdentity.hash(File)` uses the Rust
  file hash. Kotlin `MessageDigest` remains only in `StreamIdentity.hash(InputStream)`.
- **Benchmark (host, same 64 MiB file, SHA-256 `a271990038660ae044c9d479cc40f7c49602c732551943b85244b27b685d1687`)**:
  the replaced Java code (`tools/HashBench.java`: MessageDigest SHA-256, 64 KiB buffer,
  `"%02x".format`) 124–134 ms (500–542 MB/s); Rust `sha256_file` 85–96 ms (696–788 MB/s);
  through JNI 90.0 ms best; one `verify_manifest` of 67,222,364 bytes in six files 88–93 ms
  (through JNI 88.2 ms). About 1.4–1.5× faster on this x86_64 host; the 4–8 µs JNI cost is
  negligible for file-sized calls. Buffer sweep 64 KiB–1 MiB within noise; 64 KiB kept. Not
  measured on a phone.
- **AArch64 hardware SHA-256**: the `sha2` crate's SHA-2 extension backend (`asm-aarch64`
  feature, runtime detected, software fallback) is enabled for aarch64 targets only; host and
  x86_64 builds use the built-in SHA-NI backend and need no C compiler. `llvm-objdump` shows
  `sha256h`/`sha256su0`/`sha256su1` in the arm64 library and SHA-NI instructions in the x86_64
  library. The aarch64 Android build now also needs the NDK clang and `llvm-ar` (documented).
- **Tooling fix**: `tools/CoreBench.java` still called the six-argument `nativeWithResult` from
  v1.35.0 and did not compile against v1.35.1; it now passes the base level and adds the step 2
  benchmarks.
- **Tests**: new host JVM test `CoreHashTest` (3 tests: known SHA-256 values, error results,
  generated checkpoint manifest verify and fault messages). 135 JVM tests in 19 classes; 14
  Rust tests. Build 507: 3m 55s, 0 warnings; APK 12,239,749 bytes, SHA-256
  `7f148360a5da270fa312da6007cd0fa9b22bc832bd0271e58e49b4d07c381fa1`, versionCode 61;
  `libima_core.so` arm64-v8a 416,840 B, x86_64 458,192 B; engine and tokenizer libraries
  unchanged.
- **Emulator (API 37, x86_64, build 507 over v1.35.1 data)**: System checks subtitle
  "Computed by the Rust core: ima_core 0.2.0 (Rust)."; a 603.3 KB LFS file
  (`Salesforce/wikitext`, `wikitext-2-v1/validation-00000-of-00001.parquet`) downloaded to the
  microSD SAF folder was verified by the Rust descriptor hash against the Hugging Face
  SHA-256 ("Download finished: 1/1 files verified → microSD (SDCARD)."); manifest "5 verified
  files · 2.9 MB · 0 duplicates"; 0 crash lines; updater `Up to date: v1.36.0 (latest release:
  v1.36.0)`.
- **Compatibility**: minSdk 29, both ABIs, data formats and JNI interfaces unchanged. Rollback
  is the previous Kotlin `MessageDigest` loops; no data or engine interface depends on the new
  functions.

## v1.35.1 — 2026-12-26

**Audit fixes for the v1.35.0 Rust core step 1.** No change to the model spec, weights,
checkpoints, data formats or the engine/tokenizer JNI interfaces.

- **`withResult` keeps the row level across JNI.** The v1.35.0 bridge rebuilt the row with
  `level = OK`, so a VALID result on a WARN/BAD/INFO base row would have turned it OK (not
  reachable today, but a parity defect). `CoreNative.nativeWithResult` takes the base `level`
  (`CoreNative.nativeWithResult(title, chip, detail, percent, level, status, text)`); Rust
  `Level::from_ordinal` maps 0 OK, 1 WARN, 2 BAD, 3 INFO (other → INFO); a VALID result keeps
  chip, percent and level, a failed result still turns the row to WARN with percent 0. Rust
  tests cover WARN/BAD/INFO base rows; Kotlin assertions added to `tokenRowAndResult`.
- **`maskToken` counts UTF-16 code units** like Kotlin `String.length`, `take(7)` and
  `takeLast(4)` (ASCII tokens unchanged; a 4-emoji token with 11 UTF-16 units is tested).
- **Fail-safe row parsing**: `SystemChecks.check` parses percent and level with defaults (bad
  percent → 0, bad level → INFO, clamped index) instead of throwing on a bad ordinal.
- **Dead labels removed**: `STORAGE_TITLE`, `TOKEN_TITLE`, `CPU_TITLE`, `RAM_TITLE` in
  `SystemChecks.kt` had no callers; only `VULKAN_TITLE` and `OPENCL_TITLE` remain.
- **Portable `buildCoreHost`**: `cargo build --release --locked --lib` (no `--offline`), so a
  fresh clone can fetch the crates once while `Cargo.lock` stays exact; the native-access
  comment states that the test JVM is the Gradle JVM (no Java toolchain is configured).
- **Benchmark harness committed**: `tools/CoreBench.java` is the JNI benchmark (commands in
  its header and in `docs/RUST_MIGRATION.md`); the JNI boundary cost is stated as the measured
  range, about 4–8 µs per call that passes strings or returns a `String[]` (4.0–8.4 µs).
- **Roadmap corrected** (audit advice): step 2 is dataset data processing — manifest
  scan/verify and SHA-256 hashing of downloaded files — with the Kotlin baseline recorded
  before the port; HF JSON parsing and the form/parse modules follow after that.
- Crate `ima_core` 0.1.1; `libima_core.so` arm64-v8a 373,336 B, x86_64 408,720 B (NDK
  28.2.13676358, Android 29, stripped).
- Build 506: BUILD SUCCESSFUL in 3m 24s, 0 warnings, 132 host JVM tests in 18 classes, 0
  failed, `cargo test --release` 7 passed; APK 12,193,737 bytes, SHA-256
  `a9dbda6406bf60d6c5192549ee155898f12236780f9a2f2054f580793d3e023e`, versionCode 60.
- Emulator (API 37, x86_64, build 506 over v1.35.0 data; crash buffer cleared): System checks
  subtitle "Computed by the Rust core: ima_core 0.1.1 (Rust)."; Storage target `PARTLY
  INTERNAL` 99%, Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk ·
  2.3 MB of 2.4 MB verified (99%) · not gated"), token `NOT SET`, RAM "used 1.82 GB of
  3.82 GB · available 2.00 GB"; Settings → dummy token `hf_invalidtoken123` → Save token →
  `SET` → `Test token` → chip `REJECTED`, detail adds "Token rejected (HTTP 401). Check the
  token, or make a new read token on huggingface.co/settings/tokens."; Clear token → `NOT
  SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.1 (latest release: v1.35.0). / Last check: 2026-12-26 12:00:16`, after publish
  2026-12-26 12:01:45 still `latest release: v1.35.0` (endpoint lag), then `Up to date: v1.35.1 (latest release: v1.35.1). / Last check: 2026-12-26 12:03:24`.

## v1.35.0 — 2026-12-26

**Rust-first migration, step 1: Rust core crate and System checks in Rust.** No change to the
model spec, weights, checkpoints, data formats, or the engine and tokenizer JNI interfaces.

- **New crate `appcore/`** (package `ima_core` 0.1.0, `cdylib` + `rlib`, dependency `jni`
  0.21 only): `src/lib.rs` holds the pure functions of the Hardware-tab System checks card
  (`fmt_bytes` with Java-compatible half-up fixed formatting, `percent_of`, `bar`,
  `mask_token`, `gated`, `gated_note`, `storage`, `dataset`, `token`, `token_testing`,
  `with_result`, `gpu_no_data`, `vulkan`, `opencl`, `cpu`, `ram`, `Check::fields`), no Android
  or JNI types, 7 host unit tests; `src/bridge.rs` has 16 JNI exports for
  `com.iqmax.ima.CoreNative` (a row crosses as `String[5]`: title, chip, detail, percent
  decimal text, level ordinal); `examples/bench.rs` is the host benchmark.
- **`SystemChecks.kt` is a thin wrapper** (101 lines, was 157) over the new `CoreNative.kt`
  with the same API (including the default arguments of `token`), so `HardwareScreen` and all
  callers are unchanged. `withResult` passes an explicit status number (0 VALID, 1 REJECTED,
  2 NO_ACCESS, 3 NOT_CHECKED); an unknown status in Rust becomes `NOT CHECKED` (never green).
  The System checks card subtitle now reads "Computed by the Rust core: ima_core 0.1.0 (Rust)."
- **Host test path**: Gradle task `buildCoreHost` runs `cargo build --release --offline --lib`
  in `appcore/` and sets the system property `ima.core.dir` for the unit-test JVM; `CoreNative`
  loads the host library when `System.loadLibrary("ima_core")` fails. The six existing
  `SystemChecksTest` tests (unchanged) now test the Rust code through JNI — the parity tests
  for the port. On JDK 24+ the test task adds `--enable-native-access=ALL-UNNAMED` to keep the
  test log free of the restricted-method warning.
- **Android libraries**: `libima_core.so` built with NDK 28.2.13676358 for
  `aarch64-linux-android` and `x86_64-linux-android` (Android 29 / Android 10), stripped:
  arm64-v8a 372,872 B, x86_64 408,112 B. Packaged libs: engine 1,218,008 / 1,243,624 B
  (unchanged), tokenizer 548,896 / 605,584 B (unchanged), core 372,872 / 408,112 B.
- **Benchmarks (host only: Windows x86_64, Rust 1.100.1 release with `opt-level = 3` and thin
  LTO, JDK 25)**: pure Rust (1,000,000 iterations after 100,000 warm-up): storage row
  2,088.7 ns, dataset 1,569.6 ns, token 1,178.5 ns, `withResult` 1,255.8 ns, Vulkan 250.0 ns,
  OpenCL 207.4 ns, CPU 745.4 ns, RAM 1,167.4 ns, whole card refresh (7 rows + 2 bar values)
  7,937.2 ns. Through JNI from Java (100,000 iterations after 20,000 warm-up): `percentOf`
  65.2 ns, `bar` 90.3 ns, `maskToken` 3,008.7 ns, storage row 9,189.2 ns, dataset 7,379.8 ns,
  token 9,588.4 ns, `withResult` 7,579.5 ns, Vulkan 6,219.9 ns, OpenCL 4,875.3 ns, CPU
  4,707.6 ns, RAM 5,734.8 ns, whole card 47,504.6 ns. Reading: the JNI boundary costs about
  4–7 µs per call that passes strings or returns a `String[]`; the pure card (7.9 µs) and the
  JNI card (47.5 µs) are both far below the 1.5 s tick, and the old Kotlin `String.format` code
  was of the same order — this step is an architecture gain, not a speed gain.
- **New `docs/RUST_MIGRATION.md`**: code inventory and sizes (Kotlin 43 files 8,617 lines;
  Kotlin tests 18 files 2,253 lines; Rust core 926 lines; Rust tokenizer 1,254 lines; C++ engine
  9 sources + 7 headers, 5,388 lines), criteria, per-component decisions (what stays Kotlin,
  what moves in steps 2–4, which C++ engine modules are candidates for step 5 and which stay
  C++ until bit-exact parity and phone benchmarks exist), step 1 record, benchmarks, roadmap,
  compatibility and rollback, build commands.
- **Builds**: 505. (a) 4m 2s BUILD SUCCESSFUL, 132 tests, 0 failed, one Gradle deprecation
  warning (`tasks.registering(Exec::class)` → `tasks.register<Exec>("buildCoreHost")`);
  (b) 2m 10s, 0 warnings, JDK 25 test JVM printed its restricted-method warning for
  `System.loadLibrary`; (c) 2m 57s, subtitle wording; (d, final) 2m 30s, BUILD SUCCESSFUL,
  0 warnings, 132 tests in 18 classes, 0 failed; `cargo test --release` 7 passed; APK
  12,193,217 bytes, SHA-256
  `4847b62c7e40e8f36446b2917ee0c14b96bcd833f6aaee710be5f8076786ae98`, versionCode 59.
- **Emulator (API 37, x86_64, build 505 over v1.34.1 data; crash buffer cleared)**: System
  checks subtitle ends "Computed by the Rust core: ima_core 0.1.0 (Rust)." (library loaded on
  the device); rows: Storage target `PARTLY INTERNAL` 99%, Dataset `Dataset:
  Trelis/tiny-shakespeare` `99%` ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not
  gated"), token `NOT SET`, Vulkan `PROBE ONLY`, OpenCL `NO LOADER`, `App CPU`, RAM `46%`
  ("used 1.76 GB of 3.82 GB · available 2.06 GB"); Settings → dummy token
  `hf_invalidtoken123` → Save token → `SET` → `Test token` → chip `REJECTED`, detail adds
  "Token rejected (HTTP 401). Check the token, or make a new read token on
  huggingface.co/settings/tokens."; Clear token → `NOT SET`; 0 `iqmax` lines in
  `logcat -b crash`; updater before `Up to date: v1.35.0 (latest release: v1.34.1). / Last check: 2026-12-26 11:44:52`, after publish 2026-12-26 11:46:51 still
  `latest release: v1.34.1` (endpoint lag), then `Up to date: v1.35.0 (latest release: v1.35.0). / Last check: 2026-12-26 11:48:35`.

## v1.34.1 — 2026-12-26

**Audit fixes for the v1.34.0 System checks card.** No change to the model spec, weights,
checkpoints or engine libraries.

- **Gated dataset access is really tested.** `Test token` checks access to the last inspected
  gated dataset, not only the token: new `HfAuth.checkAccess(token, id, sha)` takes the first
  file of the top-level dataset tree and sends a one-byte ranged download request
  (`resolve/<rev>/<file>`, no redirects followed). 200/206 or a redirect (301/302/303/307/308)
  = access OK; 401/403 = chip `NO ACCESS` (warn, empty bar) with "Access to the gated dataset:
  no access (HTTP 401). The token is invalid, or this account has not accepted the dataset's
  terms. Check the token, and accept the terms on the dataset's huggingface.co page." The token
  row then names the inspected gated dataset ("Inspected dataset lmsys/lmsys-chat-1m: gated:
  auto (a token may be needed). Test token checks whether the token can open it."). The
  dataset metadata (id, gated, sha) is saved as `DatasetSummary.Meta` in prefs key
  `datasets_meta_json` by `DatasetsScreen.renderMeta`, so a gated dataset is known even when
  its listing fails. Non-gated datasets keep the whoami-v2 check.
- **Storage target shows where the verified files really are.** `DatasetSummary.Stored` now
  splits the verified manifest bytes by the manifest `storage` field (`saf` = the chosen SAF
  folder, `app` = internal app storage). With the microSD card as target and internal files
  present, the row turns to `PARTLY INTERNAL` / `IN INTERNAL` (warn) and says how many files
  and bytes are in internal app storage (download them again to move them to the card). On the
  emulator 2 of the 4 verified Trelis files (1.2 MB) were in internal storage, so v1.34.0's
  `MICROSD` was not the whole truth and the card now reads `PARTLY INTERNAL`.
- **Typed token results.** `HfAuth.Result` carries `Status` (`VALID`, `REJECTED`, `NO_ACCESS`,
  `NOT_CHECKED`); `SystemChecks.withResult(c, result)` maps the status to the chip instead of
  matching English text. `HfAuth.check(token)` no longer takes an unused `Context`.
- **CPU window.** `CpuSampler.percent` gives -1 for a window over 4 s (`MAX_WINDOW_MS`) so the
  row reads `SAMPLING` after the tab or app was away instead of a wrong percentage for one
  tick; the row title is `App CPU` and the CPU detail is N% of one core since the last
  refresh. The Live telemetry line says "device CPU load unavailable (Android 8+ blocks
  /proc/stat for apps)".
- **Token result race.** A test result is shown only for the token it was made with; a token
  cleared or changed during the check does not paint a stale row. One owner for the GPU row
  titles; one no-data helper for the GPU rows.
- Tests: `HfAuthTest` 4, `DatasetSummaryTest` 3, `SystemChecksTest` 6, `CpuSamplerTest` 2 →
  132 tests in 18 classes.
- Build 504: first run 3m 26s failed one new test expectation only (permission-lost storage
  case with internal files in the test data); rerun after the test-data fix BUILD SUCCESSFUL
  in 1m 9s, 0 warnings, 132 tests, 0 failed. APK 11,818,876 bytes, SHA-256
  `366a9cf6b689e13f32498d2772913855ee299c9073aa329ef650c28a5d40a03c`, versionCode 58.
- Emulator (API 37, x86_64, build 504 over v1.34.0 data; crash buffer cleared): Storage target
  `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99%
  free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB are in internal app storage
  (download them again to move them to the microSD card)"), Dataset `Dataset:
  Trelis/tiny-shakespeare` 99% not gated, token `NOT SET`, Vulkan `PROBE ONLY`, OpenCL `NO
  LOADER`, `App CPU` `8%` / `7%`, RAM `47%` (`used 1.83 GB of 3.82 GB · available 1.99 GB`).
  Datasets tab → Add by ID `lmsys/lmsys-chat-1m` → metadata "Revision
  200748d9d3cd… License: (not declared in cardData) Gated: auto", listing 8 files (1.39 GB);
  Hardware: Dataset `Dataset: lmsys/lmsys-chat-1m` `0%` ("0 of 8 files on disk · 0 B of 1.39 GB
  verified (0%) · gated: auto (a token may be needed)"), token row adds "Inspected dataset
  lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether the token
  can open it.". Settings → dummy token `hf_invalidtoken123` → Save token → Hardware `SET` with
  the gated line → `Test token` → chip `NO ACCESS`, bar empty, detail adds "Access to the gated
  dataset: no access (HTTP 401). The token is invalid, or this account has not accepted the
  dataset's terms. Check the token, and accept the terms on the dataset's huggingface.co
  page." Clear token → `NOT SET`; Datasets → Add by ID `Trelis/tiny-shakespeare`, tick
  `.gitignore` → `Selected: 1 files · 8 B`; search field back to `fineweb`; Hardware: Dataset
  Trelis `99%` not gated, token `NOT SET` without the gated line; 0 `iqmax` lines in
  `logcat -b crash`; updater before `Up to date: v1.34.1 (latest release: v1.34.0). / Last check: 2026-12-26 11:15:04`, after publish 2026-12-26 11:17:06 still
  `latest release: v1.34.0` (endpoint lag), then `Up to date: v1.34.1 (latest release: v1.34.1). / Last check: 2026-12-26 11:17:49`.

## v1.34.0 — 2026-12-26

**Hardware tab: System checks card with percentage bars.** Seven live checks at the top of the
Hardware tab, each with a title, a status chip, a detail line and a percent bar; no change to
the model spec, weights, checkpoints or engine libraries.

- **Storage target (microSD?)** — `MICROSD` when datasets go to the removable microSD card via
  the SAF folder (free percent bar, label, stored dataset files and bytes), `INTERNAL` or
  `NOT MICROSD` (warn), `PERMISSION` (bad) when the folder permission is lost. `Storage.usage`
  now also returns `targetOk`.
- **Dataset: percentage of all files** — the last inspected dataset (new `DatasetSummary`,
  saved by `DatasetsScreen` after each successful listing: id, file count, total bytes, gated
  flag; no file names) against the verified manifest bytes: `4 of 9 files on disk · 2.3 MB of
  2.4 MB verified (99%) · not gated`, chip `99%` / `COMPLETE`, bar = verified ÷ all bytes; the
  gated flag is shown (`not gated`, `gated: auto`, `GATED (manual): needs a Hugging Face token
  with access`).
- **Hugging Face token** — `NOT SET` with the exact place: Settings → Hugging Face access →
  field `hf_…` → Save token; `SET` with the masked token (`hf_inva…n123`). New `HfAuth`:
  `Test token` calls `https://huggingface.co/api/whoami-v2` with the saved token; valid →
  "Token valid: user <name> · token role <role>"; 401 → chip `REJECTED` (warn, empty bar);
  403 → `NO ACCESS`; network error → `NOT CHECKED`; any failed check turns the row to WARN.
- **Vulkan GPU** — bar over the probe stages (loader 1/3, device 2/3, compute backend 3/3):
  `PROBE ONLY` 66% on the emulator with the full device name; `READY` 100% if a compute backend
  exists; `NO LOADER` / `NO DEVICE` (warn). `OpenCL GPU` — loader/device/kernel build/kernel
  result (0/25/50/75/100%): `NO LOADER` on the emulator; `KERNEL OK` with the matvec time.
- **CPU load** — app process CPU in percent of one core since the last refresh (new
  `CpuSampler`: `android.os.Process.getElapsedCpuTime()` against the wall clock). Android 8+
  blocks `/proc/stat` for apps with SELinux (the denial is hidden), so no normal app can read
  whole-device CPU load: the first attempt with a `/proc/stat` sampler stayed on "sampling" on
  the device, and the card now says in the detail line "App CPU: N% of one core since the last
  refresh (Android 8+ blocks whole-device CPU load for apps)". The Live telemetry line says
  "unavailable (Android 8+ blocks /proc/stat for apps)" instead of "sampling".
- **RAM** — used of total with the used percent bar and available bytes (native telemetry).
- New pure files and host tests: `SystemChecks.kt` (`SystemChecksTest`, 6 tests), `HfAuth.kt`
  (`HfAuthTest`, 2), `DatasetSummary.kt` (`DatasetSummaryTest`, 2), `CpuSampler.kt`
  (`CpuSamplerTest`, 2) → 129 tests in 18 classes.
- Build (503, final): BUILD SUCCESSFUL in 2m 58s, 0 warnings, 129 tests in 18 classes, 0
  failed. APK 11,808,172 bytes, SHA-256
  `e862274fa0b9c4b5d21197a4afeed04408b9c8cee14ec0d53973dac9b938f709`, versionCode 57.
  Earlier builds of this version: 3m 47s (127 tests), then 3m 11s and 2m 53s (129 tests); the
  emulator runs changed the Vulkan name cut, the CPU source and the REJECTED chip.
- Emulator (API 37, x86_64, final build over v1.33.1 data; crash buffer cleared): System
  checks rows: Storage target `MICROSD` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of
  510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB"), Dataset `Dataset:
  Trelis/tiny-shakespeare` 99% ("4 of 9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not
  gated"), Hugging Face token `NOT SET`, Vulkan GPU `PROBE ONLY` ("Vulkan loader: yes ·
  devices: 1 · Goldfish GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no
  (probe only in v1; training and inference run on the CPU backend)."), OpenCL GPU `NO
  LOADER`, CPU load `5%` / `8%` ("App CPU: 8% of one core since the last refresh (Android 8+
  blocks whole-device CPU load for apps)."), RAM `45%` / `46%`. Datasets tab re-inspected
  Trelis → `Loaded 9 files…`; back to Hardware → the Dataset row above. Settings → dummy token
  `hf_invalidtoken123` → Save token → row `SET` ("Saved token hf_inva…n123 (app-private
  preferences, sent only to huggingface.co). Tap Test token to check it."); `Test token` →
  chip `REJECTED`, bar empty, detail adds "Token rejected (HTTP 401). Check the token, or make
  a new read token on huggingface.co/settings/tokens."; Clear token → `NOT SET`; 0 `iqmax`
  lines in `logcat -b crash`; updater before `Up to date: v1.34.0 (latest release: v1.33.1). / Last check: 2026-12-26 10:53:08`, after publish 2026-12-26 10:54:12 still
  `latest release: v1.33.1` (endpoint lag), then `Up to date: v1.34.0 (latest release: v1.34.0). / Last check: 2026-12-26 10:54:40`.

## v1.33.1 — 2026-12-26

**Audit fixes for v1.33.0 (Datasets download batch).** No change to the model spec, weights,
checkpoints, engine libraries or the saved forms.

- The one-batch rule now lives in the owner: `DatasetsDownloads.begin(text)` returns false when
  a batch is already running, and `beginDownload()` shows the toast `A download is already
  running` on false (before, the check was copied in `startDownload()` and `beginDownload()`).
  `startDownload()` keeps an early `running` check only to avoid opening the microSD folder
  dialog.
- The download worker now runs on the application context (`act.applicationContext`) for
  `Datasets.download`, so a recreated activity is not held by a running batch; the status line
  and the manifest refresh reach the current screen through `DatasetsDownloads.ui`.
- Docs corrected: `TESTING` said `117 tests (13 + DownloadTextTest 2)` (now `117 tests (115 +
  DownloadTextTest 2, 14 classes)`); `PROJECT_STATUS` and the release notes now state that if
  the app process dies during a batch the worker dies with it and the next `Download selected`
  resumes from the `.part` file, and that changing the storage folder during a batch lets
  `Datasets.download` read the new folder for the remaining files while the batch line keeps
  the target named at the start. A tap in the short gap between the worker's end and the
  main-thread `finish()` can still show the busy toast once (harmless).
- Build 502: BUILD SUCCESSFUL in 3m 34s, 0 warnings, 117 host tests in 14 classes, 0 failed.
  APK 11,781,960 bytes, SHA-256
  `bbdf9a3e97aef6e732a6582a89b7fea57a838f90929d57b2b32fd97bc09ca8ff`, versionCode 56.
- Emulator (build 502 over v1.33.0 data; crash buffer cleared): fresh process → Datasets: no
  download line, `Loaded 9 files…`, manifest 4 verified files, `Selected: 1 files · 8 B`;
  tick `train.csv` (`Selected: 2 files · 1.2 MB`), `Download selected` → `Downloading 1/2 →
  microSD (SDCARD): .gitignore` / `0 B / 8 B`, a second tap 0.4 s later → toast `A download is
  already running`; Dashboard → Datasets → `Download finished: 2/2 files verified → microSD
  (SDCARD).` above the manifest `4 verified files · 2.3 MB · 0 duplicates`; untick `train.csv`,
  force-stop, relaunch → no download line (new process), manifest 4 verified files,
  `.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`;
  updater before `Up to date: v1.33.1 (latest release: v1.33.0). / Last check: 2026-12-26 10:11:00`, after publish 2026-12-26 10:13:59 still `latest release: v1.33.0`
  (endpoint lag), then `Up to date: v1.33.1 (latest release: v1.33.1). / Last check: 2026-12-26 10:14:20`.

## v1.33.0 — 2026-12-26

**Datasets-tab downloads: one batch at a time, and the batch has its own status line that
survives a tab switch.** No change to the model spec, weights, checkpoints, engine libraries or
the saved forms.

- Before: the download messages were written into the Datasets screen's `Transfer status`
  line, which inspect, search and restore messages also use. If the batch finished while
  another tab was open, the rebuilt Datasets tab showed only `Idle.` / `Loaded 9 files…` and
  the result was lost. A second tap on `Download selected` during a batch started a second
  worker thread on the same `.part` files.
- New `DatasetsDownloads` (process-wide object, like `CheckpointJobs`): `running` flag, last
  `status` text, the attached screen (`Ui.downloadStatus` / `Ui.downloadDone`). `Download
  selected` refuses a second start while a batch runs (toast `A download is already running`).
  The batch posts its progress and final line through it; the Datasets screen shows that line
  in its own label under the status line (`downloadText`, hidden until a batch runs in this
  process), so inspect, search and restore notes do not overwrite it and the last result is
  shown again after a tab switch. The manifest line refreshes when the batch ends.
- New `DownloadText` (pure Kotlin, host-tested): `IDLE`, `BUSY`, `begin(files, target)` =
  `Downloading 2 file(s) → microSD (SDCARD)…`, `progress(index, files, target, path, have,
  total)` = `Downloading 2/2 → microSD (SDCARD): train.csv` and `1.2 MB / 1.2 MB` on the next
  line, `failed(path, error)`, `finished(ok, files, target)` = `Download finished: 2/2 files
  verified → microSD (SDCARD).`. New `DownloadTextTest` (2 tests: the batch lines and the
  idle/busy texts).
- Docs: removed a duplicated v1.32.1 section in `CHANGELOG` and a duplicated v1.32.1 sentence
  in `PROJECT_STATUS` (left by the v1.32.1 doc script rerun).
- Build 501: the first run (3m 13s) had the download text on the shared status line; the
  emulator run showed the restore note `Loaded 9 files for Trelis/tiny-shakespeare` overwrote
  it, so the download batch got its own line and the build was rerun: BUILD SUCCESSFUL in 3m
  4s, 0 warnings, 117 host tests in 14 classes, 0 failed. APK 11,781,904 bytes, SHA-256
  `a4d7af1791f846c6fc10cd422922013503fb64374fa7b37279752a3610a761ef`, versionCode 55.
- Emulator (build 501 over v1.32.1 data; crash buffer cleared): fresh process → Datasets: no
  download line, `Loaded 9 files…`, manifest 4 verified files; `Download selected` → the line
  shows `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`; a second tap 0.4 s
  later → toast `A download is already running`, batch not restarted; Dashboard → Datasets →
  `Download finished: 2/2 files verified → microSD (SDCARD).` above the manifest `4 verified
  files · 2.3 MB · 0 duplicates` (the batch finished while Dashboard was open); untick
  `train.csv` → `Selected: 1 files · 8 B`, the download line stays; force-stop, relaunch →
  no download line (new process), manifest 4 verified files, selection restored; 0 `iqmax`
  lines in `logcat -b crash`; updater before `Up to date: v1.33.0 (latest release: v1.32.1). / Last check: 2026-12-26 09:52:48`; after publish, 2026-12-26 09:56:30 still
  `latest release: v1.32.1` (endpoint lag); then `Up to date: v1.33.0 (latest release: v1.33.0). / Last check: 2026-12-26 09:58:29`.

## v1.32.1 — 2026-12-26

**Audit fixes for v1.32.0 (saved Datasets search results).** No change to the model spec,
weights, checkpoints, engine libraries or the saved form keys.

- The Datasets tab now opens on the saved results after a relaunch. Before, a restored dataset
  inspection scrolled the tab down to the dataset card, so the saved results and their caption
  sat off-screen above it. v1.32.1: `inspect(..., scroll = ...)` and a `pendingScroll` flag
  make a restored inspection scroll to the dataset card only when no saved search results are
  shown; the dataset is still inspected and its file selection restored below the saved
  results. A fresh Inspect from the catalogue or a saved row scrolls to the dataset card as
  before.
- `Datasets.search` passes downloads and likes on as `Long` (`optLong`), not `Int`, so a count
  above 2,147,483,647 reaches `DatasetsResults.intOf` and clamps to 1,000,000,000 instead of
  wrapping to a negative `Int` and showing 0.
- `DatasetsResults.fromSearch` now needs a string id (like `fromJson`); a row with a missing or
  numeric id is dropped. `intOf` is a short `Number` check; `Row` has no unused default
  arguments. `DatasetsResultsTest`: one numeric-id row added to the drop check.
- Docs corrected: removed the false "README test list gained `NetErrorTest`" sentence in
  `DEVELOPMENT_LOG` (README already listed it), the stale "search results list" example in
  `PROJECT_STATUS` (now "catalogue scroll position"), a duplicate timestamp in the updater
  lines, and the "20 live rows" wording (now "the 20-row result list, 14 rows visible above the
  fold", which is what the screenshots show).
- Build 500: BUILD SUCCESSFUL in 3m 57s, 0 warnings, 115 host tests in 13 classes, 0 failed.
  APK 11,779,156 bytes, SHA-256
  `3445f51bdf3c57f382b484adf154fa7b4ed4773fae6dc057bd33dc9096c9b2b4`, versionCode 54.
- Emulator (build 500 over v1.32.0 data; crash buffer cleared): relaunch → Datasets opens at
  the top on `Saved results for "fineweb" · 2026-12-26 08:55 — tap Search to refresh` (no
  swipes), 14 rows above the fold; scroll to the bottom → `Files (9)`, `.gitignore` checked,
  `Selected: 1 files · 8 B`, `Loaded 9 files for Trelis/tiny-shakespeare`; scroll to the top,
  Search online → live rows, no caption, counts unchanged, saved results replaced (new time
  09:21); 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.32.1 (latest release: v1.32.0). / Last check: 2026-12-26 09:19:29`, after publish
  09:23:23 still `latest release: v1.32.0` (endpoint lag), then `Up to date: v1.32.1 (latest release: v1.32.1). / Last check: 2026-12-26 09:24:19`.

## v1.32.0 — 2026-12-26

**The Datasets tab remembers the last search results.** No change to the model spec, weights,
checkpoints, engine libraries or the existing saved forms.

- New `DatasetsResults.kt` (pure `org.json` logic; saved in the app settings under
  `datasets_results_json`): the query of the last search that returned rows, when it ran (epoch
  milliseconds) and up to 20 rows (id, downloads, likes). Rows come from `Datasets.search`
  (limit 20, sorted by downloads). Limits: query and ids are trimmed (query ≤ 200 characters,
  id ≤ 200), empty and repeated ids are dropped (the first place stays), downloads and likes
  are clamped to `0..1,000,000,000` (any JSON number is read through `Double`, so a count above
  1e9 clamps instead of wrapping), at most 20 rows. Missing or invalid stored fields fall back
  to the defaults; a non-object row is skipped.
- `DatasetsScreen` renders the saved rows in `build()` with the caption `Saved results for
  "fineweb" · 2026-12-26 08:55 — tap Search to refresh` (the time is shown when `savedAt > 0`).
  A search that returns rows replaces the saved results (live rows have no caption); a search
  with no rows (no hits or offline: `No results or network unavailable.`) leaves the saved rows
  in place, so an offline tap on `Search` does not erase them.
- Tests: new `DatasetsResultsTest` (3 tests: `fromSearch` mapping and clamps, 20-row cap and
  round trip, bad stored values). 115 host tests in 13 classes, 0 failed.
- Build 499: the first run failed 2 of the new test expectations (`JSONObject.optInt` returned
  0 for a `Long`/`BigDecimal` count in the host `org.json`); fixed by reading any JSON number
  as `Double` and clamping. Rerun BUILD SUCCESSFUL in 2m 22s, 0 warnings. APK 11,779,452 bytes,
  SHA-256 `e36e8f724f645ba254fe92afbbc0a41a8abffccec2431fe328ef02ebb772db37`, versionCode 53.
- Emulator (build 499, installed over v1.31.2 data; crash buffer cleared): Search `fineweb`
  online → the result list (limit 20; 14 rows visible above the fold), no caption; relaunch → Datasets: saved rows with the caption, dataset
  restored (`.gitignore` checked, `Selected: 1 files · 8 B`); airplane mode on (ping `unknown
  host`), relaunch → saved rows visible offline, no crash; offline Search → `No results or
  network unavailable.`, relaunch offline → saved rows shown again; online again, relaunch →
  saved rows at the top, `Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked,
  `Selected: 1 files · 8 B`; 0 `iqmax` lines in the crash log; updater before `Up to date: v1.32.0 (latest release: v1.31.2). / Last check: 2026-12-26 09:01:45`,
  after `Up to date: v1.32.0 (latest release: v1.32.0). / Last check: 2026-12-26 09:05:42`.

## v1.31.2 — 2026-12-26

**Hardening from the v1.31.1 audit: one network error text for all Datasets requests.** No change
to the model spec, weights, checkpoints, engine libraries or the saved forms.

- `Datasets.get()` catches `IOException` only and disconnects the connection in a `finally`
  block (v1.31.1 used `runCatching`, which also hid non-network errors and did not disconnect
  after an exception). The redundant `runCatching` around the datasets-server splits request in
  `fetchMeta` is removed.
- New `NetError.kt` (pure Kotlin; `NetErrorTest`): `NetError.TEXT` = `network unavailable (no
  connection or timeout)`; `NetError.text(e)` returns `TEXT` for `UnknownHostException`,
  `SocketException` (connection refused, no route) and `SocketTimeoutException`, and the
  exception's own message otherwise, so a local file error is not reported as a network error.
  `Datasets.NET_ERROR` = `NetError.TEXT`.
- `download()` and `downloadToFile()` (`Download selected`) return `NetError.text(e)` on failure
  instead of the raw exception message, so an offline download reads `network unavailable (no
  connection or timeout)` like Inspect, Search and the restore. The `DatasetsForm.keepListed`
  comment now says that it clamps (sanitises) its input.
- Doc correction: the README v1.31.0 emulator row now says `0 app crashes online (offline
  restore crashed; fixed in v1.31.1)`.
- Tests: new `NetErrorTest` (2 tests: network exceptions → `TEXT`; other exceptions keep their
  message). 112 host tests in 12 classes, 0 failed.
- Build 498: BUILD SUCCESSFUL in 3m 20s, 0 warnings. APK 11,772,180 bytes, SHA-256
  `f54d89760e0b3e89e758d596d9e2568b49056374e9292f3b46b38e36ab3322c5`, versionCode 52.
- Emulator (build 498, installed over v1.31.1 data; crash buffer cleared; airplane mode with
  ping `unknown host`): online relaunch → Datasets: `Loaded 9 files for
  Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`; offline `Download
  selected`: `Download finished: 0/1 files verified → microSD (SDCARD).`, no crash; offline
  relaunch → Datasets: `Trelis/tiny-shakespeare: network unavailable (no connection or
  timeout)`, no crash; online again, relaunch → restored `.gitignore` checked, `Selected: 1
  files · 8 B`, `Loaded 9 files`; 0 `iqmax` lines in the crash log; updater before `Up to date: v1.31.2 (latest release: v1.31.1). / Last check: 2026-12-26 08:35:14`,
  after `Up to date: v1.31.2 (latest release: v1.31.2). / Last check: 2026-12-26 08:39:48` (08:37:37 still `latest release: v1.31.1`, endpoint lag).

## v1.31.1 — 2026-12-26

**Audit fix: the Datasets tab no longer closes the app when the network is unavailable.** No
change to the model spec, weights, checkpoints, engine libraries or the saved forms.

- `Datasets.get()` wraps the HTTP request in `runCatching` (v1.31.1): a network error (no
  connection, DNS failure, timeout) returns code 0 with an empty body instead of throwing.
  Before, an offline request on a background thread closed the app (`FATAL EXCEPTION:
  Thread-3`, `UnknownHostException`) when the Datasets tab restored its saved dataset; the same
  crash path existed for offline Search and Inspect (found in the v1.31.0 audit).
- New constant `Datasets.NET_ERROR` = `network unavailable (no connection or timeout)`;
  `fetchMeta` and `fetchTree` return it for code 0, so Inspect shows e.g.
  `HuggingFaceFW/fineweb: network unavailable (no connection or timeout)` and the restore shows
  `Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`. Search shows
  `No results or network unavailable.` Other HTTP codes keep their text (gated/unauthorized
  hint, `HTTP <code>`).
- The rule that a restored selection keeps only the listed paths moved from
  `DatasetsScreen.loadTree()` into `DatasetsForm.keepListed(saved, listed)` (clamped, saved
  order, only listed paths) and is host-tested (`keepListedKeepsOnlyListedPathsInOrder`).
  `inspect(id, restoreSelection)` keeps the selection restored by `build()` without a second
  assignment; `currentForm()` builds the form used by `saveForm()`.
- Doc corrections for v1.31.0: the missing "and" before `VocabularyFormTest` in `TESTING.md`;
  the false `DEVELOPMENT_LOG` sentence that an offline restore shows a fetch error (it closed
  the app); the v1.31.0 "0 app crashes" lines now say online only.
- Tests: 110 host tests (DatasetsFormTest 5, 11 classes), 0 failed.
- Build 497: BUILD SUCCESSFUL in 3m 18s, 0 warnings. APK 11,771,752 bytes, SHA-256
  `0ba0b7da17bf93ccbcf3877c4c6cbd3cbe9c02af9bd8d8ad87d11892101aab73`, versionCode 51.
- Emulator (build 497, installed over v1.31.0 data; crash buffer cleared; airplane mode with
  ping `unknown host`): offline relaunch + Datasets tab → no crash, `Trelis/tiny-shakespeare:
  network unavailable (no connection or timeout)`, query `fineweb`; offline Search → `No
  results or network unavailable.`; offline fresh Inspect on `HuggingFaceFW/fineweb` → same
  network message; online again, relaunch → `Loaded 9 files for Trelis/tiny-shakespeare`,
  `.gitignore` checked, `Selected: 1 files · 8 B`; online fresh Inspect → selection cleared;
  checked `.gitignore` → `Selected: 1 files · 8 B`, kept after a relaunch; 0 `iqmax` lines in
  the crash buffer; updater before `Up to date: v1.31.1 (latest release: v1.31.0). / Last check: 2026-12-26 08:10:49`, after `Up to date: v1.31.1 (latest release: v1.31.1). / Last check: 2026-12-26 08:13:20`
  (08:12:28 still `latest release: v1.31.0`, endpoint lag).

## v1.31.0 — 2026-12-26

**The Datasets tab remembers its search query, inspected dataset and selected files.** No change
to the model spec, weights, checkpoints, engine libraries or the existing saved forms.

- New `DatasetsForm.kt` (form logic with no Android calls, only `org.json`; `load`/`save` use
  `Storage.prefs` through `PrefsJson`): the Datasets-tab inputs are saved as JSON in the app
  settings key `datasets_form_json` at every change and restored when the tab is built: the
  search query (up to 200 characters), the inspected dataset id (up to 200 characters) and the
  selected file paths of that dataset (up to 200 paths, each up to 512 characters; trimmed, no
  empty entries, duplicates dropped with the first place kept). Missing or invalid stored fields
  fall back to the defaults (empty query, no dataset, no files).
- `DatasetsScreen` restores the form in `build()`: the saved query goes back into the search
  field, and a saved dataset id is inspected again (metadata and file tree from the Hugging Face
  API); the saved file paths are checked again when the file list arrives. File rows are checked
  before their listener is attached, so restoring does not save again; a restored path that is
  not among the listed rows (the 60 smallest files) is dropped and the trimmed selection is
  saved. A fresh `Inspect` clears the selection and saves the new dataset id at once; the query
  field, each checkbox, `Clear` and the restored tree save the form. `Clear` unchecks the boxes
  without a save per box.
- Inspect race fixed: a late metadata or tree response for an older inspection is ignored (the
  callbacks compare the response id with the current id), so tapping `Inspect` for a second
  dataset (or a restore followed by a quick `Inspect`) no longer renders the wrong dataset.
- Tests: new `DatasetsFormTest` (4 tests: defaults and per-field fallback, round trip, live
  clamps with trimming, de-duplication and bounds, stored bad values). 109 host tests, 0 failed.
- Build 496: BUILD SUCCESSFUL in 3m 36s, 0 warnings. APK 11,771,032 bytes, SHA-256
  `8c5a907a9c611de776fd2152318cecc1817043b613db6357e3edbe3722c78f6d`, versionCode 50.
- Emulator (build 496, installed over v1.30.2 data): `Inspect` on `Trelis/tiny-shakespeare` →
  `Loaded 9 files`; checked `download.py` → `Selected: 1 files · 401 B`; query `fineweb`; after
  Dashboard → Datasets and after a relaunch the dataset was inspected again with `download.py`
  checked and query `fineweb`; `Clear` → 0 files and no box checked after a relaunch; checked
  `.gitignore` (8 B) → `Selected: 1 files · 8 B`, kept after a relaunch; 0 app crashes online (the audit then found that the offline restore closes
  the app; fixed in v1.31.1); updater before `Up to date: v1.31.0 (latest release: v1.30.2)` (07:17:23), after `Up to date: v1.31.0 (latest release: v1.31.0). / Last check: 2026-12-26 07:20:45`.

## v1.30.2 — 2026-12-26

**Honesty cleanup of the v1.30.1 spinner guard, plus two small fixes.** No change to the model
spec, weights, checkpoints, engine libraries or the saved form formats.

- Removed the position guard added to the Training token-stream picker and the Vocabulary source
  picker in v1.30.1. It compared the reported position with `Spinner.selectedItemPosition`, but
  `AdapterView.fireOnSelected()` passes `getSelectedItemPosition()` as the position, so the check
  was always false and ignored nothing. The saved key stays protected by the code that was
  already there: the `loadingExtras` / `loadingForm` guard covers the adapter swap and the save
  calls, and `select(idx)` plus the key assignment right after the swap set the position the
  spinner reports.
- `Import .tokens via SAF` now selects the imported file: `onPick` calls
  `refreshTokens(dst.absolutePath)` (the imported file's key) instead of `refreshTokens()`, which
  left the old stream selected.
- Code tidy: comments in `TrainingScreen` / `VocabularyScreen` describe the real rebuild rule; the
  `TrainingExtras` KDoc and `TrainingExtrasTest` say a typed 0 is used as 1 and written back on
  `Generate`; the `ExperimentForm.fileKey` alias is removed (`PrefsJson.str` is called directly);
  `TrainingExtrasTest.scopeAndDomainLabelsMatchTheCounts` keeps the two label-list checks.
- Documentation and release notes: every sentence that said a queued position-0 spinner callback
  is ignored is corrected (CHANGELOG, FEATURES, ARCHITECTURE, PROJECT_STATUS, TESTING,
  DEVELOPMENT_LOG, the v1.30.0 and v1.30.1 release notes).
- Build 495: BUILD SUCCESSFUL in 3m 49s, 0 warnings; 105 host tests (10 classes), 0 failed. APK
  11,765,560 bytes, SHA-256 `c505927395e1c7242e3184ec12cffbf31053e87f5fd101fbc7cd91a0bf459aef`,
  versionCode 49.
- Emulator (build 495, installed over v1.30.1 data): a fresh raw tokenization of a 165-byte probe
  `ima_probe.txt` gave `[microSD] ima_probe.txt_57363.tokens (344 B · ~86 tokens)`, selected by
  the spinner and kept after a relaunch; the prompt field filled to 2095 characters showed 2048
  after `Generate`; the token stream was set back to `[internal] input.txt_82186.tokens`, the
  prompt to `Hello_IMA_trainer`; restored after a relaunch with Sentence, Code, length 12 and max
  chunks 4; Vocabulary source `[internal] input.txt (1.1 MB)`; 0 app crashes; updater before
  `Up to date: v1.30.2 (latest release: v1.30.1)` (06:55:57), after `Up to date: v1.30.2 (latest release: v1.30.2). / Last check: 2026-12-26 07:01:41`.

## v1.30.1 — 2026-12-26

**Audit follow-ups to v1.30.0.** No change to the model spec, weights, checkpoints, engine
libraries or the saved form formats (same prefs keys: `train_form_json`, `train_extras_json`,
`exp_form_json`, `vocab_form_json`).

- Training token-stream selection after tokenization: `tokenizeRaw` now passes the key of the new
  stream itself (file path or SAF URI) to `refreshTokens` instead of its file name, so an internal
  token file and a microSD stream with the same name can no longer pick the wrong file. The
  `refreshTokens` argument is now a key (`preferKey`).
- Spinner label lists have one owner: `TrainingExtras.SCOPE_LABELS` (Auto, Word, Phrase, Sentence,
  Paragraph, Structural block) and `TrainingExtras.DOMAIN_LABELS` (General, Code);
  `SCOPE_COUNT` and `DOMAIN_COUNT` follow the lists and `TrainingScreen` uses them.
- `Generate` writes the clamped inputs back to both fields: a prompt over 2048 characters is shown
  cut to 2048 characters, and a length outside 1..64 is shown as its clamped value. On the
  emulator, a typed 0 generated 1 token (`tokens: 2053`, `draft checks: 1`) and the field then
  showed 1.
- Spinner rebuild safety (corrected in v1.30.2): the saved key is protected by the loading guard
  while the adapter is swapped and by `select(idx)` right after the swap; a position guard added
  in v1.30.1 was a no-op (`AdapterView.fireOnSelected` always passes the spinner's current
  position) and was removed in v1.30.2.
- New `PrefsJson.kt` (`load`, `save`, `str`): the saved forms (`TrainingForm`, `TrainingExtras`,
  `ExperimentForm`, `VocabularyForm`) share one prefs load/save and one string-field parse; no
  format change.
- Tests: `TrainingExtrasTest` 5 (new: label lists and their counts); 105 host tests, 0 failed.
- Build 494: BUILD SUCCESSFUL in 3m 31s, 0 warnings. APK 11,765,728 bytes, SHA-256
  `1becc4ea0a4e0178e64c0f7318d57bd54a62b50d2edc24f5311899971a7ab57b`, versionCode 48.
- Emulator (build 494, installed over v1.30.0 data): Training inputs restored from v1.30.0
  (prompt `Hello_IMA_trainer`, `Sentence`, `Code`, length 12, max chunks 4); typed 0 then
  `Generate` gave 1 token and the field showed 1; Vocabulary source switched to a probe raw file
  `ima_probe.txt` (165 B), kept after a tab switch and a relaunch; after deleting the probe file,
  `Rescan sources` fell back to `[internal] input.txt (1.1 MB)`, also after a relaunch; 0 app
  crashes; updater before `Up to date: v1.30.1 (latest release: v1.30.0)` (05:59:50), after
  `Up to date: v1.30.1 (latest release: v1.30.1)` (06:03:28, 38 s after publish).
- Documentation: the v1.30.0 wording "no Android classes" for `TrainingExtras` and `VocabularyForm`
  is corrected (they import `android.content.Context` for load/save; the parse/clamp code uses
  only `org.json`).

## v1.30.0 — 2026-12-26

**The rest of the Training-tab inputs and the Vocabulary-tab inputs are remembered.** No change
to the model spec, weights, checkpoints, engine libraries or experiment definitions.

- New `TrainingExtras.kt` (form logic with no Android calls, only `org.json`; `load`/`save` use
  `Storage.prefs` with the Android `Context`, shared in `PrefsJson` since v1.30.1): the Training-tab
  inputs outside the Configuration form — token stream key, generation prompt, scope spinner
  (0..5), domain spinner (0..1) and generation length — are saved as JSON in `Storage.prefs` key
  `train_extras_json` at every change and before a generation, and restored in
  `TrainingScreen.build()` under a `loadingExtras` guard. A stored token-stream key that is still
  listed wins; a key that is no longer listed falls back to the previous position clamped (the
  first file after a rebuild; `restoreIndex`). Stored invalid values fall back to the defaults
  (no key, "The quick brown fox", Auto, General, 8 tokens); a stored length over 64 clamps to
  64, below 1 falls back to 8; the live field clamps a typed value to 1..64 (0 is shown and used
  as 1) and `Generate` saves the clamped inputs again. The prompt is kept up to 2048 characters.
- New `VocabularyForm.kt` (form logic with no Android calls, only `org.json`; `load`/`save` use
  `Storage.prefs` with the Android `Context`, shared in `PrefsJson` since v1.30.1): the chosen raw text
  source key and the sample-budget spinner position (8/32/64/128 MB, default 32 MB) are saved in
  `Storage.prefs` key `vocab_form_json` and restored under a `loadingForm` guard;
  `VocabularyForm.SAMPLE_MB` is now the one owner of the sample-budget choices.
- The Training-tab token stream key is now the file path or SAF URI (before: only the file
  name), so two files with the same name in different storage no longer collide;
  `refreshTokens()` does not save while it rebuilds the spinner, and it maps the "prefer this
  name" argument of a fresh tokenization to the matching key.
- Tests: new `TrainingExtrasTest` (4 tests: defaults and per-field fallback including non-string
  values and an intentionally empty prompt, round trip, live clamps, stored bad values) and
  `VocabularyFormTest` (3 tests: defaults and fallback, round trip, choices and clamp).
  Total 104 host tests, 0 failed.
- Compatibility: an app with no stored `train_extras_json` / `vocab_form_json` starts with the
  old defaults (first token stream, "The quick brown fox", Auto, General, 8; first raw source,
  32 MB). Existing results, checkpoints, `train_form_json`, `exp_form_json` and engine configs
  are untouched. APK 11,764,592 bytes, SHA-256
  `af028b5b1476867cbbba37fe90d29c325f9ed576ecf2664a8ea857d4ba52eb2c`, versionCode 47.

## v1.29.1 — 2026-12-26

**Audit follow-ups to v1.29.0: the spinner restore rule moves to pure Kotlin with host tests, and
the documentation claims are made exact.** No change to behaviour, the model spec, weights,
checkpoints, engine libraries or the experiment definitions.

- `restoreIndex()` moved from `Ui.kt` into `RestoreIndex.kt` (pure Kotlin; used by the Training,
  Vocabulary and Experiments file pickers) and is tested by the new `RestoreIndexTest` (4 tests:
  a listed key wins over the previous position; a deleted or unknown key falls back to the
  previous position clamped, the first item after a rebuild; a shorter list clamps; an empty list
  gives 0).
- `ExperimentForm` KDoc states the two fallback rules: a stored value that is missing or invalid
  falls back to the default (experiment 1, 4 chunks, 16 tokens per chunk, no stored files; a
  stored chunks value over 256 clamps to 256); the live form and a run clamp chunks to 1..256 (a
  typed 0 is shown and run as 1). `ExperimentFormTest` now also checks numeric and boolean file
  values (they fall back to the empty key) and its comment is corrected. `chunkTokensIndex` is
  simplified and duplicate assertions in `ExperimentDefsTest` are removed (same coverage).
- Documentation: the file fallback is described as "previous position clamped (the first file
  after a rebuild)", `ExperimentDefs` as Kotlin with no Android classes (it uses `org.json`),
  the `ExperimentDefsTest` description matches the real checks, README has the v1.29.0 and
  v1.29.1 emulator rows, ARCHITECTURE moves the TrainingForm text out of the Experiments section
  into its own section and lists `RestoreIndex.kt`, "activity recreation" is no longer claimed
  as verified. New known limitation: a saved Experiments file key that is not listed when the tab
  is built (for example a microSD file before the card is ready) is replaced by the listed
  fallback file, and the next file change saves that key over the stored one.
- Tests: 97 host tests, 0 failed. APK 11,752,884 bytes, SHA-256
  `6606e9605ba853cbb87de2623aaf429720ab9f3b3214b212d315917f5afd55ef`, versionCode 46.

## v1.29.0 — 2026-12-26

**The Experiments tab remembers its setup, and the experiment catalog is separated from the
runner.** No change to the model spec, weights, checkpoints, engine libraries or the experiment
definitions.

- New `ExperimentDefs.kt` (Kotlin, no Android classes; it uses `org.json`): `Arm`, `ExperimentDef`, the 13 definitions `DEFS`, the
  default arm config `cfg`, the chunk choices `CHUNK_TOKENS = [8, 16, 24, 32]` (default 16),
  `MAX_CHUNKS = 256`, `DEFAULT_EXP_ID = 1`, `DEFAULT_CHUNKS = 4`, `def`, `label`, `needsTwoFiles`,
  `describe` and `chunkTokensIndex`. `Experiments.kt` keeps only `TokenSrc`, the cancel flag and
  the runner/file I/O (`streamMask`, `streamVocabMask`, `resultsFile`, `loadResults`,
  `appendResult`, `run`). No experiment definition or arm config changed.
- New `ExperimentForm.kt`: the Experiments-tab setup (`Form(expId, chunks, chunkTokens, fileA,
  fileB)`) is stored as JSON in `Storage.prefs` key `exp_form_json`. `fromJson` falls back per
  field (unknown experiment id → 1, chunks below 1 → 4, above 256 → 256, bad chunk tokens → 16,
  file keys only when they are JSON strings, trimmed, at most 1024 characters).
- `ExperimentsScreen`: the saved setup is restored when the tab is built (start, tab switch,
  relaunch; activity recreation uses the same path but was not exercised) and saved on every
  experiment, chunks, tokens-per-chunk, file A
  or file B change and before a run. The chunks field saves only a valid number, keeps the last
  valid value in memory while empty and shows the clamped count (1..256) when the run starts.
  `refreshFiles()` does not save while the form is loading. A saved file key that is no longer
  listed falls back to the previous position clamped (the first file after a rebuild).
- Tests: new `ExperimentDefsTest` (5 tests: ids 1..13 in order with non-empty titles and
  questions, expected arm counts, unique labels, experiment 7 has no arms and the `Not run in-app`
  note, arm config JSON checks, `needsTwoFiles` only for 8 and 9, `describe()` text for 1, 7 and
  8, `chunkTokensIndex` only on the four choices with 16 as default) and `ExperimentFormTest`
  (4 tests: defaults, JSON round trip,
  clamping/per-field fallback including non-string file keys and the 1024-character limit,
  stored ids checked against the catalog). `PrototypeTextTest` reads `ExperimentDefs.DEFS`.
  Total 93 host tests, 0 failed.
- Compatibility: an app with no stored `exp_form_json` starts from experiment 1, 4 chunks, 16
  tokens per chunk and the first listed token file, as before. Existing results, checkpoints,
  `train_form_json` and engine configs are untouched. APK 11,752,564 bytes, SHA-256
  `6ebdf2780628a4722cad99d7879ed272084d2e37593770f80c66f4ab632345e7`, versionCode 45.

## v1.28.1 — 2026-12-26

**Audit follow-ups to v1.28.0: the Training form stores domain values and owns the engine config
JSON, the budget leftovers are gone, and bad max-chunks values fall back safely.** No change to
the model spec, weights, checkpoints, engine libraries or the rate rule.

- TrainingForm: `Form` fields are domain values (`optimizer` = `"diode"` / `"pbf"` / `"sgdat"`,
  `chunkTokens` 8..64, `fixedCycles` 1..4, `ckptEvery` 1/2/4/8/0, `maxChunks` 0..1,000,000);
  `clamped` falls back to the defaults per field; `optimizerIndex` / `chunkTokensIndex` /
  `cyclesIndex` / `ckptEveryIndex` map values to spinner positions. Saved JSON keys: `optimizer`,
  `chunkTokens`, `maxChunks`, `fixedCycles`, `checkpointEvery` and the raw switches `recurrent`,
  `adaptive`, `engram`, `ngram`, `assoc`, `mtp`, `acl`, `binaryKv` (the v1.28.0 keys
  `recurrentEnabled` … are read as a fallback). New `configJson(form, flipScale)` is the one
  owner of the engine config keys (`optimizer`, `flipScale`, `recurrentEnabled`, `adaptiveDepth`,
  `fixedCycles`, `maxCycles`, `engramEnabled`, gated `engramNgramEnabled` / `engramAssocEnabled`,
  `mtpEnabled`, `aclEnabled`, `binaryKvCache`); `TrainingScreen` no longer builds its own JSON.
- TrainingScreen: `Reset defaults` replaces `Save as default` (which saved nothing extra once
  the form auto-saved): it shows the defaults in the widgets, saves them and toasts `Defaults
  restored`. The max-chunks field saves only a valid number, keeps the last valid count while
  the field is empty and writes the clamped count back on `Start training`.
- `fromJson`: a negative `maxChunks` now falls back to the default 4 (it narrowed to 0 = all
  available before); 0 stays the explicit "all available" value.
- Auto.kt: removed `AutoPrototype.Budget`, `AutoPrototype.BUDGETS` and `AutoPrototype.learnScale`;
  the run reads `PrototypeFormat.autoLearnScale(maxChunks)` and the Dashboard spinners/start
  read `PrototypeFormat.AUTO_BUDGETS` with `autoBudgetLabel` + `rateNote` directly.
- Tests: 84 (TrainingFormTest 5: + `configJsonOwnsTheEngineKeysAndGatingRules`, old-key and
  negative-input cases), 0 failed, 0 warnings, build 490. Device build 490 (APK 11,744,376 B,
  sha256 `4ac726f1…`, versionCode 44): form edited to IMA-PBF, 3 fixed cycles, checkpoint every
  8, max 2 chunks — saved at once and kept after a tab switch and a relaunch; a 2 × 16 = 32-token
  run from the restored form wrote `RUN_1226_040757` (IMA-PBF, tokens 32, steps 32, last NLL
  13.8354, cycles(last) 4, flips 4,716,232, VALID LAYOUT); max chunks 0 saved and restored after
  a tab switch; `Reset defaults` restored the defaults, also after a relaunch; `Apply config` did
  not change the form; budget labels unchanged; 0 app crashes.
- Corrections to the v1.28.0 records (CHANGELOG, PROJECT_STATUS, DEVELOPMENT_LOG, TESTING and
  the v1.28.0 release body): the 192-token run `RUN_1226_032715` and the first form restore
  happened on build 488, not 489.

## v1.28.0 — 2026-12-26

**The Training-tab Configuration form is remembered across tab switches and restarts, and the
automatic budgets have one owner for names, chunks and learning rates.** No change to the model
spec, weights, checkpoints, engine libraries or the rate rule (Quick 1.0, Standard/Long 0.5).

- TrainingForm (new, `TrainingForm.kt`): holds the Configuration form of the Training tab
  (optimizer, chunk tokens, max chunks, fixed cycles, checkpoint interval, 8 switches) and its
  option lists (`OPTIMIZERS`, `CHUNK_TOKENS`, `CYCLES`, `CKPT_EVERY`), `clamped`, `toJson` /
  `fromJson` (per-field fallback), `load(ctx)` / `save(ctx, form)` in `Storage.prefs` key
  `train_form_json`. `TrainingScreen` restores the form in `build()`, saves it on every change
  and before a run; the learning-rate spinner is not part of the form (it shows the live session
  rate from `Engine.liveFlipScale`); the card notes the behaviour and `Save as default` toasts
  `Saved as default`.
- PrototypeFormat: `AUTO_BUDGETS` (`AutoBudget(name, chunks, rate)`: Quick 32/1.0, Standard
  128/0.5, Long 512/0.5), `autoBudget(chunks)`, `autoBudgetName(chunks)`, `autoLearnScale(chunks)`
  (rate of the largest budget with chunks ≤ input, else 1.0) and `autoBudgetLabel(b, chunkTokens)`
  (label with `Locale.US` grouping: `Standard: 128 chunks × 16 tokens (2,048 tokens)`);
  `AUTO_STANDARD_CHUNKS` removed. `AutoPrototype.BUDGETS` is derived from `AUTO_BUDGETS` (label
  via `autoBudgetLabel`, chunks, rate); `PrototypeReport.budgetName` and the Dashboard labels use
  the same table. The first build's derived labels lost the thousands separator (`2048 tokens`);
  the device check found it and `autoBudgetLabel` (tested) restores `2,048` / `8,192`.
- Tests: 83 (PrototypeTextTest 54; new `TrainingFormTest` 4: defaults, JSON round trip, max
  chunks 0 = all, clamping; new `automaticBudgetsOwnNameChunksRateAndRule` replaced
  `automaticLearnScaleIsOneForQuickAndHalfForStandardAndLong`), 0 failed. The first build failed
  only the new clamp test (the test expected the default index 2 for checkpoint interval; the
  default is index 1 = every 2 chunks); the test was fixed.
- Device builds 488/489 (build 489 APK 11,744,636 B, sha256 `6fa6c0e7…`, versionCode 43):
  Training form restored after install and relaunch on build 488 (`IMA-SGDAT`, `1.0× (default)`,
  `32`, max `6`, `2`, `2`, all 8 switches on) and again on build 489; the 6 × 32 = 192-token run
  from the restored form (66 s, `RUN_1226_032715`: IMA-SGDAT, tokens 192, steps 192, last NLL
  13.8263, flips 31,996,640, VALID LAYOUT) ran on build 488 (the same form code; build 489
  changed only the label grouping). On build 489: labels `Quick: 32 chunks × 16 tokens (512
  tokens)`, `Standard: … (2,048 tokens) · learning rate ×0.5`, `Long: … (8,192 tokens) · learning
  rate ×0.5`; two switches turned off persisted across a tab switch and a relaunch; defaults
  restored through the UI and kept after a tab switch; 0 app crashes. Correction added in
  v1.28.1.

## v1.27.1 — 2026-12-26

**Audit follow-ups to v1.27.0: the chunks limit is now visible, the learning-rate note has one
owner, the rate cache is written under a synchronized config call, and the Quick run time is
corrected.** No change to the model spec, weights, checkpoints, engine libraries or the rate
rule (Quick 1.0, Standard/Long 0.5).

- ExperimentsScreen: visible label `Chunks per arm (1..256), then tokens per chunk` above the
  chunks row (the limit was only a placeholder in v1.27.0).
- PrototypeFormat: new `rateNote(scale)` ("" at 1.0/0/NaN, else ` · learning rate ×<rateLabel>`),
  used by `PrototypeReport.readyDetail` and the Dashboard budget labels; new test
  `rateNoteIsEmptyAtOneAndNamesOtherRates`.
- Engine: `setConfig` is `@Synchronized` and writes `liveFlipScale` under the session read lock
  with the native call; `resetSession` still resets the cache to 1.0.
- Correction: the build-486 fresh Quick run reached READY at T+184 s (last RUNNING poll at
  T+167 s), not T+176 s; corrected in the v1.27.0 docs and release body (APK unchanged).
- Device measurement (emulator API 37 x86_64, build 487 over v1.27.0 data): saved Standard
  result reads `app: 1.27.1 (versionCode 42)` with `learning rate ×0.5` through `rateNote`;
  Experiments label present; fresh Quick run (512 tokens, rate 1.0, READY at T+182 s): EMA
  15.495 · next 9.081 · MTP 7.515 · top-1 3.7% · 3.33 cycles · flips 1.11e-03 · unseen 9.051 vs
  9.329 · 3.23 tok/s · checks 7/7 · `proto_1226_025842` · no rate note; vs previous Standard
  run: next +0.148 · EMA +0.177 · top-1 +0.7% · unseen +0.035; 0 FATAL. Full result:
  `docs/TESTING.md` §v1.27.1.
- Tests: 79 JVM tests (`PrototypeTextTest` 54, +1), 0 failed, 0 warnings. APK 11,728,292 B,
  sha256 `08f0f693f4f3c7c189ef6919ea8cce299996a9ed8dbae7fb705a30284688e843`, versionCode 42;
  engine libraries unchanged (x86_64 1,243,624 / arm64-v8a 1,218,008 bytes packaged). Release
  v1.27.1 (id 498320407) with asset `IMA-Trainer-1.27.1.apk`.
- Compatibility: results, checkpoints, reports and labels unchanged; the report and budget
  label text is identical to v1.27.0.

## v1.27.0 — 2026-12-26

**The automatic prototype now uses a budget-dependent learning rate: Quick 1.0, Standard and
Long 0.5, after experiment 13 showed 0.5 best next-token at 2,048 tokens per arm.** No change
to the model spec, weights, checkpoints, engine libraries or generation.

- PrototypeFormat: `AUTO_STANDARD_CHUNKS = 128` and `autoLearnScale(budgetChunks)` (1.0 below
  128 chunks, 0.5 from 128 up; new test `automaticLearnScaleIsOneForQuickAndHalfForStandardAndLong`).
- Auto.kt: `AutoPrototype.learnScale(maxChunks)` replaces the fixed `LEARN_SCALE` constant;
  `run()` records the budget's rate in `flipScale` (fresh runs and `Train more`). Quick stays
  1.0 (the v1.23.0 fresh Quick probe at 0.5 had no next-token gain), Standard and Long use 0.5
  (experiment 13 at 2,048 tokens: ×0.5 next 8.8233 vs 9.0803 at ×1.0; Long is a setting choice,
  not measured yet).
- DashboardScreen: budget spinner labels add `· learning rate ×0.5` for Standard and Long; the
  card text names the rates.
- Engine/TrainingScreen: `Engine.liveFlipScale` caches the `flipScale` of the last accepted
  `setConfig` (reset to 1.0 by `resetSession()`); the rate spinner starts at
  `rateChoiceIndex(Engine.liveFlipScale)` — `build()` makes no blocking `Engine.configJson()`
  JNI read on the UI thread.
- ExperimentsScreen: the chunks field hint shows `1..256 chunks`.
- Device measurement (emulator API 37 x86_64, build 486, `test.csv_9331.tokens` via the virtual
  SD card, vocabulary 11,262 reused, loss masked to 11,262 ids, fresh weights, checks 7/7, 0
  FATAL): fresh Quick (512 tokens, rate 1.0, 184 s): EMA 15.495 · next 9.081 · MTP 7.515 · top-1
  3.7% · 3.33 cycles · flips 1.11e-03 · unseen 9.051 vs 9.329 · 3.18 tok/s · no rate note (same
  as v1.23.0); fresh Standard (128 chunks, 2,004 tokens of max 2,048, rate ×0.5, 659 s): EMA
  15.318 · next 8.933 · MTP 7.387 · top-1 3.0% · MTP top-1 0.1% · 3.30 cycles · flips 5.56e-04 ·
  unseen 9.016 (13.01 bits/token) vs 9.329 · 3.12 tok/s · report `learning rate ×0.5` · vs
  previous Quick run: next −0.148 · EMA −0.177 · top-1 −0.7% · unseen −0.035. Training-tab
  spinner: 0.5× → `Apply config` → tab switch → 0.5×; restored 1.0× (default). Full result:
  `docs/TESTING.md` §v1.27.0.
- Tests: 78 JVM tests (`PrototypeTextTest` 53, +1), 0 failed, 0 warnings. APK 11,728,128 B,
  sha256 `2f9822b5e2c7523eb6c93c66d3099621e6b84ba517f851a538099fe57d661b46`, versionCode 41;
  engine libraries unchanged (x86_64 1,243,624 / arm64-v8a 1,218,008 bytes packaged). Release
  v1.27.0 (id 498298161) with asset `IMA-Trainer-1.27.0.apk`.
- Compatibility: saved results and reports from earlier versions read unchanged; a Quick result
  has no rate note, a Standard/Long result shows `· learning rate ×0.5`; configs without
  `flipScale` (Training tab, experiments 1–12, older results) keep 1.0.

## v1.26.0 — 2026-12-26

**Experiment 13 at the Standard budget (2,048 tokens per arm): a lower learning rate lowers the
next-token loss there, and the v1.25.0 audit code fixes.** No change to the model spec, weights,
checkpoints, engine libraries or generation.

- Experiments (Kotlin): the chunks field accepts 1..256 chunks (was 1..64), so a Standard-size
  (128×16 = 2,048 tokens per arm) or Long-size (256×32 = 8,192) budget can run as an experiment.
- `PrototypeFormat.armMaskNote(result)` (new, one owner): "" without `vocabMaskHi` (experiments
  1–12 and pre-v1.24.0 results), " · loss masked to 11,259 ids" (through `vocabLabel`) when the
  mask is applied, " · NOT masked (all 256,000 ids: <maskError>)" when the stored mask is 0 (no
  reason printed when a v1.24.0 failed-mask result stored no `maskError`).
  `ExperimentsScreen.armSummary` uses it and formats with `Locale.US` (a comma-decimal locale can
  no longer print `loss 15,2047`). The stored `maskError` is shorter: "stream unreadable or id
  range not maskable".
- `PrototypeFormat.rateChoiceIndex` uses `minByOrNull` (a tie keeps the earlier offer in
  `RATE_CHOICES` order: 3.0 → 2×, 0.375 → 0.5×); the rate test uses a loop; new test
  `armMaskNoteCoversAllArmKinds` (masked, mask
  0 with and without `maskError`, an older long reason as stored, absent key).
- Device measurement, experiment 13 at 128×16 = 2,048 tokens per arm (emulator API 37 x86_64,
  build 485, `test.csv_9331.tokens` via the virtual SD card, mask 11,259 ids, uniform 9.329,
  fresh start, `Finished: done` at T+1,820 s): ×1.0 loss 15.7224 · next 9.0803 · MTP 7.6410 ·
  2.75 cycles · 3.595 tok/s · flips 1.11e-03 · top-1 3.3% · scope 0.5% · boundary 0.7%; ×0.5
  15.4197 · 8.8233 · 7.6953 · 3.62 · 2.963 · 5.54e-04 · 2.3% · 3.3% · 1.1%; ×0.25 15.4928 ·
  8.9681 · 7.5488 · 4.00 · 3.468 · 2.79e-04 · 5.7% · 1.4% · 0.9% (MTP top-1 0.0%, 0 FATAL).
  At the Standard budget the lower rates work where 256 and 512 tokens showed no next-token
  gain: ×0.5 gives the best next-token loss (0.257 below ×1.0 and 0.145 below ×0.25) and the
  lowest total loss with half the flip rate, but its top-1 is lower (2.3% vs 3.3% at ×1.0); ×0.25
  gives the best top-1 (5.7%), the lowest MTP (7.5488) and a quarter of the flip rate; MTP is
  highest at ×0.5 (7.6953). The automatic Dashboard default stays 1.0 in this release (the default Quick budget
  showed no gain at 0.5×); a Dashboard Standard prototype run at 0.5× is the next check before
  Standard/Long could use 0.5×. Full table: `docs/TESTING.md` §v1.26.0.
- Tests: 77 JVM tests (`PrototypeTextTest` 52, +1), 0 failed, 0 warnings. APK 11,727,416 B,
  sha256 `659a9d8716a4478f1e581b0b148affc689dbcd577fdfd8f03876b4e75a438d2b`, versionCode 40;
  engine libraries unchanged (x86_64 1,243,624 / arm64-v8a 1,218,008 bytes packaged). Release
  v1.26.0 (id 498258882) with asset `IMA-Trainer-1.26.0.apk`.
- Compatibility: saved results, checkpoints, vocabulary locks and reports are unchanged; a
  stored long `maskError` from v1.25.0 prints as stored; a config without `flipScale` keeps 1.0;
  experiment IDs 1–12 keep their configs.
- Audit pass (v1.26.0; docs and two code comments only — the released APK was not rebuilt):
  SPEC 7, DESIGN 6, CORRECTNESS 6, QUALITY 7. The auditor re-ran `PrototypeTextTest` (52 tests,
  0 failed) and confirmed the commit contents, the unchanged engine libraries, the APK and
  release asset, the logs, `armMaskNote`, `Locale.US`, the shorter `maskError` and the 1..256
  cap. Fixed: the ×0.5-vs-×0.25 delta (0.145, was 0.112 in four docs and the release body), the
  "highest MTP" sentence (MTP is highest at ×0.5), the tie-rule comment (a tie keeps the earlier
  offer in `RATE_CHOICES`, not "the smaller rate") in `PrototypeFormat.rateChoiceIndex` and its
  test, the ×0.5 top-1 caveat (2.3% vs 3.3% at ×1.0), and the GitHub release body of v1.26.0.
  Open items are in `docs/PROJECT_STATUS.md`.

## v1.25.0 — 2026-12-26

**The v1.24.0 audit follow-ups and the learning-rate measurement at 512 tokens per arm.** No
change to the model spec, weights, checkpoints or generation; the engine library is rebuilt for
a comment only.

- Training tab (Kotlin): the `Learning-rate scale` spinner starts at the rate the native session
  holds (`Engine.configJson().flipScale` → `PrototypeFormat.rateChoiceIndex`), so after
  `Apply config` and a tab switch an applied 0.5× stays 0.5× (device: 1.0× → 0.5× → Apply
  config → tab switch → 0.5× → reset 1.0× → Apply config → tab switch → 1.0× (default)).
- One owner for the offered rates: `PrototypeFormat.RATE_CHOICES` (1.0, 0.5, 0.25, 0.125, 2.0,
  4.0), `RATE_EXPERIMENT` (the subset 1.0, 0.5, 0.25), `rateChoiceLabel`, `rateArmLabel`,
  `RATE_CHOICE_LABELS` and `rateChoiceIndex`; `TrainingScreen.SCALE_VALUES`/`SCALE_LABELS` and
  the hard-coded experiment-13 arm list are removed. Spinner labels: `2×` and `4×` (were 2.0× and
  4.0×); arm labels `×1.0 (default)`, `×0.5`, `×0.25` stay as before.
- Experiment 13 robustness (Kotlin): `armSummary` prints the mask count through
  `PrototypeFormat.vocabLabel` (`· loss masked to 11,259 ids`); when `streamVocabMask` returns 0
  (unreadable stream, or an id range outside 2..255,999) the arm result stores `maskError` and
  the row reads `· NOT masked (all 256,000 ids: …)`. The experiment note names the Dashboard
  prototype run it quotes (512-token fresh Quick run at 0.5×, mask 11,262, 32×16: total EMA
  14.842 against 15.495, no next-token gain; different config and mask) and explains the
  NOT-masked marker.
- `PrototypeFormat.unseenSummary`: the reference value and label now come from one `when`
  expression (same output for every input).
- Engine: `jni.cpp` comment about `vocabMaskHi` callers updated (comment only). `libima_engine.so`
  rebuilt for both ABIs: x86_64 11,234,040 B (sha256 `74e885ac…`), arm64-v8a 12,098,608 B
  (sha256 `05b1ef13…`), 21 `Java_*` symbols each (21 `JNIEXPORT` in `jni.cpp`; checked with `llvm-nm`). No engine logic changed, so the host
  selftest was not re-run; the v1.24.0 selftest and golden `learn 8 1 diode 4096` numbers stand.
- Device measurement, experiment 13 at 512 tokens per arm (emulator API 37 x86_64, build 484,
  `test.csv_9331.tokens` via the virtual SD card, 32×16, loss masked at run time to 11,259 ids,
  uniform 9.329, fresh start, 466 s): flip rate 1.11e-03 → 5.56e-04 → 2.78e-04 (halves and
  quarters), total loss 15.2047 → 15.0106 → 14.6814 (mostly MTP 7.3887 → 7.3943 → 7.0138),
  top-1 3.5% → 3.3% → 5.7%, next-token 9.0706 → 9.1319 → 9.1955 (best at ×1.0, as at 256
  tokens: 9.2594 → 9.3235 → 9.3363); MTP top-1 0.0%, scope 0.2/4.7/2.1%, boundary 2.9/4.3/3.5%,
  0 FATAL. The automatic Dashboard default stays 1.0 (`AutoPrototype.LEARN_SCALE`). Full table:
  `docs/TESTING.md` §v1.25.0.
- Tests: 76 JVM tests (`PrototypeTextTest` 51, +1: rate choices, labels, `rateChoiceIndex`
  restore and the `RATE_EXPERIMENT` subset), 0 failed, 0 warnings. APK 11,727,092 B, sha256
  `d56493b32a1074d6904f1141b0ad5f13895eee0029290dac2f49e839637b6c1b`, versionCode 39. Release
  v1.25.0 (id 498216858) with asset `IMA-Trainer-1.25.0.apk`.
- Compatibility: saved results (including the v1.24.0 16×16 experiment-13 result with its old
  note text), checkpoints, vocabulary locks and reports are unchanged; a config without
  `flipScale` keeps 1.0; experiment IDs 1–12 keep their configs.
- Audit pass (v1.25.0, docs only — the released APK was not rebuilt): SPEC 7, DESIGN 7,
  CORRECTNESS 6, QUALITY 7. The auditor confirmed the build log (3m 57s, 76/0 tests, 0
  warnings), the `.so` sizes/hashes and 21 exported `Java_*` symbols each, the APK/cert/packaged
  libs, the live release asset and digest, every experiment, relaunch and updater number, the
  spinner restore both ways and that results 1–12 print no mask note. Gaps recorded in
  `docs/PROJECT_STATUS.md`: the measurement stops at 512 tokens per arm (the Standard 128×16
  run is next); the `NOT masked` branch has no test and was not exercised on a device; the mask
  note should move to a tested `PrototypeFormat` helper; `maskError` repeats "all 256,000 ids";
  `armSummary` has no `Locale.US`; relaunch wording corrected (notes were read before the
  relaunch).

## v1.24.0 — 2026-12-26

**The learning-rate lever on the phone: Training-tab control, Experiment 13 with a stream-masked
loss, and the adaptive-threshold fix.** Finishes the v1.23.0 audit follow-ups; no change to the
model spec, weights, checkpoints or generation.

- Engine (C++): `Model::setConfig` re-applies the per-tensor learning-rate bases only when the
  optimizer or `flipScale` changes. Before, every `setConfig` called `applyLearnRates()`, and
  `BinaryOptimizer::setBase` sets `theta = base`, so a mid-session `Apply config` silently reset
  the adaptive flip threshold of a running session (Diode, PBF, SGDAT). New
  `Model::learnThreshold(tensorId)` accessor; host selftest block 6 adds `thetaMoved=yes
  thetaKept=yes thetaReset=yes`. Behavior at 1.0 is identical (host `learn 8 1 diode 4096`:
  lossNext 8.97663, flips 702274, evalNll 8.73243). `libima_engine.so` rebuilt for both ABIs:
  x86_64 11,233,992 B (sha256 `39f48c726e47…`), arm64-v8a 12,098,576 B (sha256 `eec764741773…`),
  21 `Native_*` each.
- Training tab (Kotlin): new `Learning-rate scale (flipScale; 1.0 = original bases)` spinner
  with 1.0× (default), 0.5×, 0.25×, 0.125×, 2× and 4×; it is part of the config JSON sent by
  `Apply config` and `Start training` (`flipScale`; absent = 1.0, the engine clamps to
  0.0625..16). The duplicate `Engine.setConfig` call in `startTraining` is removed.
- Experiments: new experiment 13 `Learning rate ×1.0 vs ×0.5 vs ×0.25` (three arms, fresh
  deterministic session each, token file A). `Arm.maskToStream` sets `vocabMaskHi` at run time to
  the stream's observed id range + 1 (`Experiments.streamMask(InputStream)` reads the first
  2,000,000 int32 LE tokens; valid when 2..255,999; `streamVocabMask(ctx, tf)` handles internal
  files and SAF documents), so the arm loss is on the ln(mask) scale like the Dashboard
  prototype; the arm result stores `vocabMaskHi` and the arm summary adds `· loss masked to N
  ids`. Experiments 1–12 are unchanged (7 still not run in-app).
- Kotlin fixes from the v1.23.0 audit: `PrototypeFormat.normalizeScale` (non-finite or <= 0 →
  1.0, clamp 0.0625..16, the engine rule) is shared by `rateLabel` and `readyDetail` (a stored
  `flipScale` 0.01 shows ×0.0625, 100 shows ×16); `unseenSummary` takes value and label from one
  source (a stored masked NLL with an invalid label prints `uniform reference 9.329` with no
  `(ln 256,000)` claim); the redundant `r.has("flipScale")` guard is removed.
- Device measurement, experiment 13 (emulator API 37 x86_64, build 483, `test.csv_9331.tokens`
  via the virtual SD card, 16×16 = 256 tokens per arm, loss masked at run time to 11,259 ids,
  uniform 9.329): lower rates cut the flip rate (1.07e-03 → 5.32e-04 → 2.70e-04), the total EMA
  (15.0296 → 14.5433 → 14.0160, mostly MTP 7.1140 → 6.6500 → 6.3971) and raised top-1 (1.6% →
  2.3% → 4.3%), but the next-token loss was best at ×1.0 (9.2594 vs 9.3235 vs 9.3363); MTP top-1
  0.0% for all arms. The automatic Dashboard default stays 1.0. Full arm table: `docs/TESTING.md`
  §v1.24.0.
- Training tab on build 483 with 0.5×: 4 chunks · 64 tokens done in 29 s, EMA 17.2416,
  next-token 13.2228 (full 256,000-id loss), flip rate 3.965e-04 (total flips 3,522,030),
  2.3760 tok/s. Dashboard saved result unchanged on build 483 (app 1.24.0 (versionCode 38), EMA
  15.495, next-token 9.081, top-1 3.7%, unseen 9.051 vs 9.329, no rate note).
- Tests: 75 JVM tests (`PrototypeTextTest` 50, +4: normalizeScale/rateLabel clamp and
  readyDetail, stored masked NLL without a valid label, `streamMask` parsing and range rules,
  experiment 13 arms and note), 0 failed, 0 warnings.
- Compatibility: saved results, checkpoints, vocabulary locks and reports are unchanged; a
  config without `flipScale` keeps 1.0; experiment IDs 1–12 keep their configs.
- Audit pass (v1.24.0, docs only — the released APK was not rebuilt): SPEC 8, DESIGN 7,
  CORRECTNESS 8, QUALITY 6. The audit confirmed the selftest, the 1.0 golden numbers, the APK
  contents and all device numbers; this pass fixed the stale "experiments keep the full-vocab
  loss" statements (experiment 13 masks), the "12 experiments" count and the repeated arm
  table. Open items are in `docs/PROJECT_STATUS.md`.

## v1.23.0 — 2026-12-26

**Learning-rate multiplier `flipScale`, a measured learning-rate study, and the remaining mask
fixes.** Priority-2 work on the learning itself; no change to the model spec, weights, checkpoints
or generation.

- Engine (C++): `ModelConfig.flipScale` (default 1.0; normalized in `Model::setConfig`: non-finite
  or <= 0 → 1.0, clamped to 0.0625..16). `Model::applyLearnRates()` computes every per-tensor base
  flip probability (emb.codebook 1/16, emb.up 1/64, out_mix./mtp./acl./mem. 1/128, ctrl. 1/256,
  else 1/512) times `flipScale` and calls the optimizer's `setBase`; it runs in the constructor and
  on every `setConfig`, so 1.0 reproduces the old bases. New `Model::learnBase(tensorId)` reports a
  tensor's effective base. `jni.cpp` `applyConfig` reads `flipScale` (absent = 1.0, so Training-tab
  and experiment sessions are unchanged) and `modelConfigJson` reports it. `libima_engine.so`
  rebuilt for both ABIs: x86_64 11,233,712 B (sha256 `34938f9d61b8…`), arm64-v8a 12,098,296 B
  (sha256 `4f6c5a626053…`), 21 `Native_*` each.
- Host harness (`engine/host/host_main.cpp`, not packaged): `learn` takes an optional 6th
  `flipScale` argument and prints it; new selftest block 6 checks the default base (emb.codebook
  0.0625), 4× → 0.25, 0 and NaN → 1.0, and the clamp (16× → 16); selftest block 5 also checks that
  `vocabMask(kVocab)` is the full range. `selftest 16` exit 0.
- Automatic prototype: `AutoPrototype` records `flipScale` in its result (constant `LEARN_SCALE`,
  1.0) and `PrototypeReport.readyDetail` appends `· learning rate ×<value>` (via
  `PrototypeFormat.rateLabel`) when the stored value is present and not 1.0; older results and the
  default print no note. No in-app control sends a non-1.0 value yet (Training tab and
  Experiments build their config without the key, `LEARN_SCALE` is 1.0); the note was verified
  on the released build 482 with a result saved by the 0.5 probe build 481.
- Learning-rate study: host harness (`learn 120 3 diode 4096 <scale>`, masked to 4096 ids, uniform
  8.318, 357 steps on its repeating 8-token pattern) and emulator (fresh Quick, 512 tokens,
  vocabulary 11,262, uniform 9.329). Host evalNll: ×0.5 7.860, ×0.25 7.987, ×0.125 8.049 and
  IMA-SGDAT ×1.0 8.026 ended below uniform; ×1.0 8.336, IMA-PBF ×1.0 8.338 and ×4 8.493 did not;
  ×16 9.240 was worse. Device ×0.5 (probe build 481): total EMA 14.842 (from 15.495) and lower
  auxiliary losses, but next-token 9.084 (from 9.081), top-1 2.3% (from 3.7%), unseen NLL 9.183
  (from 9.051) — no clear gain on real text. The automatic default stays 1.0 and the released
  build 482 fresh Quick run reproduces the v1.22.x numbers. Full table: `docs/TESTING.md` §v1.23.0.
- Latent fixes from the v1.22.1 audit (Kotlin): `PrototypeFormat.vocabMask` returns 0 for
  `vocabSize >= VOCAB_SIZE` (256,000 is the full head, not a mask, plus tests);
  `PrototypeReport.lossRange` uses `PrototypeFormat.normalizeMask`; `unseenSummary` derives the
  uniform NLL from `evalUniformLabel` through new `idsFromLabel(label)` (label wins when valid,
  else the stored `evalUniformNll`, else `UNIFORM_NLL`), and `AutoPrototype` no longer writes
  `evalUniformNll` (older results print the same line; ln(11,262) and ln(256,000) are unchanged).
- Tests: 71 JVM tests (`PrototypeTextTest` 46, +2: label-derived uniform reference and id parsing;
  learning-rate note and labels), 0 failed, 0 warnings.
- Compatibility: saved results, checkpoints, vocabulary locks and reports are unchanged; a result
  saved by v1.23.0 carries `flipScale` (1.0 = no note).
- Audit pass (v1.23.0, docs only — the released APK was not rebuilt): SPEC 6, DESIGN 7,
  CORRECTNESS 7, QUALITY 7. The auditor confirmed the old-vs-new equivalence at 1.0, the
  packaged `flipScale` string and the documented numbers; the open gaps (no in-app `flipScale`
  control yet, `setConfig` resets the adaptive threshold, `unseenSummary` mixed-source edge,
  `rateLabel` display clamp) are recorded in `docs/PROJECT_STATUS.md`.

## v1.22.1 — 2026-12-26

**Finish the vocabulary mask: MTP top-1 metric, one mask owner, Training-tab note.** Follow-up to
the v1.22.0 audit, no change to the loss, the weights or the model.

- Engine (C++): `Model::mtpForward` records a second, metric-only top-1 over `vocabLimit()`
  (`lastMtpMetricTop1_`); `trainStep` reports it as `mtpTop1`, so "MTP top-1" in a masked run is
  on the same 11,262-id scale as top-1. `lastMtpTop1_` stays the full-head argmax for the
  generation draft check (which re-picks inside `[lo, hi)` when masked). Mask 0 is unchanged (the
  metric equals the full-head argmax). Weights, spec (256,000,000 parameters, 32,000,000 B
  payload), checkpoints and generation are unchanged. `libima_engine.so` rebuilt for both ABIs:
  x86_64 11,230,592 B (sha256 `a37bd466…`), arm64-v8a 12,092,984 B (sha256 `005b8480…`),
  21 `Native_*` each.
- Host harness (`engine/host/host_main.cpp`, not packaged): selftest block 5 hardened — compares
  against ln(mask), checks the boundary masks (0, 1, `kVocab` + 1 and negative are off; `kVocab`
  is a valid full-range mask), checks that the masked MTP metric stays inside the mask, and
  checks that a chunk with ids at or beyond the mask does not crash or give NaN (1e-12 floor,
  27.631). Output: `vocabMask invalidOff=yes fullOn=yes limit=2000 uniform=7.6009
  maskedEvalNll=8.40878 fullEvalNll=13.2452 maskedLossNext=8.13403 maskedTop1=0 mtpMasked=yes
  wideEvalNll=27.631 check=ok`, exit 0; earlier selftest lines unchanged.
- App (Kotlin): `PrototypeFormat` owns the mask rule and the label, matching the engine
  (`normalizeMask` 2..256,000 = mask, else 0; `lossMask(result)`, `vocabMask(vocabSize, minVocab)`,
  `evalMask(evaluator result)`, `vocabLabel(mask)`, `VOCAB_SIZE`, `VOCAB_LABEL`, `MASK_MIN`).
  `AutoPrototype` and `PrototypeReport` (history, comparison line, ready detail) use them; the
  stored-but-unread `evalMaskHi` key is removed (results keep `evalUniformNll` and
  `evalUniformLabel`; old results still print 12.453 (ln 256,000)). The Training tab adds the
  line "Loss covers all 256,000 output ids (uniform guess ln 256,000 = 12.453). The automatic
  prototype on the Dashboard masks its loss to the built vocabulary."
- Tests: 69 host JVM tests (PrototypeTextTest 44, +5 for the mask helpers, out-of-range
  normalization and mask-1 handling), 0 failed, 0 warnings.
- Emulator (Android 17 x86_64, build 480, installed over v1.22.0 data): saved v1.22.0 masked
  result unchanged; Training-tab note shown and `Start training` (4 chunks, 64 tokens, no mask
  key) finished done with full-vocab loss (EMA 17.5645, next-token 13.0427, top-1 1.56%);
  Dashboard fresh Quick run reproduced the masked numbers (EMA 15.495, next-token 9.081, top-1
  3.7%, MTP top-1 0.0%, unseen 9.051 vs 9.329 (ln 11,262)), checks 7/7, masked-to-masked
  comparison, 0 FATAL.
- Compatibility: saved results and history entries from v1.22.0 (and earlier) render the same;
  the mask helper treats 1 and values above 256,000 as off, like the engine.

## v1.22.0 — 2026-12-26

**Vocabulary-masked training loss and evaluation for the automatic prototype.** The automatic
prototype reported its loss and unseen NLL over all 256,000 output ids, so a model that can only
pick from its ~11,000-token vocabulary was scored against ~245,000 ids it can never emit (the
uniform reference was ln 256,000 = 12.453, and reaching it was nearly impossible). Now the loss is
measured over the built vocabulary.

- Engine (C++): `ModelConfig.vocabMaskHi` (default 0 = off, the old full-256,000 path). When set
  (2 .. 256,000) the output softmax, the next-token NLL, top-1, the sampled-softmax negatives, the
  MTP sampled loss and `evaluateChunk` cover only output ids `[0, vocabMaskHi)`; probabilities
  beyond the mask are zeroed. `Model::vocabLimit()` returns the limit. Weights, the 256,000,000
  parameter spec, checkpoints and generation are unchanged (`generate` still picks inside
  `[vocabMin, vocabMax)`).
- JNI: `setConfig` reads `vocabMaskHi` (absent key = 0, so the Training tab and in-app experiments
  keep the full-vocab loss), `modelConfigJson` reports it, `evaluateFile` returns the effective
  `vocabMaskHi` it scored with.
- App: `AutoPrototype.train` passes `vocabMaskHi = vocabSize` (the built vocabulary). A run stores
  `vocabLossMask`, the ready detail adds `· loss masked to 11,262 of 256,000 ids`, history entries
  add `· loss masked to 11,262 ids`. The unseen evaluation stores `evalUniformNll = ln(mask)` and
  `evalUniformLabel` (for example `9.329 (ln 11,262)`); old results without these keys keep
  printing `12.453 (ln 256,000)`. `previousLine` compares next-token loss, loss EMA, top-1 and
  unseen NLL only when both runs have the same `vocabLossMask`; otherwise it prints `loss not
  compared (previous run scored all 256,000 ids, this run scored 11,262 vocabulary ids)` and only
  the speed delta.
- Native libraries: `libima_engine.so` rebuilt for `arm64-v8a` (12,092,456 B) and `x86_64`
  (11,229,504 B) with NDK 28.2.13676358, CMake 3.31.6, android-29 Release; both still export 769
  dynamic symbols (21 `Native_*`).
- Known gaps of this release (status after v1.22.1): `MTP top-1` in the accuracy line was still
  an argmax over all 256,000 ids — fixed in v1.22.1 (metric over `vocabLimit()`); the Training
  tab showed no mask hint — note added in v1.22.1 (the experiments tab still has no note); the
  mask-validity rule and the `256,000` label were repeated in several Kotlin places — one owner in
  `PrototypeFormat` since v1.22.1; the form key `evalMaskHi` was stored but not read — no longer
  written since v1.22.1; a target id at or beyond the mask scores as the 1e-12 floor — kept by
  design (the automatic run masks to the stream's vocabulary, so it cannot hit this).
- Tests: 64 host JVM tests (PrototypeTextTest 39, +5 for the masked loss), 0 failed, 0 warnings.
  Host harness (`engine/host/host_main.cpp`, not packaged): selftest block `vocabMask … check=ok`;
  `learn` takes an optional 5th argument for the mask. On the host's forced 8-token pattern
  (120 tokens, 3 rounds) both the full and the 4,096-masked losses stay near their uniform values,
  so no learning claim comes from the host run.
- Emulator (Android 17 x86_64, build 479, installed over v1.21.0 data): the old unmasked result
  renders exactly as before; a fresh masked Quick run (512 tokens) reached next-token 9.081, loss
  EMA 15.495, top-1 3.7%, unseen NLL 9.051 vs uniform 9.329 (ln 11,262), checks 7/7, and samples
  read as word-like text (`confoundssleepsoundsavoidhuntsmen…`); `Train more` (498 tokens) gave
  next-token 9.097 (+0.017), loss EMA 15.349 (−0.146), top-1 4.2% (+0.5%), unseen 9.109 on the next
  window. Honest result: the loss is now a real over-the-vocabulary number and the fresh run is
  slightly better than uniform, but one more small pass does not lower it much.
- Compatibility: saved results, history entries and checkpoints from earlier versions load and
  render unchanged; the mask of a run is recorded in its result and history entry. The Training
  tab and experiments are unchanged (full 256,000-id loss, the old 12.453 reference).

## v1.21.0 — 2026-12-26

**Saved manual-check options and one-tap `Train more` continuation**

* What changed: `PrototypePrefs` adds `MANUAL_LENGTHS` (24 / 64 / 128 tokens), `manualLenIndex` /
  `setManualLenIndex` (`proto_manual_len`, default 0 = 24 tokens) and `manualStopBoundary` /
  `setManualStopBoundary` (`proto_manual_boundary`, default 1 = stop at the ACL boundary).
  `DashboardScreen.build()` restores the `Length` spinner and the `Stop at ACL boundary` switch
  from the app settings; the spinner and switch listeners save a changed value, and
  `runManualCheck` saves both again before the check. The Dashboard adds the button
  `Train more (continue, same budget)`: it is visible only while a valid checkpoint exists (and
  hidden while a run is in progress), sets the start mode to Continue with `Latest valid`, and
  starts a Continue run with the budget in the spinner (`AutoPrototype.start(ctx, chunks, true,
  null)`). The Dashboard card description and the manual-check text say that the options are
  saved. No engine, tokenizer, JNI or native library change; 59 host tests unchanged. APK
  11,717,784 B, SHA-256 `8a219cee44b0569f17a5e907cf010cbba24868e30e376298f4a353b2e3e855ca`.
* Why: the v1.20.0 audit follow-up — the manual-check length and boundary choice reset to 24
  tokens / on when the Dashboard was rebuilt, and a continued run took two spinner changes and a
  Start press. PROJECT_STATUS priority 2 also asks for more training signal per run: `Train more`
  makes repeated continuation one tap so the "vs previous" line shows the change per pass.
* Components: `app/src/main/java/com/iqmax/ima/PrototypePrefs.kt`, `DashboardScreen.kt`,
  `app/build.gradle.kts` (1.21.0, versionCode 34), README and docs.
* Compatibility: no data format, checkpoint, vocabulary or result-schema change. Results and
  manual checks saved by older versions load and render unchanged. Missing preference keys give
  the old defaults (24 tokens, stop at the boundary on). No APK permission or minSdk change
  (minSdk 29).
* Verification (emulator API 37 x86_64, build 478, installed over the v1.20.0 data): the
  manual-check choice 64 tokens / off survived a tab switch, a `force-stop` and a new app
  process; `Check now` made 64 tokens, `boundary stop: off`, `ACL boundary hit after 12 tokens`,
  readable 275; 24 tokens / on survived a tab switch. `Train more` continued from
  `proto_1225_201839` (512 tokens): READY in 166 s, 32 / 32 chunks · 498 tokens (EOS stop) ·
  3.28 tok/s, new checkpoint `proto_1225_205851` (VALID LAYOUT, 64.1 MB), checks 7 / 7, 0 FATAL.
  Honest loss result: next-token 11.997 (vs previous −0.001), loss EMA 18.652 (+0.036), top-1
  1.2% (vs 3.3%, −2.1%), speed 3.28 tok/s (−0.12); the unseen NLL 12.326 (uniform reference 12.453) was
  measured on the next 128-token window (tokens 1,024–1,151), not the previous run's window
  (11.833, tokens 512–639), so that difference is not like-for-like. 498 more tokens did not
  lower the loss materially. Host tests: 59 (PrototypeTextTest 34), 0 failed, 0 warnings.
  Details in `docs/TESTING.md` §v1.21.0.
* Release: GitHub release `v1.21.0`, id 498063659, created 2026-12-26T05:06:44Z, published
  05:07:02Z, asset `IMA-Trainer-1.21.0.apk` 11,717,784 bytes, digest
  `sha256:8a219cee44b0569f17a5e907cf010cbba24868e30e376298f4a353b2e3e855ca`. Updater after the
  release: `Up to date: v1.21.0 (latest release: v1.21.0).`

## v1.20.0 — 2026-12-26

**Longer prototype sample with the ACL boundary stop off; manual-check length and boundary options**

* What changed: `Model::generate` takes `stopAtBoundary` (default true) and records
  `firstBoundaryStep` (the token count after which the ACL scope boundary check first fired, even
  when the stop is off); the JNI `Native.generate` call takes the flag as its last argument and
  returns `stopAtBoundary` and `firstBoundaryStep`. `libima_engine.so` was rebuilt for `arm64-v8a`
  (12,085,200 B) and `x86_64` (11,224,584 B) with NDK 28.2.13676358, CMake 3.31.6 and
  `-DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release` (the engine library is prebuilt and
  not compiled by Gradle). `Engine.generate` and `AutoPrototype.maskedCompletion` pass the flag.
  The automatic run adds one longer sample (`longSample`, `longSampleMax = 64`): the best prompt
  again for up to 64 tokens with the boundary stop off. The manual check gets a
  `Length: 24 / 64 / 128 tokens` spinner and a `Stop at ACL boundary` switch (default on); the
  saved check records `maxTokens` (clamped to 1..128, before 1..64), `stopAtBoundary` and
  `firstBoundaryStep`. The Dashboard card shows a `LONGER` row (prompt with `ACL boundary stop
  off`, text, meta), the report adds a `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)`
  block after the samples, and the manual output and the report's `LAST MANUAL CHECK` add
  `boundary stop on/off` and `ACL boundary hit after N tokens` / `ACL boundary hit: none` (old
  saved manual checks print unchanged). Training, losses and checks are unchanged: the
  fresh-weight Quick run reports the same EMA 18.616, next-token 11.997 and unseen NLL 11.833 as
  on v1.19.1.
* Why: PROJECT_STATUS priority 2 — samples stopped at the ACL boundary after 1–11 tokens and a
  longer sample was still open.
* Affected: `engine/include/ima/model.hpp`, `engine/src/model_infer.cpp`, `engine/src/jni.cpp`,
  `app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_engine.so`, `Native.kt`, `Engine.kt`, `Auto.kt`,
  `PrototypeReport.kt`, `DashboardScreen.kt`, `PrototypeTextTest.kt` (4 new tests: 34; 59 host
  tests in total), `app/build.gradle.kts` (version 1.20.0, versionCode 33). After the audit the
  host harness `engine/host/host_main.cpp` (not part of the APK) prints `firstBoundaryStep` and
  checks the stop-off run (32 tokens, same prefix, mask holds).
* Verification: emulator API 37 x86_64, build 477 (first build 476 still packaged the old
  prebuilt engine library, so the boundary-stop-off path still stopped at the boundary). See
  `docs/TESTING.md` §v1.20.0.
* Not exercised: the rebuilt `arm64-v8a` library on a phone, a 256-token manual check (UI offers
  24/64/128), and the `LONG SAMPLE` when the boundary never fires within 64 tokens (host-tested
  text only). The manual-check length and `Stop at ACL boundary` choice are not saved in the app
  settings: they reset to 24 tokens / on when the Dashboard is rebuilt.

## v1.19.1 — 2026-12-26

**Continue hint names the different-stream refusal only for bound checkpoints; accurate `SAF folder` stream label**

* What changed: `PrototypeFormat.continueHint` takes a fourth parameter `streamRecorded`;
  `DashboardScreen` passes `load.stream != null`. A checkpoint with `stream.json` gets the
  v1.19.0 sentence (`… A stream that cannot fill the budget from there, or is not the stream the
  checkpoint trained on, is refused before training.`); a checkpoint without one (older builds,
  Training tab, imported archives, manual saves with an unknown session stream) gets the v1.17.0
  sentence (`… A stream that cannot fill the budget from there is refused before training.`),
  because such a checkpoint is accepted on any stream. The prototype result key
  `tokenStreamStorage` is now `saf` only for a SAF document on removable storage (the microSD
  card), `saf_folder` for a SAF folder on non-removable storage, and `app` for internal storage;
  `PrototypeReport` prints `microSD`, `SAF folder` or `internal` respectively (before, every SAF
  stream printed as `microSD`).
* Why: the v1.19.0 audit named the hint overclaim for unbound checkpoints; the SAF-folder
  continued run on the emulator (priority 4) showed the report calling a non-removable SAF
  folder `microSD`.
* Affected: `PrototypeFormat.kt`, `DashboardScreen.kt`, `Auto.kt`, `PrototypeReport.kt`,
  `PrototypeTextTest.kt` (new test `continueHintNamesTheDifferentStreamRefusalOnlyWhenAStreamIsRecorded`
  plus a `SAF folder` report assertion; 30 tests), `app/build.gradle.kts` (version 1.19.1,
  versionCode 32). No engine, tokenizer, JNI or checkpoint-layout change; results saved by older
  builds keep their `saf`/`app` value and print as before.
* Verified (builds 473 and 474): `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL, 0 compiler warnings, 55 tests (9 + 10 + 30 + 6), 0 failed. Emulator API 37 x86_64
  with the storage folder `Documents/ima_saf` on primary storage (SAF folder; the AVD has no SD
  card): continued Quick runs on the SAF token stream `test.csv_63105.tokens` (52,347 tokens)
  READY from the unbound `proto_1225_144823` (147 s, checkpoint `proto_1225_182647`) and from the
  bound `proto_1225_182647` (152 s, report `token stream: test.csv_63105.tokens (52,347 tokens,
  SAF folder)`, checks 7 / 7, checkpoint `proto_1225_183855`); the bound `proto_1225_174926` was
  refused on the SAF stream after 6 s; hints correct for a bound checkpoint (clause) and for the
  chosen unbound `proto_1225_144823` (no clause); export of `PROTO_1225_183855` (9 files
  including `stream.json`), re-import as `proto_imp_test` with the same stream line, Verify
  `manifest + blobs verified, loaded`, deleted again. See `docs/TESTING.md` §v1.19.1.
* Not exercised: removable microSD storage (no SD card in the AVD), a manual save with no known
  session stream, a fresh-weights run on build 474, a continued run on the same stream bytes
  under another name, an unreadable stream, a corrupted or oversized `stream.json` on the
  device, and anything on a physical phone.
  Later covered on build 474 with a virtual SD card (see `docs/TESTING.md` "v1.19.1 post-release
  verification"): removable microSD storage, the same stream bytes under another name, a manual
  save without a known stream and a fresh-weights run.

## v1.19.0 — 2026-12-26

**Continued runs check the token stream the checkpoint trained on**

* What changed: a token stream now has an identity, the SHA-256 of the whole stream file with its
  name, byte length and token count (`StreamIdentity`). The automatic prototype computes it once
  per run (stored as `streamSha256` in the saved result) and writes it into the new checkpoint's
  sidecar `stream.json` next to `vocab.lock` when the run saves its checkpoint. A continued run
  compares the recorded identity of the checkpoint it will load with the selected stream before
  the checkpoint is loaded: a different stream is refused with an error that names both streams
  and both fingerprints, because the checkpoint's processed-token count is a position in its own
  stream only. A checkpoint without the sidecar (older versions, the Training tab, imported
  archives, manual saves without a known session stream) has an unknown stream and is accepted as
  before. Manual saves carry the current session's identity when it is known (after a prototype
  run or after loading a checkpoint with `stream.json`); fresh weights and Training-tab runs
  clear it. The Checkpoints screen shows `stream: <name> · <first 12 hex>… · <n> tokens` or
  `stream: not recorded` on each card; the Dashboard Continue hint now also says that a stream
  that is not the one the checkpoint trained on is refused before training.
* Why: since v1.17.0 a continued run starts at token N = the checkpoint's processed-token count.
  That count is a position in the stream the checkpoint trained on. If the newest token stream
  changed (a new tokenization, a deleted stream, a stream from another dataset, an imported
  checkpoint), the run silently started at token N of the wrong stream.
* Files: new `StreamIdentity.kt` and host test `StreamIdentityTest.kt` (6 tests); `Engine.kt`
  (optional `stream` parameter on `startTraining`/`startTrainingUri`, sidecar on save and at the
  end of training, `sessionStream`), `Auto.kt` (stream identity, mismatch refusal,
  `streamSha256`), `CheckpointStore.kt` (`Info.stream`), `PrototypeFormat.kt`
  (`streamMismatchError`, hint text), `CheckpointsScreen.kt` (stream line, card description),
  `PrototypeTextTest.kt` (29 tests), `app/build.gradle.kts` (version 1.19.0, versionCode 31).
* Compatibility: checkpoint layout and native manifest unchanged; `stream.json` is an extra
  sidecar (like `vocab.lock`) that export includes and import accepts as an unlisted file. Existing
  checkpoints work as checkpoints with an unknown stream. One behaviour change: a prototype
  Continue run whose checkpoint records a different stream is refused before the load. No engine,
  tokenizer or JNI change.
* Verified (build 472): `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL; 0 compiler warnings; 54 host tests (9 + 10 + 29 + 6), 0 failed; APK 11,709,120
  bytes, SHA-256 `8cb07571fa1e047d7177e548b14e511de48323bcc8b5d31b12687ca5698b4eb5`, versionCode
  31, versionName 1.19.0, same key. Emulator API 37 x86_64, build 472 installed over the v1.18.1
  data: existing checkpoints showed `stream: not recorded`; a continued run from the chosen
  unbound checkpoint `proto_1225_144823` (1,024 tokens) finished READY in 148 s
  (`starts at token 1,024`, 499 tokens, unseen NLL 12.348 on 128 tokens, checks 7 / 7, checkpoint
  `proto_1225_174356`), which then showed `stream: input.txt_82186.tokens · 9a079d600eb3… ·
  480,812 tokens`; a second continued run from `Latest valid: proto_1225_174356` (1,523 tokens,
  bound) was accepted on the same stream and finished READY in 144 s (`starts at token 1,523`,
  497 tokens, unseen NLL 11.982, checks 7 / 7, checkpoint `proto_1225_174926`, same stream line);
  a manual save carried the same stream line and was deleted again; after tokenizing `test.csv`
  (`test.csv_95402.tokens`), Continue from `proto_1225_174926` was refused after 5 s with the
  error naming both streams and fingerprints, and no checkpoint was added; no app FATAL
  EXCEPTION. See `docs/TESTING.md` §v1.19.0. Not exercised: fresh weights on build 472, a
  manual save without a known session stream, export/import of a `stream.json` checkpoint on the
  device, SAF/microSD continues, an unreadable stream, same bytes under another name, physical
  phone.

**v1.18.0 audit pass: helper comment and body tidy, `Latest valid` branch verified, doc consistency**

* What changed: the `PrototypeFormat` header comment now names the Dashboard and plain-field
  inputs, and `continueHint` formats the processed-token count once (same strings). The remaining
  v1.18.0 audit items are documentation: the `Latest valid` hint branch was exercised on the
  emulator (build 471); CHANGELOG dates follow the UTC convention stated at the top (the v1.18.0
  and v1.18.1 work is 2026-12-26 UTC); PROJECT_STATUS shows `PrototypeFormat` 89 lines and
  `./gradlew --no-daemon testDebugUnitTest assembleRelease`; one 128-column README line is
  rewrapped; the double "and" in `docs/ARCHITECTURE.md` is fixed; a known-limitation line records
  that the two pre-training stream checks are skipped when the stream length is unknown (0), so
  an empty stream fails inside training instead of before it.
* Files: `PrototypeFormat.kt` (90 → 89 lines), `app/build.gradle.kts` (version 1.18.1, versionCode
  30), `README.md`, `docs/ARCHITECTURE.md`, `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`,
  `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* Compatibility: no behaviour change; the hint strings read on the device are the same as v1.18.0.
* Verified (build 471): BUILD SUCCESSFUL in 3m 11s; 0 `w:` lines; 47 tests (9 + 10 + 28), 0
  failed; APK 11,701,228 bytes, SHA-256
  `2f8ae75308645c7a881e14f4c89921801cbc2aa0fd5a360a69d764f79b00a976`, versionCode 30, versionName
  1.18.1, same key. Emulator API 37 x86_64, build 471 installed over the v1.18.0 data after a cold
  boot of the AVD (the guest shell had hung during a UI dump; app data survived): chosen hint `…
  load proto_1225_144823 (1,024 tokens trained) first, then train the selected budget on the next
  part of the token stream, from token 1,024. …`; one swipe inside the spinner popup brought
  `Latest valid: proto_1225_161931` to the top; choosing it gave `Continue (latest valid
  checkpoint): load proto_1225_161931 (1,523 tokens trained) first, … from token 1,523. …` (kept
  after a relaunch); choosing `proto_1225_144823 · 1,024 tokens` restored the chosen hint (kept
  after a relaunch); report `app: 1.18.1 (versionCode 30)`, `status: READY`, `RUN HISTORY (newest
  first, 12 runs)`; updater before this release `Up to date: v1.18.1 (latest release: v1.18.0).`
  (`Last check: 2026-12-25 17:09:20`); no app FATAL EXCEPTION. Not exercised: a training run on
  build 471 (helper text only; the hint was read on the device), the unknown-count branch on a
  device, a fresh-weights run, the refusals, a continued run on a microSD/SAF token stream, a
  manual check, error/interrupted reports, report dialog buttons, physical phone. Release
  record: GitHub release `v1.18.1` (id 497904558, tag and `main` at `9b3f4ac`, created
  2026-12-26T01:11:39Z, asset 11,701,228 bytes, digest `sha256:2f8ae753…`); the in-app updater
  then reported `Up to date: v1.18.1 (latest release: v1.18.1).` (`Last check: 2026-12-25
  17:13:47`). See `docs/TESTING.md` §v1.18.1.

## v1.18.0 — 2026-12-26

**Dashboard Continue hint matches the v1.17.0 stream-offset behaviour; hint moved to a pure helper**

* What changed: the hint under the Dashboard start-mode spinners still said a continued run trains
  the selected budget "again from the start of the token stream". Since v1.17.0 it trains the next
  part of the stream from the checkpoint's processed-token count, so the hint was wrong. The text
  is now built by the new pure helper `PrototypeFormat.continueHint(loadName, processedTokens,
  chosen)` (used by `DashboardScreen`), names the checkpoint Continue will load, its
  processed-token count as the start token (`from token N`), and says that a stream that cannot
  fill the budget from there is refused before training (v1.17.1). With an unknown count it says
  `trained token count unknown` and `from the checkpoint's processed-token count`.
  `DashboardScreen.kt` 493 → 491 lines (the local formatting code moved to the helper);
  `PrototypeFormat.kt` 71 → 90 lines; `PrototypeTextTest.kt` 401 → 420 lines (one new test, 28 in
  the class).
* Why: user-visible text contradicted the actual training behaviour and the v1.17.1 short-stream
  refusal; moving it to `PrototypeFormat` makes it host-testable like the other prototype text.
* Files: `PrototypeFormat.kt`, `DashboardScreen.kt`, `PrototypeTextTest.kt`,
  `app/build.gradle.kts` (version 1.18.0, versionCode 29), `README.md`,
  `docs/ARCHITECTURE.md`, `docs/FEATURES.md`, `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`,
  `docs/TESTING.md`, `docs/PROJECT_STATUS.md` (also brings the stale header back to the current
  version and build).
* Compatibility: text only; no pipeline, JSON key, check, file format or native change. Old saved
  results and history are unchanged.
* Verified (build 470): `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 3m 12s; 0 `w:` lines; 47 tests (9 + 10 + 28), 0 failed; APK 11,701,240 bytes,
  SHA-256 `20c5243c199733ee4629ecc5128d942266845c6ee936bba2b910d363c2ffd02c`, versionCode 29,
  versionName 1.18.0, native code `arm64-v8a` + `x86_64`, same key. Emulator API 37 x86_64, build
  470 installed over the build 469 data: the hint for the chosen checkpoint `proto_1225_144823`
  reads `… Continue (chosen checkpoint): load proto_1225_144823 (1,024 tokens trained) first,
  then train the selected budget on the next part of the token stream, from token 1,024. A stream
  that cannot fill the budget from there is refused before training.`; choosing `proto_1225_161931
  · 1,523 tokens` changed it to `from token 1,523`, and choosing `proto_1225_144823` again
  restored it. A continued Quick run from `proto_1225_144823` (260 s) ended `READY` with
  `training: 32 chunks · 499 tokens of max 512 (chunks stop at EOS) · 2.18 tok/s · 7255
  ms/chunk · starts at token 1,024`, checkpoint `proto_1225_161931`, `unseen: NLL 12.348`, 7/7
  checks, history `#1 12-25 16:23` and the same numbers as the 16:03 run from that checkpoint
  (`vs previous Quick run: … +0.000 … speed −0.02 tok/s`); report `app: 1.18.0 (versionCode 29)`,
  `RUN HISTORY (newest first, 12 runs)`; no app FATAL EXCEPTION. Release record: GitHub release
  `v1.18.0` (id 497871980, tag and `main` at `73d2dbe`, asset 11,701,240 bytes, digest
  `sha256:20c5243c…`); the in-app updater then reported `Up to date: v1.18.0 (latest release:
  v1.18.0).` (`Last check: 2026-12-25 16:31:36`). The `Latest valid` branch was later observed on
  build 471 (see v1.18.1). Not exercised: a fresh-weights run on build 470, the short-stream and
  offset refusals, a continued run on a microSD/SAF token stream, a manual check on build 470,
  the report of an `error` or `interrupted` result, the report dialog button labels, physical
  phone. See `docs/TESTING.md` §v1.18.0.

## v1.17.1 — 2026-12-25

**Refuse a token stream that cannot fill the budget before training; v1.17.0 doc fixes**

* What changed: the v1.17.0 audit pass. New public pure helper
  `PrototypeFormat.shortStreamError(streamName, startToken, streamTokens, budgetChunks,
  chunkTokens)`: it returns an error text when fewer than `(budgetChunks − 1) × chunkTokens + 2`
  tokens are left from `startToken` (the smallest remaining count that can always fill the
  budget, because a chunk consumes at most `chunkTokens` tokens and less when it stops at EOS) and
  null when the budget fits or the stream length is unknown. `AutoPrototype.run` calls it after
  choosing the starting weights, for fresh and continued runs alike, so a stream that is too
  short ends `error` with `The token stream <name> has only … tokens left from token …; the
  <n>-chunk budget needs at least … tokens. Pick another token stream or checkpoint, or use a
  larger dataset.` instead of `READY` with a failed `training` check. `offsetError` is now
  public too (both helpers are covered by `PrototypeTextTest`, 27 tests). `readyDetail` reads
  `streamOffset` (not `resumedTokens`, which older results carry without a data offset) and says
  so in a comment.
* Documentation fixes: `docs/PROJECT_STATUS.md` measured unseen range `11.764–12.344` (the
  v1.17.0 run measured 11.764), held-out sentence after the trained part, the checkpoint/stream
  caveat (a checkpoint does not record which token stream its count belongs to; Training-tab and
  imported checkpoints are accepted and `starts at token N` shows the position used);
  `docs/ARCHITECTURE.md` file map and `PrototypeFormat` bullet include both stream helpers;
  `docs/TESTING.md` §v1.17.0 marks the eval start token as arithmetic and lists the SAF continue
  as not exercised; README and `docs/FEATURES.md` name the short-stream refusal.
* Files: `PrototypeFormat.kt` (71 lines), `Auto.kt` (666 lines), `PrototypeReport.kt` (390 lines,
  comment), `PrototypeTextTest.kt` (401 lines, 27 tests), `app/build.gradle.kts` (version 1.17.1,
  versionCode 28), `README.md`, `docs/ARCHITECTURE.md`, `docs/FEATURES.md`, `docs/CHANGELOG.md`,
  `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* Compatibility: no file name, JSON key, output text for runs that fit the budget, check or
  native change. A fresh or continued run on a stream too short for the budget now fails before
  training with a clear error instead of ending `READY` with a failed `training` check.
* Verified (build 469): `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL
  in 3m 32s; 0 `w:` lines; 46 tests (9 + 10 + 27), 0 failed; APK 11,700,452 bytes, SHA-256
  `10e63ebf8bd693d0c3811759569810f0b77632a641ba2ccd3aa1a32ad2380a58`, versionCode 28, versionName
  1.17.1, native code `arm64-v8a` + `x86_64`, same key. Emulator API 37 x86_64, build 469
  installed over the build 468 data: the continued result restored with `starts at token 512`,
  checks 7/7, report `app: 1.17.1 (versionCode 28)`, `RUN HISTORY (newest first, 12 runs)`, and
  the checkpoint list (`Latest valid: proto_1225_153558`, `proto_1225_144823 · 1,024 tokens`, …).
  A continued Quick run from the pre-v1.17.0 continued checkpoint `proto_1225_144823` (257 s)
  ended `READY` with `training: 32 chunks · 499 tokens of max 512 (chunks stop at EOS) · 2.20
  tok/s · 7166 ms/chunk · starts at token 1,024`, checkpoint `proto_1225_155923`, `unseen: NLL
  12.348 (17.81 bits/token)`, 7/7 checks and history `#1 12-25 16:03 · Quick 32 chunks · from
  proto_1225_144823 (1,024 tokens before) … proto_1225_155923`; no app FATAL EXCEPTION. Release
  record: GitHub release `v1.17.1` (id 497853289, tag and `main` at `916f15c`, asset 11,700,452
  bytes, digest `sha256:10e63ebf…`); the in-app updater then reported `Up to date: v1.17.1
  (latest release: v1.17.1).` (`Last check: 2026-12-25 16:06:23`). Not exercised: the short-stream
  and offset refusals on the emulator (host tests only), a continued run on a microSD/SAF token
  stream, a fresh-weights run on build 469, a manual check on build 469, the report of an `error`
  or `interrupted` result, the report dialog button labels, physical phone. See
  `docs/TESTING.md` §v1.17.1.

## v1.17.0 — 2026-12-25

**Continued prototype runs train the next token segment (stream offset)**

* What changed: a run that continues from a checkpoint now also continues in the data. Before,
  `AutoPrototype.train` always started the token stream at token 0, so a continued run trained
  the same first tokens again and the unseen evaluation re-scored tokens inside that first part.
  Now the stream token index where training reads (`streamOffset`) is the model's
  `modelProcessedTokens` after the checkpoint load (0 for fresh weights). `Engine.startTraining`
  already accepts that offset (it seeks the stream file to `streamOffset × 4` bytes); the
  prototype now passes it and stores it in the `train_resume_tokens` preference too.
  The unseen evaluation starts at `streamOffset + trainedTokens` (the first token after the part
  this run trained). If the checkpoint's processed-token count reaches or passes the end of the
  token stream, the run fails before training with the `PrototypeFormat.offsetError` text:
  `The checkpoint <name> has processed … tokens, but the token stream <name> has only … tokens.
  Pick another checkpoint or token stream, or use fresh weights.` The result stores `streamOffset`
  and `readyDetail` appends ` · starts at token <n>` to the training line when it is above 0.
* Files: `Auto.kt` (662 lines: `streamOffset`, `evalStart`, `train(..., streamOffset)`),
  `PrototypeFormat.kt` (53 lines: new `offsetError`), `PrototypeReport.kt` (389 lines:
  `starts at token`), `Engine.kt` (KDoc: `resumeTokens` is the stream token index),
  `app/build.gradle.kts` (version 1.17.0, versionCode 27), `PrototypeTextTest.kt` (two new
  tests), `README.md`, `docs/ARCHITECTURE.md`, `docs/FEATURES.md`, `docs/CHANGELOG.md`,
  `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* Compatibility: saved results without `streamOffset` render as before; checkpoints are
  unchanged. Checkpoints saved before v1.17.0 can have a processed-token count larger than the
  data they trained on (old continued runs re-read the stream from token 0); continuing from
  them starts at that count. No native, tokenizer or saved-format change.
* Why: this removes the documented limit that Continue was only a restart of the weights. With
  the offset, repeated Continue runs walk through the token stream and each unseen evaluation
  scores tokens the model has not trained on. The `training` line shows where the run started.
* Verified (build 468): `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL
  in 4m 27s; 0 `w:` lines; 45 tests (9 + 10 + 26), 0 failed; APK 11,699,944 bytes, SHA-256
  `6f6b3e8cda7afa2a2e90d27b8e1cca0d3134a91b18c7ab2bd1266aa0a6b99d2f`, versionCode 27, versionName
  1.17.0, native code `arm64-v8a` + `x86_64`, same key. Emulator API 37 x86_64, build 468
  installed over the build 467 data: the saved fresh run restored (no `starts at token`), checks
  7/7, report `app: 1.17.0 (versionCode 27)` and `RUN HISTORY (newest first, 12 runs)`; a
  continued Quick run (from `proto_1225_110754`, 255 s) ended `READY` with `start: continued from
  proto_1225_110754 (512 tokens trained before this run)`, `training: 32 chunks · 498 tokens of
  max 512 (chunks stop at EOS) · 2.26 tok/s · 6971 ms/chunk · starts at token 512`, checkpoint
  `proto_1225_153558`, `unseen: NLL 11.764 (16.97 bits/token) on 128 tokens after the trained
  part · uniform reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks): next-token
  loss −0.252 · loss EMA +0.321 · top-1 accuracy +2.5% · unseen NLL −0.189 · speed +0.13 tok/s`,
  checks 7/7 and history `#1 12-25 15:39 · Quick 32 chunks · from proto_1225_110754 (512 tokens
  before) … proto_1225_153558`; no app FATAL EXCEPTION. Release record: GitHub release `v1.17.0`
  (id 497838151, tag and `main` at `cebaa3f`, asset 11,699,944 bytes, digest `sha256:6f6b3e8c…`);
  the in-app updater then reported `Up to date: v1.17.0 (latest release: v1.17.0).` (`Last check:
  2026-12-25 15:43:39`). Not exercised: the pre-training offset error on the emulator (host test
  only), a fresh-weights run on build 468, a manual check on build 468, the report of an `error`
  or `interrupted` result, the report dialog button labels, physical phone. See
  `docs/TESTING.md` §v1.17.0.

## v1.16.1 — 2026-12-25

**PrototypeStore as the single writer of its files, with host tests for the store rules**

* What changed: the v1.16.0 audit found that `AutoPrototype` still wrote `manual_check.json` and
  seeded/wrote the history itself, that the first-use seeding rule existed twice, and that the
  store's file rules had no automated coverage. In `PrototypeStore.kt` (137 lines, was 99):
  * new `saveManualCheck(ctx, jo)`; `AutoPrototype.manualCheck` calls it instead of writing the
    file; `AutoPrototype.start` calls the new `historyBeforeRun(ctx)` (load history or seeded
    entries, and write the seeded entries on first use), so `Auto.kt` no longer touches a `File`.
  * the cache now records the directory it came from (it never crosses directories); the three
    read blocks share one `readText` helper and the file names are constants.
  * every rule has an internal `File` overload (`load`, `persist`, `loadHistory`, `saveHistory`,
    `appendHistory`, `historyBeforeRun`, `loadManualCheck`, `saveManualCheck`); the `Context`
    functions use `Engine.logsDir()` and delegate.
  * `Auto.kt` is 652 lines (was 653).
* New tests: `app/src/test/java/com/iqmax/ima/PrototypeStoreTest.kt`, 10 host JVM tests in fresh
  temporary directories: persist/load cache, `running` → `interrupted` (status only), missing or
  broken files, cache isolation across directories, the 12-entry newest-first history cap,
  wall-clock `finishedAt`, first-use history seeding, `historyBeforeRun` write-once, manual-check
  round-trip. `PrototypeTextTest.kt`: the default-locale test checks `startLine` instead of a
  JDK-only `String.format` call; the `specSummary` test asserts the full ok and MISMATCH layouts.
* Documentation correction: the v1.16.0 TESTING note no longer says the host tests cover the fresh
  path; they covered the format functions, and since this release also the store rules.
* Files: `PrototypeStore.kt`, `Auto.kt`, `app/src/test/java/com/iqmax/ima/PrototypeStoreTest.kt`
  (new), `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts` (version
  1.16.1, versionCode 26), `README.md`, `docs/ARCHITECTURE.md`, `docs/CHANGELOG.md`,
  `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* Compatibility: no file name, JSON key, output text, check, on-disk behavior or native change.
* Verified (build 467): first test pass had 3 failures, all wrong expectations in the new tests
  (fixed in the tests, no app change); final `gradle --no-daemon testDebugUnitTest assembleRelease`
  → BUILD SUCCESSFUL in 3m 0s; 0 `w:` lines; 43 tests (9 + 24 + 10), 0 failed; APK 11,699,112
  bytes, SHA-256 `4aa05d9717ac8572a80daef0487df3b37aaa39bf141d9a2766bfece9781999f7`, versionCode
  26, versionName 1.16.1, native code `arm64-v8a` + `x86_64`, same key. Emulator API 37 x86_64,
  build 467 installed over the build 466 data: saved READY result restored, checks 7/7, report
  `app: 1.16.1 (versionCode 26)` and `RUN HISTORY (newest first, 11 runs)`; a fresh-weights Quick
  run (263 s) ended `READY` with `start: fresh weights …`, checkpoint `proto_1225_151401`, 2.13
  tok/s, unseen NLL 11.953, negative deltas `−0.029 / −0.191 / −0.6% / −0.391 / −0.16 tok/s`,
  checks 7/7 and history `#1 12-25 15:18 · Quick 32 chunks · fresh weights … proto_1225_151401`;
  no app FATAL EXCEPTION. Release record: GitHub release `v1.16.1` (id 497822905, tag and `main`
  at `97ca626`, asset 11,699,112 bytes, digest `sha256:4aa05d97…`); the in-app updater then
  reported `Up to date: v1.16.1 (latest release: v1.16.1).` (`Last check: 2026-12-25 15:21:57`).
  Not exercised: a manual check on the emulator (`saveManualCheck` covered by the host test), the
  report of an `error` or `interrupted` result, the report dialog button labels, physical phone.
  See `docs/TESTING.md` §v1.16.1.

## v1.16.0 — 2026-12-25

**One-way prototype result layer and host JVM tests for the result text**

* What changed: the prototype file persistence and the pure text helpers moved out of
  `AutoPrototype` and `PrototypeReport` into two new files. `PrototypeStore.kt` owns the three
  saved files: `prototype.json` (`stateFile`, `load`, `persist` with its cache),
  `prototype_history.json` (`historyFile`, `loadHistory`, `saveHistory`, `appendHistory`,
  `historyEntry`, private `HISTORY_MAX = 12`) and `manual_check.json` (`manualCheckFile`,
  `loadManualCheck`). `PrototypeFormat.kt` holds the pure helpers `UNIFORM_NLL`, `unseenSummary`,
  `f3`, `pct`, `fmtEta` and `floats`. `Auto.kt` keeps the pipeline, checks, samples, manual check
  and live run state (653 lines, was 674); `PrototypeReport.kt` keeps the card state, report,
  detail formatters and history lines (386 lines, was 460), exposes the JSON-to-text formatters
  as `internal` and adds the pure `formatHistory(entries, max)`. Dependencies are one-way:
  `AutoPrototype` and `PrototypeReport` use `PrototypeStore` and `PrototypeFormat`;
  `PrototypeReport` also reads the live run state (`running`, `step`, `progress`, `progressPm`)
  and two constants (`SAMPLE_VOCAB_MIN`, `CHUNK_TOKENS`) from `AutoPrototype`; no layer calls
  back into the pipeline. `DashboardScreen.kt` calls `PrototypeStore.loadManualCheck`.
  `app/build.gradle.kts` adds `testImplementation("org.json:json:20240303")`.
* New tests: `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, 24 host JVM tests for the
  real `org.json` to text mapping: number formats and `unseenSummary`, `startLine`, `previousLine`
  (deltas, U+2212 minus, missing values, unknown budget, no previous run), `otherDetail` /
  `stoppedDetail` states, `readyDetail` (full READY result, `evalError`, pre-v1.14 result,
  continued run), `checkRows`, `sampleRows` (verified fields, v1.1.0 fallback, old single sample,
  no printable text), `sampleSummary`, `specSummary`, `PrototypeStore.historyEntry` and
  `PrototypeReport.formatHistory` (three lines per entry, limits).
* Why: the v1.15.0 review named the prototype result layer as the next priority: `AutoPrototype`
  and `PrototypeReport` called each other in both directions, files and text were mixed, and the
  result text had no automated tests. The one-way split lets the text layer run on the JVM
  without an emulator.
* Files: `PrototypeStore.kt` (new), `PrototypeFormat.kt` (new), `Auto.kt`, `PrototypeReport.kt`,
  `DashboardScreen.kt`, `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt` (new),
  `app/build.gradle.kts` (version 1.16.0, versionCode 25, `org.json` test dependency), `README.md`,
  `docs/ARCHITECTURE.md`, `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`,
  `docs/PROJECT_STATUS.md`.
* Compatibility: no file name, JSON key, output text, check or native change; saved results,
  history and manual check from v1.15.1 load and render as before.
* Verified (build 466): `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL
  in 2m 51s; 0 `w:` lines; tests `PrototypeTextTest` 24 + `ConfigSplitIndexTest` 9, 0 failed;
  APK 11,697,432 bytes, SHA-256
  `e05fc52b1b6e0286ecea97eb0455c81022c69f4cc3efd9d63febd0364d66d44a`, versionCode 25, versionName
  1.16.0, native code `arm64-v8a` + `x86_64`, same key. Emulator API 37 x86_64, build 466
  installed over the build 465 data: Dashboard restored the saved READY result (`start: continued
  from proto_1225_110754 (512 tokens trained before this run)`), checks 7/7, 6 history runs
  (report: 10 runs); report dialog `app: 1.16.0 (versionCode 25)`; a continued Quick run (261 s)
  ended `READY` with checkpoint `proto_1225_144823`, 2.29 tok/s, 7/7 checks and history `#1
  12-25 14:52 … proto_1225_144823`; no app FATAL EXCEPTION. Release record: GitHub release
  `v1.16.0` (id 497805293, tag and `main` at `487d98d`, asset 11,697,432 bytes, digest
  `sha256:e05fc52b…`); the in-app updater then reported `Up to date: v1.16.0 (latest release:
  v1.16.0).` (`Last check: 2026-12-25 14:56:42`). Not exercised: a fresh-weights run on the
  emulator with the new layers, the report of an `error` or `interrupted` result, the report
  dialog button labels, physical phone. See `docs/TESTING.md` §v1.16.0.

## v1.15.1 — 2026-12-25

**Warning-free rebuild of the PrototypeReport split and corrected v1.15.0 documentation**

* What changed: removed the always-true `d.uri != null` test in `AutoPrototype.findTokenStream`
  (`DocumentFile.getUri()` is non-null); this removes the only compiler warning of the v1.15.0
  build (`Auto.kt` `Condition is always 'true'`, reported twice: debug and release) with the same
  behavior. In `PrototypeReport`: the object KDoc now names the real inputs (saved files, the live
  run state from `AutoPrototype`, `Engine.refreshStatus()` during a run, runtime spec and package
  data); `HISTORY_MAX` and `HISTORY_SHOWN` are private; `saveHistory`, `appendHistory`, `f3` and
  `fmtEta` have KDoc lines that name their cross-object use.
* Why: the v1.15.0 review found that the v1.15.0 documentation claimed 0 compiler warnings while
  the build log had one, and that the new README measured row sat outside its table. This release
  makes the zero-warning claim true, moves the row into the table, corrects the v1.15.0 docs
  (warning, complete "not exercised" lists) and fixes the line wraps and the `PrototypeReport`
  KDoc/visibility notes.
* Files: `Auto.kt` (one condition), `PrototypeReport.kt` (KDoc, two constants private),
  `app/build.gradle.kts` (version 1.15.1, versionCode 24), `README.md`, `docs/CHANGELOG.md`,
  `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`, `docs/ARCHITECTURE.md`
  (wraps, private constants). No behavior, output text, JSON key, file name or native change.
* Compatibility: same files, formats and text as v1.15.0 (saved results and history render as
  before).
* Verified (build 465): `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL
  in 3m 30s; build log: 0 `w:` lines; APK 11,695,652 bytes, SHA-256
  `44ef772ff4f91f3ddaa40ca7192e4472225741fe366154ac6b29fe9b87e64dc3`, versionCode 24, versionName
  1.15.1, native code `arm64-v8a` + `x86_64`, same key; `ConfigSplitIndexTest` 9 tests, 0 failed.
  Emulator API 37 x86_64, build 465 installed over the build 464 data: Settings `Installed:
  v1.15.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.15.1 (latest release:
  v1.15.0). / Last check: 2026-12-25 14:27:11`; Dashboard `AUTOMATIC CHECKS  7 / 7 passed` with
  `✓ unseen: NLL 12.344 …`, `✓ mask: 3 / 3 prompts …`, `✓ samples: 3 / 3 prompts …`, `RUN HISTORY
  — newest first (6 runs)` with `#1 12-25 14:04 … eval 12.344 … proto_1225_140008`; report dialog
  `app: 1.15.1 (versionCode 24) · package com.iqmax.ima`, `status: READY`, the unseen line,
  `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `LAST MANUAL CHECK (not part of
  the automatic result)`, `RUN HISTORY (newest first, 10 runs)`; no app FATAL EXCEPTION. Not
  exercised: no new Quick run on build 465 (the pipeline code is unchanged apart from the removed
  dead condition on the SAF token-stream choice; SAF is not available on this emulator data); the
  report dialog button labels; the v1.15.0 "not exercised" list remains as recorded for build 464.

## v1.15.0 — 2026-12-25

**The prototype's result text, report and history move out of the pipeline object**

* What changed: the result-side code of `AutoPrototype` moved into a new object `PrototypeReport`
  (`PrototypeReport.kt`, 460 lines): the Dashboard card state with its cache, the plain-text
  report, `specSummary`, the detail formatters (`readyDetail`, `otherDetail`, `stoppedDetail`,
  `startLine`, `previousLine`, `sampleRows`, `sampleMeta`, `sampleSummary`, `checkRows`,
  `unseenSummary`, `budgetName`, `budgetLabel`), the number formatters (`f3`, `pct`, `fmtEta`,
  `floats`), the run history (`historyFile`, `readHistoryFile`, `historyEntry`, `loadHistory`,
  `saveHistory`, `appendHistory`, `historyLines`) and the manual-check file (`manualCheckFile`,
  `loadManualCheck`). `SampleRow`, `CheckRow`, `CardState`, `UNIFORM_NLL`, `HISTORY_MAX` and
  `HISTORY_SHOWN` moved with them. `AutoPrototype` (`Auto.kt`, 1,116 → 674 lines) keeps the one-tap
  pipeline, the automatic checks, sampling, `evaluateUnseen`, masked generation, the checkpoint
  choice labels, `manualCheck` and the shared run state (`load`, `persist`, `stateFile`). The
  Dashboard now calls `PrototypeReport.cardState`, `PrototypeReport.report`,
  `PrototypeReport.specSummary` and `PrototypeReport.loadManualCheck`.
* Why: the v1.14.0 review named the next structural step: `Auto.kt` was 1,116 lines in one object
  that mixed the pipeline with all text formatting, history I/O and the report. The split gives
  each object one job without changing behavior, file formats or the entry points other screens use
  (`AutoPrototype.BUDGETS`, `running`, `cancelRequested`, `start`, `manualCheck`,
  `maskedCompletion`, `validCheckpoints`, `checkpointChoiceLabel`).
* Files: `app/src/main/java/com/iqmax/ima/PrototypeReport.kt` (new), `Auto.kt`,
  `DashboardScreen.kt` (four call sites), `app/build.gradle.kts` (version 1.15.0, versionCode 23).
  No engine, tokenizer, native library, resource, manifest, data format or dependency change.
* Compatibility: `prototype.json`, `prototype_history.json`, `manual_check.json`, checkpoints and
  token streams are unchanged; saved results and history entries render with the same text.
* Verified (final build 464; build 463 failed to compile before the visibility fix): build 464
  (`gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 41s, APK
  11,695,668 bytes, SHA-256 `7be2f38d0f395d1dad536c34554ce4907f393afb39717db05086fe83b11a0884`,
  versionCode 23, versionName 1.15.0, native code `arm64-v8a` + `x86_64`, same key);
  `ConfigSplitIndexTest` 9 tests, 0 failed; the build log had one compiler warning (`Auto.kt`
  `Condition is always 'true'` in `findTokenStream`, twice: debug and release; fixed in v1.15.1).
  Emulator API 37 x86_64, build 464
  installed over the v1.14.0 data (9 saved runs, 7 checkpoints, saved choices):
  * the Dashboard restored `Quick`, `Start: continue from a checkpoint`, `proto_1225_110754 · 512
    tokens` and the saved READY result `proto_1225_133019` with `unseen: NLL 12.344 (17.81
    bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`,
    `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: …` and `RUN HISTORY — newest first (6 runs)`
    (`#1 … eval 12.344`);
  * report dialog: `IMA Trainer — automatic prototype report`, `app: 1.15.0 (versionCode 23) ·
    package com.iqmax.ima`, `status: READY`, the unseen line, `AUTOMATIC CHECKS (7 / 7 passed)`
    with `  ✓ unseen: …`, `RUN HISTORY (newest first, 9 runs)`; closed with BACK;
  * Settings: `Installed: v1.15.0 · source: github.com/kengineerog/phonetrainerapp / Up to date:
    v1.15.0 (latest release: v1.14.0). / Last check: 2026-12-25 13:59:37`;
  * Quick run, Continue from `proto_1225_110754` (246 s): checkpoint `proto_1225_140008`, 32
    chunks · 512 tokens · 2.39 tok/s · 6776 ms/chunk, `unseen: NLL 12.344 …`, `vs previous Quick
    run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL
    +0.000 · speed +0.09 tok/s`, `AUTOMATIC CHECKS  7 / 7 passed` (data, vocabulary, training,
    checkpoint, unseen, mask, samples), history `#1 12-25 14:04 … eval 12.344 … proto_1225_140008`;
  * manual check after a relaunch (`Check now`, prompt left empty): the report printed `LAST
    MANUAL CHECK (not part of the automatic result)` with `prompt: "The " · session: loaded
    checkpoint proto_1225_140008` and `text: "MIRANavofast" · 3 tokens · readable 12 · all ids
    inside true · stopped by boundary true`.
  * Not exercised on build 464: branches of the moved `PrototypeReport` code (non-ready saved
    results in `otherDetail`/`report` for `stopped`, `error`, `interrupted` and `none`; the v1.1.0
    compatibility ranking in `sampleRows`; the first-use `saveHistory` seeding in `start()`;
    `historyLines` for entries without `eval`/start data), the report dialog button labels (not
    captured in the dump; the dialog was closed with BACK), the pipeline branches that did not
    change (download, vocabulary build, tokenization, SAF paths), the inline manual-check box text
    and a physical phone. No app FATAL EXCEPTION in the log.

## v1.14.0 — 2026-12-25

**The automatic prototype now scores the trained model on unseen tokens**

* What changed: after training and sampling, the automatic prototype runs the engine's held-out
  evaluator on the next 8 chunks × 16 tokens of the same token stream, starting at the token
  index the training consumed (`trainedTokens`). `Engine.evaluateFile` (internal stream) and
  `Engine.evaluateUri` (SAF stream) call `Native.evaluateFile` through `withModelIfIdle`: the
  descriptor is seeked to `startToken × 4` bytes and the native evaluator runs the forward pass
  only (no weight, optimizer or checkpoint change). The result stores `evalNll`, `evalTokens`,
  `evalChunks`, `evalStartToken`, `evalMs` and `evalUniformNll` (ln 256,000 = 12.453, the
  uniform-guess cross-entropy over the 256,000 output ids), or `evalError` when the stream has no
  tokens after the trained part or the evaluator fails.
  The Dashboard detail gains a line `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the
  trained part · uniform reference 12.453 (ln 256,000)` (or `unseen: not measured: <reason>`); the
  automatic checks gain a seventh check `unseen` (shown only when the evaluation produced tokens);
  the report prints both through the shared card text and check rows; the run history entry
  stores `evalNll` and prints `eval 12.344` (`eval –` for runs saved before v1.14.0); the
  "vs previous run" line adds `unseen NLL +0.391` when both runs have a value; the Dashboard
  description names the new step.
* Why: priority 2 in `docs/PROJECT_STATUS.md` — a real prototype signal within the small budgets
  without hiding the real loss values. Until now the card reported only training loss on the
  512–8,192 tokens the run trained on; the held-out NLL shows how the trained model scores on
  tokens it never trained on, next to the honest uniform-guess reference ln 256,000.
* Files: `app/src/main/java/com/iqmax/ima/Engine.kt` (`evaluateFile`, `evaluateUri`,
  `evaluateSource`), `Auto.kt` (`EVAL_CHUNKS`, `UNIFORM_NLL`, `evaluateUnseen`, result fields,
  `unseen` check, `unseen:` detail line, `evalNll` in `historyEntry`/`historyLines`,
  `prevSummary`/`previousLine`), `DashboardScreen.kt` (description text), `app/build.gradle.kts`
  (version 1.14.0, versionCode 22). No native library, resource, manifest, data format or
  dependency change; the prebuilt `libima_engine.so` already contained `evaluateFile`.
* Compatibility: results saved before v1.14.0 have no `eval*` fields and render as before (no
  unseen line, no `unseen` check, `eval –` in the history, unseen NLL left out of the
  comparison); checkpoints and token streams are unchanged.
* Verified (final build 462; builds 459–461 came before the review pass): build 462 (`gradle
  --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 59s, APK 11,694,752
  bytes, SHA-256 `ce6a6b5479022982f3322d06e8c9b452b31fa07828db5dc45bf1cb7e4d22c414`);
  `ConfigSplitIndexTest` 9 tests, 0 failed. Emulator API 37 x86_64, five Quick runs on builds
  installed over the previous data:
  * build 459, continue (`proto_1225_123854`, 2.34 tok/s): `unseen: NLL 12.344 (17.81
    bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`,
    `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: …`, history 5 runs with `eval 12.344` and
    `eval –` for older runs; report `app: 1.14.0 (versionCode 22)` with `AUTOMATIC CHECKS (7 / 7
    passed)`, `✓ unseen: …` and history `eval`;
  * build 459, fresh (`proto_1225_124759`, 2.28 tok/s): `start: fresh weights`, `unseen: NLL
    11.953 (17.24 bits/token) on 128 tokens …`, checks 7 / 7 passed, history 6 runs; the
    vs-previous line did not include unseen NLL (fixed in build 460);
  * build 460, continue (`proto_1225_125838`, 2.36 tok/s): `vs previous Quick run (32 chunks):
    next-token loss +0.029 · loss EMA +0.191 · top-1 accuracy +0.6% · unseen NLL +0.391 · speed
    +0.07 tok/s`, checks 7 / 7 passed;
  * build 461 (results saved before v1.14.0 show no unseen line): Settings `Installed: v1.14.0 ·
    source: github.com/kengineerog/phonetrainerapp / Up to date: v1.14.0 (latest release: v1.13.0).
    / Last check: 2026-12-25 13:09:32`, continue (`proto_1225_131010`, 2.29 tok/s): `unseen: NLL
    12.344 …`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 ·
    top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.07 tok/s`, checks 7 / 7 passed;
  * build 462 (final): installed over the build 461 data; Dashboard restored the saved Continue
    choice and the READY result; Settings `Installed: v1.14.0 … (latest release: v1.13.0). / Last
    check: 2026-12-25 13:29:38`; continue (`proto_1225_133019`, 512 tokens, 2.30 tok/s): `unseen:
    NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453
    (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 ·
    top-1 accuracy +0.0% · unseen NLL +0.000 · speed +0.01 tok/s`, `AUTOMATIC CHECKS  7 / 7
    passed` (data, vocabulary, training, checkpoint, unseen, mask, samples), `RUN HISTORY — newest
    first (6 runs)` (`#1 … eval 12.344` `proto_1225_133019`, `#2 … eval 12.344` `proto_1225_131010`,
    `#3 … eval 12.344` `proto_1225_125838`, older `eval 11.953` / `eval –`).
  Emulator state after the checks: 9 runs in the history file (the card shows the newest 6; the
  report prints all), checkpoints `proto_1225_133019`, `proto_1225_131010`, `proto_1225_125838`,
  `proto_1225_124759`, `proto_1225_123854`, `proto_1225_114052`, `proto_1225_110754`; start mode
  Continue, chosen checkpoint `proto_1225_110754`. No app `FATAL EXCEPTION`. Not exercised:
  evaluation of an SAF/microSD stream, a stream that ends at the trained part (`evalError`), an
  evaluator failure, and the pre-v1.14 saved-result display on a real old result file (the branch
  was checked by code review; the emulator history showed `eval –` for the older runs).

**Review pass (build 462, final APK)**
- The audit of build 461 (scores: spec 8, design 8, correctness 8, quality 8) confirmed the
  evaluator contract (lock around `evaluateChunk`, `TokenReader` closes the fd, `trainedTokens`
  equals the stream offset consumed, the skip branch is unreachable), the live card, the report
  and the six checkpoints, and named these gaps: the unseen wording was built twice (`buildChecks`
  and `readyDetail`); the `unseen` check condition could never fail once the field exists;
  `Auto.kt` (1,116 lines) is still one object (splitting result formatting from the pipeline is
  the next structural pass); and doc slips ("three Quick runs", `Auto.kt` "1,049 lines" in
  current-state docs, `docs/FEATURES.md` citing build 459 only).
- Fixes in build 462: one `unseenSummary(r)` helper is used by the `unseen` check and by the
  detail line, so the wording exists once; the check now requires a finite positive NLL; the doc
  slips are corrected (five Quick runs, `Auto.kt` 1,116 lines, builds 459–462 in FEATURES). Build
  462: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 59s, APK
  11,694,752 bytes, SHA-256
  `ce6a6b5479022982f3322d06e8c9b452b31fa07828db5dc45bf1cb7e4d22c414`; re-checked on the emulator
  (card detail, checks 7 / 7 passed, history, Settings, Quick run).
- Kept as is: `evalChunks`, `evalStartToken` and `evalUniformNll` stay in the saved result as
  provenance of the measurement; the try/catch in `evaluateUnseen` stays as a guard for an
  inconsistent source.

## v1.13.0 — 2026-12-25

**The large Kotlin files are split into one file per object or screen**

* What changed: `Core.kt` (1,292 lines, six objects) is split into `Engine.kt`, `Storage.kt`
  (Storage and `ProfileStore`), `Datasets.kt`, `Tokenizer.kt`, `Experiments.kt` (`TokenSrc`,
  `Arm`, `ExperimentDef`, `Experiments`) and `CheckpointStore.kt`. `ScreensA.kt` (1,517 lines,
  four screens) and `ScreensB.kt` (839 lines, four screens) are split into `DashboardScreen.kt`,
  `DatasetsScreen.kt`, `VocabularyScreen.kt`, `TrainingScreen.kt`, `HardwareScreen.kt`,
  `ExperimentsScreen.kt`, `CheckpointsScreen.kt` (with `CheckpointJobs`) and `SettingsScreen.kt`.
  The spinner helpers (`Spinner.onSelect`, `Spinner.select`, `restoreIndex`) moved from
  `ScreensA.kt` to `Ui.kt`. No code logic changed: the same declarations, moved to files that
  fit their names. `Auto.kt` (1,049 lines) stays one file because it is a single object.
* Why: priority 4 in `docs/PROJECT_STATUS.md` and the recurring audit design gap (files that
  held several screens or several objects).
* Files: deleted `app/src/main/java/com/iqmax/ima/Core.kt`, `ScreensA.kt`, `ScreensB.kt`; new
  `Engine.kt`, `Storage.kt`, `Datasets.kt`, `Tokenizer.kt`, `Experiments.kt`,
  `CheckpointStore.kt`, `DashboardScreen.kt`, `DatasetsScreen.kt`, `VocabularyScreen.kt`,
  `TrainingScreen.kt`, `HardwareScreen.kt`, `ExperimentsScreen.kt`, `CheckpointsScreen.kt`,
  `SettingsScreen.kt`; changed `Ui.kt`; `app/build.gradle.kts` (version 1.13.0, versionCode 21).
* Compatibility: no behaviour, data format, native or dependency change; the APK has the same
  native libraries and signing key.
* Verified: build 458 (`gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL
  in 3m 22s, APK 11,690,724 bytes, SHA-256
  `eb39af5dc160527540be5d9076b2e7f9a55669a26060b2abba86204819ecc8e0`); `ConfigSplitIndexTest`
  9 tests, 0 failed; installed over the v1.12.0 data on the emulator and all eight tabs checked
  (Dashboard restored choices and continued result, Datasets inspect of `Trelis/tiny-shakespeare`,
  Vocabulary, Training, Hardware CPU topology, Experiments description and token list,
  Checkpoints list with two valid checkpoints, Settings with the in-app update check `Installed:
  v1.13.0 … (latest release: v1.12.0)`); no app `FATAL EXCEPTION`.

**Review pass (build 458, final APK)**
- The audit of build 457 confirmed the move is text-identical (all 3,630 old logic lines present;
  2 comment lines added), the build and all eight tabs, and found: the import lists were copied
  wholesale, so 203 of 371 import lines were unused; the old section banners (`// 1. Dashboard` …)
  stayed at the top of files that now hold one screen; the second half of priority 4
  (`docs/ARCHITECTURE.md` trim) was not done; the round was not finished yet.
- Fixes in build 458: unused imports removed in the 14 new files (`Ui.kt` kept all 19; imports
  371 → 168, source 6,355 → 6,120 lines); the section banners removed from the one-screen files;
  `docs/ARCHITECTURE.md` trim stays open in `docs/PROJECT_STATUS.md`. Build 458: `gradle
  --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 22s, APK 11,690,724
  bytes, SHA-256 `eb39af5dc160527540be5d9076b2e7f9a55669a26060b2abba86204819ecc8e0`; re-checked
  on the emulator (all eight tabs).

## v1.12.0 — 2026-12-25

**Automatic prototype: the budget, start mode and Continue checkpoint are saved**

* What changed: the Dashboard's budget spinner, start-mode spinner and Continue checkpoint choice
  are saved in the app settings (`ima_settings`: `proto_budget`, `proto_start_mode`,
  `proto_continue_ckpt`) and restored when the Dashboard is built again (tab switch, activity
  recreation, new app process). A saved checkpoint that is not in the valid checkpoint list is
  cleared and the selector falls back to `Latest valid`.
* Why: the choices lived in memory only. A tab switch reset the chosen Continue checkpoint, and a
  new app process reset the budget, start mode and checkpoint to the defaults.
* Files: `PrototypePrefs.kt` (new: `PrototypePrefs.budget`/`setBudget`,
  `continueFromCheckpoint`/`setContinueFromCheckpoint`, `continueCheckpoint`/
  `setContinueCheckpoint` for the keys `proto_budget`, `proto_start_mode`, `proto_continue_ckpt`),
  `ScreensA.kt` (DashboardScreen: restore in `build()`, save in the spinner listeners only when
  a value changes, `loadingChoices` guard in `showCkptChoices` so adapter selection callbacks are
  not taken for a user choice), `app/build.gradle.kts` (version 1.12.0, versionCode 20).
* Compatibility: no data format change; the three keys live in the existing settings
  preferences. An upgrade starts with the old defaults when the keys are missing (Quick, fresh
  weights, `Latest valid`); a fresh install on the emulator was not run (same missing-keys path
  as the upgrade, which was verified).
* Verified on the Android emulator API 37 (build 455, see `docs/TESTING.md`): the saved choices
  survived a tab switch, an activity recreation (font scale change) and a force-stop + relaunch;
  deleting the chosen checkpoint in the Checkpoints tab made the Dashboard fall back to
  `Latest valid` and that state survived a relaunch; a fresh Quick run on build 454 passed 6/6
  automatic checks and saved checkpoint `proto_1225_110754`; on build 455 the restored `Quick`,
  `Continue` and chosen `proto_1225_110754` drove an actual continued run (`start: continued from
  proto_1225_110754 (512 tokens trained before this run)`, checkpoint `proto_1225_114052`, 6/6
  checks, run history 4 runs) and the new checkpoint in the list did not replace the chosen one.

**Review pass (build 455, final APK)**
- The audit of build 454 found: the preference helpers lived in `AutoPrototype` (the pipeline
  object) instead of a clear owner; the budget and start-mode listeners saved the restored value
  again on initial callbacks; the guard comment covered only one of its two conditions; Start in
  Continue mode with the restored choice was not exercised; `PROJECT_STATUS.md` did not list
  v1.12.0 in the "no native source change" sentence.
- Fixes in build 455: the three keys moved to the new `PrototypePrefs` object (`PrototypePrefs.kt`,
  `Auto.kt` has no net change); the budget and start-mode listeners write only when the value
  differs from the saved one; the listener comment names both conditions; the docs list v1.12.0
  in the native-source sentence. Build 455: `gradle --no-daemon testDebugUnitTest assembleRelease`
  → BUILD SUCCESSFUL in 3m 46s, APK 11,691,108 bytes, SHA-256
  `fae6155fba8e23b9b8256fdfb8530257a0df5be92077fc5a7433eacca231a931`; re-verified on the
  emulator (restored choices, continued run, checkpoint list rebuild).
- Not verified: a fresh install (no saved keys) on the emulator; a saved Continue mode with no
  valid checkpoint at all; checkpoint lists with many entries.

## v1.11.0 — 2026-12-25

**Changed**
- **The dataset manifest now records the config and split of each downloaded file.** The Datasets
  screen reads the dataset's config and split names from the Hugging Face datasets-server splits
  list and the dataset card (`configs`, `dataset_info`), shows them on the dataset card, tags each
  file row with the config/split it belongs to, and stores `config` and `split` in the manifest
  entry of a download.
  * `Core.kt`: `Datasets.fetchMeta` adds `configs`, `splits` and `configFiles` (the card's
    `configs[].data_files` path globs with their split). The names come from
    `datasets-server.huggingface.co/splits?dataset=<id>` (4 s connect / 8 s read timeouts through
    the shared `get`; inspection still works when it fails) and the card; the served names come
    first. `Datasets.configSplitIndex(meta)` builds a `ConfigSplitIndex`; `Datasets.download` takes
    `config` and `split` and writes them into the manifest entry (internal storage and SAF path,
    through the shared `manifestEntry` / `recordEntry` helpers). Old entries without the keys
    stay readable and show as `config/split unknown`.
  * `ConfigSplit.kt` (new): `ConfigSplitIndex` resolves a repository file path to
    `(config, split)`: the most specific card glob wins; else, for a data-file name (known data
    extension, optional compression suffix: `.parquet`, `.jsonl`, `.json`, `.jsonlines`,
    `.ndjson`, `.csv`, `.tsv`, `.txt`, `.arrow`, `.xml`), the split is the longest served split
    name that the file name starts with (`train-…`, `test.csv`) or a folder named like a served
    split, and the config is a folder named like a served config or the only config of the
    dataset. Scripts, markdown and files without an extension never give a split. A part that the
    rules do not identify stays empty. `label` / `tag` hold the shared display text
    (`default/test`, `default/?`, `config/split unknown`).
  * `app/src/test/java/com/iqmax/ima/ConfigSplitIndexTest.kt` (new): 9 host JVM tests for the
    resolver (broad vs specific glob, folder config, single-config fallback, unknown parts,
    non-data files such as `train.py`, labels and tags, wildcards); `app/build.gradle.kts` adds
    `testImplementation("junit:junit:4.13.2")`.
  * `ScreensA.kt`: the dataset card shows `Configs (N): …` and `Splits (N): …` (first 4 names,
    then the count), or `not reported by Hugging Face metadata`; file rows add `· config/split`
    when known (`?` for the unknown half); the dataset card now stays above the file list (before,
    the file list replaced it); the Transfer status manifest lists `[config/split]` per entry.
  * `Auto.kt`: the Automatic prototype's default download passes the resolved config/split too.
- `app/build.gradle.kts`: version 1.11.0, versionCode 19.

**Why**
- The manifest recorded where a file came from (id, revision, path, SHA-256) but not which dataset
  config or split it belongs to. A dataset can have many configs with the same file pattern:
  `wikimedia/wikipedia` has 323 language configs and `HuggingFaceFW/fineweb` 114 configs, so two
  files can share a name pattern in different configs. The config and split make each manifest
  entry unambiguous.

**Limits**
- Config and split come from public Hugging Face metadata: the datasets-server splits list and
  the dataset card. For a dataset the viewer does not serve and whose card declares no configs
  (`allenai/dolma` returns HTTP 501 from datasets-server), both are recorded as unknown.
- A part the metadata does not identify is recorded as an empty string and shown as `?` (or
  `config/split unknown` when both parts are empty).
- Resolution is path based (card globs, data-file name prefix, folder names); a dataset with
  unusual file names can get an unknown split or config. Non-data files (scripts, markdown,
  configuration, files without an extension) record unknown config/split unless a card glob
  matches them.
- Globs support `*` (one path segment), `**` (any characters) and `?` (one character); character
  classes and braces are treated literally, so a card pattern that uses them matches nothing.
- The download path through SAF/microSD was not exercised with config/split on the emulator (the
  entry builder is shared with the internal path); the Automatic prototype's fresh-state download
  and file names from other datasets than the verified ones were not exercised on the emulator.

**Review pass (build 453, final APK)**
- The audit of build 452 found: the file-name prefix rule could mark non-data files such as
  `train.py` or `test_utils.py` as `default/train` / `default/test`; the "never guessed" wording
  overstated the rules; the datasets-server call (6 s + 12 s timeouts) duplicated `get` and could
  delay inspect and the Automatic prototype; card globs using character classes or braces are
  not supported and this was not listed as a limit; the new resolver sat in `Core.kt` with no
  committed test; the manifest entry code was duplicated between the two storage paths.
- Fixes in build 453: path-based rules apply only to data-file names (known data extension,
  optional `.gz`/`.zst`/`.zip`/`.tar`/`.xz`/`.bz2` suffix), so scripts, markdown, configuration
  and extensionless files record unknown config/split unless a card glob matches them; the
  resolver moved to `ConfigSplit.kt` with `label`/`tag` helpers and 9 host JVM tests
  (`gradle testDebugUnitTest`, 9 passed); the datasets-server call uses the shared `get` with
  4 s connect / 8 s read timeouts; `download`/`downloadToFile` share `manifestEntry` and
  `recordEntry`; the docs state the rules accurately and list the glob limit. Build 453:
  `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 27s, APK
  11,688,820 bytes, SHA-256
  `81a5c5095591a0521c0cbe30a2d61368938b9a20f86042cdb7f64dc42b6e3453`; re-verified on the
  emulator (tiny-shakespeare rows and download, wikipedia, dolma).

## v1.10.0 — 2026-12-25

**Changed**
- **The parallel Rust file encoder now tokenizes internal raw files in the app.** `nativeEncodeFile`
  existed in the Rust/JNI library since v1.1.0 but no screen called it, so tokenization in the app
  ran on one core. The encoder now writes the same stream layout as the Kotlin streaming encoder
  (the engine still gets its ACL boundary markers) and the Training screen and the Automatic
  prototype call it for internal raw files.
  * `tokenizer/src/lib.rs`: new `encode_file_streaming_fmt` writes `<bos>` (1), optional `<|code|>`
    (7), an `<eos>` (2) after every 512 text tokens, `<|/code|>` (8) for the code domain and a
    final `<eos>`; the returned token total counts text tokens only, markers are extra ids. A
    failed encode deletes its incomplete `.tmp` file. `encode_file_streaming` (host CLI) keeps the
    ids-only output. JNI `nativeEncodeFile` takes `codeDomain` and `eosEvery` and an
    `EncodeProgress.onProgress(read, written)` callback (same thread, after each encoded piece);
    its JSON adds `threads`, `markers`, `eosEvery`.
  * `Native.kt`: `EncodeProgress` interface; new `nativeEncodeFile` signature.
  * `Core.kt`: `Tokenizer.encodeFileParallel` checks the vocabulary file, uses
    `min(4, availableProcessors)` threads (Rust clamps 1..8), deletes the `.tmp` file on failure
    and returns `{ok, bytes, tokens, ms, threads, file}`.
  * `ScreensA.kt`: `tokenizeRaw` uses the parallel encoder for an internal raw file when the
    storage target is internal; the completion toast and the Run control line show
    `parallel, N threads, X ms`; the new stream becomes the selected token stream
    (`refreshTokens(outName)`); the last tokenization result stays on the "State:" line while the
    engine is idle. SAF (microSD) raw inputs and microSD token outputs still use the Kotlin
    streaming encoder.
  * `Auto.kt`: `tokenize` uses the parallel encoder for an internal raw file (progress text adds
    `(parallel)`).
- `app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_tokenizer.so`: rebuilt from `tokenizer/src`
  (stripped: arm64-v8a 548,896 bytes, x86_64 605,584 bytes). `libima_engine.so` is unchanged.
- `app/build.gradle.kts`: version 1.10.0, versionCode 18.

**Why**
- The token stream menu already tokenizes a 1.1 MB or larger raw file; on a multi-core phone the
  single-thread Kotlin loop leaves cores idle. The Rust encoder splits the file into 1 MiB pieces
  cut at whitespace and encodes them in parallel. The stream layout must match the Kotlin encoder
  exactly: the engine derives ACL scope and boundary hints from the periodic `<eos>` markers.

**Limits**
- The parallel encoder reads and writes filesystem paths, so a raw file on the microSD card (SAF)
  or a microSD token output still uses the single-thread Kotlin streaming encoder.
- Tokenization has no cancel button (unchanged); progress arrives once per encoded 1 MiB piece
  (after each batch of up to the thread count; a 1.1 MB file has one batch of two pieces).
- On the emulator v1.10.0 exercised Training "Tokenize raw file…" for an internal raw file; the
  Automatic prototype's parallel branch (fresh state with no token stream) and SAF/microSD
  tokenization were not exercised.

**Review pass (build 44, final APK)**
- Progress is reported once per encoded 1 MiB piece (after each batch of up to the thread count)
  instead of once per batch, so a multi-piece file shows several updates.
- The host layout test now encodes a > 9 MiB input (nine 1 MiB pieces) with 1, 2 and 4 threads,
  which exercises multi-piece cuts, the parallel batches, the `<eos>` carry across pieces, output
  order and the per-piece progress calls; the failure test checks that a stale `.tmp` file is
  removed. The tokenizer library was rebuilt (sizes above) and the release rebuilt: build 44 is
  11,677,064 bytes, SHA-256
  `4cc133883640f6223ede5b6e9296ee4a981cb7bbc3b5bc734b7f4f3d22c3aa9c`.
- No tokenizer vocabulary, checkpoint or stream format change: existing vocabularies and `.tokens`
  streams stay valid.

## v1.9.0 — 2026-12-25

**Fixed**
- **Checkpoint import and export progress, result and busy state survive activity recreation.**
  In v1.8.0 the worker of a running import or export belonged to the old `CheckpointsScreen`: if
  Android recreated the activity while a job was running (for example a font-size or dark-mode
  change), the new screen started idle, showed no status for the running job and let the user
  start a second import or export.
  * `ScreensB.kt`: new `object CheckpointJobs` holds the process-wide job state (`importing`,
    `importProgress`, `importResult`, `exporting`, `exportProgress`, `exportResult`) and the `Ui`
    callback of the Checkpoints screen that currently shows it (`jobStatus(reload)` /
    `jobToast(msg)` on the main thread). `postStatus()` refreshes the live progress;
    `postDone(msg)` refreshes the status, rebuilds the card list when a checkpoint changed, and
    shows the toast.
  * `CheckpointsScreen` reads and writes those fields in `importCheckpoint`, `onPick`,
    `runImport`, `exportCheckpoint`, `runExport` and `failExport`; `build()` registers the
    screen's `jobsUi` in `CheckpointJobs.ui`, so a recreated screen shows the running job's
    progress and result, and `importCheckpoint` / `exportCheckpoint` refuse a second job with
    "A checkpoint import is already running" / "A checkpoint export is already running" while the
    matching flag is set. The workers use
    `act.applicationContext.contentResolver` (no dependence on the old activity instance) and
    clear the flag before posting the finished state.
  * `MainActivity.kt`: `Screen.onDestroy()` (new open method) is called for every screen in
    `MainActivity.onDestroy()`; `CheckpointsScreen.onDestroy()` clears `CheckpointJobs.ui` if it
    still points at that screen, so a destroyed screen is never updated; the recreated screen
    registers its own callback in `build()`.
- `app/build.gradle.kts`: version 1.9.0, versionCode 17.

**Why**
- A recreated screen that starts idle can start a second import or export while the first
  worker is still writing, and it hides the progress of a job the user just started. The job
  state is process-wide by nature (the worker runs in a thread of the app process), so it
  belongs in a process-wide object, not in a screen instance.

**Limits**
- The job state lives in process memory only: if the whole app process is killed while a worker
  runs, the worker dies with it (no resume) and an unfinished export document is not deleted.
  The `verify:` line is still kept per screen and disappears after a tab switch or recreation,
  while import/export results stay.
- Verified on the emulator (build 40, first verified build): import and export with an in-process
  activity relaunch (night-mode change and font-scale change) showed the job's result on the
  restored Checkpoints tab and refused a second job while the run was active (no picker opened);
  after an import job the same Import tap opened the picker again; export archives passed
  `unzip -t`, `Verify` loaded the imported checkpoint (512 steps / 512 tokens), and an
  in-process duplicate import was refused. Not exercised: recreation during the export-failure
  path, a tab switch with a job running, process death during a worker.

**Review pass (after build 40)**: the import and export workers clear their flag in one `finally`
block and post the finished state once; `jobsUi.jobStatus(true)` calls `refresh()` only (one
status update); `pickOpenFile` / `pickTree` / `createDoc` return `false` (and clear the pending
request) when no picker activity can start, and `importCheckpoint` / `exportCheckpoint` reset
their flag then. Two doc claims were corrected to the recorded evidence (the import night-mode
reset happened with the picker on top; "picker opened again after the job" was checked for
Import only). Final APK is build 42 (11,631,296 bytes, SHA-256 `ad46f43a…`); verified on build 42:
export and import with a night-mode relaunch (blocked second job, result on the restored
screen, archive passed `unzip -t`), tab switch keeps the `verify:` line and the job results, an
activity relaunch clears the `verify:` line only, Export tap after a job opens the picker, cancel
keeps the status, duplicate import refused.

**Affected files**: `app/src/main/java/com/iqmax/ima/ScreensB.kt` (`CheckpointJobs`,
`CheckpointsScreen`), `app/src/main/java/com/iqmax/ima/MainActivity.kt` (`Screen.onDestroy`,
activity `onDestroy`), `app/build.gradle.kts`, `docs/*`, `README.md`.

## v1.8.0 — 2026-12-25

**Fixed**
- **Document-picker results and the current tab survive activity recreation.** When Android
  destroys and recreates `MainActivity` while a system picker is open (low memory or a
  configuration change), the result used to arrive at a new activity whose callback lambda fields
  (`pendingOpen`, `pendingTree`, `pendingCreate`) were null, so the picked file was silently
  dropped; the recreated activity also always reopened on the Dashboard tab.
  * `MainActivity.kt`: the three lambda fields are replaced by one `PickRequest(code, tab, action,
    arg)` stored in `pendingPick`. `onSaveInstanceState` writes the current tab (`ima_tab`) and,
    when a picker is open, the request (`ima_pick`: code, tab, action, arg). `onCreate` restores
    both before `selectTab`; a restored tab wins over the notification `open_tab` extra.
    `onActivityResult` checks the request code, selects the request's tab when needed and calls
    `Screen.onPick(action, uri, arg)` on that screen (new open method on the `Screen` base class;
    `uri` is null when the user cancels).
  * Picker helpers take the target screen and an action name instead of a lambda:
    `pickOpenFile(screen, action, mime = "*/*", arg = "")`, `pickTree(screen, action, arg = "")`,
    `createDoc(name, screen, action, arg = "", mime = "application/octet-stream")`. A request is
    recorded only when the screen belongs to the activity. The action names are constants in
    `PickAction` (`STORAGE_FOLDER`, `DOWNLOAD_FOLDER`, `IMPORT_TEXT`, `EXPORT_VOCAB`,
    `IMPORT_TOKENS`, `IMPORT_CHECKPOINT`, `EXPORT_CHECKPOINT`); handlers toast
    `Unknown picker action: <action>` for anything else.
  * `DatasetsScreen.onPick`: `storage_folder` sets the SAF tree, toasts and redraws the manifest
    text; `download_folder` does the same and continues `startDownload()` only when the dataset is
    still inspected and files are selected (after a recreation the screen is fresh, so the folder
    is saved and the user picks the files again).
  * `VocabularyScreen.onPick`: `import_text` copies the picked document to
    `files/imported/imported_<millis>.txt`, refreshes the sources and selects the new source;
    `export_vocab` re-checks the vocabulary file and copies it to the chosen document.
  * `TrainingScreen.onPick`: `import_tokens` copies the picked document to
    `tokenized/imported_<millis>.tokens` and refreshes the token list.
  * `CheckpointsScreen`: `importCheckpoint` / `exportCheckpoint` only validate and open the picker
    now (`import` / `export`, arg = checkpoint name); `onPick` clears the busy flag on cancel or
    calls `runImport(uri)` / `runExport(uri, name)`, which set the busy flag themselves (a
    recreated screen starts idle). `runExport` re-reads the checkpoint directory after the picker
    and reports `export: failed — checkpoint <name> is no longer complete` when the checkpoint is
    gone or incomplete; the failure helper `failExport(uri, msg)` deletes the empty document that
    `ACTION_CREATE_DOCUMENT` created and appends `(partial file removed)` or `(partial file could
    not be removed)`, exactly like the worker's error path (one helper for both).
  * `SettingsScreen.onPick`: `storage_folder` saves the tree, toasts and redraws.
- `app/build.gradle.kts`: version 1.8.0, versionCode 16.

**Why**
- A dropped picker result looks like a broken button: the user repeats the action and gets no
  error. The app already rebuilds screens on tab switches, and Android can recreate the activity
  at any time, so the picker path must not depend on a lambda that lives only in the old activity
  instance. Saving the pending request and the current tab also covers process death while the
  picker is in front and keeps the user on the same tab after a configuration change.

**Review pass (after build 38)**: (1) when `runExport` found the checkpoint gone or incomplete
after the picker returned, it returned without deleting the empty document that
`ACTION_CREATE_DOCUMENT` had created and without the `(partial file removed)` /
`(partial file could not be removed)` suffix; the path now uses one helper `failExport(uri, msg)`
shared with the worker's error path (`deletePartialDocument` asks the provider to delete the
document). (2) Picker action names were string literals duplicated between the call site and
`onPick`; they are constants in `PickAction` now, and each handler toasts `Unknown picker
action: <action>` instead of ignoring an unknown action. (3) `pickOpenFile` / `pickTree` /
`createDoc` compute the screen index once. Verified on build 39 (the final APK): process-death
duplicate import (new process, Checkpoints tab, refusal), process-death Training `Import .tokens
via SAF` (`[internal] imported_1798209710703.tokens (128 B · ~32 tokens)`), process-death
Datasets `Storage folder (SAF)` (`Target: microSD (SDCARD) · free 345.4 MB of 510.0 MB / SAF root:
…%3Aima180b`), in-process export (`export: ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files ·
10504 ms`, archive passed `unzip -t`), in-process cancel, duplicate refusal and Verify
(`512 steps / 512 tokens`). Not triggered on the emulator: the vanished-checkpoint export branch,
the `(partial file removed)` text, the Datasets download-dialog folder picker and its
continuation after a recreation, and an activity recreated while an import/export worker is
running (the new screen starts idle and does not show that job's status).

**Affected files**: `app/src/main/java/com/iqmax/ima/MainActivity.kt` (`PickAction`, `Screen.onPick`,
`PickRequest`, picker helpers, `onSaveInstanceState`), `app/src/main/java/com/iqmax/ima/ScreensA.kt`
(Datasets, Vocabulary, Training), `app/src/main/java/com/iqmax/ima/ScreensB.kt` (Checkpoints:
`onPick`, `runImport`, `runExport`, `failExport`, `deletePartialDocument`; Settings),
`app/build.gradle.kts`, `docs/*`, `README.md`.

**Compatibility**: no native library, checkpoint, vocabulary or saved-result format changes. No
new permissions and no new dependencies. Version 1.8.0, versionCode 16.

## v1.7.0 — 2026-12-25

**Added**
- **Checkpoint import from a zip archive**: the Checkpoints Actions card has an `Import .zip…`
  button (row: `Refresh` / `Save checkpoint` / `Import .zip…`; the save button label was `Save
  checkpoint now` before this release and is shortened so the three buttons stay on one line).
  It opens Android's document
  picker filtered to `application/zip`, streams the chosen archive on a worker thread into a
  hidden temporary folder `.import_<millis>` inside the checkpoints directory, checks it, and renames the
  folder to the checkpoint name.
  * `CheckpointStore.importZip(openIn, onProgress)` (Core.kt): accepts only entries named
    `<name>/<file>` (one top folder, plain names `[A-Za-z0-9][A-Za-z0-9._-]*`, no leading `/`,
    no `..`, no backslash, no nested paths, no duplicates), at most 32 files and 256 MB, and a
    `manifest.sha256` of at most 64 KB. The extracted folder must hold the six files the engine
    loads and pass `verifyManifest`, which follows `Model::loadCheckpoint` in
    `engine/src/checkpoint.cpp`: manifest lines must be exactly `<64 lowercase hex>  <name>` (the
    engine reads `line[0..63]` and `line[66..]`), no duplicate entries, every listed file must
    exist and match its SHA-256, `weights.bin` (32,000,000), `optimizer.bin` (32,000,000),
    `kv.bin` (3,096,576), `engram_index.bin` (125,008, magic `IMAEIDX1`) and `optimizer_meta.bin`
    (768) must be listed with exactly those sizes, and `state.json` must be listed and non-empty.
    An existing checkpoint with the same name is refused (`a checkpoint named <name> already
    exists — delete it first`) as soon as the top folder name is read. The temporary folder
    `.import_<millis>` is deleted on any error. Returns `ok`, `name`, `files`, `bytes`
    (extracted file bytes), `ms`; or `ok=false` and `error`.
  * `CheckpointStore.list` ignores directories whose names start with `.` (temporary folders).
  * `CheckpointsScreen`: `importCheckpoint()` refuses a second import while one runs, sets
    `importProgress` (`reading archive…`, then `reading archive: <bytes>` every ~350 ms) and
    `importResult` (`<name> · <size> · <files> files · <ms> ms` or `failed — <error>`) in
    `@Volatile` fields, shows them in the status line as `import: …`, and calls `refresh()` on
    success so the new card appears. `updateStatus(refreshEngine = false)` is shared with export
    ticks.
  * `MainActivity.pickOpenFile(mime = "*/*", onUri)` accepts a MIME type; the import button
    passes `application/zip`; existing callers keep `*/*`.
- `app/build.gradle.kts`: version 1.7.0, versionCode 15.

**Why**
- v1.6.0 added `Export .zip…` but there was no way back: a checkpoint archive could not be
  restored or moved to another phone. Import completes the round trip (export → delete or another
  device → import → verify → load) with an integrity check before the checkpoint becomes visible.

**Review pass (after build 36)**: import accepted archives that the engine itself refuses to
load. A `partial_ckpt` archive with only `weights.bin` and a one-line manifest imported as
`VALID LAYOUT`, then failed `Verify` with `manifest incomplete`; manifest parsing was looser than
the engine's (any whitespace, any hash case); `manifest.sha256` had no size cap; a duplicate name
was detected only after the full extraction; the fixed temporary folder `.import` was not
unique; and the three-button Actions row wrapped `Save checkpoint now` onto two lines. Fixed in
build 37 (the final APK): `verifyManifest` enforces the engine's contract (exact
`<64 lowercase hex>  <name>` lines, the five binary blobs with their exact sizes,
`engram_index.bin` magic, non-empty `state.json`, no duplicate manifest entries);
`manifest.sha256` is capped at 64 KB while extracting; the existing-name refusal happens as soon
as the top folder is read (7 s instead of ~15 s in the duplicate test); the temporary folder is
`.import_<millis>`; the button label is `Save checkpoint`. Verified on build 37:
`import_partial.zip` → `failed — manifest does not list optimizer.bin`; `import_badfmt.zip` →
`failed — bad manifest line: 9823348b…`; `import_short.zip` → `failed — weights.bin is 31999999
bytes, expected 32000000`; `import_bad.zip` → `failed — manifest mismatch: state.json`;
`import_dup.zip` → `failed — a checkpoint named proto_1225_034336 already exists — delete it
first`; `import_new.zip` → `import: imp_test_1225 · 64.1 MB · 8 files · 15958 ms`, then `Verify`
loaded it (512 steps / 512 tokens), then it was deleted. Left open: export and import share the
same UI worker pattern without a common runner, and `pendingOpen`/`pendingCreate` stay Activity
fields (an activity recreated while a picker is open loses the callback).

**Affected files**: `app/src/main/java/com/iqmax/ima/Core.kt` (`CheckpointStore.importZip`,
`verifyManifest`, `BadArchive`, `NAME_RE`, `list`), `app/src/main/java/com/iqmax/ima/ScreensB.kt`
(`CheckpointsScreen`: Import button, `importCheckpoint`, `updateStatus`),
`app/src/main/java/com/iqmax/ima/MainActivity.kt` (`pickOpenFile` MIME parameter),
`app/build.gradle.kts`, `docs/*`, `README.md`.

**Compatibility**: no native library, checkpoint, vocabulary or saved-result format changes. No
new permissions and no new dependencies. Version 1.7.0, versionCode 15.

## v1.6.0 — 2026-12-25

**Added**
- **Checkpoint export as a zip archive**: every valid card on the Checkpoints screen now has an
  `Export .zip…` button (the card buttons are two rows: `Load` / `Verify`, `Export .zip…` /
  `Delete`). It opens Android's document picker (`ACTION_CREATE_DOCUMENT`, MIME `application/zip`,
  default name `ima_ckpt_<name>.zip`), writes the whole checkpoint directory on a worker thread as
  a zip archive, and shows progress in the status line (`export: writing <file>: <done> / <total>`);
  the finished line reads `export: <file> · <size> · <n> files · <ms> ms` and stays after a tab
  switch. On failure the app asks the document provider to delete the partial document; the
  status line and toast report the error, and the status line adds `(partial file removed)` or
  `(partial file could not be removed)`. A second tap while an export is in progress shows a
  toast and opens nothing; cancelling the picker resets the in-progress flag.
  * `CheckpointStore.exportZip(info, openOut, onProgress)` (Core.kt): refuses an invalid checkpoint
    (`manifest.sha256` and a 32,000,000-byte `weights.bin` are needed), lists every regular file
    in the directory (sorted, including `vocab.lock`), and writes a folder entry `<name>/` plus
    one `STORED` entry `<name>/<file>` per file (size and CRC32 computed before each entry, no
    compression), so extraction verifies every byte. It records the directory listing (name,
    size, timestamp) before writing and checks it again before returning `ok`; a checkpoint
    rewritten meanwhile (for example by an active training run) returns `ok=false` with
    `checkpoint changed during export — is a training run writing it?` instead of a stale or
    corrupt archive. Returns `ok`, `bytes` (archive size, counted through the output stream),
    `files`, `ms`; or `ok=false` and `error`. Blocking: called off the UI thread.
  * `MainActivity.createDoc(name, mime = "application/octet-stream", onUri)` accepts a MIME type;
    the vocabulary export keeps the default.
  * Checkpoints card text names the export; `exportResult` and `exportProgress` are `@Volatile`
    fields drawn by `updateStatus()`, so the 1.5 s ticker does not wipe them; export ticks pass
    `refreshEngine = false` and reuse the cached engine session line.
- **Corrected Settings About text**: the About block no longer names an "external-scale export
  (binary checkpoint + tokenized shards)" that did not exist as an action; it now names
  Checkpoints → Export .zip and says that tokenized streams stay in the selected storage target.
- `app/build.gradle.kts`: version 1.6.0, versionCode 14.

**Why**
- Checkpoints were trapped in app-private storage: there was no way to back one up, move it to
  another device or inspect it off the phone, and the About text promised an export the UI did
  not offer. A zip archive (stored, with the SHA-256 manifest inside) is portable, verifiable
  with any unzip tool, and uses Android's document picker so the user picks the destination
  (internal storage, SD card, cloud provider) without new permissions.

**Review pass (after build 33)**: the Checkpoints screen lists the active training run's directory
with a live export button, and `exportZip` read each file twice (CRC pass, copy pass) without
re-checking the directory, so a checkpoint rewritten between the passes could yield `ok` with a
wrong CRC; the failure path deleted the partial document without checking the result and was
written twice; `exportCheckpoint` trusted `info.valid` from an earlier tick; progress ticks called
`Engine.refreshStatus()` (native) on every update; `sourceBytes` was unused. Fixed in build 34
(the final APK): `exportZip` snapshots the directory listing before writing and fails with
`checkpoint changed during export — is a training run writing it?` when it differs at the end;
one local `fail(msg)` calls `DocumentsContract.deleteDocument` and appends `(partial file
removed)` or `(partial file could not be removed)`; `exportCheckpoint` re-reads the checkpoint
list on tap and refuses a missing or invalid checkpoint before opening the picker; export ticks
pass `refreshEngine = false` to `updateStatus()` (cached session line); `sourceBytes` was removed.
Verified on build 34: export of `proto_1225_034336` (`· 64.1 MB · 8 files · 20034 ms`), archive
67,224,461 bytes passed `unzip -t` and all six manifest hashes.

**Affected files**: `app/src/main/java/com/iqmax/ima/Core.kt` (`CheckpointStore.exportZip`,
`CountingOut`), `app/src/main/java/com/iqmax/ima/ScreensB.kt` (`CheckpointsScreen`: Export button,
`exportCheckpoint`, `updateStatus`; Settings About text), `app/src/main/java/com/iqmax/ima/MainActivity.kt`
(`createDoc` MIME parameter), `app/build.gradle.kts`, `docs/*`, `README.md`.

**Compatibility**: no native library, checkpoint, vocabulary or saved-result format changes. No
new permissions and no new dependencies. Version 1.6.0, versionCode 14.

## v1.5.0 — 2026-12-25

**Added**
- **Report on the Dashboard**: a `Report (view, copy, share)` button at the bottom of the automatic
  prototype card opens a dialog with a selectable plain-text report. `AutoPrototype.report(ctx)`
  composes it from saved and measured values only:
  * header: app version and versionCode (from the package manager), package name, device
    manufacturer/model, Android release and API level, supported ABIs, generation time;
  * `MODEL SPEC (reported by the engine)`: `Native.specJson()` totals, the eight component
    actual/target lines and the vocabulary/hidden/heads line;
  * `RESULT`: status and finish time; for `ready` the same result lines as the card
    (`readyDetail`) plus `AUTOMATIC CHECKS (passed / total)` and `SAMPLES (best first)` with prompt,
    text and meta lines; for `running` the live `step` and `progress`; for `stopped`, `error` and
    `interrupted` the same detail text as the card (`otherDetail`, read from the saved result
    object); with no saved result a sentence that no result exists yet;
  * `LAST MANUAL CHECK (not part of the automatic result)` when a saved manual check exists;
  * `RUN HISTORY (newest first, N run(s))`: every saved run (up to `HISTORY_MAX = 12`) from
    `historyLines(ctx, n, history)`, formatted in one pass from the loaded history array; the card
    keeps showing only the newest 6.
  Dialog buttons: `Copy` puts the report on the clipboard (`ClipData.newPlainText`) and closes the
  dialog; `Share` sends it as `text/plain` through Android's share chooser (`EXTRA_SUBJECT`,
  `EXTRA_TEXT`); `Close` dismisses it.
- Shared helpers: `AutoPrototype.specSummary(spec)` formats the spec component lines and shape
  line for both the Dashboard spec card and the report (was duplicated);
  `AutoPrototype.otherDetail(r)` builds the non-ready detail text for both `cardState` and
  `report`; `historyLines(ctx, max = HISTORY_SHOWN, loaded = null)` accepts a limit and an
  already-loaded array.
- `app/build.gradle.kts`: version 1.5.0, versionCode 13.

**Why**
- Results were visible on the Dashboard card and in `logs/prototype_history.json`, but there was
  no way to take a complete, self-contained record off the card (for a lab notebook, a bug report
  or a comparison) without retyping numbers. A plain-text report with the device, spec, checks,
  samples and history, copied or shared from the app, makes each run reviewable outside the phone,
  and it only prints values that were saved or measured.

**Review pass (before the release)**: the first build (build 30) limited the report's history to
6 runs and pointed at the app-private `prototype_history.json` for the rest; it took non-ready
detail from `cardState(ctx)` instead of the saved result object (a run finishing between the two
reads could mismatch status and detail); and it duplicated the spec formatter. Fixed in build 31
(the final APK): all saved runs are printed, `otherDetail(r)` is shared with `cardState`, `running`
prints the live step and progress, and `specSummary(spec)` is shared with the Dashboard.

**Affected files**: `app/src/main/java/com/iqmax/ima/Auto.kt` (`AutoPrototype.report`,
`otherDetail`, `specSummary`, `historyLines`), `app/src/main/java/com/iqmax/ima/ScreensA.kt`
(`DashboardScreen.showReport`, the Report button, spec card formatting),
`app/build.gradle.kts`, `docs/*`, `README.md`.

**Compatibility**: no native library, storage format, saved-result or history format changes. No
new permissions and no new dependencies. Version 1.5.0, versionCode 13.

## v1.4.1 — 2026-12-25

**Fixed**
- **Training tab:** after a tab switch the token stream spinner showed `(no tokenized files yet)`
  even when `.tokens` files existed (until "Rescan files" was pressed). Cause: `build()` created a
  new placeholder spinner while the cached token list survived the rebuild and was not empty, so
  `refresh()` skipped the rescan. `TrainingScreen.build()` now clears `tokenFiles` / `lastTokenScan`,
  and `refreshTokens()` rescans on the first refresh after a rebuild, also while a training run is
  active (the scan is one-shot after a rebuild and does not depend on the run state). The chosen
  token stream is kept by file name while it exists (also across a tab switch) and falls back to
  the previous position when it is gone.
- **Vocabulary tab:** the raw text source spinner showed `(no raw text files found)` until "Rescan
  sources" was pressed, on first open and after every tab switch, because `refresh()` only updated
  the vocabulary info. `refresh()` now scans the raw sources when the list is empty (5 s throttle,
  also while a vocabulary build is active; a rebuilt view shows `Build in progress…` in the
  progress label until the next step updates it). The chosen source is kept by path/URI while it
  exists.
- **Experiments tab:** after a tab switch the token file A/B spinners showed `(none)` and the
  experiment description was empty, for the same reason (the cached token list survived the
  rebuild, so `refresh()` skipped `refreshFiles()` and `describe()`). The screen clears its token
  cache in `build()`, fills the description in `build()`, and keeps the chosen A/B files by
  path/URI while they exist.
- **Hardware tab:** after a tab switch the GPU probe card stayed at `Probing…` (the cached probe was
  not drawn on the new view) and the last CPU benchmark result was lost. The cached probe is now
  redrawn onto the rebuilt view and the last benchmark text is kept in `benchLast`.
- **Checkpoints tab:** the card list is redrawn only when a checkpoint changed (signature over
  name, modified time, bytes and validity) instead of every 1.5 s tick; the view rebuild is skipped
  while nothing changed and the status text still updates every tick. `listSig` starts as `null`
  until the first draw, so an empty checkpoint directory draws its `No checkpoints yet…` message
  after a rebuild as well.
- The three restored lists (Training, Vocabulary, Experiments) share one helper,
  `restoreIndex(items, key, prevKey, prevPos)` in `ScreensA.kt`.

**Why**
- `MainActivity.selectTab` rebuilds every screen (`build()`), so views are new on each tab switch.
  Four screens kept data loaded earlier in fields but created fresh placeholder views, so lists,
  descriptions and the GPU probe appeared empty or stuck while the data was there. The Dashboard
  had the same class of bug, fixed in v1.4.0.
- A review pass on the first v1.4.1 build found that the first version of the Checkpoints cache
  left the empty-directory message blank (an empty list and the "not drawn yet" state shared the
  signature `""`), and that the Training/Vocabulary rescans were still skipped during a run or
  build; all three were fixed before the release.

**Affected files**: `app/src/main/java/com/iqmax/ima/ScreensA.kt`, `ScreensB.kt`,
`app/build.gradle.kts`, `docs/*`, `README.md`.

**Compatibility**: no native library, storage format or saved-result changes. Version 1.4.1,
versionCode 12.

## v1.4.0 — 2026-12-25

**Changed**
- Choose the checkpoint for Continue on the Dashboard card. The start-mode spinner now reads
  `Start: fresh weights` / `Start: continue from a checkpoint`. A second spinner below it (off
  while fresh weights are selected) lists `Latest valid: <name>` (the default) and one line per valid
  checkpoint: `<name> · <n> tokens` (newest first, from the checkpoint summary).
- The hint under the spinners states which checkpoint Continue will load: `Continue (latest valid
  checkpoint): load <name> (<n> tokens trained) first, …` or `Continue (chosen checkpoint): load
  <name> …`. The chosen checkpoint stays selected while it still exists (also after a run adds a new
  checkpoint); if it disappears, the selector falls back to `Latest valid`. A tab switch or a new
  app process resets the selection to `Latest valid`.
- **Fixed (pre-existing, reproduced on the first v1.4.0 build):** after a tab switch the Dashboard
  rebuilt its views but kept its per-view signature caches, so the READY card lost the automatic
  checks, the run history and the sample rows (header only), and the new checkpoint selector stayed
  with its single initial item. `DashboardScreen.build()` now resets the per-view caches
  (`startHintKey`, `ckptSig`, `ckptChoiceNames`, `selectedCkpt`, `checksSig`, `historySig`,
  `samplesSig`) so the first refresh after a rebuild fills all of them again.
- `AutoPrototype.start(ctx, maxChunks, continueFromCheckpoint, fromCheckpoint)`: `fromCheckpoint
  null` loads the latest valid checkpoint (as before); a name loads that valid checkpoint. A chosen
  checkpoint that is not valid or no longer exists fails with `The chosen checkpoint <name> is not
  valid or no longer exists. Pick another checkpoint or use fresh weights.`; a vocabulary-lock
  mismatch fails with `The checkpoint <name> was saved with a different vocabulary. Pick another
  checkpoint or use fresh weights.` The result records `resumedFrom` / `resumedTokens` as before,
  and the `start:` line and run history show the chosen checkpoint.
- New helpers: `AutoPrototype.validCheckpoints(ctx)` (all valid checkpoints, newest first; also
  used by `latestValidCheckpoint`) and `AutoPrototype.checkpointChoiceLabel(info)`.
- Version 1.4.0, versionCode 11.

**Why**
- Continue always loaded the newest valid checkpoint, which is often the result of the run just
  made; experiments that continue from a known base checkpoint were not possible from the card.
  This was open priority 5 in `docs/PROJECT_STATUS.md`.

**Affected files**: `app/src/main/java/com/iqmax/ima/Auto.kt`, `ScreensA.kt`, `app/build.gradle.kts`,
`docs/*`, `README.md`.

**Compatibility**: no native library changes; checkpoint format, saved results and the history
file are unchanged. The spinner selection is not saved: a new app process starts with fresh weights
and `Latest valid`.

## v1.3.1 — 2026-12-25

**Changed**
- Run history on the Dashboard card: every finished `ready` automatic run is appended to
  `filesDir/experiments/prototype_history.json` (newest first, last 12 kept) with its finish time,
  budget, start mode (fresh weights, or the checkpoint it continued from and the tokens trained
  before), trained tokens, loss EMA, next-token loss, top-1 accuracy, speed and checkpoint. The
  card shows `RUN HISTORY — newest first` with the last 6 runs, three short lines each.
- On first use (no history file yet) the history is seeded from the saved finished result, so an
  existing result is not lost; nothing is invented. The seeded entries are written to disk as soon
  as the next run starts, so a run that ends stopped or with an error cannot drop the last ready
  run from the history. Results saved before 1.3.1 have no start field and show `start not
  recorded`; their entries (and a seed taken from them) show the run start time, because
  `finishedAt` is also new in 1.3.1.
- Each result now records `finishedAt` (finish time; `time` is the run start time).
- Version 1.3.1, versionCode 10.

**Why**
- The card showed only the latest run, so earlier budgets (Quick / Standard / Long) and continued
  runs could not be compared in the app. During this round the Long budget was also run on the
  emulator (see `docs/TESTING.md` and README).

**Affected files**: `app/src/main/java/com/iqmax/ima/Auto.kt`, `ScreensA.kt`, `app/build.gradle.kts`,
`docs/*`, `README.md`.

**Compatibility**: no native library changes; old saved results still render; checkpoint format
unchanged.

## v1.3.0 — 2026-12-25

**Changed**
- Automatic prototype start mode: a second spinner on the Dashboard card chooses "Start: fresh
  weights" (default) or "Start: continue from latest checkpoint".
  - Fresh: the engine session is replaced by a new native session with fresh deterministic weights
    before training (same seed as a new app process), so every fresh run starts from the same
    weights, even after a manual-check load, a checkpoint load or an earlier run in the same
    process.
  - Continue: the latest valid checkpoint is loaded first; training then runs the selected budget
    again on the same token stream from its start. Refused with a clear error when no valid
    checkpoint exists or when the latest valid checkpoint was saved with a different vocabulary
    lock.
  - Each result records `startWeights`; a continued run also records `resumedFrom` and
    `resumedTokens`. The Dashboard detail shows `start: ...` for ready and stopped runs; older
    saved results without the field show no start line.
  - The hint under the spinner names the checkpoint that Continue will load and its trained token
    count.
- Engine session control: short native calls take a shared read lock (`withSession`);
  `Engine.resetSession()` builds the new session off the lock and swaps the pointer under the write
  lock, then destroys the old session; training start and session reset are serialized on that
  write lock. `refreshStatus()` never waits on a swap (it returns the last saved status during
  one). New `Engine.schedulerJson()` and `Engine.benchCpu()` replace direct session calls in the
  Hardware screen.
- Engine guards: `loadCheckpoint`, `saveCheckpoint` and `generate` run only when no training is
  active and hold the session read lock for the call; otherwise they return a JSON error
  (`ok:false` with "A training run is active…", or empty `tokens` for generation). Because a
  training start needs the write lock, a checkpoint load/save or generation can never touch the
  model in the middle of a manual training run (this closed a race in the Continue path, which
  loaded a checkpoint before checking `Engine.training`, and the Dashboard Save checkpoint button).
  `AutoPrototype.run()` also checks `Engine.training` before choosing the starting weights.
- `resetSession()` returns null on success or a short reason (training active; or the new session
  could not be created, for example low memory — the current session is kept); the run error shows
  the reason.
- `AutoPrototype.latestValidCheckpoint(ctx)` is shared by Continue, the manual check and the
  Dashboard hint. The hint is recomputed only when the run state or the checkpoint directory
  changes (no per-tick walk over every checkpoint file). The unused `continueFromCheckpoint` field
  is no longer written to the running result.
- Version 1.3.0, versionCode 9.

**Why**
- The start weights of an automatic run used to depend silently on the process state (fresh in a
  new process; continued after a same-process run or a manual-check checkpoint load). The explicit
  mode makes runs reproducible, records the real start, and lets training continue from a
  checkpoint.

**Affected files**: `app/src/main/java/com/iqmax/ima/Auto.kt`, `Core.kt`, `ScreensA.kt`, `ScreensB.kt`,
`app/build.gradle.kts`, `docs/*`, `README.md`.

**Compatibility**: no native library changes; checkpoint format unchanged; old saved results and
checkpoints still load.

## v1.2.0 — 2026-12-25

**Changed**
- Automatic prototype sample box now shows all three prompt completions, best first (most readable
  letters/digits, then longest text), each with prompt, token count, mask range, all-ids-inside
  flag, readable character count and boundary-stop flag.
- Automatic checks added to the prototype result and the Dashboard card: data, vocabulary,
  training, checkpoint, mask, samples, with a passed count (6/6). The training check accepts chunks
  truncated at EOS (real trained token count ≤ chunks × chunk size).
- Training detail line now reports trained tokens "of max N (chunks stop at EOS)" instead of a
  misleading "chunks × size = tokens" equation.
- Manual check box on the Dashboard: type a prompt, press Check now; runs one masked completion
  with the current session, shows prompt, session used, completion, tokens, all returned ids, mask,
  in-mask flag, readable count, boundary flag and time. When the app process has no trained tokens
  yet (for example right after a restart), it first loads the latest valid checkpoint, so the check
  uses the last trained model, not fresh random weights; the result names the checkpoint. Result is
  saved to `logs/manual_check.json`; refused during training; does not change the automatic result.
- One shared `AutoPrototype.maskedCompletion` helper is used by the automatic samples, the manual
  check and the Training-tab probe (same mask, cleaning, in-mask rule and stats). The Dashboard card
  state is cached per saved result instead of being rebuilt on every ticker tick.
- "vs previous run" line in the result: next-token loss, loss EMA, top-1 accuracy and speed deltas
  against the last finished ready run.
- Training tab: new "Causal training and masked generation" card; generation probe shows
  "all ids inside mask".
- Backward compatibility: a v1.1.0 saved result (no check/readability fields) is ranked by longest
  text as v1.1.0 did and marked "saved by v1.1.0, mask not re-checked"; no false "ids outside".
- Version 1.2.0, versionCode 8.

**Why**
- The user asked for a Standard-budget run compared with the Quick run, all three samples best
  first, manual checking alongside the automatic run, and more app polish. The Standard run also
  exposed the wrong training-check rule (2,004 tokens for 128 chunks because chunks stop at EOS).

**Affected files**: `app/src/main/java/com/iqmax/ima/Auto.kt`, `ScreensA.kt`, `app/build.gradle.kts`,
`docs/*`, `README.md`.

**Compatibility**: no native library changes; saved results from older versions still render.

## v1.1.0 — 2026-12-24

**Changed**
- Generation masked to the built vocabulary `[16, vocabSize)` in automatic samples, the
  Training-tab probe and the MTP draft check. Samples decode with the loaded vocabulary.
- Prototype result stores all loss components (MTP, halt, ponder, scope, boundary), accuracies
  (top-1, MTP top-1, scope, boundary), Engram hit rate/confidence, average cycles, flip rate,
  ms per chunk, per-chunk loss curves and the sample mask.
- Dashboard auto card redesigned: state chip (NOT RUN YET / RUNNING / READY / STOPPED / INTERRUPTED /
  ERROR), progress bar, live next-token loss chart with grid lines, sample box, detailed result.
- Training tab: Elapsed and ETA rows, total-loss EMA chart, depth and scope histograms; notification
  shows loss, next-token loss and ETA.
- Native training errors map to result status `error` instead of `stopped`; stopped runs keep
  partial metrics and curve.

**Why**
- v1.0.x samples often picked token ids above the built vocabulary (nothing decoded). Masking fixes
  the sample; the user asked for a better UI and more detailed training reporting.

**Affected files**: `engine/src/model_infer.cpp`, `engine/include/ima/model.hpp`, `engine/src/jni.cpp`
(both ABIs rebuilt), `Native.kt`, `Core.kt`, `Auto.kt`, `ScreensA.kt`, `Ui.kt`, `TrainingService.kt`,
`README.md`.

## v1.0.5 — 2026-12-24

**Changed**
- Automatic prototype raw-file search walks the whole raw directory tree (downloads live in
  `raw/<dataset>/` subfolders).
- Dataset label shown only when the file came from a download (no misleading label for reused raw
  files).
- Dashboard Stop button only stops the automatic run; it reports "No automatic run active" when a
  manual Training-tab run is active.

**Why**: v1.0.4 rebuilt from a raw-file-only state did not find `raw/Trelis_tiny-shakespeare/input.txt`,
and Stop touched unrelated training runs.

## v1.0.4 — 2026-12-24

**Changed**
- One-tap Automatic prototype card on the Dashboard: budget spinner (Quick 32 chunks / Standard
  128 / Long 512), Start/Stop, pipeline (reuse or download data → vocabulary → tokenize → train →
  checkpoint → sample with three prompts).

**Why**: make the app usable from an empty install with one tap.

## v1.0.3 — 2026-12-24

**Changed**
- Dashboard counts `.tokens` streams stored on the microSD card (SAF) in storage usage.
- Experiment and Training token-file pickers list microSD `.tokens` streams; experiments run on
  them.
- 5-second throttle for Training token-file rescans.

**Why**: microSD streams were invisible in storage accounting and token pickers.

## v1.0.2 — 2026-12-24

**Changed**
- Dataset storage and tokenized streams can use a user-picked SAF folder on the microSD card
  (`<folder>/ima/raw_<dataset>/`, `<folder>/ima/tokenized/`); internal storage remains the fallback.
- Download dialog asks where to save when no folder is set.
- Fixed a crash in Vocabulary "Build vocabulary" (unassigned `buildBtn`).

**Why**: internal storage is small on the target phone; Android 10+ requires SAF for microSD.

## v1.0.1 — 2026-12-24

**Changed**
- In-app updates from GitHub Releases: check on start and Check now, background auto-download,
  APK size + SHA-256 digest verification, notification, installer intent.

**Why**: deliver new signed builds without manual APK copying. 1.0.0 has no updater, so a 1.0.0
install needs one manual update.

## v1.0.0 — 2026-12-24

**Initial release**
- Android app (Kotlin UI, C++ engine, Rust tokenizer, JNI): exact 256,000,000-parameter 1-bit
  model, training with IMA-Diode/PBF/SGDAT, checkpoints, masked generation with ACL boundary and
  MTP draft check, 256K BPE tokenizer, Hugging Face dataset manager, 12 experiments, hardware
  screen, checkpoints, settings, signed release APK and README.
