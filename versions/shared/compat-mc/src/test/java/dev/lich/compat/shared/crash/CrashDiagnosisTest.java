package dev.lich.compat.shared.crash;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import java.net.URI;
import java.net.URL;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which mod a crash leads to, and what it says for the usual errors. */
class CrashDiagnosisTest {
    private static final Path MODS = Path.of("run dir", "mods").toAbsolutePath().normalize();
    private static final InstalledMod LICH = new InstalledMod("Lich", "example", "Example Mod", "1.0", MODS.resolve("example.jar"),
            List.of(), "https://example.dev/issues");
    private static final InstalledMod FORGE = new InstalledMod("Forge", "machines", "Machines", "2.0", MODS.resolve("machines.jar"),
            List.of("dev.machines"), "");
    private static final InstalledMod FORGE_API = new InstalledMod("Forge", "machinesapi", "Machines API", "2.0",
            MODS.resolve("machines.jar"), List.of("dev.machines.api"), "");

    private final Map<String, String> files = new HashMap<>(Map.of(
            "dev/example/Hud.class", "example.jar", "dev/example/mixin/EntityMixin.class", "example.jar",
            "mixins.example.json", "example.jar", "dev/machines/Press.class", "machines.jar",
            "dev/machines/api/Power.class", "machines.jar", "optifine/Patcher.class", "OptiFine.jar"));

    private final InstalledMods mods = new InstalledMods(List.of(LICH, FORGE, FORGE_API), this::resource);

    private final MixinLookup mixins = new MixinLookup() {
        @Override
        public List<Applied> on(String className) {
            return className.equals("net.minecraft.entity.Entity")
                    ? List.of(new Applied("lich.hooks.mixins.json", "dev.lich.api.impl.HookMixin"),
                            new Applied("mixins.example.json", "dev.example.mixin.EntityMixin")) : List.of();
        }

        @Override
        public String mergedFrom(String className, String method) {
            return method.startsWith("handler$") ? "dev.example.mixin.EntityMixin" : null;
        }
    };

    /** As class loaders give them: a jar's URL, the space in the folder's name encoded or not. */
    private URL resource(String path) {
        String jar = files.get(path);
        try {
            return jar == null ? null : URI.create("jar:" + MODS.resolve(jar).toUri() + "!/" + path).toURL();
        } catch (java.net.MalformedURLException e) {
            throw new AssertionError(e);
        }
    }

    private String forgeAdvice;

    private String diagnose(Throwable error, String report, String... frames) {
        StackTraceElement[] trace = new StackTraceElement[frames.length];
        for (int i = 0; i < frames.length; i++) {
            int dot = frames[i].lastIndexOf('.');
            trace[i] = new StackTraceElement(frames[i].substring(0, dot), frames[i].substring(dot + 1), "X.java", 7);
        }
        error.setStackTrace(trace);
        return String.join("\n", new CrashDiagnosis(error, report, mods, mixins, forgeAdvice).lines());
    }

    @Test
    void theFirstModInTheTraceIsTheLikelyOne() {
        String text = diagnose(new NullPointerException("x is null"), "", "net.minecraft.client.Minecraft.run",
                "dev.example.Hud.draw", "dev.machines.Press.tick");
        assertTrue(text.contains("Likely cause: Example Mod 1.0 (Lich mod, example.jar)\n    its code was running: dev.example.Hud.draw (line 7)"), text);
        assertTrue(text.contains("Also involved:\n    - Machines 2.0 (Forge mod, machines.jar)"), text);
        assertTrue(text.contains("https://example.dev/issues"), text);
    }

    @Test
    void modsInOneJarAreToldApartByPackage() {
        assertEquals(FORGE_API, mods.ownerOf("dev.machines.api.Power"));
        assertEquals(FORGE, mods.ownerOf("dev.machines.Press"));
        assertEquals("OptiFine.jar (Forge mod)", String.valueOf(mods.ownerOf("optifine.Patcher")));
    }

    @Test
    void aMixinsMergedMethodIsTheModsCode() {
        String text = diagnose(new IllegalStateException(), "", "net.minecraft.entity.Entity.handler$zza000$tick");
        assertTrue(text.contains("Likely cause: Example Mod"), text);
        assertTrue(text.contains("its Mixin dev.example.mixin.EntityMixin was running"), text);
    }

    @Test
    void mixinsNearbyAreOnlyAHint() {
        String text = diagnose(new IllegalStateException(), "", "net.minecraft.entity.Entity.onUpdate");
        assertTrue(text.contains("Likely cause: unknown"), text);
        assertTrue(text.contains("- Example Mod 1.0 (Lich mod, example.jar): its Mixin EntityMixin changes net.minecraft.entity.Entity"), text);
        assertFalse(text.contains("HookMixin"), text);
    }

    @Test
    void theTickedBlockNamesItsMod() {
        String text = diagnose(new NullPointerException(), "\tName: press // dev.machines.Press\n", "net.minecraft.world.World.tick");
        assertTrue(text.contains("Likely cause: Machines 2.0"), text);
        assertTrue(text.contains("the game was working on its dev.machines.Press"), text);
    }

    @Test
    void noOneIsBlamedForMemoryOrAPurposelyMadeCrash() {
        String memory = diagnose(new OutOfMemoryError("Java heap space"), "", "dev.example.Hud.draw");
        assertTrue(memory.contains("ran out of memory"), memory);
        assertFalse(memory.contains("Example Mod"), memory);
        String debug = diagnose(new Throwable(), "Description: Manually triggered debug crash\n", "dev.example.Hud.draw");
        assertTrue(debug.contains("on purpose"), debug);
        assertFalse(debug.contains("Example Mod"), debug);
    }

    @Test
    void theModWithMostOfALoopComesFirst() {
        String text = diagnose(new StackOverflowError(), "", "dev.example.Hud.draw", "dev.machines.Press.a", "dev.machines.Press.b");
        assertTrue(text.contains("Likely cause: Machines"), text);
    }

    @Test
    void missingPartsSayWhatIsMissing() {
        assertTrue(diagnose(new NoClassDefFoundError("dev/other/Thing"), "", "dev.example.Hud.draw").contains("the class dev.other.Thing is missing"));
        assertTrue(diagnose(new NoClassDefFoundError("sun/misc/Cleaner"), "", "dev.example.Hud.draw").contains("report it to Lich"));
        assertTrue(diagnose(new NoClassDefFoundError("net/minecraftforge/common/MinecraftForge"), "", "dev.example.Hud.draw").contains("Forge is installed"));
        String member = diagnose(new NoSuchMethodError("'void dev.machines.api.Power.use(int)'"), "", "dev.example.Hud.draw");
        assertTrue(member.contains("built for another version of Machines API"), member);
        assertTrue(member.contains("Likely cause: Example Mod"), member);
    }

    @Test
    void theWholeErrorCountsNotOnlyItsCause() {
        NullPointerException inner = new NullPointerException();
        inner.setStackTrace(new StackTraceElement[] {new StackTraceElement("java.util.Objects", "requireNonNull", null, -1)});
        String text = diagnose(new IllegalStateException("outer", inner), "", "dev.example.Hud.draw");
        assertTrue(text.contains("Problem: java.lang.NullPointerException"), text);
        assertTrue(text.contains("Likely cause: Example Mod"), text);
    }

    @Test
    void theReportGetsBothSections() throws Exception {
        StringBuilder text = new StringBuilder("---- Minecraft Crash Report ----\n\ntrace\n\nA detailed walkthrough of the error, its code path\n\ndetails");
        CrashReports.complete(this, new IllegalStateException("x"), text);
        String report = text.toString();
        assertTrue(report.indexOf("-- Lich Diagnosis --") < report.indexOf("A detailed walkthrough"), report);
        assertTrue(report.indexOf("details\n\n-- Lich --\nDetails:\n\tRunning: Lich ") > 0, report);
        assertTrue(report.contains("Lich Mods: 0"), report);
    }

    @Test
    void anUntestedForgeBuildIsTheFirstLeadOnlyWithoutASuspect() {
        forgeAdvice = "switch Forge";
        String unknown = diagnose(new IllegalStateException(), "", "net.minecraft.world.World.tick");
        assertTrue(unknown.contains("What to try: switch Forge.\n    If that doesn't help: take out"), unknown);
        String mod = diagnose(new IllegalStateException(), "", "dev.example.Hud.draw");
        assertTrue(mod.contains("What to try: update the mod") && mod.contains("    Or switch Forge."), mod);
        assertFalse(diagnose(new OutOfMemoryError("Java heap space"), "", "dev.example.Hud.draw").contains("switch Forge"));
    }

    @Test
    void tablesLineUp() {
        assertEquals(List.of("| ID  | Name |", "|:----|:-----|", "| abc | d    |"),
                CrashReports.table(List.of(List.of("ID", "Name"), List.of("abc", "d"))));
    }

    @Test
    void thePatchFinishesTheReport() throws Exception {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, "test/CrashReport", null, "java/lang/Object", null);
        writer.visitField(Opcodes.ACC_PUBLIC, "field_71511_b", "Ljava/lang/Throwable;", null, null).visitEnd();
        MethodVisitor init = writer.visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null);
        init.visitCode();
        init.visitVarInsn(Opcodes.ALOAD, 0);
        init.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false);
        init.visitInsn(Opcodes.RETURN);
        init.visitMaxs(0, 0);
        MethodVisitor sections = writer.visitMethod(Opcodes.ACC_PUBLIC, "func_71506_a", "(Ljava/lang/StringBuilder;)V", null, null);
        sections.visitCode();
        sections.visitInsn(Opcodes.RETURN);
        sections.visitMaxs(0, 0);
        ClassNode node = new ClassNode();
        new ClassReader(writer.toByteArray()).accept(node, 0);
        assertTrue(new CrashReportPatch().apply(node));
        ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        byte[] bytes = out.toByteArray();
        Class<?> type = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() {
                return defineClass("test.CrashReport", bytes, 0, bytes.length);
            }
        }.define();
        StringBuilder text = new StringBuilder("report");
        type.getMethod("func_71506_a", StringBuilder.class).invoke(type.getConstructor().newInstance(), text);
        assertTrue(text.toString().contains("-- Lich --"), text.toString());
        assertFalse(new CrashReportPatch().apply(new ClassNode()));
    }

    /** FML's loading screen writes one at every start, and nothing crashed. */
    @Test
    void leavesTheSpecsReportAlone() {
        StringBuilder report = new StringBuilder("Description: Loading screen debug info\n");
        CrashReports.complete(this, new Throwable(), report);
        assertEquals("Description: Loading screen debug info\n", report.toString());
    }
}
