package dev.betavk.hooks;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/**
 * Silica's own features, each of which the player can switch off in the launcher (its Mods page). The launcher passes the ones that are on in
 * -Dbetavk.mods (ids separated by commas); run without it, the DEFAULTS are on. Performance work and bug fixes are not
 * listed: they are not optional.
 */
public final class Mods {
    /** Discord is on by default in the launcher but left out here, so test and development runs do not post to a real profile. Ids must match launcher/.../Core/Mods.swift. */
    static final String DEFAULTS = "lods,inventory,pickblock,commands,beds,bettergrass,connectedtextures,chunkanimation";

    static Set<String> enabled = parse(System.getProperty("betavk.mods", DEFAULTS));

    private Mods() {
    }

    static Set<String> parse(String list) {
        return new HashSet<>(Arrays.asList(list.split(",")));
    }

    /** The launcher is the only on/off switch: this writes its choices over whatever options.txt says. Values such as grass quality stay. */
    static void apply() {
        Opts.lodEnabled = on("lods") && Opts.lodSwitch;
        Opts.chunkAnimation &= on("chunkanimation");   // the mod only offers it; Video Settings switches it
        Opts.betterGrass = !on("bettergrass") ? 0 : Opts.betterGrass == 0 ? 2 : Opts.betterGrass;
    }

    public static boolean on(String id) {
        return enabled.contains(id);
    }
}
