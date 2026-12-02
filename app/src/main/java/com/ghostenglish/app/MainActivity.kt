package com.ghostenglish.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.ghostenglish.app.audio.TtsSpeaker
import com.ghostenglish.app.data.PrefsManager
import com.ghostenglish.app.data.WordRepository
import com.ghostenglish.app.databinding.ActivityMainBinding
import com.ghostenglish.app.quiz.QuizScheduler
import com.ghostenglish.app.service.GhostOverlayService
import com.ghostenglish.app.widget.GhostWordWidgetProvider

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var suppressListeners = false

    private val overlayPermLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        if (Settings.canDrawOverlays(this)) {
            PrefsManager.setOverlayEnabled(this, true)
            GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_START_OVERLAY)
            Toast.makeText(this, "Palavras fantasma ativadas!", Toast.LENGTH_SHORT).show()
        } else {
            PrefsManager.setOverlayEnabled(this, false)
            Toast.makeText(this, "Permissão 'Sobrepor a outros apps' necessária", Toast.LENGTH_LONG).show()
        }
        syncUiFromState()
    }

    private val notifPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (!granted) {
            Toast.makeText(this, "Ative notificações para receber o Quiz rápido", Toast.LENGTH_SHORT).show()
        }
    }

    private val stateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            syncUiFromState()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        requestNotificationPermissionIfNeeded()
        if (PrefsManager.isQuizEnabled(this)) {
            QuizScheduler.schedule(this)
        }

        setupListeners()
        syncUiFromState()
    }

    override fun onResume() {
        super.onResume()
        ContextCompat.registerReceiver(
            this,
            stateReceiver,
            IntentFilter(GhostOverlayService.ACTION_STATE_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        if (PrefsManager.isOverlayEnabled(this) && !Settings.canDrawOverlays(this)) {
            PrefsManager.setOverlayEnabled(this, false)
        }
        syncUiFromState()
    }

    override fun onPause() {
        try {
            unregisterReceiver(stateReceiver)
        } catch (_: Exception) {
        }
        super.onPause()
    }

    private fun setupListeners() {
        binding.switchOverlay.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            if (isChecked) {
                if (!Settings.canDrawOverlays(this)) {
                    suppressListeners = true
                    binding.switchOverlay.isChecked = false
                    suppressListeners = false
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    overlayPermLauncher.launch(intent)
                } else {
                    PrefsManager.setOverlayEnabled(this, true)
                    GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_START_OVERLAY)
                    updateOverlayStatusText()
                }
            } else {
                PrefsManager.setOverlayEnabled(this, false)
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_STOP_ALL)
                updateOverlayStatusText()
            }
        }

        binding.seekAlpha.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val pct = 15 + progress
                binding.tvAlphaValue.text = "$pct%"
                if (fromUser) {
                    PrefsManager.setOverlayAlpha(this@MainActivity, pct / 100f)
                    if (PrefsManager.isOverlayEnabled(this@MainActivity)) {
                        GhostOverlayService.sendCommand(this@MainActivity, GhostOverlayService.ACTION_REFRESH_STYLE)
                    }
                }
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        binding.chipGroupPos.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressListeners || checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            val pos = when (checkedIds[0]) {
                R.id.chipPosCenter -> PrefsManager.POS_CENTER
                R.id.chipPosBottom -> PrefsManager.POS_BOTTOM
                else -> PrefsManager.POS_TOP
            }
            PrefsManager.setOverlayPosition(this, pos)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
        }

        binding.switchPillStyle.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            PrefsManager.setOverlayPillStyle(this, isChecked)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
        }

        binding.switchMysteryMode.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedStateChangeListener
            PrefsManager.setMysteryMode(this, isChecked)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
        }

        binding.chipGroupInterval.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressListeners || checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            val sec = when (checkedIds[0]) {
                R.id.chipIntUnlock -> 0
                R.id.chipInt60 -> 60
                R.id.chipInt300 -> 300
                else -> 90
            }
            PrefsManager.setIntervalSeconds(this, sec)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
        }

        binding.chipGroupLevel.setOnCheckedStateChangeListener { _, checkedIds ->
            if (suppressListeners || checkedIds.isEmpty()) return@setOnCheckedStateChangeListener
            val lvl = when (checkedIds[0]) {
                R.id.chipLvlA2 -> "A2"
                R.id.chipLvlB1 -> "B1"
                R.id.chipLvlB2 -> "B2"
                R.id.chipLvlAll -> "ALL"
                else -> "A1"
            }
            PrefsManager.setActiveLevel(this, lvl)
            WordRepository.pickNextWord(this)
            GhostWordWidgetProvider.updateAllWidgets(this)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
            syncUiFromState()
        }

        binding.switchQuiz.setOnCheckedChangeListener { _, isChecked ->
            if (suppressListeners) return@setOnCheckedChangeListener
            PrefsManager.setQuizEnabled(this, isChecked)
            if (isChecked) {
                requestNotificationPermissionIfNeeded()
                QuizScheduler.schedule(this)
            } else {
                QuizScheduler.cancel(this)
            }
        }

        binding.btnTestQuiz.setOnClickListener {
            requestNotificationPermissionIfNeeded()
            QuizScheduler.triggerQuizNow(this)
            Toast.makeText(this, "Olhe sua barra de notificações!", Toast.LENGTH_SHORT).show()
        }

        binding.btnAudioLoop.setOnClickListener {
            val running = PrefsManager.isAudioLoopRunning(this)
            if (running) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_STOP_AUDIO_LOOP)
            } else {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_START_AUDIO_LOOP)
                Toast.makeText(this, "Modo Fone ativo! Pode bloquear a tela.", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnSpeakWord.setOnClickListener {
            val word = WordRepository.getCurrentWord(this)
            TtsSpeaker.speakEnglish(this, word.en)
        }

        binding.btnMasterWord.setOnClickListener {
            val current = WordRepository.getCurrentWord(this)
            WordRepository.markMastered(this, current.id)
            GhostWordWidgetProvider.updateAllWidgets(this)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
            syncUiFromState()
        }

        binding.btnNextWord.setOnClickListener {
            WordRepository.pickNextWord(this)
            GhostWordWidgetProvider.updateAllWidgets(this)
            if (PrefsManager.isOverlayEnabled(this)) {
                GhostOverlayService.sendCommand(this, GhostOverlayService.ACTION_REFRESH_STYLE)
            }
            syncUiFromState()
        }
    }

    private fun syncUiFromState() {
        suppressListeners = true

        val stats = WordRepository.getStats(this)
        val word = WordRepository.getCurrentWord(this)

        binding.tvStatsProgress.text = "${stats.masteredTotal} / ${stats.totalWords} dominadas • Hoje: ${stats.todayCount}"
        binding.tvStatsXp.text = "⚡ ${stats.xp} XP"

        binding.switchOverlay.isChecked = PrefsManager.isOverlayEnabled(this) && Settings.canDrawOverlays(this)
        updateOverlayStatusText()

        val alphaPct = (PrefsManager.getOverlayAlpha(this) * 100).toInt().coerceIn(15, 85)
        binding.seekAlpha.progress = alphaPct - 15
        binding.tvAlphaValue.text = "$alphaPct%"

        when (PrefsManager.getOverlayPosition(this)) {
            PrefsManager.POS_CENTER -> binding.chipGroupPos.check(R.id.chipPosCenter)
            PrefsManager.POS_BOTTOM -> binding.chipGroupPos.check(R.id.chipPosBottom)
            else -> binding.chipGroupPos.check(R.id.chipPosTop)
        }

        binding.switchPillStyle.isChecked = PrefsManager.isOverlayPillStyle(this)
        binding.switchMysteryMode.isChecked = PrefsManager.isMysteryMode(this)

        when (PrefsManager.getIntervalSeconds(this)) {
            0 -> binding.chipGroupInterval.check(R.id.chipIntUnlock)
            60 -> binding.chipGroupInterval.check(R.id.chipInt60)
            300 -> binding.chipGroupInterval.check(R.id.chipInt300)
            else -> binding.chipGroupInterval.check(R.id.chipInt90)
        }

        when (PrefsManager.getActiveLevel(this)) {
            "A2" -> binding.chipGroupLevel.check(R.id.chipLvlA2)
            "B1" -> binding.chipGroupLevel.check(R.id.chipLvlB1)
            "B2" -> binding.chipGroupLevel.check(R.id.chipLvlB2)
            "ALL" -> binding.chipGroupLevel.check(R.id.chipLvlAll)
            else -> binding.chipGroupLevel.check(R.id.chipLvlA1)
        }

        binding.switchQuiz.isChecked = PrefsManager.isQuizEnabled(this)

        val audioRunning = PrefsManager.isAudioLoopRunning(this)
        binding.btnAudioLoop.text = if (audioRunning) "⏹️ Parar Fone" else "🎧 Modo Fone"

        binding.tvCardLevel.text = "PALAVRA ATUAL • ${word.level}"
        binding.tvCardEnglish.text = word.en
        if (word.phonetic.isNotBlank()) {
            binding.tvCardPhonetic.visibility = View.VISIBLE
            binding.tvCardPhonetic.text = word.phonetic
        } else {
            binding.tvCardPhonetic.visibility = View.GONE
        }
        binding.tvCardTranslation.text = word.pt

        suppressListeners = false
    }

    private fun updateOverlayStatusText() {
        binding.tvOverlayStatus.text = when {
            !Settings.canDrawOverlays(this) -> "Toque para liberar permissão 'Sobrepor a outros apps'"
            PrefsManager.isOverlayEnabled(this) -> "Ativo! Aparecendo sutilmente por cima dos apps"
            else -> "Pausado — ligue para ver palavras por cima de qualquer app"
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
