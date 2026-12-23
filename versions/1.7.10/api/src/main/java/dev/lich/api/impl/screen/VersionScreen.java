package dev.lich.api.impl.screen;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

/** What {@link ModsScreen} needs from Minecraft 1.7.10's screens that other versions name or type differently. */
abstract class VersionScreen extends GuiScreen {
    final FontRenderer font() {
        return fontRendererObj;
    }

    final GuiTextField textField(int x, int y, int width, int height) {
        return new GuiTextField(font(), x, y, width, height);
    }

    @SuppressWarnings("unchecked")
    final void add(GuiButton button) {
        buttonList.add(button);
    }

    /** {@code button}, moved to {@code x}. */
    static GuiButton at(GuiButton button, int x) {
        button.xPosition = x;
        return button;
    }

    /** The whole image, stretched to {@code width} and {@code height}. */
    final void drawImage(ResourceLocation image, int x, int y, int width, int height) {
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(image);
        func_146110_a(x, y, 0, 0, width, height, width, height);
    }

    /** The screen's own click handling: its buttons. */
    final void clickButtons(int x, int y, int button) {
        super.mouseClicked(x, y, button);
    }
}
