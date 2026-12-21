package com.barryburgle.gameapp.service.recording.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Lightweight live speech loudness normaliser + compressor for 16-bit PCM playback.
 *
 * The stage combines an ML speech gate with speech-specific DSP instead of applying broadband
 * gain to everything:
 *  - Speech detection: uses the RNNoise ML VAD probability published by
 *    [NoiseSuppressionAudioProcessor] through [SpeechActivityTracker]. If noise suppression is
 *    not running, a lightweight speech-band energy-ratio detector takes over.
 *  - Speech-band sidechain: energy is measured through a 180 Hz–3.8 kHz band-pass filter so
 *    rumble, bass and hiss never drive the gain.
 *  - Gated adaptive levelling: a slow speech-level estimate drives gain toward a stage target
 *    loudness (volume normalisation) while pauses are frozen/expanded so background noise is
 *    not pumped up.
 *  - Soft-knee compression: fast attack / slower release reduces speech transients above the
 *    stage's threshold relative to the normalised speech level.
 *  - Look-ahead peak limiter: a short window sees upcoming peaks before they reach the output
 *    and applies a smooth release ceiling, preventing clipping without hard edges.
 *
 * Stereo channels are linked with one shared gain so the stereo image stays stable. The
 * user-selected 0-100% continuously interpolates every control parameter from a neutral stage
 * (0% = bit-transparent bypass) to the maximum levelling/compression stage (100%), so the effect
 * follows the slider exactly. Only small arithmetic loops and reusable buffers are used, no model
 * is loaded here (RNNoise's ML work is already done by the preceding suppressor), and the original
 * recording file is never modified.
 */
@OptIn(UnstableApi::class)
class AudioCompressionAudioProcessor(
    private val speechActivityTracker: SpeechActivityTracker? = null
) : BaseAudioProcessor() {

    private data class CompressionStage(
        val targetLevelDb: Float,
        val thresholdOffsetDb: Float,
        val ratio: Float,
        val attackMs: Float,
        val releaseMs: Float,
        val maxBoostDb: Float,
        val maxCutDb: Float,
        val expandDb: Float,
        val kneeDb: Float,
        val ceilingDb: Float
    )

    @Volatile
    private var enabled: Boolean = false

    @Volatile
    private var strength: Float = DEFAULT_PERCENT / 100f

    @Volatile
    private var stage: CompressionStage = stageForPercent(DEFAULT_PERCENT)

    private var sampleRate = 44_100
    private var channelCount = 2

    private var detector: SpeechBandLevelDetector? = null

    // Per-block speech analysis.
    private var blockFullSq = 0.0
    private var blockBandSq = 0.0
    private var blockFrames = 0
    private var speechActivity = 0f
    private var hasSpeechEstimate = false
    private var averageSpeechDb = -30f
    private var smoothedLevelGainDb = 0f
    private var smoothedCompressorGainDb = 0f
    private var smoothedExpanderGainDb = 0f

    // Per-sample gain smoothing and reusable limiter buffers.
    private var targetGainLinear = 1f
    private var smoothedGainLinear = 1f
    private var sampleGainCoefficient = 0.1f
    private var limiterReleaseCoefficient = 0.01f
    private var limiterGain = 1f
    private var linearSamples = FloatArray(0)
    private var requiredGain = FloatArray(0)
    private var limiterDeque = IntArray(0)

    fun updateConfig(enabled: Boolean, percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        this.stage = stageForPercent(clamped)
        this.strength = clamped / 100f
        this.enabled = enabled
        if (!enabled || clamped == 0) {
            resetDynamics()
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT ||
            inputAudioFormat.channelCount !in 1..2 ||
            inputAudioFormat.sampleRate <= 0
        ) {
            return AudioFormat.NOT_SET
        }
        sampleRate = inputAudioFormat.sampleRate
        channelCount = inputAudioFormat.channelCount
        detector = SpeechBandLevelDetector(sampleRate)
        sampleGainCoefficient = perSampleCoefficient(GAIN_SMOOTHING_MS, sampleRate)
        limiterReleaseCoefficient = perSampleCoefficient(LIMITER_RELEASE_MS, sampleRate)
        resetDynamics()
        return inputAudioFormat
    }

    override fun onFlush() {
        detector?.reset()
        resetDynamics()
    }

    override fun onReset() {
        detector?.reset()
        resetDynamics()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val byteCount = inputBuffer.remaining()
        if (byteCount <= 0) return

        val output = replaceOutputBuffer(byteCount)
        val frameSize = channelCount * 2
        if (!enabled || strength <= 0f || byteCount % frameSize != 0) {
            resetDynamics()
            output.put(inputBuffer)
            output.flip()
            return
        }

        val activeDetector = detector
        if (activeDetector == null) {
            output.put(inputBuffer)
            output.flip()
            return
        }

        val inputShorts = inputBuffer.asShortBuffer()
        val outputShorts = output.asShortBuffer()
        val totalFrames = byteCount / frameSize
        val totalSamples = totalFrames * channelCount
        ensureCapacity(totalFrames, totalSamples)

        val currentStage = stage
        val trackerProbability = speechActivityTracker?.mlVadProbability
        val activityAttack = perBlockCoefficient(BLOCK_FRAMES, sampleRate, ACTIVITY_ATTACK_MS)
        val activityRelease = perBlockCoefficient(BLOCK_FRAMES, sampleRate, ACTIVITY_RELEASE_MS)
        val levelCoefficient = perBlockCoefficient(BLOCK_FRAMES, sampleRate, LEVEL_SMOOTHING_MS)
        val levelAttack = perBlockCoefficient(BLOCK_FRAMES, sampleRate, LEVEL_ATTACK_MS)
        val levelRelease = perBlockCoefficient(BLOCK_FRAMES, sampleRate, LEVEL_RELEASE_MS)
        val compressorAttack = perBlockCoefficient(
            BLOCK_FRAMES, sampleRate, currentStage.attackMs
        )
        val compressorRelease = perBlockCoefficient(
            BLOCK_FRAMES, sampleRate, currentStage.releaseMs
        )
        val expanderAttack = perBlockCoefficient(BLOCK_FRAMES, sampleRate, EXPANDER_ATTACK_MS)
        val expanderRelease = perBlockCoefficient(BLOCK_FRAMES, sampleRate, EXPANDER_RELEASE_MS)
        val invChannels = 1f / (32768f * channelCount)

        // Pass 1: speech-band analysis, gated levelling, soft-knee compression and expansion.
        for (frame in 0 until totalFrames) {
            val base = frame * channelCount
            var monoSample = 0f
            for (channel in 0 until channelCount) {
                monoSample += inputShorts.get(base + channel) * invChannels
            }
            val bandSample = activeDetector.process(monoSample)
            blockFullSq += monoSample.toDouble() * monoSample
            blockBandSq += bandSample.toDouble() * bandSample
            blockFrames++

            if (blockFrames >= BLOCK_FRAMES) {
                val fullRms = sqrt(blockFullSq / blockFrames).toFloat()
                val bandRms = sqrt(blockBandSq / blockFrames).toFloat()
                val bandDb = 20f * log10(bandRms.coerceAtLeast(1e-6f))
                val dspProbability = activeDetector.speechProbability(bandRms, fullRms)
                val speechProbability = trackerProbability ?: dspProbability
                val activityCoefficient =
                    if (speechProbability > speechActivity) activityAttack else activityRelease
                speechActivity += (speechProbability - speechActivity) * activityCoefficient

                val speechPresent =
                    speechActivity > SPEECH_ACTIVITY_THRESHOLD && bandDb > MIN_SPEECH_BAND_DB
                if (speechPresent) {
                    if (!hasSpeechEstimate) {
                        averageSpeechDb = bandDb
                        hasSpeechEstimate = true
                    } else {
                        averageSpeechDb += (bandDb - averageSpeechDb) * levelCoefficient
                    }
                    smoothedExpanderGainDb +=
                        (0f - smoothedExpanderGainDb) * expanderRelease
                } else {
                    val expanderTarget = -currentStage.expandDb *
                        ((SPEECH_ACTIVITY_THRESHOLD - speechActivity) /
                            SPEECH_ACTIVITY_THRESHOLD).coerceIn(0f, 1f)
                    val expanderCoefficient =
                        if (expanderTarget < smoothedExpanderGainDb) {
                            expanderAttack
                        } else {
                            expanderRelease
                        }
                    smoothedExpanderGainDb +=
                        (expanderTarget - smoothedExpanderGainDb) * expanderCoefficient
                }

                if (hasSpeechEstimate) {
                    val desiredLevelGainDb = (currentStage.targetLevelDb - averageSpeechDb)
                        .coerceIn(-currentStage.maxCutDb, currentStage.maxBoostDb)
                    val levelerCoefficient =
                        if (desiredLevelGainDb > smoothedLevelGainDb) {
                            levelAttack
                        } else {
                            levelRelease
                        }
                    smoothedLevelGainDb +=
                        (desiredLevelGainDb - smoothedLevelGainDb) * levelerCoefficient

                    val normalizedLevelDb = bandDb + smoothedLevelGainDb
                    val thresholdDb = currentStage.targetLevelDb +
                        currentStage.thresholdOffsetDb
                    val overDb = normalizedLevelDb - thresholdDb
                    val gainReductionDb = softKneeGainReduction(
                        overDb, currentStage.ratio, currentStage.kneeDb
                    )
                    val desiredCompressorGainDb = -gainReductionDb
                    val compressorCoefficient =
                        if (desiredCompressorGainDb < smoothedCompressorGainDb) {
                            compressorAttack
                        } else {
                            compressorRelease
                        }
                    smoothedCompressorGainDb +=
                        (desiredCompressorGainDb - smoothedCompressorGainDb) *
                            compressorCoefficient
                } else {
                    smoothedExpanderGainDb +=
                        (-currentStage.expandDb - smoothedExpanderGainDb) *
                            if (smoothedExpanderGainDb > -currentStage.expandDb) {
                                expanderAttack
                            } else {
                                expanderRelease
                            }
                }

                targetGainLinear = dbToLinear(
                    smoothedLevelGainDb + smoothedCompressorGainDb + smoothedExpanderGainDb
                )
                blockFullSq = 0.0
                blockBandSq = 0.0
                blockFrames = 0
            }

            smoothedGainLinear +=
                (targetGainLinear - smoothedGainLinear) * sampleGainCoefficient
            for (channel in 0 until channelCount) {
                val sample = inputShorts.get(base + channel) * (1f / 32768f)
                linearSamples[base + channel] = sample * smoothedGainLinear
            }
        }

        inputBuffer.position(inputBuffer.position() + byteCount)

        // Pass 2: look-ahead peak limiter over the whole queue chunk.
        applyLookaheadLimiter(outputShorts, totalFrames, currentStage.ceilingDb)

        output.position(byteCount)
        output.flip()
    }

    private fun applyLookaheadLimiter(
        outputShorts: java.nio.ShortBuffer,
        totalFrames: Int,
        ceilingDb: Float
    ) {
        val ceilingLinear = dbToLinear(ceilingDb)
        for (frame in 0 until totalFrames) {
            val base = frame * channelCount
            var peak = 0f
            for (channel in 0 until channelCount) {
                val magnitude = abs(linearSamples[base + channel])
                if (magnitude > peak) peak = magnitude
            }
            requiredGain[frame] =
                if (peak > ceilingLinear) ceilingLinear / peak else 1f
        }

        val lookaheadFrames = (sampleRate * LIMITER_LOOKAHEAD_MS / 1000f)
            .roundToInt()
            .coerceAtLeast(1)
        var head = 0
        var tail = 0
        val initialEnd = min(lookaheadFrames, totalFrames - 1)
        for (index in 0..initialEnd) {
            val gain = requiredGain[index]
            while (tail > head && requiredGain[limiterDeque[tail - 1]] >= gain) {
                tail--
            }
            limiterDeque[tail++] = index
        }

        var outputIndex = 0
        for (frame in 0 until totalFrames) {
            while (head < tail && limiterDeque[head] < frame) {
                head++
            }
            val windowMinGain = requiredGain[limiterDeque[head]]
            val nextIndex = frame + lookaheadFrames + 1
            if (nextIndex < totalFrames) {
                val gain = requiredGain[nextIndex]
                while (tail > head && requiredGain[limiterDeque[tail - 1]] >= gain) {
                    tail--
                }
                limiterDeque[tail++] = nextIndex
            }

            limiterGain = if (windowMinGain < limiterGain) {
                windowMinGain
            } else {
                limiterGain +
                    (windowMinGain - limiterGain) * limiterReleaseCoefficient
            }

            val base = frame * channelCount
            for (channel in 0 until channelCount) {
                val sample = linearSamples[base + channel] * limiterGain * 32768f
                outputShorts.put(
                    outputIndex++,
                    sample.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                        .toShort()
                )
            }
        }
    }

    private fun ensureCapacity(totalFrames: Int, totalSamples: Int) {
        if (linearSamples.size < totalSamples) linearSamples = FloatArray(totalSamples)
        if (requiredGain.size < totalFrames) requiredGain = FloatArray(totalFrames)
        val lookaheadFrames = (sampleRate * LIMITER_LOOKAHEAD_MS / 1000f)
            .roundToInt()
            .coerceAtLeast(1)
        val dequeSize = totalFrames + lookaheadFrames + 4
        if (limiterDeque.size < dequeSize) limiterDeque = IntArray(dequeSize)
    }

    private fun resetDynamics() {
        blockFullSq = 0.0
        blockBandSq = 0.0
        blockFrames = 0
        speechActivity = 0f
        hasSpeechEstimate = false
        averageSpeechDb = -30f
        smoothedLevelGainDb = 0f
        smoothedCompressorGainDb = 0f
        smoothedExpanderGainDb = 0f
        targetGainLinear = 1f
        smoothedGainLinear = 1f
        limiterGain = 1f
    }

    private companion object {
        const val BLOCK_FRAMES = 64
        const val SPEECH_ACTIVITY_THRESHOLD = 0.5f
        const val MIN_SPEECH_BAND_DB = -70f
        const val ACTIVITY_ATTACK_MS = 20f
        const val ACTIVITY_RELEASE_MS = 180f
        const val LEVEL_SMOOTHING_MS = 300f
        const val LEVEL_ATTACK_MS = 40f
        const val LEVEL_RELEASE_MS = 80f
        const val EXPANDER_ATTACK_MS = 10f
        const val EXPANDER_RELEASE_MS = 120f
        const val GAIN_SMOOTHING_MS = 1.5f
        const val LIMITER_LOOKAHEAD_MS = 2f
        const val LIMITER_RELEASE_MS = 60f

        const val DEFAULT_PERCENT = 50

        // 0% is completely neutral; 100% is the strongest levelling/compression character.
        val NEUTRAL_STAGE = CompressionStage(
            targetLevelDb = -17f,
            thresholdOffsetDb = 3f,
            ratio = 1f,
            attackMs = 20f,
            releaseMs = 200f,
            maxBoostDb = 0f,
            maxCutDb = 0f,
            expandDb = 0f,
            kneeDb = 8f,
            ceilingDb = 0f
        )

        val MAX_STAGE = CompressionStage(
            targetLevelDb = -15f,
            thresholdOffsetDb = 1f,
            ratio = 5.5f,
            attackMs = 3f,
            releaseMs = 80f,
            maxBoostDb = 32f,
            maxCutDb = 11f,
            expandDb = 6f,
            kneeDb = 8f,
            ceilingDb = -2f
        )

        fun stageForPercent(percent: Int): CompressionStage {
            val t = percent.coerceIn(0, 100) / 100f
            return CompressionStage(
                targetLevelDb = lerp(NEUTRAL_STAGE.targetLevelDb, MAX_STAGE.targetLevelDb, t),
                thresholdOffsetDb = lerp(
                    NEUTRAL_STAGE.thresholdOffsetDb, MAX_STAGE.thresholdOffsetDb, t
                ),
                ratio = lerp(NEUTRAL_STAGE.ratio, MAX_STAGE.ratio, t),
                attackMs = lerp(NEUTRAL_STAGE.attackMs, MAX_STAGE.attackMs, t),
                releaseMs = lerp(NEUTRAL_STAGE.releaseMs, MAX_STAGE.releaseMs, t),
                maxBoostDb = lerp(NEUTRAL_STAGE.maxBoostDb, MAX_STAGE.maxBoostDb, t),
                maxCutDb = lerp(NEUTRAL_STAGE.maxCutDb, MAX_STAGE.maxCutDb, t),
                expandDb = lerp(NEUTRAL_STAGE.expandDb, MAX_STAGE.expandDb, t),
                kneeDb = MAX_STAGE.kneeDb,
                ceilingDb = lerp(NEUTRAL_STAGE.ceilingDb, MAX_STAGE.ceilingDb, t)
            )
        }

        fun lerp(from: Float, to: Float, t: Float): Float = from + (to - from) * t

        fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)

        fun softKneeGainReduction(overDb: Float, ratio: Float, kneeDb: Float): Float {
            val slope = 1f - 1f / ratio
            val halfKnee = kneeDb / 2f
            return when {
                overDb <= -halfKnee -> 0f
                overDb >= halfKnee -> overDb * slope
                else -> {
                    val position = overDb + halfKnee
                    slope * position * position / (2f * kneeDb)
                }
            }
        }

        fun perSampleCoefficient(timeMs: Float, sampleRate: Int): Float {
            if (timeMs <= 0f) return 1f
            return 1f - exp(-1000f / (timeMs * sampleRate))
        }

        fun perBlockCoefficient(blockFrames: Int, sampleRate: Int, timeMs: Float): Float {
            if (timeMs <= 0f) return 1f
            val blockDurationMs = blockFrames * 1000f / sampleRate
            return 1f - exp(-blockDurationMs / timeMs)
        }
    }
}
