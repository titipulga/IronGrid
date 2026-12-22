package com.irongrid.app.timer

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.irongrid.app.MainActivity
import com.irongrid.app.R

object RestTimerNotifications {
    const val RUNNING_ID = 1
    private const val FINISHED_ID = 2
    private const val CHANNEL_RUNNING = "rest_running"
    private const val CHANNEL_FINISHED = "rest_finished"
    private const val FINISHED_TIMEOUT_MS = 60_000L

    fun createChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_RUNNING,
                context.getString(R.string.channel_rest_running),
                NotificationManager.IMPORTANCE_LOW,
            ).apply { setShowBadge(false) },
        )
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_FINISHED,
                context.getString(R.string.channel_rest_finished),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                setShowBadge(false)
                // The app vibrates itself so that it also works without notification permission.
                enableVibration(false)
            },
        )
    }

    fun running(context: Context, state: RestTimerState): Notification =
        NotificationCompat.Builder(context, CHANNEL_RUNNING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.rest_running))
            .setContentIntent(openApp(context))
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STOPWATCH)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setWhen(System.currentTimeMillis() + state.remainingMillis())
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .addAction(0, context.getString(R.string.rest_minus_15), action(context, RestTimerService.ACTION_MINUS))
            .addAction(0, context.getString(R.string.rest_plus_30), action(context, RestTimerService.ACTION_PLUS))
            .addAction(0, context.getString(R.string.rest_skip), action(context, RestTimerService.ACTION_SKIP))
            .build()

    fun signalFinished(context: Context) {
        vibrate(context)
        val allowed = Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        NotificationManagerCompat.from(context).notify(
            FINISHED_ID,
            NotificationCompat.Builder(context, CHANNEL_FINISHED)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.rest_finished))
                .setContentText(context.getString(R.string.rest_finished_text))
                .setContentIntent(openApp(context))
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setTimeoutAfter(FINISHED_TIMEOUT_MS)
                .setAutoCancel(true)
                .build(),
        )
    }

    fun cancelFinished(context: Context) = NotificationManagerCompat.from(context).cancel(FINISHED_ID)

    private fun vibrate(context: Context) {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            context.getSystemService(VibratorManager::class.java).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        val effect = VibrationEffect.createWaveform(longArrayOf(0, 180, 120, 180), -1)
        // Alarm usage, otherwise the system suppresses vibration while the screen is off.
        if (Build.VERSION.SDK_INT >= 33) {
            vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(effect, AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build())
        }
    }

    private fun openApp(context: Context): PendingIntent = PendingIntent.getActivity(
        context,
        0,
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
        PendingIntent.FLAG_IMMUTABLE,
    )

    private fun action(context: Context, name: String): PendingIntent = PendingIntent.getService(
        context,
        0,
        RestTimerService.intent(context).setAction(name),
        PendingIntent.FLAG_IMMUTABLE,
    )
}
