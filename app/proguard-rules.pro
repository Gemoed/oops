# Navigation 3 @Serializable NavKeys & kotlinx.serialization metadata
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-keep,includedescriptorclasses class com.common.oops.feature.**.api.**NavKey** { *; }
-keep,includedescriptorclasses class com.common.oops.feature.**.api.**$$serializer { *; }
-keepclassmembers class * implements androidx.navigation3.runtime.NavKey {
    public static ** Companion;
}

# Kotlinx Serialization runtime support
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1> {
    static <1>$Companion Companion;
}
-if @kotlinx.serialization.Serializable class **
-keepclassmembers class <1>$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class **$$serializer {
    *** INSTANCE;
}

# Protobuf Lite generated messages resolve declared fields reflectively by
# name in MessageSchema/GeneratedMessageLite; R8 must not rename/remove them.
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
}
-keep class com.common.oops.core.datastore.** extends com.google.protobuf.GeneratedMessageLite { *; }

# PackageInstaller status broadcasts target this explicit component class by name.
-keep class com.common.oops.update.AppUpdateInstallReceiver { *; }
