package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Host JVM tests of the Rust core's Hugging Face metadata and search parsing (v1.38.0,
 * migration step 3b; metadata read typed in v1.41.0, step 4a), called through CoreNative
 * against the host build of libima_core (Gradle task buildCoreHost). The Rust crate has the same
 * rules in appcore/src/hfmeta.rs; these tests check the JNI boundary (flat fields, v1.41.0) and
 * the parity with the replaced Kotlin code, reproduced here with org.json as the oracle
 * (Datasets.search and the pure part of Datasets.fetchMeta of v1.37.1).
 */
class CoreMetaTest {
    /** The replaced `Datasets.search` loop (v1.37.1), kept here as the parity oracle. */
    private fun oldSearch(body: String): JSONArray {
        val out = JSONArray()
        runCatching {
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.put(JSONObject().put("id", o.optString("id")).put("downloads", o.optLong("downloads")).put("likes", o.optLong("likes")))
            }
        }
        return out
    }

    /** The replaced pure part of `Datasets.fetchMeta` (v1.37.1), kept here as the parity oracle. */
    private fun oldMeta(id: String, body: String, sbody: String): JSONObject {
        val o = JSONObject(body)
        val card = o.optJSONObject("cardData") ?: JSONObject()
        val license = card.optString("license", "") + (if (card.optJSONArray("license_name") != null) "" else "")
        val cardCfg = LinkedHashSet<String>()
        val cardSpl = LinkedHashSet<String>()
        val cfgFiles = JSONArray()
        val cfgs = card.optJSONArray("configs")
        if (cfgs != null) for (i in 0 until cfgs.length()) {
            val c = cfgs.optJSONObject(i) ?: continue
            val name = c.optString("config_name", c.optString("name", ""))
            if (name.isNotEmpty()) cardCfg.add(name)
            val dfs = c.optJSONArray("data_files")
            if (dfs != null) for (j in 0 until dfs.length()) {
                val d = dfs.optJSONObject(j) ?: continue
                val p = d.optString("path", "")
                val s = d.optString("split", "")
                if (name.isNotEmpty() && p.isNotEmpty()) cfgFiles.put(JSONObject().put("config", name).put("split", s).put("path", p))
                if (s.isNotEmpty()) cardSpl.add(s)
            }
        }
        val addInfo: (JSONObject) -> Unit = { di ->
            val name = di.optString("config_name", "")
            if (name.isNotEmpty()) cardCfg.add(name)
            val sp = di.optJSONArray("splits")
            if (sp != null) for (j in 0 until sp.length()) {
                val s = sp.optJSONObject(j)?.optString("name", "") ?: ""
                if (s.isNotEmpty()) cardSpl.add(s)
            }
        }
        val diArr = card.optJSONArray("dataset_info")
        if (diArr != null) for (i in 0 until diArr.length()) diArr.optJSONObject(i)?.let(addInfo)
        card.optJSONObject("dataset_info")?.let(addInfo)
        val srvCfg = LinkedHashSet<String>()
        val srvSpl = LinkedHashSet<String>()
        runCatching {
            val arr = JSONObject(sbody).optJSONArray("splits") ?: JSONArray()
            for (i in 0 until arr.length()) {
                val s = arr.optJSONObject(i) ?: continue
                val c = s.optString("config", ""); val sp = s.optString("split", "")
                if (c.isNotEmpty()) srvCfg.add(c)
                if (sp.isNotEmpty()) srvSpl.add(sp)
            }
        }
        val cfgNames = LinkedHashSet<String>().apply { addAll(srvCfg); addAll(cardCfg) }
        val splNames = LinkedHashSet<String>().apply { addAll(srvSpl); addAll(cardSpl) }
        return JSONObject()
            .put("ok", true).put("id", id).put("sha", o.optString("sha", o.optString("lastModified", "")))
            .put("license", if (license.isEmpty()) "(not declared in cardData)" else license)
            .put("gated", o.optString("gated", "false"))
            .put("lastModified", o.optString("lastModified", ""))
            .put("downloads", o.optInt("downloads", 0))
            .put("configs", JSONArray(cfgNames))
            .put("splits", JSONArray(splNames))
            .put("configFiles", cfgFiles)
    }

    /** What the old `fetchMeta` returned for these bodies: the object, or the parse error object. */
    private fun oldMetaResult(id: String, body: String, splits: String): JSONObject =
        runCatching { oldMeta(id, body, splits) }.getOrElse { JSONObject().put("ok", false).put("error", "parse error") }

    private fun searchView(arr: JSONArray): String {
        val sb = StringBuilder()
        for (i in 0 until arr.length()) {
            if (i > 0) sb.append('\n')
            val o = arr.optJSONObject(i) ?: continue
            sb.append(o.optString("id")).append('|').append(o.optLong("downloads")).append('|').append(o.optLong("likes"))
        }
        return sb.toString()
    }

    private fun listOfStrings(a: JSONArray?): String {
        val sb = StringBuilder()
        if (a != null) for (i in 0 until a.length()) { if (i > 0) sb.append('\n'); sb.append(a.optString(i)) }
        return sb.toString()
    }

    /** Canonical text of a metadata result: same fields, same order for lists; error text for errors. */
    private fun metaView(m: JSONObject): String {
        if (!m.optBoolean("ok")) return "error:" + m.optString("error")
        val sb = StringBuilder()
        sb.append(m.optString("id")).append('\n').append(m.optString("sha")).append('\n').append(m.optString("license")).append('\n')
            .append(m.optString("gated")).append('\n').append(m.optString("lastModified")).append('\n').append(m.optInt("downloads")).append('\n')
        sb.append(listOfStrings(m.optJSONArray("configs"))).append("\n--\n")
        sb.append(listOfStrings(m.optJSONArray("splits"))).append("\n--\n")
        val cf = m.optJSONArray("configFiles")
        if (cf != null) for (i in 0 until cf.length()) {
            if (i > 0) sb.append('\n')
            val f = cf.optJSONObject(i) ?: continue
            sb.append(f.optString("config")).append('|').append(f.optString("split")).append('|').append(f.optString("path"))
        }
        return sb.toString()
    }

    /** Canonical text of a typed metadata result: same format as the oracle's metaView. */
    private fun metaView(m: Datasets.Meta): String {
        if (!m.ok) return "error:" + m.error
        val sb = StringBuilder()
        sb.append(m.id).append('\n').append(m.sha).append('\n').append(m.license).append('\n')
            .append(m.gated).append('\n').append(m.lastModified).append('\n').append(m.downloads).append('\n')
        sb.append(m.configs.joinToString("\n")).append("\n--\n")
        sb.append(m.splits.joinToString("\n")).append("\n--\n")
        sb.append(m.configFiles.joinToString("\n") { it.config + "|" + it.split + "|" + it.path })
        return sb.toString()
    }

    @Test fun searchRowsMatchTheReplacedKotlinLoop() {
        val samples = listOf(
            // real catalogue response shape (api/datasets?search=fineweb, trimmed fields)
            "[{\"_id\":\"6a153f136ea5882878c26693\",\"id\":\"anisoleai/fineweb-tokenized\",\"author\":\"anisoleai\",\"disabled\":false,\"gated\":false,\"downloads\":990558,\"likes\":26,\"private\":false}," +
                "{\"id\":\"HuggingFaceFW/fineweb\",\"downloads\":123456,\"likes\":4,\"gated\":\"manual\"}]",
            // count forms: numeric string, double, negative, missing, id missing or non-string
            "[{\"id\":\"a/b\",\"downloads\":\"12\",\"likes\":1.9},{\"id\":\"neg\",\"downloads\":-5},{\"downloads\":7},{\"id\":5,\"likes\":3},{\"id\":null,\"likes\":true}]",
            // a non-object element stops the page and keeps the rows before it
            "[{\"id\":\"one\"},{\"id\":\"two\",\"downloads\":2},\"oops\",{\"id\":\"three\"}]",
            // invalid bodies
            "", "garbage", "{}", "null", "123", "[]"
        )
        for (body in samples) {
            assertEquals(body.take(80), searchView(oldSearch(body)), searchView(Datasets.searchRowsOf(body)))
        }
        assertEquals(0, Datasets.searchRowsOf("garbage").length())
        // The rows have the same keys and value types as Datasets.search built before (Long counts).
        val rows = Datasets.searchRowsOf("[{\"id\":\"a/b\",\"downloads\":12,\"likes\":3}]")
        assertEquals(1, rows.length())
        assertEquals("a/b", rows.getJSONObject(0).getString("id"))
        assertTrue(rows.getJSONObject(0).get("downloads") is Long)
        assertEquals(12L, rows.getJSONObject(0).getLong("downloads"))
    }

    @Test fun metaFromBodiesMatchesTheReplacedKotlinOracle() {
        val wikitext = "{\"_id\":\"x\",\"id\":\"Salesforce/wikitext\",\"sha\":\"b08601e04326c79dfdd32d625aee71d232d685c3\",\"lastModified\":\"2024-01-04T16:49:18.000Z\",\"gated\":false,\"downloads\":4492747," +
            "\"cardData\":{\"license\":[\"cc-by-sa-3.0\",\"gfdl\"]," +
            "\"configs\":[{\"config_name\":\"wikitext-2-v1\",\"data_files\":[{\"split\":\"train\",\"path\":\"wikitext-2-v1/train-*.parquet\"},{\"split\":\"test\",\"path\":\"wikitext-2-v1/test-*.parquet\"}]}," +
            "{\"config_name\":\"wikitext-103-v1\",\"data_files\":[{\"split\":\"train\",\"path\":\"wikitext-103-v1/train-*.parquet\"}]}]," +
            "\"dataset_info\":[{\"config_name\":\"wikitext-2-v1\",\"splits\":[{\"name\":\"train\"},{\"name\":\"test\"},{\"name\":\"validation\"}]}]}}"
        val wikitextSplits = "{\"splits\":[{\"dataset\":\"Salesforce/wikitext\",\"config\":\"wikitext-103-v1\",\"split\":\"train\"},{\"dataset\":\"Salesforce/wikitext\",\"config\":\"wikitext-2-v1\",\"split\":\"validation\"}," +
            "{\"dataset\":\"Salesforce/wikitext\",\"config\":\"served-extra\",\"split\":\"test\"},{\"config\":\"wikitext-103-v1\",\"split\":\"train\"}]}"
        val lmsys = "{\"id\":\"lmsys/lmsys-chat-1m\",\"sha\":\"200748d9d3cd\",\"gated\":\"auto\",\"downloads\":12634," +
            "\"cardData\":{\"configs\":[{\"config_name\":\"default\",\"data_files\":[{\"split\":\"train\",\"path\":\"data/*.parquet\"}]}]," +
            "\"dataset_info\":{\"config_name\":\"default\",\"splits\":[{\"name\":\"train\"}]}}}"
        val lmsysSplits = "{\"splits\":[{\"config\":\"default\",\"split\":\"train\"}]}"
        val trelis = "{\"id\":\"Trelis/tiny-shakespeare\",\"sha\":\"2225a567\",\"gated\":false,\"downloads\":4689,\"cardData\":{\"tags\":[\"text-generation\"]}}"
        val fallback = "{\"lastModified\":\"2024-01-04\",\"sha\":null,\"gated\":true,\"downloads\":12.7,\"cardData\":{\"configs\":[{\"name\":\"alt\",\"data_files\":[{\"path\":\"a.parquet\"}]}," +
            "{\"config_name\":null,\"name\":\"alt2\",\"data_files\":[]},\"oops\"]}}"
        val fallbackSplits = "{\"splits\":[{\"config\":\"srv\",\"split\":null},\"junk\",{\"config\":5,\"split\":\"s\"}]}"
        val zero = "{\"id\":\"z\",\"sha\":\"\",\"lastModified\":\"2024-01-04\",\"cardData\":{\"license\":null,\"configs\":[]}}"
        val cases = listOf(
            Triple("Salesforce/wikitext", wikitext, wikitextSplits),
            Triple("lmsys/lmsys-chat-1m", lmsys, lmsysSplits),
            Triple("Trelis/tiny-shakespeare", trelis, "{\"error\":\"Dataset not found\"}"),
            Triple("alt/fallback", fallback, fallbackSplits),
            Triple("z/zero", zero, ""),
            Triple("x/nonobject-card", "{\"id\":\"x\",\"cardData\":\"nope\",\"gated\":null}", "garbage")
        )
        for ((id, body, splits) in cases) {
            val want = oldMetaResult(id, body, splits)
            val got = Datasets.metaFromBodies(id, body, splits)
            assertEquals(id, metaView(want), metaView(got))
            assertEquals(id + " ok", want.optBoolean("ok"), got.ok)
        }
        // Spot values of the real wikitext shape: served names first, card names fill gaps.
        val m = Datasets.metaFromBodies("Salesforce/wikitext", wikitext, wikitextSplits)
        assertTrue(m.ok)
        assertEquals("Salesforce/wikitext", m.id)
        assertEquals("b08601e04326c79dfdd32d625aee71d232d685c3", m.sha)
        assertEquals("false", m.gated)
        assertEquals("2024-01-04T16:49:18.000Z", m.lastModified)
        assertEquals("", m.error)
        assertEquals(listOf("wikitext-103-v1", "wikitext-2-v1", "served-extra"), m.configs)
        assertEquals(listOf("train", "validation", "test"), m.splits)
        assertEquals(3, m.configFiles.size)
        assertEquals(Datasets.Meta.ConfigFile("wikitext-2-v1", "train", "wikitext-2-v1/train-*.parquet"), m.configFiles[0])
        assertEquals("[\"cc-by-sa-3.0\",\"gfdl\"]", m.license)
        assertEquals(4492747, m.downloads)
        // configSplitIndex reads the Rust-built object unchanged.
        val cs = Datasets.configSplitIndex(m)
        assertEquals(listOf("wikitext-103-v1", "wikitext-2-v1", "served-extra"), cs.configs)
        assertEquals(listOf("train", "validation", "test"), cs.splits)
        assertEquals(Pair("wikitext-2-v1", "train"), cs.resolve("wikitext-2-v1/train-00000-of-00001.parquet"))
        assertEquals(Pair("wikitext-2-v1", "test"), cs.resolve("wikitext-2-v1/test-00000-of-00001.parquet"))
        assertEquals(Pair("wikitext-103-v1", "train"), cs.resolve("wikitext-103-v1/train-00000-of-00002.parquet"))
    }

    @Test fun metaInvalidBodiesGiveParseError() {
        for (body in listOf("", "garbage", "[1,2]", "null", "   ", "{\"a\":}")) {
            val got = Datasets.metaFromBodies("x/y", body, "garbage")
            assertEquals(Datasets.Meta(ok = false, error = "parse error"), got)
            assertEquals(body, metaView(JSONObject().put("ok", false).put("error", "parse error")), metaView(got))
            assertEquals(body, metaView(oldMetaResult("x/y", body, "garbage")), metaView(got))
        }
        // A valid body with a broken splits body is fine and has no served names.
        val got = Datasets.metaFromBodies("z/z", "{\"id\":\"z\"}", "garbage")
        assertTrue(got.ok)
        assertEquals(0, got.configs.size)
        assertEquals(0, got.splits.size)
        assertEquals(0, got.configFiles.size)
    }

    @Test fun metaFieldsPinTheFlatJniLayout() {
        val body = "{\"id\":\"org/ds\",\"sha\":\"abc\",\"gated\":false,\"downloads\":7,\"lastModified\":\"2024\"," +
            "\"cardData\":{\"license\":\"mit\",\"configs\":[{\"config_name\":\"main\",\"data_files\":[" +
            "{\"path\":\"data/train-*.parquet\",\"split\":\"train\"},{\"path\":\"data/test.parquet\",\"split\":\"test\"}]}]}}"
        val splits = "{\"splits\":[{\"config\":\"served\",\"split\":\"validation\"},{\"config\":\"main\",\"split\":\"train\"}]}"
        val f = CoreNative.metaFields("org/ds", body, splits)
        assertEquals(listOf("org/ds", "abc", "mit", "false", "2024", "7"), f.subList(0, 6))
        assertEquals(listOf("2", "served", "main", "3", "validation", "train", "test", "2",
            "main", "train", "data/train-*.parquet", "main", "test", "data/test.parquet"), f.subList(6, f.size))
        assertEquals(20, f.size)
        // Empty result = the metadata body is not a JSON object (or the call failed); no fields.
        assertEquals(emptyList<String>(), CoreNative.metaFields("org/ds", "garbage", splits))
        assertEquals(emptyList<String>(), CoreNative.metaFields("org/ds", "[1]", ""))
        // Valid body, failed splits request: header with defaults, then three zero counts.
        val t = CoreNative.metaFields("Trelis/tiny-shakespeare",
            "{\"id\":\"Trelis/tiny-shakespeare\",\"sha\":\"s\",\"gated\":false,\"downloads\":4689,\"cardData\":{\"tags\":[\"text-generation\"]}}", "")
        assertEquals(listOf("Trelis/tiny-shakespeare", "s", "(not declared in cardData)", "false", "", "4689", "0", "0", "0"), t)
    }

    @Test fun metaFromFieldsIsFailSafeOnShortAndOddLists() {
        val head = listOf("org/ds", "abc", "mit", "false", "2024", "7")
        // Fewer than 6 fields (empty = unparseable body or failed call) is the parse error result.
        for (n in 0..5) assertEquals(Datasets.Meta(ok = false, error = "parse error"), Datasets.metaFromFields(List(n) { "x" }))
        // Header only: header fields kept, absent counts read as 0, lists empty.
        assertEquals(Datasets.Meta(ok = true, id = "org/ds", sha = "abc", license = "mit", gated = "false",
            lastModified = "2024", downloads = 7), Datasets.metaFromFields(head))
        // Non-numeric downloads and counts read as 0; negative counts read as 0.
        assertEquals(Datasets.Meta(ok = true, id = "org/ds", sha = "abc", license = "mit", gated = "false",
            lastModified = "2024", downloads = 0), Datasets.metaFromFields(listOf("org/ds", "abc", "mit", "false", "2024", "x") + "x"))
        val neg = Datasets.metaFromFields(head + listOf("-2", "1", "train", "-5"))
        assertEquals(emptyList<String>(), neg.configs)
        assertEquals(listOf("train"), neg.splits)
        assertEquals(emptyList<Datasets.Meta.ConfigFile>(), neg.configFiles)
        // Huge counts are capped to the list size and consume only real fields (no long loop, no throw);
        // a count slot read as an item is harmless for a broken core result.
        val big = Datasets.metaFromFields(head + listOf("999999999", "c1", "999999999", "s1"))
        assertEquals(listOf("c1", "999999999", "s1"), big.configs)
        assertEquals(emptyList<String>(), big.splits)
        assertEquals(emptyList<Datasets.Meta.ConfigFile>(), big.configFiles)
        // A list truncated inside the config file triples and a trailing extra field never throw.
        val cut = Datasets.metaFromFields(head + listOf("0", "0", "2", "main", "train"))
        assertEquals(listOf(Datasets.Meta.ConfigFile("main", "train", ""), Datasets.Meta.ConfigFile("", "", "")), cut.configFiles)
        val odd = Datasets.metaFromFields(head + listOf("0", "0", "0", "extra"))
        assertTrue(odd.ok)
        assertEquals(emptyList<String>(), odd.configs)
        assertEquals(emptyList<Datasets.Meta.ConfigFile>(), odd.configFiles)
    }
}
