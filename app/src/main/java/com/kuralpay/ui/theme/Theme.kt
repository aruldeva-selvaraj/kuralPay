package com.kuralpay.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = KuralGreen40,
    onPrimary = Color.White,
    primaryContainer = KuralGreenContainerLight,
    onPrimaryContainer = Color(0xFF002115),
    secondary = KuralAmber40,
    onSecondary = Color.White,
    secondaryContainer = KuralAmberContainerLight,
    onSecondaryContainer = Color(0xFF2B1700),
    background = KuralBackgroundLight,
    surface = KuralSurfaceLight,
    error = KuralError40,
)

private val DarkColors = darkColorScheme(
    primary = KuralGreen80,
    onPrimary = Color(0xFF003826),
    primaryContainer = KuralGreenContainerDark,
    onPrimaryContainer = KuralGreenContainerLight,
    secondary = KuralAmber80,
    onSecondary = Color(0xFF482900),
    secondaryContainer = KuralAmberContainerDark,
    onSecondaryContainer = KuralAmberContainerLight,
    background = KuralBackgroundDark,
    surface = KuralSurfaceDark,
    error = KuralError80,
)

/**
 * Kural Pay theme. Uses Material You dynamic colors on Android 12+ and falls back
 * to the brand green/amber palette on older versions.
 */
@Composable
fun KuralPayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = KuralTypography,
        content = content,
    )
}
