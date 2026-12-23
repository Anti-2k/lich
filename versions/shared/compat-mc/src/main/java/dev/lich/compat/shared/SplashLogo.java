package dev.lich.compat.shared;

import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.GL11;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Lich's skull in the bottom left corner of Forge's loading screen, across from Forge's logo. Called on FML's splash thread
 * by the class {@link SplashPatch} changes; an error here would make FML turn its loading screen off, so a logo that can't be
 * read is left out.
 */
public final class SplashLogo {
    private static final int SCALE = 3;
    private static final int MARGIN = 8;

    /** The skull: a pixel row's stretch from {@code left} to {@code right}. */
    record Run(int left, int right, int y) {
    }

    /** Loaded on the first frame. */
    private static final class Skull {
        static final int SIZE;
        static final List<Run> RUNS;

        static {
            int size = 0;
            List<Run> runs = List.of();
            try (InputStream in = SplashLogo.class.getClassLoader().getResourceAsStream("assets/lich/logo.png")) {
                BufferedImage image = in == null ? null : ImageIO.read(in);
                if (image != null) {
                    size = image.getHeight();
                    runs = runs(image);
                }
            } catch (IOException | RuntimeException e) {
                LogManager.getLogger("Lich").warn("No Lich logo on the loading screen", e);
            }
            SIZE = size;
            RUNS = runs;
        }
    }

    private SplashLogo() {
    }

    /** The logo's white pixels, which are the skull; the rest is its background. */
    static List<Run> runs(BufferedImage image) {
        List<Run> runs = new ArrayList<>();
        for (int y = 0; y < image.getHeight(); y++) {
            int start = -1;
            for (int x = 0; x <= image.getWidth(); x++) {
                boolean skull = x < image.getWidth() && image.getRGB(x, y) == 0xFFFFFFFF;
                if (skull && start < 0) {
                    start = x;
                } else if (!skull && start >= 0) {
                    runs.add(new Run(start, x, y));
                    start = -1;
                }
            }
        }
        return runs;
    }

    /**
     * Draws the skull in {@code color}, the screen's text color. FML's coordinates have the middle of the window at 320, 240,
     * and it has textures off at this point.
     */
    public static void draw(int width, int height, int color) {
        int left = 320 - width / 2 + MARGIN;
        int bottom = 240 + height / 2 - MARGIN;
        GL11.glColor3ub((byte) (color >> 16), (byte) (color >> 8), (byte) color);
        GL11.glLoadIdentity();
        GL11.glTranslatef(left, bottom - Skull.SIZE * SCALE, 0);
        GL11.glScalef(SCALE, SCALE, 1);
        GL11.glBegin(GL11.GL_QUADS);
        for (Run run : Skull.RUNS) {
            GL11.glVertex2f(run.left(), run.y());
            GL11.glVertex2f(run.left(), run.y() + 1);
            GL11.glVertex2f(run.right(), run.y() + 1);
            GL11.glVertex2f(run.right(), run.y());
        }
        GL11.glEnd();
    }
}
