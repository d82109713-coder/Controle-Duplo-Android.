package com.dualcontrol.bridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.InputDevice
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.content.pm.LauncherApps

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var appsBox: LinearLayout
    private val prefs by lazy { getSharedPreferences("dual_control", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(28, 32, 28, 24) }
        root.addView(TextView(this).apply { text = "CONTROLE DUPLO"; textSize = 24f })
        root.addView(TextView(this).apply {
            text = "Escolha o aplicativo clonado que o segundo controle deve abrir ao segurar START por 2 segundos.\n\nAtive o serviço de acessibilidade para tentar detectar START fora do app."
            textSize = 15f; setPadding(0, 18, 0, 18)
        })
        status = TextView(this).apply { textSize = 15f }
        root.addView(status)
        root.addView(Button(this).apply { text = "Ativar detecção de START"; setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) } })
        root.addView(Button(this).apply { text = "Atualizar lista de clones"; setOnClickListener { loadApps() } })
        appsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(appsBox, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        setContentView(root)
        refreshStatus(); loadApps()
    }

    override fun onResume() { super.onResume(); refreshStatus(); loadApps() }

    private fun refreshStatus() {
        val count = InputDevice.getDeviceIds().count { id ->
            val d = InputDevice.getDevice(id) ?: return@count false
            d.supportsSource(InputDevice.SOURCE_GAMEPAD) || d.supportsSource(InputDevice.SOURCE_JOYSTICK)
        }
        status.text = "Controles detectados: $count\nClone escolhido: ${prefs.getString("clone_package", "nenhum")}"
    }

    private fun loadApps() {
        appsBox.removeAllViews()
        val launcherApps = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
        val own = android.os.Process.myUserHandle()
        var found = 0
        for (profile in launcherApps.profiles) {
            if (profile == own) continue
            val activities = try { launcherApps.getActivityList(null, profile) } catch (_: Exception) { emptyList() }
            for (info in activities) {
                val pkg = info.applicationInfo.packageName
                if (pkg == packageName) continue
                found++
                val label = info.label?.toString() ?: pkg
                appsBox.addView(Button(this).apply {
                    text = "$label (perfil de trabalho)"
                    setOnClickListener {
                        prefs.edit().putString("clone_package", pkg).putString("clone_class", info.componentName.className).apply()
                        refreshStatus()
                    }
                })
            }
        }
        if (found == 0) appsBox.addView(TextView(this).apply {
            text = "Nenhum app clonado visível. Confirme se o perfil de trabalho do Island está ativado e toque em Atualizar."
            setPadding(0, 12, 0, 12)
        })
    }
}
