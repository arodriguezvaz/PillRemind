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
 * BroadcastReceiver encargado de marcar una toma de medicación como realizada
 * cuando el usuario pulsa la acción "Tomar" desde la notificación.
 *
 * Este receptor se ejecuta desde una PendingIntent asociada a la notificación
 * y delega la actualización de la base de datos en [MarkAsTakenHandler].
 */
@AndroidEntryPoint
class MarkAsTakenReceiver : BroadcastReceiver() {

    private companion object {
        const val TAG = "MarkAsTakenReceiver"
        const val BROADCAST_TIMEOUT_MS = 8_500L
    }

    @Inject
    lateinit var handler: MarkAsTakenHandler

    override fun onReceive(context: Context, intent: Intent) {
        val intakeId = intent.getIntExtra("intake_id", -1)
        if (intakeId <= 0) return

        // Permite continuar la ejecución de forma asíncrona fuera de onReceive()
        val pendingResult = goAsync()
        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e(TAG, "Error no controlado marcando la toma $intakeId", throwable)
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler).launch {
            try {
                withTimeoutOrNull(BROADCAST_TIMEOUT_MS) {
                    handler.handle(intakeId)
                }
            } finally {
                // Finaliza el procesamiento asíncrono del BroadcastReceiver
                pendingResult.finish()
            }
        }
    }
}
