package com.dualcontrol.bridge

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.pm.LauncherApps
import android.os.Handler
import android.os.Looper
import android.view.InputDevice
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent

class StartKeyAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var holdingSecondStart = false
    private var firedForThisHold = false

    private val holdAction = Runnable {
        if (holdingSecondStart && !firedForThisHold) {
            firedForThisHold = true
            launchSelectedClone()
        }
    }

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        cancelHold()
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BUTTON_START) return false
        val pads = mutableListOf<Int>()
        for (deviceId in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(deviceId) ?: continue
            if (device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                device.supportsSource(InputDevice.SOURCE_JOYSTICK)) pads.add(deviceId)
        }
        pads.sort()
        if (pads.size < 2) {
            cancelHold()
            return false
        }
        // Player 1 is the first detected controller. Only controller 2 triggers.
        if (event.deviceId != pads[1]) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!holdingSecondStart && !firedForThisHold) {
                    holdingSecondStart = true
                    handler.removeCallbacks(holdAction)
                    handler.postDelayed(holdAction, 2000L)
                }
            }
            KeyEvent.ACTION_UP -> cancelHold()
        }
        return false
    }

    private fun cancelHold() {
        handler.removeCallbacks(holdAction)
        holdingSecondStart = false
        firedForThisHold = false
    }

    private fun launchSelectedClone() {
        val pkg = getSharedPreferences("dual_control", Context.MODE_PRIVATE)
            .getString("clone_package", null) ?: return
        val launcherApps = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
        val own = android.os.Process.myUserHandle()
        for (profile in launcherApps.profiles) {
            if (profile == own) continue
            val activity = try {
                launcherApps.getActivityList(pkg, profile).firstOrNull()
            } catch (_: Exception) { null }
            if (activity != null) {
                try {
                    launcherApps.startMainActivity(activity.componentName, profile, null, null)
                    // Ask Android's system UI to dock the newly opened cloned app.
                    // This action is available only when the device exposes split-screen.
                    handler.postDelayed({
                        val splitAction = AccessibilityService.GLOBAL_ACTION_TOGGLE_SPLIT_SCREEN
                        if (getSystemActions().any { it.id == splitAction }) {
                            performGlobalAction(splitAction)
                        }
                    }, 700L)
                } catch (_: Exception) {}
                return
            }
        }
    }
}
