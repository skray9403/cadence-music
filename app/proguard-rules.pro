-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class com.cadence.music.ui.navigation.** {
    *** Companion;
}
-keepclasseswithmembers class com.cadence.music.ui.navigation.** {
    kotlinx.serialization.KSerializer serializer(...);
}
