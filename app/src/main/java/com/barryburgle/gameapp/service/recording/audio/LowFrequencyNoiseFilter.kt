package com.barryburgle.gameapp.service.recording.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Analog-style low-frequency pre-filter placed before the neural noise suppressor.
 *
 * Two cascaded high-pass sections remove the energy that ruins speech isolation most often:
 *  - a first-order DC/sub-rumble blocker at 25 Hz (removes DC offset, HVAC rumble, handling noise)
 *  - a second-order Butterworth high-pass at 85 Hz (12 dB/oct, Q = 0.707), which removes traffic,
 *    fan and mains-hum energy while keeping the male voice fundamental range intact.
 *
 * The total response is 18 dB/oct below 85 Hz, implemented as a transposed Direct Form II biquad
 * plus a one-pole DC blocker per channel. It costs one multiply/add chain per sample, has no
 * allocations during processing, and supports both mono and stereo streams.
 */
internal class LowFrequencyNoiseFilter(
    sampleRate: Int,
    private val channelCount: Int
) {
    private val dcAlpha: Float
    private val dcX1 = FloatArray(channelCount)
    private val dcY1 = FloatArray(channelCount)

    private val b0: Float
    private val b1: Float
    private val b2: Float
    private val a1: Float
    private val a2: Float
    private val z1 = FloatArray(channelCount)
    private val z2 = FloatArray(channelCount)

    init {
        val fs = sampleRate.coerceAtLeast(8_000).toDouble()

        // One-pole DC blocker: y[n] = a * (y[n-1] + x[n] - x[n-1]).
        val dcCutoffHz = 25.0
        dcAlpha = (1.0 / (1.0 + 2.0 * PI * dcCutoffHz / fs)).toFloat()

        // Second-order Butterworth high-pass.
        val cutoffHz = 85.0
        val q = 0.7071067811865476
        val w0 = 2.0 * PI * cutoffHz / fs
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)
        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW0) / 2.0 / a0).toFloat()
        b1 = (-(1.0 + cosW0) / a0).toFloat()
        b2 = b0
        a1 = (-2.0 * cosW0 / a0).toFloat()
        a2 = ((1.0 - alpha) / a0).toFloat()
    }

    fun process(inputSample: Short, channel: Int): Short {
        val x = inputSample.toFloat()

        val dc = dcAlpha * (dcY1[channel] + x - dcX1[channel])
        dcX1[channel] = x
        dcY1[channel] = dc

        val y = b0 * dc + z1[channel]
        z1[channel] = b1 * dc - a1 * y + z2[channel]
        z2[channel] = b2 * dc - a2 * y

        return y.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }

    fun reset() {
        dcX1.fill(0f)
        dcY1.fill(0f)
        z1.fill(0f)
        z2.fill(0f)
    }
}
