package dev.lich.compat.shared;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Forge's version ranges ({@code [1.8,1.9)}, Maven's syntax) as a player reads them, like Lich's {@code VersionRange.inWords}. */
public final class MavenRanges {
    private static final Pattern RANGE = Pattern.compile("([\\[(])([^,\\])]*)(,?)([^\\])]*)([\\])])");

    private MavenRanges() {
    }

    /** {@code 1.8 or newer, before 1.9}; empty if any version will do. */
    public static String inWords(String range) {
        if (range == null || range.isBlank() || range.equals("any")) {
            return "";
        }
        List<String> words = new ArrayList<>();
        Matcher part = RANGE.matcher(range);
        while (part.find()) {
            String lowest = part.group(2).trim();
            String highest = part.group(4).trim();
            if (part.group(3).isEmpty() || lowest.equals(highest) && !lowest.isEmpty()) {
                words.add(lowest);
                continue;
            }
            List<String> bounds = new ArrayList<>();
            if (!lowest.isEmpty()) {
                bounds.add(part.group(1).equals("[") ? lowest + " or newer" : "newer than " + lowest);
            }
            if (!highest.isEmpty()) {
                bounds.add(part.group(5).equals("]") ? "up to " + highest : "before " + highest);
            }
            if (bounds.isEmpty()) {
                return "";
            }
            words.add(String.join(", ", bounds));
        }
        // A version without brackets.
        return words.isEmpty() ? range.trim() : String.join(", or ", words);
    }
}
