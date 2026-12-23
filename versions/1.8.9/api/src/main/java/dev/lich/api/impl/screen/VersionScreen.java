package dev.lich.api.impl.screen;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;

import java.io.IOException;
import java.io.UncheckedIOException;

/** What {@link ModsScreen} needs from Minecraft 1.8.9's screens that other versions name or type differently. */
abstract class VersionScreen extends GuiScreen {
    final FontRenderer font() {
        return fontRendererObj;
    }

    final GuiTextField textField(int x, int y, int width, int height) {
        return new GuiTextField(0, font(), x, y, width, height);
    }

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
        GlStateManager.enableBlend();
        GlStateManager.color(1, 1, 1, 1);
        mc.getTextureManager().bindTexture(image);
        drawModalRectWithCustomSizedTexture(x, y, 0, 0, width, height, width, height);
    }

    /** The screen's own click handling: its buttons. */
    final void clickButtons(int x, int y, int button) {
        try {
            super.mouseClicked(x, y, button);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
