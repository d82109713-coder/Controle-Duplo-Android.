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
    private var pendingDevice = -1
    private val holdAction = Runnable { if (pendingDevice >= 0) launchSelectedClone() }

    override fun onServiceConnected() {
        serviceInfo = serviceInfo.apply {
            flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {
        handler.removeCallbacks(holdAction)
        pendingDevice = -1
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode != KeyEvent.KEYCODE_BUTTON_START) return false

        val pads = mutableListOf<InputDevice>()
        for (deviceId in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(deviceId)
            if (device != null &&
                (device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                 device.supportsSource(InputDevice.SOURCE_JOYSTICK))) {
                pads.add(device)
            }
        }
        pads.sortBy { device -> device.id }

        if (pads.size < 2 || event.deviceId != pads.last().id) return false

        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0 && pendingDevice == -1) {
                    pendingDevice = event.deviceId
                    handler.postDelayed(holdAction, 2000)
                }
            }
            KeyEvent.ACTION_UP -> {
                handler.removeCallbacks(holdAction)
                pendingDevice = -1
            }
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
