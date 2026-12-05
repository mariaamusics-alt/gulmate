# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# Firestore document models must retain fields, getters, setters, and default no-arg constructors for deserialization
-keepclassmembers class com.example.data.firebase.model.** {
    <fields>;
    <init>();
    *** get*();
    *** set*(...);
    *** is*();
}
-keep class com.example.data.firebase.model.** { *; }

-keepclassmembers class com.example.data.firebase.notification.** {
    <fields>;
    <init>();
    *** get*();
    *** set*(...);
    *** is*();
}
-keep class com.example.data.firebase.notification.** { *; }

# Room local database entities and DAOs
-keepclassmembers class com.example.data.local.entity.** {
    <fields>;
    <init>(...);
}
-keep class com.example.data.local.entity.** { *; }
-keep interface com.example.data.local.dao.** { *; }
-keep class * extends androidx.room.RoomDatabase { *; }

# Matrimonial master data models
-keepclassmembers class com.example.data.model.** {
    <fields>;
    <init>(...);
}
-keep class com.example.data.model.** { *; }
