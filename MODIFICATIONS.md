# Kpzi modifications to NRTnarathip/SMAPILoader (GPL-3.0)

This file preserves the historical integration notes. The current integration is implemented in [kpzi/native-smapi](kpzi/native-smapi/) and the version history is in [CHANGELOG.md](CHANGELOG.md).

Base: https://github.com/NRTnarathip/SMAPILoader at commit 70a24783e3d73b62144afb7076d95920435ad4ba, included unmodified in `SMAPILoader/`.
Modified by Kpzi, 26–27 Nov 2026. `kpzi/native-smapi/configure.py` applies these changes at build time, and `build.sh` runs it on a temporary copy.
Added files: `GameHostActivity.cs` and `GamePlayBinding.cs`, from `kpzi/native-smapi/`. The Kotlin UI is linked in as AAR libraries (the `kpzi-ui` ItemGroup, omitted below).

```diff
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/AndroidManifest.xml after/SMAPIGameLoader/AndroidManifest.xml
--- before/SMAPIGameLoader/AndroidManifest.xml
+++ after/SMAPIGameLoader/AndroidManifest.xml
@@ -1,5 +1,5 @@
-﻿<?xml version="1.0" encoding="utf-8"?>
-<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="abc.smapi.gameloader">
+<?xml version='1.0' encoding='utf-8'?>
+<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="com.aistudio.kpzimodmanager.svkpmz">
 	<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
 	<uses-permission android:name="android.permission.ACCESS_WIFI_STATE" />
 	<uses-permission android:name="android.permission.INTERNET" />
@@ -8,7 +8,7 @@
 	<uses-permission android:name="android.permission.WRITE_EXTERNAL_STORAGE" android:maxSdkVersion="29" />
 
 	<uses-feature android:glEsVersion="0x00020000" android:required="true" />
-	<application android:label="SMAPI Launcher"></application>
+	<application android:label="@string/app_name" android:icon="@mipmap/kpzi_launcher" android:roundIcon="@mipmap/kpzi_launcher_round" />
 	<queries>
 		<package android:name="com.chucklefish.stardewvalley" />
 		<package android:name="com.chucklefish.stardewvalleysamsung" />
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/Game/EntryGame.cs after/SMAPIGameLoader/Game/EntryGame.cs
--- before/SMAPIGameLoader/Game/EntryGame.cs
+++ after/SMAPIGameLoader/Game/EntryGame.cs
@@ -1,4 +1,4 @@
-﻿using Android.App;
+using Android.App;
 using Android.Content;
 using SMAPIGameLoader.Launcher;
 using System;
@@ -51,8 +51,7 @@
     static void StartSMAPIActivity(Activity launcherActivity)
     {
         var intent = new Intent(launcherActivity, typeof(SMAPIActivity));
-        intent.AddFlags(ActivityFlags.ClearTask);
-        intent.AddFlags(ActivityFlags.NewTask);
+        // Keep gameplay above the Kpzi manager in its task.
         launcherActivity.StartActivity(intent);
         launcherActivity.Finish();
     }
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/Game/SMAPIActivity.cs after/SMAPIGameLoader/Game/SMAPIActivity.cs
--- before/SMAPIGameLoader/Game/SMAPIActivity.cs
+++ after/SMAPIGameLoader/Game/SMAPIActivity.cs
@@ -1,4 +1,4 @@
-﻿using Android.App;
+using Android.App;
 using Android.Content;
 using Android.Content.PM;
 using Android.OS;
@@ -19,11 +19,13 @@
 namespace SMAPIGameLoader;
 
 [Activity(
-    Label = "@string/app_name",
-    Icon = "@drawable/icon",
+    Label = "Kpzi Mod Manager",
+    Exported = false,
+    Process = ":smapi",
+    Icon = "@mipmap/kpzi_launcher",
     Theme = "@style/Theme.Splash",
     AlwaysRetainTaskState = true,
-    LaunchMode = LaunchMode.SingleInstance,
+    LaunchMode = LaunchMode.SingleTop,
     ScreenOrientation = ScreenOrientation.SensorLandscape,
     ConfigurationChanges = (ConfigChanges.Keyboard
         | ConfigChanges.KeyboardHidden | ConfigChanges.Orientation
@@ -33,6 +35,7 @@
 {
     public static SMAPIActivity Instance { get; private set; }
 
+    readonly GamePlayBinding playtime = new();
     Bundle currentBundle;
     protected override void OnCreate(Bundle bundle)
     {
@@ -108,6 +111,7 @@
         SetPaddingForMenus();
 
         var err = StartGameWithSMAPI();
+        if (err == null) playtime.GameReady(this);
         if (err != null)
         {
             ToastNotifyTool.Notify("error try run SMAPI: " + err.ToString());
@@ -120,6 +124,7 @@
     {
         Log.It("MainActivity.OnResume");
         base.OnResume();
+        playtime.SetResumed(this, true);
         if (_game1 != null)
             _game1.OnAppResume();
 
@@ -128,6 +133,7 @@
     }
     protected override void OnPause()
     {
+        playtime.SetResumed(this, false);
         Log.It("MainActivity.OnPause");
         if (_game1 != null)
             _game1.OnAppPause();
@@ -135,6 +141,14 @@
         Game1.emergencyBackup();
         base.OnPause();
     }
+    protected override void OnDestroy()
+    {
+        bool ended = IsFinishing && !IsChangingConfigurations;
+        playtime.SetResumed(this, false);
+        base.OnDestroy();
+        if (ended) Android.OS.Process.KillProcess(Android.OS.Process.MyPid());
+    }
+
     public override void OnWindowFocusChanged(bool hasFocus)
     {
         base.OnWindowFocusChanged(hasFocus);
@@ -331,7 +345,7 @@
             var smapi = Assembly.LoadFrom(smapiFilePath);
             var programType = smapi.GetType("StardewModdingAPI.Program");
             var mainMethod = programType.GetMethod("Main", BindingFlags.Static | BindingFlags.Public);
-            var args = new object[] { new string[] { } };
+            var args = new object[] { new[] { "--mods-path", Path.Combine(FileTool.ExternalFilesDir, "Mods") } };
             mainMethod.Invoke(null, args);
         }
         catch (Exception err)
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/GameHostActivity.cs after/SMAPIGameLoader/GameHostActivity.cs
--- before/SMAPIGameLoader/GameHostActivity.cs
+++ after/SMAPIGameLoader/GameHostActivity.cs
@@ -0,0 +1,88 @@
+// SPDX-License-Identifier: GPL-3.0-only
+// Kpzi Mod Manager addition to NRTnarathip/SMAPILoader (GPL-3.0). Added 2026-11-26, changed through 2026-11-27.
+using Android.App;
+using Android.OS;
+using Android.Widget;
+using SMAPIGameLoader.Tool;
+using System;
+using System.IO;
+using System.IO.Compression;
+using System.Security.Cryptography;
+using System.Threading.Tasks;
+using Xamarin.Essentials;
+
+namespace SMAPIGameLoader;
+
+[Activity(
+    Name = "com.example.kpzi.smapi.GameHostActivity",
+    Exported = false,
+    Process = ":smapi",
+    LaunchMode = Android.Content.PM.LaunchMode.SingleTop)]
+public sealed class GameHostActivity : Activity
+{
+    protected override async void OnCreate(Bundle state)
+    {
+        base.OnCreate(state);
+        Platform.Init(this, state);
+        ActivityTool.Init(this);
+        SetContentView(new TextView(this) { Text = "กำลังเตรียม Stardew Valley และ SMAPI…" });
+
+        try
+        {
+            if (IntPtr.Size != 8 || !StardewApkTool.IsInstalled || !StardewApkTool.IsGameVersionSupport)
+                throw new InvalidOperationException("ต้องใช้ Stardew Valley รุ่นที่รองรับบน Android ARM64");
+
+            var archive = Path.Combine(FilesDir.AbsolutePath, "smapi-runtime.zip");
+            await Task.Run(() => PrepareSmapi(archive));
+            if (!IsFinishing && !IsDestroyed)
+                EntryGame.LaunchGameActivity(this);
+        }
+        catch (Exception error)
+        {
+            Android.Util.Log.Error("KpziSmapi", error.ToString());
+            if (!IsFinishing && !IsDestroyed)
+            {
+                new AlertDialog.Builder(this)
+                    .SetTitle("เปิด SMAPI ไม่สำเร็จ")
+                    .SetMessage(error.Message)
+                    .SetPositiveButton("กลับไปที่ Kpzi", (_, _) => Finish())
+                    .SetOnCancelListener(new ReturnToManager(this))
+                    .Show();
+            }
+        }
+    }
+
+    private static void PrepareSmapi(string archive)
+    {
+        if (!File.Exists(archive))
+            throw new InvalidOperationException("ติดตั้ง SMAPI จาก ZIP ใน Kpzi ก่อนเปิดเกม");
+
+        var folder = GameAssemblyManager.AssembliesDirPath;
+        var marker = Path.Combine(Path.GetDirectoryName(archive)!, "smapi-prepared.sha256");
+        using var stream = File.OpenRead(archive);
+        var digest = Convert.ToHexString(SHA256.HashData(stream));
+        if (File.Exists(marker) && File.ReadAllText(marker) == digest &&
+            File.Exists(Path.Combine(folder, "StardewModdingAPI.dll")) &&
+            File.Exists(Path.Combine(folder, "smapi-internal", "config.json")) &&
+            File.Exists(Path.Combine(folder, "smapi-internal", "i18n", "default.json")))
+            return;
+
+        // Read and unpack the same snapshot even if a new ZIP is installed while this launches.
+        stream.Position = 0;
+        Directory.CreateDirectory(folder);
+        using var zip = new ZipArchive(stream, ZipArchiveMode.Read);
+        zip.ExtractToDirectory(folder, overwriteFiles: true);
+        var stagedMarker = marker + ".tmp";
+        File.WriteAllText(stagedMarker, digest);
+        File.Move(stagedMarker, marker, overwrite: true);
+    }
+
+    private sealed class ReturnToManager : Java.Lang.Object, Android.Content.IDialogInterfaceOnCancelListener
+    {
+        private readonly Activity activity;
+
+        internal ReturnToManager(Activity activity) => this.activity = activity;
+
+        public void OnCancel(Android.Content.IDialogInterface dialog) => activity.Finish();
+    }
+}
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/GamePlayBinding.cs after/SMAPIGameLoader/GamePlayBinding.cs
--- before/SMAPIGameLoader/GamePlayBinding.cs
+++ after/SMAPIGameLoader/GamePlayBinding.cs
@@ -0,0 +1,48 @@
+// SPDX-License-Identifier: GPL-3.0-only
+// Kpzi Mod Manager addition to NRTnarathip/SMAPILoader (GPL-3.0). Added 2026-11-26, changed through 2026-11-27.
+using Android.App;
+using Android.Content;
+using Android.OS;
+using System;
+
+namespace SMAPIGameLoader;
+
+// Android also releases the binding when the game process is killed.
+internal sealed class GamePlayBinding : Java.Lang.Object, IServiceConnection
+{
+    private readonly string gameId = Guid.NewGuid().ToString();
+    private bool bound;
+    private bool ready;
+    private bool resumed;
+
+    public void GameReady(Activity game)
+    {
+        ready = true;
+        Update(game);
+    }
+
+    public void SetResumed(Activity game, bool value)
+    {
+        resumed = value;
+        Update(game);
+    }
+
+    private void Update(Activity game)
+    {
+        if (ready && resumed && !bound)
+        {
+            using var intent = new Intent();
+            intent.SetClassName(game.PackageName, "com.example.kpzi.notifications.PlaytimeTrackingService");
+            intent.PutExtra("gameId", gameId);
+            bound = game.BindService(intent, this, Bind.AutoCreate);
+        }
+        else if (bound && !resumed)
+        {
+            game.UnbindService(this);
+            bound = false;
+        }
+    }
+
+    public void OnServiceConnected(ComponentName name, IBinder service) { }
+    public void OnServiceDisconnected(ComponentName name) { }
+}
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/Launcher/LauncherActivity.cs after/SMAPIGameLoader/Launcher/LauncherActivity.cs
--- before/SMAPIGameLoader/Launcher/LauncherActivity.cs
+++ after/SMAPIGameLoader/Launcher/LauncherActivity.cs
@@ -14,7 +14,8 @@
 
 [Activity(
     Label = "SMAPI Launcher",
-    MainLauncher = true,
+    MainLauncher = false,
+    Exported = false,
     Theme = "@style/AppTheme",
     AlwaysRetainTaskState = true,
     LaunchMode = LaunchMode.SingleInstance,
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/Resources/Values/Strings.xml after/SMAPIGameLoader/Resources/Values/Strings.xml
--- before/SMAPIGameLoader/Resources/Values/Strings.xml
+++ after/SMAPIGameLoader/Resources/Values/Strings.xml
@@ -1,4 +1,4 @@
-<?xml version="1.0" encoding="utf-8"?>
+<?xml version='1.0' encoding='utf-8'?>
 <resources>
-  <string name="app_name">SMAPIGameLoader</string>
-</resources>
+  <string name="app_name">Kpzi Mod Manager</string>
+</resources>
\ No newline at end of file
diff -ruN '--exclude=bin' '--exclude=obj' '--exclude=kpzi-ui' before/SMAPIGameLoader/SMAPIGameLoader.csproj after/SMAPIGameLoader/SMAPIGameLoader.csproj
--- before/SMAPIGameLoader/SMAPIGameLoader.csproj
+++ after/SMAPIGameLoader/SMAPIGameLoader.csproj
@@ -1,23 +1,24 @@
-﻿<Project Sdk="Microsoft.NET.Sdk">
+<?xml version='1.0' encoding='utf-8'?>
+<Project Sdk="Microsoft.NET.Sdk">
 	<PropertyGroup>
 		<TargetFramework>net9.0-android</TargetFramework>
 		<OutputType>Exe</OutputType>
-		<ApplicationId>com.companyname.SMAPIGameLoader</ApplicationId>
+		<ApplicationId>com.aistudio.kpzimodmanager.svkpmz</ApplicationId>
 		<SupportedOSPlatformVersion>28.0</SupportedOSPlatformVersion>
 		<AndroidSigningKeyStore>debug.keystore</AndroidSigningKeyStore>
 		<PackageIcon>icon.png</PackageIcon>
-		<Version></Version>
+		<Version />
 
-		<!-- Versions -->
-		<ApplicationDisplayVersion>1.1.7</ApplicationDisplayVersion>
-		<ApplicationVersion>$([System.DateTimeOffset]::Now.ToUnixTimeSeconds())</ApplicationVersion>
+		
+		<ApplicationDisplayVersion>1.0.14</ApplicationDisplayVersion>
+		<ApplicationVersion>15</ApplicationVersion>
 		<AllowUnsafeBlocks>true</AllowUnsafeBlocks>
 
-		<!-- Fix for .NET9 -->
+		
 		<NoWarn>$(NoWarn);CS1705;MSB3277</NoWarn>
 		<GenerateRuntimeConfigurationFiles>false</GenerateRuntimeConfigurationFiles>
 
-	</PropertyGroup>
+	<AndroidLinkMode>None</AndroidLinkMode></PropertyGroup>
 	<PropertyGroup Condition="'$(Configuration)|$(Platform)'=='Release|AnyCPU'">
 		<AndroidPackageFormat>apk</AndroidPackageFormat>
 		<PublishTrimmed>False</PublishTrimmed>
@@ -91,8 +92,4 @@
 			<PackagePath>\</PackagePath>
 		</None>
 	</ItemGroup>
-	<Target Name="RestoreDotnetTools" BeforeTargets="Restore">
-		<Message Text="Restoring dotnet tools" Importance="High" />
-		<Exec Command="dotnet tool restore" />
-	</Target>
-</Project>
\ No newline at end of file
+	<ItemGroup Label="KpziUi"><AndroidAarLibrary Include="../kpzi-ui/embedded-ui-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/navigation-common-2.8.9.aar" /><AndroidAarLibrary Include="../kpzi-ui/navigation-runtime-2.8.9.aar" /><AndroidAarLibrary Include="../kpzi-ui/navigation-common-ktx-2.8.9.aar" /><AndroidAarLibrary Include="../kpzi-ui/navigation-runtime-ktx-2.8.9.aar" /><AndroidAarLibrary Include="../kpzi-ui/navigation-compose-2.8.9.aar" /><AndroidAarLibrary Include="../kpzi-ui/activity-1.10.1.aar" /><AndroidAarLibrary Include="../kpzi-ui/material3-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/coil-compose-2.7.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/coil-compose-base-2.7.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/coil-2.7.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/coil-base-2.7.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/customview-poolingcontainer-1.0.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/core-ktx-1.18.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/material-ripple-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/foundation-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/animation-core-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/animation-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/foundation-layout-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/autofill-1.0.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-geometry-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-tooling-preview-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-util-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-unit-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-text-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-graphics-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/graphics-path-1.0.1.aar" /><AndroidAarLibrary Include="../kpzi-ui/core-1.18.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/savedstate-ktx-1.2.1.aar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-livedata-core-2.8.7.aar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-viewmodel-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-runtime-release.aar" /><AndroidJavaLibrary Include="../kpzi-ui/lifecycle-common-java8-2.8.7.jar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-viewmodel-ktx-2.8.7.aar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-runtime-ktx-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-runtime-compose-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/lifecycle-viewmodel-compose-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/material-icons-extended-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/material-icons-core-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/accompanist-drawablepainter-0.32.0.aar" /><AndroidAarLibrary Include="../kpzi-ui/ui-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/activity-ktx-1.10.1.aar" /><AndroidAarLibrary Include="../kpzi-ui/activity-compose-1.10.1.aar" /><AndroidJavaLibrary Include="../kpzi-ui/room-common-jvm-2.7.0.jar" /><AndroidAarLibrary Include="../kpzi-ui/room-runtime-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/room-ktx-2.7.0.aar" /><AndroidJavaLibrary Include="../kpzi-ui/datastore-preferences-external-protobuf-1.1.7.jar" /><AndroidJavaLibrary Include="../kpzi-ui/datastore-core-okio-jvm-1.1.7.jar" /><AndroidAarLibrary Include="../kpzi-ui/datastore-core-release.aar" /><AndroidJavaLibrary Include="../kpzi-ui/datastore-preferences-proto-1.1.7.jar" /><AndroidAarLibrary Include="../kpzi-ui/datastore-preferences-core-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/datastore-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/datastore-preferences-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/runtime-saveable-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/runtime-release.aar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlinx-coroutines-core-jvm-1.10.2.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlinx-coroutines-android-1.10.2.jar" /><AndroidJavaLibrary Include="../kpzi-ui/moshi-kotlin-1.15.2.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlin-reflect-1.8.21.jar" /><AndroidAarLibrary Include="../kpzi-ui/annotation-experimental-1.4.1.aar" /><AndroidAarLibrary Include="../kpzi-ui/core-viewtree-1.0.0.aar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlinx-serialization-core-jvm-1.6.3.jar" /><AndroidAarLibrary Include="../kpzi-ui/sqlite-framework-release.aar" /><AndroidAarLibrary Include="../kpzi-ui/sqlite-release.aar" /><AndroidJavaLibrary Include="../kpzi-ui/converter-moshi-2.12.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/moshi-1.15.2.jar" /><AndroidJavaLibrary Include="../kpzi-ui/logging-interceptor-4.10.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/retrofit-2.12.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/okhttp-4.12.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlin-stdlib-jdk8-1.9.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/collection-ktx-1.4.4.jar" /><AndroidAarLibrary Include="../kpzi-ui/exifinterface-1.3.7.aar" /><AndroidJavaLibrary Include="../kpzi-ui/okio-jvm-3.9.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlin-stdlib-jdk7-1.9.0.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlin-parcelize-runtime-1.9.22.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlin-android-extensions-runtime-1.9.22.jar" /><AndroidJavaLibrary Include="../kpzi-ui/kotlin-stdlib-2.4.21.jar" /><AndroidJavaLibrary Include="../kpzi-ui/core-3.5.3.jar" /><AndroidJavaLibrary Include="../kpzi-ui/zip4j-2.11.5.jar" /><AndroidJavaLibrary Include="../kpzi-ui/jspecify-1.0.0.jar" /></ItemGroup><Target Name="SelectKpziJavaLibraries" BeforeTargets="_ResolveLibraryProjectImports"><ItemGroup><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.activity.activity'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.annotation.annotation-experimental'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.core.core'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.core.core-ktx'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.lifecycle.lifecycle-livedata-core'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.lifecycle.lifecycle-runtime-android'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','androidx.lifecycle.lifecycle-viewmodel-android'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','Xamarin.Kotlin.StdLib'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','Xamarin.KotlinX.Coroutines.Android'))" /><AndroidAarLibrary Remove="@(AndroidAarLibrary-&gt;WithMetadataValue('Filename','Xamarin.KotlinX.Coroutines.Core.Jvm'))" /></ItemGroup></Target></Project>
\ No newline at end of file
```

## 1.0.11
- Co-op controller, SMAPI/APK diagnostics, conflict analysis and zip-batch name lookups now run off the main thread; relay calls have a 20 s ceiling with a Thai timeout message.

## 1.0.12
- Start button stays disabled until every joined friend pressed "พร้อม" (the relay enforces the same rule: 409 not_ready).
- Friends keep listening for the host's start on any tab, show a full-screen "กำลังเข้าฟาร์ม…" page, and get a heads-up notification when the app is in the background (Android blocks opening the game from there).
- KpziCoop 1.2.0: Thai/English loading overlay while connecting, and the friend's farmhand slot is picked automatically.

## 1.0.13
- The farm picker has a delete button per farm (confirmation dialog). It removes only that farm's folder inside the game's Saves directory (path-checked), and is blocked while the farm's room is open or the game is running a co-op farm.

## 1.0.14
- "มอดของฉัน": every mod can have its own picture. Tap the picture (camera badge) for a bottom sheet: choose from the phone (Android photo picker, no storage permission), or go back to the default. The picture is centre-cropped to a square, shrunk to 384 px and stored as WebP in the app's private storage (`mod-images/`), keyed by the mod UniqueID, so it survives restarts and mod updates and is deleted when the mod is uninstalled. The mod's own folder is never written. If a mod ships `icon.png`/`preview.png`/`thumbnail.png`/`logo.png`/`cover.png` (in its folder or `assets/`), that is shown until the user picks one.
