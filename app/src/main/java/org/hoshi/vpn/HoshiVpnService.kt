package org.hoshi.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import io.nekohasekai.libbox.TunOptions
import java.util.concurrent.Executors

/**
 * Foreground Android VPN service. It owns the TUN descriptor and serializes
 * sing-box start/stop requests on a private worker thread.
 */
class HoshiVpnService : VpnService() {

    private val descriptorLock = Any()
    private var tunDescriptor: ParcelFileDescriptor? = null
    private val serviceExecutor = Executors.newSingleThreadExecutor()

    @Volatile
    private var libboxRuntime: HoshiLibboxRuntime? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISCONNECT -> {
                serviceExecutor.execute {
                    stopEngine()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf(startId)
                }
            }
            ACTION_CONNECT, null -> {
                startForeground(NOTIFICATION_ID, buildNotification("در حال آماده‌سازی اتصال…"))
                serviceExecutor.execute {
                    try {
                        val config = ProfileStore(filesDir).read()
                            ?: throw IllegalStateException("هیچ پروفایل معتبری ذخیره نشده است")
                        startEngine(config)
                        updateNotification("HOSHI VPN متصل شد")
                    } catch (error: Exception) {
                        Log.e(TAG, "Unable to start sing-box engine", error)
                        stopEngine()
                        updateNotification("اتصال ناموفق بود؛ پروفایل و موتور VPN را بررسی کنید")
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf(startId)
                    }
                }
            }
            else -> {
                stopSelf(startId)
            }
        }
        return START_NOT_STICKY
    }

    /**
     * Starts the native sing-box service using a previously validated profile.
     * Called only after Android has granted VPN consent and foreground status
     * has been established.
     */
    @Synchronized
    @Throws(Exception::class)
    internal fun startEngine(config: String) {
        check((application as HoshiApplication).isLibboxInitialized) {
            "sing-box engine initialization failed"
        }
        check(VpnService.prepare(this) == null) {
            "VPN permission has not been granted"
        }
        check(libboxRuntime == null) { "HOSHI VPN engine is already running" }

        val platform = HoshiPlatformInterface(this)
        val runtime = HoshiLibboxRuntime(platform) {
            stopSelf()
        }
        libboxRuntime = runtime
        try {
            runtime.start(config)
            Log.i(TAG, "sing-box engine started")
        } catch (error: Exception) {
            libboxRuntime = null
            runtime.stop()
            throw error
        }
    }

    @Synchronized
    internal fun stopEngine() {
        val runtime = libboxRuntime
        libboxRuntime = null
        if (runtime != null) {
            runtime.stop()
        } else {
            closeTun()
        }
    }

    /**
     * Establishes Android's TUN and returns its FD for libbox.openTun().
     * The ParcelFileDescriptor remains owned by this service until closeTun().
     */
    @Synchronized
    internal fun openTun(options: TunOptions): Int {
        check(VpnService.prepare(this) == null) {
            "VPN permission has not been granted"
        }

        val builder = Builder()
        HoshiTunBuilder.configure(this, builder, options)

        val established = builder.establish()
            ?: throw IllegalStateException("Android could not establish the VPN interface")

        try {
            val fd = established.fd
            synchronized(descriptorLock) {
                val previous = tunDescriptor
                tunDescriptor = established
                try {
                    previous?.close()
                } catch (closeError: Exception) {
                    Log.w(TAG, "Unable to close previous TUN descriptor", closeError)
                }
            }
            Log.i(TAG, "Android TUN interface established")
            return fd
        } catch (error: Exception) {
            try {
                established.close()
            } catch (closeError: Exception) {
                error.addSuppressed(closeError)
            }
            throw error
        }
    }

    @Synchronized
    internal fun closeTun() {
        val previous = synchronized(descriptorLock) {
            val current = tunDescriptor
            tunDescriptor = null
            current
        }
        try {
            previous?.close()
        } catch (error: Exception) {
            Log.w(TAG, "Unable to close TUN descriptor", error)
        }
    }

    override fun onRevoke() {
        Log.i(TAG, "VPN permission revoked by the system")
        serviceExecutor.execute {
            stopEngine()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
        super.onRevoke()
    }

    override fun onDestroy() {
        stopEngine()
        serviceExecutor.shutdown()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "HOSHI VPN",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "وضعیت اتصال سرویس VPN"
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun buildNotification(message: String): Notification {
        val stopIntent = Intent(this, HoshiVpnService::class.java).apply {
            action = ACTION_DISCONNECT
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(android.R.drawable.stat_sys_warning)
            .setContentTitle("HOSHI VPN")
            .setContentText(message)
            .setOngoing(true)
            .addAction(
                android.R.drawable.ic_media_pause,
                "قطع اتصال",
                stopPendingIntent
            )
            .build()
    }

    private fun updateNotification(message: String) {
        getSystemService(NotificationManager::class.java)
            .notify(NOTIFICATION_ID, buildNotification(message))
    }

    companion object {
        private const val TAG = "HoshiVpnService"
        private const val CHANNEL_ID = "hoshi_vpn_status"
        private const val NOTIFICATION_ID = 7401
        const val ACTION_CONNECT = "org.hoshi.vpn.action.CONNECT"
        const val ACTION_DISCONNECT = "org.hoshi.vpn.action.DISCONNECT"
    }
}
