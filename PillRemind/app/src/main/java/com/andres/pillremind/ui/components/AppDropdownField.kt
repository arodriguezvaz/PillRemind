package com.andres.pillremind.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.ui.theme.AppElevation

/**
 * Composable que representa un selector desplegable personalizado.
 *
 * @param value Opción actualmente seleccionada.
 * @param options Lista de opciones disponibles.
 * @param onOptionSelected Callback llamado cuando el usuario selecciona una opción.
 *   Se ignora si se proporciona [onOptionIndexSelected].
 * @param modifier Modificador opcional.
 * @param enabled Indica si el campo está habilitado.
 * @param onOptionIndexSelected Callback por índice; tiene prioridad sobre
 *   [onOptionSelected] para admitir opciones con etiquetas repetidas.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppDropdownField(
    value: String,
    options: List<String>,
    onOptionSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    onOptionIndexSelected: ((Int) -> Unit)? = null,
) {
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        shadowElevation = AppElevation,
        color = MaterialTheme.colorScheme.surface
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded && enabled,
            onExpandedChange = { if (enabled) expanded = !expanded }
        ) {
            TextField(
                value = value,
                onValueChange = {},
                readOnly = true,
                enabled = enabled,
                singleLine = true,
                placeholder = {
                    if (placeholder != null && value.isBlank()) {
                        Text(
                            text = placeholder,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                trailingIcon = {
                    Icon(
                        imageVector = ImageVector.vectorResource(R.drawable.ic_arrow_drop_down),
                        contentDescription = null,
                        modifier = Modifier.rotate(if (expanded && enabled) 180f else 0f),
                    )
                },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    disabledIndicatorColor = Color.Transparent,
                    focusedPlaceholderColor = appFieldPlaceholderColor(),
                    unfocusedPlaceholderColor = appFieldPlaceholderColor(),
                    disabledPlaceholderColor = appFieldPlaceholderColor(),
                ),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled)
                    .fillMaxWidth()
            )
            ExposedDropdownMenu(
                expanded = expanded && enabled,
                onDismissRequest = { expanded = false },

                ) {
                options.forEachIndexed { index, option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            if (onOptionIndexSelected != null) {
                                onOptionIndexSelected.invoke(index)
                            } else {
                                onOptionSelected(option)
                            }
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun AppDropdownFieldPreview() {
    MaterialTheme {
        AppDropdownField(
            value = "mg",
            options = listOf("mg", "ml", "comprimidos", "gotas"),
            onOptionSelected = {}
        )
    }
}
