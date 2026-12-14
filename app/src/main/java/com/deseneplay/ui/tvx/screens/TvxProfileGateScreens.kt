package com.deseneplay.ui.tvx.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.domain.models.ProfileRules
import com.deseneplay.domain.models.ViewerProfile
import com.deseneplay.ui.components.ProfileAvatar
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.icons.AppIcons
import com.deseneplay.ui.tvx.TvxButton
import com.deseneplay.ui.tvx.TvxButtonVariant
import com.deseneplay.ui.tvx.TvxEntryFocus
import com.deseneplay.ui.tvx.TvxFocusCard
import com.deseneplay.ui.tvx.TvxKicker
import com.deseneplay.ui.tvx.TvxLoading
import com.deseneplay.ui.tvx.TvxOnScreenKeyboard
import com.deseneplay.ui.viewmodel.ProfileViewModel

/**
 * The TV first-run page: a name and an avatar, with no account, email or
 * password.
 *
 * A remote alone completes it. The name field is a focus stop, not a text
 * input: the centre key moves the ring to the app's own 10-foot keyboard
 * instead of opening the system IME, which on a television swallowed the D-pad
 * and typed a stray letter on the key that was supposed to confirm. The avatar
 * row is always on screen — the copy promises an avatar, so the first frame
 * shows one.
 *
 * The D-pad reads top to bottom: name, then the avatars, then the submit
 * control, with the keyboard one step to the right.
 */
@Composable
fun TvxCreateProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val form by viewModel.form.collectAsStateWithLifecycle()
    val firstStop = remember { FocusRequester() }
    val firstKey = remember { FocusRequester() }
    TvxEntryFocus(firstStop)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(Ds.colors.background)
            .padding(horizontal = 48.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
        ) {
            TvxKicker("PROFIL NOU", Ds.colors.accent)
            Text(
                text = "Cine se uită?",
                style = Ds.type.displayLg,
                color = Ds.colors.text,
            )
            Text(
                text = "Alege un nume și un avatar. Nu ai nevoie de email sau parolă.",
                style = Ds.type.bodyCopy,
                color = Ds.colors.muted,
            )

            TvxNameField(
                value = form.name,
                onOpenKeyboard = { runCatching { firstKey.requestFocus() } },
                focusRequester = firstStop,
            )

            Text(
                text = "ALEGE UN AVATAR",
                style = Ds.type.kicker,
                color = Ds.colors.muted,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                repeat(ProfileRules.AvatarCount) { index ->
                    TvxAvatarTile(
                        index = index,
                        selected = form.avatarIndex == index,
                        onClick = { viewModel.setAvatar(index) },
                    )
                }
            }

            if (form.error != null) {
                Text(
                    text = form.error.orEmpty(),
                    style = Ds.type.meta,
                    color = Ds.colors.magenta,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(top = 4.dp),
            ) {
                TvxButton(
                    label = "Creează profilul",
                    onClick = viewModel::submit,
                )
                Text(
                    text = "Profilul rămâne doar pe acest televizor.",
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                )
            }
        }

        // The keyboard sits beside the form, not under it: the same screen on
        // the 960 x 540 dp television canvas has no room to stack a 356 dp
        // keypad under a full form, and a stacked one is what pushed the avatar
        // row off the first frame in the audit.
        Column(
            modifier = Modifier.width(420.dp).fillMaxHeight(),
            verticalArrangement = Arrangement.Center,
        ) {
            TvxOnScreenKeyboard(
                value = form.name,
                onValueChange = viewModel::setName,
                firstKeyRequester = firstKey,
            )
        }
    }
}

/** Picker for a TV that already has profiles but no open session. */
@Composable
fun TvxProfilePickerScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    BackHandler(enabled = adding) { adding = false }

    if (adding) {
        TvxCreateProfileScreen(viewModel)
        return
    }

    val firstStop = remember { FocusRequester() }
    val firstProfileId = session.profiles.firstOrNull()?.id
    TvxEntryFocus(firstStop)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ds.colors.background)
            .padding(horizontal = 96.dp, vertical = 36.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterVertically),
    ) {
        TvxKicker("PROFIL")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Cine se uită?",
                style = Ds.type.displayLg,
                color = Ds.colors.text,
                modifier = Modifier.weight(1f),
            )
            if (session.profiles.size < ProfileRules.MaxProfiles) {
                TvxButton(
                    label = "Profil nou",
                    onClick = { adding = true },
                    variant = TvxButtonVariant.Secondary,
                )
            }
        }
        Text(
            text = "Alege un profil pentru această sesiune.",
            style = Ds.type.bodyCopy,
            color = Ds.colors.muted,
        )
        // Three per row: the maximum of six profiles fits on the 960 dp canvas.
        session.profiles.chunked(3).forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { profile ->
                    TvxProfileTile(
                        profile = profile,
                        onClick = { viewModel.selectProfile(profile.id) },
                        modifier = Modifier
                            .weight(1f)
                            .height(140.dp)
                            .then(
                                if (profile.id == firstProfileId) {
                                    Modifier.focusRequester(firstStop)
                                } else {
                                    Modifier
                                },
                            ),
                    )
                }
                repeat(3 - row.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

/** Shown for the one frame before the stored profile id is read. */
@Composable
fun TvxProfileGateLoading() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ds.colors.background),
        contentAlignment = Alignment.Center,
    ) {
        TvxLoading("Se încarcă…")
    }
}

/**
 * The name as the remote sees it: a focusable value display, never a text
 * input.
 *
 * With a `BasicTextField` the platform IME owned the centre key and the D-pad,
 * so OK typed a character and Down never left the field. A focus stop cannot do
 * either: OK hands the ring to the on-screen keyboard, and Down reaches the
 * avatar row.
 */
@Composable
private fun TvxNameField(
    value: String,
    onOpenKeyboard: () -> Unit,
    focusRequester: FocusRequester,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "NUMELE TĂU",
                style = Ds.type.kicker,
                color = Ds.colors.muted,
            )
            Text(
                text = "Apasă OK ca să scrii cu telecomanda.",
                style = Ds.type.meta,
                color = Ds.colors.muted,
            )
        }
        TvxFocusCard(
            onClick = onOpenKeyboard,
            modifier = Modifier.fillMaxWidth().focusRequester(focusRequester),
            shape = RoundedCornerShape(12.dp),
            focusColor = Ds.colors.focus,
            focusedScale = 1.02f,
            baseColor = Ds.colors.backgroundAlt,
        ) { _ ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 18.dp),
            ) {
                Text(
                    text = value.ifEmpty { "Ex. Andrei" },
                    style = Ds.type.bodyCopy,
                    color = if (value.isEmpty()) Ds.colors.muted.copy(alpha = 0.7f) else Ds.colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun TvxAvatarTile(
    index: Int,
    selected: Boolean,
    onClick: () -> Unit,
) {
    TvxFocusCard(
        onClick = onClick,
        modifier = Modifier.size(80.dp),
        shape = CircleShape,
        focusColor = Ds.colors.focus,
        focusedScale = 1.06f,
        baseColor = if (selected) Ds.colors.glassStrong else Ds.colors.glass,
    ) { _ ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            ProfileAvatar(
                avatarIndex = index,
                size = 56.dp,
                contentDescription = "Avatar ${index + 1}",
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Ds.colors.accent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = AppIcons.Check,
                        contentDescription = null,
                        tint = Ds.colors.ink,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TvxProfileTile(
    profile: ViewerProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvxFocusCard(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        focusColor = Ds.colors.focus,
        focusedScale = 1.05f,
        baseColor = Ds.colors.glass,
    ) { _ ->
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            ProfileAvatar(avatarIndex = profile.avatarIndex, size = 52.dp)
            Text(
                text = profile.name,
                style = Ds.type.cardTitle,
                color = Ds.colors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
            if (profile.kids) {
                Text(
                    text = "COPII",
                    style = Ds.type.tag,
                    color = Ds.colors.cyan,
                )
            }
        }
    }
}
