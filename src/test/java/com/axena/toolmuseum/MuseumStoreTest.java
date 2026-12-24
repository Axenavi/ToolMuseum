package com.axena.toolmuseum;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MuseumStoreTest {

    private static final UUID TOOL = UUID.randomUUID();
    private static final UUID OWNER = UUID.randomUUID();
    private static final LocalDate DAY = LocalDate.of(2026, 12, 24);

    @TempDir
    File folder;

    private MuseumStore open() throws SQLException {
        return new MuseumStore(new File(folder, "museum.db"));
    }

    @Test
    void countsEachKindOfBlock() throws SQLException {
        try (MuseumStore store = open()) {
            for (int i = 0; i < 3; i++) store.count(TOOL, "stone");
            store.count(TOOL, "dirt");
            store.count(UUID.randomUUID(), "sand");
            assertEquals(Map.of("stone", 3L, "dirt", 1L), store.blocks(TOOL));
        }
    }

    @Test
    void addsToEarlierCountsAndKeepsThemAfterARestart() throws SQLException {
        try (MuseumStore store = open()) {
            store.count(TOOL, "stone");
            store.save();
            store.count(TOOL, "stone");
        }
        try (MuseumStore store = open()) {
            store.count(TOOL, "stone");
            assertEquals(Map.of("stone", 3L), store.blocks(TOOL));
        }
    }

    @Test
    void theMostBrokenBlockComesFirst() throws SQLException {
        try (MuseumStore store = open()) {
            store.count(TOOL, "dirt");
            for (int i = 0; i < 12; i++) store.count(TOOL, "stone");
            for (int i = 0; i < 5; i++) store.count(TOOL, "coal_ore");
            assertEquals(List.of("stone", "coal_ore", "dirt"), List.copyOf(store.blocks(TOOL).keySet()));
        }
    }

    @Test
    void aToolWithoutAnIdHasNoBlocks() throws SQLException {
        try (MuseumStore store = open()) {
            assertTrue(store.blocks(null).isEmpty());
        }
    }

    @Test
    void keepsToolsForEachOwner() throws SQLException {
        try (MuseumStore store = open()) {
            store.add(OWNER, new byte[]{1, 2}, false, DAY);
            store.add(OWNER, new byte[]{3}, true, DAY);
            store.add(UUID.randomUUID(), new byte[]{4}, false, DAY);
            List<MuseumStore.Row> tools = store.tools(OWNER);
            assertEquals(2, tools.size());
            assertArrayEquals(new byte[]{1, 2}, tools.getFirst().item());
            assertFalse(tools.getFirst().broken());
            assertTrue(tools.getLast().broken());
            assertEquals(DAY, tools.getLast().added());
        }
    }

    @Test
    void aToolCanOnlyBeTakenOnce() throws SQLException {
        try (MuseumStore store = open()) {
            store.add(OWNER, new byte[]{1}, false, DAY);
            long id = store.tools(OWNER).getFirst().id();
            assertTrue(store.remove(id));
            assertFalse(store.remove(id));
            assertTrue(store.tools(OWNER).isEmpty());
        }
    }
}
