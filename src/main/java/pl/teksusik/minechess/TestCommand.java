package pl.teksusik.minechess;

import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

public class TestCommand implements CommandExecutor {
    private final BoardRepository repository;

    public TestCommand(BoardRepository repository) {
        this.repository = repository;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        Player player = (Player) sender;

        Block target = player.getTargetBlockExact(5);
        if (target == null) {
            return true;
        }

        int scale = args.length > 0 ? Integer.parseInt(args[0]) : 1;
        BlockFace facing = getCardinalDirection(player);

        ChessBoard board = new ChessBoard(target.getLocation(), facing, scale);
        board.generate();
        board.spawnPieces();

        this.repository.setCurrentBoard(board);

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
