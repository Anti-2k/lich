package dev.lich.compat.shared.crash;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a crash for the player: which Lich or Forge mods its stack trace leads to, what kind of error it is and what to
 * try. It weighs, from strong to weak: a mod the error itself names (a Mixin that didn't apply), a mod whose code or
 * Mixin was running, the mod of the entity or block being ticked, and Mixins on the game classes where it happened.
 * It only says what it has a reason for: running out of memory, say, blames no one.
 */
final class CrashDiagnosis {
    /** Dotted names with a package: {@code dev.example.Foo}. */
    private static final Pattern CLASS_NAME = Pattern.compile("[a-zA-Z_$][\\w$]*(?:[./][\\w$]+)+");
    private static final Pattern MIXIN = Pattern.compile("([\\w.\\-]+\\.json):([\\w.$]+)");
    /** Lines of the report that name what the game was working on, with its class. */
    private static final Pattern SUBJECT = Pattern.compile("(?m)^\\s*(Entity Type|Name|Block type|Actual block type|Screen name): (.+)$");
    private static final String LICH_HOOKS = "lich.hooks.mixins.json";
    /** Game classes from the top of the stack trace whose Mixins are worth naming. */
    private static final int NEAR = 6;
    private static final int MOST_LISTED = 6;

    /** What kind of error it is. {@code named} are mods the error itself points at. */
    private record Finding(String problem, String advice, List<InstalledMod> named, boolean blamesMods) {
        static Finding of(String problem, String advice) {
            return new Finding(problem, advice, List.of(), true);
        }
    }

    private final Throwable cause;
    private final String report;
    private final InstalledMods mods;
    private final MixinLookup mixins;
    /** What to do about a Forge build Lich isn't tested with, or {@code null}. */
    private final String forgeAdvice;
    /** The mods with their code in the stack trace, and the line that shows it, most suspicious first. */
    private final Map<InstalledMod, String> running = new LinkedHashMap<>();
    /** Mods that only changed a class where it happened, and how. */
    private final Map<InstalledMod, String> nearby = new LinkedHashMap<>();

    CrashDiagnosis(Throwable cause, String report, InstalledMods mods, MixinLookup mixins, String forgeAdvice) {
        this.cause = cause;
        this.report = report;
        this.mods = mods;
        this.mixins = mixins;
        this.forgeAdvice = forgeAdvice;
    }

    /** The diagnosis, line by line. */
    List<String> lines() {
        List<Throwable> chain = chain(cause);
        Throwable root = chain.getFirst();
        if (!(root instanceof StackOverflowError)) {
            chain.forEach(this::readTrace);
        } else {
            readLoop(root);
        }
        readNearby(root);
        Finding finding = finding(chain);
        Map<InstalledMod, String> subjects = subjects();

        List<String> lines = new ArrayList<>();
        lines.add("Problem: " + finding.problem());

        Map<InstalledMod, String> suspects = new LinkedHashMap<>();
        if (finding.blamesMods()) {
            finding.named().forEach(mod -> suspects.put(mod, "the error names it"));
            running.forEach(suspects::putIfAbsent);
            subjects.forEach(suspects::putIfAbsent);
        }
        InstalledMod first = null;
        if (!suspects.isEmpty()) {
            first = suspects.keySet().iterator().next();
            lines.add("Likely cause: " + first);
            lines.add("    " + suspects.remove(first));
        } else if (finding.blamesMods()) {
            lines.add("Likely cause: unknown, no mod's code is in the stack trace");
        }
        list(lines, "Also involved:", suspects);
        if (finding.blamesMods()) {
            nearby.keySet().removeAll(suspects.keySet());
            nearby.remove(first);
            list(lines, first == null ? "Mods that change the game classes where it happened:" : "Also change the game classes where it happened:", nearby);
        }

        // With no mod to suspect, the Forge build is the better lead.
        boolean forgeFirst = forgeAdvice != null && finding.blamesMods() && first == null;
        lines.add("What to try: " + (forgeFirst ? forgeAdvice + "." : finding.advice()));
        if (forgeFirst) {
            lines.add("    If that doesn't help: " + finding.advice());
        }
        if (first != null) {
            lines.add("    If it keeps happening, take " + first.name() + " out and see if the game runs, then send this report to its author"
                    + (first.issues().isEmpty() ? "." : ": " + first.issues()));
            if (forgeAdvice != null) {
                lines.add("    Or " + forgeAdvice + ".");
            }
        }
        lines.add("This is a lead from the stack trace, not proof.");
        return lines;
    }

    private static void list(List<String> lines, String title, Map<InstalledMod, String> found) {
        if (found.isEmpty()) {
            return;
        }
        lines.add(title);
        int listed = 0;
        for (Map.Entry<InstalledMod, String> entry : found.entrySet()) {
            if (listed++ == MOST_LISTED) {
                lines.add("    - and " + (found.size() - MOST_LISTED) + " more");
                return;
            }
            lines.add("    - " + entry.getKey() + ": " + entry.getValue());
        }
    }

    // ---- The stack trace

    /** The error and its causes, the first one to happen first. */
    private static List<Throwable> chain(Throwable cause) {
        List<Throwable> chain = new ArrayList<>();
        Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (Throwable next = cause; next != null && seen.add(next); next = next.getCause()) {
            chain.addFirst(next);
        }
        if (chain.isEmpty()) {
            chain.add(new Throwable());
        }
        return chain;
    }

    private void readTrace(Throwable error) {
        for (StackTraceElement frame : error.getStackTrace()) {
            readFrame(frame, null);
        }
    }

    /** In a loop, every frame of it is as guilty: the mod with most of them comes first. */
    private void readLoop(Throwable error) {
        Map<InstalledMod, Integer> counts = new HashMap<>();
        for (StackTraceElement frame : error.getStackTrace()) {
            readFrame(frame, counts);
        }
        Map<InstalledMod, String> found = new LinkedHashMap<>(running);
        running.clear();
        found.entrySet().stream().sorted((a, b) -> counts.get(b.getKey()) - counts.get(a.getKey()))
                .forEach(entry -> running.put(entry.getKey(), entry.getValue()));
    }

    private void readFrame(StackTraceElement frame, Map<InstalledMod, Integer> counts) {
        String name = className(frame);
        InstalledMod mod = mods.ownerOf(name);
        String reason = "its code was running: " + shortFrame(frame);
        if (mod == null && name.startsWith("net.minecraft.")) {
            String mixin = mixins.mergedFrom(name, frame.getMethodName());
            mod = mixin == null ? null : mods.ownerOf(mixin);
            reason = "its Mixin " + mixin + " was running, in " + shortFrame(frame);
        }
        if (mod != null) {
            running.putIfAbsent(mod, reason);
            if (counts != null) {
                counts.merge(mod, 1, Integer::sum);
            }
        }
    }

    /** Without what the JVM adds for lambdas ({@code Foo$$Lambda/0x...}). */
    private static String className(StackTraceElement frame) {
        String name = frame.getClassName();
        int generated = name.indexOf("$$Lambda");
        int slash = name.indexOf('/');
        int end = generated >= 0 ? generated : slash;
        return end < 0 ? name : name.substring(0, end);
    }

    private static String shortFrame(StackTraceElement frame) {
        return frame.getClassName() + "." + frame.getMethodName()
                + (frame.getLineNumber() > 0 ? " (line " + frame.getLineNumber() + ")" : "");
    }

    /** The mods with Mixins on the first game classes of the trace. Lich's own hooks aren't a mod's. */
    private void readNearby(Throwable root) {
        Set<String> classes = new LinkedHashSet<>();
        for (StackTraceElement frame : root.getStackTrace()) {
            if (className(frame).startsWith("net.minecraft.") && classes.size() < NEAR) {
                classes.add(className(frame));
            }
        }
        classes.forEach(this::addNearby);
    }

    private void addNearby(String gameClass) {
        for (MixinLookup.Applied applied : mixins.on(gameClass)) {
            InstalledMod mod = applied.config().equals(LICH_HOOKS) ? null : mods.ownerOf(applied.mixin());
            if (mod != null) {
                nearby.putIfAbsent(mod, "its Mixin " + applied.simpleName() + " changes " + gameClass);
            }
        }
    }

    /** The mods of the entity, block or screen the report says the game was working on. */
    private Map<InstalledMod, String> subjects() {
        Map<InstalledMod, String> subjects = new LinkedHashMap<>();
        Matcher line = SUBJECT.matcher(report);
        while (line.find()) {
            Matcher name = CLASS_NAME.matcher(line.group(2));
            while (name.find()) {
                InstalledMod mod = mods.ownerOf(name.group());
                if (mod != null) {
                    subjects.putIfAbsent(mod, "the game was working on its " + name.group());
                }
            }
        }
        return subjects;
    }

    // ---- The kind of error

    private Finding finding(List<Throwable> chain) {
        if (report.contains("Description: Manually triggered debug crash")) {
            return new Finding("none, this crash was made on purpose with F3 + C", "nothing, the game and the mods are fine.", List.of(), false);
        }
        // An error inside Mixin explains the missing class it leads to, so it goes before the root cause.
        for (Throwable error : chain) {
            Finding mixin = mixinFinding(error);
            if (mixin != null) {
                return mixin;
            }
        }
        for (Throwable error : chain) {
            Finding known = knownFinding(error, message(error));
            if (known != null) {
                return known;
            }
        }
        Throwable root = chain.getFirst();
        return Finding.of(describe(root), running.isEmpty()
                ? "take out the mods added or updated last, one at a time, until the game runs."
                : "update the mod named above; the bug may be fixed already.");
    }

    private Finding mixinFinding(Throwable error) {
        String message = message(error);
        if (!error.getClass().getName().startsWith("org.spongepowered.asm.")) {
            return null;
        }
        Matcher mixin = MIXIN.matcher(message);
        if (!mixin.find()) {
            return null;
        }
        InstalledMod mod = mods.ownerOfFile(mixin.group(1));
        Matcher target = CLASS_NAME.matcher(message);
        while (target.find()) {
            String name = target.group().replace('/', '.');
            if (name.startsWith("net.minecraft.")) {
                addNearby(name);
            }
        }
        return new Finding("the Mixin " + mixin.group(2) + " (" + mixin.group(1) + ") couldn't be applied to the game",
                "check that this mod is for this Minecraft version, and whether it conflicts with another mod that changes the same class.",
                mod == null ? List.of() : List.of(mod), true);
    }

    private Finding knownFinding(Throwable error, String message) {
        return switch (error) {
            case OutOfMemoryError ignored -> outOfMemory(message);
            case StackOverflowError ignored -> Finding.of("code kept calling itself until the stack was full (StackOverflowError)",
                    "update the mods named above; two mods that change the same thing can also get into such a loop.");
            case UnsupportedClassVersionError ignored -> Finding.of("a mod was built for a newer Java than this one: " + message,
                    "use the mod's version for this Minecraft.");
            case UnsatisfiedLinkError ignored -> Finding.of("a native library didn't load: " + message,
                    "reinstall the instance's libraries, and check that no antivirus blocks them.");
            case NoClassDefFoundError ignored -> missingClass(message);
            case ClassNotFoundException ignored -> missingClass(message);
            case IllegalAccessError ignored when message.contains("module java.") -> java25(message);
            case IncompatibleClassChangeError ignored -> missingMember(message);
            case java.lang.reflect.InaccessibleObjectException ignored -> java25(message);
            case ClassCastException ignored when message.contains("jdk.internal.") || message.contains("java.net.URLClassLoader") -> java25(message);
            default -> {
                String all = message.toLowerCase(java.util.Locale.ROOT);
                if (all.contains("pixel format not accelerated") || all.contains("wgl: the driver")) {
                    yield new Finding("the graphics driver doesn't offer the OpenGL the game needs: " + message,
                            "install the graphics card's driver from its maker.", List.of(), false);
                }
                if (all.contains("already occupied") || all.contains("id conflict") || all.contains("already registered")) {
                    yield Finding.of("two mods want the same ID: " + message, "change one of the two IDs in the mods' config files.");
                }
                yield null;
            }
        };
    }

    private static Finding outOfMemory(String message) {
        if (message.contains("native thread")) {
            return new Finding("the system couldn't start another thread", "close other programs and restart the game.", List.of(), false);
        }
        if (message.contains("Direct buffer") || message.contains("Metaspace")) {
            return new Finding("the game ran out of memory outside its heap (" + message + ")",
                    "restart the game; with many mods, a smaller maximum memory leaves more for this kind.", List.of(), false);
        }
        long most = Runtime.getRuntime().maxMemory() / (1024 * 1024);
        return new Finding("the game ran out of memory: all " + most + " MB it may use are full",
                "raise the instance's maximum memory in the launcher. If it fills up again however much it gets, a mod leaks memory.",
                List.of(), false);
    }

    private Finding missingClass(String message) {
        String failed = "Could not initialize class ";
        if (message.contains(failed)) {
            String name = message.substring(message.indexOf(failed) + failed.length()).trim();
            return new Finding("the class " + name + " failed to start earlier on",
                    "look for the first error about " + name + " in the log: that one says why.", owner(name), true);
        }
        Matcher found = CLASS_NAME.matcher(message);
        String name = found.find() ? found.group().replace('/', '.') : message;
        if (name.startsWith("java.") || name.startsWith("javax.") || name.startsWith("sun.") || name.startsWith("com.sun.") || name.startsWith("jdk.")) {
            return java25("no " + name);
        }
        if (name.startsWith("net.minecraftforge.") || name.startsWith("cpw.mods.fml.")) {
            return Finding.of("a mod needs the Forge class " + name + ", which isn't there",
                    "check that the mod is for this Minecraft version, and that Forge is installed.");
        }
        if (name.startsWith("net.minecraft.")) {
            return Finding.of("a mod looks for the game class " + name + ", which this Minecraft doesn't have",
                    "use the mod's version for this Minecraft.");
        }
        return Finding.of("the class " + name + " is missing", "a mod or library that the mod named above needs isn't installed, or in another"
                + " version: read which ones it asks for on its page.");
    }

    /** A method or field that isn't there: one side was built against another version of the other. */
    private Finding missingMember(String message) {
        Matcher names = CLASS_NAME.matcher(message);
        while (names.find()) {
            String name = names.group().replace('/', '.');
            int member = name.lastIndexOf('.');
            for (String candidate : List.of(name, name.substring(0, member))) {
                if (candidate.startsWith("java.") || candidate.startsWith("sun.")) {
                    continue;
                }
                InstalledMod target = mods.ownerOf(candidate);
                if (target != null) {
                    return Finding.of("a mod was built for another version of " + target.name() + ": " + message,
                            "update both, or use the version of " + target.name() + " the other mod asks for.");
                }
            }
        }
        if (message.contains("net.minecraft.") || message.contains("net/minecraft/")) {
            return Finding.of("a mod uses a part of the game that this version doesn't have: " + message,
                    "use the mod's version for this Minecraft; another mod may also have changed that class.");
        }
        return Finding.of("two parts don't fit together: " + message, "update the mod named above and the mods it needs.");
    }

    private static Finding java25(String message) {
        return Finding.of("a mod relies on something Java 8 had and Java " + Runtime.version().feature() + " doesn't: " + message,
                "report it to Lich, which is there to make such mods run.");
    }

    private List<InstalledMod> owner(String className) {
        InstalledMod mod = mods.ownerOf(className);
        return mod == null ? List.of() : List.of(mod);
    }

    private static String message(Throwable error) {
        String message = error.getMessage();
        return message == null ? "" : message.lines().findFirst().orElse("").trim();
    }

    private static String describe(Throwable error) {
        String message = message(error);
        return error.getClass().getName() + (message.isEmpty() ? "" : ": " + message);
    }
}
