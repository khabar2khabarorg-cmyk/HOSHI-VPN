package org.hoshi.vpn

import android.app.Application
import android.util.Log
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.SetupOptions

/**
 * Application entry point and process-wide sing-box runtime initialization.
 * Initialization state is exposed so the UI and VPN service never report a
 * successful connection when the native engine failed to load.
 */
class HoshiApplication : Application() {

    @Volatile
    var isLibboxInitialized: Boolean = false
        private set

    @Volatile
    var initializationFailure: String? = null
        private set

    override fun onCreate() {
        super.onCreate()
        initializeLibbox()
    }

    private fun initializeLibbox() {
        try {
            val workingDirectory = getExternalFilesDir(null) ?: filesDir
            check(filesDir.mkdirs() || filesDir.isDirectory) { "Cannot create app data directory" }
            check(cacheDir.mkdirs() || cacheDir.isDirectory) { "Cannot create cache directory" }
            check(workingDirectory.mkdirs() || workingDirectory.isDirectory) {
                "Cannot create sing-box working directory"
            }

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

            Libbox.setup(options)
            isLibboxInitialized = true
            initializationFailure = null
            Log.i(TAG, "sing-box libbox ${Libbox.version()} initialized")
        } catch (error: Exception) {
            initializationFailure = error.javaClass.simpleName
            Log.e(TAG, "Unable to initialize sing-box libbox", error)
        } catch (error: LinkageError) {
            initializationFailure = error.javaClass.simpleName
            Log.e(TAG, "Native sing-box library could not be loaded", error)
        }
    }

    private companion object {
        const val TAG = "HoshiApplication"
    }
}
