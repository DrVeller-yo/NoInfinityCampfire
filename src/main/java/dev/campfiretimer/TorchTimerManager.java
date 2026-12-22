package dev.campfiretimer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TorchTimerManager {

    private static final class TimerEntry {
        private final Location location;
        private long expiresAt;

        private TimerEntry(Location location, long expiresAt) {
            this.location = location;
            this.expiresAt = expiresAt;
        }
    }

    private final CampfireTimerPlugin plugin;
    private final Map<String, TimerEntry> torches = new LinkedHashMap<>();
    private final File torchesFile;
    private long lastTick;

    public TorchTimerManager(CampfireTimerPlugin plugin) {
        this.plugin = plugin;
        this.torchesFile = new File(plugin.getDataFolder(), "torches.yml");
    }

    private static Location toBlock(Location location) {
        return new Location(location.getWorld(), location.getBlockX(), location.getBlockY(), location.getBlockZ());
    }

    private static String key(Location blockLocation) {
        World world = blockLocation.getWorld();
        String worldName = world == null ? "?" : world.getName();
        return worldName + ":" + blockLocation.getBlockX() + ":" + blockLocation.getBlockY() + ":" + blockLocation.getBlockZ();
    }

    public static boolean isTorch(Material material) {
        return material == Material.TORCH
                || material == Material.WALL_TORCH
                || material == Material.SOUL_TORCH
                || material == Material.SOUL_WALL_TORCH;
    }

    public void load() {
        torches.clear();
        if (!plugin.settings().saveTorches() || !torchesFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(torchesFile);
        for (Map<?, ?> map : yaml.getMapList("torches")) {
            Object worldName = map.get("world");
            Object x = map.get("x");
            Object y = map.get("y");
            Object z = map.get("z");
            Object expiresAt = map.get("expires-at");
            if (!(worldName instanceof String name) || !(x instanceof Number nx) || !(y instanceof Number ny)
                    || !(z instanceof Number nz) || !(expiresAt instanceof Number ne)) {
                continue;
            }
            World world = Bukkit.getWorld(name);
            if (world == null) {
                continue;
            }
            Location location = new Location(world, nx.intValue(), ny.intValue(), nz.intValue());
            torches.put(key(location), new TimerEntry(location, ne.longValue()));
        }
    }

    public void save() {
        if (!plugin.settings().saveTorches()) {
            return;
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (TimerEntry entry : torches.values()) {
            Location location = entry.location;
            if (location.getWorld() == null) {
                continue;
            }
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("world", location.getWorld().getName());
            map.put("x", location.getBlockX());
            map.put("y", location.getBlockY());
            map.put("z", location.getBlockZ());
            map.put("expires-at", entry.expiresAt);
            list.add(map);
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("torches", list);
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Cannot create plugin folder for torches.yml");
                return;
            }
            yaml.save(torchesFile);
        } catch (IOException exception) {
            plugin.getLogger().warning("Cannot save torches.yml: " + exception.getMessage());
        }
    }

    public void saveIfEnabled() {
        if (plugin.settings().saveTorches()) {
            save();
        }
    }

    public int size() {
        return torches.size();
    }

    public void place(Location location) {
        if (!plugin.settings().torchEnabled()) {
            return;
        }
        Location blockLocation = toBlock(location);
        Block block = blockLocation.getBlock();
        if (!isTorch(block.getType())) {
            return;
        }
        String k = key(blockLocation);
        if (!torches.containsKey(k)) {
            long now = System.currentTimeMillis();
            torches.put(k, new TimerEntry(blockLocation, now + plugin.settings().torchLifetimeMillis()));
            save();
        }
    }

    public void tick() {
        if (!plugin.settings().torchEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        long intervalMs = plugin.settings().checkIntervalTicks() * 50L;
        if (now - lastTick < intervalMs) {
            return;
        }
        lastTick = now;
        if (torches.isEmpty()) {
            return;
        }
        boolean changed = false;
        Iterator<Map.Entry<String, TimerEntry>> iterator = torches.entrySet().iterator();
        while (iterator.hasNext()) {
            TimerEntry entry = iterator.next().getValue();
            Location location = entry.location;
            World world = location.getWorld();
            if (world == null) {
                iterator.remove();
                changed = true;
                continue;
            }
            if (!world.isChunkLoaded(location.getBlockX() >> 4, location.getBlockZ() >> 4)) {
                continue;
            }
            Block block = location.getBlock();
            if (!isTorch(block.getType())) {
                iterator.remove();
                changed = true;
                continue;
            }
            if (now >= entry.expiresAt) {
                block.setType(Material.AIR, false);
                iterator.remove();
                changed = true;
            }
        }
        if (changed) {
            save();
        }
    }
}
