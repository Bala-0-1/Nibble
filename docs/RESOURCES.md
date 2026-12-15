# UI resources and design tokens

Nibble shares its UI between Android and iOS. UI text lives in Compose Multiplatform resources; shared visual values are typed Kotlin tokens rather than Android-only dimensions.

## Strings

Shared resources are in `composeApp/src/commonMain/composeResources/values/`:

- `strings_common.xml`: app shell, navigation and shared component labels.
- `strings_account.xml`, `strings_library.xml`, `strings_reader.xml`: screen copy, accessibility labels, formats and plurals.
- `strings_dictionary.xml`, `strings_history.xml`: word lookup and reading navigation history.
- `strings_copy.xml`: authored Dry/Neutral variants. Kotlin `Copy` and `Wit` select resource IDs; persisted rotation keys are unchanged.
- `strings_badges.xml`, `strings_books.xml`, `strings_model.xml`: badges, EPUB errors and model fallback copy.
- `strings_errors.xml`, `strings_state.xml`: service errors, sync status and notification snapshot formats.

Android-only notification channels, media actions, widgets and import metadata fallbacks use `src/androidMain/res/values/strings.xml`. Book text, catalog metadata, protocol keys, MIME types, parser vocabulary and test fixtures remain data.

Use `stringResource` / `pluralStringResource` in a composition. Resolve accessibility labels and callback text before entering non-composable semantics, click or formatting lambdas.

Stores and services carry `UiText` resource IDs and arguments. Resolve them with `UiText.resolve()` at the Compose boundary, or suspend `resolveText()` in platform workers. Resource-bearing exceptions extend `UiTextException`; `UiText.Raw` is for content supplied externally, such as Google's error details.

EPUB parsing stays synchronous. The importing platform supplies `BookMetadataLabels` from its resources for missing-author/chapter labels, import descriptions and title truncation. The parser leaves supplied book metadata untouched.

### Compose resource formatting

The current Compose 1.8.2 formatter differs from Android's resource formatter:

- Use indexed placeholders such as `%1$s` and `%2$d`.
- A literal percent suffix is `%1$d%`, not `%1$d%%`.
- Use XML entities such as `&apos;` and `&quot;` for punctuation. Android-style apostrophe backslash escapes are displayed literally in shared Compose resources.
- Preserve significant separator spaces with `&#32;`; do not wrap shared string content in double quotes.

Android-only XML still follows normal AAPT escaping rules. `ResourcePreviews.kt` provides offline examples for apostrophes, percentages, plurals, separators and formatted text.

## Dimensions, typography and colors

Shared tokens live under `commonMain/kotlin/com/nibble/app/core/design/`:

- `Dimens.kt`: common spacing, radii, app shell and shared component measurements.
- `Colors.kt`: light/dark palettes and shared color roles.
- `Typography.kt`: font families, text styles and shared component typography.
- `Account*`, `Library*`, `Reader*` and `Dictionary*` files: semantic measurements, typography and color roles specific to those surfaces.
- `HistoryDimens.kt`: navigation history rows and the reader's Undo banner.

Use `Dp` for measurements and `TextUnit` for text sizes. For example, `ClayButton.faceHeight` and `fontSize` accept typed tokens. Reader text scales a typography token directly, keeping size and line height together.

Keep role names meaningful and preserve existing values when extracting them. Equal values may have separate names when their roles need independent adjustment. Normalized drawing geometry and algorithmic thresholds are not spacing resources.

Book cover fallback palettes are plain ARGB values in `core/domain/BookColors.kt`, so book metadata does not depend on the Compose UI color type.

## Haptic feedback

`HapticCue` defines semantic cues; Android and iOS `PlatformHaptics` implementations map them to native feedback. Android uses compatibility fallbacks and default flags that respect system/view preferences, with no vibration permission.

`App` compares store snapshots around UI events through `eventHaptic`, so unchanged selections and invalid reading actions stay silent. Add feedback for a new event in this central policy. For local-only controls, use `LocalAppHaptics.current` after accepting the interaction. Keep shared `tap`, `ClayButton` and `SegmentedControl` free of automatic feedback to avoid duplicates.

The shared emitter coalesces compound actions within 80 milliseconds. Sliders emit once when a changed gesture finishes. Typing, scrolling, passive dismissals and background tasks have no app haptic cue.

## Validation

The extraction was checked with:

```
:composeApp:assembleDebug
:composeApp:testDebugUnitTest
:composeApp:compileCommonMainKotlinMetadata
```

Screen previews and `ResourceFormattingPreview` also verify the rendered copy and token wiring.
