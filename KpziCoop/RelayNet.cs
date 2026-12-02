// Kpzi Co-op relay transport (no game dependencies, shared with the headless test).
// Frames: 0x4B type ... — see kpzi-coop-relay/server.mjs for the table.
// Transport: UDP to <relay>:24650 first; if the relay does not answer within a few seconds
// (mobile network or VPS provider dropping UDP) the same frames go over
// wss://<domain>/api/coop/ws (one binary WebSocket message per frame).
using System;
using System.Collections.Concurrent;
using System.Net;
using System.Net.Sockets;
using System.Net.WebSockets;
using System.Text;
using System.Threading;
using System.Threading.Tasks;

namespace KpziCoop
{
    public static class RelayProto
    {
        public const byte Magic = 0x4B;
        public const byte HostHello = 0x01, ClientHello = 0x02, Data = 0x10, HData = 0x11, Keepalive = 0x20, Close = 0x30, RoomClosed = 0x3F;
        public const byte HostOk = 0x81, ClientOk = 0x82, SessionOpen = 0x83, Err = 0x84, KeepaliveAck = 0xA0;

        public static IPEndPoint Resolve(string host, int port)
        {
            if (IPAddress.TryParse(host, out var ip)) return new IPEndPoint(ip, port);
            foreach (var a in Dns.GetHostAddresses(host))
                if (a.AddressFamily == AddressFamily.InterNetwork) return new IPEndPoint(a, port);
            throw new Exception("relay host has no IPv4 address");
        }

        public static byte[] Hello(byte type, string token)
        {
            var t = Encoding.ASCII.GetBytes(token);
            var b = new byte[2 + t.Length];
            b[0] = Magic; b[1] = type; Buffer.BlockCopy(t, 0, b, 2, t.Length);
            return b;
        }
    }

    public enum RelayState { Idle, Connecting, Connected, HostOffline, RoomFull, BadToken, Closed, Error }

    public sealed class RelayConfig
    {
        public string Host = "";
        public int Port;
        public string WsUrl = "";
        /// <summary>"auto" (UDP then WebSocket), "udp" or "ws".</summary>
        public string Transport = "auto";
    }

    /// <summary>One link to the relay; frames in, frames out.</summary>
    public abstract class RelayLink : IDisposable
    {
        public Action<byte[], int>? OnFrame;
        public abstract string Name { get; }
        public abstract void Send(byte[] buf, int off, int len);
        public abstract void Dispose();
    }

    public sealed class UdpLink : RelayLink
    {
        private readonly Socket sock;
        private readonly IPEndPoint relay;
        private volatile bool running = true;
        public override string Name => "udp";

        public UdpLink(string host, int port)
        {
            relay = RelayProto.Resolve(host, port);
            sock = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
            sock.Bind(new IPEndPoint(IPAddress.Any, 0));
            new Thread(Loop) { IsBackground = true, Name = "kpzi-udp-link" }.Start();
        }

        private void Loop()
        {
            var buf = new byte[2048];
            EndPoint from = new IPEndPoint(IPAddress.Any, 0);
            while (running)
            {
                int n;
                try { n = sock.ReceiveFrom(buf, ref from); }
                catch (SocketException) { if (!running) return; continue; }
                catch (ObjectDisposedException) { return; }
                if (n >= 2 && buf[0] == RelayProto.Magic && from.Equals(relay)) OnFrame?.Invoke(buf, n);
            }
        }

        public override void Send(byte[] buf, int off, int len)
        {
            try { sock.SendTo(buf, off, len, SocketFlags.None, relay); } catch { }
        }

        public override void Dispose() { running = false; try { sock.Dispose(); } catch { } }
    }

    public sealed class WsLink : RelayLink
    {
        private readonly Uri uri;
        private readonly BlockingCollection<byte[]> outbox = new(new ConcurrentQueue<byte[]>(), 4096);
        private readonly CancellationTokenSource cts = new();
        private ClientWebSocket? ws;
        public override string Name => "ws";
        public Action<string>? Log;

        public WsLink(string url)
        {
            uri = new Uri(url);
            Task.Run(RunAsync);
        }

        private async Task RunAsync()
        {
            int backoff = 500;
            while (!cts.IsCancellationRequested)
            {
                try
                {
                    ws = new ClientWebSocket();
                    ws.Options.KeepAliveInterval = TimeSpan.FromSeconds(15);
                    await ws.ConnectAsync(uri, cts.Token).ConfigureAwait(false);
                    backoff = 500;
                    var sender = Task.Run(() => SendLoop(ws));
                    var buf = new byte[4096];
                    while (ws.State == WebSocketState.Open && !cts.IsCancellationRequested)
                    {
                        int total = 0;
                        WebSocketReceiveResult r;
                        do
                        {
                            r = await ws.ReceiveAsync(new ArraySegment<byte>(buf, total, buf.Length - total), cts.Token).ConfigureAwait(false);
                            total += r.Count;
                        } while (!r.EndOfMessage && total < buf.Length);
                        if (r.MessageType == WebSocketMessageType.Close) break;
                        if (total >= 2 && buf[0] == RelayProto.Magic) OnFrame?.Invoke(buf, total);
                    }
                }
                catch (Exception e) { if (!cts.IsCancellationRequested) Log?.Invoke("ws: " + e.Message); }
                try { ws?.Abort(); ws?.Dispose(); } catch { }
                if (cts.IsCancellationRequested) return;
                await Task.Delay(backoff).ConfigureAwait(false);
                backoff = Math.Min(backoff * 2, 8000);
            }
        }

        private void SendLoop(ClientWebSocket sock)
        {
            try
            {
                foreach (var frame in outbox.GetConsumingEnumerable(cts.Token))
                {
                    if (sock.State != WebSocketState.Open) return;
                    sock.SendAsync(new ArraySegment<byte>(frame), WebSocketMessageType.Binary, true, cts.Token).GetAwaiter().GetResult();
                }
            }
            catch { }
        }

        public override void Send(byte[] buf, int off, int len)
        {
            if (ws == null || ws.State != WebSocketState.Open) return; // Lidgren resends what matters
            var copy = new byte[len];
            Buffer.BlockCopy(buf, off, copy, 0, len);
            outbox.TryAdd(copy);
        }

        public override void Dispose() { cts.Cancel(); try { ws?.Abort(); } catch { } }
    }

    /// <summary>Opens UDP first and falls back to WebSocket when the relay stays silent.</summary>
    public sealed class AutoLink : RelayLink
    {
        private readonly RelayConfig cfg;
        private readonly byte[] hello;
        private volatile RelayLink current;
        private volatile bool answered;
        private readonly Action<string> log;
        public override string Name => current.Name;

        public AutoLink(RelayConfig cfg, byte[] hello, Action<string> log)
        {
            this.cfg = cfg; this.hello = hello; this.log = log;
            if (cfg.Transport == "ws") { current = MakeWs(); return; }
            current = new UdpLink(cfg.Host, cfg.Port);
            current.OnFrame = Frame;
            if (cfg.Transport == "auto") new Thread(Probe) { IsBackground = true, Name = "kpzi-link-probe" }.Start();
        }

        private RelayLink MakeWs() { var w = new WsLink(cfg.WsUrl) { Log = log }; w.OnFrame = Frame; return w; }

        private void Frame(byte[] buf, int n) { answered = true; OnFrame?.Invoke(buf, n); }

        private void Probe()
        {
            for (int i = 0; i < 12 && !answered; i++) { current.Send(hello, 0, hello.Length); Thread.Sleep(250); }
            if (answered || string.IsNullOrEmpty(cfg.WsUrl)) return;
            log("relay did not answer over UDP, switching to WebSocket");
            var old = current;
            current = MakeWs();
            old.Dispose();
        }

        public override void Send(byte[] buf, int off, int len) => current.Send(buf, off, len);
        public override void Dispose() => current.Dispose();
    }

    /// <summary>
    /// Host side: one link to the relay and, per remote player (session id), a local UDP socket
    /// that talks to the game's Lidgren server on 127.0.0.1:24642. The game sees each friend as
    /// a separate 127.0.0.1:port peer.
    /// </summary>
    public sealed class HostTunnel : IDisposable
    {
        private readonly RelayLink link;
        private readonly string token;
        private readonly IPEndPoint game;
        private readonly ConcurrentDictionary<uint, Session> sessions = new();
        private readonly Action<string> log;
        private volatile bool running = true;
        public volatile RelayState State = RelayState.Connecting;
        public int SessionCount => sessions.Count;
        public string Transport => link.Name;

        private sealed class Session { public uint Sid; public Socket Sock = null!; public long Seen; }

        public HostTunnel(RelayConfig cfg, string token, int gamePort = 24642, Action<string>? log = null)
        {
            this.token = token;
            this.log = log ?? (_ => { });
            game = new IPEndPoint(IPAddress.Loopback, gamePort);
            link = new AutoLink(cfg, RelayProto.Hello(RelayProto.HostHello, token), this.log);
            link.OnFrame = OnRelayFrame;
        }

        public void Start() => new Thread(KeepAliveLoop) { IsBackground = true, Name = "kpzi-host-ka" }.Start();

        private void KeepAliveLoop()
        {
            var hello = RelayProto.Hello(RelayProto.HostHello, token);
            int tick = 0;
            while (running)
            {
                try
                {
                    if (State == RelayState.Closed || State == RelayState.BadToken) { Thread.Sleep(1000); continue; }
                    if (State != RelayState.Connected || tick % 5 == 0) link.Send(hello, 0, hello.Length);
                    var now = Environment.TickCount64;
                    foreach (var kv in sessions)
                        if (now - kv.Value.Seen > 120_000) DropSession(kv.Key, notifyRelay: true);
                }
                catch (Exception e) { log("host keepalive: " + e.Message); }
                tick++;
                Thread.Sleep(1000);
            }
        }

        private void OnRelayFrame(byte[] buf, int n)
        {
            switch (buf[1])
            {
                case RelayProto.HostOk: if (State != RelayState.Closed) State = RelayState.Connected; break;
                case RelayProto.Err: if (State != RelayState.Closed) State = n > 2 && buf[2] == 4 ? RelayState.Closed : RelayState.BadToken; break;
                case RelayProto.RoomClosed: State = RelayState.Closed; break;
                case RelayProto.SessionOpen: if (n >= 6) GetSession(ReadSid(buf)); break;
                case RelayProto.Close: if (n >= 6) DropSession(ReadSid(buf), notifyRelay: false); break;
                case RelayProto.HData:
                    if (n < 6) break;
                    var s = GetSession(ReadSid(buf));
                    if (s == null) break;
                    s.Seen = Environment.TickCount64;
                    try { s.Sock.SendTo(buf, 6, n - 6, SocketFlags.None, game); } catch (Exception e) { log("to game: " + e.Message); }
                    break;
            }
        }

        private static uint ReadSid(byte[] b) => (uint)(b[2] << 24 | b[3] << 16 | b[4] << 8 | b[5]);

        private Session? GetSession(uint sid)
        {
            if (sessions.TryGetValue(sid, out var s)) return s;
            if (sessions.Count >= 16 || !running) return null;
            var sock = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
            sock.Bind(new IPEndPoint(IPAddress.Loopback, 0));
            s = new Session { Sid = sid, Sock = sock, Seen = Environment.TickCount64 };
            if (!sessions.TryAdd(sid, s)) { sock.Dispose(); return sessions.TryGetValue(sid, out var e) ? e : null; }
            var session = s;
            new Thread(() => SessionLoop(session)) { IsBackground = true, Name = "kpzi-host-s" + sid }.Start();
            log($"player session {sid} opened");
            return s;
        }

        private void SessionLoop(Session s)
        {
            var buf = new byte[2048];
            EndPoint from = new IPEndPoint(IPAddress.Any, 0);
            while (running && sessions.ContainsKey(s.Sid))
            {
                int n;
                try { n = s.Sock.ReceiveFrom(buf, 6, buf.Length - 6, SocketFlags.None, ref from); }
                catch (SocketException) { continue; }
                catch (ObjectDisposedException) { return; }
                buf[0] = RelayProto.Magic; buf[1] = RelayProto.HData;
                buf[2] = (byte)(s.Sid >> 24); buf[3] = (byte)(s.Sid >> 16); buf[4] = (byte)(s.Sid >> 8); buf[5] = (byte)s.Sid;
                link.Send(buf, 0, n + 6);
            }
        }

        private void DropSession(uint sid, bool notifyRelay)
        {
            if (!sessions.TryRemove(sid, out var s)) return;
            try { s.Sock.Dispose(); } catch { }
            if (notifyRelay)
            {
                var b = new byte[] { RelayProto.Magic, RelayProto.Close, (byte)(sid >> 24), (byte)(sid >> 16), (byte)(sid >> 8), (byte)sid };
                link.Send(b, 0, b.Length);
            }
            log($"player session {sid} closed");
        }

        public void Dispose()
        {
            running = false;
            foreach (var kv in sessions) try { kv.Value.Sock.Dispose(); } catch { }
            sessions.Clear();
            link.Dispose();
        }
    }

    /// <summary>
    /// Client side: a local UDP port on 127.0.0.1 that the game's LidgrenClient connects to.
    /// Every datagram is wrapped and sent to the relay, which forwards it to the host phone.
    /// </summary>
    public sealed class ClientProxy : IDisposable
    {
        private readonly RelayLink link;
        private readonly string token;
        private readonly Socket local;
        private readonly Action<string> log;
        private volatile bool running = true;
        private EndPoint? gameEp;
        public volatile RelayState State = RelayState.Connecting;
        public int LocalPort { get; }
        public string Transport => link.Name;

        public ClientProxy(RelayConfig cfg, string token, Action<string>? log = null)
        {
            this.token = token;
            this.log = log ?? (_ => { });
            local = new Socket(AddressFamily.InterNetwork, SocketType.Dgram, ProtocolType.Udp);
            local.Bind(new IPEndPoint(IPAddress.Loopback, 0));
            LocalPort = ((IPEndPoint)local.LocalEndPoint!).Port;
            link = new AutoLink(cfg, RelayProto.Hello(RelayProto.ClientHello, token), this.log);
            link.OnFrame = OnRelayFrame;
        }

        public void Start()
        {
            new Thread(LocalLoop) { IsBackground = true, Name = "kpzi-cli-local" }.Start();
            new Thread(HelloLoop) { IsBackground = true, Name = "kpzi-cli-hello" }.Start();
        }

        public RelayState WaitReady(int timeoutMs)
        {
            var end = Environment.TickCount64 + timeoutMs;
            while (Environment.TickCount64 < end && State == RelayState.Connecting) Thread.Sleep(50);
            return State;
        }

        private void HelloLoop()
        {
            var hello = RelayProto.Hello(RelayProto.ClientHello, token);
            int i = 0;
            while (running)
            {
                if (State == RelayState.Closed) { Thread.Sleep(1000); continue; }
                link.Send(hello, 0, hello.Length);
                Thread.Sleep(State == RelayState.Connected ? 10_000 : (i++ < 30 ? 400 : 3000));
            }
        }

        private void LocalLoop()
        {
            var buf = new byte[2048];
            EndPoint from = new IPEndPoint(IPAddress.Any, 0);
            while (running)
            {
                int n;
                try { n = local.ReceiveFrom(buf, 2, buf.Length - 2, SocketFlags.None, ref from); }
                catch (SocketException) { continue; }
                catch (ObjectDisposedException) { return; }
                gameEp = from;
                buf[0] = RelayProto.Magic; buf[1] = RelayProto.Data;
                link.Send(buf, 0, n + 2);
            }
        }

        private void OnRelayFrame(byte[] buf, int n)
        {
            switch (buf[1])
            {
                case RelayProto.ClientOk: State = RelayState.Connected; break;
                case RelayProto.RoomClosed: State = RelayState.Closed; break;
                case RelayProto.Err:
                    if (State != RelayState.Connected)
                        State = n > 2 ? buf[2] switch { 2 => RelayState.RoomFull, 3 => RelayState.HostOffline, 4 => RelayState.Closed, _ => RelayState.BadToken } : RelayState.Error;
                    break;
                case RelayProto.Data:
                    var ep = gameEp;
                    if (ep != null) try { local.SendTo(buf, 2, n - 2, SocketFlags.None, ep); } catch (Exception e) { log("to game: " + e.Message); }
                    break;
            }
        }

        public void Dispose()
        {
            running = false;
            try { local.Dispose(); } catch { }
            link.Dispose();
        }
    }
}
