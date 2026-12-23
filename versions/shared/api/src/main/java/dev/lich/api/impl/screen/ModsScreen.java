package dev.lich.api.impl.screen;

import dev.lich.compat.shared.Branding;
import dev.lich.loader.LichLoader;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiConfirmOpenLink;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.GuiYesNoCallback;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;

import java.awt.Desktop;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

/**
 * Lich's mods screen: every mod in a list with a search field, and the selected one's details next to it. The same with
 * and without Forge, where it takes the place of FML's mod list and also lists the Forge mods, with their logos and
 * config screens ({@code dev.lich.compat.shared.ModsScreens}).
 */
public final class ModsScreen extends VersionScreen implements GuiYesNoCallback {
    private static final Logger LOG = LogManager.getLogger("Lich");
    private static final int DONE = 0;
    private static final int CONFIG = 1;
    private static final int WEBSITE = 2;

    private static final int MARGIN = 10;
    private static final int TOP = 34;
    private static final int SEARCH_HEIGHT = 16;
    private static final int ROW = 24;
    private static final int LINE = 10;
    private static final int LOGO_WIDTH = 200;
    private static final int LOGO_HEIGHT = 65;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int PANEL = 0x90000000;

    /** A line of the details, wrapped to their width. */
    private record Line(String text, int color) {
    }

    private final GuiScreen parent;
    private final List<ModEntry> mods = ModEntry.all();
    private final List<ModEntry> shown = new ArrayList<>(mods);
    private final List<Line> details = new ArrayList<>();
    private final Pane list = new Pane();
    private final Pane info = new Pane();
    private ModEntry selected = mods.isEmpty() ? null : mods.getFirst();
    private Pane dragged;
    private GuiTextField search;
    private GuiButton config;
    private GuiButton website;
    private ResourceLocation logo;
    private int logoWidth;
    private int logoHeight;

    /** Goes back to {@code parent} when it closes. */
    public ModsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        // What the wheel did before this screen opened isn't meant for it.
        Mouse.getDWheel();

        int listWidth = Math.max(110, Math.min(200, width / 3));
        String searched = search == null ? "" : search.getText();
        search = textField(MARGIN + 1, TOP + 1, listWidth - 2, SEARCH_HEIGHT - 2);
        search.setText(searched);
        search.setFocused(true);
        search.setCanLoseFocus(false);

        int bottom = height - 36;
        int listTop = TOP + SEARCH_HEIGHT + 4;
        list.place(MARGIN, listTop, listWidth, bottom - listTop);
        int left = MARGIN + listWidth + 8;
        info.place(left, TOP, width - MARGIN - left, bottom - TOP);

        int buttonWidth = Math.min(100, (info.width - 8) / 3);
        buttonList.clear();
        config = new GuiButton(CONFIG, left, height - 28, buttonWidth, 20, "Config");
        website = new GuiButton(WEBSITE, left + buttonWidth + 4, height - 28, buttonWidth, 20, "Website");
        add(config);
        add(website);
        add(new GuiButton(DONE, width - MARGIN - buttonWidth, height - 28, buttonWidth, 20, "Done"));

        filter();
        showDetails();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        dropLogo();
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
    }

    // ---- The list and the selected mod

    /** Lists the mods the search field asks for. The selected mod stays selected, listed or not. */
    private void filter() {
        shown.clear();
        for (ModEntry mod : mods) {
            if (mod.matches(search.getText())) {
                shown.add(mod);
            }
        }
        list.resize(shown.size() * ROW);
    }

    private void select(ModEntry mod) {
        if (mod != selected) {
            selected = mod;
            info.offset = 0;
            showDetails();
        }
    }

    /** Makes the details of the selected mod, for the screen's current size. */
    private void showDetails() {
        dropLogo();
        details.clear();
        config.visible = false;
        website.visible = false;
        if (selected == null) {
            info.resize(0);
            return;
        }
        loadLogo();
        config.visible = hasConfig(selected);
        config.enabled = true;
        website.visible = webPage(selected) != null;

        detail("\u00a7l" + selected.name, WHITE);
        detail(selected.kind.label + " mod", selected.kind.color);
        detail("", GRAY);
        detail("Version: " + selected.version, GRAY);
        detail("Mod ID: " + selected.id, GRAY);
        for (String fact : selected.facts) {
            detail(fact, GRAY);
        }
        if (!selected.url.isEmpty()) {
            detail("URL: " + selected.url, GRAY);
        }
        detail("", GRAY);
        detail(selected.description.isEmpty() ? "No description." : selected.description, WHITE);
        info.resize(logoSpace() + details.size() * LINE + 8);
    }

    private void detail(String text, int color) {
        if (text.isEmpty()) {
            details.add(new Line("", color));
            return;
        }
        // The font has no glyphs for these.
        String clean = text.replace("\r", "").replace("\t", "    ");
        for (Object line : font().listFormattedStringToWidth(clean, Math.max(20, info.width - 14))) {
            details.add(new Line((String) line, color));
        }
    }

    /** A mod's own code answers, so one that throws only loses its button. */
    private static boolean hasConfig(ModEntry mod) {
        try {
            return mod.hasConfig();
        } catch (RuntimeException | LinkageError e) {
            LOG.error("Can't tell whether {} has a config screen", mod.id, e);
            return false;
        }
    }

    private static URI webPage(ModEntry mod) {
        try {
            URI uri = URI.create(mod.url);
            return "http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()) ? uri : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private void loadLogo() {
        BufferedImage image;
        try {
            image = selected.logo();
        } catch (IOException | RuntimeException e) {
            LOG.warn("Can't read the logo of {}: {}", selected.id, e.toString());
            return;
        }
        if (image == null) {
            return;
        }
        double scale = Math.min(1, Math.min((double) Math.min(LOGO_WIDTH, info.width - 12) / image.getWidth(),
                (double) LOGO_HEIGHT / image.getHeight()));
        logoWidth = Math.max(1, (int) (image.getWidth() * scale));
        logoHeight = Math.max(1, (int) (image.getHeight() * scale));
        logo = mc.getTextureManager().getDynamicTextureLocation("lichmodlogo", new DynamicTexture(image));
    }

    private void dropLogo() {
        if (logo != null) {
            mc.getTextureManager().deleteTexture(logo);
            logo = null;
        }
    }

    private int logoSpace() {
        return logo == null ? 0 : logoHeight + 8;
    }

    // ---- Input

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case DONE -> mc.displayGuiScreen(parent);
            case CONFIG -> openConfig();
            case WEBSITE -> mc.displayGuiScreen(new GuiConfirmOpenLink(this, selected.url, WEBSITE, false));
            default -> {
            }
        }
    }

    private void openConfig() {
        GuiScreen screen;
        try {
            screen = selected.config(this);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LOG.error("Can't make the config screen of {}", selected.id, e);
            config.enabled = false;
            return;
        }
        // Null would close the menu.
        if (screen != null) {
            mc.displayGuiScreen(screen);
        }
    }

    /** The answer to the "open this link?" question. */
    @Override
    public void confirmClicked(boolean yes, int id) {
        URI page = webPage(selected);
        if (yes && id == WEBSITE && page != null) {
            try {
                Desktop.getDesktop().browse(page);
            } catch (IOException | RuntimeException e) {
                LOG.error("Can't open {}", page, e);
            }
        }
        mc.displayGuiScreen(this);
    }

    @Override
    protected void keyTyped(char typed, int key) {
        switch (key) {
            case Keyboard.KEY_ESCAPE -> mc.displayGuiScreen(parent);
            case Keyboard.KEY_UP -> step(-1);
            case Keyboard.KEY_DOWN -> step(1);
            default -> {
                if (search.textboxKeyTyped(typed, key)) {
                    filter();
                }
            }
        }
    }

    /** Selects the mod above or below, and scrolls to it. */
    private void step(int by) {
        if (shown.isEmpty()) {
            return;
        }
        int row = Math.max(0, Math.min(shown.size() - 1, shown.indexOf(selected) + by));
        select(shown.get(row));
        list.offset = Math.max((row + 1) * ROW - list.height, Math.min(row * ROW, list.offset));
    }

    @Override
    protected void mouseClicked(int x, int y, int button) {
        dragged = null;
        clickButtons(x, y, button);
        if (mc.currentScreen != this || button != 0) {
            return;
        }
        search.mouseClicked(x, y, button);
        for (Pane pane : List.of(list, info)) {
            if (pane.onBar(x, y)) {
                dragged = pane;
                pane.drag(y);
                return;
            }
        }
        int row = rowAt(x, y);
        if (row >= 0) {
            select(shown.get(row));
        }
    }

    @Override
    protected void mouseClickMove(int x, int y, int button, long time) {
        if (dragged != null) {
            dragged.drag(y);
        }
    }

    /** The list's row under the mouse, or -1. */
    private int rowAt(int x, int y) {
        int row = list.contains(x, y) ? (y - list.y + list.offset) / ROW : -1;
        return row < shown.size() ? row : -1;
    }

    // ---- Drawing

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        int wheel = Mouse.getDWheel();
        if (wheel != 0) {
            Pane pane = list.contains(mouseX, mouseY) ? list : info;
            pane.scroll(wheel > 0 ? -ROW : ROW);
        }

        drawDefaultBackground();
        drawCenteredString(font(), "Mods", width / 2, 8, WHITE);
        drawCenteredString(font(), count(), width / 2, 20, GRAY);
        search.drawTextBox();
        if (search.getText().isEmpty()) {
            drawString(font(), "Search...", MARGIN + 11, TOP + 4, 0xFF707070);
        }

        drawRect(list.x, list.y, list.x + list.width, list.y + list.height, PANEL);
        drawRect(info.x, info.y, info.x + info.width, info.y + info.height, PANEL);
        drawList(rowAt(mouseX, mouseY));
        drawDetails();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /** The main menu's line. */
    private static String count() {
        return LichLoader.isForgePresent() ? Branding.modCountLine(ForgeMods.count()) : Branding.modCountLine();
    }

    private void drawList(int hovered) {
        if (shown.isEmpty()) {
            String none = mods.isEmpty() ? "No mods installed" : "No mods found";
            drawCenteredString(font(), none, list.x + list.width / 2, list.y + 10, GRAY);
            return;
        }
        int right = list.x + list.width - Pane.BAR - 3;
        clip(list);
        for (int i = list.offset / ROW; i < shown.size() && i * ROW < list.offset + list.height; i++) {
            ModEntry mod = shown.get(i);
            int y = list.y + i * ROW - list.offset;
            if (mod == selected || i == hovered) {
                drawRect(list.x, y, list.x + list.width, y + ROW, mod == selected ? 0x50FFFFFF : 0x20FFFFFF);
            }
            int tag = right - font().getStringWidth(mod.kind.label);
            drawString(font(), font().trimStringToWidth(mod.name, right - list.x - 4), list.x + 4, y + 3, WHITE);
            drawString(font(), font().trimStringToWidth(mod.version, tag - list.x - 8), list.x + 4, y + 13, GRAY);
            drawString(font(), mod.kind.label, tag, y + 13, mod.kind.color);
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        list.drawBar();
    }

    private void drawDetails() {
        clip(info);
        int y = info.y + 6 - info.offset;
        if (logo != null) {
            drawImage(logo, info.x + 6, y, logoWidth, logoHeight);
            y += logoSpace();
        }
        for (Line line : details) {
            if (y > info.y - LINE && y < info.y + info.height) {
                drawString(font(), line.text(), info.x + 6, y, line.color());
            }
            y += LINE;
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        info.drawBar();
    }

    /** Draws only inside {@code pane} until the scissor test is off again. The scissor box is in window pixels. */
    private void clip(Pane pane) {
        // The GUI's width is the window's divided by the GUI scale, rounded up.
        int scale = Math.max(1, (int) Math.ceil((double) mc.displayWidth / width));
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(pane.x * scale, mc.displayHeight - (pane.y + pane.height) * scale,
                Math.max(0, pane.width * scale), Math.max(0, pane.height * scale));
    }

    /** A part of the screen whose content scrolls, with a scroll bar at its right edge when it doesn't fit. */
    private static final class Pane {
        static final int BAR = 4;

        int x;
        int y;
        int width;
        int height;
        int offset;
        private int content;

        void place(int x, int y, int width, int height) {
            this.x = x;
            this.y = y;
            this.width = width;
            this.height = Math.max(1, height);
        }

        void resize(int content) {
            this.content = content;
            scroll(0);
        }

        void scroll(int by) {
            offset = Math.max(0, Math.min(content - height, offset + by));
        }

        boolean contains(int mouseX, int mouseY) {
            return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
        }

        boolean onBar(int mouseX, int mouseY) {
            return content > height && contains(mouseX, mouseY) && mouseX >= x + width - BAR - 2;
        }

        private int thumb() {
            return Math.min(height, Math.max(12, height * height / content));
        }

        /** Puts the middle of the bar's thumb at the mouse. */
        void drag(int mouseY) {
            int room = Math.max(1, height - thumb());
            offset = 0;
            scroll((mouseY - y - thumb() / 2) * (content - height) / room);
        }

        void drawBar() {
            if (content <= height) {
                return;
            }
            int top = y + offset * (height - thumb()) / (content - height);
            drawRect(x + width - BAR, y, x + width, y + height, 0x60000000);
            drawRect(x + width - BAR, top, x + width, top + thumb(), 0xFF909090);
        }
    }
}
