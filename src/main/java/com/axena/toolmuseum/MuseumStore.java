package com.axena.toolmuseum;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** The museums, and the blocks every tool has broken. */
final class MuseumStore implements AutoCloseable {

    /** A saved tool. The item is in the format of ItemStack.serializeAsBytes. */
    record Row(long id, byte[] item, boolean broken, LocalDate added) {
    }

    private final Connection database;
    /** Blocks that are counted, but not in the file yet. */
    private final Map<UUID, Map<String, Integer>> waiting = new HashMap<>();

    MuseumStore(File file) throws SQLException {
        database = DriverManager.getConnection("jdbc:sqlite:" + file.getPath());
        try (Statement statement = database.createStatement()) {
            // Keeps saving fast enough for the main thread.
            statement.execute("PRAGMA journal_mode=WAL");
            statement.execute("PRAGMA synchronous=NORMAL");
            statement.execute("CREATE TABLE IF NOT EXISTS blocks (tool TEXT, block TEXT, amount INTEGER, PRIMARY KEY (tool, block)) WITHOUT ROWID");
            statement.execute("CREATE TABLE IF NOT EXISTS tools (id INTEGER PRIMARY KEY AUTOINCREMENT, owner TEXT, item BLOB, broken INTEGER, added TEXT)");
            statement.execute("CREATE INDEX IF NOT EXISTS tools_of ON tools (owner)");
        }
    }

    void count(UUID tool, String block) {
        waiting.computeIfAbsent(tool, id -> new HashMap<>()).merge(block, 1, Integer::sum);
    }

    /** Writes the counted blocks to the file. If that fails, they are kept for the next try. */
    void save() throws SQLException {
        if (waiting.isEmpty()) return;
        database.setAutoCommit(false);
        try (PreparedStatement add = database.prepareStatement("INSERT INTO blocks VALUES (?, ?, ?) "
                + "ON CONFLICT (tool, block) DO UPDATE SET amount = amount + excluded.amount")) {
            for (Map.Entry<UUID, Map<String, Integer>> tool : waiting.entrySet()) {
                for (Map.Entry<String, Integer> block : tool.getValue().entrySet()) {
                    add.setString(1, tool.getKey().toString());
                    add.setString(2, block.getKey());
                    add.setInt(3, block.getValue());
                    add.addBatch();
                }
            }
            add.executeBatch();
            database.commit();
            waiting.clear();
        } catch (SQLException e) {
            database.rollback();
            throw e;
        } finally {
            database.setAutoCommit(true);
        }
    }

    /** Every kind of block the tool has broken, the most broken one first. */
    Map<String, Long> blocks(UUID tool) throws SQLException {
        save();
        Map<String, Long> blocks = new LinkedHashMap<>();
        if (tool == null) return blocks;
        try (PreparedStatement find = database.prepareStatement("SELECT block, amount FROM blocks WHERE tool = ? ORDER BY amount DESC, block")) {
            find.setString(1, tool.toString());
            ResultSet found = find.executeQuery();
            while (found.next()) blocks.put(found.getString(1), found.getLong(2));
        }
        return blocks;
    }

    void add(UUID owner, byte[] item, boolean broken, LocalDate day) throws SQLException {
        try (PreparedStatement add = database.prepareStatement("INSERT INTO tools (owner, item, broken, added) VALUES (?, ?, ?, ?)")) {
            add.setString(1, owner.toString());
            add.setBytes(2, item);
            add.setBoolean(3, broken);
            add.setString(4, day.toString());
            add.executeUpdate();
        }
    }

    /** Oldest first. */
    List<Row> tools(UUID owner) throws SQLException {
        List<Row> tools = new ArrayList<>();
        try (PreparedStatement find = database.prepareStatement("SELECT id, item, broken, added FROM tools WHERE owner = ? ORDER BY id")) {
            find.setString(1, owner.toString());
            ResultSet found = find.executeQuery();
            while (found.next()) {
                tools.add(new Row(found.getLong(1), found.getBytes(2), found.getBoolean(3), LocalDate.parse(found.getString(4))));
            }
        }
        return tools;
    }

    /** Returns false if the tool was not there anymore, so nobody can take it twice. */
    boolean remove(long id) throws SQLException {
        try (PreparedStatement remove = database.prepareStatement("DELETE FROM tools WHERE id = ?")) {
            remove.setLong(1, id);
            return remove.executeUpdate() == 1;
        }
    }

    @Override
    public void close() throws SQLException {
        try {
            save();
        } finally {
            database.close();
        }
    }
}
