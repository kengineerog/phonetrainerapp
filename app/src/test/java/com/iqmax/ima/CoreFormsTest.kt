package com.iqmax.ima

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests of the Rust core's saved screen-form JSON (v1.40.0, migration step 3d),
 * called through CoreNative against the host build of libima_core (Gradle task buildCoreHost).
 * The Rust crate has the same rules in appcore/src/forms.rs; these tests check the JNI boundary
 * and the parity with the replaced Kotlin org.json code (v1.39.1), kept below as the oracle:
 * the old `PrefsJson.str`, the five `fromJson`/`toJson` pairs and `TrainingForm.configJson`.
 * The corpus is ASCII: Kotlin `take` can split a UTF-16 pair, while the core cuts with U+FFFD
 * like the earlier steps (covered in the Rust tests).
 */
class CoreFormsTest {
    // ---- replaced v1.39.1 code, kept as the parity oracle ----

    private fun oldStr(o: JSONObject, key: String, maxLen: Int): String {
        val v = o.opt(key)
        return if (v is String) v.trim().take(maxLen) else ""
    }

    private fun orNull(json: String?): JSONObject? {
        if (json.isNullOrEmpty()) return null
        return runCatching { JSONObject(json) }.getOrNull()
    }

    private fun oldDatasetsFromJson(json: String?): DatasetsForm.Form {
        val d = DatasetsForm.Form()
        val o = orNull(json) ?: return d
        val list = ArrayList<String>()
        val arr = o.optJSONArray("selected")
        if (arr != null) for (i in 0 until arr.length()) {
            val v = arr.opt(i)
            if (v is String) list.add(v)
        }
        return DatasetsForm.Form(
            query = oldStr(o, "query", 200),
            datasetId = oldStr(o, "datasetId", 200),
            selected = list.map { it.trim().take(512) }.filter { it.isNotEmpty() }.distinct().take(200)
        )
    }

    private fun oldDatasetsToJson(f: DatasetsForm.Form): String {
        val c = DatasetsForm.Form(
            query = f.query.trim().take(200), datasetId = f.datasetId.trim().take(200),
            selected = f.selected.map { it.trim().take(512) }.filter { it.isNotEmpty() }.distinct().take(200)
        )
        return JSONObject().put("query", c.query).put("datasetId", c.datasetId).put("selected", JSONArray(c.selected)).toString()
    }

    private fun oldTrainingFromJson(json: String?): TrainingForm.Form {
        val d = TrainingForm.Form()
        val o = orNull(json) ?: return d
        val optimizer = o.optString("optimizer", "").let { if (it in TrainingForm.OPTIMIZERS) it else d.optimizer }
        fun pick(key: String, list: List<Int>, def: Int): Int =
            if (!o.has(key)) def else o.optInt(key, Int.MIN_VALUE).let { if (it in list) it else def }
        val maxChunks = if (o.has("maxChunks")) o.optInt("maxChunks", d.maxChunks).let {
            if (it < 0) d.maxChunks else it.coerceAtMost(TrainingForm.MAX_CHUNKS_LIMIT)
        } else d.maxChunks
        fun sw(key: String, oldKey: String, def: Boolean): Boolean =
            if (o.has(key)) o.optBoolean(key, def) else o.optBoolean(oldKey, def)
        return TrainingForm.Form(
            optimizer = optimizer,
            chunkTokens = pick("chunkTokens", TrainingForm.CHUNK_TOKENS, d.chunkTokens),
            maxChunks = maxChunks,
            fixedCycles = pick("fixedCycles", TrainingForm.CYCLES, d.fixedCycles),
            ckptEvery = pick("checkpointEvery", TrainingForm.CKPT_EVERY, d.ckptEvery),
            recurrent = sw("recurrent", "recurrentEnabled", d.recurrent),
            adaptive = sw("adaptive", "adaptiveDepth", d.adaptive),
            engram = sw("engram", "engramEnabled", d.engram),
            ngram = sw("ngram", "engramNgramEnabled", d.ngram),
            assoc = sw("assoc", "engramAssocEnabled", d.assoc),
            mtp = sw("mtp", "mtpEnabled", d.mtp),
            acl = sw("acl", "aclEnabled", d.acl),
            binKv = sw("binaryKv", "binaryKvCache", d.binKv)
        )
    }

    private fun oldTrainingToJson(f: TrainingForm.Form): String {
        val c = TrainingForm.clamped(f)
        return JSONObject()
            .put("optimizer", c.optimizer).put("chunkTokens", c.chunkTokens).put("maxChunks", c.maxChunks)
            .put("fixedCycles", c.fixedCycles).put("checkpointEvery", c.ckptEvery)
            .put("recurrent", c.recurrent).put("adaptive", c.adaptive).put("engram", c.engram).put("ngram", c.ngram)
            .put("assoc", c.assoc).put("mtp", c.mtp).put("acl", c.acl).put("binaryKv", c.binKv)
            .toString()
    }

    private fun oldConfigJson(f: TrainingForm.Form, flipScale: Double): String {
        val c = TrainingForm.clamped(f)
        return JSONObject()
            .put("optimizer", c.optimizer).put("flipScale", flipScale)
            .put("recurrentEnabled", c.recurrent).put("adaptiveDepth", c.adaptive)
            .put("fixedCycles", c.fixedCycles).put("maxCycles", 4)
            .put("engramEnabled", c.engram).put("engramNgramEnabled", c.engram && c.ngram)
            .put("engramAssocEnabled", c.engram && c.ngram && c.assoc)
            .put("mtpEnabled", c.mtp).put("aclEnabled", c.acl).put("binaryKvCache", c.binKv)
            .toString()
    }

    private fun oldExtrasFromJson(json: String?): TrainingExtras.Form {
        val d = TrainingExtras.Form()
        val o = orNull(json) ?: return d
        val tokenKey = oldStr(o, "tokenKey", TrainingExtras.MAX_KEY_LEN)
        val prompt = o.opt("prompt").let { if (it is String) it.take(TrainingExtras.MAX_PROMPT_LEN) else d.prompt }
        val scope = if (o.has("scope")) o.optInt("scope", -1).let { if (it in 0 until TrainingExtras.SCOPE_COUNT) it else d.scope } else d.scope
        val domain = if (o.has("domain")) o.optInt("domain", -1).let { if (it in 0 until TrainingExtras.DOMAIN_COUNT) it else d.domain } else d.domain
        val maxTokens = if (o.has("maxTokens")) o.optInt("maxTokens", d.maxTokens).let {
            if (it < 1) d.maxTokens else it.coerceAtMost(TrainingExtras.GEN_MAX_LIMIT)
        } else d.maxTokens
        return TrainingExtras.Form(tokenKey = tokenKey, prompt = prompt, scope = scope, domain = domain, maxTokens = maxTokens)
    }

    private fun oldExtrasToJson(f: TrainingExtras.Form): String {
        val c = TrainingExtras.clamped(f)
        return JSONObject().put("tokenKey", c.tokenKey).put("prompt", c.prompt).put("scope", c.scope)
            .put("domain", c.domain).put("maxTokens", c.maxTokens).toString()
    }

    private fun oldVocabFromJson(json: String?): VocabularyForm.Form {
        val d = VocabularyForm.Form()
        val o = orNull(json) ?: return d
        val sourceKey = oldStr(o, "sourceKey", VocabularyForm.MAX_KEY_LEN)
        val sampleIndex = if (o.has("sampleIndex")) o.optInt("sampleIndex", -1).let { if (it in VocabularyForm.SAMPLE_MB.indices) it else d.sampleIndex } else d.sampleIndex
        return VocabularyForm.Form(sourceKey = sourceKey, sampleIndex = sampleIndex)
    }

    private fun oldVocabToJson(f: VocabularyForm.Form): String {
        val c = VocabularyForm.clamped(f)
        return JSONObject().put("sourceKey", c.sourceKey).put("sampleIndex", c.sampleIndex).toString()
    }

    private fun oldExperimentFromJson(json: String?): ExperimentForm.Form {
        val d = ExperimentForm.Form()
        val o = orNull(json) ?: return d
        val expId = if (o.has("expId")) o.optInt("expId", d.expId).let { if (ExperimentDefs.def(it) != null) it else d.expId } else d.expId
        val chunks = if (o.has("chunks")) o.optInt("chunks", d.chunks).let { if (it < 1) d.chunks else it.coerceAtMost(ExperimentDefs.MAX_CHUNKS) } else d.chunks
        val chunkTokens = if (o.has("chunkTokens")) o.optInt("chunkTokens", d.chunkTokens).let { if (it in ExperimentDefs.CHUNK_TOKENS) it else d.chunkTokens } else d.chunkTokens
        return ExperimentForm.Form(
            expId = expId, chunks = chunks, chunkTokens = chunkTokens,
            fileA = oldStr(o, "fileA", ExperimentForm.MAX_KEY_LEN), fileB = oldStr(o, "fileB", ExperimentForm.MAX_KEY_LEN)
        )
    }

    private fun oldExperimentToJson(f: ExperimentForm.Form): String {
        val c = ExperimentForm.clamped(f)
        return JSONObject().put("expId", c.expId).put("chunks", c.chunks).put("chunkTokens", c.chunkTokens)
            .put("fileA", c.fileA).put("fileB", c.fileB).toString()
    }

    // ---- corpus: tricky stored bodies of the kind org.json accepted ----

    private val long = "x".repeat(600)
    private val corpus: List<String> = listOf(
        "", "null", "{}", "[]", "{broken", "[1,2,3]", "\"text\"", "42",
        """{"optimizer":"pbf","chunkTokens":24,"maxChunks":7,"fixedCycles":1,"checkpointEvery":4,"recurrent":false,"adaptive":false,"engram":true,"ngram":false,"assoc":false,"mtp":false,"acl":true,"binaryKv":false}""",
        """{"optimizer":"sgdat","chunkTokens":32,"maxChunks":6,"fixedCycles":2,"checkpointEvery":2,"recurrentEnabled":true,"adaptiveDepth":true,"engramEnabled":true,"engramNgramEnabled":false,"engramAssocEnabled":true,"mtpEnabled":true,"aclEnabled":true,"binaryKvCache":false}""",
        """{"optimizer":"sgdat","chunkTokens":8,"maxChunks":0,"fixedCycles":4,"checkpointEvery":8,"recurrent":true,"ngram":true,"engramNgramEnabled":false,"binaryKv":true,"binaryKvCache":false}""",
        """{"optimizer":"pbf","optimizer":7}""",
        """{"optimizer":5}""", """{"optimizer":" pbf "}""", """{"optimizer":null}""", """{"optimizer":["pbf"]}""",
        """{"chunkTokens":"32","fixedCycles":"3","checkpointEvery":"1e0"}""",
        """{"chunkTokens":" 32","fixedCycles":"+3","checkpointEvery":"0x1"}""",
        """{"chunkTokens":32.9,"fixedCycles":3.0,"checkpointEvery":7.5,"maxChunks":5.9}""",
        """{"chunkTokens":33.9,"fixedCycles":1e0,"checkpointEvery":"4"}""",
        """{"maxChunks":-5}""", """{"maxChunks":-0.5}""", """{"maxChunks":5000000000}""", """{"maxChunks":4294967297}""",
        """{"maxChunks":2147483648}""", """{"maxChunks":"1024"}""", """{"maxChunks":1e20}""", """{"maxChunks":null}""",
        """{"recurrent":"false","acl":"TRUE","mtp":"yes","engram":1,"ngram":0,"assoc":null,"adaptive":" true","binaryKv":{}}""",
        """{"recurrent":"False","recurrentEnabled":true,"mtpEnabled":false,"aclEnabled":false}""",
        """{"scope":"Sentence","prompt":7,"tokenKey":12,"domain":"Code"}""",
        """{"scope":"4"}""", """{"scope":" 4 "}""", """{"scope":"+4"}""", """{"scope":4.9}""", """{"scope":4.0}""", """{"scope":-1}""",
        """{"scope":5,"domain":1,"maxTokens":1}""", """{"scope":6,"domain":2,"maxTokens":0}""",
        """{"scope":true,"domain":false,"maxTokens":-3}""", """{"scope":[4],"domain":{"a":1},"maxTokens":null}""",
        """{"maxTokens":"64"}""", """{"maxTokens":5000000000}""", """{"maxTokens":64.9}""", """{"maxTokens":1e30}""", """{"maxTokens":"24 MB"}""",
        """{"maxTokens":1e32}""", """{"maxTokens":1e400}""", """{"maxTokens":-1e30}""", """{"scope":1e30,"domain":1e9}""",
        """{"chunkTokens":1e30,"maxChunks":1e30}""", """{"maxChunks":1e32}""", """{"chunks":1e30,"expId":1e0}""",
        """{"tokenKey":"  /data/files/a.tokens  ","prompt":""}""", """{"prompt":"  padded  "}""", """{"prompt":null}""",
        """{"prompt":["a"],"tokenKey":"keep"}""", """{"tokenKey":"  $long  ","prompt":"$long"}""",
        """{"sampleIndex":"64 MB"}""", """{"sampleIndex":-1}""", """{"sampleIndex":0}""", """{"sampleIndex":3}""", """{"sampleIndex":4}""",
        """{"sampleIndex":"0"}""", """{"sampleIndex":"1e0"}""", """{"sampleIndex":2.9}""", """{"sampleIndex":true}""", """{"sampleIndex":null}""",
        """{"sourceKey":"  content://tree/primary%3AIMA/document/x.txt  ","sampleIndex":2}""",
        """{"sourceKey":"$long","sampleIndex":"1"}""", """{"sourceKey":5,"sampleIndex":[1]}""",
        """{"expId":12,"chunks":8,"chunkTokens":24,"fileA":"/a/b.tokens","fileB":"content://tree/x"}""",
        """{"expId":14}""", """{"expId":0}""", """{"expId":-1}""", """{"expId":13}""", """{"expId":"12"}""", """{"expId":12.9}""",
        """{"expId":"Recurrent"}""", """{"expId":null}""", """{"expId":true}""",
        """{"chunks":5000}""", """{"chunks":0}""", """{"chunks":-3}""", """{"chunks":-0.5}""", """{"chunks":1}""",
        """{"chunks":256}""", """{"chunks":257}""", """{"chunks":4294967297}""", """{"chunks":5000000000}""", """{"chunks":"8"}""", """{"chunks":8.9}""",
        """{"chunkTokens":20}""", """{"chunkTokens":8}""", """{"chunkTokens":32.9}""", """{"chunkTokens":"16"}""", """{"chunkTokens":" 16"}""", """{"chunkTokens":null}""",
        """{"fileA":null,"fileB":7}""", """{"fileA":true,"fileB":["x"]}""", """{"fileA":"  f.tokens  "}""",
        """{"fileA":"$long","fileB":"$long"}""",
        """{"query":"  fineweb-edu  ","datasetId":"HuggingFaceFW/fineweb-edu","selected":["  data/a.parquet  ",9,"data/a.parquet","","data/b.parquet",null,"   "]}""",
        """{"query":7,"datasetId":true,"selected":"data/a.parquet"}""",
        """{"query":"$long","datasetId":"$long","selected":["$long","$long"]}""",
        """{"selected":[3,null,{"a":1},["x"]]}""",
        """{"query":null,"datasetId":" Real/ds ","selected":[]}"""
    )

    @Test
    fun datasetsFormMatchesTheOrgJsonOracle() {
        for (b in corpus) assertEquals(b, oldDatasetsFromJson(b), DatasetsForm.fromJson(b))
        val unclamped = DatasetsForm.Form(query = "  q  ", datasetId = "  d  ", selected = listOf("  x  ", "", "x", "y"))
        assertSameFields(JSONObject(oldDatasetsToJson(unclamped)), JSONObject(DatasetsForm.toJson(unclamped)))
        assertEquals(oldDatasetsFromJson(DatasetsForm.toJson(unclamped)), DatasetsForm.fromJson(DatasetsForm.toJson(unclamped)))
        assertEquals(oldDatasetsFromJson(oldDatasetsToJson(unclamped)), DatasetsForm.clamped(unclamped))
    }

    @Test
    fun trainingFormAndConfigMatchTheOrgJsonOracle() {
        for (b in corpus) assertEquals(b, oldTrainingFromJson(b), TrainingForm.fromJson(b))
        // The engine config JSON of every stored body matches the old org.json builder.
        for (b in corpus) {
            assertSameFields(JSONObject(oldConfigJson(oldTrainingFromJson(b), 0.5)), JSONObject(TrainingForm.configJson(TrainingForm.fromJson(b), 0.5)))
        }
        // Round trip text: same fields, same values (key order is alphabetical in the core).
        val f = TrainingForm.Form(optimizer = "sgdat", chunkTokens = 32, maxChunks = 6, fixedCycles = 3, ckptEvery = 8, recurrent = false, ngram = false)
        assertSameFields(JSONObject(oldTrainingToJson(f)), JSONObject(TrainingForm.toJson(f)))
        assertEquals(oldTrainingFromJson(oldTrainingToJson(f)), TrainingForm.fromJson(TrainingForm.toJson(f)))
        assertEquals(TrainingForm.clamped(f), TrainingForm.fromJson(TrainingForm.toJson(f)))
        // Config JSON for scales that the engine uses, with gating and clamped domain values.
        for ((scale, form) in listOf(
            1.0 to TrainingForm.Form(), 0.5 to TrainingForm.Form(optimizer = "pbf", fixedCycles = 3),
            0.0625 to TrainingForm.Form(engram = true, ngram = false, assoc = true),
            16.0 to TrainingForm.Form(engram = false, ngram = true, assoc = true),
            3.3 to TrainingForm.Form(engram = true, ngram = true, assoc = false),
            0.25 to TrainingForm.Form(optimizer = "bogus", fixedCycles = 9, maxChunks = -3, chunkTokens = 33)
        )) {
            val old = JSONObject(oldConfigJson(form, scale))
            val new = JSONObject(TrainingForm.configJson(form, scale))
            assertSameFields(old, new)
            assertEquals(scale, new.getDouble("flipScale"), 0.0)
        }
        // The old org.json path threw on a non-finite scale; the core writes 1.0.
        assertEquals(1.0, JSONObject(TrainingForm.configJson(TrainingForm.Form(), Double.NaN)).getDouble("flipScale"), 0.0)
        assertEquals(1.0, JSONObject(TrainingForm.configJson(TrainingForm.Form(), Double.POSITIVE_INFINITY)).getDouble("flipScale"), 0.0)
    }

    @Test
    fun trainingExtrasMatchesTheOrgJsonOracle() {
        for (b in corpus) assertEquals(b, oldExtrasFromJson(b), TrainingExtras.fromJson(b))
        val unclamped = TrainingExtras.Form(tokenKey = "  k.tokens  ", prompt = "  padded prompt  ", scope = 99, domain = -1, maxTokens = 0)
        assertSameFields(JSONObject(oldExtrasToJson(unclamped)), JSONObject(TrainingExtras.toJson(unclamped)))
        assertEquals(oldExtrasFromJson(oldExtrasToJson(unclamped)), TrainingExtras.fromJson(TrainingExtras.toJson(unclamped)))
        assertEquals(oldExtrasFromJson(oldExtrasToJson(unclamped)), TrainingExtras.clamped(unclamped))
    }

    @Test
    fun vocabularyFormMatchesTheOrgJsonOracle() {
        for (b in corpus) assertEquals(b, oldVocabFromJson(b), VocabularyForm.fromJson(b))
        val unclamped = VocabularyForm.Form(sourceKey = "  /raw/a.txt  ", sampleIndex = 9)
        assertSameFields(JSONObject(oldVocabToJson(unclamped)), JSONObject(VocabularyForm.toJson(unclamped)))
        assertEquals(oldVocabFromJson(oldVocabToJson(unclamped)), VocabularyForm.fromJson(VocabularyForm.toJson(unclamped)))
        assertEquals(oldVocabFromJson(oldVocabToJson(unclamped)), VocabularyForm.clamped(unclamped))
        val bad = VocabularyForm.Form(sourceKey = "", sampleIndex = -5)
        assertEquals(oldVocabFromJson(oldVocabToJson(bad)), VocabularyForm.clamped(bad))
    }

    @Test
    fun experimentFormMatchesTheOrgJsonOracle() {
        for (b in corpus) assertEquals(b, oldExperimentFromJson(b), ExperimentForm.fromJson(b))
        val unclamped = ExperimentForm.Form(expId = 99, chunks = 0, chunkTokens = 33, fileA = "  a.tokens  ", fileB = "")
        assertSameFields(JSONObject(oldExperimentToJson(unclamped)), JSONObject(ExperimentForm.toJson(unclamped)))
        assertEquals(oldExperimentFromJson(oldExperimentToJson(unclamped)), ExperimentForm.fromJson(ExperimentForm.toJson(unclamped)))
        assertEquals(oldExperimentFromJson(oldExperimentToJson(unclamped)), ExperimentForm.clamped(unclamped))
        val over = ExperimentForm.Form(expId = 13, chunks = 999, chunkTokens = 32, fileA = "/a", fileB = "/b")
        assertEquals(oldExperimentFromJson(oldExperimentToJson(over)), ExperimentForm.fromJson(ExperimentForm.toJson(over)))
        // Every catalog experiment id is accepted and written back.
        for (d in ExperimentDefs.DEFS) {
            val f = ExperimentForm.Form(expId = d.id, chunks = 4, chunkTokens = 16, fileA = "", fileB = "")
            assertEquals(d.id, ExperimentForm.fromJson(ExperimentForm.toJson(f)).expId)
            assertEquals(d.id, ExperimentForm.clamped(f).expId)
        }
    }

    /** JSON field equality: same keys, numbers compared by value (16 = 16.0), other values equal. */
    private fun assertSameFields(old: JSONObject, new: JSONObject) {
        assertEquals(old.keys().asSequence().toSet(), new.keys().asSequence().toSet())
        for (k in old.keys()) {
            val a = old.get(k)
            val b = new.get(k)
            if (a is Number && b is Number) assertEquals("key $k", a.toDouble(), b.toDouble(), 0.0)
            else if (a is JSONArray && b is JSONArray) assertEquals("key $k", a.toString(), b.toString())
            else assertEquals("key $k", a, b)
        }
    }

    @Test
    fun duplicateKeysAreADocumentedDifference() {
        // org.json 20240303 throws on a duplicate key, so the old fromJson returned the
        // defaults; serde_json keeps the last value. No form the app writes has duplicate keys.
        val body = """{"recurrent":false,"recurrentEnabled":true,"recurrent":false}"""
        assertEquals(TrainingForm.Form(recurrent = false), TrainingForm.fromJson(body))
        assertEquals(TrainingForm.Form(), oldTrainingFromJson(body))
        assertEquals(TrainingExtras.Form(maxTokens = 8), TrainingExtras.fromJson("""{"maxTokens":3,"maxTokens":0}"""))
    }

    @Test
    fun formsFailSafeOnMissingJsonText() {
        // fromJson(null) is the Kotlin-side default; broken text is the Rust default (see corpus).
        assertEquals(DatasetsForm.Form(), DatasetsForm.fromJson(null))
        assertEquals(TrainingForm.Form(), TrainingForm.fromJson(null))
        assertEquals(TrainingExtras.Form(), TrainingExtras.fromJson(null))
        assertEquals(VocabularyForm.Form(), VocabularyForm.fromJson(null))
        assertEquals(ExperimentForm.Form(), ExperimentForm.fromJson(null))
    }
}
