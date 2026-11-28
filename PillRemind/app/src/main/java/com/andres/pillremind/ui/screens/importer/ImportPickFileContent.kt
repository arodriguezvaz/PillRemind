package com.andres.pillremind.ui.screens.importer

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.AppNavigationRow
import com.andres.pillremind.ui.components.AppNoticeBlock
import com.andres.pillremind.ui.components.AppScrollWithFooter
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Pantalla inicial: explicación y selector de PDF.
 *
 * @param errorRes Error de la última lectura, si lo hay.
 * @param onPickFile Abre el selector de documentos.
 * @param onOpenHelp Abre la ayuda con los formatos y los enlaces.
 * @param onOpenPrivacy Abre la explicación del procesamiento local del PDF.
 */
@Composable
internal fun ImportPickFileContent(
    errorRes: Int?,
    onPickFile: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    AppScrollWithFooter(
        modifier = Modifier.fillMaxSize(),
        footer = {
            AppButton(
                text = stringResource(R.string.medication_import_select_pdf),
                onClick = onPickFile,
                size = ButtonSize.Large
            )
        }
    ) {
        Text(
            text = stringResource(R.string.medication_import_pick_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = stringResource(R.string.medication_import_pick_text),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        AppNavigationRow(
            icon = ImageVector.vectorResource(R.drawable.ic_lock),
            label = stringResource(R.string.medication_import_privacy_row_title),
            description = stringResource(R.string.medication_import_privacy_row_description),
            onClick = onOpenPrivacy
        )
        AppNavigationRow(
            icon = ImageVector.vectorResource(R.drawable.ic_info),
            label = stringResource(R.string.medication_import_help_row_title),
            description = stringResource(R.string.medication_import_help_row_description),
            onClick = onOpenHelp
        )
        errorRes?.let { messageRes ->
            AppNoticeBlock(
                icon = ImageVector.vectorResource(R.drawable.ic_warning),
                title = stringResource(R.string.medication_import_error_title),
                text = stringResource(messageRes)
            )
        }
    }
}

@Preview(showBackground = true, heightDp = 720, name = "Importar desde PDF")
@Composable
private fun ImportPickFileContentPreview() {
    PillRemindTheme {
        ImportPickFileContent(
            errorRes = null,
            onPickFile = {},
            onOpenHelp = {},
            onOpenPrivacy = {}
        )
    }
}
