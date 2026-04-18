package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.game.GameResult;
import com.github.bhlangonijr.chesslib.game.Termination;
import com.github.bhlangonijr.chesslib.move.Move;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.meta.ItemMeta;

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
    private final Map<UUID, PendingPromotion> pendingPromotions = new HashMap<>();

    private record PendingPromotion(ChessGame game, Square from, Square to) {}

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
            if (chessBoard.getPiece(clicked).isEmpty()) {
                return;
            }
            if (chessGame.getPlayerSide(player) != chessGame.getPieceSide(clicked)) {
                return;
            }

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

            if (chessGame.isLegalPromotion(selected, clicked)) {
                this.pendingPromotions.put(uuid, new PendingPromotion(chessGame, selected, clicked));
                this.selected.remove(uuid);
                this.plugin.getServer().getScheduler().runTask(this.plugin,
                        () -> openPromotionInventory(player, chessGame.getPlayerSide(player)));
                return;
            }

            if (chessGame.movePiece(selected, clicked)) {
                handlePostMove(chessGame, player, selected, clicked);
            }

            this.selected.remove(uuid);
        }
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }

        UUID uuid = player.getUniqueId();
        PendingPromotion pending = this.pendingPromotions.get(uuid);
        if (pending == null) {
            return;
        }

        event.setCancelled(true);

        if (event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }

        PieceType pieceType = switch (event.getSlot()) {
            case 1 -> PieceType.QUEEN;
            case 3 -> PieceType.ROOK;
            case 5 -> PieceType.BISHOP;
            case 7 -> PieceType.KNIGHT;
            default -> null;
        };

        if (pieceType == null) {
            return;
        }

        this.pendingPromotions.remove(uuid);
        player.closeInventory();

        ChessGame chessGame = pending.game();
        Side side = chessGame.getPlayerSide(player);
        Piece promotion = promotionPiece(side, pieceType);

        if (chessGame.movePiece(pending.from(), pending.to(), promotion)) {
            handlePostMove(chessGame, player, pending.from(), pending.to());
        }
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (!(event.getPlayer() instanceof Player player)) {
            return;
        }
        this.pendingPromotions.remove(player.getUniqueId());
    }

    private void openPromotionInventory(Player player, Side side) {
        Inventory inv = Bukkit.createInventory(null, 9, Component.text("Promote Pawn"));

        Piece queen = side == Side.WHITE ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN;
        Piece rook = side == Side.WHITE ? Piece.WHITE_ROOK : Piece.BLACK_ROOK;
        Piece bishop = side == Side.WHITE ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP;
        Piece knight = side == Side.WHITE ? Piece.WHITE_KNIGHT : Piece.BLACK_KNIGHT;

        inv.setItem(1, promotionItem(ChessConfig.PROMOTION_QUEEN, ChessBoard.formatPieceName(queen)));
        inv.setItem(3, promotionItem(ChessConfig.PROMOTION_ROOK, ChessBoard.formatPieceName(rook)));
        inv.setItem(5, promotionItem(ChessConfig.PROMOTION_BISHOP, ChessBoard.formatPieceName(bishop)));
        inv.setItem(7, promotionItem(ChessConfig.PROMOTION_KNIGHT, ChessBoard.formatPieceName(knight)));

        player.openInventory(inv);
    }

    private static ItemStack promotionItem(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text(name, NamedTextColor.WHITE));
        item.setItemMeta(meta);
        return item;
    }

    private static Piece promotionPiece(Side side, PieceType type) {
        return switch (type) {
            case QUEEN -> side == Side.WHITE ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN;
            case ROOK -> side == Side.WHITE ? Piece.WHITE_ROOK : Piece.BLACK_ROOK;
            case BISHOP -> side == Side.WHITE ? Piece.WHITE_BISHOP : Piece.BLACK_BISHOP;
            case KNIGHT -> side == Side.WHITE ? Piece.WHITE_KNIGHT : Piece.BLACK_KNIGHT;
            default -> side == Side.WHITE ? Piece.WHITE_QUEEN : Piece.BLACK_QUEEN;
        };
    }

    private void handlePostMove(ChessGame chessGame, Player player, Square from, Square to) {
        chessGame.cancelDraw();
        chessGame.cancelTakeback();
        chessGame.getTimer().ifPresent(ChessTimer::switchSide);

        Player opponent = Bukkit.getPlayer(chessGame.getOpponentUuid(player));
        ChessBoard chessBoard = chessGame.getChessBoard();

        this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
            chessBoard.unhighlightLastMove(player);
            if (opponent != null) {
                chessBoard.unhighlightLastMove(opponent);
            }
            chessBoard.setLastMove(from, to);
            chessBoard.highlightLastMove(player);
            if (opponent != null) {
                chessBoard.highlightLastMove(opponent);
            }
        });

        if (chessGame.isMated()) {
            chessBoard.playCheckmateSound(to);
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
            chessBoard.playCheckSound(to);
            if (opponent != null) {
                opponent.sendMessage(Component.text("Check!", NamedTextColor.YELLOW));
            }
        }
    }

    private void endGame(ChessGame game, Player player, Player opponent) {
        this.gameManager.endGame(game, player, opponent);
    }
}
