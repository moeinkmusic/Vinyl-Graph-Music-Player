package com.example.audio

/**
 * Available visual turntable themes selectable from Settings -> THEMES.
 *
 * [usesLightChrome] keeps secondary screens (Settings, Themes, EQ, Library, Playlists)
 * and both Home Screen Widgets visually cohesive with the active deck finish.
 */
enum class ThemeId(
    val displayName: String,
    val subtitle: String,
    val orientationLabel: String,
    val usesLightChrome: Boolean
) {
    CLASSIC_DARK(
        displayName = "CLASSIC DARK",
        subtitle = "Dark carbon weave & riveted Hi-Fi",
        orientationLabel = "BOTH",
        usesLightChrome = false
    ),
    CLASSIC_LIGHT(
        displayName = "CLASSIC LIGHT",
        subtitle = "Brushed aluminum & warm cream",
        orientationLabel = "BOTH",
        usesLightChrome = true
    ),
    NORDIC_WOOD(
        displayName = "NORDIC WOOD",
        subtitle = "Light oak deck, VU meter & flip timer",
        orientationLabel = "BOTH",
        usesLightChrome = true
    ),
    BRUSHED_STUDIO(
        displayName = "BRUSHED STUDIO",
        subtitle = "Gunmetal aluminum & cyan OLED",
        orientationLabel = "BOTH",
        usesLightChrome = false
    ),
    MINIMAL_MATTE(
        displayName = "MINIMAL MATTE",
        subtitle = "Flat charcoal & recessed oval pills",
        orientationLabel = "PORTRAIT",
        usesLightChrome = false
    ),
    VINTAGE_OAK(
        displayName = "VINTAGE OAK",
        subtitle = "Vertical oak deck & strobe platter",
        orientationLabel = "PORTRAIT",
        usesLightChrome = true
    ),
    FV33_SMOKE(
        displayName = "FV-33 Smoke",
        subtitle = "Photorealistic brushed deck & cyan LCD",
        orientationLabel = "LANDSCAPE",
        usesLightChrome = false
    );

    companion object {
        fun fromStorageKey(raw: String?, fallbackIsLight: Boolean): ThemeId {
            return entries.firstOrNull { it.name == raw }
                ?: if (fallbackIsLight) CLASSIC_LIGHT else CLASSIC_DARK
        }
    }
}
