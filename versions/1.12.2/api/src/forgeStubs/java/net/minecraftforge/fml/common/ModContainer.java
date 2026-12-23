package net.minecraftforge.fml.common;

import net.minecraftforge.fml.common.versioning.ArtifactVersion;
import net.minecraftforge.fml.common.versioning.VersionRange;

import java.io.File;
import java.util.Set;

/** Compile-time stub of FML 1.12.2's mod, for Lich's mods screen. */
public interface ModContainer {
    File getSource();

    VersionRange acceptableMinecraftVersionRange();

    Set<ArtifactVersion> getRequirements();

    String getModId();

    String getName();

    String getVersion();

    String getDisplayVersion();

    ModMetadata getMetadata();
}
