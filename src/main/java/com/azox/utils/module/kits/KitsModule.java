package com.azox.utils.module.kits;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import com.azox.utils.core.storage.DataStore;
import com.azox.utils.core.ui.MenuSpec;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Kits module — fully in-game configurable, no manual YAML editing.
 *
 * <p>Kit data lives in the {@code "kits"} storage namespace (entity id = lowercased kit name).
 * Per-player one-time redemptions and first-join grants are tracked in the {@code "redeemed"}
 * namespace, keyed by player UUID (see {@link RedemptionStore}).
 *
 * <p>Commands: {@code /kit [name]}, {@code /kits}, {@code /createkit}, {@code /editkit},
 * {@code /delkit}. Permissions: {@link Perms#KIT_USE}, {@link Perms#KIT_ADMIN}, and per-kit
 * {@link Perms#KIT_PREFIX} + name.
 */
public final class KitsModule implements AzoxModule {

    private Services services;
    private DataStore kits;
    private RedemptionStore redemptions;

    @Override
    public String id() {
        return "kits";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        this.kits = services.storage().namespace("kits");
        this.redemptions = new RedemptionStore(services.storage().namespace("redeemed"));
        services.plugin().getServer().getPluginManager()
                .registerEvents(new KitJoinListener(services, kits, redemptions), services.plugin());
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /kit [name]
        commands.register("kit", "Claim a kit", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can use kits.");
                    return;
                }
                if (!player.hasPermission(Perms.KIT_USE)) {
                    msg.error(player, "You don't have permission.");
                    return;
                }
                if (args.length == 0) {
                    openBrowser(player);
                    return;
                }
                giveKit(player, args[0]);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1 && source.getSender() instanceof Player player) {
                    return usableKitNames(player, lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.KIT_USE;
            }
        });

        // /kits — browser
        commands.register("kits", "Browse available kits", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can use kits.");
                    return;
                }
                if (!player.hasPermission(Perms.KIT_USE)) {
                    msg.error(player, "You don't have permission.");
                    return;
                }
                openBrowser(player);
            }

            @Override
            public String permission() {
                return Perms.KIT_USE;
            }
        });

        // /createkit <name>
        commands.register("createkit", "Create a kit from your inventory", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can create kits.");
                    return;
                }
                if (!player.hasPermission(Perms.KIT_ADMIN)) {
                    msg.error(player, "You don't have permission.");
                    return;
                }
                if (args.length == 0) {
                    msg.error(player, "Usage: /createkit <name>");
                    return;
                }
                String name = args[0].toLowerCase(Locale.ROOT);
                if (kits.exists(name)) {
                    msg.error(player, "A kit named '" + name + "' already exists.");
                    return;
                }
                Kit kit = new Kit(name);
                ConfigurationSection s = kits.getOrCreate(name);
                kit.setItems(s, player.getInventory().getContents());
                s.set("cooldown-seconds", 0L);
                s.set("one-time", false);
                s.set("first-join", false);
                s.set("permission", Perms.KIT_PREFIX + name);
                kits.save(name);
                msg.sendRaw(player, "<green>Created kit <white><kit></white>. Use <white>/editkit <kit></white> to configure it.</green>",
                        Messages.ph("kit", name));
            }

            @Override
            public String permission() {
                return Perms.KIT_ADMIN;
            }
        });

        // /editkit <name>
        commands.register("editkit", "Configure a kit in-game", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can edit kits.");
                    return;
                }
                if (!player.hasPermission(Perms.KIT_ADMIN)) {
                    msg.error(player, "You don't have permission.");
                    return;
                }
                if (args.length == 0 || !kits.exists(args[0].toLowerCase(Locale.ROOT))) {
                    msg.error(player, "Usage: /editkit <existing kit>");
                    return;
                }
                openEditMenu(player, args[0].toLowerCase(Locale.ROOT));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(kits.ids(), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.KIT_ADMIN;
            }
        });

        // /delkit <name>
        commands.register("delkit", "Delete a kit", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can delete kits.");
                    return;
                }
                if (!player.hasPermission(Perms.KIT_ADMIN)) {
                    msg.error(player, "You don't have permission.");
                    return;
                }
                if (args.length == 0 || !kits.exists(args[0].toLowerCase(Locale.ROOT))) {
                    msg.error(player, "Usage: /delkit <existing kit>");
                    return;
                }
                String name = args[0].toLowerCase(Locale.ROOT);
                services.ui().confirm(player, id(), "Delete kit", "Delete kit '" + name + "'? This cannot be undone.", () -> {
                    kits.delete(name);
                    msg.sendRaw(player, "<green>Deleted kit <white><kit></white>.</green>", Messages.ph("kit", name));
                });
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(kits.ids(), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.KIT_ADMIN;
            }
        });
    }

    // ---- kit granting ----------------------------------------------------

    private void giveKit(Player player, String rawName) {
        Messages msg = services.messages();
        String name = rawName.toLowerCase(Locale.ROOT);
        ConfigurationSection s = kits.get(name);
        if (s == null) {
            msg.error(player, "No such kit: " + name);
            return;
        }
        Kit kit = new Kit(name);
        if (!player.hasPermission(kit.permission(s))) {
            msg.error(player, "You don't have access to that kit.");
            return;
        }
        if (kit.oneTime(s) && redemptions.hasRedeemed(player.getUniqueId(), name)) {
            msg.error(player, "You have already claimed the '" + name + "' kit.");
            return;
        }
        String cdKey = "kit." + name;
        if (services.cooldowns().isActive(player.getUniqueId(), cdKey)) {
            msg.sendRaw(player, "<red>You must wait <white><time></white> before claiming this kit again.</red>",
                    Messages.ph("time", services.cooldowns().remainingFormatted(player.getUniqueId(), cdKey)));
            return;
        }
        List<ItemStack> items = kit.items(s);
        if (items.isEmpty()) {
            msg.error(player, "That kit is empty.");
            return;
        }
        for (ItemStack item : items) {
            player.getInventory().addItem(item.clone());
        }
        long cd = kit.cooldownSeconds(s);
        if (cd > 0) {
            services.cooldowns().set(player.getUniqueId(), cdKey, cd * 1000L);
        }
        if (kit.oneTime(s)) {
            redemptions.markRedeemed(player.getUniqueId(), name);
        }
        msg.sendRaw(player, "<green>You received the <white><kit></white> kit.</green>", Messages.ph("kit", name));
    }

    // ---- menus -----------------------------------------------------------

    private void openBrowser(Player player) {
        Messages msg = services.messages();
        MenuSpec spec = new MenuSpec(id(), "Kits");
        boolean any = false;
        for (String name : kits.ids()) {
            ConfigurationSection s = kits.get(name);
            if (s == null) {
                continue;
            }
            Kit kit = new Kit(name);
            if (!player.hasPermission(kit.permission(s))) {
                continue;
            }
            any = true;
            List<ItemStack> items = kit.items(s);
            Material icon = items.isEmpty() ? Material.CHEST : items.get(0).getType();
            String tooltip = kit.oneTime(s) ? "<gray>One-time kit</gray>"
                    : kit.cooldownSeconds(s) > 0 ? "<gray>Cooldown: " + kit.cooldownSeconds(s) + "s</gray>"
                    : "<gray>Click to claim</gray>";
            spec.button("<white>" + name + "</white>", tooltip, icon, p -> giveKit(p, name));
        }
        if (!any) {
            msg.error(player, "No kits are available to you.");
            return;
        }
        services.ui().openMenu(player, spec);
    }

    private void openEditMenu(Player player, String name) {
        Messages msg = services.messages();
        ConfigurationSection s = kits.get(name);
        if (s == null) {
            msg.error(player, "No such kit: " + name);
            return;
        }
        Kit kit = new Kit(name);
        MenuSpec spec = new MenuSpec(id(), "Edit kit: " + name);

        spec.button("<yellow>Cooldown: " + kit.cooldownSeconds(s) + "s</yellow>",
                "<gray>Set cooldown in seconds</gray>", Material.CLOCK, p ->
                services.ui().promptText(p, id(), "Cooldown", "Cooldown seconds", String.valueOf(kit.cooldownSeconds(s)), value -> {
                    long secs;
                    try {
                        secs = Math.max(0L, Long.parseLong(value.trim()));
                    } catch (NumberFormatException e) {
                        msg.error(p, "Not a number: " + value);
                        return;
                    }
                    s.set("cooldown-seconds", secs);
                    kits.save(name);
                    msg.sendRaw(p, "<green>Cooldown set to <white><v></white>s.</green>", Messages.ph("v", String.valueOf(secs)));
                }));

        spec.button("<yellow>One-time: " + kit.oneTime(s) + "</yellow>",
                "<gray>Toggle single-use</gray>", Material.PAPER, p -> {
                    boolean next = !kit.oneTime(s);
                    s.set("one-time", next);
                    kits.save(name);
                    msg.sendRaw(p, "<green>One-time set to <white><v></white>.</green>", Messages.ph("v", String.valueOf(next)));
                });

        spec.button("<yellow>First-join: " + kit.firstJoin(s) + "</yellow>",
                "<gray>Toggle granting on first join</gray>", Material.OAK_DOOR, p -> {
                    boolean next = !kit.firstJoin(s);
                    s.set("first-join", next);
                    kits.save(name);
                    msg.sendRaw(p, "<green>First-join set to <white><v></white>.</green>", Messages.ph("v", String.valueOf(next)));
                });

        spec.button("<yellow>Permission</yellow>",
                "<gray>" + kit.permission(s) + "</gray>", Material.NAME_TAG, p ->
                services.ui().promptText(p, id(), "Permission", "Permission node", kit.permission(s), value -> {
                    s.set("permission", value.trim());
                    kits.save(name);
                    msg.sendRaw(p, "<green>Permission set to <white><v></white>.</green>", Messages.ph("v", value.trim()));
                }));

        services.ui().openMenu(player, spec);
    }

    // ---- helpers ---------------------------------------------------------

    private List<String> usableKitNames(Player player, String prefix) {
        return kits.ids().stream()
                .filter(name -> {
                    ConfigurationSection s = kits.get(name);
                    return s != null && player.hasPermission(new Kit(name).permission(s));
                })
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static List<String> filter(java.util.Collection<String> options, String prefix) {
        return options.stream()
                .filter(o -> o.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static String lastArg(String[] args) {
        return args.length == 0 ? "" : args[args.length - 1];
    }
}
