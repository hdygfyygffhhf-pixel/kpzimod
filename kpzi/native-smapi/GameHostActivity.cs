// SPDX-License-Identifier: GPL-3.0-only
// Kpzi Mod Manager addition to NRTnarathip/SMAPILoader (GPL-3.0). Added 2026-11-26, changed through 2026-11-27.
using Android.App;
using Android.OS;
using Android.Widget;
using SMAPIGameLoader.Tool;
using System;
using System.IO;
using System.IO.Compression;
using System.Security.Cryptography;
using System.Threading.Tasks;
using Xamarin.Essentials;

namespace SMAPIGameLoader;

[Activity(
    Name = "com.example.kpzi.smapi.GameHostActivity",
    Exported = false,
    Process = ":smapi",
    LaunchMode = Android.Content.PM.LaunchMode.SingleTop)]
public sealed class GameHostActivity : Activity
{
    protected override async void OnCreate(Bundle state)
    {
        base.OnCreate(state);
        Platform.Init(this, state);
        ActivityTool.Init(this);
        SetContentView(new TextView(this) { Text = "กำลังเตรียม Stardew Valley และ SMAPI…" });

        try
        {
            if (IntPtr.Size != 8 || !StardewApkTool.IsInstalled || !StardewApkTool.IsGameVersionSupport)
                throw new InvalidOperationException("ต้องใช้ Stardew Valley รุ่นที่รองรับบน Android ARM64");

            var archive = Path.Combine(FilesDir.AbsolutePath, "smapi-runtime.zip");
            await Task.Run(() => PrepareSmapi(archive));
            if (!IsFinishing && !IsDestroyed)
                EntryGame.LaunchGameActivity(this);
        }
        catch (Exception error)
        {
            Android.Util.Log.Error("KpziSmapi", error.ToString());
            if (!IsFinishing && !IsDestroyed)
            {
                new AlertDialog.Builder(this)
                    .SetTitle("เปิด SMAPI ไม่สำเร็จ")
                    .SetMessage(error.Message)
                    .SetPositiveButton("กลับไปที่ Kpzi", (_, _) => Finish())
                    .SetOnCancelListener(new ReturnToManager(this))
                    .Show();
            }
        }
    }

    private static void PrepareSmapi(string archive)
    {
        if (!File.Exists(archive))
            throw new InvalidOperationException("ติดตั้ง SMAPI จาก ZIP ใน Kpzi ก่อนเปิดเกม");

        var folder = GameAssemblyManager.AssembliesDirPath;
        var marker = Path.Combine(Path.GetDirectoryName(archive)!, "smapi-prepared.sha256");
        using var stream = File.OpenRead(archive);
        var digest = Convert.ToHexString(SHA256.HashData(stream));
        if (File.Exists(marker) && File.ReadAllText(marker) == digest &&
            File.Exists(Path.Combine(folder, "StardewModdingAPI.dll")) &&
            File.Exists(Path.Combine(folder, "smapi-internal", "config.json")) &&
            File.Exists(Path.Combine(folder, "smapi-internal", "i18n", "default.json")))
            return;

        // Read and unpack the same snapshot even if a new ZIP is installed while this launches.
        stream.Position = 0;
        Directory.CreateDirectory(folder);
        using var zip = new ZipArchive(stream, ZipArchiveMode.Read);
        zip.ExtractToDirectory(folder, overwriteFiles: true);
        var stagedMarker = marker + ".tmp";
        File.WriteAllText(stagedMarker, digest);
        File.Move(stagedMarker, marker, overwrite: true);
    }

    private sealed class ReturnToManager : Java.Lang.Object, Android.Content.IDialogInterfaceOnCancelListener
    {
        private readonly Activity activity;

        internal ReturnToManager(Activity activity) => this.activity = activity;

        public void OnCancel(Android.Content.IDialogInterface dialog) => activity.Finish();
    }
}
