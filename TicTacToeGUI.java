import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.RadialGradientPaint;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

/**
 * Swing front end for Tic Tac Toe, played on this machine:
 *
 *   - Against the computer (Easy / Medium / Hard)
 *   - Both sides yourself: you place X and O in turn
 *
 * Everything is drawn by hand on a slowly drifting background, and a single
 * 60 fps ticker advances every animation: the marks draw themselves stroke by
 * stroke, squares light up under the pointer, and the winning line is struck
 * through.
 *
 * The rules live in TTT (TTT.java); the computer opponent is the nested
 * ComputerPlayer class at the bottom of this file.
 *
 * Compile : javac -d out TicTacToeGUI.java TTT.java
 * Run     : java -cp out TicTacToeGUI
 */
public class TicTacToeGUI {

    // ---- palette and fonts ----------------------------------------------
    private static final Color BG_TOP      = new Color(0x0E0E1A);
    private static final Color BG_BOTTOM   = new Color(0x1C1C32);
    private static final Color SQUARE_FILL = new Color(0x24243A);
    private static final Color SQUARE_EDGE = new Color(0x343454);
    private static final Color HOVER_FILL  = new Color(0x343457);
    private static final Color WIN_FILL    = new Color(0x2C6B4E);
    private static final Color WIN_EDGE    = new Color(0x56C892);
    private static final Color TEXT        = new Color(0xECECF2);
    private static final Color MUTED       = new Color(0x9A9AB4);
    private static final Color ACCENT      = new Color(0x45456B);
    private static final Color ACCENT_HI   = new Color(0x61618F);
    private static final Color X_COLOUR    = new Color(0x79B8FF);
    private static final Color O_COLOUR    = new Color(0xFF9F7A);
    private static final Color STRIKE      = new Color(0xF4F4FF);

    private static final Font STATUS_FONT = new Font("SansSerif", Font.BOLD, 20);
    private static final Font INFO_FONT   = new Font("SansSerif", Font.PLAIN, 13);
    private static final Font TITLE_FONT  = new Font("SansSerif", Font.BOLD, 32);
    private static final Font BUTTON_FONT = new Font("SansSerif", Font.PLAIN, 15);
    private static final Font SCORE_NAME_FONT  = new Font("SansSerif", Font.BOLD, 11);
    private static final Font SCORE_COUNT_FONT = new Font("SansSerif", Font.BOLD, 24);

    /** COMPUTER: the computer answers you. BOTH_SIDES: you place both marks. */
    private enum Mode { COMPUTER, BOTH_SIDES }

    /** Anything the ticker moves forward, frame by frame. */
    private interface Animated {
        void advance(double dt);
    }

    // ---- state -----------------------------------------------------------
    private TTT game = new TTT();
    private boolean gameOver = false;
    private Mode mode = Mode.COMPUTER;

    /** Null in BOTH_SIDES mode. */
    private ComputerPlayer computer;
    private int humanMark = TTT.X;
    private boolean computerThinking = false;
    /** The pending computer move, so it can be cancelled. */
    private Timer computerTimer;

    /** Games won since this series started. Kept across New game. */
    private int winsX;
    private int winsO;
    private int draws;

    // ---- animation -------------------------------------------------------
    private final List<Animated> animated = new ArrayList<>();
    private final Background background = new Background();
    private double clock;
    private long lastTick = System.nanoTime();
    /** The line to strike through, and how much of it is drawn (0 to 1). */
    private int[] winLine;
    private double strike;

    // ---- widgets ---------------------------------------------------------
    private final Square[] squares = new Square[9];
    private final BoardGrid grid = new BoardGrid();
    private final Scoreboard scoreboard = new Scoreboard();
    private final JLabel status = new JLabel("", SwingConstants.CENTER);
    private final JLabel info   = new JLabel("", SwingConstants.CENTER);
    private final JPanel cards = new JPanel(new CardLayout());
    private JFrame window;

    // Menu inputs.
    private final JComboBox<ComputerPlayer.Level> levelBox =
            new JComboBox<>(ComputerPlayer.Level.values());
    private final JComboBox<String> markBox = new JComboBox<>(new String[] {"X (first)", "O (second)"});

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new TicTacToeGUI().show());
    }

    // ---- window ----------------------------------------------------------
    private void show() {
        window = new JFrame("Tic Tac Toe");
        window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

        cards.setOpaque(false);
        cards.add(buildMenu(), "menu");
        cards.add(buildBoard(), "game");

        background.setLayout(new BorderLayout());
        background.add(cards, BorderLayout.CENTER);

        window.setContentPane(background);
        window.pack();
        window.setLocationRelativeTo(null);
        window.setResizable(false);
        window.setVisible(true);

        Timer ticker = new Timer(16, e -> tick());
        ticker.start();
    }

    /** One animation frame: advance everything by the time that really passed. */
    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastTick) / 1_000_000_000.0);
        lastTick = now;
        clock += dt;
        for (Animated item : animated) {
            item.advance(dt);
        }
        if (winLine != null && strike < 1) {
            strike = Math.min(1, strike + dt * 1.7);
        }
        background.repaint();
    }

    private JPanel buildMenu() {
        JPanel menu = transparentColumn();
        menu.setBorder(BorderFactory.createEmptyBorder(28, 34, 28, 34));

        JLabel title = new JLabel("TIC TAC TOE", SwingConstants.CENTER);
        title.setFont(TITLE_FONT);
        title.setForeground(TEXT);
        menu.add(centre(title));
        menu.add(Box.createVerticalStrut(4));

        JLabel subtitle = new JLabel("Choose how you want to play", SwingConstants.CENTER);
        subtitle.setFont(INFO_FONT);
        subtitle.setForeground(MUTED);
        menu.add(centre(subtitle));
        menu.add(Box.createVerticalStrut(24));

        // Computer game.
        menu.add(sectionLabel("Against the computer"));
        levelBox.setSelectedItem(ComputerPlayer.Level.MEDIUM);
        styleField(levelBox);
        styleField(markBox);
        menu.add(row(label("Difficulty"), levelBox, label("You play"), markBox));
        JButton playComputer = button("Play against the computer");
        playComputer.addActionListener(e -> startComputerGame());
        menu.add(row(playComputer));
        menu.add(Box.createVerticalStrut(18));

        // No computer: you place both marks, turn by turn.
        menu.add(sectionLabel("Play both sides yourself"));
        JButton playBoth = button("Play X and O myself");
        playBoth.addActionListener(e -> startBothSidesGame());
        menu.add(row(playBoth));

        return menu;
    }

    private JPanel buildBoard() {
        status.setFont(STATUS_FONT);
        status.setForeground(TEXT);
        status.setBorder(BorderFactory.createEmptyBorder(18, 10, 2, 10));

        info.setFont(INFO_FONT);
        info.setForeground(MUTED);
        info.setBorder(BorderFactory.createEmptyBorder(0, 10, 10, 10));

        scoreboard.setBorder(BorderFactory.createEmptyBorder(4, 18, 6, 18));
        animated.add(scoreboard);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.add(status, BorderLayout.NORTH);
        header.add(info, BorderLayout.CENTER);
        header.add(scoreboard, BorderLayout.SOUTH);

        grid.setBorder(BorderFactory.createEmptyBorder(10, 18, 18, 18));
        for (int i = 0; i < 9; i++) {
            squares[i] = new Square(i);
            animated.add(squares[i]);
            grid.add(squares[i]);
        }

        JButton newGameButton = button("New game");
        newGameButton.addActionListener(e -> newGame());
        JButton menuButton = button("Back to menu");
        menuButton.addActionListener(e -> backToMenu());

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 0));
        footer.setOpaque(false);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 0, 18, 0));
        footer.add(newGameButton);
        footer.add(menuButton);

        JPanel board = new JPanel(new BorderLayout());
        board.setOpaque(false);
        board.add(header, BorderLayout.NORTH);
        board.add(grid, BorderLayout.CENTER);
        board.add(footer, BorderLayout.SOUTH);
        return board;
    }

    // ---- starting a game -------------------------------------------------
    private void startComputerGame() {
        mode = Mode.COMPUTER;
        resetScores();
        computer = new ComputerPlayer((ComputerPlayer.Level) levelBox.getSelectedItem());
        humanMark = markBox.getSelectedIndex() == 0 ? TTT.X : TTT.O;
        info.setText("You are " + TTT.symbol(humanMark)
                + " - computer on " + computer.level() + " difficulty");
        openBoard();
        newGame();
    }

    private void startBothSidesGame() {
        cancelComputerMove();
        mode = Mode.BOTH_SIDES;
        resetScores();
        computer = null;
        info.setText("You place both marks - X starts");
        openBoard();
        newGame();
    }

    private void openBoard() {
        ((CardLayout) cards.getLayout()).show(cards, "game");
    }

    private void backToMenu() {
        cancelComputerMove();
        computer = null;
        info.setText("");
        ((CardLayout) cards.getLayout()).show(cards, "menu");
    }

    /** Starts a fresh board. */
    private void newGame() {
        cancelComputerMove();
        game = new TTT();
        gameOver = false;
        winLine = null;
        strike = 0;
        for (Square square : squares) {
            square.reset();
        }
        refresh();
        if (mode == Mode.COMPUTER && game.turn != humanMark) {
            scheduleComputerMove();
        }
    }

    // ---- playing ---------------------------------------------------------
    /** True when the player is allowed to click that square right now. */
    private boolean isPlayable(int position) {
        if (gameOver || computerThinking || game.board[position] != TTT.EMPTY) {
            return false;
        }
        return mode == Mode.BOTH_SIDES || game.turn == humanMark;
    }

    private void play(int position) {
        if (!isPlayable(position) || !game.makeMove(position)) {
            return;
        }
        refresh();
        if (!finishIfOver() && mode == Mode.COMPUTER) {
            scheduleComputerMove();
        }
    }

    private void scheduleComputerMove() {
        cancelComputerMove();
        if (gameOver || computer == null) {
            return;
        }
        computerThinking = true;
        refresh();
        // A short pause so the computer's move does not appear in the same instant.
        computerTimer = new Timer(350, e -> {
            computerTimer = null;
            computerThinking = false;
            // The board may have changed while we waited: a new game, another
            // mode, or a return to the menu. Only play if it is still our turn.
            if (gameOver || computer == null || game.turn == humanMark) {
                return;
            }
            int move = computer.chooseMove(game);
            if (move >= 0 && game.makeMove(move)) {
                refresh();
                finishIfOver();
            }
        });
        computerTimer.setRepeats(false);
        computerTimer.start();
    }

    /** Drops a computer move that has been scheduled but not played yet. */
    private void cancelComputerMove() {
        if (computerTimer != null) {
            computerTimer.stop();
            computerTimer = null;
        }
        computerThinking = false;
    }

    /** Ends the game if it is decided. Returns true when it is. */
    private boolean finishIfOver() {
        int winner = game.threeInARow();
        if (winner != TTT.EMPTY) {
            gameOver = true;
            winLine = game.winningLine();
            strike = 0;
            for (int position : winLine) {
                squares[position].setWinning(true);
            }
            if (winner == TTT.X) {
                winsX++;
                scoreboard.bump(0);
            } else {
                winsO++;
                scoreboard.bump(2);
            }
            status.setText(winnerMessage(winner));
            return true;
        }
        if (game.isFull()) {
            gameOver = true;
            draws++;
            scoreboard.bump(1);
            status.setText("It's a draw!");
            return true;
        }
        return false;
    }

    private String winnerMessage(int winner) {
        if (mode == Mode.BOTH_SIDES) {
            return TTT.symbol(winner) + " wins!";
        }
        return winner == humanMark ? "You win!" : "The computer wins!";
    }

    /** Who the three score cells stand for. Depends on the mode. */
    private String[] scoreLabels() {
        if (mode == Mode.BOTH_SIDES) {
            return new String[] {"X", "DRAWS", "O"};
        }
        return humanMark == TTT.X
                ? new String[] {"YOU (X)", "DRAWS", "COMPUTER (O)"}
                : new String[] {"COMPUTER (X)", "DRAWS", "YOU (O)"};
    }

    /** Scores count a whole series, so only a new series clears them. */
    private void resetScores() {
        winsX = 0;
        winsO = 0;
        draws = 0;
    }

    // ---- display ---------------------------------------------------------
    private void refresh() {
        for (int i = 0; i < 9; i++) {
            squares[i].setMark(game.board[i]);
        }
        if (gameOver) {
            return;
        }
        status.setText(currentTurnMessage());
    }

    private String currentTurnMessage() {
        if (mode == Mode.BOTH_SIDES) {
            return TTT.symbol(game.turn) + " to play";
        }
        return computerThinking || game.turn != humanMark
                ? "The computer is thinking..."
                : "Your turn (" + TTT.symbol(humanMark) + ")";
    }

    // ---- the drifting background ----------------------------------------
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

    private final class Background extends JPanel {
        private static final long serialVersionUID = 1L;

        private final transient Cloud[] clouds = {
            new Cloud(new Color(0x3B6FD4), 230, 70, 0.13, 0.09, 0.0, 0.0, 0.42, 0.34),
            new Cloud(new Color(0xD4663B), 200, 55, 0.10, 0.15, 2.1, 1.3, 0.38, 0.40),
            new Cloud(new Color(0x6A3BD4), 260, 48, 0.07, 0.11, 4.2, 3.0, 0.45, 0.30)
        };

        Background() {
            setOpaque(true);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            int w = getWidth();
            int h = getHeight();
            g.setPaint(new GradientPaint(0, 0, BG_TOP, 0, h, BG_BOTTOM));
            g.fillRect(0, 0, w, h);
            for (Cloud cloud : clouds) {
                cloud.paint(g, w, h, clock);
            }
            g.dispose();
        }
    }

    // ---- the board -------------------------------------------------------
    /** The 3x3 grid, plus the line struck through the winning squares. */
    private final class BoardGrid extends JPanel {
        private static final long serialVersionUID = 1L;

        BoardGrid() {
            super(new GridLayout(3, 3, 10, 10));
            setOpaque(false);
        }

        @Override
        public void paint(Graphics graphics) {
            super.paint(graphics);          // the nine squares first
            if (winLine == null || strike <= 0) {
                return;
            }
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            Rectangle from = squares[winLine[0]].getBounds();
            Rectangle to   = squares[winLine[2]].getBounds();
            double x1 = from.getCenterX();
            double y1 = from.getCenterY();
            double x2 = to.getCenterX();
            double y2 = to.getCenterY();
            double length = Math.hypot(x2 - x1, y2 - y1);
            double overshoot = 22;
            double ux = (x2 - x1) / length;
            double uy = (y2 - y1) / length;
            x1 -= ux * overshoot;
            y1 -= uy * overshoot;
            x2 += ux * overshoot;
            y2 += uy * overshoot;

            double t = ease(strike);
            Line2D line = new Line2D.Double(x1, y1, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t);

            g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(WIN_EDGE.getRed(), WIN_EDGE.getGreen(), WIN_EDGE.getBlue(), 70));
            g.draw(line);                   // glow
            g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(STRIKE);
            g.draw(line);
            g.dispose();
        }
    }

    /** One square: its own hover, mark and win animations. */
    private final class Square extends JComponent implements Animated {
        private static final long serialVersionUID = 1L;

        private final int index;
        private int mark = TTT.EMPTY;
        private double appear;          // how much of the mark is drawn
        private double hover;
        private double win;
        private boolean winning;
        private boolean pointerInside;

        Square(int index) {
            this.index = index;
            setPreferredSize(new Dimension(112, 112));
            setCursor(new Cursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override
                public void mousePressed(MouseEvent e) {
                    play(index);
                }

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

        void setMark(int value) {
            if (value != mark) {
                mark = value;
                appear = 0;             // draw the new mark from nothing
            }
        }

        void setWinning(boolean value) {
            winning = value;
        }

        void reset() {
            mark = TTT.EMPTY;
            appear = 0;
            win = 0;
            winning = false;
        }

        @Override
        public void advance(double dt) {
            double hoverTarget = pointerInside && isPlayable(index) ? 1 : 0;
            hover += (hoverTarget - hover) * Math.min(1, dt * 14);
            win += ((winning ? 1 : 0) - win) * Math.min(1, dt * 7);
            if (mark != TTT.EMPTY && appear < 1) {
                appear = Math.min(1, appear + dt / 0.34);
            }
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);

            int w = getWidth();
            int h = getHeight();
            double lift = hover * 2;        // the square rises a little under the pointer
            RoundRectangle2D shape = new RoundRectangle2D.Double(
                    1.5, 1.5 - lift, w - 3, h - 3, 20, 20);

            g.setColor(blend(blend(SQUARE_FILL, HOVER_FILL, hover), WIN_FILL, win));
            g.fill(shape);
            g.setStroke(new BasicStroke(1.5f));
            g.setColor(blend(SQUARE_EDGE, WIN_EDGE, win));
            g.draw(shape);

            if (mark != TTT.EMPTY) {
                g.translate(0, -lift);
                paintMark(g, w, h);
            }
            g.dispose();
        }

        /** Draws X stroke by stroke, or O as a sweeping arc. */
        private void paintMark(Graphics2D g, int w, int h) {
            double t = ease(appear);
            double pad = w * 0.27;
            double size = w - 2 * pad;

            double scale = 0.9 + 0.1 * t;   // a small pop as it lands
            g.translate(w / 2.0, h / 2.0);
            g.scale(scale, scale);
            g.translate(-w / 2.0, -h / 2.0);

            g.setStroke(new BasicStroke((float) Math.max(7, w * 0.085),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            if (mark == TTT.X) {
                g.setColor(X_COLOUR);
                double first = Math.min(1, t / 0.5);
                g.draw(new Line2D.Double(pad, pad, pad + size * first, pad + size * first));
                double second = Math.max(0, (t - 0.5) / 0.5);
                if (second > 0) {
                    g.draw(new Line2D.Double(w - pad, pad,
                            w - pad - size * second, pad + size * second));
                }
            } else {
                g.setColor(O_COLOUR);
                g.draw(new Arc2D.Double(pad, pad, size, size, 90, -360 * t, Arc2D.OPEN));
            }
        }
    }

    /** The two players and the drawn games, with a flash on the cell that moved. */
    private final class Scoreboard extends JComponent implements Animated {
        private static final long serialVersionUID = 1L;

        /** 1 right after a cell changed, fading back to 0. */
        private final double[] flash = new double[3];

        Scoreboard() {
            setPreferredSize(new Dimension(340, 56));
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

            String[] names = scoreLabels();
            int[] counts = {winsX, draws, winsO};
            Color[] tints = {X_COLOUR, TEXT, O_COLOUR};

            for (int i = 0; i < 3; i++) {
                int x = left + i * (cellWidth + gap);
                double lit = flash[i];
                RoundRectangle2D cell = new RoundRectangle2D.Double(x, top, cellWidth, height, 14, 14);

                g.setColor(blend(SQUARE_FILL, tints[i], 0.08 + 0.26 * lit));
                g.fill(cell);
                g.setStroke(new BasicStroke(1.2f));
                g.setColor(blend(SQUARE_EDGE, tints[i], 0.15 + 0.55 * lit));
                g.draw(cell);

                g.setFont(SCORE_NAME_FONT);
                g.setColor(MUTED);
                FontMetrics nameSize = g.getFontMetrics();
                g.drawString(names[i], x + (cellWidth - nameSize.stringWidth(names[i])) / 2, top + 16);

                // The number grows for a moment when it changes.
                String count = String.valueOf(counts[i]);
                g.setFont(SCORE_COUNT_FONT);
                FontMetrics countSize = g.getFontMetrics();
                Graphics2D gc = (Graphics2D) g.create();
                gc.translate(x + cellWidth / 2.0, top + height - 10.0);
                gc.scale(1 + 0.32 * lit, 1 + 0.32 * lit);
                gc.setColor(blend(tints[i], Color.WHITE, 0.5 * lit));
                gc.drawString(count, -countSize.stringWidth(count) / 2f, 0f);
                gc.dispose();
            }
            g.dispose();
        }
    }

    /** A rounded button that warms up under the pointer. */
    private final class Pill extends JButton implements Animated {
        private static final long serialVersionUID = 1L;

        private double hover;
        private boolean pointerInside;

        Pill(String text) {
            super(text);
            setFont(BUTTON_FONT);
            setForeground(TEXT);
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
            g.setColor(blend(ACCENT, ACCENT_HI, hover));
            g.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), 16, 16));
            g.dispose();
            super.paintComponent(graphics);
        }
    }

    // ---- small helpers ---------------------------------------------------
    /** Slows down at the end, so movement never stops abruptly. */
    private static double ease(double t) {
        double clamped = Math.max(0, Math.min(1, t));
        return 1 - Math.pow(1 - clamped, 3);
    }

    private static Color blend(Color from, Color to, double amount) {
        double a = Math.max(0, Math.min(1, amount));
        return new Color(
                (int) Math.round(from.getRed()   + (to.getRed()   - from.getRed())   * a),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * a),
                (int) Math.round(from.getBlue()  + (to.getBlue()  - from.getBlue())  * a));
    }

    private JButton button(String text) {
        Pill pill = new Pill(text);
        animated.add(pill);
        return pill;
    }

    private static JLabel label(String text) {
        JLabel l = new JLabel(text);
        l.setFont(INFO_FONT);
        l.setForeground(MUTED);
        return l;
    }

    private static JLabel sectionLabel(String text) {
        JLabel l = new JLabel(text);
        l.setFont(new Font("SansSerif", Font.BOLD, 14));
        l.setForeground(TEXT);
        l.setAlignmentX(Component.CENTER_ALIGNMENT);
        return l;
    }

    private static void styleField(JComponent field) {
        field.setFont(INFO_FONT);
        field.setForeground(TEXT);
        field.setBackground(SQUARE_FILL);
        field.setBorder(BorderFactory.createLineBorder(SQUARE_EDGE));
        if (field instanceof JComboBox<?> box) {
            box.setFocusable(false);
        }
    }

    private static JPanel transparentColumn() {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        return panel;
    }

    private static JPanel row(JComponent... items) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 6));
        panel.setOpaque(false);
        panel.setAlignmentX(Component.CENTER_ALIGNMENT);
        for (JComponent item : items) {
            panel.add(item);
        }
        return panel;
    }

    private static JPanel centre(JComponent item) {
        return row(item);
    }

    /**
     * The computer opponent.
     *
     * HARD uses a full minimax search, so it can never be beaten.
     * MEDIUM plays the best move most of the time.
     * EASY plays at random.
     */
    private static final class ComputerPlayer {

        enum Level {
            EASY("Easy"), MEDIUM("Medium"), HARD("Hard");

            private final String label;

            Level(String label) {
                this.label = label;
            }

            @Override
            public String toString() {
                return label;
            }
        }

        private static final int WIN_SCORE = 10;

        private final Level level;
        private final Random random = new Random();

        ComputerPlayer(Level level) {
            this.level = level;
        }

        Level level() {
            return level;
        }

        /** Picks a square for the player whose turn it is, or -1 if the board is full. */
        int chooseMove(TTT game) {
            List<Integer> free = freeSquares(game);
            if (free.isEmpty()) {
                return -1;
            }
            boolean playBest = switch (level) {
                case EASY -> false;
                case MEDIUM -> random.nextInt(100) < 70;
                case HARD -> true;
            };
            if (!playBest) {
                return free.get(random.nextInt(free.size()));
            }
            return bestMove(game, free);
        }

        private int bestMove(TTT game, List<Integer> free) {
            int me = game.turn;
            int bestScore = Integer.MIN_VALUE;
            List<Integer> bestMoves = new ArrayList<>();

            for (int pos : free) {
                game.makeMove(pos);
                int score = minimax(game, me, 1, Integer.MIN_VALUE, Integer.MAX_VALUE);
                game.undoMove(pos);

                if (score > bestScore) {
                    bestScore = score;
                    bestMoves.clear();
                    bestMoves.add(pos);
                } else if (score == bestScore) {
                    bestMoves.add(pos);
                }
            }
            // Several moves are equally good: pick one at random so games vary.
            return bestMoves.get(random.nextInt(bestMoves.size()));
        }

        /**
         * Scores the position from the point of view of {@code me}.
         * Shallower wins and later losses score higher, so the computer
         * finishes a won game quickly and stalls a lost one.
         */
        private int minimax(TTT game, int me, int depth, int alpha, int beta) {
            int winner = game.threeInARow();
            if (winner != TTT.EMPTY) {
                return winner == me ? WIN_SCORE - depth : depth - WIN_SCORE;
            }
            if (game.isFull()) {
                return 0;
            }

            boolean maximizing = game.turn == me;
            int best = maximizing ? Integer.MIN_VALUE : Integer.MAX_VALUE;

            for (int pos = 0; pos < game.board.length; pos++) {
                if (game.board[pos] != TTT.EMPTY) {
                    continue;
                }
                game.makeMove(pos);
                int score = minimax(game, me, depth + 1, alpha, beta);
                game.undoMove(pos);

                if (maximizing) {
                    best = Math.max(best, score);
                    alpha = Math.max(alpha, best);
                } else {
                    best = Math.min(best, score);
                    beta = Math.min(beta, best);
                }
                if (beta <= alpha) {
                    break;
                }
            }
            return best;
        }

        private static List<Integer> freeSquares(TTT game) {
            List<Integer> free = new ArrayList<>();
            for (int i = 0; i < game.board.length; i++) {
                if (game.board[i] == TTT.EMPTY) {
                    free.add(i);
                }
            }
            return free;
        }
    }
}
