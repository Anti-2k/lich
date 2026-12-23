package dev.lich.compat.shared;

import dev.lich.transform.ClassPatch;
import dev.lich.transform.CompatTransformer;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

import java.util.Map;

/**
 * Puts {@link Branding}'s lines where the game says what it runs on. Under Forge: FML's branding list, which the main
 * menu draws bottom left, top to bottom ("Minecraft 1.8.9", "MCP 9.19", Lich's line, the mod count), the F3 screen
 * shows without its first line, and crash reports include. In the vanilla profile, the main menu moves its "Minecraft
 * 1.8.9" up two lines and draws Lich's line and mod count under it, with the draw call the game uses for that one, and
 * the F3 screen gets the same two lines where Forge's has its list.
 */
public final class BrandingPatches {
    private static final String BRANDING = "dev/lich/compat/shared/Branding";
    private static final String FORGE_VERSION = "net/minecraftforge/common/ForgeVersion";
    private static final String DRAW_STRING = "(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V";
    static final String MAIN_MENU = "net.minecraft.client.gui.GuiMainMenu";

    private BrandingPatches() {
    }

    /**
     * Registers the patches for this launch: FML's {@code FMLCommonHandler} (its package differs between 1.7.10
     * and 1.8.9) when Forge runs, the main menu and the F3 screen otherwise. Forge draws FML's list in both.
     */
    public static CompatTransformer.Builder register(CompatTransformer.Builder builder, String minecraft, boolean forge) {
        boolean oldest = "1.7.10".equals(minecraft);
        if (forge) {
            return builder.patch(oldest ? "cpw.mods.fml.common.FMLCommonHandler"
                    : "net.minecraftforge.fml.common.FMLCommonHandler", new FmlBranding());
        }
        builder.patch(MAIN_MENU, new MainMenu("Minecraft " + minecraft));
        return oldest ? builder.patch("net.minecraft.client.gui.GuiIngame", new DrawnDebugText())
                : builder.patch("net.minecraft.client.gui.GuiOverlayDebug", new DebugText());
    }

    /**
     * In {@code computeBranding}: {@code brandings = builder.build()} →
     * {@code brandings = Branding.withLich(builder.build(), ForgeVersion.getVersion())}.
     */
    static final class FmlBranding implements ClassPatch {
        @Override
        public boolean apply(ClassNode node) {
            for (MethodNode method : node.methods) {
                if (!method.name.equals("computeBranding")) {
                    continue;
                }
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof MethodInsnNode call && call.name.equals("build")
                            && call.owner.endsWith("ImmutableList$Builder")) {
                        InsnList lich = new InsnList();
                        lich.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FORGE_VERSION, "getVersion", "()Ljava/lang/String;", false));
                        lich.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRANDING, "withLich",
                                "(Ljava/util/List;Ljava/lang/String;)Ljava/util/List;", false));
                        method.instructions.insert(call, lich);
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /**
     * 1.8.9's and 1.12.2's right F3 column: {@code List list = Lists.newArrayList(...)} (Java, memory, CPU, display),
     * then {@code Branding.addDebugLines(list)}, before the game adds the block looked at.
     */
    static final class DebugText implements ClassPatch {
        /** {@code getDebugInfoRight}. */
        private static final String RIGHT = "func_175238_c";

        @Override
        public boolean apply(ClassNode node) {
            for (MethodNode method : node.methods) {
                if (!method.name.equals(RIGHT)) {
                    continue;
                }
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof MethodInsnNode call && call.name.equals("newArrayList")
                            && call.getNext() instanceof VarInsnNode list && list.getOpcode() == Opcodes.ASTORE) {
                        InsnList lich = new InsnList();
                        lich.add(new VarInsnNode(Opcodes.ALOAD, list.var));
                        lich.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRANDING, "addDebugLines", "(Ljava/util/List;)V", false));
                        method.instructions.insert(list, lich);
                        return true;
                    }
                }
            }
            return false;
        }
    }

    /**
     * 1.7.10's HUD draws the F3 text itself. After {@code drawString(font, s, width - font.getStringWidth(s) - 2, 12,
     * color)} for the "Allocated memory" line come two copies, with {@code Branding.menuLine(1)} and {@code (2)} for
     * {@code s}, at 32 and 42, where FML's 1.7.10 draws its list.
     */
    static final class DrawnDebugText implements ClassPatch {
        private static final int ARGUMENTS = 12;

        @Override
        public boolean apply(ClassNode node) {
            for (MethodNode method : node.methods) {
                boolean found = false;
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof LdcInsnNode ldc && "Allocated memory: ".equals(ldc.cst)) {
                        found = true;
                    } else if (found && insn instanceof MethodInsnNode call && call.desc.equals(DRAW_STRING)) {
                        return addLines(method, call);
                    }
                }
            }
            return false;
        }

        private static boolean addLines(MethodNode method, MethodInsnNode call) {
            AbstractInsnNode[] args = argumentsOf(call, ARGUMENTS);
            // aload this, aload font, aload s, iload width, aload font, aload s, invokevirtual getStringWidth, isub,
            // iconst_2, isub, bipush 12, ldc color
            if (args == null || !(args[2] instanceof VarInsnNode text) || text.getOpcode() != Opcodes.ALOAD
                    || !(args[5] instanceof VarInsnNode measured) || measured.var != text.var
                    || !(args[10] instanceof IntInsnNode twelve) || twelve.operand != 12) {
                return false;
            }
            InsnList lines = new InsnList();
            for (int line = 1; line <= 2; line++) {
                for (int i = 0; i < ARGUMENTS; i++) {
                    if (i == 2 || i == 5) {
                        lines.add(menuLine(line));
                    } else if (i == 10) {
                        lines.add(new IntInsnNode(Opcodes.BIPUSH, 22 + 10 * line));
                    } else {
                        lines.add(args[i].clone(Map.of()));
                    }
                }
                lines.add(call.clone(Map.of()));
            }
            method.instructions.insert(call, lines);
            return true;
        }
    }

    /** The {@code count} instructions before {@code call}, in order, or {@code null} if there are fewer. */
    private static AbstractInsnNode[] argumentsOf(MethodInsnNode call, int count) {
        AbstractInsnNode[] args = new AbstractInsnNode[count];
        AbstractInsnNode previous = call;
        for (int i = count - 1; i >= 0; i--) {
            previous = previous.getPrevious();
            if (previous == null) {
                return null;
            }
            args[i] = previous;
        }
        return args;
    }

    /** {@code Branding.menuLine(line)}. */
    private static InsnList menuLine(int line) {
        InsnList call = new InsnList();
        call.add(new IntInsnNode(Opcodes.BIPUSH, line));
        call.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRANDING, "menuLine", "(I)Ljava/lang/String;", false));
        return call;
    }

    /**
     * The main menu's version line: {@code drawString(fontRenderer, s, 2, height - 10, -1)}, with {@code s} set from
     * the {@code "Minecraft 1.8.9"} constant. That call moves up two lines (to {@code height - 30}), and two copies of
     * it follow, at {@code height - 20} and {@code height - 10}, drawing {@code Branding.menuLine(1)} and
     * {@code (2)}. The copies are cloned from the original, so they use whatever names the game's classes have at
     * that point.
     */
    static final class MainMenu implements ClassPatch {
        private static final int ARGUMENTS = 10;
        private final String versionLine;

        MainMenu(String versionLine) {
            this.versionLine = versionLine;
        }

        @Override
        public boolean apply(ClassNode node) {
            for (MethodNode method : node.methods) {
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof LdcInsnNode ldc && versionLine.equals(ldc.cst)
                            && ldc.getNext() instanceof VarInsnNode store && store.getOpcode() == Opcodes.ASTORE
                            && addLines(method, store.var)) {
                        return true;
                    }
                }
            }
            return false;
        }

        /** Finds the draw call that takes local {@code var} and adds the copies after it. */
        private static boolean addLines(MethodNode method, int var) {
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (!(insn instanceof MethodInsnNode call) || !call.desc.equals(DRAW_STRING)) {
                    continue;
                }
                AbstractInsnNode[] args = argumentsOf(call, ARGUMENTS);
                if (args == null) {
                    return false;
                }
                // aload this, aload this, getfield fontRenderer, aload s, iconst_2, aload this, getfield height,
                // bipush 10, isub, iconst_m1
                boolean shape = args[3] instanceof VarInsnNode s && s.getOpcode() == Opcodes.ALOAD && s.var == var
                        && args[7] instanceof IntInsnNode ten && ten.operand == 10;
                if (!shape) {
                    continue;
                }
                ((IntInsnNode) args[7]).operand = 30;
                InsnList lines = new InsnList();
                for (int line = 1; line <= 2; line++) {
                    for (int i = 0; i < ARGUMENTS; i++) {
                        if (i == 3) {
                            lines.add(menuLine(line));
                            continue;
                        }
                        AbstractInsnNode copy = args[i].clone(Map.of());
                        if (i == 7) {
                            ((IntInsnNode) copy).operand = 30 - 10 * line;
                        }
                        lines.add(copy);
                    }
                    lines.add(call.clone(Map.of()));
                }
                method.instructions.insert(call, lines);
                return true;
            }
            return false;
        }
    }
}
