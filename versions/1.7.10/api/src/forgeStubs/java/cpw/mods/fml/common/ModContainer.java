package cpw.mods.fml.common;

import cpw.mods.fml.common.versioning.ArtifactVersion;
import cpw.mods.fml.common.versioning.VersionRange;

import java.io.File;
import java.util.Set;

/** Compile-time stub of FML 1.7.10's mod, for Lich's mods screen. */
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
