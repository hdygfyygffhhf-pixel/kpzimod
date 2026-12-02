using System;
using System.Text.Json;
using Microsoft.Xna.Framework;
using Microsoft.Xna.Framework.Graphics;
using StardewModdingAPI;
using StardewModdingAPI.Events;
using StardewValley;

namespace KpziCoop;

internal sealed class PlayerNameTags
{
    private const string IdentityMessage = "player-name-tag-identity-v1";
    private static readonly string[] RecipientMods = { "Kpzi.Coop" };
    private static readonly Color Background = new(0, 0, 0, 191);
    private static readonly Color Gold = new(255, 211, 91);
    private static readonly Color Green = new(117, 234, 141);
    private static readonly Rectangle LeftEnd = new(0, 0, PlayerTagTextures.Corner, PlayerTagTextures.Height);
    private static readonly Rectangle RightEnd = new(PlayerTagTextures.Corner, 0, PlayerTagTextures.Corner, PlayerTagTextures.Height);
    private readonly IModHelper helper;
    private readonly IMonitor monitor;
    private readonly Func<CoopSession?> currentRoom;
    private readonly PlayerTagRoster roster = new();
    private CoopSession? room;
    private AndroidPlayerTagBridge? bridge;
    private PlayerTagTextures? textures;
    private long revision;
    private bool announced;
    private bool enabled;
    private bool drawingFailed;

    internal PlayerNameTags(IModHelper helper, IMonitor monitor, Func<CoopSession?> currentRoom)
    {
        this.helper = helper;
        this.monitor = monitor;
        this.currentRoom = currentRoom;
    }

    internal void Subscribe()
    {
        helper.Events.GameLoop.UpdateTicked += OnUpdate;
        helper.Events.GameLoop.ReturnedToTitle += (_, _) => Reset(null);
        helper.Events.Multiplayer.PeerConnected += (_, e) => SendIdentity(true, e.Peer.PlayerID);
        helper.Events.Multiplayer.PeerDisconnected += (_, e) =>
        {
            roster.Remove(e.Peer.PlayerID);
            textures?.Forget(e.Peer.PlayerID);
        };
        helper.Events.Multiplayer.ModMessageReceived += OnIdentity;
        helper.Events.Display.RenderedWorld += OnRenderedWorld;
    }

    private void OnUpdate(object? sender, UpdateTickedEventArgs e)
    {
        var next = currentRoom();
        if (!ReferenceEquals(next, room))
            Reset(next);
        if (room == null || room.memberId <= 0 || !Context.IsWorldReady)
            return;
        if (!announced)
        {
            announced = true;
            TryReadBridge(initialize: true);
            SendIdentity(true);
        }
        else if (e.IsMultipleOf(6))
        {
            TryReadBridge(initialize: false);
        }
    }

    private void SendIdentity(bool replyRequested, long? onlyPeer = null)
    {
        if (room == null || room.memberId <= 0 || !Context.IsWorldReady || !Context.IsMultiplayer)
            return;
        helper.Multiplayer.SendMessage(
            new PeerIdentity { Code = room.code, MemberId = room.memberId, ReplyRequested = replyRequested },
            IdentityMessage, modIDs: RecipientMods, playerIDs: onlyPeer is long id ? new[] { id } : null);
    }

    private void OnIdentity(object? sender, ModMessageReceivedEventArgs e)
    {
        if (e.Type != IdentityMessage || !string.Equals(e.FromModID, RecipientMods[0], StringComparison.OrdinalIgnoreCase))
            return;
        var next = currentRoom();
        if (!ReferenceEquals(next, room))
            Reset(next);
        if (room == null || room.memberId <= 0 || e.FromPlayerID == Game1.player?.UniqueMultiplayerID ||
            helper.Multiplayer.GetConnectedPlayer(e.FromPlayerID) == null)
            return;

        PeerIdentity? identity;
        try { identity = e.ReadAs<PeerIdentity>(); }
        catch (Exception) { return; }
        if (identity == null || identity.Code != room.code || identity.MemberId <= 0 || identity.MemberId == room.memberId)
            return;
        roster.Identify(e.FromPlayerID, identity.MemberId);
        if (identity.ReplyRequested)
            SendIdentity(false, e.FromPlayerID);
    }

    private void TryReadBridge(bool initialize)
    {
        try
        {
            if (initialize)
                bridge = new AndroidPlayerTagBridge(room!);
            var value = bridge?.Read(revision);
            if (value == null)
                return;
            if (value.Length == 0)
            {
                revision = 0;
                roster.ClearVoices();
                return;
            }
            using var json = JsonDocument.Parse(value);
            var root = json.RootElement;
            var nextRevision = root.GetProperty("revision").GetInt64();
            var shouldDraw = root.GetProperty("enabled").GetBoolean();
            roster.ReadVoices(root.GetProperty("voices"));
            revision = nextRevision;
            enabled = shouldDraw;
        }
        catch (Exception ex)
        {
            // Builds without the Android bridge can still show participant names.
            bridge?.Dispose();
            bridge = null;
            roster.ClearVoices();
            monitor.Log("Player tag voice state unavailable: " + ex.Message, LogLevel.Trace);
        }
    }

    private void Reset(CoopSession? next)
    {
        bridge?.Dispose();
        bridge = null;
        textures?.Dispose();
        textures = null;
        roster.Clear();
        room = next;
        enabled = next?.showPlayerNameTags ?? false;
        announced = false;
        drawingFailed = false;
        revision = 0;
    }

    private void OnRenderedWorld(object? sender, RenderedWorldEventArgs e)
    {
        if (!enabled || drawingFailed || !Context.IsWorldReady || !Context.IsMultiplayer ||
            !ReferenceEquals(room, currentRoom()) || Game1.currentLocation is not { } location || Game1.player is not { } local)
            return;

        try
        {
            var batch = e.SpriteBatch;
            var viewport = Game1.viewport;
            var scale = 1f / Math.Clamp(Game1.options.zoomLevel, .5f, 2f);
            var hostId = Game1.MasterPlayer?.UniqueMultiplayerID;
            var phase = (Environment.TickCount64 % 1000) * (MathF.PI * 2f / 1000f);
            foreach (var farmer in location.farmers)
            {
                var id = farmer.UniqueMultiplayerID;
                if (id == local.UniqueMultiplayerID)
                    continue;
                if (farmer.hidden.Value || string.IsNullOrWhiteSpace(farmer.Name))
                    continue;
                var sprite = farmer.getLocalPosition(viewport) + farmer.jitter + new Vector2(0f, farmer.yJumpOffset);
                var feet = sprite + new Vector2(Game1.tileSize / 2f, Game1.tileSize);
                if (!IsVisible(feet, viewport.Width, viewport.Height, Game1.tileSize))
                    continue;

                if (textures == null || !ReferenceEquals(textures.Device, batch.GraphicsDevice))
                {
                    textures?.Dispose();
                    textures = new PlayerTagTextures(batch.GraphicsDevice);
                }
                var name = textures.Name(id, farmer.Name);
                var head = new Vector2(feet.X, sprite.Y - 41f);
                DrawTag(batch, textures, name, head, scale, id == hostId, roster.ForFarmer(id), phase);
            }
        }
        catch (Exception ex)
        {
            drawingFailed = true;
            monitor.Log("Player name tags could not draw: " + ex.Message, LogLevel.Warn);
        }
    }

    // A visible sprite (including one partially clipped at the edge) is eligible.
    internal static bool IsVisible(Vector2 feet, int width, int height, int tileSize) =>
        feet.X + tileSize * .5f > 0 && feet.X - tileSize * .5f < width &&
        feet.Y > 0 && feet.Y - tileSize * 1.5f < height;

    private static void DrawTag(SpriteBatch batch, PlayerTagTextures atlas, Texture2D name, Vector2 head,
        float scale, bool host, PlayerTagVoice voice, float phase)
    {
        const int padding = 6;
        const int iconGap = 4;
        const int waveWidth = 10;
        const int height = PlayerTagTextures.Height;
        const int corner = PlayerTagTextures.Corner;
        var mic = voice is PlayerTagVoice.Mic or PlayerTagVoice.Speaking;
        var talking = voice == PlayerTagVoice.Speaking;
        var width = padding * 2 + name.Width +
            (host ? atlas.Crown.Width + iconGap : 0) +
            (mic ? atlas.Mic.Width + iconGap : 0) + (talking ? waveWidth + iconGap : 0);
        var x = head.X - width * scale * .5f;
        var y = head.Y - (height + 5) * scale;

        Draw(batch, atlas.RoundedEnds, LeftEnd, x, y, scale, scale, Background);
        Draw(batch, atlas.Pixel, null, x + corner * scale, y, (width - corner * 2) * scale, height * scale, Background);
        Draw(batch, atlas.RoundedEnds, RightEnd, x + (width - corner) * scale, y, scale, scale, Background);
        var cursor = x + padding * scale;
        if (host)
        {
            Draw(batch, atlas.Crown, null, cursor, y + (height - atlas.Crown.Height) * scale * .5f, scale, scale, Gold);
            cursor += (atlas.Crown.Width + iconGap) * scale;
        }
        Draw(batch, name, null, cursor, y, scale, scale, Color.White);
        cursor += (name.Width + iconGap) * scale;
        if (mic)
        {
            Draw(batch, atlas.Mic, null, cursor, y + (height - atlas.Mic.Height) * scale * .5f, scale, scale, Green);
            cursor += (atlas.Mic.Width + iconGap) * scale;
        }
        if (talking)
        {
            for (var bar = 0; bar < 3; bar++)
            {
                var length = 3f + 6f * (MathF.Sin(phase + bar * 2f) + 1f) * .5f;
                Draw(batch, atlas.Pixel, null, cursor + bar * 3.5f * scale, y + (height - length) * scale * .5f,
                    2f * scale, length * scale, Green);
            }
        }
    }

    private static void Draw(SpriteBatch batch, Texture2D texture, Rectangle? part, float x, float y,
        float scaleX, float scaleY, Color color) =>
        batch.Draw(texture, new Vector2(x, y), part, color, 0f, Vector2.Zero,
            new Vector2(scaleX, scaleY), SpriteEffects.None, 0);

    public sealed class PeerIdentity
    {
        public string Code { get; set; } = "";
        public int MemberId { get; set; }
        public bool ReplyRequested { get; set; }
    }
}
