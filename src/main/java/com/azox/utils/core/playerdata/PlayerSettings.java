package com.azox.utils.core.playerdata;

import com.azox.utils.core.storage.DataStore;
import com.azox.utils.core.storage.Storage;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Persistent per-player key/value toggles (nightvision on, vanished, godmode, ...).
 * Backed by the {@code "playersettings"} namespace so both storage backends work transparently.
 */
public final class PlayerSettings {

    private final DataStore store;

    public PlayerSettings(Storage storage) {
        this.store = storage.namespace("playersettings");
    }

    public boolean getBoolean(UUID player, String key, boolean def) {
        ConfigurationSection s = store.get(player.toString());
        return s == null ? def : s.getBoolean(key, def);
    }

    public void setBoolean(UUID player, String key, boolean value) {
        String id = player.toString();
        ConfigurationSection s = store.getOrCreate(id);
        s.set(key, value);
        store.save(id);
    }

    public String getString(UUID player, String key, String def) {
        ConfigurationSection s = store.get(player.toString());
        return s == null ? def : s.getString(key, def);
    }

    public void setString(UUID player, String key, String value) {
        String id = player.toString();
        ConfigurationSection s = store.getOrCreate(id);
        s.set(key, value);
        store.save(id);
    }
}
