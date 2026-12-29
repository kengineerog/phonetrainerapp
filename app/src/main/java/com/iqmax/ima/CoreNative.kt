package com.iqmax.ima

/**
 * JNI bridge to the Rust core library (libima_core.so, crate `appcore/`). Since v1.35.0 the
 * Hardware-tab System checks texts and numbers are computed by the Rust core; SystemChecks is
 * a thin wrapper over these functions. A `Check` crosses as `String[5]`: title, chip, detail,
 * percent (decimal text), level (ordinal text).
 *
 * Since v1.36.0 (migration step 2) the core also does the file SHA-256 work (`sha256File`,
 * `sha256Fd`: result `String[3]` = hex, bytes, error) and the checkpoint manifest check
 * (`verifyManifest`: empty text = valid, else the message for the user).
 *
 * Since v1.37.0 (migration step 3a; flat row layout v1.37.1) the core also parses Hugging Face tree
 * API pages: `parseTree` (flat `String[]`, 4 fields per row: path, size, sha256, lfs) and
 * `firstFile`. Since v1.38.0 (step 3b) it parses the catalogue search response (`searchRows`,
 * flat `String[]`, 3 fields per row) and the dataset metadata (`metaFields`, flat `String[]`
 * since v1.41.0, step 4a; JSON text before that).
 * Since v1.39.0 (step 3c) it reads and writes the saved Datasets-tab JSON (`results*`,
 * `summary*`, `metaSaved*`). Since v1.40.0 (step 3d) it reads and writes the five saved screen
 * forms (`datasetsForm*`, `trainingForm*`, `trainingConfigJson`, `trainingExtras*`,
 * `vocabularyForm*`, `experimentForm*`; `appcore/src/forms.rs`). Since v1.42.0 (step 4b) it
 * builds the Datasets-tab download status lines (`download*`; `appcore/src/download.rs`).
 * Since v1.43.0 (step 4c) it resolves the dataset config and split of a repository file path
 * (`configSplit*`; `appcore/src/configsplit.rs`). Since v1.44.0 (step 4d) it restores the
 * spinner index after a list rebuild or a Rescan (`restoreIndex`; `appcore/src/restoreindex.rs`).
 * Since v1.45.0 (step 4e) it parses and writes the prototype checkpoint's token-stream sidecar
 * `stream.json` (`streamIdentityParse`, `streamIdentityJson`; `appcore/src/streamidentity.rs`).
 * Since v1.45.1 the shared org.json 20240303-compatible field readers are one crate module
 * (`appcore/src/jsonfields.rs`); the JNI surface is unchanged (54 functions).
 * Since v1.49.6 (step 4g) the update version comparison (`versionNewer`, the `Updates.isNewer`
 * rule) and the Datasets network-error text (`netError`, the message rule of `NetError.text`)
 * are built in the core (`appcore/src/netupdate.rs`; the JNI surface is 56 functions).
 * Since v1.49.8 (step 4h) the run-history JSON of the automatic prototype is built in the core
 * (`historyEntry`, `historyAppend`, `historySeed`; `appcore/src/protohistory.rs`; the JNI
 * surface is 59 functions).
 * Since v1.49.10 (step 4i) the mask and evaluation rules of the automatic prototype are built
 * in the core (`eval*`; `appcore/src/protoeval.rs`); since v1.49.11 (step 4i audit follow-up)
 * `evalReference` gets the value as a JNI `double` and the label as a string.
 * Since v1.49.12 (step 4j) the rate, budget and label texts of the automatic prototype are
 * built in the core too (`proto*`, `evalArmMaskNote`; `protoformat.rs`); since v1.49.13
 * (step 4k) the stream choice and refusal texts too (`protostream.rs`); since v1.49.14
 * (step 4l) the report text helpers of `PrototypeReport`, `PrototypeCard` and
 * `PrototypeHistoryText` too (`protoreport.rs`; 104 functions); since v1.49.41 the run-history
 * CSV text (`protohistory.rs`; 105 functions); since v1.49.43 the run-history CSV import
 * (`protohistory.rs`; 106 functions).
 *
 * On Android the library is loaded from the APK (`System.loadLibrary`). Host JVM unit tests
 * load the host build of the same library through the `ima.core.dir` system property that the
 * Gradle test task sets (the `buildCoreHost` task runs `cargo build --release --lib`).
 */
object CoreNative {
    init {
        try {
            System.loadLibrary("ima_core")
        } catch (e: UnsatisfiedLinkError) {
            val dir = System.getProperty("ima.core.dir")
            val f = if (dir != null) java.io.File(dir, System.mapLibraryName("ima_core")) else null
            if (f != null && f.isFile) System.load(f.absolutePath) else throw e
        }
    }

    external fun nativeVersion(): String
    external fun nativePercentOf(done: Long, total: Long): Int
    external fun nativeBar(percent: Int): Int
    external fun nativeMaskToken(token: String): String
    external fun nativeGated(gated: String): Boolean
    external fun nativeGatedNote(gated: String): String
    external fun nativeStorage(label: String, saf: Boolean, removable: Boolean, ok: Boolean, freeKnown: Boolean,
                              freeBytes: Long, totalBytes: Long, dsFiles: Int, dsBytes: Long, appFiles: Int, appBytes: Long): Array<String>
    external fun nativeDataset(id: String, verifiedFiles: Int, verifiedBytes: Long, totalFiles: Int, totalBytes: Long, gated: String): Array<String>
    external fun nativeToken(token: String, gatedId: String, gated: String): Array<String>
    external fun nativeTokenTesting(detail: String): String
    external fun nativeWithResult(title: String, chip: String, detail: String, percent: Int, level: Int, status: Int, text: String): Array<String>
    external fun nativeGpuNoData(title: String): Array<String>
    external fun nativeVulkan(loader: Boolean, devices: Int, deviceName: String, computeBackend: Boolean): Array<String>
    external fun nativeOpencl(loader: Boolean, device: Boolean, deviceName: String, kernelBuild: Boolean, kernelCorrect: Boolean, matvecMs: Double): Array<String>
    external fun nativeCpu(pct: Int, maxTempC: Double): Array<String>
    external fun nativeRam(totalKB: Long, availKB: Long): Array<String>
    external fun nativeSha256File(path: String): Array<String>
    external fun nativeSha256Fd(fd: Int): Array<String>
    external fun nativeVerifyManifest(dir: String, manifest: String): String
    external fun nativeParseTree(body: String): Array<String>
    external fun nativeFirstFile(body: String): String
    external fun nativeSearchRows(body: String): Array<String>
    external fun nativeMetaFields(id: String, body: String, splitsBody: String): Array<String>?

    /** Version text of the loaded Rust core, e.g. `ima_core 0.17.0 (Rust)`. */
    fun version(): String = nativeVersion()

    /** SHA-256 of a file or an open file descriptor: hex text, bytes read, error (empty = ok). */
    data class FileHash(val sha256: String, val bytes: Long, val error: String) {
        val ok: Boolean get() = error.isEmpty()
    }

    /** Fail-safe parse of the `String[3]` hash result (a broken result becomes an error, never a hash). */
    private fun fileHash(a: Array<String>?): FileHash = runCatching {
        FileHash(a!![0], a[1].toLongOrNull() ?: 0L, a[2])
    }.getOrElse { FileHash("", 0L, it.message ?: "bad hash result") }

    /** SHA-256 of the file at [path], computed by the Rust core. */
    fun sha256File(path: String): FileHash = fileHash(nativeSha256File(path))

    /** SHA-256 of the open descriptor [fd], computed by the Rust core; the core closes [fd]. */
    fun sha256Fd(fd: Int): FileHash = fileHash(nativeSha256Fd(fd))

    /**
     * Checks a checkpoint manifest text against the files in [dir]: empty text = valid, else the
     * error message. Fail-safe: a broken native result becomes an error text, never "valid".
     */
    fun verifyManifest(dir: String, manifestText: String): String = runCatching {
        nativeVerifyManifest(dir, manifestText) ?: "bad manifest result"
    }.getOrElse { it.message ?: "bad manifest result" }

    /** One file row of a Hugging Face tree API page (the fields `Datasets.fetchTree` keeps). */
    data class TreeFile(val path: String, val size: Long, val sha256: String, val lfs: Boolean)

    /**
     * File rows of one tree API page, parsed by the Rust core (`appcore/src/hf.rs`, v1.37.0).
     * Rows cross as a flat array, 4 strings per row: path, size decimal text, sha256, `1`/`0`
     * (v1.37.1; no escaping, JNI strings carry tabs and newlines). Fail-safe: a broken result
     * or a malformed row is skipped, never a made-up row; an invalid body gives an empty
     * list, like the replaced Kotlin loop.
     */
    fun parseTree(body: String): List<TreeFile> = runCatching {
        val rows = nativeParseTree(body) ?: return emptyList()
        val out = ArrayList<TreeFile>(rows.size / 4)
        var i = 0
        while (i + 3 < rows.size) {
            val path = rows[i] ?: run { i += 4; continue }
            val size = rows[i + 1]?.toLongOrNull() ?: run { i += 4; continue }
            val sha = rows[i + 2] ?: ""
            out.add(TreeFile(path, size, sha, rows[i + 3] == "1"))
            i += 4
        }
        out
    }.getOrElse { emptyList() }

    /** First file path of a tree API page (`HfAuth.firstFile`), computed by the Rust core. */
    fun firstFile(body: String): String = runCatching { nativeFirstFile(body) ?: "" }.getOrElse { "" }

    /** One row of the dataset catalogue search (`Datasets.search`): id and the two raw counts. */
    data class SearchRow(val id: String, val downloads: Long, val likes: Long)

    /**
     * Search rows of one catalogue response, parsed by the Rust core (`appcore/src/hfmeta.rs`,
     * v1.38.0). Rows cross as a flat array, 3 strings per row: id, downloads, likes (decimal
     * text). Fail-safe: a broken result or a malformed row is skipped; an invalid body gives
     * an empty list, like the replaced Kotlin loop.
     */
    fun searchRows(body: String): List<SearchRow> = runCatching {
        val rows = nativeSearchRows(body) ?: return emptyList()
        val out = ArrayList<SearchRow>(rows.size / 3)
        var i = 0
        while (i + 2 < rows.size) {
            val id = rows[i] ?: run { i += 3; continue }
            val d = rows[i + 1]?.toLongOrNull() ?: run { i += 3; continue }
            val l = rows[i + 2]?.toLongOrNull() ?: run { i += 3; continue }
            out.add(SearchRow(id, d, l))
            i += 3
        }
        out
    }.getOrElse { emptyList() }

    /**
     * Dataset metadata of `Datasets.fetchMeta` as flat fields, built by the Rust core
     * (`appcore/src/hfmeta.rs`, v1.38.0; typed `Meta` and flat fields since v1.41.0, step 4a)
     * from the API body and the datasets-server splits body ("" when that request failed):
     * id, sha, license, gated, lastModified, downloads, config count, configs…, split count,
     * splits…, config file count, then config, split, path per config file. Empty = the
     * metadata body is not a JSON object (or the call failed); [Datasets.metaFromFields] reads it.
     */
    fun metaFields(id: String, body: String, splitsBody: String): List<String> =
        runCatching { nativeMetaFields(id, body, splitsBody)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    // ---- Step 3c (v1.39.0): saved Datasets-tab JSON (appcore/src/prefs.rs) ----

    /**
     * Saved search results as flat fields: query, savedAt, row count, then id, downloads, likes
     * per row. Null or failure → empty list (the caller keeps the defaults).
     */
    fun resultsFromJson(json: String): List<String> =
        runCatching { nativeResultsFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Results of a search API body, mapped and clamped (query, savedAt, rows); see [resultsFromJson]. */
    fun resultsFromSearch(query: String, body: String, savedAt: Long): List<String> =
        runCatching { nativeResultsFromSearch(query, body, savedAt)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of the results built from a flat row array (id, downloads, likes per row); "" on failure. */
    fun resultsJson(query: String, savedAt: Long, rows: Array<String>): String =
        runCatching { nativeResultsJson(query, savedAt, rows) ?: "" }.getOrElse { "" }

    /** Saved dataset facts as 5 flat fields: id, files, bytes, gated, savedAt; failure → empty list. */
    fun summaryFromJson(json: String): List<String> =
        runCatching { nativeSummaryFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped dataset facts; "" on failure. */
    fun summaryJson(id: String, files: Int, bytes: Long, gated: String, savedAt: Long): String =
        runCatching { nativeSummaryJson(id, files, bytes, gated, savedAt) ?: "" }.getOrElse { "" }

    /** Saved metadata facts as 3 flat fields: id, gated, sha; failure → empty list. */
    fun metaSavedFromJson(json: String): List<String> =
        runCatching { nativeMetaSavedFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped metadata facts; "" on failure. */
    fun metaSavedJson(id: String, gated: String, sha: String): String =
        runCatching { nativeMetaSavedJson(id, gated, sha) ?: "" }.getOrElse { "" }

    private external fun nativeResultsFromJson(json: String): Array<String>?
    private external fun nativeResultsFromSearch(query: String, body: String, savedAt: Long): Array<String>?
    private external fun nativeResultsJson(query: String, savedAt: Long, rows: Array<String>): String?
    private external fun nativeSummaryFromJson(json: String): Array<String>?
    private external fun nativeSummaryJson(id: String, files: Int, bytes: Long, gated: String, savedAt: Long): String?
    private external fun nativeMetaSavedFromJson(json: String): Array<String>?
    private external fun nativeMetaSavedJson(id: String, gated: String, sha: String): String?

    // ---- Step 3d (v1.40.0): saved screen-form JSON (appcore/src/forms.rs) ----

    /** Datasets form fields: query, datasetId, then the selected paths; failure → empty list. */
    fun datasetsFormFromJson(json: String): List<String> =
        runCatching { nativeDatasetsFormFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped Datasets form fields (query, datasetId, paths…); "" on failure. */
    fun datasetsFormJson(fields: Array<String>): String =
        runCatching { nativeDatasetsFormJson(fields) ?: "" }.getOrElse { "" }

    /** Training form fields: optimizer, chunkTokens, maxChunks, fixedCycles, checkpointEvery, 8 flags; failure → empty. */
    fun trainingFormFromJson(json: String): List<String> =
        runCatching { nativeTrainingFormFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped Training form fields (13 fields); "" on failure. */
    fun trainingFormJson(fields: Array<String>): String =
        runCatching { nativeTrainingFormJson(fields) ?: "" }.getOrElse { "" }

    /** Engine config JSON of clamped Training form fields plus [flipScale]; "" on failure. */
    fun trainingConfigJson(fields: Array<String>, flipScale: Double): String =
        runCatching { nativeTrainingConfigJson(fields, flipScale) ?: "" }.getOrElse { "" }

    /** Training extras fields: tokenKey, prompt, scope, domain, maxTokens; failure → empty list. */
    fun trainingExtrasFromJson(json: String): List<String> =
        runCatching { nativeTrainingExtrasFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped Training extras fields (5 fields); "" on failure. */
    fun trainingExtrasJson(fields: Array<String>): String =
        runCatching { nativeTrainingExtrasJson(fields) ?: "" }.getOrElse { "" }

    /** Vocabulary form fields: sourceKey, sampleIndex; failure → empty list. */
    fun vocabularyFormFromJson(json: String): List<String> =
        runCatching { nativeVocabularyFormFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped Vocabulary form fields; "" on failure. */
    fun vocabularyFormJson(fields: Array<String>): String =
        runCatching { nativeVocabularyFormJson(fields) ?: "" }.getOrElse { "" }

    /** Experiment form fields: expId, chunks, chunkTokens, fileA, fileB; failure → empty list. */
    fun experimentFormFromJson(json: String): List<String> =
        runCatching { nativeExperimentFormFromJson(json)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Stored JSON text of clamped Experiment form fields; "" on failure. */
    fun experimentFormJson(fields: Array<String>): String =
        runCatching { nativeExperimentFormJson(fields) ?: "" }.getOrElse { "" }

    // ---- Step 4b (v1.42.0): download status lines (appcore/src/download.rs) ----

    /** Status line of the batch start: "Downloading N file(s) → target…"; "" on failure. */
    fun downloadBegin(files: Int, target: String): String =
        runCatching { nativeDownloadBegin(files, target) ?: "" }.getOrElse { "" }

    /** Status line of file [index] (1-based) of [files]: name and byte sizes; "" on failure. */
    fun downloadProgress(index: Int, files: Int, target: String, path: String, have: Long, total: Long): String =
        runCatching { nativeDownloadProgress(index, files, target, path, have, total) ?: "" }.getOrElse { "" }

    /** Status line of one failed file: "Failed path: error"; "" on failure. */
    fun downloadFailed(path: String, error: String): String =
        runCatching { nativeDownloadFailed(path, error) ?: "" }.getOrElse { "" }

    /** Final status line of the batch: "Download finished: ok/files files verified → target."; "" on failure. */
    fun downloadFinished(ok: Int, files: Int, target: String): String =
        runCatching { nativeDownloadFinished(ok, files, target) ?: "" }.getOrElse { "" }

    /** Fixed download texts as a flat list: [IDLE, BUSY]; failure → empty list. */
    fun downloadFixed(): List<String> =
        runCatching { nativeDownloadFixed()?.toList() ?: emptyList() }.getOrElse { emptyList() }

    // ---- Step 4c (v1.43.0): dataset config/split resolution (appcore/src/configsplit.rs) ----

    /**
     * Normalized config and split lists as flat fields: [config count, configs…, split count,
     * splits…]; failure → empty list.
     */
    fun configSplitFixed(configs: Array<String>, splits: Array<String>): List<String> =
        runCatching { nativeConfigSplitFixed(configs, splits)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /**
     * Config and split of one repository file path as [config, split] ("" for an unknown part);
     * failure → empty list.
     */
    fun configSplitResolve(configs: Array<String>, splits: Array<String>, patterns: Array<String>, path: String): List<String> =
        runCatching { nativeConfigSplitResolve(configs, splits, patterns, path)?.toList() ?: emptyList() }.getOrElse { emptyList() }

    /** Display text `config/split` with `?` for an unknown part, or `config/split unknown`; "" on failure. */
    fun configSplitLabel(config: String, split: String): String =
        runCatching { nativeConfigSplitLabel(config, split) ?: "" }.getOrElse { "" }

    /** File-row tag `  · config/split`, or "" when both parts are unknown ("" on failure). */
    fun configSplitTag(config: String, split: String): String =
        runCatching { nativeConfigSplitTag(config, split) ?: "" }.getOrElse { "" }

    /** True when the file name looks like a dataset file; false on failure. */
    fun configSplitIsDataName(base: String): Boolean =
        runCatching { nativeConfigSplitIsDataName(base) }.getOrElse { false }

    // ---- Step 4d (v1.44.0): spinner index restore (appcore/src/restoreindex.rs) ----

    /**
     * Index to select in a list of item keys: the first item whose key equals [prevKey], else
     * [prevPos] clamped to the list (0 when the list is empty). Failure → 0.
     */
    fun restoreIndex(keys: Array<String>, prevKey: String?, prevPos: Int): Int =
        runCatching { nativeRestoreIndex(keys, prevKey, prevPos) }.getOrElse { -1 }
            .let { if (it in keys.indices) it else 0 }

    // ---- Step 4e (v1.45.0): token-stream sidecar `stream.json` (appcore/src/streamidentity.rs) ----

    /**
     * Parsed `stream.json` text as [name, bytes decimal text, sha256]; null when the text is not a
     * valid version-1 identity or on failure.
     */
    fun streamIdentityParse(text: String): List<String>? =
        runCatching { nativeStreamIdentityParse(text)?.toList() }.getOrNull()?.takeIf { it.size == 3 }

    /** Sidecar JSON text (version, name, bytes, tokens, sha256); "" on failure. */
    fun streamIdentityJson(name: String, bytes: Long, sha256: String): String =
        runCatching { nativeStreamIdentityJson(name, bytes, sha256) ?: "" }.getOrElse { "" }

    // ---- Step 4g (v1.49.6): update version compare + Datasets network-error text (appcore/src/netupdate.rs) ----

    /**
     * True when release version [remote] is newer than installed version [local]: numeric dot
     * parts, a missing or non-numeric part counts as 0 (the rule is in `netupdate.rs`; since
     * v1.49.7 the trim matches Kotlin `String.trim()`, NBSP included). A failed
     * native call gives false, so a broken core never offers an update.
     */
    fun versionNewer(remote: String, local: String): Boolean =
        runCatching { nativeVersionNewer(remote, local) }.getOrElse { false }

    /**
     * Message for a failed Datasets request: the network text for kind 1 (unknown host), 2
     * (socket error) or 3 (socket timeout), else [message] (the exception's own text);
     * [message] when the native call fails.
     */
    fun netError(kind: Int, message: String): String =
        runCatching { nativeNetError(kind, message) ?: message }.getOrElse { message }

    // ---- Step 4h (v1.49.8): run-history JSON of the automatic prototype (appcore/src/protohistory.rs) ----

    /**
     * History entry JSON text of a finished run taken from [resultJson] (the saved result
     * text): the 17 entry fields (the 13 original fields plus the four held-out probe fields
     * since v1.49.25: `probeStartToken`, `probeTokens`, `probeBeforeNll`, `probeAfterNll`) with
     * the org.json 20240303 readers of `protohistory.rs`, `time`
     * = optLong("finishedAt", [fallbackTime]). null when a double field is not finite (org.json
     * throws then) or the native call fails.
     */
    fun historyEntry(resultJson: String, fallbackTime: Long): String? =
        runCatching { nativeHistoryEntry(resultJson, fallbackTime) }.getOrNull()

    /**
     * New history array JSON text: the entry of [resultJson] (time fallback [now]) first, then
     * up to 31 entries of [oldJson]; null when the entry cannot be written or on failure.
     */
    fun historyAppend(oldJson: String, resultJson: String, now: Long): String? =
        runCatching { nativeHistoryAppend(oldJson, resultJson, now) }.getOrNull()

    /**
     * Seeded history array JSON text of a saved result: one entry when its status is "ready"
     * (`time` = optLong("finishedAt", optLong("time", 0))); null for another status, a
     * non-finite number or on failure.
     */
    fun historySeed(resultJson: String): String? =
        runCatching { nativeHistorySeed(resultJson) }.getOrNull()

    /**
     * CSV text of a run-history array ([historyJson] = `JSONArray.toString()`, v1.49.41): the
     * header line `CSV_HEADER` (17 columns, listed in `protohistory.rs`), then one row per object
     * entry in stored order (newest first); a not-measured value is an empty cell, text cells
     * are RFC 4180 quoted when needed, non-object entries are skipped and an invalid, non-array
     * or entry-less text gives the header line only (`protohistory::csv`). "" on failure.
     */
    fun historyCsv(historyJson: String): String =
        runCatching { nativeHistoryCsv(historyJson) }.getOrNull() ?: ""

    /**
     * Run-history CSV import (v1.49.43): [csv] is a run-history CSV text (the text of the "Export
     * history (CSV)" dialog or the `.csv` file `Save file…` wrote). The result is the 2-element
     * array of the core `protohistory::import_csv`: "ok" and the imported history array JSON
     * text (the rows in file order, newest first, at most 32, each with the 17 entry keys), or
     * "error" and the reason text (bad header, wrong field count, a number that is not valid,
     * more than 32 runs, no runs). null only when the native call fails.
     */
    fun historyImportCsv(csv: String): Array<String>? =
        runCatching { nativeHistoryImportCsv(csv) }.getOrNull()

    /**
     * Merge of a stored run-history array and an imported one (v1.50.0): the core
     * `protohistory::merge_json`. The result is the 2-element array: the merged history array
     * JSON text (stored entries kept, an imported entry equal to a kept entry skipped, newest
     * first by `time`, at most 32 entries) and the number of imported entries in it as decimal
     * text. null only when the native call fails.
     */
    fun historyMerge(storedJson: String, importedJson: String): Array<String>? =
        runCatching { nativeHistoryMerge(storedJson, importedJson) }.getOrNull()

    // ---- Step 4i (v1.49.10): mask and evaluation rules of the automatic prototype (appcore/src/protoeval.rs) ----

    /**
     * Normalized vocabulary mask: a value in 2..256,000 is a mask, anything else (0, 1, negative,
     * above the head) is 0 = off; 0 on failure.
     */
    fun evalNormalizeMask(mask: Int): Int =
        runCatching { nativeEvalNormalizeMask(mask) }.getOrElse { 0 }

    /**
     * Mask of an automatic run for a vocabulary of [vocabSize] ids: the vocabulary size when it
     * is above [minVocab] and below 256,000, else 0; 0 on failure.
     */
    fun evalVocabMask(vocabSize: Int, minVocab: Int): Int =
        runCatching { nativeEvalVocabMask(vocabSize, minVocab) }.getOrElse { 0 }

    /** Id-count label of a uniform reference: "256,000" for mask 0, else the grouped mask; "" on failure. */
    fun evalVocabLabel(mask: Int): String =
        runCatching { nativeEvalVocabLabel(mask) ?: "" }.getOrElse { "" }

    /** Id count parsed from a uniform-reference label such as "11,262"; 0 when not usable or on failure. */
    fun evalIdsFromLabel(label: String): Int =
        runCatching { nativeEvalIdsFromLabel(label) }.getOrElse { 0 }

    /** Normalized loss mask read from a result JSON text (`vocabLossMask`); 0 when none or on failure. */
    fun evalLossMask(resultJson: String): Int =
        runCatching { nativeEvalLossMask(resultJson) }.getOrElse { 0 }

    /** Normalized mask read from an evaluator result JSON text (`ok`, then `vocabMaskHi`); 0 when none or on failure. */
    fun evalMask(evalJson: String): Int =
        runCatching { nativeEvalMask(evalJson) }.getOrElse { 0 }

    /**
     * Uniform reference of the held-out line from a result JSON text as (uniform value, ln label):
     * a valid `evalUniformLabel` gives ln(ids) with the label text; else a stored `evalUniformNll`
     * within 5e-4 of ln 256,000 gives the full head; else a positive stored value alone (label "");
     * else the full head. The value crosses as a JNI `double` (exact IEEE-754) and the label as a
     * string; null on failure.
     */
    fun evalReference(resultJson: String): Pair<Double, String>? = runCatching {
        val value = nativeEvalReferenceValue(resultJson)
        val label = nativeEvalReferenceLabel(resultJson) ?: return null
        value to label
    }.getOrNull()

    /**
     * Mask note of one experiment arm JSON text: "" without `vocabMaskHi`, else " · loss masked
     * to <ids> ids" for a mask above 0, else " · NOT masked (all 256,000 ids: <maskError>)" with
     * the trimmed reason when present; "" on failure.
     */
    fun evalArmMaskNote(armJson: String): String =
        runCatching { nativeEvalArmMaskNote(armJson) ?: "" }.getOrElse { "" }

    // ---- Step 4j (v1.49.12): rate, budget and label texts of the automatic prototype (appcore/src/protoformat.rs) ----

    /** Engine learning-rate rule: non-finite or <= 0 gives 1.0, else clamped to 0.0625..16; 1.0 on failure. */
    fun protoRateScale(scale: Double): Double =
        runCatching { nativeProtoRateScale(scale) }.getOrElse { 1.0 }

    /** Rate text of a multiplier after the engine rule (0.5 → "0.5", 2 → "2", 0.01 → "0.0625"); "" on failure. */
    fun protoRateLabel(scale: Double): String =
        runCatching { nativeProtoRateLabel(scale) ?: "" }.getOrElse { "" }

    /** " · learning rate ×<rate>" for a normalized scale other than 1.0, else ""; "" on failure. */
    fun protoRateNote(scale: Double): String =
        runCatching { nativeProtoRateNote(scale) ?: "" }.getOrElse { "" }

    /** Training-tab rate spinner label: "1.0× (default)" for 1.0, else "<rate>×"; "" on failure. */
    fun protoRateChoiceLabel(scale: Double): String =
        runCatching { nativeProtoRateChoiceLabel(scale) ?: "" }.getOrElse { "" }

    /** Experiment-arm label of a rate: "×1.0 (default)" for 1.0, else "×<rate>"; "" on failure. */
    fun protoRateArmLabel(scale: Double): String =
        runCatching { nativeProtoRateArmLabel(scale) ?: "" }.getOrElse { "" }

    /** Index of the offered rate closest to the normalized scale (a tie keeps the earlier offer); 0 on failure. */
    fun protoRateChoiceIndex(scale: Double): Int =
        runCatching { nativeProtoRateChoiceIndex(scale) }.getOrElse { 0 }

    /** Preset budget name of a chunk count ("Quick", "Standard", "Long"), "" for other counts; "" on failure. */
    fun protoBudgetName(chunks: Int): String =
        runCatching { nativeProtoBudgetName(chunks) ?: "" }.getOrElse { "" }

    /** Learning-rate scale of the preset rule for a chunk count (Quick 1.0 below 128 chunks, else 0.5); 1.0 on failure. */
    fun protoBudgetScale(budgetChunks: Int): Double =
        runCatching { nativeProtoBudgetScale(budgetChunks) }.getOrElse { 1.0 }

    /** Budget spinner label: "<name>: <chunks> chunks × <chunkTokens> tokens (<total> tokens)"; "" on failure. */
    fun protoBudgetLabel(name: String, chunks: Int, chunkTokens: Int): String =
        runCatching { nativeProtoBudgetLabel(name, chunks, chunkTokens) ?: "" }.getOrElse { "" }

    /** Custom budget label (clamped chunks, rate note when the rate is not 1.0); "" on failure. */
    fun protoCustomLabel(chunks: Int, chunkTokens: Int): String =
        runCatching { nativeProtoCustomLabel(chunks, chunkTokens) ?: "" }.getOrElse { "" }

    /** Custom budget chunk count clamped to 1..4,096; on failure the same clamp of the Kotlin constants. */
    fun protoClampCustomChunks(chunks: Int): Int =
        runCatching { nativeProtoClampCustomChunks(chunks) }.getOrElse {
            chunks.coerceIn(PrototypeFormat.CUSTOM_CHUNKS_MIN, PrototypeFormat.CUSTOM_CHUNKS_MAX)
        }

    /** "Train more (continue, N chunks)" button text (clamped, grouped); "" on failure. */
    fun protoTrainMoreLabel(chunks: Int): String =
        runCatching { nativeProtoTrainMoreLabel(chunks) ?: "" }.getOrElse { "" }

    /** Stable settings key of budget spinner [index] (clamped); "quick" on failure. */
    fun protoBudgetPrefKey(index: Int): String =
        runCatching { nativeProtoBudgetPrefKey(index) ?: "quick" }.getOrElse { "quick" }

    /** Budget spinner index of a saved settings key; -1 when the key is null or unknown, and on failure. */
    fun protoBudgetPrefIndex(key: String?): Int =
        runCatching { nativeProtoBudgetPrefIndex(key ?: "") }.getOrElse { -1 }

    /** Custom chunk count from typed text (Kotlin trim and Long parse rules, then clamped); clamped [lastValid] on failure. */
    fun protoCustomChunksFromTyped(typed: String?, lastValid: Int): Int =
        runCatching { nativeProtoCustomChunksFromTyped(typed ?: "", lastValid) }.getOrElse { protoClampCustomChunks(lastValid) }

    /** ETA text: "m:ss" below one hour, else "h:mm:ss"; "" on failure. */
    fun protoFmtEta(sec: Long): String =
        runCatching { nativeProtoFmtEta(sec) ?: "" }.getOrElse { "" }

    // ---- Step 4k (v1.49.13): stream-choice rules and refusal texts of the automatic prototype (appcore/src/protostream.rs) ----

    /**
     * Smallest token count that fills [chunks] chunks with [chunkTokens] tokens each:
     * (chunks − 1) × chunkTokens + 2 in 64-bit math (2 when chunks <= 1); the Kotlin formula on
     * failure.
     */
    fun protoMinStreamTokens(chunks: Int, chunkTokens: Int): Long =
        runCatching { nativeProtoMinStreamTokens(chunks, chunkTokens) }.getOrElse {
            (chunks.toLong() - 1).coerceAtLeast(0) * chunkTokens + 2
        }

    /** Index of the first token count that is at least [need]; -1 when none fits; the Kotlin scan on failure. */
    fun protoPickStream(tokens: LongArray, need: Long): Int =
        runCatching { nativeProtoPickStream(tokens, need) }.getOrElse { tokens.indexOfFirst { it >= need } }

    /** Index of the first stream that is readable and has at least [need] tokens; -1 on no fit or failure. */
    fun protoPickReadableStream(tokens: LongArray, readable: BooleanArray, need: Long): Int =
        runCatching { nativeProtoPickReadableStream(tokens, readable, need) }.getOrElse {
            if (tokens.size != readable.size) -1
            else tokens.indices.firstOrNull { readable[it] && tokens[it] >= need } ?: -1
        }

    /** Index of the stream recorded by the checkpoint among [names] / [shas]; -1 when none matches or on failure. */
    fun protoSavedStreamIndex(names: Array<String>, shas: Array<String>, savedSha: String, savedName: String): Int =
        runCatching { nativeProtoSavedStreamIndex(names, shas, savedSha, savedName) }.getOrElse {
            if (names.size != shas.size) -1
            else names.indices.firstOrNull { i ->
                if (savedSha.isNotEmpty()) shas[i] == savedSha
                else savedName.isNotEmpty() && names[i] == savedName
            } ?: (if (savedSha.isNotEmpty()) {
                names.indices.firstOrNull { i -> shas[i].isEmpty() && names[i] == savedName } ?: -1
            } else -1)
        }

    /** Indices before [chosen] (all when negative) of unreadable candidates that would fit [need]; empty on failure. */
    fun protoSkippedUnreadable(tokens: LongArray, readable: BooleanArray, need: Long, chosen: Int): IntArray =
        runCatching { nativeProtoSkippedUnreadable(tokens, readable, need, chosen) }.getOrNull() ?: run {
            if (tokens.size != readable.size) return@run IntArray(0)
            val end = if (chosen >= 0) chosen.coerceAtMost(tokens.size) else tokens.size
            (0 until end).filter { !readable[it] && tokens[it] >= need }.toIntArray()
        }

    /** Run-card suffix " · skipped unreadable: a, b" for [names]; "" when none; the Kotlin join on failure. */
    fun protoSkippedUnreadableNote(names: Array<String>): String =
        runCatching { nativeProtoSkippedUnreadableNote(names) ?: "" }.getOrElse {
            if (names.isEmpty()) "" else " · skipped unreadable: " + names.joinToString(", ")
        }

    /** True when the candidate is the checkpoint's recorded stream (SHA-256 first, else the name); the Kotlin rule on failure. */
    fun protoIsCheckpointStream(candSha: String, candName: String, savedSha: String, savedName: String): Boolean =
        runCatching { nativeProtoIsCheckpointStream(candSha, candName, savedSha, savedName) }.getOrElse {
            if (savedSha.isNotEmpty()) candSha == savedSha else savedName.isNotEmpty() && candName == savedName
        }

    /** Refusal text when the processed-token count is at or past the stream end; "" when the offset is usable or on failure. */
    fun protoOffsetError(checkpoint: String, processedTokens: Long, streamTokens: Long, streamName: String): String =
        runCatching { nativeProtoOffsetError(checkpoint, processedTokens, streamTokens, streamName) ?: "" }.getOrElse { "" }

    /** Refusal text when fewer tokens are left than the budget needs; "" when it fits, inputs are unknown or on failure. */
    fun protoShortStreamError(streamName: String, startToken: Long, streamTokens: Long, budgetChunks: Int, chunkTokens: Int): String =
        runCatching { nativeProtoShortStreamError(streamName, startToken, streamTokens, budgetChunks, chunkTokens) ?: "" }.getOrElse { "" }

    /** Refusal text when the checkpoint stream SHA-256 and the selected stream SHA-256 differ; "" when equal, unknown or on failure. */
    fun protoStreamMismatchError(checkpoint: String, savedStream: String, savedSha: String, streamName: String, streamSha: String): String =
        runCatching { nativeProtoStreamMismatchError(checkpoint, savedStream, savedSha, streamName, streamSha) ?: "" }.getOrElse { "" }

    /** Error text when the selected token stream cannot be read; "" on failure. */
    fun protoUnreadableStreamError(streamName: String): String =
        runCatching { nativeProtoUnreadableStreamError(streamName) ?: "" }.getOrElse { "" }

    /** Continue hint text for the Dashboard start-mode spinners; "" on failure. */
    fun protoContinueHint(loadName: String, processedTokens: Long?, chosen: Boolean, streamRecorded: Boolean): String =
        runCatching {
            nativeProtoContinueHint(loadName, processedTokens != null, processedTokens ?: 0L, chosen, streamRecorded) ?: ""
        }.getOrElse { "" }

    // ---- Step 4l (v1.49.14): report text helpers of the automatic prototype (appcore/src/protoreport.rs) ----

    /** "ACL boundary hit after N tokens", or "ACL boundary hit: none" for a negative step; the Kotlin rule on failure. */
    fun protoReportBoundaryHit(step: Int): String =
        runCatching { nativeProtoReportBoundaryHit(step) ?: "" }.getOrElse {
            if (step >= 0) "ACL boundary hit after $step tokens" else "ACL boundary hit: none"
        }

    /** "How the run started" line of a saved result JSON; "" for older results or on failure. */
    fun protoReportStartLine(resultJson: String): String =
        runCatching { nativeProtoReportStartLine(resultJson) ?: "" }.getOrElse { "" }

    /** Sample summary line of a saved result JSON; "" when there is none or on failure. */
    fun protoReportSampleSummary(resultJson: String): String =
        runCatching { nativeProtoReportSampleSummary(resultJson) ?: "" }.getOrElse { "" }

    /** Meta line of the longer automatic sample (longSample JSON); "" on failure. */
    fun protoReportLongSampleMeta(sampleJson: String): String =
        runCatching { nativeProtoReportLongSampleMeta(sampleJson) ?: "" }.getOrElse { "" }

    /** Report block of the longer automatic sample (result JSON); "" when there is none or on failure. */
    fun protoReportLongSampleBlock(resultJson: String): String =
        runCatching { nativeProtoReportLongSampleBlock(resultJson) ?: "" }.getOrElse { "" }

    /** Report text of the last manual check (manual check JSON); "" on failure. */
    fun protoReportManualLine(manualJson: String): String =
        runCatching { nativeProtoReportManualLine(manualJson) ?: "" }.getOrElse { "" }

    /** Component rows and shape line of the engine spec JSON; "" on failure. */
    fun protoReportSpecSummary(specJson: String): String =
        runCatching { nativeProtoReportSpecSummary(specJson) ?: "" }.getOrElse { "" }

    /** Flat check rows of a saved result JSON (name, "1"/"0", detail); empty on failure. */
    fun protoReportCheckRows(resultJson: String): Array<String> =
        runCatching { nativeProtoReportCheckRows(resultJson) ?: emptyArray() }.getOrElse { emptyArray() }

    private external fun nativeDatasetsFormFromJson(json: String): Array<String>?
    private external fun nativeDatasetsFormJson(fields: Array<String>): String?
    private external fun nativeTrainingFormFromJson(json: String): Array<String>?
    private external fun nativeTrainingFormJson(fields: Array<String>): String?
    private external fun nativeTrainingConfigJson(fields: Array<String>, flipScale: Double): String?
    private external fun nativeTrainingExtrasFromJson(json: String): Array<String>?
    private external fun nativeTrainingExtrasJson(fields: Array<String>): String?
    private external fun nativeVocabularyFormFromJson(json: String): Array<String>?
    private external fun nativeVocabularyFormJson(fields: Array<String>): String?
    private external fun nativeExperimentFormFromJson(json: String): Array<String>?
    private external fun nativeExperimentFormJson(fields: Array<String>): String?
    private external fun nativeDownloadBegin(files: Int, target: String): String?
    private external fun nativeDownloadProgress(index: Int, files: Int, target: String, path: String, have: Long, total: Long): String?
    private external fun nativeDownloadFailed(path: String, error: String): String?
    private external fun nativeDownloadFinished(ok: Int, files: Int, target: String): String?
    private external fun nativeDownloadFixed(): Array<String>?
    private external fun nativeConfigSplitFixed(configs: Array<String>, splits: Array<String>): Array<String>?
    private external fun nativeConfigSplitResolve(configs: Array<String>, splits: Array<String>, patterns: Array<String>, path: String): Array<String>?
    private external fun nativeConfigSplitLabel(config: String, split: String): String?
    private external fun nativeConfigSplitTag(config: String, split: String): String?
    private external fun nativeConfigSplitIsDataName(base: String): Boolean
    private external fun nativeRestoreIndex(keys: Array<String>, prevKey: String?, prevPos: Int): Int
    private external fun nativeStreamIdentityParse(text: String): Array<String>?
    private external fun nativeStreamIdentityJson(name: String, bytes: Long, sha256: String): String?
    private external fun nativeVersionNewer(remote: String, local: String): Boolean
    private external fun nativeNetError(kind: Int, message: String): String?
    private external fun nativeHistoryEntry(resultJson: String, fallbackTime: Long): String?
    private external fun nativeHistoryAppend(oldJson: String, resultJson: String, now: Long): String?
    private external fun nativeHistorySeed(resultJson: String): String?
    private external fun nativeHistoryCsv(historyJson: String): String?
    private external fun nativeHistoryImportCsv(historyCsv: String): Array<String>?
    private external fun nativeHistoryMerge(storedJson: String, importedJson: String): Array<String>?
    private external fun nativeEvalNormalizeMask(mask: Int): Int
    private external fun nativeEvalVocabMask(vocabSize: Int, minVocab: Int): Int
    private external fun nativeEvalVocabLabel(mask: Int): String?
    private external fun nativeEvalIdsFromLabel(label: String): Int
    private external fun nativeEvalLossMask(resultJson: String): Int
    private external fun nativeEvalMask(evalJson: String): Int
    private external fun nativeEvalReferenceValue(resultJson: String): Double
    private external fun nativeEvalReferenceLabel(resultJson: String): String?
    private external fun nativeEvalArmMaskNote(armJson: String): String?
    private external fun nativeProtoRateScale(scale: Double): Double
    private external fun nativeProtoRateLabel(scale: Double): String?
    private external fun nativeProtoRateNote(scale: Double): String?
    private external fun nativeProtoRateChoiceLabel(scale: Double): String?
    private external fun nativeProtoRateArmLabel(scale: Double): String?
    private external fun nativeProtoRateChoiceIndex(scale: Double): Int
    private external fun nativeProtoBudgetName(chunks: Int): String?
    private external fun nativeProtoBudgetScale(budgetChunks: Int): Double
    private external fun nativeProtoBudgetLabel(name: String, chunks: Int, chunkTokens: Int): String?
    private external fun nativeProtoCustomLabel(chunks: Int, chunkTokens: Int): String?
    private external fun nativeProtoClampCustomChunks(chunks: Int): Int
    private external fun nativeProtoTrainMoreLabel(chunks: Int): String?
    private external fun nativeProtoBudgetPrefKey(index: Int): String?
    private external fun nativeProtoBudgetPrefIndex(key: String): Int
    private external fun nativeProtoCustomChunksFromTyped(typed: String, lastValid: Int): Int
    private external fun nativeProtoFmtEta(sec: Long): String?
    private external fun nativeProtoMinStreamTokens(chunks: Int, chunkTokens: Int): Long
    private external fun nativeProtoPickStream(tokens: LongArray, need: Long): Int
    private external fun nativeProtoPickReadableStream(tokens: LongArray, readable: BooleanArray, need: Long): Int
    private external fun nativeProtoSavedStreamIndex(names: Array<String>, shas: Array<String>, savedSha: String, savedName: String): Int
    private external fun nativeProtoSkippedUnreadable(tokens: LongArray, readable: BooleanArray, need: Long, chosen: Int): IntArray?
    private external fun nativeProtoSkippedUnreadableNote(names: Array<String>): String?
    private external fun nativeProtoIsCheckpointStream(candSha: String, candName: String, savedSha: String, savedName: String): Boolean
    private external fun nativeProtoOffsetError(checkpoint: String, processedTokens: Long, streamTokens: Long, streamName: String): String?
    private external fun nativeProtoShortStreamError(streamName: String, startToken: Long, streamTokens: Long, budgetChunks: Int, chunkTokens: Int): String?
    private external fun nativeProtoStreamMismatchError(checkpoint: String, savedStream: String, savedSha: String, streamName: String, streamSha: String): String?
    private external fun nativeProtoUnreadableStreamError(streamName: String): String?
    private external fun nativeProtoContinueHint(loadName: String, hasCount: Boolean, processedTokens: Long, chosen: Boolean, streamRecorded: Boolean): String?
    private external fun nativeProtoReportBoundaryHit(step: Int): String?
    private external fun nativeProtoReportStartLine(resultJson: String): String?
    private external fun nativeProtoReportSampleSummary(resultJson: String): String?
    private external fun nativeProtoReportLongSampleMeta(sampleJson: String): String?
    private external fun nativeProtoReportLongSampleBlock(resultJson: String): String?
    private external fun nativeProtoReportManualLine(manualJson: String): String?
    private external fun nativeProtoReportSpecSummary(specJson: String): String?
    private external fun nativeProtoReportCheckRows(resultJson: String): Array<String>?
}
