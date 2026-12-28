package dev.betavk.hooks;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Enumeration;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * The launcher's texture pack converter: {@code PackConvert in.zip out.zip}, with the game's own pictures on the classpath. A pack in the old
 * layout is copied (out of any folder it was zipped inside); a modern resource pack is put together into the old layout. Prints what it was.
 */
public final class PackConvert {
    private PackConvert() {
    }

    private static final String[] SHEETS = {"/terrain.png", "/gui/items.png"};

    public static void main(String[] args) {
        try {
            System.out.println(convert(Path.of(args[0]), Path.of(args[1])));
        } catch (Exception e) {
            System.out.println("FAIL " + (e instanceof IOException || e instanceof IllegalArgumentException ? e.getMessage() : e.toString()));
            System.exit(1);
        }
    }

    static String convert(Path source, Path target) throws IOException {
        Path part = target.resolveSibling(target.getFileName() + ".part");
        try (ZipFile zip = new ZipFile(source.toFile())) {
            List<String> names = new ArrayList<>();
            for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements(); ) {
                ZipEntry entry = e.nextElement();
                if (!entry.isDirectory() && !entry.getName().startsWith("__MACOSX/")) names.add(entry.getName());
            }
            String root = root(names, "assets/minecraft/textures/");
            boolean modern = root != null;
            if (!modern) root = root(names, "terrain.png");
            if (!modern && root == null) root = root(names, "gui/items.png");
            if (root == null) throw new IllegalArgumentException("That zip is not a texture pack: it has no terrain.png and no assets folder.");
            // first a plain copy with any wrapping folder taken off
            try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(part))) {
                for (String name : names) {
                    if (!name.startsWith(root)) continue;
                    out.putNextEntry(new ZipEntry(name.substring(root.length())));
                    try (InputStream in = zip.getInputStream(zip.getEntry(name))) {
                        in.transferTo(out);
                    }
                    out.closeEntry();
                }
            }
            if (!modern) {
                Files.move(part, target, StandardCopyOption.REPLACE_EXISTING);
                return "OK classic";
            }
        }
        Path made = target.resolveSibling(target.getFileName() + ".made");
        int pictures = 0;
        try (ZipFile flat = new ZipFile(part.toFile()); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(made))) {
            List<String> wanted = new ArrayList<>(List.of(SHEETS));
            wanted.addAll(ModernPack.sameNames());
            for (String name : wanted) {
                byte[] bytes = ModernPack.modern(flat, flat, name);
                if (bytes == null) continue;
                out.putNextEntry(new ZipEntry(name.substring(1)));
                out.write(bytes);
                out.closeEntry();
                pictures++;
            }
            ZipEntry icon = flat.getEntry("pack.png");
            if (icon != null) {
                out.putNextEntry(new ZipEntry("pack.png"));
                try (InputStream in = flat.getInputStream(icon)) {
                    in.transferTo(out);
                }
                out.closeEntry();
            }
        } finally {
            Files.deleteIfExists(part);
        }
        if (pictures == 0) {
            Files.deleteIfExists(made);
            throw new IllegalArgumentException("That resource pack changes nothing Beta draws.");
        }
        Files.move(made, target, StandardCopyOption.REPLACE_EXISTING);
        return "OK modern";
    }

    /** The folder inside the zip that holds {@code marker}, shallowest first ("" for the top), or null. */
    private static String root(List<String> names, String marker) {
        String best = null;
        for (String name : names) {
            int at = name.startsWith(marker) ? 0 : name.indexOf("/" + marker) + 1;
            if (at == 0 && !name.startsWith(marker)) continue;
            String root = name.substring(0, at);
            if (best == null || root.length() < best.length()) best = root;
        }
        return best;
    }
}
