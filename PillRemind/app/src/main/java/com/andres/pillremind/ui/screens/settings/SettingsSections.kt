package com.andres.pillremind.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.AppLanguage
import com.andres.pillremind.domain.model.ThemeMode
import com.andres.pillremind.notifications.ExactAlarmStatus
import com.andres.pillremind.notifications.NotificationAction
import com.andres.pillremind.notifications.NotificationStatus
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.settings.SettingsCard
import com.andres.pillremind.ui.components.settings.SettingsLinkItem
import com.andres.pillremind.ui.components.settings.SettingsRadioItem
import com.andres.pillremind.ui.components.settings.SettingsToggleItem
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Tarjeta de selección del modo de apariencia (sistema, claro u oscuro).
 */
@Composable
internal fun AppearanceSettingsCard(
    themeMode: ThemeMode,
    onThemeModeSelected: (ThemeMode) -> Unit,
) {
    SettingsCard(title = stringResource(R.string.settings_theme_title)) {
        Column(modifier = Modifier.selectableGroup()) {
            ThemeMode.entries.forEach { mode ->
                SettingsRadioItem(
                    label = stringResource(mode.labelRes()),
                    description = mode.descriptionRes()?.let { stringResource(it) },
                    selected = themeMode == mode,
                    onClick = { onThemeModeSelected(mode) },
                )
            }
        }
    }
}

/**
 * Tarjeta de selección del idioma de la aplicación (sistema, español o inglés).
 */
@Composable
internal fun LanguageSettingsCard(
    language: AppLanguage,
    onLanguageSelected: (AppLanguage) -> Unit,
) {
    SettingsCard(title = stringResource(R.string.settings_language_title)) {
        Column(modifier = Modifier.selectableGroup()) {
            AppLanguage.entries.forEach { option ->
                SettingsRadioItem(
                    label = stringResource(option.labelRes()),
                    description = option.descriptionRes()?.let { stringResource(it) },
                    selected = language == option,
                    onClick = { onLanguageSelected(option) },
                )
            }
        }
    }
}

/**
 * Tarjeta con el estado y acciones de los permisos de recordatorios.
 */
@Composable
internal fun RemindersSettingsCard(
    notificationStatus: NotificationStatus,
    notificationAction: NotificationAction,
    exactAlarmStatus: ExactAlarmStatus,
    onNotificationAction: () -> Unit,
    onExactAlarmAction: () -> Unit,
) {
    val notificationStatusRes = when (notificationStatus) {
        NotificationStatus.GRANTED -> R.string.settings_notifications_granted
        NotificationStatus.REQUESTABLE -> R.string.settings_notifications_pending
        NotificationStatus.BLOCKED -> R.string.settings_notifications_blocked
    }
    val notificationActionLabelRes: Int? = when (notificationAction) {
        NotificationAction.REQUEST -> R.string.settings_notifications_allow
        NotificationAction.OPEN_SETTINGS -> R.string.settings_notifications_open_settings
        NotificationAction.NONE -> null
    }
    val exactAlarmStatusRes = when (exactAlarmStatus) {
        ExactAlarmStatus.GRANTED -> R.string.settings_exact_alarms_granted
        ExactAlarmStatus.PENDING -> R.string.settings_exact_alarms_disabled
        ExactAlarmStatus.UNAVAILABLE -> R.string.onboarding_status_unavailable
        ExactAlarmStatus.NOT_REQUIRED -> R.string.onboarding_status_not_required
    }
    val exactAlarmActionLabelRes: Int? = when (exactAlarmStatus) {
        ExactAlarmStatus.PENDING -> R.string.settings_allow_exact_alarms
        ExactAlarmStatus.UNAVAILABLE -> R.string.settings_open_app_settings
        else -> null
    }

    SettingsCard(title = stringResource(R.string.settings_reminders_title)) {
        ReminderPermissionRow(
            title = stringResource(R.string.settings_notifications_title),
            description = stringResource(R.string.settings_notifications_description),
            statusText = stringResource(notificationStatusRes),
            actionLabel = notificationActionLabelRes?.let { stringResource(it) },
            onAction = onNotificationAction,
        )

        if (exactAlarmStatus != ExactAlarmStatus.NOT_REQUIRED) {
            Spacer(Modifier.height(AppSpacing.md))
            ReminderPermissionRow(
                title = stringResource(R.string.settings_exact_alarms_title),
                description = stringResource(R.string.settings_exact_alarms_description),
                statusText = stringResource(exactAlarmStatusRes),
                actionLabel = exactAlarmActionLabelRes?.let { stringResource(it) },
                onAction = onExactAlarmAction,
            )
        }
    }
}

/**
 * Tarjeta de exportación e importación de copias de seguridad locales.
 */
@Composable
internal fun BackupSettingsCard(
    busy: Boolean,
    onExportClick: () -> Unit,
    onImportClick: () -> Unit,
) {
    SettingsCard(title = stringResource(R.string.settings_data_title)) {
        Text(
            text = stringResource(R.string.settings_data_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        SettingsLinkItem(
            label = stringResource(R.string.settings_export_data),
            onClick = { if (!busy) onExportClick() },
            enabled = !busy,
        )
        SettingsLinkItem(
            label = stringResource(R.string.settings_import_data),
            onClick = { if (!busy) onImportClick() },
            enabled = !busy,
        )
        if (busy) {
            Spacer(Modifier.height(AppSpacing.xs))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.settings_backup_in_progress),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = stringResource(R.string.settings_backup_privacy_warning),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Tarjeta con la versión de la aplicación y la comprobación de actualizaciones.
 */
@Composable
internal fun AboutSettingsCard(
    versionName: String,
    checkingUpdates: Boolean,
    onCheckUpdatesClick: () -> Unit,
) {
    SettingsCard(title = stringResource(R.string.settings_about_title)) {
        Text(
            text = stringResource(R.string.settings_version, versionName),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(AppSpacing.xs))
        SettingsLinkItem(
            label = stringResource(R.string.settings_check_updates),
            onClick = onCheckUpdatesClick,
            enabled = !checkingUpdates,
        )
        if (checkingUpdates) {
            Spacer(Modifier.height(AppSpacing.xs))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs),
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                )
                Text(
                    text = stringResource(R.string.settings_checking_updates),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Tarjeta con el consentimiento de CIMA y los enlaces legales.
 */
@Composable
internal fun LegalSettingsCard(
    cimaConsent: Boolean,
    onCimaConsentChange: (Boolean) -> Unit,
    onOpenLegalUrl: (String) -> Unit,
) {
    SettingsCard(title = stringResource(R.string.settings_legal_title)) {
        SettingsToggleItem(
            label = stringResource(R.string.settings_cima_title),
            checked = cimaConsent,
            onCheckedChange = onCimaConsentChange,
        )
        Text(
            text = stringResource(R.string.settings_cima_description),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = AppSpacing.xs),
        )
        Spacer(Modifier.height(AppSpacing.sm))
        SettingsLinkItem(
            label = stringResource(R.string.settings_privacy_policy),
            onClick = { onOpenLegalUrl(PRIVACY_POLICY_URL) },
        )
        SettingsLinkItem(
            label = stringResource(R.string.settings_terms_of_use),
            onClick = { onOpenLegalUrl(TERMS_OF_USE_URL) },
        )
    }
}

/**
 * Fila con el estado y la acción de un permiso de recordatorios.
 *
 * @param title Nombre del permiso.
 * @param description Explicación breve de para qué se usa.
 * @param statusText Estado actual ya traducido.
 * @param actionLabel Texto del botón, o `null` si no hace falta acción.
 * @param onAction Acción para solicitar el permiso o abrir los ajustes.
 */
@Composable
internal fun ReminderPermissionRow(
    title: String,
    description: String,
    statusText: String,
    actionLabel: String?,
    onAction: () -> Unit,
) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(AppSpacing.xxs))
    Text(
        text = statusText,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(Modifier.height(AppSpacing.xxs))
    Text(
        text = description,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    actionLabel?.let { label ->
        Spacer(Modifier.height(AppSpacing.sm))
        AppButton(
            text = label,
            onClick = onAction,
            size = ButtonSize.Large,
        )
    }
}

/**
 * Etiqueta del selector de tema para cada modo.
 */
@StringRes
internal fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system
    ThemeMode.LIGHT -> R.string.settings_theme_light
    ThemeMode.DARK -> R.string.settings_theme_dark
}

/**
 * Descripción opcional del selector de tema.
 */
@StringRes
internal fun ThemeMode.descriptionRes(): Int? = when (this) {
    ThemeMode.SYSTEM -> R.string.settings_theme_system_description
    ThemeMode.LIGHT -> null
    ThemeMode.DARK -> null
}

/**
 * Etiqueta del selector de idioma para cada opción.
 */
@StringRes
internal fun AppLanguage.labelRes(): Int = when (this) {
    AppLanguage.SYSTEM -> R.string.settings_language_system
    AppLanguage.SPANISH -> R.string.settings_language_es
    AppLanguage.ENGLISH -> R.string.settings_language_en
}

/**
 * Descripción opcional del selector de idioma.
 */
@StringRes
internal fun AppLanguage.descriptionRes(): Int? = when (this) {
    AppLanguage.SYSTEM -> R.string.settings_language_system_description
    AppLanguage.SPANISH -> null
    AppLanguage.ENGLISH -> null
}

/**
 * Dirección pública de la política de privacidad.
 */
private const val PRIVACY_POLICY_URL =
    "https://pillremind.arodriguezvaz.duckdns.org/privacidad.html"

/**
 * Dirección pública de los términos de uso.
 */
private const val TERMS_OF_USE_URL =
    "https://pillremind.arodriguezvaz.duckdns.org/terminos.html"
