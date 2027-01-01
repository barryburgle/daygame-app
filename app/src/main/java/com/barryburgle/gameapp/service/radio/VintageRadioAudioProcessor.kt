package com.barryburgle.gameapp.service.radio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.tanh
import kotlin.random.Random

/**
 * Vintage radio stage.
 *
 * While a broadcast starts or the dial retunes, the station emerges from radio static generated
 * on the fly: filtered white noise plus random-length "chops" of the incoming audio that flicker
 * in and out until the signal locks. The transmitted audio then starts boxed like an old radio
 * speaker and fades to the original quality over 5 seconds. No assets or extra dependencies.
 */
@OptIn(UnstableApi::class)
class VintageRadioAudioProcessor : BaseAudioProcessor() {

    private var sampleRate = 44_100
    private var channelCount = 2
    private var processedFrames = 0L

    private var highPassAlpha = 0f
    private var lowPassAlpha = 0f
    private var highState = FloatArray(0)
    private var lowState = FloatArray(0)
    private var previousHighInput = FloatArray(0)

    private var noiseFast = 0f
    private var noiseSlow = 0f
    private var chopFramesRemaining = 0L
    private var chopGain = 0f

    @Volatile
    private var qualityFadeStartFrame = 0L
    @Volatile
    private var tuningNoiseFramesRemaining = 0L
    @Volatile
    private var tuningNoiseTotalFrames = 1L
    private val random = Random(System.nanoTime())

    /** Restarts the "tinny radio speaker" -> original quality fade for a newly selected station. */
    fun restartQualityFade() {
        qualityFadeStartFrame = processedFrames
    }

    fun isTuningActive(): Boolean = tuningNoiseFramesRemaining > 0L

    /** Starts a retuning burst that blends static with chopped fragments of the incoming audio. */
    fun triggerTuningNoise(durationMs: Long = TUNING_NOISE_MS) {
        val frames = (sampleRate.toLong() * durationMs.coerceAtLeast(0L) / 1000L)
            .coerceAtLeast(1L)
        tuningNoiseTotalFrames = frames
        tuningNoiseFramesRemaining = frames
        chopFramesRemaining = 0L
        chopGain = 0f
    }

    fun cancelTuningNoise() {
        tuningNoiseFramesRemaining = 0L
    }

    private val leadInFrames: Long
        get() = sampleRate.toLong() * LEAD_IN_MS / 1000L
    private val qualityFadeFrames: Long
        get() = sampleRate.toLong() * RADIO_QUALITY_FADE_MS / 1000L

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.channelCount !in 1..2 ||
            inputAudioFormat.sampleRate <= 0
        ) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        highState = FloatArray(channelCount)
        lowState = FloatArray(channelCount)
        previousHighInput = FloatArray(channelCount)
        val dt = 1f / sampleRate
        val rcHigh = 1f / (2f * PI.toFloat() * HIGH_PASS_HZ)
        highPassAlpha = rcHigh / (rcHigh + dt)
        val rcLow = 1f / (2f * PI.toFloat() * LOW_PASS_HZ)
        lowPassAlpha = dt / (rcLow + dt)
        processedFrames = 0L
        noiseFast = 0f
        noiseSlow = 0f
        chopFramesRemaining = 0L
        chopGain = 0f
        qualityFadeStartFrame = 0L
        return inputAudioFormat
    }

    override fun onFlush() {
        resetFilters()
    }

    override fun onReset() {
        resetFilters()
        processedFrames = 0L
        noiseFast = 0f
        noiseSlow = 0f
        chopFramesRemaining = 0L
        chopGain = 0f
        qualityFadeStartFrame = 0L
        tuningNoiseFramesRemaining = 0L
    }

    private fun resetFilters() {
        highState.fill(0f)
        lowState.fill(0f)
        previousHighInput.fill(0f)
    }

    /**
     * Quiet, dark radio static with occasional soft crackles. Kept low in the mix so the
     * incoming station fragments are what the listener notices, not a harsh white-noise burst.
     */
    private fun noiseSample(): Float {
        val white = random.nextFloat() * 2f - 1f
        noiseFast += 0.22f * (white - noiseFast)
        noiseSlow += 0.06f * (noiseFast - noiseSlow)
        val crackle = if (random.nextFloat() < 0.0015f) {
            (random.nextFloat() * 2f - 1f) * 0.3f
        } else {
            0f
        }
        val shaped = noiseSlow * 0.9f + noiseFast * 0.25f + crackle
        // Gentle slow flutter makes it feel like a tuner drifting rather than a flat hiss.
        val flutter = 0.75f + 0.25f * (0.5f + 0.5f * kotlin.math.sin(processedFrames * 0.003f))
        return (shaped * flutter * 0.55f).coerceIn(-1f, 1f)
    }

    /** Random gate windows of varying length so the incoming station flickers in and out. */
    private fun nextChopGain(): Float {
        if (chopFramesRemaining <= 0L) {
            val windowMs = 25L + random.nextLong(115L)
            chopFramesRemaining = (sampleRate.toLong() * windowMs / 1000L).coerceAtLeast(1L)
            chopGain = if (random.nextFloat() < 0.5f) {
                0f
            } else {
                0.25f + random.nextFloat() * 0.75f
            }
        }
        chopFramesRemaining--
        return chopGain
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount <= 0) return
        val output = replaceOutputBuffer(byteCount)
        val frameSize = channelCount * 2
        if (sampleRate <= 0 || byteCount % frameSize != 0) {
            output.put(inputBuffer)
            inputBuffer.position(inputBuffer.position() + byteCount)
            output.flip()
            return
        }

        val inputShorts = inputBuffer.asShortBuffer()
        val outputShorts = output.asShortBuffer()
        val frames = byteCount / frameSize
        val leadIn = leadInFrames.coerceAtLeast(1L)
        val qualityFade = qualityFadeFrames.coerceAtLeast(1L)

        for (frameIndex in 0 until frames) {
            val frame = processedFrames
            val inLeadIn = frame < leadIn
            val retuneRemaining = tuningNoiseFramesRemaining
            val isRetuning = retuneRemaining > 0L
            val isTuning = inLeadIn || isRetuning

            val progress = when {
                inLeadIn -> (frame.toFloat() / leadIn.toFloat()).coerceIn(0f, 1f)
                isRetuning -> (1f - retuneRemaining.toFloat() / tuningNoiseTotalFrames.toFloat())
                    .coerceIn(0f, 1f)
                else -> 1f
            }

            val fadeAnchor = maxOf(qualityFadeStartFrame, leadIn)
            val fadeFrame = (frame - fadeAnchor).coerceAtLeast(0L)
            val radioAmount = (1f - fadeFrame.toFloat() / qualityFade.toFloat()).coerceIn(0f, 1f)

            var noise = 0f
            var contentMix = 1f
            var noiseMix = 0f
            var chopGate = 1f
            if (isTuning) {
                noise = noiseSample()
                val emerge = ((progress - 0.04f) / 0.96f).coerceIn(0f, 1f)
                contentMix = emerge
                noiseMix = 1f - contentMix
                val lock = ((progress - 0.55f) / 0.45f).coerceIn(0f, 1f)
                chopGate = maxOf(nextChopGain(), lock)
            }

            for (channel in 0 until channelCount) {
                val raw = inputShorts.get(frameIndex * channelCount + channel) / 32768f
                val content = if (radioAmount > 0f) {
                    val high = highPassAlpha *
                        (highState[channel] + raw - previousHighInput[channel])
                    previousHighInput[channel] = raw
                    highState[channel] = high
                    lowState[channel] += lowPassAlpha * (high - lowState[channel])
                    val radio = tanh(lowState[channel] * DRIVE) / tanh(DRIVE) * 0.92f
                    radio * radioAmount + raw * (1f - radioAmount)
                } else {
                    raw
                }
                val sample = if (isTuning) {
                    content * chopGate * contentMix + noise * noiseMix
                } else {
                    content
                }
                outputShorts.put(
                    frameIndex * channelCount + channel,
                    (sample.coerceIn(-1f, 1f) * 32767f).toInt().toShort()
                )
            }
            if (isRetuning) tuningNoiseFramesRemaining = retuneRemaining - 1L
            processedFrames++
        }
        inputBuffer.position(inputBuffer.position() + byteCount)
        // Absolute puts into outputShorts do not advance the ByteBuffer position; do it here
        // before flipping or the audio sink would receive an empty buffer (silence).
        output.position(byteCount)
        output.flip()
    }

    private companion object {
        const val TUNING_NOISE_MS = 900L
        const val LEAD_IN_MS = 1_200L
        const val RADIO_QUALITY_FADE_MS = 5_000L
        const val HIGH_PASS_HZ = 480f
        const val LOW_PASS_HZ = 2_900f
        const val DRIVE = 2.4f
    }
}
