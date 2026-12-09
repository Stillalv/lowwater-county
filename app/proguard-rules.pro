# Keep explicit BroadcastReceiver and Activity classes referenced in AndroidManifest.xml
-keep class com.lowwatercounty.game.MainActivity { *; }
-keep class com.lowwatercounty.game.updater.UpdateInstallReceiver { *; }
-keep class com.lowwatercounty.game.ui.** { *; }

# Keep Android Views constructors
-keepclasseswithmembers class * extends android.view.View {
    public <init>(android.content.Context);
    public <init>(android.content.Context, android.util.AttributeSet);
    public <init>(android.content.Context, android.util.AttributeSet, int);
}
