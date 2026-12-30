package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeMode

private val StudioDarkColorScheme = darkColorScheme(
    primary = ElectricViolet,
    onPrimary = Color(0xFF14082E),
    primaryContainer = VioletContainer,
    onPrimaryContainer = OnVioletContainer,
    secondary = SapphireBlue,
    onSecondary = Color(0xFF061630),
    secondaryContainer = BlueContainer,
    onSecondaryContainer = OnBlueContainer,
    tertiary = ElectricCyan,
    onTertiary = Color(0xFF042030),
    background = ObsidianBlack,
    onBackground = StudioWhite,
    surface = DeepPlum,
    onSurface = StudioWhite,
    surfaceVariant = StudioSurface,
    onSurfaceVariant = StudioMuted,
    surfaceContainerLowest = ObsidianBlack,
    surfaceContainerLow = DeepPlum,
    surfaceContainer = StudioSurface,
    surfaceContainerHigh = StudioSurfaceHigh,
    surfaceContainerHighest = StudioSurfaceHighest,
    outline = StudioOutline,
    outlineVariant = StudioOutlineSubtle,
    error = StudioRose,
    onError = Color(0xFF2D0610),
    errorContainer = StudioRoseContainer,
    onErrorContainer = Color(0xFFFFD9E0)
)

private val MidnightPureDarkColorScheme = StudioDarkColorScheme.copy(
    background = Color(0xFF030206),
    surface = Color(0xFF080611),
    surfaceContainerLowest = Color(0xFF000000),
    surfaceContainerLow = Color(0xFF080611),
    surfaceContainer = Color(0xFF100C1E)
)

private val StudioLightColorScheme = lightColorScheme(
    primary = LightStudioPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEAE0FF),
    onPrimaryContainer = Color(0xFF240B59),
    secondary = LightStudioSecondary,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE8FF),
    onSecondaryContainer = Color(0xFF092459),
    tertiary = Color(0xFF0284C7),
    background = LightStudioBackground,
    onBackground = LightStudioText,
    surface = LightStudioSurface,
    onSurface = LightStudioText,
    surfaceVariant = LightStudioSurfaceHigh,
    onSurfaceVariant = LightStudioMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3EFFB),
    surfaceContainer = LightStudioSurfaceHigh,
    surfaceContainerHigh = Color(0xFFE5DEF4),
    surfaceContainerHighest = Color(0xFFDAD1EE),
    outline = LightStudioOutline,
    outlineVariant = Color(0xFFE3DCF2)
)

val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun PersonallyMusicTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK, ThemeMode.MIDNIGHT -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val colorScheme = when {
        themeMode == ThemeMode.MIDNIGHT -> MidnightPureDarkColorScheme
        useDark -> StudioDarkColorScheme
        else -> StudioLightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = StudioShapes,
        content = content
    )
}
