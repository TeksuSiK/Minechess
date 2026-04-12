package pl.teksusik.minechess;

import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ChessGameManager {
    private final Map<UUID, ChessGame> games = new HashMap<>();

    public ChessGame createGame(ChessBoard board) {
        ChessGame game = new ChessGame(board);
        this.games.put(game.getUuid(), game);
        return game;
    }

    public void removeGame(UUID uuid) {
        ChessGame game = this.games.remove(uuid);
        if (game != null) {
            game.getBoard().clear();
        }
    }

    public Optional<ChessGame> findGameByLocation(Location location) {
        return this.games.values().stream()
                .filter(game -> game.getBoard().toSquare(location).isPresent())
                .findFirst();
    }

    public Optional<ChessGame> findGameByPlayer(Player player) {
        return this.games.values().stream()
                .filter(game -> game.isPlayer(player))
                .findFirst();
    }

    public List<ChessGame> getGames() {
        return new ArrayList<>(this.games.values());
    }
}
