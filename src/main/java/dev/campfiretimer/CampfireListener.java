package dev.campfiretimer;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.Campfire;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockIgniteEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public final class CampfireListener implements Listener {

    private final CampfireTimerPlugin plugin;

    public CampfireListener(CampfireTimerPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(ignoreCancelled = true, priority = EventPriority.HIGH)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }
        BlockData data = block.getBlockData();
        if (!(data instanceof Campfire campfire)) {
            return;
        }
        Player player = event.getPlayer();
        Settings settings = plugin.settings();
        Location location = block.getLocation();

        // Shift+Right-click: show the remaining burn time.
        if (player.isSneaking()) {
            if (!settings.checkEnabled() || !player.hasPermission(Permissions.USE)) {
                return;
            }
            event.setCancelled(true);
            if (!campfire.isLit()) {
                plugin.messages().send(player, "not-lit");
                return;
            }
            CampfireTimerManager.CheckResult result = plugin.timers().check(location);
            if (!result.tracked()) {
                plugin.messages().send(player, "not-tracked");
                return;
            }
            plugin.messages().sendWithSaveLink(player, "remaining", saveCommand(location),
                    "time", time(result.remainingMillis()),
                    "max", time(result.maxMillis()));
            return;
        }

        ItemStack item = handItem(event);
        if (item == null) {
            return;
        }
        Material type = item.getType();

        // Right-click with a fuel item: extend the burn time.
        Long fuelMillis = settings.fuels().get(type);
        if (fuelMillis != null && settings.fuelEnabled() && campfire.isLit()) {
            if (!player.hasPermission(Permissions.USE)) {
                return;
            }
            event.setCancelled(true);
            handleFuel(player, item, location, fuelMillis);
            return;
        }

        // Lighting with flint and steel or a fire charge. The block becomes lit after this event.
        if ((type == Material.FLINT_AND_STEEL || type == Material.FIRE_CHARGE) && !campfire.isLit()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.timers().ignite(location));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        Block block = event.getBlockPlaced();
        Location location = block.getLocation();

        if (block.getBlockData() instanceof Campfire campfire && campfire.isLit()) {
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.timers().ignite(location));
        }

        if (TorchTimerManager.isTorch(block.getType())) {
            plugin.getServer().getScheduler().runTask(plugin, () -> plugin.torches().place(location));
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onBlockIgnite(BlockIgniteEvent event) {
        Block block = event.getBlock();
        if (!(block.getBlockData() instanceof Campfire)) {
            return;
        }
        Location location = block.getLocation();
        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.timers().ignite(location));
    }

    private static ItemStack handItem(PlayerInteractEvent event) {
        Player player = event.getPlayer();
        if (event.getHand() == EquipmentSlot.OFF_HAND) {
            return player.getInventory().getItemInOffHand();
        }
        if (event.getHand() == EquipmentSlot.HAND) {
            return player.getInventory().getItemInMainHand();
        }
        return event.getItem();
    }

    private void handleFuel(Player player, ItemStack item, Location location, long fuelMillis) {
        Settings settings = plugin.settings();
        Messages messages = plugin.messages();
        CampfireTimerManager.ExtendResult result = plugin.timers().extendByFuel(location, fuelMillis);
        switch (result.status()) {
            case NOT_LIT -> messages.send(player, "not-lit");
            case NOT_TRACKED -> messages.send(player, "not-tracked");
            case ALREADY_MAX -> messages.send(player, "already-max",
                    "max", time(settings.maxBurnMillis()));
            case EXTENDED -> {
                if (settings.consumeFuel() && player.getGameMode() != GameMode.CREATIVE) {
                    item.setAmount(item.getAmount() - 1);
                }
                if (settings.extendSound()) {
                    player.getWorld().playSound(location, Sound.ITEM_FLINTANDSTEEL_USE, 1.0f, 1.0f);
                }
                messages.send(player, "extended",
                        "added", time(result.addedMillis()),
                        "time", time(result.remainingMillis()),
                        "max", time(settings.maxBurnMillis()));
            }
        }
    }

    private static String saveCommand(Location location) {
        return "/campfire save " + location.getWorld().getName() + " "
                + location.getBlockX() + " " + location.getBlockY() + " " + location.getBlockZ();
    }

    private String time(long millis) {
        return TimeFormat.format(millis, plugin.getConfig());
    }
}
