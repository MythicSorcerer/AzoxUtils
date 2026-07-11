package com.azox.utils.core.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

/**
 * SQLite backend. One table per namespace ({@code az_<namespace>(id TEXT PRIMARY KEY, yaml TEXT)})
 * where {@code yaml} is the serialized entity section. Entities are mirrored in-memory as
 * {@code ConfigurationSection}s so the {@link DataStore} API is identical to {@link YamlStorage}.
 */
public final class SqliteStorage implements Storage {

    private final Connection connection;
    private final Logger logger;
    private final ConcurrentHashMap<String, SqliteDataStore> stores = new ConcurrentHashMap<>();

    public SqliteStorage(File pluginDataFolder, Logger logger) {
        this.logger = logger;
        try {
            // Driver class is shaded+relocated; reference the relocated name so the shade plugin rewrites it.
            Class.forName("com.azox.utils.libs.sqlite.JDBC");
        } catch (ClassNotFoundException ignored) {
            // On the shaded jar the relocated driver auto-registers via ServiceLoader.
        }
        File dbFile = new File(pluginDataFolder, "data.db");
        try {
            if (!pluginDataFolder.exists()) {
                pluginDataFolder.mkdirs();
            }
            this.connection = DriverManager.getConnection("jdbc:sqlite:" + dbFile.getAbsolutePath());
        } catch (SQLException e) {
            throw new IllegalStateException("Failed to open SQLite database", e);
        }
    }

    @Override
    public DataStore namespace(String namespace) {
        return stores.computeIfAbsent(namespace, ns -> new SqliteDataStore(connection, "az_" + ns, logger));
    }

    @Override
    public void flushAll() {
        // Writes are synchronous per save(); nothing buffered.
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException e) {
            logger.log(Level.WARNING, "Error closing SQLite connection", e);
        }
    }

    static final class SqliteDataStore implements DataStore {
        private final Connection conn;
        private final String table;
        private final Logger logger;
        private final YamlConfiguration mirror = new YamlConfiguration();

        SqliteDataStore(Connection conn, String table, Logger logger) {
            this.conn = conn;
            this.table = table;
            this.logger = logger;
            createTable();
            loadAll();
        }

        private void createTable() {
            try (Statement st = conn.createStatement()) {
                st.executeUpdate("CREATE TABLE IF NOT EXISTS " + table + " (id TEXT PRIMARY KEY, yaml TEXT NOT NULL)");
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to create table " + table, e);
            }
        }

        private void loadAll() {
            try (Statement st = conn.createStatement();
                 ResultSet rs = st.executeQuery("SELECT id, yaml FROM " + table)) {
                while (rs.next()) {
                    String id = rs.getString("id");
                    YamlConfiguration row = new YamlConfiguration();
                    try {
                        row.loadFromString(rs.getString("yaml"));
                    } catch (InvalidConfigurationException e) {
                        logger.log(Level.WARNING, "Corrupt row " + id + " in " + table, e);
                        continue;
                    }
                    ConfigurationSection dst = mirror.createSection(id);
                    for (String k : row.getKeys(false)) {
                        dst.set(k, row.get(k));
                    }
                }
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to load table " + table, e);
            }
        }

        @Override
        public Set<String> ids() {
            return new LinkedHashSet<>(mirror.getKeys(false));
        }

        @Override
        public boolean exists(String id) {
            return mirror.isConfigurationSection(id);
        }

        @Override
        public @Nullable ConfigurationSection get(String id) {
            return mirror.getConfigurationSection(id);
        }

        @Override
        public ConfigurationSection getOrCreate(String id) {
            ConfigurationSection s = mirror.getConfigurationSection(id);
            return s != null ? s : mirror.createSection(id);
        }

        @Override
        public void save(String id) {
            ConfigurationSection s = mirror.getConfigurationSection(id);
            if (s == null) {
                return;
            }
            YamlConfiguration row = new YamlConfiguration();
            for (String k : s.getKeys(false)) {
                row.set(k, s.get(k));
            }
            String yaml = row.saveToString();
            try (PreparedStatement ps = conn.prepareStatement(
                    "INSERT INTO " + table + "(id, yaml) VALUES(?, ?) "
                            + "ON CONFLICT(id) DO UPDATE SET yaml = excluded.yaml")) {
                ps.setString(1, id);
                ps.setString(2, yaml);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to save " + id + " in " + table, e);
            }
        }

        @Override
        public void delete(String id) {
            mirror.set(id, null);
            try (PreparedStatement ps = conn.prepareStatement("DELETE FROM " + table + " WHERE id = ?")) {
                ps.setString(1, id);
                ps.executeUpdate();
            } catch (SQLException e) {
                logger.log(Level.SEVERE, "Failed to delete " + id + " in " + table, e);
            }
        }

        @Override
        public void saveAll() {
            for (String id : mirror.getKeys(false)) {
                save(id);
            }
        }
    }
}
