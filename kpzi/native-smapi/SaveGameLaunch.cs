using Android.App;
using HarmonyLib;
using Microsoft.Xna.Framework;
using StardewValley;
using StardewValley.Menus;
using System;

namespace SMAPIGameLoader;

/// <summary>Shares the save-file lease with the Kotlin save manager and opens the game's own editor.</summary>
internal sealed class SaveGameLaunch : IDisposable
{
    internal const string NewFarmExtra = "com.example.kpzi.extra.NEW_FARM";

    private static readonly object LeaseGuard = new();
    private static bool isLeased;
    private Java.IO.RandomAccessFile storage;
    private Java.Nio.Channels.FileLock lease;
    private static int titleTicks;
    private static bool newFarmRequested;

    internal bool OwnsLease => lease != null;

    internal bool Acquire(Activity activity)
    {
        lock (LeaseGuard)
        {
            if (isLeased)
                return false;
            try
            {
                storage = new Java.IO.RandomAccessFile(System.IO.Path.Combine(activity.FilesDir.AbsolutePath, "kpzi-game-save.lock"), "rw");
                lease = storage.Channel.TryLock();
                if (lease != null)
                {
                    isLeased = true;
                    return true;
                }
            }
            catch (Exception error)
            {
                Android.Util.Log.Warn("KpziSaves", error.Message);
            }
            storage?.Close();
            storage?.Dispose();
            storage = null;
            return false;
        }
    }

    internal static void SetUpNewFarm(Harmony harmony)
    {
        try
        {
            var update = AccessTools.Method(typeof(TitleMenu), "update", new[] { typeof(GameTime) });
            harmony.Patch(update, postfix: new HarmonyMethod(typeof(SaveGameLaunch), nameof(OnTitleUpdate)));
            titleTicks = 0;
            newFarmRequested = true;
        }
        catch (Exception error)
        {
            Android.Util.Log.Warn("KpziSaves", "New Game route is unavailable: " + error);
        }
    }

    private static void OnTitleUpdate(TitleMenu __instance)
    {
        if (!newFarmRequested || Game1.activeClickableMenu != __instance ||
            TitleMenu.subMenu != null || __instance.transitioningCharacterCreationMenu || ++titleTicks < 30)
            return;
        newFarmRequested = false;
        try
        {
            Game1.resetPlayer();
            __instance.ForceSubmenu(new CharacterCustomization(CharacterCustomization.Source.NewGame, false, null));
        }
        catch (Exception error)
        {
            // The ordinary New button stays available if a different game build changes the title menu.
            Android.Util.Log.Warn("KpziSaves", "Could not open New Game: " + error);
        }
    }

    public void Dispose()
    {
        lock (LeaseGuard)
        {
            if (lease == null)
                return;
            try
            {
                lease.Release();
                storage.Close();
            }
            finally
            {
                lease.Dispose();
                storage.Dispose();
                lease = null;
                storage = null;
                isLeased = false;
            }
        }
    }
}
