package org.hoshi.vpn

import android.util.Log
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.SystemProxyStatus

/**
 * Owns one libbox command server and the active sing-box service configuration.
 *
 * The Android VpnService remains the owner of the TUN descriptor. This class
 * coordinates the native engine lifecycle and always tears the command server
 * down before releasing the platform TUN.
 */
internal class HoshiLibboxRuntime(
    private val platformInterface: HoshiPlatformInterface,
    private val onStopRequested: () -> Unit
) : CommandServerHandler {

    private val lock = Any()

    @Volatile
    private var commandServer: CommandServer? = null

    @Volatile
    private var activeConfig: String? = null

    @Throws(Exception::class)
    fun start(config: String) {
        require(config.isNotBlank()) { "sing-box configuration is empty" }

        synchronized(lock) {
            check(commandServer == null) { "sing-box service is already running" }

            val server = CommandServer(this, platformInterface)
            try {
                server.start()
                server.startOrReloadService(config, OverrideOptions())
                activeConfig = config
                commandServer = server
                Log.i(TAG, "sing-box service started")
            } catch (error: Exception) {
                closeServer(server)
                platformInterface.closeTun()
                throw error
            }
        }
    }

    @Throws(Exception::class)
    fun reload() {
        synchronized(lock) {
            val server = commandServer
                ?: throw IllegalStateException("sing-box service is not running")
            val config = activeConfig
                ?: throw IllegalStateException("sing-box configuration is unavailable")
            server.startOrReloadService(config, OverrideOptions())
            Log.i(TAG, "sing-box service reloaded")
        }
    }

    fun stop() {
        val server = synchronized(lock) {
            val current = commandServer
            commandServer = null
            activeConfig = null
            current
        }

        if (server != null) closeServer(server)
        platformInterface.closeTun()
    }

    private fun closeServer(server: CommandServer) {
        try {
            server.closeService()
        } catch (error: Exception) {
            Log.w(TAG, "Unable to close sing-box service", error)
        } finally {
            try {
                server.close()
            } catch (error: Exception) {
                Log.w(TAG, "Unable to close sing-box command server", error)
            }
        }
    }

    override fun serviceStop() {
        // Let Android's service lifecycle perform teardown outside the JNI callback.
        onStopRequested()
    }

    override fun serviceReload() {
        reload()
    }

    override fun getSystemProxyStatus(): SystemProxyStatus =
        SystemProxyStatus().apply {
            available = false
            enabled = false
        }

    override fun setSystemProxyEnabled(enabled: Boolean) {
        // Android system-wide proxy control is intentionally not exposed.
    }

    override fun connectSSHAgent(): Int = -1

    override fun triggerNativeCrash() {
        throw UnsupportedOperationException("Native crash trigger is disabled")
    }

    override fun writeDebugMessage(message: String) {
        // Do not log configuration contents or credentials.
        Log.d(TAG, message.take(MAX_DEBUG_MESSAGE_LENGTH))
    }

    private companion object {
        const val TAG = "HoshiLibboxRuntime"
        const val MAX_DEBUG_MESSAGE_LENGTH = 512
    }
}
