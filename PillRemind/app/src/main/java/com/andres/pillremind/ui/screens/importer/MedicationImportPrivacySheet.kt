package com.andres.pillremind.ui.screens.importer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.AppReadOnlySection
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.ButtonVariant
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Hoja con la explicación de cómo se procesa el PDF en el dispositivo.
 *
 * @param onDismiss Cierra la hoja.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationImportPrivacySheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        ImportPrivacyContent(onClose = onDismiss)
    }
}

/**
 * Contenido de la hoja, separado para poder previsualizarlo.
 *
 * @param onClose Cierra la hoja.
 */
@Composable
private fun ImportPrivacyContent(onClose: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = AppSpacing.md)
            .padding(top = AppSpacing.md, bottom = AppSpacing.xl),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.md)
    ) {
        AppReadOnlySection(
            title = stringResource(R.string.medication_import_privacy_row_title)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = stringResource(R.string.medication_import_privacy_sheet_intro),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.medication_import_privacy_sheet_storage),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        AppButton(
            text = stringResource(R.string.common_close),
            onClick = onClose,
            size = ButtonSize.Large,
            variant = ButtonVariant.Tonal
        )
    }
}

@Preview(showBackground = true, heightDp = 720, name = "Cómo procesamos el PDF")
@Composable
private fun ImportPrivacyContentPreview() {
    PillRemindTheme {
        ImportPrivacyContent(onClose = {})
    }
}
