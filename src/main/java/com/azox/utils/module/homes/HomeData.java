package com.azox.utils.module.homes;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.bukkit.Location;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

import com.azox.utils.core.storage.DataStore;

/**
 * Storage helper for the Homes module. Wraps the {@code "homes"} namespace; entities are keyed by
 * player UUID string and each stores a {@code homes.<name>} subsection with {@code loc},
 * {@code public}, {@code description}, {@code owner}, and {@code created} keys. All fields default
 * gracefully when absent so pre-existing data stays readable.
 */
final class HomeData {

    private final DataStore store;

    HomeData(DataStore store) {
        this.store = store;
    }

    /** Home names owned by the given player (lower-cased on write, returned as stored). */
    List<String> names(UUID owner) {
        ConfigurationSection entity = store.get(owner.toString());
        if (entity == null) {
            return List.of();
        }
        ConfigurationSection homes = entity.getConfigurationSection("homes");
        if (homes == null) {
            return List.of();
        }
        return new ArrayList<>(homes.getKeys(false));
    }

    int count(UUID owner) {
        return names(owner).size();
    }

    boolean exists(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        return entity != null && entity.isConfigurationSection("homes." + key(name));
    }

    @Nullable Location location(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        if (entity == null) {
            return null;
        }
        return entity.getLocation("homes." + key(name) + ".loc");
    }

    boolean isPublic(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        return entity != null && entity.getBoolean("homes." + key(name) + ".public", false);
    }

    /** Free-text description; defaults to empty string when unset. */
    String getDescription(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        return entity == null ? "" : entity.getString("homes." + key(name) + ".description", "");
    }

    void setDescription(UUID owner, String name, String value) {
        ConfigurationSection entity = store.getOrCreate(owner.toString());
        entity.set("homes." + key(name) + ".description", value == null ? "" : value);
        store.save(owner.toString());
    }

    /** Stored owner username; defaults to empty string when unset. */
    String getOwnerName(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        return entity == null ? "" : entity.getString("homes." + key(name) + ".owner", "");
    }

    /** Epoch millis of first creation; {@code 0L} when unknown. */
    long getCreated(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        return entity == null ? 0L : entity.getLong("homes." + key(name) + ".created", 0L);
    }

    /** Create or overwrite a home. Preserves the existing public flag unless one is given. */
    void set(UUID owner, String name, Location loc) {
        set(owner, null, name, loc);
    }

    /**
     * Create or overwrite a home, also recording the owner username. Preserves the existing public
     * flag, description, and {@code created} timestamp across relocations; only stamps
     * {@code created} on first creation.
     */
    void set(UUID owner, @Nullable String ownerName, String name, Location loc) {
        ConfigurationSection entity = store.getOrCreate(owner.toString());
        String base = "homes." + key(name);
        entity.set(base + ".loc", loc);
        if (entity.get(base + ".public") == null) {
            entity.set(base + ".public", false);
        }
        if (entity.get(base + ".created") == null) {
            entity.set(base + ".created", System.currentTimeMillis());
        }
        if (ownerName != null) {
            entity.set(base + ".owner", ownerName);
        }
        store.save(owner.toString());
    }

    void setPublic(UUID owner, String name, boolean value) {
        ConfigurationSection entity = store.getOrCreate(owner.toString());
        entity.set("homes." + key(name) + ".public", value);
        store.save(owner.toString());
    }

    void remove(UUID owner, String name) {
        ConfigurationSection entity = store.get(owner.toString());
        if (entity == null) {
            return;
        }
        entity.set("homes." + key(name), null);
        store.save(owner.toString());
    }

    /**
     * Rename, preserving location, public flag, description, owner, and created timestamp. Returns
     * false if old missing or new exists.
     */
    boolean rename(UUID owner, String oldName, String newName) {
        ConfigurationSection entity = store.get(owner.toString());
        if (entity == null || !entity.isConfigurationSection("homes." + key(oldName))) {
            return false;
        }
        if (entity.isConfigurationSection("homes." + key(newName))) {
            return false;
        }
        String oldBase = "homes." + key(oldName);
        String newBase = "homes." + key(newName);
        Location loc = entity.getLocation(oldBase + ".loc");
        boolean pub = entity.getBoolean(oldBase + ".public", false);
        String description = entity.getString(oldBase + ".description", "");
        String ownerName = entity.getString(oldBase + ".owner", "");
        long created = entity.getLong(oldBase + ".created", 0L);
        entity.set(oldBase, null);
        entity.set(newBase + ".loc", loc);
        entity.set(newBase + ".public", pub);
        entity.set(newBase + ".description", description);
        entity.set(newBase + ".owner", ownerName);
        entity.set(newBase + ".created", created);
        store.save(owner.toString());
        return true;
    }

    /**
     * Applies the configured coordinate-rounding mode to a location's X/Y/Z (yaw/pitch unchanged).
     * {@code "none"} returns the location unchanged; an integer {@code N} rounds each coordinate to
     * {@code N} decimals; {@code "half"} snaps each coordinate to the nearest {@code 0.5}.
     */
    static Location roundLocation(Location loc, String mode) {
        if (loc == null || mode == null) {
            return loc;
        }
        String m = mode.trim().toLowerCase(Locale.ROOT);
        if (m.isEmpty() || m.equals("none")) {
            return loc;
        }
        Location out = loc.clone();
        if (m.equals("half")) {
            out.setX(Math.round(loc.getX() * 2.0) / 2.0);
            out.setY(Math.round(loc.getY() * 2.0) / 2.0);
            out.setZ(Math.round(loc.getZ() * 2.0) / 2.0);
            return out;
        }
        try {
            int decimals = Integer.parseInt(m);
            if (decimals < 0) {
                return loc;
            }
            double factor = Math.pow(10, decimals);
            out.setX(Math.round(loc.getX() * factor) / factor);
            out.setY(Math.round(loc.getY() * factor) / factor);
            out.setZ(Math.round(loc.getZ() * factor) / factor);
            return out;
        } catch (NumberFormatException ignored) {
            return loc;
        }
    }

    /** Normalises a home name to a stable storage key. */
    static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }
}
