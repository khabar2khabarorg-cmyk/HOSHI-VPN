package org.hoshi.vpn

import android.app.Application

/**
 * Application entry point.
 *
 * libbox initialization is intentionally deferred until its exact generated
 * Android API has been verified against the pinned dependency.
 */
class HoshiApplication : Application()
