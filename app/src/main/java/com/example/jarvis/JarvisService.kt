package com.example.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.*
import java.util.Locale

class JarvisService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var awaitingCommand = false
    private var busy = false
    private var bubble: TextView? = null
    private lateinit var wm: WindowManager

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WINDOW_SERVICE) as WindowManager

        // Mantiene la CPU despierta para escuchar incluso con la pantalla apagada
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Jarvis::WakeLock").apply {
            acquire(24 * 60 * 60 * 1000L)
        }

        startAsForeground()
        addBubble()

        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                configureJarvisVoice()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) {}
                    override fun onDone(id: String?) { handler.post { busy = false; listen() } }
                    @Deprecated("Deprecated in Java")
                    override fun onError(id: String?) { handler.post { busy = false; listen() } }
                })
                speak("Jarvis en línea, señor.")
            }
        }
    }

    /** Calibra la voz para que suene más grave, serena y parecida a JARVIS */
    private fun configureJarvisVoice() {
        val t = tts ?: return
        t.language = Locale("es", "MX")
        t.setPitch(0.84f)
        t.setSpeechRate(0.96f)
        // Intenta elegir una voz masculina en español si está instalada en el equipo
        val preferred = t.voices?.firstOrNull {
            it.locale.language == "es" && (it.name.contains("male", true) || it.name.contains("es-mx", true))
        }
        if (preferred != null) t.voice = preferred
    }

    private fun startAsForeground() {
        val channelId = "jarvis"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(channelId, "Jarvis activo", NotificationManager.IMPORTANCE_LOW)
        )
        val n = Notification.Builder(this, channelId)
            .setContentTitle("J.A.R.V.I.S. activo")
            .setContentText("Di "Jarvis" para hablarme (incluso con pantalla apagada)")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .build()
        ServiceCompat.startForeground(this, 1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
    }

    private fun listen() {
        if (busy) return
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(listener)
        }
        val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-MX")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
        }
        recognizer?.startListening(i)
        setBubble(if (awaitingCommand) "#2ECC71" else "#00E5FF")
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()?.trim().orEmpty()
            onHeard(text)
        }
        override fun onError(error: Int) {
            if (error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error == SpeechRecognizer.ERROR_NO_MATCH) {
                awaitingCommand = false
            }
            val delay = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                error == SpeechRecognizer.ERROR_TOO_MANY_REQUESTS) 1500L else 400L
            handler.postDelayed({ if (!busy) listen() }, delay)
        }
        override fun onReadyForSpeech(params: Bundle?) {}
        override fun onBeginningOfSpeech() {}
        override fun onRmsChanged(rmsdB: Float) {}
        override fun onBufferReceived(buffer: ByteArray?) {}
        override fun onEndOfSpeech() {}
        override fun onPartialResults(partialResults: Bundle?) {}
        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun onHeard(text: String) {
        if (text.isEmpty()) { listen(); return }
        if (awaitingCommand) {
            awaitingCommand = false
            handle(text)
            return
        }
        val idx = text.lowercase().indexOf("jarvis")
        if (idx < 0) { listen(); return }
        val cmd = text.substring(idx + 6).trim(' ', ',', '.')
        if (cmd.length > 2) {
            handle(cmd)
        } else {
            awaitingCommand = true
            speak("Dígame, señor.")
        }
    }

    private fun handle(cmd: String) {
        busy = true
        setBubble("#F39C12")
        scope.launch {
            val answer = Brain.ask(applicationContext, cmd)
            speak(answer)
        }
    }

    private fun speak(text: String) {
        busy = true
        setBubble("#F39C12")
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis-utterance")
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun addBubble() {
        if (!Settings.canDrawOverlays(this)) return
        val tv = TextView(this).apply {
            text = "J"
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#00E5FF"))
            textSize = 20f
            alpha = 0.92f
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#CC050A14"))
                setStroke(dp(3), Color.parseColor("#00E5FF"))
            }
        }
        val params = WindowManager.LayoutParams(
            dp(58), dp(58),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START; x = 0; y = dp(200) }

        var sx = 0f; var sy = 0f; var px = 0; var py = 0; var moved = false
        tv.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = e.rawX; sy = e.rawY; px = params.x; py = params.y; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - sx; val dy = e.rawY - sy
                    if (Math.abs(dx) > 10 || Math.abs(dy) > 10) moved = true
                    params.x = px + dx.toInt(); params.y = py + dy.toInt()
                    wm.updateViewLayout(tv, params)
                }
                MotionEvent.ACTION_UP -> if (!moved) { awaitingCommand = true; speak("Dígame, señor.") }
            }
            true
        }
        tv.setOnLongClickListener { stopSelf(); true }
        wm.addView(tv, params)
        bubble = tv
    }

    private fun setBubble(hex: String) {
        val c = Color.parseColor(hex)
        (bubble?.background as? GradientDrawable)?.setStroke(dp(3), c)
        bubble?.setTextColor(c)
    }

    override fun onDestroy() {
        scope.cancel()
        recognizer?.destroy()
        tts?.shutdown()
        bubble?.let { runCatching { wm.removeView(it) } }
        wakeLock?.let { if (it.isHeld) it.release() }
        super.onDestroy()
    }
}
