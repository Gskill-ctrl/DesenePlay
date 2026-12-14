package com.deseneplay.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsLayout
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalLightweightGraphics
import com.deseneplay.ui.design.LocalReducedMotion
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace
import com.deseneplay.ui.design.components.DsButton
import com.deseneplay.ui.design.components.DsButtonVariant
import com.deseneplay.ui.design.components.DsEmptyState
import com.deseneplay.ui.design.components.DsGlassSurface
import com.deseneplay.ui.design.components.DsLoadingState

/**
 * Catalog and playback placeholders, all built from design-system surfaces
 * ([DsShimmer], [DsGlassSurface], [DsEmptyState], [DsLoadingState]).
 */

/**
 * Shimmer-style loading placeholder for the catalog grid: six blank poster
 * skeletons at the card aspect ratio.
 */
@Composable
fun CatalogShimmer() {
    // Six skeletons used to own six independent infinite transitions. One clock
    // for the whole grid on the animated path, none at all when the device (or
    // the viewer) asked for cheaper graphics.
    val animate = !LocalLightweightGraphics.current && !LocalReducedMotion.current
    val sweep = if (animate) {
        rememberInfiniteTransition(label = "catalog-shimmer").animateFloat(
            initialValue = -1f,
            targetValue = 2f,
            animationSpec = infiniteRepeatable(
                animation = tween(DsMotion.SlowMs * 2, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "catalog-shimmer-sweep",
        )
    } else {
        null
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        contentPadding = PaddingValues(DsSpace.Xs),
        horizontalArrangement = Arrangement.spacedBy(DsSpace.Xs),
        verticalArrangement = Arrangement.spacedBy(DsSpace.Xs),
    ) {
        items(6) { FilmCardShimmer(sweep = sweep) }
    }
}

/**
 * One poster skeleton at the desktop/mobile card aspect.
 *
 * The sweep is read inside `drawBehind`, so a frame of animation redraws the
 * skeleton instead of recomposing the grid.
 */
@Composable
private fun FilmCardShimmer(sweep: State<Float>?) {
    val isMobile = LocalConfiguration.current.screenWidthDp < DsLayout.MobileWidthDp
    val aspect = if (isMobile) DsLayout.CardAspectMobile else DsLayout.CardAspect
    // Resolved here: `Ds.colors` is a composable read, so it cannot be touched
    // from the draw lambda below.
    val sweepColors = listOf(Ds.colors.background, Ds.colors.glassStrong, Ds.colors.background)
    DsGlassSurface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = Ds.colors.surface,
        borderWidth = 0.dp,
    ) {
        if (sweep == null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .background(Ds.colors.surfaceAlt),
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .drawBehind {
                        val x = sweep.value * 1000f
                        drawRect(
                            brush = Brush.linearGradient(
                                colors = sweepColors,
                                start = Offset(x, 0f),
                                end = Offset(x + 400f, 400f),
                            ),
                        )
                    },
            )
        }
    }
}

/**
 * Empty-state placeholder shown when the catalog has no results.
 */
@Composable
fun EmptyCatalogState(onBrowse: () -> Unit) {
    DsEmptyState(
        title = "Nu am găsit desene",
        message = "Încearcă alte filtre sau vezi tot catalogul.",
        kicker = "Niciun rezultat",
        modifier = Modifier.padding(horizontal = DsSpace.Xl, vertical = DsSpace.Xs),
        action = {
            DsButton(onClick = onBrowse, variant = DsButtonVariant.Primary) {
                Text("Resetează")
            }
        },
    )
}

/**
 * Empty-state placeholder shown when the user's My List is empty.
 */
@Composable
fun EmptyMyListState(onBrowse: () -> Unit) {
    Box(modifier = Modifier.padding(DsSpace.Xxl)) {
        DsEmptyState(
            title = "Lista ta este goală",
            message = "Adaugă desene favorite pentru a le găsi aici.",
            kicker = "Începe aici",
            action = {
                DsButton(onClick = onBrowse, variant = DsButtonVariant.Primary) {
                    Text("Explorează catalogul")
                }
            },
        )
    }
}

/**
 * Spinner shown while a screen's data is in flight.
 */
@Composable
fun WatchLoadingState() {
    DsLoadingState(label = "Se încarcă…")
}
