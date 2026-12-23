package dev.campfiretimer;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;

public final class HandTorchManager {

    private final CampfireTimerPlugin plugin;
    private long lastCheck;

    public HandTorchManager(CampfireTimerPlugin plugin) {
        this.plugin = plugin;
    }

    public void tick() {
        Settings settings = plugin.settings();
        if (!settings.handTorchEnabled()) {
            return;
        }
        long now = System.currentTimeMillis();
        if (now - lastCheck < settings.handTorchIntervalMillis()) {
            return;
        }
        lastCheck = now;
        double chance = settings.handTorchChancePercent();
        if (chance <= 0.0) {
            return;
        }
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (ThreadLocalRandom.current().nextDouble(100.0) >= chance) {
                continue;
            }
            if (decayHeldTorch(player)) {
                plugin.messages().send(player, "torch-extinguished");
            }
        }
    }

    private boolean decayHeldTorch(Player player) {
        PlayerInventory inventory = player.getInventory();
        if (TorchTimerManager.isTorch(inventory.getItemInMainHand().getType())) {
            return convertOne(player, inventory, true);
        }
        if (TorchTimerManager.isTorch(inventory.getItemInOffHand().getType())) {
            return convertOne(player, inventory, false);
        }
        return false;
    }

    private boolean convertOne(Player player, PlayerInventory inventory, boolean mainHand) {
        ItemStack item = mainHand ? inventory.getItemInMainHand() : inventory.getItemInOffHand();
        if (item.getAmount() <= 1) {
            ItemStack stick = new ItemStack(Material.STICK, 1);
            if (mainHand) {
                inventory.setItemInMainHand(stick);
            } else {
                inventory.setItemInOffHand(stick);
            }
            return true;
        }
        item.setAmount(item.getAmount() - 1);
        Map<Integer, ItemStack> leftover = inventory.addItem(new ItemStack(Material.STICK, 1));
        for (ItemStack extra : leftover.values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), extra);
        }
        return true;
    }
}
