package dev.lich.compat.shared;

import dev.lich.loader.LichLoader;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lich's lines in the game's branding. Called from the classes {@link BrandingPatches} changes. Under Forge, FML's
 * branding list gets {@code Lich 0.3.0 with Forge 11.15.1.2318 on Java 25} for its Forge version line, and
 * {@code Lich: 2 mods loaded, Forge: 5 mods loaded} for its mod count. In the vanilla profile the main menu draws the
 * version line, {@code Lich 0.3.0 on Java 25} and {@code 2 mods loaded}, top to bottom, and the F3 screen has the last
 * two, as Forge's has its list. Only text the player sees: the client brand sent to servers stays {@code vanilla} or
 * {@code fml,forge} (DOCS.md §6.2).
 */
public final class Branding {
    private static final String VERSION = version();
    private static final int JAVA = Runtime.version().feature();
    /** FML's own count: {@code 5 mods loaded, 5 mods active}. */
    private static final Pattern FML_COUNT = Pattern.compile("(\\d+) mods? loaded, \\d+ mods? active");
    /** FML's Forge version line, on 1.8.9 and 1.12.2, and on 1.7.10. */
    private static final List<String> FORGE_VERSION = List.of("Powered by Forge", "Minecraft Forge ");

    private Branding() {
    }

    /** {@code Lich 0.3.0 on Java 25}: the line without Forge. */
    public static String line() {
        return "Lich " + VERSION + " on Java " + JAVA;
    }

    /** {@code Lich 0.3.0 with Forge 11.15.1.2318 on Java 25}: the line when Forge runs. */
    public static String line(String forgeVersion) {
        if (forgeVersion == null || forgeVersion.isEmpty()) {
            return line();
        }
        return "Lich " + VERSION + " with Forge " + forgeVersion + " on Java " + JAVA;
    }

    /**
     * FML's finished branding list with Lich's lines: without FML's Forge version line, as Lich's says which Forge, and
     * with one count of the mods of both loaders for FML's own. Those two come last, so the menu draws them lowest.
     */
    public static List<String> withLich(List<String> lines, String forgeVersion) {
        List<String> branded = new ArrayList<>();
        String count = modCountLine();
        for (String line : lines) {
            Matcher fml = FML_COUNT.matcher(line);
            if (fml.matches()) {
                count = modCountLine(Integer.parseInt(fml.group(1)));
            } else if (FORGE_VERSION.stream().noneMatch(line::startsWith)) {
                branded.add(line);
            }
        }
        branded.add(line(forgeVersion));
        branded.add(count);
        return branded;
    }

    /** {@code 2 mods loaded}: the Lich mods, without Forge. */
    public static String modCountLine() {
        return loaded(LichLoader.mods().size());
    }

    /** {@code Lich: 2 mods loaded, Forge: 5 mods loaded}: the mods of both loaders. */
    public static String modCountLine(int forgeMods) {
        return "Lich: " + modCountLine() + ", Forge: " + loaded(forgeMods);
    }

    private static String loaded(int mods) {
        return mods + (mods == 1 ? " mod loaded" : " mods loaded");
    }

    /** The vanilla main menu's and 1.7.10's F3 screen's extra lines, top to bottom: 1 is Lich's line, 2 the mod count. */
    public static String menuLine(int index) {
        return index == 1 ? line() : modCountLine();
    }

    /** Adds those lines to the right column of 1.8.9's and 1.12.2's F3 screen, after an empty one, as Forge does. */
    public static void addDebugLines(List<String> right) {
        right.add("");
        right.add(line());
        right.add(modCountLine());
    }

    private static String version() {
        String version = Branding.class.getPackage().getImplementationVersion();
        return version == null ? "(dev)" : version;
    }
}
