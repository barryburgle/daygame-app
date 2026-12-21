package com.barryburgle.gameapp.service.recording.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.util.UnstableApi
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Random
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

@RunWith(AndroidJUnit4::class)
@OptIn(UnstableApi::class)
class RnnoiseInstrumentationTest {

    @Test
    fun nativeEngineProcessesEverySupportedSampleRate() {
        for (sampleRate in intArrayOf(16_000, 32_000, 44_100, 48_000)) {
            val enhancer = RnnoiseStreamingEnhancer(sampleRate)
            try {
                val frameSamples = enhancer.frameSamples
                val input = ShortArray(frameSamples) { index ->
                    (sin(2.0 * PI * 440.0 * index / sampleRate) * 8_000.0).toInt().toShort()
                }
                val output = ShortArray(frameSamples)
                for (frame in 0 until 20) {
                    val vad = enhancer.processFrame(input, output)
                    assertTrue("VAD out of range at $sampleRate Hz: $vad", vad in 0f..1f)
                }
                assertTrue("No audio produced at $sampleRate Hz", output.any { it != 0.toShort() })
            } finally {
                enhancer.close()
            }
        }
    }

    @Test
    fun nativeEngineSuppressesBroadbandNoiseAt16kHz() {
        val enhancer = RnnoiseStreamingEnhancer(16_000)
        try {
            val frameSamples = enhancer.frameSamples
            val random = Random(1234)
            val input = ShortArray(frameSamples)
            val output = ShortArray(frameSamples)
            var inputEnergy = 0.0
            var outputEnergy = 0.0
            val processedFrames = 100

            repeat(processedFrames) { frame ->
                for (i in 0 until frameSamples) {
                    input[i] = (random.nextInt(16_000) - 8_000).toShort()
                }
                enhancer.processFrame(input, output)
                if (frame >= 20) {
                    for (sample in input) {
                        val value = sample / 32768.0
                        inputEnergy += value * value
                    }
                    for (sample in output) {
                        val value = sample / 32768.0
                        outputEnergy += value * value
                    }
                }
            }

            val inputRms = sqrt(inputEnergy / ((processedFrames - 20) * frameSamples))
            val outputRms = sqrt(outputEnergy / ((processedFrames - 20) * frameSamples))
            assertTrue(
                "Expected RNNoise to suppress broadband noise, input=$inputRms output=$outputRms",
                outputRms < inputRms * 0.5
            )
        } finally {
            enhancer.close()
        }
    }

    @Test
    fun noiseSuppressionPublishesMlVadAndChainsIntoCompressionOnDevice() {
        val tracker = SpeechActivityTracker()
        val noise = NoiseSuppressionAudioProcessor(tracker)
        val compression = AudioCompressionAudioProcessor(tracker)
        noise.updateConfig(enabled = true, intensity = 2)
        compression.updateConfig(enabled = true, intensity = 2)
        val format = AudioFormat(16_000, 1, C.ENCODING_PCM_16BIT)
        assertEquals(format, noise.configure(format))
        assertEquals(format, compression.configure(format))
        noise.flush()
        compression.flush()

        val frameSamples = 160
        var sawMlVad = false
        var outputEnergy = 0.0
        var outputSamples = 0
        val blocks = 40

        repeat(blocks) { block ->
            val inputBuffer = ByteBuffer.allocateDirect(frameSamples * 2)
                .order(ByteOrder.nativeOrder())
            for (i in 0 until frameSamples) {
                val tone = sin(2.0 * PI * 440.0 * i / 16_000.0) * 1_200.0
                val sample = (tone + if (block % 2 == 0) 300.0 else -300.0).toInt().toShort()
                inputBuffer.putShort(sample)
            }
            inputBuffer.flip()
            noise.queueInput(inputBuffer)
            val noiseOut = noise.output
            val intermediate = ByteArray(noiseOut.remaining())
            noiseOut.get(intermediate)
            if (tracker.mlVadProbability != null) sawMlVad = true

            val compressionInput = ByteBuffer.allocateDirect(intermediate.size)
                .order(ByteOrder.nativeOrder())
            compressionInput.put(intermediate)
            compressionInput.flip()
            compression.queueInput(compressionInput)

            val output = compression.output
            while (output.hasRemaining()) {
                val sample = output.short / 32768.0
                if (block >= 15) {
                    outputEnergy += sample * sample
                    outputSamples++
                }
            }
        }

        assertTrue("Expected native RNNoise to publish ML VAD probability", sawMlVad)
        val outputRms = sqrt(outputEnergy / outputSamples)
        assertTrue("Expected compressed speech output, rms=$outputRms", outputRms > 0.02)
    }

    @Test
    fun noiseProcessorSuppressesStereoNoiseWithNativeEngine() {
        val processor = NoiseSuppressionAudioProcessor()
        processor.updateConfig(enabled = true, intensity = 2)
        val format = AudioFormat(16_000, 2, C.ENCODING_PCM_16BIT)
        assertEquals(format, processor.configure(format))
        processor.flush()

        val frameSamples = 160
        val random = Random(5678)
        val inputBuffer = ByteBuffer.allocateDirect(frameSamples * 2 * 2)
            .order(ByteOrder.nativeOrder())
        val inputSamples = ShortArray(frameSamples * 2)
        var inputEnergy = 0.0
        var outputEnergy = 0.0
        val processedBlocks = 100

        repeat(processedBlocks) { block ->
            inputBuffer.clear()
            for (i in inputSamples.indices) {
                val sample = (random.nextInt(16_000) - 8_000).toShort()
                inputSamples[i] = sample
                inputBuffer.putShort(sample)
            }
            inputBuffer.flip()
            processor.queueInput(inputBuffer)

            val output = processor.output
            while (output.hasRemaining()) {
                val sample = output.short / 32768.0
                if (block >= 20) {
                    outputEnergy += sample * sample
                }
            }
            if (block >= 20) {
                for (sample in inputSamples) {
                    val value = sample / 32768.0
                    inputEnergy += value * value
                }
            }
        }

        val inputRms = sqrt(inputEnergy / ((processedBlocks - 20) * frameSamples * 2))
        val outputRms = sqrt(outputEnergy / ((processedBlocks - 20) * frameSamples * 2))
        assertTrue(
            "Expected stereo noise processor to suppress broadband noise, input=$inputRms output=$outputRms",
            outputRms < inputRms * 0.7
        )
    }
}
