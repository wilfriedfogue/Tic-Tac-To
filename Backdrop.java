import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;

import javax.swing.JPanel;

/**
 * The window's content pane: a vertical gradient with a few soft coloured
 * clouds drifting slowly behind the game.
 *
 * It keeps its own clock, advanced by the ticker, so nothing else has to track
 * how long the background has been drifting.
 */
final class Backdrop extends JPanel implements Animated {
    private static final long serialVersionUID = 1L;

    private final transient Cloud[] clouds = {
        new Cloud(new Color(0x3B6FD4), 230, 70, 0.13, 0.09, 0.0, 0.0, 0.42, 0.34),
        new Cloud(new Color(0xD4663B), 200, 55, 0.10, 0.15, 2.1, 1.3, 0.38, 0.40),
        new Cloud(new Color(0x6A3BD4), 260, 48, 0.07, 0.11, 4.2, 3.0, 0.45, 0.30)
    };

    private double clock;

    Backdrop() {
        setOpaque(true);
    }

    @Override
    public void advance(double dt) {
        clock += dt;
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        int w = getWidth();
        int h = getHeight();
        g.setPaint(new GradientPaint(0, 0, Theme.BG_TOP, 0, h, Theme.BG_BOTTOM));
        g.fillRect(0, 0, w, h);
        for (Cloud cloud : clouds) {
            cloud.paint(g, w, h, clock);
        }
        g.dispose();
    }

    /** A soft coloured cloud that wanders slowly behind the game. */
    private static final class Cloud {
        private final BufferedImage image;
        private final double speedX;
        private final double speedY;
        private final double phaseX;
        private final double phaseY;
        private final double spreadX;
        private final double spreadY;

        Cloud(Color colour, int radius, int alpha,
              double speedX, double speedY, double phaseX, double phaseY,
              double spreadX, double spreadY) {
            this.speedX = speedX;
            this.speedY = speedY;
            this.phaseX = phaseX;
            this.phaseY = phaseY;
            this.spreadX = spreadX;
            this.spreadY = spreadY;
            this.image = render(colour, radius, alpha);
        }

        /** Drawn once into an image, so each frame is only a blit. */
        private static BufferedImage render(Color colour, int radius, int alpha) {
            BufferedImage img = new BufferedImage(radius * 2, radius * 2, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setPaint(new RadialGradientPaint(
                    new Point2D.Float(radius, radius), radius,
                    new float[] {0f, 1f},
                    new Color[] {
                        new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), alpha),
                        new Color(colour.getRed(), colour.getGreen(), colour.getBlue(), 0)
                    }));
            g.fillOval(0, 0, radius * 2, radius * 2);
            g.dispose();
            return img;
        }

        void paint(Graphics2D g, int width, int height, double clock) {
            double x = width  * (0.5 + spreadX * Math.sin(clock * speedX + phaseX));
            double y = height * (0.5 + spreadY * Math.cos(clock * speedY + phaseY));
            g.drawImage(image, (int) (x - image.getWidth() / 2.0),
                               (int) (y - image.getHeight() / 2.0), null);
        }
    }
}
