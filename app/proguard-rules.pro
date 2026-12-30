# ProGuard / R8 rules for AnatomiApp
-keepattributes *Annotation*
-keepclassmembers class * {
    @kotlinx.serialization.Serializable *;
}
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.anatomi.app.ui.viewer3d.Anatomy3DController$JsBridge { *; }
