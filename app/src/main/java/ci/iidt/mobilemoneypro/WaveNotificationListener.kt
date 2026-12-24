package ci.iidt.mobilemoneypro

import android.content.Intent
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class WaveNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!sbn.packageName.contains("wave", ignoreCase = true)) return
        val extras = sbn.notification.extras
        val title = extras.getString("android.title") ?: ""
        val text = extras.getCharSequence("android.text")?.toString() ?: ""
        val full = "$title $text"
        val amt = Regex("""(\d[\d\s.,]*)\s*(?:F|FCFA|XOF)""", RegexOption.IGNORE_CASE)
            .find(full)?.groupValues?.get(1)?.replace(Regex("""[^\d]"""), "") ?: ""
        if (amt.isNotEmpty()) {
            sendBroadcast(Intent("ci.iidt.mobilemoneypro.NEW_TX").apply {
                putExtra("operator", "Wave")
                putExtra("amount", amt)
                putExtra("raw", full)
            })
        }
    }
}
