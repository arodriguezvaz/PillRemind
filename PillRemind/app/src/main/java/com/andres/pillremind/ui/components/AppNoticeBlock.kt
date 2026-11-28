package com.andres.pillremind.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.andres.pillremind.R
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Bloque de aviso de solo lectura, sin card.
 *
 * Se usa para información que debe destacar dentro de una ficha, como las
 * alergias de un perfil. El fondo sale de `secondaryContainer`, reservado para
 * avisos; no sustituye a una card de contenido.
 *
 * El icono y el título comparten la primera fila; el texto va debajo, a ancho
 * completo y alineado a la izquierda con el icono.
 *
 * @param icon Icono decorativo del aviso.
 * @param title Título del aviso.
 * @param text Texto del aviso.
 * @param modifier Modificador para el bloque.
 */
@Composable
fun AppNoticeBlock(
    icon: ImageVector,
    title: String,
    text: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(AppSpacing.md),
            verticalArrangement = Arrangement.spacedBy(AppSpacing.xs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(AppSpacing.sm),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Preview(showBackground = true, name = "Bloque de aviso")
@Composable
private fun AppNoticeBlockPreview() {
    PillRemindTheme {
        AppNoticeBlock(
            icon = ImageVector.vectorResource(R.drawable.ic_warning),
            title = "Alergias",
            text = "Penicilina y polen",
            modifier = Modifier.padding(AppSpacing.md),
        )
    }
}
