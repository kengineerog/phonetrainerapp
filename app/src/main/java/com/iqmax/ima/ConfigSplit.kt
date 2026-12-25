package com.iqmax.ima

/**
 * Resolves a repository file path to its dataset config and split from public Hugging Face
 * metadata: the dataset card's `configs[].data_files` path globs and the config/split names
 * reported by the datasets-server and the card.
 *
 * Rules, in order:
 * 1. The matching card glob with the most literal characters wins (config and split as written in
 *    the card).
 * 2. Otherwise, for a file name that looks like a data file (a known data extension, see
 *    [isDataName]), the split is the longest served split name that the file name starts with
 *    (`train-00000-of-00001.parquet`, `test.csv`) or a folder named like a served split.
 * 3. The config is a folder named like a served config, or the only config of a dataset that has
 *    exactly one config.
 *
 * A part that these rules do not identify stays `""`. Globs support `*` (one path segment), `**`
 * (any characters) and `?` (one character); character classes and braces are treated literally.
 */
class ConfigSplitIndex(configs: List<String>, splits: List<String>, patterns: List<Pattern>) {
    /** One card pattern: a repository path glob with the config and split it declares. */
    class Pattern(val path: String, val config: String, val split: String)

    val configs: List<String> = configs.filter { it.isNotEmpty() }.distinct()
    val splits: List<String> = splits.filter { it.isNotEmpty() }.distinct()
    private val configSet: Set<String> = this.configs.toSet()
    private val compiled: List<Pat> = patterns
        .filter { it.path.isNotEmpty() && it.config.isNotEmpty() }
        .map { Pat(glob(it.path), it.path.count { c -> c != '*' && c != '?' }, it.config, it.split) }

    private class Pat(val re: Regex, val literal: Int, val config: String, val split: String)

    /** Config and split of one repository file path (`""` for a part that is not identified). */
    fun resolve(path: String): Pair<String, String> {
        val clean = path.trim('/')
        var config = ""
        var split = ""
        var best: Pat? = null
        for (p in compiled) {
            if (p.re.matches(clean) && (best == null || p.literal > best.literal)) best = p
        }
        if (best != null) { config = best.config; split = best.split }
        val segs = clean.split('/')
        val base = segs.last()
        if (!isDataName(base)) return Pair(config, split)
        if (split.isEmpty()) {
            // File names such as train-00000-of-00001.parquet, train.csv or test.jsonl, then folders.
            val inName = splits.filter { base == it || base.startsWith("${it}-") || base.startsWith("${it}.") || base.startsWith("${it}_") }.maxByOrNull { it.length }
            if (inName != null) split = inName
            else for (i in segs.size - 2 downTo 0) if (segs[i] in splits) { split = segs[i]; break }
        }
        if (config.isEmpty()) {
            val dirs = segs.dropLast(1)
            config = dirs.lastOrNull { it in configSet } ?: if (configs.size == 1) configs[0] else ""
        }
        return Pair(config, split)
    }

    companion object {
        /** Data-file extensions that may carry a split in their name or folder. */
        private val DATA_EXT = setOf(".parquet", ".jsonl", ".json", ".jsonlines", ".ndjson", ".csv", ".tsv", ".txt", ".arrow", ".xml")
        private val COMPRESSION = listOf(".gz", ".zst", ".zip", ".tar", ".xz", ".bz2")

        /**
         * True when the file name looks like a dataset file: a known data extension, optionally
         * followed by one compression suffix. Scripts, markdown, configuration files and files
         * without an extension are not data files, so a name like `train.py` or `test_utils.py`
         * never gives a split.
         */
        fun isDataName(base: String): Boolean {
            var b = base.lowercase()
            for (z in COMPRESSION) if (b.endsWith(z)) { b = b.dropLast(z.length); break }
            val dot = b.lastIndexOf('.')
            if (dot <= 0) return false
            return b.substring(dot) in DATA_EXT
        }

        /** Display text: `config/split` with `?` for an unknown part, or `config/split unknown`. */
        fun label(config: String, split: String): String =
            if (config.isEmpty() && split.isEmpty()) "config/split unknown"
            else config.ifEmpty { "?" } + "/" + split.ifEmpty { "?" }

        /** Tag added to a file row: `  · config/split`, or `""` when both parts are unknown. */
        fun tag(config: String, split: String): String =
            if (config.isEmpty() && split.isEmpty()) "" else "  · " + label(config, split)

        private fun glob(g: String): Regex {
            val sb = StringBuilder("^")
            var i = 0
            while (i < g.length) {
                val ch = g[i]
                when (ch) {
                    '*' -> if (i + 1 < g.length && g[i + 1] == '*') { sb.append(".*"); i++ } else sb.append("[^/]*")
                    '?' -> sb.append("[^/]")
                    else -> sb.append(Regex.escape(ch.toString()))
                }
                i++
            }
            return Regex(sb.append("$").toString())
        }
    }
}
