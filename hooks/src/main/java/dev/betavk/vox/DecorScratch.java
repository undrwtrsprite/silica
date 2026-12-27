package dev.betavk.vox;

import java.util.Arrays;

/**
 * The 2 x 2 chunks the game's decoration step of one chunk reads and writes, as plain arrays, and a note of what it placed where it can be seen
 * (under open sky, in water, or on a face of a cliff or cave).
 */
public final class DecorScratch {
    public final byte[][] blocks = new byte[4][32768];   // by (x >> 4) + 2 * (z >> 4)
    private final byte[][] meta = new byte[4][32768];
    int originX, originZ;   // block position of the first chunk
    private int[] writes = new int[4096];
    private int count;

    public void begin(int chunkX, int chunkZ) {
        originX = chunkX << 4;
        originZ = chunkZ << 4;
        count = 0;
        for (byte[] m : meta) Arrays.fill(m, (byte) 0);
    }

    /** What was placed: x (5 bits), z (5), y (7), block (8), its variant (4), x and z counted from the first chunk. */
    public int[] writes() {
        int[] shown = new int[count];
        int n = 0;
        for (int i = 0; i < count; i++) {   // judged now that everything is in place
            int w = writes[i];
            if (exposed((w & 31) + originX, (w >> 10) & 127, ((w >> 5) & 31) + originZ)) shown[n++] = w;
        }
        return Arrays.copyOf(shown, n);
    }

    int id(int x, int y, int z) {
        int lx = x - originX, lz = z - originZ;
        if (y < 0 || y > 127 || (lx | lz) < 0 || lx > 31 || lz > 31) return 0;
        return blocks[(lx >> 4) + 2 * (lz >> 4)][((lx & 15) << 11) | ((lz & 15) << 7) | y] & 255;
    }

    int meta(int x, int y, int z) {
        int lx = x - originX, lz = z - originZ;
        if (y < 0 || y > 127 || (lx | lz) < 0 || lx > 31 || lz > 31) return 0;
        return meta[(lx >> 4) + 2 * (lz >> 4)][((lx & 15) << 11) | ((lz & 15) << 7) | y];
    }

    boolean set(int x, int y, int z, int id, int variant) {
        int lx = x - originX, lz = z - originZ;
        if (y < 0 || y > 127 || (lx | lz) < 0 || lx > 31 || lz > 31) return false;
        int c = (lx >> 4) + 2 * (lz >> 4), i = ((lx & 15) << 11) | ((lz & 15) << 7) | y;
        blocks[c][i] = (byte) id;
        meta[c][i] = (byte) variant;
        if (count == writes.length) writes = Arrays.copyOf(writes, count * 2);
        writes[count++] = lx | (lz << 5) | (y << 10) | ((id & 255) << 17) | ((variant & 15) << 25);
        return true;
    }

    /** Leaves, trunks and plants always count; ore, gravel and the like only where a face of it shows. */
    private boolean exposed(int x, int y, int z) {
        int id = id(x, y, z);
        if (id == 17 || id == 18 || id == 0 || id == 8 || id == 9 || id == 81 || id == 83 || id == 86) return true;
        return open(x + 1, y, z) || open(x - 1, y, z) || open(x, y + 1, z) || open(x, y - 1, z) || open(x, y, z + 1) || open(x, y, z - 1);
    }

    private boolean open(int x, int y, int z) {
        int id = id(x, y, z);
        return id == 0 || id == 8 || id == 9 || id == 18;
    }
}
