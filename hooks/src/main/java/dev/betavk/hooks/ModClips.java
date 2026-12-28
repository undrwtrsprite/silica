package dev.betavk.hooks;

import dev.betavk.platform.Display;
import net.minecraft.client.Minecraft;
import net.minecraft.src.ItemStack;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

/**
 * -Dbetavk.test=modclips: records a short clip of each mod with something to see, as numbered pictures in one folder per mod, for the launcher's
 * Mods page (scripts turn them into looping videos).
 */
final class ModClips {
    /** -Dbetavk.clips=id,id records only those, leaving the other clips as they are. */
    private static final String[] IDS = System.getProperty("betavk.clips", "inventory,pickblock,beds,lods,bettergrass,minimap,commands,chunkanimation,connectedtextures").split(",");
    private static final int SETTLE = 90, LENGTH = 90;
    private static int frame, clip, at = -SETTLE, floor;
    private static long started;

    private ModClips() {
    }

    static void tick(Minecraft mc, String dir) {
        frame++;
        var gs = mc.gameSettings;
        if (frame == 5) {
            mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
            gs.difficulty = 0;
            Opts.showFps = false;
            Opts.lodEnabled = true;
            mc.startWorld("modclips", "modclips", 1337L);
            mc.displayGuiScreen(null);
        }
        if (frame < 10 || mc.thePlayer == null) return;
        mc.guiAchievement = new net.minecraft.src.GuiAchievement(mc);
        mc.theWorld.setWorldTime(3000L + (IDS[Math.min(clip, IDS.length - 1)].equals("commands") ? night : 0));
        var p = mc.thePlayer;
        if (frame < 600) {   // the land and the distant terrain load first
            look(mc, 20.5, 90.0, -10.5, 130.0F, 20.0F);
            return;
        }
        if (clip >= IDS.length) System.exit(0);
        String id = IDS[clip];
        if (at == -SETTLE) setup(mc, id);
        dev.betavk.hooks.mesh.ChunkRise.recordingClock = 1_000_000_000L + frame * 1_000_000_000L / 24;
        boolean airborne = id.equals("lods") || id.equals("minimap") || id.equals("chunkanimation");
        if (airborne != Commands.isFlying(mc)) {   // no gravity, so the camera does not shake
            if (!Commands.enabled(mc)) Commands.toggle(mc);
            Commands.run(mc, "/fly");
            clearChat(mc);
        }
        step(mc, id, at);
        if (at == 0 && !id.equals("commands") && !id.equals("beds") && !id.equals("bettergrass") && !id.equals("lods") && !id.equals("connectedtextures")) clearChat(mc);
        if (at == 0) {
            new File(dir, id).mkdirs();
            started = System.nanoTime();
        }
        if (at >= 0 && at < LENGTH) Display.captureNextFrame(dir + "/" + id + "/" + String.format("%03d", at) + ".png");
        if (at == LENGTH) {
            Mods.enabled.remove("minimap");
            Opts.renderChunks = 0;
            try {
                Files.writeString(new File(dir, id + "/fps.txt").toPath(), String.valueOf(LENGTH / ((System.nanoTime() - started) / 1.0e9)));
            } catch (IOException e) {
                e.printStackTrace();
            }
            if (POINTER.length() > 0) {
                try {
                    Files.writeString(new File(dir, id + "/pointer.txt").toPath(), POINTER);
                } catch (IOException e) {
                    e.printStackTrace();
                }
                POINTER.setLength(0);
            }
            clip++;
            at = -SETTLE;
            return;
        }
        at++;
    }

    private static long night;
    private static final StringBuilder POINTER = new StringBuilder();

    /** Where the pointer drawn over the clip is on each recorded frame: it glides to (x, y) and clicks on frame 40. */
    private static void mouse(int i, double x, double y) {
        double t = Math.min(1.0, Math.max(0.0, (i - 8) / 28.0));
        t = t * t * (3.0 - 2.0 * t);
        if (i < LENGTH) POINTER.append(i).append(' ').append(Math.round(760 + (x - 760) * t)).append(' ').append(Math.round(500 + (y - 500) * t))
                .append(' ').append(i >= 39 && i < 47 ? i - 38 : 0).append('\n');
    }

    private static void clearChat(Minecraft mc) {
        for (var field : mc.ingameGUI.getClass().getDeclaredFields()) {
            if (!java.util.List.class.isAssignableFrom(field.getType())) continue;
            try {
                field.setAccessible(true);
                ((java.util.List<?>) field.get(mc.ingameGUI)).clear();
            } catch (ReflectiveOperationException | UnsupportedOperationException ignored) {
            }
        }
    }

    private static void look(Minecraft mc, double x, double eyeY, double z, float yaw, float pitch) {
        var p = mc.thePlayer;
        p.setPosition(x, eyeY, z);
        p.prevPosX = p.lastTickPosX = p.posX;
        p.prevPosY = p.lastTickPosY = p.posY;
        p.prevPosZ = p.lastTickPosZ = p.posZ;
        p.motionX = p.motionY = p.motionZ = 0.0;
        p.fallDistance = 0.0F;
        p.rotationYaw = p.prevRotationYaw = yaw;
        p.rotationPitch = p.prevRotationPitch = pitch;
    }

    private static final int X = 20, Z = -11;

    /** A flat patch of grass to show things on, at the height of the land there. */
    private static void stage(Minecraft mc) {
        var w = mc.theWorld;
        floor = 72;
        for (int x = X - 7; x <= X + 7; x++) {
            for (int z = Z - 4; z <= Z + 12; z++) {
                for (int y = floor - 3; y <= floor + 6; y++) w.setBlockWithNotify(x, y, z, y < floor ? 3 : y == floor ? 2 : 0);
            }
        }
    }

    private static void items(Minecraft mc, int[][] slots) {
        var inv = mc.thePlayer.inventory.mainInventory;
        java.util.Arrays.fill(inv, null);
        for (int[] s : slots) inv[s[0]] = new ItemStack(s[1], s[2], 0);
    }

    private static final int[][] ROW = {{0, 1}, {1, 5}, {2, 17}, {3, 12}, {4, 45}};

    private static void setup(Minecraft mc, String id) {
        var w = mc.theWorld;
        mc.displayGuiScreen(null);
        mc.gameSettings.thirdPersonView = false;
        items(mc, new int[0][]);
        clearChat(mc);
        switch (id) {
            case "inventory" -> stage(mc);
            case "pickblock" -> {
                stage(mc);
                for (int i = 0; i < ROW.length; i++) w.setBlockWithNotify(X - 4 + i * 2, floor + 1, Z + 4, ROW[i][1]);
                items(mc, new int[][]{{0, 45, 8}, {1, 12, 8}, {2, 17, 8}, {3, 5, 8}, {4, 1, 8}});
            }
            case "beds" -> {
                stage(mc);
                w.setBlockAndMetadataWithNotify(X, floor + 1, Z + 3, 26, 0);
                w.setBlockAndMetadataWithNotify(X, floor + 1, Z + 4, 26, 8);
            }
            case "bettergrass" -> {
                stage(mc);
                for (int step = 1; step <= 4; step++) {
                    int z = Z + 3 + step * 2;
                    for (int x = X - 7; x <= X + 7; x++) {
                        for (int dz = 0; dz < 2; dz++) for (int y = floor + 1; y <= floor + step; y++) w.setBlockWithNotify(x, y, z + dz, y == floor + step ? 2 : 3);
                    }
                }
            }
            case "lods" -> Opts.renderChunks = 10;
            case "connectedtextures" -> {
                stage(mc);
                for (int x = X - 3; x <= X + 3; x++) {
                    for (int y = floor + 1; y <= floor + 3; y++) {
                        w.setBlockAndMetadataWithNotify(x, y, Z + 6, 35, (x - X + 3) % 2 == 0 ? 14 : 4);   // coloured wool behind, so the panes show
                        w.setBlockWithNotify(x, y, Z + 4, 20);
                    }
                }
            }
            case "minimap" -> {
                Mods.enabled.add("minimap");
                look(mc, X + 0.5, 84.0, Z + 40.5, 0.0F, 10.0F);
                Waypoints.addHere(mc);
            }
            case "commands" -> {
                if (!Commands.enabled(mc)) Commands.toggle(mc);
            }
            default -> {
            }
        }
    }

    /** `at` is below zero while the scene settles, before recording starts. */
    private static void step(Minecraft mc, String id, int at) {
        int i = Math.max(0, at);
        var p = mc.thePlayer;
        double eye = floor + 1 + 1.62;
        switch (id) {
            case "inventory" -> {
                look(mc, X + 0.5, eye, Z + 0.5, 0.0F, 10.0F);
                if (i == 0) {
                    items(mc, new int[][]{{9, 4, 7}, {13, 3, 20}, {17, 4, 30}, {20, 50, 5}, {22, 3, 12}, {25, 4, 9}, {28, 50, 11}, {31, 17, 3}, {34, 3, 2}, {11, 17, 6}});
                    mc.displayGuiScreen(new net.minecraft.src.GuiInventory(p));
                }
                if (mc.currentScreen instanceof net.minecraft.src.GuiContainer g) {
                    int[] button = InventoryPlus.sortButtonAt(g);
                    mouse(i, button[0] * 960.0 / g.width, button[1] * 600.0 / g.height);
                    if (i == 40) InventoryPlus.sortAll(g);
                }
            }
            case "pickblock" -> {
                int target = Math.min(ROW.length - 1, i / 18);
                double dx = X - 4 + target * 2 + 0.5 - (X + 0.5), dz = Z + 4.5 - (Z + 0.5);
                float want = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float yaw = p.rotationYaw + (want - p.rotationYaw) * 0.25F;
                look(mc, X + 0.5, eye, Z + 0.5, i == 0 ? want : yaw, 16.0F);
                if (i % 18 == 9) PickBlock.pick(mc, ROW[target][1], 0);
            }
            case "beds" -> {
                look(mc, X + 0.5, eye, Z + 0.5, 0.0F, 30.0F);
                if (i == 25) Beds.use(p, X, floor + 1, Z + 3);
            }
            case "lods" -> {
                look(mc, X + 0.5, 108.0, Z + 0.5, 120.0F + i * 0.35F, 14.0F);
                boolean far = i < 30 || i >= 60;
                if (Opts.lodEnabled != far || at == 0) {
                    Opts.lodEnabled = far;
                    clearChat(mc);
                    mc.ingameGUI.addChatMessage(far ? "Distant Terrain on" : "Distant Terrain off");
                }
            }
            case "bettergrass" -> {
                look(mc, X + 0.5, eye + 3.0, Z - 2.5, 28.0F, 24.0F);
                int want = (i / 30) % 2 == 1 ? 2 : 0;
                if (Opts.betterGrass != want || at == 0) {
                    Opts.betterGrass = want;
                    mc.renderGlobal.loadRenderers();
                    clearChat(mc);
                    mc.ingameGUI.addChatMessage(want == 0 ? "Better Grass off" : "Better Grass on");
                }
            }
            case "connectedtextures" -> {
                look(mc, X + 0.5, eye + 0.6, Z - 0.3, 0.0F, 4.0F);
                boolean want = (i / 30) % 2 == 1;
                if (Opts.connectedTextures != want || at == 0) {
                    Opts.connectedTextures = want;
                    mc.renderGlobal.loadRenderers();
                    clearChat(mc);
                    mc.ingameGUI.addChatMessage(want ? "Connected Textures on" : "Connected Textures off");
                }
            }
            case "minimap" -> look(mc, X + 0.5 + i * 0.12, 84.0, Z + 24.5 - i * 0.18, -20.0F + i * 0.45F, 10.0F);
            case "commands" -> {
                look(mc, X + 0.5, 90.0, Z + 0.5, 90.0F, -8.0F);
                String line = "/time set night";
                if (i == 0) {
                    night = 0L;
                    mc.displayGuiScreen(new net.minecraft.src.GuiChat());
                }
                if (i >= 6 && i < 6 + line.length() * 2 && i % 2 == 0 && mc.currentScreen instanceof net.minecraft.src.GuiChat c) c.keyTyped(line.charAt((i - 6) / 2), 0);
                if (i == 44) {
                    mc.displayGuiScreen(null);
                    Commands.run(mc, line);
                    night = 15000L;
                }
            }
            case "chunkanimation" -> {
                Opts.lodEnabled = false;   // a stand-in in the distance would take the place of the rise
                look(mc, X + 0.5, 97.0, Z + 0.5, 0.0F, 30.0F);
                if (at == 4) {   // the land sprouts again from nothing
                    Opts.chunkAnimation = true;
                    dev.betavk.hooks.mesh.ChunkRise.forget();
                    mc.renderGlobal.loadRenderers();
                }
            }
            default -> {
            }
        }
    }
}
