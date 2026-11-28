package com.andres.pillremind.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.ui.theme.AppSpacing
import com.andres.pillremind.ui.theme.PillRemindTheme

/**
 * Campo de formulario con una etiqueta y su contenido.
 *
 * La etiqueta usa el rol [MaterialTheme.typography.labelLarge] y el color de texto
 * principal del tema. Así queda en negro en claro y en blanco en oscuro.
 *
 * @param label Etiqueta del campo.
 * @param modifier Modificador para el contenedor.
 * @param required Indica si el campo es obligatorio; añade un asterisco a la
 *   etiqueta y anuncia el campo como obligatorio a TalkBack.
 * @param labelColor Color de la etiqueta; por defecto, el color de texto principal.
 * @param labelStyle Estilo de la etiqueta; por defecto, `labelLarge`.
 * @param content Contenido del campo (normalmente un [AppTextField] o similar).
 */
@Composable
fun AppFormField(
    label: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    labelColor: Color = MaterialTheme.colorScheme.onSurface,
    labelStyle: TextStyle = MaterialTheme.typography.labelLarge,
    content: @Composable () -> Unit,
) {
    val requiredDescription = stringResource(R.string.common_required)
    val requiredColor = MaterialTheme.colorScheme.error
    val labelText = buildAnnotatedString {
        append(label)
        if (required) {
            append(" ")
            withStyle(SpanStyle(color = requiredColor)) {
                append("*")
            }
        }
    }

    Column(modifier = modifier) {
        Text(
            text = labelText,
            style = labelStyle,
            color = labelColor,
            modifier = if (required) {
                Modifier.semantics {
                    contentDescription = "$label, $requiredDescription"
                }
            } else {
                Modifier
            },
        )
        Spacer(modifier = Modifier.height(AppSpacing.xs))
        content()
    }
}

@Preview(showBackground = true, name = "Campo obligatorio")
@Composable
private fun AppFormFieldRequiredPreview() {
    PillRemindTheme {
        AppFormField(
            label = stringResource(R.string.nombre),
            required = true,
            modifier = Modifier.padding(AppSpacing.md),
        ) {
            Text(
                text = stringResource(R.string.medication_name_placeholder),
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}
