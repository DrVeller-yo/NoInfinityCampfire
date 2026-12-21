package dev.campfiretimer;

import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;

import java.util.HashMap;
import java.util.Map;

public final class Messages {

    private final String prefix;
    private final Map<String, String> texts;

    private Messages(String prefix, Map<String, String> texts) {
        this.prefix = prefix;
        this.texts = texts;
    }

    public static Messages load(FileConfiguration config) {
        Map<String, String> texts = new HashMap<>();
        ConfigurationSection section = config.getConfigurationSection("messages");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                String value = section.getString(key);
                if (value != null) {
                    texts.put(key, color(value));
                }
            }
        }
        String prefix = color(config.getString("messages.prefix", ""));
        return new Messages(prefix, texts);
    }

    private static String color(String text) {
        return ChatColor.translateAlternateColorCodes('&', text);
    }

    public String raw(String key, String... placeholders) {
        String text = texts.getOrDefault(key, key);
        for (int i = 0; i + 1 < placeholders.length; i += 2) {
            text = text.replace("%" + placeholders[i] + "%", placeholders[i + 1]);
        }
        return text;
    }

    public void send(CommandSender to, String key, String... placeholders) {
        to.sendMessage(prefix + raw(key, placeholders));
    }

    public void sendRaw(CommandSender to, String key, String... placeholders) {
        to.sendMessage(raw(key, placeholders));
    }
}
