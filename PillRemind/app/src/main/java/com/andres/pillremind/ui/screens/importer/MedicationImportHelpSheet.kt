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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.AppNavigationRow
import com.andres.pillremind.ui.components.AppReadOnlySection
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.ButtonVariant
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Hoja de ayuda con los formatos compatibles y los enlaces oficiales.
 *
 * @param onDismiss Cierra la hoja.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MedicationImportHelpSheet(onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    var openFailed by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        ImportHelpContent(
            openFailed = openFailed,
            onOpenUrl = { url ->
                openFailed = runCatching { uriHandler.openUri(url) }.isFailure
            },
            onOpenSergasMobil = { openFailed = !openSergasMobil(context) },
            onClose = onDismiss
        )
    }
}

/**
 * Contenido de la ayuda, separado de la hoja para poder previsualizarlo.
 *
 * @param openFailed Indica que el último enlace no se pudo abrir.
 * @param onOpenUrl Abre un enlace en el navegador.
 * @param onOpenSergasMobil Abre la app Sergas Móbil o su ficha en la tienda.
 * @param onClose Cierra la ayuda.
 */
@Composable
private fun ImportHelpContent(
    openFailed: Boolean,
    onOpenUrl: (String) -> Unit,
    onOpenSergasMobil: () -> Unit,
    onClose: () -> Unit
) {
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
            title = stringResource(R.string.medication_import_help_works_title)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = stringResource(R.string.medication_import_help_works_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.medication_import_help_works_list),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        AppReadOnlySection(
            title = stringResource(R.string.medication_import_help_where_title)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)) {
                Text(
                    text = stringResource(R.string.medication_import_help_where_text),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                AppNavigationRow(
                    icon = ImageVector.vectorResource(R.drawable.ic_open_in_new),
                    label = stringResource(R.string.medication_import_help_esaude),
                    description = stringResource(
                        R.string.medication_import_help_esaude_description
                    ),
                    onClick = { onOpenUrl(ESAUDE_URL) }
                )
                AppNavigationRow(
                    icon = ImageVector.vectorResource(R.drawable.ic_open_in_new),
                    label = stringResource(R.string.medication_import_help_sergas_mobil),
                    description = stringResource(
                        R.string.medication_import_help_sergas_mobil_description
                    ),
                    onClick = onOpenSergasMobil
                )
                if (openFailed) {
                    Text(
                        text = stringResource(R.string.medication_import_help_open_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Text(
                    text = stringResource(R.string.medication_import_help_links_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Preview(showBackground = true, heightDp = 720, name = "Ayuda para importar PDF")
@Composable
private fun ImportHelpContentPreview() {
    PillRemindTheme {
        ImportHelpContent(
            openFailed = false,
            onOpenUrl = {},
            onOpenSergasMobil = {},
            onClose = {}
        )
    }
}

/** Web pública de É-Saúde, donde se consulta la medicación activa. */
private const val ESAUDE_URL = "https://esaude.sergas.gal"
