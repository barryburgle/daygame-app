package com.barryburgle.gameapp.service.recording

data class RecordingNoteMarker(
    val minute: Int,
    val positionMs: Int,
    val isPositive: Boolean,
    val lineText: String
)

class RecordingReviewService {

    companion object {
        private val LINE_REGEX = Regex(
            """^\s*\[(?:(\d+)'(?:(\d+)"?)?|(\d+)")]\s*(✅|❌|✓|✗)\s*(.*)$"""
        )

        fun formatNoteLine(positionMs: Int, isPositive: Boolean, noteText: String): String {
            val totalSeconds = positionMs.coerceAtLeast(0) / 1_000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            val timestamp = if (seconds == 0) {
                "[$minutes']"
            } else {
                "[$minutes'${seconds.toString().padStart(2, '0')}\"]"
            }
            val icon = if (isPositive) "✅" else "❌"
            val cleanText = noteText.trim()
            return if (cleanText.isEmpty()) "$timestamp $icon" else "$timestamp $icon $cleanText"
        }

        fun appendNoteToBody(
            existingBody: String,
            positionMs: Int,
            isPositive: Boolean,
            noteText: String
        ): String {
            val newLine = formatNoteLine(positionMs, isPositive, noteText)
            return if (existingBody.isBlank()) {
                newLine
            } else {
                existingBody.trimEnd() + "\n" + newLine
            }
        }

        fun extractMarkers(body: String, durationMs: Int): List<RecordingNoteMarker> {
            if (body.isBlank()) return emptyList()
            return body.lines().mapNotNull { rawLine ->
                val match = LINE_REGEX.matchEntire(rawLine) ?: return@mapNotNull null
                val minutes = match.groupValues[1].toIntOrNull()
                val secondsPart = match.groupValues[2].toIntOrNull()
                val secondsOnly = match.groupValues[3].toIntOrNull()
                val minute = minutes ?: 0
                val seconds = when {
                    secondsOnly != null -> secondsOnly
                    secondsPart != null -> secondsPart
                    else -> 0
                }
                val symbol = match.groupValues[4]
                val isPositive = symbol == "✅" || symbol == "✓"
                val rawMs = minute * 60_000 + seconds * 1_000
                val clampedMs =
                    if (durationMs > 0) rawMs.coerceIn(0, durationMs) else rawMs.coerceAtLeast(0)
                RecordingNoteMarker(
                    minute = minute,
                    positionMs = clampedMs,
                    isPositive = isPositive,
                    lineText = rawLine.trim()
                )
            }
        }
    }
}