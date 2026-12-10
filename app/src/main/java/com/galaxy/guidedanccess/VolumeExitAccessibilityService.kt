package com.galaxy.guidedaccess

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.widget.Toast

/**
 * Filters only Volume Up / Volume Down while the user has explicitly started a session.
 * It does not read screen contents, inspect app windows, or collect user data.
 */
class VolumeExitAccessibilityService : AccessibilityService() {
    private var volumeUpDown = false
    private var volumeDownDown = false
    private var comboStartedAt = 0L
    private var comboActive = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // No screen or window contents are accessed.
    }

    override fun onInterrupt() = resetKeys()

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!SessionStore.isActive(this)) {
            resetKeys()
            return false
        }

        val isUp = event.keyCode == KeyEvent.KEYCODE_VOLUME_UP
        val isDown = event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN
        if (!isUp && !isDown) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (isUp) volumeUpDown = true else volumeDownDown = true

                if (volumeUpDown && volumeDownDown && !comboActive) {
                    comboActive = true
                    comboStartedAt = SystemClock.uptimeMillis()
                }

                // Do not interfere with ordinary single-button volume presses.
                // Once both keys are held, consume the remaining chord events.
                return comboActive
            }

            KeyEvent.ACTION_UP -> {
                if (comboActive) {
                    val heldFor = SystemClock.uptimeMillis() - comboStartedAt
                    val shouldExit = heldFor >= HOLD_TO_EXIT_MS
                    resetKeys()
                    if (shouldExit) finishSession()
                    return true
                }

                if (isUp) volumeUpDown = false else volumeDownDown = false
                return false
            }
        }
        return false
    }

    private fun finishSession() {
        SessionStore.setActive(this, false)
        Toast.makeText(
            this,
            "Сеанс Galaxy завершён. Системное закрепление Android снимается отдельно.",
            Toast.LENGTH_LONG
        ).show()
        performGlobalAction(GLOBAL_ACTION_HOME)
    }

    private fun resetKeys() {
        volumeUpDown = false
        volumeDownDown = false
        comboActive = false
        comboStartedAt = 0L
    }

    companion object {
        // The two buttons must be held together for at least 1.2 seconds.
        private const val HOLD_TO_EXIT_MS = 1_200L
    }
}
