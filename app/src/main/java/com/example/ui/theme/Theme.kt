package com.example.ui.theme

import android.app.Activity
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.AppLanguage
import java.util.Locale

private val MonochromeLightScheme = lightColorScheme(
    primary = MonoInk,
    onPrimary = MonoPureWhite,
    primaryContainer = MonoInk,
    onPrimaryContainer = MonoPureWhite,
    secondary = MonoSlateDark,
    onSecondary = MonoPureWhite,
    secondaryContainer = MonoStone,
    onSecondaryContainer = MonoInk,
    tertiary = MonoCharcoal,
    onTertiary = MonoPureWhite,
    tertiaryContainer = MonoPebble,
    onTertiaryContainer = MonoInk,
    background = MonoPaper,
    onBackground = MonoInk,
    surface = MonoPureWhite,
    onSurface = MonoInk,
    surfaceVariant = MonoStone,
    onSurfaceVariant = MonoSlateDark,
    surfaceContainerLowest = MonoPureWhite,
    surfaceContainerLow = MonoPureWhite,
    surfaceContainer = MonoPureWhite,
    surfaceContainerHigh = MonoStone,
    outline = MonoBorderLight,
    outlineVariant = MonoPebble,
    error = DraftCrimson,
    onError = MonoPureWhite,
    errorContainer = DraftCrimsonLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val MonochromeDarkScheme = darkColorScheme(
    primary = MonoPureWhite,
    onPrimary = MonoBlack,
    primaryContainer = MonoPureWhite,
    onPrimaryContainer = MonoBlack,
    secondary = MonoPebble,
    onSecondary = MonoBlack,
    secondaryContainer = MonoGraphite,
    onSecondaryContainer = MonoPureWhite,
    tertiary = MonoSlateLight,
    onTertiary = MonoBlack,
    tertiaryContainer = MonoGraphite,
    onTertiaryContainer = MonoPureWhite,
    background = MonoBlack,
    onBackground = MonoPureWhite,
    surface = MonoObsidian,
    onSurface = MonoPureWhite,
    surfaceVariant = MonoCharcoal,
    onSurfaceVariant = MonoSlateLight,
    surfaceContainerLowest = MonoBlack,
    surfaceContainerLow = MonoObsidian,
    surfaceContainer = MonoCharcoal,
    surfaceContainerHigh = MonoGraphite,
    outline = MonoBorderDark,
    outlineVariant = MonoCharcoal,
    error = Color(0xFFF87171),
    onError = MonoBlack,
    errorContainer = DraftCrimsonDarkBg,
    onErrorContainer = Color(0xFFFECACA)
)

val EventStructShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
private fun animateMonochromeScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 260)
    val primary by animateColorAsState(target.primary, spec, label = "primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer")
    val background by animateColorAsState(target.background, spec, label = "background")
    val onBackground by animateColorAsState(target.onBackground, spec, label = "onBackground")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "onSurface")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, spec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, spec, label = "surfaceContainerHigh")
    val outline by animateColorAsState(target.outline, spec, label = "outline")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        outline = outline
    )
}

@Composable
fun EventStructTheme(
    language: AppLanguage = AppLanguage.ENGLISH,
    darkMonochrome: Boolean = false,
    content: @Composable () -> Unit
) {
    val baseContext = LocalContext.current
    val localizedContext = remember(baseContext, language) {
        val locale = Locale.forLanguageTag(language.isoCode)
        Locale.setDefault(locale)
        val config = Configuration(baseContext.resources.configuration).apply {
            setLocale(locale)
        }
        val configContext = baseContext.createConfigurationContext(config)
        object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = configContext.resources
        }
    }
    val localizedConfiguration = remember(localizedContext) {
        localizedContext.resources.configuration
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (baseContext as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !darkMonochrome
                    isAppearanceLightNavigationBars = !darkMonochrome
                }
            }
        }
    }

    val targetScheme = if (darkMonochrome) MonochromeDarkScheme else MonochromeLightScheme
    val animatedScheme = animateMonochromeScheme(targetScheme)
    val cadColors = if (darkMonochrome) DarkMonochromeCadColors else LightMonochromeCadColors

    val typography = remember(language) {
        buildEventStructTypography(isGujarati = language == AppLanguage.GUJARATI)
    }

    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedConfiguration,
        LocalCadColors provides cadColors
    ) {
        MaterialTheme(
            colorScheme = animatedScheme,
            typography = typography,
            shapes = EventStructShapes,
            content = content
        )
    }
}
