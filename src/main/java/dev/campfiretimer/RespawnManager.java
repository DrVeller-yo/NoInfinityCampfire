package dev.campfiretimer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerRespawnEvent;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class RespawnManager implements Listener {

    private final CampfireTimerPlugin plugin;
    private final File file;
    private final Map<UUID, Location> saved = new LinkedHashMap<>();

    public RespawnManager(CampfireTimerPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "respawns.yml");
    }

    private static Location toBlock(Location location) {
        return new Location(location.getWorld(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    private static String key(Location blockLocation) {
        World world = blockLocation.getWorld();
        String worldName = world == null ? "?" : world.getName();
        return worldName + ":" + blockLocation.getBlockX() + ":" + blockLocation.getBlockY() + ":" + blockLocation.getBlockZ();
    }

    public void load() {
        saved.clear();
        if (!file.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        for (Map<?, ?> map : yaml.getMapList("respawns")) {
            Object uuid = map.get("uuid");
            Object worldName = map.get("world");
            Object x = map.get("x");
            Object y = map.get("y");
            Object z = map.get("z");
            if (!(uuid instanceof String id) || !(worldName instanceof String name)
                    || !(x instanceof Number nx) || !(y instanceof Number ny) || !(z instanceof Number nz)) {
                continue;
            }
            World world = Bukkit.getWorld(name);
            if (world == null) {
                continue;
            }
            try {
                saved.put(UUID.fromString(id), new Location(world, nx.intValue(), ny.intValue(), nz.intValue()));
            } catch (IllegalArgumentException ignored) {
                // skip invalid uuid
            }
        }
    }

    public void save() {
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map.Entry<UUID, Location> entry : saved.entrySet()) {
            Location location = entry.getValue();
            if (location.getWorld() == null) {
                continue;
            }
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("uuid", entry.getKey().toString());
            map.put("world", location.getWorld().getName());
            map.put("x", location.getBlockX());
            map.put("y", location.getBlockY());
            map.put("z", location.getBlockZ());
            list.add(map);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("respawns", list);
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Cannot create plugin folder for respawns.yml");
                return;
            }
            yaml.save(file);
        } catch (IOException exception) {
            plugin.getLogger().warning("Cannot save respawns.yml: " + exception.getMessage());
        }
    }

    /** Saves the player at the given campfire. The previous save is replaced. */
    public void saveAt(Player player, Location campfireLocation) {
        saved.put(player.getUniqueId(), toBlock(campfireLocation));
        save();
        plugin.messages().send(player, "respawn-saved");
    }

    public Location savedCampfire(UUID playerId) {
        return saved.get(playerId);
    }

    /** Notifies players who saved at this campfire that it went out and clears their save. */
    public void onCampfireExtinguished(Location location) {
        Location blockLocation = toBlock(location);
        String k = key(blockLocation);
        boolean changed = false;
        Iterator<Map.Entry<UUID, Location>> iterator = saved.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, Location> entry = iterator.next();
            if (!key(entry.getValue()).equals(k)) {
                continue;
            }
            iterator.remove();
            changed = true;
            Player player = Bukkit.getPlayer(entry.getKey());
            if (player != null && player.isOnline()) {
                plugin.messages().send(player, "respawn-campfire-out");
            }
        }
        if (changed) {
            save();
        }
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        Location location = saved.get(player.getUniqueId());
        if (location == null) {
            return;
        }
        World world = location.getWorld();
        if (world == null) {
            saved.remove(player.getUniqueId());
            save();
            return;
        }
        Block block = location.getBlock();
        if (block.getBlockData() instanceof Campfire campfire && campfire.isLit()) {
            event.setRespawnLocation(findSafeSpot(location));
        } else {
            saved.remove(player.getUniqueId());
            save();
            event.setRespawnLocation(world.getSpawnLocation());
        }
    }

    private static Location findSafeSpot(Location campfire) {
        Location base = campfire.clone().add(0.5, 1.0, 0.5);
        for (int dy = 0; dy <= 3; dy++) {
            Location candidate = base.clone().add(0, dy, 0);
            Block feet = candidate.getBlock();
            Block head = candidate.clone().add(0, 1, 0).getBlock();
            if (feet.isPassable() && head.isPassable() && !feet.isLiquid() && !head.isLiquid()) {
                return candidate;
            }
        }
        return base;
    }
}
