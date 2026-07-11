package com.azox.utils.module.kits;

import com.azox.utils.core.perms.Perms;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.inventory.ItemStack;

/**
 * A kit definition backed by a storage {@link ConfigurationSection}. The kit name (lowercased) is
 * the entity id in the {@code "kits"} namespace.
 *
 * <p>ItemStack persistence relies on {@code ItemStack} being {@code ConfigurationSerializable}:
 * a {@code List<ItemStack>} written via {@code section.set("items", list)} round-trips natively on
 * both YAML and SQLite backends. Null slots (empty inventory positions) are dropped on save.
 */
public final class Kit {

    private final String name;

    public Kit(String name) {
        this.name = name.toLowerCase(java.util.Locale.ROOT);
    }

    public String name() {
        return name;
    }

    public long cooldownSeconds(ConfigurationSection s) {
        return s.getLong("cooldown-seconds", 0L);
    }

    public boolean oneTime(ConfigurationSection s) {
        return s.getBoolean("one-time", false);
    }

    public boolean firstJoin(ConfigurationSection s) {
        return s.getBoolean("first-join", false);
    }

    public String permission(ConfigurationSection s) {
        String perm = s.getString("permission");
        if (perm == null || perm.isBlank()) {
            return Perms.KIT_PREFIX + name;
        }
        return perm;
    }

    /** Reads the stored kit items. Never returns null; empty slots are omitted. */
    @SuppressWarnings("unchecked")
    public List<ItemStack> items(ConfigurationSection s) {
        List<ItemStack> result = new ArrayList<>();
        List<?> raw = s.getList("items");
        if (raw == null) {
            return result;
        }
        for (Object o : raw) {
            if (o instanceof ItemStack stack && !stack.getType().isAir()) {
                result.add(stack);
            }
        }
        return result;
    }

    /** Snapshots inventory contents (dropping null/empty slots) into the section. */
    public void setItems(ConfigurationSection s, ItemStack[] contents) {
        List<ItemStack> items = new ArrayList<>();
        for (ItemStack stack : contents) {
            if (stack != null && !stack.getType().isAir()) {
                items.add(stack.clone());
            }
        }
        s.set("items", items);
    }
}
