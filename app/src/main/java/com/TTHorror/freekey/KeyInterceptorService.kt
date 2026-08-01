package com.TTHorror.freekey

import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class KeyInterceptorService : AccessibilityService() {

    companion object {
        @Volatile
        var isDetecting = false
        var onKeyIntercepted: ((Int, Int) -> Unit)? = null
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (isDetecting) {
            // 无论是按下还是抬起，只要在检测模式中，全部拦截并消耗
            if (event.action == KeyEvent.ACTION_DOWN) {
                onKeyIntercepted?.invoke(event.keyCode, event.scanCode)
            }
            return true
        }
        return super.onKeyEvent(event)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
