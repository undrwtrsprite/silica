package dev.betavk.hooks;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import javax.imageio.ImageIO;

/**
 * Resource packs made for today's game (assets/minecraft/textures, one file for each block) used as Beta texture packs: when Beta asks for
 * one of its sheets and the pack has none, the sheet is put together from the pack's files over Beta's own, at the pack's resolution.
 */
public final class ModernPack {
    private ModernPack() {
    }

    private static final String ROOT = "assets/minecraft/";

    /** terrain.png position (column + 16 * row) and the modern block file for it. */
    private static final String TERRAIN = "0 grass_block_top,1 stone,2 dirt,3 grass_block_side,4 oak_planks,5 smooth_stone_slab_side,6 smooth_stone,7 bricks,8 tnt_side,9 tnt_top,"
            + "10 tnt_bottom,11 cobweb,12 poppy,13 dandelion,15 oak_sapling,16 cobblestone,17 bedrock,18 sand,19 gravel,20 oak_log,21 oak_log_top,22 iron_block,23 gold_block,"
            + "24 diamond_block,28 red_mushroom,29 brown_mushroom,32 gold_ore,33 iron_ore,34 coal_ore,35 bookshelf,36 mossy_cobblestone,37 obsidian,38 grass_block_side_overlay,"
            + "39 short_grass,43 crafting_table_top,44 furnace_front,45 furnace_side,46 dispenser_front,48 sponge,49 glass,50 diamond_ore,51 redstone_ore,52 oak_leaves,"
            + "53 oak_leaves,55 dead_bush,56 fern,59 crafting_table_side,60 crafting_table_front,61 furnace_front_on,62 furnace_top,63 spruce_sapling,64 white_wool,65 spawner,"
            + "66 snow,67 ice,68 grass_block_snow,69 cactus_top,70 cactus_side,71 cactus_bottom,72 clay,73 sugar_cane,74 jukebox_side,75 jukebox_top,79 birch_sapling,80 torch,"
            + "81 oak_door_top,82 iron_door_top,83 ladder,84 oak_trapdoor,86 farmland_moist,87 farmland,88 wheat_stage0,89 wheat_stage1,90 wheat_stage2,91 wheat_stage3,"
            + "92 wheat_stage4,93 wheat_stage5,94 wheat_stage6,95 wheat_stage7,96 lever,97 oak_door_bottom,98 iron_door_bottom,99 redstone_torch,102 pumpkin_top,103 netherrack,"
            + "104 soul_sand,105 glowstone,106 piston_top_sticky,107 piston_top,108 piston_side,109 piston_bottom,110 piston_inner,112 rail_corner,113 black_wool,114 gray_wool,"
            + "115 redstone_torch_off,116 spruce_log,117 birch_log,118 pumpkin_side,119 carved_pumpkin,120 jack_o_lantern,121 cake_top,122 cake_side,123 cake_inner,"
            + "124 cake_bottom,128 rail,129 red_wool,130 pink_wool,131 repeater,132 spruce_leaves,133 spruce_leaves,144 lapis_block,145 green_wool,146 lime_wool,147 repeater_on,"
            + "160 lapis_ore,161 brown_wool,162 yellow_wool,163 powered_rail,176 sandstone_top,177 blue_wool,178 light_blue_wool,179 powered_rail_on,192 sandstone,"
            + "193 purple_wool,194 magenta_wool,195 detector_rail,208 sandstone_bottom,209 cyan_wool,210 orange_wool,225 light_gray_wool";

    private static final String ITEMS = "0 leather_helmet,1 chainmail_helmet,2 iron_helmet,3 diamond_helmet,4 golden_helmet,5 flint_and_steel,6 flint,7 coal,8 string,9 wheat_seeds,10 apple,"
            + "11 golden_apple,12 egg,13 sugar,14 snowball,16 leather_chestplate,17 chainmail_chestplate,18 iron_chestplate,19 diamond_chestplate,20 golden_chestplate,21 bow,"
            + "22 brick,23 iron_ingot,24 feather,25 wheat,26 painting,27 sugar_cane,28 bone,29 cake,30 slime_ball,32 leather_leggings,33 chainmail_leggings,34 iron_leggings,"
            + "35 diamond_leggings,36 golden_leggings,37 arrow,39 gold_ingot,40 gunpowder,41 bread,42 oak_sign,43 oak_door,44 iron_door,45 red_bed,48 leather_boots,"
            + "49 chainmail_boots,50 iron_boots,51 diamond_boots,52 golden_boots,53 stick,55 diamond,56 redstone,57 clay_ball,58 paper,59 book,60 map,64 wooden_sword,"
            + "65 stone_sword,66 iron_sword,67 diamond_sword,68 golden_sword,69 fishing_rod,71 bowl,72 mushroom_stew,73 glowstone_dust,74 bucket,75 water_bucket,76 lava_bucket,"
            + "77 milk_bucket,78 ink_sac,80 wooden_shovel,81 stone_shovel,82 iron_shovel,83 diamond_shovel,84 golden_shovel,86 repeater,87 porkchop,88 cooked_porkchop,89 cod,"
            + "90 cooked_cod,92 cookie,93 shears,96 wooden_pickaxe,97 stone_pickaxe,98 iron_pickaxe,99 diamond_pickaxe,100 golden_pickaxe,104 saddle,112 wooden_axe,"
            + "113 stone_axe,114 iron_axe,115 diamond_axe,116 golden_axe,128 wooden_hoe,129 stone_hoe,130 iron_hoe,131 diamond_hoe,132 golden_hoe,135 minecart,136 oak_boat,"
            + "151 chest_minecart,167 furnace_minecart,240 music_disc_13,241 music_disc_cat";

    /** Beta pictures that are one modern file, laid out the same way. */
    private static final Map<String, String> SAME = Map.ofEntries(
            Map.entry("/misc/grasscolor.png", "textures/colormap/grass.png"),
            Map.entry("/misc/foliagecolor.png", "textures/colormap/foliage.png"),
            Map.entry("/font/default.png", "textures/font/ascii.png"),
            Map.entry("/default.png", "textures/font/ascii.png"),
            Map.entry("/terrain/sun.png", "textures/environment/sun.png"),
            Map.entry("/environment/clouds.png", "textures/environment/clouds.png"),
            Map.entry("/environment/rain.png", "textures/environment/rain.png"),
            Map.entry("/environment/snow.png", "textures/environment/snow.png"),
            Map.entry("/misc/vignette.png", "textures/misc/vignette.png"),
            Map.entry("/misc/pumpkinblur.png", "textures/misc/pumpkinblur.png"),
            Map.entry("/misc/shadow.png", "textures/misc/shadow.png"),
            Map.entry("/gui/icons.png", "textures/gui/icons.png"),
            Map.entry("/gui/gui.png", "textures/gui/widgets.png"),
            Map.entry("/mob/cow.png", "textures/entity/cow/cow.png"),
            Map.entry("/mob/squid.png", "textures/entity/squid.png"),
            Map.entry("/custom_lava_still.png", "textures/block/lava_still.png"),
            Map.entry("/custom_lava_flowing.png", "textures/block/lava_flow.png"),
            Map.entry("/custom_fire_e_w.png", "textures/block/fire_0.png"),
            Map.entry("/custom_fire_n_s.png", "textures/block/fire_1.png"),
            Map.entry("/custom_portal.png", "textures/block/nether_portal.png"));

    private static final Map<Object, Map<String, byte[]>> MADE = new WeakHashMap<>();

    /** replaceBody of TexturePackCustom.getResourceAsStream (func_6481_a on older versions). */
    public static InputStream resource(net.minecraft.src.TexturePackCustom pack, String name) {
        return read(pack, (ZipFile) TexNames.byType(pack, "java.util.zip.ZipFile"), name);
    }

    /** The named picture from the zip, made from a modern pack's files if need be, else the game's own. */
    static InputStream read(Object pack, ZipFile zip, String name) {
        if (zip != null) {
            try {
                ZipEntry own = zip.getEntry(name.substring(1));
                if (own != null) return zip.getInputStream(own);
                byte[] made = modern(pack, zip, name);
                if (made != null) return new ByteArrayInputStream(made);
            } catch (IOException | RuntimeException broken) {
                System.out.println("[betavk] texture pack: " + name + " could not be read: " + broken);
            }
        }
        return ModernPack.class.getResourceAsStream(name);
    }

    static java.util.List<String> sameNames() {
        return SAME.keySet().stream().sorted().toList();
    }

    static byte[] modern(Object pack, ZipFile zip, String name) throws IOException {
        Map<String, byte[]> made = MADE.computeIfAbsent(pack, p -> new HashMap<>());
        if (made.containsKey(name)) return made.get(name);
        byte[] out = null;
        if (name.equals("/terrain.png")) out = sheet(zip, name, TERRAIN, "textures/block/");
        else if (name.equals("/gui/items.png")) out = sheet(zip, name, ITEMS, "textures/item/");
        else {
            String file = SAME.get(name);
            ZipEntry e = file == null ? null : zip.getEntry(ROOT + file);
            if (e != null) {
                try (InputStream in = zip.getInputStream(e)) {
                    out = in.readAllBytes();
                }
            }
        }
        made.put(name, out);
        return out;
    }

    /** Beta's own sheet, scaled to the pack's tile size, with every tile the pack has drawn over it; null if it has none of them. */
    private static byte[] sheet(ZipFile zip, String name, String table, String folder) throws IOException {
        Map<Integer, BufferedImage> tiles = new HashMap<>();
        int size = 16;
        for (String entry : table.split(",")) {
            int space = entry.indexOf(' ');
            ZipEntry e = zip.getEntry(ROOT + folder + entry.substring(space + 1) + ".png");
            if (e == null) continue;
            try (InputStream in = zip.getInputStream(e)) {
                BufferedImage img = ImageIO.read(in);
                if (img == null || img.getWidth() > 1024 || img.getHeight() < img.getWidth()) continue;
                tiles.put(Integer.parseInt(entry.substring(0, space)), img);
                size = Math.max(size, Math.min(128, img.getWidth()));
            }
        }
        if (tiles.isEmpty()) return null;
        BufferedImage sheet = new BufferedImage(size * 16, size * 16, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = sheet.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
        try (InputStream in = ModernPack.class.getResourceAsStream(name)) {
            g.drawImage(ImageIO.read(in), 0, 0, size * 16, size * 16, null);
        }
        g.setComposite(java.awt.AlphaComposite.Src);   // a see-through pixel in the pack stays see-through
        for (var t : tiles.entrySet()) {
            int x = t.getKey() % 16 * size, y = t.getKey() / 16 * size, w = t.getValue().getWidth();
            g.drawImage(t.getValue(), x, y, x + size, y + size, 0, 0, w, w, null);   // the first frame of an animated one
        }
        g.dispose();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(sheet, "png", bytes);
        return bytes.toByteArray();
    }
}
