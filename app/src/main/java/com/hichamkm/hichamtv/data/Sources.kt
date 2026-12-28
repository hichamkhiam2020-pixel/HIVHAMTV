package com.hichamkm.hichamtv.data

data class Source(val id: String, val url: String, val country: String = "")

private const val ORG = "https://iptv-org.github.io/iptv"

/** Public playlists. Country lists come first so their metadata wins when merging. */
val SOURCES = listOf(
    Source("Maroc", "$ORG/countries/ma.m3u", "MA"),
    Source("France", "$ORG/countries/fr.m3u", "FR"),
    Source("Deutschland", "$ORG/countries/de.m3u", "DE"),
    Source("USA", "$ORG/countries/us.m3u", "US"),
    Source("Egypt", "$ORG/countries/eg.m3u", "EG"),
    Source("Free-TV", "https://raw.githubusercontent.com/Free-TV/IPTV/master/playlist.m3u8"),
    Source("iptv-org", "$ORG/index.m3u"),
    Source("iptv-org categories", "$ORG/index.category.m3u"),
    Source("iptv-org countries", "$ORG/index.country.m3u"),
    Source("iptv-org languages", "$ORG/index.language.m3u")
)
