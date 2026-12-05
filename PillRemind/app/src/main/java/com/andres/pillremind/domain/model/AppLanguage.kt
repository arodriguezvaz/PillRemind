package com.andres.pillremind.domain.model

/**
 * Idioma seleccionado para la aplicación.
 *
 * @property languageTag Etiqueta BCP 47 del idioma o `null` para seguir el sistema.
 */
enum class AppLanguage(val languageTag: String?) {
    SYSTEM(null),
    SPANISH("es"),
    ENGLISH("en");

    companion object {
        /**
         * Mapea una etiqueta de idioma BCP 47 al [AppLanguage] soportado más cercano.
         */
        fun fromLanguageTag(tag: String?): AppLanguage = when {
            tag.isNullOrBlank() -> SYSTEM
            tag.startsWith("es", ignoreCase = true) -> SPANISH
            tag.startsWith("en", ignoreCase = true) -> ENGLISH
            else -> SYSTEM
        }
    }
}
