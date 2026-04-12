package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Side;
import org.bukkit.entity.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class ChessGame {
    private final UUID uuid;
    private final ChessBoard board;
    private final Map<Side, UUID> players;
    private boolean started;

    public ChessGame(ChessBoard board) {
        this.uuid = UUID.randomUUID();
        this.board = board;
        this.players = new HashMap<>();
        this.started = false;
    }

    public boolean join(Player player) {
        UUID uuid = player.getUniqueId();
        if (this.players.containsValue(uuid)) {
            return false;
        }

        if (!this.players.containsKey(Side.WHITE)) {
            this.players.put(Side.WHITE, uuid);
            return true;
        }

        if (!this.players.containsKey(Side.BLACK)) {
            this.players.put(Side.BLACK, uuid);
            this.started = true;
            return true;
        }

        return false;
    }

    public boolean isPlayer(Player player) {
        return this.players.containsValue(player.getUniqueId());
    }

    public boolean isPlayerTurn(Player player) {
        Side side = this.board.getSideToMove();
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

    public UUID getUuid() {
        return uuid;
    }

    public ChessBoard getBoard() {
        return board;
    }

    public boolean isStarted() {
        return started;
    }
}
