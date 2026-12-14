package com.deseneplay.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deseneplay.domain.models.Episode
import com.deseneplay.ui.components.PhoneChoiceChip
import com.deseneplay.ui.components.PhoneHairline
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhoneSectionHeading
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.components.DsSearchField
import com.deseneplay.ui.design.components.DsSearchFieldVariant

/**
 * Episodes — season and status filters, the episode search and one panel per
 * season, as individual lazy items.
 *
 * The section used to be one `LazyColumn` item holding a `Column` of every row,
 * so a 166-episode show composed 166 rows and their hairlines on first frame. It
 * is now emitted into the caller's list: one item for the head, one per season
 * label, and one per episode row. `ShowDetailScreen` calls [episodeSectionItems]
 * from its own `LazyColumn`; [EpisodeListSection] keeps the standalone entry
 * point its tests use.
 */

/** The three filters the episode section keeps, hoisted so the rows stay lazy. */
@Stable
class EpisodeFilterState {
    var season by mutableStateOf(0)
    var status by mutableStateOf(0)
    var query by mutableStateOf("")
}

@Composable
fun rememberEpisodeFilterState(): EpisodeFilterState = remember { EpisodeFilterState() }

/**
 * Emits the episode section into [this] list: the head (heading, chips, search,
 * empty result line), one season label per season and one item per visible row.
 *
 * @param headerTopPadding space above the section, so the caller keeps its own
 *   block rhythm instead of the section owning it.
 */
internal fun LazyListScope.episodeSectionItems(
    episodes: List<Episode>,
    onPlay: (season: Int, number: Int) -> Unit,
    filters: EpisodeFilterState,
    headerTopPadding: Dp = 22.dp,
) {
    if (episodes.isEmpty()) {
        item(key = "episodes-empty") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = PhoneMetrics.Gutter,
                        end = PhoneMetrics.Gutter,
                        top = headerTopPadding,
                    ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PhoneSectionHeading(title = "Episoade")
                Text(
                    text = "Nicio episodă disponibilă pentru acest serial.",
                    style = Ds.type.body,
                    color = Ds.colors.muted,
                )
            }
        }
        return
    }

    // The chips always list every season; the rows follow the current filters.
    val seasons = episodes.map { it.season }.distinct().sorted()
    val rowsBySeason = episodes
        .filter { episode ->
            (filters.season == 0 || episode.season == filters.season) &&
                matchesStatus(episode, filters.status) &&
                (filters.query.isBlank() || episode.name.contains(filters.query, ignoreCase = true))
        }
        .groupBy { it.season }
        .toSortedMap()
        .mapValues { (_, rows) -> rows.sortedBy { it.number } }

    item(key = "episodes-header") {
        EpisodeSectionHeader(
            episodes = episodes,
            seasons = seasons,
            matches = rowsBySeason.values.sumOf { it.size },
            filters = filters,
            modifier = Modifier.padding(
                start = PhoneMetrics.Gutter,
                end = PhoneMetrics.Gutter,
                top = headerTopPadding,
            ),
        )
    }

    rowsBySeason.forEach { (season, rows) ->
        item(key = "season-$season") {
            PhoneKicker(
                text = "Sezonul $season",
                color = Ds.colors.cyan,
                modifier = Modifier.padding(
                    start = PhoneMetrics.Gutter,
                    end = PhoneMetrics.Gutter,
                    top = 12.dp,
                    bottom = 8.dp,
                ),
            )
        }

        // The key carries the id as well as the number: two rows of one season
        // never share a key, so a filtered or re-sorted list cannot crash the list.
        itemsIndexed(items = rows, key = { _, ep -> "ep-$season-${ep.number}-${ep.id}" }) { index, episode ->
            EpisodePanelRow(
                episode = episode,
                first = index == 0,
                last = index == rows.lastIndex,
                onPlay = { onPlay(episode.season, episode.number) },
                modifier = Modifier.padding(horizontal = PhoneMetrics.Gutter),
            )
        }
    }
}

/** The section head: heading with the seen count, the filter chips and the search. */
@Composable
private fun EpisodeSectionHeader(
    episodes: List<Episode>,
    seasons: List<Int>,
    matches: Int,
    filters: EpisodeFilterState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val watched = episodes.count { it.completed }
        PhoneSectionHeading(
            title = "Episoade",
            kicker = if (seasons.size == 1) "SEZONUL ${seasons.first()}" else "${seasons.size} SEZOANE",
            trailing = if (watched > 0) "$watched văzute" else null,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (seasons.size > 1) {
                PhoneChoiceChip(
                    label = "Toate sezoanele",
                    selected = filters.season == 0,
                    onClick = { filters.season = 0 },
                )
                seasons.forEach { season ->
                    PhoneChoiceChip(
                        label = "Sezonul $season",
                        selected = filters.season == season,
                        onClick = { filters.season = season },
                    )
                }
            }
            statusLabels.forEachIndexed { index, label ->
                PhoneChoiceChip(
                    label = label,
                    selected = filters.status == index,
                    accent = Ds.colors.gold,
                    onClick = { filters.status = index },
                )
            }
        }

        DsSearchField(
            value = filters.query,
            onValueChange = { filters.query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = "Caută în episoade…",
            variant = DsSearchFieldVariant.Inline,
            leading = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = Ds.colors.muted,
                    modifier = Modifier.size(18.dp),
                )
            },
            trailing = {
                if (filters.query.isNotEmpty()) {
                    IconButton(onClick = { filters.query = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Șterge",
                            tint = Ds.colors.muted,
                        )
                    }
                }
            },
        )

        if (matches == 0) {
            Text(
                text = "Niciun rezultat pentru filtrele selectate.",
                style = Ds.type.body,
                color = Ds.colors.muted,
            )
        }
    }
}

/**
 * One lazy row of a season panel.
 *
 * The panel used to be a single `PhonePanel` wrapped around every row. Now each
 * row is its own list item, so each row paints its slice of that panel: the
 * surface fill, the left and right rim, the hairline under every row but the
 * last, and the rounded ends on the first and last row. The slices draw the
 * one panel's outline — no edge is doubled at a seam, because a middle row
 * only ever shows the two side lines.
 *
 * @param first true for the top row of the season, which rounds its top corners.
 * @param last true for the bottom row, which rounds its bottom corners and drops
 *   the hairline.
 */
@Composable
private fun EpisodePanelRow(
    episode: Episode,
    first: Boolean,
    last: Boolean,
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val radius = PhoneMetrics.CardRadius
    val shape = RoundedCornerShape(
        topStart = if (first) radius else 0.dp,
        topEnd = if (first) radius else 0.dp,
        bottomStart = if (last) radius else 0.dp,
        bottomEnd = if (last) radius else 0.dp,
    )
    val rim = Ds.colors.glassLine
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Ds.colors.surface)
            .drawWithContent {
                drawContent()
                drawPanelRim(rim = rim, radius = radius.toPx(), first = first, last = last)
            },
    ) {
        EpisodeRow(episode = episode, onPlay = onPlay)
        if (!last) {
            PhoneHairline(modifier = Modifier.padding(horizontal = 14.dp))
        }
    }
}

/**
 * Draws this row's slice of the panel rim.
 *
 * One rounded outline is drawn for a rect that reaches past the row on the open
 * sides. The row's own clip drops whatever falls outside it, so a middle row
 * keeps only its two side lines, the first row adds the top line and its two
 * corners, and the last row the bottom line and its two corners. The stroke is
 * inset by half its width, so the rim sits inside the row exactly like the
 * panel border it replaces.
 */
private fun DrawScope.drawPanelRim(rim: Color, radius: Float, first: Boolean, last: Boolean) {
    val stroke = 1.dp.toPx()
    val half = stroke / 2f
    // A row shorter than the two corners still keeps its outline inside itself.
    val r = radius.coerceAtMost(size.height / 2f)
    val top = if (first) half else -r
    val bottom = if (last) size.height - half else size.height + r

    drawRoundRect(
        color = rim,
        topLeft = Offset(half, top),
        size = Size(size.width - stroke, bottom - top),
        cornerRadius = CornerRadius(r),
        style = Stroke(stroke),
    )
}

private const val STATUS_ALL = 0
private const val STATUS_UNSEEN = 1
private const val STATUS_WATCHED = 2

private fun matchesStatus(episode: Episode, statusFilter: Int): Boolean = when (statusFilter) {
    STATUS_UNSEEN -> !episode.completed
    STATUS_WATCHED -> episode.completed
    else -> true
}

private val statusLabels = listOf("Toate", "Nevăzute", "Văzute")
