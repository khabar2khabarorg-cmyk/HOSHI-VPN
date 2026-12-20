package org.hoshi.vpn

import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import io.nekohasekai.libbox.TunOptions

/**
 * Owns the Android TUN descriptor for the lifetime of the sing-box engine.
 *
 * The service must be started by an explicit user action after VPN consent.
 * The command server and TUN are stopped together on revoke or destruction.
 */
class HoshiVpnService : VpnService() {

    private val descriptorLock = Any()
    private var tunDescriptor: ParcelFileDescriptor? = null

    @Volatile
    private var libboxRuntime: HoshiLibboxRuntime? = null

    /**
     * Starts the native sing-box service using a previously validated profile.
     * The caller must first promote this VpnService to foreground on supported
     * Android versions before invoking this method.
     */
    @Synchronized
    @Throws(Exception::class)
    internal fun startEngine(config: String) {
        check(VpnService.prepare(this) == null) {
            "VPN permission has not been granted"
        }
        check(libboxRuntime == null) { "HOSHI VPN engine is already running" }

        val platform = HoshiPlatformInterface(this)
        val runtime = HoshiLibboxRuntime(platform) {
            // Native stop callbacks must not synchronously re-enter libbox teardown.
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
     * Establishes the Android TUN and returns its FD for libbox.openTun().
     * The ParcelFileDescriptor remains owned by this service until
     * [closeTun] is called; callers must not close it themselves.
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
        stopEngine()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopEngine()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "HoshiVpnService"
    }
}
