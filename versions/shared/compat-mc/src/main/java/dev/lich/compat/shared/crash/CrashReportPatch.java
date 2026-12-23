package dev.lich.compat.shared.crash;

import dev.lich.transform.ClassPatch;
import dev.lich.transform.CompatTransformer;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Lets {@link CrashReports} finish the text of a crash report: {@code CrashReport.getSectionsInStringBuilder(builder)},
 * which writes the report's last part, ends with {@code CrashReports.complete(this, this.cause, builder)}. The SRG names
 * are the same in 1.7.10, 1.8.9 and 1.12.2, with and without Forge.
 */
public final class CrashReportPatch implements ClassPatch {
    private static final String SECTIONS = "func_71506_a";
    private static final String CAUSE = "field_71511_b";

    public static CompatTransformer.Builder register(CompatTransformer.Builder builder) {
        return builder.patch("net.minecraft.crash.CrashReport", new CrashReportPatch());
    }

    @Override
    public boolean apply(ClassNode node) {
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (!method.name.equals(SECTIONS) || !method.desc.equals("(Ljava/lang/StringBuilder;)V")) {
                continue;
            }
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (insn.getOpcode() == Opcodes.RETURN) {
                    InsnList complete = new InsnList();
                    complete.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    complete.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    complete.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, CAUSE, "Ljava/lang/Throwable;"));
                    complete.add(new VarInsnNode(Opcodes.ALOAD, 1));
                    complete.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "dev/lich/compat/shared/crash/CrashReports", "complete",
                            "(Ljava/lang/Object;Ljava/lang/Throwable;Ljava/lang/StringBuilder;)V", false));
                    method.instructions.insertBefore(insn, complete);
                    changed = true;
                }
            }
        }
        return changed;
    }
}
