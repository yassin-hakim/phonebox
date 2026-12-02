package net.oxog.phonebox.wake

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import java.net.HttpURLConnection
import java.net.Proxy
import java.net.URL
import java.util.concurrent.Executors

class WakeActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("wake", MODE_PRIVATE)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(40, 40, 40, 40)
        }
        layout.addView(TextView(this).apply { text = "Wake your PC"; textSize = 28f })
        val address = EditText(this).apply {
            hint = "Desk phone Tailscale address"
            setSingleLine(true)
            setText(prefs.getString("address", ""))
        }
        val key = EditText(this).apply {
            hint = "Wake access key"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            setText(prefs.getString("key", ""))
        }
        val status = TextView(this).apply { textSize = 16f }
        val button = Button(this).apply { text = "Wake PC" }
        layout.addView(address)
        layout.addView(key)
        layout.addView(button)
        layout.addView(status)
        setContentView(layout)

        button.setOnClickListener {
            val ip = address.text.toString().trim()
            val secret = key.text.toString().trim()
            if (!isTailAddress(ip) || !secret.matches(Regex("[A-Za-z0-9_-]{32}"))) {
                status.text = "Enter the desk phone's Tailscale address and access key"
                return@setOnClickListener
            }
            prefs.edit().putString("address", ip).putString("key", secret).apply()
            button.isEnabled = false
            status.text = "Sending wake request…"
            worker.execute {
                val result = try {
                    val connection = URL("http://$ip:48765/wake").openConnection(Proxy.NO_PROXY) as HttpURLConnection
                    try {
                        connection.requestMethod = "POST"
                        connection.connectTimeout = 5000
                        connection.readTimeout = 5000
                        connection.instanceFollowRedirects = false
                        connection.setRequestProperty("Authorization", "Bearer $secret")
                        val code = connection.responseCode
                        val detail = (if (code < 400) connection.inputStream else connection.errorStream)
                            ?.bufferedReader()?.use { it.readText().take(160) }.orEmpty()
                        when (code) {
                            202 -> detail.ifBlank { "Wake request sent. The desk phone will retry for one minute." }
                            401 -> "Access key was rejected."
                            503 -> detail.ifBlank { "Desk phone is connected, but cannot reach the home Wi-Fi wake target." }
                            else -> "Desk phone refused the request."
                        }
                    } finally { connection.disconnect() }
                } catch (_: Exception) { "Cannot reach the desk phone. Check Tailscale on both phones." }
                runOnUiThread { status.text = result; button.isEnabled = true }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    private fun isTailAddress(text: String): Boolean {
        val parts = text.split('.')
        if (parts.size != 4 || parts.any { it.isEmpty() || it.length > 3 || !it.all(Char::isDigit) }) return false
        val bytes = parts.map { it.toIntOrNull() ?: return false }
        if (bytes.any { it > 255 }) return false
        return bytes[0] == 100 && bytes[1] in 64..127
    }
}
