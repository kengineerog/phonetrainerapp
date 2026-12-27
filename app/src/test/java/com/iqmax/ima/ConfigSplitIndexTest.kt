package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests for [ConfigSplitIndex] (no Android classes): `gradle testDebugUnitTest`. Since
 * v1.43.0 (Rust migration step 4c) the rules are owned by the Rust core
 * (`appcore/src/configsplit.rs`) and these tests are the parity oracle through the host library
 * (`CoreNative.configSplit*`).
 */
class ConfigSplitIndexTest {
    private fun idx(configs: List<String>, splits: List<String>, vararg patterns: Triple<String, String, String>) =
        ConfigSplitIndex(configs, splits, patterns.map { ConfigSplitIndex.Pattern(it.third, it.first, it.second) })

    private fun ConfigSplitIndex.r(path: String) = resolve(path).let { it.first + "/" + it.second }

    @Test fun specificCardGlobWinsOverBroadGlob() {
        // FineWeb-style card: a broad "data/*/*" default plus one glob per crawl config.
        val cs = idx(
            listOf("default", "CC-MAIN-2013-20", "CC-MAIN-2025-05", "sample-10BT"),
            listOf("train"),
            Triple("default", "train", "data/*/*"),
            Triple("CC-MAIN-2013-20", "train", "data/CC-MAIN-2013-20/*"),
            Triple("CC-MAIN-2025-05", "train", "data/CC-MAIN-2025-05/*"),
            Triple("sample-10BT", "train", "sample/10BT/*")
        )
        assertEquals("CC-MAIN-2013-20/train", cs.r("data/CC-MAIN-2013-20/000_00000.parquet"))
        assertEquals("CC-MAIN-2025-05/train", cs.r("data/CC-MAIN-2025-05/000_00000.parquet"))
        assertEquals("default/train", cs.r("data/CC-MAIN-2019-04/000_00000.parquet"))
        assertEquals("sample-10BT/train", cs.r("sample/10BT/000_00000.parquet"))
        assertEquals("/", cs.r("README.md"))
    }

    @Test fun wikipediaPatternAndFolderConfig() {
        val cs = idx(
            listOf("20231101.en", "20231101.de"),
            listOf("train"),
            Triple("20231101.en", "train", "20231101.en/train-*")
        )
        // Card glob (config and split as declared).
        assertEquals("20231101.en/train", cs.r("20231101.en/train-00000-of-00001.parquet"))
        // No glob for .de: folder named like a served config, split from the data file name.
        assertEquals("20231101.de/train", cs.r("20231101.de/train-00000-of-00001.parquet"))
        // Unknown config: two configs and no folder or glob names one.
        assertEquals("/train", cs.r("train-00000-of-00001.parquet"))
    }

    @Test fun singleConfigPrefixAndUnknown() {
        // Tiny Shakespeare: no card configs; datasets-server serves default with train and test.
        val cs = idx(listOf("default"), listOf("train", "test"))
        assertEquals("default/test", cs.r("test.csv"))
        assertEquals("default/train", cs.r("train.csv"))
        assertEquals("default/", cs.r("input.txt"))
        assertEquals("/", cs.r("README.md"))
        assertEquals("/", cs.r("LICENSE"))
        assertEquals("/", cs.r("train.py"))
        assertEquals("/", cs.r("test_utils.py"))
        assertEquals("/", cs.r(".gitignore"))
        assertEquals("/", cs.r("create_dataset.py"))
    }

    @Test fun multiConfigWithoutPatternLeavesUnknownPartsEmpty() {
        val cs = idx(listOf("config-a", "config-b"), listOf("train"))
        assertEquals("/train", cs.r("train.jsonl"))
        assertEquals("config-a/", cs.r("config-a/part-00000.parquet"))
        assertEquals("/", cs.r("part-00000.parquet"))
    }

    @Test fun splitFolderOnlyAppliesToDataFiles() {
        val cs = idx(listOf("default"), listOf("validation"))
        assertEquals("default/validation", cs.r("data/validation/part-00000.parquet"))
        assertEquals("/", cs.r("tools/validation/run.py"))
        assertEquals("/", cs.r("data/validation/README.md"))
    }

    @Test fun noMetadataGivesUnknown() {
        val cs = idx(emptyList(), emptyList())
        assertEquals("/", cs.r("data/train-00000-of-00001.parquet"))
        assertEquals("config/split unknown", ConfigSplitIndex.label("", ""))
        assertEquals("", ConfigSplitIndex.tag("", ""))
    }

    @Test fun labelsAndTags() {
        assertEquals("default/test", ConfigSplitIndex.label("default", "test"))
        assertEquals("default/?", ConfigSplitIndex.label("default", ""))
        assertEquals("?/train", ConfigSplitIndex.label("", "train"))
        assertEquals("  · default/test", ConfigSplitIndex.tag("default", "test"))
        assertEquals("  · default/?", ConfigSplitIndex.tag("default", ""))
    }

    @Test fun dataFileNameRules() {
        assertTrue(ConfigSplitIndex.isDataName("train.csv"))
        assertTrue(ConfigSplitIndex.isDataName("data.json.gz"))
        assertTrue(ConfigSplitIndex.isDataName("part-00000.parquet.zst"))
        assertTrue(ConfigSplitIndex.isDataName("data.tsv.gz"))
        assertFalse(ConfigSplitIndex.isDataName("archive.tar.gz"))
        assertFalse(ConfigSplitIndex.isDataName("train.py"))
        assertFalse(ConfigSplitIndex.isDataName("README.md"))
        assertFalse(ConfigSplitIndex.isDataName("LICENSE"))
        assertFalse(ConfigSplitIndex.isDataName(".gitignore"))
        assertFalse(ConfigSplitIndex.isDataName("config.yaml"))
    }

    @Test fun globWildcards() {
        val cs = idx(listOf("c1"), listOf("train"), Triple("c1", "train", "data/**/*.parquet"))
        assertEquals("c1/train", cs.r("data/x/z.parquet"))
        assertEquals("c1/train", cs.r("data/x/y/z.parquet"))
        assertEquals("c1/", cs.r("other/z.parquet"))
        val q = idx(emptyList(), listOf("train"), Triple("c2", "train", "file-?.jsonl"))
        assertEquals("c2/train", q.r("file-1.jsonl"))
        assertEquals("/", q.r("file-12.jsonl"))
    }

    @Test fun normalizedListsAndFixedFieldsComeFromTheCore() {
        val cs = idx(listOf("", "b", "a", "b", ""), listOf("train", "", "test", "train"))
        assertEquals(listOf("b", "a"), cs.configs)
        assertEquals(listOf("train", "test"), cs.splits)
        assertEquals(
            listOf("2", "b", "a", "2", "train", "test"),
            CoreNative.configSplitFixed(arrayOf("", "b", "a", "b"), arrayOf("train", "", "test", "train"))
        )
        assertEquals(Pair(listOf("b", "a"), listOf("train", "test")), ConfigSplitIndex.parseConfigSplitFixed(listOf("2", "b", "a", "2", "train", "test")))
        // Short and odd field lists never throw: counts clamp to the available items, a non-numeric count reads as 0.
        assertEquals(Pair(emptyList<String>(), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(emptyList()))
        assertEquals(Pair(emptyList<String>(), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(listOf("x")))
        assertEquals(Pair(listOf("a"), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(listOf("2", "a")))
        assertEquals(Pair(listOf("a"), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(listOf("1", "a", "5")))
        assertEquals(Pair(listOf("a", "b"), listOf("train", "extra")), ConfigSplitIndex.parseConfigSplitFixed(listOf("2", "a", "b", "5", "train", "extra")))
        assertEquals(Pair(emptyList<String>(), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(listOf("-1", "s1")))
        assertEquals(Pair(listOf("a"), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(listOf("2147483647", "a")))
        assertEquals(Pair(emptyList<String>(), emptyList<String>()), ConfigSplitIndex.parseConfigSplitFixed(listOf("0", "0")))
    }

    @Test fun tieAndEdgeRulesComeFromTheCore() {
        // Equal literal count (4 each): the earlier pattern wins.
        val tie = idx(emptyList(), emptyList(), Triple("first", "s1", "*.csv"), Triple("second", "s2", "?*.csv"))
        assertEquals("first/s1", tie.r("a.csv"))
        assertEquals("first/s1", tie.r("///a.csv///"))
        // Patterns without a path or without a config are ignored.
        val ign = idx(emptyList(), emptyList(), Triple("c1", "s1", ""), Triple("", "s1", "data/*"), Triple("c3", "s1", "data/*"))
        assertEquals("c3/s1", ign.r("data/a.parquet"))
        // `*` stays in one segment; `**` crosses folders but not a line terminator; `?` is one character.
        val star = idx(emptyList(), emptyList(), Triple("c", "s1", "a*b"))
        assertEquals("c/s1", star.r("axxb"))
        assertEquals("/", star.r("ax/xb"))
        val any = idx(emptyList(), emptyList(), Triple("c", "s1", "a**b"))
        assertEquals("c/s1", any.r("a/x/b"))
        assertEquals("/", any.r("a\nb"))
        // Regex metacharacters in a glob are literal characters.
        val meta = idx(emptyList(), emptyList(), Triple("c", "s1", "data/[x]+(y){2}.parquet"))
        assertEquals("c/s1", meta.r("data/[x]+(y){2}.parquet"))
        assertEquals("/", meta.r("data/x+y.parquet"))
        // The longest served split name wins; a split matches with '-', '.' or '_' after it.
        val splits = idx(listOf("c"), listOf("train", "train-long"), Triple("c", "", "x/*"))
        assertEquals("c/train-long", splits.r("x/train-long-00000.parquet"))
        assertEquals("c/train-long", splits.r("x/train-long_000.parquet"))
        assertEquals("c/train", splits.r("x/train_long.parquet"))
        assertEquals("c/train", splits.r("x/train.jsonl"))
        assertEquals("c/", splits.r("x/test.csv"))
        // The last config folder wins.
        assertEquals("b/", idx(listOf("a", "b"), emptyList()).r("a/b/train.csv"))
    }

    @Test fun dataNameEdgeRulesComeFromTheCore() {
        assertTrue(ConfigSplitIndex.isDataName("TRAIN.CSV"))
        assertTrue(ConfigSplitIndex.isDataName("DATA.JSON.GZ"))
        assertTrue(ConfigSplitIndex.isDataName("data.csv.bz2"))
        assertTrue(ConfigSplitIndex.isDataName("a.ndjson"))
        assertTrue(ConfigSplitIndex.isDataName("a.parquet.zip"))
        assertFalse(ConfigSplitIndex.isDataName("data.json.gz.gz"))
        assertFalse(ConfigSplitIndex.isDataName("file.gz"))
        assertFalse(ConfigSplitIndex.isDataName(".csv"))
        assertFalse(ConfigSplitIndex.isDataName("data."))
        assertFalse(ConfigSplitIndex.isDataName(""))
    }
}
