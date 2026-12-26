# Keep Tauri / WebView JS bridge & all Android BroadcastReceivers / FCM Service intact under R8
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

-keep class com.aabehayat.ahkam.AabEHayatBridge {
    @android.webkit.JavascriptInterface <methods>;
    public *;
}

-keep class com.aabehayat.ahkam.AabEHayatFirebaseMessagingService { *; }
-keep class com.aabehayat.ahkam.PushNotificationManager { *; }
-keep class com.aabehayat.ahkam.PushNotificationManager$* { *; }
-keep class com.aabehayat.ahkam.PrayerAlarmReceiver { *; }
-keep class com.aabehayat.ahkam.BootCompletedReceiver { *; }
-keep class com.aabehayat.ahkam.DailyHukmReceiver { *; }
-keep class com.aabehayat.ahkam.RemotePushSyncReceiver { *; }
-keep class com.aabehayat.ahkam.AabEHayatWidgetProvider { *; }
-keep class com.aabehayat.ahkam.QiblaSensorManager { *; }

# Keep Firebase Messaging & Google Play Services core reflection hooks
-keep class com.google.firebase.messaging.** { *; }
-keep class com.google.firebase.provider.FirebaseInitProvider { *; }
-keep class com.google.firebase.components.** { *; }
-dontwarn com.google.firebase.**
