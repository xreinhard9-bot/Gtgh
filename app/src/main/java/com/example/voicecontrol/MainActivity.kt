package com.example.voicecontrol

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.*

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(48, 160, 48, 48) }
        fun button(t: String, run: () -> Unit) = box.addView(Button(this).apply { text = t; setOnClickListener { run() } })
        button("1. السماح بالمايكروفون") { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }
        button("2. تفعيل خدمة إمكانية الوصول") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        box.addView(TextView(this).apply {
            textSize = 16f
            text = "اضغط 🎤 وگول الأمر. ضغطة مطولة تبدل عربي/English.\n\n" +
                "افتح واتساب • رجوع • الرئيسية • انزل • اصعد • يمين • يسار\n" +
                "اضغط إرسال • اكتب مرحبا • علي الصوت • نصي الصوت\n" +
                "شغل الفلاش • طفي الفلاش • الاشعارات • اقفل الشاشة • صور الشاشة\n\n" +
                "open youtube • back • home • scroll down • click send • type hello"
        })
        setContentView(ScrollView(this).apply { addView(box) })
    }
}
