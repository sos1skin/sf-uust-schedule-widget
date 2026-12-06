# OkHttp / Okio
-dontwarn okhttp3.**
-dontwarn okio.**

# Jsoup
-keep class org.jsoup.** { *; }

# Glance / WorkManager
-keep class androidx.glance.** { *; }
-keep class * extends androidx.work.ListenableWorker
