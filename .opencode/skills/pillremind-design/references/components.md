# Catálogo de componentes

Todos viven en `PillRemind/app/src/main/java/com/andres/pillremind/ui/components/`
(salvo los de ajustes, en `components/settings/`, los de horarios, en
`components/timeeditor/`, y los de estadísticas, en `components/statistics/`).
Reutiliza estos componentes antes de crear uno nuevo. Los textos que reciben
son siempre cadenas ya resueltas con `stringResource`.

## Botones

### `AppButton` (`AppButton.kt`)

```kotlin
AppButton(
    text, onClick, modifier, variant, size, enabled, isLoading, leadingIcon,
    looksDisabled
)
```

- Variantes y cuándo usarlas:
  - `Primary` (`primary`): acción principal de la pantalla o del formulario.
  - `Tonal` (`primaryContainer`): **acción secundaria con texto**, como
    `AddTimeItem` o «Limpiar filtros»; en hojas y formularios, `Large`.
  - `Ghost` (transparente + `primary`): acción inline o discreta que no debe
    competir con una card; hoy no se usa en ninguna pantalla.
  - `Danger` (`error`): acción destructiva.
  - `Secondary` (`secondaryContainer`): solo para el estado «Tomado» de
    `IntakeCard`; el naranja es de aviso y no sirve para una acción neutra.
- Tamaños: `Small` 110dp, `Medium` 160dp, `Large` ancho completo.
- `isLoading` deshabilita el botón y muestra un spinner de 16dp.
- `leadingIcon` es decorativo (`contentDescription = null`) y solo se añade si
  aporta significado (`Add` en «Añadir hora»); el texto ya describe la acción.
- `looksDisabled` usa los colores y la elevación del estado deshabilitado (0dp)
  aunque el botón siga siendo pulsable; se usa en el estado «Tomado».
- Elevación `AppElevation`; deshabilitado sin elevación.

### `AppFab` (`AppFab.kt`)

```kotlin
AppFab(onClick, modifier, content)
```

- `FloatingActionButton` con `primary`/`onPrimary` y `AppElevation`.
- `content` suele ser un icono `ic_add` (Material Symbols Rounded) con
  `contentDescription` desde recursos.
- El FAB de `MainScreen` solo aparece en Home y Medicamentos, y siempre navega
  a la creación de medicamento. Para una pantalla fuera de `MainScreen` con
  acción propia, usa un `Scaffold` de pantalla + `AppFab` (patrón
  `ProfilesScreen`); dentro de una pestaña de `MainScreen`, no añadas otro
  `Scaffold`.

## Campos y formularios

Los textos de ayuda (placeholder) de los campos usan `appFieldPlaceholderColor()`
(`FieldColors.kt`): `onSurface` al 38 %, el mismo tono que el marcador de
posición de `AppDatePickerField`. No dejes que un campo herede el placeholder
por defecto de Material 3 (`onSurfaceVariant`), que se ve más oscuro.

### `AppTextField` (`AppTextField.kt`)

```kotlin
AppTextField(
    value, onValueChange, modifier, placeholder, enabled, keyboardType,
    singleLine, minLines, maxLines, leadingIcon, trailingIcon, imeAction
)
```

- `Surface` con `shapes.medium`, `AppElevation` y color `surface`.
- `TextField` sin indicadores; contenedor `surface`; placeholder con elipsis.
- `singleLine = true` por defecto.

### `AppSearchField` (`AppSearchField.kt`)

```kotlin
AppSearchField(value, onValueChange, placeholder, modifier)
```

- `AppTextField` con lupa y botón de limpiar (`search_clear`) cuando hay texto.
- `imeAction = ImeAction.Search`.

### `AppFormField` (`AppFormField.kt`)

```kotlin
AppFormField(label, modifier, required = false, labelColor, labelStyle, content)
```

- Etiqueta `labelLarge` en `onSurface` y 8dp (`AppSpacing.xs`) hasta el campo.
- `required = true` añade un `*` en `error` y anuncia el campo como obligatorio
  a accesibilidad; no cambia la validación del formulario.
- `labelColor` y `labelStyle` son opcionales; no los cambies sin motivo.

### `AppFormSection` (`AppFormSection.kt`)

```kotlin
AppFormSection(title, modifier, contentSpacing = AppSpacing.sm, content)
```

- Título `titleLarge` en `primary`, 12dp (`AppSpacing.sm`) y contenido en columna.
- `contentSpacing = 0.dp` cuando los campos ya llevan su propio margen inferior
  (formulario de medicamento).

### `AppFormActions` (`AppFormActions.kt`)

```kotlin
AppFormActions(
    primaryText, onPrimaryClick, modifier, primaryEnabled, supportingText,
    secondaryIcon, secondaryContentDescription, secondaryContentColor,
    onSecondaryClick
)
```

- Se coloca al final del formulario, dentro del contenido desplazable.
- La acción principal es un `AppButton` `Large` que ocupa el ancho disponible.
- La acción secundaria es un cuadrado con icono a la derecha; úsala para
  acciones secundarias o destructivas. Reserva `secondaryContentColor = error`
  para las destructivas (borrar); archivar, desarchivar o cerrar usan el
  `primary` por defecto.
- `supportingText` avisa de campos pendientes; usa `bodySmall` y
  `onSurfaceVariant`.
- No inventes una fila de botones propia para guardar/editar/eliminar.

### `AppDropdownField` (`AppDropdownField.kt`)

```kotlin
AppDropdownField(value, options, onOptionSelected, modifier, placeholder, enabled)
```

- `Surface` con `shapes.medium`, `AppElevation` y `surface`.
- `TextField` de solo lectura y menú desplegable; placeholder con
  `appFieldPlaceholderColor()`.

### `AppDatePickerField` (`AppDatePicker.kt`)

```kotlin
AppDatePickerField(
    value, onDateSelected, modifier, placeholder, enabled,
    isError, minDate, maxDate
)
```

- Campo de solo lectura que abre un `DatePickerDialog`.
- `minDate`/`maxDate` limitan las fechas seleccionables.

### `AppPhotoPicker` (`AppPhotoPicker.kt`)

```kotlin
AppPhotoPicker(
    photoUri, onPhotoSelected, modifier, enabled, size = 96.dp,
    placeholderIcon, photoDescriptionRes
)
```

- Recorte con `AppImageShape`, fondo `surfaceVariant`.
- En edición abre un diálogo con cámara (si hay) y galería; después abre
  `AppPhotoCropDialog` y devuelve el JPEG cuadrado ya recortado.
- En solo lectura, si hay foto, al pulsarla se abre `AppPhotoViewerDialog`.
- Badge de 26dp con icono de 13dp solo al editar (lápiz); en solo lectura no
  hay insignia, aunque la foto sigue siendo pulsable.
- `size` por defecto 96dp.
- Sin foto, delega en `AppImagePlaceholder` (mismo aspecto que las cards).
- La cámara usa `FileProvider` y `cacheDir/photos`; no se declara el permiso
  `CAMERA` porque se delega en la app de cámara del sistema.

### `AppPhotoCropDialog` (`AppPhotoCropDialog.kt`)

```kotlin
AppPhotoCropDialog(sourceUri, onDismiss, onCropped)
```

- Diálogo a pantalla completa con un cuadrado fijo y la imagen por debajo.
- Arrastrar, pellizcar, girar 90° y restablecer. La imagen siempre cubre el
  cuadrado y no se pueden dejar huecos.
- Salida siempre 1:1, como máximo 1024×1024 y JPEG calidad 90.
- Decodifica con Coil a 2048 px y `allowHardware(false)` para respetar el EXIF.
- Los cálculos viven en `PhotoCropMath`, con tests de JVM.

### `AppPhotoViewerDialog` (`AppPhotoViewerDialog.kt`)

```kotlin
AppPhotoViewerDialog(photoUri, photoDescriptionRes, onDismiss)
```

- Visor a pantalla completa sobre `scrim`, con la imagen en `ContentScale.Fit`.
- Se cierra con el botón, tocando fuera o con el gesto de volver.

### `AppImagePlaceholder` (`AppImagePlaceholder.kt`)

```kotlin
AppImagePlaceholder(icon, contentDescription, modifier, size = 64.dp)
```

- Hueco común para imágenes sin foto: fondo `surfaceVariant`, recorte
  `AppImageShape` e icono `onSurfaceVariant` al 40 % del tamaño.
- Lo usan `AppPhotoPicker`, `DefaultPill()` (medicamentos) y `DefaultAvatar()`
  (perfiles), así que las cards y las fichas de solo lectura se ven igual.

## Solo lectura

### `AppReadOnlySection` (`AppReadOnlySection.kt`)

```kotlin
AppReadOnlySection(title, modifier, content)
```

- Sección sin card: título `titleLarge` en `primary`, 8dp, divisor de 1dp
  `outlineVariant` y 4dp hasta el contenido.
- Para separar secciones, el contenedor usa `Arrangement.spacedBy(AppSpacing.lg)`.

### `AppDetailRow` (`AppDetailRow.kt`)

```kotlin
AppDetailRow(label, value, modifier, stacked = false, showDivider = true)
```

- Etiqueta `bodyLarge` en `onSurfaceVariant` y valor 18sp/26sp Medium en
  `onSurface`, alineado a la derecha; alto mínimo 48dp.
- `stacked` coloca el valor debajo para textos largos (notas médicas).
- Si `value` es nulo o está en blanco, la fila no se muestra.

### `AppNoticeBlock` (`AppNoticeBlock.kt`)

```kotlin
AppNoticeBlock(icon, title, text, modifier)
```

- Bloque de aviso sin elevación: `secondaryContainer`/`onSecondaryContainer`,
  `shapes.medium` y padding 16dp; el icono va en `secondary`.
- Icono y título van en una fila; el texto va debajo, alineado con el icono.
- Uso previsto: información que debe destacar, como las alergias de un perfil.

### `AppScrollWithFooter` (`AppScrollWithFooter.kt`)

```kotlin
AppScrollWithFooter(modifier, scrollState, footer, content)
```

- Contenido desplazable con el footer al final: si no llena la pantalla, las
  acciones se anclan abajo; si es más alto, se van con el scroll.
- Mide el footer con `onSizeChanged` para no asumir su alto con texto grande.
- Aplica `AppSpacing.md` de margen y separa el contenido con
  `AppSpacing.lg`; el footer llevará su propio `AppFormActions`.

## Cards

Todas usan `MaterialTheme.shapes.large` (20dp), `surface` y `AppElevation`.

### `BlankCard` (`BlankCard.kt`)

```kotlin
BlankCard(text, modifier)
```

- Estado vacío o mensaje centrado; 32dp (`AppSpacing.xxl`) de alto visual.
- Texto `bodyMedium` en `onSurfaceVariant`.

### `AppEmptyState` (`AppEmptyState.kt`)

```kotlin
AppEmptyState(icon, title, description, modifier, action = null)
```

- Card centrada con icono, título y descripción para estados vacíos.
- `action` es un slot opcional bajo la descripción para la acción principal
  del estado vacío; Inicio y Medicamentos muestran ahí «Importar desde PDF».
- Se usa en Perfiles con `ic_person_add`, en Medicamentos con `ic_medication`
  y en Inicio cuando el perfil no tiene ningún medicamento.

### `MedicationCard` (`MedicationCard.kt`)

```kotlin
MedicationCard(medication, accion, modifier, buttonText, buttonVariant, onCardClick)
```

- Imagen de 64dp con `AppImageShape`, nombre `titleMedium` y botón `Small`.
- Si no hay imagen, `DefaultPill()` con `AppImagePlaceholder`.
- Si se pasa `onCardClick`, toda la card abre la ficha del medicamento y el
  botón conserva su acción. Se usa en Medicamentos y en Archivados.

### `IntakeCard` (`IntakeCard.kt`)

```kotlin
IntakeCard(intake, visualState, onTake, modifier, onCardClick)
```

- Misma estructura que `MedicationCard`.
- En Inicio, `onCardClick` abre la ficha del medicamento; el botón «Tomar» solo
  registra o deshace la toma.
- Estado `PENDING` → botón `Primary`; `TAKEN` → `Secondary` «Tomado», habilitado
  para deshacer la toma pero con `looksDisabled` para conservar su aspecto
  original (única excepción a la regla de acción secundaria); `DELAYED` →
  `Danger`.
- Metadatos de dosis y hora en `bodySmall` / `onSurfaceVariant`.

### `PerfilCard` (`PerfilCard.kt`)

```kotlin
PerfilCard(profile, gestionar, modifier, buttonText, buttonVariant)
```

- Imagen de 64dp con `AppImageShape`; si no hay, `DefaultAvatar()` con
  `AppImagePlaceholder`.
- Nombre `titleMedium` y botón `Small`.

## Estadísticas

Viven en `components/statistics/` y se usan en `StatisticsScreen` y en el
banner de Inicio.

### `StatisticsBanner` (`statistics/StatisticsBanner.kt`)

```kotlin
StatisticsBanner(summary, onClick, modifier)
```

- Card pulsable con icono, «Resumen semanal», «X de Y tomas» y porcentaje.
- Se oculta desde la pantalla si `summary.evaluated == 0`.

### `StatisticsPeriodSelector` (`statistics/StatisticsPeriodSelector.kt`)

```kotlin
StatisticsPeriodSelector(selectedPeriod, onPeriodSelected, modifier)
```

- Tres chips con el estilo de `WeekDayChipGroup`: `primary` seleccionado,
  `surface` no seleccionado y `AppElevation`.

### `StatisticsSummaryCard` (`statistics/StatisticsSummaryCard.kt`)

```kotlin
StatisticsSummaryCard(summary, modifier)
```

- Porcentaje en chip `primaryContainer`; conteos con punto de color
  (`tertiary` tomadas, `error` sin registrar, `secondary` pendientes).

### `WeeklyStatisticsChart` (`statistics/WeeklyStatisticsChart.kt`)

```kotlin
WeeklyStatisticsChart(days, modifier)
```

- Barras apiladas al 100 % con Compose puro, sin librerías: tomadas en
  `tertiary`, sin registrar en `error` y pendientes en `secondary`.
- Cada barra tiene `contentDescription` con el día y los conteos.
- La leyenda usa `FlowRow` para envolver a fuente grande.

### `AdherenceLineChart` (`statistics/AdherenceLineChart.kt`)

```kotlin
AdherenceLineChart(points, title, modifier)
```

- Card con gráfico de líneas de adherencia (0–100 %), guías horizontales,
  etiquetas de fecha en los extremos y el centro, y puntos en la línea.
- La línea se dibuja con curvas suaves entre los puntos y un relleno suave
  debajo; los puntos sin tomas evaluadas dejan un hueco.
- La serie se recibe ya calculada (`AdherencePoint`) y los textos ya resueltos;
  el subtítulo indica que cada punto es una semana.
- Se usa en 30 y 90 días con puntos semanales; en 7 días se mantiene
  `WeeklyStatisticsChart`.

### `MedicationStatisticsCard` (`statistics/MedicationStatisticsCard.kt`)

```kotlin
MedicationStatisticsCard(statistics, modifier)
```

- Imagen o `DefaultPill` (con `AppImagePlaceholder`), nombre, dosis, «X de Y
  tomas», pendientes y porcentaje. Etiqueta «Archivado» cuando corresponde.

### `AppNavigationRow` (`AppNavigationRow.kt`)

```kotlin
AppNavigationRow(icon, label, description, onClick, modifier)
```

- Fila pulsable con icono configurable (`ic_bar_chart`, `ic_archive` o
  `ic_history`), etiqueta `bodyLarge` en `primary`, descripción `bodySmall` en
  `onSurfaceVariant` y chevron final.
- Se usa en las fichas de perfil y de medicamento para abrir estadísticas e
  historial, y con `R.drawable.ic_archive` para abrir los medicamentos
  archivados desde el perfil. Recibe los textos ya resueltos con
  `stringResource`.

### `HistoryIntakeItem` (`history/HistoryIntakeItem.kt`)

```kotlin
HistoryIntakeItem(intake, status, modifier)
```

- Hora, medicamento y dosis a la izquierda; chip de estado con colores
  semánticos y badge «Archivado» (si procede) a la derecha, centrados
  verticalmente y separados 8dp.
- El chip usa `tertiaryContainer` para tomada, `secondaryContainer` para
  pendiente y `errorContainer` para sin registrar.
- Con texto grande (desde 1,3×) y medicamento archivado, los badges pasan a
  una línea inferior alineada a la derecha para no recortar el nombre.

### `HistoryDayHeader` (`history/HistoryDayHeader.kt`)

```kotlin
HistoryDayHeader(date, today, modifier)
```

- Cabecera `titleSmall` en `onSurfaceVariant`; muestra «Hoy», «Ayer» o el día
  y mes abreviados.

### `HistoryFiltersButton` (`history/HistoryFiltersButton.kt`)

```kotlin
HistoryFiltersButton(activeFilterCount, dateRangeSummary, onClick, modifier)
```

- Card pulsable que abre la hoja de filtros. Muestra el rango de fechas activo
  («Últimos 30 días» o las fechas personalizadas) y un badge con el número de
  filtros.

### `HistoryFiltersSheet` (`history/HistoryFiltersSheet.kt`)

```kotlin
HistoryFiltersSheet(
    filters, medications, today, onDismiss, onStatusSelected,
    onMedicationSelected, onIncludeArchivedChange, onApplyCustomRange,
    onClearFilters
)
```

- `ModalBottomSheet` con estado, medicamento, «Incluir archivados» y rango
  personalizado con `AppDatePickerField`. Las fechas se guardan al cerrar
  («Ver resultados», X, arrastre o atrás) si son válidas; «Limpiar filtros» es
  la acción secundaria (`Tonal` `Large`, sin icono), vuelve al rango por
  defecto y cierra la hoja. El contenido se separa en
  `HistoryFiltersSheetContent` para previsualizarlo.

## Ajustes

### `SettingsCard` (`settings/SettingsCard.kt`)

```kotlin
SettingsCard(title, modifier, content)
```

- Card `large`, padding 16dp; título opcional `titleMedium` Bold en `primary`.

### `SettingsToggleItem` (`settings/SettingsToggleItem.kt`)

```kotlin
SettingsToggleItem(label, checked, onCheckedChange, modifier, enabled)
```

- Fila con etiqueta `bodyLarge` Medium y `Switch`.

### `SettingsRadioItem` (`settings/SettingsRadioItem.kt`)

```kotlin
SettingsRadioItem(label, selected, onClick, modifier, description)
```

- Fila seleccionable con `RadioButton`; toda la fila es clicable y cumple el
  mínimo de 48dp.
- Se usa dentro de `Column(Modifier.selectableGroup())`; etiqueta `bodyLarge` y
  descripción opcional `bodyMedium` en `onSurfaceVariant`.
- `SettingsToggleItem` se mantiene para opciones binarias; este componente es
  para grupos exclusivos.

### `SettingsLinkItem` (`settings/SettingsLinkItem.kt`)

```kotlin
SettingsLinkItem(label, onClick, modifier, enabled)
```

- Texto `bodyMedium` en `primary`; deshabilitado en `onSurfaceVariant` al 50%.
- Ancho completo, clicable y con 4dp verticales.

## Horarios

### `WeekDayChipGroup` (`WeekDayChipGroup.kt`)

```kotlin
WeekDayChipGroup(selectedDays, onSelectionChange, enabled)
```

- Siete chips de igual ancho, proporción 1:1, separados 8dp.
- `shapes.medium`, `AppElevation`; seleccionado `primary`/`onPrimary`,
  no seleccionado `surface`/`onSurface`; deshabilitado alpha 0.5.
- Etiquetas cortas con `WeekDay.shortNameRes()`.

### `TimeListEditor` (`timeeditor/TimeListEditor.kt`)

```kotlin
TimeListEditor(times, onAddClick, onRemoveTime, onUpdateTime, enabled)
```

- Columna con 8dp arriba y 16dp entre filas; abre el selector de hora.
- Añade `AddTimeItem` (botón `Tonal` `Large`) si está habilitado.

### `TimeItem` (`timeeditor/TimeItem.kt`)

```kotlin
TimeItem(time, enabled, onClick, onRemove)
```

- `Surface` con `shapes.medium`, `AppElevation` y `surface`.
- Hora en `bodyLarge`; eliminar con `IconButton` e icono en `error`.
- Toda la fila es pulsable (`onClickLabel = edit_time`); el `IconButton` asegura
  un área táctil de 48dp.

### `AddTimeItem` (`timeeditor/AddTimeItem.kt`)

```kotlin
AddTimeItem(onClick)
```

- `AppButton` `Tonal` `Large` con icono `Add`.

## Reglas de composición

- Un componente recibe estado y callbacks; no accede a ViewModels, repositorios
  ni lógica de dominio.
- Los textos se resuelven en la pantalla con `stringResource` y se pasan ya
  resueltos al componente.
- Si un componente necesita un color, una forma o un espaciado nuevo, usa los
  tokens del tema; no añadas valores locales.
- Todo componente nuevo lleva KDoc en español y un `@Preview` como mínimo.
- Si un componente se repite en dos pantallas, extráelo a `ui/components` en vez
  de duplicarlo.
- No añadas un `Scaffold` a un componente de contenido: el `Scaffold` pertenece
  a la pantalla.
