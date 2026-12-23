package dev.lich.api.impl.screen;

import dev.lich.compat.shared.MavenRanges;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.IResourcePack;
import org.apache.logging.log4j.LogManager;
import net.minecraftforge.common.ForgeVersion;
import net.minecraftforge.fml.client.FMLClientHandler;
import net.minecraftforge.fml.client.IModGuiFactory;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.fml.common.ModMetadata;
import net.minecraftforge.fml.common.versioning.ArtifactVersion;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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
        Map<String, String> names = new HashMap<>();
        for (ModContainer mod : mods) {
            names.put(mod.getModId(), mod.getName());
        }
        List<ModEntry> entries = new ArrayList<>();
        for (ModContainer mod : mods) {
            // FML and its mods promise metadata, but not every coremod's container has it.
            ModMetadata metadata = mod.getMetadata() == null ? new ModMetadata() : mod.getMetadata();
            entries.add(new Entry(mod, metadata, names));
        }
        return entries;
    }

    private static final class Entry extends ModEntry {
        private final ModContainer mod;
        private final String logoFile;

        Entry(ModContainer mod, ModMetadata metadata, Map<String, String> names) {
            super(Kind.FORGE, mod.getModId(), mod.getName(), mod.getDisplayVersion(), metadata.description);
            this.mod = mod;
            this.logoFile = text(metadata.logoFile);
            authors = metadata.authorList == null ? "" : text(metadata.getAuthorList());
            website = text(metadata.url);
            file = mod.getSource() == null ? "" : mod.getSource().getName();
            if (!text(metadata.credits).isEmpty()) {
                credits.addAll(text(metadata.credits).lines().toList());
            }
            // OptiFine has none.
            Object state = Loader.instance().getModState(mod);
            fact("State", state == null ? "" : state.toString());
            fact("Part of", names.getOrDefault(text(metadata.parent), metadata.parent));
            addRequirements(names);
        }

        /** From {@code @Mod} and {@code mcmod.info}. The containers of coremods may not know. */
        private void addRequirements(Map<String, String> names) {
            try {
                Object minecraft = mod.acceptableMinecraftVersionRange();
                if (minecraft != null) {
                    requires("Minecraft", MavenRanges.inWords(minecraft.toString()));
                }
                if (mod.getRequirements() != null) {
                    for (ArtifactVersion needed : mod.getRequirements()) {
                        requires(names.getOrDefault(needed.getLabel(), needed.getLabel()), MavenRanges.inWords(needed.getRangeString()));
                    }
                }
            } catch (RuntimeException e) {
                LogManager.getLogger("Lich").warn("Can't tell what {} needs: {}", id, e.toString());
            }
        }

        /** From the mod's resource pack, or else the class path, as FML looks for it. */
        @Override
        BufferedImage picture() throws IOException {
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
