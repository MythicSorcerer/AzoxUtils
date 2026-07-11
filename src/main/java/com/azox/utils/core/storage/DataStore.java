package com.azox.utils.core.storage;

import java.util.Set;
import org.bukkit.configuration.ConfigurationSection;
import org.jetbrains.annotations.Nullable;

/**
 * A keyed collection of entities within one namespace. Uniform across backends.
 *
 * <p>Usage pattern (same for YAML and SQLite):
 * <pre>{@code
 * DataStore homes = storage.namespace("homes");
 * ConfigurationSection s = homes.getOrCreate(player.getUniqueId().toString());
 * s.set("base.loc", location);
 * homes.save(player.getUniqueId().toString());
 * }</pre>
 *
 * <p>Mutations to a returned section are in-memory until {@link #save(String)} (or
 * {@link #saveAll()}) is called. Always call {@code save} after mutating so both backends persist.
 */
public interface DataStore {

    /** All entity ids currently present. */
    Set<String> ids();

    /** Whether an entity with this id exists. */
    boolean exists(String id);

    /** Returns the entity section, or {@code null} if absent. */
    @Nullable ConfigurationSection get(String id);

    /** Returns the entity section, creating an empty one if absent. */
    ConfigurationSection getOrCreate(String id);

    /** Persist the given entity. */
    void save(String id);

    /** Delete the given entity and persist the removal. */
    void delete(String id);

    /** Persist every entity in this store. */
    void saveAll();
}
