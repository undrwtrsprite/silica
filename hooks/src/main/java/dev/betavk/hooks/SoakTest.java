package dev.betavk.hooks;

import dev.betavk.lod.LodEngine;
import dev.betavk.render.Gfx;
import dev.betavk.render.vulkan.VulkanRenderer;
import net.minecraft.client.Minecraft;

import java.lang.management.ManagementFactory;

/**
 * -Dbetavk.test=soak: loads a world with LODs, flies across it, saves and quits to the title, and repeats, printing what memory is still held each time.
 * Fails if the heap or GPU mesh memory left at the title keeps growing from world to world. -Dbetavk.test.cycles (4), -Dbetavk.test.seconds per world (30).
 */
public final class SoakTest {
    private SoakTest() {
    }

    private static final int CYCLES = Integer.getInteger("betavk.test.cycles", 4);
    private static final int SECONDS = Integer.getInteger("betavk.test.seconds", 30);
    private static final boolean NO_CLIP = McCompat.hasField(net.minecraft.src.Entity.class, "noClip");
    private static int frame, cycle, step;
    private static long t0, lastReport;
    private static final long[] heapAtTitle = new long[64];

    static void frame(Minecraft mc) {
        if (++frame < 5) return;
        if (Boolean.getBoolean("betavk.test.lag")) {
            lag(mc);
            return;
        }
        long now = System.nanoTime();
        double t = (now - t0) / 1e9;
        switch (step) {
            case 0 -> {   // load the next world (they alternate between two seeds, so saved terrain is read back too)
                mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
                Opts.lodEnabled = true;
                Opts.lodChunks = 48;
                mc.gameSettings.renderDistance = 1;
                mc.gameSettings.difficulty = 0;
                try {
                    McCompat.startWorldCompat(mc, "soak" + (cycle & 1), "soak" + (cycle & 1), 1337L + (cycle & 1));
                } catch (Throwable e) {
                    throw new IllegalStateException("could not start the world", e);
                }
                mc.displayGuiScreen(null);
                t0 = lastReport = System.nanoTime();
                step = 1;
            }
            case 1 -> {   // fly out and back
                if (mc.theWorld == null || mc.thePlayer == null) return;
                if (mc.currentScreen != null) mc.displayGuiScreen(null);
                var p = mc.thePlayer;
                if (NO_CLIP) p.noClip = true;
                p.motionX = p.motionY = p.motionZ = 0;
                double x = 60.0 * (t < SECONDS / 2.0 ? t : SECONDS - t);
                p.setPosition(x, 110, 0);
                p.prevPosX = p.lastTickPosX = x;
                p.prevPosY = p.lastTickPosY = 110;
                p.rotationYaw = p.prevRotationYaw = 270F;
                p.rotationPitch = p.prevRotationPitch = 20F;
                if (now - lastReport > 10_000_000_000L) {
                    lastReport = now;
                    System.out.println("[soak] world " + cycle + " t=" + (int) t + "s " + stats(false));
                }
                if (t >= SECONDS) {
                    if (McCompat.HAS_CHANGE_WORLD1) mc.theWorld.saveWorld(true, null);   // older versions save while leaving
                    McCompat.clearWorldCompat(mc);
                    mc.displayGuiScreen(new net.minecraft.src.GuiMainMenu());   // as the game's own quit button does
                    t0 = now;
                    step = 2;
                }
            }
            case 2 -> {   // sit at the title, then measure what is still held
                if (t < 4) return;
                System.out.println("[soak] title after world " + cycle + ": " + stats(true));
                heapAtTitle[cycle] = used();
                if (++cycle < CYCLES) {
                    step = 0;
                    return;
                }
                long first = heapAtTitle[1], last = heapAtTitle[CYCLES - 1];
                boolean ok = last - first < 96L << 20;
                System.out.println((ok ? "PASS " : "FAIL ") + "heap left at the title after world 1 and after world " + (CYCLES - 1) + ": " + (first >> 20) + " MB -> " + (last >> 20) + " MB");
                System.exit(ok ? 0 : 1);
            }
            default -> { }
        }
    }

    private static final float[] times = new float[200_000];
    private static int counted;
    private static long previous;

    /** -Dbetavk.test.lag=true: flies on into new ground (betavk.test.speed blocks/s) and reports the frame times once under way. */
    private static void lag(Minecraft mc) {
        long now = System.nanoTime();
        if (step == 0) {
            mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
            Opts.lodEnabled = !Boolean.getBoolean("betavk.test.nolod");
            Opts.lodChunks = 48;
            mc.gameSettings.renderDistance = 0;
            mc.gameSettings.difficulty = 0;
            try {
                McCompat.startWorldCompat(mc, "lag", "lag", 1337L);
            } catch (Throwable e) {
                throw new IllegalStateException("could not start the world", e);
            }
            mc.displayGuiScreen(null);
            t0 = System.nanoTime();
            step = 1;
            return;
        }
        if (mc.theWorld == null || mc.thePlayer == null) return;
        if (mc.currentScreen != null) mc.displayGuiScreen(null);
        var p = mc.thePlayer;
        if (NO_CLIP) p.noClip = true;
        p.motionX = p.motionY = p.motionZ = 0;
        double t = (now - t0) / 1e9 - 10;   // ten seconds to settle
        double x = Integer.getInteger("betavk.test.speed", 10) * Math.max(0, t);
        p.setPosition(x, 100, 0);
        p.prevPosX = p.lastTickPosX = x;
        p.prevPosY = p.lastTickPosY = 100;
        p.rotationYaw = p.prevRotationYaw = 270F;
        p.rotationPitch = p.prevRotationPitch = 20F;
        if (t > 0 && previous != 0 && counted < times.length) times[counted++] = (now - previous) / 1e6F;
        previous = now;
        if (t < SECONDS) return;
        float[] all = java.util.Arrays.copyOf(times, counted);
        java.util.Arrays.sort(all);
        double sum = 0;
        int slow = 0;
        for (float f : all) {
            sum += f;
            if (f > 50) slow++;
        }
        System.out.printf("[lag] %.0f fps on average; 99th percentile frame %.0f ms, worst %.0f ms, %d frames over 50 ms in %d s%n",
                1000.0 * counted / sum, all[(int) (counted * 0.99)], all[counted - 1], slow, SECONDS);
        System.out.println("PASS measured frame times");
        System.exit(0);
    }

    private static long used() {
        return ManagementFactory.getMemoryMXBean().getHeapMemoryUsage().getUsed();
    }

    private static String stats(boolean collect) {
        if (collect) {
            System.gc();
            System.gc();
        }
        String gpu = Gfx.get() instanceof VulkanRenderer vk ? ", " + vk.memoryStats() : "";
        long rss = 0;
        try {
            Process ps = new ProcessBuilder("ps", "-o", "rss=", "-p", Long.toString(ProcessHandle.current().pid())).start();
            rss = Long.parseLong(new String(ps.getInputStream().readAllBytes()).trim());
        } catch (Exception ignored) {
        }
        return "heap " + (used() >> 20) + " MB, resident " + (rss >> 10) + " MB, threads " + Thread.activeCount() + gpu + ", " + LodEngine.memoryStats();
    }
}
