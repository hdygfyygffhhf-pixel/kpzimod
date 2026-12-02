// SPDX-License-Identifier: GPL-3.0-only
// Kpzi Mod Manager addition to NRTnarathip/SMAPILoader (GPL-3.0). Added 2026-11-26, changed through 2026-11-27.
using Android.App;
using Android.Content;
using Android.OS;
using System;

namespace SMAPIGameLoader;

// Android also releases the binding when the game process is killed.
internal sealed class GamePlayBinding : Java.Lang.Object, IServiceConnection
{
    private readonly string gameId = Guid.NewGuid().ToString();
    private bool bound;
    private bool ready;
    private bool resumed;
    private bool controlsVisible;

    public void GameReady(Activity game)
    {
        ready = true;
        Update(game);
    }

    public void SetResumed(Activity game, bool value)
    {
        resumed = value;
        Update(game);
    }

    public void Destroy(Activity game)
    {
        SetResumed(game, false);
        if (ready) CallControls(game, "detach");
    }

    public void MicPermissionResult(Activity game, bool allowed) =>
        CallControls(game, allowed ? "micAllowed" : "micDenied");

    private static void CallControls(Activity game, string method)
    {
        try
        {
            using var type = Java.Lang.Class.ForName("com.example.kpzi.coop.GameCommsOverlay", true, game.ClassLoader);
            using var callback = type.GetMethod(method, Java.Lang.Class.FromType(typeof(Activity)));
            callback.Invoke(null, game);
        }
        catch (Exception ex)
        {
            Android.Util.Log.Warn("KpziCoopUi", method + ": " + ex.Message);
        }
    }

    private void Update(Activity game)
    {
        var showControls = ready && resumed;
        if (showControls != controlsVisible)
        {
            controlsVisible = showControls;
            CallControls(game, showControls ? "attach" : "pause");
        }
        if (ready && resumed && !bound)
        {
            using var intent = new Intent();
            intent.SetClassName(game.PackageName, "com.example.kpzi.notifications.PlaytimeTrackingService");
            intent.PutExtra("gameId", gameId);
            bound = game.BindService(intent, this, Bind.AutoCreate);
        }
        else if (bound && !resumed)
        {
            game.UnbindService(this);
            bound = false;
        }
    }

    public void OnServiceConnected(ComponentName name, IBinder service) { }
    public void OnServiceDisconnected(ComponentName name) { }
}
