package dev.lich.compat.v1_8_9;

import dev.lich.compat.shared.BrandingPatches;
import dev.lich.compat.shared.ModsScreenPatches;
import dev.lich.compat.shared.ShutdownRace;
import dev.lich.compat.shared.SoundLoaderRace;
import dev.lich.compat.shared.SplashPatch;
import dev.lich.compat.shared.crash.CrashReportPatch;
import dev.lich.transform.CompatTransformer;

/** Lich's fixes to Minecraft 1.8.9, by SRG class name. */
public final class Minecraft189 {
    private Minecraft189() {
    }

    /**
     * Patches for classes that FML (or, without {@code forge}, Lich's remapper) has already patched and deobfuscated
     * to SRG names, plus Lich's lines in the game's branding and crash
     * reports, and its mods screen.
     */
    public static CompatTransformer.Builder registerSrgPatches(CompatTransformer.Builder builder, boolean forge) {
        builder.patch(SoundLoaderRace.CLASS, new SoundLoaderRace())
                .patch(ShutdownRace.CLASS, new ShutdownRace());
        CrashReportPatch.register(builder);
        BrandingPatches.register(builder, "1.8.9", forge);
        SplashPatch.register(builder, "1.8.9", forge);
        return ModsScreenPatches.register(builder, forge);
    }
}
