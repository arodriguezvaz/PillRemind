package com.andres.pillremind.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.navArgument
import androidx.navigation.navigation
import com.andres.pillremind.ui.screens.importer.MedicationImportScreen
import com.andres.pillremind.ui.screens.main.TopBarState
import com.andres.pillremind.ui.screens.medication.MedicationMode
import com.andres.pillremind.ui.screens.medication.MedicationScreen
import com.andres.pillremind.ui.screens.medications.ArchivedMedicationsScreen

/**
 * Añade al grafo de navegación los destinos relacionados con la gestión
 * de medicamentos.
 *
 * Este subgrafo permite visualizar la información de un medicamento
 * existente o crear uno nuevo. Las pantallas incluidas reutilizan el mismo
 * composable adaptando su estado dependiendo del modo de operación.
 *
 * El destino de visualización recibe el identificador del medicamento
 * mediante argumentos de navegación.
 *
 * @param navController Controlador utilizado para gestionar la navegación
 * entre los destinos de este subgrafo.
 * @param onTopBarChange Callback para publicar overrides de la barra superior.
 * Recibe la ruta del destino que lo publica y su estado.
 */
fun NavGraphBuilder.medicationNavGraph(
    navController: NavHostController,
    onTopBarChange: (route: String, state: TopBarState?) -> Unit
) {
    navigation(
        route = Graph.MEDICATION,
        startDestination = MedicationScreens.MedicationCreateScreen.route
    ) {
        appComposable(
            route = MedicationScreens.MedicationSeeScreen.route,
            arguments = listOf(navArgument("medicationId") {
                type = NavType.IntType
            })
        ) { backStackEntry ->
            val medicationId = backStackEntry.arguments?.getInt("medicationId")

            MedicationScreen(
                medicationMode = MedicationMode.View,
                onArchivedClicked = {
                    navController.popBackStack()
                },
                onStatisticsClick = {
                    medicationId?.let { id ->
                        navController.navigate(
                            StatisticsScreens.MedicationStatistics.createRoute(id)
                        ) {
                            launchSingleTop = true
                        }
                    }
                },
                onHistoryClick = {
                    medicationId?.let { id ->
                        navController.navigate(
                            HistoryScreens.History.createRoute(id)
                        ) {
                            launchSingleTop = true
                        }
                    }
                },
                onTopBarChange = topBarChangeFor(
                    MedicationScreens.MedicationSeeScreen.route,
                    onTopBarChange
                ),
            )
        }
        appComposable(route = MedicationScreens.MedicationCreateScreen.route) {
            MedicationScreen(
                onSaveClicked = { navController.popBackStack() },
                medicationMode = MedicationMode.Create,
            )
        }
        appComposable(route = MedicationScreens.MedicationImportScreen.route) {
            MedicationImportScreen(
                onSaved = { navController.popBackStack() },
                onOpenMedication = { id, archived ->
                    val route = if (archived) {
                        MedicationScreens.ArchivedMedicationSeeScreen.createRoute(id)
                    } else {
                        MedicationScreens.MedicationSeeScreen.createRoute(id)
                    }
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                },
            )
        }
        appComposable(route = MedicationScreens.ArchivedMedicationsScreen.route) {
            ArchivedMedicationsScreen(
                onMedicationClick = { id ->
                    navController.navigate(
                        MedicationScreens.ArchivedMedicationSeeScreen.createRoute(id)
                    ) {
                        launchSingleTop = true
                    }
                },
            )
        }
        appComposable(
            route = MedicationScreens.ArchivedMedicationSeeScreen.route,
            arguments = listOf(navArgument("medicationId") {
                type = NavType.IntType
            })
        ) { backStackEntry ->
            val medicationId = backStackEntry.arguments?.getInt("medicationId")

            MedicationScreen(
                medicationMode = MedicationMode.Archived,
                onUnarchivedClicked = { navController.popBackStack() },
                onDeletedPermanentlyClicked = { navController.popBackStack() },
                onStatisticsClick = {
                    medicationId?.let { id ->
                        navController.navigate(
                            StatisticsScreens.MedicationStatistics.createRoute(id)
                        ) {
                            launchSingleTop = true
                        }
                    }
                },
            )
        }
    }
}
