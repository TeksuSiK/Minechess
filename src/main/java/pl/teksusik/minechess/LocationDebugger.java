package pl.teksusik.minechess;

import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;

public class LocationDebugger implements Listener {
    private final BoardRepository repository;

    public LocationDebugger(BoardRepository repository) {
        this.repository = repository;
    }

    @EventHandler
    public void onPlayerClick(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }

        if (event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        if (event.getClickedBlock() == null || event.getClickedBlock().getType() == Material.AIR) {
            return;
        }

        Player player = event.getPlayer();
        ChessBoard chessBoard = this.repository.getCurrentBoard();
        if (chessBoard == null) {
            return;
        }

        Location clickedAt = event.getClickedBlock().getLocation();

        chessBoard.toSquare(clickedAt)
                .ifPresent(square -> {
                    player.sendMessage("Square: " + square.value());
                    chessBoard.getPiece(square).ifPresent(piece -> player.sendMessage(piece.customName()));
                });
    }
}
