package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val HardwareColorScheme = darkColorScheme(
    primary = LedActiveOrange,
    onPrimary = AmoledBlack,
    secondary = TelemetryOrange,
    onSecondary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextOffWhite,
    surface = CarbonWeaveDark,
    onSurface = TextOffWhite,
    surfaceVariant = ButtonBottomGradient,
    onSurfaceVariant = TextMutedGray,
    outline = ButtonBorderColor
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = HardwareColorScheme,
        typography = Typography,
        content = content
    )
}
