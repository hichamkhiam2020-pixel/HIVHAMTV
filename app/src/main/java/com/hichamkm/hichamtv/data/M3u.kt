package com.hichamkm.hichamtv.data

import java.util.Locale

/** One playable address with the headers some servers require. */
data class Stream(val url: String, val userAgent: String = "", val referrer: String = "")

data class Entry(
    val name: String, val tvgId: String, val logo: String, val group: String,
    val country: String, val stream: Stream
)

data class Channel(
    val id: String, val name: String, val logo: String, val country: String,
    val categories: Set<Category>, val streams: List<Stream>
)

enum class Category(val words: List<String>) {
    SPORTS(listOf("sport")),
    MOVIES(listOf("movie", "film", "cinema", "series")),
    NEWS(listOf("news", "actualit")),
    KIDS(listOf("kids", "children", "animation", "cartoon")),
    DOCUMENTARY(listOf("documentary", "science", "education")),
    MUSIC(listOf("music")),
    ENTERTAINMENT(listOf("entertainment", "comedy", "general"))
}

object M3u {
    private val attribute = Regex("""([\w-]+)="([^"]*)"""")
    private val unsupportedHosts = listOf("youtube.com", "youtu.be", "twitch.tv", "dailymotion.com/video")

    /** Reads lines one at a time so that large playlists are not held twice in memory. */
    fun parse(lines: Sequence<String>, defaultCountry: String = ""): List<Entry> {
        val result = ArrayList<Entry>()
        var info: String? = null
        var userAgent = ""
        var referrer = ""
        for (raw in lines) {
            val line = raw.trim().removePrefix("\uFEFF")
            when {
                line.startsWith("#EXTINF") -> { info = line; userAgent = ""; referrer = "" }
                line.startsWith("#EXTVLCOPT:http-user-agent=") -> userAgent = line.substringAfter('=')
                line.startsWith("#EXTVLCOPT:http-referrer=") -> referrer = line.substringAfter('=')
                line.isEmpty() || line.startsWith("#") -> Unit
                else -> {
                    val header = info ?: continue
                    info = null
                    if (!line.startsWith("http", true) && !line.startsWith("rtsp", true)) continue
                    if (unsupportedHosts.any { line.contains(it, true) }) continue
                    val attrs = attribute.findAll(header).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    val name = title(header)
                    val group = attrs["group-title"].orEmpty()
                    if (name.isEmpty() || group.contains("XXX", true)) continue
                    val tvgId = attrs["tvg-id"].orEmpty()
                    result.add(Entry(
                        name, tvgId, attrs["tvg-logo"].orEmpty(), group,
                        attrs["tvg-country"]?.take(2)?.uppercase().takeUnless { it.isNullOrEmpty() }
                            ?: countryOf(tvgId, group).ifEmpty { defaultCountry },
                        Stream(line, attrs["user-agent"] ?: attrs["http-user-agent"] ?: userAgent,
                            attrs["http-referrer"] ?: referrer)
                    ))
                }
            }
        }
        return result
    }

    /** The title follows the first comma that is outside quoted attribute values. */
    private fun title(header: String): String {
        var quoted = false
        header.forEachIndexed { i, c ->
            if (c == '"') quoted = !quoted
            else if (c == ',' && !quoted) return header.substring(i + 1).trim()
        }
        return ""
    }

    private val countryNames: Map<String, String> by lazy {
        Locale.getISOCountries().associateBy { Locale("", it).getDisplayCountry(Locale.ENGLISH).lowercase() }
    }
    private val isoCodes by lazy { Locale.getISOCountries().toHashSet() }

    /** iptv-org ids look like "Name.ma@SD"; Free-TV uses the country name as the group. */
    private fun countryOf(tvgId: String, group: String): String {
        var code = tvgId.substringBefore('@').substringAfterLast('.', "").uppercase()
        if (code == "UK") code = "GB"
        return if (code in isoCodes) code else countryNames[group.lowercase()].orEmpty()
    }

    fun categoriesOf(group: String): Set<Category> {
        val parts = group.lowercase().split(';')
        return Category.entries.filter { c -> parts.any { p -> c.words.any { p.startsWith(it) || p.contains(" $it") } } }.toSet()
    }

    /**
     * Merges playlists that overlap: entries with the same id (or name and country), or the same
     * stream address, become one channel. Extra addresses are kept as fallbacks.
     */
    fun merge(lists: List<List<Entry>>): List<Channel> {
        class Builder(val id: String, val name: String) {
            var logo = ""
            var country = ""
            val categories = HashSet<Category>()
            val streams = LinkedHashMap<String, Stream>()
        }
        val byKey = LinkedHashMap<String, Builder>()
        val byUrl = HashMap<String, Builder>()
        for (entry in lists.asSequence().flatten()) {
            val key = entry.tvgId.substringBefore('@').lowercase().ifEmpty {
                entry.name.lowercase().replace(Regex("""\(.*?\)|\[.*?]|\s+"""), "") + "|" + entry.country
            }
            val builder = byUrl[entry.stream.url] ?: byKey.getOrPut(key) { Builder(key, entry.name) }
            byUrl[entry.stream.url] = builder
            if (builder.logo.isEmpty()) builder.logo = entry.logo
            if (builder.country.isEmpty()) builder.country = entry.country
            builder.categories.addAll(categoriesOf(entry.group))
            builder.streams.putIfAbsent(entry.stream.url, entry.stream)
        }
        return byKey.values.map {
            Channel(it.id, it.name, it.logo, it.country, it.categories, it.streams.values.toList())
        }.sortedBy { it.name.lowercase() }
    }
}
