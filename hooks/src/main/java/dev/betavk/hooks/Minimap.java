package dev.betavk.hooks;

import dev.betavk.lod.LodMesher;
import dev.betavk.render.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.src.FontRenderer;
import net.minecraft.src.Tessellator;
import net.minecraft.src.World;

/** The minimap half of the add-on: a north-up picture of the loaded blocks around the player, sampled twice a second, with waypoints on top. */
final class Minimap {
    static final int SIZE = 64;
    private static final int[] colors = new int[SIZE * SIZE];
    private static long sampledAt;
    private static Object sampledWorld;
    private static int originX, originZ;

    private Minimap() {
    }

    private static void sample(Minecraft mc) {
        World w = mc.theWorld;
        originX = (int) Math.floor(mc.thePlayer.posX) - SIZE / 2;
        originZ = (int) Math.floor(mc.thePlayer.posZ) - SIZE / 2;
        boolean nether = McCompat.isNether(w);
        int playerY = (int) mc.thePlayer.posY;
        int[] north = new int[SIZE];
        for (int x = 0; x < SIZE; x++) north[x] = w.blockExists(originX + x, 64, originZ - 1) ? w.getHeightValue(originX + x, originZ - 1) : -1;
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int bx = originX + x, bz = originZ + z, color = 0x101418;
                if (w.blockExists(bx, 64, bz)) {
                    int y;
                    if (nether) {   // under the roof: the first floor at or below the player's head
                        y = Math.min(126, playerY + 1);
                        while (y > 1 && w.getBlockId(bx, y, bz) != 0) y--;
                        while (y > 1 && w.getBlockId(bx, y, bz) == 0) y--;
                    } else {
                        y = Math.max(0, w.getHeightValue(bx, bz) - 1);
                        if (y < 127 && w.getBlockId(bx, y + 1, bz) == 78) y++;
                    }
                    int rgb = LodMesher.mapColor(w.getBlockId(bx, y, bz), w.getBlockMetadata(bx, y, bz));
                    int h = y + 1;
                    float shade = north[x] < 0 || nether ? 1.0F : h > north[x] ? 1.15F : h < north[x] ? 0.82F : 1.0F;
                    north[x] = h;
                    color = scale(rgb, shade);
                }
                colors[z * SIZE + x] = color;
            }
        }
    }

    private static int scale(int rgb, float f) {
        int r = Math.min(255, (int) ((rgb >> 16 & 255) * f)), g = Math.min(255, (int) ((rgb >> 8 & 255) * f)), b = Math.min(255, (int) ((rgb & 255) * f));
        return r << 16 | g << 8 | b;
    }

    private static void quad(Tessellator t, int x1, int y1, int x2, int y2, int rgb) {
        t.setColorOpaque_I(rgb);
        t.addVertex(x1, y2, 0.0);
        t.addVertex(x2, y2, 0.0);
        t.addVertex(x2, y1, 0.0);
        t.addVertex(x1, y1, 0.0);
    }

    /** Returns the height it used, so the FPS counter can move below it. */
    static int draw(Minecraft mc, FontRenderer font, int screenWidth) {
        if (mc.thePlayer == null || mc.theWorld == null) return 0;
        long now = System.nanoTime();
        if (mc.theWorld != sampledWorld || now - sampledAt > 500_000_000L) {
            sampledWorld = mc.theWorld;
            sampledAt = now;
            sample(mc);
        }
        int left = screenWidth - SIZE - 5, top = 5;
        Gfx.glDisable(Gfx.GL_TEXTURE_2D);
        Tessellator t = Tessellator.instance;
        t.startDrawingQuads();
        quad(t, left - 1, top - 1, left + SIZE + 1, top + SIZE + 1, 0x000000);
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; ) {
                int c = colors[z * SIZE + x], end = x + 1;
                while (end < SIZE && colors[z * SIZE + end] == c) end++;   // one quad per run of a colour
                quad(t, left + x, top + z, left + end, top + z + 1, c);
                x = end;
            }
        }
        var p = mc.thePlayer;
        boolean nether = McCompat.isNether(mc.theWorld);
        for (Waypoints.Point w : Waypoints.of(mc)) {
            if (w.nether() != nether) continue;
            int x = left + Math.max(1, Math.min(SIZE - 2, w.x() - originX)), y = top + Math.max(1, Math.min(SIZE - 2, w.z() - originZ));
            quad(t, x - 2, y - 2, x + 2, y + 2, 0x000000);
            quad(t, x - 1, y - 1, x + 1, y + 1, 0xFFE04A);
        }
        int px = left + (int) Math.floor(p.posX) - originX, pz = top + (int) Math.floor(p.posZ) - originZ;
        double yaw = Math.toRadians(p.rotationYaw);
        for (int i = 2; i <= 4; i++) {   // a short tail pointing where the player looks
            int x = px + (int) Math.round(-Math.sin(yaw) * i), y = pz + (int) Math.round(Math.cos(yaw) * i);
            quad(t, x, y, x + 1, y + 1, 0xFFFFFF);
        }
        quad(t, px - 1, pz - 1, px + 2, pz + 2, 0xE03030);
        t.draw();
        Gfx.glEnable(Gfx.GL_TEXTURE_2D);
        String coords = (int) Math.floor(p.posX) + " " + (int) Math.floor(p.boundingBox.minY) + " " + (int) Math.floor(p.posZ);
        font.drawStringWithShadow(coords, screenWidth - font.getStringWidth(coords) - 5, top + SIZE + 4, 0xFFFFFF);
        return SIZE + 16;
    }
}
