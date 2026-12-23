package dev.lich.demomod;

import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;

/** The demo mod's config screen, named by {@code config} in its {@code lich.mod.json}. Nothing it sets does anything. */
public final class DemoConfigScreen extends GuiScreen {
    private static final int DONE = 0;
    private static final int OPTION = 1;
    private static final int CRASH = 2;

    private final GuiScreen parent;
    private boolean option;

    /** The constructor Lich calls, with the screen to go back to. */
    public DemoConfigScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void initGui() {
        buttonList.clear();
        buttonList.add(new GuiButton(OPTION, width / 2 - 100, height / 4 + 24, optionText()));
        buttonList.add(new GuiButton(CRASH, width / 2 - 100, height / 4 + 48, "Crash the game (test report)"));
        buttonList.add(new GuiButton(DONE, width / 2 - 100, height / 4 + 96, "Done"));
    }

    private String optionText() {
        return "An option that does nothing: " + (option ? "ON" : "OFF");
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case DONE -> mc.displayGuiScreen(parent);
            case OPTION -> {
                option = !option;
                button.displayString = optionText();
            }
            case CRASH -> throw new IllegalStateException("Test crash from the Lich demo mod");
            default -> {
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        drawDefaultBackground();
        drawCenteredString(fontRendererObj, "Lich Demo config", width / 2, 20, 0xFFFFFF);
        super.drawScreen(mouseX, mouseY, partialTicks);
    }
}
