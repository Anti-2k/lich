package dev.lich.compat.shared;

import dev.lich.transform.ClassPatch;
import dev.lich.transform.CompatTransformer;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.Map;
import java.util.function.Predicate;

/**
 * Lich's logo on FML's loading screen ({@link SplashLogo}). In the splash thread's {@code run()}, each frame gets, right
 * before {@code SplashProgress.mutex.acquireUninterruptibly()} and the buffer swap,
 * {@code SplashLogo.draw(Display.getWidth(), Display.getHeight(), fontColor)}. {@code fontColor} comes through the accessor
 * that {@code drawBar} calls first.
 */
public final class SplashPatch implements ClassPatch {
    private static final String LOGO = "dev/lich/compat/shared/SplashLogo";
    private static final String DISPLAY = "org/lwjgl/opengl/Display";

    /** The splash thread is an anonymous class, whose number differs between Forge builds. */
    private static final int MOST_ANONYMOUS = 6;

    public static CompatTransformer.Builder register(CompatTransformer.Builder builder, String minecraft, boolean forge) {
        if (forge) {
            String splash = ("1.7.10".equals(minecraft) ? "cpw.mods.fml" : "net.minecraftforge.fml") + ".client.SplashProgress$";
            for (int i = 1; i <= MOST_ANONYMOUS; i++) {
                builder.patch(splash + i, new SplashPatch());
            }
        }
        return builder;
    }

    @Override
    public boolean apply(ClassNode node) {
        MethodNode run = method(node, "run");
        MethodNode bar = method(node, "drawBar");
        if (run == null || bar == null) {
            return false;
        }
        AbstractInsnNode swap = first(run, insn -> insn instanceof FieldInsnNode field && field.getOpcode() == Opcodes.GETSTATIC
                && field.name.equals("mutex"));
        AbstractInsnNode fontColor = first(bar, insn -> insn instanceof MethodInsnNode call
                && call.getOpcode() == Opcodes.INVOKESTATIC && call.desc.equals("()I"));
        if (swap == null || fontColor == null) {
            return false;
        }
        InsnList logo = new InsnList();
        logo.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DISPLAY, "getWidth", "()I", false));
        logo.add(new MethodInsnNode(Opcodes.INVOKESTATIC, DISPLAY, "getHeight", "()I", false));
        logo.add(fontColor.clone(Map.of()));
        logo.add(new MethodInsnNode(Opcodes.INVOKESTATIC, LOGO, "draw", "(III)V", false));
        run.instructions.insertBefore(swap, logo);
        return true;
    }

    private static MethodNode method(ClassNode node, String name) {
        return node.methods.stream().filter(method -> method.name.equals(name)).findFirst().orElse(null);
    }

    private static AbstractInsnNode first(MethodNode method, Predicate<AbstractInsnNode> wanted) {
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (wanted.test(insn)) {
                return insn;
            }
        }
        return null;
    }
}
