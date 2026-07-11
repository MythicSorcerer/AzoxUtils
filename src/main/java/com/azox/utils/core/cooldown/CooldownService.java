package com.azox.utils.core.cooldown;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player, per-key cooldown tracking. Keys are free-form, e.g. {@code "rtp"}, {@code "kit.starter"}.
 * Not persisted across restarts (cooldowns reset on restart, which is the usual expectation).
 */
public final class CooldownService {

    private final ConcurrentHashMap<String, Long> expiry = new ConcurrentHashMap<>();

    private static String composite(UUID player, String key) {
        return player + "|" + key;
    }

    /** Milliseconds remaining, or 0 if not on cooldown. */
    public long remaining(UUID player, String key) {
        long until = expiry.getOrDefault(composite(player, key), 0L);
        long now = System.currentTimeMillis();
        return Math.max(0L, until - now);
    }

    public boolean isActive(UUID player, String key) {
        return remaining(player, key) > 0L;
    }

    /** Start a cooldown of the given duration. */
    public void set(UUID player, String key, long durationMillis) {
        if (durationMillis <= 0) {
            return;
        }
        expiry.put(composite(player, key), System.currentTimeMillis() + durationMillis);
    }

    public void clear(UUID player, String key) {
        expiry.remove(composite(player, key));
    }

    /** Human-friendly remaining time, e.g. "1m 5s". */
    public String remainingFormatted(UUID player, String key) {
        long ms = remaining(player, key);
        long totalSeconds = (ms + 999) / 1000;
        long h = totalSeconds / 3600;
        long m = (totalSeconds % 3600) / 60;
        long s = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (h > 0) sb.append(h).append("h ");
        if (m > 0) sb.append(m).append("m ");
        sb.append(s).append("s");
        return sb.toString().trim();
    }
}
