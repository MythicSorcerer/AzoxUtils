package com.azox.utils.core.ui;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import java.util.function.Consumer;
import org.bukkit.entity.Player;

/**
 * Backend-agnostic description of a selection menu (a "browser"). Modules build a MenuSpec and
 * hand it to {@link UiService#openMenu(Player, MenuSpec)}; the service renders it per the module's
 * configured {@link UiMode}.
 */
public final class MenuSpec {

    private final String moduleId;
    private final String title;
    private final List<MenuButton> buttons = new ArrayList<>();

    /**
     * @param moduleId the owning module id (used to resolve the configured UI mode)
     * @param title    the menu title
     */
    public MenuSpec(String moduleId, String title) {
        this.moduleId = moduleId;
        this.title = title;
    }

    public MenuSpec button(String label, String tooltip, Material icon, Consumer<Player> onClick) {
        buttons.add(new MenuButton(label, tooltip, icon, onClick));
        return this;
    }

    public MenuSpec button(MenuButton button) {
        buttons.add(button);
        return this;
    }

    public String moduleId() {
        return moduleId;
    }

    public String title() {
        return title;
    }

    public List<MenuButton> buttons() {
        return buttons;
    }
}
