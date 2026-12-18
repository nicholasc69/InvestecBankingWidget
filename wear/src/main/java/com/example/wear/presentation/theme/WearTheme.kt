package com.example.wear.presentation.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme
import androidx.wear.compose.material3.dynamicColorScheme

/** Primary Investec navy brand color. */
val InvestecNavy = Color(0xFF001B3E)

/** Lighter Investec navy surface accent. */
val InvestecNavyLight = Color(0xFF0A2E5C)

/** Signature Investec gold secondary accent. */
val InvestecGold = Color(0xFFC5A059)

/** High-contrast sky-blue primary accent optimized for dark OLED watch displays. */
val InvestecBlueAccent = Color(0xFF80D4FF)

/** Semantic debit and error indicator color. */
val DebitRed = Color(0xFFFF6B6B)

/** Semantic credit and success indicator color. */
val CreditGreen = Color(0xFF4ADE80)

/** Fallback Material 3 Expressive [ColorScheme] tailored to Investec branding on Wear OS. */
val InvestecWearColorScheme = ColorScheme(
    primary = InvestecBlueAccent,
    primaryDim = Color(0xFF4FB3E8),
    primaryContainer = InvestecNavy,
    onPrimary = Color(0xFF001B3E),
    onPrimaryContainer = Color(0xFFD6E3FF),
    secondary = InvestecGold,
    secondaryDim = Color(0xFFA68544),
    secondaryContainer = Color(0xFF3A2F10),
    onSecondary = Color(0xFF1A1400),
    onSecondaryContainer = Color(0xFFF5DFB0),
    tertiary = CreditGreen,
    tertiaryDim = Color(0xFF22C55E),
    tertiaryContainer = Color(0xFF0F382C),
    onTertiary = Color(0xFF00210E),
    onTertiaryContainer = Color(0xFFA7F3D0),
    surfaceContainerLow = Color(0xFF101827),
    surfaceContainer = Color(0xFF162032),
    surfaceContainerHigh = Color(0xFF1E293B),
    onSurface = Color.White,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF334155),
    background = Color.Black,
    onBackground = Color.White,
    error = DebitRed,
    errorDim = Color(0xFFE05252),
    errorContainer = Color(0xFF3E1A1A),
    onError = Color(0xFF3B0909),
    onErrorContainer = Color(0xFFFFB4AB)
)

/**
 * Root Wear Compose Material 3 theme supporting dynamic watch-face colors when [useDynamicColor]
 * is `true`, falling back to [InvestecWearColorScheme].
 */
@Composable
fun WearBankingTheme(
    useDynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val resolvedScheme = if (useDynamicColor) {
        dynamicColorScheme(context) ?: InvestecWearColorScheme
    } else {
        InvestecWearColorScheme
    }

    MaterialTheme(
        colorScheme = resolvedScheme,
        motionScheme = MotionScheme.standard(),
        content = content
    )
}
