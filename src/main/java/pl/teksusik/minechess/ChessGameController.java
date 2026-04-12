package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.game.GameResult;
import com.github.bhlangonijr.chesslib.game.Termination;
import com.github.bhlangonijr.chesslib.move.Move;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ChessGameController implements Listener {
    private final MinechessPlugin plugin;
    private final ChessGameManager gameManager;

    private final Map<UUID, Square> selected = new HashMap<>();
    private final Map<UUID, List<Square>> highlighted = new HashMap<>();

    public ChessGameController(MinechessPlugin plugin, ChessGameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    @EventHandler
    public void onPlayerClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }
        if (event.getClickedBlock() == null) {
            return;
        }

        Player player = event.getPlayer();

        Optional<ChessGame> gameOptional = this.gameManager.findGameByLocation(event.getClickedBlock().getLocation());
        if (gameOptional.isEmpty()) {
            return;
        }

        ChessGame chessGame = gameOptional.get();
        ChessBoard chessBoard = chessGame.getChessBoard();
        Square clicked = chessBoard.toSquare(event.getClickedBlock().getLocation()).get();

        if (!chessGame.isPlayer(player)) {
            player.sendMessage(Component.text("You are not a participant of this game!", NamedTextColor.RED));
            return;
        }

        if (!chessGame.isStarted()) {
            player.sendMessage(Component.text("Waiting for another player...", NamedTextColor.GRAY));
            return;
        }

        if (!chessGame.isPlayerTurn(player)) {
            player.sendMessage(Component.text("It's not your turn!", NamedTextColor.RED));
            return;
        }

        event.setCancelled(true);

        UUID uuid = player.getUniqueId();
        Square selected = this.selected.get(uuid);

        if (selected == null) {
            if (chessBoard.getPiece(clicked).isEmpty()) return;
            if (chessGame.getPlayerSide(player) != chessGame.getPieceSide(clicked)) return;

            this.selected.put(uuid, clicked);

            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                List<Square> squares = new ArrayList<>();
                chessBoard.highlightSquare(player, clicked);
                squares.add(clicked);

                for (Move move : chessGame.getLegalMovesFrom(clicked)) {
                    chessBoard.highlightSquare(player, move.getTo());
                    squares.add(move.getTo());
                }
                this.highlighted.put(uuid, squares);
            });
        } else {
            List<Square> squares = this.highlighted.remove(uuid);
            if (squares != null) {
                for (Square square : squares) {
                    chessBoard.unhighlightSquare(player, square);
                }
            }

            if (selected.equals(clicked)) {
                this.selected.remove(uuid);
                return;
            }

            if (chessGame.movePiece(selected, clicked)) {
                chessGame.getTimer().ifPresent(ChessTimer::switchSide);

                Player opponent = Bukkit.getPlayer(chessGame.getOpponentUuid(player));

                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    chessBoard.unhighlightLastMove(player);
                    if (opponent != null) {
                        chessBoard.unhighlightLastMove(opponent);
                    }

                    chessBoard.setLastMove(selected, clicked);
                    chessBoard.highlightLastMove(player);
                    if (opponent != null) {
                        chessBoard.highlightLastMove(opponent);
                    }
                });

                if (chessGame.isMated()) {
                    chessGame.getChessBoard().playCheckmateSound(clicked);

                    player.sendMessage(Component.text("Checkmate! You win!", NamedTextColor.GREEN));
                    if (opponent != null) {
                        opponent.sendMessage(Component.text("Checkmate! You lose!", NamedTextColor.RED));
                    }

                    Side winner = chessGame.getSideToMove() == Side.WHITE ? Side.BLACK : Side.WHITE;
                    GameResult result = winner == Side.WHITE ? GameResult.WHITE_WON : GameResult.BLACK_WON;
                    chessGame.finish(result, Termination.NORMAL);
                    this.endGame(chessGame, player, opponent);
                } else if (chessGame.isStaleMate()) {
                    player.sendMessage(Component.text("Stalemate! It's a draw!", NamedTextColor.GRAY));
                    if (opponent != null) {
                        opponent.sendMessage(Component.text("Stalemate! It's a draw!", NamedTextColor.GRAY));
                    }

                    chessGame.finish(GameResult.DRAW, Termination.NORMAL);
                    this.endGame(chessGame, player, opponent);
                } else if (chessGame.isDraw()) {
                    player.sendMessage(Component.text("Draw!", NamedTextColor.GRAY));
                    if (opponent != null) {
                        opponent.sendMessage(Component.text("Draw!", NamedTextColor.GRAY));
                    }

                    chessGame.finish(GameResult.DRAW, Termination.NORMAL);
                    this.endGame(chessGame, player, opponent);
                } else if (chessGame.isKingAttacked()) {
                    chessGame.getChessBoard().playCheckSound(clicked);

                    if (opponent != null) {
                        opponent.sendMessage(Component.text("Check!", NamedTextColor.YELLOW));
                    }
                }
            }

            this.selected.remove(uuid);
        }
    }

    private void endGame(ChessGame game, Player player, Player opponent) {
        String pgn = game.exportToPgn();
        Component pgnMessage = Component.text("[Click to copy PGN]", NamedTextColor.AQUA)
                .clickEvent(ClickEvent.copyToClipboard(pgn))
                .hoverEvent(HoverEvent.showText(Component.text(pgn)));

        if (player != null) {
            player.sendMessage(pgnMessage);
        }

        if (opponent != null) {
            opponent.sendMessage(pgnMessage);
        }

        this.gameManager.removeGame(game.getUuid());
    }
}
