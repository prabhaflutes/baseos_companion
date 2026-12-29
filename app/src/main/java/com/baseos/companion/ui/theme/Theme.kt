package com.baseos.companion.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val BaseOsColorScheme = lightColorScheme(
    primary = BaseOsColors.ForestGreen,
    onPrimary = Color.White,
    primaryContainer = BaseOsColors.ForestGreenSoft,
    onPrimaryContainer = BaseOsColors.MintBannerText,
    secondary = BaseOsColors.InkPrimary,
    onSecondary = Color.White,
    background = BaseOsColors.BgWarm,
    onBackground = BaseOsColors.InkPrimary,
    surface = BaseOsColors.SurfaceCard,
    onSurface = BaseOsColors.InkPrimary,
    surfaceVariant = BaseOsColors.SurfaceTonal,
    onSurfaceVariant = BaseOsColors.InkSecondary,
    outline = BaseOsColors.BorderSubtle,
    outlineVariant = BaseOsColors.BorderStrong,
    error = BaseOsColors.SosRed,
    onError = Color.White
)

@Composable
fun BaseOsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BaseOsColorScheme,
        typography = BaseOsTypography,
        content = content
    )
}
