package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.PieceType;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ChessBoard {
    private final Board board;
    private final Map<Square, ArmorStand> pieces;

    private final Location origin;
    private final Vector fileDirection;
    private final Vector rankDirection;
    private final int scale;

    private Square lastMoveFrom;
    private Square lastMoveTo;

    public ChessBoard(Board board, Location origin, BlockFace facing, int scale) {
        Vector rankDirection = faceToVector(facing);
        Vector fileDirection = new Vector(-rankDirection.getZ(), 0, rankDirection.getX());

        this.board = board;
        this.pieces = new HashMap<>();

        this.origin = origin;
        this.fileDirection = fileDirection;
        this.rankDirection = rankDirection;
        this.scale = scale;
    }

    public void generate() {
        World world = this.origin.getWorld();

        for (int file = 0; file < 8; file++) {
            for (int rank = 0; rank < 8; rank++) {
                boolean isWhite = (file + rank) % 2 != 0;
                Material material = isWhite ? ChessConfig.TILE_WHITE : ChessConfig.TILE_BLACK;

                for (int df = 0; df < this.scale; df++) {
                    for (int dr = 0; dr < this.scale; dr++) {
                        int blockFile = file * this.scale + df;
                        int blockRank = rank * this.scale + dr;

                        int bx = this.origin.getBlockX() + (int) (this.fileDirection.getX() * blockFile + this.rankDirection.getX() * blockRank);
                        int bz = this.origin.getBlockZ() + (int) (this.fileDirection.getZ() * blockFile + this.rankDirection.getZ() * blockRank);
                        int by = this.origin.getBlockY();

                        world.getBlockAt(bx, by, bz)
                                .setType(material);
                    }
                }
            }
        }
    }

    public void spawnPieces() {
        float whiteYaw = (float) Math.toDegrees(Math.atan2(-this.rankDirection.getX(), this.rankDirection.getZ()));
        float blackYaw = whiteYaw + 180f;

        for (Square square : Square.values()) {
            if (square == Square.NONE)
                continue;

            Piece piece = this.board.getPiece(square);
            if (piece == Piece.NONE)
                continue;

            this.toLocation(square).ifPresent(location -> {
                float yaw = piece.getPieceSide() == Side.WHITE ? whiteYaw : blackYaw;
                location.setYaw(yaw);
                ArmorStand stand = (ArmorStand) location.getWorld().spawnEntity(location, EntityType.ARMOR_STAND);
                stand.customName(Component.text(formatName(piece)));
                stand.setCustomNameVisible(true);
                stand.setGravity(false);
                stand.setInvisible(false);

                this.pieces.put(square, stand);
            });
        }
    }

    public void respawnPieces() {
        this.pieces.values().forEach(ArmorStand::remove);
        this.pieces.clear();
        this.spawnPieces();
    }

    public void clear() {
        World world = this.origin.getWorld();

        int total = 8 * this.scale;
        for (int f = 0; f < total; f++) {
            for (int r = 0; r < total; r++) {
                int bx = this.origin.getBlockX() + (int) (this.fileDirection.getX() * f + this.rankDirection.getX() * r);
                int bz = this.origin.getBlockZ() + (int) (this.fileDirection.getZ() * f + this.rankDirection.getZ() * r);
                int by = this.origin.getBlockY();
                world.getBlockAt(bx, by, bz).setType(Material.AIR);
            }
        }

        this.pieces.values().forEach(ArmorStand::remove);
        this.pieces.clear();

        this.board.clear();
    }

    public void handleMove(Square from, Square to, Piece movingPiece) {
        boolean isCapture = this.pieces.get(to) != null;
        boolean isEnPassant = movingPiece.getPieceType() == PieceType.PAWN && !isCapture && from.getFile() != to.getFile();

        // En passant
        if (isEnPassant) {
            Square capturedSquare = squareOf(fileIndex(to), rankIndex(from));
            ArmorStand enPassant = this.pieces.remove(capturedSquare);
            if (enPassant != null)
                enPassant.remove();
        }

        ArmorStand captured = this.pieces.remove(to);
        if (captured != null)
            captured.remove();

        ArmorStand moving = this.pieces.remove(from);
        if (moving == null)
            return;
        this.toLocation(to).ifPresent(location -> {
            location.setYaw(moving.getLocation().getYaw());
            moving.teleport(location);
        });
        this.pieces.put(to, moving);

        // Promotion
        if (movingPiece.getPieceType() == PieceType.PAWN && (rankIndex(to) == 7 || rankIndex(to) == 0)) {
            Piece promoted = this.board.getPiece(to);
            moving.customName(Component.text(formatName(promoted)));
        }

        // Castling
        if (movingPiece.getPieceType() == PieceType.KING && Math.abs(fileIndex(from) - fileIndex(to)) == 2) {
            boolean kingSide = fileIndex(to) > fileIndex(from);
            Square rookFrom = squareOf(kingSide ? 7 : 0, rankIndex(from));
            Square rookTo = squareOf(kingSide ? 5 : 3, rankIndex(from));

            ArmorStand rook = this.pieces.remove(rookFrom);
            if (rook != null) {
                this.toLocation(rookTo).ifPresent(location -> {
                    location.setYaw(rook.getLocation().getYaw());
                    rook.teleport(location);
                });
                this.pieces.put(rookTo, rook);
            }
        }

        if (isCapture || isEnPassant) {
            this.playCaptureSound(to);
            this.playCaptureParticles(to);
        } else {
            this.playMoveSound(to);
        }
    }

    public void highlightSquare(Player player, Square square) {
        this.sendSquareBlockChange(player, square, ChessConfig.TILE_HIGHLIGHT);
    }

    public void unhighlightSquare(Player player, Square square) {
        int fileIdx = fileIndex(square);
        int rankIdx = rankIndex(square);
        boolean isLight = (fileIdx + rankIdx) % 2 != 0;
        sendSquareBlockChange(player, square, isLight ? ChessConfig.TILE_WHITE : ChessConfig.TILE_BLACK);
    }

    private void sendSquareBlockChange(Player player, Square square, Material material) {
        int fileIdx = fileIndex(square);
        int rankIdx = rankIndex(square);

        for (int df = 0; df < this.scale; df++) {
            for (int dr = 0; dr < this.scale; dr++) {
                int blockFile = fileIdx * this.scale + df;
                int blockRank = rankIdx * this.scale + dr;

                int bx = this.origin.getBlockX() + (int) (this.fileDirection.getX() * blockFile + this.rankDirection.getX() * blockRank);
                int bz = this.origin.getBlockZ() + (int) (this.fileDirection.getZ() * blockFile + this.rankDirection.getZ() * blockRank);
                int by = this.origin.getBlockY();

                player.sendBlockChange(new Location(this.origin.getWorld(), bx, by, bz), material.createBlockData());
            }
        }
    }

    public void highlightLastMove(Player player) {
        if (this.lastMoveFrom != null) {
            this.sendSquareBlockChange(player, this.lastMoveFrom, ChessConfig.TILE_LAST_MOVE);
        }
        if (this.lastMoveTo != null) {
            this.sendSquareBlockChange(player, this.lastMoveTo, ChessConfig.TILE_LAST_MOVE);
        }
    }

    public void unhighlightLastMove(Player player) {
        if (this.lastMoveFrom != null) {
            this.unhighlightSquare(player, this.lastMoveFrom);
        }
        if (this.lastMoveTo != null) {
            this.unhighlightSquare(player, this.lastMoveTo);
        }
    }

    public void setLastMove(Square from, Square to) {
        this.lastMoveFrom = from;
        this.lastMoveTo = to;
    }

    public void playMoveSound(Square square) {
        this.toLocation(square).ifPresent(location -> {
            location.getWorld().playSound(location, Sound.BLOCK_WOOD_PLACE, SoundCategory.MASTER, 1.0f, 1.0f);
        });
    }

    public void playCaptureSound(Square square) {
        this.toLocation(square).ifPresent(location -> {
            location.getWorld().playSound(location, Sound.ENTITY_ITEM_BREAK, SoundCategory.MASTER, 1.0f, 1.2f);
        });
    }

    public void playCheckSound(Square square) {
        this.toLocation(square).ifPresent(location -> {
            location.getWorld().playSound(location, Sound.BLOCK_ANVIL_LAND, SoundCategory.MASTER, 0.5f, 2.0f);
        });
    }

    public void playCheckmateSound(Square square) {
        this.toLocation(square).ifPresent(location -> {
            location.getWorld().playSound(location, Sound.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.MASTER, 1.0f, 1.0f);
        });
    }

    public void playCaptureParticles(Square square) {
        this.toLocation(square).ifPresent(location -> {
            location.getWorld().spawnParticle(Particle.SMOKE, location, 20, 0.3, 0.3, 0.3, 0.02);
            location.getWorld().spawnParticle(Particle.CRIT, location, 15, 0.3, 0.5, 0.3, 0.1);
        });
    }

    public Optional<Square> toSquare(Location location) {
        int dx = location.getBlockX() - this.origin.getBlockX();
        int dz = location.getBlockZ() - this.origin.getBlockZ();

        double filePx = dx * this.fileDirection.getX() + dz * this.fileDirection.getZ();
        double rankPx = dx * this.rankDirection.getX() + dz * this.rankDirection.getZ();

        int fileIdx = (int) Math.floor(filePx / this.scale);
        int rankIdx = (int) Math.floor(rankPx / this.scale);

        if (fileIdx < 0 || fileIdx >= 8 || rankIdx < 0 || rankIdx >= 8) {
            return Optional.empty();
        }

        int dy = location.getBlockY() - this.origin.getBlockY();
        if (dy < 0 || dy > 1) {
            return Optional.empty();
        }

        return Optional.of(squareOf(fileIdx, rankIdx));
    }

    public Optional<Location> toLocation(Square square) {
        int fileIdx = fileIndex(square);
        int rankIdx = rankIndex(square);
        if (fileIdx < 0 || rankIdx < 0) return Optional.empty();

        int fdx = (int) this.fileDirection.getX();
        int fdz = (int) this.fileDirection.getZ();
        int rdx = (int) this.rankDirection.getX();
        int rdz = (int) this.rankDirection.getZ();

        int startFile = fileIdx * this.scale;
        int startRank = rankIdx * this.scale;
        int endFile = startFile + this.scale - 1;
        int endRank = startRank + this.scale - 1;

        int bx1 = this.origin.getBlockX() + fdx * startFile + rdx * startRank;
        int bz1 = this.origin.getBlockZ() + fdz * startFile + rdz * startRank;
        int bx2 = this.origin.getBlockX() + fdx * endFile + rdx * endRank;
        int bz2 = this.origin.getBlockZ() + fdz * endFile + rdz * endRank;

        double wx = (bx1 + bx2) / 2.0 + 0.5;
        double wz = (bz1 + bz2) / 2.0 + 0.5;
        double wy = this.origin.getBlockY() + 1;

        return Optional.of(new Location(this.origin.getWorld(), wx, wy, wz));
    }

    public Optional<String> toSquareName(Location location) {
        return toSquare(location).map(Square::value);
    }

    public Optional<ArmorStand> getPiece(Square square) {
        return Optional.ofNullable(this.pieces.get(square));
    }

    public Board getBoard() {
        return board;
    }

    private static Square squareOf(int fileIdx, int rankIdx) {
        String name = "" + (char) ('A' + fileIdx) + (rankIdx + 1);
        return Square.fromValue(name);
    }

    private static int fileIndex(Square sq) {
        char f = sq.value().charAt(0);
        return f - 'A';
    }

    private static int rankIndex(Square sq) {
        char r = sq.value().charAt(1);
        return r - '1';
    }

    private static Vector faceToVector(BlockFace face) {
        return switch (face) {
            case NORTH -> new Vector(0, 0, -1);
            case SOUTH -> new Vector(0, 0, 1);
            case EAST -> new Vector(1, 0, 0);
            case WEST -> new Vector(-1, 0, 0);
            default -> new Vector(0, 0, 1);
        };
    }

    public static String formatPieceName(Piece piece) {
        String type = piece.getPieceType().value();
        return piece.getFanSymbol() + " " + type.charAt(0) + type.substring(1).toLowerCase();
    }

    private static String formatName(Piece piece) {
        String side = piece.getPieceSide().value();
        String type = piece.getPieceType().value();

        String name = side.charAt(0) + side.substring(1).toLowerCase()
                + " " + type.charAt(0) + type.substring(1).toLowerCase();
        return piece.getFanSymbol() + " " + name;
    }
}
