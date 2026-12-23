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

import java.awt.Color;
import java.awt.Desktop;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Lich's mods screen, laid out like Mod Menu: Lich and every mod in a list with its icon and first lines, and next to it the
 * selected one's page, which its author writes: name, authors and buttons on top, then the description and whatever else
 * the mod says as running text. The same with and without Forge, where it takes the place of FML's mod list and also lists
 * the Forge mods, with their logos and config screens ({@code dev.lich.compat.shared.ModsScreens}).
 */
public final class ModsScreen extends VersionScreen implements GuiYesNoCallback {
    private static final Logger LOG = LogManager.getLogger("Lich");
    private static final int DONE = 0;
    private static final int CONFIG = 1;
    private static final int WEBSITE = 2;
    private static final int ISSUES = 3;

    private static final int MARGIN = 10;
    private static final int TOP = 34;
    private static final int SEARCH_HEIGHT = 16;
    private static final int ICON = 32;
    private static final int ROW = ICON + 4;
    private static final int LINE = 10;
    private static final int PAD = 6;
    /** The most a wide logo takes above the name. */
    private static final int BANNER_WIDTH = 200;
    private static final int BANNER_HEIGHT = 50;
    /** Bigger pictures are scaled down before they become a texture, which the game would draw jagged. */
    private static final int MOST_PIXELS = 256;

    private static final int WHITE = 0xFFFFFFFF;
    private static final int TEXT = 0xFFD8D8D8;
    private static final int GRAY = 0xFFA0A0A0;
    private static final int DARK_GRAY = 0xFF707070;
    private static final int PANEL = 0x90000000;

    /** A line of the details, wrapped to their width. */
    private record Line(String text, int color) {
    }

    /** A mod's picture as a texture, with the picture's proportions. */
    private record Picture(ResourceLocation texture, int width, int height) {
        /** Too wide to be an icon: many Forge mods have a logo like that. */
        boolean isBanner() {
            return width > height * 3 / 2;
        }
    }

    private final GuiScreen parent;
    private final List<ModEntry> mods = ModEntry.all();
    private final List<ModEntry> shown = new ArrayList<>(mods);
    private final List<Line> details = new ArrayList<>();
    /** The pictures loaded so far; {@code null} for a mod without one. */
    private final Map<ModEntry, Picture> pictures = new HashMap<>();
    /** Each mod's lines in the list, for the list's width. */
    private final Map<ModEntry, List<String>> summaries = new HashMap<>();
    private final Pane list = new Pane();
    private final Pane info = new Pane();
    private ModEntry selected = mods.getFirst();
    private Pane dragged;
    private GuiTextField search;
    private GuiButton config;
    /** One picture a frame, so scrolling past many big ones doesn't freeze the screen. */
    private boolean loadedPicture;

    /** Goes back to {@code parent} when it closes. */
    public ModsScreen(GuiScreen parent) {
        this.parent = parent;
    }

    @Override
    public void initGui() {
        Keyboard.enableRepeatEvents(true);
        // What the wheel did before this screen opened isn't meant for it.
        Mouse.getDWheel();

        int listWidth = Math.max(120, Math.min(260, width * 2 / 5));
        String searched = search == null ? "" : search.getText();
        boolean searching = search != null && search.isFocused();
        search = textField(MARGIN + 1, TOP + 1, listWidth - 2, SEARCH_HEIGHT - 2);
        search.setText(searched);
        search.setFocused(searching);

        int listTop = TOP + SEARCH_HEIGHT + 4;
        list.place(MARGIN, listTop, listWidth, bottom() - listTop);
        summaries.clear();
        filter();
        showDetails();
    }

    @Override
    public void onGuiClosed() {
        Keyboard.enableRepeatEvents(false);
        for (Picture picture : pictures.values()) {
            if (picture != null) {
                mc.getTextureManager().deleteTexture(picture.texture());
            }
        }
        pictures.clear();
    }

    @Override
    public void updateScreen() {
        search.updateCursorCounter();
    }

    /** Where the list and the details end, above the bottom row of buttons. */
    private int bottom() {
        return height - 36;
    }

    private int infoLeft() {
        return MARGIN + list.width + 8;
    }

    private int infoWidth() {
        return width - MARGIN - infoLeft();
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

    /** Places the selected mod's buttons and wraps its page, for the screen's current size. */
    private void showDetails() {
        buttonList.clear();
        details.clear();
        int doneWidth = Math.min(100, infoWidth() / 2);
        add(new GuiButton(DONE, width - MARGIN - doneWidth, height - 28, doneWidth, 20, "Done"));
        int y = TOP + headerHeight();
        List<GuiButton> buttons = new ArrayList<>();
        int buttonWidth = Math.min(90, (infoWidth() - PAD * 2 - 8) / 3);
        if (hasConfig(selected)) {
            config = new GuiButton(CONFIG, 0, y, buttonWidth, 20, "Config");
            buttons.add(config);
        }
        if (ModEntry.webPage(selected.website) != null) {
            buttons.add(new GuiButton(WEBSITE, 0, y, buttonWidth, 20, "Website"));
        }
        if (ModEntry.webPage(selected.issues) != null) {
            buttons.add(new GuiButton(ISSUES, 0, y, buttonWidth, 20, "Issues"));
        }
        int x = infoLeft() + PAD;
        for (GuiButton button : buttons) {
            add(at(button, x));
            x += buttonWidth + 4;
        }
        y += buttons.isEmpty() ? 0 : 24;
        info.place(infoLeft(), y, infoWidth(), bottom() - y);
        writePage();
        info.resize(details.size() * LINE + 8);
    }

    /** The running text: what the author wrote, then what else is known about the mod. */
    private void writePage() {
        write(selected.description.isEmpty() ? "No description." : selected.description, selected.description.isEmpty() ? GRAY : TEXT);
        section("Requires", selected.requires);
        section("Credits", selected.credits);
        List<String> more = new ArrayList<>();
        if (font().getStringWidth("By " + selected.authors) > titleWidth()) {
            more.add("Authors: " + selected.authors);
        }
        if (!selected.license.isEmpty()) {
            more.add("License: " + selected.license);
        }
        more.addAll(selected.facts);
        if (!more.isEmpty()) {
            write("", GRAY);
            more.forEach(line -> write(line, GRAY));
        }
        write("", GRAY);
        write(selected.id + (selected.file.isEmpty() ? "" : "  -  " + selected.file), DARK_GRAY);
    }

    private void section(String title, List<String> lines) {
        if (!lines.isEmpty()) {
            write("", GRAY);
            write(title, WHITE);
            lines.forEach(line -> write("  " + line, GRAY));
        }
    }

    private void write(String text, int color) {
        for (String paragraph : text.split("\n", -1)) {
            if (paragraph.isBlank()) {
                details.add(new Line("", color));
                continue;
            }
            for (Object line : font().listFormattedStringToWidth(paragraph, Math.max(20, infoWidth() - PAD * 2 - Pane.BAR))) {
                details.add(new Line((String) line, color));
            }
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

    // ---- Pictures

    /** The mod's picture, or {@code null} if it has none or it isn't loaded yet. */
    private Picture picture(ModEntry mod, boolean now) {
        if (!pictures.containsKey(mod) && (now || !loadedPicture)) {
            loadedPicture = true;
            pictures.put(mod, load(mod));
        }
        return pictures.get(mod);
    }

    private Picture load(ModEntry mod) {
        try {
            BufferedImage image = mod.picture();
            if (image == null) {
                return null;
            }
            image = smaller(image);
            return new Picture(mc.getTextureManager().getDynamicTextureLocation("lichmodlogo", new DynamicTexture(image)),
                    image.getWidth(), image.getHeight());
        } catch (IOException | RuntimeException e) {
            LOG.warn("Can't read the picture of {}: {}", mod.id, e.toString());
            return null;
        }
    }

    /** {@code image} in at most {@link #MOST_PIXELS} each way, halved step by step so no pixel is skipped. */
    private static BufferedImage smaller(BufferedImage image) {
        BufferedImage result = image;
        while (Math.max(result.getWidth(), result.getHeight()) > MOST_PIXELS) {
            double scale = Math.max(0.5, (double) MOST_PIXELS / Math.max(result.getWidth(), result.getHeight()));
            int width = Math.max(1, (int) (result.getWidth() * scale));
            int height = Math.max(1, (int) (result.getHeight() * scale));
            BufferedImage next = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D graphics = next.createGraphics();
            graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            graphics.drawImage(result, 0, 0, width, height, null);
            graphics.dispose();
            result = next;
        }
        return result;
    }

    // ---- Input

    @Override
    protected void actionPerformed(GuiButton button) {
        switch (button.id) {
            case DONE -> mc.displayGuiScreen(parent);
            case CONFIG -> openConfig();
            case WEBSITE, ISSUES -> mc.displayGuiScreen(new GuiConfirmOpenLink(this, link(button.id), button.id, false));
            default -> {
            }
        }
    }

    private String link(int button) {
        return button == ISSUES ? selected.issues : selected.website;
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
        URI page = ModEntry.webPage(link(id));
        if (yes && page != null) {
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
            default -> type(typed, key);
        }
    }

    /** Typing searches without a click on the field first; a key that types nothing doesn't focus it. */
    private void type(char typed, int key) {
        boolean searching = search.isFocused();
        String before = search.getText();
        search.setFocused(true);
        search.textboxKeyTyped(typed, key);
        if (search.getText().equals(before)) {
            search.setFocused(searching);
        } else {
            filter();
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
        loadedPicture = false;
        int wheel = Mouse.getDWheel();
        if (wheel != 0) {
            Pane pane = list.contains(mouseX, mouseY) ? list : info;
            pane.scroll(wheel > 0 ? -ROW : ROW);
        }

        drawDefaultBackground();
        drawCenteredString(font(), "Mods", width / 2, 8, WHITE);
        drawCenteredString(font(), count(), width / 2, 20, GRAY);
        search.drawTextBox();
        // Not with the cursor, which would blink over it.
        if (search.getText().isEmpty() && !search.isFocused()) {
            drawString(font(), "Search...", MARGIN + 5, TOP + 4, DARK_GRAY);
        }

        drawRect(list.x, list.y, list.x + list.width, list.y + list.height, PANEL);
        drawRect(infoLeft(), TOP, infoLeft() + infoWidth(), bottom(), PANEL);
        drawList(rowAt(mouseX, mouseY));
        drawHeader();
        drawDetails();
        super.drawScreen(mouseX, mouseY, partialTicks);
    }

    /** The main menu's line. */
    private static String count() {
        return LichLoader.isForgePresent() ? Branding.modCountLine(ForgeMods.count()) : Branding.modCountLine();
    }

    private void drawList(int hovered) {
        if (shown.isEmpty()) {
            drawCenteredString(font(), "No mods found", list.x + list.width / 2, list.y + 10, GRAY);
            return;
        }
        clip(list);
        for (int i = list.offset / ROW; i < shown.size() && i * ROW < list.offset + list.height; i++) {
            ModEntry mod = shown.get(i);
            int y = list.y + i * ROW - list.offset;
            if (mod == selected || i == hovered) {
                drawRect(list.x, y, list.x + list.width, y + ROW, mod == selected ? 0x50FFFFFF : 0x20FFFFFF);
            }
            drawIcon(mod, picture(mod, false), list.x + 2, y + 2);
            int x = list.x + ICON + 6;
            int room = list.x + list.width - Pane.BAR - 2 - x;
            String name = shortened(mod.name, room - badgeWidth(mod.kind) - 4);
            drawString(font(), name, x, y + 3, WHITE);
            drawBadge(mod.kind, x + font().getStringWidth(name) + 4, y + 2);
            int lineY = y + 14;
            for (String line : summaries.computeIfAbsent(mod, key -> summary(key, room))) {
                drawString(font(), line, x, lineY, GRAY);
                lineY += LINE;
            }
        }
        GL11.glDisable(GL11.GL_SCISSOR_TEST);
        list.drawBar();
    }

    /** The first paragraph of the mod's description in at most two lines, or its version. */
    private List<String> summary(ModEntry mod, int room) {
        String text = mod.description.isEmpty() ? version(mod) : mod.description.split("\n", 2)[0];
        List<String> lines = new ArrayList<>();
        for (Object line : font().listFormattedStringToWidth(text, Math.max(20, room))) {
            if (lines.size() == 2) {
                lines.set(1, shortened(lines.get(1) + "...", room));
                break;
            }
            lines.add((String) line);
        }
        return lines;
    }

    private int badgeWidth(ModEntry.Kind kind) {
        return font().getStringWidth(kind.label) + 5;
    }

    /** The loader's name in a frame of its color. */
    private void drawBadge(ModEntry.Kind kind, int x, int y) {
        int right = x + badgeWidth(kind);
        drawRect(x, y, right, y + 11, kind.color);
        drawRect(x + 1, y + 1, right - 1, y + 10, 0xFF202020);
        font().drawString(kind.label, x + 3, y + 2, kind.color);
    }

    /** The mod's picture in a square, or else a tile in a color of its own with its first letter. */
    private void drawIcon(ModEntry mod, Picture picture, int x, int y) {
        if (picture != null) {
            double scale = (double) ICON / Math.max(picture.width(), picture.height());
            int width = Math.max(1, (int) (picture.width() * scale));
            int height = Math.max(1, (int) (picture.height() * scale));
            drawImage(picture.texture(), x + (ICON - width) / 2, y + (ICON - height) / 2, width, height);
            return;
        }
        drawRect(x, y, x + ICON, y + ICON, 0xFF000000 | Color.HSBtoRGB((mod.id.hashCode() & 0xFF) / 256F, 0.45F, 0.4F));
        String letter = mod.name.isEmpty() ? "?" : mod.name.substring(0, 1).toUpperCase(Locale.ROOT);
        GL11.glPushMatrix();
        GL11.glTranslatef(x + ICON / 2F, y + ICON / 2F, 0);
        GL11.glScalef(2, 2, 1);
        drawString(font(), letter, -font().getStringWidth(letter) / 2, -4, WHITE);
        GL11.glPopMatrix();
    }

    private static String version(ModEntry mod) {
        return mod.version.isEmpty() || !Character.isDigit(mod.version.charAt(0)) ? mod.version : "v" + mod.version;
    }

    /** {@code text}, cut with dots if it's wider than {@code room}. */
    private String shortened(String text, int room) {
        return font().getStringWidth(text) <= room ? text
                : font().trimStringToWidth(text, Math.max(0, room - font().getStringWidth("..."))) + "...";
    }

    private Picture banner() {
        Picture picture = picture(selected, true);
        return picture != null && picture.isBanner() ? picture : null;
    }

    /** How big the banner is drawn: at most a quarter of the panel's height, so the text keeps its room. */
    private double bannerScale(Picture banner) {
        double most = Math.min(BANNER_HEIGHT, (bottom() - TOP) / 4.0);
        return Math.min(1, Math.min((double) Math.min(BANNER_WIDTH, infoWidth() - PAD * 2) / banner.width(), most / banner.height()));
    }

    private int headerHeight() {
        Picture banner = banner();
        return PAD + (banner == null ? ICON : Math.max(1, (int) (banner.height() * bannerScale(banner))) + 4 + LINE * 3) + PAD;
    }

    private int titleWidth() {
        return infoWidth() - PAD * 2 - (banner() == null ? ICON + PAD : 0);
    }

    /** Icon, name, version and authors, which stay in place above the text. */
    private void drawHeader() {
        int x = infoLeft() + PAD;
        int y = TOP + PAD;
        Picture banner = banner();
        if (banner != null) {
            double scale = bannerScale(banner);
            int height = Math.max(1, (int) (banner.height() * scale));
            drawImage(banner.texture(), x, y, Math.max(1, (int) (banner.width() * scale)), height);
            y += height + 4;
        } else {
            drawIcon(selected, picture(selected, true), x, y);
            x += ICON + PAD;
            y += 1;
        }
        String name = shortened("\u00a7l" + selected.name, titleWidth() - badgeWidth(selected.kind) - 6);
        drawString(font(), name, x, y, WHITE);
        drawBadge(selected.kind, x + font().getStringWidth(name) + 6, y - 1);
        drawString(font(), shortened(version(selected), titleWidth()), x, y + LINE + 1, GRAY);
        if (!selected.authors.isEmpty()) {
            drawString(font(), shortened("By " + selected.authors, titleWidth()), x, y + LINE * 2 + 1, GRAY);
        }
    }

    private void drawDetails() {
        clip(info);
        int y = info.y + 2 - info.offset;
        for (Line line : details) {
            if (y > info.y - LINE && y < info.y + info.height) {
                drawString(font(), line.text(), info.x + PAD, y, line.color());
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
