package org.hoshi.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.io.ByteArrayOutputStream

/**
 * Profile import and VPN-permission onboarding.
 * Importing and validating a profile does not start a VPN tunnel.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView
    private lateinit var configEditor: EditText
    private val profileStore by lazy { ProfileStore(filesDir) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val title = TextView(this).apply {
            text = "HOSHI VPN"
            textSize = 28f
            gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = permissionStatus()
            textSize = 14f
            gravity = Gravity.CENTER
        }
        configEditor = EditText(this).apply {
            hint = "Paste sing-box JSON configuration here"
            textSize = 13f
            gravity = Gravity.TOP or Gravity.START
            minLines = 7
            maxLines = 12
            setHorizontallyScrolling(false)
            setPadding(16, 16, 16, 16)
        }
        val importFileButton = Button(this).apply {
            text = "Import configuration file"
            setOnClickListener { openConfigFile() }
        }
        val saveButton = Button(this).apply {
            text = "Validate and save profile"
            setOnClickListener { saveProfile() }
        }
        val loadButton = Button(this).apply {
            text = "Load saved profile"
            setOnClickListener { loadProfile() }
        }
        val deleteButton = Button(this).apply {
            text = "Delete saved profile"
            setOnClickListener { deleteProfile() }
        }
        val permissionButton = Button(this).apply {
            text = "Grant VPN permission"
            setOnClickListener { requestVpnPermission() }
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(24, 24, 24, 24)
            addView(title, matchWrap())
            addView(status, matchWrap().apply { topMargin = 12 })
            addView(configEditor, matchWrap().apply { topMargin = 20 })
            addView(importFileButton, matchWrap().apply { topMargin = 8 })
            addView(saveButton, matchWrap().apply { topMargin = 4 })
            addView(loadButton, matchWrap().apply { topMargin = 4 })
            addView(deleteButton, matchWrap().apply { topMargin = 4 })
            addView(permissionButton, matchWrap().apply { topMargin = 12 })
        }
        setContentView(layout)
        refreshProfileStatus()
    }

    @Deprecated("Deprecated in Android API; retained for minSdk 24 compatibility.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        when (requestCode) {
            VPN_PERMISSION_REQUEST -> {
                status.text = if (VpnService.prepare(this) == null) {
                    "VPN permission granted. No VPN tunnel is active yet."
                } else {
                    "VPN permission was not granted. No VPN tunnel is active."
                }
            }
            CONFIG_FILE_REQUEST -> importSelectedFile(data)
        }
    }

    private fun openConfigFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/json"
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, CONFIG_FILE_REQUEST)
    }

    private fun importSelectedFile(result: Intent) {
        val uri = result.data ?: return
        try {
            val input = contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Unable to open selected file")
            val bytes = input.use { stream ->
                val output = ByteArrayOutputStream()
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = stream.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= MAX_PROFILE_BYTES) {
                        "Configuration file exceeds the 1 MiB limit"
                    }
                    output.write(buffer, 0, count)
                }
                output.toByteArray()
            }
            configEditor.setText(bytes.toString(Charsets.UTF_8))
            status.text = "File imported into the editor. Validate and save it before use."
        } catch (error: Exception) {
            status.text = safeError(error)
        }
    }

    private fun saveProfile() {
        try {
            profileStore.save(configEditor.text.toString())
            status.text = "Configuration validated by sing-box and saved privately on this device. VPN is not connected."
        } catch (error: Exception) {
            status.text = safeError(error)
        }
    }

    private fun loadProfile() {
        try {
            val config = profileStore.read()
            if (config == null) {
                status.text = "No saved profile found."
            } else {
                configEditor.setText(config)
                status.text = "Saved profile loaded. VPN is not connected."
            }
        } catch (error: Exception) {
            status.text = safeError(error)
        }
    }

    private fun deleteProfile() {
        profileStore.delete()
        configEditor.text.clear()
        status.text = "Saved profile deleted."
    }

    private fun requestVpnPermission() {
        val consentIntent = VpnService.prepare(this)
        if (consentIntent == null) {
            status.text = "VPN permission already granted. Engine connection is not implemented yet."
        } else {
            @Suppress("DEPRECATION")
            startActivityForResult(consentIntent, VPN_PERMISSION_REQUEST)
        }
    }

    private fun refreshProfileStatus() {
        val hasProfile = try {
            profileStore.read() != null
        } catch (_: Exception) {
            false
        }
        if (hasProfile) {
            status.text = "${permissionStatus()}\nA saved profile is available."
        }
    }

    private fun permissionStatus(): String =
        if (VpnService.prepare(this) == null) {
            "VPN permission granted. Engine connection is not implemented yet."
        } else {
            "VPN permission is required. No VPN tunnel is active."
        }

    private fun safeError(error: Exception): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("1 MiB") -> "Import rejected: configuration exceeds the 1 MiB limit."
            message.contains("empty", ignoreCase = true) -> "Import rejected: configuration is empty."
            else -> "Configuration could not be imported or validated. Check the JSON and sing-box format."
        }
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private companion object {
        const val VPN_PERMISSION_REQUEST = 4101
        const val CONFIG_FILE_REQUEST = 4102
        const val MAX_PROFILE_BYTES = 1024 * 1024
    }
}
