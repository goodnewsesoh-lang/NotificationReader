package com.notifreader.app

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.view.accessibility.AccessibilityEvent

/**
 * Backup route for phones where notification access will not switch on.
 * It only listens for notification pop-ups; it does not read anything else on the screen.
 */
class ReaderAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_NOTIFICATION_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        // Toast messages also arrive here but carry no Notification, so they are skipped.
        val n = event.parcelableData as? Notification ?: return
        NotificationHandler.handle(this, pkg, n, "acc:$pkg")
    }

    override fun onInterrupt() {}
}
