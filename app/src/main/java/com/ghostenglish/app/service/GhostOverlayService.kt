package com.ghostenglish.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ghostenglish.app.MainActivity
import com.ghostenglish.app.R
import com.ghostenglish.app.audio.TtsSpeaker
import com.ghostenglish.app.data.PrefsManager
import com.ghostenglish.app.data.WordItem
import com.ghostenglish.app.data.WordRepository
import com.ghostenglish.app.widget.GhostWordWidgetProvider

class GhostOverlayService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private val handler = Handler(Looper.getMainLooper())
    private var screenReceiver: BroadcastReceiver? = null
    private var isReceiverRegistered = false
    private var isDragMode = false

    private val rotateWordRunnable = Runnable {
        if (isScreenInteractive() && PrefsManager.isOverlayEnabled(this)) {
            rotateToNextWord()
        }
    }

    private val revealTranslationRunnable = Runnable {
        revealTranslationNow()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
        registerScreenReceiver()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: ACTION_START_OVERLAY

        when (action) {
            ACTION_STOP_ALL -> {
                PrefsManager.setOverlayEnabled(this, false)
                PrefsManager.setAudioLoopRunning(this, false)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START_OVERLAY -> {
                PrefsManager.setOverlayEnabled(this, true)
                startAsForeground(WordRepository.getCurrentWord(this))
                attachOrUpdateOverlay(revealImmediately = !PrefsManager.isMysteryMode(this))
                scheduleNextRotation()
            }
            ACTION_REFRESH_STYLE -> {
                if (PrefsManager.isOverlayEnabled(this)) {
                    startAsForeground(WordRepository.getCurrentWord(this))
                    attachOrUpdateOverlay(revealImmediately = true)
                    scheduleNextRotation()
                } else if (!PrefsManager.isAudioLoopRunning(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_SPEAK -> {
                val word = WordRepository.getCurrentWord(this)
                startAsForeground(word)
                TtsSpeaker.speakEnglish(this, word.en)
            }
            ACTION_NEXT -> {
                rotateToNextWord()
            }
            ACTION_MASTER -> {
                val current = WordRepository.getCurrentWord(this)
                val next = WordRepository.markMastered(this, current.id)
                onWordChanged(next)
            }
            ACTION_START_AUDIO_LOOP -> {
                PrefsManager.setAudioLoopRunning(this, true)
                val current = WordRepository.getCurrentWord(this)
                startAsForeground(current)
                if (PrefsManager.isOverlayEnabled(this)) {
                    attachOrUpdateOverlay(revealImmediately = true)
                }
                runAudioLoopStep()
            }
            ACTION_STOP_AUDIO_LOOP -> {
                PrefsManager.setAudioLoopRunning(this, false)
                handler.removeCallbacksAndMessages(AUDIO_LOOP_TOKEN)
                TtsSpeaker.shutdown()
                if (!PrefsManager.isOverlayEnabled(this)) {
                    stopSelf()
                    return START_NOT_STICKY
                } else {
                    startAsForeground(WordRepository.getCurrentWord(this))
                }
            }
            ACTION_TOGGLE_DRAG_MODE -> {
                PrefsManager.setOverlayEnabled(this, true)
                isDragMode = !isDragMode
                startAsForeground(WordRepository.getCurrentWord(this))
                attachOrUpdateOverlay(revealImmediately = true)
            }
            ACTION_LOCK_POSITION -> {
                isDragMode = false
                if (PrefsManager.isOverlayEnabled(this)) {
                    startAsForeground(WordRepository.getCurrentWord(this))
                    attachOrUpdateOverlay(revealImmediately = !PrefsManager.isMysteryMode(this))
                }
            }
        }

        notifyUiUpdated()
        return START_STICKY
    }

    private fun startAsForeground(word: WordItem) {
        val notif = buildNotification(word)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun buildNotification(word: WordItem): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val speakIntent = servicePendingIntent(1, ACTION_SPEAK)
        val masterIntent = servicePendingIntent(2, ACTION_MASTER)
        val nextIntent = servicePendingIntent(3, ACTION_NEXT)
        val lockIntent = servicePendingIntent(4, ACTION_LOCK_POSITION)

        val phoneticPart = if (word.phonetic.isNotBlank()) " (${word.phonetic})" else ""
        val audioTag = if (PrefsManager.isAudioLoopRunning(this)) " • 🎧 Fone" else ""
        val todayCount = PrefsManager.getTodayCount(this)
        val dailyGoal = PrefsManager.getDailyGoal(this)
        val content = if (isDragMode) {
            "✋ Arraste a palavra na tela e toque em Travar"
        } else {
            "${word.en}$phoneticPart = ${word.pt}$audioTag"
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ghost_notif)
            .setContentTitle("👻 ${word.level} • Hoje: $todayCount/$dailyGoal")
            .setContentText(content)
            .setContentIntent(openAppIntent)
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)

        if (isDragMode) {
            builder.addAction(0, "🔒 Travar Posição", lockIntent)
        } else {
            builder.addAction(0, "🔊 Ouvir", speakIntent)
                .addAction(0, "✅ Já sei", masterIntent)
                .addAction(0, "⏭️ Próxima", nextIntent)
        }
        return builder.build()
    }

    private fun servicePendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(this, GhostOverlayService::class.java).apply { this.action = action }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            "GhostEnglish Palavras na Tela",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Mantém a palavra fantasma ativa com consumo mínimo"
            setShowBadge(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    private fun attachOrUpdateOverlay(revealImmediately: Boolean) {
        if (!PrefsManager.isOverlayEnabled(this) || !Settings.canDrawOverlays(this)) {
            removeOverlayView()
            return
        }

        val wm = windowManager ?: return
        val params = buildLayoutParams()

        if (overlayView == null) {
            overlayView = LayoutInflater.from(this).inflate(R.layout.layout_ghost_overlay, null)
            layoutParams = params
            try {
                wm.addView(overlayView, params)
            } catch (_: Exception) {
                overlayView = null
                return
            }
        } else {
            layoutParams = params
            try {
                wm.updateViewLayout(overlayView, params)
            } catch (_: Exception) {
            }
        }

        bindOverlayContent(WordRepository.getCurrentWord(this), revealImmediately)
    }

    private fun buildLayoutParams(): WindowManager.LayoutParams {
        val baseFlags = if (isDragMode) {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            baseFlags,
            PixelFormat.TRANSLUCENT
        )

        if (PrefsManager.isCustomPosEnabled(this) || isDragMode) {
            params.gravity = Gravity.TOP or Gravity.START
            params.x = PrefsManager.getCustomPosX(this)
            params.y = PrefsManager.getCustomPosY(this)
        } else {
            val pos = PrefsManager.getOverlayPosition(this)
            val (gravity, yOffset) = when (pos) {
                PrefsManager.POS_CENTER -> (Gravity.CENTER_VERTICAL or Gravity.CENTER_HORIZONTAL) to (-dp(110))
                PrefsManager.POS_BOTTOM -> (Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL) to dp(84)
                else -> (Gravity.TOP or Gravity.CENTER_HORIZONTAL) to dp(42)
            }
            params.gravity = gravity
            params.y = yOffset
        }
        return params
    }

    private fun attachDragTouchListener(view: View) {
        if (!isDragMode) {
            view.setOnTouchListener(null)
            return
        }
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f

        view.setOnTouchListener { _, event ->
            val p = layoutParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = p.x
                    initialY = p.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    p.x = (initialX + (event.rawX - initialTouchX).toInt()).coerceAtLeast(0)
                    p.y = (initialY + (event.rawY - initialTouchY).toInt()).coerceAtLeast(0)
                    try {
                        windowManager?.updateViewLayout(view, p)
                    } catch (_: Exception) {
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    PrefsManager.setCustomPos(this, p.x, p.y)
                    true
                }
                else -> false
            }
        }
    }

    private fun bindOverlayContent(word: WordItem, revealTranslation: Boolean) {
        val view = overlayView ?: return
        val container = view.findViewById<LinearLayout>(R.id.ghostContainer)
        val tvEnglish = view.findViewById<TextView>(R.id.tvGhostEnglish)
        val tvPhonetic = view.findViewById<TextView>(R.id.tvGhostPhonetic)
        val tvTranslation = view.findViewById<TextView>(R.id.tvGhostTranslation)
        val tvBadge = view.findViewById<TextView>(R.id.tvGhostBadge)

        val alpha = if (isDragMode) 0.95f else PrefsManager.getOverlayAlpha(this)
        val pillStyle = PrefsManager.isOverlayPillStyle(this)

        container.alpha = alpha
        if (isDragMode) {
            container.setBackgroundResource(R.drawable.bg_ghost_pill_drag)
            container.setPadding(dp(16), dp(8), dp(16), dp(8))
        } else if (pillStyle) {
            container.setBackgroundResource(R.drawable.bg_ghost_pill)
            container.setPadding(dp(16), dp(8), dp(16), dp(8))
        } else {
            container.background = null
            container.setPadding(dp(8), dp(4), dp(8), dp(4))
        }
        attachDragTouchListener(view)

        tvBadge.text = word.level
        tvEnglish.text = word.en

        if (word.phonetic.isNotBlank()) {
            tvPhonetic.visibility = View.VISIBLE
            tvPhonetic.text = "· ${word.phonetic}"
        } else {
            tvPhonetic.visibility = View.GONE
        }

        handler.removeCallbacks(revealTranslationRunnable)
        if (revealTranslation || !PrefsManager.isMysteryMode(this)) {
            tvTranslation.text = word.pt
            tvTranslation.alpha = 1f
        } else {
            tvTranslation.text = "..."
            tvTranslation.alpha = 0.65f
            if (isScreenInteractive()) {
                handler.postDelayed(revealTranslationRunnable, 5_000L)
            }
        }
    }

    private fun revealTranslationNow() {
        val view = overlayView ?: return
        val word = WordRepository.getCurrentWord(this)
        val tvTranslation = view.findViewById<TextView>(R.id.tvGhostTranslation)
        tvTranslation.text = word.pt
        tvTranslation.animate().alpha(1f).setDuration(350L).start()
    }

    private fun rotateToNextWord() {
        val next = WordRepository.pickNextWord(this)
        onWordChanged(next)
    }

    private fun onWordChanged(word: WordItem) {
        startAsForeground(word)
        attachOrUpdateOverlay(revealImmediately = !PrefsManager.isMysteryMode(this))
        scheduleNextRotation()
        GhostWordWidgetProvider.updateAllWidgets(this)
        notifyUiUpdated()
    }

    private fun scheduleNextRotation() {
        handler.removeCallbacks(rotateWordRunnable)
        val intervalSec = PrefsManager.getIntervalSeconds(this)
        if (intervalSec > 0 && PrefsManager.isOverlayEnabled(this) && isScreenInteractive()) {
            handler.postDelayed(rotateWordRunnable, intervalSec * 1000L)
        }
    }

    private fun runAudioLoopStep() {
        if (!PrefsManager.isAudioLoopRunning(this)) return
        val word = WordRepository.pickNextWord(this)
        startAsForeground(word)
        if (PrefsManager.isOverlayEnabled(this)) {
            attachOrUpdateOverlay(revealImmediately = true)
        }
        GhostWordWidgetProvider.updateAllWidgets(this)
        notifyUiUpdated()

        TtsSpeaker.speakEnglish(this, word.en) {
            if (!PrefsManager.isAudioLoopRunning(this)) return@speakEnglish
            handler.postAtTime({
                if (!PrefsManager.isAudioLoopRunning(this)) return@postAtTime
                TtsSpeaker.speakPortuguese(this, word.pt) {
                    if (!PrefsManager.isAudioLoopRunning(this)) return@speakPortuguese
                    handler.postAtTime({
                        runAudioLoopStep()
                    }, AUDIO_LOOP_TOKEN, android.os.SystemClock.uptimeMillis() + 2200L)
                }
            }, AUDIO_LOOP_TOKEN, android.os.SystemClock.uptimeMillis() + 1800L)
        }
    }

    private fun registerScreenReceiver() {
        if (isReceiverRegistered) return
        screenReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    Intent.ACTION_SCREEN_OFF -> {
                        handler.removeCallbacks(rotateWordRunnable)
                        handler.removeCallbacks(revealTranslationRunnable)
                    }
                    Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                        if (PrefsManager.isOverlayEnabled(this@GhostOverlayService)) {
                            if (intent.action == Intent.ACTION_USER_PRESENT) {
                                rotateToNextWord()
                            } else {
                                scheduleNextRotation()
                            }
                        }
                    }
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        isReceiverRegistered = true
    }

    private fun isScreenInteractive(): Boolean {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        return pm.isInteractive
    }

    private fun removeOverlayView() {
        val view = overlayView ?: return
        try {
            windowManager?.removeViewImmediate(view)
        } catch (_: Exception) {
        } finally {
            overlayView = null
        }
    }

    private fun notifyUiUpdated() {
        sendBroadcast(Intent(ACTION_STATE_UPDATED).setPackage(packageName))
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (isReceiverRegistered && screenReceiver != null) {
            try {
                unregisterReceiver(screenReceiver)
            } catch (_: Exception) {
            }
            isReceiverRegistered = false
        }
        removeOverlayView()
        PrefsManager.setAudioLoopRunning(this, false)
        TtsSpeaker.shutdown()
        notifyUiUpdated()
        super.onDestroy()
    }

    companion object {
        const val CHANNEL_ID = "ghost_overlay_channel"
        const val NOTIF_ID = 4479
        const val AUDIO_LOOP_TOKEN = "audio_loop"

        const val ACTION_START_OVERLAY = "com.ghostenglish.app.START_OVERLAY"
        const val ACTION_REFRESH_STYLE = "com.ghostenglish.app.REFRESH_STYLE"
        const val ACTION_STOP_ALL = "com.ghostenglish.app.STOP_ALL"
        const val ACTION_SPEAK = "com.ghostenglish.app.SPEAK"
        const val ACTION_NEXT = "com.ghostenglish.app.NEXT"
        const val ACTION_MASTER = "com.ghostenglish.app.MASTER"
        const val ACTION_START_AUDIO_LOOP = "com.ghostenglish.app.START_AUDIO_LOOP"
        const val ACTION_STOP_AUDIO_LOOP = "com.ghostenglish.app.STOP_AUDIO_LOOP"
        const val ACTION_TOGGLE_DRAG_MODE = "com.ghostenglish.app.TOGGLE_DRAG_MODE"
        const val ACTION_LOCK_POSITION = "com.ghostenglish.app.LOCK_POSITION"
        const val ACTION_STATE_UPDATED = "com.ghostenglish.app.STATE_UPDATED"

        fun sendCommand(context: Context, action: String) {
            val intent = Intent(context, GhostOverlayService::class.java).apply { this.action = action }
            if (action == ACTION_START_OVERLAY || action == ACTION_START_AUDIO_LOOP || action == ACTION_TOGGLE_DRAG_MODE) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }
    }
}
