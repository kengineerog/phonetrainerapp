# IMA Trainer — Feature Inventory

Status keys: **Implemented** (works and was checked), **Experimental** (works but is a research path
or has limited scope), **Partial** (some parts missing or not wired), **Planned** (not built),
**Unavailable** (cannot be done in this app/environment).

## Model and engine

| Feature | Status | Notes |
|---|---|---|
| Exact 256,000,000-parameter spec | Implemented | Runtime validation; 190 tensors; 32,000,000 packed bytes; shown on Dashboard |
| 1-bit weights, optimizer momentum and KV cache | Implemented | Persistent state is 1 bit per element; FP only in transient arithmetic |
| Recurrent-depth blocks with learned halting controller | Implemented | 2 initial + 3 shared recurrent + 2 final blocks; 1–4 cycles; halt controller row 0 trained, rows 1–3 not trained |
| Causal local attention (2,048-token window) + 256 summary slots | Implemented | Past/current positions only; summary slots are learned parameters |
| Engram memory (64M: hashed n-grams 48M + associative 16M) | Implemented | Two hash functions per order, collision fingerprints, associative key/value slots |
| Multi-token prediction heads MTP-1..3 | Implemented (auxiliary) | Sampled-softmax training objective; draft check during generation |
| ACL scope and boundary controllers | Implemented | Scope-conditioned adapters; boundary stop during generation; labels derived from token stream structure |
| IMA-Diode / IMA-PBF / IMA-SGDAT optimizers | Implemented (experimental) | Own 1-bit algorithms; selected in Training or experiment 12; not claimed equal to published methods |
| Training loop with pause/stop, checkpoints, live status JSON | Implemented | jni `trainSession`; chunk stops at EOS; status updated per chunk |
| Chunk EOS truncation | Implemented | A chunk never trains across independent documents; trained tokens can be below `chunks × chunkTokens` |
| Binary checkpoints with SHA-256 manifest and verified load | Implemented | `weights.bin` 32,000,000 bytes, `optimizer.bin`, `kv.bin`, `engram_index.bin`, `optimizer_meta.bin`, `state.json`, `manifest.sha256` |
| Vocabulary-masked generation `[16, vocabSize)` | Implemented | Greedy pick and MTP draft check use the same mask; specials and ids above the vocabulary are never picked |
| ACL boundary stop and MTP draft agreement in generation | Implemented | Reported as `stoppedByBoundary`, `draftChecks`, `acceptedDrafts` |
| Transient FP KV reference (experiment 11) | Experimental | Last 128 positions, never persisted |
| OpenCL GPU compute | Experimental | Runtime probe and synthetic binary-matvec kernel experiment; training and inference run on the CPU backend |
| Vulkan compute | Unavailable (probe only) | Probe reports availability; no compute backend in v1 |
| Several declared tensors trained | Partial | `ctrl.w_value`, `ctrl.b_value`, memory summary/bridge/Engram-gate projections (`mem.*`), ACL adapter routers, summary slots, head gate, attention sink, cycle/scope/domain/boundary embeddings, byte embeddings and char-class projection (~3.6M parameters) are initialized and fixed (see README limits) |
| Full 256B-token pretraining on a phone | Unavailable | Needs far more compute; Settings computes the real time estimate from measured tok/s |

## Tokenizer

| Feature | Status | Notes |
|---|---|---|
| Byte-level BPE trainer up to 256,000 tokens | Implemented | Stops and reports when the corpus is exhausted (11,262 tokens from Tiny Shakespeare 1.1 MB) |
| `IMAVOCAB1` vocabulary file with SHA-256 lock hash | Implemented | Hash shown in UI and stored as `vocab.lock` sidecar in checkpoints |
| Streaming tokenization to int32 LE `.tokens` | Implemented | 256 KiB buffers, whitespace split-safe, `<bos>`, `<eos>` every 512 ids, `<|code|>`/`<|/code|>` for code domain |
| Token count / roundtrip / fragmentation info | Implemented | Vocabulary screen |
| MicroSD raw sources for vocabulary training | Implemented | Copies at most the sample budget to app cache, then deletes it |
| Parallel file encoding (`nativeEncodeFile`) | Implemented | Training "Tokenize raw file…" for an internal raw file with internal storage, and the Automatic prototype tokenize step for an internal raw file; up to 4 threads; same stream layout (`<bos>`, `<eos>` every 512 text tokens, code markers); progress after each encoded 1 MiB piece (returned in batches of up to the thread count); a SAF/microSD raw input or microSD token output stays on the single-thread streaming encoder |

## Android app

| Feature | Status | Notes |
|---|---|---|
| Dashboard with live session metrics | Implemented | State, chunks, tokens, losses, accuracies, depth, flip rate, memory, storage, spec |
| One-tap automatic prototype (Quick / Standard / Long) | Implemented | Data → vocabulary → tokenize → set starting weights → train → checkpoint → 3 samples → unseen-token evaluation → automatic checks → saved result |
| Prototype start mode (fresh weights / continue from a checkpoint) | Implemented | Fresh: session reset to the same deterministic weights every run; Continue: `Latest valid` or a chosen valid checkpoint selected from a spinner (name · trained tokens), loaded first, then the budget trains again from the start of the token stream; missing/invalid chosen checkpoint and vocabulary-lock mismatch refused; recorded as `start:` in the result and in the run history; the budget, start mode and Continue checkpoint choice are saved in the app settings and survive a tab switch, an activity recreation and a new app process; a chosen checkpoint that no longer exists falls back to `Latest valid` (verified on the emulator, builds 454 and 455, including a continued run from the restored chosen checkpoint) |
| Automatic checks (data, vocabulary, training, checkpoint, unseen, mask, samples) | Implemented | Real value/file checks; shown with ✓/✗ and a passed count; "training" accepts EOS-truncated chunks; "unseen" is shown only when the held-out evaluation produced tokens |
| Held-out evaluation on unseen tokens | Implemented (emulator verified) | After training, `Engine.evaluateFile`/`evaluateUri` scores the trained session (forward pass only: no weight, optimizer or checkpoint change) on the next 8 chunks × 16 tokens of the same stream after the tokens training consumed (start token = trained tokens). The result stores `evalNll`, `evalTokens`, `evalChunks`, `evalStartToken`, `evalMs`, `evalUniformNll` (ln 256,000 = 12.453, the uniform-guess cross-entropy over the 256,000 output ids) or `evalError` when no tokens remain or the evaluator fails; shown as the `unseen:` line of the card detail, as the `unseen` check, in the report and as `eval` in the run history; the "vs previous run" line adds `unseen NLL` when both runs have it. Verified on builds 459–462 (five Quick runs; final build 462): continue runs `unseen: NLL 12.344 (17.81 bits/token) on 128 tokens after the trained part · uniform reference 12.453 (ln 256,000)`, fresh run `unseen: NLL 11.953 (17.24 bits/token) on 128 tokens`, checks `7 / 7 passed`, history `eval 12.344` / `eval 11.953` (older runs `eval –`), report `app: 1.14.0 (versionCode 22)` with `AUTOMATIC CHECKS (7 / 7 passed)` and `✓ unseen: …`, `vs previous` delta `unseen NLL +0.391` (build 460) / `+0.000` (builds 461 and 462). Not exercised: evaluation of an SAF/microSD stream, a stream that ends at the trained part (`evalError` path), an evaluator failure |
| Three sample completions, best first | Implemented | Prompt, text, token count, mask range, all-ids-inside flag, readable chars, boundary stop; best = most letters/digits, then longest text |
| Manual check (typed prompt, masked completion) | Implemented | Dashboard → Manual check; uses the current session (loads the latest valid checkpoint when the session has no trained tokens); saved to `logs/manual_check.json`; refused during training; does not change the automatic result |
| Report (view, copy, share) | Implemented | Dashboard → `Report (view, copy, share)`: dialog with a selectable plain-text report of app/device, engine model spec (same formatter as the spec card), saved result with automatic checks and samples, last manual check and every saved run in the history (up to 12); running prints the live step and progress, stopped/interrupted/error print the card detail; with no saved result the report says so; Copy to clipboard, Share as text; only saved or measured values |
| "vs previous run" comparison line | Implemented | Next-token loss, loss EMA, top-1 accuracy and speed deltas against the last finished ready run |
| Run history list on the Dashboard card | Implemented | Last 12 finished ready runs in `logs/prototype_history.json` (finish time, budget, start mode, tokens, loss EMA, next-token, top-1, tok/s, checkpoint); last 6 shown; seeded from the saved result on first use |
| Result saved across restarts, old-result compatibility | Implemented | `logs/prototype.json`; v1.1.0 results render with longest-text ranking and a "mask not re-checked" note |
| Training tab live metrics, ETA, loss EMA chart, next-token chart, depth/scope histograms | Implemented | Plus causal-training and masked-generation explanation card |
| Training-tab generation probe | Implemented | Prompt, scope/domain, max tokens; shows completion, ids, mask, all-ids-inside flag, boundary/cycles, draft stats, time |
| Training configuration switches and manual runs | Implemented | Optimizer, chunk size, max chunks, checkpoint interval, recurrent/adaptive/Engram/MTP/ACL/binary-KV switches |
| Foreground training service with notification actions | Implemented | Notification shows chunks, loss, next-token loss, ETA; pause/resume/stop |
| Datasets: HF search, metadata, tree, shard download | Implemented | Inspect-only until download; size + SHA-256 verification (LFS oid), resumable `.part`, dedup, manifest with config/split per entry (from the dataset card globs and served splits; unknown parts stay empty) |
| microSD storage via SAF | Implemented (emulator verified) | Raw files and `.tokens` on the picked tree; internal fallback; permission-loss error path exists; not tested on a physical phone |
| Vocabulary screen | Implemented | Build from internal or microSD raw source, progress, freeze, lock hash, roundtrip, export |
| 12 controlled experiments | Implemented (experiments 1–6, 8–12); 7 not run in-app | Fresh deterministic session per arm; results in `logs/results.json`; small budgets |
| Checkpoints screen | Implemented | List, size, validity, state summary, NLL, vocab lock, verify/load/delete, export .zip |
| Checkpoint export (.zip via SAF) | Implemented (emulator verified) | Valid checkpoints → `Export .zip…` → document picker (`ima_ckpt_<name>.zip`); stored entries under folder `<name>/` with the manifest inside; progress and result in the status line, kept in the process-wide `CheckpointJobs` object so a recreated activity still shows them and refuses a second export while one runs; directory listing re-checked before `ok`; on failure the app asks the provider to delete the partial document and says whether that succeeded; invalid checkpoint refused before the picker; a name that already exists → picker creates `… (1).zip` (emulator). Not exercised: invalid-checkpoint guard, write failure, checkpoint changed during export, checkpoint vanished while the save picker was open (handled by `failExport`, which deletes the empty document) |
| Checkpoint import (.zip via SAF) | Implemented (emulator verified) | Actions card → `Import .zip…` → document picker (`application/zip`); streaming extraction into hidden `.import_<millis>` folder; only `<name>/<file>` entries (≤ 32 files, ≤ 256 MB, manifest ≤ 64 KB); `verifyManifest` enforces the engine's load contract (exact `<hash>  <name>` lines, SHA-256 of every listed file, blob sizes 32,000,000 / 32,000,000 / 3,096,576 / 125,008 (`IMAEIDX1`) / 768, non-empty `state.json`); existing name refused as soon as the top folder is read; temp folder removed on failure; status line `import: …`, job state kept in the process-wide `CheckpointJobs` object (a recreated activity still shows progress/result and refuses a second import while one runs). Verified on build 37: partial archive, one-space manifest, short `weights.bin`, hash mismatch, duplicate name (7 s), valid deflated archive under a new name (`imp_test_1225`, 15,958 ms), engine Verify/load (512 steps / 512 tokens), Delete. Verified on build 40: import and export during an activity relaunch (night-mode and font-scale changes) showed the result on the restored Checkpoints tab, a second import/export during the job opened no picker, and the Import tap opened the picker again after the import job (export after a job and the tab-switch case checked in the review pass). Not exercised: path traversal, duplicate or truncated entries, non-zip file, picker cancel, magic mismatch, manifest > 64 KB, progress text in dumps, process death during a worker |
| Hardware screen | Implemented | CPU topology, scheduler profiles, matvec benchmark, GPU probe, telemetry |
| Settings | Implemented | Storage folder (SAF), Hugging Face token, scheduler, storage budgets, app updates |
| In-app updates from GitHub Releases | Implemented | Check on start / Check now; auto-download; size + SHA-256 digest verification; installer flow |
| App theme and reusable UI components | Implemented | Dark theme, mint accents, chips, progress bar, line charts with grid, bar histograms |
| Screen data restored after tab switches | Implemented | A tab switch rebuilds a screen; Training token streams, Vocabulary raw sources, Experiments file pickers and description, Hardware GPU probe and last benchmark refill from disk or the screen cache; chosen files stay selected while they exist; Checkpoints cards redraw only when a checkpoint changed |
| Picker results and current tab after activity recreation | Implemented (emulator verified) | The pending picker request (code, tab, action from `PickAction`, arg) and the current tab are saved in the activity instance state; `onCreate` restores the tab (a saved tab wins over the `open_tab` extra) and `onActivityResult` routes the URI to `Screen.onPick` (cancel passes `uri = null`); busy flags are set by the runners; unknown actions toast `Unknown picker action: …`. Verified on build 38 + build 39: process killed while the picker was open → import (valid archive and duplicate refusal), export archive, cancel, Vocabulary text import, Settings and Datasets storage-folder tree pickers, and Training token import all arrived on the restored tab; in-process font-scale relaunch stayed on Settings; in-process cancel/duplicate/export/Verify unchanged. Verified on build 40: an activity relaunched during a running import or export (night-mode and font-scale changes) still showed the job's progress/result on the restored Checkpoints tab and refused a second job until the job ended. Not exercised: Datasets download-dialog folder picker and its download continuation after a recreation, export when the checkpoint vanished while the picker was open, process death during an import/export worker, `always_finish_activities` (did not trigger recreation on this emulator image) |
| Background update checks while app is closed | Planned | Only at app start or manual check |
| Manifest config/split names | Implemented (emulator verified) | `fetchMeta` adds `configs`, `splits` and the card's `configFiles` globs (datasets-server splits list + card); `ConfigSplitIndex` (ConfigSplit.kt, 9 host JVM tests) resolves a file path to config/split: most specific card glob, else for data-file names the split from the file-name prefix or a split folder, the config from a folder or the single config; a part the rules do not identify stays empty (`?`); globs support `*`, `**`, `?` only; dataset card shows `Configs (N)` / `Splits (N)` or `not reported by Hugging Face metadata`; file rows show `· config/split`; the manifest entry stores `config` and `split` and the Transfer status shows `[config/split]` (`config/split unknown` for old entries). Verified on the emulator (build 453): `Trelis/tiny-shakespeare` (`Configs (1): default`, `Splits (2): train, test`; `test.csv · default/test`, `train.csv · default/train`, `input.txt · default/?`, non-data files `.gitignore`/`download.py`/`README.md`/`LICENSE`/`create_dataset.py`/`.gitattributes` with no tag), download of `test.csv` → manifest `[default/test]`, old `input.txt` entry → `[config/split unknown]`; `wikimedia/wikipedia` (`Configs (323): 20231101.ab, … (+319 more)`, `Splits (1): train`; files `20231101.xx/train-00000-of-00001.parquet · 20231101.xx/train`); `allenai/dolma` (datasets-server HTTP 501 → `Configs: not reported by Hugging Face metadata`, `Splits: not reported …`). Not exercised: SAF/microSD download with config/split, the Automatic prototype's fresh-state download, path matching for other datasets |
| Physical Redmi Note 7 Pro verification | Unavailable here | No phone attached; emulator API 37 x86_64 used; arm64 libs are built from the same source but not run |

## Documentation

| Document | Status |
|---|---|
| `README.md` (overview, spec, build, releases, measurements, limits) | Maintained |
| `docs/ARCHITECTURE.md` | Maintained |
| `docs/FEATURES.md` | Maintained |
| `docs/PROJECT_STATUS.md` | Maintained |
| `docs/CHANGELOG.md` | Maintained |
| `docs/DEVELOPMENT_LOG.md` | Maintained |
| `docs/TESTING.md` | Maintained |
