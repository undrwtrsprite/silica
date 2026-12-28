package dev.betavk.hooks.world;

import net.minecraft.src.Chunk;
import net.minecraft.src.ChunkLoader;
import net.minecraft.src.NBTTagCompound;
import net.minecraft.src.World;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Alpha 1.0 to Beta 1.2 keep one file per chunk and compressed and wrote it on the game thread, a hitch whenever new terrain was saved (what
 * {@link RegionWriter} removes from Beta 1.3 on). The NBT is still built on the game thread with private copies of the big arrays; compressing and
 * writing happen on one background thread. A chunk with a write waiting is never read from disk first, the end of a full save waits for every write,
 * and so does quitting.
 */
public final class ChunkFileWriter {
    private ChunkFileWriter() {
    }

    private static final boolean ASYNC = !"0".equals(System.getProperty("betavk.asyncsave", "1"));
    private static final String[] ARRAYS = {"Blocks", "Data", "SkyLight", "BlockLight", "HeightMap"};
    private static final ConcurrentHashMap<File, NBTTagCompound> pending = new ConcurrentHashMap<>();
    private static final AtomicLong sizeDelta = new AtomicLong();
    private static final ExecutorService exec = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Chunk writer");
        t.setDaemon(true);
        return t;
    });

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            exec.shutdown();
            try {
                exec.awaitTermination(30, TimeUnit.SECONDS);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }, "Chunk writer flush"));
    }

    /** The game's own pieces, found by shape: their names differ between these versions. */
    private static final Method FILE_FOR = method(ChunkLoader.class, "chunkFileForXZ", int.class, int.class);
    private static final Method STORE = method(ChunkLoader.class, "storeChunkInCompound", Chunk.class, World.class, NBTTagCompound.class);
    private static final Method COMPRESS = compressor();
    private static final Method LOCK = Arrays.stream(World.class.getMethods()).filter(m -> m.getName().equals("checkSessionLock")).findFirst().orElse(null);

    private static Method method(Class<?> owner, String name, Class<?>... types) {
        try {
            Method m = owner.getDeclaredMethod(name, types);
            m.setAccessible(true);
            return m;
        } catch (NoSuchMethodException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Method compressor() {
        try {
            Class<?> tools = Class.forName("net.minecraft.src.CompressedStreamTools", false, ChunkLoader.class.getClassLoader());
            return Arrays.stream(tools.getDeclaredMethods()).filter(m -> Modifier.isStatic(m.getModifiers()) && m.getReturnType() == void.class
                    && Arrays.equals(m.getParameterTypes(), new Class<?>[]{NBTTagCompound.class, OutputStream.class})).findFirst().orElseThrow();
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** atStart of ChunkLoader.loadChunk. */
    public static void beforeLoad(ChunkLoader l, World w, int x, int z) throws Exception {
        if (!pending.isEmpty() && pending.containsKey((File) FILE_FOR.invoke(l, x, z))) flush();
    }

    /** atStart of ChunkLoader.saveExtraData: the end of a full save. */
    public static void endOfSave(ChunkLoader l) {
        flush();
    }

    private static void flush() {
        try {
            exec.submit(() -> { }).get();
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    /** replaceBody of ChunkLoader.saveChunk. */
    public static void save(ChunkLoader l, World world, Chunk chunk) throws Exception {
        dev.betavk.lod.LodEngine.onChunkEdited(world, chunk);
        if (LOCK != null) {   // Alpha 1.0 and 1.1 have no session lock
            try {
                LOCK.invoke(world);
            } catch (java.lang.reflect.InvocationTargetException e) {
                throw rethrow(e.getCause());   // the game catches its own "world opened twice" and shows a screen for it
            }
        }
        try {
            snapshot(l, world, chunk);
        } catch (Exception e) {   // as the game's own saveChunk: one bad entity must not take the game down on every save
            e.printStackTrace();
        }
    }

    @SuppressWarnings("unchecked")
    private static <T extends Throwable> RuntimeException rethrow(Throwable t) throws T {
        throw (T) t;
    }

    private static void snapshot(ChunkLoader l, World world, Chunk chunk) throws Exception {
        final int x = chunk.xPosition, z = chunk.zPosition;
        final File file = (File) FILE_FOR.invoke(l, x, z);
        final NBTTagCompound root = new NBTTagCompound();
        NBTTagCompound level = new NBTTagCompound();
        root.setTag("Level", level);
        STORE.invoke(l, chunk, world, level);
        for (String key : ARRAYS) {
            byte[] a = level.getByteArray(key);
            if (a != null) level.setByteArray(key, a.clone());   // the chunk keeps changing while the writer works on this snapshot
        }
        pending.put(file, root);
        Runnable task = () -> write(file, root);
        if (ASYNC) exec.execute(task);
        else task.run();   // -Dbetavk.asyncsave=0: the original synchronous behaviour
        SizeOnDisk.add(world, sizeDelta.getAndSet(0));
    }

    /** Writes beside the chunk's file and then moves over it, so there is always a whole file to read. */
    private static void write(File file, NBTTagCompound root) {
        try {
            File tmp = new File(file.getParentFile(), file.getName() + ".new");
            long before = file.length();
            try (FileOutputStream out = new FileOutputStream(tmp)) {
                COMPRESS.invoke(null, root, out);
            }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            sizeDelta.addAndGet(file.length() - before);
        } catch (IOException | ReflectiveOperationException e) {
            e.printStackTrace();
        } finally {
            pending.remove(file, root);
        }
    }

    /** The world size the game shows in its list. Only the game thread touches the world's field. */
    private static final class SizeOnDisk {
        private static final java.lang.reflect.Field FIELD = field();

        private static java.lang.reflect.Field field() {
            try {
                return World.class.getField("sizeOnDisk");
            } catch (NoSuchFieldException e) {
                return null;
            }
        }

        static void add(World w, long n) {
            if (FIELD == null || n == 0) return;
            try {
                FIELD.setLong(w, FIELD.getLong(w) + n);
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
    }
}
