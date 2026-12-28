package dev.betavk.hooks;

import dev.betavk.platform.Display;
import net.minecraft.client.Minecraft;
import net.minecraft.src.GuiButton;
import net.minecraft.src.GuiOptions;

/**
 * -Dbetavk.test=menus: pictures of every settings menu, on whichever version is running, so the versions can be laid side by side
 * (for comparing versions). Each screen is reached by pressing the button a player would press.
 */
final class MenusTest {
    private MenusTest() {
    }

    private static final String DIR = System.getProperty("betavk.test.dir", "/tmp");
    private static final String[] SCREENS = {"options", "video", "lod", "controls", "audio", "world"};
    private static final int[] OPENS = {0, 101, 101, 100, 310, 311};
    private static int frame;

    static void frame(Minecraft mc) {
        try {
            if (++frame == 5) {
                mc.playerController = new net.minecraft.src.PlayerControllerSP(mc);
                mc.gameSettings.difficulty = 0;
                String world = "menus" + System.currentTimeMillis() % 1000000;
                McCompat.startWorldCompat(mc, world, world, 1337L);
                mc.displayGuiScreen(null);
            }
            int at = frame - 40;
            if (at < 0) return;
            int i = at / 10;
            if (i >= SCREENS.length) {
                System.out.println("PASS every settings menu opened");
                System.exit(0);
            }
            if (at % 10 == 0) open(mc, i);
            if (at % 10 == 5) list(mc, SCREENS[i]);
            if (at % 10 == 7) Display.captureNextFrame(DIR + "/" + SCREENS[i] + ".png");
        } catch (Throwable t) {
            System.out.println("FAIL " + SCREENS[Math.max(0, Math.min(SCREENS.length - 1, (frame - 40) / 10))] + ": " + t);
            t.printStackTrace();
            System.exit(1);
        }
    }

    /** One line per button, for comparing versions: screen, setting (the label before its colon or number), place and width. */
    private static void list(Minecraft mc, String screen) throws ReflectiveOperationException {
        var field = net.minecraft.src.GuiScreen.class.getDeclaredField("controlList");
        field.setAccessible(true);
        for (Object o : (java.util.List<?>) field.get(mc.currentScreen)) {
            GuiButton b = (GuiButton) o;
            String name = b.displayString.split(":")[0].replace("...", "").trim();
            int width = b.width;
            if (screen.equals("controls") && b.id < mc.gameSettings.keyBindings.length) {
                // The newer screen puts the key's name beside a narrow button: name it from the binding and compare the place only.
                Object binding = mc.gameSettings.keyBindings[b.id];
                for (var f : binding.getClass().getFields()) {
                    if (width == 70 && f.getType() == String.class) name = String.valueOf(f.get(binding)).replace("key.", "").replace("togglefog", "toggle fog").replace("fog", "toggle fog").replace("toggle toggle", "toggle");
                }
                width = 0;
            }
            name = name.toLowerCase(java.util.Locale.ROOT);
            System.out.println("BUTTON|" + screen + "|" + name + "|" + (b.xPosition - mc.currentScreen.width / 2) + "," + (b.yPosition - mc.currentScreen.height / 6) + "," + width);
        }
    }

    private static void open(Minecraft mc, int i) {
        var options = new GuiOptions(null, mc.gameSettings);
        mc.displayGuiScreen(options);
        if (OPENS[i] != 0) press(options, OPENS[i]);
        if (SCREENS[i].equals("lod")) mc.displayGuiScreen(new LodOptionsScreen(mc.currentScreen, mc.gameSettings));
    }

    private static void press(GuiOptions screen, int id) {
        for (Object o : screen.controlList) {
            if (o instanceof GuiButton b && b.id == id) {
                OptionsScreens.action(screen, b);
                return;
            }
        }
        throw new IllegalStateException("Options has no button " + id);
    }
}
