package com.andres.pillremind.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NamedNavArgument
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.andres.pillremind.ui.screens.history.HistoryScreen
import com.andres.pillremind.ui.screens.home.HomeScreen
import com.andres.pillremind.ui.screens.main.TopBarState
import com.andres.pillremind.ui.screens.medications.MedicationsScreen
import com.andres.pillremind.ui.screens.profile.ProfileMode
import com.andres.pillremind.ui.screens.profile.ProfileScreen
import com.andres.pillremind.ui.screens.statistics.StatisticsScreen

/**
 * Grafo de navegación principal de la aplicación.
 *
 * Este composable contiene los destinos accesibles desde la barra de navegación
 * inferior, así como el subgrafo relacionado con la gestión de medicamentos.
 *
 * El grafo se inicializa mostrando la pantalla de inicio y permite navegar
 * entre las secciones principales de la aplicación: inicio, medicamentos y perfil.
 *
 * Los cambios de destino son inmediatos: se desactivan las transiciones de
 * Navigation Compose para que moverse entre secciones no parezca lento.
 *
 * Los títulos estáticos de la top bar se derivan de la ruta en `MainScreen`.
 * Solo los destinos con estado dinámico (perfil o medicamento en
 * creación/edición) publican un override.
 *
 * @param navController Controlador de navegación utilizado dentro del grafo principal.
 * @param rootNavController Controlador de navegación raíz utilizado para realizar
 * navegaciones fuera de este grafo, como volver a la selección de perfiles.
 * @param paddingValues Espaciado proporcionado por el contenedor padre para evitar
 * solapamientos con otros componentes de la interfaz.
 * @param onTopBarChange Callback para publicar overrides de la barra superior.
 * Recibe la ruta del destino que lo publica y su estado.
 */
@Composable
fun MainNavigationGraph(
    navController: NavHostController,
    rootNavController: NavHostController,
    paddingValues: PaddingValues,
    onTopBarChange: (route: String, state: TopBarState?) -> Unit
) {
    val openStatistics = {
        navController.navigate(StatisticsScreens.Statistics.route) {
            launchSingleTop = true
        }
    }
    val openHistory = {
        navController.navigate(HistoryScreens.History.createRoute()) {
            launchSingleTop = true
        }
    }
    val openMedicationImport = {
        navController.navigate(MedicationScreens.MedicationImportScreen.route) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = BottomBarScreens.Home.route,
        modifier = Modifier.padding(paddingValues),
        // Sin fundido: el cambio entre secciones debe ser inmediato.
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        //Home screen donde se ven las tomas del día
        appComposable(BottomBarScreens.Home.route) {
            HomeScreen(
                onStatisticsClick = openStatistics,
                onImportMedicationsClick = openMedicationImport,
                onMedicationClick = { id ->
                    navController.navigate(
                        MedicationScreens.MedicationSeeScreen.createRoute(id)
                    ) {
                        launchSingleTop = true
                    }
                },
            )
        }
        appComposable(BottomBarScreens.Medications.route) {
            MedicationsScreen(
                onMedicationClick = { id ->
                    navController.navigate(
                        MedicationScreens.MedicationSeeScreen.createRoute(id)
                    ) {
                        launchSingleTop = true
                    }
                },
                onImportMedicationsClick = openMedicationImport,
            )
        }

        appComposable(BottomBarScreens.Profile.route) {
            ProfileScreen(
                profileMode = ProfileMode.View,
                onDeletedClicked = {
                    // Si el perfil activo es eliminado, se regresa a la pantalla de selección
                    // de perfiles limpiando completamente la pila de navegación.
                    rootNavController.navigate(ProfilesScreen.ProfileSelectionScreen.route) {
                        popUpTo(Graph.ROOT) {
                            inclusive = true
                        }
                    }
                },
                onTopBarChange = topBarChangeFor(
                    BottomBarScreens.Profile.route,
                    onTopBarChange
                ),
                onStatisticsClick = openStatistics,
                onImportMedicationsClick = openMedicationImport,
                onArchivedMedicationsClick = {
                    navController.navigate(MedicationScreens.ArchivedMedicationsScreen.route) {
                        launchSingleTop = true
                    }
                },
                onHistoryClick = openHistory,
            )
        }
        appComposable(StatisticsScreens.Statistics.route) {
            StatisticsScreen()
        }
        appComposable(
            route = StatisticsScreens.MedicationStatistics.route,
            arguments = listOf(navArgument("medicationId") {
                type = NavType.IntType
            })
        ) {
            StatisticsScreen()
        }
        appComposable(
            route = HistoryScreens.History.route,
            arguments = listOf(navArgument("medicationId") {
                type = NavType.IntType
                defaultValue = -1
            })
        ) {
            HistoryScreen()
        }
        medicationNavGraph(navController, onTopBarChange)
    }
}

/**
 * Vincula un override de la top bar con la ruta del destino que lo publica.
 *
 * Solo se usa en pantallas con estado dinámico (perfil o medicamento en
 * creación/edición). Los títulos estáticos se resuelven en `MainScreen` a
 * partir de la ruta actual.
 *
 * @param route Ruta del destino que informa el estado.
 * @param onTopBarChange Callback general que recibe la ruta y el estado.
 */
internal fun topBarChangeFor(
    route: String,
    onTopBarChange: (route: String, state: TopBarState?) -> Unit
): (TopBarState?) -> Unit = { state -> onTopBarChange(route, state) }

/**
 * Superficie opaca común a los destinos de los grafos principales.
 *
 * Navigation Compose mantiene compuestos el destino actual y el anterior
 * durante el gesto de retroceso predictivo. Si el destino no pinta su propio
 * fondo, las cards del anterior se ven a través del actual. El color es el
 * mismo que usa el `Scaffold` de `MainScreen` como `containerColor`.
 *
 * @param content Contenido del destino.
 */
@Composable
private fun DestinationSurface(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        content = content,
    )
}

/**
 * Registra un destino envuelto en [DestinationSurface].
 *
 * Se usa en lugar de `composable` para que el fondo opaco sea una regla del
 * grafo y no algo que haya que recordar en cada pantalla.
 *
 * @param route Ruta del destino.
 * @param arguments Argumentos de navegación del destino.
 * @param content Contenido del destino.
 */
internal fun NavGraphBuilder.appComposable(
    route: String,
    arguments: List<NamedNavArgument> = emptyList(),
    content: @Composable (NavBackStackEntry) -> Unit,
) {
    composable(route = route, arguments = arguments) { backStackEntry ->
        DestinationSurface {
            content(backStackEntry)
        }
    }
}
