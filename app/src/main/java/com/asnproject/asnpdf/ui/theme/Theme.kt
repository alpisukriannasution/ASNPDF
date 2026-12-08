package com.asnproject.asnpdf.ui.theme

import androidx.compose.foundation.Indication
import androidx.compose.foundation.IndicationInstance
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.ripple.LocalRippleTheme
import androidx.compose.material.ripple.RippleAlpha
import androidx.compose.material.ripple.RippleTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.asnproject.asnpdf.R

private val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold)
)

private val Colors = darkColorScheme(
    primary = Color(0xFFC9CCD6),
    onPrimary = Color(0xFF16171A),
    primaryContainer = Color(0xFF2E3038),
    onPrimaryContainer = Color(0xFFE8E9EC),
    secondary = Color(0xFFAEB4C6),
    onSecondary = Color(0xFF16171A),
    background = Color(0xFF121315),
    onBackground = Color(0xFFE8E9EC),
    surface = Color(0xFF1C1D21),
    onSurface = Color(0xFFE8E9EC),
    surfaceVariant = Color(0xFF222328),
    onSurfaceVariant = Color(0xFFA6A8B0),
    outline = Color(0xFF3A3B42),
    outlineVariant = Color(0xFF2C2D33),
    error = Color(0xFFD98383),
    onError = Color(0xFF16171A),
    errorContainer = Color(0xFF3A2528),
    onErrorContainer = Color(0xFFF2B8B8)
)

private fun style(size: Int, line: Int, weight: FontWeight) = TextStyle(
    fontFamily = Manrope,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = weight
)

private val AppTypography = Typography(
    headlineLarge = style(32, 40, FontWeight.Bold),
    headlineMedium = style(26, 34, FontWeight.Bold),
    titleLarge = style(20, 28, FontWeight.SemiBold),
    titleMedium = style(16, 24, FontWeight.SemiBold),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 16, FontWeight.SemiBold),
    labelSmall = style(11, 16, FontWeight.Medium)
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

@Composable
fun AsnTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = Colors,
        typography = AppTypography,
        shapes = AppShapes
    ) {
        // Harus di dalam MaterialTheme: MaterialTheme menyetel ulang LocalIndication/LocalRippleTheme.
        CompositionLocalProvider(
            LocalIndication provides NoIndication,
            LocalRippleTheme provides NoRippleTheme,
            content = content
        )
    }
}
