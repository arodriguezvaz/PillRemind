package com.andres.pillremind.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Receptor de eventos del sistema que invalidan las alarmas de `AlarmManager`.
 *
 * Delega la reprogramación en [BootRescheduleHandler], que comprueba si la
 * acción recibida requiere regenerar la ventana de recordatorios.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    private companion object {
        const val TAG = "BootReceiver"
        const val BROADCAST_TIMEOUT_MS = 8_500L
    }

    @Inject
    lateinit var handler: BootRescheduleHandler

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (!BootRescheduleHandler.isRescheduleAction(action)) {
            return
        }

        // El receiver debe terminar rápido; goAsync permite continuar el trabajo
        // asíncrono mientras se consulta Room y se programan las alarmas.
        val pendingResult = goAsync()
        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e(TAG, "Error no controlado reprogramando recordatorios para $action", throwable)
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler).launch {
            try {
                withTimeoutOrNull(BROADCAST_TIMEOUT_MS) {
                    handler.handle(action)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
