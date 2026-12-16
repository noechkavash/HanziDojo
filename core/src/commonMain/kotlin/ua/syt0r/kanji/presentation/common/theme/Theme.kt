package ua.syt0r.kanji.presentation.common.theme

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.AnimationConstants
import androidx.compose.animation.core.snap
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import ua.syt0r.kanji.presentation.common.resources.string.LocalStrings
import ua.syt0r.kanji.presentation.common.resources.string.getStrings
import ua.syt0r.kanji.presentation.common.ui.LocalOrientation
import ua.syt0r.kanji.presentation.common.ui.Orientation

private val LightThemeColors = lightColorScheme(
    primary = md_theme_light_primary,
    onPrimary = md_theme_light_onPrimary,
    primaryContainer = md_theme_light_primaryContainer,
    onPrimaryContainer = md_theme_light_onPrimaryContainer,
    secondary = md_theme_light_secondary,
    onSecondary = md_theme_light_onSecondary,
    secondaryContainer = md_theme_light_secondaryContainer,
    onSecondaryContainer = md_theme_light_onSecondaryContainer,
    tertiary = md_theme_light_tertiary,
    onTertiary = md_theme_light_onTertiary,
    tertiaryContainer = md_theme_light_tertiaryContainer,
    onTertiaryContainer = md_theme_light_onTertiaryContainer,
    error = md_theme_light_error,
    errorContainer = md_theme_light_errorContainer,
    onError = md_theme_light_onError,
    onErrorContainer = md_theme_light_onErrorContainer,
    background = md_theme_light_background,
    onBackground = md_theme_light_onBackground,
    surface = md_theme_light_surface,
    onSurface = md_theme_light_onSurface,
    surfaceVariant = md_theme_light_surfaceVariant,
    onSurfaceVariant = md_theme_light_onSurfaceVariant,
    surfaceContainerHigh = md_theme_light_surfaceVariant,
    surfaceContainerHighest = md_theme_light_surfaceVariant,
    surfaceDim = lightSurfaceDim,
    outline = md_theme_light_outline,
    outlineVariant = md_theme_light_outline_variant,
    inverseOnSurface = md_theme_light_inverseOnSurface,
    inverseSurface = md_theme_light_inverseSurface,
    inversePrimary = md_theme_light_inversePrimary,
)

private val DarkThemeColors = darkColorScheme(
    primary = md_theme_dark_primary,
    onPrimary = md_theme_dark_onPrimary,
    primaryContainer = md_theme_dark_primaryContainer,
    onPrimaryContainer = md_theme_dark_onPrimaryContainer,
    secondary = md_theme_dark_secondary,
    onSecondary = md_theme_dark_onSecondary,
    secondaryContainer = md_theme_dark_secondaryContainer,
    onSecondaryContainer = md_theme_dark_onSecondaryContainer,
    tertiary = md_theme_dark_tertiary,
    onTertiary = md_theme_dark_onTertiary,
    tertiaryContainer = md_theme_dark_tertiaryContainer,
    onTertiaryContainer = md_theme_dark_onTertiaryContainer,
    error = md_theme_dark_error,
    errorContainer = md_theme_dark_errorContainer,
    onError = md_theme_dark_onError,
    onErrorContainer = md_theme_dark_onErrorContainer,
    background = md_theme_dark_background,
    onBackground = md_theme_dark_onBackground,
    surface = md_theme_dark_surface,
    surfaceDim = darkSurfaceDim,
    onSurface = md_theme_dark_onSurface,
    surfaceVariant = md_theme_dark_surfaceVariant,
    surfaceContainerHighest = md_theme_dark_surfaceVariant,
    onSurfaceVariant = md_theme_dark_onSurfaceVariant,
    outline = md_theme_dark_outline,
    inverseOnSurface = md_theme_dark_inverseOnSurface,
    inverseSurface = md_theme_dark_inverseSurface,
)

private val AmoledThemeColors = DarkThemeColors.copy(
    background = amoled_theme_background,
    surface = amoled_theme_surface,
    surfaceDim = amoledSurfaceDim,
)

private fun eInkColors(
    paper: Color,
    ink: Color,
    tile: Color
) = lightColorScheme(
    primary = ink, onPrimary = paper,
    primaryContainer = ink, onPrimaryContainer = paper,
    secondary = ink, onSecondary = paper,
    secondaryContainer = tile, onSecondaryContainer = ink,
    tertiary = ink, onTertiary = paper,
    tertiaryContainer = tile, onTertiaryContainer = ink,
    error = ink, onError = paper,
    errorContainer = tile, onErrorContainer = ink,
    background = paper, onBackground = ink,
    surface = paper, onSurface = ink,
    surfaceVariant = tile, onSurfaceVariant = ink,
    surfaceContainerHigh = tile, surfaceContainerHighest = tile,
    surfaceDim = paper,
    outline = ink, outlineVariant = ink,
    inverseSurface = ink, inverseOnSurface = paper, inversePrimary = paper,
    surfaceTint = ink
)

private val EInkThemeColors = eInkColors(Color.White, Color.Black, Color(0xFFEAEAEA))
private val EInkInvertedThemeColors = eInkColors(Color.Black, Color.White, Color(0xFF222222))

private fun eInkExtra(ink: Color, soft: Color) = ExtraColorsScheme(
    link = ink, success = ink, pending = soft, due = soft, new = ink
)

private val EInkExtraColors = eInkExtra(Color.Black, Color(0xFF777777))
private val EInkInvertedExtraColors = eInkExtra(Color.White, Color(0xFF999999))

/** True for the e-ink themes: no animations, no ripples, black outlines. */
val LocalEInk = compositionLocalOf { false }

/** Border used on menus and dialogs in the e-ink themes (null otherwise). */
@Composable
fun einkBorder(): BorderStroke? =
    if (LocalEInk.current) BorderStroke(2.dp, MaterialTheme.colorScheme.outline) else null

class ExtraColorsScheme(
    val link: Color,
    val success: Color,
    val pending: Color,
    val due: Color,
    val new: Color
)

val LightExtraColorScheme = ExtraColorsScheme(
    link = lightThemeLinkColor,
    success = lightThemeSuccessColor,
    pending = lightThemePendingColor,
    due = lightThemeDueColor,
    new = lightThemeNewColor
)

val DarkExtraColorScheme = ExtraColorsScheme(
    link = darkThemeLinkColor,
    success = darkThemeSuccessColor,
    pending = darkThemePendingColor,
    due = darkThemeDueColor,
    new = darkThemeNewColor
)

val LocalExtraColors = compositionLocalOf { LightExtraColorScheme }

val MaterialTheme.extraColorScheme: ExtraColorsScheme
    @Composable
    get() = LocalExtraColors.current

@Composable
fun AppTheme(
    useDarkTheme: Boolean = isSystemInDarkTheme(),
    useAmoledTheme: Boolean = false,
    useEInkTheme: Boolean = false,
    orientation: Orientation = Orientation.Portrait,
    content: @Composable () -> Unit
) {
    val (colors, extraColors) = if (useEInkTheme) {
        if (useDarkTheme) EInkInvertedThemeColors to EInkInvertedExtraColors
        else EInkThemeColors to EInkExtraColors
    } else if (useAmoledTheme) {
        AmoledThemeColors to DarkExtraColorScheme
    } else if (!useDarkTheme) {
        LightThemeColors to LightExtraColorScheme
    } else {
        DarkThemeColors to DarkExtraColorScheme
    }

    MaterialTheme(
        colorScheme = colors,
        typography = AppTypography,
        content = {
            CompositionLocalProvider(
                LocalExtraColors provides extraColors,
                LocalEInk provides useEInkTheme,
                LocalIndication provides (if (useEInkTheme) NoIndication else LocalIndication.current),
                LocalOrientation provides orientation,
                LocalStrings provides getStrings(),
                LocalTextSelectionColors provides neutralTextSelectionColors()
            ) {
                content()
            }
        }
    )
}

@Composable
private fun neutralTextSelectionColors() = TextSelectionColors(
    handleColor = MaterialTheme.colorScheme.onSurface,
    backgroundColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
)

@Composable
fun ButtonDefaults.neutralButtonColors(): ButtonColors {
    return MaterialTheme.colorScheme.run {
        buttonColors(
            containerColor = surfaceVariant,
            contentColor = onSurfaceVariant
        )
    }
}

@Composable
fun ButtonDefaults.neutralTextButtonColors(): ButtonColors {
    return MaterialTheme.colorScheme.run {
        textButtonColors(
            contentColor = onSurface
        )
    }
}


@Composable
fun TextFieldDefaults.neutralColors(): TextFieldColors = MaterialTheme.colorScheme.run {
    val labelColor = onSurface.copy(alpha = 0.4f)
    colors(
        unfocusedIndicatorColor = Color.Transparent,
        focusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        unfocusedLabelColor = labelColor,
        focusedLabelColor = labelColor,
        disabledLabelColor = labelColor,
        cursorColor = onSurface
    )
}

@Composable
fun ListItemDefaults.errorColors(): ListItemColors {
    return colors(
        containerColor = MaterialTheme.colorScheme.errorContainer,
        headlineColor = MaterialTheme.colorScheme.onErrorContainer,
        supportingColor = MaterialTheme.colorScheme.onErrorContainer,
        leadingIconColor = MaterialTheme.colorScheme.onErrorContainer,
        trailingIconColor = MaterialTheme.colorScheme.onErrorContainer
    )
}

fun snapSizeTransform(): SizeTransform = SizeTransform() { _, _ -> snap() }

fun snapToBiggerSizeTransform(
    snapToSmallerContainerDelay: Int = AnimationConstants.DefaultDurationMillis
): SizeTransform = SizeTransform { initial, target ->
    if (target.width > initial.width || target.height > initial.height) snap()
    else snap(snapToSmallerContainerDelay)
}

fun <S> snapToBiggerContainerCrossfadeTransitionSpec(
    snapToSmallerContainerDelay: Int = AnimationConstants.DefaultDurationMillis
): AnimatedContentTransitionScope<S>.() -> ContentTransform = {
    fadeIn() togetherWith fadeOut() using snapToBiggerSizeTransform(snapToSmallerContainerDelay)
}


/** Indication that draws nothing (no ripple / press flash), for e-ink screens. */
private object NoIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() = drawContent()
        }
    override fun equals(other: Any?) = other === this
    override fun hashCode() = -1
}
