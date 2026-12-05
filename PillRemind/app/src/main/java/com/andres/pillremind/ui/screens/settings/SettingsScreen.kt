package com.andres.pillremind.ui.screens.settings

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.AppLanguage
import com.andres.pillremind.notifications.NotificationAction
import com.andres.pillremind.notifications.POST_NOTIFICATIONS_PERMISSION
import com.andres.pillremind.notifications.ReminderPermissions
import com.andres.pillremind.notifications.appDetailsIntent
import com.andres.pillremind.notifications.exactAlarmSettingsIntent
import com.andres.pillremind.notifications.notificationSettingsIntent
import com.andres.pillremind.notifications.resolveNotificationAction
import com.andres.pillremind.notifications.shouldShowNotificationRationale
import com.andres.pillremind.ui.screens.main.MainTopBar
import com.andres.pillremind.ui.screens.main.TopBarState
import com.andres.pillremind.ui.theme.AppSpacing
import kotlinx.coroutines.launch

/**
 * Pantalla de ajustes de la aplicación.
 *
 * Permite elegir el tema, consultar el estado de los permisos de notificaciones
 * y alarmas exactas, y exportar o importar una copia de seguridad local. Los
 * datos de la aplicación son siempre locales.
 *
 * @param navController Controlador de navegación para volver a la pantalla anterior.
 * @param topLevelRoutes Rutas principales que no muestran flecha de retroceso.
 * @param settingsViewModel ViewModel encargado de la lógica de ajustes.
 */
@Composable
fun SettingsScreen(
    navController: NavHostController,
    topLevelRoutes: Set<String>,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val themeMode by settingsViewModel.themeMode.collectAsStateWithLifecycle()
    val cimaConsent by settingsViewModel.cimaConsent.collectAsStateWithLifecycle()
    val backupState by settingsViewModel.backupState.collectAsStateWithLifecycle()
    val updateCheckState by settingsViewModel.updateCheckState.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val activity = LocalActivity.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uriHandler = LocalUriHandler.current
    val coroutineScope = rememberCoroutineScope()
    val legalOpenErrorMessage = stringResource(R.string.settings_legal_open_error)
    val openLegalUrl: (String) -> Unit = { url ->
        if (runCatching { uriHandler.openUri(url) }.isFailure) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(legalOpenErrorMessage)
            }
        }
    }

    val reminderPermissions = remember(context) { ReminderPermissions(context) }
    var notificationStatus by remember {
        mutableStateOf(reminderPermissions.notificationStatus())
    }
    var exactAlarmStatus by remember {
        mutableStateOf(reminderPermissions.exactAlarmStatus())
    }
    var notificationRationale by remember {
        mutableStateOf(shouldShowNotificationRationale(activity))
    }
    var notificationRequested by rememberSaveable { mutableStateOf(false) }
    val notificationAction = resolveNotificationAction(
        status = notificationStatus,
        requested = notificationRequested,
        showRationale = notificationRationale,
    )

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        notificationRequested = true
        notificationStatus = reminderPermissions.notificationStatus()
        notificationRationale = shouldShowNotificationRationale(activity)
    }

    var showExportDialog by rememberSaveable { mutableStateOf(false) }
    var showImportConfirmation by rememberSaveable { mutableStateOf(false) }
    var showImportPasswordDialog by rememberSaveable { mutableStateOf(false) }
    var showImportSuccessDialog by rememberSaveable { mutableStateOf(false) }
    var importIsEncrypted by rememberSaveable { mutableStateOf(false) }
    var pendingImportUri by rememberSaveable { mutableStateOf<String?>(null) }

    val busy = backupState is BackupUiState.Working ||
        backupState is BackupUiState.Inspecting

    val exportedMessage = stringResource(R.string.backup_export_success)
    val genericErrorMessage = stringResource(R.string.backup_error_generic)
    val updateUpToDateMessage = stringResource(R.string.settings_update_up_to_date)
    val updateAvailableMessage = stringResource(R.string.settings_update_available)
    val updateErrorMessage = stringResource(R.string.settings_update_check_error)
    val errorMessage = when (val state = backupState) {
        is BackupUiState.Error -> stringResource(state.messageRes)
        else -> null
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri ->
        if (uri != null) {
            settingsViewModel.exportBackup(uri)
        } else {
            settingsViewModel.cancelPendingExport()
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingImportUri = uri.toString()
            settingsViewModel.inspectBackup(uri)
        }
    }

    LaunchedEffect(backupState) {
        when (val state = backupState) {
            is BackupUiState.AwaitingConfirmation -> {
                importIsEncrypted = state.encrypted
                showImportConfirmation = true
                settingsViewModel.consumeBackupState()
            }

            is BackupUiState.Exported -> {
                snackbarHostState.showSnackbar(exportedMessage)
                settingsViewModel.consumeBackupState()
            }

            is BackupUiState.Imported -> {
                showImportSuccessDialog = true
            }

            is BackupUiState.Error -> {
                snackbarHostState.showSnackbar(errorMessage ?: genericErrorMessage)
                settingsViewModel.consumeBackupState()
            }

            else -> Unit
        }
    }

    // Al volver de los ajustes del sistema se refrescan ambos permisos.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationStatus = reminderPermissions.notificationStatus()
        exactAlarmStatus = reminderPermissions.exactAlarmStatus()
        notificationRationale = shouldShowNotificationRationale(activity)
    }

    LaunchedEffect(updateCheckState) {
        when (updateCheckState) {
            UpdateCheckUiState.UpToDate -> {
                snackbarHostState.showSnackbar(updateUpToDateMessage)
                settingsViewModel.consumeUpdateCheckState()
            }

            UpdateCheckUiState.Available -> {
                snackbarHostState.showSnackbar(updateAvailableMessage)
                settingsViewModel.consumeUpdateCheckState()
            }

            UpdateCheckUiState.Error -> {
                snackbarHostState.showSnackbar(updateErrorMessage)
                settingsViewModel.consumeUpdateCheckState()
            }

            else -> Unit
        }
    }

    Scaffold(
        topBar = {
            MainTopBar(
                state = TopBarState(title = stringResource(R.string.settings_title)),
                navController = navController,
                topLevelRoutes = topLevelRoutes
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = AppSpacing.md, vertical = AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            AppearanceSettingsCard(
                themeMode = themeMode,
                onThemeModeSelected = { settingsViewModel.setThemeMode(it) },
            )

            val currentLanguage = AppCompatDelegate.getApplicationLocales().let { locales ->
                if (locales.isEmpty) AppLanguage.SYSTEM
                else AppLanguage.fromLanguageTag(locales[0]?.toLanguageTag())
            }
            LanguageSettingsCard(
                language = currentLanguage,
                onLanguageSelected = { selected ->
                    val localeList = selected.languageTag
                        ?.let { LocaleListCompat.forLanguageTags(it) }
                        ?: LocaleListCompat.getEmptyLocaleList()
                    AppCompatDelegate.setApplicationLocales(localeList)
                },
            )

            RemindersSettingsCard(
                notificationStatus = notificationStatus,
                notificationAction = notificationAction,
                exactAlarmStatus = exactAlarmStatus,
                onNotificationAction = {
                    when (notificationAction) {
                        NotificationAction.REQUEST ->
                            notificationLauncher.launch(POST_NOTIFICATIONS_PERMISSION)

                        NotificationAction.OPEN_SETTINGS ->
                            runCatching {
                                context.startActivity(notificationSettingsIntent(context))
                            }

                        NotificationAction.NONE -> Unit
                    }
                },
                onExactAlarmAction = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        val intent = exactAlarmSettingsIntent(context)
                        val opened = intent != null &&
                            runCatching { context.startActivity(intent) }.isSuccess
                        if (!opened) {
                            runCatching {
                                context.startActivity(appDetailsIntent(context))
                            }
                        }
                    }
                },
            )

            BackupSettingsCard(
                busy = busy,
                onExportClick = { showExportDialog = true },
                onImportClick = { importLauncher.launch(arrayOf("*/*")) },
            )

            AboutSettingsCard(
                versionName = settingsViewModel.currentVersionName,
                checkingUpdates = updateCheckState == UpdateCheckUiState.Checking,
                onCheckUpdatesClick = { settingsViewModel.checkForUpdates() },
            )

            LegalSettingsCard(
                cimaConsent = cimaConsent,
                onCimaConsentChange = { settingsViewModel.setCimaConsent(it) },
                onOpenLegalUrl = openLegalUrl,
            )
        }
    }

    if (showExportDialog) {
        ExportBackupDialog(
            onDismiss = { showExportDialog = false },
            onConfirm = { password ->
                showExportDialog = false
                if (settingsViewModel.prepareExport(password?.toCharArray())) {
                    exportLauncher.launch(settingsViewModel.suggestedBackupFileName())
                }
            }
        )
    }

    if (showImportConfirmation) {
        ImportConfirmationDialog(
            onDismiss = {
                showImportConfirmation = false
                pendingImportUri = null
                settingsViewModel.consumeBackupState()
            },
            onConfirm = {
                showImportConfirmation = false
                val uri = pendingImportUri?.toUri()
                when {
                    uri == null -> settingsViewModel.consumeBackupState()
                    importIsEncrypted -> showImportPasswordDialog = true
                    else -> settingsViewModel.importBackup(uri, null)
                }
            }
        )
    }

    if (showImportPasswordDialog) {
        ImportPasswordDialog(
            onDismiss = {
                showImportPasswordDialog = false
                pendingImportUri = null
                settingsViewModel.consumeBackupState()
            },
            onConfirm = { password ->
                showImportPasswordDialog = false
                val uri = pendingImportUri?.toUri()
                if (uri != null) {
                    settingsViewModel.importBackup(uri, password.toCharArray())
                } else {
                    settingsViewModel.consumeBackupState()
                }
            }
        )
    }

    if (showImportSuccessDialog) {
        ImportSuccessDialog(
            onConfirm = {
                showImportSuccessDialog = false
                pendingImportUri = null
                settingsViewModel.consumeBackupState()
                navController.popBackStack()
            }
        )
    }
}
