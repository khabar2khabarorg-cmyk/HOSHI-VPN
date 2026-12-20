package org.hoshi.vpn

import io.nekohasekai.libbox.BridgeOptions
import io.nekohasekai.libbox.BridgeSession
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NeighborUpdateListener
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.Notification
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.PlatformUser
import io.nekohasekai.libbox.ShellSession
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState

/**
 * Conservative adapter for the pinned libbox 1.14.10 Android binding.
 *
 * Only operations whose Android semantics are implemented are enabled.
 * Unsupported optional platform integrations fail loudly rather than
 * returning fabricated network, user, shell, or DNS data.
 *
 * This is an integration boundary, not a complete VPN runtime. In particular,
 * default-network monitoring and interface enumeration must be implemented
 * before CommandServer is started for normal use.
 */
internal class HoshiPlatformInterface(
    private val vpnService: HoshiVpnService
) : PlatformInterface {

    @Volatile
    private var tunInterfaceName: String? = null

    override fun autoDetectInterfaceControl(fileDescriptor: Int) {
        check(vpnService.protect(fileDescriptor)) {
            "VpnService.protect() rejected an outbound sing-box socket"
        }
    }

    override fun openTun(options: TunOptions): Int =
        vpnService.openTun(options)

    override fun registerMyInterface(name: String) {
        tunInterfaceName = name.takeIf { it.isNotBlank() }
    }

    override fun includeAllNetworks(): Boolean = false

    override fun usePlatformAutoDetectInterfaceControl(): Boolean = true

    override fun usePlatformBridge(): Boolean = false

    override fun usePlatformShell(): Boolean = false

    override fun underAppStore(): Boolean = false

    override fun underNetworkExtension(): Boolean = false

    override fun tailscaleHostname(): String = ""

    /**
     * The pinned API requires a value, but HOSHI does not request Wi-Fi
     * identifiers. Empty values avoid exposing or inventing SSID/BSSID data.
     */
    override fun readWIFIState(): WIFIState = WIFIState("", "")

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        // No monitor is registered by this adapter yet.
    }

    override fun closeNeighborMonitor(listener: NeighborUpdateListener) {
        // Neighbor monitoring is not enabled by this Android MVP.
    }

    override fun cancelNotification(identifier: String, typeID: Int) {
        // HOSHI does not post libbox notifications yet, so there is nothing to cancel.
    }

    override fun clearDNSCache() {
        // Android's system resolver cache is not app-clearable.
    }

    override fun checkPlatformShell() {
        throw UnsupportedOperationException("Platform shell is not supported on Android")
    }

    override fun createBridge(options: BridgeOptions): BridgeSession {
        throw UnsupportedOperationException("Platform bridge is not enabled in HOSHI")
    }

    override fun findConnectionOwner(
        protocol: Int,
        sourceAddress: String,
        sourcePort: Int,
        destinationAddress: String,
        destinationPort: Int
    ): ConnectionOwner {
        throw UnsupportedOperationException(
            "Connection-owner lookup is not implemented for this Android adapter"
        )
    }

    override fun getInterfaces(): NetworkInterfaceIterator {
        throw UnsupportedOperationException(
            "Android network-interface enumeration is not implemented; refusing to return fabricated data"
        )
    }

    override fun localDNSTransport(): LocalDNSTransport? = null

    override fun lookupSFTPServer(): String {
        throw UnsupportedOperationException("SFTP server lookup is not supported")
    }

    override fun lookupUser(username: String): PlatformUser {
        throw UnsupportedOperationException("Platform user lookup is not supported on Android")
    }

    override fun openShellSession(
        user: PlatformUser,
        workingDirectory: String,
        arguments: StringIterator,
        environment: String,
        rows: Int,
        columns: Int
    ): ShellSession {
        throw UnsupportedOperationException("Platform shell sessions are not supported on Android")
    }

    override fun readSystemSSHHostKey(): String {
        throw UnsupportedOperationException("System SSH host keys are not available to this app")
    }

    override fun sendNotification(notification: Notification) {
        throw UnsupportedOperationException("Engine notification routing is not wired yet")
    }

    override fun startDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        throw UnsupportedOperationException(
            "Default-network monitoring must be implemented before CommandServer startup"
        )
    }

    override fun startNeighborMonitor(listener: NeighborUpdateListener) {
        throw UnsupportedOperationException("Neighbor monitoring is not enabled in HOSHI")
    }
}
