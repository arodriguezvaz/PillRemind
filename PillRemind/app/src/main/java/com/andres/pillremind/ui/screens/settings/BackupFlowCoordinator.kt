package com.andres.pillremind.ui.screens.settings

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import com.andres.pillremind.data.backup.BackupFileStore
import com.andres.pillremind.domain.repository.BackupRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Orquesta el flujo de copia de seguridad: inspección del archivo elegido,
 * exportación con contraseña preparada y importación.
 *
 * Gestiona la contraseña pendiente solo en memoria y los flags de exportación
 * en [SavedStateHandle] para poder cancelar la operación si el proceso muere
 * mientras el explorador de archivos está abierto.
 */
class BackupFlowCoordinator @Inject constructor(
    private val backupRepository: BackupRepository,
    private val backupFileStore: BackupFileStore,
    private val savedStateHandle: SavedStateHandle
) {

    private var pendingExportPassword: CharArray? = null

    /**
     * Comprueba si la copia seleccionada está cifrada.
     *
     * @return `true` si requiere contraseña, o lanza la excepción original.
     */
    suspend fun inspect(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        backupFileStore.openInput(uri).use { input ->
            backupRepository.isEncrypted(input)
        }
    }

    /**
     * Guarda la contraseña de la próxima exportación antes de abrir el explorador.
     *
     * @return `true` si la exportación queda preparada.
     */
    fun prepareExport(password: CharArray?): Boolean {
        clearPendingExport()
        pendingExportPassword = password
        savedStateHandle[KEY_PENDING_EXPORT] = true
        savedStateHandle[KEY_PENDING_EXPORT_ENCRYPTED] = password != null
        return true
    }

    /**
     * Exporta la copia al documento indicado usando la contraseña preparada.
     *
     * Si la copia debía ir cifrada y la contraseña ya no está en memoria, la
     * exportación se cancela y se borra el archivo recién creado.
     *
     * @return `true` si la exportación terminó bien.
     */
    suspend fun export(uri: Uri): Result<Unit> {
        val prepared = savedStateHandle.get<Boolean>(KEY_PENDING_EXPORT) == true
        val encrypted = savedStateHandle.get<Boolean>(KEY_PENDING_EXPORT_ENCRYPTED) == true
        val password = pendingExportPassword

        if (!prepared || (encrypted && password == null)) {
            clearPendingExport()
            withContext(Dispatchers.IO) { backupFileStore.delete(uri) }
            return Result.failure(IllegalStateException("Export restarted"))
        }

        return try {
            withContext(Dispatchers.IO) {
                backupFileStore.openOutput(uri).use { output ->
                    backupRepository.exportTo(output, password)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            withContext(NonCancellable + Dispatchers.IO) {
                backupFileStore.delete(uri)
            }
            throw e
        } catch (e: Exception) {
            withContext(Dispatchers.IO) {
                backupFileStore.delete(uri)
            }
            Result.failure(e)
        } finally {
            clearPendingExport()
        }
    }

    /**
     * Importa la copia seleccionada, reemplazando todos los datos actuales.
     */
    suspend fun import(uri: Uri, password: CharArray?): Result<Unit> =
        try {
            withContext(Dispatchers.IO) {
                backupFileStore.openInput(uri).use { input ->
                    backupRepository.importFrom(input, password)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            password?.fill('\u0000')
        }

    /**
     * Descarta la exportación pendiente cuando el usuario cancela el explorador.
     */
    fun cancelPendingExport() {
        clearPendingExport()
    }

    /**
     * Borra la contraseña pendiente y los flags de exportación.
     */
    fun clearPendingExport() {
        pendingExportPassword?.fill('\u0000')
        pendingExportPassword = null
        savedStateHandle.remove<Boolean>(KEY_PENDING_EXPORT)
        savedStateHandle.remove<Boolean>(KEY_PENDING_EXPORT_ENCRYPTED)
    }

    internal companion object {
        /** Indica que hay una exportación esperando a que el usuario elija el archivo. */
        const val KEY_PENDING_EXPORT = "pending_export"

        /** Indica que la exportación pendiente debe cifrarse con contraseña. */
        const val KEY_PENDING_EXPORT_ENCRYPTED = "pending_export_encrypted"
    }
}
