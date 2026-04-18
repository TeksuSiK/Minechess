package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.game.Event;
import com.github.bhlangonijr.chesslib.game.Game;
import com.github.bhlangonijr.chesslib.game.GameResult;
import com.github.bhlangonijr.chesslib.game.GenericPlayer;
import com.github.bhlangonijr.chesslib.game.Round;
import com.github.bhlangonijr.chesslib.game.Termination;
import com.github.bhlangonijr.chesslib.game.TimeControl;
import com.github.bhlangonijr.chesslib.move.Move;
import org.bukkit.Location;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ChessGame {
    private final UUID uuid = UUID.randomUUID();
    private final Game game;
    private final ChessBoard chessBoard;
    private final Map<Side, UUID> players = new HashMap<>();

    private boolean started;

    private final ChessTimer timer;

    private UUID drawProposer;
    private UUID takebackRequester;

    public ChessGame(Location origin, BlockFace facing, int scale) {
        this(origin, facing, scale, null);
    }

    public ChessGame(Location origin, BlockFace facing, int scale, Duration initial, Duration increment) {
        this(origin, facing, scale, new ChessTimer(initial, increment));
    }

    private ChessGame(Location origin, BlockFace facing, int scale, ChessTimer timer) {
        Event event = new Event();
        event.setName("Minechess");
        event.setStartDate(LocalDateTime.now().toString());
        event.setTimestamp(Instant.now().toEpochMilli());

        if (timer != null) {
            long seconds = timer.getInitial().toSeconds();
            long increment = timer.getIncrement().toSeconds();
            event.setTimeControl(TimeControl.parseFromString(seconds + "+" + increment));
        }

        Round round = new Round(event);
        round.setNumber(1);

        this.game = new Game(this.uuid.toString(), round);
        this.game.setBoard(new Board());
        this.chessBoard = new ChessBoard(this.game.getBoard(), origin, facing, scale);
        this.started = false;
        this.timer = timer;
    }

    public boolean join(Player player) {
        UUID uuid = player.getUniqueId();
        if (this.players.containsValue(uuid)) {
            return false;
        }

        if (!this.players.containsKey(Side.WHITE)) {
            this.players.put(Side.WHITE, uuid);
            this.game.setWhitePlayer(new GenericPlayer(null, player.getName()));
            return true;
        }

        if (!this.players.containsKey(Side.BLACK)) {
            this.players.put(Side.BLACK, uuid);
            this.game.setBlackPlayer(new GenericPlayer(null, player.getName()));
            this.started = true;
            return true;
        }

        return false;
    }

    public void finish(GameResult result, Termination termination) {
        this.game.setResult(result);
        this.game.setTermination(termination);
    }

    public boolean isLegalPromotion(Square from, Square to) {
        Board board = this.chessBoard.getBoard();
        Piece movingPiece = board.getPiece(from);
        if (movingPiece == Piece.NONE || movingPiece.getPieceType() != PieceType.PAWN) {
            return false;
        }
        if (rankIndex(to) != 7 && rankIndex(to) != 0) {
            return false;
        }
        Piece queenPromo = movingPiece.getPieceSide() == Side.WHITE ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN;
        return this.game.getBoard().legalMoves().contains(new Move(from, to, queenPromo));
    }

    public boolean movePiece(Square from, Square to) {
        Board board = this.chessBoard.getBoard();
        Piece movingPiece = board.getPiece(from);
        if (movingPiece == Piece.NONE) {
            return false;
        }

        Move move = new Move(from, to);
        if (!this.game.getBoard().legalMoves().contains(move)) {
            return false;
        }

        board.doMove(move);
        this.game.getHalfMoves().add(move);
        this.chessBoard.handleMove(from, to, movingPiece);
        return true;
    }

    public boolean movePiece(Square from, Square to, Piece promotion) {
        Board board = this.chessBoard.getBoard();
        Piece movingPiece = board.getPiece(from);
        if (movingPiece == Piece.NONE) {
            return false;
        }

        Move move = new Move(from, to, promotion);
        if (!this.game.getBoard().legalMoves().contains(move)) {
            return false;
        }

        board.doMove(move);
        this.game.getHalfMoves().add(move);
        this.chessBoard.handleMove(from, to, movingPiece);
        return true;
    }

    public boolean isPlayer(Player player) {
        return this.players.containsValue(player.getUniqueId());
    }

    public boolean isPlayerTurn(Player player) {
        Side side = this.getSideToMove();
        UUID current = this.players.get(side);
        return current != null && current.equals(player.getUniqueId());
    }

    public Side getPlayerSide(Player player) {
        UUID uuid = player.getUniqueId();
        for (Map.Entry<Side, UUID> entry : this.players.entrySet()) {
            if (entry.getValue().equals(uuid)) {
                return entry.getKey();
            }
        }
        return null;
    }

    public UUID getPlayerUuid(Side side) {
        return this.players.get(side);
    }

    public UUID getOpponentUuid(Player player) {
        Side side = this.getPlayerSide(player);
        if (side == null)
            return null;
        Side opponent = side == Side.WHITE ? Side.BLACK : Side.WHITE;
        return this.players.get(opponent);
    }

    public boolean proposeDraw(Player player) {
        if (this.drawProposer != null) {
            return false;
        }
        this.drawProposer = player.getUniqueId();
        return true;
    }

    public boolean acceptDraw() {
        if (this.drawProposer == null) {
            return false;
        }
        this.drawProposer = null;
        return true;
    }

    public void cancelDraw() {
        this.drawProposer = null;
    }

    public UUID getDrawProposer() {
        return this.drawProposer;
    }

    public boolean requestTakeback(Player player) {
        if (this.takebackRequester != null) {
            return false;
        }
        if (this.game.getHalfMoves().isEmpty()) {
            return false;
        }
        this.takebackRequester = player.getUniqueId();
        return true;
    }

    public boolean undoLastMove() {
        List<Move> halfMoves = this.game.getHalfMoves();
        if (halfMoves.isEmpty()) {
            return false;
        }
        halfMoves.remove(halfMoves.size() - 1);
        this.chessBoard.getBoard().undoMove();
        this.takebackRequester = null;
        return true;
    }

    public void cancelTakeback() {
        this.takebackRequester = null;
    }

    public UUID getTakebackRequester() {
        return this.takebackRequester;
    }

    public Move getLastMove() {
        List<Move> halfMoves = this.game.getHalfMoves();
        if (halfMoves.isEmpty()) {
            return null;
        }
        return halfMoves.get(halfMoves.size() - 1);
    }

    public List<Move> getLegalMovesFrom(Square from) {
        return this.game.getBoard().legalMoves().stream()
                .filter(move -> move.getFrom() == from)
                .toList();
    }

    public boolean isMated() {
        return this.game.getBoard().isMated();
    }

    public boolean isStaleMate() {
        return this.game.getBoard().isStaleMate();
    }

    public boolean isDraw() {
        return this.game.getBoard().isDraw();
    }

    public boolean isKingAttacked() {
        return this.game.getBoard().isKingAttacked();
    }

    public Side getSideToMove() {
        return this.game.getBoard().getSideToMove();
    }

    public Side getPieceSide(Square square) {
        Piece piece = this.game.getBoard().getPiece(square);
        if (piece == Piece.NONE) {
            return null;
        }

        return piece.getPieceSide();
    }

    public String exportToPgn() {
        if (this.game.getHalfMoves().isEmpty()) {
            return null;
        }
        return this.game.toPgn(true, true);
    }

    public UUID getUuid() {
        return uuid;
    }

    public ChessBoard getChessBoard() {
        return chessBoard;
    }

    public Map<Side, UUID> getPlayers() {
        return this.players;
    }

    public boolean isStarted() {
        return started;
    }

    public Optional<ChessTimer> getTimer() {
        return Optional.ofNullable(this.timer);
    }

    private static int fileIndex(Square sq) {
        char f = sq.value().charAt(0);
        return f - 'A';
    }

    private static int rankIndex(Square sq) {
        char r = sq.value().charAt(1);
        return r - '1';
    }
}
