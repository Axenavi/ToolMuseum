package com.axena.toolmuseum;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * A tool with everything the menus show about it.
 *
 * @param id     the number in the database, or 0 for a tool that is not in a museum
 * @param added  when it came to the museum, or null
 * @param blocks how many of each block it has broken, the most broken one first
 */
record Exhibit(long id, ItemStack tool, boolean broken, LocalDate added, Map<String, Long> blocks) {

    private static final int BLOCKS_ON_TOOL = 5;

    long total() {
        return blocks.values().stream().mapToLong(Long::longValue).sum();
    }

    /** A copy of the tool that shows its durability and its most broken blocks. */
    ItemStack icon(List<Component> hints) {
        List<Component> lines = new ArrayList<>();
        List<Component> own = tool.lore();
        if (own != null) lines.addAll(own);
        lines.add(durability());
        lines.add(line("Blocks broken: " + Tools.number(total()), NamedTextColor.GRAY));
        blocks.entrySet().stream().limit(BLOCKS_ON_TOOL).forEach(block -> lines.add(line("  " + Tools.number(block.getValue()) + " ", NamedTextColor.WHITE)
                .append(blockName(block.getKey()).color(NamedTextColor.GRAY))));
        if (blocks.size() > BLOCKS_ON_TOOL) {
            lines.add(line("  and " + (blocks.size() - BLOCKS_ON_TOOL) + " more kinds", NamedTextColor.DARK_GRAY));
        }
        if (added != null) lines.add(line((broken ? "Broke on " : "Added on ") + added, NamedTextColor.DARK_GRAY));
        lines.addAll(hints);
        ItemStack icon = tool.clone();
        icon.editMeta(meta -> meta.lore(lines));
        return icon;
    }

    Component durability() {
        int max = Tools.maxDurability(tool);
        if (broken) return line("Durability: broken (0 / " + Tools.number(max) + ")", NamedTextColor.RED);
        if (tool.getItemMeta().isUnbreakable()) return line("Durability: unbreakable", NamedTextColor.AQUA);
        String left = Tools.number(Tools.durability(tool)) + " / " + Tools.number(max);
        return line("Durability: " + (Tools.isBroken(tool) ? "broken (" + left + ")" : left), color(tool));
    }

    static TextColor color(ItemStack tool) {
        if (tool.getItemMeta().isUnbreakable()) return NamedTextColor.AQUA;
        int max = Tools.maxDurability(tool);
        int left = Tools.durability(tool);
        return left * 2 > max ? NamedTextColor.GREEN : left * 5 > max ? NamedTextColor.YELLOW : NamedTextColor.RED;
    }

    static Component line(String text, TextColor color) {
        return Component.text(text, color).decoration(TextDecoration.ITALIC, false);
    }

    static Component blockName(String block) {
        Material type = Material.matchMaterial(block);
        return type == null ? Component.text(block) : Component.translatable(type.translationKey());
    }

    /** Some blocks have no item, for example potato plants, so this finds one that looks right. */
    static Material blockIcon(String block) {
        Material type = Material.matchMaterial(block);
        if (type == null) return Material.PAPER;
        if (type.isItem()) return type;
        Material placed = type.createBlockData().getPlacementMaterial();
        return placed.isItem() && !placed.isAir() ? placed : Material.PAPER;
    }
}
