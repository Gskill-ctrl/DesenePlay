package com.deseneplay.ui.tvx.site

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import android.util.Log
import com.deseneplay.ui.components.PhoneTicker
import com.deseneplay.ui.components.PhoneTickerItem
import com.deseneplay.ui.design.DesenePlayTvTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * The recomposition guard for the 10-foot skin.
 *
 * Quantity: how many times a mounted subtree's body runs when an *unrelated*
 * piece of parent state changes. A subtree that can skip answers 0. That is the
 * number a 2 GB stick feels, because every non-zero answer repeats layout,
 * draw-state and allocation work for pixels nobody asked to move.
 *
 * Counted, not timed. `recomp()` logs from the composable body, and the body
 * only runs when Compose does not skip the group, so ShadowLog yields an exact
 * integer on the virtual clock: the same on every run and every machine.
 *
 * The component under test is written *directly* inside the `setContent` body
 * that reads `tick`. Routing it through a `@Composable` lambda parameter instead
 * gives it a group of its own, which skips on unchanged captures and hides the
 * very cost being measured — measured, not assumed: that confound read 0 for a
 * tree the compiler marks non-skippable.
 *
 * Re-measure with:
 * `./gradlew :app:testDebugUnitTest --tests '*SiteRecompositionCostTest*' -i`
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h915dp")
class SiteRecompositionCostTest {

    @get:Rule
    val compose = createComposeRule()

    private val tick = mutableIntStateOf(0)

    private val tickerStrip = SiteTickerStrip(List(4) { SiteTickerItem("Show $it", "slug-$it") })

    /** Mounts a body that reads [tick], then flips it [flips] times. */
    private fun flipParentThenCount(flips: Int = FLIPS) {
        ShadowLog.clear()
        repeat(flips) {
            tick.intValue++
            // Written outside a snapshot, so publish it before idling.
            Snapshot.sendApplyNotifications()
            compose.waitForIdle()
        }
        countOf_ = ShadowLog.getLogs().filter { it.tag == "Recomp" }.groupingBy { it.msg }.eachCount()
    }

    private var countOf_: Map<String, Int> = emptyMap()
    private fun runs(tag: String) = countOf_[tag] ?: 0

    @Test
    fun `an unrelated parent change does not re-run the site ticker`() {
        compose.setContent {
            DesenePlayTvTheme {
                if (tick.intValue >= 0) {
                    SiteTicker(strip = tickerStrip, onShow = {})
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.waitForIdle()
        flipParentThenCount()
        println("RECOMP SiteTicker runs=${runs("SiteTicker")} for $FLIPS parent flips")
        assertEquals(0, runs("SiteTicker"), "SiteTicker re-ran on a parent change that cannot affect it")
    }

    @Test
    fun `an unrelated parent change does not re-run the phone ticker`() {
        compose.setContent {
            DesenePlayTvTheme {
                if (tick.intValue >= 0) {
                    PhoneTicker(item = PhoneTickerItem("Label", "slug"), onShow = {})
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.waitForIdle()
        flipParentThenCount()
        println("RECOMP PhoneTicker runs=${runs("Ticker")} for $FLIPS parent flips")
        assertEquals(0, runs("Ticker"), "PhoneTicker re-ran on a parent change that cannot affect it")
    }

    @Test
    fun `the harness sees a recomposition that really happens`() {
        // Positive control. Without it the two zeros above are unfalsifiable: a
        // broken counter reports 0 for every composable, passing every guard.
        compose.setContent {
            DesenePlayTvTheme {
                if (tick.intValue >= 0) {
                    CalNonSkippable(payload = CalPayload("a"))
                    CalSkippable(count = 2)
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.waitForIdle()
        flipParentThenCount()
        println("RECOMP control nonSkippable=${runs("CalNonSkippable")} skippable=${runs("CalSkippable")}")
        assertTrue(runs("CalNonSkippable") == FLIPS, "a non-skippable child must re-run per flip, got ${runs("CalNonSkippable")}")
        assertEquals(0, runs("CalSkippable"), "a skippable sibling must not re-run")
    }

    @Test
    fun `the lifted text styles are built once and reused`() {
        val body = mutableListOf<androidx.compose.ui.text.TextStyle>()
        val mono = mutableListOf<androidx.compose.ui.text.TextStyle>()
        compose.setContent {
            DesenePlayTvTheme {
                if (tick.intValue >= 0) {
                    // Collected per composition pass: identity, not equality. A
                    // rebuilt-but-equal style passes an == check and is still an
                    // allocation the device paid for.
                    body += siteBody(14, 20)
                    mono += siteMono(14)
                    Box(Modifier.fillMaxSize())
                }
            }
        }
        compose.waitForIdle()
        repeat(3) {
            tick.intValue++
            Snapshot.sendApplyNotifications()
            compose.waitForIdle()
        }
        assertEquals(4, body.size, "expected one style per composition pass, got ${body.size}")
        assertSame(body.first(), body.last(), "siteBody allocated a new TextStyle per recomposition")
        assertSame(mono.first(), mono.last(), "siteMono allocated a new TextStyle per recomposition")
    }
}

@Composable
private fun CalNonSkippable(payload: CalPayload) {
    Log.d("Recomp", "CalNonSkippable")
    Box(Modifier.fillMaxSize()) { CalText(payload.label) }
}

/** No [equals]: every flip hands over a value that is unequal under `==` and `===`. */
private class CalPayload(val label: String)

@Composable
private fun CalSkippable(count: Int) {
    Log.d("Recomp", "CalSkippable")
    Box(Modifier.fillMaxSize()) { repeat(count) { CalText("$it") } }
}

@Composable
private fun CalText(s: String) { androidx.compose.material3.Text(s) }

private const val FLIPS = 5
