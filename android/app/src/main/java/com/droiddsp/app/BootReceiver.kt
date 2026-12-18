package com.droiddsp.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.droiddsp.app.engine.DroidDspPrefs

/** Ré-attache l'effet au démarrage (ou après mise à jour de l'app) si DroidDSP était actif. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED &&
            intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            return
        }
        val prefs = DroidDspPrefs(context)
        if (prefs.enabled) {
            DroidDspService.start(context)
        }
    }
}
