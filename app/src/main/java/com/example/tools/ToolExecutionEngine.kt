package com.example.tools

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import com.example.accessibility.ZoyaAccessibilityService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

class ToolExecutionEngine(private val context: Context) {

    suspend fun execute(name: String, args: JsonObject): String = withContext(Dispatchers.IO) {
        try {
            when (name) {
                // 1. OPEN APP
                "openApp" -> {
                    val appName = args["packageName"]?.jsonPrimitive?.content
                        ?: args["appName"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing appName/packageName"
                    openAppGeneric(appName)
                }

                // 2. IN-APP CLICK
                "clickTextOnScreen", "clickElementOnScreen" -> {
                    val text = args["text"]?.jsonPrimitive?.content
                        ?: args["query"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing text/query to click"
                    val success = ZoyaAccessibilityService.clickTextOnScreen(text)
                    if (success) "Successfully tapped on '$text' on screen."
                    else "Could not locate '$text' on screen. Trying with scroll might help, or verify Accessibility Service is enabled."
                }

                // 3. IN-APP TYPE TEXT / SEARCH
                "typeText", "inputTextOnScreen" -> {
                    val text = args["text"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing text to type"
                    val targetField = args["targetField"]?.jsonPrimitive?.content
                    val append = args["append"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                    val success = ZoyaAccessibilityService.typeTextOnScreen(text, targetField, append)
                    if (success) "Successfully typed '$text' into the text field."
                    else "Could not find an active text input field. Please tap on the text box first or ensure the app is open."
                }

                // 4. SCROLL / SWIPE
                "scrollScreen" -> {
                    val direction = args["direction"]?.jsonPrimitive?.content ?: "down"
                    val success = ZoyaAccessibilityService.scrollScreen(direction)
                    if (success) "Scrolled $direction on screen."
                    else "Unable to scroll screen. Please verify Accessibility Service permissions."
                }

                // 5. READ SCREEN CONTENT
                "readScreenContent" -> {
                    ZoyaAccessibilityService.readScreenContent()
                }

                // 6. GLOBAL NAVIGATION (Back, Home, Recents, Notifications, QuickSettings, Screenshot)
                "pressNavigationButton", "performGlobalAction" -> {
                    val action = args["action"]?.jsonPrimitive?.content ?: "back"
                    val success = ZoyaAccessibilityService.performGlobal(action)
                    if (success) "Executed navigation action: $action"
                    else "Failed to execute navigation action. Accessibility Service might be offline."
                }

                // 7. CLICK COORDINATES (Percentage)
                "clickCoordinates" -> {
                    val x = args["xPercent"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 50f
                    val y = args["yPercent"]?.jsonPrimitive?.content?.toFloatOrNull() ?: 50f
                    val success = ZoyaAccessibilityService.clickCoordinatesPercent(x, y)
                    if (success) "Tapped screen at ($x%, $y%)."
                    else "Failed to tap coordinates."
                }

                // 8. CALL CONTACT
                "searchAndCallContact" -> {
                    val contactName = args["contactName"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing contactName"
                    val useDialer = args["useDialer"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: false
                    val simSlot = args["simSlot"]?.jsonPrimitive?.content?.toIntOrNull()
                    callContact(contactName, useDialer, simSlot)
                }

                // 9. WHATSAPP AUTO MESSAGE
                "sendWhatsAppMessage" -> {
                    val contactName = args["contactName"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing contactName"
                    val message = args["message"]?.jsonPrimitive?.content ?: ""
                    sendWhatsApp(contactName, message)
                }

                // 10. GMAIL DRAFT
                "sendGmail" -> {
                    val recipient = args["recipientEmail"]?.jsonPrimitive?.content ?: ""
                    val subject = args["subject"]?.jsonPrimitive?.content ?: ""
                    val body = args["body"]?.jsonPrimitive?.content ?: ""
                    sendEmail(recipient, subject, body)
                }

                // 11. YOUTUBE SEARCH & AUTO PLAY
                "searchYouTube" -> {
                    val query = args["query"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing query"
                    val autoPlay = args["autoPlay"]?.jsonPrimitive?.content?.toBooleanStrictOrNull() ?: true
                    searchYouTube(query, autoPlay)
                }

                // 12. MAPS NAVIGATION
                "openGoogleMaps" -> {
                    val destination = args["destination"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing destination"
                    openGoogleMaps(destination)
                }

                // 13. WEB URL / GOOGLE SEARCH
                "openWebUrl" -> {
                    val urlOrQuery = args["urlOrQuery"]?.jsonPrimitive?.content
                        ?: return@withContext "Error: Missing urlOrQuery"
                    openBrowser(urlOrQuery)
                }

                // 14. VOLUME CONTROLS
                "adjustVolume" -> {
                    val direction = args["direction"]?.jsonPrimitive?.content ?: "up"
                    adjustSystemVolume(direction)
                }
                "setVolumePercent" -> {
                    val percent = args["percent"]?.jsonPrimitive?.content?.toIntOrNull() ?: 50
                    setVolumePercent(percent)
                }

                // 15. FLASHLIGHT / TORCH
                "toggleTorch" -> {
                    val state = args["state"]?.jsonPrimitive?.content ?: "on"
                    toggleTorch(state)
                }

                // 16. BRIGHTNESS
                "setBrightness" -> {
                    val level = args["level"]?.jsonPrimitive?.content?.toIntOrNull() ?: 50
                    setBrightness(level)
                }

                // 17. ALARM & TIMER
                "setAlarm" -> {
                    val hour = args["hour"]?.jsonPrimitive?.content?.toIntOrNull() ?: 7
                    val minutes = args["minutes"]?.jsonPrimitive?.content?.toIntOrNull() ?: 0
                    val message = args["message"]?.jsonPrimitive?.content ?: ""
                    setAlarm(hour, minutes, message)
                }
                "setTimer" -> {
                    val seconds = args["seconds"]?.jsonPrimitive?.content?.toIntOrNull() ?: 60
                    val message = args["message"]?.jsonPrimitive?.content ?: ""
                    setTimer(seconds, message)
                }

                // 18. SYSTEM INFO & PANELS
                "getBatteryStatus" -> getBatteryStatus()
                "getSimCardInfo" -> getSimCardInfo()
                "openNotificationPanel" -> {
                    if (ZoyaAccessibilityService.performGlobal("notifications")) "Opened notification panel."
                    else "Failed to open notification panel."
                }
                "openQuickSettings" -> {
                    if (ZoyaAccessibilityService.performGlobal("quick_settings")) "Opened quick settings panel."
                    else "Failed to open quick settings."
                }
                "openWifiSettings" -> openWifiSettings()
                "openBluetoothSettings" -> openBluetoothSettings()
                "playMedia" -> {
                    val query = args["query"]?.jsonPrimitive?.content ?: ""
                    playMedia(query)
                }

                else -> "Error: Tool $name not found."
            }
        } catch (e: Exception) {
            "Error executing $name: ${e.message}"
        }
    }

    private fun openAppGeneric(appName: String): String {
        val lowerName = appName.lowercase().trim()

        if (lowerName == "camera" || lowerName == "kamera" || lowerName == "photo") {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            return try {
                context.startActivity(intent)
                "Camera opened successfully."
            } catch (e: Exception) {
                "Failed to open Camera: ${e.message}"
            }
        }

        val pm = context.packageManager
        val packages = pm.getInstalledApplications(0)

        var targetPackage: String? = null
        for (app in packages) {
            val name = pm.getApplicationLabel(app).toString().lowercase()
            if (name == lowerName || name.contains(lowerName) || app.packageName.lowercase().contains(lowerName)) {
                targetPackage = app.packageName
                break
            }
        }

        if (targetPackage == null) {
            // Direct alias mappings
            targetPackage = when (lowerName) {
                "whatsapp" -> "com.whatsapp"
                "youtube" -> "com.google.android.youtube"
                "instagram", "insta" -> "com.instagram.android"
                "facebook", "fb" -> "com.facebook.katana"
                "chrome", "google chrome", "browser" -> "com.android.chrome"
                "spotify" -> "com.spotify.music"
                "maps", "google maps" -> "com.google.android.apps.maps"
                "gmail", "mail" -> "com.google.android.gm"
                "settings" -> "com.android.settings"
                "play store", "playstore" -> "com.android.vending"
                "calculator" -> "com.google.android.calculator"
                "clock" -> "com.google.android.deskclock"
                else -> null
            }
        }

        if (targetPackage == null) {
            return "Could not find an installed app matching '$appName'"
        }

        val launchIntent = pm.getLaunchIntentForPackage(targetPackage)
        if (launchIntent != null) {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return "App '$appName' launched successfully. I am ready to operate inside it."
        }
        return "Could not launch app '$appName'"
    }

    private fun callContact(nameOrNumber: String, useDialer: Boolean = false, simSlot: Int? = null): String {
        val isNumber = nameOrNumber.count { it.isDigit() } >= 7 || nameOrNumber.matches(Regex("^[0-9+\\-*#]+$"))

        val number = if (isNumber) {
            nameOrNumber.replace(Regex("[^0-9+*#]"), "")
        } else {
            val matches = findContacts(nameOrNumber)
            if (matches.isEmpty()) return "Could not find a phone number for '$nameOrNumber'. Please verify the name in your contacts."
            matches.first().second
        }

        val action = if (useDialer) Intent.ACTION_DIAL else Intent.ACTION_CALL
        val callIntent = Intent(action).apply {
            data = Uri.parse("tel:$number")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        if (!useDialer && simSlot != null) {
            try {
                val slotIndex = simSlot - 1
                callIntent.putExtra("com.android.phone.force.slot", true)
                callIntent.putExtra("com.android.phone.extra.slot", slotIndex)
                callIntent.putExtra("simSlot", slotIndex)
            } catch (e: Exception) {
                // ignore
            }
        }

        return try {
            context.startActivity(callIntent)
            if (useDialer) "Opened dialer for $nameOrNumber ($number)" else "Calling $nameOrNumber ($number)..."
        } catch (e: SecurityException) {
            "Missing CALL_PHONE permission."
        } catch (e: Exception) {
            "Failed to make call: ${e.message}"
        }
    }

    private fun sendWhatsApp(nameOrNumber: String, message: String): String {
        val isNumber = nameOrNumber.count { it.isDigit() } >= 7 || nameOrNumber.matches(Regex("^[0-9+\\-*#]+$"))

        val number = if (isNumber) {
            nameOrNumber
        } else {
            val matches = findContacts(nameOrNumber)
            if (matches.isEmpty()) return "Could not find a phone number for '$nameOrNumber' in contacts."
            matches.first().second
        }

        val cleanNumber = number.replace(Regex("[^0-9+]"), "")
        val url = "https://api.whatsapp.com/send?phone=$cleanNumber&text=${Uri.encode(message)}"
        val intent = Intent(Intent.ACTION_VIEW).apply {
            data = Uri.parse(url)
            setPackage("com.whatsapp")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return try {
            ZoyaAccessibilityService.shouldAutoClick = true
            context.startActivity(intent)
            "Opening WhatsApp chat with $nameOrNumber and automatically transmitting message."
        } catch (e: Exception) {
            ZoyaAccessibilityService.shouldAutoClick = false
            "WhatsApp is not installed on this device."
        }
    }

    private fun sendEmail(recipient: String, subject: String, body: String): String {
        val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
            data = Uri.parse("mailto:")
            putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(emailIntent)
            "Drafted email to $recipient."
        } catch (e: Exception) {
            "No email application found."
        }
    }

    private suspend fun searchYouTube(query: String, autoPlay: Boolean = true): String {
        val intent = Intent(Intent.ACTION_SEARCH).apply {
            setPackage("com.google.android.youtube")
            putExtra("query", query)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (autoPlay) {
                // Wait briefly for YouTube search results to render, then click the top video
                delay(2200)
                ZoyaAccessibilityService.clickCoordinatesPercent(50f, 32f)
                "Opened YouTube, searched '$query', and auto-played top video."
            } else {
                "Opened YouTube search for '$query'."
            }
        } catch (e: Exception) {
            // Fallback to web YouTube
            openBrowser("https://www.youtube.com/results?search_query=${Uri.encode(query)}")
            "Opened YouTube web search for '$query'."
        }
    }

    private fun openGoogleMaps(destination: String): String {
        val gmmIntentUri = Uri.parse("google.navigation:q=${Uri.encode(destination)}")
        val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(mapIntent)
            "Opening Google Maps navigation to $destination."
        } catch (e: Exception) {
            val webMap = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(destination)}")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(webMap)
            "Opened Maps search for $destination."
        }
    }

    private fun openBrowser(urlOrQuery: String): String {
        val isUrl = urlOrQuery.startsWith("http://") || urlOrQuery.startsWith("https://") || urlOrQuery.contains(".com") || urlOrQuery.contains(".org")
        val targetUrl = if (isUrl) {
            if (!urlOrQuery.startsWith("http")) "https://$urlOrQuery" else urlOrQuery
        } else {
            "https://www.google.com/search?q=${Uri.encode(urlOrQuery)}"
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "Navigated to $targetUrl"
        } catch (e: Exception) {
            "Failed to open browser: ${e.message}"
        }
    }

    private fun findContacts(namePattern: String): List<Pair<String, String>> {
        if (context.checkSelfPermission(android.Manifest.permission.READ_CONTACTS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return emptyList()
        }
        return try {
            val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
            val projection = arrayOf(
                ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER
            )
            val cleanPattern = namePattern.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()
            val matches = mutableListOf<Pair<String, String>>()

            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)

                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx) ?: continue
                    val num = cursor.getString(numIdx) ?: continue
                    val cleanName = name.lowercase().replace(Regex("[^a-z0-9 ]"), "").trim()

                    if (cleanName.contains(cleanPattern) || cleanPattern.contains(cleanName)) {
                        matches.add(Pair(name, num))
                    }
                }
            }
            matches.distinctBy { it.second }
        } catch (e: Exception) {
            emptyList()
        }
    }

    private fun adjustSystemVolume(direction: String): String {
        val ctx = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) context.createAttributionContext("zoya_audio") else context
        val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val streamType = android.media.AudioManager.STREAM_MUSIC
        return try {
            when (direction.lowercase()) {
                "up", "increase" -> {
                    audioManager.adjustStreamVolume(streamType, android.media.AudioManager.ADJUST_RAISE, android.media.AudioManager.FLAG_SHOW_UI)
                    "Volume increased."
                }
                "down", "decrease" -> {
                    audioManager.adjustStreamVolume(streamType, android.media.AudioManager.ADJUST_LOWER, android.media.AudioManager.FLAG_SHOW_UI)
                    "Volume decreased."
                }
                "mute" -> {
                    audioManager.adjustStreamVolume(streamType, android.media.AudioManager.ADJUST_MUTE, android.media.AudioManager.FLAG_SHOW_UI)
                    "Volume muted."
                }
                "unmute" -> {
                    audioManager.adjustStreamVolume(streamType, android.media.AudioManager.ADJUST_UNMUTE, android.media.AudioManager.FLAG_SHOW_UI)
                    "Volume unmuted."
                }
                "max" -> {
                    val maxVol = audioManager.getStreamMaxVolume(streamType)
                    audioManager.setStreamVolume(streamType, maxVol, android.media.AudioManager.FLAG_SHOW_UI)
                    "Volume set to maximum."
                }
                else -> "Unknown volume action: $direction"
            }
        } catch (e: Exception) {
            "Failed to adjust volume: ${e.message}"
        }
    }

    private fun setVolumePercent(percent: Int): String {
        return try {
            val ctx = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) context.createAttributionContext("zoya_audio") else context
            val audioManager = ctx.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
            val streamType = android.media.AudioManager.STREAM_MUSIC
            val maxVol = audioManager.getStreamMaxVolume(streamType)
            val target = (maxVol * percent.coerceIn(0, 100)) / 100
            audioManager.setStreamVolume(streamType, target, android.media.AudioManager.FLAG_SHOW_UI)
            "Volume set to $percent%."
        } catch (e: Exception) {
            "Failed to set volume: ${e.message}"
        }
    }

    private fun toggleTorch(state: String): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as android.hardware.camera2.CameraManager
            val cameraId = cameraManager.cameraIdList[0]
            val enable = state.lowercase() == "on" || state.lowercase() == "true"
            cameraManager.setTorchMode(cameraId, enable)
            "Flashlight turned ${if (enable) "ON" else "OFF"}."
        } catch (e: Exception) {
            "Failed to toggle flashlight: ${e.message}"
        }
    }

    private fun setBrightness(level: Int): String {
        return try {
            if (!Settings.System.canWrite(context)) {
                val intent = Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Please permit Write Settings to adjust screen brightness."
            } else {
                val brightness = (level.coerceIn(0, 100) * 255) / 100
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, brightness)
                "Brightness set to $level%."
            }
        } catch (e: Exception) {
            "Failed to set brightness: ${e.message}"
        }
    }

    private fun setAlarm(hour: Int, minutes: Int, message: String): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minutes)
                if (message.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            String.format(java.util.Locale.US, "Alarm configured for %02d:%02d%s", hour, minutes, if (message.isNotBlank()) " ($message)" else "")
        } catch (e: Exception) {
            "Failed to set alarm: ${e.message}"
        }
    }

    private fun setTimer(seconds: Int, message: String): String {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, seconds)
                if (message.isNotBlank()) putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            val minutes = seconds / 60
            "Timer set for ${if (minutes > 0) "$minutes minutes" else "$seconds seconds"}."
        } catch (e: Exception) {
            "Failed to set timer: ${e.message}"
        }
    }

    private fun getBatteryStatus(): String {
        return try {
            val intent = context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra(android.os.BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(android.os.BatteryManager.EXTRA_SCALE, -1) ?: -1
            val status = intent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
            val isCharging = status == android.os.BatteryManager.BATTERY_STATUS_CHARGING || status == android.os.BatteryManager.BATTERY_STATUS_FULL
            val pct = if (level != -1 && scale != -1) (level * 100 / scale) else level
            "Device power is currently at $pct% (${if (isCharging) "Charging" else "On battery"})."
        } catch (e: Exception) {
            "Unable to read battery status: ${e.message}"
        }
    }

    private fun openWifiSettings(): String {
        return try {
            val intent = Intent(Settings.ACTION_WIFI_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            "Opened Wi-Fi settings."
        } catch (e: Exception) {
            "Failed to open Wi-Fi settings."
        }
    }

    private fun openBluetoothSettings(): String {
        return try {
            val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            context.startActivity(intent)
            "Opened Bluetooth settings."
        } catch (e: Exception) {
            "Failed to open Bluetooth settings."
        }
    }

    private fun getSimCardInfo(): String {
        if (context.checkSelfPermission(android.Manifest.permission.READ_PHONE_STATE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return "Unable to determine SIM cards because READ_PHONE_STATE is missing. Standard SIM slot will be used."
        }
        return try {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as android.telecom.TelecomManager
            val phoneAccounts = telecomManager.callCapablePhoneAccounts
            "Device has ${phoneAccounts.size} active calling SIM cards."
        } catch (e: Exception) {
            "1 active SIM available."
        }
    }

    private fun playMedia(query: String): String {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
                putExtra(android.app.SearchManager.QUERY, query)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            "Playing audio for '$query'."
        } catch (e: Exception) {
            "Failed to play media: ${e.message}"
        }
    }
}
