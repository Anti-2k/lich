package dev.lich.loader;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** How ranges read in the mods screen and in crash reports. */
class VersionRangeTest {
    @Test
    void rangesInWords() {
        assertEquals("0.5 or newer", VersionRange.parse(">=0.5").inWords());
        assertEquals("0.5 or newer, before 0.7", VersionRange.parse(">=0.5 <0.7").inWords());
        assertEquals("newer than 0.5, up to 0.7", VersionRange.parse(">0.5 <=0.7").inWords());
        assertEquals("0.5", VersionRange.parse("=0.5").inWords());
        assertEquals("0.5 or newer, before 0.7, or 0.8 or newer", VersionRange.parse(">=0.5 <0.7 || >=0.8").inWords());
        assertEquals("", VersionRange.parse("*").inWords());
    }
}
