# VaultBox ProGuard rules
-keepattributes *Annotation*, InnerClasses
-dontwarn kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.vaultbox.app.**$$serializer { *; }
-keepclassmembers class com.vaultbox.app.** { *** Companion; }
-keepclasseswithmembers class com.vaultbox.app.** { kotlinx.serialization.KSerializer serializer(...); }
