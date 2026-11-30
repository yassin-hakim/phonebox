package net.oxog.phonebox.wake

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** ADB shell provisions the other phone locally while both phones are plugged into the PC. */
class WakeProvisionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val address = intent.getStringExtra("address") ?: return
        val token = intent.getStringExtra("token") ?: return
        val parts = address.split('.').map { it.toIntOrNull() ?: return }
        if (parts.size != 4 || parts.any { it !in 0..255 } || parts[0] != 100 || parts[1] !in 64..127) return
        if (!token.matches(Regex("[A-Za-z0-9_-]{32}"))) return
        context.getSharedPreferences("wake", Context.MODE_PRIVATE).edit()
            .putString("address", address).putString("key", token).apply()
    }
}
