# Keep kotlinx.serialization models and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class dev.jeffstahlnecker.launcher.domain.model.**$$serializer { *; }
-keepclassmembers class dev.jeffstahlnecker.launcher.domain.model.** {
    *** Companion;
}
-keepclasseswithmembers class dev.jeffstahlnecker.launcher.domain.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
