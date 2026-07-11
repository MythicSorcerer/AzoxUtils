package com.azox.utils.module.player;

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
import org.bukkit.Location;
import org.bukkit.Statistic;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.PlayerInventory;
import org.bukkit.potion.PotionEffectType;

/**
 * Player-utility module: /nv, /statistics, /tps, /compass, /rules.
 *
 * <p>Follows the {@code GameModule} reference pattern: implement {@link AzoxModule}, register
 * {@link BasicCommand}s in {@link #registerCommands}, resolve everything through {@link Services}.
 * The night-vision toggle is persisted via {@code services.playerSettings()} and re-applied on join
 * through {@link NightVisionListener}, registered in {@link #onEnable}.
 */
public final class PlayerModule implements AzoxModule {

    static final String NV_KEY = "nightvision";
    static final String FLY_KEY = "fly";

    private Services services;

    @Override
    public String id() {
        return "player";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        services.plugin().getServer().getPluginManager()
                .registerEvents(new NightVisionListener(services), services.plugin());
        services.plugin().getServer().getPluginManager()
                .registerEvents(new FlyListener(services), services.plugin());
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /nv (alias nightvision) — toggle infinite ambient night vision.
        commands.register("nv", "Toggle night vision", List.of("nightvision"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can use this.");
                    return;
                }
                boolean now = !services.playerSettings().getBoolean(player.getUniqueId(), NV_KEY, false);
                services.playerSettings().setBoolean(player.getUniqueId(), NV_KEY, now);
                if (now) {
                    NightVisionListener.apply(player);
                    msg.sendRaw(player, "<green>Night vision <white>enabled</white>.</green>");
                } else {
                    player.removePotionEffect(PotionEffectType.NIGHT_VISION);
                    msg.sendRaw(player, "<yellow>Night vision <white>disabled</white>.</yellow>");
                }
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /statistics (alias stats)
        commands.register("statistics", "Show your vanilla statistics", List.of("stats"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can use this.");
                    return;
                }
                long playTicks = player.getStatistic(Statistic.PLAY_ONE_MINUTE);
                double hours = playTicks / 20.0 / 3600.0;
                long walkedMeters = player.getStatistic(Statistic.WALK_ONE_CM) / 100L;
                List<String> lines = List.of(
                        "<gray>Play time:</gray> <white>" + String.format(Locale.ROOT, "%.1f", hours) + "h</white>",
                        "<gray>Deaths:</gray> <white>" + player.getStatistic(Statistic.DEATHS) + "</white>",
                        "<gray>Mob kills:</gray> <white>" + player.getStatistic(Statistic.MOB_KILLS) + "</white>",
                        "<gray>Player kills:</gray> <white>" + player.getStatistic(Statistic.PLAYER_KILLS) + "</white>",
                        "<gray>Distance walked:</gray> <white>" + walkedMeters + "m</white>",
                        "<gray>Jumps:</gray> <white>" + player.getStatistic(Statistic.JUMP) + "</white>");
                services.ui().notice(player, "player", "<gold>Your Statistics</gold>", lines);
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /tps — server TPS + MSPT, color-coded.
        commands.register("tps", "Show server TPS and MSPT", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                double[] tps = services.plugin().getServer().getTPS();
                double mspt = services.plugin().getServer().getAverageTickTime();
                msg.sendRaw(sender,
                        "<gold>TPS</gold> <gray>(1m/5m/15m):</gray> <t1> <gray>/</gray> <t2> <gray>/</gray> <t3>",
                        Messages.ph("t1", tpsColored(tps.length > 0 ? tps[0] : 20.0)),
                        Messages.ph("t2", tpsColored(tps.length > 1 ? tps[1] : 20.0)),
                        Messages.ph("t3", tpsColored(tps.length > 2 ? tps[2] : 20.0)));
                msg.sendRaw(sender, "<gold>MSPT:</gold> <white><v></white>",
                        Messages.ph("v", String.format(Locale.ROOT, "%.2f", mspt)));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /compass — facing direction + yaw, optional bearing to spawn.
        commands.register("compass", "Show your facing direction", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can use this.");
                    return;
                }
                Location loc = player.getLocation();
                float yaw = loc.getYaw();
                msg.sendRaw(player, "<gold>Facing:</gold> <white><dir></white> <gray>(<yaw>°)</gray>",
                        Messages.ph("dir", cardinal(yaw)),
                        Messages.ph("yaw", String.format(Locale.ROOT, "%.1f", normalizeYaw(yaw))));
                if (args.length > 0 && args[0].equalsIgnoreCase("spawn")) {
                    Location spawn = loc.getWorld().getSpawnLocation();
                    double dx = spawn.getX() - loc.getX();
                    double dz = spawn.getZ() - loc.getZ();
                    double bearing = Math.toDegrees(Math.atan2(-dx, dz));
                    if (bearing < 0) {
                        bearing += 360.0;
                    }
                    double dist = Math.sqrt(dx * dx + dz * dz);
                    msg.sendRaw(player,
                            "<gold>Spawn:</gold> <white><dir></white> <gray>(<b>°, <d> blocks)</gray>",
                            Messages.ph("dir", cardinal((float) bearing)),
                            Messages.ph("b", String.format(Locale.ROOT, "%.1f", bearing)),
                            Messages.ph("d", String.format(Locale.ROOT, "%.1f", dist)));
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1 && "spawn".startsWith(lastArg(args).toLowerCase(Locale.ROOT))) {
                    return List.of("spawn");
                }
                return List.of();
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /rules — read from config.
        commands.register("rules", "Show server rules", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                if (!(source.getSender() instanceof Player player)) {
                    msg.error(source.getSender(), "Only players can use this.");
                    return;
                }
                List<String> rules = services.config().raw().getStringList("rules");
                if (rules.isEmpty()) {
                    msg.sendRaw(player, "<yellow>No rules have been configured.</yellow>");
                    return;
                }
                services.ui().notice(player, "player", "<gold>Rules</gold>", rules);
            }

            @Override
            public String permission() {
                return null;
            }
        });

        // /fly [player] — toggle creative-style flight in survival.
        commands.register("fly", "Toggle flight", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!sender.hasPermission(Perms.PLAYER_FLY)) {
                    msg.error(sender, "You don't have permission.");
                    return;
                }
                Player target = resolveTarget(sender, args, 0);
                if (target == null) {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                if (target != sender && !sender.hasPermission(Perms.PLAYER_FLY_OTHERS)) {
                    msg.error(sender, "You can't toggle others' flight.");
                    return;
                }
                boolean now = !services.playerSettings().getBoolean(target.getUniqueId(), FLY_KEY, false);
                services.playerSettings().setBoolean(target.getUniqueId(), FLY_KEY, now);
                if (now) {
                    target.setAllowFlight(true);
                    target.setFlying(true);
                } else {
                    target.setFlying(false);
                    GameMode gm = target.getGameMode();
                    // Creative/spectator need allowFlight to stay true (vanilla behaviour).
                    if (gm != GameMode.CREATIVE && gm != GameMode.SPECTATOR) {
                        target.setAllowFlight(false);
                    }
                }
                String state = now ? "<white>enabled</white>" : "<white>disabled</white>";
                String color = now ? "green" : "yellow";
                msg.sendRaw(target, "<" + color + ">Flight " + state + ".</" + color + ">");
                if (target != sender) {
                    msg.sendRaw(sender, "<green>Flight " + state
                                    + " for <white><player></white>.</green>",
                            Messages.ph("player", target.getName()));
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return onlinePlayerNames(lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return Perms.PLAYER_FLY;
            }
        });

        // /clear [player] — clear inventory including armor and offhand.
        commands.register("clear", "Clear inventory", List.of("clean", "clearinventory"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                Player target = resolveTarget(sender, args, 0);
                if (target == null) {
                    msg.error(sender, "Specify a player from the console.");
                    return;
                }
                if (target != sender && !sender.hasPermission(Perms.ADMIN_CLEAR)) {
                    msg.error(sender, "You can't clear others' inventories.");
                    return;
                }
                PlayerInventory inv = target.getInventory();
                inv.clear();
                inv.setArmorContents(null);
                inv.setItemInOffHand(null);
                msg.sendRaw(target, "<green>Your inventory was cleared.</green>");
                if (target != sender) {
                    msg.sendRaw(sender, "<green>Cleared <white><player></white>'s inventory.</green>",
                            Messages.ph("player", target.getName()));
                }
            }

            @Override
            public List<String> suggest(CommandSourceStack source, String[] args) {
                if (args.length <= 1) {
                    return onlinePlayerNames(lastArg(args));
                }
                return List.of();
            }

            @Override
            public String permission() {
                return null;
            }
        });
    }

    // ---- helpers ----

    private Player resolveTarget(CommandSender sender, String[] args, int index) {
        if (args.length > index) {
            return services.plugin().getServer().getPlayerExact(args[index]);
        }
        return sender instanceof Player p ? p : null;
    }

    private List<String> onlinePlayerNames(String prefix) {
        return services.plugin().getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static String tpsColored(double tps) {
        double shown = Math.min(tps, 20.0);
        String color = tps >= 18.0 ? "green" : tps >= 15.0 ? "yellow" : "red";
        return "<" + color + ">" + String.format(Locale.ROOT, "%.2f", shown) + "</" + color + ">";
    }

    /** Cardinal (8-point) direction from a Minecraft yaw. */
    static String cardinal(float yaw) {
        double y = normalizeYaw(yaw);
        String[] dirs = {"South", "South-West", "West", "North-West", "North", "North-East", "East", "South-East"};
        int idx = (int) Math.round(y / 45.0) % 8;
        return dirs[idx];
    }

    /** Normalize a yaw to the [0, 360) range. */
    static double normalizeYaw(float yaw) {
        double y = yaw % 360.0;
        if (y < 0) {
            y += 360.0;
        }
        return y;
    }

    private static String lastArg(String[] args) {
        return args.length == 0 ? "" : args[args.length - 1];
    }
}
