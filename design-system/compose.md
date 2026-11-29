# Jetpack Compose

Tend is built in Kotlin with Jetpack Compose and Material 3. This section maps the tokens onto `MaterialTheme`, so the app and this reference never drift. Regenerate this code whenever `tokens.json` changes.

## Colour schemes

Generated from the system roles in `tokens.json`. Use roles through `MaterialTheme.colorScheme`, never raw hex in composables.

```kotlin
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

val TendLightColors = lightColorScheme(
    primary = Color(0xFF43614D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E3CC),
    onPrimaryContainer = Color(0xFF203026),
    secondary = Color(0xFF67716B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9DDD3),
    onSecondaryContainer = Color(0xFF282F2A),
    tertiary = Color(0xFF90582E),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFEED1B3),
    onTertiaryContainer = Color(0xFF4A2614),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    surface = Color(0xFFF3F6EE),
    onSurface = Color(0xFF0F1713),
    onSurfaceVariant = Color(0xFF525C55),
    outline = Color(0xFF67716B),
    outlineVariant = Color(0xFFBEC5B8),
    inverseSurface = Color(0xFF203026),
    inverseOnSurface = Color(0xFFF3F6EE),
    inversePrimary = Color(0xFFA2BF98),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFFE4EBDB),
    surfaceBright = Color(0xFFF3F6EE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F4EB),
    surfaceContainer = Color(0xFFEFF3E8),
    surfaceContainerHigh = Color(0xFFECF1E5),
    surfaceContainerHighest = Color(0xFFE9EFE2),
    surfaceTint = Color(0xFF43614D),
)

val TendDarkColors = darkColorScheme(
    primary = Color(0xFFA2BF98),
    onPrimary = Color(0xFF203026),
    primaryContainer = Color(0xFF43614D),
    onPrimaryContainer = Color(0xFFF3F6EE),
    secondary = Color(0xFFA6B1A3),
    onSecondary = Color(0xFF282F2A),
    secondaryContainer = Color(0xFF525C55),
    onSecondaryContainer = Color(0xFFF5F6F3),
    tertiary = Color(0xFFDBAF85),
    onTertiary = Color(0xFF4A2614),
    tertiaryContainer = Color(0xFF90582E),
    onTertiaryContainer = Color(0xFFFBF1E6),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    surface = Color(0xFF0F1713),
    onSurface = Color(0xFFF3F6EE),
    onSurfaceVariant = Color(0xFFA6B1A3),
    outline = Color(0xFF959A97),
    outlineVariant = Color(0xFF525C55),
    inverseSurface = Color(0xFFF3F6EE),
    inverseOnSurface = Color(0xFF0F1713),
    inversePrimary = Color(0xFF43614D),
    scrim = Color(0xFF000000),
    surfaceDim = Color(0xFF0F1713),
    surfaceBright = Color(0xFF2A3F32),
    surfaceContainerLowest = Color(0xFF040806),
    surfaceContainerLow = Color(0xFF16221C),
    surfaceContainer = Color(0xFF1B2820),
    surfaceContainerHigh = Color(0xFF203026),
    surfaceContainerHighest = Color(0xFF26392D),
    surfaceTint = Color(0xFFA2BF98),
)
```

Tend uses its own palette, not dynamic colour: pass these schemes directly and skip `dynamicLightColorScheme`, so the calm green stays recognisable.

## Typography

Young Serif for Display and Headline, Figtree for everything else, both via Android downloadable fonts (Google Fonts provider).

```kotlin
val YoungSerif = FontFamily(
    Font(googleFont = GoogleFont("Young Serif"), fontProvider = provider, weight = FontWeight.Normal),
)

val Figtree = FontFamily(
    Font(googleFont = GoogleFont("Figtree"), fontProvider = provider, weight = FontWeight.Normal),
    Font(googleFont = GoogleFont("Figtree"), fontProvider = provider, weight = FontWeight.Medium),
)

private val base = Typography()
val TendTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = YoungSerif),
    displayMedium = base.displayMedium.copy(fontFamily = YoungSerif),
    displaySmall = base.displaySmall.copy(fontFamily = YoungSerif),
    headlineLarge = base.headlineLarge.copy(fontFamily = YoungSerif),
    headlineMedium = base.headlineMedium.copy(fontFamily = YoungSerif),
    headlineSmall = base.headlineSmall.copy(fontFamily = YoungSerif),
    titleLarge = base.titleLarge.copy(fontFamily = Figtree),
    titleMedium = base.titleMedium.copy(fontFamily = Figtree),
    titleSmall = base.titleSmall.copy(fontFamily = Figtree),
    bodyLarge = base.bodyLarge.copy(fontFamily = Figtree),
    bodyMedium = base.bodyMedium.copy(fontFamily = Figtree),
    bodySmall = base.bodySmall.copy(fontFamily = Figtree),
    labelLarge = base.labelLarge.copy(fontFamily = Figtree),
    labelMedium = base.labelMedium.copy(fontFamily = Figtree),
    labelSmall = base.labelSmall.copy(fontFamily = Figtree),
)
```

The sizes, line heights and tracking are M3's defaults, which `tokens.json` mirrors. Young Serif has a single weight, so leave Display and Headline at `FontWeight.Normal`.

## Shapes

The increased and extra-extra-large slots come from the M3 Expressive APIs in Material 3 for Compose 1.4 and later, which may need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`. On older versions, keep the five standard slots and use the other radii directly.

```kotlin
val TendShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    largeIncreased = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
    extraLargeIncreased = RoundedCornerShape(32.dp),
    extraExtraLarge = RoundedCornerShape(48.dp),
)
```

## Theme

```kotlin
@Composable
fun TendTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) TendDarkColors else TendLightColors,
        typography = TendTypography,
        shapes = TendShapes,
        content = content,
    )
}
```

## Grain

Generate one 240px noise tile at startup (or ship it as a PNG), then draw it over container surfaces: at most 3.5% dark specks in light, 3% pale specks in dark. On API 33+ an AGSL `RuntimeShader` can draw the same noise without a bitmap. Keep it off buttons and other controls.

```kotlin
fun Modifier.grain(tile: ImageBitmap, dark: Boolean) = drawWithContent {
    drawContent()
    drawRect(
        brush = ShaderBrush(ImageShader(tile, TileMode.Repeated, TileMode.Repeated)),
        alpha = if (dark) 0.03f else 0.035f,
    )
}
```

The tile holds the speck colour (near-ink in light, near-mist in dark) with noise in its alpha channel; the `alpha` here sets the strongest speck. Contrast is audited up to 5% and 4%, so there's headroom but no need to go higher.

## Widgets (Glance)

Glance widgets read the same schemes through `GlanceTheme` with `ColorProviders(light = TendLightColors, dark = TendDarkColors)`. Widgets use `surface-container-lowest` as their background, with the grain as a tiled background image and `corner-extra-large` corners. On Android 12+ the launcher clips widget corners to its own radius, so treat 28dp as the target, not a guarantee.
