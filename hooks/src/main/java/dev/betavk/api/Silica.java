package dev.betavk.api;

import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * What a mod can do. It names no Minecraft class, so one mod jar works on every Golden Age version Silica runs. Everything is called on the game
 * thread. A mod that throws is switched off for the rest of the session and the error is logged.
 *
 * <p>Added to, never changed: {@link #API} goes up when something new appears.
 */
public interface Silica {
    int API = 1;

    /** The version being played, such as b1.7.3 or a1.2.6. */
    String gameVersion();

    /** 20 times a second. */
    void onTick(Runnable task);

    /** Every frame, to draw over the game. Coordinates are GUI pixels from the top left. */
    void onHud(Consumer<Hud> draw);

    /** A key pressed in the world with no screen open. Key codes are LWJGL 2's (B is 48, M is 50, G is 34). */
    void onKey(int key, Runnable task);

    /** A chat command: onCommand("home", ...) answers /home. The array holds the words after the name. */
    void onCommand(String name, Consumer<String[]> task);

    /** A world was entered. */
    void onWorldJoin(Runnable task);

    /** The player, or null when not in a world. */
    Player player();

    /** The block id at a place, or 0 when there is no world. */
    int blockId(int x, int y, int z);

    /** The block's data value (wool colour, growth stage and so on). */
    int blockData(int x, int y, int z);

    /** Places a block. Single player only; returns false in multiplayer or with no world. */
    boolean setBlock(int x, int y, int z, int id, int data);

    /** The world's time in ticks, or 0 when there is no world. A day is 24000. */
    long worldTime();

    /** A line in the chat that only this player sees. */
    void message(String text);

    /** A folder of the mod's own, created on first use, inside the game folder. */
    Path dataDir();

    void log(String text);

    /** The file name of the texture pack in use, or "Default". */
    default String texturePack() {
        return "Default";
    }

    /** Pixels across one tile of the terrain sheet in use: 16 for Beta's own, more with a sharper pack. */
    default int textureSize() {
        return 16;
    }

    /** Whether glass and bookshelves are joining up: the Connected Textures mod is on and switched on in Video Settings. */
    default boolean connectedTextures() {
        return false;
    }

    /** Switch joined glass and bookshelves on or off, as the Video Settings button does. Nothing happens without the mod. */
    default void setConnectedTextures(boolean on) {
    }

    /** x and z are the position; y is the height of the feet. Yaw 0 faces +z. */
    record Player(double x, double y, double z, float yaw, float pitch, int health) {
    }
}
