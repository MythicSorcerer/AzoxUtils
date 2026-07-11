package com.azox.utils.module.teleport;

import java.util.UUID;
import org.bukkit.Location;
import org.jetbrains.annotations.Nullable;

/**
 * An in-memory teleport request. {@link Type#TO} teleports the requester to the target;
 * {@link Type#HERE} teleports the target to the requester. Never persisted.
 *
 * <p>{@code origin} is the requester's location at request time. It is only used for
 * {@link Type#HERE} requests when "strict tpahere" is enabled, so the moved player lands where
 * the requester <em>was</em> rather than where they currently stand. It may be {@code null}.
 */
public final class TeleportRequest {

    public enum Type {
        /** Requester wants to teleport to the target (/tpa). */
        TO,
        /** Requester wants the target to teleport to them (/tpahere). */
        HERE
    }

    private final UUID requester;
    private final UUID target;
    private final Type type;
    private final long expiresAt;
    private final Location origin;

    public TeleportRequest(UUID requester, UUID target, Type type, long expiresAt, @Nullable Location origin) {
        this.requester = requester;
        this.target = target;
        this.type = type;
        this.expiresAt = expiresAt;
        this.origin = origin;
    }

    public UUID requester() {
        return requester;
    }

    public UUID target() {
        return target;
    }

    public Type type() {
        return type;
    }

    public long expiresAt() {
        return expiresAt;
    }

    /** Requester's location when the request was created, or {@code null} if not captured. */
    @Nullable
    public Location origin() {
        return origin;
    }

    public boolean isExpired(long now) {
        return now >= expiresAt;
    }
}
