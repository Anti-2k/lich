package dev.lich.api.impl.screen;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IResourcePack;
import net.minecraftforge.common.ForgeVersion;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.ModMetadata;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/** The Forge 1.8.9 mods in {@link ModsScreen}, with what FML's own mod list shows of them. Only used when Forge runs. */
final class ForgeMods {
    private ForgeMods() {
    }

    /** How many mods FML loaded, as its own count says. */
    static int count() {
        return Loader.instance().getModList().size();
    }

    /** FML's mods, and OptiFine, which FML lists without counting it. */
    static List<ModEntry> list() {
        ArrayList<ModContainer> mods = new ArrayList<>();
        FMLClientHandler.instance().addSpecialModEntries(mods);
        mods.addAll(Loader.instance().getModList());
        List<ModEntry> entries = new ArrayList<>();
        for (ModContainer mod : mods) {
            // FML and its mods promise metadata, but not every coremod's container has it.
            ModMetadata metadata = mod.getMetadata() == null ? new ModMetadata() : mod.getMetadata();
            entries.add(new Entry(mod, metadata));
        }
        return entries;
    }

    private static List<String> facts(ModContainer mod, ModMetadata metadata) {
        List<String> facts = new ArrayList<>();
        // OptiFine has none.
        Object state = Loader.instance().getModState(mod);
        ModEntry.fact(facts, "State", state == null ? "" : state.toString());
        if (metadata.authorList != null) {
            ModEntry.fact(facts, "Authors", metadata.getAuthorList());
        }
        ModEntry.fact(facts, "Credits", metadata.credits);
        ModEntry.fact(facts, "Part of", metadata.parent);
        ForgeVersion.CheckResult update = ForgeVersion.getResult(mod);
        if (update.status == ForgeVersion.Status.OUTDATED || update.status == ForgeVersion.Status.BETA_OUTDATED) {
            facts.add("Update available" + (update.url == null ? "" : ": " + update.url));
        }
        return facts;
    }

    private static final class Entry extends ModEntry {
        private final ModContainer mod;
        private final String logoFile;

        Entry(ModContainer mod, ModMetadata metadata) {
            super(Kind.FORGE, mod.getModId(), mod.getName(), mod.getDisplayVersion(), metadata.description, metadata.url,
                    facts(mod, metadata));
            this.mod = mod;
            this.logoFile = text(metadata.logoFile);
        }

        /** From the mod's resource pack, or else the class path, as FML looks for it. */
        @Override
        BufferedImage logo() throws IOException {
            if (logoFile.isEmpty()) {
                return null;
            }
            IResourcePack pack = FMLClientHandler.instance().getResourcePackFor(id);
            if (pack != null) {
                return pack.getPackImage();
            }
            try (InputStream in = FMLClientHandler.class.getResourceAsStream(logoFile)) {
                return in == null ? null : ImageIO.read(in);
            }
        }

        @Override
        boolean hasConfig() {
            IModGuiFactory factory = FMLClientHandler.instance().getGuiFactoryFor(mod);
            return factory != null && factory.mainConfigGuiClass() != null;
        }

        @Override
        GuiScreen config(GuiScreen parent) throws ReflectiveOperationException {
            return FMLClientHandler.instance().getGuiFactoryFor(mod).mainConfigGuiClass()
                    .getConstructor(GuiScreen.class).newInstance(parent);
        }
    }
}
