package ir.example.smsforwarder

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Telephony
import android.telephony.SmsManager
import org.json.JSONObject

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        val sender = parts.firstOrNull()?.originatingAddress ?: return
        val from = normalize(sender)
        val body = parts.joinToString("") { it.messageBody ?: "" }
        val sub = intent.getIntExtra("subscription", -1)
        rules(context).filter {
            it.optBoolean("on") && normalize(it.getString("source")) == from && normalize(it.getString("target")) != from
        }.distinctBy { it.getString("target") to it.optInt("sim", -1) }.forEachIndexed { i, rule ->
            val chosen = rule.optInt("sim", -1)
            send(context, System.currentTimeMillis() + i, sender, rule.getString("target"), "از $sender:\n$body",
                if (chosen >= 0) chosen else sub, chosen)
        }
    }

    private fun send(c: Context, id: Long, sender: String, target: String, text: String, sub: Int, chosen: Int) {
        val log = list(c, "log")
        log.add(0, JSONObject().put("id", id).put("from", sender).put("to", target).put("status", "در حال ارسال…"))
        store(c, "log", log.take(100))
        try {
            // اگر سیم‌کارت انتخابی در گوشی نباشد، با سیم‌کارت دیگری ارسال نمی‌شود
            val cards = sims(c)
            check(chosen < 0 || cards.isEmpty() || cards.any { it.subscriptionId == chosen }) { "سیم‌کارت انتخاب‌شده در گوشی نیست" }
            @Suppress("DEPRECATION")
            val sms: SmsManager = if (Build.VERSION.SDK_INT >= 31) {
                val m = c.getSystemService(SmsManager::class.java)
                if (sub >= 0) m.createForSubscriptionId(sub) else m
            } else if (sub >= 0) SmsManager.getSmsManagerForSubscriptionId(sub)
            else SmsManager.getDefault()
            val pieces = sms.divideMessage(text)
            fun callbacks(kind: String) = ArrayList(pieces.indices.map { n ->
                val i = Intent(c, ResultReceiver::class.java).setData(Uri.parse("fw://$kind/$id/$n"))
                val flags = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                PendingIntent.getBroadcast(c, 0, i, flags)
            })
            sms.sendMultipartTextMessage(target, null, pieces, callbacks("sent"), callbacks("delivered"))
        } catch (e: Exception) {
            finish(c, id, "ناموفق: ${e.message}", true)
        }
    }
}

fun finish(c: Context, id: Long, status: String, error: Boolean) {
    val log = list(c, "log")
    val item = log.firstOrNull { it.getLong("id") == id } ?: return
    // خطای یک تکه از پیام نباید با موفقیت تکه‌های دیگر پاک شود
    if (item.getString("status").startsWith("ناموفق")) return
    item.put("status", status)
    store(c, "log", log)
    if (error) notify(c, id.toInt(), "از ${item.getString("from")} به ${item.getString("to")}\n$status", true)
}
