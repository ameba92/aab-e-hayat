package com.aabehayat.ahkam

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AabEHayatFirebaseMessagingService : FirebaseMessagingService() {

  override fun onNewToken(token: String) {
    super.onNewToken(token)
    val prefs = getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
    prefs.edit().putString(KEY_FCM_TOKEN, token).apply()
    syncTopics(this, PushNotificationManager.isRemotePushEnabled(this))
  }

  override fun onMessageReceived(message: RemoteMessage) {
    super.onMessageReceived(message)
    val title = message.notification?.title
      ?: message.data["title_ur"]
      ?: message.data["title"]
      ?: "آبِ حیات — نیا پیغام"
    val body = message.notification?.body
      ?: message.data["body_ur"]
      ?: message.data["body"]
      ?: return
    val url = message.data["url"] ?: ""

    saveToLocalInbox(this, message.messageId ?: "fcm_${System.currentTimeMillis()}", title, body, url)

    if (PushNotificationManager.isRemotePushEnabled(this)) {
      PushNotificationManager.showPushNotification(
        context = this,
        channelId = PushNotificationManager.CHANNEL_REMOTE,
        notifId = 3700 + (title.hashCode() and 0x2FF),
        title = title,
        body = body,
        actionUrl = url
      )
    }
  }

  companion object {
    const val KEY_FCM_TOKEN = "fcm_token"
    const val KEY_FCM_INBOX = "fcm_inbox_json"

    fun isFirebaseConfigured(context: Context): Boolean {
      return try {
        if (FirebaseApp.getApps(context).isEmpty()) {
          FirebaseApp.initializeApp(context)
        }
        FirebaseApp.getApps(context).isNotEmpty()
      } catch (_: Throwable) {
        false
      }
    }

    fun syncTopics(context: Context, enabled: Boolean) {
      if (!isFirebaseConfigured(context)) return
      try {
        val fm = FirebaseMessaging.getInstance()
        fm.isAutoInitEnabled = true
        val topics = listOf("all_users", "beta_testers", "ramadan_alerts")
        for (topic in topics) {
          if (enabled) fm.subscribeToTopic(topic) else fm.unsubscribeFromTopic(topic)
        }
        fm.token.addOnSuccessListener { token ->
          if (!token.isNullOrBlank()) {
            context.getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
              .edit()
              .putString(KEY_FCM_TOKEN, token)
              .apply()
          }
        }
      } catch (_: Throwable) {
        // Ignore safely if offline
      }
    }

    fun getStatusJson(context: Context): String {
      val configured = isFirebaseConfigured(context)
      val prefs = context.getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
      val token = prefs.getString(KEY_FCM_TOKEN, "") ?: ""
      val obj = JSONObject()
      obj.put("fcm_configured", configured)
      obj.put("has_token", token.isNotBlank())
      obj.put("token_preview", if (token.length > 16) "${token.take(12)}...${token.takeLast(4)}" else token)
      obj.put("topics", JSONArray(listOf("all_users", "beta_testers", "ramadan_alerts")))
      return obj.toString()
    }

    private fun saveToLocalInbox(context: Context, id: String, title: String, body: String, url: String) {
      try {
        val prefs = context.getSharedPreferences(PushNotificationManager.PREFS, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_FCM_INBOX, "[]") ?: "[]"
        val arr = JSONArray(existing)
        val entry = JSONObject().apply {
          put("id", id)
          put("title_ur", title)
          put("body_ur", body)
          put("url", url)
          put("date", SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
          put("source", "fcm")
        }
        val next = JSONArray()
        next.put(entry)
        for (i in 0 until minOf(arr.length(), 19)) {
          next.put(arr.get(i))
        }
        prefs.edit().putString(KEY_FCM_INBOX, next.toString()).apply()
      } catch (_: Exception) {
      }
    }
  }
}
