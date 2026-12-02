// Kpzi Co-op — SMAPI mod bundled with Kpzi Mod Manager.
// 1) unlocks the hidden mobile co-op menu (and adds the Co-op button to the title screen that is already open),
// 2) host: loads the chosen farm in co-op host mode and bridges 127.0.0.1:24642 through the Kpzi relay,
// 3) friend: opens a local UDP proxy and joins 127.0.0.1:<port> automatically (no IP typing).
// The launch request comes from the app as <external files>/kpzi-coop/session.json (one-shot, consumed here).
// Every step is written to <external files>/kpzi-coop/status.json so the app can show what happened.
using System;
using System.IO;
using System.Collections;
using System.Linq;
using System.Net.Http;
using System.Net.Http.Headers;
using System.Text;
using System.Threading.Tasks;
using System.Reflection;
using System.Text.Json;
using Microsoft.Xna.Framework;
using StardewModdingAPI;
using StardewModdingAPI.Events;
using StardewValley;
using StardewValley.Locations;
using StardewValley.Menus;
using StardewValley.Network;

namespace KpziCoop
{
    public sealed class CoopSession
    {
        public const int MaxRoomPlayers = 16;
        public string role = "";
        public string code = "";
        public string token = "";
        public string relayHost = "";
        public int relayPort;
        public string relayWs = "";
        public string transport = "auto";
        public string saveSlot = "";
        public string roomName = "";
        public bool newFarm;
        public int maxPlayers = 4;
        public long createdAt;
        public string playerName = "";
        public int memberId;
        public bool showPlayerNameTags = true;

        /// <summary>Hand-written parser: does not depend on reflection-based JSON serialization.</summary>
        public static CoopSession Parse(string json)
        {
            using var doc = JsonDocument.Parse(json);
            var r = doc.RootElement;
            string S(string k) => r.TryGetProperty(k, out var v) && v.ValueKind == JsonValueKind.String ? v.GetString() ?? "" : "";
            long L(string k) => r.TryGetProperty(k, out var v) && v.ValueKind == JsonValueKind.Number ? v.GetInt64() : 0;
            return new CoopSession
            {
                role = S("role"), code = S("code"), token = S("token"), relayHost = S("relayHost"), relayPort = (int)L("relayPort"),
                relayWs = S("relayWs"), transport = S("transport"), saveSlot = S("saveSlot"), roomName = S("roomName"),
                newFarm = r.TryGetProperty("newFarm", out var newFarm) && newFarm.ValueKind == JsonValueKind.True,
                maxPlayers = (int)Math.Clamp(L("maxPlayers"), 2, MaxRoomPlayers), createdAt = L("createdAt"), playerName = S("playerName"),
                memberId = (int)Math.Clamp(L("memberId"), 0, int.MaxValue),
                showPlayerNameTags = !r.TryGetProperty("showPlayerNameTags", out var tags) || tags.ValueKind != JsonValueKind.False,
            };
        }
    }

    public sealed class ModEntry : Mod
    {
        public const string Version = "1.2.5";
        private const int MapStarterCabins = 7;
        private static readonly HttpClient RoomApi = new() { Timeout = TimeSpan.FromSeconds(8) };
        private const string RoomApiBase = "https://cyberapi.carwraman.shop/api/coop/rooms/";
        private bool editingNewFarm;
        private bool hostFarmSetup;
        private Multiplayer? hostMultiplayer;
        private int previousPlayerLimit;
        private long nextHeartbeat;
        private Task? heartbeat;
        private string coopDir = "";
        private CoopSession? pending;
        private CoopSession? active;
        private HostTunnel? tunnel;
        private ClientProxy? proxy;
        private int titleTicks;
        private TitleMenu? patchedTitle;
        private string lastState = "loaded";
        private string lastError = "";
        private TitleMenu? waitingTitle;
        private long waitStarted;
        private FarmhandMenu? farmhandMenu;
        private long farmhandSince;
        private long overlayStarted;

        public override void Entry(IModHelper helper)
        {
            // Mods live in <files>/Mods/KpziCoop, the app writes <files>/kpzi-coop/session.json
            coopDir = Path.GetFullPath(Path.Combine(helper.DirectoryPath, "..", "..", "kpzi-coop"));
            Monitor.Log($"Kpzi Co-op {Version} loaded, request folder: {coopDir}", LogLevel.Info);
            WriteStatus("loaded");
            helper.Events.GameLoop.GameLaunched += (_, _) => OnLaunched();
            helper.Events.GameLoop.UpdateTicked += OnUpdateTicked;
            helper.Events.GameLoop.SaveLoaded += (_, _) => OnSaveLoaded();
            TitleMenu.OnCreatedNewCharacter += OnCreatedFarmCharacter;
            helper.Events.GameLoop.ReturnedToTitle += (_, _) => StopNet("returned_to_title");
            helper.Events.Display.Rendered += OnRendered;
            new PlayerNameTags(helper, Monitor, () => active).Subscribe();
        }

        private void OnSaveLoaded()
        {
            if (active == null) return;
            farmhandMenu = null;
            if (active.role == "host") PrepareHostedFarm(active);
            WriteStatus(active.role == "host" ? "host_farm_loaded" : "joined_farm");
            // remember which farmhand this friend is in this room, so the next join picks the same one automatically
            if (active.role != "host")
            {
                try { File.WriteAllText(Path.Combine(coopDir, "farmhand-" + active.code + ".txt"), Game1.player?.Name ?? ""); } catch { }
            }
        }

        private void OnLaunched()
        {
            UnlockCoop();
            TryReadSession("game_launched");
            WriteStatus(pending != null ? "request_found" : "ready_no_request");
        }

        private void UnlockCoop()
        {
            try
            {
                if (!Game1.UnlockedMultiplayer) Game1.UnlockedMultiplayer = true; // persisted by the game (shared prefs "unlocked_multiplayer")
                TitleMenu.numberOfButtons = 3;
            }
            catch (Exception e) { Fail("unlock co-op failed: " + e.Message); }
        }

        /// <summary>The title screen is built before mods run, so add the Co-op button to the open title menu.</summary>
        private void PatchTitleButtons(TitleMenu title)
        {
            if (ReferenceEquals(patchedTitle, title)) return;
            patchedTitle = title;
            try
            {
                UnlockCoop();
                bool hasCoop = title.buttons.Exists(b => b.name == "Co-op");
                if (!hasCoop)
                {
                    title.buttonsToShow = Math.Max(title.buttonsToShow, 3);
                    title.setUpIcons();
                    title.populateClickableComponentList();
                }
                Monitor.Log($"title Co-op button: {(hasCoop ? "already there" : "added")}", LogLevel.Info);
            }
            catch (Exception e) { Fail("add Co-op button failed: " + e.Message); }
        }

        private void TryReadSession(string when)
        {
            var file = Path.Combine(coopDir, "session.json");
            try
            {
                if (!File.Exists(file)) { Monitor.Log($"no co-op request ({when}) at {file}", LogLevel.Trace); return; }
                var json = File.ReadAllText(file);
                // one-shot: a normal game start later must not auto-join again
                File.Move(file, Path.Combine(coopDir, "session.used.json"), overwrite: true);
                var s = CoopSession.Parse(json);
                long age = DateTimeOffset.UtcNow.ToUnixTimeMilliseconds() - s.createdAt;
                if (string.IsNullOrEmpty(s.token) || string.IsNullOrEmpty(s.relayHost) || s.relayPort <= 0) { Fail("co-op request is incomplete"); return; }
                if (age > 15 * 60_000) { Fail($"co-op request expired ({age / 1000}s old)"); return; }
                if (s.code.Length != 6 || !s.code.All(c => c >= '0' && c <= '9')) { Fail("invalid co-op room code"); return; }
                if (s.role == "host" && !s.newFarm && !TryValidateSave(s.saveSlot)) { Fail("co-op save not found"); return; }
                pending = s;
                titleTicks = 0;
                lastError = "";
                Monitor.Log($"co-op request ({when}): {s.role} room {s.code} '{s.roomName}'", LogLevel.Info);
                WriteStatus("request_found");
            }
            catch (Exception e) { Fail("read co-op request: " + e); }
        }

        private void OnUpdateTicked(object? sender, UpdateTickedEventArgs e)
        {
            if (farmhandMenu != null && e.IsMultipleOf(10)) PickFarmhand();
            if (Game1.activeClickableMenu is TitleMenu title)
            {
                PatchTitleButtons(title);
                // the game may already be running when the app starts a co-op game
                if (pending == null && active == null && e.IsMultipleOf(60) && File.Exists(Path.Combine(coopDir, "session.json")))
                    TryReadSession("title_poll");

                if (editingNewFarm && TitleMenu.subMenu == null && !title.transitioningCharacterCreationMenu)
                {
                    if (active is { role: "host" } cancelled) _ = SendRoomSignal(cancelled, "leave");
                    StopNet("farm_creation_cancelled");
                }
                if (pending != null && TitleMenu.subMenu == null)
                {
                    // give the title a moment to finish loading, then take over (ForceSubmenu/SaveGame.Load skip the intro)
                    if (++titleTicks < 30) return;
                    var s = pending; pending = null;
                    try { if (s.role == "host") StartHost(s, title); else StartClient(s, title); }
                    catch (Exception ex) { Fail("co-op start failed: " + ex); StopNet("error"); }
                    return;
                }
            }

            if (waitingTitle != null) PollClient();

            var host = active ?? pending;
            if (host?.role == "host" && tunnel?.State != RelayState.Connected &&
                (heartbeat?.IsCompleted ?? true) && Environment.TickCount64 >= nextHeartbeat)
            {
                nextHeartbeat = Environment.TickCount64 + 12_000;
                heartbeat = SendRoomSignal(host, "heartbeat");
            }
            if (active is { role: "host" } currentHost && Context.IsWorldReady)
            {
                if (!hostFarmSetup) PrepareHostedFarm(currentHost);
                if (currentHost.newFarm && e.IsMultipleOf(120)) RememberCreatedFarm(currentHost);
            }

            // host farm is loaded but the game did not open its server (e.g. the save's options had "offline")
            if (active?.role == "host" && Context.IsWorldReady && Game1.server == null && Game1.IsMasterGame && e.IsMultipleOf(120))
            {
                try
                {
                    Game1.options.enableServer = true;
                    Game1.multiplayerMode = 2;
                    Helper.Reflection.GetField<Multiplayer>(typeof(Game1), "multiplayer").GetValue().StartServer();
                    Monitor.Log("started the co-op server for the loaded farm", LogLevel.Info);
                }
                catch (Exception ex) { Fail("start server: " + ex.Message); }
            }

            if (active?.role == "host" && tunnel == null && Context.IsWorldReady && Game1.IsServer && Game1.server != null)
            {
                tunnel = new HostTunnel(Relay(active), active.token, 24642, m => Monitor.Log(m, LogLevel.Trace));
                tunnel.Start();
                Monitor.Log($"room {active.code} is online through the Kpzi relay", LogLevel.Info);
                Game1.addHUDMessage(new HUDMessage("Online room #" + active.code, HUDMessage.newQuest_type));
                WriteStatus("hosting");
            }

            if (e.IsMultipleOf(300) && active != null) WriteStatus(tunnel != null ? "hosting:" + tunnel.State : proxy != null ? "client:" + proxy.State : lastState);
        }

        private void StartHost(CoopSession s, TitleMenu title)
        {
            active = s;
            ApplyHostCapacity(s.maxPlayers);
            Game1.multiplayerMode = 2;
            if (s.newFarm)
            {
                title.ForceSubmenu(new CharacterCustomization(CharacterCustomization.Source.HostNewFarm, false, null));
                Game1.startingCabins = Math.Min(MapStarterCabins, s.maxPlayers - 1);
                editingNewFarm = true;
                WriteStatus("host_creating_farm");
                return;
            }

            Monitor.Log($"loading {s.saveSlot} as co-op host", LogLevel.Info);
            SaveGame.Load(s.saveSlot);
            Game1.exitActiveMenu();
            WriteStatus("host_loading");
        }

        private void OnCreatedFarmCharacter()
        {
            if (!editingNewFarm || active is not { role: "host", newFarm: true } host) return;
            // The farm chooser can reset this value. TitleMenu raises the event before loading the map.
            Game1.startingCabins = Math.Min(MapStarterCabins, host.maxPlayers - 1);
            editingNewFarm = false;
            WriteStatus("host_loading");
        }

        private void ApplyHostCapacity(int capacity)
        {
            var multiplayer = Helper.Reflection.GetField<Multiplayer>(typeof(Game1), "multiplayer").GetValue();
            if (hostMultiplayer != multiplayer)
            {
                if (hostMultiplayer != null) hostMultiplayer.playerLimit = previousPlayerLimit;
                hostMultiplayer = multiplayer;
                previousPlayerLimit = multiplayer.playerLimit;
            }
            multiplayer.playerLimit = Math.Max(previousPlayerLimit, capacity);
            if (Game1.netWorldState?.Value is { } world)
            {
                world.HighestPlayerLimit = Math.Max(world.HighestPlayerLimit, capacity);
                world.CurrentPlayerLimit = Math.Max(world.CurrentPlayerLimit, capacity);
            }
        }

        private void PrepareHostedFarm(CoopSession host)
        {
            if (hostFarmSetup) return;
            hostFarmSetup = true;
            ApplyHostCapacity(host.maxPlayers);
            if (!host.newFarm) return;
            try
            {
                var farm = Game1.getFarm();
                int current = farm.buildings.Count(building => building.GetIndoors() is Cabin);
                int needed = host.maxPlayers - 1;
                if (current >= needed) return;

                // The stock maps provide at most seven predefined positions. Use the normal building
                // placement rules to fill additional cabins, only on a farm created for this room.
                var back = farm.Map?.GetLayer("Back");
                if (back != null && Game1.buildingData.TryGetValue("Cabin", out var data))
                {
                    for (int y = 3; y + data.Size.Y < back.LayerHeight - 2 && current < needed; y += 2)
                    {
                        for (int x = 3; x + data.Size.X < back.LayerWidth - 2 && current < needed; x += 2)
                        {
                            if (!HasOpenCabinTiles(farm, x, y, data.Size)) continue;
                            if (farm.buildStructure("Cabin", new Vector2(x, y), Game1.player, out _, magicalConstruction: true))
                                current++;
                        }
                    }
                }
                if (current < needed)
                {
                    Monitor.Log($"Placed {current} of {needed} cabins. Build the remaining cabins at Robin's.", LogLevel.Warn);
                    Game1.addHUDMessage(new HUDMessage($"Cabins: {current}/{needed}. Add more at Robin's.", HUDMessage.newQuest_type));
                }
            }
            catch (Exception e)
            {
                Monitor.Log($"Couldn't place all new farm cabins: {e.Message}", LogLevel.Warn);
            }
        }

        private static bool HasOpenCabinTiles(Farm farm, int x, int y, Point size)
        {
            // Check the entrance row too. The standard construction routine does the final check.
            for (int dy = 0; dy <= size.Y; dy++)
            {
                for (int dx = 0; dx < size.X; dx++)
                {
                    var tile = new Vector2(x + dx, y + dy);
                    if (!farm.isBuildable(tile) || farm.terrainFeatures.ContainsKey(tile) ||
                        farm.Objects.ContainsKey(tile)) return false;
                }
            }
            return true;
        }

        private static bool TryValidateSave(string slot)
        {
            if (string.IsNullOrWhiteSpace(slot) || slot is "." or ".." || slot.Contains('/') || slot.Contains('\\')) return false;
            var dir = Path.Combine(Constants.SavesPath, slot);
            return File.Exists(Path.Combine(dir, slot)) && File.Exists(Path.Combine(dir, "SaveGameInfo"));
        }

        private void RememberCreatedFarm(CoopSession s)
        {
            var slot = Constants.SaveFolderName;
            if (slot == null || !TryValidateSave(slot)) return;
            var target = Path.Combine(coopDir, $"farm-{s.code}.txt");
            try
            {
                File.WriteAllText(target + ".tmp", slot);
                File.Move(target + ".tmp", target, overwrite: true);
                s.saveSlot = slot;
                s.newFarm = false;
            }
            catch (IOException) { }
            catch (UnauthorizedAccessException) { }
        }

        private static async Task SendRoomSignal(CoopSession s, string action)
        {
            try
            {
                using var request = new HttpRequestMessage(HttpMethod.Post, RoomApiBase + s.code + "/" + action);
                request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", s.token);
                request.Content = new StringContent("{}", Encoding.UTF8, "application/json");
                using var response = await RoomApi.SendAsync(request).ConfigureAwait(false);
            }
            catch (HttpRequestException) { }
            catch (TaskCanceledException) { }
        }

        private void StartClient(CoopSession s, TitleMenu title)
        {
            active = s;
            proxy = new ClientProxy(Relay(s), s.token, m => Monitor.Log(m, LogLevel.Trace));
            proxy.Start();
            waitingTitle = title;
            waitStarted = Environment.TickCount64;
            Monitor.Log($"joining room {s.code}: local proxy 127.0.0.1:{proxy.LocalPort}", LogLevel.Info);
            WriteStatus("waiting_host");
        }

        // Runs every tick while a friend waits on the title screen: never blocks the game thread.
        private void PollClient()
        {
            if (proxy == null || waitingTitle == null) return;
            var state = proxy.State;
            long waited = Environment.TickCount64 - waitStarted;
            if (state == RelayState.Connected)
            {
                var title = waitingTitle; waitingTitle = null;
                Monitor.Log($"relay connected via {proxy.Transport}, joining host", LogLevel.Info);
                try
                {
                    var multiplayer = Helper.Reflection.GetField<Multiplayer>(typeof(Game1), "multiplayer").GetValue();
                    var client = multiplayer.InitClient(new LidgrenClient("127.0.0.1:" + proxy.LocalPort));
                    var menu = new FarmhandMenu(client);
                    // same as CoopGameMenu.enterIPPressed, but without typing: ForceSubmenu also skips the intro
                    title.ForceSubmenu(menu);
                    menu.exitFunction = title.backButtonPressed;
                    farmhandMenu = menu;
                    farmhandSince = Environment.TickCount64;
                    WriteStatus("joining");
                }
                catch (Exception ex) { Fail("join host failed: " + ex); StopNet("error"); }
                return;
            }
            bool fatal = state is RelayState.RoomFull or RelayState.BadToken or RelayState.Closed;
            if (fatal || waited > 300_000)
            {
                waitingTitle = null;
                Game1.addHUDMessage(new HUDMessage(state == RelayState.RoomFull ? "Room is full" : state == RelayState.Closed ? "Room closed" : "Host did not come online", HUDMessage.error_type));
                Fail(fatal ? "relay: " + state : "host_timeout");
                StopNet(state.ToString());
            }
        }

        /// <summary>The host's farm lists its free farmhand slots; a friend would have to tap one. Pick it automatically (own slot from last time, else a fresh one).</summary>
        private void PickFarmhand()
        {
            var menu = farmhandMenu;
            if (menu == null || active == null) return;
            try
            {
                if (Context.IsWorldReady || menu.client == null || menu.client.readyToPlay) { farmhandMenu = null; return; }
                long waited = Environment.TickCount64 - farmhandSince;
                if (waited > 90_000) { farmhandMenu = null; Fail("farmhand list did not load in time"); return; }
                if (menu.gettingFarmhands || menu.approvingFarmhand) return;
                if (menu.client.connectionMessage != null) { farmhandMenu = null; Fail("host: " + menu.client.connectionMessage); return; }
                var field = typeof(LoadGameMenu).GetField("menuSlots", BindingFlags.Instance | BindingFlags.NonPublic | BindingFlags.Public);
                var slots = (field?.GetValue(menu) as IEnumerable)?.OfType<FarmhandMenu.FarmhandSlot>().ToList() ?? new System.Collections.Generic.List<FarmhandMenu.FarmhandSlot>();
                if (slots.Count == 0) { farmhandMenu = null; Fail("the host's farm has no free farmhand slot"); return; }
                string mineName = "";
                try { mineName = File.ReadAllText(Path.Combine(coopDir, "farmhand-" + active.code + ".txt")).Trim(); } catch { }
                var free = slots.Where(sl => sl.Farmer != null && !sl.BelongsToAnotherPlayer()).ToList();
                var mine = mineName.Length == 0 ? null : free.FirstOrDefault(sl => sl.Farmer.isCustomized.Value && string.Equals(sl.Farmer.Name, mineName, StringComparison.OrdinalIgnoreCase));
                var fresh = free.FirstOrDefault(sl => !sl.Farmer.isCustomized.Value);
                var pick = mine ?? fresh;
                farmhandMenu = null;
                if (pick == null)
                {
                    // only used slots left and none is ours: let the player choose
                    Monitor.Log("no unused farmhand slot, leaving the choice to the player", LogLevel.Info);
                    return;
                }
                Monitor.Log($"auto-picking farmhand slot '{pick.Farmer.Name}' ({(mine != null ? "yours" : "new")})", LogLevel.Info);
                WriteStatus("picking_farmhand");
                pick.Activate();
            }
            catch (Exception ex) { farmhandMenu = null; Fail("pick farmhand: " + ex.Message); }
        }

        /// <summary>Text of the loading screen a friend/host sees instead of the bare title screen, or null when none is needed.</summary>
        private string? OverlayText(out string english)
        {
            english = "";
            if (active == null && pending == null) return null;
            if (Context.IsWorldReady) return null;
            var s = active ?? pending!;
            if (s.role == "host")
            {
                if (pending != null || lastState == "host_loading") { english = $"Opening the farm for room #{s.code}..."; return $"กำลังเปิดฟาร์มสำหรับห้อง #{s.code}…"; }
                return null;
            }
            if (pending != null) { english = $"Preparing room #{s.code}..."; return $"กำลังเตรียมเข้าห้อง #{s.code}…"; }
            if (farmhandMenu != null) { english = "Entering the host's farm..."; return "กำลังเข้าฟาร์มของโฮสต์…"; }
            if (waitingTitle != null)
            {
                if (proxy?.State == RelayState.HostOffline) { english = $"Waiting for the host to open the farm (room #{s.code})..."; return $"กำลังรอโฮสต์เปิดฟาร์ม (ห้อง #{s.code})…"; }
                english = $"Connecting to the host (room #{s.code})..."; return $"กำลังเชื่อมต่อกับโฮสต์ (ห้อง #{s.code})…";
            }
            return null;
        }

        private void DrawOverlay(Microsoft.Xna.Framework.Graphics.SpriteBatch b)
        {
            string? thai = OverlayText(out var english);
            if (thai == null) { overlayStarted = 0; return; }
            if (overlayStarted == 0) overlayStarted = Environment.TickCount64;
            int secs = (int)((Environment.TickCount64 - overlayStarted) / 1000);
            int vw = Game1.uiViewport.Width, vh = Game1.uiViewport.Height;
            b.Draw(Game1.staminaRect, new Rectangle(0, 0, vw, vh), Color.Black * 0.72f);
            var font = Game1.dialogueFont;
            string dots = new string('.', 1 + (int)(Environment.TickCount64 / 400 % 3));
            string line1 = thai, line2 = english;
            Vector2 s1;
            try { s1 = font.MeasureString(line1); }
            catch { line1 = english; line2 = ""; s1 = font.MeasureString(line1); } // the game font has no Thai glyphs: show English only
            string timer = $"{secs}s {dots}";
            var s2 = line2.Length > 0 ? Game1.smallFont.MeasureString(line2) : Vector2.Zero;
            var s3 = Game1.smallFont.MeasureString(timer);
            float w = Math.Max(s1.X, Math.Max(s2.X, s3.X)) + 80, h = s1.Y + (line2.Length > 0 ? s2.Y + 10 : 0) + s3.Y + 70;
            float x = (vw - w) / 2, y = (vh - h) / 2;
            IClickableMenu.drawTextureBox(b, Game1.menuTexture, new Rectangle(0, 256, 60, 60), (int)x, (int)y, (int)w, (int)h, Color.White, 1f, drawShadow: true);
            float cy = y + 30;
            b.DrawString(font, line1, new Vector2(x + (w - s1.X) / 2, cy), Game1.textColor); cy += s1.Y + 10;
            if (line2.Length > 0) { b.DrawString(Game1.smallFont, line2, new Vector2(x + (w - s2.X) / 2, cy), Game1.textColor * 0.8f); cy += s2.Y + 10; }
            b.DrawString(Game1.smallFont, timer, new Vector2(x + (w - s3.X) / 2, cy), Game1.textColor * 0.8f);
        }

        private static RelayConfig Relay(CoopSession s) => new RelayConfig { Host = s.relayHost, Port = s.relayPort, WsUrl = s.relayWs, Transport = string.IsNullOrEmpty(s.transport) ? "auto" : s.transport };

        private void OnRendered(object? sender, RenderedEventArgs e)
        {
            try { DrawOverlay(e.SpriteBatch); } catch (Exception ex) { if (!overlayFailed) { overlayFailed = true; Monitor.Log("overlay: " + ex.Message, LogLevel.Trace); } }
        }
        private bool overlayFailed;

        private void StopNet(string why)
        {
            if (hostMultiplayer != null) hostMultiplayer.playerLimit = previousPlayerLimit;
            hostMultiplayer = null;
            hostFarmSetup = false;
            tunnel?.Dispose(); tunnel = null;
            proxy?.Dispose(); proxy = null;
            waitingTitle = null;
            editingNewFarm = false;
            nextHeartbeat = 0;
            if (active != null) WriteStatus("stopped:" + why);
            active = null;
        }

        private void Fail(string message)
        {
            lastError = message;
            Monitor.Log(message, LogLevel.Warn);
            WriteStatus("error");
        }

        private void WriteStatus(string state)
        {
            lastState = state;
            try
            {
                Directory.CreateDirectory(coopDir);
                using var ms = new MemoryStream();
                using (var w = new Utf8JsonWriter(ms))
                {
                    w.WriteStartObject();
                    w.WriteString("modVersion", Version);
                    w.WriteNumber("gamePid", Environment.ProcessId);
                    w.WriteString("state", state);
                    w.WriteString("error", lastError);
                    w.WriteString("code", active?.code ?? pending?.code ?? "");
                    w.WriteString("role", active?.role ?? pending?.role ?? "");
                    w.WriteBoolean("coopUnlocked", SafeUnlocked());
                    w.WriteNumber("players", Context.IsWorldReady ? 1 + Game1.otherFarmers.Count : 0);
                    w.WriteNumber("sessions", tunnel?.SessionCount ?? 0);
                    w.WriteString("transport", tunnel?.Transport ?? proxy?.Transport ?? "");
                    w.WriteNumber("updatedAt", DateTimeOffset.UtcNow.ToUnixTimeMilliseconds());
                    w.WriteEndObject();
                }
                var status = Path.Combine(coopDir, "status.json");
                File.WriteAllBytes(status + ".tmp", ms.ToArray());
                File.Move(status + ".tmp", status, overwrite: true);
            }
            catch { }
        }

        private static bool SafeUnlocked() { try { return Game1.UnlockedMultiplayer; } catch { return false; } }
    }
}
