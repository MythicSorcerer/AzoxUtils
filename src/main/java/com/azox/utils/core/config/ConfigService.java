package com.azox.utils.core.config;

import com.azox.utils.core.ui.UiMode;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Thin typed accessor over the plugin {@code config.yml}. Notably resolves the per-module
 * {@link UiMode} (dialog | chest | chat), falling back to the global default.
 */
public final class ConfigService {

    private final FileConfiguration config;

    public ConfigService(FileConfiguration config) {
        this.config = config;
    }

    public FileConfiguration raw() {
        return config;
    }

    /** Resolve the UI mode for a module id, e.g. config path {@code ui.homes: dialog}. */
    public UiMode uiMode(String moduleId) {
        String def = config.getString("ui.default", "dialog");
        String value = config.getString("ui." + moduleId, def);
        return UiMode.fromString(value);
    }

    /** Whether plugin commands should shadow vanilla equivalents (/gamemode, /time, ...). */
    public boolean overrideVanilla() {
        return config.getBoolean("override-vanilla-commands", true);
    }

    public String storageBackend() {
        return config.getString("storage", "yaml").toLowerCase();
    }

    public int getInt(String path, int def) {
        return config.getInt(path, def);
    }

    public long getLong(String path, long def) {
        return config.getLong(path, def);
    }

    public boolean getBoolean(String path, boolean def) {
        return config.getBoolean(path, def);
    }

    public String getString(String path, String def) {
        return config.getString(path, def);
    }
}
