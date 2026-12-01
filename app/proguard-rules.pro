# LibretroDroid talks to Kotlin classes from native code over JNI.
-keep class com.swordfish.libretrodroid.** { *; }
-keepclassmembers class * { native <methods>; }
# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
