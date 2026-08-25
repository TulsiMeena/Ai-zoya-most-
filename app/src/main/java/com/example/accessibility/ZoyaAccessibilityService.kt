package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.DisplayMetrics
import android.util.Log
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ZoyaAccessibilityService : AccessibilityService() {

    companion object {
        const val TAG = "JarvisAccessibility"

        var shouldAutoClick = false
            set(value) {
                field = value
                if (value) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        field = false
                    }, 12000)
                }
            }

        var autoClickTargetApp = "whatsapp"
        var autoClickAction = "send"
        var instance: ZoyaAccessibilityService? = null

        fun isServiceActive(): Boolean = instance != null

        // 1. DISPATCH GESTURE CLICK AT EXACT PIXELS
        fun dispatchGestureClick(x: Float, y: Float): Boolean {
            val inst = instance ?: return false
            val path = Path()
            path.moveTo(x, y)
            path.lineTo(x, y)

            val builder = GestureDescription.Builder()
            builder.addStroke(GestureDescription.StrokeDescription(path, 0, 60))
            val gesture = builder.build()

            return inst.dispatchGesture(gesture, null, null)
        }

        // 2. DISPATCH GESTURE SWIPE / SCROLL
        fun dispatchGestureSwipe(
            startX: Float,
            startY: Float,
            endX: Float,
            endY: Float,
            durationMs: Long = 300
        ): Boolean {
            val inst = instance ?: return false
            val path = Path()
            path.moveTo(startX, startY)
            path.lineTo(endX, endY)

            val builder = GestureDescription.Builder()
            builder.addStroke(GestureDescription.StrokeDescription(path, 0, durationMs))
            val gesture = builder.build()

            return inst.dispatchGesture(gesture, null, null)
        }

        // 3. CLICK BY SCREEN PERCENTAGE (e.g. 50%, 50% for center)
        fun clickCoordinatesPercent(xPercent: Float, yPercent: Float): Boolean {
            val inst = instance ?: return false
            val wm = inst.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val displayMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getMetrics(displayMetrics)
            val screenWidth = displayMetrics.widthPixels
            val screenHeight = displayMetrics.heightPixels

            val x = (screenWidth * (xPercent.coerceIn(0f, 100f) / 100f))
            val y = (screenHeight * (yPercent.coerceIn(0f, 100f) / 100f))

            return dispatchGestureClick(x, y)
        }

        // 4. CLICK ANY TEXT / BUTTON / VIEW ON SCREEN
        fun clickTextOnScreen(queryText: String): Boolean {
            val inst = instance ?: return false
            val root = inst.rootInActiveWindow ?: return false
            val lowerQuery = queryText.trim().lowercase()

            // 1. Direct text search
            val textNodes = root.findAccessibilityNodeInfosByText(queryText)
            for (node in textNodes) {
                if (attemptClickOnNode(node)) return true
            }

            // 2. Recursive fuzzy & content-description & view-id search
            return searchAndClickNodeRecursive(root, lowerQuery)
        }

        // 5. TYPE TEXT INTO FIELD ON SCREEN
        fun typeTextOnScreen(textToType: String, targetHintOrId: String? = null, append: Boolean = false): Boolean {
            val inst = instance ?: return false
            val root = inst.rootInActiveWindow ?: return false

            var targetNode: AccessibilityNodeInfo? = null

            // If specific target hint/id provided, find it
            if (!targetHintOrId.isNullOrBlank()) {
                val searchList = root.findAccessibilityNodeInfosByText(targetHintOrId)
                for (node in searchList) {
                    if (node.isEditable || node.className?.contains("EditText", ignoreCase = true) == true) {
                        targetNode = node
                        break
                    }
                }
            }

            // If no specific target, search for focused input
            if (targetNode == null) {
                targetNode = root.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
            }

            // If still null, search first editable node in tree
            if (targetNode == null) {
                targetNode = findFirstEditableNode(root)
            }

            if (targetNode != null) {
                val existingText = targetNode.text?.toString() ?: ""
                val finalText = if (append && existingText.isNotEmpty()) "$existingText $textToType" else textToType

                val arguments = Bundle()
                arguments.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, finalText)
                val setSuccess = targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, arguments)

                if (setSuccess) {
                    Log.d(TAG, "Successfully set text: $finalText")
                    return true
                }
            }

            return false
        }

        // 6. SCROLL SCREEN (UP / DOWN / LEFT / RIGHT)
        fun scrollScreen(direction: String): Boolean {
            val inst = instance ?: return false
            val wm = inst.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val displayMetrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay.getMetrics(displayMetrics)
            val screenWidth = displayMetrics.widthPixels.toFloat()
            val screenHeight = displayMetrics.heightPixels.toFloat()

            val centerX = screenWidth / 2f
            val centerY = screenHeight / 2f

            return when (direction.lowercase().trim()) {
                "down", "scroll_down", "niche", "bottom" -> {
                    // Swipe up from 70% to 30%
                    dispatchGestureSwipe(centerX, screenHeight * 0.75f, centerX, screenHeight * 0.25f, 350)
                }
                "up", "scroll_up", "upar", "top" -> {
                    // Swipe down from 30% to 70%
                    dispatchGestureSwipe(centerX, screenHeight * 0.25f, centerX, screenHeight * 0.75f, 350)
                }
                "left", "swipe_left", "baye" -> {
                    dispatchGestureSwipe(screenWidth * 0.8f, centerY, screenWidth * 0.2f, centerY, 300)
                }
                "right", "swipe_right", "daye" -> {
                    dispatchGestureSwipe(screenWidth * 0.2f, centerY, screenWidth * 0.8f, centerY, 300)
                }
                else -> {
                    dispatchGestureSwipe(centerX, screenHeight * 0.75f, centerX, screenHeight * 0.25f, 350)
                }
            }
        }

        // 7. READ ALL VISIBLE TEXT ON SCREEN
        fun readScreenContent(): String {
            val inst = instance ?: return "Accessibility Service is not active. Please enable in Settings > Accessibility."
            val root = inst.rootInActiveWindow ?: return "Screen is currently blank or inaccessible."

            val stringBuilder = StringBuilder()
            val packageName = root.packageName?.toString() ?: "Unknown App"
            stringBuilder.append("Active Application: $packageName\n")
            stringBuilder.append("Visible Elements on Screen:\n")

            val collectedTexts = mutableListOf<String>()
            collectVisibleTexts(root, collectedTexts)

            if (collectedTexts.isEmpty()) {
                stringBuilder.append("- (No readable text found on screen)\n")
            } else {
                for (item in collectedTexts.distinct().take(30)) {
                    stringBuilder.append("• $item\n")
                }
            }

            return stringBuilder.toString().trim()
        }

        // 8. GLOBAL ACTIONS (Back, Home, Recents, Notifications, QuickSettings, Power/Lock, Screenshot)
        fun performGlobal(actionName: String): Boolean {
            val inst = instance ?: return false
            val action = when (actionName.lowercase().trim()) {
                "back", "piche" -> GLOBAL_ACTION_BACK
                "home", "mukhya" -> GLOBAL_ACTION_HOME
                "recents", "recent_apps", "recent" -> GLOBAL_ACTION_RECENTS
                "notifications", "notification_panel" -> GLOBAL_ACTION_NOTIFICATIONS
                "quick_settings", "quicksettings" -> GLOBAL_ACTION_QUICK_SETTINGS
                "lock_screen", "lock" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_LOCK_SCREEN else GLOBAL_ACTION_HOME
                "screenshot", "take_screenshot" -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_TAKE_SCREENSHOT else GLOBAL_ACTION_NOTIFICATIONS
                else -> GLOBAL_ACTION_BACK
            }
            return inst.performGlobalAction(action)
        }

        // HELPERS
        private fun searchAndClickNodeRecursive(node: AccessibilityNodeInfo, query: String): Boolean {
            val text = node.text?.toString()?.lowercase() ?: ""
            val desc = node.contentDescription?.toString()?.lowercase() ?: ""
            val viewId = node.viewIdResourceName?.lowercase() ?: ""

            if (text.contains(query) || desc.contains(query) || (viewId.isNotEmpty() && viewId.contains(query))) {
                if (attemptClickOnNode(node)) return true
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    if (searchAndClickNodeRecursive(child, query)) return true
                }
            }
            return false
        }

        private fun attemptClickOnNode(node: AccessibilityNodeInfo): Boolean {
            // Priority 1: Real Gesture click on center coordinates
            val bounds = Rect()
            node.getBoundsInScreen(bounds)
            if (!bounds.isEmpty && bounds.width() > 0 && bounds.height() > 0) {
                val x = bounds.centerX().toFloat()
                val y = bounds.centerY().toFloat()
                if (dispatchGestureClick(x, y)) {
                    Log.d(TAG, "Dispatched gesture click at ($x, $y)")
                    return true
                }
            }

            // Priority 2: ACTION_CLICK on node
            if (node.isClickable && node.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }

            // Priority 3: ACTION_CLICK on parent chain
            var parent = node.parent
            while (parent != null) {
                if (parent.isClickable && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                    return true
                }
                parent = parent.parent
            }

            return false
        }

        private fun findFirstEditableNode(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
            if (node.isEditable || node.className?.contains("EditText", ignoreCase = true) == true) {
                return node
            }
            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    val result = findFirstEditableNode(child)
                    if (result != null) return result
                }
            }
            return null
        }

        private fun collectVisibleTexts(node: AccessibilityNodeInfo, list: MutableList<String>) {
            val text = node.text?.toString()?.trim()
            val desc = node.contentDescription?.toString()?.trim()

            if (!text.isNullOrEmpty()) {
                val prefix = if (node.isClickable) "[Button/Clickable: " else "[Text: "
                list.add("$prefix$text]")
            } else if (!desc.isNullOrEmpty()) {
                val prefix = if (node.isClickable) "[Button: " else "[Description: "
                list.add("$prefix$desc]")
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    collectVisibleTexts(child, list)
                }
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d(TAG, "J.A.R.V.I.S. High-Speed Accessibility Service Connected.")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || !shouldAutoClick) return

        val packageName = event.packageName?.toString() ?: ""
        if (packageName.contains("whatsapp", ignoreCase = true)) {
            val rootNode = rootInActiveWindow ?: return
            val clicked = searchAndClickSendButton(rootNode)
            if (clicked) {
                Log.d(TAG, "WhatsApp Send button auto-clicked.")
                shouldAutoClick = false
            }
        }
    }

    private fun searchAndClickSendButton(node: AccessibilityNodeInfo): Boolean {
        val idsToTry = listOf(
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send",
            "send"
        )
        for (id in idsToTry) {
            val sendButtons = node.findAccessibilityNodeInfosByViewId(id)
            if (sendButtons.isNotEmpty()) {
                for (button in sendButtons) {
                    if (attemptClickOnNode(button)) return true
                }
            }
        }

        val desc = node.contentDescription?.toString()?.lowercase() ?: ""
        if (desc == "send" || desc == "bheje" || desc == "bhejen" || desc == "envio") {
            if (attemptClickOnNode(node)) return true
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                if (searchAndClickSendButton(child)) return true
            }
        }
        return false
    }

    override fun onInterrupt() {
        Log.d(TAG, "J.A.R.V.I.S. Accessibility Service Interrupted.")
    }
}
