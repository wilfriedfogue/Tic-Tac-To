
class TTT{
 
    int[] board = new int[9];
    int turn = 1;

   
    Move[] history = new Move[9];
    int moves = 0;


    boolean makeMove(int pos){
        assert pos >= 0;
        assert pos <= 8;

        if (board[pos] != 0) //Variante : if (!(board[pos] == 0))
            return false;

        board[pos] = turn;

        
        history[moves] = new Move(pos, turn);
        moves++;

        turn = - turn;
        return true;

    }
    
    public String toString(){
        return board2String(new char[]{'O','.','X'});
    }

    int threeInARow(){
        int[][] winning = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for(int[] row: winning){
            int winner = board[row[0]] + board[row[1]] +board[row[2]];
            if(winner == -turn * 3)
            return winner/3;
        }
        return 0;
    }
    
    boolean isGameOver(){ 
        if(threeInARow() == 0)
            return false;

        for (int field : board) {
            if (field == 0) 
                return false; // il reste des cases libres
        }
        return true;
    }
    
    boolean makeMove(int... positions){
        for(int pos: positions){
            if(!makeMove(pos))
            return false;
        }
        return true;
    }
   
    
    boolean isValid() {
        if (board.length != 9) return false;
        for(int i = 0; i < 9; i++) {
            if (board[i] == -1 || board[i] == 0 || board[i] == +1) continue;
            return false;
        }
        return true;
    }
    
   
    String board2String(char[] symbol) {
        return board2String(board, symbol);
    }

    String board2String(int[] board, char[] symbol) {
        assert symbol.length == 3;
        assert isValid();
        String s = "";
        for(int i = 0; i < 9; i++) {
            s += symbol[board[i] + 1];
            if (i % 3 == 2) s += "\n";
        }
        return s;
    }

    
    String showHistory(){
        String res = "";
        int[] tempBoard = new int[9];
        for(Move m : history){
            if(m != null){   
                res = res + m + "\n";
                tempBoard[m.pos()] = m.turn();
                res = res + board2String(tempBoard, new char[]{'O','.','X'}) + "\n";
            }
        }
        res  = res + "\n";
        return res;
    }

   
    static final int EMPTY = 0;
    static final int X = 1;
    static final int O = -1;

    void undoMove(int pos){
        board[pos] = EMPTY;
        turn = - turn;
        if(moves > 0){
            moves--;
            history[moves] = null;
        }
    }

    int[] winningLine(){
        int[][] winning = {{0,1,2},{3,4,5},{6,7,8},{0,3,6},{1,4,7},{2,5,8},{0,4,8},{2,4,6}};
        for(int[] row: winning){
            int sum = board[row[0]] + board[row[1]] + board[row[2]];
            if(sum == 3 || sum == -3)
                return row;
        }
        return null;
    }

    
    boolean isFull(){
        for(int field : board){
            if(field == EMPTY)
                return false;
        }
        return true;
    }

    // Le caractere a afficher pour une case.
    static char symbol(int mark){
        return mark == X ? 'X' : mark == O ? 'O' : ' ';
    }
}


record Move(int pos, int turn){}
