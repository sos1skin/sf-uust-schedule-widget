package ru.uust.vr11.schedule.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Нейтральная основа стекла и резервная палитра Android 8–11. */
private val ClearLight = lightColorScheme(
    primary = Color(0xFF3F3F3F),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE4E4E6),
    onPrimaryContainer = Color(0xFF19191A),
    secondary = Color(0xFF515153),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECECEE),
    onSecondaryContainer = Color(0xFF232325),
    tertiary = Color(0xFF535355),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE7E7E9),
    onTertiaryContainer = Color(0xFF252527),
    background = Color(0xFFF6F6F6),
    onBackground = Color(0xFF19191A),
    surface = Color(0xFFFCFCFC),
    onSurface = Color(0xFF19191A),
    surfaceVariant = Color(0xFFF4F4F5),
    onSurfaceVariant = Color(0xFF4D4D51),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8F8F9),
    surfaceContainer = Color(0xFFF0F0F2),
    surfaceContainerHigh = Color(0xFFEBEBED),
    surfaceContainerHighest = Color(0xFFE4E4E6),
    surfaceBright = Color(0xFFFCFCFC),
    surfaceDim = Color(0xFFDDDDDF),
    outline = Color(0xFF747478),
    outlineVariant = Color(0xFFD1D1D4),
    inverseSurface = Color(0xFF303032),
    inverseOnSurface = Color(0xFFF6F6F6),
    inversePrimary = Color(0xFFD0D0D3),
    surfaceTint = Color(0xFF3F3F3F),
)

private val SmokeDark = darkColorScheme(
    primary = Color(0xFFE8E8EA),
    onPrimary = Color(0xFF202022),
    primaryContainer = Color(0xFF39393B),
    onPrimaryContainer = Color(0xFFF8F8F9),
    secondary = Color(0xFFD3D3D6),
    onSecondary = Color(0xFF222224),
    secondaryContainer = Color(0xFF2C2C30),
    onSecondaryContainer = Color(0xFFF5F5F6),
    tertiary = Color(0xFFCBCBCE),
    onTertiary = Color(0xFF272729),
    tertiaryContainer = Color(0xFF353538),
    onTertiaryContainer = Color(0xFFF3F3F4),
    background = Color(0xFF0B0B0C),
    onBackground = Color(0xFFFAFAFB),
    surface = Color(0xFF171719),
    onSurface = Color(0xFFFAFAFB),
    surfaceVariant = Color(0xFF222224),
    onSurfaceVariant = Color(0xFFB9B9BE),
    surfaceContainerLowest = Color(0xFF101011),
    surfaceContainerLow = Color(0xFF1B1B1D),
    surfaceContainer = Color(0xFF222224),
    surfaceContainerHigh = Color(0xFF2A2A2D),
    surfaceContainerHighest = Color(0xFF323235),
    surfaceBright = Color(0xFF37373B),
    surfaceDim = Color(0xFF171719),
    outline = Color(0xFF85858C),
    outlineVariant = Color(0xFF3B3B40),
    inverseSurface = Color(0xFFF0F0F2),
    inverseOnSurface = Color(0xFF212123),
    inversePrimary = Color(0xFF444448),
    surfaceTint = Color(0xFFDFDFE2),
)

internal fun journalColorScheme(dark: Boolean): ColorScheme = if (dark) SmokeDark else ClearLight

/**
 * У стеклянных поверхностей нейтральная основа, а активное управление
 * берёт акцент и его парные роли из системного оформления. Цвет настраиваемого
 * стекла применяется его отрисовкой, не заменяя цвет текста или кнопок.
 */
internal fun glassColorScheme(
    dark: Boolean,
    system: ColorScheme = journalColorScheme(dark),
): ColorScheme {
    val base = journalColorScheme(dark)
    val primary = readableMuted(system.primary, base.surfaceContainerHighest)
    val secondary = readableMuted(system.secondary, base.surfaceContainerHighest)
    return base.copy(
        primary = primary,
        onPrimary = readableMuted(system.onPrimary, primary),
        primaryContainer = system.primaryContainer,
        onPrimaryContainer = readableMuted(system.onPrimaryContainer, system.primaryContainer),
        secondary = secondary,
        onSecondary = readableMuted(system.onSecondary, secondary),
        secondaryContainer = system.secondaryContainer,
        onSecondaryContainer = readableMuted(system.onSecondaryContainer, system.secondaryContainer),
        tertiary = system.tertiary,
        onTertiary = readableMuted(system.onTertiary, system.tertiary),
        tertiaryContainer = system.tertiaryContainer,
        onTertiaryContainer = readableMuted(system.onTertiaryContainer, system.tertiaryContainer),
        inversePrimary = system.inversePrimary,
        error = system.error,
        onError = system.onError,
        errorContainer = system.errorContainer,
        onErrorContainer = system.onErrorContainer,
    )
}

private val BaseTypography = Typography()

internal val JournalTypography = BaseTypography.copy(
    headlineMedium = BaseTypography.headlineMedium.copy(
        fontSize = 36.sp, lineHeight = 41.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1.1).sp,
    ),
    headlineSmall = BaseTypography.headlineSmall.copy(
        fontSize = 24.sp, lineHeight = 29.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.45).sp,
    ),
    titleLarge = BaseTypography.titleLarge.copy(
        fontSize = 20.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = BaseTypography.titleMedium.copy(
        fontWeight = FontWeight.SemiBold, lineHeight = 22.sp, letterSpacing = (-0.2).sp,
    ),
    titleSmall = BaseTypography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    bodySmall = BaseTypography.bodySmall.copy(fontSize = 13.sp, lineHeight = 18.sp),
)

internal val JournalShapes = Shapes(
    extraSmall = RoundedCornerShape(7.dp),
    small = RoundedCornerShape(11.dp),
    medium = RoundedCornerShape(15.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
