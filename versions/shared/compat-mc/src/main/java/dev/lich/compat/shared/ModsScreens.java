package dev.lich.compat.shared;

import org.apache.logging.log4j.LogManager;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * Called from the patched {@code Minecraft} under Forge ({@link ModsScreenPatches}): shows Lich's mods screen, which lists
 * Lich and Forge mods alike, where FML's would open. {@code -Dlich.modsScreen=forge} keeps FML's.
 */
public final class ModsScreens {
    private static final String SCREEN = "dev.lich.api.impl.screen.ModsScreen";
    private static final boolean KEEP_FORGES = "forge".equals(System.getProperty("lich.modsScreen"));
    /**
     * FML's screens, with the field each keeps the screen it goes back to in. 1.7.10's Mod Options, the pause menu's
     * button, never got past a placeholder; on later versions that button opens the mod list. Mods' subclasses of
     * them are their own screens and stay.
     */
    private static final Map<String, String> FMLS = Map.of(
            "cpw.mods.fml.client.GuiModList", "mainMenu",
            "cpw.mods.fml.client.GuiIngameModOptions", "parentScreen",
            "net.minecraftforge.fml.client.GuiModList", "mainMenu");

    private ModsScreens() {
    }

    /** Lich's mods screen if {@code screen} is one of FML's, otherwise {@code screen}. */
    public static Object replace(Object screen) {
        String parentField = screen == null || KEEP_FORGES ? null : FMLS.get(screen.getClass().getName());
        if (parentField == null) {
            return screen;
        }
        try {
            Field parent = screen.getClass().getDeclaredField(parentField);
            parent.setAccessible(true);
            // The API, and so the screen, is in LaunchClassLoader with the game; this class isn't.
            Class<?> type = Class.forName(SCREEN, true, screen.getClass().getClassLoader());
            return type.getConstructor(parent.getType()).newInstance(parent.get(screen));
        } catch (ReflectiveOperationException | LinkageError e) {
            LogManager.getLogger("Lich").error("Can't open Lich's mods screen, showing Forge's", e);
            return screen;
        }
    }
}
