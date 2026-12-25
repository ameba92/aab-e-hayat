package com.aabehayat.ahkam

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

class AabEHayatWidgetProvider : AppWidgetProvider() {
  override fun onUpdate(
    context: Context,
    appWidgetManager: AppWidgetManager,
    appWidgetIds: IntArray
  ) {
    for (widgetId in appWidgetIds) {
      updateWidget(context, appWidgetManager, widgetId)
    }
  }

  companion object {
    const val WIDGET_PREFS = "aab_e_hayat_widget_prefs"

    fun saveWidgetData(
      context: Context,
      dailyId: Int,
      dailyTextUr: String,
      dailyRefUr: String,
      nextPrayerLabel: String
    ) {
      val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
      prefs.edit()
        .putInt("daily_id", dailyId)
        .putString("daily_text_ur", dailyTextUr)
        .putString("daily_ref_ur", dailyRefUr)
        .putString("next_prayer_label", nextPrayerLabel)
        .apply()
      refreshAll(context)
    }

    fun refreshAll(context: Context) {
      val manager = AppWidgetManager.getInstance(context)
      val component = ComponentName(context, AabEHayatWidgetProvider::class.java)
      val ids = manager.getAppWidgetIds(component)
      for (id in ids) {
        updateWidget(context, manager, id)
      }
    }

    private fun updateWidget(
      context: Context,
      appWidgetManager: AppWidgetManager,
      appWidgetId: Int
    ) {
      val prefs = context.getSharedPreferences(WIDGET_PREFS, Context.MODE_PRIVATE)
      val dailyId = prefs.getInt("daily_id", 1)
      val textUr = prefs.getString("daily_text_ur", "گفتگو کے دوران بدتمیزی نہ کیا کرو۔")
        ?: "گفتگو کے دوران بدتمیزی نہ کیا کرو۔"
      val refUr = prefs.getString("daily_ref_ur", "سورۃ البقرۃ، آیت 83")
        ?: "سورۃ البقرۃ، آیت 83"
      val nextPrayer = prefs.getString("next_prayer_label", "اوقاتِ نماز")
        ?: "اوقاتِ نماز"

      val views = RemoteViews(context.packageName, R.layout.widget_aab_e_hayat)
      views.setTextViewText(R.id.widget_brand, "آبِ حیات • حکم #$dailyId")
      views.setTextViewText(R.id.widget_next_prayer, nextPrayer)
      views.setTextViewText(R.id.widget_commandment, textUr)
      views.setTextViewText(R.id.widget_reference, refUr)

      val openIntent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
      }
      val pending = PendingIntent.getActivity(
        context,
        4001,
        openIntent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
      )
      views.setOnClickPendingIntent(R.id.widget_root, pending)
      appWidgetManager.updateAppWidget(appWidgetId, views)
    }
  }
}
