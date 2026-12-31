# Keep Media3 & Room generated classes intact under R8
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# OkHttp optional platform integrations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
