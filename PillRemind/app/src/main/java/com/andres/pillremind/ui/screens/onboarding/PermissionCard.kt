package com.andres.pillremind.ui.screens.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.notifications.ExactAlarmStatus
import com.andres.pillremind.notifications.NotificationStatus
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.theme.AppElevation
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Tarjeta con el estado de un permiso y, si procede, la acción para resolverlo.
 */
@Composable
internal fun PermissionCard(
    icon: ImageVector,
    title: String,
    description: String,
    status: PermissionStatusUi,
    actionLabel: String?,
    onAction: () -> Unit,
    enabled: Boolean = true,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface,
        ),
        elevation = CardDefaults.cardElevation(AppElevation),
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() },
                )
            }
            PermissionStatusChip(status)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            actionLabel?.let { label ->
                Spacer(Modifier.height(AppSpacing.xs))
                AppButton(
                    text = label,
                    onClick = onAction,
                    size = ButtonSize.Large,
                    enabled = enabled,
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusChip(status: PermissionStatusUi) {
    val (containerColor, contentColor) = when (status) {
        PermissionStatusUi.GRANTED ->
            MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer

        PermissionStatusUi.PENDING ->
            MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer

        PermissionStatusUi.BLOCKED,
        PermissionStatusUi.UNAVAILABLE ->
            MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer

        PermissionStatusUi.NOT_REQUIRED,
        PermissionStatusUi.OPTIONAL ->
            MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.small,
    ) {
        Text(
            text = stringResource(status.labelRes()),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(
                horizontal = AppSpacing.sm,
                vertical = AppSpacing.xxs,
            ),
        )
    }
}

/**
 * Estado visual común de los permisos.
 */
internal enum class PermissionStatusUi {
    GRANTED,
    PENDING,
    BLOCKED,
    UNAVAILABLE,
    NOT_REQUIRED,
    OPTIONAL,
}

private fun PermissionStatusUi.labelRes(): Int = when (this) {
    PermissionStatusUi.GRANTED -> R.string.onboarding_status_granted
    PermissionStatusUi.PENDING -> R.string.onboarding_status_pending
    PermissionStatusUi.BLOCKED -> R.string.onboarding_status_blocked
    PermissionStatusUi.UNAVAILABLE -> R.string.onboarding_status_unavailable
    PermissionStatusUi.NOT_REQUIRED -> R.string.onboarding_status_not_required
    PermissionStatusUi.OPTIONAL -> R.string.onboarding_status_optional
}

internal fun NotificationStatus.toUiStatus(): PermissionStatusUi = when (this) {
    NotificationStatus.GRANTED -> PermissionStatusUi.GRANTED
    NotificationStatus.REQUESTABLE -> PermissionStatusUi.PENDING
    NotificationStatus.BLOCKED -> PermissionStatusUi.BLOCKED
}

internal fun ExactAlarmStatus.toUiStatus(): PermissionStatusUi = when (this) {
    ExactAlarmStatus.GRANTED -> PermissionStatusUi.GRANTED
    ExactAlarmStatus.PENDING -> PermissionStatusUi.PENDING
    ExactAlarmStatus.NOT_REQUIRED -> PermissionStatusUi.NOT_REQUIRED
    ExactAlarmStatus.UNAVAILABLE -> PermissionStatusUi.UNAVAILABLE
}

@Preview(showBackground = true, name = "Tarjeta de permiso")
@Composable
private fun PermissionCardPreview() {
    PillRemindTheme {
        PermissionCard(
            icon = ImageVector.vectorResource(R.drawable.ic_notifications),
            title = stringResource(R.string.onboarding_notifications_title),
            description = stringResource(R.string.onboarding_notifications_description),
            status = PermissionStatusUi.PENDING,
            actionLabel = stringResource(R.string.onboarding_notifications_allow),
            onAction = {},
        )
    }
}
