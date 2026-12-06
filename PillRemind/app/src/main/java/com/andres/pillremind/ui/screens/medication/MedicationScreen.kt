package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.ui.components.AppFormActions
import com.andres.pillremind.ui.components.DoseUnitSaver
import com.andres.pillremind.ui.components.doseUnitOptions
import com.andres.pillremind.ui.components.isUsable
import com.andres.pillremind.ui.screens.main.TopBarAction
import com.andres.pillremind.ui.screens.main.TopBarState
import com.andres.pillremind.ui.theme.AppSpacing
import java.io.File
import java.time.LocalDate

/**
 * Modos en los que puede estar la pantalla de medicamento.
 * - `Create`: crear nueva medicación.
 * - `View`: ver detalles.
 * - `Edit`: editar existente.
 * - `Archived`: consultar un medicamento archivado.
 */
sealed class MedicationMode {
    object Create : MedicationMode()
    object View : MedicationMode()
    object Edit : MedicationMode()
    object Archived : MedicationMode()
}

/**
 * Pantalla para crear, ver o editar una medicación.
 *
 * @param modifier Modificador opcional para la pantalla.
 * @param onSaveClicked Callback llamado tras guardar la medicación.
 * @param medicationMode Modo inicial de la pantalla (por defecto `Create`).
 * @param onArchivedClicked Callback llamado tras archivar la medicación.
 * @param onUnarchivedClicked Callback llamado tras desarchivar la medicación.
 * @param onDeletedPermanentlyClicked Callback llamado tras eliminar
 * definitivamente la medicación.
 * @param onStatisticsClick Callback ejecutado al abrir las estadísticas del
 * medicamento.
 * @param onHistoryClick Callback ejecutado al abrir el historial del medicamento.
 */
@Composable
fun MedicationScreen(
    modifier: Modifier = Modifier,
    onSaveClicked: () -> Unit = {},
    medicationMode: MedicationMode = MedicationMode.Create,
    onArchivedClicked: () -> Unit = {},
    onUnarchivedClicked: () -> Unit = {},
    onDeletedPermanentlyClicked: () -> Unit = {},
    onStatisticsClick: () -> Unit = {},
    onHistoryClick: () -> Unit = {},
    onTopBarChange: (TopBarState?) -> Unit = {},
    medicationViewModel: MedicationViewModel = hiltViewModel(),
    medicationScanViewModel: MedicationScanViewModel = hiltViewModel()
) {
    val medication by medicationViewModel.medication.collectAsStateWithLifecycle()
    val medicationSchedules by medicationViewModel.schedules.collectAsStateWithLifecycle()
    val nextIntake by medicationViewModel.nextIntake.collectAsStateWithLifecycle()
    val isSaving by medicationViewModel.isSaving.collectAsStateWithLifecycle()
    val errorMessageRes by medicationViewModel.errorMessageRes.collectAsStateWithLifecycle()
    val scanState by medicationScanViewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val errorMessage = errorMessageRes?.let { stringResource(it) }
    var showScanFlow by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(errorMessageRes, errorMessage) {
        if (errorMessageRes != null && errorMessage != null) {
            snackbarHostState.showSnackbar(errorMessage)
            medicationViewModel.consumeError()
        }
    }

    DisposableEffect(Unit) {
        onDispose { onTopBarChange(null) }
    }

    // Variables con estado mutable para los campos del formulario
    val name = rememberSaveable { mutableStateOf("") }
    var selectedPhotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var currentImagePath by rememberSaveable { mutableStateOf<String?>(null) }
    var newPhotoUri by rememberSaveable { mutableStateOf<Uri?>(null) }

    val dose = rememberSaveable { mutableStateOf("") }
    val unit = rememberSaveable(stateSaver = DoseUnitSaver) {
        mutableStateOf<DoseUnit?>(null)
    }

    val startDate = rememberSaveable { mutableStateOf<LocalDate?>(null) }
    val isChronicTreatment = rememberSaveable { mutableStateOf(false) }
    val endDate = rememberSaveable { mutableStateOf<LocalDate?>(null) }

    val scheduleForm = rememberSaveable(saver = ScheduleFormStateSaver) { ScheduleFormState() }
    var scheduleInitialized by rememberSaveable { mutableStateOf(false) }
    var formInitialized by rememberSaveable { mutableStateOf(false) }

    fun resetFormFromEntity() {
        medication?.let {
            name.value = it.name
            selectedPhotoUri = it.imageUrl?.let { path -> Uri.fromFile(File(path)) }
            currentImagePath = it.imageUrl
            newPhotoUri = null
            dose.value = it.dose.toString()
            unit.value = it.unit
            startDate.value = it.startDate
            endDate.value = it.endDate
            isChronicTreatment.value = it.isChronic
        }
        if (medicationSchedules.isNotEmpty()) {
            scheduleForm.loadFrom(medicationSchedules)
        }
    }

    LaunchedEffect(medicationSchedules) {
        if (!scheduleInitialized && medicationSchedules.isNotEmpty()) {
            scheduleForm.loadFrom(medicationSchedules)
            scheduleInitialized = true
        }
    }

    // Si medication no es null actualiza las variables con los valores de medication
    LaunchedEffect(medication) {
        if (!formInitialized && (medication != null || medicationMode == MedicationMode.Create)) {
            medication?.let {
                name.value = it.name
                selectedPhotoUri = it.imageUrl?.let { path -> Uri.fromFile(File(path)) }
                currentImagePath = it.imageUrl
                dose.value = it.dose.toString()
                unit.value = it.unit
                startDate.value = it.startDate
                endDate.value = it.endDate
                isChronicTreatment.value = it.isChronic
            }
            formInitialized = true
        }
    }

    val modeSaver = Saver<MedicationMode, String>(
        save = { mode ->
            when (mode) {
                MedicationMode.Create -> "create"
                MedicationMode.View -> "view"
                MedicationMode.Edit -> "edit"
                MedicationMode.Archived -> "archived"
            }
        },
        restore = { value ->
            when (value) {
                "create" -> MedicationMode.Create
                "view" -> MedicationMode.View
                "edit" -> MedicationMode.Edit
                else -> MedicationMode.Archived
            }
        }
    )
    // Variable que especifica el modo en el que está la screen
    var currentMode by rememberSaveable(stateSaver = modeSaver) {
        mutableStateOf(medicationMode)
    }

    // Variable que si es true muestra el diálogo de eliminación
    var showArchiveDialog by rememberSaveable {
        mutableStateOf(false)
    }

    // Variable que si es true muestra el diálogo de borrado definitivo
    var showPermanentDeleteDialog by rememberSaveable {
        mutableStateOf(false)
    }

    // Si cambia el modo actualiza el título en la topbar de MainScreen
    val topBarTitle = when (currentMode) {
        MedicationMode.Create -> stringResource(R.string.medication_add_title)
        MedicationMode.View -> stringResource(R.string.medication_view_title)
        MedicationMode.Edit -> stringResource(R.string.medication_edit_title)
        MedicationMode.Archived -> stringResource(R.string.medication_archived_title)
    }
    val backContentDescription = stringResource(R.string.common_back)
    val backIcon = ImageVector.vectorResource(R.drawable.ic_arrow_back)
    LaunchedEffect(currentMode, topBarTitle) {
        onTopBarChange(
            TopBarState(
                title = topBarTitle,
                navigationAction = if (currentMode == MedicationMode.Edit) {
                    TopBarAction(
                        icon = backIcon,
                        contentDescription = backContentDescription,
                        onClick = {
                            resetFormFromEntity()
                            currentMode = MedicationMode.View
                        }
                    )
                } else {
                    null
                }
            )
        )
    }
    // Si está en la vista de editar y se pulsa el botón de back se vuelve a la vista de ver
    BackHandler(enabled = currentMode == MedicationMode.Edit) {
        resetFormFromEntity()
        currentMode = MedicationMode.View
    }

    val scrollState = rememberScrollState()
    val parsedDose = parseDoseInput(dose.value)
    val doseInvalid = dose.value.isNotBlank() && parsedDose == null
    val dateRangeInvalid = !isDateRangeValid(startDate.value, endDate.value)
    val isFormValid = name.value.isNotBlank() &&
        parsedDose != null &&
        unit.value.isUsable() &&
        startDate.value != null &&
        !dateRangeInvalid &&
        scheduleForm.isValid() &&
        (isChronicTreatment.value || endDate.value != null)

    Box(modifier = modifier.fillMaxSize()) {
        when (currentMode) {
            MedicationMode.Create -> {
                MedicationFormContent(
                    scrollState = scrollState,
                    photoUri = selectedPhotoUri,
                    onPhotoSelected = { selectedPhotoUri = it },
                    name = name.value,
                    onNameChange = { name.value = it },
                    dose = dose.value,
                    onDoseChange = { dose.value = it },
                    doseInvalid = doseInvalid,
                    unit = unit.value,
                    unitOptions = doseUnitOptions(unit.value),
                    onUnitSelected = { unit.value = it },
                    isChronicTreatment = isChronicTreatment.value,
                    onChronicTreatmentChange = {
                        isChronicTreatment.value = it
                        if (it) endDate.value = null
                    },
                    startDate = startDate.value,
                    onStartDateSelected = { startDate.value = it },
                    endDate = endDate.value,
                    onEndDateSelected = { endDate.value = it },
                    dateRangeInvalid = dateRangeInvalid,
                    scheduleForm = scheduleForm,
                    scanCta = {
                        ScanCtaCard(
                            onClick = {
                                medicationScanViewModel.reset()
                                showScanFlow = true
                            },
                            modifier = Modifier.padding(bottom = AppSpacing.xl)
                        )
                    },
                    actions = {
                        AppFormActions(
                            primaryText = stringResource(R.string.guardar),
                            onPrimaryClick = {
                                val doseValue = parsedDose
                                val formStartDate = startDate.value
                                val formUnit = unit.value
                                if (doseValue != null && formStartDate != null && formUnit != null) {
                                    medicationViewModel.addMedication(
                                        nombre = name.value,
                                        photoUri = selectedPhotoUri,
                                        dose = doseValue,
                                        unit = formUnit,
                                        startDate = formStartDate,
                                        endDate = endDate.value,
                                        scheduleRules = scheduleForm.rules(),
                                        times = scheduleForm.times,
                                        isChronic = isChronicTreatment.value,
                                        onSaved = onSaveClicked
                                    )
                                }
                            },
                            primaryEnabled = isFormValid && !isSaving,
                            primaryLoading = isSaving,
                        )
                    }
                )

                if (showScanFlow) {
                    MedicationScanFlow(
                        state = scanState,
                        onDismiss = {
                            showScanFlow = false
                            medicationScanViewModel.reset()
                        },
                        onBoxPhoto = medicationScanViewModel::onBoxPhoto,
                        onCodePhoto = medicationScanViewModel::onCodePhoto,
                        onManualCnChange = medicationScanViewModel::onManualCnChange,
                        onAnalyze = medicationScanViewModel::analyze,
                        onBackToPhotos = medicationScanViewModel::backToPhotos,
                        onGrantConsent = medicationScanViewModel::grantConsent,
                        onDeclineConsent = medicationScanViewModel::declineConsent,
                        onApply = { draft, photo ->
                            name.value = draft.name
                            dose.value = draft.doseText
                            unit.value = draft.unit
                            if (startDate.value == null) startDate.value = LocalDate.now()
                            if (photo != null) selectedPhotoUri = photo
                            showScanFlow = false
                            medicationScanViewModel.reset()
                        }
                    )
                }
            }

            MedicationMode.Edit -> {
                MedicationFormContent(
                    scrollState = scrollState,
                    photoUri = newPhotoUri ?: currentImagePath?.let { Uri.fromFile(File(it)) },
                    onPhotoSelected = { newPhotoUri = it },
                    name = name.value,
                    onNameChange = { name.value = it },
                    dose = dose.value,
                    onDoseChange = { dose.value = it },
                    doseInvalid = doseInvalid,
                    unit = unit.value,
                    unitOptions = doseUnitOptions(unit.value),
                    onUnitSelected = { unit.value = it },
                    isChronicTreatment = isChronicTreatment.value,
                    onChronicTreatmentChange = {
                        isChronicTreatment.value = it
                        if (it) endDate.value = null
                    },
                    startDate = startDate.value,
                    onStartDateSelected = { startDate.value = it },
                    endDate = endDate.value,
                    onEndDateSelected = { endDate.value = it },
                    dateRangeInvalid = dateRangeInvalid,
                    scheduleForm = scheduleForm,
                    actions = {
                        AppFormActions(
                            primaryText = stringResource(R.string.guardar),
                            onPrimaryClick = {
                                val doseValue = parsedDose
                                val formStartDate = startDate.value
                                val formUnit = unit.value
                                if (doseValue != null && formStartDate != null && formUnit != null) {
                                    medicationViewModel.updateMedication(
                                        name = name.value,
                                        newPhotoUri = newPhotoUri,
                                        currentImagePath = currentImagePath,
                                        dose = doseValue,
                                        unit = formUnit,
                                        startDate = formStartDate,
                                        endDate = endDate.value,
                                        scheduleRules = scheduleForm.rules(),
                                        times = scheduleForm.times,
                                        isChronic = isChronicTreatment.value,
                                        onSaved = { savedImagePath ->
                                            selectedPhotoUri = savedImagePath?.let { Uri.fromFile(File(it)) }
                                            currentImagePath = savedImagePath
                                            newPhotoUri = null
                                            currentMode = MedicationMode.View
                                            onSaveClicked()
                                        }
                                    )
                                }
                            },
                            primaryEnabled = isFormValid && !isSaving,
                            primaryLoading = isSaving,
                            secondaryIcon = ImageVector.vectorResource(R.drawable.ic_archive),
                            secondaryContentDescription = stringResource(R.string.medication_archive),
                            secondaryEnabled = !isSaving,
                            onSecondaryClick = { showArchiveDialog = true },
                        )
                    }
                )
            }

            MedicationMode.View -> {
                val readOnlyScheduleForm = remember(medicationSchedules) {
                    ScheduleFormState().apply { loadFrom(medicationSchedules) }
                }
                val readOnlyTimes = remember(medicationSchedules) {
                    medicationSchedules.map { it.time }.distinct().sorted()
                }
                MedicationViewContent(
                    modifier = Modifier.fillMaxSize(),
                    name = medication?.name.orEmpty(),
                    photoUri = medication?.imageUrl?.let { Uri.fromFile(File(it)) },
                    dose = medication?.dose?.toString().orEmpty(),
                    unit = medication?.unit,
                    startDate = medication?.startDate,
                    endDate = medication?.endDate,
                    periodicitySummary = scheduleSummary(readOnlyScheduleForm),
                    times = readOnlyTimes,
                    nextIntake = nextIntake,
                    onEditClick = {
                        resetFormFromEntity()
                        currentMode = MedicationMode.Edit
                    },
                    onArchiveClick = { showArchiveDialog = true },
                    onStatisticsClick = onStatisticsClick,
                    onHistoryClick = onHistoryClick,
                    actionsEnabled = !isSaving,
                )
            }

            MedicationMode.Archived -> {
                val readOnlyScheduleForm = remember(medicationSchedules) {
                    ScheduleFormState().apply { loadFrom(medicationSchedules) }
                }
                val readOnlyTimes = remember(medicationSchedules) {
                    medicationSchedules.map { it.time }.distinct().sorted()
                }
                MedicationArchivedContent(
                    modifier = Modifier.fillMaxSize(),
                    name = medication?.name.orEmpty(),
                    photoUri = medication?.imageUrl?.let { Uri.fromFile(File(it)) },
                    dose = medication?.dose?.toString().orEmpty(),
                    unit = medication?.unit,
                    startDate = medication?.startDate,
                    endDate = medication?.endDate,
                    archivedAt = medication?.deletedAt,
                    periodicitySummary = scheduleSummary(readOnlyScheduleForm),
                    times = readOnlyTimes,
                    showSchedule = medicationSchedules.isNotEmpty(),
                    onUnarchiveClick = {
                        medication?.let { med ->
                            medicationViewModel.restoreMedication(med) {
                                onUnarchivedClicked()
                            }
                        }
                    },
                    onDeletePermanentlyClick = { showPermanentDeleteDialog = true },
                    onStatisticsClick = onStatisticsClick,
                    isSaving = isSaving,
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }

    if (showArchiveDialog) {
        MedicationArchiveDialog(
            enabled = !isSaving,
            onConfirm = {
                showArchiveDialog = false
                medication?.let {
                    medicationViewModel.archiveMedication(it) {
                        onArchivedClicked()
                    }
                }
            },
            onDismiss = { showArchiveDialog = false }
        )
    }

    if (showPermanentDeleteDialog) {
        MedicationPermanentDeleteDialog(
            enabled = !isSaving,
            onConfirm = {
                showPermanentDeleteDialog = false
                medication?.let {
                    medicationViewModel.deleteMedicationPermanently(it) {
                        onDeletedPermanentlyClicked()
                    }
                }
            },
            onDismiss = { showPermanentDeleteDialog = false }
        )
    }
}
