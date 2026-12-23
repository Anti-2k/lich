package net.minecraftforge.common;

import net.minecraftforge.fml.common.ModContainer;

/** Compile-time stub of Forge 1.12.2's update check, for Lich's mods screen. */
public class ForgeVersion {
    public enum Status {
        OUTDATED, BETA_OUTDATED
    }

    public static class CheckResult {
        public final Status status = null;
        public final String url = null;
    }

    public static CheckResult getResult(ModContainer mod) {
        return null;
    }
}
