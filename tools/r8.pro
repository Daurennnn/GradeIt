# Rules for R8 (see build.sh). The app uses no reflection of its own, so little has to be kept.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable
# Started by Android, named in AndroidManifest.xml
-keep class com.gradeit.** extends android.app.Activity { <init>(); }
-keep class com.gradeit.** extends android.app.Service { <init>(); }
-keep class com.gradeit.** extends android.content.BroadcastReceiver { <init>(); }
-keep class com.gradeit.** extends android.content.ContentProvider { <init>(); }
# Settings are stored by enum name
-keepclassmembers enum com.gradeit.** { *; }
-dontwarn kotlin.**
-dontwarn org.jetbrains.annotations.**
