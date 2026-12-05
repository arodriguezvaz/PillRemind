package com.andres.pillremind.ui.screens.settings

import android.net.Uri
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.R
import com.andres.pillremind.data.backup.BackupFileStore
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.domain.model.ThemeMode
import com.andres.pillremind.domain.model.UpdateStatus
import com.andres.pillremind.domain.repository.UpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Estados del flujo de copia de seguridad en Ajustes.
 */
sealed interface BackupUiState {

    /** No hay ninguna operación en curso. */
    data object Idle : BackupUiState

    /** Se está comprobando si la copia requiere contraseña. */
    data object Inspecting : BackupUiState

    /** Se está exportando o importando. */
    data object Working : BackupUiState

    /**
     * La copia es válida y está pendiente de confirmación.
     *
     * @property encrypted Indica si hay que pedir contraseña.
     */
    data class AwaitingConfirmation(val encrypted: Boolean) : BackupUiState

    /** La exportación terminó correctamente. */
    data object Exported : BackupUiState

    /** La importación terminó correctamente. */
    data object Imported : BackupUiState

    /** La operación falló. */
    data class Error(@StringRes val messageRes: Int) : BackupUiState
}

/**
 * Estados de la comprobación manual de actualizaciones.
 */
sealed interface UpdateCheckUiState {

    /** No hay ninguna comprobación reciente que mostrar. */
    data object Idle : UpdateCheckUiState

    /** Se está consultando el manifiesto. */
    data object Checking : UpdateCheckUiState

    /** La versión instalada ya está al día. */
    data object UpToDate : UpdateCheckUiState

    /** Hay una versión nueva disponible. */
    data object Available : UpdateCheckUiState

    /** No se pudo consultar el manifiesto. */
    data object Error : UpdateCheckUiState
}

/**
 * ViewModel de la pantalla de ajustes.
 *
 * Mantiene el estado de tema, consentimiento CIMA, copia de seguridad y
 * comprobación de actualizaciones; delega la orquestación del flujo de backup
 * en [BackupFlowCoordinator].
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val sessionManager: SessionManager,
    private val backupCoordinator: BackupFlowCoordinator,
    private val backupFileStore: BackupFileStore,
    private val updateRepository: UpdateRepository,
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = sessionManager.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    /**
     * Indica si el usuario aceptó consultar CIMA al escanear un medicamento.
     */
    val cimaConsent: StateFlow<Boolean> = sessionManager.cimaConsent
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    private val _backupState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)

    /**
     * Estado actual del flujo de copia de seguridad.
     */
    val backupState: StateFlow<BackupUiState> = _backupState.asStateFlow()

    private val _updateCheckState =
        MutableStateFlow<UpdateCheckUiState>(UpdateCheckUiState.Idle)

    /**
     * Estado de la comprobación manual de actualizaciones.
     */
    val updateCheckState: StateFlow<UpdateCheckUiState> = _updateCheckState.asStateFlow()

    /**
     * Versión instalada, mostrada en la tarjeta «Acerca de».
     */
    val currentVersionName: String = updateRepository.installedAppInfo().let { info ->
        info.versionName.ifBlank { info.versionCode.toString() }
    }

    /**
     * Nombre sugerido para el archivo de exportación.
     */
    fun suggestedBackupFileName(): String = backupFileStore.suggestedFileName()

    /**
     * Guarda el tema elegido por el usuario.
     */
    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { sessionManager.setThemeMode(mode) }
    }

    /**
     * Guarda el consentimiento para consultar CIMA.
     */
    fun setCimaConsent(granted: Boolean) {
        viewModelScope.launch { sessionManager.setCimaConsent(granted) }
    }

    /**
     * Comprueba la cabecera de la copia seleccionada para saber si está cifrada.
     */
    fun inspectBackup(uri: Uri) {
        if (isBusy()) return
        viewModelScope.launch {
            _backupState.value = BackupUiState.Inspecting
            try {
                val encrypted = backupCoordinator.inspect(uri)
                _backupState.value = BackupUiState.AwaitingConfirmation(encrypted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _backupState.value = BackupUiState.Error(BackupErrorMapper.mapError(e))
            }
        }
    }

    /**
     * Guarda la contraseña de la próxima exportación antes de abrir el explorador.
     *
     * @param password Contraseña de cifrado, o `null` para exportar sin cifrar.
     * @return `true` si la exportación queda preparada.
     */
    fun prepareExport(password: CharArray?): Boolean {
        if (isBusy()) {
            password?.fill('\u0000')
            return false
        }
        return backupCoordinator.prepareExport(password)
    }

    /**
     * Exporta la copia al documento indicado usando la contraseña preparada.
     *
     * @param uri Documento de destino.
     */
    fun exportBackup(uri: Uri) {
        if (isBusy()) return
        viewModelScope.launch {
            _backupState.value = BackupUiState.Working
            val result = backupCoordinator.export(uri)
            if (result.isSuccess) {
                _backupState.value = BackupUiState.Exported
            } else {
                val error = result.exceptionOrNull()!!
                _backupState.value = if (error is IllegalStateException) {
                    BackupUiState.Error(R.string.backup_error_export_restarted)
                } else {
                    BackupUiState.Error(BackupErrorMapper.mapError(error))
                }
            }
        }
    }

    /**
     * Descarta la exportación pendiente cuando el usuario cancela el explorador.
     */
    fun cancelPendingExport() {
        backupCoordinator.cancelPendingExport()
    }

    /**
     * Importa la copia seleccionada, reemplazando todos los datos actuales.
     *
     * @param uri Documento de origen.
     * @param password Contraseña de la copia, o `null` si no está cifrada.
     */
    fun importBackup(uri: Uri, password: CharArray?) {
        if (isBusy()) return
        viewModelScope.launch {
            _backupState.value = BackupUiState.Working
            val result = backupCoordinator.import(uri, password)
            if (result.isSuccess) {
                _backupState.value = BackupUiState.Imported
            } else {
                _backupState.value = BackupUiState.Error(
                    BackupErrorMapper.mapError(result.exceptionOrNull()!!)
                )
            }
        }
    }

    /**
     * Marca como consumido el estado actual para no repetir diálogos ni avisos.
     */
    fun consumeBackupState() {
        if (!isBusy()) {
            _backupState.value = BackupUiState.Idle
        }
    }

    /**
     * Comprueba manualmente si hay una actualización disponible.
     *
     * La comprobación automática se omite si ya se hizo en las últimas 24
     * horas; este método siempre consulta el manifiesto.
     */
    fun checkForUpdates() {
        if (_updateCheckState.value == UpdateCheckUiState.Checking) return

        viewModelScope.launch {
            _updateCheckState.value = UpdateCheckUiState.Checking
            _updateCheckState.value = try {
                val result = updateRepository.refresh()
                if (result.isSuccess) {
                    val info = result.getOrThrow()
                    val installed = updateRepository.installedAppInfo()
                    if (info.statusFor(installed.versionCode) is UpdateStatus.UpToDate) {
                        UpdateCheckUiState.UpToDate
                    } else {
                        // Una comprobación manual vuelve a mostrar el aviso aunque
                        // el usuario lo hubiera pospuesto antes.
                        updateRepository.clearDismissal()
                        UpdateCheckUiState.Available
                    }
                } else {
                    UpdateCheckUiState.Error
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                UpdateCheckUiState.Error
            }
        }
    }

    /**
     * Marca como consumido el resultado de la comprobación de actualizaciones.
     */
    fun consumeUpdateCheckState() {
        if (_updateCheckState.value != UpdateCheckUiState.Checking) {
            _updateCheckState.value = UpdateCheckUiState.Idle
        }
    }

    override fun onCleared() {
        backupCoordinator.clearPendingExport()
        super.onCleared()
    }

    private fun isBusy(): Boolean =
        _backupState.value is BackupUiState.Working ||
            _backupState.value is BackupUiState.Inspecting
}
