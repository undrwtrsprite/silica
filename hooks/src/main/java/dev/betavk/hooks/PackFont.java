package dev.betavk.hooks;

import dev.betavk.render.Gfx;
import java.awt.image.BufferedImage;
import net.minecraft.src.RenderEngine;
import net.minecraft.src.Tessellator;

/**
 * A texture pack's own letters. The game measures and loads its font once, from its own jar, whatever pack is chosen; this gives the font
 * the pack's picture, at any size, and measures the space each letter takes in it.
 */
final class PackFont {
    private PackFont() {
    }

    private static boolean changed;   // the font is no longer the game's own

    /** Call after the chosen pack changes. A pack with no font of its own gives back the game's. */
    static void apply(RenderEngine engine) {
        var mc = McCompat.minecraft;
        if (mc == null || mc.fontRenderer == null) return;
        Object pack = TexNames.pack(engine);
        BufferedImage own = own();
        if (own == null) return;
        BufferedImage img = null;
        boolean packs = false;
        // Alpha 1.0 and 1.1 call it default.png; a pack made for Beta keeps it in font/
        for (String path : new String[]{"/default.png", "/font/default.png"}) {
            img = pack == null ? null : TexNames.picture(pack, path);
            packs = img != null && img.getWidth() >= 128 && img.getWidth() == img.getHeight() && img.getWidth() % 16 == 0 && !same(img, own);
            if (packs) break;
        }
        if (!packs && !changed) return;
        if (!packs) img = own;
        changed = packs;
        Object font = mc.fontRenderer;
        int[] widths = (int[]) TexNames.get(font, "charWidth");
        int texture = TexNames.getInt(font, -1, "fontTextureName", "field_1308_a");
        int lists = TexNames.getInt(font, -1, "fontDisplayLists", "field_1310_c");
        if (widths == null || texture < 0 || lists < 0) return;
        engine.setupTexture(img, texture);
        measure(img, widths);
        Tessellator t = Tessellator.instance;
        for (int i = 0; i < 256; i++) {
            Gfx.glNewList(lists + i, 4864);
            t.startDrawingQuads();
            int x = i % 16 * 8, y = i / 16 * 8;
            float size = 7.99F;
            t.addVertexWithUV(0, size, 0, x / 128F, (y + size) / 128F);
            t.addVertexWithUV(size, size, 0, (x + size) / 128F, (y + size) / 128F);
            t.addVertexWithUV(size, 0, 0, (x + size) / 128F, y / 128F);
            t.addVertexWithUV(0, 0, 0, x / 128F, y / 128F);
            t.draw();
            Gfx.glTranslatef(widths[i], 0F, 0F);
            Gfx.glEndList();
        }
    }

    /** Each letter's width in the game's 8 pixel units: up to its last inked column, and one of space. */
    private static void measure(BufferedImage img, int[] widths) {
        int cell = img.getWidth() / 16;
        for (int i = 0; i < 256; i++) {
            int x0 = i % 16 * cell, y0 = i / 16 * cell, last = -1;
            for (int x = cell - 1; x >= 0 && last < 0; x--) {
                for (int y = 0; y < cell; y++) {
                    int argb = img.getRGB(x0 + x, y0 + y);
                    if (argb >>> 24 > 40 && (argb & 0xFFFFFF) != 0) {
                        last = x;
                        break;
                    }
                }
            }
            widths[i] = i == 32 ? 4 : last < 0 ? 1 : Math.min(8, Math.round((last + 1) * 8F / cell)) + 1;
        }
    }

    private static BufferedImage own() {
        for (String path : new String[]{"/font/default.png", "/default.png"}) {
            try (var in = PackFont.class.getResourceAsStream(path)) {
                if (in != null) return javax.imageio.ImageIO.read(in);
            } catch (java.io.IOException broken) {
                return null;
            }
        }
        return null;
    }

    private static boolean same(BufferedImage a, BufferedImage b) {
        if (a.getWidth() != b.getWidth() || a.getHeight() != b.getHeight()) return false;
        int w = a.getWidth(), h = a.getHeight();
        return java.util.Arrays.equals(a.getRGB(0, 0, w, h, null, 0, w), b.getRGB(0, 0, w, h, null, 0, w));
    }
}
