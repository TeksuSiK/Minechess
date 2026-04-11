package pl.teksusik.minechess;

import com.github.bhlangonijr.chesslib.Board;
import com.github.bhlangonijr.chesslib.Piece;
import com.github.bhlangonijr.chesslib.Side;
import com.github.bhlangonijr.chesslib.Square;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.EntityType;
import org.bukkit.util.Vector;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class ChessBoard {
    private final Board board;
    private Map<Square, ArmorStand> pieces;

    private final Location origin;
    private final Vector fileDirection;
    private final Vector rankDirection;
    private final int scale;

    public ChessBoard(Location origin, BlockFace facing, int scale) {
        Vector rankDirection = faceToVector(facing);
        Vector fileDirection = rankDirection.clone().crossProduct(new Vector(0, 1, 0));

        this.board = new Board();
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

        double centreOffset = this.scale / 2.0;

        double fx = (fileIdx * this.scale + centreOffset);
        double fr = (rankIdx * this.scale + centreOffset);

        double wx = this.origin.getBlockX() + this.fileDirection.getX() * fx + this.rankDirection.getX() * fr;
        double wz = this.origin.getBlockZ() + this.fileDirection.getZ() * fx + this.rankDirection.getZ() * fr;
        double wy = this.origin.getBlockY() + 1;

        return Optional.of(new Location(this.origin.getWorld(), wx, wy, wz));
    }

    public Optional<String> toSquareName(Location location) {
        return toSquare(location).map(Square::value);
    }

    public Optional<ArmorStand> getPiece(Square square) {
        return Optional.ofNullable(this.pieces.get(square));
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

    private static String formatName(Piece piece) {
        String side = piece.getPieceSide().value();
        String type = piece.getPieceType().value();

        String name = side.charAt(0) + side.substring(1).toLowerCase()
                + " " + type.charAt(0) + type.substring(1).toLowerCase();
        return piece.getFanSymbol() + " " + name;
    }
}
