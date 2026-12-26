package com.iqmax.ima

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HfAuthTest {
    @Test fun validTokenNamesUserAndRole() {
        val r = HfAuth.fromResponse(200, """{"type":"user","name":"alice","auth":{"type":"access_token","accessToken":{"role":"read"}}}""")
        assertEquals(HfAuth.Status.VALID, r.status)
        assertTrue(r.ok)
        assertEquals("Token valid: user alice · token role read.", r.text)
        assertEquals(HfAuth.Result(HfAuth.Status.VALID, "Token valid: user bob."), HfAuth.fromResponse(200, """{"name":"bob"}"""))
        assertEquals(HfAuth.Result(HfAuth.Status.VALID, "Token valid: account ok."), HfAuth.fromResponse(200, "{}"))
        assertEquals(HfAuth.Result(HfAuth.Status.VALID, "Token valid: HTTP 200."), HfAuth.fromResponse(200, "not json"))
    }

    @Test fun refusedAnswers() {
        val r401 = HfAuth.fromResponse(401, """{"error":"Invalid credentials in Authorization header"}""")
        assertEquals(HfAuth.Status.REJECTED, r401.status)
        assertFalse(r401.ok)
        assertEquals("Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens.", r401.text)
        val r403 = HfAuth.fromResponse(403, "")
        assertEquals(HfAuth.Status.NO_ACCESS, r403.status)
        assertFalse(r403.ok)
        assertEquals("Token has no access (HTTP 403).", r403.text)
        val r503 = HfAuth.fromResponse(503, "")
        assertEquals(HfAuth.Status.NOT_CHECKED, r503.status)
        assertEquals("Token not checked: unexpected answer (HTTP 503).", r503.text)
        assertEquals(HfAuth.Result(HfAuth.Status.NOT_CHECKED, "Token not checked: " + NetError.TEXT), HfAuth.fromError(NetError.TEXT))
    }

    @Test fun gatedAccessAnswers() {
        for (code in listOf(200, 206, 301, 302, 303, 307, 308)) {
            val r = HfAuth.accessResponse(code)
            assertEquals("code $code", HfAuth.Status.VALID, r.status)
            assertEquals("Access to the gated dataset: OK (HTTP $code). The server allows this account to download it.", r.text)
        }
        for (code in listOf(401, 403)) {
            val r = HfAuth.accessResponse(code)
            assertEquals(HfAuth.Status.NO_ACCESS, r.status)
            assertEquals("Access to the gated dataset: no access (HTTP $code). The token is invalid, or this account has not accepted the dataset's terms. Check the token, and accept the terms on the dataset's huggingface.co page.", r.text)
        }
        val odd = HfAuth.accessResponse(500)
        assertEquals(HfAuth.Status.NOT_CHECKED, odd.status)
        assertEquals("Access not checked: unexpected answer (HTTP 500).", odd.text)
        assertEquals(HfAuth.Result(HfAuth.Status.NOT_CHECKED, "Access not checked: " + NetError.TEXT), HfAuth.accessError(NetError.TEXT))
        assertEquals(HfAuth.NO_TOKEN, HfAuth.check("").text)
        assertEquals(HfAuth.Status.NOT_CHECKED, HfAuth.check("").status)
        assertEquals(HfAuth.NO_TOKEN, HfAuth.checkAccess("", "lmsys/lmsys-chat-1m", "abc").text)
    }

    @Test fun firstFileOfTree() {
        assertEquals("data/train.parquet", HfAuth.firstFile("""[{"type":"directory","path":"data"},{"type":"file","path":"data/train.parquet"},{"type":"file","path":"README.md"}]"""))
        assertEquals("", HfAuth.firstFile("""[{"type":"directory","path":"data"}]"""))
        assertEquals("", HfAuth.firstFile("[]"))
        assertEquals("", HfAuth.firstFile("garbage"))
        assertEquals("", HfAuth.firstFile("""[{"type":"file","path":"   "},{"type":"file"}]"""))
        assertEquals("a.txt", HfAuth.firstFile("""[{"type":"file","path":" a.txt "}]"""))
    }
}
