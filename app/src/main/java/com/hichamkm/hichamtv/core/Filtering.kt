package com.hichamkm.hichamtv.core

data class Filter(
    val kind: ContentKind = ContentKind.LIVE,
    val query: String = "",
    val country: String? = null,
    val genre: Genre? = null,
    val group: String? = null,
    val favoritesOnly: Boolean = false,
)

fun List<Channel>.applyFilter(filter: Filter, isFavorite: (Channel) -> Boolean): List<Channel> {
    val query = filter.query.trim()
    return filter { c ->
        // Favorites and search look across live, movies and series.
        (filter.favoritesOnly || query.isNotEmpty() || c.kind == filter.kind) &&
            (!filter.favoritesOnly || isFavorite(c)) &&
            (filter.country == null || c.country == filter.country) &&
            (filter.genre == null || c.genre == filter.genre) &&
            (filter.group == null || c.group == filter.group) &&
            (query.isEmpty() || c.name.contains(query, ignoreCase = true))
    }
}
