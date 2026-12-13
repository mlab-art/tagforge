# Keep kotlinx.serialization models for Room scenario storage, NFC tag snapshots, and Smart Home cache
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.tagforge.app.**$$serializer { *; }
-keepclassmembers class com.tagforge.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.tagforge.app.** { *; }

# Fix R8 full-mode (AGP 8/9) stripping <init>() from ML Kit / Firebase ComponentRegistrars
# Without this, BarcodeScanning.getClient() fails with NullPointerException in release builds!
-keep class * implements com.google.firebase.components.ComponentRegistrar {
    <init>();
    public java.util.List getComponents();
}
-keep class com.google.mlkit.common.internal.** { *; }
-keep class com.google.mlkit.vision.common.internal.** { *; }
-keep class com.google.mlkit.vision.barcode.internal.** { *; }
-keep class com.google.mlkit.vision.barcode.bundled.internal.** { *; }
-keep class com.google.barhopper.** { *; }
-keep class com.google.android.gms.dynamite.descriptors.com.google.mlkit.** { *; }

# Keep CameraX default provider and Room generated database implementation
-keep public class androidx.camera.camera2.Camera2Config$DefaultProvider { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Keep Yandex AuthSDK activities & Parcelables
-keep class com.yandex.authsdk.** { *; }

# Keep Glance widget receiver and widget entry point
-keep class com.tagforge.app.widget.** { *; }
