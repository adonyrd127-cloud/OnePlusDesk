package com.oneplusdesk.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

enum class NetworkType {
    WIFI,
    ETHERNET,
    CELLULAR,
    OFFLINE
}

data class SystemStatus(
    val batteryLevel: Int = 100,
    val isCharging: Boolean = false,
    val networkType: NetworkType = NetworkType.OFFLINE,
    val mediaVolume: Int = 0,
    val maxMediaVolume: Int = 15,
    val isMuted: Boolean = false
)

/**
 * Reference-counted telemetry monitor for Battery, Network, and Media Volume.
 * Only keeps system listeners registered while at least one desktop display is active,
 * and debounces Settings.System volume notifications to eliminate idle CPU wakeups.
 */
class SystemStatusMonitor(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(readInitialStatus())
    val status: StateFlow<SystemStatus> = _status.asStateFlow()

    private val activeClients = AtomicInteger(0)
    private var isStarted = false
    private var lastNonZeroVolume = 5

    private val debouncedVolumeRefresh = Runnable { refreshVolume() }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            if (intent == null) return
            updateBatteryFromIntent(intent)
        }
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            refreshNetwork()
        }

        override fun onLost(network: Network) {
            refreshNetwork()
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            refreshNetwork()
        }
    }

    private val volumeObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            // Coalesce bursts from unrelated Settings.System writes (brightness, timeout, etc.)
            mainHandler.removeCallbacks(debouncedVolumeRefresh)
            mainHandler.postDelayed(debouncedVolumeRefresh, 150L)
        }
    }

    fun start() {
        activeClients.incrementAndGet()
        if (isStarted) {
            refreshAll()
            return
        }
        isStarted = true
        try {
            val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val stickyBattery = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(batteryReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("UnspecifiedRegisterReceiverFlag")
                context.registerReceiver(batteryReceiver, filter)
            }
            if (stickyBattery != null) {
                updateBatteryFromIntent(stickyBattery)
            }
        } catch (_: Exception) {
            // Safe fallback
        }

        try {
            connectivityManager.registerDefaultNetworkCallback(networkCallback)
        } catch (_: Exception) {
            // Safe fallback
        }

        try {
            context.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                volumeObserver
            )
        } catch (_: Exception) {
            // Safe fallback
        }

        refreshAll()
    }

    fun stop() {
        val remaining = activeClients.decrementAndGet().coerceAtLeast(0)
        if (remaining > 0) return
        activeClients.set(0)
        if (!isStarted) return
        isStarted = false
        mainHandler.removeCallbacks(debouncedVolumeRefresh)
        try {
            context.unregisterReceiver(batteryReceiver)
        } catch (_: Exception) {
            // Already unregistered
        }
        try {
            connectivityManager.unregisterNetworkCallback(networkCallback)
        } catch (_: Exception) {
            // Already unregistered
        }
        try {
            context.contentResolver.unregisterContentObserver(volumeObserver)
        } catch (_: Exception) {
            // Already unregistered
        }
    }

    fun refreshAll() {
        refreshNetwork()
        refreshVolume()
    }

    fun refreshVolume() {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        if (curVol > 0) {
            lastNonZeroVolume = curVol
        }
        val muted = curVol == 0 || audioManager.isStreamMute(AudioManager.STREAM_MUSIC)
        val current = _status.value
        if (current.mediaVolume != curVol || current.maxMediaVolume != maxVol || current.isMuted != muted) {
            _status.value = current.copy(
                mediaVolume = curVol,
                maxMediaVolume = maxVol,
                isMuted = muted
            )
        }
    }

    fun setMediaVolume(volume: Int) {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = volume.coerceIn(0, maxVol)
        try {
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        } catch (_: SecurityException) {
            // Ignore if DND blocks volume modification
        }
        if (target > 0) {
            lastNonZeroVolume = target
        }
        refreshVolume()
    }

    fun toggleMute() {
        val current = _status.value
        if (current.isMuted || current.mediaVolume == 0) {
            setMediaVolume(lastNonZeroVolume.coerceIn(1, current.maxMediaVolume))
        } else {
            lastNonZeroVolume = current.mediaVolume
            setMediaVolume(0)
        }
    }

    private fun readInitialStatus(): SystemStatus {
        val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(0, maxVol)
        if (curVol > 0) lastNonZeroVolume = curVol
        return SystemStatus(
            batteryLevel = 100,
            isCharging = false,
            networkType = detectNetworkType(),
            mediaVolume = curVol,
            maxMediaVolume = maxVol,
            isMuted = curVol == 0
        )
    }

    private fun updateBatteryFromIntent(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val pct = if (level >= 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else _status.value.batteryLevel
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val current = _status.value
        if (current.batteryLevel != pct || current.isCharging != charging) {
            _status.value = current.copy(
                batteryLevel = pct,
                isCharging = charging
            )
        }
    }

    private fun refreshNetwork() {
        val updated = detectNetworkType()
        val current = _status.value
        if (current.networkType != updated) {
            _status.value = current.copy(networkType = updated)
        }
    }

    private fun detectNetworkType(): NetworkType {
        return try {
            val activeNetwork = connectivityManager.activeNetwork ?: return NetworkType.OFFLINE
            val caps = connectivityManager.getNetworkCapabilities(activeNetwork)
                ?: return NetworkType.OFFLINE
            if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
                return NetworkType.OFFLINE
            }
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> NetworkType.ETHERNET
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkType.WIFI
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkType.CELLULAR
                else -> NetworkType.OFFLINE
            }
        } catch (_: Exception) {
            NetworkType.OFFLINE
        }
    }
}
