package com.andres.pillremind.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.navigation
import com.andres.pillremind.R
import com.andres.pillremind.ui.screens.main.MainTopBar
import com.andres.pillremind.ui.screens.main.TopBarState
import com.andres.pillremind.ui.screens.profile.ProfileMode
import com.andres.pillremind.ui.screens.profile.ProfileScreen
import com.andres.pillremind.ui.screens.profiles.ProfilesScreen
import com.andres.pillremind.ui.screens.settings.SettingsScreen
import com.andres.pillremind.ui.session.SessionViewModel

/**
 * Grafo de navegación para la selección y gestión de perfiles.
 *
 * Incluye las pantallas de selección de perfil, creación de perfil
 * y configuración de la aplicación
 *
 * @param navController Controlador de navegación para esta parte del grafo
 */
fun NavGraphBuilder.profileSelectionGraph(
    navController: NavHostController,
) {
    navigation(
        route = Graph.PROFILE_SELECTION,
        startDestination = ProfilesScreen.ProfileSelectionScreen.route
    ) {
        //Pantalla de selección de perfiles
        composable(ProfilesScreen.ProfileSelectionScreen.route) {
            val sessionViewModel: SessionViewModel = hiltViewModel()
            ProfilesScreen(
                onAddClicked = {
                    navController.navigate(ProfilesScreen.ProfileCreateScreen.route) {
                        launchSingleTop = true
                    }
                },

                onProfileSelected = { perfil ->
                    // Guardar el id del perfil activo antes de navegar al grafo main.
                    sessionViewModel.setActiveProfile(perfil.id) {
                        navController.navigate(Graph.MAIN) {
                            launchSingleTop = true
                        }
                    }
                },
                navController = navController,
                onSettingClicked = {
                    navController.navigate(ProfilesScreen.SettingsScreen.route) {
                        launchSingleTop = true
                    }
                },
                topLevelRoutes = setOf(ProfilesScreen.ProfileSelectionScreen.route)
            )
        }
        //Pantalla de selección de creación de perfil
        composable(ProfilesScreen.ProfileCreateScreen.route) {
            val createProfileTitle = stringResource(R.string.profile_create_title)
            var topBarState by remember {
                mutableStateOf(TopBarState(title = createProfileTitle))
            }
            Scaffold(
                topBar = {
                    MainTopBar(
                        state = topBarState,
                        navController = navController,
                        topLevelRoutes = setOf(ProfilesScreen.ProfileSelectionScreen.route)
                    )
                }
            ) { paddingValues ->
                ProfileScreen(
                    modifier = Modifier.padding(paddingValues),
                    profileMode = ProfileMode.Create,
                    onSaveClicked = {
                        navController.navigate(ProfilesScreen.ProfileSelectionScreen.route) {
                            popUpTo(ProfilesScreen.ProfileSelectionScreen.route) {
                                inclusive = false
                            }
                            launchSingleTop = true
                        }
                    },
                    onTopBarChange = { state ->
                        if (state != null) topBarState = state
                    }
                )
            }
        }
        //Pantalla de configuración de la aplicación
        composable(ProfilesScreen.SettingsScreen.route) {
            SettingsScreen(
                navController = navController,
                topLevelRoutes = setOf(ProfilesScreen.ProfileSelectionScreen.route)
            )
        }
    }
}

/**
 * Destinos de navegación pertenecientes al flujo de selección de perfiles.
 *
 * Cada objeto representa una pantalla accesible dentro del grafo
 * [Graph.PROFILE_SELECTION].
 *
 * @property route Ruta utilizada por Navigation Compose para identificar
 * el destino.
 */
sealed class ProfilesScreen(val route: String) {

    /**
     * Pantalla de selección de perfiles.
     */
    object ProfileSelectionScreen : ProfilesScreen("profiles")

    /**
     * Pantalla de creación de un nuevo perfil.
     */
    object ProfileCreateScreen : ProfilesScreen("profile/create")

    /**
     * Pantalla de configuración de la aplicación.
     */
    object SettingsScreen : ProfilesScreen("settings")
}