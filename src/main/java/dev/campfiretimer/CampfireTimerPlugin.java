package dev.campfiretimer;

import org.bukkit.command.PluginCommand;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Objects;

public final class CampfireTimerPlugin extends JavaPlugin {

    private static final String OLD_EXTENDED = "&aПалка продлила горение на &f%added%&a. Осталось: &f%time%&a. Максимум: &f%max%&a.";
    private static final String OLD_ALREADY_MAX = "&eКостёр уже горит максимальное время (&f%max%&e), палка не потрачена.";

    private Settings settings;
    private Messages messages;
    private RespawnManager respawns;
    private CampfireTimerManager timers;
    private TorchTimerManager torches;
    private HandTorchManager handTorches;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        migrateConfig();
        reloadAll();

        this.respawns = new RespawnManager(this);
        respawns.load();
        getServer().getPluginManager().registerEvents(respawns, this);

        this.timers = new CampfireTimerManager(this);
        timers.load();

        this.torches = new TorchTimerManager(this);
        torches.load();

        this.handTorches = new HandTorchManager(this);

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
        getServer().getScheduler().runTaskTimer(this, handTorches::tick, 1L, 1L);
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
        if (respawns != null) {
            respawns.save();
        }
    }

    private void migrateConfig() {
        FileConfiguration config = getConfig();
        if (config.contains("fuels", true) && config.contains("hand-torches", true)
                && config.contains("messages.respawn-click", true)) {
            return;
        }
        YamlConfiguration defaults;
        try (InputStreamReader reader = new InputStreamReader(
                Objects.requireNonNull(getResource("config.yml")), StandardCharsets.UTF_8)) {
            defaults = YamlConfiguration.loadConfiguration(reader);
        } catch (IOException | NullPointerException exception) {
            getLogger().warning("Cannot read default config.yml for migration: " + exception.getMessage());
            return;
        }
        if (!config.contains("fuels", true)) {
            if (config.getLong("settings.burn-time-seconds", 180L) == 300L) {
                config.set("settings.burn-time-seconds", 180L);
            }
            if (config.contains("settings.stick-enabled")) {
                config.set("settings.fuel-enabled", config.getBoolean("settings.stick-enabled"));
                config.set("settings.stick-enabled", null);
            }
            if (config.contains("settings.consume-stick")) {
                config.set("settings.consume-fuel", config.getBoolean("settings.consume-stick"));
                config.set("settings.consume-stick", null);
            }
            if (config.contains("settings.stick-extend-seconds")) {
                config.set("settings.stick-extend-seconds", null);
            }
            copySection(config, defaults, "fuels");
        }
        if (!config.contains("hand-torches", true)) {
            copySection(config, defaults, "hand-torches");
        }
        if (OLD_EXTENDED.equals(config.getString("messages.extended"))) {
            config.set("messages.extended", defaults.get("messages.extended"));
        }
        if (OLD_ALREADY_MAX.equals(config.getString("messages.already-max"))) {
            config.set("messages.already-max", defaults.get("messages.already-max"));
        }
        for (String key : List.of("torch-extinguished", "respawn-click", "respawn-click-hover",
                "respawn-saved", "respawn-campfire-out", "help-save")) {
            if (!config.contains("messages." + key, true)) {
                config.set("messages." + key, defaults.get("messages." + key));
            }
        }
        saveConfig();
    }

    private static void copySection(FileConfiguration target, FileConfiguration defaults, String path) {
        ConfigurationSection source = defaults.getConfigurationSection(path);
        if (source == null) {
            return;
        }
        for (String key : List.copyOf(source.getKeys(false))) {
            target.set(path + "." + key, source.get(key));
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

    public RespawnManager respawns() {
        return respawns;
    }

    public CampfireTimerManager timers() {
        return timers;
    }

    public TorchTimerManager torches() {
        return torches;
    }
}
