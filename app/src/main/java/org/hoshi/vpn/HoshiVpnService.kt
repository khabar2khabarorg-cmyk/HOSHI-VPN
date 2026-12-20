package org.hoshi.vpn

import android.net.VpnService
import android.util.Log

/**
 * Android VPN service registration point.
 *
 * This service intentionally does not establish a TUN device yet. The exact
 * libbox PlatformInterface bridge, CommandServer lifecycle and descriptor
 * ownership must be implemented before a connection can be started.
 */
class HoshiVpnService : VpnService() {

    override fun onRevoke() {
        Log.i(TAG, "VPN permission revoked by the system")
        stopSelf()
        super.onRevoke()
    }

    private companion object {
        const val TAG = "HoshiVpnService"
    }
}
