package com.barryburgle.gameapp.model.enums

/**
 * User-facing playback effect amount, stored as a percentage from 0 to 100.
 */
object AudioPlaybackEffectPercent {
    const val MIN: Int = 0
    const val MAX: Int = 100
    const val DEFAULT: Int = 50

    fun sanitize(value: Int): Int = value.coerceIn(MIN, MAX)

    fun getDefault(): Int = DEFAULT

    fun getRange(): IntRange = MIN..MAX

    fun fromStored(value: String?): Int {
        val trimmed = value?.trim() ?: return DEFAULT
        return trimmed.toIntOrNull()?.let(::sanitize) ?: DEFAULT
    }

    fun fromKey(value: String?): Int = fromStored(value)

    fun toMix(percent: Int): Float = sanitize(percent) / 100f
}
