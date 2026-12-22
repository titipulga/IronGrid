package com.irongrid.app.timer

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import com.irongrid.app.IronGridApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Keeps the rest timer alive while the screen is off and shows it in the notification shade. */
class RestTimerService : Service() {
    private val scope = CoroutineScope(Dispatchers.Main.immediate)
    private var observer: Job? = null
    private lateinit var wakeLock: PowerManager.WakeLock
    private val timer: RestTimer get() = (application as IronGridApp).container.restTimer

    override fun onCreate() {
        super.onCreate()
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "IronGrid:RestTimer")
            .apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_MINUS -> timer.adjust(-15)
            ACTION_PLUS -> timer.adjust(30)
            ACTION_SKIP -> timer.skip()
        }
        // The system requires startForeground after every startForegroundService, even if the timer already ended.
        show(timer.state.value ?: RestTimerState(0, 0))
        if (observer == null) {
            observer = scope.launch {
                timer.state.collect { state ->
                    if (state == null) {
                        ServiceCompat.stopForeground(this@RestTimerService, ServiceCompat.STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        wakeLock.acquire(state.remainingMillis() + WAKE_LOCK_MARGIN_MS)
                        show(state)
                    }
                }
            }
        }
        return START_NOT_STICKY
    }

    private fun show(state: RestTimerState) {
        val type = if (Build.VERSION.SDK_INT >= 34) ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE else 0
        ServiceCompat.startForeground(
            this,
            RestTimerNotifications.RUNNING_ID,
            RestTimerNotifications.running(this, state),
            type,
        )
    }

    override fun onDestroy() {
        scope.cancel()
        if (wakeLock.isHeld) wakeLock.release()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_MINUS = "com.irongrid.app.REST_MINUS"
        const val ACTION_PLUS = "com.irongrid.app.REST_PLUS"
        const val ACTION_SKIP = "com.irongrid.app.REST_SKIP"
        private const val WAKE_LOCK_MARGIN_MS = 5_000L

        fun intent(context: Context) = Intent(context, RestTimerService::class.java)
    }
}
