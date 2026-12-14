package com.deseneplay.ui.tvx

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.SpaceBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp

/**
 * The 10-foot on-screen keyboard.
 *
 * Extracted from the Search destination so any screen can host a real
 * remote-driven keyboard without rebuilding it — the pattern was already right,
 * it simply lived in one screen. Rendering is unchanged from the Search
 * original: five letter rows of nine keys, then the action row, all at 56 dp
 * with 4 dp gaps.
 *
 * The Romanian letters are first-class keys (ă â î ș ț in the top rows, ș and ț
 * on the third), because every title in the catalog is Romanian and a keyboard
 * that cannot spell it is not a keyboard for this app.
 *
 * The component owns no query state: the caller passes the value and receives
 * every edit, so Search, the profile gate and anything later share one
 * behaviour instead of three.
 *
 * @param firstKeyRequester focus target for the top-left key, so the host can
 *   land the D-pad on the keyboard as entry focus or from a field.
 */
@Composable
fun TvxOnScreenKeyboard(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    firstKeyRequester: FocusRequester? = null,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TvxKeyboardKeyRows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                row.forEachIndexed { index, char ->
                    TvxSearchKey(
                        label = char.toString(),
                        onClick = { onValueChange(value + char) },
                        modifier = Modifier
                            .weight(1f)
                            .then(
                                if (rowIndex == 0 && index == 0 && firstKeyRequester != null) {
                                    Modifier.focusRequester(firstKeyRequester)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TvxSearchKey(
                label = "Spațiu",
                icon = Icons.Filled.SpaceBar,
                onClick = { onValueChange("$value ") },
                modifier = Modifier.weight(2f),
            )
            TvxSearchKey(
                label = "Șterge",
                icon = Icons.AutoMirrored.Filled.Backspace,
                onClick = { onValueChange(value.dropLast(1)) },
                modifier = Modifier.weight(1f),
            )
            TvxSearchKey(
                label = "Golește",
                onClick = { onValueChange("") },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** QWERTY row by row, with the Romanian alphabet folded into the first rows. */
private val TvxKeyboardKeyRows = listOf(
    "AĂÂBCDEFG",
    "HIÎJKLMNO",
    "PQRSȘTȚUV",
    "WXYZ0123",
    "456789",
)
