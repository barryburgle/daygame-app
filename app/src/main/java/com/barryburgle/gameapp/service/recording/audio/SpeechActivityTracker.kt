package com.barryburgle.gameapp.service.recording.audio

/**
 * Shares the ML speech-presence probability produced by RNNoise with later playback processors.
 *
 * [NoiseSuppressionAudioProcessor] publishes the probability returned by RNNoise for every 10 ms
 * frame. [AudioCompressionAudioProcessor] uses it to gate its speech-level estimator so pauses
 * and background noise are not normalised upward. When noise suppression is not running (or the
 * native engine is unavailable) the value is cleared and compression falls back to its own
 * lightweight speech-band detector.
 */
class SpeechActivityTracker {

    @Volatile
    var mlVadProbability: Float? = null
        private set

    fun publishMlVad(probability: Float) {
        mlVadProbability = probability.coerceIn(0f, 1f)
    }

    fun clearMlVad() {
        mlVadProbability = null
    }
}
