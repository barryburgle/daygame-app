package com.barryburgle.gameapp.service.recording

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.IBinder
import android.os.storage.StorageManager
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import com.barryburgle.gameapp.MainActivity
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.database.DaygameAppDatabase
import com.barryburgle.gameapp.model.enums.AudioPlaybackEffectPercent
import com.barryburgle.gameapp.model.enums.AudioRecordingQualityEnum
import com.barryburgle.gameapp.model.enums.RecordingActionEnum
import com.barryburgle.gameapp.model.recording.LegacyRecordingLink
import com.barryburgle.gameapp.model.recording.PlaybackProgress
import com.barryburgle.gameapp.model.recording.RecordingState
import com.barryburgle.gameapp.model.recording.RecordingStateEnum
import com.barryburgle.gameapp.model.session.AbstractSession
import com.barryburgle.gameapp.model.set.SingleSet
import com.barryburgle.gameapp.service.FormatService
import com.barryburgle.gameapp.service.notification.NotificationService
import com.barryburgle.gameapp.service.radio.RadioService
import com.barryburgle.gameapp.service.recording.RecordingService.Companion.dateWrittenOf
import com.barryburgle.gameapp.service.recording.audio.AudioCompressionAudioProcessor
import com.barryburgle.gameapp.service.recording.audio.NoiseSuppressionAudioProcessor
import com.barryburgle.gameapp.service.recording.audio.SpeechActivityTracker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.ParseException
import java.text.ParsePosition
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.barryburgle.gameapp.model.date.Date as GameDate

private data class LegacyRecordingEntry(
    val timestampMillis: Long,
    val path: String,
    val fromFileName: Boolean = false,
    val fromMetadata: Boolean = false,
    val unreadable: Boolean = false,
    val rawDate: String? = null
)

private data class LegacyRecordingsCache(
    val folder: String?,
    val recordingsByEvent: Map<String, List<String>>
)

data class LegacyCacheDiagnostics(
    val totalFiles: Int,
    val filesWithFileNameDate: Int,
    val filesWithMetadataDate: Int,
    val filesWithFallbackDate: Int,
    val filesUnreadable: Int,
    // Files sharing the exact same timestamp with at least one other file.
    val duplicateTimestamps: Int,
    // Minutes containing 3+ recordings: a strong hint that the dates are copy times, not real ones.
    val crowdedMinutes: Int,
    val matchedRecordings: Int,
    val matchedEvents: Int,
    val totalEvents: Int,
    // A few raw METADATA_KEY_DATE values, useful to spot an unexpected format.
    val sampleRawDates: List<String>,
    // A few file names whose date was read from the name itself.
    val sampleFileNames: List<String>
)

data class EventWindowSpec(
    val key: String,
    val startHour: String,
    val endHour: String
)

data class PlaybackEffectsConfig(
    val noiseSuppressionEnabled: Boolean = false,
    val noiseSuppressionPercent: Int = AudioPlaybackEffectPercent.getDefault(),
    val audioCompressionEnabled: Boolean = false,
    val audioCompressionPercent: Int = AudioPlaybackEffectPercent.getDefault()
)

class RecordingService : Service() {

    companion object {
        const val EXTRA_SESSION_ID = "EXTRA_SESSION_ID"
        const val EXTRA_FILE_PATH = "EXTRA_FILE_PATH"
        const val EXTRA_POSITION_MS = "EXTRA_POSITION_MS"
        const val EXTRA_FOLDER = "EXTRA_FOLDER"
        const val EXTRA_BIT_RATE = "EXTRA_BIT_RATE"
        const val EXTRA_SAMPLE_RATE = "EXTRA_SAMPLE_RATE"
        const val PROGRESS_TICK_MS = 250L
        const val RECORDING_FILE_NAME = "dg"
        const val RECORDING_FILE_EXTENSION = ".m4a"
        const val NOTIFICATION_ID = 101
        private const val LEGACY_CACHE_FILE_NAME = "legacy_recordings_cache.tsv"
        private const val LEGACY_CACHE_VERSION = 1
        private val SUPPORTED_AUDIO_EXTENSIONS = setOf(".m4a", ".mp3", ".wav")
        private val METADATA_DATE_PATTERNS = listOf(
            "yyyyMMdd'T'HHmmss.SSS'Z'",
            "yyyyMMdd'T'HHmmss'Z'",
            "yyyyMMdd'T'HHmmss.SSSZ",
            "yyyyMMdd'T'HHmmssZ",
            "yyyyMMdd'T'HHmmss.SSSXXX",
            "yyyyMMdd'T'HHmmssXXX",
            "yyyyMMddHHmmss",
            "yyyyMMddHHmmss.SSS",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSSZ",
            "yyyy-MM-dd'T'HH:mm:ssZ",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm:ss.SSS",
            "yyyy-MM-dd HH:mm:ss.SSSZ",
            // Some mp4 tools (and old Android recorders) write the QuickTime style date.
            "yyyy:MM:dd HH:mm:ss",
            "yyyy:MM:dd HH:mm:ss.SSS",
            // java.util.Date.toString(), used by a few metadata writers.
            "EEE MMM dd HH:mm:ss zzz yyyy",
            "EEE MMM dd HH:mm:ss zzz yyyy.SSS",
            "yyyy/MM/dd HH:mm:ss",
            "dd/MM/yyyy HH:mm:ss"
        )

        // Memo/recorder apps on some phones name the files after the recording moment, without a
        // year: "Aug 7. 12.12 PM something", "Feb 1, 11.15 AM something". Only the very beginning
        // of the name is parsed, anything after the time is ignored.
        private val FILE_NAME_DATE_REGEX = Regex(
            "^([A-Za-z]{3,9})\\.?\\s+(\\d{1,2})(?:,?\\s*(\\d{4}))?[,.]?\\s*(\\d{1,2})[.:](\\d{2})\\s*([AaPp])\\.?\\s*[Mm]"
        )
        private val FILE_NAME_MONTHS: Map<String, Int> =
            java.time.Month.values().flatMap { month ->
                listOf(
                    month.name.take(3).lowercase(Locale.US) to month.value,
                    month.name.lowercase(Locale.US) to month.value
                )
            }.toMap() + ("sept" to 9)

        // The cache is rebuilt only when the user picks a legacy folder. Keeping the parsed event
        // map in memory makes every visible event card lookup a single map access.
        @Volatile
        private var legacyRecordingsCache: LegacyRecordingsCache? = null

        @Volatile
        private var legacyRecordingsCacheStamp: Long = -1L

        private val _state = MutableStateFlow(RecordingState())
        val state = _state.asStateFlow() // non-mutable public state flow

        // deliberately not part of RecordingState: this ticks ~4x/second and RecordingState is
        // merged into InputState, which would recompose the whole Game tab at that rate
        private val _playbackProgress = MutableStateFlow(PlaybackProgress())
        val playbackProgress = _playbackProgress.asStateFlow()

        // the recordings list is re-scanned on every recorder state change: this is the second
        // trigger, for when the folder changes without a state transition (i.e. a delete)
        // check _recordings in InputViewModel
        private val _recordingsVersion = MutableStateFlow(0)
        val recordingsVersion = _recordingsVersion.asStateFlow()

        // delete a recording with fileName in folder
        // call from a background dispatcher: it touches the filesystem (viewModelScope.launch(Dispatchers.IO))
        fun deleteRecording(filePath: String) {
            File(filePath).delete()
            _recordingsVersion.update { it + 1 } // trigger _recordings update InputViewModel
        }

        // delete recordings that belong to a sessionId
        // also call from a background dispatcher
        fun deleteRecordingsOf(folder: String, sessionId: Long) {
            val owned = recordingsOf(sessionId, listRecordings(folder))
            owned.forEach { fileName -> File(recordingsFolder(folder), fileName).delete() }
            if (owned.isNotEmpty()) _recordingsVersion.update { it + 1 }
        }

        // delete all recording files in the recordings folder
        // also call from a background dispatcher
        fun deleteAllRecordings(folder: String) {
            val owned = listRecordings(folder).filter { isAppRecording(it) }
            owned.forEach { fileName -> File(recordingsFolder(folder), fileName).delete() }
            if (owned.isNotEmpty()) _recordingsVersion.update { it + 1 }
        }

        // TODO: this only works because the app holds MANAGE_EXTERNAL_STORAGE - access to the whole
        //  device. Instead, the user should pick one folder and the app gets a persistable
        //  content:// tree for it and nothing else.
        //  That is an app-wide change (CSV export and backup have the same dependency)
        fun recordingsFolder(folder: String): File = File(
            Environment.getExternalStorageDirectory(),
            folder.ifBlank { SettingDao.DEFAULT_RECORDINGS_FOLDER }
        )

        // lists every recording of every session: session cards filter by their own dg<id>_ prefix.
        // descending so each card lists newest first
        fun listRecordings(folder: String): List<String> = recordingsFolder(folder).listFiles()
            ?.filter { it.name.endsWith(RECORDING_FILE_EXTENSION) }?.map { it.name }
            ?.sortedDescending() ?: emptyList()

        fun legacyRecordingsCacheFile(context: Context): File =
            File(context.filesDir, LEGACY_CACHE_FILE_NAME)

        fun countLegacyRecordings(context: Context, folder: String): Int {
            val directory = resolveLegacyRecordingsFolder(context, folder)
            if (!directory.isDirectory) return 0
            return directory.listFiles()
                ?.count { it.isFile && isSupportedAudioFile(it) }
                ?: 0
        }

        /**
         * Every legacy recording file available for Listen back: cached event associations first
         * (so cards can open the same event review key), then any remaining supported audio files
         * in the legacy folder without an association. Duplicate paths are returned once.
         */
        fun listLegacyRecordings(context: Context, folder: String): List<LegacyRecordingLink> {
            val seenPaths = HashSet<String>()
            val result = ArrayList<LegacyRecordingLink>()
            val cache = loadLegacyRecordingsCache(context)
            if (cache != null && (cache.folder == null || cache.folder == folder)) {
                cache.recordingsByEvent.forEach { (eventKey, paths) ->
                    paths.forEach { path ->
                        val file = File(path)
                        if (file.exists() && seenPaths.add(file.absolutePath)) {
                            result.add(LegacyRecordingLink(file.absolutePath, eventKey))
                        }
                    }
                }
            }
            val directory = resolveLegacyRecordingsFolder(context, folder)
            if (directory.isDirectory) {
                directory.listFiles()
                    ?.filter { it.isFile && isSupportedAudioFile(it) }
                    ?.sortedByDescending { it.name }
                    ?.forEach { file ->
                        if (seenPaths.add(file.absolutePath)) {
                            result.add(LegacyRecordingLink(file.absolutePath, null))
                        }
                    }
            }
            return result
        }

        /**
         * Reads every supported audio file in [folder], extracts METADATA_KEY_DATE, associates the
         * files with every persisted session/set/date using the same ±10 minutes window used by the
         * previous lookup, and writes an `<event key>\t<absolute path>` cache file under the app's
         * private folder.
         *
         * The resulting map key is `session_<id>`, `set_<id>`, or `date_<id>`. Every event is
         * written even when it has no matching recording.
         * [onProgress] receives (processed, total, cached).
         */
        suspend fun generateLegacyRecordingsCache(
            context: Context,
            folder: String,
            sessions: List<AbstractSession> = emptyList(),
            sets: List<SingleSet> = emptyList(),
            dates: List<GameDate> = emptyList(),
            onProgress: (processed: Int, total: Int, cached: Int) -> Unit = { _, _, _ -> },
            onDiagnostics: (LegacyCacheDiagnostics) -> Unit = {}
        ): Int = withContext(Dispatchers.IO) {
            val directory = resolveLegacyRecordingsFolder(context, folder)
            val files = if (directory.isDirectory) {
                directory.listFiles()
                    ?.filter { it.isFile && isSupportedAudioFile(it) }
                    ?.sortedBy { it.name }
                    ?: emptyList()
            } else {
                emptyList()
            }

            // The event map is built first: the same ±10 minutes windows are also needed to guess
            // the missing year of file names such as "Aug 7. 12.12 PM ...".
            val recordingsByEvent = LinkedHashMap<String, MutableList<String>>()
            val eventWindows = ArrayList<EventWindowSpec>()
            sessions.forEach { session ->
                val key = legacyEventKey(AbstractSession::class.java.simpleName, session.id)
                    ?: return@forEach
                recordingsByEvent.getOrPut(key) { mutableListOf() }
                eventWindows.add(
                    EventWindowSpec(
                        key = key,
                        startHour = session.startHour,
                        endHour = session.endHour
                    )
                )
            }
            sets.forEach { set ->
                val key = legacyEventKey(SingleSet::class.java.simpleName, set.id)
                    ?: return@forEach
                recordingsByEvent.getOrPut(key) { mutableListOf() }
                eventWindows.add(
                    EventWindowSpec(
                        key = key,
                        startHour = set.startHour,
                        endHour = set.endHour
                    )
                )
            }
            dates.forEach { date ->
                val key = legacyEventKey(GameDate::class.java.simpleName, date.id)
                    ?: return@forEach
                recordingsByEvent.getOrPut(key) { mutableListOf() }
                eventWindows.add(
                    EventWindowSpec(
                        key = key,
                        startHour = date.startHour,
                        endHour = date.endHour
                    )
                )
            }
            val mergedWindows = mergeWindows(
                eventWindows.mapNotNull { spec -> eventWindowOf(spec) }
            )

            val total = files.size
            val recordings = ArrayList<LegacyRecordingEntry>(total)
            var filesWithFileNameDate = 0
            var filesWithMetadataDate = 0
            var filesUnreadable = 0
            val sampleRawDates = LinkedHashSet<String>()
            val sampleFileNames = LinkedHashSet<String>()
            onProgress(0, total, 0)

            files.forEachIndexed { index, file ->
                val entry = legacyEntryOf(file, mergedWindows)
                when {
                    entry.fromFileName -> {
                        filesWithFileNameDate++
                        if (sampleFileNames.size < 3) sampleFileNames.add(file.name)
                    }

                    entry.fromMetadata -> {
                        filesWithMetadataDate++
                        entry.rawDate?.let { raw ->
                            if (sampleRawDates.size < 3) sampleRawDates.add(raw)
                        }
                    }
                }
                if (entry.unreadable) filesUnreadable++
                recordings.add(entry)
                onProgress(index + 1, total, recordings.size)
            }

            // The association still uses the timestamp window: a recording can legitimately
            // belong to a set, its parent session, or a nearby date.
            recordings.sortWith(compareBy({ it.timestampMillis }, { it.path }))

            eventWindows.forEach { spec ->
                val window = eventWindowOf(spec) ?: return@forEach
                recordingsByEvent.getValue(spec.key).addAll(
                    recordingsInWindow(recordings, window[0], window[1])
                )
            }

            val cacheFile = legacyRecordingsCacheFile(context)
            cacheFile.parentFile?.mkdirs()
            val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
            tempFile.bufferedWriter().use { writer ->
                writer.append("#version\t").append(LEGACY_CACHE_VERSION.toString()).append('\n')
                writer.append("#folder\t").append(folder).append('\n')
                recordingsByEvent.forEach { (key, paths) ->
                    if (paths.isEmpty()) {
                        // Keep every event in the map, even when it has no legacy recording yet.
                        writer.append(key).append('\t').append('\n')
                    } else {
                        paths.forEach { path ->
                            writer.append(key).append('\t').append(path).append('\n')
                        }
                    }
                }
            }
            if (cacheFile.exists()) cacheFile.delete()
            if (!tempFile.renameTo(cacheFile)) {
                tempFile.copyTo(cacheFile, overwrite = true)
                tempFile.delete()
            }

            val cachedRecordingPaths = recordingsByEvent.values.flatten().toSet().size
            onProgress(total, total, cachedRecordingPaths)

            onDiagnostics(
                LegacyCacheDiagnostics(
                    totalFiles = total,
                    filesWithFileNameDate = filesWithFileNameDate,
                    filesWithMetadataDate = filesWithMetadataDate,
                    filesWithFallbackDate = total - filesWithFileNameDate - filesWithMetadataDate,
                    filesUnreadable = filesUnreadable,
                    duplicateTimestamps = recordings
                        .groupBy { it.timestampMillis }
                        .values
                        .filter { it.size > 1 }
                        .sumOf { it.size },
                    crowdedMinutes = recordings
                        .groupBy { it.timestampMillis / 60_000L }
                        .count { it.value.size >= 3 },
                    matchedRecordings = cachedRecordingPaths,
                    matchedEvents = recordingsByEvent.count { (_, paths) -> paths.isNotEmpty() },
                    totalEvents = recordingsByEvent.size,
                    sampleRawDates = sampleRawDates.toList(),
                    sampleFileNames = sampleFileNames.toList()
                )
            )

            val snapshot = recordingsByEvent.mapValues { (_, paths) -> paths.toList() }
            legacyRecordingsCache = LegacyRecordingsCache(folder, snapshot)
            legacyRecordingsCacheStamp = cacheStamp(cacheFile)
            _recordingsVersion.update { it + 1 }
            recordings.size
        }

        /**
         * Looks up the already-built per-event map. When the cache is missing, built for another
         * folder, or from an older version, falls back to scanning the folder with the same
         * ±10 minutes window.
         */
        fun findLegacyRecordingsForEvent(
            context: Context,
            folder: String,
            eventKey: String?,
            startHour: String
        ): List<String> {
            val cache = loadLegacyRecordingsCache(context)
            if (cache != null && (cache.folder == null || cache.folder == folder)) {
                if (eventKey == null) return emptyList()

                val cached = cache.recordingsByEvent[eventKey]
                if (cached != null) {
                    // Files can be deleted after the cache was built; don't offer a missing one.
                    return cached.filter { File(it).exists() }
                }

                // A key that is not in the snapshot belongs to an event created after the cache
                // was built. Run the window scan once and memoize it in memory so scrolling back
                // to that card is a map hit again.
                val eventStart = parseEventStart(startHour) ?: return emptyList()
                val scanned = scanLegacyRecordingsInWindow(
                    context,
                    folder,
                    eventStart.minusMinutes(10).toInstant().toEpochMilli(),
                    eventStart.plusMinutes(10).toInstant().toEpochMilli()
                )
                rememberEventRecordings(folder, eventKey, scanned)
                return scanned
            }

            val eventStart = parseEventStart(startHour) ?: return emptyList()
            return scanLegacyRecordingsInWindow(
                context,
                folder,
                eventStart.minusMinutes(10).toInstant().toEpochMilli(),
                eventStart.plusMinutes(10).toInstant().toEpochMilli()
            )
        }

        /**
         * Number of events that the last scan associated at least one legacy recording with.
         * Reads the cache only: no scan and no binary search. Returns null when there is no cache
         * for [folder] (never scanned, or scanned another folder).
         */
        fun countLegacyEventsWithRecordings(context: Context, folder: String): Int? {
            val cache = loadLegacyRecordingsCache(context) ?: return null
            if (cache.folder != null && cache.folder != folder) return null
            return cache.recordingsByEvent.count { (_, paths) -> paths.isNotEmpty() }
        }

        @Synchronized
        private fun rememberEventRecordings(
            folder: String,
            eventKey: String,
            paths: List<String>
        ) {
            val current = legacyRecordingsCache ?: return
            if (current.folder != null && current.folder != folder) return
            val updated = LinkedHashMap(current.recordingsByEvent)
            updated[eventKey] = paths
            legacyRecordingsCache = current.copy(recordingsByEvent = updated)
        }

        /**
         * Builds the stable cache key for an event: `session_<id>`, `set_<id>`, or `date_<id>`.
         * The class type is the same one stored in SortableGameEvent.classType.
         */
        fun legacyEventKey(classType: String, eventId: Long?): String? {
            if (eventId == null) return null
            val prefix = when (classType) {
                AbstractSession::class.java.simpleName -> "session"
                SingleSet::class.java.simpleName -> "set"
                GameDate::class.java.simpleName -> "date"
                else -> return null
            }
            return "${prefix}_$eventId"
        }

        private fun parseEventStart(startHour: String): OffsetDateTime? {
            val trimmed = startHour.trim()
            if (trimmed.isEmpty()) return null

            val parsed = try {
                OffsetDateTime.parse(trimmed, FormatService.SAVE_TIME_FORMATTER)
            } catch (_: Exception) {
                try {
                    OffsetDateTime.parse(trimmed)
                } catch (_: Exception) {
                    try {
                        LocalDateTime.parse(trimmed).atOffset(ZoneOffset.UTC)
                    } catch (e: Exception) {
                        Log.e("RecordingService", "Invalid event start time: $startHour", e)
                        return null
                    }
                }
            }
            return parsed.toLocalDateTime().atZone(ZoneId.systemDefault()).toOffsetDateTime()
        }

        /**
         * Binary-searches the timestamp-sorted recordings for one event window. Only used while
         * building the map, never while scrolling the Input screen.
         */
        private fun recordingsInWindow(
            recordings: List<LegacyRecordingEntry>,
            windowStartMillis: Long,
            windowEndMillis: Long
        ): List<String> {
            var low = 0
            var high = recordings.size
            while (low < high) {
                val mid = (low + high) ushr 1
                if (recordings[mid].timestampMillis < windowStartMillis) {
                    low = mid + 1
                } else {
                    high = mid
                }
            }
            val firstIndex = low

            low = firstIndex
            high = recordings.size
            while (low < high) {
                val mid = (low + high) ushr 1
                if (recordings[mid].timestampMillis <= windowEndMillis) {
                    low = mid + 1
                } else {
                    high = mid
                }
            }
            val lastExclusive = low
            if (firstIndex >= lastExclusive) return emptyList()

            // Newest first, matching the ordering used by the event cards.
            val matches = ArrayList<String>(lastExclusive - firstIndex)
            for (index in lastExclusive - 1 downTo firstIndex) {
                matches.add(recordings[index].path)
            }
            return matches
        }

        private fun scanLegacyRecordingsInWindow(
            context: Context,
            folder: String,
            windowStartMillis: Long,
            windowEndMillis: Long
        ): List<String> {
            val directory = resolveLegacyRecordingsFolder(context, folder)
            if (!directory.isDirectory) return emptyList()

            return directory.listFiles()
                ?.filter { it.isFile && isSupportedAudioFile(it) }
                ?.mapNotNull { file ->
                    val timestamp = legacyEntryOf(
                        file,
                        listOf(longArrayOf(windowStartMillis, windowEndMillis))
                    ).timestampMillis
                    if (timestamp in windowStartMillis..windowEndMillis) {
                        file.absolutePath
                    } else {
                        null
                    }
                }
                ?.sortedDescending()
                ?: emptyList()
        }

        private fun eventWindowOf(spec: EventWindowSpec): LongArray? {
            val eventStart = parseEventStart(spec.startHour) ?: return null
            val eventEnd = parseEventStart(spec.endHour) ?: return null
            return longArrayOf(
                eventStart.minusMinutes(10).toInstant().toEpochMilli(),
                eventEnd.plusMinutes(10).toInstant().toEpochMilli()
            )
        }

        private fun mergeWindows(windows: List<LongArray>): List<LongArray> {
            if (windows.isEmpty()) return emptyList()
            val sorted = windows.sortedBy { it[0] }
            val merged = ArrayList<LongArray>(sorted.size)
            var currentStart = sorted.first()[0]
            var currentEnd = sorted.first()[1]
            for (index in 1 until sorted.size) {
                val (start, end) = sorted[index]
                if (start <= currentEnd) {
                    if (end > currentEnd) currentEnd = end
                } else {
                    merged.add(longArrayOf(currentStart, currentEnd))
                    currentStart = start
                    currentEnd = end
                }
            }
            merged.add(longArrayOf(currentStart, currentEnd))
            return merged
        }

        private fun isInAnyWindow(mergedWindows: List<LongArray>, timestamp: Long): Boolean {
            var low = 0
            var high = mergedWindows.size - 1
            var candidate = -1
            while (low <= high) {
                val mid = (low + high) ushr 1
                if (mergedWindows[mid][0] <= timestamp) {
                    candidate = mid
                    low = mid + 1
                } else {
                    high = mid - 1
                }
            }
            return candidate >= 0 && timestamp <= mergedWindows[candidate][1]
        }

        private fun loadLegacyRecordingsCache(context: Context): LegacyRecordingsCache? {
            val cacheFile = legacyRecordingsCacheFile(context)
            if (!cacheFile.exists()) return null

            val stamp = cacheStamp(cacheFile)
            legacyRecordingsCache?.let { cached ->
                if (stamp == legacyRecordingsCacheStamp) return cached
            }

            var cachedVersion: Int? = null
            var cachedFolder: String? = null
            val recordingsByEvent = LinkedHashMap<String, MutableList<String>>()
            try {
                cacheFile.bufferedReader().use { reader ->
                    reader.forEachLine { line ->
                        when {
                            line.startsWith("#version\t") -> {
                                cachedVersion = line.removePrefix("#version\t").toIntOrNull()
                            }

                            line.startsWith("#folder\t") -> {
                                cachedFolder = line.removePrefix("#folder\t")
                            }

                            line.isBlank() || line.startsWith("#") -> Unit
                            else -> {
                                val tab = line.indexOf('\t')
                                if (tab > 0) {
                                    val key = line.substring(0, tab)
                                    val path = line.substring(tab + 1)
                                    if (key.isNotBlank()) {
                                        val paths = recordingsByEvent.getOrPut(key) {
                                            mutableListOf()
                                        }
                                        if (path.isNotBlank()) paths.add(path)
                                    }
                                } else if (line.isNotBlank()) {
                                    // An event that currently has no legacy recording.
                                    recordingsByEvent.getOrPut(line) { mutableListOf() }
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e("RecordingService", "Failed to read legacy recordings cache", e)
                return null
            }

            // A cache written by an older version uses a different format. Ignore it and let the
            // caller use the filesystem fallback until the folder is picked again and rebuilt.
            if (cachedVersion != LEGACY_CACHE_VERSION) return null

            val snapshot = recordingsByEvent.mapValues { (_, paths) -> paths.toList() }
            return LegacyRecordingsCache(cachedFolder, snapshot).also { cache ->
                legacyRecordingsCache = cache
                legacyRecordingsCacheStamp = stamp
            }
        }

        private fun cacheStamp(cacheFile: File): Long =
            cacheFile.lastModified() * 31L + cacheFile.length()

        private fun resolveLegacyRecordingsFolder(context: Context, folder: String): File {
            val path = folder.trim()
            if (path.isEmpty()) return recordingsFolder(path)

            val explicit = File(path)
            if (explicit.isAbsolute) return explicit

            val volumeName = path.substringBefore("/")
            val relativePath = path.substringAfter("/", missingDelimiterValue = "")
            if (relativePath.isNotEmpty()) {
                val volume = context.getSystemService(StorageManager::class.java)
                    ?.storageVolumes
                    ?.firstOrNull {
                        it.getDescription(context).equals(volumeName, ignoreCase = true)
                    }
                val uuid = volume?.uuid
                if (!uuid.isNullOrBlank()) {
                    return File("/storage/$uuid", relativePath)
                }
            }

            return recordingsFolder(path)
        }

        private fun isSupportedAudioFile(file: File): Boolean =
            ".${file.extension.lowercase(Locale.US)}" in SUPPORTED_AUDIO_EXTENSIONS

        // return list of recordings for a session
        fun recordingsOf(sessionId: Long?, recordings: List<String>): List<String> =
            recordings.filter {
                // the trailing underscore is what keeps session 1 from matching session 11 files
                it.startsWith("$RECORDING_FILE_NAME${sessionId}_")
            }

        /**
         * Session ids that own at least one recording, extracted from the file names
         * (`dg<sessionId>_yyyyMMdd_HHmmss.m4a`). One pass over the folder listing.
         */
        fun recordedSessionIds(recordings: List<String>): Set<Long> =
            recordings.mapNotNullTo(HashSet()) { fileName ->
                if (!fileName.startsWith(RECORDING_FILE_NAME)) return@mapNotNullTo null
                fileName.drop(RECORDING_FILE_NAME.length).substringBefore('_').toLongOrNull()
            }

        /**
         * Event keys (`session_<id>`, `set_<id>`, `date_<id>`) that the last scan associated at
         * least one legacy recording with. Reads the cache only: no scan, no binary search.
         * Returns an empty set when no cache exists for [folder].
         */
        fun legacyEventKeysWithRecordings(context: Context, folder: String): Set<String> {
            val cache = loadLegacyRecordingsCache(context) ?: return emptySet()
            if (cache.folder != null && cache.folder != folder) return emptySet()
            return cache.recordingsByEvent.filterValues { it.isNotEmpty() }.keys
        }

        // get the duration of a recording file
        // MediaPlayer only knows the duration of the file it has loaded. This function is used to
        // get the duration of a file that isn't playing.
        // it opens the file, so call it from a background dispatcher
        fun durationOf(filePath: String): Int {
            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(File(filePath).absolutePath)
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toIntOrNull() ?: 0
            } catch (e: Exception) {
                Log.e("RecordingService", e.message, e)
                0
            } finally {
                retriever.release()
            }
        }

        fun formatDurationMsToMinutesSecs(ms: Int): String {
            val totalSeconds = ms / 1000
            val minutes = totalSeconds / 60
            val seconds = totalSeconds % 60
            return String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)
        }

        /**
         * Extracts the date/time when the media file was created.
         * Returns the timestamp in milliseconds, or 0 if unavailable.
         */
        fun dateWrittenOf(filePath: String): Long {
            val file = File(filePath)
            if (!file.exists()) return 0L
            return legacyEntryOf(file).timestampMillis
        }

        /**
         * Same as [dateWrittenOf] but returns 0 when the file is missing or its metadata could
         * not be read, so callers can fall back to a stored event/recording date.
         */
        fun readableDateWrittenOf(filePath: String): Long {
            val file = File(filePath)
            if (!file.exists()) return 0L
            val entry = legacyEntryOf(file)
            return if (entry.unreadable) 0L else entry.timestampMillis
        }

        /**
         * Reads one recording and records where its timestamp came from, so the scan can report
         * how many files really had a usable date inside their metadata.
         *
         * Order of preference: date in the file name (a memo recorder writes the real recording
         * moment there), then METADATA_KEY_DATE, then the file modification date.
         * [mergedWindows], when provided, is used to pick the missing year of a name such as
         * "Aug 7. 12.12 PM".
         */
        private fun legacyEntryOf(
            file: File,
            mergedWindows: List<LongArray>? = null
        ): LegacyRecordingEntry {
            val fileNameDate = parseFileNameDate(file.name)
            if (fileNameDate != null) {
                val preferredYear = preferredYearOf(fileNameDate, file.lastModified())
                val timestamp = resolveFileNameTimestamp(fileNameDate, preferredYear, mergedWindows)
                if (timestamp != null) {
                    return LegacyRecordingEntry(
                        timestampMillis = timestamp,
                        path = file.absolutePath,
                        fromFileName = true,
                        rawDate = file.name
                    )
                }
            }

            val retriever = MediaMetadataRetriever()
            return try {
                retriever.setDataSource(file.absolutePath)
                val rawDate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DATE)
                val parsed = rawDate?.let { parseMetadataDate(it) }
                if (parsed != null) {
                    LegacyRecordingEntry(
                        timestampMillis = parsed,
                        path = file.absolutePath,
                        fromMetadata = true,
                        rawDate = rawDate?.trim()?.takeIf { it.isNotEmpty() }
                    )
                } else {
                    LegacyRecordingEntry(
                        timestampMillis = file.lastModified(),
                        path = file.absolutePath,
                        rawDate = rawDate?.trim()?.takeIf { it.isNotEmpty() }
                    )
                }
            } catch (e: Exception) {
                Log.e("RecordingService", "Failed to extract date from ${file.absolutePath}", e)
                LegacyRecordingEntry(
                    timestampMillis = file.lastModified(),
                    path = file.absolutePath,
                    unreadable = true
                )
            } finally {
                retriever.release()
            }
        }

        private data class FileNameDate(
            val month: Int,
            val day: Int,
            val hour: Int,
            val minute: Int,
            val year: Int?
        )

        /**
         * Parses the leading "Aug 7. 12.12 PM" / "Feb 1, 11.15 AM" part of a file name. Anything
         * written after the time is ignored; a year is used only when the name actually has one.
         */
        private fun parseFileNameDate(fileName: String): FileNameDate? {
            val match = FILE_NAME_DATE_REGEX.find(fileName) ?: return null
            val month = FILE_NAME_MONTHS[match.groupValues[1].lowercase(Locale.US)] ?: return null
            val day = match.groupValues[2].toIntOrNull() ?: return null
            val explicitYear = match.groupValues[3].toIntOrNull()?.takeIf { it in 1970..2100 }
            val rawHour = match.groupValues[4].toIntOrNull() ?: return null
            val minute = match.groupValues[5].toIntOrNull() ?: return null
            if (day !in 1..31 || rawHour !in 1..12 || minute !in 0..59) return null

            val pm = match.groupValues[6].equals("p", ignoreCase = true)
            val hour = when {
                rawHour == 12 -> if (pm) 12 else 0
                pm -> rawHour + 12
                else -> rawHour
            }
            return FileNameDate(month, day, hour, minute, explicitYear)
        }

        /**
         * First guess for a name without a year: the year of the file modification date, moved to
         * the previous year when that would place the memo in the future (e.g. a memo recorded on
         * Dec 31 and copied on Jan 2).
         */
        private fun preferredYearOf(date: FileNameDate, modifiedMillis: Long): Int {
            val modifiedDate = Instant.ofEpochMilli(modifiedMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
            val sameYear = try {
                LocalDate.of(modifiedDate.year, date.month, date.day)
            } catch (_: Exception) {
                return modifiedDate.year
            }
            return if (sameYear.isAfter(modifiedDate.plusDays(1))) {
                modifiedDate.year - 1
            } else {
                modifiedDate.year
            }
        }

        /**
         * Turns the name date into a timestamp. Without a year in the name, the year that makes the
         * memo fall inside one of the event windows is preferred (closest to the file year first);
         * if no year fits, the first guess is kept.
         */
        private fun resolveFileNameTimestamp(
            date: FileNameDate,
            preferredYear: Int,
            mergedWindows: List<LongArray>?
        ): Long? {
            date.year?.let { explicit -> return timestampOfNameDate(date, explicit) }

            val preferred = timestampOfNameDate(date, preferredYear)
            if (mergedWindows.isNullOrEmpty() || preferred == null) return preferred

            for (delta in 0..15) {
                val years = if (delta == 0) {
                    listOf(preferredYear)
                } else {
                    listOf(preferredYear - delta, preferredYear + delta)
                }
                for (year in years) {
                    val timestamp = timestampOfNameDate(date, year) ?: continue
                    if (isInAnyWindow(mergedWindows, timestamp)) return timestamp
                }
            }
            return preferred
        }

        private fun timestampOfNameDate(date: FileNameDate, year: Int): Long? = try {
            LocalDateTime.of(year, date.month, date.day, date.hour, date.minute)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        } catch (_: Exception) {
            null
        }

        private fun parseMetadataDate(value: String): Long? {
            val trimmed = value.trim()
            if (trimmed.isEmpty()) return null

            // Some writers store a raw epoch instead of a date string.
            if (trimmed.all { it.isDigit() }) {
                when (trimmed.length) {
                    10 -> return trimmed.toLongOrNull()?.times(1000L) // epoch seconds
                    13 -> return trimmed.toLongOrNull() // epoch milliseconds
                }
            }

            for (pattern in METADATA_DATE_PATTERNS) {
                try {
                    val format = SimpleDateFormat(pattern, Locale.US)
                    // Android's media scanner parses METADATA_KEY_DATE as UTC (the trailing "Z" is
                    // part of the format), so keep the same convention here.
                    format.timeZone = TimeZone.getDefault()
                    val position = ParsePosition(0)
                    val parsed = format.parse(trimmed, position)
                    if (parsed != null && position.index == trimmed.length) {
                        return parsed.time
                    }
                } catch (_: ParseException) {
                    // Try the next known metadata date format.
                }
            }
            return null
        }

        // move recordings from a folder to other
        // call from a background dispatcher
        fun moveRecordings(fromFolder: String, toFolder: String): Int {
            val source = recordingsFolder(fromFolder)
            val destination = recordingsFolder(toFolder)
            if (source.absolutePath == destination.absolutePath) {
                return 0
            }
            if (!destination.exists()) {
                destination.mkdirs()
            }
            var moved = 0
            listRecordings(fromFolder).filter { isAppRecording(it) }.forEach { fileName ->
                try {
                    Files.move(
                        File(source, fileName).toPath(),
                        File(destination, fileName).toPath(),
                        StandardCopyOption.REPLACE_EXISTING
                    )
                    moved++
                } catch (e: Exception) {
                    Log.e("RecordingService", e.message, e)
                }
            }
            _recordingsVersion.update { it + 1 }
            return moved
        }

        // check if file was generated by this app (contains dg<id>_ prefix)
        fun isAppRecording(fileName: String): Boolean =
            Regex("^$RECORDING_FILE_NAME\\d+_.*\\$RECORDING_FILE_EXTENSION$").matches(fileName)
    }

    private var recorder: MediaRecorder? = null
    private var player: ExoPlayer? = null
    private var noiseSuppressionProcessor: NoiseSuppressionAudioProcessor? = null
    private var audioCompressionProcessor: AudioCompressionAudioProcessor? = null
    private var lastPlaybackEffectsConfig = PlaybackEffectsConfig()
    private var isPlaybackForeground = false
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var progressJob: Job? = null
    private var playbackSettingsJob: Job? = null
    private var pendingSeekPositionMs: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            RecordingActionEnum.START_RECORDING.action -> startRecording(
                intent.getLongExtra(EXTRA_SESSION_ID, 0),
                intent.getStringExtra(EXTRA_FOLDER).orEmpty(),
                intent.getIntExtra(EXTRA_BIT_RATE, AudioRecordingQualityEnum.getDefault().bitrate),
                intent.getIntExtra(
                    EXTRA_SAMPLE_RATE,
                    AudioRecordingQualityEnum.getDefault().sampleRate
                ),
            )

            RecordingActionEnum.STOP_RECORDING.action -> stopRecording()
            RecordingActionEnum.DISCARD_RECORDING.action -> discardRecording(
                intent.getStringExtra(EXTRA_FOLDER).orEmpty()
            )

            RecordingActionEnum.START_PLAYBACK.action -> startPlayback(
                intent.getStringExtra(EXTRA_FILE_PATH)
            )

            RecordingActionEnum.PAUSE_PLAYBACK.action -> pausePlayback()
            RecordingActionEnum.STOP_PLAYBACK.action -> stopPlayback()
            RecordingActionEnum.SEEK_PLAYBACK.action -> seekPlayback(
                intent.getIntExtra(
                    EXTRA_POSITION_MS,
                    0
                )
            )

            RecordingActionEnum.REWIND_PLAYBACK.action -> seekPlaybackBy(-5000)
            RecordingActionEnum.FORWARD_PLAYBACK.action -> seekPlaybackBy(10000)
        }
        return START_NOT_STICKY
    }

    private fun startRecording(sessionId: Long, folder: String, bitRate: Int, sampleRate: Int) {
        // if already recording or paused, skip
        if (_state.value.state.isRecording()) {
            return
        }
        // Mute the radio immediately for the whole recording; it fades back in after stop.
        RadioService.setRecordingActive(true)
        // the mic must never start capturing over playing audio (not stopPlayback(): this service
        // is about to record, it must not stop itself)
        if (_state.value.state.isPlaying()) {
            releasePlayer()
            _state.value = RecordingState()
            isPlaybackForeground = false
        }
        // setup notification
        val notification = NotificationCompat.Builder(
            this, NotificationService.RECORDING_NOTIFICATION_CHANNEL_ID
        ).setSmallIcon(R.drawable.notification)
            .setContentTitle("Recording in progress")
            .setOngoing(true).setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW).build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        // create recordings directory if it doesn't exist yet and set audio config
        try {
            val recordingDir = recordingsFolder(folder)
            if (!recordingDir.exists()) {
                recordingDir.mkdirs()
            }
            val outputFile = File(
                recordingDir,
                RECORDING_FILE_NAME + sessionId + SimpleDateFormat("_yyyyMMdd_HHmmss'$RECORDING_FILE_EXTENSION'").format(
                    Date()
                )
            )
            recorder = (
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S)
                        MediaRecorder(this)
                    else
                    // TODO: will need to update this to the new constructor
                    // deprecated, but only option that exists on API 27–30 devices, our minSdk
                    // is 27 at the moment
                        @Suppress("DEPRECATION") MediaRecorder()).apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(bitRate)
                setAudioSamplingRate(sampleRate)
                setOutputFile(outputFile.absolutePath)
                prepare()
                start()
            }
            _state.value = RecordingState(RecordingStateEnum.RECORDING, outputFile.name)
        } catch (e: Exception) {
            Log.e("RecordingService", e.message, e)
            recorder?.release()
            recorder = null
            RadioService.setRecordingActive(false)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelfIfIdle()
        }
    }

    private fun stopRecording() {
        val wasRecording = _state.value.state.isRecording()
        try {
            recorder?.stop()
        } catch (e: RuntimeException) {
            // stop() right after start() captured no valid data
            Log.e("RecordingService", e.message, e)
        }
        recorder?.release()
        recorder = null
        if (wasRecording) {
            _state.value = RecordingState()
            RadioService.setRecordingActive(false)
        }
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelfIfIdle()
    }

    private fun discardRecording(folder: String) {
        val currentFilePath = _state.value.activeFilePath
        stopRecording()
        if (currentFilePath != null) {
            File(recordingsFolder(folder), currentFilePath).delete()
        } else {
            throw RuntimeException("Not active file to discard")
        }
    }

    @OptIn(UnstableApi::class)
    private fun startPlayback(filePath: String?) {
        // no playing back while the mic is capturing
        if (filePath == null || _state.value.state.isRecording()) {
            return
        }
        // same file paused: pick up where it was left
        if (_state.value.state == RecordingStateEnum.PLAYBACK_PAUSED && _state.value.activeFilePath == filePath) {
            player?.play()
            _state.value = RecordingState(RecordingStateEnum.PLAYING, filePath)
            startProgressTicker()
            showPlaybackForeground(filePath, isPlaying = true)
            return
        }
        // FIXED: legacy recordings could restart from the initial point when the timeline was
        // tapped. A repeated START_PLAYBACK for the file already playing fell through to
        // releasePlayer() below and rebuilt the player at position 0. Ignore the duplicate so the
        // active playback (and any seek already in flight) is never reset.
        if (_state.value.state == RecordingStateEnum.PLAYING && _state.value.activeFilePath == filePath) {
            return
        }
        releasePlayer()
        try {
            val speechActivityTracker = SpeechActivityTracker()
            val noiseProcessor = NoiseSuppressionAudioProcessor(speechActivityTracker).apply {
                updateConfig(
                    lastPlaybackEffectsConfig.noiseSuppressionEnabled,
                    lastPlaybackEffectsConfig.noiseSuppressionPercent
                )
            }
            val compressionProcessor = AudioCompressionAudioProcessor(speechActivityTracker).apply {
                updateConfig(
                    lastPlaybackEffectsConfig.audioCompressionEnabled,
                    lastPlaybackEffectsConfig.audioCompressionPercent
                )
            }
            noiseSuppressionProcessor = noiseProcessor
            audioCompressionProcessor = compressionProcessor

            // ExoPlayer decodes with the platform codecs and streams PCM through this chain.
            // The processors only transform the live output; the source file is read-only.
            val renderersFactory = object : DefaultRenderersFactory(this) {
                override fun buildAudioSink(
                    context: Context,
                    enableFloatOutput: Boolean,
                    enableAudioTrackPlaybackParams: Boolean
                ): AudioSink = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    // Normalize any decoder output (16-bit, 24-bit or float PCM) to 16-bit so
                    // both effects always run, then apply noise suppression before compression.
                    .setAudioProcessors(
                        arrayOf(
                            ToInt16PcmAudioProcessor(),
                            noiseProcessor,
                            compressionProcessor
                        )
                    )
                    .build()
            }
            // FIXED: legacy recordings can be MP3/WAV files without a seek table. With the default
            // extractors ExoPlayer treated those files as unseekable, so seekTo() resolved to
            // position 0 and tapping the timeline restarted the memo from the beginning. Enable
            // constant-bitrate and index seeking so legacy files are seekable too.
            val extractorsFactory = DefaultExtractorsFactory()
                .setConstantBitrateSeekingEnabled(true)
                .setConstantBitrateSeekingAlwaysEnabled(true)
                .setMp3ExtractorFlags(
                    Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING or
                        Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS or
                        Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING
                )
            val mediaSourceFactory = DefaultMediaSourceFactory(this, extractorsFactory)
            val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
                .setMediaSourceFactory(mediaSourceFactory)
                .build()
            exoPlayer.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        stopPlayback()
                    } else if (playbackState == Player.STATE_READY) {
                        // FIXED: a seek requested while a legacy file was still being prepared was
                        // lost when playback reached READY and started from 0. Apply the pending
                        // position once the player is actually ready to seek.
                        pendingSeekPositionMs?.let { pending ->
                            pendingSeekPositionMs = null
                            if (abs(exoPlayer.currentPosition - pending) > 1_000L) {
                                exoPlayer.seekTo(pending.toLong())
                            }
                        }
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    Log.e("RecordingService", "Playback error", error)
                    releasePlayer()
                    _state.value = RecordingState()
                    if (isPlaybackForeground) {
                        isPlaybackForeground = false
                        stopForeground(STOP_FOREGROUND_REMOVE)
                    }
                    stopSelfIfIdle()
                }
            })
            player = exoPlayer
            exoPlayer.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(filePath))))
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            _state.value = RecordingState(RecordingStateEnum.PLAYING, filePath)
            startProgressTicker()
            showPlaybackForeground(filePath, isPlaying = true)
            observePlaybackEffectsSettings()
        } catch (e: Exception) {
            Log.e("RecordingService", e.message, e)
            releasePlayer()
            _state.value = RecordingState()
            if (isPlaybackForeground) {
                isPlaybackForeground = false
                stopForeground(STOP_FOREGROUND_REMOVE)
            }
            stopSelfIfIdle()
        }
    }

    private fun observePlaybackEffectsSettings() {
        playbackSettingsJob?.cancel()
        val settingDao = DaygameAppDatabase.getInstance(this)?.settingDao ?: return
        playbackSettingsJob = serviceScope.launch {
            combine(
                settingDao.getNoiseSuppressionEnabled(),
                settingDao.getNoiseSuppressionPercent(),
                settingDao.getAudioCompressionEnabled(),
                settingDao.getAudioCompressionPercent()
            ) { noiseEnabled, noiseIntensity, compressionEnabled, compressionIntensity ->
                PlaybackEffectsConfig(
                    noiseSuppressionEnabled = noiseEnabled.toBoolean(),
                    noiseSuppressionPercent = AudioPlaybackEffectPercent.fromStored(
                        noiseIntensity
                    ),
                    audioCompressionEnabled = compressionEnabled.toBoolean(),
                    audioCompressionPercent = AudioPlaybackEffectPercent.fromStored(
                        compressionIntensity
                    )
                )
            }.collect { config ->
                lastPlaybackEffectsConfig = config
                noiseSuppressionProcessor?.updateConfig(
                    config.noiseSuppressionEnabled,
                    config.noiseSuppressionPercent
                )
                audioCompressionProcessor?.updateConfig(
                    config.audioCompressionEnabled,
                    config.audioCompressionPercent
                )
            }
        }
    }

    private fun pausePlayback() {
        if (_state.value.state == RecordingStateEnum.PLAYING) {
            player?.pause()
            _state.value = RecordingState(
                RecordingStateEnum.PLAYBACK_PAUSED,
                _state.value.activeFilePath
            )
            // stop ticking but publish where it stopped: the thumb stays there and stays draggable
            progressJob?.cancel()
            publishProgress()
            // The playback notification stays in the foreground while paused so the user can
            // resume from outside the app; it is removed only on stop/completion.
            _state.value.activeFilePath?.let { activePath ->
                showPlaybackForeground(activePath, isPlaying = false)
            }
        }
    }

    private fun seekPlayback(positionMs: Int) {
        if (!_state.value.state.isPlaying()) return
        val activePlayer = player ?: return
        val targetMs = positionMs.coerceAtLeast(0)
        val duration = activePlayer.duration
        val boundedMs = if (duration == C.TIME_UNSET || duration <= 0L) {
            targetMs
        } else {
            targetMs.coerceAtMost(duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
        }
        // FIXED: keeping a pending target for a player that is still preparing makes seeking work
        // for slow / legacy files, where an early tap used to be ignored or replayed from 0.
        if (activePlayer.playbackState != Player.STATE_READY) {
            pendingSeekPositionMs = boundedMs
        } else {
            pendingSeekPositionMs = null
        }
        activePlayer.seekTo(boundedMs.toLong())
        // publish right away so the thumb doesn't snap back before the next tick
        publishProgress()
    }

    private fun seekPlaybackBy(deltaMs: Int) {
        if (!_state.value.state.isPlaying()) return
        val activePlayer = player ?: return
        val duration = activePlayer.duration
        val upperBound = if (duration == C.TIME_UNSET || duration < 0L) 0L else duration
        val target = (activePlayer.currentPosition + deltaMs).coerceIn(0L, upperBound)
        activePlayer.seekTo(target)
        // publish right away so the thumb doesn't snap back before the next tick
        publishProgress()
    }

    private fun stopPlayback() {
        releasePlayer()
        if (_state.value.state.isPlaying()) {
            _state.value = RecordingState()
        }
        if (isPlaybackForeground) {
            isPlaybackForeground = false
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        stopSelfIfIdle()
    }

    private fun showPlaybackForeground(filePath: String, isPlaying: Boolean) {
        val notification = buildPlaybackNotification(filePath, isPlaying)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
        isPlaybackForeground = true
    }

    private fun buildPlaybackNotification(filePath: String, isPlaying: Boolean) =
        NotificationCompat.Builder(this, NotificationService.RECORDING_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.notification)
            .setContentTitle(if (isPlaying) "Recording playback" else "Recording paused")
            .setContentText(File(filePath).name)
            .setContentIntent(
                PendingIntent.getActivity(
                    this,
                    0,
                    Intent(this, MainActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    },
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(
                android.R.drawable.ic_media_rew,
                "Rewind 5 seconds",
                playbackActionPendingIntent(
                    requestCode = 1,
                    action = RecordingActionEnum.REWIND_PLAYBACK.action
                )
            )
            .addAction(
                if (isPlaying) android.R.drawable.ic_media_pause
                else android.R.drawable.ic_media_play,
                if (isPlaying) "Pause" else "Play",
                if (isPlaying) {
                    playbackActionPendingIntent(
                        requestCode = 2,
                        action = RecordingActionEnum.PAUSE_PLAYBACK.action
                    )
                } else {
                    playbackActionPendingIntent(
                        requestCode = 2,
                        action = RecordingActionEnum.START_PLAYBACK.action,
                        filePath = filePath
                    )
                }
            )
            .addAction(
                android.R.drawable.ic_media_ff,
                "Forward 10 seconds",
                playbackActionPendingIntent(
                    requestCode = 3,
                    action = RecordingActionEnum.FORWARD_PLAYBACK.action
                )
            )
            .build()

    private fun playbackActionPendingIntent(
        requestCode: Int,
        action: String,
        filePath: String? = null
    ): PendingIntent {
        val intent = Intent(this, RecordingService::class.java).apply {
            this.action = action
            if (filePath != null) {
                putExtra(EXTRA_FILE_PATH, filePath)
            }
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = serviceScope.launch {
            while (isActive) {
                publishProgress()
                delay(PROGRESS_TICK_MS)
            }
        }
    }

    private fun publishProgress() {
        val activePlayer = player ?: return
        val duration = activePlayer.duration
        val durationMs = if (duration == C.TIME_UNSET || duration < 0L) {
            0
        } else {
            duration.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        }
        val positionMs = activePlayer.currentPosition
            .coerceAtLeast(0L)
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        _playbackProgress.value = PlaybackProgress(positionMs, durationMs)
    }

    private fun releasePlayer() {
        progressJob?.cancel()
        playbackSettingsJob?.cancel()
        playbackSettingsJob = null
        pendingSeekPositionMs = null
        _playbackProgress.value = PlaybackProgress()
        player?.release()
        player = null
        noiseSuppressionProcessor = null
        audioCompressionProcessor = null
    }

    // recorder and player share this service: stopping one must not tear down the other
    private fun stopSelfIfIdle() {
        if (recorder == null && player == null) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        if (_state.value.state.isRecording()) {
            stopRecording()
        }
        releasePlayer()
        if (isPlaybackForeground) {
            isPlaybackForeground = false
            stopForeground(STOP_FOREGROUND_REMOVE)
        }
        _state.value = RecordingState()
        serviceScope.cancel()
        super.onDestroy()
    }
}
