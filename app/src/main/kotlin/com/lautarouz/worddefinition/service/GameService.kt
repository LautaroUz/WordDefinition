package com.lautarouz.worddefinition.service

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.lautarouz.worddefinition.MainActivity
import com.lautarouz.worddefinition.R
import com.lautarouz.worddefinition.data.SettingsStore
import com.lautarouz.worddefinition.data.deckStore
import com.lautarouz.worddefinition.data.localAddresses
import com.lautarouz.worddefinition.data.withAppLanguage
import java.io.IOException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import worddefinition.game.Event
import worddefinition.server.GameHost
import worddefinition.server.RunningServer
import worddefinition.server.WebAssets
import worddefinition.server.startServer

/** A game that is open for players to join. */
data class OpenGame(
    val host: GameHost,
    val port: Int,
    /** The LAN addresses of this phone. Empty without Wi-Fi or hotspot. */
    val addresses: List<String> = emptyList(),
    /** The one the QR code and notification use. */
    val chosen: String? = null,
) {
    val joinUrl: String? get() = chosen?.let { "http://$it:$port" }
    val localUrl: String get() = "http://127.0.0.1:$port"
}

/**
 * Runs the server in the foreground, so the game goes on while the screen shows something else or
 * is off.
 */
class GameService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var server: RunningServer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var starting = false

    /** Guarded by `this`, together with [server]: the service can be stopped while still opening. */
    private var destroyed = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        // Must happen right away, before the server is up.
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            notification(mutableGame.value?.joinUrl),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
            } else {
                0
            },
        )
        if (!starting) {
            starting = true
            acquireLocks()
            scope.launch(Dispatchers.IO) { openGame() }
        }
        return START_NOT_STICKY
    }

    private suspend fun openGame() {
        try {
            val settings = SettingsStore(this).load()
            val host = GameHost(settings.options.toConfig(), deckStore(this).cards(settings.deckLanguage))
            host.send(Event.SetPauseOnDisconnect(settings.pauseOnDisconnect))
            val running = startServer(assetClient(), host)
            val addresses = localAddresses()
            synchronized(this) {
                if (destroyed) {
                    running.stop()
                    return
                }
                server = running
                mutableGame.value = OpenGame(host, running.port, addresses, addresses.firstOrNull())
            }
        } catch (e: IOException) {
            fail(e)
        } catch (e: IllegalStateException) {
            fail(e)
        }
        watchAddresses()
    }

    private fun fail(e: Exception) {
        Log.e(TAG, "Could not open the game", e)
        mutableFailed.value = true
        stopSelf()
    }

    /** Hotspots don't reliably announce themselves, so the interfaces are simply looked at again. */
    private suspend fun watchAddresses() {
        while (scope.isActive) {
            val found = localAddresses()
            mutableGame.update { game ->
                game?.copy(
                    addresses = found,
                    chosen = game.chosen?.takeIf { it in found } ?: found.firstOrNull(),
                )
            }
            val game = mutableGame.value ?: return
            refreshNotification(game.joinUrl)
            delay(ADDRESS_CHECK_MS)
        }
    }

    private var shown: String? = null

    /** Shows the notification again if the address or the app's language changed. */
    @SuppressLint("MissingPermission") // Without the permission the notification is just hidden.
    private fun refreshNotification(url: String?) {
        val current = "${SettingsStore(this).load().appLanguage} $url"
        if (current == shown) return
        shown = current
        getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification(url))
    }

    private fun assetClient() = WebAssets { path ->
        try {
            assets.open("web/$path").use { it.readBytes() }
        } catch (_: IOException) {
            null
        }
    }

    private fun notification(url: String?): Notification {
        // Looked up every time: the language can be changed while the game is open.
        val texts = withAppLanguage(applicationContext)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, texts.getString(R.string.notification_channel), NotificationManager.IMPORTANCE_LOW)
        )
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, GameService::class.java).setAction(ACTION_STOP), PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(texts.getString(R.string.notification_title))
            .setContentText(url ?: texts.getString(R.string.no_network))
            .setContentIntent(open)
            .addAction(0, texts.getString(R.string.notification_stop), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    @Suppress("DEPRECATION") // The newer mode only works with the screen on.
    private fun acquireLocks() {
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "WordDefinition:game")
            .apply { acquire(MAX_GAME_MS) }
        wifiLock = applicationContext.getSystemService(WifiManager::class.java)
            .createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "WordDefinition:game")
            .apply { acquire() }
    }

    override fun onDestroy() {
        scope.cancel()
        val running = synchronized(this) {
            destroyed = true
            mutableGame.value = null
            server
        }
        wakeLock?.takeIf { it.isHeld }?.release()
        wifiLock?.takeIf { it.isHeld }?.release()
        // Stopping waits for the connections to close, which can't happen on the main thread.
        running?.let { Thread { it.stop() }.start() }
        super.onDestroy()
    }

    companion object {
        private const val TAG = "GameService"
        private const val CHANNEL = "game"
        private const val NOTIFICATION_ID = 1
        private const val ACTION_STOP = "stop"
        private const val ADDRESS_CHECK_MS = 3000L
        private const val MAX_GAME_MS = 8 * 60 * 60 * 1000L

        private val mutableGame = MutableStateFlow<OpenGame?>(null)
        private val mutableFailed = MutableStateFlow(false)

        /** The open game, or null. The screens of the app watch this. */
        val game: StateFlow<OpenGame?> = mutableGame.asStateFlow()

        /** True if the server could not be started. */
        val failed: StateFlow<Boolean> = mutableFailed.asStateFlow()

        fun open(context: Context) {
            mutableFailed.value = false
            ContextCompat.startForegroundService(context, Intent(context, GameService::class.java))
        }

        fun close(context: Context) {
            context.stopService(Intent(context, GameService::class.java))
        }

        fun chooseAddress(address: String) {
            mutableGame.update { it?.copy(chosen = address) }
        }
    }
}
