package com.andres.pillremind.ui.screens.importer

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.net.toUri

/** Paquete de la app oficial Sergas Móbil. */
private const val SERGAS_MOBIL_PACKAGE = "es.sergas.appbox"

/** Ficha de Sergas Móbil en la tienda de aplicaciones del dispositivo. */
private const val SERGAS_MOBIL_STORE_URI = "market://details?id=$SERGAS_MOBIL_PACKAGE"

/** Alternativa web a la ficha de la tienda, para dispositivos sin tienda. */
private const val SERGAS_MOBIL_STORE_URL =
    "https://play.google.com/store/apps/details?id=$SERGAS_MOBIL_PACKAGE"

/**
 * Abre Sergas Móbil: la app si está instalada y, si no, su ficha en la tienda.
 *
 * @param context Contexto desde el que se lanza la intención.
 * @return `true` si se pudo abrir la app o la tienda.
 */
internal fun openSergasMobil(context: Context): Boolean {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(SERGAS_MOBIL_PACKAGE)
    return launchIntent != null && context.tryStartActivity(launchIntent) || context.tryStartActivity(Intent(Intent.ACTION_VIEW, SERGAS_MOBIL_STORE_URI.toUri())) ||
            context.tryStartActivity(Intent(Intent.ACTION_VIEW, SERGAS_MOBIL_STORE_URL.toUri()))
}

/**
 * Lanza una intención sin propagar errores a la interfaz.
 *
 * @param intent Intención que se quiere abrir.
 * @return `true` si el sistema encontró una app para abrirla.
 */
private fun Context.tryStartActivity(intent: Intent): Boolean = runCatching {
    // Fuera de una Activity el sistema exige abrir en una tarea propia.
    if (this !is Activity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    startActivity(intent)
}.isSuccess
