package com.example.audio

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.lang.ref.WeakReference
import kotlin.math.pow

class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var powerManager: PowerManager? = null
    private var servicePlayerListener: Player.Listener? = null
    private val widgetTickerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var widgetTickerJob: Job? = null
    @Volatile
    private var isScreenInteractive: Boolean = true
    @Volatile
    private var widgetMarqueeTick: Int = 0
    private var isScreenReceiverRegistered: Boolean = false

    private val screenStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenInteractive = false
                    stopWidgetTicker()
                }
                Intent.ACTION_SCREEN_ON -> {
                    isScreenInteractive = true
                    syncWidgetTickerState()
                }
            }
        }
    }

    companion object {
        private const val NOTIFICATION_CHANNEL_ID = "turntable_hifi_playback_channel"
        private const val NOTIFICATION_ID = 1001

        @OptIn(UnstableApi::class)
        val vinylDspProcessor = VinylDspAudioProcessor()

        @Volatile
        var currentAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
            private set

        @Volatile
        private var exoPlayerInstance: ExoPlayer? = null

        @Volatile
        private var activeServiceRef: WeakReference<PlaybackService>? = null

        fun syncTickerIfRunning() {
            activeServiceRef?.get()?.syncWidgetTickerState()
        }

        @Volatile
        var audioSessionListener: ((Int) -> Unit)? = null

        @Volatile
        var sleepTimerExpiredListener: (() -> Unit)? = null

        @Volatile
        var widgetActionListener: ((String) -> Unit)? = null

        @Volatile
        var currentRepeatOption: RepeatOption = RepeatOption.DONT_REPEAT
            private set

        @Volatile
        private var gaplessEnabledFlag: Boolean = true

        @Volatile
        private var lastActiveItemIndex: Int = 0

        @Volatile
        private var isRewindingSingleTrackStop: Boolean = false

        private val sleepTimerScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        private var sleepTimerJob: Job? = null

        @Volatile
        var sleepTimerEndElapsedRealtimeMs: Long = 0L
            private set

        @OptIn(UnstableApi::class)
        fun updateDspState(enabled: Boolean, preampDb: Float, bandLevelsDb: List<Float>) {
            vinylDspProcessor.updateDspConfig(
                enabled = enabled,
                preampDb = preampDb,
                bandLevelsDb = bandLevelsDb
            )
            exoPlayerInstance?.volume = 1.0f
        }

        @Volatile
        private var currentSpeedMultiplier: Float = 1.0f

        @Volatile
        private var currentPitchMultiplier: Float = 1.0f

        @OptIn(UnstableApi::class)
        fun updateEffectsState(
            balance: Float,
            tone: Float,
            bassDb: Float,
            midsDb: Float,
            trebleDb: Float,
            compressorAmount: Float,
            limitsEnabled: Boolean = false,
            effectsBypass: Boolean = false,
            monoEnabled: Boolean = false
        ) {
            vinylDspProcessor.updateEffectsConfig(
                balance = balance,
                tone = tone,
                bassDb = bassDb,
                midsDb = midsDb,
                trebleDb = trebleDb,
                compressorAmount = compressorAmount,
                limitsEnabled = limitsEnabled,
                effectsBypass = effectsBypass,
                monoEnabled = monoEnabled
            )
        }

        @OptIn(UnstableApi::class)
        fun setEffectsSpeedRpm(rpm: Int) {
            val ratio = when (rpm) {
                33 -> 33.3f / 45.0f
                78 -> 78.0f / 45.0f
                else -> 1.0f
            }
            currentSpeedMultiplier = ratio
            currentPitchMultiplier = ratio
            val player = exoPlayerInstance ?: return
            player.playbackParameters = PlaybackParameters(ratio, ratio)
        }

        @OptIn(UnstableApi::class)
        fun setToneSemitones(semitones: Int) {
            val clamped = semitones.coerceIn(-12, 12)
            val pitch = if (clamped == 0) 1.0f else 2.0f.pow(clamped / 12.0f)
            currentPitchMultiplier = pitch
            val player = exoPlayerInstance ?: return
            val currentSpeed = player.playbackParameters.speed.coerceAtLeast(0.5f)
            player.playbackParameters = PlaybackParameters(currentSpeed, pitch)
        }

        @OptIn(UnstableApi::class)
        fun setGaplessEnabled(enabled: Boolean) {
            gaplessEnabledFlag = enabled
            exoPlayerInstance?.pauseAtEndOfMediaItems = !enabled
        }

        @OptIn(UnstableApi::class)
        fun setRepeatOption(option: RepeatOption) {
            currentRepeatOption = option
            val player = exoPlayerInstance ?: return
            when (option) {
                RepeatOption.REPEAT_ALL_SONGS,
                RepeatOption.REPEAT_ALBUM -> {
                    player.repeatMode = Player.REPEAT_MODE_ALL
                }
                RepeatOption.REPEAT_SELECTED_TRACK -> {
                    player.repeatMode = Player.REPEAT_MODE_ONE
                }
                RepeatOption.DONT_REPEAT -> {
                    player.repeatMode = Player.REPEAT_MODE_OFF
                }
            }
        }

        fun updateActiveItemIndex(index: Int) {
            lastActiveItemIndex = index.coerceAtLeast(0)
        }

        /**
         * Handles widget button taps (`ACTION_PREV`, `ACTION_PLAY_PAUSE`, `ACTION_NEXT`,
         * `ACTION_TOGGLE_REPEAT`) directly on the running service or routes through the ViewModel listener.
         */
        fun handleWidgetAction(context: Context, action: String): Boolean {
            val appContext = context.applicationContext
            val listener = widgetActionListener
            if (listener != null) {
                listener.invoke(action)
                return true
            }
            val player = exoPlayerInstance ?: return false
            when (action) {
                com.example.widget.TurntableWidgetActions.ACTION_PREV -> {
                    if (player.currentPosition > 4000L) {
                        player.seekTo(0L)
                    } else if (player.hasPreviousMediaItem()) {
                        player.seekToPreviousMediaItem()
                    } else if (player.mediaItemCount > 0) {
                        player.seekTo(player.mediaItemCount - 1, 0L)
                    }
                }
                com.example.widget.TurntableWidgetActions.ACTION_PLAY_PAUSE -> {
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        player.play()
                    }
                }
                com.example.widget.TurntableWidgetActions.ACTION_NEXT -> {
                    if (player.hasNextMediaItem()) {
                        player.seekToNextMediaItem()
                    } else if (player.mediaItemCount > 0) {
                        player.seekTo(0, 0L)
                    }
                }
                com.example.widget.TurntableWidgetActions.ACTION_TOGGLE_REPEAT -> {
                    val nextRepeat = when (currentRepeatOption) {
                        RepeatOption.DONT_REPEAT -> RepeatOption.REPEAT_ALL_SONGS
                        RepeatOption.REPEAT_ALL_SONGS -> RepeatOption.REPEAT_SELECTED_TRACK
                        RepeatOption.REPEAT_SELECTED_TRACK -> RepeatOption.REPEAT_ALBUM
                        RepeatOption.REPEAT_ALBUM -> RepeatOption.DONT_REPEAT
                    }
                    setRepeatOption(nextRepeat)
                }
            }
            syncWidgetsFromPlayer(appContext, player)
            return true
        }

        private fun syncWidgetsFromPlayer(context: Context, player: ExoPlayer) {
            val appContext = context.applicationContext
            val existing = com.example.widget.TurntableWidgetRenderer.loadWidgetPlaybackSnapshot(appContext)
            val currentItem = player.currentMediaItem
            val meta = currentItem?.mediaMetadata
            val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: existing.title
            val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: existing.artist
            val album = meta?.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: existing.album
            val uriStr = currentItem?.localConfiguration?.uri?.toString() ?: existing.trackUriString
            val mediaId = currentItem?.mediaId?.toLongOrNull() ?: existing.trackId
            val dur = player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 200_000L
            val pos = player.currentPosition.coerceAtLeast(0L)
            val frac = (pos.toFloat() / dur.toFloat()).coerceIn(0.05f, 1f)

            val updatedSnapshot = existing.copy(
                trackId = mediaId,
                trackUriString = uriStr,
                artist = artist,
                title = title,
                album = album,
                isPlaying = player.isPlaying,
                repeatOption = currentRepeatOption,
                progressFraction = frac
            )
            com.example.widget.TurntableWidgetUpdater.updateAllWidgets(appContext, updatedSnapshot)
        }

        /**
         * Lightweight zero-polling sleep countdown hosted directly inside MediaSessionService.
         * Uses a single coroutine delay for the selected duration and smoothly pauses ExoPlayer
         * when the timer expires.
         */
        fun scheduleSleepTimer(minutes: Int) {
            sleepTimerJob?.cancel()
            if (minutes <= 0) {
                sleepTimerJob = null
                sleepTimerEndElapsedRealtimeMs = 0L
                return
            }
            val durationMs = minutes * 60_000L
            sleepTimerEndElapsedRealtimeMs = SystemClock.elapsedRealtime() + durationMs
            sleepTimerJob = sleepTimerScope.launch {
                delay(durationMs)
                sleepTimerEndElapsedRealtimeMs = 0L
                exoPlayerInstance?.pause()
                sleepTimerExpiredListener?.invoke()
            }
        }
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        activeServiceRef = WeakReference(this)
        powerManager = applicationContext.getSystemService(PowerManager::class.java)
        isScreenInteractive = powerManager?.isInteractive != false
        try {
            val screenFilter = IntentFilter().apply {
                addAction(Intent.ACTION_SCREEN_OFF)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            ContextCompat.registerReceiver(
                this,
                screenStateReceiver,
                screenFilter,
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            isScreenReceiverRegistered = true
        } catch (_: Exception) {
            isScreenReceiverRegistered = false
        }

        // Clean lock-screen & quick-settings MediaNotification provider
        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.app_name)
            .setNotificationId(NOTIFICATION_ID)
            .build().apply {
                setSmallIcon(R.mipmap.ic_launcher)
            }
        setMediaNotificationProvider(notificationProvider)

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(vinylDspProcessor))
                    .build()
            }
        }.setEnableAudioFloatOutput(true)

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build().apply {
                // Full unattenuated 1.0f output volume (no legacy audiofx OS headroom attenuation)
                volume = 1.0f
                // Automatic call pause/resume via AudioFocus & instant pause on headphone disconnect
                setAudioAttributes(audioAttributes, /* handleAudioFocus = */ true)
                setHandleAudioBecomingNoisy(true)
                pauseAtEndOfMediaItems = !gaplessEnabledFlag
                if (currentSpeedMultiplier != 1.0f || currentPitchMultiplier != 1.0f) {
                    playbackParameters = PlaybackParameters(currentSpeedMultiplier, currentPitchMultiplier)
                }
            }

        exoPlayerInstance = player
        setRepeatOption(currentRepeatOption)

        currentAudioSessionId = player.audioSessionId
        audioSessionListener?.invoke(currentAudioSessionId)
        val listener = object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                currentAudioSessionId = audioSessionId
                audioSessionListener?.invoke(audioSessionId)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    widgetMarqueeTick = 0
                }
                // Event-driven widget refresh on play/pause state change
                syncWidgetsFromPlayer(applicationContext, player)
                syncWidgetTickerState()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (isRewindingSingleTrackStop) return

                widgetMarqueeTick = 0
                if (currentRepeatOption == RepeatOption.DONT_REPEAT &&
                    reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO
                ) {
                    // In DON'T REPEAT mode, when the current track ends naturally, immediately pause
                    // and seek back to 0L on that same track rather than advancing to the next song.
                    val targetIndex = lastActiveItemIndex.coerceIn(
                        0,
                        (player.mediaItemCount - 1).coerceAtLeast(0)
                    )
                    isRewindingSingleTrackStop = true
                    try {
                        player.pause()
                        player.seekTo(targetIndex, 0L)
                    } finally {
                        isRewindingSingleTrackStop = false
                    }
                    syncWidgetsFromPlayer(applicationContext, player)
                    syncWidgetTickerState()
                    return
                }

                lastActiveItemIndex = player.currentMediaItemIndex.coerceAtLeast(0)
                syncWidgetsFromPlayer(applicationContext, player)
                syncWidgetTickerState()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED &&
                    currentRepeatOption == RepeatOption.DONT_REPEAT &&
                    player.mediaItemCount > 0
                ) {
                    // When the last track in the queue finishes naturally under REPEAT_MODE_OFF,
                    // pause and seek back to 0L on that same track.
                    val idx = player.currentMediaItemIndex.coerceIn(
                        0,
                        (player.mediaItemCount - 1).coerceAtLeast(0)
                    )
                    isRewindingSingleTrackStop = true
                    try {
                        player.pause()
                        player.seekTo(idx, 0L)
                    } finally {
                        isRewindingSingleTrackStop = false
                    }
                    syncWidgetsFromPlayer(applicationContext, player)
                    syncWidgetTickerState()
                }
            }
        }
        servicePlayerListener = listener
        player.addListener(listener)

        // PendingIntent so tapping the lock-screen or notification panel returns to MainActivity
        val sessionActivityIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            sessionActivityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = super.onStartCommand(intent, flags, startId)
        val action = intent?.action
        if (action != null && com.example.widget.TurntableWidgetUpdater.isWidgetTransportAction(action)) {
            handleWidgetAction(this, action)
        }
        return result
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null ||
            !player.playWhenReady ||
            player.mediaItemCount == 0 ||
            player.playbackState == Player.STATE_ENDED
        ) {
            stopSelf()
        }
    }

    private fun syncWidgetTickerState() {
        val player = exoPlayerInstance
        val interactive = isScreenInteractive && (powerManager?.isInteractive != false)
        if (player != null &&
            player.isPlaying &&
            interactive &&
            com.example.widget.TurntableWidgetUpdater.hasAnyPinnedWidgets(applicationContext)
        ) {
            startWidgetTicker()
        } else {
            stopWidgetTicker()
        }
    }

    private fun startWidgetTicker() {
        if (widgetTickerJob?.isActive == true) return
        widgetTickerJob = widgetTickerScope.launch {
            while (isActive) {
                delay(1000L)
                val player = exoPlayerInstance ?: break
                val interactive = isScreenInteractive && (powerManager?.isInteractive != false)
                if (!player.isPlaying || !interactive) break
                if (!com.example.widget.TurntableWidgetUpdater.hasAnyPinnedWidgets(applicationContext)) break

                val dur = player.duration.takeIf { it > 0 && it != C.TIME_UNSET } ?: 200_000L
                val pos = player.currentPosition.coerceAtLeast(0L)
                val frac = (pos.toFloat() / dur.toFloat()).coerceIn(0.02f, 1f)
                val meta = player.currentMediaItem?.mediaMetadata
                val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: ""
                val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: ""
                widgetMarqueeTick++

                com.example.widget.TurntableWidgetUpdater.partiallyUpdateLiveWidgets(
                    context = applicationContext,
                    progressFraction = frac,
                    artistOverride = artist,
                    titleOverride = title,
                    marqueeTick = widgetMarqueeTick
                )
            }
            widgetTickerJob = null
        }
    }

    private fun stopWidgetTicker() {
        widgetTickerJob?.cancel()
        widgetTickerJob = null
    }

    override fun onDestroy() {
        if (activeServiceRef?.get() === this) {
            activeServiceRef = null
        }
        stopWidgetTicker()
        widgetTickerScope.cancel()
        if (isScreenReceiverRegistered) {
            try {
                unregisterReceiver(screenStateReceiver)
            } catch (_: Exception) {
            }
            isScreenReceiverRegistered = false
        }
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        exoPlayerInstance = null
        mediaSession?.run {
            servicePlayerListener?.let { listener ->
                player.removeListener(listener)
            }
            servicePlayerListener = null
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
