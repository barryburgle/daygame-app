package com.barryburgle.gameapp.service.recording.audio

import com.audx.android.Audx
import com.audx.android.AudxConfig

/**
 * Streaming wrapper around Audx's Xiph RNNoise speech enhancer.
 *
 * Audx v2.1.3 ships the newer RNNoise model in `libaudx_src.so` (arm64-v8a only). The model is
 * larger than the classic v0.2 network, but gives the speech isolation quality this app uses.
 * RNNoise always runs at 48 kHz in 480-sample (10 ms) frames; Audx resamples the app's 16, 32,
 * 44.1 and 48 kHz playback rates with SpeexDSP's persistent VOIP-quality resampler. Pricing a
 * session only needs one state per channel (~a few hundred KB) and about 1% of one CPU core.
 *
 * The JNI bridge expects exactly `sampleRate * 10 / 1000` input and output samples per call,
 * matching [NoiseSuppressionAudioProcessor]'s exact 10 ms frame accumulation. Other ABIs or an
 * unsupported sample rate are handled by the processor's low-frequency-filter fallback.
 */
internal class RnnoiseStreamingEnhancer(private val sampleRate: Int) : AutoCloseable {

    val frameSamples: Int = frameSamplesFor(sampleRate)

    private var audx: Audx? = null

    @Volatile
    private var latestVadProbability: Float = 0f

    init {
        var created: Audx? = null
        try {
            created = Audx(
                AudxConfig(
                    inputRate = sampleRate,
                    resampleQuality = Audx.AUDX_RESAMPLER_QUALITY_VOIP
                )
            )
            created.create()
            audx = created
        } catch (t: Throwable) {
            runCatching { created?.close() }
            throw t
        }
    }

    fun processFrame(input: ShortArray, output: ShortArray): Float {
        val activeAudx = audx ?: throw IllegalStateException("RNNoise engine is closed")
        if (input.size != frameSamples || output.size != frameSamples) {
            throw IllegalArgumentException(
                "RNNoise frame must contain $frameSamples samples, got input=${input.size}, output=${output.size}"
            )
        }
        activeAudx.process(input, output) { probability ->
            latestVadProbability = probability
        }
        return latestVadProbability
    }

    override fun close() {
        val activeAudx = audx
        audx = null
        activeAudx?.close()
    }

    companion object {
        const val FRAME_DURATION_MS = 10

        fun frameSamplesFor(sampleRate: Int): Int =
            (sampleRate * FRAME_DURATION_MS / 1000).coerceAtLeast(1)

        /**
         * All rates produced by this app (16, 32, 44.1 and 48 kHz) map to exact 10 ms frames.
         * Audx resamples these to RNNoise's fixed 48 kHz rate internally.
         */
        fun isSupportedSampleRate(sampleRate: Int): Boolean =
            sampleRate in 8_000..48_000 && sampleRate % 100 == 0
    }
}
