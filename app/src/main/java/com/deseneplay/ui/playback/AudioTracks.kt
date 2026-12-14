package com.deseneplay.ui.playback

/** One audio track a stream offers. */
data class AudioTrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val language: String?,
    val label: String,
    val selected: Boolean = false
)

/**
 * Policy for which audio track a DesenePlay stream should play, and what to call it.
 *
 * The catalogue is Romanian, so a stream that carries an English (or Hungarian,
 * or silent) track as well must not start in it. This is the whole policy, kept
 * free of Media3 types so it can be proven on the JVM: the player reports what
 * the stream has, this decides what to select.
 *
 * The codes are matched in both the ISO-639-2/T form (`ron`) and the
 * bibliographic form (`rum`) plus the legacy Moldovan codes, because Romanian
 * streams are tagged inconsistently across the catalogue.
 */
object AudioTracks {

    /** The language code the player should prefer. */
    const val PREFERRED_LANGUAGE: String = "ro"

    private val LANGUAGE_NAMES = mapOf(
        "ro" to "Română",
        "en" to "Engleză",
        "hu" to "Maghiară",
        "de" to "Germană",
        "fr" to "Franceză",
        "es" to "Spaniolă",
        "it" to "Italiană",
        "ru" to "Rusă",
        "bg" to "Bulgară",
        "uk" to "Ucraineană",
        "sr" to "Sârbă",
        "tr" to "Turcă",
    )

    /**
     * The language code reduced to its primary subtag, with the Romanian
     * aliases folded onto `ro`; null when the stream does not really say.
     */
    fun normalize(language: String?): String? {
        val code = language
            ?.trim()
            ?.lowercase()
            ?.replace('_', '-')
            ?.substringBefore('-')
            ?: return null
        if (code.isEmpty() || code == "und" || code == "unknown" || code == "zxx") return null
        // Both ISO-639-2 spellings of every language the app names, so a stream
        // tagged `eng` reads "Engleză" instead of the bare code `ENG`.
        return when (code) {
            "ron", "rum", "mo", "mol" -> "ro"
            "eng" -> "en"
            "hun" -> "hu"
            "deu", "ger" -> "de"
            "fra", "fre" -> "fr"
            "spa" -> "es"
            "ita" -> "it"
            "rus" -> "ru"
            "bul" -> "bg"
            "ukr" -> "uk"
            "srp" -> "sr"
            "tur" -> "tr"
            else -> code
        }
    }

    fun isRomanian(language: String?): Boolean = normalize(language) == "ro"

    /**
     * "Română", the upper-cased code, the container's own label, or "Pista N".
     *
     * The container label is the fallback that makes an unusual code (a stream
     * tagged `qaa`, or a dub the site named itself) readable instead of `QAA`.
     */
    fun label(language: String?, position: Int, containerLabel: String? = null): String {
        val named = containerLabel?.trim()?.takeIf { it.isNotEmpty() }
        val code = normalize(language) ?: return named ?: "Pista ${position + 1}"
        return LANGUAGE_NAMES[code] ?: named ?: code.uppercase()
    }

    /**
     * "Română", the upper-cased code, the container's own label, or "Pista N".
     *
     * The codes are matched in both the modern ISO-639-2/T form (`ron`) and the
     * bibliographic form (`rum`) plus the legacy Moldovan codes, because Romanian
     * streams are tagged inconsistently across the catalogue.
     */
    fun defaultIndex(options: List<AudioTrackOption>): Int? {
        if (options.isEmpty()) return null
        val romanian = options.indexOfFirst { isRomanian(it.language) }
        if (romanian >= 0) return romanian
        val selected = options.indexOfFirst { it.selected }
        if (selected >= 0) return selected
        return 0
    }

    /** True when the OSD needs to offer a choice at all. */
    fun hasChoice(options: List<AudioTrackOption>): Boolean = options.size > 1

    /**
     * What the OSD's audio control reads.
     *
     * Any stream with more than one audio track gets the control, whatever the
     * languages are and whatever the engine has marked as selected. It used to
     * depend on a selected track being reported, so a dual-audio stream whose
     * selection had not settled showed no control at all — the one case the
     * control exists for.
     */
    fun summary(options: List<AudioTrackOption>): String? {
        if (!hasChoice(options)) return null
        return options.firstOrNull { it.selected }?.label ?: options.first().label
    }
}