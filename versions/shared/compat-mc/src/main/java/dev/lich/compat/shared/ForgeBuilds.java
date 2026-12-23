package dev.lich.compat.shared;

import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The Forge builds Lich is tested with (DOCS.md §0). Others run too: Lich only names the recommended one when the game
 * crashes or doesn't start on them. The installer has the same list ({@code PrismInstance}; a test compares them).
 */
public final class ForgeBuilds {
    /** Per Minecraft version, the recommended build first. */
    static final Map<String, List<String>> TESTED = Map.of(
            "1.7.10", List.of("10.13.4.1614"),
            "1.8.9", List.of("11.15.1.2318"),
            "1.12.2", List.of("14.23.5.2859", "14.23.5.2860", "14.23.5.2864"));
    /** Forge's jar, in every launcher's libraries: {@code forge-1.8.9-11.15.1.2318-1.8.9-universal.jar}. */
    private static final Pattern JAR = Pattern.compile("[/\\\\]forge-([\\d.]+)-(\\d+\\.\\d+\\.\\d+\\.\\d+)[^/\\\\]*\\.jar");

    private ForgeBuilds() {
    }

    public static Map<String, List<String>> tested() {
        return TESTED;
    }

    /** What to do about Forge {@code build} after a crash, or {@code null} if Lich is tested with it or it isn't known. */
    public static String advice(String minecraft, String build) {
        List<String> tested = minecraft == null ? null : TESTED.get(minecraft);
        if (tested == null || build == null || build.isEmpty() || tested.contains(build)) {
            return null;
        }
        return "switch Forge " + build + ", which Lich isn't tested with, to " + tested.getFirst()
                + " (recommended) or a build closer to it";
    }

    /** The Forge build for {@code minecraft} on {@code classPath}, or {@code null}: known before any Forge class loads. */
    public static String onClassPath(String classPath, String minecraft) {
        Matcher jar = JAR.matcher(classPath);
        while (jar.find()) {
            if (jar.group(1).equals(minecraft)) {
                return jar.group(2);
            }
        }
        return null;
    }
}
