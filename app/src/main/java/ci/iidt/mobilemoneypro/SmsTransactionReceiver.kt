package ci.iidt.mobilemoneypro

import android.content.*
import android.provider.Telephony

class SmsTransactionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        for (sms in Telephony.Sms.Intents.getMessagesFromIntent(intent)) {
            val txt = "${sms.originatingAddress} ${sms.messageBody}"
            val op = when {
                txt.contains("Orange", true) -> "Orange Money"
                txt.contains("MTN", true) || txt.contains("MoMo", true) -> "MTN MoMo"
                txt.contains("Moov", true) || txt.contains("Flooz", true) -> "Moov Money"
                txt.contains("Wave", true) -> "Wave"
                else -> null
            } ?: continue
            val amt = Regex("""(\d[\d\s.,]*)\s*(?:F|FCFA|XOF)""", RegexOption.IGNORE_CASE)
                .find(sms.messageBody ?: "")?.groupValues?.get(1)?.replace(Regex("""[^\d]"""), "") ?: ""
            if (amt.isNotEmpty()) {
                context.sendBroadcast(Intent("ci.iidt.mobilemoneypro.NEW_TX").apply {
                    putExtra("operator", op)
                    putExtra("amount", amt)
                    putExtra("raw", sms.messageBody ?: "")
                })
            }
        }
    }
}
