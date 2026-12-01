package com.andres.pillremind.ui.screens.profile

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andres.pillremind.R
import com.andres.pillremind.data.local.session.SessionManager
import com.andres.pillremind.data.utils.ImageStore
import com.andres.pillremind.domain.model.BloodType
import com.andres.pillremind.domain.model.Profile
import com.andres.pillremind.domain.model.Sex
import com.andres.pillremind.domain.repository.IntakeRepository
import com.andres.pillremind.domain.repository.MedicationRepository
import com.andres.pillremind.domain.repository.ProfileRepository
import com.andres.pillremind.notifications.IntakeNotifications
import com.andres.pillremind.notifications.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * ViewModel para la gestión de perfiles.
 *
 * Permite crear, actualizar, eliminar y observar el perfil activo usando
 * [ProfileRepository] y [SessionManager].
 *
 * @property profileRepository Repositorio de perfiles.
 * @property medicationRepository Repositorio de medicamentos, usado para limpiar sus fotos al borrar el perfil.
 * @property sessionManager Gestor de sesión con el perfil activo.
 * @property reminderScheduler Coordinador de alarmas de recordatorio.
 * @property intakeRepository Repositorio de tomas, usado para localizar sus notificaciones.
 * @property intakeNotifications Cancela las notificaciones de las tomas del perfil.
 * @property imageStore Almacén de imágenes locales fuera del hilo principal.
 */
@HiltViewModel
class ProfileViewModel @Inject constructor(
    private val profileRepository: ProfileRepository,
    private val medicationRepository: MedicationRepository,
    private val sessionManager: SessionManager,
    private val reminderScheduler: ReminderScheduler,
    private val intakeRepository: IntakeRepository,
    private val intakeNotifications: IntakeNotifications,
    private val imageStore: ImageStore,
) : ViewModel() {

    /**
     * Flujo con el ID del usuario activo.
     */
    val activeUserId: Flow<Int?> = sessionManager.activeUserId

    private val _isSaving = MutableStateFlow(false)

    /** Indica si hay una operación de guardado o borrado en curso. */
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _errorMessageRes = MutableStateFlow<Int?>(null)

    /** Recurso de error pendiente de mostrar en la interfaz. */
    val errorMessageRes: StateFlow<Int?> = _errorMessageRes.asStateFlow()

    /** Marca el error actual como mostrado. */
    fun consumeError() {
        _errorMessageRes.value = null
    }

    /**
     * Agrega un nuevo perfil usando el repositorio.
     *
     * @param nombre Nombre del perfil.
     * @param photoUri URI opcional de la imagen del perfil.
     * @param birthDate Fecha de nacimiento opcional.
     * @param sex Sexo declarado opcional.
     * @param bloodType Grupo sanguíneo opcional.
     * @param allergies Alergias conocidas opcionales.
     * @param medicalNotes Notas médicas opcionales.
     * @param healthCardNumber Número de tarjeta sanitaria opcional.
     * @param onSaved Callback ejecutado cuando el perfil ya está guardado.
     */
    fun addProfile(
        nombre: String,
        photoUri: Uri? = null,
        birthDate: LocalDate? = null,
        sex: Sex? = null,
        bloodType: BloodType? = null,
        allergies: String? = null,
        medicalNotes: String? = null,
        healthCardNumber: String? = null,
        onSaved: () -> Unit = {}
    ) {
        val trimmedNombre = nombre.trim()
        if (trimmedNombre.isEmpty()) return

        launchSaving {
            val userId = activeUserId.firstOrNull()
            if (userId == null) {
                _errorMessageRes.value = R.string.profile_error_save
                return@launchSaving
            }

            val imagePath = photoUri?.let {
                imageStore.copyToInternalStorage(it, prefix = "profile")
            }
            val saved = runSafe {
                profileRepository.insertProfile(
                    Profile(
                        usuarioId = userId,
                        name = trimmedNombre,
                        urlImagen = imagePath,
                        birthDate = birthDate,
                        sex = sex,
                        bloodType = bloodType,
                        allergies = allergies.normalizedOrNull(),
                        medicalNotes = medicalNotes.normalizedOrNull(),
                        healthCardNumber = healthCardNumber.normalizedOrNull()
                    )
                )
            }.onFailure {
                Log.e("PillDebug", "No se pudo guardar el perfil", it)
            }.isSuccess

            if (!saved) {
                imageStore.delete(imagePath)
                _errorMessageRes.value = R.string.profile_error_save
                return@launchSaving
            }

            onSaved()
        }
    }

    /**
     * Elimina un perfil, sus fotos asociadas (incluidas las de sus medicamentos)
     * y limpia la sesión activa si corresponde.
     *
     * @param profile Perfil que se desea eliminar.
     * @param onDeleted Callback ejecutado cuando el borrado se completa.
     */
    fun deleteProfile(profile: Profile, onDeleted: () -> Unit = {}) {
        launchSaving {
            // Guardar los IDs y las fotos de sus medicamentos antes del borrado en cascada.
            val intakeIds = runSafe {
                intakeRepository.getIntakeIdsByProfileId(profile.id)
            }.getOrDefault(emptyList())
            val medicationImagePaths = runSafe {
                medicationRepository.getAllMedications(profile.id)
                    .firstOrNull()
                    .orEmpty()
                    .mapNotNull { it.imageUrl }
            }.getOrDefault(emptyList())

            // Cancelar las alarmas antes de que Room borre las tomas en cascada.
            runSafe { reminderScheduler.cancelFutureForProfile(profile.id) }
                .onFailure {
                    Log.e(
                        "PillDebug",
                        "No se pudieron cancelar las alarmas del perfil ${profile.id}",
                        it
                    )
                }

            val deleted = runSafe {
                profileRepository.deleteProfile(profile)
            }.onFailure {
                Log.e("PillDebug", "No se pudo eliminar el perfil ${profile.id}", it)
            }.isSuccess

            if (!deleted) {
                _errorMessageRes.value = R.string.profile_error_delete
                return@launchSaving
            }

            imageStore.deleteAll(medicationImagePaths + profile.urlImagen)

            runSafe { intakeNotifications.cancelAll(intakeIds) }
                .onFailure { error ->
                    Log.w(
                        "PillDebug",
                        "No se pudieron cancelar las notificaciones del perfil ${profile.id}",
                        error
                    )
                }

            // Solo se limpia la sesión si el perfil borrado era el activo.
            if (sessionManager.activeProfileId.firstOrNull() == profile.id) {
                sessionManager.clearActiveProfile()
            }

            onDeleted()
        }
    }

    val profileId = sessionManager.activeProfileId

    /**
     * Actualiza un perfil existente.
     *
     * @param nombre Nombre actualizado del perfil.
     * @param newPhotoUri URI nueva del picker.
     * @param currentImagePath Ruta actual guardada en Room.
     * @param birthDate Fecha de nacimiento opcional.
     * @param sex Sexo declarado opcional.
     * @param bloodType Grupo sanguíneo opcional.
     * @param allergies Alergias conocidas opcionales.
     * @param medicalNotes Notas médicas opcionales.
     * @param healthCardNumber Número de tarjeta sanitaria opcional.
     * @param onSaved Callback ejecutado cuando el perfil ya está actualizado;
     *   recibe la ruta de la imagen resultante.
     */
    fun updateProfile(
        nombre: String,
        newPhotoUri: Uri? = null,
        currentImagePath: String? = null,
        birthDate: LocalDate? = null,
        sex: Sex? = null,
        bloodType: BloodType? = null,
        allergies: String? = null,
        medicalNotes: String? = null,
        healthCardNumber: String? = null,
        onSaved: (String?) -> Unit = {}
    ) {
        val trimmedNombre = nombre.trim()
        if (trimmedNombre.isBlank()) return

        launchSaving {
            val activeProfileId = profileId.firstOrNull() ?: return@launchSaving
            val currentProfile = runSafe {
                profileRepository.getProfileByIdOnce(activeProfileId)
            }.getOrElse {
                Log.e("PillDebug", "No se pudo leer el perfil $activeProfileId", it)
                _errorMessageRes.value = R.string.profile_error_save
                return@launchSaving
            } ?: return@launchSaving

            val previousImagePath = currentImagePath ?: currentProfile.urlImagen
            val copiedNewPath = newPhotoUri?.let {
                imageStore.copyToInternalStorage(it, prefix = "profile")
            }
            val imagePath = copiedNewPath ?: previousImagePath

            val saved = runSafe {
                profileRepository.updateProfile(
                    currentProfile.copy(
                        name = trimmedNombre,
                        urlImagen = imagePath,
                        birthDate = birthDate,
                        sex = sex,
                        bloodType = bloodType,
                        allergies = allergies.normalizedOrNull(),
                        medicalNotes = medicalNotes.normalizedOrNull(),
                        healthCardNumber = healthCardNumber.normalizedOrNull(),
                        updatedAt = LocalDateTime.now()
                    )
                )
            }.onFailure {
                Log.e("PillDebug", "No se pudo actualizar el perfil $activeProfileId", it)
            }.isSuccess

            if (!saved) {
                imageStore.delete(copiedNewPath)
                _errorMessageRes.value = R.string.profile_error_save
                return@launchSaving
            }

            if (copiedNewPath != null && previousImagePath != copiedNewPath) {
                imageStore.delete(previousImagePath)
            }
            onSaved(imagePath)
        }
    }

    /**
     * Flujo con el perfil activo observado desde la sesión.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val profile: StateFlow<Profile?> =
        sessionManager.activeProfileId
            .filterNotNull()
            .flatMapLatest { id ->
                profileRepository.getProfileById(id)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000),
                initialValue = null
            )

    private inline fun launchSaving(crossinline block: suspend () -> Unit) {
        if (!_isSaving.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                block()
            } finally {
                _isSaving.value = false
            }
        }
    }

    private suspend inline fun <T> runSafe(block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    /**
     * Normaliza un texto opcional: elimina espacios y convierte los vacíos en `null`.
     */
    private fun String?.normalizedOrNull(): String? =
        this?.trim()?.takeIf { it.isNotEmpty() }
}
