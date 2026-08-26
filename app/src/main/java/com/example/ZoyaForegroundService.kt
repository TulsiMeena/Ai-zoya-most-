package com.example

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.live.LiveSessionManager
import com.example.live.ZoyaState
import com.example.tools.ToolExecutionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.abs

class ZoyaForegroundService : Service() {

    private val job = Job()
    private val scope = CoroutineScope(Dispatchers.IO + job)

    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null

    lateinit var liveSessionManager: LiveSessionManager
    private lateinit var toolEngine: ToolExecutionEngine

    private var isRecording = false

    // Configuration for Gemini Live Audio (16kHz, Mono, PCM 16-bit)
    private val sampleRate = 16000
    private val channelConfig = AudioFormat.CHANNEL_IN_MONO
    private val audioFormat = AudioFormat.ENCODING_PCM_16BIT
    private val bufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat) * 4

    // Configuration for audio output (24kHz, Mono, PCM 16-bit is typical for server output)
    private val outputSampleRate = 24000
    private val outChannelConfig = AudioFormat.CHANNEL_OUT_MONO
    private val outBufferSize = AudioTrack.getMinBufferSize(outputSampleRate, outChannelConfig, audioFormat) * 4

    companion object {
        var currentState: ZoyaState = ZoyaState.IDLE
            private set
        var onStateChange: ((ZoyaState) -> Unit)? = null

        private val _messages = kotlinx.coroutines.flow.MutableStateFlow<List<String>>(emptyList())
        val messages: kotlinx.coroutines.flow.StateFlow<List<String>> = _messages.asStateFlow()

        // Provide a way to send message from UI to active service if it exists
        var activeService: ZoyaForegroundService? = null
    }

    override fun onCreate() {
        super.onCreate()
        try {
            activeService = this
            toolEngine = ToolExecutionEngine(this)
            
            val onAudioOut: (ByteArray) -> Unit = { audioData ->
                playAudio(audioData)
            }
            
            val onInterruptOut: () -> Unit = {
                try {
                    audioOutputQueue.clear()
                    if (audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
                        audioTrack?.pause()
                        audioTrack?.flush()
                        audioTrack?.play()
                    }
                } catch (e: Exception) {
                    Log.e("ZoyaDiagnostic", "Error flushing track on interrupt", e)
                }
            }
            
            liveSessionManager = LiveSessionManager(this, toolEngine, onAudioOut, onInterruptOut)

            createNotificationChannel()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                try {
                    startForeground(1, createNotification(), android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
                } catch (e: Exception) {
                    try { startForeground(1, createNotification()) } catch(e: Exception) { }
                }
            } else {
                try { startForeground(1, createNotification()) } catch(e: Exception) { }
            }

            scope.launch {
                liveSessionManager.zoyaState.collect { state ->
                    currentState = state
                    onStateChange?.invoke(state)
                }
            }
            scope.launch {
                liveSessionManager.messages.collect { msgList ->
                    _messages.value = msgList
                }
            }

            initAudioTrack()
            initTextToSpeech()
            registerUnlockReceiver()
            startMicrophoneLoop()
            liveSessionManager.startSession()
        } catch (e: Exception) {
            Log.e("ZoyaService", "Error in onCreate", e)
        }
    }

    private var textToSpeech: android.speech.tts.TextToSpeech? = null
    private var isTtsReady = false
    private var unlockReceiver: android.content.BroadcastReceiver? = null
    private var lastUnlockBriefingTime = 0L

    private fun initTextToSpeech() {
        try {
            textToSpeech = android.speech.tts.TextToSpeech(this) { status ->
                if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                    val prefs = getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE)
                    val oldPrefs = getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
                    val pitch = prefs.getFloat("voice_pitch", oldPrefs.getFloat("voice_pitch", 1.0f))
                    val rate = prefs.getFloat("voice_speed", oldPrefs.getFloat("voice_speed", 1.0f))
                    
                    val hindiLocale = java.util.Locale("hi", "IN")
                    val result = textToSpeech?.setLanguage(hindiLocale)
                    if (result == android.speech.tts.TextToSpeech.LANG_MISSING_DATA || result == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                        textToSpeech?.setLanguage(java.util.Locale.US)
                    }
                    textToSpeech?.setPitch(pitch)
                    textToSpeech?.setSpeechRate(rate)
                    isTtsReady = true
                }
            }
        } catch (e: Exception) {
            Log.e("JarvisService", "TTS Init error", e)
        }
    }

    fun applyVoiceSettings(pitch: Float = 1.0f, rate: Float = 1.0f) {
        try {
            textToSpeech?.setPitch(pitch)
            textToSpeech?.setSpeechRate(rate)
        } catch (e: Exception) {
            Log.e("JarvisService", "Error applying voice settings", e)
        }
    }

    private fun registerUnlockReceiver() {
        try {
            val filter = android.content.IntentFilter().apply {
                addAction(Intent.ACTION_USER_PRESENT)
                addAction(Intent.ACTION_SCREEN_ON)
            }
            unlockReceiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) {
                    val action = intent?.action
                    Log.i("JarvisService", "Received screen/unlock action: $action")
                    if (action == Intent.ACTION_USER_PRESENT) {
                        triggerExecutiveBriefing(forced = false)
                    }
                }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(unlockReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                registerReceiver(unlockReceiver, filter)
            }
            Log.i("JarvisService", "Smart Unlock receiver registered successfully")
        } catch (e: Exception) {
            Log.e("JarvisService", "Error registering unlock receiver", e)
        }
    }

    fun triggerExecutiveBriefing(forced: Boolean = false) {
        val prefs = getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE)
        val oldPrefs = getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("smart_unlock_briefing", oldPrefs.getBoolean("smart_unlock_briefing", true))
        if (!isEnabled && !forced) {
            Log.i("JarvisService", "Smart unlock briefing is disabled in settings")
            return
        }

        val salutation = prefs.getString("user_salutation", "Sir") ?: "Sir"

        val now = System.currentTimeMillis()
        if (!forced && (now - lastUnlockBriefingTime < 20000L)) {
            Log.i("JarvisService", "Debouncing smart unlock briefing (triggered recently)")
            return
        }
        lastUnlockBriefingTime = now

        scope.launch(Dispatchers.IO) {
            try {
                // 1. Gather battery info
                val batteryIntent = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                val level = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
                val scale = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
                val status = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
                val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL
                val batteryPct = if (level != -1 && scale != -1) (level * 100 / scale) else 85

                // 2. Gather time info
                val calendar = java.util.Calendar.getInstance()
                val hour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
                val timeFormat = java.text.SimpleDateFormat("hh:mm a", java.util.Locale.getDefault())
                val currentTimeStr = timeFormat.format(calendar.time)

                val greeting = when (hour) {
                    in 4..11 -> "Good Morning, $salutation"
                    in 12..16 -> "Good Afternoon, $salutation"
                    in 17..21 -> "Good Evening, $salutation"
                    else -> "Systems Online, $salutation"
                }

                val chargingText = if (isCharging) "Power matrix charging." else "Power matrix at $batteryPct percent."
                val spokenBriefing = "$greeting. The time is $currentTimeStr. $chargingText All J.A.R.V.I.S. tactical protocols are fully operational. At your command."

                Log.i("JarvisService", "Delivering Executive Briefing: $spokenBriefing")

                // Update messages in log
                _messages.value = (_messages.value + "🔓 [Tactical Briefing]: $spokenBriefing").takeLast(100)

                val isGeminiLiveReady = (currentState != ZoyaState.IDLE)
                if (isGeminiLiveReady) {
                    liveSessionManager.sendTextMessage("Screen unlocked by user. Provide a short, refined JARVIS voice briefing: '$spokenBriefing'")
                } else {
                    speakViaTts(spokenBriefing)
                }
            } catch (e: Exception) {
                Log.e("JarvisService", "Error during executive briefing", e)
            }
        }
    }

    fun speakViaTts(text: String) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                textToSpeech?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "BRIEFING_TTS")
            } else {
                @Suppress("DEPRECATION")
                textToSpeech?.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null)
            }
        } catch (e: Exception) {
            Log.e("JarvisService", "TTS speak error", e)
        }
    }

    private val audioOutputQueue = java.util.concurrent.LinkedBlockingQueue<ByteArray>()
    @Volatile private var isAudioPlaybackActive = false
    @Volatile private var lastAudioPlayTime = 0L
    @Volatile private var isPlayingAudioNow = false

    private fun startAudioPlaybackLoop() {
        isAudioPlaybackActive = true
        scope.launch(Dispatchers.IO) {
            while (isActive && isAudioPlaybackActive) {
                try {
                    val data = audioOutputQueue.poll(30, java.util.concurrent.TimeUnit.MILLISECONDS)
                    if (data != null) {
                        isPlayingAudioNow = true
                        lastAudioPlayTime = System.currentTimeMillis()
                        if (audioTrack?.playState != AudioTrack.PLAYSTATE_PLAYING) {
                            audioTrack?.play()
                        }
                        audioTrack?.write(data, 0, data.size, AudioTrack.WRITE_BLOCKING)
                        lastAudioPlayTime = System.currentTimeMillis()
                    } else {
                        if (System.currentTimeMillis() - lastAudioPlayTime > 300) {
                            isPlayingAudioNow = false
                        }
                    }
                } catch (e: Exception) {
                    Log.e("ZoyaDiagnostic", "Playback loop error", e)
                }
            }
        }
    }

    private fun initAudioTrack() {
        try {
            val minBuf = AudioTrack.getMinBufferSize(outputSampleRate, outChannelConfig, audioFormat)
            val finalBuf = if (minBuf > 0) minBuf * 6 else 16384
            
            audioTrack = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        android.media.AudioAttributes.Builder()
                            .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                            .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(audioFormat)
                            .setSampleRate(outputSampleRate)
                            .setChannelMask(outChannelConfig)
                            .build()
                    )
                    .setBufferSizeInBytes(finalBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (e: Exception) {
                @Suppress("DEPRECATION")
                AudioTrack(
                    android.media.AudioManager.STREAM_MUSIC,
                    outputSampleRate,
                    outChannelConfig,
                    audioFormat,
                    finalBuf,
                    AudioTrack.MODE_STREAM
                )
            }
                
            audioTrack?.play()
            startAudioPlaybackLoop()
        } catch (e: Exception) {
            Log.e("ZoyaService", "Error initializing AudioTrack", e)
        }
    }

    private fun playAudio(data: ByteArray) {
        try {
            audioOutputQueue.offer(data)
        } catch (e: Exception) {
            Log.e("ZoyaDiagnostic", "Error queueing audio", e)
        }
    }

    private fun startMicrophoneLoop() {
        if (checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            Log.e("ZoyaDiagnostic", "Missing RECORD_AUDIO permission")
            return
        }

        try {
            val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat)
            val finalBuf = if (minBuf > 0) minBuf * 4 else 8192
            
            Log.i("ZoyaDiagnostic", "Starting microphone recording. bufSize=$finalBuf")

            audioRecord = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val ctx = try { createAttributionContext("zoya_audio") } catch (e: Exception) { this }
                    AudioRecord.Builder()
                        .setContext(ctx)
                        .setAudioSource(MediaRecorder.AudioSource.MIC)
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(sampleRate)
                                .setChannelMask(channelConfig)
                                .setEncoding(audioFormat)
                                .build()
                        )
                        .setBufferSizeInBytes(finalBuf)
                        .build()
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    AudioRecord.Builder()
                        .setAudioSource(MediaRecorder.AudioSource.MIC)
                        .setAudioFormat(
                            AudioFormat.Builder()
                                .setSampleRate(sampleRate)
                                .setChannelMask(channelConfig)
                                .setEncoding(audioFormat)
                                .build()
                        )
                        .setBufferSizeInBytes(finalBuf)
                        .build()
                } else {
                    @Suppress("DEPRECATION")
                    AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, channelConfig, audioFormat, finalBuf)
                }
            } catch (e: Exception) {
                Log.w("ZoyaDiagnostic", "AudioRecord Builder failed, falling back to legacy constructor", e)
                @Suppress("DEPRECATION")
                AudioRecord(MediaRecorder.AudioSource.MIC, sampleRate, channelConfig, audioFormat, finalBuf)
            }

            if (audioRecord?.state != AudioRecord.STATE_INITIALIZED) {
                Log.e("ZoyaDiagnostic", "AudioRecord initialization failed!")
                return
            }

            audioRecord?.startRecording()
            isRecording = true

            scope.launch(Dispatchers.IO) {
                // 50ms of audio at 16kHz is 800 samples for ultra-low latency streaming
                val chunkSize = 800
                val audioBuffer = ShortArray(chunkSize)
                var readCount = 0
                while (isActive && isRecording) {
                    try {
                        val readResult = audioRecord?.read(audioBuffer, 0, chunkSize) ?: 0
                        if (readResult > 0) {
                            if (readCount % 50 == 0) {
                                Log.v("ZoyaDiagnostic", "Microphone read loop active. readResult=$readResult")
                            }
                            readCount++
                            processAudio(audioBuffer, readResult)
                        } else {
                            Log.e("ZoyaDiagnostic", "Microphone read failed or empty: $readResult")
                        }
                    } catch (e: Exception) {
                        Log.e("ZoyaDiagnostic", "Error reading audio", e)
                    }
                    // No delay needed here as audioRecord?.read is blocking
                }
                Log.i("ZoyaDiagnostic", "Microphone loop stopped.")
            }
        } catch (e: Exception) {
            Log.e("ZoyaDiagnostic", "Error starting microphone", e)
        }
    }

    private var lastUserSpeechTime = 0L
    private var isUserCurrentlyTalking = false
    private var speechStartTime = 0L
    private var hasSentTurnComplete = true

    private fun processAudio(buffer: ShortArray, length: Int) {
        val state = liveSessionManager.zoyaState.value
        if (state == ZoyaState.IDLE) return

        val isSpeaking = (state == ZoyaState.SPEAKING) || 
                         (audioOutputQueue.isNotEmpty()) || 
                         isPlayingAudioNow ||
                         (System.currentTimeMillis() - lastAudioPlayTime < 650)
        
        var sum = 0L
        for (i in 0 until length) {
            sum += Math.abs(buffer[i].toLong())
        }
        val avgVolume = if (length > 0) sum / length else 0

        // 1. Echo Suppression: If JARVIS is speaking, suppress sending mic audio to prevent false barge-in / stutter
        if (isSpeaking) {
            if (avgVolume > 8500) {
                // Deliberate high-volume user interruption
                liveSessionManager.sendAudioData(buffer, length)
            }
            return
        }

        val currentTime = System.currentTimeMillis()

        // 2. Fast Voice Activity Detection (VAD) to cut response latency
        val speechThreshold = 1100
        if (avgVolume > speechThreshold) {
            if (!isUserCurrentlyTalking) {
                isUserCurrentlyTalking = true
                speechStartTime = currentTime
                hasSentTurnComplete = false
            }
            lastUserSpeechTime = currentTime
        } else {
            // User was talking and has now paused for 450ms
            if (isUserCurrentlyTalking && !hasSentTurnComplete && (currentTime - lastUserSpeechTime > 450)) {
                isUserCurrentlyTalking = false
                hasSentTurnComplete = true
                // Notify Gemini Live that user finished speaking for instant response
                liveSessionManager.notifyEndOfSpeech()
            }
        }

        // Stream audio chunk to Gemini Live API
        liveSessionManager.sendAudioData(buffer, length)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "STOP") {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? {
        return null
    }

    fun sendTextMessage(text: String) {
        liveSessionManager.sendTextMessage(text)
    }

    fun reconnectSession() {
        liveSessionManager.startSession()
    }

    override fun onDestroy() {
        super.onDestroy()
        activeService = null
        isRecording = false
        isAudioPlaybackActive = false
        currentState = ZoyaState.IDLE
        onStateChange?.invoke(currentState)
        audioOutputQueue.clear()
        try {
            unlockReceiver?.let { unregisterReceiver(it) }
            unlockReceiver = null
        } catch (e: Exception) {}
        try {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
        } catch (e: Exception) {}
        try { audioRecord?.stop() } catch (e: Exception) {}
        try { audioRecord?.release() } catch (e: Exception) {}
        try { audioTrack?.stop() } catch (e: Exception) {}
        try { audioTrack?.release() } catch (e: Exception) {}
        try { liveSessionManager.stopSession() } catch (e: Exception) {}
        job.cancel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val serviceChannel = NotificationChannel(
                "JARVIS_CHANNEL",
                "JARVIS AI Tactical Service",
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(serviceChannel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, "JARVIS_CHANNEL")
            .setContentTitle("J.A.R.V.I.S. Core Active")
            .setContentText("Neural matrix operational & listening.")
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }
}
