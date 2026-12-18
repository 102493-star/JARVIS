package com.example.jarvis

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Guarda las notificaciones activas (las que aún no se han descartado = "no vistas"). */
class JarvisNotificationListener : NotificationListenerService() {

    data class N(val key: String, val text: String)

    override fun onListenerConnected() {
        connected = true
        activeNotifications?.forEach { onNotificationPosted(it) }
    }

    override fun onListenerDisconnected() { connected = false }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName || sbn.isOngoing) return
        val extras = sbn.notification.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isEmpty() && text.isEmpty()) return
        val app = try {
            packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName, 0)).toString()
        } catch (ex: Exception) {
            sbn.packageName
        }
        synchronized(buffer) {
            buffer.removeAll { it.key == sbn.key }
            buffer.add(0, N(sbn.key, "$app | $title: $text"))
            while (buffer.size > 30) buffer.removeAt(buffer.size - 1)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        synchronized(buffer) { buffer.removeAll { it.key == sbn.key } }
    }

    companion object {
        val buffer = mutableListOf<N>()
        @Volatile var connected = false
    }
}
