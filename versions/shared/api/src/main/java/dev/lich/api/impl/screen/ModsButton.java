package dev.lich.api.impl.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

import java.util.List;

/**
 * The main menu's Mods button without Forge, where Forge has its own: right of a Realms button of half the width. Called
 * from the main menu, which Lich patches ({@code dev.lich.compat.shared.ModsScreenPatches}).
 */
public final class ModsButton {
    /** Forge's id for its button, which vanilla's main menu doesn't use. */
    private static final int ID = 6;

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
}
