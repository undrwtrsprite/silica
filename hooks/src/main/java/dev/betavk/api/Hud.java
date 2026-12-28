package dev.betavk.api;

/** Drawing over the game, handed to {@link Silica#onHud}. */
public interface Hud {
    int width();

    int height();

    /** Text with a shadow. The colour is 0xRRGGBB. */
    void text(String text, int x, int y, int color);

    int textWidth(String text);

    /** A filled rectangle. The colour is 0xAARRGGBB. */
    void rect(int x, int y, int width, int height, int argb);
}
