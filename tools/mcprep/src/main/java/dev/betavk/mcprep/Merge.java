package dev.betavk.mcprep;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Installs classic jar mods: copies the game jar with each mod's files laid over it, in order, and META-INF removed, which is what players used to
 * do by hand. It works entry by entry, never on disk, because class names that differ only in case would collide on a Mac.
 *
 * <pre>Merge game.jar out.jar mod1.zip [mod2.zip ...]</pre>
 */
public final class Merge {
    private Merge() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length < 3) {
            System.err.println("usage: Merge game.jar out.jar mod.zip [more.zip ...]");
            System.exit(2);
        }
        Map<String, byte[]> files = new LinkedHashMap<>();
        read(Path.of(args[0]), files, false);
        for (int i = 2; i < args.length; i++) read(Path.of(args[i]), files, true);
        try (OutputStream raw = Files.newOutputStream(Path.of(args[1])); ZipOutputStream out = new ZipOutputStream(raw)) {
            for (var file : files.entrySet()) {
                if (file.getKey().startsWith("META-INF/")) continue;
                out.putNextEntry(new ZipEntry(file.getKey()));
                out.write(file.getValue());
            }
        }
    }

    private static void read(Path jar, Map<String, byte[]> into, boolean mod) throws IOException {
        try (ZipFile zip = new ZipFile(jar.toFile())) {
            String wrapper = mod ? wrapper(zip) : "";
            var entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e = entries.nextElement();
                if (e.isDirectory() || e.getName().startsWith("__MACOSX/") || !e.getName().startsWith(wrapper)) continue;
                try (var in = zip.getInputStream(e)) {
                    into.put(e.getName().substring(wrapper.length()), in.readAllBytes());
                }
            }
        }
    }

    /** Many mod downloads put their files inside one folder, such as "Put into minecraft.jar/". The classes' folder is the one to merge. */
    private static String wrapper(ZipFile zip) {
        String best = null;
        var entries = zip.entries();
        while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            if (!name.endsWith(".class") || name.startsWith("__MACOSX/")) continue;
            int slash = name.indexOf('/');
            if (slash < 0) return "";   // classes at the top: nothing is wrapped
            String top = name.substring(0, slash + 1);
            if (top.equals("net/") || top.equals("com/") || top.equals("paulscode/")) return "";
            if (best == null) best = top;
            else if (!best.equals(top)) return "";
        }
        return best == null ? "" : best;
    }
}
