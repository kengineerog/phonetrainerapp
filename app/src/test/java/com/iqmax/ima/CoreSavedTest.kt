package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests of the Rust core's saved Datasets-tab JSON (v1.39.0, migration step 3c),
 * called through CoreNative against the host build of libima_core (Gradle task buildCoreHost).
 * The Rust crate has the same rules in appcore/src/prefs.rs; these tests check the JNI
 * boundary and the parity with the replaced Kotlin code, reproduced here with org.json as the
 * oracle (DatasetsResults and the stored JSON parts of DatasetSummary of v1.38.1).
 */
class CoreSavedTest {
    // ---- replaced DatasetsResults code (v1.38.1), kept as the parity oracle ----

    private fun oldIntOf(o: JSONObject, key: String): Int {
        val v = o.opt(key) as? Number ?: return 0
        val d = v.toDouble()
        return if (d.isFinite()) d.coerceIn(0.0, 1_000_000_000.0).toInt() else 0
    }

    private fun oldClamped(r: DatasetsResults.Results): DatasetsResults.Results = r.copy(
        query = r.query.trim().take(200),
        savedAt = r.savedAt.coerceAtLeast(0L),
        rows = r.rows.map {
            DatasetsResults.Row(it.id.trim().take(200), it.downloads.coerceIn(0, 1_000_000_000), it.likes.coerceIn(0, 1_000_000_000))
        }.filter { it.id.isNotEmpty() }.distinctBy { it.id }.take(20)
    )

    private fun oldFromSearch(query: String, arr: JSONArray, savedAt: Long): DatasetsResults.Results {
        val list = ArrayList<DatasetsResults.Row>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.opt("id") as? String ?: continue
            list.add(DatasetsResults.Row(id, oldIntOf(o, "downloads"), oldIntOf(o, "likes")))
        }
        return oldClamped(DatasetsResults.Results(query = query, savedAt = savedAt, rows = list))
    }

    private fun oldToJson(r: DatasetsResults.Results): String {
        val c = oldClamped(r)
        val a = JSONArray()
        for (row in c.rows) a.put(JSONObject().put("id", row.id).put("downloads", row.downloads).put("likes", row.likes))
        return JSONObject().put("query", c.query).put("savedAt", c.savedAt).put("rows", a).toString()
    }

    private fun oldStr(o: JSONObject, key: String, maxLen: Int): String {
        val v = o.opt(key)
        return if (v is String) v.trim().take(maxLen) else ""
    }

    private fun oldFromJson(json: String?): DatasetsResults.Results {
        val d = DatasetsResults.Results()
        if (json.isNullOrEmpty()) return d
        val o = runCatching { JSONObject(json) }.getOrNull() ?: return d
        val list = ArrayList<DatasetsResults.Row>()
        val arr = o.optJSONArray("rows")
        if (arr != null) for (i in 0 until arr.length()) {
            val ro = arr.optJSONObject(i) ?: continue
            val id = ro.opt("id")
            if (id !is String) continue
            list.add(DatasetsResults.Row(id, oldIntOf(ro, "downloads"), oldIntOf(ro, "likes")))
        }
        val savedAt = when (val v = o.opt("savedAt")) { is Long -> v; is Int -> v.toLong(); else -> 0L }
        return oldClamped(DatasetsResults.Results(query = oldStr(o, "query", 200), savedAt = savedAt, rows = list))
    }

    // ---- replaced DatasetSummary stored JSON (v1.38.1), kept as the parity oracle ----

    private fun oldSummaryFromJson(text: String): DatasetSummary.Summary = runCatching {
        val o = JSONObject(text)
        val id = o.opt("id") as? String ?: return DatasetSummary.Summary()
        val gated = o.opt("gated") as? String ?: ""
        DatasetSummary.Summary(id.trim().take(200), o.optInt("files", 0).coerceAtLeast(0), o.optLong("bytes", 0L).coerceAtLeast(0L), gated.trim().take(20), o.optLong("savedAt", 0L).coerceAtLeast(0L))
    }.getOrElse { DatasetSummary.Summary() }

    private fun oldSummaryToJson(s: DatasetSummary.Summary): String =
        JSONObject().put("id", s.id).put("files", s.files).put("bytes", s.bytes).put("gated", s.gated).put("savedAt", s.savedAt).toString()

    private fun oldMetaFromJson(text: String): DatasetSummary.Meta = runCatching {
        val o = JSONObject(text)
        val id = o.opt("id") as? String ?: return DatasetSummary.Meta()
        val gated = o.opt("gated") as? String ?: ""
        val sha = o.opt("sha") as? String ?: ""
        DatasetSummary.Meta(id.trim().take(200), gated.trim().take(20), sha.trim().take(64))
    }.getOrElse { DatasetSummary.Meta() }

    private fun oldMetaToJson(m: DatasetSummary.Meta): String = JSONObject().put("id", m.id).put("gated", m.gated).put("sha", m.sha).toString()

    // ---- tests ----

    @Test fun resultsFromSearchMatchesTheOldKotlin() {
        val bodies = listOf(
            """
                [
                  {"id":"  HuggingFaceFW/fineweb  ","downloads":123,"likes":4},
                  {"id":"HuggingFaceFW/fineweb","downloads":9,"likes":9},
                  {"id":"   ","downloads":5},
                  {"downloads":7},
                  {"id":5,"downloads":9},
                  {"id":"a/b","downloads":-3,"likes":2500000000},
                  {"id":"c/d","downloads":"12","likes":1.9},
                  {"id":"e/f","downloads":3000000000,"likes":true},
                  {"id":"g/h","downloads":null,"likes":2.9},
                  42, "x", [1]
                ]
            """.trimIndent(),
            (0 until 25).joinToString(",", "[", "]") { """{"id":"org/ds-$it","downloads":$it,"likes":${25 - it}}""" },
            """[{"id":"${"x".repeat(260)}","downloads":7}]""",
            """[{"id":"😀😀","downloads":1}]""",
            "[]", "{}", "garbage", "", "null",
            """[{"id":"q","downloads":9223372036854775807,"likes":-9223372036854775808}]"""
        )
        for (body in bodies) {
            // The v1.38.1 composed path: Datasets.search = searchRowsOf(body) (Rust hfmeta since
            // v1.38.0, pinned against the old org.json loop by CoreMetaTest), then fromSearch.
            val arr = Datasets.searchRowsOf(body)
            for (q in listOf("", " fineweb ", "q".repeat(260))) {
                val want = oldFromSearch(q, arr, 1_700_000_000_000L)
                val got = DatasetsResults.fromSearch(q, body, 1_700_000_000_000L)
                assertEquals("body=${body.take(40)} q=${q.take(10)}", want, got)
            }
        }
        // Numeric-string counts are read by the 64-bit reader (hfmeta::search_rows), decimals
        // truncate toward zero; a numeric id becomes its JSON text.
        val body = """[{"id":"a","downloads":"12","likes":" 3 "},{"id":"b","downloads":1.9,"likes":-0.5},{"id":7,"downloads":"x"}]"""
        assertEquals(oldFromSearch("q", Datasets.searchRowsOf(body), 9L), DatasetsResults.fromSearch("q", body, 9L))
        assertEquals(
            listOf(DatasetsResults.Row("a", 12, 3), DatasetsResults.Row("b", 1, 0), DatasetsResults.Row("7", 0, 0)),
            DatasetsResults.fromSearch("q", body, 9L).rows
        )
    }

    @Test fun resultsJsonMatchesTheOldKotlin() {
        val unclamped = DatasetsResults.Results(
            "  q  ", -9L,
            listOf(
                DatasetsResults.Row(" a ", -1, 2_000_000_000), DatasetsResults.Row("a", 5, 5),
                DatasetsResults.Row("   ", 1, 1), DatasetsResults.Row("b", DatasetsResults.MAX_COUNT, 0)
            )
        )
        assertEquals(oldFromJson(oldToJson(unclamped)), oldFromJson(DatasetsResults.toJson(unclamped)))
        assertEquals(oldClamped(unclamped), oldFromJson(DatasetsResults.toJson(unclamped)))
        // Quotes and newlines survive the round trip through the Rust-built JSON text.
        val tricky = DatasetsResults.Results("a\"b", 3L, listOf(DatasetsResults.Row("x\ny", 1, 2)))
        assertEquals(tricky, oldFromJson(DatasetsResults.toJson(tricky)))
        assertEquals(tricky, DatasetsResults.fromJson(DatasetsResults.toJson(tricky)))

        val cases = listOf(
            null, "", "not json", "[1, 2]", "null", "{}",
            """{"query": 5, "savedAt": "x", "rows": [{"id": 7}, {"id": "ok", "downloads": "many", "likes": 3}, 42]}""",
            """{"query": "q", "savedAt": -5, "rows": [{"id": "  a  ", "downloads": 1.9, "likes": -2}]}""",
            """{"rows": [{"id": "big", "downloads": 3000000000, "likes": 7}]}""",
            """{"query":"  spaced  ","savedAt":5000000000,"rows":[{"id":"x","downloads":1,"likes":2},{"id":"x","downloads":3,"likes":4}]}""",
            """{"query":"q","savedAt":5.5,"rows":[]}""",
            """{"query":"${"q".repeat(260)}","savedAt":12,"rows":[{"id":"${"y".repeat(260)}","downloads":4}]}""",
            oldToJson(DatasetsResults.Results("rt", 77L, listOf(DatasetsResults.Row("r/1", 5, 6), DatasetsResults.Row("r/2", 0, 1))))
        )
        for (json in cases) {
            val want = oldFromJson(json)
            val got = DatasetsResults.fromJson(json)
            assertEquals("json=${json?.take(50)}", want, got)
            assertEquals("json=${json?.take(50)}", oldFromJson(oldToJson(want)), got)
        }
    }

    @Test fun summaryAndMetaJsonMatchTheOldKotlin() {
        val s = DatasetSummary.Summary(" Trelis/tiny-shakespeare ", 3, 1200008L, " false ", 123L)
        assertEquals(oldSummaryFromJson(oldSummaryToJson(DatasetSummary.Summary("Trelis/tiny-shakespeare", 3, 1200008L, "false", 123L))), DatasetSummary.fromJson(DatasetSummary.toJson(s)))
        val summaries = listOf(
            "", "garbage", "[]", """{"id": 5}""",
            """{"id":"x","files":-3,"bytes":-9,"gated":7,"savedAt":-1}""",
            """{"id":" ${"i".repeat(260)} ","files":7,"bytes":123456789012,"gated":" ${"g".repeat(30)} ","savedAt":9}""",
            """{"id":"y","files":"12","bytes":"1.9","gated":"true","savedAt":5000000000}""",
            oldSummaryToJson(s), oldSummaryToJson(DatasetSummary.Summary("a\"b", 0, 0L, "", 0L))
        )
        for (json in summaries) {
            val want = oldSummaryFromJson(json)
            val got = DatasetSummary.fromJson(json)
            assertEquals("summary=$json", want, got)
            assertEquals("summary=$json", oldSummaryFromJson(oldSummaryToJson(want)), got)
        }
        assertEquals(listOf(DatasetSummary.Summary("x", 0, 0L, "", 0L)), listOf(DatasetSummary.fromJson("""{"id":"x","files":-3,"bytes":-9,"gated":7,"savedAt":-1}""")))
        val m = DatasetSummary.Meta(" lmsys/lmsys-chat-1m ", " manual ", " 200748d9d3cd ")
        assertEquals(oldMetaFromJson(oldMetaToJson(DatasetSummary.Meta("lmsys/lmsys-chat-1m", "manual", "200748d9d3cd"))), DatasetSummary.metaFromJson(DatasetSummary.metaToJson(m)))
        val metas = listOf(
            "", "garbage", "[]", """{"id": 7}""",
            """{"id":"y","gated":true,"sha":9}""",
            """{"id":" z ","gated":" auto ","sha":"${"a".repeat(80)}"}""",
            oldMetaToJson(DatasetSummary.Meta("x", "false", "")), oldMetaToJson(m)
        )
        for (json in metas) {
            val want = oldMetaFromJson(json)
            val got = DatasetSummary.metaFromJson(json)
            assertEquals("meta=$json", want, got)
            assertEquals("meta=$json", oldMetaFromJson(oldMetaToJson(want)), got)
        }
    }
}
