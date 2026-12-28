# IMA Trainer — Development Log

Each entry records one completed development task: problem or opportunity, investigation, changes,
files, why, checks, results, and what remains open.

---

## 2026-12-28 — v1.49.37: the drawn charts use the same empty and non-finite texts, one loss-series name

### 1. What problem or opportunity was identified
The v1.49.36 audit named the next pass: the honest empty and non-finite states stopped at the
accessibility boundary. `BarHistView.onDraw` painted ten `0 (0%)` rows for a zero total while
the description read `no data yet`; `LineChartView.onDraw` had no non-finite guard and would
draw NaN axis labels and no line while the description read `not a finite value`;
`LineChartView.title` was both the drawn corner label and the accessible name, and the same
next-token loss series had three names (`next-token loss per chunk` on the Dashboard,
`loss next-token` on Training, `loss next-token per chunk` on Experiments). A sighted user and
a screen-reader user got two different stories on the same screen. This round closes that gap.

### 2. What was investigated
`ChartText.kt`, `LineChartView.onDraw` and `BarHistView.onDraw` in `Ui.kt`, the three chart
titles in `DashboardScreen.kt`, `TrainingScreen.kt` and `ExperimentsScreen.kt`, `ChartTextTest.kt`,
and the drawn behaviour before a run. `BarHistView.onDraw` returned only for `n == 0` and divided
by `values.sum().coerceAtLeast(1)`, so the five zeros drew ten `0 (0%)` labels and empty bars;
`LineChartView.onDraw` drew `mn` / `mx` labels for any non-empty series, and `(series[i] - mn) /
(mx - mn)` gives NaN coordinates for a NaN value.

### 3. What changes were implemented
- `ChartText.kt`: public constants `NO_DATA`, `NOT_FINITE`, `LOSS_NEXT_TITLE`; predicates
  `allFinite(series)` and `hasBars(values)`; `line()` and `bars()` use them. KDoc names the one
  title and the drawn rules.
- `Ui.kt`: `LineChartView.onDraw`: an empty series draws `ChartText.NO_DATA`; when
  `ChartText.allFinite(series)` is false it draws `ChartText.NOT_FINITE` and returns (no NaN
  labels, no line). `BarHistView.onDraw`: when `ChartText.hasBars(values)` is false it draws
  `ChartText.NO_DATA` at x=0, y=height/2 and returns. Non-zero histogram rows and the plot are
  unchanged.
- `DashboardScreen.kt`, `TrainingScreen.kt`, `ExperimentsScreen.kt`: `title =
  ChartText.LOSS_NEXT_TITLE`; the Experiments card heading is `Latest result curves`.
- `ChartTextTest.kt`: 7 → 9 tests.
- `app/build.gradle.kts`: versionCode 123, versionName 1.49.37; `dist/IMA-Trainer-1.49.37.apk`.
- Emulator harness (outside the repo): `emu1537.py` = `emu1536.py` with the new Training line
  chart text `next-token loss per chunk: …`, the other checks unchanged (`no data yet` for the four
  Training charts before a run, `loss EMA` after it, the Experiments text), and `shot()` screenshots
  via `adb exec-out screencap -p` after each description collection (Dashboard before/mid/after,
  Training before/after, Experiments).

### 4. Which files and components were affected
Kotlin: `ChartText.kt`, `Ui.kt`, `DashboardScreen.kt`, `TrainingScreen.kt`, `ExperimentsScreen.kt`;
test `ChartTextTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.37.apk`; docs.
No change in the Rust core, the engine, the tokenizer, the layout or any stored format (all
native libraries byte-identical to v1.49.36).

### 5. Why the chosen implementation was appropriate
`ChartText` stays a pure object (no Android types), so its rules run on the host JVM. The views
call the same predicates and the same constants for the drawn words: one owner for `no data yet`,
`not a finite value` and the zero-total decision, so drawing and description cannot drift again
(the canvas calls are not host-testable; the screenshots cover the drawn side on the AVD). The
non-finite guard uses `Float.isFinite`, so NaN, +∞ and −∞ take the same path, and `min()` /
`max()` never see a NaN. One title constant names the series where it is spoken and drawn, and
dropping the metric from the Experiments card heading removes the duplication the audit noted.
No data, layout or native code changes.

### 6. What tests or checks were performed
- Host JVM: 288 tests in 35 classes, 0 failed (`ChartTextTest` 9, +2:
  `nonFiniteSeriesFailsTheDrawableCheck`, `zeroTotalHistogramHasNoBarsToDraw`; `PrototypeTextTest`
  83 unchanged).
- Build 569: the first attempt failed at test compile (`ChartTextTest.kt:102` used
  `assertTrue(...) == false`, a Unit/Boolean type error; changed to `assertFalse(...)`); the fixed
  `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 57 s, EXIT=0,
  0 warnings; logs `g1537_first.log` (failed) and `g1537_second.log` (passed).
- APK: 12,657,289 B (was 12,656,729), SHA-256 `3c722ddb7852ad83a449d6b7646fda6d3e91e3012d929877476933b14ad17420`, versionCode 123 / 1.49.37,
  minSdk 29, targetSdk 36, cert unchanged; 891 entries; changed vs v1.49.36:
  `AndroidManifest.xml`, `classes.dex` (9,046,476 B, was 9,045,924),
  `assets/dexopt/baseline.prof` (2,447 B, was 2,445), `META-INF/version-control-info.textproto`;
  all six `.so` files byte-identical.
- Rust: no Rust file changed (85 tests, last run in v1.49.30); Rust core 8,223 lines.
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.36 with its data): the AVD held v1.49.36 (versionCode 122) and its data (latest valid checkpoint proto_1228_090231, 7,471 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=123` / `versionName=1.49.37`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet` (was `loss next-token: no data yet`), `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet` (was `loss next-token per chunk: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_090231`; `RUNNING` at t=3 s; the mid-run probe at t=50 s read `next-token loss per chunk: 12 points, last 9.857, min 8.592, max 9.857` and `next-token loss per chunk: 13 points, last 9.705, min 8.592, max 9.857`; `READY` at t=196 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_090231 (7,471 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_094531 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.081 (13.10 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857`, and the Training tab read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` (was `loss next-token: …`), `loss EMA: 32 points, last 15.872, min 10.754, max 16.588`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 210 (42%), 2 cycles: 87 (18%), 3 cycles: 53 (11%), 4 cycles: 147 (30%)` and `ACL scope distribution: word: 121 (24%), phrase: 189 (38%), sentence: 89 (18%), paragraph: 98 (20%), block: 0 (0%)`; the new #1 history row was `12-28 09:48 · Quick 32 chunks · from proto_1228_090231 (7,471 tokens before)` / `497 tokens · EMA 15.466 · next 9.102 · top-1 2.2% · eval 9.081` / `2.99 tok/s · proto_1228_094531 · loss masked to 11,262 ids · probe 8.876→9.016`; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.37 (versionCode 123) (the runner printed the new #1 history row above the rows that were #1–#5 before; it does not print a total count), latest valid checkpoint proto_1228_094531 (7,968 tokens trained) and app locale []; emulator killed, qemu 0.
- Screenshots of the drawn charts: the harness screenshots (`shot1537_dash_before.png`, `shot1537_train_before.png`, `shot1537_exp.png`, `shot1537_dash_mid.png`, `shot1537_dash_after.png`, `shot1537_train_after.png`, all outside the repo) show the top of each screen; two follow-up scripts and direct `adb` taps scrolled to the charts: `shot1537_train_live.png` (after the run) shows the drawn corner titles `next-token loss per chunk` and `loss EMA` with the axis values `9.857` / `8.592` and `16.588` / `10.754`, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 210 (42%)`, `2 cycles 87 (18%)` with bars; `shot1537_empty_hists2.png` (fresh process, Training tab) shows both histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution` (before: ten `0 (0%)` rows) and the two line charts drawn `no data yet`; `shot1537_train_empty_live.png` (Dashboard after that relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; `shot1537_exp.png` shows the Experiments card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD)

### 7. Results
v1.49.37 released: code commit `5617976`, tag `v1.49.37`, release id `501229205`; dist commit
`597d432` carries `dist/IMA-Trainer-1.49.37.apk` (12,657,289 B). Build 569 passed in 57 s after one
test-compile slip, with 288 tests in 35 classes and 0 warnings. On the AVD the AVD held v1.49.36 (versionCode 122) and its data (latest valid checkpoint proto_1228_090231, 7,471 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=123` / `versionName=1.49.37`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet` (was `loss next-token: no data yet`), `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet` (was `loss next-token per chunk: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_090231`; `RUNNING` at t=3 s; the mid-run probe at t=50 s read `next-token loss per chunk: 12 points, last 9.857, min 8.592, max 9.857` and `next-token loss per chunk: 13 points, last 9.705, min 8.592, max 9.857`; `READY` at t=196 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_090231 (7,471 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_094531 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.081 (13.10 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857`, and the Training tab read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` (was `loss next-token: …`), `loss EMA: 32 points, last 15.872, min 10.754, max 16.588`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 210 (42%), 2 cycles: 87 (18%), 3 cycles: 53 (11%), 4 cycles: 147 (30%)` and `ACL scope distribution: word: 121 (24%), phrase: 189 (38%), sentence: 89 (18%), paragraph: 98 (20%), block: 0 (0%)`; the new #1 history row was `12-28 09:48 · Quick 32 chunks · from proto_1228_090231 (7,471 tokens before)` / `497 tokens · EMA 15.466 · next 9.102 · top-1 2.2% · eval 9.081` / `2.99 tok/s · proto_1228_094531 · loss masked to 11,262 ids · probe 8.876→9.016`; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.37 (versionCode 123) (the runner printed the new #1 history row above the rows that were #1–#5 before; it does not print a total count), latest valid checkpoint proto_1228_094531 (7,968 tokens trained) and app locale []; emulator killed, qemu 0. The
screenshots of the drawn charts: the harness screenshots (`shot1537_dash_before.png`, `shot1537_train_before.png`, `shot1537_exp.png`, `shot1537_dash_mid.png`, `shot1537_dash_after.png`, `shot1537_train_after.png`, all outside the repo) show the top of each screen; two follow-up scripts and direct `adb` taps scrolled to the charts: `shot1537_train_live.png` (after the run) shows the drawn corner titles `next-token loss per chunk` and `loss EMA` with the axis values `9.857` / `8.592` and `16.588` / `10.754`, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 210 (42%)`, `2 cycles 87 (18%)` with bars; `shot1537_empty_hists2.png` (fresh process, Training tab) shows both histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution` (before: ten `0 (0%)` rows) and the two line charts drawn `no data yet`; `shot1537_train_empty_live.png` (Dashboard after that relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; `shot1537_exp.png` shows the Experiments card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD) v1.49.36's other results hold: the six chart
descriptions read real numbers and the loss series now has the one name `next-token loss per
chunk` everywhere.

### 8. What remains unresolved
- TalkBack speech itself was not heard (the accessibility tree is read with `uiautomator dump`).
- A non-finite series is drawn as `not a finite value` only by code review and the host
  `allFinite` checks: no NaN result could be placed on the AVD, so the drawn and spoken
  `not a finite value` text was not seen on the device.
- The Experiments chart was still read without data (`no data yet`); no recorded experiments on
  the AVD.
- `LineChartView.title` is still one string for the drawn corner label and the accessible name; a
  separate accessible-only name (the audit's remaining item) is not added, because the one title
  `next-token loss per chunk` now reads the same in both places.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3 (the
  declared-tensor list) remain open; arm64 and a physical phone were not tested.
- The earlier queue remains open: routing the 40 direct `String.format(Locale.US, …)` calls
  (`Auto.kt`, `PrototypeCard`, `PrototypeFormat`, `PrototypeHistoryText`, `ExperimentReport`) and
  the two `"%02x".format(it)` calls through `fmtUs`, the six other screens under de-DE, the
  repeated emulator paragraph in the docs, and the v1.49.33 design notes.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), and the remaining not-exercised paths in TESTING.

---

## 2026-12-28 — v1.49.37: the drawn charts use the same empty and non-finite texts, one loss-series name

### 1. What problem or opportunity was identified
The v1.49.36 audit named the next pass: the honest empty and non-finite states stopped at the
accessibility boundary. `BarHistView.onDraw` painted ten `0 (0%)` rows for a zero total while
the description read `no data yet`; `LineChartView.onDraw` had no non-finite guard and would
draw NaN axis labels and no line while the description read `not a finite value`;
`LineChartView.title` was both the drawn corner label and the accessible name, and the same
next-token loss series had three names (`next-token loss per chunk` on the Dashboard,
`loss next-token` on Training, `loss next-token per chunk` on Experiments). A sighted user and
a screen-reader user got two different stories on the same screen. This round closes that gap.

### 2. What was investigated
`ChartText.kt`, `LineChartView.onDraw` and `BarHistView.onDraw` in `Ui.kt`, the three chart
titles in `DashboardScreen.kt`, `TrainingScreen.kt` and `ExperimentsScreen.kt`, `ChartTextTest.kt`,
and the drawn behaviour before a run. `BarHistView.onDraw` returned only for `n == 0` and divided
by `values.sum().coerceAtLeast(1)`, so the five zeros drew ten `0 (0%)` labels and empty bars;
`LineChartView.onDraw` drew `mn` / `mx` labels for any non-empty series, and `(series[i] - mn) /
(mx - mn)` gives NaN coordinates for a NaN value.

### 3. What changes were implemented
- `ChartText.kt`: public constants `NO_DATA`, `NOT_FINITE`, `LOSS_NEXT_TITLE`; predicates
  `allFinite(series)` and `hasBars(values)`; `line()` and `bars()` use them. KDoc names the one
  title and the drawn rules.
- `Ui.kt`: `LineChartView.onDraw`: an empty series draws `ChartText.NO_DATA`; when
  `ChartText.allFinite(series)` is false it draws `ChartText.NOT_FINITE` and returns (no NaN
  labels, no line). `BarHistView.onDraw`: when `ChartText.hasBars(values)` is false it draws
  `ChartText.NO_DATA` at x=0, y=height/2 and returns. Non-zero histogram rows and the plot are
  unchanged.
- `DashboardScreen.kt`, `TrainingScreen.kt`, `ExperimentsScreen.kt`: `title =
  ChartText.LOSS_NEXT_TITLE`; the Experiments card heading is `Latest result curves`.
- `ChartTextTest.kt`: 7 → 9 tests.
- `app/build.gradle.kts`: versionCode 123, versionName 1.49.37; `dist/IMA-Trainer-1.49.37.apk`.
- Emulator harness (outside the repo): `emu1537.py` = `emu1536.py` with the new Training line
  chart text `next-token loss per chunk: …`, the other checks unchanged (`no data yet` for the four
  Training charts before a run, `loss EMA` after it, the Experiments text), and `shot()` screenshots
  via `adb exec-out screencap -p` after each description collection (Dashboard before/mid/after,
  Training before/after, Experiments).

### 4. Which files and components were affected
Kotlin: `ChartText.kt`, `Ui.kt`, `DashboardScreen.kt`, `TrainingScreen.kt`, `ExperimentsScreen.kt`;
test `ChartTextTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.37.apk`; docs.
No change in the Rust core, the engine, the tokenizer, the layout or any stored format (all
native libraries byte-identical to v1.49.36).

### 5. Why the chosen implementation was appropriate
`ChartText` stays a pure object (no Android types), so its rules run on the host JVM. The views
call the same predicates and the same constants for the drawn words: one owner for `no data yet`,
`not a finite value` and the zero-total decision, so drawing and description cannot drift again
(the canvas calls are not host-testable; the screenshots cover the drawn side on the AVD). The
non-finite guard uses `Float.isFinite`, so NaN, +∞ and −∞ take the same path, and `min()` /
`max()` never see a NaN. One title constant names the series where it is spoken and drawn, and
dropping the metric from the Experiments card heading removes the duplication the audit noted.
No data, layout or native code changes.

### 6. What tests or checks were performed
- Host JVM: 288 tests in 35 classes, 0 failed (`ChartTextTest` 9, +2:
  `nonFiniteSeriesFailsTheDrawableCheck`, `zeroTotalHistogramHasNoBarsToDraw`; `PrototypeTextTest`
  83 unchanged).
- Build 569: the first attempt failed at test compile (`ChartTextTest.kt:102` used
  `assertTrue(...) == false`, a Unit/Boolean type error; changed to `assertFalse(...)`); the fixed
  `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 57 s, EXIT=0,
  0 warnings; logs `g1537_first.log` (failed) and `g1537_second.log` (passed).
- APK: 12,657,289 B (was 12,656,729), SHA-256 `3c722ddb7852ad83a449d6b7646fda6d3e91e3012d929877476933b14ad17420`, versionCode 123 / 1.49.37,
  minSdk 29, targetSdk 36, cert unchanged; 891 entries; changed vs v1.49.36:
  `AndroidManifest.xml`, `classes.dex` (9,046,476 B, was 9,045,924),
  `assets/dexopt/baseline.prof` (2,447 B, was 2,445), `META-INF/version-control-info.textproto`;
  all six `.so` files byte-identical.
- Rust: no Rust file changed (85 tests, last run in v1.49.30); Rust core 8,223 lines.
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.36 with its data): the AVD held v1.49.36 (versionCode 122) and its data (latest valid checkpoint proto_1228_090231, 7,471 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=123` / `versionName=1.49.37`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet` (was `loss next-token: no data yet`), `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet` (was `loss next-token per chunk: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_090231`; `RUNNING` at t=3 s; the mid-run probe at t=50 s read `next-token loss per chunk: 12 points, last 9.857, min 8.592, max 9.857` and `next-token loss per chunk: 13 points, last 9.705, min 8.592, max 9.857`; `READY` at t=196 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_090231 (7,471 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_094531 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.081 (13.10 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857`, and the Training tab read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` (was `loss next-token: …`), `loss EMA: 32 points, last 15.872, min 10.754, max 16.588`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 210 (42%), 2 cycles: 87 (18%), 3 cycles: 53 (11%), 4 cycles: 147 (30%)` and `ACL scope distribution: word: 121 (24%), phrase: 189 (38%), sentence: 89 (18%), paragraph: 98 (20%), block: 0 (0%)`; the new #1 history row was `12-28 09:48 · Quick 32 chunks · from proto_1228_090231 (7,471 tokens before)` / `497 tokens · EMA 15.466 · next 9.102 · top-1 2.2% · eval 9.081` / `2.99 tok/s · proto_1228_094531 · loss masked to 11,262 ids · probe 8.876→9.016`; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.37 (versionCode 123) (the runner printed the new #1 history row above the rows that were #1–#5 before; it does not print a total count), latest valid checkpoint proto_1228_094531 (7,968 tokens trained) and app locale []; emulator killed, qemu 0.
- Screenshots of the drawn charts: the harness screenshots (`shot1537_dash_before.png`, `shot1537_train_before.png`, `shot1537_exp.png`, `shot1537_dash_mid.png`, `shot1537_dash_after.png`, `shot1537_train_after.png`, all outside the repo) show the top of each screen; two follow-up scripts and direct `adb` taps scrolled to the charts: `shot1537_train_live.png` (after the run) shows the drawn corner titles `next-token loss per chunk` and `loss EMA` with the axis values `9.857` / `8.592` and `16.588` / `10.754`, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 210 (42%)`, `2 cycles 87 (18%)` with bars; `shot1537_empty_hists2.png` (fresh process, Training tab) shows both histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution` (before: ten `0 (0%)` rows) and the two line charts drawn `no data yet`; `shot1537_train_empty_live.png` (Dashboard after that relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; `shot1537_exp.png` shows the Experiments card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD)

### 7. Results
v1.49.37 released: code commit `5617976`, tag `v1.49.37`, release id `501229205`; dist commit
`597d432` carries `dist/IMA-Trainer-1.49.37.apk` (12,657,289 B). Build 569 passed in 57 s after one
test-compile slip, with 288 tests in 35 classes and 0 warnings. On the AVD the AVD held v1.49.36 (versionCode 122) and its data (latest valid checkpoint proto_1228_090231, 7,471 tokens trained; the runner printed history rows #1–#6; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=123` / `versionName=1.49.37`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012` in the `content-desc` attribute; the Training tab (fresh process) read `next-token loss per chunk: no data yet` (was `loss next-token: no data yet`), `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet`; the Experiments tab read `next-token loss per chunk: no data yet` (was `loss next-token per chunk: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_090231`; `RUNNING` at t=3 s; the mid-run probe at t=50 s read `next-token loss per chunk: 12 points, last 9.857, min 8.592, max 9.857` and `next-token loss per chunk: 13 points, last 9.705, min 8.592, max 9.857`; `READY` at t=196 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_090231 (7,471 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_094531 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.081 (13.10 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857`, and the Training tab read `next-token loss per chunk: 32 points, last 8.894, min 8.592, max 9.857` (was `loss next-token: …`), `loss EMA: 32 points, last 15.872, min 10.754, max 16.588`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 210 (42%), 2 cycles: 87 (18%), 3 cycles: 53 (11%), 4 cycles: 147 (30%)` and `ACL scope distribution: word: 121 (24%), phrase: 189 (38%), sentence: 89 (18%), paragraph: 98 (20%), block: 0 (0%)`; the new #1 history row was `12-28 09:48 · Quick 32 chunks · from proto_1228_090231 (7,471 tokens before)` / `497 tokens · EMA 15.466 · next 9.102 · top-1 2.2% · eval 9.081` / `2.99 tok/s · proto_1228_094531 · loss masked to 11,262 ids · probe 8.876→9.016`; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.37 (versionCode 123) (the runner printed the new #1 history row above the rows that were #1–#5 before; it does not print a total count), latest valid checkpoint proto_1228_094531 (7,968 tokens trained) and app locale []; emulator killed, qemu 0. The
screenshots of the drawn charts: the harness screenshots (`shot1537_dash_before.png`, `shot1537_train_before.png`, `shot1537_exp.png`, `shot1537_dash_mid.png`, `shot1537_dash_after.png`, `shot1537_train_after.png`, all outside the repo) show the top of each screen; two follow-up scripts and direct `adb` taps scrolled to the charts: `shot1537_train_live.png` (after the run) shows the drawn corner titles `next-token loss per chunk` and `loss EMA` with the axis values `9.857` / `8.592` and `16.588` / `10.754`, and the depth histogram rows `fixed/0 0 (0%)`, `1 cycle 210 (42%)`, `2 cycles 87 (18%)` with bars; `shot1537_empty_hists2.png` (fresh process, Training tab) shows both histograms drawn `no data yet` under `Recurrent depth distribution` and `ACL scope distribution` (before: ten `0 (0%)` rows) and the two line charts drawn `no data yet`; `shot1537_train_empty_live.png` (Dashboard after that relaunch) shows the saved-result chart with the drawn corner title `next-token loss per chunk`; `shot1537_exp.png` shows the Experiments card heading `LATEST RESULT CURVES` and the empty chart drawn `no data yet`; a non-finite series was not seen on screen (no NaN result could be placed on the AVD) v1.49.36's other results hold: the six chart
descriptions read real numbers and the loss series now has the one name `next-token loss per
chunk` everywhere.

### 8. What remains unresolved
- TalkBack speech itself was not heard (the accessibility tree is read with `uiautomator dump`).
- A non-finite series is drawn as `not a finite value` only by code review and the host
  `allFinite` checks: no NaN result could be placed on the AVD, so the drawn and spoken
  `not a finite value` text was not seen on the device.
- The Experiments chart was still read without data (`no data yet`); no recorded experiments on
  the AVD.
- `LineChartView.title` is still one string for the drawn corner label and the accessible name; a
  separate accessible-only name (the audit's remaining item) is not added, because the one title
  `next-token loss per chunk` now reads the same in both places.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3 (the
  declared-tensor list) remain open; arm64 and a physical phone were not tested.
- The earlier queue remains open: routing the 40 direct `String.format(Locale.US, …)` calls
  (`Auto.kt`, `PrototypeCard`, `PrototypeFormat`, `PrototypeHistoryText`, `ExperimentReport`) and
  the two `"%02x".format(it)` calls through `fmtUs`, the six other screens under de-DE, the
  repeated emulator paragraph in the docs, and the v1.49.33 design notes.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), and the remaining not-exercised paths in TESTING.

---

## 2026-12-28 — v1.49.36: single-owner chart row text, honest empty and non-finite texts, Experiments title

### 1. What problem or opportunity were identified
The v1.49.35 audit named three chart-text gaps and two small leftovers: `ChartText.bars` and
`BarHistView.onDraw` each built the histogram row text (label index fallback, total rule,
`%d (%.0f%%)`), so a change had to be made twice; the Training histograms always hold five
zeros before a run, so TalkBack heard ten `0 (0%)` rows instead of `no data yet`; a NaN or
infinite value in a saved series passed through raw; the two histogram headings were written
twice in `TrainingScreen.kt` (visible label and view title); and the Experiments chart title
`arm A` named no metric (and assumed the arm) in its screen-reader text. This round closes
those items and takes the audit's single-owner text pass.

### 2. What was investigated
`ChartText.kt` (v1.49.35, and the audit-fix commit `c39d6b8`), `BarHistView.onDraw` and
`LineChartView.onDraw` in `Ui.kt`, the histogram setup in `TrainingScreen.kt`, the chart setup
and the series source of `ExperimentsScreen.showResults` (`lossNextSeries` of the newest run),
`ChartTextTest`, and the `content-desc` output of `uiautomator dump`. Checked that a series
value that is NaN or infinite must not be printed as a number, and that `values.sum() == 0`
is exactly the no-tokens-counted state of both Training histograms.

### 3. What changes were implemented
- `ChartText.kt`: new `rowLabel(labels, i)` (label or index as text) and `rowValue(count, total)`
  (`%d (%.0f%%)` with `Locale.US`); `bars()` builds each row from them and reads
  `<title>: no data yet` when the values are empty or their total is 0; `line()` reads
  `<title>: N points, not a finite value` (`1 point` for one value) when any value is NaN or
  infinite. KDoc updated; the two dead `?: series[0]` fallbacks stay gone.
- `Ui.kt`: `BarHistView.onDraw` draws `ChartText.rowLabel(labels, i)` and
  `ChartText.rowValue(values[i], total)`; KDoc updated.
- `TrainingScreen.kt`: `depthHeading` / `scopeHeading` literals shared by the label and the
  view title.
- `ExperimentsScreen.kt`: chart title `loss next-token per chunk` (with a comment on the
  series and the old `arm A` label).
- `ChartTextTest.kt`: 5 → 7 tests.
- `app/build.gradle.kts`: versionCode 122, versionName 1.49.36; `dist/IMA-Trainer-1.49.36.apk`.
- Emulator harness (outside the repo): `emu1536.py` = `emu1535.py` with the four `no data yet`
  Training texts, the `loss next-token per chunk: no data yet` Experiments text and the
  nonzero-row histogram check; `A11Y_VERDICT`, a failed verdict exits with code 3.

### 4. Which files and components were affected
Kotlin: `ChartText.kt`, `Ui.kt`, `TrainingScreen.kt`, `ExperimentsScreen.kt`; test
`ChartTextTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.36.apk`; docs. No change in
the Rust core, the engine, the tokenizer, the layout or any stored format (all native
libraries byte-identical to v1.49.35).

### 5. Why the chosen implementation was appropriate
Two small pure functions hold the row rule; the view draws with them and the screen reader
text is built from them, so a label or rounding change has one place. The `bars()` total check
uses the same integer total the drawing uses, and maps the only real nothing-counted state to
the same words as the line charts. The non-finite check scans the series once, so it does not
depend on how `minOrNull` orders NaN. Naming the metric in the Experiments title fixes the
text and the drawn label in one edit, with no new field on `LineChartView`. No stored data,
layout or native code changes.

### 6. What tests or checks were performed
- Host JVM: 286 tests in 35 classes, 0 failed (`PrototypeTextTest` 83, `TokenizeJobTest` 15,
  `PrototypeStoreTest` 13, `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `CoreEvalTest` 7, `ChartTextTest` 7,
  `CoreReportTest` 5, `FmtBytesTest` 5, `DownloadTextTest` 4).
- Build 568: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 34s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0; the first-run
  log is kept as `g1536_first.log`.
- APK: 12,656,729 B (was 12,656,133), SHA-256 `726b2974cfdcfc59a334ff69ff47f70e4dd35a980609b3693072e9af37519c7b`, versionCode 122 / 1.49.36,
  minSdk 29, targetSdk 36, cert unchanged; 891 entries; changed vs v1.49.35:
  `AndroidManifest.xml`, `classes.dex` (9,045,924 B, was 9,045,324),
  `assets/dexopt/baseline.prof` (2,445 B, was 2,446), `META-INF/version-control-info.textproto`;
  all six `.so` files byte-identical.
- Rust: no Rust file changed (85 tests, last run in v1.49.30); Rust core 8,223 lines.
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.35 with its data): the AVD held v1.49.35 (versionCode 121) and its data (latest valid checkpoint proto_1228_082111, 6,974 tokens trained; 22 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 56 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=122` / `versionName=1.49.36`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet` (before: ten `0 (0%)` rows); the Experiments tab read `loss next-token per chunk: no data yet` (before: `arm A: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_082111`; `RUNNING` at t=9 s; the mid-run probe at t=48 s read `next-token loss per chunk: 9 points, last 8.821, min 8.796, max 9.363` and `next-token loss per chunk: 10 points, last 8.658, min 8.658, max 9.363`; `READY` at t=215 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_082111 (6,974 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_090231 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 8.891 (12.83 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012`, and the Training tab read `loss next-token: 32 points, last 8.713, min 8.289, max 10.012`, `loss EMA: 32 points, last 15.477, min 9.976, max 16.862`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 202 (41%), 2 cycles: 77 (15%), 3 cycles: 50 (10%), 4 cycles: 168 (34%)` and `ACL scope distribution: word: 107 (22%), phrase: 173 (35%), sentence: 139 (28%), paragraph: 78 (16%), block: 0 (0%)`; the new #1 history row was `12-28 09:05 · Quick 32 chunks · from proto_1228_082111 (6,974 tokens before)` / `497 tokens · EMA 15.744 · next 9.025 · top-1 3.2% · eval 8.891` / `2.88 tok/s · proto_1228_090231 · loss masked to 11,262 ids · probe 9.172→8.893` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.36 (versionCode 122) with the new #1 history row (the runner prints rows #1–#6 only, not a total count), latest valid checkpoint proto_1228_090231 (7,471 tokens trained) and app locale []; emulator killed, qemu 0.

### 7. Results
v1.49.36 released: code commit `592dbb0`, tag `v1.49.36`, release id `501175958`; dist commit
`8bdeca1` carries `dist/IMA-Trainer-1.49.36.apk` (12,656,729 B). Build 568 passed on the first run
with 286 tests in 35 classes and 0 warnings. On the AVD the AVD held v1.49.35 (versionCode 121) and its data (latest valid checkpoint proto_1228_082111, 6,974 tokens trained; 22 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 56 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=122` / `versionName=1.49.36`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: no data yet` and `ACL scope distribution: no data yet` (before: ten `0 (0%)` rows); the Experiments tab read `loss next-token per chunk: no data yet` (before: `arm A: no data yet`); **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_082111`; `RUNNING` at t=9 s; the mid-run probe at t=48 s read `next-token loss per chunk: 9 points, last 8.821, min 8.796, max 9.363` and `next-token loss per chunk: 10 points, last 8.658, min 8.658, max 9.363`; `READY` at t=215 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_082111 (6,974 tokens trained before this run)` / `data: input.txt_72666.tokens` / `vocabulary: 11,262 tokens (reused existing)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_090231 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 8.891 (12.83 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 8.713, min 8.289, max 10.012`, and the Training tab read `loss next-token: 32 points, last 8.713, min 8.289, max 10.012`, `loss EMA: 32 points, last 15.477, min 9.976, max 16.862`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 202 (41%), 2 cycles: 77 (15%), 3 cycles: 50 (10%), 4 cycles: 168 (34%)` and `ACL scope distribution: word: 107 (22%), phrase: 173 (35%), sentence: 139 (28%), paragraph: 78 (16%), block: 0 (0%)`; the new #1 history row was `12-28 09:05 · Quick 32 chunks · from proto_1228_082111 (6,974 tokens before)` / `497 tokens · EMA 15.744 · next 9.025 · top-1 3.2% · eval 8.891` / `2.88 tok/s · proto_1228_090231 · loss masked to 11,262 ids · probe 9.172→8.893` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.36 (versionCode 122) with the new #1 history row (the runner prints rows #1–#6 only, not a total count), latest valid checkpoint proto_1228_090231 (7,471 tokens trained) and app locale []; emulator killed, qemu 0. v1.49.35's other results
hold: the six chart descriptions still read real numbers, the Quick run wrote `proto_1228_090231`
(7,471 tokens trained) and the history shows the new #1 row above the rows that were #1–#5 before (the runner prints rows #1–#6 only, not a total count).

Audit fixes after the release (no behaviour change; the APK stays the 592dbb0 build): `ChartText.row` is the one row-text builder (`bars()` joins `row()`), `line()` uses `min()` / `max()` instead of `!!`; `ChartTextTest` 7 tests pass (the 6th also pins `row()` and that `bars()` equals the joined rows), 0 warnings, Kotlin 52 files / 10,424 lines, tests 35 files / 6,277 lines, in the source commit after the release (the release APK was not rebuilt). The docs and the release body now drop the inferred history count and qualify the drawing claim (the Experiments corner title changed).

### 8. What remains unresolved
- TalkBack speech itself was not heard (the accessibility tree is read with `uiautomator dump`).
- The non-finite `not a finite value` text is host-tested only: no NaN result could be placed on
  the AVD.
- The Experiments chart was still read without data (`loss next-token per chunk: no data yet`; no
  recorded experiments on the AVD); a 1-point chart and the accessibility focus order were not seen
  on the device either.
- The v1.49.36 audit's next pass is open: the canvas and the description still disagree on the
  edge states (`BarHistView.onDraw` paints ten `0 (0%)` rows for a zero total and
  `LineChartView.onDraw` has no non-finite guard, while the descriptions read `no data yet` /
  `not a finite value`); `LineChartView.title` is both the drawn corner label and the accessible
  name, and the same series has three names across Dashboard, Experiments and Training; a
  1-point or non-finite result, the Experiments chart with data and a 320dp view of the longer
  title were not seen on the AVD.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3 (the
  declared-tensor list) remain open; arm64 and a physical phone were not tested.
- The earlier queue remains open: routing the 40 direct `String.format(Locale.US, …)` calls
  (`Auto.kt`, `PrototypeCard`, `PrototypeFormat`, `PrototypeHistoryText`, `ExperimentReport`) and
  the two `"%02x".format(it)` calls through `fmtUs`, the six other screens under de-DE, the
  repeated emulator paragraph in the docs, and the v1.49.33 design notes.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), and the remaining not-exercised paths in TESTING.

---

## 2026-12-28 — v1.49.35: screen-reader text for the chart views (ChartText, contentDescription)

### 1. What problem or opportunity was identified
A scan of the views for accessibility found no content description anywhere in the app. Six
custom views draw their content on a canvas: the Dashboard auto-card chart
(`next-token loss per chunk`), the Training charts (`loss next-token`, `loss EMA`) and
histograms (`Recurrent depth distribution`, `ACL scope distribution`), and the Experiments
chart (`arm A`). Canvas text is not in the accessibility tree, so TalkBack read nothing for
any of them: a screen-reader user got no data from the app's visualizations.

### 2. What was investigated
All `: View(` subclasses (`Ui.kt`: `LineChartView`, `BarHistView`), every place they are
created and fed (Dashboard 1, Training 4, Experiments 1), the existing chart text and
rounding (`%.3f` axis labels, `%d (%.0f%%)` histogram rows, `total = sum.coerceAtLeast(1)`,
label index fallback), the `content-desc` attribute in `uiautomator dump` output, and the
KDoc/test conventions for host-testable text helpers (`FmtBytesTest`; `ChartText` sits in
the same package as `fmtUs`). No view in the app set a content description before.

### 3. What changes were implemented
- `ChartText.kt` (new): `object ChartText` with `line(name, series)` → `<name>: no data yet` /
  `<name>: 1 point, 9.081` / `<name>: N points, last X, min Y, max Z` and
  `bars(name, labels, values)` → `<name>: <label>: <count> (<share>%), …`; empty names fall
  back to `Line chart` / `Histogram`; `fmtUs` for all numbers.
- `Ui.kt`: `LineChartView` (`series`, `title`) and `BarHistView` (`values`, `labels`, new
  `title`) refresh `contentDescription` in their setters and in `init`; KDoc updated.
- `TrainingScreen.kt`: the two histograms set `title = "Recurrent depth distribution"` /
  `"ACL scope distribution"`.
- `ChartTextTest.kt` (new, 5 tests).
- `app/build.gradle.kts`: versionCode 121, versionName 1.49.35; `dist/IMA-Trainer-1.49.35.apk`.
- Emulator harness (outside the repo): `emu1535.py` reads `content-desc` via `uiautomator
  dump` (`descs`, `collect_descs`) and prints the descriptions plus an `A11Y_VERDICT` line; a
  failed verdict exits with code 3.

### 4. Which files and components were affected
Kotlin: new `ChartText.kt`; `Ui.kt`, `TrainingScreen.kt`; test `ChartTextTest.kt`;
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.35.apk`; docs. No change in the Rust core, the
engine, the tokenizer, the layout or any stored format (all native libraries byte-identical
to v1.49.34).

### 5. Why the chosen implementation was appropriate
The views own the description, so no screen can forget it, and it is computed from the same
fields the drawing uses (same min/max, same rounding, same fallback label). A pure Kotlin
object keeps the text rules host-testable without Android; `fmtUs` keeps the dot decimal on
every phone language. `contentDescription` is the standard Android hook: TalkBack reads the
node with the chart's bounds, with no new UI, permission or dependency and without touching
the drawing. The emulator check reads the real accessibility tree through `uiautomator
dump`, the same data a screen reader gets.

### 6. What tests or checks were performed
- Host JVM: 284 tests in 35 classes, 0 failed (`PrototypeTextTest` 83, `TokenizeJobTest` 15,
  `PrototypeStoreTest` 13, `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `CoreEvalTest` 7, `ChartTextTest` 5,
  `CoreReportTest` 5, `FmtBytesTest` 5, `DownloadTextTest` 4).
- Build 567: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  3m 3s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0; the first-run
  log is kept as `g1535_first.log`.
- APK: 12,656,133 B (was 12,653,521), SHA-256 `f027aeb461c3fc8ab346252894b20b4d48e1d7c185b229c4da9993c3449b5fc0`, versionCode 121 / 1.49.35,
  minSdk 29, targetSdk 36, cert unchanged; 891 entries; changed vs v1.49.34:
  `AndroidManifest.xml`, `classes.dex` (9,045,324 B, was 9,042,716),
  `assets/dexopt/baseline.prof` (2,446 B, was 2,441), `assets/dexopt/baseline.profm` (228 B,
  new CRC), `META-INF/version-control-info.textproto`; all six `.so` files byte-identical.
- Rust: no Rust file changed (85 tests, last run in v1.49.30); Rust core 8,223 lines.
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.34 with its data): the AVD held v1.49.34 (versionCode 120) and its data (latest valid checkpoint proto_1228_072848, 6,477 tokens trained; 21 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, reused unchanged; app locale []); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` once; **install:** `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=121` / `versionName=1.49.35`; **chart descriptions before a run:** the Dashboard auto card restored the saved result and its chart node read `next-token loss per chunk: 32 points, last 9.164, min 8.256, max 9.604` in the `content-desc` attribute; the Training tab (fresh process) read `loss next-token: no data yet`, `loss EMA: no data yet`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 0 (0%), 2 cycles: 0 (0%), 3 cycles: 0 (0%), 4 cycles: 0 (0%)` and `ACL scope distribution: word: 0 (0%), phrase: 0 (0%), sentence: 0 (0%), paragraph: 0 (0%), block: 0 (0%)`; the Experiments tab read `arm A: no data yet`; **one Quick run:** Start mode `continue from a checkpoint`, `Latest valid: proto_1228_072848`; `RUNNING` at t=3 s; the mid-run probe at t=49 s read `next-token loss per chunk: 13 points, last 9.954, min 8.200, max 9.954`; `READY` at t=195 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_072848 (6,477 tokens trained before this run)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_082111 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.132 (13.17 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`); after READY the Dashboard chart node read `next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075`, and the Training tab read `loss next-token: 32 points, last 9.230, min 8.200, max 10.075`, `loss EMA: 32 points, last 15.292, min 11.738, max 16.447`, `Recurrent depth distribution: fixed/0: 0 (0%), 1 cycle: 193 (39%), 2 cycles: 84 (17%), 3 cycles: 43 (9%), 4 cycles: 177 (36%)` and `ACL scope distribution: word: 178 (36%), phrase: 110 (22%), sentence: 96 (19%), paragraph: 113 (23%), block: 0 (0%)`; the new #1 history row was `12-28 08:24 · Quick 32 chunks · from proto_1228_072848 (6,477 tokens before)` / `497 tokens · EMA 15.360 · next 9.081 · top-1 3.8% · eval 9.132` / `3.00 tok/s · proto_1228_082111 · loss masked to 11,262 ids · probe 9.186→9.109` and #2–#6 are the rows that were #1–#5 before; the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True train_after_lines=True train_after_hists=True exp=True ok=True`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.35 (versionCode 121) with 22 history entries, latest valid checkpoint proto_1228_082111 (6,974 tokens trained) and app locale []; emulator killed, qemu 0.

### 7. Results
v1.49.35 released: commit `f95f366`, tag `v1.49.35`, release id `501123797` (`dist/` APK in
the follow-up commit `7d216da`, as in earlier rounds). The six chart views now set a
`contentDescription` built by `ChartText`; 284 JVM tests in 35 classes pass; build 567 passed
on the first run with 0 warnings. Emulator: the chart nodes carried
`next-token loss per chunk: 32 points, last 9.164, min 8.256, max 9.604` (saved result),
`next-token loss per chunk: 13 points, last 9.954, min 8.200, max 9.954` while RUNNING and
`next-token loss per chunk: 32 points, last 9.230, min 8.200, max 10.075` after READY; the
Training tab read `no data yet` and zero histogram rows before the run and both line
summaries plus the two nonzero histograms after it; Experiments read `arm A: no data yet`;
the runner printed `A11Y_VERDICT dash_after=True dash_mid=True train_before=True
train_after_lines=True train_after_hists=True exp=True ok=True`.

### 8. What remains unresolved
- TalkBack speech itself was not heard: the check reads the accessibility tree (`content-desc`
  via `uiautomator dump`), not audio.
- The chart drawing is unchanged; a chart with exactly 1 point, the Dashboard `no data yet`
  case (the chart is hidden while the card has no series), the Experiments chart with data
  (no recorded experiments on the AVD) and the accessibility focus order were not seen on the
  device; `ChartTextTest` covers `1 point, …` and `no data yet`.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; arm64 and a physical phone were not tested.
- The v1.49.35 audit named these items and they are left for a later round: the histogram row
  text has two owners (`BarHistView.onDraw` and `ChartText.bars` repeat the label fallback, total
  rule and `%d (%.0f%%)`), the histogram headings are written twice in `TrainingScreen.kt`
  (label + title), all-zero histograms announce five `0 (0%)` rows instead of `no data yet`, the
  Experiments chart text names no metric (`arm A: …`), and non-finite series values pass through
  raw. Fixed by the audit pass (no behaviour change; compiled, released APK unchanged): the two
  dead `?: series[0]` fallbacks in `ChartText.line` are gone and `ChartText` has a decision row in
  `RUST_MIGRATION.md` (stays Kotlin).
- The v1.49.34 audit's notes remain open: routing the 40 direct `String.format(Locale.US, …)`
  calls in `Auto.kt`, `PrototypeCard`, `PrototypeFormat`, `PrototypeHistoryText` and
  `ExperimentReport` and the two `"%02x".format(it)` calls through `fmtUs`, the six other
  screens under de-DE, the five-way emulator-paragraph duplication in the docs and the
  v1.49.33 design notes.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), and the remaining not-exercised paths in TESTING.

---

## 2026-12-28 — v1.49.34: every screen number formatted with Locale.US (fmtUs)

### 1. What problem or opportunity was identified
The v1.49.33 audit's remaining notes were design observations with no behavior risk, and the
engine item on the priority list is high risk (needs NDK builds and device measurement). A
review of the screen number formats found a real user-visible defect: `fmtBytes` was aligned
to `Locale.US` in v1.42.1, and the auto card, the report, the run history and the Rust core all
print dot decimals, but 44 other screen `String.format` calls used the default locale. On a
decimal-comma phone the Dashboard, Training, Hardware, Checkpoints, Vocabulary and Settings
screens showed `0,00e+00`, `0,0 s`, `0,000 tok/s` and `5.483`, next to `3.94 tok/s` and
`5,483` from the core on the same screen.

### 2. What was investigated
All `String.format(` calls in `app/src/main/java/com/iqmax/ima/*.kt`, the `SimpleDateFormat`
sites (all pass `Locale.US`), `fmtBytes` and the existing locale tests
(`DownloadTextTest.byteSizesIgnoreTheDefaultLocale`, `PrototypeTextTest.numberFormatsIgnoreTheDefaultLocale`).
On the AVD (API 37) `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` was
tried on the installed v1.49.33 app: `Locale.getDefault()` in the app followed the per-app
locale while the app's own texts stayed English, and the Dashboard `CURRENT SESSION` card read
`0 / ∞ · session 0,0 s`, `0,000 tok/s · 0 ms/token`, `0,00e+00` and `top-1 0,00%` — the
defect, reproduced on the device.

### 3. What changes were implemented
- `Ui.kt`: new `fmtUs(pattern, vararg args): String = String.format(Locale.US, pattern, *args)`
  with a KDoc (one helper for the screen number text); `fmtBytes` calls `fmtUs` for its three
  decimal branches (same output); the `LineChartView` and `BarHistView` labels call `fmtUs`.
- 44 call sites changed from `String.format(` to `fmtUs(`: `DashboardScreen.kt` 9,
  `TrainingScreen.kt` 15, `HardwareScreen.kt` 7, `TrainingService.kt` 5,
  `CheckpointsScreen.kt` 2, `VocabularyScreen.kt` 2, `SettingsScreen.kt` 1, `Ui.kt` 3. No
  `String.format` in `app/src/main` uses the default locale any more.
- `FmtBytesTest.kt`: new `screenNumbersUseTheUsLocale` (5th test, class KDoc updated) sets
  `Locale.GERMANY`, restores the old locale in `finally`, and checks `fmtUs` for `%.2e`,
  `%.1f s`, `%.3f` / `%.0f`, `%,d`, `%.4f`, `%-3d`, `%.1f%%` and `fmtBytes(1_200_000)`.
- `app/build.gradle.kts`: versionCode 120, versionName 1.49.34;
  `dist/IMA-Trainer-1.49.34.apk`.
- Emulator harness (outside the repo): `emu1534.py` adds the L1/L2 locale steps (`set_locale`,
  `restart_app`, `session_rows`, `locale_check`) and a `LOCALE_VERDICT` line; a failed verdict
  exits with code 3.

### 4. Which files and components were affected
Kotlin: `Ui.kt`, `CheckpointsScreen.kt`, `DashboardScreen.kt`, `HardwareScreen.kt`,
`SettingsScreen.kt`, `TrainingScreen.kt`, `TrainingService.kt`, `VocabularyScreen.kt`; test
`FmtBytesTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.34.apk`; docs. No change in the
Rust core, the engine, the tokenizer, the layout or any stored format (all native libraries
byte-identical to v1.49.33).

### 5. Why the chosen implementation was appropriate
One helper makes the rule visible in one place and lets a host test pin it under a foreign
default locale; the call-site change is mechanical, so screen texts stay the same on
dot-decimal phones and match the report and the core on comma-decimal phones. `fmtBytes` has
had the rule since v1.42.1, so routing it through `fmtUs` leaves one formatting path. Stored
values, history and report text are untouched, so no data migration is needed. The per-app
locale on the AVD gives a before/after device check on the same card without changing the
system language.

### 6. What tests or checks were performed
- Host JVM: 279 tests in 34 classes, 0 failed (`PrototypeTextTest` 83, `TokenizeJobTest` 15,
  `PrototypeStoreTest` 13, `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `CoreEvalTest` 7, `FmtBytesTest` 5,
  `CoreReportTest` 5, `DownloadTextTest` 4).
- Build 566: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 49s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0; the first-run
  log is kept as `g1534_first.log`.
- APK: 12,653,521 B (was 12,654,545), SHA-256 `29bf4087e011e4e706786566edbe450c3698b19802ec31de731a02cf0d4b4501`, versionCode 120 / 1.49.34,
  minSdk 29, targetSdk 36, cert unchanged; 891 entries; changed vs v1.49.33:
  `AndroidManifest.xml`, `classes.dex` (9,042,716 B, was 9,043,736), `assets/dexopt/baseline.prof`
  (2,441 B, was 2,445), `META-INF/version-control-info.textproto`; all six `.so` files
  byte-identical.
- Rust: no Rust file changed (85 tests, last run in v1.49.30); Rust core 8,223 lines.
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.33 with its data): the AVD held v1.49.33 (versionCode 119) and its data (latest valid checkpoint proto_1228_062421, 5,980 tokens trained; 20 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 60 s; at cold start the script's launch dialog loop tapped `Close app` once; **L1 (v1.49.33, app locale de-DE):** `cmd locale set-app-locales com.iqmax.ima --user 0 --locales de-DE` gave `Locales for com.iqmax.ima for user 0 are [de-DE]`, the app was force-stopped and restarted, the Dashboard `CURRENT SESSION` card read (9 rows up to `Flip rate / step`) showed the comma decimals — `State idle`, `0 / ∞ · session 0,0 s`, `engram hit 0,0%`, `top-1 0,00% · MTP top-1 0,00%` / `scope 0,0% · boundary 0,0% · conf 0,00`, `0,000 tok/s · 0 ms/token`, `0,00e+00` (`comma decimals = True`); clearing the locale (`--locales ""` → `[]`) and restarting the same app read `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00%`, `0.000 tok/s · 0 ms/token`, `0.00e+00` and `Engine memory 75.9 MB (params 32 MB + optimizer 32 MB + KV 3.0 MB)` (10 rows, `dot decimals = True`); the app's own launch check at that restart found release v1.49.34 (`Last check: 2026-12-28 07:18:53`); the Settings tab (attempt 1) read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.34 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, Check now re-verified the cached APK (5.9 s, same line, `Last check: 2026-12-28 07:21:36`), `adb install -r` printed `Performing Streamed Install` / `Success` and the app read `versionCode=120` / `versionName=1.49.34`; the v1.49.34 launch check (4.7 s) read `Up to date: v1.49.34 (latest release: v1.49.34).` (`Last check: 2026-12-28 07:21:53`), Check now (4.6 s) read it again (`07:23:13`), and the Hardware tab read `ima_core 0.23.0 (Rust)`; **L2 (v1.49.34, app locale de-DE):** after the same locale change and restart the `CURRENT SESSION` card (10 rows) read `0 / ∞ · session 0.0 s`, `engram hit 0.0%`, `top-1 0.00% · MTP top-1 0.00%` / `scope 0.0% · boundary 0.0% · conf 0.00`, `0.000 tok/s · 0 ms/token`, `0.00e+00` and `Engine memory 75.9 MB` (`dot decimals = True`), and the locale was cleared again (`[]`); the runner printed `LOCALE_VERDICT old_de_comma=True old_default_dot=True new_de_dot=True ok=True`; on the Dashboard the history heading was `RUN HISTORY — newest 6 of 20 runs`, the budget spinner was `Quick: 32 chunks × 16 tokens (512 tokens)`, Start mode `continue from a checkpoint` with `Latest valid: proto_1228_062421`; the Quick run went `RUNNING` at t=8 s and `READY` at t=157 s (card: `budget: Quick (32 chunks)` / `start: continued from proto_1228_062421 (5,980 tokens trained before this run)` / `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS)` / `checkpoint: proto_1228_072848 · 64.1 MB · weights 32,000,000 B + manifest ok` / `unseen: NLL 9.076 (13.09 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` / `probe: same 128 tokens at token 6,492: NLL 8.794 before training → 9.119 after (0.325 higher)` / `vs previous Quick run (32 chunks): next-token loss +0.012 · loss EMA +0.177 · top-1 accuracy −2.0% · unseen NLL +0.252 · probe gain −0.399 · speed −0.06 tok/s`); the heading moved to `RUN HISTORY — newest 6 of 21 runs`, the new #1 row was `12-28 07:31 · Quick 32 chunks · from proto_1228_062421 (5,980 tokens before)` / `497 tokens · EMA 15.508 · next 8.867 · top-1 2.4% · eval 9.076` / `3.88 tok/s · proto_1228_072848 · loss masked to 11,262 ids · probe 8.794→9.119`, and #2–#6 are the rows that were #1–#5 before; the report dialog opened after 5 swipes (`Automatic prototype report`, 7,896 chars, 127 lines) with `RUN HISTORY (newest first, 21 runs)` and 21 rows; the Dashboard came back with `Latest valid: proto_1228_072848`; crash buffer 0 lines, FATAL []; the AVD now holds v1.49.34 (versionCode 120) with 21 history entries, latest valid checkpoint proto_1228_072848, history 21 of 32 and app locale []; emulator killed, qemu 0.

### 7. Results
v1.49.34 released: commit `b01dbba`, tag `v1.49.34`, release id `501049593`.
`Ui.fmtUs` is the one helper for the converted screen number text (`Locale.US`); 44 call sites moved to
it, `fmtBytes` and the chart labels included. 279 JVM tests in 34 classes pass; build 566
passed on the first run with 0 warnings. Emulator: on the v1.49.33 app with app locale de-DE
the Dashboard `CURRENT SESSION` card showed the comma decimals (`0,00e+00`, `0,0 s`,
`0,000 tok/s`), the same app under the default locale showed dots, and v1.49.34 under de-DE
showed dots; the update flow, one Quick run and the report passed as in earlier rounds.

### 8. What remains unresolved
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- The emulator locale check reads the Dashboard `CURRENT SESSION` card under app locale de-DE;
  the Training, Hardware, Checkpoints, Vocabulary and Settings screens and the TrainingService
  notification text use the same `fmtUs` helper and are covered by `FmtBytesTest` and the
  call sites, not read on the device under de-DE.
- Forty direct `String.format(Locale.US, ...)` calls remain outside `fmtUs` — `Auto.kt` 8,
  `PrototypeCard.kt` 11, `PrototypeFormat.kt` 10, `PrototypeHistoryText.kt` 10 and
  `ExperimentReport.kt` 1 — and two locale-independent `"%02x".format(it)` calls in
  `StreamIdentity.kt` and `Update.kt`; routing them through `fmtUs` would make it the single
  owner (named by the v1.49.34 audit for a later round).
- The v1.49.33 audit's design notes (PrototypeCard state/cache next to its builders,
  `HISTORY_SHOWN` placement, visibility asymmetry, the `clearCardCache()` wrapper) stay notes;
  the auditor said no further split is worth a pass on its own.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the `Downloading` state, and the remaining not-exercised paths in TESTING.

---

## 2026-12-28 — v1.49.33: PrototypeCard and PrototypeHistoryText split out of PrototypeReport

### 1. What problem or opportunity was identified
The v1.49.32 audit closed with the structural split of `PrototypeReport.kt` as the main open
code item: one 533-line object held the Dashboard card state with its cache, the report
assembly, the detail and sample formatters and the pure history lines. The same audit queue
named a test step (a non-`none` → non-`none` stamp change while the no-result card is cached),
one owner for the stamp blind-spot caveat (the `fileStamp` KDoc, with pointers elsewhere), a
wrapped KDoc on `CardEntry`, a `CardCache` holder and one owner for the no-result detail text,
and a runner change (re-open Settings when the update card is not on screen).

### 2. What was investigated
`PrototypeReport.kt` after v1.49.32 (card state, cache and formatters, report, history text),
its callers in `DashboardScreen.kt`, the `PrototypeReport.` references in
`PrototypeTextTest.kt` (176) and `CoreReportTest.kt` (10), the KDoc mentions in `Auto.kt`,
`PrototypeStore.kt`, `PrototypeFormat.kt` and `CoreNative.kt`, and the runner's `wait_status`
in `emu1532.py`.

### 3. What changes were implemented
- `PrototypeCard.kt` (new, 314 lines, `object PrototypeCard`): `CardState`, `SampleRow`,
  `CheckRow`, `CardEntry` (KDoc wrapped), nested `internal object CardCache { @Volatile var
  entry: CardEntry?; fun clear() }`, `cardFresh`, `clearCardCache`, `cardState(ctx, live)` /
  `cardState(dir, live)`, `NO_RESULT_DETAIL` and private `noneCard(detail, rows, total)`,
  and the builders `readyDetail`, `otherDetail`, `stoppedDetail`, `startLine`, `sampleRows`,
  `sampleMeta`, `sampleSummary`, `checkRows`, `longSampleRow`, `longSampleMeta`,
  `longSampleBlock`, `manualLine`, `boundaryHit`. The no-result text has one owner: the
  no-saved-result branch and the fallback status branch both use `NO_RESULT_DETAIL`.
- `PrototypeHistoryText.kt` (new, 179 lines, `internal object`): `historyHeading`,
  `historyViewKey`, `formatHistory`, `repeatOfNewest`, `sameResult`, `previousLine`,
  `budgetLabel` (plus private `budgetName`, `lossRange`), moved without logic change.
- `PrototypeReport.kt` (533 → 100 lines): only `report(ctx)` and `specSummary(spec)`.
- Callers: `DashboardScreen.kt` uses `PrototypeCard.cardState`, `PrototypeCard.boundaryHit`,
  `PrototypeHistoryText.historyHeading`, `PrototypeHistoryText.historyViewKey`; the KDoc
  pointers and the test headers name the new owners.
- Tests: no new method. `PrototypeTextTest.kt` (1,431 → 1,451 lines) and `CoreReportTest.kt`
  call the new owners; `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` adds a 4th
  stored run while the no-result card is cached (new instance, not same as the 3-run card,
  state `none`, total 4, rows 4, key starting `RUN HISTORY — newest first (4 runs)|`, cached
  again), then saves a ready result (`c`, not same as `e`), deletes `prototype.json` (`d`, equal
  to the 4-run card, same key, cached), closing the non-`none` → non-`none` step.
- `app/build.gradle.kts`: versionCode 119, versionName 1.49.33; `dist/IMA-Trainer-1.49.33.apk`.
- Emulator harness (outside the repo): `wait_status` logs the first screen-text change and, when
  no status line is visible, re-opens Settings (at most 8 times, not in the last 12 s of a wait).

### 4. Which files and components were affected
Kotlin: `PrototypeCard.kt` (new), `PrototypeHistoryText.kt` (new), `PrototypeReport.kt`,
`DashboardScreen.kt` (call sites), KDoc in `Auto.kt`, `PrototypeStore.kt`, `PrototypeFormat.kt`,
`CoreNative.kt`; tests `PrototypeTextTest.kt`, `CoreReportTest.kt`; `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.33.apk`; docs. No change in the Rust core, the engine, the tokenizer, the
UI layout or any stored format (all native libraries byte-identical to v1.49.32).

### 5. Why the chosen implementation was appropriate
The three new owners follow the dependency direction: `PrototypeHistoryText` is pure JSON-to-text
with no Android types; `PrototypeCard` owns the card state, its one-entry cache and the shared
detail builders; `PrototypeReport` keeps only the report assembly and `specSummary`. Moves are
mechanical, so screen texts and stored data are unchanged; the existing 278 tests and the
extended no-result stamp test pin the behavior across the move. The `CardCache` holder makes the
volatile entry and its reset a named part of the card layer, and `NO_RESULT_DETAIL`/`noneCard`
give the no-result text one owner. The runner re-open logic targets the case that lost the
update-card evidence in v1.49.32 without adding delay to the normal path (it runs only when no
status line is on screen).

### 6. What tests or checks were performed
- Host JVM: 278 tests in 34 classes, 0 failed (`PrototypeTextTest` 83, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 13,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 565: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 50s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0; the first-run
  log is kept as `g1533_first.log`.
- APK: 12,654,545 B (was 12,652,325), SHA-256 `3375fa2154efb11ea5c0ee7410088b42832725694bbd50b14a5994548bc0de0c`, versionCode 119 / 1.49.33,
  minSdk 29, targetSdk 36, cert unchanged; 891 entries; changed vs v1.49.32:
  `AndroidManifest.xml`, `classes.dex` (9,043,736 B, was 9,041,516), `assets/dexopt/baseline.prof`
  (2,445 B, was 2,446), `assets/dexopt/baseline.profm` (228 B, was 229),
  `META-INF/version-control-info.textproto`; all six `.so` files byte-identical.
- Rust: no Rust file changed (85 tests, last run in v1.49.30); Rust core 8,223 lines.
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.32 with its data): the AVD held v1.49.32 (versionCode 118) and its data (latest valid checkpoint proto_1228_054726, 5,483 tokens trained; 19 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 60 s; at cold start the script's launch dialog loop tapped `Close app` three times (no `system ui isn't responding` this time); the v1.49.32 Settings tab opened on attempt 1 and its update card already read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.33 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 06:17:34` — the old app's own launch check after boot had found release v1.49.33 and downloaded it before the runner looked (the polls saw `Downloading=False`, Settings re-opened 0 times); Check now re-verified the cached APK (`cachedApkDecision` + core `sha256File`, 5.2 s) and read the same downloaded line with `Last check: 2026-12-28 06:20:05`; `adb install -r` printed `Performing Streamed Install` / `Success` and the installed app read `versionCode=119` / `versionName=1.49.33`; the v1.49.33 launch check (5.3 s) read `Installed: v1.49.33 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.33 (latest release: v1.49.33).` / `Last check: 2026-12-28 06:20:24`, and Check now (4.7 s) read the same with `Last check: 2026-12-28 06:21:42`; the Hardware tab read `ima_core 0.23.0 (Rust)`; on the Dashboard the history heading was `RUN HISTORY — newest 6 of 19 runs` with `Latest valid: proto_1228_054726`, mode `Start: continue from a checkpoint`, budget `Quick: 32 chunks × 16 tokens (512 tokens)`; Start ran to READY in 164 s: checkpoint `proto_1228_062421` (5,980 tokens trained = 5,483 + 497), card `unseen: NLL 8.824 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,995: NLL 8.868 before training → 8.794 after (0.074 lower)`, `vs previous Quick run (32 chunks): next-token loss −0.088 · loss EMA −0.314 · top-1 accuracy +0.8% · unseen NLL +0.164 · probe gain +0.123 · speed +0.26 tok/s`; the heading then read `RUN HISTORY — newest 6 of 20 runs`, #1 `12-28 06:26 · Quick 32 chunks · from proto_1228_054726 (5,483 tokens before)` and #2–#6 the five rows that were #1–#5 before; Report opened after 7 swipes (7,889 chars, 124 lines): `RUN HISTORY (newest first, 20 runs)` with 20 rows — #1 `497 tokens · EMA 15.331 · next 8.856 · top-1 4.4% · eval 8.824` / `3.94 tok/s · proto_1228_062421 · loss masked to 11,262 ids · probe 8.868→8.794`, #20 `12-27 17:10 · Quick 32 chunks · fresh weights` (`proto_1227_170825`); the Dashboard reopened on attempt 1; crash buffer 0, app entries 0, uiautomator crash lines 0, FATAL []; the AVD now holds v1.49.33 (versionCode 119) with 20 history entries and latest valid checkpoint proto_1228_062421; emulator killed, qemu 0.

### 7. Results
v1.49.33 released: commit `abb93f9`, tag `v1.49.33`, release id `500976186`.
`PrototypeReport.kt` went from 533 to 100 lines; `PrototypeCard.kt` (314) and
`PrototypeHistoryText.kt` (179) hold the card state, its cache, the formatters and the history
text. 278 JVM tests in 34 classes pass; build 565 passed on the first run with 0 warnings. On
the AVD the v1.49.32 update card read `Update v1.49.33 is downloaded (12.1 MB, SHA-256
verified). Tap Install update.`; after `adb install -r` the v1.49.33 app read `Up to date:
v1.49.33 (latest release: v1.49.33).` and one Quick run moved the heading from `newest 6 of 19
runs` to `newest 6 of 20 runs` (report: 20 rows).

### 8. What remains unresolved
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- The no-result card with history cannot be produced on the device (private directory, no
  `adb root`, `run-as` refused); host tests with real files cover it.
- The stamp blind spot (an equal-length rewrite of a saved file inside one filesystem timestamp
  tick) stays a KDoc caveat in `PrototypeStore.fileStamp` with a pointer from ARCHITECTURE and
  a pointer in TESTING.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the `Downloading` state, and the remaining not-exercised paths in TESTING.

---

## 2026-12-28 — v1.49.32: the no-result card cached on the CardEntry path

### 1. What problem or opportunity was identified
The v1.49.31 audit (DESIGN 1, QUALITY 1) found that the one card state added in v1.49.31 — the
`NOT RUN YET` card, built when no `prototype.json` is saved — was the only state that bypassed
the card cache: `cardState` returned before the cache check, so on the 1.5 s Dashboard tick it
re-read `prototype_history.json`, formatted six rows and returned a fresh `CardState`, through a
second copy of the history read/format block. The same audit asked for a `historyViewKey`
assertion on the deleted-result card and named two emulator-runner diagnostics (print the
visible screen texts on a status wait timeout; check the installed version after an install).

### 2. What was investigated
`PrototypeReport.cardState(dir)` (the no-result branch, the cache check, the `CardEntry`
publication, `formatHistory` and `historyHeading`/`historyViewKey`), `PrototypeStore.load` and
`loadHistory` (the no-result directory returns an empty history array when no history file
exists; the history stamp is `none`), the card tests in `PrototypeTextTest`, and the runner's
`wait_status` and install steps in `emu1531.py`.

### 3. What changes were implemented
- `PrototypeReport.kt` (533 lines, was 531): `CardEntry(dir, forResult: JSONObject?, stamp,
  value)`; `cardFresh(entry: CardEntry?, r: JSONObject?, dir: String, stamp: String)` =
  `entry != null && entry.forResult === r && entry.dir == dir && entry.stamp == stamp`.
  `cardState(dir)` reads the result, the history stamp and the cache check first, then reads
  the history once, builds the `NOT RUN YET` card as the `r == null` branch (rows, total,
  no-result detail) or the status branches, and publishes `CardEntry(dir.path, r, stamp, cs)`
  for both. The early return and the duplicate history read are removed.
- `PrototypeTextTest.kt` (1,431 lines, was 1,372, 83 tests, +1):
  `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp` adds a `CardEntry` with a null result
  and cases for matching null result, different stamp, different directory, null vs object
  both ways and `null` entry; new `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` (empty
  directory: `NOT RUN YET` card returned as the same instance; a history file with 3 entries:
  new card with 3 rows, total 3, redraw key starting `RUN HISTORY — newest first (3 runs)|`,
  cached; saving a result replaces the entry with a ready card; deleting `prototype.json`
  returns the cached no-result card equal to the earlier one with the same key);
  `cardStateRebuildsWhenTheSavedResultFileChanges` delete path adds the `historyViewKey`
  comparison with the card before the delete and `assertSame(c, cardState(dir))`.
- `app/build.gradle.kts`: versionCode 118, versionName 1.49.32; `dist/IMA-Trainer-1.49.32.apk`.
- Emulator harness (outside the repo): `wait_status` prints the visible screen texts when it
  times out; the runner reads `versionName` before the update flow (expects v1.49.31) and after
  the install (expects v1.49.32 / versionCode 118) and exits with `VERSION_MISMATCH` otherwise;
  the A1 wait grew from 150 s to 240 s; the first full build log is copied aside, not overwritten.

### 4. Which files and components were affected
Kotlin: `PrototypeReport.kt`; test `PrototypeTextTest.kt`; `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.32.apk`; docs. No change in `PrototypeStore.kt`, the Rust core, the
engine, the tokenizer, the UI or any stored format (all native libraries byte-identical to
v1.49.31).

### 5. Why the chosen implementation was appropriate
Making `forResult` nullable lets the no-result card use the same key and the same single
publication path as every other card: the directory, the result object (`null` when none is
saved) and the history stamp. One history read and one build path remain, and the `NOT RUN YET`
state no longer reads or formats the history file on each tick while nothing changes (it still
reads the stamp); when the history
file changes (new stamp) or a result appears or disappears (different result object), the
entry is rebuilt. The new test pins the cache identity, the stamp-driven rebuild and the
saved/deleted round trip, and the delete-path assertions pin the Dashboard redraw key for the
no-result card. The runner diagnostics were added where the v1.49.31 run lost evidence.

### 6. What tests or checks were performed
- Host JVM: 278 tests in 34 classes, 0 failed (`PrototypeTextTest` 83, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 13,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 564: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 35s on the first run, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0; the log is
  kept as `g1532_first.log`.
- APK: 12,652,325 B, SHA-256 `7b8ee6b7cbc8c27307fc0657c800a8920596e76129469b79f5197424ff346838`, versionCode 118 / 1.49.32, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.31; changed vs v1.49.31:
  `AndroidManifest.xml`, `classes.dex` (9,041,516 B, was 9,041,692), `assets/dexopt/baseline.prof`
  (2,446 B, content changed), `META-INF/version-control-info.textproto`; `libima_core.so`,
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.31.
- Rust: no Rust file changed (85 tests, last run in v1.49.30).
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.31 with its data): the AVD held v1.49.31 (versionCode 117) and its data (latest valid checkpoint proto_1228_050730, 4,986 tokens trained; 18 stored runs; data stream input.txt_72666.tokens 480,812 tokens and vocabulary 11,262 tokens, hash 69afe6f26e40, unchanged); boot 72 s; at cold start the script's launch dialog loop tapped `Close app` once and `no_anr` tapped `Close app` for `system ui isn't responding`; the v1.49.31 Settings tab opened on attempt 1 (`settings open on attempt 1`), but the status polls (240 s and 63 s) then found the screen on the Dashboard tab — the new timeout diagnostics printed the visible texts: the 8 tabs, `AUTOMATIC PROTOTYPE (ONE TAP)`, `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: continue from a checkpoint`, `Latest valid: proto_1228_050730`, `Start`, `Stop` — so the v1.49.31 update card and its check/download of v1.49.32 were not read (the crash buffer was cleared again at the start of the resume run, so the pre-install segment has no crash-buffer read); the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); the system restarted the app right after the install (package-update kill, new process at 05:40:22) and its launch check at 05:40:25 read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).`; the first runner then exited on its own post-install version check (it required versionName and versionCode in one line; `version after: ['versionCode=118 minSdk=29 targetSdk=36', 'versionName=1.49.32']` was read correctly), so a resume run checked the installed version and continued; the v1.49.32 Settings tab opened on attempt 1 and read `Installed: v1.49.32 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:40:25`, and Check now at 05:44:50 read `Up to date: v1.49.32 (latest release: v1.49.32).` / `Last check: 2026-12-28 05:44:50`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`; the Dashboard opened on attempt 1 (`[dashboard] open on attempt 1`); before the run it showed Latest valid `proto_1228_050730` (4,986 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 18 runs` with rows #1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` to #6 `12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)`; one continue Quick run reached READY in 171 s (start text: `load proto_1228_050730 (4,986 tokens trained) first, then train the selected budget ...`), the result card showed `checkpoint: proto_1228_054726 · 64.1 MB · weights 32,000,000 B + manifest ok` (5,483 tokens trained after the run), `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.68 tok/s · 4249 ms/chunk · starts at token 4,986 · loss masked to 11,262 of 256,000 ids`, `unseen: NLL 8.660 (12.49 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,498: NLL 8.596 before training → 8.646 after (0.050 higher)` and `vs previous Quick run (32 chunks): next-token loss −0.304 · loss EMA −0.233 · top-1 accuracy +1.8% · unseen NLL +0.191 · probe gain +0.355 · speed +0.12 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 19 runs` with rows #1 `12-28 05:50 · Quick 32 chunks · from proto_1228_050730 (4,986 tokens before)` to #6 `12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)`, and Latest valid `proto_1228_054726`; the report dialog showed 7,434 characters in 121 lines, `RUN HISTORY (newest first, 19 runs)` and all 19 rows (#1 `12-28 05:50 · Quick 32 chunks · from proto_1228_050730 (4,986 tokens before)` / `497 tokens · EMA 15.645 · next 8.944 · top-1 3.6% · eval 8.660` / `3.68 tok/s · proto_1228_054726 · loss masked to 11,262 ids · probe 8.596→8.646`; #19 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825), found after 6 swipes; after closing it the Dashboard opened on attempt 1 again; the crash buffer (cleared at the start of the resume run) at the end held 0 lines; the AVD now holds v1.49.32 (versionCode 118) with 19 history entries and latest valid checkpoint proto_1228_054726; emulator killed, qemu 0.

### 7. Results
v1.49.32 released: commit `a742df7`, tag `v1.49.32`, release id `500916638`. The
`NOT RUN YET` card caches on the same `CardEntry` path with a null result object; one history
read and one build path remain; the delete path checks the history redraw key. 278 JVM tests
in 34 classes (`PrototypeTextTest` 83, `PrototypeStoreTest` 13); build 564 passed on the first
run with 0 warnings.

### 8. What remains unresolved
- The structural split of `PrototypeReport.kt` (533 lines: card-state building, report
  assembly, history formatting and `previousLine` comparison in one object) is still open —
  the refactor the last three audits named.
- The stamp blind-spot caveat (an equal-length rewrite of a saved file inside one filesystem
  timestamp tick is not detected) is still written in the KDoc, ARCHITECTURE and TESTING;
  the v1.49.31 audit asked to keep the full sentence in `fileStamp`'s KDoc only and point to it.
- The no-result card with history cannot be produced on the device (private directory, no
  `adb root`, `run-as` refused); host tests with real files cover it.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the remaining not-exercised paths listed in TESTING.

### 9. v1.49.32 audit follow-up
The round was audited once after release (SPEC 8, DESIGN 7, CORRECTNESS 7, QUALITY 8); the audit
ran `PrototypeTextTest` (83 tests, 0 failed), read the code diff, the build log, the APK digest,
the tag, the release asset and the emulator logs. Fixed in this pass (docs and release body
only; no code change, the APK is unchanged):
- Emulator text: the clause `the crash buffer had no com.iqmax.ima entry` was not supported —
  the first runner exited before the crash-buffer read and the resume run cleared the buffer at
  its start; the text now says the pre-install segment has no crash-buffer read and that the
  final 0-line read is the buffer cleared at the start of the resume run.
- "the ticker re-reads nothing" was too strong: the cached path still calls `PrototypeStore.load`
  and `historyStamp` on each tick; only the history read/format and the `CardState` build are
  skipped. Reworded in the release body, CHANGELOG, README and this log.
- `RUST_MIGRATION.md` "Where the code is (v1.49.32)" table: 10,253 → 10,255 Kotlin lines; 6,084
  → 6,143 test lines, 277 → 278 tests.
- Harness: `emu1532.py` line 303 now checks `versionName` and `versionCode` across the two
  `ver()` lines (the form the resume script already used); the harness text says so.
- Left for v1.49.33, as the audit named: the structural split of `PrototypeReport.kt` (533
  lines: card state and cache vs pure text formatters), one helper for the duplicated no-result
  state and detail literal, a `CardCache` holder instead of the static `cardCache` field, a
  wrapped `CardEntry` KDoc, the stamp blind-spot caveat kept in `fileStamp`'s KDoc only, one
  extra step in `noResultCardIsCachedAndRebuildsWhenTheHistoryChanges` (a non-`none` → non-`none`
  stamp change while the no-result card is cached), and a runner that re-opens the Settings tab
  when the update card is not visible during a status wait (the v1.49.31-app update card went
  unread again).

---

## 2026-12-28 — v1.49.31: history on a no-result card, publish after write, entry-based cardFresh

### 1. What problem or opportunity was identified
The v1.49.30 audit named four follow-ups in the card and result caches. (1) When `prototype.json`
is missing, `cardState` returned `NOT RUN YET` before it read the history, so the Dashboard card
hid stored runs that the report still listed. (2) `persist` ignored a failed write and then
published the new object with the stamp of the old file, so `load` could return an object that
was not on disk. (3) `cardFresh` took six positional arguments that mirrored `CardEntry`'s four
fields in another order; a swapped argument at the call site would compile and silently disable
the cache. (4) `PrototypeStore.cache` was both `@Volatile` and touched only inside
`@Synchronized` methods. The audit also noted that the emulator runner printed no Dashboard
attempt count, that the `cardFresh` test name did not name the directory, and that the
cross-directory test could not tell the pre-fix bug from content (both cards were equal).

### 2. What was investigated
`PrototypeReport.cardState(dir)` (the no-result early return, the cache check, the `CardEntry`
publication), `PrototypeStore.load`/`persist`/`clearCache`, the `ResultEntry` and class KDoc,
`DashboardScreen.refreshAuto` (the history block renders whenever `cs.history` is not empty,
independent of the card state, so rows on a no-result card need no UI change), the card tests
in `PrototypeTextTest`, `PrototypeStoreTest`, and `emu1530.py` (`goto_dashboard`).

### 3. What changes were implemented
- `PrototypeReport.kt` (531 lines, was 521): the no-result branch reads
  `PrototypeStore.loadHistory(dir)` and returns `CardState("none", "NOT RUN YET", 0,
  emptyList(), "No prototype run yet.
Pick a budget, then press Start.", history = histRows,
  historyTotal = hist?.length() ?: 0)` (not cached). `CardEntry` is `internal`.
  `cardFresh(entry: CardEntry?, r: JSONObject, dir: String, stamp: String)` = `entry != null &&
  entry.forResult === r && entry.dir == dir && entry.stamp == stamp`; the cache check calls
  `cardFresh(it, r, dir.path, stamp)`.
- `PrototypeStore.kt` (163 lines, was 158): `persist(dir, jo)` publishes
  `ResultEntry(dir.path, fileStamp(...), jo)` only when `writeText` succeeds; `cache` is a plain
  field (the `@Volatile` is removed) read and written only under the `@Synchronized` methods
  `load`, `persist`, `clearCache`; class and entry KDoc updated.
- `app/build.gradle.kts`: versionCode 117, versionName 1.49.31; `dist/IMA-Trainer-1.49.31.apk`.
- `PrototypeTextTest.kt` (1,372 lines, was 1,346, 82 tests, +0):
  `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` renamed to
  `cardFreshNeedsTheSameResultDirectoryAndHistoryStamp` and rewritten with `CardEntry` objects;
  `cardStateDoesNotCrossDirectories` writes two history files of the same length with the same
  timestamp (equal stamps, different rows: `proto_1228_0400/0401` and `proto_1228_0405/0406`),
  checks that only the directory separates the cards, and re-persists `r` into `b` right before
  `cardState(b)` so the store cache returns the very object `cardA` was built from;
  `cardStateRebuildsWhenTheSavedResultFileChanges` delete path now expects 3 history rows and
  total 3 on the `NOT RUN YET` card, equal to the rows before the delete.
- `PrototypeStoreTest.kt` (235 lines, was 211, 13 tests, +1): new
  `failedPersistKeepsTheCachedResultAndTheFile` (read-only `prototype.json`: the write fails,
  `load` returns the old cached object and the old stamp, the file keeps the old content; after
  the file is writable again, `persist` publishes the new object).
- Emulator harness (outside the repo): `goto_dashboard` prints `[dashboard] open on attempt N`.

### 4. Which files and components were affected
Kotlin: `PrototypeStore.kt`, `PrototypeReport.kt`; tests `PrototypeTextTest.kt`,
`PrototypeStoreTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.31.apk`; docs. No Rust,
engine, tokenizer, storage, UI or format change (all native libraries byte-identical to
v1.49.30); `DashboardScreen.kt` needed no change because its history block follows `cs.history`.

### 5. Why the chosen implementation was appropriate
Reading the history before the no-result return makes the card and the report tell the same
story from the same stored file, whatever happened to `prototype.json`; the card stays uncached
in that branch because there is no result object to key a `CardEntry` on, and building six
rows from a small JSON array on the 1.5 s tick costs nothing. Publishing only after a
successful write makes the cache agree with the disk in both cases: on failure the previous
entry is still the file's content, or the cache is for another directory and `load` reads the
file. Passing the `CardEntry` itself removes the six-argument order trap at the one call site
and lets the test build entries directly. Keeping one `@Synchronized` monitor and dropping
`@Volatile` leaves one visibility mechanism for `cache`. The same-length, same-timestamp history
files make the directory key the only difference between the two cards, so the test fails
without it for the right reason.

### 6. What tests or checks were performed
- Host JVM: 277 tests in 34 classes, 0 failed (`PrototypeTextTest` 82, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 13,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- First full run of build 563: the new `cardStateDoesNotCrossDirectories` failed at
  `assertSame(r, PrototypeStore.load(b))` because `cardState(a)` had replaced the single-entry
  store cache with `a`'s freshly read object; the test was wrong, not the code. Fixed by calling
  `PrototypeStore.persist(b, r)` again right before `cardState(b)`. The two changed classes then
  passed (`BUILD SUCCESSFUL in 55s`).
- Final full build 563: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 45s (incremental, 69 tasks up-to-date), EXIT=0. The log of the first full run,
  which compiled all the code, was overwritten by this incremental run, so the Kotlin warning
  count of build 563 is not recorded.
- APK: 12,652,501 B, SHA-256 `bea2031cd2d663cf8f06a872b6f42d9d491a4db75fe9fae52bff78a3ce72348b`, versionCode 117 / 1.49.31, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.30; changed vs v1.49.30:
  `AndroidManifest.xml`, `classes.dex` (9,041,692 B, was 9,041,664), `assets/dexopt/baseline.prof`
  (2,446 B, content changed), `META-INF/version-control-info.textproto`; `libima_core.so`,
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.30.
- Rust: no Rust file changed (85 tests, last run in v1.49.30).
- Emulator (main AVD `ima_test`, API 37, x86_64; the AVD had v1.49.30 with its data): the AVD held v1.49.30 (versionCode 116) and its data (latest valid checkpoint proto_1228_042307, 4,489 tokens trained; 17 stored runs; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens (hash 69afe6f26e40) recorded in the v1.49.28 run, unchanged); boot 88 s; at cold start the script's launch dialog loop tapped `Close app` once (after two `launch:` lines; the log does not record the process name); the v1.49.30 Settings tab opened on attempt 1 (`settings open on attempt 1`), but after the tap its update card showed none of the status texts for about 218 s (`Check now` not found; the crash buffer holds 2 uiautomator dump crashes at 05:03:15 and 05:03:21 and no `com.iqmax.ima` entry, so the reason is not established), so the runner installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`); afterwards `versionCode=117 minSdk=29 targetSdk=36`, `versionName=1.49.31`; the v1.49.31 Settings tab opened on attempt 1 as well; the launch check at 05:03:39 read `Installed: v1.49.31 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.31 (latest release: v1.49.31).` / `Last check: 2026-12-28 05:03:39`, Check now at 05:04:56 read `Up to date: v1.49.31 (latest release: v1.49.31).` / `Last check: 2026-12-28 05:04:56`; in a retry, which first tried `adb install -r -d` with the v1.49.30 APK and did not downgrade the non-debuggable app (version stayed 117), the Settings tab opened on attempt 1 again and Check now at 05:15:34 and the launch check at 05:15:56 read `Up to date: v1.49.31`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`; the Dashboard opened on attempt 1 (`[dashboard] open on attempt 1`); before the run it showed Latest valid `proto_1228_042307` (4,489 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 17 runs` with rows #1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` to #6 `12-28 00:51`; one continue Quick run reached READY in 173 s (start text: `load proto_1228_042307 (4,489 tokens trained) ... from token 4,489`), the result card showed checkpoint `proto_1228_050730` (64.1 MB, weights 32,000,000 B + manifest ok; 4,986 tokens trained), `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.56 tok/s · 4394 ms/chunk · starts at token 4,489 · loss masked to 11,262 of 256,000 ids`, `unseen: NLL 8.469 (12.22 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 5,001: NLL 8.173 before training → 8.578 after (0.405 higher)` and `vs previous Quick run (32 chunks): next-token loss +0.003 · loss EMA −0.007 · top-1 accuracy −0.4% · unseen NLL +0.382 · probe gain −0.828 · speed −0.54 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 18 runs` with rows #1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` and Latest valid `proto_1228_050730`; the report dialog showed 7,409 characters in 118 lines, `RUN HISTORY (newest first, 18 runs)` and 18 rows (#1 `12-28 05:10 · Quick 32 chunks · from proto_1228_042307 (4,489 tokens before)` / `497 tokens · EMA 15.879 · next 9.248 · top-1 1.8% · eval 8.469` / `3.56 tok/s · proto_1228_050730 · loss masked to 11,262 ids · probe 8.173→8.578`; #18 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825), found after 6 swipes; after closing it the Dashboard opened on attempt 1 again; the crash buffer at the end held 113 lines, 0 from `com.iqmax.ima`, 12 uiautomator lines (two uiautomator dump processes crashed at 05:03:15 and 05:03:21); the AVD now holds v1.49.31 (versionCode 117) with 18 history entries and latest valid checkpoint proto_1228_050730; emulator killed, qemu 0.

### 7. Results
v1.49.31 released: commit `f954a58`, tag `v1.49.31`, release id `500875644`. A card with
no saved result lists the stored history rows and count; `persist` publishes only after a
successful write; `cardFresh` takes the `CardEntry`; the store cache keeps one monitor. 277 JVM
tests in 34 classes (`PrototypeTextTest` 82, `PrototypeStoreTest` 13).

### 8. What remains unresolved
- The no-result card with history could not be produced on the device: it needs a deleted or
  failed-save `prototype.json` inside the app's private directory, and the AVD image is
  `google_apis_playstore` (no `adb root`) with a non-debuggable release app (`run-as` refused,
  the log records the probe). Host tests with real files cover it; the Dashboard history block is
  unchanged UI code that already renders any non-empty `cs.history`.
- The structural refactor of `PrototypeReport.kt` (521 → 531 lines: card-state building, report
  assembly, history formatting and `previousLine` in one object) is still open; the audit called
  it the one refactor that would pay off.
- An equal-length rewrite of either saved file inside one filesystem timestamp tick is not
  detected by the stamp (named in the KDoc).
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the remaining not-exercised paths listed in TESTING.

---

## 2026-12-28 — v1.49.30: directory-aware card cache, one immutable result cache entry

### 1. What problem or opportunity was identified
The v1.49.29 audit named two code gaps and two test gaps behind the new cache layer. (1)
`CardEntry` had no directory key: `PrototypeStore`'s cache keyed on `dir.path`, but the card
cache keyed on the saved result object and the history stamp only, so the same `JSONObject`
persisted in two directories with the same (empty) history stamp could return the other
directory's card. (2) `PrototypeStore` still published its cache through three separate
`@Volatile` fields (`cachedDir`, `cachedStamp`, `cachedResult`) — the pattern the audit
criticised in `PrototypeReport` one round earlier. (3) No host test covered the cross-directory
card case, and the card-level delete path (`prototype.json` removed → `NOT RUN YET`) was only
tested at `PrototypeStore` level. The audit also queued the `am start` change in the emulator
runner.

### 2. What was investigated
`PrototypeStore.kt` (the three cache fields, `load(dir)`, `persist(dir, jo)`, `clearCache()`,
the reentrant `fileStamp` calls), `PrototypeReport.kt` (`CardEntry`, `cardFresh`, `cardState(dir)`,
the no-result early return `NOT RUN YET` that carries no history rows), the existing
`PrototypeTextTest` card tests (`cardFreshNeedsTheSameResultAndTheSameHistoryStamp`,
`cardStateRebuildsWhenOnlyTheHistoryFileChanges`, `cardStateRebuildsWhenTheSavedResultFileChanges`),
`PrototypeStoreTest.cacheDoesNotLeakAcrossDirectories`, and the v1.49.29 emulator log (the first
Settings attempt read the open shade and attempts 2–6 read Settings' Safety Center page).

### 3. What changes were implemented
- `PrototypeStore.kt` (158 lines, was 166): `private class ResultEntry(val dir: String, val
  stamp: String, val value: JSONObject)` + one `@Volatile private var cache: ResultEntry?`;
  `load(dir)` returns `entry.value` only when `entry.dir == dir.path && entry.stamp == stamp`,
  clears the cache when the file of the cached directory is missing, publishes
  `ResultEntry(dir.path, stamp, fixed)`; `persist(dir, jo)` writes first, then publishes
  `ResultEntry(dir.path, fileStamp(...), jo)`; `clearCache()` is one assignment `cache = null`.
- `PrototypeReport.kt` (521 lines, was 519): `CardEntry(val dir: String, val forResult:
  JSONObject, val stamp: String, val value: CardState)`; `cardFresh(cachedFor: JSONObject?,
  cachedDir: String, cachedStamp: String, r: JSONObject, dir: String, stamp: String)` =
  `cachedFor === r && cachedDir == dir && cachedStamp == stamp`; `cardState(dir)` passes
  `it.dir` and `dir.path` and publishes `CardEntry(dir.path, r, stamp, cs)`.
- `app/build.gradle.kts`: versionCode 116, versionName 1.49.30; `dist/IMA-Trainer-1.49.30.apk`.
- `PrototypeTextTest.kt` (1,346 lines, was 1,298): +1 test `cardStateDoesNotCrossDirectories`
  (two temporary directories and the real core: the same result object persisted in both, both
  history stamps `none`; `cardState(b)` returns a new card, not the cached card of `a`, cached
  for `b`; switching back rebuilds `a`'s card with equal content);
  `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` now also checks a different directory;
  `cardStateRebuildsWhenTheSavedResultFileChanges` now ends with the delete path (`load` is
  `null`, the card is `NOT RUN YET` with the exact no-result detail and no history rows, the
  history file still holds 3 entries); new import `assertNotSame`. 81 → 82 tests.
- Emulator harness (outside the repo): `goto_settings` and `goto_dashboard` of the runner now
  start each attempt with `am start -n com.iqmax.ima/.MainActivity` before `cmd statusbar
  collapse`; in this run the Settings tab opened on attempt 1 for both app versions and the
  Dashboard opened (`goto_dashboard` returned True) without host help.

### 4. Which files and components were affected
Kotlin: `PrototypeStore.kt`, `PrototypeReport.kt`; test `PrototypeTextTest.kt`;
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.30.apk`; docs. No Rust, engine, tokenizer,
storage or format change (all native libraries byte-identical to v1.49.29).

### 5. Why the chosen implementation was appropriate
The card cache had the same inputs as the result cache except the directory; carrying
`dir.path` makes the two keys symmetric and closes the one way a card could come from another
directory. Publishing the result cache as one immutable `ResultEntry` through one `@Volatile`
field gives the same single-publication pattern as `CardEntry`; `load`, `persist` and
`clearCache` stay `@Synchronized`, so the entry is written and read as one unit and
`fileStamp` stays the one definition of the stamp. The new tests exercise the exact scenario
behind the gap: the same object in two directories with empty history stamps returned `a`'s
cached card without the directory key; the delete path checks the no-result card text and
that the history file is not touched. The harness change uses the same `am start` command
that recovered the v1.49.29 run at the start of each Settings / Dashboard attempt, so the
runner no longer depends on a host-side step.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed (no
  Rust file changed; `libima_core.so` unchanged: arm64-v8a 782,712 B `39cf78a7…`, x86_64
  879,656 B `97842837…`, 104 exports each).
- Host JVM: 276 tests in 34 classes, 0 failed (`PrototypeTextTest` 82, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 12,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 562: `./gradlew --no-daemon testDebugUnitTest assembleRelease`. BUILD SUCCESSFUL in
  2m 11s, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0.
- APK: 12,652,473 B, SHA-256 `010bb3566f358a14da8312296c587c3030fcda85755ddab4f9796617b2e29fd5`, versionCode 116 / 1.49.30, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.29; `AndroidManifest.xml`,
  `classes.dex` (9,041,664 B, was 9,040,728), `assets/dexopt/baseline.prof` (2,446 B, was
  2,441), `assets/dexopt/baseline.profm`, `META-INF/version-control-info.textproto` differ;
  `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.29.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.29 with its data): the AVD held v1.49.29 (versionCode 115) and its data (latest valid checkpoint proto_1228_034721, 3,992 tokens trained; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens recorded in the v1.49.28 run, unchanged); boot 64 s; at cold start the script's launch dialog loop tapped `Close app` on a dialog three times (twice after the first `am start`, once after the second; the log does not record the process name); with the new `am start` at the start of each Settings attempt the v1.49.29 Settings tab opened on attempt 1; it read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.30 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 04:16:45` (the first read after this already showed the ready text, so the `Downloading` state was not observed and the notification text was not read), Check now at 04:18:58 read the cached `Update v1.49.30 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=116 minSdk=29 targetSdk=36`, `versionName=1.49.30`; the Settings tab of v1.49.30 opened on attempt 1 as well; the launch check at 04:19:15 and Check now at 04:20:33 read `Installed: v1.49.30 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.30 (latest release: v1.49.30).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private `prototype.json`; the Dashboard before the run showed Latest valid `proto_1228_034721` (3,992 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 16 runs` with rows #1 `12-28 03:50 · Quick 32 chunks · from proto_1228_030757 (3,495 tokens before)` to #6 `12-28 00:45 · Quick 32 chunks · from proto_1227_234107 (1,010 tokens before)`; one continue Quick run then reached READY in 149 s (start text named `load proto_1228_034721 (3,992 tokens trained)`), the result card showed checkpoint `proto_1228_042307` (64.1 MB, weights 32,000,000 B + manifest ok; 4,489 tokens trained), `unseen: NLL 8.086 (11.67 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 4,504: NLL 8.577 before training → 8.154 after (0.423 lower)` and `vs previous Quick run (32 chunks): next-token loss +0.326 · loss EMA +0.306 · top-1 accuracy −0.2% · unseen NLL −0.522 · probe gain +0.190 · speed +0.66 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 17 runs` with rows #1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` to #6 `12-28 00:51`, Latest valid `proto_1228_042307`; the report dialog showed 6,871 characters in 115 lines, `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 4.10 tok/s · 3811 ms/chunk · starts at token 3,992 · loss masked to 11,262 of 256,000 ids`, `RUN HISTORY (newest first, 17 runs)` and 17 rows (#1 `12-28 04:25 · Quick 32 chunks · from proto_1228_034721 (3,992 tokens before)` / `497 tokens · EMA 15.886 · next 9.245 · top-1 2.2% · eval 8.086` / `4.10 tok/s · proto_1228_042307 · loss masked to 11,262 ids · probe 8.577→8.154`; #17 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825); the crash buffer was empty at the end of the run; the AVD now holds v1.49.30 (versionCode 116) with 17 history entries and latest valid checkpoint proto_1228_042307; emulator killed, qemu 0.

### 7. Results
v1.49.30 released: commit `15fe76d`, tag `v1.49.30`, release id `500827096`. The
card cache is directory-aware, the result cache is one immutable `ResultEntry`; tests cover the
cross-directory card and the deleted `prototype.json` card; the runner opened Settings on
attempt 1 for both app versions; `PrototypeTextTest` has 82 tests; 276 JVM tests in 34 classes.

### 8. What remains unresolved
- The external rewrite of `prototype.json` was not run on the device: the AVD image is
  `google_apis_playstore` (no `adb root`) and the release app is not debuggable (`run-as` is
  refused; the log records the probe), so the runner cannot write the app's private files.
  The path is covered by the host tests with real files and the real core.
- An equal-length rewrite of either saved file inside one filesystem timestamp tick is not
  detected by the stamp (named in the KDoc).
- When `prototype.json` is missing, `cardState` returns the `NOT RUN YET` card with no history
  rows even when the history file holds entries (the early return before the cache; the report
  still lists the history). The behaviour is now pinned by a host test; whether such a card
  should show the stored history rows is a design question for a later pass.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the ANR dialog's process name and the remaining not-exercised paths
  listed in TESTING were not exercised.

---

## 2026-12-28 — v1.49.29: stamp the result cache, one immutable card-cache entry

### 1. What problem or opportunity was identified
The v1.49.28 audit queued three items behind the history stamp. (1) The `prototype.json` cache
in `PrototypeStore.load`/`persist` was keyed on the directory path only, so an external
rewrite of the saved result was never read again in the same process — the same class of gap
that the history stamp closed for the card. (2) The card cache was three separate `@Volatile`
fields (`cardCacheFor`, `cardCacheStamp`, `cardCacheValue`), so a concurrent reader could see
a torn result/stamp pair. (3) The static caches were not reset in test teardown, so a
temporary directory could stay cached after a test class finished.

### 2. What was investigated
`PrototypeStore.kt` (`cachedDir`/`cachedResult`, `load(dir)`, `persist(dir, jo)`,
`loadHistory`, `historyStamp(ctx/dir)`, the private read helpers), `PrototypeReport.kt` (the
three cache fields, `cardFresh`, `cardState(ctx)`/`cardState(dir, live)`, the
`historyStamp` call), the `@After` hooks of `PrototypeStoreTest` (`removeDirs`) and
`PrototypeTextTest` (`restoreDefaults`), and the v1.49.28 audit notes.

### 3. What changes were implemented
- `PrototypeStore.kt` (166 lines, was 138): shared synchronized `fileStamp(dir, name)`
  (`none` when the file does not exist, else `lastModified:length`); `historyStamp(dir)`
  delegates to it. `load(dir)` computes the stamp of `prototype.json` first and returns the
  cached result only when directory path, stamp and result all match; on a missing file with
  this directory cached it calls `clearCache()` and returns `null`; it stores the stamp with
  the result. `persist(dir, jo)` writes first, then stores result and stamp. `clearCache()`
  resets the three fields. KDoc names the blind spot (an equal-length rewrite inside one
  filesystem timestamp tick is not detected).
- `PrototypeReport.kt` (519 lines, was 517): `private class CardEntry(val forResult:
  JSONObject, val stamp: String, val value: CardState)` and one `@Volatile private var
  cardCache: CardEntry?` replace the three fields; `cardFresh(cachedFor: JSONObject?,
  cachedStamp: String, r: JSONObject, stamp: String)`; `cardState(dir)` reads the entry once,
  returns `cached.value` when fresh, else publishes a new entry; `clearCardCache()`.
- `PrototypeTextTest.kt` (1,298 lines, was 1,263): +1 test
  `cardStateRebuildsWhenTheSavedResultFileChanges` (ready result + 3-entry history → ready,
  total 3, rows 3; external rewrite of `prototype.json` to stopped → state stopped, badge
  STOPPED, the same history rows and redraw key; the next call returns the same card
  instance); `restoreDefaults()` now calls `PrototypeReport.clearCardCache()` and
  `PrototypeStore.clearCache()`. 80 → 81 tests.
- `PrototypeStoreTest.kt` (211 lines, was 180): +1 test
  `resultCacheRereadsAnExternallyChangedResultFile` (`fileStamp` `none` before the file
  exists; stopped file → cache hit returns the same object; rewritten ready+trainedTokens file
  → new object and a different stamp; `persist` → same object; external error file → read;
  deleted file → `null`; a new file → read); `removeDirs()` now calls
  `PrototypeStore.clearCache()`. 11 → 12 tests.
- `app/build.gradle.kts`: versionCode 115, versionName 1.49.29; `dist/IMA-Trainer-1.49.29.apk`.
- Emulator harness (outside the repo): `goto_settings` and `goto_dashboard` of the runner
  start with `cmd statusbar collapse`. In the run the first Settings attempt still found the open
  shade (`tab=False`, no tab tap), the dialog loop then closed a `system ui isn't responding`
  dialog with `Close app`, and attempts 2–6 read Settings' Safety Center page (the log does not
  record what opened it; a host `dumpsys window` check named `Settings$SafetyCenterActivity`).
  I brought the app to the front with `am start -n com.iqmax.ima/.MainActivity` from the host;
  the Settings tab opened on attempt 7.

### 4. Which files and components were affected
Kotlin: `PrototypeStore.kt`, `PrototypeReport.kt`; tests `PrototypeTextTest.kt`,
`PrototypeStoreTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.29.apk`; docs. No
Rust, engine, tokenizer, storage or format change (all native libraries byte-identical to
v1.49.28).

### 5. Why the chosen implementation was appropriate
One `stat` per `load` is cheap and matches the history stamp the card cache already uses; one
shared `fileStamp(dir, name)` keeps both caches consistent with a single definition. The
cache fields in both stores are written and read as one unit: `PrototypeStore` holds its lock
in `load`, `persist` and `clearCache`, and `PrototypeReport` publishes one immutable
`CardEntry` through one `@Volatile` field, so a reader never sees a new result with an old
stamp (or the reverse). `persist` writes the file before it stores the stamp, so the cached
stamp always describes the file on disk. The `clearCache`/`clearCardCache` helpers are
internal and test-only, so test teardown is deterministic without changing any public API.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed (no
  Rust file changed; `libima_core.so` unchanged: arm64-v8a 782,712 B `39cf78a7…`, x86_64
  879,656 B `97842837…`, 104 exports each).
- Host JVM: 275 tests in 34 classes, 0 failed (`PrototypeTextTest` 81, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 12,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 561: `./gradlew --no-daemon testDebugUnitTest assembleRelease`. BUILD SUCCESSFUL in
  2m 6s, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0.
- APK: 12,651,533 B, SHA-256 `3692f8c2e19b37dd4ad802065c96a4ecfa790a33b67f705b8e36f98760d4862c`, versionCode 115 / 1.49.29, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.28; `AndroidManifest.xml`,
  `classes.dex` (9,040,728 B, was 9,039,404), `assets/dexopt/baseline.prof` (2,441 B, was
  2,458), `assets/dexopt/baseline.profm`, `META-INF/version-control-info.textproto` differ;
  `libima_core.so`, `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.28.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.28 with its data): the AVD held v1.49.28 (versionCode 114) and its data (latest valid checkpoint proto_1228_030757, 3,495 tokens trained; the data stream input.txt_72666.tokens 480,812 tokens and the vocabulary 11,262 tokens recorded in the v1.49.28 run, unchanged); boot 76 s; at cold start the script's launch dialog loop tapped `Close app` once on a dialog (the log does not record the process name); the notification shade was open on the first Settings attempt (`tab=False`; the runner read `Display brightness`, `Wi-Fi`, …; the update notification text itself was not read this time and the script tapped no tab), then the runner's dialog loop closed a `system ui isn't responding` dialog with `Close app`, and attempts 2–6 read Settings' Safety Center page (`Device may be at risk` / `See alerts` / `Device unlock` / `Set a screen lock`; the log does not record what opened it — a host `dumpsys window` check named `com.android.settings/.Settings$SafetyCenterActivity`); the runner was then given `adb shell am start -n com.iqmax.ima/.MainActivity` (`Activity not started, its current task has been brought to the front`) from the host, and the app's Settings tab opened on attempt 7; the v1.49.28 Settings tab then read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.29 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:37:35` (the first read after this already showed the ready text, so the `Downloading` state was not observed), Check now at 03:43:07 read the cached `Update v1.49.29 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=115 minSdk=29 targetSdk=36`, `versionName=1.49.29`; the v1.49.29 launch check at 03:43:30 and Check now at 03:44:42 read `Installed: v1.49.29 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.29 (latest release: v1.49.29).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private `prototype.json`; the Dashboard before the run showed Latest valid `proto_1228_030757` (3,495 tokens trained), budget `Quick: 32 chunks × 16 tokens (512 tokens)` and heading `RUN HISTORY — newest 6 of 15 runs` with rows #1 `12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` to #6 `12-27 23:43 · Quick 32 chunks · from proto_1227_233203 (512 tokens before)`; one continue Quick run then reached READY in 175 s (start text named `load proto_1228_030757 (3,495 tokens trained)`), the result card showed checkpoint `proto_1228_034721` (3,992 tokens trained), `unseen: NLL 8.608 (12.42 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, `probe: same 128 tokens at token 4,007: NLL 8.852 before training → 8.619 after (0.233 lower)` and `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA −0.062 · top-1 accuracy −1.6% · unseen NLL −0.219 · probe gain +0.314 · speed −0.15 tok/s`; the Dashboard after the run showed heading `RUN HISTORY — newest 6 of 16 runs` with rows #1 `12-28 03:50 · Quick 32 chunks · from proto_1228_030757 (3,495 tokens before)`, #2 `12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` to #6 `12-28 00:45`; the report dialog showed 6,801 characters in 112 lines, `training: 32 chunks · 497 tokens of max 512 (chunks stop at EOS) · 3.44 tok/s · 4555 ms/chunk · starts at token 3,495 · loss masked to 11,262 of 256,000 ids`, `RUN HISTORY (newest first, 16 runs)` and 16 rows (#16 `12-27 17:10 · Quick 32 chunks · fresh weights`, checkpoint proto_1227_170825); the crash buffer was empty at the end of the run; the AVD now holds v1.49.29 (versionCode 115) with 16 history entries and latest valid checkpoint proto_1228_034721; emulator killed, qemu 0.

### 7. Results
v1.49.29 released: commit `8df4313`, tag `v1.49.29`, release id `500774041`. The
result cache keys on the directory and the stamp of `prototype.json`; the card cache is one
immutable `CardEntry`; both test classes reset the static caches in teardown; `PrototypeTextTest`
has 81 tests, `PrototypeStoreTest` 12; 275 JVM tests in 34 classes.

### 8. What remains unresolved
- The external rewrite of `prototype.json` was not run on the device: the AVD image is
  `google_apis_playstore` (no `adb root`) and the release app is not debuggable (`run-as` is
  refused; the log records the probe), so the runner cannot write the app's private files.
  The path is covered by the host tests with real files and the real core; the device run
  shows the normal flow (heading before and after a Quick run).
- Emulator harness: the first Settings attempt found the open shade (`tab=False`), attempts
  2–6 then read Settings' Safety Center page (not opened by any logged tap), and the run needed
  a host-side `am start` to bring the app back. The next harness change is to start each
  Settings / Dashboard attempt with `am start` (or check the focused package), so the runner
  recovers by itself.
- An equal-length rewrite of either saved file inside one filesystem timestamp tick is not
  detected by the stamp (named in the KDoc).
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the ANR dialog's process name and the remaining not-exercised paths
  listed in TESTING were not exercised.

---

## 2026-12-28 — v1.49.28: key the card cache on the history-file stamp

### 1. What problem or opportunity was identified
The v1.49.27 audit named one gap behind the redraw-key change: `cardState()` caches its
`CardState` on the saved result object (`cardCacheFor === r`), and `PrototypeStore.load` caches
the result per directory, so a change of `prototype_history.json` alone (an external trim that
keeps the same six shown rows) never rebuilds the card state: the heading and the stored count
stay old, and the new `historyViewKey` never sees a new heading. The audit queued a
history-file stamp in the card cache key, with a host test that a changed stamp gives fresh
rows and `historyTotal`.

### 2. What was investigated
`PrototypeStore.kt` (the `prototype.json` cache in `load`/`persist`, `loadHistory`, the file
names), `PrototypeReport.kt` (`cardCacheFor`/`cardCacheValue`, `cardState`, the helpers it
calls: `formatHistory`, `readyDetail`, `sampleRows`, `sampleSummary`, `checkRows`,
`longSampleRow` — all pure or core JNI, none needs an Android `Context`), `Engine.logsDir()`
(`filesDir/experiments`), `AutoPrototype.running` (false on the host), the test setup
(`buildCoreHost`: host JVM tests load the real Rust core through JNI) and the AVD (image
`google_apis_playstore`: no `adb root`; the release app is not debuggable: no `run-as`).

### 3. What changes were implemented
- `PrototypeStore.kt` (138 lines, was 125): `historyStamp(ctx: Context)` and the synchronized
  `historyStamp(dir: File)`: `none` when `prototype_history.json` does not exist, else
  `lastModified:length`. Class KDoc names the stamp.
- `PrototypeReport.kt` (517 lines, was 500): `import java.io.File`; `cardCacheStamp: String`;
  pure `cardFresh(cachedFor: Any?, cachedStamp: String, r: Any, stamp: String)` =
  `cachedFor === r && cachedStamp == stamp`; `cardState(ctx, live)` delegates to the internal
  `cardState(dir: File, live)`; the stamp is read after `load(dir)` and before `loadHistory`,
  checked with `cardFresh`, and stored with the card.
- `PrototypeTextTest.kt` (1,263 lines, was 1,205): +2 tests:
  `cardFreshNeedsTheSameResultAndTheSameHistoryStamp` (same object and stamp → fresh; other
  stamp, `none` ↔ stamp, other object, null cache → not fresh) and
  `cardStateRebuildsWhenOnlyTheHistoryFileChanges` (real temp directory, real JNI core:
  a ready result plus 13 history entries → `historyTotal` 13, 6 rows, heading `RUN HISTORY —
  newest 6 of 13 runs`; a second call returns the same card instance; rewriting the history
  file with its first 7 entries → same 6 rows, `historyTotal` 7, heading `RUN HISTORY — newest
  6 of 7 runs`, different `historyViewKey`; deleting the file → the history is seeded from the
  saved result: 1 run, `RUN HISTORY — newest first (1 run)`); new imports `assertSame`,
  `java.io.File`, `java.nio.file.Files`. 78 → 80 tests.
- `PrototypeStoreTest.kt` (180 lines, was 159): +1 test `historyStampFollowsTheHistoryFile`
  (`none` before the file exists; `lastModified:length` with the length of the file after
  writes of different sizes; distinct stamps; `none` after delete); new import
  `assertNotEquals`. 10 → 11 tests.
- `app/build.gradle.kts`: versionCode 114, versionName 1.49.28; `dist/IMA-Trainer-1.49.28.apk`.

### 4. Which files and components were affected
Kotlin: `PrototypeStore.kt`, `PrototypeReport.kt`; tests `PrototypeTextTest.kt`,
`PrototypeStoreTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.28.apk`; docs. No Rust,
engine, tokenizer, storage or format change (all native libraries byte-identical to v1.49.27).

### 5. Why the chosen implementation was appropriate
The card cache had one owner for the saved result; the history file had none. A stamp of the
file itself (`lastModified` + length) is the smallest value that changes on every write, trim
or delete without reading the file: the ticker already calls `cardState` every 1.5 s, so one
`stat` per tick adds no visible work and keeps the string compare cheap. Reading the stamp
before `loadHistory` makes a concurrent write cost one extra rebuild, not a stale card.
`cardFresh` as a pure function and the `File` form of `cardState` let the host JVM test the
real path with the real core, without an Android `Context` or a new dependency.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed (no
  Rust file changed; `libima_core.so` unchanged: arm64-v8a 782,712 B `39cf78a7…`, x86_64
  879,656 B `97842837…`, 104 exports each).
- Host JVM: 273 tests in 34 classes, 0 failed (`PrototypeTextTest` 80, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 11,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 560: `./gradlew --no-daemon testDebugUnitTest assembleRelease`. First run: BUILD
  SUCCESSFUL in 3m 11s, EXIT=0, `grep -c 'warning:'` = 0, `grep -c '^w: '` = 0.
- APK: 12,650,225 B, SHA-256 `3854f50dd0dfec6ba7bb5cee4ba242acdb12c449dc6abb5a4f9a0d3a2146d7d4`, versionCode 114 / 1.49.28, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.27; `AndroidManifest.xml`,
  `classes.dex` (9,039,404 B, was 9,038,332), `assets/dexopt/baseline.prof` (2,458 B, was
  2,446), `META-INF/version-control-info.textproto` differ; `libima_core.so`,
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.27.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.27 with its data): the AVD held v1.49.27 (versionCode 113) and its data (latest valid checkpoint proto_1228_022253, 2,998 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 76 s; at cold start the script's launch dialog loop tapped `Close app` once on a dialog (the log does not record the process name) and the v1.49.27 app's update notification (`IMA Trainer update v1.49.28` / `Verified. Tap to open Settings`) was in the open notification shade, so the Settings-tab loop read the shade on attempts 1–4 and the Settings tab opened on attempt 5 (the shade was collapsed and the activity started again with `adb` outside the logged script — the script has no shade close; a harness fix is queued); the v1.49.27 Settings tab then read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 03:01:45` (the first read after this already showed the ready text, so the `Downloading` state was not observed), Check now at 03:03:46 read the cached `Update v1.49.28 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=114 minSdk=29 targetSdk=36`, `versionName=1.49.28`; the v1.49.28 launch check at 03:04:10 and Check now at 03:05:23 read `Installed: v1.49.28 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.28 (latest release: v1.49.28).`; the Hardware card read `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the data-access probe in the log recorded `adb root -> adbd cannot run as root in production builds` and `run-as -> run-as: package not debuggable: com.iqmax.ima`, so the runner could not write the app's private history file; the AVD data stream stayed input.txt_72666.tokens (480,812 tokens) and the vocabulary 11,262 tokens; the Dashboard before the run (14 stored runs) read heading `RUN HISTORY — newest 6 of 14 runs` with rows #1–#6 from `#1  12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)` to `#6  12-27 23:34 · Quick 32 chunks · fresh weights`, Start mode `continue from a checkpoint`, latest valid proto_1228_022253 (2,998 tokens); one Quick run (continue from proto_1228_022253) reached READY at t=171 s: 32 chunks · 497 tokens, 3.59 tok/s, 4367 ms/chunk, starts at token 2,998, checkpoint proto_1228_030757 (3,495 tokens; 64.1 MB; weights 32,000,000 B + manifest ok), unseen NLL 8.828 (12.74 bits/token) on 128 tokens, probe `same 128 tokens at token 3,510: NLL 8.875 before training → 8.956 after (0.081 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss −0.194 · loss EMA −0.139 · top-1 accuracy −0.8% · unseen NLL −0.045 · probe gain +0.031 · speed −0.37 tok/s`; after the run (15 stored runs) the heading read `RUN HISTORY — newest 6 of 15 runs`, #1 `#1  12-28 03:10 · Quick 32 chunks · from proto_1228_022253 (2,998 tokens before)` / `497 tokens · EMA 15.642 · next 8.918 · top-1 4.0% · eval 8.828` / `3.59 tok/s · proto_1228_030757 · loss masked to 11,262 ids · probe 8.875→8.956`, rows #3–#6 as read by the scroll dump (#2 was missed by the dump; the report lists it); the report (opened with `Report (view, copy, share)` after 5 swipes) was 6,495 chars / 109 lines, `RUN HISTORY (newest first, 15 runs)`, and listed all 15 rows (#15 `12-27 17:10 · Quick 32 chunks · fresh weights`, `proto_1227_170825`, still stored); the crash buffer held 113 lines, 0 from `com.iqmax.ima` (the two `FATAL EXCEPTION` lines are the uiautomator dump tool's own `UiAutomationService … already registered!`, 12 uiautomator lines); the emulator was then killed.

### 7. Results
v1.49.28 released: commit `571a7ab`, tag `v1.49.28`, release id `500719785`. The card
cache keys on the saved result object and the history-file stamp; an external history-file
change now gives a fresh `CardState` (same rows, new `historyTotal`, new heading) on the next
tick; `PrototypeTextTest` has 80 tests, `PrototypeStoreTest` 11; 273 JVM tests in 34 classes.

### 8. What remains unresolved
- The external history-file trim was not run on the device: the AVD image is
  `google_apis_playstore` (no `adb root`) and the release app is not debuggable (`run-as` is
  refused; the log records the probe), so the runner cannot write the app's private history
  file. The path is covered by the host tests with real files and the real core; the device
  run shows the normal flow (heading before and after a Quick run).
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- The emulator harness (`emu1528.py`) has no notification-shade close: this run needed
  `adb shell cmd statusbar collapse` and a new `am start` outside the logged script after the
  v1.49.27 app's update notification opened the shade (the log shows attempts 1–4 reading the
  shade and the Settings tab opening on attempt 5). A shade close in `goto_settings` is queued.
- The stamp is `lastModified:length`: an equal-length rewrite of the history file inside one
  filesystem timestamp tick is not detected by the stamp (in-app runs change the saved result
  object too, so they are not affected); no test covers that case.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the ANR dialog's process name and the remaining not-exercised paths
  listed in TESTING were not exercised.

---

## 2026-12-28 — v1.49.27: history redraw key, single owner for the stored run count

### 1. What problem or opportunity was identified
The v1.49.26 audit left two code notes on the Dashboard run-history block. First, the
redraw key `hSig` in `DashboardScreen.refreshAuto` was `cs.history.joinToString("|")` and did
not include the heading, so a rebuild with the same six rows and a different heading would
not refresh the heading label. Second, `CardState.history` and the preformatted
`CardState.historyHeading` string were filled separately in `cardState()`, which also read
the history file a second time (`historyLines` loaded it, then `loadHistory` was called again
for the stored count). This round puts the heading into the redraw key, makes `historyTotal`
the single stored-count field and reads the file once.

### 2. What was investigated
`PrototypeReport.kt` (`CardState`, `cardState`, `historyLines`, `historyHeading`, `report`),
`DashboardScreen.kt` (`refreshAuto` history block, `historySig`), `PrototypeStore.loadHistory`
(returns an empty array when no file and no seeded result), the v1.49.26 tests
(`historyHeadingNamesTheShownAndStoredRuns`) and the docs that named `historyLines` or
`CardState.historyHeading` (ARCHITECTURE, PROJECT_STATUS, README, TESTING, DEVELOPMENT_LOG).

### 3. What changes were implemented
- `PrototypeReport.kt` (500 lines, was 494): `CardState.historyHeading: String = ""` is
  replaced by `historyTotal: Int = 0` (KDoc: stored run count behind `history`). `cardState()`
  loads the history once: `val history = runCatching { PrototypeStore.loadHistory(ctx) }
  .getOrNull()`, `val rows = if (history == null) emptyList() else formatHistory(history,
  HISTORY_SHOWN)`, `val histTotal = history?.length() ?: 0`; the ready branch passes `rows`,
  `histTotal` positionally, the other four branches by name. `report()` calls
  `formatHistory(hist, hn)` directly inside `if (hist != null && hist.length() > 0)`. The
  private `historyLines` wrapper is removed. New pure `historyViewKey(heading, rows): String`
  = `heading + "|" + rows.joinToString("|")`.
- `DashboardScreen.kt` (625 lines, was 624): `val hh = PrototypeReport.historyHeading(
  cs.history.size, cs.historyTotal)`; `val hSig = PrototypeReport.historyViewKey(hh,
  cs.history)`; the history label uses `hh`.
- `PrototypeTextTest.kt` (1,205 lines, was 1,188): +1 test
  `historyViewKeyIncludesTheHeading` (same rows with headings `newest 6 of 13 runs` vs
  `newest 6 of 7 runs` differ; same heading and rows are equal; the key text is the heading
  then the rows; `newest first (3 runs)` vs `newest 3 of 4 runs` with the same three rows
  differ); new import `org.junit.Assert.assertNotEquals`. 77 → 78 tests.
- `app/build.gradle.kts`: versionCode 113, versionName 1.49.27; `dist/IMA-Trainer-1.49.27.apk`.

### 4. Which files and components were affected
Kotlin: `PrototypeReport.kt`, `DashboardScreen.kt`; test `PrototypeTextTest.kt`;
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.27.apk`; docs. No Rust, engine, tokenizer,
storage or format change (all native libraries byte-identical to v1.49.26).

### 5. Why the chosen implementation was appropriate
`historyHeading(shown, total)` and `formatHistory(arr, max)` are already pure and tested; the
only missing piece was a pure key that includes both. `historyViewKey` puts the heading in
front of the rows, so the Dashboard keeps one string compare per tick, and the helper is
covered by a host test (`historyViewKeyIncludesTheHeading`). Replacing the
preformatted heading with `historyTotal` removes the second, hand-kept field and the second
`loadHistory` read: `cardState` loads the array once and passes the count; the Dashboard
derives the heading at the render site. Removing the one-line `historyLines` wrapper lets the
report call `formatHistory` with the array it already has.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed (no
  Rust file changed; `libima_core.so` unchanged: arm64-v8a 782,712 B `39cf78a7…`, x86_64
  879,656 B `97842837…`, 104 exports each).
- Host JVM: 270 tests in 34 classes, 0 failed (`PrototypeTextTest` 78, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 10,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 559: `./gradlew --no-daemon testDebugUnitTest assembleRelease`. First run: BUILD
  SUCCESSFUL in 3m 7s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0.
- APK: 12,649,141 B, SHA-256 `d053616bf659a40f7c4ed397053acfb947e53163b8676f2fce95742374fcc74b`, versionCode 113 / 1.49.27, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.26; `AndroidManifest.xml`,
  `classes.dex` (9,038,332 B, was 9,038,568), `assets/dexopt/baseline.prof` (2,446 B, content
  differs), `META-INF/version-control-info.textproto` differ; `libima_core.so`,
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.26.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.26 with its data): the AVD held v1.49.26 (versionCode 112) and its data (latest valid checkpoint proto_1228_014317, 2,501 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 60 s; the script's launch dialog loop tapped `Close app` three times on dialogs at cold start (the log does not record the process name), then the next launch opened the app and the Settings tab opened on attempt 1; the network was up this time, so the v1.49.26 launch check at 2026-12-28 02:16:34 downloaded the v1.49.27 APK (`Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.27 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 02:16:34`; the first Settings read already showed the ready text, so the `Downloading` state was not observed), Check now at 02:18:45 read `Update v1.49.27 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=113 minSdk=29 targetSdk=36`, `versionName=1.49.27`; the v1.49.27 launch check at 02:18:58 read `Installed: v1.49.27 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.27 (latest release: v1.49.27).` / `Last check: 2026-12-28 02:18:58` and Check now at 02:20:16 the same text with `Last check: 2026-12-28 02:20:16`; Hardware card: `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so the run continued from proto_1228_014317: 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 2,501, READY at 159 s, 3.96 tok/s, 3967 ms/chunk, checkpoint `proto_1228_022253` (2,998 tokens trained), unseen NLL 8.873 on the 128 tokens after the trained part (token 2,998), card and report probe line `probe: same 128 tokens at token 3,013: NLL 8.880 before training → 8.993 after (0.112 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss +0.033 · loss EMA +0.462 · top-1 accuracy +2.8% · unseen NLL −0.086 · probe gain +0.156 · speed +0.18 tok/s`; Dashboard history before the run (13 stored runs): heading `RUN HISTORY — newest 6 of 13 runs`, rows #1–#6 from `#1  12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)` to `#6  12-27 22:50 · Quick 32 chunks · fresh weights`; after the run (14 stored runs): heading `RUN HISTORY — newest 6 of 14 runs`, #1 `#1  12-28 02:25 · Quick 32 chunks · from proto_1228_014317 (2,501 tokens before)` / `497 tokens · EMA 15.781 · next 9.111 · top-1 4.8% · eval 8.873` / `3.96 tok/s · proto_1228_022253 · loss masked to 11,262 ids · probe 8.880→8.993`, #2–#6 as before (probe notes on #2–#4, none on #5–#6); the report (opened with `Report (view, copy, share)` after 6 swipes) was 6,302 chars / 106 lines, `RUN HISTORY (newest first, 14 runs)`, and listed all 14 rows (#14 `proto_1227_170825`, 12-27 17:10, still stored); the crash buffer held 0 lines.

### 7. Results
v1.49.27 released: commit `712c850`, tag `v1.49.27`, release id `500674596`. The
history heading is derived at the Dashboard from `history.size` and `CardState.historyTotal`
and is part of the history block's redraw key (`historyViewKey`); `cardState` reads the
history file once; the report uses `formatHistory` directly; `PrototypeTextTest` has 78 tests.

### 8. What remains unresolved
- The v1.49.27 audit found the heading-only case is not reachable today: `cardState()` caches
  its `CardState` on the saved result object and `PrototypeStore.load` caches the result, so a
  history file change without a new saved result does not rebuild the card state (an external
  trim keeps the old rows and total). The key helper is host-tested
  (`historyViewKeyIncludesTheHeading`); the device run shows the heading before and after a
  normal run (rows and heading change together). Queued for the next code pass: add a
  history-file stamp (`lastModified` + length) to the card cache key.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the ANR dialog's process name and the remaining not-exercised paths
  listed in TESTING were not exercised.

---

## 2026-12-28 — v1.49.26: 32-run history, stored count in the Dashboard heading, probe helper cleanup

### 1. What problem or opportunity was identified
The history file kept only the newest 12 runs (v1.49.8 cap), so the run history lost its
middle after a dozen runs: the report could never list more than 12 entries and the probe
rows of older rounds aged out quickly. The Dashboard history block showed 6 rows under the
fixed heading `RUN HISTORY — newest first (N runs)` with N = shown rows, which hid how many
runs the file keeps. The v1.49.25 audit also queued three code notes: `probeGain` returned
NaN for an invalid record (callers had to test `isFinite()`), the `probeError` check was
written twice (`probeLine` and `probe`), and the probe validity rule was repeated in several
KDoc comments. This round raises the cap to 32, names the stored count in the heading, and
does the three probe cleanups.

### 2. What was investigated
`appcore/src/protohistory.rs` (`MAX`, `append_json`, the append test), `appcore/src/bridge.rs`
and `appcore/src/lib.rs` docs and version test, `appcore/Cargo.toml`; `PrototypeReport.kt`
(`CardState`, `cardState`, `historyLines`, `previousLine`), `DashboardScreen.kt` (history
label), `PrototypeFormat.kt` (probe block lines 121-195), `PrototypeStore.kt` /
`CoreNative.kt` KDoc, and the cap references in `CoreHistoryTest.kt`, `PrototypeStoreTest.kt`,
`PrototypeTextTest.kt`.

### 3. What changes were implemented
- `appcore/src/protohistory.rs` (305 lines, was 303): `pub const MAX: usize = 32` (was 12);
  header doc and constant doc name the old cap; test renamed to
  `append_keeps_thirty_two_newest_first` (33 old entries → new + times 1..=31, `out[31]`
  `trainedTokens` 310). `ima_core` 0.22.0 → 0.23.0 (`Cargo.toml`, `Cargo.lock`, `lib.rs` test).
  `libima_core.so` rebuilt: arm64-v8a 782,712 B `39cf78a7…`, x86_64 879,656 B `97842837…`;
  104 JNI exports each. `bridge.rs` / `lib.rs` docs say "at most 32".
- `PrototypeReport.kt` (494 lines, was 478): new pure `historyHeading(shown, total)`
  (`RUN HISTORY — newest 6 of 13 runs` when `total > shown`; `RUN HISTORY — newest first
  (N run/runs)` otherwise; `""` when `total <= 0`); `CardState.historyHeading: String = ""`;
  `cardState()` computes the stored count with
  `runCatching { PrototypeStore.loadHistory(ctx).length() }.getOrDefault(history.size)` when the
  history is not empty and passes the heading
  to all five `CardState` branches; `previousLine` checks `probeGain(r)` / `probeGain(p)` for
  null instead of `isFinite()`.
- `DashboardScreen.kt`: the history label uses `cs.historyHeading`.
- `PrototypeFormat.kt` (504 lines, was 502): `probeGain(r): Double? = probe(r)?.gain`; new
  private `probeNotMeasured(r)` (the `probe: not measured: <why>` text or null) used by
  `probeLine` and `probe(r)`; the validity rule is stated once on `probe(r)`.
- `PrototypeStore.kt`, `CoreNative.kt`: KDoc 32 runs / 31 old entries.
- Tests: `PrototypeTextTest.kt` (1,188 lines, was 1,175): +1 test
  `historyHeadingNamesTheShownAndStoredRuns` (76 → 77 tests), `probeGain` asserts `!!` /
  `assertNull`; `CoreHistoryTest.kt` (273 lines): 33 old entries, expect 32, entry 31
  `trainedTokens` 310 (8 tests); `PrototypeStoreTest.kt` (159 lines):
  `appendHistoryKeepsThirtyTwoNewestFirst` (33 old, times `99, 1..31`, index 31 310, on-disk
  length 32; 10 tests).
- `app/build.gradle.kts`: versionCode 112, versionName 1.49.26; `dist/IMA-Trainer-1.49.26.apk`.

### 4. Which files and components were affected
Rust core: `appcore/src/protohistory.rs`, `appcore/src/bridge.rs`, `appcore/src/lib.rs`,
`appcore/Cargo.toml`, `appcore/Cargo.lock`, both `libima_core.so` files. Kotlin:
`PrototypeFormat.kt`, `PrototypeReport.kt`, `DashboardScreen.kt`, `PrototypeStore.kt`,
`CoreNative.kt`; tests `PrototypeTextTest.kt`, `CoreHistoryTest.kt`, `PrototypeStoreTest.kt`;
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.26.apk`; docs. No engine, tokenizer, storage
or checkpoint change.

### 5. Why the chosen implementation was appropriate
The cap is one constant in the Rust core and the append rule already copies `MAX - 1` old
entries, so raising it to 32 is a one-line change to the rule plus the test; the entry format
stays 17 fields, so old readers and old files are unaffected. The heading is a pure text
function next to `formatHistory`, so both the stored count and the shown count can be
host-tested without Android; `cardState` reads the stored count from the same file the report
reads (one extra file read per result object, cached with the card state). `probeGain` as
`Double?` removes the NaN sentinel and the `isFinite()` checks; folding the `probeError` check
into `probeNotMeasured` keeps the `not measured` text and the validity rule in one place, so
the line, the note and the gain cannot disagree.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed;
  `bash /tmp/imatest/build_libs.sh` rebuilt both `libima_core.so` files (arm64-v8a 782,712 B
  `39cf78a7…`, x86_64 879,656 B `97842837…`, 104 exports each).
- Host JVM: 269 tests in 34 classes, 0 failed (`PrototypeTextTest` 77, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 10,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 558: `./gradlew --no-daemon testDebugUnitTest assembleRelease`. First run: BUILD
  SUCCESSFUL in 10m38s (the test worker spent most of the time in the 32 MB checkpoint writes
  of the existing `CoreHashTest` on the Windows temp drive), EXIT=0, `grep -c 'warning'` = 0,
  `grep -c '^w: '` = 0.
- APK: 12,649,373 B, SHA-256 `f92c075a0947c4ed7438d8103bc942d3eb1a3142ed9a81e3de33b1958774f99d`, versionCode 112 / 1.49.26, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.25; `AndroidManifest.xml`,
  `classes.dex` (9,038,568 B, was 9,037,600), `assets/dexopt/baseline.prof` (2,446 B, was
  2,458), `META-INF/version-control-info.textproto` and both `libima_core.so` files differ;
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.25.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.25 with its data): the AVD held v1.49.25 (versionCode 111) and its data (latest valid checkpoint proto_1228_004824, 2,004 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 68 s; the script's launch dialog loop tapped `Close app` on an ANR dialog once at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1; the emulator network was not yet up after the cold boot, so the v1.49.25 launch check read `Update check failed: Unable to resolve host "api.github.com": No address associated with hostname` (no `Last check` line) and the Settings tab showed the same text; Check now at 2026-12-28 01:39:17 then downloaded the v1.49.26 APK in that check (`Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.26 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-28 01:39:17`; the `Downloading` state was seen); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=112 minSdk=29 targetSdk=36`, `versionName=1.49.26`; the v1.49.26 launch check at 01:39:42 read `Installed: v1.49.26 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.26 (latest release: v1.49.26).` / `Last check: 2026-12-28 01:39:42` and Check now at 01:40:59 the same text with `Last check: 2026-12-28 01:40:59`; Hardware card: `Computed by the Rust core: ima_core 0.23.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so the run continued from proto_1228_004824: 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 2,004, READY at 170 s, 3.78 tok/s, 4159 ms/chunk, checkpoint `proto_1228_014317` (2,501 tokens trained), unseen NLL 8.959 on the 128 tokens after the trained part (token 2,501), card and report probe line `probe: same 128 tokens at token 2,516: NLL 8.804 before training → 9.073 after (0.269 higher)`, card and report `vs previous Quick run (32 chunks): next-token loss +0.091 · loss EMA −0.494 · top-1 accuracy −2.0% · unseen NLL −0.118 · probe gain −0.439 · speed +0.30 tok/s`; Dashboard history (12 stored runs before the run, 13 after): #1 `#1  12-28 01:45 · Quick 32 chunks · from proto_1228_004824 (2,004 tokens before)` / `497 tokens · EMA 15.319 · next 9.078 · top-1 2.0% · eval 8.959` / `3.78 tok/s · proto_1228_014317 · loss masked to 11,262 ids · probe 8.804→9.073`, #2 and #3 with their probe notes (`probe 9.266→9.096`, `probe 9.071→9.125`), #4–#6 without a probe note; the Dashboard history heading read `RUN HISTORY — newest 6 of 13 runs` (13 stored runs, 6 shown rows; read in a follow-up pass on the live app after the script, the app was left on the Dashboard with the 13-run history); the report (opened with `Report (view, copy, share)` after 6 swipes) was 6,386 chars / 103 lines, `RUN HISTORY (newest first, 13 runs)`, and listed all 13 rows: #12 `proto_1227_180004` (12-27 18:02) and #13 `proto_1227_170825` (12-27 17:10) were both still stored (the v1.49.25 core's 12-entry cap would have dropped #13 on this append), #4–#13 without a probe note; the crash buffer held 0 lines.

### 7. Results
v1.49.26 released: commit `bb0b6d3`, tag `v1.49.26`, release id `500631507`. The
history file and append keep the newest 32 runs (`ima_core` 0.23.0, `MAX = 32`), the
Dashboard history heading names the stored count (`RUN HISTORY — newest 6 of N runs`), the
report lists every stored run, and the probe helpers have one `probeError` check, one
validity rule and a nullable `probeGain`.

### 8. What remains unresolved
- The history file still keeps a fixed count (32), so after 32 newer runs the oldest entries
  (including rows saved before v1.49.25 that show no probe note) are dropped; there is no
  archive or export of old entries.
- Priority 1 (physical phone), 2 (a learning lever beyond the current 1-bit prototype) and 3
  (the declared-tensor list) remain open; the Android emulator runs x86_64 under translation,
  and arm64 and a physical phone were not tested.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the ANR dialog's process name, a real 32-entry history file on the
  device (the device history had 13 entries after this round, so the 32-entry trim is
  host-tested only), and the heading with 32 stored runs (host test `6 of 32`) were not
  exercised on the device.

---

## 2026-12-28 — v1.49.25: probe gain in the history rows and the vs-previous line, probe hardening

### 1. What problem or opportunity was identified
The held-out probe of v1.49.24 is printed on the result card and in the report, but the
history entry kept 13 fields and did not carry the probe: history rows could not show it, and
the `vs previous …` line could not compare two runs' learning gain. The v1.49.24 audit also
left four code notes for the next pass: the probe start and the reuse rule were inline
expressions in `Auto.kt`, the three window evaluations repeated the same call-and-parse
block, the `Engine.setConfig` return value was ignored before the before-probe score, and
the `AutoPrototype` KDoc did not mention the probe. This round makes the probe part of the
history record (Rust core `protohistory.rs`), shows it in the history rows and the
comparison line, and does those four hardening items.

### 2. What was investigated
`appcore/src/protohistory.rs` (`entry_json` field list and org.json readers, its tests for
defaults, coercion and non-finite doubles), `appcore/src/lib.rs` (version test),
`PrototypeFormat.kt` (`probeLine`, `f3`, `lossMask`), `PrototypeReport.kt` (`formatHistory`,
`sameResult`, `repeatOfNewest`, `previousLine`), `Auto.kt` (`prevSummary`, the probe block of
`run()`, `evaluateUnseen`, `train`), `CoreNative.kt` / `PrototypeStore.kt` KDoc, and the
history tests in `CoreHistoryTest.kt` and `PrototypeTextTest.kt`.

### 3. What changes were implemented
- `appcore/src/protohistory.rs` (303 lines, was 275): `entry_json` adds `probeAfterNll`,
  `probeBeforeNll` (`optDouble(..., -1.0)`, non-finite refuses the entry), `probeStartToken`
  (`optLong(..., -1)`) and `probeTokens` (`optInt(..., 0)`); the entry has 17 fields. Tests:
  length 17, probe values kept, defaults for old results, coercion of numeric strings and
  odd types, non-finite refusal (the new assertions went into three existing test functions; the
  Rust test count stays 85 on Windows, 86 on Unix hosts). `ima_core` 0.21.1 → 0.22.0 (`Cargo.toml`, `Cargo.lock`,
  `lib.rs` test). `libima_core.so` rebuilt: arm64-v8a 782,712 B `eb98a4e4…`, x86_64
  879,656 B `d870ad98…`; 104 JNI exports each.
- `PrototypeFormat.kt` (502 lines, was 441): `internal class Probe(start, tokens, before,
  after)` with `gain`; `probe(r)` is the one validity rule (no `probeError`, both NLLs ≥ 0,
  start ≥ 0, tokens > 0) used by `probeLine`, `probeHistoryNote` and `probeGain`;
  `probeHistoryNote(r)` → ` · probe 10.039→9.015`; `probeGain(r)` → gain or NaN;
  `probeWindowStart(streamOffset, chunks, chunkTokens)` = `streamOffset + chunks × chunkTokens`;
  `probeReuseWindow(ev, probeStart)` = `ok` true, `tokens` > 0 and `startToken == probeStart`.
- `PrototypeReport.kt` (478 lines, was 461): `formatHistory` appends `probeHistoryNote(h)`
  after the loss-range note and before the same-numbers marker; `previousLine` adds
  `probe gain ±x.xxx` (this gain minus the previous gain, U+2212 minus, three decimals)
  inside the `curMask == prevMask` branch after the unseen NLL delta, only when both gains
  are finite. `sameResult` does not compare probe fields (KDoc says so), so the repeat
  marker keeps the meaning of the five training numbers.
- `Auto.kt` (908 lines, was 876): `probeStart = PrototypeFormat.probeWindowStart(streamOffset,
  maxChunks, CHUNK_TOKENS)`; `val probeCfgOk = Engine.setConfig(autoConfig(maskHi,
  flipScale))` — if false, `probeError = "the engine did not accept the run config"`, tokens 0,
  before NLL -1.0 (no probe score); new `private fun scoreWindow(tk, start, emptyText)` returns
  `ok`, `tokens`, `startToken`, `nll` or `error`, used for the before score, the unseen
  evaluation and the after score; `probeReuseWindow(ev, probeStart)` decides the reuse;
  `prevSummary` copies the four probe fields from the previous result into `previous`.
- `CoreNative.kt` (687 lines), `PrototypeStore.kt` (125 lines): KDoc names the 17 entry fields.
- Tests: `PrototypeTextTest.kt` (1,175 lines, was 1,077): 4 new tests and probe defaults in
  `historyEntryKeepsTheKeyNumbers` (72 → 76 tests); `CoreHistoryTest.kt` (272 lines): probe
  fields in the field lists, 17-field length, probe asserts, defaults, coercion, non-finite
  refusal (still 8 tests).
- `app/build.gradle.kts`: versionCode 111, versionName 1.49.25; `dist/IMA-Trainer-1.49.25.apk`.

### 4. Which files and components were affected
Rust core: `appcore/src/protohistory.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`appcore/src/lib.rs`, both `libima_core.so` files. Kotlin: `PrototypeFormat.kt`,
`PrototypeReport.kt`, `Auto.kt`, `CoreNative.kt`, `PrototypeStore.kt`; tests
`PrototypeTextTest.kt`, `CoreHistoryTest.kt`; `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.25.apk`; docs. No engine, tokenizer, storage or checkpoint change.

### 5. Why the chosen implementation was appropriate
The probe numbers are already in the result JSON, so storing them in the history entry is an
additive change to one Rust function with defaults that keep old results readable (`-1` /
`0` mean "no probe"). The text stays in pure Kotlin helpers next to `probeLine`, so the row
note, the gain and the delta share one validity rule (`probe(r)`) and are host-tested; the
report and the card both go through `formatHistory` / `previousLine`, so the history row in
the report matches the dashboard row. The probe gain delta sits in the same-loss-range branch
as the other loss-like deltas, because a gain compares two NLL values; it is left out when
either run has no valid probe instead of printing a number against a default. Naming the
start and reuse rules and folding the three evaluations into `scoreWindow` removes repeated
JSON handling without touching the engine; checking `Engine.setConfig` closes the case where a
rejected config would have scored the probe without the training mask. `sameResult` is left
unchanged so the repeat marker still means that the five training numbers repeat.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline --locked` in `appcore/` → 85 passed, 0 failed;
  `bash /tmp/imatest/build_libs.sh` rebuilt both `libima_core.so` files (arm64-v8a 782,712 B
  `eb98a4e4…`, x86_64 879,656 B `d870ad98…`, 104 exports each).
- Host JVM: 268 tests in 34 classes, 0 failed (`PrototypeTextTest` 76, `TokenizeJobTest` 15,
  `ExperimentReportTest` 12, `ConfigSplitIndexTest` 12, `PrototypeStoreTest` 10,
  `TokenStreamsTest` 10, `CoreHistoryTest` 8, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 557: `./gradlew --no-daemon testDebugUnitTest assembleRelease`. Run 1 (10m 41s)
  failed the new test `previousLineShowsTheProbeGainDelta` — the test's `previous` object
  lacked `budgetChunks` (the line printed `vs previous run (0 chunks)`). After adding
  `budgetChunks`, run 2 (1m 8s) failed the same test — the test's third assertion's `previous`
  object lacked `vocabLossMask`, so the masks differed. After adding `vocabLossMask`, run 3:
  BUILD SUCCESSFUL in 57s (incremental), EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0.
- APK: 12,648,425 B, SHA-256 `3ec47cc66964729a699803eca3c65ccfb8cde883e9ea070aeebf11c3ed74ddb9`, versionCode 111 / 1.49.25, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.24; `AndroidManifest.xml`,
  `classes.dex` (9,037,600 B, was 9,035,232), `assets/dexopt/baseline.prof` (2,458 B, was
  2,446), `assets/dexopt/baseline.profm` (229 B, differs),
  `META-INF/version-control-info.textproto` and both `libima_core.so` files differ;
  `libima_engine.so` and `libima_tokenizer.so` byte-identical to v1.49.24.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.24 with its data): the AVD held v1.49.24 (versionCode 110) and its data (latest valid checkpoint proto_1227_234107, 1,010 tokens trained; data stream input.txt_72666.tokens 480,812 tokens; vocabulary 11,262 tokens); boot 64 s, then the script's launch dialog loop tapped `Close app` on an ANR dialog once at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1; update flow from v1.49.24: the v1.49.24 launch check at 2026-12-28 00:37:29 downloaded the v1.49.25 APK (`Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`; the `Downloading` state was not observed — the first Settings read already showed the ready text), Check now at 00:39:15 read `Update v1.49.25 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=111 minSdk=29 targetSdk=36`, `versionName=1.49.25`; the v1.49.25 launch check at 00:39:40 read `Installed: v1.49.25 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.25 (latest release: v1.49.25).` and Check now at 00:41:04 the same text; Hardware card: `Computed by the Rust core: ima_core 0.22.0 (Rust).`; the Start mode was `continue from a checkpoint` (kept from the previous session; the script picked the Quick budget only), so both runs of this round continued from the latest valid checkpoint and no fresh-weights run was made; first run (continue from proto_1227_234107): 32 chunks · 497 tokens of max 512 (a chunk ended early at EOS), starts at token 1,010, READY at 158 s, 3.90 tok/s, 4053 ms/chunk, checkpoint `proto_1228_004232` (1,507 tokens trained), unseen NLL 8.965 on the 128 tokens after the trained part (token 1,507), card and report probe line `probe: same 128 tokens at token 1,522: NLL 9.071 before training → 9.125 after (0.054 higher)` (the probe went up; the probe window at token 1,522 differed from the unseen window at token 1,507 because the pass trained 497 of the 512 planned tokens), `vs previous Quick run (32 chunks): next-token loss +0.002 · loss EMA +0.629 · top-1 accuracy +1.4% · unseen NLL −0.307 · probe gain −0.145 · speed −0.04 tok/s` (−0.054 − 0.091 = −0.145, against the v1.49.24 Train more run's gain 0.091), history `#1  12-28 00:45 · Quick 32 chunks · from proto_1227_234107 (1,010 tokens before) / 497 tokens · EMA 15.832 · next 9.067 · top-1 3.2% · eval 8.965 / 3.90 tok/s · proto_1228_004232 · loss masked to 11,262 ids · probe 9.071→9.125` (no repeat marker), `#2` = the v1.49.24 Train more entry (`proto_1227_234107`, saved before v1.49.25) ends with `loss masked to 11,262 ids` and no probe note; the report (6,106 characters, 100 lines, `RUN HISTORY (newest first, 12 runs)`) shows the `probe:` line after `unseen:` and before the `vs previous` line, the `vs previous` line carries `probe gain −0.145`, its `#1` row ends with ` · probe 9.071→9.125` and its `#2` row has no probe note; Train more (continue from proto_1228_004232): READY at 176 s, 32 chunks · 497 tokens of max 512 (EOS-short), starts at token 1,507, 3.48 tok/s, 4509 ms/chunk, checkpoint `proto_1228_004824` (2,004 tokens trained); unseen NLL 9.077 at token 2,004; probe line on the card and in the report `probe: same 128 tokens at token 2,019: NLL 9.266 before training → 9.096 after (0.170 lower)`; `vs previous Quick run (32 chunks): next-token loss −0.080 · loss EMA −0.019 · top-1 accuracy +0.8% · unseen NLL +0.112 · probe gain +0.224 · speed −0.42 tok/s` (+0.170 − (−0.054) = +0.224); history `#1` ends `loss masked to 11,262 ids · probe 9.266→9.096`, `#2` ends `loss masked to 11,262 ids · probe 9.071→9.125`, `#3` (the v1.49.24 Train more run, proto_1227_234107) and `#4` (the v1.49.24 fresh Quick run, proto_1227_233203) have no probe note; the report shows the same lines and rows; crash buffer 0 lines; emulator killed (`qemu` 0).

### 7. Results
v1.49.25 released: commit `81d07b8`, tag `v1.49.25`, release id `500566003`. History
rows show ` · probe <before>→<after>` for runs that measured a probe, the `vs previous` line
adds `probe gain ±0.000`, and history entries keep the probe fields (17 fields, `ima_core`
0.22.0). The device showed the notes on two continued runs and the gain delta against the
v1.49.24 run (`−0.145`, then `+0.224`); rows saved before v1.49.25 kept their old text.

### 8. What remains unresolved
- The Start mode on the AVD was `continue from a checkpoint` (kept from the previous session;
  the script picked only the Quick budget), so both runs of this round continued from a
  checkpoint; no fresh-weights run was made on the device this round (the probe fields and
  the history note do not depend on the start mode).
- The probe is still one fixed window per run (the 128 tokens after the planned trained end),
  not a validation set, and a run's probe gain can be negative: the first continued run scored
  9.071 → 9.125 (0.054 higher). Rows saved before v1.49.25 show no probe note (the stored
  history holds at most 12 entries, so the first probed runs age out after 12 newer runs).
- A `probe gain` left out because one run has no valid probe, the repeat marker on a row that
  also has a probe note, and every `probe: not measured` path (including the new engine
  config rejection) are host-tested only. A fresh-weights probe run, a Standard or Long
  probe, a Stop during the `probe` step and the `step: probe` card text were not exercised.
- As before: the `Install update` button and the system installer screen (installed with
  `adb install -r`), the ANR dialog's process name, the ` · cancelling…` job-line suffix, the
  automatic run's Stop during its tokenize step, the SAF streaming cancel path, and the
  delete-flow toasts are host-tested or code-reviewed only.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.24: held-out probe — the same 128 tokens scored before and after training

### 1. What problem or opportunity was identified
The project notes record a measurement gap that blocks priority 2 (the learning lever): the
unseen evaluation always scores the 128 tokens right after the trained part, so a continued
run scores a different window than the run before it and small unseen NLL changes are not a
like-for-like comparison (PROJECT_STATUS known limitations since v1.21.0; the device history
of v1.49.23 shows six fresh Quick runs with identical numbers and Train more passes whose
unseen NLL moves between windows). Inside one run the card could not answer `did this pass
learn on held-out tokens?`. This round adds a per-run held-out probe: the same window is
scored on the starting weights before any training step and on the trained session at the
end, and the card and report print the two numbers and their difference.

### 2. What was investigated
`Auto.kt` `run()` (the starting-weight step: `Engine.resetSession()` for fresh weights or
`Engine.loadCheckpoint` for a continued run; the `maskHi` and `flipScale` computation; the
`train()` helper's inline `Engine.setConfig` JSON and `Engine.startTraining` call; the
held-out evaluation `evaluateUnseen(tk, evalStart)` with `evalStart = streamOffset +
trainedTokens`), `Engine.evaluateFile` / `evaluateSource` (start token in `Os.lseek`,
`Native.evaluateFile` closes the descriptor), `engine/src/jni.cpp`
`Native_evaluateFile` (a forward pass with `evaluateChunk`; it reports the session config's
`vocabMaskHi` and changes no weight), `PrototypeReport.readyDetail` (Kotlin; `unseen:` line
calls `PrototypeFormat.unseenSummary`), `PrototypeFormat.rateNote`/`f3`, and the existing
`readyResult()` helper and exact-text `readyDetail` tests in `PrototypeTextTest`.

### 3. What changes were implemented
- `Auto.kt` (876 lines, was 829): new `autoConfig(vocabMaskHi, flipScale)` holds the engine
  config (optimizer diode, recurrent, adaptive depth, Engram flags, MTP, ACL, binary KV,
  mask, rate) that `train()` built inline. `run()` computes `probeStart = streamOffset +
  maxChunks × CHUNK_TOKENS` (the planned trained end), records `probeStartToken`, calls
  `Engine.setConfig(autoConfig(maskHi, flipScale))` so the pre-training score uses the same
  vocabulary mask and rate as the run, sets the new step `probe` (`Scoring 128 probe tokens
  at token N before training…`; the running card detail shows `step: probe`), calls `checkCancel()` and scores `evaluateUnseen(tk,
  probeStart)`. A failed or empty evaluation becomes `probeError` (`the evaluator returned
  no result` / `the token stream has no tokens at the probe window`). After training and the
  existing unseen evaluation, the probe's after score reuses that evaluation when it scored
  the same window (`startToken == probeStart` and tokens > 0; true whenever no chunk ended
  early at EOS), else one more `checkCancel()` + `evaluateUnseen(tk, probeStart)` runs. The
  result records `probeTokens`, `probeBeforeNll`, `probeAfterNll`; a mismatched token count
  between the two scores becomes `probeError` (`the probe window changed between the two
  scores`). `train()` now calls `Engine.setConfig(autoConfig(...))`.
- `PrototypeFormat.kt` (441 lines, was 411): `internal fun probeLine(r)`: `probe: not
  measured: <why>` for `probeError` (empty text becomes `no probe result`); empty when
  `probeBeforeNll` or `probeAfterNll` is missing, negative or not a number, or when
  `probeStartToken` < 0 or `probeTokens` <= 0; else `probe: same <n> tokens at token <s>:
  NLL <before> before training → <after> after (<change>)` with `lower` / `higher` /
  `no change` (|difference| < 0.0005), `f3` for the two numbers and comma-grouped counts.
- `PrototypeReport.kt` (461 lines, was 458): `readyDetail()` appends the probe line after
  the unseen block when `probeLine()` is not empty (so the card detail and the report RESULT
  section show it).
- `DashboardScreen.kt` (624 lines, was 623): the Automatic prototype card description adds
  one sentence: each run scores 128 tokens at the end of the planned budget once on the
  starting weights and once after training (the probe line).
- `PrototypeTextTest.kt` (1,077 lines, was 1,018): helper `probeResult(before, after, tokens,
  start)` and four tests: `probeLineTellsLowerHigherAndNoChange`,
  `probeLineNeedsBothNumbersAndAPosition`, `probeLineShowsWhyTheProbeWasNotScored`,
  `readyDetailShowsTheProbeLineAfterTheUnseenLine` (68 → 72 tests).
- `app/build.gradle.kts`: versionCode 110, versionName 1.49.24; `dist/IMA-Trainer-1.49.24.apk`.

### 4. Which files and components were affected
Kotlin: `Auto.kt`, `PrototypeFormat.kt`, `PrototypeReport.kt`, `DashboardScreen.kt`; tests:
`PrototypeTextTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.24.apk`; docs. No Rust,
engine, tokenizer, storage or data-format change; the history entry keeps its 13 fields.

### 5. Why the chosen implementation was appropriate
The probe needs no engine change: the existing evaluator is a forward pass over a token
window with the session's mask, and `Engine.setConfig` lets the pre-training score use the
same mask and rate as the run. Putting the window at the planned trained end (`streamOffset
+ budget × 16`) makes it known before training, so the before score is taken on the real
starting weights (fresh or loaded checkpoint) without reloading anything; when the run
trains the full planned count the after score is exactly the existing unseen evaluation, so
the probe costs one extra forward pass in the common case and never repeats the unseen
evaluation's work. Both scores must cover the same token count before two numbers are
printed, and any failure is reported as `not measured` with the reason instead of a number.
The text lives in one pure Kotlin helper next to `unseenSummary`, so the wording, rounding
and the corrupt-value rules are host-tested; `readyDetail` adds the line only when the
helper returns text, so older results and their exact-text tests are unchanged. The docs
say plainly what the probe does and does not do: it measures the run's own gain on one
fixed window; it is not a comparison between runs on different windows.

### 6. What tests or checks were performed
- Host JVM: 264 tests in 34 classes, 0 failed (`PrototypeTextTest` 72, `TokenizeJobTest` 15,
  `TokenStreamsTest` 10, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 556: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 42s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run passed).
- Rust: not re-run (no Rust file changed since v1.49.19); `appcore/` stays at 85 host tests,
  `ima_core` 0.21.1; `tokenizer/` unchanged.
- APK: 12,643,945 B, SHA-256 `35ba48e40e6bc90389566412740a3eba84fdecef87441d7f7c59f725254cacc9`, versionCode 110 / 1.49.24, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.23; `AndroidManifest.xml`,
  `classes.dex` (9,035,232 B, was 9,033,084), `baseline.prof` (2,446 B, was 2,451) and
  `META-INF/version-control-info.textproto` differ; `baseline.profm` and all six library files
  in the APK are byte-identical to v1.49.23.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.23 with its data): the AVD held v1.49.23 (versionCode 109) and its data (latest valid checkpoint proto_1227_224816, data stream input.txt_72666.tokens 480,812 tokens, vocabulary 11,262 tokens); boot 64 s, then the script's launch dialog loop tapped `Close app` on an ANR dialog twice at cold start (the log does not record the process name), the next launch opened the app and the Settings tab opened on attempt 1 (the system Settings safety screen of v1.49.23 did not appear); update flow from v1.49.23: the v1.49.23 launch check at 23:26:45 downloaded the v1.49.24 APK (`Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.24 downloaded (12.1 MB, SHA-256 verified). Tap Install update.`; a relaunch 2.5 s later read the same ready text, no `Downloading` state seen), Check now at 23:29:18 read `Update v1.49.24 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` (cached, no new download); the runner then installed the released APK with `adb install -r` (`Performing Streamed Install` / `Success`; the `Install update` button itself was not tapped); afterwards `versionCode=110 minSdk=29 targetSdk=36`, `versionName=1.49.24`; the v1.49.24 launch check at 23:29:31 read `Installed: v1.49.24 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.24 (latest release: v1.49.24).` and Check now at 23:30:47 the same text; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; fresh Quick run (17th history entry): 32 chunks · 512 tokens, READY at 174 s, 3.38 tok/s, 4760 ms/chunk, checkpoint `proto_1227_233203`, unseen NLL 9.015, checks data / vocabulary / training / checkpoint / unseen all ✓; card lines after the unseen line: `probe: same 128 tokens at token 512: NLL 10.039 before training → 9.015 after (1.024 lower)` (the after score is the unseen evaluation itself — same window); history `#1  12-27 23:34 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.38 tok/s · proto_1227_233203 · loss masked to 11,262 ids · same numbers as #2`; report (5,939 characters, `RUN HISTORY (newest first, 12 runs)`): `probe:` line directly after the `unseen:` line and before `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% …`; Train more (continue from proto_1227_233203): READY at 152 s, 32 chunks · 498 tokens of max 512 (a chunk ended early at EOS), starts at token 512, 3.93 tok/s, 3987 ms/chunk, checkpoint `proto_1227_234107` (1,010 tokens trained); unseen NLL 9.272 on 128 tokens after the trained part (token 1,010); probe line on the card and in the report: `probe: same 128 tokens at token 1,024: NLL 9.282 before training → 9.191 after (0.091 lower)` — the probe window (token 1,024) differed from the unseen window (token 1,010), so this pass took the second forward pass; report `vs previous Quick run (32 chunks): next-token loss −0.098 · loss EMA −0.110 · top-1 accuracy −0.1% …`; history `#1` is the continued run (498 tokens, EMA 15.204, next 9.064, top-1 1.8%, eval 9.272, 3.93 tok/s, proto_1227_234107, no repeat marker) and `#2` the fresh run (proto_1227_233203, no marker now); the emulator run script stopped on a reporting-helper script bug (`TypeError` in `emu1524.py`, `EMU1524_EXIT=1`) after the fresh Quick result card was on screen, so the probe lines on the card and in the report and the Train more pass were read by a follow-up script (`probe1524.py`, `PROBE1524_DONE`) on the same live emulator; crash buffer 0 lines; emulator killed (`qemu` 0).

### 7. Results
v1.49.24 released: commit `7a518a6`, tag `v1.49.24`, release id `500496548`. Each
automatic run now prints its held-out probe line, the same tokens scored before and after
training; the rule is host-tested (4 new tests) and the line was read on the emulator after a
fresh Quick run and a Train more pass (see §6). No change to the engine, tokenizer or core.

### 8. What remains unresolved
- The probe is one fixed window per run (the 128 tokens after the planned trained end); it is
  not a validation set, and runs with different budgets or start positions still probe
  different windows. The history entry keeps its 13 fields, so history rows do not show the
  probe; the line is in the result card and the report.
- The probe window is scored chunk by chunk without cutting chunks at EOS, like the unseen
  evaluation; the fresh-weights before score is a real measurement of the deterministic
  starting weights, not a theoretical uniform value.
- When the unseen window and the probe window differ (a chunk ended early at EOS) the probe
  costs one more forward pass; the device check's Train more pass took that path (498 tokens,
  probe window token 1,024, unseen window token 1,010), while a probe error (`probe: not
  measured`) is host-tested only.
- As before: the ` · cancelling…` job-line suffix, the automatic run's Stop during its
  tokenize step, the SAF streaming cancel path, the delete-flow toasts and tapping `Install
  update` through the system installer are host-tested or code-reviewed only.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.23: post-delete stream selection saved, repeat marker on the newest history row

### 1. What problem or opportunity was identified
Two items from the v1.49.22 audit and one from the device report:

- `deleteStream()` called `refreshTokens(next)` but never `saveExtras()`. `refreshTokens()`
  swaps the adapter with `loadingExtras = true`, so its `select()` does not save, and the
  persisted `tokenKey` kept the deleted name: after a tab switch (a new `TrainingScreen` is
  built from the saved extras) or a restart the spinner fell back to index 0, the newest
  stream. The v1.49.22 audit named this as the one real gap (`CORRECTNESS 7`).
- `confirmDeleteStream()` had a second, unreachable `if (pick == null) return` (the
  `disabledReason(..., pick != null)` call above it already returns for a null pick), the
  opening sentence of the `TokenStreams.kt` KDoc was garbled, and `TokenStreamsTest` held two
  filler assertions (a `startsWith` after an exact `assertEquals`, a `microSD` negation after
  a text that no longer mentions it).
- The v1.49.22 device report listed the 12 newest history rows: six fresh Quick runs with the
  same numbers (EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015). The automatic
  prototype resets to the same deterministic fresh weights and reuses the newest stream that
  fits the budget, so repeated fresh runs give bit-identical results; on screen this reads
  like a stuck result. The history had no way to say `this run repeated an older one`.

### 2. What was investigated
`PrototypeReport.kt` (`formatHistory`, `historyLines`, `previousLine`, `readyDetail`,
`cardState`, `HISTORY_SHOWN = 6`; the report prints up to 12 rows), `Auto.kt` (`prevSummary`,
`start`, `appendHistory`), `appcore/src/protohistory.rs` (the 13 fields of a history entry:
`budgetChunks`, `checkpoint`, `evalNll`, `loss`, `lossNext`, `resumedFrom`, `resumedTokens`,
`startWeights`, `time`, `tokensPerSec`, `top1Acc`, `trainedTokens`, `vocabLossMask`; no stream
hash), `TrainingScreen.kt` (`confirmDeleteStream`, `deleteStream`, `refreshTokens`,
`restoreIndex`, `saveExtras`, the `loadingExtras` flag), `TokenStreams.kt`,
`TokenStreamsTest.kt`, and the history tests and helper `historyEntry` in
`PrototypeTextTest.kt` (which wraps `CoreNative.historyEntry`, so a test entry has the same
13 fields as a device entry).

### 3. What changes were implemented
- `PrototypeReport.kt` (458 lines, was 411): `sameResult(a, b)` compares `budgetChunks`,
  `startWeights`, `resumedFrom`, `resumedTokens`, `trainedTokens` (must be > 0),
  `vocabLossMask` and the four measured doubles `loss`, `lossNext`, `top1Acc`, `evalNll`
  (each must exist: a missing value reads -1 and fails `x >= 0.0`, which also rejects NaN).
  `repeatOfNewest(arr)` returns the 0-based index of the first entry after the newest one
  that matches it, else -1. `formatHistory(arr, max)` appends ` · same numbers as #(j + 1)`
  to the newest (row index 0) loss line only when `j` lies in `1 until minOf(arr.length(), max)`,
  so the card never points at a row hidden by its 6-row limit. The `formatHistory` KDoc names
  the suffix and the rule.
- `TrainingScreen.kt` (674 lines, was 665): `deleteStream(key, f)` keeps the key lookup at the
  `Delete` tap and now ends with `refreshTokens(next); saveExtras(); refresh()`. The dialog
  moved to `showDeleteDialog(key, f)`; `confirmDeleteStream()` is: `disabledReason(...)`,
  `f = pick?.file`, `notDeletableReason(f != null)`, `if (f != null) showDeleteDialog(pick.key, f)`
  (K2 knows `pick` is non-null when `f != null`; an earlier `&& pick != null` gave the
  compiler warning `Condition is always 'true'` and was removed).
- `TokenStreams.kt` (59 lines, was 58, KDoc only): the opening sentence now gives the facts
  (ten streams on the device, two 44.0 MB streams with 11,539,448 ids from the 25.5 MB raw file
  `big_cancel.txt`; no way to remove them before v1.49.22).
- `TokenStreamsTest.kt` (83 lines, was 86): the two filler assertions and the then unused
  `assertFalse` import are removed; 10 tests (unchanged count).
- `PrototypeTextTest.kt` (1,018 lines, was 949): helper `freshQuickResult(checkpoint, tps)` with
  the device numbers and four tests: `historyMarksTheNewestRunThatRepeatsAnOlderOne`,
  `repeatNeedsTheSameBudgetStartModeAndMask`, `repeatNeedsTheMeasuredNumbersOnBothSides`,
  `repeatOfNewestHandlesMissingEntriesAndPicksTheFirstMatch` (64 → 68 tests).
- `app/build.gradle.kts`: versionCode 109, versionName 1.49.23; `dist/IMA-Trainer-1.49.23.apk`.

### 4. Which files and components were affected
Kotlin: `PrototypeReport.kt`, `TrainingScreen.kt`, `TokenStreams.kt` (KDoc); tests:
`PrototypeTextTest.kt`, `TokenStreamsTest.kt`; `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.23.apk`; docs. No Rust, engine, tokenizer, storage or data-format change.

### 5. Why the chosen implementation was appropriate
The save belongs in the screen because it is the one place that knows the adapter swap in
`refreshTokens()` silences `select()`; calling the existing `saveExtras()` after
`refreshTokens(next)` keeps one save path, and the next selection seen on screen is exactly
the one persisted. Moving the dialog body to `showDeleteDialog(key, f)` lets
`confirmDeleteStream()` check the rules once and pass a non-null file, which removes both the
unreachable null check and the `!!`. The repeat rule stays pure Kotlin in `PrototypeReport`
next to `formatHistory`, so it is host-tested with real core-shaped entries, and the suffix is
added only where it is rendered and only when the matching row is visible. Exact double
equality is right here: the question is `is this the same result`, and a value that differs by
one ulp is a different result; `time`, speed and checkpoint name are left out because they
differ on every repeated run. The `trainedTokens > 0` rule stops two empty or corrupt entries
from being called repeats.

### 6. What tests or checks were performed
- Host JVM: 260 tests in 34 classes, 0 failed (`PrototypeTextTest` 68, `TokenizeJobTest` 15,
  `TokenStreamsTest` 10, `FmtBytesTest` 4, `DownloadTextTest` 4).
- Build 555: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  2m 40s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0. The first run passed the
  tests but printed 2 warnings (`Condition is always 'true'` at `TrainingScreen.kt:315`, once
  per Kotlin compile task); the redundant `pick != null` check was removed and the second run
  was clean.
- Rust: not re-run (no Rust file changed since v1.49.19); `appcore/` stays at 85 host tests,
  `ima_core` 0.21.1; `tokenizer/` unchanged.
- APK: 12,641,805 B, SHA-256 `c12fda2ecac3f052d107c59b163b90d506ed2fb6420aea081aabc203c9055627`, versionCode 109 / 1.49.23, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.22; `AndroidManifest.xml`,
  `classes.dex` (9,033,084 B, was 9,032,220), `baseline.prof` (2,451 B, was 2,442) and
  `META-INF/version-control-info.textproto` differ; `baseline.profm` and all six library files
  in the APK are byte-identical to v1.49.22.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.22 with its data): the v1.49.23 release APK (versionCode 109, 12,641,805 B) was installed with `adb install -r` over the v1.49.22 app (versionCode 108) on its data (latest valid checkpoint proto_1227_220106, 10 token streams incl. `big_cancel.txt_26549.tokens` (44.0 MB · ~11539448 tokens; the second 44.0 MB stream, `big_cancel.txt_2317.tokens`, was deleted in v1.49.22), vocabulary 11,262 tokens); at cold boot the script's launch dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name), then the system Settings safety screen (`com.android.settings/.Settings$SafetyCenterActivity`, `Device may be at risk`) stayed in front for A0 attempts 1–7; the runner closed `com.android.settings` (`adb shell am force-stop com.android.settings`) and brought the app task to the front, and attempt 8 opened the app's Settings tab; the v1.49.22 launch check had already downloaded v1.49.23 (`Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.23 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, `Last check: 2026-12-27 22:38:30`; A1's 2.3 s wait saw no `Downloading` state because that ready text was already on screen), Check now at 22:45:31 served the cached APK (same ready text, no new download); the v1.49.23 launch check at 22:45:46 and Check now at 22:47:00 showed `Installed: v1.49.23 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.23 (latest release: v1.49.23).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; fresh Quick run (16th history entry): data `input.txt_72666.tokens` (480,812 tokens), vocabulary 11,262 reused, 32 chunks · 512 tokens, READY at 156 s, 3.74 tok/s, 4315 ms/chunk, EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015, 7/7 automatic checks, checkpoint `proto_1227_224816` (64.1 MB); Dashboard history `RUN HISTORY — newest first (6 runs)` with `#1  12-27 22:50 · Quick 32 chunks · fresh weights / 512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015 / 3.74 tok/s · proto_1227_224816 · loss masked to 11,262 ids · same numbers as #2`, while `#2` (22:03, proto_1227_220106, 3.35 tok/s), `#3` (21:11), `#4` and `#5` had no marker; the report (5,847 chars, 99 lines) listed `RUN HISTORY (newest first, 12 runs)` and its only ` · same numbers as` text was on row `#1` (` · same numbers as #2`); Training tab: spinner `input.txt_86849.tokens` (the key saved in v1.49.22), 10 entries, `Delete stream…` enabled; picking `big_cancel.txt_26549.tokens (44.0 MB · ~11539448 tokens)` and tapping `Delete stream…` opened the `Delete token stream` dialog (buttons `CANCEL` / `DELETE`); after `DELETE` the dialog closed, the entry was gone (9 entries), the spinner showed the next older stream `input.txt_86849.tokens` and `Delete stream…` stayed enabled; after Dashboard→Training and Settings→Training the spinner still showed `input.txt_86849.tokens` with 9 entries (the stream shown after the delete, not the newest `input.txt_72666.tokens`); crash buffer 0 lines (`adb logcat -b crash -d`); `EMU1523_EXIT=0`.

### 7. Results
v1.49.23 released: commit `c64c52d`, tag `v1.49.23`, release id `500451329`. After a
delete, a tab switch keeps the stream the spinner moved to (a restart reads the same saved
selection; not exercised on the device); the newest history row names the older run it repeats
when the matching row is shown. The rules are host-tested (4 new tests) and both were
checked on the emulator (see §6). No change to the engine, tokenizer or core.

### 8. What remains unresolved
- Not exercised on the device this round: a process restart after a delete (a tab switch and a
  second tab round-trip were), a repeat marker on a continued run or with the matching row
  outside the shown range, the dialog `CANCEL` path (exercised in v1.49.22), the delete-flow
  toasts.
- The marker uses exact double equality and the 13 history fields only: two runs on different
  streams that happen to share the budget and all four measured numbers would be marked as
  repeats (history entries carry no stream hash). A run that differs by one ulp is not marked.
  The marker is shown for the newest row only, and only when the matching row is inside the
  shown range (6 on the card, 12 in the report).
- The existing history rows on the device were saved by older builds with the same 13 fields;
  they take part in the comparison without migration.
- As in v1.49.22: the `Only internal streams can be deleted here…`, `Delete failed: <name>`,
  `Deleted token stream <name>` and busy-state toasts are not in the UI dumps (host-tested or
  guards only); the ` · cancelling…` job-line suffix, the automatic run's Stop during its
  tokenize step, the SAF streaming cancel path and tapping `Install update` through the system
  installer remain as before.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.22: Delete stream — remove an internal token stream from the Training tab

### 1. What problem or opportunity was identified
Token streams accumulate in the app's internal `tokenized/` folder and the app had no way to
remove one. The AVD held ten streams: two 44.0 MB streams from the full tokenizes of the
25,669,456-byte raw file `big_cancel.txt` and eight 1.8 MB streams of `input.txt` (480,812 ids
each). The only way to reclaim the space was to clear the app data, which also removes the
vocabulary, the saved results, the history and every checkpoint. Data management and storage
efficiency are standing responsibilities, and the v1.49.21 audit advised the next code pass to
add a real capability or user-visible item instead of another refactor-only round. This round
adds a Delete stream action to the Training tab.

### 2. What was investigated
`TrainingScreen.kt` (the Token stream card: `build()`, `refreshTokens()`, `TokenPick`,
`selectedTokenKey`, `restoreIndex`, the `refresh()` job snapshot), `Engine.tokenizedDir()`
(`filesDir/tokenized`: internal streams are regular `File`s; microSD/SAF streams come from
`Storage.safTokenDocs` as documents with a URI and no internal file), the Checkpoints card's
`Delete` dialog (the AlertDialog pattern), `TokenizeJob.isRunning(state)` (the busy rule of
v1.49.21), and what depends on a stream: a continued automatic run compares the checkpoint's
recorded stream identity (`AutoPrototype.findTokenStream`, `PrototypeFormat.streamMismatchError`)
and the datasets manifest stores a `tokenName` hint that nothing reads back. The device check
of this round also lists the ten streams on the AVD (`[internal] big_cancel.txt_26549.tokens
(44.0 MB · ~11539448 tokens)` and `big_cancel.txt_2317.tokens`).

### 3. What changes were implemented
- `TokenStreams.kt` (new, 58 lines): `disabledReason(tokenizing, training, hasStream)` returns
  the tokenization message first, then the training message, then `No token stream selected`,
  else null; `notDeletableReason(internal)` returns the microSD/SAF message for a document;
  `nextKeyAfterDelete(keys, removedPos)` returns the next older stream key, else the newer one
  for the oldest stream, null for a single/empty list or an invalid position; `deleteMessage`
  and `deletedNote` hold the dialog and toast texts.
- `TrainingScreen.kt` (665 lines, was 627): field `deleteTokBtn`, a new row in the Token stream
  card (`Delete stream…`), `confirmDeleteStream()`, `deleteStream(key, f)`, and one line in
  `refresh()` that sets `deleteTokBtn.isEnabled` from `TokenStreams.disabledReason(running,
  Engine.training, tokenFiles.getOrNull(tokenSpinner.selectedItemPosition) != null) == null`.
- `TokenStreamsTest.kt` (new, 86 lines): 10 tests.
- `app/build.gradle.kts`: versionCode 108, versionName 1.49.22; `dist/IMA-Trainer-1.49.22.apk`.

### 4. Which files and components were affected
Kotlin: `TokenStreams.kt` (new), `TrainingScreen.kt`; tests: `TokenStreamsTest.kt` (new);
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.22.apk`; docs. No Rust, engine, tokenizer,
storage or data-format change.

### 5. Why the chosen implementation was appropriate
The decisions live in a small pure object with host tests, and the screen keeps only what
needs a device: widgets, dialog and `File.delete()`. The button state and the tap guard call
the same `disabledReason`, so the busy rule exists once; `TokenizeJob.isRunning(job)` stays the
one running-job snapshot (v1.49.21). The busy rule is checked again at the `Delete` tap because
a tokenization job or a training run can start while the dialog is open. The next selection
comes from an explicit rule instead of the clamp side effect of `restoreIndex`. Only internal
streams are deleted: a SAF document belongs to the storage folder permission model and is left
in the file manager, and the toast says so. The dialog states both consequences (the file is
gone permanently; a continued run from a checkpoint that recorded the stream is refused), and
the manifest's `tokenName` hint is not rewritten because nothing reads it back and the raw file
can be tokenized again.

### 6. What tests or checks were performed
- Host JVM: 256 tests in 34 classes, 0 failed (`TokenStreamsTest` 10, `TokenizeJobTest` 15).
- Build 554: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in
  7m 23s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run passed).
- Rust: not re-run (no Rust file changed since v1.49.19); `appcore/` stays at 85 host tests,
  `ima_core` 0.21.1; `tokenizer/` unchanged.
- APK: 12,640,929 B, SHA-256 `e1516f0f30d67ddc1b3fedfceaa9af1b9c1a9086c146a48d9e9e3224fc237ebb`, versionCode 108 / 1.49.22, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.21; `AndroidManifest.xml`,
  `classes.dex` (9,032,220 B, was 9,028,692), `baseline.prof` (2,442 B, was 2,459),
  `baseline.profm` (229 B, was 228) and `META-INF/version-control-info.textproto` differ; all
  six library files in the APK are byte-identical to v1.49.21.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.21 with its data): the v1.49.22 release APK (versionCode 108, 12,640,929 B) was installed with `adb install -r` over the v1.49.21 app (versionCode 107) on its data (latest valid checkpoint proto_1227_210851, 10 token streams: input.txt_29528.tokens, input.txt_95819.tokens, input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens (44.0 MB · ~11539448 tokens each), input.txt_86849.tokens and auto_1227_094921.tokens (1.8 MB · ~480812 tokens each), vocabulary 11,262 tokens); the v1.49.21 launch check at 21:50:10 downloaded v1.49.22 (the card then read `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 21:50:10`), Check now at 21:52:52 served the cached APK (`Update v1.49.22 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.22 launch check at 21:53:08 and Check now at 21:54:38 showed `Installed: v1.49.22 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.22 (latest release: v1.49.22).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; at launch the script's dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name) and Settings opened on attempt 1; Training tab, Token stream card before any job: `Tokenize raw file…` enabled, `Delete stream…` present and enabled, no `Cancel tokenization` button and no job line, 10 streams listed with `input.txt_29528.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was on the device; `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens` (script t=4.5 s) and both `Tokenize raw file…` and `Delete stream…` read `enabled=false` during the job; a tap on the disabled `Tokenize raw file…` button at t=10.9 s opened no picker and the job continued with `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`; `Cancel tokenization` was tapped: the job line became `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 text tokens)`, the Cancel button was gone 4.5 s after the tap, `Tokenize raw file…` and `Delete stream…` read `enabled=true` again, the spinner still listed its 10 entries with the selected stream unchanged (`input.txt_29528.tokens`) and no big_cancel stream was added; the Run control card's state line read `State: idle`; a normal tokenize of `input.txt` (1.1 MB) added `input.txt_72666.tokens` with the job line `Tokenized input.txt: 479873 text tokens → input.txt_72666.tokens · parallel, 4 threads, 1068 ms` (spinner then 11 entries, new stream selected, `Delete stream…` enabled); `big_cancel.txt_2317.tokens` (44.0 MB) was then picked from the spinner (the spinner showed it, `Delete stream…` enabled) and `Delete stream…` was tapped: the dialog `Delete token stream` read `Delete big_cancel.txt_2317.tokens (44.0 MB)?` / `This removes the internal token stream file permanently.` / `A continued run from a checkpoint that recorded this stream is refused with a clear error.` with buttons `CANCEL` and `DELETE`; on the follow-up probe `CANCEL` closed the dialog and left the spinner and its 11 entries unchanged (target present); `DELETE` closed the dialog, the spinner moved to the next older stream `[internal] input.txt_86849.tokens (1.8 MB · ~480812 tokens)`, the list then had 10 entries without `big_cancel.txt_2317.tokens`, `Delete stream…` stayed enabled and the job line was unchanged (`Tokenized input.txt: 479873 text tokens → input.txt_72666.tokens · parallel, 4 threads, 1068 ms`); the v1.49.22 app then ran a fresh Quick run on `input.txt_72666.tokens` (480,812 tokens, internal): READY at T+175 s, 32 chunks · 512 tokens · 3.35 tok/s · 4816 ms/chunk, EMA 15.313, next-token 9.162, top-1 2.0%, unseen NLL 9.015 (13.01 bits/token) vs uniform 9.329, checks 7/7, checkpoint `proto_1227_220106`, history #1 `12-27 22:03` (15th run of the device; the report read `RUN HISTORY (newest first, 12 runs)`, the card `RUN HISTORY — newest first (6 runs)`); the main script's crash buffer held 113 lines from two `uiautomator` dump-process crashes (`com.android.commands.uiautomator`; `UiAutomationService … already registered!`; at 22:00:28 and 22:00:54) and no `com.iqmax.ima` entry; the crash buffer was cleared before the probe and held 0 lines after it.

### 7. Results
v1.49.22 released: commit `c767237`, tag `v1.49.22`, release id `500411032`. The
Training tab can remove an internal token stream; the rules are host-tested and the action was
checked on the emulator (see §6). No change to the engine, tokenizer or core.

### 8. What remains unresolved
- The `Only internal streams can be deleted here…` toast (microSD/SAF stream selected) is
  host-tested only: the AVD target is internal storage and it holds no SAF/microSD stream (and
  toasts are not in the UI dumps).
- The `Delete failed: <name>` toast (a failing `File.delete()`) and the busy-state toasts
  (`Tokenization is running…`, `Training is running: stop it before deleting a stream`) are
  guards only: the button is disabled in both states, so a tap cannot reach them; the button
  state during training (rather than only during a tokenization job) was not exercised on the
  device.
- The `Deleted token stream <name>` toast is not in the UI dumps; the spinner, the entry count
  and the next selection show the result of the delete.
- A continued automatic run from a checkpoint whose recorded stream was deleted (the
  stream-mismatch refusal) was not run on the device.
- The ` · cancelling…` job-line suffix, the automatic run's Stop during its tokenize step, the
  SAF streaming cancel path and tapping `Install update` through the system installer remain
  as before (host-tested or code-reviewed only).
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up
The v1.49.22 audit (scores SPEC 8, DESIGN 6, CORRECTNESS 7, QUALITY 6) found no defect in the
code on the exercised path, confirmed the device values against `emu1522.log`, `probe1522.log`
and `crash1522.txt`, and re-read the texts. Fixed here in the docs and the release body (no code,
APK or tag change):
- `README.md`: the Releases table has 108 rows, so the sentence under it reads "All 108 releases
  are signed with the same key" (was "All thirty-three"); the emulator rows' seam `). the v1.49.`
  is `). The v1.49.` (5 rows).
- The launch ANR sentence claimed "an ANR dialog of another process"; the log only shows the
  script's `tap Close app` and does not record the process. It now says: at launch the script's
  dialog loop tapped `Close app` on an ANR dialog (the log does not record the process name) and
  Settings opened on attempt 1. Corrected in CHANGELOG, §6 above, PROJECT_STATUS, TESTING,
  README and the release body.
- The crash-buffer sentence said the uiautomator dumps overlapped "around the dialog steps"; the
  evidence is the two crash timestamps. It now states the facts: two
  `com.android.commands.uiautomator` dump-process crashes (`UiAutomationService … already
  registered!`) at 22:00:28 and 22:00:54, 113 lines, no `com.iqmax.ima` entry.
- `AUDIT_PENDING` is replaced in the release body.
Queued for the next code pass (each needs a new version and APK, so none is done in this
docs-only pass):
- `saveExtras()` after `refreshTokens(next)` in `deleteStream()`: the persisted `tokenKey` keeps
  the deleted path, so after a tab switch or restart the spinner falls back to position 0 (the
  newest stream) instead of the stream shown right after the delete. This is the one behaviour
  gap the audit found; the delete itself is correct.
- `confirmDeleteStream()`: the unreachable `if (pick == null) return` line, and passing the
  `TokenPick` instead of re-deriving the position with `keys.indexOf(key)`.
- `TokenStreams.kt` KDoc: the opening sentence about the 4.0 MB raw file reads wrong.
- `TokenStreamsTest`: drop two filler assertions.
- `TrainingScreen.kt` is 665 lines with six jobs; split its cards before the next feature there.
The audit's advice for the next code pass: priority 2 (the learning lever), not another
stream-management tweak.

---

## 2026-12-27 — v1.49.21: one TokenizeJob.isRunning rule, tokenize failure line proven on the device

### 1. What problem or opportunity was identified
The v1.49.20 audit queued three items: the one-job predicate existed twice in
`TrainingScreen` (`job.phase != TokenizeJob.Phase.RUNNING` in `refresh()` and
`TokenizeJob.active` in `tokenizeRaw()`), the raw picker's `srcTotal` expression was dense, and
the tokenize failure line (`Tokenization failed: <file>: <error>`) had been host-tested only
since v1.49.17 because no tokenize failure had been provoked on the device. It also noted
that the `PrototypeStore` KDoc still named the removed `HISTORY_MAX` constant. This round
closes the three code items and provokes the failure path on the emulator.

### 2. What was investigated
`TokenizeJob.kt` (`active`, `begin`, `progress`, `requestCancel`, `statusLine`),
`TrainingScreen.kt` (`tokenizeRaw()`, the raw picker callback, `refresh()`),
`Tokenizer.encodeFileParallel` and the Rust `encode_file_streaming_fmt` (opens the input first
with `open <path>: <error>`, writes `<out>.tmp`, removes it on error), `PrototypeStore.kt`
KDoc, `appcore/src/protohistory.rs` (`MAX = 12`) and `TokenizeJobTest.kt`.

### 3. What changes were implemented
- `TokenizeJob.kt` (136 lines, was 127): `fun isRunning(s: State = state): Boolean =
  s.phase == Phase.RUNNING`; `active` is `isRunning()`; `progress()` and `requestCancel()` use
  `isRunning(s)`.
- `TrainingScreen.kt` (627 lines, was 626): `refresh()` reads
  `val running = TokenizeJob.isRunning(job)` once for the Cancel button and
  `tokenizeRawBtn.isEnabled = !running`; `srcTotal = (srcFile?.length() ?: srcDoc?.length()
  ?: 0L).coerceAtLeast(0L)`.
- `PrototypeStore.kt` (124 lines, was 123): KDoc names 12 runs (`MAX` in
  `appcore/src/protohistory.rs`).
- `TokenizeJobTest.kt` (259 lines, was 242): new `isRunningIsTrueOnlyForTheRunningPhase`
  (14 → 15 tests).
- `app/build.gradle.kts`: versionCode 107, versionName 1.49.21; `dist/IMA-Trainer-1.49.21.apk`.

### 4. Which files and components were affected
Kotlin: `TokenizeJob.kt`, `TrainingScreen.kt`, `PrototypeStore.kt` (KDoc only); tests:
`TokenizeJobTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.21.apk`; docs. No Rust,
engine, tokenizer, storage or data-format change.

### 5. Why the chosen implementation was appropriate
One predicate in `TokenizeJob` removes the second copy of the one-job rule from the screen and
keeps it next to the state it reads; `active` stays as the no-argument form. The picker
expression with `?.` gives the same value for a file, a document or neither without the
nested `if`/`else`. No behaviour change in the app. The failure path needed no code change:
the parallel encoder reports the missing file with the path and the OS error and removes its
`.tmp` file, and the screen already ends the job as FAILED, re-enables the button and adds no
stream.

### 6. What tests or checks were performed
- Host JVM: 246 tests in 33 classes, 0 failed (`TokenizeJobTest` 15).
- Build 553: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 27s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run
  passed).
- Rust: not re-run (no Rust file changed since v1.49.19); `appcore/` stays at 85 host tests,
  `ima_core` 0.21.1; `tokenizer/` unchanged.
- APK: 12,637,421 B, SHA-256 `398fad479b965bacb4093dd586055a687d2445e2d5a97a59d2835fc022c6934f`, versionCode 107 / 1.49.21, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.20; `AndroidManifest.xml`,
  `classes.dex` (9,028,692 B, was 9,028,532), `baseline.prof` (2,459 B, was 2,445) and
  `META-INF/version-control-info.textproto` differ; all six library files in the APK are
  byte-identical to v1.49.20.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.20 with its data): the v1.49.21 release APK (versionCode 107, 12,637,421 B) was installed with `adb install -r` over the v1.49.20 app (versionCode 106) on its data (checkpoint proto_1227_202129, 9 token streams: input.txt_95819.tokens, input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.20 launch check at 20:57:56 downloaded v1.49.21 (the card then read `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.21 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 20:57:56`), Check now at 21:02:02 served the cached APK (`Update v1.49.21 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.21 launch check at 21:02:30 and Check now at 21:03:49 showed `Installed: v1.49.21 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.21 (latest release: v1.49.21).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the first Settings attempt met the boot-time ANR dialogs of Pixel Launcher and System UI (the script tapped `Close app` on both) and Settings opened on attempt 2; Training tab, Token stream card before any job (fresh app process): `Tokenize raw file…` enabled, no `Cancel tokenization` button and no job line, 9 streams listed with `input.txt_95819.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was on the device; `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 4.0 MB / 25.5 MB → 1803330 text tokens` (script t=6.2 s) and `Tokenize raw file…` read `enabled=false` during the job; a tap on the disabled button at t=10.6 s opened no picker (dialog absent) and the job continued with `Tokenizing big_cancel.txt: 12.0 MB / 25.5 MB → 5412105 text tokens`; `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)`, the Cancel button was gone 3.7 s after the tap, `Tokenize raw file…` read `enabled=true` again, the spinner still listed its 9 entries with the selected stream unchanged (`[internal] input.txt_95819.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_29528.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_29528.tokens · parallel, 4 threads, 961 ms`, the spinner then listed 10 entries (the new stream first), `Tokenize raw file…` stayed enabled and no Cancel button was shown after the jobs; the v1.49.21 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 167 s, 3.55 tok/s, 4559 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_210851` (64.1 MB), history entry #1 `12-27 21:11` (the 14th run on the device; the stored history keeps the newest 12), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; the failure path was then provoked on the device in a follow-up probe on the same session: the main script's failed-tokenize block first found no `probe_fail.txt` in the picker (its boot-time push had failed while the storage was not ready yet — `adb shell ls` returned nothing at that moment), so the probe pushed a 4096-byte raw file `probe_fail.txt` again (`push rc 0`, `1 file pushed, 0 skipped … (4096 bytes)`), `Tokenize raw file…` then listed `[internal] input.txt (1.1 MB)`, `[internal] big_cancel.txt (25.5 MB)` and `[internal] probe_fail.txt (4.0 KB)`, the file was removed from the raw folder while the picker was open (`rm` → `removed`), its listed item was tapped and at t=3.3 s the job line read `Tokenization failed: probe_fail.txt: open /storage/emulated/0/Android/data/com.iqmax.ima/files/raw/probe_fail.txt: No such file or directory (os error 2)` with `Tokenize raw file… enabled='true'`, no Cancel button, the spinner still 10 entries with the selected stream unchanged (`input.txt_29528.tokens`), no probe_fail stream and no new stream entry, the Run control card's state line read `State: done` (training state only) and the crash buffer 0 lines; no `Tokenizing probe_fail.txt: 0 B → 0 text tokens` running line was captured for the failing job (it had already failed at the first dump, t=3.3 s; the `0 B` form without a total was captured in v1.49.19 and is host-tested); arm64 and a physical phone were not tested.

### 7. Results
v1.49.21 released: commit `c88a506`, tag `v1.49.21`, release id `500370336`. The
tokenize job has one running-phase rule, and the failure line was seen on the device for the
first time: `Tokenization failed: probe_fail.txt: open /storage/emulated/0/Android/data/
com.iqmax.ima/files/raw/probe_fail.txt: No such file or directory (os error 2)`. No behaviour
change in the app.

### 8. What remains unresolved
- The running line of a failing job (`Tokenizing probe_fail.txt: 0 B → 0 text tokens`) was not
  captured on the device (the job had already failed at the first dump, t=3.3 s); the `0 B`
  form is host-tested and was captured in v1.49.19.
- The `Tokenization failed: …` and `Tokenized: …` toasts are not in the UI dumps.
- The `Tokenization is already running` toast is a guard only (the button is disabled while a
  job runs); it was not exercised on the device.
- The ` · cancelling…` job-line suffix was not captured on the device (host-tested; the
  `Cancelling…` button text was captured in v1.49.20).
- The automatic run's Stop during its tokenize step and the SAF (microSD) streaming cancel path
  remain code-reviewed only.
- `libima_tokenizer.so` still contains the old `nativeEncodeFile` export without a Kotlin caller.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up
The v1.49.21 audit found no defect in the changed code and re-ran `:app:testDebugUnitTest`
(246 tests in 33 classes, 0 failed); it checked the APK, the library hashes and every quoted
device value against the emulator logs. Fixed here in the docs and the release body (no code,
APK or tag change):
- `FEATURES.md` row 63: the seam read `host-tested only). ; v1.49.21: v1.49.21:`; it now
  reads `host-tested only); v1.49.21:`.
- The emulator text said "the `0 B` form was captured in v1.49.20"; v1.49.20 captured
  `0 B / 25.5 MB → 0 text tokens` (with the source size), and the total-less `0 B → 0 text
  tokens` line was captured in v1.49.19 (`emu1519.log`: `Tokenizing big_cancel.txt: 0 B → 0
  text tokens`). Corrected in CHANGELOG, PROJECT_STATUS, TESTING, README, §8 above and the
  release body.
- The boot-time ANR sentence had the order wrong: the app was launched first, then the first
  Settings attempt met the ANR dialogs of Pixel Launcher and System UI (the script tapped
  `Close app` on both) and Settings opened on attempt 2. Corrected in the same places.
- `AUDIT_PENDING` is replaced in the release body.
Considered and not done: the two-word line wrap in the `PrototypeStore.kt` KDoc (cosmetic;
the released APK and the tag `v1.49.21` stay unchanged) and merging `active` with
`isRunning(state)` into one public name (the audit's minor design note; behaviour is the
same). Queued: the next code pass should target a real capability — priority 2 (learning) or
another user-visible item — not another refactor-only round.

---

## 2026-12-27 — v1.49.20: tokenize job running line with the source size, Tokenize button disabled during a job

### 1. What problem or opportunity was identified
The v1.49.19 audit advised against further cleanup-only rounds and named device evidence for the
paths still labelled "not exercised" as the next useful step (the second-start refusal or a
provoked failure line). This round instead chose a small display change in the same Token
stream card and left those paths open. Two small gaps in the Token stream card: while a long
raw file is tokenized, the job line
(`Tokenizing big_cancel.txt: 8.0 MB → 3607940 text tokens`) shows the bytes read but not the
size of the source, so the user cannot tell how far the job is; and the `Tokenize raw file…`
button looks active while a job runs, though `tokenizeRaw()` only answers such a tap with the
toast `Tokenization is already running`.

### 2. What was investigated
`TokenizeJob.kt` (`State`, `begin`, `progress`, `runningLine`, `statusLine`), `TrainingScreen.kt`
(the Token stream card in `build()`, `tokenizeRaw()`, `refresh()`), `TokenizeJobTest.kt`, the
emulator scripts (T section: cancel and normal tokenize; probe: cancel on a progress line) and
the docs that quote the running line (`ARCHITECTURE.md`, `FEATURES.md`, `TESTING.md`,
`PROJECT_STATUS.md`, `README.md`, `RUST_MIGRATION.md`).

### 3. What changes were implemented
- `TokenizeJob.kt`: `State.total: Long = 0L` (source size in bytes; 0 = unknown);
  `begin(label, total = 0L)` stores `total.coerceAtLeast(0L)`; `runningLine()` shows
  `<read> / <total>` when `total > 0`, else the old `<read>` form.
- `TrainingScreen.kt`: `tokenizeRawBtn` keeps the `Tokenize raw file…` button; the picker passes
  `srcFile.length()` / `srcDoc.length()` as `total`; `refresh()` sets
  `tokenizeRawBtn.isEnabled = job.phase != TokenizeJob.Phase.RUNNING` from the same snapshot as
  the Cancel button and the job line.
- Tests: `TokenizeJobTest` 13 → 14 tests (new `runningLineShowsTheReadBytesAndTheSourceSize`;
  `beginClaimsTheJobOnceAndClearsTheLastResult` checks `total` set and cleared).
- `app/build.gradle.kts`: versionCode 106, versionName 1.49.20; `dist/IMA-Trainer-1.49.20.apk`.

### 4. Which files and components were affected
Kotlin: `TokenizeJob.kt`, `TrainingScreen.kt`; tests: `TokenizeJobTest.kt`;
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.20.apk`; docs (README, CHANGELOG,
DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION). No Rust,
engine, tokenizer, storage or data-format change.

### 5. Why the chosen implementation was appropriate
`total` belongs to the job snapshot like `label`, so `statusLine(state)` stays a pure formatter
and the screen keeps one state read. The size comes from the same value the picker label already
shows (`[internal] big_cancel.txt (25.5 MB)`), and 0 (unknown SAF documents) keeps the previous
text. Disabling the button in `refresh()` uses the snapshot the screen already takes and makes
the one-job rule visible; the toast guard stays for a tap in the same frame.

### 6. What tests or checks were performed
- Host JVM: 245 tests in 33 classes, 0 failed (`TokenizeJobTest` 14).
- Build 552: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 42s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run
  passed).
- Rust: not re-run (no Rust file changed since v1.49.19); `appcore/` stays at 85 host tests,
  `ima_core` 0.21.1; `tokenizer/` unchanged.
- APK: 12,637,245 B, SHA-256 `32cc9b0a276d615571faacd016cb99dd9909d806815c4853aa28f4b3bb1c15b8`, versionCode 106 / 1.49.20, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.19; `AndroidManifest.xml`,
  `classes.dex` (9,028,532 B, was 9,027,760), `baseline.prof` (2,445 B, was 2,447) and
  `META-INF/version-control-info.textproto` differ; all four prebuilt libraries inside the
  APK are byte-identical to v1.49.19.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.19 with its data): the v1.49.20 release APK (versionCode 106, 12,637,245 B) was installed with `adb install -r` over the v1.49.19 app (versionCode 105) on its data (checkpoint proto_1227_192947, 8 token streams: input.txt_92727.tokens, input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.19 launch check at 20:12:13 downloaded v1.49.20 (the card then read `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.20 downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 20:12:13`), Check now at 20:15:13 served the cached APK (`Update v1.49.20 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.20 launch check at 20:15:31 and Check now at 20:16:47 showed `Installed: v1.49.20 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.20 (latest release: v1.49.20).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the script tapped `Close app` on two boot-time ANR dialogs right after the second boot (as on the earlier boots; the crash buffer (`logcat -b crash`) had 0 lines at the end); Training tab, Token stream card before any job (fresh app process): `Tokenize raw file…` enabled, no `Cancel tokenization` button and no job line, 8 streams listed with `input.txt_92727.tokens` selected; the 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder by the script and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B / 25.5 MB → 0 text tokens` (script t=5.6 s) and `Tokenize raw file…` read `enabled=false` during the job; a tap on the disabled button at t=10.6 s opened no picker (dialog absent) and the job continued with `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens`; `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 text tokens)`, the Cancel button was gone 4.3 s after the tap, `Tokenize raw file…` read `enabled=true` again, the spinner still listed its 8 entries with the selected stream unchanged (`[internal] input.txt_92727.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_95819.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_95819.tokens · parallel, 4 threads, 928 ms`, the spinner then listed 9 entries (the new stream first), `Tokenize raw file…` stayed enabled and no Cancel button was shown after the jobs; the v1.49.20 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 154 s, 3.70 tok/s, 4385 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_202129` (64.1 MB), history entry #1 `12-27 20:24` (the 13th run on the device; the stored history keeps the newest 12), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 8.0 MB / 25.5 MB → 3607940 text tokens` line: it showed the button text `Cancelling…` after its Cancel tap (t=13.5 s) and `Tokenization cancelled: big_cancel.txt (17.0 MB read, 7669024 text tokens)` with the cancel button gone (the probe's cancel arrived at 17.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested; the first cold boot after the publish hit a boot storm (ANR dialogs for System UI and IMA Trainer — `Input dispatching timed out (d9a8e54 com.iqmax.ima/com.iqmax.ima.MainActivity is not responding. Waited 5012ms for FocusEvent(hasFocus=true))`; in that boot the phone process failed to complete startup, `com.google.android.as` ANR'd, and GMS and Settings were killed during startup); the emulator was restarted with a 45 s post-boot settle and the second boot (described above) was clean.

### 7. Results
v1.49.20 released: commit `69b7f35`, tag `v1.49.20`, release id `500327523`. The
running job line shows the read bytes and the source size, and the Tokenize button is disabled
while a job runs. No behaviour change outside the tokenize job display and the button state.

### 8. What remains unresolved
- The failure line (`Tokenization failed: <file>: <error>`) remains host-tested only (no
  tokenize failure was provoked on the device).
- The `Tokenization is already running` toast is now a guard only (the button is disabled while
  a job runs); it was not exercised on the device.
- The automatic run's Stop during its tokenize step and the SAF (microSD) streaming cancel path
  remain code-reviewed only.
- `libima_tokenizer.so` still contains the old `nativeEncodeFile` export without a Kotlin caller.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up
The v1.49.20 audit found no defect in the app code (`State.total`, the `begin(label, total)`
clamp, `runningLine()` with and without a source size, and `refresh()` reading
`job.phase != TokenizeJob.Phase.RUNNING` for `tokenizeRawBtn` held; the audit re-ran
`:app:testDebugUnitTest` — 245 tests in 33 classes, 0 failed — and checked the APK, the
library hashes and every quoted device value against the emulator log). Fixed here in the
docs and the release body (no code, APK or tag change):
- `FEATURES.md` row 63: the stray `). ; v1.49.20:` became `); v1.49.20:`; the row's trailing
  `Not captured on the device:` list no longer names the `Cancelling…` button text (the probe
  captured it in v1.49.20) and the second-start refusal is described as the toast guard only.
- §1: the v1.49.19 audit named device evidence for the unexercised paths (the second-start
  refusal or a provoked failure line); the display change was this round's choice and those
  paths stay open.
- The emulator text said "no `FATAL EXCEPTION` in the log"; the script reads only the crash
  buffer (`logcat -b crash`, 0 lines). The boot-storm note now matches logcat: the phone
  process failed to complete startup, `com.google.android.as` ANR'd, and GMS and Settings
  were killed during startup. Corrected in CHANGELOG, PROJECT_STATUS, TESTING, README and
  the release body.
- `ARCHITECTURE.md`: the two `PrototypeStore` `HISTORY_MAX = 12` mentions now name the real
  cap (`MAX = 12` in `appcore/src/protohistory.rs` since v1.49.8). The KDoc at the top of
  `PrototypeStore.kt` still says `HISTORY_MAX` (comment only; not changed — the APK and the
  tag `v1.49.20` are unchanged).
- `AUDIT_PENDING` is replaced in the release body.
Queued for the next code pass (audit's notes, none blocking): the one-job predicate now
exists twice in `TrainingScreen` (`job.phase != TokenizeJob.Phase.RUNNING` in `refresh()`
and `TokenizeJob.active` in `tokenizeRaw()`) and the raw picker's `srcTotal` expression is
dense. The audit advised no further display-polish round: the next code pass should target a
real item — a provoked tokenize failure line on the device, or priority 2 (learning).

---

## 2026-12-27 — v1.49.19: dead helper removal, named byte switch constants, one job snapshot in refresh

### 1. What problem or opportunity was identified
The v1.49.18 audit queued three minor items and found no code defect: (a) the two byte-size
switch thresholds were unnamed literals in two files (`Ui.kt` and `appcore/src/lib.rs`), with
the derivation only in comments; (b) `TrainingScreen.refresh()` read `TokenizeJob.active` twice
and `TokenizeJob.cancelRequested` twice as separate getter calls instead of one snapshot — the
pattern the refactor had removed from `statusLine()`; (c) the `FmtBytesTest` case
`valuesAwayFromTheBoundariesKeepTheirUnit` partly repeated values that `DownloadTextTest`
already pins (200.0 KB, 1.1 MB, 1.50 GB) and partly held the only assertion for 12.0 MB and
2.50 GB. A call-graph scan in the same pass found four dead helpers: `fmtNum` in `Ui.kt` (no
callers; it also still rounded `999,960` to `1000.0K`) and the
path helpers `stateFile`, `historyFile` and `manualCheckFile` in `PrototypeStore.kt` (no
callers; the store uses `Engine.logsDir()` directly).

### 2. What was investigated
`Ui.kt` (`fmtNum`, `fmtBytes`), `appcore/src/lib.rs` (`fmt_bytes`, its test, `version()`),
`TokenizeJob.kt` (`statusLine()`), `TrainingScreen.kt` (`refresh()` and the Cancel button),
`PrototypeStore.kt` (the three path helpers and every caller), `FmtBytesTest.kt`,
`TokenizeJobTest.kt`, `DownloadTextTest.kt`, and the docs that name these functions
(`ARCHITECTURE.md`, `TESTING.md`, `FEATURES.md`, `README.md`, `RUST_MIGRATION.md`).

### 3. What changes were implemented
- `Ui.kt`: removed the unused `fmtNum`; `fmtBytes` uses private constants `BYTES_KB = 1024L`,
  `BYTES_MB_SWITCH = 1_048_525L`, `BYTES_GB_SWITCH = 1_073_689_396L`.
- `appcore/src/lib.rs`: `fmt_bytes` uses the named constants `BYTES_KB = 1024`,
  `BYTES_MB_SWITCH = 1_048_525`, `BYTES_GB_SWITCH = 1_073_689_396`; the test checks that each
  constant is the switch point (one byte below reads the lower unit); `version()` expects
  `ima_core 0.21.1 (Rust)`; `Cargo.toml` / `Cargo.lock` 0.21.1; both Android core libraries
  rebuilt.
- `TokenizeJob.kt`: `statusLine(s: State = state)`.
- `TrainingScreen.kt`: `refresh()` takes `val job = TokenizeJob.state` once and uses it for the
  Cancel button and `TokenizeJob.statusLine(job)`.
- `PrototypeStore.kt`: removed `stateFile`, `historyFile`, `manualCheckFile`.
- Tests: `FmtBytesTest` 5 → 4 tests: the away-from-the-boundary test was dropped and the
  sub-KiB test got the last KB value (`1_048_524` → `1023.9 KB`); in build 551 the dropped
  test's 12.0 MB and 2.50 GB assertions were not moved (see §9); `TokenizeJobTest` 12 → 13 tests
  (new `statusLineFormatsTheGivenSnapshot`); 244 tests in 33 classes (unchanged total).
- `app/build.gradle.kts`: versionCode 105, versionName 1.49.19; `dist/IMA-Trainer-1.49.19.apk`.

### 4. Which files and components were affected
Kotlin: `Ui.kt`, `TokenizeJob.kt`, `TrainingScreen.kt`, `PrototypeStore.kt`; tests:
`FmtBytesTest.kt`, `TokenizeJobTest.kt`; Rust core: `appcore/src/lib.rs`, `appcore/Cargo.toml`,
`appcore/Cargo.lock`; Android libraries: `jniLibs/arm64-v8a/libima_core.so`,
`jniLibs/x86_64/libima_core.so`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.19.apk`; docs
(README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING,
RUST_MIGRATION). No behaviour change; no engine, tokenizer, storage or data-format change.

### 5. Why the chosen implementation was appropriate
Named constants put the derivation in one place per language and let the Rust test tie each
constant to the value the function switches at. Passing the snapshot to `statusLine` keeps the
pure formatter and lets the screen use one read for the button and the text, without a second
state holder. The dead helpers are removed instead of documented: `fmtNum` had no caller and
an old rounding rule, and the three `PrototypeStore` path getters had no caller since the
store was rewritten around `Engine.logsDir()`. Removing them changes no file, key or text.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline` in `appcore/`: 85 passed, 0 failed on the Windows host
  (`ima_core` 0.21.1); `fmt_bytes_promotes_before_1024` also checks `BYTES_KB`,
  `BYTES_MB_SWITCH` and `BYTES_GB_SWITCH`.
- Android core libraries: NDK 28.2.13676358 builds for `aarch64-linux-android` (clang and
  `llvm-ar` for `sha2-asm`) and `x86_64-linux-android`, `llvm-strip --strip-unneeded`, copied
  to `jniLibs`: 780,224 B and 878,408 B.
- Host JVM: 244 tests in 33 classes, 0 failed (`TokenizeJobTest` 13, `FmtBytesTest` 4,
  `DownloadTextTest` 4).
- Build 551: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 52s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0 (first run
  passed).
- APK: 12,636,477 B, SHA-256 `14ae0e61f8a3d5fa9353c379cbc4aa9329c4a36960e71128dfa8375134a3831d`, versionCode 105 / 1.49.19, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.18; `AndroidManifest.xml`,
  `classes.dex` (9,027,760 B, was 9,028,384), `baseline.prof` (2,447 B, was 2,442),
  `META-INF/version-control-info.textproto` and the two `libima_core.so` files differ;
  `libima_engine.so` and `libima_tokenizer.so` are byte-identical inside the APK to v1.49.18;
  packaged core libraries match `jniLibs` (sha256 prefix 0c882c7c7b0fce70 arm64-v8a,
  9e4dfd3d103537ad x86_64).
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.18 with its data): the v1.49.19 release APK (versionCode 105, 12,636,477 B) was installed with `adb install -r` over the v1.49.18 app (versionCode 104) on its data (checkpoint proto_1227_184601, 7 token streams: input.txt_68638.tokens, input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.18 launch check at 19:20:34 downloaded v1.49.19 (the card then read `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 19:20:34`), Check now at 19:23:34 served the cached APK (`Update v1.49.19 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.19 launch check at 19:23:49 and Check now at 19:25:07 showed `Installed: v1.49.19 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.19 (latest release: v1.49.19).`; Hardware card: `Computed by the Rust core: ima_core 0.21.1 (Rust).`; the script tapped `Close app` twice on the first launch after boot and once on a `System UI isn't responding` dialog during boot-time settings navigation (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; the 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder by the script and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=5.1 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 3.4 s after the tap, the spinner still listed its 7 entries with the selected stream unchanged (`[internal] input.txt_68638.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_92727.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_92727.tokens · parallel, 4 threads, 1022 ms`, the spinner then listed 8 entries (the new stream first) and no Cancel button was shown after the jobs; the v1.49.19 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 152 s, 3.76 tok/s, 4297 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_192947` (64.1 MB), history entry #1 `12-27 19:32` (the 12th run on the device), the report read `RUN HISTORY (newest first, 12 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 8.0 MB → 3607940 text tokens` line: `Tokenization cancelled: big_cancel.txt (17.0 MB read, 7669024 text tokens)`, cancel button gone (the probe's cancel arrived at 17.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested.

### 7. Results
v1.49.19 released: commit `55334eb`, tag `v1.49.19`, release id `500294424`. Four dead
helpers are gone, the byte-size switch points are named constants in both languages (`ima_core`
0.21.1), the Training tab reads one job snapshot, and the test suite has the same size (four
`FmtBytesTest` cases; see §9 for the audit follow-up). No behaviour change in the app.

### 8. What remains unresolved
- The failure line (`Tokenization failed: <file>: <error>`) and the failure toast remain
  host-tested only (no tokenize failure was provoked on the device).
- The automatic run's Stop during its tokenize step and the SAF (microSD) streaming cancel path
  remain code-reviewed only (unchanged since v1.49.15).
- `libima_tokenizer.so` still contains the old `nativeEncodeFile` export without a Kotlin caller
  (kept for the old `(JJ)V` callback signature and rollback).
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up
The v1.49.19 audit found no defect in the app code (the removal of `fmtNum` and the three
`PrototypeStore` path helpers, the `BYTES_*` constants, `statusLine(s = state)` and the
one-snapshot `refresh()` held; the audit re-ran `cargo test` — 85 passed — and checked the test
XMLs, the APK, the library hashes and every quoted device value). It found that the
`FmtBytesTest` trim was recorded wrongly and lost coverage: the dropped
`valuesAwayFromTheBoundariesKeepTheirUnit` held four assertions (200.0 KB, 1.1 MB, 12.0 MB,
2.50 GB); only 200.0 KB, 1.1 MB and 1.50 GB were also asserted in
`DownloadTextTest.byteSizesIgnoreTheDefaultLocale`, so 12.0 MB and 2.50 GB had no assertion
left in build 551. The text also said `1_073_741_824` → `1.00 GB` moved into
`mibDoesNotRoundTo1024`; that line was already there. What moved was `1_048_524` →
`1023.9 KB` into the sub-KiB test. Fixed here:
- `FmtBytesTest.kt` (61 lines, still 4 tests): `12.0 MB` and `2.50 GB` restored in
  `mibDoesNotRoundTo1024`; `200.0 KB` and `1.1 MB` added to `kibDoesNotRoundTo1024`; the
  sub-KiB test renamed `bytesAndLastKbValue` (it holds 0/1/1023 B and the last KB value); the
  KDoc corrected (the four tests and their values are listed, no duplicate-coverage claim).
  Test file only: the APK and the tag `v1.49.19` (code commit `55334eb`) are unchanged; the
  test file on `main` is newer than the tag.
- `docs/ARCHITECTURE.md`: the core crate line `ima_core` 0.15.0 → 0.21.1; the
  prebuilt-libraries line "since v1.49.18 (`ima_core` 0.21.0)" → "since v1.49.19 (`ima_core`
  0.21.1)" (sizes unchanged).
- Wording corrected in CHANGELOG, DEVELOPMENT_LOG (§1, §3, §7), PROJECT_STATUS, TESTING,
  RUST_MIGRATION (test sources 5438 → 5443 lines) and the release body; `AUDIT_PENDING` is
  replaced in the release body.
- Considered and not done: renaming the Rust test `fmt_bytes_promotes_before_1024` (it now also
  checks the three constants) and dropping its `BYTES_KB == 1024` self-check — naming only, and
  it would change the released core source.
Checks after the fix: `./gradlew --no-daemon :app:testDebugUnitTest` → BUILD SUCCESSFUL in 53s,
EXIT=0, 244 tests in 33 classes, 0 failed (`FmtBytesTest` 4, `TokenizeJobTest` 13), 0 warnings;
`cargo test` was not re-run (no Rust file changed since build 551). The audit advised no further
no-behaviour-change cleanup rounds; the next code pass should turn an unexercised path into
emulator evidence (the second-start refusal `Tokenization is already running`, or a provoked
tokenize failure line `Tokenization failed: <file>: <error>`).

---

## 2026-12-27 — v1.49.18: byte-size 1024 boundary fix in core and UI, single-snapshot tokenize job state

### 1. What problem or opportunity was identified
The v1.49.17 audit queued these items for this release: `fmtBytes` printed `1024.0 KB` for
bytes just below 1 MiB (seen on the device in the v1.49.17 probe: `Tokenization cancelled:
big_cancel.txt (1024.0 KB read, 450796 text tokens)`) and `1024.0 MB` just below 1 GiB; the
Rust core `fmt_bytes` (manifest, dataset and download texts) had the same thresholds, so it had
to change with the UI or the host parity test would fail; `TokenizeJob` kept six separate
`@Volatile` fields, so a reader could pair an old label with a new byte count; the DONE note and
the toast each repeated the `N text tokens → name$via` format; and `begin("")` threw on the UI
path when a picked document name was empty.

### 2. What was investigated
`Ui.kt` (`fmtBytes` at lines 236-241 before the change), `appcore/src/lib.rs` (`fmt_bytes`,
`fmt_fixed` — half-up rounding like Java `%.Nf` — and `version()` from `CARGO_PKG_VERSION`),
`appcore/src/download.rs` and the other `fmt_bytes` callers, `DownloadTextTest` (compares the UI
`fmtBytes` with the core through `DownloadText.progress`), `TokenizeJob.kt`,
`TrainingScreen.tokenizeRaw()` (the source-name fallback and the DONE note and toast),
`TokenizeJobTest.kt`, the NDK build commands in `docs/RUST_MIGRATION.md`, and the `fmtBytes`
paragraphs in the docs.

### 3. What changes were implemented
- `appcore/src/lib.rs`: `fmt_bytes` switches unit at 1_073_689_396 bytes (GB, was `1 << 30`),
  1_048_525 bytes (MB, was `1 << 20`) and 1024 (KB): where one decimal would round to 1024.0
  (1023.95 × unit, rounded up to whole bytes); new test `fmt_bytes_promotes_before_1024`; the
  `version()` assertion expects `ima_core 0.21.0 (Rust)`; 84 → 85 tests.
- `appcore/Cargo.toml`, `appcore/Cargo.lock`: `ima_core` 0.20.0 → 0.21.0.
- `Ui.kt`: `fmtBytes` with the same two thresholds; KDoc states the rule.
- `TokenizeJob.kt`: one immutable `State` snapshot in a private-set `@Volatile var state`;
  `@Synchronized` `begin`, `progress`, `requestCancel`, `end`; `progress` and `requestCancel`
  ignored unless `RUNNING`; `end(Phase.IDLE)` resets to `State()`; `doneNote(tokens, outName,
  via = "")`; `statusLine()` formats one snapshot.
- `TrainingScreen.kt`: the picked name is `(file?.name ?: doc?.name ?: "").ifEmpty { "raw" }`,
  so `TokenizeJob.begin()` cannot receive an empty name from the picker; the DONE note and the
  toast use `doneNote()`.
- Tests: new `FmtBytesTest` (5 tests); `TokenizeJobTest` 9 → 12 tests; `DownloadTextTest`
  boundary values in the parity loop; 236 → 244 tests in 32 → 33 classes.
- Libraries: `libima_core.so` rebuilt for arm64-v8a and x86_64 (NDK 28.2.13676358, stripped).
- `app/build.gradle.kts`: versionCode 104, versionName 1.49.18; `dist/IMA-Trainer-1.49.18.apk`.

### 4. Which files and components were affected
Rust core: `appcore/src/lib.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`; Android libraries:
`jniLibs/arm64-v8a/libima_core.so`, `jniLibs/x86_64/libima_core.so`; Kotlin: `Ui.kt`,
`TokenizeJob.kt`, `TrainingScreen.kt`; tests: `FmtBytesTest.kt` (new), `TokenizeJobTest.kt`,
`DownloadTextTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.18.apk`; docs (README,
CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).
No engine, tokenizer, storage or data-format change.

### 5. Why the chosen implementation was appropriate
The unit is chosen from the rounded value, not from the raw size: 1023.95 × 1024 and
1023.95 × 1 MiB are the first values one decimal would print as `1024.0`, so the rule makes
`1024.0 KB` and `1024.0 MB` impossible. Integer thresholds give Kotlin and Rust exactly the same
switch points (no floating-point tie), so the core texts and the UI texts stay identical on
every locale. One immutable snapshot removes the multi-field read hazard and the write ordering
inside `begin()`, and `progress`/`requestCancel` gated on `RUNNING` keep a finished result
stable. `doneNote()` gives the job line and the toast one format. The `ifEmpty { "raw" }`
fallback keeps the `begin("")` require as a programming-error guard that the picker cannot hit.

### 6. What tests or checks were performed
- Rust: `cargo test --release --offline` in `appcore/`: 85 passed, 0 failed on the Windows host
  (84 → 85: `fmt_bytes_promotes_before_1024`).
- Android core libraries: `cargo build --release --locked --offline --lib --target
  aarch64-linux-android` (with the NDK clang and `llvm-ar` for `sha2-asm`) and
  `--target x86_64-linux-android`, then `llvm-strip --strip-unneeded`; copied to `jniLibs`.
- Host JVM: 244 tests in 33 classes, 0 failed (`TokenizeJobTest` 12,
  `FmtBytesTest` 5, `DownloadTextTest` 4).
- Build 550: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease`: first run
  failed in 2m 48s (243 tests, 1 failed: `runningLineShowsProgressAndTheCancelRequest` called
  `beginJob()` for the new boundary assertion while the first job was still active); the
  assertion moved into its own test `runningLineUsesTheFixedByteBoundary`; second run BUILD
  SUCCESSFUL in 57s, EXIT=0, `grep -c 'warning'` = 0, `grep -c '^w: '` = 0.
- APK: 12,637,081 B, SHA-256 `0f2b3261203d7c613ce549eba78f2525d36d5bc0eee89e9d4a54414b077e0d47`, versionCode 104 / 1.49.18, minSdk 29, targetSdk 36,
  cert SHA-256 `ee3194a2…40853`; 891 entries like v1.49.17 (none added or removed);
  `AndroidManifest.xml`, `classes.dex` (9,028,384 B, was 9,025,488), `baseline.prof`,
  `baseline.profm`, `META-INF/version-control-info.textproto` and the two `libima_core.so`
  files differ; `libima_engine.so` and `libima_tokenizer.so` are byte-identical to v1.49.17;
  packaged core libraries match `jniLibs` (sha256 prefix 31ae4093f2712cdb arm64-v8a,
  55ecbb986c7cd962 x86_64).
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.17 with its data): the v1.49.18 release APK (versionCode 104, 12,637,081 B) was installed with `adb install -r` over the v1.49.17 app (versionCode 103) on its data (checkpoint proto_1227_180004, 6 token streams: input.txt_8635.tokens, input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.17 launch check at 18:36:51 downloaded v1.49.18 (the card then read `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 18:36:51`), Check now at 18:40:02 served the cached APK (`Update v1.49.18 is downloaded (12.1 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.18 launch check at 18:40:18 and Check now at 18:41:33 showed `Installed: v1.49.18 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.18 (latest release: v1.49.18).`; Hardware card: `Computed by the Rust core: ima_core 0.21.0 (Rust).`; the script tapped one `Close app` dialog button during the first launch after boot (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=3.9 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 3.6 s after the tap, the spinner still listed its 6 entries with the selected stream unchanged (`[internal] input.txt_8635.tokens (1.8 MB · ~480812 tokens)`) and no big_cancel stream was added; the Run control card's state line read `State: idle` (training state only); a normal tokenize of `input.txt` (1.1 MB) ran with the new selected stream `[internal] input.txt_68638.tokens (1.8 MB · ~480812 tokens)` and the job line `Tokenized input.txt: 479873 text tokens → input.txt_68638.tokens · parallel, 4 threads, 810 ms`, the spinner then listed 7 entries (the new stream first) and no Cancel button was shown after the jobs; the v1.49.18 app then ran a fresh Quick run on that stream (`Start: fresh weights`, 32 chunks × 16 tokens): READY after 167 s, 3.41 tok/s, 4757 ms/chunk, unseen NLL 9.015 (uniform 9.329), checks 7/7, checkpoint `proto_1227_184601` (64.1 MB), history entry #1 `12-27 18:48` (the 11th run on the device), the report read `RUN HISTORY (newest first, 11 runs)` and the Dashboard label `RUN HISTORY — newest first (6 runs)`; crash buffer 0 lines; a follow-up probe (same session) cancelled a tokenize of big_cancel.txt at the `Tokenizing big_cancel.txt: 4.0 MB → 1803330 text tokens` line: `Tokenization cancelled: big_cancel.txt (9.0 MB read, 4058427 text tokens)`, cancel button gone (the probe's cancel arrived at 9.0 MB read, so it did not land on a boundary value; the byte boundary is host-tested by `FmtBytesTest`, the Rust test and `DownloadTextTest`); arm64 and a physical phone were not tested.

### 7. Results
v1.49.18 released: commit `0d6a225`, tag `v1.49.18`, release id `500261720`. Byte sizes
never read `1024.0 KB` or `1024.0 MB`; `ima_core` is 0.21.0 with both Android libraries rebuilt;
`TokenizeJob` is one immutable snapshot with `doneNote()`. The byte-size boundary is verified
on the host (Kotlin test, Rust test, core/UI parity test through JNI); the job line is verified
on the host and on the emulator (no boundary value was reached on the device this round).

### 8. What remains unresolved
- The failure line (`Tokenization failed: <file>: <error>`) and the failure toast remain
  host-tested only (no tokenize failure was provoked on the device).
- The automatic run's Stop during its tokenize step and the SAF (microSD) streaming cancel path
  remain code-reviewed only (unchanged since v1.49.15).
- `libima_tokenizer.so` still contains the old `nativeEncodeFile` export without a Kotlin caller
  (kept for the old `(JJ)V` callback signature and rollback).
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up
The v1.49.18 audit found no defect in the changed code (thresholds and rounding parity, the
snapshot gating and `doneNote()` held up; the audit re-ran the new Rust test and checked the
test XMLs, the APK, the library hashes and every quoted device value). Fixed here in the docs
(no code, APK or tag change): the CHANGELOG and release body said `DownloadTextTest` gained
"four boundary values"; the diff adds six values to the loop (`1_048_524`, `1_048_525`,
`1_073_689_395`, `1_073_689_396`, `1_073_741_823`, `1_073_741_824`); §7 above no longer claims
the byte boundary was verified on the emulator (it is host-tested only; the job line is
verified on both). Queued for the next code pass (audit's minor notes, none blocking): name the
two switch thresholds as constants in `fmtBytes` / `fmt_bytes` (the derivation lives in
comments; the parity test guards drift), let `TrainingScreen.refresh()` read one
`TokenizeJob.state` snapshot instead of repeated `active` / `cancelRequested` getters, and
merge the two `FmtBytesTest` cases that repeat values already pinned in `DownloadTextTest`
(`belowOneKibShowsBytes`, `valuesAwayFromTheBoundariesKeepTheirUnit`).

---

## 2026-12-27 — v1.49.17: tokenize job cleanup (typed Phase, file name in the failure line, text-token unit)

### 1. What problem or opportunity was identified
The v1.49.16 audit queued these items for the next code release: `TokenizeJob` kept `active`
beside `phase` (two fields for one fact) and `end(outcome: String)` accepted any string;
`begin()` set `active` before it cleared the last job's text, so a concurrent reader could see
the old label; `Tokenization failed: <error>` dropped the file name when the error text was
present; the done line said `479873 tokens` while the spinner above said `~480812 tokens` for
the same file (text ids vs stream ids incl. markers); `TokenizeJob` lived in `Tokenizer.kt`;
the KDoc of `EncodeProgressCancel` in `Native.kt` was merged into one garbled sentence; and
`TokenizeJobTest` repeated the setup in each test.

### 2. What was investigated
`Tokenizer.kt` (`TokenizeJob`, `encodeFileParallel`), `TrainingScreen.kt` (`tokenizeRaw()`, the
Token stream card, `refresh()`), `Native.kt` (`EncodeProgressCancel`), `TokenizeJobTest.kt`,
`Ui.kt` (`fmtBytes`), the Rust file encoder result (`tokens` = text tokens; the stream adds the
markers) and the `TokenizeJob` paragraphs of the docs.

### 3. What changes were implemented
- `TokenizeJob.kt` (new): `object TokenizeJob` with `enum class Phase { IDLE, RUNNING, DONE,
  CANCELLED, FAILED }`, `phase`, `label`, `bytes`, `tokens`, `cancelRequested`, `note`, `active`
  derived from the phase, `begin(label)` (`require(label.isNotEmpty())`; clears label, bytes,
  tokens, cancel flag and note before `phase = RUNNING`), `progress`, `requestCancel`,
  `end(phase, note)` (`require(phase != Phase.RUNNING)`; `IDLE` clears label, bytes, tokens and
  note), the private `runningLine()` and `statusLine()`.
- Texts: the running, done and cancelled lines count `text tokens` (the spinner's `~N tokens`
  counts stream ids incl. markers); the failure line is `Tokenization failed: <file>: <error>`,
  or `Tokenization failed: <file>` without error text.
- `Tokenizer.kt`: the `TokenizeJob` object is removed (253 → 189 lines).
- `TrainingScreen.kt`: `tokenizeRaw()` uses `TokenizeJob.Phase.*`; the done note and the toast
  say `text tokens`.
- `Native.kt`: the `EncodeProgressCancel` KDoc is rewritten; no code change.
- `TokenizeJobTest.kt`: rewritten for `Phase`; `@Before` reset and `beginJob()` helper; new
  `beginNeedsAFileName` and `endRefusesTheRunningPhase`; 7 → 9 tests.
- `app/build.gradle.kts`: versionCode 103, versionName 1.49.17; `dist/IMA-Trainer-1.49.17.apk`.

### 4. Which files and components were affected
Kotlin: `TokenizeJob.kt` (new), `Tokenizer.kt`, `TrainingScreen.kt`, `Native.kt`; test:
`TokenizeJobTest.kt`; `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.17.apk`; docs (README,
CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).
No Rust, native library, engine or storage change.

### 5. Why the chosen implementation was appropriate
The job has one lifecycle, so a typed phase removes the second `active` field and makes a
misspelled outcome a compile error. The line texts stay pure Kotlin functions of the state and
so stay host-tested. The failure line already knows the source file, so the user sees which
file failed even when the error text is generic. `text tokens` is the encoder's own unit
(`tokens` counts text token ids; the `<bos>` / `<eos>` / code markers are extra ids): the label
explains why the job line number is smaller than the spinner's stream-id estimate above it.

### 6. What tests or checks were performed
- Host JVM: 236 tests in 32 classes, 0 failed (`TokenizeJobTest` 9 tests:
  `beginClaimsTheJobOnceAndClearsTheLastResult`, `beginNeedsAFileName`,
  `cancelRequestNeedsAnActiveJob`, `endRefusesTheRunningPhase`,
  `runningLineShowsProgressAndTheCancelRequest`, `statusLineIsEmptyWhenIdleOrCleared`,
  `statusLineShowsTheDoneResult`, `statusLineShowsCancelledWithTheProgressReached`,
  `statusLineShowsTheFailureTextWithTheFileName`).
- Build 549: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 50s, EXIT=0, 0 warning lines. The first run failed one new test
  (`beginNeedsAFileName`: `end()` without an outcome kept the last label); `end(Phase.IDLE)` now
  clears label, bytes and tokens, and the rerun passed.
- Libraries: unchanged; `libima_engine.so`, `libima_core.so` and `libima_tokenizer.so` inside the
  new APK are byte-identical to v1.49.16; the packaged core and tokenizer libraries match
  `jniLibs`.
- APK: 12,634,261 B, SHA-256 `71415f8a52094eb6267964ba6a44bfb2d46f580a9e1316f5f7da96a90dd36333`, versionCode 103 / 1.49.17, cert unchanged; only
  `classes.dex`, `AndroidManifest.xml`, `baseline.prof`, `baseline.profm` and
  `META-INF/version-control-info.textproto` differ from the v1.49.16 APK.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.16 with its data): the v1.49.17 release APK (versionCode 103, 12,634,261 B) was installed with `adb install -r` over the v1.49.16 app (versionCode 102) on its data (checkpoint proto_1227_170825, 5 token streams: input.txt_10648.tokens, big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.16 launch check at 17:50:51 downloaded v1.49.17 (the card then read `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` / `Last check: 2026-12-27 17:50:51`), Check now at 17:52:58 served the cached APK (`Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.17 launch check at 17:53:16 and Check now at 17:55:00 showed `Installed: v1.49.17 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.17 (latest release: v1.49.17).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the script tapped two `Close app` dialog buttons during the first launch after boot (as on the earlier boots; no `FATAL EXCEPTION` in the log and the crash buffer was empty at the end); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line `Tokenizing big_cancel.txt: 0 B → 0 text tokens` (script t=5.0 s); `Cancel tokenization` was tapped: the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (5.0 MB read, 2254277 text tokens)`, the Cancel button was gone 4.8 s after the tap, the spinner still listed its 5 entries with the selected stream unchanged (`[internal] input.txt_10648.tokens`) and no new `big_cancel` stream was added; the Run control card's state line read `State: idle` (the training state only); two follow-up probes (transcripts in `docs/TESTING.md` §v1.49.17) showed the running line with a non-zero progress value: `Tokenizing big_cancel.txt: 0 B → 0 text tokens` at 3.6 s, `Tokenizing big_cancel.txt: 12.0 MB → 5412105 text tokens` at 7.9 s, Cancel tapped at 8.1 s → `Tokenization cancelled: big_cancel.txt (21.0 MB read, 9472514 text tokens)` at 13.8 s with the Cancel button gone (the first probe tapped Cancel at 4.0 s: `Tokenization cancelled: big_cancel.txt (1024.0 KB read, 450796 text tokens)`); a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_8635.tokens (1.8 MB · ~480812 tokens)` and selected it (t=3.5 s; spinner then 6 entries) with the job line `Tokenized input.txt: 479873 text tokens → input.txt_8635.tokens · parallel, 4 threads, 915 ms`; the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_8635.tokens`, `token stream: input.txt_8635.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 153 s → checkpoint `proto_1227_180004` (512 tokens, 3.73 tok/s, 4331 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_180004 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,455 characters, 93 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 10 runs)` with `#1  12-27 18:02 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.73 tok/s · proto_1227_180004 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_180004`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts were not captured in the dumps, no tokenize failure was provoked (the failure line with the file name is host-tested), the pushed raw file was removed from the AVD's raw folder, tapping `Install update` through the Android system installer was not exercised, the state line with a non-idle training state after a job was not captured (`State: idle` only), arm64 and a physical phone were not tested.

### 7. Results
v1.49.17 released: commit `9beb4c6`, tag `v1.49.17`, release id `500226800`. The
tokenization job state lives in `TokenizeJob.kt` with a typed phase, the failure line names the
file, and the job line counts text tokens.

### 8. What remains unresolved
- The failure line (`Tokenization failed: <file>: <error>`) was not exercised on the device (no
  tokenize failure was provoked); its text is host-tested.
- The automatic run's Stop during its tokenize step and the SAF (microSD) streaming cancel path
  remain code-reviewed only (unchanged since v1.49.15).
- `libima_tokenizer.so` still contains the old `nativeEncodeFile` export without a Kotlin caller
  (kept for the old `(JJ)V` callback signature and rollback).
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up (v1.49.17, docs only)
The v1.49.17 audit (release `500226800`, tag `v1.49.17` -> `9beb4c6`, docs `3aa3679`) found no
defect in the exercised paths and named these gaps: the updater quote said `Update v1.49.17
downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, but the device dumps only captured
`Update v1.49.17 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` with `Last
check: 2026-12-27 17:50:51` (the "downloaded (" text is a different status line);
`TokenizeJob.kt` is 76 lines (the docs said 74; the file grew by 2 lines when `end(Phase.IDLE)`
was fixed during the round); FEATURES row 63 said "emulator verified in v1.49.15 and v1.49.16"
for the `text tokens` lines that only v1.49.17 showed; the probe transcripts were referenced by
a host temp path. This follow-up fixes the release body and the doc wording (README, CHANGELOG,
DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, TESTING) and quotes the two probe transcripts in
TESTING §v1.49.17; no code, APK, tag or release asset changed. Open for v1.49.18: `fmtBytes`
prints `1024.0 KB` for bytes just below 1 MiB (seen in the first probe: `1024.0 KB read`); a
single-snapshot `TokenizeJob` state (replaces the six `@Volatile` fields and the `begin()` /
`end()` write ordering, and makes `progress()` / `requestCancel()` consistent with them); one
`doneNote()` helper for the job note and the toast prefix; `begin("")` now throws
`IllegalArgumentException` on the UI path (not reachable from the picker; keep or drop); the
failure line with the file name was not exercised on a device (host-tested).

---

## 2026-12-27 — v1.49.16: tokenize job status line in the Token stream card

### 1. What problem or opportunity was identified
The v1.49.15 audit named the top gap of the new tokenization job UI: the progress and result
text was written to the Run control card's `stateText`, which sits below the Token stream card
where the `Cancel tokenization` button is. While a job ran the user could see the button but
not the `Tokenizing …` line, and the `· tokenized …` / `· tokenization cancelled` note was
replaced by the stored training state on the next 1.5 s refresh when that state was not `idle`
(on the AVD the line read `State: done` right after cancel). The same audit noted that
`TokNative.nativeEncodeFile` and `EncodeProgress` no longer had a Kotlin caller.

### 2. What was investigated
`TrainingScreen.kt` (`tokenizeRaw()`, `refresh()`, `tokenizeLine()`, the Token stream card and the
Run control card), `Tokenizer.kt` (`TokenizeJob`), `Native.kt` (`EncodeProgress`, `TokNative`),
`MainActivity.kt` (the 1.5 s ticker), `TokenizeJobTest` and the docs entries that describe the
job line.

### 3. What changes were implemented
- `Tokenizer.kt`: `TokenizeJob` now owns the outcome: constants `IDLE`, `RUNNING`, `DONE`,
  `CANCELLED`, `FAILED`; fields `phase` and `note`; `runningLine()` and `statusLine()`;
  `end(outcome, note)`; `begin()` clears the old outcome and note; `lastNote` is removed.
- `TrainingScreen.kt`: `tokenJobText` label in the Token stream card below the Cancel button
  (hidden while the line is empty); `refresh()` writes `TokenizeJob.statusLine()` into it and
  sets `stateText` to the training state only; `tokenizeLine()` is removed; `tokenizeRaw()`
  passes the outcome and detail to `TokenizeJob.end` (`DONE` with `<tokens> tokens → <out file>`
  + ` · parallel, N threads, X ms`, `CANCELLED`, `FAILED` with the error) and calls `refresh()`
  right after `begin` and after the job ends; the progress lambda only calls
  `TokenizeJob.progress`.
- `Native.kt`: `EncodeProgress` and `TokNative.nativeEncodeFile` are removed (no caller since
  v1.49.15).
- `TokenizeJobTest.kt`: rewritten for the new API and extended to the line texts; 4 → 7 tests.
- `app/build.gradle.kts`: versionCode 102, versionName 1.49.16; `dist/IMA-Trainer-1.49.16.apk`.

### 4. Which files and components were affected
Kotlin: `Tokenizer.kt`, `TrainingScreen.kt`, `Native.kt`; test: `TokenizeJobTest.kt`;
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.16.apk`; docs (README, CHANGELOG, DEVELOPMENT_LOG,
PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION). No Rust, native library,
engine or storage change.

### 5. Why the chosen implementation was appropriate
`TokenizeJob` already lives outside the screen so a tab switch or activity recreation keeps the
job state; moving the text rules into it makes the label a pure function of the job state,
written by one writer (`refresh()`), so the progress, the result and the cancel/failed state are
visible right next to the Cancel button and stay after the job ends. The text rules are pure
Kotlin (`fmtBytes` is a top-level function) and so are host-tested. The removed JNI binding had
no caller; the library keeps the export.

### 6. What tests or checks were performed
- Host JVM: 234 tests in 32 classes, 0 failed (`TokenizeJobTest` 7 tests:
  `beginClaimsTheJobOnceAndClearsTheLastResult`, `cancelRequestNeedsAnActiveJob`,
  `runningLineShowsProgressAndTheCancelRequest`, `statusLineIsEmptyWhenIdleOrCleared`,
  `statusLineShowsTheDoneResult`, `statusLineShowsCancelledWithTheProgressReached`,
  `statusLineShowsTheFailureText`).
- Build 548: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 10m 49s, EXIT=0, 0 warning lines. The test task stalled about 7 minutes on a
  host disk I/O hang inside `CoreHashTest` (unchanged test; the thread dump showed a 32 MB
  `writeBytes` blocked at 0 bytes on the C: drive; a plain 64 MiB write test then ran at
  725 MB/s); the same build finished afterwards, and a second run of the same command reported
  BUILD SUCCESSFUL in 36 s with all tasks up to date.
- Libraries: unchanged; `libima_engine.so`, `libima_core.so` and `libima_tokenizer.so` inside the
  new APK are byte-identical to v1.49.15; `libima_core.so` and `libima_tokenizer.so` match
  `jniLibs` (780,208 / 878,408 B and 549,888 / 607,696 B).
- APK: 12,632,657 B, SHA-256 `089ac23904a78cb7ec346665f6f06a706e21d7cd09f2ce47563782772ee78ab8`, versionCode 102 / 1.49.16, cert unchanged.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.15 with its data): the v1.49.16 release APK (versionCode 102, 12,632,657 B) was installed with `adb install -r` over the v1.49.15 app (versionCode 101) on its data (checkpoint proto_1227_155827, 4 token streams: big_cancel.txt_26549.tokens and big_cancel.txt_2317.tokens 44.0 MB, input.txt_86849.tokens and auto_1227_094921.tokens 480,812 ids, vocabulary 11,262 tokens); the v1.49.15 launch check at 16:59:08 downloaded v1.49.16 (`Update v1.49.16 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 17:01:54 served the cached APK (`Update v1.49.16 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.16 launch check at 17:02:10 and Check now at 17:03:30 showed `Installed: v1.49.16 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.16 (latest release: v1.49.16).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the emulator boot showed the usual System UI and Pixel Launcher "isn't responding" dialogs (closed by the script; none from `com.iqmax.ima`); Training tab, Token stream card before any job (fresh app process): no `Cancel tokenization` button and no job line; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the job line right below the Cancel button: `Tokenizing big_cancel.txt: 0 B → 0 tokens` (script t=6.1 s; a follow-up probe: same line at 3.6 s, then `Tokenizing big_cancel.txt: 8.0 MB → 3607940 tokens` at 8.4 s); `Cancel tokenization` was tapped (script t=6.1 s; probe t=9.0 s): the job stopped, the job line became `Tokenization cancelled: big_cancel.txt (2.0 MB read, 901263 tokens)` (probe: `Tokenization cancelled: big_cancel.txt (13.0 MB read, 5863778 tokens)`), the Cancel button was gone 5.5 s after the tap, the spinner still listed its 4 entries with the selected stream unchanged (`[internal] big_cancel.txt_26549.tokens`) and no new `big_cancel` stream was added; the Run control card's state line read `State: idle` (the training state only); a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_10648.tokens (1.8 MB · ~480812 tokens)` and selected it (t=4.1 s; spinner then 5 entries) with the job line `Tokenized input.txt: 479873 tokens → input.txt_10648.tokens · parallel, 4 threads, 1208 ms`; the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_10648.tokens`, `token stream: input.txt_10648.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 151 s → checkpoint `proto_1227_170825` (512 tokens, 3.77 tok/s, 4315 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_170825 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,276 characters, 90 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 9 runs)` with `#1  12-27 17:10 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.77 tok/s · proto_1227_170825 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_170825`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); the `Cancelling…` button text, the ` · cancelling…` job-line suffix and the toasts were not captured in the dumps, the Run control card's state line was read only as `State: idle` (a non-idle training state after a job is code-reviewed only), no tokenize failure was provoked (the failure line is host-tested), the pushed raw file was removed from the AVD's raw folder, tapping `Install update` through the Android system installer was not exercised, arm64 and a physical phone were not tested.

### 7. Results
v1.49.16 released: commit `348d6af`, tag `v1.49.16`, release id `500184028`. The
tokenization job's progress, result and error text is now the Token stream card's own line below
the Cancel button and stays after the job ends; the Run control card's state line is the training
state only.

### 8. What remains unresolved
- The failure line (`Tokenization failed: <error>`) was not exercised on the device (no tokenize
  failure was provoked); its text is host-tested.
- The automatic run's Stop during its tokenize step and the SAF (microSD) streaming cancel path
  remain code-reviewed only (unchanged since v1.49.15).
- `libima_tokenizer.so` still contains the old `nativeEncodeFile` export without a Kotlin caller
  (kept for the old `(JJ)V` callback signature and rollback).
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up (v1.49.16, docs only)
The v1.49.16 audit (release `500184028`, tag `v1.49.16` -> `348d6af`, docs `28e1961`) found no
defect in the exercised paths and named these gaps: the published release body said both that
the probe captured the `Tokenizing big_cancel.txt: 8.0 MB → 3607940 tokens` line and, in its
stale "Not exercised" bullet, that no non-zero progress line was captured; the device read the
Run control card's state line only as `State: idle`, so a non-idle training state after a job
is code-reviewed only (FEATURES row 63 and the not-captured lists now say so); the
` · cancelling…` job-line suffix was never seen in a dump (host-tested); the probe output was
terminal-only and the emulator script's poll loop matched the static `Tokenized file (.tokens,
int32 LE):` label as a job line (the quoted done line comes from the `[T2 after normal
tokenize]` dump); `Tokenization failed:` drops the file name when the note is not empty; the
done line says `479873 tokens` (text ids) while the spinner above says `~480812 tokens`
(stream ids incl. markers); `TokenizeJob` keeps `active` beside `phase` and lives in
`Tokenizer.kt`; `begin()` sets `active` before it clears the last job's text (a concurrent
reader could see the old label); the KDoc at `Native.kt:34` is merged into one garbled
sentence. This follow-up fixes the release body and the doc wording (README, CHANGELOG,
DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, TESTING) and records the open points; no code, APK,
tag or release asset changed. Next pass: `Phase` enum with `active` derived, `begin()`
publication order, `Tokenization failed: <file>: <error>`, a clearer done-line unit, the
`Native.kt` comment, and a `TokenizeJob.kt` split.

---

## 2026-12-27 — v1.49.15: cancellable tokenization (Training-tab Cancel button, cancellable Rust file encoder, Stop during the automatic tokenize step)

### 1. What problem or opportunity was identified
The docs listed "tokenization has no cancel button" as a known limitation: a large raw file
takes minutes on a phone and there was no way to stop it. The tokenize step of the automatic
prototype also ignored Stop until the encode returned (vocabulary building and training
already checked `cancelRequested`). The Training-tab job was a bare `thread {}` with no guard
against a second start, and the 1.5 s refresh overwrote its progress line with `State: idle`.
Streaming tokenization also used the shared `Tokenizer.handle`, which a vocabulary reload (or
the automatic run's `Tokenizer.load`) frees, so a reload during a job could free the handle the
job was encoding with.

### 2. What was investigated
`Tokenizer.kt`, `TrainingScreen.tokenizeRaw()` and `refresh()`, `AutoPrototype.tokenize()` and
its cancel checks, `Tokenizer.load` call sites, `Native.kt` (`TokNative`, `EncodeProgress`), and
the tokenizer crate's `encode_file_streaming_fmt` / `nativeEncodeFile` (`tokenizer/src/lib.rs`).
The float-formatting idea for moving the remaining report texts to the core was dropped after
a host probe: Java `%f` formats the shortest round-trip decimal digits with half-up ties and
Rust formats the exact binary value with half-even ties (e.g. 0.0625 → Java `0.063`, Rust
`0.062`; 1e300 differs in the digits after the leading 1), so those helpers stay Kotlin.

### 3. What changes were implemented
- `tokenizer/src/lib.rs` (1,230 lines, was 1,120): `encode_file_streaming_fmt`'s `progress`
  callback returns `bool`; `false` returns `Err("cancelled")` and the existing error path removes
  the `.tmp` file (the output is never created). `encode_file_streaming` wraps its void callback;
  JNI `nativeEncodeFile` keeps `(JJ)V`; new JNI `nativeEncodeFileCancellable` calls
  `onProgress(JJ)Z` (exception → treated as continue); both share `encode_file_jni`.
- `Tokenizer.kt` (224 lines, was 163): `CANCELLED = "cancelled"`; `tokenizeStream` /
  `tokenizeStreamTo(input, …, vocabPath, codeDomain, onProgress, cancelled)` load their own
  handle from the vocabulary file and free it in `finally`; `encodeTo` checks `cancelled`
  before each 256 KiB read and before the final piece; `encodeFileParallel(…, onProgress,
  cancelled)` uses `nativeEncodeFileCancellable`; new top-level `TokenizeJob` (`begin`,
  `progress`, `requestCancel`, `end(note)`).
- `TrainingScreen.kt` (602 lines, was 567): `cancelTokBtn` (GONE unless a job runs), busy
  guards, progress through `TokenizeJob`, `TokenizeJob.end` in the success and error paths,
  `tokenizeLine()` shown by `refresh()` while the job runs; `tokenizeNote` field replaced by
  `TokenizeJob.lastNote`.
- `Auto.kt` (829 lines, was 823): `tokenize()` passes `cancelled = { cancelRequested }` to the
  three encoder paths, uses the vocabulary path for the streaming paths and calls `checkCancel()`
  before throwing an encode error, so a Stop ends the run as `stopped`.
- `Native.kt` (63 lines, was 52): `EncodeProgressCancel`, `nativeEncodeFileCancellable`.
- `app/build.gradle.kts`: versionCode 101, versionName 1.49.15; rebuilt `libima_tokenizer.so`;
  `dist/IMA-Trainer-1.49.15.apk`.

### 4. Which files and components were affected
Rust: `tokenizer/src/lib.rs`. Kotlin: `Tokenizer.kt`, `TrainingScreen.kt`, `Auto.kt`,
`Native.kt`; test: `TokenizeJobTest.kt` (new). Libraries:
`jniLibs/{arm64-v8a,x86_64}/libima_tokenizer.so`. `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.15.apk`; docs (README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS,
FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
The progress callback is the one point every encoder batch passes; returning a boolean from
it gives cancellation without a second JNI entry point in the hot path and keeps the existing
`nativeEncodeFile` signature. A new export instead of changing `onProgress` to return a value
keeps the old `EncodeProgress` callback working. Loading a private vocabulary handle per
streaming job removes the shared-handle lifetime hazard without a lock around the whole job.
`TokenizeJob` keeps the job state outside the screen, like `CheckpointJobs`, so a tab switch or
an activity recreation still shows the progress line and the Cancel button.

### 6. What tests or checks were performed
- Rust tokenizer: `cargo test --release --offline --locked` in `tokenizer/` → 3 passed, 0
  failed (new `cancelled_encode_stops_and_removes_partial_tmp`: 3 MiB input on 2 threads, cancel
  at the first progress report → `Err("cancelled")`, `calls == 1`, bytes below the input size,
  no output, no `.tmp`; the same input with a never-cancelling callback writes the whole
  stream).
- Libraries: `libima_tokenizer.so` rebuilt with NDK 28.2.13676358: arm64-v8a 549,888 B (+992),
  x86_64 607,696 B (+2,112), 12 Java exports each (`llvm-nm -D`; `nativeEncodeFileCancellable`
  new). `libima_engine.so` and `libima_core.so` unchanged.
- Build 547: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 29s, EXIT=0, 231 tests in 32 classes, 0 failed (`TokenizeJobTest` 4 tests),
  `grep -c 'warning'` = 0. APK 12,632,673 B `4ead9fe2b94f2885b45f65bd910127981d13a2f29df935107f97aeeca86e3b44`, versionCode 101 / 1.49.15, cert
  unchanged, packaged `libima_tokenizer.so` 549,888 / 607,696 B and `libima_core.so`
  780,208 / 878,408 B (byte-identical to `jniLibs`).
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.14 with its data): the v1.49.15 release APK (versionCode 101, 12,632,673 B) was installed with `adb install -r` over the v1.49.14 app (versionCode 100) on its data (checkpoint proto_1227_144456, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.14 launch check at 15:45:24 downloaded v1.49.15 (`Update v1.49.15 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 15:46:24 served the cached APK (`Update v1.49.15 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.15 launch check at 15:46:42 and Check now at 15:48:01 showed `Installed: v1.49.15 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.15 (latest release: v1.49.15).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; Training tab, token stream spinner: one entry `[internal] auto_1227_094921.tokens (1.8 MB · ~480812 tokens)`, no `Cancel tokenization` button before any job; a 26,769,456-byte raw file `big_cancel.txt` was pushed to the app's raw folder and `Tokenize raw file…` listed `[internal] input.txt (1.1 MB)` and `[internal] big_cancel.txt (25.5 MB)`; picking big_cancel.txt showed the `Cancel tokenization` button (script t=4.3 s, tapped at t=4.8 s; in a follow-up probe visible at 3.9 s, tapped at 4.1 s, gone at 8.6 s, 4.5 s after the tap): the job stopped, the spinner still listed only `[internal] auto_1227_094921.tokens` and kept it selected, no `big_cancel` stream was added; a normal tokenize of `[internal] input.txt (1.1 MB)` added `[internal] input.txt_86849.tokens (1.8 MB · ~480812 tokens)` and selected it (t=4.1 s; spinner then 2 entries); the `Cancel tokenization` button was gone after the jobs; a fresh Quick 32-chunk run started from the Dashboard trained on the new stream (`data: input.txt_86849.tokens`, `token stream: input.txt_86849.tokens (480,812 tokens, internal)`, `vocabulary: 11,262 tokens (reused existing)`): READY in 153 s → checkpoint `proto_1227_155827` (512 tokens, 3.70 tok/s, 4365 ms/chunk, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015, `✓ checkpoint: proto_1227_155827 · 64.1 MB · weights 32,000,000 B + manifest ok`); the report (5,096 characters, 87 lines) showed `AUTOMATIC CHECKS (7 / 7 passed)` and `RUN HISTORY (newest first, 8 runs)` with `#1  12-27 16:01 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.70 tok/s · proto_1227_155827 · loss masked to 11,262 ids` first; the Dashboard card label read `RUN HISTORY — newest first (6 runs)` and `Latest valid: proto_1227_155827`; the crash buffer was cleared at the start of the device session and was empty at the end (0 lines); follow-up probes: two unplanned full tokenizations of big_cancel.txt with the parallel encoder completed during probe attempts (the 25.5 MB file tokenizes in under ~12 s on the AVD), each wrote a 44.0 MB, ~11,539,448-token stream (`big_cancel.txt_2317.tokens`, `big_cancel.txt_26549.tokens`), so the spinner then listed 4 entries; these two streams stayed in the app's internal storage (no root on the AVD, no delete action) and the pushed raw file was removed from the AVD's raw folder; the `Tokenizing …` progress line, the `Cancelling…` button text, the `State: idle · tokenization cancelled` line and the toast were not captured in the dumps (the state line sits in the control card below the Token stream card, and on the next 1.5 s refresh it showed the stored training state `State: done` again); tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

### 7. Results
v1.49.15 released: commit `59cabc9`, tag `v1.49.15`, release id `500127954`. Raw-file
tokenization can be cancelled from the Training tab and by Stop during the automatic run's
tokenize step; the Rust file encoder stops at a progress report and removes its partial `.tmp`
file. The Rust core (`ima_core` 0.20.0, 104 exports) and the C++ engine are unchanged; the
remaining report text helpers stay Kotlin because Java and Rust float formats differ.

### 8. What remains unresolved
- The automatic run's Stop during its tokenize step was not exercised on the device (the AVD
  always had a token stream that fitted the budget, so the automatic run never tokenized); the
  flag is passed to the same three encoder paths that the Training-tab cancel test exercised,
  and the Rust cancel path is host-tested.
- The SAF (microSD) streaming cancel path (`tokenizeStreamTo`) was not exercised on the
  device: the AVD's active storage target was internal storage, so the Training-tab tokenize
  used the parallel native encoder.
- The second-start refusal (toast `Tokenization is already running`) and the `Cancelling…`
  button state were not captured on the device; `TokenizeJobTest` covers the job state.
- The tokenizer crate's pre-existing warnings (`mut env` in two old exports, unused `carry`
  field, unused `libc` dependency) remain; no new warnings were added.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

### 9. Audit follow-up (v1.49.15, docs only)
The v1.49.15 audit (release `500127954`, tag `v1.49.15` -> `59cabc9`, docs `a21b7eb`) found no
defect in the exercised paths and named these gaps: the tokenize progress and result text is the
Run control card's `stateText`, which sits below the Token stream card (not beside the `Cancel
tokenization` button), and `refresh()` replaces it with the stored training state on the next
1.5 s tick unless that state is `idle` (on the AVD the line read `State: done` right after
cancel); the automatic tokenize step's Stop check (`Auto.kt`) and the Kotlin streaming cancel
have no host test; `TokNative.nativeEncodeFile` / `EncodeProgress` stay in `Native.kt` without an
app caller while the Rust side keeps both exports; `TokenizeJobTest.cancelledErrorTextIsShared
WithTheRustEncoder` checks the Kotlin constant only; two FEATURES rows overstated what the device
run showed. This follow-up fixes the doc wording (README, CHANGELOG, FEATURES, ARCHITECTURE,
PROJECT_STATUS, TESTING) and records the open points above; no code, APK, tag or release asset
changed. Next pass: give the job its own status label in the Token stream card beside the Cancel
button, owned by `TokenizeJob`.

---

## 2026-12-27 — v1.49.14: Rust core migration step 4l — report text helpers of the automatic prototype in the core

### 1. What problem or opportunity was identified
After step 4k the automatic prototype's report still formatted its pure JSON-to-text helpers
in Kotlin (`PrototypeReport`): `boundaryHit`, `startLine`, `sampleSummary`, `longSampleMeta`,
`longSampleBlock`, `manualLine`, `specSummary` and `checkRows`. The migration plan moves the
helpers that need no float formatting or dates into the Rust core in step 4l, with behaviour
unchanged.

### 2. What was investigated
`PrototypeReport.kt` (457 lines), `PrototypeTextTest` (64 tests, the parity oracle), the
`core/` field readers (`jsonfields.rs`: `opt_int`, `opt_long`, `opt_bool`, `opt_string`),
`protoformat::group_long` (v1.49.13), the `bridge.rs` helpers (`jstr`, `new_jstr`,
`str_array`), `CoreNative.kt`, `lib.rs` docs and version test, and the v1.49.13 docs. The
removed Kotlin used `String.format(Locale.US, "%-16s %,12d / %,12d  %s\n", …)`, so the core
needs UTF-16 width padding (`%-16s` counts UTF-16 code units in Java) and left padding of
grouped counts (`%,12d`).

### 3. What changes were implemented
- `appcore/src/protoreport.rs` (new, 445 lines, 6 Rust tests): `boundary_hit`, `start_line`,
  `sample_summary`, `long_sample_meta` (+`long_sample_meta_map`), `long_sample_block`,
  `manual_line`, `spec_summary`, `struct CheckRow { name, ok, detail }` and `check_rows`, with
  the helpers `object_of`, `array` / `object`, `pad_right` / `pad_left` and the constants
  `SAMPLE_VOCAB_MIN = 16` and `LONG_SAMPLE_TOKENS = 64`. An invalid input text counts as an
  empty object; non-object array elements are skipped where the Kotlin used `optJSONObject(i)`.
  Deliberate difference: `spec_summary` skips a non-object `components` element (the old
  `getJSONObject(i)` threw; the engine never emits one).
- `appcore/src/bridge.rs` (1,122 lines, was 1,068): 8 new `nativeProtoReport*` exports
  (`nativeProtoReportBoundaryHit(jint)`, `nativeProtoReportStartLine`,
  `nativeProtoReportSampleSummary`, `nativeProtoReportLongSampleMeta`,
  `nativeProtoReportLongSampleBlock`, `nativeProtoReportManualLine`,
  `nativeProtoReportSpecSummary`, `nativeProtoReportCheckRows` returning flat triples through
  `str_array`); 96 → 104 exports.
- `appcore/src/lib.rs` (777 lines, was 772), `Cargo.toml`, `Cargo.lock`: `ima_core` 0.20.0,
  module `protoreport` in the crate docs, version test 0.20.0.
- `CoreNative.kt` (685 lines, was 640): 8 fail-safe `protoReport*` wrappers (the Kotlin rule
  for `protoReportBoundaryHit`, `""` for the text functions, an empty array for
  `protoReportCheckRows`).
- `PrototypeReport.kt` (411 lines, was 457): the 8 functions delegate; `cardState`, `report`,
  `readyDetail`, `otherDetail`, `stoppedDetail`, `previousLine`, `formatHistory`, `sampleRows`,
  `longSampleRow` and `sampleMeta` stay Kotlin by decision.
- Tests: new `CoreReportTest.kt` (246 lines, 5 tests):
  `boundaryHitAndStartLineMatchTheReplacedKotlinRules`,
  `sampleSummaryMatchesTheReplacedKotlinRule`,
  `longSampleMetaAndBlockMatchTheReplacedKotlinRules`,
  `manualLineMatchesTheReplacedKotlinRule`,
  `specSummaryAndCheckRowsMatchTheReplacedKotlinRules`; the oracle is the replaced Kotlin
  code with `org.json` inputs (`String.format(Locale.US, …)` for the spec rows).
- `app/build.gradle.kts`: versionCode 100, versionName 1.49.14; rebuilt `libima_core.so`;
  `dist/IMA-Trainer-1.49.14.apk`.

### 4. Which files and components were affected
Rust: `appcore/src/protoreport.rs` (new), `bridge.rs`, `lib.rs`, `Cargo.toml`, `Cargo.lock`.
Kotlin: `CoreNative.kt`, `PrototypeReport.kt`; test: `CoreReportTest.kt` (new). Libraries:
`jniLibs/{arm64-v8a,x86_64}/libima_core.so`. `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.14.apk`; docs (README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS,
FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
The eight functions are pure JSON-to-text rules with no Android dependency, so they fit the
core under the migration plan. One `protoreport.rs` module keeps the report helpers together;
the Kotlin API of `PrototypeReport` stays the same, so the callers (Dashboard card, report,
spec card) do not change and `PrototypeTextTest` tests the core through the same surface.
Returning flat name / flag / detail triples for the check rows avoids a new Java object type
and reuses the existing `str_array` helper. The float formats (`f3`, `pct`), dates and the
`isLetterOrDigit` parity rule stay in Kotlin, where the platform rules belong.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 84 passed on Windows (85 on
  Unix hosts), 0 failed, no warnings (6 tests in `protoreport.rs`, 5 in `protoformat.rs`, 5 in
  `protoeval.rs`, 5 in `protostream.rs`).
- Libraries: rebuilt with NDK 28.2.13676358: arm64-v8a 780,208 B (+26,592), x86_64 878,408 B
  (+33,672), 104 Java exports each (`llvm-nm -D`; 8 `nativeProtoReport*` new); engine and
  tokenizer unchanged.
- Build 546: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 50s, EXIT=0, 227 tests in 31 classes, 0 failed (`CoreReportTest` 5 tests),
  `grep -c '^w: '` = 0. The first test runs failed on the new test itself (invalid-JSON
  assertions and the core's empty-object rule); fixed in the test, no production change. APK
  12,626,789 B `e28398beff648dbb7d1f25d1f43047f0e624b24fa2830f545470db2d4032446c`, versionCode 100 / 1.49.14, cert unchanged, packaged
  `libima_core.so` 780,208 / 878,408 B (byte-identical to `jniLibs`).
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.13 with its data): the v1.49.14 release APK (versionCode 100) was installed with `adb install -r` over the v1.49.13 app (versionCode 99) on its data (6 history entries, checkpoint proto_1227_134902, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.13 launch check at 14:38:15 downloaded v1.49.14 (`Update v1.49.14 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 14:40:59 and 14:41:08 served the cached APK (`Update v1.49.14 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.14 launch check at 14:41:41 and Check now at 14:43:01 showed `Installed: v1.49.14 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.14 (latest release: v1.49.14).`; Hardware card: `Computed by the Rust core: ima_core 0.20.0 (Rust).`; the saved v1.49.13 result card shown by the v1.49.14 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 171 s → checkpoint `proto_1227_144456` (512 tokens, 3.41 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); the report (4,919 characters, 84 lines) showed the core texts: `MODEL SPEC (reported by the engine)` rows of `specSummary` (`acl 500,000 / 500,000 ok` … `transformer 148,100,000 / 148,100,000 ok`, `vocab 256000 · hidden 768 · heads 12×64`), `AUTOMATIC CHECKS (7 / 7 passed)` rows of `checkRows`, the `SAMPLES (best first)` summary `3 prompts · all ids inside mask [16, 11262): 3/3 · with readable text: 3/3`, the `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block with meta `64 tokens · mask [16, 11262): all ids inside · readable chars: 299 · stopped by boundary: false · ACL boundary hit after 24 tokens`, `start: fresh weights (same deterministic start every run)` and `RUN HISTORY (newest first, 7 runs)` with `#1  12-27 14:47 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.41 tok/s · proto_1227_144456 · loss masked to 11,262 ids` first; the Dashboard card showed `RUN HISTORY — newest first (6 runs)`; no `LAST MANUAL CHECK` section appeared (the AVD has no saved manual check, so the manual-check text was not on the device) and the run's long sample reported a boundary hit, so `ACL boundary hit: none` did not appear; the crash buffer was cleared at the start of the device session and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

### 7. Results
v1.49.14 released: commit `da131fc`, tag `v1.49.14`, release id `500079613`. The eight
pure report text helpers of the automatic prototype now run in the Rust core (`ima_core`
0.20.0, 104 JNI exports). Behaviour, stored data and formats are unchanged except that
`specSummary` skips a non-object component element. The next candidate is the remaining text
helpers of `PrototypeReport` (`readyDetail`, `previousLine`, `formatHistory`, `sampleMeta`),
which need float formats or dates.

### 8. What remains unresolved
- The `CoreNative.protoReport*` failure fallbacks were not provoked on the device (JNI calls
  succeed on the device path); the Kotlin rules and the replaced code are host-tested.
- `specSummary` skipping a non-object `components` element is host-tested only (the engine
  never emits one).
- The last-manual-check text (`manualLine`) was not on the device (the AVD has no saved manual
  check, so the report had no `LAST MANUAL CHECK` section; host-tested).
- The `ACL boundary hit: none` branch did not appear on the device (the run's long sample
  printed `ACL boundary hit after 24 tokens`; both branches are host-tested).
- The Dashboard longer-sample row text was not captured in the device log; the report's
  `LONG SAMPLE` block printed the meta line of the same helper.
- `cardState`, `report`, `readyDetail`, `otherDetail`, `stoppedDetail`, `previousLine`,
  `formatHistory`, `sampleRows`, `longSampleRow` and `sampleMeta` stay Kotlin by decision
  (float formats, dates, `isLetterOrDigit` parity).
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.13: Rust core migration step 4k — stream-choice rules and refusal texts of the automatic prototype in the core

### 1. What problem or opportunity was identified
After step 4j the automatic prototype still kept its stream rules and refusal texts in Kotlin
(`PrototypeFormat`): `minStreamTokens`, `pickStream`, `pickReadableStream`, `savedStreamIndex`,
`skippedUnreadable`, `skippedUnreadableNote`, `isCheckpointStream`, `offsetError`,
`shortStreamError`, `streamMismatchError`, `unreadableStreamError` and `continueHint`. The
migration plan moves these pure rules into the Rust core in step 4k, with behaviour unchanged.

### 2. What was investigated
`PrototypeFormat.kt` (lines 286-442), the callers (`AutoPrototype`, the Dashboard hint, the
run card, the report), `PrototypeTextTest` (64 tests, the parity oracle), `protoformat.rs`
(`group_int` / `group_digits`; the removed `group_long`), `hf.rs` (`trim_kotlin`,
`take_utf16`), `bridge.rs` export and array patterns, `CoreNative.kt`, the `jni` 0.21 array
API and the v1.49.12 docs. The stream texts group a `Long` (`%,d`), so a 64-bit grouping
function is needed in `protoformat.rs`; the fingerprint cut of the mismatch text is Kotlin
`String.take(12)`, which `hf::take_utf16` already matches.

### 3. What changes were implemented
- `appcore/src/protostream.rs` (new, 381 lines, 5 Rust tests): `min_stream_tokens`,
  `pick_stream`, `pick_readable_stream`, `is_checkpoint_stream`, `saved_stream_index`,
  `skipped_unreadable`, `skipped_unreadable_note`, `offset_error`, `short_stream_error`,
  `stream_mismatch_error`, `unreadable_stream_error` and `continue_hint`. The three refusal
  texts return "" when the run may start; counts are grouped with `protoformat::group_long`;
  the fingerprint cut uses `hf::take_utf16`; `unreadable_stream_error` trims with Kotlin
  `String.trim()` (`hf::trim_kotlin`).
- `appcore/src/protoformat.rs` (498 lines, was 487, 5 tests): new `group_long(n: i64)`
  (`pub(crate)`, `%,d` for a Long on the same `group_digits` helper); the grouping test now
  covers `0`, `1,234,567`, `-1,234`, `i64::MAX` and `i64::MIN`.
- `appcore/src/bridge.rs` (1,068 lines, was 880): `long[]` / `boolean[]` / `int[]` helpers
  (`jlongs`, `jbools`, `int_array`) and 12 new `nativeProto*` exports:
  `nativeProtoMinStreamTokens`, `nativeProtoPickStream`, `nativeProtoPickReadableStream`,
  `nativeProtoSavedStreamIndex`, `nativeProtoSkippedUnreadable`, `nativeProtoSkippedUnreadableNote`,
  `nativeProtoIsCheckpointStream`, `nativeProtoOffsetError`, `nativeProtoShortStreamError`,
  `nativeProtoStreamMismatchError`, `nativeProtoUnreadableStreamError`,
  `nativeProtoContinueHint`; 84 → 96 exports.
- `appcore/src/lib.rs` (772 lines), `Cargo.toml`, `Cargo.lock`: `ima_core` 0.19.0, new module
  in the crate docs, version test 0.19.0.
- `CoreNative.kt` (640 lines, was 551): 12 fail-safe `proto*` wrappers (the Kotlin rule as
  fallback for `protoMinStreamTokens`, `protoPickStream`, `protoPickReadableStream`,
  `protoSavedStreamIndex`, `protoSkippedUnreadable`, `protoSkippedUnreadableNote`,
  `protoIsCheckpointStream`; "" for `protoOffsetError`, `protoShortStreamError`,
  `protoStreamMismatchError`, `protoUnreadableStreamError`, `protoContinueHint`);
  `protoContinueHint` passes a `hasCount` flag and 0 for a null count.
- `PrototypeFormat.kt` (411 lines, was 442): the 12 functions delegate; the Kotlin stream
  rules and texts are removed; `offsetError`, `shortStreamError` and `streamMismatchError`
  map an empty core text to `null`.
- Tests: new `CoreStreamTest.kt` (195 lines, 4 tests):
  `minStreamTokensAndPickStreamMatchTheReplacedKotlinRules`,
  `readableAndSavedStreamChoiceMatchTheReplacedKotlinRules`,
  `skippedUnreadableListAndNoteMatchTheReplacedKotlinRules`,
  `refusalTextsMatchTheReplacedKotlinRules`; the oracle is the replaced Kotlin code and
  `String.format(Locale.US, "%,d", …)`.
- `app/build.gradle.kts`: versionCode 99, versionName 1.49.13; rebuilt `libima_core.so`;
  `dist/IMA-Trainer-1.49.13.apk`.

### 4. Which files and components were affected
Rust: `appcore/src/protostream.rs` (new), `protoformat.rs`, `bridge.rs`, `lib.rs`,
`Cargo.toml`, `Cargo.lock`. Kotlin: `CoreNative.kt`, `PrototypeFormat.kt`; test:
`CoreStreamTest.kt` (new). Libraries: `jniLibs/{arm64-v8a,x86_64}/libima_core.so`.
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.13.apk`; docs (README, CHANGELOG,
DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
The stream rules and texts are pure functions with no Android dependency, so they fit the
core under the migration plan. One `protostream.rs` module keeps the choice rules and the
refusal texts together; the Kotlin API of `PrototypeFormat` stays the same, so callers do
not change and the 64 existing `PrototypeTextTest` cases test the core through the same
surface. Passing `LongArray` / `BooleanArray` / `Array<String>` keeps the bridge plain; the
`int[]` return of `skippedUnreadable` needs one small array helper. Sharing `group_digits`
keeps one decimal grouping rule for Int and Long counts.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 78 passed on Windows (79 on
  Unix hosts), 0 failed, no warnings (5 tests in `protostream.rs`, 5 in `protoformat.rs`, 5 in
  `protoeval.rs`).
- Libraries: rebuilt with NDK 28.2.13676358: arm64-v8a 753,616 B (+21,904), x86_64 844,736 B
  (+25,944), 96 Java exports each (`llvm-nm -D`; 12 `nativeProto*` new); engine and tokenizer
  unchanged.
- Build 545: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 4m 17s, EXIT=0, 222 tests in 30 classes, 0 failed (`CoreStreamTest` 4 tests),
  `grep -c '^w: '` = 0. APK 12,604,945 B `12dcbd683cedf666a9409a4bc3aab77caeda372f1223eaa21f776ec2b193c628`, versionCode 99 / 1.49.13, cert
  unchanged, packaged `libima_core.so` 753,616 / 844,736 B.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.12 with its data): the v1.49.13 release APK (versionCode 99) was installed with `adb install -r` over the v1.49.12 app (versionCode 98) on its data (5 history entries, checkpoint proto_1227_125546, stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens); the v1.49.12 launch check at 13:39:21 downloaded v1.49.13 (`Update v1.49.13 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 13:45:46 and 13:45:51 served the cached APK (`Update v1.49.13 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.13 launch check at 13:46:04 and Check now at 13:47:20 showed `Installed: v1.49.13 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.13 (latest release: v1.49.13).`; Hardware card: `Computed by the Rust core: ima_core 0.19.0 (Rust).`; the saved v1.49.12 result card shown by the v1.49.13 app carried `✓ training: 32 / 32 chunks · 512 tokens of max 512 (chunks stop at EOS)` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; the automatic-prototype Continue hint (core `continue_hint`) read `Fresh: reset the session to the same deterministic weights before training. Continue (latest valid checkpoint): load proto_1227_125546 (512 tokens trained) first, then train the selected budget on the next part of the token stream` before the run and named `proto_1227_134902` after it; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 151 s → checkpoint `proto_1227_134902` (512 tokens, 3.69 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (6 runs)` and report `RUN HISTORY (newest first, 6 runs)` (4,738 characters, 81 lines) with the new `#1  12-27 13:51 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.69 tok/s · proto_1227_134902 · loss masked to 11,262 ids` first and the earlier entries `#2`–`#5` after it in the report (`#1`–`#6` on the Dashboard card); the short-stream, offset, mismatch and unreadable-stream refusal texts and the skipped-unreadable note did not occur in this run (host-tested only); the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

### 7. Results
v1.49.13 released: commit `975064c`, tag `v1.49.13`, release id `500031192`. The
stream-choice rules and refusal texts of the automatic prototype and the 64-bit grouping now
run in the Rust core (`ima_core` 0.19.0, 96 JNI exports). Behaviour, stored data and formats
are unchanged. The next candidate is step 4l: the pure text helpers of `PrototypeReport`. The
audit follow-up commit narrows the device-run claims (fresh-run stream choice and Continue
hint only; the continued-run choice and `pickStream` are host-tested) and corrects stale
comments in `CoreNative.kt`, `Auto.kt` and `PrototypeFormat.kt`; no behaviour change.

### 8. What remains unresolved
- The continued-run stream choice (`savedStreamIndex` / `isCheckpointStream`) was not exercised
  on the device: the run used `Start: fresh weights`. `pickStream` has no production caller (the
  fresh choice uses `pickReadableStream`); it is host-tested only.
- The short-stream, offset, mismatch and unreadable-stream refusal texts and the
  skipped-unreadable note with a skipped stream were not exercised on the device (the device
  run had no refusal); they are host-tested (`CoreStreamTest`, `PrototypeTextTest`).
- The `CoreNative.proto*` failure fallbacks were not provoked on the device (JNI calls succeed
  on the device path); the rules are host-tested.
- `f3`, `pct`, `floats` stay Kotlin by decision; the `PrototypeReport` text helpers stay Kotlin
  for now.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.12: Rust core migration step 4j — rate, budget and label rules of the automatic prototype in the core

### 1. What problem or opportunity was identified
After step 4i (`protoeval.rs`, masks and evaluation texts) the automatic prototype still kept its
rate, budget, label and ETA rules in Kotlin (`PrototypeFormat`): `normalizeScale`, `rateLabel`,
`rateNote`, `rateChoiceLabel`, `rateArmLabel`, `rateChoiceIndex`, `autoBudgetLabel`,
`autoLearnScale`, `clampCustomChunks`, `autoCustomLabel`, `trainMoreLabel`, `budgetPrefKey`,
`budgetPrefIndex`, `customChunksFromTyped`, `fmtEta` and the arm mask note `armMaskNote`. The
migration plan moves these pure rules into the Rust core in one step 4j, with behaviour
unchanged.

### 2. What was investigated
`PrototypeFormat.kt`, the replaced Kotlin rules, their callers (pipeline, Dashboard, report,
Experiment 13), `protoeval.rs` (mask and label helpers, `group_int`), `bridge.rs` export
patterns, `CoreNative.kt`, `PrototypeTextTest` (64 tests, the parity oracle) and the v1.49.11
docs. `group_long` in `protoeval.rs` had no caller and was removed (it would warn). `f3`, `pct`
and `floats` were left in Kotlin: `f3` / `pct` depend on platform `Formatter` tie rounding and
`floats` is a `JSONArray` accessor.

### 3. What changes were implemented
- `appcore/src/protoformat.rs` (new, 487 lines, 5 Rust tests): constants `SCALE_MIN` (0.0625),
  `SCALE_MAX` (16), `CUSTOM_CHUNKS_MIN` (1), `CUSTOM_CHUNKS_MAX` (4,096), `RATE_CHOICES`,
  `AUTO_BUDGETS` and `BUDGET_PREF_KEYS`; functions `group_int` (moved from `protoeval.rs`),
  `normalize_scale`, `rate_label`, `rate_note`, `rate_choice_label`, `rate_arm_label`,
  `rate_choice_index`, `budget_name`, `budget_learn_scale`, `budget_label`, `clamp_custom_chunks`,
  `custom_label`, `train_more_label`, `budget_pref_key`, `budget_pref_index`,
  `custom_chunks_from_typed` and `fmt_eta`.
- `appcore/src/protoeval.rs` (364 lines, 5 tests): new `arm_mask_note(result_json)` ("" without
  `vocabMaskHi`, " · loss masked to N ids" through `vocab_label`, " · NOT masked (all 256,000 ids:
  <maskError>)"); `object_of` is reusable inside the module; imports `protoformat::group_int`.
- `appcore/src/bridge.rs` (880 lines): 16 new `nativeProto*` exports (`nativeProtoRateScale`,
  `nativeProtoRateLabel`, `nativeProtoRateNote`, `nativeProtoRateChoiceLabel`,
  `nativeProtoRateArmLabel`, `nativeProtoRateChoiceIndex`, `nativeProtoBudgetName`,
  `nativeProtoBudgetScale`, `nativeProtoBudgetLabel`, `nativeProtoCustomLabel`,
  `nativeProtoClampCustomChunks`, `nativeProtoTrainMoreLabel`, `nativeProtoBudgetPrefKey`,
  `nativeProtoBudgetPrefIndex`, `nativeProtoCustomChunksFromTyped`, `nativeProtoFmtEta`) plus
  `nativeEvalArmMaskNote(armJson)`; 67 → 84 exports.
- `appcore/src/lib.rs` (767 lines), `Cargo.toml`, `Cargo.lock`: `ima_core` 0.18.0, new module
  in the crate docs, version test 0.18.0; `jsonfields.rs` untouched.
- `CoreNative.kt` (551 lines): 16 fail-safe `proto*` wrappers and `evalArmMaskNote` (fallbacks:
  1.0 for the two scales, 0 for `protoRateChoiceIndex`, the Kotlin Custom limits for
  `protoClampCustomChunks`, "quick" for `protoBudgetPrefKey`, -1 for `protoBudgetPrefIndex`,
  clamped `lastValid` for `protoCustomChunksFromTyped`, "" for the text functions; 84 functions).
- `PrototypeFormat.kt` (442 lines): delegates `normalizeScale`, `rateLabel`, `rateNote`,
  `rateChoiceLabel`, `rateArmLabel`, `rateChoiceIndex`, `armMaskNote`, `autoBudgetLabel`,
  `autoBudgetName`, `autoLearnScale`, `clampCustomChunks`, `autoCustomLabel`, `trainMoreLabel`,
  `budgetPrefKey`, `budgetPrefIndex`, `customChunksFromTyped`, `fmtEta`; `SCALE_MIN` / `SCALE_MAX`
  removed from Kotlin; `AUTO_BUDGET_PREF_KEYS` is built with `budgetPrefKey`; `autoBudget` stays a
  list lookup; `f3`, `pct`, `floats` stay Kotlin.
- Tests: new `CoreProtoTest.kt` (113 lines, 3 tests): `specTablesMatchTheCoreRules`,
  `rateLabelMatchesBigDecimalForTheEngineRange`, `customChunksFromTypedMatchesKotlinParsing`.
- `app/build.gradle.kts`: versionCode 98, versionName 1.49.12; rebuilt `libima_core.so`;
  `dist/IMA-Trainer-1.49.12.apk`.

### 4. Which files and components were affected
Rust: `appcore/src/protoformat.rs` (new), `protoeval.rs`, `bridge.rs`, `lib.rs`, `Cargo.toml`,
`Cargo.lock`. Kotlin: `CoreNative.kt`, `PrototypeFormat.kt`; test: `CoreProtoTest.kt` (new).
Libraries: `jniLibs/{arm64-v8a,x86_64}/libima_core.so`. `app/build.gradle.kts`;
`dist/IMA-Trainer-1.49.12.apk`; docs (README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS,
FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
The moved functions are pure rules with no Android dependency, so they belong in the core under
the migration plan; one new module keeps them together with the tables they use. The Kotlin API
of `PrototypeFormat` stays the same, so callers do not change and the 64 existing
`PrototypeTextTest` cases test the core through the same surface. Keeping `f3`, `pct` and
`floats` in Kotlin avoids copying a platform formatter and a JSON accessor. The new
`CoreProtoTest` locks the Kotlin tables (which stay compile-time constants) to the core rules.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 73 passed on Windows (74 on
  Unix hosts), 0 failed, no warnings.
- Libraries: rebuilt with NDK 28.2.13676358: arm64-v8a 731,712 B (+13,152), x86_64 818,792 B
  (+14,600), 84 Java exports each (`llvm-nm`); engine and tokenizer unchanged.
- Build 544: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 4s, EXIT=0, 218 tests in 29 classes, 0 failed (`CoreProtoTest` 3 tests),
  `grep -c '^w: '` = 0. APK 12,585,277 B `3036940e5e3422cab0b44fc71acbc3f6047ee8d85a4ac2bb45d4d4b56c200473`, versionCode 98 / 1.49.12, cert
  unchanged, packaged `libima_core.so` 731,712 / 818,792 B.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.11 with its data): the v1.49.12 release APK (versionCode 98) was installed with `adb install -r` over the v1.49.11 app (versionCode 97) on its data (4 history entries, checkpoint proto_1227_121250); the v1.49.11 launch check at 12:51:17 downloaded v1.49.12 (`Update v1.49.12 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`), Check now at 12:52:05 and 12:52:15 served the cached APK (`Update v1.49.12 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`, no new download); the v1.49.12 launch check at 12:52:46 and Check now at 12:54:04 showed `Installed: v1.49.12 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.12 (latest release: v1.49.12).`; Hardware card: `Computed by the Rust core: ima_core 0.18.0 (Rust).`; the saved v1.49.11 result card shown by the v1.49.12 app carried `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 167 s → checkpoint `proto_1227_125546` (512 tokens, 3.44 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (5 runs)` and report `RUN HISTORY (newest first, 5 runs)` with the new `#1  12-27 12:58 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.44 tok/s · proto_1227_125546 · loss masked to 11,262 ids` first and the earlier `#2`–`#5` entries after it; the crash buffer was cleared at the start of the run and was empty at the end; tapping `Install update` through the Android system installer was not exercised; arm64 and a physical phone were not tested.

### 7. Results
v1.49.12 released: commit `fe94510`, tag `v1.49.12`, release id `499990827`. The rate,
budget, label and ETA rules and texts of the automatic prototype and the arm mask note now run
in the Rust core (`ima_core` 0.18.0, 84 JNI exports). Behaviour, stored data and formats are
unchanged. The next candidate is step 4k: the stream-choice rules and refusal texts.

### 8. What remains unresolved
- The `CoreNative.proto*` failure fallbacks were not provoked on the device (JNI calls succeed
  on the device path); the Kotlin tables and rules are host-tested (`CoreProtoTest`,
  `PrototypeTextTest`).
- `armMaskNote` / `nativeEvalArmMaskNote` was not exercised on the device: the emulator flow
  never opened Experiments (the only caller); it is host-tested through `PrototypeTextTest` and
  `CoreProtoTest`. The rate texts on the Training tab and in experiment 13 were not exercised on
  the device either (host-tested).
- `f3`, `pct`, `floats`, the stream-choice rules (`minStreamTokens`, `pickStream`,
  `pickReadableStream`, `savedStreamIndex`, `skippedUnreadable`, `skippedUnreadableNote`,
  `isCheckpointStream`) and the refusal texts (`offsetError`, `shortStreamError`,
  `streamMismatchError`, `unreadableStreamError`, `continueHint`) stay Kotlin until step 4k.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.11: step 4i audit follow-up — JNI double reference value, single-rule core docs, full ln sweep

### 1. What problem or opportunity was identified
The v1.49.10 audit named small gaps, no defect: the reference value crossed the bridge as
`f64` bits in decimal text and was decoded in Kotlin with `toLongOrNull()` /
`Double.fromBits`, although JNI `double` is exact IEEE-754; the reference rule read the
`evalUniformNll` key with a redundant `has` check; the `protoeval.rs` module header restated
every rule; the spec constants exist in Kotlin and in Rust without a lock; `jsonfields.rs` did
not list `protoeval.rs` as a consumer; and the `Math.log` parity of the uniform reference was
sampled on 561 ids instead of all ids.

### 2. What was investigated
`protoeval.rs`, `bridge.rs` (export patterns, `jdouble`/`jstring` helpers), `CoreNative.kt`,
`PrototypeFormat.kt`, `CoreEvalTest.kt`, `jsonfields.rs` header and the v1.49.10 audit report.
A host sweep of all ids 2..256,000 showed the `%.3f` text of Rust `ln(id)` equals
`String.format(Locale.US, "%.3f", Math.log(id))` for every id, so the full sweep can be the
test (it runs in 4.0 s).

### 3. What changes were implemented
- `appcore/src/protoeval.rs` (334 lines): `eval_reference` is replaced by
  `eval_reference_value(result_json) -> f64` and `eval_reference_label(result_json) -> String`,
  both from the one rule `reference()`; `stored = opt_double(o, "evalUniformNll", -1.0)`
  replaces the `has` branch; the module header keeps only the decisions (constants mirror the
  Kotlin spec values, number text stays Kotlin, strict `serde_json` input); each rule is
  stated once in its function doc. Tests use a `reference_of` helper.
- `appcore/src/bridge.rs`: `nativeEvalReference` is replaced by `nativeEvalReferenceValue`
  (`jdouble`) and `nativeEvalReferenceLabel` (`jstring`); 66 → 67 exports; module doc updated.
- `appcore/src/jsonfields.rs`: header lists `protoeval.rs` (comment only).
- `appcore/src/lib.rs`: version test expects `ima_core 0.17.0 (Rust)`; `Cargo.toml` and
  `Cargo.lock` 0.17.0.
- `CoreNative.kt` (456 lines): `evalReference` calls the two exports under `runCatching`; the
  bit-text decoding is removed; externs and docs updated (67 functions).
- `PrototypeFormat.kt` (466 lines): KDoc note on the JNI `double`; no logic change.
- `CoreEvalTest.kt` (7 tests): new `specConstantsMatchTheCoreRules`;
  `uniformReferenceFormatsLikeMathLogForEveryId` replaces the 561-id sample (all ids
  2..256,000, `evalIdsFromLabel` checks every 4096 ids).
- `app/build.gradle.kts`: versionCode 97, versionName 1.49.11; rebuilt `libima_core.so`;
  `dist/IMA-Trainer-1.49.11.apk`.

### 4. Which files and components were affected
Rust: `appcore/src/protoeval.rs`, `bridge.rs`, `jsonfields.rs` (comment), `lib.rs`,
`Cargo.toml`, `Cargo.lock`. Kotlin: `CoreNative.kt`, `PrototypeFormat.kt` (KDoc); test:
`CoreEvalTest.kt`. Libraries: `jniLibs/{arm64-v8a,x86_64}/libima_core.so`.
`app/build.gradle.kts`; `dist/IMA-Trainer-1.49.11.apk`; docs (README, CHANGELOG,
DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
A JNI `double` is the exact IEEE-754 value, so the text encoding is not needed; two calls of
the same small rule (a few hundred bytes of JSON) keep one core rule and a simple bridge.
Keeping the constants in Kotlin and locking them with a host test (`CoreEvalTest`) avoids
runtime JNI calls for compile-time constants while catching drift. The full sweep closes the
theoretical 1-ulp question for the text the app shows, and it is fast enough for the host
suite.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 67 passed on Windows (68 on
  Unix hosts), 0 failed.
- Libraries: rebuilt with NDK 28.2.13676358: arm64-v8a 718,560 B (+2,312), x86_64 804,192 B
  (+1,856), 67 Java exports each; engine and tokenizer unchanged.
- Build 543: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 34s, EXIT=0, 215 tests in 28 classes, 0 failed (`CoreEvalTest` 7 tests, 4.0 s),
  `grep -c '^w: '` = 0, no `warning` lines. APK 12,570,701 B `ed36c695eb598488766a682e17f862517c25d80653c506782e5f3194f3b157ca`,
  versionCode 97 / 1.49.11, cert unchanged, packaged `libima_core.so` 718,560 / 804,192 B.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.10 with its data): the v1.49.11 release APK (versionCode 97) was installed with `adb install -r` over the v1.49.10 app (versionCode 96) on its data (3 history entries, checkpoint proto_1227_113436); the v1.49.11 launch check at 12:10:15 and Check now at 12:11:07 showed `Installed: v1.49.11 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.11 (latest release: v1.49.11).`; Hardware card: `Computed by the Rust core: ima_core 0.17.0 (Rust).`; the saved v1.49.10 result card shown by the v1.49.11 app carried the core rules `loss masked to 11,262 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 161 s → checkpoint `proto_1227_121250` (512 tokens, 3.48 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (4 runs)` and report `RUN HISTORY (newest first, 4 runs)` with the new `#1  12-27 12:15 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.48 tok/s · proto_1227_121250 · loss masked to 11,262 ids` first and the earlier `#2`–`#4` entries after it; no am_anr or am_crash entry for com.iqmax.ima, but the crash buffer held two `uiautomator` FATAL entries (PID 3542 at 12:02:40 and PID 5659 at 12:06:30) from diagnostic dumps made by hand that collided with the automation, which also lost the Settings screen of the v1.49.10 app after its first open, so the v1.49.10 app's own update flow to v1.49.11 was not captured in a UI dump this round; a retry pass was blocked because Android refuses a version downgrade (`INSTALL_FAILED_VERSION_DOWNGRADE` on `adb install -r -d` and on reinstall after `pm uninstall -k`), and the v1.49.11 reinstall over the kept data showed the 4 history entries intact; the updater's download and cached-APK branches were therefore not exercised on the device in v1.49.11 — their code is unchanged since v1.49.10, where the device run covered them.

### 7. Results
v1.49.11 released: commit `d8025ae`, tag `v1.49.11`, release id `499948986`. The v1.49.10
audit cleanups are closed: the reference value is a JNI `double`, the reference rule reads its
fields once, the module header is trimmed, `jsonfields.rs` lists the consumer, the spec
constants are locked by a test, and the `ln` text matches `Math.log` for all 255,999 ids.
Behaviour is unchanged; the next candidate is the remaining `PrototypeFormat` text layer.

### 8. What remains unresolved
- The reference fallback paths (a stored-only NLL without a label, a missing or invalid label)
  and the `CoreNative` null fallbacks were not provoked on the device; they are host-tested
  (`CoreEvalTest`, `PrototypeTextTest`).
- The value itself can differ from `Math.log` by one unit in the last place for an individual id
  (the 1-ulp question is closed only for the shown `%.3f` text; `11262` and `256,000` are
  bit-equal).
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.10: Rust core migration step 4i — mask and evaluation rules of the automatic prototype in the core

### 1. What problem or opportunity was identified
`PrototypeFormat` still held rule logic in Kotlin: which vocabulary mask is valid, how a mask or
the uniform-reference label is printed and read, the org.json mask reads of a saved result and
the choice of the held-out uniform reference. Step 4i moves those rules to the Rust core so
that the rule layer has one home, with the existing 64 host tests of `PrototypeTextTest` plus a
new parity test as the oracle. The text formatting (`f3`, `pct`, `fmtEta`, `floats`, error
texts, budget and stream helpers) stays in Kotlin for now.

### 2. What was investigated
`PrototypeFormat.kt` functions and their KDocs (the specification), `PrototypeTextTest.kt`
(oracle), the JNI export pattern in `appcore/src/bridge.rs` and `CoreNative.kt`, the org.json
readers in `jsonfields.rs`, the Kotlin trim set `hf::trim_kotlin` and the Unicode digit table
`netupdate::nd_digit`. A small host probe (`FmtProbe.java`) checked `String.format("%.3f",
1.0005)`: JDK 21 gives `1.001` (it rounds the shortest decimal text), while older JDK and
Android libcore Formatter code rounds the binary value (`1.000`). Moving the number text to
Rust would force one rounding rule on every platform, so `unseenSummary` keeps
`String.format(Locale.US, …)` and the core returns the exact reference value bits.

### 3. What changes were implemented
- `appcore/src/protoeval.rs` (338 lines, new): `normalize_mask`, `vocab_mask`, `vocab_label`,
  `ids_from_label`, `loss_mask`, `eval_mask`, `eval_reference` (returns
  `[uniform f64 bits as decimal text, ln label]`); 4 Rust tests.
- `appcore/src/netupdate.rs`: `nd_digit` is `pub(crate)`. `appcore/src/lib.rs`: `pub mod protoeval;`
  and the version test expects `ima_core 0.16.0 (Rust)`. `appcore/Cargo.toml` and
  `appcore/Cargo.lock`: version 0.16.0.
- `appcore/src/bridge.rs`: 7 new JNI exports (`nativeEvalNormalizeMask`, `nativeEvalVocabMask`,
  `nativeEvalVocabLabel`, `nativeEvalIdsFromLabel`, `nativeEvalLossMask`, `nativeEvalMask`,
  `nativeEvalReference`; 59 → 66).
- `app/src/main/java/com/iqmax/ima/CoreNative.kt` (453 lines): fail-safe `eval*` wrappers
  (`evalReference` returns `Pair<Double, String>?`).
- `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt` (466 lines): `normalizeMask`, `lossMask`,
  `vocabMask`, `evalMask`, `vocabLabel` and `idsFromLabel` delegate to the core; `unseenSummary`
  takes the reference from `CoreNative.evalReference` and formats as before; constants stay.
- `app/src/test/java/com/iqmax/ima/CoreEvalTest.kt` (new, 6 tests): parity against the replaced
  Kotlin rules, labels, `idsFromLabel` over all 65,536 BMP characters plus 33 fixed labels,
  org.json mask reads, reference choice on 20 result shapes, `%.3f` text on 561 ids.
- `app/build.gradle.kts`: versionCode 96, versionName 1.49.10; rebuilt `libima_core.so`
  (716,248 / 802,336 B); `dist/IMA-Trainer-1.49.10.apk`.

### 4. Which files and components were affected
Rust: `appcore/src/protoeval.rs` (new), `appcore/src/bridge.rs`, `appcore/src/lib.rs`,
`appcore/src/netupdate.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`. Kotlin: `CoreNative.kt`,
`PrototypeFormat.kt`; tests: `CoreEvalTest.kt` (new). Libraries:
`jniLibs/{arm64-v8a,x86_64}/libima_core.so`. `app/build.gradle.kts`; `dist/IMA-Trainer-1.49.10.apk`;
docs (README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING,
RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
The moved functions are rules with no Android dependency, so they run in host tests and on the
device through the same code. Reusing `jsonfields.rs`, `hf::trim_kotlin` and `netupdate::nd_digit`
keeps one implementation of org.json reads, Kotlin trimming and Character.isDigit semantics.
`evalReference` returns the value as exact `f64` bits so that no precision is lost between Rust
and Kotlin and the platform Formatter keeps ownership of tie rounding. Fail-safe Kotlin wrappers
keep the old fallback behavior when the library is missing or a call fails.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 67 passed on Windows (68 on
  Unix hosts), 0 failed (4 new tests in `protoeval.rs`).
- Libraries: rebuilt with NDK 28.2.13676358: arm64-v8a 716,248 B, x86_64 802,336 B, 66 Java
  exports each; engine and tokenizer unchanged.
- Build 542: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 1m 57s, EXIT=0, 214 tests in 28 classes, 0 failed (`CoreEvalTest` 6,
  `PrototypeTextTest` 64, `CoreHistoryTest` 8, `UpdateCacheTest` 9, `UpdateVersionTest` 6),
  `grep -c '^w: '` = 0, no `warning` lines. APK 12,571,193 B `0af31f3b4ac62858371705e2ca192b77792cd9471611015cc9b3fad2743b9aa4`,
  versionCode 96 / 1.49.10, cert unchanged, packaged `libima_core.so` 716,248 / 802,336 B.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.9 with its data): v1.49.9 (versionCode 95) installed with its data; with v1.49.10 published, the v1.49.9 app's launch check at 11:29:27 found v1.49.10 and auto-downloaded the APK (`Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.10 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 11:31:18 and 11:31:24 showed `Update v1.49.10 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.7 s and 2.6 s with no download: the cached-APK branch of the v1.49.9 app (`cachedApkDecision` with `{ cachedSha256(cached) }` and core `sha256File`; the first device run of `cachedApkDecision`); `adb install -r` of the v1.49.10 release APK over v1.49.9 (versionCode 96); the v1.49.10 launch check at 11:31:38 and Check now at 11:32:57: `Installed: v1.49.10 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.10 (latest release: v1.49.10).`; Hardware card: `Computed by the Rust core: ima_core 0.16.0 (Rust).`; the saved v1.49.9 result card, shown by the v1.49.10 app through the core rules: `loss masked to 11,262 of 256,000 ids` and `✓ unseen: NLL 9.015 (13.01 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)` (the same unseen line in the report); fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 150 s → checkpoint `proto_1227_113436` (512 tokens, 3.76 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (3 runs)` and report `RUN HISTORY (newest first, 3 runs)` with the new `#1  12-27 11:37 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.76 tok/s · proto_1227_113436 · loss masked to 11,262 ids` first and the earlier `#2` and `#3` entries after it; crash buffer 0 lines (no am_anr or am_crash entry for com.iqmax.ima).

### 7. Results
v1.49.10 released: commit `3a928b0`, tag `v1.49.10`, release id `499920709`. The mask and
evaluation rules of the automatic prototype now run in the Rust core (`ima_core` 0.16.0, 66 JNI
functions). The next candidate is the remaining text layer of `PrototypeFormat` (`f3`, `pct`,
`fmtEta`, `floats`, the offset / stream error texts, budget and stream choice helpers), with
the 64 host tests as the oracle; `PrefsJson` and `PrototypePrefs` stay Kotlin.

### 8. What remains unresolved
- The reference fallback paths (a stored-only NLL without a label, a missing or invalid label)
  were not exercised on the device: the saved result carried a label; they are host-tested
  (`CoreEvalTest` reference table, `PrototypeTextTest`).
- The `CoreNative` wrapper failure fallbacks (null from the core) were not provoked on the
  device; they are covered by the null handling in `PrototypeFormat` and the wrapper code.
- The `%.3f` / `%.2f` text at an exact tie depends on the platform Formatter (JDK 21 against
  older JDK / Android libcore); the core returns the exact bits, the text stays Kotlin.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.9: v1.49.8 audit cleanups — cached-APK decision with a lazy hash, one size rule, dead history wrapper removed

### 1. What problem or opportunity was identified
The v1.49.8 audit named four things. The refactored line in `Updates.check` that reads the
cached hash on demand (`if (cachedApkNeedsHash(...)) cachedSha256(cached) else null`) was
covered only by inspection: no host test ran it and v1.49.8 on the device saw only
`up to date`. The size guard was written twice (`cachedApkHit` and `cachedApkNeedsHash`).
`PrototypeStore.historyEntry` had test callers only, and its `finishedAt` parameter was a
fallback time. The `jsonfields.rs` module header described `opt_double` a second time next
to the function docs.

### 2. What was investigated
`UpdateCache.kt` and the cached branch of `Update.kt`; `UpdateCacheTest.kt`;
`PrototypeStore.kt` history functions and the `PrototypeTextTest` callers of `historyEntry`;
the `jsonfields.rs` module and function docs; the v1.49.8 library binary against a rebuilt one
(same sizes, 9 bytes different: the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical), so the comment-only edit does not change code).

### 3. What changes were implemented
- `app/src/main/java/com/iqmax/ima/UpdateCache.kt` (66 lines): private
  `cachedSizeMatches(cachedSize, assetSize)`; `cachedApkHit` and `cachedApkNeedsHash` use it;
  new `cachedApkDecision(cachedSize, assetSize, assetSha, sha: () -> String?)` calls `sha()`
  at most once, only when `cachedApkNeedsHash` is true, then returns the `cachedApkHit` code.
- `app/src/main/java/com/iqmax/ima/Update.kt`: `val hit = cachedApkDecision(cachedLen,
  assetSize, assetSha256) { cachedSha256(cached) }` replaces the two-line wiring; comment
  updated.
- `app/src/main/java/com/iqmax/ima/PrototypeStore.kt` (131 lines): `historyEntry` wrapper
  removed (no production caller; `appendHistory` and `loadHistory` call the core directly).
- `app/src/test/java/com/iqmax/ima/UpdateCacheTest.kt`: new `decisionHashesOnlyWhenTheHashCanDecide`
  (counting lambda: calls 0 or 1) and `decisionFollowsTheHashOutcome` (explicit
  expected-hit table: null, empty, other and uppercase hashes, unknown asset size, wrong size;
  the number of hash readings is asserted for each case), 9 tests. After the v1.49.9 audit the
  body of `decisionFollowsTheHashOutcome` was rewritten as that explicit table (test-only, no
  main-source change; the release APK is unchanged).
- `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`: private test helper `historyEntry`
  calling `CoreNative.historyEntry` (same `JSONException` text on a non-finite number); KDoc
  updated. `CoreHistoryTest.kt` KDoc notes the removed wrapper.
- `appcore/src/jsonfields.rs` (465 lines): module header four lines for `opt_double` pointing
  to the function docs; the hex-float difference sentence moved to `opt_double`.
- `app/build.gradle.kts`: versionCode 95, versionName 1.49.9; `dist/IMA-Trainer-1.49.9.apk`.

### 4. Which files and components were affected
Kotlin: `UpdateCache.kt`, `Update.kt`, `PrototypeStore.kt`; tests: `UpdateCacheTest.kt`,
`PrototypeTextTest.kt`, `CoreHistoryTest.kt`; Rust: `appcore/src/jsonfields.rs` (comments
only); `app/build.gradle.kts`; `jniLibs/{arm64-v8a,x86_64}/libima_core.so` (rebuilt);
`dist/IMA-Trainer-1.49.9.apk`; docs (README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS,
FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
`cachedApkDecision` keeps the rule pure and moves the 'is the hash needed' question into one
call, with the hash as a lambda, so a counting lambda in a host test proves that the hash is
read only when it can change the decision; `Updates.check` becomes one line that passes
`cachedSha256`. Removing the unused wrapper deletes dead code; the tests keep the old
`JSONException` check against the core function. The doc trim keeps one authoritative
description of `opt_double`.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 63 passed on Windows (64 on
  Unix hosts), 0 failed (comment-only edit).
- Libraries: rebuilt with the NDK 28.2.13676358 script: arm64-v8a 709,208 B, x86_64 794,216 B,
  59 exports each; `cmp` against the v1.49.8 libraries: 9 bytes differ in each (the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical)).
- Build 541: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 32s, EXIT=0, 208 tests in 27 classes, 0 failed (`UpdateCacheTest` 9,
  `PrototypeTextTest` 64, `CoreHistoryTest` 8, `UpdateVersionTest` 6), `grep -c '^w: '` = 0, no
  `warning` lines. APK 12,562,977 B `35cc734c…bc689897`, versionCode 95 / 1.49.9, cert
  unchanged, packaged `libima_core.so` 709,208 / 794,216 B; engine and tokenizer unchanged.
- v1.49.9 audit follow-up (test only): `UpdateCacheTest.decisionFollowsTheHashOutcome` rewritten as an explicit expected-hit table with the number of hash readings; `./gradlew --no-daemon :app:testDebugUnitTest` → BUILD SUCCESSFUL in 43s, EXIT=0, 208 tests in 27 classes, 0 failed, `grep -c '^w: '` = 0, no `warning` lines; release APK unchanged; tests 27 files / 4437 lines.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.8 with its data): v1.49.8 (versionCode 94) installed with its data; with v1.49.9 published, the v1.49.8 app's launch check at 10:34:57 found v1.49.9 and auto-downloaded the APK (`Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.9 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 10:36:10 and 10:36:16 showed `Update v1.49.9 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.9 s and 2.3 s with no download: the cached-APK branch of the v1.49.8 app (`cachedApkNeedsHash` + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.9 release APK over v1.49.8 (versionCode 95); launch check at 10:36:29 and Check now at 10:37:46: `Installed: v1.49.9 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.9 (latest release: v1.49.9).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Quick 32-chunk run on the existing AVD data (stream auto_1227_094921.tokens 480,812 tokens, vocabulary 11,262 tokens reused): READY in 148 s → checkpoint `proto_1227_103855` (512 tokens, 3.87 tok/s, EMA 15.313, next 9.162, top-1 2.0%, eval 9.015); Dashboard card `RUN HISTORY — newest first (2 runs)` and report `RUN HISTORY (newest first, 2 runs)` with the new `#1  12-27 10:41 · Quick 32 chunks · fresh weights` / `512 tokens · EMA 15.313 · next 9.162 · top-1 2.0% · eval 9.015` / `3.87 tok/s · proto_1227_103855 · loss masked to 11,262 ids` first and the earlier `#2  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` second (the history file grew from one entry to two through the core `historyAppend`); crash buffer 0 lines.

### 7. Results
v1.49.9 released: commit `633fdbe`, tag `v1.49.9`, release id `499869924`. The three
v1.49.8 audit code notes are closed: the cached-APK decision with a lazy hash is pure and
host-tested, one size rule serves the cache helpers, and the test-only history wrapper is
gone. The next candidate is `PrototypeFormat` text formatting (64 host tests as the parity
oracle, a large JNI surface); `PrefsJson` and `PrototypePrefs` stay Kotlin.

Audit notes (v1.49.9): the 9-byte library difference is the recorded source line numbers of panic sites in `jsonfields.rs` inside `.data.rel.ro`, shifted by the removed comment lines (columns and code identical), not a build id; the module bullet is four lines; `UpdateCacheTest.decisionFollowsTheHashOutcome` now uses an explicit expected-hit table (test-only, release APK unchanged); the release body lists `cachedApkDecision` as host-tested only; `cachedApkHit` stays public for tests (candidate for `internal` next); the emulator paragraph repeats in six docs.

### 8. What remains unresolved
- The v1.49.9 cached-APK decision (`cachedApkDecision` in `Updates.check`) did not run on the
  device: v1.49.9 saw only `up to date`; the two cached checks were made by the v1.49.8 app
  with its own rule (`cachedApkNeedsHash` + `cachedApkHit`). It is host-tested
  (`UpdateCacheTest`, counting lambda).
- Tapping `Install update` through the Android system installer was not exercised.
- A cached update APK that becomes unreadable or has the wrong size on the device was not
  provoked; the rule is host-tested.
- The history 12-entry cap and a hand-edited history file were not exercised on the device
  (the run added a second entry to a one-entry file); `CoreHistoryTest` covers the cap.
- `cachedApkHit` is public only for tests (production calls it through `cachedApkDecision`); make it `internal` in the next source release. The emulator evidence paragraph is copied into six docs; one canonical copy in `TESTING.md` with links would stop drift.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.8: Rust core migration step 4h — run-history JSON, org.json optDouble, cached-APK rule owner

### 1. What problem or opportunity was identified
The v1.49.7 audit named `PrototypeStore` run-history JSON as the next small Kotlin module for
the Rust core: the history entry, the first-use seeding and the append rule used org.json
coercion rules (`optLong`, `optInt`, `optDouble`, `optString`) and had only host tests against
org.json. `jsonfields.rs` had no double reader, so `optDouble` had to be written to org.json
20240303 semantics first. The same audit noted that the cached-APK hash decision had no single
owner (`sizeOk` guard inline in `Updates.check`), that `UpdateCache.kt` returned bare numbers,
that `UpdateVersionTest` repeated rule cases already covered in Rust, and that `netupdate.rs`
comments named an old parity test.

### 2. What was investigated
org.json 20240303 `optDouble` / `optNumber` / `stringToNumber` (read from the jar and probed on
the host JVM with `OptDoubleProbe.java` and `OptDoubleProbe2.java`): a JSON number as `f64`; a
string gated by an ASCII digit or `-` as first character; decimal notation through
`BigDecimal(String)` when the syntax fits and the exponent is in −2,147,483,647..=2,147,483,648,
else `Double.valueOf` (trailing `d`/`f`/`D`/`F` suffix and spaces ≤ U+0020 accepted, finite
result); integer notation with the leading-zero rule; hex float strings (`"0x1.8p1"` → 3.0)
reachable only through `Double.valueOf`. The Kotlin `historyEntry`, `loadHistory` seed and
`appendHistory` code in `PrototypeStore.kt`, `CoreNative.kt` and the `UpdateCache`/`Update`
cached branch.

### 3. What changes were implemented
- `appcore/src/protohistory.rs` (new, 275 lines): `MAX = 12`; `entry_json(result_json, fallback_time)`
  (13 fields: `time` = `optLong("finishedAt", fallback)`, `budgetChunks`/`vocabLossMask` =
  `optInt(..., 0)`, `resumedTokens`/`trainedTokens` = `optLong(..., 0)`, `loss`/`lossNext`/
  `top1Acc`/`evalNll` = `optDouble(..., -1.0)`, `tokensPerSec` = `optDouble(..., 0.0)`,
  `startWeights`/`resumedFrom`/`checkpoint` = `optString(..., "")`; a non-finite double returns
  `None`), `append_json(old, result_json, now)` (new entry first + first 11 old entries
  unchanged), `seed_json(result_json)` (one entry only for status `"ready"`, `time` =
  `optLong("finishedAt", optLong("time", 0))`). 5 Rust tests.
- `appcore/src/jsonfields.rs` (469 lines): `opt_double` and its helpers (`decimal_parts`,
  `decimal_f64`, `big_decimal_value`, `string_to_number_f64`); 2 new Rust tests
  (`double_reader_follows_org_json`, `double_string_exponents_follow_big_decimal_then_double`).
- `appcore/src/bridge.rs`: `nativeHistoryEntry(resultJson, fallbackTime)`,
  `nativeHistoryAppend(oldJson, resultJson, now)`, `nativeHistorySeed(resultJson)`; 59 exports.
  `appcore/src/lib.rs`, `Cargo.toml`, `Cargo.lock`: `ima_core` 0.15.0.
- `app/src/main/java/com/iqmax/ima/PrototypeStore.kt`: `historyEntry`, `loadHistory` and
  `appendHistory` go through `CoreNative`; a null entry throws
  `JSONException("JSON does not allow non-finite numbers.")`; `HISTORY_MAX` removed (core `MAX`).
  A seeded ready result with a non-finite number now reads as empty (before, `loadHistory` threw).
- `app/src/main/java/com/iqmax/ima/CoreNative.kt`: wrappers and KDoc for the three calls (59
  functions).
- `app/src/main/java/com/iqmax/ima/UpdateCache.kt`: `CACHE_MISS = 0`, `CACHE_SIZE_VERIFIED = 1`,
  `CACHE_SHA256_VERIFIED = 2`, `cachedApkNeedsHash(cachedSize, assetSize, assetSha)`;
  `Update.kt` uses it and tests `hit != CACHE_MISS`.
- `appcore/src/netupdate.rs`: comments name `trimMatchesKotlinStringTrimForEveryBmpChar`.
- Tests: `CoreHistoryTest` (new, 8 tests; reference `JSONObject`/`JSONArray` code in the test
  file, 62 string forms); `UpdateCacheTest` (new `hashIsNeededOnlyWhenTheDigestCanDecide`, 7
  tests); `UpdateVersionTest` (smoke asserts, new `multiDigitInputsMatchKotlinToIntOrNull`, 22
  pairs incl. the astral digit U+1D7CF, 6 tests); `PrototypeStoreTest` 10 tests unchanged.

### 4. Which files and components were affected
Rust core (`appcore/src/protohistory.rs` new, `jsonfields.rs`, `bridge.rs`, `lib.rs`,
`netupdate.rs`, `Cargo.toml`, `Cargo.lock`, `jniLibs/{arm64-v8a,x86_64}/libima_core.so`); app
(`PrototypeStore.kt`, `CoreNative.kt`, `UpdateCache.kt`, `Update.kt`); tests
(`CoreHistoryTest.kt` new, `UpdateCacheTest.kt`, `UpdateVersionTest.kt`); docs (README,
CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING, RUST_MIGRATION).

### 5. Why the chosen implementation was appropriate
`protohistory.rs` mirrors the replaced Kotlin rules field for field with the shared org.json
readers, so the history file keeps its 13 fields and its 12-entry limit; the Kotlin file I/O
and the `prototype.json` cache stay where they are. Writing a real org.json-compatible
`opt_double` in `jsonfields.rs` lets every later module use it. Putting the hash decision in
`cachedApkNeedsHash` gives the cached-APK reuse rule one owner and keeps `Updates.check` short.
The `CoreHistoryTest` reference code is the old Kotlin/org.json implementation, so the core is
checked against the replaced behaviour on the host.

### 6. What tests or checks were performed
- Rust: `cargo test --release --locked --offline` in `appcore/` → 63 passed on Windows (64 on
  Unix hosts), 0 failed. The first run failed one new test (the test compared
  `entry("not json", 7)` with `entry("{}", 1000)`: the two entries used different fallback times
  of 7 and 1000); the test was corrected.
- Libraries: rebuilt with `buildcore1498.sh` (NDK 28.2.13676358): arm64-v8a 709,208 B, x86_64
  794,216 B, 59 exports each; copied to `jniLibs`.
- Build 540: the first run failed the test compile (`JSONObject.keySet()` is not in the Android
  test classpath; replaced by `names()`); the second run failed
  `CoreHistoryTest.entryMatchesOrgJsonOnATypicalResult` (it compared two `JSONObject`s with
  `equals`, which is identity in org.json; now compared field by field); the third run:
  BUILD SUCCESSFUL in 45 s, EXIT=0, 206 tests in 27 classes, 0 failed, `grep -c '^w: '` = 0, no
  `warning` lines. APK 12,562,573 B `8caf017a…38b516a4`, versionCode 94 / 1.49.8, cert
  unchanged, packaged `libima_core.so` 709,208 / 794,216 B; engine and tokenizer unchanged.
- Emulator (main AVD `ima_test`, API 37; the AVD had v1.49.7 from the previous round): v1.49.7 (versionCode 93) installed; with v1.49.8 published, the v1.49.7 app's launch check at 09:36:26 found v1.49.8 and auto-downloaded the APK (`Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.8 downloaded (12.0 MB, SHA-256 verified). Tap Install update.`); Check now at 09:45:22 and 09:45:27 showed `Update v1.49.8 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.` in 2.4 s each with no download: the cached-APK branch of the v1.49.7 app (its inline size guard + `cachedApkHit` + core `sha256File`); `adb install -r` of the v1.49.8 release APK over v1.49.7 (versionCode 94); launch check at 09:45:49 and Check now at 09:46:55: `Installed: v1.49.8 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.8 (latest release: v1.49.8).`; Hardware card: `Computed by the Rust core: ima_core 0.15.0 (Rust).`; fresh Custom 16 run on fresh AVD data (no token stream or vocabulary yet: from input.txt (Trelis/tiny-shakespeare) the run built vocabulary 11,262 tokens and stream auto_1227_094921.tokens with 480,812 tokens): READY in 84 s → checkpoint `proto_1227_094922` (256 tokens, EMA 14.693, next 9.364, top-1 1.6%, eval 8.602, 3.79 tok/s); Dashboard card `RUN HISTORY — newest first (1 run)` and report dialog `RUN HISTORY (newest first, 1 run)` with the same entry `#1  12-27 09:50 · 16 chunks · fresh weights` / `256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602` / `3.79 tok/s · proto_1227_094922 · loss masked to 11,262 ids` (the history entry built and appended through the core; the seed path was not reached, no saved result existed before the run); crash buffer 0 lines.

### 7. Results
v1.49.8 released: commit `57b02e0`, tag `v1.49.8`, release id `499818205`. Step 4h moves
`PrototypeStore` history JSON to the core and adds the org.json `optDouble` reader; the hash rule
has one owner (`cachedApkNeedsHash`), the hit codes are named, and `UpdateVersionTest` is shorter.
On the device the two cached checks ran in the v1.49.7 app through its own inline size guard +
`cachedApkHit` + core `sha256File`; the v1.49.8 `cachedApkNeedsHash` line in `Updates.check` saw
only `up to date`, and the history run exercised the entry and append calls (no seed: the fresh
AVD data had no saved result). The next candidates are the v1.49.8 audit cleanups (remove or
rename the test-only `PrototypeStore.historyEntry` wrapper, one size guard for `cachedApkHit` and
`cachedApkNeedsHash`) and `PrototypeFormat` text formatting (64 host tests as the parity oracle,
a large JNI surface); `PrefsJson` and `PrototypePrefs` stay Kotlin.

### 8. What remains unresolved
- Tapping `Install update` through the Android system installer was not exercised.
- A cached update APK that becomes unreadable or has the wrong size on the device was not
  provoked; the rule is host-tested (`UpdateCacheTest`).
- A history file with hand-edited non-finite or exotic string numbers on the device was not
  provoked; `CoreHistoryTest` covers 62 string forms on the host.
- The v1.49.8 cached-APK line in `Updates.check` (`cachedApkNeedsHash`) did not run on the device:
  v1.49.8 saw only `up to date`; the two cached checks were made by the v1.49.7 app with its own
  inline rule (host-tested now).
- The history seed (`historySeed`) did not run on the device: the fresh AVD data had no saved
  result before the run, so only the entry and append calls ran (host-tested in `CoreHistoryTest`).
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.7: Kotlin-exact version parsing in the core, pure cached update APK rule, device update path through the core

### 1. What problem or opportunity was identified
The v1.49.6 audit found three things. The core trim rule (`char::is_whitespace` minus NBSP) did not
match the replaced Kotlin `String.trim()`. The cached-APK reuse decision lived inline in
`Updates.check` and had no host test, and `cachedSha256` was not exercised on the device. The
device update flow of v1.49.6 was run by the v1.49.5 app, so the core's newer-release branch and
the cached hash were not verified on the device.

### 2. What was investigated
Kotlin `String.trim()` and `toIntOrNull()` semantics (`Char.isWhitespace` =
`Character.isWhitespace || isSpaceChar`; `Character.digit(c, 10)` for `Nd` digits), the JDK 21
behaviour over the BMP (28 whitespace characters; 36 contiguous Nd blocks of ten digits); the
cached branch of `Updates.check`, `cachedSha256`; and the update flow on the main AVD, where
v1.49.6 was installed.

### 3. What changes were implemented
- `appcore/src/netupdate.rs` (202 lines): `kotlin_space(c)` (28 characters: U+0009–U+000D,
  U+001C–U+001F, U+0020, U+00A0, U+1680, U+2000–U+200A, U+2028, U+2029, U+202F, U+205F, U+3000);
  `ND_ZEROS` (36 BMP `Nd` block starts) and `nd_digit`; `parse_part` (optional `+`/`-`, then
  digits, Int range check) replaces `str::parse::<i32>`. Rust tests `trim_matches_kotlin_string_trim`
  and `parts_parse_like_kotlin_to_int_or_null`.
- `appcore/src/lib.rs`, `Cargo.toml`, `Cargo.lock`: `ima_core` 0.14.0.
- `app/src/main/java/com/iqmax/ima/UpdateCache.kt` (new): `cachedApkHit`, `cachedApkVerified`.
  `Update.kt`: the cached branch uses them; the hash is computed only when the release lists a
  digest and the size matches (with no release digest an unreadable cached file with the right size
  now shows `size verified`; v1.49.6 failed the check there because the hash was always computed).
- Tests: `UpdateCacheTest` (6 tests), `UpdateVersionTest.trimMatchesKotlinStringTrimForEveryBmpChar`
  (parity over all BMP characters against the replaced Kotlin rule). Version 93 / "1.49.7".
- `CoreNative.kt`: doc example `ima_core 0.14.0 (Rust)` and a note on the v1.49.7 trim rule.

### 4. Files and components affected
`appcore/src/netupdate.rs`, `appcore/src/lib.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`app/src/main/java/com/iqmax/ima/UpdateCache.kt` (new), `Update.kt`, `CoreNative.kt`,
`app/src/test/java/com/iqmax/ima/UpdateCacheTest.kt` (new), `UpdateVersionTest.kt`,
`app/build.gradle.kts`, `app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`,
`dist/IMA-Trainer-1.49.7.apk`, README and `docs/`.

### 5. Why this implementation was appropriate
The parity test compares the core with the replaced Kotlin rule over every BMP character instead
of a hand-picked list, so any remaining difference fails the build. The pure `cachedApkHit`
helper makes the cache rule testable without a device or network, and `cachedSha256` stays a
thin wrapper over the core hash. Implementing the Kotlin digit rule (Unicode Nd digits, BMP
only) keeps `Updates.isNewer` identical to v1.49.5 for every input, not only ASCII versions.

### 6. Checks performed
Rust: `cargo test --release --locked` in `appcore/` → 56 passed, 0 failed (one run failed the new
Kannada test because U+0CE7 is Kannada 1, not 7; the expectation was corrected to U+0CED, the
code was right). Libraries: `libima_core.so` 692,328 B (arm64-v8a) and 774,336 B (x86_64),
56 Java exports each. Build 539: the first run compiled with 0 Kotlin warnings and failed
`trimMatchesKotlinStringTrimForEveryBmpChar`: 720 differences over the BMP (U+0660 onwards),
because Kotlin `toIntOrNull()` parses Unicode Nd digits and Rust `parse::<i32>()` accepted ASCII
only. The core digit rule was implemented (36 Nd blocks); rerun: BUILD SUCCESSFUL in 45 s,
EXIT=0, 196 tests in 26 classes, 0 failed, `grep -c '^w: '` = 0, no `warning` lines. APK
12,548,397 B `29fcb28d…ad50747`, versionCode 93 / 1.49.7, cert unchanged, packaged
`libima_core.so` 692,328 / 774,336 B. Emulator (main AVD `ima_test`, API 37; the AVD had
v1.49.6 from the previous round): v1.49.6 (versionCode 92) installed; with v1.49.7 published, the v1.49.6 app's launch check at 08:39:08 compared 1.49.7 with 1.49.6 in its core (true), auto-downloaded the APK and showed `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.7 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now at 08:41:19 showed the same ready text in 2.6 s with no download: the cached-APK branch, hash from `CoreNative.sha256File` in the core; Hardware card in v1.49.6: `ima_core 0.13.0 (Rust).`; `adb install -r` of the v1.49.7 release APK over v1.49.6 (versionCode 93), Check now at 08:43:38: `Installed: v1.49.7 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.7 (latest release: v1.49.7).`; Hardware card: `Computed by the Rust core: ima_core 0.14.0 (Rust).`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off; crash buffer 0 lines.

### 7. Results
v1.49.7 released: commit `10b13cb`, tag `v1.49.7`, release id `499764398`. The three
audit gaps are closed and the update path was verified on the device through the core compare
(true branch in the v1.49.6 app) and the core cached hash. The next candidates are
`PrototypeFormat` text formatting and `PrototypeStore` history JSON.

### 8. What remains unresolved
- No training run on v1.49.7: the main AVD's app data was removed by the v1.49.6 uninstall, so no
  token stream was present; the changed code is the update and network-error path.
- Tapping `Install update` through the Android system installer was not exercised.
- A cached update APK that becomes unreadable on the device (cache-miss branch) was not
  provoked; the rule is covered by `UpdateCacheTest` on the host.
- The `cachedApkHit` wiring inside `Updates.check` (v1.49.7) was not run on the device: the cached
  check in the emulator run was served by the v1.49.6 app, and v1.49.7 only saw `Up to date`. The
  next release's update flow runs it in the installed v1.49.7 app.
- With no release digest an unreadable cached file of the right size now shows `size verified`
  (v1.49.6 failed the check there, because the hash was always computed); recorded in CHANGELOG.
- Follow-ups for v1.49.8: fold the `sizeOk` guard in `Updates.check` into `UpdateCache.kt` (one
  owner for the size rule), name the hit codes, add multi-digit cases to the BMP parity test, and
  fix the two comments in `netupdate.rs` that name the test `trimMatchesKotlinStringTrim` (the
  real name is `trimMatchesKotlinStringTrimForEveryBmpChar`).
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.6: Rust core migration step 4g — update version compare, network-error text, cached APK hash via the core

### 1. What problem or opportunity was identified
The Rust migration roadmap (`docs/RUST_MIGRATION.md`, next candidates) named `NetError` and the
`Update` hash as the remaining small pure modules in Kotlin. The update check also carried a
second copy of the core file hash (`Updates.sha256Hex`, a `MessageDigest` loop) for the cached
APK, and a cached APK that could not be read failed the whole update check instead of counting
as a cache miss.

### 2. What was investigated
`Updates.isNewer`, `check()` and its cached-APK branch, `Updates.sha256Hex` and
`downloadAndVerify`, `NetError.text`, `CoreNative.kt`, the export patterns in
`appcore/src/bridge.rs` and the Rust test conventions in `appcore/src/*.rs`.

### 3. What changes were implemented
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
  25 classes, 0 failed. Version 92 / "1.49.6"; docs updated.

### 4. Files and components affected
`appcore/src/netupdate.rs` (new), `appcore/src/lib.rs`, `appcore/src/bridge.rs`,
`appcore/Cargo.toml`, `appcore/Cargo.lock`, `app/src/main/java/com/iqmax/ima/CoreNative.kt`,
`NetError.kt`, `Update.kt`, `UpdateVersion.kt` (new),
`app/src/test/java/com/iqmax/ima/UpdateVersionTest.kt` (new), `app/build.gradle.kts`,
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`, `dist/IMA-Trainer-1.49.6.apk`,
README and `docs/`.

### 5. Why this implementation was appropriate
The two rules are pure text functions, so they move without Android types; the exception
classification stays in Kotlin because it needs the Java exception classes. The core hash
replaces a duplicate implementation and one failure mode: a cached APK that cannot be read is
now simply not a cache hit. `UpdateVersion.kt` keeps the version rule callable from host tests
without an Android `Context`.

### 6. Checks performed
Rust: `cargo test --release --locked` in `appcore/` → 54 passed, 0 failed (4 new `netupdate`
tests). Android libraries rebuilt with NDK 28.2.13676358: `libima_core.so` 692,168 B (arm64-v8a)
and 774,640 B (x86_64), 56 Java exports each. Build 538: `./gradlew --no-daemon
:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 2m 31s, EXIT=0, 189 tests in
25 classes, 0 failed, `grep -c '^w: '` = 0, no `warning` lines. APK 12,545,861 B
`76c41e1a…17fee408`, versionCode 92 / 1.49.6, cert unchanged, packaged `libima_core.so`
692,168 / 774,640 B. Emulator, release APK over v1.49.5 data (main AVD `ima_test`, versionCode 92 /
1.49.6): versionCode 92 / 1.49.6; fresh Custom 1 chunk → READY 20 s → `proto_1227_074544` (16 tokens, 3.08 tok/s, 6,640 ms/chunk, EMA 13.866; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); System checks card `Computed by the Rust core: ima_core 0.13.0 (Rust).`; Settings → Check now before the release was published: `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.6 (latest release: v1.49.5).` / `Last check: 2026-12-27 07:47:58`; saved test token, airplane mode on, Hardware → Test token: `Token not checked: network unavailable (no connection or timeout)`; token cleared, airplane mode off, reset to Quick/fresh; crash buffer 0 lines. `adb install -r` of the v1.49.6 release APK over 1.49.5, Check now: `Up to date: v1.49.6 (latest release: v1.49.6).`; reset to Quick/fresh; crash buffer 0 lines. The update path with the published v1.49.6 (fresh v1.49.5 install after an uninstall, since the platform refuses a release-APK downgrade) was run by the v1.49.5 app (old Kotlin `isNewer` / `sha256Hex`), not by v1.49.6: the platform refuses a release-APK downgrade (`-d` is debuggable-only), so the app was uninstalled on the main AVD (this removed the test AVD's app data) and v1.49.5 installed fresh; first launch 07:56:53: `Installed: v1.49.5 · source: github.com/kengineerog/phonetrainerapp` / `Update v1.49.6 is downloaded (12.0 MB, SHA-256 verified). Tap Install update.`; Check now again 07:56:58: the same ready text in 2.4 s with no download phase (cached APK, v1.49.5 Kotlin `sha256Hex`); `adb install -r` of the v1.49.6 release APK over v1.49.5 (versionCode 92), Check now: `Installed: v1.49.6 · source: github.com/kengineerog/phonetrainerapp` / `Up to date: v1.49.6 (latest release: v1.49.6).` / `Last check: 2026-12-27 08:02:24`; reset to Quick/fresh; crash buffer 0 lines. The v1.49.6 app on the device therefore exercised the core version compare (false cases only) and the core error text; `cachedSha256` and the newer-release (true) branch were not exercised on the device.

### 7. Results
v1.49.6 released: commit `23a684c`, tag `v1.49.6`, release id `499720169`. Two roadmap candidates
(`NetError`, the `Update` hash) are closed together with the version compare. After the v1.49.6
audit the record was corrected (the device update flow ran in the v1.49.5 app, not in the core);
the trim difference and the untested cache-miss branch go into v1.49.7.

### 8. What remains unresolved
- The device run of the update flow (available → downloaded with SHA-256 verified → cached check)
  was made by the v1.49.5 app, installed fresh after an uninstall (the platform refuses a
  release-APK downgrade); the v1.49.6 app on the device only answered `Up to date` (older and
  equal releases through the core compare). The core's newer-release (true) branch is covered by
  `UpdateVersionTest` through JNI on the host; `Updates.cachedSha256` has no host test yet.
- The cache-miss branch (cached APK present with the right size but unreadable) has no test; it
  was not provoked on the device. A pure decision helper with host tests is planned for v1.49.7.
- The core trim predicate (`is_whitespace` minus NBSP) differs from Kotlin `trim()`
  (`isWhitespace || isSpaceChar`) for NBSP, U+001C–U+001F and U+0085 (found by the v1.49.6
  audit); fix planned for v1.49.7.
- Tapping `Install update` through the Android system installer was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.5: stop when no stream can be read, name skipped streams in the short-stream refusal, pure selection helpers

### 1. What problem or opportunity was identified
The audit of v1.49.4 named three gaps. (1) The "else the default dataset" leg was asserted but
never exercised, and it was wrong: with streams that all cannot be read and no raw file, the run
downloaded the default dataset under a false "No data yet" label. (2) A short readable stream
plus unreadable fitting streams ended in a short-stream refusal that named only the short stream.
(3) The new selection rules (recorded-name-unreadable for a continued run, skipped-name
collection) lived inline in `AutoPrototype.findTokenStream` with a mutating out-parameter and no
host test; the docs also duplicated the lead-in text of the v1.49.4 emulator lines.

### 2. What was investigated
`AutoPrototype.run` data step (no raw file branch), `findTokenStream`, `newestTokenStream`,
`buildChecks`, `PrototypeFormat.pickReadableStream` / `isCheckpointStream`, the
`shortStreamError` call, and the v1.49.4 docs and release body.

### 3. What changes were implemented
- `PrototypeFormat`: `savedStreamIndex(names, shas, savedSha, savedName)` (a candidate with the
  recorded SHA-256 wins; otherwise a candidate with the recorded name whose SHA-256 is empty is
  the checkpoint's unreadable own stream; a recorded name alone matches by name),
  `skippedUnreadable(tokens, readable, need, chosen)` and `skippedUnreadableNote(names)`.
- `Auto.kt`: `findTokenStream` uses the helpers and probes candidates one by one (open/close, no
  read) until the first readable stream that fills the budget; after the fresh fallback, if
  streams exist but none is readable and no raw file exists, the run throws
  `PrototypeFormat.unreadableStreamError(newest stream name)` instead of downloading the default
  dataset; the short-stream refusal appends `Skipped unreadable streams: <names>.` when unreadable
  streams were skipped; `buildChecks` uses `skippedUnreadableNote`.
- Tests `savedStreamIndexTakesTheRecordedStream` and
  `skippedUnreadableListsNewerUnreadableFittingStreams`; versionCode 91 / "1.49.5".
- Docs: v1.49.5 entries; v1.49.4 correction note in CHANGELOG and README; duplicated v1.49.4
  emulator lead-ins fixed in README, CHANGELOG, DEVELOPMENT_LOG, TESTING and PROJECT_STATUS.

### 4. Files and components affected
`app/src/main/java/com/iqmax/ima/Auto.kt`, `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`,
`app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts` (91 / 1.49.5),
`dist/IMA-Trainer-1.49.5.apk`, README and `docs/`.

### 5. Why this implementation was appropriate
The three rules are now pure functions with host tests, so the bounds of the skipped list and the
continued-run match order are verified without a device; `findTokenStream` only probes candidates
until the first readable stream that fits (streams after it are not opened). Stopping with the
unreadable-stream error when every stream is unreadable keeps the message accurate (the default
dataset is not the answer when data exists) and uses the existing helper.

### 6. Checks performed
Build 537: the first run compiled the code with 0 Kotlin warnings and failed
`savedStreamIndexTakesTheRecordedStream` on a wrong test expectation (the candidate list had a
SHA-256 match, so the expected unreadable-name index was wrong); the test data was corrected, the
source was not changed. Rerun: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease`
→ BUILD SUCCESSFUL in 59 s, 185 tests in 24 classes, 0 failed, `grep -c '^w: '` = 0, no `warning`
lines. Debug build (`assembleDebug`): BUILD SUCCESSFUL in 34 s, 0 warnings. Rust unchanged. APK
12,542,417 B `e0cdd57b…9ea51898`, versionCode 91 / 1.49.5, cert unchanged, `libima_core.so`
688,008 / 770,216 B. Emulator, debug build (same source, `run-as`), `ima_test2`, versionCode 91 /
1.49.5 `install -r`: versionCode 91 / 1.49.5 `install -r` over the debug v1.49.4 build's data; all three `files/tokenized` streams chmod 000 and `files/imported/tiny.txt` moved out, fresh Custom 1 → ERROR `The token stream auto_1227_062141.tokens cannot be read (no read permission, or the file or document is missing). …` (newest stream), no new checkpoint; readable 2-token `zz_short.tokens` plus the three unreadable 163-token streams and no raw file, fresh Custom 2 → ERROR `The token stream zz_short.tokens has only 2 tokens left from token 0; the 2-chunk budget needs at least 18 tokens. Pick another token stream or checkpoint, or use a larger dataset. Skipped unreadable streams: auto_1227_062141.tokens, zz_check_1494.tokens, auto_1227_050340.tokens.`; streams restored to 644, `zz_short.tokens` removed, raw file back → fresh Custom 1 READY 23 s, `proto_1227_065957`, card `token stream auto_1227_062141.tokens · 163 tokens` (no skipped note); reset Quick/fresh; crash buffer 0 lines. Release APK on the main AVD `ima_test` (versionCode 91 / 1.49.5,
installed over v1.49.4 data): versionCode 91 / 1.49.5; Custom 1 chunk, Continue from `proto_1227_063715` (304 tokens) → READY 25 s → `proto_1227_071208` (320 tokens, starts at token 304, 2.08 tok/s, 9,982 ms/chunk, EMA 15.324); card `✓ data: token stream input.txt_74793.tokens · 480,812 tokens` (no skipped note); reset to Quick/fresh; crash buffer 0 lines (one System UI ANR "Close app" on cold boot).

### 7. Results
v1.49.5 released: commit `181f927`, tag `v1.49.5`, release id `499684726`. The three audit gaps are
closed; the next pass returns to priority 3 (declared tensors) or priority 2 (lower loss at small
budgets).

### 8. What remains unresolved
- The error text still ends "or pick another stream"; the automatic flow has no stream picker,
  but a fresh run falls back by itself and a continued run keeps the checkpoint's stream.
- A SAF document that turns unreadable while the tree permission still checks as valid follows
  the same probe path (the open fails), but only the internal-file case was exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.4: a fresh run skips an unreadable token stream and falls back

### 1. What problem or opportunity was identified
The v1.49.2/v1.49.3 close-out named one behavioural gap: `findTokenStream` did not skip an
unreadable stream, so a fresh run whose newest fitting stream could not be read stopped with the
unreadable-stream error even when an older readable stream, a raw file, or the default dataset
could have been used. The v1.49.2 error message also said "or pick another stream" although the
automatic flow has no picker: the selection itself has to skip a stream it cannot read.

### 2. What was investigated
`AutoPrototype.run` data step, `findTokenStream`, `newestTokenStream`, `tokenStreams` (newest
first: internal `.tokens` files and microSD SAF documents, tokens = bytes / 4),
`PrototypeFormat.pickStream` and `isCheckpointStream`, and the continued-run path (the saved
stream must stay the checkpoint's own stream, because the processed-token position is valid in
that stream only). A readability probe does not need to read the stream: opening it fails with
EACCES/missing exactly when the later hash would return null.

### 3. What changes were implemented
- `PrototypeFormat.pickReadableStream(tokens, readable, need)`: index of the first readable
  stream with at least `need` tokens (parallel lists, newest first), else −1; a readable stream
  that is too short is skipped as before.
- `Auto.kt`: `canRead(ctx, s)` (cheap open/close probe: `FileInputStream` for an internal file,
  `openFileDescriptor(uri, "r")` for a SAF document); `findTokenStream` probes the candidates and
  picks with `pickReadableStream`, collects the skipped names of unreadable streams that would
  have fit into an optional `skipped` list; `newestTokenStream` skips unreadable streams; the run
  stores the names in the result (`unreadableStreams`, a JSONArray) and `buildChecks` appends
  `· skipped unreadable: <names>` to the data line; a continued run takes the stream with the
  recorded name even when its hash is null, so the unreadable error still names it.
- Test `PrototypeTextTest.pickReadableStreamSkipsUnreadableStreams`; versionCode 90 / "1.49.4".
- Docs: README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, FEATURES, ARCHITECTURE, TESTING and
  RUST_MIGRATION; the v1.49.3 limitation about `findTokenStream` is resolved by this entry.

### 4. Files and components affected
`app/src/main/java/com/iqmax/ima/Auto.kt`, `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`,
`app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts` (90 / 1.49.4),
`dist/IMA-Trainer-1.49.4.apk`, README and `docs/`.

### 5. Why this implementation was appropriate
The selection rule is a pure helper that extends `pickStream` and has a host test; the probe is
O(1) per stream (no full read, the hash of the chosen stream still reads it once); only a fresh
choice falls back, while a continued run keeps the checkpoint's stream so its token position stays
valid and its errors still name the recorded stream. Recording the skipped names keeps the
fallback visible instead of silently ignoring a broken stream.

### 6. Checks performed
Build 536: the first run compiled the source with 0 Kotlin warnings and failed the new test on a
wrong test expectation (a list whose first entry fit the budget was expected to give −1; the test
data was corrected, the source was not changed). Rerun:
`./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 57 s, 183
tests in 24 classes, 0 failed, `grep -c '^w: '` = 0, no `warning` lines. Debug build
(`assembleDebug`): BUILD SUCCESSFUL in 34 s, 0 warnings. Rust unchanged. APK 12,541,153 B
`a0fc51d3…ab822d64`, versionCode 90 / 1.49.4, cert unchanged, `libima_core.so` 688,008 / 770,216
B. Emulator, debug build (same source, `run-as`), `ima_test2`, versionCode 90 / 1.49.4 `install -r` over the earlier debug build's data: `files/tokenized` held `auto_1227_050340.tokens` (652 B, 163 tokens) and a newer copy `zz_check_1494.tokens` made unreadable (`chmod 000`). Fresh Custom 1 chunk: READY in 20 s using the older readable `auto_1227_050340.tokens` (163 tokens, internal; 3.18 tok/s, 6,175 ms/chunk, EMA 10.312, next-token 6.701; vocabulary 357 reused; checkpoint `proto_1227_062037`), card data line `token stream auto_1227_050340.tokens · 163 tokens · skipped unreadable: zz_check_1494.tokens`. Both streams `chmod 000`: fresh run tokenized the raw `tiny.txt` into `auto_1227_062141.tokens` (163 tokens) → READY in 24 s (3.49 tok/s, 6,192 ms/chunk, EMA 10.312, next-token 6.701; checkpoint `proto_1227_062142`), data line `token stream auto_1227_062141.tokens · 163 tokens · skipped unreadable: zz_check_1494.tokens, auto_1227_050340.tokens`. Continued run with the recorded stream `auto_1227_062141.tokens` `chmod 000` while two readable streams fit: Continue → ERROR `Last automatic run failed: The token stream auto_1227_062141.tokens cannot be read (no read permission, or the file or document is missing). The run cannot train on it: restore read access, tokenize the file again, or pick another stream.` (it did not switch to another stream). `chmod 644` → Continue READY in 26 s → `proto_1227_062728` (`continued from proto_1227_062142 (16 tokens trained before this run)`, `starts at token 16`, 3.44 tok/s, 5,563 ms/chunk, EMA 10.475, next-token 6.177), data line without a skipped note. 0 crash lines. Release APK on the
main AVD `ima_test` (versionCode 90 / 1.49.4, installed over v1.49.3 data): Custom 1 chunk, Continue from `proto_1227_060325` (288 tokens trained) → READY in 27 s → `proto_1227_063715` (304 tokens, `starts at token 288`, 2.75 tok/s, 7,321 ms/chunk, EMA 15.104, next-token 9.235; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok), data line without a skipped note; spinners reset to Quick / fresh weights; crash buffer 0 lines (cold boot on the slow AVD showed a System UI ANR dialog, dismissed with "Close app").

### 7. Results
v1.49.4 released: commit `910dc90`, tag `v1.49.4`, release id `499650046`. The fresh-run fallback
closes the v1.49.2/v1.49.3 gap; the next pass returns to priority 3 (declared tensors) or
priority 2 (lower loss at small budgets).

### 8. What remains unresolved
- The error text still ends "or pick another stream"; the automatic flow has no stream picker,
  but a fresh run now falls back by itself and a continued run keeps the checkpoint's stream.
- A SAF document that turns unreadable while the tree permission still checks as valid is
  handled by the same probe path (open fails), but only the internal-file case was exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.3: remove the dead null branches after the unreadable-stream check, correct the v1.49.2 warning record

### 1. What problem or opportunity was identified
The audit of v1.49.2 found that build 534 had one Kotlin compiler warning (`Auto.kt:192:13
Condition is always 'true'`) that the warning check missed, so the "0 warnings" statements in the
v1.49.2 records and release notes were wrong; the same change left four dead null-handling sites
behind the new throw. It also found the README install block still naming v1.49.0 and a repeated
phrase in the v1.49.2 TESTING line.

### 2. What was investigated
The v1.49.2 diff, lines 186–192 and 215 of `Auto.kt`, `AutoPrototype.train`'s `stream` parameter,
the Engine API (`stream: StreamIdentity? = null`, kept for the Training tab, which records no
identity), and the build logs: `grep -n '^w: ' /tmp/imatest/g1492.log` → line 76
`Auto.kt:192:13 Condition is always 'true'`; `/tmp/imatest/gd1492b.log` → line 37, same.

### 3. What changes were implemented
- `Auto.kt`: the hash result is thrown on inline (`?: throw RuntimeException(PrototypeFormat.unreadableStreamError(tk.name))`);
  `streamBytes = streamId.bytes`; `res.put("streamSha256", streamId.sha256)` without the always-true
  `if`; `streamId.sha256` in the mismatch call; `train(..., stream: StreamIdentity, ...)`.
- `app/build.gradle.kts`: 89 / "1.49.3".
- README install block 1.49.0 / 86 → 1.49.3 / 89; the v1.49.2 "0 warnings" statements corrected in
  CHANGELOG, DEV_LOG, TESTING, PROJECT_STATUS and the README table; TESTING duplicate removed;
  the v1.49.2 release notes patched with a correction line.

### 4. Files and components affected
`app/src/main/java/com/iqmax/ima/Auto.kt`, `app/build.gradle.kts`, `dist/IMA-Trainer-1.49.3.apk`,
README, `docs/` (CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS, TESTING, ARCHITECTURE, RUST_MIGRATION).

### 5. Why this implementation was appropriate
The throw made the identity non-null; removing the branches that still tested it for null is the
smallest change that removes the warning and the inconsistency. `AutoPrototype.train` is private
and only called with that identity, so its parameter can be non-null; the Engine API stays
nullable because TrainingService records no identity.

### 6. Checks performed
Build 535: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL
in 2m 24s, 182 tests in 24 classes, 0 failed, `grep -c '^w: '` = 0 and no `warning` lines. APK
12,539,357 B `a5ad0623…084c1348`, versionCode 89 / 1.49.3, cert unchanged
(`ee3194a2…0853`), `libima_core.so` 688,008 / 770,216 B. Release APK over v1.49.2 data on the main
AVD `ima_test`: installed over v1.49.2 data (versionCode 89 / 1.49.3); Custom 1 chunk, Continue from `proto_1227_054155` (272 tokens trained) → READY in 23 s → `proto_1227_060325` (288 tokens, `starts at token 272`, 3.12 tok/s, 6,494 ms/chunk, EMA 14.311, next-token 8.460; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); spinners reset to Quick / fresh weights; crash buffer: 0 lines (cold boot on the slow AVD showed System UI and Pixel Launcher ANR dialogs, dismissed with "Close app").

### 7. Results
v1.49.3 released: commit `6e27b93`, tag `v1.49.3`, release id `499617668`. The warning record is
corrected; the next pass returns to priority 3 (declared tensors) or priority 2 (lower loss at
small budgets).

### 8. What remains unresolved
- `findTokenStream` does not skip an unreadable stream: a fresh run whose chosen stream cannot be
  read stops with the new message instead of falling back to an older stream or raw file (hashing
  every candidate on every run would be costly).
- The error text still ends "or pick another stream", but the automatic flow has no stream
  picker (it selects by size and recency).
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.2: unreadable stream error, and the last stream-sidecar edge cases on a debuggable test build

### 1. What problem or opportunity was identified
Priority 4 in PROJECT_STATUS asked to cover the last two checkpoint/stream edge cases on a
device, because app storage is private on the release build: a corrupted or oversized
`stream.json` (ignored → checkpoint treated as unbound) and an unreadable selected stream
(identity null → accepted), checked through the Checkpoints card and Continue.

### 2. What was investigated
`StreamIdentity.read` (cap 4,096 bytes, invalid text → null), `CheckpointStore.list` (sidecar →
`Info.stream`), the Checkpoints card (`stream: not recorded` when null), `PrototypeFormat.continueHint`
(stream-recorded flag), `AutoPrototype.run` (stream identity, `streamMismatchError`, offset and
short-stream checks, `train`), and `PrototypeTextTest` / `StreamIdentityTest` (host coverage of
the sidecar rules). A debuggable debug build (`assembleDebug`, `application-debuggable`, same
source) was installed on the emulator AVD `ima_test2`; `tiny.txt` (401 bytes) was copied into
`files/imported` with `run-as`.

### 3. What changes were implemented
- v1.49.2 code: `PrototypeFormat.unreadableStreamError(streamName)` and a check in
  `AutoPrototype.run` right after the stream identity is computed: a null identity (stream
  cannot be read) throws the new message before the start-weights step. Test
  `unreadableStreamErrorNamesTheStream`. VersionCode 88.
- The edge-case run itself (no code change for the two sidecar cases): they behaved as designed.

### 4. Files and components affected
`app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`, `Auto.kt`,
`app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts` (88 / 1.49.2),
`dist/IMA-Trainer-1.49.2.apk`, README and the docs.

### 5. Why this implementation was appropriate
The message is a pure helper with a host test; the check sits at the one place where the stream
identity is computed, so it covers fresh and continued runs and runs before any checkpoint load.
The two sidecar cases already worked by design; the debug build and `run-as` made the device
behaviour observable without adding a test dependency.

### 6. Checks performed
Build 534: host JVM 182 tests in 24 classes, 0 failed (`PrototypeTextTest` 61); BUILD SUCCESSFUL
in 2m 11s. Debug build: `assembleDebug` BUILD SUCCESSFUL in 46 s, then rebuilt in 2m after the
change. Both logs had one Kotlin compiler warning `Auto.kt:192:13 Condition is always 'true'`,
missed by the warning check at the time (see the v1.49.3 entry). Emulator `ima_test2` (API 37), debug build: fresh Custom 1-chunk
run from `tiny.txt` → READY in 20 s (vocab 357, stream `auto_1227_050340.tokens` 163 tokens,
checkpoint `proto_1227_050341`); corrupted `stream.json` → card `stream: not recorded`, hint
without the clause, Continue READY in 25 s → `proto_1227_050704`; oversized `stream.json` (4,348
bytes) → `stream: not recorded`, Continue READY in 19 s → `proto_1227_050953`; `chmod 000` stream →
old flow ERROR `open failed: EACCES (Permission denied)` and an empty `proto_1227_051154`; after
`chmod 644` READY in 26 s → `proto_1227_051258`; rebuilt build v1.49.2 with `chmod 000` → ERROR
with the new message naming the stream, no new directory; `chmod 644` → READY in 19 s →
`proto_1227_052003`. 0 crash lines. Release APK over v1.49.1 data on `ima_test`: installed over v1.49.1 data (versionCode 88 / 1.49.2); Custom 1 chunk, Continue from `proto_1227_040716` (256 tokens trained) → READY in 26 s → `proto_1227_054155` (272 tokens, `starts at token 256`, 2.86 tok/s, 7,512 ms/chunk, EMA 14.936, next-token 8.721; stream `input.txt_74793.tokens` 480,812 tokens microSD, vocabulary 11,262 reused, weights 32,000,000 B + manifest ok); spinners reset to Quick / fresh weights; crash buffer: 1 `uiautomator` FATAL (`UiAutomationService already registered`, overlapping dumps while a System UI ANR dialog was up on the slow AVD), no app crash lines.

### 7. Results
v1.49.2 released: commit `b3505f5`, tag `v1.49.2`, release id `499597351`, APK 12,539,301 B
`f85bf5b7…a698`, versionCode 88. Priority 4 is done; the next pass is priority 3 (declared
tensors) or priority 2 (lower loss at small budgets).

### 8. What remains unresolved
- The unreadable-stream error was checked on the debuggable debug build, not on the release APK
  (changing a file's permissions in private app storage needs `run-as`).
- A SAF/microSD stream that becomes unreadable (same null-identity path) was not exercised.
- arm64 and a physical phone were not tested; priority 1 (physical phone), 2 and 3 remain open.

---

## 2026-12-27 — v1.49.1: audit follow-up to v1.49.0 (unknown key fallback, clamp signs, label per tick, one writer)

### 1. What problem or opportunity was identified
The v1.49.0 audit named four gaps in the new budget code: an unknown `proto_budget_key`
(from a newer version after a downgrade) fell to Quick instead of the old index key; the
overflow branch of `customChunksFromTyped` rejected a leading `+` and non-ASCII digits that
`toLongOrNull` accepts; the chunk count was in the `hintKey` that gates the checkpoint
directory scan, so typing in the Custom field made the next tick scan every checkpoint on
the UI thread; and the watcher and `normalizeCustomEdit` repeated the save/info block.

### 2. What was investigated
`PrototypePrefs.budget` (key read, old-index fallback), `PrototypeFormat.budgetPrefIndex` /
`customChunksFromTyped`, `DashboardScreen.refreshAuto` (hintKey block, more-button text) and
the watcher / `normalizeCustomEdit`. The v1.49.0 emulator flow was rerun to try the
editor-action path too (`keyevent 66` on the Custom field with the emulator hardware keyboard).

### 3. What changes were implemented
- `budgetPrefIndex` returns −1 for a null or unknown key; `PrototypePrefs.budget` falls back
  to `proto_budget` when the result is negative. Test renamed `…GiveMinusOne` (asserts −1).
- `customChunksFromTyped` accepts `+` and Unicode digits in the overflow branch.
- `hintKey` no longer includes `currentBudgetChunks()`; the `Train more` label is built per
  tick and set only when the text differs.
- `applyCustomChunks(c)` (clamp, save, info line) is the one writer used by the watcher and
  `normalizeCustomEdit`.
- New asserts in PrototypeTextTest (`+99999999999999999999` → 4,096, `+16` → 16, `١٢٣` → 123).

### 4. Files and components affected
`app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`, `PrototypePrefs.kt`, `DashboardScreen.kt`,
`app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts` (87 / 1.49.1),
`dist/IMA-Trainer-1.49.1.apk`, README and the docs.

### 5. Why this implementation was appropriate
Each fix is small and local; the helpers stay pure and tested, the screen keeps one writer for
the valid count, and the label no longer couples the scan key to the budget.

### 6. Checks performed
Build 533: host JVM 181 tests in 24 classes, 0 failed (`PrototypeTextTest` 60); BUILD SUCCESSFUL
in 2m 42s, 0 warnings. Emulator API 37: v1.49.1 over v1.49.0 data: Quick after upgrade,
Custom field `16`, typed `99999` → 4,096 / `4,096 chunks`, Enter key → field `4096` (editor
action verified), typed `0` + focus loss → `1` / `1 chunk`, typed `16` + focus loss → `16`,
tab switch and restart kept Custom 16, Quick again → 32 chunks, 0 app crash lines. The
emulator's System UI stopped responding once during the run (host load); after a reboot the
saved state was intact (Custom, field `4096`) and the remaining steps ran. Updater: attempt 0
still v1.49.0 (publish lag), attempt 1 `latest release: v1.49.1`.

### 7. Results
v1.49.1 released: commit `d3c0462`, tag `v1.49.1`, release id `499544226`, APK 12,539,069 B
`d8b2e47c…`, versionCode 87. Rust/JNI/engine unchanged.

### 8. What remains unresolved
- The project priorities in PROJECT_STATUS (a measured learning lever at the masked loss;
  declared tensors; the `stream.json` / unreadable-stream instrumentation tests) are not moved
  by this follow-up.
- A Custom run with `Train more` was not repeated; arm64 and a physical phone were not tested.

---

## 2026-12-27 — v1.49.0: Dashboard budget polish (stable key, field clamp on focus loss, Train more label)

### 1. What problem or opportunity was identified

The v1.47.0 and v1.48.0 logs listed three small defects on the Dashboard Automatic card:
(a) the budget spinner choice was saved as the spinner index (`proto_budget` 0..3, Custom = 3), so
a preset added before Custom would silently turn a saved Custom choice into the new preset;
(b) the Custom number field kept out-of-range typed text (for example `99999`) until Start or a
tab rebuild; (c) the `Train more (continue, same budget)` label did not say which budget it used.
A short fourth item came up during this pass: the text watcher used `toIntOrNull`, so a digit
string longer than `Int.MAX_VALUE` did not update the info line while typing.

### 2. Investigation

`PrototypePrefs.setBudget` wrote the int index; the only reader is `PrototypePrefs.budget`, called
by `DashboardScreen` at build and in `refreshAuto`. `autoCustomEdit`'s `TextWatcher` clamped
values with `clampCustomChunks`, updated `customChunksValid` and `proto_custom_chunks`, but wrote
the text back only in `budgetChunks()` (on Start). The button was created with a fixed string;
`refreshAuto` already runs when the spinner or the checkpoint list changes and sets its
visibility.

### 3. Changes

- `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`: `AUTO_BUDGET_PREF_KEYS`, `budgetPrefKey`,
  `budgetPrefIndex`, `customChunksFromTyped`, `trainMoreLabel`.
- `app/src/main/java/com/iqmax/ima/PrototypePrefs.kt`: `setBudget` writes `proto_budget_key` next
  to `proto_budget`; `budget()` reads the key first and falls back to the old index; both reads
  go through `SharedPreferences.all` with a safe cast, so a wrong stored type cannot crash.
- `app/src/main/java/com/iqmax/ima/DashboardScreen.kt`: the text watcher clamps any digit string
  (Long-safe); `normalizeCustomEdit()` runs on focus loss and on the editor action;
  `budgetChunks()` calls it when Custom is selected; `currentBudgetChunks()` reads the budget
  without touching the field; the `Train more` button gets `PrototypeFormat.trainMoreLabel(...)`
  at build and on refresh; the refresh key includes the current budget chunks.
- `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`: three new tests (60 tests).
- `app/build.gradle.kts`: versionName 1.49.0, versionCode 86.
- `README.md` and the `docs/` files: v1.49.0 entries.

### 4. Why this implementation

A second settings key keeps rollback safe: an older build (v1.47.0–v1.48.0) still reads the int
index it wrote, so a downgrade does not hit a type error, while new builds follow the stable key.
The clamp helper returns the last valid count for text that is not a number at all and the limit
for a digit string that overflows, so every possible field content has a defined result. The
button label comes from a pure helper, and the refresh key now includes the chunk count so the
label follows preset and Custom changes without touching the field while the user types.

### 5. Checks

- Host JVM: 181 tests in 24 classes, 0 failed; `PrototypeTextTest` 60 tests.
- Build 532: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 8m 13s, 0 warnings, 181 tests. The first run of this build failed one new
  assert (`9223372036854775808` gave the last valid count instead of 4,096: a value above
  `Long.MAX_VALUE` made `toLongOrNull` return null). The helper was corrected to clamp a digit
  string that overflows and the test now also checks `Long.MAX_VALUE`, one above it, a longer
  digit string and a negative overflow. The passing run stalled for about six minutes inside
  `CoreHashTest` on a 32 MB temp-file write: the host had only about 150 MB of free memory with
  the emulator open; the write completed when the emulator was stopped, and no test was changed.
- Rust: unchanged; `cargo test --release --offline --locked` in `appcore/` → 50 passed on Windows (51 on Unix hosts); no new parity probe or benchmark (no core change).
- APK: 12,539,125 B, SHA-256 `9a5cf6f193fddeb9bee0fa5bf3030f8c3599a078ad8448b06ba7211f19e7ae95`, versionName 1.49.0, versionCode 86, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.49.0 over v1.48.0 data; crash buffer cleared): install Success, versionCode 86 / 1.49.0; `proto_budget` held Custom (index 3) from v1.48.0 and the saved Custom count was 9. After the upgrade the Dashboard showed `Custom budget (set chunks below)`, field `9`, `Custom: 9 chunks × 16 tokens (144 tokens)`, `Train more (continue, 9 chunks)` (old int index read; button label follows the budget). Quick → `Train more (continue, 32 chunks)` (Custom row hidden); Custom again → the key is written. Typing `99999`: field text `99999`, info `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, button `Train more (continue, 4,096 chunks)`; after focus moved to the manual-check prompt field the field text became `4096`. Clearing the field left it empty with info and button at 4,096; after focus loss the field became `4096`. Typing `0`: info `Custom: 1 chunks × 16 tokens (16 tokens)`, button `Train more (continue, 1 chunk)`; after focus loss the field became `1`. Typing `16`: info `Custom: 16 chunks × 16 tokens (256 tokens)`, button `Train more (continue, 16 chunks)`; after focus loss the field stayed `16`. Tab switch (Dashboard → Training → Dashboard) and app restart both kept Custom, field `16`, button `Train more (continue, 16 chunks)`. A fresh Custom 16 run on the new build: RUNNING at 3 s → READY at 82 s: `budget: 16 chunks`, `start: fresh weights (same deterministic start every run)`, `data: input.txt_74793.tokens`, `vocabulary: 11,262 tokens (reused existing)`, `token stream: input.txt_74793.tokens (480,812 tokens, microSD)`, `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.83 tok/s · 4248 ms/chunk · loss masked to 11,262 of 256,000 ids`, EMA 14.693, next 9.364, top-1 1.6%, unseen NLL 8.602 (12.41 bits/token; same values as the v1.47.2 run on the same stream content), checkpoint `proto_1227_040716`, 7/7 checks ✓, history `#1  12-27 04:08 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 3.83 tok/s · proto_1227_040716 · loss masked to 11,262 ids`; the card showed `Train more (continue, 16 chunks)`. Spinner reset to Quick: `Train more (continue, 32 chunks)`, Custom row hidden; 0 crash lines.
- Updater: before publish the stored auto check (04:06:20, made when the app opened on v1.49.0) read `Up to date: v1.49.0 (latest release: v1.48.0).`; after publish `Check now` attempt 0 (04:12:07) read `Up to date: v1.49.0 (latest release: v1.49.0). / Last check: 2026-12-27 04:12:07`; 0 crash lines.
- Release: v1.49.0, id `499512570`, tag `v1.49.0`, asset `IMA-Trainer-1.49.0.apk` 12,539,125 B
  digest `sha256:9a5cf6f193fddeb9bee0fa5bf3030f8c3599a078ad8448b06ba7211f19e7ae95`; body with the updater line. Code commit `85d8498`.

### 6. What remains open

- The stored `proto_budget_key` itself is not read back from the device prefs file (app storage is
  private on the release build): the emulator checks show the old int index is read on upgrade
  and that Custom 16 survives a restart and a tab switch; the key mapping is covered by host tests.
- A tab switch still rebuilds the Dashboard from `proto_custom_chunks` and the budget keys (as
  before), so a typed value that was never clamped by the watcher (non-numeric) is lost on a tab
  switch rather than kept in the field; the field is normalized on focus loss and on confirm.
- The `Custom: 1 chunks × 16 tokens (16 tokens)` info line keeps the preset wording for 1 chunk.
- Not exercised on the emulator: the editor-action path of `normalizeCustomEdit` (no IME action
  on the digits-only field), a custom `Train more` run, a custom count equal to a preset, the
  system share sheet target choice, an arm64 device, a physical phone.

## 2026-12-27 — v1.48.0: checkpoint-aware stream choice and raw fallback

### 1. What problem or opportunity was identified

The v1.47.1 audit named two gaps in the automatic data step (left open by v1.47.2, which only
polished helpers): (a) a continued run picked the newest budget-fitting stream before the
Continue path loaded the checkpoint and compared the checkpoint's recorded stream, so with two
fitting streams of different content a continued run was refused with the stream mismatch
message although the checkpoint's own stream was present; (b) when no existing stream could fill
the budget, the run still reused the newest stream and refused with the short-stream message
even when an untokenized raw file was available. The v1.47.2 development log listed both as the
next pass.

### 2. Investigation

`AutoPrototype.run` chose the token stream in step 1 (`findTokenStream(ctx, need)`), before
step 4 resolved the checkpoint (`validCheckpoints`, then `streamMismatchError` against
`Info.stream` from `stream.json`). `CheckpointStore.Info` already carries `stream: StreamIdentity?`
(name, bytes, sha256) and `StreamIdentity.hash(file/uri, name)` gives a candidate's SHA-256.
`PrototypeFormat.pickStream(tokens, need)` returned 0 when no stream fit, so
`findTokenStream` could not tell "newest stream chosen as a fallback" from "a stream fits".
The data step already had a `findRaw(ctx)` fallback for a missing vocabulary.

### 3. Changes

- `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`: `pickStream` returns −1 when no stream
  fits or the list is empty; new `isCheckpointStream(candSha, candName, savedSha, savedName)`
  (same SHA-256 when `savedSha` is not empty, else same name when `savedName` is not empty, else
  false).
- `app/src/main/java/com/iqmax/ima/Auto.kt`: new `StreamFile(src, modified, tokens, isSaf)` and
  `tokenStreams(ctx)`; `findTokenStream(ctx, needTokens, saved: StreamIdentity? = null)` tries
  the recorded stream first (hashes candidates newest first via `streamSha`), else the newest
  fitting stream, else null; new `newestTokenStream(ctx)`; new
  `continueCheckpoint(ctx, fromCheckpoint)` resolves the checkpoint at the data step (named
  valid or latest valid, else throws); the data step uses `contInfo?.stream`, and on null falls
  back to `findRaw(ctx)` and tokenize, or to `newestTokenStream` when no raw file exists, or to
  the default download; step 4 uses the resolved `contInfo`.
- `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`: `pickStream` none-fits assertions now
  expect −1; new test `continuedRunPrefersTheCheckpointStream` (57 tests).
- `app/build.gradle.kts`: versionName 1.48.0, versionCode 85.
- `README.md` and the `docs/` files: v1.48.0 entries.

### 4. Why this implementation

Resolving the checkpoint at the data step is the smallest change that lets the stream choice see
the recorded stream identity without duplicating the checkpoint scan: `continueCheckpoint` is the
same `validCheckpoints` lookup step 4 used. Matching by SHA-256 first keeps a continued run
valid when the same token content lives under a newer file name (the token position is a
property of the content); the name match covers sidecars without a SHA. Returning −1 from
`pickStream` separates "a fitting stream exists" from "none fits" so the caller can fall back to
a raw file, and `newestTokenStream` keeps the old refusal message for the no-raw case.

### 5. Checks

- Host JVM: 178 tests in 24 classes, 0 failed; `PrototypeTextTest` 57 tests.
- Build 531: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 9m 41s, 0 warnings, 178 tests.
- Rust: unchanged; `cargo test --release --offline --locked` in `appcore/` → 50 passed on Windows (51 on Unix hosts); no new parity probe or benchmark (no core change).
- APK: 12,536,585 B, SHA-256 `095c916f8aef2dc397585d709ab32f5abe33acff010766aaedb08e889c80f906`, versionName 1.48.0, versionCode 85, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.48.0 over v1.47.2 data; crash buffer cleared): install Success, versionCode 85 / 1.48.0; Training `Tokenize raw file…` → `[internal] input.txt (1.1 MB)` made the new newest stream `[microSD] input.txt_74793.tokens` (1.8 MB, ~480,812 tokens) in 3 s; Dashboard budget spinner at Quick → `Custom budget (set chunks below)` (field `16`, `Custom: 16 chunks × 16 tokens (256 tokens)`); start spinner → `Start: continue from a checkpoint`; checkpoint spinner `Latest valid: proto_1227_023218`, hint `Continue (latest valid checkpoint): load proto_1227_023218 (256 tokens trained) first, then tra…`; `Start` → RUNNING at 3 s → READY at 84 s: `start: continued from proto_1227_023218 (256 tokens trained before this run)`, `data: input.txt_74793.tokens`, `vocabulary: 11,262 tokens (reused existing)`, `token stream: input.txt_74793.tokens (480,812 tokens, microSD)`, `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.82 tok/s · 4261 ms/chunk · starts at token 256 · loss masked to 11,262 of 256,000 ids`, `loss: EMA 15.062 · next-token 8.964 · MTP 7.085`, top-1 5.1%, `unseen: NLL 8.758 (12.64 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_030145`, 7/7 checks ✓ (`data: token stream input.txt_74793.tokens · 480,812 tokens`, `vocabulary: 11,262 tokens loaded · hash 69afe6f26e40`), `vs previous run (16 chunks): next-token loss −0.399 · loss EMA +0.369 · top-1 accuracy +3.5% · unseen NLL +0.156 · speed +1.20 tok/s`; history `#1  12-27 03:03 · 16 chunks · from proto_1227_023218 (256 tokens before) / 256 tokens · EMA 15.062 · next 8.964 · top-1 5.1% · eval 8.758 / 3.82 tok/s · proto_1227_030145 · loss masked to 11,262 ids` once (#2 is the 03:05 fresh run). The checkpoint recorded `input.txt_32010.tokens` (SHA-256 69afe6f2…); the newer `input.txt_74793.tokens` holds the same Trelis content with the same SHA-256, so `isCheckpointStream` matched it by SHA-256 (newest first) over the older same-name stream, and the recorded position 256 stayed valid. Next, the three large microSD streams (`input.txt_32010.tokens`, `input.txt_74793.tokens`, `test.csv_9331.tokens`) were moved to a backup folder on the same card, leaving `ima_probe.txt_57363.tokens` (86 tokens) and two `probe_short.txt_*.tokens` (81 tokens); a fresh Custom 16 run found no microSD stream that fits and chose the older fitting internal stream `test.csv_95402.tokens (52,347 tokens, internal)` → RUNNING at 2 s → READY at 80 s: `start: fresh weights (same deterministic start every run)`, `data: test.csv_95402.tokens`, `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.70 tok/s · 4385 ms/chunk`, `loss: EMA 15.100 · next-token 9.159 · MTP 6.864`, top-1 3.9%, unseen NLL 8.867, checkpoint `proto_1227_030417`, 7/7 checks ✓, history `#1  12-27 03:05 · 16 chunks · fresh weights / 256 tokens · EMA 15.100 · next 9.159 · top-1 3.9% · eval 8.867 / 3.70 tok/s · proto_1227_030417 · loss masked to 11,262 ids`; streams restored after the run; spinner set back to Quick; 0 crash lines.
- Fresh AVD (`ima_test2`, first install): install Success, versionCode 85 / 1.48.0; notification permission dialog allowed; budget `Custom budget (set chunks below)` (field `1024` → `16`, `Custom: 16 chunks × 16 tokens (256 tokens)`). First run: no vocabulary, the raw folder holds only `tiny.txt` (401 B) → `ERROR` at 8 s: `Last automatic run failed: The token stream auto_1227_032551.tokens has only 163 tokens left from token 0; the 16-chunk budget needs at least 242 tokens. Pick another token stream or checkpoint, or use a larger dataset.` (vocabulary built from the raw file, raw tokenized to `auto_1227_032551.tokens`, then the short-stream check refused). Second run (vocabulary exists; that 163-token stream is the only stream and does not fit 242 tokens): `ERROR` at 4 s naming the NEW stream `auto_1227_032707.tokens` (`has only 163 tokens left from token 0; the 16-chunk budget needs at least 242 tokens`) — no stream fit, so `findTokenStream` returned null (pickStream −1), the run fell back to raw `tiny.txt` and tokenized it again (second `auto_…tokens` stream; storage shows `tokenized 1.3 KB` for the two 163-token streams); 0 crash lines.
- Updater: the stored check from the v1.47.2 session (02:39:51) was `Up to date: v1.47.2 (latest release: v1.47.2).`; after publish, the first check on the rebooted emulator (03:32:46, Settings opened) read `Up to date: v1.48.0 (latest release: v1.48.0). / Last check: 2026-12-27 03:32:46`; `Check now` attempt 0 (03:33:44) read `Up to date: v1.48.0 (latest release: v1.48.0). / Last check: 2026-12-27 03:33:44`; 0 crash lines.
- Release: v1.48.0, id `499477546`, tag `v1.48.0`, asset `IMA-Trainer-1.48.0.apk` 12,536,585 B
  digest `sha256:095c916f8aef2dc397585d709ab32f5abe33acff010766aaedb08e889c80f906`; body with the updater line. Code commit `3bbad20`.

### 6. What remains open

- The "no fitting stream and no raw file exists" sub-branch (reuse the newest stream, then the
  short-stream refusal) is covered only by reading the code path; the emulator run had a raw
  file available.
- The name-only fallback of `isCheckpointStream` (a checkpoint sidecar without a SHA-256) is not
  exercised on the device.
- Custom is stored as spinner index 3 in `proto_budget`; the clamped number field keeps a typed
  out-of-range text until Start or a tab rebuild; the `Train more (continue, same budget)` label
  names the spinner budget.
- Not exercised on the emulator: a custom `Train more` run, a custom count equal to a preset,
  the system share sheet target choice, an arm64 device, a physical phone.

## 2026-12-27 — v1.47.2: stream-choice and helper polish from the v1.47.1 audit

### 1. What problem or opportunity was identified

The v1.47.1 audit found small defects in the new code and docs: (a) the old `shortStreamError`
doc comment was left above the new `minStreamTokens` doc comment (orphaned text, no declaration
after it); (b) `minStreamTokens` computed `(chunks - 1)` in `Int` before converting to `Long`, so
`Int.MIN_VALUE` wrapped (not reachable from the UI, where chunks are clamped 1..4,096, but the
function is public); (c) the "microSD first on a tie" rule of `findTokenStream` existed only
because `sortByDescending` is stable and SAF candidates are appended first; (d) the README
walkthrough still described the pre-v1.47.1 stream rule ("microSD first, then internal").

### 2. Investigation

`PrototypeFormat.minStreamTokens` (v1.47.1) was `(chunks - 1).coerceAtLeast(0).toLong() *
chunkTokens + 2`: `chunks - 1` is an Int subtraction and wraps for `Int.MIN_VALUE`. The fix is to
convert to Long first: `(chunks.toLong() - 1).coerceAtLeast(0) * chunkTokens + 2` (a value of 1 or
less gives 2, as before). `findTokenStream` sorted only by `modified`; the SAF loop runs before
the internal loop, so equal times kept the SAF stream first. An explicit
`compareByDescending<Cand> { it.modified }.thenBy { if (it.isSaf) 0 else 1 }` states the rule in
the code. `Cand` gets an `isSaf` flag for that key. README step (1) was located at the Automatic
prototype walkthrough ("reuse an existing token stream (microSD first, then internal)").

### 3. Changes

- `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`: orphaned doc comment removed; the
  `minStreamTokens` KDoc names the Long math; the function computes in Long.
- `app/src/main/java/com/iqmax/ima/Auto.kt`: `Cand(src, modified, tokens, isSaf)`; explicit sort
  key `compareByDescending { modified }.thenBy { if (isSaf) 0 else 1 }`; KDoc notes the explicit
  key since v1.47.2.
- `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`: two asserts added to
  `automaticStreamChoiceSkipsTooShortNewestStreams` (`Int.MIN_VALUE` → 2, `Int.MAX_VALUE` →
  34,359,738,338).
- `README.md`: new top changelog bullet, walkthrough step (1) rewritten, release table row,
  measured emulator row, APK name and version text.
- `app/build.gradle.kts`: versionName 1.47.2, versionCode 84.
- Other docs: v1.47.2 entries in `CHANGELOG.md`, `PROJECT_STATUS.md`, `FEATURES.md`,
  `ARCHITECTURE.md`, `TESTING.md` and `RUST_MIGRATION.md`.
- No Rust, JNI, engine, model, storage or prefs format change.

### 4. Why this implementation

The changes are small and keep the v1.47.1 structure: the need formula keeps one owner, the
choice stays `pickStream`, and the tie rule becomes a visible sort key instead of an implicit
consequence of loop order. The README walkthrough is the place a reader learns the UI flow, so it
must not describe the old rule.

### 5. Checks

- Host JVM: 177 tests in 24 classes, 0 failed; `PrototypeTextTest` 56 tests (two new asserts).
- Build 530: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 15s, 0 warnings, 177 tests.
- Rust: unchanged; 50 Rust tests on Windows (51 on Unix hosts); no parity probe or benchmark.
- APK: 12,535,385 B, SHA-256 `284dbeace85ad69cee3c3ac099f8e30d9e11d9975b6790489d893677a939e779`, versionName 1.47.2, versionCode 84, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.47.2 over v1.47.1 data; crash buffer cleared): install Success, versionCode 84 / 1.47.2; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made a new newest stream `[microSD] probe_short.txt_56952.tokens (324 B · ~81 tokens)` (2 s); Dashboard spinner at Quick, picked `Custom budget (set chunks below)` (field `16`), info `Custom: 16 chunks × 16 tokens (256 tokens)` (no rate note, ×1.0), `Start` (fresh weights) → RUNNING at 8 s → READY at 127 s: `budget: 16 chunks`, `data: input.txt_32010.tokens`, `token stream: input.txt_32010.tokens (480,812 tokens, microSD)` (the newer 81-token stream was skipped), `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 2.62 tok/s · 6324 ms/chunk · loss masked to 11,262 of 256,000 ids` (no `learning rate ×0.5` note), `loss: EMA 14.693 · next-token 9.364 · MTP 6.749` (same values as the v1.47.1 run: deterministic), top-1 1.6%, `unseen: NLL 8.602 (12.41 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_023218`, 7/7 checks ✓ (`training: 16 / 16 chunks`), `vs previous run (16 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.86 tok/s`; history `#1  12-27 02:34 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 2.62 tok/s · proto_1227_023218 · loss masked to 11,262 ids` (count once; #2 is the 02:10 16-chunk run); report dialog `Automatic prototype report` 6,068-char body, 103 lines (`app: 1.47.2 (versionCode 84) · package com.iqmax.ima`, `budget: 16 chunks`, no rate line, training line without rate note); spinner set back to Quick; 0 crash lines.
- Updater: before publish the stored check (02:37:18) read `Up to date: v1.47.2 (latest release: v1.47.1).`; after publish attempt 0 (02:39:25) still `latest release: v1.47.1` (publish lag), attempt 1 (02:39:51) `Up to date: v1.47.2 (latest release: v1.47.2). / Last check: 2026-12-27 02:39:51`; 0 crash lines.
- Release: v1.47.2, id `499435143`, tag `v1.47.2`, asset `IMA-Trainer-1.47.2.apk` 12,535,385 B
  digest `sha256:284dbeace85ad69cee3c3ac099f8e30d9e11d9975b6790489d893677a939e779`; body with the updater line. Code commit `42e620c`.

### 6. What remains open

- Continued runs still do not prefer the checkpoint's own stream: `findTokenStream` picks the
  newest budget-fitting stream before the Continue path loads the checkpoint and compares the
  recorded stream. With two fitting streams a continued run can be refused with the stream
  mismatch message although the checkpoint's own stream is present. The next pass should resolve
  the checkpoint first and prefer its recorded stream (SHA-256, then name).
- When no existing stream fits, the run still uses the newest stream and refuses with the
  short-stream message even when an untokenized raw file exists; the same next pass should fall
  through to raw/tokenize in that case.
- Custom is stored as spinner index 3 in `proto_budget` (a sentinel would be stable if a fourth
  preset is added); the clamped number field keeps a typed out-of-range text until Start or a
  tab rebuild; the `Train more (continue, same budget)` label names the spinner budget.
- Not exercised on the emulator: a custom `Train more` run, a custom count equal to a preset,
  the system share sheet target choice, an arm64 device, a physical phone.

## 2026-12-27 — v1.47.1: automatic stream choice that fits the budget, and v1.47.0 doc corrections

### 1. What problem or opportunity was identified

The v1.47.0 audit found that the automatic run reuses only the newest token stream. On the emulator
the newest stream was an 86-token probe stream, so a Custom 136-chunk run was refused ("has only
86 tokens left from token 0; the 136-chunk budget needs at least 2,162 tokens") while a
480,812-token stream existed; the refusal text says "Pick another token stream", a choice the
Automatic card does not offer. Custom budgets (1–4,096 chunks) make this trap common, so the
stream choice is fixed in this version. The audit also listed factual doc defects in v1.47.0: the
doubled history count was attributed to v1.28.0 though it started in v1.15.0 (the host test pinned
it since v1.16.0); "custom runs show as N chunks" is wrong for counts equal to 32, 128 or 512
(naming is by chunk count); the v1.47.0 README row repeated "installed over v1.46.1 data"; the
status page had repeated "0 crash lines" and a nested updater time; the features row had a typo in
the `×1.0` note.

### 2. Investigation

`AutoPrototype.findTokenStream(ctx)` (v1.30.0) took the newest internal `.tokens` file
(`maxByOrNull { it.lastModified() }`) and the newest SAF `.tokens` document and preferred the SAF
one when it was at least as new. The run then called `PrototypeFormat.shortStreamError(tk.name,
streamOffset, streamTokens, maxChunks, CHUNK_TOKENS)` which computes the need as
`(budgetChunks - 1) * chunkTokens + 2` and refuses when the stream has fewer tokens from
`streamOffset`. Streams are int32 LE tokens, so a file of N bytes holds N / 4 tokens. The SA vault
in `Storage.safTokenDocs` lists `.tokens` documents on the microSD tree; `DocumentFile.length()`
gives their bytes. `git log -S` shows `PrototypeReport` and the fallback name
(`ifEmpty { "$chunks chunks" }` plus the appended count) arrived in v1.15.0 (6735a37) and the
pinned history test in v1.16.0 (487d98d).

### 3. Changes

- `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`: `minStreamTokens(chunks, chunkTokens)` =
  `(chunks - 1).coerceAtLeast(0) * chunkTokens + 2`; `pickStream(tokens, need)` returns the first
  (newest) index with `tokens >= need`, else 0 (the newest stream, so the refusal names it), or -1
  for an empty list; `shortStreamError` now reads `minStreamTokens`; `autoCustomLabel` computes
  `autoLearnScale(c)` once.
- `app/src/main/java/com/iqmax/ima/Auto.kt`: `findTokenStream(ctx, needTokens)` merges the SAF and
  internal `.tokens` streams (positive length, tokens = bytes / 4; SAF first on a `lastModified`
  tie), sorts newest first, and returns the stream at `pickStream(tokens, need)`; the caller passes
  `PrototypeFormat.minStreamTokens(maxChunks, CHUNK_TOKENS)`. The comment at the data step names
  the rule.
- `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`: new test
  `automaticStreamChoiceSkipsTooShortNewestStreams`; the custom budget test adds asserts that
  `autoBudgetName(128)` is `Standard` and `autoBudgetName(32)` is `Quick`.
- `app/build.gradle.kts`: versionName 1.47.1, versionCode 83.
- Docs: v1.47.0 corrections in `README.md`, `CHANGELOG.md`, `DEVELOPMENT_LOG.md`,
  `PROJECT_STATUS.md`, `FEATURES.md` and `ARCHITECTURE.md`; v1.47.1 entries in all docs; the
  v1.47.0 GitHub release body is patched for the same corrections.
- No Rust, JNI, engine, model, storage or prefs format change.

### 4. Why this implementation

The need formula and the choice rule are pure functions next to the existing short-stream error,
so host tests cover the boundaries and the error text keeps one owner for the token count. The
choice keeps the previous tie rule (microSD first on equal times) and the previous fallback
(when no stream fits, the newest stream is returned so the refusal message names it and its
token counts, unchanged text). Streams are small lists (a few files), so sorting all candidates
costs nothing measurable. No result field changes: the chosen stream was already recorded as
`dataSource` and `tokenStream`; the run simply picks a stream that can fill the budget.

### 5. Checks

- Host JVM: 177 tests in 24 classes, 0 failed; `PrototypeTextTest` 56 tests.
- Focused `PrototypeTextTest` run before the full build: BUILD SUCCESSFUL in 2m 17s.
- Build 529: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 23s, 0 warnings, 177 tests.
- Rust: unchanged; 50 Rust tests on Windows (51 on Unix hosts); no parity probe or benchmark.
- APK: 12,534,665 B, SHA-256 `1e1a395ebecf5e64a9a945286948b8486fe44e4eccfd43ab913a9cfa28942e2c`, versionName 1.47.1, versionCode 83, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.47.1 over v1.47.0 data; crash buffer cleared): install Success, versionCode 83 / 1.47.1; Training `Tokenize raw file…` → `[internal] probe_short.txt (172 B)` made a new newest stream `[microSD] probe_short.txt_87556.tokens (324 B · ~81 tokens)` (3 s); Dashboard spinner at Quick, picked `Custom budget (set chunks below)` (field `1`), typed `16` → info `Custom: 16 chunks × 16 tokens (256 tokens)` (no rate note, ×1.0), `Start` (fresh weights) → RUNNING at 8 s → READY at 93 s: `budget: 16 chunks`, `data: input.txt_32010.tokens`, `token stream: input.txt_32010.tokens (480,812 tokens, microSD)` (the newer 81-token stream was skipped; before v1.47.1 it was refused), `training: 16 chunks · 256 tokens of max 256 (chunks stop at EOS) · 3.48 tok/s · 4684 ms/chunk · loss masked to 11,262 of 256,000 ids` (no `learning rate ×0.5` note), `loss: EMA 14.693 · next-token 9.364 · MTP 6.749`, top-1 1.6%, `unseen: NLL 8.602 (12.41 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_020929`, 7/7 checks ✓ (`training: 16 / 16 chunks`), `vs previous run (136 chunks): next-token loss +0.463 · loss EMA −0.316 · top-1 accuracy −4.5% · unseen NLL −0.224 · speed +0.75 tok/s`; history `#1  12-27 02:10 · 16 chunks · fresh weights / 256 tokens · EMA 14.693 · next 9.364 · top-1 1.6% · eval 8.602 / 3.48 tok/s · proto_1227_020929 · loss masked to 11,262 ids` (count once; #2 is the 136-chunk run); report dialog `Automatic prototype report` 6,049-char body, 103 lines (`app: 1.47.1 (versionCode 83) · package com.iqmax.ima`, `budget: 16 chunks`, no rate line, training line without rate note); spinner set back to Quick; 0 crash lines.
- Updater: before publish the stored check (02:14:11) and one `Check now` tap (02:14:11) read `Up to date: v1.47.1 (latest release: v1.47.0).`; after publish attempt 0 (02:17:23) `Up to date: v1.47.1 (latest release: v1.47.1). / Last check: 2026-12-27 02:17:23`; 0 crash lines.
- Release: v1.47.1, id `499416828`, tag `v1.47.1`, asset `IMA-Trainer-1.47.1.apk` 12,534,665 B
  digest `sha256:1e1a395ebecf5e64a9a945286948b8486fe44e4eccfd43ab913a9cfa28942e2c`; body with the updater line. Code commit `9294c43`.

### 6. What remains open

- `results.json` is still never trimmed; the card and the report show the newest 12.
- `armSummary` still lives in `ExperimentReport.kt` (shared with the card); minor ownership nit.
- Custom is stored as spinner index 3 in `proto_budget`: adding a fourth preset later would move
  the Custom index (a sentinel or a separate key would be stable); left for a later design pass.
- The clamped number field keeps a typed out-of-range text (`0`, `5000`) until Start or a tab
  rebuild writes the clamped value back; the info line always shows the effective budget.
- The `Train more (continue, same budget)` label names the budget in the spinner; kept as is.
- Not exercised on the emulator: custom `Train more`, a custom count equal to a preset, the
  system share sheet target choice, an arm64 device, a physical phone.

## 2026-12-27 — v1.47.0: Custom budget for the Automatic prototype (1–4,096 chunks) and the history line fix

### 1. What problem or opportunity was identified

The Automatic prototype could train only three budgets: Quick (32 chunks, 512 tokens), Standard
(128 chunks, 2,048 tokens) and Long (512 chunks, 8,192 tokens). The project notes name "more
trained tokens per run (for example a larger token budget with the masked loss)" as the next
learning lever that does not need an engine change; with only three presets a phone run cannot go
past 8,192 tokens, and a run between the presets (for example 64 or 256 chunks) is not possible.
The v1.46.1 audit notes also recorded that `PrototypeReport.formatHistory` printed
`N chunks N chunks` for a run whose chunk count has no preset name (true for older 16- and
64-chunk runs since v1.15.0), because the fallback name already contained the count and the line
appended the count again.

### 2. Investigation

`DashboardScreen.build()` filled `autoSpinner` from `PrototypeFormat.AUTO_BUDGETS.map { autoBudgetLabel + rateNote }`
and `startAuto()`/`startMore()` read `AUTO_BUDGETS[position].chunks`. `AutoPrototype.start(ctx, maxChunks, ...)`
already takes any chunk count: the pipeline records `budgetChunks = maxChunks`, refuses a stream
too short for the budget (`PrototypeFormat.shortStreamError`), reads `flipScale` from
`PrototypeFormat.autoLearnScale(maxChunks)` (the rate of the largest preset with at most that many
chunks, or Quick's rate below 32: 1.0 for 1..127 chunks, 0.5 from 128 chunks up), trains
`maxChunks` chunks, and the `training` check compares `chunksDone == budgetChunks`. Reports,
history, the vs-previous line and `budgetLabel` already handle a chunk count without a preset name
(`autoBudgetName` returns ""). `PrototypePrefs.budget` stored the spinner index and the Dashboard
clamped it to 0..2. `TrainingScreen` shows the existing pattern for a clamped number field: a
`TextWatcher` saves only valid numbers, keeps the last valid value while the field is empty or
partial, and Start writes the clamped value back.

### 3. Changes

- `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`: `CUSTOM_CHUNKS_MIN` (1),
  `CUSTOM_CHUNKS_MAX` (4096), `CUSTOM_CHUNKS_DEFAULT` (1024), `clampCustomChunks(chunks)`, and
  `autoCustomLabel(chunks, chunkTokens)` = `autoBudgetLabel(AutoBudget("Custom", clamped, rate), chunkTokens) + rateNote(rate)`
  with `rate = autoLearnScale(clamped)`; `AUTO_BUDGETS` and all preset helpers are unchanged.
- `app/src/main/java/com/iqmax/ima/PrototypePrefs.kt`: new key `proto_custom_chunks`,
  `customChunks(ctx)` / `setCustomChunks(ctx, chunks)` (clamped 1..4,096, default 1,024);
  `budget(ctx)` and `setBudget(ctx, index)` clamp the index to 0..`AUTO_BUDGETS.size` (3 = Custom).
- `app/src/main/java/com/iqmax/ima/DashboardScreen.kt`: the budget spinner has a fourth item
  `Custom budget (set chunks below)`; a `autoCustomRow` (label, number field, info line) is shown
  only while Custom is selected. The field listener saves each valid number and updates the info
  line; `budgetChunks()` returns the preset count or the clamped custom count and writes a
  missing or out-of-range field text back on Start; `startAuto()` and `startMore()` use it. The
  card description explains Custom, the range and the rate rule.
- `app/src/main/java/com/iqmax/ima/PrototypeReport.kt`: `formatHistory` builds one `budgetText`
  (`"Quick 32 chunks"` or `"64 chunks"`), so an unnamed budget prints its count once.
- `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`: new test
  `customBudgetLimitsLabelAndRateRule`; the `formatHistoryPrintsThreeLinesPerRun` expectation for
  the unnamed 64-chunk entry is corrected to `64 chunks`.
- `app/build.gradle.kts`: versionName 1.47.0, versionCode 82.
- Docs: changelog, development log, status, features, architecture, testing and migration notes
  for v1.47.0.
- No Rust, JNI, engine, model, storage or prefs format change (one new int pref key).

### 4. Why this implementation

The engine and the automatic pipeline already accept any chunk count; the missing part was only
on the Dashboard, so the change stays in the form layer and in pure helpers that host tests can
call. Keeping `AUTO_BUDGETS` as the three presets preserves the rate rule, every report name and
the existing tests: a custom budget simply reads the same `autoLearnScale` rule, and a count
without a preset name is already rendered as `N chunks` everywhere. A separate info line under
the field avoids changing the spinner adapter while it is open (a spinner adapter update can
reset the selection and fire an unwanted selection callback). Clamping to 4,096 chunks bounds a
single phone run to about six hours at 3 tokens per second and keeps `chunks × 16` small.
Fixing the history text in `formatHistory` removes the doubled count for both custom runs and
older unnamed runs.

### 5. Checks

- Host JVM: 176 tests in 24 classes, 0 failed; `PrototypeTextTest` 55 tests.
- Build 528: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 2m 42s, 0 warnings, 176 tests. (The first v1.47.0 build attempt failed one
  new test: the label does not group the chunk count, only the token total; the test and KDoc were
  corrected to `1024 chunks` and the focused `PrototypeTextTest` run passed in 1m 24s before the
  full build was repeated.)
- Rust: unchanged; 50 Rust tests on Windows (51 on Unix hosts); no parity probe or benchmark.
- APK: 12,532,897 B, SHA-256 `4fddccd9cc3938a9ba2bb80736611a129f7285d06fad68076ebab5c05a09bcb3`, versionName 1.47.0, versionCode 82, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.47.0 over v1.46.1 data; crash buffer cleared): install Success; versionCode 82 / 1.47.0; Dashboard starts with Quick and no Custom row; dropdown lists Quick/Standard/Long/`Custom budget (set chunks below)`; Custom showed field `1024` and `Custom: 1024 chunks × 16 tokens (16,384 tokens) · learning rate ×0.5`; typed 128 → `… (2,048 tokens) · learning rate ×0.5`, 0 → field 0 and line `Custom: 1 chunks × 16 tokens (16 tokens)`, 5000 → field 5000 and line `Custom: 4096 chunks × 16 tokens (65,536 tokens) · learning rate ×0.5`, 24 → `Custom: 24 chunks × 16 tokens (384 tokens)` (no note); Settings → Dashboard kept Custom, field `24` and line; Quick hid the row, Custom showed it again; Custom 136: first Start refused on the 86-token probe stream (`The token stream ima_probe.txt_57363.tokens has only 86 tokens left from token 0; the 136-chunk budget needs at least 2,162 tokens. …`), then Training `Tokenize raw file…` → `[microSD] input.txt_32010.tokens` (1.8 MB, ~480,812 tokens) and Start → READY in 805 s: `budget: 136 chunks`, `start: fresh weights (same deterministic start every run)`, `training: 136 chunks · 2,117 tokens of max 2,176 (chunks stop at EOS) · 2.73 tok/s · 5714 ms/chunk · loss masked to 11,262 of 256,000 ids · learning rate ×0.5`, `loss: EMA 15.009 · next-token 8.901 · MTP 6.704`, top-1 6.0%, `unseen: NLL 8.826 (12.73 bits/token) on 128 tokens after the trained part · uniform reference 9.329 (ln 11,262)`, checkpoint `proto_1227_004128`, 7/7 checks ✓ (`training: 136 / 136 chunks`), history `#1  12-27 00:54 · 136 chunks · fresh weights / 2,117 tokens · EMA 15.009 · next 8.901 · top-1 6.0% · eval 8.826 / 2.73 tok/s · proto_1227_004128 · loss masked to 11,262 ids`; report dialog `Automatic prototype report` 5,750-char body, 102 lines (`app: 1.47.0 (versionCode 82) · package com.iqmax.ima`, `budget: 136 chunks`, training line with ` · learning rate ×0.5`); spinner set back to Quick; 0 crash lines The vs-previous line did not appear because the saved previous result was the refused run (ERROR). Not exercised: a custom run below 128 chunks on the emulator, a custom `Train more` run, an arm64 device, a physical phone.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-27 01:02:45 read `Installed: v1.47.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.47.0 (latest release: v1.46.1). / Last check: 2026-12-27 01:02:45`; one `Check now` tap before publishing (01:02:45) still `latest release: v1.46.1`; after publish attempt 0 (01:05:16) still `latest release: v1.46.1` (publish lag), attempt 1 (01:05:45) `Up to date: v1.47.0 (latest release: v1.47.0). / Last check: 2026-12-27 01:05:45`; 0 crash lines.
- Release: v1.47.0, id `499359820`, tag `v1.47.0`, asset `IMA-Trainer-1.47.0.apk` 12,532,897 B
  digest `sha256:4fddccd9cc3938a9ba2bb80736611a129f7285d06fad68076ebab5c05a09bcb3`; body with the updater line. Code commit `a202f9c`.

### 6. What remains open

- `results.json` is still never trimmed; the card and the report show the newest 12.
- `armSummary` still lives in `ExperimentReport.kt` (shared with the card); minor ownership nit.
- The custom chunk count is not grouped in the spinner info line (`1024 chunks`), matching the
  existing `autoBudgetLabel` text for the presets.
- Not exercised on the emulator: a custom run below 128 chunks (the rate ×1.0 case is covered by
  the host test and by Quick's existing runs), a custom run started with `Train more (continue,
  same budget)`, the system share sheet target choice, an arm64 device, a physical phone.

## 2026-12-27 — v1.46.1: audit fixes for the experiment report (arm configs, run counts, shared report header)

### 1. What problem or opportunity was identified

The v1.46.0 audit found one functional gap and several smaller accuracy and design issues in the
new experiment report: the report never printed the per-arm engine `config` JSON that
`Experiments.run` stores, so a copied report did not record what each arm actually ran; the run
count in the section title used the raw array length while non-object entries were skipped when
printing, so a malformed `results.json` could show a count with fewer blocks; the header values
were computed twice (in `PrototypeReport.report` and `ExperimentReport.report`); the 12-run cap
had two owners (`REPORT_MAX` and a literal `12` in `ExperimentsScreen`); `ExperimentReport.report`
wrapped `Experiments.loadResults` in a second `runCatching` though `loadResults` is already
fail-safe; and the v1.46.0 docs named `logs/results.json` (the real path is
`experiments/results.json`), had a garbled Share sentence, a stale test comment and an incomplete
README source list.

### 2. Investigation

`Experiments.run` puts `config` (the arm's `configJson`, with `vocabMaskHi` added when the arm
masks to the stream) into every finished arm result, next to the metrics; failed arms carry only
`state` and `error`. `ExperimentReport.body` took `results.length()` as `n` and skipped
`optJSONObject(i) == null` inside the loop; `runBlock` skipped non-object arm entries the same
way. `PrototypeReport.report(ctx)` lines 102–111 and `ExperimentReport.report(ctx)` built the same
`app:` / `device:` text from `PackageManager` and `Build` fields. `ExperimentsScreen.showResults`
stopped at the literal 12. `Experiments.loadResults` already catches read and parse failures and
returns an empty `JSONArray`.

### 3. Changes

- `app/src/main/java/com/iqmax/ima/ExperimentReport.kt`: `runBlock` prints `   config: <config>`
  after the two arm lines when `config` is a non-empty string; `body` collects the JSON object
  entries first (`runs`), so the header count, the newest-12 cap and the printed blocks agree and
  a file without objects reads as no experiments; `report(ctx)` uses `ReportEnv.app(ctx)` /
  `ReportEnv.device()` and calls `Experiments.loadResults(ctx)` directly; `REPORT_MAX` doc now
  names the card list too.
- `app/src/main/java/com/iqmax/ima/ReportEnv.kt` (new, 29 lines): `app(ctx)` (`<versionName>
  (versionCode <n>) · package <pkg>`) and `device()` (`<manufacturer> <model> · Android <release>
  (API <sdk>) · <ABIs>`), the header values shared by both reports.
- `app/src/main/java/com/iqmax/ima/PrototypeReport.kt`: `report(ctx)` prints `app:` and `device:`
  from `ReportEnv` (same text; the local `pi` and `device` computations are gone).
- `app/src/main/java/com/iqmax/ima/ExperimentsScreen.kt`: the card list stops at
  `ExperimentReport.REPORT_MAX` instead of the literal 12.
- `app/src/test/java/com/iqmax/ima/ExperimentReportTest.kt`: the arm helper saves a `config`;
  the run-block expectations include the config line; 3 new tests
  (`runBlockPrintsTheSavedConfigOnlyForArmsThatHaveOne`, `runBlockSkipsNonObjectArmEntries`,
  `bodyCountsOnlyJsonObjectRuns`); 12 tests in total. The stale comment is replaced.
- `app/build.gradle.kts`: versionName 1.46.1, versionCode 81.
- Docs: `CHANGELOG.md` and `FEATURES.md` path fix, Share sentence fix, README source list,
  changelog/dev-log/status/features/architecture/testing/rust-migration entries for v1.46.1.
- No Rust, JNI, engine, model, storage or prefs change.

### 4. Why this implementation

The config line is the smallest change that makes the report self-contained for reproducibility:
the saved string is printed verbatim (no re-serialisation, so key order is whatever the run
stored) and only when present. Counting objects before formatting removes the possibility of a
count/block mismatch without changing any valid record. `ReportEnv` removes the second copy of
the header text before the two reports drift apart, while the header format itself stays pure
and host-tested in `ExperimentReport.header`. Using `REPORT_MAX` on the card keeps one owner for
the 12-run rule. Removing the outer `runCatching` leaves one fail-safe layer (`loadResults`).

### 5. Checks

- Host JVM: 175 tests in 24 classes, 0 failed; `ExperimentReportTest` 12 tests.
- Build 527: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 5m 5s, 0 warnings, 175 tests.
- Rust: unchanged; 50 Rust tests on Windows (51 on Unix hosts); no parity probe or benchmark.
- APK: 12,529,805 B, SHA-256 `ea7c654de6e6509c07a5782653a854f39629d52a94c13f2d0c39844a641c3253`, versionName 1.46.1, versionCode 81, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.46.1 over v1.46.0 data; crash buffer cleared): install Success; versionCode 81 / 1.46.1; Experiments: `Report (view, copy, share)` opened the `Experiment report` dialog with an 8,661-character body (62 lines): `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64+arm64-v8a`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, 12 arm lines and 12 `   config: {...}` lines (one under every arm, e.g. `{"optimizer":"diode","engramEnabled":true,"engramNgramEnabled":true,…}` and `…"flipScale":0.25,"vocabMaskHi":11259}`); buttons `SHARE`, `CLOSE`, `COPY`; tapping `COPY` dismissed the dialog; the Recorded results card still listed the newest saved run. Dashboard: `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body, 103 lines) headed `app: 1.46.1 (versionCode 81) · package com.iqmax.ima`, device and generated lines; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-27 00:05:42 `Installed: v1.46.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.46.1 (latest release: v1.46.0). / Last check: 2026-12-27 00:05:42`; one `Check now` tap before publishing (00:10:04) read `latest release: v1.46.0`; after publish attempt 0 (00:12:13) still `latest release: v1.46.0` (publish lag), attempt 1 (00:12:43) `Up to date: v1.46.1 (latest release: v1.46.1). / Last check: 2026-12-27 00:12:43`; 0 crash lines.
- Release: v1.46.1, id `499319877`, tag `v1.46.1`, asset `IMA-Trainer-1.46.1.apk` 12,529,805 B
  digest `sha256:ea7c654de6e6509c07a5782653a854f39629d52a94c13f2d0c39844a641c3253`; body with the updater line. Code commit `edbde54`.

### 6. What remains open

- `armSummary` still lives in `ExperimentReport.kt` (shared with the card); moving it to
  `PrototypeFormat` was considered and left as is (minor ownership preference).
- `results.json` is still never trimmed; the card and the report show the newest 12.
- Not exercised: the system share sheet target choice, the clipboard content itself, an arm64
  device, a physical phone.

## 2026-12-27 — v1.46.0: experiment report (view, copy, share the recorded experiment results)

### 1. What problem or opportunity was identified

The controlled experiments are the app's longest single measurements: each arm trains a fresh
256M-parameter model for up to 256 chunks, so a run takes minutes and its numbers are expensive
to reproduce. The Experiments tab lists the newest 12 records on screen, but unlike the
automatic prototype (which has `Report (view, copy, share)` on the Dashboard) there was no way
to get those numbers out of the app: no text report, no clipboard copy, no share. For
experiment tracking that was a real workflow gap, and it needed no engine or Rust change.

### 2. Investigation

`Experiments.run` appends one record per run to `filesDir/experiments/results.json`: `time`,
`expId`, `title`, `question`, `chunks`, `chunkTokens`, `tokenA`, `tokenB`, `status`, `error`,
`note` and `arms` (one object per arm label with the measured metrics, the arm `config` JSON,
`chunkTokens`, `tokenFile` and, when masked, `vocabMaskHi` / `maskError`). `ExperimentsScreen`
showed the newest 12 records with a private `armSummary(label, o)` two-line formatter (using
`PrototypeFormat.armMaskNote`); `results.json` is never trimmed. The Dashboard report dialog
(`DashboardScreen.showReport`) was the only plain-text dialog: a selectable monospace text view
in a scroll view with `Copy`, `Share` and `Close`. It was 30 lines that a second report would
have copied; moving it into `MainActivity.textReportDialog` in `Ui.kt` keeps one implementation.
The host JVM tests already use the real org.json classes (`PrototypeStoreTest`,
`PrototypeTextTest`), so the report rules can be tested without Android classes by keeping the
header inputs as plain strings and taking the saved JSON as given.

### 3. Changes

- `app/src/main/java/com/iqmax/ima/ExperimentReport.kt` (new, 118 lines): `report(ctx)` (header
  from the package manager and `Build` fields, `Results` through `Experiments.loadResults`),
  `header(app, device, generated)`, `body(results)` (newest first, at most `REPORT_MAX = 12`,
  `newest 12 of N runs` when older runs exist, empty-file message), `runBlock(r)` and
  `armSummary(label, o)` (moved from `ExperimentsScreen` unchanged, one owner with
  `PrototypeFormat.armMaskNote`).
- `app/src/main/java/com/iqmax/ima/Ui.kt` (338 → 373 lines): new
  `MainActivity.textReportDialog(title, text, subject)` (selectable text, Copy / Share / Close)
  and imports `ClipData`, `ClipboardManager`, `Intent`.
- `app/src/main/java/com/iqmax/ima/DashboardScreen.kt` (571 → 542 lines): `showReport()` is one
  call to `act.textReportDialog("Automatic prototype report", PrototypeReport.report(act), "IMA Trainer report")`;
  the `Intent` and `ScrollView` imports are gone.
- `app/src/main/java/com/iqmax/ima/ExperimentsScreen.kt` (306 → 252 lines): the Recorded results
  card gets the button row `Report (view, copy, share)` above the list; `showReport()` opens
  `act.textReportDialog("Experiment report", ExperimentReport.report(act), "IMA Trainer experiment report")`;
  the private `armSummary` and the `Locale` import are removed, `showResults` calls
  `ExperimentReport.armSummary`.
- `app/src/test/java/com/iqmax/ima/ExperimentReportTest.kt` (new, 177 lines, 9 tests): header
  lines; empty body; arm summary with all metrics + mask note, no-data and error arms, default
  metrics, mask 0 with and without `maskError`; run block line order with question, setup, arm,
  note; every-arm output; a not-run record and an empty record; newest-first order; 15 runs
  capped to the newest 12 (`#3` and `#1` absent) and 12 runs without a cap line.
- `app/build.gradle.kts`: versionName 1.46.0, versionCode 80. No Rust, JNI, engine, model,
  storage or prefs change; `appcore/` and the prebuilt libraries are untouched (`ima_core`
  0.12.0, 54 exports, 688,008 / 770,216 B).

### 4. Why this implementation

The report is a pure function of saved JSON plus three header strings, so the exact text is
pinned by host tests and the only Android code is gathering the app/device lines. Taking the
newest 12 records keeps a shared report bounded even though `results.json` grows without a
limit, and the section title says so explicitly (`newest 12 of 15 runs`) instead of silently
dropping data. Printing the same `armSummary` as the card means the two can never disagree.
The shared dialog removes a copy before a second caller existed; its parameters keep the
Dashboard title, clipboard label, share subject and toasts exactly as before. Moving anything
here to Rust would add one JNI call per formatted line with no rule logic worth centralizing,
so it stays Kotlin (the same rule that kept `PrototypeFormat` text helpers in Kotlin).

### 5. Checks

- Host JVM: 172 tests in 24 classes, 0 failed; new `ExperimentReportTest` 9 tests. No existing
  test changed.
- Build 526: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 49s, 0 warnings, 172 tests.
- Rust: unchanged; `cargo test --release --offline --locked` in `appcore/` → 50 passed on
  Windows (51 on Unix hosts); no new parity probe or benchmark (no core change).
- APK: 12,529,885 B, SHA-256 `da6447a51d7d860642429bd2e92f2f6ed1ce642e4a204518666c3facc61561fc`, versionName 1.46.0, versionCode 80, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.46.0 over v1.45.1 data; crash buffer cleared): install Success; versionCode 80 / 1.46.0; Experiments Recorded results card showed the saved #13 run with 2 arm summary lines (shared `ExperimentReport.armSummary`); `Report (view, copy, share)` opened the `Experiment report` dialog (5,486-character body: `app: 1.46.0 (versionCode 80) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 · Android 17 (API 37) · x86_64+arm64-v8a`, `RECORDED EXPERIMENTS (newest first, 4 runs)`, runs #12 and #13 three times with question, setup, 12 arm lines and note lines; buttons `SHARE`, `CLOSE`, `COPY`), tapping `COPY` closed the dialog; Dashboard `Report (view, copy, share)` still opened `Automatic prototype report` (6,409-character body); 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: Android emulator API 37, `x86_64`: before publish, stored last check 2026-12-26 23:36:52 `Installed: v1.46.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.46.0 (latest release: v1.45.1). / Last check: 2026-12-26 23:36:52`; one `Check now` tap before publishing (23:43:26) read `latest release: v1.45.1`; after publish attempt 0 (23:46:09) still `latest release: v1.45.1` (publish lag), attempt 1 (23:46:39) `Up to date: v1.46.0 (latest release: v1.46.0). / Last check: 2026-12-26 23:46:39`; 0 crash lines.
- Release: v1.46.0, id `499301037`, tag `v1.46.0`, asset `IMA-Trainer-1.46.0.apk` 12,529,885 B
  digest `sha256:da6447a51d7d860642429bd2e92f2f6ed1ce642e4a204518666c3facc61561fc`; body with the updater line. Code commit `065cf43`.

### 6. What remains open

- `results.json` is never trimmed (`Experiments.appendResult`); the card and the report show
  the newest 12. A trim rule or a save-to-file export is a later candidate.
- Not exercised: the system share sheet target choice (the Share button opens the chooser), the
  clipboard content itself beyond the copy call, an arm64 device, a physical phone.
- The remaining Rust migration candidates are unchanged (`PrototypeFormat` text formatting,
  `PrototypeStore` history JSON, `NetError`, the `Update` hash).

## 2026-12-27 — v1.45.1: Rust core cleanup (step 4f) — shared org.json field readers (`jsonfields.rs`)

### 1. What problem or opportunity was identified

The v1.45.0 audit named three maintenance gaps in the Rust core: generic org.json-field
readers lived in unrelated feature modules (`opt_int` / `opt_long` / `opt_bool` in `forms.rs`,
`opt_string` in `hf.rs`, so `streamidentity.rs` imported from two features), `streamidentity.rs`
had test-only public API and a duplicate-key test case that never tested a duplicate key, and
the last roadmap candidate (prefs glue) needed a decision. The prefs glue is Android
SharedPreferences access (`getString` / `putString`, `getInt` / `putInt`) without JSON or rule
logic, so a JNI call adds nothing: it stays Kotlin. The readers and test hardening were worth
a small, low-risk pass before the next feature step.

### 2. Investigation

`forms.rs` (1,230 lines) held `opt_int`, `opt_long`, `opt_bool` and the decimal core
`decimal_low_ex(text, string_value, bits)`; `hf.rs` (340 lines) held `opt_string` and used it
through `json_string`; `hfmeta.rs` and `streamidentity.rs` imported `opt_string` from `hf.rs`.
Their behavior was pinned by `CoreFormsTest` (8 JVM tests through JNI), the Rust tests in
`forms.rs` / `hf.rs`, `StreamIdentityTest` (7 JVM tests) and the 60,048 + 2,000 check parity
probe of v1.45.0. `streamidentity.rs` exposed `VERSION`, `NAME_MAX`, `SHA_LEN` and
`Identity::tokens()` without a production caller (`to_json` recomputed `bytes / 4`);
`to_json(name, bytes, sha256)` could not use the method. The duplicate case
`{"version":1,"version":1}` was rejected for missing fields, not for the duplicate key.

### 3. Changes

- `appcore/src/jsonfields.rs` (new, 245 lines): `opt_int`, `opt_long`, `opt_bool`, `opt_string`
  moved here without rule changes; `decimal_low<const BITS: u32>(text, string_value)` (32 or
  64 bits) replaces `decimal_low_ex(..., bits)`; 2 unit tests (`number_readers_follow_org_json`,
  `bool_and_string_readers_follow_org_json`).
- `appcore/src/forms.rs` (1,068 lines): imports `opt_bool`, `opt_int` from `jsonfields`; the
  moved readers and their docs removed; module doc points to `jsonfields.rs`.
- `appcore/src/hf.rs` (331 lines): imports `opt_string` from `jsonfields`; local copy removed.
  `hfmeta.rs`: imports `opt_string` from `jsonfields`.
- `appcore/src/streamidentity.rs` (248 lines): imports the three readers from `jsonfields`;
  constants private; `to_json(id: &Identity)` uses `id.tokens()`; test helper builds maps
  without duplicate keys; `assert_eq!(x.is_some(), true)` → `assert!(x.is_some())`; new test
  `duplicate_keys_keep_the_last_value`; the object-as-`name` case pins `{"a":2,"b":1}`.
  4 Rust tests (was 3).
- `appcore/src/bridge.rs`: `nativeStreamIdentityJson` builds an `Identity` and calls
  `to_json(&id)`; JNI names and parameters unchanged (54 exports).
- `appcore/src/lib.rs`: `mod jsonfields;`, module doc bullet, version test
  `ima_core 0.12.0 (Rust)`; `Cargo.toml` / `Cargo.lock` 0.12.0 (public crate API changed:
  `to_json` signature, private constants).
- `CoreNative.kt`: header doc line for v1.45.1, KDoc example `ima_core 0.12.0 (Rust)`.
  `app/build.gradle.kts`: versionName 1.45.1, versionCode 79. Android libraries rebuilt.

### 4. Why this implementation

A single module (`jsonfields.rs`, crate-private) owns the org.json 20240303 field rules; the
feature modules keep only their own logic. Re-exports were not kept, so each module names its
real dependency. The const generic removes the runtime 32/64-bit branch without changing a
single rule; every existing test still passes through the same code paths. `to_json(&Identity)`
gives `Identity::tokens()` its production caller and makes the value type the one owner of the
token arithmetic. The new tests pin the two documented differences from org.json that the
probe could not reach (duplicate keys, object-valued `name` key order).

### 5. Checks

- Rust: `cargo test --release --offline --locked` in `appcore/` → 50 passed on Windows (51 on
  Unix hosts), 0 warnings (`jsonfields.rs` 2, `streamidentity.rs` 4, `forms.rs` 8, `hf.rs` 5,
  the rest unchanged); `lib.rs` version test 0.12.0. No new parity probe: the reader code moved
  without edits (only the `bits` parameter became a const generic), and the existing
  `CoreFormsTest`, `StreamIdentityTest`, `CoreHfTest`, `CoreMetaTest` and Rust tests cover it.
- Android libraries (`bash /tmp/imatest/build_libs.sh`): arm64-v8a 688,008 B, x86_64 770,216 B,
  54 JNI exports each.
- Build 525: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 5m 7s, 0 warnings, 163 JVM tests in 23 classes, 0 failed.
- APK: 12,525,469 B, SHA-256 `d2b1bd2800549e22a21114402c6c185819e30a292e146a8233a10f9e1ebaa264`, versionName 1.45.1, versionCode 79, minSdk 29, ABIs
  arm64-v8a + x86_64, packaged `libima_core.so` 688,008 / 770,216 B, signing cert unchanged.
- Emulator (v1.45.1 over v1.45.0 data; crash buffer cleared): install Success; versionCode 79 / 1.45.1; Hardware subtitle `ima_core 0.12.0 (Rust)`; Checkpoints tab listed five checkpoints read through the core: three `stream: not recorded` (no sidecar) and two `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` parsed from `stream.json`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: before publish, stored last check 2026-12-26 23:10:08 `Installed: v1.45.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.45.1 (latest release: v1.45.0). / Last check: 2026-12-26 23:10:08`; one `Check now` tap before publishing (23:12:31) read `latest release: v1.45.0`; after publish attempt 0 (23:14:27) still `latest release: v1.45.0` (publish lag), attempt 1 (23:14:55) `Up to date: v1.45.1 (latest release: v1.45.1). / Last check: 2026-12-26 23:14:55`; 0 crash lines.
- Release: v1.45.1, id `499279436`, tag `v1.45.1`, asset `IMA-Trainer-1.45.1.apk` 12,525,469 B
  digest `sha256:d2b1bd2800549e22a21114402c6c185819e30a292e146a8233a10f9e1ebaa264`; body with the updater line. Code commit `fd3200a`.

### 6. What remains open

- The remaining pure candidates: `PrototypeFormat` text formatting (54 host tests as the parity
  oracle, but a large JNI surface), `PrototypeStore` history JSON, `NetError` texts and the
  `Update` hash (needs a testable update path). `PrefsJson` and `PrototypePrefs` stay Kotlin.
- Not exercised: an arm64 device, physical phone, phone-side benchmark, gated-access path.

## 2026-12-27 — v1.45.0: Rust core step 4e — token-stream sidecar in the core (`StreamIdentity`)

### 1. What problem or opportunity was identified

The Rust migration roadmap (item 4) lists the remaining small pure modules after step 4d.
`PrototypePrefs` holds SharedPreferences primitives (clamps and 0/1 flags) where a JNI round
trip adds nothing; `StreamIdentity` still used `org.json` for the checkpoint sidecar
`stream.json` (`parse` and `toJson`), a real codec with rules worth pinning in the core and
six existing JUnit tests as the parity oracle. Moving it first removes the last `org.json` use
from the checkpoint stream-identity path; the prefs glue stays a later candidate.

### 2. Investigation

`StreamIdentity.parse` (v1.19.0) reads a JSON object: `version` = `optInt("version", 0)` must
be 1; `name` = `optString("name", "")` non-empty, `name.length` (UTF-16 units) at most 200;
`bytes` = `optLong("bytes", -1)` at least 0; `tokens` = `optLong("tokens", -1)` equal to
`bytes / 4`; `sha256` = `optString("sha256", "")` matching `[0-9a-f]{64}`. `toJson` writes
version 1, name, bytes, tokens, sha256 as given. An org.json probe (JSON-java 20240303) showed
the exact number rules: `optInt` / `optLong` read numbers and numeric strings through
`BigDecimal` with wrapping low bits (`1e30` → 5076944270305263616, `1e400` → 0,
`9223372036854775808` → `i64::MIN`), plain integer strings must be JSON integers (`"04"`,
`" 16 "` give the default), and `optString` of a non-string value gives its text (`5` → `"5"`,
`true` → `"true"`, `[1,2]` → `"[1,2]"`). The 32-bit version of these rules already existed in
`forms.rs` (`opt_int`); it was generalized to 32/64 bits and a shared `opt_long` added.

### 3. Changes

- `appcore/src/streamidentity.rs` (new, 226 lines): `Identity { name, bytes, sha256 }`,
  `tokens()`, `parse`, `to_json`, `fields`; 3 tests (round trip and JSON shape, the v1.19.0
  invalid-sidecar edits, org.json field rules).
- `appcore/src/forms.rs` (1,230 lines): `decimal_int_ex` → `decimal_low_ex(text, string_value,
  bits)`; `opt_int` public in the crate; new `opt_long`. Form behavior unchanged.
- `appcore/src/bridge.rs`: 2 exports `nativeStreamIdentityParse` (`String[3]` or null) and
  `nativeStreamIdentityJson` (54 in total); module doc.
- `appcore/src/lib.rs`: `pub mod streamidentity;`, module doc bullet, version test
  `ima_core 0.11.0 (Rust)`; `appcore/Cargo.toml` / `Cargo.lock`: 0.11.0, description updated.
- `CoreNative.kt`: fail-safe wrappers `streamIdentityParse` / `streamIdentityJson`, private
  externals (54 in total), header doc, KDoc example `ima_core 0.11.0 (Rust)`.
- `StreamIdentity.kt` (84 lines): `parse` and `toJson` call the core; `org.json` import and the
  private `NAME_MAX` / `SHA_RE` removed; data class, `short()`, `read`, `write`, `hash*`
  unchanged; doc note.
- `StreamIdentityTest.kt`: 1 new test `oddFieldTypesFollowTheCoreRules` (7 total); the 6
  v1.19.0 tests unchanged.
- `app/build.gradle.kts`: 1.45.0 / versionCode 78. Android libraries rebuilt for both ABIs.
- No new benchmark: the sidecar is read once per checkpoint shown; the step is for one core in
  Rust, not for speed.

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` in `appcore/` → 47 passed on Windows (48 on
  Unix hosts), 0 warnings (`streamidentity.rs` 3 tests; `forms.rs` unchanged tests pass;
  `lib.rs` version test 0.11.0).
- Host-JNI parity probe (temporary Java file, not in the repo): 60,048 parse checks + 2,000
  `toJson` checks, 0 differences; 1,818 parse checks accepted an identity.
- Host JVM: 163 tests in 23 classes, 0 failed (`StreamIdentityTest` 7, `CoreFormsTest` 8,
  `RestoreIndexTest` 7).
- Build 524: BUILD SUCCESSFUL in 3m 28s, 0 warnings, 163 tests.
- Android libraries: arm64-v8a 686,544 B (`7674e62d…`), x86_64 770,400 B (`23391670…`), 54 JNI
  exports each (the two new `nativeStreamIdentity*` functions present); NDK 28.2.13676358,
  Android 29, stripped.
- APK: 12,523,361 B, SHA-256 `9f1c49e5d4923a00b17406ec03f0f36210a8e2e5185201318243ab7a36f01fc8`, versionName 1.45.0, versionCode 78, cert
  `ee3194a2…dc40853` (unchanged), ABIs arm64-v8a + x86_64, packaged `libima_core.so`
  686,544 / 770,400 B.
- Emulator: install Success; versionCode 78 / 1.45.0; Hardware subtitle `ima_core 0.11.0 (Rust)`; Checkpoints tab listed four checkpoints read through the core: two `stream: not recorded` (no sidecar) and two `stream: test.csv_9331.tokens · fb0efecebfaf… · 52,347 tokens` parsed from `stream.json`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: before publish, stored last check 2026-12-26 22:39:52 `Installed: v1.45.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.45.0 (latest release: v1.44.0). / Last check: 2026-12-26 22:39:52`; four `Check now` taps before publishing (22:42:09, 22:42:37, 22:43:06, 22:43:35) all read `latest release: v1.44.0`; after publish attempt 0 (22:45:41) still `latest release: v1.44.0` (publish lag), attempt 1 (22:46:14) `Up to date: v1.45.0 (latest release: v1.45.0). / Last check: 2026-12-26 22:46:14`; 0 crash lines.
- Release: v1.45.0, id `499260306`, tag `v1.45.0`, asset `IMA-Trainer-1.45.0.apk` 12,523,361 B
  digest `sha256:9f1c49e5d4923a00b17406ec03f0f36210a8e2e5185201318243ab7a36f01fc8`; body with the updater line. Code commit `65a3682`.

### 5. What remains open

- Not exercised: an arm64 device, physical phone, phone-side benchmark, gated-access path; no
  new benchmark. Deliberate differences from org.json 20240303 (documented in the module):
  strict serde JSON (no single quotes, unquoted keys, trailing commas or trailing text), a
  duplicate key keeps the last value here where org.json throws, and a JSON number used as
  `name` takes the core's number text (`1e2` → `1e+2`) where org.json prints `1E+2`; no sidecar
  written by the app hits these cases.
- Next roadmap item: the remaining prefs glue (`PrefsJson` load/save, `PrototypePrefs`
  primitives), one at a time; then the later items of `docs/RUST_MIGRATION.md`.
- Not changed: `PrefsJson` and `PrototypePrefs` (still Kotlin); the C++ engine unchanged.

---

## 2026-12-27 — v1.44.0: Rust core step 4d — spinner index restore in the core (`RestoreIndex`)

### 1. What problem or opportunity was identified

The Rust migration roadmap (item 4) lists the remaining small pure modules after step 4c:
`RestoreIndex` and the prefs glue. `restoreIndex` (v1.29.1) was the smallest pure Kotlin rule
left: it selects the spinner item after a list rebuild or a Rescan in the Training, Vocabulary
and Experiments file pickers (saved key if still listed, else the previous position clamped).
Moving it puts another small rule in the core with its JUnit test as the parity oracle. The
v1.43.1 patch also recorded the Step 4c final state (no open step 4c item).

### 2. Investigation

`RestoreIndex.kt` is generic (`restoreIndex(items, key, prevKey, prevPos)`) with a key
selector: Training and Vocabulary use the file key, Experiments `tokenKey`. The rule itself only
needs the keys in list order: an empty list gives 0; `items.indexOfFirst { key(it) == prevKey }`
when `prevKey != null`; else `prevPos.coerceIn(0, items.size - 1)`. Kotlin `Int` positions fit
`i64`; clamping in Rust covers `Int.MIN_VALUE` / `Int.MAX_VALUE`. `prevKey == null` and
`prevKey == ""` differ (an empty key can match), so the JNI null `jstring` is checked on the raw
pointer and mapped to `None`. The Kotlin wrapper builds the key array once per call; the lists
are short file lists.

### 3. Changes

- `appcore/src/restoreindex.rs` (new, 87 lines): `restore_index`; 3 tests.
- `appcore/src/bridge.rs`: 1 export `nativeRestoreIndex` (52 in total); module doc.
- `appcore/src/lib.rs`: `pub mod restoreindex;`, module doc bullet, version test
  `ima_core 0.10.0 (Rust)`; `appcore/Cargo.toml` / `Cargo.lock`: 0.10.0, description updated.
- `CoreNative.kt`: fail-safe wrapper `restoreIndex`, private external `nativeRestoreIndex`
  (52 in total), header doc, KDoc example `ima_core 0.10.0 (Rust)`.
- `RestoreIndex.kt` (15 lines): thin wrapper; maps the items to their keys and calls
  `CoreNative.restoreIndex`. Callers unchanged.
- `RestoreIndexTest.kt`: 3 new tests (7 total); the 4 v1.29.1 tests unchanged.
- `app/build.gradle.kts`: 1.44.0 / versionCode 77. Android libraries rebuilt for both ABIs.
- No new benchmark: the rule runs once per spinner rebuild over a few items; the step is for
  one core in Rust, not for speed.

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` in `appcore/` → 44 passed on Windows (45 on
  Unix hosts), 0 warnings (`restoreindex.rs` 3 tests; `lib.rs` version test 0.10.0).
- Host-JNI parity probe (temporary Java file, not in the repo): 300,016 checks, 0 differences.
- Host JVM: 162 tests in 23 classes, 0 failed (`RestoreIndexTest` 7, `ConfigSplitIndexTest` 12,
  `DownloadTextTest` 4).
- Build 523: BUILD SUCCESSFUL in 3m 32s, 0 warnings, 162 tests.
- Android libraries: arm64-v8a 679,736 B (`61c6ca34…`), x86_64 761,568 B (`7ec807b9…`), 52 JNI
  exports each (the new `nativeRestoreIndex` present); NDK 28.2.13676358, Android 29, stripped.
- APK: 12,520,089 B, SHA-256 `6d911c7e0bbc50d023b57c3ef4b76468688478a97cb8c691caaa2a0bf558974f`, versionName 1.44.0, versionCode 77, cert
  `ee3194a2…dc40853` (unchanged), ABIs arm64-v8a + x86_64, packaged `libima_core.so`
  679,736 / 761,568 B.
- Emulator: install Success; versionCode 77 / 1.44.0; subtitle `ima_core 0.10.0 (Rust)`; restored Datasets inspection card intact (Configs (4), Splits (3)); file row `wikitext-2-v1/validation-00000-of-00001.parquet … · wikitext-2-v1/validation`; download `Download finished: 1/1 files verified → microSD (SDCARD).` with manifest `5 verified files · 2.9 MB · 0 duplicates` and labels `[default/test]`, `[default/train]`, `[config/split unknown]`; Training tab token picker `[internal] input.txt_82186.tokens (1.8 MB · ~480812 tokens)` before and after `Rescan files`; Experiments tab token picks listed; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: before publish, stored last check 2026-12-26 21:54:22 `Installed: v1.44.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.44.0 (latest release: v1.43.1). / Last check: 2026-12-26 21:54:22`; four `Check now` taps before publishing (22:02:32, 22:03:03, 22:03:31, 22:04:02) all read `latest release: v1.43.1`; after publish attempt 0 (22:06:00) still `latest release: v1.43.1` (publish lag), attempt 1 (22:06:28) `Up to date: v1.44.0 (latest release: v1.44.0). / Last check: 2026-12-26 22:06:28`; 0 crash lines.
- Release: v1.44.0, id `499234873`, tag `v1.44.0`, asset `IMA-Trainer-1.44.0.apk` 12,520,089 B
  digest `sha256:6d911c7e0bbc50d023b57c3ef4b76468688478a97cb8c691caaa2a0bf558974f`; body with the updater line. Code commit `080f5aa`.

### 5. What remains open

- Not exercised: a device with very long file lists (the host probe covers lists of 0–12 items
  and a 120-item test); arm64 device, physical phone, phone-side benchmark, gated-access path;
  no new benchmark.
- Next roadmap item: the remaining prefs glue (`PrefsJson` load/save, `PrototypePrefs`
  primitives), one at a time; then the later items of `docs/RUST_MIGRATION.md`.
- Not changed: `PrefsJson` and `PrototypePrefs` (still Kotlin); the C++ engine unchanged.

---

## 2026-12-27 — v1.43.1: Audit fixes for Rust core step 4c (`ConfigSplit`)

### 1. What problem or opportunity was identified

The v1.43.0 audit (one audit per round) found: (a) a literal non-BMP character in a card glob
differed from the replaced Kotlin code — the old `Regex.escape` per UTF-16 half never matched it,
the core matches it — while the notes claimed exact parity; (b) `docs/ARCHITECTURE.md` still
called `ConfigSplitIndex` / `ConfigSplit.kt` "pure Kotlin" in two places, and the wrapper list
stopped at v1.42.0; (c) `CoreNative.kt` KDoc still showed the `ima_core 0.8.0` example;
(d) the recursive glob matcher had an exponential worst case for adversarial card globs (the old
Java regex had the same, so not a regression); (e) the `Index` type was public but used only by
the free `resolve` (recompiled on every call, no persistent handle), and the split prefix check
allocated a `format!` string per candidate.

### 2. Investigation

A Java check of the old rule (`Pattern.quote(String.valueOf(ch))` per char) confirmed the pattern
source `^\Q<high>\E\Q<low>\E[^/]*$` and that `😀*` does not match `😀x`, while `?` and `*` match
an emoji in both the old and the new code. The random parity probe never hit the collision, so
non-BMP cases were added to it. For the matcher, the token language (`Lit`, `One`, `*` without
`/`, `**` without line terminators) is regular; a dynamic program over the token positions keeps
the exact semantics (`O(tokens × characters)`, no recursion). `Index` had no caller other than
`resolve`, so the API is collapsed to one free function.

### 3. Changes

- `appcore/src/configsplit.rs` (481 → 491 lines): `glob_match` DP matcher replaces the recursive
  `glob_here`; `Index` / `Index::new` / `Index::resolve` removed, `resolve` does the work;
  `starts_with_split` helper (no per-candidate allocation); `compile_glob` single pass; module
  doc states the non-BMP difference; new test `non_bmp_literals_and_many_stars` (4 tests in the
  module).
- `appcore/Cargo.toml`, `Cargo.lock`: `ima_core` 0.9.1; `lib.rs` version test.
- `CoreNative.kt`: KDoc example `ima_core 0.9.1 (Rust)`. No Kotlin logic change.
- Android libraries rebuilt (arm64-v8a 678,952 B `b171c6fa…`, x86_64 760,640 B `f9a544af…`,
  51 exports each); `app/build.gradle.kts` 1.43.1 / versionCode 76.
- Parity probe (temporary, not in the repo): 7 non-BMP cases added; `checks=219929 diffs=0
  deliberateNonBmp=4 of 7 unexpected=0`.
- Docs: README bullet for v1.43.1 and count updates; ARCHITECTURE fixes; CHANGELOG; this entry;
  PROJECT_STATUS; TESTING section; FEATURES row; RUST_MIGRATION Step 4c updated; v1.43.0 release
  note correction line.

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` in `appcore/` → 41 passed on Windows (42 on
  Unix hosts), 0 warnings.
- Parity probe: 219,929 checks, 0 differences, 4 of 7 non-BMP cases differ as documented
  (0 unexpected).
- Host JVM: 159 tests in 23 classes, 0 failed (`ConfigSplitIndexTest` 12 unchanged).
- Build 522: BUILD SUCCESSFUL in 3m 9s, 0 warnings, 159 tests.
- Android libraries: 678,952 / 760,640 B (51 exports each), NDK 28.2.13676358, Android 29,
  stripped with `llvm-strip --strip-unneeded`.
- APK: 12,519,197 B, SHA-256 `70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`, cert `ee3194a2…dc40853` (unchanged), versionName
  1.43.1, versionCode 76, ABIs arm64-v8a + x86_64, packaged `libima_core.so` 678,952 / 760,640 B.
- Emulator: install Success; versionCode 76 / 1.43.1; subtitle `ima_core 0.9.1 (Rust)`; restored Datasets inspection card intact (Configs (4), Splits (3)); file row `wikitext-2-v1/validation-00000-of-00001.parquet … · wikitext-2-v1/validation`; download `Download finished: 1/1 files verified → microSD (SDCARD).`; manifest 5 verified files with labels `[default/test]`, `[default/train]`, `[config/split unknown]`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: before publish, stored last check 2026-12-26 21:34:33 `Installed: v1.43.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.43.1 (latest release: v1.43.0). / Last check: 2026-12-26 21:34:33`; four `Check now` taps before publishing (21:38:10, 21:38:38, 21:39:07, 21:39:36) all read `latest release: v1.43.0`; after publish attempt 0 (21:41:34) still `latest release: v1.43.0` (publish lag), attempt 1 (21:42:05) `Up to date: v1.43.1 (latest release: v1.43.1). / Last check: 2026-12-26 21:42:05`; 0 crash lines.
- Release: v1.43.1, id `499219337`, tag `v1.43.1`, asset `IMA-Trainer-1.43.1.apk` 12,519,197 B
  digest `sha256:70d92320e098674df2fff349c8a3094dc63b2a4a792b5268883d507746553be6`; body with the updater line. Code commit `064fa67`.
- v1.43.0 release note patched with the correction line about the parity claim.

### 5. What remains open

- Not exercised: a device with more than the 60 shown file rows; arm64 device, physical phone,
  phone-side benchmark, gated-access path; no new benchmark.
- Next roadmap item: `RestoreIndex`. No second audit for v1.43.0 (one audit per round); v1.43.1
  is the fix patch for that audit.

---

## 2026-12-27 — v1.43.0: Rust core step 4c — dataset config/split resolution in the core (`ConfigSplit`)

### 1. What problem or opportunity was identified

The Rust migration roadmap (item 4) lists the remaining small pure modules after step 4b:
`ConfigSplit`, `RestoreIndex`, one at a time. `ConfigSplit` (v1.11.0) was the last Datasets-tab
logic outside the core: `ConfigSplitIndex` resolves a repository file path to its dataset config
and split from the card globs and the served names, and builds the `label` / `tag` display texts.
`DatasetsScreen` calls it for each shown file row (60 rows), for the manifest text and for the
dataset card. Moving it puts the last Datasets-tab rule in the core and keeps the existing
`ConfigSplitIndexTest` (9 tests) as the parity oracle through the host library.

### 2. Investigation

`ConfigSplit.kt` (102 lines) normalized the config and split lists, compiled each card glob into
a Java regex (`*` → `[^/]*`, `**` → `.*`, `?` → `[^/]`, `Regex.escape` per other character) with a
literal-character count, and resolved a path in three rules (best glob, split from the data-file
name or a split folder, config from a folder or the only config), then `isDataName`, `label` and
`tag`. Kotlin `Regex` is `java.util.regex`, so `.*` does not match a line terminator without
DOTALL and `[^/]*` does; `lowercase()` is locale-invariant; `String.length` counts UTF-16 code
units. The port keeps those exact rules with a small token matcher (`Lit`, `One`, `Seg`, `Any`)
instead of adding the `regex` crate: no new dependency, no binary growth, and full control over
the line-terminator and UTF-16 details. Before the Kotlin side was replaced, a temporary Java
translation of the old logic (with Java regex globs, as the Kotlin code used) was compared to the
new core through the host library on 40,000 random cases and hand cases: 219,926 checks
(`configSplitFixed`, `configSplitResolve`, `configSplitLabel`, `configSplitTag`,
`configSplitIsDataName`), 0 differences.

### 3. Changes

- `appcore/src/configsplit.rs` (new, 481 lines): `Pattern`, `patterns_from_fields`, `normalize`,
  `fixed_fields`, `is_data_name`, `label`, `tag`, `Index::new` / `resolve`, `resolve`; 3 tests.
- `appcore/src/bridge.rs`: 5 exports (`nativeConfigSplitFixed`, `nativeConfigSplitResolve`,
  `nativeConfigSplitLabel`, `nativeConfigSplitTag`, `nativeConfigSplitIsDataName`; 51 in total).
- `appcore/src/lib.rs`: `pub mod configsplit;`, module doc bullet, version test
  `ima_core 0.9.0 (Rust)`; `appcore/Cargo.toml` / `Cargo.lock`: 0.9.0, description updated.
- `CoreNative.kt`: fail-safe wrappers `configSplitFixed`, `configSplitResolve`, `configSplitLabel`,
  `configSplitTag`, `configSplitIsDataName`; 5 private externals (51 in total); header doc.
- `ConfigSplit.kt` (87 lines): thin wrapper; normalized lists via `parseConfigSplitFixed`
  (fail-safe: counts clamped to the available items, a non-numeric count reads as 0); flat
  pattern triples; `resolve`, `isDataName`, `label`, `tag` delegate. `Datasets.configSplitIndex`
  and `DatasetsScreen` unchanged.
- `ConfigSplitIndexTest.kt`: 3 new tests (12 total); the 9 existing tests unchanged.
- `app/build.gradle.kts`: 1.43.0 / versionCode 75. Android libraries rebuilt for both ABIs.
- No new benchmark: the rules run once per shown file row (60 rows) and once per manifest entry;
  the step is for one core in Rust, not for speed.

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` in `appcore/` → 40 passed on Windows (41 on
  Unix hosts), 0 warnings (`configsplit.rs` 3 tests; `lib.rs` version test 0.9.0).
- Host-JNI parity probe (temporary Java file, not in the repo): 219,926 checks, 0 differences.
- Host JVM: 159 tests in 23 classes, 0 failed (`ConfigSplitIndexTest` 12, `DownloadTextTest` 4).
- Build 521: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 4m 24s, 0 warnings, 159 tests.
- Android libraries: arm64-v8a 678,664 B (`3ca8bbd0…`), x86_64 759,896 B (`541295ac…`), 51 JNI
  exports each (the five `nativeConfigSplit*` present); NDK 28.2.13676358, Android 29, stripped.
- APK: 12,518,265 B, SHA-256 `4a2218ff5add95a85b63c75f7fe1c8d901d690403b52ac31f8222b7df9dc541a`,
  versionName 1.43.0, versionCode 75, cert `ee3194a2…dc40853` (unchanged), ABIs arm64-v8a +
  x86_64, packaged `libima_core.so` 678,664 / 759,896 B.
- Emulator: install Success; versionCode 75 / 1.43.0; subtitle `ima_core 0.9.0 (Rust)`; restored Datasets inspection card intact (Configs (4), Splits (3)); file row `wikitext-2-v1/validation-00000-of-00001.parquet … · wikitext-2-v1/validation`; download `Download finished: 1/1 files verified → microSD (SDCARD).`; manifest 5 verified files with labels `[default/test]`, `[default/train]`, `[config/split unknown]`; 0 `iqmax` / `FATAL` lines in `logcat -b crash`.
- Updater: before publish, stored last check 2026-12-26 21:01:38 `Installed: v1.43.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.43.0 (latest release: v1.42.1). / Last check: 2026-12-26 21:01:38`; four `Check now` taps before publishing (21:07:33, 21:08:04, 21:08:32, 21:09:02) all read `latest release: v1.42.1`; after publish attempt 0 (21:10:28) `Up to date: v1.43.0 (latest release: v1.43.0). / Last check: 2026-12-26 21:10:28`; 0 crash lines.
- Release: v1.43.0, id `499199654`, tag `v1.43.0`, asset `IMA-Trainer-1.43.0.apk` 12,518,265 B
  digest `sha256:4a2218ff…9dc541a`; body with the updater line. Code commit `b902274`.
- Docs correction: the `docs/PROJECT_STATUS.md` head test breakdown now lists every class count
  (the v1.42.1 edit had appended `+ 4 DownloadTextTest` to a sum that already included it; the
  stated total 156 was right). No code or test changed.

### 5. What remains open

- Not exercised: a device with more than the 60 shown file rows; arm64 device, physical phone,
  phone-side benchmark, gated-access path; no new benchmark.
- Next roadmap item: the remaining small pure module `RestoreIndex`; then the later items of
  `docs/RUST_MIGRATION.md`. No second audit (one audit per round).

---

## 2026-12-27 — v1.42.1: Audit fixes for Rust core step 4b — locale-independent `fmtBytes`, doc artifacts

### 1. What problem or opportunity was identified

The v1.42.0 audit found one behavior gap and several documentation artifacts. `Ui.fmtBytes`
called `String.format` without a locale, so on a decimal-comma device locale it printed
`1,2 MB`; the Rust `fmt_bytes` (used by the manifest text and, since v1.42.0, the download
status lines) always prints `1.2 MB`. The v1.42.0 notes "the same sizes as ... the UI
`fmtBytes`" and "No behavior change" were therefore not exact on such locales. The audit also
found a stale README repository layout (missing `src/forms.rs`, `src/download.rs`,
`tools/FormsBench.java`), stale "Next" lines in the roadmap section of
`docs/RUST_MIGRATION.md`, duplicated words in the v1.42.0 record ("updater updater",
"restored Datasets card" twice), the old `ima_core 0.6.0 (Rust)` example in the
`CoreNative.kt` KDoc, a KDoc sentence dropped from `DownloadText.kt`, and the
"Updater: Updater:" duplicates in the v1.41.1 records of `docs/TESTING.md` and
`docs/DEVELOPMENT_LOG.md`.

### 2. Investigation

`Ui.fmtBytes` (`Ui.kt`) formatted `%.2f GB`, `%.1f MB` and `%.1f KB` with the default locale;
`PrototypeTextTest.numberFormatsIgnoreTheDefaultLocale` already pins `Locale.US` for the
prototype formatters. The core `fmt_bytes` and `fmt_fixed` in `appcore/src/lib.rs` always use
`.`. Making `fmtBytes` locale-independent is the right direction (it matches the core and the
rest of the UI) and is small; the other UI `String.format` calls outside this path were left
unchanged. All doc artifacts were confirmed in the working tree before editing.

### 3. Changes

- `Ui.kt`: import `java.util.Locale`; `fmtBytes` uses `String.format(Locale.US, ...)` with a
  short KDoc.
- `DownloadTextTest.kt`: new `byteSizesIgnoreTheDefaultLocale` test (sets `Locale.GERMANY`,
  checks `fmtBytes` `1.1 MB` / `200.0 KB` / `1.50 GB`, checks `DownloadText.progress` through
  the core `0 B / 1.1 MB` and `1.50 GB / 200.0 KB`, restores the default locale in `finally`).
- `DownloadText.kt`: KDoc keeps the sentence "The `Downloading i/N → target: path` line is reused
  for every progress tick of that file."
- `CoreNative.kt`: KDoc example `ima_core 0.8.0 (Rust)`.
- Docs: README layout (`appcore/` description, `src/forms.rs`, `src/download.rs`),
  `tools/FormsBench.java`; v1.42.0 record duplicates; `docs/RUST_MIGRATION.md` "Next" lines;
  "Updater: Updater:" in `docs/TESTING.md` and `docs/DEVELOPMENT_LOG.md`.
- `app/build.gradle.kts`: 1.42.1 / versionCode 74. No Rust change: `ima_core` stays 0.8.0,
  the 46 exports and the Android libraries 651,384 / 729,880 B are unchanged (not rebuilt).

### 4. Checks and results

- Build 520: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 3m 35s, 0 warnings, 156 JVM tests in 23 classes, 0 failed (`DownloadTextTest`
  4 tests); Rust unchanged (37 tests on Windows, 38 on Unix hosts).
- APK: 12,480,481 B, SHA-256 `ab7b4875a135c5edd8d820bcb0a2431678d7e4cdc3189a09a15875e50514842d`,
  versionName 1.42.1, versionCode 74, cert
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`, ABIs arm64-v8a + x86_64,
  packaged `libima_core.so` 651,384 / 729,880 B.
- Emulator: v1.42.1 over v1.42.0 data; crash buffer cleared: install Success; `dumpsys package` versionCode 74 / versionName 1.42.1; Hardware subtitle `Computed by the Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card intact (Revision `b08601e0…`, license `["cc-by-sa-3.0","gfdl"]`, gated false, last modified `2024-01-04T16:49:18.000Z`, Configs (4), Splits (3)); selected `wikitext-2-v1/validation-00000-of-00001.parquet  603.3 KB  [LFS sha256] · wikitext-2-v1/validation` (`Selected: 1 files · 603.3 KB`), tapped `Download selected`: the transfer status line read `Download finished: 1/1 files verified → microSD (SDCARD).` (built by `DownloadText.finished` in the core; captured in the dump after the poll loop), manifest `5 verified files · 2.9 MB · 0 duplicates` (progress line not captured); 0 `iqmax` lines in `logcat -b crash`.
- Updater: before the release, the stored check at 20:31:17 read `Installed: v1.42.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.42.1 (latest release: v1.42.0). / Last check: 2026-12-26 20:31:17`; four `Check now` taps before publishing (20:36:33, 20:37:04, 20:37:33, 20:38:01) all read `latest release: v1.42.0`. After publishing: attempt 0 (20:40:21) still `latest release: v1.42.0` (publish lag); attempt 1 (20:40:49) `Up to date: v1.42.1 (latest release: v1.42.1). / Last check: 2026-12-26 20:40:49`; 0 crash lines.
- Release: v1.42.1, id `499180363`, tag `v1.42.1`, asset `IMA-Trainer-1.42.1.apk` 12,480,481 B
  digest `sha256:ab7b4875…50514842d`, versionCode 74; body with the updater line; the v1.42.0 release body also PATCHed with the correction note.
  Code commit `8c86a34`.

### 5. What remains open

- Not exercised: a device with a decimal-comma locale (host-tested under `Locale.GERMANY`), the
  `Failed path: error` line on a device, the `BUSY` toast; arm64 device, physical phone,
  gated-access path; no new benchmark.
- Next roadmap item: the remaining small pure modules (`ConfigSplit`, `RestoreIndex`), one at a
  time. No second audit (one audit per round).

---

## 2026-12-27 — v1.42.0: Rust core step 4b — Datasets download status lines in the core (`DownloadText`)

### 1. What problem or opportunity was identified

The Rust migration roadmap (item 4) lists the remaining small pure modules after step 4a:
`DownloadText`, `ConfigSplit`, `RestoreIndex`, one at a time. `DownloadText` (v1.33.0) built the
four status lines and two fixed texts of the Datasets-tab download batch in Kotlin; it was the
first of the three and a clean, low-risk move: plain strings, the existing `fmt_bytes` helper
in `lib.rs` for the byte sizes (already shared with the manifest text), and the existing host
tests `DownloadTextTest` as the parity oracle. The goal is one owner for the Datasets-tab
download texts in the Rust core and no behavior change.

### 2. Investigation

- `app/src/main/java/com/iqmax/ima/DownloadText.kt` (object: `IDLE`, `BUSY`, `begin`,
  `progress`, `failed`, `finished`), `DownloadTextTest.kt` (2 tests), `DatasetsScreen.kt` (the
  call sites: initial `IDLE` status line, `BUSY` toast, batch `begin`, `progress` with a 120 ms
  throttle, `failed`, `finished`), `DatasetsDownloads.kt` (status kept in process-wide state).
- `Ui.kt` `fmtBytes` and `appcore/src/lib.rs` `fmt_bytes` / `fmt_fixed` (Java-compatible half-up
  rounding: B, KB 1 decimal, MB 1 decimal, GB 2 decimals), so the lines can use the core's own
  formatter without a second size rule.
- `CoreNative.kt` and `appcore/src/bridge.rs` patterns of steps 3c/3d: private externals with
  fail-safe wrappers; flat `String[]` for fixed values (`hfmeta::meta_fields` as the model of a
  small flat list).

### 3. Changes

- New `appcore/src/download.rs` (99 lines): `IDLE` = `"Idle."`, `BUSY` = `"A download is already
  running"`, `begin(files, target)` = `"Downloading N file(s) → target…"`,
  `progress(index, files, target, path, have, total)` = `"Downloading i/N → target: path\n"` +
  `fmt_bytes(have)` + `" / "` + `fmt_bytes(total)`, `failed(path, error)` = `"Failed path:
  error"`, `finished(ok, files, target)` = `"Download finished: ok/N files verified → target."`.
  Counts are `i32`, sizes `i64`, matching the Kotlin signatures; counts, Unicode and newlines
  pass through unchanged (no clamping). 2 Rust tests pin the same lines as the Kotlin oracle
  plus unit boundaries, GB/KB sizes, a negative size (plain bytes), emoji/newline pass-through
  and zero counts.
- `appcore/src/bridge.rs`: 5 new exports (46 total): `nativeDownloadBegin`,
  `nativeDownloadProgress`, `nativeDownloadFailed`, `nativeDownloadFinished` (texts) and
  `nativeDownloadFixed` (`String[2]` = idle, busy). `lib.rs`: `pub mod download;`, module doc
  bullet. `Cargo.toml` description updated.
- `CoreNative.kt`: fail-safe wrappers `downloadBegin`, `downloadProgress`, `downloadFailed`,
  `downloadFinished` (`""` on failure) and `downloadFixed` (empty list on failure); 5 private
  externals. KDoc header updated.
- `DownloadText.kt`: thin wrapper; `IDLE`/`BUSY` read lazily from `CoreNative.downloadFixed()`
  (`""` on a failed call), the four functions delegate. `DatasetsScreen.kt` unchanged.
- `DownloadTextTest.kt`: class KDoc updated; the two v1.33.0 tests unchanged (now through JNI);
  new `byteUnitsAndFixedLinesComeFromTheCore` (flat fixed list `[Idle., A download is already
  running]`; sizes 0, 1, 1023, 1024, 2048, 1,048,575, 1,048,576 and 1,610,612,736 against the UI
  `fmtBytes`; literal `1.00 GB / 1.0 KB`; Unicode/emoji/newline pass-through; zero count).
- Version: `ima_core` 0.7.1 → 0.8.0 (`Cargo.toml`, `Cargo.lock`, lib.rs version test), app
  1.41.1 → 1.42.0, versionCode 72 → 73 (`app/build.gradle.kts`). Android libraries rebuilt (both
  ABIs, stripped): `651,384` / `729,880` B, 46 exports each. APK rebuilt to
  `dist/IMA-Trainer-1.42.0.apk` (old APK removed).
- Docs: README, CHANGELOG, DEVELOPMENT_LOG (this entry), PROJECT_STATUS, TESTING, ARCHITECTURE,
  FEATURES, RUST_MIGRATION (step 4b section, component table, roadmap, sizes, rollback).

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` → 37 passed on Windows (38 on Unix hosts),
  0 warnings (`download.rs` 2 tests).
- Host JVM: 155 tests in 23 classes, 0 failed (`DownloadTextTest` 3; the first Gradle run,
  no test fixes needed).
- Build 519: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 4m 43s, 0 warnings, 155 tests.
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 46 JNI exports each, the five
  `nativeDownload*` present): arm64-v8a 651,384 B, x86_64 729,880 B; stripped.
- APK 12,480,461 B, SHA-256 `ef2af69531306ee20bfe4ec61637e264a6f384ec3cc10daf7bc670af08b6951e`,
  versionCode 73 / versionName 1.42.0, cert SHA-256 `ee3194a2…40853` (unchanged), both ABIs,
  packaged `libima_core.so` 651,384 / 729,880 B.
- Benchmarks: no new benchmark (the four status lines are text formatting far below one
  progress tick; the step is for one core in Rust); earlier benches not re-run.
- Emulator (API 37, x86_64, over the v1.41.1 data, crash buffer cleared): install Success;
  `dumpsys package` versionCode 73 / versionName 1.42.0; Hardware subtitle `Computed by the
  Rust core: ima_core 0.8.0 (Rust).`; restored Datasets inspection `Salesforce/wikitext` card
  intact (`Revision: b08601e0… | License: ["cc-by-sa-3.0","gfdl"] | Gated: false | Last
  modified: 2024-01-04T16:49:18.000Z | Configs (4) … | Splits (3) …`); selected row
  `wikitext-2-v1/validation-00000-of-00001.parquet  603.3 KB  [LFS sha256] · wikitext-2-v1/validation`
  (`Selected: 1 files · 603.3 KB`), tapped `Download selected`: the transfer status showed
  `Download finished: 1/1 files verified → microSD (SDCARD).` (the `DownloadText.finished`
  text built by the Rust core), manifest `5 verified files · 2.9 MB · 0 duplicates`; the
  progress line of the 603.3 KB file was too fast to capture in a UI dump (begin and progress
  run in the same batch); crash buffer: 0 `iqmax` / `FATAL` lines.
- Updater: before the release, the stored check at 20:06:30 read `Installed: v1.42.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.42.0 (latest release: v1.41.1). / Last check: 2026-12-26 20:06:30`; four checks before publishing (20:10:09, 20:10:38, 20:11:13, 20:11:49) all read `latest release: v1.41.1`. After publishing: attempt 0 (20:14:50) still `latest release: v1.41.1` (publish lag); attempt 1 (20:15:19) `Up to date: v1.42.0 (latest release: v1.42.0). / Last check: 2026-12-26 20:15:19`, 0 crash lines..
- Release: v1.42.0, id `499163843`, tag `v1.42.0`, asset `IMA-Trainer-1.42.0.apk` 12,480,461 B
  digest `sha256:ef2af695…08b6951e`; body PATCHed with the updater line (starts with
  `rel_1420.md`). Commit `df5a22a` (code) and the docs commit; remote main verified.

### 5. What remains open

The remaining small pure modules `ConfigSplit` and `RestoreIndex` (roadmap item 4), the
`PrefsJson` / `PrototypePrefs` prefs glue, and the C++ engine evaluation (item 5); arm64 device
check, phone benchmark and gated-access path are still not covered. No second audit of this
step (one audit per round).

## 2026-12-27 — v1.41.1: audit fixes for Rust core step 4a (fail-safe test, KDoc, README record, bench notes)

### 1. What problem or opportunity was identified

The v1.41.0 audit (one run, after the code and docs were pushed) scored spec 7, design 7,
correctness 8, quality 7. It confirmed the step 4a work (typed `Meta`, flat `meta_fields`,
`nativeMetaFields` replacing `nativeMetaJson` with 41 exports, equal field digests, 153 JVM
tests, build 517 with 0 warnings, emulator + updater, release asset digest) and named these
gaps: the `Datasets.metaFromFields` fail-safe paths ("short or odd lists never throw",
"counts capped", "missing fields stay defaults") rested on manual probing only and the KDoc
wording was not exact; the README install section still named the deleted v1.40.1 APK and the
Releases table had no v1.41.0 row; `docs/CHANGELOG.md` intro dates stopped at v1.40.0; two docs
said the pure Rust meta bench used 7 runs (it uses 15); the speed sentence did not match the
table; the 85-byte splits note called all three datasets viewer-disabled (only dolma is; the
file is reused for lmsys and Trelis); `docs/ARCHITECTURE.md` listed `nativeMetaFields` under
v1.38.0; `meta_fields` preallocated 7 slots too many; README described `hfmeta.rs` as "HF
search and metadata JSON". Design notes (mirrored flat-layout decoders, the size of
`Datasets.kt`, dead text in the oracle) were left: no behavior risk, small cost, and a patch
should stay small.

### 2. Investigation

- Read `appcore/src/hfmeta.rs` (`meta_fields`), `app/src/main/java/com/iqmax/ima/Datasets.kt`
  (`metaFromFields`), `CoreNative.kt` (`metaFields`), `CoreMetaTest.kt` and the bench harnesses.
- Probed `Datasets.metaFromFields` and `CoreNative.metaFields` through the host library
  (temp `AuditProbe.java`, outside the repo): 0/5-field lists → parse error; header only → ok
  with defaults; non-numeric and negative counts → 0; counts `999999999` complete at once
  (capped to the list size); a 10-field list `…,"2","c1","0","0"` gives `configs=[c1, 0]` (a
  count slot read as an item), which the KDoc now states; invalid JNI bodies → `[]`; wikitext
  → 52 fields with header `[Salesforce/wikitext, b08601…, ["cc-by-sa-3.0","gfdl"], false,
  2024-01-04T16:49:18.000Z, 4492747]`.
- Checked `examples/bench.rs` (meta and search use `runs = 15`; Java `MetaBench` 4 warm-up +
  7 runs), the Step 4a table ratios (wikitext 1.024/0.13 = 7.9× pure, 1.024/0.21 = 4.9× JNI;
  github-code 4.833/1.25 = 3.9×, 4.833/1.17 = 4.1×; small inputs 9-18× pure) and the saved
  splits files (`splits_dolma.json` 85 B error text reused for lmsys and Trelis).

### 3. Changes

- `app/src/test/java/com/iqmax/ima/CoreMetaTest.kt`: new test
  `metaFromFieldsIsFailSafeOnShortAndOddLists` (0..5 fields → `Meta(ok = false, error = "parse
  error")`; header only → ok with defaults; non-numeric downloads/counts → 0; negative counts →
  0; huge count capped to the list size and bounded; truncated config-file triples and an extra
  tail field never throw). `CoreMetaTest` 5 tests, 154 JVM tests in 23 classes.
- `app/src/main/java/com/iqmax/ima/Datasets.kt`: exact `metaFromFields` KDoc (absent, negative
  or non-numeric count reads as 0; counts capped to the list size; a list truncated before a
  count slot reads that slot as an item, safe and bounded).
- `appcore/src/hfmeta.rs`: `meta_fields` preallocates
  `9 + configs + splits + 3 * config_files` instead of `16 + … + 4 * config_files`; output
  unchanged. Version: `ima_core` 0.7.0 → 0.7.1 (`Cargo.toml`, `Cargo.lock`, lib.rs version
  test), app 1.41.0 → 1.41.1, versionCode 71 → 72 (`app/build.gradle.kts`). Android libraries
  rebuilt (both ABIs, stripped): `645,056` / `722,944` B, 41 exports each. APK rebuilt to
  `dist/IMA-Trainer-1.41.1.apk` (old APK removed).
- Docs: README (v1.41.1 bullet, 154 tests, `ima_core` 0.7.1 / lib sizes, `hfmeta.rs`
  description, install `dist/IMA-Trainer-1.41.1.apk` / version 1.41.1 / versionCode 72,
  Releases table v1.41.1 + v1.41.0 rows, emulator v1.41.1 row), CHANGELOG (v1.41.1 section,
  intro dates incl. v1.40.1/v1.41.0/v1.41.1), DEVELOPMENT_LOG (this entry), PROJECT_STATUS
  (1.41.1/72, build 518, 154 tests, emulator/updater, Done in v1.41.1), TESTING (v1.41.1
  section, `CoreMetaTest` 5 tests, bench counts), ARCHITECTURE (`ima_core` 0.7.1, 154 tests,
  722,944 B, JNI timeline), FEATURES (ima_core 0.7.1, sizes, v1.41.1 row), RUST_MIGRATION
  (sizes, code size, step 4a audit-fix bullet, roadmap, rollback, component table).

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` → 35 passed on Windows (36 on Unix hosts),
  0 warnings.
- Build 518: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 4m 59s, 0 warnings, 154 tests in 23 classes, 0 failed (`CoreMetaTest` 5).
- Android libraries rebuilt (NDK 28.2.13676358, Android 29, 41 JNI exports each,
  `nativeMetaFields` present): arm64-v8a 645,056 B, x86_64 722,944 B; stripped.
- APK 12,473,897 B, SHA-256 `14405f8f126d2b977fc3f5611dfb8e3d1ca7757c912840b01ccc9e34d3a2fa02`,
  versionCode 72 / versionName 1.41.1, cert SHA-256 `ee3194a2…40853` (unchanged), both ABIs,
  packaged `libima_core.so` 645,056 / 722,944 B.
- Benchmarks: not re-run; `meta_fields` output is unchanged, the v1.41.0 numbers and equal
  digests stay the reference.
- Emulator (API 37, x86_64, over the v1.41.0 data, crash buffer cleared): install Success;
  `dumpsys package` versionCode 72 / versionName 1.41.1; Hardware subtitle `Computed by the
  Rust core: ima_core 0.7.1 (Rust).` (a direct second tap read it; the first scripted tap
  missed); restored Datasets inspection `Salesforce/wikitext`: `Revision: b08601e0… | License:
  ["cc-by-sa-3.0","gfdl"] | Gated: false | Last modified: 2024-01-04T16:49:18.000Z | Configs
  (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1 | Splits (3):
  test, train, validation`; crash buffer: 0 `iqmax` / `FATAL` lines.
- Updater: before the release, the stored check at 19:44:05 read `Installed: v1.41.1 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.41.1 (latest release: v1.41.0). / Last check: 2026-12-26 19:44:05`. After publishing: attempt 0 (19:51:38) `Up to date: v1.41.1 (latest release: v1.41.1). / Last check: 2026-12-26 19:51:38`, 0 crash lines..
- Release: v1.41.1, id `499147384`, tag `v1.41.1`, asset `IMA-Trainer-1.41.1.apk` 12,473,897 B
  digest `sha256:14405f8f…d3a2fa02`; body PATCHed with the updater line (starts with
  `rel_1411.md`). Commit `cd70ff2` (code) and the docs commit; remote main verified.

### 5. What remains open

The remaining prefs/JSON glue (`PrototypePrefs` stays Kotlin) and the small pure modules
(`DownloadText`, `ConfigSplit`, `RestoreIndex`, roadmap item 4); arm64 device check, phone
benchmark and gated-access path are still not covered. Mirrored flat-layout decoders (the
Java bench decoder can drift if the layout grows; the test pin catches it) and the size of
`Datasets.kt` stay as they are. No second audit of this patch (one audit per round).

## 2026-12-27 — v1.41.0: Rust core step 4a — dataset metadata read in the core (typed `Datasets.Meta`)

### 1. What problem or opportunity was identified

The Rust migration roadmap (item 4) lists the `Datasets.metaFromBodies` `JSONObject(text)` read as
the first of the remaining small pure modules after step 3d. `hfmeta::meta_json` still returned
metadata as JSON text that Kotlin parsed again with org.json; it was the last dataset-metadata
read outside the typed path and a double encode/decode on every metadata fetch, inspection and
Automatic prototype start.

### 2. What was investigated

- `appcore/src/hfmeta.rs` (`meta_json`, `search_rows`), `appcore/src/bridge.rs` (`nativeMetaJson`,
  flat `str_array` / `jstr` helpers), `appcore/examples/bench.rs` (`bench_meta`), `tools/CoreBench.java`
  (JNI meta bench) and `tools/MetaBench.java` (org.json baseline, canonical `metaDigest`).
- Kotlin: `CoreNative.kt` (`metaJson`, `SearchRow`, flat list helpers), `Datasets.kt`
  (`fetchMeta`, `metaFromBodies`, `metaFromText`, `configSplitIndex`), `DatasetSummary.kt`
  (`metaOf`), `DatasetsScreen.kt` (`currentMeta`, `inspect`, `renderMeta`, `loadTree`,
  `beginDownload`) and `Auto.kt` (`downloadDefault`).
- Tests: `CoreMetaTest.kt` (org.json oracle `oldMeta`, `metaView(JSONObject)`, 3 tests),
  `DatasetSummaryTest.kt` (`inspectedMetaRoundTrip`), `ConfigSplitIndexTest.kt` (9 tests, pure
  Kotlin on `ConfigSplitIndex`, unchanged).
- Saved bench inputs from step 3b exist in the temp folder (`search_fineweb.json`,
  `meta_{wikitext,code,lmsys,trelis,dolma}.json`, `splits_{wikitext,code,dolma}.json`), so the
  same responses could be compared across Java org.json, pure Rust and JNI.

### 3. What changes were implemented

- `appcore/src/hfmeta.rs`: public `ConfigFile { config, split, path }` and `Meta { id, sha,
  license, gated, last_modified, downloads, configs, splits, config_files }`; `meta(id, body,
  splits_body) -> Option<Meta>` replaces `meta_json -> String` (`None` = metadata body is not a
  JSON object); `meta_fields(&Meta) -> Vec<String>` is the flat JNI form (id, sha, license, gated,
  lastModified, downloads, config count + configs, split count + splits, config file count +
  config/split/path per file). Every parsing rule is unchanged.
- `appcore/src/bridge.rs`: `Java_com_iqmax_ima_CoreNative_nativeMetaFields` returns `str_array`
  of `meta_fields` (empty array on `None`), replacing `nativeMetaJson`; 41 exports.
- `appcore/examples/bench.rs` and `tools/CoreBench.java`: the meta path times `meta` +
  `meta_fields` (pure) and `CoreNative.metaFields` (JNI, 15 runs) and prints the canonical field
  digest; `tools/MetaBench.java` unchanged.
- Kotlin: `CoreNative.metaFields` (fail-safe, empty on failure) replaces `metaJson`;
  `Datasets.Meta` data class with nested `ConfigFile`; `fetchMeta` returns `Meta` (pre-check uses
  `CoreNative.metaFields(id, body, "")`, an empty list = parse error; failed splits request reads
  the pre-fetched fields with `metaFromFields(pre)`); `metaFromBodies` returns `Meta`;
  `metaFromFields` (fewer than 6 fields → `Meta(ok=false, error="parse error")`; missing items stay
  defaults; counts coerced to `0..f.size` so a bad count cannot loop long; odd lists never throw);
  `configSplitIndex(meta: Meta)`; `DatasetSummary.metaOf(id, meta: Datasets.Meta)`;
  `DatasetsScreen` (`currentMeta: Datasets.Meta?`, `meta.ok` / `meta.error` / `meta.license` /
  `meta.gated` / `meta.sha` / `meta.lastModified`), `Auto.downloadDefault`.
- Tests: `CoreMetaTest` 4 tests (typed `metaView(Meta)`, spot values for id/sha/gated/lastModified/
  error/configs/splits/configFiles, new `metaFieldsPinTheFlatJniLayout` checking the flat layout
  of `CoreNative.metaFields`, empty list for invalid bodies, header defaults and zero counts);
  `DatasetSummaryTest` builds `Datasets.Meta`; Rust `hfmeta.rs` tests rewritten against `Meta` /
  `meta_fields` (30-field layout, empty fields, invalid bodies).
- Version: `ima_core` 0.7.0 (`Cargo.toml`, `Cargo.lock`, lib.rs version test), app 1.41.0 /
  versionCode 71, Android libraries rebuilt (41 exports).

### 4. Which files and components were affected

`appcore/src/hfmeta.rs`, `appcore/src/bridge.rs`, `appcore/examples/bench.rs`,
`appcore/Cargo.toml`, `appcore/Cargo.lock`, `appcore/src/lib.rs`, `tools/CoreBench.java`,
`app/src/main/java/com/iqmax/ima/CoreNative.kt`, `Datasets.kt`, `DatasetSummary.kt`,
`DatasetsScreen.kt`, `Auto.kt`, `app/build.gradle.kts`,
`app/src/test/java/com/iqmax/ima/CoreMetaTest.kt`, `DatasetSummaryTest.kt`,
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`, `dist/IMA-Trainer-1.41.0.apk` (replaces
the 1.40.1 APK), docs.

### 5. Why the chosen implementation was appropriate

- One typed struct in the core is the source of truth for the metadata fields; the flat
  `String[]` keeps the existing JNI pattern of steps 3a-3d (no JSON text round trip, one JNI
  call), and the Kotlin data class gives callers typed fields instead of string-key lookups.
- Keeping the parsing rules identical means stored data, manifests, saved meta and downloads do
  not change; the bench digests prove parity with the old org.json path.
- `metaFromFields` is total (no exception path) and bound to the list size, so a broken core
  result cannot hang the screen; fewer than 6 fields maps to the old "parse error" result.

### 6. What tests or checks were performed

- `cargo test --release --offline --locked` in `appcore/`: 35 passed on Windows (36 on Unix
  hosts), 0 warnings.
- Host JVM: 153 tests in 23 classes, 0 failed (`CoreMetaTest` 4, `ConfigSplitIndexTest` 9).
- Build 517: `./gradlew --no-daemon :app:testDebugUnitTest :app:assembleRelease` → BUILD
  SUCCESSFUL in 4m 34s, 0 warnings.
- Android libraries rebuilt with NDK 28.2.13676358 / Android 29, stripped; 41 exports each;
  `nativeMetaFields` present. APK checked: versionCode 71 / 1.41.0, cert unchanged, ABIs
  arm64-v8a + x86_64, packaged libs equal.
- Bench (host, one session): Java org.json vs pure Rust vs JNI, five saved responses; all field
  digests equal to the v1.38.0 values; search digest equal.
- Emulator (API 37, x86_64, installed over v1.40.1 data): version, Hardware subtitle
  `ima_core 0.7.0 (Rust)`, Datasets `Salesforce/wikitext` inspection (metadata card, config/split
  tags in file rows), saved inspection restored, 0 crash lines.
- Updater: stored check before `latest release: v1.40.1` (19:15:46), after `Check now` (19:22:35)
  `Up to date: v1.41.0 (latest release: v1.41.0).`.

### 7. What results were obtained

- Wikitext metadata (5,052 + 989 B; 4 configs, 3 splits, 12 configFiles → 52 fields): Java
  org.json 1.024 / 0.931 ms (mean / best), Rust pure 0.13 / 0.11 ms, JNI 0.21 / 0.19 ms; digest
  `0033eee8…` equal. github-code 4.833 / 3.973, 1.25 / 0.99, 1.17 / 0.68 ms; lmsys 0.384 / 0.363,
  0.04 / 0.04, 0.13 / 0.11 ms; trelis 0.177 / 0.151, 0.01 / 0.01, 0.04 / 0.03 ms; dolma 0.224 /
  0.154, 0.02 / 0.02, 0.05 / 0.05 ms. Full table in `docs/RUST_MIGRATION.md`.
- Emulator metadata card: `Revision: b08601e04326c79dfdd32d625aee71d232d685c3`, `License:
  ["cc-by-sa-3.0","gfdl"]`, `Gated: false`, `Last modified: 2024-01-04T16:49:18.000Z`,
  `Configs (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1, wikitext-2-v1`,
  `Splits (3): test, train, validation`; file rows tagged `· wikitext-2-v1/train` and
  `· wikitext-103-v1/train`.

### 8. What remains unresolved

- `DownloadText`, `ConfigSplit` and `RestoreIndex` are the next small pure modules (roadmap item
  4); the C++ engine evaluation is item 5.
- arm64 library not run (no phone); no phone-side benchmark; the Automatic prototype download
  path was not re-run on the emulator; gated metadata path not exercised (same code path, unit
  tests cover `gated: "auto"`).

---

## 2026-12-27 — v1.40.1: audit fixes for Rust core step 3d (numeric-string rule, oracle, list pin)

### 1. What problem or opportunity was identified

The v1.40.0 audit (one run, after the code and docs were pushed) scored spec 7, design 7,
correctness 7, quality 7. It confirmed the end-to-end work (41 JNI exports match `CoreNative.kt`,
151 JVM tests pass, build 515 has no warnings, APK hash equals the release asset, emulator
persistence, updater) and named these gaps: the docs commit was not yet on the remote (fixed by
the push of `63be9dd` before this patch); `decimal_int` numeric-string rules differed from the
real org.json 20240303 jar; `CoreFormsTest`'s `old*ToJson` oracle called the new `clamped`
functions for four forms; the Kotlin spinner lists and defaults had no pin against the Rust
constants; `docs/PROJECT_STATUS.md` line 11 still showed 144 tests / build 514; and the docs
said "strict JSON-number check" and overstated the oracle. Design notes (a clamp-only JNI
export instead of `fromJson(toJson())`, `fromJson` re-validation in Kotlin, repetition in
`forms.rs`) were left as they are: no behavior risk, small cost, and a patch should stay small.

### 2. Investigation

A Java probe of the real org.json 20240303 jar (`JSONObject.stringToValue` and
`optInt("k", -777)` on 44 string values) showed that a string value first goes through
`stringToValue`: plain integer strings must be JSON integers (leading zeros stay strings:
`"04"`, `"00"`, `"-04"`, `"-00"`, `"01"`, `"00000000000000000005"` → fallback), strings with
`.` or `e`/`E` (or `"-0"`) are parsed by `BigDecimal` (leading zeros and trailing dot allowed:
`"5."` → 5, `"4.e1"` → 40, `"04.5"` → 4, `"-04.5"` → -4, `"01e1"` → 10, `"004e1"` → 40,
`"45.e-1"` → 4, `"0."` → 0, `"1e02"` → 100, `"1e000000000000000000000000002"` → 100), and
when `BigDecimal` fails (scale = frac - exp does not fit an `i32`) it retries `Double.valueOf`:
a non-zero huge positive exponent becomes Infinity (fallback: `"1e3000000000"`,
`"4.0e3000000000"`, `"1e2147483649"`, `"1e99999999999999999999"`), a huge negative exponent
underflows to 0 (`"1e-3000000000"`, `"4e-3000000000"`, `"1e-2147483648"`,
`"1e-99999999999999999999"`), a zero mantissa stays 0 (`"0e3000000000"`), while
`"1e2147483648"` still fits the scale and gives 0. Invalid text (`" 4"`, `"+4"`, `"0x4"`,
`".4"`, `"4.e"`, `"4e+"`, `"64 MB"`) gives the fallback.

### 3. Changes

- `appcore/src/forms.rs`: `decimal_int` → `decimal_int_ex(text, string_value)` with the
  string gate (`string_value = true`, plain integer strings `-?(0|[1-9][0-9]*)`), trailing-dot
  fractions, exponent leading-zero stripping, clamping an exponent too large for `i64`, the
  `i32` scale check and the `Double` fallback (Infinity → `None`, underflow → 0, zero
  mantissa → 0). Module docs and the function doc corrected. 35 new assertions in
  `org_json_number_and_string_rules_are_pinned` (on `maxChunks`, default 4).
- `app/src/test/java/com/iqmax/ima/CoreFormsTest.kt` (402 lines, 8 tests): inlined
  `oldTrainingClamped`, `oldExtrasClamped`, `oldVocabClamped`, `oldExperimentClamped`;
  `old*ToJson` and `oldConfigJson` call them; 32 new corpus bodies (numeric-string cases);
  new test `kotlinChoiceListsAndDefaultsArePinnedByTheCore`; KDoc updated.
- Version: `ima_core` 0.6.0 → 0.6.1 (`Cargo.toml`, `Cargo.lock`, lib.rs version test), app
  1.40.0 → 1.40.1, versionCode 69 → 70 (`app/build.gradle.kts`). Android libraries rebuilt
  (both ABIs, stripped): `649,848` / `726,320` B, 41 exports each. APK rebuilt to
  `dist/IMA-Trainer-1.40.1.apk` (old APK removed).
- Docs: README, CHANGELOG, DEVELOPMENT_LOG, PROJECT_STATUS (incl. the stale top row),
  TESTING, ARCHITECTURE, FEATURES, RUST_MIGRATION (step 3d audit-fix note, roadmap, sizes).

### 4. Checks and results

- Rust: `cargo test --release --offline --locked` → 35 passed on Windows (36 on Unix hosts).
- The first Gradle run failed the new test at `CoreFormsTest.kt:351`: the test expected
  `VocabularyForm.DEFAULT_SAMPLE_INDEX` for `sampleIndex = SAMPLE_MB.size`, but the v1.39.1
  clamp is `coerceIn(0, size - 1)` → 3; the expectation was corrected to `size - 1`. The run
  was stopped after it hung in the test task and restarted incrementally.
- Second run `:app:testDebugUnitTest :app:assembleRelease` → BUILD SUCCESSFUL in 1m 27s,
  0 warnings, 152 tests in 23 classes, 0 failed (`CoreFormsTest` 8).
- APK 12,469,809 B, SHA-256 `04fa17d1882338d5eccc825786613114f7c1e25927f9e1e3fdd836081255dab7`,
  versionCode 70 / versionName 1.40.1, cert SHA-256 `ee3194a2…40853`, both ABIs, packaged
  `libima_core.so` 649,848 / 726,320 B.
- Benchmarks: not re-run; JSON numbers and stored forms are unchanged, the v1.40.0 numbers
  (digest `159e8f75…`) stay the reference, and the module doc now records why.
- Emulator (API 37, x86_64, over the v1.40.0 data, crash buffer cleared): install Success;
  `dumpsys package` versionCode 70 / versionName 1.40.1; Hardware subtitle `Computed by the
  Rust core: ima_core 0.6.1 (Rust).`; stored forms load through the Rust core: Training
  `TRAINING ENGINE`, `IMA-Diode`, 16, 4, 2, 2 and the switches; Vocabulary 32 MB + `[internal]
  input.txt`; Experiments experiment 12 with chunks 1; Datasets query `fineweb`. Saved form
  JSON: Training max chunks 4 → 6 → tab switch 6 → force-stop relaunch 6 (restored 4) → tab
  switch 4. Crash buffer: 0 `iqmax` / `FATAL` lines. (The first script's Hardware tap and some
  early dumps returned no subtitle because the screen had not settled; a direct check showed
  the subtitle and the Training form fields.)
- Updater: before the release, Settings → Check now at 18:49:10: `Installed: v1.40.1 ·
  source: github.com/kengineerog/phonetrainerapp / Up to date: v1.40.1 (latest release:
  v1.40.0). / Last check: 2026-12-26 18:49:10`. After publishing: attempt 0 (18:51:17) still
  `latest release: v1.40.0` (publish lag); attempt 1 (18:51:44): `Up to date: v1.40.1 (latest
  release: v1.40.1). / Last check: 2026-12-26 18:51:44`, 0 crash lines.
- Release: v1.40.1, id `499110033`, tag `v1.40.1`, asset `IMA-Trainer-1.40.1.apk` 12,469,809 B
  digest `sha256:04fa17d1…255dab7`; body PATCHed with the updater line (len 6381, starts with
  `rel_1401.md`). Commit `b14f418` (code) and the docs commit; remote main verified.

### 5. What remains open

The remaining prefs/JSON glue (`PrototypePrefs` stays Kotlin, `Datasets.metaFromBodies`
`JSONObject(text)` read) and the small pure modules (`DownloadText`, `ConfigSplit`,
`RestoreIndex`, roadmap item 4); arm64 device check, phone benchmark and gated-access path are
still not covered. No second audit of this patch (one audit per round).

## 2026-12-26 — v1.40.0: Rust core step 3d (saved screen-form JSON: five forms)

### 1. What problem or opportunity was identified

Step 3d of the Rust migration plan: the last org.json readers and writers of the saved screen
forms. `DatasetsForm`, `TrainingForm` (stored form and engine config JSON), `TrainingExtras`,
`VocabularyForm` and `ExperimentForm` each kept clamp rules, defaults and org.json parsing in
Kotlin; the roadmap named "form modules and the remaining prefs JSON" as the next step. Moving
them gives one owner for the form rules (live clamp, stored read, stored write, engine config)
and removes org.json from five more files. The five existing form test classes
(`DatasetsFormTest`, `TrainingFormTest`, `TrainingExtrasTest`, `VocabularyFormTest`,
`ExperimentFormTest`) stay as behavior tests through the host JNI library.

### 2. What was investigated

- Re-read the v1.39.1 form objects and their tests, `PrefsJson`, `ExperimentDefs.DEFS`
  (ids 1..13), `TrainingScreen` (`configJson` use, `Engine.setConfig`), the engine's
  `jsonFloat` (`strtod`, so `1.0` is read) and the existing `appcore` helpers
  (`hf::trim_kotlin`, `hf::take_utf16`, `bridge::jstrs`).
- Probed the real org.json 20240303 jar (host test dependency) for the exact `optInt`,
  `optLong`, `optBoolean` and `optString` behavior: numeric strings with spaces or `+` give
  the fallback, decimals are read as `BigDecimal` and truncated toward zero with low-32-bit
  wrap (`16.9` → 16, `1e10` → 1410065408, `1e30` → 1073741824, `1e32` → 0, `1e400` → 0),
  booleans accept `"true"` / `"false"` ignoring case, `null` gives the fallback; and that
  `JSONObject(text)` throws on a duplicate key.
- Checked `serde_json` 1.0.157: `arbitrary_precision` keeps the number text and offers
  `Number::as_str()`, so JSON numbers can follow the BigDecimal rule exactly; without it the
  first `CoreFormsTest` run found two gaps (`1e30` through `f64` gave the wrong low bits, and
  the duplicate-key body differed because org.json throws).

### 3. What changes were implemented

- New `appcore/src/forms.rs` (1,142 lines, no new crate): structs `DatasetsForm`,
  `TrainingForm`, `TrainingExtras`, `VocabularyForm`, `ExperimentForm` with `clamped`,
  `from_json`, `to_json`, `config_json` (Training), flat JNI `*_fields` / `*_from_fields`.
  Helpers: `cut` (`trim_kotlin` + `take_utf16`), `str_field`, `decimal_int` (strict JSON
  number text → integer part low 32 bits), `opt_int`, `opt_bool`, `parse_object`. 8 Rust
  tests: old rules and round trips per form, engine config keys and gating, org.json
  number/string rules pinned (`1e30`, `1e32`, `1e400`, `5000000000`, `4294967297`, `"4"`,
  `" 4"`, `"+4"`, `4.9`, `"TRUE"`), UTF-16 cut ending in U+FFFD.
- `serde_json` 1.0 (`arbitrary_precision`) in `appcore/Cargo.toml`; new
  `hf::parse_finite` (restores the old rule that a number outside the finite `f64` range makes
  the whole body invalid) used by `hf.rs`, `hfmeta.rs` and `prefs.rs`; `prefs.rs` updated for
  the `Option` result. Their behavior is unchanged (27 earlier Rust tests still pass).
- `appcore/src/bridge.rs`: 11 new exports (41 total): `nativeDatasetsFormFromJson`,
  `nativeDatasetsFormJson`, `nativeTrainingFormFromJson`, `nativeTrainingFormJson`,
  `nativeTrainingConfigJson`, `nativeTrainingExtrasFromJson`, `nativeTrainingExtrasJson`,
  `nativeVocabularyFormFromJson`, `nativeVocabularyFormJson`, `nativeExperimentFormFromJson`,
  `nativeExperimentFormJson`.
- `CoreNative.kt`: fail-safe list/text wrappers for the 11 functions.
- Kotlin forms rewritten: data classes, constants, spinner helpers (`TrainingForm.*Index`),
  `DatasetsForm.keepListed`, prefs glue `load` / `save` stay; `toJson` / `fromJson` /
  `configJson` call the core; `clamped(f)` = `fromJson(toJson(f))`; org.json imports removed;
  `PrefsJson.str` removed (no users left). `TrainingForm.configJson` keeps its signature.
- `ima_core` 0.6.0 (`Cargo.toml`, `Cargo.lock`, `lib.rs` version test); app 1.40.0 /
  versionCode 69; Android libraries rebuilt for both ABIs.
- Tests: new `CoreFormsTest` (7 tests, 307 lines): the v1.39.1 org.json code is the oracle
  (`oldStr`, `old*FromJson`, `old*ToJson`, `oldConfigJson`) over a corpus of tricky stored
  bodies, plus round trips, `clamped`, every catalog id, scales 1.0 / 0.5 / 0.0625 / 16.0 /
  3.3 / 0.25, non-finite scales → 1.0, the duplicate-key difference documented, `null` input.
- Benchmarks: `tools/FormsBench.java` (old org.json code), `appcore/examples/bench.rs`
  `bench_forms` (`IMA_FORMS_BENCH=1`), `tools/CoreBench.java` `-Dima.forms=1`; same digest.

### 4. Which files and components were affected

`appcore/src/forms.rs` (new), `appcore/src/bridge.rs`, `appcore/src/lib.rs`,
`appcore/src/hf.rs`, `appcore/src/hfmeta.rs`, `appcore/src/prefs.rs`, `appcore/Cargo.toml`,
`appcore/Cargo.lock`, `appcore/examples/bench.rs`, `CoreNative.kt`, `DatasetsForm.kt`,
`TrainingForm.kt`, `TrainingExtras.kt`, `VocabularyForm.kt`, `ExperimentForm.kt`,
`PrefsJson.kt`, `app/build.gradle.kts`, `app/src/main/jniLibs/*/libima_core.so`,
`CoreFormsTest.kt` (new), `tools/FormsBench.java` (new), `tools/CoreBench.java`, `dist/`,
docs.

### 5. Why the chosen implementation was appropriate

The form rules are pure string and number logic with existing tests; a flat `String[]`
crossing keeps the JNI surface small (one call per read or write, 16 calls per bench run) and
matches steps 3a-3c. `arbitrary_precision` is the only way to read JSON decimals exactly like
org.json's `BigDecimal`; it is a feature of the existing crate (no new dependency), and
`hf::parse_finite` restores the earlier modules' documented rule without touching them.
`clamped` as the stored-form round trip makes the live and stored rules one code path, as
`DatasetsResults.clamped` did in step 3c.

### 6. What tests or checks were performed

- `cargo test --release --offline --locked` in `appcore/`: 35 passed on Windows (36 on Unix
  hosts). First run: 1 failure (a test expectation for a 1024-unit cut used a 200-unit input),
  fixed.
- `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` (build 515): first run
  failed 2 `CoreFormsTest` parity cases (`1e30`, duplicate key); fixed with
  `arbitrary_precision` + exact `decimal_int` + `parse_finite` and the corpus change; second
  run BUILD SUCCESSFUL in 10m 32s (low free memory), 0 warnings, 151 JVM tests in 23 classes,
  0 failed. Build log `/tmp/imatest/g1400b.log`.
- Android libraries: `cargo build --release --locked --lib --target <abi>` with NDK
  28.2.13676358 clang linkers, `llvm-strip --strip-unneeded`; 41 exports each; then
  `:app:assembleRelease` again (40s).
- Benchmarks (host Windows x86_64, one session): Java org.json 1.649 / 0.901 ms, pure Rust
  0.067 / 0.058 ms, JNI 0.582 / 0.282 ms; digest
  `159e8f754ded6f926e248474b5e61cfe084caf1fd3d9852aa04fc995fc7b509c` in all three.
- APK checks: 12,468,985 B, SHA-256 `5b3eca7c…a1a0`, cert `ee3194a2…40853`, versionCode 69 /
  1.40.0, ABIs arm64-v8a + x86_64, packaged libima_core.so sizes match the new libraries.
- Emulator (API 37, x86_64, v1.40.0 over v1.39.1 data, crash buffer cleared): install
  Success, versionName 1.40.0 / versionCode 69; subtitle `ima_core 0.6.0 (Rust)`; the v1.39.1
  stored forms load through the Rust core; saved-form round trips: Training max chunks 4 → 7
  survives a tab switch and a relaunch, ngram switch on → off survives a tab switch and a
  relaunch, Vocabulary spinner 32 MB → 64 MB survives a tab switch, Experiments chunks 1 → 3
  survives a tab switch, Datasets query fineweb → wikitext survives a tab switch (each
  restored afterwards); updater before `latest release: v1.39.1`, after publish attempt 0
  lagged, attempt 1 `latest release: v1.40.0`; 0 crash lines.
- Release: v1.40.0 (id 499081414), asset digest `sha256:5b3eca7c…a1a0`; body PATCHed with the
  updater line; docs commit follows this log.

### 7. What the results were

All checks passed after the two fixes. The port is 24× faster pure and 2.8× faster through
JNI than the replaced org.json code on this small fixed workload (single host session, noisy;
the step is for one core in Rust, not a speed claim). 151 JVM tests, 35 Rust tests, 0
warnings, 0 emulator crash lines.

### 8. What remains unresolved

- No arm64 device or physical phone; no phone-side benchmark; gated-access path not exercised.
- Deliberate differences kept: serde_json strictness; duplicate keys keep the last value
  (org.json throws); a numeric string with an exponent beyond `i64` falls back here while
  org.json gives 0 (no form stores such a value).
- Later steps of the plan: the remaining prefs JSON (`PrototypePrefs` stays Kotlin because it
  stores primitives, not JSON; `Datasets.metaFromBodies` `JSONObject(text)` read), other pure
  prefs modules (`DownloadText`, `ConfigSplit`, `RestoreIndex`), `Update.kt` APK hashing,
  then the C++ engine evaluation by module.

## 2026-12-26 — v1.39.1: audit fixes for Rust core step 3c

### 1. What problem or opportunity was identified

The independent audit of v1.39.0 confirmed the stored-JSON parity and the numbers, and found
one behavioural difference: `prefs::results_from_search` parsed the raw search body itself
instead of using the parser of the display rows. The v1.38.1 saved rows came from the composed
path `Datasets.search` → `searchRowsOf` (`hfmeta::search_rows`) → `DatasetsResults.fromSearch
(JSONArray)`. On edge inputs the saved result differed: `{"id":5}` was saved as `"5"` before
and dropped in v1.39.0; a numeric-string count (`"downloads":"12"`) was saved as 12 before and
0 in v1.39.0; a non-object element stopped the page before and was skipped in v1.39.0. The
v1.39.0 notes listed only serde strictness and the `files`/`bytes` numeric-string rule as
differences. Smaller findings: `TESTING.md` credited `prefs.rs` tests with coverage that is in
the JVM tests; stale comments (`CoreNative.kt` example version, `Datasets.kt` `intOf` comment,
`DatasetsResults.kt` doc); the `DatasetSummary.kt` row of `ARCHITECTURE.md` lacked the
v1.39.0 note; `tools/SavedBench.java` printed UTF-16 length as "bytes"; no pinned test for a
U+FFFD surrogate cut in `prefs.rs`, a stored non-array `rows` or `savedAt` above `i64`.

### 2. What was investigated

Re-read the v1.39.0 `prefs.rs`, the v1.38.1 `DatasetsResults.kt` / `Datasets.kt` /
`DatasetsScreen.kt` (`git show 20e6e20`) and `Datasets.searchRowsOf` with `hfmeta::search_rows`
(`json_string`, `json_long`, non-object `break`), the old `DatasetsResults.intOf` on the `Long`
value, `CoreSavedTest` / `DatasetsResultsTest`, `tools/SavedBench.java`, the v1.39.0 logs and
docs, and the audit's examples.

### 3. What changes were implemented

- `appcore/src/prefs.rs`: `results_from_search` now maps `hfmeta::search_rows(body)` and clamps
  each `i64` count with `count_long` (`(v as f64).clamp(0.0, MAX_COUNT as f64) as i32`, the old
  `intOf` on the `Long`), then `results_clamped`. Module docs updated. Tests: 4 in `prefs.rs`
  (updated row-rules test with the composed-path expectations and non-object stop; new
  `utf16_cuts_end_in_replacement_char`; stored `rows` non-array and `savedAt` > `i64`
  assertions).
- `Cargo.toml` / `Cargo.lock` / `lib.rs` version test: `ima_core` 0.5.1. App 1.39.1 /
  versionCode 68. Android libraries rebuilt: 563,224 B / 629,720 B, 30 exports each.
- `CoreSavedTest`: the search parity oracle is now the v1.38.1 composed path
  (`oldFromSearch(q, Datasets.searchRowsOf(body), …)`) plus numeric-string counts and a
  numeric id. `DatasetsResultsTest`: expects `Row("5", 9, 0)` and the comment updated.
- `tools/SavedBench.java`: prints the UTF-8 byte count (50,198). Comments fixed in
  `CoreNative.kt`, `Datasets.kt`, `DatasetsResults.kt`.

### 4. Which files and components were affected

`appcore/src/prefs.rs`, `appcore/src/lib.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`app/src/main/java/com/iqmax/ima/CoreNative.kt`, `Datasets.kt`, `DatasetsResults.kt`,
`app/src/test/java/com/iqmax/ima/CoreSavedTest.kt`, `DatasetsResultsTest.kt`,
`app/build.gradle.kts`, `app/src/main/jniLibs/*/libima_core.so`, `tools/SavedBench.java`,
`dist/`, docs; both release bodies PATCHed.

### 5. Why the chosen implementation was appropriate

One parser for search rows means shown and saved rows cannot disagree and the stored output of
v1.38.1 is restored for every body; `count_long` reproduces the old `intOf` clamp on the parsed
`Long` without duplicating the JSON field reading. The parity tests now compare with the real
composed path, and the new edge assertions pin the remaining documented behaviour.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` (27 passed on Windows); Android libraries rebuilt,
sizes and export count; pure Rust, Java and JNI benches in one session; Gradle build 514
`:app:assembleRelease :app:testDebugUnitTest` (log `/tmp/imatest/g1391.log`); APK size, SHA-256,
cert, badging, library sizes; emulator (API 37, x86_64) Hardware subtitle, Settings Check now
before the release, Datasets search `fineweb`, tab switch and back (saved results; rerun in
`/tmp/imatest/hw1391b.txt` after the script typed `finee`), Add by ID `Salesforce/wikitext`,
Hardware after, crash buffer; GitHub release v1.39.1 digest check; updater check after
publish; release body PATCH for v1.39.0 (correction) and v1.39.1 (updater line).

### 7. What the results were

- Rust host tests: 27 passed on Windows (7 sys + 7 hash + 5 hf + 4 hfmeta + 4 prefs; 28 on
  Unix hosts), 0 failed. JVM: 144 tests in 22 classes, 0 failed.
- Libraries: arm64-v8a 563,224 B (−2,592), x86_64 629,720 B (−3,696), 30 exports each.
  Bench (one session, mean / best): Java 2.810 / 2.343 ms, pure Rust 0.565 / 0.397 ms, JNI
  0.822 / 0.688 ms; digest `66eacf65…` equal in all three; `SavedBench` prints 50,198 bytes.
- Build 514: BUILD SUCCESSFUL in 3m 44s, 0 warnings, 144 tests. APK 12,391,577 B,
  SHA-256 `7d76562bb3d34c65fb14aa684109892b20dc882bffa7382993285ab19fec373b`, versionCode 68,
  versionName 1.39.1, cert `ee3194a2…40853`.
- Emulator: first script run did not apply the install at once (`adb install` printed only
  "Performing Streamed Install"); a second install returned `Success` and `dumpsys package`
  showed versionCode 68 / versionName 1.39.1. Then: Hardware subtitle "...Computed by the Rust
  core: ima_core 0.5.1 (Rust)."; saved summary `Dataset: Salesforce/wikitext` "1 of 16 files on
  disk · 603.3 KB of 613.9 MB verified (0%) · not gated"; Settings before: `Installed: v1.39.1 ·
  Up to date: v1.39.1 (latest release: v1.39.0). / Last check: 2026-12-26 17:04:37`; search
  `fineweb` (second run, `/tmp/imatest/hw1391b.txt`) → 14 rows in the visible window
  (`anisoleai/fineweb-tokenized` ↓990558 ♥26, `HuggingFaceFW/fineweb-edu` ↓815743 ♥1540,
  `HuggingFaceFW/fineweb` ↓523436 ♥4039, `epfml/FineWeb-HQ` ↓515092 ♥18); tab switch and back
  → caption `Saved results for "fineweb" · 2026-12-26 17:08 — tap Search to refresh` and 14
  rows again (count and first three rows compared); Add by ID `Salesforce/wikitext` → metadata
  (4 configs, 3 splits) and row loaded; Hardware after unchanged; updater after publish
  attempt 0 (17:11:10): `Up to date: v1.39.1 (latest release: v1.39.1). / Last check:
  2026-12-26 17:11:10`; 0 crash lines. Release 499043413, asset digest `sha256:7d76562b…ec373b`.

### 8. What remains unresolved

- The other prefs JSON (`datasets_form_json`, training, experiment and vocabulary forms
  through `PrefsJson`, `PrototypePrefs`) and the `JSONObject(text)` read of the metadata text
  stay in Kotlin for a later step.
- Left optional per the audit: `DatasetsResults.clamped` remains a thin test-used wrapper;
  `results_json` clamps twice.
- Not checked: arm64 device, phone benchmark, gated-access path; no physical phone.

---

## 2026-12-26 — v1.39.0: Rust core step 3c (saved Datasets JSON: search results, summary, metadata)

### 1. What problem or opportunity was identified

After steps 3a and 3b the Datasets tab still used org.json in Kotlin for the saved search
results (`DatasetsResults.kt`, prefs key `datasets_results_json`) and for the stored summary
and metadata facts (`DatasetSummary.toJson` / `fromJson` / `metaToJson` / `metaFromJson`, prefs
keys `datasets_summary_json`, `datasets_meta_json`). The next planned Rust-first step (3c) was
to move exactly these stored JSON shapes to `ima_core` with the same clamps, the same stored
formats and old-Kotlin parity tests, after recording the Java org.json baseline first.

### 2. What was investigated

Re-read `DatasetsResults.kt` (row loop with `optString`, counts through `optInt` /
`optDouble` -> `toLong()` clamp, trim and cut rules, dedupe, 20-row cap, `savedAt` only as an
int), `DatasetSummary.kt` (`toJson`, `fromJson`, `metaToJson`, `metaFromJson`, `fromTree`,
`metaOf`, `countVerified`), `Datasets.search` (the old `JSONObject(body).optJSONArray("rows")`
loop and the `searchRowsOf` caller), `DatasetsScreen.doSearch`, the prefs glue
(`Storage.prefs`), the existing Rust helpers in `hf.rs` (`json_long`, `json_int`,
`take_utf16`, `trim_kotlin`) and the v1.38.0 JNI patterns in `bridge.rs` / `CoreNative.kt`.
A saved real `fineweb` search response (`/tmp/imatest/search_fineweb.json`, 50,198 B, 20 rows)
was kept from step 3b as the bench input.

### 3. What changes were implemented

- New `appcore/src/prefs.rs` (441 lines, 3 host tests): `Results`, `Row`, `results_clamped`,
  `results_from_search`, `results_from_json`, `results_to_json`, `results_fields`,
  `results_json`; `Summary`, `Meta`, `summary_from_json` / `summary_to_json` /
  `summary_fields` / `summary_json`, `meta_from_json` / `meta_to_json` / `meta_fields` /
  `meta_json`. Row ids need a JSON string in a search body; counts count only as JSON numbers
  (through a double, clamped 0..1,000,000,000, truncated); stored JSON reads use the old
  clamps; `to_json` clamps too. `hf.rs`: `trim_kotlin` and `take_utf16` are `pub(crate)`.
- `appcore/src/bridge.rs`: 7 new exports (30 total), `jstrs` helper for `String[]` rows;
  `appcore/src/lib.rs`: `mod prefs`, docs, version test `ima_core 0.5.0 (Rust)`;
  `Cargo.toml` / `Cargo.lock` 0.5.0; `examples/bench.rs`: `bench_saved`, `IMA_SAVED_BENCH`.
- Kotlin: `CoreNative.kt` adds fail-safe `resultsFromJson`, `resultsFromSearch`, `resultsJson`,
  `summaryFromJson`, `summaryJson`, `metaSavedFromJson`, `metaSavedJson`;
  `DatasetsResults.kt` rewritten around the core (`fromSearch(query, body, savedAt)`,
  `toJson`, `fromJson`, `clamped = fromJson(toJson(r))`; org.json removed);
  `DatasetSummary.kt` JSON functions call the core (`fromTree`, `metaOf`, `countVerified`
  stay Kotlin); `Datasets.search` returns the raw body and `DatasetsScreen.doSearch` calls
  `DatasetsResults.fromSearch(q, body, now)`.
- Tests: 3 prefs Rust tests; `CoreSavedTest.kt` (3 tests, old-Kotlin oracles with org.json);
  `DatasetsResultsTest` inputs changed to raw bodies; `tools/SavedBench.java` (new);
  `tools/CoreBench.java` `-Dima.saved=` section; app 1.39.0 / versionCode 67.
- Android libraries rebuilt (arm64-v8a 565,816 B, x86_64 633,416 B, 30 exports).

### 4. Which files and components were affected

`appcore/src/prefs.rs` (new), `appcore/src/hf.rs`, `appcore/src/lib.rs`,
`appcore/src/bridge.rs`, `appcore/examples/bench.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`app/src/main/java/com/iqmax/ima/CoreNative.kt`, `DatasetsResults.kt`, `DatasetSummary.kt`,
`Datasets.kt`, `DatasetsScreen.kt`, `app/src/test/java/com/iqmax/ima/CoreSavedTest.kt` (new),
`DatasetsResultsTest.kt`, `app/build.gradle.kts`, `app/src/main/jniLibs/*/libima_core.so`,
`tools/SavedBench.java` (new), `tools/CoreBench.java`, `dist/`, README and docs.

### 5. Why the chosen implementation was appropriate

The stored JSON shapes and prefs keys did not change, so v1.38.1 data is read by the new code
(checked on the emulator: the summary saved by v1.38.1 was shown after the update). Moving the
whole Datasets JSON path to one language removes the last org.json use in `DatasetsResults`
and `DatasetSummary`; flat `String[]` crossings avoid escaping; the old Kotlin code is kept as
the oracle in `CoreSavedTest` and in `SavedBench.java`, so every clamp and drop rule is pinned.
`Datasets.search` returning the raw body keeps one parser: the display rows still come from
`hfmeta::search_rows` through `searchRowsOf`, and the saved rows from `prefs::results_from_search`.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` in `appcore/` (26 passed on Windows); Java baseline
`tools/SavedBench.java`; pure Rust bench `IMA_SAVED_BENCH=`; Gradle build 513
`:app:assembleRelease :app:testDebugUnitTest` (log `/tmp/imatest/g1390.log`); APK size, SHA-256,
certificate, badging, library sizes and export count; `tools/CoreBench.java -Dima.saved=`;
emulator (API 37, x86_64) install over v1.38.1 data, Hardware (subtitle, saved summary from
v1.38.1), Settings before the release, Datasets search `fineweb`, tab switch and back (saved
results), Add by ID `Salesforce/wikitext`, Hardware after, crash buffer; GitHub release
v1.39.0 digest check; updater check after publish; release body PATCH.

### 7. What the results were

- Rust host tests: 26 passed on Windows (7 sys + 7 hash + 5 hf + 4 hfmeta + 3 prefs; 27 on
  Unix hosts where the descriptor test runs), 0 failed. The first run failed because the flat
  writer parsed counts as `i32` (3,000,000,000 became 0); fixed with `count_text`.
- Bench (one host session, mean / best): Java org.json 2.325 / 1.793 ms; pure Rust 0.395 /
  0.352 ms; JNI 0.731 / 0.665 ms; digest `66eacf65886e845795d8df9026e8d9dd0f4f3168b312c067885916344171ff28`
  equal in all three (the digest covers query, savedAt, row count and rows `id|downloads|likes`).
- Libraries: arm64-v8a 565,816 B (+31,408), x86_64 633,416 B (+38,904), 30 exports each.
- Build 513: BUILD SUCCESSFUL in 54s, 0 warnings, 144 JVM tests in 22 classes (`CoreSavedTest`
  3), 0 failed. (The first build attempt hung in the old `CoreHashTest` writing its 67 MB
  checkpoint while the host had about 125 MB free RAM; after stopping the stale build
  processes the same build passed in 54s with no code change for it.)
- APK: 12,394,653 B, SHA-256 `a30c9e042a0cad38249fd7f9a577ee2d6aba3971e4c61d9c6203ff09c0bcbabe`,
  versionName 1.39.0, versionCode 67, minSdk 29, cert `ee3194a2…40853`.
- Emulator (build 513 installed over v1.38.1 data): install `Success`; Hardware subtitle
  "...Computed by the Rust core: ima_core 0.5.0 (Rust)."; the v1.38.1 summary JSON read by the
  Rust core: `Dataset: Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB
  verified (0%) · not gated"; Settings before: `Installed: v1.39.0 · Up to date: v1.39.0
  (latest release: v1.38.1). / Last check: 2026-12-26 16:28:40`; search `fineweb` → 14 rows in
  the visible window (`anisoleai/fineweb-tokenized` ↓990558 ♥26, `HuggingFaceFW/fineweb-edu`
  ↓815743 ♥1540, `HuggingFaceFW/fineweb` ↓523436 ♥4037, `epfml/FineWeb-HQ` ↓515092 ♥18); tab
  switch to Hardware and back → caption `Saved results for "fineweb" · 2026-12-26 16:29 — tap
  Search to refresh` and the same 14 rows (saved results JSON written and read by the Rust
  core); Add by ID `Salesforce/wikitext` → metadata (4 configs, 3 splits) and row loaded;
  Hardware after unchanged; updater after publish attempt 0 (16:33:15): `Up to date: v1.39.0
  (latest release: v1.39.0). / Last check: 2026-12-26 16:33:15`; 0 crash lines. Release
  499016995, asset digest `sha256:a30c9e04…bcbabe`.

### 8. What remains unresolved

- The other prefs JSON (`datasets_form_json`, training, experiment and vocabulary forms
  through `PrefsJson`, `PrototypePrefs`) stays in Kotlin; `JSONObject(text)` read of the
  metadata text stays in `Datasets.metaFromBodies`.
- Exact org.json 20240303 numeric-string quirks in `files` / `bytes` are documented, not
  emulated; serde_json strictness is a documented deliberate difference.
- Not checked: arm64 device, phone benchmark, gated-access path; no physical phone.

---

## 2026-12-26 — v1.38.1: audit fixes for Rust core step 3b

### 1. What problem or opportunity was identified

The independent audit of v1.38.0 confirmed the parsing parity on the real saved responses
(host JNI and bench digests equal the org.json baseline) and found: (a) `fetchMeta` still sent
the splits request for a `{`-prefixed invalid metadata body, unlike the old Kotlin code;
(b) the numeric count helpers differ from org.json 20240303 for padded/signed/out-of-range
numeric strings and for `1e400`, but this was not pinned by a test and the docs called the
rules "org.json optLong" without qualification; (c) doc errors: RUST_MIGRATION swapped the
32-bit and 64-bit readers, CHANGELOG and the release body claimed field digests "in all three
tools" although the JNI metadata harness prints a text digest only; (d) emulator evidence in
README/PROJECT_STATUS/release over-carried v1.37.1 facts ("16 rows", "20 results" as a status
count, Storage 99%).

### 2. What was investigated

Re-read the replaced `Datasets.fetchMeta` in git `2964782` (it builds `JSONObject(body)`
before the splits GET inside the outer `runCatching`), the new `fetchMeta`/`metaFromBodies`,
`json_long`/`json_int` in `hf.rs`, the audit's probe results for `" 12 "`, `"+5"`,
`"99999999999999999999"` and `1e400` (Java oracle and Rust through host JNI), and every
v1.38.0 sentence in README, CHANGELOG, DEVELOPMENT_LOG, TESTING, PROJECT_STATUS and the
release body against `hw1380.txt`.

### 3. What changes were implemented

- `Datasets.fetchMeta`: `val pre = CoreNative.metaJson(id, body, "")`; empty → parse error
  with no splits request; splits request; non-200 → `metaFromText(pre)`; else
  `metaFromBodies(id, body, sbody)`. New private `metaFromText`.
- `hf.rs`: comments for `json_long`/`json_int` state the exact rule and the known differences
  from org.json 20240303. `hfmeta.rs`: module doc count note + new test
  `counts_pin_the_documented_numeric_rule`. No non-test Rust code changed.
- App 1.38.1 / versionCode 66; Android libraries not rebuilt (unchanged source); APK rebuilt.
- Docs: v1.38.1 entries and corrections in all eight docs; release bodies PATCHed (v1.38.0
  corrections, v1.38.1 updater line).

### 4. Which files and components were affected

`Datasets.kt`, `appcore/src/hf.rs`, `appcore/src/hfmeta.rs`, `app/build.gradle.kts`, `dist/`,
README and docs.

### 5. Why the chosen implementation was appropriate

Parsing the body in the core before the splits request keeps one parser (no org.json fallback)
and restores the old request order for every invalid body; reusing the pre-built text on a
failed splits request avoids a second parse and gives the same object. Pinning the numeric rule
with a test and naming the differences keeps the "parity" claim honest without chasing
org.json quirks that real Hugging Face payloads never trigger. Doc corrections are exact to
the captured emulator log.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` (23 passed); Gradle build 512 `:app:assembleRelease
:app:testDebugUnitTest` (log `/tmp/imatest/g1381.log`); APK size/sha/cert/badging; emulator
(API 37, x86_64) install over v1.38.0 data, Hardware subtitle, Settings Check now before,
Add by ID `Salesforce/wikitext` metadata and row, Hardware after, crash buffer; GitHub
release v1.38.1 digest check; updater check after publish; release body PATCH for both
releases.

### 7. What the results were

Rust 23 tests passed on Windows (4 hfmeta; 24 exist on Unix hosts). Build 512: BUILD
SUCCESSFUL in 3m 50s, 0 warnings, 141 JVM tests in 21 classes, 0 failed. APK 12,366,773 B
`808d6f75afaa2b838b4332b78334ffcc92c23b512eda80eebee80aa12f85c9ad`, versionCode 66,
versionName 1.38.1; `libima_core.so` in the APK 534,408 B / 594,512 B (unchanged, 23 exports).
Emulator: install Success; `ima_core 0.4.0 (Rust)`; updater before `Installed: v1.38.1 ·
Up to date: v1.38.1 (latest release: v1.38.0). / Last check: 2026-12-26 15:45:28`; Add by ID
`Salesforce/wikitext` → same metadata text (4 configs, 3 splits), row
`wikitext-2-v1/validation-00000-of-00001.parquet 603.3 KB [LFS sha256] · wikitext-2-v1/validation`;
Hardware after "Dataset: Salesforce/wikitext" "1 of 16 files on disk · 603.3 KB of 613.9 MB
verified (0%) · not gated"; updater after attempt 0 (15:48:36) still `latest release: v1.38.0`
(endpoint lag), attempt 1 `Up to date: v1.38.1 (latest release: v1.38.1). / Last check:
2026-12-26 15:49:03`; 0 crash lines. Release 498985122, asset digest `sha256:808d6f75…c9ad`,
body patched.

### 8. What remains unresolved

- The invalid-body path (no splits request) is covered by code reading and host tests, not by
  a live emulator request; a network-level check would need a proxy.
- Design cleanups named by the audit were left optional: splitting `meta_json` into
  card/served/assembly helpers, merging `json_long`/`json_int`, and different CoreNative
  facades.
- Exact org.json 20240303 numeric-string quirks are documented, not emulated.
- Not checked on device: gated metadata path, arm64 device, phone benchmark.

---

## 2026-12-26 — v1.38.0: Rust core step 3b (HF metadata and search JSON parsing)

### 1. What problem or opportunity was identified

Step 3a moved only the Hugging Face tree parsing. `Datasets.search` (catalogue search rows) and
the pure part of `Datasets.fetchMeta` (dataset card metadata) still built their results with
org.json in Kotlin. Step 3b moves both to `ima_core` behind the same narrow JNI boundary, with
the replaced Kotlin code kept as a parity oracle and a recorded Java baseline.

### 2. What was investigated

Re-read `Datasets.search`, `Datasets.fetchMeta`, `Datasets.configSplitIndex`, `DatasetsResults`
and their tests; fetched real API responses and saved them (`search_fineweb.json` 50,198 B, 20
rows; metadata + `/splits` for `Salesforce/wikitext`, `codeparrot/github-code`,
`lmsys/lmsys-chat-1m`, `Trelis/tiny-shakespeare`, `allenai/dolma`); noted org.json details that
the port must match (license array `optString` → compact JSON text, `optString(key, fallback)`
for JSON null, `optLong` on strings and doubles truncating, configFiles only for non-empty
name and path, split names added even when the path is empty, served splits first then card
names). Checked the metadata key order (keys are sorted in the Rust map; object key order does
not matter to the Kotlin callers, field digests are taken over canonical fixed-order fields).

### 3. What changes were implemented

- New `appcore/src/hfmeta.rs`: `SearchRow`, `search_rows`, `search_row_fields`, `meta_json`,
  `opt_string`; 3 host unit tests. `hf.rs` helpers `json_long`, `json_string`, `json_int`,
  `opt_string` made `pub(crate)`.
- `bridge.rs`: `nativeSearchRows(body) -> String[]` (flat, 3 strings per row),
  `nativeMetaJson(id, body, splits_body) -> String`; 23 exports.
- `CoreNative.kt`: `SearchRow`, fail-safe `searchRows`, `metaJson`.
- `Datasets.kt`: `search` uses `searchRowsOf(body)`; `fetchMeta` checks the body starts with
  `{` before the splits request and then uses `metaFromBodies(id, body, splits)`; the old
  Kotlin code is kept in `CoreMetaTest` as the oracle.
- `tools/MetaBench.java` (new; org.json baseline), `examples/bench.rs` `bench_meta`
  (`IMA_META_BENCH`), `tools/CoreBench.java` `-Dima.meta=` section.
- `CoreMetaTest.kt` (new; 3 tests); crate 0.4.0 (version test); app 1.38.0 / 65.

### 4. Which files and components were affected

`appcore/src/hfmeta.rs` (new), `appcore/src/hf.rs`, `appcore/src/bridge.rs`,
`appcore/src/lib.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`,
`appcore/examples/bench.rs`, `CoreNative.kt`, `Datasets.kt`, `CoreMetaTest.kt`,
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`, `tools/MetaBench.java` (new),
`tools/CoreBench.java`, `app/build.gradle.kts`, `dist/`, docs.

### 5. Why the chosen implementation was appropriate

Both workloads are pure JSON-to-text logic with a stable interface, so one JNI call per HTTP
response returns flat strings or the metadata JSON text with no format to keep in sync. The
behaviour of the replaced Kotlin code is proven by an old-Kotlin oracle test on the host JVM
through the same JNI functions the app uses. Documenting the single deliberate difference
(serde_json strictness) keeps the contract honest. The measured gains (about 7–17× pure and
5–12× through JNI on the host) justify the move on top of the architectural goal.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` (22 passed); pure Rust bench, `MetaBench.java` and
`CoreBench.java` in one session with digest comparison; libraries rebuilt with NDK
28.2.13676358, stripped, 23 exports each; Gradle build 511 `:app:assembleRelease
:app:testDebugUnitTest` (log `/tmp/imatest/g1380.log`); emulator (API 37, x86_64) install over
v1.37.1 data, Hardware subtitle, Settings Check now before the release, Datasets search
`fineweb`, Add by ID `Salesforce/wikitext` metadata and rows, Hardware after, crash buffer;
GitHub release v1.38.0 with digest check; updater check after the release; release body PATCH.

### 7. What the results were

Rust 22 tests passed (7 System checks + 7 hash + 5 hf + 3 hfmeta). Build 511: BUILD SUCCESSFUL
in 58s, 0 warnings, 141 JVM tests in 21 classes, 0 failed (`CoreMetaTest` 3 tests; the first
two build attempts failed on the test's own expected config order and a `JSONArray.isEmpty`
compile error, fixed to the served order `wikitext-103-v1, wikitext-2-v1, served-extra`).
Libraries 534,408 B (arm64-v8a) and 594,512 B (x86_64); APK 12,366,397 B
`04d48c070f15d460a5bf348e78cccf5b1e26dc203894fbdfb4b0ce18fb1180ec`, versionCode 65.
Benchmarks (mean / best): search 8.38 / 5.51 ms org.json, 0.49 / 0.44 ms pure, 1.14 / 0.72 ms
JNI (digest `7d761687…` equal); wikitext 1.63 / 1.51, 0.15 / 0.09, 0.14 / 0.13; github-code
8.65 / 7.97, 1.17 / 1.00, 1.69 / 1.40; lmsys 0.74 / 0.68, 0.07 / 0.05, 0.11 / 0.10; trelis
0.30 / 0.24, 0.02 / 0.02, 0.06 / 0.05; dolma 0.35 / 0.30, 0.02 / 0.02, 0.03 / 0.03; JNI text
digests equal the pure Rust text digests. Emulator: install Success; `ima_core 0.4.0 (Rust)`,
Storage `PARTLY INTERNAL` (percent not captured in build 511); Settings before release `Installed: v1.38.0 · Up to date:
v1.38.0 (latest release: v1.37.1). / Last check: 2026-12-26 15:14:04`; search `fineweb` → real
rows (`HuggingFaceFW/fineweb` ↓523436 ♥4030, `HuggingFaceFW/fineweb-edu` ↓815743 ♥1540,
`anisoleai/fineweb-tokenized` ↓990558 ♥26, `epfml/FineWeb-HQ` ↓515092 ♥18,
`HuggingFaceFW/fineweb-2` ↓491442 ♥1283; 14 rows visible); Add by ID `Salesforce/wikitext` →
"Revision: b08601e0… / License: ["cc-by-sa-3.0","gfdl"] / Gated: false / Last modified:
2024-01-04T16:49:18.000Z / Configs (4): wikitext-103-raw-v1, wikitext-103-v1, wikitext-2-raw-v1,
wikitext-2-v1 / Splits (3): test, train, validation"; file rows loaded (one row captured; Hardware "Dataset:
Salesforce/wikitext" "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not gated";
updater after publish `Up to date: v1.38.0 (latest release: v1.38.0). / Last check: 2026-12-26
15:20:24`; 0 crash lines. Release 498964602, asset digest `sha256:04d48c07…1180ec`, body
patched with the updater line.

### 8. What remains unresolved

- The search status line "Search: 20 results for …" was not captured as a node by the
  emulator script (the result rows rendered; the status node text was read as `Searching…` or
  not matched within the wait loop), so the count 20 comes from the saved response and the
  visible rows, not from the status text.
- `DatasetsResults`, `DatasetSummary` JSON, the `JSONObject(text)` read of the metadata text
  and prefs JSON stay in Kotlin (step 3c); the search results JSON built by `searchRowsOf` is
  still org.json, only the row extraction moved.
- Not checked on device: gated-access metadata path (no token saved), arm64 device, phone
  benchmark; JNI benchmark is host-only.

---

## 2026-12-26 — v1.37.1: audit fixes for Rust core step 3a (HF tree parsing)

### 1. What problem or opportunity was identified

The independent audit of v1.37.0 found one real behavioural difference and several
documentation gaps: `firstFile` kept non-breaking spaces that Kotlin `trim()` removes; the JNI
row format was an escaped text protocol for no benefit; the surrogate cut and serde
strictness were not named as deviations; docs overstated the speedups and sample counts; the
TESTING overview still described 19 test classes; RUST_MIGRATION had no 3a rollback line.

### 2. What was investigated

Re-read `appcore/src/hf.rs`, `bridge.rs`, `CoreNative.kt`, `CoreHfTest.kt`; reproduced the
replaced `HfAuth.firstFile` from git (`4353d6e~1`) and the old `fetchTree` loop; measured
Kotlin `Char.isWhitespace()` / `String.trim()` on U+00A0, U+2007, U+202F (all trimmed) and
the 512-unit cut with an emoji (`take(512)` ends in a lone high surrogate); recomputed all
ratios from the saved logs (`treebench_java_1370.txt`, `bench_rust_1370.txt`,
`corebench_1370.txt`); checked `CoreBench.java` timing scope (it times `CoreNative.parseTree`
only, no `JSONObject` build).

### 3. What changes were implemented

- `hf.rs`: `kotlin_ws` adds `'\u{A0}'`, `'\u{202F}'` (U+2007 lies inside U+2000..=U+200A);
  removed `escape`/`encode_tree_row`, added `tree_row_fields` (4 strings per row); shared
  `tree_array`; no `is_finite` on JSON numbers; `take_utf16` fast path; module docs state the
  U+FFFD cut and serde strictness.
- `bridge.rs`: `nativeParseTree` returns a flat `String[]`, 4 elements per row.
- `CoreNative.kt`: `parseTree` reads 4-field groups, fails safe on null/short rows; `unescape`
  removed.
- `CoreHfTest.kt`: added the old-Kotlin `firstFile` oracle (11 bodies incl. U+00A0/U+2007/
  U+202F), 512-unit cut and lone-surrogate comparison, flat-row lossless test, digit-only path.
- `HfAuth.kt`: doc comment names the trim set, 512 units and the U+FFFD cut.
- Version: crate 0.3.1 (lib version test), app 1.37.1 / 64; libraries rebuilt.

### 4. Which files and components were affected

`appcore/src/hf.rs`, `appcore/src/bridge.rs`, `appcore/src/lib.rs`, `appcore/Cargo.toml`,
`appcore/Cargo.lock`, `CoreNative.kt`, `HfAuth.kt`, `CoreHfTest.kt`,
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`, `app/build.gradle.kts`, `dist/`,
docs.

### 5. Why the chosen implementation was appropriate

Adding the three characters makes `first_file` match the replaced Kotlin for all Unicode
whitespace that Kotlin trims, and the oracle test now proves parity against the old code in
both directions. The flat `String[]` removes a private escape grammar between Rust and Kotlin
while keeping the same JNI signature (`String[]`). U+FFFD is kept for a cut pair (no broken
surrogate in the app), now documented as a deliberate difference. Doc numbers were replaced by
same-session measurements and the JNI scope is named.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` (19 passed); x86_64 and arm64-v8a libraries rebuilt
with NDK 28.2.13676358, stripped, 21 exports each; Rust bench, `TreeBench.java` and
`CoreBench.java` re-run in one session with checksum comparison; Gradle build 510
`:app:assembleRelease :app:testDebugUnitTest` (log `/tmp/imatest/g1371.log`); emulator
(API 37, x86_64) install over v1.37.0 data, Hardware subtitle, Settings updater before the
release, Datasets Add by ID `Salesforce/wikitext` row count, Hardware after, crash buffer;
GitHub release v1.37.1 with digest check; updater after the release; release body PATCH.

### 7. What the results were

Rust 19 tests passed (5 hf). Build 510: BUILD SUCCESSFUL in 3m 50s, 0 warnings, 138 JVM tests
in 20 classes, 0 failed (`CoreHfTest` 3 tests, including the expanded oracle). Libraries
512,352 B (arm64-v8a) and 569,864 B (x86_64); APK 12,346,365 B
`196253a72a6f1d4f981b5374a471e4d95590aecb3a5d2da77bfafeebab44d7b1`, versionCode 64.
Benchmarks (same session, mean / best): fineweb page 1 org.json 24.73 / 23.28 ms, Rust pure
3.55 / 3.00 ms, JNI 6.41 / 5.43 ms; page 2 21.97 / 18.90, 4.05 / 3.37, 7.70 / 6.52 ms; Trelis
0.09 / 0.08, 0.01 / 0.01, 0.07 / 0.06 ms; checksums equal. Emulator: install Success;
`ima_core 0.3.1 (Rust)`; Storage `PARTLY INTERNAL` 99% (free 508.0 MB of 510.0 MB, 5 files
2.9 MB, 2 files 1.2 MB internal); wikitext 16 distinct rows in 5.2 s; Hardware `Dataset:
Salesforce/wikitext` "1 of 16 files on disk · 603.3 KB of 613.9 MB verified (0%) · not
gated"; updater before `Up to date: v1.37.1 (latest release: v1.37.0). / Last check:
2026-12-26 14:37:27`, after `Up to date: v1.37.1 (latest release: v1.37.1). / Last check:
2026-12-26 14:42:03`; 0 crash lines. Release 498935604 with asset digest `sha256:196253a7…`.

### 8. What remains unresolved

- `CoreNative` keeps all 21 JNI functions and three helper types in one object; splitting the
  Kotlin facades per domain (`CoreHf`, `CoreHash`) is a possible later cleanup, not needed for
  behaviour.
- `org.json` remains for `fetchMeta`, `search`, `DatasetsResults`, `DatasetSummary` and prefs
  JSON (step 3b).
- Not checked on device: gated-access path (no token saved), arm64 device, phone benchmark.
- The JNI benchmark is not ported to Android; host-only numbers remain.

---

## 2026-12-26 — v1.37.0: Rust core step 3a — Hugging Face tree JSON parsing

### 1. What problem or opportunity was identified

The Rust-first roadmap names HF dataset JSON parsing as step 3: the Datasets tab parses
Hugging Face API JSON with `org.json` (tree pages, search, metadata, saved results). The tree
parse is the bulk work (up to 1,000 entries per page, several pages for large datasets) and
two functions were clear candidates: `Datasets.fetchTree` (page rows: path, size, LFS sha256)
and `HfAuth.firstFile` (first file path of a tree page). Step 3 is now split: 3a = tree
parsing (this release), 3b = metadata/search/manifest/prefs JSON later.

### 2. What was investigated

Read `Datasets.fetchTree`, `HfAuth.firstFile` and every org.json use (Datasets.kt,
DatasetSummary.kt, DatasetsResults.kt, HfAuth.kt, DatasetsForm.kt); checked which functions
have host tests as parity oracle (`HfAuthTest.firstFileOfTree`, `DatasetsResultsTest`,
`DatasetSummaryTest`); fetched real tree API pages from huggingface.co for the baseline
(fineweb page 1: 115 directories + 885 files, 299,548 bytes; page 2 via the Link cursor:
1,000 LFS parquet files, 324,739 bytes; Trelis/tiny-shakespeare: 9 files, 881 bytes) and
counted pages for candidate datasets (fineweb > 25 pages; codeparrot/github-code 2 pages,
1,132 files — chosen for the multi-page device check). Checked the cargo cache: serde_json
1.0.154 was present but its serde 1.0.229 is yanked, so a normal (online) resolution was
needed once to pick serde 1.0.230 + serde_json 1.0.157 into `Cargo.lock`.

### 3. What changes were implemented

- `appcore/src/hf.rs`: `TreeFile`, `parse_tree` (same skip/stop/fallback rules as the Kotlin
  loop, org.json `optLong`-like number handling for numbers and numeric strings),
  `first_file` (Kotlin trim set, 512 UTF-16 units), `encode_tree_row` (escaped row text) and
  5 tests.
- Bridge: `nativeParseTree` (String[] of rows), `nativeFirstFile` (String) — 21 functions.
- `CoreNative.kt`: externals, `TreeFile`, fail-safe `parseTree` (decode + skip malformed
  rows), `firstFile`, `unescape`.
- Callers: `Datasets.fetchTree` builds JSON rows from `CoreNative.parseTree(body)`;
  `HfAuth.firstFile` = `CoreNative.firstFile` (unused JSONArray import removed).
- Benchmarks: `tools/TreeBench.java` (org.json baseline, new), `tools/CoreBench.java`
  (`-Dima.tree=`), `appcore/examples/bench.rs` (`IMA_TREE_BENCH=`).
- Version: crate 0.3.0, app 1.37.0 / 63.

### 4. Which files and components were affected

`appcore/src/hf.rs` (new), `appcore/src/lib.rs`, `appcore/src/bridge.rs`,
`appcore/Cargo.toml`, `appcore/Cargo.lock`, `appcore/examples/bench.rs`,
`app/src/main/java/com/iqmax/ima/CoreNative.kt`, `Datasets.kt`, `HfAuth.kt`,
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`, `app/src/test/java/com/iqmax/ima/
CoreHfTest.kt` (new), `app/build.gradle.kts`, `tools/TreeBench.java` (new),
`tools/CoreBench.java`, docs.

### 5. Why the chosen implementation was appropriate

One JNI call per HTTP response (not per row), as the roadmap requires: Kotlin sends the body,
Rust parses it and returns the rows as one `String[]`; Kotlin decodes fields and builds the
JSON objects the rest of the screen already expects. `serde_json` is the standard Rust JSON
parser and was already in the local cargo cache; it adds about 100 KB per ABI. Row text uses a
small explicit escape instead of a second JSON parse in Kotlin. The rules stay those of the
replaced Kotlin loop, and the checksum over parsed rows is equal in the Java baseline, pure
Rust and JNI harness.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` in `appcore/`; both Android libraries rebuilt with
NDK 28.2.13676358, stripped, 21 exports checked with `llvm-nm`; Gradle build 509
`:app:assembleRelease :app:testDebugUnitTest` (log `/tmp/imatest/g1370.log`); host benchmarks
(Rust bench, `TreeBench.java` with org.json 20240303, `CoreBench.java` through JNI) with the
row checksum compared across the three; emulator (API 37, x86_64) install over v1.36.1 data,
Hardware tab, Datasets Add by ID for `Salesforce/wikitext` and `codeparrot/github-code`,
Settings updater before and after the release, crash buffer; GitHub release v1.37.0 with the
APK digest check.

### 7. What the results were

Rust: 19 tests passed on Windows (20 on Unix hosts). Build 509: BUILD SUCCESSFUL in 9m 47s
(the host was under heavy disk load during this build; tests took longer than usual), 0
warnings, 138 JVM tests in 20 classes, 0 failed. Benchmarks (host, mean / best): fineweb page 2
34.27 / 28.96 ms Java → 4.02 / 3.38 ms Rust → 10.11 / 8.46 ms JNI; page 1 31.84 / 29.50 →
3.80 / 3.10 → 10.37 / 7.41 ms; checksums equal (`88933c56…`, `484be455…`). Libraries 514,032 B
(arm64-v8a) and 570,792 B (x86_64); APK 12,348,105 B `bc3608f3…6df98`, versionCode 63.
Emulator: `ima_core 0.3.0 (Rust)`; wikitext 16 rows with `[git]` and `[LFS sha256]` sizes;
codeparrot/github-code loaded in 5.1 s with 1,132 files over 2 pages (Hardware "0 of 1132
files on disk · 0 B of 301.72 GB verified (0%)"); updater before `Up to date: v1.37.0 (latest
release: v1.36.1)`, after `Up to date: v1.37.0 (latest release: v1.37.0)`; 0 crash lines.
Release 498905546 with asset digest `sha256:bc3608f3…`.

### 8. What remains unresolved

- `org.json` remains for `fetchMeta` card metadata (configs/splits/configFiles), `search`
  (`Datasets.search`), `DatasetsResults`, `DatasetSummary` and prefs JSON — step 3b.
- The gated-access path (`HfAuth.checkAccess` → `firstFile`) was not triggered on the
  emulator (no token saved); it is covered by `CoreHfTest`/`HfAuthTest`.
- `HuggingFaceFW/fineweb` Inspect did not finish within a 117 s emulator wait (its tree has
  more than 25 pages; the fetch loop stops at 20 pages) — pre-existing behaviour, not a crash.
- `serde_json` adds about 100 KB per ABI; a hand-written parser was rejected as error-prone.
- No phone benchmark and no arm64 device run, as before.

---

## 2026-12-26 — v1.36.1: audit fixes for Rust core step 2

### 1. What problem or opportunity was identified

The audit of v1.36.0 found no functional bug in the hashing or manifest rules, but named
factual errors and weak spots: a false statement in four documents ("`MessageDigest` remains
only in `StreamIdentity.hash(InputStream)`" — `Update.kt` still hashes the APK), a README
claim that all 135 JVM tests call through JNI, a Rust manifest cap constant checked only by a
tautological test while Kotlin kept its own copy of the rule, a manifest test that claimed to
test the UTF-16 cut but used ASCII, a Unix fd test that did not check that the descriptor was
closed, a stale "256 KiB read" comment, and `CoreNative.verifyManifest` without the fail-safe
guard that `fileHash` has. `Update.kt` was also missing from the component inventory.

### 2. What was investigated

Re-read `appcore/src/hash.rs`, the bridge and `CoreNative.kt`, the four migrated Kotlin
callers plus every remaining `MessageDigest` use (`StreamIdentity.hash(InputStream)` and
`Update.kt` lines 213 and 363), the Kotlin cap check in `CheckpointStore.verifyManifest`
(message `manifest.sha256 is too large`), and the related claims in README, CHANGELOG,
RUST_MIGRATION, ARCHITECTURE, PROJECT_STATUS, TESTING and FEATURES. The audit's proposals were
weighed: moving the checkpoint rules into a separate module and adding an engine-produced
golden manifest were judged churn/not available in this step; moving `Update.kt` hashing was
rejected for now because the APK hash guards the updater and the path cannot be triggered on
the emulator without a newer release.

### 3. What changes were implemented

- `verify_manifest` now rejects text longer than 64 KiB first, with the Kotlin message;
  `CheckpointStore` keeps its own check as the first line of defence.
- `CoreNative.verifyManifest` wraps the native call in `runCatching` and turns a null or
  broken result into an error text.
- Tests: cap boundary (65,537 / 65,536 bytes), emoji bad line (60 UTF-16 code units, cut
  surrogate pair → U+FFFD), non-ASCII name, fd-closed check via `/proc/self/fd`, corrected
  comments and doc lines; `CoreHashTest` repeats the cap and UTF-16 cases through JNI.
- Core version 0.2.1 (`Cargo.toml`, `Cargo.lock`, lib version test, `CoreNative.kt` doc):
  behaviour changed (new rejection path), so the library version moves like v1.35.1 did.
- Docs: corrected all findings, added `Update.kt` to the inventory as a step-3 candidate,
  documented the new error text for unreadable listed files, updated counts, sizes and the
  benchmark-free audit record.

### 4. Which files and components were affected

`appcore/src/hash.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`, `appcore/src/lib.rs`
(version test), `app/src/main/java/com/iqmax/ima/CoreNative.kt`,
`app/src/test/java/com/iqmax/ima/CoreHashTest.kt`, `app/build.gradle.kts` (1.36.1 / 62),
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`, `README.md`, `docs/*`.

### 5. Why the chosen implementation was appropriate

The changes are small and local: the cap rule now lives where the manifest is checked, the
Kotlin wrapper can no longer turn a broken native result into "valid", and the tests pin the
behaviour the audit could not confirm. Keeping `hash.rs` as one module avoids restructuring a
module that just passed parity review; the update hash stays in Kotlin until the updater path
can be tested end to end.

### 6. What tests or checks were performed

`cargo test --release --offline --locked` in `appcore/`; rebuild of both Android libraries
with NDK 28.2.13676358 (aarch64 with NDK clang and llvm-ar), `llvm-strip`, `llvm-objdump`
(56 SHA-256 instructions in arm64), `llvm-nm` (19 exports); Gradle build 508
`:app:assembleRelease :app:testDebugUnitTest` (log `/tmp/imatest/g1361.log`); `apksigner`
certificate check; emulator (API 37, x86_64) install over v1.36.0 data, Hardware tab,
Datasets SAF re-download of the wikitext parquet, Settings updater check before and after
the release, crash buffer; GitHub release v1.36.1 with the APK digest check.

### 7. What the results were

Rust: 14 passed on Windows (15 exist on Unix hosts). Build 508: BUILD SUCCESSFUL in 4m 13s,
0 warnings, 135 JVM tests in 19 classes, 0 failed. Libraries 416,728 B (arm64-v8a) and
458,224 B (x86_64); APK 12,239,889 B, SHA-256
`11f39267f330184dd3e3f0699051c897403737c687d71cc924c56c21e59e864b`, versionCode 62, same
certificate. Emulator: subtitle `ima_core 0.2.1 (Rust).`; "Download finished: 1/1 files
verified → microSD (SDCARD)." for the 603.3 KB LFS parquet; manifest 5 verified files ·
2.9 MB · 0 duplicates; updater before `Up to date: v1.36.1 (latest release: v1.36.0)`,
after `Up to date: v1.36.1 (latest release: v1.36.1)`; 0 crash lines. Release 498875001 with
asset digest `sha256:11f39267…`.

### 8. What remains unresolved

- The cap and UTF-16 rules were not driven through a checkpoint zip import on the emulator
  (the folder check runs in Rust and host JNI tests).
- `Update.kt` still hashes the APK with `MessageDigest`; it is a step-3 candidate that needs
  an update path test.
- `hash.rs` still holds both hashing and the checkpoint manifest rules; splitting them is an
  optional refactor.
- The audit would also like an engine-produced golden manifest; the engine host harness was
  not extended in this pass.
- No phone benchmark and no arm64 device run, as before.

---

## 2026-12-26 — v1.36.0: Rust migration step 2 — streaming SHA-256 and checkpoint manifest verification

### 1. What problem or opportunity was identified

The Rust-first plan (`docs/RUST_MIGRATION.md`) names step 2 as the first module with a real
workload: the Kotlin app computed SHA-256 with `MessageDigest` in three places (`Datasets.sha256File`,
the SAF verify loop of `Datasets.download`, and the per-file loop of
`CheckpointStore.verifyManifest`), and `StreamIdentity.hash(File)` hashed token stream files.
These are MB-to-GB files, so the work per JNI call is large and a speed difference can be
measured — unlike the System checks rows of step 1.

### 2. What was investigated

Where hashing happens (four call sites; the SAF case only had an `InputStream`, no path); the
rules of the checkpoint manifest check and the engine's `Model::loadCheckpoint` it mirrors (line
format, `take(60)`, plain-name rule, blob sizes, `IMAEIDX1` magic, `state.json` non-empty);
whether `sha2` 0.10.9 (already used by the tokenizer, in the local cargo cache) has an aarch64
hardware path (only with the `asm`/`asm-aarch64` feature, which pulls `sha2-asm`; the built-in
x86_64 SHA-NI path needs no C compiler); that a SAF document can be hashed without copying if
Kotlin detaches a file descriptor (`openFileDescriptor(uri, "r").detachFd()`), the writing path
already relies on `openFileDescriptor` for the same provider; the buffer size (sweep 64 KiB to
1 MiB, no measurable difference).

### 3. What changes were implemented

* Baseline first: `tools/HashBench.java` (Java `MessageDigest` SHA-256, 64 KiB buffer,
  `"%02x".format` hex — the replaced code) run on a generated 64 MiB file: 124–134 ms
  (500–542 MB/s).
* Rust core `ima_core` 0.2.0, new `appcore/src/hash.rs`: `sha256_bytes`, `sha256_reader` (64 KiB
  buffer, `Interrupted` retry), `sha256_file`, `sha256_fd` (Unix; takes ownership and closes the
  descriptor), `verify_manifest(dir, text)` with the Kotlin messages; 7 new Rust tests.
* JNI: `nativeSha256File`, `nativeSha256Fd`, `nativeVerifyManifest` (19 functions in total;
  hash results as `String[3]`: hex, bytes, error). `CoreNative.kt`: `FileHash`, fail-safe
  `fileHash`, `sha256File`, `sha256Fd`, `verifyManifest`.
* Kotlin: `Datasets.sha256File` and the SAF verify step (`hashDocument`) call Rust;
  `CheckpointStore.verifyManifest` keeps the 64 KB cap and manifest read and throws `BadArchive`
  with the Rust message (dead `HEX64_RE`, `BLOB_SIZES` removed); `StreamIdentity.hash(File)`
  uses `CoreNative.sha256File`; `MessageDigest` remains only in `StreamIdentity.hash(InputStream)`.
* aarch64 hardware SHA-256: `[target.'cfg(target_arch = "aarch64")'.dependencies] sha2 = { version
  = "0.10", features = ["asm-aarch64"] }` in `appcore/Cargo.toml`; host and x86_64 builds stay on
  the built-in SHA-NI backend with no C compiler. The aarch64 Android build needs
  `CC_aarch64_linux_android` and `AR_aarch64_linux_android` (NDK clang, `llvm-ar`), documented
  in `docs/RUST_MIGRATION.md`.
* `tools/CoreBench.java`: fixed the call to `nativeWithResult` (6 arguments since v1.35.0; 7
  since v1.35.1 added the base level — the committed harness had not compiled since then) and
  added the step 2 benchmarks.
* New host JVM test `CoreHashTest` (3 tests). Version 1.36.0, versionCode 61.

### 4. Which files and components were affected

`appcore/src/hash.rs` (new), `appcore/src/lib.rs` (module declaration, docs, version test),
`appcore/src/bridge.rs`, `appcore/examples/bench.rs`, `appcore/Cargo.toml`, `appcore/Cargo.lock`;
`app/src/main/java/com/iqmax/ima/CoreNative.kt`, `Datasets.kt`, `CheckpointStore.kt`,
`StreamIdentity.kt`; `app/src/test/java/com/iqmax/ima/CoreHashTest.kt` (new);
`app/build.gradle.kts` (version); `app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`;
`tools/HashBench.java` (new), `tools/CoreBench.java`; `dist/IMA-Trainer-1.36.0.apk`.

### 5. Why the chosen implementation was appropriate

One file read per call, one JNI call per file, no copying for SAF documents, and the manifest
rules stay in one place with the same messages (the error text is user-visible). The baseline
was recorded before the port on the same file, and the crates are pinned in `Cargo.lock`.
Enabling the SHA-2 extension backend only for aarch64 keeps the host build free of a C
compiler while giving the phone target the hardware path when the CPU has it. `String[3]`
keeps the JNI surface plain (no exceptions through JNI, no JSON).

### 6. What tests or checks were performed

`cargo test --release --locked` in `appcore/` (14 passed); Android libraries built for both
ABIs and checked with `llvm-objdump` (SHA-256 instructions present in both); host benchmarks:
Java baseline 124–134 ms, Rust 85–96 ms, JNI 90.0 ms, `verify_manifest` 88.2–93.2 ms (SHA-256
`a27199…` equal in all three); build 507 (`:app:assembleRelease :app:testDebugUnitTest`): 3m
55s, 0 warnings, 135 JVM tests in 19 classes, 0 failed, APK 12,239,749 bytes SHA-256
`7f148360…`; emulator API 37 x86_64: subtitle `ima_core 0.2.0 (Rust)`, rows as before, a
603.3 KB LFS file (`Salesforce/wikitext` `wikitext-2-v1/validation-00000-of-00001.parquet`)
downloaded to the microSD SAF folder and verified against its Hugging Face SHA-256 by the Rust
descriptor hash, manifest 5 verified files, 0 crash lines, updater `Up to date: v1.36.0
(latest release: v1.36.0)`.

### 7. What remains unresolved

No phone benchmark; the ARM64 hardware SHA-2 backend and the ARM64 software fallback were not
run; checkpoint archive import through the UI was not exercised on the emulator; a valid
Hugging Face token on the device is still untested; steps 3–5 of the migration (HF JSON
parsing, pure form modules, C++ engine module evaluation) are planned, not done.

---

## 2026-12-26 — v1.35.1: audit fixes for the Rust core step 1

**Problem (audit of v1.35.0).** The audit found: the JNI bridge rebuilt the row with
`level = OK` in `nativeWithResult`, so a VALID result on a WARN/BAD/INFO base row would lose
its level (latent parity defect); `mask_token` counted Unicode characters while Kotlin
counted UTF-16 code units; `SystemChecks.check` trusted the decimal strings and could throw
on a bad level ordinal; four Kotlin title constants were dead; `buildCoreHost` forced
`--offline` (fails on a fresh clone without a cargo cache) and decided the native-access flag
from the Gradle JVM without saying why; the JNI benchmark harness was not in the repository
and the boundary-cost claim (4–7 µs) did not match the recorded numbers (4.0–8.4 µs); and the
next migration step was another formatter instead of work with a measurable workload.

**Changes.** `CoreNative.nativeWithResult(title, chip, detail, percent, level, status, text)`
and `Level::from_ordinal` (0 OK, 1 WARN, 2 BAD, 3 INFO, other → INFO); a VALID result keeps
chip, percent and level, failed results still turn the row to WARN with percent 0; Rust tests
for WARN/BAD/INFO bases and `Level::from_ordinal`, Kotlin level assertions added to
`tokenRowAndResult`. `mask_token` over UTF-16 code units with an emoji test. `SystemChecks.check`
parses percent and level fail-safe. Dead constants `STORAGE_TITLE`, `TOKEN_TITLE`, `CPU_TITLE`,
`RAM_TITLE` removed. `buildCoreHost` uses `cargo build --release --locked --lib`; native-access
comment explains the Gradle-JVM assumption. `tools/CoreBench.java` committed. Docs: boundary
cost 4–8 µs and roadmap step 2 reordered to dataset data processing (manifest scan/verify +
SHA-256 hashing with the Kotlin baseline recorded first). `ima_core` 0.1.1; `libima_core.so`
rebuilt (arm64-v8a 373,336 B, x86_64 408,720 B).

**Files.** Changed `appcore/Cargo.toml`, `appcore/Cargo.lock`, `appcore/src/lib.rs`,
`appcore/src/bridge.rs`, `app/src/main/java/com/iqmax/ima/CoreNative.kt`,
`app/src/main/java/com/iqmax/ima/SystemChecks.kt`,
`app/src/test/java/com/iqmax/ima/SystemChecksTest.kt`, `app/build.gradle.kts`,
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`; new `tools/CoreBench.java`; docs
(`RUST_MIGRATION`, `CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`,
`DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.35.1.apk` (old
`dist/IMA-Trainer-1.35.0.apk` removed).

**Checks.** `cargo test --release` 7 passed. Build 506: BUILD SUCCESSFUL in 3m 24s, 0
warnings, 132 JVM tests in 18 classes 0 failed (SystemChecksTest through the host Rust
library built by `cargo build --release --locked --lib`), `cargo test` 7 passed; APK
12,193,737 bytes, SHA-256
`a9dbda6406bf60d6c5192549ee155898f12236780f9a2f2054f580793d3e023e`, versionCode 60.
Emulator API 37 x86_64, build 506 over v1.35.0 data, crash buffer cleared: System checks
subtitle "Computed by the Rust core: ima_core 0.1.1 (Rust)."; Storage target `PARTLY
INTERNAL` 99%; Dataset `Dataset: Trelis/tiny-shakespeare` `99%` not gated; token `NOT SET`;
RAM "used 1.82 GB of 3.82 GB · available 2.00 GB"; dummy token `hf_invalidtoken123` → Save
token → `SET` → `Test token` → chip `REJECTED` ("Token rejected (HTTP 401). …"); Clear token
→ `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.1 (latest release: v1.35.0). / Last check: 2026-12-26 12:00:16`, after
publish 2026-12-26 12:01:45 still `latest release: v1.35.0` (endpoint lag), then `Up to date: v1.35.1 (latest release: v1.35.1). / Last check: 2026-12-26 12:03:24`.

**Open.** Benchmarks are host-only; arm64 library not run on a device; no physical phone; a
valid token / accepted terms on the device (host-tested only); step 2 of the roadmap (dataset
manifest scan/verify + SHA-256 with a Kotlin baseline) is next.

---

## 2026-12-26 — v1.35.0: Rust-first migration step 1 (Rust core crate, System checks in Rust)

**Request.** Move IMA Trainer gradually to a Rust-first architecture: core logic in Rust (data
processing, tokenization, dataset management, training orchestration, binary model operations,
numerical work, performance-critical paths), Kotlin only where Android needs it (UI, lifecycle,
permissions, platform APIs), JNI to connect them; evaluate C++ engine components one by one with
measurable benefits; keep functionality, Android 10, ARM64, data formats and JNI interfaces;
benchmark instead of assuming Rust is faster; commit and document every step.

**Evaluation.** New `docs/RUST_MIGRATION.md`: inventory with sizes (Kotlin app 43 files 8,617
lines; Kotlin host tests 18 files 2,253 lines; Rust tokenizer 1,254 lines; C++ engine 9 sources
+ 7 headers 5,388 lines), criteria for moving code to Rust, per-component decisions (UI and
Android glue stay Kotlin; tokenizer already Rust; pure parsing/forms = step 2; HF dataset
parsing = step 3; manifest hashing = step 4; C++ engine: `spec.cpp` and `checkpoint.cpp` are
candidates for step 5 only with cheap golden parity, numerical kernels stay C++ until
bit-exact parity and phone benchmarks exist), compatibility and rollback.

**Changes (step 1).** New crate `appcore/` (package `ima_core` 0.1.0, cdylib + rlib, `jni`
0.21 only): `src/lib.rs` — the System checks functions in pure Rust (`fmt_fixed` with
Java-compatible half-up rounding, `fmt_bytes`, `percent_of`, `bar`, `mask_token`, `gated`,
`gated_note`, `storage`, `dataset`, `token`, `token_testing`, `with_result`, `gpu_no_data`,
`vulkan`, `opencl`, `cpu`, `ram`, `Check::fields`, `version`), 7 host unit tests;
`src/bridge.rs` — 16 JNI exports for `com.iqmax.ima.CoreNative` (`Check` as `String[5]`);
`examples/bench.rs` — host benchmark. Kotlin: new `CoreNative.kt` (loads `ima_core` from the
APK or, for host JVM tests, the host build via `-Dima.core.dir`); `SystemChecks.kt` is now a
101-line wrapper with the same API (the former 157-line Kotlin implementation moved to Rust);
`HardwareScreen` card subtitle shows "Computed by the Rust core: ima_core 0.1.0 (Rust).";
`app/build.gradle.kts` adds `buildCoreHost` (`cargo build --release --offline --lib`) and sets
`ima.core.dir` for `testDebugUnitTest`, plus `--enable-native-access=ALL-UNNAMED` on Java 24+
to keep the test log clean; version 1.35.0, versionCode 59. Android `libima_core.so` built
with NDK 28.2.13676358 clang wrappers for `aarch64-linux-android` and `x86_64-linux-android`
(Android 29), stripped: 372,872 B / 408,112 B.

**Why.** A first small, reversible step that establishes the Rust core crate, the JNI
convention, the host test path (the existing JUnit tests now test Rust code through JNI), the
Android library build and the measurement practice — before larger modules move.

**Benchmarks (host only: Windows x86_64, Rust 1.100.1 release, JDK 25).** Pure Rust (1M
iterations): card refresh 7,937 ns (storage 2,089, dataset 1,570, token 1,179, withResult
1,256, Vulkan 250, OpenCL 207, CPU 745, RAM 1,167). Through JNI from Java (100k iterations):
card refresh 47,505 ns; JNI boundary ~4–7 µs per call that passes strings or returns a
`String[]` (storage row 9,189 ns, dataset 7,380 ns, token 9,588 ns, `maskToken` 3,009 ns);
`percentOf` 65 ns and `bar` 90 ns show the primitive call cost (~60 ns). The old Kotlin code
formatted the same strings with `String.format` in thousands of ns per row. Result: this step
is not a speed win; both cards are far below the 1.5 s tick. Rule for later steps: batch real
work per JNI call, pass large data as buffers, and benchmark both versions on the same
workload before switching.

**Files.** New `appcore/Cargo.toml`, `appcore/Cargo.lock`, `appcore/src/lib.rs`,
`appcore/src/bridge.rs`, `appcore/examples/bench.rs`; new
`app/src/main/java/com/iqmax/ima/CoreNative.kt`; new
`app/src/main/jniLibs/{arm64-v8a,x86_64}/libima_core.so`; changed `SystemChecks.kt`,
`HardwareScreen.kt`, `app/build.gradle.kts`, `.gitignore` (`appcore/target/`); new
`docs/RUST_MIGRATION.md`; docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`,
`TESTING`, `DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.35.0.apk` (old
`dist/IMA-Trainer-1.34.1.apk` removed).

**Checks.** `cargo test --release` 7 passed; Android cross builds for both ABIs ok. Build 505:
(a) 4m 2s, 132 tests, one Gradle deprecation warning; (b) 2m 10s; (c) 2m 57s subtitle
wording; (d, final) 2m 30s, BUILD SUCCESSFUL, 0 warnings, 132 JVM tests in 18 classes 0
failed (SystemChecksTest through the host Rust library), `cargo test` 7 passed; APK
12,193,217 bytes, SHA-256
`4847b62c7e40e8f36446b2917ee0c14b96bcd833f6aaee710be5f8076786ae98`, versionCode 59. Emulator
API 37 x86_64, build 505 over v1.34.1 data, crash buffer cleared: System checks subtitle
"Computed by the Rust core: ima_core 0.1.0 (Rust)."; Storage target `PARTLY INTERNAL` 99%;
Dataset `Dataset: Trelis/tiny-shakespeare` `99%` not gated; token `NOT SET`; Vulkan `PROBE
ONLY`; OpenCL `NO LOADER`; `App CPU`; RAM `46%`; dummy token `hf_invalidtoken123` → Save
token → `SET` → `Test token` → chip `REJECTED` ("Token rejected (HTTP 401). …"); Clear token
→ `NOT SET`; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.35.0 (latest release: v1.34.1). / Last check: 2026-12-26 11:44:52`, after
publish 2026-12-26 11:46:51 still `latest release: v1.34.1` (endpoint lag), then `Up to date: v1.35.0 (latest release: v1.35.0). / Last check: 2026-12-26 11:48:35`.

**Open.** Benchmarks are host-only; the arm64 library was built but not run on a device; no
physical phone; steps 2–5 of `docs/RUST_MIGRATION.md` are planned, not done; the C++ engine is
unchanged.

---

## 2026-12-26 — v1.34.1: audit fixes for the System checks card

**Problem (audit of v1.34.0).** The audit found: the gated-dataset claim was never tested on
the device (only Trelis, not gated, was inspected) and `Test token` checked only whoami-v2, so
a token without access to a gated dataset still showed the green `SET` chip; the storage row
said `MICROSD` although verified files can live in internal app storage; chips were chosen by
matching English text prefixes; the first CPU window after returning to the tab could be
wrong; a token test result could paint over a cleared token; and the v1.34.0 notes that said
the native 120 ms sampler failed because of the `/proc/stat` block were not proven.

**Changes.**
- `HfAuth`: typed `Status` (`VALID`, `REJECTED`, `NO_ACCESS`, `NOT_CHECKED`) and
  `Result(status, text)`; `check(token)` no longer takes a `Context`; new `checkAccess(token,
  id, sha)`: top-level tree → first file (`firstFile`) → one-byte ranged
  `resolve/<rev>/<file>` request with no redirects (`get(..., ranged, follow)`);
  `accessResponse(code)`: 200/206/301/302/303/307/308 = access, 401/403 = no access, other =
  not checked.
- `DatasetSummary`: `Meta` (id, gated, sha) saved in `datasets_meta_json` by
  `DatasetsScreen.renderMeta`; `Stored(files, bytes, appFiles, appBytes)` splits verified
  manifest bytes by the manifest `storage` field (`saf` / `app`); `verifiedIn`/`allVerified`
  return `Stored`.
- `SystemChecks`: title constants; `storage` takes `appFiles`/`appBytes` and returns
  `PARTLY INTERNAL` / `IN INTERNAL` when internal files exist under a microSD target;
  `token(token, gatedId, gated)` adds "Inspected dataset <id>: <gated>. Test token checks
  whether the token can open it."; `tokenTesting(c)`; `withResult(c, HfAuth.Result)` switches
  on the status; `gated()`; CPU row is `App CPU` with "N% of one core since the last refresh
  (Android 8+ blocks whole-device CPU load for apps)".
- `CpuSampler.MAX_WINDOW_MS` 4000 (window over 4 s → -1, row `SAMPLING` until the next tick).
- `HardwareScreen`: test result kept only when the saved token is still the tested token;
  `checkAccess` when the inspected dataset is gated; `showTokenRow`, `showGpuNoData`;
  telemetry text "device CPU load unavailable …".
- Tests: `HfAuthTest` 4, `DatasetSummaryTest` 3, `SystemChecksTest` 6, `CpuSamplerTest` 2.
- Docs: reworded the v1.34.0 native 120 ms sampler claim in `TESTING` and `DEVELOPMENT_LOG`.

**Files.** Changed `app/src/main/java/com/iqmax/ima/{HfAuth,DatasetSummary,SystemChecks,
CpuSampler,HardwareScreen,DatasetsScreen}.kt`, `app/build.gradle.kts` (1.34.1, versionCode
58); tests `HfAuthTest.kt`, `DatasetSummaryTest.kt`, `SystemChecksTest.kt`,
`CpuSamplerTest.kt`; docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`,
`TESTING`, `DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.34.1.apk` (old
`dist/IMA-Trainer-1.34.0.apk` removed).

**Why.** The card must only claim what it measured: a token that cannot open the gated
dataset it names must show `NO ACCESS`, files that sit in internal storage must not be
reported as on the microSD card, and each chip must come from a typed state, not from UI
text.

**Checks.** Build 504: first run 3m 26s failed one new test expectation only
(`storageTargets`, permission-lost case with internal files in the test data); rerun BUILD
SUCCESSFUL in 1m 9s, 0 warnings, 132 host tests in 18 classes (117 + `SystemChecksTest` 6 +
`HfAuthTest` 4 + `DatasetSummaryTest` 3 + `CpuSamplerTest` 2), 0 failed; APK 11,818,876
bytes, SHA-256 `366a9cf6b689e13f32498d2772913855ee299c9073aa329ef650c28a5d40a03c`, versionCode
58; packaged libs unchanged. Emulator API 37 x86_64, build 504 over v1.34.0 data, crash
buffer cleared: Storage target `PARTLY INTERNAL` 99% ("microSD card: microSD (SDCARD) · free
508.6 MB of 510.0 MB (99% free) · stored datasets: 4 file(s) · 2.3 MB · 2 file(s) · 1.2 MB
are in internal app storage (download them again to move them to the microSD card)"); Dataset
`Dataset: Trelis/tiny-shakespeare` `99%` not gated; token `NOT SET`; `App CPU` `8%` / `7%`;
RAM `47%`; Datasets → Add by ID `lmsys/lmsys-chat-1m` → "Gated: auto", 8 files (1.39 GB);
Hardware: Dataset `Dataset: lmsys/lmsys-chat-1m` `0%` ("0 of 8 files on disk · 0 B of 1.39 GB
verified (0%) · gated: auto (a token may be needed)"), token row adds "Inspected dataset
lmsys/lmsys-chat-1m: gated: auto (a token may be needed). Test token checks whether the token
can open it."; dummy token `hf_invalidtoken123` → Save token → `SET` → `Test token` → chip
`NO ACCESS`, bar empty, detail adds "Access to the gated dataset: no access (HTTP 401). The
token is invalid, or this account has not accepted the dataset's terms. Check the token, and
accept the terms on the dataset's huggingface.co page."; Clear token → `NOT SET`; Datasets →
Add by ID `Trelis/tiny-shakespeare`, tick `.gitignore` → `Selected: 1 files · 8 B`, search
field back to `fineweb`; Hardware: Dataset Trelis `99%` not gated, token `NOT SET` without
the gated line; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.34.1 (latest release: v1.34.0). / Last check: 2026-12-26 11:15:04`, after
publish 2026-12-26 11:17:06 still `latest release: v1.34.0` (endpoint lag), then `Up to date: v1.34.1 (latest release: v1.34.1). / Last check: 2026-12-26 11:17:49`.

**Open.** A valid Hugging Face token with accepted terms (the HTTP 200/307 access path is
host-tested only; the device run proved the 401 NO ACCESS path), GPU compute backends, the
free-space and dataset bars on a full microSD card, a permission-lost storage folder on the
device, whole-device CPU load (not available to apps since Android 8); arm64 library not run;
no physical phone.

---

## 2026-12-26 — v1.34.0: Hardware tab System checks card with percentage bars

**Opportunity (user request).** The user asked for a way to check several things in one place,
with percentage bars in a nice UI: which dataset is stored and what percentage of all its files
that is; whether a gated dataset works and where to put the Hugging Face token for it; whether
the external microSD card is the storage target; whether the Vulkan GPU is initialized; and
CPU / GPU / RAM progress.

**Changes.** New "System checks" card at the top of the Hardware tab (`HardwareScreen`), seven
rows with a title, a status chip, a detail line and a percent bar, refreshed on the screen tick
(about 1.5 s):
- Storage target (`MICROSD` / `NOT MICROSD` / `INTERNAL` / `PERMISSION`): from `Storage.usage`
  (new field `targetOk`), free percent bar, stored dataset files and bytes.
- Dataset: the last inspected dataset (new `DatasetSummary`, saved by `DatasetsScreen` after each
  successful listing: id, file count, total bytes, gated flag; no file names) against the
  verified manifest bytes; bar = verified ÷ all bytes; gated flag in the detail.
- Hugging Face token: `NOT SET` with the exact place (Settings → Hugging Face access → field
  `hf_…` → Save token); `SET` with the masked token. New `HfAuth` (`Test token` button, whoami-v2
  with the saved token): valid keeps `SET`; 401 → `REJECTED`, 403 → `NO ACCESS`, network error
  → `NOT CHECKED` (warn, empty bar).
- Vulkan GPU: stages loader (33) / devices (66) / compute backend (100); `PROBE ONLY` 66% on the
  emulator, full device name.
- OpenCL GPU: stages loader (25) / device (50) / kernel build (75) / kernel correct (100).
- CPU load: new `CpuSampler`, app process CPU percent of one core since the last refresh.
- RAM: used percent bar and available bytes from native telemetry.
New pure helper `SystemChecks` holds all row texts and numbers; the Live telemetry CPU line now
says "unavailable (Android 8+ blocks /proc/stat for apps)".

**Investigation.** The first device run showed CPU load stuck on "SAMPLING". The native
telemetry sampler takes its two samples only 120 ms apart; its own failure cause was not
isolated, and that window alone can explain it. A first Kotlin sampler on `/proc/stat` (1.5 s
window) read nothing either: Android 8 (Oreo) blocks `/proc/stat` for apps with SELinux
(`dontaudit untrusted_app_all proc_stat:file read`, issue 37140047), which also hides the
denial from logcat, so no normal app can read whole-device CPU load. The app's own CPU time (`Process.getElapsedCpuTime()`) is
available on every version; the card now shows that and says so in the detail line.

**Files.** New `app/src/main/java/com/iqmax/ima/SystemChecks.kt`, `HfAuth.kt`,
`DatasetSummary.kt`, `CpuSampler.kt`; changed `HardwareScreen.kt`, `DatasetsScreen.kt`,
`Storage.kt`, `app/build.gradle.kts` (1.34.0, versionCode 57); new tests `SystemChecksTest.kt`,
`HfAuthTest.kt`, `DatasetSummaryTest.kt`, `CpuSamplerTest.kt`; docs (`CHANGELOG`, `FEATURES`,
`ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`, `DEVELOPMENT_LOG`), `README.md`,
`dist/IMA-Trainer-1.34.0.apk` (and the old `dist/IMA-Trainer-1.33.1.apk` removed).

**Why.** One honest place that answers "is storage on the microSD card, how much of the dataset
is on disk, does the token work, is the GPU initialized, how busy are CPU and RAM" with simple
bars; every value is read on the device at runtime, and where Android does not allow a reading
(whole-device CPU load, GPU compute in v1) the card says so instead of inventing a number.

**Checks.** Build 503 (final): BUILD SUCCESSFUL in 2m 58s, 0 warnings, 129 host tests in 18
classes (117 + `SystemChecksTest` 6 + `HfAuthTest` 2 + `DatasetSummaryTest` 2 +
`CpuSamplerTest` 2), 0 failed; APK 11,808,172 bytes, SHA-256
`e862274fa0b9c4b5d21197a4afeed04408b9c8cee14ec0d53973dac9b938f709`, versionCode 57; packaged
libs unchanged. Earlier builds of this version: 3m 47s (127 tests), 3m 11s and 2m 53s (129
tests) after the emulator runs changed the Vulkan name cut, the CPU source and the REJECTED
chip. Emulator API 37 x86_64, final build over v1.33.1 data, crash buffer cleared: Storage
target `MICROSD` 99% ("microSD card: microSD (SDCARD) · free 508.6 MB of 510.0 MB (99% free) ·
stored datasets: 4 file(s) · 2.3 MB"); Dataset `Dataset: Trelis/tiny-shakespeare` `99%` ("4 of
9 files on disk · 2.3 MB of 2.4 MB verified (99%) · not gated"); Hugging Face token `NOT SET`
with instructions; Vulkan GPU `PROBE ONLY` ("Vulkan loader: yes · devices: 1 · Goldfish
GFXStream (SwiftShader Device (LLVM 10.0.0)) · compute backend: no (probe only in v1; training
and inference run on the CPU backend)."); OpenCL GPU `NO LOADER`; CPU load `5%` / `8%` ("App
CPU: 8% of one core since the last refresh (Android 8+ blocks whole-device CPU load for
apps)."); RAM `45%` / `46%`; Datasets tab re-inspected Trelis → `Loaded 9 files…`, back to
Hardware → the Dataset row above; Settings → dummy token `hf_invalidtoken123` → Save token →
row `SET` ("Saved token hf_inva…n123 …"); `Test token` → chip `REJECTED`, bar empty, detail
adds "Token rejected (HTTP 401). Check the token, or make a new read token on
huggingface.co/settings/tokens."; Clear token → `NOT SET`; 0 `iqmax` lines in `logcat -b
crash`; updater before `Up to date: v1.34.0 (latest release: v1.33.1). / Last check: 2026-12-26 10:53:08`, after publish 2026-12-26 10:54:12 still `latest release:
v1.33.1` (endpoint lag), then `Up to date: v1.34.0 (latest release: v1.34.0). / Last check: 2026-12-26 10:54:40`.

**Open.** A valid Hugging Face token (device check used a dummy token only; HTTP 200 parsing
is host-tested only), a gated dataset with access and its gated note on the device, GPU
compute backends (emulator has no OpenCL; Vulkan is probe only), the free-space and dataset
bars on a full microSD card, a permission-lost storage folder on the device, whole-device CPU
load (not available to apps since Android 8); arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.33.1: audit fixes for the Datasets download batch

**Problem (found by the v1.33.0 audit).** (1) The one-batch rule lived in the screen (the same
`DatasetsDownloads.running` check in `startDownload()` and `beginDownload()`), not in the
object that owns the state, so any other caller of `begin()` could start a second worker on
the same `.part` files. (2) The download worker captured `act`, so an activity recreation
during a batch kept the destroyed activity alive for the rest of the batch. (3) `TESTING`
said `117 tests (13 + DownloadTextTest 2)` — wrong arithmetic. (4) The docs did not state
what happens if the process dies during a batch or the storage folder is changed mid-batch.

**Changes.** `DatasetsDownloads.begin(text)` returns `Boolean` (false while `running`; the
check lives in the owner). `beginDownload()` calls it after the validations and toasts
`A download is already running` on false (the earlier duplicate check there is gone);
`startDownload()` keeps an early `running` check only to avoid the folder dialog. The worker
now calls `Datasets.download(app, …)` with `val app = act.applicationContext`. Docs: TESTING
arithmetic fixed; `PROJECT_STATUS`, `FEATURES`, `ARCHITECTURE` and the release notes state
the process-death behavior (worker dies; next `Download selected` resumes from the `.part`
file), the storage-folder change mid-batch (remaining files read the new folder; the batch
line keeps the target named at the start) and the short end-of-batch gap (one harmless busy
toast possible).

**Files.** `app/src/main/java/com/iqmax/ima/DatasetsDownloads.kt`, `DatasetsScreen.kt`,
`app/build.gradle.kts` (1.33.1, versionCode 56), docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`,
`PROJECT_STATUS`, `TESTING`, `DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.33.1.apk`.

**Why.** A guard belongs to the owner of the flag it tests; the screen only reports the
refusal. The application context is the right lifetime for a process-wide worker. The behavior
notes make the documented limits match the code.

**Checks.** Build 502: BUILD SUCCESSFUL in 3m 34s, 0 warnings, 117 host tests (14 classes), 0
failed; APK 11,781,960 bytes, SHA-256
`bbdf9a3e97aef6e732a6582a89b7fea57a838f90929d57b2b32fd97bc09ca8ff`, versionCode 56, packaged
libs unchanged. Emulator API 37 x86_64, build 502 over v1.33.0 data, crash buffer cleared:
fresh process → Datasets: `Loaded 9 files…`, no download line, manifest `4 verified files ·
2.3 MB · 0 duplicates`, `Selected: 1 files · 8 B`; tick `train.csv` (`Selected: 2 files · 1.2
MB`), `Download selected` → `Downloading 1/2 → microSD (SDCARD): .gitignore` / `0 B / 8 B`;
second tap 0.4 s later → toast `A download is already running`; Dashboard → Datasets (the
batch finished while Dashboard was open) → `Download finished: 2/2 files verified → microSD
(SDCARD).` above manifest `4 verified files · 2.3 MB · 0 duplicates`; untick `train.csv`,
force-stop, relaunch → no download line (new process), manifest 4 verified files, `.gitignore`
checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater before
`Up to date: v1.33.1 (latest release: v1.33.0). / Last check: 2026-12-26 10:11:00`, after publish 2026-12-26 10:13:59 still `latest release: v1.33.0` (endpoint lag),
then `Up to date: v1.33.1 (latest release: v1.33.1). / Last check: 2026-12-26 10:14:20`.

**Open.** A recreated activity during a batch (application-context worker: inspection and
compile only), process death during a batch, a storage-folder change mid-batch, a failed file
inside a batch on a device, and progress after a tab switch while the batch still runs stay
untested; arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.33.0: one Datasets download batch at a time, with its own status line

**Problem.** In `DatasetsScreen`, `Download selected` started a `thread { … }` that wrote its
progress and result into the screen's `Transfer status` line (`statusText`), the same line
that search, inspect and restore notes use. Two problems followed: (1) if the batch finished
while another tab was open (any tab switch rebuilds the screen), the final
`Download finished: …` was written to the detached view and the rebuilt tab showed only
`Idle.` / `Loaded 9 files…`, so the user lost the result; (2) tapping `Download selected`
twice during a batch started a second worker on the same `.part` file (both read the same
initial length and seek/write it), a real race with a possible size or SHA-256 mismatch.

**Changes.** New `DatasetsDownloads` object (process-wide state, like `CheckpointJobs` in
`CheckpointsScreen`): `running`, the last `status` text, the attached screen (`Ui` with
`downloadStatus(text)` and `downloadDone()`), `begin(text)` on the main thread before the
worker starts, `post(text)` from the worker (main-thread delivery) and `finish(text)`.
`DatasetsScreen.startDownload()` and `beginDownload()` return with the toast
`A download is already running` while `running` is true. `beginDownload()` posts
`DownloadText.begin(files, target)`, per-file progress (the existing 120 ms throttle) and
`failed` lines through `DatasetsDownloads`, and ends with `finish(DownloadText.finished(ok,
files, target))`; `downloadDone()` runs `updateManifestText()`. The screen shows the batch
text in a new `downloadText` label under `statusText` (visible once a batch ran in this
process), sets `DatasetsDownloads.ui` in `build()` and clears it in the new `onDestroy()`.
New pure `DownloadText` object holds the exact strings (`IDLE`, `BUSY`, `begin`, `progress`,
`failed`, `finished`); `DownloadTextTest` adds 2 host tests (117 tests in 14 classes).

**Files.** `app/src/main/java/com/iqmax/ima/DatasetsDownloads.kt` (new),
`DownloadText.kt` (new), `DatasetsScreen.kt`, `app/src/test/java/com/iqmax/ima/DownloadTextTest.kt`
(new), `app/build.gradle.kts` (1.33.0, versionCode 55), docs (`CHANGELOG`, `FEATURES`,
`ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`, `DEVELOPMENT_LOG`), `README.md`,
`dist/IMA-Trainer-1.33.0.apk`. Also removed a duplicated v1.32.1 `CHANGELOG` section and a
duplicated v1.32.1 sentence in `PROJECT_STATUS` left by the v1.32.1 doc script rerun.

**Why.** The batch is a process-wide job, not screen state: its flag and status belong in one
object (the `CheckpointJobs` pattern already used for import/export), so the guard and the
visible line agree before and after a rebuild. A separate label keeps the download line
stable while inspect/search/restore still use the status line. The pure `DownloadText` keeps
the exact strings testable on the host, as with `NetError` and `PrototypeFormat`.

**Checks.** Build 501 first run: BUILD SUCCESSFUL in 3m 13s, 0 warnings, 117 tests, 0 failed;
APK 11,781,684 bytes. On the emulator the finished download line was replaced at once by the
restore note `Loaded 9 files for Trelis/tiny-shakespeare` (the shared status line), so the
batch got its own `downloadText` label. Build 501 rerun: BUILD SUCCESSFUL in 3m 4s, 0
warnings, 117 tests in 14 classes, 0 failed; APK 11,781,904 bytes, SHA-256
`a4d7af1791f846c6fc10cd422922013503fb64374fa7b37279752a3610a761ef`, versionCode 55, packaged
libs unchanged. Emulator API 37 x86_64, build 501 over v1.32.1 data, crash buffer cleared:
fresh process → Datasets: no download line, `Loaded 9 files…`, manifest 4 verified files;
`Download selected` (`.gitignore` 8 B, `train.csv` 1.2 MB) → `Downloading 1/2 → microSD
(SDCARD): .gitignore` / `0 B / 8 B`; second tap 0.4 s later → toast `A download is already
running`, no restart; Dashboard → Datasets (the batch finished while Dashboard was open) →
`Download finished: 2/2 files verified → microSD (SDCARD).` above manifest `4 verified files
· 2.3 MB · 0 duplicates`; untick `train.csv` → `Selected: 1 files · 8 B`, download line
stays; force-stop, relaunch → no download line (new process), manifest 4 verified files,
selection restored; 0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.33.0 (latest release: v1.32.1). / Last check: 2026-12-26 09:52:48`, after
publish 2026-12-26 09:56:30 still `latest release: v1.32.1` (endpoint lag), then `Up to date: v1.33.0 (latest release: v1.33.0). / Last check: 2026-12-26 09:58:29`.

**Open.** The progress line after a tab switch while a batch is still running was not
captured on a device (the batch finished while Dashboard was open; the rebuilt tab showed its
final line). A failed file inside a batch on a device, activity recreation during a batch, a
batch with the microSD folder lost mid-run and the internal-storage target stay untested;
arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.32.1: audit fixes for the saved Datasets search results

**Problem (found by the v1.32.0 audit).** (1) After a relaunch the restored dataset inspection
called `scrollToDetail()`, so the Datasets tab landed on the dataset card and the saved search
results with their caption sat above the visible area (the v1.32.0 screenshots needed eight
manual swipes to reach them). (2) `Datasets.search` converted downloads and likes with
`optInt`, so a count above 2,147,483,647 wrapped negative before `DatasetsResults.intOf` could
clamp it — the host test only fed `JSONArray` directly. (3) `fromSearch` accepted a numeric id
as a string while `fromJson` rejected it; `intOf` had a redundant `Int` branch; `Row` had
unused defaults. (4) Doc errors: a false "README test list gained NetErrorTest" sentence, a
stale "search results list" example in `PROJECT_STATUS`, a duplicate timestamp, and "20 live
rows" (the screenshots show 14 rows above the fold of the 20-row list).

**Changes.** `DatasetsScreen`: `inspect(id, restoreSelection, scroll)` sets `pendingScroll`;
`renderMeta` and `loadTree` scroll to the dataset card only when it is true; `build()` passes
`scroll = savedResults.rows.isEmpty()`, so a restored inspection under saved results keeps the
tab at the top on the saved results, while a fresh Inspect still scrolls. `Datasets.search`
uses `optLong` for downloads and likes. `DatasetsResults.fromSearch` requires a string id
(`o.opt("id") as? String ?: continue`); `intOf` is `o.opt(key) as? Number` → `Double` →
`coerceIn(0.0, MAX_COUNT)`; `Row` defaults removed. `DatasetsResultsTest` adds a numeric-id
row to `fromSearchMapsRowsAndClamps`. Docs corrected and extended.

**Files.** `app/src/main/java/com/iqmax/ima/DatasetsScreen.kt`, `Datasets.kt`,
`DatasetsResults.kt`, `app/src/test/java/com/iqmax/ima/DatasetsResultsTest.kt`,
`app/build.gradle.kts` (1.32.1, versionCode 54), docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`,
`PROJECT_STATUS`, `TESTING`, `DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.32.1.apk`.

**Checks.** Build 500: BUILD SUCCESSFUL in 3m 57s, 0 warnings, 115 host tests (13 classes), 0
failed; APK 11,779,156 bytes, SHA-256
`3445f51bdf3c57f382b484adf154fa7b4ed4773fae6dc057bd33dc9096c9b2b4`, versionCode 54, packaged
libs unchanged. Emulator API 37 x86_64, build 500 over v1.32.0 data, crash buffer cleared:
relaunch → Datasets opens directly on `Saved results for "fineweb" · 2026-12-26 08:55 — tap
Search to refresh` (no swipes, 14 rows above the fold); scroll to the bottom → `Files (9)`,
`.gitignore` checked, `Selected: 1 files · 8 B`, `Loaded 9 files for
Trelis/tiny-shakespeare`; scroll to the top, Search online → live rows, no caption, counts
unchanged (`anisolai/fineweb-tokenized ↓990558 · ♥25`, `HuggingFaceFW/fineweb-edu ↓815743 ·
♥1540`), saved results replaced (new time 09:21); 0 `iqmax` lines in `logcat -b crash`;
updater before `Up to date: v1.32.1 (latest release: v1.32.0). / Last check: 2026-12-26 09:19:29`, after publish 09:23:23 still `latest release: v1.32.0`
(endpoint lag), then `Up to date: v1.32.1 (latest release: v1.32.1). / Last check: 2026-12-26 09:24:19`.

**Why.** The saved results are only useful if they are the first thing on the tab after a
relaunch; skipping the restore scroll when they exist keeps both (results at the top, dataset
card and file selection restored below). Passing the raw counts on as `Long` lets the one
clamp in `intOf` cover live rows too, and requiring a string id makes the search array and the
stored JSON follow the same rule.

**Open.** The scroll of a fresh Inspect after this change (same path as before, `scroll`
defaults to true) and a live search count above 2^31 were not exercised on a device; the
offline flows were not repeated (code unchanged, verified in v1.32.0); arm64 library not run;
no physical phone.

---

## 2026-12-26 — v1.32.0: remembered Datasets search results

**Problem.** Since v1.31.0 the Datasets tab remembers its query, inspected dataset and selected
files, but the search results list itself was rebuilt empty at every tab switch and relaunch
(documented as an open gap in v1.31.0–v1.31.2). A user who searched, switched to Dashboard to
compare a number and came back had to search again; offline, the results were gone and could
not be fetched again.

**Changes.** New `DatasetsResults.kt` (pure `org.json` logic; prefs key `datasets_results_json`
through `PrefsJson`): `Row(id, downloads, likes)`, `Results(query, savedAt, rows)`, `clamped`,
`fromSearch(query, arr, savedAt)`, `toJson`/`fromJson`, `load`/`save`. `fromSearch` maps the
20-row output of `Datasets.search`; query trimmed to 200 characters, ids trimmed to 200, empty
and repeated ids dropped (the first place stays), downloads/likes clamped to `0..MAX_COUNT`
(1,000,000,000) with any JSON number read through `Double` (`intOf`), at most 20 rows.
`DatasetsScreen.build()` loads the saved results and renders them through the new
`renderResults(res, saved)` with the caption `Saved results for "<query>" · <yyyy-MM-dd HH:mm> —
tap Search to refresh` (time only when `savedAt > 0`). `doSearch()` renders live rows without
a caption, saves the result when it has rows, and leaves the saved rows untouched when it has
none (no hits or offline), so an offline `Search` does not erase the saved list.
`DatasetsResultsTest` adds 3 host tests.

**Files.** `app/src/main/java/com/iqmax/ima/DatasetsResults.kt` (new), `DatasetsScreen.kt`,
`app/src/test/java/com/iqmax/ima/DatasetsResultsTest.kt` (new), `app/build.gradle.kts` (1.32.0,
versionCode 53), docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`,
`DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.32.0.apk`.

**Checks.** Build 499 first run: BUILD FAILED — 2 of the 3 new `DatasetsResultsTest` tests
failed (`optInt` returned 0 for a `Long` 2,500,000,000 likes value and for a `BigDecimal` 1.9
downloads value in the host `org.json`). `intOf` now converts any `Number` through `Double`
and clamps; the test also checks a stored 3,000,000,000 count clamps to `MAX_COUNT`. Rerun:
BUILD SUCCESSFUL in 2m 22s, 0 warnings, 115 host tests (13 classes), 0 failed; APK 11,779,452
bytes, SHA-256 `e36e8f724f645ba254fe92afbbc0a41a8abffccec2431fe328ef02ebb772db37`, versionCode
53, packaged libs unchanged. Emulator API 37 x86_64, build 499 over v1.31.2 data, crash buffer
cleared: Search `fineweb` online → the result list (limit 20; 14 rows visible above the fold), no caption; relaunch → saved rows with the
caption and the dataset restored (`.gitignore` checked, `Selected: 1 files · 8 B`); airplane
mode on (ping `unknown host`), relaunch → saved rows visible offline, no crash; offline Search
→ `No results or network unavailable.`; relaunch offline → saved rows shown again; online
again, relaunch → saved rows at the top, `Loaded 9 files for Trelis/tiny-shakespeare`,
`.gitignore` checked, `Selected: 1 files · 8 B`; 0 `iqmax` lines in `logcat -b crash`; updater
before `Up to date: v1.32.0 (latest release: v1.31.2). / Last check: 2026-12-26 09:01:45`, after `Up to date: v1.32.0 (latest release: v1.32.0). / Last check: 2026-12-26 09:05:42`.

**Why.** The saved list is the same kind of state as the other remembered forms: one JSON
object, clamps and fallback, host-tested mapping from the search API array. Keeping the old
rows when a search returns nothing separates "nothing found now" (for example offline) from
"these were the last rows you saw"; the caption with query and time makes the age clear, and
the live search shows no caption. A separate prefs key keeps `datasets_form_json` unchanged,
so v1.31.x data loads as before.

**Open.** A search with zero real hits online was not exercised (an offline empty result was);
an Inspect tap on a saved result row offline was not exercised (same Inspect as the catalogue);
malformed stored `datasets_results_json` on a device (host tests only); the counts are those of
the search time, not live (the caption says so); activity recreation, a microSD key missing at
launch and a saved path dropped by `keepListed` on a device stay untested; arm64 library not
run; no physical phone.

---

## 2026-12-26 — v1.31.2: one network error text for all Datasets requests (v1.31.1 audit hardening)

**Problem.** The v1.31.1 audit found four leftovers of the same class: (1) `download()` and
`downloadToFile()` still returned the raw exception message on failure, so an offline `Download
selected` would show `Unable to resolve host …` while Inspect, Search and the restore showed
`network unavailable (no connection or timeout)`; (2) `Datasets.get()` used `runCatching`
(catches every `Throwable`, hiding programming errors as a network error) and did not disconnect
the connection when an exception happened after `openConnection`; (3) `fetchMeta` wrapped the
splits `get()` in a second `runCatching` that had become dead code; (4) the README v1.31.0
emulator row still said `0 app crashes` without the online-only correction that the other docs
got in v1.31.1. The auditor also noted that `DatasetsForm.keepListed` re-clamps its input
without saying so.

**Changes.** `Datasets.get()` is now a `try { … } catch (e: IOException) { return Triple(0, "",
null) } finally { c?.disconnect() }` block. New `NetError.kt` (pure Kotlin, no Android imports):
`NetError.TEXT = "network unavailable (no connection or timeout)"` and `NetError.text(e)` =
`TEXT` for `UnknownHostException`, `SocketException` (connection refused, no route) and
`SocketTimeoutException`, else `e.message ?: e.toString()`. `Datasets.NET_ERROR = NetError.TEXT`;
the two download `getOrElse` blocks use `NetError.text(it)`; the splits `get()` call is direct.
`NetErrorTest` adds 2 host tests (network exceptions give `TEXT`; other exceptions keep their
message). `DatasetsForm.keepListed`'s comment now says it clamps (sanitises) its input. README:
the v1.31.0 row says `0 app crashes online (offline restore crashed; fixed in v1.31.1)`.

**Files.** `app/src/main/java/com/iqmax/ima/Datasets.kt`, `DatasetsForm.kt`, `NetError.kt` (new),
`app/src/test/java/com/iqmax/ima/NetErrorTest.kt` (new), `app/build.gradle.kts` (1.31.2,
versionCode 52), docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`,
`DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.31.2.apk`.

**Checks.** Build 498: BUILD SUCCESSFUL in 3m 20s, 0 warnings, 112 host tests (12 classes), 0
failed; APK 11,772,180 bytes, SHA-256
`f54d89760e0b3e89e758d596d9e2568b49056374e9292f3b46b38e36ab3322c5`, versionCode 52, packaged libs
unchanged. Emulator API 37 x86_64, build 498 over v1.31.1 data, crash buffer cleared first;
airplane mode on for the offline parts (ping `unknown host`): online relaunch → Datasets:
`Loaded 9 files for Trelis/tiny-shakespeare`, `.gitignore` checked, `Selected: 1 files · 8 B`;
offline `Download selected` for `.gitignore`: `Download finished: 0/1 files verified → microSD
(SDCARD).`, no crash (the interim `Failed .gitignore: …` line is replaced by the summary at
once; the error text is covered by `NetErrorTest`); offline relaunch → Datasets:
`Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`, no crash; online
again, relaunch → restored `.gitignore` checked, `Selected: 1 files · 8 B`, `Loaded 9 files`;
0 `iqmax` lines in `logcat -b crash`; updater before `Up to date: v1.31.2 (latest release: v1.31.1). / Last check: 2026-12-26 08:35:14` (08:35:14),
after `Up to date: v1.31.2 (latest release: v1.31.2). / Last check: 2026-12-26 08:39:48` (08:37:37 still `latest release: v1.31.1`, endpoint lag).

**Why.** One pure helper owns the network error text, so Search, Inspect, the restore and
`Download selected` give the same readable message, and the mapping is host-tested without
Android classes. Catching only `IOException` in `get()` keeps real programming errors visible
instead of turning them into "network unavailable", and the `finally` closes the connection on
every path. The dead `runCatching` and the README row were corrected in place.

**Open.** An offline `Download selected` error line was not captured on screen (the summary
line replaces it at once); a slow connect timeout, a tree fetch failing between metadata and
tree (same `get()` path), activity recreation, a microSD key missing at launch and malformed
stored JSON on a device were not exercised; a saved path dropped by `keepListed` is host-tested
only; arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.31.1: offline Datasets requests return an error, not a crash

**Problem.** The v1.31.0 audit reproduced a real crash: with the network off, opening the
Datasets tab closed the app (`FATAL EXCEPTION: Thread-3`, `UnknownHostException` from
`Datasets.get()` during the automatic restore of the saved dataset). `Datasets.get()` let
network exceptions escape from `c.responseCode` / the stream read, and the callers (`search`,
`fetchMeta`, `fetchTree`, and the background threads of `DatasetsScreen.inspect` and
`doSearch`) had no handler. The same crash path existed in v1.31.0 for offline Search and
Inspect; the automatic restore only made it easy to reach. The audit also noted that the
listed-path filter of a restored selection (`selected.retainAll(shown)`) was not host-tested,
and that v1.31.0 docs had a grammar error (TESTING) and a false statement (DEVELOPMENT_LOG
said an offline restore shows a fetch error).

**Changes.** `Datasets.get()` wraps its body in `runCatching` and returns `Triple(0, "", null)`
on any exception. New `Datasets.NET_ERROR` = `network unavailable (no connection or timeout)`;
`fetchMeta` returns it for code 0 and `fetchTree` returns it as the error text. `search`
already returns an empty list for a non-200 code, so the offline status messages are
`<id>: network unavailable (no connection or timeout)` for Inspect and the restore, `Tree error
for <id>: network unavailable (no connection or timeout)` for a tree failure, and `No results
or network unavailable.` in the search results card. Other codes keep their text. New
`DatasetsForm.keepListed(saved, listed)` (clamped, saved order, only listed paths);
`loadTree()` calls it with the 60 listed rows and saves when the set shrank. `inspect(id,
restoreSelection)` keeps the selection restored by `build()` (no second in-memory assignment)
and `currentForm()` builds the form for `saveForm()`. `DatasetsFormTest` adds
`keepListedKeepsOnlyListedPathsInOrder` (5 tests in the class, 110 in total). Docs corrected:
the missing "and" before `VocabularyFormTest` in TESTING, the false offline sentence in the
v1.31.0 DEVELOPMENT_LOG entry and in its "Open" list, and the "0 app crashes" lines of
v1.31.0 now say online only.

**Files.** `app/src/main/java/com/iqmax/ima/Datasets.kt`, `DatasetsForm.kt`, `DatasetsScreen.kt`,
`app/src/test/java/com/iqmax/ima/DatasetsFormTest.kt`, `app/build.gradle.kts` (1.31.1,
versionCode 51), docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`,
`DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.31.1.apk`; the v1.31.0 GitHub Release body
gets a correction line.

**Checks.** Build 497: BUILD SUCCESSFUL in 3m 18s, 0 warnings, 110 host tests (11 classes), 0
failed; APK 11,771,752 bytes, SHA-256
`0ba0b7da17bf93ccbcf3877c4c6cbd3cbe9c02af9bd8d8ad87d11892101aab73`, versionCode 51, packaged libs
unchanged. Emulator API 37 x86_64, build 497 over v1.31.0 data, crash buffer cleared first;
airplane mode on for the offline part (ping `unknown host`): offline relaunch → Datasets tab:
no crash, `Trelis/tiny-shakespeare: network unavailable (no connection or timeout)`, query
`fineweb`; second offline relaunch: same; offline Search: `No results or network unavailable.`;
offline fresh Inspect on `HuggingFaceFW/fineweb`: `HuggingFaceFW/fineweb: network unavailable
(no connection or timeout)`; online relaunch: `Loaded 9 files for Trelis/tiny-shakespeare`,
`.gitignore` checked, `Selected: 1 files · 8 B`; online fresh Inspect cleared the selection,
checked `.gitignore` → `Selected: 1 files · 8 B`, kept after a relaunch; 0 `iqmax` lines in
`logcat -b crash`; updater before `Up to date: v1.31.1 (latest release: v1.31.0). / Last check: 2026-12-26 08:10:49` (08:10:49),
after `Up to date: v1.31.1 (latest release: v1.31.1). / Last check: 2026-12-26 08:13:20`
(08:12:28 still `latest release: v1.31.0`, endpoint lag).

**Why.** Keeping the error return in `Datasets.get()` fixes all four callers at once and keeps
their normal error results (status line, empty search list) instead of adding a handler to
every background thread. Code 0 cannot be an HTTP status, so the callers can tell "did not
reach the server" from a real HTTP error. Moving the listed-path filter into `DatasetsForm`
puts the rule under host tests like the other form rules and keeps `loadTree()` shorter.

**Notes on the test run.** The emulator host was low on free memory during this round and the
emulator became very slow; Android showed "isn't responding" dialogs for the launcher and
System UI (not the app). The emulator was rebooted before the test run, animations were set to
0 and `settings put global hide_error_dialogs 1` was set on the emulator so dialogs did not
block the taps; the test was driven by screenshots and fixed coordinates. The audit's crash
repro also left old `uiautomator` helper entries in the log; the crash buffer was cleared
before the v1.31.1 run.

**Open.** A slow network failure (connect timeout rather than "no route") was not exercised on
a device; `get()` does not disconnect the connection when an exception happens after connect
(the socket is closed by the runtime); a saved path dropped by `keepListed` is host-tested
only; activity recreation, a microSD key missing at launch and malformed stored JSON on a
device remain untested as in v1.31.0; arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.31.0: remembered Datasets search query, inspected dataset and selected files

**Problem.** After v1.28–v1.30 saved the Training, Vocabulary and Experiments inputs, the
Datasets tab was the last screen whose inputs were memory-only: a tab switch or a new app
process lost the search query, the inspected dataset card and file list, and the selected file
boxes. The Datasets tab is the first step of the workflow (dataset → raw file → vocabulary →
tokenization → training), so losing the selection forced the user to search, inspect and select
again. The audit of `DatasetsScreen` also showed a race: a late metadata or tree response for an
earlier `inspect` call could overwrite the card of a newer inspection.

**Changes.** New `DatasetsForm.kt` (pure form logic with `org.json`; `load`/`save` through
`PrefsJson`, prefs key `datasets_form_json`) with `Form(query, datasetId, selected)`, `clamped`,
`toJson`, `fromJson`: query and id are trimmed and cut to 200 characters, each path is trimmed to
512 characters, empty paths are dropped, duplicates keep the first place, at most 200 paths are
kept. `DatasetsScreen.build()` restores the query into the search field and calls
`inspect(savedId, savedSelected)` when a dataset id was saved; `inspect` keeps the passed
selection for a restore and clears it for a fresh inspection (which saves at once).
`loadTree()` drops saved paths that are not among the 60 listed rows (saving the trimmed set if
it changed), checks the matching boxes before attaching their listeners, updates the total and
saves on each checkbox change; `Clear` unchecks the boxes under `silentChecks` and saves once.
The query field saves on every text change; `loadingForm` guards the `build()` restore. The
metadata and tree callbacks return early when `currentId != id`, closing the inspect race.
`DatasetsFormTest` adds 4 host tests.

**Files.** `app/src/main/java/com/iqmax/ima/DatasetsForm.kt` (new), `DatasetsScreen.kt`,
`app/src/test/java/com/iqmax/ima/DatasetsFormTest.kt` (new), `app/build.gradle.kts` (1.31.0,
versionCode 50), docs (`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`,
`DEVELOPMENT_LOG`), `README.md`, `dist/IMA-Trainer-1.31.0.apk`.

**Checks.** Build 496: BUILD SUCCESSFUL in 3m 36s, 0 warnings, 109 host tests (11 classes), 0
failed; APK 11,771,032 bytes, SHA-256
`8c5a907a9c611de776fd2152318cecc1817043b613db6357e3edbe3722c78f6d`, versionCode 50, packaged libs
unchanged. Emulator API 37 x86_64, build 496 over v1.30.2 data: `Inspect` on
`Trelis/tiny-shakespeare` → `Loaded 9 files`; checked `download.py` (401 B) → `Selected: 1 files ·
401 B`; query `fineweb`; after Dashboard → Datasets and after a relaunch the dataset was
inspected again with `download.py` checked, `Selected: 1 files · 401 B`, query `fineweb`;
`Clear` → `Selected: 0 files · 0 B`, no box checked after a relaunch; checked `.gitignore` (8 B)
→ `Selected: 1 files · 8 B`, and after a relaunch `.gitignore` checked, `Selected: 1 files ·
8 B`, query `fineweb`; 0 app crashes online (the audit then found that the Datasets restore offline closes the app; fixed in v1.31.1); updater before `Up to date: v1.31.0 (latest release:
v1.30.2)` (07:17:23), after `Up to date: v1.31.0 (latest release: v1.31.0). / Last check: 2026-12-26 07:20:45`.

**Why.** Every other screen now restores its inputs the same way: one form object, prefs key,
loading guard, save on change, fallback for bad stored values. The dataset id and file paths are
stored instead of indices, so the selection survives list changes; the tree fetch on restore
gives the real sizes and config/split tags again instead of caching stale metadata.

**Open.** The search results list itself is not saved (only the query); restoring a dataset
needs the network (this was wrong: offline the restore closed the app instead of showing a
fetch error — a real crash found in the v1.31.0 audit and fixed in v1.31.1; see the v1.31.1
entry); a restored path outside the 60 listed rows is dropped (rule moved to host-tested
`DatasetsForm.keepListed` in v1.31.1); the Training tab still keeps
`train_form_json` and `train_extras_json` separately; the spinner rebuild sequence still repeats
in the Training, Vocabulary and Experiments screens; activity recreation was not exercised for
this tab; arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.30.2: remove the no-op spinner guard, select imported streams by key, correct the claims

**Problem.** The v1.30.1 audit found that the position guard added in v1.30.1 to the Training
token-stream picker and the Vocabulary source picker is dead code: `AdapterView.fireOnSelected()`
passes `getSelectedItemPosition()` as the `position` argument, the same value as
`Spinner.selectedItemPosition`, so `pos != spinner.selectedItemPosition` is never true. The docs
and release notes claimed that a queued position-0 callback is ignored, which was not true. The
audit also found that `Import .tokens via SAF` called `refreshTokens()` with no key, so a newly
imported stream stayed unselected; two comments still said "a typed 0 is shown and used as 1";
the `ExperimentForm.fileKey` alias only forwarded to `PrefsJson.str`; and
`scopeAndDomainLabelsMatchTheCounts` had tautological asserts.

**Changes.** Removed the two guard blocks. `TrainingScreen.onPick` (import tokens) now calls
`refreshTokens(dst.absolutePath)`. Comments in `TrainingScreen` / `VocabularyScreen` describe the
loading guard and `select(idx)`; `TrainingExtras` KDoc and `TrainingExtrasTest` say a typed 0 is
used as 1 and written back on `Generate`; `ExperimentForm.fromJson` calls `PrefsJson.str`
directly; the label test keeps the two list-equality asserts. Docs and the v1.30.0 / v1.30.1
release notes corrected. Version 1.30.2, versionCode 49.

**Files.** `TrainingScreen.kt`, `VocabularyScreen.kt`, `ExperimentForm.kt`, `TrainingExtras.kt`,
`app/src/test/java/com/iqmax/ima/TrainingExtrasTest.kt`, `app/build.gradle.kts`, docs
(`CHANGELOG`, `FEATURES`, `ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`, `DEVELOPMENT_LOG`),
`README.md`, `dist/IMA-Trainer-1.30.2.apk`.

**Checks.** Build 495: BUILD SUCCESSFUL in 3m 49s, 0 warnings, 105 host tests (10 classes), 0
failed; APK 11,765,560 bytes, SHA-256
`c505927395e1c7242e3184ec12cffbf31053e87f5fd101fbc7cd91a0bf459aef`, versionCode 49, packaged libs
unchanged. Emulator API 37 x86_64, build 495 over v1.30.1 data: fresh raw tokenization of a
165-byte probe `ima_probe.txt` → `[microSD] ima_probe.txt_57363.tokens (344 B · ~86 tokens)`
selected and kept after a relaunch; prompt filled to 2095 characters showed 2048 after
`Generate`; restored token stream `[internal] input.txt_82186.tokens`, prompt
`Hello_IMA_trainer`, Sentence, Code, 12, max chunks 4; Vocabulary source `[internal] input.txt
(1.1 MB)`; 0 app crashes; updater before `Up to date: v1.30.2 (latest release: v1.30.1)`
(06:55:57), after `Up to date: v1.30.2 (latest release: v1.30.2). / Last check: 2026-12-26 07:01:41`.

**Why.** Remove a guard that does nothing and the claims that it protects something; select an
imported stream the same way a fresh tokenization is selected; keep comments and tests exact.

**Open.** The Training tab still keeps two prefs keys (`train_form_json`, `train_extras_json`);
the adapter-swap + `restoreIndex` + `select(idx)` + key assignment sequence repeats in the
Training, Vocabulary and Experiments screens; `Import .tokens via SAF` selection was not driven
on a device; a fresh raw tokenization wrote to the removable-storage target on the emulator, not
to an internal token file; arm64 library not run; no physical phone.

---

## 2026-12-26 — v1.30.1: audit follow-ups — token stream key, label owners, clamped write-back, PrefsJson

**Problem.** The v1.30.0 audit named five clean-up items: `refreshTokens()` matched a fresh
tokenization by file name instead of the new stream's key; the scope/domain spinner label lists
were copied in `TrainingScreen` and `TrainingExtras`; `Generate` clamped the length and the
prompt but did not show the clamped values in the fields; a queued spinner callback from
position 0 after an adapter rebuild could save a transient key; and four saved forms each
repeated the same `Storage.prefs` JSON load/save code. The docs also said the v1.30.0 form
classes use "no Android classes", but they import `android.content.Context` for load/save.

**Changes.** `refreshTokens(preferKey: String?)` now takes the key; `tokenizeRaw` passes
`outFile.absolutePath` or `outDoc.uri.toString()`. `TrainingExtras.SCOPE_LABELS` and
`DOMAIN_LABELS` own the label lists, `SCOPE_COUNT` / `DOMAIN_COUNT` follow their sizes, and
`TrainingScreen` uses them. `Generate` writes the clamped prompt (≤2048 characters) and length
(1..64) back to the fields. A position guard was added to the Training token-stream picker and
the Vocabulary source picker (later found to be a no-op, because `AdapterView.fireOnSelected`
always passes the spinner's current position; removed in v1.30.2). New
`PrefsJson.kt` (`load`, `save`, `str`) is used by `TrainingForm`, `TrainingExtras`,
`ExperimentForm` and `VocabularyForm`; JSON format and prefs keys do not change.
`TrainingExtrasTest` gets `scopeAndDomainLabelsMatchTheCounts` (5 tests).

**Files.** `app/src/main/java/com/iqmax/ima/PrefsJson.kt` (new), `TrainingExtras.kt`,
`VocabularyForm.kt`, `ExperimentForm.kt`, `TrainingForm.kt`, `TrainingScreen.kt`,
`VocabularyScreen.kt`, `app/src/test/java/com/iqmax/ima/TrainingExtrasTest.kt`,
`app/build.gradle.kts` (1.30.1, versionCode 48), docs (`CHANGELOG`, `FEATURES`,
`ARCHITECTURE`, `PROJECT_STATUS`, `TESTING`, `DEVELOPMENT_LOG`), `README.md`,
`dist/IMA-Trainer-1.30.1.apk`.

**Checks.** Build 494: BUILD SUCCESSFUL in 3m 31s, 0 warnings, 105 host tests
(9 + 5 + 4 + 10 + 54 + 4 + 6 + 5 + 5 + 3), 0 failed; APK 11,765,728 bytes, SHA-256
`1becc4ea0a4e0178e64c0f7318d57bd54a62b50d2edc24f5311899971a7ab57b`, versionCode 48, packaged
libs unchanged (x86_64 1,243,624 B, arm64-v8a 1,218,008 B). Emulator API 37 x86_64, build 494
installed over v1.30.0 data: Training inputs restored (prompt `Hello_IMA_trainer`, `Sentence`,
`Code`, 12, max chunks 4); typed 0 then `Generate` gave 1 token (`tokens: 2053`, `draft checks:
1`, scope sentence, mask [16, 11262), 1104 ms) and the length field showed 1; Vocabulary source
switched to a probe raw file `[internal] ima_probe.txt (165 B)`, kept after Dashboard →
Vocabulary and a relaunch; after deleting the probe file, `Rescan sources` fell back to
`[internal] input.txt (1.1 MB)`, also after a relaunch; 0 app crashes; updater before
`Up to date: v1.30.1 (latest release: v1.30.0)` (05:59:50), after `Up to date: v1.30.1 (latest
release: v1.30.1)` (06:03:28, 38 s after publish).

**Why.** One key type for token-stream selection removes a name collision; one owner for the
spinner labels removes a copy that could drift; showing the clamped values makes what was used
visible; the spinner guard was meant to prevent saving a transient key (it did nothing; the
loading guard and `select(idx)` after the adapter swap already did the work); one prefs helper
keeps the four forms on the same load/save path.

**Open.** The Training tab still keeps two prefs keys (`train_form_json`, `train_extras_json`);
folding them into one form would change the stored format and needs its own round. Not verified
on a device: a fresh raw tokenization after the key fix, the prompt-over-2048 write-back, a
deleted Training/Experiments file key (only the Vocabulary raw source deletion was exercised),
activity recreation, the arm64 library, a physical phone.

---

## 2026-12-26 — v1.30.0: remembered Training generation inputs, token stream and Vocabulary sample budget

**Problem.** After v1.28 and v1.29 saved the Training Configuration form and the Experiments
setup, the remaining per-screen inputs were still memory-only: the Training tab's token-stream
selection, generation prompt, scope, domain and length, and the Vocabulary tab's raw source and
sample budget. Every tab switch rebuilt the screen and put the first file, "The quick brown fox",
Auto, General, 8 tokens and 32 MB back; the chosen inputs had to be set again before each run.

**Investigation.** `TrainingScreen` kept `selectedTokenName` (only the file name, so an internal
file and a microSD file with the same name collided), started the generation widgets with fixed
values, and clamped the length only at generation time with `(toIntOrNull() ?: 8).coerceIn(1, 64)`.
`VocabularyScreen` kept `selectedSourceKey`, a private `sampleMB = listOf(8, 32, 64, 128)` and
selected the spinner at index 1 in `build()`. `TrainingForm`, `ExperimentForm` and `PrototypePrefs`
gave the existing patterns (pure form class, per-field fallback, `loading…` guard, save on
change), and `restoreIndex` (v1.29.1) is the shared picker restore rule.

**Changes.**
- `TrainingExtras.kt` (new): `Form(tokenKey, prompt, scope, domain, maxTokens)`, `clamped`,
  `toJson`, `fromJson` (per-field fallback; keys only JSON strings, trimmed, ≤1024 characters;
  prompt ≤2048 and an empty prompt kept; scope 0..5, domain 0..1, length 1..64; stored length
  over 64 clamps to 64, below 1 falls back to 8), `load`, `save` in prefs key
  `train_extras_json`.
- `VocabularyForm.kt` (new): `Form(sourceKey, sampleIndex)`, `SAMPLE_MB` (8/32/64/128 MB, default
  index 1), `clamped`, `toJson`, `fromJson` (index out of range → 1), `load`, `save` in prefs key
  `vocab_form_json`.
- `TrainingScreen.kt`: `TokenPick` gains `key` (path or SAF URI); `selectedTokenKey` replaces
  `selectedTokenName`; `build()` restores the extras under `loadingExtras` (prompt, scope,
  domain, length, token key), saves on token-stream, prompt, scope, domain and length changes;
  the length field keeps `maxValidGenMax` while empty; `Generate` clamps, saves and shows the
  clamped inputs; `refreshTokens()` guards its spinner rebuild, restores by key and maps the
  `prefer` name of a fresh tokenization to the matching key.
- `VocabularyScreen.kt`: restores the source key and sample index in `build()` under a
  `loadingForm` guard, saves on source or sample changes; `refreshSources()` guards its rebuild;
  `startBuild()` uses `VocabularyForm.SAMPLE_MB` (private `sampleMB` removed).
- Tests: `TrainingExtrasTest` (4), `VocabularyFormTest` (3). `app/build.gradle.kts`: 1.30.0 /
  versionCode 47. No engine, native, model or checkpoint change.

**Why.** Same pattern as the other saved forms: one owner per screen's stored inputs, per-field
fallback so a damaged JSON never blocks the tab, a loading guard so restoring does not save
defaults, and the shared `restoreIndex` rule for the pickers. Path/URI keys remove the name
collision between internal and microSD files. The sample-budget list gets one owner instead of a
private copy in the screen.

**Checks.** Build 493: BUILD SUCCESSFUL 3m 51s, 0 warnings, 104 tests, 0 failed. Emulator
(x86_64, API 37, release APK over v1.29.1 data): Vocabulary sample 32 MB → 64 MB, kept after a
relaunch, back to 32 MB; Training token stream `test.csv_95402.tokens` → `input.txt_82186.tokens`,
prompt `Hello_IMA_trainer`, Sentence, Code, 12 — kept after a tab switch and a relaunch;
`Generate` with the restored inputs on the relaunched app returned 12 tokens, scope sentence,
mask [16, 11262), all ids inside, 12 draft checks, 1536 ms, no error; 0 app crashes (two
`uiautomator` helper crashes in the crash buffer, not the app). Updater before `Up to date:
v1.30.0 (latest release: v1.29.1)` (05:27:31), after (05:30:50) `latest release: v1.30.0`.

**Results.** The Training token stream and generation inputs and the Vocabulary source and
sample budget survive tab switches and relaunches on the emulator; 104 host tests pass; the
generation probe works from restored inputs.

**Remaining.** Not verified: physical phone, arm64 library, switching the Vocabulary raw source
on a device (one source listed), deleted-file fallback in the pickers on a device, activity
recreation, a microSD key missing at launch, the length clamp with a typed value outside 1..64
on a device (host tests only). The Datasets-tab inspected dataset and selected files stay
memory-only.

## 2026-12-26 — v1.29.1: v1.29.0 audit follow-ups (restoreIndex testable, exact docs)

**Problem.** The v1.29.0 audit (SPEC 7, DESIGN 6, CORRECTNESS 7, QUALITY 6) found documentation
claims that the evidence did not back: the deleted-file fallback was described as "falls back to
the first file" while `restoreIndex` actually falls back to the previous position clamped, and
the fallback was called "host tests only" although no test covered it (the function lived in
`Ui.kt`, which host tests cannot load); README had no v1.29.0 emulator row; "activity
recreation" was listed as verified (only tab switch and relaunch were exercised);
`ExperimentDefs` was called "pure Kotlin" although it imports `org.json`; the
`ExperimentDefsTest` description did not match the test; an `ExperimentFormTest` comment was
wrong and numeric/boolean file keys were untested; the ARCHITECTURE Experiments section still
held the v1.28 TrainingForm text; and a saved microSD file key that is not listable at launch
was silently replaced (undocumented).

**Investigation.** `restoreIndex` is a pure function (list, key, previous key, previous
position); only its file location tied it to Android. The screen flow: `build()` loads
`ExperimentForm`, `refreshFiles()` calls `restoreIndex(picks, tokenKey, prevKey, prevPos)`;
after a rebuild `prevPos` is 0, so an unknown key selects the first file, while a Rescan keeps
its position. In `refreshFiles()` the restored selection is written back to `selectedAKey/B`,
and any later file change saves that key — hence the microSD limitation.

**Changes.**
- `RestoreIndex.kt` (new, pure Kotlin): `restoreIndex` moved from `Ui.kt` unchanged; KDoc
  describes the rebuild (prevPos 0) and Rescan cases. `RestoreIndexTest.kt` (new, 4 tests).
- `ExperimentForm.kt`: KDoc states the two rules — stored invalid value → default (4 chunks,
  chunks over 256 → 256); live form/run clamp chunks to 1..256 (typed 0 → 1). `clamped` and
  `fromJson` KDoc updated.
- `ExperimentFormTest.kt`: comment corrected; non-string file keys (null, number, boolean)
  checked. `ExperimentDefs.kt`: `chunkTokensIndex` written as a plain block; header says "no
  Android classes (only `org.json`)". `ExperimentDefsTest.kt`: duplicate assertions removed.
  `ExperimentsScreen.kt`: comment on the restore rule.
- Docs: README Experiments bullet, FEATURES row, CHANGELOG v1.29.0 wording corrected and new
  v1.29.1 section, ARCHITECTURE new `### Training tab Configuration form (TrainingForm.kt)`
  section (text moved out of the Experiments section; title now names the three experiment
  files, `RestoreIndex.kt` in the file list), PROJECT_STATUS/TESTING/DEVELOPMENT_LOG v1.29.1
  entries and limitation. `app/build.gradle.kts`: 1.29.1 / versionCode 46. No behaviour change.

**Why.** Moving the rule to its own file makes the fallback claim testable without Android and
covers all three file pickers with one test; correcting the wording keeps every doc claim equal
to what was measured; documenting the microSD-at-launch case is honest until the screen keeps an
unlisted stored key.

**Checks.** Build 492: BUILD SUCCESSFUL 4m 46s, 0 warnings, 97 tests (9 + 54 + 10 + 6 + 5 + 5 +
4 + 4), 0 failed. Emulator (x86_64, API 37, release APK over v1.29.0 data): Experiments restored
the saved setup by file key at launch (experiment 12, chunks 1, tokens per chunk 8, file A
`input.txt_82186.tokens`, file B `test.csv_95402.tokens`); chunks 3 kept across a tab switch and
a relaunch, then set back to 1; 0 app crashes. Updater: before `Up to date: v1.29.1 (latest
release: v1.29.0)` (05:05:25); 34 s after publish still v1.29.0; later `latest release: v1.29.1`.

**Results.** `restoreIndex` is covered by 4 host tests; the docs no longer overstate the v1.29.0
evidence; no behaviour change on the device.

**Remaining.** Not verified: physical phone, arm64 library, deleted-file fallback in the pickers
on a device, activity recreation, a microSD key missing at launch (now a documented limitation).
`ExperimentDefs.cfg` still has its own config key list (different schema); the Training and
Vocabulary token-stream pickers remain memory-only.

## 2026-12-26 — v1.29.0: remembered Experiments setup, catalog split from the runner

**Problem.** The Experiments tab lost its setup on every tab switch and relaunch: the experiment,
chunks per arm, tokens per chunk and chosen token files were rebuilt from the defaults each time
`ExperimentsScreen.build()` ran, and an empty chunks field fell back to a fixed number without a
clamp on run. The 13 experiment definitions, arm configs and description text sat in
`Experiments.kt` next to the runner and file I/O, so the catalog could only be tested through
JSON (one `PrototypeTextTest` case) and could not be inspected as plain data.

**Investigation.** `Experiments.DEFS`, `cfg`, `CHUNK_TOKENS`, `describe` were `internal`/static
in `Experiments.kt`; `ExperimentsScreen` filled its spinners in `build()` and kept selections in
fields only, the chunks field read `toIntOrNull() ?: 4` on focus loss; `refreshFiles()` rebuilt
the file spinners. `TrainingForm.kt` (v1.28.0/v1.28.1) showed the pattern: a pure form class
with `clamped`, `toJson`, `fromJson`, per-field fallback, `load`/`save`, and a `loadingForm`
guard in the screen.

**Changes.**
- `ExperimentDefs.kt` (new): `Arm`, `ExperimentDef`, `DEFS` (13 definitions, unchanged values),
  `cfg`, `MAX_CHUNKS = 256`, `DEFAULT_EXP_ID = 1`, `DEFAULT_CHUNKS = 4`, `CHUNK_TOKENS = [8, 16,
  24, 32]`, `DEFAULT_CHUNK_TOKENS = 16`, `def`, `label`, `needsTwoFiles`, `describe`,
  `chunkTokensIndex`.
- `Experiments.kt`: keeps `TokenSrc`, the cancel flag, `streamMask`, `streamVocabMask`,
  `resultsFile`, `loadResults`, `appendResult`, `run`.
- `ExperimentForm.kt` (new): `Form(expId, chunks, chunkTokens, fileA, fileB)`, `clamped`,
  `toJson`, `fromJson` (per-field fallback; file keys only JSON strings, trimmed, at most 1024
  characters), `load`, `save` in prefs key `exp_form_json`.
- `ExperimentsScreen.kt`: restores the saved form in `build()` under a `loadingForm` guard,
  saves on every experiment / chunks / tokens-per-chunk / file change and before a run, keeps
  `lastValidChunks` while the field is empty, shows the clamped count on run, `refreshFiles()`
  does not save during restore, `runExp()` saves the clamped form, `describe()` uses
  `ExperimentDefs.describe`.
- Tests: `ExperimentDefsTest` (5), `ExperimentFormTest` (4); `PrototypeTextTest` reads
  `ExperimentDefs.DEFS`. `app/build.gradle.kts`: 1.29.0 / versionCode 45. No engine, native,
  model or checkpoint change.

**Why.** Same pattern and guarantees as `TrainingForm`: one owner for the catalog (pure data,
host-testable, no Android classes), one owner for the stored setup (per-field fallback so an
old or damaged JSON never blocks the tab), and one guard in the screen so listeners do not write
defaults during restore. The experiment values are copied 1:1, so results and configs stay
comparable with earlier releases.

**Checks.** Build 491: BUILD SUCCESSFUL 3m 32s, 0 warnings, 93 tests, 0 failed. Emulator
(x86_64, API 37, release APK installed over v1.28.1 data): default setup on first open; exp 12 /
8 chunks / 24 tokens per chunk kept across a tab switch and a relaunch; experiment 12 smoke run
(1×8 per arm, 3 arms = 24 tokens) finished in 19 s, result `#12 … 04:37 · done` appended with
three arms (IMA-Diode 17.5796 / next 13.8147, IMA-PBF 16.4977 / 12.8433, IMA-SGDAT 17.4336 /
13.6385), read back after a relaunch; file A changed to `input.txt_82186.tokens` and kept across
a tab switch and a relaunch; 0 app crashes. First script attempts failed on script faults (tab
lookup retry, wrong tuple unpack, popup items are `CheckedTextView`), not on app faults.

**Results.** Experiments setup survives tab switches and relaunches on the emulator (activity
recreation uses the same `build()` path but was not exercised); the catalog is covered by 5 host tests; 93 host tests pass. The smoke run shows the
runner still works from a restored setup (tiny budget, not a comparison).

**Remaining.** Not verified: physical phone, arm64 library, microSD entries of the Experiments
popups, the deleted-file fallback on a device, a malformed stored `exp_form_json` on a device;
the Training/Vocabulary token-stream pickers and raw-source selections are still memory-only;
the measurement gaps listed in `docs/PROJECT_STATUS.md` stay open.

## 2026-12-26 — v1.28.1: audit follow-ups (domain-value form, one engine config owner, Reset defaults)

**Problem.** The v1.28.0 audit (SPEC 8, DESIGN 6, CORRECTNESS 8, QUALITY 7) found: the 192-token
run was attributed to build 489 although it ran on build 488; `TrainingForm.Form` stored spinner
indices under value-like names while the JSON stored domain values; `TrainingScreen` encoded the
engine config in a second place (`buildConfigJson`); `Save as default` saved nothing extra once
the form auto-saved; a stored negative `maxChunks` narrowed to 0 (= all available); the
max-chunks field could show a different number from the saved one and an empty field saved 4;
the `AutoPrototype.Budget` / `BUDGETS` / `learnScale` leftovers duplicated `PrototypeFormat`; the
cycles/checkpoint spinner save paths and max chunks 0 were not exercised on a device.

**Changes.** `TrainingForm.Form` now holds domain values (`optimizer` name, `chunkTokens`,
`maxChunks`, `fixedCycles`, `ckptEvery`); `clamped` falls back per field; index helpers map
values to spinner positions. Saved JSON uses the raw switch keys `recurrent` ... `binaryKv` and
reads the v1.28.0 keys `recurrentEnabled` ... as a fallback. New `TrainingForm.configJson(form,
flipScale)` builds the engine config (engine keys, `maxCycles`, Engram gating rules); `Apply
config` and `Start training` use it. `TrainingScreen`: `Reset defaults` replaces `Save as
default` (show defaults, save, toast `Defaults restored`); the max-chunks field saves only a
valid number, keeps the last valid count while empty, and writes the clamped count back on
start. `fromJson` falls back to 4 for a negative `maxChunks`. `Auto.kt`: removed `Budget`,
`BUDGETS`, `learnScale`; the run reads `PrototypeFormat.autoLearnScale`. `DashboardScreen`:
spinner labels and starts read `PrototypeFormat.AUTO_BUDGETS` with `autoBudgetLabel` +
`rateNote`. Tests: `TrainingFormTest` rewritten for the domain model (5 tests, + `configJson`
test, old-key and negative-input cases). Docs: corrected the build attribution of the 192-token
run in the v1.28.0 records and the v1.28.0 release body.

**Checks and results.** Build 490: BUILD SUCCESSFUL in 3m 41s, 0 warnings, 84 tests, 0 failed;
APK 11,744,376 B, sha256 `4ac726f1…`, versionCode 44. Device build 490: start form defaults;
edited to IMA-PBF, cycles 3, ckpt 8, max 2 — saved at once, kept after a tab switch and a
relaunch; the 2 × 16 = 32-token run from the restored form wrote `RUN_1226_040757` (IMA-PBF,
tokens 32, steps 32, last NLL 13.8354, cycles(last) 4, flips 4,716,232, 64.1 MB, VALID LAYOUT);
max 0 saved and restored after a tab switch; `Reset defaults` restored the defaults and kept
them after a relaunch; `Apply config` did not change the form; budget labels unchanged; 0 app
crashes. Updater: before `Up to date: v1.28.1 (latest release: v1.28.0)` (04:11:29); 04:14:13
(37 s after publish) still v1.28.0; 04:15:23 `Up to date: v1.28.1 (latest release: v1.28.1)`.
Release v1.28.1 (id 498376258, asset 11,744,376 B, digest `sha256:4ac726f1…`); the v1.28.0
release body PATCHed with the build-488 correction; the v1.28.1 release body PATCHed with the
updater lines.

**Remaining / not verified.** A run with max chunks 0; a malformed stored form on a device;
toasts; a Dashboard Standard run at 1.0; the Long budget; the Experiments definitions/I-O split;
the arm64 library and a physical phone.

---

## 2026-12-26 — v1.28.0: remembered Training configuration and a single budget table

**Problem.** (1) Every Training-tab setting (optimizer, chunk tokens, max chunks, cycles,
checkpoint interval, the 8 switches) was rebuilt from hard-coded defaults on every tab switch
and app restart; a user who tuned a run lost the setup when visiting the Dashboard. (2) The
automatic budgets were described in three places (`AutoPrototype.BUDGETS` labels,
`PrototypeFormat.AUTO_STANDARD_CHUNKS` threshold, `PrototypeReport.budgetName`), the open item
from the v1.27.0 audit.

**Investigation.** `TrainingScreen.build()` created fresh widgets with literal option lists and
default indices every time the tab was built (MainActivity rebuilds a screen on each tab
switch); only the rate spinner was restored, from `Engine.liveFlipScale`. Nothing in
`Storage.prefs` held the form. The budget facts: `AutoPrototype.BUDGETS` held
`Budget(label, chunks, rate)`, `autoLearnScale` compared against `AUTO_STANDARD_CHUNKS`, and
`PrototypeReport.budgetName` matched chunk counts again.

**Changes.**
- `TrainingForm.kt` (new): `Form`, option lists, defaults (indices 0/1/1/1 = IMA-Diode, 16
  tokens, 4 chunks, 2 cycles, every 2 chunks), `clamped`, `toJson`/`fromJson` with per-field
  fallback, `load`/`save` under `train_form_json`.
- `TrainingScreen.kt`: option lists from `TrainingForm`; restores the saved form after creating
  the widgets; every spinner/switch/text change saves; `startTraining` reads `currentForm()` and
  saves it; the card note; `Save as default` toasts `Saved as default`.
- `PrototypeFormat.kt`: `AUTO_BUDGETS`, `autoBudget`, `autoBudgetName`, `autoLearnScale`,
  `autoBudgetLabel`; removed `AUTO_STANDARD_CHUNKS`.
- `Auto.kt`: `BUDGETS` derived from `AUTO_BUDGETS`. `DashboardScreen.kt`: labels from
  `b.label + rateNote(b.rate)`, `.chunks`. `PrototypeReport.kt`: `budgetName` delegates to
  `autoBudgetName`.
- Tests: `TrainingFormTest` (4), `automaticBudgetsOwnNameChunksRateAndRule` (+ label asserts).

**Why.** One prefs key and one form object keep the UI and the run in step; deriving the tables
from `AUTO_BUDGETS` makes a future budget change a one-line edit and lets the tests read the real
values.

**Checks and results.** Build 488: first run (3m 34s) failed only the new clamp test because the
test expected the wrong default checkpoint index; test fixed to index 1 (every 2 chunks); rerun
BUILD SUCCESSFUL in 1m 2s, 83 tests, 0 failed. Device check on build 488: the budget dropdown
showed `Standard: 128 chunks × 16 tokens (2048 tokens)` — the derived label had lost the comma
grouping of the old literal. Fix: `PrototypeFormat.autoBudgetLabel` with `Locale.US` `%,d` and
label asserts in the test; build 489 BUILD SUCCESSFUL in 3m 28s, 83 tests, 0 failed, APK
11,744,636 B, sha256 `6fa6c0e7…`. On build 488 the Training form edits
(`IMA-SGDAT`, `32` chunk tokens, max `6`) were saved and restored after a tab switch and a
relaunch; the run started from that restored form (6 chunks × 32 tokens = 192 tokens, IMA-SGDAT,
every 2 chunks, FP KV) ran 66 s (foreground service 03:27:15–03:28:21) and wrote
`RUN_1226_032715` (IMA-SGDAT, tokens 192, steps 192, last NLL 13.8263, cycles(last) 1, flips
31,996,640, 64.1 MB, VALID LAYOUT). Device check on build 489 (installed over the build-488
data): budget labels `Quick: 32 chunks × 16 tokens (512 tokens)`, `Standard: 128 chunks × 16
tokens (2,048 tokens) · learning rate ×0.5`, `Long: 512 chunks × 16 tokens (8,192 tokens) ·
learning rate ×0.5`; Training form still `IMA-SGDAT`, `1.0× (default)`, `32`, max `6`, cycles
`2`, ckpt `2`, all 8 switches on; turning `Engram hashed n-grams (48M)` and `Strict binary KV
cache (off = FP reference)` off saved at once and stayed off after a tab switch and a
force-stop/relaunch; defaults restored through the UI (`IMA-Diode`, `1.0× (default)`, `16`, `4`,
`2`, `2`, 8 switches on) and kept after a tab switch; 0 app crashes (the one crash-buffer entry
is the `uiautomator` dump helper when two dumps overlapped). Test script pitfalls fixed on the
way: dropdown items are `TextView` rows inside a `ListView` popup, and a numeric option must
match the exact text (the earlier substring `startswith('3')` matched the `32` spinner and
missed the dropdown). Release v1.28.0 (id 498352707, asset 11,744,636 B, digest
`sha256:6fa6c0e7…`); updater: before publish `Up to date: v1.28.0 (latest release: v1.27.1)`
(03:38:15), after publish `Up to date: v1.28.0 (latest release: v1.28.0)` (03:45:37); release
body PATCHed with the updater lines. Correction in v1.28.1: the 192-token run was on build 488,
not 489; the original entry had listed it under build 489.
Remaining / not verified: a Dashboard Standard run at 1.0, the Long budget, the arm64 library and
a physical phone; the Experiments definitions/I-O split is still open.

---

## 2026-12-26 — v1.27.1: audit follow-ups (visible chunks label, rateNote, synchronized config cache) and the T+184 s correction

### 1. What problem or opportunity was identified

The v1.27.0 audit (SPEC 8, DESIGN 6, CORRECTNESS 7, QUALITY 7) named one factual error and three
code gaps: the published record said the build-486 fresh Quick run reached READY at T+176 s,
but the log shows T+184 s (last RUNNING poll T+167 s); the Experiments chunks limit was only a
placeholder shown when the field is empty, so a user never saw 1..256; the ` · learning rate ×`
note text was built in `PrototypeReport.readyDetail` and again in the Dashboard spinner lambda;
`Engine.setConfig` wrote `liveFlipScale` after `withSession` returned, outside the locked call.

### 2. What was investigated

`x6q.log` (build 486 Quick run): RUNNING at T+167 s, READY at T+184 s. `ExperimentsScreen.kt`
had `setup.addRow(chunksEdit, chunkSpinner, …)` with no label. `PrototypeFormat` already owned
`rateLabel`/`normalizeScale`, so the note text belongs next to them. `Engine.setConfig` called
`withSession { Native.setConfig(it, json) }` and then set the cache; making the function
`@Synchronized` and moving the cache write into the `withSession` lambda puts the write under
the session read lock and gives concurrent callers one order (the reset swap waits on the write
lock and sets the cache to 1.0).

### 3. What changes were implemented

* `ExperimentsScreen.kt`: label `Chunks per arm (1..256), then tokens per chunk` above the row.
* `PrototypeFormat.kt`: `rateNote(scale)` ("" at 1.0, else ` · learning rate ×<rateLabel>`).
* `PrototypeReport.kt`: `readyDetail` appends `PrototypeFormat.rateNote(...)`.
* `DashboardScreen.kt`: budget labels append `PrototypeFormat.rateNote(AutoPrototype.learnScale(...))`.
* `Engine.kt`: `@Synchronized fun setConfig` with the cache write inside `withSession`.
* `app/build.gradle.kts`: versionName 1.27.1, versionCode 42.
* `PrototypeTextTest.kt`: new `rateNoteIsEmptyAtOneAndNamesOtherRates`.
* `dist/IMA-Trainer-1.27.1.apk` replaces the v1.27.0 APK; engine libraries unchanged.

### 4. Files and components affected

`ExperimentsScreen.kt`, `PrototypeFormat.kt`, `PrototypeReport.kt`, `DashboardScreen.kt`,
`Engine.kt`, `PrototypeTextTest.kt`, `app/build.gradle.kts`, `dist/IMA-Trainer-1.27.1.apk`;
docs `README.md`, `docs/{CHANGELOG,FEATURES,ARCHITECTURE,PROJECT_STATUS,TESTING,DEVELOPMENT_LOG}.md`
(plus T+184 s corrections in the v1.27.0 records and a PATCH of the v1.27.0 release body).

### 5. Why the chosen implementation was appropriate

A visible label shows the limit without tapping into the field. One `rateNote` keeps the report
and the budget label text identical to v1.27.0 (unit-tested). `@Synchronized` plus the cache
write inside the locked `withSession` needs no new lock and cannot deadlock (no other code takes
the Engine monitor). A patch release keeps the v1.27.0 APK untouched while the released binary
gets the visible label and the small fixes.

### 6. What tests or checks were performed

Build: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD SUCCESSFUL in
3m 25s, 0 warnings, 79 tests (PrototypeTextTest 54), 0 failed; APK 11,728,292 B, sha256
`08f0f693…`, versionCode 42; `adb install -r` over v1.27.0 data. Emulator API 37 x86_64 build
487: saved Standard result reads on build 42 (`app: 1.27.1 (versionCode 42)`, 128 chunks, 2,004
tokens, `learning rate ×0.5` through `rateNote`, EMA 15.318, next 8.933, top-1 3.0%, unseen
9.016 vs 9.329, checks 7/7); Experiments label read from the UI; budget labels Quick plain,
Standard/Long `· learning rate ×0.5`; fresh Quick run (512 tokens, rate 1.0, READY at T+182 s):
EMA 15.495, next 9.081, MTP 7.515, top-1 3.7%, 3.33 cycles, flips 1.11e-03, unseen 9.051 vs
9.329, 3.23 tok/s, checks 7/7, `proto_1226_025842`, no rate note, vs previous Standard: next
+0.148, EMA +0.177, top-1 +0.7%, unseen +0.035; 0 FATAL. Release v1.27.1 (id 498320407, asset
11,728,292 B, digest `sha256:08f0f693…`); updater: before `Up to date: v1.27.1 (latest release:
v1.27.0)`, after `Up to date: v1.27.1 (latest release: v1.27.1)`; v1.27.0 release body PATCHed
to T+184 s.

### 7. Results

The v1.27.0 record is corrected (T+184 s) in five docs and the v1.27.0 release body; the chunks
limit is visible on the Experiments tab; the rate-note text and the cache write have one owner
each; the Quick path reproduces the same numbers on build 487 with no rate note; the saved
Standard result still reads `learning rate ×0.5`.

### 8. What remains unresolved

One owner for the budget facts (`AutoPrototype.BUDGETS`, `AUTO_STANDARD_CHUNKS`,
`PrototypeReport.budgetName` can drift); a Dashboard Standard run at 1.0 and a Long run were not
measured; the Standard run was not repeated on v1.27.1; two concurrent `Engine.setConfig` calls
were not exercised on a device; `Experiments` still mixes definitions with I/O; the other
Training-tab settings are not restored after a tab switch; the `arm64-v8a` library was not run;
no physical phone.

---

## 2026-12-26 — v1.27.0: budget-dependent automatic learning rate (Quick 1.0, Standard/Long 0.5) and live rate cache

### 1. What problem or opportunity was identified

The v1.26.0 audit's top item: experiment 13 at the Standard budget (2,048 tokens per arm) showed
×0.5 gave the best next-token loss (8.8233 vs 9.0803 at ×1.0), but the automatic prototype still
recorded 1.0 for every budget (`AutoPrototype.LEARN_SCALE`). The audit also named three small
code items: the Training tab did a blocking `Engine.configJson()` JNI read in `build()`; the
Experiments chunks field clamped silently with no visible limit; and the 0.5× result needed
confirming in the full Dashboard pipeline (evaluation, unseen NLL, samples).

### 2. What was investigated

Experiment 13 results: at 256 and 512 tokens next-token was best at ×1.0; at 2,048 tokens ×0.5
was 0.257 below ×1.0 and 0.145 below ×0.25; the fresh Quick probe at 0.5 (v1.23.0) had no
next-token gain, lower top-1 (2.3% vs 3.7%) and higher unseen NLL (9.183 vs 9.051). Quick
therefore keeps 1.0 and the longer budgets use 0.5. `AutoPrototype.run()` set `val flipScale =
LEARN_SCALE`; `TrainingScreen.build()` called `Engine.configJson().optDouble("flipScale", 1.0)`;
all config changes go through `Engine.setConfig(json)` (Auto.kt, TrainingScreen Apply/Save/Start),
so a cache in `Engine` updated on an accepted `setConfig` and reset with a fresh session mirrors
the native session. `AutoPrototype.learnScale` is a pure function → host-testable through
`PrototypeFormat.autoLearnScale`.

### 3. What changes were implemented

* `PrototypeFormat.kt`: `AUTO_STANDARD_CHUNKS = 128`, `autoLearnScale(budgetChunks)` (1.0 below
  128 chunks, 0.5 from 128 up).
* `Auto.kt`: `AutoPrototype.learnScale(maxChunks)` (KDoc with the evidence) replaces
  `LEARN_SCALE`; `run()` uses `learnScale(maxChunks)`.
* `DashboardScreen.kt`: spinner labels add `· learning rate ×0.5` for Standard and Long (using
  `PrototypeFormat.rateLabel`); the card text names the rates.
* `Engine.kt`: `@Volatile var liveFlipScale` (set in `setConfig` when the engine accepts the
  config, normalized; reset to 1.0 in `resetSession`).
* `TrainingScreen.kt`: spinner starts at `PrototypeFormat.rateChoiceIndex(Engine.liveFlipScale)`.
* `ExperimentsScreen.kt`: chunks hint `1..256 chunks`.
* `app/build.gradle.kts`: versionName 1.27.0, versionCode 41.
* `PrototypeTextTest.kt`: new `automaticLearnScaleIsOneForQuickAndHalfForStandardAndLong`.
* `dist/IMA-Trainer-1.27.0.apk` replaces the v1.26.0 APK; engine libraries unchanged.

### 4. Files and components affected

`PrototypeFormat.kt`, `Auto.kt`, `DashboardScreen.kt`, `Engine.kt`, `TrainingScreen.kt`,
`ExperimentsScreen.kt`, `PrototypeTextTest.kt`, `app/build.gradle.kts`,
`dist/IMA-Trainer-1.27.0.apk`; docs `README.md`,
`docs/{CHANGELOG,FEATURES,ARCHITECTURE,PROJECT_STATUS,TESTING,DEVELOPMENT_LOG}.md`.

### 5. Why the chosen implementation was appropriate

The rate rule lives in pure `PrototypeFormat` next to `RATE_CHOICES` and is unit-tested;
`AutoPrototype` keeps the policy entry point (`learnScale`) so the reason stays next to the
budgets. The rate is still recorded in the result and the existing `readyDetail` note handles
the display. Caching the accepted `flipScale` in `Engine` removes the UI-thread JNI call while
keeping the spinner truthful (all config writes pass through `setConfig`, a fresh session is
1.0). Showing the rate in the budget label makes the automatic choice visible before a run.

### 6. What tests or checks were performed

Build: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD SUCCESSFUL in
4m 7s, 0 warnings, 78 tests (PrototypeTextTest 53), 0 failed; APK 11,728,128 B, sha256
`2f9822b5…`, versionCode 41, cert `ee3194a2…`; `adb install -r` over v1.26.0 data. Emulator API
37 x86_64 build 486: saved Dashboard result read on the new build (`app: 1.27.0 (versionCode
41)`, unchanged numbers, no rate note); fresh Quick run (512 tokens, rate 1.0, READY at T+184 s; last RUNNING
poll T+167 s): EMA 15.495, next 9.081, MTP 7.515, top-1 3.7%, 3.33 cycles, flips 1.11e-03, unseen 9.051 vs
9.329, 3.18 tok/s, checks 7/7, `proto_1226_021028`, no rate note, vs previous Quick +0.000;
fresh Standard run (128 chunks, 2,004 tokens of max 2,048, rate ×0.5, READY at T+659 s): EMA
15.318, next 8.933, MTP 7.387, top-1 3.0%, MTP top-1 0.1%, 3.30 cycles, flips 5.56e-04, engram
0.367, unseen 9.016 (13.01 bits/token) vs 9.329, 3.12 tok/s, 5,039 ms/chunk, checks 7/7,
`proto_1226_022006` (64.1 MB, weights 32,000,000 B + manifest ok), report `learning rate ×0.5`,
vs previous Quick: next −0.148, EMA −0.177, top-1 −0.7%, unseen −0.035; Training-tab spinner
0.5× → `Apply config` → tab switch → 0.5×, restored 1.0× (default); 0 FATAL. GitHub release
v1.27.0 (id 498298161, asset 11,728,128 B, digest `sha256:2f9822b5…`); updater: first check 29 s
after publish still read `latest release: v1.26.0`, second check `Up to date: v1.27.0 (latest
release: v1.27.0)`.

### 7. Results

The Standard-budget finding holds in the full Dashboard pipeline: Standard at 0.5× gives EMA
15.318, next-token 8.933, unseen NLL 9.016 (0.313 below the uniform reference 9.329) and checks
7/7, better than Quick on next-token (0.148), EMA (0.177) and unseen NLL (0.035); top-1 is lower
(3.0% vs 3.7%), consistent with experiment 13 where ×0.5 also had the lower top-1 at 2,048
tokens (2.3% vs 3.3%). The flip rate is half of Quick's, matching the 0.5 multiplier. The Quick
run reproduces the earlier numbers exactly, so the 1.0 path is unchanged.

### 8. What remains unresolved

A Dashboard Standard run at 1.0 was not measured (the control is experiment 13's ×1.0 arm, with
a different mask and split); the Long budget at 0.5 is a setting choice and was not run (about
44 minutes); a nonzero masked MTP top-1 (0.1% here) needs more runs; a rate schedule is
untested; the Experiments chunks hint was not viewed on screen; `Experiments` still mixes
static definitions with I/O; the other Training-tab settings are not restored after a tab
switch; the `arm64-v8a` library was not run; no physical phone.

---

## 2026-12-26 — v1.26.0: experiment 13 at the Standard budget (2,048 tokens per arm), tested armMaskNote, chunks up to 256

### 1. What problem or opportunity was identified

The v1.25.0 audit (SPEC 7, DESIGN 7, CORRECTNESS 6, QUALITY 7) named one measurement gap and
several small code gaps: the Standard-budget experiment-13 run (the open question the control
exists for: does a lower learning rate help at a real budget, after 256 and 512 tokens showed
no next-token gain at ×1.0's expense?); the `NOT masked` arm row had no test and no pure
helper; `maskError` repeated "all 256,000 ids" in the row; `armSummary` formatted without
`Locale.US`; `rateChoiceIndex` ties were untested and the rate test was long. The experiment
chunks field was capped at 64 chunks, so a Standard-size 128×16 budget could not be entered.

### 2. What was investigated

`ExperimentsScreen.runExp` read `chunksEdit` with `coerceIn(1, 64)`; with 128×16 = 2,048 tokens
(the Dashboard Standard budget) it needed 128 chunks. The arm row text lived inline in
`ExperimentsScreen.armSummary` and could not be host-tested; `PrototypeFormat` already owned
`vocabLabel` and the scale rules, so the mask note belongs there. `rateChoiceIndex`'s explicit
loop and `minByOrNull` both keep the first minimum, so ties (3.0, 0.375) resolve the same way.
The v1.25.0 experiment-13 results (256 and 512 tokens) were in `experiments/results.json`.

### 3. What changes were implemented

* `PrototypeFormat.kt`: new `armMaskNote(o)` (masked / NOT masked with or without `maskError` /
  empty without `vocabMaskHi`); `rateChoiceIndex` uses `RATE_CHOICES.indices.minByOrNull { … }`.
* `Experiments.kt`: stored `maskError` shortened to "stream unreadable or id range not maskable".
* `ExperimentsScreen.kt`: `armSummary` uses `PrototypeFormat.armMaskNote(o)` and
  `String.format(Locale.US, …)` (new `java.util.Locale` import); `runExp` accepts 1..256 chunks.
* `app/build.gradle.kts`: versionName 1.26.0, versionCode 40.
* `PrototypeTextTest.kt`: new `armMaskNoteCoversAllArmKinds`; the rate test loops over
  `RATE_CHOICES` and covers the ties.
* `dist/IMA-Trainer-1.26.0.apk` replaces the v1.25.0 APK; engine libraries unchanged.

### 4. Files and components affected

`PrototypeFormat.kt`, `Experiments.kt`, `ExperimentsScreen.kt`, `PrototypeTextTest.kt`,
`app/build.gradle.kts`, `dist/IMA-Trainer-1.26.0.apk`; docs `README.md`,
`docs/{CHANGELOG,FEATURES,ARCHITECTURE,PROJECT_STATUS,TESTING,DEVELOPMENT_LOG}.md`.

### 5. Why the chosen implementation was appropriate

Moving the note into `PrototypeFormat` gives one tested owner next to `vocabLabel`, and the row
can no longer drift from stored results. `Locale.US` fixes a real display bug on comma-decimal
locales. Raising the chunks cap to 256 unlocks Standard- and Long-size experiment budgets
without touching the engine. The 2,048-token run uses the published pipeline with no rebuild
change to the experiment definition.

### 6. What tests or checks were performed

Build: `./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest` BUILD SUCCESSFUL in
3m 38s, 0 warnings, 77 tests (PrototypeTextTest 52), 0 failed; APK 11,727,416 B, sha256
`659a9d87…`, versionCode 40, cert `ee3194a2…`; `adb install -r` over v1.25.0 data. Emulator API
37 x86_64 build 485: Dashboard saved result unchanged (`app: 1.26.0 (versionCode 40)`, EMA
15.495, next 9.081, top-1 3.7%, unseen 9.051 vs 9.329 (ln 11,262)); experiment 13 with chunks
`128` × 16 tokens = 2,048 tokens per arm (mask 11,259 ids), `Finished: done` at T+1,820 s:
×1.0 total 15.7224 · next 9.0803 · MTP 7.6410 · 2.75 cycles · 3.595 tok/s · top-1 3.3% · flips
1.11e-03; ×0.5 15.4197 · 8.8233 · 7.6953 · 3.62 · 2.963 · 2.3% · 5.54e-04; ×0.25 15.4928 ·
8.9681 · 7.5488 · 4.00 · 3.468 · 5.7% · 2.79e-04 (MTP top-1 0.0%, scope 0.5/3.3/1.4%, boundary
0.7/1.1/0.9%, 0 FATAL); arm rows read `· loss masked to 11,259 ids`; relaunch: all three #13
results read correctly with old notes. GitHub release v1.26.0 (id 498258882, asset 11,727,416 B,
digest `sha256:659a9d87…`); updater: before `Up to date: v1.26.0 (latest release: v1.25.0)`,
after `Up to date: v1.26.0 (latest release: v1.26.0)`.

### 7. Results

This is the first positive learning-rate result on real text. At the Standard budget (2,048
tokens per arm) ×0.5 gives the best next-token loss (8.8233 vs 9.0803 at ×1.0, −0.257 nats, and
vs 8.9681 at ×0.25, −0.145), the lowest total loss and half the flip rate, but its top-1 is
lower (2.3% vs 3.3% at ×1.0); ×0.25 gives the best top-1 (5.7%), the lowest MTP (7.5488) and a
quarter of the flip rate; MTP is highest at ×0.5 (7.6953). At 256 and 512 tokens the lower
rates cut the total EMA/MTP and flip rate but next-token was best at ×1.0. The gain appears
between 512 and 2,048 tokens on this stream (experiment arm config, fresh start).

### 8. What remains unresolved

The automatic prototype still records 1.0: the finding comes from experiment arms (no
evaluation, unseen NLL or samples). Next: a Dashboard Standard prototype run at 0.5× (probe or
budget-dependent rate) to confirm the gain in the full pipeline, then let Standard/Long use
0.5× if it holds. A nonzero masked `MTP top-1` on a device is still unseen; a rate schedule is
untested; the `NOT masked` path has a unit test but was not triggered on a device; the Long-size
budget (256 chunks × 32 tokens) was not run; experiments 1–12 were not re-run; the `arm64-v8a`
library was not run; no physical phone.

v1.26.0 audit (docs and two code comments only; the released APK was not rebuilt; SPEC 7,
DESIGN 6, CORRECTNESS 6, QUALITY 7): the auditor re-ran `PrototypeTextTest` (52 tests, 0 failed),
confirmed the commit contents, the unchanged engine libraries, the APK and release asset, the
experiment/updater logs and the new `armMaskNote`/`Locale.US`/`maskError`/1..256 cap behavior.
Fixed: the ×0.5-vs-×0.25 delta (0.145, was 0.112 in four docs and the release body), the
"highest MTP" sentence (×0.5 has the highest MTP, 7.6953), the tie-rule comment (a tie keeps the
earlier offer in `RATE_CHOICES`, not "the smaller rate") in `rateChoiceIndex` and its test, the
×0.5 top-1 caveat, and the GitHub release body of v1.26.0. Open for v1.27.0: the Dashboard
Standard run at 0.5× (a probe, or a budget-dependent rate) to apply the finding to the automatic
prototype; splitting the `Experiments` static definitions from the I/O; the blocking
`Engine.configJson()` read in `TrainingScreen.build()`; a visible hint for the 1..256 chunks
limit; trimming the repeated arm numbers to the canonical table in `docs/TESTING.md`.

---

## 2026-12-26 — v1.25.0: v1.24.0 audit follow-ups and experiment 13 at 512 tokens per arm

### 1. What problem or opportunity was identified

The v1.24.0 audit (SPEC 8, DESIGN 7, CORRECTNESS 8, QUALITY 6) named code gaps and one
measurement gap: (a) the Training-tab rate spinner reset to 1.0× on a tab switch while the
native session kept the applied rate; (b) the offered rates lived in two places
(`TrainingScreen.SCALE_VALUES` and experiment 13's hard-coded arms); (c) a failed
`streamVocabMask` (returns 0) left an arm scoring all 256,000 ids with no marker, and
`armSummary` printed the raw count `11259`; (d) `unseenSummary` had four branches that can be
one, the `jni.cpp` comment still said experiments never pass `vocabMaskHi`, and the experiment
note quoted the Dashboard run without naming it; (e) the 256-token experiment-13 run could not
say whether the lower rate's MTP/top-1 gains survive at a larger budget.

### 2. What was investigated

`TrainingScreen.build()` created the spinner with the default index 0 and never read the
session config; `Engine.configJson()` already returns `modelConfigJson` of the live session
(`flipScale` included) and `Engine.init` creates the session at app start, so a read in
`build()` is safe and short. `Experiments.kt` built experiment 13's arms by hand and
`ExperimentsScreen.armSummary` appended the raw `mask` integer. `PrototypeFormat` already owned
`normalizeScale`/`rateLabel`/`vocabLabel`; the engine rule for the spinner restore is the
nearest offered rate after `normalizeScale` (the only writers are the spinner and
`AutoPrototype.LEARN_SCALE` = 1.0, so a match exists in practice). The audit allowed a docs-only
pass, but the code items were small, so they were done in a v1.25.0 build together with the
larger measurement.

### 3. What changes were implemented

* `PrototypeFormat.kt`: `RATE_CHOICES` (1.0, 0.5, 0.25, 0.125, 2.0, 4.0), `RATE_EXPERIMENT`
  (subset 1.0, 0.5, 0.25), `rateChoiceLabel` ("1.0× (default)", "0.5×", "2×", "4×"),
  `rateArmLabel` ("×1.0 (default)", "×0.5"), `RATE_CHOICE_LABELS`, `rateChoiceIndex`
  (closest offer after `normalizeScale`); `unseenSummary` reduced to one `when` expression
  producing `(uniform, ln)` and a single format (same output as before).
* `TrainingScreen.kt`: the spinner starts at `rateChoiceIndex(Engine.configJson()
  .optDouble("flipScale", 1.0))`; `buildConfigJson` reads `PrototypeFormat.RATE_CHOICES`; the
  private `SCALE_VALUES`/`SCALE_LABELS` companion is removed.
* `Experiments.kt`: experiment 13 arms come from `PrototypeFormat.RATE_EXPERIMENT.map { ... }`
  with `rateArmLabel`; the note names the quoted Dashboard run (512-token fresh Quick run,
  mask 11,262, 32×16, total EMA 14.842 against 15.495, no next-token gain, different config and
  mask) and the NOT-masked marker; `run()` stores `maskError` when `maskHi == 0`.
* `ExperimentsScreen.kt`: `armSummary` prints `· loss masked to ${vocabLabel(mask)} ids` or
  `· NOT masked (all 256,000 ids: <maskError>)`.
* `engine/src/jni.cpp`: comment on the `vocabMaskHi` callers updated (comment only);
  `libima_engine.so` rebuilt for both ABIs.
* `app/build.gradle.kts`: versionName 1.25.0, versionCode 39.
* `PrototypeTextTest.kt`: new `rateChoicesHaveOneOwnerAndRestoreFromTheEngineConfig`; the
  experiment-13 test also checks the labels and the note.

### 4. Files and components affected

`PrototypeFormat.kt`, `TrainingScreen.kt`, `Experiments.kt`, `ExperimentsScreen.kt`,
`engine/src/jni.cpp`, `app/src/main/jniLibs/{x86_64,arm64-v8a}/libima_engine.so`,
`app/build.gradle.kts`, `PrototypeTextTest.kt`, `dist/IMA-Trainer-1.25.0.apk`; docs `README.md`,
`docs/{CHANGELOG,FEATURES,ARCHITECTURE,PROJECT_STATUS,TESTING,DEVELOPMENT_LOG}.md`.

### 5. Why the chosen implementation was appropriate

One list (`RATE_CHOICES`) next to the existing scale rules removes the duplicate and keeps the
engine clamp in one place; the subset keeps experiment 13 to its three rates. Restoring the
spinner from the live session config tells the truth about the session (no hidden state in
prefs; an unapplied choice is still not saved, like the other Training-tab settings). Marking an
arm `NOT masked` keeps the result honest when the stream read fails instead of promising an
ln(mask) scale. The 512-token budget doubles the v1.24.0 run and fits a ~8-minute emulator run.

### 6. What tests or checks were performed

`./gradlew --no-daemon :app:assembleRelease :app:testDebugUnitTest`: BUILD SUCCESSFUL in 3m 57s,
0 warnings, 76 tests (PrototypeTextTest 51), 0 failed. APK 11,727,092 B, sha256 `d56493b3…`,
versionCode 39, cert `ee3194a2…`, packaged libs 1,243,624 / 1,218,008 bytes; `adb install -r`
over v1.24.0 data. Emulator API 37 x86_64 build 484: Dashboard saved result unchanged; spinner
sync (fresh 1.0× → 0.5× → Apply → tab switch → 0.5× → reset 1.0× → Apply → tab switch → 1.0×
(default)); experiment 13 at 32×16 = 512 tokens per arm in 466 s (mask 11,259 ids): ×1.0 total
15.2047 · next 9.0706 · top-1 3.5% · flips 1.11e-03; ×0.5 15.0106 · 9.1319 · 3.3% · 5.56e-04;
×0.25 14.6814 · 9.1955 · 5.7% · 2.78e-04 (MTP 7.3887 → 7.3943 → 7.0138, MTP top-1 0.0%, 0
FATAL); relaunch: both result cards read correctly (both `#13` rows with their masked arm
lines; the note texts were read before the relaunch). GitHub release v1.25.0 (id
498216858, asset 11,727,092 B, digest `sha256:d56493b3…`); updater: before `Up to date: v1.25.0
(latest release: v1.24.0)`, after `Up to date: v1.25.0 (latest release: v1.25.0)`.

### 7. Results

Lower rates again cut the flip rate (exactly half and quarter) and the total EMA (mostly MTP);
×0.25 gave the best top-1 (5.7% vs 3.5% at ×1.0). But the next-token loss was best at ×1.0 at
512 tokens as at 256 (9.0706 vs 9.1319 vs 9.1955; 9.2594 vs 9.3235 vs 9.3363). The automatic
Dashboard default therefore stays 1.0 (`AutoPrototype.LEARN_SCALE`), and the control stays a
manual choice for experiments.

### 8. What remains unresolved

A 2,048-token-per-arm run (Standard 128×16) or a masked Dashboard Quick/Standard pass at 0.5×;
a rate schedule (warm-up/decay); a nonzero masked `MTP top-1` on a device (0.0% in all arms so
far); the `NOT masked` fallback has no test and was not triggered on a device; the mask note
should move to a tested `PrototypeFormat` helper; the stored `maskError` repeats "all 256,000
ids"; `armSummary` has no `Locale.US`; other Training-tab settings are still not restored after
a tab switch; experiments 1–12 were not re-run on the new library; the `arm64-v8a` library was
not run; no physical phone.

v1.25.0 audit (docs-only pass; the released APK was not rebuilt; SPEC 7, DESIGN 7, CORRECTNESS
6, QUALITY 7): the auditor confirmed the build log, the `.so` sizes/hashes (21 exported `Java_*`
symbols each), the APK/cert/libs, the live release asset and digest, every experiment, relaunch
and updater number, the spinner restore both ways and the `unseenSummary` equivalence. Fixed in
docs: the stale "audit follows" placeholder, the relaunch claim (notes were read before the
relaunch), the "unit-test level" wording for the `NOT masked` branch (no test exists) and the
`Java_*`/`JNIEXPORT` wording. Recorded for v1.26.0: the Standard-budget experiment-13 run (the
top next step), a tested `PrototypeFormat` mask-note helper, shorter `maskError`, `Locale.US` in
`armSummary`, `rateChoiceIndex` tie tests, and the `Experiments` static-defs/I/O mix.

---

## 2026-12-26 — v1.24.0: learning-rate scale in the app (Training tab, experiment 13), setConfig threshold fix

### 1. What problem or opportunity was identified

The v1.23.0 audit gave SPEC 6: the engine had a learning-rate multiplier, but no in-app workflow
could send it, so the research loop that motivated the knob had no phone path. The same audit
found that `Model::setConfig` re-applied the learning-rate bases on every call and that
`BinaryOptimizer::setBase` resets the adaptive threshold `theta_`, so a mid-session `Apply config`
silently reset Diode/PBF/SGDAT adaptation. Two small Kotlin edges were named too: `unseenSummary`
could mix a stored NLL with the wrong "(ln …)" label, and `rateLabel` duplicated part of the
engine normalization rule.

### 2. What was investigated

* `TrainingScreen.kt`: `buildConfigJson()` feeds `Apply config` and `Start training`; the engine
  session keeps the applied config, so a spinner there reaches real training.
* `Experiments.kt`: arms are static `(label, configJson)` pairs; experiment 13 needs a masked
  loss for a stream whose vocabulary size is unknown at definition time, so the mask must be
  computed at run time from the token file (internal file or SAF document).
* `optimizer.cpp` / `model.cpp`: `configure()` keeps old bases, `setBase` writes base and theta;
  Diode sets theta = clamp(base*(0.5+cond), base*0.25, base*4) per step, so theta differs from
  base right after the first chunk — a good observable for the selftest.

### 3. What changes were implemented

* Engine: `setConfig` saves the old scale first, then calls `applyLearnRates()` only when the
  optimizer or `flipScale` changed; new `Model::learnThreshold(tensorId)`. Host selftest block 6
  adds a trained model, a repeated `setConfig` (theta kept) and a 0.5× `setConfig` (base and theta
  reset). JNI unchanged.
* Training tab: `Learning-rate scale (flipScale; 1.0 = original bases)` spinner (1.0×, 0.5×, 0.25×,
  0.125×, 2×, 4×) written into `buildConfigJson()`; the duplicate `Engine.setConfig` call in
  `startTraining` is removed.
* Experiments: `Arm.maskToStream`; `Experiments.streamMask(InputStream)` (first 2,000,000 int32 LE
  tokens, highest id + 1 when in 2..255,999 else 0); `streamVocabMask(ctx, tf)`; `run()` adds
  `vocabMaskHi` to the config for such arms and stores it in the result; `armSummary` appends
  `· loss masked to N ids`; experiment 13 `Learning rate ×1.0 vs ×0.5 vs ×0.25` with a note.
* Kotlin: `PrototypeFormat.SCALE_MIN/SCALE_MAX/normalizeScale`, `rateLabel` uses it,
  `unseenSummary` takes value and label from one source, `readyDetail` normalizes the stored
  `flipScale` and drops the redundant `has` guard.

### 4. Files affected

`engine/include/ima/model.hpp`, `engine/src/model.cpp`, `engine/host/host_main.cpp`,
`app/src/main/java/com/iqmax/ima/{TrainingScreen,Experiments,ExperimentsScreen,PrototypeFormat,PrototypeReport}.kt`,
`app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts`, prebuilt
libraries, `dist/`, docs.

### 5. Why this implementation

The Training-tab spinner reuses the existing config path (no new JNI, one JSON key that defaults
to 1.0). The experiment's mask is derived from the stream at run time so the same 13-arm table
stays static and the loss is comparable to the Dashboard's masked numbers. The `setConfig` change
is the smallest form of "apply only when needed" and keeps the constructor path (which always
applies the bases once).

### 6. What tests or checks were performed

Host `selftest 16` (exit 0) and `learn 8 1 diode 4096`; Gradle `testDebugUnitTest assembleRelease`
(75 tests, 0 warnings); emulator API 37 build 483: saved Dashboard result, Training-tab 0.5×
run, experiment 13 run (3 arms, 16×16 tokens, 327 s), re-open of the recorded experiment result,
updater before/after.

### 7. Results

* Engine: `thetaMoved=yes thetaKept=yes thetaReset=yes check=ok`; `learn 8 1 diode 4096` equals
  the v1.22.0/v1.23.0 numbers (lossNext 8.97663, flips 702274, evalNll 8.73243).
* Training tab 0.5×: done in 29 s, 4 / 4 chunks, 64 tokens, EMA 17.2416, next-token 13.2228,
  flip rate 3.965e-04, 2.3760 tok/s. (Full-vocab loss, not comparable with the masked prototype.)
* Experiment 13 (masked to 11,259 ids, uniform 9.329, fresh start, 256 tokens; full table in
  `docs/TESTING.md` §v1.24.0): ×1.0 total 15.0296 · next 9.2594 · top-1 1.6% · flips 1.07e-03;
  ×0.5 14.5433 · 9.3235 · 2.3% · 5.32e-04; ×0.25 14.0160 · 9.3363 · 4.3% · 2.70e-04 (MTP 7.1140 →
  6.6500 → 6.3971). Lower rates cut the total EMA (MTP) and raised top-1, but next-token was best
  at ×1.0. The automatic default stays 1.0.
* Dashboard saved result unchanged; updater `Up to date: v1.24.0 (latest release: v1.24.0).`;
  released as v1.24.0 (release id 498186769, build 483, `9d60fa86…`, asset 11,726,100 B).

### 8. What remains unresolved

The rate lever is now usable and measured in-app, but no setting beat ×1.0 on next-token loss
at 256 tokens; Standard and Long budgets, a rate schedule and the masked Quick run at 0.5 with
the new engine remain unmeasured; experiments 1–12 were not re-run on the new library; a
nonzero masked `MTP top-1` on a device is still unseen (0.0% in all three arms); the
Training-tab spinner resets on a tab switch like the other Training-tab settings (not saved);
the arm64 library was not run; no physical phone. Two build attempts that ran concurrently
against `app/build` failed with toolchain errors (no source cause; the single build after them
succeeded).

v1.24.0 audit (docs-only pass; the released APK was not rebuilt; SPEC 8, DESIGN 7, CORRECTNESS
8, QUALITY 6): the auditor confirmed the selftest, the golden 1.0 numbers, the APK contents and
all device numbers. Fixed in docs: the stale "experiments keep the full-vocab loss" statements
(experiment 13 masks), the "12 experiments" count and the repeated arm table (canonical in
`docs/TESTING.md` §v1.24.0). Open, recorded in `docs/PROJECT_STATUS.md`: a larger-budget
experiment 13 or masked Dashboard run at 0.5×; reading the Training-tab rate back from the
engine config on rebuild; an explicit "not masked" marker when `streamVocabMask` fails; one
owner for the offered rates; the `jni.cpp` comment and the experiment-13 note wording.

---

## 2026-12-26 — v1.23.0: learning-rate multiplier flipScale, learning-rate study, mask follow-ups

### 1. What problem or opportunity was identified

v1.22.x measured the loss honestly (masked to the built vocabulary) but did not improve it: a
fresh Quick run (512 tokens) sat close to the uniform guess (next-token 9.081 vs ln 11,262 = 9.329)
and a second pass over the same data did not lower it. The v1.22.1 audit named the next lever as
priority 2, "the learning itself": the weight-update rule, a learning-rate change or schedule, or
more tokens. It also left three latent Kotlin follow-ups: `vocabMask(256000)` returned 256,000,
`lossRange` duplicated the mask rule, and `evalUniformLabel` duplicated state next to
`evalUniformNll`.

### 2. What was investigated

* `engine/src/optimizer.cpp`: the binary optimizer keeps a per-tensor base flip probability `base`
  (default 1/512), set from `model.cpp` per tensor name (emb.codebook 1/16, emb.up 1/64,
  out_mix./mtp./acl./mem. 1/128, ctrl. 1/256, else 1/512) and three rules: IMA-Diode, IMA-PBF,
  IMA-SGDAT. The three rules and the base were both candidates for the learning rate.
* Model spec, weights, checkpoints and generation had to stay unchanged: any experiment must be a
  config knob whose default reproduces the old behavior byte for byte.

### 3. What changes were implemented

* Engine: `ModelConfig.flipScale = 1.0f`; `Model::applyLearnRates()` builds the per-tensor bases
  from the names times `cfg_.flipScale` and calls the optimizer's `setBase` (constructor and
  `setConfig`); `Model::setConfig` maps non-finite or <= 0 to 1.0 and clamps to 0.0625..16;
  `Model::learnBase(tensorId)` exposes a tensor's effective base. `jni.cpp` reads `flipScale`
  (absent = 1.0) and reports it in `modelConfigJson`. Host `learn` takes a 6th `flipScale`
  argument; selftest block 6 checks default 0.0625 (emb.codebook), 4× → 0.25, 0/NaN → 1, clamp 16;
  block 5 adds a `vocabMask(kVocab)` check.
* Kotlin: `PrototypeFormat.rateLabel(scale)`, `idsFromLabel(label)` (parse `"11,262"` → 11262, 0
  when invalid or outside 2..256,000); `unseenSummary` derives the uniform NLL from
  `evalUniformLabel` via `idsFromLabel` (label wins, then stored `evalUniformNll`, then
  `UNIFORM_NLL`); `AutoPrototype` writes only `evalUniformLabel`; `vocabMask` returns 0 for
  `vocabSize >= VOCAB_SIZE`; `PrototypeReport.lossRange` uses `normalizeMask`; `AutoPrototype`
  records `flipScale` (`LEARN_SCALE`, 1.0) and `readyDetail` appends `· learning rate ×<value>`
  when the stored value is not 1.0.
* `libima_engine.so` rebuilt for both ABIs, APK rebuilt, version 1.23.0 / versionCode 37.

### 4. Files affected

`engine/include/ima/model.hpp`, `engine/src/model.cpp`, `engine/src/jni.cpp`,
`engine/host/host_main.cpp`, `app/src/main/java/com/iqmax/ima/{Auto,PrototypeFormat,PrototypeReport}.kt`,
`app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts`, the prebuilt
libraries, `dist/`, and the docs.

### 5. Why this implementation

A single multiplier on the existing per-tensor bases needs no new optimizer state, keeps the
256,000,000-parameter spec and the packed weights identical, and is one config key that older
callers omit (1.0 = old behavior). It also makes the optimizer comparison possible with the same
harness argument.

### 6. What tests or checks were performed

Host harness `selftest 16` (exit 0, block 6 `check=ok`), then eight host `learn` runs (diode
×1.0/0.5/0.25/0.125/4/16, PBF ×1.0, SGDAT ×1.0) on the repeating 8-token pattern masked to 4096
ids. Gradle `testDebugUnitTest assembleRelease` twice (build 481 with 0.5 as a probe, build 482
with 1.0 as the release); 71 tests, 0 warnings. Emulator API 37: build 481 saved v1.22.1 result +
fresh Quick run at 0.5 + Training-tab Start; build 482 saved 0.5 result + fresh Quick run at 1.0;
updater before/after.

### 7. Results

* Host (uniform 8.318; full table in `docs/TESTING.md` §v1.23.0): lower rates ended below
  uniform — ×0.5 eval 7.860, ×0.25 7.987, ×0.125 8.049, SGDAT ×1.0 8.026; ×1.0 8.336 and PBF
  8.338 did not improve; ×4 8.493 and ×16 9.240 were worse. Lower rate learns the repeating
  pattern below uniform; higher rate destabilizes.
* Device, fresh Quick (512 real tokens, uniform 9.329): ×0.5 (build 481): EMA 14.842 (from
  15.495), MTP 7.129 (from 7.515), ACL scope 5.071 (from 6.435), boundary 5.480 (from 6.537),
  but next-token 9.084 (from 9.081), top-1 2.3% (from 3.7%), MTP top-1 0.1%, depth 4.00 (from
  3.33), unseen NLL 9.183 (from 9.051), 7/7 checks. So the host gain was memorizing a tiny
  repeating cycle, not general next-token learning; on real text the lower rate moved only the
  auxiliary heads. The automatic default stays 1.0.
* Release build 482 fresh Quick: EMA 15.495, next-token 9.081, MTP 7.515, top-1 3.7%, MTP top-1
  0.0%, unseen 9.051 (ln 11,262), 7/7 checks, no rate note; the saved 0.5 result shows `· learning
  rate ×0.5`. Training-tab Start (1.0): EMA 18.9041, next-token 12.4075, top-1 1.56%, 0 FATAL.
  Updater: `Up to date: v1.23.0 (latest release: v1.23.0).`

### 8. What remains unresolved

The learning-rate lever is measured but not a win on real data at 512 tokens: multipliers other
than 0.5 were not run on the device; a larger masked budget at a lower rate, a decay schedule and
other update rules remain untested; the masked `MTP top-1` was nonzero on a device only on the
0.5 probe build (0.1%); the Experiments tab was not run on a device with the new library; no
physical phone.

v1.23.0 audit (docs-only pass; the released APK was not rebuilt; SPEC 6, DESIGN 7, CORRECTNESS 7,
QUALITY 7): the auditor confirmed the 1.0 equivalence against the v1.22.0 harness, the packaged
`flipScale` string, the single APK in `dist/` and all documented numbers. Gaps, recorded in
`docs/PROJECT_STATUS.md`: no in-app workflow sends `flipScale` yet (an experiment arm or
Training-tab control is the next step); `Model::setConfig` re-applies the bases on every call and
`setBase` resets the adaptive threshold; `unseenSummary` can mix a stored masked NLL with the
`ln 256,000` label when the stored label is invalid; `rateLabel` does not clamp; the host table
now lives only in `docs/TESTING.md`.

---

## 2026-12-26 — v1.22.1: masked MTP top-1 metric, one mask owner, Training-tab note

### 1. What problem or opportunity was identified

The v1.22.0 audit named six follow-ups so the new loss measurement would be consistent and honest
everywhere: "MTP top-1" in the accuracy line was still an argmax over all 256,000 ids next to a
masked top-1; the mask-validity rule and the "256,000" label were copied across several Kotlin
places; the stored `evalMaskHi` key was never read; the Training tab showed its full-vocab loss
with no note; the host selftest used fixed thresholds and did not check boundary masks, the
masked MTP metric or an out-of-mask target; and the Training-tab JNI default path (mask key
absent = off) had not been run on a device with the new library.

### 2. What was investigated

* `Model::mtpForward` (engine/src/model.cpp) set `lastMtpTop1_[p] = argmax(lg, kVocab)`;
  `trainStep` copied it to `StepMetrics::mtpTop1` for the accuracy aggregate, and
  `Model::generate` (model_infer.cpp) also read `lastMtpTop1_` as the draft pick (re-picked inside
  `[lo, hi)` when a mask is active). One value served two purposes, so the metric could not
  simply be changed.
* Kotlin mask sites: Auto.kt (`maskHi` = vocabSize > SAMPLE_VOCAB_MIN; evaluator `vocabMaskHi >= 2`),
  PrototypeReport.kt (history, `lossRange`, `previousLine`, `readyDetail`) and
  PrototypeFormat.kt (`UNIFORM_NLL`, label default). The engine normalizes the mask in
  `Model::setConfig` / `vocabLimit()`: 2..256,000 is a mask, anything else is 0 (off).
* TrainingScreen.kt build order (Run control card, then Live metrics card with the loss charts)
  and the c1.log script failure (the note is below the Start button, so the first script's
  downward search missed the button).

### 3. What changes were implemented

* Engine: new member `lastMtpMetricTop1_[3]`; `mtpForward` fills it with `argmax(lg, vocabLimit())`
  when the mask is active (full-head `top` otherwise) and keeps `lastMtpTop1_` unchanged;
  `trainStep` reports `lastMtpMetricTop1_` in `StepMetrics::mtpTop1`.
* Host harness selftest block 5 rewritten: `invalid(v)` checks 0, 1, kVocab + 1 and -5 are
  normalized to off; `kVocab` is a valid full-range mask; thresholds compare against ln(mask)
  (`maskedEval < unif + 1.0`, `fullEval > maskedEval + 2.0`); one masked `forwardToken` +
  `trainStep(update=false)` checks `mtpTop1[p]` stays inside the mask; a wide chunk
  (`makeTokens(16, kVocab)`) must give finite values above uniform in `evaluateChunk` and
  `runChunk`.
* Kotlin: PrototypeFormat gains `VOCAB_SIZE = 256000`, `VOCAB_LABEL = "256,000"`, `MASK_MIN = 2`,
  `normalizeMask`, `lossMask`, `vocabMask`, `evalMask`, `vocabLabel` (all mirroring the engine
  rule); `UNIFORM_NLL` uses `VOCAB_SIZE`, `unseenSummary` uses `VOCAB_LABEL`; Auto.kt uses
  `vocabMask` and `evalMask`, writes `evalUniformLabel` via `vocabLabel` and no longer writes
  `evalMaskHi`; PrototypeReport uses `lossMask`/`vocabLabel`/`VOCAB_LABEL` in history,
  `lossRange`, `previousLine`, `readyDetail`.
* TrainingScreen: a dim line under the loss EMA chart: "Loss covers all 256,000 output ids
  (uniform guess ln 256,000 = 12.453). The automatic prototype on the Dashboard masks its loss to
  the built vocabulary."
* Tests: five new PrototypeTextTest cases for the helpers and mask-1 handling (44 total);
  `app/build.gradle.kts` 1.22.1 / 36. `libima_engine.so` rebuilt for both ABIs.

### 4. Which files and components were affected

* `engine/include/ima/model.hpp`, `engine/src/model.cpp`, `engine/src/model_train.cpp`,
  `engine/host/host_main.cpp`
* `app/src/main/jniLibs/x86_64/libima_engine.so`, `app/src/main/jniLibs/arm64-v8a/libima_engine.so`
* `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt`, `Auto.kt`, `PrototypeReport.kt`,
  `TrainingScreen.kt`
* `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts`
* `dist/IMA-Trainer-1.22.1.apk` (replaces `dist/IMA-Trainer-1.22.0.apk`)
* `README.md`, `docs/CHANGELOG.md`, `docs/FEATURES.md`, `docs/ARCHITECTURE.md`,
  `docs/PROJECT_STATUS.md`, `docs/TESTING.md`, `docs/DEVELOPMENT_LOG.md`

### 5. Why the chosen implementation was appropriate

* A second metric-only field keeps the generation draft check exactly as it was (it needs ids in
  the generation range) while making the reported accuracy consistent with the masked loss.
* Putting the mask rule in `PrototypeFormat` mirrors the engine's single normalization point and
  removes the `>= 2` / `> 16` / literal "256,000" copies; the helper tests found the one gap
  (values above 256,000 were not capped) before the build shipped.
* The Training-tab note changes text only; the training path and the config stay as they were.

### 6. What tests or checks were performed

* Host: `g++ -O2 -std=c++17` harness (`/tmp/imatest/ima_host3.exe`), `selftest 16` exit 0 with
  `vocabMask invalidOff=yes fullOn=yes limit=2000 uniform=7.6009 maskedEvalNll=8.40878
  fullEvalNll=13.2452 maskedLossNext=8.13403 maskedTop1=0 mtpMasked=yes wideEvalNll=27.631
  check=ok`, all earlier lines unchanged. Host `learn` not rerun (loss path unchanged).
* Libraries: CMake 3.31.6 builds of both ABIs; x86_64 11,230,592 B, arm64-v8a 12,092,984 B.
* Gradle: first run 69 tests, 1 failed (`evalMask(300000)`), fixed with `normalizeMask`; second
  run BUILD SUCCESSFUL in 2m 22s, 0 warnings, 69 tests (9 / 10 / 44 / 6), 0 failed. APK 11,720,444 B,
  sha256 `5b28d83b…`.
* Emulator API 37 x86_64, build 480 over v1.22.0 data: saved v1.22.0 result unchanged; Training
  tab note shown; `Start training` done in ~30 s with EMA 17.5645, next-token 13.0427, top-1
  1.56%, MTP top-1 0.00%, 2.7383 tok/s; fresh Quick masked run READY in 164 s with EMA 15.495,
  next-token 9.081, top-1 3.7%, MTP top-1 0.0%, unseen 9.051 vs 9.329 (ln 11,262), checks 7/7,
  masked-to-masked deltas, 0 FATAL. Updater after release: latest v1.22.1.

### 7. What the results were

* The mask is now consistent end to end: loss, top-1, MTP top-1 and evaluation of an automatic
  run all cover the 11,262 vocabulary ids; the optimizer and the samples did not change (the fresh
  run reproduced the v1.22.0 numbers exactly).
* The Training tab was exercised on the device with the new library and confirmed to run
  unmasked (next-token 13.04 on the 256,000-id scale, uniform 12.453), with a visible note.
* Released as v1.22.1 (release id 498113420, APK 11,720,444 B, sha256 `5b28d83b…`).

### 8. What remains unresolved

* Priority 2 is still the main open item: the loss is honest now but the model is only slightly
  better than uniform at these budgets (next-token 9.081, unseen 9.051 vs 9.329; top-1 3.7%),
  and more passes over the same 512-token budget do not lower it much. The next lever is the
  learning itself (learning-rate or weight-update rule, target/context construction, or larger
  masked token budgets).
* The Experiments tab was not rerun on the device with the new library (same absent-key path as
  the Training tab); the arm64-v8a library is still untested on a physical phone; priority 3
  (declared fixed tensors) and priority 4 (corrupted `stream.json` / unreadable stream edge cases)
  are unchanged; the longer sample still uses the best prompt only.
* v1.22.1 audit follow-ups (latent, left for the next release so the published APK stays valid):
  `PrototypeFormat.vocabMask(256000, 16)` returns 256,000, so a vocabulary of exactly 256,000 ids
  would print `loss masked to 256,000 of 256,000 ids` and skip the comparison with an older run
  (return 0 for `vocabSize >= VOCAB_SIZE`, plus a test); `PrototypeReport.lossRange` should reuse
  `PrototypeFormat.normalizeMask`; `evalUniformLabel` duplicates state next to `evalUniformNll`;
  a nonzero masked `MTP top-1` was not yet seen on a device.

## 2026-12-26 — v1.22.0: vocabulary-masked loss and evaluation (automatic prototype)

### 1. What problem or opportunity was identified

The last audit and the v1.21.0 measurements showed the automatic prototype's loss
was stuck near 12.0 while the uniform reference was 12.453 (ln 256,000): a model that can only
emit its ~11,000-token vocabulary was scored against all 256,000 output ids, most of which it can
never pick. The loss number could hardly move, and the sample text stayed word fragments.

### 2. What was investigated

`Model::outputPath` ran the softmax over all 256,000 logits, `trainStep` took
top-1 over all logits, `sampleTokens`/`sampledNll`/`sampledEmbeddingError`/`backwardMtp` drew
their sampled negatives from the full range, and `evaluateFile`→`evaluateChunk` read the same
`probs_`. Kotlin built the training config in `AutoPrototype.train`, stored the unseen result in
`AutoPrototype.run`, formatted it in `PrototypeFormat.unseenSummary`/`PrototypeReport`, compared
runs in `previousLine` and kept history in `PrototypeStore.historyEntry`. The Training tab and
the in-app experiments use the same engine session config, so the change had to be opt-in per
config and default off.

### 3. What changes were implemented

Engine: `ModelConfig.vocabMaskHi` (0 = off), normalized in `Model::setConfig`,
`Model::vocabLimit()`; `outputPath` softmaxes over `vocabLimit()` and zeroes the tail, the
training samplers and MTP backward use the limit, `forwardToken`/`trainStep` take top-1 over it;
mask 0 keeps the old code path bit-exact. JNI: `applyConfig` reads `vocabMaskHi` (default 0),
`modelConfigJson` writes it, `evaluateFile` returns it. Host harness: `learn` takes an optional
5th mask argument; selftest block 5 checks invalid values, mask 2000 vs full evaluation, next-token
loss and top-1. Kotlin: `AutoPrototype.train(..., vocabMaskHi)` sets the config value, `run()`
computes `maskHi = vocabSize` when it is above `SAMPLE_VOCAB_MIN`, stores `vocabLossMask`, sets
`evalUniformNll = ln(mask)` and `evalUniformLabel` when the evaluator reports a mask ≥ 2;
`PrototypeFormat.unseenSummary` prints the label (default `256,000`); `PrototypeReport.previousLine`
compares the four loss values only when `vocabLossMask` matches, else prints `loss not compared
(previous run scored all 256,000 ids, this run scored 11,262 vocabulary ids)` with only the speed
delta; `readyDetail` and `formatHistory` append the mask note; `PrototypeStore.historyEntry` and
`prevSummary` carry `vocabLossMask`. `libima_engine.so` was rebuilt for both ABIs (the Gradle build
does not build `engine/`).
### 4. Which files and components were affected

* `engine/include/ima/model.hpp`, `engine/src/model.cpp`, `engine/src/model_train.cpp`,
  `engine/src/jni.cpp`, `engine/host/host_main.cpp`
* `app/src/main/jniLibs/x86_64/libima_engine.so`, `app/src/main/jniLibs/arm64-v8a/libima_engine.so`
* `app/src/main/java/com/iqmax/ima/Auto.kt`, `PrototypeStore.kt`, `PrototypeFormat.kt`,
  `PrototypeReport.kt`
* `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt`, `app/build.gradle.kts`
* `dist/IMA-Trainer-1.22.0.apk` (replaces `dist/IMA-Trainer-1.21.0.apk`)
* `README.md`, `docs/CHANGELOG.md`, `docs/FEATURES.md`, `docs/ARCHITECTURE.md`,
  `docs/PROJECT_STATUS.md`, `docs/TESTING.md`, `docs/DEVELOPMENT_LOG.md`

### 5. Why the chosen implementation was appropriate

The mask belongs in the engine because the softmax, NLL, top-1 and the
sampled losses must agree; a Kotlin-side mask would only rename numbers. Keeping 0 as the default
preserves the Training tab, experiments and every saved result, and the report names the mask
wherever a masked loss appears so old and new numbers are never silently compared.

### 6. What tests or checks were performed

Host harness selftest (exit 0, `vocabMask … check=ok`) and two host learn runs (mask 0
and 4096) on the forced 8-token pattern: both losses stay near uniform, so the host run gives no
learning claim. Gradle build 479: 64 tests (PrototypeTextTest 39), 0 failed, 0 warnings. Emulator
API 37 x86_64: the old unmasked report renders unchanged; fresh masked Quick run READY in 174 s
with next-token 9.081, loss EMA 15.495, top-1 3.7%, unseen NLL 9.051 (13.06 bits/token) vs
uniform 9.329 (ln 11,262), checks 7/7, samples word-like (`confoundssleepsoundsavoidhuntsmen…`;
longer sample 298 readable characters, no boundary hit); `Train more` (498 tokens) gave next-token
9.097 (+0.017), loss EMA 15.349 (−0.146), top-1 4.2% (+0.5%), unseen 9.109 (+0.058, next window),
checks 7/7; history entries show the mask; checkpoints valid; 0 FATAL. Updater shows
`Up to date: v1.22.0 (latest release: v1.22.0)`. Released as v1.22.0 (release id 498085740, APK
11,719,796 B, sha256 `39d53adc…`).
### 7. What the results were

The mask fixed the measurement and the samples moved from word fragments to word-like text. At
512 trained tokens the fresh run is only slightly better than uniform over the vocabulary:
next-token 9.081 and unseen 9.051 against 9.329 (13.06 bits/token against 13.46 uniform), top-1
3.7% against a 0.009% chance level; the samples are word-like but not fluent, and the three
24-token samples no longer stopped at the ACL boundary. A second 498-token pass gave next-token
9.097 (+0.017), loss EMA 15.349 (−0.146), top-1 4.2% (+0.5%), unseen 9.109 on the next window.
Old unmasked results and history entries render unchanged.

### 8. What remains unresolved

* The mask fixed the measurement, not the learning: at these budgets the loss stays close to
  uniform and more passes over the same 512-token budget do not lower it much. The next lever is
  the learning itself (learning rate / weight-update rule, target/context construction, or larger
  token budgets with the masked loss).
* The Training tab and in-app experiments still use the full 256,000-id loss (the mask key is
  absent there = 0); the mask includes the 16 special ids (0–15) as possible targets.
* The unseen evaluation still scores the next 128-token window, not the same tokens for a
  continued run; the longer sample uses the best prompt only.
* Priority 1 (physical phone, arm64 run), priority 3 (declared fixed tensors) and priority 4
  (corrupted `stream.json` / unreadable stream edge cases) are unchanged.
* v1.22.0 audit follow-ups (kept for the next release so the published APK stays valid):
  `mtpTop1` is still an argmax over all 256,000 ids (only the MTP sampled loss is masked; the
  draft value `lastMtpTop1_` must stay in generation order); the mask rule and `256,000` label
  are repeated in several Kotlin sites (`lossMask`/`maskLabel` helper planned); `evalMaskHi` is
  stored but not read; no Training-tab mask hint; host selftest thresholds use fixed numbers
  instead of ln(mask); no device run of the Training-tab JNI default path; a target at or beyond
  the mask scores as the 1e-12 floor (not reachable from the automatic run).

## 2026-12-26 — v1.21.0: saved manual-check options and one-tap Train more continuation

### 1. What problem or opportunity was identified

* The v1.20.0 audit and PROJECT_STATUS named two follow-ups. First, the manual-check
  `Length: 24 / 64 / 128 tokens` spinner and the `Stop at ACL boundary` switch were local view
  state: a tab switch or activity recreation reset them to 24 tokens / on. Second, a continued
  run (the only way to add gradient steps to the current model) took a start-mode spinner
  change, a checkpoint choice and a Start press every time, and the priority-2 question — does
  more training lower the loss at these small budgets — had no cheap way to be measured once per
  pass.

### 2. What was investigated

* `PrototypePrefs` (budget, start mode, Continue checkpoint keys in `Storage.prefs`) and the
  `DashboardScreen` build/restore pattern (`showCkptChoices`, `loadingChoices`, the hint block
  that rescans valid checkpoints only when its key changes).
* `AutoPrototype.start(ctx, maxChunks, continueFromCheckpoint, fromCheckpoint)` already does the
  complete continue pipeline (data reuse, stream identity check, offset check, short-stream
  check, load, train, checkpoint, unseen evaluation, samples, checks, history, previous line).
* The native `trainSession` reads the stream from the file descriptor's current position
  (`Engine.startTrainingSource` seeks to `resumeTokens * 4` first), so a continuation is fully a
  Kotlin-level flow; no engine change is needed. Priority 3 (declared fixed tensors) would need
  new update rules in the C++ backward pass and was left for a later round.

### 3. What changes were implemented

* `PrototypePrefs`: `MANUAL_LENGTHS = intArrayOf(AutoPrototype.SAMPLE_TOKENS, 64,
  AutoPrototype.MAX_CHECK_TOKENS)`, `manualLenIndex` / `setManualLenIndex` (`proto_manual_len`,
  default 0, clamped 0..2), `manualStopBoundary` / `setManualStopBoundary`
  (`proto_manual_boundary`, default 1 = stop).
* `DashboardScreen`: the manual spinner is built from `PrototypePrefs.MANUAL_LENGTHS`, restored
  with `manualLenIndex`, and its `onSelect` saves a changed value; the switch is restored with
  `manualStopBoundary` and its `OnCheckedChangeListener` saves a changed value; `runManualCheck`
  reads the length from `MANUAL_LENGTHS` and saves both choices again before the check. New
  `autoMoreBtn` (`Train more (continue, same budget)`), created hidden; the hint block shows it
  only when a valid checkpoint exists and the state is not `running`; `startMore()` clears a
  chosen checkpoint, selects Continue + `Latest valid`, saves the start mode, and starts
  `AutoPrototype.start(act, chunks, true, null)` with the budget spinner's chunk count. The card
  description and the manual-check text mention the saved options and `Train more`.
* `app/build.gradle.kts`: versionName 1.21.0, versionCode 34. No engine, tokenizer, JNI or
  native library change; the prebuilt `libima_engine.so` stays the v1.20.0 build.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/PrototypePrefs.kt`
* `app/src/main/java/com/iqmax/ima/DashboardScreen.kt`
* `app/build.gradle.kts`
* `dist/IMA-Trainer-1.21.0.apk` (replaces `dist/IMA-Trainer-1.20.0.apk`)
* `README.md`, `docs/CHANGELOG.md`, `docs/FEATURES.md`, `docs/ARCHITECTURE.md`,
  `docs/PROJECT_STATUS.md`, `docs/TESTING.md`, `docs/DEVELOPMENT_LOG.md`

### 5. Why the chosen implementation was appropriate

* The saved-manual-options fix follows the existing `PrototypePrefs` pattern (missing keys give
  the old defaults, so old installs behave as before), and the listeners save only when the
  value differs, like the budget and start-mode spinners.
* `Train more` reuses the tested Continue pipeline instead of adding a second training path; it
  writes the same preferences a user would set by hand, so the UI state after the run matches
  what actually ran. Starting it directly (not via `setSelection` + `startAuto`) avoids any
  dependence on spinner callback timing.

### 6. What tests or checks were performed

* `./gradlew --no-daemon testDebugUnitTest assembleRelease`: BUILD SUCCESSFUL in 2m 53s, 0 `w:`
  lines, 59 host tests (ConfigSplitIndexTest 9 + PrototypeStoreTest 10 + PrototypeTextTest 34 +
  StreamIdentityTest 6), 0 failed; APK 11,717,784 B, SHA-256 `8a219cee…`, same signing
  certificate `ee3194a2…`. Installed on the API 37 x86_64 emulator over the v1.20.0 data.
* Emulator script 1 (`a1.log`): defaults 24 / true; set 64 / off -> tab switch -> `64 tokens`,
  `checked="false"` -> `am force-stop` + relaunch -> still 64 / off; `Check now` -> 64 tokens,
  boundary stop off, `ACL boundary hit after 12 tokens`, readable 275, mask all inside; restore
  24 / on -> survives a tab switch.
* Emulator script 2 (`a2.log`, `a2b.log`): `Train more` pressed -> RUNNING (`chunks 3 / 32` at
  T+11 s) -> READY at T+166 s: continued from `proto_1225_201839` (512 tokens), 32 / 32 chunks ·
  498 tokens (EOS stop) · 3.28 tok/s, EMA 18.652 · next-token 11.997 · MTP 8.283, unseen NLL
  12.326 (uniform reference 12.453), checks 7 / 7, new checkpoint `proto_1225_205851` (VALID
  LAYOUT, 64.1 MB), report and Checkpoints card read; 0 FATAL.
* GitHub release v1.21.0 (id 498063659) created and the asset uploaded
  (`IMA-Trainer-1.21.0.apk`, 11,717,784 bytes, digest `sha256:8a219cee…`); in-app `Check now`
  then showed `Up to date: v1.21.0 (latest release: v1.21.0).`

### 7. What the results were

* The manual-check length and boundary switch now persist across tab switches and a new app
  process, with the old defaults when unset.
* `Train more` works in one tap: it loaded the newest valid checkpoint, trained the next 498
  tokens, evaluated, sampled, checked and saved a new checkpoint.
* Honest priority-2 finding: this continuation did not lower the loss materially. Next-token
  11.997 -> 11.997 (−0.001), loss EMA 18.616 -> 18.652 (+0.036), top-1 accuracy 3.3% -> 1.2%
  (−2.1%), speed 3.40 -> 3.28 tok/s. The unseen NLL 12.326 vs 11.833 is measured on a different
  128-token window (tokens 1,024–1,151 vs 512–639), so it is not comparable; the docs now state
  this limit. Earlier continues in the run history (#4–#8: next-token 11.911–12.116, top-1
  0.4–2.8%) show the same pattern: no clear downward trend from more passes of ~500 tokens.
  Conclusion: more passes over the same small budget are not the lever; the next work on
  priority 2 must change the training signal (learning-rate/optimizer schedule, update rule)
  or vocabulary/architecture choices.

### 8. What remains unresolved

* Priority 1 (physical phone, arm64 run) still needs the owner's device.
* Priority 2: lower the loss at small budgets (training-signal or model changes, not more
  passes); the automatic longer sample still uses the best prompt only.
* Priority 3: the ~3.6M declared fixed tensors are still not trained.
* Priority 4: the corrupted/oversized `stream.json` and unreadable-stream edge cases still need
  an instrumentation test or debuggable test build; a 256-token manual check and the `Train
  more` refusal toast paths were not exercised.
* Small cleanup noted by the v1.21.0 audit (not done to keep the released APK valid):
  `startMore()` repeats the two guard checks and the chunk lookup of `startAuto()`; one
  `beginAuto(cont, ckpt)` helper would remove about 12 lines. The `Train more` visibility is
  set inside the hint block; it refreshes when the checkpoints directory mtime or the run state
  changes (works, but a dedicated check would be less indirect).

## 2026-12-26 — v1.20.0: longer prototype sample and manual-check controls

### 1. What problem or opportunity was identified

* PROJECT_STATUS priority 2: the automatic prototype samples stopped at the ACL boundary after
  1–11 tokens (`stopped by boundary: true`), so the Dashboard and the report showed only short
  fragments; longer sample generation was still open. Priority 2 also asks not to hide the real
  loss values.

### 2. What was investigated

* `Model::generate` (`engine/src/model_infer.cpp`) ends generation when the predicted boundary
  class matches the picked scope class (`step > 0`). The boundary prediction is computed on every
  step before the token pick, so the stop can be skipped and the step recorded without a second
  forward pass.
* `app/src/main/jniLibs/*/libima_engine.so` are prebuilt files and `app/build.gradle.kts` has no
  externalNativeBuild. NDK 28.2.13676358, SDK CMake 3.31.6 and Ninja are installed locally, so the
  engine can be rebuilt from `engine/CMakeLists.txt` (same source,
  `-DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release`).
* `AutoPrototype.sample` generated three prompts at 24 tokens; `manualCheck` clamped `maxTokens`
  to 1..64; `PrototypeReport` printed samples from `sampleCandidates` and the manual check from
  `loadManualCheck`.

### 3. What changes were implemented

* Engine: `GenerationResult.firstBoundaryStep`; `Model::generate(..., bool stopAtBoundary = true)`;
  JNI `Native.generate(..., jboolean stopAtBoundary)` plus `stopAtBoundary` and
  `firstBoundaryStep` in the JSON; `libima_engine.so` rebuilt for x86_64 (11,224,584 B) and
  arm64-v8a (12,085,200 B), 769 defined dynamic symbols (21 `Native_*`), copied into
  `app/src/main/jniLibs/`.
* App: `Native.generate`, `Engine.generate(..., stopAtBoundary = true)`,
  `AutoPrototype.maskedCompletion(..., stopAtBoundary = true)` returning `stopAtBoundary` and
  `firstBoundaryStep`; `LONG_SAMPLE_TOKENS = 64`, `MAX_CHECK_TOKENS = 128`; `sample()` generates
  the best prompt again with the boundary stop off → result keys `longSample`, `longSampleMax`;
  `manualCheck(ctx, prompt, maxTokens = 24, stopAtBoundary = true)` records `maxTokens`,
  `stopAtBoundary`, `firstBoundaryStep`; `PrototypeReport` adds `longSampleRow`, `longSampleMeta`,
  `longSampleBlock`, `manualLine`, `boundaryHit`, `CardState.longSample`; the report adds the
  `LONG SAMPLE (ACL boundary stop off, up to 64 tokens)` block and the manual boundary fields;
  `DashboardScreen` adds the `Length: 24 / 64 / 128 tokens` spinner, the `Stop at ACL boundary`
  switch, the manual output line and the `LONGER` sample row.
* Version 1.20.0, versionCode 33; PrototypeTextTest +4 tests (34; 59 host tests in total).

### 4. Which files and components were affected

* `engine/include/ima/model.hpp`, `engine/src/model_infer.cpp`, `engine/src/jni.cpp`,
  `app/src/main/jniLibs/x86_64/libima_engine.so`, `app/src/main/jniLibs/arm64-v8a/libima_engine.so`,
  `Native.kt`, `Engine.kt`, `Auto.kt`, `PrototypeReport.kt`, `DashboardScreen.kt`,
  `PrototypeTextTest.kt`, `app/build.gradle.kts`, `engine/host/host_main.cpp` (host harness check
  added after the audit; not part of the APK); README and docs; `dist/IMA-Trainer-1.20.0.apk`.

### 5. Why the chosen implementation was appropriate

* Generation keeps the same greedy pick and MTP draft check; only the early `break` is behind the
  flag, so the three boundary-stopped candidates, checks and result keys stay as before and old
  saved results still render. The longer sample reuses the best prompt and the same mask and
  records `firstBoundaryStep`, so the report can say after how many tokens the ACL boundary would
  have stopped it. Training, losses, optimizer state and checkpoints are untouched.

### 6. What tests or checks were performed

* Host JVM tests: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → build 476, BUILD
  SUCCESSFUL in 3m 40s, 0 warnings, 59 tests (9 + 10 + 34 + 6), 0 failed. New tests:
  `boundaryHitNamesTheStepOrNone`, `longSampleRowAndBlockUseTheVerifiedFields`,
  `resultsWithoutALongSampleHaveNoLongRowOrBlock`, `manualLineKeepsOldFormatAndAddsBoundaryStopFields`.
* Native library: CMake 3.31.6 + Ninja + NDK 28.2.13676358 toolchain (android-29, Release) for
  `x86_64` and `arm64-v8a`; `llvm-nm -D` shows 769 defined dynamic symbols and 21 exported
  `Java_com_iqmax_ima_Native_*` functions in both.
* Host engine harness (audit fix): `g++ -O2 -std=c++17 -I engine/include engine/src/{spec,
  optimizer,model,model_train,model_infer,checkpoint,platform}.cpp engine/host/host_main.cpp` →
  `ima_host.exe selftest 16` exit 0: `saveCheckpoint=1`, `loadCheckpoint=1`, `checkpoint blobs
  identical=yes`, `generated=2 … stoppedByBoundary=yes firstBoundaryStep=2`, `boundaryStopOff
  tokens=32 stoppedByBoundary=no firstBoundaryStep=2 maskTokens=32 inMask=yes samePrefix=yes
  check=ok`.
* Build 476 (first install): manual check showed `boundary stop: off` but `stopped by boundary:
  true · ACL boundary hit: none` — the APK still packaged the old prebuilt `libima_engine.so`
  (Gradle does not build `engine/`). Engine rebuilt, copied, and the APK rebuilt in 43 s (build 477,
  11,714,572 B, SHA-256 `3186aece…`).
* Emulator API 37 x86_64, build 477, installed over v1.19.1 data: manual check at 24 tokens with
  the stop on = 12 tokens (`ACL boundary hit after 12 tokens`); stop off = 24, 64 and 128 tokens
  (`ACL boundary hit after 12 tokens`, `stopped by boundary: false`); fresh-weights Quick run
  READY 171 s, `EMA 18.616 · next-token 11.997`, `unseen 11.833`, checks 7 / 7, checkpoint
  `proto_1225_201839` (`VALID LAYOUT`, 512 tokens, bound SD stream), longer sample 64 tokens
  (readable 285, `ACL boundary hit after 16 tokens`); updater `Up to date: v1.20.0 (latest release:
  v1.20.0).` (`Last check: 2026-12-25 20:30:48`), no app FATAL. Full strings in
  `docs/TESTING.md` §v1.20.0.

### 7. What the results were

* The three boundary-stopped samples and the 64-token longer sample are shown on the Dashboard and
  in the report; the manual check can ask for 24, 64 or 128 tokens and can turn the ACL boundary
  stop off. Loss values are unchanged (EMA 18.616, next-token 11.997, unseen NLL 11.833, the same
  as the v1.19.1 fresh run). Released as v1.20.0 (release id 498039660, APK 11,714,572 B, SHA-256
  `3186aece…`).

### 8. What remains unresolved

* Sample text is still short gibberish at the small budgets (loss near the uniform-guess value);
  the longer sample makes the real output visible, it does not make it fluent. Priority 2 stays
  open for lower loss at the same token count. The audit found stale live doc lines (fixed) and
  that the manual-check length / boundary choice are not persisted (recorded as a known limitation
  and priority 2 follow-up; no APK change, so the release asset stays valid). Not exercised: the
  arm64-v8a library on a phone, a 256-token manual check, and the last two checkpoint/stream edge
  cases (priority 4).

---

## 2026-12-26 — v1.19.1 verification: virtual SD card, same-bytes continue, manual save without a stream, fresh weights

### 1. What problem or opportunity was identified

* The v1.19.1 audit named the last unverified edges of the checkpoint/stream binding
  (PROJECT_STATUS priority 4): removable microSD storage (the `tokenStreamStorage = "saf"` →
  `microSD` report branch and the removable-volume detection were covered by a host test only;
  the AVD had no SD card), a checkpoint continued on the same stream bytes under another name, a
  manual save made while the session stream is unknown, and a fresh-weights run on the current
  build. This pass verifies them on build 474; no app code changes.

### 2. What was investigated

* `Storage.target` marks a SAF tree as removable when its volume (`treeVolume`) is removable;
  `AutoPrototype.run` stores `saf` / `saf_folder` / `app` and `PrototypeReport` prints `microSD`
  / `SAF folder` / `internal`.
* The AVD `ima_test` config had `hw.sdCard=yes` and `sdcard.size=512 MB` but no image. The
  emulator uses a qcow2 overlay next to the `-sdcard` base image (`sdcard.img.qcow2`, backing
  file `sdcard.img`); the base file alone holds no guest data.
* `Engine.loadCheckpoint` sets `sessionStream` from the checkpoint's `stream.json` (null when
  absent), so a manual save right after loading an unbound checkpoint is a manual save with no
  known session stream.

### 3. What changes were implemented

* No app code change. Emulator setup only: `mksdcard.exe 512M`; first start with `-sdcard`, then
  both `sdcard.img` and `sdcard.img.qcow2` copied into `~/.android/avd/ima_test.avd/`, so plain
  emulator starts mount `public:253,80` at `/storage/0000-0000`. The storage folder was set to
  `ima_sd` on the card (`tree/0000-0000%3Aima_sd`).

### 4. Which files and components were affected

* Documentation only (`README.md`, `docs/TESTING.md` "v1.19.1 post-release verification", `docs/FEATURES.md`,
  `docs/PROJECT_STATUS.md`, this entry); build 474 (`dist/IMA-Trainer-1.19.1.apk`) unchanged.

### 5. Why the chosen implementation was appropriate

* Placing the SD card base and overlay in the AVD directory keeps the card (and the app's
  persisted SAF permission for `ima_sd`) available on every later plain emulator start without a
  `-sdcard` flag.

### 6. What tests or checks were performed

* Emulator API 37 x86_64, build 474 (versionCode 32), virtual SD card: Settings target `microSD
  (SDCARD)`; tokenized `test.csv` to the card (`test.csv_9331.tokens`, full SHA-256 identical to
  the primary-storage `test.csv_63105.tokens`: `fb0efecebfaf…`); continued Quick run from bound
  `proto_1225_183855` on the SD stream (same bytes, other name) accepted, READY 139 s, starts at
  token 2,020, 497 tokens, report `token stream: test.csv_9331.tokens (52,347 tokens, microSD)`,
  unseen NLL 11.713, checks 7 / 7, checkpoint `proto_1225_191506`; manual save after Load
  `PROTO_1225_144823`: `MANUAL_1225_192056` (1,024 tokens), `stream: not recorded`, hint without
  the different-stream clause, deleted again; fresh-weights Quick run READY 156 s, 512 tokens,
  unseen NLL 11.833, checks 7 / 7, checkpoint `proto_1225_192310`; cold reboot: card, files,
  target and restored READY state intact; the first boot after adding the card showed a
  `System UI isn't responding` dialog (dismissed with Wait), later boots did not; no app ANR
  dialog and no app FATAL. Full measured strings (losses, deltas, history rows, Settings and
  updater text) are in `docs/TESTING.md` "v1.19.1 post-release verification".

### 7. What the results were

* The removable-SAF `microSD` branch, same-bytes-under-another-name acceptance, manual save with
  an unknown session stream (no `stream.json`, hint without the clause) and the fresh-weights
  run all work on build 474. Priority 4 now names an instrumentation test or a debuggable test
  build for the last two cases (corrupted/oversized `stream.json`, unreadable stream; host tests
  cover parse/read), so the next pass can move to priority 2 (sample quality). The AVD keeps the
  virtual SD card for later rounds.

### 8. What remains unresolved

* Not exercised: a corrupted or oversized `stream.json` on the device and an unreadable stream
  (release build, app-private storage), anything on a physical phone.

## 2026-12-26 — v1.19.1: precise Continue hint, `SAF folder` label, SAF continued runs and export/import

### 1. What problem or opportunity was identified

* The v1.19.0 audit named two gaps: the Dashboard Continue hint always ended `… or is not the
  stream the checkpoint trained on, is refused before training`, which is not true for a
  checkpoint without `stream.json` (older builds, Training tab, imports, manual saves with an
  unknown stream) because such a checkpoint is accepted on any stream; and the only part of the
  v1.19.0 feature with no device evidence was the SAF path — a continued prototype run on a SAF
  token stream (`StreamIdentity.hash(ctx, uri)`, the SAF descriptor seek in
  `Engine.startTrainingUri`, the `stream.json` of a SAF-trained checkpoint) plus export/import of
  a checkpoint with `stream.json` (PROJECT_STATUS priority 4).

### 2. What was investigated

* `continueHint` has two call sites: `DashboardScreen` (where `load` is a `CheckpointStore.Info`
  with `stream`) and `PrototypeTextTest`. `tokenStreamStorage` is written in `AutoPrototype.run`
  step 3 from `tk.uri != null`, and `PrototypeReport` printed `microSD` for every `saf` value;
  `Storage.target(ctx).removable` already tells a microSD card from a SAF folder on internal
  storage, and Settings already warns for the latter.
* The AVD `ima_test` has no SD card: `config.ini` has `hw.sdCard=yes` and `sdcard.size=512 MB`,
  but no `sdcard.img` exists and `/storage` lists only `emulated` and `self` (`sm list-volumes
  all`: `private` and `emulated;0`). A SAF folder on primary storage can be created with
  `adb shell mkdir -p /sdcard/Documents/ima_saf` and picked in the DocumentsUI tree picker
  (Documents → ima_saf → USE THIS FOLDER → ALLOW); the tokenize dialog and
  `Storage.safTokenDocs` then work on `ima/tokenized/` under that folder.
* Training tab `Tokenize raw file…` writes to the SAF target's `ima/tokenized/` with the native
  streaming tokenizer; `AutoPrototype.findTokenStream` prefers the newest SAF document when it is
  not older than the newest internal stream.

### 3. What changes were implemented

* `PrototypeFormat.continueHint(loadName, processedTokens, chosen, streamRecorded)`: the phrase
  `, or is not the stream the checkpoint trained on,` is included only when `streamRecorded` is
  true; otherwise the sentence is the v1.17.0 one (`A stream that cannot fill the budget from
  there is refused before training.`). `DashboardScreen` passes `load.stream != null`.
* `AutoPrototype.run` step 3 sets `tokenStreamStorage` to `saf` for a SAF document on removable
  storage, `saf_folder` for a SAF document on non-removable storage, `app` for internal storage.
  `PrototypeReport` prints `microSD`, `SAF folder` or `internal` (any other value → `internal`,
  as before).
* `PrototypeTextTest`: new test `continueHintNamesTheDifferentStreamRefusalOnlyWhenAStreamIsRecorded`
  (unbound chosen checkpoint exact text, no `trained on`, unknown count with and without the
  clause), the existing hint calls pass `true`, and one new `saf_folder` report assertion.
* Version 1.19.1, versionCode 32.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/PrototypeFormat.kt` (hint parameter, KDoc),
  `DashboardScreen.kt` (hint call), `Auto.kt` (result key value), `PrototypeReport.kt` (report
  label), `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt` (30 tests),
  `app/build.gradle.kts`, `dist/IMA-Trainer-1.19.1.apk`. No engine, tokenizer, JNI, storage or
  checkpoint-layout change.

### 5. Why the chosen implementation was appropriate

* A pure fourth parameter keeps the hint text testable without Android classes and keeps the
  decision (`Info.stream != null`) where the checkpoint is known. The new `saf_folder` value
  only adds a case to a display-only result key: old results keep `saf`/`app` and print as before,
  and unknown values still fall back to `internal`.

### 6. What tests or checks were performed

* Host JVM tests: build 473 `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 4m 1s, 0 `w:` lines, 55 tests (9 + 10 + 30 + 6), 0 failed. Build 474 (after the
  label change) → BUILD SUCCESSFUL in 2m 36s, 0 `w:` lines, same 55 tests, 0 failed. First
  attempts at each build passed without test or compile errors.
* Release build 474 (final): APK 11,709,272 bytes, SHA-256
  `24025597e3dc378df6dd81f222e012606e0ad21af5673cf64aba6647b7d5c1bf`, versionCode 32, versionName
  1.19.1, arm64-v8a + x86_64, same key. Build 473 (before the label fix): 11,709,212 bytes,
  SHA-256 `e96bf63d93b7667b32f704c352462e1370303db7259f1a7ca02f8e88aa50d73a`.
* Emulator API 37 x86_64 with the SAF folder `Documents/ima_saf` on primary storage:
  * Tokenized `[internal] test.csv` to the SAF folder: `test.csv_63105.tokens` (52,347 tokens,
    SHA-256 `fb0efecebfaf…`; its first 12 hex digits match the fingerprint the v1.19.0 mismatch
    error showed for internal `test.csv_95402.tokens`; the full internal hash was not read).
  * Build 473: bound `proto_1225_174926` refused on the SAF stream after 6 s (both streams and
    fingerprints named, no training, no new checkpoint); continued Quick run from unbound
    `proto_1225_144823` on the SAF stream READY in 147 s (499 tokens, unseen NLL 11.939, checks
    7 / 7, checkpoint `proto_1225_182647` with `stream: test.csv_63105.tokens · fb0efecebfaf… ·
    52,347 tokens`); the report still said `microSD` for the SAF folder (the label bug).
  * Build 474: hint for the chosen unbound `proto_1225_144823` has no different-stream clause;
    hint for `Latest valid: proto_1225_182647` (bound) has it; continued Quick run from
    `proto_1225_182647` on the same SAF stream READY in 152 s (497 tokens, `starts at token
    1,523`, `token stream: test.csv_63105.tokens (52,347 tokens, SAF folder)`, unseen NLL 12.151,
    checks 7 / 7, checkpoint `proto_1225_183855`); history row and cards as expected.
  * Export of `PROTO_1225_183855`: 67,224,749 bytes, 9 files including `stream.json` (151 bytes,
    name `test.csv_63105.tokens`, bytes 209,388, tokens 52,347, SHA-256 `fb0efecebfaf…`). Re-import
    of a copy renamed `proto_imp_test`: card showed the same stream line; Verify: `manifest +
    blobs verified, loaded`; deleted again.
  * Crash buffer: 0 FATAL lines for the app.

### 7. What the results were

* The hint now matches the behaviour in both states on the device; the report names the SAF
  folder correctly; the SAF half of the v1.19.0 feature (identity over a SAF document, SAF
  descriptor seek, `stream.json` for a SAF-trained checkpoint) and export/import with
  `stream.json` work on the emulator. PROJECT_STATUS priority 4 was rewritten to the remaining
  edges (removable microSD storage, manual save without a known stream, same bytes under another
  name, corrupted/oversized `stream.json`, unreadable stream, fresh weights on the current
  build).
* Audit follow-up (test and docs only): the `saf_folder` report assertion in `PrototypeTextTest`
  was simplified to a direct `folder[3]` check; the SAF stream comparison wording now says only
  that the 12-hex fingerprint matches (the full internal hash was not read); the README and
  PROJECT_STATUS known-limits text notes that a mismatch cannot be detected when the selected
  stream cannot be read. Host tests after the change: BUILD SUCCESSFUL in 1m 3s, 55 tests, 0
  failed; `assembleRelease` rebuilt the APK only because AGP embeds
  `META-INF/version-control-info.textproto` (rebuilt file `50a6110a…`, 11,709,276 bytes; all 888
  other entries CRC-identical to build 474), so `dist/` and the release asset keep the
  emulator-verified build 474 (`24025597…`).
* Release record: published as GitHub release `v1.19.1` (id 497973367, tag and `main` at commit
  `2e84c01`, created 2026-12-26T02:50:18Z); the asset `IMA-Trainer-1.19.1.apk` 11,709,272 bytes
  has digest `sha256:24025597e3dc378df6dd81f222e012606e0ad21af5673cf64aba6647b7d5c1bf`; the
  in-app updater on build 474 then reported `Up to date: v1.19.1 (latest release: v1.19.1).`
  (`Last check: 2026-12-25 18:50:59`).

### 8. What remains unresolved

* Not exercised: removable microSD storage (no SD card in the AVD; the SAF folder is on primary
  storage), a manual save with no known session stream, a fresh-weights run on build 474, a
  continued run on the same stream bytes under another name, an unreadable stream, a corrupted
  or oversized `stream.json` on the device, and anything on a physical phone.

## 2026-12-25 — v1.19.0: continued runs check the token stream the checkpoint trained on

### 1. What problem or opportunity was identified

* Since v1.17.0 a continued prototype run starts at token N = the checkpoint's processed-token
  count, and the unseen evaluation starts at N + trained tokens. That count is a position in the
  token stream the checkpoint trained on, but the checkpoint did not record its stream:
  `docs/PROJECT_STATUS.md` priority 4 (checkpoint/stream binding). A new tokenization, a deleted
  stream, a stream from another dataset, an imported checkpoint or a Training-tab checkpoint
  (always trained from token 0) silently started at token N of the wrong stream.

### 2. What was investigated

* Checkpoint sidecars: `Engine.writeVocabLock` writes `vocab.lock` into the checkpoint directory
  from Kotlin (not part of the native manifest). `CheckpointStore.exportZip` stores every regular
  file, `importZip` accepts up to 32 `<name>/<file>` entries and `verifyManifest` only checks the
  files listed in `manifest.sha256`, so an extra sidecar travels with export and import like
  `vocab.lock`.
* Who knows the token stream: `AutoPrototype.run` step 3 has `tk` (internal `File` or SAF `Uri`)
  and `streamBytes`; `Engine.startTrainingSource` opens the stream and writes `vocab.lock` when
  the native run ends `done`/`stopped`; `TrainingService` passes no identity; manual saves go
  through `Engine.saveCheckpoint` (`withModelIfIdle`).
* The prebuilt native engine already records `processedTokens` in `state.json`: no C++/Rust/JNI
  change was needed.

### 3. What changes were implemented

* New `StreamIdentity.kt`: `StreamIdentity(name, bytes, sha256)` with `tokens = bytes / 4`,
  `hash(file)` / `hash(ctx, uri, name)` / `hash(InputStream, name)`, `toJson`, `parse` (version 1,
  name 1–200 characters, `bytes >= 0`, `tokens == bytes / 4`, 64 lowercase hex `sha256`), `read`,
  `write` and `short()`. Sidecar file `stream.json`, at most 4,096 bytes; absent, too large or
  invalid is an unknown stream. Plain file and stream code, host-tested.
* `Engine.kt`: `sessionStream` (volatile) cleared by `resetSession`, set from `stream.json` by a
  successful `loadCheckpoint`, written into `saveCheckpoint` (an old sidecar is deleted when the
  stream is unknown), set at the end of a run that ends `done`/`stopped` before `training`
  becomes false (null for the Training tab and for `error`). `startTraining` / `startTrainingUri`
  take `stream: StreamIdentity? = null` before `onDone`, so trailing-lambda callers are unchanged.
* `Auto.kt`: step 3 computes `streamId`, uses its byte length for `streamTokens` when known and
  stores `streamSha256` in the result; step 4 refuses a continued run whose checkpoint records a
  different SHA-256 before `Engine.loadCheckpoint`; step 5 passes `streamId` to `train()` and so
  to `Engine.startTraining`/`startTrainingUri`.
* `CheckpointStore.kt`: `Info` gains `stream: StreamIdentity?`, parsed once in `list()`.
* `PrototypeFormat.kt`: `streamMismatchError(checkpoint, savedStream, savedSha, streamName,
  streamSha)` returns null when the SHA-256 values match or either side is empty; the
  `continueHint` last sentence now reads "A stream that cannot fill the budget from there, or is
  not the stream the checkpoint trained on, is refused before training."
* `CheckpointsScreen.kt`: the card description names the sidecars `vocab.lock` and `stream.json`;
  each card shows `stream: <name> · <first 12 hex>… · <tokens> tokens` or `stream: not recorded`.
* `app/build.gradle.kts`: version 1.19.0, versionCode 31. New host test `StreamIdentityTest.kt`
  (6 tests); `PrototypeTextTest.kt` (29 tests: updated exact hint strings and a new
  `streamMismatchError` test).

### 4. Which files and components were affected

* Kotlin app: `StreamIdentity.kt` (new), `Engine.kt`, `Auto.kt`, `CheckpointStore.kt`,
  `PrototypeFormat.kt`, `CheckpointsScreen.kt`. Build: `app/build.gradle.kts`. Tests:
  `StreamIdentityTest.kt` (new), `PrototypeTextTest.kt`. Docs: README, CHANGELOG, ARCHITECTURE,
  FEATURES, PROJECT_STATUS, TESTING, this log. No engine, tokenizer or JNI file changed.

### 5. Why the chosen implementation was appropriate

* SHA-256 of the whole stream file is a content identity: the same bytes under another name
  count as the same stream, and any changed byte gives a different fingerprint. It is computed
  once per prototype run on the pipeline thread (1.8 MB for the 480,812-token emulator stream).
* A Kotlin sidecar keeps the checkpoint format, the native manifest and the prebuilt library
  unchanged and follows the existing `vocab.lock` convention; export already stores it and
  import already accepts it. An unknown identity is accepted, so old, imported and Training-tab
  checkpoints keep working; only a recorded mismatch is refused, before the load and before
  training.
* `sessionStream` makes manual saves after a prototype run or after loading a bound checkpoint
  carry the identity, so the protection does not end at the automatic save.

### 6. What tests or checks were performed

* Host JVM tests: `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL;
  54 tests (9 + 10 + 29 + 6), 0 failed, 0 compiler warnings. The first attempt failed to compile
  (`TrainingService.kt`: the optional `stream` parameter was placed after `onDone`, so the
  trailing-lambda calls no longer resolved; it was moved before `onDone`). Two test-only fixes
  followed failed test runs: `JSONObject` key order is alphabetical, so field checks replaced a
  fixed prefix check, and `bytes = 17` with `tokens = 4` is valid integer division, so the
  mismatch case became `bytes = 20`.
* Release build 472: APK 11,709,120 bytes, SHA-256
  `8cb07571fa1e047d7177e548b14e511de48323bcc8b5d31b12687ca5698b4eb5`, versionCode 31,
  versionName 1.19.0, native `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same key (cert
  SHA-256 `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`).
* Emulator API 37 x86_64, build 472 installed over the v1.18.1 data:
  * old checkpoints showed `stream: not recorded`; the hint showed the new last sentence.
  * continued run from the chosen unbound `proto_1225_144823` (1,024 tokens) on
    `input.txt_82186.tokens` (480,812 tokens): READY in 148 s, `starts at token 1,024`, 499
    tokens, unseen NLL 12.348, checks 7 / 7, checkpoint `proto_1225_174356`, history 6 runs;
    `proto_1225_174356` then showed `stream: input.txt_82186.tokens · 9a079d600eb3… · 480,812
    tokens`.
  * continued run from the bound `Latest valid: proto_1225_174356` (1,523 tokens): accepted,
    READY in 144 s, `starts at token 1,523`, 497 tokens, unseen NLL 11.982, checks 7 / 7,
    checkpoint `proto_1225_174926`; both checkpoints showed the same stream line.
  * manual save `manual_1225_180227` carried the same stream line; deleted again through the
    card's Delete dialog.
  * tokenized `test.csv` → `test.csv_95402.tokens` (204.5 KB, ~52,347 tokens); Continue from
    `proto_1225_174926` was refused after 5 s (`ERROR`, message naming both streams and
    fingerprints `9a079d600eb3…` and `fb0efecebfaf…`), no training and no new checkpoint.
  * `adb logcat -d -b crash`: two FATAL entries from the `uiautomator` dump process
    (`UiAutomationService … already registered!`), none from `com.iqmax.ima`.
  * updater before the release: `Installed: v1.19.0 · source: github.com/kengineerog/phonetrainerapp
    / Up to date: v1.19.0 (latest release: v1.18.1). / Last check: 2026-12-25 18:00:14`.

### 7. What results were obtained

* Unbound checkpoint: accepted (backward compatible). Bound checkpoint on its own stream:
  accepted, and the second bound checkpoint records the same identity. Bound checkpoint on a
  different stream: refused before loading and training, with a message that names both streams
  and fingerprints, and no checkpoint is created. Manual save inherits the session's identity.
* `docs/PROJECT_STATUS.md` priority 4 is closed; the SAF continued run (and the identity over a
  SAF document) is the new priority 4; priorities 1–3 are unchanged.
* Release record: published as GitHub release `v1.19.0` (id 497943820, tag and `main` at commit
  `916fc4b`, created 2026-12-26T02:07:37Z); `/releases/latest` returned the asset
  `IMA-Trainer-1.19.0.apk` 11,709,120 bytes with digest
  `sha256:8cb07571fa1e047d7177e548b14e511de48323bcc8b5d31b12687ca5698b4eb5`; the in-app updater
  on build 472 then reported `Up to date: v1.19.0 (latest release: v1.19.0).` (`Last check:
  2026-12-25 18:08:20`).
* Audit follow-up (docs only): the build-history and pre-existing-checkpoint wording in
  `docs/TESTING.md` §v1.19.0 and §6 of this entry were corrected to match what actually happened;
  the README Known limits and the PROJECT_STATUS known-limitation bullet now state that the
  different-stream refusal in the Dashboard hint applies only when the checkpoint records a
  stream.

### 8. What remains unresolved

* Not exercised: a fresh-weights run on build 472, a manual save without a known session stream,
  export then import of a checkpoint with `stream.json` on the device, a continued run on a
  microSD/SAF token stream, an unreadable stream (identity null → accepted), the same stream
  bytes under another name on the device, a corrupted or oversized `stream.json` on the device,
  the report dialog on build 472, and anything on a physical phone.
* Priorities 1–3 of `docs/PROJECT_STATUS.md` (physical-device verification, prototype sample
  quality, the remaining fixed tensors).

---

## 2026-12-25 — Documentation maintenance: trim docs/ARCHITECTURE.md where it repeats the README

### 1. What problem or opportunity was identified

* `docs/ARCHITECTURE.md` was 563 lines and repeated README material: the ten prototype pipeline
  steps with their output strings, the checkpoint export/import limits and validation contract,
  and the app-side held-out evaluation detail. Priority 4 in `docs/PROJECT_STATUS.md` ("trim
  `docs/ARCHITECTURE.md` where it repeats the README") had been open since v1.15.0 and was named
  by several review passes. A stale test count (`PrototypeTextTest` 24 tests; 28 since v1.18.0)
  also remained in the Design decisions section.

### 2. What was investigated

* Compared `docs/ARCHITECTURE.md` (sections App layer, Native engine, Rust tokenizer, Data flow,
  Design decisions) with the README sections "Android app", "Binary engine", "Tokenizer" and
  "Model specification".
* Unique architectural content kept: file map, object responsibilities and constants, Engine
  lock and session rules, `Engine.startTraining` seek/`train_resume_tokens`, result keys,
  `CheckpointJobs` and worker threading, native function names and clamp values, JNI lists,
  data-flow diagram and design decisions.

### 3. What changes were implemented

* Header: one sentence now states the split — README and `docs/TESTING.md` hold behaviour, output
  text and measured values; ARCHITECTURE holds structure, interfaces, data flow and decisions.
* Repository layout: the engine/tokenizer map now points to the README section "What's in this
  repository"; only the app source roles stay (51 → 38 lines).
* The `AutoPrototype` pipeline narrative (82 lines) became a 7-step call structure (38 lines in
  the first pass, 49 after the follow-up restores) with method and key names; error texts,
  result strings and workflow descriptions point to the README. Interface facts kept or restored
  there: the `Engine.training` pre-check, the `showCkptChoices`/`loadingChoices` rebuild guard,
  listeners writing a preference only on a changed value, `train_resume_tokens` and the other
  `train_*` settings read back by `TrainingService`, and `evalError` when the evaluator fails or
  scores no tokens. The `Os.lseek` seek to `resumeTokens × 4` bytes is named in the Engine
  section (`startTrainingSource`, 2 → 4 lines). The `manualCheck` paragraph went from 10 to 9
  lines and the `specSummary`/`historyLines`/`report` paragraphs from 25 to 17 lines, with the
  same interface facts.
* The checkpoint export/import paragraphs were condensed from 41 to 32 lines: limits and the
  manifest contract refer to the README, while `exportZip`/`importZip`, `verifyManifest`,
  `CheckpointJobs` and the worker/callback details stay.
* Held-out evaluation: the trailing app-side repetition was removed (it is covered by pipeline
  step 5).
* Design decisions: the hard-coded `PrototypeTextTest` count (24) was removed (text only, same
  line count).
* `docs/PROJECT_STATUS.md`: priority 4 replaced by the two next open items (checkpoint/stream
  binding, SAF continued run), Done paragraph added for this maintenance, old "trim still open"
  notes updated. No `docs/CHANGELOG.md` entry and no version bump: no application change.
* Follow-up after the review of this round: the facts listed above were restored, the `evalError`
  wording corrected, the repository map pointed to the README, and the line breakdown below
  corrected.

### 4. Which files and components were affected

* Documentation only: `docs/ARCHITECTURE.md` (563 → 499 lines, −64: header +2, repository layout
  −13, pipeline steps −33, `manualCheck` −1, `cardState` wrap −1,
  `specSummary`/`historyLines`/`report` −8, checkpoint job paragraphs −9, held-out repetition −3,
  test bullet 0, Engine section +2) and `docs/PROJECT_STATUS.md`.

### 5. Why the chosen implementation was appropriate

* The document keeps every interface fact an engineer needs (files, objects, JNI lists, keys,
  thread rules) and drops workflow text that already lives in the README, so the two documents
  no longer drift against each other.
* A targeted section rewrite was safer than a full rewrite: unchanged sections stay as reviewed
  before.

### 6. What tests or checks were performed

* Line and heading counts before/after (per region, against `git show HEAD~1:docs/ARCHITECTURE.md`
  and `HEAD:docs/ARCHITECTURE.md`); a scripted check that every replacement matched exactly once;
  markdown fence parity; scan that the removed text does not leave dangling sentences
  (paragraphs re-read after the edit); line-length scan of the new text (long lines that remain
  are pre-existing); the restored facts re-read against the code (`Engine.kt` `startTrainingSource`
  seek, `Auto.kt` `train` prefs, `TrainingService.kt` `train_resume_tokens`, `DashboardScreen.kt`
  selector guards).
* No code, resource or build file changed: no Gradle build and no emulator run were made for
  this entry (the released build 471 / v1.18.1 stays the current build).

### 7. What results were obtained

* `docs/ARCHITECTURE.md`: 563 → 499 lines. Sections: Layers, Repository layout, App layer (7
  modules), Native engine (7 subsections), Rust tokenizer, Data flow, Design decisions.
* `docs/PROJECT_STATUS.md`: priorities 1–3 unchanged; 4–5 are the new open items; the trim is
  recorded as done.

### 8. What remains unresolved

* Priorities 1–3 of `docs/PROJECT_STATUS.md` (physical-device verification, prototype sample
  quality, the remaining fixed tensors) and the two new items (checkpoint/stream binding, SAF
  continued run).
* ARCHITECTURE is still 499 lines; the App layer's `MainActivity and Screen` paragraph (about 38
  lines) and the Datasets config/split rules are longer than the rest but hold facts that are not
  in the README, so they stay.

---

## 2026-12-25 — v1.18.1: v1.18.0 audit pass (helper tidy, `Latest valid` branch, doc consistency)

### 1. What problem or opportunity was identified

* The v1.18.0 audit (SPEC 8, DESIGN 8, CORRECTNESS 8, QUALITY 7) named small gaps: the
  `PrototypeFormat` header comment described only the pipeline and the report and said all
  helpers take JSON values; `continueHint` tested the null count twice and formatted the number
  twice; the `Latest valid` branch had not been observed on the device; CHANGELOG states UTC
  dates but v1.18.0 was dated 2026-12-25 while commit `73d2dbe` is 2026-12-26T00:30Z;
  PROJECT_STATUS still had `PrototypeFormat` 71 lines and `gradle` instead of `./gradlew`; README
  had one 128-column line; ARCHITECTURE had a double "and"; the comment (ChoiceLabel `tokens
  unknown` vs hint `trained token count unknown`) and the skipped guard for an unknown stream
  length (0) were noted.

### 2. What was investigated

* `PrototypeFormat.continueHint` body and header, `DashboardScreen` call site, `Auto.kt` stream
  length derivation (`streamTokens = length / 4`, 0 when unknown; `offsetError` and
  `shortStreamError` return null for `streamTokens <= 0`).
* The spinner popup: it has 14 rows (`Latest valid: <name>` plus 13 checkpoints); the viewport
  shows 13 rows, so with a chosen checkpoint selected the `Latest valid` row starts scrolled off
  the top. A swipe down inside the popup (540,1400 → 540,1900, 800 ms) brings it to the top.

### 3. What changes were implemented

* `PrototypeFormat.kt` (90 → 89 lines): header comment names the pipeline, Dashboard and report
  and says "JSON values or plain fields"; `continueHint` computes
  `val n = processedTokens?.let { String.format(Locale.US, "%,d", it) }` once, then
  `count`/`start` branch on `n`. The returned strings are identical.
* `app/build.gradle.kts`: version 1.18.1, versionCode 30.
* Docs: README (install 1.18.1/30, v1.18.1 release row, `All thirty`, wrap fix, v1.18.1 measured
  row, v1.18.0 Latest valid note); ARCHITECTURE (list punctuation); PROJECT_STATUS (header
  1.18.1/30, `./gradlew`, build 471, known limitation for unknown stream length, line count 89,
  Done paragraphs); TESTING (§v1.18.1, v1.18.0 Latest valid note); CHANGELOG (UTC date convention,
  v1.18.0 dated 2026-12-26, v1.18.1 entry); this entry.

### 4. Which files and components were affected

* `PrototypeFormat.kt` (comment and helper body, no output change), version file, docs. No other
  Kotlin or native file changed.

### 5. Why the chosen implementation was appropriate

* Formatting the count once removes the duplicate null test and number format without changing a
  single output character, so the existing exact-string host test still guards the text.
* Correcting the permanent record (dates, line counts, build command, wrap) removes false
  statements without touching behaviour.
* Documenting the unknown-length case is more honest than changing the guard semantics, which
  were designed to skip when the stream length is unknown.

### 6. What tests or checks were performed

* Host tests: 47 tests (9 + 10 + 28), 0 failed; `./gradlew --no-daemon testDebugUnitTest
  assembleRelease` → BUILD SUCCESSFUL in 3m 11s, 0 `w:` lines.
* Emulator: AVD `ima_test` cold-booted after the guest shell hung during a UI dump (app data
  survived); build 471 installed over the build 470 data; chosen hint read, `Latest valid` row
  reached with one swipe inside the popup and chosen (hint read, kept after relaunch), chosen
  checkpoint restored (kept after relaunch), report dialog, updater check before the release.

### 7. What results were obtained

* Build 471: APK 11,701,228 bytes, SHA-256
  `2f8ae75308645c7a881e14f4c89921801cbc2aa0fd5a360a69d764f79b00a976`, versionCode 30, versionName
  1.18.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`; 47 host tests, 0 failed.
* Emulator: `Continue (latest valid checkpoint): load proto_1225_161931 (1,523 tokens trained)
  first, then train the selected budget on the next part of the token stream, from token 1,523. A
  stream that cannot fill the budget from there is refused before training.` with spinner
  `Latest valid: proto_1225_161931`; back to `proto_1225_144823 · 1,024 tokens` with the chosen
  hint (`from token 1,024`); report `app: 1.18.1 (versionCode 30)`, `status: READY`, `RUN HISTORY
  (newest first, 12 runs)`; updater before release `Up to date: v1.18.1 (latest release: v1.18.0).
  / Last check: 2026-12-25 17:09:20`; no app FATAL EXCEPTION.
* Release record: published as GitHub release `v1.18.1` (id 497904558, tag and `main` at commit
  `9b3f4ac`, created 2026-12-26T01:11:39Z); `/releases/latest` returned the asset
  `IMA-Trainer-1.18.1.apk` 11,701,228 bytes with digest `sha256:2f8ae753…`; the in-app updater on
  build 471 then reported `Up to date: v1.18.1 (latest release: v1.18.1).` (`Last check:
  2026-12-25 17:13:47`).
* Not exercised: a training run on build 471 (the changed code is the hint helper text and a
  comment), the unknown-count branch on a device, a fresh-weights run, the refusals, a SAF
  continued run, a manual check, error/interrupted reports, report dialog buttons, physical phone.

### 8. What remains unresolved

* Priorities 1–4 of `docs/PROJECT_STATUS.md` stay open: physical-device verification, prototype
  sample quality (samples stop at the ACL boundary after 1–11 tokens on the measured run; longer
  samples need a generation-side change), the remaining fixed tensors and the
  `docs/ARCHITECTURE.md` trim.
* The checkpoint's processed-token count is not bound to a token stream (documented since
  v1.17.1); a continued run on a microSD/SAF stream has not been run on a device yet.
* The two evidence copies per round (README row, TESTING, CHANGELOG, DEVELOPMENT_LOG) remain a
  maintenance cost; a single canonical block referenced from the others is a possible later
  cleanup.

---

## 2026-12-25 — v1.18.0: correct the Dashboard Continue hint (stale since v1.17.0)

### 1. What problem or opportunity was identified

* A full text dump of the Dashboard on the emulator showed the hint under the start-mode
  spinners: `Continue (chosen checkpoint): load proto_1225_144823 (1,024 tokens trained) first,
  then train the selected budget again from the start of the token stream.` Since v1.17.0 a
  continued run trains the next part of the stream from the checkpoint's processed-token count,
  so the last clause was false. The v1.17.0 and v1.17.1 rounds checked the result lines, checks,
  history and report but not this hint text.
* The hint text was built inline in `DashboardScreen` with no host test, unlike the other
  prototype text.

### 2. What was investigated

* `AutoPrototype.run`: for a continued run the stream offset is the loaded model's
  `modelProcessedTokens`; `offsetError` and `shortStreamError` refuse a stream that ends there
  or cannot fill the budget (v1.17.0, v1.17.1). `AutoPrototype.checkpointChoiceLabel` shows the
  same count in the spinner.
* `DashboardScreen` built the hint from `CheckpointStore.Info.summary` (`processedTokens`) when
  the state, checkpoint directory or selection changed.
* The other UI strings and the story text on the card (`make 3 sample completions (best first),
  score the model on unseen tokens that follow the trained part`) were checked and are correct.

### 3. What changes were implemented

* `PrototypeFormat.kt` (90 lines): new `continueHint(loadName, processedTokens, chosen)`; the
  header comment names the Dashboard hint. Known count: `… load <name> (<n> tokens trained)
  first, then train the selected budget on the next part of the token stream, from token <n>. A
  stream that cannot fill the budget from there is refused before training.` Unknown count:
  `(trained token count unknown)` and `from the checkpoint's processed-token count`.
* `DashboardScreen.kt` (491 lines): the else branch calls the helper; the local `Locale`
  formatting and import are gone.
* `PrototypeTextTest.kt` (420 lines): `continueHintNamesTheStartTokenAndTheShortStreamRefusal`
  (chosen 1,024, latest-valid unknown, 0 tokens, 8,192 tokens).
* `app/build.gradle.kts`: version 1.18.0, versionCode 29.
* Docs: README hint paragraph, ARCHITECTURE file map and bullets, FEATURES row 47,
  PROJECT_STATUS header (stale `Updated … (v1.16.1)`, `Current version 1.16.1 (versionCode 26)`
  and the build 467 test line brought to v1.18.0 / build 470), CHANGELOG, this entry, TESTING
  §v1.18.0.

### 4. Which files and components were affected

* Dashboard hint (`DashboardScreen.kt`), pure helper (`PrototypeFormat.kt`), host tests
  (`PrototypeTextTest.kt`), version. No pipeline, JSON key, check, store or native change.

### 5. Why the chosen implementation was appropriate

* One pure function returns the whole hint, so the host test checks the exact text the user
  reads, exactly like `unseenSummary`, `offsetError` and `shortStreamError`.
* The hint keeps the old sentence shape (Fresh … Continue … load … first, then train …) so it
  stays familiar, and adds the start token and the short-stream refusal.

### 6. What tests or checks were performed

* Host tests in `PrototypeTextTest`; full suite 47 tests.
* `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 12s, 0 `w:`
  lines, 47 tests (9 + 10 + 28), 0 skipped, 0 failed, 0 errors.
* Emulator API 37 x86_64: build 470 installed over the build 469 data; hint checked for the
  chosen checkpoint, after choosing another checkpoint (`proto_1225_161931 · 1,523 tokens`) and
  after choosing the first one again; a continued Quick run from `proto_1225_144823` (260 s);
  report dialog. Details in `docs/TESTING.md` §v1.18.0.

### 7. What results were obtained

* Build 470: APK 11,701,240 bytes, SHA-256
  `20c5243c199733ee4629ecc5128d942266845c6ee936bba2b910d363c2ffd02c`, versionCode 29, versionName
  1.18.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`; 47 host tests, 0 failed.
* Emulator: hint `… load proto_1225_144823 (1,024 tokens trained) first, then train the selected
  budget on the next part of the token stream, from token 1,024. A stream that cannot fill the
  budget from there is refused before training.`; choosing `proto_1225_161931 · 1,523 tokens`
  gave `… from token 1,523`; choosing `proto_1225_144823` again restored `from token 1,024`.
  Continued run: READY 260 s, `training: 32 chunks · 499 tokens of max 512 (chunks stop at EOS) ·
  2.18 tok/s · 7255 ms/chunk · starts at token 1,024`, checkpoint `proto_1225_161931`, `unseen:
  NLL 12.348 (17.81 bits/token)`, top-1 1.6%, 7/7 checks, history `#1 12-25 16:23 … proto_1225_161931`;
  vs previous run all metric deltas `+0.000` and speed `−0.02 tok/s` (same deterministic start
  and training path as the 16:03 run from the same checkpoint); report `app: 1.18.0 (versionCode
  29)`, `RUN HISTORY (newest first, 12 runs)`; no app FATAL EXCEPTION.
* Release record: published as GitHub release `v1.18.0` (id 497871980, tag and `main` at commit
  `73d2dbe`); `/releases/latest` returned the asset `IMA-Trainer-1.18.0.apk` 11,701,240 bytes with
  digest `sha256:20c5243c…`; the in-app updater then reported `Up to date: v1.18.0 (latest release:
  v1.18.0).` (`Last check: 2026-12-25 16:31:36`).
* Not exercised: a fresh-weights run on build 470, the short-stream and offset refusals, a
  continued run on a microSD/SAF token stream, a manual check on build 470, the report of
  `error` / `interrupted` results, the report dialog button labels, physical phone. The `Latest
  valid` branch was observed on build 471 (see the v1.18.1 entry).

### 8. What remains unresolved

* Priorities 1–4 of `docs/PROJECT_STATUS.md` stay open: physical-device verification, prototype
  sample quality (the samples stop at the ACL boundary after 1–11 tokens on the measured run,
  so longer samples need a generation-side change, not only a larger `SAMPLE_TOKENS`), the
  remaining fixed tensors and the `docs/ARCHITECTURE.md` trim.
* The checkpoint's processed-token count is not bound to a token stream (documented since
  v1.17.1).
* A continued run on a microSD/SAF stream has not been run on a device yet.

---

## 2026-12-25 — v1.17.1: short-stream refusal before training and v1.17.0 documentation fixes

### 1. What problem or opportunity was identified

* The v1.17.0 audit (SPEC 8, DESIGN 7, CORRECTNESS 7, QUALITY 7) confirmed the offset arithmetic
  against `engine/src/model_train.cpp` and `jni.cpp` (a run of N trained tokens from S consumes
  exactly `[S, S + N)`, including EOS truncation). It named these gaps: a stream with fewer
  tokens left than the budget needs ended `READY` with a failed `training` check instead of
  refusing; `offsetError` was internal while the other pure helpers are public; `streamOffset`
  duplicates `resumedTokens` (kept: old results carry `resumedTokens` that was not a data
  offset); stale docs (unseen NLL range, held-out sentence, file map, "not exercised" list);
  the checkpoint processed-token count is not bound to a token stream; only the clean continue
  case ran on the emulator.

### 2. What was investigated

* `jni.cpp` train loop: a chunk consumes `toks.size() − 1` tokens, at most `chunkTokens` (16) and
  as few as 1 when EOS is the first token; the loop needs at least 2 tokens left after the offset
  (`if (buf.size() < offset + 2) break`), and `TokenReader.fill` returns true while any data is
  read. So an EOS-free stream fills B chunks with `(B − 1) × chunk + 2` tokens (Quick 498,
  Standard 2,034, Long 8,178), and EOS truncation only lowers that.
* Emulator checkpoint list showed pre-v1.17.0 continued checkpoints (`proto_1225_144823 · 1,024
  tokens`), so the documented "inflated count" case could be run.

### 3. What changes were implemented

* `PrototypeFormat.kt` (71 lines): `offsetError` public; new public `shortStreamError`.
* `Auto.kt` (666 lines): `PrototypeFormat.shortStreamError(tk.name, streamOffset, streamTokens,
  maxChunks, CHUNK_TOKENS)` before training, for fresh and continued runs.
* `PrototypeReport.kt` (390 lines): comment on `streamOffset` versus `resumedTokens`.
* `PrototypeTextTest.kt` (401 lines): `shortStreamErrorUsesTheSmallestRemainingCountThatFillsTheBudget`.
* `app/build.gradle.kts`: version 1.17.1, versionCode 28.
* Docs: ARCHITECTURE, FEATURES, PROJECT_STATUS, TESTING §v1.17.0 fixes; CHANGELOG and this entry.

### 4. Which files and components were affected

* `PrototypeFormat.kt`, `Auto.kt`, `PrototypeReport.kt` (comment), `PrototypeTextTest.kt`,
  `app/build.gradle.kts`; docs `README.md`, `docs/ARCHITECTURE.md`, `docs/FEATURES.md`,
  `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* No change to `PrototypeStore.kt`, the engine, the tokenizer or any saved format.

### 5. Why the chosen implementation was appropriate

* The guard is a pure function with the exact worst-case minimum, host-tested at both sides of
  each boundary; the call site is one line after the start position is known.
* Applying it to fresh runs too gives the same clear error for any stream that cannot fill the
  budget; normal streams (480,812 tokens) are unaffected (Quick needs 498).
* Keeping `streamOffset` separate from `resumedTokens` avoids showing `starts at token` on old
  results whose `resumedTokens` was not a data offset.

### 6. What tests or checks were performed

* Host tests in `PrototypeTextTest`: the new short-stream test; full suite 46 tests.
* `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 32s, 0 `w:`
  lines, 46 tests (9 + 10 + 27), 0 skipped, 0 failed, 0 errors.
* Emulator API 37 x86_64: build 469 installed over the build 468 data; saved continued result,
  report, Settings, the checkpoint spinner list, and a continued Quick run from the pre-v1.17.0
  continued checkpoint `proto_1225_144823` (257 s) checked (details in `docs/TESTING.md`).

### 7. What results were obtained

* Build 469: APK 11,700,452 bytes, SHA-256
  `10e63ebf8bd693d0c3811759569810f0b77632a641ba2ccd3aa1a32ad2380a58`, versionCode 28, versionName
  1.17.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`; 46 host tests, 0 failed.
* Emulator: the 15:39 continued result restored with `starts at token 512`; report `app: 1.17.1
  (versionCode 28)`; run from `proto_1225_144823` (1,024 tokens): `training: 32 chunks · 499
  tokens of max 512 (chunks stop at EOS) · 2.20 tok/s · 7166 ms/chunk · starts at token 1,024`,
  checkpoint `proto_1225_155923`, `unseen: NLL 12.348 (17.81 bits/token)`, top-1 1.6%, 7/7
  checks, history `#1 12-25 16:03 · Quick 32 chunks · from proto_1225_144823 (1,024 tokens
  before) … proto_1225_155923`; no app FATAL EXCEPTION.
* Release record: published as GitHub release `v1.17.1` (id 497853289, tag and `main` at commit
  `916f15c`); `/releases/latest` returned the asset `IMA-Trainer-1.17.1.apk` 11,700,452 bytes with
  digest `sha256:10e63ebf…`; the in-app updater then reported `Up to date: v1.17.1 (latest release:
  v1.17.1).` (`Last check: 2026-12-25 16:06:23`).
* Not exercised: the short-stream and offset refusals on the emulator (host tests only), a
  continued run on a microSD/SAF token stream, a fresh-weights run on build 469, a manual check
  on build 469, the report of `error` / `interrupted` results, the report dialog button labels,
  physical phone.

### 8. What remains unresolved

* Priorities 1–4 of `docs/PROJECT_STATUS.md` stay open: physical-device verification, prototype
  sample quality (longer sample generation), the remaining fixed tensors and the
  `docs/ARCHITECTURE.md` trim.
* The checkpoint's processed-token count is not bound to a token stream (checkpoints from the
  Training tab, imported checkpoints and a swapped stream are accepted; the `starts at token N`
  line shows the position used). Binding it would need a stream identity stored outside the
  native checkpoint format.
* A continued run on a microSD/SAF stream (lseek on a SAF descriptor) has not been run on a
  device yet.

---

## 2026-12-25 — v1.17.0: continued prototype runs train the next token segment (stream offset)

### 1. What problem or opportunity was identified

* `docs/PROJECT_STATUS.md` named two prototype experiment limits: Continue from a checkpoint
  trained the selected budget again from the start of the same token stream (a restart of the
  weights, not a new data offset), and the priority "prototype sample quality / more useful
  experiments within the small budgets".
* `Engine.startTraining` already accepts a stream token offset (`resumeTokens`, used with
  `Os.lseek(pfd.fileDescriptor, resumeTokens * 4L, SEEK_SET)`), and the native evaluator already
  takes a start token. The prototype passed 0 for both, so continued runs repeated the first
  tokens and the unseen evaluation scored tokens inside the first part instead of new tokens.

### 2. What was investigated

* `AutoPrototype.run`: the continue branch loaded the checkpoint and recorded
  `resumedTokens = modelProcessedTokens`; step 5 called `train(ctx, tk, maxChunks, ckptName)`
  which wrote `train_resume_tokens = 0` and called `Engine.startTraining(..., 0L, ...)`; step 7
  called `evaluateUnseen(tk, trainedTokens)`.
* `jni.cpp trainSession` trains chunk by chunk from the descriptor position with chunk stride
  `tokens.size() − 1` and counts trained tokens as the same stride, so a run of `N` trained tokens
  from index `S` consumes exactly `[S, S + N)` and the next unconsumed token is `S + N`.
* Checkpoints store `processedTokens` (`modelProcessedTokens` after loading). In the new build a
  fresh run starts at 0, so for checkpoints saved from v1.17.0 on, processed tokens equal the
  stream offset consumed. Checkpoints from older builds can have a larger count than their data
  (old continued runs re-read from 0); continuing from them starts at that count (documented).

### 3. What changes were implemented

* `Auto.kt`: `streamOffset` (0 fresh, `modelProcessedTokens` with `coerceAtLeast(0)` for a
  continued run); `PrototypeFormat.offsetError(...)` check before training; result stores
  `streamOffset`; `train(ctx, tk, maxChunks, name, streamOffset)` writes `train_resume_tokens =
  streamOffset` and passes it to `Engine.startTraining` / `startTrainingUri`; the unseen
  evaluation and its step text use `evalStart = streamOffset + trainedTokens`.
* `PrototypeFormat.kt`: new `offsetError(checkpoint, processedTokens, streamTokens, streamName)`
  (null when usable or unknown length; formatted error text otherwise).
* `PrototypeReport.kt`: `readyDetail` appends ` · starts at token <n>` to the training line when
  `streamOffset > 0`.
* `Engine.kt`: KDoc for `startTraining` / `startTrainingUri` names `resumeTokens` as the stream
  token index.
* `app/build.gradle.kts`: version 1.17.0, versionCode 27.

### 4. Which files and components were affected

* `Auto.kt`, `PrototypeFormat.kt`, `PrototypeReport.kt`, `Engine.kt` (KDoc only),
  `PrototypeTextTest.kt`, `app/build.gradle.kts`; docs `README.md`, `docs/ARCHITECTURE.md`,
  `docs/FEATURES.md`, `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`,
  `docs/PROJECT_STATUS.md`.
* No native or tokenizer source change; `PrototypeStore.kt` unchanged.

### 5. Why the chosen implementation was appropriate

* The engine already supported a stream offset; passing the checkpoint's processed-token count
  makes Continue a real continuation (weights and data) without a new native API or checkpoint
  field.
* Measuring the evaluation after `streamOffset + trainedTokens` fixes the overlap with already
  trained tokens without changing fresh-run behavior (offset 0).
* The offset rule is a pure function in `PrototypeFormat`, so the error text is host-tested; the
  result text shows the offset so a run can be checked against the history.

### 6. What tests or checks were performed

* Host tests in `PrototypeTextTest`: `readyDetailShowsWhereAContinuedRunStartedInTheStream`,
  `offsetErrorOnlyWhenTheStreamEndsAtOrBeforeTheProcessedTokens`; full suite 45 tests.
* `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 4m 27s, 0 `w:`
  lines, 45 tests (9 + 10 + 26), 0 skipped, 0 failed, 0 errors.
* Emulator API 37 x86_64: build 468 installed over the build 467 data; saved result, report,
  Settings, a continued Quick run from `proto_1225_110754` (255 s) and the history checked
  (details in `docs/TESTING.md`).

### 7. What results were obtained

* Build 468: APK 11,699,944 bytes, SHA-256
  `6f6b3e8cda7afa2a2e90d27b8e1cca0d3134a91b18c7ab2bd1266aa0a6b99d2f`, versionCode 27, versionName
  1.17.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`.
* Emulator continued run: `training: 32 chunks · 498 tokens of max 512 (chunks stop at EOS) ·
  2.26 tok/s · 6971 ms/chunk · starts at token 512`; unseen evaluation on the 128 tokens after
  the trained part: `NLL 11.764 (16.97 bits/token)`; top-1 accuracy 4.0%; checkpoint
  `proto_1225_153558`; checks 7/7; history `#1 12-25 15:39 · Quick 32 chunks · from
  proto_1225_110754 (512 tokens before) / 498 tokens · EMA 18.849 · next 11.760 · top-1 4.0% ·
  eval 11.764 / 2.26 tok/s · proto_1225_153558`; no app FATAL EXCEPTION.
* Release record: published as GitHub release `v1.17.0` (id 497838151, tag and `main` at commit
  `cebaa3f`); `/releases/latest` returned the asset `IMA-Trainer-1.17.0.apk` 11,699,944 bytes with
  digest `sha256:6f6b3e8c…`; the in-app updater then reported `Up to date: v1.17.0 (latest release:
  v1.17.0).` (`Last check: 2026-12-25 15:43:39`).
* Not exercised: the pre-training offset error on the emulator (host test only), a fresh-weights
  run on build 468, a manual check on build 468, the report of `error` / `interrupted` results,
  the report dialog button labels, physical phone.

### 8. What remains unresolved

* Priorities 1–4 of `docs/PROJECT_STATUS.md` stay open: physical-device verification, prototype
  sample quality (longer sample generation), the remaining fixed tensors and the
  `docs/ARCHITECTURE.md` trim.
* Continued runs now walk the stream, but a run that reaches the end of the stream stops the
  same way as before (no automatic wrap to token 0); with 480,812 tokens in the default stream
  this is far away for the prototype budgets.

---

## 2026-12-25 — v1.16.1: PrototypeStore as the single writer of its files, with host store tests

### 1. What problem or opportunity was identified

* The v1.16.0 audit (SPEC 9, DESIGN 7, CORRECTNESS 7, QUALITY 7) named the next pass: finish
  `PrototypeStore` as the single owner of its three files. `AutoPrototype` still wrote
  `manual_check.json` with `manualCheckFile(ctx).writeText(...)`, and seeded/wrote the history
  itself (`historyFile(ctx).exists()` + `saveHistory`), so the first-use seeding rule existed in
  two places (`PrototypeStore.loadHistory` and `AutoPrototype.start`).
* The store's file rules (history cap, seeding, cache, `running` → `interrupted`, `persist` cache
  update) had no automated coverage, because every function needed a `Context` and
  `Engine.logsDir()`. The audit also found one TESTING sentence that overclaimed host coverage
  and two weak assertions in `PrototypeTextTest`.

### 2. What was investigated

* `PrototypeStore.kt` (99 lines) and its call sites in `Auto.kt` (`start`, `manualCheck`),
  `PrototypeReport.kt` and `DashboardScreen.kt`.
* `PrototypeStore.load` already returned `JSONObject().put("status", "interrupted")` only (no run
  fields) for a leftover `running` status, and the v1.16.0 tests did not check that; the new test
  documents the existing behavior instead of changing it.
* `java.nio.file.Files.createTempDirectory` gives the tests a clean directory per test; the
  directory-keyed cache (`cachedDir` + `cachedResult`) keeps tests independent without a reset
  function.

### 3. What changes were implemented

* `PrototypeStore.kt` (137 lines): constants for the three file names; cache keyed by directory
  path; `saveManualCheck`; `historyBeforeRun`; internal `File` overloads for all store functions;
  one `readText` helper; the `Context` functions delegate to `Engine.logsDir()`.
* `Auto.kt` (652 lines): `start` calls `PrototypeStore.historyBeforeRun(ctx)`; `manualCheck` calls
  `PrototypeStore.saveManualCheck(ctx, jo)`; no `File` access in `Auto.kt` for the prototype files.
* New `PrototypeStoreTest.kt` (10 tests); `PrototypeTextTest.kt` two assertions strengthened.
* `app/build.gradle.kts`: version 1.16.1, versionCode 26.

### 4. Which files and components were affected

* `PrototypeStore.kt`, `Auto.kt`, `PrototypeStoreTest.kt` (new), `PrototypeTextTest.kt`,
  `app/build.gradle.kts`; docs `README.md`, `docs/ARCHITECTURE.md`, `docs/CHANGELOG.md`,
  `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* No change to `PrototypeReport.kt`, `PrototypeFormat.kt`, the engine, the tokenizer or any saved
  file format.

### 5. Why the chosen implementation was appropriate

* One writer per file: `PrototypeStore` owns all reads and writes of the three prototype files;
  the pipeline only calls it. The seeding rule lives once, in the store.
* The internal `File` overloads add no dependency and no production behavior change: the public
  `Context` functions are one-line delegates, and the tests run on the JVM in milliseconds.

### 6. What tests or checks were performed

* First `gradle --no-daemon testDebugUnitTest` (2m 14s): 43 tests, 3 failed — wrong expectations
  in the new tests (oldest kept `trainedTokens` 110 not 10; interrupted object has no
  `budgetChunks`; regex typo `vocal`); fixed in the tests.
* Final `gradle --no-daemon testDebugUnitTest assembleRelease`: BUILD SUCCESSFUL in 3m 0s, 0 `w:`
  lines, 43 tests (9 + 24 + 10), 0 skipped, 0 failed, 0 errors.
* Emulator API 37 x86_64: build 467 installed over the build 466 data; Dashboard, Report dialog,
  Settings, a fresh-weights Quick run (263 s) and the history checked (details in
  `docs/TESTING.md`).

### 7. What results were obtained

* Build 467: APK 11,699,112 bytes, SHA-256
  `4aa05d9717ac8572a80daef0487df3b37aaa39bf141d9a2766bfece9781999f7`, versionCode 26, versionName
  1.16.1, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, same cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`.
* Emulator: the v1.16.0 state restored; report `app: 1.16.1 (versionCode 26)`; fresh-weights Quick
  run ended `READY`, checkpoint `proto_1225_151401`, 2.13 tok/s, unseen NLL 11.953 (17.24
  bits/token), `vs previous Quick run` with negative deltas `−0.029 · −0.191 · −0.6% · −0.391 ·
  −0.16 tok/s`, 7/7 checks, history `#1 12-25 15:18 · Quick 32 chunks · fresh weights …`; no app
  FATAL EXCEPTION.
* Release record: published as GitHub release `v1.16.1` (id 497822905, tag and `main` at commit
  `97ca626`); `/releases/latest` returned the asset `IMA-Trainer-1.16.1.apk` 11,699,112 bytes with
  digest `sha256:4aa05d97…`; the in-app updater then reported `Up to date: v1.16.1 (latest release:
  v1.16.1).` (`Last check: 2026-12-25 15:21:57`).
* Not exercised: a manual check on the emulator (host test only), the report of `error` /
  `interrupted` results, the report dialog button labels, physical phone.

### 8. What remains unresolved

* Priorities 1–4 of `docs/PROJECT_STATUS.md` stay open: physical-device verification, prototype
  sample quality, the remaining fixed tensors and the `docs/ARCHITECTURE.md` trim.
* A manual check on the emulator through `PrototypeStore.saveManualCheck` and the report of
  `error`/`interrupted` results still lack an emulator check.

---

## 2026-12-25 — v1.16.0: one-way prototype result layer and host JVM tests for the result text

### 1. What problem or opportunity was identified

* The v1.15.0 review (priority 5) named the prototype result layer: `AutoPrototype` and
  `PrototypeReport` called each other in both directions, file persistence was mixed with text
  formatting, and the JSON-to-text mapping of the result had no automated tests.
* Every check of the result text needed an emulator run; a host JVM test with real `org.json`
  objects would cover the strings in seconds and protect later refactors.

### 2. What was investigated

* `Auto.kt` held the pipeline plus `prototype.json` load/persist, the `unseen` check text, the
  number formatters (`f3`, `pct`, `fmtEta`, `floats`), `UNIFORM_NLL` and called `PrototypeReport`
  for history and manual-check files. `PrototypeReport.kt` called `AutoPrototype.load` and read
  live state (`running`, `progressPm`, `step`, `progress`) plus two constants.
* The `org.json` classes in the Android SDK stubs throw in unit tests, so the test source set
  needs the real classes: `testImplementation("org.json:json:20240303")` on top of the existing
  JUnit 4 dependency. `settings.gradle.kts` already lists `mavenCentral()`.
* Kotlin `internal` declarations are visible to the unit-test source set of the same module
  (friend paths), so the formatters can stay out of the public API and still be tested.

### 3. What changes were implemented

* New `PrototypeStore.kt` (99 lines): `stateFile`, `load`, `persist` (cached result),
  `historyFile`, `readHistoryFile`, `internal historyEntry(r, finishedAt)`, `loadHistory`,
  `saveHistory`, `appendHistory`, `manualCheckFile`, `loadManualCheck`; private `HISTORY_MAX = 12`.
* New `PrototypeFormat.kt` (41 lines): `UNIFORM_NLL`, `unseenSummary`, `f3`, `pct`, `fmtEta`,
  `floats` (pure helpers, no files, no Android calls).
* `Auto.kt` (653 lines): pipeline only; calls `PrototypeStore.*` and `PrototypeFormat.*`.
* `PrototypeReport.kt` (386 lines): removed the persistence functions and the pure helpers; uses
  `PrototypeStore.load/loadHistory/loadManualCheck` and `PrototypeFormat.f3/pct/floats/unseenSummary`;
  `formatHistory(arr, max)` is a new pure function used by `historyLines`; formatters are
  `internal`; private `HISTORY_SHOWN = 6`.
* `DashboardScreen.kt`: `PrototypeStore.loadManualCheck(act)`.
* New `app/src/test/java/com/iqmax/ima/PrototypeTextTest.kt` (352 lines): 24 tests, with the time
  zone fixed to UTC and locale to US (plus a test with `Locale.GERMANY` proving the explicit
  `Locale.US` formats).
* `app/build.gradle.kts`: version 1.16.0, versionCode 25, `testImplementation("org.json:json:20240303")`.

### 4. Which files and components were affected

* Android app Kotlin: `PrototypeStore.kt` (new), `PrototypeFormat.kt` (new), `Auto.kt`,
  `PrototypeReport.kt`, `DashboardScreen.kt`.
* Tests: `PrototypeTextTest.kt` (new); `ConfigSplitIndexTest.kt` unchanged.
* Build: `app/build.gradle.kts`.
* Docs: `README.md`, `docs/ARCHITECTURE.md`, `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`,
  `docs/TESTING.md`, `docs/PROJECT_STATUS.md`.
* No change to the engine, tokenizer, JNI, saved file names, JSON keys, checks or output text.

### 5. Why the chosen implementation was appropriate

* Four objects with one-way dependencies (`AutoPrototype` and `PrototypeReport` → `PrototypeStore`,
  `PrototypeFormat`; `PrototypeReport` → live state of `AutoPrototype`) remove the two-way calls
  without a new framework or dependency in the app.
* The pure helpers (`PrototypeFormat`) and the JSON-to-text formatters are static functions over
  `JSONObject`/`JSONArray`, so the host test needs no Android context, no Robolectric and no
  emulator; the real `org.json` dependency is test-only (the app keeps the Android classes).

### 6. What tests or checks were performed

* `gradle --no-daemon testDebugUnitTest` (build 466 test pass, 2m 5s): `PrototypeTextTest` 24
  tests, `ConfigSplitIndexTest` 9 tests, 0 skipped, 0 failed, 0 errors; 0 `w:` lines.
* `gradle --no-daemon testDebugUnitTest assembleRelease` (build 466): BUILD SUCCESSFUL in 2m 51s,
  0 `w:` lines, APK size/sha/signature below.
* Emulator API 37 x86_64: build 466 installed over the build 465 data; Dashboard, Report dialog,
  Settings, a continued Quick run and the run history checked (details in `docs/TESTING.md`).

### 7. What results were obtained

* Build 466: APK 11,697,432 bytes, SHA-256
  `e05fc52b1b6e0286ecea97eb0455c81022c69f4cc3efd9d63febd0364d66d44a`, versionCode 25, versionName
  1.16.0, native code `arm64-v8a` + `x86_64`, target SDK 36, min SDK 29, cert SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`; 33 host tests, 0 failed.
* Emulator: the saved v1.15.1 state (READY result, 10 history runs, choices) restored; the report
  dialog shows `app: 1.16.0 (versionCode 25)`; the continued Quick run (261 s) ended `READY`,
  checkpoint `proto_1225_144823`, 7/7 checks, history entry `#1 12-25 14:52 … 2.29 tok/s ·
  proto_1225_144823`; no app FATAL EXCEPTION.
* Release record: published as GitHub release `v1.16.0` (id 497805293, tag and `main` at commit
  `487d98d`); `/releases/latest` returned the asset `IMA-Trainer-1.16.0.apk` 11,697,432 bytes with
  digest `sha256:e05fc52b…`; the in-app updater then reported `Up to date: v1.16.0 (latest release:
  v1.16.0).` (`Last check: 2026-12-25 14:56:42`).
* Not exercised: a fresh-weights run on the emulator with the new layers, the report of `error` /
  `interrupted` results, the report dialog button labels, physical phone.

### 8. What remains unresolved

* Priorities 1–4 of `docs/PROJECT_STATUS.md` stay open: physical-device verification, prototype
  sample quality, the remaining fixed tensors and the `docs/ARCHITECTURE.md` trim.
* The report of `error`/`interrupted` results and the dialog buttons still lack an emulator check.

---

## 2026-12-25 — v1.15.1: warning-free rebuild and v1.15.0 documentation corrections

### 1. What problem or opportunity was identified

* The v1.15.0 review found that the CHANGELOG, DEVELOPMENT_LOG, TESTING and PROJECT_STATUS said
  the build had 0 compiler warnings, but the build 464 log contained
  `w: … Auto.kt:337:30 Condition is always 'true'.` (twice: debug and release). The same warning
  was present in builds 459–462.
* The review also found the new v1.15.0 row in the README "Measured so far" table placed after
  the table's closing paragraph (so it did not render as a table row), incomplete "not exercised"
  lists for the moved code, and several lines in `docs/ARCHITECTURE.md` / `docs/PROJECT_STATUS.md`
  that lost their line wrap in the v1.15.0 doc edits. `PrototypeReport` KDoc and two constants
  (no external references) were named too.

### 2. What was investigated

* Warning source: `AutoPrototype.findTokenStream` had
  `if (d != null && d.uri != null && d.lastModified() >= …)`; `Storage.safTokenDocs` returns
  `List<DocumentFile>` and `DocumentFile.getUri()` is non-null, so `d.uri != null` is always true.
* Build logs: `build464.log` line 63 and 66 (one per variant), `build459.log` lines 63 and 66;
  `build462.log` also has the warning. No other warning in build 464.
* `HISTORY_MAX`/`HISTORY_SHOWN`: no references outside `PrototypeReport.kt` (`grep`).
* README table: the table ended with the `Emulator in-app update flow` row; the v1.15.0 row was
  after the "No physical Redmi Note 7 Pro …" paragraph.

### 3. What changes were implemented

* `Auto.kt`: removed `d.uri != null &&` from the condition (same behavior).
* `PrototypeReport.kt`: object KDoc names the inputs (saved files, the live run state from
  `AutoPrototype`, `Engine.refreshStatus()` during a run, runtime spec and package data);
  `HISTORY_MAX`/`HISTORY_SHOWN` are `private const val`; KDoc added to `saveHistory`,
  `appendHistory`, `f3` and `fmtEta`.
* `app/build.gradle.kts`: version 1.15.1, versionCode 24.
* Docs: corrected the v1.15.0 warning statements in CHANGELOG, DEVELOPMENT_LOG, TESTING and
  PROJECT_STATUS; completed the "not exercised" lists (non-ready results in
  `otherDetail`/`report`, v1.1.0 compatibility ranking in `sampleRows`, first-use `saveHistory`
  seeding, `historyLines` for entries without `eval`/start data, report dialog button labels);
  moved the README v1.15.0 measured row into the table; fixed the wraps in ARCHITECTURE and
  PROJECT_STATUS; noted the private history constants in ARCHITECTURE.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/Auto.kt`, `PrototypeReport.kt`, `app/build.gradle.kts`,
  `README.md`, `docs/{CHANGELOG,DEVELOPMENT_LOG,TESTING,PROJECT_STATUS,ARCHITECTURE}.md`.

### 5. Why the chosen implementation was appropriate

* Deleting the always-true test is the smallest correct fix for the warning; it cannot change
  behavior because `DocumentFile.getUri()` never returns null.
* The documentation corrections keep the v1.15.0 record (build 464, one warning) and state the
  fix in v1.15.1, instead of silently editing history.

### 6. What tests or checks were performed

* Build 465: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 30s;
  `grep -c '^w: '` in the log: 0; APK 11,695,652 bytes, SHA-256
  `44ef772ff4f91f3ddaa40ca7192e4472225741fe366154ac6b29fe9b87e64dc3`, versionCode 24, versionName
  1.15.1; `aapt2`: native-code `arm64-v8a` + `x86_64`; `apksigner`: certificate SHA-256
  `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`; `ConfigSplitIndexTest` 9
  tests, 0 skipped, 0 failed, 0 errors.
* Emulator (API 37, x86_64): build 465 installed with `adb install -r` over build 464:
  * Dashboard: `AUTOMATIC CHECKS  7 / 7 passed`, `✓ unseen: NLL 12.344 (17.81 bits/token) on 128
    tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `✓ mask: 3 / 3 prompts
    · all ids inside [16, 11262) · mask applied`, `✓ samples: 3 / 3 prompts returned tokens ·
    readable text: 3 / 3`, `RUN HISTORY — newest first (6 runs)` (`#1 12-25 14:04 … eval 12.344 …
    proto_1225_140008`, `#2 12-25 13:34 … proto_1225_133019`).
  * Report dialog: `app: 1.15.1 (versionCode 24) · package com.iqmax.ima`, `status: READY`, the
    unseen line, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `LAST MANUAL CHECK
    (not part of the automatic result)`, `RUN HISTORY (newest first, 10 runs)`, `#1 12-25 14:04 …`;
    closed with BACK.
  * Settings: `Installed: v1.15.1 · source: github.com/kengineerog/phonetrainerapp / Up to date:
    v1.15.1 (latest release: v1.15.0). / Last check: 2026-12-25 14:27:11`.
  * No app FATAL EXCEPTION; `/sdcard/ui.xml` removed.

### 7. Results

* Build 465 has 0 compiler warnings, 9 host tests pass, and the emulator shows the same saved
  result, checks, history, report and Settings text as build 464. Final release build: 465,
  11,695,652 bytes, SHA-256 `44ef772f…`.
* The v1.15.0 documentation now records the one warning truthfully; the README measured table
  holds the v1.15.0 and v1.15.1 rows.
* Release record: GitHub release `v1.15.1` (id 497787574, tag and `main` at `62a79f8`), asset
  `IMA-Trainer-1.15.1.apk` 11,695,652 bytes, digest `sha256:44ef772f…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.15.1 (latest release: v1.15.1).`, `Last check: 2026-12-25 14:31:41`.

### 8. What remains unresolved

* Next pass (from the v1.15.0 review): pull the prototype file persistence (`prototype.json`,
  `prototype_history.json`, `manual_check.json`) into one store so `AutoPrototype` and
  `PrototypeReport` do not call each other in both directions, and add host JVM tests for the
  JSON-to-text mapping (`unseenSummary`, `startLine`, `previousLine`, `historyLines`, checks);
  that needs either an `org.json` test dependency or a pure-Kotlin formatting layer. The
  `docs/ARCHITECTURE.md` trim (priority 4) is still open.
* Not exercised on build 465: no new Quick run (pipeline code unchanged apart from the removed
  dead condition on the SAF token-stream choice, and SAF is not available on this emulator data);
  the report dialog button labels; the build 464 "not exercised" list (non-ready results, v1.1.0
  ranking, history seeding, old history entries) stays open; no physical phone.

### 9. Compatibility

* Same files, JSON keys, output strings and `AutoPrototype`/`PrototypeReport` entry points as
  v1.15.0.

---

## 2026-12-25 — v1.15.0: the prototype's result text, report and history move into PrototypeReport

### 1. What problem or opportunity was identified

* The v1.14.0 review pass named the next structural step: `Auto.kt` was 1,116 lines in one object
  that mixed the one-tap pipeline with all result formatting, the run history file, the
  manual-check file and the report builder. `docs/PROJECT_STATUS.md` priority 4 listed the larger
  Kotlin files; after the v1.13.0 split, `Auto.kt` was the last large file kept as one object.
* Every change to a card line, the report or the history format meant editing the same file as
  the training pipeline, and the pipeline's call sites were hard to find among the formatters.

### 2. What was investigated

* External call sites (`grep AutoPrototype.` outside `Auto.kt`): `DashboardScreen.kt` uses
  `BUDGETS`, `running`, `cancelRequested`, `loadManualCheck`, `specSummary`, `cardState`,
  `validCheckpoints`, `manualCheck`, `report`, `start` and `checkpointChoiceLabel`;
  `TrainingScreen.kt` uses `maskedCompletion`. No other file names `CardState`, `SampleRow` or
  `CheckRow` or calls `load`, `stateFile` or the history functions.
* Member map of `Auto.kt`: constants and run state at the top; then `load`/`persist`/`start`/`run`,
  the step helpers, `buildChecks`, sampling, `evaluateUnseen`, the masked completion helper,
  checkpoint helpers and `manualCheck`; from the card cache to the end of the file (lines
  705–1,115) only the card state, detail formatters, `specSummary`, `report`, `unseenSummary`,
  the history functions and the number formatters. The v1.14.0 review had already merged the two
  copies of the unseen text into one `unseenSummary(r)`.
* Dependencies of the result side: it reads the saved result with `AutoPrototype.load(ctx)` and the
  live run state (`running`, `step`, `progress`, `progressPm`), `Engine.logsDir()`,
  `Engine.refreshStatus()`, `Native.specJson()` and the package information. The pipeline calls
  the moved helpers `unseenSummary` (check text), `f3`/`fmtEta` (train progress), `UNIFORM_NLL`
  (result field), `loadHistory`/`historyFile`/`saveHistory`/`appendHistory` (`start`) and
  `manualCheckFile` (`manualCheck` writes the file).
* Saved files (`prototype.json`, `prototype_history.json`, `manual_check.json`) and their JSON
  keys are private formats; the refactor had to keep every key and every output string unchanged.

### 3. What changes were implemented

* New file `app/src/main/java/com/iqmax/ima/PrototypeReport.kt` (460 lines), object
  `PrototypeReport` with the KDoc "Text and saved-file layer of the automatic prototype". It holds:
  * constants `UNIFORM_NLL = ln(256,000)`, `HISTORY_MAX = 12`, `HISTORY_SHOWN = 6`;
  * data classes `SampleRow`, `CheckRow`, `CardState`;
  * the card state (`cardState`, cache `cardCacheFor`/`cardCacheValue`) and `otherDetail`,
    `specSummary`, `report`;
  * the history file (`historyFile`, `readHistoryFile`, `historyEntry`, `loadHistory`,
    `saveHistory`, `appendHistory`, `historyLines`) and the manual-check file
    (`manualCheckFile`, `loadManualCheck`);
  * the detail formatters (`unseenSummary`, `budgetName`, `budgetLabel`, `sampleRows`,
    `sampleSummary`, `checkRows`, `previousLine`, `startLine`, `readyDetail`, `stoppedDetail`,
    `sampleMeta`) and the number helpers (`floats`, `f3`, `pct`, `fmtEta`).
  The moved code refers to the kept side as `AutoPrototype.load(ctx)`, `AutoPrototype.running`,
  `AutoPrototype.step`, `AutoPrototype.progress`, `AutoPrototype.progressPm`,
  `AutoPrototype.SAMPLE_VOCAB_MIN` and `AutoPrototype.CHUNK_TOKENS`.
* `Auto.kt` (674 lines) keeps the pipeline and the run state; its KDoc names `PrototypeReport`.
  Calls into the moved code are qualified: `PrototypeReport.loadHistory`, `historyFile`,
  `saveHistory`, `appendHistory` (`start`), `UNIFORM_NLL` (`run`), `unseenSummary` (`buildChecks`),
  `f3` and `fmtEta` (`train`), `manualCheckFile` (`manualCheck`).
* `DashboardScreen.kt`: four call sites changed to `PrototypeReport.loadManualCheck`,
  `PrototypeReport.specSummary`, `PrototypeReport.cardState` and `PrototypeReport.report`.
* Build 463 failed to compile because six moved members called from `AutoPrototype` were still
  `private` in `PrototypeReport` (`f3`, `fmtEta`, `saveHistory`, `appendHistory`, `UNIFORM_NLL`,
  `unseenSummary`); they are public now. Nothing else changed between build 463 and build 464.
* `app/build.gradle.kts`: version 1.15.0, versionCode 23.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/PrototypeReport.kt` (new), `Auto.kt`, `DashboardScreen.kt`,
  `app/build.gradle.kts`.
* Documentation: `docs/ARCHITECTURE.md` (file map, AutoPrototype/PrototypeReport section, history,
  report and data-flow lines), `docs/CHANGELOG.md`, `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`,
  `docs/PROJECT_STATUS.md`, `README.md` (file list, install line, releases table, measured row).
* No engine, tokenizer, JNI, native library, manifest, resource, data format or dependency change.

### 5. Why the chosen implementation was appropriate

* Two objects in the same package with clear ownership: `AutoPrototype` produces the data,
  `PrototypeReport` turns saved data and live state into text and owns the history and manual-check
  files. Reads go one way (report reads `AutoPrototype.load` and the live state); the pipeline
  calls the report only for the moved helpers it needs (history writes, check text, number
  formatting, manual-check path).
* No JSON key, file name, output string or entry point used by other screens changed, so the risk
  is limited to the move; saved results, history entries, checkpoints and token streams from
  earlier versions load as before.
* The split is one new file, not a set of tiny files: the formatters are small and share the same
  data, so keeping them together avoids passing many parameters and keeps `unseenSummary` shared
  by the check and the detail in one place.

### 6. What tests or checks were performed

* Build 463: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD FAILED in 2m 6s with
  the six `Cannot access … it is private in 'com/iqmax/ima/PrototypeReport'` errors; members made
  public.
* Build 464 (final release build): `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD
  SUCCESSFUL in 3m 41s; APK 11,695,668 bytes, SHA-256
  `7be2f38d0f395d1dad536c34554ce4907f393afb39717db05086fe83b11a0884`, versionCode 23, versionName
  1.15.0; `aapt2 dump badging`: native-code `arm64-v8a` + `x86_64`; `apksigner verify --print-certs`:
  certificate SHA-256 `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`;
  `ConfigSplitIndexTest` 9 tests, 0 skipped, 0 failures, 0 errors; the build log had one compiler
  warning (`Auto.kt` `Condition is always 'true'` in `findTokenStream`, twice: debug and release;
  fixed in v1.15.1).
* Emulator (API 37, x86_64): build 464 installed with `adb install -r` over the v1.14.0 data
  (9 runs in `prototype_history.json`, 7 checkpoints, saved choices Quick / Continue /
  `proto_1225_110754`, saved READY result `proto_1225_133019`):
  * Dashboard after launch: restored `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start: continue
    from a checkpoint`, `proto_1225_110754 · 512 tokens`; card `READY` with the saved detail,
    `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform
    reference 12.453 (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss +0.000 ·
    loss EMA +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed`, `AUTOMATIC CHECKS  7 / 7
    passed` with `✓ unseen: …`, `✓ mask: …`, `✓ samples: …`, and `RUN HISTORY — newest first (6
    runs)` (`#1 12-25 13:34 … eval 12.344 … proto_1225_133019`).
  * Report dialog (`Report (view, copy, share)`): `IMA Trainer — automatic prototype report`, `app:
    1.15.0 (versionCode 23) · package com.iqmax.ima`, `device: Google sdk_gphone64_x86_64 ·
    Android 17 (API 37) · x86_64+arm64-v8a`, `MODEL SPEC (reported by the engine)`, `status:
    READY`, `budget: Quick (32 chunks)`, the unseen line, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓
    unseen: NLL 12.344 …`, `RUN HISTORY (newest first, 9 runs)` (`#1 12-25 13:34 …`, `#2 12-25
    13:14 …`); closed with BACK.
  * Settings: `Installed: v1.15.0 · source: github.com/kengineerog/phonetrainerapp / Up to date:
    v1.15.0 (latest release: v1.14.0). / Last check: 2026-12-25 13:59:37`.
  * Quick run, Continue from `proto_1225_110754` (246 s to READY): checkpoint `proto_1225_140008`,
    `32 chunks · 512 tokens of max 512 (chunks stop at EOS) · 2.39 tok/s · 6776 ms/chunk`, `unseen:
    NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453
    (ln 256,000)`, `vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 ·
    top-1 accuracy +0.0% · unseen NLL +0.000 · speed +0.09 tok/s`, `AUTOMATIC CHECKS  7 / 7
    passed` (data, vocabulary, training, checkpoint, unseen, mask, samples), `RUN HISTORY — newest
    first (6 runs)` (`#1 12-25 14:04 · Quick 32 chunks · from proto_1225_110754 (512 tokens
    before) / 512 tokens · EMA 18.719 · next 12.041 · top-1 2.1% · eval 12.344 / 2.39 tok/s ·
    proto_1225_140008`, `#2 … proto_1225_133019`, `#3 … proto_1225_131010`).
  * Manual check after a relaunch (`Check now`, prompt left empty): the report showed `LAST MANUAL
    CHECK (not part of the automatic result)`, `prompt: "The " · session: loaded checkpoint
    proto_1225_140008`, `text: "MIRANavofast" · 3 tokens · readable 12 · all ids inside true ·
    stopped by boundary true`.
  * No app FATAL EXCEPTION in the crash log; `/sdcard/ui.xml` removed. Emulator state after the
    checks: history file 10 runs (card shows the newest 6), 8 checkpoints (newest
    `proto_1225_140008`), saved choices unchanged, last manual check saved.

### 7. Results

* The split compiles with one warning (fixed in v1.15.1), the 9 host tests pass, and the emulator shows the same card,
  checks, history, report and Settings text as v1.14.0; a continued Quick run on build 464
  exercised the moved pipeline-side helpers (`appendHistory`, `loadHistory`, `historyFile`,
  `unseenSummary`, `UNIFORM_NLL`, `f3`, `fmtEta`) and the manual check exercised
  `manualCheckFile` and `loadManualCheck`.
* `Auto.kt`: 1,116 → 674 lines; `PrototypeReport.kt`: 460 lines.
* Final release build: 464, 11,695,668 bytes, SHA-256 `7be2f38d…`.
* Release record: GitHub release `v1.15.0` (id 497772435, tag and `main` at `6735a37`), asset
  `IMA-Trainer-1.15.0.apk` 11,695,668 bytes, digest `sha256:7be2f38d…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.15.0 (latest release: v1.15.0).`, `Last check: 2026-12-25 14:10:40`.

### 8. What remains unresolved

* Not exercised on the emulator: branches of the moved code — non-ready saved results
  (`otherDetail`/`report` for `stopped`, `error`, `interrupted`, `none`), the v1.1.0
  compatibility ranking in `sampleRows`, the first-use `saveHistory` seeding in `start()` and
  `historyLines` for entries without `eval`/start data; the report dialog button labels (not
  captured in the dump; closed with BACK); the pipeline branches this change did not touch
  (dataset download, vocabulary build, tokenization, SAF paths); the inline manual-check box text
  (not captured in the dump; the report showed the saved manual check) and a physical phone.
* `docs/PROJECT_STATUS.md` priority 4: the `docs/ARCHITECTURE.md` trim where it repeats the README
  is still open.
* The limits of v1.14.0 are unchanged: the held-out sample is 128 tokens right after the trained
  part, not cut at EOS, and the measured values stay near the uniform reference 12.453.

### 9. Compatibility

* `prototype.json`, `prototype_history.json`, `manual_check.json`, checkpoints and token streams
  are unchanged; results and history entries from earlier versions render exactly as before.
* Other screens use the same `AutoPrototype` entry points as before (`BUDGETS`, `running`,
  `cancelRequested`, `start`, `manualCheck`, `maskedCompletion`, `validCheckpoints`,
  `checkpointChoiceLabel`).

---

## 2026-12-25 — v1.14.0: the automatic prototype scores the trained model on unseen tokens

### 1. What problem or opportunity was identified

* Priority 2 in `docs/PROJECT_STATUS.md`: "Improve prototype sample quality within the small
  budgets (for example, longer sample generation or a small set of stage reports) without hiding
  the real loss values."
* The automatic prototype reported only training loss (loss EMA and next-token loss on the
  512–8,192 tokens the run trained on), top-1 accuracy and samples. It had no number for tokens
  the model never trained on, so a user could not see whether a run generalises or only fits the
  trained part.

### 2. What was investigated

* The native engine exports `Native.evaluateFile(ptr, fd, maxChunks, chunkTokens)` (JNI in
  `engine/src/jni.cpp` 570–610) and no Kotlin code called it (grep for `evaluateFile` in
  `app/src/main/java` found only the declaration in `Native.kt`).
* `evaluateFile` reads int32 LE tokens from the descriptor, scores up to `maxChunks` chunks of up
  to `chunkTokens + 1` tokens (clamped to 8..256) with `Model::evaluateChunk` and returns
  `{"ok":true,"nll":…,"tokens":…,"chunks":…}`; `evaluateChunk` (`model_train.cpp` 670–685)
  resets the sequence per chunk, forwards the tokens and averages `-ln p(next target)`; it trains
  nothing. `TokenReader` closes the descriptor it receives.
* In `trainSession` each chunk advances the stream offset by `toks.size() - 1`, which is also
  `a.tokens` (`model_train.cpp` 713), so the `trainedTokens` of the result equals the stream
  offset the training consumed; the held-out tokens start at `trainedTokens × 4` bytes.
* The output softmax has 256,000 ids (the vocabulary mask applies to generation only), so the
  uniform-guess cross-entropy is ln(256,000) = 12.453; the training next-token loss of the
  measured Quick runs is about 12.0–12.2.
* The prebuilt `libima_engine.so` (unchanged since v1.1.0) already exports `evaluateFile`, so no
  native rebuild was needed.

### 3. What changes were implemented

* `Engine.kt`: `evaluateFile(file, startToken, maxChunks, chunkTokens)`, `evaluateUri(uri, ...)`
  and private `evaluateSource`: run under `withModelIfIdle` (read lock, refused while training),
  open the stream, `Os.lseek` to `startToken × 4` bytes when `startToken > 0`, detach the
  descriptor (the native evaluator closes it) and return the native JSON object, or
  `{"ok":false,"error":…}` on an exception.
* `Auto.kt`:
  * `EVAL_CHUNKS = 8` (chunks of `CHUNK_TOKENS = 16`, up to 128 tokens) and `UNIFORM_NLL =
    ln(256,000)`.
  * `evaluateUnseen(tk, trainedTokens)` calls `Engine.evaluateFile` / `Engine.evaluateUri` and
    adds `startToken` and the elapsed `ms`.
  * `run()`: after the samples, step `eval` ("Scoring unseen tokens after token N…") runs the
    evaluation and stores `evalStartToken`, `evalChunks`, `evalTokens`, `evalMs`,
    `evalUniformNll` and `evalNll` (when `ok` and `tokens > 0`), else `evalError` ("the token
    stream has no tokens after the trained part" or the native error).
  * `buildChecks`: adds the check `unseen` ("NLL 12.344 (17.81 bits/token) on 128 tokens after
    the trained part · uniform reference 12.453 (ln 256,000)") only when `evalNll` exists.
  * `readyDetail`: adds `unseen: NLL … (… bits/token) on … tokens after the trained part ·
    uniform reference … (ln 256,000)`, or `unseen: not measured: <evalError>`; results saved
    before v1.14.0 (neither `evalNll` nor `evalError`) show no unseen line.
  * `prevSummary` copies `evalNll`; `previousLine` adds `unseen NLL ±x.xxx` when both runs have a
    value (added by the fix between build 459 and build 460).
  * `historyEntry` stores `evalNll` (−1 when absent); `historyLines` prints `· eval 12.344` or
    `· eval –`.
* `DashboardScreen.kt`: the automatic prototype description now says "make 3 sample completions
  (best first), score the model on unseen tokens that follow the trained part and run automatic
  checks".
* `app/build.gradle.kts`: version 1.14.0, versionCode 22.
* No change in native code, `Native.kt`, resources, manifest, data formats or dependencies.

### 4. Files and components affected

* `app/src/main/java/com/iqmax/ima/Engine.kt` (new `evaluateFile`, `evaluateUri`,
  `evaluateSource`).
* `app/src/main/java/com/iqmax/ima/Auto.kt` (constants, `evaluateUnseen`, result fields,
  `buildChecks`, `readyDetail`, `prevSummary`, `previousLine`, `historyEntry`, `historyLines`,
  KDoc).
* `app/src/main/java/com/iqmax/ima/DashboardScreen.kt` (description text).
* `app/build.gradle.kts` (version).
* Docs: `README.md`, `docs/ARCHITECTURE.md`, `docs/FEATURES.md`, `docs/CHANGELOG.md`,
  `docs/DEVELOPMENT_LOG.md`, `docs/TESTING.md`, `docs/PROJECT_STATUS.md`, `website/index.html`.

### 5. Why the chosen implementation is appropriate

* The held-out NLL comes from the shipped engine evaluator, so the number is real and costs one
  forward-only pass over 128 tokens (no training, no weight change, no checkpoint change).
* Evaluating the tokens right after the trained part keeps the measurement tied to the same
  stream, and shows the plain uniform reference next to it, so a near-chance loss is not read as
  success.
* The result keeps both the value and the reason when no measurement was possible; saved results
  from older versions render unchanged.
* Values are added to the existing card text, checks, report and history instead of new screens,
  so the card stays one coherent report.

### 6. What tests or checks were performed

* Build 459: `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 4m 21s,
  APK 11,694,880 bytes, SHA-256
  `44a06f1cbb940691de6c218913d54e377e1e88aec03c871a2e214363ee39960e`; `ConfigSplitIndexTest` 9
  tests, 0 failed.
* Emulator API 37 x86_64, build 459 installed over the v1.13.0 data:
  * Dashboard description: `… make 3 sample completions (best first), score the model on unseen
    tokens that follow the trained part and run automatic checks. …`.
  * Quick run, Continue from `proto_1225_110754` (checkpoint `proto_1225_123854`, 32 chunks, 512
    tokens, 2.34 tok/s): `budget: Quick (32 chunks) / start: continued from proto_1225_110754 (512
    tokens trained before this run) / … / checkpoint: proto_1225_123854 / unseen: NLL 12.344
    (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln
    256,000)`; `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL 12.344 (17.81 bits/token) on
    128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`, `✓ mask: 3 / 3
    prompts · all ids inside [16, 11262) · mask applied`, `✓ samples: 3 / 3 prompts returned
    tokens · readable text: 3 / 3`; `RUN HISTORY — newest first (5 runs)` with `#1 … eval 12.344`
    and `eval –` for the older runs; Report dialog: `app: 1.14.0 (versionCode 22)`, `unseen: NLL
    12.344 …`, `AUTOMATIC CHECKS (7 / 7 passed)`, `  ✓ unseen: NLL 12.344 …`, `RUN HISTORY
    (newest first, 5 runs)` with the eval values.
  * Start mode switched to `Start: fresh weights`; Quick fresh run (checkpoint `proto_1225_124759`,
    32 chunks, 512 tokens, 2.28 tok/s): `start: fresh weights (same deterministic start every
    run) / … / unseen: NLL 11.953 (17.24 bits/token) on 128 tokens after the trained part ·
    uniform reference 12.453 (ln 256,000)`, checks 7 / 7 passed, history 6 runs (`#1 … eval
    11.953`, `#2 … eval 12.344`, older `eval –`). The `vs previous` line of this run listed
    next-token loss, loss EMA, top-1 accuracy and speed but no unseen NLL: `prevSummary` did not
    copy `evalNll`.
* Fix: `prevSummary` copies `evalNll`.
* Build 460: same command → BUILD SUCCESSFUL in 3m 29s, APK 11,694,904 bytes, SHA-256
  `aa81c8f5870d5d94ac5ec9e693be66c8462368d7b90653f1e6e82d19eec21bee`; 9 tests, 0 failed. Installed
  over the build 459 data; start mode switched back to `Start: continue from a checkpoint` (the
  saved choice `proto_1225_110754 · 512 tokens` returned); Quick continue run (checkpoint
  `proto_1225_125838`, 32 chunks, 512 tokens, 2.36 tok/s): `start: continued from
  proto_1225_110754 (512 tokens trained before this run) / … / unseen: NLL 12.344 (17.81
  bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000) / vs
  previous Quick run (32 chunks): next-token loss +0.029 · loss EMA +0.191 · top-1 accuracy +0.6%
  · unseen NLL +0.391 · speed +0.07 tok/s`, checks 7 / 7 passed.
* Compatibility change (before the final build): `readyDetail` shows the unseen line only when the
  result has `evalNll` or `evalError`, so results saved before v1.14.0 keep the old detail text.
* Build 461 (before the review pass): same command → BUILD SUCCESSFUL in 3m 36s, APK 11,694,952
  bytes, SHA-256 `c46406c4c729fdadd0dae5f1894fa3a63e7c335f0fb02b7fe6119a55a03c6306`, versionCode
  22, versionName 1.14.0, native-code arm64-v8a + x86_64, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed. Installed over the build 460 data; Dashboard restored
  the saved Continue choice and the READY result (`unseen: NLL 12.344 …`); Settings `Installed:
  v1.14.0 · source: github.com/kengineerog/phonetrainerapp / Up to date: v1.14.0 (latest
  release: v1.13.0). / Last check: 2026-12-25 13:09:32` (expected: the v1.14.0 release did not
  exist yet); Quick continue run (checkpoint `proto_1225_131010`, 32 chunks, 512 tokens, 2.29
  tok/s): `start: continued from proto_1225_110754 (512 tokens trained before this run) / … /
  unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference
  12.453 (ln 256,000) / vs previous Quick run (32 chunks): next-token loss +0.000 · loss EMA
  +0.000 · top-1 accuracy +0.0% · unseen NLL +0.000 · speed −0.07 tok/s`; `AUTOMATIC CHECKS  7 /
  7 passed` (data, vocabulary, training, checkpoint, unseen, mask, samples); `RUN HISTORY —
  newest first (6 runs)` (`#1 … eval 12.344` `proto_1225_131010`, `#2 … eval 12.344`
  `proto_1225_125838`, `#3 … eval 11.953` `proto_1225_124759`, older entries `eval –`); no app
  `FATAL EXCEPTION`.
* Review pass fixes (section 9): one `unseenSummary(r)` helper used by the check and the detail
  line; the `unseen` check requires a finite positive NLL; doc slips corrected.
* Build 462 (final): same command → BUILD SUCCESSFUL in 3m 59s, APK 11,694,752 bytes, SHA-256
  `ce6a6b5479022982f3322d06e8c9b452b31fa07828db5dc45bf1cb7e4d22c414`, versionCode 22,
  versionName 1.14.0, native-code arm64-v8a + x86_64, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed. Installed over the build 461 data; Dashboard restored
  the saved Continue choice and the READY result (`unseen: NLL 12.344 (17.81 bits/token) on 128
  tokens after the trained part · uniform reference 12.453 (ln 256,000)`, rendered through the
  new helper); Settings `Installed: v1.14.0 · source: github.com/kengineerog/phonetrainerapp / Up
  to date: v1.14.0 (latest release: v1.13.0). / Last check: 2026-12-25 13:29:38`; Quick continue
  run (checkpoint `proto_1225_133019`, 32 chunks, 512 tokens, 2.30 tok/s): `start: continued from
  proto_1225_110754 (512 tokens trained before this run) / … / unseen: NLL 12.344 (17.81
  bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000) / vs
  previous Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0%
  · unseen NLL +0.000 · speed +0.01 tok/s`; `AUTOMATIC CHECKS  7 / 7 passed` with `✓ unseen: NLL
  12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln
  256,000)` (built by the new check code), `✓ mask`, `✓ samples`; `RUN HISTORY — newest first (6
  runs)` (`#1 … eval 12.344` `proto_1225_133019`, `#2 … eval 12.344` `proto_1225_131010`, `#3 …
  eval 12.344` `proto_1225_125838`); no app `FATAL EXCEPTION`; `ui.xml` removed from `/sdcard`.

### 7. Results

* The automatic prototype now reports a real held-out NLL on unseen tokens after the trained part
  next to the uniform reference ln(256,000) = 12.453, in the card detail, the `unseen` check,
  the report, the run history and the "vs previous run" line. Measured on the emulator (five
  Quick runs, 32 chunks, 512 trained tokens each): continue runs NLL 12.344 (17.81 bits/token)
  on 128 tokens; fresh run NLL 11.953 (17.24 bits/token); the continue runs repeated 12.344 (the
  same deterministic start), and the "vs previous" line showed `unseen NLL +0.391` against the
  fresh run and `unseen NLL +0.000` against the previous continue run. Final release build 462
  (11,694,752 bytes, SHA-256 `ce6a6b54…`).
* Release record: GitHub release `v1.14.0` (id 497749523, tag and `main` at `2e1a7e8`), asset
  `IMA-Trainer-1.14.0.apk` 11,694,752 bytes, digest `sha256:ce6a6b54…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.14.0 (latest release: v1.14.0).`, `Last check: 2026-12-25 13:39:45`.

### 8. What remains unresolved

* Not exercised on the emulator: evaluation of an SAF/microSD token stream (`evaluateUri`), a
  stream that ends at the trained part (`evalError`), an evaluator failure, and the display of a
  result saved before v1.14.0 (the branch is a simple `has()` test; the history already shows
  `eval –` for old entries).
* The evaluator does not cut chunks at EOS and reads the next 128 stream tokens as they are, so
  the held-out sample can cross document boundaries; it is a small sample (128 tokens), not a
  validation-set protocol.
* `Auto.kt` is now 1,116 lines and still one object owning the pipeline, result formatting, check
  building, report and history I/O; moving the formatting out (with a single source for the
  unseen wording, now in `unseenSummary`) is the next structural pass.
* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality (longer outputs / more stage reports), declared fixed tensors, and the
  `docs/ARCHITECTURE.md` trim.

### 9. Review pass on build 461 (before the release)

* An independent audit of the build 461 change (scores: spec 8, design 8, correctness 8, quality
  8) verified the evaluator contract in `engine/src/jni.cpp` (lock around `evaluateChunk`,
  `TokenReader` closes the fd, `trainedTokens` equals the stream offset consumed, the skip branch
  is unreachable, `generate` also takes the session mutex), the live card, the report, and the
  six checkpoints. It named these gaps:
  * the unseen wording was built twice (`buildChecks` and `readyDetail`);
  * the `unseen` check condition `et > 0 && nll > 0.0` could never fail once the field exists;
  * `Auto.kt` (1,116 lines) is still one object; `evalChunks` and `evalStartToken` are stored but
    not displayed;
  * doc slips: "three Quick runs" (four before the final run), `Auto.kt` "1,049 lines" in
    current-state docs, `docs/FEATURES.md` citing build 459 only.
* Fixes applied (all before the release):
  * `unseenSummary(r)` builds the unseen line once; the `unseen` check and the `unseen:` detail
    line call it;
  * the `unseen` check now requires `et > 0 && nll.isFinite() && nll > 0.0`;
  * doc slips corrected (five Quick runs on builds 459–462, `Auto.kt` 1,116 lines, FEATURES
    lists builds 459–462);
  * build 462 built and re-checked on the emulator (section 6); release finished in the
    documented order (dist, commit, push, release, updater check, record).
* Kept as is (with reasons): `evalChunks`, `evalStartToken` and `evalUniformNll` stay in the
  saved result as provenance of the measurement; the try/catch in `evaluateUnseen` stays as a
  guard for an inconsistent source; splitting `Auto.kt` is the next round's structural pass, not
  a defect of this change.

## 2026-12-25 — v1.13.0: the large Kotlin files are split

### 1. What problem or opportunity was identified

* Priority 4 in `docs/PROJECT_STATUS.md`: "Split the large Kotlin files (`ScreensA.kt` for four
  screens, `Core.kt` for six objects) when they are next touched, and trim `docs/ARCHITECTURE.md`
  where it repeats the README."
* The audits of v1.11.0 and v1.12.0 scored the design low for the same reason: one file held
  several screens or several objects (`Core.kt` 1,292 lines, `ScreensA.kt` 1,517 lines,
  `ScreensB.kt` 839 lines, `Ui.kt` 320 lines).

### 2. What was investigated

* `Core.kt` held six top-level objects and three data classes, with no private top-level
  helpers: Engine (lines 38–224), Storage (226–367), Datasets (369–762), Tokenizer (764–915),
  TokenSrc/Arm/ExperimentDef and Experiments (917–1048), CheckpointStore (1050–1292).
* `ScreensA.kt` held three top-level spinner helpers (`Spinner.onSelect`, `Spinner.select`,
  `restoreIndex`) and four screen classes (Dashboard 54–528, Datasets 534–826, Vocabulary
  832–1087, Training 1093–1517).
* `ScreensB.kt` held four screens (Hardware, Experiments, Checkpoints, Settings) and two small
  objects: `ProfileStore` (saved scheduler profile, used only by the Experiments screen) and
  `CheckpointJobs` (process-wide import/export job state used by the Checkpoints screen).
* Kotlin allows top-level declarations of one package in any file, so moving whole declarations
  does not change name resolution or behaviour; only `private` top-level declarations would have
  to move with their users (there were none).

### 3. What changes were implemented

* `Core.kt` deleted; new files (same package, the former import list in each): `Engine.kt`,
  `Storage.kt` (Storage and `ProfileStore`), `Datasets.kt`, `Tokenizer.kt`, `Experiments.kt`
  (`TokenSrc`, `Arm`, `ExperimentDef`, `Experiments`), `CheckpointStore.kt`.
* `ScreensA.kt` deleted; new files: `DashboardScreen.kt`, `DatasetsScreen.kt`,
  `VocabularyScreen.kt`, `TrainingScreen.kt`. `ScreensB.kt` deleted; new files:
  `HardwareScreen.kt`, `ExperimentsScreen.kt`, `CheckpointsScreen.kt` (with `CheckpointJobs`),
  `SettingsScreen.kt`.
* The three spinner helpers moved from `ScreensA.kt` to `Ui.kt`.
* `app/build.gradle.kts`: version 1.13.0, versionCode 21.
* No code line changed in the move except `ProfileStore` moving to `Storage.kt` (same body:
  `Storage.prefs(ctx).getInt("sched_profile", 1)`) and comments that name moved files.

### 4. Files and components affected

* Deleted: `Core.kt`, `ScreensA.kt`, `ScreensB.kt` in `app/src/main/java/com/iqmax/ima/`.
* New: `Engine.kt`, `Storage.kt`, `Datasets.kt`, `Tokenizer.kt`, `Experiments.kt`,
  `CheckpointStore.kt`, `DashboardScreen.kt`, `DatasetsScreen.kt`, `VocabularyScreen.kt`,
  `TrainingScreen.kt`, `HardwareScreen.kt`, `ExperimentsScreen.kt`, `CheckpointsScreen.kt`,
  `SettingsScreen.kt`.
* Changed: `Ui.kt` (spinner helpers), `app/build.gradle.kts` (version), `docs/ARCHITECTURE.md`
  (file map and section titles), `README.md` (file list).
* No native, resource, manifest, dependency or data format change.

### 5. Why the chosen implementation is appropriate

* Pure move of whole declarations: no logic rewrite and no behaviour change, so the only risk is
  a wrong name or import, which the Kotlin compiler reports.
* File sizes now match their content: one object or one screen per file (largest screen
  `DashboardScreen.kt` 507 lines, largest core file `Datasets.kt` 431 lines). `Auto.kt` (1,049
  lines) stays one file because it is a single object with shared private state.

### 6. What tests or checks were performed

* After the first split step (`Core.kt` and `ScreensA.kt`) and the `ScreensB.kt` step:
  `gradle --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 51s (build
  456), APK 11,690,720 bytes, SHA-256
  `f9d196e74a96841faefc680ad210d8f7f17a28d2ab95745b4e9f3bfa037f76f3`. Then `ProfileStore` was
  moved from `ExperimentsScreen.kt` to `Storage.kt`.
* Build 457 (before the review pass): same command → BUILD SUCCESSFUL in 3m 17s, APK 11,690,716
  bytes, SHA-256 `0dba5f37c9b8622f55d24f5de4eac41e4f3c70836c4fe70e37ab2efc5b9b37b9`. The emulator
  sweep below ran on build 457.
* Build 458 (final, after the review pass in section 9: unused imports removed, section banners
  removed): same command → BUILD SUCCESSFUL in 3m 22s, APK 11,690,724 bytes, SHA-256
  `eb39af5dc160527540be5d9076b2e7f9a55669a26060b2abba86204819ecc8e0`, versionCode 21,
  versionName 1.13.0, native-code arm64-v8a + x86_64, certificate `ee3194a2…`;
  `ConfigSplitIndexTest` 9 tests, 0 failed. Installed over the build 457 data on the emulator and
  the eight tabs opened again: Dashboard `Quick: 32 chunks × 16 tokens (512 tokens)`, `Start:
  continue from a checkpoint`, `proto_1225_110754 · 512 tokens`, READY; Datasets `HUGGING FACE
  DATASET MANAGER`, `IMA DATASET CATALOGUE`; Vocabulary `CONSTRUCT VOCABULARY (256,000 TOKENS)`;
  Training `Tokenize raw file…`; Hardware `CPU TOPOLOGY & SCHEDULER` (`possible 4 · online 4 /
  P-cores: [0,1] · E-cores: [2,3]`); Experiments `CONTROLLED EXPERIMENTS`, `Q: Does shared
  recurrent depth improve loss per token?`; Checkpoints `PROTO_1225_114052 · VALID LAYOUT`,
  `PROTO_1225_110754 · VALID LAYOUT`; Settings `Installed: v1.13.0 · source:
  github.com/kengineerog/phonetrainerapp / Up to date: v1.13.0 (latest release: v1.12.0).`; no
  app `FATAL EXCEPTION`.
* Emulator API 37 x86_64, build 457 installed over the v1.12.0 data; all eight tabs opened:
  * Dashboard: saved choices restored (`Quick: 32 chunks × 16 tokens (512 tokens)`, `Start:
    continue from a checkpoint`, `proto_1225_110754 · 512 tokens`), last result READY (`budget:
    Quick (32 chunks) / start: continued from proto_1225_110754 (512 tokens trained before this
    run) …`).
  * Datasets: `HUGGING FACE DATASET MANAGER`, `IMA DATASET CATALOGUE`; Inspect
    `Trelis/tiny-shakespeare` → `Configs (1): default`, `Splits (2): train, test`, `FILES (9)`,
    `test.csv  116.4 KB  [git]  · default/test`, `input.txt  1.1 MB  [git]  · default/?`.
  * Vocabulary: the page text and the `CONSTRUCT VOCABULARY (256,000 TOKENS)` card.
  * Training: `Tokenize raw file…`, `Optimizer`, `State:` line.
  * Hardware: CPU topology (`possible 4 · online 4 / P-cores: [0,1] · E-cores: [2,3] …`) and
    the benchmark card.
  * Experiments: `CONTROLLED EXPERIMENTS`, `Q: Does shared recurrent depth improve loss per
    token? / Arms: / • Recurrent: …`, token picker `[internal] input.txt_82186.tokens (480812
    tokens)`.
  * Checkpoints: `directory: … / engine: current session has 0 steps / 0 tokens`,
    `PROTO_1225_114052 · VALID LAYOUT`, `PROTO_1225_110754 · VALID LAYOUT`.
  * Settings: storage text; in-app update check `Installed: v1.13.0 · source:
    github.com/kengineerog/phonetrainerapp / Up to date: v1.13.0 (latest release: v1.12.0). /
    Last check: 2026-12-25 12:04:19` (expected: the v1.13.0 release did not exist yet).
  * No app `FATAL EXCEPTION`; `ui.xml` removed from `/sdcard`.
  * Not exercised on build 457: a training run, a dataset download, an experiment run and
    checkpoint import/export (their code was not changed).

### 7. Results

* The three large files are gone; each screen and each core object now has its own file, with
  only the imports it uses, and the app builds and shows the same screens on the emulator. Final
  release build 458 (11,690,724 bytes, SHA-256 `eb39af5d…`).
* Release record: GitHub release `v1.13.0` (id 497694110, tag and `main` at `5e70827`), asset
  `IMA-Trainer-1.13.0.apk` 11,690,724 bytes, digest `sha256:eb39af5d…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.13.0 (latest release: v1.13.0).`, `Last check: 2026-12-25 12:24:52`.

### 8. What remains unresolved

* `Auto.kt` (1,049 lines) is still one file (a single object with shared state); splitting it
  would need a design change, not a move.
* `docs/ARCHITECTURE.md` still repeats some README detail (priority 4, second half).
* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors.

### 9. Review pass on build 457 (before the release)

* An independent audit of the build 457 change (scores: spec 8, design 8, correctness 8, quality 7)
  compared the old files from git with the new ones line by line: all 3,630 old logic lines were
  present unchanged (2 comment lines added), no private top-level declaration was lost, the build
  log had 0 compiler warnings and the emulator showed versionCode 21. It found these gaps:
  * the import lists were copied wholesale: 203 of 371 import lines were unused in the 15 files;
  * the old section banners (`// 1. Dashboard`, `// 5. Hardware` …) remained at the top of files
    that now hold one screen;
  * the second half of priority 4 (`docs/ARCHITECTURE.md` trim) was not done;
  * the round was not finished yet (expected at audit time).
* Fixes applied (all before the release):
  * a scan removed every import whose name does not occur in its file body (`Ui.kt` kept all 19;
    imports 371 → 168; source lines 6,355 → 6,120);
  * the section banners were removed from the one-screen files;
  * the `ARCHITECTURE.md` trim stays listed as open in `docs/PROJECT_STATUS.md`;
  * build 458 built and was re-checked on the emulator (section 6); release finished in the
    documented order (dist, commit, push, release, updater check, record).
* Remaining design notes: `Auto.kt` (1,049 lines, one object with shared private state) is now the
  only large file; splitting it needs a design change (`PrototypeChecks` / `PrototypeReport` on
  top of the `AutoPrototype` state), not a move. `Datasets.kt` (408 lines) is the largest core
  file.

## 2026-12-25 — v1.12.0: dashboard prototype choices are saved

### 1. What problem or opportunity was identified

* Known limitation (`docs/PROJECT_STATUS.md`): "The checkpoint chosen in the Continue selector is
  kept in memory only; a tab switch or a new app process resets it to `Latest valid` (fresh
  weights and `Latest valid` on a new process)." The budget spinner and the start-mode spinner
  also reset on every rebuild (the Dashboard is rebuilt on each tab switch) and on a new app
  process.
* A user who picks Standard or a specific checkpoint for a longer experiment lost that choice
  after looking at another tab or closing the app.

### 2. What was investigated

* `DashboardScreen.build()` (ScreensA.kt) created the three spinners fresh, reset `selectedCkpt`
  to null and saved nothing.
* `AutoPrototype` (Auto.kt) already reads and writes small settings through `Storage.prefs(ctx)`
  (`ima_settings` SharedPreferences), used for the HF token, storage folder, scheduler profile and
  the Automatic prototype's training configuration.
* The Continue spinner is filled later by `showCkptChoices` (on a card refresh when the checkpoint
  directory changes), and Android calls a spinner's selection listener on layout and when the
  adapter changes. A selection callback with position 0 before the list is loaded must not
  overwrite the saved choice.

### 3. What changes were implemented

* New `PrototypePrefs` object (`PrototypePrefs.kt`): `budget`/`setBudget` (`proto_budget`, index
  0..2), `continueFromCheckpoint`/`setContinueFromCheckpoint` (`proto_start_mode`, 0 fresh / 1
  continue) and `continueCheckpoint`/`setContinueCheckpoint` (`proto_continue_ckpt`, name or ""
  for latest valid), all in `Storage.prefs`.
* `DashboardScreen` (ScreensA.kt): `build()` restores `selectedCkpt` and the budget and start
  spinners; the listeners save only when the value differs from the saved one; the checkpoint
  spinner is enabled when the saved mode is continue; `showCkptChoices` ignores selection
  callbacks while it rebuilds the adapter (`loadingChoices` flag) and also ignores callbacks
  while the list is empty; a saved checkpoint that is not in the valid list is cleared (with its
  saved name) and `Latest valid` is shown.
* `app/build.gradle.kts`: version 1.12.0, versionCode 20.

### 4. Files and components affected

* `app/src/main/java/com/iqmax/ima/PrototypePrefs.kt` (new: saved Dashboard prototype choices).
* `app/src/main/java/com/iqmax/ima/ScreensA.kt` (DashboardScreen).
* `app/build.gradle.kts` (version).
* No native code change and no data format change (the preferences file gains three keys).

### 5. Why the chosen implementation is appropriate

* `Storage.prefs` is the existing settings store; no new file or dependency.
* The saved name is checked against the valid checkpoint list on every refresh, so a deleted
  checkpoint is never passed to `AutoPrototype.start`; the fallback is the same `Latest valid`
  path the app already used.
* The rebuild guard keeps Android's adapter callbacks from being taken for a user choice, so
  restoring a saved choice is not undone by the first layout pass.

### 6. What tests or checks were performed

* Build 454 (before the review pass): `gradle --no-daemon testDebugUnitTest assembleRelease` →
  BUILD SUCCESSFUL in 3m 29s, APK 11,690,536 bytes, SHA-256
  `cf3996bba10b64cda4c873ba4b80c287f5f4ef0cf2c610064c45ce38ab511ec3`. On build 454 the emulator
  checks ran (saved choices, fallback, fresh Quick run 6/6 checks saving `proto_1225_110754`).
* Build 455 (final, after the review pass in section 9): same command → BUILD SUCCESSFUL in 3m 46s,
  APK 11,691,108 bytes, SHA-256
  `fae6155fba8e23b9b8256fdfb8530257a0df5be92077fc5a7433eacca231a931`, versionCode 20,
  versionName 1.12.0, native-code arm64-v8a + x86_64, certificate `ee3194a2…`; unit tests
  `ConfigSplitIndexTest` 9 tests, 0 failed.
* Build 455 on the emulator (installed over build 454 data): the Dashboard restored `Standard`,
  `Start: continue from a checkpoint`, chosen `proto_1225_110754 · 512 tokens` and the hint
  `Continue (chosen checkpoint): load proto_1225_110754 (512 tokens trained) first, …`.
  * Chose budget `Quick: 32 chunks × 16 tokens (512 tokens)` and pressed Start: RUNNING at 2/32
    chunks after 28 s … 30/32 after 210 s (2.26–2.46 tok/s) → READY, `budget: Quick (32 chunks) /
    start: continued from proto_1225_110754 (512 tokens trained before this run) / … / checkpoint:
    proto_1225_114052`, `AUTOMATIC CHECKS 6 / 6 passed`, `RUN HISTORY — newest first (4 runs)`
    with `#1 12-25 11:44 · Quick 32 chunks · from proto_1225_110754 (512 tokens before) / 512
    tokens · EMA 18.719 · next 12.041 · top-1 2.1%`.
  * Afterwards the Continue spinner listed `proto_1225_114052 · 1,024 tokens` and
    `proto_1225_110754 · 512 tokens`; the Dashboard still showed the chosen `proto_1225_110754 ·
    512 tokens` and the `(chosen checkpoint)` hint (the list rebuild did not replace the saved
    choice).
* Emulator API 37 x86_64, build 454 installed over the v1.11.0 data (one valid checkpoint
  `PROTO_1225_034336`, 512 steps, run history 2 runs).
  * First Dashboard build after the upgrade (no saved keys): `Quick: 32 chunks × 16 tokens (512
    tokens)`, `Start: fresh weights`, `Latest valid: proto_1225_034336` — the old defaults.
  * Fresh Quick run on build 454 (Start pressed): RUNNING at 3/32 chunks after 23 s … 30/32 after
    206 s (2.19–2.42 tok/s) → READY; `AUTOMATIC CHECKS 6 / 6 passed` (`data: token stream
    input.txt_82186.tokens · 480,812 tokens`, `vocabulary: 11,262 tokens loaded · hash
    69afe6f26e40`, `training: 32 / 32 chunks · 512 tokens of max 512`, `checkpoint:
    proto_1225_110754 · 64.1 MB · weights 32,000,000 B + manifest ok`, `mask: 3 / 3 prompts · all
    ids inside [16, 11262)`, `samples: 3 / 3 prompts returned tokens · readable text: 3 / 3`);
    `RUN HISTORY — newest first (3 runs)`. Checkpoints then held `PROTO_1225_110754` and
    `PROTO_1225_034336`, both `VALID LAYOUT`.
  * Set budget `Standard: 128 chunks × 16 tokens (2,048 tokens)`, start mode `Start: continue from
    a checkpoint`, Continue checkpoint `proto_1225_034336 · 512 tokens` (the spinner listed
    `Latest valid: proto_1225_110754`, `proto_1225_110754 · 512 tokens`, `proto_1225_034336 · 512
    tokens`); hint `Continue (chosen checkpoint): load proto_1225_034336 (512 tokens trained)
    first, …`.
  * Tab switch Datasets → Dashboard: same three selections and hint.
  * `am force-stop com.iqmax.ima` and relaunch: same three selections and hint.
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
  * No app `FATAL EXCEPTION`; `ui.xml` removed from `/sdcard`; font scale back to 1.0.

### 7. Results

* The Dashboard keeps the selected budget, start mode and Continue checkpoint across a tab
  switch, an activity recreation and a new app process; a chosen checkpoint that disappears falls
  back to `Latest valid`, and the restored choice drives an actual continued run. Final release
  build 455 (11,691,108 bytes, SHA-256 `fae6155f…`).
* Release record: GitHub release `v1.12.0` (id 497666836, tag and `main` at `4163fd6`), asset
  `IMA-Trainer-1.12.0.apk` 11,691,108 bytes, digest `sha256:fae6155f…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.12.0 (latest release: v1.12.0).`, `Last check: 2026-12-25 11:49:08`.

### 8. What remains unresolved

* Not exercised: a fresh install on the emulator (no saved keys; the upgrade with missing keys
  was verified and shows the same defaults), a saved Continue mode with no valid checkpoint at
  all, and checkpoint lists with many entries.
* Emulator state after the checks (build 455): two checkpoints `proto_1225_114052` (1,024 tokens,
  from the continued run) and `proto_1225_110754` (512 tokens); Dashboard choices `Quick`,
  Continue, chosen `proto_1225_110754`; run history 4 runs.
* The token stream, raw-source and experiment file selections still live in memory only.
  Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors, splitting large Kotlin files.

### 9. Review pass on build 454 (before the release)

* An independent audit of the build 454 change (scores: spec 8, design 5, correctness 8, quality 7)
  checked the code, build log, APK, test XML and the emulator, and found these gaps:
  * the preference helpers lived in `AutoPrototype` (the pipeline object) while the screen owned
    the policy;
  * the budget and start-mode listeners saved the restored value again on the initial layout
    callbacks;
  * the guard comment in the checkpoint listener explained only one of its two conditions;
  * Start in Continue mode with the restored choice was not exercised (the feature's main path);
  * `PROJECT_STATUS.md` did not list v1.12.0 in the "no native source change" sentence;
  * the release pipeline was not finished yet (as expected at audit time).
* Fixes applied (all in the working tree before the release):
  * the three keys moved to the new `PrototypePrefs` object (`PrototypePrefs.kt`); `Auto.kt` has
    no net change;
  * the budget and start-mode listeners write only when the value differs from the saved one;
  * the checkpoint listener comment names both conditions (rebuild in progress, list not loaded);
  * `PROJECT_STATUS.md` lists v1.12.0 in the native-source sentence; release finished in the
    documented order (dist, commit, push, release, updater check, record);
  * build 455 re-verified on the emulator including an actual continued run from the restored
    chosen checkpoint (section 6).
* Remaining design gap: `ScreensA.kt` and the other large Kotlin files are still not split.

## 2026-12-25 — v1.11.0: dataset manifest records config and split

### 1. What problem or opportunity was identified

* Priority 4 in `docs/PROJECT_STATUS.md` was open: "Record config/split in the dataset manifest."
  The manifest entry stored id, revision, path, size, SHA-256, category, license, storage, status
  and dedup, but not the dataset config or split of the file.
* Many Hugging Face datasets have several configs whose files share a name pattern:
  `wikimedia/wikipedia` has 323 language configs (`20231101.<lang>/train-…`) and
  `HuggingFaceFW/fineweb` 114 (`data/<crawl>/…`, `sample/10BT/…`). Without the config and split
  in the manifest, two entries can look alike and cannot be traced to their source config/split.

### 2. What was investigated

* `Core.kt` `Datasets.fetchMeta` read `/api/datasets/<id>` (sha, cardData.license, gated,
  lastModified, downloads). The card often holds `configs` (`config_name`, `data_files` with
  `split` and a path glob per config) and `dataset_info` (config_name, splits names).
  `Trelis/tiny-shakespeare` and `codeparrot/codeparrot-clean` have no card configs; their splits
  come from the datasets-server.
* `https://datasets-server.huggingface.co/splits?dataset=<url-encoded id>` returns the served
  `(config, split)` pairs for the datasets the viewer serves (tiny-shakespeare: default/train,
  default/test; fineweb: 114 configs × train; wikipedia: 323 configs × train). `allenai/dolma`
  returns HTTP 501, so it has no served list.
* In the Datasets screen downloads go through `Datasets.download`, which writes the manifest
  entry in two places (SAF and internal storage). `Auto.downloadDefault` also calls `download`.
* The emulator manifest already held an old entry (input.txt from earlier rounds) without any
  config/split keys, so old entries must stay readable.

### 3. What changes were implemented

* `Datasets.fetchMeta` (Core.kt) now also returns `configs`, `splits` and `configFiles`:
  * served `(config, split)` pairs from `datasets-server.huggingface.co/splits?dataset=<id>`
    through the shared `Datasets.get` (4 s connect, 8 s read; errors are ignored);
  * card `configs[].config_name` / `data_files[].split` / `data_files[].path` (glob per config
    and split), card `dataset_info` (array or object: config_name and splits[].name); names come
    from the served list first, card names fill gaps.
* New `Datasets.configSplitIndex(meta)` builds a `ConfigSplitIndex` (new file `ConfigSplit.kt`, pure
  Kotlin) that compiles the card globs (`*` = one path segment, `**` = any, `?` = one character)
  and resolves a repository file path to `(config, split)`:
  1. the matching card glob with the most literal characters wins (so `data/CC-MAIN-2013-20/*`
     beats `data/*/*`);
  2. else, only for a data-file name (known data extension, optional `.gz`/`.zst`/`.zip`/`.tar`/
     `.xz`/`.bz2` suffix), the split is the longest served split name that the file name starts
     with (`train-…`, `test.csv`, `val_…`), or a folder equal to a split name;
  3. the config is a folder equal to a served config name, or the only config of the dataset when
     it has exactly one.
  A part the rules do not identify stays `""`. `ConfigSplitIndex.label`/`tag` hold the shared
  display text (`default/test`, `default/?`, `config/split unknown`).
* `Datasets.download(..., config, split, onProgress)` writes `config` and `split` into the entry
  in both the SAF and the internal path; `downloadToFile` takes the same two values; both paths use
  the new shared helpers `manifestEntry` and `recordEntry`.
* `ScreensA.kt` DatasetsScreen: the dataset card shows `Configs (N): first 4 names … (+K more)` and
  `Splits (N): …`, or `not reported by Hugging Face metadata`; file rows add `· config/split`
  (`?` for the unknown half); the dataset card stays above the file list (the file list used to
  replace it); the Transfer status manifest lists `[config/split]` per entry, with
  `config/split unknown` for old entries.
* `Auto.kt` `downloadDefault` resolves config/split from the metadata and passes them to `download`.
* `app/src/test/java/com/iqmax/ima/ConfigSplitIndexTest.kt` (new): 9 JVM tests for the resolver;
  `app/build.gradle.kts` adds `testImplementation("junit:junit:4.13.2")`.
* `app/build.gradle.kts`: version 1.11.0, versionCode 19.

### 4. Files and components affected

* `app/src/main/java/com/iqmax/ima/Core.kt` (Datasets: get timeouts, fetchMeta, configSplitIndex,
  manifestEntry, recordEntry, download, downloadToFile).
* `app/src/main/java/com/iqmax/ima/ConfigSplit.kt` (new: ConfigSplitIndex, Pattern, label, tag).
* `app/src/main/java/com/iqmax/ima/ScreensA.kt` (DatasetsScreen: namesPreview, manifest text,
  renderMeta, loadTree, download).
* `app/src/main/java/com/iqmax/ima/Auto.kt` (downloadDefault).
* `app/src/test/java/com/iqmax/ima/ConfigSplitIndexTest.kt` (new).
* `app/build.gradle.kts` (version, test dependency).
* No native code change and no format break: the manifest gets two new keys; vocabulary, token
  stream and checkpoint formats are unchanged.

### 5. Why the chosen implementation is appropriate

* The metadata sources are the public Hugging Face ones the app already uses; the datasets-server
  call goes through the shared `get` with short timeouts (4 s connect, 8 s read) and never blocks
  inspection or a download when it fails.
* The card globs are the declaration of which files belong to which config/split; taking the most
  specific match handles overlapping patterns (`data/*/*` vs `data/CC-MAIN-…/*`) without a
  dataset-specific table. The matcher supports `*`, `**` and `?`; character classes and braces
  are treated literally (a documented limit).
* Empty values for unknown parts keep the manifest honest: the UI shows `?` / `unknown` instead of
  filling in a value. Path rules apply only to data files, so scripts and markdown never get a
  split. Old entries need no migration.
* The resolver is a pure Kotlin class in its own file, so it runs as a host JVM unit test without
  an emulator; the display text lives in `label`/`tag` so the screen does not repeat the rules.

### 6. What tests or checks were performed

* Before the build, the matching algorithm was mirrored in a short Python script and run against
  live Hugging Face metadata (`/api/datasets/<id>` + datasets-server splits) for tiny-shakespeare,
  codeparrot-clean, fineweb, wikipedia and dolma: all test paths resolved as expected (for example
  `20231101.en/train-00000-of-00001.parquet` → `20231101.en/train`,
  `data/CC-MAIN-2013-20/000_00000.parquet` → `CC-MAIN-2013-20/train`,
  `sample/10BT/000_00000.parquet` → `sample-10BT/train`, `test.csv` → `default/test`, dolma splits
  HTTP 501 → `("", "")`).
* Build 45 failed to compile (`Core.kt:454:132 Unresolved reference 'it_'`: `"$it_"` in a string
  template is read as identifier `it_`); fixed to `"${it}_"` (and `"${it}-"`, `"${it}."`).
* Build 451: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 1s (11,685,624 bytes).
  After a UI review of the build 451 code the dataset card was kept above the file list (it used
  to be removed when the file list loaded); build 452: BUILD SUCCESSFUL in 2m 57s, APK 11,685,552
  bytes, SHA-256 `18695df7cb98b43b656b47c3a3381ee032b7c7e054c08841aa5e57ddf182ae89`.
* Emulator build 452 (before the review pass): tiny-shakespeare card and file rows (non-data files
  then showed `default/?` and `default/train`), `test.csv` download stored `[default/test]`, old
  `input.txt` entry `[config/split unknown]`, wikipedia card and file tags, dolma `not reported`;
  screenshots of the cards checked.
* Review pass on build 452 (section 9): moves and fixes; then `gradle --no-daemon
  testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL in 3m 27s, APK 11,688,820 bytes, SHA-256
  `81a5c5095591a0521c0cbe30a2d61368938b9a20f86042cdb7f64dc42b6e3453` (build 453), versionCode 19,
  versionName 1.11.0, native-code arm64-v8a + x86_64, certificate SHA-256 `ee3194a2…`.
* Unit test `gradle --no-daemon testDebugUnitTest` → `ConfigSplitIndexTest`: 9 tests, 0 failed,
  0.371 s. First run: 9 tests, 2 failed — both were wrong expectations in the test (the helper
  `r()` returns `config + "/" + split`, so both-empty is `/`, not `""`); fixed in the test, no
  implementation change.
* Emulator API 37 x86_64, build 453 installed over the v1.10.0 data (checkpoint
  `PROTO_1225_034336`, vocabulary 11,262 tokens, old manifest entry for `input.txt`):
  * `Trelis/tiny-shakespeare` → Inspect: dataset card `Configs (1): default`, `Splits (2): train,
    test`; `FILES (9)` rows `.gitignore  8 B  [git]`, `download.py  401 B  [git]`, `README.md  497
    B  [git]`, `LICENSE  1.0 KB  [git]`, `create_dataset.py  1.8 KB  [git]`, `.gitattributes  2.3 KB
    [git]` (no tag: non-data files), `test.csv  116.4 KB  [git]  · default/test`, `input.txt  1.1
    MB  [git]  · default/?`, `train.csv  1.2 MB  [git]  · default/train`. Selected `test.csv`
    (`Selected: 1 files · 116.4 KB`) → Download selected → `USE INTERNAL STORAGE` → `Download
    finished: 1/1 files verified → internal app storage.` (the refactored `manifestEntry`/`recordEntry`
    path); manifest text `· Trelis/tiny-shakespeare/input.txt [config/split unknown] — 1.1 MB —
    verified — unique` (old entry) and `· Trelis/tiny-shakespeare/test.csv [default/test] — 116.4
    KB — verified — unique`; `/sdcard/Android/data/com.iqmax.ima/files/raw/Trelis_tiny-shakespeare/`
    held `input.txt` and `test.csv` (119,222 bytes).
  * `wikimedia/wikipedia` → Inspect: `Configs (323): 20231101.ab, 20231101.ace, 20231101.ady,
    20231101.af … (+319 more)`, `Splits (1): train`; `FILES (557)` rows such as
    `20231101.cr/train-00000-of-00001.parquet  35.2 KB  [LFS sha256]  · 20231101.cr/train` (no
    download).
  * `allenai/dolma` → Inspect (datasets-server returns HTTP 501): `Configs: not reported by
    Hugging Face metadata`, `Splits: not reported by Hugging Face metadata`; `FILES (11)`.
  * No `FATAL EXCEPTION` from the app; test screenshots and `ui.xml` removed from `/sdcard`.

### 7. Results

* A download now records the dataset config and split (`config`, `split`) next to the existing
  manifest fields; the Datasets screen shows the available config/split names, the config/split
  of each file row when the metadata identifies it, and the stored values in the manifest text.
  Old entries keep working and show `config/split unknown`. The resolver rules are covered by 9
  host JVM tests. Final release build 453 (11,688,820 bytes, SHA-256 `81a5c509…`).
* Release record: GitHub release `v1.11.0` (id 497627567, tag and `main` at `47caf83`), asset
  `IMA-Trainer-1.11.0.apk` 11,688,820 bytes, digest `sha256:81a5c509…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.11.0 (latest release: v1.11.0).`, `Last check: 2026-12-25 10:57:48`.

### 8. What remains unresolved

* SAF/microSD download with config/split was not exercised on the emulator; neither was the
  Automatic prototype's fresh-state download (it passes the resolved values for
  `Trelis/tiny-shakespeare/input.txt`: config `default`, split unknown).
* Datasets whose metadata the viewer does not serve and whose card declares no configs record
  unknown config/split; unusual file names can also give an unknown part. Card globs with
  character classes or braces are not supported.
* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors, splitting large Kotlin files (the resolver moved to
  `ConfigSplit.kt`; `Core.kt` and `ScreensA.kt` are still large).

### 9. Review pass on build 452 (before the release)

* An independent audit of the build 452 change (scores: spec 8, design 5, correctness 6, quality 5)
  found these gaps:
  * the file-name prefix rule could mark non-data files as a split (`train.py` → `default/train`,
    `test_utils.py` → `default/test`), which the emulator output of build 452 showed as
    `· default/?` / `· default/train` on `.gitignore` and `README.md`;
  * the "never guessed" wording overstated the rules (path rules are still a heuristic);
  * the datasets-server call (6 s + 12 s timeouts) duplicated `Datasets.get` and could slow
    inspect and the Automatic prototype;
  * card globs with character classes or braces are not matched, and this limit was not listed;
  * the resolver was added to the already large `Core.kt` and had no committed test;
  * the manifest entry code was duplicated between the internal and SAF download paths.
* Fixes applied (all in the working tree before the release):
  * path rules apply only to data-file names (`ConfigSplitIndex.isDataName`: known data
    extension, optional compression suffix), so scripts, markdown, configuration and
    extensionless files record unknown config/split unless a card glob matches them;
  * the resolver moved to `ConfigSplit.kt` (`ConfigSplitIndex`, `Pattern`, `isDataName`, `glob`,
    `label`, `tag`) with `Datasets.configSplitIndex(meta)` as the factory; `ScreensA.kt` and
    `Auto.kt` use the factory and the shared `label`/`tag` helpers;
  * the datasets-server call uses `get(ctx, url, connectMs = 4000, readMs = 8000)` and the old
    duplicate `getSplits` was removed;
  * `manifestEntry` and `recordEntry` in `Core.kt` are shared by `download` and `downloadToFile`;
  * `ConfigSplitIndexTest.kt` (JUnit 4, `testImplementation("junit:junit:4.13.2")`) covers the
    rules; docs state the rules accurately ("a part that the rules do not identify stays
    empty") and list the glob limit.
* Re-check: unit tests 9/9 passed; build 453 succeeded; the emulator run on build 453 showed the
  non-data files without a tag, the same `test.csv` download result and manifest text, wikipedia
  tags and dolma `not reported` (details in section 6 and `docs/TESTING.md`). The design gap
  (large Kotlin files) is only partly addressed.

## 2026-12-25 — v1.10.0: the app calls the parallel Rust file encoder

### 1. What problem or opportunity was identified

* The v1.9.0 priorities list left open (item 4): "call the parallel tokenizer from the UI". The
  Rust library and JNI have had `nativeEncodeFile` since v1.1.0 (`docs/FEATURES.md` marked it
  Partial), but no screen called it: "Tokenize raw file…" and the Automatic prototype ran the
  single-thread Kotlin loop (`Tokenizer.tokenizeStream`).
* A parallel encoder is only useful if its output is the stream the engine already expects. The
  Kotlin encoder writes `<bos>`, an `<eos>` after every 512 text tokens, `<|code|>` / `<|/code|>`
  for code-domain files and a final `<eos>`; the engine derives ACL scope and boundary hints from
  those `<eos>` markers. The old native encoder wrote plain text ids only (host CLI format), so
  calling it as-is would have changed training streams.

### 2. What was investigated

* `tokenizer/src/lib.rs` `encode_file_streaming`: reads 1 MiB pieces, cuts at whitespace, encodes
  pieces on `threads.clamp(1, 8)` scoped threads, writes ids only, renames `output.tmp`. The JNI
  wrapper took `(input, output, vocab, threads, cpus)` and returned `{ok, bytesRead, tokens, ms,
  vocabHash}` with a no-op progress closure.
* `Core.kt` `Tokenizer.encodeTo` (Kotlin): 256 KiB reads, pending buffer cut at whitespace,
  `emitIds` inserts id 2 after each 512 emitted ids; `special()` writes `<bos>` / `<|code|>` /
  `<|/code|>` / `<eos>` without counting them in the token total.
* Pretokenization in the Rust `Vocab::encode` splits runs of spaces/tabs/CR, runs of letters,
  runs of digits and single other bytes, and BPE merges only inside a pretoken, so cutting the
  file at whitespace (before or after the whitespace run) does not change the token ids.
* `ScreensA.kt` `TrainingScreen.tokenizeRaw`: internal raw files (app external files `raw/` and
  imported text) and SAF raw files; output is a SAF document when a storage folder is set,
  otherwise an internal `.tokens` file. `Auto.kt` `tokenize` has the same two target branches;
  an internal `Src.file` is always an internal raw file.
* `ScreensA.kt` `refreshTokens` kept the previous spinner selection by name, so after a
  tokenization the new stream was listed but not selected.
* Toolchain: Rust 1.100.1 with `x86_64-linux-android` and `aarch64-linux-android` targets, NDK
  28.2 clang wrappers (`*-linux-android29-clang.cmd`) as Cargo linkers; `llvm-strip` and
  `llvm-nm` in the NDK toolchain.

### 3. What changes were implemented

* `tokenizer/src/lib.rs`:
  * Added `StreamFormat { markers, code_domain, eos_every }` and `encode_file_streaming_fmt`.
    With `markers` it writes id 1, then id 7 if `code_domain`, text ids with id 2 inserted after
    every `eos_every` text tokens, id 8 if `code_domain`, id 2 at the end. `written` and the
    progress callback count text ids only. On error the `.tmp` file is removed. `encode_file_streaming`
    is now a wrapper with `markers=false, code_domain=false, eos_every=0` (host CLI unchanged).
  * JNI `nativeEncodeFile(input, output, vocab, threads, cpus, codeDomain, eosEvery, progress)`
    uses the formatted encoder and calls `progress.onProgress(read, written)` with `call_method`
    on the calling thread after each batch (an error clears the pending exception); the JSON
    adds `threads`, `markers`, `eosEvery`. No progress callback is invoked from the scoped
    worker threads.
  * Host tests `stream_tests`: `formatted_stream_matches_kotlin_layout` trains a 420-token
    vocabulary on a ~220 KB sample, then encodes a > 9 MiB input (nine 1 MiB pieces) with
    `code_domain` false/true and 1/2/4 threads, so multi-piece cuts, the parallel batches of 2 and
    4 pieces, the `<eos>` carry across pieces, output order and per-piece progress reports are
    compared byte-for-byte with the reference Kotlin layout (and the plain CLI output with ids
    only); `failed_encode_removes_stale_tmp` checks that a failed encode removes a stale `.tmp`.
* `Native.kt`: `interface EncodeProgress { fun onProgress(read: Long, written: Long) }` and the new
  `nativeEncodeFile` signature.
* `Core.kt`: `Tokenizer.encodeFileParallel(ctx, input, outFile, codeDomain, onProgress)` — checks
  the vocabulary file, threads = `min(4, availableProcessors)`, calls the JNI method, removes the
  `.tmp` file on failure, returns `{ok, bytes, tokens, ms, threads, file}`.
* `ScreensA.kt`: `tokenizeRaw` internal-output branch: internal `srcFile` → `encodeFileParallel`
  (code domain flag, progress updates `stateText`), SAF `srcDoc` → `tokenizeStream` as before;
  the completion block adds ` · parallel, N threads, X ms` to the toast and to a persistent
  `tokenizeNote` on the "State:" line while the engine is idle, and calls
  `refreshTokens(outName)` so the new stream is selected. `refreshTokens(prefer: String? = null)`
  now prefers that name.
* `Auto.kt`: `tokenize` internal-target branch uses `encodeFileParallel` when `src.file != null`
  (progress text `... (parallel)`), else the Kotlin stream (SAF raw input).
* Native libraries: rebuilt `libima_tokenizer.so` for `x86_64-linux-android` and
  `aarch64-linux-android`, stripped with `llvm-strip --strip-unneeded`, copied to
  `app/src/main/jniLibs/`.
* `app/build.gradle.kts`: versionName 1.10.0, versionCode 18.

### 4. Files and components affected

* `tokenizer/src/lib.rs` (new formatted encoder, JNI signature, host tests).
* `app/src/main/jniLibs/x86_64/libima_tokenizer.so` (605,584 bytes) and
  `app/src/main/jniLibs/arm64-v8a/libima_tokenizer.so` (548,896 bytes; final, after the review
  pass). `libima_engine.so`
  unchanged.
* `app/src/main/java/com/iqmax/ima/Native.kt`, `Core.kt`, `ScreensA.kt` (`TrainingScreen`),
  `Auto.kt` (`AutoPrototype.tokenize`).
* `app/build.gradle.kts`; docs README, CHANGELOG, DEVELOPMENT_LOG, ARCHITECTURE, FEATURES,
  PROJECT_STATUS, TESTING; `dist/IMA-Trainer-1.10.0.apk`.

### 5. Why the chosen implementation was appropriate

* The format logic lives in one Rust function used by both the JNI method and the host tests, so
  the layout can be checked byte-for-byte against a reference of the Kotlin encoder without a
  phone. Keeping the old `encode_file_streaming` output for the CLI avoids changing host tooling.
* The progress callback runs on the calling Java thread between batches, so no JNIEnv is shared
  across Rust threads and the Kotlin callback can post to the UI thread safely.
* The parallel path is limited to internal files because the native encoder reads and writes
  filesystem paths; SAF documents need the Kotlin streaming path. Existing streams, vocabulary
  and checkpoint formats do not change.

### 6. What tests or checks were performed

* Host (build 43 tree): `cd tokenizer && cargo test --release` → 2 passed, 0 failed (1.28 s).
  Host (build 44 tree, after the review pass): 2 passed, 0 failed (19.81 s); the layout test now
  encodes a > 9 MiB input (nine 1 MiB pieces) with 1, 2 and 4 threads and both code-domain
  values and checks at least 9 strictly increasing per-piece progress calls ending at the full
  totals.
* Android library builds: build 43 tree x86_64 22.46 s, aarch64 22.93 s; build 44 tree x86_64
  21.76 s, aarch64 21.65 s; final stripped sizes 605,584 (x86_64) / 548,896 (arm64-v8a) bytes;
  `llvm-nm -D` shows 11 `Java_com_iqmax_ima_TokNative_*` exports including `nativeEncodeFile`.
* Release build 43 (first verified build): `gradle --no-daemon assembleRelease` → BUILD
  SUCCESSFUL in 4m 7s; APK 11,676,964 bytes, SHA-256
  `c0754503c19fb76f9edf863174a37201594f3e1356e41b571cbbe81fb019e5d1`; `aapt2 dump badging`:
  versionCode 18, versionName 1.10.0, native-code `arm64-v8a` + `x86_64`, tokenizer library sizes
  548,720 / 606,008; `apksigner verify --print-certs`: certificate SHA-256 `ee3194a2…`.
* Release build 44 (final APK after the review pass): BUILD SUCCESSFUL in 3m 19s; APK
  11,677,064 bytes, SHA-256
  `4cc133883640f6223ede5b6e9296ee4a981cb7bbc3b5bc734b7f4f3d22c3aa9c`; versionCode 18,
  versionName 1.10.0, native-code `arm64-v8a` + `x86_64`, tokenizer library sizes 548,896 /
  605,584; same certificate `ee3194a2…`.
* Emulator API 37 x86_64, build 43 installed over the v1.9.0 data (checkpoint
  `PROTO_1225_034336`, vocabulary 11,262 tokens, hash `69afe6f2…`, raw `input.txt` 1,115,394
  bytes, no microSD folder): Training → "Tokenize raw file…" → `[internal] input.txt (1.1 MB)`
  created `input.txt_83218.tokens (1.8 MB · ~480812 tokens)`; a second run created
  `input.txt_80669.tokens (1.8 MB · ~480812 tokens)` and selected it in the picker. The Run
  control line showed `State: idle · tokenized 479873 tokens · parallel, 4 threads, 1443 ms`.
  479,873 text tokens + 937 `<eos>` boundaries (one per 512 text tokens) + `<bos>` + final
  `<eos>` = 480,812 ids = 1,923,248 bytes; the single-thread Kotlin stream from the same raw
  file and vocabulary recorded earlier (`auto_1224_195847.tokens`, 480,812 tokens in
  `docs/TESTING.md`) held the same 480,812 ids.
* Build 43 training on the new stream (4 chunks × 16 tokens, default settings): `State: running`
  → `State: done` in 43.7 s wall time with UI dumps; checkpoint `RUN_1225_091941 · VALID LAYOUT`
  64.1 MB (`tokens: 64 · steps: 64 · last NLL: 13.8365 · flips: 7049516 · vocab lock: 69afe…`),
  engine session `64 steps / 64 tokens`; the test checkpoint was deleted afterwards (only
  `PROTO_1225_034336` left).
* Emulator build 44 (final APK) installed over the build 43 data:
  * `big_shakespeare.txt` (3,346,182 bytes = 3 × `input.txt`) was written into
    `raw/Trelis_tiny-shakespeare/` with `adb shell "cat > …"` (`adb push` reported success on
    this emulator image but the file did not appear in `ls`; a shell `echo`/`cat` write did).
    Picking `[internal] big_shakespeare.txt (3.2 MB)`: token picker selected `[internal]
    big_shakespeare.txt_35035.tokens (5.5 MB · ~1442432 tokens)`; Run control `State: idle ·
    tokenized 1439619 tokens · parallel, 4 threads, 3344 ms`. 1,439,619 = 3 × 479,873 text
    tokens; + 2,811 `<eos>` + `<bos>` + final `<eos>` = 1,442,432 ids = 5,769,728 bytes. This run
    used the multi-piece path (four 1 MiB pieces).
  * Picking `[internal] input.txt (1.1 MB)` next: Run control `State: idle · tokenized 479873
    tokens · parallel, 4 threads, 1311 ms`; token picker selected `[internal]
    input.txt_82186.tokens (1.8 MB · ~480812 tokens)`.
  * Training on the selected new stream (4 chunks × 16 tokens): checkpoint `RUN_1225_094709 ·
    VALID LAYOUT` 64.1 MB (`tokens: 64 · steps: 64 · last NLL: 13.8365 · cycles(last): 4 · flips:
    7049516 / vocab lock: 69afe6f26e40759a…`). The test checkpoint was deleted; only
    `PROTO_1225_034336` remains. Cleanup: `big_shakespeare.txt` removed from `raw/`; a stale
    `ima_ckpt_proto_1225_034336.zip` entry in the emulated internal `Download` folder removed;
    night mode `no`, `font_scale` 1.0, `always_finish_activities` 0.
* No `FATAL EXCEPTION` from `com.iqmax.ima` in logcat; the `FATAL EXCEPTION: main` lines in
  logcat are system processes from the 07:19 reboot and the `uiautomator dump` command at
  08:57:35 (UiAutomation already registered during an `events` capture).

### 7. Results

* The parallel stream has the same id count and size as the old single-thread stream (480,812
  ids, 1,923,248 bytes for 1.1 MB; 1,442,432 ids for the 3 × input.txt file) and the engine
  trains on it (64 steps, valid checkpoint with the current vocabulary lock). The emulator
  measured 1,311 ms for 1.1 MB and 3,344 ms for 3.2 MB (four pieces) with 4 threads on build 44
  (build 43: 1,443 ms for 1.1 MB); no single-thread time was measured on the same build, so no
  speedup figure is claimed.

### 8. What remains unresolved

* SAF (microSD) raw inputs and microSD token outputs still use the single-thread Kotlin encoder.
* Tokenization has no cancel button; progress arrives once per encoded 1 MiB piece (after each
  batch of up to the thread count).
* Not exercised on the emulator: the Automatic prototype's parallel branch (it reuses an existing
  token stream; a fresh state with no `.tokens` file is needed), a code-domain raw file (the host
  layout test covers the code markers), and a physical phone (arm64 library not run).
* Dataset manifest config/split recording (priority 4 remainder) is still open.

### 9. Review pass on build 43 (before the release)

* The audit of the build 43 tree found: progress was reported once per batch (up to `threads`
  pieces), not per 1 MiB piece, while the docs said "about 1 MiB"; the host layout test used a
  252 KB sample, so it never reached the parallel branch or the piece-boundary `<eos>` carry,
  while the docs said it tested 1/2/4 threads; the failure test failed before `.tmp` existed;
  one citation of a test token stream (480,812 ids) was not recorded, so it was removed; the website
  Tokenization bullet and three small mono label sizes needed a fix; the Automatic prototype's
  unexercised parallel branch was missing from the CHANGELOG limits.
* Fixes in build 44: `encode_file_streaming_fmt` calls `progress` once per encoded piece (after
  each batch of up to `threads` pieces); the layout test encodes > 9 MiB and asserts at least 9
  strictly increasing progress calls ending at the full totals plus byte equality with the
  reference for 1, 2 and 4 threads and both code-domain values; `failed_encode_removes_stale_tmp`
  checks `.tmp` cleanup; the `.tmp` cleanup in `encodeFileParallel` is one local function;
  comments on both encoders state that they must change together; the docs describe per-piece
  progress and the multi-piece test, cite only the recorded `auto_1224_195847.tokens`, and list
  the Auto branch as not exercised; the website feature bullet and `.tag`, `.payload-scale`,
  `.spec-table th` sizes were updated (0.72rem).
* Verified on build 44: host tests (2 passed, 19.81 s), both library builds, release build,
  emulator tokenization of the 1.1 MB and 3.2 MB raw files with the expected token and marker
  counts, training on the new stream to a valid 64-step checkpoint, cleanup.
* Left open: SAF tokenization, the Automatic prototype's parallel branch (fresh state), a
  code-domain file on the emulator, cancel, physical phone, dataset manifest config/split.
* Release record: GitHub release `v1.10.0` (id 497578043, tag and `main` at `f336aa5`), asset
  `IMA-Trainer-1.10.0.apk` 11,677,064 bytes, digest `sha256:4cc13388…`, state `uploaded`; the
  README on `main` holds the same size and hash. Settings → Check now after publication:
  `Up to date: v1.10.0 (latest release: v1.10.0).`, `Last check: 2026-12-25 09:54:57`.

## 2026-12-25 — v1.9.0: checkpoint job state survives activity recreation

### 1. What problem or opportunity was identified

* The v1.8.0 review left open: "an activity recreated while an import/export worker is running
  keeps the job on the old screen". In v1.8.0 `importing` / `exporting`, progress and result were
  fields of the `CheckpointsScreen` instance. A configuration-change relaunch (or a tab switch)
  builds a new screen instance, so a recreated screen started idle: it showed no progress or
  result for the running job and let the user start a second import or export while the first
  worker thread was still writing.
* The worker runs in a thread of the app process, so its state is process-wide. Moving it into
  a small process-wide object fixes the gap without touching the native code or file formats.

### 2. What was investigated

* `ScreensB.kt` `CheckpointsScreen`: `@Volatile` fields `importing`, `importProgress`,
  `importResult`, `exporting`, `exportProgress`, `exportResult`; `updateStatus()` built the
  `import:` / `export:` lines from them; the workers posted `updateStatus(false)` through the
  screen's `Handler` and called `refresh()` / `act.toast(...)` directly.
* `MainActivity.kt`: `selectTab(i)` calls `content.removeAllViews()`, `screens[i].build()` and
  `refresh()`; the screen objects live in the `screens` list of the activity. A configuration
  change (font scale, dark mode) relaunches the activity (logcat `WindowManager: finishDrawing
  of relaunch: Window{… com.iqmax.ima/com.iqmax.ima.MainActivity}`); a tab switch only rebuilds
  the view of the same screen object.
* The workers hold `act` in a lambda; after a recreation the old `act` is destroyed but
  `act.applicationContext.contentResolver` stays valid, so the worker I/O is independent of
  the screen instance.

### 3. What changes were implemented

* `ScreensB.kt`: new `object CheckpointJobs` (above `CheckpointsScreen`):
  * `@Volatile` fields `importing`, `importProgress`, `importResult`, `exporting`,
    `exportProgress`, `exportResult` (initial values empty / false).
  * `interface Ui { fun jobStatus(reload: Boolean); fun jobToast(msg: String) }` and
    `@Volatile var ui: Ui?` — the Checkpoints screen that currently shows the job state.
  * `postStatus()` posts `ui?.jobStatus(false)` on the main thread (live progress);
    `postDone(msg)` posts `ui.jobStatus(true); ui.jobToast(msg)` (finished job: status, card
    list, toast).
* `CheckpointsScreen`:
  * the six job fields are removed; `jobsUi` implements `CheckpointJobs.Ui`: `jobStatus` calls
    `updateStatus(false)` and, when `reload` is true, `refresh()`; `jobToast` calls
    `act.toast(msg)`.
  * `build()` sets `CheckpointJobs.ui = jobsUi`; `onDestroy()` clears it when it still points at
    this screen.
  * `updateStatus()` reads the `CheckpointJobs` fields.
  * `importCheckpoint()` / `exportCheckpoint()` check and set `CheckpointJobs.importing` /
    `CheckpointJobs.exporting` (so a recreated screen refuses a second job with the existing
    toasts); `onPick` clears the flag on cancel (`uri == null`) and otherwise calls
    `runImport(uri)` / `runExport(uri, arg)`.
  * `runImport`, `runExport`, `failExport` write the fields through `CheckpointJobs`, call
    `postStatus()` for progress and `postDone(msg)` for the final state (flag cleared first),
    and use `act.applicationContext.contentResolver` for the stream / delete calls. Each worker
    builds one toast message, clears its flag in a single `finally` block and then posts
    `postDone` once (`failExport` clears the export flag itself for the vanished-checkpoint
    path and posts its own failure). `pickOpenFile` / `pickTree` / `createDoc` return `Boolean`
    and reset the pending request when no picker activity can start; `importCheckpoint` /
    `exportCheckpoint` reset their flag then (build 42, section 9). The import and export
    workers and the export result text are unchanged.
* `MainActivity.kt`: `Screen` gains `open fun onDestroy() {}`; `MainActivity.onDestroy()`
  removes the ticker and calls `onDestroy()` on every screen when `screens` is initialized.
* `app/build.gradle.kts`: version 1.9.0, versionCode 17.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/ScreensB.kt` (`CheckpointJobs`, `CheckpointsScreen`).
* `app/src/main/java/com/iqmax/ima/MainActivity.kt` (`Screen.onDestroy`, activity `onDestroy`).
* `app/build.gradle.kts` (version 1.9.0, versionCode 17), `dist/IMA-Trainer-1.9.0.apk`,
  documentation.

### 5. Why the chosen implementation was appropriate

* The job state belongs to the process, not to a screen: the worker thread, the document URI
  and the progress counts outlive any screen instance. One small object with volatile fields
  keeps the existing threading and worker bodies, and gives every new `CheckpointsScreen` the
  same view of the job.
* The screen registers itself as the `Ui` callback in `build()`. A recreated activity builds the
  Checkpoints tab (restored tab) and immediately shows the running job; a destroyed screen clears
  the callback, so stale views are not touched from a background thread. All UI calls happen on
  the main thread through `CheckpointJobs.postStatus()` / `postDone()`.
* No new dependencies, no persistent state, no change to the zip format or to the engine.

### 6. What tests or checks were performed

* Build 40: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 18s; APK 11,631,060
  bytes, SHA-256 `7eec732eafaf181225308d46fd5ed6bb23fef3b3ec4b5bc231d4dfdcac9f7c93`, versionCode
  17, versionName 1.9.0, native-code `arm64-v8a` + `x86_64`, same certificate (`ee3194a2…`).
  A second incremental build (after the `::screens.isInitialized` guard edit) reported
  `compileReleaseKotlin UP-TO-DATE` (44 s), so build 40 includes all source edits.
* Build 42 (review-pass fixes, section 9): BUILD SUCCESSFUL in 4m 55s; APK 11,631,296 bytes,
  SHA-256 `ad46f43ad1d595abd85f29b752576de8d201f2400ebee1e7a349580158684caf`, versionCode 17,
  versionName 1.9.0, native-code `arm64-v8a` + `x86_64`, same certificate.
* Installed on the emulator (API 37, x86_64) over the v1.8.0 state (checkpoint
  `PROTO_1225_034336`). Test file on the SD card: `import_new.zip` (32.3 MB deflated archive,
  top folder `imp_test_1225`).
* Emulator environment: the virtual SD card is mounted with `dirsync`. After two large
  `adb push` operations and the export writes, `android.process.media` (DownloadStorageProvider)
  was killed by ActivityManager for a background ANR and the app process, which depended on
  that provider, was killed with it (no app crash; logcat has no `FATAL EXCEPTION` from
  `com.iqmax.ima`). The emulator was rebooted; after the reboot a `system_server` fatal
  exception and several SystemUI / launcher ANR dialogs appeared (system processes only), and
  DocumentsUI's "Downloads" root kept a stale 0-byte entry of the interrupted export and did
  not list the newly pushed file. Navigating Show roots → SDCARD → Download showed the real
  file; the tests used that path. None of this was caused by the app.
* Activity recreation during an export (font-scale change, `settings put system font_scale 1.2`):
  `Export .zip…` on `proto_1225_034336` → save picker → SAVE → 1.2 s later the font change;
  logcat relaunch `WindowManager: finishDrawing of relaunch: Window{11e641d … MainActivity}
  1626ms`; the recreated Checkpoints tab showed `export: writing ima_ckpt_proto_1225_034336.zip:
  54.8 MB / 64.1 MB`; a tap on `Export .zip…` during the write opened no picker (top stayed
  MainActivity); final `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 16831 ms`;
  the pulled archive (67,224,461 bytes) passed `unzip -t` (`No errors detected`).
* Activity recreation during an import (font-scale change): relaunch logged at 07:43:12.288
  during the import; the recreated Checkpoints tab showed `import: imp_test_1225 · 64.1 MB · 8
  files · 13300 ms` and the `IMP_TEST_1225 · VALID LAYOUT` card.
* Activity recreation by a night-mode change (`adb shell cmd uimode night yes`, which relaunches
  the activity in-process without changing layout sizes) while an import ran: relaunch logged at
  07:47:43.401 (`Window{bbc7f22 … MainActivity}`), pid unchanged (in-process recreation, top
  MainActivity at t=4.4 s); a tap on `Import .zip…` at (847, 1017) at t=6.1 s (the import ended at
  10.5 s) opened no picker (top stayed MainActivity); the first UI dump after the job showed
  `import: imp_test_1225 · 64.1 MB · 8 files · 10502 ms` on the Checkpoints tab with cards
  `IMP_TEST_1225` and `PROTO_1225_034336`; the same tap after the job opened the picker (the
  coordinate hits the button and the block is lifted after the job). The night-mode reset (`cmd
  uimode night no`) was issued while the DocumentsUI picker was still on top, so logcat showed
  no second iqmax relaunch for that run; the status text still held the import result in the
  dump taken after Back.
* Night-mode recreation during an export: relaunch logged at 07:48:52.776; a tap on
  `Export .zip…` at (294, 1868) during the 9.2 s job opened no picker; final `export:
  ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files · 9242 ms`; after the second relaunch (07:49:06)
  the export result stayed; the pulled archive (67,224,389 bytes) passed `unzip -t`.
* In-process duplicate import: `Import .zip…` → `import_new.zip` → `import: failed — a
  checkpoint named imp_test_1225 already exists — delete it first` at t=4.7 s; cards unchanged.
* `Verify` on `IMP_TEST_1225`: `verify: imp_test_1225: manifest + blobs verified, loaded`, and
  the status line showed 512 steps / 512 tokens for the engine session.
* Cleanup: `IMP_TEST_1225` deleted (only `PROTO_1225_034336 · VALID LAYOUT` left); SD test files
  removed (Download empty, 504 MB free); night mode `no`, `font_scale` 1.0,
  `always_finish_activities` 0; no `FATAL EXCEPTION` from `com.iqmax.ima` in logcat.
* Build 42 checks (final APK, installed over the build 40 state with `PROTO_1225_034336`):
  * Export with a night-mode relaunch: start pid 9432, card PROTO; `Export .zip…` at
    (294, 1748) → SAVE → night yes 0.8 s later; relaunch logged at 08:10:19.203
    (`Window{3ebe9e9 …}`); after the relaunch pid 9432 and top MainActivity; a tap on
    `Export .zip…` at (294, 1748) during the 12,979 ms job opened no picker (top stayed
    MainActivity); status `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 12979
    ms`; after night no (relaunch 08:10:34.409, `Window{56d8c5a}`) the result stayed in the
    status line; the archive pulled 67,224,461 bytes and passed `unzip -t`.
  * Import with a night-mode relaunch: start pid 9432, card PROTO; `Import .zip…` at
    (847, 1017) → `import_new.zip` → night yes; relaunch logged at 08:11:14.858
    (`Window{17718ea …}`); after the relaunch top MainActivity; a tap on `Import .zip…` at
    (847, 1017) during the 7,555 ms job opened no picker; status `import: imp_test_1225 ·
    64.1 MB · 8 files · 7555 ms`, cards `IMP_TEST_1225` and `PROTO_1225_034336`; the same tap
    after the job opened DocumentsUI (picker).
  * Tab switch Checkpoints → Dashboard → Checkpoints: the `verify:` line, the export and import
    lines and the cards were all still shown.
  * `Verify` on `IMP_TEST_1225`: `verify: imp_test_1225: manifest + blobs verified, loaded`,
    engine 512 steps / 512 tokens; the tab switch kept the `verify:` line; an activity relaunch
    (night yes 08:12:56.618, night no 08:13:03.254) cleared the `verify:` line while the export
    and import results and the cards stayed.
  * `Export .zip…` on `IMP_TEST_1225` after the job (button at (66, 1896, 523, 2001)) opened
    DocumentsUI; Back returned to MainActivity with the status unchanged.
  * Duplicate import in-process: `Import .zip…` opened DocumentsUI (Downloads root listed
    `import_new.zip`), picking it returned `import: failed — a checkpoint named imp_test_1225
    already exists — delete it first`; cards unchanged.
  * Cleanup: `IMP_TEST_1225` deleted (only `PROTO_1225_034336 · VALID LAYOUT` left); SD test
    files removed (Download empty, 504 MB free); night mode `no`, `font_scale` 1.0,
    `always_finish_activities` 0; no `FATAL EXCEPTION` from `com.iqmax.ima` (only the system
    processes from the 07:19 reboot incident in logcat).
* Final APK (build 42): 11,631,296 bytes, SHA-256
  `ad46f43ad1d595abd85f29b752576de8d201f2400ebee1e7a349580158684caf` (build 40, first verified
  build: 11,631,060 bytes, `7eec732eafaf181225308d46fd5ed6bb23fef3b3ec4b5bc231d4dfdcac9f7c93`).
* In-app updater after the v1.9.0 release was published: Settings → Check now reported
  `Installed: v1.9.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.9.0
  (latest release: v1.9.0).`, `Last check: 2026-12-25 08:18:29`. GitHub API `/releases/latest`:
  tag `v1.9.0`, release id 497496353, target `main` (commit `a006b61`, rebased on the user's
  commits `ef87f49` LICENSE and `76cb894` README heading), asset `IMA-Trainer-1.9.0.apk`
  11,631,296 bytes, digest `sha256:ad46f43a…`, state `uploaded`; the README on main holds the
  same size and hash.

### 7. What results were observed

* After an in-process recreation during an export or import, the recreated Checkpoints tab
  showed the job's live progress or final result from `CheckpointJobs`, and the card list
  updated when the job finished. The result stayed across a second relaunch.
* A second import or export started during a running job was refused: the tap opened no picker
  and the top activity stayed MainActivity. After the import job the same Import tap opened the
  picker again; the Export tap after a job, the tab-switch case and the `verify:`-line behavior
  were checked in the review pass (section 9).
* The export archives were complete (`unzip -t`), the imported checkpoint passed the engine's
  Verify and loaded (512 steps / 512 tokens), and the in-process duplicate import was refused.
* No app failure appeared in logcat.

### 8. What remains unresolved

* The job state is process memory only: if Android kills the app process while a worker runs,
  the worker dies with it, and the unfinished export document is not deleted (the app has no
  cleanup for it on the next start).
* The `verify:` line stays in the screen instance (`verifyResult`), so it survives tab switches
  (same screen object) but is cleared by an activity recreation, while import/export results
  survive both.
* Not exercised on the emulator: recreation during the export-failure path (partial file
  deletion and its text), a tab switch away from and back to Checkpoints during a running job
  (same mechanism: the rebuilt screen registers the callback and reads `CheckpointJobs`), a job
  running while a tab other than Checkpoints is restored, process death during a worker, the
  Datasets download-dialog folder picker and its download continuation after a recreation (from
  v1.8.0), export when the checkpoint vanished while the picker was open (from v1.8.0), and
  `always_finish_activities` (did not trigger recreation on this emulator image).

### 9. Review pass on build 40 (before the release)

* Findings from the audit and fixes in build 42 (the final APK):
  1. Two doc claims were ahead of the evidence: the import night-mode run had its reset (`cmd
     uimode night no`) issued while the DocumentsUI picker was on top, so logcat showed no
     second iqmax relaunch for that run; and "the picker opened again after the job" was checked
     for Import only. Corrected in CHANGELOG, DEVELOPMENT_LOG, TESTING, README, PROJECT_STATUS
     and FEATURES; the Export tap after a job, the tab-switch case and the recreation effect on
     the `verify:` line were then checked on build 42.
  2. Redundant flag resets and a double status update: each worker clears its flag in one
     `finally` block and posts the finished state once; `jobsUi.jobStatus(true)` calls `refresh()`
     only.
  3. A picker that could not start left the checkpoint flag set: `pickOpenFile`, `pickTree` and
     `createDoc` now return `false` and clear the pending request when the picker activity cannot
     start, and `importCheckpoint` / `exportCheckpoint` reset their flag then.
  4. The `verify:` line is kept in the screen instance: it survives tab switches (same screen
     object) but is cleared by an activity recreation, while import/export results survive both.
     Recorded as a limit (the audit's tab-switch reproduction did not repeat on build 42).
* Verified on build 42: export and import with a night-mode relaunch (blocked second job, result
  on the restored screen, archive passed `unzip -t`), tab switch keeps the `verify:` line and the
  job results, an activity relaunch clears the `verify:` line only, Export tap after a job opens
  the picker, cancel returns with the status unchanged, duplicate import refused; no app `FATAL
  EXCEPTION`.
* Left open: the job state is process memory only (a process kill ends the worker and leaves an
  unfinished export document); recreation during the export-failure path, a tab switch with a
  job running, a job running while another tab is restored, and process death during a worker
  were not exercised.

## 2026-12-25 — v1.8.0: picker results and the current tab survive activity recreation

### 1. What problem or opportunity was identified

* The v1.7.0 review pass left open: "`pendingOpen`/`pendingCreate` stay Activity fields, so an
  activity recreated while a picker is open loses the callback". Every document-picker flow
  (checkpoint import and export, vocabulary text import and export, token import, SAF folder
  choice, microSD folder choice before a dataset download) kept its callback lambda in a
  `MainActivity` field. If Android destroyed and recreated the activity while the system picker
  was on top (low memory, a configuration change), the result arrived at a new activity whose
  fields were null and was silently dropped; the recreated activity also always reopened on the
  Dashboard tab because `onCreate` read only the notification `open_tab` intent extra.
* This is a bounded fix with no native code: the pending request and the current tab can be saved
  in the activity instance state and dispatched to a method on the target screen.

### 2. What was investigated

* `MainActivity.kt`: `pendingOpen`, `pendingTree`, `pendingCreate` lambda fields; `pickOpenFile`,
  `pickTree`, `createDoc`; `onActivityResult` invoked the matching lambda and cleared the field;
  `onCreate` chose the tab only from `intent.getIntExtra(EXTRA_OPEN_TAB, 0)`.
* Call sites (8 in 5 screens): Datasets (`Storage folder (SAF)`, `Choose microSD folder` in the
  download dialog), Vocabulary (`Import text via SAF`, `Export…`), Training (`Import .tokens via
  SAF`), Checkpoints (`Import .zip…`, `Export .zip…`), Settings (`Choose storage folder`).
* Emulator behavior (API 37, x86_64): `settings put global always_finish_activities 1` (the
  "Don't keep activities" option) did not destroy the activity on this image — after returning
  from a picker the same activity record (`ActivityRecord{2002428 …}`) and the same screen
  instance (previous import/verify lines still in the status text) were still there — and plain
  `am kill` did not kill the process while the picker was on top. `am kill-all` with DocumentsUI
  on top did kill the process (pid gone) and the system recreated the activity with its saved
  instance state before delivering the picker result; `settings put system font_scale 1.2`
  relaunched the activity in-process (logcat `WindowManager: finishDrawing of relaunch: Window{…
  com.iqmax.ima/com.iqmax.ima.MainActivity} 1411ms`).

### 3. What changes were implemented

* `MainActivity.kt`:
  * `Screen` base class: new `open fun onPick(action: String, uri: Uri?, arg: String) {}` (`uri` is
    null when the user cancels).
  * `private data class PickRequest(val code: Int, val tab: Int, val action: String, val arg:
    String)` and `private var pendingPick: PickRequest?`; the three lambda fields are removed.
  * `onSaveInstanceState` stores the current tab under `ima_tab` and, when a picker is open,
    `ima_pick` = `[code, tab, action, arg]` as a string array.
  * `onCreate` restores `pendingPick` from `ima_pick` (when the code and tab parse and the tab is
    in range) and selects the tab: saved tab first, then the `open_tab` extra, else 0; then
    `Updates.autoStart`.
  * `pickOpenFile(screen, action, mime = "*/*", arg = "")`, `pickTree(screen, action, arg = "")`,
    `createDoc(name, screen, action, arg = "", mime = "application/octet-stream")` record
    `PickRequest(code, screenTab, action, arg)` (the screen index is computed once) and start the
    picker; a screen that is not in `screens` records nothing and starts nothing.
  * `object PickAction` holds the action names (`STORAGE_FOLDER`, `DOWNLOAD_FOLDER`,
    `IMPORT_TEXT`, `EXPORT_VOCAB`, `IMPORT_TOKENS`, `IMPORT_CHECKPOINT`, `EXPORT_CHECKPOINT`) used
    by the call sites and the `when (action)` branches; an unknown action shows
    `Unknown picker action: <action>` instead of being ignored.
  * `onActivityResult` persists the URI permission as before; for the three picker request codes
    it takes `pendingPick`, clears it, checks the code and tab, selects the tab when needed and
    calls `screens[p.tab].onPick(p.action, uri, p.arg)`.
* `ScreensA.kt`:
  * `DatasetsScreen`: `Storage folder (SAF)` calls `act.pickTree(this, "storage_folder")`; the
    download dialog's `Choose microSD folder` calls `act.pickTree(this, "download_folder")`.
    `onPick` sets the SAF tree, toasts and updates the manifest text for both; `download_folder`
    continues `startDownload()` only when the dataset is still inspected and files are selected
    (after a recreation the screen is fresh, so the folder is saved and the user picks the files
    again).
  * `VocabularyScreen`: `importText()` / `exportVocab()` validate and call `pickOpenFile` /
    `createDoc` with actions `import_text` / `export_vocab`. `onPick` runs the previous worker
    bodies: `import_text` copies the picked document to `filesDir/imported/imported_<millis>.txt`,
    then refreshes sources and selects the new source (guarded by `::sourceSpinner.isInitialized`);
    `export_vocab` re-checks the vocabulary file and copies it to the document.
  * `TrainingScreen`: `importTokens()` calls `act.pickOpenFile(this, "import_tokens")`; `onPick`
    runs the previous worker (copies to `tokenized/imported_<millis>.tokens`, toasts and refreshes
    the token list; guarded by `::tokenSpinner.isInitialized`).
* `ScreensB.kt`:
  * `CheckpointsScreen`: `importCheckpoint()` / `exportCheckpoint(info)` validate and open the
    picker (`PickAction.IMPORT_CHECKPOINT` / `PickAction.EXPORT_CHECKPOINT`, arg = checkpoint
    name). `onPick` resets the busy flag on cancel or calls `runImport(uri)` /
    `runExport(uri, name)`; both runners set `importing` / `exporting` at the start (a recreated
    screen starts idle) and keep the previous worker body. `runExport` re-reads
    `CheckpointStore.list` after the picker and fails with `export: failed — checkpoint <name>
    is no longer complete` when the checkpoint is gone or incomplete. The export failure code is
    one helper `failExport(uri, msg)` (used by the worker error path and the vanished-checkpoint
    path): `deletePartialDocument(uri)` asks the provider to delete the empty or partial
    document and the status appends `(partial file removed)` or `(partial file could not be
    removed)`.
  * `SettingsScreen`: `Choose storage folder` calls `act.pickTree(this, "storage_folder")`;
    `onPick` saves the tree, toasts and calls `show()`.
* `app/build.gradle.kts`: version 1.8.0, versionCode 16.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/MainActivity.kt` (Screen base class, picker dispatch, saved
  instance state, tab restore).
* `app/src/main/java/com/iqmax/ima/ScreensA.kt` (DatasetsScreen, VocabularyScreen,
  TrainingScreen: picker call sites and `onPick` handlers).
* `app/src/main/java/com/iqmax/ima/ScreensB.kt` (CheckpointsScreen import/export split into
  picker + runner, `onPick`; SettingsScreen storage folder).
* `app/build.gradle.kts` (version 1.8.0, versionCode 16), `dist/IMA-Trainer-1.8.0.apk`,
  documentation.

### 5. Why the chosen implementation was appropriate

* The saved instance state is the only data Android guarantees to keep for an activity that is
  recreated while another activity (the picker) is in front, including after process death. It
  cannot hold lambdas, so the request is described by data (request code, tab index, action name,
  argument) and the screen reconstructs the behavior in `onPick`. No new dependencies, no
  persisted settings, and the data is dropped as soon as the result is delivered.
* Dispatching through the `Screen` base class keeps the existing ownership: each screen still
  handles its own picked URI, and a screen that is not the current tab is rebuilt with
  `selectTab` first, so `onPick` always runs against built views.
* The busy flags moved into the runners so they are set in the recreated screen as well (the old
  screen's flag died with the old instance).

### 6. What tests or checks were performed

* Build 38: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 22s; APK 11,629,152
  bytes, SHA-256 `2bc8b6653a24960616bc6743e575e1be62573f1767da3a606c79406a3f2c500f`, versionCode 16,
  versionName 1.8.0, native-code `arm64-v8a` + `x86_64`, same certificate (`ee3194a2…`).
* Installed on the emulator over the v1.7.0 state (checkpoint `proto_1225_034336`, 2-run history).
  Test files on the SD card: `import_new.zip` (valid deflated archive of `imp_test_1225`),
  `import_dup.zip` (top folder `proto_1225_034336`), `note.txt`.
* Process killed with `am kill-all` while DocumentsUI was on top (pid → none, picker still on
  top):
  * Import: `Import .zip…` → `import_new.zip` → new process 9056, activity recreated on the
    Checkpoints tab, `import: imp_test_1225 · 64.1 MB · 8 files · 14181 ms`; cards
    `IMP_TEST_1225 · VALID LAYOUT`, `PROTO_1225_034336 · VALID LAYOUT`.
  * Export: `Export .zip…` on `imp_test_1225` → SAVE → new process 9306, Checkpoints tab,
    `export: writing ima_ckpt_imp_test_1225.zip: 59.9 MB / 64.1 MB` → `export:
    ima_ckpt_imp_test_1225.zip · 64.1 MB · 8 files · 10203 ms`; the saved file (67,224,389 bytes)
    was pulled; `unzip -t` reported `No errors detected`; 9 entries (folder `imp_test_1225/` +
    8 files).
  * Cancel: Back in the import picker after a kill → new process 9506 recreated on Checkpoints
    with no `import:` line; a second `Import .zip…` opened the picker again.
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
* Cleanup: the imported card was deleted; test zips, `note.txt`, the exported zip and `ima180`
  were removed from the SD card (Download empty, 504 MB free); `always_finish_activities` set
  back to 0 and `font_scale` to 1.0. Logcat held one old `FATAL EXCEPTION` from 2026-12-24 21:38
  (the `uiautomator` dump tool, not the app); no new `FATAL EXCEPTION`.
* Review pass on build 38 (section 9): `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL
  in 4m 17s; build 39 APK 11,629,716 bytes, SHA-256
  `e32091f9b510d8bcb5221c69f28d2e70f31f5eb44ed041092bebb53d83ebf6af`, versionCode 16, versionName
  1.8.0, same certificate. Installed on the emulator; `am kill-all` sometimes left the process
  alive while the picker was open and `am kill com.iqmax.ima` then killed it (pid → none), so the
  tests checked the pid before continuing.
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
  * Not exercised on build 39: the vanished-checkpoint export branch, the `(partial file
    removed)` text, and an activity recreated while an import/export worker is running.
    Vocabulary text import and the Settings storage-folder picker were verified on build 38 and
    were not repeated after the action-constant change (the handlers did not change); the
    Datasets download-dialog folder picker and its continuation after a recreation remain
    untested.
  * Cleanup: imported card deleted (`PROTO_1225_034336 · VALID LAYOUT`), test files and
    `ima180b` removed (Download empty, 504 MB free); no new FATAL EXCEPTION.
* Final APK (build 39): 11,629,716 bytes, SHA-256
  `e32091f9b510d8bcb5221c69f28d2e70f31f5eb44ed041092bebb53d83ebf6af`.
* In-app updater after the v1.8.0 release was published: Settings → Check now reported
  `Installed: v1.8.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.8.0
  (latest release: v1.8.0).`, `Last check: 2026-12-25 06:50:22`. GitHub API `/releases/latest`: tag
  `v1.8.0`, release id 497420952, target `main` (commit `5a21dd3`), asset `IMA-Trainer-1.8.0.apk`
  11,629,716 bytes, digest `sha256:e32091f9…`, state `uploaded`; the README on main holds the same
  size and hash.

### 7. What results were observed

* With the process killed while the picker was open, every exercised result still arrived: the
  new process restored the tab the picker was opened from and ran the import, export, cancel,
  Vocabulary text import and SAF folder handler. The old code would have dropped these results
  because the lambda fields were null in the new activity.
* A 64.1 MB export started after a process death wrote a complete 67,224,389-byte archive that
  passed `unzip -t`.
* A font-scale relaunch (in-process recreation) kept the app on the Settings tab instead of
  resetting to Dashboard.
* Normal in-process picker behavior did not change: cancel returns to the screen with the busy
  flag cleared, a second tap opens the picker again, and a duplicate import fails as before.
* On build 39 the refactored handlers still work after a process death: the Training token
  import added `[internal] imported_1798209710703.tokens (128 B · ~32 tokens)` to the list on the
  restored Training tab, and the Datasets storage-folder picker saved `ima180b` on the restored
  Datasets tab (`SAF root: …%3Aima180b`, 1 verified manifest file). The in-process export and
  cancel/duplicate/Verify behavior was unchanged.

### 8. What remains unresolved

* Not exercised on the emulator: the Datasets download-dialog folder picker and its download
  continuation after a recreation, export when the checkpoint vanished while the picker was open
  (and the `(partial file removed)` text), an activity recreated while an import or export worker
  is running, and the `always_finish_activities` developer option (it did not trigger activity
  destruction on this emulator image; recreation was tested with process kill and a font-scale
  relaunch).
* After a recreation, in-memory screen choices are fresh (inspected dataset and selected files,
  chosen token stream/raw source, chosen Continue checkpoint), and the download-dialog folder
  picker saves the folder without resuming the download.
* If the activity is recreated while an import or export worker is running, the job stays on the
  old screen object: the new screen is idle, shows no status for the running job and lets the
  user start another import or export; the old worker still finishes its file.
* Export and import still share the same worker pattern without a common runner; the files
  above remain large (`ScreensA.kt`, `Core.kt`).

### 9. Review pass on build 38 (before the release)

* Findings from the review and fixes in build 39 (the final APK):
  1. `runExport` returned when the checkpoint was gone or incomplete after the picker, without
     deleting the empty document `ACTION_CREATE_DOCUMENT` had created and without the
     `(partial file removed)` / `(partial file could not be removed)` suffix. Fixed: one helper
     `failExport(uri, msg)` with `deletePartialDocument(uri)` is used by the worker error path
     and the vanished-checkpoint path.
  2. Picker action strings were duplicated between call sites and `onPick`. Fixed: `PickAction`
     constants and an `Unknown picker action: <action>` toast in each handler.
  3. The screen index was computed twice in each `pick*` helper. Fixed: computed once.
* Verified after the fixes on build 39: in-process import, export, cancel, duplicate refusal and
  Verify; process-death import (duplicate refusal), Training token import and Datasets storage
  folder (see `docs/TESTING.md`).
* Left open: an activity recreated while an import/export worker is running keeps the job on the
  old screen (the new screen starts idle; the worker finishes its file without a visible status);
  the vanished-checkpoint branch, the `(partial file removed)` text, the Datasets download
  continuation after a recreation and `always_finish_activities`-triggered destruction were not
  triggered on the emulator.

---

## 2026-12-25 — v1.7.0: checkpoint import from a zip archive (SAF)

### 1. What problem or opportunity was identified

* v1.6.0 added Checkpoints → `Export .zip…`, but there was no way back: a checkpoint archive
  could not be restored into the app, and a checkpoint could not be moved from one device to
  another (checkpoint files stay in app storage, and the app is not debuggable without root). The
  v1.6.0 entry in this log listed the missing import as an open point.
* The remaining priorities in `docs/PROJECT_STATUS.md` need physical hardware, native engine work
  or larger refactors; import is a bounded addition that completes the checkpoint workflow.

### 2. What was investigated

* `CheckpointStore` (Core.kt): `exportZip` writes a zip with a folder entry `<name>/` and one
  `STORED` entry `<name>/<file>` per file; `list()` reads every directory under
  `Engine.checkpointsDir()` (`filesDir/checkpoints`).
* Engine `loadCheckpoint` (tested through the Verify button) checks `manifest.sha256` against the
  blobs and loads the session; the engine does not read the `tag` field of `state.json` (no
  reference in `engine/`), so a folder renamed on import still loads.
* `MainActivity.pickOpenFile(onUri)` opens `ACTION_OPEN_DOCUMENT` with type `*/*`; it had no MIME
  parameter, and the import needs a zip filter.
* `CheckpointsScreen`: the Actions card had `Refresh` and `Save checkpoint now`; the status text
  is built by `updateStatus(refreshEngine)` from `verifyResult`, `exportProgress`/`exportResult`,
  the directory and a cached engine line.
* Emulator: the document picker lists files on the virtual SD card (`0000-0000`) Download folder.

### 3. What changes were implemented

* `Core.kt`:
  * `CheckpointStore.importZip(openIn, onProgress = {}): JSONObject`: opens the stream and
    streams `ZipInputStream` entries into a hidden folder `<checkpoints>/.import_<millis>`. Every
    entry name is checked: no leading `/`, no `\`, no `..`; folder entries must be one plain top
    folder; file entries must be exactly `<top>/<file>` with `NAME_RE`
    (`[A-Za-z0-9][A-Za-z0-9._-]*`) for both parts, one top folder only, no duplicates, at most
    32 files, at most 256 MB extracted. As soon as the top folder name is known, an existing
    `checkpoints/<name>` is refused (`a checkpoint named <name> already exists — delete it
    first`). Each file is written in 64 KB blocks; `manifest.sha256` is capped at 64 KB while
    writing; if the zip header lists a size, the written size must equal it. After the stream,
    `weights.bin` and `manifest.sha256` must exist and `verifyManifest` must pass: it follows
    `Model::loadCheckpoint` (engine/src/checkpoint.cpp) — every non-empty manifest line must be
    exactly `<64 lowercase hex>  <name>` (`line[64]`/`line[65]` spaces, since the engine reads
    `line[0..63]` and `line[66..]`), no duplicate names, each listed file exists and its SHA-256
    matches, the five binary blobs are listed with their exact sizes (`weights.bin` 32,000,000,
    `optimizer.bin` 32,000,000, `kv.bin` 3,096,576, `engram_index.bin` 125,008,
    `optimizer_meta.bin` 768), `engram_index.bin` starts with `IMAEIDX1`, and `state.json` is
    listed and non-empty. The temp folder is renamed to `<name>`; any error deletes it and
    returns `ok=false` with the message. Returns `ok`, `name`, `files`, `bytes`, `ms`.
  * `CheckpointStore.list` ignores directories whose name starts with `.` so the temporary
    folder never appears as a checkpoint card.
* `MainActivity.kt`: `pickOpenFile(mime = "*/*", onUri)` sets the intent type; existing callers
  keep `*/*`.
* `ScreensB.kt` (`CheckpointsScreen`): Actions row is `Refresh` / `Save checkpoint` (label
  shortened from `Save checkpoint now` so the three buttons fit on one line) / `Import .zip…`;
  `importCheckpoint()` refuses while `importing`, opens
  `pickOpenFile("application/zip")`, and on a worker thread calls `CheckpointStore.importZip`
  with `contentResolver.openInputStream(uri)`, updating `importProgress` (throttled to ~350 ms)
  and `importResult` (`<name> · <size> · <files> files · <ms> ms` or `failed — <error>`). Their
  `@Volatile` fields are drawn by `updateStatus(false)` as `import: …`; success calls `refresh()`
  (the card list signature changes) and toasts `Imported checkpoint <name>`; failure toasts
  `Import failed: <error>`. Cancelling the picker resets `importing`. Card description names
  Import .zip.
* `app/build.gradle.kts`: version 1.7.0, versionCode 15.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/Core.kt` (`importZip`, `verifyManifest`, `BadArchive`,
  `NAME_RE`, `list`), `app/src/main/java/com/iqmax/ima/MainActivity.kt` (`pickOpenFile`),
  `app/src/main/java/com/iqmax/ima/ScreensB.kt` (`CheckpointsScreen`), `app/build.gradle.kts`,
  `README.md`, `docs/*`.

### 5. Why the chosen implementation is appropriate

* Streaming `ZipInputStream` works with a content URI (no random access needed) and keeps memory
  flat; extracting into a hidden temporary folder and renaming only after all checks means a bad
  archive never shows a checkpoint card, and a failed import leaves no partial folder. Refusing
  an existing name avoids overwriting a valid checkpoint or guessing whether the `state.json`
  `tag` matches a renamed folder. The manifest check mirrors what the engine verifies on load.

### 6. What tests or checks were performed

* Release build: build 35 failed to compile (`Missing return statement` in `importZip`, the `try`
  block was not returned); fixed to `return try {`. Build 36: `gradle --no-daemon
  assembleRelease` → BUILD SUCCESSFUL in 3m 41s. `aapt2 dump badging`: package `com.iqmax.ima`,
  versionCode 15, versionName 1.7.0, native-code `arm64-v8a` + `x86_64`;
  `apksigner verify --print-certs`: certificate SHA-256 `ee3194a2…40853` (same key).
* Emulator (API 37, x86_64), build 36 over the v1.6.0 state; details in `docs/TESTING.md`:
  * `Import .zip…` opened the zip-filtered document picker and listed the four test archives.
  * `import_dup.zip` (same top folder as the existing checkpoint) → `failed — a checkpoint named
    proto_1225_034336 already exists — delete it first`.
  * `import_junk.zip` (`hello.txt`) → `failed — unexpected archive entry: hello.txt`.
  * `import_bad.zip` (`state.json` changed by one byte) → `failed — manifest mismatch:
    state.json`.
  * After each failure the card list still held only `PROTO_1225_034336 · VALID LAYOUT`.
  * `import_new.zip` (deflated, top folder `imp_test_1225`) → `import: imp_test_1225 · 64.1 MB ·
    8 files · 17098 ms`; cards then listed `IMP_TEST_1225 · VALID LAYOUT` and `PROTO_1225_034336
    · VALID LAYOUT`.
  * Verify on the imported card → `verify: imp_test_1225: manifest + blobs verified, loaded`;
    engine line `current session has 512 steps / 512 tokens`.
  * The imported card was deleted again through its Delete dialog; test archives were removed
    from the SD card; no new `FATAL EXCEPTION` in logcat.
* Build 37 (review-pass fixes, section 9): `gradle --no-daemon assembleRelease` → BUILD
  SUCCESSFUL in 3m 38s. On the emulator: `import_partial.zip` → `failed — manifest does not list
  optimizer.bin`; `import_badfmt.zip` → `failed — bad manifest line: 9823348b…`;
  `import_short.zip` → `failed — weights.bin is 31999999 bytes, expected 32000000`;
  `import_bad.zip` → `failed — manifest mismatch: state.json`; `import_dup.zip` → `failed — a
  checkpoint named proto_1225_034336 already exists — delete it first` at t≈7 s (before, only
  after the full extraction); `import_new.zip` → `import: imp_test_1225 · 64.1 MB · 8 files ·
  15958 ms`; `Verify` → `manifest + blobs verified, loaded`, `512 steps / 512 tokens`; imported
  card deleted; Actions buttons `Refresh` / `Save checkpoint` / `Import .zip…` on one row
  (primary bounds 124 px tall, one line; was 166 px, two lines); test archives removed; no new
  `FATAL EXCEPTION`.
* Final APK (build 37): 11,627,428 bytes, SHA-256
  `47622621d4aff842abab8819f4724e2fe4ed03182927a58711b466941e074d6c`.
* In-app updater after the v1.7.0 release was published: Settings → Check now reported
  `Installed: v1.7.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.7.0
  (latest release: v1.7.0).`, `Last check: 2026-12-25 05:39:16`. GitHub API `/releases/latest`: tag
  `v1.7.0`, release id 497361323, asset `IMA-Trainer-1.7.0.apk` 11,627,428 bytes, digest
  `sha256:47622621…`; the README on main holds the same size and hash.

### 7. What results were observed

* All test archives gave the expected result; the imported archive was accepted by the engine's
  own manifest check and loaded with 512 steps / 512 tokens.
* A 64.1 MB deflated archive (32.3 MB on the SD card) imported in 17,098 ms (build 36) and 15,958
  ms (build 37) including extraction and SHA-256 checks. The intermediate `import: reading
  archive…` progress text was not captured in the UI dumps (they landed before or after the
  read).
* Failure messages are specific and the card list did not change after a failed import; the
  duplicate-name refusal now happens as soon as the top folder is read (t≈7 s with the picker
  delay instead of t≈15 s after full extraction).
* On build 37 the stricter import refused a partial archive, a one-space manifest and a
  one-byte-short `weights.bin` that build 36 had accepted (the partial one had shown as `VALID
  LAYOUT` and then failed `Verify`).

### 8. What remains unresolved

* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors, dataset manifest config/split and parallel tokenizer in the UI,
  splitting large Kotlin files.
* Not exercised on the emulator: path traversal (`..`), duplicate archive entries, a truncated
  archive, a non-zip file, picker cancel, an `engram_index.bin` magic mismatch, a manifest over
  64 KB, and a cloud-provider source.
* Import refuses an existing name (no overwrite, no rename on import); `state.json` keeps its
  original `tag` when the archive's top folder was renamed outside the app. There is no zip
  archive including anything other than one checkpoint, and no automatic pruning of old
  checkpoints.

### 9. Review pass on build 36 (before the release)

* Findings from the review and fixes in build 37 (the final APK):
  1. Import accepted archives the engine itself refuses to load: a `partial_ckpt` archive with
     only `weights.bin` and a one-line manifest imported as `VALID LAYOUT` and then failed
     `Verify` (`manifest incomplete`). Fixed: `verifyManifest` enforces the engine's contract
     (six files, exact blob sizes, `engram_index.bin` magic, non-empty `state.json`).
  2. Manifest parsing was looser than the engine's (`Regex("\\s+")` split, case-insensitive
     hash); an archive with single-space lines or wrong-case hashes would import and then fail
     `Verify`. Fixed: exact `<64 lowercase hex>  <name>` lines as `Model::loadCheckpoint` reads
     them; exact hash comparison; duplicate manifest entries rejected.
  3. `manifest.sha256` was read without a size cap (an archive entry could be up to 256 MB).
     Fixed: capped at 64 KB while extracting and checked again before reading.
  4. A duplicate checkpoint name was detected only after the full extraction and hashing.
     Fixed: refused as soon as the top folder name is known (7 s instead of ~15 s in the test).
  5. The fixed temp folder `.import` was not unique (two screen instances after an activity
     recreate could collide). Fixed: `.import_<millis>`.
  6. The three-button Actions row wrapped `Save checkpoint now` onto two lines (166 px tall).
     Fixed: the label is `Save checkpoint` (one line, 124 px).
  7. Small cleanups: `HEX64_RE`/`BLOB_SIZES`/`MANIFEST_MAX_BYTES` constants, no final progress
     tick before the result.
* Verified after the fixes on build 37: `import_partial.zip`, `import_badfmt.zip`,
  `import_short.zip`, `import_bad.zip`, `import_dup.zip`, `import_new.zip`, Verify and Delete (see
  `docs/TESTING.md`).
* Left open: export and import still share the same UI worker pattern (guard flag, SAF picker,
  worker thread, throttled `main.post`) without a common runner; `pendingOpen`/`pendingCreate`
  stay Activity fields, so an activity recreated while a picker is open loses the callback.

---

## 2026-12-25 — v1.6.0: checkpoint export as a zip archive (SAF)

### 1. What problem or opportunity was identified

* Checkpoints live in app-private storage (`files/checkpoints/<name>/`), which is not reachable
  without root on a phone. The Checkpoints screen could verify, load and delete a checkpoint, but
  there was no way to back one up, move it to another device or inspect it off the phone, even
  though checkpoints are the one artifact meant to be portable to larger systems.
* The Settings About text claimed an "external-scale export (binary checkpoint + tokenized
  shards)" that did not exist as an action (found in the v1.5.0 round and left open). Adding the
  checkpoint export closes that gap and lets the About text name a real action.
* The remaining priorities in `docs/PROJECT_STATUS.md` need physical hardware, native engine work
  or larger refactors; export is a bounded, useful addition to checkpoint management.

### 2. What was investigated

* `CheckpointStore` (Core.kt): `Info(dir, name, valid, summary, bytes, modified, vocabLock)`;
  `valid` means `manifest.sha256` exists and `weights.bin` is exactly 32,000,000 bytes. A
  checkpoint directory holds 8 files: `weights.bin`, `optimizer.bin`, `kv.bin`,
  `engram_index.bin`, `optimizer_meta.bin`, `state.json`, `vocab.lock` and `manifest.sha256`
  (about 64.1 MB), with the manifest written last.
* `CheckpointsScreen` (ScreensB.kt): one card per checkpoint with a `Load` / `Verify` / `Delete`
  button row; `refresh()` every 1.5 s redraws cards only when `listSig` changes and otherwise
  rewrites `statusText` from `verifyResult` and the engine session.
* `MainActivity.createDoc(name, onUri)` (MainActivity.kt): `ACTION_CREATE_DOCUMENT` with type
  `application/octet-stream` and `EXTRA_TITLE`; the Vocabulary export uses it. `DocumentsContract`
  provides `deleteDocument` for a partly written document.
* Emulator: the document picker's `SDCARD` root is the virtual SD card `0000-0000`; the file is
  written under `/storage/0000-0000/Download/` and can be pulled with `adb`.

### 3. What changes were implemented

* `Core.kt`: `CheckpointStore.exportZip(info, openOut, onProgress = …): JSONObject` and a private
  `CountingOut` filter stream. It refuses an invalid checkpoint (`checkpoint layout is
  incomplete …`), lists the regular files in the directory sorted by name (including
  `vocab.lock`), and writes a `STORED` zip: a folder entry `<name>/` (size 0, CRC 0) and one
  entry `<name>/<file>` per file. Size and CRC32 are computed in a first read of each file and
  the file is streamed in a second read, so every entry is stored byte for byte with a valid
  CRC. The file also snapshots the directory listing (name, size, timestamp) before writing and
  compares it again before returning `ok`; a directory that changed meanwhile (for example a
  checkpoint a training run rewrote) returns `ok=false` with `checkpoint changed during export —
  is a training run writing it?` instead of a stale or corrupt archive. Archive bytes are
  counted through `CountingOut`; the result is `ok`, `bytes`, `files`, `ms`, or `ok=false` and
  `error`. Progress is reported at most every 350 ms.
* `MainActivity.kt`: `createDoc(name, mime = "application/octet-stream", onUri)`; the intent type
  uses `mime` (default unchanged for the Vocabulary export).
* `ScreensB.kt`:
  * Checkpoints card: buttons split into `Load` / `Verify` and `Export .zip…` / `Delete`; card
    description names the export.
  * `exportCheckpoint(info)`: refuses while an export is running; re-reads `CheckpointStore.list`
    on tap and refuses a checkpoint that is gone or no longer valid before opening the picker
    (the card may come from an earlier tick). It sets `exporting`, opens
    `createDoc("ima_ckpt_<name>.zip", "application/zip")`, and on a worker thread calls
    `CheckpointStore.exportZip`, updating `exportProgress` during the write and `exportResult` at
    the end (`<file> · <size> · <n> files · <ms> ms`). One local `fail(msg)` handles every
    failure: it calls `DocumentsContract.deleteDocument` for the created document and appends
    `(partial file removed)` or `(partial file could not be removed)` to `failed — <error>` in
    the status line, and shows a toast. Cancelling the picker resets `exporting`. The fields
    are `@Volatile`; `updateStatus(refreshEngine)` draws verify result, export progress or
    result, directory and the engine session line, and is used by `refresh()`, Verify and the
    export callbacks, so the 1.5 s ticker does not wipe the export line; export ticks pass
    `refreshEngine = false` and reuse the cached session line instead of calling
    `Engine.refreshStatus()` on every progress update.
  * Settings About: the external-scale sentence now reads `Checkpoints → Export .zip writes a
    binary checkpoint (weights, optimizer, KV cache, manifest) as a zip archive for backup or a
    larger system; tokenized streams stay in the selected storage target.`
* `app/build.gradle.kts`: version 1.6.0, versionCode 14.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/Core.kt` (`CheckpointStore.exportZip`, `CountingOut`, zip
  imports), `app/src/main/java/com/iqmax/ima/MainActivity.kt` (`createDoc` MIME parameter),
  `app/src/main/java/com/iqmax/ima/ScreensB.kt` (`CheckpointsScreen`, `SettingsScreen`),
  `app/build.gradle.kts`, `README.md`, `docs/*`.

### 5. Why the chosen implementation is appropriate

* Stored (uncompressed) zip entries: the payload is mostly packed 1-bit weights and optimizer
  blobs, which do not compress; storing avoids a slow deflate pass on the phone while keeping a
  standard archive that any unzip tool verifies with CRC32 and that carries `manifest.sha256`
  inside for SHA-256 checks after extraction. Precomputing size/CRC satisfies the ZIP format for
  `STORED` entries without buffering whole files in memory.
* SAF `ACTION_CREATE_DOCUMENT` lets the user pick any destination (internal storage, SD card,
  cloud provider) without storage permissions, and the existing single-pending-callback picker
  flow in `MainActivity` is reused with a MIME parameter.
* Running the write on a worker thread keeps the 1.5 s ticker responsive; progress goes to the
  existing status line; deleting the partial document on failure avoids leaving a corrupt `.zip`
  that looks complete.

### 6. What tests or checks were performed

* Release build: build 32 failed to compile (local `crc` shadowed by `ZipEntry.crc` inside
  `apply`); renamed the local to `crc32`. Build 33: `gradle --no-daemon assembleRelease` →
  BUILD SUCCESSFUL in 3m 49s. After the review pass (section 9), build 34:
  `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 8s. `aapt2 dump badging`: package
  `com.iqmax.ima`, versionCode 14, versionName 1.6.0, native-code `arm64-v8a` + `x86_64`;
  `apksigner verify --print-certs`: certificate SHA-256 `ee3194a2…40853` (same key).
* Emulator (API 37, x86_64), build 33 installed over the v1.5.0 state; details in
  `docs/TESTING.md`:
  * Checkpoints cards showed `Load` / `Verify` and `Export .zip…` / `Delete`.
  * `Export .zip…` opened the picker with `ima_ckpt_proto_1225_034336.zip`; Back cancelled and
    returned to Checkpoints; a second `Export .zip…` opened the picker again (flag reset).
  * Saving into `Download` showed progress (`186.1 KB` → `3.1 MB` → `49.3 MB` of 64.1 MB) and
    `export: ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 18168 ms`; the line survived a
    Dashboard → Checkpoints tab round trip.
  * `adb pull` of `/storage/0000-0000/Download/ima_ckpt_proto_1225_034336.zip` (67,224,461
    bytes): `unzip -l` showed the folder entry and 8 files, `unzip -t` reported no errors, and
    `sha256sum -c manifest.sha256` reported OK for all six manifest entries after extraction.
  * Settings About showed the new sentence; no new `FATAL EXCEPTION` in logcat.
* Build 34: export of `proto_1225_034336` reported `export:
  ima_ckpt_proto_1225_034336.zip · 64.1 MB · 8 files · 20034 ms`; the pulled 67,224,461-byte
  archive passed `unzip -t` and `sha256sum -c manifest.sha256` (all 6 OK). Exporting a name that
  already existed in Download created `ima_ckpt_proto_1225_034336 (1).zip` (and `… (2).zip`)
  without a prompt. Two attempts to delete the second checkpoint (`proto_1225_033349`) while its
  zip was being written missed the write window: the export finished first (11,833 ms; the
  checkpoint was then deleted through the card). Filling the virtual SD card (`dd` 492 MB; `df`
  showed 12 MB, then 2.0 KB free) did not make an export fail (exports succeeded, and the
  emulator's `df` later showed 2.0 KB free with both files present), so the write-failure path,
  the partial-file deletion and the `checkpoint changed during export` guard were not exercised.
  Test zips and the filler file were removed from the SD card afterwards (Download again empty).
* Final APK (build 34): 11,615,060 bytes, SHA-256
  `910ae03ac9530df5e8ea45950a6a895d60aefda99f5d83e5e40708e4d24d4680`.
* In-app updater after the v1.6.0 release was published: Settings → Check now reported
  `Installed: v1.6.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.6.0
  (latest release: v1.6.0).`, `Last check: 2026-12-25 04:48:57`. GitHub API `/releases/latest`: tag
  `v1.6.0`, release id 497318551, asset `IMA-Trainer-1.6.0.apk` 11,615,060 bytes, digest
  `sha256:910ae03a…`; the raw README on main holds the same size and hash.

### 7. What results were observed

* The exported archive is byte-for-byte complete: 67,224,461 bytes = 67,223,233 bytes of file
  data plus the folder entry and zip headers; all manifest hashes verify on the extracted files.
* Export took 18,168 ms (build 33) and 20,034 ms (build 34) on the emulator for 64.1 MB (about
  3.2–3.6 MB/s); a later build 33 export took 11,183 ms. The MediaStore row reported a stale
  `_size` for the saved file until it is rescanned; the file on disk has the full size.
* Cancel and re-export worked; the status line kept the result across tab switches. Android's
  document picker does not overwrite an existing name in the folder: it creates `… (1).zip`.
* The failure path could not be triggered on the emulator (see section 8): the emulator's SD
  card reports free space through `df` but still accepted 64 MB archives when `df` showed 2.0 KB
  free, and deleting a checkpoint mid-export could not be timed before the write finished.

### 8. What remains unresolved

* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors, dataset manifest config/split and parallel tokenizer in the UI,
  splitting large Kotlin files.
* Not exercised on the emulator: export of an incomplete checkpoint (button guard), a write
  failure (partial document deletion, `(partial file removed)` text and failure toast), a
  checkpoint changed during the export (listing re-check), and a cloud-provider destination.
* Checkpoint export is a manual action; there is no import of a checkpoint archive back into the
  app yet, and no automatic pruning of old checkpoints (each is about 64 MB).

### 9. Review pass on build 33 (before the release)

* Findings from the review and fixes in build 34 (the final APK):
  1. The Checkpoints screen shows the active training run's directory with a live export
     button, and `exportZip` read each file twice (CRC pass, copy pass) without re-checking the
     directory; a checkpoint rewritten between the passes could yield `ok` with a wrong CRC.
     Fixed: the directory listing (name, size, timestamp) is snapshotted before writing and
     compared again before returning `ok`; a change returns `ok=false` with `checkpoint changed
     during export — is a training run writing it?`.
  2. The failure path deleted the partial document inside `runCatching` without checking the
     result, and the failure branch was duplicated in the `ok=false` and `catch` paths. Fixed:
     one local `fail(msg)` calls `DocumentsContract.deleteDocument` and appends `(partial file
     removed)` or `(partial file could not be removed)`; both paths use it.
  3. `exportCheckpoint` trusted `info.valid` from the card drawn on an earlier tick, so a
     checkpoint that had lost its manifest still opened the picker and created a destination
     file before failing. Fixed: it re-reads `CheckpointStore.list` on tap and refuses a missing
     or invalid checkpoint before the picker.
  4. Progress ticks called `updateStatus()`, which called the native `Engine.refreshStatus()` on
     the main thread on every update. Fixed: `updateStatus(refreshEngine = false)` reuses the
     cached engine session line for export callbacks; the 1.5 s ticker and Verify still refresh
     it.
  5. `exportZip` returned `sourceBytes`, which nothing read. Removed.
* Verified after the fixes on build 34: export of `proto_1225_034336` (`· 64.1 MB · 8 files ·
  20034 ms`), archive 67,224,461 bytes, `unzip -t` OK, all 6 manifest hashes OK; duplicate name
  in the picker became `… (1).zip` (see `docs/TESTING.md`).
* Left open: the failure text, partial-file deletion and the `checkpoint changed during export`
  guard were not triggered on the emulator (timing and the emulator's non-limiting SD card);
  `pendingCreate` is still an Activity field, so if Android recreates the activity while the
  document picker is on top, the callback is lost and the export does not start (the empty
  document created by the picker stays in the chosen folder).

---

## 2026-12-25 — v1.5.0: Dashboard report (view, copy, share)

### 1. What problem or opportunity was identified

* The automatic prototype card shows the last run (result lines, checks, samples, history), and
  `logs/prototype.json` / `logs/prototype_history.json` keep the raw data in app storage, which is
  not reachable without root on the phone. There was no way to take a complete, self-contained
  record of a run out of the app (for a lab notebook, a bug report or a side-by-side comparison)
  without retyping the numbers.
* The remaining priorities in `docs/PROJECT_STATUS.md` need either physical hardware, native
  engine work, network/dataset changes or a larger UI refactor. A report feature is a bounded,
  useful addition to experiment tracking and diagnostics that works with the existing saved data.

### 2. What was investigated

* `AutoPrototype` (Auto.kt): `load(ctx)`, `cardState(ctx, live)`, `readyDetail(r)`, `checkRows(r)`,
  `sampleRows(r)`, `sampleSummary(r)`, `historyLines(ctx)`, `loadHistory(ctx)`,
  `loadManualCheck(ctx)` and `stateFile` / `historyFile` paths; these already hold every value
  shown on the card, so the report can reuse them instead of duplicating formatting rules.
* `DashboardScreen` (ScreensA.kt): the automatic prototype card ends with the `MANUAL CHECK` block;
  `act.label(..., mono = true)`, `ScrollView`, `act.toast`, `Intent` and `Palette` are available.
  `DashboardScreen.refresh()` formatted `Native.specJson()` components itself, duplicating the
  same `String.format` / `ok` rule the report needed.
* `Update.versionName(ctx)` reads the package version through `PackageManager`; the report reads
  version, versionCode, package name and `Build.*` fields directly so it needs no new API.
* Emulator tooling: `adb shell cmd clipboard` is not implemented and `dumpsys clipboard` prints
  nothing on this image, so clipboard content is verified by pasting it into an app text field
  with `KEYCODE_PASTE` (keyevent 279).

### 3. What changes were implemented

* `Auto.kt`:
  * New `AutoPrototype.report(ctx): String`:
    * header: app versionName and longVersionCode (`PackageManager.getPackageInfo`), package name,
      `Build.MANUFACTURER` + `Build.MODEL` (deduplicated), Android release and API level,
      `Build.SUPPORTED_ABIS`, generation time;
    * `MODEL SPEC (reported by the engine)` from `Native.specJson()`: total parameters, payload
      bytes, Engram parameters, `valid`, then `specSummary(spec)` (component actual/target lines
      and the `vocab · hidden · heads` line);
    * `RESULT`: status and finish time (`finishedAt`, else `time`); for `ready`, `readyDetail(r)`
      plus `AUTOMATIC CHECKS (passed / total)` from `checkRows(r)` and `SAMPLES (best first)` from
      `sampleRows(r)` / `sampleSummary(r)` with prompt, text and meta lines (newlines in prompt and
      text shown as `\n`); for `running`, `Run in progress at step: <step>` and the live
      `progress` text; for `stopped`, `error` and `interrupted`, `otherDetail(r)` (the same text
      the card shows, taken from the saved result object `r`); for an unknown status a fixed line;
      with no saved result a fixed sentence that no result exists yet;
    * `LAST MANUAL CHECK (not part of the automatic result)` when `loadManualCheck(ctx)` returns a
      saved `ok` result: prompt, session, text, tokens, readable count, in-mask and boundary flags;
    * `RUN HISTORY (newest first, N run(s))`: every saved run from `loadHistory(ctx)` (up to
      `HISTORY_MAX = 12`) formatted by `historyLines(ctx, hn, hist)` in one pass from the array
      already loaded. The card keeps showing only the newest `HISTORY_SHOWN = 6`. There is no
      pointer to the app-private history file.
    The function only reads saved files and native spec data; it writes nothing.
  * New `otherDetail(r)`: detail text for a saved non-ready result (`error`, `stopped`,
    `interrupted`, fallback `none`), used by both `cardState` and `report` so the text has one
    owner and does not depend on the live `running` flag.
  * New `specSummary(spec)`: component totals and shape summary of a `specJson()` object, shared
    by the Dashboard spec card and the report.
  * `historyLines(ctx, max = HISTORY_SHOWN, loaded = null)`: formats up to `max` entries from an
    already-loaded array when given, else loads the history file as before.
  * `cardState` now builds non-ready states from `otherDetail(r)` (same output as before).
* `ScreensA.kt`:
  * `DashboardScreen.showReport()` builds the report when pressed and shows it in an
    `AlertDialog` (`Automatic prototype report`) with a selectable monospace `TextView` in a
    `ScrollView`; `Copy` writes `ClipData.newPlainText("IMA Trainer report", text)` to the
    `ClipboardManager` and shows the toast `Report copied to clipboard` (the dialog closes as the
    positive button does by default); `Share` starts `Intent.createChooser` for an `ACTION_SEND`
    `text/plain` intent with subject `IMA Trainer report` and the report as `EXTRA_TEXT` (failure
    shows `No app available to share the report`); `Close` dismisses.
  * A full-width button `Report (view, copy, share)` at the bottom of the automatic prototype card,
    after the manual check block.
  * `DashboardScreen.refresh()` fills the spec card through `AutoPrototype.specSummary(s)` instead
    of its own formatting loop (same text on an en-US device; numbers now always use `Locale.US`
    like the rest of the app).
* `app/build.gradle.kts`: version 1.5.0, versionCode 13.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/Auto.kt`, `app/src/main/java/com/iqmax/ima/ScreensA.kt`,
  `app/build.gradle.kts`, `docs/*`, `README.md`. No native, storage, saved-result or history
  format changes; no new permissions or dependencies.

### 5. Why the chosen implementation is appropriate

* Reusing `readyDetail`, `checkRows`, `sampleRows`, `sampleSummary`, `historyLines`, `otherDetail`
  and `specSummary` keeps the report identical to what the card shows, including the old-result
  compatibility rules (v1.1.0 candidates, missing start mode, seeded history entries); there is no
  second formatter to drift out of sync.
* The report holds only values already saved in `prototype.json` / `prototype_history.json` /
  `manual_check.json` or read at runtime from the engine spec, package manager and `Build`; no
  value is computed or estimated for the report.
* Deriving every non-ready detail from the same saved result object removes the alternative
  (calling `cardState` again) where a run finishing between reading the status and building the
  detail could print `status: RUNNING` with a READY detail. Printing all history entries from the
  loaded array makes the export complete without pointing at a file the user cannot open.
* A dialog with selectable text plus clipboard and `ACTION_SEND` text intent needs no storage
  permission, no SAF picker flow and no new dependency, and lets the user take the report to any
  app on the phone.

### 6. What tests or checks were performed

* Build 30: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 4m 4s. Installed over the
  v1.4.1 data; verified the report dialog (READY result with and without a saved manual check),
  Copy (clipboard pasted into the Datasets search field) and Share (system share sheet).
* Review pass on build 30 (section 9) changed the code; final build 31: `gradle --no-daemon
  assembleRelease` → BUILD SUCCESSFUL in 3m 17s.
* Final APK (build 31): 11,603,532 bytes, SHA-256
  `9fb69099db256af4375298225b79111ebcc2bb7c1e1b946de779aa2a8de6dd74`, versionCode 13, versionName
  1.5.0, arm64-v8a + x86_64, same certificate `ee3194a2…40853`.
* Emulator (API 37, x86_64), build 31, details in `docs/TESTING.md`:
  * READY report with saved manual check (2,859 characters): header, spec lines identical to the
    Dashboard spec card (`specSummary`), READY result lines, 6/6 checks with details, 3 samples
    best first, last manual check, 1-run history, no pointer note.
  * READY report after a new Quick run (2,959 characters, 2-run history): both runs listed, 6/6
    checks, checkpoint `proto_1225_032109`.
  * Copy: 2,959 characters pasted into the Datasets search field, equal to the dialog text except
    the `generated:` timestamp; toast not visible in the UI dump.
  * Share: system share sheet `Sharing text` with the report preview and targets; no crash.
  * STOPPED report: `status: STOPPED`, card detail (`Last automatic run stopped: Training ended
    with state 'stopped'`, start line, `progress: 3 chunks · 48 tokens · loss EMA 17.339 ·
    next-token 13.107`, MTP/ACL line), unchanged manual check and history.
  * RUNNING report: `status: RUNNING`, `Run in progress at step: train`, live progress
    (`chunks 6 / 32 · 96 tokens · 1.98 tok/s · loss EMA 17.502 · next-token 12.870 · MTP 6.931 ·
    ETA 3:29`), no checks/samples sections, previous 1-run history.
  * Fresh install after `pm clear`: report (851 characters) with header, spec and `No automatic
    prototype result is saved yet. Press Start on the Dashboard to make one.`; no checks, samples,
    manual check or history sections. The Quick run made after that completed (checkpoint
    `proto_1225_034336`, 6/6 checks) and its READY report showed 2 runs.
  * No new `FATAL EXCEPTION` in logcat; app process alive.
* In-app updater after the v1.5.0 release was published: Settings → Check now reported
  `Installed: v1.5.0 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.5.0 (latest
  release: v1.5.0).`, `Last check: 2026-12-25 03:52:24`. GitHub API `/releases/latest`: tag
  `v1.5.0`, release id 497272548, asset `IMA-Trainer-1.5.0.apk` 11,603,532 bytes, digest
  `sha256:9fb69099db256af4375298225b79111ebcc2bb7c1e1b946de779aa2a8de6dd74`; the raw README on main
  holds the same hash.
* Not exercised: report of an `error` or `interrupted` result, and a history with more than 6 saved
  runs.

### 7. What results were obtained

* The Dashboard can open a complete plain-text report of the saved prototype run (with the
  automatic result, checks, samples, last manual check and every saved run), copy it to the
  clipboard and send it through the system share sheet. The report works for READY, STOPPED and
  RUNNING results and for a fresh install with no result; the spec text is shared with the
  Dashboard spec card.

### 8. What remains unresolved

* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors, dataset manifest config/split and parallel tokenizer in the UI,
  splitting large Kotlin files.
* The report does not include experiment results (`experiments/results.json`) or the training-tab
  session metrics; it is scoped to the automatic prototype result and the saved manual check.
* The Settings About text still names an external-scale export that is not a UI action; the
  checkpoint files stay in app storage (noted for a later round).

### 9. Review pass on build 30 (before the release)

* Findings from the review and fixes in build 31:
  1. The report used `historyLines(ctx)` (newest 6 runs) and printed `(N older runs kept in
     prototype_history.json)`. That file is app-private, so the exported report could not carry
     runs 7–12. Fixed: `historyLines(ctx, max, loaded)` formats all entries of the array
     `report` already loaded (up to `HISTORY_MAX = 12`); the pointer note is gone; the card still
     shows 6.
  2. `report` printed `cardState(ctx).detail` for non-ready statuses although it had already read
     the saved result `r`; a run finishing between the two reads could print `status: RUNNING`
     with a READY detail. Fixed: `otherDetail(r)` is shared by `cardState` and `report`; `running`
     has its own branch that prints the live `step` and `progress`.
  3. The spec component formatting existed twice (Dashboard `refresh()` and `report()`). Fixed:
     one `specSummary(spec)` used by both.
* Verified after the fixes on build 31: report READY with manual check, READY with 2 runs, STOPPED,
  RUNNING, fresh no-result, Copy (paste) and Share; spec text of the report and the Dashboard card
  matched (see `docs/TESTING.md`).
* Left open: the clipboard toast was not verifiable through the UI dump; no report of an
  `error` or `interrupted` result and no history with more than 6 runs was exercised on the
  emulator; the report does not include experiment results.

---

---

## 2026-12-25 — v1.4.1: restore loaded screen data after a tab switch

### 1. What problem or opportunity was identified

* `MainActivity.selectTab(i)` calls `screens[i].build()` on every tab switch, so all views are new.
  Several screens keep scanned data in fields but create fresh placeholder views in `build()`.
  A sweep of all eight tabs on the emulator (fresh app process, saved data present) found:
  * Training: the token stream spinner showed `(no tokenized files yet)` although
    `auto_1224_195847.tokens` existed; "Rescan files" made it appear, and a further tab switch
    showed the placeholder again.
  * Vocabulary: the raw source spinner showed `(no raw text files found)` although
    `input.txt (1.1 MB)` existed; only "Rescan sources" listed it.
  * Experiments: after a tab switch the token file A/B spinners showed `(none)` and the
    experiment description was empty; the first open worked only because the cache was empty.
  * Hardware: after a tab switch the GPU probe card stayed at `Probing…` instead of the cached
    `selected backend: cpu …` text.
* Checkpoints rebuilt its whole card list on every 1.5 s tick, even when nothing changed.

### 2. What was investigated

* `MainActivity.kt` ticker/selectTab flow; `DashboardScreen.build()` (v1.4.0 cache reset) as the
  pattern to apply; `TrainingScreen.refreshTokens()`, `VocabularyScreen.refreshSources()`,
  `ExperimentsScreen.refreshFiles()/describe()`, `HardwareScreen.renderHw()` and
  `CheckpointsScreen.refresh()`.
* Root cause in all four: `refresh()` only scans when the list field is empty, but the list field
  is a screen field that survives `build()`, while the rebuilt spinner has its placeholder text.
  So the first refresh after a rebuild skipped the scan.

### 3. What changes were implemented

* `ScreensA.kt`:
  * New shared helper `restoreIndex(items, key, prevKey, prevPos)`: index of the item whose key
    matches `prevKey` if it still exists, else `prevPos` clamped (0 when empty).
  * TrainingScreen: `build()` clears `tokenFiles` / `lastTokenScan`; `refresh()` rescans when
    `lastTokenScan == 0L` or 5 s passed (no dependence on `Engine.training`);
    `refreshTokens()` keeps the chosen stream by name (`selectedTokenName`,
    `tokenSpinner.onSelect`) and restores it through `restoreIndex`.
  * VocabularyScreen: same pattern for raw sources (`lastSourceScan` throttle, scanned while
    empty also during a build; `selectedSourceKey` keyed by path/URI through `restoreIndex`);
    a rebuilt view labels progress `Build in progress…` while `building`; `importText()` also
    records the imported key.
* `ScreensB.kt`:
  * ExperimentsScreen: `build()` clears `tokenPicks` / `tokenNames` / `lastFileScan` and calls
    `describe(expSpinner.selectedItemPosition)`; `refreshFiles()` keeps A/B by path/URI
    (`selectedAKey`, `selectedBKey`) through `restoreIndex`.
  * HardwareScreen: `hwShownOn` records which `gpuText` already shows the cached probe; `refresh()`
    redraws when the view is new; `benchLast` keeps the last benchmark text across rebuilds.
  * CheckpointsScreen: `listSig: String?` (`null` until the first draw; reset in `build()`) gates
    rebuilding the cards on a signature over name, modified time, bytes and validity; the status
    text still updates every tick.
* `app/build.gradle.kts`: version 1.4.1, versionCode 12.

### 4. Which files and components were affected

* `app/src/main/java/com/iqmax/ima/ScreensA.kt`, `ScreensB.kt`, `app/build.gradle.kts`, `docs/*`,
  `README.md`. No native or storage format changes.

### 5. Why the chosen implementation is appropriate

* It applies the v1.4.0 Dashboard rule to the remaining screens: `build()` resets per-view caches
  or the view is redrawn from the long-lived cache; `refresh()` repopulates from disk. Selection
  keys keep the user's choice while the file exists without storing new state in preferences;
  the shared `restoreIndex` helper keeps the three restore rules identical.
* The Checkpoints signature keeps the list static while nothing changed; a new, removed or changed
  checkpoint directory still redraws on the next tick (the Delete button and "Save checkpoint now"
  also call `refresh()` directly). `listSig = null` before the first draw separates "empty list"
  from "not drawn yet", so the empty-directory message is shown after a rebuild too.

### 6. What tests or checks were performed

* Build 28: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 44s. Installed on the
  emulator and used for the first checks (tab-switch data, tokenize raw, checkpoint verify).
* Review pass on build 28 (below) found three gaps; fixed as described in section 9. Final build
  29: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL in 3m 29s.
* Final APK: 11,597,064 bytes, SHA-256
  `2c318f2a22fd6991c4c20adbd02da6e8905e58aa3b372fb7c895ff7768037d2a`, versionCode 12, versionName
  1.4.1, arm64-v8a + x86_64, same certificate `ee3194a2…40853`.
* Emulator (API 37, x86_64), build 29 installed over the v1.4.0 data; fresh app process, 16
  checkpoints, raw `input.txt` and two token streams present:
  * Training first open, and after Dashboard → Training: `[internal] input.txt_10615.tokens
    (1.8 MB · ~480812 tokens)` selected with no Rescan tap (before: `(no tokenized files yet)`).
  * Vocabulary first open, and after Dashboard → Vocabulary: `[internal] input.txt (1.1 MB)` in
    the spinner (before: `(no raw text files found)`).
  * Experiments first open, and after Dashboard → Experiments: token file A and B both
    `[internal] input.txt_10615.tokens (480812 tokens)` and the description
    `Q: Does shared recurrent depth improve loss per token? Arms: …` (before after a switch:
    `(none)` and no description).
  * Hardware after scrolling, and after Dashboard → Hardware: `selected backend: cpu / OpenCL
    loader: false … Vulkan loader: true …` (before after a switch: `Probing…`).
  * Training → "Tokenize raw file…" → `[internal] input.txt (1.1 MB)` (build 28): new stream
    `[internal] input.txt_10615.tokens (1.8 MB · ~480812 tokens)`; the old selection stayed
    selected; chose the new stream, switched Dashboard → Training: the new stream stayed selected.
  * Training during an active run (build 29): started a manual run (4 chunks × 16 tokens,
    `State: running`, `running · service active`), switched Dashboard → Training: the token
    stream spinner showed `[internal] input.txt_10615.tokens` (the build 28 code skipped this
    scan). The run finished and wrote `run_1225_023331`; Checkpoints listed a card for it and
    Verify reported `run_1225_023331: manifest + blobs verified, loaded`, session 64 steps / 64
    tokens.
  * Checkpoints on the old data: cards rendered (`PROTO_1225_014305 · VALID LAYOUT` … with Load /
    Verify / Delete); Verify on `proto_1225_011424` (build 28) reported `manifest + blobs
    verified, loaded`, session 1024 steps / 1024 tokens.
  * After `pm clear` (fresh state; notification permission dialog allowed): Checkpoints showed
    `No checkpoints yet. Start a training run; checkpoints are written every N chunks and at the
    end.` on first open and after Dashboard → Checkpoints (build 28 code left this blank);
    Training showed `(no tokenized files yet)`, Vocabulary `(no raw text files found)` and
    `loaded: false — no vocabulary file yet …` without a crash.
  * Fresh-state Quick run (Dashboard → Start, default Quick fresh): downloaded `input.txt`
    (Trelis/tiny-shakespeare, 1.1 MB), built the 11,262-token vocabulary (corpus exhausted),
    tokenized `auto_1225_023957.tokens` (480,812 tokens, internal), trained 32 chunks · 512 tokens
    of max 512 · 2.63 tok/s · 6170 ms/chunk, loss EMA 18.529, next-token 12.012 (same
    deterministic values as earlier fresh runs), checkpoint `proto_1225_024003`, `AUTOMATIC
    CHECKS 6 / 6 passed`, `RUN HISTORY — newest first (1 run)`, card READY. Checkpoints then
    listed `PROTO_1225_024003 · VALID LAYOUT` (512 tokens, NLL 12.4196) — the redraw path after a
    new checkpoint — and Verify reported `proto_1225_024003: manifest + blobs verified, loaded`
    (512 steps / 512 tokens). Training listed the new stream `auto_1225_023957.tokens`.
  * Note: right after the install the emulator showed one ANR dialog (`IMA Trainer isn't
    responding`; system log reason `Input dispatching timed out (Application does not have a
    focused window)` during the package-update dialog transition). The process was not blocked
    (main thread sleeping, 0% CPU, no second `am_anr` event), and after HOME and a relaunch the
    app ran normally; all checks above ran on that process. No `FATAL EXCEPTION` in logcat.
* In-app updater after the v1.4.1 release was published: Settings → Check now reported
  `Installed: v1.4.1 · source: github.com/kengineerog/phonetrainerapp`, `Up to date: v1.4.1 (latest
  release: v1.4.1).`, `Last check: 2026-12-25 02:48:35`. GitHub API `/releases/latest` returned tag
  `v1.4.1`, release id 497222278, asset `IMA-Trainer-1.4.1.apk` 11,597,064 bytes with digest
  `sha256:2c318f2a…`; the raw README on main holds the same hash.
* Not exercised: fallback when a selected token stream / raw source / experiment file is deleted
  before the next scan; the Vocabulary source list during an active build (the 1.1 MB corpus
  build finishes in under 2 s, too fast to switch tabs into); the 5 s rescan for an empty list.

### 7. What results were obtained

* All four tab-switch defects are fixed and verified on the emulator; the tokenize-raw workflow
  creates a new stream and keeps the selection; the Checkpoints list stays cached between changes
  and still draws its empty message, picks up a new checkpoint and verifies it; a fresh-state
  Quick run completes end to end with 6/6 checks.

### 8. What remains unresolved

* Datasets detail view and generated text are transient and not restored after a tab switch.
* Priorities in `docs/PROJECT_STATUS.md` remain: physical phone verification, prototype sample
  quality, declared fixed tensors, dataset manifest config/split and parallel tokenizer in the UI,
  splitting large Kotlin files.

### 9. Review pass on the first v1.4.1 build (build 28)

* Review findings fixed before the release:
  1. Checkpoints: `listSig` started as `""`, the same value an empty checkpoint list produces, so
     with zero checkpoints the `No checkpoints yet…` message was never added after a rebuild or on
     a fresh process. Fixed with `listSig: String? = null` (reset to `null` in `build()`).
  2. Training: `refresh()` kept the `!Engine.training` guard, so opening or rebuilding the tab
     during a run skipped the rescan and showed `(no tokenized files yet)` for the whole run.
     Removed; the scan is one-shot after a rebuild.
  3. Vocabulary: the `!building` guard had the same effect during a vocabulary build; removed and
     the progress label of a rebuilt view now reads `Build in progress…` while `building`.
* Also applied: the three restore blocks (Training, Vocabulary, Experiments) were collapsed into
  `restoreIndex`; the Checkpoints comment and the docs were corrected to state only what was
  verified (the card list is redrawn when the signature changes, not a tap-survival claim).
* Left open: `CheckpointStore.list()` still runs every 1.5 s tick (reads `state.json` per
  checkpoint); the list-signature cache only avoids the view rebuild. Gating the I/O needs a safe
  change detection for checkpoint directories that are still being written; noted for a later pass.

---

## 2026-12-25 — v1.4.0: choose the checkpoint for Continue

### 1. What problem or opportunity was identified

* Continue (v1.3.0) always loaded the latest valid checkpoint. After any run the newest checkpoint
  is the run just made, so continuing from a known earlier base checkpoint was not possible from
  the Dashboard. This was priority 5 in `docs/PROJECT_STATUS.md`.
* The run history (v1.3.1) made the different runs and their checkpoints visible, and made the
  missing choice clear: the history names each checkpoint, but the card could not load an older
  one.

### 2. What was investigated

* `AutoPrototype.start(ctx, maxChunks, continueFromCheckpoint)` called `latestValidCheckpoint(ctx)`
  inside `run()`; `CheckpointStore.list(ctx)` returns all checkpoint directories (valid and
  invalid), newest first by directory mtime, each with its `summary` (`processedTokens`) and
  `vocabLock`. There was no way to pass a chosen name.
* On the emulator there were 12 valid checkpoints before the test run (13 after it). A dropdown
  of the valid ones is small enough to scan without paging.

### 3. What changes were implemented

* `Auto.kt`:
  * `start(context, maxChunks, continueFromCheckpoint = false, fromCheckpoint: String? = null)`
    passes `fromCheckpoint` to `run()`.
  * In `run()` step 4, Continue resolves the checkpoint from `validCheckpoints(ctx)`: the latest
    valid one when `fromCheckpoint` is null, else the valid checkpoint with that name. A missing or
    invalid chosen name fails with `The chosen checkpoint <name> is not valid or no longer exists.
    Pick another checkpoint or use fresh weights.` The vocabulary-lock error now names the
    checkpoint: `The checkpoint <name> was saved with a different vocabulary. Pick another
    checkpoint or use fresh weights.` Result fields are unchanged (`startWeights`, `resumedFrom`,
    `resumedTokens`).
  * New `validCheckpoints(ctx)` (all valid checkpoints, newest first) and
    `checkpointChoiceLabel(info)` (`<name> · <n> tokens` from the summary). `latestValidCheckpoint`
    now calls `validCheckpoints`.
* `ScreensA.kt`:
  * Start-mode spinner text: `Start: fresh weights` / `Start: continue from a checkpoint`.
  * New checkpoint spinner under it: disabled (dimmed) while fresh weights are selected; items
    `Latest valid: <name>` (or `Latest valid checkpoint` when none) plus one `<name> · <n> tokens`
    line per valid checkpoint. The items and the selection are rebuilt only when the run state,
    the checkpoints directory or the selection changes (same trigger as the hint scan, so no
    per-tick scan). The chosen name is kept while that checkpoint exists and falls back to
    `Latest valid` when it does not.
  * Hint: `Continue (latest valid checkpoint): load <name> (<n> tokens trained) first, …` or
    `Continue (chosen checkpoint): load <name> …`.
  * `startAuto()` passes the chosen name when Continue is selected.
* `app/build.gradle.kts`: version 1.4.0, versionCode 11.

### 4. Files and components affected

`app/src/main/java/com/iqmax/ima/Auto.kt`, `ScreensA.kt`, `app/build.gradle.kts`, `README.md`,
`docs/*`. No native library changes.

### 5. Why the implementation was appropriate

* One extra optional parameter: latest-valid stays the default, so the earlier behavior and its
  checks still apply.
* The selector shares the cached checkpoint scan of the hint, so the 1.5 s ticker does no extra IO.
* The chosen checkpoint is checked again in `run()`, so a deleted or invalid checkpoint gives a
  clear error instead of a silent fallback.
* The selection lives in memory only: a tab switch (which rebuilds the Dashboard views and
  resets the per-view caches) or a new app process resets it to `Latest valid`, which is the safe
  default.

### 6. What tests or checks were performed

* Build (`gradle --no-daemon assembleRelease`, BUILD SUCCESSFUL in 3m 34s); `aapt2 dump badging`:
  versionCode 11, versionName 1.4.0, native-code arm64-v8a + x86_64; `apksigner verify
  --print-certs`: certificate `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`.
* Installed over the v1.3.1 data (saved continue result and 5-run history). Saved result rendered
  READY. Under `Start: fresh weights` the checkpoint spinner was disabled and showed `Latest
  valid: proto_1225_005343`; the hint named it with 512 tokens trained.
* Start mode → `Start: continue from a checkpoint` enabled the selector. Its list: `Latest valid:
  proto_1225_005343` plus 12 valid checkpoints, from `proto_1225_005343 · 512 tokens` and
  `proto_1224_235410 · 7,968 tokens` down to `proto_1224_215348 · 2,004 tokens` and
  `proto_1224_204006 · 512 tokens`.
* Chose `proto_1224_232348 · 512 tokens` (an older checkpoint, not the latest): the spinner showed
  it and the hint changed to `Continue (chosen checkpoint): load proto_1224_232348 (512 tokens
  trained) first, …`.
* Quick, continue with the chosen checkpoint (checkpoint-name time 01:14:24, READY read at 01:17:50,
  `proto_1225_011424`): `start: continued from proto_1224_232348 (512 tokens trained before this
  run)` — not the latest `proto_1225_005343`. 32 chunks · 512 tokens of max 512 · 3.03 tok/s ·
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
  latest-valid text, the READY result stayed, the app process stayed alive (pid unchanged) and
  logcat showed no `FATAL EXCEPTION`.
* Final build after the tab-switch fix (build 27, 3m 15s; the release APK): installed over the
  data. Dashboard → Training → Dashboard kept the READY card with checks 6/6, the 5-run history
  and the sample rows; switching to Continue and opening the selector listed `Latest valid:
  proto_1225_011424` plus the valid checkpoints again. Chose `proto_1224_232348 · 512 tokens` and
  ran Quick, continue (checkpoint-name time 01:43:05, READY read at 01:46:33, `proto_1225_014305`):
  `start: continued from proto_1224_232348 (512 tokens trained before this run)`, 32 chunks · 512
  tokens of max 512 · 3.01 tok/s · 5408 ms/chunk; the same deterministic values as the earlier run
  from that base (EMA 18.719, next-token 12.041, MTP 8.461, scope 6.437, boundary 5.517, halt
  0.913, ponder 0.578; top-1 2.1%, Engram hit 43.8%, 2.31 cycles, confidence 0.434); `vs previous
  Quick run (32 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy +0.0% · speed
  −0.02 tok/s`; 6/6 checks; `RUN HISTORY — newest first (6 runs)` showed the new run (#1), the
  earlier continue run from the same base (#2), the Quick fresh run (#3), the Long run (#4) and two
  older runs; samples 3/3 readable (best: 3 tokens, readable 12, boundary stop true). App process
  alive, no `FATAL EXCEPTION`.
* Final APK: 11,591,716 bytes, SHA-256
  `06c076e0af3691ada8100e2d8e336c9d152a7a459507a778fb4f7cfee0765b77`, versionCode 11, versionName
  1.4.0, same key; `aapt2 dump badging`: native-code arm64-v8a + x86_64. `dist/` holds only this
  APK.

### 7. What results were observed

* Selecting an older valid checkpoint makes Continue load that checkpoint, and the result and the
  run history record it (`start: continued from proto_1224_232348 (512 tokens trained before this
  run)`; history `from proto_1224_232348 (512 tokens before)`).
* The continue values on this build: loss EMA 18.719, next-token 12.041, top-1 2.1%, Engram hit
  43.8%, 2.31 cycles. (The v1.3.0 Quick continue run from the same base gave EMA 18.757, next-token
  12.069, top-1 1.4%, Engram hit 43.8%, 2.31 cycles; it ran on a different build, so the values
  are recorded as shown on each card and are not compared further.)
* The new checkpoint `proto_1225_011424` (1,024 trained tokens) appeared as `Latest valid` in the
  selector after the run finished; the chosen older checkpoint stayed selected.
* All 6 automatic checks passed; no crashes.

### 8. Audit findings applied before the release

One audit pass on commit `6177ee2` (first v1.4.0 build) found these items; fixes were made before
v1.4.0 was published:
* **After a tab switch the READY card lost checks, history and samples, and the new selector was
  empty (reproduced).** `DashboardScreen.build()` runs again on every tab switch and creates new
  views, but the per-view signature caches (`checksSig`, `historySig`, `samplesSig`, `startHintKey`
  and the new `ckptSig` / `ckptChoiceNames`) survived. So the rebuild skipped filling the new
  holders: checks, history and sample rows stayed hidden (sample header only), and the selector
  kept its single initial item, which also dropped the chosen checkpoint. This was a pre-existing
  bug for checks/history/samples; v1.4.0 made the selector part of it.
  Fix: at the start of `build()` the per-view caches are reset (`startHintKey`, `ckptSig`,
  `ckptChoiceNames`, `selectedCkpt`, `checksSig`, `historySig`, `samplesSig`), so the first refresh
  after a rebuild fills all holders and the selector list again. Verified on the final build (see
  section 6): Dashboard → Training → Dashboard keeps checks, history, samples and the full
  checkpoint list; a Quick continue from the chosen checkpoint still runs.
* **Doc error:** section 2 said 15 valid checkpoints (16 after the test run); the emulator showed
  12 valid before and 13 after (corrected).
* **Selection across tab switches:** with the reset, a tab switch also resets the chosen checkpoint
  to `Latest valid`. This is now stated in README, CHANGELOG and `docs/PROJECT_STATUS.md`.
* Left as is (judged not worth the churn now): a shared start-label formatter across the history
  lines, the `start:` detail and the hint; a separate owner for the Dashboard card state; the large
  Kotlin files (already priority 5 in `docs/PROJECT_STATUS.md`).

### 9. What remains unresolved

* Not triggered on the emulator: a chosen checkpoint that becomes invalid or is deleted before
  Start, and the vocabulary-lock mismatch error for a chosen checkpoint (the emulator build is
  not rootable, so checkpoint files cannot be changed or deleted without wiping app data). Those
  code paths were only read.
* The `Latest valid` Continue path on this build was not run again (same code as v1.3.0 and
  v1.3.1, verified there).
* The selection is not saved across app restarts or tab switches (by design; fresh weights and
  `Latest valid`).
* No physical Redmi Note 7 Pro (arm64 not run).

---

## 2026-12-25 — v1.3.1: run history on the Dashboard card; Long budget run measured

### 1. What problem or opportunity was identified

* The prototype card showed only the latest result. Earlier runs (Quick, Standard, continued runs)
  were replaced, so they could not be compared in the app beyond the single "vs previous run" line.
* The Long budget (512 chunks) was still unmeasured (`docs/PROJECT_STATUS.md` priority 2), so the
  budget comparison had only Quick and Standard.

### 2. What was investigated

* `prototype.json` holds only the last result; the `previous` summary inside the next result keeps
  only four key numbers and no checkpoint name.
* Every automatic run already writes a checkpoint directory, but there was no compact per-run
  record of metrics.
* Long budget: 512 chunks × 16 tokens, up to 8,192 tokens. The fresh-weights reset makes a fresh Long
  run directly comparable to the fresh Quick and Standard runs (same seed, same token stream).

### 3. What changes were implemented

* **Auto.kt**: `historyFile` (`filesDir/experiments/prototype_history.json`); `historyEntry`
  (finish time, budget chunks, start mode, resumed checkpoint and prior tokens, chunks done, trained
  tokens, loss EMA, next-token loss, top-1 accuracy, tok/s, checkpoint); `loadHistory` (reads the
  file, or on first use seeds one entry from the saved ready result — nothing is invented);
  `appendHistory` (newest first, `HISTORY_MAX = 12`, called before `persist` so a card built for the
  new result already includes the run);   `historyLines` (up to `HISTORY_SHOWN = 6` runs, three short lines each, `#1` newest); `saveHistory`
  (shared write helper; seeded entries are written to disk at the start of the next run so a
  stopped/error run cannot drop the last ready run); `CardState.history`; `run()` records
  `finishedAt`.
* **ScreensA.kt**: `RUN HISTORY — newest first (N runs)` block between the automatic checks and the
  loss chart; rebuilt only when the history lines change; `(1 run)` singular handled.
* **README**: history sentence added; the outdated sentence "a second run in the same process
  continues from the loaded model" replaced by the explicit start mode from v1.3.0.
* Version 1.3.1, versionCode 10.

### 4. Files and components affected

`app/src/main/java/com/iqmax/ima/Auto.kt`, `ScreensA.kt`, `app/build.gradle.kts`, `README.md`,
`docs/*`. No native library changes.

### 5. Why the implementation was appropriate

* History is one small JSON file written once per finished run; it adds no new state to the engine
  or the checkpoints.
* Seeding from the saved result keeps an existing result visible after the upgrade; recording the
  finish time separately from the start time (`finishedAt` vs `time`) keeps the list dates honest.
* Writing the history before the result object changes avoids a ticker race where a cached card
  could miss the run that just finished.

### 6. What tests or checks were performed

* First v1.3.1 build (4m 03s) installed over v1.3.0 data: the saved v1.3.0 continue result rendered
  READY, and `RUN HISTORY — newest first (last 1 runs)` showed the seeded entry for that run. The
  wording "last 1 runs" was fixed to `(1 run)` and the APK rebuilt (2m 45s).
* Final build installed: saved result and `RUN HISTORY — newest first (1 run)` correct; Quick, fresh
  (32 chunks): `start: fresh weights`, 3.28 tok/s · 4918 ms/chunk, loss EMA 18.529, next-token
  12.012, top-1 1.6%, checkpoint `proto_1224_235013`, 6/6 checks; `RUN HISTORY — newest first
  (2 runs)` then showed `#1 Quick 32 chunks · fresh weights` and `#2 Quick 32 chunks · from
  proto_1224_232348 (512 tokens before)` with the real numbers of each run.
* Long budget run, fresh weights (checkpoint-name time 23:54:10, READY at 00:38:37, checkpoint
  `proto_1224_235410`, about 44 minutes): 512 chunks · 7,968 tokens of max 8,192 · 3.01 tok/s ·
  5171 ms/chunk; loss EMA 18.759 (next-token 11.999, MTP 8.458, ACL scope 6.842, boundary 5.522,
  halt 0.919, ponder 0.593); top-1 1.7% · MTP 0.0% · scope 0.9% · boundary 0.2% · Engram hit 16.8%;
  2.48 cycles · flip rate 1.12e-03 · Engram confidence 0.505; `vs previous Quick run (32 chunks):
  next-token loss −0.013 · loss EMA +0.230 · top-1 accuracy +0.2% · speed −0.27 tok/s`; 6/6 checks.
  Samples best first: `The ` → `Wherein` ×15 (readable 105), `All:\n` → `Wherein` ×15 (105),
  `First Citizen:\n` → `ileebbDuke` + `Wherein` ×11 (87); all 14–15 tokens, all ids inside mask
  [16, 11262), all stopped by the ACL boundary. The samples repeat one word; the loss stays near
  the uniform-guess value. `RUN HISTORY — newest first (3 runs)` then listed the Long run (#1), the
  Quick fresh run (#2) and the seeded Quick continue run (#3).
* Audit fixes (build 25, 3m 31s) installed over the app data: history reloaded as 3 runs. Quick,
  fresh again on this final build (checkpoint-name time 00:53:43, READY read at 00:57:24, checkpoint
  `proto_1225_005343`): 32 chunks · 512 tokens of max 512 · 2.80 tok/s · 5815 ms/chunk; the same
  deterministic values as the earlier fresh Quick runs (loss EMA 18.529, next-token 12.012, MTP
  8.406, ACL scope 5.957, boundary 5.244, halt 1.155, ponder 0.788; top-1 1.6% · MTP 0.0% · scope
  1.0% · boundary 1.0% · Engram hit 10.0%; 3.53 cycles; flip rate 1.11e-03; Engram confidence
  0.499); `vs previous Long run (512 chunks): next-token loss +0.013 · loss EMA −0.230 · top-1
  accuracy −0.2% · speed −0.22 tok/s`; 6/6 checks. Samples best first: `mantlebegaccusationAEdiles`
  (4 tokens, readable 26, boundary stop true), `accusationAEdiles` (2 tokens, readable 17, boundary
  stop true), `AEdiles` (1 token, readable 7, boundary stop true); all ids inside mask [16, 11262).
  `RUN HISTORY — newest first (4 runs)` showed the new Quick run (#1), the Long run (#2), the
  earlier Quick fresh run (#3) and the Quick continue run (#4). The seed-persist change (history
  file missing, next run stopped/error) was not exercised: `adb root` is refused on this production
  build and the history file cannot be removed without wiping app data; the normal append path was
  re-checked with this run.

Budget comparison of fresh-weights runs on the same token stream (Tiny Shakespeare, 11,262-token
vocabulary, emulator API 37 x86_64):

| Budget | Build | Chunks · tokens | Speed | Loss EMA | Next-token | Top-1 | Engram hit | Best sample |
|---|---|---|---|---|---|---|---|---|
| Quick | v1.3.1 | 32 · 512 | 3.28 tok/s (3.28–2.80 tok/s) | 18.529 | 12.012 | 1.6% | 10.0% | `mantlebegaccusationAEdiles` (4 tokens, readable 26) |
| Standard | v1.2.0 | 128 · 2,004 | 3.17 tok/s | 18.837 | 11.932 | 1.8% | 13.1% | `esarfold         unless` (24 tokens, readable 14) |
| Long | v1.3.1 | 512 · 7,968 | 3.01 tok/s | 18.759 | 11.999 | 1.7% | 16.8% | `Wherein` ×15 (15 tokens, readable 105) |

Uniform-guess next-token loss over 256,000 ids is ln(256,000) ≈ 12.45. More tokens lower the loss
only slightly: Quick → Standard → Long next-token loss is 12.012 → 11.932 → 11.999, all near the
uniform value. All samples stop at the ACL boundary; the Long samples repeat one word. The Standard
row was measured with the v1.2.0 build (the v1.2.0 audit-fix build); Quick and Long were measured
with v1.3.1.

### 7. Audit findings applied before the release

One audit pass on commit `3d791dc` found these items; fixes were made before v1.3.1 was published:
* **Wrong sample cell in the comparison table** (the Quick row showed the Standard run's sample).
  Fixed: the table names the build per row, the Quick run on the final build was repeated to
  capture its samples, and the Quick cell now holds the measured v1.3.1 sample
  `mantlebegaccusationAEdiles` (4 tokens, readable 26), which matches the v1.1.0 fresh Quick sample.
* **Seeded baseline could be lost if the next run did not finish `ready`.** With no history file, a
  stopped/error run wrote nothing and replaced the saved result, so the earlier ready run dropped
  out of the history. Fix: when the history file does not exist and the loaded history has seeded
  entries, `start()` writes them to disk (`saveHistory`) before the running state replaces the
  result. Not exercised on the emulator (no root to remove the history file without wiping app
  data); the normal append path was re-checked with a new run.
* **History time wording**: README/CHANGELOG now say that entries recorded before v1.3.1 (and a
  seeded entry from such a result) show the run start time, because `finishedAt` is new.
* Removed the unused `chunksDone` field from history entries; `saveHistory` is shared by the append
  and seed paths.
* Left as is (judged not worth the churn now): a separate `PrototypeHistory` owner and one shared
  start-label helper across the history lines, the `start:` detail and the Dashboard hint.

### 8. What remains unresolved

* Continue still always uses the latest valid checkpoint; choosing a specific checkpoint remains
  future work.
* The history keeps the last 12 runs and shows 6; there is no per-run detail view or export.
* The seed-persist path (history file missing, next run stopped/error) was not exercised on the
  emulator; see section 7.
* No physical Redmi Note 7 Pro (arm64 not run).

---

## 2026-12-25 — v1.3.0: explicit start mode for the automatic prototype (fresh weights / continue from latest checkpoint)

### 1. What problem or opportunity was identified

* The starting weights of an automatic run depended silently on the app process: a new process
  started from fresh weights, but a second run in the same process, or a run after a manual check
  had loaded the latest checkpoint, continued from the loaded weights without saying so in the
  result. Two runs with the same budget could therefore start from different weights.
* Continuing from a checkpoint was an open priority (`docs/PROJECT_STATUS.md` priority 5) and there
  was no way to train more steps from a saved checkpoint in the one-tap flow.

### 2. What was investigated

* `AutoPrototype.run()` trained with `resumeTokens = 0` on the session that was loaded in memory.
* `Engine` held one native session pointer (`Native.create()`); there was no way to reset it. The
  native `Model` is built with a fixed seed (`0x494D4131`), so a new session always has the same
  fresh weights. `Native.destroy(ptr)` deletes the session. `Native.loadCheckpoint` restores the
  weights and optimizer and sets `modelProcessedTokens`.
* `CheckpointStore.list(ctx)` returns valid checkpoints newest first (names, `state.json` with
  `processedTokens`, `vocab.lock`). The Hardware screen called `Native.schedulerJson(Engine.ensure())`
  and `Native.benchCpu(Engine.ensure(), ...)` directly.

### 3. What changes were implemented

* **Dashboard** (`ScreensA.kt`): second spinner `Start: fresh weights` (default) / `Start: continue
  from latest checkpoint`, with a hint that names the checkpoint Continue will load and its trained
  token count (`processedTokens` from its `state.json`).
* **AutoPrototype** (`Auto.kt`): `start(ctx, maxChunks, continueFromCheckpoint = false)`;
  - fresh: `Engine.resetSession()` then training, `startWeights = "fresh"`;
  - continue: latest valid checkpoint loaded with `Engine.loadCheckpoint`, refused with a clear
    error when none exists or when its `vocab.lock` differs from the loaded vocabulary hash;
    records `startWeights = "checkpoint"`, `resumedFrom`, `resumedTokens` (model's
    `modelProcessedTokens` after the load);
  - `startLine()` adds `start: ...` to the Dashboard detail for ready and stopped runs; older
    saved results without the field show no start line.
* **Engine** (`Core.kt`): `ReentrantReadWriteLock` guards the session pointer. Short JNI calls go
  through `withSession { }` (read lock). `resetSession()` builds the new session off the lock
  (`Native.create()`, scheduler profile re-applied), swaps the pointer under the write lock and
  destroys the old session afterwards. Training start takes the write lock to set `training` and
  read the pointer, so a reset and a training start cannot interleave. `refreshStatus()` uses
  `tryLock()` and returns the last saved status during a swap, so the UI ticker never waits.
  New `schedulerJson()` and `benchCpu()` wrappers; `ScreensB.kt` uses them.
* Version 1.3.0, versionCode 9.

### 4. Files and components affected

`app/src/main/java/com/iqmax/ima/Auto.kt`, `Core.kt`, `ScreensA.kt`, `ScreensB.kt`,
`app/build.gradle.kts`, `README.md`, `docs/*`. No native source or library changes.

### 5. Why the implementation was appropriate

* The start is explicit, reproducible and recorded in the result, instead of an implicit side effect
  of the process state.
* Resetting by building a new session off the lock keeps the UI ticker responsive; the read/write
  lock prevents a destroyed pointer from being used while another thread holds it.
* Using the existing `Engine.loadCheckpoint` and `resetSession` keeps the native engine and the
  checkpoint format unchanged.

### 6. What tests or checks were performed

* `gradle --no-daemon assembleRelease`: BUILD SUCCESSFUL in 3m 24s. APK 11,582,736 bytes, SHA-256
  `a4f15686bd85cc445cf2ff1e0c2f5df9119a91c89cf53f8e41bd9817036c24fb`, versionCode 9, versionName
  1.3.0, `arm64-v8a` + `x86_64`, same certificate `ee3194a2…`.
* Installed over the v1.2.0 data on the API 37 emulator and ran three Quick runs in one process
  (details in `docs/TESTING.md`):
  1. Quick, fresh: `start: fresh weights`; loss EMA 18.529, next-token 12.012, top-1 1.6% — equal to
     the v1.1.0 fresh-process Quick baseline; 6/6 checks.
  2. Quick, continue: `start: continued from proto_1224_225802 (512 tokens trained before this run)`;
     loss EMA 18.757, next-token 12.069, top-1 1.4%, Engram hit 43.8%; checkpoint
     `proto_1224_230135`; the hint then showed 1,024 trained tokens (512 + 512); 6/6 checks.
  3. Quick, fresh again after the trained session: identical values to run 1 (EMA 18.529, next-token
     12.012, top-1 1.6%, 3.53 cycles, confidence 0.499); 6/6 checks. This shows the reset replaces a
     trained session with the same fresh weights.
* After the audit fixes (section 7) the final APK was rebuilt (`gradle assembleRelease` → BUILD
  SUCCESSFUL in 2m 53s; 11,583,648 bytes, SHA-256 `26a7ec0e…743b87`) and installed over the earlier
  data: Quick fresh and Quick continue gave the same values as above (checkpoints
  `proto_1224_232348` and `proto_1224_232712`, 6/6 checks), and a manual run (40 chunks, running at
  3 / 40) with Dashboard → Save checkpoint showed the toast `Save failed: A training run is active.
  Wait for it to end or stop it first.` while the run continued. Details in `docs/TESTING.md`.

### 7. Audit findings applied before the release

One audit pass on commit `331ecc9` found and these fixes were made before v1.3.0 was published:
* **Continue could load a checkpoint while a manual training run was active.** `AutoPrototype.run()`
  loaded the checkpoint before its `Engine.training` check, and `loadCheckpoint` ran under the
  shared native mutex while `trainSession` calls `runChunk` outside it (a data race on the model).
  The Dashboard Save checkpoint button had no training guard either. Fix: `Engine.loadCheckpoint`,
  `saveCheckpoint` and `generate` now run through `withModelIfIdle` (refuse with a JSON error while
  `training` is true; hold the read lock for the call so a training start, which needs the write
  lock, waits). `AutoPrototype.run()` checks `Engine.training` before choosing starting weights.
* **`resetSession()` returned only a Boolean** and Auto reported every failure as "engine is busy".
  Fix: it returns null on success or a reason (`a training run is active`; `the new session could
  not be created (not enough memory); the current session is unchanged`), and the run error shows it.
* **Duplicated latest-checkpoint rule.** Fix: `AutoPrototype.latestValidCheckpoint(ctx)` is used by
  Continue, the manual check and the Dashboard hint.
* **Per-tick checkpoint scan on the main thread** (`CheckpointStore.list` in `refreshAuto`). Fix: the
  hint is recomputed only when the run state, the saved detail or the checkpoint directory time
  changes.
* **Dead field** `continueFromCheckpoint` in the running result removed.
* **Doc wording**: README measured row now says "name time" (checkpoint-name timestamps) like
  TESTING; TESTING narrows the not-exercised note to the benchmark button (the Hardware screen
  scheduler section loads through `Engine.schedulerJson()` and was seen working).
* **Left as is** (judged not worth the churn now): splitting `Core.kt`/`ScreensA.kt`; a separate
  owner for the Dashboard hint text.

### 8. What remains unresolved

* Continue with no valid checkpoint and Continue with a vocabulary-lock mismatch are error paths in
  code but were not triggered on the emulator (no checkpoint was deleted to test them).
* Continue trains the selected budget again from the start of the same token stream; it is not a
  data-offset resume and did not lower the loss in the one check above.
* Continuing from a chosen checkpoint (not only the latest) and a run history list remain future
  work (`docs/PROJECT_STATUS.md` priorities).

---

## 2026-12-25 — v1.2.0: Standard run comparison, three samples best first, automatic checks, manual check, docs

### 1. What problem or opportunity was identified

The user asked for:
* one Standard-budget run (128 chunks) on the emulator with the automatic prototype, compared with
  the Quick run (sample text, mask, training details);
* all three prompt samples shown in the sample box, best one first;
* manual checking, while the automatic run stays hands-off;
* app improvements and an answer on whether future text is masked;
* "let it cook" (a full Standard run on the emulator).

The repository also had no `docs/` directory, so the development history lived only in the README.

### 2. What was investigated

* `Auto.kt` stored three sample candidates in prompt order and kept only the best (longest text) in
  the top-level fields; the Dashboard showed only that one.
* `prototype.json` v1.1.0 candidates had no mask/readability fields. Rendering them with the new
  code first showed a false "ids outside · readable chars: 0"; this was found on the emulator and
  fixed with an old-format branch (rank by text length, count readable chars from the text, note
  that the mask was not re-checked).
* `jni.cpp trainSession` reads up to `chunk+1` tokens, truncates a chunk at the first EOS (chunk
  never trains across documents) and advances by `toks.size()-1`. A Standard run (2,048-token span)
  crosses three EOS markers inserted every 512 tokens, so the run trained 2,004 tokens, not 2,048.
  The first version of the new training check expected exactly `chunks × chunkTokens` and failed
  (5/6 checks) — the Standard run exposed this.
* Causality: `Model::forwardBlock` attends to `startPos .. curPos` (`pos_-L .. pos_-1`), the 256
  summary slots come from learned parameters, `runChunk` calls `forwardToken(tokens[i])` and trains
  the next-token target `tokens[i+1]`; MTP targets `tokens[i+2..i+4]` are future tokens by design.
  Generation picks are masked to `[16, vocabSize)` and the MTP draft check uses the same mask.

### 3. What changes were implemented

* `Auto.kt`
  * `sample()` cleans each of the 3 candidates, counts readable letters/digits, records `inMask`
    (all ids inside `[maskMin, maskMax)`), sorts best first and saves `sampleCandidates` in that
    order; the top-level `sample`/`prompt` fields stay the best candidate for compatibility.
  * `buildChecks()` records 6 measured checks (data, vocabulary, training, checkpoint, mask,
    samples). The training check accepts EOS-truncated chunks: `tokens > 0 && tokens <= chunks ×
    chunkTokens`; the detail shows the real count and the maximum.
  * `start()` keeps the key numbers of the last finished `ready` run in `prevSummary`; the result
    stores them as `previous`.
  * `cardState()` returns `SampleRow`s (with `best` flag), `sampleSummary`, `CheckRow`s and a
    detail text that includes the budget, the real training-token count ("of max N, chunks stop at
    EOS") and the "vs previous run" line (next-token loss, loss EMA, top-1 accuracy, speed). Old
    v1.1.0 results use a compatibility path.
  * New `manualCheck(ctx, prompt, maxTokens=24)`: one masked completion with the current session,
    saved to `logs/manual_check.json`; returns prompt, text, tokens, ids, mask bounds, in-mask flag,
    readable count, boundary flag, ms and draft stats; refused while `AutoPrototype.running` or
    `Engine.training`.
* `ScreensA.kt`
  * Dashboard auto card: checks section (✓/✗ rows and "n / m passed"), sample box with all three
    rows (BEST / #2 / #3 chips, prompt, text, meta), sample summary line, manual check box
    (prompt field, "Check now" button, output text). Rebuilds rows only when their content changes.
  * Training tab: new "Causal training and masked generation" card; the generation probe now shows
    "all ids inside mask".
* Version bump to 1.2.0 (versionCode 8). No native source changes, so the prebuilt `.so` files from
  v1.1.0 stay valid.

### 4. Files and components affected

`app/src/main/java/com/iqmax/ima/Auto.kt`, `app/src/main/java/com/iqmax/ima/ScreensA.kt`,
`app/build.gradle.kts`, `README.md`, `docs/*` (new).

### 5. Why this implementation is appropriate

* Sorting candidates at save time keeps the JSON self-describing and lets the Dashboard stay a pure
  renderer.
* Storing `inMask` and `readable` per candidate makes the sample box evidence-based instead of
  inferring from truncated id lists.
* Checks are computed once at the end of a run from real files/values (checkpoint validity via
  `CheckpointStore`, token stream size, vocabulary hash, candidate ids) and saved with the result,
  so they survive restarts.
* The manual check reuses the same `Engine.generate` mask path as the automatic samples, so it
  cannot take a different code path. Refusing it during training avoids touching the model while
  `trainSession` holds it.
* The training check accepts EOS-truncated chunks because that is the native rule; requiring
  `chunks × chunkTokens` would report a correct run as failed.

### 6. Checks performed and results

* Build: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL (three builds; last two 2m46s and
  2m47s). Installed on the API 37 `x86_64` emulator (versionCode 8, versionName 1.2.0) over the
  v1.1.0 data.
* Old saved Quick result (v1.1.0) rendered with the fallback: BEST "First Citizen:\n"
  `mantlebegaccusationAEdiles` (4 tokens, mask [16, 11262), readable 26, boundary stop), #2 "The "
  `accusationAEdiles` (2 tokens, 17), #3 "All:\n" `AEdiles` (1 token, 7), note "saved by v1.1.0,
  mask not re-checked".
* Standard run (fresh process, 21:53:49–22:05:12): 128 chunks · 2,004 tokens of max 2,048 (chunks
  stop at EOS) · 3.05 tok/s · 5156 ms/chunk; loss EMA 18.837 (next-token 11.932, MTP 8.450, ACL
  scope 7.425, boundary 5.697, halt 0.892, ponder 0.602); top-1 1.8%, MTP top-1 0.0%, scope 1.0%,
  boundary 0.3%, Engram hit 13.1%; 2.70 cycles, flip rate 1.11e-03, Engram confidence 0.449;
  checkpoint `proto_1224_215348`. Comparison line: "vs previous Quick run (32 chunks): next-token
  loss −0.081 · loss EMA +0.309 · top-1 accuracy +0.2% · speed −0.42 tok/s".
* Quick baseline (v1.1.0, same native libs, config, seed): 32 chunks · 512 tokens · 3.47 tok/s ·
  4656 ms/chunk; loss EMA 18.529 (next 12.012, MTP 8.406, scope 5.957, boundary 5.244, halt 1.155,
  ponder 0.788); top-1 1.6%, scope 1.0%, boundary 1.0%, Engram 10.0%; 3.53 cycles, confidence
  0.499.
* Standard samples: BEST "All:\n" → `esarfold         unless` (24 tokens, mask [16, 11262), all ids
  inside, readable 14, boundary false); #2 "The " → `abhor Mercutio` (24 tokens, readable 13);
  #3 "First Citizen:\n" → `Mercutio` (24 tokens, readable 8). 3/3 prompts inside the mask, 3/3 with
  readable text.
* Checks: first Standard run 5/6 (training check failed, 2,004 vs expected 2,048 — bug found). After
  the fix and rebuild, a second Standard run (fresh process 22:17:11–22:28:14) reported 6/6 passed
  with the same deterministic loss/accuracy values: 128 chunks · 2,004 tokens of max 2,048 (chunks
  stop at EOS) · 3.17 tok/s · 4954 ms/chunk; loss EMA 18.837 (next-token 11.932, MTP 8.450, scope
  7.425, boundary 5.697, halt 0.892, ponder 0.602); top-1 1.8%, scope 1.0%, boundary 0.3%, Engram
  hit 13.1%, 2.70 cycles, Engram confidence 0.449; checkpoint `proto_1224_221711`; detail line
  `training: 128 chunks · 2,004 tokens of max 2,048 (chunks stop at EOS)`; comparison line `vs
  previous Standard run (128 chunks): next-token loss +0.000 · loss EMA +0.000 · top-1 accuracy
  +0.0% · speed +0.12 tok/s`; same samples text as run 1 (BEST `esarfold         unless`, #2
  `abhor Mercutio`, #3 `Mercutio`; all 24 tokens, all ids inside mask, boundary false).
* Manual check: while training: "Error: A training run is active. Wait for it to end, then check."
  On the READY Standard session with prompt "The ": completion `abhor Mercutio` (same as automatic
  sample #2 — greedy decoding is deterministic), 24 tokens,   first 16 ids all 48 (space byte token,
  followed by merge tokens), mask [16, 11262), all ids inside true, readable 13, boundary false,
  1300 ms, draft checks 24 accepted 0 (1280 ms on the final build after the check fix).
* Training tab: causal card visible; probe with "The quick brown fox": completion 8 spaces (ids
  48 × 8), vocab mask [16, 11262) (byte tokens + merges), all ids inside mask true, scope phrase,
  boundary paragraph, cycles 1, draft checks 8 accepted 0, stopped by boundary false, 1269 ms.
* Not checked: physical Redmi Note 7 Pro / arm64 runtime, Long budget, offline (no data) path.

### 7. What remains unresolved

* Physical-device checks (Redmi Note 7 Pro, arm64) and the Long budget remain open (listed in
  `docs/PROJECT_STATUS.md`).
* The in-app "vs previous run" line compares with the immediately previous finished run; after the
  second Standard run it compared Standard with Standard. The Standard-vs-Quick comparison was
  recorded from run 1 and is kept in `docs/TESTING.md`.

### 8. Audit findings and fixes (single audit pass)

The auditor reviewed commit `dc7345c` and exercised the app on the emulator. Findings and actions:

1. **Manual check on a fresh process used fresh random weights** while the card still showed the
   READY trained samples (the audit force-stopped the app, relaunched and pressed Check now: it
   returned `lazy`, 1 token). Fix: `manualCheck` reads `modelProcessedTokens`; when it is 0 it
   loads the latest valid checkpoint (`CheckpointStore.list`, `Engine.loadCheckpoint`) and records
   the session; the Dashboard shows `session: ...`. Verified on a fresh process: it loaded
   `proto_1224_221711` and returned `abhor Mercutio` (24 tokens, all ids inside mask) in 1054 ms.
2. **Manual check printed only the first 16 of 24 ids.** Fix: all returned ids are stored and shown
   (24 ids: 48 × 18, 4029, 48, 2941, 48).
3. **Masked completion logic was copied three times** (sample, manual check, probe). Fix: one
   `AutoPrototype.maskedCompletion` helper is used by all three; the probe still passes scope and
   domain, and its output was re-checked (8 tokens id 48, mask [16, 11262), all ids inside mask
   true, 1057 ms).
4. **`cardState` rebuilt strings on every 1.5 s tick.** Fix: the built `CardState` is cached
   against the saved result object.
5. **Release and documentation gaps**: the dist APK, Releases table row and v1.2.0 measured row were
   added in the release step (see `docs/TESTING.md` and README); CHANGELOG dates are marked UTC;
   the run #2 time in TESTING is worded as start time and READY-read time.

Not changed in this pass: splitting `ScreensA.kt`/`Core.kt` and trimming `docs/ARCHITECTURE.md`
(judged lower value for this release; listed in `docs/PROJECT_STATUS.md` priorities).

Final build after these fixes: `gradle --no-daemon assembleRelease` → BUILD SUCCESSFUL (3m04s),
`dist/IMA-Trainer-1.2.0.apk` 11,577,532 bytes, SHA-256
`0cfab60973afa5c5490960e1efa7ba6424ef40251009448a4b245d32767285ba`, versionCode 8, versionName
1.2.0, native code `arm64-v8a` + `x86_64`, same signing certificate
`ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`.

---

## 2026-12-24 — v1.1.0: readable prototype sample, more training details, new Dashboard

* Problem: automatic samples often picked token ids above the built vocabulary (nothing decoded).
* Investigation: generation used `argmax` over all 256,000 ids although the vocabulary built from
  1.1 MB has 11,262 tokens; ids ≥ vocabSize are untrained/unmapped, ids 0–15 are specials.
* Changes: native `Model::generate(prompt, hints, maxNewTokens, vocabMin, vocabMax)` with masked
  greedy pick; JNI and `Engine.generate` pass the mask; masked MTP draft check; probe uses the mask;
  prototype result stores all losses, accuracies, Engram stats, flip rate, ms/chunk and per-chunk
  curves; Dashboard card with state chip, progress bar, loss chart and sample box; Training tab
  Elapsed/ETA, total-loss EMA chart, histograms; native training errors map to `error` status.
* Files: `engine/src/model_infer.cpp`, `model.hpp`, `jni.cpp` (rebuilt both ABIs), `Native.kt`,
  `Core.kt`, `Auto.kt`, `ScreensA.kt`, `Ui.kt`, `TrainingService.kt`, `README.md`.
* Verified on emulator API 37 x86_64: Quick READY (32 chunks, 512 tokens, 3.47 tok/s, loss EMA
  18.529, next-token 12.012), sample `mantlebegaccusationAEdiles` from prompt "First Citizen:\n"
  with `mask [16, 11262)`, probe `tokens: 48` with `vocab mask: [16, 11262)`.
* Unresolved: arm64 not run on a phone; Standard/Long budgets not run in 1.1.0.

---

## 2026-12-24 — v1.0.5: raw-file reuse and Stop scoping

* Problem: the automatic prototype did not find raw files in `raw/<dataset>/` subfolders; its Stop
  button also stopped unrelated manual training runs.
* Changes: `findRaw` walks the raw tree; dataset label only for downloaded files; Stop stops only
  the automatic run; `AutoPrototype` records token stream and training state honestly.
* Verified: fresh state with only `raw/Trelis_tiny-shakespeare/input.txt` reused the raw file,
  built an 11,262-token vocabulary, trained and reported READY; with a manual run active the card
  Stop reported "No automatic run active" and the manual run went on to done.

---

## 2026-12-24 — v1.0.4: one-tap automatic prototype

* Opportunity: make the app useful from an empty install with one tap.
* Changes: `Auto.kt` pipeline (data → vocabulary → tokenize → train → checkpoint → sample),
  Dashboard card with Quick/Standard/Long spinner (32/128/512 chunks of 16 tokens), Start/Stop.
* Verified on the emulator: downloaded `Trelis/tiny-shakespeare/input.txt` (1,115,394 bytes), built
  an 11,262-token vocabulary, tokenized `auto_*.tokens` (480,812 tokens), trained 32 chunks,
  saved a checkpoint, reported READY.

---

## 2026-12-24 — v1.0.3: microSD token streams in usage and pickers; rescan throttle

* Problem: `.tokens` streams on the microSD card (SAF) were not counted in storage usage and not
  listed in experiment/training token pickers; token rescans ran too often.
* Changes: count SAF token streams; list them in pickers and run experiments on them; 5 s throttle.
* Verified on the emulator with a virtual SD card: Dashboard `tokenized 1.1 MB`; experiment 1 ran
  on the SD stream; tokenization wrote a new stream to `ima/tokenized/`.

---

## 2026-12-24 — v1.0.2: microSD storage via SAF; vocabulary build crash fix

* Problem: internal storage is small on the target phone; Android 10+ needs SAF for microSD.
  "Build vocabulary" crashed with `UninitializedPropertyAccessException` (`buildBtn`).
* Changes: SAF folder picker as storage target (`ima/raw_<dataset>/`, `ima/tokenized/`), download
  prompt, storage target display, `buildBtn` assignment.
* Verified on the emulator with a virtual SD card: download to the card with size check; vocabulary
  built from the card raw file; tokens written to the card; switching back to internal storage.

---

## 2026-12-24 — v1.0.1 and v1.0.0: first release and in-app updates

* v1.0.0: initial app publish (engine, tokenizer, screens, experiments, checkpoints, spec report,
  signed APK, README).
* v1.0.1: GitHub Releases update check with background download, size + SHA-256 verification,
  notification and installer flow. Verified with v1.0.0 → v1.0.1 on the emulator.
