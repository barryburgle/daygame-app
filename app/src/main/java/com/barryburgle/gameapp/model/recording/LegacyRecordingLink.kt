package com.barryburgle.gameapp.model.recording

/**
 * A legacy recording found on disk, optionally associated with an event through the legacy cache
 * key (`session_<id>`, `set_<id>`, `date_<id>`).
 */
data class LegacyRecordingLink(
    val filePath: String,
    val eventKey: String? = null
)
