package dev.betavk.hooks;

import dev.betavk.api.Silica;
import dev.betavk.api.SilicaMod;
import net.minecraft.client.Minecraft;
import net.minecraft.src.FontRenderer;
import net.minecraft.src.GuiIngame;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * Loads the community mods the launcher names in -Dbetavk.modjars and runs their callbacks. Each jar describes itself in silica.mod.properties.
 */
final class ModLoader {
    private static final List<Loaded> MODS = new ArrayList<>();
    private static boolean started;
    private static Object lastWorld;

    private ModLoader() {
    }

    /** From the game thread, 20 times a second. */
    static void tick(Minecraft mc) {
        if (!started) {
            started = true;
            load(mc, System.getProperty("betavk.modjars", ""));
        }
        if (mc.theWorld != lastWorld) {
            lastWorld = mc.theWorld;
            if (lastWorld != null) for (Loaded m : MODS) m.joins.forEach(m::run);
        }
        for (Loaded m : MODS) m.ticks.forEach(m::run);
    }

    static void load(Minecraft mc, String jars) {
        for (String path : jars.split(File.pathSeparator)) {
            if (path.isBlank()) continue;
            try {
                URLClassLoader loader = new URLClassLoader(new URL[]{new File(path).toURI().toURL()}, ModLoader.class.getClassLoader());
                Properties info = new Properties();
                try (InputStream in = loader.getResourceAsStream("silica.mod.properties")) {
                    if (in == null) throw new IOException("no silica.mod.properties inside");
                    info.load(in);
                }
                String id = info.getProperty("id", "").replaceAll("[^A-Za-z0-9_-]", "");
                if (id.isEmpty()) throw new IOException("no id");
                if (Integer.parseInt(info.getProperty("api", "1").trim()) > Silica.API) throw new IOException("needs a newer Silica");
                Loaded mod = new Loaded(mc, id);
                SilicaMod main = (SilicaMod) loader.loadClass(info.getProperty("main", "").trim()).getDeclaredConstructor().newInstance();
                MODS.add(mod);
                mod.run(() -> main.onLoad(mod));
                System.out.println("[mods] loaded " + id);
            } catch (Exception | LinkageError e) {
                System.out.println("[mods] could not load " + new File(path).getName() + ": " + e);
            }
        }
    }

    static void draw(GuiIngame gui, FontRenderer font, int w, int h) {
        if (MODS.isEmpty()) return;
        dev.betavk.api.Hud hud = new dev.betavk.api.Hud() {
            public int width() {
                return w;
            }

            public int height() {
                return h;
            }

            public void text(String text, int x, int y, int color) {
                font.drawStringWithShadow(text, x, y, color);
            }

            public int textWidth(String text) {
                return font.getStringWidth(text);
            }

            public void rect(int x, int y, int width, int height, int argb) {
                gui.drawGradientRect(x, y, x + width, y + height, argb, argb);
            }
        };
        for (Loaded m : MODS) m.draws.forEach(d -> m.run(() -> d.accept(hud)));
        dev.betavk.render.Gfx.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }

    static void key(int key) {
        for (Loaded m : MODS) m.keys.stream().filter(k -> k.code == key).toList().forEach(k -> m.run(k.task));
    }

    /** True when a mod answered the chat line. */
    static boolean command(String message) {
        if (!message.startsWith("/")) return false;
        String[] words = message.substring(1).trim().split("\\s+");
        String name = words[0].toLowerCase(Locale.ROOT);
        boolean handled = false;
        for (Loaded m : MODS) {
            for (Command c : m.commands.stream().filter(c -> c.name.equals(name)).toList()) {
                m.run(() -> c.task.accept(java.util.Arrays.copyOfRange(words, 1, words.length)));
                handled = true;
            }
        }
        return handled;
    }

    private record Key(int code, Runnable task) {
    }

    private record Command(String name, Consumer<String[]> task) {
    }

    private static final class Loaded implements Silica {
        private final Minecraft mc;
        private final String id;
        private final List<Runnable> ticks = new ArrayList<>(), joins = new ArrayList<>();
        private final List<Consumer<dev.betavk.api.Hud>> draws = new ArrayList<>();
        private final List<Key> keys = new ArrayList<>();
        private final List<Command> commands = new ArrayList<>();
        private boolean broken;

        Loaded(Minecraft mc, String id) {
            this.mc = mc;
            this.id = id;
        }

        void run(Runnable task) {
            if (broken) return;
            try {
                task.run();
            } catch (Exception | LinkageError | AssertionError e) {
                broken = true;
                System.out.println("[mods] " + id + " is switched off until the next launch after this error:");
                e.printStackTrace();
            }
        }

        public String gameVersion() {
            return System.getProperty("betavk.version", "b1.7.3");
        }

        public void onTick(Runnable task) {
            ticks.add(task);
        }

        public void onHud(Consumer<dev.betavk.api.Hud> draw) {
            draws.add(draw);
        }

        public void onKey(int key, Runnable task) {
            keys.add(new Key(key, task));
        }

        public void onCommand(String name, Consumer<String[]> task) {
            commands.add(new Command(name.toLowerCase(Locale.ROOT), task));
        }

        public void onWorldJoin(Runnable task) {
            joins.add(task);
        }

        public Player player() {
            var p = mc.thePlayer;
            if (p == null || mc.theWorld == null) return null;
            return new Player(p.posX, p.boundingBox.minY, p.posZ, p.rotationYaw, p.rotationPitch, p.health);
        }

        public int blockId(int x, int y, int z) {
            return mc.theWorld == null ? 0 : mc.theWorld.getBlockId(x, y, z);
        }

        public int blockData(int x, int y, int z) {
            return mc.theWorld == null ? 0 : mc.theWorld.getBlockMetadata(x, y, z);
        }

        public boolean setBlock(int x, int y, int z, int id, int data) {
            return mc.theWorld != null && !mc.isMultiplayerWorld() && mc.theWorld.setBlockAndMetadataWithNotify(x, y, z, id, data);
        }

        public String texturePack() {
            var mc = McCompat.minecraft;
            try {
                if (AlphaPacks.needed()) return AlphaPacks.name();
                return mc == null ? "Default" : mc.texturePackList.selectedTexturePack.texturePackFileName;
            } catch (LinkageError older) {   // Alpha has no texture pack list
                return "Default";
            }
        }

        @Override
        public boolean connectedTextures() {
            return ConnectedTextures.installed() && Opts.connectedTextures;
        }

        @Override
        public void setConnectedTextures(boolean on) {
            if (!ConnectedTextures.installed() || Opts.connectedTextures == on) return;
            Opts.connectedTextures = on;
            Settings.save();
            var mc = McCompat.minecraft;
            if (mc != null && mc.theWorld != null && mc.renderGlobal != null) mc.renderGlobal.loadRenderers();
        }

        @Override
        public int textureSize() {
            var mc = McCompat.minecraft;
            try {
                return mc == null ? 16 : HdTextures.size(mc.renderEngine);
            } catch (LinkageError older) {
                return 16;
            }
        }

        @Override
        public long worldTime() {
            return mc.theWorld == null ? 0L : McCompat.worldTime(mc.theWorld);
        }

        public void message(String text) {
            Commands.reply(mc, text);
        }

        public Path dataDir() {
            Path dir = Path.of(System.getProperty("betavk.gamedir", "."), "silica-mods", "data", id);
            try {
                Files.createDirectories(dir);
            } catch (IOException e) {
                log("could not create " + dir + ": " + e.getMessage());
            }
            return dir;
        }

        public void log(String text) {
            System.out.println("[" + id + "] " + text);
        }
    }
}
