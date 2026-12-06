package com.andres.pillremind.domain.model

import java.util.Locale

/**
 * Unidad de dosis estable e independiente del idioma.
 *
 * El dominio y los datos nuevos guardan [code], un texto neutro en inglés que
 * nunca cambia de idioma. Room y el backup pueden conservar etiquetas legacy de
 * versiones anteriores; [fromCode] las normaliza al leer y el backup las
 * normaliza al importar y exportar. Las etiquetas localizadas (español,
 * inglés...) viven exclusivamente en la capa de presentación, que traduce
 * [code] con recursos de strings (ver `format/DoseUnitText.kt`).
 *
 * Las unidades que no están en [Standard] se conservan como [Other] con el
 * texto original, de modo que un dato antiguo o desconocido nunca se pierde
 * ni se traduce por error.
 */
sealed interface DoseUnit {

    /**
     * Código estable que se persiste en Room y en el backup.
     * Para [Other] es el texto original tal cual.
     */
    val code: String

    /**
     * Unidades conocidas por la app, en el orden del selector de la UI.
     *
     * El [code] de cada una es ASCII y fijo; nunca debe reusarse para otra
     * unidad porque ya está guardado en bases de datos y backups existentes.
     */
    enum class Standard(override val code: String) : DoseUnit {
        MG("mg"),
        G("g"),
        MCG("mcg"),
        KG("kg"),
        ML("ml"),
        L("l"),
        TABLET("tablet"),
        CAPSULE("capsule"),
        PILL("pill"),
        DROP("drop"),
        SACHET("sachet"),
        AMPULE("ampoule"),
        VIAL("vial"),
        INJECTION("injection"),
        DOSE("dose"),
        PULSE("pulse"),
        APPLICATION("application"),
        PUFF("puff"),
        SPRAY("spray"),
        IU("IU"),
        PERCENT("%"),
        MEQ("mEq"),
        MMOL("mmol"),
        PATCH("patch"),
        SUPPOSITORY("suppository"),
        PESSARY("pessary"),
        TABLESPOON("tablespoon"),
        TEASPOON("teaspoon");

        companion object {
            /** Busca una unidad estándar por su [code], sin distinguir mayúsculas. */
            fun byCode(code: String): Standard? =
                entries.firstOrNull { it.code.equals(code.trim(), ignoreCase = true) }
        }
    }

    /**
     * Unidad no reconocida: conserva el texto original tal cual.
     *
     * La UI la muestra sin traducir y nunca la convierte en otra unidad.
     */
    data class Other(val raw: String) : DoseUnit {
        override val code: String get() = raw
    }

    companion object {

        /** Unidades estándar en el orden del selector de la UI. */
        val standard: List<Standard> = Standard.entries.toList()

        /**
         * Normaliza un texto guardado (código actual o etiqueta legacy en
         * español o inglés) a un [DoseUnit].
         *
         * Se usa al leer de Room y al importar backups v1/v2, que pudieron
         * guardar etiquetas localizadas ("comprimidos", "tablets"...). Lo que
         * no se reconozca se conserva como [Other] y nunca se pierde.
         */
        fun fromCode(raw: String?): DoseUnit {
            val value = raw?.trim().orEmpty()
            if (value.isEmpty()) return Other("")
            Standard.byCode(value)?.let { return it }
            return when (value.lowercase(Locale.ROOT)) {
                "miligramo", "miligramos" -> Standard.MG
                "gramo", "gramos" -> Standard.G
                "microgramo", "microgramos", "µg", "μg", "ug" -> Standard.MCG
                "kilogramo", "kilogramos" -> Standard.KG
                "litro", "litros" -> Standard.L
                "mililitro", "mililitros" -> Standard.ML
                "comprimido", "comprimidos", "tableta", "tabletas", "tablets" ->
                    Standard.TABLET
                "cápsula", "cápsulas", "capsules" -> Standard.CAPSULE
                "pastilla", "pastillas", "pills" -> Standard.PILL
                "gota", "gotas", "drops" -> Standard.DROP
                "sobre", "sobres", "sachets" -> Standard.SACHET
                "ampolla", "ampollas", "ampoules" -> Standard.AMPULE
                "viales", "vials" -> Standard.VIAL
                "inyección", "inyecciones", "injections" -> Standard.INJECTION
                "dosis", "doses" -> Standard.DOSE
                "pulsación", "pulsaciones", "pulses" -> Standard.PULSE
                "aplicación", "aplicaciones", "applications" -> Standard.APPLICATION
                "puffs" -> Standard.PUFF
                "spray", "sprays" -> Standard.SPRAY
                "ui" -> Standard.IU
                "meq" -> Standard.MEQ
                "mmol" -> Standard.MMOL
                "parche", "parches", "patches" -> Standard.PATCH
                "supositorio", "supositorios", "suppositories" -> Standard.SUPPOSITORY
                "óvulo", "óvulos", "pessaries" -> Standard.PESSARY
                "cucharada", "cucharadas", "tablespoons" -> Standard.TABLESPOON
                "cucharadita", "cucharaditas", "teaspoons" -> Standard.TEASPOON
                else -> Other(value)
            }
        }
    }
}
