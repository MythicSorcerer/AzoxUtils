package com.azox.utils.module.homes;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.permissions.PermissionAttachmentInfo;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import com.azox.utils.core.ui.MenuSpec;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;

/**
 * FLAGSHIP dialog showcase — player-set homes with the same teleport mechanics as warps.
 *
 * <p>Commands: /sethome, /home, /delhome, /homes (dialog browser), /renamehome, /edithome, /phome.
 * Homes are stored in the {@code "homes"} namespace keyed by player UUID; each home carries a
 * {@code loc} and a {@code public} flag. The per-player home limit is derived from permission tiers
 * {@code azox.homes.<n>} (highest wins), {@code azox.homes.unlimited}, or config default.
 */
public final class HomesModule implements AzoxModule {

    private static final String MODULE_ID = "homes";
    private static final String DEFAULT_HOME = "home";
    private static final java.text.SimpleDateFormat DATE_FORMAT =
            new java.text.SimpleDateFormat("yyyy-MM-dd", Locale.ROOT);

    private Services services;
    private HomeData data;

    @Override
    public String id() {
        return MODULE_ID;
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        this.data = new HomeData(services.storage().namespace(MODULE_ID));
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /sethome [name]
        commands.register("sethome", "Set a home at your location", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                String name = args.length > 0 ? args[0] : DEFAULT_HOME;
                if (!validName(name)) {
                    msg.error(player, "Invalid home name.");
                    return;
                }
                boolean replacing = data.exists(player.getUniqueId(), name);
                if (!replacing) {
                    int limit = homeLimit(player);
                    int current = data.count(player.getUniqueId());
                    if (limit >= 0 && current >= limit) {
                        msg.error(player, "You have reached your home limit (<white><limit></white>).",
                                Messages.ph("limit", String.valueOf(limit)));
                        return;
                    }
                }
                Location rounded = HomeData.roundLocation(player.getLocation(),
                        services.config().getString("homes.coordinate-rounding", "none"));
                data.set(player.getUniqueId(), player.getName(), name, rounded);
                msg.sendRaw(player, "<green>Home <white><name></white> set.</green>",
                        Messages.ph("name", name));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /home [name]
        commands.register("home", "Teleport to one of your homes", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                List<String> names = data.names(player.getUniqueId());
                if (names.isEmpty()) {
                    msg.error(player, "You have no homes. Use /sethome first.");
                    return;
                }
                String name = args.length > 0 ? args[0] : (names.size() == 1 ? names.get(0) : DEFAULT_HOME);
                teleportToOwnHome(player, name);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1 && source.getSender() instanceof Player player) {
                    return filter(data.names(player.getUniqueId()), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /delhome <name>
        commands.register("delhome", "Delete one of your homes", List.of("removehome"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                if (args.length == 0) {
                    msg.error(player, "Usage: /delhome <name>");
                    return;
                }
                String name = args[0];
                if (!data.exists(player.getUniqueId(), name)) {
                    msg.error(player, "You have no home named <white><name></white>.", Messages.ph("name", name));
                    return;
                }
                services.ui().confirm(player, MODULE_ID, "<red>Delete home</red>",
                        "Delete home <white>" + name + "</white>?", () -> {
                            if (data.exists(player.getUniqueId(), name)) {
                                data.remove(player.getUniqueId(), name);
                                msg.sendRaw(player, "<green>Deleted home <white><name></white>.</green>",
                                        Messages.ph("name", name));
                            }
                        });
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1 && source.getSender() instanceof Player player) {
                    return filter(data.names(player.getUniqueId()), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /homes  — dialog browser
        commands.register("homes", "Browse your homes", List.of("homelist"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                openBrowser(player);
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /renamehome <old> <new>
        commands.register("renamehome", "Rename one of your homes", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                if (args.length < 2) {
                    msg.error(player, "Usage: /renamehome <old> <new>");
                    return;
                }
                String oldName = args[0];
                String newName = args[1];
                if (!validName(newName)) {
                    msg.error(player, "Invalid home name.");
                    return;
                }
                if (!data.exists(player.getUniqueId(), oldName)) {
                    msg.error(player, "You have no home named <white><name></white>.", Messages.ph("name", oldName));
                    return;
                }
                if (data.exists(player.getUniqueId(), newName)) {
                    msg.error(player, "A home named <white><name></white> already exists.", Messages.ph("name", newName));
                    return;
                }
                if (data.rename(player.getUniqueId(), oldName, newName)) {
                    msg.sendRaw(player, "<green>Renamed <white><old></white> to <white><new></white>.</green>",
                            Messages.ph("old", oldName), Messages.ph("new", newName));
                } else {
                    msg.error(player, "Could not rename that home.");
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1 && source.getSender() instanceof Player player) {
                    return filter(data.names(player.getUniqueId()), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /edithome <name>  — move to current location and/or toggle public via menu
        commands.register("edithome", "Move a home here or toggle its visibility", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                if (args.length == 0) {
                    msg.error(player, "Usage: /edithome <name>");
                    return;
                }
                String name = args[0];
                if (!data.exists(player.getUniqueId(), name)) {
                    msg.error(player, "You have no home named <white><name></white>.", Messages.ph("name", name));
                    return;
                }
                openEditMenu(player, name);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1 && source.getSender() instanceof Player player) {
                    return filter(data.names(player.getUniqueId()), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /phome <player>:<name>  (or "<player> <name>")  — teleport to another's public home
        commands.register("phome", "Teleport to another player's public home", List.of("publichome"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                String ownerName;
                String homeName;
                if (args.length == 1 && args[0].contains(":")) {
                    String[] parts = args[0].split(":", 2);
                    ownerName = parts[0];
                    homeName = parts[1];
                } else if (args.length >= 2) {
                    ownerName = args[0];
                    homeName = args[1];
                } else {
                    msg.error(player, "Usage: /phome <player>:<name>");
                    return;
                }
                UUID ownerId = resolveOwner(ownerName);
                if (ownerId == null || !data.exists(ownerId, homeName)) {
                    msg.error(player, "No such home: <white><owner>:<name></white>.",
                            Messages.ph("owner", ownerName), Messages.ph("name", homeName));
                    return;
                }
                teleportToPublicHome(player, ownerId, ownerName, homeName);
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /phomes  — browse other players' public homes
        commands.register("phomes", "Browse other players' public homes", List.of("publichomes"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                Player player = asPlayer(source, msg);
                if (player == null) {
                    return;
                }
                openPublicBrowser(player);
            }

            @Override
            public String permission() {
                return null;
            }
        });
    }

    // ---- core actions ----

    private void teleportToOwnHome(Player player, String name) {
        Messages msg = services.messages();
        if (!data.exists(player.getUniqueId(), name)) {
            msg.error(player, "You have no home named <white><name></white>.", Messages.ph("name", name));
            return;
        }
        long cooldownSeconds = services.config().getLong("homes.cooldown-seconds", 0L);
        if (cooldownSeconds > 0 && services.cooldowns().isActive(player.getUniqueId(), "home")) {
            msg.error(player, "You must wait <white><time></white> before using /home again.",
                    Messages.ph("time", services.cooldowns().remainingFormatted(player.getUniqueId(), "home")));
            return;
        }
        Location loc = data.location(player.getUniqueId(), name);
        if (loc == null || loc.getWorld() == null) {
            msg.error(player, "That home's world is not loaded.");
            return;
        }
        int warmup = services.config().getInt("homes.warmup-seconds",
                services.config().getInt("teleport.warmup-seconds", 3));
        services.teleport().teleport(player, loc, warmup, () -> {
            if (cooldownSeconds > 0) {
                services.cooldowns().set(player.getUniqueId(), "home", cooldownSeconds * 1000L);
            }
            msg.sendRaw(player, "<green>Teleported to <white><name></white>.</green>", Messages.ph("name", name));
        });
    }

    /** Teleports {@code player} to another player's home, enforcing the public flag (unless bypass). */
    private void teleportToPublicHome(Player player, UUID ownerId, String ownerName, String homeName) {
        Messages msg = services.messages();
        if (!data.exists(ownerId, homeName)) {
            msg.error(player, "No such home: <white><owner>:<name></white>.",
                    Messages.ph("owner", ownerName), Messages.ph("name", homeName));
            return;
        }
        boolean bypass = player.hasPermission(Perms.HOME_OTHERS);
        if (!data.isPublic(ownerId, homeName) && !bypass) {
            msg.error(player, "That home is private.");
            return;
        }
        Location loc = data.location(ownerId, homeName);
        if (loc == null || loc.getWorld() == null) {
            msg.error(player, "That home's world is not loaded.");
            return;
        }
        int warmup = services.config().getInt("homes.warmup-seconds",
                services.config().getInt("teleport.warmup-seconds", 3));
        services.teleport().teleport(player, loc, warmup, () ->
                msg.sendRaw(player, "<green>Teleported to <white><owner></white>'s home <white><name></white>.</green>",
                        Messages.ph("owner", ownerName), Messages.ph("name", homeName)));
    }

    private void openBrowser(Player player) {
        Messages msg = services.messages();
        List<String> names = data.names(player.getUniqueId());
        if (names.isEmpty()) {
            msg.error(player, "You have no homes. Use /sethome first.");
            return;
        }
        UUID id = player.getUniqueId();
        MenuSpec spec = new MenuSpec(MODULE_ID, "<gold>Your Homes</gold>");
        for (String name : names) {
            spec.button("<aqua>" + name + "</aqua>", homeTooltip(id, name), Material.RED_BED,
                    p -> teleportToOwnHome(p, name));
            spec.button("<yellow>Edit " + name + "</yellow>", "Edit this home's settings",
                    Material.WRITABLE_BOOK, p -> openEditMenu(p, name));
        }
        spec.button("<green>Public homes</green>", "Browse other players' public homes",
                Material.ENDER_EYE, p -> p.performCommand("phomes"));
        spec.button("<gold>Warps</gold>", "Browse server warps",
                Material.NETHER_STAR, p -> p.performCommand("warps"));
        spec.button("<gray>Back</gray>", "Close this menu", Material.BARRIER, p -> { });
        services.ui().openMenu(player, spec);
    }

    private void openPublicBrowser(Player player) {
        Messages msg = services.messages();
        MenuSpec spec = new MenuSpec(MODULE_ID, "<gold>Public Homes</gold>");
        int found = 0;
        for (String rawId : services.storage().namespace(MODULE_ID).ids()) {
            UUID ownerId;
            try {
                ownerId = UUID.fromString(rawId);
            } catch (IllegalArgumentException ignored) {
                continue;
            }
            if (ownerId.equals(player.getUniqueId())) {
                continue;
            }
            for (String name : data.names(ownerId)) {
                if (!data.isPublic(ownerId, name)) {
                    continue;
                }
                String ownerName = data.getOwnerName(ownerId, name);
                if (ownerName == null || ownerName.isEmpty()) {
                    OfflinePlayer op = services.plugin().getServer().getOfflinePlayer(ownerId);
                    ownerName = op.getName() != null ? op.getName() : ownerId.toString();
                }
                final String labelOwner = ownerName;
                final String homeName = name;
                spec.button("<aqua>" + ownerName + ": " + name + "</aqua>",
                        publicHomeTooltip(ownerId, name, ownerName), Material.RED_BED,
                        p -> teleportToPublicHome(p, ownerId, labelOwner, homeName));
                found++;
            }
        }
        if (found == 0) {
            msg.error(player, "There are no public homes to browse.");
            return;
        }
        spec.button("<gray>Back</gray>", "Close this menu", Material.BARRIER, p -> { });
        services.ui().openMenu(player, spec);
    }

    private void openEditMenu(Player player, String name) {
        Messages msg = services.messages();
        UUID id = player.getUniqueId();
        if (!data.exists(id, name)) {
            msg.error(player, "You have no home named <white><name></white>.", Messages.ph("name", name));
            return;
        }
        boolean pub = data.isPublic(id, name);
        MenuSpec spec = new MenuSpec(MODULE_ID, "<gold>Edit home: " + name + "</gold>");

        // Leading info button (context only).
        spec.button("<gray>" + name + " — info</gray>", homeTooltip(id, name), Material.MAP, p -> { });

        spec.button("<yellow>Teleport there</yellow>", "Teleport to this home",
                Material.ENDER_PEARL, p -> teleportToOwnHome(p, name));

        spec.button("<yellow>Relocate here</yellow>", "Move this home to your current location",
                Material.GRASS_BLOCK, p -> services.ui().confirm(p, MODULE_ID, "<gold>Relocate home</gold>",
                        "Relocate your home here?", () -> {
                            if (data.exists(p.getUniqueId(), name)) {
                                Location rounded = HomeData.roundLocation(p.getLocation(),
                                        services.config().getString("homes.coordinate-rounding", "none"));
                                data.set(p.getUniqueId(), p.getName(), name, rounded);
                                msg.sendRaw(p, "<green>Home <white><name></white> moved here.</green>",
                                        Messages.ph("name", name));
                            }
                        }));

        String toggleLabel = pub ? "<red>Make private</red>" : "<green>Make public</green>";
        spec.button(toggleLabel, "Toggle whether others can /phome to this home",
                Material.LEVER, p -> services.ui().confirm(p, MODULE_ID, "<gold>Change visibility</gold>",
                        pub ? "Make this home private?" : "Make this home public?", () -> {
                            if (data.exists(p.getUniqueId(), name)) {
                                boolean now = !data.isPublic(p.getUniqueId(), name);
                                data.setPublic(p.getUniqueId(), name, now);
                                msg.sendRaw(p, "<green>Home <white><name></white> is now <white><state></white>.</green>",
                                        Messages.ph("name", name), Messages.ph("state", now ? "public" : "private"));
                            }
                        }));

        spec.button("<yellow>Rename</yellow>", "Give this home a new name",
                Material.NAME_TAG, p -> services.ui().promptText(p, MODULE_ID, "<gold>Rename home</gold>",
                        "New name", name, input -> {
                            String newName = input == null ? "" : input.trim();
                            if (!validName(newName)) {
                                msg.error(p, "Invalid home name.");
                                return;
                            }
                            if (!data.exists(p.getUniqueId(), name)) {
                                msg.error(p, "That home no longer exists.");
                                return;
                            }
                            if (data.exists(p.getUniqueId(), newName)) {
                                msg.error(p, "A home named <white><name></white> already exists.",
                                        Messages.ph("name", newName));
                                return;
                            }
                            if (data.rename(p.getUniqueId(), name, newName)) {
                                msg.sendRaw(p, "<green>Renamed <white><old></white> to <white><new></white>.</green>",
                                        Messages.ph("old", name), Messages.ph("new", newName));
                            } else {
                                msg.error(p, "Could not rename that home.");
                            }
                        }));

        spec.button("<yellow>Description</yellow>", "Set a description for this home",
                Material.PAPER, p -> services.ui().promptText(p, MODULE_ID, "<gold>Home description</gold>",
                        "Description", data.getDescription(id, name), input -> {
                            if (!data.exists(p.getUniqueId(), name)) {
                                msg.error(p, "That home no longer exists.");
                                return;
                            }
                            data.setDescription(p.getUniqueId(), name, input == null ? "" : input.trim());
                            msg.sendRaw(p, "<green>Updated description for <white><name></white>.</green>",
                                    Messages.ph("name", name));
                        }));

        spec.button("<red>Delete</red>", "Delete this home",
                Material.BARRIER, p -> services.ui().confirm(p, MODULE_ID, "<red>Delete home</red>",
                        "Delete home <white>" + name + "</white>?", () -> {
                            if (data.exists(p.getUniqueId(), name)) {
                                data.remove(p.getUniqueId(), name);
                                msg.sendRaw(p, "<green>Deleted home <white><name></white>.</green>",
                                        Messages.ph("name", name));
                            }
                        }));

        services.ui().openMenu(player, spec);
    }

    /** Builds a tooltip line block for one of the viewer's own homes. */
    private String homeTooltip(UUID owner, String name) {
        StringBuilder sb = new StringBuilder();
        sb.append(data.isPublic(owner, name) ? "<green>Public</green>" : "<gray>Private</gray>");
        sb.append(coordsLine(data.location(owner, name)));
        String desc = data.getDescription(owner, name);
        if (desc != null && !desc.isEmpty()) {
            sb.append("\n<white>").append(desc).append("</white>");
        }
        long created = data.getCreated(owner, name);
        if (created > 0L) {
            sb.append("\n<dark_gray>Created ").append(DATE_FORMAT.format(new java.util.Date(created))).append("</dark_gray>");
        }
        return sb.toString();
    }

    /** Builds a tooltip line block for another player's public home. */
    private String publicHomeTooltip(UUID owner, String name, String ownerName) {
        StringBuilder sb = new StringBuilder();
        sb.append("<gray>Owner: <white>").append(ownerName).append("</white></gray>");
        sb.append(coordsLine(data.location(owner, name)));
        String desc = data.getDescription(owner, name);
        if (desc != null && !desc.isEmpty()) {
            sb.append("\n<white>").append(desc).append("</white>");
        }
        sb.append("\n<gray>Click to teleport</gray>");
        return sb.toString();
    }

    private static String coordsLine(Location loc) {
        if (loc == null) {
            return "";
        }
        String world = loc.getWorld() != null ? loc.getWorld().getName() : "?";
        return String.format(Locale.ROOT, "\n<gray>%s — X %.1f Y %.1f Z %.1f</gray>",
                world, loc.getX(), loc.getY(), loc.getZ());
    }

    // ---- permission tier limit ----

    /**
     * Resolves the player's home limit. {@link Perms#HOMES_UNLIMITED} yields {@code -1} (unlimited).
     * Otherwise the highest integer {@code n} among granted {@code azox.homes.<n>} permissions wins;
     * if none are present, falls back to config {@code homes.default-limit} (default 1).
     */
    private int homeLimit(Player player) {
        if (player.hasPermission(Perms.HOMES_UNLIMITED)) {
            return -1;
        }
        int best = -1;
        for (PermissionAttachmentInfo info : player.getEffectivePermissions()) {
            if (!info.getValue()) {
                continue;
            }
            String perm = info.getPermission().toLowerCase(Locale.ROOT);
            if (!perm.startsWith(Perms.HOMES_TIER_PREFIX)) {
                continue;
            }
            String suffix = perm.substring(Perms.HOMES_TIER_PREFIX.length());
            try {
                best = Math.max(best, Integer.parseInt(suffix));
            } catch (NumberFormatException ignored) {
                // non-numeric tier node (e.g. "unlimited"); skip
            }
        }
        if (best >= 0) {
            return best;
        }
        return services.config().getInt("homes.default-limit", 1);
    }

    // ---- helpers ----

    private Player asPlayer(CommandSourceStack source, Messages msg) {
        if (source.getSender() instanceof Player player) {
            return player;
        }
        msg.error(source.getSender(), "Only players can use this command.");
        return null;
    }

    /** Resolves a home owner by name: online first, then cached offline, then stored-name scan. */
    private UUID resolveOwner(String name) {
        Player online = services.plugin().getServer().getPlayerExact(name);
        if (online != null) {
            return online.getUniqueId();
        }
        OfflinePlayer cached = services.plugin().getServer().getOfflinePlayerIfCached(name);
        if (cached != null) {
            return cached.getUniqueId();
        }
        for (String id : services.storage().namespace(MODULE_ID).ids()) {
            try {
                UUID uuid = UUID.fromString(id);
                OfflinePlayer op = services.plugin().getServer().getOfflinePlayer(uuid);
                if (name.equalsIgnoreCase(op.getName())) {
                    return uuid;
                }
            } catch (IllegalArgumentException ignored) {
                // malformed id key; skip
            }
        }
        return null;
    }

    private static boolean validName(String name) {
        return name != null && !name.isBlank() && name.matches("[A-Za-z0-9_-]{1,32}");
    }

    private static List<String> filter(List<String> options, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        return options.stream()
                .filter(o -> o.toLowerCase(Locale.ROOT).startsWith(lower))
                .collect(Collectors.toList());
    }

    private static String lastArg(String[] args) {
        return args.length == 0 ? "" : args[args.length - 1];
    }
}
