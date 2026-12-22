package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import com.example.data.configureAppCheck
import com.example.ui.SunuApp
import com.example.voice.SunuWakeWordService

class MainActivity : ComponentActivity() {

    private var wakeTriggerToken by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        handleWakeIntent(intent)

        setContent {
            SunuApp(wakeTriggerToken = wakeTriggerToken)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWakeIntent(intent)
    }

    private fun handleWakeIntent(intent: Intent?) {
        if (intent?.action == SunuWakeWordService.ACTION_WAKE_DETECTED) {
            wakeTriggerToken += 1
        }
    }
}
