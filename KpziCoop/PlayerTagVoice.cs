using System;
using System.Collections.Generic;
using System.Text.Json;
using Android.Runtime;

namespace KpziCoop;

internal enum PlayerTagVoice : byte
{
    None = 0,
    Mic = 1,
    Speaking = 3,
}

/// <summary>Game-thread roster keyed by SMAPI's sender ID. A duplicate member claim is ambiguous.</summary>
internal sealed class PlayerTagRoster
{
    private readonly Dictionary<long, int> peers = new(CoopSession.MaxRoomPlayers);
    private readonly Dictionary<int, long?> memberOwners = new(CoopSession.MaxRoomPlayers);
    private readonly Dictionary<int, PlayerTagVoice> voices = new(CoopSession.MaxRoomPlayers);

    internal void Identify(long farmerId, int memberId)
    {
        if (peers.TryGetValue(farmerId, out var previous) && previous == memberId)
            return;
        if (previous == 0 && peers.Count >= CoopSession.MaxRoomPlayers - 1)
            return;
        peers[farmerId] = memberId;
        IndexOwners();
    }

    internal void Remove(long farmerId)
    {
        if (peers.Remove(farmerId))
            IndexOwners();
    }

    private void IndexOwners()
    {
        memberOwners.Clear();
        foreach (var (farmer, member) in peers)
            if (!memberOwners.TryAdd(member, farmer))
                memberOwners[member] = null;
    }

    internal PlayerTagVoice ForFarmer(long farmerId) =>
        peers.TryGetValue(farmerId, out var member) && memberOwners.TryGetValue(member, out var owner) &&
        owner == farmerId && voices.TryGetValue(member, out var status) ? status : PlayerTagVoice.None;

    internal void ReadVoices(JsonElement rows)
    {
        voices.Clear();
        foreach (var row in rows.EnumerateArray())
        {
            if (voices.Count == CoopSession.MaxRoomPlayers - 1)
                break;
            if (row.ValueKind != JsonValueKind.Array || row.GetArrayLength() != 2 ||
                !row[0].TryGetInt32(out var member) || member <= 0 || !row[1].TryGetInt32(out var flags))
                continue;
            if (flags is (int)PlayerTagVoice.Mic or (int)PlayerTagVoice.Speaking)
                voices[member] = (PlayerTagVoice)flags;
        }
    }

    internal void ClearVoices() => voices.Clear();

    internal void Clear()
    {
        peers.Clear();
        memberOwners.Clear();
        voices.Clear();
    }
}

/// <summary>Reads the existing Android roster without opening a second socket or doing file I/O.</summary>
internal sealed class AndroidPlayerTagBridge : IDisposable
{
    private readonly Java.Lang.Class type;
    private readonly Java.Lang.String code;
    private readonly IntPtr method;
    private readonly JValue[] arguments;

    internal AndroidPlayerTagBridge(CoopSession session)
    {
        using var loader = Android.App.Application.Context.ClassLoader;
        type = Java.Lang.Class.ForName("com.example.kpzi.coop.GameCommsOverlay", true, loader);
        try
        {
            method = JNIEnv.GetStaticMethodID(type.Handle, "nameTagSnapshot", "(Ljava/lang/String;IJJ)Ljava/lang/String;");
            if (method == IntPtr.Zero)
                throw new MissingMethodException("Android player tag snapshot");
            code = new Java.Lang.String(session.code);
            arguments = new[] { new JValue(code), new JValue(session.memberId), new JValue(session.createdAt), new JValue(0L) };
        }
        catch
        {
            type.Dispose();
            throw;
        }
    }

    internal string? Read(long revision)
    {
        arguments[3] = new JValue(revision);
        var result = JNIEnv.CallStaticObjectMethod(type.Handle, method, arguments);
        return result == IntPtr.Zero ? null : JNIEnv.GetString(result, JniHandleOwnership.TransferLocalRef);
    }

    public void Dispose()
    {
        code.Dispose();
        type.Dispose();
    }
}
