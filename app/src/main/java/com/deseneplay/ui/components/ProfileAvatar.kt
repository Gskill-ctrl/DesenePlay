package com.deseneplay.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deseneplay.domain.models.ProfileRules
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons

/** The six avatar glyphs, in the order stored by `avatarIndex`. */
private val avatarIcons: List<ImageVector> = listOf(
    AppIcons.Smile,
    AppIcons.Spark,
    AppIcons.Star,
    AppIcons.Planet,
    AppIcons.Mountain,
    AppIcons.Heart,
)

/** One avatar: a coloured disc with a cartoon glyph, shared by phone and TV. */
@Composable
fun ProfileAvatar(
    avatarIndex: Int,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    contentDescription: String? = null,
) {
    val tints = listOf(
        Ds.colors.cyan,
        Ds.colors.gold,
        Ds.colors.pink,
        Ds.colors.green,
        Ds.colors.accent,
        Ds.colors.lime,
    )
    val icon = avatarIcons[avatarIndex.mod(avatarIcons.size)]
    val tint = tints[avatarIndex.mod(tints.size)]
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(tint),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Ds.colors.ink,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

/** Phone avatar picker: a 3-wide grid of the six avatars. */
@Composable
fun ProfileAvatarPicker(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        (0 until ProfileRules.AvatarCount).chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                row.forEach { index ->
                    val isSelected = index == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .background(if (isSelected) Ds.colors.glassStrong else Ds.colors.glass)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Ds.colors.accent else Ds.colors.line,
                                shape = shape,
                            )
                            .semantics { contentDescription = "Avatar ${index + 1}" }
                            .clickable { onSelect(index) }
                            .padding(vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ProfileAvatar(avatarIndex = index, size = 52.dp)
                        if (isSelected) {
                            Icon(
                                imageVector = AppIcons.Check,
                                contentDescription = null,
                                tint = Ds.colors.accent,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(8.dp)
                                    .size(16.dp),
                            )
                        }
                    }
                }
                repeat(3 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}
