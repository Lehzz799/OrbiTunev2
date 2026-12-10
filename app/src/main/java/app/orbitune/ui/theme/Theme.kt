package app.orbitune.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.orbitune.data.model.AppThemeMode
import app.orbitune.data.model.ThemeAccentMode

@Immutable
data class OrbiTuneColors(
    val mode: AppThemeMode,
    val isLight: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val floatingBarSurface: Color,
    val floatingBarBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val accent: Color,
    val accentSoft: Color,
    val silverBlueGlow: Color,
    val logoForeground: Color,
)

val LocalOrbiTuneColors = staticCompositionLocalOf {
    OrbiTuneColors(
        mode = AppThemeMode.WHITE,
        isLight = true,
        background = WhiteBackground,
        surface = WhiteSurface,
        surfaceElevated = WhiteSurfaceElevated,
        floatingBarSurface = WhiteFloatingBar,
        floatingBarBorder = Color(0x1F000000),
        textPrimary = WhiteTextPrimary,
        textSecondary = WhiteTextSecondary,
        divider = WhiteDivider,
        accent = SilverBluePrimary,
        accentSoft = SilverBlueSoft,
        silverBlueGlow = SilverBlueGlow,
        logoForeground = Color(0xFF10141C),
    )
}

fun themeColorsFor(
    mode: AppThemeMode,
    accentMode: ThemeAccentMode = ThemeAccentMode.DYNAMIC_COVER,
): OrbiTuneColors {
    val base = when (mode) {
        AppThemeMode.WHITE -> OrbiTuneColors(
            mode = mode,
            isLight = true,
            background = WhiteBackground,
            surface = WhiteSurface,
            surfaceElevated = WhiteSurfaceElevated,
            floatingBarSurface = WhiteFloatingBar,
            floatingBarBorder = Color(0x1A6889B8),
            textPrimary = WhiteTextPrimary,
            textSecondary = WhiteTextSecondary,
            divider = WhiteDivider,
            accent = SilverBluePrimary,
            accentSoft = SilverBlueSoft,
            silverBlueGlow = SilverBlueGlow,
            logoForeground = Color(0xFF141821),
        )

        AppThemeMode.CHARCOAL -> OrbiTuneColors(
            mode = mode,
            isLight = false,
            background = CharcoalBackground,
            surface = CharcoalSurface,
            surfaceElevated = CharcoalSurfaceElevated,
            floatingBarSurface = CharcoalFloatingBar,
            floatingBarBorder = Color(0x2EA9CEFF),
            textPrimary = CharcoalTextPrimary,
            textSecondary = CharcoalTextSecondary,
            divider = CharcoalDivider,
            accent = SilverBlueLight,
            accentSoft = Color(0x2A5A9DF8),
            silverBlueGlow = SilverBlueGlow,
            logoForeground = Color(0xFFFFFFFF),
        )

        AppThemeMode.DARK_ORIGINAL -> OrbiTuneColors(
            mode = mode,
            isLight = false,
            background = DarkOrigBackground,
            surface = DarkOrigSurface,
            surfaceElevated = DarkOrigSurfaceElevated,
            floatingBarSurface = DarkOrigFloatingBar,
            floatingBarBorder = Color(0x28A9CEFF),
            textPrimary = DarkOrigTextPrimary,
            textSecondary = DarkOrigTextSecondary,
            divider = DarkOrigDivider,
            accent = SilverBlueLight,
            accentSoft = Color(0x285A9DF8),
            silverBlueGlow = SilverBlueGlow,
            logoForeground = Color(0xFFFFFFFF),
        )

        AppThemeMode.AMOLED -> OrbiTuneColors(
            mode = mode,
            isLight = false,
            background = AmoledBackground,
            surface = AmoledSurface,
            surfaceElevated = AmoledSurfaceElevated,
            floatingBarSurface = AmoledFloatingBar,
            floatingBarBorder = Color(0x2BA9CEFF),
            textPrimary = AmoledTextPrimary,
            textSecondary = AmoledTextSecondary,
            divider = AmoledDivider,
            accent = SilverBlueLight,
            accentSoft = Color(0x265A9DF8),
            silverBlueGlow = SilverBlueGlow,
            logoForeground = Color(0xFFFFFFFF),
        )
    }

    return when (accentMode) {
        ThemeAccentMode.DYNAMIC_COVER -> base
        ThemeAccentMode.LIQUID_SILVER -> base.copy(
            accent = if (base.isLight) Color(0xFF4A73A8) else Color(0xFFD6E7FF),
            accentSoft = if (base.isLight) Color(0x22688BB8) else Color(0x2CDCEBFF),
            floatingBarBorder = if (base.isLight) Color(0x366E8DB6) else Color(0x4ADCEBFF),
            silverBlueGlow = Color(0xFFE3EEFF),
        )
        ThemeAccentMode.MIDNIGHT_ORBIT -> base.copy(
            accent = if (base.isLight) Color(0xFF2B67F6) else Color(0xFF56B4FF),
            accentSoft = if (base.isLight) Color(0x222B67F6) else Color(0x2D4B9CFF),
            floatingBarBorder = if (base.isLight) Color(0x302B67F6) else Color(0x4556B4FF),
            silverBlueGlow = Color(0xFF7AD0FF),
        )
        ThemeAccentMode.NEON_AURORA -> base.copy(
            accent = if (base.isLight) Color(0xFF7A4DFF) else Color(0xFF69E7FF),
            accentSoft = if (base.isLight) Color(0x227A4DFF) else Color(0x2E7B61FF),
            floatingBarBorder = if (base.isLight) Color(0x327A4DFF) else Color(0x4A8C72FF),
            silverBlueGlow = Color(0xFF8C72FF),
        )
    }
}

@Composable
fun OrbiTuneTheme(
    themeMode: AppThemeMode,
    themeAccentMode: ThemeAccentMode = ThemeAccentMode.DYNAMIC_COVER,
    content: @Composable () -> Unit,
) {
    val palette = themeColorsFor(themeMode, themeAccentMode)
    val colorScheme = if (palette.isLight) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.textPrimary,
            secondary = SilverBlueLight,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = Color(0xFF091426),
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.textPrimary,
            secondary = palette.silverBlueGlow,
            background = palette.background,
            onBackground = palette.textPrimary,
            surface = palette.surface,
            onSurface = palette.textPrimary,
            surfaceVariant = palette.surfaceElevated,
            onSurfaceVariant = palette.textSecondary,
            outline = palette.divider,
        )
    }

    CompositionLocalProvider(LocalOrbiTuneColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OrbiTuneTypography,
            content = content,
        )
    }
}
