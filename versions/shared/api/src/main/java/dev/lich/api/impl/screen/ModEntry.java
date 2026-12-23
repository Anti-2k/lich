package dev.lich.api.impl.screen;

import dev.lich.loader.LichLoader;
import dev.lich.loader.LichMod;
import dev.lich.loader.ModDescriptor;
import net.minecraft.client.gui.GuiScreen;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * A mod in {@link ModsScreen}: a Lich mod, or a Forge mod ({@code ForgeMods}, one per Minecraft version). What only the
 * selected mod needs (its logo, whether it has a config screen) is asked for when it's selected, as FML's list does.
 */
class ModEntry {
    /** The loader a mod runs on, as its row's tag. */
    enum Kind {
        LICH("Lich", 0xFFB98CFF), FORGE("Forge", 0xFFE0A35C);

        final String label;
        final int color;

        Kind(String label, int color) {
            this.label = label;
            this.color = color;
        }
    }

    final Kind kind;
    final String id;
    final String name;
    final String version;
    final String description;
    /** The mod's web page, or empty. */
    final String url;
    /** More lines for the details, each {@code Label: value}. */
    final List<String> facts;

    ModEntry(Kind kind, String id, String name, String version, String description, String url, List<String> facts) {
        this.kind = kind;
        this.id = text(id);
        this.name = text(name).isEmpty() ? this.id : name;
        this.version = text(version);
        this.description = text(description);
        this.url = text(url);
        this.facts = facts;
    }

    /** Forge mods leave out what they don't know, or fill it in with null. */
    static String text(String value) {
        return value == null ? "" : value.trim();
    }

    /** Adds {@code label: value}, unless there is no value. */
    static void fact(List<String> facts, String label, String value) {
        if (!text(value).isEmpty()) {
            facts.add(label + ": " + text(value));
        }
    }

    /** The mod's logo, or {@code null}. */
    BufferedImage logo() throws IOException {
        return null;
    }

    boolean hasConfig() {
        return false;
    }

    /** The mod's config screen, which goes back to {@code parent}. */
    GuiScreen config(GuiScreen parent) throws ReflectiveOperationException {
        throw new UnsupportedOperationException(id + " has no config screen");
    }

    final boolean matches(String search) {
        String wanted = search.trim().toLowerCase(Locale.ROOT);
        return name.toLowerCase(Locale.ROOT).contains(wanted) || id.toLowerCase(Locale.ROOT).contains(wanted);
    }

    /** Every mod in the game: Lich mods first, then Forge's, each by name. */
    static List<ModEntry> all() {
        List<ModEntry> mods = new ArrayList<>();
        for (LichMod mod : LichLoader.mods()) {
            ModDescriptor descriptor = mod.descriptor();
            List<String> facts = new ArrayList<>();
            fact(facts, "Authors", String.join(", ", descriptor.authors()));
            fact(facts, "File", String.valueOf(mod.source().getFileName()));
            mods.add(new ModEntry(Kind.LICH, mod.id(), descriptor.name(), descriptor.version().toString(),
                    descriptor.description(), "", facts));
        }
        if (LichLoader.isForgePresent()) {
            mods.addAll(ForgeMods.list());
        }
        mods.sort(Comparator.comparing((ModEntry mod) -> mod.kind).thenComparing(mod -> mod.name, String.CASE_INSENSITIVE_ORDER));
        return mods;
    }
}
