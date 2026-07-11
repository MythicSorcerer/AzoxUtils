package com.azox.utils.module.warps;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import com.azox.utils.core.storage.DataStore;
import com.azox.utils.core.ui.MenuSpec;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;

/**
 * Warps module — admin-set public teleport locations.
 *
 * <p>Commands: /setwarp, /delwarp, /warp, /warps (browser), /renamewarp. Warps are stored in the
 * {@code "warps"} storage namespace, keyed by the lowercased warp name.
 */
public final class WarpsModule implements AzoxModule {

    private static final String NAMESPACE = "warps";

    private Services services;

    @Override
    public String id() {
        return "warps";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /setwarp <name>
        commands.register("setwarp", "Save your location as a warp", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.WARP_SET)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can set warps.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /setwarp <name>");
                    return;
                }
                String key = key(args[0]);
                DataStore store = store();
                boolean existed = store.exists(key);
                ConfigurationSection section = store.getOrCreate(key);
                section.set("loc", player.getLocation());
                section.set("owner", player.getUniqueId().toString());
                section.set("created", System.currentTimeMillis());
                store.save(key);
                msg.sendRaw(player, (existed ? "<green>Updated warp <white><name></white>.</green>"
                        : "<green>Created warp <white><name></white>.</green>"), Messages.ph("name", key));
            }

            @Override
            public String permission() {
                return Perms.WARP_SET;
            }
        });

        // /delwarp <name>
        commands.register("delwarp", "Delete a warp", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.WARP_DEL)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /delwarp <name>");
                    return;
                }
                String key = key(args[0]);
                if (!store().exists(key)) {
                    msg.error(sender, "No warp named '" + key + "'.");
                    return;
                }
                if (!(sender instanceof Player player)) {
                    // No player to confirm with — delete directly from console.
                    store().delete(key);
                    msg.sendRaw(sender, "<green>Deleted warp <white><name></white>.</green>", Messages.ph("name", key));
                    return;
                }
                services.ui().confirm(player, id(), "Delete warp",
                        "Delete warp '" + key + "'?", () -> {
                            if (store().exists(key)) {
                                store().delete(key);
                                msg.sendRaw(player, "<green>Deleted warp <white><name></white>.</green>",
                                        Messages.ph("name", key));
                            } else {
                                msg.error(player, "No warp named '" + key + "'.");
                            }
                        });
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return warpSuggestions(args);
            }

            @Override
            public String permission() {
                return Perms.WARP_DEL;
            }
        });

        // /warp <name>
        commands.register("warp", "Teleport to a warp", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can use warps.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /warp <name>");
                    return;
                }
                warpTo(player, key(args[0]));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return warpSuggestions(args);
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /warps  — browser menu
        commands.register("warps", "Browse warps", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can browse warps.");
                    return;
                }
                List<String> names = sortedWarpNames();
                if (names.isEmpty()) {
                    msg.sendRaw(player, "<yellow>There are no warps yet.</yellow>");
                    return;
                }
                MenuSpec spec = new MenuSpec(id(), "<gold>Warps</gold>");
                for (String name : names) {
                    spec.button("<aqua>" + name + "</aqua>", "<gray>Click to teleport</gray>",
                            Material.ENDER_PEARL, p -> warpTo(p, name));
                }
                services.ui().openMenu(player, spec);
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /renamewarp <old> <new>
        commands.register("renamewarp", "Rename a warp", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.WARP_SET)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 2) {
                    msg.error(sender, "Usage: /renamewarp <old> <new>");
                    return;
                }
                String oldKey = key(args[0]);
                String newKey = key(args[1]);
                DataStore store = store();
                if (!store.exists(oldKey)) {
                    msg.error(sender, "No warp named '" + oldKey + "'.");
                    return;
                }
                if (store.exists(newKey)) {
                    msg.error(sender, "A warp named '" + newKey + "' already exists.");
                    return;
                }
                ConfigurationSection oldSection = store.get(oldKey);
                ConfigurationSection newSection = store.getOrCreate(newKey);
                if (oldSection != null) {
                    for (String path : oldSection.getKeys(false)) {
                        newSection.set(path, oldSection.get(path));
                    }
                }
                store.save(newKey);
                store.delete(oldKey);
                msg.sendRaw(sender, "<green>Renamed warp <white><old></white> to <white><new></white>.</green>",
                        Messages.ph("old", oldKey), Messages.ph("new", newKey));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                // Only complete the first arg (the existing warp name).
                if (args.length <= 1) {
                    return warpSuggestions(args);
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.WARP_SET;
            }
        });
    }

    // ---- shared logic ----

    private void warpTo(Player player, String key) {
        Messages msg = services.messages();
        DataStore store = store();
        ConfigurationSection section = store.get(key);
        if (section == null) {
            msg.error(player, "No warp named '" + key + "'.");
            return;
        }
        Location loc = section.getLocation("loc");
        if (loc == null || loc.getWorld() == null) {
            msg.error(player, "Warp '" + key + "' points to a missing world.");
            return;
        }

        long cooldownSeconds = services.config().getLong("warps.cooldown-seconds", 0L);
        String cooldownKey = "warp";
        if (cooldownSeconds > 0 && services.cooldowns().isActive(player.getUniqueId(), cooldownKey)) {
            msg.error(player, "You must wait "
                    + services.cooldowns().remainingFormatted(player.getUniqueId(), cooldownKey)
                    + " before warping again.");
            return;
        }

        int warmup = services.config().getInt("teleport.warmup-seconds", 3);
        services.teleport().teleport(player, loc, warmup, () -> {
            if (cooldownSeconds > 0) {
                services.cooldowns().set(player.getUniqueId(), cooldownKey, cooldownSeconds * 1000L);
            }
            msg.sendRaw(player, "<green>Warped to <white><name></white>.</green>", Messages.ph("name", key));
        });
    }

    // ---- helpers ----

    private DataStore store() {
        return services.storage().namespace(NAMESPACE);
    }

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private List<String> sortedWarpNames() {
        List<String> names = new ArrayList<>(store().ids());
        names.sort(String::compareTo);
        return names;
    }

    private List<String> warpSuggestions(String[] args) {
        String prefix = (args.length == 0 ? "" : args[args.length - 1]).toLowerCase(Locale.ROOT);
        return sortedWarpNames().stream()
                .filter(n -> n.startsWith(prefix))
                .collect(Collectors.toList());
    }
}
