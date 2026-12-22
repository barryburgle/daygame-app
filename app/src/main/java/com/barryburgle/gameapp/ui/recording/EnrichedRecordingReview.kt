package com.barryburgle.gameapp.ui.recording

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import com.barryburgle.gameapp.event.RecordingReviewEvent
import com.barryburgle.gameapp.model.date.Date
import com.barryburgle.gameapp.model.enums.EventTypeEnum
import com.barryburgle.gameapp.model.lead.Lead
import com.barryburgle.gameapp.model.recording.LegacyRecordingLink
import com.barryburgle.gameapp.model.recording.RecordingReview
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.lead.LeadFilterService
import com.barryburgle.gameapp.service.recording.RecordingService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * A recording_review row resolved against the recordings on disk and the leads timeline.
 * [recordedAt] is the actual recording moment (file metadata/name/mtime) and only falls back
 * to the event startHour carried by [RecordingReview.recordingDate] when the file cannot be read.
 * [linkedLead] is the next lead taken after the recording (event-associated lead/session first,
 * otherwise the next same-day lead).
 */
data class EnrichedRecordingReview(
    val review: RecordingReview,
    val recordedAt: OffsetDateTime?,
    val linkedLead: Lead?
)

/**
 * Resolves the stored reviews lazily for the current screen composition. File timestamps are read
 * on the IO dispatcher once per [reviews] list change, then all app-side linking is pure.
 */
@Composable
fun rememberEnrichedRecordingReview(
    reviews: List<RecordingReview>,
    allLeads: List<Lead>,
    allSessions: List<AbstractSession> = emptyList(),
    allSets: List<SingleSet> = emptyList(),
    allDates: List<Date> = emptyList()
): List<EnrichedRecordingReview> {
    val timesMillis by produceState(
        initialValue = emptyMap<Long, Long>(),
        key1 = reviews
    ) {
        value = withContext(Dispatchers.IO) {
            reviews.associate { review ->
                review.id to recordingTimeMillisOf(review)
            }
        }
    }
    return remember(reviews, timesMillis, allLeads, allSessions, allSets, allDates) {
        resolveEnrichedRecordingReview(
            reviews = reviews,
            timesMillis = timesMillis,
            allLeads = allLeads,
            allSets = allSets,
            allDates = allDates
        )
    }
}

private val APP_RECORDING_FILE_NAME_REGEX =
    Regex("^dg(\\d+)_(\\d{8})_(\\d{6})\\..+$", RegexOption.IGNORE_CASE)
private val APP_RECORDING_DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss")

/**
 * Adds a card for every recording file that does not have a persisted review yet, so Listen back
 * can show past recordings and let the user start a review straight from the card.
 *
 * App recordings are named `dg<sessionId>_yyyyMMdd_HHmmss.m4a`: the session id and event start
 * hour are recovered from the name/session so the resulting card opens the same review key that
 * the session card would use. Files that cannot be parsed still get a generic recording card.
 */
fun mergeRecordingReviewsWithRecordings(
    reviews: List<RecordingReview>,
    recordingFileNames: List<String>,
    recordingsFolder: String,
    legacyRecordings: List<LegacyRecordingLink> = emptyList(),
    allSessions: List<AbstractSession> = emptyList(),
    allSets: List<SingleSet> = emptyList(),
    allDates: List<Date> = emptyList()
): List<RecordingReview> {
    if (recordingFileNames.isEmpty() && legacyRecordings.isEmpty()) return reviews
    val folder = RecordingService.recordingsFolder(recordingsFolder)
    val seenPaths = reviews
        .mapNotNull { it.recordingPath?.trim()?.takeIf(String::isNotEmpty) }
        .map { File(it).normalize().path }
        .toMutableSet()
    val sessionsById = allSessions.associateBy { it.id }
    val setsById = allSets.associateBy { it.id }
    val datesById = allDates.associateBy { it.id }

    var syntheticId = -1L
    val appRecordingReviews = recordingFileNames.mapNotNull { fileName ->
        val absolutePath = File(folder, fileName).absolutePath
        if (!seenPaths.add(File(absolutePath).normalize().path)) return@mapNotNull null
        val parsed = parseAppRecordingFileName(fileName)
        val session = parsed?.sessionId?.let { sessionsById[it] }
        val recordingDate = session?.startHour
            ?: parsed?.localDateTime?.let {
                it.atZone(ZoneId.systemDefault())
                    .toOffsetDateTime()
                    .format(FormatService.SAVE_TIME_FORMATTER)
            }
            .orEmpty()
        RecordingReview(
            id = syntheticId--,
            eventType = if (parsed?.sessionId != null) EventTypeEnum.SESSION.getField() else "Recording",
            eventId = parsed?.sessionId,
            recordingPath = absolutePath,
            recordingDate = recordingDate.takeIf { it.isNotBlank() },
            body = ""
        )
    }
    val legacyRecordingReviews = legacyRecordings.mapNotNull { link ->
        val absolutePath = File(link.filePath).absolutePath
        if (!seenPaths.add(File(link.filePath).normalize().path)) return@mapNotNull null
        val (eventType, eventId) = parseLegacyEventKey(link.eventKey)
        val recordingDate = when (eventType) {
            EventTypeEnum.SESSION.getField() -> sessionsById[eventId]?.startHour
            EventTypeEnum.SET.getField() -> setsById[eventId]?.startHour
            EventTypeEnum.DATE.getField() -> datesById[eventId]?.startHour
            else -> null
        }
        RecordingReview(
            id = syntheticId--,
            eventType = eventType,
            eventId = eventId,
            recordingPath = absolutePath,
            recordingDate = recordingDate?.takeIf { it.isNotBlank() },
            body = ""
        )
    }
    return reviews + appRecordingReviews + legacyRecordingReviews
}

private fun parseLegacyEventKey(eventKey: String?): Pair<String, Long?> {
    val trimmed = eventKey?.trim().orEmpty()
    val eventId = trimmed.substringAfter('_', missingDelimiterValue = "").toLongOrNull()
    val eventType = when (trimmed.substringBefore('_', missingDelimiterValue = "")) {
        "session" -> EventTypeEnum.SESSION.getField()
        "set" -> EventTypeEnum.SET.getField()
        "date" -> EventTypeEnum.DATE.getField()
        else -> "Recording"
    }
    return eventType to eventId
}

private data class ParsedAppRecordingFileName(
    val sessionId: Long?,
    val localDateTime: LocalDateTime?
)

private fun parseAppRecordingFileName(fileName: String): ParsedAppRecordingFileName? {
    val match = APP_RECORDING_FILE_NAME_REGEX.matchEntire(fileName) ?: return null
    val sessionId = match.groupValues[1].toLongOrNull()
    val localDateTime = runCatching {
        LocalDateTime.parse(
            "${match.groupValues[2]}_${match.groupValues[3]}",
            APP_RECORDING_DATE_FORMATTER
        )
    }.getOrNull()
    return ParsedAppRecordingFileName(sessionId, localDateTime)
}

fun recordingTimeMillisOf(review: RecordingReview): Long {
    val path = review.recordingPath
    if (path.isNullOrBlank()) return 0L
    val dateWrittenMs = RecordingService.readableDateWrittenOf(path)
    return if (dateWrittenMs > 0L) dateWrittenMs else 0L
}

fun recordedAtOf(review: RecordingReview, timeMillis: Long): OffsetDateTime? {
    if (timeMillis > 0L) {
        return OffsetDateTime.ofInstant(
            Instant.ofEpochMilli(timeMillis),
            ZoneId.systemDefault()
        )
    }
    return LeadFilterService.parseTimestamp(review.recordingDate.orEmpty())
}

fun resolveEnrichedRecordingReview(
    reviews: List<RecordingReview>,
    timesMillis: Map<Long, Long>,
    allLeads: List<Lead>,
    allSets: List<SingleSet> = emptyList(),
    allDates: List<Date> = emptyList()
): List<EnrichedRecordingReview> {
    val leadsById = allLeads.associateBy { it.id }
    val setsById = allSets.associateBy { it.id }
    val datesById = allDates.associateBy { it.id }

    return reviews.map { review ->
        val recordedAt = recordedAtOf(review, timesMillis[review.id] ?: 0L)
        val linkedLead = linkedLeadFor(
            review = review,
            recordedAt = recordedAt,
            allLeads = allLeads,
            leadsById = leadsById,
            setsById = setsById,
            datesById = datesById
        )
        EnrichedRecordingReview(
            review = review,
            recordedAt = recordedAt,
            linkedLead = linkedLead
        )
    }
}

private fun linkedLeadFor(
    review: RecordingReview,
    recordedAt: OffsetDateTime?,
    allLeads: List<Lead>,
    leadsById: Map<Long, Lead>,
    setsById: Map<Long?, SingleSet>,
    datesById: Map<Long?, Date>
): Lead? {
    if (recordedAt == null) return null
    val eventType = review.eventType.trim().lowercase(Locale.ROOT)

    // 1. Prefer the lead already associated with the event the recording belongs to.
    val associatedLead = when (eventType) {
        "set" -> setsById[review.eventId]?.leadId?.let { leadsById[it] }
        "date" -> datesById[review.eventId]?.leadId?.let { leadsById[it] }
        "session" -> allLeads
            .filter { review.eventId != null && it.sessionId == review.eventId }
            .mapNotNull { lead ->
                val leadTime = LeadFilterService.parseTimestamp(lead.insertTime)
                    ?: return@mapNotNull null
                if (leadTime.isBefore(recordedAt)) return@mapNotNull null
                lead to leadTime
            }
            .minByOrNull { it.second }?.first

        else -> null
    }
    if (associatedLead != null) return associatedLead

    // 2. Fallback: next lead taken after the recording on the same calendar day.
    val recordedLocalDate = recordedAt
        .atZoneSameInstant(ZoneId.systemDefault())
        .toLocalDate()
    return allLeads
        .mapNotNull { lead ->
            val leadTime = LeadFilterService.parseTimestamp(lead.insertTime)
                ?: return@mapNotNull null
            if (!leadTime.isAfter(recordedAt)) return@mapNotNull null
            val leadLocalDate = leadTime
                .atZoneSameInstant(ZoneId.systemDefault())
                .toLocalDate()
            if (leadLocalDate != recordedLocalDate) return@mapNotNull null
            lead to leadTime
        }
        .minByOrNull { it.second }?.first
}

/**
 * Closest linked review that happened before [lead] (never after the lead was taken).
 */
fun closestReviewLinkForLead(
    lead: Lead,
    links: List<EnrichedRecordingReview>
): EnrichedRecordingReview? {
    val leadTime = LeadFilterService.parseTimestamp(lead.insertTime)
    val linked = links.filter { it.linkedLead?.id == lead.id }
    if (leadTime == null) {
        return linked.maxByOrNull { it.recordedAt?.toInstant()?.toEpochMilli() ?: Long.MIN_VALUE }
    }
    return linked
        .filter { link ->
            val recordedAt = link.recordedAt ?: return@filter true
            !recordedAt.isAfter(leadTime)
        }
        .maxByOrNull { it.recordedAt?.toInstant()?.toEpochMilli() ?: Long.MIN_VALUE }
}

/**
 * Event that opens the shared review player (Input or Radar routes it to its own playback state)
 * for this review row. A missing/deleted file still opens the top-only review editor.
 */
fun RecordingReview.toOpenReviewEvent(
    initialPositionMs: Int = 0
): RecordingReviewEvent.OpenRecordingReviewPlayer =
    RecordingReviewEvent.OpenRecordingReviewPlayer(
        eventType = eventType,
        eventId = eventId,
        recordingPath = recordingPath,
        recordingDate = recordingDate.orEmpty(),
        initialPositionMs = initialPositionMs
    )
