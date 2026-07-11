package com.azox.utils.core;

import com.azox.utils.AzoxPlugin;
import com.azox.utils.core.config.ConfigService;
import com.azox.utils.core.cooldown.CooldownService;
import com.azox.utils.core.location.LocationUtil;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.playerdata.PlayerSettings;
import com.azox.utils.core.storage.Storage;
import com.azox.utils.core.teleport.TeleportService;
import com.azox.utils.core.ui.UiService;

/**
 * Immutable holder of shared services passed to every {@link AzoxModule}.
 * This is the single dependency surface a module is allowed to use.
 */
public final class Services {

    private final AzoxPlugin plugin;
    private final ConfigService config;
    private final Storage storage;
    private final Messages messages;
    private final UiService ui;
    private final CooldownService cooldowns;
    private final TeleportService teleport;
    private final LocationUtil locations;
    private final PlayerSettings playerSettings;

    public Services(AzoxPlugin plugin,
                    ConfigService config,
                    Storage storage,
                    Messages messages,
                    UiService ui,
                    CooldownService cooldowns,
                    TeleportService teleport,
                    LocationUtil locations,
                    PlayerSettings playerSettings) {
        this.plugin = plugin;
        this.config = config;
        this.storage = storage;
        this.messages = messages;
        this.ui = ui;
        this.cooldowns = cooldowns;
        this.teleport = teleport;
        this.locations = locations;
        this.playerSettings = playerSettings;
    }

    public AzoxPlugin plugin() {
        return plugin;
    }

    public ConfigService config() {
        return config;
    }

    public Storage storage() {
        return storage;
    }

    public Messages messages() {
        return messages;
    }

    public UiService ui() {
        return ui;
    }

    public CooldownService cooldowns() {
        return cooldowns;
    }

    public TeleportService teleport() {
        return teleport;
    }

    public LocationUtil locations() {
        return locations;
    }

    public PlayerSettings playerSettings() {
        return playerSettings;
    }
}
