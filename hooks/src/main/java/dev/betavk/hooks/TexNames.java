package dev.betavk.hooks;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;

/** The texture classes across versions: the same parts under different names, found by name list or by type. */
final class TexNames {
    private TexNames() {
    }

    static Object get(Object o, String... names) {
        Field f = field(o.getClass(), names);
        if (f == null) return null;
        try {
            return f.get(o);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    static int getInt(Object o, int fallback, String... names) {
        Object v = get(o, names);
        return v instanceof Number n ? n.intValue() : fallback;
    }

    static Field field(Class<?> c, String... names) {
        for (String n : names) {
            for (Class<?> k = c; k != null; k = k.getSuperclass()) {
                try {
                    Field f = k.getDeclaredField(n);
                    f.setAccessible(true);
                    return f;
                } catch (NoSuchFieldException next) {
                    // not on this class or under this name
                }
            }
        }
        return null;
    }

    /** The value of the first field of exactly this type name, such as the engine's pack list or a pack's zip. */
    static Object byType(Object o, String typeName) {
        for (Class<?> k = o.getClass(); k != null; k = k.getSuperclass()) {
            for (Field f : k.getDeclaredFields()) {
                if (!f.getType().getName().equals(typeName) || java.lang.reflect.Modifier.isStatic(f.getModifiers())) continue;
                try {
                    f.setAccessible(true);
                    return f.get(o);
                } catch (IllegalAccessException e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        return null;
    }

    static void call(Object o, Object[] args, Class<?>[] types, String... names) {
        for (String n : names) {
            try {
                Method m = o.getClass().getMethod(n, types);
                m.setAccessible(true);
                m.invoke(o, args);
                return;
            } catch (NoSuchMethodException next) {
                // another version's name
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(n, e);
            }
        }
    }

    /** The selected texture pack, or null on versions without a pack list (Alpha 1.0 and 1.1). */
    static Object pack(Object renderEngine) {
        Object list = byType(renderEngine, "net.minecraft.src.TexturePackList");
        if (list != null) return get(list, "selectedTexturePack");
        return AlphaPacks.needed() ? AlphaPacks.selected() : null;
    }

    /** A picture from the selected pack (which falls back to the game's own), or null. */
    static BufferedImage picture(Object pack, String name) {
        if (pack == null) return null;
        for (Method m : pack.getClass().getMethods()) {
            if (m.getReturnType() != InputStream.class || m.getParameterCount() != 1 || m.getParameterTypes()[0] != String.class) continue;
            try (InputStream in = (InputStream) m.invoke(pack, name)) {
                return in == null ? null : javax.imageio.ImageIO.read(in);
            } catch (ReflectiveOperationException | java.io.IOException broken) {
                System.out.println("[betavk] texture pack: " + name + " could not be read: " + broken);
                return null;
            }
        }
        return null;
    }
}
