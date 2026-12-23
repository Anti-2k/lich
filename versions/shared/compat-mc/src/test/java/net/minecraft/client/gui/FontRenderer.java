package net.minecraft.client.gui;

/** Stands in for the game's font renderer in the branding test. */
public final class FontRenderer {
    public int getStringWidth(String text) {
        return text.length() * 6;
    }
}
