package com.droiddsp.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.util.Log
import org.lsposed.hiddenapibypass.HiddenApiBypass

class DroidDspApp : Application() {

    override fun onCreate() {
        super.onCreate()
        // AudioEffect(UUID, UUID, priority, sessionId), setParameter(byte[], byte[]) et
        // getParameter(byte[], byte[]) sont des API cachées : on lève l'exemption pour l'app.
        runCatching {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                HiddenApiBypass.addHiddenApiExemptions("L")
            }
        }.onFailure { Log.w("DroidDspApp", "HiddenApiBypass indisponible", it) }
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_STATUS,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = getString(R.string.notif_channel_description)
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    companion object {
        const val CHANNEL_STATUS = "droiddsp_status"
    }
}
