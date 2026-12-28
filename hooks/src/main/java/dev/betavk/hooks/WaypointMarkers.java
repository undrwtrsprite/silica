package dev.betavk.hooks;

import dev.betavk.render.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.src.FontRenderer;
import net.minecraft.src.GuiIngame;

/**
 * The markers floating over saved waypoints in the world: a small diamond with the name and how far it is. Drawn with the HUD, at the point on screen
 * where the place is, so the text stays the same readable size at any distance and works the same on both renderers.
 */
final class WaypointMarkers {
    private WaypointMarkers() {
    }

    /** Where on a w x h screen the marker of a waypoint belongs, or null when it is behind the player. */
    static float[] project(Minecraft mc, Waypoints.Point point, float partial, int w, int h) {
        var p = mc.thePlayer;
        double x = p.prevPosX + (p.posX - p.prevPosX) * partial;
        double y = p.prevPosY + (p.posY - p.prevPosY) * partial;   // the eyes
        double z = p.prevPosZ + (p.posZ - p.prevPosZ) * partial;
        double yaw = Math.toRadians(p.prevRotationYaw + (p.rotationYaw - p.prevRotationYaw) * partial);
        double pitch = Math.toRadians(p.prevRotationPitch + (p.rotationPitch - p.prevRotationPitch) * partial);
        double bob = Math.sin(System.nanoTime() / 4.0e8) * 0.12;   // a slow hover
        double dx = point.x() + 0.5 - x, dy = point.y() + 2.0 + bob - y, dz = point.z() + 0.5 - z;
        double sy = Math.sin(yaw), cy = Math.cos(yaw), sp = Math.sin(pitch), cp = Math.cos(pitch);
        double depth = -dx * sy * cp - dy * sp + dz * cy * cp;
        if (depth < 0.1) return null;
        double right = -dx * cy - dz * sy;
        double up = -dx * sy * sp + dy * cp + dz * cy * sp;
        double scale = h / 2.0 / Math.tan(Math.toRadians(McCompat.getFovModifier(mc.entityRenderer, partial)) / 2.0);
        return new float[]{(float) (w / 2.0 + right / depth * scale), (float) (h / 2.0 - up / depth * scale)};
    }

    static void draw(GuiIngame gui, FontRenderer font, float partial, int w, int h) {
        Minecraft mc = gui.mc;
        if (mc.thePlayer == null || mc.theWorld == null) return;
        boolean nether = McCompat.isNether(mc.theWorld);
        for (Waypoints.Point point : Waypoints.of(mc)) {
            if (point.nether() != nether) continue;
            float[] at = project(mc, point, partial, w, h);
            if (at == null || at[0] < -40 || at[0] > w + 40 || at[1] < -20 || at[1] > h + 20) continue;
            int x = Math.round(at[0]), y = Math.round(at[1]);
            double dx = point.x() + 0.5 - mc.thePlayer.posX, dz = point.z() + 0.5 - mc.thePlayer.posZ;
            String label = point.name() + "  " + Math.round(Math.hypot(dx, dz)) + "m";
            int half = font.getStringWidth(label) / 2 + 3;
            gui.drawGradientRect(x - half, y - 16, x + half, y - 5, 0x90000000, 0x90000000);
            for (int row = -3; row <= 3; row++) {   // the diamond, with a dark edge
                int width = 3 - Math.abs(row);
                gui.drawGradientRect(x - width - 1, y + row, x + width + 2, y + row + 1, 0xC0000000, 0xC0000000);
                gui.drawGradientRect(x - width, y + row, x + width + 1, y + row + 1, 0xFF7BC96F, 0xFF7BC96F);
            }
            font.drawStringWithShadow(label, x - font.getStringWidth(label) / 2, y - 14, 0xFFFFFF);
        }
        Gfx.glColor4f(1.0F, 1.0F, 1.0F, 1.0F);
    }
}
