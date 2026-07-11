package com.azox.utils.core.teleport;

import com.azox.utils.core.config.ConfigService;
import com.azox.utils.core.message.Messages;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

/**
 * Handles delayed teleports with a warmup that cancels on movement or damage (configurable).
 * Used by warps, homes, rtp and accepted tp requests so behaviour is consistent everywhere.
 */
public final class TeleportService implements Listener {

    private final Plugin plugin;
    private final Messages messages;
    private final ConfigService config;
    private final Map<UUID, Pending> pending = new ConcurrentHashMap<>();

    public TeleportService(Plugin plugin, Messages messages, ConfigService config) {
        this.plugin = plugin;
        this.messages = messages;
        this.config = config;
    }

    private record Pending(BukkitTask task, Location start) {
    }

    /**
     * Teleport {@code player} to {@code destination} after {@code warmupSeconds}. If warmup is 0
     * the teleport is immediate. {@code onArrive} runs after a successful teleport.
     */
    public void teleport(Player player, Location destination, int warmupSeconds, Runnable onArrive) {
        cancel(player.getUniqueId(), false);
        if (warmupSeconds <= 0 || player.hasPermission("azox.tp.instant")) {
            doTeleport(player, destination, onArrive);
            return;
        }
        messages.sendRaw(player, "<yellow>Teleporting in <white><sec></white>s — don't move.</yellow>",
                Messages.ph("sec", String.valueOf(warmupSeconds)));
        BukkitTask task = plugin.getServer().getScheduler().runTaskLater(plugin, () -> {
            pending.remove(player.getUniqueId());
            doTeleport(player, destination, onArrive);
        }, warmupSeconds * 20L);
        pending.put(player.getUniqueId(), new Pending(task, player.getLocation()));
    }

    private void doTeleport(Player player, Location destination, Runnable onArrive) {
        player.teleportAsync(destination).thenAccept(success -> {
            if (success && onArrive != null) {
                onArrive.run();
            }
        });
    }

    public boolean hasPending(UUID player) {
        return pending.containsKey(player);
    }

    public void cancel(UUID player, boolean notify) {
        Pending p = pending.remove(player);
        if (p != null) {
            p.task().cancel();
            if (notify) {
                Player online = plugin.getServer().getPlayer(player);
                if (online != null) {
                    messages.sendRaw(online, "<red>Teleport cancelled.</red>");
                }
            }
        }
    }

    @EventHandler
    public void onMove(PlayerMoveEvent event) {
        if (!config.getBoolean("teleport.cancel-on-move", true)) {
            return;
        }
        UUID id = event.getPlayer().getUniqueId();
        if (!pending.containsKey(id)) {
            return;
        }
        Location from = event.getFrom();
        Location to = event.getTo();
        if (from.getBlockX() != to.getBlockX() || from.getBlockY() != to.getBlockY() || from.getBlockZ() != to.getBlockZ()) {
            cancel(id, true);
        }
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        if (!config.getBoolean("teleport.cancel-on-damage", true)) {
            return;
        }
        if (event.getEntity() instanceof Player player && pending.containsKey(player.getUniqueId())) {
            cancel(player.getUniqueId(), true);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        cancel(event.getPlayer().getUniqueId(), false);
    }
}
