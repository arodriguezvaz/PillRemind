package com.andres.pillremind.domain.parsing

import java.util.Locale

/**
 * Utilidades compartidas para detectar concentraciones y normalizar números y
 * unidades farmacéuticas.
 *
 * Centraliza la expresión regular de concentración y la conversión de formato
 * numérico español (separador de miles con punto como `10.000` frente a coma o
 * punto decimal como `2,5` o `0.125`) para que [BoxTextParser] y
 * [MedicationDraftMapper] apliquen exactamente las mismas reglas.
 */
object DoseUnitNormalizer {

    /**
     * Detecta un valor numérico de concentración seguido de su unidad.
     *
     * Acepta miles con punto (`10.000`, `1.250,5`) o enteros de hasta 6 cifras
     * con decimal opcional (`25000`, `2,5`, `0.125`) seguidos de la unidad.
     */
    val strengthRegex = Regex(
        "(?i)(?<!\\d)([1-9]\\d{0,2}(?:\\.\\d{3})+(?:,\\d+)?|\\d{1,6}(?:[.,]\\d+)?)\\s*" +
            "(microgramos?|miligramos?|mililitros?|gramos?|mcg|µg|μg|ug|mg|ml|ui|g|%)" +
            "(?![a-záéíóúüñ])"
    )

    private val spanishThousands = Regex("^[1-9]\\d{0,2}(?:\\.\\d{3})+(?:,\\d+)?$")

    /**
     * Normaliza un número en formato español a notación decimal con punto.
     *
     * Elimina los puntos de millar (`10.000` -> `10000`, `1.250,5` -> `1250.5`)
     * y conserva los decimales con punto o coma (`2,5` -> `2.5`,
     * `0.125` -> `0.125`).
     */
    fun normalizeNumber(raw: String): String {
        val trimmed = raw.trim()
        return if (spanishThousands.matches(trimmed)) {
            trimmed.replace(".", "").replace(',', '.')
        } else {
            trimmed.replace(',', '.')
        }
    }

    /**
     * Convierte una unidad reconocida en su forma canónica de la app.
     */
    fun normalizeUnit(raw: String): String? = when (raw.lowercase(Locale.ROOT)) {
        "mg", "miligramos", "miligramo" -> "mg"
        "g", "gramos", "gramo" -> "g"
        "mcg", "µg", "μg", "ug", "microgramos", "microgramo" -> "mcg"
        "ml", "mililitros", "mililitro" -> "ml"
        "ui" -> "UI"
        "%" -> "%"
        else -> null
    }
}
