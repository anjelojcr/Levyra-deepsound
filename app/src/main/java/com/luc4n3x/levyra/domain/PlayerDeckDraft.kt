package com.luc4n3x.levyra.domain

internal data class PlayerDeckDraft(
    val mode: PlayerVisualMode,
    val background: PlayerBackgroundMode,
    val volume: Boolean,
    val preset: ReactiveAuraPreset,
    val intensity: Int
) {
    fun applyTo(settings: LevyraInterfaceSettings) = settings.copy(
        playerVisualMode = mode,
        playerBackground = background,
        playerVolumeBar = volume,
        reactiveAuraPreset = preset,
        reactiveAuraIntensity = intensity.coerceIn(0, 100)
    )
}
