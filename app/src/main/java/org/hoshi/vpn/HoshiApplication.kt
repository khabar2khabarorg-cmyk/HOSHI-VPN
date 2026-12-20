package org.hoshi.vpn

import android.app.Application

/**
 * Application entry point.
 *
 * The pinned libbox artifact does not expose the setup API in the same form
 * as the upstream SFA application source. Initialization stays disabled
 * until the generated API of the exact artifact is inspected and adapted.
 */
class HoshiApplication : Application()
