package com.iqmax.ima

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

/**
 * Hugging Face token check (v1.34.0): asks `https://huggingface.co/api/whoami-v2` which account
 * the saved read token belongs to. HTTP 200 means the token is valid for that account; the
 * account must still have accepted each gated dataset's terms before a download works (that
 * download answers 401/403 with "gated/unauthorized" when access is missing). The token is read
 * from the same preference as the Settings screen ("hf_token") and is sent only to
 * huggingface.co. [fromResponse] and [fromError] are pure and host-tested in HfAuthTest.
 */
object HfAuth {
    const val WHOAMI = "https://huggingface.co/api/whoami-v2"
    data class Result(val ok: Boolean, val text: String)

    fun fromResponse(code: Int, body: String): Result = when (code) {
        200 -> runCatching {
            val o = JSONObject(body)
            val name = o.optString("name", "")
            val role = o.optJSONObject("auth")?.optJSONObject("accessToken")?.optString("role", "") ?: ""
            val who = if (name.isNotEmpty()) "user $name" else "account ok"
            val r = if (role.isNotEmpty()) " · token role $role" else ""
            Result(true, "Token valid: $who$r.")
        }.getOrElse { Result(true, "Token valid: HTTP 200.") }
        401 -> Result(false, "Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens.")
        403 -> Result(false, "Token has no access (HTTP 403).")
        else -> Result(false, "Token not checked: unexpected answer (HTTP $code).")
    }

    fun fromError(message: String): Result = Result(false, "Token not checked: $message")

    /** Runs the whoami request on the calling (background) thread. */
    fun check(ctx: Context, token: String): Result {
        if (token.isEmpty()) return Result(false, "No token saved. Put it in Settings → Hugging Face access first.")
        var c: HttpURLConnection? = null
        return try {
            c = URL(WHOAMI).openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 15000
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", "IMA-Trainer/1.0 (Android)")
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("Authorization", "Bearer $token")
            val code = c.responseCode
            val s = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            fromResponse(code, s)
        } catch (e: IOException) {
            fromError(NetError.text(e))
        } catch (e: Exception) {
            fromError(e.message ?: e.toString())
        } finally {
            c?.disconnect()
        }
    }
}
