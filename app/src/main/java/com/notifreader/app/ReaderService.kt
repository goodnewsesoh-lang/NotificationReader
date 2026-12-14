package com.notifreader.app

import android.content.ComponentName
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Receives every notification on the phone (needs notification access). */
class ReaderService : NotificationListenerService() {

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        try {
            requestRebind(ComponentName(this, ReaderService::class.java))
        } catch (e: Exception) {
            // Nothing else to do; the system will reconnect when it can.
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val key = sbn.key ?: (sbn.packageName + sbn.id)
        NotificationHandler.handle(this, sbn.packageName, sbn.notification, key)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        val key = sbn.key ?: return
        NotificationHandler.forget(key)
    }
}
