package com.andres.pillremind.ui.components

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.DoseUnit

/**
 * Etiquetas localizadas de las unidades de dosis.
 *
 * El dominio solo guarda el [DoseUnit.code] estable; aquí se traduce a texto
 * visible con recursos de strings. Las unidades [DoseUnit.Other] no tienen
 * recurso y se muestran con su texto original.
 */

/** Etiqueta en plural de una unidad estándar (por ejemplo, «comprimidos»). */
@StringRes
fun DoseUnit.Standard.labelRes(): Int = when (this) {
    DoseUnit.Standard.MG -> R.string.unit_mg
    DoseUnit.Standard.G -> R.string.unit_g
    DoseUnit.Standard.MCG -> R.string.unit_mcg
    DoseUnit.Standard.KG -> R.string.unit_kg
    DoseUnit.Standard.ML -> R.string.unit_ml
    DoseUnit.Standard.L -> R.string.unit_l
    DoseUnit.Standard.TABLET -> R.string.unit_tablet
    DoseUnit.Standard.CAPSULE -> R.string.unit_capsule
    DoseUnit.Standard.PILL -> R.string.unit_pill
    DoseUnit.Standard.DROP -> R.string.unit_drop
    DoseUnit.Standard.SACHET -> R.string.unit_sachet
    DoseUnit.Standard.AMPULE -> R.string.unit_ampoule
    DoseUnit.Standard.VIAL -> R.string.unit_vial
    DoseUnit.Standard.INJECTION -> R.string.unit_injection
    DoseUnit.Standard.DOSE -> R.string.unit_dose
    DoseUnit.Standard.PULSE -> R.string.unit_pulse
    DoseUnit.Standard.APPLICATION -> R.string.unit_application
    DoseUnit.Standard.PUFF -> R.string.unit_puff
    DoseUnit.Standard.SPRAY -> R.string.unit_spray
    DoseUnit.Standard.IU -> R.string.unit_iu
    DoseUnit.Standard.PERCENT -> R.string.unit_percent
    DoseUnit.Standard.MEQ -> R.string.unit_meq
    DoseUnit.Standard.MMOL -> R.string.unit_mmol
    DoseUnit.Standard.PATCH -> R.string.unit_patch
    DoseUnit.Standard.SUPPOSITORY -> R.string.unit_suppository
    DoseUnit.Standard.PESSARY -> R.string.unit_pessary
    DoseUnit.Standard.TABLESPOON -> R.string.unit_tablespoon
    DoseUnit.Standard.TEASPOON -> R.string.unit_teaspoon
}

/**
 * Etiqueta en singular de una unidad estándar, usada cuando la dosis es 1
 * (por ejemplo, «1 comprimido»). Las unidades no contables devuelven la
 * misma etiqueta que en plural.
 */
@StringRes
fun DoseUnit.Standard.singularRes(): Int = when (this) {
    DoseUnit.Standard.TABLET -> R.string.unit_tablet_singular
    DoseUnit.Standard.CAPSULE -> R.string.unit_capsule_singular
    DoseUnit.Standard.PILL -> R.string.unit_pill_singular
    DoseUnit.Standard.DROP -> R.string.unit_drop_singular
    DoseUnit.Standard.SACHET -> R.string.unit_sachet_singular
    DoseUnit.Standard.AMPULE -> R.string.unit_ampoule_singular
    DoseUnit.Standard.VIAL -> R.string.unit_vial_singular
    DoseUnit.Standard.INJECTION -> R.string.unit_injection_singular
    DoseUnit.Standard.DOSE -> R.string.unit_dose_singular
    DoseUnit.Standard.PULSE -> R.string.unit_pulse_singular
    DoseUnit.Standard.APPLICATION -> R.string.unit_application_singular
    DoseUnit.Standard.PUFF -> R.string.unit_puff_singular
    DoseUnit.Standard.SPRAY -> R.string.unit_spray_singular
    DoseUnit.Standard.PATCH -> R.string.unit_patch_singular
    DoseUnit.Standard.SUPPOSITORY -> R.string.unit_suppository_singular
    DoseUnit.Standard.PESSARY -> R.string.unit_pessary_singular
    DoseUnit.Standard.TABLESPOON -> R.string.unit_tablespoon_singular
    DoseUnit.Standard.TEASPOON -> R.string.unit_teaspoon_singular
    else -> labelRes()
}

/** Texto localizado de la unidad para un [Context] (notificaciones, PDF...). */
fun DoseUnit.localized(context: Context): String = when (this) {
    is DoseUnit.Standard -> context.getString(labelRes())
    is DoseUnit.Other -> raw
}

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

/**
 * Opciones del selector de unidad: las estándar más, al final, la unidad
 * actual si es [DoseUnit.Other] y todavía no está en la lista (dato legacy).
 */
fun doseUnitOptions(current: DoseUnit? = null): List<DoseUnit> =
    DoseUnit.standard + listOfNotNull(current).filterIsInstance<DoseUnit.Other>()

/**
 * Selector desplegable de unidades de dosis.
 *
 * Trabaja con [DoseUnit] y traduce las etiquetas a recursos; nunca guarda
 * texto localizado.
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
        onOptionSelected = { selected ->
            val index = labels.indexOf(selected)
            if (index >= 0) onOptionSelected(options[index])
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
