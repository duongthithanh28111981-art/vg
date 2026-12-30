package com.nghiabuoi

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        val btnAcc = findViewById<MaterialButton>(R.id.btnAccessibility)
        val swHead = findViewById<MaterialSwitch>(R.id.swHeadshot)
        val swRung = findViewById<MaterialSwitch>(R.id.swFixRung)
        val swReco = findViewById<MaterialSwitch>(R.id.swFixRecoil)
        val swOvr  = findViewById<MaterialSwitch>(R.id.swFixOvershoot)
        val btnCal = findViewById<MaterialButton>(R.id.btnCalibrate)

        btnAcc.setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        swHead.isChecked = prefs.headshot
        swRung.isChecked = prefs.fixRung
        swReco.isChecked = prefs.fixRecoil
        swOvr.isChecked  = prefs.fixOvershoot

        swHead.setOnCheckedChangeListener { _, v -> prefs.headshot = v }
        swRung.setOnCheckedChangeListener { _, v ->
            prefs.fixRung = v
            AimAccessibilityService.fixRungEnabled = v
        }
        swReco.setOnCheckedChangeListener { _, v ->
            prefs.fixRecoil = v
            AimAccessibilityService.fixRecoilEnabled = v
        }
        swOvr.setOnCheckedChangeListener { _, v ->
            prefs.fixOvershoot = v
            AimAccessibilityService.fixOvershootEnabled = v
        }

        // Áp dụng lại trạng thái khi mở app
        AimAccessibilityService.fixRungEnabled      = prefs.fixRung
        AimAccessibilityService.fixRecoilEnabled    = prefs.fixRecoil
        AimAccessibilityService.fixOvershootEnabled = prefs.fixOvershoot

        btnCal.setOnClickListener {
            val dm = resources.displayMetrics
            val sw = dm.widthPixels
            val sh = dm.heightPixels
            val cx = sw / 2f + prefs.calOffX
            val cy = sh / 2f + prefs.calOffY
            AimAccessibilityService.instance?.calibrate(sw, sh, cx, cy)
            prefs.calibrated = true
            Toast.makeText(this, "Đã calibrate: $sw×$sh @ ($cx,$cy)", Toast.LENGTH_SHORT).show()
        }
    }

    private fun isAccessibilityEnabled(): Boolean {
        val enabled = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return enabled.contains("$packageName/.AimAccessibilityService")
    }

    override fun onResume() {
        super.onResume()
        val tv = findViewById<TextView>(R.id.statusText)
        val dot = findViewById<android.view.View>(R.id.statusDot)
        val ok = isAccessibilityEnabled()
        tv.text = if (ok) "Sẵn sàng" else "Chưa bật Accessibility"
        dot.setBackgroundResource(if (ok) R.drawable.bg_dot_on else R.drawable.bg_dot_off)
    }
}
