package dev.campfiretimer;

import org.bukkit.configuration.file.FileConfiguration;

public final class TimeFormat {

    private TimeFormat() {
    }

    public static String format(long millis, FileConfiguration config) {
        long totalSeconds = Math.max(0L, (millis + 999L) / 1000L);
        if (totalSeconds == 0L) {
            return config.getString("time.zero", "0 с");
        }
        long hours = totalSeconds / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;

        String h = hours > 0L ? unit(config, "hours", "%value% ч", hours) : "";
        String m = minutes > 0L ? unit(config, "minutes", "%value% мин", minutes) : "";
        String s = seconds > 0L ? unit(config, "seconds", "%value% с", seconds) : "";

        String result = config.getString("time.format", "%h %m %s")
                .replace("%h", h)
                .replace("%m", m)
                .replace("%s", s)
                .trim()
                .replaceAll(" {2,}", " ");
        return result.isEmpty() ? config.getString("time.zero", "0 с") : result;
    }

    private static String unit(FileConfiguration config, String key, String fallback, long value) {
        return config.getString("time." + key, fallback).replace("%value%", String.valueOf(value));
    }
}
