package ir.example.smsforwarder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val p = prefs(context)
        if (!p.getBoolean("on", false)) return
        val source = normalize(p.getString("source", "")!!)
        val target = p.getString("target", "")!!
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        val from = normalize(sender)
        // جلوگیری از حلقه‌ی بی‌نهایت
        if (source.isEmpty() || from != source || from == normalize(target)) return
        val body = parts.joinToString("") { it.messageBody ?: "" }

        try {
            val sub = intent.getIntExtra("subscription", -1)
            @Suppress("DEPRECATION")
            val sms: SmsManager = if (Build.VERSION.SDK_INT >= 31) {
                val m = context.getSystemService(SmsManager::class.java)
                if (sub >= 0) m.createForSubscriptionId(sub) else m
            } else if (sub >= 0) SmsManager.getSmsManagerForSubscriptionId(sub)
            else SmsManager.getDefault()
            sms.sendMultipartTextMessage(target, null, sms.divideMessage("از $sender:\n$body"), null, null)
            notify(context, 2, "پیام $sender برای $target ارسال شد")
        } catch (e: Exception) {
            notify(context, 2, "ارسال ناموفق: ${e.message}")
        }
    }
}
