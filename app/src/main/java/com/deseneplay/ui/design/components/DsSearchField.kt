package com.deseneplay.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsRadius
import com.deseneplay.ui.design.DsSpace

/**
 * The two search fields the site renders:
 *
 * - [Toolbar] — `.catalog-toolbar .catalog-search`: pill, `--glass` fill,
 *   `--control-border` hairline, 44px tall.
 * - [Inline] — `.episode-search`: 7px radius, deep fill, hairline border,
 *   42px tall.
 */
enum class DsSearchFieldVariant { Toolbar, Inline }

/**
 * @param placeholder shown while the field is empty.
 * @param leading icon slot (the magnifier on both site variants).
 * @param trailing action slot, e.g. a clear button.
 */
@Composable
fun DsSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    variant: DsSearchFieldVariant = DsSearchFieldVariant.Toolbar,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val toolbar = variant == DsSearchFieldVariant.Toolbar
    val shape = RoundedCornerShape(if (toolbar) DsRadius.Pill else 7.dp)
    val textStyle = (if (toolbar) Ds.type.body else Ds.type.bodySm).copy(color = Ds.colors.text)

    Row(
        modifier = modifier
            .clip(shape)
            .background(if (toolbar) Ds.colors.glass else Ds.colors.backgroundAlt)
            .border(1.dp, if (toolbar) Ds.colors.controlBorder else Ds.colors.line, shape)
            .defaultMinSize(minHeight = if (toolbar) 44.dp else 42.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(DsSpace.Sm),
    ) {
        leading?.invoke()
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = textStyle,
                    color = Ds.colors.muted,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = textStyle,
                cursorBrush = SolidColor(Ds.colors.accent),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        trailing?.invoke()
    }
}
