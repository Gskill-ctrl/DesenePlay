package com.deseneplay.ui.components

/**
 * Shorten [this] to fit, ending on a whole word.
 *
 * A card, a ticker entry and a result row all carry "year · channel", and the
 * channel is the token that tells two rows apart. Clipping mid-word turned the
 * one useful word into "CARTO…" and "BOOMERA…", so a layout that has to shorten
 * now cuts at the last space that fits and puts an ellipsis there.
 *
 * The result is never longer than [maxChars] including the ellipsis. A single
 * word longer than the budget is cut at the budget — there is no word boundary
 * to keep, and an empty string would be worse than a partial word.
 *
 * ```
 * "2001 · CARTOON NETWORK".truncateAtWord(18) // "2001 · CARTOON…"
 * "Boomerang".truncateAtWord(24)              // "Boomerang"
 * ```
 */
fun String.truncateAtWord(maxChars: Int, ellipsis: String = "…"): String {
    if (maxChars <= 0) return ""
    if (length <= maxChars) return this
    val budget = (maxChars - ellipsis.length).coerceAtLeast(1)
    if (budget >= length) return this
    val head = substring(0, budget)
    val lastSpace = head.lastIndexOf(' ')
    val cut = if (lastSpace > 0 && lastSpace < head.length - 1) head.substring(0, lastSpace) else head
    return cut.trimEnd().trimEnd('·', '-', ',') + ellipsis
}
