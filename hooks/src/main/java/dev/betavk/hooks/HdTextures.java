package dev.betavk.hooks;

import dev.betavk.render.Gfx;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.HashMap;
import net.minecraft.src.RenderEngine;

/**
 * Texture packs sharper than 16 pixels a tile. Beta's animated tiles (water, lava, fire, portal, compass, clock) are always drawn 16 pixels
 * wide and written at 16 pixel positions, which scribbles over a larger sheet; here they are scaled to the sheet's own tile size.
 */
public final class HdTextures {
    private HdTextures() {
    }

    /** Room for a 2048 x 2048 sheet (128 pixel tiles); Beta's own buffer stops at 512 x 512. */
    private static final int BUFFER = 2048 * 2048 * 4;
    private static final HashMap<Integer, Integer> WIDTHS = new HashMap<>();
    private static ByteBuffer tile = ByteBuffer.allocateDirect(16 * 16 * 4);

    /** A pack's own animation for a tile: frames one tile wide, stacked (the custom_*.png files made for MCPatcher and OptiFine). */
    private record Strip(int size, int frames, byte[] rgba) {
    }

    private static final HashMap<Integer, Strip> STRIPS = new HashMap<>();
    private static Object stripsOf;
    private static int clock;

    /** The name a pack gives the animation of a terrain tile, or null where Beta does not animate it. */
    static String stripName(int icon) {
        return switch (icon) {
            case 205 -> "water_still";
            case 206 -> "water_flowing";
            case 237 -> "lava_still";
            case 238 -> "lava_flowing";
            case 31 -> "fire_n_s";
            case 47 -> "fire_e_w";
            case 14 -> "portal";
            default -> null;
        };
    }

    private static Strip strip(RenderEngine e, int icon) {
        Object pack = TexNames.pack(e);
        if (pack != stripsOf) {
            stripsOf = pack;
            STRIPS.clear();
        }
        if (STRIPS.containsKey(icon)) return STRIPS.get(icon);
        Strip s = null;
        String name = stripName(icon);
        if (name != null) {
            BufferedImage img = TexNames.picture(pack, "/custom_" + name + ".png");
            if (img != null && img.getWidth() <= 128 && img.getHeight() >= img.getWidth()) {
                int size = img.getWidth(), frames = img.getHeight() / size;
                s = new Strip(size, frames, bytes(img, size, size * frames));
            }
        }
        STRIPS.put(icon, s);
        return s;
    }

    /** afterFieldSet of RenderEngine.imageData in the constructor. */
    public static void bigBuffer(RenderEngine e) {
        e.imageData = net.minecraft.src.GLAllocation.createDirectByteBuffer(BUFFER);
    }

    /** atStart of RenderEngine.setupTexture: remembers how wide each texture is. */
    public static void sized(RenderEngine e, BufferedImage image, int id) {
        WIDTHS.put(id, image.getWidth());
    }

    /** How many pixels wide one of the 16 tiles across a sheet is. */
    static int cell(int sheetWidth) {
        return Math.max(1, sheetWidth / 16);
    }

    static int size(RenderEngine e) {
        return cell(WIDTHS.getOrDefault(e.getTexture("/terrain.png"), 256));
    }

    private static byte[] bytes(BufferedImage img, int w, int h) {
        byte[] rgba = new byte[w * h * 4];
        int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
        for (int i = 0; i < argb.length; i++) {
            rgba[i * 4] = (byte) (argb[i] >> 16);
            rgba[i * 4 + 1] = (byte) (argb[i] >> 8);
            rgba[i * 4 + 2] = (byte) argb[i];
            rgba[i * 4 + 3] = (byte) (argb[i] >>> 24);
        }
        return rgba;
    }

    /** replaceBody of RenderEngine.updateDynamicTextures (func_1067_a on some versions). */
    public static void tick(RenderEngine e) {
        clock++;
        Object chosen = TexNames.pack(e);
        if (chosen != fontsOf && McCompat.minecraft != null && McCompat.minecraft.fontRenderer != null) {
            fontsOf = chosen;
            PackFont.apply(e);
            ConnectedTextures.apply(e);
        }
        Object options = TexNames.get(e, "options");
        boolean anaglyph = options != null && Boolean.TRUE.equals(TexNames.get(options, "anaglyph"));
        java.util.List<?> effects = (java.util.List<?>) TexNames.byType(e, "java.util.List");
        for (int n = 0; n < effects.size(); n++) {
            Object fx = effects.get(n);
            var flag = TexNames.field(fx.getClass(), "anaglyphEnabled", "field_1131_c");
            if (flag != null) {
                try {
                    flag.setBoolean(fx, anaglyph);
                } catch (IllegalAccessException impossible) {
                    throw new IllegalStateException(impossible);
                }
            }
            TexNames.call(fx, new Object[0], new Class<?>[0], "onTick", "func_783_a");
            int icon = TexNames.getInt(fx, 0, "iconIndex", "field_1126_b");
            boolean items = TexNames.getInt(fx, 0, "tileImage", "field_1128_f") != 0;
            int repeat = TexNames.getInt(fx, 1, "tileSize", "field_1129_e");
            int sheet = e.getTexture(items ? "/gui/items.png" : "/terrain.png");
            Gfx.glBindTexture(0xDE1, sheet);
            int cell = cell(WIDTHS.getOrDefault(sheet, 256));
            if (tile.capacity() < cell * cell * 4) tile = ByteBuffer.allocateDirect(cell * cell * 4);
            tile.clear();
            byte[] from = (byte[]) TexNames.get(fx, "imageData", "field_1127_a");
            int size = 16, top = 0;
            byte[] dial = items && cell > 16 ? gauge(e, fx, icon, cell) : null;
            Strip own = items ? null : strip(e, icon);
            if (dial != null) {
                from = dial;
                size = cell;
            } else if (own != null) {
                from = own.rgba;
                size = own.size;
                top = clock % own.frames * size;
            }
            for (int y = 0; y < cell; y++) {
                for (int x = 0; x < cell; x++) tile.putInt(y * cell * 4 + x * 4, pixel(from, size, x * size / cell, top + y * size / cell));
            }
            tile.limit(cell * cell * 4);
            for (int i = 0; i < repeat; i++) {
                for (int j = 0; j < repeat; j++) {
                    Gfx.glTexSubImage2D(0xDE1, 0, (icon % 16 + i) * cell, (icon / 16 + j) * cell, cell, cell, 6408, 5121, tile);
                }
            }
        }
    }

    private static Object fontsOf = new Object();   // not a pack, so the first tick applies even with none chosen
    private static Object gaugesOf;
    private static byte[] itemSheet, dialFace;
    private static int sheetWidth, dialSize;

    /**
     * The compass or clock drawn at the pack's own size. Beta paints them over its built-in 16 pixel art; this paints the same needle and the
     * same turning dial over the pack's.
     */
    private static byte[] gauge(RenderEngine e, Object fx, int icon, int cell) {
        String kind = fx.getClass().getSimpleName();
        boolean compass = kind.equals("TextureCompassFX");
        if (!compass && !kind.equals("TextureWatchFX")) return null;
        Object pack = TexNames.pack(e);
        if (pack == null) return null;
        if (pack != gaugesOf) {
            gaugesOf = pack;
            BufferedImage items = TexNames.picture(pack, "/gui/items.png"), dial = TexNames.picture(pack, "/misc/dial.png");
            itemSheet = items == null ? null : bytes(items, items.getWidth(), items.getHeight());
            sheetWidth = items == null ? 0 : items.getWidth();
            dialSize = dial == null ? 0 : Math.min(dial.getWidth(), dial.getHeight());
            dialFace = dial == null ? null : bytes(dial, dialSize, dialSize);
        }
        if (itemSheet == null || sheetWidth / 16 != cell) return null;
        byte[] out = new byte[cell * cell * 4];
        for (int y = 0; y < cell; y++) {
            System.arraycopy(itemSheet, ((icon / 16 * cell + y) * sheetWidth + icon % 16 * cell) * 4, out, y * cell * 4, cell * 4);
        }
        double angle = TexNames.get(fx, compass ? new String[]{"field_4229_i", "currentAngle"} : new String[]{"field_4222_j"}) instanceof Double d ? d : 0;
        double sin = Math.sin(angle), cos = Math.cos(angle), unit = cell / 16.0;
        if (compass) {
            for (int k = -4; k <= 4; k++) needle(out, cell, (8.5 + cos * k * 0.3) * unit, (7.5 - sin * k * 0.15) * unit, unit, 0x646464);
            for (int k = -8; k <= 16; k++) needle(out, cell, (8.5 + sin * k * 0.3) * unit, (7.5 + cos * k * 0.15) * unit, unit, k >= 0 ? 0xFF1414 : 0x646464);
        } else if (dialFace != null) {
            for (int i = 0; i < cell * cell; i++) {
                int r = out[i * 4] & 255, g = out[i * 4 + 1] & 255, b = out[i * 4 + 2] & 255;
                if (r != b || g != 0 || b == 0) continue;   // the magenta a pack paints where the dial shows through
                double dx = -((i % cell) / (cell - 1.0) - 0.5), dy = (i / cell) / (cell - 1.0) - 0.5;
                int px = (int) ((dx * cos + dy * sin + 0.5) * dialSize) & dialSize - 1;
                int py = (int) ((dy * cos - dx * sin + 0.5) * dialSize) & dialSize - 1;
                int o = (py * dialSize + px) * 4;
                for (int c = 0; c < 3; c++) out[i * 4 + c] = (byte) ((dialFace[o + c] & 255) * r / 255);
                out[i * 4 + 3] = dialFace[o + 3];
            }
        }
        return out;
    }

    private static void needle(byte[] out, int cell, double cx, double cy, double unit, int rgb) {
        for (int y = (int) (cy - unit / 2); y < cy + unit / 2; y++) {
            for (int x = (int) (cx - unit / 2); x < cx + unit / 2; x++) {
                if (x < 0 || y < 0 || x >= cell || y >= cell) continue;
                int o = (y * cell + x) * 4;
                out[o] = (byte) (rgb >> 16);
                out[o + 1] = (byte) (rgb >> 8);
                out[o + 2] = (byte) rgb;
                out[o + 3] = -1;
            }
        }
    }

    /** The four bytes of one pixel of a picture {@code width} wide, in the order they were written. */
    private static int pixel(byte[] rgba, int width, int x, int y) {
        int o = (y * width + x) * 4;
        return (rgba[o] & 255) << 24 | (rgba[o + 1] & 255) << 16 | (rgba[o + 2] & 255) << 8 | rgba[o + 3] & 255;
    }
}
