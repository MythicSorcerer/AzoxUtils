package com.azox.utils.core;

import io.papermc.paper.command.brigadier.Commands;

/**
 * A self-contained feature module. Every command category is one module.
 *
 * <p>Lifecycle: {@link #onEnable(Services)} is called once when the plugin enables (after core
 * services are ready), {@link #registerCommands(Commands, Services)} is called inside the Paper
 * {@code COMMANDS} lifecycle event, and {@link #onDisable()} on plugin shutdown.
 *
 * <p><b>Swarm contract:</b> a module implementation must only touch files inside its own
 * {@code com.azox.utils.module.<id>} package. It consumes all shared behaviour through the
 * {@link Services} holder and never edits {@code AzoxPlugin}, {@code pom.xml}, or {@code core/}.
 */
public interface AzoxModule {

    /** Stable identifier, e.g. {@code "homes"}. Used for config sections and the ui-mode lookup. */
    String id();

    /** Called once on enable. Register listeners, load data, etc. */
    default void onEnable(Services services) {
    }

    /** Register this module's Brigadier commands. Called inside the COMMANDS lifecycle event. */
    default void registerCommands(Commands commands, Services services) {
    }

    /** Called on plugin disable. Flush data, cancel tasks. */
    default void onDisable() {
    }
}
