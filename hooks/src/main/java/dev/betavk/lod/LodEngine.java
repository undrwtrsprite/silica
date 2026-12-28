package dev.betavk.lod;

import dev.betavk.hooks.Opts;
import dev.betavk.render.Gfx;
import dev.betavk.render.vulkan.VulkanRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.src.Chunk;
import net.minecraft.src.EntityLiving;
import net.minecraft.src.Frustrum;
import net.minecraft.src.RenderGlobal;
import net.minecraft.src.World;
import net.minecraft.src.WorldRenderer;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.PriorityBlockingQueue;

/**
 * Chunk-aligned real-block LOD quadtree (levels 1..4) covering beyond RenderGlobal's real chunks.
 * Reads player edits & saved McRegion disk chunks first, falling back to procedural seed generation.
 */
public final class LodEngine {
    private LodEngine() {
    }

    private static final int WORKERS = Integer.getInteger("betavk.lodworkers",
            Math.max(2, Math.min(4, Runtime.getRuntime().availableProcessors() / 2 - 1)));
    private static final int UPLOAD_BUDGET_INTS = Integer.getInteger("betavk.lodbudget", 800_000);
    private static final long MAX_CACHE_BYTES = (long) Integer.getInteger("betavk.lodcachemb", 160) << 20;
    private static final int GPU_EVICT_FRAMES = 900;
    private static final int DATA_QUEUE_CAP = 8192;

    private record Job(boolean mesh, LodNode node, int prio, int epoch, int version) {
    }

    private record BuiltMesh(LodNode node, int epoch, int version, int lightSub, boolean fancy, int betterGrass, int nbMask, LodMesher.Mesh mesh) {
    }

    private static final ConcurrentHashMap<Long, LodNode> nodes = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<Long, LodNode> readyNodes = new ConcurrentHashMap<>();
    private static final Set<Long> selectedKeys = new HashSet<>();
    private static final List<LodNode> selectedList = new ArrayList<>();
    // selectedList is filled one 128-block square at a time: where each square's pieces end, so one out of view is skipped whole.
    private static int[] squareEnd = new int[512], squareX = new int[512], squareZ = new int[512];
    private static int squares;
    private static final List<LodNode> pendingMesh = new ArrayList<>();
    private static final List<LodNode> visible = new ArrayList<>();
    private static final List<LodNode> visibleTrans = new ArrayList<>();
    private static final List<Integer> pendingDelete = new ArrayList<>();
    private static final PriorityBlockingQueue<Job> jobs = new PriorityBlockingQueue<>(128, Comparator.comparingInt(Job::prio));
    private static final ConcurrentLinkedQueue<BuiltMesh> done = new ConcurrentLinkedQueue<>();
    private static final ConcurrentHashMap<Long, Object> buildLocks = new ConcurrentHashMap<>();

    private static volatile int epoch;
    private static volatile World activeWorld;
    private static volatile long worldSeed;
    private static boolean workersStarted;
    private static int frameNo;
    private static int lastRealChunks = -1, lastLodChunks = -1;
    private static int lastCamCX = Integer.MIN_VALUE, lastCamCZ = Integer.MIN_VALUE;
    public static int drawnLastFrame;
    private static final long SELECT_EVERY_NS = 100_000_000L;
    private static long lastSelectAt;
    private static int selection;   // which layout pass a node was last listed by
    private static final Frustrum sharedFrustum = new Frustrum();

    public static int jobsWaiting() {
        return jobs.size() + done.size();
    }

    /** Test helper: what the LOD system is holding. "orphans" are built nodes nothing tracks any more, so they can never be freed or refreshed. */
    public static String memoryStats() {
        int orphans = 0;
        for (var e : readyNodes.entrySet()) if (nodes.get(e.getKey()) != e.getValue()) orphans++;
        return "lod nodes " + nodes.size() + ", built " + readyNodes.size() + ", orphans " + orphans;
    }

    /** Test helper: true if a built LOD node contains any voxel with the given block ID. */
    public static boolean nodeHasBlock(int level, int gx, int gz, int blockId) {
        LodNode n = readyNodes.get(key(level, gx, gz));
        if (n == null || !n.dataReady) return false;
        int[] v = n.vox;
        for (int i = 0; i < v.length; i++) {
            if (LodNode.id(v[i]) == blockId) return true;
        }
        return false;
    }

    /** Test helper: minimum Chebyshev distance in chunks from (camCX, camCZ) to any drawn LOD node (or MAX_VALUE). */
    public static int minDrawnCheb(int camCX, int camCZ) {
        int min = Integer.MAX_VALUE;
        for (int i = 0, sz = visible.size(); i < sz; i++) {
            LodNode n = visible.get(i);
            int c0x = n.gx * n.span, c1x = c0x + n.span - 1;
            int c0z = n.gz * n.span, c1z = c0z + n.span - 1;
            int dx = camCX < c0x ? c0x - camCX : camCX > c1x ? camCX - c1x : 0;
            int dz = camCZ < c0z ? c0z - camCZ : camCZ > c1z ? camCZ - c1z : 0;
            int d = Math.max(dx, dz);
            if (d < min) min = d;
        }
        return min;
    }

    public static long key(int level, int gx, int gz) {
        return mix(((long) level << 56) | ((long) (gx & 0xFFFFFFFL) << 28) | (gz & 0xFFFFFFFL));
    }

    /**
     * Scrambles a packed coordinate, one to one. A Long's hash folds its two halves together, so coordinates packed side by side put thousands
     * of keys into a handful of buckets, and looking them up took half of every frame.
     */
    static long mix(long packed) {
        return packed * 0x9E3779B97F4A7C15L;
    }

    public static boolean isActive(Minecraft mc) {
        if (mc == null || mc.theWorld == null || mc.theWorld != activeWorld) return false;
        if (dev.betavk.hooks.McCompat.HAS_WORLD_SETTINGS) return false;
        if (dev.betavk.hooks.McCompat.isNether(mc.theWorld)) return false;
        int lod = Opts.effectiveLodChunks(mc.gameSettings);
        int real = Opts.effectiveChunks(mc.gameSettings);
        return lod > real;
    }

    private static double builtEdge, shownEdge;
    private static long shownAt;
    private static long shortSince;   // when the built terrain last fell short of the fog

    /**
     * How far the fog may reach: to the nearest stand-in that is still being generated, so the last chunk is always inside it. It moves out
     * as terrain fills in and otherwise holds still: pieces are remade all the time while you move, and following each one made the fog
     * swell and shrink. It only comes in when a gap stays for seconds, or opens far inside it.
     */
    public static float fogEdge(float realFar, float far) {
        double target = Math.max(realFar, Math.min(far, builtEdge));
        long now = System.nanoTime();
        double dt = Math.min(0.25, (now - shownAt) / 1e9);
        shownAt = now;
        shownEdge = Math.max(realFar, Math.min(far, shownEdge));
        if (target >= shownEdge * 0.95) shortSince = 0;
        else if (shortSince == 0) shortSince = now;
        if (target > shownEdge) shownEdge += (target - shownEdge) * (1.0 - Math.exp(-dt / 1.5));
        else if (shortSince != 0 && (now - shortSince > 4_000_000_000L || target < shownEdge * 0.5)) {
            shownEdge += (target - shownEdge) * (1.0 - Math.exp(-dt / 2.0));
        }
        return (float) shownEdge;
    }

    /** Distance from the camera to the nearest selected node with nothing to draw yet. */
    private static double nearestMissing(double camX, double camZ, double maxBlocks) {
        double edge = maxBlocks;
        for (int i = 0, sz = selectedList.size(); i < sz; i++) {
            LodNode n = selectedList.get(i);
            if (n.dataReady) continue;
            double size = n.span * 16.0, minX = n.gx * size, minZ = n.gz * size;
            edge = Math.min(edge, Math.hypot(Math.max(Math.max(minX - camX, camX - minX - size), 0.0), Math.max(Math.max(minZ - camZ, camZ - minZ - size), 0.0)));
        }
        return edge;
    }

    public static float effectiveFarPlane(Minecraft mc, float realFar) {
        if (!isActive(mc)) return realFar;
        return Math.max(realFar, Opts.effectiveLodChunks(mc.gameSettings) * 16.0F);
    }

    /** World switched or closed. */
    public static void reset(World w) {
        epoch++;
        jobs.clear();
        done.clear();
        selection++;
        selectedKeys.clear();
        selectedList.clear();
        squares = 0;
        pendingMesh.clear();
        visible.clear();
        visibleTrans.clear();
        buildLocks.clear();
        readyNodes.clear();
        for (LodNode n : nodes.values()) {
            if (n.opaqueList >= 0) pendingDelete.add(n.opaqueList);
            if (n.transList >= 0) pendingDelete.add(n.transList);
        }
        nodes.clear();
        // Freed now rather than on the next world render: the title screen never renders one.
        deletePendingLists();
        LodChunkSource.reset(w);
        activeWorld = w;
        worldSeed = dev.betavk.hooks.McCompat.worldSeed(w);
        LodDiskCache.reset(LodChunkSource.saveDirectory(), worldSeed);
        lastRealChunks = -1;
        lastLodChunks = -1;
        builtEdge = shownEdge = 0;
    }

    /** Game thread: a chunk was explicitly edited or saved — capture it if changed and rebuild L0..L4 nodes. */
    public static void onChunkEdited(World w, Chunk c) {
        if (w == null || c == null || w != activeWorld || dev.betavk.hooks.McCompat.isNether(w)) return;
        if (!Opts.lodEnabled || Opts.lodChunks <= 0) return;
        if (!LodChunkSource.captureIfChanged(c)) return;
        invalidateChunk(c.xPosition, c.zPosition, 4);
    }

    /** Game thread: minor live block change inside render distance — skip unchanged blocks and only refresh L0..L2. */
    public static void onBlockEdited(World w, Chunk c) {
        if (w == null || c == null || w != activeWorld || dev.betavk.hooks.McCompat.isNether(w)) return;
        if (!Opts.lodEnabled || Opts.lodChunks <= 0) return;
        if (!LodChunkSource.captureIfChanged(c)) return;
        invalidateChunk(c.xPosition, c.zPosition, 2);
    }

    public static void invalidateChunk(int cx, int cz) {
        invalidateChunk(cx, cz, 4);
    }

    private static void invalidateChunk(int cx, int cz, int maxLevel) {
        LodDiskCache.invalidateChunk(cx, cz, maxLevel);
        for (int lvl = 0; lvl <= maxLevel; lvl++) {
            int shift = lvl <= 1 ? 0 : (lvl - 1);
            LodNode n = nodes.get(key(lvl, cx >> shift, cz >> shift));
            if (n != null) {
                n.edits++;
                n.dataDirty = true;
                n.version++;
            }
        }
    }

    private static final boolean ORDER_TEST = Boolean.getBoolean("betavk.test.order");

    private static void startWorkers() {
        if (workersStarted) return;
        workersStarted = true;
        for (int i = 0; i < WORKERS; i++) {
            Thread t = new Thread(LodEngine::workerLoop, "LOD builder " + i);
            t.setDaemon(true);
            t.setPriority(Thread.NORM_PRIORITY - 1);
            t.start();
        }
    }

    /** Samples a neighbor voxel across LOD levels (L0..L4) or live captured chunks so level transitions and real-chunk seams never emit underground cliff curtains. */
    static int sampleCrossLevel(LodNode node, int vx, int vy, int vz) {
        int wx = node.gx * node.span * 16 + vx * node.scaleXZ + (node.scaleXZ >> 1);
        int wy = Math.max(0, Math.min(127, vy * node.scaleY + (node.scaleY >> 1)));
        int wz = node.gz * node.span * 16 + vz * node.scaleXZ + (node.scaleXZ >> 1);
        int cx = wx >> 4, cz = wz >> 4;

        for (int lvl = 0; lvl <= 4; lvl++) {
            int shift = lvl <= 1 ? 0 : (lvl - 1);
            LodNode other = readyNodes.get(key(lvl, cx >> shift, cz >> shift));
            if (other != null && other.dataReady) {
                int ox = Math.floorDiv(wx, other.scaleXZ) - (other.gx * other.dim);
                int oz = Math.floorDiv(wz, other.scaleXZ) - (other.gz * other.dim);
                int oy = Math.min(other.h - 1, wy / other.scaleY);
                if (ox >= 0 && ox < other.dim && oz >= 0 && oz < other.dim) {
                    return other.get(ox, oy, oz);
                }
            }
        }
        LodChunkSource.ChunkSnap snap = LodChunkSource.peekSnap(cx, cz);
        if (snap != null) {
            int id = snap.blocks[((wx & 15) << 11) | ((wz & 15) << 7) | wy] & 255;
            if (id != 0) return LodNode.pack(id, 0, 15, 0, 0);
            return LodNode.pack(0, 0, 15, 0, 0);
        }
        // Unloaded outer horizon edge: hide underground skirts below sea level so the world edge doesn't hang stone walls into the void.
        if (wy < 62) return LodNode.pack(1, 0, 0, 0, 0);
        // At the surface of the sea, take it that the water carries on: treating it as air draws a wall of water down the edge of every tile.
        if (wy <= 64) return LodNode.pack(9, 0, 15, 0, 0);
        return LodNode.pack(0, 0, 15, 0, 0);
    }

    private static int neighborMask(LodNode n) {
        int mask = 0;
        int c0x = n.gx * n.span, c1x = c0x + n.span - 1;
        int c0z = n.gz * n.span, c1z = c0z + n.span - 1;
        for (int k = 0; k < 4; k++) {
            int px = k == 0 ? c0x - 1 : k == 1 ? c1x + 1 : c0x, pz = k == 2 ? c0z - 1 : k == 3 ? c1z + 1 : c0z;
            boolean found = LodChunkSource.peekSnap(px, pz) != null;
            for (int lvl = 0; lvl <= 4 && !found; lvl++) {
                int shift = lvl <= 1 ? 0 : (lvl - 1);
                LodNode other = readyNodes.get(key(lvl, px >> shift, pz >> shift));
                if (other != null && other.dataReady) found = true;
            }
            if (found) mask |= 1 << k;
        }
        return mask;
    }

    private static void workerLoop() {
        LodChunkSource.WorkerGen wg = null;
        int wgEpoch = -1;
        LodMesher.Scratch scratch = new LodMesher.Scratch();

        while (true) {
            Job j;
            try {
                j = jobs.take();
            } catch (InterruptedException e) {
                return;
            }
            LodNode node = j.node;
            if (j.epoch != epoch || activeWorld == null) {
                if (j.mesh) node.queuedMesh = false;
                else node.queuedData = false;
                continue;
            }
            World w = activeWorld;

            try {
                if (wg == null || wgEpoch != j.epoch) {
                    wg = new LodChunkSource.WorkerGen(w, worldSeed);
                    wgEpoch = j.epoch;
                }
                if (j.mesh) {
                    if (!node.dataReady || node.version != j.version) continue;
                    LodNode[] nb = {
                            readyNodes.get(key(node.level, node.gx - 1, node.gz)),
                            readyNodes.get(key(node.level, node.gx + 1, node.gz)),
                            readyNodes.get(key(node.level, node.gx, node.gz - 1)),
                            readyNodes.get(key(node.level, node.gx, node.gz + 1))
                    };
                    int nbMask = neighborMask(node);
                    float[] table = dev.betavk.hooks.McCompat.lightBrightnessTable(w);
                    int skySub = w.skylightSubtracted;
                    var mcInst = dev.betavk.hooks.McCompat.minecraft;
                    boolean fancy = mcInst == null || mcInst.gameSettings.fancyGraphics;
                    int bg = Opts.betterGrass;
                    LodMesher.Mesh m = LodMesher.mesh(node, nb, table, skySub, fancy, scratch);
                    place(node, m);
                    done.add(new BuiltMesh(node, j.epoch, node.version, skySub, fancy, bg, nbMask, m));
                } else {
                    ensureData(wg, node.level, node.gx, node.gz, j.epoch);
                }
            } catch (Throwable t) {
                t.printStackTrace();
            } finally {
                if (j.mesh) node.queuedMesh = false;
                else node.queuedData = false;
            }
        }
    }

    private static LodNode ensureData(LodChunkSource.WorkerGen wg, int level, int gx, int gz, int ep) {
        long k = key(level, gx, gz);
        LodNode n = readyNodes.get(k);
        if (n != null && n.dataReady && !n.dataDirty) return n;

        Object lock = buildLocks.computeIfAbsent(k, kk -> new Object());
        synchronized (lock) {
            if (ep != epoch) return null;
            n = nodes.get(k);
            if (n == null) return null;
            if (n.dataReady && !n.dataDirty) return n;

            boolean wasDirty = n.dataDirty;
            int seen = n.edits;
            boolean loadedFromDisk = !wasDirty && LodDiskCache.load(n);
            if (!loadedFromDisk) {
                if (level <= 1) {
                    LodChunkSource.ChunkSnap snap = LodChunkSource.fetch(gx, gz, wg);
                    LodDownsampler.fromChunk(snap, n);
                } else if (level >= 3 && !LodChunkSource.hasAnySavedChunk(gx * n.span, gz * n.span, n.span)) {
                    buildCoarseProcedural(wg, n, ep);
                } else {
                    LodNode[] ch = new LodNode[4];
                    int cLvl = level - 1;
                    for (int dz = 0; dz < 2; dz++) {
                        for (int dx = 0; dx < 2; dx++) {
                            int cgx = (gx << 1) + dx, cgz = (gz << 1) + dz;
                            long ck = key(cLvl, cgx, cgz);
                            LodNode child = readyNodes.get(ck);
                            if (child == null) {
                                child = new LodNode(cLvl, cgx, cgz);
                                // Transient child if not tracked in active quadtree
                                if (cLvl == 1) {
                                    LodDownsampler.fromChunk(LodChunkSource.fetch(cgx, cgz, wg), child);
                                } else {
                                    child = buildTransient(wg, cLvl, cgx, cgz, ep);
                                }
                            } else if (!child.dataReady || child.dataDirty) {
                                if (cLvl == 1) {
                                    int childSeen = child.edits;
                                    LodDownsampler.fromChunk(LodChunkSource.fetch(cgx, cgz, wg), child);
                                    refilled(child, childSeen);
                                    publish(ck, child);
                                    LodDiskCache.saveAsync(child);
                                } else {
                                    child = ensureData(wg, cLvl, cgx, cgz, ep);
                                }
                            }
                            if (child == null) return null;   // evicted or the world changed while building
                            ch[(dz << 1) | dx] = child;
                        }
                    }
                    if (ep != epoch) return null;
                    LodDownsampler.mipNode(n, ch);
                }
            }
            if (ep != epoch) return null;
            if (wasDirty) refilled(n, seen);
            publish(k, n);
            if (!loadedFromDisk) LodDiskCache.saveAsync(n);
        }
        buildLocks.remove(k);
        return n;
    }

    /** Worker: new data is in. An edit made while it was being read leaves the node dirty, so it is read again. */
    private static void refilled(LodNode n, int editsBefore) {
        if (n.edits == editsBefore) n.dataDirty = false;
        n.version++;   // a mesh made from the old data is out of date
    }

    /** Worker: offers a built node to the others, unless the game thread evicted it meanwhile (it would then be held, and never refreshed, forever). */
    private static void publish(long k, LodNode n) {
        readyNodes.put(k, n);
        if (nodes.get(k) != n) readyNodes.remove(k, n);
    }

    private static void buildCoarseProcedural(LodChunkSource.WorkerGen wg, LodNode out, int ep) {
        int span = out.span;
        int cx0 = out.gx * span;
        int cz0 = out.gz * span;
        for (int dz = 0; dz < span; dz++) {
            for (int dx = 0; dx < span; dx++) {
                if (ep != epoch) return;
                wg.caves = out.level < 3;
                wg.decorate = out.level < 4;   // in the farthest tiles (16 x 4 x 16 blocks a cell) a tree is not a cell's worth of anything
                LodChunkSource.ChunkSnap snap = LodChunkSource.fetch(cx0 + dx, cz0 + dz, wg);
                wg.caves = true;
                wg.decorate = true;
                LodDownsampler.fromChunkCoarse(snap, out, dx, dz);
            }
        }
        out.dataReady = true;
    }

    private static LodNode buildTransient(LodChunkSource.WorkerGen wg, int level, int gx, int gz, int ep) {
        if (ep != epoch) return null;
        if (level == 1) {
            LodNode n = new LodNode(1, gx, gz);
            LodDownsampler.fromChunk(LodChunkSource.fetch(gx, gz, wg), n);
            return n;
        }
        if (level >= 3 && !LodChunkSource.hasAnySavedChunk(gx * (1 << (level - 1)), gz * (1 << (level - 1)), 1 << (level - 1))) {
            LodNode out = new LodNode(level, gx, gz);
            buildCoarseProcedural(wg, out, ep);
            return out;
        }
        LodNode[] ch = new LodNode[4];
        for (int dz = 0; dz < 2; dz++) {
            for (int dx = 0; dx < 2; dx++) {
                int cgx = (gx << 1) + dx, cgz = (gz << 1) + dz;
                LodNode cached = readyNodes.get(key(level - 1, cgx, cgz));
                ch[(dz << 1) | dx] = (cached != null && cached.dataReady && !cached.dataDirty)
                        ? cached : buildTransient(wg, level - 1, cgx, cgz, ep);
            }
        }
        LodNode out = new LodNode(level, gx, gz);
        LodDownsampler.mipNode(out, ch);
        return out;
    }

    /**
     * True if chunk (cx, cz) has its active in-frustum RenderGlobal sections built (ignoring sealed underground cy=0
     * sections culled by CaveCull so surface chunks in front of the player are never overwritten by LOD1).
     */
    static boolean isRealChunkCovered(RenderGlobal rg, int cx, int cz) {
        WorldRenderer[] wrs = rg.worldRenderers;
        int W = rg.renderChunksWide, T = rg.renderChunksTall, D = rg.renderChunksDeep;
        if (wrs == null || W <= 0 || T <= 0 || D <= 0) return false;
        int gx = cx % W, gz = cz % D;
        if (gx < 0) gx += W;
        if (gz < 0) gz += D;
        int wx = cx << 4, wz = cz << 4;
        WorldRenderer w0 = wrs[gz * T * W + gx];
        if (w0.posX != wx || w0.posZ != wz) return false;
        boolean anyInit = false;
        boolean groundInit = false;
        for (int cy = 0; cy < T; cy++) {
            WorldRenderer w = wrs[(gz * T + cy) * W + gx];
            if (w.isInitialized) {
                if (dev.betavk.hooks.mesh.ChunkRise.rising(w)) return false;   // keep the stand-in under a column that is still rising
                anyInit = true;
                if (cy >= 1 && cy <= 5) groundInit = true;
            } else if (w.isInFrustum && cy >= 1) {
                return false;   // a section on screen is still to be built, hilltops included
            }
        }
        return groundInit || anyInit;
    }

    /**
     * Test helper: chunks within the render distance and on screen that show neither finished real terrain nor a drawn LOD node. Judges "finished"
     * itself (every on-screen section above the lowest built), so it does not share the renderer's own idea of covered.
     */
    public static int nearHoles(Minecraft mc) {
        RenderGlobal rg = mc.renderGlobal;
        WorldRenderer[] wrs = rg.worldRenderers;
        var p = mc.thePlayer;
        int pcx = (int) Math.floor(p.posX) >> 4, pcz = (int) Math.floor(p.posZ) >> 4;
        int r = Opts.effectiveChunks(mc.gameSettings) - 1, holes = 0;
        int W = rg.renderChunksWide, T = rg.renderChunksTall, D = rg.renderChunksDeep;
        for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
                if (!sharedFrustum.isBoxInFrustum(cx * 16.0, 56.0, cz * 16.0, cx * 16.0 + 16, 72.0, cz * 16.0 + 16)) continue;
                boolean real = true;
                for (int cy = 1; cy < T && real; cy++) {
                    WorldRenderer w = wrs[(Math.floorMod(cz, D) * T + cy) * W + Math.floorMod(cx, W)];
                    real = w.posX == cx << 4 && w.posZ == cz << 4 && (!w.isInFrustum || w.isInitialized);
                }
                if (real) continue;
                boolean drawn = false;
                for (LodNode n : visible) {
                    int x0 = n.gx * n.span, z0 = n.gz * n.span;
                    if (cx >= x0 && cx < x0 + n.span && cz >= z0 && cz < z0 + n.span) {
                        drawn = true;
                        break;
                    }
                }
                if (!drawn) holes++;
            }
        }
        return holes;
    }

    /**
     * Test helper, for terrain without stand-ins: on-screen chunks within the render distance that are still missing although a chunk at least two
     * further away is already showing (the gaps of sky in the middle of loaded ground).
     */
    public static int outOfOrder(Minecraft mc) {
        RenderGlobal rg = mc.renderGlobal;
        var p = mc.thePlayer;
        int pcx = (int) Math.floor(p.posX) >> 4, pcz = (int) Math.floor(p.posZ) >> 4;
        int r = Opts.effectiveChunks(mc.gameSettings) - 1;
        double farthest = 0;
        List<Double> missing = new ArrayList<>();
        for (int cx = pcx - r; cx <= pcx + r; cx++) {
            for (int cz = pcz - r; cz <= pcz + r; cz++) {
                if (!sharedFrustum.isBoxInFrustum(cx * 16.0, 56.0, cz * 16.0, cx * 16.0 + 16, 72.0, cz * 16.0 + 16)) continue;
                double d = Math.hypot(cx - pcx, cz - pcz);
                if (isRealChunkCovered(rg, cx, cz)) farthest = Math.max(farthest, d);
                else missing.add(d);
            }
        }
        int n = 0;
        for (double d : missing) if (d < farthest - 2) n++;
        return n;
    }

    public static boolean hasStandIn(int cx, int cz) {
        return Opts.lodEnabled && (isListed(0, cx, cz) || isListed(1, cx, cz));
    }

    static long nextFrame() {
        return frameNo + 1;
    }

    private static boolean isListed(int level, int cx, int cz) {
        LodNode n = nodes.get(key(level, cx, cz));
        return n != null && n.selection == selection && n.dataReady && n.opaqueList >= 0;
    }

    private static boolean isNodeBaked(int level, int gx, int gz) {
        LodNode n = nodes.get(key(level, gx, gz));
        return n != null && n.dataReady && n.opaqueList >= 0;
    }

    private static LodNode trackNode(int level, int gx, int gz, double d) {
        long k = key(level, gx, gz);
        selectedKeys.add(k);
        LodNode node = nodes.get(k);
        if (node == null) {
            node = new LodNode(level, gx, gz);
            nodes.put(k, node);
        }
        node.lastSeenFrame = frameNo;
        node.selection = selection;
        if ((!node.dataReady || node.dataDirty) && !node.queuedData && jobs.size() < DATA_QUEUE_CAP) {
            node.queuedData = true;
            jobs.add(new Job(false, node, (int) d + level * 8, epoch, node.version));
        }
        return node;
    }

    private static boolean hasReadyCover(RenderGlobal rg, int level, int gx, int gz, int camCX, int camCZ, int innerSafe,
                                         double camX, double camZ, double maxBlocks, int[] outMaxDist) {
        double size = level == 0 ? 16.0 : 16.0 * (1 << (level - 1));
        double minX = gx * size, minZ = gz * size;
        double dx = Math.max(Math.max(minX - camX, camX - (minX + size)), 0.0);
        double dz = Math.max(Math.max(minZ - camZ, camZ - (minZ + size)), 0.0);
        double d = Math.hypot(dx, dz);
        if (d > maxBlocks) return true;
        if (level == 1) {
            if (isRealChunkCovered(rg, gx, gz)) return true;
            int targetLvl = (outMaxDist[0] > 0 && d < outMaxDist[0]) ? 0 : 1;
            return isNodeBaked(targetLvl, gx, gz);
        }
        if (d < outMaxDist[level - 1]) {
            for (int cz = 0; cz < 2; cz++) {
                for (int cx = 0; cx < 2; cx++) {
                    if (!hasReadyCover(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, camX, camZ, maxBlocks, outMaxDist)) {
                        return false;
                    }
                }
            }
            return true;
        }
        return isNodeBaked(level, gx, gz);
    }

    private static void queueBackgroundSubtree(RenderGlobal rg, int level, int gx, int gz, int camCX, int camCZ, int innerSafe,
                                               double camX, double camZ, double maxBlocks, int[] outMaxDist) {
        double size = level == 0 ? 16.0 : 16.0 * (1 << (level - 1));
        double minX = gx * size, minZ = gz * size;
        double dx = Math.max(Math.max(minX - camX, camX - (minX + size)), 0.0);
        double dz = Math.max(Math.max(minZ - camZ, camZ - (minZ + size)), 0.0);
        double d = Math.hypot(dx, dz);
        if (d > maxBlocks) return;
        if (level > 1 && d < outMaxDist[level - 1]) {
            for (int cz = 0; cz < 2; cz++) {
                for (int cx = 0; cx < 2; cx++) {
                    queueBackgroundSubtree(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, camX, camZ, maxBlocks, outMaxDist);
                }
            }
            return;
        }
        int chosen = level;
        if (level == 1) {
            if (isRealChunkCovered(rg, gx, gz)) return;
            if (outMaxDist[0] > 0 && d < outMaxDist[0]) chosen = 0;
        }
        LodNode n = trackNode(chosen, gx, gz, d);
        if (n.dataReady && n.opaqueList < 0) pendingMesh.add(n);
    }

    private static boolean canCoverBaked(RenderGlobal rg, int level, int gx, int gz, int camCX, int camCZ, int innerSafe) {
        if (level == 1) {
            return isRealChunkCovered(rg, gx, gz) || isNodeBaked(1, gx, gz) || isNodeBaked(0, gx, gz);
        }
        if (isNodeBaked(level, gx, gz)) return true;
        for (int cz = 0; cz < 2; cz++) {
            for (int cx = 0; cx < 2; cx++) {
                if (!canCoverBaked(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe)) return false;
            }
        }
        return true;
    }

    private static void emitBakedCover(RenderGlobal rg, int level, int gx, int gz, int camCX, int camCZ, int innerSafe, double d) {
        if (level == 1) {
            if (isRealChunkCovered(rg, gx, gz) && !isNodeBaked(1, gx, gz) && !isNodeBaked(0, gx, gz)) return;
            int pick = isNodeBaked(1, gx, gz) ? 1 : 0;
            selectedList.add(trackNode(pick, gx, gz, d));
            return;
        }
        if (isNodeBaked(level, gx, gz)) {
            selectedList.add(trackNode(level, gx, gz, d));
            return;
        }
        for (int cz = 0; cz < 2; cz++) {
            for (int cx = 0; cx < 2; cx++) {
                emitBakedCover(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, d);
            }
        }
    }

    private static void selectNode(RenderGlobal rg, int level, int gx, int gz, int camCX, int camCZ, int innerSafe,
                                   double camX, double camZ, double maxBlocks, int[] outMaxDist) {
        double size = level == 0 ? 16.0 : 16.0 * (1 << (level - 1));
        double minX = gx * size, minZ = gz * size;
        double dx = Math.max(Math.max(minX - camX, camX - (minX + size)), 0.0);
        double dz = Math.max(Math.max(minZ - camZ, camZ - (minZ + size)), 0.0);
        double d = Math.hypot(dx, dz);
        if (d > maxBlocks) return;

        // Subdivide into finer level if closer than child's range threshold, holding a ready parent as seamless fallback.
        if (level > 1 && d < outMaxDist[level - 1]) {
            LodNode parent = nodes.get(key(level, gx, gz));
            if (d > Opts.effectiveChunks(rg.mc.gameSettings) * 16.0 && parent != null && parent.dataReady && parent.opaqueList >= 0) {
                boolean ready = true;
                for (int cz = 0; cz < 2 && ready; cz++) {
                    for (int cx = 0; cx < 2; cx++) {
                        if (!hasReadyCover(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, camX, camZ, maxBlocks, outMaxDist)) {
                            ready = false;
                            break;
                        }
                    }
                }
                if (!ready) {
                    trackNode(level, gx, gz, d);
                    selectedList.add(parent);
                    for (int cz = 0; cz < 2; cz++) {
                        for (int cx = 0; cx < 2; cx++) {
                            queueBackgroundSubtree(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, camX, camZ, maxBlocks, outMaxDist);
                        }
                    }
                    return;
                }
            }
            for (int cz = 0; cz < 2; cz++) {
                for (int cx = 0; cx < 2; cx++) {
                    selectNode(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, camX, camZ, maxBlocks, outMaxDist);
                }
            }
            return;
        }

        // At 1x1-chunk span: pre-warm near-edge real chunks before they unload, and smoothly transition L0 <-> L1.
        int chosenLevel = level;
        if (level == 1) {
            int cheb = Math.max(Math.abs(gx - camCX), Math.abs(gz - camCZ));
            int target = (outMaxDist[0] > 0 && d < outMaxDist[0]) ? 0 : 1;
            if (isRealChunkCovered(rg, gx, gz)) {
                // Real terrain is showing. A stand-in that already exists stays listed (the draw loop skips it while the real one is complete),
                // so it appears the very frame a section here is dropped for rebuilding: flying back used to open holes of sky.
                if (isNodeBaked(target, gx, gz)) {
                    selectedList.add(trackNode(target, gx, gz, d));
                } else if (isNodeBaked(1 - target, gx, gz)) {
                    selectedList.add(trackNode(1 - target, gx, gz, d));
                } else if (cheb >= Math.max(1, innerSafe - 3)) {
                    LodNode warm = trackNode(target, gx, gz, d);
                    if (warm.dataReady && warm.opaqueList < 0) pendingMesh.add(warm);
                }
                return;
            }
            int alt = 1 - target;
            if (!isNodeBaked(target, gx, gz) && isNodeBaked(alt, gx, gz)) {
                LodNode want = trackNode(target, gx, gz, d);
                if (want.dataReady && want.opaqueList < 0) pendingMesh.add(want);
                selectedList.add(trackNode(alt, gx, gz, d));
                return;
            }
            chosenLevel = target;
        } else if (!isNodeBaked(level, gx, gz)) {
            // Flying/walking away (child -> parent): keep drawing baked children of any fine level until coarse parent finishes baking.
            boolean allCh = true;
            for (int cz = 0; cz < 2 && allCh; cz++) {
                for (int cx = 0; cx < 2; cx++) {
                    if (!canCoverBaked(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe)) {
                        allCh = false;
                        break;
                    }
                }
            }
            if (allCh) {
                LodNode want = trackNode(level, gx, gz, d);
                if (want.dataReady && want.opaqueList < 0) pendingMesh.add(want);
                for (int cz = 0; cz < 2; cz++) {
                    for (int cx = 0; cx < 2; cx++) {
                        emitBakedCover(rg, level - 1, (gx << 1) + cx, (gz << 1) + cz, camCX, camCZ, innerSafe, d);
                    }
                }
                return;
            }
        }

        selectedList.add(trackNode(chosenLevel, gx, gz, d));
    }

    private static void deletePendingLists() {
        for (int l : pendingDelete) Gfx.glDeleteLists(l, 1);
        pendingDelete.clear();
    }

    private static void flushUploads() {
        BuiltMesh r;
        int budget = UPLOAD_BUDGET_INTS;
        while (budget > 0 && (r = done.poll()) != null) {
            if (r.epoch != epoch || r.version != r.node.version) continue;
            LodNode n = r.node;
            // Evicted while its mesh was being built: lists recorded for it now would never be deleted.
            if (nodes.get(key(n.level, n.gx, n.gz)) != n) continue;
            if (r.mesh.opaqueVerts > 0) {
                n.opaqueList = LodMesher.recordList(n.opaqueList, r.mesh.opaque, r.mesh.opaqueVerts, r.mesh.quads);
            } else if (n.opaqueList >= 0) {
                pendingDelete.add(n.opaqueList);
                n.opaqueList = -1;
            }
            if (r.mesh.transVerts > 0) {
                n.transList = LodMesher.recordList(n.transList, r.mesh.trans, r.mesh.transVerts, r.mesh.quads);
            } else if (n.transList >= 0) {
                pendingDelete.add(n.transList);
                n.transList = -1;
            }
            n.bakedVersion = r.version;
            n.bakedLightSub = r.lightSub;
            n.bakedFancy = r.fancy;
            n.bakedBetterGrass = r.betterGrass;
            n.bakedNeighborMask = r.nbMask;
            budget -= r.mesh.opaque.length + r.mesh.trans.length + 500;
        }
    }

    private static void updateQuadtree(Minecraft mc, double camX, double camZ) {
        int real = Opts.effectiveChunks(mc.gameSettings);
        int lod = Opts.effectiveLodChunks(mc.gameSettings);
        double realBlocks = real * 16.0;
        double maxBlocks = lod * 16.0;

        int q = Opts.lodQuality;
        int l0Cut = q == 2 ? (int) (realBlocks + 128.0) : (q == 1 ? (int) (realBlocks + 80.0) : 0);
        int l1Cut = (int) Math.max(realBlocks * 1.5 + 160.0, realBlocks + (q == 2 ? 320.0 : (q == 1 ? 256.0 : 192.0)));
        int l2Cut = (int) (realBlocks * 1.5 + (q == 2 ? 640.0 : 480.0));
        int l3Cut = (int) (realBlocks * 1.5 + (q == 2 ? 1200.0 : 960.0));
        int[] cutoffs = {l0Cut, l1Cut, l2Cut, l3Cut, (int) maxBlocks};

        selection++;
        selectedKeys.clear();
        selectedList.clear();
        squares = 0;
        pendingMesh.clear();
        int camCX = (int) Math.floor(camX) >> 4;
        int camCZ = (int) Math.floor(camZ) >> 4;
        int innerSafe = Math.max(1, real - 2);
        double rootSize = 128.0;   // level 4 = 8x8 chunks = 128 blocks
        int spanR = (int) Math.ceil(maxBlocks / rootSize) + 1;
        int rx0 = (int) Math.floor(camX / rootSize), rz0 = (int) Math.floor(camZ / rootSize);
        RenderGlobal rg = mc.renderGlobal;
        for (int dz = -spanR; dz <= spanR; dz++) {
            for (int dx = -spanR; dx <= spanR; dx++) {
                int before = selectedList.size();
                selectNode(rg, 4, rx0 + dx, rz0 + dz, camCX, camCZ, innerSafe, camX, camZ, maxBlocks, cutoffs);
                if (selectedList.size() == before) continue;
                if (squares == squareEnd.length) {
                    squareEnd = java.util.Arrays.copyOf(squareEnd, squares * 2);
                    squareX = java.util.Arrays.copyOf(squareX, squares * 2);
                    squareZ = java.util.Arrays.copyOf(squareZ, squares * 2);
                }
                squareEnd[squares] = selectedList.size();
                squareX[squares] = rx0 + dx;
                squareZ[squares++] = rz0 + dz;
            }
        }

        builtEdge = nearestMissing(camX, camZ, maxBlocks);

        // Release GPU display lists once out of view for ~GPU_EVICT_FRAMES, and trim CPU voxels only above MAX_CACHE_BYTES
        // (preferring heavy L0 nodes first; everything stays in compressed disk cache under saves/<world>/lod/).
        // Not "frameNo % 120": this runs by the clock, and could miss that frame number for minutes on end.
        if (frameNo - lastTrimFrame >= 120 || frameNo < lastTrimFrame || real != lastRealChunks || lod != lastLodChunks) {
            lastTrimFrame = frameNo;
            lastRealChunks = real;
            lastLodChunks = lod;
            long cacheBytes = 0L;
            for (LodNode n : nodes.values()) {
                cacheBytes += (long) n.vox.length * 4L;
                if (selectedKeys.contains(key(n.level, n.gx, n.gz))) continue;
                if (frameNo - n.lastSeenFrame < GPU_EVICT_FRAMES) continue;
                if (n.opaqueList >= 0) {
                    pendingDelete.add(n.opaqueList);
                    n.opaqueList = -1;
                }
                if (n.transList >= 0) {
                    pendingDelete.add(n.transList);
                    n.transList = -1;
                }
                n.bakedVersion = -1;
            }
            if (cacheBytes > MAX_CACHE_BYTES) {
                List<LodNode> evict = new ArrayList<>();
                for (LodNode n : nodes.values()) {
                    if (!selectedKeys.contains(key(n.level, n.gx, n.gz)) && frameNo - n.lastSeenFrame >= 240) {
                        evict.add(n);
                    }
                }
                // Evict heavy L0 nodes first, then oldest unused nodes across L1..L4
                evict.sort((a, b) -> {
                    int lvlCmp = Integer.compare(a.level == 0 ? 0 : 1, b.level == 0 ? 0 : 1);
                    return lvlCmp != 0 ? lvlCmp : Integer.compare(a.lastSeenFrame, b.lastSeenFrame);
                });
                for (int i = 0, sz = evict.size(); i < sz && cacheBytes > MAX_CACHE_BYTES; i++) {
                    LodNode n = evict.get(i);
                    long k = key(n.level, n.gx, n.gz);
                    if (n.opaqueList >= 0) pendingDelete.add(n.opaqueList);
                    if (n.transList >= 0) pendingDelete.add(n.transList);
                    nodes.remove(k);   // before readyNodes: publish() relies on this order
                    readyNodes.remove(k);
                    cacheBytes -= (long) n.vox.length * 4L;
                }
            }
        }
    }

    /** The frustum test on one corner per plane instead of the game's eight; coordinates are relative to the camera. */
    private static boolean inView(double x, double y, double z, double size, double top) {
        return dev.betavk.hooks.mesh.CaveCull.fastBoxInFrustum(sharedFrustum.clippingHelper, x, y, z, x + size, top, z + size);
    }

    private static long lastTrimFrame;
    private static final long NEIGHBOR_ASK_NS = 250_000_000L;

    /** Pass 0 (opaque + alpha cutout leaves). Called immediately after RenderGlobal pass 0. */
    public static void renderPass0(Minecraft mc, EntityLiving ent, float pt) {
        deletePendingLists();
        LodHooks.flushEdits();
        visible.clear();
        visibleTrans.clear();
        if (ent != null && ORDER_TEST) sharedFrustum.setPosition(ent.posX, ent.posY, ent.posZ);
        if (!isActive(mc) || ent == null) return;
        startWorkers();
        flushUploads();

        double camX = ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * pt;
        double camY = ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * pt;
        double camZ = ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * pt;

        int camCX = (int) Math.floor(camX) >> 4;
        int camCZ = (int) Math.floor(camZ) >> 4;
        frameNo++;
        long now = System.nanoTime();
        if (frameNo == 1 || now - lastSelectAt >= SELECT_EVERY_NS   // by the clock: every few frames was 60 times a second at high frame rates
                || camCX != lastCamCX || camCZ != lastCamCZ
                || Opts.effectiveChunks(mc.gameSettings) != lastRealChunks
                || Opts.effectiveLodChunks(mc.gameSettings) != lastLodChunks) {
            lastCamCX = camCX;
            lastCamCZ = camCZ;
            lastSelectAt = now;
            updateQuadtree(mc, camX, camZ);
        }

        sharedFrustum.setPosition(camX, camY, camZ);
        RenderGlobal rg = mc.renderGlobal;
        int skySub = mc.theWorld.skylightSubtracted;
        boolean fancy = mc.gameSettings.fancyGraphics;
        int betterGrass = Opts.betterGrass;

        int meshQueued = 0;
        for (int sq = 0, i = 0; sq < squares; sq++) {
            double bx = squareX[sq] * 128.0, bz = squareZ[sq] * 128.0;
            if (!inView(bx - camX, -camY, bz - camZ, 128.0, 128.0 - camY)) {
                i = squareEnd[sq];
                continue;
            }
            for (; i < squareEnd[sq]; i++) {
                LodNode n = selectedList.get(i);
                if (!n.dataReady) continue;
                double size = n.span * 16.0;
                double ox = n.gx * size, oz = n.gz * size;
                // First, the cheapest way out: most pieces are behind you, and asking whether real terrain covers one costs far more than this.
                if (!inView(ox - camX, -camY, oz - camZ, size, 128.0 - camY)) continue;

                n.fade = 0F;
                if (n.level <= 1) {
                    if (isRealChunkCovered(rg, n.gx, n.gz)) {   // otherwise the stand-in is drawn whole, whatever the real side decided
                        if (!Handover.active(frameNo) || Handover.near(n.gx, n.gz)) continue;
                        float real = Handover.share(rg, n.gx, n.gz, frameNo, true);
                        if (real >= 1F) continue;
                        n.fade = -real;   // the pixels the real chunk is not drawing
                    }
                }

                // Only a piece still missing a neighbour has anything to learn, and it need not ask every frame.
                int nbMask = n.bakedNeighborMask;
                if (nbMask != 15 && now - n.neighborsAskedAt >= NEIGHBOR_ASK_NS) {   // by the clock: by the frame was 50 times a second when fast
                    n.neighborsAskedAt = now + (i & 31) * 1_000_000L;   // spread them out
                    nbMask = neighborMask(n);
                }

                boolean needsMesh = !n.dataDirty && (n.bakedVersion != n.version
                        || n.bakedLightSub != skySub
                        || n.bakedFancy != fancy
                        || n.bakedBetterGrass != betterGrass
                        || (nbMask & ~n.bakedNeighborMask) != 0);
                if (needsMesh && !n.queuedMesh && meshQueued < 64 && done.size() < 128) {
                    n.queuedMesh = true;
                    double cx = ox + size * 0.5 - camX, cz = oz + size * 0.5 - camZ;
                    int dist = (int) Math.sqrt(cx * cx + cz * cz);
                    jobs.add(new Job(true, n, dist - 50000, epoch, n.version));
                    meshQueued++;
                }

                if (n.opaqueList >= 0) visible.add(n);
                if (n.transList >= 0) visibleTrans.add(n);
            }
        }

        for (int i = 0, psz = pendingMesh.size(); i < psz && meshQueued < 64 && done.size() < 128; i++) {
            LodNode n = pendingMesh.get(i);
            // Already built as it stands: a piece with nothing opaque in it has no list, and was rebuilt every frame for ever.
            if (!n.dataReady || n.dataDirty || n.queuedMesh || n.opaqueList >= 0 || n.bakedVersion == n.version) continue;
            double size = n.span * 16.0;
            double cx = n.gx * size + size * 0.5 - camX, cz = n.gz * size + size * 0.5 - camZ;
            int dist = (int) Math.sqrt(cx * cx + cz * cz);
            n.queuedMesh = true;
            jobs.add(new Job(true, n, dist - 40000, epoch, n.version));
            meshQueued++;
        }

        if (visible.isEmpty()) {
            drawnLastFrame = 0;
            return;
        }
        int sz = visible.size();
        drawnLastFrame = sz;
        drawNodes(visible, false, camX, camY, camZ);
    }

    public static boolean hasPass1() {
        return !visibleTrans.isEmpty();
    }

    /** Pass 1 (translucent water/ice/glass). Called during Pass 1 terrain rendering. */
    public static void renderPass1(Minecraft mc, EntityLiving ent, float pt) {
        if (visibleTrans.isEmpty() || ent == null || !isActive(mc)) return;
        double camX = ent.lastTickPosX + (ent.posX - ent.lastTickPosX) * pt;
        double camY = ent.lastTickPosY + (ent.posY - ent.lastTickPosY) * pt;
        double camZ = ent.lastTickPosZ + (ent.posZ - ent.lastTickPosZ) * pt;
        drawNodes(visibleTrans, true, camX, camY, camZ);
    }

    /** Pieces are drawn a square of this many blocks at a time, like the real chunks: one move of the camera, one batch of draws. */
    private static final int BATCH = 1024;
    private static java.nio.IntBuffer batch = java.nio.ByteBuffer.allocateDirect(4096 * 4).order(java.nio.ByteOrder.nativeOrder()).asIntBuffer();

    /** Moves a finished mesh to where its piece sits inside its square (every piece is a power of two wide, so none straddles two). */
    private static void place(LodNode n, LodMesher.Mesh m) {
        int size = n.span * 16;
        float x = Math.floorMod(n.gx * size, BATCH), z = Math.floorMod(n.gz * size, BATCH);
        shift(m.opaque, m.opaqueVerts, x, z);
        shift(m.trans, m.transVerts, x, z);
    }

    private static void shift(int[] data, int verts, float x, float z) {
        for (int i = 0, end = verts * 8; i < end; i += 8) {
            data[i] = Float.floatToRawIntBits(Float.intBitsToFloat(data[i]) + x);
            data[i + 2] = Float.floatToRawIntBits(Float.intBitsToFloat(data[i + 2]) + z);
        }
    }

    private static void drawNodes(List<LodNode> list, boolean pass1, double camX, double camY, double camZ) {
        VulkanRenderer vk = Gfx.get() instanceof VulkanRenderer v ? v : null;
        if (vk != null) {
            vk.setTiledAtlas(true);
        } else {
            Gfx.glDisable(Gfx.GL_TEXTURE_2D);
        }
        try {
            int squareX = 0, squareZ = 0;
            batch.clear();
            for (int i = 0, sz = list.size(); i < sz; i++) {
                LodNode n = list.get(i);
                int size = n.span * 16;
                int sx = Math.floorDiv(n.gx * size, BATCH), sz2 = Math.floorDiv(n.gz * size, BATCH);
                // A piece fading in or out has its own share of the pixels, so it goes alone; order is kept, which water needs.
                if (batch.position() > 0 && (sx != squareX || sz2 != squareZ || n.fade != 0F)) drawBatch(squareX, squareZ, camX, camY, camZ);
                squareX = sx;
                squareZ = sz2;
                if (batch.position() == batch.capacity()) drawBatch(squareX, squareZ, camX, camY, camZ);
                batch.put(pass1 ? n.transList : n.opaqueList);
                if (n.fade != 0F && vk != null) {
                    vk.setFade(n.fade);
                    drawBatch(squareX, squareZ, camX, camY, camZ);
                    vk.setFade(0F);
                }
            }
            if (batch.position() > 0) drawBatch(squareX, squareZ, camX, camY, camZ);
        } finally {
            if (vk != null) {
                vk.setFade(0F);
                vk.setTiledAtlas(false);
            } else {
                Gfx.glEnable(Gfx.GL_TEXTURE_2D);
            }
        }
    }

    private static void drawBatch(int squareX, int squareZ, double camX, double camY, double camZ) {
        batch.flip();
        Gfx.glPushMatrix();
        Gfx.glTranslatef((float) ((double) squareX * BATCH - camX), (float) (-camY), (float) ((double) squareZ * BATCH - camZ));
        Gfx.glCallLists(batch);
        Gfx.glPopMatrix();
        batch.clear();
    }
}
