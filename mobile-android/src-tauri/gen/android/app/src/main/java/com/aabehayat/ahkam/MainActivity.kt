package com.aabehayat.ahkam

import android.Manifest
import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import java.io.File
import java.util.Locale

class MainActivity : TauriActivity(), TextToSpeech.OnInitListener {
  private var appWebView: WebView? = null
  internal var tts: TextToSpeech? = null
  internal var ttsReady: Boolean = false
  internal var azanPlayer: MediaPlayer? = null

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    WindowCompat.setDecorFitsSystemWindows(window, true)
    PrayerAlarmReceiver.ensureChannel(this)
    tts = TextToSpeech(this, this)

    val root = findViewById<android.view.View>(android.R.id.content)
    ViewCompat.setOnApplyWindowInsetsListener(root) { view, insets ->
      val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
      view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
      insets
    }

    onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
      override fun handleOnBackPressed() {
        val wv = appWebView
        if (wv != null) {
          wv.evaluateJavascript(
            "(function(){ return window.__aabEHayatHandleBack ? window.__aabEHayatHandleBack() : false; })()"
          ) { result ->
            if (result != "true") {
              isEnabled = false
              onBackPressedDispatcher.onBackPressed()
              isEnabled = true
            }
          }
        } else {
          isEnabled = false
          onBackPressedDispatcher.onBackPressed()
        }
      }
    })
  }

  override fun onInit(status: Int) {
    ttsReady = (status == TextToSpeech.SUCCESS)
  }

  override fun onWebViewCreate(webView: WebView) {
    super.onWebViewCreate(webView)
    appWebView = webView
    webView.settings.setGeolocationEnabled(true)
    webView.addJavascriptInterface(AabEHayatBridge(this), "AabEHayatNative")
  }

  override fun onDestroy() {
    try {
      azanPlayer?.stop()
      azanPlayer?.release()
      azanPlayer = null
      tts?.stop()
      tts?.shutdown()
      tts = null
    } catch (_: Exception) {
    }
    super.onDestroy()
  }
}

class AabEHayatBridge(private val activity: MainActivity) {

  @JavascriptInterface
  fun sharePoster(base64Png: String, shareText: String, targetPackage: String, fileName: String) {
    activity.runOnUiThread {
      try {
        val bytes = Base64.decode(base64Png, Base64.DEFAULT)
        val dir = File(activity.cacheDir, "shared_posters").apply { mkdirs() }
        val safeName = if (fileName.endsWith(".png")) fileName else "aab_e_hayat_poster.png"
        val outFile = File(dir, safeName)
        outFile.writeBytes(bytes)

        val uri = FileProvider.getUriForFile(
          activity,
          "${activity.packageName}.fileprovider",
          outFile
        )

        val intent = Intent(Intent.ACTION_SEND).apply {
          type = "image/png"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_TEXT, shareText)
          putExtra(Intent.EXTRA_SUBJECT, "آبِ حیات — احکامِ قرآن 100")
          clipData = ClipData.newRawUri("Aab-e-Hayat Poster", uri)
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        if (targetPackage.isNotBlank()) {
          intent.setPackage(targetPackage)
          if (intent.resolveActivity(activity.packageManager) != null) {
            activity.startActivity(intent)
            return@runOnUiThread
          }
          intent.setPackage(null)
        }

        val chooser = Intent.createChooser(intent, "آبِ حیات پوسٹر شیئر کریں")
        chooser.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        activity.startActivity(chooser)
      } catch (_: Exception) {
        val fallback = Intent(Intent.ACTION_SEND).apply {
          type = "text/plain"
          putExtra(Intent.EXTRA_TEXT, shareText)
        }
        activity.startActivity(Intent.createChooser(fallback, "آبِ حیات شیئر کریں"))
      }
    }
  }

  // Native Android Text-to-Speech for Arabic Ayah + Urdu Narration
  @JavascriptInterface
  fun speakCommandment(arabicText: String, urduText: String, includeArabic: Boolean): Boolean {
    val engine = activity.tts ?: return false
    if (!activity.ttsReady) return false
    activity.runOnUiThread {
      try {
        engine.stop()
        engine.setSpeechRate(0.9f)
        var queuedFirst = false
        if (includeArabic && arabicText.isNotBlank()) {
          val arRes = engine.setLanguage(Locale("ar", "SA"))
          if (arRes != TextToSpeech.LANG_MISSING_DATA && arRes != TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.speak(arabicText, TextToSpeech.QUEUE_FLUSH, null, "aab_ar")
            queuedFirst = true
          }
        }
        if (urduText.isNotBlank()) {
          val urRes = engine.setLanguage(Locale("ur", "PK"))
          if (urRes == TextToSpeech.LANG_MISSING_DATA || urRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale("hi", "IN"))
          }
          val mode = if (queuedFirst) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH
          engine.speak(urduText, mode, null, "aab_ur")
        }
      } catch (_: Exception) {
      }
    }
    return true
  }

  @JavascriptInterface
  fun stopSpeaking() {
    activity.runOnUiThread {
      try {
        activity.tts?.stop()
      } catch (_: Exception) {
      }
    }
  }

  // Custom Offline Azan Selection & Audio Preview
  @JavascriptInterface
  fun setAzanSound(soundKey: String) {
    PrayerAlarmReceiver.setSelectedAzanKey(activity, soundKey)
  }

  @JavascriptInterface
  fun previewAzan(soundKey: String) {
    activity.runOnUiThread {
      try {
        activity.azanPlayer?.stop()
        activity.azanPlayer?.release()
        activity.azanPlayer = null

        val rawId = PrayerAlarmReceiver.rawResForKey(soundKey) ?: R.raw.azan_makkah
        val mp = MediaPlayer.create(activity, rawId)
        mp?.setOnCompletionListener { player ->
          player.release()
          if (activity.azanPlayer === player) activity.azanPlayer = null
        }
        mp?.start()
        activity.azanPlayer = mp
      } catch (_: Exception) {
      }
    }
  }

  @JavascriptInterface
  fun stopAzanPreview() {
    activity.runOnUiThread {
      try {
        activity.azanPlayer?.stop()
        activity.azanPlayer?.release()
        activity.azanPlayer = null
      } catch (_: Exception) {
      }
    }
  }

  // Sync Home Screen Widget (Daily Commandment + Next Prayer)
  @JavascriptInterface
  fun updateHomeWidget(dailyId: Int, dailyTextUr: String, dailyRefUr: String, nextPrayerLabel: String) {
    AabEHayatWidgetProvider.saveWidgetData(
      activity,
      dailyId,
      dailyTextUr,
      dailyRefUr,
      nextPrayerLabel
    )
  }

  @JavascriptInterface
  fun schedulePrayerAlarms(prayersJson: String, locationLabel: String) {
    PrayerAlarmReceiver.scheduleFromJson(activity, prayersJson, locationLabel)
  }

  @JavascriptInterface
  fun scheduleTestAlarmIn5Seconds(locationLabel: String) {
    activity.runOnUiThread {
      requestNotificationPermission()
      val triggerAt = System.currentTimeMillis() + 5_000L
      PrayerAlarmReceiver.scheduleSingleAlarm(
        context = activity,
        reqCode = 2998,
        triggerAtMillis = triggerAt,
        prayerKey = "test",
        prayerNameUr = "ٹیسٹ",
        timeLabel = "5 سیکنڈ ٹیسٹ اذان الارم",
        locationLabel = locationLabel,
        hour = -1,
        minute = -1,
        isTest = true
      )
    }
  }

  @JavascriptInterface
  fun sendTestPrayerNotification(title: String, body: String) {
    activity.runOnUiThread {
      requestNotificationPermission()
      PrayerAlarmReceiver.showPrayerNotification(activity, 2999, title, body)
    }
  }

  @JavascriptInterface
  fun hasNotificationPermission(): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED
    } else {
      true
    }
  }

  @JavascriptInterface
  fun requestNotificationPermission() {
    activity.runOnUiThread {
      val perms = mutableListOf<String>()
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS)
          != PackageManager.PERMISSION_GRANTED
        ) {
          perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
      }
      if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION)
        != PackageManager.PERMISSION_GRANTED
      ) {
        perms.add(Manifest.permission.ACCESS_COARSE_LOCATION)
      }
      if (perms.isNotEmpty()) {
        ActivityCompat.requestPermissions(activity, perms.toTypedArray(), 901)
      }
    }
  }
}
