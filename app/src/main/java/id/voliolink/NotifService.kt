package id.voliolink

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

class NotifService : NotificationListenerService() {
    private val apps = mapOf(
        "com.whatsapp" to "WhatsApp", "com.whatsapp.w4b" to "WhatsApp Business",
        "org.telegram.messenger" to "Telegram", "com.google.android.apps.messaging" to "SMS")
    private val maps = "com.google.android.apps.maps"
    private val last = HashMap<String, String>()

    override fun onNotificationPosted(n: StatusBarNotification) {
        if (n.packageName == packageName) return
        val x = n.notification.extras
        val title = x.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
        val text = x.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: ""
        val sub = x.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString() ?: ""
        val j = JSONObject()
        if (n.packageName == maps) {
            if (!n.isOngoing) return
            val all = "$title $text".lowercase()
            val dir = when {
                "putar balik" in all || "u-turn" in all -> "UTURN"
                "kiri" in all || "left" in all -> "LEFT"
                "kanan" in all || "right" in all -> "RIGHT"
                else -> "STRAIGHT"
            }
            val dist = Regex("""\d+([.,]\d+)?\s?(km|m)\b""").find(all)?.value ?: ""
            j.put("type", "navigation").put("direction", dir).put("distance", dist).put("eta", sub.take(20))
        } else if (n.notification.category == Notification.CATEGORY_CALL) {
            j.put("type", "call").put("caller", title.take(40)).put("number", "")
        } else {
            if (n.packageName == "android" || n.packageName == "com.android.systemui") return
            val app = apps[n.packageName] ?: label(n.packageName)
            if (n.isOngoing || n.notification.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (text.isEmpty()) return Link.log("$app: isi notif kosong")
            j.put("type", "notification").put("app", app).put("sender", title.take(40)).put("message", text.take(150))
        }
        if (last.put(n.key, j.toString()) == j.toString()) return
        Link.log("Notif ditangkap: ${j.optString("type")} ${j.optString("app")}")
        Link.send(this, j)
    }

    private fun label(p: String) = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString().take(20)
    } catch (e: Exception) { p.substringAfterLast('.') }

    override fun onListenerConnected() = Link.log("Pembaca notifikasi aktif")

    override fun onNotificationRemoved(n: StatusBarNotification) {
        last.remove(n.key)
        if (n.packageName == maps && n.isOngoing) Link.send(this, JSONObject().put("type", "navigation_end"))
        else if (n.notification.category == Notification.CATEGORY_CALL) Link.send(this, JSONObject().put("type", "call_end"))
    }
}
