package dev.lich.compat.shared;

import org.junit.jupiter.api.Test;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the loading screen draws Lich's logo, and what it draws. */
class SplashPatchTest {
    private static final String SPLASH = "net/minecraftforge/fml/client/SplashProgress";

    /** The calls of FML's splash thread that the patch looks for. */
    private static ClassNode splashThread() {
        ClassNode node = new ClassNode();
        node.name = SPLASH + "$3";
        MethodNode run = new MethodNode(Opcodes.ACC_PUBLIC, "run", "()V", null, null);
        run.visitMethodInsn(Opcodes.INVOKESTATIC, "org/lwjgl/opengl/GL11", "glEnd", "()V", false);
        run.visitFieldInsn(Opcodes.GETSTATIC, SPLASH, "mutex", "Ljava/util/concurrent/Semaphore;");
        MethodNode bar = new MethodNode(Opcodes.ACC_PRIVATE, "drawBar", "()V", null, null);
        bar.visitMethodInsn(Opcodes.INVOKESTATIC, SPLASH, "access$1000", "()I", false);
        bar.visitMethodInsn(Opcodes.INVOKESTATIC, SPLASH, "access$1100", "()I", false);
        node.methods.add(run);
        node.methods.add(bar);
        return node;
    }

    @Test
    void drawsTheLogoRightBeforeTheFrameIsShown() {
        ClassNode node = splashThread();
        assertTrue(new SplashPatch().apply(node));
        List<String> names = new ArrayList<>();
        for (AbstractInsnNode insn : node.methods.getFirst().instructions) {
            if (insn instanceof MethodInsnNode call) {
                names.add(call.name);
            } else if (insn instanceof FieldInsnNode field) {
                names.add(field.name);
            }
        }
        assertEquals(List.of("glEnd", "getWidth", "getHeight", "access$1000", "draw", "mutex"), names);
    }

    @Test
    void leavesOtherClassesAlone() {
        assertFalse(new SplashPatch().apply(new ClassNode()));
        ClassNode node = splashThread();
        node.methods.getFirst().instructions.clear();
        assertFalse(new SplashPatch().apply(node));
    }

    @Test
    void theSkullIsTheLogosWhitePixels() {
        BufferedImage logo = new BufferedImage(4, 2, BufferedImage.TYPE_INT_ARGB);
        for (int x : new int[] {0, 1, 3}) {
            logo.setRGB(x, 1, 0xFFFFFFFF);
        }
        logo.setRGB(2, 1, 0xFF6B3FC4);
        assertEquals(List.of(new SplashLogo.Run(0, 2, 1), new SplashLogo.Run(3, 4, 1)), SplashLogo.runs(logo));
    }
}
