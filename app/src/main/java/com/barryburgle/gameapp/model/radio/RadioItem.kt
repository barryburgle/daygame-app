package com.barryburgle.gameapp.model.radio

import java.util.Locale

/**
 * One media file available to the radio, together with the state stored in the radio cache.
 *
 * [lastPlayedAtMillis] is 0 while the item was never selected by the radio. Once selected it
 * receives the wall-clock timestamp of that moment so recently played items can be skipped.
 */
data class RadioItem(
    val path: String,
    val title: String,
    val durationMs: Long,
    val lastPlayedAtMillis: Long = 0L
) {
    val isVideo: Boolean
        get() = path.substringAfterLast('.', "").lowercase(Locale.US) in VIDEO_EXTENSIONS

    companion object {
        private val VIDEO_EXTENSIONS = setOf(
            ".mp4", ".mkv", ".webm", ".mov", ".avi", ".3gp", ".m4v", ".ts"
        )
    }
}
