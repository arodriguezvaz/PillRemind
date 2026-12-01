package com.andres.pillremind.ui.screens.medication

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.ButtonVariant
import com.andres.pillremind.ui.theme.AppElevation
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Paso de progreso mientras se analizan las fotos y se consulta CIMA.
 */
@Composable
internal fun ScanAnalyzingContent(
    state: ScanUiState,
    onBackToPhotos: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(AppSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
    ) {
        Spacer(modifier = Modifier.height(AppSpacing.xl))

        CircularProgressIndicator(
            modifier = Modifier.size(48.dp),
            strokeWidth = 4.dp
        )
        Text(
            text = stringResource(R.string.scan_analyzing_text),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            elevation = CardDefaults.cardElevation(defaultElevation = AppElevation)
        ) {
            Column(
                modifier = Modifier.padding(AppSpacing.md),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
            ) {
                ScanProgressRow(
                    label = stringResource(R.string.scan_step_code),
                    step = state.codeStep,
                    detail = scanStepDetail(
                        step = state.codeStep,
                        runningRes = R.string.scan_step_reading_code,
                        doneRes = R.string.scan_step_done,
                        failedRes = R.string.scan_step_failed
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ScanProgressRow(
                    label = stringResource(R.string.scan_step_box),
                    step = state.boxStep,
                    detail = scanStepDetail(
                        step = state.boxStep,
                        runningRes = R.string.scan_step_reading_box,
                        doneRes = R.string.scan_step_done,
                        failedRes = R.string.scan_step_failed
                    )
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ScanProgressRow(
                    label = stringResource(R.string.scan_step_cima),
                    step = state.cimaStep,
                    detail = scanStepDetail(
                        step = state.cimaStep,
                        runningRes = R.string.scan_step_consulting_cima,
                        doneRes = R.string.scan_step_found,
                        failedRes = R.string.scan_step_not_available
                    )
                )
            }
        }

        AppButton(
            text = stringResource(R.string.scan_back_to_photos),
            onClick = onBackToPhotos,
            size = ButtonSize.Large,
            variant = ButtonVariant.Tonal
        )
    }
}

@Composable
private fun ScanProgressRow(
    label: String,
    step: StepState,
    detail: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
    ) {
        Box(
            modifier = Modifier.size(24.dp),
            contentAlignment = Alignment.Center
        ) {
            when (step) {
                StepState.PENDING -> Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_schedule),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )

                StepState.RUNNING -> CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp
                )

                StepState.DONE -> Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_check_circle),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onTertiaryContainer
                )

                StepState.FAILED -> Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_error),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )

                StepState.SKIPPED -> Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_remove_circle),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun scanStepDetail(
    step: StepState,
    @StringRes runningRes: Int,
    @StringRes doneRes: Int,
    @StringRes failedRes: Int
): String = when (step) {
    StepState.PENDING -> stringResource(R.string.scan_step_pending)
    StepState.RUNNING -> stringResource(runningRes)
    StepState.DONE -> stringResource(doneRes)
    StepState.FAILED -> stringResource(failedRes)
    StepState.SKIPPED -> stringResource(R.string.scan_step_skipped)
}
