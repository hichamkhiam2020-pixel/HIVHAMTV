package com.hichamkm.hichamtv.data

import android.util.JsonReader
import android.util.JsonToken
import com.hichamkm.hichamtv.core.Channel
import com.hichamkm.hichamtv.core.Classifier
import com.hichamkm.hichamtv.core.ContentKind
import com.hichamkm.hichamtv.core.Genre
import com.hichamkm.hichamtv.core.M3uParser
import com.hichamkm.hichamtv.core.XtreamUrls
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.coroutineContext

class AuthException : IOException("Authentication failed")
class HttpException(val code: Int) : IOException("HTTP $code")

data class AccountInfo(val status: String, val expiresAtSeconds: Long?)

data class LoadResult(val channels: List<Channel>, val info: AccountInfo? = null)

data class Episode(val title: String, val url: String)

class Repository {

    private fun <T> get(address: String, block: (InputStream) -> T): T {
        var current = URL(address)
        repeat(6) {
            if (current.protocol != "http" && current.protocol != "https") throw IOException("Unsupported URL")
            val connection = current.openConnection() as HttpURLConnection
            connection.connectTimeout = 20_000
            connection.readTimeout = 60_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", USER_AGENT)
            try {
                val code = connection.responseCode
                when {
                    code in 300..399 -> {
                        val location = connection.getHeaderField("Location") ?: throw HttpException(code)
                        current = URL(current, location)
                    }
                    code == 401 || code == 403 -> throw AuthException()
                    code !in 200..299 -> throw HttpException(code)
                    else -> return connection.inputStream.use(block)
                }
            } finally {
                connection.disconnect()
            }
        }
        throw IOException("Too many redirects")
    }

    private fun text(address: String): String = get(address) { it.bufferedReader().readText() }

    suspend fun load(account: Account, hls: Boolean): LoadResult = withContext(Dispatchers.IO) {
        when (account.type) {
            SourceType.M3U -> LoadResult(
                get(account.url) { M3uParser.parse(it.bufferedReader(), account.url, account.name) },
            )
            SourceType.XTREAM -> loadXtream(account, hls)
        }
    }

    private suspend fun loadXtream(account: Account, hls: Boolean): LoadResult {
        val urls = XtreamUrls(account.url, account.username, account.password)
        val user = JSONObject(text(urls.api())).optJSONObject("user_info") ?: throw AuthException()
        if (user.optInt("auth", 0) != 1) throw AuthException()
        val info = AccountInfo(user.optString("status"), user.optString("exp_date").toLongOrNull())

        val channels = ArrayList<Channel>()
        channels += section(urls, "get_live_categories", "get_live_streams", ContentKind.LIVE, hls)
        coroutineContext.ensureActive()
        // Many subscriptions have no movies or series, so these two may fail quietly.
        channels += optional { section(urls, "get_vod_categories", "get_vod_streams", ContentKind.MOVIE, hls) }
        coroutineContext.ensureActive()
        channels += optional { section(urls, "get_series_categories", "get_series", ContentKind.SERIES, hls) }
        // Some panels list one stream twice; list keys must be unique.
        return LoadResult(channels.distinctBy { it.id }, info)
    }

    private fun optional(block: () -> List<Channel>): List<Channel> = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        emptyList()
    }

    private fun categories(urls: XtreamUrls, action: String): Map<String, String> = try {
        val array = JSONArray(text(urls.api(action)))
        (0 until array.length()).associate {
            val o = array.getJSONObject(it)
            o.optString("category_id") to o.optString("category_name")
        }
    } catch (e: org.json.JSONException) {
        emptyMap()
    }

    private fun section(
        urls: XtreamUrls,
        categoryAction: String,
        streamAction: String,
        kind: ContentKind,
        hls: Boolean,
    ): List<Channel> {
        val groups = categories(urls, categoryAction)
        return get(urls.api(streamAction)) { input ->
            val result = ArrayList<Channel>()
            JsonReader(input.reader()).use { reader ->
                reader.beginArray()
                while (reader.hasNext() && result.size < M3uParser.MAX_CHANNELS) {
                    val fields = readFlatObject(reader)
                    val id = fields[if (kind == ContentKind.SERIES) "series_id" else "stream_id"] ?: continue
                    val name = fields["name"].orEmpty()
                    val group = groups[fields["category_id"]].orEmpty()
                    val genre = Classifier.genre(name, group).let {
                        if (it != Genre.GENERAL) it
                        else when (kind) {
                            ContentKind.MOVIE -> Genre.MOVIES
                            ContentKind.SERIES -> Genre.SERIES
                            ContentKind.LIVE -> Genre.GENERAL
                        }
                    }
                    result += Channel(
                        id = "${kind.name}:$id",
                        name = name,
                        url = when (kind) {
                            ContentKind.LIVE -> urls.live(id, hls)
                            ContentKind.MOVIE -> urls.movie(id, fields["container_extension"].orEmpty())
                            ContentKind.SERIES -> ""
                        },
                        logo = (fields["stream_icon"] ?: fields["cover"])?.ifBlank { null },
                        group = group,
                        country = Classifier.country(name, group),
                        genre = genre,
                        kind = kind,
                    )
                }
            }
            result
        }
    }

    /** Reads the string and number fields of one object and skips nested values. */
    private fun readFlatObject(reader: JsonReader): Map<String, String> {
        val fields = HashMap<String, String>()
        reader.beginObject()
        while (reader.hasNext()) {
            val key = reader.nextName()
            when (reader.peek()) {
                JsonToken.STRING, JsonToken.NUMBER -> fields[key] = reader.nextString()
                else -> reader.skipValue()
            }
        }
        reader.endObject()
        return fields
    }

    suspend fun episodes(account: Account, seriesChannelId: String): List<Episode> = withContext(Dispatchers.IO) {
        val urls = XtreamUrls(account.url, account.username, account.password)
        val id = seriesChannelId.substringAfter(':')
        val root = JSONObject(text(urls.api("get_series_info", "series_id" to id)))
        // "episodes" is an object keyed by season on most servers and an array of arrays on others.
        val seasons = ArrayList<JSONArray>()
        root.optJSONObject("episodes")?.let { byKey ->
            byKey.keys().asSequence().sortedBy { it.toIntOrNull() ?: 0 }
                .forEach { key -> byKey.optJSONArray(key)?.let(seasons::add) }
        }
        root.optJSONArray("episodes")?.let { array ->
            for (i in 0 until array.length()) array.optJSONArray(i)?.let(seasons::add)
        }
        seasons.flatMap { season ->
            (0 until season.length()).mapNotNull { i ->
                val o = season.optJSONObject(i) ?: return@mapNotNull null
                val episodeId = o.optString("id").ifBlank { return@mapNotNull null }
                val label = "S${o.optString("season", "?")} E${o.optString("episode_num", "?")}"
                Episode(
                    title = "$label · ${o.optString("title")}",
                    url = urls.episode(episodeId, o.optString("container_extension")),
                )
            }
        }
    }

    companion object {
        const val USER_AGENT = "HICHAMTV/1.0 (Android)"
    }
}
