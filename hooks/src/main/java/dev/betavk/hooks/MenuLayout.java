package dev.betavk.hooks;

import net.minecraft.src.GuiButton;

import java.util.List;
import java.util.Locale;

/**
 * Where each button sits, by what it says, so every supported version puts a setting in the same spot whatever order the game itself
 * builds its screen in.
 */
final class MenuLayout {
    private MenuLayout() {
    }

    /** Video Settings, two to a row. What every version has comes first; what only the newer games have comes after it. */
    private static final String[] VIDEO = {"graphics", "render distance", "max fps", "show fps", "view bobbing", "fullscreen", "3d anaglyph",
            "lod settings", "better grass", "chunk animation", "connected textures", "smooth lighting", "performance", "gui scale", "advanced opengl"};

    /** Controls, two to a row, in the order the newer games list their keys. Alpha 1.0 has no sneaking, so its two location keys take those spots. */
    private static final String[] CONTROLS = {"forward", "left", "back", "right", "jump", "sneak|save location", "drop", "inventory", "chat",
            "toggle fog", "zoom", "sneak mode|load location", "sensitivity", "invert mouse"};

    private static final int VIDEO_ROWS = 8, VIDEO_ROW = 22;

    /** The row pitch and Done are the same on every version, so nothing moves between them; the title stays clear above. */
    static void video(List<?> buttons, int width, int height) {
        int top = height / 6 - 6;
        int slot = 0;
        for (GuiButton b : ordered(buttons, VIDEO)) {
            b.xPosition = width / 2 - 155 + slot % 2 * 160;
            b.yPosition = top + VIDEO_ROW * (slot / 2);
            slot++;
        }
        for (Object o : buttons) {
            GuiButton b = (GuiButton) o;
            if (b.id == 200) {
                b.xPosition = width / 2 - 100;
                b.yPosition = top + VIDEO_ROWS * VIDEO_ROW + 4;
            }
        }
    }

    /** Alpha's Controls screen lists the keys in another order; their names are on the buttons, so they can simply be moved. */
    static void controls(List<?> buttons, int width, int height) {
        for (Object o : buttons) {
            GuiButton b = (GuiButton) o;
            int slot = b.id == 200 ? -1 : rank(b.displayString, CONTROLS);
            if (b.id == Controls.SNEAK_MODE) slot = rank("sneak mode", CONTROLS);
            if (slot >= 0) {
                b.xPosition = width / 2 - 155 + slot % 2 * 160;
                b.yPosition = height / 6 + 24 * (slot / 2);
            } else if (b.id == 200) {
                b.xPosition = width / 2 - 100;
                b.width = 200;
                b.yPosition = height / 6 + 24 * ((CONTROLS.length + 1) / 2);
            }
        }
    }

    private static List<GuiButton> ordered(List<?> buttons, String[] order) {
        return buttons.stream().map(o -> (GuiButton) o).filter(b -> b.id != 200)
                .sorted(java.util.Comparator.comparingInt(b -> {
                    int at = rank(b.displayString, order);
                    return at < 0 ? order.length : at;
                })).toList();
    }

    /** The place of a button in the list, by the text before its colon. */
    private static int rank(String label, String[] order) {
        String name = label.toLowerCase(Locale.ROOT);
        int colon = name.indexOf(':');
        if (colon >= 0) name = name.substring(0, colon);
        name = name.replace("...", "").replace("(off)", "").replace("limit framerate", "performance").trim();
        for (int i = 0; i < order.length; i++) {
            for (String known : order[i].split("\\|")) {
                if (name.equals(known)) return i;
            }
        }
        return -1;
    }
}
