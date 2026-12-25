package com.example.voicecontrol

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.Toast

class VoiceService : AccessibilityService() {
    private var recognizer: SpeechRecognizer? = null
    private var mic: Button? = null
    private var lang = "ar-IQ"

    override fun onServiceConnected() {
        val wm = getSystemService(WindowManager::class.java)
        mic = Button(this).apply {
            text = "🎤 ع"
            setOnClickListener { listen() }
            setOnLongClickListener {
                lang = if (lang == "ar-IQ") "en-US" else "ar-IQ"
                text = if (lang == "ar-IQ") "🎤 ع" else "🎤 EN"
                true
            }
        }
        wm.addView(mic, WindowManager.LayoutParams(
            -2, -2, WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL })
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun listen() {
        recognizer?.destroy()
        recognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onResults(results: Bundle) {
                    val said = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull() ?: return
                    toast(said)
                    run(said)
                }
                override fun onError(error: Int) = toast("ما سمعتك ($error)")
                override fun onReadyForSpeech(params: Bundle?) = toast("احچي… / Speak")
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
            startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang))
        }
    }

    private fun norm(s: String) = s.lowercase().trim()
        .replace(Regex("[\u064B-\u0652]"), "")
        .replace(Regex("[أإآ]"), "ا").replace('ة', 'ه').replace('ى', 'ي')

    private fun run(said: String) {
        val c = norm(said)
        fun isAny(vararg w: String) = w.any { c == norm(it) }
        // النص اللي بعد كلمة الأمر
        fun after(vararg w: String): String? {
            val first = c.substringBefore(' ')
            return if (w.any { norm(it) == first } && ' ' in c) said.trim().substringAfter(' ') else null
        }
        val audio = getSystemService(AudioManager::class.java)
        fun volume(dir: Int) = audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
        when {
            isAny("رجوع", "ارجع", "back", "go back") -> performGlobalAction(GLOBAL_ACTION_BACK)
            isAny("الرئيسيه", "هوم", "home", "go home") -> performGlobalAction(GLOBAL_ACTION_HOME)
            isAny("التطبيقات المفتوحه", "recent apps", "recents") -> performGlobalAction(GLOBAL_ACTION_RECENTS)
            isAny("الاشعارات", "notifications") -> performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS)
            isAny("الاعدادات السريعه", "quick settings") -> performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS)
            isAny("اقفل الشاشه", "قفل الشاشه", "lock screen") -> performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            isAny("صور الشاشه", "لقطه شاشه", "screenshot", "take screenshot") -> performGlobalAction(GLOBAL_ACTION_TAKE_SCREENSHOT)
            isAny("انزل", "نزل", "scroll down") -> swipe(.5f, .75f, .5f, .25f)
            isAny("اصعد", "صعد", "scroll up") -> swipe(.5f, .25f, .5f, .75f)
            isAny("يسار", "swipe left") -> swipe(.85f, .5f, .15f, .5f)
            isAny("يمين", "swipe right") -> swipe(.15f, .5f, .85f, .5f)
            isAny("علي الصوت", "ارفع الصوت", "volume up") -> volume(AudioManager.ADJUST_RAISE)
            isAny("نصي الصوت", "وطي الصوت", "volume down") -> volume(AudioManager.ADJUST_LOWER)
            isAny("سكت", "كتم الصوت", "mute") -> volume(AudioManager.ADJUST_MUTE)
            isAny("شغل الفلاش", "flashlight on") -> torch(true)
            isAny("طفي الفلاش", "flashlight off") -> torch(false)
            isAny("الواي فاي", "wifi", "wi-fi") -> start(Intent(Settings.Panel.ACTION_WIFI.takeIf { android.os.Build.VERSION.SDK_INT >= 29 } ?: Settings.ACTION_WIFI_SETTINGS))
            isAny("البلوتوث", "bluetooth") -> start(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            after("افتح", "شغل", "open") != null -> openApp(after("افتح", "شغل", "open")!!)
            after("اضغط", "دوس", "click", "tap") != null -> click(after("اضغط", "دوس", "click", "tap")!!)
            after("اكتب", "type", "write") != null -> type(after("اكتب", "type", "write")!!)
            else -> toast("أمر غير معروف: $said")
        }
    }

    private fun start(i: Intent) = startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

    private fun openApp(name: String) {
        val aliases = mapOf("واتساب" to "whatsapp", "يوتيوب" to "youtube", "انستا" to "instagram",
            "انستغرام" to "instagram", "تيليجرام" to "telegram", "تلگرام" to "telegram",
            "فيسبوك" to "facebook", "تيك توك" to "tiktok", "كروم" to "chrome", "سناب" to "snapchat")
        val wanted = norm(name).let { aliases[it] ?: it }
        val apps = packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        val labeled = apps.map { norm(it.loadLabel(packageManager).toString()) to it.activityInfo.packageName }
        val hit = labeled.firstOrNull { it.first == wanted } ?: labeled.firstOrNull { wanted in it.first }
        val intent = hit?.let { packageManager.getLaunchIntentForPackage(it.second) }
        if (intent != null) start(intent) else toast("ما لگيت التطبيق: $name")
    }

    private fun click(label: String) {
        var node: AccessibilityNodeInfo? = find(rootInActiveWindow, norm(label))
        while (node != null && !node.isClickable) node = node.parent
        if (node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) toast("ما لگيت: $label")
    }

    private fun find(n: AccessibilityNodeInfo?, label: String): AccessibilityNodeInfo? {
        if (n == null) return null
        if (n.isVisibleToUser && listOfNotNull(n.text, n.contentDescription).any { label in norm(it.toString()) }) return n
        for (i in 0 until n.childCount) find(n.getChild(i), label)?.let { return it }
        return null
    }

    private fun type(text: String) {
        val field = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (field == null) { toast("اضغط على حقل الكتابة أول"); return }
        val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text) }
        field.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    private fun swipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        val m = resources.displayMetrics
        val path = Path().apply { moveTo(x1 * m.widthPixels, y1 * m.heightPixels); lineTo(x2 * m.widthPixels, y2 * m.heightPixels) }
        dispatchGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 300)).build(), null, null)
    }

    private fun torch(on: Boolean) {
        val cam = getSystemService(CameraManager::class.java)
        val id = cam.cameraIdList.firstOrNull { cam.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } ?: return
        cam.setTorchMode(id, on)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}
    override fun onDestroy() {
        recognizer?.destroy()
        mic?.let { getSystemService(WindowManager::class.java).removeView(it) }
        super.onDestroy()
    }
}
