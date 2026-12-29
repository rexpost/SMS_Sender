package ir.example.smsforwarder

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val SAME_SIM = "همان سیم‌کارت دریافت‌کننده"

class MainActivity : Activity(), SharedPreferences.OnSharedPreferenceChangeListener {
    private lateinit var box: LinearLayout
    private val font by lazy { Typeface.createFromAsset(assets, "sahel.ttf") }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(40, 48, 40, 48)
        }
        setContentView(ScrollView(this).apply { addView(box) })
        val need = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS, Manifest.permission.READ_PHONE_STATE)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }) requestPermissions(need.toTypedArray(), 1)
    }

    override fun onResume() {
        super.onResume()
        prefs(this).registerOnSharedPreferenceChangeListener(this)
        draw()
    }

    override fun onPause() {
        prefs(this).unregisterOnSharedPreferenceChangeListener(this)
        super.onPause()
    }

    override fun onSharedPreferenceChanged(p: SharedPreferences?, key: String?) = draw()

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) = draw()

    private fun text(s: String, size: Float = 18f, color: String = "#2B2B28") = TextView(this).apply {
        text = s; textSize = size; typeface = font; setTextColor(Color.parseColor(color)); setPadding(0, 12, 0, 12)
    }

    private fun button(s: String, color: String, action: () -> Unit) = Button(this).apply {
        text = s; textSize = 17f; typeface = font; isAllCaps = false
        setTextColor(Color.WHITE); background.setTint(Color.parseColor(color))
        setOnClickListener { action() }
    }

    private fun draw() {
        val all = rules(this) // پیش از پاک کردن صفحه، چون انتقال تنظیم قدیمی صفحه را دوباره می‌کشد
        box.removeAllViews()
        box.addView(text("SMS Sender", 24f))
        if (listOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS)
                .any { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED })
            box.addView(text("دسترسی پیامک داده نشده؛ از تنظیمات گوشی آن را فعال کنید.", 17f, "#B3261E"))
        if (checkSelfPermission(Manifest.permission.READ_PHONE_STATE) != PackageManager.PERMISSION_GRANTED)
            box.addView(text("برای انتخاب سیم‌کارت، دسترسی «تلفن» را از تنظیمات گوشی فعال کنید.", 17f, "#B3261E"))
        box.addView(button("➕ افزودن فوروارد", "#2F6B45") { edit() })

        all.forEachIndexed { i, r ->
            val on = r.getBoolean("on")
            box.addView(text("از: ${r.getString("source")}\nبه: ${r.getString("target")}\nارسال با: ${r.optString("simName", SAME_SIM)}"))
            box.addView(button("تغییر سیم‌کارت", "#4A5568") {
                chooseSim(r) { store(this, "rules", all) }
            })
            box.addView(text(if (on) "● فعال" else "○ غیرفعال", 18f, if (on) "#2F6B45" else "#B3261E"))
            box.addView(button(if (on) "غیرفعال کن" else "فعال کن", if (on) "#8A6D3B" else "#2F6B45") {
                r.put("on", !on); store(this, "rules", all)
            })
            box.addView(button("حذف", "#B3261E") {
                AlertDialog.Builder(this).setMessage("این فوروارد حذف شود؟")
                    .setPositiveButton("حذف") { _, _ -> all.removeAt(i); store(this, "rules", all) }
                    .setNegativeButton("انصراف", null).show()
            })
        }

        box.addView(text("گزارش", 22f))
        val log = list(this, "log")
        if (log.isEmpty()) box.addView(text("هنوز پیامی فوروارد نشده است.", 17f, "#6B6B66"))
        val time = SimpleDateFormat("yyyy/MM/dd  HH:mm", Locale.US)
        log.forEach {
            val status = it.getString("status")
            box.addView(text("${time.format(Date(it.getLong("id")))}\n${it.getString("from")} ← به ${it.getString("to")}\n$status",
                16f, if (status.startsWith("ناموفق")) "#B3261E" else "#2B2B28"))
        }
    }

    private fun chooseSim(rule: JSONObject, done: () -> Unit) {
        val cards = sims(this)
        val names = listOf(SAME_SIM) + cards.map { simLabel(it) }
        AlertDialog.Builder(this).setTitle("ارسال با کدام سیم‌کارت؟")
            .setItems(names.toTypedArray()) { _, i ->
                rule.put("sim", if (i == 0) -1 else cards[i - 1].subscriptionId).put("simName", names[i])
                done()
            }.show()
    }

    private fun edit() {
        val source = EditText(this).apply { hint = "شماره یا نام فرستنده"; typeface = font; textSize = 18f }
        val target = EditText(this).apply { hint = "شماره گیرنده"; typeface = font; textSize = 18f; inputType = InputType.TYPE_CLASS_PHONE }
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(48, 24, 48, 0); addView(source); addView(target)
        }
        AlertDialog.Builder(this).setView(form).setNegativeButton("انصراف", null)
            .setPositiveButton("ذخیره") { _, _ ->
                val s = latin(source.text.toString())
                val t = latin(target.text.toString()).replace(" ", "")
                if (s.isEmpty() || !Regex("(09\\d{9}|\\+\\d{8,15})").matches(t))
                    Toast.makeText(this, "گیرنده باید مثل 09123456789 یا با + شروع شود", Toast.LENGTH_LONG).show()
                else {
                    val rule = JSONObject().put("source", s).put("target", t).put("on", true)
                    chooseSim(rule) { store(this, "rules", rules(this) + rule) }
                }
            }.show()
    }
}
