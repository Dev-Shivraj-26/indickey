# Keep JNI entry points used by the Rust library.
-keepclasseswithmembernames class * { native <methods>; }
-keep class com.example.indickeyboard.Engine { *; }
