package com.TTHorror.freekey

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class KeyInterceptorService : AccessibilityService() {

    companion object {
        var isDetecting = false
        var onKeyIntercepted: ((Int, Int) -> Unit)? = null
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (isDetecting) {
            val keyCode = event.keyCode
            val scanCode = event.scanCode
            
            // If it's a down event, notify the listener
            if (event.action == KeyEvent.ACTION_DOWN) {
                onKeyIntercepted?.invoke(keyCode, scanCode)
            }
            
            // Consume the event to prevent original effect
            return true
        }
        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
