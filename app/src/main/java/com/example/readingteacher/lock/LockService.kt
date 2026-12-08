package com.example.readingteacher.lock

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.readingteacher.MainActivity
import com.example.readingteacher.R
import com.example.readingteacher.audio.SpeechPlayer
import com.example.readingteacher.data.AppLanguage
import com.example.readingteacher.data.AppSettings
import com.example.readingteacher.ui.lock.LockScreen
import com.example.readingteacher.ui.theme.ReadingTeacherTheme

/**
 * Counts screen-on time and shows the [LockOverlay] every N minutes.
 * The countdown pauses while the screen is off and restarts after each unlock.
 */
class LockService : Service() {
    private lateinit var settings: AppSettings
    private lateinit var speech: SpeechPlayer
    private lateinit var overlay: LockOverlay
    private val handler = Handler(Looper.getMainLooper())

    private var timerStarted = false
    private var remainingMs = 0L
    private var resumedAt: Long? = null
    private val fireLock = Runnable {
        resumedAt = null
        remainingMs = 0
        showLock()
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_OFF -> pauseTimer()
                Intent.ACTION_SCREEN_ON -> resumeTimer()
            }
        }
    }

    /** Context for text the child or parent sees, in the chosen alphabet's language (it may change any time). */
    private val ui: Context get() = AppLanguage.wrap(this)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        settings = AppSettings(this)
        speech = SpeechPlayer(this)
        overlay = LockOverlay(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startInForeground()
        when (intent?.action) {
            ACTION_LOCK_NOW -> {
                pauseTimer()
                showLock()
            }
            ACTION_RESCHEDULE -> {
                updateNotification()
                if (!overlay.isShowing) resetTimer()
            }
            else -> { // ACTION_START, or a restart by the system.
                if (!settings.lockEnabled && !overlay.isShowing) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (!timerStarted && !overlay.isShowing) resetTimer()
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        unregisterReceiver(screenReceiver)
        overlay.hide()
        speech.release()
        super.onDestroy()
    }

    private fun showLock() {
        if (overlay.isShowing) return
        if (!Permissions.canDrawOverlays(this)) {
            resetTimer()
            return
        }
        val alphabet = settings.alphabet
        val difficulty = settings.difficulty
        val repeatSeconds = settings.promptRepeatSeconds
        speech.alphabet = alphabet
        overlay.show(ui) {
            ReadingTeacherTheme {
                LockScreen(
                    alphabet = alphabet,
                    difficulty = difficulty,
                    promptRepeatSeconds = repeatSeconds,
                    speech = speech,
                    onUnlocked = { solved -> handler.post { onUnlocked(solved) } },
                )
            }
        }
    }

    private fun onUnlocked(solved: Boolean) {
        overlay.hide()
        if (solved) settings.recordSuccessfulUnlock()
        if (settings.lockEnabled) {
            resetTimer()
        } else {
            stopSelf()
        }
    }

    private fun resetTimer() {
        handler.removeCallbacks(fireLock)
        timerStarted = true
        resumedAt = null
        remainingMs = settings.intervalMinutes * 60_000L
        if (getSystemService(PowerManager::class.java).isInteractive) resumeTimer()
    }

    private fun resumeTimer() {
        if (!timerStarted || overlay.isShowing || resumedAt != null || !settings.lockEnabled) return
        resumedAt = SystemClock.elapsedRealtime()
        handler.postDelayed(fireLock, remainingMs)
    }

    private fun pauseTimer() {
        resumedAt?.let { remainingMs = (remainingMs - (SystemClock.elapsedRealtime() - it)).coerceAtLeast(0) }
        resumedAt = null
        handler.removeCallbacks(fireLock)
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, ui.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, buildNotification())
        }
    }

    private fun updateNotification() {
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification() = NotificationCompat.Builder(this, CHANNEL_ID)
        .setSmallIcon(R.drawable.ic_stat_star)
        .setContentTitle(ui.getString(R.string.notification_title))
        .setContentText(ui.getString(R.string.notification_text, settings.intervalMinutes))
        .setOngoing(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
            )
        )
        .build()

    companion object {
        private const val ACTION_START = "com.example.readingteacher.action.START"
        private const val ACTION_RESCHEDULE = "com.example.readingteacher.action.RESCHEDULE"
        private const val ACTION_LOCK_NOW = "com.example.readingteacher.action.LOCK_NOW"
        private const val CHANNEL_ID = "lock_timer"
        private const val NOTIFICATION_ID = 1

        /** Starts the countdown if it isn't running yet. */
        fun start(context: Context) = send(context, ACTION_START)

        /** Restarts the countdown, e.g. after the interval changed. */
        fun reschedule(context: Context) = send(context, ACTION_RESCHEDULE)

        fun lockNow(context: Context) = send(context, ACTION_LOCK_NOW)

        fun stop(context: Context) {
            context.stopService(Intent(context, LockService::class.java))
        }

        private fun send(context: Context, action: String) {
            ContextCompat.startForegroundService(context, Intent(context, LockService::class.java).setAction(action))
        }
    }
}
