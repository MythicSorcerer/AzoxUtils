package com.azox.utils.module.admin;

import com.azox.utils.core.Services;
import java.util.UUID;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityTargetLivingEntityEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Backs {@code /vanish}: hides vanished players from everyone, suppresses join/leave
 * broadcasts while vanished, cancels mob targeting of vanished players, and re-applies
 * the vanish state (from {@link com.azox.utils.core.playerdata.PlayerSettings}) on join.
 */
public final class VanishListener implements Listener {

    static final String KEY = "vanished";

    private final Services services;

    public VanishListener(Services services) {
        this.services = services;
    }

    boolean isVanished(UUID id) {
        return services.playerSettings().getBoolean(id, KEY, false);
    }

    /** Applies (or lifts) the vanish state: player visibility, invisibility effect, persistence. */
    void apply(Player target, boolean vanished) {
        services.playerSettings().setBoolean(target.getUniqueId(), KEY, vanished);
        for (Player online : services.plugin().getServer().getOnlinePlayers()) {
            if (online.equals(target)) {
                continue;
            }
            if (vanished) {
                online.hidePlayer(services.plugin(), target);
            } else {
                online.showPlayer(services.plugin(), target);
            }
        }
        if (vanished) {
            target.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, PotionEffect.INFINITE_DURATION, 0, false, false, false));
        } else {
            target.removePotionEffect(PotionEffectType.INVISIBILITY);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        // Hide any already-vanished players from the joiner, and hide the joiner if vanished.
        for (Player online : services.plugin().getServer().getOnlinePlayers()) {
            if (!online.equals(player) && isVanished(online.getUniqueId())) {
                player.hidePlayer(services.plugin(), online);
            }
        }
        if (isVanished(player.getUniqueId())) {
            apply(player, true);
            event.joinMessage(null);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onQuit(PlayerQuitEvent event) {
        if (isVanished(event.getPlayer().getUniqueId())) {
            event.quitMessage(null);
        }
    }

    @EventHandler
    public void onTarget(EntityTargetLivingEntityEvent event) {
        if (event.getTarget() instanceof Player p && isVanished(p.getUniqueId())) {
            event.setTarget(null);
            event.setCancelled(true);
        }
    }
}
