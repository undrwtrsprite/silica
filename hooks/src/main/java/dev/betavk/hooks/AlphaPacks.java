package dev.betavk.hooks;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Texture packs for Alpha 1.0 and 1.1, which were made before the game had a pack list: the zips in texturepacks/, chosen with a button on
 * the Options screen. Players of the time copied the pictures into the game's jar.
 */
public final class AlphaPacks {
    private AlphaPacks() {
    }

    public static final String DEFAULT = "Default";
    private static Pack selected;
    private static boolean loaded;

    /** True on the versions this is for. */
    static boolean needed() {
        return !McCompat.hasClass("net/minecraft/src/TexturePackList");
    }

    /** A chosen zip, read the way the game reads its own pictures. */
    public static final class Pack {
        final String name;
        private final ZipFile zip;

        private Pack(File file) throws IOException {
            name = file.getName();
            zip = new ZipFile(file);
        }

        public InputStream getResourceAsStream(String path) {
            InputStream in = ModernPack.read(this, zip, path);
            if (!path.equals("/terrain.png") || in == null || McCompat.hasClass("net/minecraft/src/ColorizerGrass")) return in;
            try (in) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                ImageIO.write(tinted(ImageIO.read(in)), "png", out);
                return new ByteArrayInputStream(out.toByteArray());
            } catch (IOException broken) {
                System.out.println("[betavk] texture pack: " + path + " could not be read: " + broken);
                return AlphaPacks.class.getResourceAsStream(path);
            }
        }
    }

    /**
     * Packs made for Beta draw grass tops and leaves grey, for the game to colour by biome. These versions colour nothing, so the grey tiles
     * are coloured here, once.
     */
    private static BufferedImage tinted(BufferedImage in) {
        BufferedImage out = new BufferedImage(in.getWidth(), in.getHeight(), BufferedImage.TYPE_INT_ARGB);
        out.getGraphics().drawImage(in, 0, 0, null);
        int cell = out.getWidth() / 16;
        int[][] tiles = {{0, 0x7CBD6B}, {52, 0x48B518}, {53, 0x48B518}, {132, 0x619961}, {133, 0x619961}};
        for (int[] t : tiles) {
            int[] argb = out.getRGB(t[0] % 16 * cell, t[0] / 16 * cell, cell, cell, null, 0, cell);
            if (!grey(argb)) continue;
            for (int i = 0; i < argb.length; i++) {
                int c = argb[i];
                argb[i] = c & 0xFF000000 | (c >> 16 & 255) * (t[1] >> 16 & 255) / 255 << 16 | (c >> 8 & 255) * (t[1] >> 8 & 255) / 255 << 8
                        | (c & 255) * (t[1] & 255) / 255;
            }
            out.setRGB(t[0] % 16 * cell, t[0] / 16 * cell, cell, cell, argb, 0, cell);
        }
        return out;
    }

    private static boolean grey(int[] argb) {
        for (int c : argb) {
            int r = c >> 16 & 255, g = c >> 8 & 255, b = c & 255;
            if (c >>> 24 != 0 && Math.max(r, Math.max(g, b)) - Math.min(r, Math.min(g, b)) > 12) return false;
        }
        return true;
    }

    static File folder() {
        try {
            File dir = (File) net.minecraft.client.Minecraft.class.getMethod("getMinecraftDir").invoke(null);
            File f = new File(dir, "texturepacks");
            f.mkdirs();
            return f;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    static Pack selected() {
        if (!loaded) {
            loaded = true;
            try {
                File saved = new File(folder(), "selected.txt");
                if (saved.isFile()) open(Files.readString(saved.toPath()).trim());
            } catch (IOException e) {
                System.out.println("[betavk] texture pack choice could not be read: " + e);
            }
        }
        return selected;
    }

    static String name() {
        Pack p = selected();
        return p == null ? DEFAULT : p.name;
    }

    private static void open(String name) {
        try {
            if (selected != null) selected.zip.close();
            selected = null;
            File f = new File(folder(), name);
            if (!name.equals(DEFAULT) && f.isFile()) selected = new Pack(f);
        } catch (IOException broken) {
            System.out.println("[betavk] texture pack " + name + " could not be opened: " + broken);
        }
    }

    static void choose(String name, net.minecraft.src.RenderEngine engine) {
        loaded = true;
        open(name);
        try {
            Files.writeString(new File(folder(), "selected.txt").toPath(), name());
        } catch (IOException e) {
            System.out.println("[betavk] texture pack choice could not be saved: " + e);
        }
        engine.refreshTextures();
    }

    /** The pack after the one in use, in name order, with the game's own pictures in between. */
    static void next(net.minecraft.src.RenderEngine engine) {
        List<String> names = new ArrayList<>(List.of(DEFAULT));
        String[] found = folder().list((d, n) -> n.toLowerCase(java.util.Locale.ROOT).endsWith(".zip"));
        if (found != null) names.addAll(java.util.Arrays.stream(found).sorted().toList());
        choose(names.get((names.indexOf(name()) + 1) % names.size()), engine);
    }

    /** redirectCall of Class.getResourceAsStream in RenderEngine.getTexture and refreshTextures. */
    public static InputStream resource(Class<?> from, String path) {
        Pack p = selected();
        return p == null ? from.getResourceAsStream(path) : p.getResourceAsStream(path);
    }
}
