package com.aabehayat.ahkam

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.MediaPlayer
import android.os.Build
import android.os.Bundle
import android.os.Looper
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
  internal var appWebView: WebView? = null
  internal var tts: TextToSpeech? = null
  internal var ttsReady: Boolean = false
  internal var azanPlayer: MediaPlayer? = null
  internal lateinit var qiblaSensor: QiblaSensorManager
  private var compassShouldResume = false
  private var lastCompassLat = 24.8607
  private var lastCompassLng = 67.0011

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)

    WindowCompat.setDecorFitsSystemWindows(window, true)
    PrayerAlarmReceiver.ensureChannel(this)
    PushNotificationManager.ensureChannels(this)
    PushNotificationManager.restoreAllPushSchedules(this)
    AabEHayatFirebaseMessagingService.syncTopics(this, PushNotificationManager.isRemotePushEnabled(this))
    requestStartupNotificationPermission()
    tts = TextToSpeech(this, this)

    qiblaSensor = QiblaSensorManager(this) { heading, accuracy, declination, source ->
      val wv = appWebView ?: return@QiblaSensorManager
      runOnUiThread {
        wv.evaluateJavascript(
          "window.__onNativeCompass && window.__onNativeCompass($heading, $accuracy, $declination, '$source');",
          null
        )
      }
    }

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

  override fun onPause() {
    super.onPause()
    qiblaSensor.stop()
  }

  private fun requestStartupNotificationPermission() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) {
        ActivityCompat.requestPermissions(
          this,
          arrayOf(Manifest.permission.POST_NOTIFICATIONS),
          1002
        )
      }
    }
  }

  override fun onResume() {
    super.onResume()
    AabEHayatFirebaseMessagingService.syncTopics(this, PushNotificationManager.isRemotePushEnabled(this))
    if (compassShouldResume) {
      qiblaSensor.start(lastCompassLat, lastCompassLng)
    }
  }

  internal fun startNativeCompass(lat: Double, lng: Double): Boolean {
    lastCompassLat = lat
    lastCompassLng = lng
    compassShouldResume = true
    return qiblaSensor.start(lat, lng)
  }

  internal fun stopNativeCompass() {
    compassShouldResume = false
    qiblaSensor.stop()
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
      qiblaSensor.stop()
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
  fun startCompass(lat: Double, lng: Double): Boolean {
    var ok = false
    activity.runOnUiThread {
      ok = activity.startNativeCompass(lat, lng)
    }
    return true
  }

  @JavascriptInterface
  fun stopCompass() {
    activity.runOnUiThread {
      activity.stopNativeCompass()
    }
  }

  @JavascriptInterface
  fun requestNativeLocation() {
    activity.runOnUiThread {
      val fineGranted = ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
      val coarseGranted = ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
      if (!fineGranted && !coarseGranted) {
        ActivityCompat.requestPermissions(
          activity,
          arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
          902
        )
        return@runOnUiThread
      }

      try {
        val lm = activity.getSystemService(Context.LOCATION_SERVICE) as LocationManager
        val providers = listOf(
          LocationManager.GPS_PROVIDER,
          LocationManager.NETWORK_PROVIDER,
          LocationManager.PASSIVE_PROVIDER
        )
        var best: Location? = null
        for (p in providers) {
          if (!lm.isProviderEnabled(p)) continue
          val loc = lm.getLastKnownLocation(p) ?: continue
          if (best == null || loc.accuracy < best.accuracy) {
            best = loc
          }
        }
        if (best != null) {
          emitLocation(best.latitude, best.longitude)
        }

        val activeProvider = when {
          lm.isProviderEnabled(LocationManager.GPS_PROVIDER) -> LocationManager.GPS_PROVIDER
          lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER) -> LocationManager.NETWORK_PROVIDER
          else -> null
        }

        if (activeProvider != null) {
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            lm.getCurrentLocation(activeProvider, null, activity.mainExecutor) { loc ->
              if (loc != null) emitLocation(loc.latitude, loc.longitude)
            }
          } else {
            @Suppress("DEPRECATION")
            lm.requestSingleUpdate(activeProvider, object : LocationListener {
              override fun onLocationChanged(location: Location) {
                emitLocation(location.latitude, location.longitude)
              }
            }, Looper.getMainLooper())
          }
        } else if (best == null) {
          activity.appWebView?.evaluateJavascript(
            "window.__onNativeLocationError && window.__onNativeLocationError('gps_off');",
            null
          )
        }
      } catch (_: Exception) {
        activity.appWebView?.evaluateJavascript(
          "window.__onNativeLocationError && window.__onNativeLocationError('error');",
          null
        )
      }
    }
  }

  private fun emitLocation(lat: Double, lng: Double) {
    activity.runOnUiThread {
      activity.appWebView?.evaluateJavascript(
        "window.__onNativeLocation && window.__onNativeLocation($lat, $lng);",
        null
      )
    }
  }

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
          val arRes = engine.setLanguage(Locale.forLanguageTag("ar-SA"))
          if (arRes != TextToSpeech.LANG_MISSING_DATA && arRes != TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.speak(arabicText, TextToSpeech.QUEUE_FLUSH, null, "aab_ar")
            queuedFirst = true
          }
        }
        if (urduText.isNotBlank()) {
          val urRes = engine.setLanguage(Locale.forLanguageTag("ur-PK"))
          if (urRes == TextToSpeech.LANG_MISSING_DATA || urRes == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.forLanguageTag("hi-IN"))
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
  fun setWidgetTheme(theme: String) {
    AabEHayatWidgetProvider.setWidgetTheme(activity, theme)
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
  fun configurePushNotifications(remoteEnabled: Boolean, dailyEnabled: Boolean, dailyHour: Int, dailyMinute: Int) {
    PushNotificationManager.setRemotePushEnabled(activity, remoteEnabled)
    PushNotificationManager.scheduleDailyHukmReminder(activity, dailyEnabled, dailyHour, dailyMinute)
    AabEHayatFirebaseMessagingService.syncTopics(activity, remoteEnabled)
  }

  @JavascriptInterface
  fun getFcmStatus(): String {
    return AabEHayatFirebaseMessagingService.getStatusJson(activity)
  }

  @JavascriptInterface
  fun getFcmInbox(): String {
    val prefs = activity.getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
    return prefs.getString(AabEHayatFirebaseMessagingService.KEY_FCM_INBOX, "[]") ?: "[]"
  }

  @JavascriptInterface
  fun checkPushAnnouncementsNow() {
    PushNotificationManager.checkRemoteAnnouncementsNow(activity, false) { status ->
      activity.runOnUiThread {
        activity.appWebView?.evaluateJavascript(
          "window.__onPushSyncResult && window.__onPushSyncResult('$status');",
          null
        )
      }
    }
  }

  @JavascriptInterface
  fun sendTestPushNotification() {
    activity.runOnUiThread {
      requestNotificationPermission()
      PushNotificationManager.showPushNotification(
        context = activity,
        channelId = PushNotificationManager.CHANNEL_REMOTE,
        notifId = 3999,
        title = "آبِ حیات — پش نوٹیفکیشن فعال ہے ✓",
        body = "آپ کو مستقبل کی تمام اہم اپڈیٹس، اسلامی اعلانات اور روزانہ حکمِ روز بروقت موصول ہوں گے۔",
        actionUrl = null
      )
    }
  }

  @JavascriptInterface
  fun getCachedAnnouncements(): String {
    val prefs = activity.getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
    return prefs.getString(PushNotificationManager.KEY_CACHED_FEED, "") ?: ""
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
      if (ContextCompat.checkSelfPermission(activity, Manifest.permission.ACCESS_FINE_LOCATION)
        != PackageManager.PERMISSION_GRANTED
      ) {
        perms.add(Manifest.permission.ACCESS_FINE_LOCATION)
      }
      if (perms.isNotEmpty()) {
        ActivityCompat.requestPermissions(activity, perms.toTypedArray(), 901)
      }
    }
  }
}
