-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod, SourceFile, LineNumberTable

-keepclassmembers class * {
    @androidx.annotation.Keep <methods>;
}

-keep,includedescriptorclasses class com.prabath.peakriff.navigation.** { *; }
-keep,includedescriptorclasses class com.prabath.peakriff.core.data.backup.** { *; }

-keepattributes RuntimeVisibleAnnotations
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class * {
    public static kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * extends kotlinx.serialization.KSerializer {
    public *** descriptor;
}

-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
