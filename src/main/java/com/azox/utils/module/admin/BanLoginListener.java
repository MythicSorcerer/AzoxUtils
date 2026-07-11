package com.azox.utils.module.admin;

import com.azox.utils.core.Services;
import com.azox.utils.core.time.DurationParser;
import com.destroystokyo.paper.profile.PlayerProfile;
import io.papermc.paper.ban.BanListType;
import java.util.Date;
import net.kyori.adventure.text.Component;
import org.bukkit.ban.ProfileBanList;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerLoginEvent;

/**
 * Enforces bans at login with a live remaining-time message. Because tempbans store a fixed
 * expiry {@link Date}, the standard kick message would show a stale duration; this listener
 * recomputes the remaining time at connect time (and allows the login through if the ban expired).
 */
public final class BanLoginListener implements Listener {

    private final Services services;

    public BanLoginListener(Services services) {
        this.services = services;
    }

    @EventHandler
    public void onLogin(PlayerLoginEvent event) {
        ProfileBanList list = services.plugin().getServer().getBanList(BanListType.PROFILE);
        PlayerProfile profile = event.getPlayer().getPlayerProfile();
        var entry = list.getBanEntry(profile);
        if (entry == null) {
            return;
        }

        Date expiration = entry.getExpiration();
        long now = System.currentTimeMillis();
        if (expiration != null && expiration.getTime() <= now) {
            // Ban has expired; clean it up and allow the login.
            list.pardon(profile);
            return;
        }

        String reason = entry.getReason() != null ? entry.getReason() : "Banned by an operator.";
        Component message;
        if (expiration == null) {
            message = Component.text("You are permanently banned")
                    .append(Component.newline())
                    .append(Component.text("Reason: " + reason));
        } else {
            long remaining = expiration.getTime() - now;
            message = Component.text("You are still banned for " + DurationParser.format(remaining))
                    .append(Component.newline())
                    .append(Component.text("Reason: " + reason));
        }
        event.disallow(PlayerLoginEvent.Result.KICK_BANNED, message);
    }
}
