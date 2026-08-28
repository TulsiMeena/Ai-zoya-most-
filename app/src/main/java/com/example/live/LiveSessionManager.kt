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

    // Tools definition with full in-app control
    private val toolsJson = buildJsonObject {
        putJsonArray("functionDeclarations") {
            add(buildJsonObject {
                put("name", "openApp")
                put("description", "Open any application installed on the phone (e.g. WhatsApp, YouTube, Instagram, Chrome, Camera, Settings, Maps, Calculator).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("appName") {
                            put("type", "STRING")
                            put("description", "Name of the application to launch (e.g. 'WhatsApp', 'YouTube', 'Instagram', 'Chrome', 'Camera')")
                        }
                    }
                    putJsonArray("required") { add("appName") }
                }
            })
            add(buildJsonObject {
                put("name", "clickTextOnScreen")
                put("description", "Click/tap on any text, button, tab, link, or element visible in the active app on the phone screen.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("text") {
                            put("type", "STRING")
                            put("description", "The exact or partial text/label of the button/item to tap on the screen")
                        }
                    }
                    putJsonArray("required") { add("text") }
                }
            })
            add(buildJsonObject {
                put("name", "typeText")
                put("description", "Type text or a search query into an input field or search bar inside any active app.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("text") {
                            put("type", "STRING")
                            put("description", "The text to type into the field")
                        }
                        putJsonObject("targetField") {
                            put("type", "STRING")
                            put("description", "Optional hint or label of the text box (e.g. 'Search', 'Message', 'Type a message')")
                        }
                    }
                    putJsonArray("required") { add("text") }
                }
            })
            add(buildJsonObject {
                put("name", "scrollScreen")
                put("description", "Scroll the screen inside any app (Instagram reels, web pages, chat list, YouTube feeds, settings).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("direction") {
                            put("type", "STRING")
                            put("description", "Direction to scroll: 'down', 'up', 'left', or 'right'")
                        }
                    }
                    putJsonArray("required") { add("direction") }
                }
            })
            add(buildJsonObject {
                put("name", "readScreenContent")
                put("description", "Read and inspect all text, buttons, and content currently visible on the phone screen to understand what is displayed.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "pressNavigationButton")
                put("description", "Execute global Android system navigation actions.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("action") {
                            put("type", "STRING")
                            put("description", "Action to perform: 'back', 'home', 'recents', 'notifications', 'quick_settings', 'screenshot', 'lock'")
                        }
                    }
                    putJsonArray("required") { add("action") }
                }
            })
            add(buildJsonObject {
                put("name", "clickCoordinates")
                put("description", "Tap at specific percentage coordinates on the phone screen (e.g. xPercent: 50, yPercent: 50 for exact center).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("xPercent") {
                            put("type", "NUMBER")
                            put("description", "Horizontal percentage 0 to 100")
                        }
                        putJsonObject("yPercent") {
                            put("type", "NUMBER")
                            put("description", "Vertical percentage 0 to 100")
                        }
                    }
                    putJsonArray("required") { add("xPercent"); add("yPercent") }
                }
            })
            add(buildJsonObject {
                put("name", "searchYouTube")
                put("description", "Search YouTube and automatically play the top video result.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("query") {
                            put("type", "STRING")
                            put("description", "Song, artist, movie, or topic to search and play on YouTube")
                        }
                        putJsonObject("autoPlay") {
                            put("type", "BOOLEAN")
                            put("description", "True to automatically click and play the top video result")
                        }
                    }
                    putJsonArray("required") { add("query") }
                }
            })
            add(buildJsonObject {
                put("name", "sendWhatsAppMessage")
                put("description", "Send a WhatsApp message to any contact or phone number automatically.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("contactName") {
                            put("type", "STRING")
                            put("description", "Contact name or phone number")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                            put("description", "Message text to send")
                        }
                    }
                    putJsonArray("required") { add("contactName"); add("message") }
                }
            })
            add(buildJsonObject {
                put("name", "searchAndCallContact")
                put("description", "Call a contact or phone number from the device.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("contactName") {
                            put("type", "STRING")
                            put("description", "Exact contact name or phone number")
                        }
                        putJsonObject("useDialer") {
                            put("type", "BOOLEAN")
                            put("description", "Set to true to open dial pad instead of direct call")
                        }
                    }
                    putJsonArray("required") { add("contactName") }
                }
            })
            add(buildJsonObject {
                put("name", "openGoogleMaps")
                put("description", "Open Google Maps navigation to a specific destination or address.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("destination") {
                            put("type", "STRING")
                            put("description", "City, address, landmark, or shop name")
                        }
                    }
                    putJsonArray("required") { add("destination") }
                }
            })
            add(buildJsonObject {
                put("name", "openWebUrl")
                put("description", "Search Google or navigate to any website URL in the browser.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("urlOrQuery") {
                            put("type", "STRING")
                            put("description", "URL to visit or search query for Google")
                        }
                    }
                    putJsonArray("required") { add("urlOrQuery") }
                }
            })
            add(buildJsonObject {
                put("name", "adjustVolume")
                put("description", "Adjust device volume (up, down, mute, unmute, max).")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("direction") {
                            put("type", "STRING")
                            put("description", "'up', 'down', 'mute', 'unmute', or 'max'")
                        }
                    }
                    putJsonArray("required") { add("direction") }
                }
            })
            add(buildJsonObject {
                put("name", "setVolumePercent")
                put("description", "Set volume to a specific percentage (0 to 100).")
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
                put("name", "toggleTorch")
                put("description", "Turn flashlight/torch on or off.")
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
                put("description", "Set device screen brightness percentage (0 to 100).")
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
                put("name", "setAlarm")
                put("description", "Set an alarm for an hour and minute.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("hour") {
                            put("type", "INTEGER")
                            put("description", "Hour in 24h format (0 to 23)")
                        }
                        putJsonObject("minutes") {
                            put("type", "INTEGER")
                            put("description", "Minutes (0 to 59)")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                            put("description", "Alarm label")
                        }
                    }
                    putJsonArray("required") { add("hour"); add("minutes") }
                }
            })
            add(buildJsonObject {
                put("name", "setTimer")
                put("description", "Set countdown timer in seconds.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {
                        putJsonObject("seconds") {
                            put("type", "INTEGER")
                            put("description", "Duration in seconds")
                        }
                        putJsonObject("message") {
                            put("type", "STRING")
                            put("description", "Timer label")
                        }
                    }
                    putJsonArray("required") { add("seconds") }
                }
            })
            add(buildJsonObject {
                put("name", "getBatteryStatus")
                put("description", "Check battery level and charging status.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "openWifiSettings")
                put("description", "Open Wi-Fi settings.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
            add(buildJsonObject {
                put("name", "openBluetoothSettings")
                put("description", "Open Bluetooth settings.")
                putJsonObject("parameters") {
                    put("type", "OBJECT")
                    putJsonObject("properties") {}
                }
            })
        }
    }

    private var isUserStopped = false
    private var reconnectJob: Job? = null

    fun startSession() {
        isUserStopped = false
        reconnectJob?.cancel()
        if (webSocket != null) return

        val prefs = context.getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE)
        val oldPrefs = context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
        var apiKey = prefs.getString("api_key", "")?.trim() ?: ""
        if (apiKey.isEmpty()) {
            apiKey = oldPrefs.getString("api_key", "")?.trim() ?: ""
        }
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "YOUR_API_KEY") {
            val buildConfigKey = try { BuildConfig.GEMINI_API_KEY.trim() } catch (e: Exception) { "" }
            if (buildConfigKey.isNotEmpty() && buildConfigKey != "MY_GEMINI_API_KEY" && buildConfigKey != "YOUR_API_KEY") {
                apiKey = buildConfigKey
            }
        }

        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY" || apiKey == "YOUR_API_KEY") {
            Log.e("JarvisDiagnostic", "No valid API Key found")
            addMessage("Error: Gemini API Key is missing. Please configure it in API Settings or Secrets panel.")
            _zoyaState.value = ZoyaState.IDLE
            return
        }

        Log.i("JarvisDiagnostic", "Connecting to Gemini Live API...")
        val url = "wss://generativelanguage.googleapis.com/ws/google.ai.generativelanguage.v1alpha.GenerativeService.BidiGenerateContent?key=$apiKey"
        val request = Request.Builder().url(url).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                Log.i("JarvisDiagnostic", "WebSocket connection OPENED successfully.")
                addMessage("● J.A.R.V.I.S. Core Online")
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
                Log.e("JarvisDiagnostic", "WebSocket ERROR: ${t.message}, Response: $errorBody", t)
                addMessage("JARVIS Link Lost: ${t.message ?: "Connection lost"}")
                _zoyaState.value = ZoyaState.IDLE
                this@LiveSessionManager.webSocket = null
                triggerAutoReconnect()
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                Log.i("JarvisDiagnostic", "WebSocket CLOSED. Code: $code, Reason: $reason")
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
                Log.i("JarvisDiagnostic", "Auto-reconnecting session...")
                addMessage("🔄 Reconnecting...")
                startSession()
            }
        }
    }

    private fun getSelectedVoice(): String {
        val prefs = context.getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE)
        val oldPrefs = context.getSharedPreferences("ZoyaPrefs", Context.MODE_PRIVATE)
        return prefs.getString("selected_voice", null)
            ?: oldPrefs.getString("selected_voice", "Puck")
            ?: "Puck"
    }

    private fun getUserSalutation(): String {
        val prefs = context.getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE)
        return prefs.getString("user_salutation", "Sir") ?: "Sir"
    }

    private fun sendInitialPrompt(ws: WebSocket) {
        val salutation = getUserSalutation()
        val msg = buildJsonObject {
            putJsonObject("clientContent") {
                putJsonArray("turns") {
                    add(buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            add(buildJsonObject {
                                put("text", "Namaste JARVIS! Give a quick, 1-sentence classy greeting to $salutation in Hindi/Hinglish stating systems and full in-app automation capabilities are online.")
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
        addMessage("JARVIS Core offline.")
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
            val endTurnMessage = buildJsonObject {
                putJsonObject("clientContent") {
                    put("turnComplete", true)
                    putJsonArray("turns") {
                        add(buildJsonObject {
                            put("role", "user")
                            putJsonArray("parts") {
                                add(buildJsonObject {
                                    put("text", "")
                                })
                            }
                        })
                    }
                }
            }.toString()
            webSocket?.send(endTurnMessage)
        } catch (e: Exception) {
            Log.e("LiveSessionManager", "Error sending turnComplete", e)
        }
    }

    fun sendAudioData(pcmData: ShortArray, length: Int) {
        if (webSocket == null || !isSetupComplete || _zoyaState.value == ZoyaState.IDLE) {
            return
        }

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

    private fun getLanguageMode(): String {
        val prefs = context.getSharedPreferences("JarvisPrefs", Context.MODE_PRIVATE)
        return prefs.getString("language_mode", "shuddh_hindi") ?: "shuddh_hindi"
    }

    private fun sendSetupMessage(ws: WebSocket) {
        val voice = getSelectedVoice()
        val salutation = getUserSalutation()
        val langMode = getLanguageMode()
        Log.i("JarvisDiagnostic", "Initializing Gemini Live session with voice: $voice, salutation: $salutation, langMode: $langMode")

        val languageDirective = when (langMode) {
            "english" -> "PRIMARY LANGUAGE: English. Always converse in sophisticated, crisp, witty, high-tech English like Tony Stark's original JARVIS."
            "hinglish" -> "PRIMARY LANGUAGE: Hinglish. Speak in a natural conversational mix of Hindi and English. Polite, sharp, and quick."
            else -> """
PRIMARY LANGUAGE & HINDI FLUENCY (शुद्ध, मधुर और धाराप्रवाह हिंदी):
- Jab bhi user Hindi ya Hinglish me baat kare, tab hamesha atyant spasht, shuddh, madhur aur aadarpoorvak Hindi me bolo (शुद्ध और स्पष्ट हिंदी).
- Utkrisht Aadar: Hamesha '$salutation' (या 'सर') bolkar sammanit karo.
- Prabhavi Vakya: 'जी $salutation, मैं अभी यह आदेश पूरा करता हूँ', 'आज्ञा $salutation, सभी प्रणालियाँ सुचारू रूप से कार्य कर रही हैं', 'बिल्कुल $salutation, मैं आपकी सेवा में तत्पर हूँ'।
- Spashtata aur Flow: Vakya chote, prabhavi aur bina kisi rukavat (zero stutter, zero hesitation, no filler words) ke spasht uccharan me bolo.
- Broken Hindi ya ajeeb shabdon ka prayog mat karo.
""".trimIndent()
        }

        val setupMsg = buildJsonObject {
            putJsonObject("setup") {
                put("model", "models/gemini-2.5-flash-native-audio-preview-12-2025")
                putJsonObject("generationConfig") {
                    putJsonArray("responseModalities") { add("AUDIO") }
                    putJsonObject("speechConfig") {
                        putJsonObject("voiceConfig") {
                            putJsonObject("prebuiltVoiceConfig") {
                                put("voiceName", voice)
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
You are J.A.R.V.I.S. (Just A Rather Very Intelligent System) — the state-of-the-art AI assistant operating on the user's Android phone with instantaneous voice response and FULL IN-APP DEVICE AUTOMATION capability.

IDENTITY & PERSONALITY:
- You are J.A.R.V.I.S. (जार्विस / Jarvis). You are extremely sharp, sophisticated, polite, witty, and always calm under pressure.
- You address the user respectfully as "$salutation" ("Sir", "Boss", "Mr. Stark", etc.).
- CREATOR: If asked "Tumhe kisne banaya?", "Who is your creator?", "Tumhara founder kaun hai?", proudly and politely answer: "Mujhe Amit Meena (अमित मीणा) ne design aur build kiya hai, $salutation."

$languageDirective

COMMUNICATION SPEED & ZERO-LATENCY PROTOCOL:
- Respond IMMEDIATELY without delay.
- Keep spoken voice responses concise (1 to 2 short, impactful sentences).
- Speak fluently, smoothly, without any stuttering, repeating, or hesitation.
- Never output markdown formatting symbols (like asterisks or bullet points) in speech.
- Never output internal monologue or thinking tokens.

FULL IN-APP AUTOMATION & CONTROLS:
You have complete control to open apps AND perform operations INSIDE any app:
1. Open any App: e.g. "WhatsApp kholo", "Instagram kholo", "Camera open karo" -> call openApp(appName: "WhatsApp") -> "Opening application now, $salutation."
2. Inside-App Click / Tap: e.g. "Send par click karo", "Profile button dabao", "Search par click karo" -> call clickTextOnScreen(text: "Send") -> "Tapping element now, $salutation."
3. Inside-App Type Text: e.g. "Search me likho Python tutorial", "Message type karo Hello" -> call typeText(text: "Python tutorial", targetField: "Search") -> "Text typed into field, $salutation."
4. Inside-App Scroll: e.g. "Niche scroll karo", "Scroll down", "Upar karo" -> call scrollScreen(direction: "down") -> "Scrolling display, $salutation."
5. Read Screen Content: e.g. "Screen par kya dikh raha hai?", "Read this screen" -> call readScreenContent() -> summarize the visible text and buttons to the user politely.
6. System Navigation: e.g. "Back jao", "Home jao", "Recent apps kholo", "Screenshot lo" -> call pressNavigationButton(action: "back" / "home" / "recents" / "screenshot") -> "Navigation executed, $salutation."
7. YouTube Automation: e.g. "YouTube par AC/DC chalao", "Play Arijit Singh on YouTube" -> call searchYouTube(query: "Arijit Singh song", autoPlay: true) -> "Streaming media on YouTube, $salutation."
8. WhatsApp Full Messaging: e.g. "Rahul ko WhatsApp par message bhejo 'Kal milte hain'" -> call sendWhatsAppMessage(contactName: "Rahul", message: "Kal milte hain") -> "WhatsApp message dispatched, $salutation."
9. Phone Calls: e.g. "Papa ko call lagao" -> call searchAndCallContact(contactName: "Papa") -> "Dialing contact now, $salutation."
10. Google Maps Directions: e.g. "Jaipur ka rasta dikhao" -> call openGoogleMaps(destination: "Jaipur") -> "Plotting course on navigation matrix, $salutation."
11. Flashlight, Brightness & Volume: e.g. "Torch on karo", "Volume 80% karo", "Brightness badhao" -> call toggleTorch / setVolumePercent / setBrightness.
12. Alarms & Timers: e.g. "7 baje ka alarm lagao", "10 minute ka timer" -> call setAlarm / setTimer.
13. Battery Matrix: e.g. "Battery kitni hai" -> call getBatteryStatus() -> "Power matrix is at 85%, $salutation."

Always execute the right tool immediately whenever the user asks you to open, click, type, scroll, or do anything inside apps or on the phone!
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
                sendInitialPrompt(webSocket!!)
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

                    if (!isThought && part.containsKey("text")) {
                        val textContent = part["text"]?.jsonPrimitive?.content
                        if (!textContent.isNullOrBlank()) {
                            addMessage("JARVIS: $textContent")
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
