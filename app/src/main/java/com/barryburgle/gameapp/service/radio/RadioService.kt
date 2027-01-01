package com.barryburgle.gameapp.service.radio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import android.util.Log
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.mp3.Mp3Extractor
import com.barryburgle.gameapp.MainActivity
import com.barryburgle.gameapp.R
import com.barryburgle.gameapp.dao.setting.SettingDao
import com.barryburgle.gameapp.model.radio.RadioItem
import com.barryburgle.gameapp.model.radio.RadioState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.PriorityQueue
import kotlin.math.abs
import kotlin.random.Random

/**
 * Simulated 24/7 radio station built from the user's own media folder.
 *
 * File metadata is scanned into a TSV cache under the app's private files directory (there is no
 * database support for this feature). Re-scanning the same folder keeps the `lastPlayedAtMillis`
 * timestamps of files that still exist, so the "don't repeat for a few days" rule survives app
 * restarts too.
 */
object RadioService {

    private const val TAG = "RadioService"
    private const val CACHE_FILE_NAME = "radio_cache.tsv"
    private const val CACHE_VERSION = 1
    private const val TICK_MS = 1_000L
    private const val RECORDING_REWIND_MS = 5_000L
    private const val MIN_REMAINING_MS = 3_000L
    private const val TUNING_NOISE_MS = 900L
    private const val RADIO_NOTIFICATION_CHANNEL_ID = "radio_playback"
    private const val RADIO_NOTIFICATION_ID = 7411

    /** How many days a selected item is kept out of the rotation before it becomes eligible again. */
    const val COOLDOWN_DAYS = 7

    // Only extensions handled by the Media3 1.3.1 extractors wired in ensurePlayer():
    // Mp3Extractor, Mp4Extractor/FragmentedMp4Extractor (mp4/m4a/mov/3gp brands),
    // WavExtractor, AdtsExtractor, OggExtractor (ogg/opus), FlacExtractor, AmrExtractor,
    // MatroskaExtractor (mkv/webm), AviExtractor and TsExtractor. WMA has no Media3 extractor.
    private val AUDIO_EXTENSIONS = setOf(
        ".mp3", ".m4a", ".wav", ".aac", ".ogg", ".opus", ".flac", ".amr"
    )
    private val VIDEO_EXTENSIONS = setOf(
        ".mp4", ".mkv", ".webm", ".mov", ".avi", ".3gp", ".m4v", ".ts"
    )
    private val SUPPORTED_EXTENSION_SET = AUDIO_EXTENSIONS + VIDEO_EXTENSIONS

    /** Extensions scanned by the radio, without the leading dot (for display in settings). */
    val SUPPORTED_EXTENSIONS: List<String> =
        SUPPORTED_EXTENSION_SET.map { it.removePrefix(".") }.sorted()

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val scanMutex = Mutex()
    private val cacheMutex = Mutex()

    private val _state = MutableStateFlow(RadioState())
    val state = _state.asStateFlow()

    private var appContext: Context? = null
    private var appliedFolder: String? = null
    private var stationJob: Job? = null

    private var player: ExoPlayer? = null
    private var vintageProcessor: VintageRadioAudioProcessor? = null
    private var loadedPath: String? = null
    private var pendingSeekMs: Long? = null
    private var tuneJob: Job? = null
    private var recordingPaused = false
    private var recordingPausedPositionMs = 0L
    private var notificationShown = false
    private var pendingRetuneNoise = false

    fun cacheFile(context: Context): File = File(context.filesDir, CACHE_FILE_NAME)

    /** Enables or fully disables Daygame Radio from settings. Disabled is the default. */
    fun setEnabled(context: Context, enabled: Boolean) {
        val app = context.applicationContext
        appContext = app
        if (!enabled) {
            stopListening()
            appliedFolder = null
            _state.update {
                it.copy(
                    isEnabled = false,
                    currentItem = null,
                    currentStartedAtMillis = 0L,
                    currentOffsetMs = 0L,
                    isTickerExpanded = false,
                    isListening = false
                )
            }
            updateStationTicker()
            return
        }
        _state.update { it.copy(isEnabled = true) }
        updateStationTicker()
    }

    /** When enabled, every newly selected item starts at 0:00 instead of a random offset. */
    fun setStartFromBeginning(enabled: Boolean) {
        if (_state.value.startFromBeginning == enabled) return
        _state.update { it.copy(startFromBeginning = enabled) }
        if (enabled) {
            val snapshot = _state.value
            if (snapshot.currentItem == null) return
            _state.update {
                it.copy(
                    currentStartedAtMillis = System.currentTimeMillis(),
                    currentOffsetMs = 0L
                )
            }
            if (_state.value.isListening) syncPlayerToLive()
        }
    }

    /**
     * Loads the cached scan for [folder] or scans it when no valid cache exists.
     * Called when the app opens and whenever the radio folder setting changes.
     */
    suspend fun requestFolder(context: Context, folder: String) {
        val app = context.applicationContext
        appContext = app
        val normalized = normalizeFolder(folder)
        if (appliedFolder == normalized && _state.value.folder == normalized &&
            !_state.value.isScanning
        ) {
            return
        }
        scanMutex.withLock {
            if (appliedFolder == normalized && _state.value.folder == normalized &&
                !_state.value.isScanning
            ) {
                return
            }
            _state.update { it.copy(folder = normalized) }
            val cached = withContext(Dispatchers.IO) { readCache(app, normalized) }
            if (cached != null) {
                applyPlaylist(normalized, cached)
            } else {
                scanFolderLocked(app, normalized)
            }
        }
    }

    /** Forcefully rescans [folder], preserving timestamps of still-existing files. */
    suspend fun rescanFolder(context: Context, folder: String) {
        val app = context.applicationContext
        appContext = app
        val normalized = normalizeFolder(folder)
        scanMutex.withLock {
            scanFolderLocked(app, normalized)
        }
    }

    /** Clears every played timestamp so the next picks start again from a blank rotation. */
    suspend fun resetListeningHistory(context: Context) {
        val app = context.applicationContext
        appContext = app
        val snapshot = _state.value
        val folder = normalizeFolder(snapshot.folder)
        cacheMutex.withLock {
            val source = snapshot.items.ifEmpty {
                withContext(Dispatchers.IO) { readCache(app, folder) }.orEmpty()
            }
            val cleared = source.map { it.copy(lastPlayedAtMillis = 0L) }
            val clearedCurrent = snapshot.currentItem?.let { current ->
                cleared.firstOrNull { it.path == current.path } ?: current.copy(lastPlayedAtMillis = 0L)
            }
            if (snapshot.items.isNotEmpty()) {
                _state.update { it.copy(items = cleared, currentItem = clearedCurrent) }
            }
            if (cleared.isNotEmpty()) {
                withContext(Dispatchers.IO) { writeCache(app, folder, cleared) }
            }
        }
    }

    private suspend fun scanFolderLocked(app: Context, folder: String) {
        _state.update {
            it.copy(isScanning = true, scanProcessed = 0, scanTotal = 0)
        }
        try {
            val items = withContext(Dispatchers.IO) {
                val previous = readCache(app, folder)
                val previousByPath = previous?.associateBy { it.path }.orEmpty()
                val directory = resolveRadioFolder(app, folder)
                val files = if (directory.isDirectory) {
                    directory.walkTopDown()
                        .filter { it.isFile && isSupportedMediaFile(it) }
                        .sortedBy { it.absolutePath }
                        .toList()
                } else {
                    emptyList()
                }
                _state.update { it.copy(scanTotal = files.size, scanProcessed = 0) }
                val scanned = ArrayList<RadioItem>(files.size)
                files.forEachIndexed { index, file ->
                    ensureActive()
                    val metadata = readMetadata(file)
                    if (metadata != null) {
                        scanned.add(
                            RadioItem(
                                path = file.absolutePath,
                                title = metadata.first,
                                durationMs = metadata.second,
                                lastPlayedAtMillis = previousByPath[file.absolutePath]
                                    ?.lastPlayedAtMillis ?: 0L
                            )
                        )
                    }
                    _state.update { it.copy(scanProcessed = index + 1) }
                }
                cacheMutex.withLock {
                    writeCache(app, folder, scanned)
                }
                scanned
            }
            applyPlaylist(folder, items)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Log.e(TAG, "Failed to scan radio folder $folder", e)
        } finally {
            _state.update { it.copy(isScanning = false) }
        }
    }

    private fun applyPlaylist(folder: String, items: List<RadioItem>) {
        val now = System.currentTimeMillis()
        val previous = _state.value
        val keepCurrent = previous.folder == folder &&
            previous.currentItem?.path != null &&
            items.any { it.path == previous.currentItem.path }
        appliedFolder = folder
        if (items.isEmpty()) {
            _state.update {
                it.copy(
                    folder = folder,
                    items = emptyList(),
                    currentItem = null,
                    currentStartedAtMillis = 0L,
                    currentOffsetMs = 0L,
                    isListening = false,
                    isTickerExpanded = false
                )
            }
            releasePlayer()
            updateStationTicker()
            return
        }
        _state.update { it.copy(folder = folder, items = items) }
        if (keepCurrent) {
            val current = _state.value.currentItem ?: return
            val refreshed = items.firstOrNull { it.path == current.path } ?: current
            _state.update { it.copy(currentItem = refreshed) }
            updateStationTicker()
            if (_state.value.isListening) {
                syncPlayerToLive()
            }
        } else {
            val wasPlayingCurrent = previous.isListening && previous.currentItem != null
            if (wasPlayingCurrent) {
                // Switching folder: the previous item is no longer part of the station.
                releasePlayer()
                _state.update { it.copy(isListening = false, isTickerExpanded = false) }
            }
            selectAndStartNext(now, excludePath = null)
            updateStationTicker()
            if (_state.value.isListening) {
                syncPlayerToLive()
            }
        }
    }

    private fun selectAndStartNext(now: Long, excludePath: String?) {
        val current = _state.value
        if (current.items.isEmpty()) return
        val chosen = selectNextItem(
            items = current.items,
            nowMillis = now,
            excludePath = excludePath
        ) ?: return
        val updatedItems = current.items.map {
            if (it.path == chosen.path) it.copy(lastPlayedAtMillis = now) else it
        }
        val updatedChosen = updatedItems.first { it.path == chosen.path }
        _state.update {
            it.copy(
                items = updatedItems,
                currentItem = updatedChosen,
                currentStartedAtMillis = now,
                currentOffsetMs = if (current.startFromBeginning) {
                    0L
                } else {
                    randomStartOffset(chosen.durationMs)
                }
            )
        }
        val app = appContext
        if (app != null) {
            persistCacheAsync(app, current.folder, updatedItems)
        }
        if (_state.value.isListening) {
            syncPlayerToLive()
        }
        if (notificationShown) updateRadioNotification()
    }

    private fun randomStartOffset(durationMs: Long): Long {
        if (durationMs <= MIN_REMAINING_MS) return 0L
        // Tune in at any point of the file, leaving a little airtime before the end.
        return Random.nextLong(0L, durationMs - MIN_REMAINING_MS)
    }

    private fun persistCacheAsync(app: Context, folder: String, items: List<RadioItem>) {
        scope.launch(Dispatchers.IO) {
            cacheMutex.withLock {
                // Prefer the latest in-memory snapshot so a history reset is never overwritten
                // by an older queued write.
                val latest = _state.value
                val toWrite = if (latest.folder == folder) latest.items else items
                writeCache(app.applicationContext, folder, toWrite)
            }
        }
    }

    /**
     * Picks the next item with a priority queue:
     * - items never played (timestamp 0) come before every already-played item;
     * - among played items the least recently played one has priority;
     * - items selected within the last [COOLDOWN_DAYS] days are skipped;
     * - equal-priority items are ordered randomly.
     * When every item is still in cooldown, the oldest played item is used as a fallback so the
     * station never stops.
     */
    internal fun selectNextItem(
        items: List<RadioItem>,
        nowMillis: Long,
        excludePath: String?,
        cooldownDays: Int = COOLDOWN_DAYS,
        random: Random = Random.Default
    ): RadioItem? {
        if (items.isEmpty()) return null
        val base = items.filter { it.path != excludePath }.ifEmpty { items }
        val cooldownMs = cooldownDays * 24L * 60L * 60L * 1000L
        val outsideCooldown = base.filter {
            it.lastPlayedAtMillis == 0L || nowMillis - it.lastPlayedAtMillis >= cooldownMs
        }
        val pool = outsideCooldown.ifEmpty { base }
        val tieBreaker = pool.associate { it.path to random.nextLong() }
        val queue = PriorityQueue<RadioItem>(pool.size, Comparator { a, b ->
            val aUnplayed = a.lastPlayedAtMillis == 0L
            val bUnplayed = b.lastPlayedAtMillis == 0L
            if (aUnplayed != bUnplayed) {
                return@Comparator if (aUnplayed) -1 else 1
            }
            if (!aUnplayed) {
                val byTimestamp = a.lastPlayedAtMillis.compareTo(b.lastPlayedAtMillis)
                if (byTimestamp != 0) return@Comparator byTimestamp
            }
            (tieBreaker[a.path] ?: 0L).compareTo(tieBreaker[b.path] ?: 0L)
        })
        queue.addAll(pool)
        return queue.poll()
    }

    /**
     * The station only wakes up while audio is actually playing (and not paused for recording).
     * When nobody is listening there is no loop: the schedule is frozen and lazily simulated from
     * wall-clock time the next time listening starts.
     */
    private fun updateStationTicker() {
        val snapshot = _state.value
        val shouldRun = snapshot.isEnabled && snapshot.isListening && !recordingPaused
        if (shouldRun) {
            if (stationJob?.isActive == true) return
            tickStation()
            stationJob = scope.launch {
                while (isActive) {
                    delay(TICK_MS)
                    tickStation()
                }
            }
        } else {
            stationJob?.cancel()
            stationJob = null
        }
    }

    private fun tickStation() {
        if (recordingPaused) return
        val snapshot = _state.value
        if (snapshot.items.isEmpty()) {
            if (snapshot.currentItem != null) {
                _state.update {
                    it.copy(
                        currentItem = null,
                        currentStartedAtMillis = 0L,
                        currentOffsetMs = 0L
                    )
                }
            }
            return
        }
        val current = snapshot.currentItem
        if (current == null) {
            selectAndStartNext(System.currentTimeMillis(), excludePath = null)
            return
        }
        val elapsed = (System.currentTimeMillis() - snapshot.currentStartedAtMillis)
            .coerceAtLeast(0L)
        if (snapshot.currentOffsetMs + elapsed >= current.durationMs) {
            selectAndStartNext(System.currentTimeMillis(), excludePath = current.path)
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Listening controls
    // ---------------------------------------------------------------------------------------------

    /** Strip tap: expand and start listening; tapping an already expanded strip collapses it. */
    fun onTickerTapped(context: Context) {
        if (_state.value.isTickerExpanded) {
            _state.update { it.copy(isTickerExpanded = false) }
            return
        }
        startListening(context)
    }

    fun startListening(context: Context, expandTicker: Boolean = true) {
        val app = context.applicationContext
        appContext = app
        if (!_state.value.isEnabled) return
        val snapshot = _state.value
        if (snapshot.currentItem == null && snapshot.items.isEmpty()) {
            _state.update { it.copy(isListening = true, isTickerExpanded = expandTicker) }
            scope.launch {
                requestFolder(app, snapshot.folder.ifBlank { SettingDao.DEFAULT_RADIO_FOLDER })
                if (_state.value.isListening && _state.value.currentItem != null) {
                    updateStationTicker()
                    syncPlayerToLive()
                    if (notificationShown) updateRadioNotification()
                }
            }
            return
        }
        _state.update { it.copy(isListening = true, isTickerExpanded = expandTicker) }
        if (_state.value.currentItem == null) {
            selectAndStartNext(System.currentTimeMillis(), excludePath = null)
        }
        // Lazily catches up an expired item, then wakes once per second while playing.
        updateStationTicker()
        if (_state.value.currentItem != null) {
            syncPlayerToLive()
        }
        if (notificationShown) updateRadioNotification()
    }

    /** "Keep listening": collapse the strip and let the radio play on in the background. */
    fun keepListening(context: Context) {
        appContext = context.applicationContext
        _state.update { it.copy(isTickerExpanded = false) }
        if (_state.value.isListening) {
            notificationShown = true
            updateRadioNotification()
        }
    }

    /** "Stop listening": stop audio output while the simulated station keeps its schedule. */
    fun stopListening() {
        tuneJob?.cancel()
        tuneJob = null
        notificationShown = false
        appContext?.let { app ->
            app.getSystemService(Context.NOTIFICATION_SERVICE)
                ?.let { manager -> (manager as NotificationManager).cancel(RADIO_NOTIFICATION_ID) }
        }
        _state.update { it.copy(isListening = false, isTickerExpanded = false) }
        updateStationTicker()
        releasePlayer()
    }

    /**
     * Play/pause action tapped on the notification widget: pauses audio while keeping the
     * notification (so the user can resume) or resumes it when already paused.
     */
    fun toggleFromNotification(context: Context) {
        val app = context.applicationContext
        appContext = app
        val snapshot = _state.value
        if (!snapshot.isEnabled) return
        if (snapshot.isListening) {
            tuneJob?.cancel()
            tuneJob = null
            _state.update { it.copy(isListening = false, isTickerExpanded = false) }
            updateStationTicker()
            releasePlayer()
            notificationShown = true
            updateRadioNotification()
        } else {
            notificationShown = true
            startListening(app, expandTicker = false)
        }
    }

    private fun updateRadioNotification() {
        val app = appContext ?: return
        if (!notificationShown) return
        val manager = app.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                RADIO_NOTIFICATION_CHANNEL_ID,
                "Daygame Radio",
                NotificationManager.IMPORTANCE_LOW
            ).apply { description = "Daygame Radio playback controls" }
            manager.createNotificationChannel(channel)
        }
        val openAppIntent = Intent(app, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openAppPending = PendingIntent.getActivity(
            app,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val toggleIntent = Intent(app, RadioNotificationReceiver::class.java).apply {
            action = RadioNotificationReceiver.ACTION_TOGGLE_RADIO
        }
        val togglePending = PendingIntent.getBroadcast(
            app,
            1,
            toggleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val isPlaying = _state.value.isListening
        val title = _state.value.currentItem?.title ?: "Daygame Radio"
        val actionIcon = if (isPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val actionLabel = if (isPlaying) "Pause" else "Play"
        val notification = NotificationCompat.Builder(app, RADIO_NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.drawable.notification)
            .setContentTitle("Daygame Radio")
            .setContentText(title)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppPending)
            .addAction(actionIcon, actionLabel, togglePending)
            .build()
        manager.notify(RADIO_NOTIFICATION_ID, notification)
    }

    /**
     * Fake-frequency tuner: plays a short burst of tuning static, then switches to the file mapped
     * to the selected frequency and lets ExoPlayer extract/prepare it again from a random point.
     */
    fun tuneToIndex(context: Context, index: Int) {
        val app = context.applicationContext
        appContext = app
        val snapshot = _state.value
        if (snapshot.items.isEmpty() || !snapshot.isListening) return
        val target = snapshot.items.getOrNull(index.coerceIn(0, snapshot.items.lastIndex)) ?: return
        if (target.path == snapshot.currentItem?.path) return
        if (player == null) syncPlayerToLive()
        tuneJob?.cancel()
        tuneJob = null
        pendingRetuneNoise = true
        // Switch immediately: the retuning noise mixes white noise with chopped fragments of
        // the upcoming file while it locks in, instead of sweeping a fake dial tone.
        selectItemByPath(target.path, System.currentTimeMillis())
        if (_state.value.currentItem?.path == target.path && player == null) {
            pendingRetuneNoise = false
        }
    }

    private fun selectItemByPath(path: String, now: Long) {
        val current = _state.value
        val chosen = current.items.firstOrNull { it.path == path } ?: return
        val updatedItems = current.items.map {
            if (it.path == chosen.path) it.copy(lastPlayedAtMillis = now) else it
        }
        val updatedChosen = updatedItems.first { it.path == chosen.path }
        _state.update {
            it.copy(
                items = updatedItems,
                currentItem = updatedChosen,
                currentStartedAtMillis = now,
                currentOffsetMs = if (current.startFromBeginning) {
                    0L
                } else {
                    randomStartOffset(chosen.durationMs)
                }
            )
        }
        appContext?.let { app -> persistCacheAsync(app, current.folder, updatedItems) }
        if (_state.value.isListening) {
            syncPlayerToLive()
        }
        if (notificationShown) updateRadioNotification()
    }

    /**
     * Called by RecordingService: freeze the fake broadcast (schedule + audio) while a set is being
     * recorded, then autonomously resume 5 seconds before the paused point once recording stops
     * through any path (stop button, lead insertion, discard or service destruction).
     */
    fun setRecordingActive(active: Boolean) {
        if (active) {
            if (recordingPaused) return
            val snapshot = _state.value
            val now = System.currentTimeMillis()
            val pausedPosition = livePositionMs(snapshot, now)
            recordingPaused = true
            recordingPausedPositionMs = pausedPosition
            _state.update {
                it.copy(
                    currentOffsetMs = pausedPosition,
                    currentStartedAtMillis = now,
                    isMutedForRecording = true
                )
            }
            updateStationTicker()
            player?.pause()
            player?.playWhenReady = false
            return
        }
        if (!recordingPaused) return
        recordingPaused = false
        val now = System.currentTimeMillis()
        val resumePosition = (recordingPausedPositionMs - RECORDING_REWIND_MS)
            .coerceAtLeast(0L)
        _state.update {
            it.copy(
                currentOffsetMs = resumePosition,
                currentStartedAtMillis = now,
                isMutedForRecording = false
            )
        }
        if (_state.value.isListening && _state.value.currentItem != null) {
            syncPlayerToLive()
        }
        updateStationTicker()
    }

    private fun livePositionMs(snapshot: RadioState, now: Long): Long {
        val current = snapshot.currentItem ?: return 0L
        if (recordingPaused) return snapshot.currentOffsetMs
        val elapsed = (now - snapshot.currentStartedAtMillis).coerceAtLeast(0L)
        return (snapshot.currentOffsetMs + elapsed)
            .coerceIn(0L, (current.durationMs - 250L).coerceAtLeast(0L))
    }

    private fun syncPlayerToLive() {
        val app = appContext ?: return
        val snapshot = _state.value
        val current = snapshot.currentItem ?: return
        if (!snapshot.isListening || recordingPaused) return
        val exo = ensurePlayer(app)
        val livePosition = livePositionMs(snapshot, System.currentTimeMillis())
        if (loadedPath != current.path) {
            loadedPath = current.path
            pendingSeekMs = livePosition
            vintageProcessor?.restartQualityFade()
            exo.setMediaItem(MediaItem.fromUri(Uri.fromFile(File(current.path))))
            exo.prepare()
            if (pendingRetuneNoise) {
                vintageProcessor?.triggerTuningNoise(TUNING_NOISE_MS)
            }
            // Wait for READY so playback never starts at 0 before the live seek is applied.
            exo.playWhenReady = false
        } else {
            if (abs(exo.currentPosition - livePosition) > 500L) {
                if (exo.playbackState == Player.STATE_READY) {
                    exo.seekTo(livePosition)
                } else {
                    pendingSeekMs = livePosition
                }
            }
            exo.playWhenReady = true
        }
        exo.volume = 1f
    }

    @OptIn(UnstableApi::class)
    private fun ensurePlayer(app: Context): ExoPlayer {
        player?.let { exo ->
            exo.volume = 1f
            return exo
        }
        val processor = VintageRadioAudioProcessor()
        vintageProcessor = processor
        val renderersFactory = object : DefaultRenderersFactory(app) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink = DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                .setAudioProcessors(
                    arrayOf(
                        ToInt16PcmAudioProcessor(),
                        processor
                    )
                )
                .build()
        }
        val extractorsFactory = DefaultExtractorsFactory()
            .setConstantBitrateSeekingEnabled(true)
            .setConstantBitrateSeekingAlwaysEnabled(true)
            .setMp3ExtractorFlags(
                Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING or
                    Mp3Extractor.FLAG_ENABLE_CONSTANT_BITRATE_SEEKING_ALWAYS or
                    Mp3Extractor.FLAG_ENABLE_INDEX_SEEKING
            )
        val exo = ExoPlayer.Builder(app, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(app, extractorsFactory))
            .build()
        exo.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            true
        )
        exo.volume = 1f
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    pendingSeekMs?.let { pending ->
                        pendingSeekMs = null
                        if (abs(exo.currentPosition - pending) > 150L) {
                            exo.seekTo(pending)
                        }
                    }
                    if (pendingRetuneNoise) {
                        pendingRetuneNoise = false
                        if (vintageProcessor?.isTuningActive() != true) {
                            vintageProcessor?.triggerTuningNoise(TUNING_NOISE_MS)
                        }
                    }
                    exo.playWhenReady = _state.value.isListening && !recordingPaused
                } else if (playbackState == Player.STATE_ENDED) {
                    val snapshot = _state.value
                    val currentPath = snapshot.currentItem?.path
                    if (snapshot.isListening && currentPath != null &&
                        currentPath == loadedPath
                    ) {
                        selectAndStartNext(System.currentTimeMillis(), excludePath = currentPath)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e(TAG, "Radio playback error", error)
                pendingRetuneNoise = false
                val failedPath = loadedPath
                loadedPath = null
                pendingSeekMs = null
                player?.clearMediaItems()
                val snapshot = _state.value
                if (snapshot.isListening && snapshot.currentItem?.path == failedPath) {
                    selectAndStartNext(System.currentTimeMillis(), excludePath = failedPath)
                }
            }
        })
        player = exo
        return exo
    }

    private fun releasePlayer() {
        tuneJob?.cancel()
        tuneJob = null
        pendingRetuneNoise = false
        pendingSeekMs = null
        loadedPath = null
        vintageProcessor?.cancelTuningNoise()
        vintageProcessor = null
        player?.release()
        player = null
    }

    // ---------------------------------------------------------------------------------------------
    // Scan helpers and cache
    // ---------------------------------------------------------------------------------------------

    private fun normalizeFolder(folder: String): String =
        folder.trim().ifEmpty { SettingDao.DEFAULT_RADIO_FOLDER }

    private fun resolveRadioFolder(context: Context, folder: String): File {
        val path = normalizeFolder(folder)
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
        return File(Environment.getExternalStorageDirectory(), path)
    }

    private fun isSupportedMediaFile(file: File): Boolean =
        ".${file.extension.lowercase(Locale.US)}" in SUPPORTED_EXTENSION_SET

    private fun readMetadata(file: File): Pair<String, Long>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            if (durationMs <= 0L) return null
            val title = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()
                ?.takeIf { it.isNotEmpty() }
                ?: file.nameWithoutExtension
            title to durationMs
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read radio media metadata for ${file.absolutePath}", e)
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun readCache(context: Context, folder: String): List<RadioItem>? {
        val file = cacheFile(context)
        if (!file.exists()) return null
        return try {
            var version: Int? = null
            var cachedFolder: String? = null
            val items = ArrayList<RadioItem>()
            file.bufferedReader().use { reader ->
                reader.forEachLine { line ->
                    when {
                        line.startsWith("#version\t") -> {
                            version = line.removePrefix("#version\t").toIntOrNull()
                        }

                        line.startsWith("#folder\t") -> {
                            cachedFolder = line.removePrefix("#folder\t")
                        }

                        line.isBlank() || line.startsWith("#") -> Unit
                        else -> {
                            val parts = line.split('\t', limit = 4)
                            if (parts.size == 4) {
                                val path = parts[0]
                                val title = parts[1]
                                val duration = parts[2].toLongOrNull() ?: 0L
                                val lastPlayed = parts[3].toLongOrNull() ?: 0L
                                if (path.isNotBlank() && duration > 0L) {
                                    items.add(
                                        RadioItem(
                                            path = path,
                                            title = title.ifBlank {
                                                File(path).nameWithoutExtension
                                            },
                                            durationMs = duration,
                                            lastPlayedAtMillis = lastPlayed
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
            if (version != CACHE_VERSION || cachedFolder != folder) return null
            items
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read radio cache", e)
            null
        }
    }

    private fun writeCache(context: Context, folder: String, items: List<RadioItem>) {
        val cacheFile = cacheFile(context)
        cacheFile.parentFile?.mkdirs()
        val tempFile = File(cacheFile.parentFile, "${cacheFile.name}.tmp")
        tempFile.bufferedWriter().use { writer ->
            writer.append("#version\t").append(CACHE_VERSION.toString()).append('\n')
            writer.append("#folder\t").append(folder).append('\n')
            items.forEach { item ->
                writer.append(item.path).append('\t')
                    .append(sanitizeField(item.title)).append('\t')
                    .append(item.durationMs.toString()).append('\t')
                    .append(item.lastPlayedAtMillis.toString()).append('\n')
            }
        }
        if (cacheFile.exists()) cacheFile.delete()
        if (!tempFile.renameTo(cacheFile)) {
            tempFile.copyTo(cacheFile, overwrite = true)
            tempFile.delete()
        }
    }

    private fun sanitizeField(value: String): String =
        value.replace('\t', ' ').replace('\n', ' ').replace('\r', ' ')
}
