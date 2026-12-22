package com.example.voice

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

class SunuWakeWordService : Service() {

    companion object {
        const val ACTION_START = "com.example.voice.START_WAKE_WORD"
        const val ACTION_STOP = "com.example.voice.STOP_WAKE_WORD"
        const val ACTION_WAKE_DETECTED = "com.example.voice.WAKE_WORD_DETECTED"
        const val EXTRA_WAKE_PHRASE = "extra_wake_phrase"
        const val EXTRA_LANGUAGE_TAG = "extra_language_tag"
        private const val CHANNEL_ID = "sunu_wake_word_channel"
        private const val NOTIFICATION_ID = 7001
        private const val TAG = "SunuWakeWordService"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, wakePhrase: String, languageTag: String) {
            val intent = Intent(context, SunuWakeWordService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_WAKE_PHRASE, wakePhrase)
                putExtra(EXTRA_LANGUAGE_TAG, languageTag)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, SunuWakeWordService::class.java))
        }
    }

    private var wakePhrase: String = "Hello Maya"
    private var languageTag: String = "en-US"
    private var recognizer: SpeechRecognizer? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var shouldContinue = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        wakePhrase = intent?.getStringExtra(EXTRA_WAKE_PHRASE)?.trim().takeUnless { it.isNullOrBlank() } ?: "Hello Maya"
        languageTag = intent?.getStringExtra(EXTRA_LANGUAGE_TAG)?.trim().takeUnless { it.isNullOrBlank() } ?: "en-US"
        shouldContinue = true
        isRunning = true

        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Unable to enter microphone foreground service", e)
            stopSelfCleanly()
            return START_NOT_STICKY
        }

        mainHandler.post { restartListeningCycle() }
        return START_STICKY
    }

    private fun restartListeningCycle() {
        if (!shouldContinue) return
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Log.w(TAG, "SpeechRecognizer unavailable; pausing wake-word loop.")
            return
        }
        destroyRecognizer()
        val sr = SpeechRecognizer.createSpeechRecognizer(this)
        recognizer = sr
        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                if (shouldContinue && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    mainHandler.postDelayed({ restartListeningCycle() }, 900L)
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (matches.any { it.contains(wakePhrase, ignoreCase = true) }) {
                    notifyWakeDetected()
                }
                if (shouldContinue) {
                    mainHandler.postDelayed({ restartListeningCycle() }, 500L)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                if (matches.any { it.contains(wakePhrase, ignoreCase = true) }) {
                    notifyWakeDetected()
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val listenIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        runCatching { sr.startListening(listenIntent) }
            .onFailure { Log.w(TAG, "startListening failed: ${it.message}") }
    }

    private fun notifyWakeDetected() {
        Log.d(TAG, "Wake phrase '$wakePhrase' detected!")
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            action = ACTION_WAKE_DETECTED
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_WAKE_PHRASE, wakePhrase)
        }
        runCatching { startActivity(launchIntent) }
        sendBroadcast(Intent(ACTION_WAKE_DETECTED).setPackage(packageName))
    }

    private fun stopSelfCleanly() {
        shouldContinue = false
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun destroyRecognizer() {
        runCatching {
            recognizer?.cancel()
            recognizer?.destroy()
        }
        recognizer = null
    }

    override fun onDestroy() {
        shouldContinue = false
        isRunning = false
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SUNU Wake-Word Listener",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Visible indicator when SUNU is listening for your custom wake phrase."
            }
            getSystemService(NotificationManager::class.java)?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, SunuWakeWordService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("SUNU is listening")
            .setContentText("Say \"$wakePhrase\" to activate your assistant")
            .setSmallIcon(R.mipmap.ic_launcher)
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", stopIntent)
            .build()
    }
}
