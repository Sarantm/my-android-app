package com.ammu_the_ai_assistant

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log

/**
 * This service allows Ammu to read and interact with notifications.
 * It must be enabled in "Notification read, reply & control" settings.
 */
class NotificationHandler : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val packageName = sbn?.packageName ?: "Unknown"
        val extras = sbn?.notification?.extras
        val title = extras?.getString("android.title")
        val text = extras?.getCharSequence("android.text")

        Log.d("AmmuNotification", "New notification from $packageName: $title - $text")

        // Future logic for reading WhatsApp/Telegram messages goes here
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        Log.d("AmmuNotification", "Notification removed from: ${sbn?.packageName}")
    }

    override fun onListenerConnected() {
        Log.d("AmmuNotification", "Notification Listener Connected!")
    }
}