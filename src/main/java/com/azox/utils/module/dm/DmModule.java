package com.azox.utils.module.dm;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import net.kyori.adventure.text.Component;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;

/**
 * Direct messaging — {@code /msg} and {@code /r}.
 *
 * <p>{@code /msg <player> <message...>} (aliases {@code tell}, {@code w}, {@code dm}, {@code pm})
 * sends a private message; the sender sees {@code dm.to-format} and the recipient sees
 * {@code dm.from-format}, both rendered via {@link Messages#render} with {@code <target>} and
 * {@code <message>} placeholders. {@code /r <message...>} (alias {@code reply}) replies to the
 * last conversation partner, chosen by the sender's {@code reply-target} preference. Conversation
 * state is kept in-memory and cleared on quit.
 */
public final class DmModule implements AzoxModule {

    private Services services;

    /** Maps a player to whoever last messaged them (for reply-target "received"). */
    private final ConcurrentHashMap<UUID, UUID> lastReceivedFrom = new ConcurrentHashMap<>();

    /** Maps a player to whoever they last messaged (for reply-target "sent"). */
    private final ConcurrentHashMap<UUID, UUID> lastSentTo = new ConcurrentHashMap<>();

    @Override
    public String id() {
        return "dm";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        services.plugin().getServer().getPluginManager()
                .registerEvents(new QuitListener(), services.plugin());
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /msg <player> <message...>  (overrides vanilla msg/tell/w)
        commands.register("msg", "Send a private message", List.of("tell", "w", "dm", "pm"),
                new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (args.length < 2) {
                    msg.error(sender, "Usage: /msg <player> <message>");
                    return;
                }
                Player target = services.plugin().getServer().getPlayerExact(args[0]);
                if (target == null) {
                    msg.error(sender, "Player not found: " + args[0]);
                    return;
                }
                if (sender instanceof Player p && p.getUniqueId().equals(target.getUniqueId())) {
                    msg.error(sender, "You can't message yourself.");
                    return;
                }
                String message = joinFrom(args, 1);
                deliver(sender, target, message);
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

        // /r <message...>  (alias reply)
        commands.register("r", "Reply to your last conversation", List.of("reply"),
                new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player p)) {
                    msg.error(sender, "Only players can reply.");
                    return;
                }
                if (args.length < 1) {
                    msg.error(sender, "Usage: /r <message>");
                    return;
                }
                Player target = replyTarget(p);
                if (target == null || !target.isOnline()) {
                    msg.error(sender, "You have no one to reply to.");
                    return;
                }
                String message = joinFrom(args, 0);
                deliver(sender, target, message);
            }

            @Override
            public String permission() {
                return null;
            }
        });
    }

    // ---- helpers ----

    /** Sends the private message both ways, updating conversation state. */
    private void deliver(CommandSender sender, Player target, String message) {
        Messages msg = services.messages();
        String senderName = sender instanceof Player p ? p.getName() : "Console";

        String toFormat = services.config().getString("dm.to-format",
                "<gray>[You -> <target>]</gray> <white><message></white>");
        String fromFormat = services.config().getString("dm.from-format",
                "<gray>[<target> -> You]</gray> <white><message></white>");

        Component toLine = msg.render(toFormat,
                Messages.ph("target", target.getName()), Messages.ph("message", message));
        Component fromLine = msg.render(fromFormat,
                Messages.ph("target", senderName), Messages.ph("message", message));

        sender.sendMessage(toLine);
        target.sendMessage(fromLine);

        // Update conversation state for both parties.
        if (sender instanceof Player p) {
            UUID from = p.getUniqueId();
            UUID to = target.getUniqueId();
            lastSentTo.put(from, to);
            lastReceivedFrom.put(to, from);
            lastReceivedFrom.putIfAbsent(from, to);
            lastSentTo.put(to, from);
        }
    }

    /** Resolves the reply partner based on the sender's reply-target preference. */
    private Player replyTarget(Player sender) {
        String def = services.config().getString("dm.default-reply-target", "received");
        String pref = services.playerSettings().getString(sender.getUniqueId(), "reply-target", def);
        UUID partner = "sent".equalsIgnoreCase(pref)
                ? lastSentTo.get(sender.getUniqueId())
                : lastReceivedFrom.get(sender.getUniqueId());
        if (partner == null) {
            return null;
        }
        return services.plugin().getServer().getPlayer(partner);
    }

    private static String joinFrom(String[] args, int start) {
        return String.join(" ", java.util.Arrays.copyOfRange(args, start, args.length));
    }

    private List<String> onlinePlayerNames(String prefix) {
        return services.plugin().getServer().getOnlinePlayers().stream()
                .map(Player::getName)
                .filter(n -> n.toLowerCase(Locale.ROOT).startsWith(prefix.toLowerCase(Locale.ROOT)))
                .collect(Collectors.toList());
    }

    private static String lastArg(String[] args) {
        return args.length == 0 ? "" : args[args.length - 1];
    }

    /** Drops conversation state for players who leave. */
    private final class QuitListener implements Listener {
        @EventHandler
        public void onQuit(PlayerQuitEvent event) {
            UUID id = event.getPlayer().getUniqueId();
            lastReceivedFrom.remove(id);
            lastSentTo.remove(id);
            lastReceivedFrom.values().removeIf(id::equals);
            lastSentTo.values().removeIf(id::equals);
        }
    }
}
