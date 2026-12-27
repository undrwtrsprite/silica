package dev.betavk.hooks.mesh;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * One recorded draw of a capturing tessellator: mode, which arrays are present (1 texture, 2 colour, 4 normals), and the vertex ints (8 per vertex).
 * The first {@code length} ints of {@code data} are used; the array is pooled, so it can be longer.
 */
public final class Draw {
    public final int mode, flags, vertexCount, length;
    public final int[] data;

    // arrays come in power-of-two sizes from 1 KB to 4 MB; each size keeps a bounded number for reuse
    private static final int MIN_BITS = 8, MAX_BITS = 20, KEEP_INTS = 1 << 20;
    @SuppressWarnings("unchecked")
    private static final ConcurrentLinkedQueue<int[]>[] FREE = new ConcurrentLinkedQueue[MAX_BITS - MIN_BITS + 1];
    private static final AtomicInteger[] HELD = new AtomicInteger[FREE.length];

    static {
        for (int i = 0; i < FREE.length; i++) {
            FREE[i] = new ConcurrentLinkedQueue<>();
            HELD[i] = new AtomicInteger();
        }
    }

    private static int bucket(int length) {
        return Math.max(MIN_BITS, 32 - Integer.numberOfLeadingZeros(length - 1)) - MIN_BITS;
    }

    Draw(int mode, int flags, int vertexCount, int[] source, int length) {
        this.mode = mode;
        this.flags = flags;
        this.vertexCount = vertexCount;
        this.length = length;
        int b = bucket(length);
        int[] a = b < FREE.length ? FREE[b].poll() : null;
        if (a != null) HELD[b].decrementAndGet();
        else a = new int[b < FREE.length ? 1 << (b + MIN_BITS) : length];
        System.arraycopy(source, 0, a, 0, length);
        this.data = a;
    }

    /** Game thread, once the draw has been replayed: the array may be handed out again. */
    void recycle() {
        int b = bucket(data.length);
        if (b >= FREE.length || data.length != 1 << (b + MIN_BITS)) return;
        if (HELD[b].get() >= Math.max(2, KEEP_INTS >> (b + MIN_BITS))) return;
        HELD[b].incrementAndGet();
        FREE[b].add(data);
    }
}
