package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = GoldAccent,
    onPrimary = Color(0xFF1F1600),
    primaryContainer = Color(0xFF4A3800),
    onPrimaryContainer = ChampagneGleam,
    secondary = RoseGoldLux,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF381B21),
    onSecondaryContainer = MatrimonyRoseLight,
    tertiary = Color(0xFF9E7BB5),
    background = OnyxBackground,
    surface = OnyxSurface,
    onBackground = Color(0xFFF3EFEA),
    onSurface = Color(0xFFF3EFEA),
    surfaceVariant = Color(0xFF2D2636),
    onSurfaceVariant = Color(0xFFC7BDD1)
)

private val LightColorScheme = lightColorScheme(
    primary = MatrimonyBurgundy,
    onPrimary = Color.White,
    primaryContainer = MatrimonyRoseLight,
    onPrimaryContainer = MatrimonyRoseDark,
    secondary = GoldAccent,
    onSecondary = Color(0xFF2A1C00),
    secondaryContainer = GoldLight,
    onSecondaryContainer = GoldDark,
    tertiary = RoyalPurple,
    background = BackgroundPearl,
    surface = SurfaceCream,
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    surfaceVariant = BorderSubtle,
    onSurfaceVariant = TextSecondary
)

@Composable
fun BandhanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    BandhanTheme(darkTheme = darkTheme, content = content)
}
