package com.deseneplay.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.data.repository.CommunityRepository
import com.deseneplay.domain.models.Announcement
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.viewmodel.LobbyViewModel
import java.text.DateFormat
import java.util.Date

/**
 * Lobby — the community front door on the site's page rhythm: a head, the
 * presence figures as printed numbers, the real announcements and the note
 * that the full community lives on deseneplay.com.
 */
@Composable
fun LobbyScreen(
    viewModel: LobbyViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PhoneMetrics.Gutter)
            .padding(top = 14.dp, bottom = 30.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        PhonePageIntro(
            kicker = "Lobby",
            title = "Ai ajuns acasă",
            subtitle = "Un loc pentru imaginație, alături de ceilalți exploratori.",
        )

        when (val s = state) {
            is CommunityRepository.CommunityUiState.Loading ->
                PhoneKicker("Se aduce lobby-ul…", color = Ds.colors.gold)

            is CommunityRepository.CommunityUiState.Error ->
                Text(
                    text = "Nu am putut încărca lobby-ul: ${s.message}",
                    style = Ds.type.body,
                    color = Ds.colors.muted,
                )

            is CommunityRepository.CommunityUiState.Ready -> {
                val data = s.data

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PresenceFigure(
                        value = data.online.toString(),
                        label = "exploratori online",
                        modifier = Modifier.weight(1f),
                    )
                    PresenceFigure(
                        value = data.members.toString(),
                        label = "membri în comunitate",
                        modifier = Modifier.weight(1f),
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    PhoneKicker("DesenePlay World", color = Ds.colors.pink)
                    if (data.announcements.isEmpty()) {
                        Text(
                            text = "Nicio anunțare acum.",
                            style = Ds.type.body,
                            color = Ds.colors.muted,
                        )
                    }
                    data.announcements.forEach { announcement ->
                        AnnouncementCard(announcement)
                    }
                }

                if (s.isStale) {
                    PhoneKicker("Datele pot fi ușor vechi", color = Ds.colors.muted)
                }
            }
        }

        PhonePanel(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                PhoneKicker("Comunitatea completă e pe site")
                Text(
                    text = "Chat, Watch Party și recomandări le găsești pe " +
                        "deseneplay.com/lobby — aici îți arătăm anunțurile și " +
                        "prezența, cu link înapoi la sursă.",
                    style = Ds.type.bodySm,
                    color = Ds.colors.muted,
                )
            }
        }

        Spacer(Modifier.height(4.dp))
    }
}

/** One presence figure: the number in display type, its label in mono. */
@Composable
private fun PresenceFigure(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    PhonePanel(modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = value,
                style = Ds.type.displayMd,
                color = Ds.colors.accent,
            )
            Text(
                text = label,
                style = Ds.type.meta,
                color = Ds.colors.muted,
                maxLines = 2,
            )
        }
    }
}

@Composable
private fun AnnouncementCard(announcement: Announcement) {
    PhonePanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PhoneKicker(announcement.tag, color = Ds.colors.cyan)
                Spacer(Modifier.weight(1f))
                Text(
                    text = DateFormat.getDateInstance(DateFormat.MEDIUM)
                        .format(Date(announcement.createdAtEpochSec * 1000)),
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                )
            }
            Text(
                text = announcement.title,
                style = Ds.type.titleMd,
                color = Ds.colors.text,
            )
            Text(
                text = announcement.body,
                style = Ds.type.bodySm,
                color = Ds.colors.muted,
            )
        }
    }
}
