package dev.lich.compat.shared;

import dev.lich.transform.ClassPatch;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrandingPatchesTest {
    /** Stands in for FML's IFMLSidedHandler. */
    public interface SidedHandler {
        List<String> getAdditionalBrandingInformation();
    }

    /** Stands in for guava's ImmutableList (the patch finds the builder by its name). */
    public static final class ImmutableList {
        private ImmutableList() {
        }

        public static final class Builder {
            private final List<Object> items = new ArrayList<>();

            public Builder add(Object item) {
                items.add(item);
                return this;
            }

            public Builder addAll(Iterable<?> more) {
                more.forEach(items::add);
                return this;
            }

            public List<Object> build() {
                return items;
            }
        }
    }

    /** Stands in for guava's Lists. */
    public static final class Lists {
        private Lists() {
        }

        public static ArrayList<Object> newArrayList(Object[] items) {
            return new ArrayList<>(List.of(items));
        }
    }

    /** Stands in for the main menu's draw target: records each string and its distance from the bottom. */
    public static final class Screen {
        public static final List<String> DRAWN = new ArrayList<>();
        public int height = 100;
        public net.minecraft.client.gui.FontRenderer font;

        public void drawString(net.minecraft.client.gui.FontRenderer font, String text, int x, int y, int color) {
            DRAWN.add((height - y) + ":" + text);
        }
    }

    @Test
    void lichReplacesFmlsForgeVersionAndModCount() throws Exception {
        String sided = SidedHandler.class.getName().replace('.', '/');
        String builder = ImmutableList.Builder.class.getName().replace('.', '/');
        // static List computeBranding(SidedHandler h) { return new Builder().addAll(h.getAdditional...()).build(); }
        Method method = patched("test/FmlHandler", new BrandingPatches.FmlBranding(), "computeBranding",
                "(L" + sided + ";)Ljava/util/List;", code -> {
                    code.visitTypeInsn(Opcodes.NEW, builder);
                    code.visitInsn(Opcodes.DUP);
                    code.visitMethodInsn(Opcodes.INVOKESPECIAL, builder, "<init>", "()V", false);
                    code.visitVarInsn(Opcodes.ALOAD, 0);
                    code.visitMethodInsn(Opcodes.INVOKEINTERFACE, sided, "getAdditionalBrandingInformation", "()Ljava/util/List;", true);
                    code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, builder, "addAll", "(Ljava/lang/Iterable;)L" + builder + ";", false);
                    code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, builder, "build", "()Ljava/util/List;", false);
                    code.visitInsn(Opcodes.ARETURN);
                });
        SidedHandler handler = () -> List.of("Minecraft 1.8.9", "Powered by Forge 11.15.1.2318", "OptiFine",
                "5 mods loaded, 4 mods active");
        assertEquals(List.of("Minecraft 1.8.9", "OptiFine", Branding.line("11.15.1.2318"),
                "Lich: 0 mods loaded, Forge: 5 mods loaded"), method.invoke(null, handler));
        assertTrue(Branding.line("11.15.1.2318").matches("Lich \\S+ with Forge 11\\.15\\.1\\.2318 on Java \\d+"),
                Branding.line("11.15.1.2318"));
    }

    @Test
    void oldForgesVersionLineGoesToo() {
        assertEquals(List.of("FML v7.10.99.99", Branding.line("10.13.4.1614"), "Lich: 0 mods loaded, Forge: 1 mod loaded"),
                Branding.withLich(List.of("FML v7.10.99.99", "Minecraft Forge 10.13.4.1614", "1 mod loaded, 1 mod active"),
                        "10.13.4.1614"));
    }

    @Test
    void countsLichModsWithoutFmlsCount() {
        assertEquals("0 mods loaded", Branding.modCountLine());
        assertEquals(List.of(Branding.line("1"), "0 mods loaded"), Branding.withLich(List.of(), "1"));
    }

    @Test
    void debugScreenListsLichAfterTheDisplay() throws Exception {
        // static List func_175238_c(Object[] lines) { List l = Lists.newArrayList(lines); return l; }
        Method method = patched("test/Debug", new BrandingPatches.DebugText(), "func_175238_c",
                "([Ljava/lang/Object;)Ljava/util/List;", code -> {
                    code.visitVarInsn(Opcodes.ALOAD, 0);
                    code.visitMethodInsn(Opcodes.INVOKESTATIC, Lists.class.getName().replace('.', '/'), "newArrayList",
                            "([Ljava/lang/Object;)Ljava/util/ArrayList;", false);
                    code.visitVarInsn(Opcodes.ASTORE, 1);
                    code.visitVarInsn(Opcodes.ALOAD, 1);
                    code.visitInsn(Opcodes.ARETURN);
                });
        assertEquals(List.of("Display", "", Branding.line(), "0 mods loaded"),
                method.invoke(null, (Object) new Object[] {"Display"}));
    }

    @Test
    void oldDebugScreenDrawsLichUnderTheMemory() throws Exception {
        String screen = Screen.class.getName().replace('.', '/');
        String font = "net/minecraft/client/gui/FontRenderer";
        // void draw(Screen s, FontRenderer f, int w) { String t = "Allocated memory: ";
        //     s.drawString(f, t, w - f.getStringWidth(t) - 2, 12, 14737632); }
        Method method = patched("test/Hud", new BrandingPatches.DrawnDebugText(), "draw",
                "(L" + screen + ";L" + font + ";I)V", code -> {
                    code.visitLdcInsn("Allocated memory: ");
                    code.visitVarInsn(Opcodes.ASTORE, 3);
                    code.visitVarInsn(Opcodes.ALOAD, 0);
                    code.visitVarInsn(Opcodes.ALOAD, 1);
                    code.visitVarInsn(Opcodes.ALOAD, 3);
                    code.visitVarInsn(Opcodes.ILOAD, 2);
                    code.visitVarInsn(Opcodes.ALOAD, 1);
                    code.visitVarInsn(Opcodes.ALOAD, 3);
                    code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, font, "getStringWidth", "(Ljava/lang/String;)I", false);
                    code.visitInsn(Opcodes.ISUB);
                    code.visitInsn(Opcodes.ICONST_2);
                    code.visitInsn(Opcodes.ISUB);
                    code.visitIntInsn(Opcodes.BIPUSH, 12);
                    code.visitLdcInsn(14737632);
                    code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, screen, "drawString",
                            "(L" + font + ";Ljava/lang/String;III)V", false);
                    code.visitInsn(Opcodes.RETURN);
                });
        Screen.DRAWN.clear();
        method.invoke(null, new Screen(), new net.minecraft.client.gui.FontRenderer(), 200);
        // Distances from the bottom of a screen 100 high: 12, 32 and 42 from the top.
        assertEquals(List.of("88:Allocated memory: ", "68:" + Branding.line(), "58:0 mods loaded"), Screen.DRAWN);
    }

    @Test
    void vanillaMenuDrawsLichLinesAboveTheVersion() throws Exception {
        String screen = Screen.class.getName().replace('.', '/');
        // void draw(Screen s) { String v = "Minecraft 1.8.9"; s.drawString(s, v, 2, s.height - 10, -1); }
        Method method = patched("test/MainMenu", new BrandingPatches.MainMenu("Minecraft 1.8.9"), "draw",
                "(L" + screen + ";)V", code -> {
                    code.visitLdcInsn("Minecraft 1.8.9");
                    code.visitVarInsn(Opcodes.ASTORE, 1);
                    code.visitVarInsn(Opcodes.ALOAD, 0);
                    code.visitVarInsn(Opcodes.ALOAD, 0);
                    code.visitFieldInsn(Opcodes.GETFIELD, screen, "font", "Lnet/minecraft/client/gui/FontRenderer;");
                    code.visitVarInsn(Opcodes.ALOAD, 1);
                    code.visitInsn(Opcodes.ICONST_2);
                    code.visitVarInsn(Opcodes.ALOAD, 0);
                    code.visitFieldInsn(Opcodes.GETFIELD, screen, "height", "I");
                    code.visitIntInsn(Opcodes.BIPUSH, 10);
                    code.visitInsn(Opcodes.ISUB);
                    code.visitInsn(Opcodes.ICONST_M1);
                    code.visitMethodInsn(Opcodes.INVOKEVIRTUAL, screen, "drawString",
                            "(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V", false);
                    code.visitInsn(Opcodes.RETURN);
                });
        Screen.DRAWN.clear();
        method.invoke(null, new Screen());
        assertEquals(List.of("30:Minecraft 1.8.9", "20:" + Branding.line(), "10:" + Branding.modCountLine()),
                Screen.DRAWN);
        assertTrue(Branding.line().matches("Lich \\S+ on Java \\d+"), Branding.line());
    }

    @Test
    void leavesOtherClassesAlone() {
        ClassNode node = new ClassNode();
        node.name = "test/Empty";
        assertFalse(new BrandingPatches.FmlBranding().apply(node));
        assertFalse(new BrandingPatches.MainMenu("Minecraft 1.8.9").apply(node));
        assertFalse(new BrandingPatches.DebugText().apply(node));
        assertFalse(new BrandingPatches.DrawnDebugText().apply(node));
        assertFalse(new ModsScreenPatches.MenuButton().apply(node));
        assertFalse(new ModsScreenPatches.OpenedScreen().apply(node));
        assertFalse(new ModsScreenPatches.PauseButton().apply(node));
    }

    /** A class with one static method made by {@code body}, patched, loaded, and that method. */
    private Method patched(String name, ClassPatch patch, String methodName, String descriptor, Consumer<MethodVisitor> body)
            throws Exception {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        writer.visit(Opcodes.V1_8, Opcodes.ACC_PUBLIC, name, null, "java/lang/Object", null);
        MethodVisitor code = writer.visitMethod(Opcodes.ACC_PUBLIC | Opcodes.ACC_STATIC, methodName, descriptor, null, null);
        code.visitCode();
        body.accept(code);
        code.visitMaxs(0, 0);
        code.visitEnd();
        writer.visitEnd();

        ClassNode node = new ClassNode();
        new ClassReader(writer.toByteArray()).accept(node, 0);
        assertTrue(patch.apply(node));
        ClassWriter out = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(out);
        byte[] bytes = out.toByteArray();
        Class<?> type = new ClassLoader(getClass().getClassLoader()) {
            Class<?> define() {
                return defineClass(name.replace('/', '.'), bytes, 0, bytes.length);
            }
        }.define();
        for (Method method : type.getMethods()) {
            if (method.getName().equals(methodName)) {
                return method;
            }
        }
        throw new AssertionError(methodName);
    }
}
