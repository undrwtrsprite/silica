package dev.betavk.hooks;

import dev.betavk.render.Gfx;
import net.minecraft.src.ItemRenderer;
import net.minecraft.src.ItemStack;
import net.minecraft.src.Tessellator;

/**
 * Flat items held in the hand, built with as many slices as the pack has pixels. Beta cuts them into 16 whatever the sheet, which turns a
 * sharper item into a saw blade. Blocks, and packs of 16 pixels, are left to the game.
 */
public final class HeldItems {
    private HeldItems() {
    }

    private static int cell() {
        var mc = McCompat.minecraft;
        return mc == null ? 16 : HdTextures.size(mc.renderEngine);
    }

    private static boolean asBlock(ItemStack st) {
        return st.itemID < 256 && net.minecraft.src.Block.blocksList[st.itemID] != null
                && net.minecraft.src.RenderBlocks.renderItemIn3d(net.minecraft.src.Block.blocksList[st.itemID].getRenderType());
    }

    /** atStartCancelable of ItemRenderer.renderItem(EntityLiving, ItemStack). */
    public static boolean draw(ItemRenderer r, net.minecraft.src.EntityLiving holder, ItemStack st) {
        int n = cell();
        if (n <= 16 || asBlock(st)) return false;
        flat(st, holder.getItemIcon(st), n);
        return true;
    }

    /** atStartCancelable of ItemRenderer.renderItem(ItemStack), before Beta 1.3. */
    public static boolean drawOld(ItemRenderer r, ItemStack st) {
        int n = cell();
        if (n <= 16 || asBlock(st)) return false;
        flat(st, st.getIconIndex(), n);
        return true;
    }

    private static void flat(ItemStack st, int icon, int n) {
        var engine = McCompat.minecraft.renderEngine;
        Gfx.glPushMatrix();
        Gfx.glBindTexture(0xDE1, engine.getTexture(st.itemID < 256 ? "/terrain.png" : "/gui/items.png"));
        Tessellator t = Tessellator.instance;
        float u0 = (icon % 16 * 16) / 256F, u1 = (icon % 16 * 16 + 15.99F) / 256F;
        float v0 = (icon / 16 * 16) / 256F, v1 = (icon / 16 * 16 + 15.99F) / 256F;
        float half = 1F / (32F * n), step = 1F / n, depth = 0.0625F;
        Gfx.glEnable(32826);   // rescale normals
        Gfx.glTranslatef(0F, -0.3F, 0F);
        Gfx.glScalef(1.5F, 1.5F, 1.5F);
        Gfx.glRotatef(50F, 0F, 1F, 0F);
        Gfx.glRotatef(335F, 0F, 0F, 1F);
        Gfx.glTranslatef(-0.9375F, -0.0625F, 0F);
        t.startDrawingQuads();
        t.setNormal(0F, 0F, 1F);
        t.addVertexWithUV(0, 0, 0, u1, v1);
        t.addVertexWithUV(1, 0, 0, u0, v1);
        t.addVertexWithUV(1, 1, 0, u0, v0);
        t.addVertexWithUV(0, 1, 0, u1, v0);
        t.draw();
        t.startDrawingQuads();
        t.setNormal(0F, 0F, -1F);
        t.addVertexWithUV(0, 1, -depth, u1, v0);
        t.addVertexWithUV(1, 1, -depth, u0, v0);
        t.addVertexWithUV(1, 0, -depth, u0, v1);
        t.addVertexWithUV(0, 0, -depth, u1, v1);
        t.draw();
        t.startDrawingQuads();
        t.setNormal(-1F, 0F, 0F);
        for (int i = 0; i < n; i++) {
            float f = i * step, u = u1 + (u0 - u1) * f - half;
            t.addVertexWithUV(f, 0, -depth, u, v1);
            t.addVertexWithUV(f, 0, 0, u, v1);
            t.addVertexWithUV(f, 1, 0, u, v0);
            t.addVertexWithUV(f, 1, -depth, u, v0);
        }
        t.draw();
        t.startDrawingQuads();
        t.setNormal(1F, 0F, 0F);
        for (int i = 0; i < n; i++) {
            float f = i * step, u = u1 + (u0 - u1) * f - half, x = f + step;
            t.addVertexWithUV(x, 1, -depth, u, v0);
            t.addVertexWithUV(x, 1, 0, u, v0);
            t.addVertexWithUV(x, 0, 0, u, v1);
            t.addVertexWithUV(x, 0, -depth, u, v1);
        }
        t.draw();
        t.startDrawingQuads();
        t.setNormal(0F, 1F, 0F);
        for (int i = 0; i < n; i++) {
            float f = i * step, v = v1 + (v0 - v1) * f - half, y = f + step;
            t.addVertexWithUV(0, y, 0, u1, v);
            t.addVertexWithUV(1, y, 0, u0, v);
            t.addVertexWithUV(1, y, -depth, u0, v);
            t.addVertexWithUV(0, y, -depth, u1, v);
        }
        t.draw();
        t.startDrawingQuads();
        t.setNormal(0F, -1F, 0F);
        for (int i = 0; i < n; i++) {
            float f = i * step, v = v1 + (v0 - v1) * f - half;
            t.addVertexWithUV(1, f, 0, u0, v);
            t.addVertexWithUV(0, f, 0, u1, v);
            t.addVertexWithUV(0, f, -depth, u1, v);
            t.addVertexWithUV(1, f, -depth, u0, v);
        }
        t.draw();
        Gfx.glDisable(32826);
        Gfx.glPopMatrix();
    }
}
