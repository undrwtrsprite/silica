package dev.betavk.hooks.mesh;

import dev.betavk.render.Gfx;
import dev.betavk.render.vulkan.VulkanRenderer;
import net.minecraft.src.WorldRenderer;

import java.util.Arrays;

/**
 * New chunk columns slide up into place over a moment instead of popping in. While a column is moving its sections are drawn one by one with an
 * offset; afterwards they go back into the normal batches. Off unless switched on in Video Settings (or with -Dbetavk.chunkrise=true).
 */
public final class ChunkRise {
    private ChunkRise() {
    }

    private static final boolean FORCED = Boolean.getBoolean("betavk.chunkrise");
    private static final long NANOS = 450_000_000L;
    private static final double DEPTH = 14.0;      // blocks below its place a column starts
    private static final double NEAR = 40.0;       // columns this close appear at once: ground must not move under the player
    private static final int SLOTS = 1 << 12;      // by column position; a clash only restarts or skips an animation

    private static final long[] column = new long[SLOTS];
    private static final long[] started = new long[SLOTS];

    static {
        Arrays.fill(column, Long.MIN_VALUE);
    }

    /** When a clip is being recorded, the time of the frame being drawn, so the rise is even however long each frame takes. 0 otherwise. */
    public static long recordingClock;

    private static long now() {
        return recordingClock != 0L ? recordingClock : System.nanoTime();
    }

    /** Forgets which columns have risen, so that rebuilding the renderers plays the rise again where the player stands. */
    public static void forget() {
        Arrays.fill(column, Long.MIN_VALUE);
    }

    private static int slot(WorldRenderer w) {
        return ((w.posX >> 4) & 63) | (((w.posZ >> 4) & 63) << 6);
    }

    private static long key(WorldRenderer w) {
        return ((long) w.posX << 32) ^ (w.posZ & 0xFFFFFFFFL);
    }

    private static double viewX, viewZ;   // where the camera was last frame

    static void viewer(double x, double z) {
        viewX = x;
        viewZ = z;
    }

    /** A section has been built for the first time since it moved here. The first one of a column starts that column's rise. */
    static void built(WorldRenderer w) {
        if (!FORCED && !dev.betavk.hooks.Opts.chunkAnimation) return;
        int s = slot(w);
        long k = key(w);
        if (column[s] == k) return;
        column[s] = k;
        double dx = w.posX + 8 - viewX, dz = w.posZ + 8 - viewZ;
        boolean atOnce = dx * dx + dz * dz < NEAR * NEAR || dev.betavk.lod.LodEngine.hasStandIn(w.posX >> 4, w.posZ >> 4);
        started[s] = atOnce ? 0L : now();
    }

    /** True while the section is still on its way up (the distant-terrain stand-in stays until then). */
    public static boolean rising(WorldRenderer w) {
        int s = slot(w);
        return started[s] != 0L && column[s] == key(w) && now() - started[s] < NANOS;
    }

    /** As the batches place a section (its list holds positions within a 1024-block square); the game's own offset fields differ between versions. */
    private static void place(WorldRenderer w, double camX, double camY, double camZ) {
        Gfx.glTranslatef((float) ((w.posX & ~1023) - camX), (float) -camY, (float) ((w.posZ & ~1023) - camZ));
    }

    static void draw(WorldRenderer w, int list, double camX, double camY, double camZ) {
        double left = 1.0 - Math.min(1.0, (now() - started[slot(w)]) / (double) NANOS);
        Gfx.glPushMatrix();
        place(w, camX, camY + DEPTH * left * left * left, camZ);
        Gfx.glCallList(list);
        Gfx.glPopMatrix();
    }

    /** Draws one section on its own, with only part of its pixels while it hands over to or from a distant-terrain stand-in. */
    static void drawFading(WorldRenderer w, int list, float share, double camX, double camY, double camZ) {
        VulkanRenderer vk = Gfx.get() instanceof VulkanRenderer v ? v : null;
        if (vk != null) vk.setFade(share);
        Gfx.glPushMatrix();
        place(w, camX, camY, camZ);
        Gfx.glCallList(list);
        Gfx.glPopMatrix();
        if (vk != null) vk.setFade(0F);
    }
}
