package dev.lich.compat.asm;

import java.util.List;

/**
 * Checks of Mixin forks that can't pass when Lich's own Mixin runs the launch (Lich mods are installed): there's
 * only one Mixin in a class loader, and it's Lich's, not the fork's. The compat pass redirects them here then.
 */
public final class MixinForkChecks {
    private MixinForkChecks() {
    }

    /**
     * UniMixins' {@code MixinSanityCheck.checkMixinContainer}: the problems found, here none. It compares the jar
     * {@code MixinTweaker} comes from with its own and stops its coremod when they differ.
     */
    public static List<String> checkMixinContainer() {
        return List.of();
    }
}
