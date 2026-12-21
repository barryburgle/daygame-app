package com.barryburgle.gameapp.service.recording.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Cheap speech-band sidechain filter used by the loudness/compression stage.
 *
 * A mono sum is passed through a 180 Hz high-pass and a 3.8 kHz low-pass (transposed Direct
 * Form II biquads). Measuring speech-band energy instead of full-band energy stops rumble,
 * handling noise and hiss from triggering gain changes. When RNNoise's ML VAD probability is not
 * available (noise suppression disabled), the ratio of speech-band to full-band energy gives a
 * lightweight speech-presence estimate from the same features.
 */
internal class SpeechBandLevelDetector(sampleRate: Int) {

    private val highPass = BiquadFilter.highPass(sampleRate, 180.0)
    private val lowPass = BiquadFilter.lowPass(sampleRate, min(3_800.0, sampleRate * 0.45))
    private val whiteNoiseBandRatio = sqrt(
        ((min(3_800.0, sampleRate * 0.45) - 180.0).coerceAtLeast(200.0)) /
            (sampleRate / 2.0)
    )
    private val probabilityCenter = (0.45 + 0.30 * whiteNoiseBandRatio).toFloat()

    fun process(monoSample: Float): Float = lowPass.process(highPass.process(monoSample))

    fun speechProbability(bandRms: Float, fullRms: Float): Float {
        if (fullRms <= 1e-5f) return 0f
        val ratio = bandRms / fullRms
        val z = (ratio - probabilityCenter) * 8f
        return 1f / (1f + exp(-z))
    }

    fun reset() {
        highPass.reset()
        lowPass.reset()
    }

    private class BiquadFilter private constructor(
        private val b0: Float,
        private val b1: Float,
        private val b2: Float,
        private val a1: Float,
        private val a2: Float
    ) {
        private var z1 = 0f
        private var z2 = 0f

        fun process(x: Float): Float {
            val y = b0 * x + z1
            z1 = b1 * x - a1 * y + z2
            z2 = b2 * x - a2 * y
            return y
        }

        fun reset() {
            z1 = 0f
            z2 = 0f
        }

        companion object {
            fun lowPass(sampleRate: Int, cutoffHz: Double): BiquadFilter {
                val w0 = 2.0 * PI * cutoffHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * 0.7071067811865476)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    ((1.0 - cosW0) / 2.0 / a0).toFloat(),
                    ((1.0 - cosW0) / a0).toFloat(),
                    ((1.0 - cosW0) / 2.0 / a0).toFloat(),
                    (-2.0 * cosW0 / a0).toFloat(),
                    ((1.0 - alpha) / a0).toFloat()
                )
            }

            fun highPass(sampleRate: Int, cutoffHz: Double): BiquadFilter {
                val w0 = 2.0 * PI * cutoffHz / sampleRate
                val cosW0 = cos(w0)
                val alpha = sin(w0) / (2.0 * 0.7071067811865476)
                val a0 = 1.0 + alpha
                return BiquadFilter(
                    ((1.0 + cosW0) / 2.0 / a0).toFloat(),
                    (-(1.0 + cosW0) / a0).toFloat(),
                    ((1.0 + cosW0) / 2.0 / a0).toFloat(),
                    (-2.0 * cosW0 / a0).toFloat(),
                    ((1.0 - alpha) / a0).toFloat()
                )
            }
        }
    }
}
