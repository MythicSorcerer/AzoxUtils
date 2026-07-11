package com.azox.utils.module.workstations;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;

/**
 * Virtual workstation GUIs. Each command opens the matching vanilla inventory view for the player
 * (no physical block required), or the player's ender chest / a throwaway trash inventory.
 *
 * <p>Commands are player-only and gated by {@code azox.workstation.<name>}.
 */
public final class WorkstationsModule implements AzoxModule {

    private Services services;

    @Override
    public String id() {
        return "workstations";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        services.plugin().getServer().getPluginManager()
                .registerEvents(new TrashListener(), services.plugin());
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // Vanilla workstation views — all open*(null, true).
        register(commands, msg, "craft", List.of("wb"), "craft", "crafting table",
                p -> p.openWorkbench(null, true));
        register(commands, msg, "anvil", List.of(), "anvil", "anvil",
                p -> p.openAnvil(null, true));
        register(commands, msg, "grindstone", List.of(), "grindstone", "grindstone",
                p -> p.openGrindstone(null, true));
        register(commands, msg, "stonecutter", List.of(), "stonecutter", "stonecutter",
                p -> p.openStonecutter(null, true));
        register(commands, msg, "cartography", List.of("carttable"), "cartography", "cartography table",
                p -> p.openCartographyTable(null, true));
        register(commands, msg, "loom", List.of(), "loom", "loom",
                p -> p.openLoom(null, true));
        register(commands, msg, "smithing", List.of(), "smithing", "smithing table",
                p -> p.openSmithingTable(null, true));

        // Ender chest.
        register(commands, msg, "enderchest", List.of("ec"), "enderchest", "ender chest",
                p -> p.openInventory(p.getEnderChest()));

        // Throwaway trash inventory — contents discarded on close by TrashListener.
        register(commands, msg, "trash", List.of(), "trash", "trash",
                p -> {
                    TrashHolder holder = new TrashHolder();
                    Inventory inv = Bukkit.createInventory(holder, 54, Component.text("Trash"));
                    holder.setInventory(inv);
                    p.openInventory(inv);
                });
    }

    /**
     * Registers a player-only workstation command.
     *
     * @param name       command label
     * @param aliases    command aliases
     * @param permSuffix suffix appended to {@link Perms#WORKSTATION_PREFIX}
     * @param label      human-friendly name used in the "Opened ..." feedback
     * @param opener     action opening the inventory view for the player
     */
    private void register(Commands commands, Messages msg, String name, List<String> aliases,
                          String permSuffix, String label, Consumer<Player> opener) {
        String permission = Perms.WORKSTATION_PREFIX + permSuffix;
        commands.register(name, "Open a virtual " + label, aliases, new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "This command can only be used by a player.");
                    return;
                }
                if (!player.hasPermission(permission)) {
                    msg.error(player, "You don't have permission.");
                    return;
                }
                opener.accept(player);
                msg.sendRaw(player, "<green>Opened <white><what></white>.</green>",
                        Messages.ph("what", label));
            }

            @Override
            public String permission() {
                return permission;
            }
        });
    }
}
