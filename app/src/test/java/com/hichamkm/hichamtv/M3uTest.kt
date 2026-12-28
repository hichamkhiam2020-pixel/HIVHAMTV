package com.hichamkm.hichamtv

import com.hichamkm.hichamtv.data.Category
import com.hichamkm.hichamtv.data.M3u
import org.junit.Assert.assertEquals
import org.junit.Test

class M3uTest {
    private val sample = """
        #EXTM3U
        #EXTINF:-1 tvg-id="One.ma@SD" tvg-logo="http://x/l.png" group-title="News;Sports",One, HD
        #EXTVLCOPT:http-referrer=http://ref/
        http://x/one.m3u8
        #EXTINF:-1 tvg-id="One.ma@HD" group-title="News",One HD
        http://x/one-hd.m3u8
        #EXTINF:-1 group-title="Morocco",Two
        http://x/two.m3u8
        #EXTINF:-1,Video site
        https://www.youtube.com/watch?v=1
    """.trimIndent()

    @Test fun parsesAndMerges() {
        val entries = M3u.parse(sample.lineSequence())
        assertEquals(3, entries.size)
        assertEquals("One, HD", entries[0].name)
        assertEquals("http://ref/", entries[0].stream.referrer)
        val channels = M3u.merge(listOf(entries, entries))
        assertEquals(2, channels.size)
        val one = channels.first { it.id == "one.ma" }
        assertEquals("MA", one.country)
        assertEquals(2, one.streams.size)
        assertEquals(setOf(Category.NEWS, Category.SPORTS), one.categories)
        assertEquals("MA", channels.first { it.name == "Two" }.country)
    }
}
