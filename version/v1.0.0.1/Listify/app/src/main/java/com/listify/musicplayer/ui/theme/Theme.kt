package com.listify.musicplayer.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.listify.musicplayer.domain.models.AccentColorOption
import com.listify.musicplayer.domain.models.AppThemeMode

object ListifyColors {
    // Sophisticated Obsidian Dark Palette
    val DarkBg = Color(0xFF09090D)
    val DarkSurface = Color(0xFF13131A)
    val DarkSurfaceElevated = Color(0xFF1C1C26)
    val DarkSurfaceHighlight = Color(0xFF252533)
    val DarkBorder = Color(0xFF2A2A38)
    val DarkTextPrimary = Color(0xFFF5F5FA)
    val DarkTextSecondary = Color(0xFF9898AC)
    val DarkTextTertiary = Color(0xFF6B6B80)

    // Clean Light Palette
    val LightBg = Color(0xFFF5F6FA)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceElevated = Color(0xFFECEEF5)
    val LightSurfaceHighlight = Color(0xFFE0E3EE)
    val LightBorder = Color(0xFFD9DCE8)
    val LightTextPrimary = Color(0xFF12121A)
    val LightTextSecondary = Color(0xFF5A5A6E)

    val Danger = Color(0xFFFF5A5F)
    val Warning = Color(0xFFFFB020)
    val Success = Color(0xFF1ED798)
}

val ListifyTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 24.sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val ListifyShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ListifyTheme(
    themeMode: AppThemeMode = AppThemeMode.DARK,
    accentOption: AccentColorOption = AccentColorOption.JADE,
    dynamicArtworkColor: Color? = null,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themeMode) {
        AppThemeMode.DARK -> true
        AppThemeMode.LIGHT -> false
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val primary = dynamicArtworkColor ?: Color(accentOption.hex)
    val onPrimary = Color(0xFF071510)

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primary.copy(alpha = 0.18f),
            onPrimaryContainer = primary,
            secondary = primary.copy(alpha = 0.85f),
            onSecondary = onPrimary,
            background = ListifyColors.DarkBg,
            onBackground = ListifyColors.DarkTextPrimary,
            surface = ListifyColors.DarkSurface,
            onSurface = ListifyColors.DarkTextPrimary,
            surfaceVariant = ListifyColors.DarkSurfaceElevated,
            onSurfaceVariant = ListifyColors.DarkTextSecondary,
            outline = ListifyColors.DarkBorder,
            outlineVariant = ListifyColors.DarkSurfaceHighlight,
            error = ListifyColors.Danger,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primary.copy(alpha = 0.15f),
            onPrimaryContainer = primary.copy(alpha = 0.9f),
            secondary = primary,
            onSecondary = Color.White,
            background = ListifyColors.LightBg,
            onBackground = ListifyColors.LightTextPrimary,
            surface = ListifyColors.LightSurface,
            onSurface = ListifyColors.LightTextPrimary,
            surfaceVariant = ListifyColors.LightSurfaceElevated,
            onSurfaceVariant = ListifyColors.LightTextSecondary,
            outline = ListifyColors.LightBorder,
            outlineVariant = ListifyColors.LightSurfaceHighlight,
            error = ListifyColors.Danger,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            window?.let {
                it.statusBarColor = Color.Transparent.toArgb()
                it.navigationBarColor = Color.Transparent.toArgb()
                WindowCompat.getInsetsController(it, view).apply {
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ListifyTypography,
        shapes = ListifyShapes,
        content = content
    )
}
