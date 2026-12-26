package com.iqmax.ima

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hugging Face token checks (v1.34.0; typed status and gated-access check v1.34.1).
 * [check] asks `https://huggingface.co/api/whoami-v2` which account the saved read token belongs
 * to. [checkAccess] tests a gated dataset the app inspected: it takes the first file of the
 * dataset tree and sends a one-byte ranged download request with the token, without following
 * redirects. The server answers 200/206 or a redirect (302/307) when the account may download
 * the file, and 401/403 when the token is invalid or the account has not accepted the dataset's
 * terms (the tree listing itself is public and does not prove access). Tokens are read from the
 * same preference as the Settings screen ("hf_token") and are sent only to huggingface.co.
 * Parsing in [fromResponse], [fromError], [accessResponse] and [firstFile] is pure and
 * host-tested in HfAuthTest.
 */
object HfAuth {
    const val WHOAMI = "https://huggingface.co/api/whoami-v2"
    const val NO_TOKEN = "No token saved. Put it in Settings → Hugging Face access first."

    /** Outcome of a token or access check; [SystemChecks.withResult] maps it to the row chip. */
    enum class Status { VALID, REJECTED, NO_ACCESS, NOT_CHECKED }
    data class Result(val status: Status, val text: String) {
        val ok: Boolean get() = status == Status.VALID
    }

    fun fromResponse(code: Int, body: String): Result = when (code) {
        200 -> runCatching {
            val o = JSONObject(body)
            val name = o.optString("name", "")
            val role = o.optJSONObject("auth")?.optJSONObject("accessToken")?.optString("role", "") ?: ""
            val who = if (name.isNotEmpty()) "user $name" else "account ok"
            val r = if (role.isNotEmpty()) " · token role $role" else ""
            Result(Status.VALID, "Token valid: $who$r.")
        }.getOrElse { Result(Status.VALID, "Token valid: HTTP 200.") }
        401 -> Result(Status.REJECTED, "Token rejected (HTTP 401). Check the token, or make a new read token on huggingface.co/settings/tokens.")
        403 -> Result(Status.NO_ACCESS, "Token has no access (HTTP 403).")
        else -> Result(Status.NOT_CHECKED, "Token not checked: unexpected answer (HTTP $code).")
    }

    fun fromError(message: String): Result = Result(Status.NOT_CHECKED, "Token not checked: $message")

    /** Answer code of the gated file probe: 2xx or a redirect = access, 401/403 = no access. */
    fun accessResponse(code: Int): Result = when {
        code == 200 || code == 206 || code == 301 || code == 302 || code == 303 || code == 307 || code == 308 ->
            Result(Status.VALID, "Access to the gated dataset: OK (HTTP $code). The server allows this account to download it.")
        code == 401 || code == 403 ->
            Result(Status.NO_ACCESS, "Access to the gated dataset: no access (HTTP $code). The token is invalid, or this account has not accepted the dataset's terms. Check the token, and accept the terms on the dataset's huggingface.co page.")
        else -> Result(Status.NOT_CHECKED, "Access not checked: unexpected answer (HTTP $code).")
    }

    fun accessError(message: String): Result = Result(Status.NOT_CHECKED, "Access not checked: $message")

    /** First file path of a tree API array (entries with type "file"); "" when there is none. */
    fun firstFile(body: String): String = runCatching {
        val arr = JSONArray(body)
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("type") != "file") continue
            val p = (o.opt("path") as? String ?: "").trim()
            if (p.isNotEmpty()) return p.take(512)
        }
        ""
    }.getOrElse { "" }

    private fun get(url: String, token: String, ranged: Boolean = false, follow: Boolean = true): Pair<Int, String> {
        var c: HttpURLConnection? = null
        return try {
            c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 10000
            c.readTimeout = 15000
            c.instanceFollowRedirects = follow
            c.setRequestProperty("User-Agent", "IMA-Trainer/1.0 (Android)")
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("Authorization", "Bearer $token")
            if (ranged) c.setRequestProperty("Range", "bytes=0-0")
            val code = c.responseCode
            val s = if (follow && code in 200..299) c.inputStream.bufferedReader().use { it.readText() } else ""
            Pair(code, s)
        } catch (e: IOException) {
            Pair(-1, NetError.text(e))
        } catch (e: Exception) {
            Pair(-1, e.message ?: e.toString())
        } finally {
            c?.disconnect()
        }
    }

    /** whoami check on the calling (background) thread. */
    fun check(token: String): Result {
        if (token.isEmpty()) return Result(Status.NOT_CHECKED, NO_TOKEN)
        val (code, body) = get(WHOAMI, token)
        return if (code < 0) fromError(body) else fromResponse(code, body)
    }

    /**
     * Gated dataset access check on the calling (background) thread: first file of the tree at
     * the inspected revision ([sha], "main" when empty), then a one-byte ranged download request
     * with the token and no redirect following.
     */
    fun checkAccess(token: String, id: String, sha: String): Result {
        if (token.isEmpty()) return Result(Status.NOT_CHECKED, NO_TOKEN)
        val rev = sha.ifEmpty { "main" }
        val base = "https://huggingface.co/api/datasets/$id/tree/$rev"
        val top = get("$base?recursive=false", token)
        if (top.first < 0) return accessError(top.second)
        if (top.first != 200) return accessResponse(top.first)
        var path = firstFile(top.second)
        if (path.isEmpty()) {
            val deep = get("$base?recursive=true&limit=1000", token)
            if (deep.first < 0) return accessError(deep.second)
            if (deep.first != 200) return accessResponse(deep.first)
            path = firstFile(deep.second)
        }
        if (path.isEmpty()) return Result(Status.NOT_CHECKED, "Access not checked: the dataset tree lists no file to test.")
        val enc = URLEncoder.encode(path, "UTF-8").replace("+", "%20").replace("%2F", "/")
        val probe = get("https://huggingface.co/datasets/$id/resolve/$rev/$enc", token, ranged = true, follow = false)
        return if (probe.first < 0) accessError(probe.second) else accessResponse(probe.first)
    }
}
