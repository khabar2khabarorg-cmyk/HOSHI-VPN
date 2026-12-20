package org.hoshi.vpn

import android.content.pm.PackageManager
import android.net.ProxyInfo
import android.net.VpnService
import android.os.Build
import io.nekohasekai.libbox.RoutePrefix
import io.nekohasekai.libbox.RoutePrefixIterator
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.TunOptions

/**
 * Maps the pinned libbox 1.14.10 TUN options to Android's VpnService.Builder.
 *
 * This class only configures a Builder. The service must still establish the
 * interface, retain the returned ParcelFileDescriptor, and coordinate its
 * lifetime with CommandServer before it can claim to be connected.
 */
internal object HoshiTunBuilder {

    fun configure(
        service: VpnService,
        builder: VpnService.Builder,
        options: TunOptions
    ) {
        require(options.mtu in MIN_MTU..MAX_MTU) {
            "Unsupported TUN MTU: ${options.mtu}"
        }

        builder.setSession(SESSION_NAME)
            .setMtu(options.mtu)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            builder.setMetered(false)
        }

        options.inet4Address.forEachRemaining { prefix ->
            builder.addAddress(prefix.address(), prefix.prefix())
        }
        options.inet6Address.forEachRemaining { prefix ->
            builder.addAddress(prefix.address(), prefix.prefix())
        }

        if (options.autoRoute) {
            val dnsMode = options.dnsMode?.value.orEmpty()
            if (!dnsMode.equals(DNS_MODE_DISABLED, ignoreCase = true)) {
                options.dnsServerAddress.forEachRemaining { address ->
                    builder.addDnsServer(address)
                }
            }

            // RouteRange is the compatible API for Android 10 (API 29).
            // sing-box supplies these ranges with exclusions already accounted for.
            options.inet4RouteRange.forEachRemaining { prefix ->
                builder.addRoute(prefix.address(), prefix.prefix())
            }
            options.inet6RouteRange.forEachRemaining { prefix ->
                builder.addRoute(prefix.address(), prefix.prefix())
            }

            options.includePackage.forEachRemaining { packageName ->
                try {
                    builder.addAllowedApplication(packageName)
                } catch (error: PackageManager.NameNotFoundException) {
                    throw IllegalArgumentException(
                        "Included application is not installed: $packageName",
                        error
                    )
                }
            }

            options.excludePackage.forEachRemaining { packageName ->
                try {
                    builder.addDisallowedApplication(packageName)
                } catch (error: PackageManager.NameNotFoundException) {
                    throw IllegalArgumentException(
                        "Excluded application is not installed: $packageName",
                        error
                    )
                }
            }
        }

        if (options.isHTTPProxyEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val bypassDomains = options.httpProxyBypassDomain.toList()
            builder.setHttpProxy(
                ProxyInfo.buildDirectProxy(
                    options.httpProxyServer,
                    options.httpProxyServerPort,
                    bypassDomains
                )
            )
        }
    }

    private inline fun RoutePrefixIterator.forEachRemaining(action: (RoutePrefix) -> Unit) {
        while (hasNext()) action(next())
    }

    private inline fun StringIterator.forEachRemaining(action: (String) -> Unit) {
        while (hasNext()) action(next())
    }

    private fun StringIterator.toList(): List<String> {
        val values = ArrayList<String>(len().coerceAtLeast(0))
        forEachRemaining(values::add)
        return values
    }

    private const val SESSION_NAME = "HOSHI VPN"
    private const val DNS_MODE_DISABLED = "disabled"
    private const val MIN_MTU = 576
    private const val MAX_MTU = 9000
}
