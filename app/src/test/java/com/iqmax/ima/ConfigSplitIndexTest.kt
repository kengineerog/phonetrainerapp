package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Host JVM tests for [ConfigSplitIndex] (no Android classes): `gradle testDebugUnitTest`. */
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
}
