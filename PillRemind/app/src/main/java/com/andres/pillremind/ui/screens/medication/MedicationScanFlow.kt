package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.MedicationDraft
import com.andres.pillremind.ui.components.CimaConsentDialog
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Flujo de escaneo a pantalla completa: fotos, análisis y revisión.
 *
 * El CN y la respuesta de CIMA viven solo en [MedicationScanViewModel]; este
 * composable no los persiste. Al aplicar los datos se devuelven al formulario
 * de creación como un borrador normal.
 *
 * @param state Estado actual del flujo.
 * @param onDismiss Cierra el flujo y descarta el borrador.
 * @param onBoxPhoto Selecciona la foto de la caja.
 * @param onCodePhoto Selecciona la foto del código.
 * @param onManualCnChange Actualiza el CN escrito a mano.
 * @param onAnalyze Lanza el análisis de las fotos.
 * @param onBackToPhotos Vuelve a la pantalla de fotos conservando lo elegido.
 * @param onGrantConsent Acepta la consulta a CIMA.
 * @param onDeclineConsent Rechaza la consulta a CIMA.
 * @param onApply Aplica el borrador editado al formulario de medicamento.
 */
@Composable
fun MedicationScanFlow(
    state: ScanUiState,
    onDismiss: () -> Unit,
    onBoxPhoto: (Uri) -> Unit,
    onCodePhoto: (Uri) -> Unit,
    onManualCnChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onBackToPhotos: () -> Unit,
    onGrantConsent: () -> Unit,
    onDeclineConsent: () -> Unit,
    onApply: (MedicationDraft, Uri?) -> Unit
) {
    var scrollToCn by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = {
            when (state.stage) {
                ScanStage.PHOTOS -> onDismiss()
                ScanStage.ANALYZING,
                ScanStage.RESULT -> onBackToPhotos()
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding()
            ) {
                ScanTopBar(
                    title = when (state.stage) {
                        ScanStage.PHOTOS -> stringResource(R.string.scan_photos_title)
                        ScanStage.ANALYZING -> stringResource(R.string.scan_analyzing_title)
                        ScanStage.RESULT -> stringResource(R.string.scan_result_title)
                    },
                    backIsClose = state.stage == ScanStage.PHOTOS,
                    onBack = when (state.stage) {
                        ScanStage.PHOTOS -> onDismiss
                        else -> onBackToPhotos
                    }
                )

                when (state.stage) {
                    ScanStage.PHOTOS -> ScanPhotosContent(
                        state = state,
                        scrollToCn = scrollToCn,
                        onScrollHandled = { scrollToCn = false },
                        onBoxPhoto = onBoxPhoto,
                        onCodePhoto = onCodePhoto,
                        onManualCnChange = onManualCnChange,
                        onAnalyze = onAnalyze,
                        onDismiss = onDismiss
                    )

                    ScanStage.ANALYZING -> ScanAnalyzingContent(
                        state = state,
                        onBackToPhotos = onBackToPhotos
                    )

                    ScanStage.RESULT -> ScanResultContent(
                        state = state,
                        onApply = onApply,
                        onWriteCn = {
                            scrollToCn = true
                            onBackToPhotos()
                        },
                        onBackToPhotos = onBackToPhotos,
                        onDismiss = onDismiss
                    )
                }
            }
        }

        if (state.consentRequired) {
            CimaConsentDialog(
                onGrant = onGrantConsent,
                onDecline = onDeclineConsent
            )
        }
    }
}

@Composable
private fun ScanTopBar(
    title: String,
    backIsClose: Boolean,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = AppSpacing.xs, vertical = AppSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = if (backIsClose) {
                    ImageVector.vectorResource(R.drawable.ic_close)
                } else {
                    ImageVector.vectorResource(R.drawable.ic_arrow_back)
                },
                contentDescription = stringResource(
                    if (backIsClose) R.string.common_close else R.string.common_back
                )
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .padding(end = AppSpacing.md)
        )
    }
}
