package com.hichamkm.hichamtv.core

import java.io.BufferedReader

object M3uParser {
    const val MAX_CHANNELS = 100_000

    private val attribute = Regex("""([A-Za-z0-9_-]+)="([^"]*)"""")
    private val schemes = listOf("http://", "https://")

    private class Pending {
        var name: String? = null
        var attributes: Map<String, String> = emptyMap()
        var group: String? = null
        var userAgent: String? = null
        var referrer: String? = null
    }

    /**
     * Parses an IPTV playlist. When [reader] is a plain HLS stream instead of a channel
     * list, the result is a single channel pointing at [sourceUrl].
     */
    fun parse(reader: BufferedReader, sourceUrl: String, sourceName: String): List<Channel> {
        val channels = ArrayList<Channel>()
        val seen = HashSet<String>()
        var pending = Pending()

        while (channels.size < MAX_CHANNELS) {
            val line = (reader.readLine() ?: break).trim().removePrefix("\uFEFF")
            when {
                line.isEmpty() -> Unit
                line.startsWith("#EXT-X-") ->
                    return listOf(Channel(id = sourceUrl, name = sourceName, url = sourceUrl))
                line.startsWith("#EXTINF") -> {
                    pending = Pending()
                    pending.attributes = attribute.findAll(line)
                        .associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    pending.name = titleOf(line)
                }
                line.startsWith("#EXTGRP:") -> pending.group = line.substringAfter(':').trim()
                line.startsWith("#EXTVLCOPT:") -> {
                    val option = line.substringAfter(':')
                    val value = option.substringAfter('=', "")
                    when (option.substringBefore('=').lowercase()) {
                        "http-user-agent" -> pending.userAgent = value
                        "http-referrer" -> pending.referrer = value
                    }
                }
                line.startsWith("#") -> Unit
                else -> {
                    if (schemes.any { line.startsWith(it, ignoreCase = true) } && seen.add(line)) {
                        channels.add(toChannel(line, pending, channels.size + 1))
                    }
                    pending = Pending()
                }
            }
        }
        return channels
    }

    /** The title follows the first comma that is outside quoted attribute values. */
    private fun titleOf(line: String): String? {
        var quoted = false
        for (i in line.indices) {
            when (line[i]) {
                '"' -> quoted = !quoted
                ',' -> if (!quoted) return line.substring(i + 1).trim().ifEmpty { null }
            }
        }
        return null
    }

    private fun toChannel(url: String, p: Pending, number: Int): Channel {
        val name = p.name ?: p.attributes["tvg-name"]?.ifBlank { null } ?: "Channel $number"
        val group = p.attributes["group-title"]?.ifBlank { null } ?: p.group.orEmpty()
        val path = url.substringBefore('?').lowercase()
        val kind = if (path.endsWith(".mp4") || path.endsWith(".mkv") || path.endsWith(".avi")) {
            ContentKind.MOVIE
        } else {
            ContentKind.LIVE
        }
        return Channel(
            id = url,
            name = name,
            url = url,
            logo = p.attributes["tvg-logo"]?.ifBlank { null },
            group = group,
            country = Classifier.country(name, group, p.attributes["tvg-country"], p.attributes["tvg-id"]),
            genre = Classifier.genre(name, group),
            kind = kind,
            userAgent = p.userAgent?.ifBlank { null },
            referrer = p.referrer?.ifBlank { null },
        )
    }
}
