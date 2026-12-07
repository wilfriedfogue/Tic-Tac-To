# Tic Tac Toe

A desktop Tic Tac Toe game in plain Java: a small rules engine plus an animated
Swing interface with a minimax computer opponent. No build tool, no
dependencies.

```
TTT.java             rules, board state, move history (+ the Move record)
ComputerPlayer.java  the opponent and its minimax search
TicTacToeGUI.java    window, the two screens, the turn cycle, the board
Backdrop.java        the drifting animated background
Scoreboard.java      the running series score
Pill.java            the rounded buttons
Theme.java           palette, fonts, shared drawing and widget helpers
Animated.java        the one-method interface the ticker advances
out/                 compiled bytecode, rebuilt by javac (not in git)
```

## Build and run

Needs **Java 16 or newer**: that is the floor for records and for pattern
matching in `instanceof`, and Java 15 will not compile the sources. Built and
verified on OpenJDK 25.

```sh
javac -d out *.java
java -cp out TicTacToeGUI
```

Add `-ea` to the `java` line to enable the engine's assertions.

`out/` holds nothing but compiled bytecode, so it is in `.gitignore`: delete it
whenever you like and the command above rebuilds it.

## How to play

The menu offers two modes:

- **Against the computer.** Pick a difficulty (Easy, Medium, Hard) and your mark.
  X always moves first, so choosing O means the computer opens. It pauses about
  350 ms before answering.
- **Play both sides yourself.** Place X and O in turn on the same board.

Click a square to play. A square only responds if the game is running, the
square is empty, and in computer mode it is your turn. When a game ends the
winning line is highlighted and struck through. *New game* keeps the score, and so does
*Back to menu* on its own; the score is cleared only when you start a new series
from the menu.

## Architecture

| Layer | Files | Responsibility |
| --- | --- | --- |
| Engine | `TTT` | Board state, move legality, win and draw detection, history, undo |
| Opponent | `ComputerPlayer` | Reads a position, answers with a square |
| Interface | `TicTacToeGUI` | Window, screens, input, the turn cycle, the board |
| Presentation | `Backdrop`, `Scoreboard`, `Pill`, `Theme`, `Animated` | Painting and animation, with no game state of their own |

The engine knows nothing about Swing, and the opponent knows nothing about the
interface; the interface never reimplements a rule. `Backdrop`, `Scoreboard` and
`Pill` are told what to show and never read the game, so `TicTacToeGUI` keeps
only the two components that need the live position, `BoardGrid` and `Square`.
Marks are integers: `X = +1`, `EMPTY = 0`, `O = -1`. That encoding does real
work, since a line of three sums to `+3` or `-3` and nothing else can, and
switching player is just `turn = -turn`.

Board indices are row-major, `0` top-left to `8` bottom-right.

## Engine API (`TTT`)

State: `int[] board` (nine cells), `int turn` (who plays next), `Move[] history`
plus `int moves`.

| Method | Behaviour |
| --- | --- |
| `makeMove(int pos)` | Places the current mark, flips the turn, records history. `false` if the square is taken. |
| `makeMove(int... pos)` | Plays a sequence. Stops at the first illegal move and returns `false`, **without** rolling back. |
| `undoMove(int pos)` | Clears the square, gives the turn back, drops the last history entry. Unchecked. |
| `threeInARow()` | The winner's mark, or `EMPTY`. Only reports the side that *just* moved (tests `sum == -turn * 3`). |
| `winningLine()` | The three indices of a completed line for either player, or `null`. |
| `isFull()` | True when no square is empty. With `threeInARow() == EMPTY`, this is the draw condition. |
| `board2String`, `toString`, `showHistory` | Text rendering. The `symbol` array is indexed by `mark + 1`, so its order is `{O, EMPTY, X}`. |
| `static char symbol(int mark)` | `'X'`, `'O'` or `' '`. The interface uses it for every message it writes. |
| `isValid()` | Sanity check used by the assertions: nine cells, each `-1`, `0` or `+1`. |

`record Move(int pos, int turn)` is one played move.

## The computer opponent

`ComputerPlayer.chooseMove` returns a square for whoever's turn it is, or `-1`
if the board is full.

| Level | Behaviour |
| --- | --- |
| `EASY` | A random free square. |
| `MEDIUM` | The best move 70% of the time, random otherwise. |
| `HARD` | Always the best move. Unbeatable, so the best you can do is draw. |

The best move comes from a full alpha-beta minimax search; the game is small
enough to need no depth limit. Scoring is `WIN_SCORE - depth` for a win and
`depth - WIN_SCORE` for a loss, so the computer finishes a won game quickly and
drags out a lost one. Ties are broken at random so games vary. The search
mutates the live game with `makeMove` / `undoMove` instead of copying it, which
is why `undoMove` exists.

## Rendering and animation

One 16 ms `Timer` (about 60 fps) drives everything. Each animated component
implements `Animated`, is registered in the `animated` list, and is advanced by
the real elapsed time, after which a single repaint covers the whole window.
Transitions use exponential approach, `value += (target - value) * min(1, dt *
rate)`; fixed-length motion runs a 0-to-1 progress through `ease()`, a cubic
ease-out.

Everything is drawn by hand: the `Backdrop` gradient with its drifting clouds,
the `BoardGrid` and its strike-through, each `Square` with its own hover and
mark-appearance animation, the `Scoreboard`, and the `Pill` buttons. Colours and
fonts are constants in `Theme`, so the whole look retunes from one place.

## Known issues

- **`isGameOver()` is broken and unused.** It returns `false` on a full drawn
  board and `false` on an early win; only a win on a filled board gives `true`.
  The GUI uses `threeInARow()` and `isFull()` instead. Fix or delete it rather
  than calling it.
- **`threeInARow()` is turn-relative** and will miss a finished line on a
  hand-built board where `turn` does not match the last move. `winningLine()`
  has no such dependency.
- **`undoMove(pos)` trusts** that `pos` was the last move; anything else
  corrupts the state silently.
- **Assertions are off by default**, so the `assert` checks need `java -ea`.
- **The eight winning lines are written out twice**, identically, in
  `threeInARow()` and in `winningLine()`. Change one and you must change the
  other.
- **The window is fixed-size** (`setResizable(false)`, 112 px per square).

## Extending

Adding a difficulty needs a `ComputerPlayer.Level` constant and a `switch`
branch; the menu fills itself from `Level.values()`. Retheming means editing the
colour constants in `Theme`. Undo in the interface is close, since the engine already has
`history` and `undoMove`, but it must undo twice in computer mode and clear
`gameOver`, `winLine` and the squares' win state. A console version is easy, as
`TTT` has no Swing dependency. A bigger board is the invasive one: the nine-cell
array, the eight winning lines, the `GridLayout` and the nine `Square`s would
all have to become size-driven.
