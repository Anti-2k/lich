package dev.lich.compat.v1_7_10;

import dev.lich.compat.shared.BrandingPatches;
import dev.lich.compat.shared.ModsScreenPatches;
import dev.lich.compat.shared.SoundLoaderRace;
import dev.lich.compat.shared.SplashPatch;
import dev.lich.compat.shared.crash.CrashReportPatch;
import dev.lich.transform.CompatTransformer;

/** Lich's fixes to Minecraft 1.7.10, by SRG class name. */
public final class Minecraft1710 {
    private Minecraft1710() {
    }

    /**
     * Patches for classes that FML (or, without {@code forge}, Lich's remapper) has already patched and deobfuscated
     * to SRG names, plus Lich's lines in the game's branding and crash
     * reports, and its mods screen.
     */
    public static CompatTransformer.Builder registerSrgPatches(CompatTransformer.Builder builder, boolean forge) {
        builder.patch(SoundLoaderRace.CLASS, new SoundLoaderRace());
        CrashReportPatch.register(builder);
        BrandingPatches.register(builder, "1.7.10", forge);
        SplashPatch.register(builder, "1.7.10", forge);
        return ModsScreenPatches.register(builder, forge);
    }
}
