package com.andres.pillremind.ui.screens.medication

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.MedicationDraft
import com.andres.pillremind.ui.components.AppButton
import com.andres.pillremind.ui.components.ButtonSize
import com.andres.pillremind.ui.theme.AppElevation
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Tarjeta que abre el escaneo desde el formulario de creación.
 */
@Composable
fun ScanCtaCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = AppElevation)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.xs)
            ) {
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.ic_medication),
                    contentDescription = null
                )
                Text(
                    text = stringResource(R.string.scan_cn_cta_title),
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = stringResource(R.string.scan_cn_cta_text),
                style = MaterialTheme.typography.bodyMedium
            )
            AppButton(
                text = stringResource(R.string.scan_cn_button),
                onClick = onClick,
                size = ButtonSize.Large
            )
        }
    }
}

/**
 * Tarjeta informativa sobre el resultado del escaneo o la consulta a CIMA.
 */
@Composable
internal fun ScanNoticeCard(
    notice: ScanNotice,
    draft: MedicationDraft?
) {
    if (notice == ScanNotice.NONE) return

    val containerColor = when (notice) {
        ScanNotice.CIMA_FOUND -> MaterialTheme.colorScheme.tertiaryContainer
        ScanNotice.CIMA_ERROR -> MaterialTheme.colorScheme.errorContainer
        else -> MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = when (notice) {
        ScanNotice.CIMA_FOUND -> MaterialTheme.colorScheme.onTertiaryContainer
        ScanNotice.CIMA_ERROR -> MaterialTheme.colorScheme.onErrorContainer
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val icon = when (notice) {
        ScanNotice.CIMA_FOUND -> ImageVector.vectorResource(R.drawable.ic_check_circle)
        else -> ImageVector.vectorResource(R.drawable.ic_warning)
    }
    val title = when (notice) {
        ScanNotice.CIMA_FOUND -> R.string.scan_notice_cima_found_title
        ScanNotice.CIMA_NOT_FOUND,
        ScanNotice.CIMA_NOT_FOUND_EMPTY -> R.string.scan_notice_cima_not_found_title

        ScanNotice.CIMA_ERROR -> R.string.scan_notice_cima_error_title
        ScanNotice.CIMA_NOT_CONSULTED -> R.string.scan_notice_cima_not_consulted_title
        ScanNotice.CN_NOT_DETECTED -> R.string.scan_notice_cn_not_detected_title
        ScanNotice.CODE_UNREADABLE -> R.string.scan_notice_code_unreadable_title
        ScanNotice.NOTHING -> R.string.scan_notice_nothing_title
        ScanNotice.NONE -> return
    }
    val datePattern = stringResource(R.string.common_date_pattern)
    val detectedCn = draft?.cn
    val text = when (notice) {
        ScanNotice.CIMA_FOUND -> stringResource(
            R.string.scan_cn_attribution,
            (draft?.retrievedAt ?: LocalDate.now())
                .format(DateTimeFormatter.ofPattern(datePattern))
        )

        ScanNotice.CIMA_NOT_FOUND,
        ScanNotice.CODE_UNREADABLE,
        ScanNotice.CN_NOT_DETECTED -> stringResource(R.string.scan_notice_box_text)

        ScanNotice.CIMA_NOT_FOUND_EMPTY,
        ScanNotice.CIMA_ERROR -> if (draft == null) {
            stringResource(R.string.scan_notice_cima_empty_text)
        } else {
            stringResource(R.string.scan_notice_box_text)
        }

        ScanNotice.CIMA_NOT_CONSULTED -> stringResource(
            R.string.scan_notice_cima_not_consulted_text
        )

        ScanNotice.NOTHING -> stringResource(R.string.scan_notice_nothing_text)
        ScanNotice.NONE -> return
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        contentColor = contentColor
    ) {
        Row(
            modifier = Modifier.padding(AppSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = stringResource(title),
                    style = MaterialTheme.typography.labelLarge
                )
                if (notice == ScanNotice.CIMA_FOUND && detectedCn != null) {
                    Spacer(modifier = Modifier.height(AppSpacing.xxs))
                    Text(
                        text = stringResource(R.string.scan_notice_cn_detected, detectedCn),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(modifier = Modifier.height(AppSpacing.xxs))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "Tarjeta de escaneo")
@Composable
private fun ScanCtaCardPreview() {
    PillRemindTheme {
        ScanCtaCard(
            onClick = {},
            modifier = Modifier.padding(AppSpacing.md)
        )
    }
}

@Preview(showBackground = true, name = "Aviso de CIMA encontrado")
@Composable
private fun ScanNoticeCardPreview() {
    PillRemindTheme {
        ScanNoticeCard(
            notice = ScanNotice.CIMA_FOUND,
            draft = MedicationDraft(
                name = "NASONEX",
                retrievedAt = LocalDate.of(2026, 11, 9)
            )
        )
    }
}
