package dev.campfiretimer;

import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public final class CampfireCommand implements CommandExecutor, TabCompleter {

    private static final long MAX_COMMAND_SECONDS = 315_360_000L;

    private final CampfireTimerPlugin plugin;

    public CampfireCommand(CampfireTimerPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "help" : args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "help" -> sendHelp(sender, label);
            case "info" -> info(sender);
            case "save" -> save(sender, args);
            case "list" -> list(sender);
            case "extend" -> extend(sender, args);
            case "set" -> set(sender, args);
            case "extinguish" -> extinguish(sender);
            case "reload" -> reload(sender);
            default -> plugin.messages().send(sender, "unknown-command", "label", label);
        }
        return true;
    }

    private void sendHelp(CommandSender sender, String label) {
        Messages messages = plugin.messages();
        messages.send(sender, "help-header", "label", label);
        if (sender.hasPermission(Permissions.USE)) {
            messages.sendRaw(sender, "help-info", "label", label);
            messages.sendRaw(sender, "help-save", "label", label);
        }
        if (sender.hasPermission(Permissions.ADMIN)) {
            messages.sendRaw(sender, "help-list", "label", label);
            messages.sendRaw(sender, "help-extend", "label", label);
            messages.sendRaw(sender, "help-set", "label", label);
            messages.sendRaw(sender, "help-extinguish", "label", label);
            messages.sendRaw(sender, "help-reload", "label", label);
        }
    }

    private void info(CommandSender sender) {
        if (!sender.hasPermission(Permissions.USE)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        Player player = player(sender);
        if (player == null) {
            return;
        }
        Block target = requireTarget(player);
        if (target == null) {
            return;
        }
        CampfireTimerManager.CheckResult result = plugin.timers().check(target.getLocation());
        if (!result.lit()) {
            plugin.messages().send(player, "not-lit");
            return;
        }
        if (!result.tracked()) {
            plugin.messages().send(player, "not-tracked");
            return;
        }
        plugin.messages().sendWithSaveLink(player, "cmd-info", saveCommand(target.getLocation()),
                "time", time(result.remainingMillis()),
                "max", time(result.maxMillis()));
    }

    private void save(CommandSender sender, String[] args) {
        if (!sender.hasPermission(Permissions.USE)) {
            plugin.messages().send(sender, "no-permission");
            return;
        }
        Player player = player(sender);
        if (player == null) {
            return;
        }
        Block target = null;
        if (args.length >= 5) {
            target = blockAt(args[1], args[2], args[3], args[4]);
        }
        if (target == null) {
            target = targetBlock(player);
        }
        if (target == null) {
            plugin.messages().send(player, "no-target", "distance", formatReach(plugin.settings().commandReachDistance()));
            return;
        }
        if (!(target.getBlockData() instanceof Campfire campfire) || !campfire.isLit()) {
            plugin.messages().send(player, "not-lit");
            return;
        }
        plugin.respawns().saveAt(player, target.getLocation());
    }

    private Block blockAt(String worldName, String rawX, String rawY, String rawZ) {
        World world = org.bukkit.Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        try {
            int x = Integer.parseInt(rawX);
            int y = Integer.parseInt(rawY);
            int z = Integer.parseInt(rawZ);
            if (y < world.getMinHeight() || y >= world.getMaxHeight()) {
                return null;
            }
            return world.getBlockAt(x, y, z);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private static String saveCommand(Location location) {
        return "/campfire save " + location.getWorld().getName() + " "
                + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ();
    }

    private void list(CommandSender sender) {
        if (!hasAdmin(sender)) {
            return;
        }
        Messages messages = plugin.messages();
        List<CampfireTimerManager.TimerView> views = plugin.timers().snapshot();
        if (views.isEmpty()) {
            messages.send(sender, "no-timers");
            return;
        }
        messages.send(sender, "list-header", "count", String.valueOf(views.size()));
        for (CampfireTimerManager.TimerView view : views) {
            messages.sendRaw(sender, "list-entry",
                    "world", view.world(),
                    "x", String.valueOf(view.x()),
                    "y", String.valueOf(view.y()),
                    "z", String.valueOf(view.z()),
                    "time", time(view.remainingMillis()));
        }
    }

    private void extend(CommandSender sender, String[] args) {
        if (!hasAdmin(sender)) {
            return;
        }
        Player player = player(sender);
        if (player == null) {
            return;
        }
        Long seconds = parseSeconds(sender, args.length > 1 ? args[1] : null, false);
        if (seconds == null) {
            return;
        }
        Block target = requireTarget(player);
        if (target == null) {
            return;
        }
        Messages messages = plugin.messages();
        CampfireTimerManager.ExtendResult result = plugin.timers().extendBy(target.getLocation(), seconds * 1000L);
        switch (result.status()) {
            case NOT_LIT -> messages.send(player, "not-lit");
            case NOT_TRACKED -> messages.send(player, "not-tracked");
            case ALREADY_MAX -> messages.send(player, "already-max",
                    "max", time(plugin.settings().maxBurnMillis()));
            case EXTENDED -> messages.send(player, "cmd-extended",
                    "added", time(result.addedMillis()),
                    "time", time(result.remainingMillis()),
                    "max", time(plugin.settings().maxBurnMillis()));
        }
    }

    private void set(CommandSender sender, String[] args) {
        if (!hasAdmin(sender)) {
            return;
        }
        Player player = player(sender);
        if (player == null) {
            return;
        }
        Long seconds = parseSeconds(sender, args.length > 1 ? args[1] : null, true);
        if (seconds == null) {
            return;
        }
        Block target = requireTarget(player);
        if (target == null) {
            return;
        }
        Messages messages = plugin.messages();
        CampfireTimerManager.SetResult result = plugin.timers().setRemaining(target.getLocation(), seconds);
        switch (result.status()) {
            case NOT_LIT -> messages.send(player, "not-lit");
            case EXTINGUISHED -> messages.send(player, "cmd-extinguished");
            case SET -> messages.send(player, "cmd-set", "time", time(result.seconds() * 1000L));
        }
    }

    private void extinguish(CommandSender sender) {
        if (!hasAdmin(sender)) {
            return;
        }
        Player player = player(sender);
        if (player == null) {
            return;
        }
        Block target = requireTarget(player);
        if (target == null) {
            return;
        }
        Messages messages = plugin.messages();
        CampfireTimerManager.ExtinguishStatus status = plugin.timers().extinguish(target.getLocation());
        if (status == CampfireTimerManager.ExtinguishStatus.EXTINGUISHED) {
            messages.send(player, "cmd-extinguished");
        } else {
            messages.send(player, "not-lit");
        }
    }

    private void reload(CommandSender sender) {
        if (!hasAdmin(sender)) {
            return;
        }
        plugin.reloadAll();
        plugin.messages().send(sender, "reloaded");
    }

    private boolean hasAdmin(CommandSender sender) {
        if (!sender.hasPermission(Permissions.ADMIN)) {
            plugin.messages().send(sender, "no-permission");
            return false;
        }
        return true;
    }

    private Player player(CommandSender sender) {
        if (sender instanceof Player player) {
            return player;
        }
        plugin.messages().send(sender, "player-only");
        return null;
    }

    private Long parseSeconds(CommandSender sender, String raw, boolean allowZero) {
        long min = allowZero ? 0L : 1L;
        if (raw != null) {
            try {
                long value = Long.parseLong(raw);
                if (value >= min && value <= MAX_COMMAND_SECONDS) {
                    return value;
                }
            } catch (NumberFormatException ignored) {
                // fall through to the error message
            }
        }
        plugin.messages().send(sender, "bad-time",
                "min", String.valueOf(min),
                "limit", String.valueOf(MAX_COMMAND_SECONDS));
        return null;
    }

    private Block requireTarget(Player player) {
        Block target = targetBlock(player);
        if (target == null) {
            plugin.messages().send(player, "no-target", "distance", formatReach(plugin.settings().commandReachDistance()));
        }
        return target;
    }

    private Block targetBlock(Player player) {
        double reach = plugin.settings().commandReachDistance();
        if (reach <= 0.0) {
            return null;
        }
        Block target = player.getTargetBlockExact((int) Math.ceil(reach), FluidCollisionMode.NEVER);
        if (target == null || target.getWorld() != player.getWorld()) {
            return null;
        }
        Location center = target.getLocation().add(0.5, 0.5, 0.5);
        double limit = reach + 0.87;
        if (center.distanceSquared(player.getEyeLocation()) > limit * limit) {
            return null;
        }
        return target;
    }

    private static String formatReach(double reach) {
        if (reach == Math.rint(reach)) {
            return String.valueOf((long) reach);
        }
        return String.valueOf(reach);
    }

    private String time(long millis) {
        return TimeFormat.format(millis, plugin.getConfig());
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length != 1) {
            return Collections.emptyList();
        }
        String prefix = args[0].toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        addSuggestion(result, prefix, "help");
        if (sender.hasPermission(Permissions.USE)) {
            addSuggestion(result, prefix, "info");
            addSuggestion(result, prefix, "save");
        }
        if (sender.hasPermission(Permissions.ADMIN)) {
            addSuggestion(result, prefix, "list");
            addSuggestion(result, prefix, "extend");
            addSuggestion(result, prefix, "set");
            addSuggestion(result, prefix, "extinguish");
            addSuggestion(result, prefix, "reload");
        }
        return result;
    }

    private static void addSuggestion(List<String> result, String prefix, String value) {
        if (value.startsWith(prefix)) {
            result.add(value);
        }
    }
}
