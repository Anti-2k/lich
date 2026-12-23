package dev.lich.compat.shared;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which Forge builds get advice, and finding the build on the class path. */
class ForgeBuildsTest {
    @Test
    void onlyUntestedBuildsGetAdvice() {
        assertNull(ForgeBuilds.advice("1.12.2", "14.23.5.2860"));
        assertNull(ForgeBuilds.advice("1.8.9", null));
        assertNull(ForgeBuilds.advice(null, "11.15.1.1722"));
        String advice = ForgeBuilds.advice("1.8.9", "11.15.1.1722");
        assertTrue(advice.contains("11.15.1.1722") && advice.contains("11.15.1.2318 (recommended)"), advice);
    }

    @Test
    void readsTheBuildFromForgesJar() {
        String path = "C:\\libs\\lich-boot.jar;C:\\libs\\forge\\forge-1.7.10-10.13.4.1448-1.7.10-universal.jar;C:\\x.jar";
        assertEquals("10.13.4.1448", ForgeBuilds.onClassPath(path, "1.7.10"));
        assertNull(ForgeBuilds.onClassPath(path, "1.8.9"));
        assertEquals("14.23.5.2847", ForgeBuilds.onClassPath("/l/forge-1.12.2-14.23.5.2847-universal.jar:/l/a.jar", "1.12.2"));
        assertNull(ForgeBuilds.onClassPath("/l/minecraft.jar", "1.12.2"));
    }
}
