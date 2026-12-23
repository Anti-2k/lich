package dev.lich.compat.shared.crash;

import java.nio.file.Path;
import java.util.List;

/**
 * A mod of either loader, as crash reports name it.
 *
 * @param loader   {@code Lich} or {@code Forge}
 * @param source   its jar or directory, or {@code null} if the loader doesn't know
 * @param packages the packages it says are its own (Forge), to tell mods in one jar apart
 * @param issues   where to report bugs, or empty
 */
record InstalledMod(String loader, String id, String name, String version, Path source, List<String> packages, String issues) {
    String file() {
        return source == null || source.getFileName() == null ? "" : source.getFileName().toString();
    }

    /** {@code Example Mod 1.0 (Lich mod, example-1.0.jar)}. */
    @Override
    public String toString() {
        return name + (version.isEmpty() ? "" : " " + version) + " (" + loader + " mod"
                + (file().isEmpty() || file().equals(name) ? "" : ", " + file()) + ")";
    }
}
