# Kotlinx Serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.anatomi.app.**$$serializer { *; }
-keepclassmembers class com.anatomi.app.** { *** Companion; }
-keepclasseswithmembers class com.anatomi.app.** { kotlinx.serialization.KSerializer serializer(...); }

# Filament & SceneView JNI
-keep class com.google.android.filament.** { *; }
-keep class io.github.sceneview.** { *; }

# Room
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
