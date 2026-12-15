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
-keepclassmembers class **$$serializer {
    *** INSTANCE;
}
-keepclassmembers class * {
    *** serializer(...);
}

# Preserve custom Protobuf / DataStore generated messages if accessed reflectively
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite { *; }
