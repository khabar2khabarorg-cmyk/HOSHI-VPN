package org.hoshi.vpn

import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Minimal permission onboarding. Granting Android VPN consent does not start
 * a tunnel; the sing-box service adapter is a separate, not-yet-completed step.
 */
class MainActivity : Activity() {

    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val title = TextView(this).apply {
            text = "HOSHI VPN"
            textSize = 28f
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            text = permissionStatus()
            textSize = 16f
            gravity = Gravity.CENTER
        }

        val permissionButton = Button(this).apply {
            text = "Grant VPN permission"
            setOnClickListener { requestVpnPermission() }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(32, 32, 32, 32)
            addView(title, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ))
            addView(status, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 })
            addView(permissionButton, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 24 })
        }

        setContentView(layout)
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) {
            status.text = permissionStatus()
        }
    }

    @Deprecated("Deprecated in Android API; retained for minSdk 24 compatibility.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == VPN_PERMISSION_REQUEST) {
            status.text = if (resultCode == RESULT_OK) {
                "VPN permission granted. No VPN tunnel is active yet."
            } else {
                "VPN permission was not granted. No VPN tunnel is active."
            }
        }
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

    private fun permissionStatus(): String =
        if (VpnService.prepare(this) == null) {
            "VPN permission granted. Engine connection is not implemented yet."
        } else {
            "VPN permission is required. No VPN tunnel is active."
        }

    private companion object {
        const val VPN_PERMISSION_REQUEST = 4101
    }
}
