package com.axena.toolmuseum;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Five rows to look at, and a row of buttons. */
abstract sealed class Menu implements InventoryHolder {

    static final int SPACE = 45;
    private static final int PREVIOUS = SPACE + 3;
    private static final int MIDDLE = SPACE + 4;
    private static final int NEXT = SPACE + 5;

    final Inventory inventory;

    private Menu(Component title) {
        inventory = Bukkit.createInventory(this, SPACE + 9, title);
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }

    private static ItemStack button(Material type, Component name, Component... lines) {
        ItemStack item = new ItemStack(type);
        item.editMeta(meta -> {
            meta.displayName(name.colorIfAbsent(NamedTextColor.YELLOW).decoration(TextDecoration.ITALIC, false));
            meta.lore(List.of(lines));
        });
        return item;
    }

    /** The tools of one player. */
    static final class Museum extends Menu {

        final UUID owner;
        final String ownerName;
        /** Whether the player who looks at this owns it. */
        final boolean own;
        /** Whether broken tools can be taken back to repair them. */
        final boolean repairable;
        private final List<Exhibit> exhibits;

        Museum(UUID owner, String ownerName, boolean own, boolean repairable, List<Exhibit> exhibits) {
            super(Component.text(own ? "Your tool museum" : "Tool museum of " + ownerName));
            this.owner = owner;
            this.ownerName = ownerName;
            this.own = own;
            this.repairable = repairable;
            this.exhibits = exhibits;
            for (int i = 0; i < Math.min(SPACE, exhibits.size()); i++) {
                Exhibit exhibit = exhibits.get(i);
                List<Component> hints = new ArrayList<>();
                hints.add(Exhibit.line("Click to see every block", NamedTextColor.YELLOW));
                if (own) {
                    if (mayTake(exhibit)) hints.add(Exhibit.line("Right-click to take it back", NamedTextColor.YELLOW));
                    if (exhibit.broken()) hints.add(Exhibit.line("Ctrl + drop key to throw it away", NamedTextColor.YELLOW));
                }
                inventory.setItem(i, exhibit.icon(hints));
            }
            if (own) {
                inventory.setItem(MIDDLE, button(Material.BOOK, Component.text(exhibits.size() + (exhibits.size() == 1 ? " tool" : " tools")),
                        Exhibit.line("Click a tool in your inventory to add it.", NamedTextColor.GRAY),
                        Exhibit.line(repairable ? "Put one in an item frame to show it in 3D." : "Tools that break come here by themselves.", NamedTextColor.GRAY)));
            }
        }

        boolean mayTake(Exhibit exhibit) {
            return own && (repairable || !exhibit.broken());
        }

        /** Returns null if there is no tool in the slot. */
        Exhibit at(int slot) {
            return slot >= 0 && slot < Math.min(SPACE, exhibits.size()) ? exhibits.get(slot) : null;
        }
    }

    /** Every block one tool has broken. */
    static final class Blocks extends Menu {

        private final Exhibit exhibit;
        private final int page;
        /** The museum to go back to, or null. */
        final Museum from;

        Blocks(Exhibit exhibit, int page, Museum from) {
            super(Component.text(Tools.number(exhibit.total()) + " blocks broken"));
            this.exhibit = exhibit;
            this.page = page;
            this.from = from;
            List<Map.Entry<String, Long>> blocks = exhibit.blocks().entrySet().stream().skip((long) page * SPACE).limit(SPACE).toList();
            for (int i = 0; i < blocks.size(); i++) {
                String block = blocks.get(i).getKey();
                inventory.setItem(i, button(Exhibit.blockIcon(block), Exhibit.blockName(block),
                        Exhibit.line("Broken: " + Tools.number(blocks.get(i).getValue()), NamedTextColor.WHITE)));
            }
            if (from != null) inventory.setItem(SPACE, button(Material.OAK_DOOR, Component.text("Back to the museum")));
            if (page > 0) inventory.setItem(PREVIOUS, button(Material.ARROW, Component.text("Previous page")));
            inventory.setItem(MIDDLE, exhibit.icon(List.of()));
            if (hasNext()) inventory.setItem(NEXT, button(Material.ARROW, Component.text("Next page")));
        }

        private boolean hasNext() {
            return exhibit.blocks().size() > (page + 1) * SPACE;
        }

        boolean isBack(int slot) {
            return from != null && slot == SPACE;
        }

        /** Returns null if the slot does not turn the page. */
        Blocks turn(int slot) {
            if (slot == PREVIOUS && page > 0) return new Blocks(exhibit, page - 1, from);
            return slot == NEXT && hasNext() ? new Blocks(exhibit, page + 1, from) : null;
        }
    }
}
