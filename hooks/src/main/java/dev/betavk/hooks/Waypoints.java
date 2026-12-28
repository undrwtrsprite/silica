package dev.betavk.hooks;

import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiButton;
import net.minecraft.src.GuiScreen;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Places saved in the world's folder (silica-waypoints.txt, one "x y z nether name" per line). Part of the minimap add-on: B saves where you stand,
 * M opens the list. On a server, where there is no world folder, they last until the game closes.
 */
public final class Waypoints extends GuiScreen {
    record Point(int x, int y, int z, boolean nether, String name) { }

    private static final int ADD = 370, DONE = 200, REMOVE = 400, PAGE = 6;
    private static final List<Point> points = new ArrayList<>();
    private static Object loadedWorld;
    private static File file;
    private int page;

    static List<Point> of(Minecraft mc) {
        if (mc.theWorld != loadedWorld) load(mc);
        return points;
    }

    private static void load(Minecraft mc) {
        loadedWorld = mc.theWorld;
        points.clear();
        file = null;
        if (mc.theWorld == null) return;
        File dir = McCompat.saveDirectory(mc.theWorld);
        if (dir == null) return;
        file = new File(dir, "silica-waypoints.txt");
        if (!file.isFile()) return;
        try {
            for (String line : Files.readAllLines(file.toPath(), StandardCharsets.UTF_8)) {
                String[] p = line.split(" ", 5);
                if (p.length != 5) continue;
                try {
                    points.add(new Point(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2]), p[3].equals("1"), p[4]));
                } catch (NumberFormatException ignored) {
                }
            }
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private static void save() {
        if (file == null) return;
        List<String> lines = new ArrayList<>();
        for (Point p : points) lines.add(p.x + " " + p.y + " " + p.z + " " + (p.nether ? 1 : 0) + " " + p.name);
        try {
            Files.write(file.toPath(), lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    static void addHere(Minecraft mc) {
        if (mc.thePlayer == null) return;
        var list = of(mc);
        int n = 1;
        for (Point p : list) {
            if (p.name.startsWith("Waypoint ")) {
                try {
                    n = Math.max(n, Integer.parseInt(p.name.substring(9)) + 1);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        Point p = new Point((int) Math.floor(mc.thePlayer.posX), (int) Math.floor(mc.thePlayer.boundingBox.minY), (int) Math.floor(mc.thePlayer.posZ),
                McCompat.isNether(mc.theWorld), "Waypoint " + n);
        list.add(p);
        save();
        Commands.reply(mc, p.name + " saved at " + p.x + " " + p.y + " " + p.z);
    }

    @SuppressWarnings("unchecked")
    @Override public void initGui() {
        controlList.clear();
        var list = of(mc);
        page = Math.max(0, Math.min(page, (list.size() - 1) / PAGE));
        for (int i = 0; i < PAGE && page * PAGE + i < list.size(); i++) {
            controlList.add(new GuiButton(REMOVE + page * PAGE + i, width / 2 + 108, height / 6 + 24 * i, 60, 20, "Remove"));
        }
        int y = height / 6 + 156;
        controlList.add(new GuiButton(ADD, width / 2 - 155, y, 150, 20, "Save this place"));
        controlList.add(new GuiButton(DONE, width / 2 + 5, y, 150, 20, "Done"));
    }

    @Override public void actionPerformed(GuiButton b) {
        if (b.id == DONE) {
            mc.displayGuiScreen(null);
            mc.setIngameFocus();
            return;
        }
        if (b.id == ADD) {
            addHere(mc);
            page = (of(mc).size() - 1) / PAGE;
        } else if (b.id >= REMOVE && b.id - REMOVE < points.size()) {
            points.remove(b.id - REMOVE);
            save();
        }
        initGui();
    }

    @Override public boolean doesGuiPauseGame() {
        return true;
    }

    @Override public void drawScreen(int mx, int my, float partial) {
        drawDefaultBackground();
        var list = of(mc);
        drawCenteredString(fontRenderer, "Waypoints", width / 2, 20, 0xFFFFFF);
        if (list.isEmpty()) drawCenteredString(fontRenderer, "None yet. Press B anywhere to save one.", width / 2, height / 6 + 30, 0xA0A0A0);
        for (int i = 0; i < PAGE && page * PAGE + i < list.size(); i++) {
            Point p = list.get(page * PAGE + i);
            int y = height / 6 + 24 * i + 6;
            drawString(fontRenderer, p.name + (p.nether ? " (Nether)" : ""), width / 2 - 168, y, 0xFFFFFF);
            drawString(fontRenderer, p.x + " " + p.y + " " + p.z, width / 2 - 30, y, 0xA0A0A0);
        }
        super.drawScreen(mx, my, partial);
    }
}
