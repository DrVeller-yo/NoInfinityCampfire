package dev.campfiretimer;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CampfireTimerManager {

    public enum ExtendStatus {
        EXTENDED, ALREADY_MAX, NOT_LIT, NOT_TRACKED
    }

    public record ExtendResult(ExtendStatus status, long addedMillis, long remainingMillis) {
    }

    public enum SetStatus {
        SET, EXTINGUISHED, NOT_LIT
    }

    public record SetResult(SetStatus status, long seconds) {
    }

    public enum ExtinguishStatus {
        EXTINGUISHED, NOT_LIT
    }

    public record CheckResult(boolean tracked, boolean lit, long remainingMillis, long maxMillis) {
    }

    public record TimerView(String world, int x, int y, int z, long remainingMillis) {
    }

    private static final class TimerEntry {
        private final Location location;
        private long expiresAt;

        private TimerEntry(Location location, long expiresAt) {
            this.location = location;
            this.expiresAt = expiresAt;
        }
    }

    private final CampfireTimerPlugin plugin;
    private final Map<String, TimerEntry> timers = new LinkedHashMap<>();
    private final File timersFile;
    private long lastTick;

    public CampfireTimerManager(CampfireTimerPlugin plugin) {
        this.plugin = plugin;
        this.timersFile = new File(plugin.getDataFolder(), "timers.yml");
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
        timers.clear();
        if (!plugin.settings().saveTimers() || !timersFile.exists()) {
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(timersFile);
        for (Map<?, ?> map : yaml.getMapList("timers")) {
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
            timers.put(key(location), new TimerEntry(location, ne.longValue()));
        }
    }

    public void save() {
        if (!plugin.settings().saveTimers()) {
            return;
        }
        List<Map<String, Object>> list = new ArrayList<>();
        for (TimerEntry entry : timers.values()) {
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
        yaml.set("timers", list);
        try {
            if (!plugin.getDataFolder().exists() && !plugin.getDataFolder().mkdirs()) {
                plugin.getLogger().warning("Cannot create plugin folder for timers.yml");
                return;
            }
            yaml.save(timersFile);
        } catch (IOException exception) {
            plugin.getLogger().warning("Cannot save timers.yml: " + exception.getMessage());
        }
    }

    public void saveIfEnabled() {
        if (plugin.settings().saveTimers()) {
            save();
        }
    }

    /**
     * Starts the timer for a campfire that was just lit. Does nothing if the campfire is not lit
     * or if it is already tracked.
     */
    public void ignite(Location location) {
        Location blockLocation = toBlock(location);
        Block block = blockLocation.getBlock();
        if (!(block.getBlockData() instanceof Campfire campfire) || !campfire.isLit()) {
            return;
        }
        String k = key(blockLocation);
        if (!timers.containsKey(k)) {
            long now = System.currentTimeMillis();
            timers.put(k, new TimerEntry(blockLocation, now + plugin.settings().burnMillis()));
            save();
        }
    }

    public CheckResult check(Location location) {
        Location blockLocation = toBlock(location);
        Block block = blockLocation.getBlock();
        Settings settings = plugin.settings();
        if (!(block.getBlockData() instanceof Campfire campfire) || !campfire.isLit()) {
            return new CheckResult(false, false, 0L, settings.maxBurnMillis());
        }
        long now = System.currentTimeMillis();
        String k = key(blockLocation);
        TimerEntry entry = timers.get(k);
        if (entry == null) {
            if (!settings.registerUntracked()) {
                return new CheckResult(false, true, 0L, settings.maxBurnMillis());
            }
            entry = new TimerEntry(blockLocation, now + settings.burnMillis());
            timers.put(k, entry);
            save();
        }
        long remaining = Math.max(0L, entry.expiresAt - now);
        return new CheckResult(true, true, remaining, settings.maxBurnMillis());
    }

    public ExtendResult extendByFuel(Location location, long addMillis) {
        return extendInternal(location, addMillis, false);
    }

    public ExtendResult extendBy(Location location, long addMillis) {
        return extendInternal(location, addMillis, true);
    }

    private ExtendResult extendInternal(Location location, long addMillis, boolean forceRegister) {
        Location blockLocation = toBlock(location);
        Block block = blockLocation.getBlock();
        Settings settings = plugin.settings();
        if (!(block.getBlockData() instanceof Campfire campfire) || !campfire.isLit()) {
            return new ExtendResult(ExtendStatus.NOT_LIT, 0L, 0L);
        }
        long now = System.currentTimeMillis();
        long max = settings.maxBurnMillis();
        String k = key(blockLocation);
        TimerEntry entry = timers.get(k);
        boolean created = false;
        if (entry == null) {
            if (!forceRegister && !settings.registerUntracked()) {
                return new ExtendResult(ExtendStatus.NOT_TRACKED, 0L, 0L);
            }
            entry = new TimerEntry(blockLocation, now + settings.burnMillis());
            timers.put(k, entry);
            created = true;
        }
        long remaining = Math.max(0L, entry.expiresAt - now);
        if (remaining >= max) {
            if (created) {
                save();
            }
            return new ExtendResult(ExtendStatus.ALREADY_MAX, 0L, max);
        }
        long newRemaining = Math.min(max, remaining + Math.max(0L, addMillis));
        long added = newRemaining - remaining;
        if (added <= 0L) {
            if (created) {
                save();
            }
            return new ExtendResult(ExtendStatus.ALREADY_MAX, 0L, remaining);
        }
        entry.expiresAt = now + newRemaining;
        save();
        return new ExtendResult(ExtendStatus.EXTENDED, added, newRemaining);
    }

    public SetResult setRemaining(Location location, long seconds) {
        Location blockLocation = toBlock(location);
        Block block = blockLocation.getBlock();
        if (!(block.getBlockData() instanceof Campfire campfire) || !campfire.isLit()) {
            return new SetResult(SetStatus.NOT_LIT, 0L);
        }
        if (seconds <= 0L) {
            extinguish(location);
            return new SetResult(SetStatus.EXTINGUISHED, 0L);
        }
        long maxSeconds = Math.max(1L, plugin.settings().maxBurnMillis() / 1000L);
        long clamped = Math.min(seconds, maxSeconds);
        timers.put(key(blockLocation), new TimerEntry(blockLocation, System.currentTimeMillis() + clamped * 1000L));
        save();
        return new SetResult(SetStatus.SET, clamped);
    }

    public ExtinguishStatus extinguish(Location location) {
        Location blockLocation = toBlock(location);
        Block block = blockLocation.getBlock();
        timers.remove(key(blockLocation));
        if (!(block.getBlockData() instanceof Campfire campfire) || !campfire.isLit()) {
            save();
            return ExtinguishStatus.NOT_LIT;
        }
        campfire.setLit(false);
        block.setBlockData(campfire, false);
        playExtinguishEffects(blockLocation);
        save();
        plugin.respawns().onCampfireExtinguished(blockLocation);
        return ExtinguishStatus.EXTINGUISHED;
    }

    public List<TimerView> snapshot() {
        long now = System.currentTimeMillis();
        List<TimerView> result = new ArrayList<>();
        for (TimerEntry entry : timers.values()) {
            Location location = entry.location;
            String world = location.getWorld() == null ? "?" : location.getWorld().getName();
            result.add(new TimerView(world, location.getBlockX(), location.getBlockY(), location.getBlockZ(),
                    Math.max(0L, entry.expiresAt - now)));
        }
        return result;
    }

    /**
     * Called every server tick. Does the real work once per configured check interval.
     */
    public void tick() {
        Settings settings = plugin.settings();
        long now = System.currentTimeMillis();
        long intervalMs = settings.checkIntervalTicks() * 50L;
        if (now - lastTick < intervalMs) {
            return;
        }
        lastTick = now;
        if (timers.isEmpty()) {
            return;
        }
        boolean changed = false;
        Iterator<Map.Entry<String, TimerEntry>> iterator = timers.entrySet().iterator();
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
            BlockData data = block.getBlockData();
            if (!(data instanceof Campfire campfire)) {
                iterator.remove();
                changed = true;
                continue;
            }
            if (!campfire.isLit()) {
                iterator.remove();
                changed = true;
                plugin.respawns().onCampfireExtinguished(location);
                continue;
            }
            if (now >= entry.expiresAt) {
                campfire.setLit(false);
                block.setBlockData(campfire, false);
                playExtinguishEffects(location);
                iterator.remove();
                changed = true;
                plugin.respawns().onCampfireExtinguished(location);
            }
        }
        if (changed) {
            save();
        }
    }

    private void playExtinguishEffects(Location location) {
        Settings settings = plugin.settings();
        World world = location.getWorld();
        if (world == null) {
            return;
        }
        if (settings.extinguishSound()) {
            world.playSound(location, Sound.BLOCK_FIRE_EXTINGUISH, 1.0f, 1.0f);
        }
        if (settings.extinguishParticles()) {
            world.spawnParticle(smokeParticle(), location.clone().add(0.5, 0.5, 0.5), 20, 0.25, 0.25, 0.25, 0.01);
        }
    }

    private static Particle smokeParticle() {
        try {
            return Particle.valueOf("SMOKE");
        } catch (IllegalArgumentException exception) {
            return Particle.valueOf("SMOKE_NORMAL");
        }
    }
}
