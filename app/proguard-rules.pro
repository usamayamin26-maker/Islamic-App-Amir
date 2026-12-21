# Release rules for :app. Only what R8 cannot know by itself.
#
# kotlinx.serialization needs nothing here: every body is decoded with a reified type
# (SerializingHelper, NetworkClient), and the library brings its own rules for the generated serializers.
# Room, WorkManager, Media3, Koin and Play services bring theirs as well.

# Ktor refers to an SLF4J binder and JVM management classes that Android does not have.
-dontwarn org.slf4j.impl.StaticLoggerBinder
-dontwarn java.lang.management.**

# Crashlytics: line numbers for the uploaded mapping.txt.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# AdMob mediation: the adapters bring their own rules. Pangle refers to two nested enums that are not in its AAR.
-dontwarn com.bytedance.sdk.openadsdk.core.model.NetExtParams$RenderType
-dontwarn com.bytedance.sdk.openadsdk.core.settings.TTSdkSettings$FETCH_REQUEST_SOURCE
