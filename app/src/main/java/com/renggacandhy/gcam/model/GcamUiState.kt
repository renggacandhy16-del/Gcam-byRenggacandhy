package com.renggacandhy.gcam.model

enum class StabilizerMode(val label: String) {
    ON("AUTO STABILIZER"),
    LOCKED("STABILIZER • LOCKED"),
    OFF("STABILIZER • OFF");

    fun next(): StabilizerMode = when (this) {
        ON -> LOCKED
        LOCKED -> OFF
        OFF -> ON
    }
}

enum class SharpDetailMode(val label: String) {
    ULTRA_SHARP("SHARP DETAIL • AI"),
    NATURAL("NATURAL DETAIL • AI");

    fun toggle(): SharpDetailMode = when (this) {
        ULTRA_SHARP -> NATURAL
        NATURAL -> ULTRA_SHARP
    }
}

data class GcamUiState(
    val stabilizerMode: StabilizerMode = StabilizerMode.ON,
    val sharpDetailMode: SharpDetailMode = SharpDetailMode.ULTRA_SHARP,
    val hdrEnabled: Boolean = true,
    val flashMode: Int = 0,
    val timerSeconds: Int = 0,
    val zoomRatio: Float = 1f,
    val brightnessExposure: Float = 0f,
    val shadowExposure: Float = 0f,
    val horizonRollDegrees: Float = 0f,
    val isCapturing: Boolean = false
)
