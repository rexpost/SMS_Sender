package ir.example.smsforwarder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build

fun prefs(c: Context) = c.getSharedPreferences("cfg", Context.MODE_PRIVATE)

/** ارقام فارسی و عربی را انگلیسی می‌کند و ۱۰ رقم آخر را مقایسه می‌کند؛ نام فرستنده (مثل بانک) هم پشتیبانی می‌شود. */
fun normalize(s: String): String {
    val latin = s.trim().map { if (it.isDigit()) Character.digit(it, 10).toString() else it.toString() }.joinToString("")
    return if (latin.any { it.isLetter() }) latin.lowercase()
    else latin.filter { it.isDigit() }.takeLast(10)
}

fun notify(c: Context, id: Int, text: String, ongoing: Boolean = false) {
    val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    val builder = if (Build.VERSION.SDK_INT >= 26) {
        nm.createNotificationChannel(NotificationChannel("fw", "فوروارد", NotificationManager.IMPORTANCE_LOW))
        Notification.Builder(c, "fw")
    } else {
        @Suppress("DEPRECATION") Notification.Builder(c)
    }
    val open = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
    nm.notify(id, builder.setSmallIcon(android.R.drawable.sym_action_email)
        .setContentTitle("فوروارد پیامک").setContentText(text)
        .setContentIntent(open).setOngoing(ongoing).build())
}
