package com.example.voicetorch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat

class TorchVoiceService : Service() {

    private lateinit var torchController: TorchController
    private var speechRecognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var isRunning = false

    companion object {
        const val CHANNEL_ID = "torch_voice_channel"
        const val NOTIFICATION_ID = 101
        const val ACTION_STATUS = "com.example.voicetorch.STATUS"
        const val EXTRA_STATUS = "status"
    }

    override fun onCreate() {
        super.onCreate()
        torchController = TorchController(this)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification("جاهز للاستماع..."))
        isRunning = true
        startListeningCycle()
        return START_STICKY
    }

    private fun startListeningCycle() {
        if (!isRunning) return

        if (!torchController.hasActiveInternet()) {
            sendStatus("لا يوجد اتصال إنترنت — التشغيل متوقف")
            handler.postDelayed({ startListeningCycle() }, 3000)
            return
        }

        speechRecognizer?.destroy()
        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = sendStatus("اسمعك الآن...")
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    handler.postDelayed({ startListeningCycle() }, 1200)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val text = matches.firstOrNull().orEmpty().lowercase()
                    handleCommand(text)
                    handler.postDelayed({ startListeningCycle() }, 800)
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        speechRecognizer?.startListening(intent)
    }

    private fun handleCommand(text: String) {
        val hasTorchWord = text.contains("كشاف") || text.contains("فلاش")
        val turnOn = text.contains("شغل") || text.contains("شغّل") || text.contains("نور")
        val turnOff = text.contains("اطفي") || text.contains("اطفِ") || text.contains("اقفل") || text.contains("اطفى")

        when {
            hasTorchWord && turnOn -> {
                torchController.setTorch(true)
                sendStatus("تم تشغيل الكشاف: \"$text\"")
            }
            hasTorchWord && turnOff -> {
                torchController.setTorch(false)
                sendStatus("تم إطفاء الكشاف: \"$text\"")
            }
            text.isNotBlank() -> sendStatus("لم يُطابق أمراً: \"$text\"")
        }
    }

    private fun sendStatus(msg: String) {
        updateNotification(msg)
        sendBroadcast(Intent(ACTION_STATUS).putExtra(EXTRA_STATUS, msg))
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "خدمة الكشاف الصوتي",
                NotificationManager.IMPORTANCE_LOW
            )
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(text: String): Notification =
        NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Voice Torch")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setOngoing(true)
            .build()

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java)
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    override fun onDestroy() {
        isRunning = false
        handler.removeCallbacksAndMessages(null)
        speechRecognizer?.destroy()
        torchController.setTorch(false)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
