package com.notifreader.app

import android.content.Context

/** Builds the sentence that is spoken for a notification. */
object Announcer {

    private val messagingApps = setOf(
        "com.whatsapp",
        "com.whatsapp.w4b",
        "org.telegram.messenger",
        "com.google.android.apps.messaging",
        "com.android.mms",
        "com.facebook.orca",
        "com.samsung.android.messaging"
    )

    fun isMessaging(pkg: String, category: String?): Boolean =
        category == "msg" || pkg in messagingApps

    fun appLabel(context: Context, pkg: String): String {
        return try {
            val pm = context.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg.substringAfterLast('.')
        }
    }

    /** Only the app name and the sender are spoken, never the message itself. */
    fun build(label: String, messaging: Boolean, title: String): String {
        return if (messaging) {
            if (title.isEmpty()) "New $label message" else "$label message from $title"
        } else {
            "New notification from $label"
        }
    }
}
