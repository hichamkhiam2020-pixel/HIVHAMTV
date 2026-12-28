package com.hichamkm.hichamtv

import com.hichamkm.hichamtv.data.M3u
import com.hichamkm.hichamtv.data.SOURCES
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.net.URL

/** Downloads the real playlists. Run with -Dlive=true. */
class LiveSourcesTest {
    @Test fun sourcesLoad() {
        assumeTrue(System.getProperty("live") == "true")
        val report = StringBuilder()
        val lists = SOURCES.map { source ->
            val entries = runCatching {
                URL(source.url).openStream().bufferedReader().useLines { M3u.parse(it, source.country) }
            }.onFailure { report.appendLine("${source.id}: ${it.message}") }.getOrDefault(emptyList())
            report.appendLine("${source.id}: ${entries.size}")
            entries
        }
        val channels = M3u.merge(lists)
        report.appendLine("merged: ${channels.size}, MA: ${channels.count { it.country == "MA" }}")
        File("build/sources.txt").writeText(report.toString())
        assertTrue(channels.size > 1000)
    }
}
