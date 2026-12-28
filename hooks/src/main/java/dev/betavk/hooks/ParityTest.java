package dev.betavk.hooks;

import dev.betavk.hooks.world.GenPool;
import dev.betavk.platform.Display;
import net.minecraft.client.Minecraft;

import java.util.Arrays;

/**
 * -Dbetavk.test=parity: what every version must do like Beta 1.7.3. Chunks made by the background generator are compared block for block with the
 * game's own, then the player flies over new terrain while speed, generation and fog are recorded.
 */
final class ParityTest {
    private ParityTest() {
    }

    private static final int COMPARE_AT = 200, FLY_AT = 400, FLY_FRAMES = 2400;
    private static int frame;
    private static long last;
    private static final long[] times = new long[FLY_FRAMES];
    private static double x, z;

    private static volatile long frameStarted;
    private static final java.util.Map<String, Integer> stalls = new java.util.concurrent.ConcurrentHashMap<>();

    /** While a frame is over 50 ms late, notes where the game thread is, so a slow version says why. */
    private static void watch(Thread game) {
        Thread t = new Thread(() -> {
            while (true) {
                try {
                    Thread.sleep(5);
                } catch (InterruptedException e) {
                    return;
                }
                long since = frameStarted;
                if (since == 0 || System.nanoTime() - since < 50_000_000L) continue;
                StringBuilder where = new StringBuilder();
                int taken = 0;
                for (StackTraceElement e : game.getStackTrace()) {
                    if (e.getClassName().startsWith("java.") || e.getClassName().startsWith("jdk.")) continue;
                    where.append(e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1)).append('.').append(e.getMethodName()).append(' ');
                    if (++taken == 4) break;
                }
                stalls.merge(where.toString(), 1, Integer::sum);
            }
        }, "parity watch");
        t.setDaemon(true);
        t.start();
    }

    static void frame(Minecraft mc) {
        try {
            if (++frame == 5) {
                mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
                mc.gameSettings.difficulty = 0;
                String world = "parity" + System.currentTimeMillis() % 1000000;
                McCompat.startWorldCompat(mc, world, world, 1337L);
                mc.displayGuiScreen(null);
            }
            if (mc.thePlayer == null || frame < 10) return;
            McCompat.setWorldTime(mc.theWorld, 6000L);
            var p = mc.thePlayer;
            p.health = 20;
            if (frame == COMPARE_AT) {
                compare(mc);
                x = p.posX;
                z = p.posZ;
            }
            if (frame == FLY_AT - 1) watch(Thread.currentThread());
            if (frame < FLY_AT) return;
            int i = frame - FLY_AT;
            long now = System.nanoTime();
            if (i > 0 && i <= FLY_FRAMES) times[i - 1] = now - last;
            last = now;
            frameStarted = i < FLY_FRAMES ? now : 0;
            if (i < FLY_FRAMES) {
                x += 0.5;
                p.setPosition(x, 110, z);
                p.motionX = p.motionY = p.motionZ = 0;
                p.rotationYaw = p.prevRotationYaw = 270;
                p.rotationPitch = p.prevRotationPitch = 20;
            }
            if (i == FLY_FRAMES - 1) Display.captureNextFrame(System.getProperty("betavk.test.dir", "/tmp") + "/parity.png");
            if (i == FLY_FRAMES + 2) saved(mc);
            if (i == FLY_FRAMES + 5) report(mc);
        } catch (Throwable t) {
            System.out.println("FAIL " + t);
            t.printStackTrace();
            System.exit(1);
        }
    }

    /** Far from anything loaded, so both sides start from nothing. The game's generator does not populate or light neighbours here. */
    private static void compare(Minecraft mc) {
        long seed = McCompat.worldSeed(mc.theWorld);
        var own = new net.minecraft.src.ChunkProviderGenerate(mc.theWorld, seed);
        int same = 0, different = 0;
        for (int i = 0; i < 24; i++) {
            int cx = 300 + i * 7, cz = -200 + i * 3;
            byte[] made = GenPool.testBlocks(mc.theWorld, seed, cx, cz);
            if (made == null) {
                System.out.println("FAIL no background terrain generation on this version");
                return;
            }
            if (Arrays.equals(made, own.provideChunk(cx, cz).blocks)) same++;
            else different++;
        }
        System.out.println((different == 0 ? "PASS" : "FAIL") + " background chunks match the game's own: " + same + " of " + (same + different));
    }

    /** A full save, then the chunks around the player read back from disk: they must be what is in memory. */
    private static void saved(Minecraft mc) throws Exception {
        var w = mc.theWorld;
        var save = java.util.Arrays.stream(w.getClass().getMethods()).filter(m -> m.getName().equals("saveWorld") && m.getParameterCount() == 2).findFirst().orElse(null);
        if (save == null) return;
        save.invoke(w, true, null);
        var dir = McCompat.saveDirectory(w);
        int cx = (int) Math.floor(mc.thePlayer.posX) >> 4, cz = (int) Math.floor(mc.thePlayer.posZ) >> 4, same = 0, different = 0, missing = 0;
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                var live = w.getChunkFromChunkCoords(cx + dx, cz + dz);
                byte[] disk = dev.betavk.lod.LodChunkSource.testSavedBlocks(dir, cx + dx, cz + dz);
                if (disk == null) missing++;
                else if (Arrays.equals(disk, live.blocks)) same++;
                else different++;
            }
        }
        System.out.println((different == 0 && missing == 0 ? "PASS" : "FAIL") + " distant terrain reads the saved world: " + same + " same, " + different + " different, " + missing + " missing");
    }

    private static void report(Minecraft mc) {
        long[] t = times.clone();
        Arrays.sort(t);
        double total = 0;
        for (long n : t) total += n;
        System.out.printf("PARITY fps %.0f, 99th %.1f ms, worst %.0f ms, frames over 50 ms %d%n", 1e9 * t.length / total, t[t.length * 99 / 100] / 1e6,
                t[t.length - 1] / 1e6, Arrays.stream(t).filter(n -> n > 50_000_000L).count());
        System.out.println("PARITY " + GenPool.stats());
        System.out.println("PARITY meshed " + dev.betavk.hooks.mesh.MeshPool.appliedCount + " sections off the game thread, " + dev.betavk.hooks.mesh.MeshPool.fallbacks + " fallbacks");
        System.out.println("PARITY fog " + MainLoop.fogSeen + " | LOD " + (dev.betavk.lod.LodEngine.isActive(mc) ? "on" : "off"));
        stalls.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(8)
                .forEach(e -> System.out.println("PARITY stall " + e.getValue() + "x " + e.getKey()));
        System.exit(0);
    }
}
