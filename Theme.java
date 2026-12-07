import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * How the game looks: the palette, the fonts, and the small helpers that every
 * painted component and every screen shares.
 *
 * The whole look can be retuned from here; nothing else hard-codes a colour.
 */
final class Theme {

    private Theme() {
    }

    // ---- palette ---------------------------------------------------------
    static final Color BG_TOP      = new Color(0x0E0E1A);
    static final Color BG_BOTTOM   = new Color(0x1C1C32);
    static final Color SQUARE_FILL = new Color(0x24243A);
    static final Color SQUARE_EDGE = new Color(0x343454);
    static final Color HOVER_FILL  = new Color(0x343457);
    static final Color WIN_FILL    = new Color(0x2C6B4E);
    static final Color WIN_EDGE    = new Color(0x56C892);
    static final Color TEXT        = new Color(0xECECF2);
    static final Color MUTED       = new Color(0x9A9AB4);
    static final Color ACCENT      = new Color(0x45456B);
    static final Color ACCENT_HI   = new Color(0x61618F);
    static final Color X_COLOUR    = new Color(0x79B8FF);
    static final Color O_COLOUR    = new Color(0xFF9F7A);
    static final Color STRIKE      = new Color(0xF4F4FF);

    // ---- fonts -----------------------------------------------------------
    static final Font STATUS_FONT  = new Font("SansSerif", Font.BOLD, 20);
    static final Font INFO_FONT    = new Font("SansSerif", Font.PLAIN, 13);
    static final Font TITLE_FONT   = new Font("SansSerif", Font.BOLD, 32);
    static final Font BUTTON_FONT  = new Font("SansSerif", Font.PLAIN, 15);
    static final Font SECTION_FONT = new Font("SansSerif", Font.BOLD, 14);
    static final Font SCORE_NAME_FONT  = new Font("SansSerif", Font.BOLD, 11);
    static final Font SCORE_COUNT_FONT = new Font("SansSerif", Font.BOLD, 24);

    // ---- drawing helpers -------------------------------------------------
    /** Slows down at the end, so movement never stops abruptly. */
    static double ease(double t) {
        double clamped = Math.max(0, Math.min(1, t));
        return 1 - Math.pow(1 - clamped, 3);
    }

    static Color blend(Color from, Color to, double amount) {
        double a = Math.max(0, Math.min(1, amount));
        return new Color(
                (int) Math.round(from.getRed()   + (to.getRed()   - from.getRed())   * a),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * a),
                (int) Math.round(from.getBlue()  + (to.getBlue()  - from.getBlue())  * a));
    }

    // ---- widget helpers --------------------------------------------------
    static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(INFO_FONT);
        l.setForeground(MUTED);
        return l;
    }

    static JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(SECTION_FONT);
        l.setForeground(TEXT);
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        return l;
    }

    static void styleField(JComponent field) {
        field.setFont(INFO_FONT);
        field.setForeground(TEXT);
        field.setBackground(SQUARE_FILL);
        field.setBorder(BorderFactory.createLineBorder(SQUARE_EDGE));
        if (field instanceof JComboBox<?> box) {
            box.setFocusable(false);
        }
    }

    static JPanel transparentColumn() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    static JPanel row(JComponent... items) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.CENTER_ALIGNMENT);
        for (JComponent item : items) {
            panel.add(item);
        }
        return panel;
    }

    static JPanel centre(JComponent item) {
        return row(item);
    }
}
