package com.azox.utils.module.player;

import com.azox.utils.core.Services;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

/**
 * Re-applies a persisted infinite night-vision effect when a player joins.
 * State lives in {@code services.playerSettings()} under {@link PlayerModule#NV_KEY}.
 */
final class NightVisionListener implements Listener {

    private final Services services;

    NightVisionListener(Services services) {
        this.services = services;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (services.playerSettings().getBoolean(player.getUniqueId(), PlayerModule.NV_KEY, false)) {
            apply(player);
        }
    }

    /** Applies an infinite, ambient, particle-free night-vision effect. */
    static void apply(Player player) {
        player.addPotionEffect(new PotionEffect(
                PotionEffectType.NIGHT_VISION,
                PotionEffect.INFINITE_DURATION,
                0,      // amplifier
                true,   // ambient
                false)); // particles
    }
}
