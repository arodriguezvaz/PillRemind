package com.andres.pillremind.ui.screens.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.visualState
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.AppEmptyState
import com.andres.pillremind.ui.components.BlankCard
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.IntakeCard
import com.andres.pillremind.ui.components.history.HistoryDayHeader
import com.andres.pillremind.ui.components.statistics.StatisticsBanner
import com.andres.pillremind.ui.theme.AppSpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private const val CLOCK_TICK_MILLIS = 60_000L

/**
 * Título de la top bar de la pantalla de inicio, con la fecha del día.
 *
 * Lo comparten [HomeScreen] y `MainScreen` para que el título se derive de la
 * ruta actual y no dependa de que la pantalla vuelva a componerse.
 */
@Composable
fun homeTopBarTitle(): String {
    var today by remember { mutableStateOf(LocalDate.now()) }

    LaunchedEffect(Unit) {
        while (isActive) {
            delay(CLOCK_TICK_MILLIS)
            today = LocalDate.now()
        }
    }

    val datePattern = stringResource(R.string.home_date_pattern)
    val locale = Locale.getDefault()
    val formattedDate = remember(today, datePattern, locale) {
        today.format(DateTimeFormatter.ofPattern(datePattern, locale))
    }
    return stringResource(R.string.home_title_today, formattedDate)
}

/**
 * Pantalla principal que muestra las tomas del día.
 *
 * Obtiene el [HomeViewModel] vía Hilt y observa la lista de tomas.
 *
 * @param modifier Modificador opcional para la pantalla.
 * @param onStatisticsClick Acción ejecutada al pulsar el banner de resumen.
 * @param onImportMedicationsClick Acción ejecutada al abrir la importación de
 *   medicamentos desde PDF en el estado vacío.
 * @param onMedicationClick Acción ejecutada al pulsar una toma para abrir la
 *   información de su medicamento.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onStatisticsClick: () -> Unit = {},
    onImportMedicationsClick: () -> Unit = {},
    onMedicationClick: (medicationId: Int) -> Unit = {},
    homeViewModel: HomeViewModel = hiltViewModel()
) {

    val now by homeViewModel.now.collectAsStateWithLifecycle()
    val intakes by homeViewModel.intakes.collectAsStateWithLifecycle()
    val weeklySummary by homeViewModel.weeklySummary.collectAsStateWithLifecycle()
    val hasActiveMedications by homeViewModel.hasActiveMedications.collectAsStateWithLifecycle()
    val todayIntakes = intakes.today
    val yesterdayIntakes = intakes.yesterday
    val pendingYesterdayCount = yesterdayIntakes.count { it.takenAt == null }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        homeViewModel.refreshNow()
    }

    LaunchedEffect(homeViewModel) {
        homeViewModel.refreshNow()
        while (isActive) {
            delay(CLOCK_TICK_MILLIS)
            homeViewModel.refreshNow()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {

        weeklySummary
            ?.takeIf { it.evaluated > 0 }
            ?.let { summary ->
                StatisticsBanner(
                    summary = summary,
                    onClick = onStatisticsClick
                )
            }

        if (pendingYesterdayCount > 0) {
            Text(
                text = pluralStringResource(
                    R.plurals.home_pending_yesterday_notice,
                    pendingYesterdayCount,
                    pendingYesterdayCount
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (todayIntakes.isEmpty() && yesterdayIntakes.isEmpty()) {
            when (hasActiveMedications) {
                false -> {
                    AppEmptyState(
                        icon = ImageVector.vectorResource(R.drawable.ic_medication),
                        title = stringResource(R.string.medication_empty_title),
                        description = stringResource(R.string.medication_empty_body),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        action = {
                            AppButton(
                                text = stringResource(R.string.medication_import_action),
                                onClick = onImportMedicationsClick,
                                size = ButtonSize.Large,
                                leadingIcon = ImageVector.vectorResource(
                                    R.drawable.ic_upload
                                ),
                            )
                        },
                    )
                }

                true -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        BlankCard(stringResource(R.string.home_empty_today))
                    }
                }

                null -> {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(vertical = AppSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                items(
                    items = todayIntakes,
                    key = { it.intakeId }
                ) { intake ->
                    IntakeCard(
                        intake = intake,
                        visualState = intake.visualState(now),
                        onTake = {
                            homeViewModel.tomarIntake(intake)
                        },
                        onCardClick = {
                            onMedicationClick(intake.medicationId)
                        }
                    )
                }

                if (yesterdayIntakes.isNotEmpty()) {
                    item(key = "yesterday-header") {
                        HistoryDayHeader(
                            date = now.toLocalDate().minusDays(1),
                            today = now.toLocalDate()
                        )
                    }

                    items(
                        items = yesterdayIntakes,
                        key = { it.intakeId }
                    ) { intake ->
                        IntakeCard(
                            intake = intake,
                            visualState = intake.visualState(now),
                            onTake = {
                                homeViewModel.tomarIntake(intake)
                            },
                            onCardClick = {
                                onMedicationClick(intake.medicationId)
                            }
                        )
                    }
                }
            }
        }
    }
}