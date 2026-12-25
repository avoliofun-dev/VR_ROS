package id.voliolink

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothSocket
import android.content.Context
import org.json.JSONObject
import java.util.UUID
import java.util.concurrent.Executors
import kotlin.concurrent.thread

object Link {
    private val SPP = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val io = Executors.newSingleThreadExecutor()
    @Volatile private var socket: BluetoothSocket? = null
    private val history = ArrayList<String>()
    val connected get() = socket != null

    @Synchronized fun log(s: String) { history.add(s); if (history.size > 60) history.removeAt(0) }
    @Synchronized fun logs(): List<String> = history.asReversed().toList()
    private fun prefs(c: Context) = c.getSharedPreferences("link", 0)

    fun connect(c: Context, address: String) {
        prefs(c).edit().putString("addr", address).apply()
        io.execute { close(); open(c) }
    }

    @Suppress("MissingPermission", "DEPRECATION")
    private fun open(c: Context): Boolean {
        if (socket != null) return true
        val addr = prefs(c).getString("addr", null) ?: return false
        return try {
            val s = BluetoothAdapter.getDefaultAdapter().getRemoteDevice(addr)
                .createRfcommSocketToServiceRecord(SPP)
            try { s.connect() } catch (e: Exception) { s.close(); throw e }
            socket = s
            log("Terhubung")
            thread {
                try { s.inputStream.bufferedReader().forEachLine { log("Robot: $it") } } catch (_: Exception) {}
                if (socket === s) { close(); log("Terputus") }
            }
            write(JSONObject().put("type", "time").put("epoch", System.currentTimeMillis() / 1000))
            true
        } catch (e: Exception) { log("Gagal konek: ${e.message}"); false }
    }

    private fun write(j: JSONObject) {
        try { socket?.outputStream?.write((j.toString() + "\n").toByteArray()) }
        catch (e: Exception) { log("Gagal kirim: ${e.message}"); close() }
    }

    private fun close() { try { socket?.close() } catch (_: Exception) {}; socket = null }

    // Menyambung ulang otomatis bila perlu
    fun send(c: Context, j: JSONObject) { val app = c.applicationContext; io.execute { if (open(app)) write(j) } }
    fun command(c: Context, text: String) = send(c, JSONObject().put("type", "command").put("text", text))
}
