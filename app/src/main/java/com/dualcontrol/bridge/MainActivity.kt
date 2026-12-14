package com.dualcontrol.bridge

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.InputDevice
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.content.pm.LauncherApps
import android.graphics.Typeface

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var appsBox: LinearLayout
    private val prefs by lazy { getSharedPreferences("dual_control", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 16)
        }
        root.addView(TextView(this).apply {
            text = "CONTROLE DUPLO"
            textSize = 25f
            setTypeface(null, Typeface.BOLD)
        })
        root.addView(TextView(this).apply {
            text = "Sua área de jogos e aplicativos"
            textSize = 15f
            setPadding(0, 4, 0, 14)
        })
        status = TextView(this).apply { textSize = 14f; setPadding(0, 8, 0, 12) }
        root.addView(status)
        root.addView(Button(this).apply {
            text = "Ativar detecção do START"
            setOnClickListener { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        })
        root.addView(Button(this).apply {
            text = "Atualizar aplicativos e controles"
            setOnClickListener { refreshStatus(); loadApps() }
        })
        root.addView(TextView(this).apply {
            text = "APLICATIVOS INSTALADOS"
            textSize = 17f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 18, 0, 8)
        })
        appsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(appsBox)
        }
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        setContentView(root)
        refreshStatus()
        loadApps()
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
        loadApps()
    }

    private fun gamepadIds(): List<Int> {
        val ids = mutableListOf<Int>()
        for (id in InputDevice.getDeviceIds()) {
            val device = InputDevice.getDevice(id) ?: continue
            if (device.supportsSource(InputDevice.SOURCE_GAMEPAD) ||
                device.supportsSource(InputDevice.SOURCE_JOYSTICK)) ids.add(id)
        }
        return ids.sorted()
    }

    private fun refreshStatus() {
        val ids = gamepadIds()
        val assignment = when {
            ids.isEmpty() -> "Conecte o controle 1"
            ids.size == 1 -> "Controle 1 conectado • aguardando controle 2"
            else -> "Controle 1: jogador 1 • Controle 2: START por 2 segundos"
        }
        status.text = "Controles detectados: ${ids.size.coerceAtMost(2)}\n$assignment\nApp do segundo controle: ${prefs.getString("clone_package", "não escolhido")}"
    }

    private fun loadApps() {
        appsBox.removeAllViews()
        val launcherApps = getSystemService(LAUNCHER_APPS_SERVICE) as LauncherApps
        val own = android.os.Process.myUserHandle()
        var count = 0
        for (profile in launcherApps.profiles) {
            val isWork = profile != own
            val activities = try { launcherApps.getActivityList(null, profile) } catch (_: Exception) { emptyList() }
            if (activities.isEmpty()) continue
            appsBox.addView(TextView(this).apply {
                text = if (isWork) "PERFIL DE TRABALHO" else "PERFIL PESSOAL"
                textSize = 14f
                setTypeface(null, Typeface.BOLD)
                setPadding(4, 14, 4, 6)
            })
            for (info in activities.sortedBy { it.label?.toString()?.lowercase() ?: it.componentName.packageName }) {
                val pkg = info.applicationInfo.packageName
                if (pkg == packageName) continue
                count++
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(8, 8, 8, 8)
                }
                val icon = ImageView(this).apply {
                    setImageDrawable(info.getBadgedIcon(0))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                row.addView(icon, LinearLayout.LayoutParams(44, 44))
                val name = TextView(this).apply {
                    text = info.label?.toString() ?: pkg
                    textSize = 15f
                    setPadding(12, 0, 8, 0)
                }
                row.addView(name, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                row.addView(Button(this).apply {
                    text = "Abrir"
                    setOnClickListener {
                        try {
                            launcherApps.startMainActivity(info.componentName, profile, null, null)
                        } catch (_: Exception) {
                            status.text = "Não foi possível abrir este aplicativo."
                        }
                    }
                })
                if (isWork) {
                    row.addView(Button(this).apply {
                        text = if (prefs.getString("clone_package", null) == pkg) "Selecionado" else "Jogador 2"
                        setOnClickListener {
                            prefs.edit().putString("clone_package", pkg)
                                .putString("clone_class", info.componentName.className).apply()
                            refreshStatus()
                            loadApps()
                        }
                    })
                }
                appsBox.addView(row)
                appsBox.addView(android.view.View(this).apply {
                    setBackgroundColor(0xFFE0E0E0.toInt())
                }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 1))
            }
        }
        if (count == 0) {
            appsBox.addView(TextView(this).apply {
                text = "Nenhum aplicativo disponível nos perfis encontrados."
                setPadding(8, 16, 8, 16)
            })
        }
    }
}