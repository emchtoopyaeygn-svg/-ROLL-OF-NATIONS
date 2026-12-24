# Keep public app entry points and externally-instantiated components.
-keep public class com.maymi.keyboard.** { public *; }
-keep public class com.maymi.keyboard.MayMiImeService { *; }
-keep public class com.maymi.keyboard.MayMiNotificationOtpService { *; }
-keep public class com.maymi.keyboard.SmsOtpReceiver { *; }
-keep public class com.maymi.keyboard.MainActivity { *; }
-keep public class com.maymi.keyboard.PersonalDictionaryActivity { *; }

# Preserve Android component metadata and reflection-related attributes.
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod
-keepclassmembers class * extends android.inputmethodservice.InputMethodService { *; }
-keepclassmembers class * extends android.service.notification.NotificationListenerService { *; }
-keepclassmembers class * extends android.content.BroadcastReceiver { *; }
-keepclassmembers class * extends android.app.Activity { *; }

# ML Kit Digital Ink Recognition uses model/task internals that may be reached indirectly.
-keep class com.google.mlkit.vision.digitalink.** { *; }
-keep class com.google.android.gms.internal.mlkit_vision_digital_ink.** { *; }
-dontwarn com.google.mlkit.vision.digitalink.**
