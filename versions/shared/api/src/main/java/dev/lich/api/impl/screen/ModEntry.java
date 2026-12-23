package dev.lich.api.impl.screen;

import dev.lich.loader.LichLoader;
import dev.lich.loader.LichMod;
import dev.lich.loader.ModDescriptor;
import dev.lich.loader.VersionRange;
import net.minecraft.client.gui.GuiScreen;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * A mod in {@link ModsScreen}: a Lich mod, a Forge mod ({@code ForgeMods}, one per Minecraft version), or Lich itself. Its
 * picture and config screen are asked for when they're needed.
 */
abstract class ModEntry {
    /** The loader a mod runs on, as its badge, in the list's order. Lich itself comes first, with its mods' badge. */
    enum Kind {
        LOADER("Lich", 0xFFB98CFF), LICH("Lich", 0xFFB98CFF), FORGE("Forge", 0xFFE0A35C);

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
    /** Free text, in as many lines as its author likes. The list shows its first paragraph. */
    final String description;
    String authors = "";
    String license = "";
    /** The mod's web page, or empty. */
    String website = "";
    /** Where to report bugs, or empty. */
    String issues = "";
    /** Its jar's name, or empty. */
    String file = "";
    /** What the mod needs to run, each a line: {@code Lich 0.5 or newer}. */
    final List<String> requires = new ArrayList<>();
    final List<String> credits = new ArrayList<>();
    /** More lines for the details, each {@code Label: value}. */
    final List<String> facts = new ArrayList<>();

    ModEntry(Kind kind, String id, String name, String version, String description) {
        this.kind = kind;
        this.id = text(id);
        this.name = text(name).isEmpty() ? this.id : text(name);
        this.version = text(version);
        this.description = text(description).replace("\r", "").replace("\t", "    ");
    }

    /** Forge mods leave out what they don't know, or fill it in with null. */
    static String text(String value) {
        return value == null ? "" : value.trim();
    }

    /** Adds {@code label: value}, unless there is no value. */
    final void fact(String label, String value) {
        if (!text(value).isEmpty()) {
            facts.add(label + ": " + text(value));
        }
    }

    /** Adds what the mod needs, in {@code range} (in words; empty for any version). */
    final void requires(String what, String range) {
        requires.add(range.isEmpty() ? what : what + " " + range);
    }

    /** The mod's icon or logo, or {@code null}. */
    abstract BufferedImage picture() throws IOException;

    abstract boolean hasConfig();

    /** The mod's config screen, which goes back to {@code parent}. */
    abstract GuiScreen config(GuiScreen parent) throws ReflectiveOperationException;

    final boolean matches(String search) {
        String wanted = search.trim().toLowerCase(Locale.ROOT);
        return name.toLowerCase(Locale.ROOT).contains(wanted) || id.toLowerCase(Locale.ROOT).contains(wanted)
                || authors.toLowerCase(Locale.ROOT).contains(wanted);
    }

    /** {@code link} if a browser can open it, otherwise {@code null}. */
    static URI webPage(String link) {
        try {
            URI uri = URI.create(link);
            return "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()) ? uri : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** Lich, then every mod in the game: Lich mods first, then Forge's, each by name. */
    static List<ModEntry> all() {
        List<ModEntry> mods = new ArrayList<>();
        mods.add(new Loader());
        for (LichMod mod : LichLoader.mods()) {
            mods.add(new Lich(mod));
        }
        if (LichLoader.isForgePresent()) {
            mods.addAll(ForgeMods.list());
        }
        mods.sort(Comparator.comparing((ModEntry mod) -> mod.kind).thenComparing(mod -> mod.name, String.CASE_INSENSITIVE_ORDER));
        return mods;
    }

    /** Lich itself. Not a mod, so the counts leave it out. */
    private static final class Loader extends ModEntry {
        Loader() {
            super(Kind.LOADER, "lich", "Lich", LichLoader.lichVersion() == null ? "(dev)" : LichLoader.lichVersion().toString(),
                    describe(LichLoader.minecraftVersion(), Runtime.version().feature(), LichLoader.isForgePresent()));
            authors = "Anti-2k";
            license = "LGPL-3.0";
            website = "https://github.com/Anti-2k/lich";
            issues = website + "/issues";
        }

        private static String describe(String minecraft, int java, boolean forge) {
            return "A mod loader that runs Minecraft " + minecraft + " on Java " + java + ", with "
                    + (forge ? "Lich mods and Forge mods side by side." : "mods made for Lich.")
                    + "\n\nThis version of the game was made for Java 8. Lich fixes what newer Java versions broke while the game loads, "
                    + "and swaps its old window, graphics and sound library for LWJGL 3. No game or mod file is changed on disk."
                    + (forge ? "\n\nForge mods run on the real Forge and need no special version: Lich patches them the same way as they load." : "")
                    + "\n\nLich itself leaves gameplay alone. What's new in your game comes from the mods you add.";
        }

        @Override
        BufferedImage picture() throws IOException {
            try (InputStream in = ModEntry.class.getResourceAsStream("/assets/lich/logo.png")) {
                return in == null ? null : ImageIO.read(in);
            }
        }

        @Override
        boolean hasConfig() {
            return false;
        }

        @Override
        GuiScreen config(GuiScreen parent) {
            return null;
        }
    }

    /** A Lich mod, from its {@code lich.mod.json}. */
    private static final class Lich extends ModEntry {
        private final LichMod mod;

        Lich(LichMod mod) {
            super(Kind.LICH, mod.id(), mod.descriptor().name(), mod.descriptor().version().toString(), mod.descriptor().description());
            this.mod = mod;
            ModDescriptor descriptor = mod.descriptor();
            authors = String.join(", ", descriptor.authors());
            license = descriptor.about().license();
            website = descriptor.about().website();
            issues = descriptor.about().issues();
            file = String.valueOf(mod.source().getFileName());
            credits.addAll(descriptor.about().credits());

            requires("Minecraft", anyOf(descriptor.minecraft().stream().map(VersionRange::inWords).filter(range -> !range.isEmpty()).toList()));
            VersionRange lich = descriptor.depends().get("lich");
            requires("Lich", lich == null ? "" : lich.inWords());
            if (descriptor.forge().equals("required")) {
                requires("Forge", "");
            }
            for (Map.Entry<String, VersionRange> dependency : descriptor.depends().entrySet()) {
                String needed = dependency.getKey();
                if (!needed.equals("lich") && !needed.equals("minecraft")) {
                    requires(nameOf(needed), dependency.getValue().inWords());
                }
            }
        }

        private static String nameOf(String id) {
            return LichLoader.mods().stream().filter(mod -> mod.id().equals(id)).findFirst().map(mod -> mod.descriptor().name()).orElse(id);
        }

        /** {@code 1.7.10, 1.8.9 or 1.12.2}. */
        private static String anyOf(List<String> ranges) {
            int last = ranges.size() - 1;
            return last < 1 ? String.join("", ranges) : String.join(", ", ranges.subList(0, last)) + " or " + ranges.get(last);
        }

        @Override
        BufferedImage picture() throws IOException {
            String icon = mod.descriptor().about().icon();
            byte[] file = icon == null ? null : mod.read(icon);
            if (icon != null && file == null) {
                throw new IOException("no " + icon + " in " + mod.source().getFileName());
            }
            return file == null ? null : ImageIO.read(new ByteArrayInputStream(file));
        }

        @Override
        boolean hasConfig() {
            return mod.descriptor().config() != null;
        }

        @Override
        GuiScreen config(GuiScreen parent) throws ReflectiveOperationException {
            return Class.forName(mod.descriptor().config(), true, ModEntry.class.getClassLoader()).asSubclass(GuiScreen.class)
                    .getConstructor(GuiScreen.class).newInstance(parent);
        }
    }
}
