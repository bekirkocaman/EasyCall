package com.accessibility.whatsappcall

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.util.Log

class WhatsAppVideoCallService : AccessibilityService() {

    companion object {
        var isCallRequested = false
    }

    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            // No auto-launch on USER_PRESENT to avoid interrupting phone calls
            // This keeps the app from opening when the screen is unlocked during/after a call.
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val filter = IntentFilter(Intent.ACTION_USER_PRESENT)
        registerReceiver(unlockReceiver, filter)
    }

    override fun onDestroy() {
        super.onDestroy()
        try {
            unregisterReceiver(unlockReceiver)
        } catch (e: Exception) {}
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!isCallRequested) return
        if (event == null) return
        val rootNode = rootInActiveWindow ?: return

        val callButtons = rootNode.findAccessibilityNodeInfosByViewId("com.whatsapp:id/video_call_btn")
        if (callButtons.isNotEmpty()) {
            val button = callButtons[0]
            if (button.isClickable) {
                isCallRequested = false
                button.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.d("WhatsAppVideoCall", "Video call button clicked by ID.")
                return
            }
        }

        if (clickNodeByContentDescription(rootNode, "Görüntülü arama")) return
        if (clickNodeByContentDescription(rootNode, "Video call")) return
    }
    
    private fun clickNodeByContentDescription(nodeInfo: AccessibilityNodeInfo, text: String): Boolean {
        val nodes = nodeInfo.findAccessibilityNodeInfosByText(text)
        for (node in nodes) {
            if (node.isClickable) {
                isCallRequested = false
                node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                Log.d("WhatsAppVideoCall", "Video call button clicked by Description: $text")
                return true
            }
        }
        return false
    }

    override fun onInterrupt() {
    }
}
