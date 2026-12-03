package com.oneplusdesk.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import androidx.core.app.NotificationCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import com.oneplusdesk.app.OnePlusDeskApp
import com.oneplusdesk.app.R
import com.oneplusdesk.app.ui.desktop.MultiDisplayPresentationHost
import com.oneplusdesk.app.ui.phone.MainActivity
import com.oneplusdesk.app.viewmodel.DesktopOverlay
import com.oneplusdesk.app.viewmodel.DesktopViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Foreground service that projects OnePlusDesk onto all connected external monitors using
 * official public APIs (createDisplayContext + createWindowContext + WindowManager.addView
 * with TYPE_APPLICATION_OVERLAY), allowing the user to minimize OnePlusDesk and keep using
 * their phone screen completely normally while external monitors stay active.
 */
class DesktopOverlayService : Service(), ViewModelStoreOwner {

    private val store = ViewModelStore()
    override val viewModelStore: ViewModelStore
        get() = store

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var presentationHost: MultiDisplayPresentationHost? = null
    private var desktopViewModel: DesktopViewModel? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                _lastError.value = null
                stopSelf()
                return START_NOT_STICKY
            }

            ACTION_TOGGLE_OVERLAY -> {
                val overlayName = intent.getStringExtra(EXTRA_OVERLAY_NAME)
                val target = DesktopOverlay.entries.firstOrNull { it.name == overlayName }
                if (target != null) {
                    desktopViewModel?.toggleOverlay(target)
                }
                return START_STICKY
            }

            ACTION_KEY_CHAR -> {
                val ch = intent.getStringExtra(EXTRA_KEY_TEXT).orEmpty()
                if (ch.isNotEmpty()) {
                    desktopViewModel?.dispatchOverlayKeyChar(ch)
                }
                return START_STICKY
            }

            ACTION_KEY_BACKSPACE -> {
                desktopViewModel?.dispatchOverlayKeyBackspace()
                return START_STICKY
            }

            ACTION_KEY_ENTER -> {
                desktopViewModel?.dispatchOverlayKeyEnter(callerContext = this)
                return START_STICKY
            }

            ACTION_KEY_ESCAPE -> {
                desktopViewModel?.dispatchOverlayKeyEscape()
                return START_STICKY
            }
        }

        if (!Settings.canDrawOverlays(this)) {
            _lastError.value = "Permiso 'Aparecer sobre otras aplicaciones' no concedido."
            stopSelf()
            return START_NOT_STICKY
        }

        startForegroundSafely(count = 1)
        _lastError.value = null

        val app = application as OnePlusDeskApp
        val vm = desktopViewModel ?: ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[DesktopViewModel::class.java].also { desktopViewModel = it }

        if (presentationHost == null) {
            presentationHost = MultiDisplayPresentationHost(
                hostContext = this,
                hostDisplayIdProvider = { Display.DEFAULT_DISPLAY },
                displayMonitor = app.displayMonitor,
                desktopViewModel = vm,
                useOverlayWindowType = true,
                primaryExternalFullDesktop = true,
                onOpenNotificationSettings = {
                    try {
                        startActivity(
                            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        )
                    } catch (_: Exception) {
                        // Safe fallback
                    }
                },
                onActiveCountChanged = { count ->
                    _activeMonitorCount.value = count
                    if (count > 0) {
                        updateNotification(count)
                    }
                },
                onError = { err ->
                    _lastError.value = err
                },
                onPrimaryDisplayChanged = { primaryId ->
                    vm.updateHostDisplayId(primaryId)
                }
            )

            serviceScope.launch {
                app.displayMonitor.externalDisplays.collect { displays ->
                    if (displays.isEmpty()) {
                        stopSelf()
                    } else {
                        presentationHost?.syncWithDisplays(displays)
                    }
                }
            }
        }

        val currentDisplays = app.displayMonitor.refreshAllDisplays()
        val activeCount = presentationHost?.syncWithDisplays(currentDisplays) ?: 0
        if (activeCount <= 0) {
            if (_lastError.value == null) {
                _lastError.value = "No se pudo abrir la ventana en los monitores externos."
            }
            stopSelf()
            return START_NOT_STICKY
        }

        _isRunning.value = true
        _activeMonitorCount.value = activeCount
        updateNotification(activeCount)
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        _activeMonitorCount.value = 0
        presentationHost?.dismissAll()
        presentationHost = null
        desktopViewModel = null
        viewModelStore.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun startForegroundSafely(count: Int) {
        val notification = buildNotification(count)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification(count: Int) {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, buildNotification(count))
    }

    private fun buildNotification(count: Int): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, DesktopOverlayService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val label = if (count == 1) "1 monitor externo" else "$count monitores externos"
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("OnePlusDesk activo")
            .setContentText("Escritorio en $label · Tu teléfono sigue libre")
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .addAction(0, "Detener", stopIntent)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "OnePlusDesk en monitores externos",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Mantiene OnePlusDesk activo en monitores externos mientras usas tu teléfono."
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "oneplusdesk_overlay_channel"
        private const val NOTIFICATION_ID = 4101
        private const val ACTION_START = "com.oneplusdesk.app.action.START_OVERLAY"
        private const val ACTION_STOP = "com.oneplusdesk.app.action.STOP_OVERLAY"
        private const val ACTION_TOGGLE_OVERLAY = "com.oneplusdesk.app.action.TOGGLE_OVERLAY"
        private const val ACTION_KEY_CHAR = "com.oneplusdesk.app.action.KEY_CHAR"
        private const val ACTION_KEY_BACKSPACE = "com.oneplusdesk.app.action.KEY_BACKSPACE"
        private const val ACTION_KEY_ENTER = "com.oneplusdesk.app.action.KEY_ENTER"
        private const val ACTION_KEY_ESCAPE = "com.oneplusdesk.app.action.KEY_ESCAPE"
        private const val EXTRA_OVERLAY_NAME = "extra_overlay_name"
        private const val EXTRA_KEY_TEXT = "extra_key_text"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _activeMonitorCount = MutableStateFlow(0)
        val activeMonitorCount: StateFlow<Int> = _activeMonitorCount.asStateFlow()

        private val _lastError = MutableStateFlow<String?>(null)
        val lastError: StateFlow<String?> = _lastError.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, DesktopOverlayService::class.java).apply {
                action = ACTION_START
            }
            context.startForegroundService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, DesktopOverlayService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }

        fun toggleOverlay(context: Context, overlay: DesktopOverlay) {
            if (!_isRunning.value) return
            context.startService(
                Intent(context, DesktopOverlayService::class.java).apply {
                    action = ACTION_TOGGLE_OVERLAY
                    putExtra(EXTRA_OVERLAY_NAME, overlay.name)
                }
            )
        }

        fun sendTypedChar(context: Context, text: String) {
            if (!_isRunning.value) return
            context.startService(
                Intent(context, DesktopOverlayService::class.java).apply {
                    action = ACTION_KEY_CHAR
                    putExtra(EXTRA_KEY_TEXT, text)
                }
            )
        }

        fun sendKeyAction(context: Context, action: String) {
            if (!_isRunning.value) return
            context.startService(
                Intent(context, DesktopOverlayService::class.java).apply {
                    this.action = action
                }
            )
        }

        fun sendBackspace(context: Context) = sendKeyAction(context, ACTION_KEY_BACKSPACE)
        fun sendEnter(context: Context) = sendKeyAction(context, ACTION_KEY_ENTER)
        fun sendEscape(context: Context) = sendKeyAction(context, ACTION_KEY_ESCAPE)
    }
}
