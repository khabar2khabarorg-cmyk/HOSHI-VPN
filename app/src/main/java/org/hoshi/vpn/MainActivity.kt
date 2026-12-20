package org.hoshi.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Minimal profile management and VPN connection controls.
 * A profile must be validated and saved before the service can connect.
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
        val connectButton = Button(this).apply {
            text = "اتصال به VPN"
            setOnClickListener { requestVpnPermissionAndConnect() }
        }
        val disconnectButton = Button(this).apply {
            text = "قطع اتصال"
            setOnClickListener { sendVpnServiceAction(HoshiVpnService.ACTION_DISCONNECT) }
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
            addView(connectButton, matchWrap().apply { topMargin = 12 })
            addView(disconnectButton, matchWrap().apply { topMargin = 4 })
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
                if (VpnService.prepare(this) == null) {
                    status.text = "مجوز VPN صادر شد؛ در حال شروع اتصال…"
                    startVpnService()
                } else {
                    status.text = "مجوز VPN صادر نشد."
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
                val output = java.io.ByteArrayOutputStream()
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
            status.text = "فایل وارد شد؛ برای استفاده ابتدا اعتبارسنجی و ذخیره کن."
        } catch (error: Exception) {
            status.text = safeError(error)
        }
    }

    private fun saveProfile() {
        try {
            profileStore.save(configEditor.text.toString())
            status.text = "پروفایل معتبر است و به‌صورت خصوصی ذخیره شد. هنوز متصل نیستی."
        } catch (error: Exception) {
            status.text = safeError(error)
        }
    }

    private fun loadProfile() {
        try {
            val config = profileStore.read()
            if (config == null) {
                status.text = "پروفایل ذخیره‌شده‌ای پیدا نشد."
            } else {
                configEditor.setText(config)
                status.text = "پروفایل بارگذاری شد. برای اتصال دکمه اتصال را بزن."
            }
        } catch (error: Exception) {
            status.text = safeError(error)
        }
    }

    private fun deleteProfile() {
        profileStore.delete()
        configEditor.text.clear()
        status.text = "پروفایل ذخیره‌شده حذف شد."
    }

    private fun requestVpnPermissionAndConnect() {
        if (!(application as HoshiApplication).isLibboxInitialized) {
            status.text = "موتور VPN در این اجرا آماده نشده است؛ برنامه را ببند و دوباره باز کن."
            return
        }
        try {
            check(profileStore.read() != null) {
                "ابتدا یک پروفایل معتبر وارد و ذخیره کن."
            }
        } catch (error: Exception) {
            status.text = error.message ?: "پروفایل قابل استفاده نیست."
            return
        }

        val consentIntent = VpnService.prepare(this)
        if (consentIntent == null) {
            startVpnService()
        } else {
            @Suppress("DEPRECATION")
            startActivityForResult(consentIntent, VPN_PERMISSION_REQUEST)
        }
    }

    private fun startVpnService() {
        val intent = Intent(this, HoshiVpnService::class.java).apply {
            action = HoshiVpnService.ACTION_CONNECT
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(intent)
            } else {
                startService(intent)
            }
            status.text = "درخواست اتصال ارسال شد؛ وضعیت را از اعلان HOSHI VPN دنبال کن."
        } catch (error: Exception) {
            status.text = "شروع سرویس VPN ناموفق بود. دوباره تلاش کن."
        }
    }

    private fun sendVpnServiceAction(action: String) {
        val intent = Intent(this, HoshiVpnService::class.java).apply { this.action = action }
        try {
            startService(intent)
            status.text = if (action == HoshiVpnService.ACTION_DISCONNECT) {
                "درخواست قطع اتصال ارسال شد."
            } else {
                status.text
            }
        } catch (_: Exception) {
            status.text = "ارسال درخواست به سرویس ناموفق بود."
        }
    }

    private fun refreshProfileStatus() {
        val hasProfile = try {
            profileStore.read() != null
        } catch (_: Exception) {
            false
        }
        status.text = buildString {
            if (!(application as HoshiApplication).isLibboxInitialized) {
                append("موتور sing-box آماده نشد؛ اتصال در دسترس نیست.\n")
            }
            append(permissionStatus())
            if (hasProfile) append("\nپروفایل ذخیره‌شده آماده است.")
            else append("\nابتدا یک پروفایل معتبر وارد کن.")
        }
    }

    private fun permissionStatus(): String =
        if (VpnService.prepare(this) == null) {
            "مجوز VPN صادر شده است."
        } else {
            "برای اتصال، مجوز VPN لازم است."
        }

    private fun safeError(error: Exception): String {
        val message = error.message.orEmpty()
        return when {
            message.contains("1 MiB") -> "ورود ناموفق: حجم تنظیمات بیشتر از ۱ مگابایت است."
            message.contains("empty", ignoreCase = true) -> "ورود ناموفق: فایل تنظیمات خالی است."
            else -> "تنظیمات معتبر نیست؛ قالب JSON و سازگاری sing-box را بررسی کن."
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
