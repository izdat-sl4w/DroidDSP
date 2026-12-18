package com.droiddsp.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.droiddsp.app.engine.DroidDspEngine
import com.droiddsp.app.engine.DroidDspPrefs
import com.droiddsp.app.engine.DroidDspPreset
import com.droiddsp.app.engine.PresetRepository
import com.droiddsp.app.ui.DroidDspScreen
import com.droiddsp.app.ui.DroidDspTheme

class MainActivity : ComponentActivity() {

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        askNotificationPermission()

        setContent {
            DroidDspTheme {
                val state by DroidDspEngine.state.collectAsStateWithLifecycle()
                val prefs = remember { DroidDspPrefs(applicationContext) }
                var preset by remember { mutableStateOf<DroidDspPreset?>(null) }

                LaunchedEffect(Unit) {
                    DroidDspEngine.refreshAvailability()
                    preset = runCatching { PresetRepository.load(applicationContext) }.getOrNull()
                    if (prefs.enabled && !DroidDspEngine.isConnected) {
                        DroidDspService.start(applicationContext)
                    }
                }

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            DroidDspEngine.refreshAvailability()
                            if (prefs.enabled && !DroidDspEngine.isConnected) {
                                DroidDspService.start(applicationContext)
                            } else if (DroidDspEngine.isConnected) {
                                DroidDspEngine.refreshInfo()
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                DroidDspScreen(
                    state = state,
                    preset = preset,
                    onEnable = { DroidDspService.enable(applicationContext) },
                    onDisable = { DroidDspService.disable(applicationContext) },
                    onApplyPreset = { DroidDspService.applyPreset(applicationContext) },
                    onUpdateOutput = { threshold, release, postGain ->
                        DroidDspService.updateOutput(applicationContext, threshold, release, postGain)
                    },
                )
            }
        }
    }

    private fun askNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                this, Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}
