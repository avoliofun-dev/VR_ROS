package id.voliolink

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONObject
import java.util.Locale

class MainActivity : ComponentActivity() {
    private lateinit var tts: TextToSpeech

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts.language = Locale("id", "ID") }
        if (Build.VERSION.SDK_INT >= 31) requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 1)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { App() } }
    }

    override fun onDestroy() { tts.shutdown(); super.onDestroy() }

    private fun notifOn() = Settings.Secure.getString(contentResolver, "enabled_notification_listeners")?.contains(packageName) == true

    override fun onResume() {
        super.onResume()
        if (notifOn()) NotificationListenerService.requestRebind(ComponentName(this, NotifService::class.java))
    }

    private fun cmd(c: String) { Link.log("Kirim: $c"); Link.command(this, c) }
    private fun json(vararg kv: Pair<String, Any>) = Link.send(this, JSONObject(mapOf(*kv)))

    @Suppress("MissingPermission", "DEPRECATION")
    private fun robots() = try { BluetoothAdapter.getDefaultAdapter()?.bondedDevices?.toList().orEmpty() }
        catch (e: SecurityException) { Link.log("Izinkan 'Perangkat di sekitar'"); emptyList() }

    @Composable
    private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) =
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium); content()
            }
        }

    @Composable
    private fun Grid(vararg items: Pair<String, () -> Unit>) = items.toList().chunked(2).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { FilledTonalButton(it.second, Modifier.weight(1f)) { Text(it.first) } }
            if (row.size == 1) Spacer(Modifier.weight(1f))
        }
    }

    @Composable
    private fun Commands(vararg c: Pair<String, String>) =
        Grid(*c.map { (label, command) -> label to { cmd(command) } }.toTypedArray())

    @Composable
    private fun App() {
        var tab by remember { mutableStateOf(0) }
        var tick by remember { mutableStateOf(0) }
        LaunchedEffect(Unit) { while (true) { delay(500); tick++ } }
        val online = remember(tick) { Link.connected }
        val access = remember(tick) { notifOn() }
        val logs = remember(tick) { Link.logs() }
        var picker by remember { mutableStateOf(false) }
        var input by remember { mutableStateOf("") }
        var answer by remember { mutableStateOf("Halo! Ajak aku ngobrol.") }
        val brain = remember { Brain(this) }
        val tabs = listOf("🏠" to "Beranda", "🤸" to "Gerak", "🙂" to "Wajah", "📍" to "GPS", "⋯" to "Lainnya")

        Scaffold(bottomBar = {
            Column {
                Button({ cmd("estop") }, Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    colors = ButtonDefaults.buttonColors(Color(0xFFC62828), Color.White)) { Text("E-STOP DARURAT") }
                NavigationBar {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(tab == i, { tab = i }, { Text(t.first) }, label = { Text(t.second) })
                    }
                }
            }
        }) { pad ->
            key(tab) {
                Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("VOLIOFUN  •  " + if (online) "Tersambung" else "Terputus",
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (online) Color(0xFF66BB6A) else Color(0xFFFFCA28))
                    when (tab) {
                        0 -> {
                            Section("Koneksi Robot") { Grid("Pilih robot" to { picker = true }, "Layar wajah" to { json("type" to "home") }) }
                            Section("Notifikasi HP") {
                                Text(if (access) "Akses notifikasi: AKTIF" else "Akses notifikasi: BELUM AKTIF")
                                Grid("Atur akses" to { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                                    "Tes WA" to { json("type" to "notification", "app" to "WhatsApp", "sender" to "Tes", "message" to "Halo robot") })
                            }
                            Section("Ngobrol") {
                                Text(answer)
                                OutlinedTextField(input, { input = it }, Modifier.fillMaxWidth(), label = { Text("Pesan") })
                                Button({
                                    if (input.isNotBlank()) {
                                        val (reply, face) = brain.reply(input)
                                        answer = reply; input = ""
                                        cmd("say $reply"); cmd(face)
                                        tts.speak(reply, TextToSpeech.QUEUE_FLUSH, null, "r")
                                    }
                                }) { Text("Kirim") }
                            }
                        }
                        1 -> {
                            Section("Test Gerakan") { Commands("Melambai" to "do wave", "Mengangguk" to "do nod",
                                "Menggeleng" to "do shake", "Menyapu" to "do sweep", "Mengintip" to "do peek",
                                "Menunduk" to "do droop", "Berpikir" to "do think") }
                            Section("Servo") { Commands("Servo ON" to "servoon", "Servo OFF" to "servooff",
                                "Tengah" to "servo center", "Mode AI" to "mode ai", "Mode Manual" to "mode manual") }
                        }
                        2 -> {
                            Section("Ekspresi") { Commands("😐 Normal" to "normal", "🤔 Mikir" to "mikir", "😔 Maaf" to "maaf",
                                "😉 Kedip" to "kedip", "😪 Ngantuk" to "ngantuk", "😄 Senang" to "senang",
                                "😲 Kaget" to "kaget", "😴 Tidur" to "tidur", "🥰 Makasih" to "makasih", "😠 Marah" to "marah") }
                            Section("Arah Mata") { Commands("Kiri" to "lookleft", "Kanan" to "lookright", "Tengah" to "center", "Otomatis" to "idle") }
                        }
                        3 -> {
                            Section("GPS") { Commands("Status GPS" to "gps", "Layar GPS" to "page gps", "Daftar lokasi" to "gpslist",
                                "Kunci area 50 m" to "gpslock 50", "Buka kunci" to "gpsunlock", "Stop navigasi" to "gotostop") }
                            Section("Tes Navigasi") { Grid(
                                "Belok kiri" to { json("type" to "navigation", "direction" to "LEFT", "distance" to "200 m", "eta" to "5 mnt") },
                                "Akhiri" to { json("type" to "navigation_end") }) }
                        }
                        else -> {
                            Section("Suara") { Commands("Suara ON" to "sound on", "Suara OFF" to "sound off",
                                "Baca notif ON" to "notif on", "Baca notif OFF" to "notif off", "Beep" to "beep", "Talk" to "talk") }
                            Section("Info & Layar") { Commands("Status" to "status", "Kesehatan" to "health", "Jam & Sholat" to "time",
                                "Identitas" to "identity", "Sensor IMU" to "imustatus", "Layar jam" to "page clock") }
                        }
                    }
                    Section("Log") { logs.take(12).forEach { Text(it, style = MaterialTheme.typography.bodySmall) } }
                }
            }
        }
        if (picker) AlertDialog(onDismissRequest = { picker = false },
            confirmButton = { TextButton({ picker = false }) { Text("Tutup") } },
            title = { Text("Pilih Robot") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    robots().forEach { d ->
                        @Suppress("MissingPermission") val name = d.name ?: d.address
                        TextButton({ Link.connect(this@MainActivity, d.address); picker = false }) { Text(name) }
                    }
                }
            })
    }
}
