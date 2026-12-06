package com.andres.pillremind.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.domain.model.DoseUnit
import com.andres.pillremind.format.labelRes
import com.andres.pillremind.format.singularRes

/**
 * Etiquetas y estado de las unidades de dosis en la interfaz.
 *
 * El dominio solo guarda el [DoseUnit.code] estable; aquí se traduce a texto
 * visible con recursos de strings. Las unidades [DoseUnit.Other] no tienen
 * recurso y se muestran con su texto original.
 */

/**
 * Saver para conservar una [DoseUnit] en `rememberSaveable`.
 *
 * El `autoSaver` no puede guardar [DoseUnit.Other] porque no es `Parcelable`
 * ni `Serializable`; se guarda el código estable y se reconstruye al restaurar.
 */
val DoseUnitSaver: Saver<DoseUnit?, String> = Saver(
    save = { unit -> unit?.code.orEmpty() },
    restore = { code -> code.takeIf { it.isNotBlank() }?.let(DoseUnit::fromCode) }
)

/** Igual que [DoseUnitSaver], pero para formularios donde la unidad es obligatoria. */
val DoseUnitRequiredSaver: Saver<DoseUnit, String> = Saver(
    save = { unit -> unit.code },
    restore = { code -> DoseUnit.fromCode(code) }
)

/** Indica si la unidad se puede guardar: no es nula y su código no está vacío. */
fun DoseUnit?.isUsable(): Boolean = this?.code?.isNotBlank() == true

/** Texto localizado de la unidad dentro de un composable. */
@Composable
fun DoseUnit.labelText(): String = when (this) {
    is DoseUnit.Standard -> stringResource(labelRes())
    is DoseUnit.Other -> raw
}

/** Texto localizado en singular (dosis exactamente 1) dentro de un composable. */
@Composable
fun DoseUnit.singularText(): String = when (this) {
    is DoseUnit.Standard -> stringResource(singularRes())
    is DoseUnit.Other -> raw
}

/** Texto localizado según la cantidad: singular cuando la dosis es 1. */
@Composable
fun DoseUnit.labelFor(dose: Double): String =
    if (dose == 1.0) singularText() else labelText()

/**
 * Opciones del selector de unidad: las estándar más, al final, la unidad
 * actual si es [DoseUnit.Other], tiene texto y todavía no está en la lista.
 */
fun doseUnitOptions(current: DoseUnit? = null): List<DoseUnit> =
    DoseUnit.standard + listOfNotNull(current)
        .filterIsInstance<DoseUnit.Other>()
        .filter { it.raw.isNotBlank() }

/**
 * Selector desplegable de unidades de dosis.
 *
 * Trabaja con [DoseUnit] y traduce las etiquetas a recursos; nunca guarda
 * texto localizado. La selección se resuelve por índice para que dos etiquetas
 * iguales no puedan elegir la unidad equivocada.
 */
@Composable
fun DoseUnitDropdownField(
    value: DoseUnit?,
    options: List<DoseUnit>,
    onOptionSelected: (DoseUnit) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true
) {
    val labels = mutableListOf<String>()
    for (option in options) {
        labels += option.labelText()
    }
    AppDropdownField(
        value = value?.labelText().orEmpty(),
        options = labels,
        onOptionSelected = {},
        onOptionIndexSelected = { index ->
            options.getOrNull(index)?.let(onOptionSelected)
        },
        modifier = modifier,
        placeholder = placeholder,
        enabled = enabled
    )
}

@Preview(showBackground = true)
@Composable
fun DoseUnitDropdownFieldPreview() {
    MaterialTheme {
        DoseUnitDropdownField(
            value = DoseUnit.Standard.TABLET,
            options = DoseUnit.standard,
            onOptionSelected = {}
        )
    }
}
