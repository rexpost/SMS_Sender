package ir.example.smsforwarder

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.os.Build
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.*

class MainActivity : Activity() {
    private lateinit var source: EditText
    private lateinit var target: EditText
    private lateinit var toggle: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val p = prefs(this)
        fun field(h: String, key: String) = EditText(this).apply {
            hint = h; setText(p.getString(key, "")); inputType = InputType.TYPE_CLASS_TEXT
        }
        source = field("شماره یا نام فرستنده", "source")
        target = field("شماره گیرنده (مثلا 09123456789)", "target")
        toggle = Switch(this).apply { text = "فوروارد خودکار"; isChecked = p.getBoolean("on", false) }
        toggle.setOnCheckedChangeListener { _, on -> if (on) enable() else disable() }
        val font = Typeface.createFromAsset(assets, "sahel.ttf")
        val ink = Color.parseColor("#2B2B28")
        val title = TextView(this).apply { text = "فوروارد پیامک"; setPadding(0, 0, 0, 40) }
        listOf<TextView>(title, source, target, toggle).forEach {
            it.typeface = font; it.textSize = 17f; it.setTextColor(ink)
        }
        title.textSize = 22f
        listOf(source, target).forEach { it.setPadding(12, 32, 12, 32) }
        toggle.setPadding(12, 48, 12, 24)
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            setPadding(48, 96, 48, 48)
            addView(title); addView(source); addView(target); addView(toggle)
        })
    }

    private fun granted(perm: String) = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun enable() {
        if (normalize(source.text.toString()).isEmpty() || normalize(target.text.toString()).length < 10) {
            fail("هر دو شماره را درست وارد کنید"); return
        }
        val need = mutableListOf(Manifest.permission.RECEIVE_SMS, Manifest.permission.SEND_SMS)
        if (Build.VERSION.SDK_INT >= 33) need.add(Manifest.permission.POST_NOTIFICATIONS)
        if (need.any { !granted(it) }) { requestPermissions(need.toTypedArray(), 1); return }
        save(true)
    }

    private fun save(on: Boolean) {
        prefs(this).edit().putString("source", source.text.toString().trim())
            .putString("target", target.text.toString().trim()).putBoolean("on", on).apply()
        source.isEnabled = !on; target.isEnabled = !on
        if (on) notify(this, 1, "فعال است: ${source.text} ← ${target.text}", true)
    }

    private fun disable() {
        save(false)
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).cancel(1)
    }

    private fun fail(msg: String) {
        toggle.isChecked = false
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        if (granted(Manifest.permission.RECEIVE_SMS) && granted(Manifest.permission.SEND_SMS)) save(true)
        else fail("دسترسی پیامک داده نشد")
    }

    override fun onResume() {
        super.onResume()
        if (toggle.isChecked) enable()
    }
}
