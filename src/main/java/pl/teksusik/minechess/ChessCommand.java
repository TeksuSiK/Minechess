package pl.teksusik.minechess;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class ChessCommand implements CommandExecutor {
    private final MinechessPlugin plugin;

    public ChessCommand(MinechessPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        Player player = (Player) sender;

        if ("clear".equalsIgnoreCase(args[0]) && this.plugin.getCurrentChessBoard() != null) {
            this.plugin.getCurrentChessBoard().clear();
            this.plugin.setCurrentChessBoard(null);
            return true;
        }

        if (this.plugin.getCurrentChessBoard() != null) {
            return true;
        }

        Block target = player.getTargetBlockExact(5);
        if (target == null) {
            return true;
        }

        int scale;
        try {
            scale = Integer.parseInt(args[0]);
        } catch (NumberFormatException ignored) {
            return true;
        }
        BlockFace facing = getCardinalDirection(player);

        ChessBoard board = new ChessBoard(target.getLocation(), facing, scale);
        board.generate();
        board.spawnPieces();

        this.plugin.setCurrentChessBoard(board);

        return true;
    }

    private static BlockFace getCardinalDirection(Player player) {
        float yaw = player.getLocation().getYaw() % 360;
        if (yaw < 0) yaw += 360;

        if (yaw >= 315 || yaw < 45)
            return BlockFace.SOUTH;
        if (yaw >= 45 && yaw < 135)
            return BlockFace.WEST;
        if (yaw >= 135 && yaw < 225)
            return BlockFace.NORTH;
        return BlockFace.EAST;
    }
}
