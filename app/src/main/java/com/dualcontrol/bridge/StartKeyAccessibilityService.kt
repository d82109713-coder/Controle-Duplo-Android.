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
    private var secondStartCount = 0
    private val resetTap = Runnable { secondStartCount = 0 }

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        handler.removeCallbacks(resetTap)
        secondStartCount = 0
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BUTTON_START ||
            event.action != KeyEvent.ACTION_DOWN || event.repeatCount != 0) return false

        val pads = mutableListOf<Int>()
        for (deviceId in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(deviceId) ?: continue
            if (device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                device.supportsSource(InputDevice.SOURCE_JOYSTICK)) pads.add(deviceId)
        }
        pads.sort()
        // Only the second detected controller can trigger the second profile.
        // The first remains the primary controller; third and later devices are ignored.
        if (pads.size < 2 || event.deviceId != pads[1]) return false

        handler.removeCallbacks(resetTap)
        secondStartCount++
        if (secondStartCount >= 2) {
            secondStartCount = 0
            launchSelectedClone()
        } else {
            handler.postDelayed(resetTap, 600)
        }
        return false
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
            } catch (_: Exception) {
                null
            }
            if (activity != null) {
                try {
                    launcherApps.startMainActivity(activity.componentName, profile, null, null)
                } catch (_: Exception) {
                }
                return
            }
        }
    }
}
