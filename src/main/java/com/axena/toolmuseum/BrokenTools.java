package com.axena.toolmuseum;

import io.papermc.paper.event.block.PlayerShearBlockEvent;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.GameMode;
import org.bukkit.Sound;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerItemDamageEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.inventory.ItemStack;

/** Keeps the last point of durability, and stops players from using a tool that has nothing else left. */
final class BrokenTools implements Listener {

    private boolean enabled;

    void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    private boolean isBroken(ItemStack tool) {
        return enabled && Tools.isTool(tool) && Tools.isBroken(tool);
    }

    private boolean holdsBroken(Player player) {
        return player.getGameMode() != GameMode.CREATIVE && isBroken(player.getInventory().getItemInMainHand());
    }

    private static void remind(Player player) {
        player.sendActionBar(Component.text("This tool is broken. Mend or repair it to use it again.", NamedTextColor.RED));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWear(PlayerItemDamageEvent event) {
        ItemStack tool = event.getItem();
        if (!enabled || !Tools.isTool(tool)) return;
        int left = Tools.durability(tool);
        if (left <= 1) {
            event.setCancelled(true);
            return;
        }
        if (left - event.getDamage() > 1) return;
        event.setDamage(left - 1);
        Player player = event.getPlayer();
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.8f, 1);
        player.sendMessage(Component.text("Your ", NamedTextColor.GOLD).append(Tools.name(tool))
                .append(Component.text(" is broken. Mend or repair it to use it again.")));
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onMine(BlockBreakEvent event) {
        if (!holdsBroken(event.getPlayer())) return;
        event.setCancelled(true);
        remind(event.getPlayer());
    }

    /** Stops tilling, stripping bark and making paths, but still opens doors and chests. */
    @EventHandler(priority = EventPriority.LOW)
    public void onUse(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getPlayer().getGameMode() == GameMode.CREATIVE || !isBroken(event.getItem())) return;
        event.setUseItemInHand(Event.Result.DENY);
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onShear(PlayerShearEntityEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE || !isBroken(event.getItem())) return;
        event.setCancelled(true);
        remind(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onShear(PlayerShearBlockEvent event) {
        if (event.getPlayer().getGameMode() == GameMode.CREATIVE || !isBroken(event.getItem())) return;
        event.setCancelled(true);
        remind(event.getPlayer());
    }

    /** A broken sword or axe hits like an empty hand. */
    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    public void onHit(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player) || !(event.getEntity() instanceof LivingEntity) || !holdsBroken(player)) return;
        event.setDamage(Math.min(1, event.getDamage()));
        remind(player);
    }
}
