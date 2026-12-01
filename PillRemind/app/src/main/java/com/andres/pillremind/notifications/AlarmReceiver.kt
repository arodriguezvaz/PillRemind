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
 * BroadcastReceiver encargado de recibir las alarmas programadas y delegar el
 * procesamiento de la notificación en [AlarmNotificationHandler].
 *
 * Tras procesar el aviso, el handler repone la ventana rodante de recordatorios.
 * Así una alarma disparada también sirve como mecanismo de auto-recuperación si
 * el worker diario se ha retrasado o ha fallado.
 */
@AndroidEntryPoint
class AlarmReceiver : BroadcastReceiver() {

    private companion object {
        const val TAG = "AlarmReceiver"
        const val BROADCAST_TIMEOUT_MS = 8_500L
    }

    @Inject
    lateinit var handler: AlarmNotificationHandler

    override fun onReceive(context: Context, intent: Intent) {
        // Obtiene el identificador de la toma asociada a la alarma.
        val intakeId = intent.getIntExtra("intake_id", -1)
        if (intakeId <= 0) return

        // Permite que el BroadcastReceiver continúe ejecutando tareas asíncronas
        // después de que onReceive() haya finalizado. Esto es necesario porque las
        // consultas a la base de datos se realizan en una corrutina y pueden tardar
        // más tiempo del que Android espera para la ejecución de un BroadcastReceiver.
        // El procesamiento se considera completado cuando se invoca pendingResult.finish()
        val pendingResult = goAsync()
        val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
            Log.e(TAG, "Error no controlado procesando la alarma de la toma $intakeId", throwable)
        }

        // CoroutineScope permite crear un contexto desde el que lanzar corrutinas.
        // Dispatchers.IO utiliza un conjunto de hilos optimizado para operaciones
        // de entrada/salida, como consultas a bases de datos.
        CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler).launch {
            try {
                withTimeoutOrNull(BROADCAST_TIMEOUT_MS) {
                    handler.handle(intakeId)
                }
            } finally {
                // Finaliza el procesamiento asíncrono del BroadcastReceiver.
                pendingResult.finish()
            }
        }
    }
}
