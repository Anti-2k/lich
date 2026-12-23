package dev.lich.compat.shared;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MavenRangesTest {
    @Test
    void forgesRangesInWords() {
        assertEquals("1.7.10", MavenRanges.inWords("[1.7.10]"));
        assertEquals("1.8 or newer, before 1.9", MavenRanges.inWords("[1.8,1.9)"));
        assertEquals("10.13.4 or newer", MavenRanges.inWords("[10.13.4,)"));
        assertEquals("newer than 1, up to 2, or 3 or newer", MavenRanges.inWords("(1,2],[3,)"));
        assertEquals("before 2", MavenRanges.inWords("(,2)"));
        assertEquals("1.0", MavenRanges.inWords("1.0"));
        assertEquals("", MavenRanges.inWords("any"));
        assertEquals("", MavenRanges.inWords("(,)"));
        assertEquals("", MavenRanges.inWords(null));
    }
}
