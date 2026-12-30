# Preserve kotlinx.serialization metadata for non-destructive project JSON.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class uk.heatherherbert.outofshot.domain.** {
    *** Companion;
}
# Strip debug logging wrapper calls in release builds.
-assumenosideeffects class uk.heatherherbert.outofshot.util.AppLogger {
    public void d(...);
    public void i(...);
    public void w(...);
    public void e(...);
}
