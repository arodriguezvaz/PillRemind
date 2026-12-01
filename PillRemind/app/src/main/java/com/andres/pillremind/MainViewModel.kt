package com.andres.pillremind

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.domain.model.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * ViewModel de [MainActivity].
 *
 * Mantiene el tema y el estado de onboarding en [StateFlow] para sobrevivir a
 * cambios de configuración (como rotar la pantalla) sin volver a emitir el
 * estado inicial vacío ni remontar el `NavHost`.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    sessionManager: SessionManager,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = sessionManager.themeMode.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ThemeMode.SYSTEM,
    )

    val onboardingCompleted: StateFlow<Boolean?> = sessionManager.onboardingCompleted.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null,
    )
}
