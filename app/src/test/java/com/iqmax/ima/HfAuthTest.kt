package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HfAuthTest {
    @Test fun validTokenNamesUserAndRole() {
        val r = HfAuth.fromResponse(200, """{"type":"user","name":"alice","auth":{"type":"access_token","accessToken":{"role":"read"}}}""")
        assertTrue(r.ok)
        assertEquals("Token valid: user alice · token role read.", r.text)
        assertEquals("Token valid: user bob.", HfAuth.fromResponse(200, """{"name":"bob"}""").text)
        val bare = HfAuth.fromResponse(200, "{}")
        assertTrue(bare.ok)
        assertEquals("Token valid: account ok.", bare.text)
        val bad = HfAuth.fromResponse(200, "not json")
        assertTrue(bad.ok)
        assertEquals("Token valid: HTTP 200.", bad.text)
    }

    @Test fun refusedAnswers() {
        val r401 = HfAuth.fromResponse(401, """{"error":"Invalid credentials in Authorization header"}""")
        assertFalse(r401.ok)
        assertEquals("Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens.", r401.text)
        val r403 = HfAuth.fromResponse(403, "")
        assertFalse(r403.ok)
        assertEquals("Token has no access (HTTP 403).", r403.text)
        val r500 = HfAuth.fromResponse(503, "")
        assertFalse(r500.ok)
        assertEquals("Token not checked: unexpected answer (HTTP 503).", r500.text)
        assertEquals("Token not checked: " + NetError.TEXT, HfAuth.fromError(NetError.TEXT).text)
        assertFalse(HfAuth.fromError(NetError.TEXT).ok)
    }
}
