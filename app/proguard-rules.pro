-keep class com.uniphora.gradescoop.** { *; }
-keep class com.googlecode.tesseract.android.** { *; }
-keep class cz.adaptech.** { *; }
-dontwarn com.googlecode.tesseract.android.**
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class ** {
    @kotlinx.serialization.SerialName <fields>;
}
-keep,includedescriptorclasses class com.uniphora.gradescoop.data.backup.**$$serializer { *; }
