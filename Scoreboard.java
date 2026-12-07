import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JComponent;

/**
 * The running series score: three cells, for the two players and the drawn
 * games, with a flash on the cell that just changed.
 *
 * It holds no game state of its own. The interface pushes the names and the
 * counts in with setLabels and setScores, and calls bump when a cell changes.
 */
final class Scoreboard extends JComponent implements Animated {
    private static final long serialVersionUID = 1L;

    /** 1 right after a cell changed, fading back to 0. */
    private final double[] flash = new double[3];

    private String[] names = {"X", "DRAWS", "O"};
    private int[] counts = new int[3];

    Scoreboard() {
        setPreferredSize(new Dimension(340, 56));
    }

    /** Who the three cells stand for: the first player, the draws, the second player. */
    void setLabels(String[] labels) {
        names = labels.clone();
    }

    void setScores(int winsX, int draws, int winsO) {
        counts = new int[] {winsX, draws, winsO};
    }

    void bump(int cell) {
        flash[cell] = 1;
    }

    @Override
    public void advance(double dt) {
        for (int i = 0; i < flash.length; i++) {
            if (flash[i] > 0) {
                flash[i] = Math.max(0, flash[i] - dt / 0.8);
            }
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,
                RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        Insets inset = getInsets();
        int left = inset.left;
        int top = inset.top;
        int width = getWidth() - inset.left - inset.right;
        int height = getHeight() - inset.top - inset.bottom;
        int gap = 10;
        int cellWidth = (width - 2 * gap) / 3;

        Color[] tints = {Theme.X_COLOUR, Theme.TEXT, Theme.O_COLOUR};

        for (int i = 0; i < 3; i++) {
            int x = left + i * (cellWidth + gap);
            double lit = flash[i];
            RoundRectangle2D cell = new RoundRectangle2D.Double(x, top, cellWidth, height, 14, 14);

            g.setColor(Theme.blend(Theme.SQUARE_FILL, tints[i], 0.08 + 0.26 * lit));
            g.fill(cell);
            g.setStroke(new BasicStroke(1.2f));
            g.setColor(Theme.blend(Theme.SQUARE_EDGE, tints[i], 0.15 + 0.55 * lit));
            g.draw(cell);

            g.setFont(Theme.SCORE_NAME_FONT);
            g.setColor(Theme.MUTED);
            FontMetrics nameSize = g.getFontMetrics();
            g.drawString(names[i], x + (cellWidth - nameSize.stringWidth(names[i])) / 2, top + 16);

            // The number grows for a moment when it changes.
            String count = String.valueOf(counts[i]);
            g.setFont(Theme.SCORE_COUNT_FONT);
            FontMetrics countSize = g.getFontMetrics();
            Graphics2D gc = (Graphics2D) g.create();
            gc.translate(x + cellWidth / 2.0, top + height - 10.0);
            gc.scale(1 + 0.32 * lit, 1 + 0.32 * lit);
            gc.setColor(Theme.blend(tints[i], Color.WHITE, 0.5 * lit));
            gc.drawString(count, -countSize.stringWidth(count) / 2f, 0f);
            gc.dispose();
        }
        g.dispose();
    }
}
