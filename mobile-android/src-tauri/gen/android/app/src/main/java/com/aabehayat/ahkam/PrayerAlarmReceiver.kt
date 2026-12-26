package com.aabehayat.ahkam

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import java.util.Calendar

class PrayerAlarmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val prayerKey = intent.getStringExtra("prayer_key") ?: "namaz"
    val prayerNameUr = intent.getStringExtra("prayer_name_ur") ?: "نماز"
    val timeLabel = intent.getStringExtra("time_label") ?: ""
    val locationLabel = intent.getStringExtra("location_label") ?: ""
    val hour = intent.getIntExtra("hour", -1)
    val minute = intent.getIntExtra("minute", -1)
    val reqCode = intent.getIntExtra("req_code", 2101)
    val isTest = intent.getBooleanExtra("is_test", false)

    val isPreAlert = prayerKey.startsWith("pre_")
    val title = when {
      isTest -> "آبِ حیات — ٹیسٹ اذان الارم ✓"
      isPreAlert -> "نمازِ $prayerNameUr میں 10 منٹ باقی — آبِ حیات"
      else -> "نمازِ $prayerNameUr کا وقت ہو گیا — آبِ حیات"
    }
    val body = when {
      isPreAlert -> if (locationLabel.isNotEmpty()) {
        "وضو اور تیاری کر لیں • $timeLabel ($locationLabel)"
      } else {
        "وضو اور نماز کی تیاری کر لیں • $timeLabel"
      }
      locationLabel.isNotEmpty() -> "$timeLabel • $locationLabel — حیّ علی الصّلوٰۃ"
      else -> "$timeLabel — حیّ علی الصّلوٰۃ"
    }

    if (isPreAlert) {
      PushNotificationManager.showPushNotification(
        context = context,
        channelId = PushNotificationManager.CHANNEL_DAILY,
        notifId = reqCode,
        title = title,
        body = body,
        actionUrl = null
      )
    } else {
      showPrayerNotification(context, reqCode, title, body)
    }

    if (!isTest && hour in 0..23 && minute in 0..59) {
      val cal = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, minute)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
      }
      scheduleSingleAlarm(
        context = context,
        reqCode = reqCode,
        triggerAtMillis = cal.timeInMillis,
        prayerKey = prayerKey,
        prayerNameUr = prayerNameUr,
        timeLabel = timeLabel,
        locationLabel = locationLabel,
        hour = hour,
        minute = minute,
        isTest = false
      )
    }
  }

  companion object {
    const val PREFS_NAME = "aab_e_hayat_alarms_prefs"
    const val KEY_PRAYERS_JSON = "prayers_json"
    const val KEY_LOCATION = "location_label"
    const val KEY_AZAN_SOUND = "azan_sound"

    fun getSelectedAzanKey(context: Context): String {
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      return prefs.getString(KEY_AZAN_SOUND, "makkah") ?: "makkah"
    }

    fun setSelectedAzanKey(context: Context, key: String) {
      val safe = when (key) {
        "makkah", "madinah", "mishary", "default" -> key
        else -> "makkah"
      }
      val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
      prefs.edit().putString(KEY_AZAN_SOUND, safe).apply()
      ensureChannelForKey(context, safe)
    }

    private fun channelIdForKey(key: String): String = when (key) {
      "makkah" -> "aab_e_hayat_azan_makkah_v1"
      "madinah" -> "aab_e_hayat_azan_madinah_v1"
      "mishary" -> "aab_e_hayat_azan_mishary_v1"
      else -> "aab_e_hayat_namaz_alarm_v2"
    }

    private fun channelTitleForKey(key: String): String = when (key) {
      "makkah" -> "آبِ حیات — اذان مکہ مکرمہ"
      "madinah" -> "آبِ حیات — اذان مدینہ منورہ"
      "mishary" -> "آبِ حیات — اذان مشاری العفاسی"
      else -> "آبِ حیات — نماز الارم"
    }

    fun rawResForKey(key: String): Int? = when (key) {
      "makkah" -> R.raw.azan_makkah
      "madinah" -> R.raw.azan_madinah
      "mishary" -> R.raw.azan_mishary
      else -> null
    }

    private fun soundUriForKey(context: Context, key: String): Uri {
      val rawId = rawResForKey(key)
      return if (rawId != null) {
        Uri.parse("android.resource://${context.packageName}/$rawId")
      } else {
        RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
          ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
      }
    }

    fun ensureChannel(context: Context) {
      ensureChannelForKey(context, getSelectedAzanKey(context))
    }

    fun ensureChannelForKey(context: Context, key: String) {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val channelId = channelIdForKey(key)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.getNotificationChannel(channelId) == null) {
          val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ALARM)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
          val channel = NotificationChannel(
            channelId,
            channelTitleForKey(key),
            NotificationManager.IMPORTANCE_HIGH
          ).apply {
            description = "اوقاتِ نماز کی درست یاد دہانی اور اذان الارم"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 450, 200, 450, 200, 450)
            setSound(soundUriForKey(context, key), audioAttrs)
            lockscreenVisibility = NotificationCompat.VISIBILITY_PUBLIC
          }
          manager.createNotificationChannel(channel)
        }
      }
    }

    fun showPrayerNotification(context: Context, notifId: Int, title: String, body: String) {
      val key = getSelectedAzanKey(context)
      ensureChannelForKey(context, key)
      val channelId = channelIdForKey(key)
      val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val contentPending = PendingIntent.getActivity(
        context,
        notifId,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val notif = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle(title)
        .setContentText(body)
        .setStyle(NotificationCompat.BigTextStyle().bigText(body))
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .setCategory(NotificationCompat.CATEGORY_ALARM)
        .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        .setSound(soundUriForKey(context, key))
        .setVibrate(longArrayOf(0, 450, 200, 450, 200, 450))
        .setAutoCancel(true)
        .setContentIntent(contentPending)
        .build()

      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
      manager.notify(notifId, notif)
    }

    fun scheduleSingleAlarm(
      context: Context,
      reqCode: Int,
      triggerAtMillis: Long,
      prayerKey: String,
      prayerNameUr: String,
      timeLabel: String,
      locationLabel: String,
      hour: Int,
      minute: Int,
      isTest: Boolean = false
    ) {
      val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
      val intent = Intent(context, PrayerAlarmReceiver::class.java).apply {
        putExtra("prayer_key", prayerKey)
        putExtra("prayer_name_ur", prayerNameUr)
        putExtra("time_label", timeLabel)
        putExtra("location_label", locationLabel)
        putExtra("hour", hour)
        putExtra("minute", minute)
        putExtra("req_code", reqCode)
        putExtra("is_test", isTest)
      }
      val pending = PendingIntent.getBroadcast(
        context,
        reqCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      val showIntent = PendingIntent.getActivity(
        context,
        reqCode + 500,
        Intent(context, MainActivity::class.java),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )

      try {
        val info = AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent)
        alarmManager.setAlarmClock(info, pending)
      } catch (_: SecurityException) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
          alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        } else {
          alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pending)
        }
      }
    }

    fun cancelAlarm(context: Context, reqCode: Int) {
      val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
      val intent = Intent(context, PrayerAlarmReceiver::class.java)
      val pending = PendingIntent.getBroadcast(
        context,
        reqCode,
        intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      alarmManager.cancel(pending)
    }

    fun scheduleFromJson(context: Context, prayersJson: String, locationLabel: String) {
      try {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
          .putString(KEY_PRAYERS_JSON, prayersJson)
          .putString(KEY_LOCATION, locationLabel)
          .apply()

        val arr = JSONArray(prayersJson)
        val codeMap = mapOf(
          "fajr" to 2101,
          "dhuhr" to 2102,
          "asr" to 2103,
          "maghrib" to 2104,
          "isha" to 2105,
          "pre_fajr" to 2111,
          "pre_dhuhr" to 2112,
          "pre_asr" to 2113,
          "pre_maghrib" to 2114,
          "pre_isha" to 2115
        )
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val key = obj.optString("key", "")
          val reqCode = codeMap[key] ?: (2200 + i)
          val enabled = obj.optBoolean("enabled", false)
          if (!enabled) {
            cancelAlarm(context, reqCode)
            continue
          }
          val hour = obj.optInt("hour", -1)
          val minute = obj.optInt("minute", -1)
          if (hour !in 0..23 || minute !in 0..59) continue

          val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
              add(Calendar.DAY_OF_YEAR, 1)
            }
          }
          scheduleSingleAlarm(
            context = context,
            reqCode = reqCode,
            triggerAtMillis = cal.timeInMillis,
            prayerKey = key,
            prayerNameUr = obj.optString("name_ur", "نماز"),
            timeLabel = obj.optString("time_label", ""),
            locationLabel = locationLabel,
            hour = hour,
            minute = minute,
            isTest = false
          )
        }
      } catch (_: Exception) {
        // ignore malformed json
      }
    }
  }
}
