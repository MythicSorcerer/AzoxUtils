package com.azox.utils.module.settings;

import java.util.List;

import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.perms.Perms;
import com.azox.utils.core.ui.MenuSpec;

import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;

/**
 * Per-player preferences menu — /settings (alias /config).
 *
 * <p>Opens an in-game menu of toggles backed by {@link Services#playerSettings()}. Each button shows
 * its current value in the label; clicking toggles/cycles the stored preference and reopens the menu.
 * Settings surfaced here: {@code strict-tpahere} (bool), {@code reply-target} (string cycle
 * received/sent), {@code nightvision} (bool) and {@code fly} (bool). The {@code strict-tpahere} and
 * {@code reply-target} toggles are pure preference writes. The {@code fly} and {@code nightvision}
 * toggles additionally apply their live effect immediately to the clicking player, mirroring the
 * behaviour of the {@code /fly} and {@code /nv} commands (creative/spectator flight guard and the
 * infinite, ambient, particle-free night-vision effect respectively).
 */
public final class SettingsModule implements AzoxModule {

    private static final String MODULE_ID = "settings";

    private Services services;

    @Override
    public String id() {
        return MODULE_ID;
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        // /settings  (alias /config) — open the preferences menu
        commands.register("settings", "Adjust your personal preferences", List.of("config"), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can use this command.");
                    return;
                }
                openMenu(player);
            }

            @Override
            public String permission() {
                return null;
            }
        });
    }

    // ---- menu ----

    private void openMenu(Player player) {
        MenuSpec spec = new MenuSpec(MODULE_ID, "<gold>Settings</gold>");

        boolean strict = services.playerSettings().getBoolean(player.getUniqueId(), "strict-tpahere",
                services.config().getBoolean("teleport.strict-tpahere", false));
        spec.button("<yellow>Strict /tpahere: " + onOff(strict) + "</yellow>",
                "Require you to be the target of /tpahere requests",
                Material.ENDER_EYE, p -> {
                    services.playerSettings().setBoolean(p.getUniqueId(), "strict-tpahere",
                            !services.playerSettings().getBoolean(p.getUniqueId(), "strict-tpahere",
                                    services.config().getBoolean("teleport.strict-tpahere", false)));
                    openMenu(p);
                });

        String reply = services.playerSettings().getString(player.getUniqueId(), "reply-target",
                services.config().getString("dm.default-reply-target", "received"));
        spec.button("<yellow>Reply (/r) target: " + reply + "</yellow>",
                "Whether /r replies to the last player you received from or sent to",
                Material.WRITABLE_BOOK, p -> {
                    String current = services.playerSettings().getString(p.getUniqueId(), "reply-target",
                            services.config().getString("dm.default-reply-target", "received"));
                    String next = "received".equals(current) ? "sent" : "received";
                    services.playerSettings().setString(p.getUniqueId(), "reply-target", next);
                    openMenu(p);
                });

        boolean nightvision = services.playerSettings().getBoolean(player.getUniqueId(), "nightvision", false);
        spec.button("<yellow>Night vision: " + onOff(nightvision) + "</yellow>",
                "Toggle your infinite night-vision effect",
                Material.GOLDEN_CARROT, p -> {
                    boolean now = !services.playerSettings().getBoolean(p.getUniqueId(), "nightvision", false);
                    services.playerSettings().setBoolean(p.getUniqueId(), "nightvision", now);
                    if (now) {
                        // Mirror NightVisionListener#apply: infinite, ambient, particle-free.
                        p.addPotionEffect(new PotionEffect(
                                PotionEffectType.NIGHT_VISION,
                                PotionEffect.INFINITE_DURATION,
                                0,      // amplifier
                                true,   // ambient
                                false)); // particles
                    } else {
                        p.removePotionEffect(PotionEffectType.NIGHT_VISION);
                    }
                    openMenu(p);
                });

        boolean fly = services.playerSettings().getBoolean(player.getUniqueId(), "fly", false);
        spec.button("<yellow>Fly: " + onOff(fly) + "</yellow>",
                "Toggle creative-style flight",
                Material.FEATHER, p -> {
                    boolean now = !services.playerSettings().getBoolean(p.getUniqueId(), "fly", false);
                    services.playerSettings().setBoolean(p.getUniqueId(), "fly", now);
                    // Mirror PlayerModule /fly and FlyListener#apply live behaviour.
                    if (now) {
                        p.setAllowFlight(true);
                        p.setFlying(true);
                    } else {
                        p.setFlying(false);
                        GameMode gm = p.getGameMode();
                        // Creative/spectator need allowFlight to stay true (vanilla behaviour).
                        if (gm != GameMode.CREATIVE && gm != GameMode.SPECTATOR) {
                            p.setAllowFlight(false);
                        }
                    }
                    openMenu(p);
                });

        services.ui().openMenu(player, spec);
    }

    // ---- helpers ----

    private static String onOff(boolean value) {
        return value ? "ON" : "OFF";
    }
}
