package com.droiddsp.app

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.droiddsp.app.engine.DroidDspConfig
import com.droiddsp.app.engine.DroidDspEngine
import com.droiddsp.app.engine.DroidDspPrefs
import com.droiddsp.app.engine.PresetRepository
import com.droiddsp.app.engine.toConfig

/**
 * Service de premier plan qui maintient l'effet AudioEffect attaché à la sortie globale
 * tant que DroidDSP est actif, et applique la configuration persistée au démarrage.
 */
class DroidDspService : Service() {

    private lateinit var prefs: DroidDspPrefs
    private var foregroundStarted = false
    private val handler = Handler(Looper.getMainLooper())
    private val healthCheck = object : Runnable {
        override fun run() {
            if (!foregroundStarted || !prefs.enabled) return
            val alive = if (DroidDspEngine.isConnected) DroidDspEngine.refreshInfo() else false
            if (!alive) {
                Log.i(TAG, "Moteur absent ou perdu : tentative de réactivation")
                activateFromPrefs()
            }
            updateNotification()
            if (foregroundStarted) {
                handler.postDelayed(this, HEALTH_INTERVAL_MS)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefs = DroidDspPrefs(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_ENABLE -> {
                prefs.enabled = true
                beginForeground()
                activateFromPrefs()
            }

            ACTION_START -> {
                beginForeground()
                if (DroidDspEngine.isConnected) {
                    DroidDspEngine.refreshInfo()
                } else {
                    activateFromPrefs()
                }
            }

            ACTION_APPLY_PRESET -> {
                beginForeground()
                val preset = runCatching { PresetRepository.load(this) }.getOrNull()
                if (preset == null) {
                    DroidDspEngine.reportError("Preset introuvable dans l'application.")
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
                val cfg = preset.toConfig()
                prefs.saveConfig(cfg)
                prefs.enabled = true
                DroidDspEngine.updateConfigMirror(cfg)
                DroidDspEngine.refreshAvailability()
                val ok = if (DroidDspEngine.isConnected) {
                    DroidDspEngine.applyConfig(this, cfg)
                } else {
                    DroidDspEngine.connect(true) && DroidDspEngine.applyConfig(this, cfg)
                }
                if (!ok && !DroidDspEngine.state.value.effectAvailable) {
                    prefs.enabled = false
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
            }

            ACTION_DISABLE -> {
                prefs.enabled = false
                DroidDspEngine.disconnect()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }

            ACTION_UPDATE_OUTPUT -> {
                val stateCfg = DroidDspEngine.state.value.config ?: prefs.loadConfig(this)
                val threshold = intent.getFloatExtra(EXTRA_THRESHOLD, Float.NaN)
                val release = intent.getFloatExtra(EXTRA_RELEASE, Float.NaN)
                val postGain = intent.getFloatExtra(EXTRA_POSTGAIN, Float.NaN)
                val cfg = stateCfg.copy(
                    limiterThresholdDb = if (threshold.isNaN()) stateCfg.limiterThresholdDb else threshold,
                    limiterReleaseMs = if (release.isNaN()) stateCfg.limiterReleaseMs else release,
                    postGainDb = if (postGain.isNaN()) stateCfg.postGainDb else postGain,
                )
                prefs.saveConfig(cfg)
                DroidDspEngine.updateConfigMirror(cfg)
                if (DroidDspEngine.isConnected) {
                    DroidDspEngine.updateOutputControl(cfg.limiterThresholdDb, cfg.limiterReleaseMs, cfg.postGainDb)
                }
                if (!foregroundStarted) {
                    stopSelf()
                } else {
                    updateNotification()
                }
                return if (foregroundStarted) START_STICKY else START_NOT_STICKY
            }

            else -> {
                // Redémarrage par le système (START_STICKY, intent null) ou action inconnue
                if (prefs.enabled) {
                    beginForeground()
                    activateFromPrefs()
                } else {
                    stopSelf()
                    return START_NOT_STICKY
                }
            }
        }
        updateNotification()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(healthCheck)
        DroidDspEngine.disconnect()
        if (foregroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            foregroundStarted = false
        }
        super.onDestroy()
    }

    // ---------------------------------------------------------------------------------------------

    private fun activateFromPrefs() {
        val cfg = prefs.loadConfig(this)
        DroidDspEngine.updateConfigMirror(cfg)
        DroidDspEngine.refreshAvailability()
        if (!DroidDspEngine.state.value.effectAvailable) {
            DroidDspEngine.reportError(
                "Bibliothèque droiddsp introuvable. Installe le module Magisk DroidDSP puis redémarre la Thor.",
            )
            prefs.enabled = false
            stopForegroundAndSelf()
            return
        }
        val ok = if (DroidDspEngine.isConnected) {
            DroidDspEngine.applyConfig(this, cfg)
        } else {
            DroidDspEngine.connect(true) && DroidDspEngine.applyConfig(this, cfg)
        }
        if (!ok) {
            Log.w(TAG, "Activation impossible : ${DroidDspEngine.state.value.lastError}")
        }
        updateNotification()
    }

    private fun beginForeground() {
        val notification = buildNotification()
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK,
        )
        foregroundStarted = true
        handler.removeCallbacks(healthCheck)
        handler.postDelayed(healthCheck, HEALTH_INTERVAL_MS)
    }

    private fun updateNotification() {
        if (!foregroundStarted) return
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, buildNotification())
    }

    private fun stopForegroundAndSelf() {
        handler.removeCallbacks(healthCheck)
        if (foregroundStarted) {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            foregroundStarted = false
        }
        stopSelf()
    }

    private fun buildNotification(): Notification {
        val state = DroidDspEngine.state.value
        val active = state.connected && state.enabled
        val cfg = state.config

        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val disableIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DroidDspService::class.java).setAction(ACTION_DISABLE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val title = getString(if (active) R.string.notif_title_active else R.string.notif_title_waiting)
        val text = if (active) {
            buildString {
                append(cfg?.presetName ?: "DroidDSP")
                if (state.sampleRate > 0) append(" · ${state.sampleRate} Hz")
                if (state.blockSize > 0) append(" · bloc ${state.blockSize}")
            }
        } else {
            state.lastError ?: "En attente de l'effet audio"
        }

        return NotificationCompat.Builder(this, DroidDspApp.CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, getString(R.string.notif_action_disable), disableIntent)
            .build()
    }

    companion object {
        private const val TAG = "DroidDspService"
        const val ACTION_ENABLE = "com.droiddsp.app.action.ENABLE"
        const val ACTION_DISABLE = "com.droiddsp.app.action.DISABLE"
        const val ACTION_START = "com.droiddsp.app.action.START"
        const val ACTION_APPLY_PRESET = "com.droiddsp.app.action.APPLY_PRESET"
        const val ACTION_UPDATE_OUTPUT = "com.droiddsp.app.action.UPDATE_OUTPUT"
        const val EXTRA_THRESHOLD = "threshold"
        const val EXTRA_RELEASE = "release"
        const val EXTRA_POSTGAIN = "postgain"
        const val NOTIFICATION_ID = 4242
        private const val HEALTH_INTERVAL_MS = 4_000L

        fun enable(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DroidDspService::class.java).setAction(ACTION_ENABLE),
            )
        }

        fun disable(context: Context) {
            context.startService(
                Intent(context, DroidDspService::class.java).setAction(ACTION_DISABLE),
            )
        }

        fun start(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DroidDspService::class.java).setAction(ACTION_START),
            )
        }

        fun applyPreset(context: Context) {
            ContextCompat.startForegroundService(
                context,
                Intent(context, DroidDspService::class.java).setAction(ACTION_APPLY_PRESET),
            )
        }

        fun updateOutput(context: Context, thresholdDb: Float, releaseMs: Float, postGainDb: Float) {
            context.startService(
                Intent(context, DroidDspService::class.java)
                    .setAction(ACTION_UPDATE_OUTPUT)
                    .putExtra(EXTRA_THRESHOLD, thresholdDb)
                    .putExtra(EXTRA_RELEASE, releaseMs)
                    .putExtra(EXTRA_POSTGAIN, postGainDb),
            )
        }
    }
}
