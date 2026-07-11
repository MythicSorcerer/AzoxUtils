package com.azox.utils.module.game;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.bukkit.GameMode;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * REFERENCE MODULE — gamemode, weather, and time controls.
 *
 * <p>This is the fully-wired pattern the swarm copies: implement {@link AzoxModule}, register
 * {@link BasicCommand}s (with aliases + tab-complete) inside {@link #registerCommands}, resolve
 * services through the {@link Services} holder, and send plain-chat feedback for simple state
 * changes (per the plan's UI rule). No storage needed here.
 */
public final class GameModule implements AzoxModule {

    private Services services;

    @Override
    public String id() {
        return "game";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /gamemode <mode> [player]  (alias /gm), also accepts c/s/sp/a
        commands.register("gamemode", "Change game mode", List.of("gm"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.GAME_GAMEMODE)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                if (args.length == 0) {
                    msg.error(sender, "Usage: /gamemode <survival|creative|adventure|spectator> [player]");
                    return;
                }
                GameMode mode = parseGameMode(args[0]);
                if (mode == null) {
                    msg.error(sender, "Unknown game mode: " + args[0]);
                    return;
                }
                applyGamemode(sender, mode, args, 1);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(List.of("survival", "creative", "adventure", "spectator"), lastArg(args));
                }
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.GAME_GAMEMODE;
            }
        });

        // Gamemode shortcuts: /gms /gmc /gma /gmsp with optional [player]
        registerGamemodeShortcut(commands, msg, "gms", GameMode.SURVIVAL);
        registerGamemodeShortcut(commands, msg, "gmc", GameMode.CREATIVE);
        registerGamemodeShortcut(commands, msg, "gma", GameMode.ADVENTURE);
        registerGamemodeShortcut(commands, msg, "gmsp", GameMode.SPECTATOR);

        // Weather
        registerWeather(commands, msg, "sun", List.of(), 0);
        registerWeather(commands, msg, "rain", List.of(), 1);
        registerWeather(commands, msg, "storm", List.of("thunder"), 2);

        // Time presets
        registerTimePreset(commands, msg, "morning", List.of("sunrise"), 23000);
        registerTimePreset(commands, msg, "day", List.of(), 1000);
        registerTimePreset(commands, msg, "noon", List.of(), 6000);
        registerTimePreset(commands, msg, "sunset", List.of("dusk"), 12000);
        registerTimePreset(commands, msg, "night", List.of(), 13000);
        registerTimePreset(commands, msg, "midnight", List.of(), 18000);

        // /time <set|add|query> <value>
        commands.register("time", "Set or query world time", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.GAME_TIME)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                World world = worldOf(source);
                if (world == null) {
                    msg.error(sender, "Run this in a world.");
                    return;
                }
                if (args.length == 0) {
                    msg.error(sender, "Usage: /time <set|add|query> [value]");
                    return;
                }
                switch (args[0].toLowerCase(Locale.ROOT)) {
                    case "query" -> msg.sendRaw(sender, "<aqua>Time: <white><t></white></aqua>",
                            Messages.ph("t", String.valueOf(world.getTime())));
                    case "add" -> {
                        long delta = parseLong(args, 1, 0);
                        world.setTime(world.getTime() + delta);
                        msg.sendRaw(sender, "<green>Added <white><t></white> ticks.</green>", Messages.ph("t", String.valueOf(delta)));
                    }
                    case "set" -> {
                        long value = parseTimeValue(args.length > 1 ? args[1] : "0");
                        world.setTime(value);
                        msg.sendRaw(sender, "<green>Set time to <white><t></white>.</green>", Messages.ph("t", String.valueOf(value)));
                    }
                    default -> msg.error(sender, "Usage: /time <set|add|query> [value]");
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return filter(List.of("set", "add", "query"), lastArg(args));
                }
                if (args.length == 2 && args[0].equalsIgnoreCase("set")) {
                    return filter(List.of("day", "noon", "night", "midnight"), lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.GAME_TIME;
            }
        });
    }

    private void registerWeather(Commands commands, Messages msg, String label, List<String> aliases, int type) {
        commands.register(label, "Set weather", aliases, new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.GAME_WEATHER)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                World world = worldOf(source);
                if (world == null) {
                    msg.error(sender, "Run this in a world.");
                    return;
                }
                switch (type) {
                    case 0 -> {
                        world.setStorm(false);
                        world.setThundering(false);
                        msg.sendRaw(sender, "<green>Weather set to <white>clear</white>.</green>");
                    }
                    case 1 -> {
                        world.setStorm(true);
                        world.setThundering(false);
                        msg.sendRaw(sender, "<green>Weather set to <white>rain</white>.</green>");
                    }
                    default -> {
                        world.setStorm(true);
                        world.setThundering(true);
                        msg.sendRaw(sender, "<green>Weather set to <white>thunderstorm</white>.</green>");
                    }
                }
            }

            @Override
            public String permission() {
                return Perms.GAME_WEATHER;
            }
        });
    }

    private void registerTimePreset(Commands commands, Messages msg, String label, List<String> aliases, long ticks) {
        commands.register(label, "Set time to " + label, aliases, new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.GAME_TIME)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                World world = worldOf(source);
                if (world == null) {
                    msg.error(sender, "Run this in a world.");
                    return;
                }
                world.setTime(ticks);
                msg.sendRaw(sender, "<green>Set time to <white><t></white>.</green>", Messages.ph("t", label));
            }

            @Override
            public String permission() {
                return Perms.GAME_TIME;
            }
        });
    }

    // ---- helpers ----

    private void registerGamemodeShortcut(Commands commands, Messages msg, String label, GameMode mode) {
        commands.register(label, "Set game mode to " + pretty(mode.name()), List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.GAME_GAMEMODE)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                applyGamemode(sender, mode, args, 0);
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                return onlinePlayerNames(lastArg(args));
            }

            @Override
            public String permission() {
                return Perms.GAME_GAMEMODE;
            }
        });
    }

    private void applyGamemode(CommandSender sender, GameMode mode, String[] args, int targetArgIndex) {
        Messages msg = services.messages();
        Player target = resolveTarget(sender, args, targetArgIndex);
        if (target == null) {
            msg.error(sender, "Specify a player from the console.");
            return;
        }
        if (target != sender && !sender.hasPermission(Perms.GAME_GAMEMODE_OTHERS)) {
            msg.error(sender, "You can't change others' game mode.");
            return;
        }
        target.setGameMode(mode);
        msg.sendRaw(target, "<green>Your game mode is now <white><mode></white>.</green>",
                Messages.ph("mode", pretty(mode.name())));
        if (target != sender) {
            msg.sendRaw(sender, "<green>Set <white><player></white>'s game mode to <white><mode></white>.</green>",
                    Messages.ph("player", target.getName()), Messages.ph("mode", pretty(mode.name())));
        }
    }

    private static GameMode parseGameMode(String s) {
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "c", "1", "creative" -> GameMode.CREATIVE;
            case "s", "0", "survival" -> GameMode.SURVIVAL;
            case "a", "2", "adventure" -> GameMode.ADVENTURE;
            case "sp", "3", "spectator" -> GameMode.SPECTATOR;
            default -> null;
        };
    }

    private static long parseTimeValue(String s) {
        return switch (s.toLowerCase(Locale.ROOT)) {
            case "day" -> 1000L;
            case "noon" -> 6000L;
            case "night" -> 13000L;
            case "midnight" -> 18000L;
            default -> {
                try {
                    yield Long.parseLong(s);
                } catch (NumberFormatException e) {
                    yield 0L;
                }
            }
        };
    }

    private static long parseLong(String[] args, int idx, long def) {
        if (idx >= args.length) {
            return def;
        }
        try {
            return Long.parseLong(args[idx]);
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static World worldOf(CommandSourceStack source) {
        if (source.getSender() instanceof Player p) {
            return p.getWorld();
        }
        return source.getLocation() != null ? source.getLocation().getWorld() : null;
    }

    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return services.plugin().getServer().getPlayerExact(args[index]);
        }
        return sender instanceof Player p ? p : null;
    }

    private static String pretty(String enumName) {
        return enumName.charAt(0) + enumName.substring(1).toLowerCase(Locale.ROOT);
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
