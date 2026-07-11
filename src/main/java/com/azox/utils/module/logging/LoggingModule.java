package com.azox.utils.module.logging;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import java.io.File;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryCreativeEvent;
import org.bukkit.event.inventory.InventoryType;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;

public final class LoggingModule implements AzoxModule, Listener {

    private Services services;
    private File playerdataRoot;
    private boolean logLogins;
    private boolean logCommands;
    private boolean logCreativeItems;
    private boolean logGamemodes;
    private final Map<UUID, PlayerLogger> loggers = new ConcurrentHashMap<>();

    @Override
    public String id() {
        return "logging";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
        this.playerdataRoot = new File(services.plugin().getDataFolder(), "playerdata");
        this.logLogins = services.config().raw().getBoolean("logging.log-logins", true);
        this.logCommands = services.config().raw().getBoolean("logging.log-commands", true);
        this.logCreativeItems = services.config().raw().getBoolean("logging.log-creative-items", true);
        this.logGamemodes = services.config().raw().getBoolean("logging.log-gamemodes", true);
        services.plugin().getServer().getPluginManager().registerEvents(this, services.plugin());
    }

    @Override
    public void onDisable() {
        loggers.clear();
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        if (!logLogins) return;
        Player player = event.getPlayer();
        Location loc = player.getLocation();
        String ip = player.getAddress() != null
                ? player.getAddress().getAddress().getHostAddress()
                : "unknown";
        logger(player.getUniqueId()).logLogin(ip, loc.getWorld().getName(),
                loc.getX(), loc.getY(), loc.getZ());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!logCommands) return;
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        logger(player.getUniqueId()).logCommand(event.getMessage());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onCreativeItem(InventoryCreativeEvent event) {
        if (!logCreativeItems) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack item = event.getCurrentItem();
        if (item == null || item.isEmpty()) return;

        InventoryView view = event.getView();
        int rawSlot = event.getRawSlot();
        int topSize = view.getTopInventory().getSize();

        // Cursor or top-inventory (creative tab) clicks are always new acquisitions.
        // Bottom-inventory clicks are only logged when the item differs from what was
        // already in that slot (i.e. not a simple rearrangement).
        if (rawSlot >= topSize) {
            int convertedSlot = view.convertSlot(rawSlot);
            ItemStack existing = view.getBottomInventory().getItem(convertedSlot);
            if (existing != null && item.isSimilar(existing) && existing.getAmount() == item.getAmount()) {
                return;
            }
        }

        int slot = event.getSlot();
        boolean dropped = event.getClick() == ClickType.DROP
                || event.getClick() == ClickType.CONTROL_DROP
                || event.getSlotType() == InventoryType.SlotType.OUTSIDE;

        logger(player.getUniqueId()).logCreativeItem(item, slot, dropped);
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onGamemodeChange(PlayerGameModeChangeEvent event) {
        if (!logGamemodes) return;
        if (event.isCancelled()) return;
        Player player = event.getPlayer();
        GameMode oldGm = player.getGameMode();
        GameMode newGm = event.getNewGameMode();
        if (oldGm == newGm) return;
        logger(player.getUniqueId()).logGamemode(oldGm.name().toLowerCase(), newGm.name().toLowerCase());
    }

    private PlayerLogger logger(UUID uuid) {
        return loggers.computeIfAbsent(uuid, u -> new PlayerLogger(playerdataRoot, u));
    }
}
