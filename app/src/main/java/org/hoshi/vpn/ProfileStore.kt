package org.hoshi.vpn

import android.util.AtomicFile
import io.nekohasekai.libbox.Libbox
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.charset.StandardCharsets

/**
 * Validates and stores one active sing-box profile in app-private storage.
 *
 * Configurations may contain credentials, so they are never logged or written
 * to shared/external storage. Validation is performed both before saving and
 * after reading. This class does not start a VPN connection.
 */
class ProfileStore(filesDirectory: File) {

    private val profileFile = AtomicFile(
        File(File(filesDirectory, PROFILE_DIRECTORY), ACTIVE_PROFILE_FILE)
    )

    @Synchronized
    @Throws(Exception::class)
    fun save(config: String) {
        validate(config)

        var output: FileOutputStream? = null
        try {
            output = profileFile.startWrite()
            output.write(config.toByteArray(StandardCharsets.UTF_8))
            profileFile.finishWrite(output)
        } catch (error: Exception) {
            if (output != null) {
                profileFile.failWrite(output)
            }
            throw error
        }
    }

    @Synchronized
    @Throws(Exception::class)
    fun read(): String? {
        val baseFile = profileFile.baseFile
        if (!baseFile.isFile) return null

        val config = FileInputStream(baseFile).bufferedReader(StandardCharsets.UTF_8).use {
            it.readText()
        }
        validate(config)
        return config
    }

    @Synchronized
    fun delete() {
        profileFile.delete()
    }

    @Throws(Exception::class)
    private fun validate(config: String) {
        require(config.isNotBlank()) { "Profile is empty" }
        require(config.toByteArray(StandardCharsets.UTF_8).size <= MAX_PROFILE_BYTES) {
            "Profile exceeds the 1 MiB safety limit"
        }
        // Native sing-box parser validates the complete configuration schema.
        Libbox.checkConfig(config)
    }

    private companion object {
        const val PROFILE_DIRECTORY = "profiles"
        const val ACTIVE_PROFILE_FILE = "active.json"
        const val MAX_PROFILE_BYTES = 1024 * 1024
    }
}
