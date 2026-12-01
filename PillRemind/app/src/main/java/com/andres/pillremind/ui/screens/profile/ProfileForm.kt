package com.andres.pillremind.ui.screens.profile

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import com.andres.pillremind.R
import com.andres.pillremind.domain.model.BloodType
import com.andres.pillremind.domain.model.Sex
import com.andres.pillremind.ui.components.AppDatePickerField
import com.andres.pillremind.ui.components.AppDropdownField
import com.andres.pillremind.ui.components.AppFormField
import com.andres.pillremind.ui.components.AppFormSection
import com.andres.pillremind.ui.components.AppPhotoPicker
import com.andres.pillremind.ui.components.AppTextField
import com.andres.pillremind.ui.components.labelRes
import com.andres.pillremind.ui.screens.medication.AdaptiveFieldPair
import com.andres.pillremind.ui.theme.AppSpacing
import java.time.LocalDate
import java.time.Period

/**
 * Formulario compartido por los modos de creación y edición.
 */
@Composable
internal fun ProfileForm(
    modifier: Modifier,
    name: String,
    onNameChange: (String) -> Unit,
    photoUri: Uri?,
    onPhotoSelected: (Uri?) -> Unit,
    birthDate: LocalDate?,
    onBirthDateChange: (LocalDate) -> Unit,
    sex: Sex?,
    onSexChange: (Sex?) -> Unit,
    bloodType: BloodType?,
    onBloodTypeChange: (BloodType?) -> Unit,
    allergies: String,
    onAllergiesChange: (String) -> Unit,
    medicalNotes: String,
    onMedicalNotesChange: (String) -> Unit,
    healthCardNumber: String,
    onHealthCardNumberChange: (String) -> Unit,
    footer: @Composable ColumnScope.() -> Unit = {},
) {
    val notSpecified = stringResource(R.string.profile_not_specified_short)

    val sexPairs = listOf<Pair<String, Sex?>>(notSpecified to null) +
        Sex.entries.map { stringResource(it.labelRes()) to it }
    val sexOptions = sexPairs.map { it.first }
    val sexByLabel = sexPairs.toMap()

    val bloodPairs = listOf<Pair<String, BloodType?>>(notSpecified to null) +
        BloodType.entries.map { stringResource(it.labelRes()) to it }
    val bloodOptions = bloodPairs.map { it.first }
    val bloodByLabel = bloodPairs.toMap()

    val ageText = birthDate?.let { date ->
        val age = Period.between(date, LocalDate.now()).years.coerceAtLeast(0)
        pluralStringResource(R.plurals.profile_age, age, age)
    }
    val sexValue = sex?.let { stringResource(it.labelRes()) } ?: notSpecified
    val bloodTypeValue = bloodType?.let { stringResource(it.labelRes()) } ?: notSpecified

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(AppSpacing.md),
        verticalArrangement = Arrangement.spacedBy(AppSpacing.lg)
    ) {
        AppPhotoPicker(
            photoUri = photoUri,
            onPhotoSelected = { uri -> onPhotoSelected(uri) },
            enabled = true,
            placeholderIcon = ImageVector.vectorResource(R.drawable.ic_add_a_photo),
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        AppFormSection(title = stringResource(R.string.profile_personal_data)) {
            AppFormField(
                label = stringResource(R.string.nombre),
                required = true
            ) {
                AppTextField(
                    value = name,
                    onValueChange = onNameChange,
                    placeholder = stringResource(R.string.profile_name_placeholder),
                )
            }
            AdaptiveFieldPair(
                modifier = Modifier.fillMaxWidth(),
                first = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.profile_birth_date),
                        modifier = fieldModifier
                    ) {
                        AppDatePickerField(
                            value = birthDate,
                            onDateSelected = onBirthDateChange,
                            maxDate = LocalDate.now()
                        )
                        ageText?.let {
                            Text(
                                text = it,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                second = { fieldModifier ->
                    AppFormField(
                        label = stringResource(R.string.profile_sex),
                        modifier = fieldModifier
                    ) {
                        AppDropdownField(
                            value = sexValue,
                            options = sexOptions,
                            onOptionSelected = { label -> onSexChange(sexByLabel[label]) },
                        )
                    }
                }
            )
        }

        AppFormSection(title = stringResource(R.string.profile_medical_info)) {
            AppFormField(label = stringResource(R.string.profile_blood_type)) {
                AppDropdownField(
                    value = bloodTypeValue,
                    options = bloodOptions,
                    onOptionSelected = { label -> onBloodTypeChange(bloodByLabel[label]) },
                )
            }
            AppFormField(label = stringResource(R.string.profile_allergies)) {
                AppTextField(
                    value = allergies,
                    onValueChange = onAllergiesChange,
                    placeholder = stringResource(R.string.profile_allergies_placeholder),
                    singleLine = false,
                    minLines = 2
                )
            }
            AppFormField(label = stringResource(R.string.profile_medical_notes)) {
                AppTextField(
                    value = medicalNotes,
                    onValueChange = onMedicalNotesChange,
                    placeholder = stringResource(R.string.profile_medical_notes_placeholder),
                    singleLine = false,
                    minLines = 3
                )
            }
        }

        AppFormSection(title = stringResource(R.string.profile_admin_data)) {
            AppFormField(label = stringResource(R.string.profile_health_card)) {
                AppTextField(
                    value = healthCardNumber,
                    onValueChange = onHealthCardNumberChange,
                    placeholder = stringResource(R.string.profile_health_card_placeholder),
                )
            }
        }

        Text(
            text = stringResource(R.string.profile_privacy_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        footer()
    }
}
