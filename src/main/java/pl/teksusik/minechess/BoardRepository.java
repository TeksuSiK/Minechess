package pl.teksusik.minechess;

public class BoardRepository {
    private ChessBoard currentBoard;

    public ChessBoard getCurrentBoard() {
        return currentBoard;
    }

    public void setCurrentBoard(ChessBoard currentBoard) {
        this.currentBoard = currentBoard;
    }
}
