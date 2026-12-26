package com.example.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes as PlatformAudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.data.model.AudioFxConfig
import com.example.diagnostics.CrashReportManager
import com.example.diagnostics.FeedbackReportBuilder
import com.example.diagnostics.GitHubAutoIssueReporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground background audio service using Media3 ExoPlayer + MediaSessionService.
 * Optimized for Android car head units (Unisoc/Spreadtrum SC9863A, SPRD s9863a1h10_Natv,
 * XYAuto / Topway / FYT) with:
 * 1. Explicit AudioManager.AUDIOFOCUS_GAIN (USAGE_MEDIA) so the MCU amp switches cleanly
 *    from the native FM tuner to Android audio without overlapping sound.
 * 2. Active MediaSession via ForwardingPlayer so steering-wheel controls (SWC: Next, Prev,
 *    Play/Pause, Stop) switch radio stations cleanly.
 * 3. Clean pause on ACC OFF (ACTION_SCREEN_OFF) and automatic stream reconnect on ACC ON
 *    (ACTION_SCREEN_ON) or network recovery (ConnectivityManager.NetworkCallback).
 */
@UnstableApi
class RadioPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null
    private val dspProcessor = RadioDspAudioProcessor()
    private var effectsController: AudioEffectsController? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Main.immediate +
            GitHubAutoIssueReporter.coroutineExceptionHandler,
    )

    private var lastAudioSessionId: Int = 0
    private var hasStartedPlayback: Boolean = false

    // Explicit MCU AudioFocus state
    private var audioManager: AudioManager? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var hasAudioFocus: Boolean = false
    private var pausedByTransientFocus: Boolean = false

    // ACC OFF / Deep Sleep & Network recovery state
    private var userWantsPlayback: Boolean = false
    private var pausedBySleep: Boolean = false
    private var pendingReconnectOnNetwork: Boolean = false
    private var screenStateReceiver: BroadcastReceiver? = null
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        mainHandler.post {
            val player = exoPlayer ?: return@post
            when (focusChange) {
                AudioManager.AUDIOFOCUS_GAIN -> {
                    hasAudioFocus = true
                    player.volume = FULL_VOLUME
                    if (pausedByTransientFocus) {
                        pausedByTransientFocus = false
                        if (userWantsPlayback && !pausedBySleep && player.currentMediaItem != null) {
                            player.prepare()
                            player.play()
                        }
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    // Gently lower radio volume for GPS voice prompts or chimes
                    player.volume = DUCK_VOLUME
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    hasAudioFocus = false
                    if (player.playWhenReady) {
                        pausedByTransientFocus = true
                        player.pause()
                    }
                }
                AudioManager.AUDIOFOCUS_LOSS -> {
                    // Another app (e.g. native FM radio or phone call) permanently took focus
                    hasAudioFocus = false
                    pausedByTransientFocus = false
                    pausedBySleep = false
                    pendingReconnectOnNetwork = false
                    userWantsPlayback = false
                    player.volume = FULL_VOLUME
                    player.pause()
                    abandonMcuAudioFocus()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        runCatching { createNotificationChannel() }
        audioManager = getSystemService(AudioManager::class.java)
        connectivityManager = getSystemService(ConnectivityManager::class.java)

        if (!CrashReportManager.isSafeModeActive()) {
            effectsController = AudioEffectsController(this)
        }
        dspProcessor.updateConfig(AudioEngineBridge.config.value)

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("MiRADIO/1.0 (Android; Media3)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(7_000)
            .setReadTimeoutMs(10_000)

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false) // Ensure 16-bit PCM path for universal Mono/Stereo DSP
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .build()
            }
        }

        // handleAudioFocus = false because this service explicitly manages AUDIOFOCUS_GAIN
        // for automotive MCUs (TDA7388/7851 on SPRD s9863a1h10_Natv) without double-requests.
        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, false)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exoPlayer = player

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                lastAudioSessionId = audioSessionId
                if (hasStartedPlayback && audioSessionId > 0) {
                    dispatchEffectsAttach(audioSessionId, AudioEngineBridge.config.value)
                }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (playWhenReady) {
                    userWantsPlayback = true
                    pausedBySleep = false
                    pausedByTransientFocus = false
                    val granted = requestMcuAudioFocus()
                    if (!granted) {
                        FeedbackReportBuilder.logEvent("AudioFocus", "MCU no concedió foco AUDIOFOCUS_GAIN")
                    }
                } else if (reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY) {
                    userWantsPlayback = false
                    abandonMcuAudioFocus()
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    hasStartedPlayback = true
                    pendingReconnectOnNetwork = false
                    val sessionId = player.audioSessionId
                    lastAudioSessionId = sessionId
                    if (sessionId > 0) {
                        dispatchEffectsAttach(sessionId, AudioEngineBridge.config.value)
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                val isNetworkError = error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT ||
                    error.errorCode == PlaybackException.ERROR_CODE_IO_UNSPECIFIED
                if (isNetworkError && userWantsPlayback && !pausedBySleep) {
                    pendingReconnectOnNetwork = true
                }
            }
        })

        // Wrap ExoPlayer so steering-wheel buttons (SWC) switch stations reliably
        val sessionPlayer = AutomotiveForwardingPlayer(
            delegate = player,
            onBeforePlay = {
                userWantsPlayback = true
                pausedBySleep = false
                pausedByTransientFocus = false
                requestMcuAudioFocus()
            },
            onAfterPauseOrStop = {
                userWantsPlayback = false
                pausedBySleep = false
                pausedByTransientFocus = false
                pendingReconnectOnNetwork = false
                abandonMcuAudioFocus()
            },
        )

        // Collect on Dispatchers.Main.immediate so player.audioSessionId is never read off-thread.
        // Only attach hardware AudioFX after actual playback starts (prevents cold-launch HAL crashes).
        serviceScope.launch {
            AudioEngineBridge.config.collect { fxConfig ->
                dspProcessor.updateConfig(fxConfig)
                if (hasStartedPlayback) {
                    val sessionId = player.audioSessionId.takeIf { it > 0 } ?: lastAudioSessionId
                    if (sessionId > 0) {
                        dispatchEffectsAttach(sessionId, fxConfig)
                    }
                }
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(sessionActivity)
            .build()

        CarPlaybackBridge.registerServiceAudioFocusReleaser {
            mainHandler.post { pauseAndReleaseFocusForNativeFm() }
        }

        registerAccSleepReceiver()
        registerNetworkRecoveryCallback()
    }

    private fun pauseAndReleaseFocusForNativeFm() {
        userWantsPlayback = false
        pausedBySleep = false
        pausedByTransientFocus = false
        pendingReconnectOnNetwork = false
        exoPlayer?.let { p ->
            p.volume = FULL_VOLUME
            p.pause()
        }
        abandonMcuAudioFocus()
    }

    private fun requestMcuAudioFocus(): Boolean {
        val am = audioManager ?: return false
        if (hasAudioFocus) return true

        val result = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = PlatformAudioAttributes.Builder()
                    .setUsage(PlatformAudioAttributes.USAGE_MEDIA)
                    .setContentType(PlatformAudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = audioFocusRequest ?: AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setWillPauseWhenDucked(false)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener, mainHandler)
                    .build()
                    .also { audioFocusRequest = it }
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN,
                )
            }
        }.getOrDefault(AudioManager.AUDIOFOCUS_REQUEST_FAILED)

        val granted = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        hasAudioFocus = granted
        if (granted) {
            exoPlayer?.volume = FULL_VOLUME
        }
        return granted
    }

    private fun abandonMcuAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusChangeListener)
            }
        }
        hasAudioFocus = false
    }

    private fun registerAccSleepReceiver() {
        if (screenStateReceiver != null) return
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> handleAccOffSleep()
                    Intent.ACTION_SCREEN_ON -> handleAccOnWake()
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        runCatching {
            ContextCompat.registerReceiver(this, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
            screenStateReceiver = receiver
        }
    }

    private fun handleAccOffSleep() {
        val player = exoPlayer ?: return
        if (player.playWhenReady || player.isPlaying || pendingReconnectOnNetwork) {
            pausedBySleep = true
            pendingReconnectOnNetwork = false
            FeedbackReportBuilder.logEvent("ACC", "Suspensión / pantalla apagada: pausa limpia y liberación de foco MCU")
            player.pause()
            abandonMcuAudioFocus()
        }
    }

    private fun handleAccOnWake() {
        val player = exoPlayer ?: return
        if (!pausedBySleep) return
        pausedBySleep = false
        if (!userWantsPlayback || player.currentMediaItem == null) return

        if (isNetworkConnected()) {
            FeedbackReportBuilder.logEvent("ACC", "Encendido / pantalla activa: reconectando emisión automáticamente")
            requestMcuAudioFocus()
            player.prepare()
            player.play()
        } else {
            pendingReconnectOnNetwork = true
            FeedbackReportBuilder.logEvent("ACC", "Encendido sin red aún: esperando Wi-Fi/datos para reanudar")
        }
    }

    private fun registerNetworkRecoveryCallback() {
        val cm = connectivityManager ?: return
        if (networkCallback != null) return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                mainHandler.post {
                    val player = exoPlayer ?: return@post
                    if ((userWantsPlayback && player.playWhenReady) || pausedBySleep) {
                        if (!isNetworkConnected()) {
                            pendingReconnectOnNetwork = true
                        }
                    }
                }
            }

            override fun onAvailable(network: Network) {
                mainHandler.post {
                    val player = exoPlayer ?: return@post
                    val needsResume = pendingReconnectOnNetwork ||
                        (userWantsPlayback && !pausedBySleep && player.playerError != null)
                    if (needsResume && !pausedBySleep && userWantsPlayback && player.currentMediaItem != null) {
                        pendingReconnectOnNetwork = false
                        FeedbackReportBuilder.logEvent("Network", "Red recuperada: reanudando streaming")
                        requestMcuAudioFocus()
                        player.prepare()
                        player.play()
                    }
                }
            }
        }
        runCatching {
            cm.registerDefaultNetworkCallback(callback)
            networkCallback = callback
        }
    }

    private fun isNetworkConnected(): Boolean {
        val cm = connectivityManager ?: return false
        return runCatching {
            val active = cm.activeNetwork ?: return@runCatching false
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    private fun dispatchEffectsAttach(sessionId: Int, fxConfig: AudioFxConfig) {
        if (CrashReportManager.isSafeModeActive()) return
        val controller = effectsController ?: return
        serviceScope.launch(Dispatchers.IO) {
            runCatching { controller.attach(sessionId, fxConfig) }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = exoPlayer
        if (player == null || (!player.playWhenReady && !pausedBySleep) || player.playbackState == ExoPlayer.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        CarPlaybackBridge.clearServiceAudioFocusReleaser()
        screenStateReceiver?.let { receiver ->
            runCatching { unregisterReceiver(receiver) }
            screenStateReceiver = null
        }
        networkCallback?.let { callback ->
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
            networkCallback = null
        }
        mainHandler.removeCallbacksAndMessages(null)
        abandonMcuAudioFocus()
        serviceScope.cancel()
        effectsController?.shutdown()
        effectsController = null
        mediaSession?.run {
            runCatching { release() }
            mediaSession = null
        }
        exoPlayer?.run {
            runCatching { release() }
            exoPlayer = null
        }
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    /**
     * ForwardingPlayer exposing Next/Previous station commands to MediaSession
     * so steering-wheel buttons (SWC) switch stations directly in Mi RADIO.
     */
    private class AutomotiveForwardingPlayer(
        delegate: Player,
        private val onBeforePlay: () -> Unit,
        private val onAfterPauseOrStop: () -> Unit,
    ) : ForwardingPlayer(delegate) {

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands().buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                )
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun hasNextMediaItem(): Boolean = true

        override fun hasPreviousMediaItem(): Boolean = true

        override fun play() {
            onBeforePlay()
            super.play()
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (playWhenReady) {
                onBeforePlay()
            } else {
                onAfterPauseOrStop()
            }
            super.setPlayWhenReady(playWhenReady)
        }

        override fun pause() {
            onAfterPauseOrStop()
            super.pause()
        }

        override fun stop() {
            onAfterPauseOrStop()
            super.stop()
        }

        override fun seekToNext() {
            if (!CarPlaybackBridge.dispatchNextStation()) {
                super.seekToNext()
            }
        }

        override fun seekToNextMediaItem() {
            if (!CarPlaybackBridge.dispatchNextStation()) {
                super.seekToNextMediaItem()
            }
        }

        override fun seekToPrevious() {
            if (!CarPlaybackBridge.dispatchPreviousStation()) {
                super.seekToPrevious()
            }
        }

        override fun seekToPreviousMediaItem() {
            if (!CarPlaybackBridge.dispatchPreviousStation()) {
                super.seekToPreviousMediaItem()
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "onda_libre_playback"
        private const val FULL_VOLUME = 1.0f
        private const val DUCK_VOLUME = 0.3f
    }
}
