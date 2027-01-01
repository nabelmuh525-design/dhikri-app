package com.dhikri.islamic.data.podcast

import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.exoplayer.ExoPlayer
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.MediaPlayer
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.dhikri.islamic.MainActivity
import com.dhikri.islamic.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlaybackQueueItem(
    val showId: String,
    val showTitle: String,
    val trackId: String,
    val title: String,
    val audioPathOrUrl: String,
    val durationLabel: String = "",
    val saveProgress: Boolean = true
)

data class PodcastPlaybackState(
    val showId: String = "",
    val showTitle: String = "",
    val episodeId: String = "",
    val episodeTitle: String = "",
    val audioUrl: String = "",
    val durationLabel: String = "",
    val isOfflineFile: Boolean = false,
    val saveProgress: Boolean = true,
    val isBuffering: Boolean = false,
    val isPlaying: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val playbackSpeed: Float = 1.0f,
    val autoPlayNext: Boolean = true,
    val repeatCurrent: Boolean = false,
    val errorMessage: String? = null,
    val waitingForFocus: Boolean = false,
    val reconnectAttempt: Int = 0
) {
    val isRadio: Boolean get() = showId == QuranRadio.GROUP
}

class PodcastPlaybackService : Service() {

    private var mediaPlayer: MediaPlayer? = null
    private var mediaSession: MediaSession? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var lastSaveTickMs = 0L
    private var lastPosition = -1
    private var advancedAt = 0L
    private val loadTimeout = Runnable {
        if (!_state.value.isRadio && _state.value.isBuffering) streamFailure()
    }

    private fun streamFailure() {
        val st = _state.value
        stopAndClose(st.copy(isPlaying = false, isBuffering = false,
            errorMessage = "تعذّر تشغيل الصوت. تحقّق من الاتصال واضغط للتشغيل مجددًا."))
    }

    private var livePlayer: ExoPlayer? = null
    private val radioTimeout = Runnable {
        if (_state.value.isRadio && _state.value.isBuffering) radioFailure()
    }
    private var radioFocus: AudioManager.OnAudioFocusChangeListener? = null

    @Suppress("DEPRECATION") // Includes devices running Android 7.
    private fun requestRadioFocus(): Boolean {
        val manager = getSystemService(AudioManager::class.java)
        val listener = object : AudioManager.OnAudioFocusChangeListener {
            override fun onAudioFocusChange(change: Int) {
                if (radioFocus !== this) return
                when (change) {
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> radioVolume(.2f)
                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        if (_state.value.isPlaying) {
                            if (runCatching { livePlayer?.pause() }.isFailure) { stopAndClose(); return }
                            pausedForFocus = true
                            _state.value = _state.value.copy(isPlaying = false, isBuffering = false, waitingForFocus = true)
                            mainHandler.removeCallbacks(radioTimeout)
                            updateMediaSessionPlaybackState()
                        } else stopAndClose()
                    }
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        radioVolume(1f)
                        if (pausedForFocus) {
                            pausedForFocus = false
                            val station = QuranRadio.find(_state.value.episodeId) ?: return
                            releasePlayer()
                            startTrack(QuranRadio.GROUP, "إذاعة القرآن الكريم", station.trackId,
                                station.name, station.stream, "بث مباشر", null, false)
                        }
                    }
                    AudioManager.AUDIOFOCUS_LOSS -> stopAndClose()
                }
            }
        }
        if (manager.requestAudioFocus(listener, AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return false
        radioFocus = listener
        return true
    }

    private var pausedForFocus = false
    private fun radioVolume(level: Float) {
        livePlayer?.volume = level
    }
    private val resetRetries = Runnable {
        val st = _state.value
        if (st.isRadio && st.isPlaying && !st.isBuffering) _state.value = st.copy(reconnectAttempt = 0)
    }
    private var pendingRetry: Runnable? = null

    private fun radioFailure(reason: String? = null) {
        val state = _state.value
        val station = QuranRadio.find(state.episodeId)
        val delay = QuranRadio.retryDelay(state.reconnectAttempt)
        if (reason == null && station != null && delay != null && !pausedForFocus) {
            releasePlayer()
            val next = state.copy(isPlaying = false, isBuffering = true,
                reconnectAttempt = state.reconnectAttempt + 1)
            _state.value = next
            updateMediaSessionPlaybackState()
            if (!updateForegroundNotification()) return
            val retry = Runnable {
                val latest = _state.value
                if (latest.episodeId == next.episodeId && latest.isBuffering && latest.reconnectAttempt == next.reconnectAttempt) startTrack(QuranRadio.GROUP, next.showTitle,
                    station.trackId, station.name, station.source(next.reconnectAttempt), "بث مباشر", null, false, next.reconnectAttempt)
            }
            pendingRetry = retry
            mainHandler.postDelayed(retry, delay)
            return
        }
        val message = reason ?: "تعذّر استعادة البث. تحقّق من الإنترنت واضغط على المحطة للمحاولة مجددًا."
        val failed = _state.value.copy(isBuffering = false, isPlaying = false, errorMessage = message)
        stopAndClose(failed)
    }

    private val progressRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            val cur = _state.value
            if (mp != null && cur.isPlaying) {
                runCatching {
                    val pos = mp.currentPosition.coerceAtLeast(0)
                    val dur = if (mp.duration > 0) mp.duration else cur.durationMs
                    _state.value = cur.copy(currentPositionMs = pos, durationMs = dur)
                    val tick = android.os.SystemClock.elapsedRealtime()
                    if (pos != lastPosition) {
                        lastPosition = pos
                        advancedAt = tick
                    }
                    val now = System.currentTimeMillis()
                    if (now - lastSaveTickMs >= 3_000L) {
                        lastSaveTickMs = now
                        if (cur.saveProgress) PodcastStorage.savePosition(this@PodcastPlaybackService, cur.episodeId, pos, dur)
                        updateMediaSessionPlaybackState()
                    }
                }
                if (android.os.SystemClock.elapsedRealtime() - advancedAt >= 20_000L) {
                    streamFailure()
                    return
                }
                mainHandler.postDelayed(this, 500L)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        activeService = this
        ensureChannel()
        val savedAuto = isAutoPlayNextEnabled(this)
        _state.value = _state.value.copy(autoPlayNext = savedAuto)
        mediaSession = MediaSession(this, "DhikriPodcastSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() = togglePlayPause(forcePlay = true)
                override fun onPause() = togglePlayPause(forcePause = true)
                override fun onFastForward() = seekBy(15_000)
                override fun onRewind() = seekBy(-15_000)
                override fun onSeekTo(pos: Long) = seekTo(pos.toInt())
                override fun onSkipToNext() = playAdjacentInQueue(+1)
                override fun onSkipToPrevious() = playAdjacentInQueue(-1)
                override fun onStop() = stopAndClose()
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_RADIO -> {
                val station = QuranRadio.find(intent.getStringExtra(EXTRA_EPISODE_ID).orEmpty())
                if (station == null) {
                    stopAndClose()
                } else {
                    startTrack(QuranRadio.GROUP, "إذاعة القرآن الكريم", station.trackId, station.name,
                        station.stream, "بث مباشر", null, false)
                }
            }
            ACTION_PLAY_EPISODE -> {
                val showId = intent.getStringExtra(EXTRA_SHOW_ID).orEmpty()
                val showTitle = intent.getStringExtra(EXTRA_SHOW_TITLE).orEmpty()
                val epId = intent.getStringExtra(EXTRA_EPISODE_ID).orEmpty()
                val epTitle = intent.getStringExtra(EXTRA_EPISODE_TITLE).orEmpty()
                val audioUrl = intent.getStringExtra(EXTRA_AUDIO_URL).orEmpty()
                val durLabel = intent.getStringExtra(EXTRA_DURATION_LABEL).orEmpty()
                if (epId.isNotBlank() && audioUrl.isNotBlank()) {
                    startTrack(showId, showTitle, epId, epTitle, audioUrl, durLabel, directLocalPath = null, saveProgress = true)
                }
            }
            ACTION_PLAY_DIRECT -> {
                val showId = intent.getStringExtra(EXTRA_SHOW_ID).orEmpty()
                val showTitle = intent.getStringExtra(EXTRA_SHOW_TITLE).orEmpty()
                val trackId = intent.getStringExtra(EXTRA_EPISODE_ID).orEmpty()
                val title = intent.getStringExtra(EXTRA_EPISODE_TITLE).orEmpty()
                val target = intent.getStringExtra(EXTRA_AUDIO_URL).orEmpty()
                val isLocal = !target.startsWith("http", ignoreCase = true)
                if (trackId.isNotBlank() && target.isNotBlank()) {
                    startTrack(
                        showId = showId,
                        showTitle = showTitle,
                        episodeId = trackId,
                        episodeTitle = title,
                        audioUrl = target,
                        durationLabel = "",
                        directLocalPath = if (isLocal) target else null,
                        saveProgress = false
                    )
                }
            }
            ACTION_TOGGLE -> togglePlayPause()
            ACTION_REWIND -> seekBy(-15_000)
            ACTION_FORWARD -> seekBy(15_000)
            ACTION_SEEK_TO -> seekTo(intent.getIntExtra(EXTRA_SEEK_MS, 0))
            ACTION_CYCLE_SPEED -> cycleSpeed()
            ACTION_PLAY_QUEUE_INDEX -> {
                val idx = intent.getIntExtra(EXTRA_QUEUE_INDEX, 0)
                playQueueAtIndex(idx)
            }
            ACTION_SKIP_NEXT -> playAdjacentInQueue(+1)
            ACTION_SKIP_PREV -> playAdjacentInQueue(-1)
            ACTION_TOGGLE_REPEAT -> if (!_state.value.isRadio) {
                _state.value = _state.value.copy(repeatCurrent = !_state.value.repeatCurrent)
            }
            ACTION_SET_AUTO_PLAY -> {
                val enabled = intent.getBooleanExtra(EXTRA_AUTO_PLAY, true)
                saveAutoPlayNext(this, enabled)
                _state.value = _state.value.copy(autoPlayNext = enabled)
            }
            ACTION_STOP -> stopAndClose()
        }
        return START_NOT_STICKY
    }

    private fun startTrack(
        showId: String,
        showTitle: String,
        episodeId: String,
        episodeTitle: String,
        audioUrl: String,
        durationLabel: String,
        directLocalPath: String?,
        saveProgress: Boolean,
        reconnectAttempt: Int = 0
    ) {
        val current = _state.value
        if (current.episodeId == episodeId && mediaPlayer != null) {
            togglePlayPause()
            return
        }

        interruptScreen()
        // Persist previous episode position before switching
        persistCurrentPosition()
        releasePlayer()

        val localFile = if (directLocalPath != null) java.io.File(directLocalPath) else PodcastStorage.localAudioFile(this, episodeId)
        val live = showId == QuranRadio.GROUP
        val offlineAvailable = !live && localFile.exists() && localFile.length() > 10_000L
        val resumeMs = if (live) 0 else PodcastStorage.getSavedPosition(this, episodeId)
        if (!live) {
            PodcastStorage.saveLastPlayed(
                this,
                LastPlayedTrack(
                    showId = showId,
                    showTitle = showTitle,
                    trackId = episodeId,
                    title = episodeTitle,
                    audioPathOrUrl = directLocalPath ?: audioUrl,
                    durationLabel = durationLabel,
                    saveProgress = true
                )
            )
        }
        val safeUrl = if (audioUrl.startsWith("http", ignoreCase = true)) {
            audioUrl.replaceFirst("http://", "https://", ignoreCase = true)
        } else audioUrl

        _state.value = PodcastPlaybackState(
            showId = showId,
            showTitle = showTitle,
            episodeId = episodeId,
            episodeTitle = episodeTitle,
            audioUrl = safeUrl,
            reconnectAttempt = reconnectAttempt,
            durationLabel = durationLabel,
            isOfflineFile = offlineAvailable,
            saveProgress = saveProgress,
            isBuffering = true,
            isPlaying = false,
            currentPositionMs = resumeMs,
            durationMs = 0,
            playbackSpeed = if (saveProgress) current.playbackSpeed else 1.0f,
            autoPlayNext = isAutoPlayNextEnabled(this),
            errorMessage = null
        )

        updateMediaSessionMetadata()
        updateMediaSessionPlaybackState()
        if (!updateForegroundNotification()) return
        if (live && !requestRadioFocus()) {
            radioFailure("الصوت مستخدم حاليًا. حاول مجددًا بعد قليل.")
            return
        }

        if (live) {
            startLiveStream(safeUrl)
            return
        }

        val mp = MediaPlayer()
        mediaPlayer = mp
        mp.apply {
            setWakeMode(applicationContext, PowerManager.PARTIAL_WAKE_LOCK)
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(if (saveProgress) AudioAttributes.CONTENT_TYPE_SPEECH else AudioAttributes.CONTENT_TYPE_MUSIC)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            setOnPreparedListener { prepared ->
                if (prepared !== mediaPlayer) return@setOnPreparedListener
                mainHandler.removeCallbacks(loadTimeout)
                lastPosition = -1
                advancedAt = android.os.SystemClock.elapsedRealtime()
                val dur = prepared.duration.coerceAtLeast(0)
                if (resumeMs in 1_000 until (dur - 5_000).coerceAtLeast(1_000)) {
                    runCatching { prepared.seekTo(resumeMs) }
                }
                if (runCatching { prepared.start() }.isFailure) {
                    streamFailure()
                    return@setOnPreparedListener
                }
                applySpeed(prepared, _state.value.playbackSpeed)
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = true,
                    durationMs = dur,
                    currentPositionMs = prepared.currentPosition.coerceAtLeast(0)
                )
                updateMediaSessionMetadata()
                updateMediaSessionPlaybackState()
                updateForegroundNotification()
                mainHandler.removeCallbacks(progressRunnable)
                mainHandler.post(progressRunnable)
            }
            setOnCompletionListener { player ->
                if (player !== mediaPlayer) return@setOnCompletionListener
                val st = _state.value
                if (st.saveProgress) PodcastStorage.savePosition(this@PodcastPlaybackService, st.episodeId, st.durationMs, st.durationMs)
                if (st.repeatCurrent) {
                    runCatching {
                        player.seekTo(0)
                        player.start()
                        _state.value = st.copy(isPlaying = true, currentPositionMs = 0)
                        updateMediaSessionPlaybackState()
                        updateForegroundNotification()
                    }.onFailure {
                        _state.value = st.copy(isPlaying = false, currentPositionMs = st.durationMs)
                    }
                } else if (st.autoPlayNext && activeQueueIndex + 1 < activeQueue.size) {
                    playQueueAtIndex(activeQueueIndex + 1)
                } else {
                    _state.value = st.copy(isPlaying = false, currentPositionMs = st.durationMs)
                    updateMediaSessionPlaybackState()
                    updateForegroundNotification()
                }
            }
            setOnErrorListener { player, _, _ ->
                if (player !== mediaPlayer) return@setOnErrorListener true
                mainHandler.removeCallbacks(loadTimeout)
                _state.value = _state.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "تعذر تشغيل الحلقة حالياً — تحقق من الاتصال أو نزّلها للاستماع أوفلاين"
                )
                updateMediaSessionPlaybackState()
                updateForegroundNotification()
                true
            }
        }

        runCatching {
            if (offlineAvailable) {
                mp.setDataSource(localFile.absolutePath)
            } else {
                mp.setDataSource(safeUrl)
            }
            mainHandler.postDelayed(loadTimeout, 20_000L)
            mp.prepareAsync()
        }.onFailure {
            mainHandler.removeCallbacks(loadTimeout)
            _state.value = _state.value.copy(
                isBuffering = false,
                isPlaying = false,
                errorMessage = "تعذر فتح ملف الصوت لهذه الحلقة"
            )
            updateForegroundNotification()
        }
    }

    // Keep streaming independent from seekable tracks and saved podcast positions.
    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun startLiveStream(url: String) {
        runCatching {
            val player = ExoPlayer.Builder(applicationContext).build()
            livePlayer = player
            player.trackSelectionParameters = player.trackSelectionParameters.buildUpon().setTrackTypeDisabled(androidx.media3.common.C.TRACK_TYPE_VIDEO,true).build()
            player.setWakeMode(androidx.media3.common.C.WAKE_MODE_LOCAL)
            player.addListener(object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    if (livePlayer !== player || pausedForFocus || !isPlaying) return
                    mainHandler.removeCallbacks(radioTimeout)
                    mainHandler.removeCallbacks(resetRetries)
                    mainHandler.postDelayed(resetRetries, 60_000L)
                    _state.value = _state.value.copy(isPlaying = true, isBuffering = false)
                    updateMediaSessionPlaybackState()
                    updateForegroundNotification()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (livePlayer !== player || pausedForFocus) return
                    if (playbackState == Player.STATE_ENDED) radioFailure()
                    else if (playbackState == Player.STATE_BUFFERING && !_state.value.isBuffering) {
                        _state.value = _state.value.copy(isBuffering = true, isPlaying = false)
                        mainHandler.removeCallbacks(resetRetries)
                        mainHandler.removeCallbacks(radioTimeout)
                        mainHandler.postDelayed(radioTimeout, 15_000L)
                        updateMediaSessionPlaybackState()
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    if (livePlayer !== player) return
                    android.util.Log.w("DhikriRadio", "Stream failed: ${error.errorCodeName}")
                    radioFailure()
                }
            })
            mainHandler.postDelayed(radioTimeout, 15_000L)
            player.setMediaItem(MediaItem.fromUri(url))
            player.prepare()
            player.play()
        }.onFailure { radioFailure() }
    }

    private fun playQueueAtIndex(index: Int) {
        val list = activeQueue
        if (index !in list.indices) return
        activeQueueIndex = index
        val item = list[index]
        val isLocal = !item.audioPathOrUrl.startsWith("http", ignoreCase = true)
        startTrack(
            showId = item.showId,
            showTitle = item.showTitle,
            episodeId = item.trackId,
            episodeTitle = item.title,
            audioUrl = item.audioPathOrUrl,
            durationLabel = item.durationLabel,
            directLocalPath = if (isLocal) item.audioPathOrUrl else null,
            saveProgress = item.saveProgress
        )
    }

    private fun playAdjacentInQueue(delta: Int) {
        if (_state.value.isRadio) return
        val target = activeQueueIndex + delta
        if (target in activeQueue.indices) {
            playQueueAtIndex(target)
        }
    }

    private fun togglePlayPause(forcePlay: Boolean = false, forcePause: Boolean = false) {
        if (_state.value.isRadio) {
            if (!forcePlay) stopAndClose()
            return
        }
        val mp = mediaPlayer ?: return
        runCatching {
            if ((mp.isPlaying && !forcePlay) || forcePause) {
                mp.pause()
                val pos = mp.currentPosition.coerceAtLeast(0)
                val dur = mp.duration.coerceAtLeast(_state.value.durationMs)
                if (_state.value.saveProgress) PodcastStorage.savePosition(this, _state.value.episodeId, pos, dur)
                _state.value = _state.value.copy(isPlaying = false, currentPositionMs = pos, durationMs = dur)
                mainHandler.removeCallbacks(progressRunnable)
            } else {
                interruptScreen()
                advancedAt = android.os.SystemClock.elapsedRealtime()
                mp.start()
                applySpeed(mp, _state.value.playbackSpeed)
                _state.value = _state.value.copy(isPlaying = true)
                mainHandler.removeCallbacks(progressRunnable)
                mainHandler.post(progressRunnable)
            }
            updateMediaSessionPlaybackState()
            updateForegroundNotification()
        }
    }

    private fun seekBy(deltaMs: Int) {
        if (_state.value.isRadio) return
        val mp = mediaPlayer ?: return
        runCatching {
            val maxDur = mp.duration.coerceAtLeast(_state.value.durationMs)
            val target = (mp.currentPosition + deltaMs).coerceIn(0, maxDur.coerceAtLeast(0))
            mp.seekTo(target)
            if (_state.value.saveProgress) PodcastStorage.savePosition(this, _state.value.episodeId, target, maxDur)
            _state.value = _state.value.copy(currentPositionMs = target, durationMs = maxDur)
            updateMediaSessionPlaybackState()
        }
    }

    private fun seekTo(targetMs: Int) {
        if (_state.value.isRadio) return
        val mp = mediaPlayer ?: return
        runCatching {
            val maxDur = mp.duration.coerceAtLeast(_state.value.durationMs)
            val safe = targetMs.coerceIn(0, maxDur.coerceAtLeast(0))
            mp.seekTo(safe)
            if (_state.value.saveProgress) PodcastStorage.savePosition(this, _state.value.episodeId, safe, maxDur)
            _state.value = _state.value.copy(currentPositionMs = safe, durationMs = maxDur)
            updateMediaSessionPlaybackState()
        }
    }

    private fun cycleSpeed() {
        if (_state.value.isRadio) return
        val next = when (_state.value.playbackSpeed) {
            1.0f -> 1.25f
            1.25f -> 1.5f
            1.5f -> 1.75f
            else -> 1.0f
        }
        _state.value = _state.value.copy(playbackSpeed = next)
        mediaPlayer?.let { mp ->
            if (mp.isPlaying) applySpeed(mp, next)
        }
        updateMediaSessionPlaybackState()
    }

    private fun applySpeed(mp: MediaPlayer, speed: Float) {
        runCatching { mp.playbackParams = mp.playbackParams.setSpeed(speed) }
    }

    private fun stopAndClose(failed: PodcastPlaybackState? = null) {
        persistCurrentPosition()
        releasePlayer()
        _state.value = failed ?: PodcastPlaybackState(autoPlayNext = isAutoPlayNextEnabled(this))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun persistCurrentPosition() {
        val st = _state.value
        val mp = mediaPlayer
        if (st.saveProgress && st.episodeId.isNotBlank() && mp != null) {
            runCatching {
                val pos = mp.currentPosition.coerceAtLeast(0)
                val dur = mp.duration.coerceAtLeast(st.durationMs)
                PodcastStorage.savePosition(this, st.episodeId, pos, dur)
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun releasePlayer() {
        mainHandler.removeCallbacks(loadTimeout)
        pausedForFocus = false
        pendingRetry?.let { mainHandler.removeCallbacks(it) }
        pendingRetry = null
        mainHandler.removeCallbacks(resetRetries)
        mainHandler.removeCallbacks(progressRunnable)
        mainHandler.removeCallbacks(radioTimeout)
        val focus = radioFocus
        radioFocus = null
        if (focus != null) getSystemService(AudioManager::class.java).abandonAudioFocus(focus)
        val old = mediaPlayer
        mediaPlayer = null
        old?.release()
        val stream = livePlayer
        livePlayer = null
        stream?.release()
    }

    private fun updateMediaSessionMetadata() {
        val st = _state.value
        val meta = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, st.episodeTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, st.showTitle)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, if (st.isRadio) "ذِكري • بث مباشر" else "ذِكري • البودكاست الإسلامي")
            .putLong(MediaMetadata.METADATA_KEY_DURATION, if (st.isRadio) -1L else st.durationMs.toLong())
            .build()
        mediaSession?.setMetadata(meta)
    }

    private fun updateMediaSessionPlaybackState() {
        val st = _state.value
        val pbState = when {
            st.isBuffering -> PlaybackState.STATE_BUFFERING
            st.isPlaying -> PlaybackState.STATE_PLAYING
            st.episodeId.isNotBlank() -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }
        val stateObj = PlaybackState.Builder()
            .setActions(
                if (st.isRadio) PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_STOP else
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_REWIND or
                    PlaybackState.ACTION_FAST_FORWARD or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_STOP
            )
            .setState(pbState, if (st.isRadio) PlaybackState.PLAYBACK_POSITION_UNKNOWN else st.currentPositionMs.toLong(), if (st.isPlaying) st.playbackSpeed else 0f)
            .build()
        mediaSession?.setPlaybackState(stateObj)
    }

    private fun updateForegroundNotification(): Boolean {
        val st = _state.value
        val openAppIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val rewindPi = servicePendingIntent(ACTION_REWIND, 101)
        val togglePi = servicePendingIntent(ACTION_TOGGLE, 102)
        val forwardPi = servicePendingIntent(ACTION_FORWARD, 103)
        val stopPi = servicePendingIntent(ACTION_STOP, 104)

        val playPauseIcon = if (st.isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
        val playPauseLabel = if (st.isPlaying) "إيقاف مؤقت" else "تشغيل"

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        fun actionIcon(res: Int) = android.graphics.drawable.Icon.createWithResource(this, res)
        val notif = builder
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(st.episodeTitle.ifBlank { "البودكاست الإسلامي" })
            .setContentText(
                if (st.isOfflineFile) "${st.showTitle} • بدون إنترنت" else st.showTitle
            )
            .setContentIntent(openAppIntent)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(st.isPlaying || st.isBuffering)
            .apply {
                if (!st.isRadio) {
                    addAction(Notification.Action.Builder(actionIcon(android.R.drawable.ic_media_rew), "-15ث", rewindPi).build())
                    addAction(Notification.Action.Builder(actionIcon(playPauseIcon), playPauseLabel, togglePi).build())
                    addAction(Notification.Action.Builder(actionIcon(android.R.drawable.ic_media_ff), "+15ث", forwardPi).build())
                }
                addAction(Notification.Action.Builder(actionIcon(android.R.drawable.ic_menu_close_clear_cancel),
                    if (st.isRadio) "إيقاف البث" else "إغلاق", stopPi).build())
            }
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(mediaSession?.sessionToken)
                    .apply {
                        if (st.isRadio) setShowActionsInCompactView(0)
                        else setShowActionsInCompactView(0, 1, 2)
                    }
            )
            .build()

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, notif)
            }
            return true
        } catch (error: RuntimeException) {
            stopAndClose(st.copy(isPlaying=false,isBuffering=false,errorMessage="تعذّر بدء خدمة الصوت. افتح التطبيق وحاول مجددًا."))
            return false
        }
    }

    private fun servicePendingIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(this, PodcastPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            reqCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val ch = NotificationChannel(
                    CHANNEL_ID,
                    "مشغّل الصوت والإذاعة",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "التحكم بالصوت والإذاعة في الخلفية وشاشة القفل"
                    setShowBadge(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onTaskRemoved(rootIntent: Intent?) {
        // User closed the app completely from Recents -> save progress and stop audio immediately
        stopAndClose()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        if (activeService === this) activeService = null
        persistCurrentPosition()
        releasePlayer()
        if (_state.value.isRadio && _state.value.errorMessage == null) {
            _state.value = PodcastPlaybackState(autoPlayNext = isAutoPlayNextEnabled(this))
        }
        mediaSession?.isActive = false
        mediaSession?.release()
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "dhikri_podcast_playback"
        private const val NOTIF_ID = 4101

        private const val ACTION_RADIO = "com.dhikri.islamic.podcast.RADIO"
        const val ACTION_PLAY_EPISODE = "com.dhikri.islamic.podcast.PLAY_EPISODE"
        const val ACTION_PLAY_DIRECT = "com.dhikri.islamic.podcast.PLAY_DIRECT"
        const val ACTION_TOGGLE = "com.dhikri.islamic.podcast.TOGGLE"
        const val ACTION_REWIND = "com.dhikri.islamic.podcast.REWIND"
        const val ACTION_FORWARD = "com.dhikri.islamic.podcast.FORWARD"
        const val ACTION_SEEK_TO = "com.dhikri.islamic.podcast.SEEK_TO"
        const val ACTION_CYCLE_SPEED = "com.dhikri.islamic.podcast.CYCLE_SPEED"
        const val ACTION_STOP = "com.dhikri.islamic.podcast.STOP"
        const val ACTION_PLAY_QUEUE_INDEX = "com.dhikri.islamic.podcast.PLAY_QUEUE_INDEX"
        const val ACTION_SKIP_NEXT = "com.dhikri.islamic.podcast.SKIP_NEXT"
        const val ACTION_SKIP_PREV = "com.dhikri.islamic.podcast.SKIP_PREV"
        const val ACTION_TOGGLE_REPEAT = "com.dhikri.islamic.podcast.TOGGLE_REPEAT"
        const val ACTION_SET_AUTO_PLAY = "com.dhikri.islamic.podcast.SET_AUTO_PLAY"

        private const val EXTRA_QUEUE_INDEX = "queue_index"
        private const val EXTRA_AUTO_PLAY = "auto_play"
        private const val PREFS_PLAYBACK = "dhikri_playback_prefs"
        private const val KEY_AUTO_PLAY_NEXT = "auto_play_next_enabled"

        @Volatile
        private var activeQueue: List<PlaybackQueueItem> = emptyList()
        @Volatile
        private var activeQueueIndex: Int = -1

        private const val EXTRA_SHOW_ID = "show_id"
        private const val EXTRA_SHOW_TITLE = "show_title"
        private const val EXTRA_EPISODE_ID = "episode_id"
        private const val EXTRA_EPISODE_TITLE = "episode_title"
        private const val EXTRA_AUDIO_URL = "audio_url"
        private const val EXTRA_DURATION_LABEL = "duration_label"
        private const val EXTRA_SEEK_MS = "seek_ms"

        private val _state = MutableStateFlow(PodcastPlaybackState())
        val state: StateFlow<PodcastPlaybackState> = _state.asStateFlow()

        internal fun playRadio(context: Context, station: RadioStation) {
            activeQueue = emptyList()
            activeQueueIndex = -1
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = ACTION_RADIO
                putExtra(EXTRA_EPISODE_ID, station.trackId)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        // Service commands and screen players share the main looper.
        private var activeService: PodcastPlaybackService? = null
        private var screenStop: (() -> Unit)? = null

        internal fun takeScreenAudio(stop: () -> Unit) {
            interruptScreen()
            activeService?.let { service ->
                if (state.value.episodeId.isNotBlank() && state.value.errorMessage == null)
                    service.stopAndClose()
            }
            screenStop = stop
        }

        internal fun dropScreenAudio(stop: () -> Unit) {
            if (screenStop === stop) screenStop = null
        }

        private fun interruptScreen() {
            val stop = screenStop
            screenStop = null
            stop?.invoke()
        }

        fun playEpisode(context: Context, show: PodcastShow, episode: PodcastEpisode) {
            activeQueue = emptyList()
            activeQueueIndex = -1
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = ACTION_PLAY_EPISODE
                putExtra(EXTRA_SHOW_ID, show.id)
                putExtra(EXTRA_SHOW_TITLE, show.titleArabic)
                putExtra(EXTRA_EPISODE_ID, episode.id)
                putExtra(EXTRA_EPISODE_TITLE, episode.title)
                putExtra(EXTRA_AUDIO_URL, episode.audioUrl)
                putExtra(EXTRA_DURATION_LABEL, episode.durationLabel)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, PodcastPlaybackService::class.java).setAction(action)
            context.startService(intent)
        }

        fun playDirectAudio(
            context: Context,
            groupId: String,
            subtitle: String,
            trackId: String,
            title: String,
            audioPathOrUrl: String
        ) {
            activeQueue = emptyList()
            activeQueueIndex = -1
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = ACTION_PLAY_DIRECT
                putExtra(EXTRA_SHOW_ID, groupId)
                putExtra(EXTRA_SHOW_TITLE, subtitle)
                putExtra(EXTRA_EPISODE_ID, trackId)
                putExtra(EXTRA_EPISODE_TITLE, title)
                putExtra(EXTRA_AUDIO_URL, audioPathOrUrl)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun isAutoPlayNextEnabled(context: Context): Boolean {
            return context.applicationContext
                .getSharedPreferences(PREFS_PLAYBACK, Context.MODE_PRIVATE)
                .getBoolean(KEY_AUTO_PLAY_NEXT, true)
        }

        private fun saveAutoPlayNext(context: Context, enabled: Boolean) {
            context.applicationContext
                .getSharedPreferences(PREFS_PLAYBACK, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUTO_PLAY_NEXT, enabled)
                .apply()
        }

        fun setAutoPlayNext(context: Context, enabled: Boolean) {
            saveAutoPlayNext(context, enabled)
            _state.value = _state.value.copy(autoPlayNext = enabled)
            if (_state.value.episodeId.isNotBlank() && !_state.value.isRadio) {
                val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                    action = ACTION_SET_AUTO_PLAY
                    putExtra(EXTRA_AUTO_PLAY, enabled)
                }
                context.startService(intent)
            }
        }

        fun playEpisodeQueue(
            context: Context,
            show: PodcastShow,
            episodes: List<PodcastEpisode>,
            startIndex: Int
        ) {
            if (startIndex !in episodes.indices) return
            activeQueue = episodes.map { ep ->
                PlaybackQueueItem(
                    showId = show.id,
                    showTitle = show.titleArabic,
                    trackId = ep.id,
                    title = ep.title,
                    audioPathOrUrl = ep.audioUrl,
                    durationLabel = ep.durationLabel,
                    saveProgress = true
                )
            }
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = ACTION_PLAY_QUEUE_INDEX
                putExtra(EXTRA_QUEUE_INDEX, startIndex)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun playDirectQueue(
            context: Context,
            items: List<PlaybackQueueItem>,
            startIndex: Int
        ) {
            if (startIndex !in items.indices) return
            activeQueue = items
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = ACTION_PLAY_QUEUE_INDEX
                putExtra(EXTRA_QUEUE_INDEX, startIndex)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun resumeLastPlayed(context: Context): Boolean {
            val last = PodcastStorage.getLastPlayed(context) ?: return false
            val cur = _state.value
            if (cur.episodeId == last.trackId && cur.isPlaying) {
                return true
            }
            if (cur.episodeId == last.trackId && !cur.isPlaying && cur.episodeId.isNotBlank()) {
                sendAction(context, ACTION_TOGGLE)
                return true
            }
            val isLocal = !last.audioPathOrUrl.startsWith("http", ignoreCase = true)
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = if (last.showId.startsWith("quran_") || isLocal) ACTION_PLAY_DIRECT else ACTION_PLAY_EPISODE
                putExtra(EXTRA_SHOW_ID, last.showId)
                putExtra(EXTRA_SHOW_TITLE, last.showTitle)
                putExtra(EXTRA_EPISODE_ID, last.trackId)
                putExtra(EXTRA_EPISODE_TITLE, last.title)
                putExtra(EXTRA_AUDIO_URL, last.audioPathOrUrl)
                putExtra(EXTRA_DURATION_LABEL, last.durationLabel)
            }
            ContextCompat.startForegroundService(context, intent)
            return true
        }

        fun seekTo(context: Context, positionMs: Int) {
            val intent = Intent(context, PodcastPlaybackService::class.java).apply {
                action = ACTION_SEEK_TO
                putExtra(EXTRA_SEEK_MS, positionMs)
            }
            context.startService(intent)
        }
    }
}
