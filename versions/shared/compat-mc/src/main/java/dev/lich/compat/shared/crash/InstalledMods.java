package dev.lich.compat.shared.crash;

import dev.lich.loader.LichLoader;
import dev.lich.loader.LichMod;

import java.io.File;
import java.lang.reflect.Field;
import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/**
 * The installed Lich and Forge mods, and which of them a class comes from. A class is looked up as a file, never loaded:
 * the game is already crashing.
 */
final class InstalledMods {
    /** The game, FML and Forge, which FML lists as mods. */
    private static final Set<String> PLATFORM = Set.of("minecraft", "mcp", "fml", "forge");
    /** Never a mod's, wherever the file is: mods that replace such a class do it in place. */
    private static final List<String> PLATFORM_PACKAGES = List.of("java.", "net.minecraft.", "net.minecraftforge.", "cpw.mods.fml.");

    private final List<InstalledMod> mods;
    private final Function<String, URL> resources;
    private final Map<String, InstalledMod> owners = new HashMap<>();

    InstalledMods(List<InstalledMod> mods, Function<String, URL> resources) {
        this.mods = List.copyOf(mods);
        this.resources = resources;
    }

    /** The mods of this launch. {@code game} is the class loader of the game's classes. */
    static InstalledMods ofGame(ClassLoader game) {
        List<InstalledMod> mods = new ArrayList<>();
        for (LichMod mod : LichLoader.mods()) {
            mods.add(new InstalledMod("Lich", mod.id(), mod.descriptor().name(), mod.descriptor().version().toString(),
                    normal(mod.source()), List.of(), mod.descriptor().about().issues()));
        }
        if (LichLoader.isForgePresent()) {
            mods.addAll(forgeMods(game));
        }
        return new InstalledMods(mods, game::getResource);
    }

    /** By reflection: FML's package differs between versions, and this class can't link to the game's class loader. */
    private static List<InstalledMod> forgeMods(ClassLoader game) {
        List<InstalledMod> mods = new ArrayList<>();
        try {
            boolean oldest = "1.7.10".equals(LichLoader.minecraftVersion());
            Class<?> type = Class.forName(oldest ? "cpw.mods.fml.common.Loader" : "net.minecraftforge.fml.common.Loader", false, game);
            // Loader.instance() would make one, in a crash before FML does.
            Field instance = type.getDeclaredField("instance");
            instance.setAccessible(true);
            Object loader = instance.get(null);
            if (loader == null) {
                return mods;
            }
            for (Object mod : (List<?>) type.getMethod("getModList").invoke(loader)) {
                String id = text(call(mod, "getModId"));
                if (PLATFORM.contains(id.toLowerCase(java.util.Locale.ROOT))) {
                    continue;
                }
                File source = (File) call(mod, "getSource");
                Object metadata = call(mod, "getMetadata");
                Object url = metadata == null ? null : metadata.getClass().getField("url").get(metadata);
                List<String> packages = new ArrayList<>();
                if (call(mod, "getOwnedPackages") instanceof List<?> owned) {
                    owned.forEach(name -> packages.add(String.valueOf(name)));
                }
                String name = text(call(mod, "getName"));
                mods.add(new InstalledMod("Forge", id, name.isEmpty() ? id : name, text(call(mod, "getDisplayVersion")),
                        source == null ? null : normal(source.toPath()), packages, text(url)));
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // The mods read so far are still worth naming.
            return mods;
        }
        return mods;
    }

    private static Object call(Object mod, String method) {
        try {
            var found = mod.getClass().getMethod(method);
            found.setAccessible(true);
            return found.invoke(mod);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return null;
        }
    }

    private static String text(Object value) {
        return value == null ? "" : value.toString().trim();
    }

    private static Path normal(Path path) {
        return path.toAbsolutePath().normalize();
    }

    List<InstalledMod> all() {
        return mods;
    }

    /** The mod class {@code name} comes from, or {@code null}: the game's, a library's, or made while running. */
    InstalledMod ownerOf(String name) {
        if (PLATFORM_PACKAGES.stream().anyMatch(name::startsWith)) {
            return null;
        }
        return owners.computeIfAbsent(name, key -> ownerOfFile(key.replace('.', '/') + ".class", key));
    }

    /** The mod whose jar has the file {@code path}, or {@code null}. */
    InstalledMod ownerOfFile(String path) {
        return ownerOfFile(path, "");
    }

    private InstalledMod ownerOfFile(String path, String className) {
        Path source = source(resources.apply(path), path);
        if (source == null) {
            return null;
        }
        int dot = className.lastIndexOf('.');
        String inPackage = dot < 0 ? "" : className.substring(0, dot);
        InstalledMod owner = null;
        for (InstalledMod mod : mods) {
            // Several mods can share a jar; the one that has the package wins, otherwise the first.
            if (source.equals(mod.source()) && (owner == null || !owner.packages().contains(inPackage) && mod.packages().contains(inPackage))) {
                owner = mod;
            }
        }
        if (owner == null && source.getParent() != null && source.toString().endsWith(".jar") && inModsFolder(source)) {
            // A coremod without an FML mod, OptiFine for one.
            String file = source.getFileName().toString();
            return new InstalledMod("Forge", file, file, "", source, List.of(), "");
        }
        return owner;
    }

    private static boolean inModsFolder(Path jar) {
        for (Path folder = jar.getParent(); folder != null; folder = folder.getParent()) {
            if (folder.getFileName() != null && folder.getFileName().toString().equals("mods")) {
                return true;
            }
        }
        return false;
    }

    /** The jar or directory {@code url} (of the file {@code path}) is in. */
    private static Path source(URL url, String path) {
        if (url == null) {
            return null;
        }
        String location = url.toExternalForm();
        if (location.startsWith("jar:") && location.contains("!/")) {
            location = location.substring("jar:".length(), location.indexOf("!/"));
        } else if (location.endsWith("/" + path)) {
            location = location.substring(0, location.length() - path.length());
        }
        try {
            // Not every URL in a class path is encoded.
            return normal(Path.of(URI.create(location.replace(" ", "%20"))));
        } catch (RuntimeException e) {
            return null;
        }
    }
}
