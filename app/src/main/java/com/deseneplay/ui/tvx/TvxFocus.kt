package com.deseneplay.ui.tvx

import android.content.Context
import android.media.AudioManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsMotion
import com.deseneplay.ui.design.LocalReducedMotion

/**
 * D-pad feedback for every navigable surface.
 *
 * `androidx.tv.material3` would provide the same behaviours, but this project is
 * pinned to Compose 1.6 / Compose compiler 1.5.8; pulling the TV artifacts would
 * drag the runtime to 1.7 and break the compiler. So the three things TV cards
 * actually need are implemented here directly:
 *
 * 1. focus scale — 1.08 on poster cards and 1.06 on channel tiles (the handoff's
 *    values), 1.05 on buttons, and barely-over-1 on full-width rows, where a
 *    larger scale would push the surface into the row above or below,
 * 2. a coloured focus ring plus glow instead of Material's default indication,
 * 3. select / focus sounds from the system FX mixer.
 */
class TvxSound(private val context: Context) {
    private val audio = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun focus() {
        audio?.playSoundEffect(AudioManager.FX_FOCUS_NAVIGATION_UP, 0.35f)
    }

    fun select() {
        audio?.playSoundEffect(AudioManager.FX_KEY_CLICK, 0.5f)
    }
}

val LocalTvxSound = staticCompositionLocalOf<TvxSound?> { null }

@Composable
fun TvxSoundProvider(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val sound = remember(context) { TvxSound(context) }
    CompositionLocalProvider(LocalTvxSound provides sound, content = content)
}

/**
 * Entry focus for a TV route: puts the D-pad on [requester] as the destination
 * appears, so the first press always lands somewhere visible.
 *
 * The request waits for drawn frames rather than a guessed delay: focus can only
 * move to a node that has been laid out and attached. A destination that mounts
 * under a navigation transition can take more than one frame to get there, so a
 * handful of frames are tried and the first success wins. [key] re-runs the
 * request when the screen's content changes identity — a different show, channel
 * or filter result.
 *
 * A target that never materialises (an empty grid, a route with no focusable
 * content) leaves focus where it was: a no-op, not an error.
 */
@Composable
fun TvxEntryFocus(requester: FocusRequester, key: Any? = Unit) {
    LaunchedEffect(key) {
        repeat(4) {
            withFrameNanos { }
            if (runCatching { requester.requestFocus() }.isSuccess) return@LaunchedEffect
        }
    }
}

/**
 * Focusable TV surface: scale + ring, with click and sound handled.
 *
 * Elevation shadows were dropped: on a translucent card the platform shadow
 * layer showed through as a rectangular patch, and a 26dp shadow per focused
 * card is expensive on the Chromecast's GPU. The ring plus 1.06 scale reads
 * clearly at ten feet and costs nothing.
 *
 * @param content receives `focused` so cards can tint their own contents.
 */
@Composable
fun TvxFocusCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(12.dp),
    focusColor: Color = Ds.colors.focus, // spec: cyan --color-focus, not accent (amber/purple)
    focusedScale: Float = 1.05f,           // spec: 1.05 precise
    baseColor: Color = Ds.colors.surface,
    borderStroke: Dp = 4.dp,               // 10-foot focus ring: 4dp (2 px at 1080p)
    enabled: Boolean = true,
    content: @Composable BoxScope.(focused: Boolean) -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val sound = LocalTvxSound.current
    val reducedMotion = LocalReducedMotion.current

    val scale by animateFloatAsState(
        targetValue = if (focused) focusedScale else 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(220, easing = DsMotion.EaseOut),
        label = "tvx-scale",
    )
    val ring by animateColorAsState(
        targetValue = if (focused) focusColor else Ds.colors.glassLine,
        animationSpec = if (reducedMotion) tween(0) else tween(180),
        label = "tvx-ring",
    )
    Box(modifier = modifier.padding(8.dp)) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(baseColor)
                .border(if (focused) borderStroke else 1.dp, ring, shape)
                .onFocusChanged { state ->
                    if (state.isFocused && !focused) sound?.focus()
                    focused = state.isFocused
                }
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                ) {
                    sound?.select()
                    onClick()
                },
        ) {
            content(focused)
        }
    }
}
