package org.hoshi.vpn

import android.app.Application
import android.util.Log
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.SetupOptions

/**
 * Application entry point and process-wide sing-box runtime initialization.
 *
 * The options below are intentionally limited to stable filesystem and
 * diagnostic settings. The Android PlatformInterface and VPN service are
 * wired in a separate implementation step.
 */
class HoshiApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        initializeLibbox()
    }

    private fun initializeLibbox() {
        val workingDirectory = getExternalFilesDir(null) ?: filesDir
        filesDir.mkdirs()
        cacheDir.mkdirs()
        workingDirectory.mkdirs()

        val options = SetupOptions().apply {
            basePath = filesDir.absolutePath
            workingPath = workingDirectory.absolutePath
            tempPath = cacheDir.absolutePath
            commandServerListenPort = 0
            commandServerSecret = ""
            logMaxLines = 3000L
            debug = false
            appVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "0.1.0"
            appMarketingVersion = appVersion
        }

        try {
            Libbox.setup(options)
            Log.i(TAG, "sing-box libbox ${Libbox.version()} initialized")
        } catch (error: Exception) {
            Log.e(TAG, "Unable to initialize sing-box libbox", error)
        }
    }

    private companion object {
        const val TAG = "HoshiApplication"
    }
}