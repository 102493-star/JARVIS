package com.example.jarvis

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

class MainActivity : Activity() {

    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.parseColor("#050A14")

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#050A14"))
            setPadding(56, 80, 56, 64)
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // Reactor logo
        val reactor = TextView(this).apply {
            text = "J"
            textSize = 36f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0C1628"))
                setStroke(8, Color.parseColor("#00E5FF"))
            }
        }
        root.addView(reactor, LinearLayout.LayoutParams(220, 220).apply { bottomMargin = 24 })

        root.addView(TextView(this).apply {
            text = "J.A.R.V.I.S."
            textSize = 28f
            letterSpacing = 0.25f
            setTypeface(null, Typeface.BOLD)
            setTextColor(Color.parseColor("#00E5FF"))
            gravity = Gravity.CENTER
        })

        root.addView(TextView(this).apply {
            text = "Asistente flotante con escucha activa"
            textSize = 14f
            setTextColor(Color.parseColor("#7AA0C4"))
            setPadding(0, 8, 0, 36)
        })

        // Status card
        statusView = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#E6F4FF"))
            setPadding(40, 36, 40, 36)
            background = GradientDrawable().apply {
                cornerRadius = 32f
                setColor(Color.parseColor("#0C1628"))
                setStroke(3, Color.parseColor("#163052"))
            }
        }
        root.addView(statusView, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        ).apply { bottomMargin = 32 })

        fun styledBtn(label: String, primary: Boolean = false, action: () -> Unit) {
            val btn = Button(this).apply {
                text = label
                isAllCaps = false
                textSize = 15f
                setTypeface(null, if (primary) Typeface.BOLD else Typeface.NORMAL)
                setTextColor(if (primary) Color.parseColor("#02101D") else Color.parseColor("#E6F4FF"))
                background = GradientDrawable().apply {
                    cornerRadius = 28f
                    if (primary) {
                        setColor(Color.parseColor("#00E5FF"))
                    } else {
                        setColor(Color.parseColor("#0F1D33"))
                        setStroke(2, Color.parseColor("#1E3A5F"))
                    }
                }
                setPadding(32, 28, 32, 28)
                setOnClickListener { action() }
            }
            root.addView(btn, LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = 20 })
        }

        styledBtn("1. Permiso de micrófono y avisos") {
            val perms = mutableListOf(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
            requestPermissions(perms.toTypedArray(), 1)
        }
        styledBtn("2. Permitir ventana flotante") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        styledBtn("3. Acceso a notificaciones") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        styledBtn("4. Quitar ahorro de batería (pantalla apagada)") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }
        styledBtn("ACTIVAR JARVIS", primary = true) {
            if (!hasMic()) {
                statusView.text = "Primero concede el permiso de micrófono."
            } else {
                ContextCompat.startForegroundService(this, Intent(this, JarvisService::class.java))
                moveTaskToBack(true)
            }
        }
        styledBtn("Desactivar servicio") {
            stopService(Intent(this, JarvisService::class.java))
        }

        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#050A14"))
            addView(root)
        })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun hasMic() =
        checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun refresh() {
        val notif = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
        fun mark(ok: Boolean) = if (ok) "✅" else "❌"
        statusView.text = """
            ${mark(hasMic())} Micrófono
            ${mark(Settings.canDrawOverlays(this))} Ventana flotante
            ${mark(notif)} Lectura de notificaciones
            ${mark(BuildConfig.ANTHROPIC_API_KEY.isNotEmpty())} Clave de API
        """.trimIndent()
    }
}
