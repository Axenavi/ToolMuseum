package com.axena.toolmuseum;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

import java.util.Locale;
import java.util.UUID;

/** What the plugin needs to know about tools. */
final class Tools {

    private static final NamespacedKey ID = new NamespacedKey("toolmuseum", "id");

    private Tools() {
    }

    static boolean isTool(ItemStack item) {
        return item != null && isTool(item.getType().name());
    }

    static boolean isTool(String type) {
        return type.endsWith("_PICKAXE") || type.endsWith("_AXE") || type.endsWith("_SHOVEL")
                || type.endsWith("_HOE") || type.endsWith("_SWORD") || type.equals("SHEARS");
    }

    /** Returns null if the tool has not broken a block yet. */
    static UUID id(ItemStack tool) {
        String id = tool.getPersistentDataContainer().get(ID, PersistentDataType.STRING);
        return id == null ? null : UUID.fromString(id);
    }

    /** Only the first block changes the tool. Changing it for every block would interrupt mining. */
    static UUID idOrNew(ItemStack tool) {
        UUID id = id(tool);
        if (id != null) return id;
        UUID created = UUID.randomUUID();
        tool.editMeta(meta -> meta.getPersistentDataContainer().set(ID, PersistentDataType.STRING, created.toString()));
        return created;
    }

    static int maxDurability(ItemStack tool) {
        return tool.getItemMeta() instanceof Damageable meta && meta.hasMaxDamage() ? meta.getMaxDamage() : tool.getType().getMaxDurability();
    }

    /** How many uses are left. */
    static int durability(ItemStack tool) {
        return maxDurability(tool) - (tool.getItemMeta() instanceof Damageable meta ? meta.getDamage() : 0);
    }

    /** The last point is never used up, so a tool with nothing else left is broken. */
    static boolean isBroken(ItemStack tool) {
        return maxDurability(tool) > 1 && durability(tool) <= 1 && !tool.getItemMeta().isUnbreakable();
    }

    static void setDurability(ItemStack tool, int left) {
        int max = maxDurability(tool);
        tool.editMeta(Damageable.class, meta -> meta.setDamage(max - left));
    }

    static Component name(ItemStack tool) {
        ItemMeta meta = tool.getItemMeta();
        return meta != null && meta.hasDisplayName() ? meta.displayName() : Component.translatable(tool.translationKey());
    }

    /** 1234567 becomes 1,234,567. */
    static String number(long amount) {
        return String.format(Locale.US, "%,d", amount);
    }
}
