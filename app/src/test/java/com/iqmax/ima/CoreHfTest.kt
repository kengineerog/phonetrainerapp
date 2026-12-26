package com.iqmax.ima

import org.json.JSONArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests of the Rust core's Hugging Face tree parsing (v1.37.0, migration step 3a;
 * audit fixes v1.37.1), called through CoreNative against the host build of libima_core
 * (Gradle task buildCoreHost). The Rust crate has the same rules in appcore/src/hf.rs; these
 * tests check the JNI boundary, the flat row layout and the parity with the replaced Kotlin
 * loops (reproduced here with org.json as the oracle).
 */
class CoreHfTest {
    /** The replaced `Datasets.fetchTree` page loop (v1.36.1), kept here as the parity oracle. */
    private fun oldTreeRows(body: String): List<CoreNative.TreeFile> {
        val out = ArrayList<CoreNative.TreeFile>()
        runCatching {
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                if (o.optString("type") != "file") continue
                val lfs = o.optJSONObject("lfs")
                out.add(
                    CoreNative.TreeFile(
                        o.optString("path"),
                        lfs?.optLong("size", o.optLong("size", 0)) ?: o.optLong("size", 0),
                        lfs?.optString("oid", "") ?: "",
                        lfs != null
                    )
                )
            }
        }
        return out
    }

    /** The replaced `HfAuth.firstFile` (v1.36.1), kept here as the parity oracle. */
    private fun oldFirstFile(body: String): String = runCatching {
        val arr = JSONArray(body)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("type") != "file") continue
            val p = (o.opt("path") as? String ?: "").trim()
            if (p.isNotEmpty()) return p.take(512)
        }
        ""
    }.getOrElse { "" }

    @Test fun parseTreeMatchesTheReplacedKotlinLoop() {
        val samples = listOf(
            // directory entries, plain files, LFS files (real fineweb page shape), Trelis shape
            "[{\"type\":\"directory\",\"oid\":\"a\",\"size\":0,\"path\":\"data\"}," +
                "{\"type\":\"file\",\"oid\":\"b1\",\"size\":2146705281,\"lfs\":{\"oid\":\"3a0807726a8795de006571be5543f9b4fb405aefb5b00c11a9067184444cf355\",\"size\":2146705281,\"pointerSize\":135},\"path\":\"data/001_00004.parquet\"}," +
                "{\"type\":\"file\",\"oid\":\"b2\",\"size\":8,\"path\":\".gitignore\"}]",
            "[{\"type\":\"file\",\"oid\":\"1\",\"size\":2307,\"path\":\".gitattributes\"},{\"type\":\"file\",\"oid\":\"2\",\"size\":8,\"path\":\".gitignore\"},{\"type\":\"file\",\"oid\":\"3\",\"size\":1071,\"path\":\"LICENSE\"}]",
            // missing sizes, numeric strings, doubles, negative, null size, lfs without size
            "[{\"type\":\"file\",\"path\":\"no-size\"},{\"type\":\"file\",\"size\":\"12\",\"path\":\"str\"},{\"type\":\"file\",\"size\":1.9,\"path\":\"dbl\"},{\"type\":\"file\",\"size\":-5,\"path\":\"neg\"},{\"type\":\"file\",\"size\":null,\"path\":\"nul\"},{\"type\":\"file\",\"size\":500,\"lfs\":{\"oid\":\"ab\"},\"path\":\"lfsnosize\"},{\"type\":\"file\",\"size\":7,\"lfs\":null,\"path\":\"lfsnull\"}]",
            // other types, non-object element stops the page (earlier rows stay)
            "[{\"path\":\"unknown\"},{\"type\":null,\"path\":\"x\"},{\"type\":5,\"path\":\"y\"},{\"type\":\"file\",\"path\":\"ok\"},\"oops\",{\"type\":\"file\",\"path\":\"after\"}]",
            // invalid bodies
            "", "garbage", "{}", "[]"
        )
        for (body in samples) {
            assertEquals(body.take(80), oldTreeRows(body), CoreNative.parseTree(body))
        }
        assertTrue(CoreNative.parseTree("garbage").isEmpty())
        // The real page-2 row of fineweb goes through the JNI boundary unchanged.
        val one = CoreNative.parseTree("[{\"type\":\"file\",\"oid\":\"e3\",\"size\":2146705281,\"lfs\":{\"oid\":\"3a0807726a8795de006571be5543f9b4fb405aefb5b00c11a9067184444cf355\",\"size\":2146705281,\"pointerSize\":135},\"xetHash\":\"6c9b\",\"path\":\"data/CC-MAIN-2014-23/001_00004.parquet\"}]")
        assertEquals(listOf(CoreNative.TreeFile("data/CC-MAIN-2014-23/001_00004.parquet", 2_146_705_281L, "3a0807726a8795de006571be5543f9b4fb405aefb5b00c11a9067184444cf355", true)), one)
    }

    @Test fun flatRowLayoutIsLossless() {
        // A path with a tab, a newline and a backslash survives the flat 4-field row layout,
        // and a field that looks like a number or a flag stays text.
        val body = "[{\"type\":\"file\",\"size\":3,\"path\":\"dir/tab\\there\\nnew\\\\x\",\"lfs\":{\"oid\":\"a\\tb\",\"size\":3}}]"
        val rows = CoreNative.parseTree(body)
        assertEquals(1, rows.size)
        assertEquals("dir/tab\there\nnew\\x", rows[0].path)
        assertEquals("a\tb", rows[0].sha256)
        assertEquals(3L, rows[0].size)
        assertTrue(rows[0].lfs)
        assertFalse(CoreNative.parseTree("[{\"type\":\"file\",\"path\":\"plain\"}]")[0].lfs)
        val plain = CoreNative.parseTree("[{\"type\":\"file\",\"size\":1,\"path\":\"1\"}]")
        assertEquals(CoreNative.TreeFile("1", 1L, "", false), plain[0])
        // A path made only of digits is not mistaken for a size field.
        assertEquals(oldTreeRows(body), rows)
    }

    @Test fun firstFileMatchesTheReplacedKotlinOracle() {
        val cases = listOf(
            "[{\"type\":\"directory\",\"path\":\"data\"},{\"type\":\"file\",\"path\":\"data/train.parquet\"},{\"type\":\"file\",\"path\":\"other\"}]",
            "[{\"type\":\"directory\",\"path\":\"data\"}]",
            "[]", "garbage",
            "[{\"type\":\"file\",\"path\":\"   \"},{\"type\":\"file\"}]",
            "[{\"type\":\"file\",\"path\":\" a.txt \"}]",
            "[\"x\",{\"type\":\"file\",\"path\":\"b.txt\"}]",
            "[{\"type\":\"file\",\"path\":5},{\"type\":\"file\",\"path\":\"c.txt\"}]",
            // Non-breaking spaces: Kotlin String.trim() removes all three (NBSP, figure space, narrow NBSP).
            "[{\"type\":\"file\",\"path\":\"\u00A0a.txt\u202F\"}]",
            "[{\"type\":\"file\",\"path\":\"\u2007\u3000  \"}]",
            "[{\"type\":\"file\",\"path\":\"\t\u00A0x y\u2007\n\"}]"
        )
        for (body in cases) assertEquals(body, oldFirstFile(body), HfAuth.firstFile(body))
        // A trailing non-breaking space kept by Java trim but removed by Kotlin trim: the old and
        // new code agree on "a.txt", never "a.txt\u00A0".
        assertEquals("a.txt", HfAuth.firstFile("[{\"type\":\"file\",\"path\":\"\u00A0a.txt\u00A0\"}]"))
        // 512-unit cut: the oracle matches for plain text.
        val long = "[{\"type\":\"file\",\"path\":\"" + "p".repeat(600) + "\"}]"
        assertEquals(oldFirstFile(long), CoreNative.firstFile(long))
        assertEquals("p".repeat(512), CoreNative.firstFile(long))
        // Cut inside a surrogate pair: the old Kotlin take(512) ended in a lone high surrogate;
        // the Rust core returns U+FFFD for the broken pair (deliberate, documented).
        val emoji = "[{\"type\":\"file\",\"path\":\"" + "e".repeat(511) + "\uD83D\uDE00tail\"}]"
        assertEquals("e".repeat(511) + "\uFFFD", CoreNative.firstFile(emoji))
        assertEquals("e".repeat(511) + "\uD83D", oldFirstFile(emoji))
    }
}
