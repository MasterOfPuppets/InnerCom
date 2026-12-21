package com.innercom.core.domain.settings

/** How talk events are signalled locally. Only affects this device. */
data class FeedbackSettings(
    val toneVolumePercent: Int = DEFAULT_TONE_VOLUME_PERCENT,
    val toneStyle: ToneStyle = ToneStyle.DEFAULT,
    val vibrationEnabled: Boolean = true,
) {
    init {
        require(toneVolumePercent in VALID_VOLUMES) { "Tone volume out of range: $toneVolumePercent" }
    }

    val toneVolume: Float
        get() = toneVolumePercent / 100f

    companion object {
        const val DEFAULT_TONE_VOLUME_PERCENT = 60
        private val VALID_VOLUMES = 0..100
    }
}

/** Families of beeps. [id] is persisted, so it must never change once released. */
enum class ToneStyle(val id: String) {
    CLASSIC("classic"),
    ;

    companion object {
        val DEFAULT = CLASSIC

        fun fromId(id: String): ToneStyle? = entries.firstOrNull { it.id == id }
    }
}