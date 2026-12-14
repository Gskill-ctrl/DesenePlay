package com.deseneplay.ui.components

import com.deseneplay.domain.models.Channel
import com.deseneplay.domain.models.Show

/**
 * The four channel "worlds" and their editorial copy, exactly as the 2026
 * website frames word them (`ui-rework/01-home-screen.kt`).
 *
 * Shared by the home channel grid and the Canale screen so the site's channel
 * numbering, taglines and colours cannot drift between the two.
 */

/** Site order: Jetix 01, Cartoon Network 02, Minimax 03, Boomerang 04. */
fun Channel.catalogOrder(): Int = when (this) {
    Channel.Jetix -> 1
    Channel.CartoonNetwork -> 2
    Channel.Minimax -> 3
    Channel.Boomerang -> 4
    Channel.Unknown -> 9
}

/** The one-line promise printed under each channel name. */
fun Channel.tagline(): String = when (this) {
    Channel.Jetix -> "Eroii intră în acțiune."
    Channel.CartoonNetwork -> "Imaginație fără pauză."
    Channel.Minimax -> "Povești cu suflet mare."
    Channel.Boomerang -> "Clasicii se întorc."
    Channel.Unknown -> ""
}

/** `Cartoon Network` rather than the enum spelling. */
fun Channel.displayLabel(): String = when (this) {
    Channel.Jetix -> "Jetix"
    Channel.CartoonNetwork -> "Cartoon Network"
    Channel.Minimax -> "Minimax"
    Channel.Boomerang -> "Boomerang"
    Channel.Unknown -> "Altele"
}

/** The channels present in the catalog, in site order. */
fun orderedChannels(shows: List<Show>): List<Channel> =
    Channel.entries
        .filter { it != Channel.Unknown }
        .sortedBy { it.catalogOrder() }
        .filter { channel -> shows.any { it.channel == channel } }

/** "26 de desene" with the Romanian plural. */
fun showCountLabel(count: Int): String = when {
    count == 1 -> "1 desen"
    count <= 19 -> "$count desene"
    else -> "$count de desene"
}

/** "4 lumi de explorat" / "1 lume de explorat". */
fun worldCountLabel(count: Int): String =
    if (count == 1) "1 lume de explorat" else "$count lumi de explorat"

/**
 * Romanian season count: `1 sezon`, `2 sezoane`, `20 de sezoane`.
 *
 * The "de" is required from twenty up, and a number that ends in 1 above 19
 * still takes it (`21 de sezoane`), because the agreement follows the whole
 * number, not its last digit. The hardcoded plural used to render "1 sezoane".
 */
fun seasonCountLabel(count: Int): String = when {
    count == 1 -> "1 sezon"
    count in 0..19 -> "$count sezoane"
    else -> "$count de sezoane"
}
