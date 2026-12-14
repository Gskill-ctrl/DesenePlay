package com.deseneplay.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.deseneplay.data.repository.CommunityRepository
import com.deseneplay.domain.models.Screening
import com.deseneplay.ui.components.PhoneKicker
import com.deseneplay.ui.components.PhoneMetrics
import com.deseneplay.ui.components.PhonePageIntro
import com.deseneplay.ui.components.PhonePanel
import com.deseneplay.ui.design.Ds
import com.deseneplay.ui.viewmodel.CinemaViewModel
import java.text.DateFormat
import java.util.Date

/**
 * Cinema — the watch-party hub: two numbered halls and the upcoming
 * screenings, on the same panel language as the rest of the phone.
 */
@Composable
fun CinemaScreen(
    viewModel: CinemaViewModel = hiltViewModel(),
    modifier: Modifier = Modifier,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = PhoneMetrics.Gutter,
            end = PhoneMetrics.Gutter,
            top = 14.dp,
            bottom = 30.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            PhonePageIntro(
                kicker = "Cinema",
                title = "O seară la DesenePlay",
                subtitle = "Două săli. Aceeași bucurie de a vedea un film împreună.",
            )
        }

        item { HallRow(index = "01", label = "Sala principală") }
        item { HallRow(index = "02", label = "Sala cu povești") }

        when (val s = state) {
            is CommunityRepository.CommunityUiState.Loading -> {
                item { PhoneKicker("Se aduc proiecțiile…", color = Ds.colors.gold) }
            }

            is CommunityRepository.CommunityUiState.Error -> {
                item {
                    Text(
                        text = "Nu am putut încărca cinema-ul: ${s.message}",
                        style = Ds.type.body,
                        color = Ds.colors.muted,
                    )
                }
            }

            is CommunityRepository.CommunityUiState.Ready -> {
                val screenings = s.data.screenings
                item {
                    PhoneKicker(
                        if (screenings.isEmpty()) "Nicio proiecție programată" else "Proiecții viitoare",
                        color = Ds.colors.pink,
                    )
                }
                items(screenings, key = { it.title }) { screening ->
                    ScreeningRow(screening)
                }
                if (s.isStale) {
                    item { PhoneKicker("Datele pot fi ușor vechi", color = Ds.colors.muted) }
                }
            }
        }

        item {
            PhonePanel(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    PhoneKicker("Watch Party pe site")
                    Text(
                        text = "Watch Party, chat live și recomandări colective se fac pe " +
                            "deseneplay.com/cinema — aici afișăm viitoarele proiecții și " +
                            "îți arătăm starea sălilor.",
                        style = Ds.type.bodySm,
                        color = Ds.colors.muted,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(4.dp)) }
    }
}

@Composable
private fun HallRow(index: String, label: String) {
    PhonePanel(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = index, style = Ds.type.displayMd, color = Ds.colors.accent)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = Ds.type.titleMd,
                    color = Ds.colors.text,
                )
                Text(
                    text = "Încă nu avem o proiecție programată pentru această sală.",
                    style = Ds.type.meta,
                    color = Ds.colors.muted,
                )
            }
        }
    }
}

@Composable
private fun ScreeningRow(screening: Screening) {
    PhonePanel(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = screening.title,
                style = Ds.type.titleMd,
                color = Ds.colors.text,
            )
            Text(
                text = DateFormat.getDateInstance(DateFormat.MEDIUM)
                    .format(Date(screening.startsAtEpochSec * 1000)),
                style = Ds.type.eyebrow.copy(letterSpacing = 0.6.sp),
                color = Ds.colors.cyan,
            )
            Text(
                text = screening.hall,
                style = Ds.type.meta,
                color = Ds.colors.muted,
            )
        }
    }
}
