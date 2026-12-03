package com.oneplusdesk.app.service

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.lang.ref.WeakReference

object NotificationRepository {

    private val _notifications = MutableStateFlow<List<DesktopNotificationItem>>(emptyList())
    val notifications: StateFlow<List<DesktopNotificationItem>> = _notifications.asStateFlow()

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private var serviceRef: WeakReference<DesktopNotificationService>? = null

    fun attachService(service: DesktopNotificationService) {
        serviceRef = WeakReference(service)
        _isServiceConnected.value = true
    }

    fun detachService(service: DesktopNotificationService) {
        if (serviceRef?.get() === service) {
            serviceRef = null
            _isServiceConnected.value = false
            _notifications.value = emptyList()
        }
    }

    fun updateNotifications(items: List<DesktopNotificationItem>) {
        _notifications.value = items
    }

    fun dismissNotification(key: String) {
        val service = serviceRef?.get() ?: return
        try {
            service.cancelNotification(key)
        } catch (_: SecurityException) {
            // Ignored if listener permission was revoked mid-flight
        } catch (_: Exception) {
            // Safe fallback
        }
    }

    fun dismissAllNotifications() {
        val service = serviceRef?.get() ?: return
        try {
            service.cancelAllNotifications()
        } catch (_: SecurityException) {
            // Ignored if listener permission was revoked
        } catch (_: Exception) {
            // Safe fallback
        }
    }

    fun requestSync() {
        serviceRef?.get()?.syncActiveNotifications()
    }

    fun isNotificationAccessGranted(context: Context): Boolean {
        val flat = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expectedComponent = ComponentName(context, DesktopNotificationService::class.java)
        val expectedShort = expectedComponent.flattenToShortString()
        val expectedFull = expectedComponent.flattenToString()
        return flat.split(":").any { entry ->
            val trimmed = entry.trim()
            trimmed.equals(expectedFull, ignoreCase = true) ||
                trimmed.equals(expectedShort, ignoreCase = true) ||
                ComponentName.unflattenFromString(trimmed) == expectedComponent
        }
    }
}
