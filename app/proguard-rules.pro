-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.cadence.music.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.cadence.music.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve WebView @JavascriptInterface callbacks (YtPremiumResolver)
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
