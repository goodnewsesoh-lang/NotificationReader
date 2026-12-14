package com.notifreader.app

import android.app.Notification
import android.content.Context
import android.os.SystemClock

/**
 * Shared logic for both ways of seeing notifications
 * (notification access and the Accessibility backup).
 * Always called on the main thread.
 */
object NotificationHandler {
    private val lastSeen = HashMap<String, Int>()
    private val recent = HashMap<String, Long>()

    fun forget(key: String) {
        lastSeen.remove(key)
    }

    fun handle(context: Context, pkg: String, n: Notification?, key: String) {
        val prefs = Prefs(context)
        if (!prefs.enabled) return
        if (pkg == context.packageName) return
        if (pkg !in prefs.enabledApps) return

        var title = ""
        var category: String? = null
        if (n != null) {
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
            // Incoming calls are announced by CallReceiver instead.
            if (n.category == Notification.CATEGORY_CALL) return
            category = n.category
            val extras = n.extras
            title = extras?.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
            val text = extras?.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
            // Apps update the same notification many times; speak only when it really changed.
            val signature = (title + "|" + text).hashCode()
            if (lastSeen[key] == signature) return
            lastSeen[key] = signature
            if (lastSeen.size > 300) lastSeen.clear()
        }

        val label = Announcer.appLabel(context, pkg)
        val messaging = Announcer.isMessaging(pkg, category)
        // WhatsApp sometimes posts a plain "WhatsApp" notification while it syncs.
        if (messaging && title.equals(label, ignoreCase = true)) return

        if (!Gate.canSpeak(context, prefs, isCall = false)) return

        val sentence = Announcer.build(label, messaging, title)
        // Skip the exact same sentence within a few seconds (also stops double speech
        // if both notification access and Accessibility are switched on).
        val now = SystemClock.elapsedRealtime()
        val dupKey = "$pkg|$sentence"
        val last = recent[dupKey]
        if (last != null && now - last < 4000) return
        recent[dupKey] = now
        if (recent.size > 100) recent.clear()

        Speaker.speak(context, sentence, false)
    }
}
