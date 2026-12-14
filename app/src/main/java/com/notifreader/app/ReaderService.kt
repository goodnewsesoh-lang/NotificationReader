package com.notifreader.app

import android.app.Notification
import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Receives every notification on the phone and speaks the ones you switched on. */
class ReaderService : NotificationListenerService() {

    private val lastSeen = HashMap<String, Int>()

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            requestRebind(ComponentName(this, ReaderService::class.java))
        } catch (e: Exception) {
            // Nothing else to do; the system will reconnect when it can.
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val prefs = Prefs(this)
        if (!prefs.enabled) return
        val pkg = sbn.packageName
        if (pkg == packageName) return
        if (pkg !in prefs.enabledApps) return

        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
        // Incoming calls are announced by CallReceiver instead.
        if (n.category == Notification.CATEGORY_CALL) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()

        // Apps update the same notification many times; speak only when it really changed.
        val key = sbn.key ?: (pkg + sbn.id)
        val signature = (title + "|" + text).hashCode()
        if (lastSeen[key] == signature) return
        lastSeen[key] = signature
        if (lastSeen.size > 300) lastSeen.clear()

        val label = Announcer.appLabel(this, pkg)
        val messaging = Announcer.isMessaging(pkg, n.category)
        // WhatsApp sometimes posts a plain "WhatsApp" notification while it syncs.
        if (messaging && title.equals(label, ignoreCase = true)) return

        if (!Gate.canSpeak(this, prefs, isCall = false)) return
        Speaker.speak(this, Announcer.build(label, messaging, title), false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val key = sbn.key ?: return
        lastSeen.remove(key)
    }
}
