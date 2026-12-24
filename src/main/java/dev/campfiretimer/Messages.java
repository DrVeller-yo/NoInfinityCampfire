package dev.campfiretimer;

import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.HoverEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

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

    /** Sends a message followed by a clickable text that runs the given command. */
    public void sendWithSaveLink(Player player, String key, String command, String... placeholders) {
        BaseComponent[] main = TextComponent.fromLegacyText(prefix + raw(key, placeholders) + " ");
        BaseComponent[] link = TextComponent.fromLegacyText(raw("respawn-click"));
        String hover = raw("respawn-click-hover");
        for (BaseComponent part : link) {
            part.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
            part.setHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT,
                    TextComponent.fromLegacyText(hover)));
        }
        BaseComponent[] all = new BaseComponent[main.length + link.length];
        System.arraycopy(main, 0, all, 0, main.length);
        System.arraycopy(link, 0, all, main.length, link.length);
        player.spigot().sendMessage(all);
    }
}
