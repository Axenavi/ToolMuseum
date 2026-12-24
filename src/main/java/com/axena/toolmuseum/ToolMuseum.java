package com.axena.toolmuseum;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.OfflinePlayer;
import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.PlayerItemBreakEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;
import java.util.stream.Stream;

public class ToolMuseum extends JavaPlugin implements Listener, TabExecutor {

    private static final long SAVE_TICKS = 30 * 20L;

    private UpdateCheck updates;
    private ReloadCommand reload;
    private MuseumStore store;
    private BrokenTools brokenTools;
    private BrokenToolsPack pack;
    private Showcases showcases;
    private boolean neverBreak;
    private boolean keepBroken;
    private int minBlocks;
    private int maxTools;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        try {
            store = new MuseumStore(new File(getDataFolder(), "museum.db"));
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Could not open museum.db, so the plugin stays off", e);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }
        updates = new UpdateCheck(this, "Axenavi/ToolMuseum", "toolmuseum.update");
        Bukkit.getPluginManager().registerEvents(updates, this);
        brokenTools = new BrokenTools();
        pack = new BrokenToolsPack();
        showcases = new Showcases(this, this::look, this::openBlocks);
        loadSettings();
        for (Listener part : List.of(brokenTools, pack, showcases)) Bukkit.getPluginManager().registerEvents(part, this);
        reload = new ReloadCommand(this, this::loadSettings);
        getCommand("museum").setExecutor(this);
        Bukkit.getPluginManager().registerEvents(this, this);
        Bukkit.getScheduler().runTaskTimer(this, this::saveBlocks, SAVE_TICKS, SAVE_TICKS);
    }

    private void loadSettings() {
        neverBreak = getConfig().getBoolean("tools-never-break", true);
        brokenTools.setEnabled(neverBreak);
        pack.setEnabled(neverBreak && getConfig().getBoolean("resource-pack", true));
        showcases.load(getConfig().getBoolean("frame-showcase", true), getConfig().getBoolean("showcase-spins", true));
        keepBroken = getConfig().getBoolean("keep-broken-tools", true);
        minBlocks = getConfig().getInt("min-blocks", 100);
        maxTools = Math.clamp(getConfig().getInt("max-tools", Menu.SPACE), 1, Menu.SPACE);
        updates.setEnabled(getConfig().getBoolean("check-for-updates", true));
    }

    @Override
    public void onDisable() {
        // Menus left open would turn into chests that players can empty.
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (openMenu(player) != null) player.closeInventory();
        }
        if (store == null) return;
        if (showcases != null) showcases.closeAll();
        try {
            store.close();
        } catch (SQLException e) {
            getLogger().log(Level.SEVERE, "Could not save museum.db", e);
        }
    }

    private void saveBlocks() {
        try {
            store.save();
        } catch (SQLException e) {
            getLogger().warning("Could not save museum.db, will try again: " + e.getMessage());
        }
    }

    // Tools in use

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        Player player = event.getPlayer();
        ItemStack tool = player.getInventory().getItemInMainHand();
        if (player.getGameMode() == GameMode.CREATIVE || !Tools.isTool(tool)) return;
        store.count(Tools.idOrNew(tool), event.getBlock().getType().getKey().getKey());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onToolBreak(PlayerItemBreakEvent event) {
        Player player = event.getPlayer();
        if (!keepBroken || !Tools.isTool(event.getBrokenItem()) || !player.hasPermission("toolmuseum.use")) return;
        ItemStack tool = event.getBrokenItem().clone();
        // An item with no durability left cannot be shown.
        Tools.setDurability(tool, 1);
        try {
            long blocks = exhibit(tool).total();
            if (blocks < minBlocks) return;
            if (isFull(player)) {
                tell(player, "Your tool museum is full, so your broken tool was not kept.", NamedTextColor.RED);
                return;
            }
            store.add(player.getUniqueId(), tool.serializeAsBytes(), true, LocalDate.now());
            player.sendMessage(Component.text("Your ", NamedTextColor.GOLD).append(Tools.name(tool))
                    .append(Component.text(" broke " + Tools.number(blocks) + " blocks. It is in your /museum now.")));
        } catch (SQLException e) {
            failed(player, e);
        }
    }

    // Commands

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length > 1) return false;
        String action = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (action.equals("reload") && sender.hasPermission("toolmuseum.reload")) {
            return reload.onCommand(sender, command, label, args);
        }
        if (!(sender instanceof Player player)) return tell(sender, "Only players can do that.", NamedTextColor.RED);
        boolean visit = !List.of("", "add", "tool").contains(action) && !action.equalsIgnoreCase(player.getName());
        if (!player.hasPermission(visit ? "toolmuseum.view" : "toolmuseum.use")) {
            return tell(player, "You may not do that.", NamedTextColor.RED);
        }

        ItemStack held = player.getInventory().getItemInMainHand();
        if (List.of("add", "tool").contains(action) && !Tools.isTool(held)) {
            return tell(player, "Hold a tool first.", NamedTextColor.RED);
        }
        try {
            if (action.equals("add")) {
                addTool(player, player.getInventory().getHeldItemSlot());
            } else if (action.equals("tool")) {
                openBlocks(player, held.clone());
            } else if (visit) {
                OfflinePlayer owner = Bukkit.getOfflinePlayerIfCached(args[0]);
                if (owner == null) return tell(player, "Nobody called " + args[0] + " has played here.", NamedTextColor.RED);
                player.openInventory(museum(owner.getUniqueId(), owner.getName(), false).getInventory());
            } else {
                player.openInventory(museum(player.getUniqueId(), player.getName(), true).getInventory());
            }
        } catch (SQLException e) {
            failed(player, e);
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) return List.of();
        Stream<String> names = Bukkit.getOnlinePlayers().stream()
                .filter(player -> !(sender instanceof Player viewer) || viewer.canSee(player)).map(Player::getName);
        String typed = args[0].toLowerCase(Locale.ROOT);
        return Stream.concat(Stream.of("add", "tool", "reload").filter(option -> !option.equals("reload") || sender.hasPermission("toolmuseum.reload")), names)
                .filter(option -> option.toLowerCase(Locale.ROOT).startsWith(typed)).toList();
    }

    // Menus

    private Menu.Museum museum(UUID owner, String name, boolean own) throws SQLException {
        List<Exhibit> exhibits = new ArrayList<>();
        for (MuseumStore.Row row : store.tools(owner)) {
            ItemStack tool = ItemStack.deserializeBytes(row.item());
            exhibits.add(new Exhibit(row.id(), tool, row.broken(), row.added(), store.blocks(Tools.id(tool))));
        }
        return new Menu.Museum(owner, name, own, neverBreak, exhibits);
    }

    private Exhibit exhibit(ItemStack tool) throws SQLException {
        return new Exhibit(0, tool, false, null, store.blocks(Tools.id(tool)));
    }

    private Exhibit look(ItemStack tool) {
        try {
            return exhibit(tool);
        } catch (SQLException e) {
            getLogger().log(Level.WARNING, "Could not use museum.db", e);
            return new Exhibit(0, tool, false, null, Map.of());
        }
    }

    private void openBlocks(Player player, ItemStack tool) {
        player.openInventory(new Menu.Blocks(look(tool), 0, null).getInventory());
    }

    private static Menu openMenu(Player player) {
        return player.getOpenInventory().getTopInventory().getHolder(false) instanceof Menu menu ? menu : null;
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder(false) instanceof Menu) event.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder(false) instanceof Menu menu)) return;
        event.setCancelled(true);
        if (event.getClickedInventory() == null) return;
        Player player = (Player) event.getWhoClicked();
        boolean inMenu = event.getClickedInventory().equals(menu.getInventory());
        int slot = event.getSlot();
        ClickType click = event.getClick();
        // Items may not be moved while the click is still being handled.
        Bukkit.getScheduler().runTask(this, () -> {
            if (openMenu(player) != menu) return;
            try {
                Menu next = switch (menu) {
                    case Menu.Museum museum -> inMenu ? clickExhibit(player, museum, museum.at(slot), click) : clickOwnItem(player, museum, slot, click);
                    case Menu.Blocks blocks -> !inMenu ? null : blocks.isBack(slot) ? reopen(blocks.from) : blocks.turn(slot);
                };
                if (next != null) player.openInventory(next.getInventory());
            } catch (SQLException e) {
                failed(player, e);
            }
        });
    }

    private Menu reopen(Menu.Museum museum) throws SQLException {
        return museum(museum.owner, museum.ownerName, museum.own);
    }

    /** Returns the menu to show next, or null to stay. */
    private Menu clickExhibit(Player player, Menu.Museum museum, Exhibit exhibit, ClickType click) throws SQLException {
        if (exhibit == null) return null;
        if (click == ClickType.LEFT) return new Menu.Blocks(exhibit, 0, museum);
        if (!museum.own) return null;

        if (exhibit.broken() && click == ClickType.CONTROL_DROP) {
            store.remove(exhibit.id());
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 0.7f, 0.8f);
            return reopen(museum);
        }
        if (click != ClickType.RIGHT || !museum.mayTake(exhibit)) return null;
        if (player.getInventory().firstEmpty() == -1) {
            tell(player, "Your inventory is full.", NamedTextColor.RED);
            return null;
        }
        if (store.remove(exhibit.id())) {
            player.getInventory().addItem(exhibit.tool());
            player.playSound(player.getLocation(), Sound.ENTITY_ITEM_PICKUP, 0.7f, 1);
        }
        return reopen(museum);
    }

    private Menu clickOwnItem(Player player, Menu.Museum museum, int slot, ClickType click) throws SQLException {
        if (!museum.own || click != ClickType.LEFT && click != ClickType.SHIFT_LEFT) return null;
        return Tools.isTool(player.getInventory().getItem(slot)) && addTool(player, slot) ? reopen(museum) : null;
    }

    private boolean addTool(Player player, int slot) throws SQLException {
        if (isFull(player)) {
            tell(player, "Your tool museum is full.", NamedTextColor.RED);
            return false;
        }
        ItemStack tool = player.getInventory().getItem(slot);
        store.add(player.getUniqueId(), tool.serializeAsBytes(), false, LocalDate.now());
        player.getInventory().setItem(slot, null);
        player.playSound(player.getLocation(), Sound.ENTITY_ITEM_FRAME_ADD_ITEM, 1, 1);
        player.sendMessage(Component.text("Your ", NamedTextColor.GREEN).append(Tools.name(tool)).append(Component.text(" is in your /museum now.")));
        return true;
    }

    private boolean isFull(Player player) throws SQLException {
        return store.tools(player.getUniqueId()).size() >= maxTools;
    }

    private void failed(Player player, SQLException e) {
        getLogger().log(Level.WARNING, "Could not use museum.db", e);
        tell(player, "The museum is not working right now.", NamedTextColor.RED);
    }

    private static boolean tell(CommandSender receiver, String text, TextColor color) {
        receiver.sendMessage(Component.text(text, color));
        return true;
    }
}
