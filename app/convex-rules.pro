# The Convex client reaches its Rust core through JNA, which finds classes and fields by name.
-keep class dev.convex.android.** { *; }
-keep class com.sun.jna.** { *; }
-keepclassmembers class * extends com.sun.jna.** { *; }
-dontwarn java.awt.**
