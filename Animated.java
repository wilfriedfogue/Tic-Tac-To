/**
 * Anything the ticker moves forward, frame by frame.
 *
 * TicTacToeGUI keeps one list of these and advances them all by the time that
 * really passed since the last frame.
 */
interface Animated {
    void advance(double dt);
}
