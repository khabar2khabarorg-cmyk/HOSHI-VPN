package org.hoshi.vpn

import android.app.Application
import android.os.Build
import android.util.Log
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.setup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONObject

/**
 * Initializes the native sing-box runtime once for this application process.
 * This does not start a VPN tunnel; the VpnService adapter is a separate milestone.
 */
class HoshiApplication : Application() {
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            runCatching {
                val workingDirectory = getExternalFilesDir(null) ?: filesDir
                workingDirectory.mkdirs()
                setup(
                    SetupOptions(
                        basePath = filesDir.absolutePath,
                        workingPath = workingDirectory.absolutePath,
                        tempPath = cacheDir.absolutePath,
                        fixAndroidStack = false,
                        commandServerListenPort = 0,
                        commandServerSecret = "",
                        logMaxLines = 500,
                        debug = BuildConfig.DEBUG,
                        crashReportSource = "HOSHI VPN",
                        appVersion = BuildConfig.VERSION_CODE.toString(),
                        appMarketingVersion = BuildConfig.VERSION_NAME,
                        oomKillerEnabled = false,
                        oomKillerDisabled = false,
                        oomMemoryLimit = 0L,
                        powerReportEnabled = false,
                        platformMetadata = JSONObject().apply {
                            put("os", "Android")
                            put("sdk", Build.VERSION.SDK_INT)
                            put("manufacturer", Build.MANUFACTURER)
                            put("model", Build.MODEL)
                        }.toString(),
                    ),
                )
                Log.i(TAG, "sing-box libbox runtime initialized")
            }.onFailure { error ->
                Log.e(TAG, "sing-box libbox initialization failed", error)
            }
        }
    }

    companion object {
        private const val TAG = "HoshiApplication"
    }
}
