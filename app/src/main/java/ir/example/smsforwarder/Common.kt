package ir.example.smsforwarder

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SubscriptionInfo
import android.telephony.SubscriptionManager
import org.json.JSONArray
import org.json.JSONObject

fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

/** همه‌ی ارقام را انگلیسی می‌کند. */
fun latin(s: String) = s.trim().map { if (it.isDigit()) Character.digit(it, 10).toString() else it.toString() }.joinToString("")

fun normalize(s: String): String {
    val t = latin(s)
    return if (t.any { it.isLetter() }) t.lowercase() else t.filter { it.isDigit() }.takeLast(10)
}

fun list(c: Context, key: String): MutableList<JSONObject> {
    val a = JSONArray(prefs(c).getString(key, "[]"))
    return MutableList(a.length()) { a.getJSONObject(it) }
}

fun store(c: Context, key: String, items: List<JSONObject>) =
    prefs(c).edit().putString(key, JSONArray(items).toString()).apply()

/** قوانین؛ تنظیم نسخه‌ی قبلی هم منتقل می‌شود. */
fun rules(c: Context): MutableList<JSONObject> {
    val p = prefs(c)
    if (!p.contains("rules") && p.contains("source")) {
        store(c, "rules", listOf(JSONObject().put("source", latin(p.getString("source", "")!!))
            .put("target", latin(p.getString("target", "")!!)).put("on", p.getBoolean("on", false))))
    }
    return list(c, "rules")
}

/** سیم‌کارت‌های فعال؛ بدون دسترسی، لیست خالی. */
@SuppressLint("MissingPermission")
fun sims(c: Context): List<SubscriptionInfo> = try {
    c.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList ?: emptyList()
} catch (e: SecurityException) {
    emptyList()
}

fun simLabel(s: SubscriptionInfo) = "سیم‌کارت ${s.simSlotIndex + 1} (${s.displayName})"

fun notify(c: Context, id: Int, text: String, error: Boolean = false) {
    val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val channel = if (error) "err" else "fw"
    val builder = if (Build.VERSION.SDK_INT >= 26) {
        nm.createNotificationChannel(NotificationChannel(channel, if (error) "خطای ارسال" else "فوروارد",
            if (error) NotificationManager.IMPORTANCE_HIGH else NotificationManager.IMPORTANCE_LOW))
        Notification.Builder(c, channel)
    } else {
        @Suppress("DEPRECATION") Notification.Builder(c).setPriority(if (error) Notification.PRIORITY_HIGH else Notification.PRIORITY_LOW)
    }
    val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    nm.notify(id, builder.setSmallIcon(android.R.drawable.sym_action_email)
        .setContentTitle(if (error) "فوروارد نشد" else "فوروارد پیامک").setContentText(text)
        .setStyle(Notification.BigTextStyle().bigText(text)).setContentIntent(open).build())
}
