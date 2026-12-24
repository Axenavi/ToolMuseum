package com.axena.toolmuseum;

import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockbukkit.mockbukkit.MockBukkit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ToolsTest {

    @BeforeEach
    void start() {
        MockBukkit.mock();
    }

    @AfterEach
    void stop() {
        MockBukkit.unmock();
    }

    @Test
    void knowsWhichItemsAreTools() {
        for (String type : new String[]{"IRON_PICKAXE", "GOLDEN_AXE", "COPPER_SHOVEL", "STONE_HOE", "WOODEN_SWORD", "SHEARS"}) {
            assertTrue(Tools.isTool(type), type);
        }
        for (String type : new String[]{"AIR", "BOW", "ELYTRA", "IRON_CHESTPLATE", "DIAMOND_ORE"}) assertFalse(Tools.isTool(type), type);
        assertFalse(Tools.isTool((ItemStack) null));
    }

    @Test
    void knowsWhatFitsInAShowcase() {
        for (String type : new String[]{"IRON_PICKAXE", "TURTLE_HELMET", "COPPER_CHESTPLATE", "IRON_LEGGINGS", "GOLDEN_BOOTS", "BOW", "CROSSBOW", "ELYTRA"}) {
            assertTrue(Tools.fitsShowcase(type), type);
        }
        for (String type : new String[]{"AIR", "BOWL", "ARROW", "IRON_HORSE_ARMOR", "PLAYER_HEAD", "FILLED_MAP"}) assertFalse(Tools.fitsShowcase(type), type);
    }

    @Test
    void onlyToolsAndElytraCountAsBroken() {
        for (Material type : new Material[]{Material.ELYTRA, Material.IRON_CHESTPLATE, Material.BOW}) {
            ItemStack item = new ItemStack(type);
            Tools.setDurability(item, 1);
            assertEquals(type == Material.ELYTRA, Tools.isBroken(item), type.name());
        }
    }

    @Test
    void readsAndChangesDurability() {
        ItemStack tool = new ItemStack(Material.DIAMOND_PICKAXE);
        assertEquals(1561, Tools.durability(tool));
        Tools.setDurability(tool, 1);
        assertEquals(1, Tools.durability(tool));
    }

    @Test
    void aToolIsBrokenAtItsLastPoint() {
        ItemStack tool = new ItemStack(Material.IRON_AXE);
        Tools.setDurability(tool, 2);
        assertFalse(Tools.isBroken(tool));
        Tools.setDurability(tool, 1);
        assertTrue(Tools.isBroken(tool));
        tool.editMeta(meta -> meta.setUnbreakable(true));
        assertFalse(Tools.isBroken(tool));
    }

    @Test
    void theBarIsOnlyEmptyForABrokenTool() {
        assertEquals(40, Showcase.filled(250, 250));
        assertEquals(20, Showcase.filled(125, 250));
        assertEquals(1, Showcase.filled(2, 250));
        assertEquals(0, Showcase.filled(1, 250));
    }

    @Test
    void aToolKeepsItsId() {
        ItemStack tool = new ItemStack(Material.IRON_AXE);
        assertNull(Tools.id(tool));
        assertEquals(Tools.idOrNew(tool), Tools.idOrNew(tool));
    }

    @Test
    void writesLargeNumbersReadably() {
        assertEquals("1,234,567", Tools.number(1234567));
    }
}
