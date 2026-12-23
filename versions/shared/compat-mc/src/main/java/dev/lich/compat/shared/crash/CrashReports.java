package dev.lich.compat.shared.crash;

import dev.lich.compat.shared.Branding;
import dev.lich.compat.shared.ForgeBuilds;
import dev.lich.loader.LichLoader;
import dev.lich.loader.LichMod;
import dev.lich.loader.VersionRange;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Lich's parts of a crash report, called from the patched {@code CrashReport} ({@link CrashReportPatch}): the diagnosis
 * ({@link CrashDiagnosis}) between the stack trace and the report's details, and at the end what runs and which Lich mods
 * are installed. FML writes the Forge mods' table itself. Nothing in here may keep the game's own report from being
 * written.
 */
public final class CrashReports {
    /** What the game puts between the stack trace and the details. */
    private static final String DETAILS = "A detailed walkthrough of the error";

    /** FML's loading screen logs the computer's specs as a report of no crash at all, at every start. */
    private static final String SPECS = "Description: Loading screen debug info";

    private CrashReports() {
    }

    /** Finishes {@code text}, the whole of {@code report} so far. */
    public static void complete(Object report, Throwable cause, StringBuilder text) {
        int length = text.length();
        if (text.indexOf(SPECS) >= 0) {
            return;
        }
        try {
            ClassLoader game = report.getClass().getClassLoader();
            InstalledMods mods = InstalledMods.ofGame(game);
            String diagnosis = section("Lich Diagnosis", new CrashDiagnosis(cause, text.toString(), mods, MixinLookup.ofGame(game),
                    ForgeBuilds.advice(LichLoader.minecraftVersion(), forgeVersion(game))).lines());
            String details = section("Lich", details(game, mods));
            text.append("\n\n").append(details);
            int at = text.indexOf(DETAILS);
            text.insert(at < 0 ? length : at, (at < 0 ? "\n\n" : "") + diagnosis + "\n");
        } catch (Throwable e) {
            // Out of memory, or as broken as the game is: its own report still counts.
            text.append("\n\nLich couldn't add to this report: ").append(e);
        }
    }

    private static String section(String title, List<String> lines) {
        return "-- " + title + " --\n" + String.join("\n", lines) + "\n";
    }

    private static List<String> details(ClassLoader game, InstalledMods mods) {
        List<String> lines = new ArrayList<>();
        lines.add("Details:");
        lines.add("\tRunning: " + Branding.line(forgeVersion(game)));
        lines.add("\tHooks: " + (LichLoader.hooks().isEmpty() ? "none" : String.join(", ", LichLoader.hooks().stream().sorted().toList())));
        long forge = mods.all().stream().filter(mod -> mod.loader().equals("Forge")).count();
        if (LichLoader.isForgePresent()) {
            lines.add("\tForge Mods: " + forge + " besides Forge's own, listed under System Details");
        }
        lines.add("\tLich Mods: " + LichLoader.mods().size());
        if (!LichLoader.mods().isEmpty()) {
            List<List<String>> rows = new ArrayList<>();
            rows.add(List.of("Mod ID", "Version", "Name", "File", "Needs"));
            for (LichMod mod : LichLoader.mods()) {
                rows.add(List.of(mod.id(), mod.descriptor().version().toString(), mod.descriptor().name(),
                        String.valueOf(mod.source().getFileName()), needs(mod)));
            }
            lines.add("");
            table(rows).forEach(row -> lines.add("\t" + row));
        }
        return lines;
    }

    private static String needs(LichMod mod) {
        List<String> needs = new ArrayList<>();
        for (Map.Entry<String, VersionRange> dependency : mod.descriptor().depends().entrySet()) {
            needs.add(dependency.getKey() + " " + dependency.getValue());
        }
        if (mod.descriptor().forge().equals("required")) {
            needs.add("forge");
        }
        return needs.isEmpty() ? "-" : String.join(", ", needs);
    }

    /** Rows as FML's table on 1.12.2 draws them; the first is the header. */
    static List<String> table(List<List<String>> rows) {
        int[] widths = new int[rows.getFirst().size()];
        for (List<String> row : rows) {
            for (int i = 0; i < widths.length; i++) {
                widths[i] = Math.max(widths[i], row.get(i).length());
            }
        }
        List<String> lines = new ArrayList<>();
        for (List<String> row : rows) {
            StringBuilder line = new StringBuilder("|");
            for (int i = 0; i < widths.length; i++) {
                line.append(' ').append(row.get(i)).append(" ".repeat(widths[i] - row.get(i).length())).append(" |");
            }
            lines.add(line.toString());
            if (lines.size() == 1) {
                StringBuilder rule = new StringBuilder("|");
                for (int width : widths) {
                    rule.append(":").append("-".repeat(width + 1)).append("|");
                }
                lines.add(rule.toString());
            }
        }
        return lines;
    }

    private static String forgeVersion(ClassLoader game) {
        if (!LichLoader.isForgePresent()) {
            return null;
        }
        try {
            return (String) Class.forName("net.minecraftforge.common.ForgeVersion", true, game).getMethod("getVersion").invoke(null);
        } catch (ReflectiveOperationException | LinkageError e) {
            return null;
        }
    }
}
