package pl.teksusik.minechess;

import org.bukkit.plugin.java.JavaPlugin;

public class MinechessPlugin extends JavaPlugin {
    private ChessGameManager chessGameManager;

    @Override
    public void onEnable() {
        this.chessGameManager = new ChessGameManager();

        this.getCommand("chess").setExecutor(new ChessCommand(this.chessGameManager));
        this.getServer().getPluginManager().registerEvents(new ChessGameController(this, this.chessGameManager), this);
    }

    @Override
    public void onDisable() {
        for (ChessGame game : this.chessGameManager.getGames()) {
            game.getBoard().clear();
        }
    }
}
