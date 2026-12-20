package org.hoshi.vpn

import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import io.nekohasekai.libbox.TunOptions

/**
 * Owns the Android TUN descriptor for the lifetime of the sing-box engine.
 *
 * The service is not yet started by the UI and is not yet wired into a
 * CommandServer/PlatformInterface. This boundary is deliberately explicit:
 * only a caller holding VPN consent may establish a TUN.
 */
class HoshiVpnService : VpnService() {

    private val descriptorLock = Any()
    private var tunDescriptor: ParcelFileDescriptor? = null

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
        closeTun()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        closeTun()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "HoshiVpnService"
    }
}
