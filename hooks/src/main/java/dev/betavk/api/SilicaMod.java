package dev.betavk.api;

/**
 * A Silica mod. Name the implementing class in the jar's silica.mod.properties ({@code main=}); it needs a public constructor with no arguments.
 */
public interface SilicaMod {
    /** Called once, when the game has started. Register what the mod listens to here. */
    void onLoad(Silica silica);
}
