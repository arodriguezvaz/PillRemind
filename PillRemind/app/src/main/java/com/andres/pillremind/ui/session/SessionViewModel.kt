package com.andres.pillremind.ui.session

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.domain.repository.UserRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * ViewModel encargado de gestionar la sesión local del usuario.
 *
 * Proporciona operaciones relacionadas con el perfil activo almacenado en
 * [SessionManager]. Se usa principalmente para establecer o cambiar el perfil
 * activo desde la UI.
 *
 * @property sessionManager Gestor de sesión que persiste el perfil activo.
 * @property usuarioRepository Repositorio del usuario local.
 */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val usuarioRepository: UserRepository
) : ViewModel() {

    private var isSelectingProfile = false

    init {
        inicializarSesion()
    }

    /**
     * Inicializa la sesión. Si no hay usuario, crea uno local.
     */
    private fun inicializarSesion() {
        viewModelScope.launch {
            try {
                usuarioRepository.crearUserInvitado()
                usuarioRepository.getUser()?.let { user ->
                    sessionManager.setActiveUser(user.id)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Error inicializando la sesión local", e)
            }
        }
    }

    /**
     * Establece el perfil activo por su identificador y ejecuta [onSaved] una
     * vez persistido en DataStore.
     *
     * Evita carreras ante doble pulsación rápida sobre la lista de perfiles.
     *
     * @param id Identificador del perfil que se desea activar.
     * @param onSaved Callback ejecutado tras guardar el perfil activo.
     */
    fun setActiveProfile(id: Int, onSaved: () -> Unit = {}) {
        if (isSelectingProfile) return
        isSelectingProfile = true
        viewModelScope.launch {
            try {
                sessionManager.setActiveProfile(id)
                onSaved()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("SessionViewModel", "Error activando el perfil $id", e)
            } finally {
                isSelectingProfile = false
            }
        }
    }
}
