package dev.betavk.hooks;

import dev.betavk.platform.Display;
import net.minecraft.client.Minecraft;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;

/**
 * -Dbetavk.test=flicker: holds the camera still over loaded ground and looks for pixels that change and then change back, on whichever
 * version is running. Water, fire and clouds move a little; a large share of the screen doing it is light or terrain flickering.
 * -Dbetavk.flicker.move=true walks the camera forward instead and only keeps the pictures.
 */
final class FlickerTest {
    private FlickerTest() {
    }

    private static final String DIR = System.getProperty("betavk.test.dir", "/tmp");
    private static final boolean MOVE = Boolean.getBoolean("betavk.flicker.move");
    /** -Dbetavk.flicker.dusk=true runs the sun down while watching: everything may only get darker, so anything brightening again flickers. */
    private static final boolean DUSK = Boolean.getBoolean("betavk.flicker.dusk");
    private static final int SETTLE = 1500, SHOTS = 12, APART = DUSK ? 24 : 7;
    private static int frame;

    /** -Dbetavk.flicker.start=title or world keeps the very first pictures: the title screen, or the first seconds inside a new world. */
    private static final String START = System.getProperty("betavk.flicker.start", "");

    private static void atStart(Minecraft mc) throws Throwable {
        int first = Integer.getInteger("betavk.flicker.from", START.equals("title") ? 3 : 8), shot = frame - first;
        if (START.equals("world") && frame == 5) {
            mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
            String world = System.getProperty("betavk.flicker.world", "first");
            McCompat.startWorldCompat(mc, world, world, 1337L);
            mc.displayGuiScreen(null);
        }
        int every = Integer.getInteger("betavk.flicker.every", 20), shots = Integer.getInteger("betavk.flicker.shots", SHOTS);
        if (shot >= 0 && shot % every == 0 && shot / every < shots) Display.captureNextFrame(DIR + "/frame-" + (shot / every) + ".png");
        if (shot == shots * every + 10) pressF2(true);
        if (shot == shots * every + 15) pressF2(false);
        if (shot == shots * every + 60) {
            checkF2();
            finish(shots, true);
        }
    }

    /** Alpha makes some worlds winter worlds at random, and falling snow would read as flicker. */
    private static void noSnow(Object world) throws Exception {
        try {
            world.getClass().getField("snowCovered").setBoolean(world, false);
        } catch (NoSuchFieldException laterVersions) {
            // only Alpha has winter worlds
        }
    }

    /** Holds F2 down for a few frames, so the game takes its own screenshot, then checks that picture is not blank. */
    private static void pressF2(boolean down) throws Exception {
        java.lang.reflect.Field f = dev.betavk.platform.Keyboard.class.getDeclaredField("down");
        f.setAccessible(true);
        ((boolean[]) f.get(null))[dev.betavk.platform.Keyboard.KEY_F2] = down;
    }

    private static void checkF2() throws java.io.IOException {
        File home = new File(System.getenv("BETAVK_HOME"), "Library/Application Support/minecraft/screenshots");
        File[] shots = home.listFiles();
        if (shots == null || shots.length == 0) {
            System.out.println("NOTE no screenshot file (this version may have no F2)");
            return;
        }
        File newest = java.util.Arrays.stream(shots).max(java.util.Comparator.comparingLong(File::lastModified)).get();
        BufferedImage img = ImageIO.read(newest);
        java.util.Set<Integer> colours = new java.util.HashSet<>();
        for (int y = 0; y < img.getHeight(); y += 2) for (int x = 0; x < img.getWidth(); x += 2) colours.add(img.getRGB(x, y));
        System.out.println((colours.size() > 50 ? "PASS" : "FAIL") + " screenshot key: " + colours.size() + " colours in " + newest.getName());
    }

    static void frame(Minecraft mc) {
        try {
            if (!START.isEmpty()) {
                ++frame;
                atStart(mc);
                return;
            }
            if (++frame == 5) {
                mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
                mc.gameSettings.difficulty = 0;
                // A copy of a real world can be put in the test folder and named here.
                String world = System.getProperty("betavk.flicker.world", "flicker" + System.currentTimeMillis() % 1000000);
                McCompat.startWorldCompat(mc, world, world, 1337L);
                mc.displayGuiScreen(null);
            }
            if (mc.thePlayer == null || frame < 10) return;
            noSnow(mc.theWorld);
            var p = mc.thePlayer;
            if (System.getProperty("betavk.flicker.world") == null) McCompat.setWorldTime(mc.theWorld, 6000L);   // a real world keeps its own clock
            if (DUSK) McCompat.setWorldTime(mc.theWorld, 11800L + Math.max(0, frame - SETTLE) * 8L);
            mc.gameSettings.viewBobbing = false;
            p.rotationYaw = p.prevRotationYaw = 270;
            p.rotationPitch = p.prevRotationPitch = 20;
            if (MOVE && frame > SETTLE) p.rotationYaw = p.prevRotationYaw = 270 + (frame - SETTLE) * 0.3F;
            p.health = 20;
            // Standing still on its own: holding the player in the air made the camera tremble, which looks like flicker everywhere.
            int shot = frame - SETTLE;
            if (shot >= 0 && shot % APART == 0 && shot / APART < SHOTS) Display.captureNextFrame(DIR + "/frame-" + (shot / APART) + ".png");
            if (frame == SETTLE + SHOTS * APART + 60) finish(SHOTS, MOVE);
        } catch (Throwable t) {
            System.out.println("FAIL " + t);
            t.printStackTrace();
            System.exit(1);
        }
    }

    private static void finish(int count, boolean keepOnly) throws java.io.IOException {
        BufferedImage[] f = new BufferedImage[count];
        for (int i = 0; i < count; i++) f[i] = ImageIO.read(new File(DIR, "frame-" + i + ".png"));
        int w = f[0].getWidth(), h = f[0].getHeight(), flickering = 0;
        BufferedImage map = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
        for (int px = 0; px < w; px++) {
            for (int py = 0; py < h; py++) {
                int turns = 0, last = 0, before = light(f[0].getRGB(px, py));
                for (int i = 1; i < count; i++) {
                    int now = light(f[i].getRGB(px, py)), way = now - before > 12 ? 1 : before - now > 12 ? -1 : 0;
                    if (way != 0) {
                        if (last != 0 && way != last) turns++;
                        last = way;
                        before = now;
                    }
                }
                map.setRGB(px, py, turns >= (DUSK ? 1 : 2) ? 0xFF00FF : (f[0].getRGB(px, py) & 0xFEFEFE) >> 1);
                if (turns >= (DUSK ? 1 : 2)) flickering++;
            }
        }
        ImageIO.write(map, "png", new File(DIR, "flicker.png"));
        // One wrong frame: pixels far from both the frame before and the one after, while those two agree.
        for (int i = 1; i + 1 < count; i++) {
            int blips = 0;
            for (int px = 0; px < w; px += 2) {
                for (int py = 0; py < h; py += 2) {
                    int a = light(f[i - 1].getRGB(px, py)), b = light(f[i].getRGB(px, py)), c = light(f[i + 1].getRGB(px, py));
                    if (Math.abs(a - c) <= 6 && Math.abs(b - a) > 20 && Math.abs(b - c) > 20) blips++;
                }
            }
            double part = 400.0 * blips / (w * h);
            if (part >= 0.2) System.out.printf("BLIP frame-%d %.2f%%%n", i, part);
        }
        double share = 100.0 * flickering / (w * h);
        System.out.printf("%s %.2f%% of the screen flickers%n", keepOnly || share < 1.0 ? "PASS" : "FAIL", share);
        System.exit(keepOnly || share < 1.0 ? 0 : 1);
    }

    private static int light(int rgb) {
        return (((rgb >> 16) & 255) * 3 + ((rgb >> 8) & 255) * 6 + (rgb & 255)) / 10;
    }
}
