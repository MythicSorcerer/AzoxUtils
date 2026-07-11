package com.azox.utils.module.workstations;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryCloseEvent;

/**
 * Discards the contents of trash inventories when they are closed. Only inventories owned by a
 * {@link TrashHolder} are cleared, so unrelated inventories are never touched.
 */
final class TrashListener implements Listener {

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof TrashHolder) {
            event.getInventory().clear();
        }
    }
}
