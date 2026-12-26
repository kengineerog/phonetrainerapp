# IMA Trainer — Project Status

Updated: 2026-12-26 (v1.21.0).

## Build status

| Item | State |
|---|---|
| Source | `main` on `github.com/kengineerog/phonetrainerapp` |
| Current version | 1.21.0 (versionCode 34) |
| Release build | `./gradlew --no-daemon testDebugUnitTest assembleRelease` → BUILD SUCCESSFUL (Gradle 9.6, AGP 9.5, JDK 17); 59 host JVM tests (9 + 34 + 10 + 6), 0 failed in build 478 (testDebugUnitTest assembleRelease: 2m 53s, 0 warnings) |
| Native libraries | `arm64-v8a` and `x86_64` prebuilt `libima_engine.so` (unchanged since v1.1.0 through v1.19.1; rebuilt in v1.20.0 from `engine/` with NDK 28.2.13676358, CMake 3.31.6, `-DANDROID_PLATFORM=android-29 -DCMAKE_BUILD_TYPE=Release`: x86_64 11,224,584 B, arm64-v8a 12,085,200 B, 769 defined dynamic symbols, 21 `Native_*`) and `libima_tokenizer.so` (rebuilt from `tokenizer/src` in v1.10.0: formatted parallel encoder, progress callback, host tests; no native source changes in v1.2.0–v1.9.0, v1.11.0, v1.12.0, v1.13.0, v1.14.0, v1.15.0, v1.15.1 or v1.21.0) |
| APK | Signed with the release key (cert SHA-256 `ee3194a2471a1c0b80b4a37dfebd512a9b3ac41e5737a500d1ef62260dc40853`), size and SHA-256 in the README Releases table |
| Emulator check | Android emulator API 37, `x86_64`, 4 cores: v1.21.0 saved manual-check length/boundary choices across a tab switch and a relaunch, `Check now` 64 tokens with the boundary stop off, and a `Train more` continued Quick run (498 tokens, checks 7 / 7); Quick, Standard and Long budget runs, checks, samples, manual check, probe, fresh and continued prototype starts (latest valid and a chosen checkpoint), the Save-checkpoint-during-training guard, the Dashboard run history, the screen data after tab switches (Training, Vocabulary, Experiments, Hardware, Checkpoints, also on a fresh state after `pm clear`), the Dashboard report dialog (READY with and without a saved manual check, STOPPED, RUNNING, fresh no-result, Copy, Share), a fresh-state Quick run on v1.4.1, and the Checkpoints `Export .zip…` flow (picker, cancel, progress, result, archive checked with `unzip -t` and manifest SHA-256), and Checkpoints `Import .zip…` (duplicate name, junk archive, manifest mismatch, valid archive under a new name, engine Verify/load of the imported checkpoint), and activity-recreation handling of the picker flows (process killed while the picker was open: import valid archive and duplicate refusal, export, cancel, Vocabulary text import, Settings and Datasets storage-folder tree pickers, Training token import; font-scale relaunch keeps the tab) verified on v1.8.0 builds 38 and 39, and checkpoint job state across an activity relaunch on v1.9.0 builds 40 and 42 (import and export during a night-mode or font-scale relaunch: progress/result shown on the restored Checkpoints tab, a second job refused while the job runs; export archives passed `unzip -t`; Verify 512 steps / 512 tokens; build 42: tab switch kept the verify line and job results, an activity relaunch cleared only the verify line, the Export tap after the job opened the picker), and the parallel tokenizer on v1.10.0 builds 43 and 44 (internal raw `input.txt` 1.1 MB → 479,873 text tokens + 939 markers = 480,812 ids, 1.8 MB, `parallel, 4 threads, 1443 ms` on build 43 and `1311 ms` on build 44, new stream selected in the picker; build 44: 3.2 MB raw `big_shakespeare.txt` (3 × `input.txt`) → 1,439,619 text tokens + 2,813 markers = 1,442,432 ids, 5.5 MB, `parallel, 4 threads, 3344 ms`; 4-chunk training runs on the new streams saved valid checkpoints `RUN_1225_091941` (build 43) and `RUN_1225_094709` (build 44), 64 steps / 64 tokens, both deleted), and the dataset config/split feature on v1.11.0 builds 452 and 453 (tiny-shakespeare: card `Configs (1): default` / `Splits (2): train, test`, file rows `test.csv · default/test`, `train.csv · default/train`, `input.txt · default/?`, non-data files with no tag on build 453, `test.csv` download → manifest `[default/test]`, old `input.txt` entry `[config/split unknown]`; wikipedia: `Configs (323)`, `Splits (1): train`, file rows `20231101.xx/train-…parquet · 20231101.xx/train`; dolma: `Configs: not reported by Hugging Face metadata`, `Splits: not reported by Hugging Face metadata`), and the Dashboard prototype choices on v1.12.0 builds 454 and 455 (first build after the upgrade kept the old defaults; a fresh Quick run finished READY with 6/6 checks and saved `proto_1225_110754`; `Standard` + `Start: continue from a checkpoint` + chosen checkpoint `proto_1225_034336` stayed after a tab switch, a force-stop + relaunch and font-scale activity recreations; deleting the chosen checkpoint fell back to `Latest valid: proto_1225_110754` and the fallback survived a relaunch; `Start: fresh weights` survived a relaunch; on build 455 the restored choice drove a Quick continued run from `proto_1225_110754`: READY, `start: continued from proto_1225_110754 (512 tokens trained before this run)`, checkpoint `proto_1225_114052`, 6/6 checks, run history 4 runs; the new checkpoint in the list did not replace the chosen one; the v1.13.0 split build 458 (after the review pass; build 457 was the first split build) installed over that data and all eight tabs opened: Dashboard restored the saved choices and the continued READY result, Datasets inspect of `Trelis/tiny-shakespeare` showed `Configs (1): default` / `Splits (2): train, test` and tagged rows, Vocabulary, Training, Hardware CPU topology, Experiments description and token list, Checkpoints listed both valid checkpoints, Settings showed `Installed: v1.13.0 … (latest release: v1.12.0)`); the v1.14.0 builds 459–462 installed over that data, Settings showed `Installed: v1.14.0 … (latest release: v1.13.0)`, and five Quick runs showed the unseen-token line and the `unseen` check (7 / 7 passed): continue `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)` (builds 459, 460, 461, 462), fresh `11.953 (17.24 bits/token)`, and `vs previous … unseen NLL +0.391` (build 460) / `+0.000` (builds 461 and 462), and build 464 (v1.15.0 split) restored the saved choices and READY result, showed the report dialog (`app: 1.15.0 (versionCode 23)`, checks 7 / 7, history 9 runs), Settings `Up to date: v1.15.0 (latest release: v1.14.0)`, a continued Quick run (`proto_1225_140008`, unseen 12.344, checks 7 / 7, history 10 runs) and a manual check printed in the report; build 465 (v1.15.1) installed over build 464 showed the same checks 7 / 7, history 6 runs, report (`app: 1.15.1 (versionCode 24)`, 10 runs, last manual check) and Settings `Up to date: v1.15.1 (latest release: v1.15.0)` with 0 compiler warnings in the build log, and the token-stream identity binding on v1.19.0 build 472: existing checkpoints showed `stream: not recorded`; a continued run from the unbound `proto_1225_144823` finished READY (148 s, `starts at token 1,024`, 499 tokens, unseen 12.348, checks 7 / 7, checkpoint `proto_1225_174356` = `stream: input.txt_82186.tokens · 9a079d600eb3… · 480,812 tokens`); a continued run from the bound `Latest valid: proto_1225_174356` finished READY (144 s, `starts at token 1,523`, 497 tokens, unseen 11.982, checks 7 / 7, checkpoint `proto_1225_174926`, same stream line); the manual save `manual_1225_180227` carried the same stream and was deleted again; after tokenizing `test.csv` (`test.csv_95402.tokens`), Continue from `proto_1225_174926` was refused after 5 s with the message naming both streams (`… was trained on the token stream input.txt_82186.tokens (fingerprint 9a079d600eb3…); the selected token stream test.csv_95402.tokens is a different stream (fingerprint fb0efecebfaf…) …`), no training and no new checkpoint; no app FATAL (see `docs/TESTING.md` §v1.19.0). v1.19.1 (builds 473/474): the AVD had no SD card during that pass, so a SAF folder on primary storage (`Documents/ima_saf`) was used; tokenized `test.csv` to SAF (`test.csv_63105.tokens`, 52,347 tokens, 12-hex fingerprint `fb0efecebfaf…` equal to the v1.19.0 fingerprint of internal `test.csv_95402.tokens`; the full internal hash was not read); mismatch refused on the SAF stream (6 s); continued Quick runs on the SAF stream READY 147 s from unbound `proto_1225_144823` (checkpoint `proto_1225_182647`) and 152 s from bound `proto_1225_182647` (497 tokens, unseen NLL 12.151, checks 7 / 7, report `token stream: test.csv_63105.tokens (52,347 tokens, SAF folder)`, checkpoint `proto_1225_183855`); hint has the different-stream clause for a bound checkpoint and omits it for the chosen unbound one; export of `PROTO_1225_183855` (9 files with `stream.json`), import as `proto_imp_test` (same stream line, Verify `manifest + blobs verified, loaded`), deleted again (see `docs/TESTING.md` §v1.19.1); then with a virtual SD card (`ima_sd` on `SDCARD`, Settings `microSD (SDCARD)`): tokenized `test.csv` to the card (`test.csv_9331.tokens`, same full SHA-256 as `test.csv_63105.tokens`), continued Quick run from the bound `proto_1225_183855` on the SD stream (same bytes, other name) READY 139 s (report `token stream: test.csv_9331.tokens (52,347 tokens, microSD)`, checkpoint `proto_1225_191506`), manual save after loading unbound `proto_1225_144823` (`MANUAL_1225_192056`, `stream: not recorded`, hint without the clause, deleted again), fresh-weights Quick run READY 156 s (checkpoint `proto_1225_192310`), and the card files, persisted SAF permission and target survived a cold reboot (see `docs/TESTING.md` "v1.19.1 post-release verification"); v1.20.0 (builds 476/477): manual check Length 24/64/128 with Stop at ACL boundary on/off (12 tokens with the stop on; 24/64/128 tokens with it off), fresh-weight Quick run READY 171 s, checkpoint proto_1225_201839, checks 7 / 7, longer sample 64 tokens (ACL boundary hit after 16 tokens), updater Up to date: v1.20.0 (see `docs/TESTING.md` §v1.20.0) |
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
  checkpoint change); the detail line `unseen: NLL 12.344 (17.81
  bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)` shows
  the held-out NLL next to the uniform-guess value, the `unseen` check is added when tokens were
  scored, the run history stores `eval`, and the vs-previous line adds `unseen NLL` when both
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
  2,048), Long 512 chunks (about 8,192). Loss stays high and sample text is short gibberish, not a
  trained model; the boundary-stopped samples end after a few tokens by design of the ACL
  controller, and the longer sample (also gibberish at these budgets) shows the output beyond
  that boundary. Full 256B-token pretraining cannot finish on a phone.
* Held-out evaluation scores 8 chunks × 16 tokens (up to 128 stream tokens) right after the trained
  part, without cutting chunks at EOS; on the measured Quick runs the unseen NLL was 11.764–12.344
  against the uniform reference 12.453, so the model is still near chance. Results saved before
  v1.14.0 have no unseen line or `unseen` check and show `eval –` in the history.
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
* The token stream, raw source and experiment file selections kept across tab switches live in
  memory only; a new app process starts from the first item. If a selected file disappears, the
  selector falls back to the previous position (clamped).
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
  the picker on top). In-memory screen state is rebuilt fresh (inspected dataset and selected
  files, chosen token stream or raw source), and the Datasets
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
  are not a like-for-like comparison (v1.21.0: 12.326 vs 11.833 on another window).

## Current development priorities

1. Verify the release build on a physical Redmi Note 7 Pro (arm64): automatic prototype, SAF
   microSD storage, foreground service, scheduler, timings.
2. Improve prototype sample quality further: the loss stays near the uniform-guess value at these
   small budgets and the text is not fluent. v1.21.0 makes repeated continuation one tap (`Train
   more`), and the first measured continuation did not lower the loss materially: a Quick
   continuation from `proto_1225_201839` (512 tokens) trained 498 more tokens (1,010 processed)
   and gave next-token 11.997 (vs 11.997, −0.001), loss EMA 18.652 (+0.036), top-1 1.2% (vs 3.3%,
   −2.1%), speed 3.28 tok/s (−0.12); its unseen NLL 12.326 was on the next 128-token window (uniform
   reference 12.453), not the previous window (11.833). The next lever is the training signal
   and the model: learning-rate or optimizer schedule, weight-update rule, or vocabulary and
   architecture choices that lower the loss at the same token count, not more display options
   or more passes over the same small budget. Smaller follow-up: the automatic longer sample
   uses the best prompt only (other prompts: use the manual check).
3. Train the remaining declared tensors or remove them from the learned count with a documented
   decision (spec change must be explicit).
4. Cover the last two checkpoint/stream edge cases with an instrumentation test or a debuggable
   test build, because app storage is private on the release build: a corrupted or oversized
   `stream.json` (ignored → checkpoint treated as unbound) and an unreadable selected stream
   (identity null → accepted), checked through the Checkpoints card and Continue. Then move to
   priority 3 (declared tensors) or back to priority 2 (lower loss at small budgets).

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
