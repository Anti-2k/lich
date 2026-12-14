package dev.lich.mixin;

import dev.lich.launchwrapper.LichTransformers;
import net.minecraft.launchwrapper.IClassTransformer;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.service.mojang.MixinServiceLaunchWrapper;

import java.io.IOException;

/**
 * Mixin's LaunchWrapper service, with two changes for Lich:
 * <ul>
 *     <li>It caps the compatibility level at Java 8 because LaunchWrapper used to mean Java 8. Under Lich the
 *     game runs on Java 25 and Lich mods are Java 25 classes, so the cap only produced a warning per config;
 *     this service lifts it.</li>
 *     <li>The class bytes Mixin reads itself (mixin classes, whose code it copies into their targets) get
 *     Lich's first transformers too, as a class loaded through {@code LaunchClassLoader} does: Mixin only
 *     runs the transformers in {@code getTransformers()}, and Lich keeps its own out of that list. Without
 *     this, a Forge mod's mixin calling something the compat pass renames or redirects put the original
 *     call into the game's class.</li>
 * </ul>
 * Boot selects it with {@code -Dmixin.service}.
 */
public final class LichMixinService extends MixinServiceLaunchWrapper {
    @Override
    public MixinEnvironment.CompatibilityLevel getMaxCompatibilityLevel() {
        return null;
    }

    // Deprecated in Mixin 0.8.7 for its own callers, but still what its getClassNode reads bytes through.
    @Override
    @SuppressWarnings("deprecation")
    public byte[] getClassBytes(String name, String transformedName) throws IOException {
        return lichFirst(name, transformedName, super.getClassBytes(name, transformedName));
    }

    @Override
    @SuppressWarnings("deprecation")
    public byte[] getClassBytes(String name, boolean runTransformers) throws ClassNotFoundException, IOException {
        return lichFirst(name, name, super.getClassBytes(name, runTransformers));
    }

    private static byte[] lichFirst(String name, String transformedName, byte[] bytes) {
        for (IClassTransformer transformer : LichTransformers.first()) {
            if (bytes == null) {
                break;
            }
            bytes = transformer.transform(name, transformedName, bytes);
        }
        return bytes;
    }
}
