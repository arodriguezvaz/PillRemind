package com.andres.pillremind.ui.screens.profile

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.BloodType
import com.andres.pillremind.domain.model.Sex
import com.andres.pillremind.ui.components.AppFormActions
import com.andres.pillremind.ui.screens.main.TopBarAction
import com.andres.pillremind.ui.screens.main.TopBarState
import java.io.File
import java.time.LocalDate

/**
 * Representa los distintos modos de uso de la pantalla de perfil.
 *
 * Permite definir si la pantalla se usa para crear, visualizar o editar un perfil.
 */
sealed class ProfileMode {
    object Create : ProfileMode()
    object View : ProfileMode()
    object Edit : ProfileMode()
}

/**
 * Pantalla de gestión de perfil de usuario.
 *
 * Permite crear, visualizar y editar un perfil según el modo activo.
 * Gestiona la imagen del perfil, los datos personales, la información médica
 * y el número de tarjeta sanitaria.
 *
 * @param modifier Modificador opcional para la pantalla.
 * @param onSaveClicked Callback ejecutado al guardar cambios.
 * @param profileMode Modo inicial de la pantalla (crear, ver o editar).
 * @param onDeletedClicked Callback ejecutado tras eliminar el perfil.
 * @param onStatisticsClick Callback ejecutado al abrir las estadísticas.
 * @param onImportMedicationsClick Callback ejecutado al abrir la importación desde PDF.
 * @param onArchivedMedicationsClick Callback ejecutado al abrir los medicamentos archivados.
 * @param onHistoryClick Callback ejecutado al abrir el historial de tomas.
 * @param onTopBarChange Callback para modificar la TopBar.
 * @param profileViewModel ViewModel encargado de la lógica del perfil.
 * @param profileReportViewModel ViewModel encargado de exportar el informe de adherencia.
 */
@Composable
fun ProfileScreen(
    modifier: Modifier = Modifier,
    onSaveClicked: () -> Unit = {},
    profileMode: ProfileMode = ProfileMode.Create,
    onDeletedClicked: () -> Unit = {},
    onStatisticsClick: () -> Unit = {},
    onImportMedicationsClick: () -> Unit = {},
    onArchivedMedicationsClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {},
    onTopBarChange: (TopBarState?) -> Unit = {},
    profileViewModel: ProfileViewModel = hiltViewModel(),
    profileReportViewModel: ProfileReportViewModel = hiltViewModel()
) {
    val name = rememberSaveable { mutableStateOf("") }
    val birthDate = rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val sex = rememberSaveable { mutableStateOf<Sex?>(null) }
    val bloodType = rememberSaveable { mutableStateOf<BloodType?>(null) }
    val allergies = rememberSaveable { mutableStateOf("") }
    val medicalNotes = rememberSaveable { mutableStateOf("") }
    val healthCardNumber = rememberSaveable { mutableStateOf("") }

    val perfil by profileViewModel.profile.collectAsStateWithLifecycle()
    val isSaving by profileViewModel.isSaving.collectAsStateWithLifecycle()
    val errorMessageRes by profileViewModel.errorMessageRes.collectAsStateWithLifecycle()
    var selectedPhotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var currentImagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var newPhotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var showDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showReportDialog by rememberSaveable { mutableStateOf(false) }
    var formInitialized by rememberSaveable { mutableStateOf(false) }

    val reportPeriod by profileReportViewModel.period.collectAsStateWithLifecycle()
    val reportExportState by profileReportViewModel.exportState.collectAsStateWithLifecycle()
    val reportLabels = adherencePdfLabels()
    val snackbarHostState = remember { SnackbarHostState() }
    val reportSuccessMessage = stringResource(R.string.profile_report_export_success)
    val reportErrorMessage = stringResource(R.string.profile_report_export_error)
    val profileErrorMessage = errorMessageRes?.let { stringResource(it) }

    val reportExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            profileReportViewModel.exportPdf(uri, reportLabels)
        }
    }

    DisposableEffect(Unit) {
        onDispose { onTopBarChange(null) }
    }

    LaunchedEffect(errorMessageRes, profileErrorMessage) {
        if (errorMessageRes != null && profileErrorMessage != null) {
            snackbarHostState.showSnackbar(profileErrorMessage)
            profileViewModel.consumeError()
        }
    }

    LaunchedEffect(reportExportState) {
        when (reportExportState) {
            ProfileReportExportState.Exported -> {
                snackbarHostState.showSnackbar(reportSuccessMessage)
                profileReportViewModel.consumeExportState()
            }

            ProfileReportExportState.Error -> {
                snackbarHostState.showSnackbar(reportErrorMessage)
                profileReportViewModel.consumeExportState()
            }

            else -> Unit
        }
    }
    val modeSaver = Saver<ProfileMode, String>(
        save = { mode ->
            when (mode) {
                ProfileMode.Create -> "create"
                ProfileMode.View -> "view"
                ProfileMode.Edit -> "edit"
            }
        },
        restore = { value ->
            when (value) {
                "create" -> ProfileMode.Create
                "view" -> ProfileMode.View
                else -> ProfileMode.Edit
            }
        }
    )
    var currentMode by rememberSaveable(stateSaver = modeSaver) {
        mutableStateOf(profileMode)
    }

    val topBarTitle = when (currentMode) {
        ProfileMode.Create -> stringResource(R.string.profile_create_title)
        ProfileMode.View -> stringResource(R.string.profile_view_title)
        ProfileMode.Edit -> stringResource(R.string.profile_edit_title)
    }
    val backContentDescription = stringResource(R.string.common_back)
    val backIcon = ImageVector.vectorResource(R.drawable.ic_arrow_back)

    fun resetFormFromProfile() {
        perfil?.let {
            name.value = it.name
            selectedPhotoUri = it.urlImagen?.let { path -> Uri.fromFile(File(path)) }
            currentImagePath = it.urlImagen
            newPhotoUri = null
            birthDate.value = it.birthDate
            sex.value = it.sex
            bloodType.value = it.bloodType
            allergies.value = it.allergies.orEmpty()
            medicalNotes.value = it.medicalNotes.orEmpty()
            healthCardNumber.value = it.healthCardNumber.orEmpty()
        }
    }

    LaunchedEffect(currentMode, topBarTitle) {
        onTopBarChange(
            TopBarState(
                title = topBarTitle,
                navigationAction = if (currentMode == ProfileMode.Edit) {
                    TopBarAction(
                        icon = backIcon,
                        contentDescription = backContentDescription,
                        onClick = {
                            resetFormFromProfile()
                            currentMode = ProfileMode.View
                        }
                    )
                } else {
                    null
                }
            )
        )
    }

    BackHandler(enabled = currentMode == ProfileMode.Edit) {
        resetFormFromProfile()
        currentMode = ProfileMode.View
    }

    LaunchedEffect(perfil) {
        if (!formInitialized && (perfil != null || profileMode == ProfileMode.Create)) {
            perfil?.let {
                name.value = it.name
                selectedPhotoUri = it.urlImagen?.let { path -> Uri.fromFile(File(path)) }
                currentImagePath = it.urlImagen
                birthDate.value = it.birthDate
                sex.value = it.sex
                bloodType.value = it.bloodType
                allergies.value = it.allergies.orEmpty()
                medicalNotes.value = it.medicalNotes.orEmpty()
                healthCardNumber.value = it.healthCardNumber.orEmpty()
            }
            formInitialized = true
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (currentMode) {
            ProfileMode.Create -> {
                ProfileForm(
                    modifier = Modifier.fillMaxSize(),
                    name = name.value,
                    onNameChange = { name.value = it },
                    photoUri = selectedPhotoUri,
                    onPhotoSelected = { selectedPhotoUri = it },
                    birthDate = birthDate.value,
                    onBirthDateChange = { birthDate.value = it },
                    sex = sex.value,
                    onSexChange = { sex.value = it },
                    bloodType = bloodType.value,
                    onBloodTypeChange = { bloodType.value = it },
                    allergies = allergies.value,
                    onAllergiesChange = { allergies.value = it },
                    medicalNotes = medicalNotes.value,
                    onMedicalNotesChange = { medicalNotes.value = it },
                    healthCardNumber = healthCardNumber.value,
                    onHealthCardNumberChange = { healthCardNumber.value = it },
                    footer = {
                        AppFormActions(
                            primaryText = stringResource(R.string.guardar),
                            onPrimaryClick = {
                                profileViewModel.addProfile(
                                    nombre = name.value,
                                    photoUri = selectedPhotoUri,
                                    birthDate = birthDate.value,
                                    sex = sex.value,
                                    bloodType = bloodType.value,
                                    allergies = allergies.value,
                                    medicalNotes = medicalNotes.value,
                                    healthCardNumber = healthCardNumber.value,
                                    onSaved = onSaveClicked
                                )
                            },
                            primaryEnabled = name.value.isNotBlank() && !isSaving,
                            primaryLoading = isSaving,
                        )
                    }
                )
            }

            ProfileMode.Edit -> {
                ProfileForm(
                    modifier = Modifier.fillMaxSize(),
                    name = name.value,
                    onNameChange = { name.value = it },
                    photoUri = newPhotoUri ?: currentImagePath?.let { Uri.fromFile(File(it)) },
                    onPhotoSelected = { newPhotoUri = it },
                    birthDate = birthDate.value,
                    onBirthDateChange = { birthDate.value = it },
                    sex = sex.value,
                    onSexChange = { sex.value = it },
                    bloodType = bloodType.value,
                    onBloodTypeChange = { bloodType.value = it },
                    allergies = allergies.value,
                    onAllergiesChange = { allergies.value = it },
                    medicalNotes = medicalNotes.value,
                    onMedicalNotesChange = { medicalNotes.value = it },
                    healthCardNumber = healthCardNumber.value,
                    onHealthCardNumberChange = { healthCardNumber.value = it },
                    footer = {
                        AppFormActions(
                            primaryText = stringResource(R.string.guardar),
                            onPrimaryClick = {
                                profileViewModel.updateProfile(
                                    nombre = name.value,
                                    newPhotoUri = newPhotoUri,
                                    currentImagePath = currentImagePath,
                                    birthDate = birthDate.value,
                                    sex = sex.value,
                                    bloodType = bloodType.value,
                                    allergies = allergies.value,
                                    medicalNotes = medicalNotes.value,
                                    healthCardNumber = healthCardNumber.value,
                                    onSaved = { savedImagePath ->
                                        selectedPhotoUri = savedImagePath?.let { Uri.fromFile(File(it)) }
                                        currentImagePath = savedImagePath
                                        newPhotoUri = null
                                        onSaveClicked()
                                        currentMode = ProfileMode.View
                                    }
                                )
                            },
                            primaryEnabled = name.value.isNotBlank() && !isSaving,
                            primaryLoading = isSaving,
                        )
                    }
                )
            }

            ProfileMode.View -> {
                ProfileViewContent(
                    modifier = Modifier.fillMaxSize(),
                    name = perfil?.name.orEmpty(),
                    photoUri = perfil?.urlImagen?.let { Uri.fromFile(File(it)) },
                    birthDate = perfil?.birthDate,
                    sex = perfil?.sex,
                    bloodType = perfil?.bloodType,
                    allergies = perfil?.allergies.orEmpty(),
                    medicalNotes = perfil?.medicalNotes.orEmpty(),
                    healthCardNumber = perfil?.healthCardNumber.orEmpty(),
                    onEditClick = {
                        resetFormFromProfile()
                        currentMode = ProfileMode.Edit
                    },
                    onDeleteClick = { perfil?.let { showDeleteDialog = true } },
                    onStatisticsClick = onStatisticsClick,
                    onImportMedicationsClick = onImportMedicationsClick,
                    onArchivedMedicationsClick = onArchivedMedicationsClick,
                    onHistoryClick = onHistoryClick,
                    onExportReportClick = { showReportDialog = true },
                    actionsEnabled = !isSaving,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.profile_delete_title)) },
            text = { Text(stringResource(R.string.profile_delete_message)) },
            confirmButton = {
                TextButton(
                    enabled = !isSaving,
                    onClick = {
                        showDeleteDialog = false
                        perfil?.let {
                            profileViewModel.deleteProfile(it) {
                                onDeletedClicked()
                            }
                        }
                    },
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    )
                ) { Text(stringResource(R.string.eliminar)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showReportDialog) {
        ProfileReportPeriodDialog(
            period = reportPeriod,
            onPeriodSelected = profileReportViewModel::selectPeriod,
            onDismiss = { showReportDialog = false },
            onConfirm = {
                showReportDialog = false
                reportExportLauncher.launch(profileReportViewModel.suggestedExportFileName())
            }
        )
    }
}
