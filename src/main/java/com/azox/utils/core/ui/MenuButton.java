package com.azox.utils.core.ui;

import java.util.function.Consumer;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.Nullable;

/**
 * One selectable entry in a {@link MenuSpec}. Rendered as a dialog button, a chest item, or a
 * clickable chat line depending on the active {@link UiMode}.
 */
public final class MenuButton {

    private final String label;
    private final @Nullable String tooltip;
    private final Material icon;
    private final Consumer<Player> onClick;

    public MenuButton(String label, @Nullable String tooltip, Material icon, Consumer<Player> onClick) {
        this.label = label;
        this.tooltip = tooltip;
        this.icon = icon == null ? Material.PAPER : icon;
        this.onClick = onClick;
    }

    public String label() {
        return label;
    }

    public @Nullable String tooltip() {
        return tooltip;
    }

    public Material icon() {
        return icon;
    }

    public Consumer<Player> onClick() {
        return onClick;
    }
}
