package com.azox.utils.core.ui;

/** How interactive UI is rendered. Configurable per module via {@code ui.<module>} in config.yml. */
public enum UiMode {
    /** Paper Dialog API popups (default). */
    DIALOG,
    /** Chest-style inventory GUIs. */
    CHEST,
    /** Clickable chat components (max compatibility). */
    CHAT;

    public static UiMode fromString(String value) {
        if (value == null) {
            return DIALOG;
        }
        return switch (value.trim().toLowerCase()) {
            case "chest", "gui", "inventory" -> CHEST;
            case "chat", "text" -> CHAT;
            default -> DIALOG;
        };
    }
}
