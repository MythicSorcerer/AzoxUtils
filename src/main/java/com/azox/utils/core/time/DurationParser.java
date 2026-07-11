package com.azox.utils.core.time;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses compact duration strings like {@code "1d2h30m"}, {@code "90s"}, {@code "1w"} into
 * milliseconds. Supported units: w(eeks) d(ays) h(ours) m(inutes) s(econds).
 * Used by cooldown configs and {@code /tempban}.
 */
public final class DurationParser {

    private static final Pattern TOKEN = Pattern.compile("(\\d+)([wdhms])");

    private DurationParser() {
    }

    /** Returns milliseconds, or -1 if the input cannot be parsed. */
    public static long parseMillis(String input) {
        if (input == null || input.isBlank()) {
            return -1;
        }
        String s = input.trim().toLowerCase();
        Matcher m = TOKEN.matcher(s);
        long total = 0;
        int matchedChars = 0;
        while (m.find()) {
            long value = Long.parseLong(m.group(1));
            switch (m.group(2)) {
                case "w" -> total += value * 604_800_000L;
                case "d" -> total += value * 86_400_000L;
                case "h" -> total += value * 3_600_000L;
                case "m" -> total += value * 60_000L;
                case "s" -> total += value * 1_000L;
                default -> {
                    return -1;
                }
            }
            matchedChars += m.group(0).length();
        }
        if (matchedChars != s.length() || total <= 0) {
            return -1;
        }
        return total;
    }

    /** Formats milliseconds as a compact human string, e.g. "1d 2h 30m". */
    public static String format(long millis) {
        long totalSeconds = millis / 1000;
        long w = totalSeconds / 604_800;
        long d = (totalSeconds % 604_800) / 86_400;
        long h = (totalSeconds % 86_400) / 3_600;
        long m = (totalSeconds % 3_600) / 60;
        long s = totalSeconds % 60;
        StringBuilder sb = new StringBuilder();
        if (w > 0) sb.append(w).append("w ");
        if (d > 0) sb.append(d).append("d ");
        if (h > 0) sb.append(h).append("h ");
        if (m > 0) sb.append(m).append("m ");
        if (s > 0 || sb.length() == 0) sb.append(s).append("s");
        return sb.toString().trim();
    }
}
