package com.azox.utils.module.kits;

import com.azox.utils.core.Services;
import com.azox.utils.core.storage.DataStore;
import com.azox.utils.core.message.Messages;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Grants first-join kits. On join, any kit flagged {@code first-join} that the player has not yet
 * received (tracked via {@link RedemptionStore}) is given, its cooldown started, and the redemption
 * recorded so it is never granted twice.
 */
final class KitJoinListener implements Listener {

    private final Services services;
    private final DataStore kits;
    private final RedemptionStore redemptions;

    KitJoinListener(Services services, DataStore kits, RedemptionStore redemptions) {
        this.services = services;
        this.kits = kits;
        this.redemptions = redemptions;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        Messages msg = services.messages();
        for (String id : kits.ids()) {
            ConfigurationSection s = kits.get(id);
            if (s == null) {
                continue;
            }
            Kit kit = new Kit(id);
            if (!kit.firstJoin(s) || redemptions.hasRedeemed(player.getUniqueId(), id)) {
                continue;
            }
            kit.items(s).forEach(item -> player.getInventory().addItem(item.clone()));
            long cd = kit.cooldownSeconds(s);
            if (cd > 0) {
                services.cooldowns().set(player.getUniqueId(), "kit." + id, cd * 1000L);
            }
            redemptions.markRedeemed(player.getUniqueId(), id);
            msg.sendRaw(player, "<green>You received the <white><kit></white> kit.</green>",
                    Messages.ph("kit", id));
        }
    }
}
