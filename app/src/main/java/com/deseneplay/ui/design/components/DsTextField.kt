package com.deseneplay.ui.design.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.design.DsRadius

/**
 * The form field: a mono label over a deep fill with the site's control
 * border, 52 dp tall. Passwords swap in [PasswordVisualTransformation] and the
 * password keyboard.
 *
 * @param keyboardType the keyboard the field asks for; ignored for passwords.
 * @param onDone what the keyboard's Done action does. Left null, Done only
 *   hides the keyboard, which is right for a field that is not last; the field
 *   that ends a form must pass the submit, or the action looks live and does
 *   nothing.
 * @param supportingText optional muted line under the field.
 */
@Composable
fun DsTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    isPassword: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
    onDone: (() -> Unit)? = null,
    supportingText: String? = null,
) {
    val shape = RoundedCornerShape(DsRadius.Sm)
    val keyboard = LocalSoftwareKeyboardController.current
    val textStyle = Ds.type.body.copy(color = if (value.isEmpty()) Ds.colors.text else Ds.colors.text)
    val keyboardActions = if (onDone == null) {
        KeyboardActions()
    } else {
        KeyboardActions(onDone = { keyboard?.hide(); onDone() })
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = Ds.type.eyebrow,
            color = Ds.colors.muted,
            maxLines = 1,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Ds.colors.backgroundAlt)
                .border(1.dp, Ds.colors.controlBorder.copy(alpha = 0.6f), shape)
                .defaultMinSize(minHeight = 52.dp)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        text = placeholder,
                        style = Ds.type.body,
                        color = Ds.colors.muted.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = textStyle,
                    cursorBrush = SolidColor(Ds.colors.accent),
                    singleLine = true,
                    visualTransformation = if (isPassword) {
                        PasswordVisualTransformation()
                    } else {
                        VisualTransformation.None
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (isPassword) KeyboardType.Password else keyboardType,
                        imeAction = imeAction,
                    ),
                    keyboardActions = keyboardActions,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (supportingText != null) {
            Text(
                text = supportingText,
                style = Ds.type.meta,
                color = Ds.colors.muted,
            )
        }
    }
}
