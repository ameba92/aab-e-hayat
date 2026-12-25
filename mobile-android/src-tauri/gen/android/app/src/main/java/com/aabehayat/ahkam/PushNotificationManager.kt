package com.aabehayat.ahkam

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Calendar
import java.util.concurrent.Executors

object PushNotificationManager {
  const val PREFS = "aab_e_hayat_push_prefs"
  const val KEY_REMOTE_ENABLED = "remote_push_enabled"
  const val KEY_DAILY_ENABLED = "daily_hukm_enabled"
  const val KEY_DAILY_HOUR = "daily_hukm_hour"
  const val KEY_DAILY_MINUTE = "daily_hukm_minute"
  const val KEY_SEEN_IDS = "seen_announcement_ids"
  const val KEY_CACHED_FEED = "cached_feed_json"
  const val KEY_INITIALIZED = "remote_feed_initialized"

  const val CHANNEL_REMOTE = "aab_e_hayat_remote_push_v1"
  const val CHANNEL_DAILY = "aab_e_hayat_daily_hukm_v1"

  // Zero-cost GitHub-hosted push announcement feed (update this JSON on GitHub anytime to push to all users!)
  const val FEED_URL =
    "https://raw.githubusercontent.com/ameba92/aab-e-hayat/main/announcements/feed.json"

  private val executor = Executors.newSingleThreadExecutor()

  fun ensureChannels(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

      if (manager.getNotificationChannel(CHANNEL_REMOTE) == null) {
        val remoteCh = NotificationChannel(
          CHANNEL_REMOTE,
          "آبِ حیات — اعلانات اور اپڈیٹس",
          NotificationManager.IMPORTANCE_HIGH
        ).apply {
          description = "اہم اسلامی پیغامات، نئی خصوصیات اور اپڈیٹ اعلانات"
          enableVibration(true)
        }
        manager.createNotificationChannel(remoteCh)
      }

      if (manager.getNotificationChannel(CHANNEL_DAILY) == null) {
        val dailyCh = NotificationChannel(
          CHANNEL_DAILY,
          "آبِ حیات — روزانہ حکمِ روز",
          NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
          description = "روزانہ صبح ایک قرآنی حکم کی یاد دہانی"
          enableVibration(true)
        }
        manager.createNotificationChannel(dailyCh)
      }
    }
  }

  fun showPushNotification(
    context: Context,
    channelId: String,
    notifId: Int,
    title: String,
    body: String,
    actionUrl: String? = null
  ) {
    ensureChannels(context)

    val clickIntent = if (!actionUrl.isNullOrBlank() && actionUrl.startsWith("https://")) {
      Intent(Intent.ACTION_VIEW, Uri.parse(actionUrl)).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
      }
    } else {
      Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
    }

    val pending = PendingIntent.getActivity(
      context,
      notifId,
      clickIntent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    val notif = NotificationCompat.Builder(context, channelId)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle(title)
      .setContentText(body)
      .setStyle(NotificationCompat.BigTextStyle().bigText(body))
      .setPriority(
        if (channelId == CHANNEL_REMOTE) NotificationCompat.PRIORITY_HIGH
        else NotificationCompat.PRIORITY_DEFAULT
      )
      .setAutoCancel(true)
      .setContentIntent(pending)
      .build()

    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.notify(notifId, notif)
  }

  fun setRemotePushEnabled(context: Context, enabled: Boolean) {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    prefs.edit().putBoolean(KEY_REMOTE_ENABLED, enabled).apply()
    if (enabled) {
      schedulePeriodicRemoteSync(context)
    } else {
      cancelPeriodicRemoteSync(context)
    }
  }

  fun isRemotePushEnabled(context: Context): Boolean {
    return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
      .getBoolean(KEY_REMOTE_ENABLED, true)
  }

  fun schedulePeriodicRemoteSync(context: Context) {
    if (!isRemotePushEnabled(context)) return
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, RemotePushSyncReceiver::class.java)
    val pending = PendingIntent.getBroadcast(
      context,
      3101,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    // Battery-friendly 6-hour periodic check for future remote announcements
    val intervalMs = 6L * 60L * 60L * 1000L
    am.setInexactRepeating(
      AlarmManager.RTC_WAKEUP,
      System.currentTimeMillis() + intervalMs,
      intervalMs,
      pending
    )
  }

  fun cancelPeriodicRemoteSync(context: Context) {
    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, RemotePushSyncReceiver::class.java)
    val pending = PendingIntent.getBroadcast(
      context,
      3101,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )
    am.cancel(pending)
  }

  fun scheduleDailyHukmReminder(context: Context, enabled: Boolean, hour: Int, minute: Int) {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    prefs.edit()
      .putBoolean(KEY_DAILY_ENABLED, enabled)
      .putInt(KEY_DAILY_HOUR, hour)
      .putInt(KEY_DAILY_MINUTE, minute)
      .apply()

    val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, DailyHukmReceiver::class.java)
    val pending = PendingIntent.getBroadcast(
      context,
      3201,
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    if (!enabled) {
      am.cancel(pending)
      return
    }

    val cal = Calendar.getInstance().apply {
      set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
      set(Calendar.MINUTE, minute.coerceIn(0, 59))
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
      if (timeInMillis <= System.currentTimeMillis() + 5_000L) {
        add(Calendar.DAY_OF_YEAR, 1)
      }
    }

    try {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
      } else {
        am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
      }
    } catch (_: SecurityException) {
      am.set(AlarmManager.RTC_WAKEUP, cal.timeInMillis, pending)
    }
  }

  fun restoreAllPushSchedules(context: Context) {
    ensureChannels(context)
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (prefs.getBoolean(KEY_REMOTE_ENABLED, true)) {
      schedulePeriodicRemoteSync(context)
    }
    if (prefs.getBoolean(KEY_DAILY_ENABLED, true)) {
      val h = prefs.getInt(KEY_DAILY_HOUR, 8)
      val m = prefs.getInt(KEY_DAILY_MINUTE, 0)
      scheduleDailyHukmReminder(context, true, h, m)
    }
  }

  fun checkRemoteAnnouncementsNow(
    context: Context,
    forceNotifyLatest: Boolean = false,
    onDone: ((String) -> Unit)? = null
  ) {
    if (!isRemotePushEnabled(context) && !forceNotifyLatest) {
      onDone?.invoke("disabled")
      return
    }
    executor.execute {
      try {
        val conn = (URL(FEED_URL).openConnection() as HttpURLConnection).apply {
          requestMethod = "GET"
          connectTimeout = 8000
          readTimeout = 8000
          setRequestProperty("Accept", "application/json")
          setRequestProperty("Cache-Control", "no-cache")
        }
        if (conn.responseCode != 200) {
          conn.disconnect()
          onDone?.invoke("http_${conn.responseCode}")
          return@execute
        }
        val raw = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        conn.disconnect()

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val seen = prefs.getStringSet(KEY_SEEN_IDS, emptySet())?.toMutableSet() ?: mutableSetOf()
        val firstInit = !prefs.getBoolean(KEY_INITIALIZED, false)

        val root = JSONObject(raw)
        val arr = root.optJSONArray("announcements")
        var delivered = 0

        if (arr != null) {
          for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val id = item.optString("id", "").trim()
            if (id.isEmpty()) continue
            val title = item.optString("title_ur", "آبِ حیات — نیا پیغام")
            val body = item.optString("body_ur", "")
            val url = item.optString("url", "")
            val silentOnFirst = item.optBoolean("silent_on_first_install", false)

            if (!seen.contains(id)) {
              seen.add(id)
              val shouldPop = forceNotifyLatest || !(firstInit && silentOnFirst)
              if (shouldPop && body.isNotBlank()) {
                showPushNotification(
                  context = context,
                  channelId = CHANNEL_REMOTE,
                  notifId = 3500 + (id.hashCode() and 0x3FF),
                  title = title,
                  body = body,
                  actionUrl = url
                )
                delivered++
              }
            }
          }
        }

        prefs.edit()
          .putStringSet(KEY_SEEN_IDS, seen)
          .putString(KEY_CACHED_FEED, raw)
          .putBoolean(KEY_INITIALIZED, true)
          .apply()

        onDone?.invoke("ok:$delivered")
      } catch (_: Exception) {
        onDone?.invoke("offline")
      }
    }
  }
}

class RemotePushSyncReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val pending = goAsync()
    PushNotificationManager.checkRemoteAnnouncementsNow(context, false) {
      pending.finish()
    }
  }
}

class DailyHukmReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val widgetPrefs = context.getSharedPreferences(AabEHayatWidgetProvider.WIDGET_PREFS, Context.MODE_PRIVATE)
    val dailyId = widgetPrefs.getInt("daily_id", 1)
    val textUr = widgetPrefs.getString("daily_text_ur", "گفتگو کے دوران بدتمیزی نہ کیا کرو۔")
      ?: "گفتگو کے دوران بدتمیزی نہ کیا کرو۔"
    val refUr = widgetPrefs.getString("daily_ref_ur", "سورۃ البقرۃ، آیت 83")
      ?: "سورۃ البقرۃ، آیت 83"

    PushNotificationManager.showPushNotification(
      context = context,
      channelId = PushNotificationManager.CHANNEL_DAILY,
      notifId = 3205,
      title = "آبِ حیات • آج کا قرآنی حکم (#$dailyId)",
      body = "$textUr — ($refUr)",
      actionUrl = null
    )

    // Reschedule tomorrow's daily reminder
    val prefs = context.getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
    if (prefs.getBoolean(PushNotificationManager.KEY_DAILY_ENABLED, true)) {
      val h = prefs.getInt(PushNotificationManager.KEY_DAILY_HOUR, 8)
      val m = prefs.getInt(PushNotificationManager.KEY_DAILY_MINUTE, 0)
      PushNotificationManager.scheduleDailyHukmReminder(context, true, h, m)
    }
  }
}
