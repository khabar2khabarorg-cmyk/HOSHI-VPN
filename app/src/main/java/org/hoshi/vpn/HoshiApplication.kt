package org.hoshi.vpn

import android.app.Application
import android.os.Build
import android.util.Log
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.setup
import org.json.JSONObject

/**
 * Initializes the pinned sing-box Android binding once for this app process.
 *
 * The VPN service and PlatformInterface adapter are separate milestones;
 * initializing libbox alone does not create a VPN tunnel.
 */
class HoshiApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        Thread({
            runCatching {
                val workingDirectory = getExternalFilesDir(null) ?: filesDir
                filesDir.mkdirs()
                cacheDir.mkdirs()
                workingDirectory.mkdirs()

                setup(
                    SetupOptions(
                        basePath = filesDir.absolutePath,
                        workingPath = workingDirectory.absolutePath,
                        tempPath = cacheDir.absolutePath,
                        fixAndroidStack = false,
                        commandServerListenPort = 0,
                        commandServerSecret = "",
                        logMaxLines = 3000,
                        debug = BuildConfig.DEBUG,
                        crashReportSource = "HOSHI VPN",
                        appVersion = BuildConfig.VERSION_CODE.toString(),
                        appMarketingVersion = BuildConfig.VERSION_NAME,
                        oomKillerEnabled = false,
                        oomKillerDisabled = false,
                        oomMemoryLimit = 0L,
                        powerReportEnabled = false,
                        platformMetadata = JSONObject().apply {
                            put("os", "Android ${Build.VERSION.RELEASE}")
                            put("sdk", Build.VERSION.SDK_INT)
                            put("manufacturer", Build.MANUFACTURER)
                            put("model", Build.MODEL)
                        }.toString(),
                    ),
                )
            }.onFailure { error ->
                Log.e(TAG, "Unable to initialize sing-box libbox", error)
            }
        }, "hoshi-libbox-setup").start()
    }

    private companion object {
        const val TAG = "HoshiApplication"
    }
}
