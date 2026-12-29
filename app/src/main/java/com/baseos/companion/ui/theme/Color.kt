package com.baseos.companion.ui.theme

import androidx.compose.ui.graphics.Color

object BaseOsColors {
    // Core Dieter Rams warm paper + hardware surfaces
    val BgWarm = Color(0xFFF5F4EF)
    val SurfaceCard = Color(0xFFFFFFFF)
    val SurfaceTonal = Color(0xFFF0EEE8)
    val BorderSubtle = Color(0xFFE5E3DC)
    val BorderStrong = Color(0xFFD6D3C9)

    // Ink hierarchy
    val InkPrimary = Color(0xFF1A1A18)
    val InkSecondary = Color(0xFF5C5B55)
    val InkMuted = Color(0xFF8C8A82)

    // Forest Green primary accent
    val ForestGreen = Color(0xFF15803D)
    val ForestGreenPressed = Color(0xFF116631)
    val ForestGreenSoft = Color(0xFFE6F4EC)

    // Calm Mint banner ("Call Active • Wi-Fi Mirror paused for clear audio")
    val MintBannerBg = Color(0xFFE8F5EE)
    val MintBannerBorder = Color(0xFFBFE4CE)
    val MintBannerText = Color(0xFF0F5A2B)

    // Amber (No SD / SD Required)
    val AmberBg = Color(0xFFFEF3C7)
    val AmberFg = Color(0xFFB45309)
    val AmberBorder = Color(0xFFF4DFA0)

    // SOS ONLY red (strictly reserved for SOS actions & indicator dot)
    val SosRed = Color(0xFFDC2626)

    // Muted rust-brown for END call button (keeps #DC2626 reserved for SOS)
    val CallEndMuted = Color(0xFF7C3A2D)

    // Neutral chips & switches
    val ChipNeutral = Color(0xFFEEECE5)
    val SwitchOffTrack = Color(0xFF9E9C94)

    // Hardware bezel accents
    val BezelOuter = Color(0xFFDDD9CE)
    val BezelInner = Color(0xFFBDB8AC)

    // Storage category colors (Files tab)
    val StorageMemos = Color(0xFF15803D)
    val StorageApps = Color(0xFF4F46E5)
    val StorageMaps = Color(0xFF0284C7)
    val StorageOther = Color(0xFFB45309)
}
