package dev.betavk.hooks;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.src.Block;
import net.minecraft.src.IBlockAccess;
import net.minecraft.src.RenderEngine;

/**
 * The Connected Textures mod: glass panes side by side lose the frame between them, and bookshelves in a row join up. A pack's ctm.png
 * (the layout MCPatcher and OptiFine read) is used when it has one, else the pieces are made from its glass. They are drawn into squares of
 * the block sheet that the game leaves empty, so chunks are built exactly as before.
 */
public final class ConnectedTextures {
    private ConnectedTextures() {
    }

    private static final int UP = 1, RIGHT = 2, DOWN = 4, LEFT = 8, UP_RIGHT = 16, DOWN_RIGHT = 32, DOWN_LEFT = 64, UP_LEFT = 128;
    /** Which neighbours each of the 47 pieces joins, in the order a ctm.png holds them (12 to a row). */
    private static final int[] PIECES = {0, 2, 10, 8, 6, 12, 7, 14, 31, 47, 207, 159, 4, 38, 110, 76, 3, 9, 11, 13, 143, 79, 111, 63, 5, 55, 255, 205, 39, 78,
            23, 46, 223, 191, 95, 175, 1, 19, 155, 137, 27, 141, 139, 77, 239, 127, 15};
    /** The world directions that are up and right on each face: bottom, top, north, south, west, east. */
    private static final int[][] UPS = {{0, 0, -1}, {0, 0, -1}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}, {0, 1, 0}};
    private static final int[][] RIGHTS = {{1, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {1, 0, 0}, {0, 0, 1}, {0, 0, -1}};

    private static final int GLASS = 20, BOOKSHELF = 47;
    private static final int[] GLASS_AT = new int[256];           // neighbours joined -> square of the sheet
    private static volatile boolean glassReady, shelvesReady;
    private static final int[] SHELF_AT = new int[3];             // left end, middle, right end

    /** Lives here, not on a screen class: VideoScreen names a Beta-only class, so touching it on Alpha crashes. */
    static String label() {
        return "Connected Textures: " + (Opts.connectedTextures ? "ON" : "OFF");
    }

    static boolean installed() {
        return Mods.on("connectedtextures");
    }

    /** Draw the pieces into the block sheet and upload it. Call after the pack changes and after every reload of the textures. */
    static void apply(RenderEngine engine) {
        if (!installed()) return;
        Object pack = TexNames.pack(engine);
        BufferedImage own = own();
        BufferedImage sheet = pack == null ? own : TexNames.picture(pack, "/terrain.png");
        if (own == null || sheet == null || sheet.getWidth() < 256 || sheet.getWidth() % 16 != 0) return;
        int n = sheet.getWidth() / 16, glassTile = Block.blocksList[GLASS].getBlockTextureFromSideAndMetadata(2, 0);
        List<Integer> free = freeSquares(own);
        if (free.size() < PIECES.length - 1 + 3) return;
        BufferedImage out = new BufferedImage(n * 16, n * 16, BufferedImage.TYPE_INT_ARGB);
        out.setRGB(0, 0, n * 16, n * 16, sheet.getRGB(0, 0, n * 16, n * 16, null, 0, n * 16), 0, n * 16);
        BufferedImage ctm = pack == null ? null : TexNames.picture(pack, "/ctm.png");
        if (ctm != null && (ctm.getWidth() < 192 || ctm.getWidth() % 16 != 0)) ctm = null;
        int[] glass = sheet.getRGB(glassTile % 16 * n, glassTile / 16 * n, n, n, null, 0, n);
        java.util.Arrays.fill(GLASS_AT, glassTile);
        int next = 0;
        for (int i = 1; i < PIECES.length; i++) {
            int square = free.get(next++);
            int[] pixels = ctm != null ? cut(ctm, i % 12, i / 12, n) : made(glass, n, PIECES[i]);
            out.setRGB(square % 16 * n, square / 16 * n, n, n, pixels, 0, n);
            GLASS_AT[PIECES[i]] = square;
        }
        boolean shelves = false;
        for (int i = 0; ctm != null && i < 3; i++) {
            int[] pixels = cut(ctm, 12 + i, 0, n);
            if (java.util.Arrays.stream(pixels).allMatch(p -> p >>> 24 == 0)) break;
            SHELF_AT[i] = free.get(next++);
            out.setRGB(SHELF_AT[i] % 16 * n, SHELF_AT[i] / 16 * n, n, n, pixels, 0, n);
            shelves = i == 2;
        }
        engine.setupTexture(out, engine.getTexture("/terrain.png"));
        glassReady = true;
        shelvesReady = shelves;
    }

    /** atEnd of RenderEngine.refreshTextures: a reload has just put the plain sheet back. */
    public static void reloaded(RenderEngine engine) {
        apply(engine);
    }

    /** ensureMethod of BlockGlass.getBlockTexture(IBlockAccess, x, y, z, side). */
    public static int glass(net.minecraft.src.BlockGlass block, IBlockAccess world, int x, int y, int z, int side) {
        if (!glassReady || !Opts.connectedTextures) return block.getBlockTextureFromSideAndMetadata(side, world.getBlockMetadata(x, y, z));
        int[] u = UPS[side], r = RIGHTS[side];
        boolean up = world.getBlockId(x + u[0], y + u[1], z + u[2]) == GLASS, down = world.getBlockId(x - u[0], y - u[1], z - u[2]) == GLASS;
        boolean right = world.getBlockId(x + r[0], y + r[1], z + r[2]) == GLASS, left = world.getBlockId(x - r[0], y - r[1], z - r[2]) == GLASS;
        int bits = (up ? UP : 0) | (right ? RIGHT : 0) | (down ? DOWN : 0) | (left ? LEFT : 0);
        if (up && right && world.getBlockId(x + u[0] + r[0], y + u[1] + r[1], z + u[2] + r[2]) == GLASS) bits |= UP_RIGHT;
        if (down && right && world.getBlockId(x - u[0] + r[0], y - u[1] + r[1], z - u[2] + r[2]) == GLASS) bits |= DOWN_RIGHT;
        if (down && left && world.getBlockId(x - u[0] - r[0], y - u[1] - r[1], z - u[2] - r[2]) == GLASS) bits |= DOWN_LEFT;
        if (up && left && world.getBlockId(x + u[0] - r[0], y + u[1] - r[1], z + u[2] - r[2]) == GLASS) bits |= UP_LEFT;
        return GLASS_AT[bits];
    }

    /** ensureMethod of BlockBookshelf.getBlockTexture(IBlockAccess, x, y, z, side). */
    public static int bookshelf(net.minecraft.src.BlockBookshelf block, IBlockAccess world, int x, int y, int z, int side) {
        int plain = block.getBlockTextureFromSideAndMetadata(side, world.getBlockMetadata(x, y, z));
        if (!shelvesReady || !Opts.connectedTextures || side < 2) return plain;
        int[] r = RIGHTS[side];
        boolean right = world.getBlockId(x + r[0], y, z + r[2]) == BOOKSHELF, left = world.getBlockId(x - r[0], y, z - r[2]) == BOOKSHELF;
        return left && right ? SHELF_AT[1] : right ? SHELF_AT[0] : left ? SHELF_AT[2] : plain;
    }

    /** A piece made from the plain glass: along each joined side the frame gives way to what is just inside it. */
    private static int[] made(int[] glass, int n, int bits) {
        int b = Math.max(1, n / 16);
        int[] out = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) {
                boolean top = y < b, bottom = y >= n - b, west = x < b, east = x >= n - b;
                int sx = west && (bits & LEFT) != 0 ? b : east && (bits & RIGHT) != 0 ? n - 1 - b : x;
                int sy = top && (bits & UP) != 0 ? b : bottom && (bits & DOWN) != 0 ? n - 1 - b : y;
                // an inside corner: both sides join but the block across the corner is missing, so its dot of frame stays
                boolean dot = top && west && missing(bits, UP, LEFT, UP_LEFT) || top && east && missing(bits, UP, RIGHT, UP_RIGHT)
                        || bottom && west && missing(bits, DOWN, LEFT, DOWN_LEFT) || bottom && east && missing(bits, DOWN, RIGHT, DOWN_RIGHT);
                out[y * n + x] = dot ? glass[y * n + x] : glass[sy * n + sx];
            }
        }
        return out;
    }

    private static boolean missing(int bits, int a, int b, int across) {
        return (bits & a) != 0 && (bits & b) != 0 && (bits & across) == 0;
    }

    private static int[] cut(BufferedImage ctm, int column, int row, int n) {
        int from = ctm.getWidth() / 16;
        int[] out = new int[n * n];
        for (int y = 0; y < n; y++) {
            for (int x = 0; x < n; x++) out[y * n + x] = ctm.getRGB(column * from + x * from / n, row * from + y * from / n);
        }
        return out;
    }

    private static List<Integer> free;

    /** Squares the game never draws: holding its placeholder (the picture most squares share) on its own sheet, used by no block, and not one it animates over. */
    private static List<Integer> freeSquares(BufferedImage own) {
        if (free != null) return free;
        boolean[] used = new boolean[256];
        for (Block block : Block.blocksList) {
            if (block == null) continue;
            for (int side = 0; side < 6; side++) {
                for (int meta = 0; meta < 16; meta++) {
                    try {
                        used[block.getBlockTextureFromSideAndMetadata(side, meta) & 255] = true;
                    } catch (RuntimeException unusualMetadata) {
                        // some blocks only answer for the values they are placed with
                    }
                }
            }
        }
        for (int i : new int[]{14, 31, 47, 205, 206, 207, 222, 223, 237, 238, 239, 253, 254, 255}) used[i] = true;   // portal, fire, water, lava
        for (int i = 240; i < 250; i++) used[i] = true;   // cracks while digging
        int n = own.getWidth() / 16;
        java.util.Map<java.nio.IntBuffer, List<Integer>> same = new java.util.HashMap<>();
        for (int i = 0; i < 256; i++) {
            int[] pixels = own.getRGB(i % 16 * n, i / 16 * n, n, n, null, 0, n);
            same.computeIfAbsent(java.nio.IntBuffer.wrap(pixels), k -> new ArrayList<>()).add(i);
        }
        List<Integer> out = new ArrayList<>(same.values().stream().max(java.util.Comparator.comparingInt(List::size)).orElseThrow());
        out.removeIf(i -> used[i]);
        System.out.println("[betavk] connected textures: " + out.size() + " spare squares in the block sheet");
        return free = out;
    }

    private static BufferedImage own() {
        try (var in = ConnectedTextures.class.getResourceAsStream("/terrain.png")) {
            return in == null ? null : javax.imageio.ImageIO.read(in);
        } catch (java.io.IOException e) {
            return null;
        }
    }
}
