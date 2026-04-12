package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Square;
import com.github.bhlangonijr.chesslib.move.Move;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class ChessGameController implements Listener {
    private final MinechessPlugin plugin;

    private Square selected;
    private final List<Square> highlightedSquares = new ArrayList<>();

    public ChessGameController(MinechessPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onPlayerClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK)
            return;
        if (event.getHand() != EquipmentSlot.HAND)
            return;
        if (event.getClickedBlock() == null)
            return;

        Player player = event.getPlayer();
        ChessBoard chessBoard = this.plugin.getCurrentChessBoard();
        if (chessBoard == null)
            return;

        Optional<Square> squareOpt = chessBoard.toSquare(event.getClickedBlock().getLocation());
        if (squareOpt.isEmpty())
            return;

        event.setCancelled(true);

        Square clicked = squareOpt.get();

        if (this.selected == null) {
            if (chessBoard.getPiece(clicked).isEmpty()) {
                return;
            }

            this.selected = clicked;

            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                chessBoard.highlightSquare(player, clicked);
                this.highlightedSquares.add(clicked);

                List<Move> legalMoves = chessBoard.getLegalMovesFrom(clicked);
                for (Move move : legalMoves) {
                    Square target = move.getTo();
                    chessBoard.highlightSquare(player, target);
                    this.highlightedSquares.add(target);
                }
            });

        } else {
            for (Square square : this.highlightedSquares) {
                chessBoard.unhighlightSquare(player, square);
            }
            this.highlightedSquares.clear();

            if (this.selected.equals(clicked)) {
                this.selected = null;
                return;
            }

            if (chessBoard.movePiece(this.selected, clicked)) {
                if (chessBoard.isMated()) {
                    player.sendMessage(Component.text("Checkmate"));
                    chessBoard.clear();
                } else if (chessBoard.isStaleMate()) {
                    player.sendMessage(Component.text("Stalemate"));
                    chessBoard.clear();
                } else if (chessBoard.isDraw()) {
                    player.sendMessage(Component.text("Draw"));
                    chessBoard.clear();
                } else if (chessBoard.isKingAttacked()) {
                    player.sendMessage(Component.text("Check"));
                }
            }
            this.selected = null;
        }
    }
}
