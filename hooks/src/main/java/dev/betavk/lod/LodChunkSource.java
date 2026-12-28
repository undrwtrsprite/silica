package dev.betavk.lod;

import dev.betavk.vox.GenWorld;
import net.minecraft.src.Block;
import net.minecraft.src.Chunk;
import net.minecraft.src.ChunkProviderGenerate;
import net.minecraft.src.CompressedStreamTools;
import net.minecraft.src.NBTTagCompound;
import net.minecraft.src.RegionFileCache;
import net.minecraft.src.SaveHandler;
import net.minecraft.src.World;

import java.io.DataInputStream;
import java.io.File;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Provides real chunk block/data/light/climate snapshots for LOD building, in strict priority order:
 *   1. Live/recently-edited chunk snapshots captured on the game thread
 *   2. Saved McRegion chunks read from disk (including all player builds and edits from earlier sessions)
 *   3. Beta 1.7.3 terrain, caves, snow, ice and skylight from the game's own generator, on LOD workers (nothing that decoration would
 *      add, such as trees: a stand-in shows only blocks that are certain to be there)
 */
public final class LodChunkSource {
    private LodChunkSource() {
    }

    public static final class ChunkSnap {
        boolean bare;   // copied before the game decorated it
        public final byte[] blocks;
        public final byte[] data;
        public final byte[] skyLight;
        public final byte[] blockLight;
        public final float[] temp = new float[256];
        public final float[] hum = new float[256];

        ChunkSnap(byte[] blocks, byte[] data, byte[] skyLight, byte[] blockLight) {
            this.blocks = blocks;
            this.data = data;
            this.skyLight = skyLight;
            this.blockLight = blockLight;
        }
    }

    static final class WorkerGen {
        final GenWorld genWorld;
        final ChunkProviderGenerate provider;
        final Object manager;
        final byte[] genBlocks = new byte[32768];
        final byte[] genData = new byte[16384];
        final byte[] genSky = new byte[16384];
        final byte[] genBlk = new byte[16384];
        final ChunkSnap genSnap = new ChunkSnap(genBlocks, genData, genSky, genBlk);
        final dev.betavk.vox.DecorScratch scratch = new dev.betavk.vox.DecorScratch();
        Object[] biomes;
        boolean decorate = true;
        boolean caves = true;   // off while filling the far merged tiles, where a cave mouth is smaller than a cell

        WorkerGen(World real, long seed) {
            this.genWorld = GenWorld.create(real, seed);
            this.provider = new ChunkProviderGenerate(genWorld, seed);
            this.manager = dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER ? genWorld.manager() : null;
        }
    }

    private static volatile File saveDir;
    private static final ConcurrentHashMap<Long, ChunkSnap> liveSnaps = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Long, Long> chunkHashes = new ConcurrentHashMap<>();
    private static final int MAX_LIVE_SNAPS = 512;
    private static final int MAX_CHUNK_HASHES = 8192;

    private static long key(int cx, int cz) {
        return LodEngine.mix(((long) cx << 32) | (cz & 0xFFFFFFFFL));
    }

    static File saveDirectory() {
        return saveDir;
    }

    public static void reset(World w) {
        GenCache.clear();
        decorations.clear();
        liveSnaps.clear();
        chunkHashes.clear();
        saveDir = dev.betavk.hooks.McCompat.saveDirectory(w);
    }

    private static long blockDataHash(byte[] blocks, byte[] data) {
        long h = 0xCBF29CE484222325L;
        for (int i = 0; i < blocks.length; i += 4) {
            int v = (blocks[i] & 255)
                    | ((blocks[i + 1] & 255) << 8)
                    | ((blocks[i + 2] & 255) << 16)
                    | ((blocks[i + 3] & 255) << 24);
            h = (h ^ v) * 0x100000001B3L;
        }
        if (data != null) {
            for (int i = 0; i < data.length; i += 4) {
                int v = (data[i] & 255)
                        | ((data[i + 1] & 255) << 8)
                        | ((data[i + 2] & 255) << 16)
                        | ((data[i + 3] & 255) << 24);
                h = (h ^ v) * 0x100000001B3L;
            }
        }
        return h;
    }

    /** Game thread: capture a chunk only when its block/data contents actually differ from the last known snapshot. */
    public static boolean captureIfChanged(Chunk c) {
        if (c == null || c.blocks == null || c.blocks.length != 32768) return false;
        long k = key(c.xPosition, c.zPosition);
        byte[] dtSrc = c.data != null && c.data.data != null && c.data.data.length == 16384 ? c.data.data : null;
        long h = blockDataHash(c.blocks, dtSrc);
        Long prev = chunkHashes.put(k, h);
        if (prev != null && prev == h) return false;
        if (chunkHashes.size() > MAX_CHUNK_HASHES) {
            int drop = MAX_CHUNK_HASHES / 4;
            var it = chunkHashes.keySet().iterator();
            while (it.hasNext() && drop-- > 0) {
                it.next();
                it.remove();
            }
        }
        if (liveSnaps.size() > MAX_LIVE_SNAPS) {
            int drop = MAX_LIVE_SNAPS / 4;
            var it = liveSnaps.keySet().iterator();
            while (it.hasNext() && drop-- > 0) {
                it.next();
                it.remove();
            }
        }
        byte[] bl = c.blocks.clone();
        byte[] dt = dtSrc != null ? dtSrc.clone() : new byte[16384];
        byte[] sk = c.skylightMap != null && c.skylightMap.data != null ? c.skylightMap.data.clone() : new byte[16384];
        byte[] bk = c.blocklightMap != null && c.blocklightMap.data != null ? c.blocklightMap.data.clone() : new byte[16384];
        ChunkSnap copy = new ChunkSnap(bl, dt, sk, bk);
        copy.bare = !c.isTerrainPopulated;
        liveSnaps.put(k, copy);
        return true;
    }

    /** Game thread: capture an immutable snapshot of a loaded/edited/saved chunk. */
    public static void captureChunk(Chunk c) {
        captureIfChanged(c);
    }

    /** Lock-free lookup of a cached live chunk snapshot (returns null if not captured). */
    static ChunkSnap peekSnap(int cx, int cz) {
        return liveSnaps.get(key(cx, cz));
    }

    /** Fast check whether any chunk in [cx0..cx0+span-1] x [cz0..cz0+span-1] exists in live snaps or on disk. */
    static boolean hasAnySavedChunk(int cx0, int cz0, int span) {
        if (!liveSnaps.isEmpty()) {
            for (int dx = 0; dx < span; dx++) {
                for (int dz = 0; dz < span; dz++) {
                    if (liveSnaps.containsKey(key(cx0 + dx, cz0 + dz))) return true;
                }
            }
        }
        File dir = saveDir;
        if (dir == null) return false;
        if (CHUNK_FILES) {
            for (int dx = 0; dx < span; dx++) {
                for (int dz = 0; dz < span; dz++) if (chunkFile(dir, cx0 + dx, cz0 + dz).isFile()) return true;
            }
            return false;
        }
        File regDir = new File(dir, "region");
        if (!regDir.isDirectory()) return false;
        int rx0 = cx0 >> 5, rx1 = (cx0 + span - 1) >> 5;
        int rz0 = cz0 >> 5, rz1 = (cz0 + span - 1) >> 5;
        for (int rx = rx0; rx <= rx1; rx++) {
            for (int rz = rz0; rz <= rz1; rz++) {
                if (new File(regDir, "r." + rx + "." + rz + ".mcr").isFile()) return true;
            }
        }
        return false;
    }

    /** Worker thread: resolve chunk (cx, cz) from live edits, McRegion disk, or generator fallback. */
    static ChunkSnap fetch(int cx, int cz, WorkerGen wg) {
        if (dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER) BiomeSupport.loadBiomes(wg, cx, cz);

        ChunkSnap snap = liveSnaps.get(key(cx, cz));
        if (snap == null) {
            snap = readRegion(saveDir, cx, cz);
        }
        if (snap == null) {
            snap = generateFallback(cx, cz, wg);
        } else {
            // Live/disk snapshots carry exact blocks/light; attach exact biome climate from manager.
            ChunkSnap view = new ChunkSnap(snap.blocks, snap.data, snap.skyLight, snap.blockLight);
            if (dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER) {
                BiomeSupport.fillClimate(wg, view);
            } else {
                Arrays.fill(view.temp, 0.5F);
                Arrays.fill(view.hum, 0.5F);
            }
            // Not decorated yet (the edge of what has been loaded): the game has not laid its snow and ice, so add them to a copy.
            if (snap.bare) {
                int[][] placed = decorationsAround(cx, cz, wg);
                byte[] snowed = snap.blocks.clone();
                byte[] variants = snap.data.clone();
                decorate(placed, snowed, variants, true);
                applySnowAndIce(snowed, view.temp, wg);
                ChunkSnap laid = new ChunkSnap(snowed, variants, snap.skyLight, snap.blockLight);
                System.arraycopy(view.temp, 0, laid.temp, 0, view.temp.length);
                System.arraycopy(view.hum, 0, laid.hum, 0, view.hum.length);
                return laid;
            }
            return view;
        }
        return snap;
    }

    /** Test: the blocks distant terrain would read from this world's save for a chunk, or null. */
    public static byte[] testSavedBlocks(File dir, int cx, int cz) {
        ChunkSnap s = readRegion(dir, cx, cz);
        return s == null ? null : s.blocks;
    }

    private static ChunkSnap snapOf(NBTTagCompound root, int cx, int cz) {
        if (root == null || !root.hasKey("Level")) return null;
        NBTTagCompound level = root.getCompoundTag("Level");
        if (!level.hasKey("Blocks")) return null;
        byte[] blocks = level.getByteArray("Blocks");
        if (blocks == null || blocks.length != 32768) return null;
        byte[] data = level.getByteArray("Data");
        byte[] sky = level.getByteArray("SkyLight");
        byte[] blk = level.getByteArray("BlockLight");
        if (data == null || data.length != 16384) data = new byte[16384];
        if (sky == null || sky.length != 16384) sky = new byte[16384];
        if (blk == null || blk.length != 16384) blk = new byte[16384];
        chunkHashes.putIfAbsent(key(cx, cz), blockDataHash(blocks, data));
        ChunkSnap read = new ChunkSnap(blocks, data, sky, blk);
        read.bare = !level.getBoolean("TerrainPopulated");
        return read;
    }

    /** Alpha 1.0 to Beta 1.2: the world keeps a file per chunk, two folders deep, its names in base 36. */
    private static final boolean CHUNK_FILES = !dev.betavk.hooks.McCompat.hasClass("net/minecraft/src/McRegionChunkLoader");

    private static File chunkFile(File dir, int cx, int cz) {
        return new File(dir, Integer.toString(cx & 63, 36) + "/" + Integer.toString(cz & 63, 36) + "/c." + Integer.toString(cx, 36) + "." + Integer.toString(cz, 36) + ".dat");
    }

    private static ChunkSnap readChunkFile(File dir, int cx, int cz) {
        File file = chunkFile(dir, cx, cz);
        if (!file.isFile()) return null;
        try (java.io.InputStream in = new java.io.FileInputStream(file)) {
            return snapOf((NBTTagCompound) Reader.READ.invoke(null, in), cx, cz);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /** The game's own "gzipped stream to tag", whatever this version calls it. */
    private static final class Reader {
        static final java.lang.reflect.Method READ = Arrays.stream(CompressedStreamTools.class.getMethods())
                .filter(m -> java.lang.reflect.Modifier.isStatic(m.getModifiers()) && m.getReturnType() == NBTTagCompound.class
                        && Arrays.equals(m.getParameterTypes(), new Class<?>[]{java.io.InputStream.class})).findFirst().orElseThrow();
    }

    private static ChunkSnap readRegion(File dir, int cx, int cz) {
        if (dir == null) return null;
        if (CHUNK_FILES) return readChunkFile(dir, cx, cz);
        File reg = new File(new File(dir, "region"), "r." + (cx >> 5) + "." + (cz >> 5) + ".mcr");
        if (!reg.isFile()) return null;
        try {
            NBTTagCompound root;
            synchronized (RegionFileCache.class) {
                DataInputStream in = RegionFileCache.getChunkInputStream(dir, cx, cz);
                if (in == null) return null;
                try {
                    root = CompressedStreamTools.func_1141_a(in);
                } finally {
                    in.close();
                }
            }
            return snapOf(root, cx, cz);
        } catch (Throwable ignored) {
            return null;
        }
    }

    /**
     * Test helper: the stand-in generator against chunks the game has really built (radius r around 0,0). "Invented" is a solid block in the
     * stand-in where the real chunk has air; "surface" is how many columns have the same top terrain block at the same height, plants aside.
     */
    public static String compareWithReal(World w, long seed, int r) {
        WorkerGen wg = new WorkerGen(w, seed);
        java.util.Map<String, Integer> differ = new java.util.HashMap<>();
        long solid = 0, invented = 0, columns = 0, sameTop = 0, realTree = 0, myTree = 0, bothTree = 0;
        for (int cx = -r; cx <= r; cx++) {
            for (int cz = -r; cz <= r; cz++) {
                Chunk real = w.getChunkFromChunkCoords(cx, cz);
                // Only chunks that are finished: the neighbours towards -x and -z decorate into them too.
                if (real == null || !real.isTerrainPopulated || !w.getChunkFromChunkCoords(cx - 1, cz).isTerrainPopulated
                        || !w.getChunkFromChunkCoords(cx, cz - 1).isTerrainPopulated || !w.getChunkFromChunkCoords(cx - 1, cz - 1).isTerrainPopulated) continue;
                if (dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER) BiomeSupport.loadBiomes(wg, cx, cz);
                byte[] mine = generateFallback(cx, cz, wg).blocks;
                for (int x = 1; x < 15; x++) {   // what shows: blocks with air or water beside them
                    for (int z = 1; z < 15; z++) {
                        for (int y = 40; y < 127; y++) {
                            int i = (x << 11) | (z << 7) | y;
                            int a = mine[i] & 255, b = real.blocks[i] & 255;
                            if (a == b || (a == 8 || a == 9) && (b == 8 || b == 9)) continue;
                            boolean shows = false;
                            for (int d : new int[]{1, -1, 128, -128, 2048, -2048}) {
                                int m = mine[i + d] & 255, o = real.blocks[i + d] & 255;
                                shows |= m == 0 || o == 0;
                            }
                            if (shows) differ.merge(a + " for " + b, 1, Integer::sum);
                        }
                    }
                }
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int base = (x << 11) | (z << 7), top = -1, myTop = -1;
                        for (int y = 127; y >= 0; y--) {
                            int a = mine[base | y] & 255, b = real.blocks[base | y] & 255;
                            if (a != 0 && a != 8 && a != 9) {
                                solid++;
                                if (b == 0) invented++;
                            }
                            if (myTop < 0 && terrain(a)) myTop = y;
                            if (top < 0 && terrain(b)) top = y;
                        }
                        for (int y = 0; y < 128; y++) {
                            int a = mine[base | y] & 255, b = real.blocks[base | y] & 255;
                            boolean ta = a == 17 || a == 18, tb = b == 17 || b == 18;
                            if (ta) myTree++;
                            if (tb) realTree++;
                            if (ta && a == b) bothTree++;
                        }
                        columns++;
                        if (top == myTop && top >= 0 && (mine[base | top] == real.blocks[base | top])) sameTop++;
                    }
                }
            }
        }
        System.out.println("[lodfly] visible differences (stand-in block for real block): " + differ.entrySet().stream()
                .sorted((a, b) -> b.getValue() - a.getValue()).limit(14).map(e -> e.getKey() + " x" + e.getValue()).collect(java.util.stream.Collectors.joining(", ")));
        System.out.printf("[lodfly] trees: %d trunk and leaf blocks in the real terrain, %d in the stand-ins; %.1f%% of the real ones are there, %.1f%% of the stand-in ones are real%n",
                realTree, myTree, 100.0 * bothTree / Math.max(1, realTree), 100.0 * bothTree / Math.max(1, myTree));
        return String.format("%d columns: %.2f%% same surface block and height; %.4f%% of stand-in blocks are air in the real terrain",
                columns, 100.0 * sameTop / Math.max(1, columns), 100.0 * invented / Math.max(1, solid));
    }

    /** Ground and water, not what grows or settles on it. */
    private static boolean terrain(int id) {
        return id != 0 && id != 6 && id != 17 && id != 18 && id != 31 && id != 32 && id != 37 && id != 38 && id != 39 && id != 40 && id != 78
                && id != 81 && id != 83 && id != 86;
    }

    private static ChunkSnap generateFallback(int cx, int cz, WorkerGen wg) {
        // Far tiles are generated without caves (see WorkerGen), so the two kinds are kept apart.
        long cached = key(cx, cz) ^ ((!wg.decorate ? 5L : wg.caves ? 1L : 2L) << 56);
        if (GenCache.get(cached, wg.genSnap)) {
            if (dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER) {
                BiomeSupport.fillClimate(wg, wg.genSnap);
            } else {
                Arrays.fill(wg.genSnap.temp, 0.5F);
                Arrays.fill(wg.genSnap.hum, 0.5F);
            }
            return wg.genSnap;
        }
        int[][] placed = wg.decorate ? decorationsAround(cx, cz, wg) : UNDECORATED;   // first: it borrows the same buffers
        byte[] blocks = wg.genBlocks;
        byte[] data = wg.genData;
        byte[] sky = wg.genSky;
        byte[] blk = wg.genBlk;
        Arrays.fill(data, (byte) 0);
        Arrays.fill(blk, (byte) 0);
        ChunkSnap snap = wg.genSnap;
        rawTerrain(cx, cz, wg);
        decorate(placed, blocks, data, false);
        applySnowAndIce(blocks, snap.temp, wg);
        fillLightFast(blocks, sky, dev.betavk.hooks.McCompat.isNether(wg.genWorld));
        GenCache.put(cached, snap);
        return snap;
    }

    /** Ground, water and caves of a chunk into wg.genBlocks, with its climate in wg.genSnap. Nothing decorated, no snow. */
    private static void rawTerrain(int cx, int cz, WorkerGen wg) {
        ChunkSnap snap = wg.genSnap;
        boolean climate = dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER;
        if (climate) {
            BiomeSupport.loadBiomes(wg, cx, cz);
        } else {
            Arrays.fill(snap.temp, 0.5F);
            Arrays.fill(snap.hum, 0.5F);
        }
        byte[] blocks = wg.genBlocks;
        long kept = key(cx, cz) ^ ((wg.caves ? 3L : 4L) << 56);
        if (GenCache.getBlocks(kept, blocks)) {
            if (climate) BiomeSupport.fillClimate(wg, snap);
            return;
        }
        Arrays.fill(blocks, (byte) 0);
        ChunkProviderGenerate p = wg.provider;
        p.rand.setSeed((long) cx * 341873128712L + (long) cz * 132897987541L);
        if (climate) {
            BiomeSupport.generateAndReplace(wg, cx, cz, blocks);
            BiomeSupport.fillClimate(wg, snap);
        } else {
            LegacyGen.generateAndReplace(p, cx, cz, blocks);
            if (wg.caves) LegacyGen.carve(p, wg.genWorld, cx, cz, blocks);
        }
        GenCache.putBlocks(kept, blocks);
    }

    private static final int MAX_DECORATIONS = 12000;
    private static final java.util.Map<Long, int[]> decorations = java.util.Collections.synchronizedMap(
            new java.util.LinkedHashMap<>(1024, 0.75F, true) {
                @Override protected boolean removeEldestEntry(java.util.Map.Entry<Long, int[]> e) {
                    return size() > MAX_DECORATIONS;
                }
            });
    private static volatile boolean decorationFailed;

    /**
     * What decorating each of the four chunks that reach into (cx, cz) places. Decorating chunk P writes into P and its neighbours towards +x and
     * +z, so these are (cx, cz) and the ones towards -x and -z. Entry i belongs to the chunk (cx - (i &amp; 1), cz - (i &gt;&gt; 1)).
     */
    private static int[][] decorationsAround(int cx, int cz, WorkerGen wg) {
        int[][] placed = new int[4][];
        for (int i = 0; i < 4; i++) placed[i] = decorationOf(cx - (i & 1), cz - (i >> 1), wg);
        return placed;
    }

    /** Runs the game's own decoration of chunk (px, pz) on a scratch copy of the terrain, so trees and lakes stand where they really will. */
    private static int[] decorationOf(int px, int pz, WorkerGen wg) {
        long k = (key(px, pz) << 1) ^ (wg.caves ? 1 : 0);
        int[] done = decorations.get(k);
        if (done != null) return done;
        if (dev.betavk.hooks.McCompat.isNether(wg.genWorld)) return NOTHING;
        for (int i = 0; i < 4; i++) {
            rawTerrain(px + (i & 1), pz + (i >> 1), wg);
            System.arraycopy(wg.genBlocks, 0, wg.scratch.blocks[i], 0, 32768);
        }
        wg.scratch.begin(px, pz);
        wg.genWorld.decor = wg.scratch;
        try {
            wg.provider.populate(wg.provider, px, pz);
        } catch (Throwable t) {   // keep what was placed before it gave up
            if (!decorationFailed) {
                decorationFailed = true;
                System.out.println("[lod] decorating a stand-in stopped early: " + t);
                t.printStackTrace(System.out);
            }
        } finally {
            wg.genWorld.decor = null;
        }
        done = wg.scratch.writes();
        decorations.put(k, done);
        return done;
    }

    private static final int[] NOTHING = new int[0];
    private static final int[][] UNDECORATED = {NOTHING, NOTHING, NOTHING, NOTHING};

    /** Puts the placed blocks that fall in this chunk into its arrays; with onlyPlants, just trees and plants, and only into open air. */
    private static void decorate(int[][] placed, byte[] blocks, byte[] data, boolean onlyPlants) {
        for (int i = 0; i < 4; i++) {
            int ox = (i & 1) << 4, oz = (i >> 1) << 4;   // where this chunk lies, seen from the decorated one
            for (int w : placed[i]) {
                int x = (w & 31) - ox, z = ((w >> 5) & 31) - oz;
                if ((x & ~15) != 0 || (z & ~15) != 0) continue;
                int y = (w >> 10) & 127, id = (w >> 17) & 255, idx = (x << 11) | (z << 7) | y;
                if (id == 78) continue;   // snow is laid afterwards, over everything
                if (onlyPlants && (blocks[idx] != 0 || (id != 17 && id != 18 && id != 81 && id != 83 && id != 86))) continue;
                blocks[idx] = (byte) id;
                setNibble(data, idx, (w >> 25) & 15);
            }
        }
    }

    private static void setNibble(byte[] arr, int idx, int val) {
        int i = idx >>> 1;
        arr[i] = (byte) ((idx & 1) == 0 ? (arr[i] & 0xF0) | val : (arr[i] & 0x0F) | (val << 4));
    }

    private static void applySnowAndIce(byte[] blocks, float[] temp, WorkerGen wg) {
        boolean biomes = dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER;
        if (!biomes && !wg.genWorld.winter) return;   // no biomes: snow only in a winter world
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int base = (lx << 11) | (lz << 7);
                int y = 127;
                while (y > 0) {
                    int id = blocks[base | y] & 255;
                    if (id != 0 && Block.lightOpacity[id] != 0) break;
                    y--;
                }
                int top = y + 1;
                if (top >= 127) continue;
                double adj = !biomes ? 0 : temp[(lx << 4) | lz] - ((top - 64) / 64.0) * 0.3;
                if (adj >= 0.5) continue;
                int id = blocks[base | y] & 255;
                // Snow settles on full blocks but ice, and on leaves. (The material's own "solid" test is named differently in older versions.)
                if (id != 0 && id != 79 && blocks[base | top] == 0 && (Block.opaqueCubeLookup[id] || id == 18)) {
                    blocks[base | top] = 78;
                }
            }
        }
    }

    private static void fillLightFast(byte[] blocks, byte[] sky, boolean hasNoSky) {
        if (hasNoSky) {
            Arrays.fill(sky, (byte) 0);
            return;
        }
        int[] opTable = Block.lightOpacity;
        for (int lx = 0; lx < 16; lx++) {
            for (int lz = 0; lz < 16; lz++) {
                int base = (lx << 11) | (lz << 7);
                int level = 15;
                for (int y = 127; y >= 1; y -= 2) {
                    int idxOdd = base | y;
                    int idOdd = blocks[idxOdd] & 255;
                    int opOdd = opTable[idOdd];
                    if (opOdd >= 255) level = 0;
                    else if (level > 0 && opOdd > 0) level = Math.max(0, level - opOdd);
                    int sOdd = level;

                    int idxEven = idxOdd - 1;
                    int idEven = blocks[idxEven] & 255;
                    int opEven = opTable[idEven];
                    if (opEven >= 255) level = 0;
                    else if (level > 0 && opEven > 0) level = Math.max(0, level - opEven);
                    int sEven = level;

                    sky[idxEven >>> 1] = (byte) ((sEven & 15) | ((sOdd & 15) << 4));
                }
            }
        }
    }

    private static final class BiomeSupport {
        static void loadBiomes(WorkerGen wg, int cx, int cz) {
            net.minecraft.src.WorldChunkManager mgr = (net.minecraft.src.WorldChunkManager) wg.manager;
            wg.biomes = mgr.loadBlockGeneratorData((net.minecraft.src.BiomeGenBase[]) wg.biomes, cx * 16, cz * 16, 16, 16);
        }

        static void fillClimate(WorkerGen wg, ChunkSnap snap) {
            net.minecraft.src.WorldChunkManager mgr = (net.minecraft.src.WorldChunkManager) wg.manager;
            for (int i = 0; i < 256; i++) {
                snap.temp[i] = (float) mgr.temperature[i];
                snap.hum[i] = (float) mgr.humidity[i];
            }
        }

        static void generateAndReplace(WorkerGen wg, int cx, int cz, byte[] blocks) {
            net.minecraft.src.WorldChunkManager mgr = (net.minecraft.src.WorldChunkManager) wg.manager;
            net.minecraft.src.BiomeGenBase[] arr = (net.minecraft.src.BiomeGenBase[]) wg.biomes;
            wg.provider.generateTerrain(cx, cz, blocks, arr, mgr.temperature);
            wg.provider.replaceBlocksForBiome(cx, cz, blocks, arr);
            if (wg.caves) try {
                Caves.carve(wg, cx, cz, blocks);
            } catch (LinkageError olderGame) {
                // versions without this generator: their caves are not reproduced
            }
        }
    }

    private static final class Caves {
        static void carve(WorkerGen wg, int cx, int cz, byte[] blocks) {
            wg.provider.field_902_u.func_867_a(wg.provider, wg.genWorld, cx, cz, blocks);
        }
    }

    /** Alpha 1.0 and 1.1: the ground, surface and caves of a chunk, as the game's own generator leaves them before lighting. */
    public static void legacyTerrain(ChunkProviderGenerate p, GenWorld genWorld, int cx, int cz, byte[] blocks) {
        p.rand.setSeed((long) cx * 341873128712L + (long) cz * 132897987541L);
        LegacyGen.generateAndReplace(p, cx, cz, blocks);
        LegacyGen.carve(p, genWorld, cx, cz, blocks);
    }

    private static final class LegacyGen {
        private static final java.lang.invoke.MethodHandle GEN;
        private static final java.lang.invoke.MethodHandle REPL;
        static {
            java.lang.invoke.MethodHandle g = null, r = null;
            try {
                var lookup = java.lang.invoke.MethodHandles.publicLookup();
                var mt = java.lang.invoke.MethodType.methodType(void.class, int.class, int.class, byte[].class);
                g = lookup.findVirtual(ChunkProviderGenerate.class, "generateTerrain", mt);
                try {
                    r = lookup.findVirtual(ChunkProviderGenerate.class, "replaceSurfaceBlocks", mt);
                } catch (NoSuchMethodException e) {
                    r = lookup.findVirtual(ChunkProviderGenerate.class, "replaceBlocks", mt);
                }
            } catch (Throwable ignored) {}
            GEN = g;
            REPL = r;
        }

        // Caves: Alpha 1.0 digs them in a method of the generator, Alpha 1.1 in a cave generator it keeps in a field.
        private static final java.lang.reflect.Method DIG = method(ChunkProviderGenerate.class, "c", int.class, int.class, byte[].class);
        private static final java.lang.reflect.Field CAVES = caveField();
        private static final java.lang.reflect.Method CARVE = CAVES == null ? null
                : method(CAVES.getType(), "generate", ChunkProviderGenerate.class, World.class, int.class, int.class, byte[].class);

        private static java.lang.reflect.Method method(Class<?> owner, String name, Class<?>... types) {
            try {
                var m = owner.getDeclaredMethod(name, types);
                m.setAccessible(true);
                return m;
            } catch (NoSuchMethodException | NoClassDefFoundError e) {
                return null;
            }
        }

        private static java.lang.reflect.Field caveField() {
            try {
                var f = ChunkProviderGenerate.class.getDeclaredField("caveGenerator");
                f.setAccessible(true);
                return f;
            } catch (NoSuchFieldException e) {
                return null;
            }
        }

        static void carve(ChunkProviderGenerate provider, GenWorld genWorld, int cx, int cz, byte[] blocks) {
            try {
                if (CARVE != null) CARVE.invoke(CAVES.get(provider), provider, genWorld, cx, cz, blocks);
                else if (DIG != null) DIG.invoke(provider, cx, cz, blocks);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("caves for a stand-in", e);
            }
        }

        static void generateAndReplace(ChunkProviderGenerate p, int cx, int cz, byte[] blocks) {
            try {
                if (GEN != null) GEN.invokeExact(p, cx, cz, blocks);
                if (REPL != null) REPL.invokeExact(p, cx, cz, blocks);
            } catch (Throwable t) {
                throw new RuntimeException(t);
            }
        }
    }
}