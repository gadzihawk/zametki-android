# Keep all app classes, Room entities/DAOs, and Kotlinx Serialization models intact while R8 tree-shakes unused library icons
-dontobfuscate
-keep class com.zametki.app.** { *; }

# Kotlinx Serialization standard rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.zametki.app.**$$serializer { *; }
