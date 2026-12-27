package com.hichamkm.hichamtv.core

enum class ContentKind { LIVE, MOVIE, SERIES }

enum class Genre { NEWS, SPORT, DOCUMENTARY, MOVIES, SERIES, KIDS, MUSIC, RELIGIOUS, GENERAL }

data class Channel(
    /** Stable identifier inside one source. */
    val id: String,
    val name: String,
    val url: String,
    val logo: String? = null,
    val group: String = "",
    /** ISO 3166-1 alpha-2 code, or null when unknown. */
    val country: String? = null,
    val genre: Genre = Genre.GENERAL,
    val kind: ContentKind = ContentKind.LIVE,
    val userAgent: String? = null,
    val referrer: String? = null,
)
