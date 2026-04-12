package pl.teksusik.minechess;

import org.bukkit.plugin.java.JavaPlugin;

public class MinechessPlugin extends JavaPlugin {
    private ChessBoard currentChessBoard;

    @Override
    public void onEnable() {
        this.getCommand("chess").setExecutor(new ChessCommand(this));
        this.getServer().getPluginManager().registerEvents(new ChessGameController(this), this);
    }

    @Override
    public void onDisable() {
        if (this.currentChessBoard!= null)
            this.currentChessBoard.clear();
    }

    public ChessBoard getCurrentChessBoard() {
        return currentChessBoard;
    }

    public void setCurrentChessBoard(ChessBoard currentChessBoard) {
        this.currentChessBoard = currentChessBoard;
    }
}
