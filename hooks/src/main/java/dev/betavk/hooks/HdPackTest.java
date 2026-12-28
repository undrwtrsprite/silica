package dev.betavk.hooks;

import dev.betavk.platform.Display;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;

/**
 * -Dbetavk.test=hdpack: makes a texture pack with 64 pixel tiles from the game's own sheets, selects it, and plays long enough for the
 * animated tiles to be written into the larger sheet. Screenshots pools, sample blocks and items. BETAVK_TEST_PACK tries a real pack.
 */
public final class HdPackTest {
    private HdPackTest() {
    }

    private static final String DIR = System.getProperty("betavk.test.dir", "/tmp");
    private static int frame;
    private static long shotAt;
    private static boolean later;
    private static int[] at;

    private static File packListFile(Minecraft mc) {
        return new File(mc.texturePackList.texturePackDir, "hdpack-test.zip");
    }

    private static void choose(Minecraft mc, String name) {
        TexNames.call(mc.texturePackList, new Object[0], new Class<?>[0], "updateAvaliableTexturePacks", "func_6532_a");
        for (Object o : mc.texturePackList.availableTexturePacks()) {
            var pack = (net.minecraft.src.TexturePackBase) o;
            if (name.equals(pack.texturePackFileName)) mc.texturePackList.setTexturePack(pack);
        }
        mc.renderEngine.refreshTextures();
        boolean chosen = name.equals(mc.texturePackList.selectedTexturePack.texturePackFileName);
        System.out.println((chosen ? "PASS " : "FAIL ") + "the pack was found and selected");
        var sheet = TexNames.picture(mc.texturePackList.selectedTexturePack, "/terrain.png");
        System.out.println("[hdpack] blocks sheet " + (sheet == null ? "none" : sheet.getWidth()));
    }

    public static void frame(Minecraft mc) {
        try {
            if (++frame == 5) {
                File zip = AlphaPacks.needed() ? new File(AlphaPacks.folder(), "hdpack-made.zip") : packListFile(mc);
                String given = System.getenv("BETAVK_TEST_PACK");   // a real pack to try instead of the made one
                if (given != null && !given.isEmpty()) java.nio.file.Files.copy(java.nio.file.Path.of(given), zip.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                else try (ZipOutputStream out = new ZipOutputStream(new java.io.FileOutputStream(zip))) {
                    for (String name : new String[]{"terrain.png", "gui/items.png"}) {
                        BufferedImage small = ImageIO.read(Minecraft.class.getResourceAsStream("/" + name));
                        BufferedImage big = new BufferedImage(1024, 1024, BufferedImage.TYPE_INT_ARGB);
                        Graphics2D g = big.createGraphics();
                        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
                        g.drawImage(small, 0, 0, 1024, 1024, null);
                        g.dispose();
                        out.putNextEntry(new ZipEntry(name));
                        ImageIO.write(big, "png", out);
                        out.closeEntry();
                    }
                }
                if (AlphaPacks.needed()) {
                    java.nio.file.Files.copy(zip.toPath(), new File(AlphaPacks.folder(), zip.getName()).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    AlphaPacks.choose(zip.getName(), mc.renderEngine);
                    System.out.println((zip.getName().equals(AlphaPacks.name()) ? "PASS " : "FAIL ") + "the pack was found and selected");
                } else {
                    choose(mc, zip.getName());
                }
                mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
                mc.gameSettings.difficulty = 0;
                String world = "hdpack" + System.currentTimeMillis() % 1000000;   // fresh, so the player starts facing the same water
                McCompat.startWorldCompat(mc, world, world, 1337L);
                mc.displayGuiScreen(null);
            }
            if (frame < 6 || mc.thePlayer == null) return;
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            var player = mc.thePlayer;
            if (at == null) at = new int[]{(int) Math.floor(player.posX), 100, (int) Math.floor(player.posZ)};
            player.setPosition(at[0] + 0.5, at[1] + 3, at[2] + 0.5);   // held above two pools: water on one side, lava on the other
            player.motionX = player.motionY = player.motionZ = 0;
            player.rotationYaw = 0F;
            player.rotationPitch = 40F;
            if (frame == 60) {
                for (int dx = -5; dx <= 5; dx++) {
                    for (int dz = 1; dz <= 8; dz++) {
                        boolean wall = dx == -5 || dx == 5 || dx == 0 || dz == 1 || dz == 8;
                        mc.theWorld.setBlockWithNotify(at[0] + dx, at[1] - 1, at[2] + dz, 1);
                        mc.theWorld.setBlockWithNotify(at[0] + dx, at[1], at[2] + dz, wall ? 1 : dx > 0 ? 9 : 11);
                    }
                }
                int[] blocks = {2, 4, 5, 17, 18, 20, 45, 47, 58, 56, 35};   // grass, cobblestone, planks, log, leaves, glass, brick, bookshelf, crafting table, ore, wool
                for (int i = 0; i < blocks.length; i++) mc.theWorld.setBlockWithNotify(at[0] + 5 - i, at[1] + 1, at[2] + 4, blocks[i]);
                int[] items = {267, 345, 347, 260, 324, 325, 280, 263, 264};   // sword, compass, clock, apple, door, bucket, stick, coal, diamond
                for (int i = 0; i < items.length; i++) {
                    var stack = new net.minecraft.src.ItemStack(items[i], 1, 0);
                    if (stack.getItem() != null) mc.thePlayer.inventory.mainInventory[i] = stack;   // older versions have fewer items
                }
            }
            if (frame == 100 && ConnectedTextures.installed()) {
                Opts.connectedTextures = true;
                mc.renderGlobal.loadRenderers();
                // a window three wide and two high with one corner missing, and a row of shelves, between the player and the pools
                for (int dx = -1; dx <= 1; dx++) {
                    mc.theWorld.setBlockWithNotify(at[0] + dx, at[1] + 1, at[2] + 3, 20);
                    if (dx < 1) mc.theWorld.setBlockWithNotify(at[0] + dx, at[1] + 2, at[2] + 3, 20);
                    mc.theWorld.setBlockWithNotify(at[0] + dx + 3, at[1] + 1, at[2] + 3, 47);
                }
            }
            if (frame == 200) {
                var sheet = TexNames.picture(TexNames.pack(mc.renderEngine), "/terrain.png");
                boolean drawn = sheet != null && HdTextures.size(mc.renderEngine) == Math.min(128, sheet.getWidth() / 16);
                System.out.println((drawn ? "PASS " : "FAIL ") + "the game is drawing the pack's own sheet (" + HdTextures.size(mc.renderEngine) + " pixels a block)");
                Display.captureNextFrame(DIR + "/hdpack.png");
                shotAt = System.nanoTime();
            }
            // by the clock, not by frames: hundreds of frames can fall inside one tick of the animation
            if (shotAt != 0 && !later && System.nanoTime() - shotAt > 700_000_000L) {
                Display.captureNextFrame(DIR + "/hdpack-later.png");
                later = true;
            }
            if (later && System.nanoTime() - shotAt > 1_000_000_000L) {
                System.out.println("PASS animated tiles ran into the larger sheet without an error");
                System.exit(0);
            }
        } catch (Throwable e) {
            e.printStackTrace();
            System.out.println("FAIL " + e);
            System.exit(1);
        }
    }
}
