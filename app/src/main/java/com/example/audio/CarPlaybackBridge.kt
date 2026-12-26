package com.example.audio

/**
 * Lightweight in-process bridge between RadioPlaybackService (MediaSession/ForwardingPlayer
 * receiving steering-wheel controls) and RadioViewModel (station list cycling),
 * plus explicit AudioFocus release before handing over to the car's native FM tuner.
 */
object CarPlaybackBridge {

    @Volatile
    private var onNextStationCallback: (() -> Unit)? = null

    @Volatile
    private var onPreviousStationCallback: (() -> Unit)? = null

    @Volatile
    private var onPauseAndAbandonFocusCallback: (() -> Unit)? = null

    fun registerStationCallbacks(
        onNext: () -> Unit,
        onPrevious: () -> Unit,
    ) {
        onNextStationCallback = onNext
        onPreviousStationCallback = onPrevious
    }

    fun clearStationCallbacks() {
        onNextStationCallback = null
        onPreviousStationCallback = null
    }

    fun registerServiceAudioFocusReleaser(onPauseAndAbandon: () -> Unit) {
        onPauseAndAbandonFocusCallback = onPauseAndAbandon
    }

    fun clearServiceAudioFocusReleaser() {
        onPauseAndAbandonFocusCallback = null
    }

    fun dispatchNextStation(): Boolean {
        val cb = onNextStationCallback ?: return false
        cb.invoke()
        return true
    }

    fun dispatchPreviousStation(): Boolean {
        val cb = onPreviousStationCallback ?: return false
        cb.invoke()
        return true
    }

    fun requestPauseAndAbandonFocus() {
        onPauseAndAbandonFocusCallback?.invoke()
    }
}
