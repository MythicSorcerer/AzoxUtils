package com.azox.utils;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.config.ConfigService;
import com.azox.utils.core.cooldown.CooldownService;
import com.azox.utils.core.location.LocationUtil;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.playerdata.PlayerSettings;
import com.azox.utils.core.storage.SqliteStorage;
import com.azox.utils.core.storage.Storage;
import com.azox.utils.core.storage.YamlStorage;
import com.azox.utils.core.teleport.TeleportService;
import com.azox.utils.core.ui.UiService;
import com.azox.utils.module.admin.AdminModule;
import com.azox.utils.module.attributes.AttributesModule;
import com.azox.utils.module.dm.DmModule;
import com.azox.utils.module.game.GameModule;
import com.azox.utils.module.homes.HomesModule;
import com.azox.utils.module.kits.KitsModule;
import com.azox.utils.module.logging.LoggingModule;
import com.azox.utils.module.player.PlayerModule;
import com.azox.utils.module.settings.SettingsModule;
import com.azox.utils.module.teleport.TeleportModule;
import com.azox.utils.module.warps.WarpsModule;
import com.azox.utils.module.workstations.WorkstationsModule;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.util.List;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * AzoxUtils main class. Wires core services and the fixed list of feature modules, then registers
 * every module's commands in the Paper COMMANDS lifecycle event.
 *
 * <p><b>Swarm anti-collision:</b> the module list below is fixed. Module agents implement their own
 * {@code module/<id>} package and never edit this file.
 */
public final class AzoxPlugin extends JavaPlugin {

    private Storage storage;
    private Services services;
    private List<AzoxModule> modules;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        saveResource("messages.yml", false);

        ConfigService config = new ConfigService(getConfig());
        this.storage = "sqlite".equals(config.storageBackend())
                ? new SqliteStorage(getDataFolder(), getLogger())
                : new YamlStorage(getDataFolder(), getLogger());

        Messages messages = new Messages(getDataFolder());
        UiService ui = new UiService(this, config, messages);
        CooldownService cooldowns = new CooldownService();
        TeleportService teleport = new TeleportService(this, messages, config);
        LocationUtil locations = new LocationUtil();
        PlayerSettings playerSettings = new PlayerSettings(storage);

        this.services = new Services(this, config, storage, messages, ui, cooldowns, teleport, locations, playerSettings);

        getServer().getPluginManager().registerEvents(ui, this);
        getServer().getPluginManager().registerEvents(teleport, this);

        this.modules = List.of(
                new WarpsModule(),
                new HomesModule(),
                new TeleportModule(),
                new WorkstationsModule(),
                new AdminModule(),
                new AttributesModule(),
                new PlayerModule(),
                new KitsModule(),
                new GameModule(),
                new DmModule(),
                new SettingsModule(),
                new LoggingModule()
        );

        for (AzoxModule module : modules) {
            try {
                module.onEnable(services);
            } catch (Exception e) {
                getLogger().severe("Failed to enable module '" + module.id() + "': " + e.getMessage());
            }
        }

        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event -> {
            final Commands commands = event.registrar();
            for (AzoxModule module : modules) {
                try {
                    module.registerCommands(commands, services);
                } catch (Exception e) {
                    getLogger().severe("Failed to register commands for module '" + module.id() + "': " + e.getMessage());
                }
            }
        });

        getLogger().info("AzoxUtils enabled with " + modules.size() + " modules (storage=" + config.storageBackend() + ").");
    }

    @Override
    public void onDisable() {
        if (modules != null) {
            for (AzoxModule module : modules) {
                try {
                    module.onDisable();
                } catch (Exception e) {
                    getLogger().warning("Error disabling module '" + module.id() + "': " + e.getMessage());
                }
            }
        }
        if (storage != null) {
            storage.close();
        }
    }

    public Services services() {
        return services;
    }
}
