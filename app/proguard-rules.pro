# LibretroDroid talks to Kotlin classes from native code over JNI.
-keep class com.swordfish.libretrodroid.** { *; }
-keepclassmembers class * { native <methods>; }

# GLRetroView loads the core and starts/pauses emulation from @OnLifecycleEvent methods,
# which androidx.lifecycle finds by reflection. Without these rules R8 strips the
# annotations and games never start (black screen) in release builds.
-keepattributes RuntimeVisibleAnnotations,RuntimeInvisibleAnnotations,AnnotationDefault,InnerClasses,EnclosingMethod,Signature
-keep @interface androidx.lifecycle.OnLifecycleEvent
-keep class androidx.lifecycle.Lifecycle$Event { *; }
-keepclassmembers class * implements androidx.lifecycle.LifecycleObserver {
    <init>(...);
    @androidx.lifecycle.OnLifecycleEvent *;
}

# OkHttp
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
