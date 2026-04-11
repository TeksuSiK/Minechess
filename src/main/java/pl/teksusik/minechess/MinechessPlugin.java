package pl.teksusik.minechess;

import org.bukkit.plugin.java.JavaPlugin;

public class MinechessPlugin extends JavaPlugin {
    private BoardRepository boardRepository;

    @Override
    public void onEnable() {
        this.boardRepository = new BoardRepository();

        this.getCommand("boardtest").setExecutor(new TestCommand(this.boardRepository));
        this.getServer().getPluginManager().registerEvents(new LocationDebugger(this.boardRepository), this);
    }

    @Override
    public void onDisable() {
        this.boardRepository.getCurrentBoard().clear();
    }
}
