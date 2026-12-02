package net.oxog.phonebox.deskpanel

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.util.Base64
import java.io.BufferedReader
import java.io.IOException
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.Executors

/** Accepts one authenticated wake command on the phone's Tailscale address. */
class WakeRelayService : Service() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var link: AgentLink
    @Volatile private var running = true

    override fun onCreate() {
        super.onCreate()
        link = AgentLink(this)
        if (Build.VERSION.SDK_INT >= 26) {
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(
                NotificationChannel("phonebox-wake", "PhoneBox wake relay", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "phonebox-wake") else Notification.Builder(this)
        startForeground(48, notification.setSmallIcon(android.R.drawable.ic_lock_power_off)
            .setContentTitle("PhoneBox wake relay").setContentText("Ready for your other phone").build())
        worker.execute { listen() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        running = false
        worker.shutdownNow()
        link.close()
        super.onDestroy()
    }

    private fun listen() {
        while (running) {
            try {
                val address = tailscaleAddress()
                if (address == null) { Thread.sleep(5000); continue }
                ServerSocket(PORT, 4, address).use { server ->
                    server.soTimeout = 5000
                    while (running && tailscaleAddress() == address) {
                        try { server.accept().use { handle(it) } }
                        catch (_: java.net.SocketTimeoutException) { }
                        catch (_: java.io.IOException) { }
                    }
                }
            } catch (_: Exception) {
                try { Thread.sleep(5000) } catch (_: InterruptedException) { return }
            }
        }
    }

    private fun handle(socket: Socket) {
        socket.soTimeout = 3000
        val reader = socket.getInputStream().bufferedReader()
        val request = reader.readLimitedLine(64)
        var authorization = ""
        for (i in 0 until 32) {
            val header = reader.readLimitedLine(256) ?: break
            if (header.isEmpty()) break
            if (header.startsWith("Authorization: ", true)) authorization = header.substringAfter(':').trim()
        }
        val expected = getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("token", "").orEmpty()
        val valid = expected.isNotEmpty() && MessageDigest.isEqual(
            authorization.toByteArray(), "Bearer $expected".toByteArray())
        val (status, detail) = when {
            !valid -> "401 Unauthorized" to "Access key rejected"
            request != "POST /wake HTTP/1.1" -> "404 Not Found" to "Unknown request"
            !link.canWake() -> "503 Service Unavailable" to "No paired PC MAC on this Wi-Fi network"
            link.wakeCurrent() > 0 -> "202 Accepted" to "Wake packets sent on home Wi-Fi; retrying for one minute"
            else -> "503 Service Unavailable" to "Wi-Fi socket sent no wake packets"
        }
        val body = detail.toByteArray(Charsets.UTF_8)
        socket.getOutputStream().write(("HTTP/1.1 $status\r\nContent-Type: text/plain; charset=utf-8\r\n" +
            "Content-Length: ${body.size}\r\nConnection: close\r\n\r\n").toByteArray(Charsets.UTF_8) + body)
    }

    private fun BufferedReader.readLimitedLine(limit: Int): String? {
        val line = StringBuilder()
        while (true) {
            val next = read()
            if (next < 0) return if (line.isEmpty()) null else line.toString()
            if (next == '\n'.code) return line.toString().trimEnd('\r')
            if (line.length >= limit) throw IOException("Wake request line too long")
            line.append(next.toChar())
        }
    }

    companion object {
        const val PORT = 48765
        private const val PREFS = "wake_relay"

        fun token(context: Context): String {
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            prefs.getString("token", null)?.let { return it }
            val bytes = ByteArray(24).also { SecureRandom().nextBytes(it) }
            return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
                .also { prefs.edit().putString("token", it).apply() }
        }

        fun start(context: Context) {
            if (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("token", null) == null) return
            val intent = Intent(context, WakeRelayService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent) else context.startService(intent)
        }

        fun tailscaleAddress(): Inet4Address? = try {
            NetworkInterface.getNetworkInterfaces().toList()
                .filter { it.isUp && it.name.startsWith("tun") }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .firstOrNull { address ->
                    val bytes = address.address
                    bytes[0].toInt() and 255 == 100 && bytes[1].toInt() and 192 == 64
                }
        } catch (_: Exception) { null }
    }
}
