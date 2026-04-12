package pl.teksusik.minechess;

import org.bukkit.plugin.java.JavaPlugin;

public class MinechessPlugin extends JavaPlugin {
    private ChessGameManager chessGameManager;

    @Override
    public void onEnable() {
        this.chessGameManager = new ChessGameManager(this);

        this.getCommand("chess").setExecutor(new ChessCommand(this, this.chessGameManager));
        this.getServer().getPluginManager().registerEvents(new ChessGameController(this, this.chessGameManager), this);
    }

    @Override
    public void onDisable() {
        this.chessGameManager.shutdown();
    }
}
