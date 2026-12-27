package com.hichamkm.hichamtv.core

import java.net.URLEncoder

class XtreamUrls(server: String, private val username: String, private val password: String) {
    val base: String = normalizeServer(server)

    private fun query(value: String) = URLEncoder.encode(value, "UTF-8")
    private fun segment(value: String) = query(value).replace("+", "%20")

    fun api(action: String? = null, extra: Pair<String, String>? = null): String = buildString {
        append(base).append("/player_api.php?username=").append(query(username))
        append("&password=").append(query(password))
        if (action != null) append("&action=").append(query(action))
        if (extra != null) append('&').append(extra.first).append('=').append(query(extra.second))
    }

    private fun stream(type: String, id: String, extension: String) =
        "$base/$type/${segment(username)}/${segment(password)}/${segment(id)}.${segment(extension)}"

    fun live(id: String, hls: Boolean) = stream("live", id, if (hls) "m3u8" else "ts")
    fun movie(id: String, extension: String) = stream("movie", id, extension.ifBlank { "mp4" })
    fun episode(id: String, extension: String) = stream("series", id, extension.ifBlank { "mp4" })

    companion object {
        /** Accepts "host:port", a full URL, or a pasted player_api.php / get.php link. */
        fun normalizeServer(input: String): String {
            var s = input.trim().substringBefore('?')
            if (!s.startsWith("http://", true) && !s.startsWith("https://", true)) s = "http://$s"
            return s.trimEnd('/').removeSuffix("/player_api.php").removeSuffix("/get.php").trimEnd('/')
        }
    }
}
