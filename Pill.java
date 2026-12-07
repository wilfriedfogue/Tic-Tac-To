import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.RoundRectangle2D;

import javax.swing.BorderFactory;
import javax.swing.JButton;

/** A rounded button that warms up under the pointer. */
final class Pill extends JButton implements Animated {
    private static final long serialVersionUID = 1L;

    private double hover;
    private boolean pointerInside;

    Pill(String text) {
        super(text);
        setFont(Theme.BUTTON_FONT);
        setForeground(Theme.TEXT);
        setFocusPainted(false);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 20, 10, 20));
        setCursor(new Cursor(Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                pointerInside = true;
            }

            @Override
            public void mouseExited(MouseEvent e) {
                pointerInside = false;
            }
        });
    }

    @Override
    public void advance(double dt) {
        hover += ((pointerInside ? 1 : 0) - hover) * Math.min(1, dt * 14);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setColor(Theme.blend(Theme.ACCENT, Theme.ACCENT_HI, hover));
        g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
        g.dispose();
        super.paintComponent(graphics);
    }
}
