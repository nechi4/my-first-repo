# AssemblyAI / Retrofit / kotlinx.serialization model classes keep their fields
-keepclassmembers @kotlinx.serialization.Serializable class com.nktai.app.** {
    *** Companion;
    *** INSTANCE;
    <fields>;
}
-keepclasseswithmembers class com.nktai.app.data.remote.**$$serializer { *; }
-keep,includedescriptorclasses class com.nktai.app.**$$serializer { *; }
