package com.deseneplay.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deseneplay.ui.design.Ds

/**
 * The site header, at thumb scale: the rendered d-blob mark, the Bebas wordmark
 * with its cyan dot, a hairline rule and — on secondary routes — a glass back
 * control. It is the phone counterpart of `SiteHeader` in `ui/tvx/site`, with
 * the same mark, the same wordmark and the same ink bowl.
 */
@Composable
fun DesenePlayTopBar(
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Ds.colors.background)
            .statusBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .padding(start = if (onBack != null) 8.dp else PhoneMetrics.Gutter, end = PhoneMetrics.Gutter),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (onBack != null) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Ds.colors.glass)
                        .border(1.dp, Ds.colors.glassLine, CircleShape)
                        .clickable(onClick = onBack),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Înapoi",
                        tint = Ds.colors.text,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(Modifier.width(6.dp))
            }

            Image(
                painter = painterResource(com.deseneplay.R.drawable.site_logo),
                contentDescription = null,
                modifier = Modifier.size(width = 30.dp, height = 28.dp),
                contentScale = ContentScale.Fit,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "deseneplay",
                style = Ds.type.displayMd.copy(letterSpacing = (-0.5).sp),
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Clip,
            )
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(Ds.colors.cyan),
            )

            Spacer(Modifier.weight(1f))

            Box(
                modifier = Modifier
                    .size(width = 38.dp, height = 38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Ds.colors.cyan),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "D",
                    style = Ds.type.titleMd,
                    color = Ds.colors.ink,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Ds.colors.line),
        )
    }
}

