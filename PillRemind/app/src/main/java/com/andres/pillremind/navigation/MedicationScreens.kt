package com.andres.pillremind.navigation

/**
 * Destinos de navegación pertenecientes al flujo de gestión de medicamentos.
 *
 * Cada objeto representa una pantalla accesible dentro del grafo
 * [Graph.MEDICATION].
 *
 * @property route Ruta utilizada por Navigation Compose para identificar
 * el destino.
 */
sealed class MedicationScreens(val route: String) {
    object MedicationSeeScreen : MedicationScreens("medication/see/{medicationId}") {
        fun createRoute(medicationId: Int) = "medication/see/$medicationId"
    }

    object MedicationCreateScreen : MedicationScreens("medication/create")

    /**
     * Importación de medicamentos desde una hoja de medicación en PDF.
     */
    object MedicationImportScreen : MedicationScreens("medication/import")

    /**
     * Lista de medicamentos archivados del perfil activo.
     */
    object ArchivedMedicationsScreen : MedicationScreens("medication/archived")

    /**
     * Detalle de un medicamento archivado.
     */
    object ArchivedMedicationSeeScreen :
        MedicationScreens("medication/archived/{medicationId}") {
        fun createRoute(medicationId: Int) = "medication/archived/$medicationId"
    }
}
