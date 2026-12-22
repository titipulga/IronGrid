package com.irongrid.app.timer

import android.content.Context
import android.os.SystemClock
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [endsAt] is based on [SystemClock.elapsedRealtime], so changing the clock has no effect. */
data class RestTimerState(val endsAt: Long, val totalMillis: Long) {
    fun remainingMillis(now: Long = SystemClock.elapsedRealtime()): Long = (endsAt - now).coerceAtLeast(0)
}

/**
 * Single source of truth for the rest timer. [RestTimerService] only keeps the process awake and
 * mirrors the state in a notification, the countdown itself works without it.
 */
class RestTimer(private val context: Context, private val scope: CoroutineScope) {
    private val _state = MutableStateFlow<RestTimerState?>(null)
    val state: StateFlow<RestTimerState?> = _state.asStateFlow()

    private var countdown: Job? = null

    fun start(seconds: Int) {
        val total = seconds * 1000L
        run(RestTimerState(SystemClock.elapsedRealtime() + total, total))
        // Rejected if the app is not in the foreground; the timer then runs without a notification.
        runCatching { ContextCompat.startForegroundService(context, RestTimerService.intent(context)) }
    }

    fun adjust(deltaSeconds: Int) {
        val current = _state.value ?: return
        val delta = deltaSeconds * 1000L
        val remaining = current.remainingMillis() + delta
        if (remaining <= 0) skip()
        else run(RestTimerState(SystemClock.elapsedRealtime() + remaining, maxOf(current.totalMillis + delta, remaining)))
    }

    fun skip() {
        countdown?.cancel()
        _state.value = null
    }

    private fun run(state: RestTimerState) {
        countdown?.cancel()
        _state.value = state
        countdown = scope.launch {
            delay(state.remainingMillis())
            RestTimerNotifications.signalFinished(context)
            _state.value = null
        }
    }
}
