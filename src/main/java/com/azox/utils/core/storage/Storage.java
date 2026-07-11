package com.azox.utils.core.storage;

/**
 * Persistence abstraction. Backends: {@link YamlStorage} (default) and {@link SqliteStorage}.
 * MySQL is planned for v2 behind this same interface.
 *
 * <p>Data is organised into named <em>namespaces</em> (e.g. {@code "homes"}, {@code "warps"},
 * {@code "kits"}). Each namespace is a {@link DataStore} of entities keyed by id (a player UUID
 * string, a warp name, etc.). Entity data is a {@code ConfigurationSection}, so Bukkit
 * {@code ConfigurationSerializable} types (Location, ItemStack) persist natively on both backends.
 */
public interface Storage {

    /** Returns (creating if needed) the store for the given namespace. */
    DataStore namespace(String namespace);

    /** Flush all in-memory state to the backing medium. */
    void flushAll();

    /** Close the backend, flushing first. */
    void close();
}
