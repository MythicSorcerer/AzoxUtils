package com.azox.utils.module.workstations;

import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.jetbrains.annotations.NotNull;

/**
 * Marker {@link InventoryHolder} for throwaway "trash" inventories. Its presence as the holder
 * lets {@link TrashListener} identify our own trash views by identity so their contents are
 * discarded (never returned) when closed.
 */
final class TrashHolder implements InventoryHolder {

    private Inventory inventory;

    void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public @NotNull Inventory getInventory() {
        return inventory;
    }
}
