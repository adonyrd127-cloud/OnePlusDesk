package com.oneplusdesk.app.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class DesktopNotificationService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val appLabelCache = ConcurrentHashMap<String, String>()
    private var syncJob: Job? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        NotificationRepository.attachService(this)
        syncActiveNotifications(immediate = true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        syncJob?.cancel()
        NotificationRepository.detachService(this)
    }

    override fun onDestroy() {
        syncJob?.cancel()
        serviceScope.cancel()
        appLabelCache.clear()
        super.onDestroy()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        syncActiveNotifications(immediate = false)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        super.onNotificationRemoved(sbn)
        syncActiveNotifications(immediate = false)
    }

    fun syncActiveNotifications(immediate: Boolean = true) {
        syncJob?.cancel()
        syncJob = serviceScope.launch {
            // Coalesce bursty notifications (downloads, media progress) to save CPU & battery
            if (!immediate) {
                delay(120L)
            }
            val rawList = try {
                activeNotifications ?: emptyArray()
            } catch (_: SecurityException) {
                emptyArray()
            } catch (_: Exception) {
                emptyArray()
            }

            val selfPackage = packageName
            val items = rawList
                .asSequence()
                .filter { sbn ->
                    if (sbn.packageName == selfPackage) return@filter false
                    val notification = sbn.notification
                    val isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0
                    !isGroupSummary
                }
                .mapNotNull { sbn -> mapStatusBarNotification(sbn) }
                .sortedByDescending { it.postTime }
                .take(MAX_STORED_NOTIFICATIONS)
                .toList()

            NotificationRepository.updateNotifications(items)
        }
    }

    private fun mapStatusBarNotification(sbn: StatusBarNotification): DesktopNotificationItem? {
        val extras = sbn.notification.extras ?: return null
        // Cap text lengths to prevent memory bloat from oversized notification payloads
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)
            ?.toString()?.trim()?.take(MAX_TITLE_CHARS).orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?.toString()?.trim()?.take(MAX_BODY_CHARS).orEmpty()
        val shortText = extras.getCharSequence(Notification.EXTRA_TEXT)
            ?.toString()?.trim()?.take(MAX_BODY_CHARS).orEmpty()
        val subText = extras.getCharSequence(Notification.EXTRA_SUB_TEXT)
            ?.toString()?.trim()?.take(MAX_BODY_CHARS).orEmpty()
        val body = bigText.ifEmpty { shortText }.ifEmpty { subText }

        if (title.isEmpty() && body.isEmpty()) {
            return null
        }

        val appName = resolveAppName(sbn.packageName)
        return DesktopNotificationItem(
            key = sbn.key,
            packageName = sbn.packageName,
            appName = appName,
            title = title.ifEmpty { appName },
            text = body,
            postTime = sbn.postTime,
            isClearable = sbn.isClearable
        )
    }

    private fun resolveAppName(packageName: String): String {
        appLabelCache[packageName]?.let { return it }
        val resolved = try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString().take(60)
        } catch (_: PackageManager.NameNotFoundException) {
            packageName.substringAfterLast('.')
        } catch (_: Exception) {
            packageName
        }
        if (appLabelCache.size < 256) {
            appLabelCache[packageName] = resolved
        }
        return resolved
    }

    companion object {
        private const val MAX_STORED_NOTIFICATIONS = 50
        private const val MAX_TITLE_CHARS = 120
        private const val MAX_BODY_CHARS = 300
    }
}
