package com.barryburgle.gameapp.service.recording.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.exp

/**
 * Live, streaming two-stage voice noise suppression for 16-bit PCM playback.
 *
 * Stage 1 (analog-style DSP pre-filter): [LowFrequencyNoiseFilter] removes DC, rumble, traffic and
 * mains-hum energy below the voice band with an 18 dB/oct high-pass response.
 *
 * Stage 2 (ML speech enhancement): per-channel [RnnoiseStreamingEnhancer] runs Xiph RNNoise
 * v0.2 (compact ~1.4 MB compiled classic model, 10 ms frames, 48 kHz internal rate) to isolate
 * speech and suppress broadband / crowded-room background noise. Stereo is handled by
 * independent RNNoise instances per channel so the stereo image is preserved.
 *
 * The user-selected percentage (0-100%) controls a dry/wet blend between the untouched input and
 * the fully processed signal (pre-filter + RNNoise), smoothed over ~20 ms so live slider moves do
 * not click. 0% is therefore bit-transparent, while 100% applies the full suppression chain. If the
 * native RNNoise library is unavailable for an ABI or a native call fails, the processor degrades
 * gracefully to the low-frequency filter only. Disabled playback bypasses both stages with a plain
 * buffer copy, so no CPU or battery is spent. The source recording file is never modified.
 *
 * Memory footprint while enabled: two RNNoise states (~a few hundred KB total) and reusable
 * per-channel frame/FIFO buffers (<50 KB at 48 kHz). No per-buffer allocations occur after
 * configuration.
 */
@OptIn(UnstableApi::class)
class NoiseSuppressionAudioProcessor(
    private val speechActivityTracker: SpeechActivityTracker? = null
) : BaseAudioProcessor() {

    @Volatile
    private var enabled: Boolean = false

    @Volatile
    private var targetMix: Float = DEFAULT_MIX

    private var sampleRate = 44_100
    private var channelCount = 2
    private var frameSamples = 441
    private var frameSizeBytes = 4
    private var mixSmoothingCoefficient = 0.001f

    private var lowFrequencyFilter: LowFrequencyNoiseFilter? = null
    private var enhancers: Array<RnnoiseStreamingEnhancer>? = null
    private var mlSupported = true

    private var originalChannels: Array<ShortArray> = emptyArray()
    private var dryChannels: Array<ShortArray> = emptyArray()
    private var wetChannels: Array<ShortArray> = emptyArray()
    private var fifo = ShortArray(0)
    private var fifoReadFrame = 0
    private var fifoWriteFrame = 0
    private var fifoFrameCount = 0
    private var accumPosition = 0
    private var smoothedMix = DEFAULT_MIX
    private var streamActive = false

    fun updateConfig(enabled: Boolean, percent: Int) {
        this.enabled = enabled
        this.targetMix = (percent.coerceIn(0, 100)) / 100f
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.channelCount !in 1..2 ||
            inputAudioFormat.sampleRate <= 0
        ) {
            return AudioFormat.NOT_SET
        }

        releaseEnhancers()
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        frameSizeBytes = channelCount * 2
        frameSamples = RnnoiseStreamingEnhancer.frameSamplesFor(sampleRate)
        mlSupported = RnnoiseStreamingEnhancer.isSupportedSampleRate(sampleRate)
        mixSmoothingCoefficient =
            1f - exp(-1000f / (MIX_SMOOTHING_MS * sampleRate))

        lowFrequencyFilter = LowFrequencyNoiseFilter(sampleRate, channelCount)
        originalChannels = Array(channelCount) { ShortArray(frameSamples) }
        dryChannels = Array(channelCount) { ShortArray(frameSamples) }
        wetChannels = Array(channelCount) { ShortArray(frameSamples) }
        fifo = ShortArray(frameSamples * channelCount)
        resetStreamState()
        return inputAudioFormat
    }

    override fun onFlush() {
        releaseEnhancers()
        resetStreamState()
    }

    override fun onReset() {
        releaseEnhancers()
        resetStreamState()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount <= 0) return

        val output = replaceOutputBuffer(byteCount)
        if (!enabled) {
            deactivateStream()
            speechActivityTracker?.clearMlVad()
            output.put(inputBuffer)
            output.flip()
            return
        }
        if (byteCount % frameSizeBytes != 0) {
            // Defensive fallback for malformed PCM; keep the processor transparent.
            output.put(inputBuffer)
            output.flip()
            return
        }

        if (!streamActive) {
            activateStream()
        }
        val filter = lowFrequencyFilter
        if (filter == null) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val inputShorts = inputBuffer.asShortBuffer()
        val outputShorts = output.asShortBuffer()
        val totalFrames = byteCount / frameSizeBytes

        for (frame in 0 until totalFrames) {
            // Emit one delayed frame from the FIFO so output length always equals input length.
            val readBase = fifoReadFrame * channelCount
            for (channel in 0 until channelCount) {
                outputShorts.put(fifo[readBase + channel])
            }
            fifoReadFrame = (fifoReadFrame + 1) % frameSamples
            fifoFrameCount--

            // Pre-filter the incoming frame and store it per channel for the ML stage.
            val position = accumPosition
            for (channel in 0 until channelCount) {
                val original = inputShorts.get()
                originalChannels[channel][position] = original
                dryChannels[channel][position] = filter.process(original, channel)
            }
            accumPosition = position + 1
            if (accumPosition == frameSamples) {
                processAccumulatedFrame()
                accumPosition = 0
            }
        }

        inputBuffer.position(inputBuffer.position() + byteCount)
        output.position(byteCount)
        output.flip()
    }

    private fun processAccumulatedFrame() {
        val target = targetMix
        var useMl = ensureEnhancers()
        var frameVad = 0f
        if (useMl) {
            val activeEnhancers = enhancers
            if (activeEnhancers == null) {
                useMl = false
            } else {
                try {
                    for (channel in 0 until channelCount) {
                        frameVad = maxOf(
                            frameVad,
                            activeEnhancers[channel].processFrame(
                                dryChannels[channel],
                                wetChannels[channel]
                            )
                        )
                    }
                    speechActivityTracker?.publishMlVad(frameVad)
                } catch (e: LinkageError) {
                    failMl()
                    useMl = false
                } catch (e: RuntimeException) {
                    failMl()
                    useMl = false
                }
            }
        }
        if (!useMl) {
            speechActivityTracker?.clearMlVad()
        }

        // Blend dry (pre-filtered) and wet (RNNoise) audio into the FIFO. Smooth the mix per frame
        // so live percentage changes cannot click and both stereo channels stay balanced.
        for (index in 0 until frameSamples) {
            smoothedMix += (target - smoothedMix) * mixSmoothingCoefficient
            val writeBase = fifoWriteFrame * channelCount
            for (channel in 0 until channelCount) {
                val original = originalChannels[channel][index].toFloat()
                val wet = if (useMl) {
                    wetChannels[channel][index].toFloat()
                } else {
                    dryChannels[channel][index].toFloat()
                }
                val value = original + (wet - original) * smoothedMix
                fifo[writeBase + channel] =
                    value.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
            fifoWriteFrame = (fifoWriteFrame + 1) % frameSamples
        }
        fifoFrameCount += frameSamples
    }

    private fun activateStream() {
        lowFrequencyFilter?.reset()
        fifo.fill(0)
        fifoReadFrame = 0
        fifoWriteFrame = 0
        fifoFrameCount = frameSamples
        accumPosition = 0
        smoothedMix = targetMix
        streamActive = true
    }

    private fun deactivateStream() {
        if (streamActive || enhancers != null) {
            releaseEnhancers()
            speechActivityTracker?.clearMlVad()
            lowFrequencyFilter?.reset()
            streamActive = false
            accumPosition = 0
            fifoFrameCount = 0
        }
    }

    private fun resetStreamState() {
        lowFrequencyFilter?.reset()
        fifo.fill(0)
        fifoReadFrame = 0
        fifoWriteFrame = 0
        fifoFrameCount = 0
        accumPosition = 0
        smoothedMix = targetMix
        streamActive = false
    }

    /**
     * Lazily creates one native RNNoise state per channel. If the packaged native ABI is missing
     * or initialization fails, remembers the failure and uses the pre-filter-only path without
     * repeatedly paying for failed JNI calls.
     */
    private fun ensureEnhancers(): Boolean {
        if (enhancers != null) return true
        if (!mlSupported) return false

        val created = ArrayList<RnnoiseStreamingEnhancer>(channelCount)
        return try {
            for (channel in 0 until channelCount) {
                created.add(RnnoiseStreamingEnhancer(sampleRate))
            }
            enhancers = created.toTypedArray()
            true
        } catch (e: LinkageError) {
            closeQuietly(created)
            mlSupported = false
            false
        } catch (e: RuntimeException) {
            closeQuietly(created)
            mlSupported = false
            false
        }
    }

    private fun failMl() {
        releaseEnhancers()
        speechActivityTracker?.clearMlVad()
        mlSupported = false
    }

    private fun releaseEnhancers() {
        speechActivityTracker?.clearMlVad()
        val current = enhancers
        enhancers = null
        if (current != null) {
            for (enhancer in current) {
                runCatching { enhancer.close() }
            }
        }
    }

    private fun closeQuietly(enhancers: List<RnnoiseStreamingEnhancer>) {
        for (enhancer in enhancers) {
            runCatching { enhancer.close() }
        }
    }

    private companion object {
        const val DEFAULT_MIX = 0.5f
        const val MIX_SMOOTHING_MS = 20f
    }
}
