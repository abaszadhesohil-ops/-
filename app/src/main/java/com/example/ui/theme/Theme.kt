package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vazhehchin.game.domain.ActiveEventStatus

val LocalActiveEvent = staticCompositionLocalOf<ActiveEventStatus?> { null }

private val BaseVazhehChinColorScheme = darkColorScheme(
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
    outlineVariant = Color(0xFF735B3D),
    error = CrimsonSoft,
    onError = WarmIvory,
    errorContainer = CrimsonDark,
    onErrorContainer = WarmIvory,
)

private fun buildColorScheme(activeEvent: ActiveEventStatus?): ColorScheme {
    val ev = activeEvent?.event?.palette ?: return BaseVazhehChinColorScheme
    return BaseVazhehChinColorScheme.copy(
        primary = ev.accentPrimary,
        primaryContainer = ev.secondaryDark,
        onPrimaryContainer = ev.accentBright,
        secondary = ev.secondaryBright,
        secondaryContainer = ev.secondaryDark,
        onSecondaryContainer = ev.accentBright,
        outline = ev.accentPrimary.copy(alpha = 0.72f),
    )
}

private val VazhehChinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VazhehChinTheme(
    textScale: Float = 1f,
    activeEvent: ActiveEventStatus? = null,
    content: @Composable () -> Unit,
) {
    val clampedScale = textScale.coerceIn(0.85f, 1.3f)
    CompositionLocalProvider(
        LocalLayoutDirection provides LayoutDirection.Rtl,
        LocalActiveEvent provides activeEvent,
    ) {
        MaterialTheme(
            colorScheme = buildColorScheme(activeEvent),
            typography = buildAppTypography(clampedScale),
            shapes = VazhehChinShapes,
            content = content,
        )
    }
}
