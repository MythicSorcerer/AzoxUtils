package com.azox.utils.module.player;

import com.azox.utils.core.Services;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;

/**
 * Re-applies persisted flight so it survives joins and game-mode changes.
 * State lives in {@code services.playerSettings()} under {@link PlayerModule#FLY_KEY}.
 */
final class FlyListener implements Listener {

    private final Services services;

    FlyListener(Services services) {
        this.services = services;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        if (!services.config().getBoolean("fly.persist", true)) {
            return;
        }
        if (services.playerSettings().getBoolean(player.getUniqueId(), PlayerModule.FLY_KEY, false)) {
            services.plugin().getServer().getScheduler().runTask(services.plugin(), () -> apply(player));
        }
    }

    @EventHandler
    public void onGameModeChange(PlayerGameModeChangeEvent event) {
        Player player = event.getPlayer();
        if (services.playerSettings().getBoolean(player.getUniqueId(), PlayerModule.FLY_KEY, false)) {
            services.plugin().getServer().getScheduler().runTask(services.plugin(), () -> apply(player));
        }
    }

    /** Enables creative-style flight. */
    static void apply(Player player) {
        player.setAllowFlight(true);
        player.setFlying(true);
    }
}
