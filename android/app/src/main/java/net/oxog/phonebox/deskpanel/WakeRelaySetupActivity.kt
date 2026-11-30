package net.oxog.phonebox.deskpanel

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/** One-time setup on the desk phone. The key never leaves this screen until the owner enters it on the other phone. */
class WakeRelaySetupActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(36, 36, 36, 36)
        }
        val address = WakeRelayService.tailscaleAddress()?.hostAddress ?: "Connect Tailscale first"
        val details = TextView(this).apply {
            textSize = 18f
            text = "Desk phone Tailscale address\n$address\n\nWake access key\n${WakeRelayService.token(this@WakeRelaySetupActivity)}"
            setTextIsSelectable(true)
        }
        layout.addView(details)
        layout.addView(Button(this).apply {
            text = "Start wake relay"
            setOnClickListener {
                WakeRelayService.start(this@WakeRelaySetupActivity)
                details.append("\n\nWake relay started")
            }
        })
        setContentView(layout)
    }
}
