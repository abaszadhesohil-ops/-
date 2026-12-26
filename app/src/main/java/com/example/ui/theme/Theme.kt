package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val VazhehChinColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = CharcoalDeep,
    primaryContainer = WalnutWarm,
    onPrimaryContainer = GoldBright,
    secondary = SagePrimary,
    onSecondary = CharcoalDeep,
    secondaryContainer = SageDark,
    onSecondaryContainer = SageBright,
    tertiary = TurquoiseMist,
    onTertiary = CharcoalDeep,
    background = CharcoalDeep,
    onBackground = WarmIvory,
    surface = CharcoalSurface,
    onSurface = WarmIvory,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = WarmSand,
    surfaceContainerLowest = CharcoalDeep,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = CharcoalCard,
    surfaceContainerHigh = CharcoalCardHigh,
    surfaceContainerHighest = WalnutDark,
    outline = BronzeBorder,
    outlineVariant = Color(0xFF473928),
    error = CrimsonSoft,
    onError = WarmIvory,
    errorContainer = CrimsonDark,
    onErrorContainer = WarmIvory,
)

private val VazhehChinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VazhehChinTheme(
    textScale: Float = 1f,
    content: @Composable () -> Unit,
) {
    val clampedScale = textScale.coerceIn(0.85f, 1.3f)
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = VazhehChinColorScheme,
            typography = buildAppTypography(clampedScale),
            shapes = VazhehChinShapes,
            content = content,
        )
    }
}
