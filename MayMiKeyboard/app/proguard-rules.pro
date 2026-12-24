# Preserve all application classes that are loaded by Android manifests,
# input-method discovery, notification listeners, broadcast receivers, or reflection.
-keep class com.maymi.keyboard.** { *; }
-keep public class com.maymi.keyboard.MayMiImeService { *; }
-keep public class com.maymi.keyboard.MayMiNotificationOtpService { *; }
-keep public class com.maymi.keyboard.SmsOtpReceiver { *; }
-keep public class com.maymi.keyboard.MainActivity { *; }
-keep public class com.maymi.keyboard.PersonalDictionaryActivity { *; }

# Preserve metadata used by Android components and reflective libraries.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * extends android.inputmethodservice.InputMethodService { *; }
-keepclassmembers class * extends android.service.notification.NotificationListenerService { *; }
-keepclassmembers class * extends android.content.BroadcastReceiver { *; }
-keepclassmembers class * extends android.app.Activity { *; }

# ML Kit Digital Ink Recognition and its internal runtime/model integration.
-keep class com.google.mlkit.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_digital_ink.** { *; }
-dontwarn com.google.mlkit.**

# AndroidX Emoji2 may discover compat/configuration classes reflectively.
-keep class androidx.emoji2.** { *; }
-keepclassmembers class androidx.emoji2.** { *; }

# Preserve AndroidX Autofill integration types and runtime members.
-keep class androidx.autofill.** { *; }
-keepclassmembers class androidx.autofill.** { *; }
