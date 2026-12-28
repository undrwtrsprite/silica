package dev.betavk.hooks;

import dev.betavk.platform.Mouse;
import net.minecraft.client.Minecraft;
import net.minecraft.src.Material;

import java.io.IOException;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The Discord status add-on: tells the Discord app running on this Mac which version is being played, over its local socket. Nothing else is sent
 * (no server address, no coordinates, no world name). -Dbetavk.discord.app replaces the application id.
 */
final class Discord {
    private static final String APP_ID = System.getProperty("betavk.discord.app", "1586846174894231735");   // Silica's public application id
    private static final long RETRY_MS = 15_000L;
    private static volatile String wanted;   // the status to show, or null to show nothing
    private static Thread worker;

    private Discord() {
    }

    static boolean available() {
        return APP_ID.matches("\\d{5,25}");
    }

    /** Called once a second from the game thread; all socket work happens on a background thread. */
    static void update(Minecraft mc) {
        if (!available()) return;
        String state = !Mods.on("discord") ? null : mc.theWorld == null || mc.thePlayer == null ? "In the menus" : (mc.isMultiplayerWorld() ? "Multiplayer" : "Singleplayer") + " - " + doing(mc);
        wanted = state;
        if (state != null && (worker == null || !worker.isAlive())) {
            worker = new Thread(Discord::run, "silica-discord");
            worker.setDaemon(true);
            worker.start();
        }
    }

    private static final long RECENT_NS = 20_000_000_000L;
    private static long minedAt = -RECENT_NS, builtAt = -RECENT_NS;

    /** What the player is up to, in a word or two. Mining and building stay for a while, so a pause between blocks does not flip the line. */
    private static String doing(Minecraft mc) {
        var p = mc.thePlayer;
        long now = System.nanoTime();
        if (mc.currentScreen == null && McCompat.isTileHit(mc.objectMouseOver)) {
            if (Mouse.isButtonDown(0)) minedAt = now;
            if (Mouse.isButtonDown(1)) builtAt = now;
        }
        if (Commands.isFlying(mc)) return "Flying";
        if (p.isInsideOfMaterial(Material.water)) return "Diving";
        boolean mined = now - minedAt < RECENT_NS, built = now - builtAt < RECENT_NS;
        if (mined && (!built || minedAt >= builtAt)) return "Mining blocks";
        if (built) return "Building";
        if (McCompat.isNether(mc.theWorld)) return "In the Nether";
        if (p.posY < 50.0) return "Caving";
        return McCompat.worldTime(mc.theWorld) % 24000L >= 13000L ? "Surviving the night" : "Exploring";
    }

    private static void run() {
        long started = System.currentTimeMillis() / 1000L;
        while (wanted != null) {
            try (SocketChannel channel = connect()) {
                if (channel != null) {
                    send(channel, 0, "{\"v\":1,\"client_id\":\"" + APP_ID + "\"}");
                    receive(channel);
                    String shown = null;
                    long sentAt = 0L;
                    for (String state = wanted; state != null; state = wanted) {
                        if (!state.equals(shown) && System.currentTimeMillis() - sentAt >= 15_000L) {   // Discord limits how often it may change
                            sentAt = System.currentTimeMillis();
                            send(channel, 1, activity(state, started));
                            receive(channel);
                            shown = state;
                        }
                        Thread.sleep(2000L);
                    }
                    return;   // switched off: closing the socket clears the status
                }
                Thread.sleep(RETRY_MS);   // Discord is not running
            } catch (IOException e) {
                try {
                    Thread.sleep(RETRY_MS);
                } catch (InterruptedException stop) {
                    return;
                }
            } catch (InterruptedException stop) {
                return;
            }
        }
    }

    static String activity(String state, long started) {
        String version = System.getProperty("betavk.version", "").replaceAll("[^A-Za-z0-9._ -]", "");
        if (version.matches("b\\d.*")) version = "Beta " + version.substring(1);
        else if (version.matches("a\\d.*")) version = "Alpha " + version.substring(1);
        else if (version.startsWith("inf-")) version = "Infdev " + version.substring(4);
        else if (version.isEmpty()) version = "Beta 1.7.3";   // the version Silica is built on, when nothing says otherwise
        return "{\"cmd\":\"SET_ACTIVITY\",\"nonce\":\"" + System.nanoTime() + "\",\"args\":{\"pid\":" + ProcessHandle.current().pid()
                + ",\"activity\":{\"details\":\"" + "Minecraft " + version
                + "\",\"state\":\"" + state + "\",\"timestamps\":{\"start\":" + started + "}"
                + ",\"buttons\":[{\"label\":\"Silica website\",\"url\":\"https://silicalauncher.xyz\"}]}}}";
    }

    private static SocketChannel connect() {
        String dir = System.getProperty("betavk.discord.dir", System.getenv().getOrDefault("TMPDIR", "/tmp"));
        for (int i = 0; i < 10; i++) {
            Path socket = Path.of(dir, "discord-ipc-" + i);
            if (!Files.exists(socket)) continue;
            try {
                SocketChannel channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                try {
                    channel.connect(UnixDomainSocketAddress.of(socket));
                    return channel;
                } catch (IOException e) {
                    channel.close();
                }
            } catch (IOException | UnsupportedOperationException ignored) {
            }
        }
        return null;
    }

    /** Discord's frame: opcode and length as little-endian ints, then JSON. */
    private static void send(SocketChannel channel, int op, String json) throws IOException {
        byte[] body = json.getBytes(StandardCharsets.UTF_8);
        ByteBuffer out = ByteBuffer.allocate(8 + body.length).order(ByteOrder.LITTLE_ENDIAN);
        out.putInt(op).putInt(body.length).put(body).flip();
        while (out.hasRemaining()) channel.write(out);
    }

    private static void receive(SocketChannel channel) throws IOException {
        ByteBuffer head = read(channel, 8);
        head.getInt();
        int length = head.getInt();
        if (length < 0 || length > 65536) throw new IOException("bad frame");
        read(channel, length);
    }

    private static ByteBuffer read(SocketChannel channel, int n) throws IOException {
        ByteBuffer in = ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);
        while (in.hasRemaining()) {
            if (channel.read(in) < 0) throw new IOException("closed");
        }
        return in.flip();
    }
}
