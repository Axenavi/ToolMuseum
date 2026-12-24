package com.axena.toolmuseum;

import com.destroystokyo.paper.event.entity.EntityAddToWorldEvent;
import com.destroystokyo.paper.event.entity.EntityRemoveFromWorldEvent;
import io.papermc.paper.event.player.PlayerItemFrameChangeEvent;
import io.papermc.paper.event.player.PrePlayerAttackEntityEvent;
import org.bukkit.Bukkit;
import org.bukkit.FluidCollisionMode;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Interaction;
import org.bukkit.entity.ItemFrame;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.util.BoundingBox;
import org.bukkit.util.RayTraceResult;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * Shows tools, armor, bows and elytra in item frames as 3D objects. The real item stays in the frame, which is hidden,
 * so it drops like any other framed item, and nothing is lost without this plugin.
 */
final class Showcases implements Listener {

    /** On frames that a player filled with a tool. Frames from before are left alone. */
    private static final NamespacedKey MARK = new NamespacedKey("toolmuseum", "showcase");
    private static final int REACH = 6;
    private static final int LOOK_TICKS = 3;
    private static final int CHECK_EVERY = 7;
    private static final int TURN_EVERY = Showcase.TURN_TICKS / LOOK_TICKS;

    private final ToolMuseum plugin;
    private final Function<ItemStack, Exhibit> look;
    private final BiConsumer<Player, ItemStack> open;
    private final Map<UUID, Showcase> byFrame = new HashMap<>();
    private final Map<UUID, Showcase> byButton = new HashMap<>();
    private final Map<UUID, Showcase> watching = new HashMap<>();
    private boolean enabled;
    private boolean spin;
    private int runs;

    /**
     * @param look finds out everything about a tool
     * @param open shows a player every block a tool has broken
     */
    Showcases(ToolMuseum plugin, Function<ItemStack, Exhibit> look, BiConsumer<Player, ItemStack> open) {
        this.plugin = plugin;
        this.look = look;
        this.open = open;
        Bukkit.getScheduler().runTaskTimer(plugin, this::tick, LOOK_TICKS, LOOK_TICKS);
    }

    void load(boolean enabled, boolean spin) {
        closeAll();
        this.enabled = enabled;
        this.spin = spin;
        if (!enabled) return;
        for (World world : Bukkit.getWorlds()) {
            for (ItemFrame frame : world.getEntitiesByClass(ItemFrame.class)) {
                if (isMarked(frame)) show(frame);
            }
        }
    }

    void closeAll() {
        List.copyOf(byFrame.values()).forEach(this::close);
    }

    private static boolean isMarked(ItemFrame frame) {
        return frame.getPersistentDataContainer().has(MARK);
    }

    private void show(ItemFrame frame) {
        Showcase old = byFrame.get(frame.getUniqueId());
        if (old != null) close(old);
        if (!enabled || !frame.isValid()) return;
        ItemStack tool = frame.getItem();
        if (!Tools.fitsShowcase(tool)) {
            frame.getPersistentDataContainer().remove(MARK);
            return;
        }
        Showcase showcase = new Showcase(frame, tool);
        byFrame.put(frame.getUniqueId(), showcase);
        byButton.put(showcase.button().getUniqueId(), showcase);
        Bukkit.getOnlinePlayers().forEach(player -> player.hideEntity(plugin, frame));
    }

    private void close(Showcase showcase) {
        byFrame.remove(showcase.frame().getUniqueId(), showcase);
        byButton.remove(showcase.button().getUniqueId());
        watching.values().removeIf(showcase::equals);
        showcase.remove();
        Bukkit.getOnlinePlayers().forEach(player -> player.showEntity(plugin, showcase.frame()));
    }

    // Frames

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFrameChange(PlayerItemFrameChangeEvent event) {
        if (!enabled || event.getAction() != PlayerItemFrameChangeEvent.ItemFrameChangeAction.PLACE) return;
        Player player = event.getPlayer();
        if (!Tools.fitsShowcase(event.getItemStack()) || player.isSneaking() || !player.hasPermission("toolmuseum.showcase")) return;
        ItemFrame frame = event.getItemFrame();
        // The tool is not in the frame yet.
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!frame.isValid() || !Tools.fitsShowcase(frame.getItem())) return;
            frame.getPersistentDataContainer().set(MARK, PersistentDataType.BOOLEAN, true);
            show(frame);
        });
    }

    @EventHandler
    public void onLoad(EntityAddToWorldEvent event) {
        if (enabled && event.getEntity() instanceof ItemFrame frame && isMarked(frame)) {
            Bukkit.getScheduler().runTask(plugin, () -> show(frame));
        }
    }

    @EventHandler
    public void onUnload(EntityRemoveFromWorldEvent event) {
        Showcase showcase = byFrame.get(event.getEntity().getUniqueId());
        // While the server stops, no more tasks can be started.
        if (showcase == null || !plugin.isEnabled()) return;
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (byFrame.get(showcase.frame().getUniqueId()) == showcase) close(showcase);
        });
    }

    // Players

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        byFrame.values().forEach(showcase -> event.getPlayer().hideEntity(plugin, showcase.frame()));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        watching.remove(event.getPlayer().getUniqueId());
    }

    @EventHandler(ignoreCancelled = true)
    public void onClick(PlayerInteractEntityEvent event) {
        Showcase showcase = byButton.get(event.getRightClicked().getUniqueId());
        if (showcase == null) return;
        event.setCancelled(true);
        // Only tools have a list of blocks.
        if (event.getHand() == EquipmentSlot.HAND && Tools.isTool(showcase.tool())) open.accept(event.getPlayer(), showcase.tool());
    }

    /** Hits the hidden frame instead, so the tool drops as usual, and protection plugins can stop it. */
    @EventHandler
    public void onHit(PrePlayerAttackEntityEvent event) {
        Showcase showcase = byButton.get(event.getAttacked().getUniqueId());
        if (showcase == null) return;
        event.setCancelled(true);
        Player player = event.getPlayer();
        Bukkit.getScheduler().runTask(plugin, () -> {
            if (!player.isOnline() || byFrame.get(showcase.frame().getUniqueId()) != showcase) return;
            if (showcase.frame().isValid()) player.attack(showcase.frame());
            check(showcase);
        });
    }

    // Every few ticks

    private void tick() {
        if (byFrame.isEmpty()) return;
        runs++;
        if (runs % CHECK_EVERY == 0) List.copyOf(byFrame.values()).forEach(this::check);
        if (spin && runs % TURN_EVERY == 0) byFrame.values().forEach(Showcase::turn);
        for (Player player : Bukkit.getOnlinePlayers()) {
            Showcase before = watching.get(player.getUniqueId());
            Showcase now = lookedAt(player, before);
            if (now == before) continue;
            if (before != null) player.hideEntity(plugin, before.text());
            if (now == null) {
                watching.remove(player.getUniqueId());
            } else {
                now.write(look);
                player.showEntity(plugin, now.text());
                watching.put(player.getUniqueId(), now);
            }
        }
    }

    /** Other plugins may have changed the frame or removed the display. */
    private void check(Showcase showcase) {
        ItemFrame frame = showcase.frame();
        if (!frame.isValid()) {
            close(showcase);
        } else if (!showcase.isWhole() || !frame.getItem().equals(showcase.tool())) {
            show(frame);
        }
    }

    /** Returns null if the player looks at no showcase. Looking from the tool to its text does not count as looking away. */
    private Showcase lookedAt(Player player, Showcase before) {
        Location eye = player.getEyeLocation();
        Showcase closest = null;
        double distance = REACH;
        for (Showcase showcase : byFrame.values()) {
            Entity button = showcase.button();
            if (!button.getWorld().equals(eye.getWorld()) || button.getLocation().distanceSquared(eye) > REACH * REACH) continue;
            double hit = distance(eye, button.getBoundingBox());
            if (hit < distance) {
                closest = showcase;
                distance = hit;
            }
        }
        if (closest == null && before != null && before.button().isValid() && before.button().getWorld().equals(eye.getWorld())) {
            distance = distance(eye, before.button().getBoundingBox().expand(0.1, 0.9, 0.1));
            if (distance < REACH) closest = before;
        }
        if (closest == null || distance <= 0) return closest;
        return eye.getWorld().rayTraceBlocks(eye, eye.getDirection(), distance, FluidCollisionMode.NEVER, true) == null ? closest : null;
    }

    private static double distance(Location eye, BoundingBox box) {
        if (box.contains(eye.toVector())) return 0;
        RayTraceResult hit = box.rayTrace(eye.toVector(), eye.getDirection(), REACH);
        return hit == null ? Double.MAX_VALUE : hit.getHitPosition().distance(eye.toVector());
    }
}
