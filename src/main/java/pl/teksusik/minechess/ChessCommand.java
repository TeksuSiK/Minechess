package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.game.GameResult;
import com.github.bhlangonijr.chesslib.game.Termination;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.event.HoverEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.time.Duration;
import java.util.Optional;

public class ChessCommand implements CommandExecutor {
    private final MinechessPlugin plugin;
    private final ChessGameManager gameManager;

    public ChessCommand(MinechessPlugin plugin, ChessGameManager gameManager) {
        this.plugin = plugin;
        this.gameManager = gameManager;
    }

    @Override
    public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String @NotNull [] args) {
        if (!(sender instanceof Player player)) {
            return true;
        }

        if (args.length == 0) {
            return true;
        }

        if ("create".equalsIgnoreCase(args[0])) {
            if (this.gameManager.findGameByPlayer(player).isPresent()) {
                player.sendMessage(Component.text("You are already in a game! Use /chess leave first.", NamedTextColor.RED));
                return true;
            }

            Block target = player.getTargetBlockExact(5);
            if (target == null) {
                player.sendMessage(Component.text("You are not looking at any block!", NamedTextColor.RED));
                return true;
            }

            int scale = args.length > 1 ? Integer.parseInt(args[1]) : 1;
            BlockFace facing = getCardinalDirection(player);

            ChessGame game;
            if (args.length > 2) {
                long time = Long.parseLong(args[2]);
                long increment = args.length > 3 ? Long.parseLong(args[3]) : 0;
                game = new ChessGame(target.getLocation(), facing, scale, Duration.ofSeconds(time), Duration.ofSeconds(increment));
            } else {
                game = new ChessGame(target.getLocation(), facing, scale);
            }

            ChessBoard board = game.getChessBoard();
            board.generate();
            board.spawnPieces();

            this.gameManager.addGame(game);
            game.join(player);

            player.sendMessage(Component.text("Game created! You are playing as white.",  NamedTextColor.GREEN));
        }

        if ("join".equalsIgnoreCase(args[0])) {
            if (this.gameManager.findGameByPlayer(player).isPresent()) {
                player.sendMessage(Component.text("You are already in a game! Use /chess leave first.", NamedTextColor.RED));
                return true;
            }

            Block target = player.getTargetBlockExact(5);
            if (target == null) {
                player.sendMessage(Component.text("You are not looking at a chessboard!", NamedTextColor.RED));
                return true;
            }

            Optional<ChessGame> gameOptional = this.gameManager.findGameByLocation(target.getLocation());
            if (gameOptional.isEmpty()) {
                player.sendMessage(Component.text("You are not looking at a chessboard!", NamedTextColor.RED));
                return true;
            }

            ChessGame game = gameOptional.get();
            if (game.join(player)) {
                player.sendMessage(Component.text("Joined as " + game.getPlayerSide(player), NamedTextColor.GREEN));
                if (game.isStarted()) {
                    this.gameManager.startTimer(game);
                    player.sendMessage(Component.text("Game started! White moves first.", NamedTextColor.GREEN));
                    Player opponent = Bukkit.getPlayer(game.getOpponentUuid(player));
                    if (opponent != null) {
                        opponent.sendMessage(Component.text("Game started! White moves first.", NamedTextColor.GREEN));
                    }
                }
            } else {
                player.sendMessage(Component.text("Game is full!", NamedTextColor.RED));
            }
        }

        if ("leave".equalsIgnoreCase(args[0])) {
            Optional<ChessGame> gameOptional = this.gameManager.findGameByPlayer(player);
            if (gameOptional.isEmpty()) {
                player.sendMessage(Component.text("You are not in any game!", NamedTextColor.RED));
                return true;
            }

            ChessGame game = gameOptional.get();

            if (game.isStarted()) {
                Side leavingSide = game.getPlayerSide(player);
                GameResult result = leavingSide == Side.WHITE ? GameResult.BLACK_WON : GameResult.WHITE_WON;
                game.finish(result, Termination.ABANDONED);

                String pgn = game.exportToPgn();
                Component pgnMessage = Component.text("[Click to copy PGN]", NamedTextColor.AQUA)
                        .clickEvent(ClickEvent.copyToClipboard(pgn))
                        .hoverEvent(HoverEvent.showText(Component.text(pgn)));

                player.sendMessage(pgnMessage);
                if (game.getOpponentUuid(player) != null) {
                    Player opponent = Bukkit.getPlayer(game.getOpponentUuid(player));
                    if (opponent != null) {
                        opponent.sendMessage(Component.text("Your opponent has left the game!", NamedTextColor.RED));
                        opponent.sendMessage(pgnMessage);
                    }
                }
            }

            this.gameManager.removeGame(game.getUuid());
            player.sendMessage(Component.text("You have left the game.", NamedTextColor.GRAY));
        }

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
