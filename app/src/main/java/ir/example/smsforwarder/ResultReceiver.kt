package ir.example.smsforwarder

import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.SmsManager
import android.telephony.SmsMessage

class ResultReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, intent: Intent) {
        val uri = intent.data ?: return
        val id = uri.pathSegments[0].toLong()
        if (uri.host == "delivered") {
            val pdu = intent.getByteArrayExtra("pdu") ?: return
            @Suppress("DEPRECATION")
            val report = SmsMessage.createFromPdu(pdu) ?: return
            if (report.status == 0) finish(c, id, "تحویل گیرنده شد", false)
            return
        }
        if (resultCode == Activity.RESULT_OK) {
            val item = list(c, "log").firstOrNull { it.getLong("id") == id } ?: return
            if (item.getString("status") == "در حال ارسال…") finish(c, id, "ارسال شد (تحویل تایید نشده)", false)
            return
        }
        val reason = when (resultCode) {
            SmsManager.RESULT_ERROR_NO_SERVICE -> "آنتن ندارید"
            SmsManager.RESULT_ERROR_RADIO_OFF -> "حالت پرواز روشن است"
            SmsManager.RESULT_ERROR_LIMIT_EXCEEDED -> "سقف ارسال پیامک گوشی پر شده"
            SmsManager.RESULT_ERROR_GENERIC_FAILURE -> "اپراتور نپذیرفت (شارژ، شماره گیرنده یا سیم‌کارت را بررسی کنید)"
            else -> "خطای $resultCode"
        }
        finish(c, id, "ناموفق: $reason", true)
    }
}
