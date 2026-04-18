package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.game.GameResult;
import com.github.bhlangonijr.chesslib.game.Termination;
import com.github.bhlangonijr.chesslib.move.Move;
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

        if ("draw".equalsIgnoreCase(args[0])) {
            Optional<ChessGame> gameOptional = this.gameManager.findGameByPlayer(player);
            if (gameOptional.isEmpty()) {
                player.sendMessage(Component.text("You are not in any game!", NamedTextColor.RED));
                return true;
            }

            ChessGame game = gameOptional.get();
            if (!game.isStarted()) {
                player.sendMessage(Component.text("The game has not started yet!", NamedTextColor.RED));
                return true;
            }

            String sub = args.length > 1 ? args[1].toLowerCase() : "";

            if ("accept".equals(sub)) {
                if (game.getDrawProposer() == null) {
                    player.sendMessage(Component.text("There is no pending draw offer.", NamedTextColor.RED));
                    return true;
                }
                if (game.getDrawProposer().equals(player.getUniqueId())) {
                    player.sendMessage(Component.text("You cannot accept your own draw offer.", NamedTextColor.RED));
                    return true;
                }
                game.acceptDraw();
                game.finish(GameResult.DRAW, Termination.ADJUDICATION);

                Player opponent = Bukkit.getPlayer(game.getOpponentUuid(player));
                player.sendMessage(Component.text("Draw agreed.", NamedTextColor.GRAY));
                if (opponent != null) {
                    opponent.sendMessage(Component.text("Draw agreed.", NamedTextColor.GRAY));
                }

                this.gameManager.endGame(game, player, opponent);
            } else if ("decline".equals(sub)) {
                if (game.getDrawProposer() == null) {
                    player.sendMessage(Component.text("There is no pending draw offer.", NamedTextColor.RED));
                    return true;
                }
                if (game.getDrawProposer().equals(player.getUniqueId())) {
                    player.sendMessage(Component.text("You cannot decline your own draw offer.", NamedTextColor.RED));
                    return true;
                }
                game.cancelDraw();
                player.sendMessage(Component.text("Draw offer declined.", NamedTextColor.GRAY));
                Player proposer = Bukkit.getPlayer(game.getOpponentUuid(player));
                if (proposer != null) {
                    proposer.sendMessage(Component.text("Your draw offer was declined.", NamedTextColor.RED));
                }
            } else {
                if (game.getDrawProposer() != null) {
                    player.sendMessage(Component.text("A draw offer is already pending.", NamedTextColor.RED));
                    return true;
                }
                if (!game.proposeDraw(player)) {
                    player.sendMessage(Component.text("Could not propose a draw.", NamedTextColor.RED));
                    return true;
                }
                player.sendMessage(Component.text("Draw offer sent.", NamedTextColor.YELLOW));

                Player opponent = Bukkit.getPlayer(game.getOpponentUuid(player));
                if (opponent != null) {
                    Component offer = Component.text(player.getName() + " offers a draw. ", NamedTextColor.YELLOW)
                            .append(Component.text("[Accept]", NamedTextColor.GREEN)
                                    .clickEvent(ClickEvent.runCommand("/chess draw accept"))
                                    .hoverEvent(HoverEvent.showText(Component.text("Accept the draw offer"))))
                            .append(Component.text(" "))
                            .append(Component.text("[Decline]", NamedTextColor.RED)
                                    .clickEvent(ClickEvent.runCommand("/chess draw decline"))
                                    .hoverEvent(HoverEvent.showText(Component.text("Decline the draw offer"))));
                    opponent.sendMessage(offer);
                }
            }
        }

        if ("takeback".equalsIgnoreCase(args[0])) {
            Optional<ChessGame> gameOptional = this.gameManager.findGameByPlayer(player);
            if (gameOptional.isEmpty()) {
                player.sendMessage(Component.text("You are not in any game!", NamedTextColor.RED));
                return true;
            }

            ChessGame game = gameOptional.get();
            if (!game.isStarted()) {
                player.sendMessage(Component.text("The game has not started yet!", NamedTextColor.RED));
                return true;
            }

            String sub = args.length > 1 ? args[1].toLowerCase() : "";

            if ("accept".equals(sub)) {
                if (game.getTakebackRequester() == null) {
                    player.sendMessage(Component.text("There is no pending take-back request.", NamedTextColor.RED));
                    return true;
                }
                if (game.getTakebackRequester().equals(player.getUniqueId())) {
                    player.sendMessage(Component.text("You cannot accept your own take-back request.", NamedTextColor.RED));
                    return true;
                }

                Player requester = Bukkit.getPlayer(game.getTakebackRequester());
                if (!game.undoLastMove()) {
                    player.sendMessage(Component.text("Could not undo the last move.", NamedTextColor.RED));
                    return true;
                }

                ChessBoard chessBoard = game.getChessBoard();
                this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                    chessBoard.unhighlightLastMove(player);
                    if (requester != null) chessBoard.unhighlightLastMove(requester);

                    chessBoard.respawnPieces();

                    Move newLast = game.getLastMove();
                    if (newLast != null) {
                        chessBoard.setLastMove(newLast.getFrom(), newLast.getTo());
                        chessBoard.highlightLastMove(player);
                        if (requester != null) chessBoard.highlightLastMove(requester);
                    } else {
                        chessBoard.setLastMove(null, null);
                    }
                });

                player.sendMessage(Component.text("Take-back accepted.", NamedTextColor.GRAY));
                if (requester != null) {
                    requester.sendMessage(Component.text("Your take-back was accepted.", NamedTextColor.GREEN));
                }
            } else if ("decline".equals(sub)) {
                if (game.getTakebackRequester() == null) {
                    player.sendMessage(Component.text("There is no pending take-back request.", NamedTextColor.RED));
                    return true;
                }
                if (game.getTakebackRequester().equals(player.getUniqueId())) {
                    player.sendMessage(Component.text("You cannot decline your own take-back request.", NamedTextColor.RED));
                    return true;
                }
                Player requester = Bukkit.getPlayer(game.getTakebackRequester());
                game.cancelTakeback();
                player.sendMessage(Component.text("Take-back request declined.", NamedTextColor.GRAY));
                if (requester != null) {
                    requester.sendMessage(Component.text("Your take-back request was declined.", NamedTextColor.RED));
                }
            } else {
                if (game.getTakebackRequester() != null) {
                    player.sendMessage(Component.text("A take-back request is already pending.", NamedTextColor.RED));
                    return true;
                }
                if (!game.requestTakeback(player)) {
                    player.sendMessage(Component.text("There are no moves to take back.", NamedTextColor.RED));
                    return true;
                }
                player.sendMessage(Component.text("Take-back request sent.", NamedTextColor.YELLOW));

                Player opponent = Bukkit.getPlayer(game.getOpponentUuid(player));
                if (opponent != null) {
                    Component request = Component.text(player.getName() + " requests a take-back. ", NamedTextColor.YELLOW)
                            .append(Component.text("[Accept]", NamedTextColor.GREEN)
                                    .clickEvent(ClickEvent.runCommand("/chess takeback accept"))
                                    .hoverEvent(HoverEvent.showText(Component.text("Accept the take-back request"))))
                            .append(Component.text(" "))
                            .append(Component.text("[Decline]", NamedTextColor.RED)
                                    .clickEvent(ClickEvent.runCommand("/chess takeback decline"))
                                    .hoverEvent(HoverEvent.showText(Component.text("Decline the take-back request"))));
                    opponent.sendMessage(request);
                }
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

                Player opponent = game.getOpponentUuid(player) != null ? Bukkit.getPlayer(game.getOpponentUuid(player)) : null;
                if (opponent != null) {
                    opponent.sendMessage(Component.text("Your opponent has left the game!", NamedTextColor.RED));
                }
                this.gameManager.endGame(game, player, opponent);
            } else {
                this.gameManager.removeGame(game.getUuid());
            }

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
