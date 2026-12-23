package com.asnproject.asnpdf.ui.theme

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationInstance
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.LocalRippleTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.RippleTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.asnproject.asnpdf.R

private val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold)
)

/** Token warna. `panel` = kartu dan dialog, `chip` = tombol sekunder dan item terpilih. */
private data class Palette(
    val bg: Color,
    val panel: Color,
    val line: Color,
    val ink: Color,
    val sub: Color,
    val mute: Color,
    val accent: Color,
    val onAccent: Color,
    val chip: Color,
    val scrim: Color,
    val error: Color
)

private val DarkPalette = Palette(
    bg = Color(0xFF121214),
    panel = Color(0xFF1C1C1F),
    line = Color(0xFF3A3A40),
    ink = Color(0xFFE4E4E7),
    sub = Color(0xFFA1A1AA),
    mute = Color(0xFFA1A1AA),
    accent = Color(0xFFF4F4F5),
    onAccent = Color(0xFF121214),
    chip = Color(0xFF27272A),
    scrim = Color(0xB3121214),
    error = Color(0xFFD98383)
)

/** Warna kertas halaman PDF; tetap putih karena bagian dari dokumen. */
val PaperWhite = Color.White

private fun Palette.toColorScheme(base: ColorScheme) = base.copy(
    primary = accent,
    onPrimary = onAccent,
    primaryContainer = chip,
    onPrimaryContainer = ink,
    secondaryContainer = chip,
    onSecondaryContainer = ink,
    background = bg,
    onBackground = ink,
    surface = bg,
    onSurface = ink,
    surfaceVariant = panel,
    onSurfaceVariant = sub,
    surfaceContainer = panel,
    surfaceContainerHigh = panel,
    surfaceTint = Color.Transparent,
    outline = Color(0xFF71717A),
    outlineVariant = line,
    scrim = scrim,
    error = error,
    onError = panel
)

private val DarkColors = DarkPalette.toColorScheme(darkColorScheme())

private val LocalMute = staticCompositionLocalOf { DarkPalette.mute }

/** Warna teks tersier (caption, label kecil). */
val MaterialTheme.mute: Color
    @Composable
    @ReadOnlyComposable
    get() = LocalMute.current

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = Poppins,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight
)

private val AppTypography = Typography(
    headlineMedium = style(26, 34, FontWeight.SemiBold),
    headlineSmall = style(24, 32, FontWeight.SemiBold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.Medium),
    labelMedium = style(12, 16, FontWeight.Normal)
)

private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

/** Tanpa efek ripple: umpan balik sentuh memakai `pressFeedback`. */
private object NoIndication : Indication {
    private object Instance : IndicationInstance {
        override fun ContentDrawScope.drawIndication() = drawContent()
    }

    @Composable
    override fun rememberUpdatedInstance(interactionSource: InteractionSource): IndicationInstance = Instance
}

@Immutable
private object NoRippleTheme : RippleTheme {
    @Composable
    override fun defaultColor(): Color = Color.Unspecified

    @Composable
    override fun rippleAlpha(): RippleAlpha = RippleAlpha(0f, 0f, 0f, 0f)
}

/** Aplikasi hanya memiliki tema gelap. */
@Composable
fun AsnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColors,
        typography = AppTypography,
        shapes = AppShapes
    ) {
        // Harus di dalam MaterialTheme: MaterialTheme menyetel ulang LocalIndication/LocalRippleTheme.
        CompositionLocalProvider(
            LocalMute provides DarkPalette.mute,
            LocalIndication provides NoIndication,
            LocalRippleTheme provides NoRippleTheme,
            content = content
        )
    }
}
