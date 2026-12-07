import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Line2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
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
 * Compile : javac -d out *.java
 * Run     : java -cp out TicTacToeGUI
 */
public class TicTacToeGUI {

    /** COMPUTER: the computer answers you. BOTH_SIDES: you place both marks. */
    private enum Mode { COMPUTER, BOTH_SIDES }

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
    private final Backdrop backdrop = new Backdrop();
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

        animated.add(backdrop);
        backdrop.setLayout(new BorderLayout());
        backdrop.add(cards, BorderLayout.CENTER);

        window.setContentPane(backdrop);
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
        for (Animated item : animated) {
            item.advance(dt);
        }
        if (winLine != null && strike < 1) {
            strike = Math.min(1, strike + dt * 1.7);
        }
        backdrop.repaint();
    }

    private JPanel buildMenu() {
        JPanel menu = Theme.transparentColumn();
        menu.setBorder(BorderFactory.createEmptyBorder(28, 34, 28, 34));

        JLabel title = new JLabel("TIC TAC TOE", SwingConstants.CENTER);
        title.setFont(Theme.TITLE_FONT);
        title.setForeground(Theme.TEXT);
        menu.add(Theme.centre(title));
        menu.add(Box.createVerticalStrut(4));

        JLabel subtitle = new JLabel("Choose how you want to play", SwingConstants.CENTER);
        subtitle.setFont(Theme.INFO_FONT);
        subtitle.setForeground(Theme.MUTED);
        menu.add(Theme.centre(subtitle));
        menu.add(Box.createVerticalStrut(24));

        // Computer game.
        menu.add(Theme.sectionLabel("Against the computer"));
        levelBox.setSelectedItem(ComputerPlayer.Level.MEDIUM);
        Theme.styleField(levelBox);
        Theme.styleField(markBox);
        menu.add(Theme.row(Theme.label("Difficulty"), levelBox, Theme.label("You play"), markBox));
        JButton playComputer = button("Play against the computer");
        playComputer.addActionListener(e -> startComputerGame());
        menu.add(Theme.row(playComputer));
        menu.add(Box.createVerticalStrut(18));

        // No computer: you place both marks, turn by turn.
        menu.add(Theme.sectionLabel("Play both sides yourself"));
        JButton playBoth = button("Play X and O myself");
        playBoth.addActionListener(e -> startBothSidesGame());
        menu.add(Theme.row(playBoth));

        return menu;
    }

    private JPanel buildBoard() {
        status.setFont(Theme.STATUS_FONT);
        status.setForeground(Theme.TEXT);
        status.setBorder(BorderFactory.createEmptyBorder(18, 10, 2, 10));

        info.setFont(Theme.INFO_FONT);
        info.setForeground(Theme.MUTED);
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
        computer = new ComputerPlayer((ComputerPlayer.Level) levelBox.getSelectedItem());
        humanMark = markBox.getSelectedIndex() == 0 ? TTT.X : TTT.O;
        resetScores();
        info.setText("You are " + TTT.symbol(humanMark)
                + " - computer on " + computer.level() + " difficulty");
        openBoard();
        newGame();
    }

    private void startBothSidesGame() {
        cancelComputerMove();
        mode = Mode.BOTH_SIDES;
        computer = null;
        resetScores();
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
            pushScores();
            status.setText(winnerMessage(winner));
            return true;
        }
        if (game.isFull()) {
            gameOver = true;
            draws++;
            scoreboard.bump(1);
            pushScores();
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

    // ---- the score -------------------------------------------------------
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
        scoreboard.setLabels(scoreLabels());
        pushScores();
    }

    private void pushScores() {
        scoreboard.setScores(winsX, draws, winsO);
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

    private JButton button(String text) {
        Pill pill = new Pill(text);
        animated.add(pill);
        return pill;
    }

    // ---- the board -------------------------------------------------------
    /**
     * The 3x3 grid, plus the line struck through the winning squares.
     *
     * Kept here, with Square, because both read the game state directly.
     */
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

            double t = Theme.ease(strike);
            Line2D line = new Line2D.Double(x1, y1, x1 + (x2 - x1) * t, y1 + (y2 - y1) * t);

            g.setStroke(new BasicStroke(16f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(Theme.WIN_EDGE.getRed(), Theme.WIN_EDGE.getGreen(),
                    Theme.WIN_EDGE.getBlue(), 70));
            g.draw(line);                   // glow
            g.setStroke(new BasicStroke(7f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(Theme.STRIKE);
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

            g.setColor(Theme.blend(Theme.blend(Theme.SQUARE_FILL, Theme.HOVER_FILL, hover),
                    Theme.WIN_FILL, win));
            g.fill(shape);
            g.setStroke(new BasicStroke(1.5f));
            g.setColor(Theme.blend(Theme.SQUARE_EDGE, Theme.WIN_EDGE, win));
            g.draw(shape);

            if (mark != TTT.EMPTY) {
                g.translate(0, -lift);
                paintMark(g, w, h);
            }
            g.dispose();
        }

        /** Draws X stroke by stroke, or O as a sweeping arc. */
        private void paintMark(Graphics2D g, int w, int h) {
            double t = Theme.ease(appear);
            double pad = w * 0.27;
            double size = w - 2 * pad;

            double scale = 0.9 + 0.1 * t;   // a small pop as it lands
            g.translate(w / 2.0, h / 2.0);
            g.scale(scale, scale);
            g.translate(-w / 2.0, -h / 2.0);

            g.setStroke(new BasicStroke((float) Math.max(7, w * 0.085),
                    BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

            if (mark == TTT.X) {
                g.setColor(Theme.X_COLOUR);
                double first = Math.min(1, t / 0.5);
                g.draw(new Line2D.Double(pad, pad, pad + size * first, pad + size * first));
                double second = Math.max(0, (t - 0.5) / 0.5);
                if (second > 0) {
                    g.draw(new Line2D.Double(w - pad, pad,
                            w - pad - size * second, pad + size * second));
                }
            } else {
                g.setColor(Theme.O_COLOUR);
                g.draw(new Arc2D.Double(pad, pad, size, size, 90, -360 * t, Arc2D.OPEN));
            }
        }
    }
}
