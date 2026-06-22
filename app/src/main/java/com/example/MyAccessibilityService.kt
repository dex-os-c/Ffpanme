package com.example

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent

class MyAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Not tracking user events to maintain MAXIMUM privacy & zero noise logs
    }

    override fun onInterrupt() {
        // Handle interruptions gracefully
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        StealthStateController.addLog("ACC: Accessibility injector connected")
    }

    override fun onUnbind(intent: Intent?): Boolean {
        instance = null
        StealthStateController.addLog("ACC: Accessibility injector disconnected")
        return super.onUnbind(intent)
    }

    companion object {
        private var instance: MyAccessibilityService? = null

        fun isConnected(): Boolean {
            return instance != null
        }

        fun performSimulatedShoot(x: Float, y: Float) {
            val service = instance ?: return
            
            // Build custom path for a quick tap-to-shoot simulation in the current game coords
            val clickPath = Path()
            clickPath.moveTo(x, y)
            
            try {
                val gestureBuilder = GestureDescription.Builder()
                // A short 40ms tap represents a quick tap trigger, keeping delay & lag ultra low
                gestureBuilder.addStroke(GestureDescription.StrokeDescription(clickPath, 0, 40))
                
                service.dispatchGesture(gestureBuilder.build(), null, null)
            } catch (e: Exception) {
                // Fail-safe
            }
        }
    }
}
