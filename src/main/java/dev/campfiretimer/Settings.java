package dev.campfiretimer;

import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

public record Settings(
        long burnMillis,
        long maxBurnMillis,
        Map<Material, Long> fuels,
        boolean consumeFuel,
        boolean fuelEnabled,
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
        boolean saveTorches,
        boolean handTorchEnabled,
        long handTorchIntervalMillis,
        double handTorchChancePercent
) {

    public static Settings load(FileConfiguration config) {
        long burnSeconds = Math.max(1L, config.getLong("settings.burn-time-seconds", 180L));
        long maxSeconds = Math.max(burnSeconds, config.getLong("settings.max-burn-time-seconds", 3600L));
        long fallbackFuelSeconds = Math.max(1L, config.getLong("settings.stick-extend-seconds", 60L));

        Map<Material, Long> fuels = new LinkedHashMap<>();
        ConfigurationSection fuelSection = config.getConfigurationSection("fuels");
        if (fuelSection != null) {
            for (String key : fuelSection.getKeys(false)) {
                Material material = Material.matchMaterial(key.toUpperCase(Locale.ROOT));
                long seconds = fuelSection.getLong(key, 0L);
                if (material != null && seconds > 0L) {
                    fuels.put(material, seconds * 1000L);
                }
            }
        }
        if (fuels.isEmpty()) {
            fuels.put(Material.STICK, fallbackFuelSeconds * 1000L);
        }

        boolean fuelEnabled = config.getBoolean("settings.fuel-enabled",
                config.getBoolean("settings.stick-enabled", true));
        boolean consumeFuel = config.getBoolean("settings.consume-fuel",
                config.getBoolean("settings.consume-stick", true));

        double handChance = config.getDouble("hand-torches.extinguish-chance-percent", 2.0);
        if (handChance < 0.0) {
            handChance = 0.0;
        }
        if (handChance > 100.0) {
            handChance = 100.0;
        }

        double reach = config.getDouble("settings.command-reach-distance", 6.0);
        if (reach <= 0.0) {
            reach = 6.0;
        }
        return new Settings(
                burnSeconds * 1000L,
                maxSeconds * 1000L,
                fuels,
                consumeFuel,
                fuelEnabled,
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
                config.getBoolean("torches.save-torches", true),
                config.getBoolean("hand-torches.enabled", true),
                Math.max(1L, config.getLong("hand-torches.check-interval-seconds", 5L)) * 1000L,
                handChance
        );
    }
}
