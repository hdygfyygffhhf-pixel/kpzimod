#!/usr/bin/env python3
# SPDX-License-Identifier: GPL-3.0-only
# Kpzi Mod Manager: applies Kpzi modifications to NRTnarathip/SMAPILoader (GPL-3.0) at build time.
# Modified by Kpzi, 2026-11-26..2026-11-27. The resulting changes are listed in MODIFICATIONS.md.
"""Prepare a scratch copy of SMAPILoader 1.1.7 for the Kpzi APK build."""

import argparse
import re
import shutil
import zipfile
from pathlib import Path
from xml.etree import ElementTree as ET

ANDROID = "{http://schemas.android.com/apk/res/android}"
APP_ID = "com.aistudio.kpzimodmanager.svkpmz"
# These Java libraries are already included at the same or newer version by the
# pinned .NET Android bindings. Keep a single implementation in the APK.
NATIVE_UI_DEPENDENCIES = re.compile(
    r"(?:annotations|annotation-jvm|appcompat|appcompat-resources|collection-jvm|concurrent-futures|"
    r"core-common|core-runtime|cursoradapter|customview|drawerlayout|emoji2|emoji2-views-helper|fragment|interpolator|"
    r"lifecycle-common-jvm|lifecycle-process|loader|"
    r"lifecycle-viewmodel-savedstate|listenablefuture|profileinstaller|savedstate|"
    r"resourceinspection-annotation|startup-runtime|tracing|vectordrawable|vectordrawable-animated|versionedparcelable|viewpager)-\d"
)
REPLACED_NATIVE_AARS = (
    "androidx.activity.activity",
    "androidx.annotation.annotation-experimental",
    "androidx.browser.browser",
    "androidx.core.core",
    "androidx.core.core-ktx",
    "androidx.lifecycle.lifecycle-livedata-core",
    "androidx.lifecycle.lifecycle-runtime-android",
    "androidx.lifecycle.lifecycle-viewmodel-android",
    "Xamarin.Google.Guava.ListenableFuture",
    "Xamarin.Kotlin.StdLib",
    "Xamarin.KotlinX.Coroutines.Android",
    "Xamarin.KotlinX.Coroutines.Core.Jvm",
)


def replace_once(path, expression, replacement):
    source = path.read_text(encoding="utf-8-sig")
    if replacement in source:
        return
    text, count = re.subn(expression, replacement, source, count=1)
    if count != 1:
        raise ValueError(f"Unexpected SMAPILoader source for {path.name}")
    path.write_text(text, encoding="utf-8")


def configure(upstream, ui_archive, game_refs):
    loader = upstream / "SMAPIGameLoader"
    shutil.copy2(Path(__file__).with_name("GameHostActivity.cs"), loader)
    shutil.copy2(Path(__file__).with_name("SaveGameLaunch.cs"), loader)
    replace_once(loader / "Launcher/LauncherActivity.cs", r"MainLauncher\s*=\s*true,",
                 "MainLauncher = false,\n    Exported = false,")
    replace_once(
        loader / "Game/SMAPIActivity.cs",
        r'Label = "(?:@string/app_name|Stardew Valley)",\s*'
        r'(?:Exported = false,\s*Process = ":smapi",\s*TaskAffinity = "[^"]+",\s*)?'
        r'Icon = "@drawable/icon",',
        'Label = "Kpzi Mod Manager",\n    Exported = false,\n    Process = ":smapi",\n'
        '    Icon = "@mipmap/kpzi_launcher",',
    )
    replace_once(loader / "Game/SMAPIActivity.cs", r"LaunchMode = LaunchMode\.SingleInstance,",
                 "LaunchMode = LaunchMode.SingleTop,")
    replace_once(
        loader / "Game/EntryGame.cs",
        r"intent.AddFlags\(ActivityFlags.ClearTask\);\s*"
        r"intent.AddFlags\(ActivityFlags.NewTask\);\s*launcherActivity.StartActivity\(intent\);",
        """// Keep gameplay above the Kpzi manager in its task.
        if (launcherActivity.Intent.GetBooleanExtra(SaveGameLaunch.NewFarmExtra, false))
            intent.PutExtra(SaveGameLaunch.NewFarmExtra, true);
        launcherActivity.StartActivity(intent);""",
    )

    shutil.copy2(Path(__file__).with_name("GamePlayBinding.cs"), loader)
    activity = loader / "Game/SMAPIActivity.cs"
    replace_once(activity, r"var args = new object\[\] \{ new string\[\] \{ \} \};",
                 'var args = new object[] { new[] { "--mods-path", Path.Combine(FileTool.ExternalFilesDir, "Mods") } };')
    replace_once(activity, r"    Bundle currentBundle;",
                 "    readonly SaveGameLaunch saveGame = new();\n    readonly GamePlayBinding playtime = new();\n    Bundle currentBundle;")
    replace_once(activity, r"        //ready\s+LaunchGame\(\);", """        if (!saveGame.Acquire(this))
        {
            Android.Widget.Toast.MakeText(this, "Kpzi: Save Manager is busy / กำลังจัดการเซฟเกม", Android.Widget.ToastLength.Long).Show();
            Finish();
            return;
        }
        LaunchGame();""")
    replace_once(activity, r"            Stardew_OnCreate\(\);", """            if (Intent.GetBooleanExtra(SaveGameLaunch.NewFarmExtra, false))
                SaveGameLaunch.SetUpNewFarm(harmony);
            Stardew_OnCreate();""")
    replace_once(activity, r"var err = StartGameWithSMAPI\(\);",
                 "var err = StartGameWithSMAPI();\n        if (err == null) playtime.GameReady(this);")
    replace_once(activity, r"base.OnResume\(\);", "base.OnResume();\n        if (!saveGame.OwnsLease) return;\n        playtime.SetResumed(this, true);")
    replace_once(activity, r'Log.It\("MainActivity.OnPause"\);',
                 'if (!saveGame.OwnsLease) { base.OnPause(); return; }\n        playtime.SetResumed(this, false);\n        Log.It("MainActivity.OnPause");')

    # Managed mod assemblies and their static patches live for the lifetime of :smapi.
    # Tear down that dedicated process only after Android finishes the game activity.
    replace_once(activity, r"    public override void OnWindowFocusChanged", """    protected override void OnDestroy()
    {
        bool ended = saveGame.OwnsLease && IsFinishing && !IsChangingConfigurations;
        playtime.Destroy(this);
        base.OnDestroy();
        if (ended) Android.OS.Process.KillProcess(Android.OS.Process.MyPid());
        else saveGame.Dispose();
    }

    public override void OnRequestPermissionsResult(int requestCode, string[] permissions, Android.Content.PM.Permission[] grantResults)
    {
        base.OnRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == 9137)
            playtime.MicPermissionResult(this, grantResults.Length > 0 && grantResults[0] == Android.Content.PM.Permission.Granted);
    }

    public override void OnWindowFocusChanged""")

    ET.register_namespace("android", ANDROID[1:-1])
    manifest_path = loader / "AndroidManifest.xml"
    manifest = ET.parse(manifest_path)
    manifest.getroot().set("package", APP_ID)
    application = manifest.getroot().find("application")
    application.set(ANDROID + "label", "@string/app_name")
    if ui_archive:
        application.set(ANDROID + "icon", "@mipmap/kpzi_launcher")
        application.set(ANDROID + "roundIcon", "@mipmap/kpzi_launcher_round")
    manifest.write(manifest_path, encoding="utf-8", xml_declaration=True)

    strings_path = loader / "Resources/Values/Strings.xml"
    strings = ET.parse(strings_path)
    strings.getroot().find("string[@name='app_name']").text = "Kpzi Mod Manager"
    strings.write(strings_path, encoding="utf-8", xml_declaration=True)

    project_path = loader / "SMAPIGameLoader.csproj"
    project = ET.parse(project_path)
    properties = project.getroot().find("PropertyGroup")
    for key, value in {
        "ApplicationId": APP_ID,
        "ApplicationDisplayVersion": "1.0.57",
        "ApplicationVersion": "58",
        "AndroidLinkMode": "None",
    }.items():
        prop = properties.find(key)
        if prop is None:
            prop = ET.SubElement(properties, key)
        prop.text = value

    if game_refs:
        for name in ("MonoGame.Framework", "StardewValley", "StardewValley.GameData"):
            file = (game_refs / f"{name}.dll").resolve(strict=True)
            reference = project.getroot().find(f"ItemGroup/Reference[@Include='{name}']")
            reference.find("HintPath").text = str(file)
    restore_tools = project.getroot().find("Target[@Name='RestoreDotnetTools']")
    if restore_tools is not None:
        # Kpzi reads game assets from the installed APK and builds no MonoGame content.
        project.getroot().remove(restore_tools)

    if ui_archive:
        dependencies = upstream / "kpzi-ui"
        dependencies.mkdir(exist_ok=True)
        items = project.getroot().find("ItemGroup[@Label='KpziUi']")
        if items is None:
            items = ET.SubElement(project.getroot(), "ItemGroup", Label="KpziUi")
        else:
            items.clear()
            items.set("Label", "KpziUi")
        with zipfile.ZipFile(ui_archive) as bundle:
            for entry in bundle.infolist():
                name = Path(entry.filename).name
                if name != entry.filename or not name.endswith((".jar", ".aar")):
                    raise ValueError(f"Unexpected UI dependency {entry.filename}")
                if NATIVE_UI_DEPENDENCIES.match(name):
                    continue
                with bundle.open(entry) as source, (dependencies / name).open("wb") as target:
                    shutil.copyfileobj(source, target)
                item_type = "AndroidAarLibrary" if name.endswith(".aar") else "AndroidJavaLibrary"
                ET.SubElement(items, item_type, Include=f"../kpzi-ui/{name}")
        target = project.getroot().find("Target[@Name='SelectKpziJavaLibraries']")
        if target is None:
            target = ET.SubElement(project.getroot(), "Target", Name="SelectKpziJavaLibraries",
                                   BeforeTargets="_ResolveLibraryProjectImports")
            replacements = ET.SubElement(target, "ItemGroup")
            for name in REPLACED_NATIVE_AARS:
                ET.SubElement(replacements, "AndroidAarLibrary",
                              Remove=f"@(AndroidAarLibrary->WithMetadataValue('Filename','{name}'))")
    project.write(project_path, encoding="utf-8", xml_declaration=True)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("upstream", type=Path)
    parser.add_argument("--ui", type=Path)
    parser.add_argument("--game-refs", type=Path)
    args = parser.parse_args()
    configure(args.upstream, args.ui, args.game_refs)
