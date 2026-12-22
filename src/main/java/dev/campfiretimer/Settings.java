package dev.campfiretimer;

import org.bukkit.configuration.file.FileConfiguration;

public record Settings(
        long burnMillis,
        long maxBurnMillis,
        long stickExtendMillis,
        boolean consumeStick,
        boolean stickEnabled,
        boolean checkEnabled,
        double commandReachDistance,
        long checkIntervalTicks,
        boolean saveTimers,
        boolean registerUntracked,
        boolean extinguishSound,
        boolean extinguishParticles,
        boolean extendSound,
        boolean torchEnabled,
        long torchLifetimeMillis,
        boolean saveTorches
) {

    public static Settings load(FileConfiguration config) {
        long burnSeconds = Math.max(1L, config.getLong("settings.burn-time-seconds", 300L));
        long maxSeconds = Math.max(burnSeconds, config.getLong("settings.max-burn-time-seconds", 3600L));
        long stickSeconds = Math.max(1L, config.getLong("settings.stick-extend-seconds", 60L));
        double reach = config.getDouble("settings.command-reach-distance", 6.0);
        if (reach <= 0.0) {
            reach = 6.0;
        }
        return new Settings(
                burnSeconds * 1000L,
                maxSeconds * 1000L,
                stickSeconds * 1000L,
                config.getBoolean("settings.consume-stick", true),
                config.getBoolean("settings.stick-enabled", true),
                config.getBoolean("settings.check-enabled", true),
                reach,
                Math.max(1L, config.getLong("settings.check-interval-ticks", 20L)),
                config.getBoolean("settings.save-timers", true),
                config.getBoolean("settings.register-untracked-campfires", true),
                config.getBoolean("settings.extinguish-sound", true),
                config.getBoolean("settings.extinguish-particles", true),
                config.getBoolean("settings.extend-sound", true),
                config.getBoolean("torches.enabled", true),
                Math.max(1L, config.getLong("torches.lifetime-seconds", 300L)) * 1000L,
                config.getBoolean("torches.save-torches", true)
        );
    }
}
