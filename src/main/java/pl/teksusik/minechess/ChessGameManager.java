package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.game.GameResult;
import com.github.bhlangonijr.chesslib.game.Termination;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ChessGameManager {
    private final MinechessPlugin plugin;

    private final Map<UUID, ChessGame> games = new HashMap<>();
    private final Map<UUID, BukkitTask> timerTasks = new HashMap<>();

    public ChessGameManager(MinechessPlugin plugin) {
        this.plugin = plugin;
    }

    public void addGame(ChessGame game) {
        this.games.put(game.getUuid(), game);
    }

    public void startTimer(ChessGame game) {
        game.getTimer().ifPresent(timer -> {
            timer.start(Side.WHITE);

            BukkitTask task = Bukkit.getScheduler().runTaskTimer(this.plugin, () -> {
                Side running = timer.getRunning();
                if (running != null && timer.isExpired(running)) {
                    timer.stop();

                    GameResult result = running == Side.WHITE ? GameResult.BLACK_WON : GameResult.WHITE_WON;
                    game.finish(result, Termination.TIME_FORFEIT);

                    String pgn = game.exportToPgn();
                    Component pgnMessage = Component.text("[Click to copy PGN]", NamedTextColor.AQUA)
                            .clickEvent(net.kyori.adventure.text.event.ClickEvent.copyToClipboard(pgn))
                            .hoverEvent(net.kyori.adventure.text.event.HoverEvent.showText(Component.text(pgn)));

                    Side winningSide = running == Side.WHITE ? Side.BLACK : Side.WHITE;
                    Player loser = Bukkit.getPlayer(game.getPlayerUuid(running));
                    Player winner = Bukkit.getPlayer(game.getPlayerUuid(winningSide));

                    if (loser != null) {
                        loser.sendMessage(Component.text("Time's up! You lose!", NamedTextColor.RED));
                        loser.sendMessage(pgnMessage);
                    }

                    if (winner != null) {
                        winner.sendMessage(Component.text("Opponent ran out of time! You win!", NamedTextColor.GREEN));
                        winner.sendMessage(pgnMessage);
                    }

                    this.removeGame(game.getUuid());
                    return;
                }

                String white = timer.formatTime(Side.WHITE);
                String black = timer.formatTime(Side.BLACK);
                Component actionBar = Component.empty()
                        .append(Component.text("⬛ " + white, NamedTextColor.WHITE))
                        .append(Component.text("  |  "))
                        .append(Component.text("⬛ " + black, NamedTextColor.DARK_GRAY));

                game.getPlayers().values().forEach(uuid -> {
                    Player player = Bukkit.getPlayer(uuid);
                    if (player != null) {
                        player.sendActionBar(actionBar);
                    }
                });
            }, 0L, 10L);

            this.timerTasks.put(game.getUuid(), task);
        });
    }

    public void endGame(ChessGame game, Player player, Player opponent) {
        String pgn = game.exportToPgn();
        if (pgn != null) {
            Component pgnMessage = Component.text("[Click to copy PGN]", NamedTextColor.AQUA)
                    .clickEvent(ClickEvent.copyToClipboard(pgn))
                    .hoverEvent(HoverEvent.showText(Component.text(pgn)));
            if (player != null) player.sendMessage(pgnMessage);
            if (opponent != null) opponent.sendMessage(pgnMessage);
        }
        this.removeGame(game.getUuid());
    }

    public void removeGame(UUID uuid) {
        BukkitTask task = this.timerTasks.remove(uuid);
        if (task != null) {
            task.cancel();
        }

        ChessGame game = this.games.remove(uuid);
        if (game != null) {
            game.getTimer().ifPresent(ChessTimer::stop);
            game.getChessBoard().clear();
        }
    }

    public Optional<ChessGame> findGameByLocation(Location location) {
        return this.games.values().stream()
                .filter(game -> game.getChessBoard().toSquare(location).isPresent())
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

    public void shutdown() {
        List<UUID> uuids = new ArrayList<>(this.games.keySet());
        for (UUID uuid : uuids) {
            this.removeGame(uuid);
        }
    }
}
