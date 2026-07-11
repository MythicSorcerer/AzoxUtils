package com.azox.utils.module.teleport;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickEvent;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

/**
 * Teleport module: random teleport (/rtp) plus an in-memory teleport request system
 * (/tpa, /tpahere, /tpaccept, /tpdeny, /tpacceptall, /tpcancel).
 *
 * <p>Requests are keyed by target UUID -> list of pending requests targeting that player. Expiry
 * is enforced lazily (on access) and swept by a periodic task scheduled in {@link #onEnable}.
 */
public final class TeleportModule implements AzoxModule {

    private Services services;

    /** target UUID -> pending requests where they are the target. */
    private final Map<UUID, List<TeleportRequest>> incoming = new ConcurrentHashMap<>();
    private BukkitTask sweepTask;

    @Override
    public String id() {
        return "teleport";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        // Periodically drop expired requests (every 2s = 40 ticks).
        this.sweepTask = services.plugin().getServer().getScheduler().runTaskTimer(
                services.plugin(), this::sweepExpired, 40L, 40L);
    }

    @Override
    public void onDisable() {
        if (sweepTask != null) {
            sweepTask.cancel();
            sweepTask = null;
        }
        incoming.clear();
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        // /rtp (+ aliases)
        commands.register("rtp", "Random safe teleport", List.of("tpr", "tprandom", "randomtp"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doRtp(source.getSender());
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tpa <player>
        commands.register("tpa", "Request to teleport to a player", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doRequest(source.getSender(), args, TeleportRequest.Type.TO);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tpahere <player>
        commands.register("tpahere", "Request a player to teleport to you", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doRequest(source.getSender(), args, TeleportRequest.Type.HERE);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tpaccept [player]
        commands.register("tpaccept", "Accept a pending teleport request", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doAccept(source.getSender(), args);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return requesterNames(source.getSender(), lastArg(args));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tpdeny [player]
        commands.register("tpdeny", "Deny a pending teleport request", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doDeny(source.getSender(), args);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return requesterNames(source.getSender(), lastArg(args));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tpacceptall
        commands.register("tpacceptall", "Accept all pending teleport requests", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doAcceptAll(source.getSender());
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tpcancel
        commands.register("tpcancel", "Cancel your outgoing teleport request", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doCancel(source.getSender());
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tp <player> | /tp <player> <target> | /tp <x> <y> <z>  (overrides vanilla)
        commands.register("tp", "Teleport to a player or coordinates", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doTp(source.getSender(), args);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 2) {
                    return onlinePlayerNames(lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.TP_TP;
            }
        });

        // /setspawn
        commands.register("setspawn", "Set the global spawn location", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doSetSpawn(source.getSender());
            }

            @Override
            public String permission() {
                return Perms.TP_SETSPAWN;
            }
        });

        // /spawn
        commands.register("spawn", "Teleport to spawn", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                doSpawn(source.getSender());
            }

            @Override
            public String permission() {
                return null;
            }
        });
    }

    // ---- /rtp ------------------------------------------------------------

    private void doRtp(CommandSender sender) {
        Messages msg = services.messages();
        if (!(sender instanceof Player player)) {
            msg.error(sender, "Only players can use /rtp.");
            return;
        }
        World world = player.getWorld();
        String worldName = world.getName();

        List<String> blacklisted = services.config().raw().getStringList("rtp.blacklisted-worlds");
        if (blacklisted.stream().anyMatch(w -> w.equalsIgnoreCase(worldName))) {
            msg.error(sender, "Random teleport is disabled in this world.");
            return;
        }

        if (services.cooldowns().isActive(player.getUniqueId(), "rtp")) {
            msg.error(sender, "You must wait <white><t></white> before using /rtp again.",
                    Messages.ph("t", services.cooldowns().remainingFormatted(player.getUniqueId(), "rtp")));
            return;
        }

        int minRadius = worldInt(worldName, "min-radius", 500);
        int maxRadius = worldInt(worldName, "max-radius", 5000);
        int cooldownSeconds = worldInt(worldName, "cooldown-seconds", 60);
        int attempts = worldInt(worldName, "max-attempts", 25);

        Optional<Location> dest = services.locations().randomSafe(world.getSpawnLocation(), minRadius, maxRadius, attempts);
        if (dest.isEmpty()) {
            msg.error(sender, "Couldn't find a safe spot to teleport to. Try again.");
            return;
        }

        // Only set the cooldown once we know we have a destination.
        services.cooldowns().set(player.getUniqueId(), "rtp", cooldownSeconds * 1000L);

        int warmup = services.config().raw().getInt("teleport.warmup-seconds", 3);
        services.teleport().teleport(player, dest.get(), warmup,
                () -> msg.sendRaw(player, "<green>Teleported to a random location.</green>"));
    }

    /** Read rtp.worlds.&lt;world&gt;.&lt;key&gt;, falling back to rtp.default.&lt;key&gt;. */
    private int worldInt(String worldName, String key, int def) {
        ConfigurationSection worlds = services.config().raw().getConfigurationSection("rtp.worlds");
        if (worlds != null) {
            ConfigurationSection world = worlds.getConfigurationSection(worldName);
            if (world != null && world.isInt(key)) {
                return world.getInt(key);
            }
        }
        ConfigurationSection def0 = services.config().raw().getConfigurationSection("rtp.default");
        if (def0 != null && def0.isInt(key)) {
            return def0.getInt(key);
        }
        return def;
    }

    // ---- requests --------------------------------------------------------

    private void doRequest(CommandSender sender, String[] args, TeleportRequest.Type type) {
        Messages msg = services.messages();
        if (!(sender instanceof Player requester)) {
            msg.error(sender, "Only players can send teleport requests.");
            return;
        }
        if (args.length == 0) {
            msg.error(sender, "Usage: /" + (type == TeleportRequest.Type.TO ? "tpa" : "tpahere") + " <player>");
            return;
        }
        Player target = services.plugin().getServer().getPlayerExact(args[0]);
        if (target == null) {
            msg.error(sender, "Player not found: <white><p></white>", Messages.ph("p", args[0]));
            return;
        }
        if (target.equals(requester)) {
            msg.error(sender, "You can't teleport to yourself.");
            return;
        }

        // Replace any existing outgoing request from this requester to this target.
        removeOutgoing(requester.getUniqueId());

        int expirySeconds = services.config().raw().getInt("teleport.request-expiry-seconds", 60);
        long expiresAt = System.currentTimeMillis() + expirySeconds * 1000L;
        // For HERE requests capture the requester's current location so strict mode can use it.
        Location origin = type == TeleportRequest.Type.HERE ? requester.getLocation().clone() : null;
        TeleportRequest request = new TeleportRequest(
                requester.getUniqueId(), target.getUniqueId(), type, expiresAt, origin);
        incoming.computeIfAbsent(target.getUniqueId(), k -> new ArrayList<>()).add(request);

        if (type == TeleportRequest.Type.TO) {
            msg.sendRaw(requester, "<green>Sent a teleport request to <white><p></white>.</green>",
                    Messages.ph("p", target.getName()));
            promptTarget(target, requester.getName(),
                    "<white><p></white> wants to teleport to you.");
        } else {
            msg.sendRaw(requester, "<green>Asked <white><p></white> to teleport to you.</green>",
                    Messages.ph("p", target.getName()));
            promptTarget(target, requester.getName(),
                    "<white><p></white> wants you to teleport to them.");
        }
    }

    private void promptTarget(Player target, String requesterName, String question) {
        Messages msg = services.messages();
        // Clickable chat prompt (works regardless of UI mode) — no modal dialog.
        msg.sendRaw(target, question, Messages.ph("p", requesterName));
        Component accept = msg.render("<green>[Accept]</green>")
                .clickEvent(ClickEvent.callback(a -> acceptFrom(target, requesterName)));
        Component deny = msg.render("<red>[Deny]</red>")
                .clickEvent(ClickEvent.callback(a -> denyFrom(target, requesterName)));
        target.sendMessage(msg.prefix().append(accept).append(msg.render(" ")).append(deny));
        msg.sendRaw(target, "<gray>Type <white>/tpaccept " + requesterName
                + "</white> or <white>/tpdeny " + requesterName + "</white>.</gray>");
    }

    private void doAccept(CommandSender sender, String[] args) {
        Messages msg = services.messages();
        if (!(sender instanceof Player target)) {
            msg.error(sender, "Only players can accept teleport requests.");
            return;
        }
        List<TeleportRequest> list = activeIncoming(target.getUniqueId());
        if (list.isEmpty()) {
            msg.error(sender, "You have no pending teleport requests.");
            return;
        }
        TeleportRequest chosen;
        if (args.length > 0) {
            Player requester = services.plugin().getServer().getPlayerExact(args[0]);
            UUID want = requester != null ? requester.getUniqueId() : null;
            chosen = list.stream().filter(r -> r.requester().equals(want)).findFirst().orElse(null);
            if (chosen == null) {
                msg.error(sender, "No pending request from <white><p></white>.", Messages.ph("p", args[0]));
                return;
            }
        } else {
            // Most recent request.
            chosen = list.get(list.size() - 1);
        }
        completeRequest(target, chosen);
    }

    /** Accept the (most recent) request from a named requester; used by the interactive prompt. */
    private void acceptFrom(Player target, String requesterName) {
        Player requester = services.plugin().getServer().getPlayerExact(requesterName);
        if (requester == null) {
            return;
        }
        List<TeleportRequest> list = activeIncoming(target.getUniqueId());
        TeleportRequest chosen = list.stream()
                .filter(r -> r.requester().equals(requester.getUniqueId()))
                .reduce((a, b) -> b)
                .orElse(null);
        if (chosen != null) {
            completeRequest(target, chosen);
        }
    }

    /** Deny the (most recent) request from a named requester; used by the interactive prompt. */
    private void denyFrom(Player target, String requesterName) {
        Messages msg = services.messages();
        Player requester = services.plugin().getServer().getPlayerExact(requesterName);
        UUID want = requester != null ? requester.getUniqueId() : null;
        List<TeleportRequest> list = activeIncoming(target.getUniqueId());
        TeleportRequest chosen = list.stream()
                .filter(r -> r.requester().equals(want))
                .reduce((a, b) -> b)
                .orElse(null);
        if (chosen == null) {
            return;
        }
        list.remove(chosen);
        msg.sendRaw(target, "<yellow>Denied the teleport request.</yellow>");
        if (requester != null) {
            msg.sendRaw(requester, "<red><white><p></white> denied your teleport request.</red>",
                    Messages.ph("p", target.getName()));
        }
    }

    private void doDeny(CommandSender sender, String[] args) {
        Messages msg = services.messages();
        if (!(sender instanceof Player target)) {
            msg.error(sender, "Only players can deny teleport requests.");
            return;
        }
        List<TeleportRequest> list = activeIncoming(target.getUniqueId());
        if (list.isEmpty()) {
            msg.error(sender, "You have no pending teleport requests.");
            return;
        }
        TeleportRequest chosen;
        if (args.length > 0) {
            Player requester = services.plugin().getServer().getPlayerExact(args[0]);
            UUID want = requester != null ? requester.getUniqueId() : null;
            chosen = list.stream().filter(r -> r.requester().equals(want)).findFirst().orElse(null);
            if (chosen == null) {
                msg.error(sender, "No pending request from <white><p></white>.", Messages.ph("p", args[0]));
                return;
            }
        } else {
            chosen = list.get(list.size() - 1);
        }
        list.remove(chosen);
        msg.sendRaw(target, "<yellow>Denied the teleport request.</yellow>");
        Player requester = services.plugin().getServer().getPlayer(chosen.requester());
        if (requester != null) {
            msg.sendRaw(requester, "<red><white><p></white> denied your teleport request.</red>",
                    Messages.ph("p", target.getName()));
        }
    }

    private void doAcceptAll(CommandSender sender) {
        Messages msg = services.messages();
        if (!(sender instanceof Player target)) {
            msg.error(sender, "Only players can accept teleport requests.");
            return;
        }
        List<TeleportRequest> list = activeIncoming(target.getUniqueId());
        if (list.isEmpty()) {
            msg.error(sender, "You have no pending teleport requests.");
            return;
        }
        for (TeleportRequest r : new ArrayList<>(list)) {
            completeRequest(target, r);
        }
    }

    private void doCancel(CommandSender sender) {
        Messages msg = services.messages();
        if (!(sender instanceof Player requester)) {
            msg.error(sender, "Only players can cancel teleport requests.");
            return;
        }
        if (removeOutgoing(requester.getUniqueId())) {
            msg.sendRaw(requester, "<yellow>Cancelled your teleport request.</yellow>");
        } else {
            msg.error(sender, "You have no outgoing teleport request.");
        }
    }

    /** Teleport the correct party for a request and notify both. Removes the request. */
    private void completeRequest(Player target, TeleportRequest request) {
        Messages msg = services.messages();
        List<TeleportRequest> list = incoming.get(target.getUniqueId());
        if (list != null) {
            list.remove(request);
        }
        Player requester = services.plugin().getServer().getPlayer(request.requester());
        if (requester == null) {
            msg.error(target, "That player is no longer online.");
            return;
        }
        int warmup = services.config().raw().getInt("teleport.warmup-seconds", 3);

        if (request.type() == TeleportRequest.Type.TO) {
            // requester teleports to target
            Location dest = target.getLocation();
            msg.sendRaw(requester, "<green>Request accepted — teleporting to <white><p></white>.</green>",
                    Messages.ph("p", target.getName()));
            msg.sendRaw(target, "<green>You accepted <white><p></white>'s teleport request.</green>",
                    Messages.ph("p", requester.getName()));
            services.teleport().teleport(requester, dest, warmup, null);
        } else {
            // target teleports to requester
            Location dest;
            if (isStrictTpahere(request.requester()) && request.origin() != null) {
                // Strict: land where the requester WAS when the command was sent.
                dest = request.origin();
            } else {
                dest = requester.getLocation();
            }
            msg.sendRaw(target, "<green>Request accepted — teleporting to <white><p></white>.</green>",
                    Messages.ph("p", requester.getName()));
            msg.sendRaw(requester, "<green><white><p></white> accepted your teleport request.</green>",
                    Messages.ph("p", target.getName()));
            services.teleport().teleport(target, dest, warmup, null);
        }
    }

    /** Strict tpahere is on if the server config forces it or the requester opted in. */
    private boolean isStrictTpahere(UUID requester) {
        if (services.config().getBoolean("teleport.strict-tpahere", false)) {
            return true;
        }
        return services.playerSettings().getBoolean(requester, "strict-tpahere", false);
    }

    // ---- request bookkeeping --------------------------------------------

    /** Returns the live (mutable) list of non-expired incoming requests for a target. */
    private List<TeleportRequest> activeIncoming(UUID target) {
        List<TeleportRequest> list = incoming.get(target);
        if (list == null) {
            return new ArrayList<>();
        }
        long now = System.currentTimeMillis();
        list.removeIf(r -> r.isExpired(now));
        return list;
    }

    /** Remove any outgoing request sent by the given requester. Returns true if one was removed. */
    private boolean removeOutgoing(UUID requester) {
        boolean removed = false;
        for (List<TeleportRequest> list : incoming.values()) {
            if (list.removeIf(r -> r.requester().equals(requester))) {
                removed = true;
            }
        }
        return removed;
    }

    private void sweepExpired() {
        long now = System.currentTimeMillis();
        for (Map.Entry<UUID, List<TeleportRequest>> e : incoming.entrySet()) {
            List<TeleportRequest> list = e.getValue();
            List<TeleportRequest> expired = list.stream().filter(r -> r.isExpired(now)).collect(Collectors.toList());
            if (expired.isEmpty()) {
                continue;
            }
            list.removeAll(expired);
            Player target = services.plugin().getServer().getPlayer(e.getKey());
            for (TeleportRequest r : expired) {
                Player requester = services.plugin().getServer().getPlayer(r.requester());
                if (requester != null) {
                    services.messages().sendRaw(requester,
                            "<gray>Your teleport request expired.</gray>");
                }
                if (target != null) {
                    services.messages().sendRaw(target,
                            "<gray>A teleport request expired.</gray>");
                }
            }
        }
    }

    // ---- /tp ------------------------------------------------------------

    private void doTp(CommandSender sender, String[] args) {
        Messages msg = services.messages();
        if (args.length == 0) {
            msg.error(sender, "Usage: /tp <player> | /tp <player> <target> | /tp <x> <y> <z>");
            return;
        }

        int warmup = 0; // /tp is an instant admin teleport.

        // /tp <x> <y> <z>
        if (args.length == 3 && looksLikeCoords(args)) {
            if (!(sender instanceof Player player)) {
                msg.error(sender, "Console must teleport players, not coordinates.");
                return;
            }
            Double x = parseCoord(args[0], player.getLocation().getX());
            Double y = parseCoord(args[1], player.getLocation().getY());
            Double z = parseCoord(args[2], player.getLocation().getZ());
            if (x == null || y == null || z == null) {
                msg.error(sender, "Invalid coordinates.");
                return;
            }
            Location dest = new Location(player.getWorld(), x, y, z,
                    player.getLocation().getYaw(), player.getLocation().getPitch());
            services.teleport().teleport(player, dest, warmup, () -> msg.sendRaw(player,
                    "<green>Teleported to <white><x>, <y>, <z></white>.</green>",
                    Messages.ph("x", trim(x)), Messages.ph("y", trim(y)), Messages.ph("z", trim(z))));
            return;
        }

        // /tp <player> <target>
        if (args.length >= 2) {
            Player mover = services.plugin().getServer().getPlayerExact(args[0]);
            Player dest = services.plugin().getServer().getPlayerExact(args[1]);
            if (mover == null) {
                msg.error(sender, "Player not found: <white><p></white>", Messages.ph("p", args[0]));
                return;
            }
            if (dest == null) {
                msg.error(sender, "Player not found: <white><p></white>", Messages.ph("p", args[1]));
                return;
            }
            services.teleport().teleport(mover, dest.getLocation(), warmup, null);
            msg.sendRaw(sender, "<green>Teleported <white><a></white> to <white><b></white>.</green>",
                    Messages.ph("a", mover.getName()), Messages.ph("b", dest.getName()));
            return;
        }

        // /tp <player>
        if (!(sender instanceof Player player)) {
            msg.error(sender, "Console must specify two players: /tp <player> <target>");
            return;
        }
        Player dest = services.plugin().getServer().getPlayerExact(args[0]);
        if (dest == null) {
            msg.error(sender, "Player not found: <white><p></white>", Messages.ph("p", args[0]));
            return;
        }
        services.teleport().teleport(player, dest.getLocation(), warmup, () -> msg.sendRaw(player,
                "<green>Teleported to <white><p></white>.</green>", Messages.ph("p", dest.getName())));
    }

    private static boolean looksLikeCoords(String[] args) {
        for (String a : args) {
            if (parseCoord(a, 0.0) == null) {
                return false;
            }
        }
        return true;
    }

    /** Parse an absolute or {@code ~}-relative coordinate. Returns {@code null} if unparseable. */
    private static Double parseCoord(String s, double base) {
        try {
            if (s.startsWith("~")) {
                String rest = s.substring(1);
                double offset = rest.isEmpty() ? 0.0 : Double.parseDouble(rest);
                return base + offset;
            }
            return Double.parseDouble(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String trim(double d) {
        if (d == Math.floor(d)) {
            return String.valueOf((long) d);
        }
        return String.valueOf(d);
    }

    // ---- /setspawn & /spawn ---------------------------------------------

    private void doSetSpawn(CommandSender sender) {
        Messages msg = services.messages();
        if (!(sender instanceof Player player)) {
            msg.error(sender, "Only players can set the spawn.");
            return;
        }
        ConfigurationSection section = services.storage().namespace("spawn").getOrCreate("global");
        section.set("loc", player.getLocation());
        services.storage().namespace("spawn").save("global");
        msg.sendRaw(sender, "<green>Global spawn set to your location.</green>");
    }

    private void doSpawn(CommandSender sender) {
        Messages msg = services.messages();
        if (!(sender instanceof Player player)) {
            msg.error(sender, "Only players can teleport to spawn.");
            return;
        }
        int warmup = services.config().getInt("teleport.warmup-seconds", 3);
        ConfigurationSection section = services.storage().namespace("spawn").get("global");
        Location dest = section != null ? section.getLocation("loc") : null;
        if (dest == null) {
            dest = player.getWorld().getSpawnLocation();
            msg.sendRaw(sender, "<gray>No spawn set — sending you to the world spawn.</gray>");
        }
        services.teleport().teleport(player, dest, warmup,
                () -> msg.sendRaw(player, "<green>Teleported to spawn.</green>"));
    }

    // ---- helpers ---------------------------------------------------------

    private List<String> onlinePlayerNames(String prefix) {
        return services.plugin().getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    /** Tab-complete requester names for the sender's pending incoming requests. */
    private List<String> requesterNames(CommandSender sender, String prefix) {
        if (!(sender instanceof Player target)) {
            return List.of();
        }
        return activeIncoming(target.getUniqueId()).stream()
                .map(r -> services.plugin().getServer().getPlayer(r.requester()))
                .filter(p -> p != null)
                .map(Player::getName)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static String lastArg(String[] args) {
        return args.length == 0 ? "" : args[args.length - 1];
    }
}
