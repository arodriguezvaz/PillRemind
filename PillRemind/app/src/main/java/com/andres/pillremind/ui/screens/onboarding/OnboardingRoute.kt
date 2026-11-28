package com.andres.pillremind.ui.screens.onboarding

import android.os.Build
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andres.pillremind.notifications.NotificationAction
import com.andres.pillremind.notifications.POST_NOTIFICATIONS_PERMISSION
import com.andres.pillremind.notifications.appDetailsIntent
import com.andres.pillremind.notifications.exactAlarmSettingsIntent
import com.andres.pillremind.notifications.notificationSettingsIntent
import com.andres.pillremind.notifications.shouldShowNotificationRationale
import com.andres.pillremind.ui.components.CimaConsentDialog

/**
 * Conecta la pantalla de bienvenida con su ViewModel y con los launchers de
 * permisos de Android.
 */
@Composable
fun OnboardingRoute(viewModel: OnboardingViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = LocalActivity.current
    var showCimaConsentDialog by rememberSaveable { mutableStateOf(false) }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onNotificationPermissionResult(shouldShowNotificationRationale(activity))
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh(shouldShowNotificationRationale(activity))
    }

    OnboardingScreen(
        uiState = uiState,
        onNotificationClick = {
            when (uiState.notificationAction) {
                NotificationAction.REQUEST ->
                    notificationLauncher.launch(POST_NOTIFICATIONS_PERMISSION)

                NotificationAction.OPEN_SETTINGS ->
                    runCatching { context.startActivity(notificationSettingsIntent(context)) }

                NotificationAction.NONE -> Unit
            }
        },
        onExactAlarmClick = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val intent = exactAlarmSettingsIntent(context)
                val opened = intent != null &&
                    runCatching { context.startActivity(intent) }.isSuccess

                viewModel.onExactAlarmRequestAttempted()
                if (!opened) {
                    runCatching { context.startActivity(appDetailsIntent(context)) }
                }
            }
        },
        onCimaClick = { showCimaConsentDialog = true },
        onComplete = viewModel::complete,
        onCompleteWithoutExactAlarms = viewModel::completeWithoutExactAlarms,
    )

    if (showCimaConsentDialog) {
        CimaConsentDialog(
            onGrant = {
                showCimaConsentDialog = false
                viewModel.setCimaConsent(true)
            },
            onDecline = { showCimaConsentDialog = false },
        )
    }
}
