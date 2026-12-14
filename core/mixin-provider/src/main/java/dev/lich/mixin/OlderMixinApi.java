package dev.lich.mixin;

import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.transformer.Config;

/**
 * API that Mixin 0.8 forks older than Lich's (Fabric's 0.8.7) had, for Forge mods built against such a fork
 * that run on Lich's Mixin when Lich mods are installed. The compat pass redirects their calls here
 * ({@code AsmCompat}). Each method does what the older Mixin did.
 */
public final class OlderMixinApi {
    private OlderMixinApi() {
    }

    /** Mixin 0.8.5's {@code Config.create(String)}: the config in the default environment. */
    @SuppressWarnings("deprecation") // what 0.8.5 called; 0.8.7's replacement only adds a config source
    public static Config create(String configFile) {
        return Config.create(configFile, MixinEnvironment.getDefaultEnvironment());
    }
}
