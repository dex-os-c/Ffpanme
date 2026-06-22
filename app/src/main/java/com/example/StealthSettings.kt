package com.example

import java.io.Serializable

data class StealthSettings(
    val isEnabled: Boolean = false,
    val confidenceThreshold: Float = 0.75f,
    val focusPriority: FocusPriority = FocusPriority.HEAD,
    val fpsLimit: Int = 30,
    val lowResCropPreset: CropPreset = CropPreset.CROP_360P,
    val irregularTimingMin: Int = 150,
    val irregularTimingMax: Int = 400,
    val variableShootDelayMin: Int = 200,
    val variableShootDelayMax: Int = 500,
    val aimOffsetNoise: Float = 8f,       // Max pixel offset radius
    val missSimulationRate: Float = 0.10f, // 10% chance to miss
    val maxBurstClicks: Int = 3,          // Short bursts
    val simulationGraphics: GraphicsPreset = GraphicsPreset.LOW
) : Serializable

enum class FocusPriority {
    HEAD,
    BODY
}

enum class CropPreset(val label: String, val resolution: String) {
    CROP_120P("Ultra Light (120p)", "213x120"),
    CROP_240P("Super Optimized (240p)", "426x240"),
    CROP_360P("Balanced Tactical (360p)", "640x360"),
    CROP_480P("Detailed Screen (480p)", "854x480")
}

enum class GraphicsPreset {
    LOW,
    MEDIUM,
    HIGH
}
