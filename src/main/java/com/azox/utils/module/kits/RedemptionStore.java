package com.azox.utils.module.kits;

import com.azox.utils.core.storage.DataStore;
import java.util.List;
import java.util.UUID;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Tracks which kits a player has redeemed. Backs both one-time enforcement and first-join grants.
 * Stored in the {@code "redeemed"} namespace, one entity per player UUID, holding a string list of
 * redeemed kit names under the {@code "kits"} path.
 */
public final class RedemptionStore {

    private final DataStore store;

    public RedemptionStore(DataStore store) {
        this.store = store;
    }

    public boolean hasRedeemed(UUID player, String kit) {
        ConfigurationSection s = store.get(player.toString());
        if (s == null) {
            return false;
        }
        return s.getStringList("kits").contains(kit.toLowerCase(java.util.Locale.ROOT));
    }

    public void markRedeemed(UUID player, String kit) {
        String id = player.toString();
        ConfigurationSection s = store.getOrCreate(id);
        List<String> kits = s.getStringList("kits");
        String name = kit.toLowerCase(java.util.Locale.ROOT);
        if (!kits.contains(name)) {
            kits.add(name);
            s.set("kits", kits);
            store.save(id);
        }
    }
}
