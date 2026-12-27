package com.hichamkm.hichamtv.core

import java.util.Locale

/** Best-effort detection of country and genre from playlist metadata. */
object Classifier {
    private val isoCodes: Set<String> = Locale.getISOCountries().toSet()

    private val aliases = mapOf("UK" to "GB", "KSA" to "SA", "UAE" to "AE", "USA" to "US", "MAR" to "MA")

    // Short tags that are ISO codes but are normally used for something else.
    private val ambiguous = setOf("TV", "HD", "SD", "AR", "VIP", "UHD", "FM", "ST", "PM", "AM")

    private val countryNames = mapOf(
        "morocco" to "MA", "maroc" to "MA", "المغرب" to "MA", "مغربية" to "MA",
        "france" to "FR", "فرنسا" to "FR", "spain" to "ES", "espagne" to "ES",
        "germany" to "DE", "italy" to "IT", "turkey" to "TR",
        "egypt" to "EG", "مصر" to "EG", "algeria" to "DZ", "الجزائر" to "DZ",
        "tunisia" to "TN", "تونس" to "TN", "qatar" to "QA", "قطر" to "QA",
        "saudi" to "SA", "السعودية" to "SA", "united kingdom" to "GB",
        "united states" to "US",
    )

    // "MA: name", "|FR| name", "[DE] name", "MA - group"
    private val prefix = Regex("""^\s*(?:[|\[(]\s*([A-Za-z]{2,3})\s*[|\])]|([A-Z]{2,3})\s*(?::|\||-\s))""")
    private val tvgIdSuffix = Regex("""\.([a-z]{2})(?:@.*)?$""")

    private fun normalize(code: String): String? {
        val c = code.uppercase(Locale.ROOT)
        val mapped = aliases[c] ?: c
        return if (mapped !in ambiguous && mapped in isoCodes) mapped else null
    }

    fun country(name: String, group: String, tvgCountry: String? = null, tvgId: String? = null): String? {
        tvgCountry?.split(';', ',')?.firstOrNull()?.trim()?.let { value ->
            normalize(value)?.let { return it }
        }
        for (text in listOf(group, name)) {
            val match = prefix.find(text) ?: continue
            val code = match.groupValues[1].ifEmpty { match.groupValues[2] }
            normalize(code)?.let { return it }
        }
        val lowered = group.lowercase(Locale.ROOT)
        countryNames.entries.firstOrNull { it.key in lowered }?.let { return it.value }
        return tvgId?.lowercase(Locale.ROOT)?.let { tvgIdSuffix.find(it) }?.let { normalize(it.groupValues[1]) }
    }

    private val genreKeywords: List<Pair<Genre, List<String>>> = listOf(
        Genre.KIDS to listOf("kids", "cartoon", "enfant", "jeunesse", "animation", "أطفال", "اطفال", "كرتون"),
        Genre.SPORT to listOf("sport", "football", "soccer", "رياض"),
        Genre.NEWS to listOf("news", "info", "actualit", "noticias", "أخبار", "اخبار", "إخباري"),
        Genre.DOCUMENTARY to listOf("docu", "nature", "discovery", "history", "وثائقي"),
        Genre.MOVIES to listOf("movie", "film", "cinema", "cinéma", "أفلام", "افلام", "سينما"),
        Genre.SERIES to listOf("series", "série", "drama", "مسلسل", "دراما"),
        Genre.MUSIC to listOf("music", "musique", "موسيقى", "أغاني"),
        Genre.RELIGIOUS to listOf("relig", "quran", "coran", "islam", "قرآن", "القران", "دينية", "إسلام"),
    )

    /** The group title wins over the channel name. */
    fun genre(name: String, group: String): Genre {
        for (text in listOf(group, name)) {
            val lowered = text.lowercase(Locale.ROOT)
            genreKeywords.firstOrNull { (_, words) -> words.any { it in lowered } }?.let { return it.first }
        }
        return Genre.GENERAL
    }
}
