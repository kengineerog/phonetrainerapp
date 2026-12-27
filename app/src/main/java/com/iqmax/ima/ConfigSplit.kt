package com.iqmax.ima

/**
 * Resolves a repository file path to its dataset config and split from public Hugging Face
 * metadata: the dataset card's `configs[].data_files` path globs and the config/split names
 * reported by the datasets-server and the card.
 *
 * Rules, in order:
 * 1. The matching card glob with the most literal characters wins (config and split as written in
 *    the card); a tie keeps the earlier pattern.
 * 2. Otherwise, for a file name that looks like a data file (a known data extension, see
 *    [isDataName]), the split is the longest served split name that the file name starts with
 *    (`train-00000-of-00001.parquet`, `test.csv`) or a folder named like a served split.
 * 3. The config is a folder named like a served config, or the only config of a dataset that has
 *    exactly one config.
 *
 * A part that these rules do not identify stays `""`. Globs support `*` (one path segment), `**`
 * (any characters, but no line terminator) and `?` (one character); character classes and braces
 * are treated literally.
 *
 * Since v1.43.0 (Rust migration step 4c) the rules and texts are owned by the Rust core
 * (`appcore/src/configsplit.rs`) and read through [CoreNative]; this class is a thin wrapper and
 * `ConfigSplitIndexTest` is the parity oracle through the host library. A failed native call gives
 * `""` / an empty pair (unknown parts), never a made-up config, split or label.
 */
class ConfigSplitIndex(configs: List<String>, splits: List<String>, patterns: List<Pattern>) {
    /** One card pattern: a repository path glob with the config and split it declares. */
    class Pattern(val path: String, val config: String, val split: String)

    private val normalized: Pair<List<String>, List<String>> =
        parseConfigSplitFixed(CoreNative.configSplitFixed(configs.toTypedArray(), splits.toTypedArray()))

    /** Served config names from the core: empty names dropped, duplicates keep their first position. */
    val configs: List<String> = normalized.first

    /** Served split names from the core: empty names dropped, duplicates keep their first position. */
    val splits: List<String> = normalized.second

    private val configArray: Array<String> = this.configs.toTypedArray()
    private val splitArray: Array<String> = this.splits.toTypedArray()
    private val patternFields: Array<String> = Array(patterns.size * 3) { i ->
        val p = patterns[i / 3]
        when (i % 3) {
            0 -> p.path
            1 -> p.config
            else -> p.split
        }
    }

    /** Config and split of one repository file path (`""` for a part that is not identified). */
    fun resolve(path: String): Pair<String, String> {
        val r = CoreNative.configSplitResolve(configArray, splitArray, patternFields, path)
        return Pair(r.getOrElse(0) { "" }, r.getOrElse(1) { "" })
    }

    companion object {
        /**
         * Normalized config and split lists from the flat core fields
         * `[config count, configs…, split count, splits…]`; a short or odd list never throws
         * (counts are clamped to the available items, a non-numeric count reads as 0).
         */
        fun parseConfigSplitFixed(fields: List<String>): Pair<List<String>, List<String>> {
            val configCount = fields.getOrNull(0)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val configEnd = minOf(1L + configCount, fields.size.toLong()).toInt()
            val configs = if (configEnd > 1) fields.subList(1, configEnd).toList() else emptyList()
            val splitCount = fields.getOrNull(configEnd)?.toIntOrNull()?.coerceAtLeast(0) ?: 0
            val splitStart = configEnd + 1
            val splitEnd = minOf(splitStart.toLong() + splitCount, fields.size.toLong()).toInt()
            val splits = if (splitEnd > splitStart) fields.subList(splitStart, splitEnd).toList() else emptyList()
            return Pair(configs, splits)
        }

        /**
         * True when the file name looks like a dataset file: a known data extension, optionally
         * followed by one compression suffix. Scripts, markdown, configuration files and files
         * without an extension are not data files, so a name like `train.py` or `test_utils.py`
         * never gives a split.
         */
        fun isDataName(base: String): Boolean = CoreNative.configSplitIsDataName(base)

        /** Display text: `config/split` with `?` for an unknown part, or `config/split unknown`. */
        fun label(config: String, split: String): String = CoreNative.configSplitLabel(config, split)

        /** Tag added to a file row: `  · config/split`, or `""` when both parts are unknown. */
        fun tag(config: String, split: String): String = CoreNative.configSplitTag(config, split)
    }
}
