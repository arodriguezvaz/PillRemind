package com.andres.pillremind.ui.screens.medication

import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppPhotoPicker
import com.andres.pillremind.ui.components.AppScrollWithFooter
import com.andres.pillremind.ui.components.AppTextField
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.components.ButtonVariant
import com.andres.pillremind.ui.theme.AppElevation
import com.andres.pillremind.ui.theme.AppSpacing

/**
 * Paso de captura de fotos de la caja y del código, o entrada manual del CN.
 */
@Composable
internal fun ScanPhotosContent(
    state: ScanUiState,
    scrollToCn: Boolean,
    onScrollHandled: () -> Unit,
    onBoxPhoto: (Uri) -> Unit,
    onCodePhoto: (Uri) -> Unit,
    onManualCnChange: (String) -> Unit,
    onAnalyze: () -> Unit,
    onDismiss: () -> Unit
) {
    val scrollState = rememberScrollState()
    val cnFocusRequester = remember { FocusRequester() }

    LaunchedEffect(scrollToCn, scrollState.maxValue) {
        if (scrollToCn) {
            runCatching { cnFocusRequester.requestFocus() }
            if (scrollState.maxValue > 0) {
                scrollState.animateScrollTo(scrollState.maxValue)
            }
            onScrollHandled()
        }
    }

    AppScrollWithFooter(
        modifier = Modifier.fillMaxSize(),
        scrollState = scrollState,
        footer = {
            Column(verticalArrangement = Arrangement.spacedBy(AppSpacing.sm)) {
                AppButton(
                    text = stringResource(R.string.scan_analyze),
                    onClick = onAnalyze,
                    size = ButtonSize.Large,
                    enabled = state.canAnalyze
                )
                AppButton(
                    text = stringResource(R.string.scan_fill_manual),
                    onClick = onDismiss,
                    size = ButtonSize.Large,
                    variant = ButtonVariant.Tonal
                )
            }
        }
    ) {
        state.errorRes?.let { errorRes ->
            Text(
                text = stringResource(errorRes),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }
        Text(
            text = stringResource(R.string.scan_photos_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        ScanPhotoSlot(
            title = stringResource(R.string.scan_box_title),
            hint = stringResource(R.string.scan_box_hint),
            photoUri = state.boxPhotoUri,
            photoDescriptionRes = R.string.scan_box_photo,
            placeholderDescriptionRes = R.string.scan_add_box_photo,
            onPhotoSelected = onBoxPhoto
        )
        ScanPhotoSlot(
            title = stringResource(R.string.scan_code_title),
            hint = stringResource(R.string.scan_code_hint),
            photoUri = state.codePhotoUri,
            photoDescriptionRes = R.string.scan_code_photo,
            placeholderDescriptionRes = R.string.scan_add_code_photo,
            onPhotoSelected = onCodePhoto
        )
        AppFormField(label = stringResource(R.string.scan_manual_cn_label)) {
            AppTextField(
                value = state.manualCn,
                onValueChange = onManualCnChange,
                placeholder = stringResource(R.string.scan_manual_cn_placeholder),
                keyboardType = KeyboardType.Number,
                focusRequester = cnFocusRequester
            )
            if (state.manualCnInvalid) {
                Text(
                    text = stringResource(R.string.scan_error_invalid_cn),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = AppSpacing.xs)
                )
            }
        }
    }
}

@Composable
private fun ScanPhotoSlot(
    title: String,
    hint: String,
    photoUri: Uri?,
    @StringRes photoDescriptionRes: Int,
    @StringRes placeholderDescriptionRes: Int,
    onPhotoSelected: (Uri) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(AppSpacing.sm))
            AppPhotoPicker(
                photoUri = photoUri,
                onPhotoSelected = onPhotoSelected,
                size = 128.dp,
                placeholderIcon = ImageVector.vectorResource(R.drawable.ic_add_a_photo),
                photoDescriptionRes = photoDescriptionRes,
                cropEnabled = false,
                placeholderDescriptionRes = placeholderDescriptionRes
            )
            Spacer(modifier = Modifier.height(AppSpacing.xs))
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
