package com.hichamkm.hichamtv.data

enum class SourceType { M3U, XTREAM }

data class Account(
    val id: String,
    val name: String,
    val type: SourceType,
    /** Playlist URL for M3U, server address for Xtream. */
    val url: String,
    val username: String = "",
    val password: String = "",
)
