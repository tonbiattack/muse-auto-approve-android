# Kotlin serialization keeps the settings/history models; nothing else needs reflection.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**

# The JavaScript bridge is called from the page, so keep the annotated methods.
-keepclassmembers class com.tonbiattack.museautoapprove.web.WebAppBridge {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.tonbiattack.museautoapprove.data.** { *; }
