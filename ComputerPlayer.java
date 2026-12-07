import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The computer opponent: it looks at a TTT position and answers with a square.
 *
 * HARD uses a full minimax search, so it can never be beaten.
 * MEDIUM plays the best move most of the time.
 * EASY plays at random.
 *
 * It knows nothing about the interface. The search walks the game tree by
 * playing moves on the live game and taking them back again, which is why
 * TTT.undoMove exists.
 */
final class ComputerPlayer {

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
