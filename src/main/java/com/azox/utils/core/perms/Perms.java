package com.azox.utils.core.perms;

/**
 * Central permission node constants. Convention: {@code azox.<module>.<action>}.
 * Modules may define additional dynamic nodes (e.g. {@code azox.homes.<n>}, {@code azox.kit.<name>}).
 */
public final class Perms {

    private Perms() {
    }

    public static final String ROOT = "azox";

    // Warps
    public static final String WARP_USE = "azox.warp.use";
    public static final String WARP_SET = "azox.warp.set";
    public static final String WARP_DEL = "azox.warp.del";
    public static final String WARP_ADMIN = "azox.warp.admin";

    // Homes
    public static final String HOME_USE = "azox.home.use";
    public static final String HOME_PUBLIC = "azox.home.public";
    public static final String HOME_OTHERS = "azox.home.others";
    /** Prefix for tier nodes: azox.homes.<n>. */
    public static final String HOMES_TIER_PREFIX = "azox.homes.";
    public static final String HOMES_UNLIMITED = "azox.homes.unlimited";

    // Teleport
    public static final String TP_RTP = "azox.tp.rtp";
    public static final String TP_ASK = "azox.tp.ask";
    public static final String TP_ACCEPT = "azox.tp.accept";
    public static final String TP_TP = "azox.tp.tp";
    public static final String TP_SETSPAWN = "azox.tp.setspawn";
    public static final String TP_SPAWN = "azox.tp.spawn";

    // Workstations
    public static final String WORKSTATION_PREFIX = "azox.workstation.";

    // Admin
    public static final String ADMIN_VANISH = "azox.admin.vanish";
    public static final String ADMIN_BAN = "azox.admin.ban";
    public static final String ADMIN_KICK = "azox.admin.kick";
    public static final String ADMIN_SMITE = "azox.admin.smite";
    public static final String ADMIN_BURN = "azox.admin.burn";
    public static final String ADMIN_HEAL = "azox.admin.heal";
    public static final String ADMIN_FEED = "azox.admin.feed";
    public static final String ADMIN_SPEED = "azox.admin.speed";
    public static final String ADMIN_SETHEALTH = "azox.admin.sethealth";
    public static final String ADMIN_CLEAR = "azox.admin.clear";
    public static final String ADMIN_ENCHANT = "azox.admin.enchant";
    public static final String ADMIN_ENCHANTCLEAR = "azox.admin.enchantclear";

    // Player utils
    public static final String PLAYER_NIGHTVISION = "azox.player.nightvision";
    public static final String PLAYER_STATS = "azox.player.stats";
    public static final String PLAYER_TPS = "azox.player.tps";
    public static final String PLAYER_COMPASS = "azox.player.compass";
    public static final String PLAYER_RULES = "azox.player.rules";
    public static final String PLAYER_FLY = "azox.player.fly";
    public static final String PLAYER_FLY_OTHERS = "azox.player.fly.others";
    public static final String PLAYER_CLEAR = "azox.player.clear";

    // Direct messages
    public static final String DM_USE = "azox.dm.use";

    // Settings
    public static final String SETTINGS_USE = "azox.settings.use";

    // Kits
    public static final String KIT_USE = "azox.kit.use";
    public static final String KIT_ADMIN = "azox.kit.admin";
    /** Prefix for per-kit nodes: azox.kit.<name>. */
    public static final String KIT_PREFIX = "azox.kit.";

    // Game
    public static final String GAME_GAMEMODE = "azox.game.gamemode";
    public static final String GAME_GAMEMODE_OTHERS = "azox.game.gamemode.others";
    public static final String GAME_WEATHER = "azox.game.weather";
    public static final String GAME_TIME = "azox.game.time";
}
