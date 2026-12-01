package com.andres.pillremind.ui.screens.medication

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.andres.pillremind.R

/**
 * Diálogo de confirmación para archivar un medicamento activo.
 */
@Composable
internal fun MedicationArchiveDialog(
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.medication_archive_title))
        },
        text = {
            Text(stringResource(R.string.medication_archive_message))
        },
        confirmButton = {
            TextButton(
                enabled = enabled,
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.medication_archive))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}

/**
 * Diálogo de confirmación para eliminar definitivamente un medicamento archivado.
 */
@Composable
internal fun MedicationPermanentDeleteDialog(
    enabled: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.medication_delete_permanently_title))
        },
        text = {
            Text(stringResource(R.string.medication_delete_permanently_message))
        },
        confirmButton = {
            TextButton(
                enabled = enabled,
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text(stringResource(R.string.medication_delete_permanently))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.common_cancel))
            }
        }
    )
}
