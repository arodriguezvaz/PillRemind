package com.andres.pillremind.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.notifications.ExactAlarmStatus
import com.andres.pillremind.notifications.NotificationAction
import com.andres.pillremind.notifications.NotificationStatus
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Pantalla de bienvenida del primer arranque.
 *
 * Presenta la marca, solicita los permisos de notificaciones y alarmas
 * exactas y ofrece el consentimiento opcional para consultar CIMA. Es una
 * pantalla stateless: todo su estado llega desde [OnboardingUiState].
 */
@Composable
fun OnboardingScreen(
    uiState: OnboardingUiState,
    onNotificationClick: () -> Unit,
    onExactAlarmClick: () -> Unit,
    onCimaClick: () -> Unit,
    onComplete: () -> Unit,
    onCompleteWithoutExactAlarms: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val notificationActionLabel = when (uiState.notificationAction) {
        NotificationAction.REQUEST -> stringResource(R.string.onboarding_notifications_allow)
        NotificationAction.OPEN_SETTINGS -> stringResource(R.string.onboarding_open_settings)
        NotificationAction.NONE -> null
    }
    val exactAlarmActionLabel = if (uiState.exactAlarmStatus == ExactAlarmStatus.PENDING) {
        stringResource(R.string.onboarding_exact_alarms_allow)
    } else {
        null
    }

    Scaffold(modifier = modifier.fillMaxSize()) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = AppSpacing.md, vertical = AppSpacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(AppSpacing.lg),
                ) {
                    BrandHeader()

                    Text(
                        text = stringResource(R.string.onboarding_permissions_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .semantics { heading() },
                    )
                    Text(
                        text = stringResource(R.string.onboarding_permissions_description),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    PermissionCard(
                        icon = ImageVector.vectorResource(R.drawable.ic_medication),
                        title = stringResource(R.string.onboarding_cima_title),
                        description = stringResource(R.string.onboarding_cima_description),
                        status = if (uiState.cimaConsent) {
                            PermissionStatusUi.GRANTED
                        } else {
                            PermissionStatusUi.OPTIONAL
                        },
                        actionLabel = if (uiState.cimaConsent) {
                            null
                        } else {
                            stringResource(R.string.onboarding_cima_allow)
                        },
                        onAction = onCimaClick,
                        enabled = !uiState.isCimaSaving,
                    )

                    PermissionCard(
                        icon = ImageVector.vectorResource(R.drawable.ic_notifications),
                        title = stringResource(R.string.onboarding_notifications_title),
                        description = stringResource(R.string.onboarding_notifications_description),
                        status = uiState.notificationStatus.toUiStatus(),
                        actionLabel = notificationActionLabel,
                        onAction = onNotificationClick,
                    )

                    if (uiState.exactAlarmStatus != ExactAlarmStatus.NOT_REQUIRED) {
                        PermissionCard(
                            icon = ImageVector.vectorResource(R.drawable.ic_alarm),
                            title = stringResource(R.string.onboarding_exact_alarms_title),
                            description = stringResource(R.string.onboarding_exact_alarms_description),
                            status = uiState.exactAlarmStatus.toUiStatus(),
                            actionLabel = exactAlarmActionLabel,
                            onAction = onExactAlarmClick,
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppSpacing.md, vertical = AppSpacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                if (uiState.showExactAlarmFallback) {
                    Text(
                        text = stringResource(R.string.onboarding_exact_alarms_fallback_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    TextButton(
                        onClick = onCompleteWithoutExactAlarms,
                        enabled = !uiState.isCimaSaving,
                    ) {
                        Text(stringResource(R.string.onboarding_exact_alarms_continue))
                    }
                }

                AppButton(
                    text = stringResource(R.string.onboarding_start),
                    onClick = onComplete,
                    enabled = uiState.canContinue && !uiState.isCimaSaving,
                    isLoading = uiState.isSaving,
                    size = ButtonSize.Large,
                )

                Text(
                    text = stringResource(R.string.onboarding_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

@Composable
private fun BrandHeader() {
    val brandPill = stringResource(R.string.brand_pill)
    val brandRemind = stringResource(R.string.brand_remind)

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(AppSpacing.sm),
    ) {
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(brandPill)
                }
                withStyle(SpanStyle(fontWeight = FontWeight.Normal)) {
                    append(brandRemind)
                }
            },
            style = MaterialTheme.typography.headlineMedium,
            textAlign = TextAlign.Center,
        )
        Text(
            text = stringResource(R.string.onboarding_tagline),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, name = "Bienvenida pendiente")
@Composable
private fun OnboardingScreenPendingPreview() {
    PillRemindTheme {
        OnboardingScreen(
            uiState = OnboardingUiState(
                notificationStatus = NotificationStatus.REQUESTABLE,
                notificationAction = NotificationAction.REQUEST,
                exactAlarmStatus = ExactAlarmStatus.PENDING,
                canContinue = false,
            ),
            onNotificationClick = {},
            onExactAlarmClick = {},
            onCimaClick = {},
            onComplete = {},
            onCompleteWithoutExactAlarms = {},
        )
    }
}

@Preview(
    showBackground = true,
    fontScale = 1.5f,
    name = "Bienvenida concedida",
)
@Composable
private fun OnboardingScreenGrantedPreview() {
    PillRemindTheme {
        OnboardingScreen(
            uiState = OnboardingUiState(
                notificationStatus = NotificationStatus.GRANTED,
                notificationAction = NotificationAction.NONE,
                exactAlarmStatus = ExactAlarmStatus.GRANTED,
                cimaConsent = true,
                canContinue = true,
            ),
            onNotificationClick = {},
            onExactAlarmClick = {},
            onCimaClick = {},
            onComplete = {},
            onCompleteWithoutExactAlarms = {},
        )
    }
}
