package com.azox.utils.core.ui;

import com.azox.utils.core.config.ConfigService;
import com.azox.utils.core.message.Messages;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.event.ClickCallback;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

/**
 * Renders backend-agnostic menus/prompts as Paper dialogs, chest GUIs, or clickable chat, based on
 * the configured {@link UiMode} for each module. This is the single UI entry point for modules.
 */
public final class UiService implements Listener {

    private final Plugin plugin;
    private final ConfigService config;
    private final Messages messages;
    private final Map<UUID, Consumer<String>> chatPrompts = new ConcurrentHashMap<>();
    private static final PlainTextComponentSerializer PLAIN = PlainTextComponentSerializer.plainText();

    public UiService(Plugin plugin, ConfigService config, Messages messages) {
        this.plugin = plugin;
        this.config = config;
        this.messages = messages;
    }

    // ---- Selection menus -------------------------------------------------

    public void openMenu(Player player, MenuSpec spec) {
        switch (config.uiMode(spec.moduleId())) {
            case CHEST -> openChestMenu(player, spec);
            case CHAT -> openChatMenu(player, spec);
            default -> openDialogMenu(player, spec);
        }
    }

    private void openDialogMenu(Player player, MenuSpec spec) {
        List<ActionButton> actions = new ArrayList<>();
        for (MenuButton b : spec.buttons()) {
            actions.add(button(b.label(), b.tooltip(), p -> b.onClick().accept(p), player));
        }
        Dialog dialog = Dialog.create(factory -> {
            var builder = factory.empty();
            builder.base(DialogBase.builder(messages.render(spec.title()))
                    .canCloseWithEscape(true)
                    .build());
            builder.type(DialogType.multiAction(actions, null, 1));
        });
        player.showDialog(dialog);
    }

    private void openChestMenu(Player player, MenuSpec spec) {
        List<MenuButton> buttons = spec.buttons();
        int size = Math.min(54, Math.max(9, ((buttons.size() + 8) / 9) * 9));
        MenuHolder holder = new MenuHolder(buttons);
        Inventory inv = Bukkit.createInventory(holder, size, messages.render(spec.title()));
        holder.inventory = inv;
        for (int i = 0; i < buttons.size() && i < size; i++) {
            MenuButton b = buttons.get(i);
            ItemStack item = new ItemStack(b.icon());
            ItemMeta meta = item.getItemMeta();
            meta.displayName(messages.render(b.label()).decoration(net.kyori.adventure.text.format.TextDecoration.ITALIC, false));
            if (b.tooltip() != null) {
                meta.lore(List.of(messages.render(b.tooltip())));
            }
            item.setItemMeta(meta);
            inv.setItem(i, item);
        }
        player.openInventory(inv);
    }

    private void openChatMenu(Player player, MenuSpec spec) {
        player.sendMessage(messages.prefix().append(messages.render("<gold>" + spec.title() + "</gold>")));
        for (MenuButton b : spec.buttons()) {
            Component line = Component.text("» ")
                    .append(messages.render(b.label()))
                    .clickEvent(ClickEvent.callback(a -> b.onClick().accept(player)));
            if (b.tooltip() != null) {
                line = line.hoverEvent(messages.render(b.tooltip()));
            }
            player.sendMessage(line);
        }
    }

    // ---- Confirmation ----------------------------------------------------

    public void confirm(Player player, String moduleId, String title, String question, Runnable onConfirm) {
        if (config.uiMode(moduleId) == UiMode.DIALOG) {
            ActionButton yes = button("<green>Confirm</green>", null, p -> onConfirm.run(), player);
            ActionButton no = button("<red>Cancel</red>", null, p -> {
            }, player);
            Dialog dialog = Dialog.create(factory -> {
                var builder = factory.empty();
                builder.base(DialogBase.builder(messages.render(title))
                        .body(List.of(DialogBody.plainMessage(messages.render(question))))
                        .build());
                builder.type(DialogType.confirmation(yes, no));
            });
            player.showDialog(dialog);
        } else {
            player.sendMessage(messages.prefix().append(messages.render(question)));
            Component yes = messages.render("<green>[Confirm]</green>").clickEvent(ClickEvent.callback(a -> onConfirm.run()));
            Component no = messages.render(" <red>[Cancel]</red>");
            player.sendMessage(yes.append(no));
        }
    }

    // ---- Notice ----------------------------------------------------------

    public void notice(Player player, String moduleId, String title, List<String> lines) {
        if (config.uiMode(moduleId) == UiMode.DIALOG) {
            List<DialogBody> body = new ArrayList<>();
            for (String line : lines) {
                body.add(DialogBody.plainMessage(messages.render(line)));
            }
            // A notice with no action button renders as an un-dismissable/empty popup, so always
            // attach an explicit close button.
            ActionButton close = button("<green>Close</green>", null, p -> {
            }, player);
            Dialog dialog = Dialog.create(factory -> {
                var builder = factory.empty();
                builder.base(DialogBase.builder(messages.render(title)).body(body).build());
                builder.type(DialogType.notice(close));
            });
            player.showDialog(dialog);
        } else {
            player.sendMessage(messages.render("<gold>" + title + "</gold>"));
            for (String line : lines) {
                player.sendMessage(messages.render(line));
            }
        }
    }

    // ---- Text prompt -----------------------------------------------------

    public void promptText(Player player, String moduleId, String title, String label, String initial, Consumer<String> onSubmit) {
        if (config.uiMode(moduleId) == UiMode.DIALOG) {
            ActionButton submit = ActionButton.builder(messages.render("<green>Submit</green>"))
                    .width(150)
                    .action(DialogAction.customClick((DialogActionCallback) (response, audience) -> {
                        String value = response.getText("value");
                        Bukkit.getScheduler().runTask(plugin, () -> onSubmit.accept(value == null ? "" : value));
                    }, ClickCallback.Options.builder().build()))
                    .build();
            Dialog dialog = Dialog.create(factory -> {
                var builder = factory.empty();
                builder.base(DialogBase.builder(messages.render(title))
                        .inputs(List.of(DialogInput.text("value", messages.render(label)).initial(initial == null ? "" : initial).build()))
                        .build());
                builder.type(DialogType.notice(submit));
            });
            player.showDialog(dialog);
        } else {
            messages.sendRaw(player, label + " <gray>(type in chat, or 'cancel')</gray>");
            chatPrompts.put(player.getUniqueId(), onSubmit);
        }
    }

    // ---- Shared helpers --------------------------------------------------

    private ActionButton button(String label, String tooltip, Consumer<Player> onClick, Player player) {
        ActionButton.Builder b = ActionButton.builder(messages.render(label)).width(150);
        if (tooltip != null) {
            b.tooltip(messages.render(tooltip));
        }
        b.action(DialogAction.customClick((DialogActionCallback) (response, audience) ->
                        Bukkit.getScheduler().runTask(plugin, () -> onClick.accept(player)),
                ClickCallback.Options.builder().build()));
        return b.build();
    }

    // ---- Listeners -------------------------------------------------------

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }
        event.setCancelled(true);
        if (event.getClickedInventory() == null || event.getClickedInventory() != event.getView().getTopInventory()) {
            return;
        }
        int slot = event.getSlot();
        if (slot < 0 || slot >= holder.buttons.size()) {
            return;
        }
        MenuButton button = holder.buttons.get(slot);
        Player player = (Player) event.getWhoClicked();
        player.closeInventory();
        Bukkit.getScheduler().runTask(plugin, () -> button.onClick().accept(player));
    }

    @EventHandler(ignoreCancelled = true)
    public void onChat(io.papermc.paper.event.player.AsyncChatEvent event) {
        if (chatPrompts.containsKey(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
            consumeChat(event.getPlayer(), event.message());
        }
    }

    /** Chat-prompt capture. Consumes the next chat line when awaiting input. */
    public boolean consumeChat(Player player, Component message) {
        Consumer<String> prompt = chatPrompts.remove(player.getUniqueId());
        if (prompt == null) {
            return false;
        }
        String text = PLAIN.serialize(message);
        if (!text.equalsIgnoreCase("cancel")) {
            Bukkit.getScheduler().runTask(plugin, () -> prompt.accept(text));
        } else {
            messages.sendRaw(player, "<red>Cancelled.</red>");
        }
        return true;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        chatPrompts.remove(event.getPlayer().getUniqueId());
    }

    private static final class MenuHolder implements InventoryHolder {
        private final List<MenuButton> buttons;
        private Inventory inventory;

        MenuHolder(List<MenuButton> buttons) {
            this.buttons = buttons;
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
