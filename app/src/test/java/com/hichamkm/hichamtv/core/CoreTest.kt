package com.hichamkm.hichamtv.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CoreTest {
    private fun parse(text: String) =
        M3uParser.parse(text.trimIndent().reader().buffered(), "https://example.com/list.m3u", "Mine")

    @Test fun parsesAttributesAndOptions() {
        val channel = parse(
            """
            #EXTM3U
            #EXTINF:-1 tvg-id="one.ma" tvg-logo="https://example.com/a.png" group-title="News, local",Channel One, HD
            #EXTVLCOPT:http-user-agent=Test/1.0
            https://example.com/1.m3u8
            """,
        ).single()
        assertEquals("Channel One, HD", channel.name)
        assertEquals("News, local", channel.group)
        assertEquals("MA", channel.country)
        assertEquals(Genre.NEWS, channel.genre)
        assertEquals("Test/1.0", channel.userAgent)
    }

    @Test fun skipsDuplicatesAndUnsupportedSchemes() {
        val list = parse(
            """
            #EXTM3U
            #EXTINF:-1,A
            https://example.com/a.ts
            #EXTINF:-1,A again
            https://example.com/a.ts
            #EXTINF:-1,Local
            file:///sdcard/x.mp4
            """,
        )
        assertEquals(listOf("A"), list.map { it.name })
    }

    @Test fun plainHlsStreamBecomesOneChannel() {
        val list = parse(
            """
            #EXTM3U
            #EXT-X-TARGETDURATION:6
            #EXTINF:6.0,
            seg0.ts
            """,
        )
        assertEquals("https://example.com/list.m3u", list.single().url)
        assertEquals("Mine", list.single().name)
    }

    @Test fun detectsCountry() {
        assertEquals("MA", Classifier.country("MA: Test", ""))
        assertEquals("FR", Classifier.country("Test", "|FR| Sport"))
        assertEquals("GB", Classifier.country("UK: Test", ""))
        assertEquals("MA", Classifier.country("Test", "قنوات المغرب"))
        assertNull(Classifier.country("Test TV", "HD - General"))
    }

    @Test fun detectsGenre() {
        assertEquals(Genre.SPORT, Classifier.genre("Alpha", "رياضة"))
        assertEquals(Genre.DOCUMENTARY, Classifier.genre("Alpha", "Documentaires"))
        assertEquals(Genre.GENERAL, Classifier.genre("Alpha", "Other"))
    }

    @Test fun buildsXtreamUrls() {
        val urls = XtreamUrls("host.test:8080/player_api.php?x=1", "user name", "p&ss/word")
        assertEquals("http://host.test:8080", urls.base)
        assertEquals(
            "http://host.test:8080/player_api.php?username=user+name&password=p%26ss%2Fword&action=get_live_streams",
            urls.api("get_live_streams"),
        )
        assertEquals("http://host.test:8080/live/user%20name/p%26ss%2Fword/7.m3u8", urls.live("7", true))
    }

    @Test fun filtersByKindSearchAndFavorites() {
        val live = Channel("1", "Atlas News", "u1", country = "MA", genre = Genre.NEWS)
        val movie = Channel("2", "Atlas Film", "u2", kind = ContentKind.MOVIE)
        val all = listOf(live, movie)
        assertEquals(listOf(live), all.applyFilter(Filter()) { false })
        assertEquals(all, all.applyFilter(Filter(query = "atlas")) { false })
        assertEquals(listOf(movie), all.applyFilter(Filter(favoritesOnly = true)) { it.id == "2" })
        assertEquals(listOf(live), all.applyFilter(Filter(country = "MA", genre = Genre.NEWS)) { false })
    }
}
