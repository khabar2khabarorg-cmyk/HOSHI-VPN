package org.hoshi.vpn

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.net.RouteInfo
import io.nekohasekai.libbox.BridgeOptions
import io.nekohasekai.libbox.BridgeSession
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NeighborUpdateListener
import io.nekohasekai.libbox.NetworkInterface as LibboxNetworkInterface
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.Notification
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.PlatformUser
import io.nekohasekai.libbox.ShellSession
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface as JavaNetworkInterface
import java.util.concurrent.ConcurrentHashMap

/**
 * Conservative adapter for the pinned libbox 1.14.10 Android binding.
 *
 * Network interface enumeration is backed by Android ConnectivityManager and
 * java.net.NetworkInterface. VPN transports and HOSHI's own TUN are excluded
 * so sing-box cannot mistake its tunnel for an upstream physical interface.
 *
 * This remains an integration boundary, not a complete VPN runtime.
 */
internal class HoshiPlatformInterface(
    private val vpnService: HoshiVpnService
) : PlatformInterface {

    @Volatile
    private var tunInterfaceName: String? = null

    private val monitorLock = Any()
    private val defaultNetworkCallbacks =
        ConcurrentHashMap<InterfaceUpdateListener, ConnectivityManager.NetworkCallback>()

    override fun autoDetectInterfaceControl(fileDescriptor: Int) {
        check(vpnService.protect(fileDescriptor)) {
            "VpnService.protect() rejected an outbound sing-box socket"
        }
    }

    override fun openTun(options: TunOptions): Int =
        vpnService.openTun(options)

    /** Releases the Android-owned TUN descriptor after libbox has stopped. */
    fun closeTun() {
        vpnService.closeTun()
    }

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
     * HOSHI does not request Wi-Fi identifiers. Empty values avoid exposing
     * SSID/BSSID data that may be restricted by Android privacy controls.
     */
    override fun readWIFIState(): WIFIState = WIFIState("", "")

    override fun closeDefaultInterfaceMonitor(listener: InterfaceUpdateListener) {
        val callback = synchronized(monitorLock) {
            defaultNetworkCallbacks.remove(listener)
        } ?: return
        val connectivity = vpnService.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager ?: return
        try {
            connectivity.unregisterNetworkCallback(callback)
        } catch (_: IllegalArgumentException) {
            // Already unregistered by the framework or a previous close.
        }
    }

    override fun closeNeighborMonitor(listener: NeighborUpdateListener) {
        // Neighbor monitoring is not enabled by this Android MVP.
    }

    override fun cancelNotification(identifier: String, typeID: Int) {
        // HOSHI does not post libbox notifications yet.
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
        // ConnectivityManager exposes connection-owner lookup from Android 10.
        // Older releases cannot provide this information through the public API.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return emptyConnectionOwner()
        }

        val local = InetSocketAddress(InetAddress.getByName(sourceAddress), sourcePort)
        val remote = InetSocketAddress(InetAddress.getByName(destinationAddress), destinationPort)
        val uid = (vpnService.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager)
            ?.getConnectionOwnerUid(protocol, local, remote)
            ?: return emptyConnectionOwner()

        if (uid < 0) return emptyConnectionOwner()

        val packages = vpnService.packageManager.getPackagesForUid(uid)
            ?.filter { it.isNotBlank() }
            ?.distinct()
            .orEmpty()

        return ConnectionOwner().apply {
            userId = uid
            userName = "uid:$uid"
            processPath = ""
            setAndroidPackageNames(ListStringIterator(packages))
        }
    }

    private fun emptyConnectionOwner() = ConnectionOwner().apply {
        userId = -1
        userName = ""
        processPath = ""
        setAndroidPackageNames(ListStringIterator(emptyList()))
    }

    /**
     * Return real, non-VPN network interfaces visible to Android. The TUN
     * registered by sing-box is filtered by name. IPv6 scope IDs are removed
     * because libbox parses addresses as IP prefixes, which do not accept zones.
     */
    override fun getInterfaces(): NetworkInterfaceIterator {
        val connectivity = vpnService.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager
            ?: throw IllegalStateException("Android ConnectivityManager is unavailable")

        val ownTunName = tunInterfaceName
        val interfacesByName = LinkedHashMap<String, LibboxNetworkInterface>()

        for (network: Network in connectivity.allNetworks) {
            val properties = connectivity.getLinkProperties(network) ?: continue
            val capabilities = connectivity.getNetworkCapabilities(network) ?: continue

            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue

            val name = properties.interfaceName?.takeIf { it.isNotBlank() } ?: continue
            if (name == ownTunName) continue
            if (interfacesByName.containsKey(name)) continue

            val javaInterface = try {
                JavaNetworkInterface.getByName(name)
            } catch (_: Exception) {
                null
            } ?: continue

            val mtu = try {
                javaInterface.mtu
            } catch (_: Exception) {
                -1
            }
            if (mtu <= 0) continue

            val addresses = javaInterface.interfaceAddresses.mapNotNull { item ->
                val address = item.address ?: return@mapNotNull null
                val host = address.hostAddress?.substringBefore('%')
                    ?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                "$host/${item.networkPrefixLength}"
            }

            val dnsServers = properties.dnsServers
                .mapNotNull(::withoutScope)

            val gateways = properties.routes
                .asSequence()
                .filter { route: RouteInfo ->
                    val destination = route.destination
                    destination != null &&
                        destination.prefixLength == 0 &&
                        route.gateway?.isAnyLocalAddress == false
                }
                .mapNotNull { route -> route.gateway?.let(::withoutScope) }
                .distinct()
                .toList()

            val boxInterface = LibboxNetworkInterface()
            boxInterface.name = name
            boxInterface.index = javaInterface.index
            boxInterface.mtu = mtu
            boxInterface.addresses = ListStringIterator(addresses)
            boxInterface.dnsServer = ListStringIterator(dnsServers)
            boxInterface.gateway = ListStringIterator(gateways)
            boxInterface.type = when {
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                    Libbox.InterfaceTypeWIFI
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                    Libbox.InterfaceTypeCellular
                capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                    Libbox.InterfaceTypeEthernet
                else -> Libbox.InterfaceTypeOther
            }

            // These are the Linux IFF_* bit values used by sing-box.
            // Only set flags that Java's NetworkInterface API can verify.
            var flags = 0
            try {
                if (javaInterface.isUp) flags = flags or IFF_UP
                if (javaInterface.isLoopback) flags = flags or IFF_LOOPBACK
                if (javaInterface.isPointToPoint) flags = flags or IFF_POINT_TO_POINT
                if (javaInterface.supportsMulticast()) flags = flags or IFF_MULTICAST
            } catch (_: Exception) {
                // Keep the flags that were safely determined so far.
            }
            boxInterface.flags = flags
            boxInterface.metered =
                !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

            interfacesByName[name] = boxInterface
        }

        return ListNetworkInterfaceIterator(interfacesByName.values.toList())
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
        val connectivity = vpnService.getSystemService(Context.CONNECTIVITY_SERVICE)
            as? ConnectivityManager
            ?: throw IllegalStateException("Android ConnectivityManager is unavailable")

        synchronized(monitorLock) {
            if (defaultNetworkCallbacks.containsKey(listener)) return

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    publishDefaultNetwork(connectivity, network, listener)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    if (networkCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                        publishNoDefaultNetwork(listener)
                    } else {
                        publishDefaultNetwork(connectivity, network, listener)
                    }
                }

                override fun onLinkPropertiesChanged(
                    network: Network,
                    linkProperties: android.net.LinkProperties
                ) {
                    publishDefaultNetwork(connectivity, network, listener)
                }

                override fun onLost(network: Network) {
                    publishNoDefaultNetwork(listener)
                }
            }

            // Android 9-11's default callback can report this app's own VPN.
            // Match the upstream sing-box Android strategy: best-matching
            // physical network on Android 12+, a NOT_VPN request on 9-11,
            // and the default callback on Android 7-8.1 (before VPN defaults
            // were reported by this API).
            try {
                when {
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                        connectivity.registerBestMatchingNetworkCallback(
                            physicalNetworkRequest(),
                            callback,
                            Handler(Looper.getMainLooper())
                        )
                    }
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.P -> {
                        connectivity.requestNetwork(physicalNetworkRequest(), callback)
                    }
                    else -> {
                        connectivity.registerDefaultNetworkCallback(callback)
                    }
                }
                defaultNetworkCallbacks[listener] = callback
            } catch (error: Exception) {
                try {
                    connectivity.unregisterNetworkCallback(callback)
                } catch (_: Exception) {
                    // Registration may have failed before the callback was installed.
                }
                throw error
            }
        }
    }

    private fun publishDefaultNetwork(
        connectivity: ConnectivityManager,
        network: Network,
        listener: InterfaceUpdateListener
    ) {
        val capabilities = connectivity.getNetworkCapabilities(network)
        if (capabilities == null ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        ) {
            publishNoDefaultNetwork(listener)
            return
        }

        val interfaceName = connectivity.getLinkProperties(network)
            ?.interfaceName
            ?.takeIf { it.isNotBlank() }
        val javaInterface = interfaceName?.let { name ->
            try {
                JavaNetworkInterface.getByName(name)
            } catch (_: Exception) {
                null
            }
        }

        if (interfaceName == null || javaInterface == null || javaInterface.index <= 0) {
            listener.updateDefaultInterface("", -1, false, false)
            listener.updateNetworkPath("")
            return
        }

        val isExpensive =
            !capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
        // Android exposes no direct equivalent of Apple's constrained-path flag.
        listener.updateDefaultInterface(interfaceName, javaInterface.index, isExpensive, false)
        listener.updateNetworkPath(interfaceName)
    }

    private fun publishNoDefaultNetwork(listener: InterfaceUpdateListener) {
        listener.updateDefaultInterface("", -1, false, false)
        listener.updateNetworkPath("")
    }

    private fun physicalNetworkRequest(): NetworkRequest =
        NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_RESTRICTED)
            .addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            .build()

    override fun startNeighborMonitor(listener: NeighborUpdateListener) {
        throw UnsupportedOperationException("Neighbor monitoring is not enabled in HOSHI")
    }

    private fun withoutScope(address: InetAddress?): String? =
        address?.hostAddress?.substringBefore('%')?.takeIf { it.isNotBlank() }

    private class ListStringIterator(
        private val values: List<String>
    ) : StringIterator {
        private var position = 0

        override fun len(): Int = values.size

        override fun hasNext(): Boolean = position < values.size

        override fun next(): String =
            if (hasNext()) values[position++] else ""
    }

    private class ListNetworkInterfaceIterator(
        private val values: List<LibboxNetworkInterface>
    ) : NetworkInterfaceIterator {
        private var position = 0

        override fun hasNext(): Boolean = position < values.size

        override fun next(): LibboxNetworkInterface {
            check(hasNext()) { "No network interfaces remain" }
            return values[position++]
        }
    }

    private companion object {
        const val IFF_UP = 0x1
        const val IFF_LOOPBACK = 0x8
        const val IFF_POINT_TO_POINT = 0x10
        const val IFF_MULTICAST = 0x1000
    }
}
