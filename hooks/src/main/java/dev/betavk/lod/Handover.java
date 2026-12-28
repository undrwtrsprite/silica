package dev.betavk.lod;

import net.minecraft.src.RenderGlobal;

/**
 * Who draws a chunk column near the render distance, the real chunk or its distant-terrain stand-in, with a short fade between the two. During a
 * fade both are drawn on complementary pixels of a fine dither, so there is never a gap, and never one surface on top of the other.
 * -Dbetavk.lodfadems sets the length (0: swap at once).
 */
public final class Handover {
    private Handover() {
    }

    private static final long NANOS = Math.max(0, Integer.getInteger("betavk.lodfadems", 350)) * 1_000_000L;
    public static final double NEAR = 40.0;   // columns this close are always the real thing
    private static final int SLOTS = 1 << 12;

    private static final long[] column = new long[SLOTS];
    private static final long[] seen = new long[SLOTS];     // frame the share was last worked out
    private static final long[] when = new long[SLOTS];
    private static final float[] share = new float[SLOTS];  // how much of the column the real chunk draws, 0..1

    private static double camX, camZ, velX, velZ;
    private static long camAt, lastFrame = -10;

    /** Called by the real chunk renderer every frame, before it asks about any column. */
    public static void frame(double x, double z) {
        long now = System.nanoTime();
        double dt = (now - camAt) / 1e9;
        if (dt > 0 && dt < 0.5) {
            double k = Math.min(1.0, dt * 8.0);
            velX += ((x - camX) / dt - velX) * k;
            velZ += ((z - camZ) / dt - velZ) * k;
        } else {
            velX = velZ = 0;
        }
        camX = x;
        camZ = z;
        camAt = now;
        lastFrame = LodEngine.nextFrame();
    }

    /** True while the real chunk renderer takes part; without it (its slower fallback path) stand-ins swap the old way. */
    static boolean active(long frame) {
        return lastFrame == frame;
    }

    public static boolean near(int cx, int cz) {
        double dx = (cx << 4) + 8 - camX, dz = (cz << 4) + 8 - camZ;
        return dx * dx + dz * dz < NEAR * NEAR;
    }

    /** For the real chunk renderer: 1 draw as usual, 0 leave it to the stand-in, in between draw that part of the pixels. */
    public static float realShare(RenderGlobal rg, int cx, int cz) {
        return !dev.betavk.hooks.Opts.lodEnabled || near(cx, cz) ? 1F : share(rg, cx, cz, LodEngine.nextFrame());
    }

    static float share(RenderGlobal rg, int cx, int cz, long frame) {
        return share(rg, cx, cz, frame, false);
    }

    /** {@code covered}: the caller has just found the real column complete, so it is not asked again. */
    static float share(RenderGlobal rg, int cx, int cz, long frame, boolean covered) {
        int s = (cx & 63) | ((cz & 63) << 6);
        long k = ((long) cx << 32) ^ (cz & 0xFFFFFFFFL);
        boolean known = column[s] == k && frame - seen[s] <= 2;
        if (known && seen[s] == frame) return share[s];
        long now = System.nanoTime();
        // A column wholly the real chunk's stays so for long stretches: look again every eighth frame. A stand-in asked for by a gap in the
        // real column is drawn whatever this says (LodEngine checks that itself).
        if (known && share[s] == 1F && ((frame + s) & 7) != 0) {
            seen[s] = frame;
            when[s] = now;
            return 1F;
        }
        float v;
        if (!LodEngine.hasStandIn(cx, cz)) {
            v = 1F;
        } else if (!covered && !LodEngine.isRealChunkCovered(rg, cx, cz)) {
            v = 0F;   // part of the real column is not there (any more): the stand-in has to be whole at once
        } else {
            float goal = leaving(rg, cx, cz) ? 0F : 1F;
            if (!known || NANOS == 0) {
                v = goal;
            } else {
                float step = (now - when[s]) / (float) NANOS;
                v = goal > share[s] ? Math.min(goal, share[s] + step) : Math.max(goal, share[s] - step);
            }
        }
        column[s] = k;
        seen[s] = frame;
        when[s] = now;
        share[s] = v;
        return v;
    }

    /**
     * The real chunk at the trailing edge is thrown away when the player moves on, too late to fade from. So the stand-in takes over a chunk and a
     * half early, on the side being flown away from only.
     */
    private static boolean leaving(RenderGlobal rg, int cx, int cz) {
        if (NANOS == 0) return false;
        double edgeX = rg.renderChunksWide * 8 - 24, edgeZ = rg.renderChunksDeep * 8 - 24;
        double dx = (cx << 4) + 8 - camX, dz = (cz << 4) + 8 - camZ;
        return (velX > 2 && dx < -edgeX) || (velX < -2 && dx > edgeX) || (velZ > 2 && dz < -edgeZ) || (velZ < -2 && dz > edgeZ);
    }
}
