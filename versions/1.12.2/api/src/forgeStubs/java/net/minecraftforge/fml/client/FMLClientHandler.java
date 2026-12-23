package net.minecraftforge.fml.client;

import net.minecraftforge.fml.common.ModContainer;
import net.minecraft.client.resources.IResourcePack;
import java.util.ArrayList;

/** Compile-time stub of FML 1.12.2's client side, for Lich's mods screen. */
public class FMLClientHandler {
    public static FMLClientHandler instance() {
        return null;
    }

    public void addSpecialModEntries(ArrayList<ModContainer> mods) {
    }

    public IResourcePack getResourcePackFor(String modId) {
        return null;
    }

    public IModGuiFactory getGuiFactoryFor(ModContainer mod) {
        return null;
    }
}
