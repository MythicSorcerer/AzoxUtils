package com.azox.utils.module.admin;

import com.azox.utils.core.Services;
import org.bukkit.configuration.ConfigurationSection;

/**
 * Append-only punishment history backed by the {@code "punishments"} storage namespace.
 * Each entry is keyed by {@code targetUuid + "-" + createdAt} and records who issued a ban/tempban,
 * against whom, why, and when it expires ({@code -1} for permanent).
 */
public final class PunishmentLog {

    private final Services services;

    public PunishmentLog(Services services) {
        this.services = services;
    }

    /**
     * Records a punishment.
     *
     * @param type       {@code "ban"} or {@code "tempban"}
     * @param targetUuid the banned player's UUID string
     * @param targetName the banned player's name
     * @param by         the issuer's name
     * @param reason     the ban reason
     * @param createdAt  issue time in epoch millis
     * @param expiresAt  expiry time in epoch millis, or {@code -1} for permanent
     */
    public void append(String type, String targetUuid, String targetName, String by,
                       String reason, long createdAt, long expiresAt) {
        var store = services.storage().namespace("punishments");
        String id = targetUuid + "-" + createdAt;
        ConfigurationSection section = store.getOrCreate(id);
        section.set("type", type);
        section.set("targetUuid", targetUuid);
        section.set("targetName", targetName);
        section.set("by", by);
        section.set("reason", reason);
        section.set("createdAt", createdAt);
        section.set("expiresAt", expiresAt);
        store.save(id);
    }
}
