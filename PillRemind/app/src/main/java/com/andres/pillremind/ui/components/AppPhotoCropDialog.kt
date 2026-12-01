package com.andres.pillremind.ui.components

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.andres.pillremind.R
import com.andres.pillremind.ui.theme.AppSpacing
import kotlinx.coroutines.CancellationException

/** Carpeta de caché donde viven las fotos temporales de cámara y recorte. */
internal const val PHOTO_TEMP_DIR = "photos"

private const val MAX_DECODE_SIZE = 2048

/**
 * Diálogo a pantalla completa para recortar una foto en formato cuadrado.
 *
 * La imagen se carga con Coil (respetando la orientación EXIF) y se muestra
 * dentro de un cuadrado fijo. El usuario puede arrastrarla, ampliarla con dos
 * dedos, girarla de 90° en 90° o volver al encuadre inicial. Al confirmar, el
 * resultado se guarda como JPEG cuadrado en la caché y se entrega mediante
 * [onCropped].
 *
 * @param sourceUri Imagen original, de cámara o galería.
 * @param onDismiss Se llama al cancelar o cerrar el diálogo.
 * @param onCropped Se llama con el archivo JPEG ya recortado.
 */
@Composable
fun AppPhotoCropDialog(
    sourceUri: Uri,
    onDismiss: () -> Unit,
    onCropped: (Uri) -> Unit,
) {
    val context = LocalContext.current
    var bitmap by remember(sourceUri) { mutableStateOf<Bitmap?>(null) }
    var loadFailed by remember(sourceUri) { mutableStateOf(false) }
    var isSaving by remember(sourceUri) { mutableStateOf(false) }

    LaunchedEffect(sourceUri) {
        loadFailed = false
        val loaded = try {
            val request = ImageRequest.Builder(context)
                .data(sourceUri)
                .size(MAX_DECODE_SIZE)
                .allowHardware(false)
                .build()
            val result = context.imageLoader.execute(request)
            (result as? SuccessResult)?.drawable?.toBitmap()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        bitmap = loaded
        loadFailed = loaded == null
    }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            val currentBitmap = bitmap
            when {
                currentBitmap != null -> PhotoCropContent(
                    bitmap = currentBitmap,
                    isSaving = isSaving,
                    onSavingChange = { isSaving = it },
                    onCancel = onDismiss,
                    onCropped = onCropped,
                )

                loadFailed -> PhotoCropError(onDismiss = onDismiss)
                else -> PhotoCropLoading()
            }
        }
    }
}

@Composable
private fun PhotoCropLoading() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.size(AppSpacing.md))
        Text(
            text = stringResource(R.string.photo_crop_loading),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun PhotoCropError(onDismiss: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .padding(AppSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.photo_crop_load_error),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.size(AppSpacing.md))
        AppButton(
            text = stringResource(R.string.common_close),
            onClick = onDismiss,
            variant = ButtonVariant.Tonal,
            size = ButtonSize.Medium,
        )
    }
}
