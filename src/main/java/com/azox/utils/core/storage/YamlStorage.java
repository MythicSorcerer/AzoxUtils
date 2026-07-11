package com.azox.utils.core.storage;

import java.io.File;
import java.io.IOException;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.jetbrains.annotations.Nullable;

/**
 * YAML backend. One file per namespace at {@code <dataFolder>/data/<namespace>.yml}, with
 * top-level keys being entity ids. Human-editable; zero external dependencies.
 */
public final class YamlStorage implements Storage {

    private final File dataDir;
    private final Logger logger;
    private final ConcurrentHashMap<String, YamlDataStore> stores = new ConcurrentHashMap<>();

    public YamlStorage(File pluginDataFolder, Logger logger) {
        this.dataDir = new File(pluginDataFolder, "data");
        this.logger = logger;
        if (!this.dataDir.exists() && !this.dataDir.mkdirs()) {
            logger.warning("Could not create data directory: " + this.dataDir);
        }
    }

    @Override
    public DataStore namespace(String namespace) {
        return stores.computeIfAbsent(namespace, ns -> new YamlDataStore(new File(dataDir, ns + ".yml"), logger));
    }

    @Override
    public void flushAll() {
        stores.values().forEach(YamlDataStore::saveAll);
    }

    @Override
    public void close() {
        flushAll();
    }

    static final class YamlDataStore implements DataStore {
        private final File file;
        private final Logger logger;
        private final YamlConfiguration config;

        YamlDataStore(File file, Logger logger) {
            this.file = file;
            this.logger = logger;
            this.config = file.exists() ? YamlConfiguration.loadConfiguration(file) : new YamlConfiguration();
        }

        @Override
        public Set<String> ids() {
            return new LinkedHashSet<>(config.getKeys(false));
        }

        @Override
        public boolean exists(String id) {
            return config.isConfigurationSection(id);
        }

        @Override
        public @Nullable ConfigurationSection get(String id) {
            return config.getConfigurationSection(id);
        }

        @Override
        public ConfigurationSection getOrCreate(String id) {
            ConfigurationSection s = config.getConfigurationSection(id);
            return s != null ? s : config.createSection(id);
        }

        @Override
        public void save(String id) {
            persist();
        }

        @Override
        public void delete(String id) {
            config.set(id, null);
            persist();
        }

        @Override
        public void saveAll() {
            persist();
        }

        private synchronized void persist() {
            try {
                config.save(file);
            } catch (IOException e) {
                logger.log(Level.SEVERE, "Failed to save " + file.getName(), e);
            }
        }
    }
}
