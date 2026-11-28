package com.andres.pillremind.ui.screens.importer

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andres.pillremind.R
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Pantalla de importación de medicamentos desde una hoja de medicación en PDF.
 *
 * @param onSaved Callback ejecutado al cerrar la pantalla después de guardar.
 * @param onOpenMedication Abre la ficha de un medicamento existente.
 * @param viewModel ViewModel de la importación.
 */
@Composable
fun MedicationImportScreen(
    onSaved: () -> Unit,
    onOpenMedication: (id: Int, archived: Boolean) -> Unit,
    viewModel: MedicationImportViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var editingKey by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingForceKey by rememberSaveable { mutableStateOf<String?>(null) }
    var showHelpSheet by rememberSaveable { mutableStateOf(false) }
    var showPrivacySheet by rememberSaveable { mutableStateOf(false) }

    val pdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.onPdfSelected(uri)
    }

    when (state.stage) {
        MedicationImportStage.PICK_FILE -> ImportPickFileContent(
            errorRes = state.errorRes,
            onPickFile = { pdfLauncher.launch(arrayOf(PDF_MIME_TYPE)) },
            onOpenHelp = { showHelpSheet = true },
            onOpenPrivacy = { showPrivacySheet = true }
        )

        MedicationImportStage.READING -> ImportReadingContent()

        MedicationImportStage.REVIEW -> ImportReviewContent(
            state = state,
            onStartDateChange = viewModel::onStartDateChange,
            onToggleItem = viewModel::onToggleItem,
            onEditItem = { editingKey = it.key },
            onDuplicateCheck = { pendingForceKey = it.key },
            onOpenMedication = onOpenMedication,
            onSave = viewModel::save
        )

        MedicationImportStage.SAVED -> ImportSavedContent(
            count = state.savedCount,
            onClose = onSaved
        )
    }

    if (showHelpSheet) {
        MedicationImportHelpSheet(onDismiss = { showHelpSheet = false })
    }

    if (showPrivacySheet) {
        MedicationImportPrivacySheet(onDismiss = { showPrivacySheet = false })
    }

    val editingItem = state.items.firstOrNull { it.key == editingKey }
    if (editingItem != null) {
        MedicationImportEditSheet(
            item = editingItem,
            onDismiss = { editingKey = null },
            onApply = { name, dose, unit, scheduleRules, times, chronic ->
                viewModel.onEditItem(
                    key = editingItem.key,
                    name = name,
                    doseText = dose,
                    unit = unit,
                    scheduleRules = scheduleRules,
                    times = times,
                    isChronic = chronic
                )
                editingKey = null
            }
        )
    }

    val pendingForce = state.items.firstOrNull { it.key == pendingForceKey }
    if (pendingForce != null) {
        AlertDialog(
            onDismissRequest = { pendingForceKey = null },
            title = { Text(stringResource(R.string.medication_import_force_title)) },
            text = { Text(stringResource(R.string.medication_import_force_text)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.forceSelect(pendingForce.key)
                        pendingForceKey = null
                    }
                ) {
                    Text(stringResource(R.string.medication_import_force_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingForceKey = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }
}

/**
 * Pantalla de espera mientras se extrae el texto.
 */
@Composable
private fun ImportReadingContent() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(AppSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Text(
            text = stringResource(R.string.medication_import_reading),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(top = AppSpacing.md)
        )
    }
}

private const val PDF_MIME_TYPE = "application/pdf"
