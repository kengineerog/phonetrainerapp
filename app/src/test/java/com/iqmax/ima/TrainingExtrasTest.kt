package com.iqmax.ima

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Host JVM tests for [TrainingExtras] (v1.30.0, labels since v1.30.1): the remembered Training-tab inputs outside the
 * Configuration form (token stream key, generation prompt, scope, domain, generation length),
 * their JSON round trip, the live clamps and the per-field fallback for bad stored values. No
 * Android calls.
 */
class TrainingExtrasTest {
    @Test fun defaultsMatchTheOldTrainingTabValues() {
        val d = TrainingExtras.Form()
        assertEquals("", d.tokenKey)
        assertEquals("The quick brown fox", d.prompt)
        assertEquals(0, d.scope)
        assertEquals(0, d.domain)
        assertEquals(8, d.maxTokens)
        // No stored text, empty text, broken JSON, an empty object, an array and null give the defaults.
        assertEquals(d, TrainingExtras.fromJson(null))
        assertEquals(d, TrainingExtras.fromJson(""))
        assertEquals(d, TrainingExtras.fromJson("{not json"))
        assertEquals(d, TrainingExtras.fromJson("{}"))
        assertEquals(d, TrainingExtras.fromJson("[1,2,3]"))
        assertEquals(d, TrainingExtras.fromJson("null"))
        // A non-string key or prompt falls back to its default; an empty prompt is kept on purpose.
        assertEquals(d, TrainingExtras.fromJson(JSONObject().put("tokenKey", 7).put("prompt", true).toString()))
        assertEquals("", TrainingExtras.fromJson(JSONObject().put("prompt", "").toString()).prompt)
    }

    @Test fun customInputsRoundTrip() {
        val f = TrainingExtras.Form(tokenKey = "/data/user/0/com.iqmax.ima/files/tokenized/test.csv_95402.tokens",
            prompt = "Once upon a time", scope = 3, domain = 1, maxTokens = 24)
        val o = JSONObject(TrainingExtras.toJson(f))
        assertEquals(f.tokenKey, o.getString("tokenKey"))
        assertEquals("Once upon a time", o.getString("prompt"))
        assertEquals(3, o.getInt("scope"))
        assertEquals(1, o.getInt("domain"))
        assertEquals(24, o.getInt("maxTokens"))
        assertEquals(f, TrainingExtras.fromJson(TrainingExtras.toJson(f)))
        val g = TrainingExtras.Form(tokenKey = "content://tree/primary%3AIMA/document/x.tokens", prompt = "", scope = 5, domain = 0, maxTokens = 64)
        assertEquals(g, TrainingExtras.fromJson(TrainingExtras.toJson(g)))
    }

    @Test fun liveClampsKeepEveryFieldInRange() {
        val c = TrainingExtras.clamped(TrainingExtras.Form(tokenKey = "  /a/b.tokens  ", scope = 9, domain = 5, maxTokens = 0, prompt = "x".repeat(TrainingExtras.MAX_PROMPT_LEN + 10)))
        assertEquals("/a/b.tokens", c.tokenKey)
        assertEquals(0, c.scope)
        assertEquals(0, c.domain)
        assertEquals(1, c.maxTokens)      // a typed 0 is shown and used as 1
        assertEquals(TrainingExtras.MAX_PROMPT_LEN, c.prompt.length)
        assertEquals(64, TrainingExtras.clamped(TrainingExtras.Form(maxTokens = 999)).maxTokens)
        assertEquals(5, TrainingExtras.clamped(TrainingExtras.Form(scope = 5, domain = 1, maxTokens = 64)).scope)
    }

    @Test fun scopeAndDomainLabelsMatchTheCounts() {
        // v1.30.1: the label lists live in TrainingExtras; the counts follow them.
        assertEquals(listOf("Auto", "Word", "Phrase", "Sentence", "Paragraph", "Structural block"), TrainingExtras.SCOPE_LABELS)
        assertEquals(listOf("General", "Code"), TrainingExtras.DOMAIN_LABELS)
        assertEquals(TrainingExtras.SCOPE_LABELS.size, TrainingExtras.SCOPE_COUNT)
        assertEquals(TrainingExtras.DOMAIN_LABELS.size, TrainingExtras.DOMAIN_COUNT)
        assertEquals("Sentence", TrainingExtras.SCOPE_LABELS[3])
        assertEquals("Code", TrainingExtras.DOMAIN_LABELS[1])
    }

    @Test fun storedBadValuesFallBackPerField() {
        val mixed = JSONObject()
            .put("tokenKey", "  keep.tokens  ").put("prompt", "Hi")
            .put("scope", 6).put("domain", -1).put("maxTokens", 0).toString()
        val f = TrainingExtras.fromJson(mixed)
        assertEquals("keep.tokens", f.tokenKey)
        assertEquals("Hi", f.prompt)
        assertEquals(0, f.scope)          // 6 is not an offered scope -> Auto
        assertEquals(0, f.domain)         // -1 is not an offered domain -> General
        assertEquals(8, f.maxTokens)      // a stored length below 1 is not valid -> default 8
        // Stored values over the limits clamp: length to 64, key and prompt are cut.
        val long = "x".repeat(TrainingExtras.MAX_KEY_LEN + 50)
        val g = TrainingExtras.fromJson(JSONObject().put("maxTokens", 500).put("tokenKey", "  $long  ").toString())
        assertEquals(64, g.maxTokens)
        assertEquals(TrainingExtras.MAX_KEY_LEN, g.tokenKey.length)
        // A non-integer scope falls back to the default; a valid stored one stays.
        assertEquals(0, TrainingExtras.fromJson(JSONObject().put("scope", "Sentence").toString()).scope)
        assertEquals(4, TrainingExtras.fromJson(JSONObject().put("scope", 4).put("domain", 1).put("maxTokens", 1).toString()).scope)
        assertEquals(1, TrainingExtras.fromJson(JSONObject().put("maxTokens", 1).toString()).maxTokens)
    }
}
