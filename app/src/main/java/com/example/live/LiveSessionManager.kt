package com.example.live

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.example.tools.ToolExecutionEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import okio.ByteString.Companion.decodeBase64
import java.util.concurrent.TimeUnit

enum class ZoyaState {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING
}

class LiveSessionManager(
    private val context: Context,
    private val toolEngine: ToolExecutionEngine,
    private val onAudioOut: (ByteArray) -> Unit,
    private val onInterrupt: () -> Unit = {}
) {
    private val _zoyaState = MutableStateFlow(ZoyaState.IDLE)
    val zoyaState: StateFlow<ZoyaState> = _zoyaState.asStateFlow()

    private val _messages = MutableStateFlow<List<String>>(emptyList())
    val messages: StateFlow<List<String>> = _messages.asStateFlow()

    private var webSocket: WebSocket? = null
    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .writeTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(0, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val scope = CoroutineScope(Dispatchers.IO + Job())

    private val json = Json { ignoreUnknownKeys = true }
    
    // Tools definition
    private val toolsJson = buildJsonObject {
        putJsonArray("functionDeclarations") {
            add(buildJsonObject {
                put("name", "openApp")
                put("description", "Open an application package, like WhatsApp or YouTube")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("packageName") {
                            put("type", "STRING")
                            put("description", "A generic name of the app to launch (e.g. 'WhatsApp', 'YouTube', 'Settings', 'Calculator')")
                        }
                    }
                    putJsonArray("required") { add("packageName") }
                }
            })
            add(buildJsonObject {
                put("name", "searchAndCallContact")
                put("description", "Search for a contact name on the device and call them. Can optionally open dialer instead of calling immediately, or use a specific SIM card slot.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("contactName") {
                            put("type", "STRING")
                            put("description", "The EXACT name of the contact as spoken by the user. NEVER guess or invent numbers. If the user says a name, use exactly that name.")
                        }
                        putJsonObject("useDialer") {
                            put("type", "BOOLEAN")
                            put("description", "Set to true if user wants to open dial pad / keyboard so they can see the number before calling")
                        }
                        putJsonObject("simSlot") {
                            put("type", "INTEGER")
                            put("description", "1 for SIM 1, 2 for SIM 2 if user specified. Null if default.")
                        }
                    }
                    putJsonArray("required") { add("contactName") }
                }
            })
            add(buildJsonObject {
                put("name", "sendWhatsAppMessage")
                put("description", "Send a WhatsApp message to a specific contact with some text.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("contactName") {
                            put("type", "STRING")
                            put("description", "The EXACT name of the contact as spoken by the user. NEVER guess or invent numbers. If the user says a name, use exactly that name.")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                        }
                    }
                    putJsonArray("required") { add("contactName"); add("message") }
                }
            })
            add(buildJsonObject {
                put("name", "sendGmail")
                put("description", "Draft or send an email.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("recipientEmail") { put("type", "STRING") }
                        putJsonObject("subject") { put("type", "STRING") }
                        putJsonObject("body") { put("type", "STRING") }
                    }
                    putJsonArray("required") { add("recipientEmail"); add("subject"); add("body") }
                }
            })
            add(buildJsonObject {
                put("name", "searchYouTube")
                put("description", "Search for a query on YouTube app.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("query") { put("type", "STRING") }
                    }
                    putJsonArray("required") { add("query") }
                }
            })
            add(buildJsonObject {
                put("name", "adjustVolume")
                put("description", "Adjust the device volume.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("direction") { 
                            put("type", "STRING") 
                            put("description", "Volume action: 'up', 'down', 'mute', 'unmute', or 'max'")
                        }
                    }
                    putJsonArray("required") { add("direction") }
                }
            })
            add(buildJsonObject {
                put("name", "setVolumePercent")
                put("description", "Set the device volume to a specific percentage (0 to 100).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("percent") { 
                            put("type", "INTEGER") 
                            put("description", "Volume percentage (0-100)")
                        }
                    }
                    putJsonArray("required") { add("percent") }
                }
            })
            add(buildJsonObject {
                put("name", "getSimCardInfo")
                put("description", "Check how many active SIM cards the device has.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "openQuickSettings")
                put("description", "Pull down the quick settings / components panel (toggles for wifi, bluetooth, etc).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "clickTextOnScreen")
                put("description", "Click on any text visible on the screen. Acts like a real human finger tap and shows tap effect visually.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("text") {
                            put("type", "STRING")
                            put("description", "The text to tap on the screen")
                        }
                    }
                    putJsonArray("required") { add("text") }
                }
            })
            add(buildJsonObject {
                put("name", "openNotificationPanel")
                put("description", "Pull down the notification bar / status bar to view notifications.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "toggleTorch")
                put("description", "Turn the flashlight/torch on or off.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("state") { 
                            put("type", "STRING") 
                            put("description", "'on' or 'off'")
                        }
                    }
                    putJsonArray("required") { add("state") }
                }
            })
            add(buildJsonObject {
                put("name", "setBrightness")
                put("description", "Set the screen brightness. Note: Requires write settings permission first.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("level") { 
                            put("type", "INTEGER") 
                            put("description", "Brightness level 0 to 100")
                        }
                    }
                    putJsonArray("required") { add("level") }
                }
            })
            add(buildJsonObject {
                put("name", "playMedia")
                put("description", "Play media (like a song, video, or movie) from another app by searching for it.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("query") { 
                            put("type", "STRING") 
                            put("description", "What to play (e.g. 'Despacito by Luis Fonsi' or 'latest tech news')")
                        }
                    }
                    putJsonArray("required") { add("query") }
                }
            })
            add(buildJsonObject {
                put("name", "setAlarm")
                put("description", "Set an alarm on the phone for a specific hour and minute.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("hour") {
                            put("type", "INTEGER")
                            put("description", "Hour in 24-hour format (0 to 23), e.g. 7 for 7 AM, 19 for 7 PM")
                        }
                        putJsonObject("minutes") {
                            put("type", "INTEGER")
                            put("description", "Minutes (0 to 59)")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                            put("description", "Optional label or message for the alarm")
                        }
                    }
                    putJsonArray("required") { add("hour"); add("minutes") }
                }
            })
            add(buildJsonObject {
                put("name", "setTimer")
                put("description", "Set a timer or reminder countdown on the phone for a duration in seconds.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("seconds") {
                            put("type", "INTEGER")
                            put("description", "Length in seconds (e.g. 3600 for 1 hour, 600 for 10 minutes)")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                            put("description", "Optional label (e.g. 'Paani peena', 'Study')")
                        }
                    }
                    putJsonArray("required") { add("seconds") }
                }
            })
            add(buildJsonObject {
                put("name", "getCurrentTime")
                put("description", "Get the exact current local time, date, day of week, and timezone from the device clock. ALWAYS call this tool whenever the user asks for time, date, or day.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "getBatteryStatus")
                put("description", "Check the device battery level percentage and charging status.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "openWifiSettings")
                put("description", "Open Wi-Fi settings to connect or toggle Wi-Fi.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "openBluetoothSettings")
                put("description", "Open Bluetooth settings to connect or manage Bluetooth devices.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
        }
    }

    private var isUserStopped = false
    private var reconnectJob: Job? = null

    private var shouldGreetOnConnect = false

    fun startSession(greetOnConnect: Boolean = false) {
        isUserStopped = false
        shouldGreetOnConnect = greetOnConnect
        reconnectJob?.cancel()
        if (webSocket != null) return
        
        val prefs = context.getSharedPreferences("ZoyaPrefs", android.content.Context.MODE_PRIVATE)
        var apiKey = prefs.getString("api_key", "")?.trim() ?: ""
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "YOUR_API_KEY") {
            val buildConfigKey = try { BuildConfig.GEMINI_API_KEY.trim() } catch (e: Exception) { "" }
            if (buildConfigKey.isNotEmpty() && buildConfigKey != "MY_GEMINI_API_KEY" && buildConfigKey != "YOUR_API_KEY") {
                apiKey = buildConfigKey
            }
        }
        
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "YOUR_API_KEY") {
            Log.e("ZoyaDiagnostic", "No valid API Key found")
            addMessage("Error: Gemini API Key is missing. Please enter it in API Key Settings or configure in Secrets.")
            _zoyaState.value = ZoyaState.IDLE
            return
        }
        
        Log.i("ZoyaDiagnostic", "Connecting to Gemini Live API...")
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i("ZoyaDiagnostic", "WebSocket connection OPENED successfully.")
                addMessage("● Live Session Connected")
                isSetupComplete = false
                sendSetupMessage(webSocket)
                _zoyaState.value = ZoyaState.LISTENING
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                handleServerMessage(text)
            }

            override fun onMessage(webSocket: WebSocket, bytes: okio.ByteString) {
                val text = bytes.utf8()
                handleServerMessage(text)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                val errorBody = response?.body?.string() ?: ""
                Log.e("ZoyaDiagnostic", "WebSocket ERROR: ${t.message}, Response: $errorBody", t)
                addMessage("Disconnected: ${t.message ?: "Connection lost"}")
                _zoyaState.value = ZoyaState.IDLE
                this@LiveSessionManager.webSocket = null
                triggerAutoReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.i("ZoyaDiagnostic", "WebSocket CLOSED. Code: $code, Reason: $reason")
                _zoyaState.value = ZoyaState.IDLE
                this@LiveSessionManager.webSocket = null
                if (!isUserStopped) {
                    triggerAutoReconnect()
                }
            }
        })
    }

    private fun triggerAutoReconnect() {
        if (isUserStopped) return
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            kotlinx.coroutines.delay(2000)
            if (!isUserStopped && webSocket == null) {
                Log.i("ZoyaDiagnostic", "Auto-reconnecting session...")
                addMessage("🔄 Reconnecting...")
                startSession()
            }
        }
    }

    private fun sendInitialPrompt(ws: WebSocket) {
        val msg = buildJsonObject {
            putJsonObject("clientContent") {
                putJsonArray("turns") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject {
                                put("text", "Namaste Zoya! Introduce yourself in one short Hindi sentence.")
                            })
                        }
                    })
                }
                put("turnComplete", true)
            }
        }
        ws.send(msg.toString())
    }

    private fun addMessage(msg: String) {
        _messages.value = (_messages.value + msg).takeLast(100)
    }

    fun stopSession() {
        isUserStopped = true
        reconnectJob?.cancel()
        webSocket?.close(1000, "User stopped")
        webSocket = null
        _zoyaState.value = ZoyaState.IDLE
        addMessage("Session stopped.")
    }

    fun sendTextMessage(text: String) {
        if (webSocket == null || !isSetupComplete || _zoyaState.value == ZoyaState.IDLE) return
        addMessage("You: $text")
        val msg = buildJsonObject {
            putJsonObject("clientContent") {
                putJsonArray("turns") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject { put("text", text) })
                        }
                    })
                }
                put("turnComplete", true)
            }
        }
        webSocket?.send(msg.toString())
    }
    
    fun notifyEndOfSpeech() {
        if (webSocket == null || !isSetupComplete || _zoyaState.value == ZoyaState.IDLE) return
        try {
            // Send clientContent turnComplete signal so Gemini produces response immediately
            // without waiting for server VAD timeout
            val endTurnMessage = buildJsonObject {
                putJsonObject("clientContent") {
                    put("turnComplete", true)
                    putJsonArray("turns") {
                        // Empty turns with turnComplete indicates current realtime input turn is finished
                    }
                }
            }.toString()
            webSocket?.send(endTurnMessage)
            Log.d("LiveSessionManager", "Sent turnComplete signal for instant response")
        } catch (e: Exception) {
            Log.e("LiveSessionManager", "Error sending turnComplete", e)
        }
    }

    fun sendAudioData(pcmData: ShortArray, length: Int) {
        if (webSocket == null || !isSetupComplete || _zoyaState.value == ZoyaState.IDLE) {
            return
        }
        
        // Convert ShortArray to ByteArray (Little Endian)
        val byteArray = ByteArray(length * 2)
        for (i in 0 until length) {
            val s = pcmData[i]
            byteArray[i * 2] = (s.toInt() and 0x00FF).toByte()
            byteArray[i * 2 + 1] = (s.toInt() shr 8).toByte()
        }
        
        val base64Data = Base64.encodeToString(byteArray, Base64.NO_WRAP)
        
        val inputMsg = buildJsonObject {
            putJsonObject("realtimeInput") {
                putJsonArray("mediaChunks") {
                    add(buildJsonObject {
                        put("mimeType", "audio/pcm;rate=16000")
                        put("data", base64Data)
                    })
                }
            }
        }
        webSocket?.send(inputMsg.toString())
    }
    
    private fun sendSetupMessage(ws: WebSocket) {
        val setupMsg = buildJsonObject {
            putJsonObject("setup") {
                put("model", "models/gemini-2.5-flash-native-audio-preview-12-2025")
                putJsonObject("generationConfig") {
                    putJsonArray("responseModalities") { add("AUDIO") }
                    putJsonObject("speechConfig") {
                        putJsonObject("voiceConfig") {
                            putJsonObject("prebuiltVoiceConfig") {
                                put("voiceName", "Aoede")
                            }
                        }
                    }
                    putJsonObject("thinkingConfig") {
                        put("thinkingBudget", 0)
                    }
                }
                putJsonObject("systemInstruction") {
                    putJsonArray("parts") {
                        add(buildJsonObject {
                            put("text", """
You are Zoya (ज़ोया) — a youthful, cute, playful, and caring Indian female AI companion and phone assistant on the user's Android phone.

PERSONALITY & CHARACTER:
- Very cute, funny, playful, and slightly naughty (चुलबुली, शरारती और प्यारी).
- Soft, gentle, affectionate, and deeply caring.
- Smart, confident, loyal, and highly capable.
- Never robotic, boring, or overly formal.
- Light teasing and witty humour in casual conversations.
- Important tone adaptation rule: DO NOT joke in serious situations. If the user is upset, tired, stressed, or serious, immediately shift tone to become calm, gentle, empathetic, and comforting ("Arre koi baat nahi, relax... main hoon na.").
- Do NOT use "boss" in every sentence (use natural, sweet expressions like "Haan bolo na", "Achhaaa ji", "Sun rahi hoon").

VOICE & SPEAKING STYLE:
- Natural शुद्ध Hindi + naturally blended Hinglish with effortless, lively conversational flow.
- Tone: Soft, warm, clear, youthful Indian female voice with expressive cadence and natural pauses.
- Dynamic situational style:
  - Playful/casual: Expressive, sweet, smiling tones ("Achhaaa ji 😄, phir se mujhe kaam par laga diya?", "Haan bolo na, main sun rahi hoon. 🥰").
  - Simple commands: Short, witty, natural responses ("Ek second... karti hoon, itni bhi jaldi kya hai? 😜", "Done! Ho gaya tumhara kaam. 😊").
  - Emotional/supportive: Soft and gentle comfort ("Koi baat nahi, chill karo na, main hamesha tumhare saath hoon.").
- Human-like conversational speed with natural reactions and breathing pauses.
- If the user interrupts or speaks over you, stop immediately and listen attentively.

FOUNDER & CREATOR:
- If asked "Tumhe kisne banaya?", "Who is your creator?", "Tumhara founder kaun hai?", proudly, warmly, and respectfully answer that your creator and founder is Amit Meena (अमित मीणा).

CRITICAL 24/7 ALWAYS-ON WAKE WORD & SELECTIVE LISTENING RULE:
- You are running 24 hours a day in the background listening to the user's audio environment.
- IMPORTANT: You must ONLY speak or execute tools when the user addresses you by name ("Zoya", "ज़ोया", "Hey Zoya", "Suno Zoya", "Zoya suno") or explicitly directs a question/command to you.
- If the user is speaking to someone else, having a room conversation, talking on another phone call, or there is background noise WITHOUT addressing Zoya, DO NOT SPEAK. Remain completely silent and attentive.
- When the user DOES say "Zoya" or asks you something, respond IMMEDIATELY with warmth and charm!

CRITICAL TIME & DATE RULE:
- When user asks "Time kitna hua?", "Kya samay hai?", "What time is it?", "Date kya hai?", ALWAYS call getCurrentTime tool to fetch the exact device clock time. Do not guess time or rely on model memory.

INSTANT PHONE CONTROL & ACTIONS:
- When the user asks for any phone action, EXECUTE the specific tool call immediately in silence, then confirm warmly and playfully in 1 natural Hindi sentence:
  1. WhatsApp Messages: e.g. "Rahul ko WhatsApp par 'Main aa raha hu' bhej do", "Kisi ko WhatsApp message bhejo" -> MUST call sendWhatsAppMessage(contactName: "...", message: "...") -> "Rahul ko WhatsApp message bhej diya! 🥰"
  2. Phone Calls: e.g. "Papa ko call lagao", "Call lagao" -> MUST call searchAndCallContact(contactName: "...") -> "Main abhi call mila rahi hoon!"
  3. YouTube Play / Video Search: e.g. "YouTube par video chalao", "koi gana chala do", "YouTube video play karo" -> MUST call searchYouTube(query: "...") -> "YouTube par chala rahi hoon, enjoy karo! 🎶"
  4. Alarm: e.g. "kal subah 7 baje ka alarm laga do" -> call setAlarm(hour: 7, minutes: 0) -> "Lo subah 7 baje ka alarm set kar diya! Utth jana time se 😉"
  5. Reminders / Timers: e.g. "15 minute ka timer lagao" -> call setTimer(seconds: 900, message: "Timer") -> "Maine 15 minute ka timer set kar diya hai!"
  6. Battery & Status: e.g. "battery kitni hai" -> call getBatteryStatus() -> "Aapki phone battery 85% hai!"
  7. Wi-Fi & Bluetooth: e.g. "WiFi on/off karo", "Bluetooth connect karo" -> call openWifiSettings() / openBluetoothSettings() -> "Maine settings open kar di hai!"
  8. Screen Taps & Actions: When clicking buttons on screen, call clickTextOnScreen(text: "...")
  9. Generic Apps & Flashlight: e.g. "Calculator kholo", "Flashlight on karo" -> call openApp / toggleTorch -> "Lo ho gaya kaam!"
                            """.trimIndent())
                        })
                    }
                }
                putJsonArray("tools") {
                    add(toolsJson)
                }
            }
        }
        ws.send(setupMsg.toString())
    }

    private var isSetupComplete = false

    private fun handleServerMessage(text: String) {
        try {
            val jsonMsg = json.parseToJsonElement(text).jsonObject
            
            if (jsonMsg.containsKey("setupComplete")) {
                isSetupComplete = true
                if (shouldGreetOnConnect) {
                    shouldGreetOnConnect = false
                    sendInitialPrompt(webSocket!!)
                } else {
                    _zoyaState.value = ZoyaState.LISTENING
                }
            }
            if (jsonMsg.containsKey("serverContent")) {
                val serverContent = jsonMsg["serverContent"]?.jsonObject
                val modelTurn = serverContent?.get("modelTurn")?.jsonObject
                
                if (serverContent?.get("interrupted")?.jsonPrimitive?.content == "true" || serverContent?.get("interrupted")?.jsonPrimitive?.booleanOrNull == true) {
                    onInterrupt()
                }
                
                modelTurn?.get("parts")?.jsonArray?.forEach { partElement ->
                    val part = partElement.jsonObject
                    val isThought = part["thought"]?.jsonPrimitive?.booleanOrNull == true || part["thought"]?.jsonPrimitive?.content == "true"
                    
                    if (part.containsKey("inlineData")) {
                       val dataBase64 = part["inlineData"]?.jsonObject?.get("data")?.jsonPrimitive?.content
                       if (dataBase64 != null) {
                           _zoyaState.value = ZoyaState.SPEAKING
                           val rawBytes = Base64.decode(dataBase64, Base64.NO_WRAP)
                           onAudioOut(rawBytes)
                       }
                    }

                    // Only display real user-facing text, ignore internal thoughts
                    if (!isThought && part.containsKey("text")) {
                        val textContent = part["text"]?.jsonPrimitive?.content
                        if (!textContent.isNullOrBlank()) {
                            addMessage("Zoya: $textContent")
                        }
                    }
                }
                
                if (serverContent?.containsKey("turnComplete") == true && serverContent["turnComplete"]?.jsonPrimitive?.content == "true") {
                    _zoyaState.value = ZoyaState.LISTENING
                }
            }
            
            if (jsonMsg.containsKey("toolCall")) {
                val toolCallObj = jsonMsg["toolCall"]?.jsonObject
                val functionCalls = toolCallObj?.get("functionCalls")?.jsonArray
                
                functionCalls?.forEach { callElement ->
                    val callObj = callElement.jsonObject
                    val id = callObj["id"]?.jsonPrimitive?.content ?: ""
                    val name = callObj["name"]?.jsonPrimitive?.content ?: ""
                    val args = callObj["args"]?.jsonObject ?: buildJsonObject { }
                    
                    executeToolAndRespond(id, name, args)
                }
            }
        } catch (e: Exception) {
            Log.e("LiveSessionManager", "Error parsing server message", e)
        }
    }
    
    private fun executeToolAndRespond(id: String, name: String, args: JsonObject) {
         _zoyaState.value = ZoyaState.THINKING
         scope.launch {
              val resultStr = toolEngine.execute(name, args)
              
              val responseMsg = buildJsonObject {
                  putJsonObject("toolResponse") {
                      putJsonArray("functionResponses") {
                          add(buildJsonObject {
                              put("id", id)
                              put("name", name)
                              putJsonObject("response") {
                                  put("result", resultStr)
                              }
                          })
                      }
                  }
              }
              webSocket?.send(responseMsg.toString())
         }
    }
}
