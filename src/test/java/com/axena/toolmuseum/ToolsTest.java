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
    void readsAndChangesDurability() {
        ItemStack tool = new ItemStack(Material.DIAMOND_PICKAXE);
        assertEquals(1561, Tools.durability(tool));
        Tools.setDurability(tool, 1);
        assertEquals(1, Tools.durability(tool));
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
