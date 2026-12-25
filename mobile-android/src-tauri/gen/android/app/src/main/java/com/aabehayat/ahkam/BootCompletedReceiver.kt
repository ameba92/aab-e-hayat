package com.aabehayat.ahkam

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootCompletedReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val action = intent.action ?: return
    if (
      action == Intent.ACTION_BOOT_COMPLETED ||
      action == Intent.ACTION_TIME_CHANGED ||
      action == Intent.ACTION_TIMEZONE_CHANGED
    ) {
      val prefs = context.getSharedPreferences(PrayerAlarmReceiver.PREFS_NAME, Context.MODE_PRIVATE)
      val json = prefs.getString(PrayerAlarmReceiver.KEY_PRAYERS_JSON, null)
      if (json != null) {
        val loc = prefs.getString(PrayerAlarmReceiver.KEY_LOCATION, "") ?: ""
        PrayerAlarmReceiver.scheduleFromJson(context, json, loc)
      }
      PushNotificationManager.restoreAllPushSchedules(context)
    }
  }
}
