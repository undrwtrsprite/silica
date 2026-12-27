package dev.betavk.lod;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * Generated (never saved) chunks, packed small. A tile is rebuilt at each level of detail it passes through, so without this the same chunk was
 * generated several times over while flying; unpacking one costs a small fraction of generating it.
 */
final class GenCache {
    private GenCache() {
    }

    private static final long MAX_BYTES = (long) Integer.getInteger("betavk.lodgencachemb", 96) << 20;
    private static final int RAW = 32768 + 16384 * 3;
    private static final Map<Long, byte[]> packed = new LinkedHashMap<>(1024, 0.75F, true);
    private static long bytes;

    private static final ThreadLocal<Deflater> deflater = ThreadLocal.withInitial(() -> new Deflater(Deflater.BEST_SPEED));
    private static final ThreadLocal<Inflater> inflater = ThreadLocal.withInitial(Inflater::new);
    private static final ThreadLocal<byte[]> scratch = ThreadLocal.withInitial(() -> new byte[RAW + 1024]);

    static synchronized void clear() {
        packed.clear();
        bytes = 0;
    }

    static void putBlocks(long key, byte[] blocks) {
        Deflater d = deflater.get();
        d.reset();
        d.setInput(blocks);
        d.finish();
        byte[] out = scratch.get();
        int n = d.deflate(out);
        if (d.finished()) keep(key, java.util.Arrays.copyOf(out, n));
    }

    static boolean getBlocks(long key, byte[] into) {
        byte[] in;
        synchronized (GenCache.class) {
            in = packed.get(key);
        }
        if (in == null) return false;
        Inflater inf = inflater.get();
        inf.reset();
        inf.setInput(in);
        try {
            return inf.inflate(into) == into.length;
        } catch (DataFormatException e) {
            return false;
        }
    }

    private static synchronized void keep(long key, byte[] entry) {
        byte[] old = packed.put(key, entry);
        bytes += entry.length - (old != null ? old.length : 0);
        for (Iterator<byte[]> it = packed.values().iterator(); bytes > MAX_BYTES && it.hasNext(); ) {
            bytes -= it.next().length;
            it.remove();
        }
    }

    static void put(long key, LodChunkSource.ChunkSnap s) {
        byte[] raw = new byte[RAW];
        System.arraycopy(s.blocks, 0, raw, 0, 32768);
        System.arraycopy(s.data, 0, raw, 32768, 16384);
        System.arraycopy(s.skyLight, 0, raw, 49152, 16384);
        System.arraycopy(s.blockLight, 0, raw, 65536, 16384);
        Deflater d = deflater.get();
        d.reset();
        d.setInput(raw);
        d.finish();
        byte[] out = scratch.get();
        int n = d.deflate(out);
        if (!d.finished()) return;   // did not fit: not worth keeping
        keep(key, java.util.Arrays.copyOf(out, n));
    }

    /** Unpacks into the caller's arrays; false if this chunk is not held. */
    static boolean get(long key, LodChunkSource.ChunkSnap into) {
        byte[] in;
        synchronized (GenCache.class) {
            in = packed.get(key);
        }
        if (in == null) return false;
        Inflater inf = inflater.get();
        inf.reset();
        inf.setInput(in);
        byte[] raw = scratch.get();
        try {
            if (inf.inflate(raw, 0, RAW) != RAW) return false;
        } catch (DataFormatException e) {
            return false;
        }
        System.arraycopy(raw, 0, into.blocks, 0, 32768);
        System.arraycopy(raw, 32768, into.data, 0, 16384);
        System.arraycopy(raw, 49152, into.skyLight, 0, 16384);
        System.arraycopy(raw, 65536, into.blockLight, 0, 16384);
        return true;
    }
}
