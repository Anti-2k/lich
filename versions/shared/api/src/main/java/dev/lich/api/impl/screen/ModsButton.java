package dev.lich.api.impl.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.List;

/**
 * The Mods buttons without Forge, where Forge has its own: in the main menu right of a Realms button of half the width,
 * and in the pause menu right of Options. Called from the two menus, which Lich patches
 * ({@code dev.lich.compat.shared.ModsScreenPatches}).
 */
public final class ModsButton {
    /** Forge's ids for its buttons, which vanilla's menus don't use. */
    private static final int ID = 6;
    private static final int PAUSE_ID = 12;
    /** The pause menu's Open to LAN. */
    private static final int LAN_ID = 7;

    private ModsButton() {
    }

    /** {@code firstRow} is the Singleplayer button's y; Realms is two rows below it. */
    public static void add(GuiScreen menu, List<GuiButton> buttons, int firstRow, int rowHeight) {
        buttons.add(new GuiButton(ID, menu.width / 2 + 2, firstRow + rowHeight * 2, 98, 20, "Mods"));
    }

    public static void clicked(GuiScreen menu, GuiButton button) {
        if (button.id == ID) {
            Minecraft.getMinecraft().displayGuiScreen(new ModsScreen(menu));
        }
    }

    /** As in Forge's pause menu: Open to LAN moves up to the empty row, over its whole width, and Mods takes its place. */
    public static void addToPauseMenu(GuiScreen menu, List<GuiButton> buttons) {
        int options = menu.height / 4 + 96 - 16;
        for (int i = 0; i < buttons.size(); i++) {
            GuiButton lan = buttons.get(i);
            if (lan.id == LAN_ID) {
                // A new one: a button's width can't be changed on every version.
                GuiButton wide = new GuiButton(LAN_ID, menu.width / 2 - 100, options - 24, 200, 20, lan.displayString);
                wide.enabled = lan.enabled;
                buttons.set(i, wide);
            }
        }
        buttons.add(new GuiButton(PAUSE_ID, menu.width / 2 + 2, options, 98, 20, "Mods"));
    }

    public static void clickedInPauseMenu(GuiScreen menu, GuiButton button) {
        if (button.id == PAUSE_ID) {
            Minecraft.getMinecraft().displayGuiScreen(new ModsScreen(menu));
        }
    }
}
