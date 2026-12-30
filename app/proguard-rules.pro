# Keep kotlinx.serialization models for saved games and future network sync
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.chhari.game.**$$serializer { *; }
-keepclassmembers class com.chhari.game.** { *** Companion; }
-keepclasseswithmembers class com.chhari.game.** { kotlinx.serialization.KSerializer serializer(...); }
