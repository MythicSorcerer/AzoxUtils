package com.azox.utils.module.admin;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import com.azox.utils.core.time.DurationParser;
import io.papermc.paper.ban.BanListType;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.Arrays;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.Registry;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.OfflinePlayer;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.ban.ProfileBanList;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import net.kyori.adventure.text.Component;

/**
 * Admin tools: vanish, bans, kicks, lightning,
 * burn/extinguish, heal/feed, and speed. Feedback is plain-chat via {@link Messages}.
 */
public final class AdminModule implements AzoxModule {

    private Services services;
    private VanishListener vanish;
    private PunishmentLog punishmentLog;

    @Override
    public String id() {
        return "admin";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        this.vanish = new VanishListener(services);
        this.punishmentLog = new PunishmentLog(services);
        var pm = services.plugin().getServer().getPluginManager();
        pm.registerEvents(vanish, services.plugin());
        pm.registerEvents(new BanLoginListener(services), services.plugin());
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        registerVanish(commands, msg);
        registerBanCommands(commands, msg);
        registerLightning(commands, msg);
        registerBurn(commands, msg);
        registerHealFeed(commands, msg);
        registerSetHealth(commands, msg);
        registerSpeed(commands, msg);
        registerEnchant(commands, msg);
    }

    // ---- /vanish ----

    private void registerVanish(Commands commands, Messages msg) {
        commands.register("vanish", "Toggle full invisibility", List.of("v"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_VANISH)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                Player target = resolveTarget(sender, args, 0);
                if (target == null) {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                boolean now = !vanish.isVanished(target.getUniqueId());
                vanish.apply(target, now);
                msg.sendRaw(target, now
                        ? "<green>You are now <white>vanished</white>.</green>"
                        : "<green>You are no longer vanished.</green>");
                if (target != sender) {
                    msg.sendRaw(sender, "<green><player> is now <white><state></white>.</green>",
                            Messages.ph("player", target.getName()),
                            Messages.ph("state", now ? "vanished" : "visible"));
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_VANISH;
            }
        });
    }

    // ---- /tempban, /ban, /unban, /kick ----

    private void registerBanCommands(Commands commands, Messages msg) {
        // /tempban <player> <duration> <reason...>
        commands.register("tempban", "Temporarily ban a player", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_BAN)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 2) {
                    msg.error(sender, "Usage: /tempban <player> <duration> <reason...>");
                    return;
                }
                long millis = DurationParser.parseMillis(args[1]);
                if (millis <= 0) {
                    msg.error(sender, "Invalid duration: " + args[1]);
                    return;
                }
                String reason = args.length > 2 ? joinFrom(args, 2) : "Banned by an operator.";
                Date expires = new Date(System.currentTimeMillis() + millis);
                banPlayer(sender, args[0], reason, expires, msg,
                        "<green>Banned <white><player></white> for <white><dur></white>.</green>",
                        Messages.ph("dur", DurationParser.format(millis)));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return args.length <= 1 ? onlinePlayerNames(lastArg(args)) : List.of();
            }

            @Override
            public String permission() {
                return Perms.ADMIN_BAN;
            }
        });

        // /ban <player> <reason...>
        commands.register("ban", "Permanently ban a player", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_BAN)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /ban <player> <reason...>");
                    return;
                }
                String reason = args.length > 1 ? joinFrom(args, 1) : "Banned by an operator.";
                banPlayer(sender, args[0], reason, null, msg,
                        "<green>Permanently banned <white><player></white>.</green>");
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return args.length <= 1 ? onlinePlayerNames(lastArg(args)) : List.of();
            }

            @Override
            public String permission() {
                return Perms.ADMIN_BAN;
            }
        });

        // /unban <player>
        commands.register("unban", "Lift a ban", List.of("pardon"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_BAN)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /unban <player>");
                    return;
                }
                ProfileBanList list = services.plugin().getServer().getBanList(BanListType.PROFILE);
                list.pardon(services.plugin().getServer().createProfile(args[0]));
                msg.sendRaw(sender, "<green>Unbanned <white><player></white>.</green>",
                        Messages.ph("player", args[0]));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_BAN;
            }
        });

        // /kick <player> [reason...]
        commands.register("kick", "Kick a player", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_KICK)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /kick <player> [reason...]");
                    return;
                }
                Player target = services.plugin().getServer().getPlayerExact(args[0]);
                if (target == null) {
                    msg.error(sender, "Player not online: " + args[0]);
                    return;
                }
                String reason = args.length > 1 ? joinFrom(args, 1) : "Kicked by an operator.";
                target.kick(legacy(reason));
                msg.sendRaw(sender, "<green>Kicked <white><player></white>.</green>",
                        Messages.ph("player", target.getName()));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return args.length <= 1 ? onlinePlayerNames(lastArg(args)) : List.of();
            }

            @Override
            public String permission() {
                return Perms.ADMIN_KICK;
            }
        });
    }

    private void banPlayer(CommandSender sender, String name, String reason, Date expires, Messages msg,
                           String feedback, net.kyori.adventure.text.minimessage.tag.resolver.TagResolver... extra) {
        OfflinePlayer target = services.plugin().getServer().getOfflinePlayer(name);
        target.ban(reason, expires, sender.getName());

        long now = System.currentTimeMillis();
        long expiresAt = expires != null ? expires.getTime() : -1L;
        punishmentLog.append(expires != null ? "tempban" : "ban",
                target.getUniqueId().toString(),
                target.getName() != null ? target.getName() : name,
                sender.getName(), reason, now, expiresAt);

        Player online = target.getPlayer();
        if (online != null) {
            online.kick(banKickMessage(reason, expiresAt, now));
        }
        var resolvers = new java.util.ArrayList<net.kyori.adventure.text.minimessage.tag.resolver.TagResolver>();
        resolvers.add(Messages.ph("player", name));
        resolvers.addAll(Arrays.asList(extra));
        msg.sendRaw(sender, feedback, resolvers.toArray(new net.kyori.adventure.text.minimessage.tag.resolver.TagResolver[0]));
    }

    private static Component banKickMessage(String reason, long expiresAt, long now) {
        String line1 = expiresAt < 0
                ? "You are permanently banned"
                : "You are banned for " + DurationParser.format(expiresAt - now);
        return Component.text(line1)
                .append(Component.newline())
                .append(Component.text("Reason: " + reason));
    }

    // ---- /lightning (=smite) ----

    private void registerLightning(Commands commands, Messages msg) {
        commands.register("lightning", "Strike lightning", List.of("smite"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_SMITE)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                Location loc;
                String label;
                if (args.length >= 1 && !args[0].equals("~")) {
                    Player target = services.plugin().getServer().getPlayerExact(args[0]);
                    if (target == null) {
                        msg.error(sender, "Player not online: " + args[0]);
                        return;
                    }
                    loc = target.getLocation();
                    label = target.getName();
                } else if (sender instanceof Player p) {
                    Block block = p.getTargetBlockExact(200);
                    loc = block != null ? block.getLocation() : p.getLocation();
                    label = "your target";
                } else {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                loc.getWorld().strikeLightning(loc);
                msg.sendRaw(sender, "<green>Struck lightning at <white><t></white>.</green>",
                        Messages.ph("t", label));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_SMITE;
            }
        });
    }

    // ---- /burn, /extinguish ----

    private void registerBurn(Commands commands, Messages msg) {
        commands.register("burn", "Set a player on fire", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_BURN)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /burn <player> [seconds]");
                    return;
                }
                Player target = services.plugin().getServer().getPlayerExact(args[0]);
                if (target == null) {
                    msg.error(sender, "Player not online: " + args[0]);
                    return;
                }
                int seconds = args.length > 1 ? parseIntOr(args[1], 5) : 5;
                if (seconds < 0) {
                    seconds = 5;
                }
                target.setFireTicks(seconds * 20);
                msg.sendRaw(sender, "<green>Set <white><player></white> on fire for <white><s></white>s.</green>",
                        Messages.ph("player", target.getName()), Messages.ph("s", String.valueOf(seconds)));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return args.length <= 1 ? onlinePlayerNames(lastArg(args)) : List.of();
            }

            @Override
            public String permission() {
                return Perms.ADMIN_BURN;
            }
        });

        commands.register("extinguish", "Extinguish a player", List.of("ext"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_BURN)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                Player target = resolveTarget(sender, args, 0);
                if (target == null) {
                    msg.error(sender, "Specify a player.");
                    return;
                }
                target.setFireTicks(0);
                msg.sendRaw(sender, "<green>Extinguished <white><player></white>.</green>",
                        Messages.ph("player", target.getName()));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return args.length <= 1 ? onlinePlayerNames(lastArg(args)) : List.of();
            }

            @Override
            public String permission() {
                return Perms.ADMIN_BURN;
            }
        });
    }

    // ---- /heal, /feed ----

    private void registerHealFeed(Commands commands, Messages msg) {
        commands.register("heal", "Fully heal a player", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_HEAL)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                Player target = resolveTarget(sender, args, 0);
                if (target == null) {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                AttributeInstance maxHealth = target.getAttribute(Attribute.MAX_HEALTH);
                target.setHealth(maxHealth != null ? maxHealth.getValue() : 20.0);
                target.setFireTicks(0);
                feedbackSelfOther(sender, target, msg, "healed");
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_HEAL;
            }
        });

        commands.register("feed", "Fully feed a player", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_FEED)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                Player target = resolveTarget(sender, args, 0);
                if (target == null) {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                target.setFoodLevel(20);
                target.setSaturation(20f);
                feedbackSelfOther(sender, target, msg, "fed");
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_FEED;
            }
        });
    }

    private void feedbackSelfOther(CommandSender sender, Player target, Messages msg, String verb) {
        msg.sendRaw(target, "<green>You have been <white><verb></white>.</green>", Messages.ph("verb", verb));
        if (target != sender) {
            msg.sendRaw(sender, "<green><player> has been <white><verb></white>.</green>",
                    Messages.ph("player", target.getName()), Messages.ph("verb", verb));
        }
    }

    // ---- /sethealth ----

    private void registerSetHealth(Commands commands, Messages msg) {
        commands.register("sethealth", "Set a player's health", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_SETHEALTH)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /sethealth <amount> [player]");
                    return;
                }
                double amount;
                try {
                    amount = Double.parseDouble(args[0]);
                } catch (NumberFormatException e) {
                    msg.error(sender, "Invalid amount: " + args[0]);
                    return;
                }
                if (amount < 0) {
                    msg.error(sender, "Health must be 0 or greater.");
                    return;
                }
                Player target = resolveTarget(sender, args, 1);
                if (target == null) {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                AttributeInstance maxHealth = target.getAttribute(Attribute.MAX_HEALTH);
                double max = maxHealth != null ? maxHealth.getValue() : 20.0;
                double clamped = Math.min(amount, max);
                target.setHealth(clamped);
                msg.sendRaw(sender, "<green>Set <white><player></white>'s health to <white><hp></white>.</green>",
                        Messages.ph("player", target.getName()),
                        Messages.ph("hp", String.valueOf(clamped)));
                if (target != sender) {
                    msg.sendRaw(target, "<green>Your health was set to <white><hp></white>.</green>",
                            Messages.ph("hp", String.valueOf(clamped)));
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(List.of("1", "10", "20"), lastArg(args));
                }
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_SETHEALTH;
            }
        });
    }

    // ---- /speed (=flyspeed) ----

    private void registerSpeed(Commands commands, Messages msg) {
        commands.register("speed", "Set movement speed (0-10)", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                speed(source.getSender(), args, false, msg);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(List.of("1", "2", "5", "10"), lastArg(args));
                }
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_SPEED;
            }
        });

        commands.register("flyspeed", "Set fly speed (0-10)", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                speed(source.getSender(), args, true, msg);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(List.of("1", "2", "5", "10"), lastArg(args));
                }
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.ADMIN_SPEED;
            }
        });
    }

    private void speed(CommandSender sender, String[] args, boolean forceFly, Messages msg) {
        if (!sender.hasPermission(Perms.ADMIN_SPEED)) {
            msg.error(sender, "You don't have permission.");
            return;
        }
        if (args.length < 1) {
            msg.error(sender, "Usage: /speed <0-10> [player]");
            return;
        }
        int level = parseIntOr(args[0], -1);
        if (level < 0 || level > 10) {
            msg.error(sender, "Speed must be between 0 and 10.");
            return;
        }
        Player target = resolveTarget(sender, args, 1);
        if (target == null) {
            msg.error(sender, "Specify a player from the console.");
            return;
        }
        boolean fly = forceFly || target.isFlying();
        // Level 0 resets to Minecraft defaults; levels 1..10 map linearly to 0.1..1.0.
        if (level == 0) {
            if (fly) {
                target.setFlySpeed(0.1f);
            } else {
                target.setWalkSpeed(0.2f);
            }
        } else {
            float speed = Math.max(0.1f, level / 10f);
            if (fly) {
                target.setFlySpeed(speed);
            } else {
                target.setWalkSpeed(speed);
            }
        }
        msg.sendRaw(sender, "<green>Set <white><player></white>'s <white><kind></white> speed to <white><lvl></white>.</green>",
                Messages.ph("player", target.getName()),
                Messages.ph("kind", fly ? "fly" : "walk"),
                Messages.ph("lvl", String.valueOf(level)));
    }

    // ---- /enchant, /enchantclear ----

    private void registerEnchant(Commands commands, Messages msg) {
        commands.register("enchant", "Apply any enchantment to held item (no restrictions)", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_ENCHANT)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can enchant items.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /enchant <enchantment> [level]");
                    return;
                }
                ItemStack item = player.getInventory().getItemInMainHand();
                if (item.isEmpty()) {
                    msg.error(sender, "You must hold an item in your main hand.");
                    return;
                }
                Enchantment enchant = parseEnchantment(args[0]);
                if (enchant == null) {
                    msg.error(sender, "Unknown enchantment: " + args[0]);
                    return;
                }
                int level = 1;
                if (args.length > 1) {
                    try {
                        level = Math.max(1, Integer.parseInt(args[1]));
                    } catch (NumberFormatException e) {
                        msg.error(sender, "Invalid level: " + args[1]);
                        return;
                    }
                }
                ItemMeta meta = item.getItemMeta();
                meta.addEnchant(enchant, level, true);
                item.setItemMeta(meta);
                msg.sendRaw(sender, "<green>Applied <white><enchant> <level></white> to held item.</green>",
                        Messages.ph("enchant", enchant.getKey().getKey()),
                        Messages.ph("level", String.valueOf(level)));
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    String prefix = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
                    return Registry.ENCHANTMENT.stream()
                            .map(e -> e.getKey().getKey())
                            .filter(k -> k.startsWith(prefix))
                            .collect(Collectors.toList());
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.ADMIN_ENCHANT;
            }
        });

        commands.register("enchantclear", "Remove all enchantments from held item", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.ADMIN_ENCHANTCLEAR)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can clear enchantments.");
                    return;
                }
                ItemStack item = player.getInventory().getItemInMainHand();
                if (item.isEmpty()) {
                    msg.error(sender, "You must hold an item in your main hand.");
                    return;
                }
                ItemMeta meta = item.getItemMeta();
                for (Enchantment e : meta.getEnchants().keySet()) {
                    meta.removeEnchant(e);
                }
                item.setItemMeta(meta);
                msg.sendRaw(sender, "<green>Cleared all enchantments from held item.</green>");
            }

            @Override
            public String permission() {
                return Perms.ADMIN_ENCHANTCLEAR;
            }
        });
    }

    private static Enchantment parseEnchantment(String input) {
        Enchantment enchant = Registry.ENCHANTMENT.get(NamespacedKey.fromString(input));
        if (enchant != null) {
            return enchant;
        }
        String upper = input.toUpperCase(Locale.ROOT);
        return Registry.ENCHANTMENT.stream()
                .filter(e -> e.getKey().getKey().toUpperCase(Locale.ROOT).equals(upper)
                        || e.getKey().getKey().toUpperCase(Locale.ROOT).replace("_", "").equals(upper))
                .findFirst()
                .orElse(null);
    }

    // ---- helpers ----

    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return services.plugin().getServer().getPlayerExact(args[index]);
        }
        return sender instanceof Player p ? p : null;
    }

    private static Component legacy(String s) {
        return Component.text(s);
    }

    private static String joinFrom(String[] args, int start) {
        return String.join(" ", Arrays.copyOfRange(args, start, args.length));
    }

    private static int parseIntOr(String s, int def) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private List<String> onlinePlayerNames(String prefix) {
        return services.plugin().getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static List<String> filter(List<String> options, String prefix) {
        return options.stream()
                .filter(o -> o.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static String lastArg(String[] args) {
        return args.length == 0 ? "" : args[args.length - 1];
    }
}
