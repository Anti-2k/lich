package net.minecraftforge.fml.client;

import net.minecraft.client.gui.GuiScreen;

/** Compile-time stub of FML 1.12.2's config screens, for Lich's mods screen. */
public interface IModGuiFactory {
    boolean hasConfigGui();

    GuiScreen createConfigGui(GuiScreen parent);
}
