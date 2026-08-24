package com.example.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class ZoyaAccessibilityService : AccessibilityService() {

    companion object {
        var shouldAutoClick = false
            set(value) {
                field = value
                if (value) {
                    mainHandler.removeCallbacks(resetAutoClickRunnable)
                    mainHandler.postDelayed(resetAutoClickRunnable, 12000)
                }
            }

        var shouldAutoPlayYouTube = false
            set(value) {
                field = value
                if (value) {
                    mainHandler.removeCallbacks(resetYouTubeRunnable)
                    mainHandler.postDelayed(resetYouTubeRunnable, 10000)
                }
            }

        private val mainHandler = Handler(Looper.getMainLooper())
        private val resetAutoClickRunnable = Runnable { shouldAutoClick = false }
        private val resetYouTubeRunnable = Runnable { shouldAutoPlayYouTube = false }

        var instance: ZoyaAccessibilityService? = null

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

        fun clickTextOnScreen(text: String): Boolean {
            val inst = instance ?: return false
            val root = inst.rootInActiveWindow ?: return false
            val nodes = root.findAccessibilityNodeInfosByText(text)
            for (node in nodes) {
                var current: AccessibilityNodeInfo? = node
                while (current != null) {
                    val bounds = Rect()
                    current.getBoundsInScreen(bounds)
                    if (!bounds.isEmpty) {
                        val x = bounds.centerX().toFloat()
                        val y = bounds.centerY().toFloat()
                        if (dispatchGestureClick(x, y)) return true
                    }
                    if (current.isClickable && current.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                        return true
                    }
                    current = current.parent
                }
            }
            return false
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        Log.d("ZoyaAccessibility", "Accessibility Service Connected")
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        instance = null
        return super.onUnbind(intent)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val packageName = event.packageName?.toString()?.lowercase() ?: ""

        // 1. WhatsApp Auto-Send Handler
        if (shouldAutoClick && (packageName.contains("whatsapp") || packageName.contains("w4b"))) {
            val rootNode = rootInActiveWindow ?: return
            val clicked = searchAndClickSendButton(rootNode)
            if (clicked) {
                Log.d("ZoyaAccessibility", "Successfully clicked WhatsApp send button!")
                shouldAutoClick = false
            }
        }

        // 2. YouTube Auto-Play First Video / Play Button Handler
        if (shouldAutoPlayYouTube && (packageName.contains("youtube") || packageName.contains("vanced"))) {
            val rootNode = rootInActiveWindow ?: return
            val clicked = searchAndClickYouTubeFirstVideo(rootNode)
            if (clicked) {
                Log.d("ZoyaAccessibility", "Successfully auto-played YouTube video!")
                shouldAutoPlayYouTube = false
            }
        }
    }

    private fun searchAndClickYouTubeFirstVideo(node: AccessibilityNodeInfo): Boolean {
        // Try clicking video title item or thumbnail in YouTube search results
        val idsToTry = listOf(
            "com.google.android.youtube:id/thumbnail",
            "com.google.android.youtube:id/video_info_view",
            "com.google.android.youtube:id/title",
            "com.google.android.youtube:id/player_control_play_pause_replay_button"
        )
        for (id in idsToTry) {
            val elements = node.findAccessibilityNodeInfosByViewId(id)
            for (element in elements) {
                if (performClick(element)) {
                    Log.d("ZoyaAccessibility", "Clicked YouTube item by ID: $id")
                    return true
                }
            }
        }
        return false
    }

    private fun searchAndClickSendButton(node: AccessibilityNodeInfo): Boolean {
        // Attempt 1: by common View IDs
        val idsToTry = listOf(
            "com.whatsapp:id/send",
            "com.whatsapp.w4b:id/send",
            "com.whatsapp:id/voice_note_btn",
            "com.whatsapp:id/entry"
        )
        for (id in idsToTry) {
            val sendButtons = node.findAccessibilityNodeInfosByViewId(id)
            for (button in sendButtons) {
                val desc = button.contentDescription?.toString()?.lowercase() ?: ""
                if (id.endsWith(":id/send") || desc.contains("send") || desc.contains("bheje")) {
                    if (performClick(button)) {
                        Log.d("ZoyaAccessibility", "Clicked send button by ID: $id")
                        return true
                    }
                }
            }
        }

        // Attempt 2: Recursive search for Content Description "Send", "Bhejen", etc
        return recursiveSearchAndClick(node)
    }

    private fun recursiveSearchAndClick(node: AccessibilityNodeInfo): Boolean {
        val desc = node.contentDescription?.toString()?.lowercase() ?: ""
        val text = node.text?.toString()?.lowercase() ?: ""
        
        if (desc.contains("send") || desc.contains("bheje") || desc.contains("bhejo") || desc.contains("envio")
            || text.equals("send", ignoreCase = true) || text.equals("bheje", ignoreCase = true)) {
            if (performClick(node)) {
                Log.d("ZoyaAccessibility", "Clicked send button by content description/text!")
                return true
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i)
            if (child != null) {
                if (recursiveSearchAndClick(child)) {
                    return true
                }
            }
        }
        return false
    }

    private fun performClick(node: AccessibilityNodeInfo): Boolean {
        // Real visual click first
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        if (!bounds.isEmpty && bounds.width() > 0 && bounds.height() > 0) {
            val x = bounds.centerX().toFloat()
            val y = bounds.centerY().toFloat()
            if (dispatchGestureClick(x, y)) {
                return true
            }
        }

        if (node.isClickable) {
            val success = node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            if (success) return true
        }
        // Try parent if not clickable
        var parent = node.parent
        while (parent != null) {
            if (parent.isClickable) {
                val success = parent.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (success) return true
            }
            parent = parent.parent
        }
        return false
    }

    override fun onInterrupt() {
        Log.d("ZoyaAccessibility", "Accessibility Service Interrupted")
    }
}

