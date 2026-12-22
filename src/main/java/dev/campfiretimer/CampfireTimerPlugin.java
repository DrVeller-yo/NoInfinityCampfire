package dev.campfiretimer;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class CampfireTimerPlugin extends JavaPlugin {

    private Settings settings;
    private Messages messages;
    private CampfireTimerManager timers;
    private TorchTimerManager torches;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        reloadAll();

        this.timers = new CampfireTimerManager(this);
        timers.load();

        this.torches = new TorchTimerManager(this);
        torches.load();

        getServer().getPluginManager().registerEvents(new CampfireListener(this), this);

        PluginCommand command = getCommand("campfire");
        if (command != null) {
            CampfireCommand handler = new CampfireCommand(this);
            command.setExecutor(handler);
            command.setTabCompleter(handler);
        }

        getServer().getScheduler().runTaskTimer(this, timers::tick, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, timers::saveIfEnabled, 6000L, 6000L);
        getServer().getScheduler().runTaskTimer(this, torches::tick, 1L, 1L);
        getServer().getScheduler().runTaskTimer(this, torches::saveIfEnabled, 6000L, 6000L);
        getLogger().info("CampfireTimer enabled. Loaded campfire timers: " + timers.snapshot().size()
                + ", torch timers: " + torches.size());
    }

    @Override
    public void onDisable() {
        if (timers != null) {
            timers.save();
        }
        if (torches != null) {
            torches.save();
        }
    }

    public void reloadAll() {
        reloadConfig();
        this.settings = Settings.load(getConfig());
        this.messages = Messages.load(getConfig());
    }

    public Settings settings() {
        return settings;
    }

    public Messages messages() {
        return messages;
    }

    public CampfireTimerManager timers() {
        return timers;
    }

    public TorchTimerManager torches() {
        return torches;
    }
}
