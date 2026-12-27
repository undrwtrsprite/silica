package dev.betavk.hooks;

import dev.betavk.lod.LodEngine;
import dev.betavk.platform.Display;
import net.minecraft.client.Minecraft;

/**
 * -Dbetavk.test=lodfly: waits for the distant terrain to fill in, flies the route once to generate it, then back and forth over it, counting the chunks on screen near the player that show
 * neither the real terrain nor an LOD stand-in (holes of sky). Screenshots along the way. -Dbetavk.test.speed blocks/s (30), -Dbetavk.test.rd chunks (8).
 */
public final class LodFlyTest {
    private LodFlyTest() {
    }

    private static final String DIR = System.getProperty("betavk.test.dir", "/tmp");
    private static final double SPEED = Double.parseDouble(System.getProperty("betavk.test.speed", "30"));
    private static final double ROUTE = 420;   // blocks
    private static final int PASSES = 4;
    private static int pass, midShots, reversingHoles;
    private static final boolean NO_CLIP = McCompat.hasField(net.minecraft.src.Entity.class, "noClip");
    private static final boolean COMPARE = Boolean.getBoolean("betavk.test.compare");
    private static int frame, step, shots, frames, framesWithHoles, worst;
    private static long t0, holesTotal;

    public static void frame(Minecraft mc) {
        if (++frame == 5) {
            mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
            int rd = Integer.getInteger("betavk.test.rd", 8);
            Opts.renderChunks = rd;
            Opts.syncLegacyRenderDistance(mc.gameSettings, rd);
            Opts.lodEnabled = !Boolean.getBoolean("betavk.test.nolod");
            Opts.lodChunks = 48;
            Opts.lodQuality = 2;
            Opts.maxFps = 120;
            mc.gameSettings.difficulty = 0;
            try {
                if (McCompat.hasField(net.minecraft.client.Minecraft.class, "theWorld") && McCompat.hasField(net.minecraft.src.GameSettings.class, "hideGUI")) mc.gameSettings.hideGUI = true;
                McCompat.startWorldCompat(mc, "lodfly", "lodfly", 1337L);
            } catch (Throwable e) {
                throw new IllegalStateException("could not start the world", e);
            }
            mc.displayGuiScreen(null);
            t0 = System.nanoTime();
        }
        if (frame < 6 || mc.theWorld == null || mc.thePlayer == null) return;
        if (mc.currentScreen != null) mc.displayGuiScreen(null);
        try {
            mc.theWorld.setWorldTime(6000L);
        } catch (NoSuchMethodError older) {
            // the oldest versions start in daylight anyway
        }
        if (Boolean.getBoolean("betavk.test.seams")) mc.gameSettings.renderDistance = 2;   // no sky dome, so the background is what shows in a crack
        long now = System.nanoTime();
        double t = (now - t0) / 1e9;
        double x = 0, yaw = 270, pitch = 18, y = 105;
        if (COMPARE && step >= 4) {
            compare(mc, t, now);
            return;
        }
        String at = System.getProperty("betavk.test.at");   // "x,yaw": once the route exists, hold still there and capture
        if (at != null && step == 3) {   // "x,yaw": once settled, creep forward from there, capturing every frame
            String[] a = at.split(",");
            double from = Double.parseDouble(a[0]), turn = Double.parseDouble(a[1]);
            double cx = from + shots * 0.1;
            if (t > 20 && shots < 300) {
                Display.captureNextFrame(DIR + "/film-" + (1000 + shots) + "_" + Math.round(cx * 100) + "_" + (int) turn + ".png");
                shots++;
            }
            if (t > 20 && shots >= 300) System.exit(0);
            place(mc, cx, 105, turn, 18);
            return;
        }
        if (Boolean.getBoolean("betavk.test.cpu") && step >= 1) {
            cpu(mc, now);
            return;
        }
        switch (step) {
            case 0 -> {   // settle
                if (t > 12 && LodEngine.jobsWaiting() == 0 || t > 60) {
                    if (Boolean.getBoolean("betavk.test.exact")) {
                        for (int cx = -18; cx <= 18; cx++) for (int cz = -18; cz <= 18; cz++) mc.theWorld.getChunkFromChunkCoords(cx, cz);
                        System.out.println("[lodfly] " + dev.betavk.lod.LodChunkSource.compareWithReal(mc.theWorld, McCompat.worldSeed(mc.theWorld), 16));
                        System.out.println("PASS compared the stand-in generator with real chunks");
                        System.exit(0);
                    }
                    Display.captureNextFrame(DIR + "/settled.png");
                    next(now);
                }
            }
            case 1 -> {   // a close look at the hand-over ring
                pitch = 35;
                y = 120;
                if (t > 2) {
                    Display.captureNextFrame(DIR + "/ring.png");
                    next(now);
                }
            }
            case 2 -> {   // out once, so that the whole route is generated and saved before anything is counted
                x = 30 * t;
                if (Boolean.getBoolean("betavk.test.order")) {   // while generating: how many chunks are missing nearer than ones already shown
                    x = SPEED * t;
                    int gaps = LodEngine.outOfOrder(mc);
                    frames++;
                    holesTotal += gaps;
                    worst = Math.max(worst, gaps);
                    if (t > ROUTE / SPEED) {
                        System.out.printf("[lodfly] new ground: %.1f chunks missing out of order on average, %d at worst, over %d frames%n", (double) holesTotal / frames, worst, frames);
                        System.out.println("PASS measured load order");
                        System.exit(0);
                    }
                }
                if (t > ROUTE / 30 && !Boolean.getBoolean("betavk.test.order")) next(now);
            }
            case 3 -> {   // passes over that ground: back, out, back, out, counting holes, looking the way we travel
                double leg = ROUTE / SPEED;
                boolean back = pass % 2 == 0;
                boolean reversing = pass >= 2;   // the second pair moves opposite to where it looks: flying backwards
                x = back ? ROUTE - SPEED * t : SPEED * t;
                yaw = back != reversing ? 90 : 270;
                int holes = LodEngine.nearHoles(mc);
                frames++;
                holesTotal += holes;
                worst = Math.max(worst, holes);
                if (holes > 0) {
                    if (reversing) reversingHoles++;
                    framesWithHoles++;
                    if (shots < 4 && t > shots * 0.7) Display.captureNextFrame(DIR + "/hole-" + ++shots + ".png");
                }
                if (Boolean.getBoolean("betavk.test.film") && frames % 45 == 0) Display.captureNextFrame(DIR + "/film-" + frames + "_" + Math.round(x * 100) + "_" + (int) yaw + ".png");
                if (t > leg * 0.5 && midShots == pass) Display.captureNextFrame(DIR + "/pass-" + ++midShots + ".png");
                if (t > leg) {
                    if (++pass < PASSES) {
                        t0 = now;
                    } else {
                        System.out.printf("[lodfly] %d passes over generated ground: %d of %d frames had holes, %.1f chunks on average, %d at worst%n", PASSES, framesWithHoles, frames, (double) holesTotal / frames, worst);
                        System.out.println((worst <= 1 ? "PASS " : "FAIL ") + "no holes of sky near the player flying back and forth (worst " + worst + " chunks)");
                        System.out.printf("[lodfly] of those, %d frames with holes were while flying backwards%n", reversingHoles);
                        next(now);
                    }
                }
            }
            default -> {
                if (t > 1) System.exit(0);
            }
        }
        place(mc, x, y, yaw, pitch);
    }

    private static long cpu0, mark;
    private static int ticks;

    /** -Dbetavk.test.cpu=true: processor cores kept busy and frame rate, standing still and then flying into new ground. */
    private static void cpu(Minecraft mc, long now) {
        var os = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
        double t = (now - t0) / 1e9, x = 0;
        ticks++;
        if (step == 1 && t > 5 && mark == 0 || step == 2 && mark == 0) {
            mark = now;
            cpu0 = os.getProcessCpuTime();
            ticks = 0;
        }
        if (step == 2) x = SPEED * t;
        if (mark != 0 && (step == 1 && t > 20 || step == 2 && t > 20)) {
            double wall = (now - mark) / 1e9;
            System.out.printf("[lodfly] %s: %.2f cores busy, %.0f fps, %.2f ms of processor time per frame%n", step == 1 ? "standing still" : "flying into new ground",
                    (os.getProcessCpuTime() - cpu0) / 1e9 / wall, ticks / wall, (os.getProcessCpuTime() - cpu0) / 1e6 / Math.max(1, ticks));
            mark = 0;
            if (step == 2) {
                System.out.println("[lodfly] " + dev.betavk.hooks.world.GenPool.stats());
                System.out.println("PASS measured processor use");
                System.exit(0);
            }
            next(now);
        }
        place(mc, x, 105, 270, 18);
    }

    /** -Dbetavk.test.compare=true: the same view as LOD only (render distance 4) and as fully built chunks, to judge how the stand-ins look. */
    private static void compare(Minecraft mc, double t, long now) {
        switch (step) {
            case 4 -> {
                radius(mc, 4, true);
                next(now);
            }
            case 5 -> {
                if (t > 25 && LodEngine.jobsWaiting() == 0 || t > 60) {
                    Display.captureNextFrame(DIR + "/as-lod.png");
                    next(now);
                }
            }
            case 6 -> {
                if (t > 1) {
                    radius(mc, 24, false);
                    next(now);
                }
            }
            case 7 -> {
                if (t > 45) {
                    Display.captureNextFrame(DIR + "/as-real.png");
                    System.out.println("PASS captured the same view as LOD and as real chunks");
                    next(now);
                }
            }
            default -> {
                if (t > 1) System.exit(0);
            }
        }
        place(mc, 0, 100, 270, 20);
    }

    private static void radius(Minecraft mc, int chunks, boolean lod) {
        Opts.renderChunks = chunks;
        Opts.lodEnabled = lod;
        Opts.syncLegacyRenderDistance(mc.gameSettings, chunks);
        mc.renderGlobal.loadRenderers();
    }

    private static void place(Minecraft mc, double x, double y, double yaw, double pitch) {
        var p = mc.thePlayer;
        if (NO_CLIP) p.noClip = true;
        p.motionX = p.motionY = p.motionZ = 0;
        p.setPosition(x, y, 0);
        p.prevPosX = p.lastTickPosX = x;
        p.prevPosY = p.lastTickPosY = y;
        p.prevPosZ = p.lastTickPosZ = 0;
        p.rotationYaw = p.prevRotationYaw = (float) yaw;
        p.rotationPitch = p.prevRotationPitch = (float) pitch;
    }

    private static void next(long now) {
        step++;
        t0 = now;
    }
}
