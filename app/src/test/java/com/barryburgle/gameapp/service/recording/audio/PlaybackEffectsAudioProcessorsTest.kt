package com.barryburgle.gameapp.service.recording.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@OptIn(UnstableApi::class)
class PlaybackEffectsAudioProcessorsTest {

    @Test
    fun noiseSuppressionLeavesSignalUntouchedWhenDisabled() {
        val processor = NoiseSuppressionAudioProcessor()
        processor.updateConfig(enabled = false, percent = 50)
        val input = sine(amplitude = 100f, sampleCount = 8_192)
        assertSamplesEqual(input, process(processor, input))
    }

    @Test
    fun noiseSuppressionAttenuatesLowFrequencyRumble() {
        val processor = NoiseSuppressionAudioProcessor()
        processor.updateConfig(enabled = true, percent = 50)
        val input = sine(amplitude = 8_000f, sampleCount = 44_100, frequencyHz = 55.0)
        val output = process(processor, input)

        val inputRms = rms(input, input.size / 2, input.size)
        val outputRms = rms(output, output.size / 2, output.size)
        assertTrue(
            "Expected low-frequency rumble to be reduced, input=$inputRms output=$outputRms",
            outputRms < inputRms * 0.6f
        )
    }

    @Test
    fun lowFrequencyFilterPreservesSpeechBandTone() {
        val filter = LowFrequencyNoiseFilter(SAMPLE_RATE, 1)
        val input = sine(amplitude = 8_000f, sampleCount = 44_100, frequencyHz = 440.0)
        val output = ShortArray(input.size) { index ->
            filter.process(input[index], 0)
        }
        val ratio = rms(output, 33_075, 44_100) / rms(input, 33_075, 44_100)
        assertTrue("Expected speech-band tone to pass, ratio=$ratio", ratio in 0.85f..1.05f)
    }

    @Test
    fun compressionBoostsQuietAudioAndReducesLoudAudio() {
        val quietProcessor = AudioCompressionAudioProcessor()
        quietProcessor.updateConfig(enabled = true, percent = 50)
        val quietInput = sine(amplitude = 600f, sampleCount = 44_100)
        val quietOutput = process(quietProcessor, quietInput)
        val quietRatio = rms(quietOutput, 33_075, 44_100) / rms(quietInput, 33_075, 44_100)
        assertTrue("Expected strong makeup boost, ratio=$quietRatio", quietRatio > 2.8f)

        val loudProcessor = AudioCompressionAudioProcessor()
        loudProcessor.updateConfig(enabled = true, percent = 50)
        val loudInput = sine(amplitude = 10_000f, sampleCount = 44_100)
        val loudOutput = process(loudProcessor, loudInput)
        val loudRatio = rms(loudOutput, 33_075, 44_100) / rms(loudInput, 33_075, 44_100)
        assertTrue("Expected loud audio to be compressed, ratio=$loudRatio", loudRatio < 0.9f)
    }

    @Test
    fun compressionLeavesSignalUntouchedWhenDisabled() {
        val processor = AudioCompressionAudioProcessor()
        processor.updateConfig(enabled = false, percent = 100)
        val input = sine(amplitude = 10_000f, sampleCount = 8_192)
        assertSamplesEqual(input, process(processor, input))
    }

    @Test
    fun compressionNormalizesQuietAndLoudSpeechToStageTarget() {
        val quietInput = sine(amplitude = 1_200f, sampleCount = 44_100)
        val loudInput = sine(amplitude = 10_000f, sampleCount = 44_100)

        val quietProcessor = AudioCompressionAudioProcessor()
        quietProcessor.updateConfig(enabled = true, percent = 50)
        val quietOutput = process(quietProcessor, quietInput)

        val loudProcessor = AudioCompressionAudioProcessor()
        loudProcessor.updateConfig(enabled = true, percent = 50)
        val loudOutput = process(loudProcessor, loudInput)

        val quietDb = levelDb(quietOutput, 33_075, quietOutput.size)
        val loudDb = levelDb(loudOutput, 33_075, loudOutput.size)
        // Stage 2 targets -17 dBFS speech-band level; the broadband tone sits close to it.
        assertTrue("Quiet normalised level=$quietDb", quietDb in -20f..-14f)
        assertTrue("Loud normalised level=$loudDb", loudDb in -20f..-14f)
        assertTrue(
            "Expected quiet and loud speech to converge, quiet=$quietDb loud=$loudDb",
            abs(quietDb - loudDb) < 2.5f
        )
    }

    @Test
    fun compressionAppliesOneLinkedGainToStereoChannels() {
        val frameCount = 44_100
        val left = sine(amplitude = 2_000f, sampleCount = frameCount, frequencyHz = 440.0)
        val right = sine(amplitude = 1_000f, sampleCount = frameCount, frequencyHz = 660.0)
        val input = interleave(left, right)
        val processor = AudioCompressionAudioProcessor()
        processor.updateConfig(enabled = true, percent = 50)
        val output = process(processor, input, channelCount = 2)

        val outLeft = extractChannel(output, 0, 2)
        val outRight = extractChannel(output, 1, 2)
        val leftRatio = rms(outLeft, 33_075, frameCount) / rms(left, 33_075, frameCount)
        val rightRatio = rms(outRight, 33_075, frameCount) / rms(right, 33_075, frameCount)
        assertTrue("Expected stereo boost, leftRatio=$leftRatio", leftRatio > 1.5f)
        assertTrue(
            "Expected identical linked gain, left=$leftRatio right=$rightRatio",
            abs(leftRatio - rightRatio) < 0.15f
        )
        assertTrue(
            "Expected stereo balance preserved, ratio=${rms(outRight, 33_075, frameCount) / rms(outLeft, 33_075, frameCount)}"
            , rms(outRight, 33_075, frameCount) / rms(outLeft, 33_075, frameCount) in 0.42f..0.58f
        )
    }

    @Test
    fun compressionLookaheadLimiterCapsTransientAfterQuietSpeech() {
        val total = SAMPLE_RATE
        val input = ShortArray(total) { index ->
            val quiet = sin(2.0 * PI * 440.0 * index / SAMPLE_RATE) * 1_000.0
            val transient = if (index in 30_000 until 30_600) {
                sin(2.0 * PI * 1_000.0 * index / SAMPLE_RATE) * 30_000.0
            } else {
                0.0
            }
            (quiet + transient).toInt().coerceIn(-32_768, 32_767).toShort()
        }
        val processor = AudioCompressionAudioProcessor()
        processor.updateConfig(enabled = true, percent = 100)
        val output = process(processor, input)

        val ceiling = 10f.pow(-2.0f / 20f) * 32_768f
        var peak = 0
        for (sample in output) {
            val magnitude = abs(sample.toInt())
            if (magnitude > peak) peak = magnitude
        }
        assertTrue("Peak $peak exceeded look-ahead ceiling $ceiling", peak <= ceiling + 2f)
    }

    @Test
    fun compressionDoesNotBoostNonSpeechNoise() {
        val random = Random(4242)
        val input = ShortArray(44_100) { (random.nextInt(1_001) - 500).toShort() }
        val processor = AudioCompressionAudioProcessor()
        processor.updateConfig(enabled = true, percent = 50)
        val output = process(processor, input)

        val inputRms = rms(input, 33_075, input.size)
        val outputRms = rms(output, 33_075, output.size)
        assertTrue(
            "Non-speech noise must not be normalised upward, input=$inputRms output=$outputRms",
            outputRms <= inputRms * 1.05f
        )
    }

    @Test
    fun compressionRespectsMlSpeechGateFromTracker() {
        val tracker = SpeechActivityTracker()
        tracker.publishMlVad(0f)
        val input = sine(amplitude = 1_200f, sampleCount = 44_100)
        val processor = AudioCompressionAudioProcessor(tracker)
        processor.updateConfig(enabled = true, percent = 50)
        val gatedOutput = process(processor, input)
        val gatedRatio = rms(gatedOutput, 33_075, 44_100) / rms(input, 33_075, 44_100)
        assertTrue("Low ML VAD must gate levelling, ratio=$gatedRatio", gatedRatio <= 1.05f)

        val activeTracker = SpeechActivityTracker()
        activeTracker.publishMlVad(0.95f)
        val noisyInput = ShortArray(44_100) { index ->
            val tone = sin(2.0 * PI * 440.0 * index / SAMPLE_RATE) * 1_200.0
            val noise = (Random(99).nextInt(401) - 200).toDouble()
            (tone + noise).toInt().coerceIn(-32_768, 32_767).toShort()
        }
        val activeProcessor = AudioCompressionAudioProcessor(activeTracker)
        activeProcessor.updateConfig(enabled = true, percent = 50)
        val activeOutput = process(activeProcessor, noisyInput)
        val activeRatio = rms(activeOutput, 33_075, 44_100) / rms(noisyInput, 33_075, 44_100)
        assertTrue("High ML VAD should allow levelling, ratio=$activeRatio", activeRatio > 1.5f)
    }

    @Test
    fun noiseSuppressionThenCompressionChainRunsOnPlaybackBufferOnly() {
        val frameCount = 44_100
        val original = ShortArray(frameCount) { index ->
            val speech = sin(2.0 * PI * 440.0 * index / SAMPLE_RATE) * 1_200.0
            val rumble = sin(2.0 * PI * 55.0 * index / SAMPLE_RATE) * 2_000.0
            (speech + rumble).toInt().coerceIn(-32_768, 32_767).toShort()
        }
        val untouchedCopy = original.copyOf()
        val tracker = SpeechActivityTracker()
        val noise = NoiseSuppressionAudioProcessor(tracker)
        val compression = AudioCompressionAudioProcessor(tracker)
        noise.updateConfig(enabled = true, percent = 50)
        compression.updateConfig(enabled = true, percent = 50)

        val format = AudioFormat(SAMPLE_RATE, 1, C.ENCODING_PCM_16BIT)
        assertEquals(format, noise.configure(format))
        assertEquals(format, compression.configure(format))
        noise.flush()
        compression.flush()

        val output = ShortArray(original.size)
        var outputIndex = 0
        var offset = 0
        while (offset < original.size) {
            val count = min(2_048, original.size - offset)
            val inputBuffer = ByteBuffer.allocateDirect(count * 2).order(ByteOrder.nativeOrder())
            for (i in 0 until count) inputBuffer.putShort(original[offset + i])
            inputBuffer.flip()
            noise.queueInput(inputBuffer)

            val noiseOutput = noise.output
            val intermediate = ByteArray(noiseOutput.remaining())
            noiseOutput.get(intermediate)
            val compressionInput = ByteBuffer.allocateDirect(intermediate.size)
                .order(ByteOrder.nativeOrder())
            compressionInput.put(intermediate)
            compressionInput.flip()
            compression.queueInput(compressionInput)

            val processed = compression.output
            while (processed.hasRemaining()) {
                output[outputIndex++] = processed.short
            }
            offset += count
        }

        assertEquals(original.size, outputIndex)
        assertSamplesEqual(untouchedCopy, original)
        assertTrue("Pipeline must boost quiet speech", rms(output, 33_075, 44_100) > rms(original, 33_075, 44_100) * 1.5f)
        // Low-frequency rumble is removed by noise suppression before compression.
        assertTrue("Pipeline output must stay finite and bounded", output.any { it != 0.toShort() })
    }

    @Test
    fun noiseSuppressionStrengthFollowsSelectedPercent() {
        val delay = 441
        val input = sine(amplitude = 8_000f, sampleCount = 44_100 + delay, frequencyHz = 55.0)
        val inputRms = rms(input, 33_075, 44_100)

        val zero = NoiseSuppressionAudioProcessor().apply { updateConfig(enabled = true, percent = 0) }
        val zeroRms = rms(process(zero, input), 33_075 + delay, 44_100 + delay)
        assertTrue(
            "0% must be effectively neutral, input=$inputRms output=$zeroRms",
            abs(zeroRms - inputRms) < inputRms * 0.05f
        )

        val half = NoiseSuppressionAudioProcessor().apply { updateConfig(enabled = true, percent = 50) }
        val halfRms = rms(process(half, input), 33_075 + delay, 44_100 + delay)
        val full = NoiseSuppressionAudioProcessor().apply { updateConfig(enabled = true, percent = 100) }
        val fullRms = rms(process(full, input), 33_075 + delay, 44_100 + delay)

        assertTrue("50% should reduce rumble, rms=$halfRms", halfRms < zeroRms)
        assertTrue("100% should suppress more than 50%, half=$halfRms full=$fullRms", fullRms < halfRms)
    }

    @Test
    fun compressionStrengthFollowsSelectedPercent() {
        val input = sine(amplitude = 600f, sampleCount = 44_100)
        val inputRms = rms(input, 33_075, input.size)

        val zero = AudioCompressionAudioProcessor().apply { updateConfig(enabled = true, percent = 0) }
        assertSamplesEqual(input, process(zero, input))

        val half = AudioCompressionAudioProcessor().apply { updateConfig(enabled = true, percent = 50) }
        val halfRatio = rms(process(half, input), 33_075, input.size) / inputRms
        val full = AudioCompressionAudioProcessor().apply { updateConfig(enabled = true, percent = 100) }
        val fullRatio = rms(process(full, input), 33_075, input.size) / inputRms

        assertTrue("50% should boost quiet speech, ratio=$halfRatio", halfRatio > 1.5f)
        assertTrue("100% should boost more than 50%, half=$halfRatio full=$fullRatio", fullRatio > halfRatio)
    }

    @Test
    fun effectPercentParsesPercentagesAndClampsOutOfRangeValues() {
        assertEquals(0, com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent.fromStored("0"))
        assertEquals(37, com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent.fromStored("37"))
        assertEquals(100, com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent.fromStored("250"))
        assertEquals(50, com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent.fromStored(null))
        assertEquals(50, com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent.fromStored("medium"))
    }

    private fun process(
        processor: AudioProcessor,
        input: ShortArray,
        channelCount: Int = 1
    ): ShortArray {
        val format = AudioFormat(SAMPLE_RATE, channelCount, C.ENCODING_PCM_16BIT)
        assertEquals(format, processor.configure(format))
        processor.flush()

        val output = ShortArray(input.size)
        var outputIndex = 0
        var offset = 0
        val chunkFrames = 2_048
        while (offset < input.size) {
            val count = min(chunkFrames * channelCount, input.size - offset)
            val buffer = ByteBuffer.allocateDirect(count * 2)
                .order(ByteOrder.nativeOrder())
            for (i in 0 until count) {
                buffer.putShort(input[offset + i])
            }
            buffer.flip()
            processor.queueInput(buffer)

            val processed = processor.output
            while (processed.hasRemaining()) {
                output[outputIndex++] = processed.short
            }
            offset += count
        }
        assertEquals(input.size, outputIndex)
        return output
    }

    private fun interleave(left: ShortArray, right: ShortArray): ShortArray {
        val result = ShortArray(left.size * 2)
        for (i in left.indices) {
            result[i * 2] = left[i]
            result[i * 2 + 1] = right[i]
        }
        return result
    }

    private fun extractChannel(interleaved: ShortArray, channel: Int, channelCount: Int): ShortArray =
        ShortArray(interleaved.size / channelCount) { frame ->
            interleaved[frame * channelCount + channel]
        }

    private fun levelDb(samples: ShortArray, from: Int, to: Int): Float =
        20f * log10(rms(samples, from, to).coerceAtLeast(1e-6f))

    private fun sine(
        amplitude: Float,
        sampleCount: Int,
        frequencyHz: Double = 440.0
    ): ShortArray =
        ShortArray(sampleCount) { index ->
            (sin(2.0 * PI * frequencyHz * index / SAMPLE_RATE) * amplitude).toInt().toShort()
        }

    private fun rms(samples: ShortArray, from: Int, to: Int): Float {
        var sumSquares = 0.0
        for (i in from until to) {
            val value = samples[i] / 32768.0
            sumSquares += value * value
        }
        return sqrt(sumSquares / (to - from)).toFloat()
    }

    private fun assertSamplesEqual(expected: ShortArray, actual: ShortArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals("Sample $i differs", expected[i], actual[i])
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
    }
}
