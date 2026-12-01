package com.andres.pillremind.ui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import com.andres.pillremind.R
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Diálogo para elegir si la copia se protege con contraseña.
 *
 * @param onDismiss Acción al cancelar.
 * @param onConfirm Recibe la contraseña, o `null` si la copia no se cifra.
 */
@Composable
internal fun ExportBackupDialog(
    onDismiss: () -> Unit,
    onConfirm: (String?) -> Unit
) {
    var protectWithPassword by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_export_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                Text(
                    stringResource(R.string.backup_export_description)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = protectWithPassword,
                        onCheckedChange = {
                            protectWithPassword = it
                            errorRes = null
                        }
                    )
                    Text(stringResource(R.string.backup_protect_with_password))
                }
                if (protectWithPassword) {
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.backup_password_min_length)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    OutlinedTextField(
                        value = confirmation,
                        onValueChange = {
                            confirmation = it
                            errorRes = null
                        },
                        label = { Text(stringResource(R.string.backup_repeat_password)) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )
                    Text(
                        text = stringResource(R.string.backup_password_warning),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                errorRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (protectWithPassword) {
                        when {
                            password.length < 8 -> {
                                errorRes = R.string.backup_password_too_short
                            }

                            password != confirmation -> {
                                errorRes = R.string.backup_passwords_mismatch
                            }

                            else -> onConfirm(password)
                        }
                    } else {
                        onConfirm(null)
                    }
                }
            ) {
                Text(stringResource(R.string.backup_export_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.backup_cancel))
            }
        }
    )
}

/**
 * Diálogo para introducir la contraseña de una copia cifrada.
 *
 * @param onDismiss Acción al cancelar.
 * @param onConfirm Recibe la contraseña introducida.
 */
@Composable
internal fun ImportPasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_password_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(stringResource(R.string.backup_password_description))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorRes = null
                    },
                    label = { Text(stringResource(R.string.backup_password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                errorRes?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (password.isBlank()) {
                        errorRes = R.string.backup_password_required
                    } else {
                        onConfirm(password)
                    }
                }
            ) {
                Text(stringResource(R.string.backup_import_action))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.backup_cancel))
            }
        }
    )
}

/**
 * Diálogo de confirmación antes de sustituir los datos locales al importar.
 *
 * @param onDismiss Acción al cancelar.
 * @param onConfirm Acción al confirmar la importación.
 */
@Composable
internal fun ImportConfirmationDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.backup_import_title)) },
        text = {
            Text(stringResource(R.string.backup_import_warning))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.backup_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.backup_cancel))
            }
        }
    )
}

/**
 * Diálogo que confirma que la copia de seguridad se ha importado correctamente.
 *
 * @param onConfirm Acción al aceptar y cerrar el diálogo.
 */
@Composable
internal fun ImportSuccessDialog(
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { /* La copia ya está aplicada; solo se cierra con el botón. */ },
        title = { Text(stringResource(R.string.backup_import_success_title)) },
        text = {
            Text(stringResource(R.string.backup_import_success_message))
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.backup_continue))
            }
        }
    )
}
