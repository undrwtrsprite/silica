package dev.betavk.vox;

import net.minecraft.src.Block;
import net.minecraft.src.EnumSkyBlock;
import net.minecraft.src.ISaveHandler;
import net.minecraft.src.Material;
import net.minecraft.src.TileEntity;
import net.minecraft.src.TileEntityChest;
import net.minecraft.src.TileEntityMobSpawner;
import net.minecraft.src.WorldChunkManager;
import net.minecraft.src.World;

/**
 * A World that is only enough for terrain generation on a worker thread: it hands out a private WorldChunkManager (the real one keeps shared
 * scratch arrays, so it cannot be used from two threads) and the seed. Built without running World's constructor.
 */
public final class GenWorld extends World {
    private WorldChunkManager manager;
    private long seed;

    private GenWorld() {
        super((ISaveHandler) null, null, 0L);   // never run: instances come from Sandbox.allocate
    }

    public static GenWorld create(World real, long seed) {
        GenWorld w = Sandbox.allocate(GenWorld.class);
        if (dev.betavk.hooks.McCompat.HAS_WORLD_PROVIDER) ProviderCopy.copy(w, real);
        w.seed = seed;
        w.winter = isWinter(real);
        if (w.winter) setWinter(w);
        if (!dev.betavk.hooks.McCompat.HAS_WORLD_INFO) LegacySeed.set(w, seed);
        if (dev.betavk.hooks.McCompat.HAS_WORLD_CHUNK_MANAGER) w.manager = ManagerInit.create(w);
        return w;
    }

    public boolean winter;   // versions without biomes: the whole world is snowy, or none of it

    private static final java.lang.reflect.Field SNOW_COVERED = field("snowCovered");

    private static java.lang.reflect.Field field(String name) {
        try {
            return World.class.getField(name);
        } catch (NoSuchFieldException e) {
            return null;
        }
    }

    private static boolean isWinter(World w) {
        try {
            return SNOW_COVERED != null && SNOW_COVERED.getBoolean(w);
        } catch (IllegalAccessException e) {
            return false;
        }
    }

    private static void setWinter(World w) {
        try {
            SNOW_COVERED.setBoolean(w, true);
        } catch (IllegalAccessException ignored) {
        }
    }

    private static final class ProviderCopy {
        static void copy(GenWorld dst, World src) { dst.worldProvider = src.worldProvider; }
    }

    private static final class LegacySeed {
        private static final java.lang.reflect.Field SEED_FIELD;
        static {
            java.lang.reflect.Field f = null;
            try { f = World.class.getField("randomSeed"); f.setAccessible(true); } catch (Throwable ignored) {}
            SEED_FIELD = f;
        }
        static void set(GenWorld w, long seed) {
            if (SEED_FIELD != null) try { SEED_FIELD.setLong(w, seed); } catch (Throwable ignored) {}
        }
    }

    private static final class ManagerInit {
        static WorldChunkManager create(GenWorld w) { return new WorldChunkManager(w); }
    }

    /** A block's material: older versions give the field another name, so it is found by its type. */
    private static final java.lang.reflect.Field MATERIAL = java.util.Arrays.stream(Block.class.getFields())
            .filter(f -> f.getType() == Material.class && !java.lang.reflect.Modifier.isStatic(f.getModifiers())).findFirst().orElse(null);

    private static Material materialOf(Block b) {
        try {
            return (Material) MATERIAL.get(b);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Set while the game's decoration step runs on this world. Everything below is what that step asks of a world. */
    public DecorScratch decor;

    @Override public int getBlockId(int x, int y, int z) {
        return decor == null ? 0 : decor.id(x, y, z);
    }

    @Override public int getBlockMetadata(int x, int y, int z) {
        return decor == null ? 0 : decor.meta(x, y, z);
    }

    @Override public boolean isAirBlock(int x, int y, int z) {
        return getBlockId(x, y, z) == 0;
    }

    @Override public Material getBlockMaterial(int x, int y, int z) {
        int id = getBlockId(x, y, z);
        return id == 0 ? Material.air : materialOf(Block.blocksList[id]);
    }

    @Override public boolean setBlock(int x, int y, int z, int id) {
        return decor != null && decor.set(x, y, z, id, 0);
    }

    @Override public boolean setBlockWithNotify(int x, int y, int z, int id) {
        return setBlock(x, y, z, id);
    }

    @Override public boolean setBlockAndMetadata(int x, int y, int z, int id, int meta) {
        return decor != null && decor.set(x, y, z, id, meta);
    }

    @Override public boolean setBlockAndMetadataWithNotify(int x, int y, int z, int id, int meta) {
        return setBlockAndMetadata(x, y, z, id, meta);
    }

    @Override public boolean setBlockMetadata(int x, int y, int z, int meta) {
        return setBlockAndMetadata(x, y, z, getBlockId(x, y, z), meta);
    }

    @Override public void setBlockMetadataWithNotify(int x, int y, int z, int meta) {
        setBlockMetadata(x, y, z, meta);
    }

    @Override public int getHeightValue(int x, int z) {
        int y = 127;
        while (y > 0 && Block.lightOpacity[getBlockId(x, y - 1, z)] == 0) y--;
        return y;
    }

    // Only the decoration's snow step asks this, and its snow is thrown away (it is laid afterwards, over everything): say there is no ground.
    @Override public int findTopSolidBlock(int x, int z) {
        return -1;
    }

    public int getTopSolidOrLiquidBlock(int x, int z) {   // and in others
        return -1;
    }

    public int func_4083_e(int x, int z) {   // what older versions call it
        return -1;
    }

    public int getPrecipitationHeight(int x, int z) {   // Alpha 1.0 asks with this one
        return -1;
    }

    @Override public boolean canBlockSeeTheSky(int x, int y, int z) {
        return y >= getHeightValue(x, z);
    }

    @Override public int getFullBlockLightValue(int x, int y, int z) {
        return canBlockSeeTheSky(x, y, z) ? 15 : 0;
    }

    @Override public int getBlockLightValue(int x, int y, int z) {
        return getFullBlockLightValue(x, y, z);
    }

    @Override public int getSavedLightValue(EnumSkyBlock kind, int x, int y, int z) {
        return kind == EnumSkyBlock.Sky ? getFullBlockLightValue(x, y, z) : 0;
    }

    @Override public TileEntity getBlockTileEntity(int x, int y, int z) {   // dungeon chests and spawners, filled and then forgotten
        TileEntity t = getBlockId(x, y, z) == 52 ? new TileEntityMobSpawner() : new TileEntityChest();
        t.worldObj = this;   // older versions tell it when the chest is filled
        return t;
    }

    public void updateTileEntityChunkAndDoNothing(int x, int y, int z, TileEntity t) { }   // the same, under another name

    @Override public void func_698_b(int x, int y, int z, TileEntity t) { }


    // Nothing watches this world, and nothing in it ticks.
    @Override public void markBlockNeedsUpdate(int x, int y, int z) { }
    @Override public void markBlocksDirty(int x0, int y0, int z0, int x1, int y1, int z1) { }
    @Override public void markBlocksDirtyVertical(int x, int z, int y0, int y1) { }
    public void func_701_b(int x0, int y0, int z0, int x1, int y1, int z1) { }   // markBlocksDirty, in older versions
    public void func_665_h(int x, int y, int z) { }   // markBlockNeedsUpdate, in older versions
    @Override public void notifyBlockChange(int x, int y, int z, int id) { }
    @Override public void notifyBlocksOfNeighborChange(int x, int y, int z, int id) { }

    public WorldChunkManager manager() {
        return manager;
    }

    @Override public WorldChunkManager getWorldChunkManager() {
        return manager;
    }

    @Override public long getRandomSeed() {
        return seed;
    }
}
