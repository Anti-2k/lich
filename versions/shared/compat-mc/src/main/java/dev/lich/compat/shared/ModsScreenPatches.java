package dev.lich.compat.shared;

import dev.lich.transform.ClassPatch;
import dev.lich.transform.CompatTransformer;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * The ways to Lich's mods screen ({@code dev.lich.api.impl.screen.ModsScreen}, in the version's API jar). In the vanilla
 * profile the main menu and the pause menu get a Mods button like Forge's. Under Forge, whose menus have their buttons already, the
 * screen takes the place of FML's mod list ({@link ModsScreens}).
 */
public final class ModsScreenPatches {
    private static final String SCREEN = "net/minecraft/client/gui/GuiScreen";
    private static final String BUTTON = "net/minecraft/client/gui/GuiButton";
    private static final String MODS_BUTTON = "dev/lich/api/impl/screen/ModsButton";

    private ModsScreenPatches() {
    }

    public static CompatTransformer.Builder register(CompatTransformer.Builder builder, boolean forge) {
        return forge ? builder.patch("net.minecraft.client.Minecraft", new OpenedScreen())
                : builder.patch(BrandingPatches.MAIN_MENU, new MenuButton())
                        .patch("net.minecraft.client.gui.GuiIngameMenu", new PauseButton());
    }

    /**
     * In the pause menu, {@code initGui} ends with {@code ModsButton.addToPauseMenu(this, buttonList)} and
     * {@code actionPerformed} starts with {@code ModsButton.clickedInPauseMenu(this, button)}.
     */
    static final class PauseButton implements ClassPatch {
        /** {@code initGui}. */
        private static final String INIT = "func_73866_w_";

        @Override
        public boolean apply(ClassNode node) {
            MethodNode init = null;
            MethodNode action = null;
            for (MethodNode method : node.methods) {
                if (method.name.equals(INIT) && method.desc.equals("()V")) {
                    init = method;
                }
                if (method.name.equals(MenuButton.ACTION) && method.desc.equals("(L" + BUTTON + ";)V")) {
                    action = method;
                }
            }
            if (init == null || action == null) {
                return false;
            }
            for (AbstractInsnNode insn : init.instructions.toArray()) {
                if (insn.getOpcode() == Opcodes.RETURN) {
                    InsnList add = new InsnList();
                    add.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    add.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    add.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, MenuButton.BUTTON_LIST, "Ljava/util/List;"));
                    add.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MODS_BUTTON, "addToPauseMenu",
                            "(L" + SCREEN + ";Ljava/util/List;)V", false));
                    init.instructions.insertBefore(insn, add);
                }
            }
            action.instructions.insert(clicked("clickedInPauseMenu"));
            return true;
        }
    }

    /** {@code ModsButton.<method>(this, button)}, for {@code actionPerformed(button)}. */
    private static InsnList clicked(String method) {
        InsnList clicked = new InsnList();
        clicked.add(new VarInsnNode(Opcodes.ALOAD, 0));
        clicked.add(new VarInsnNode(Opcodes.ALOAD, 1));
        clicked.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MODS_BUTTON, method, "(L" + SCREEN + ";L" + BUTTON + ";)V", false));
        return clicked;
    }

    /**
     * In the main menu's {@code addSingleplayerMultiplayerButtons(y, rowHeight)}, the Realms button becomes 98 wide
     * and {@code ModsButton.add(this, buttonList, y, rowHeight)} follows, as in Forge's menu; {@code actionPerformed}
     * starts with {@code ModsButton.clicked(this, button)}, which acts on that button only.
     */
    static final class MenuButton implements ClassPatch {
        /** {@code actionPerformed}. */
        private static final String ACTION = "func_146284_a";
        private static final String BUTTON_LIST = "field_146292_n";

        @Override
        public boolean apply(ClassNode node) {
            MethodNode action = null;
            MethodNode buttons = null;
            LdcInsnNode realms = null;
            for (MethodNode method : node.methods) {
                if (method.name.equals(ACTION) && method.desc.equals("(L" + BUTTON + ";)V")) {
                    action = method;
                }
                if (!method.desc.equals("(II)V")) {
                    continue;
                }
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    if (insn instanceof LdcInsnNode ldc && "menu.online".equals(ldc.cst)) {
                        buttons = method;
                        realms = ldc;
                    }
                }
            }
            MethodInsnNode constructor = realms == null ? null : constructorAfter(realms);
            if (action == null || constructor == null) {
                return false;
            }

            // new GuiButton(14, x, y, name) -> new GuiButton(14, x, y, 98, 20, name)
            InsnList size = new InsnList();
            size.add(new IntInsnNode(Opcodes.BIPUSH, 98));
            size.add(new IntInsnNode(Opcodes.BIPUSH, 20));
            buttons.instructions.insertBefore(realms, size);
            constructor.desc = "(IIIIILjava/lang/String;)V";

            for (AbstractInsnNode insn : buttons.instructions.toArray()) {
                if (insn instanceof InsnNode && insn.getOpcode() == Opcodes.RETURN) {
                    InsnList add = new InsnList();
                    add.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    add.add(new VarInsnNode(Opcodes.ALOAD, 0));
                    add.add(new FieldInsnNode(Opcodes.GETFIELD, node.name, BUTTON_LIST, "Ljava/util/List;"));
                    add.add(new VarInsnNode(Opcodes.ILOAD, 1));
                    add.add(new VarInsnNode(Opcodes.ILOAD, 2));
                    add.add(new MethodInsnNode(Opcodes.INVOKESTATIC, MODS_BUTTON, "add",
                            "(L" + SCREEN + ";Ljava/util/List;II)V", false));
                    buttons.instructions.insertBefore(insn, add);
                }
            }

            action.instructions.insert(clicked("clicked"));
            return true;
        }

        /** The button made with the name {@code name} loads, if it's made without a size. */
        private static MethodInsnNode constructorAfter(LdcInsnNode name) {
            for (AbstractInsnNode insn = name; insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode call && call.name.equals("<init>") && call.owner.equals(BUTTON)) {
                    return call.desc.equals("(IIILjava/lang/String;)V") ? call : null;
                }
            }
            return null;
        }
    }

    /**
     * In {@code Minecraft.displayGuiScreen}, as Forge patches it: {@code screen = event.gui} (1.12.2:
     * {@code event.getGui()}) is followed by {@code screen = (GuiScreen) ModsScreens.replace(screen)}. After Forge's
     * {@code GuiOpenEvent}, so a mod that shows a mod list of its own there still does.
     */
    static final class OpenedScreen implements ClassPatch {
        private static final String EVENT = "net/minecraftforge/client/event/GuiOpenEvent";

        @Override
        public boolean apply(ClassNode node) {
            for (MethodNode method : node.methods) {
                if (!method.desc.equals("(L" + SCREEN + ";)V")) {
                    continue;
                }
                for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                    boolean read = insn instanceof FieldInsnNode field && field.owner.equals(EVENT)
                            && field.getOpcode() == Opcodes.GETFIELD
                            || insn instanceof MethodInsnNode call && call.owner.equals(EVENT) && call.name.equals("getGui");
                    if (read && insn.getNext() instanceof VarInsnNode screen && screen.getOpcode() == Opcodes.ASTORE) {
                        InsnList replace = new InsnList();
                        replace.add(new VarInsnNode(Opcodes.ALOAD, screen.var));
                        replace.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "dev/lich/compat/shared/ModsScreens", "replace",
                                "(Ljava/lang/Object;)Ljava/lang/Object;", false));
                        replace.add(new TypeInsnNode(Opcodes.CHECKCAST, SCREEN));
                        replace.add(new VarInsnNode(Opcodes.ASTORE, screen.var));
                        method.instructions.insert(screen, replace);
                        return true;
                    }
                }
            }
            return false;
        }
    }
}
