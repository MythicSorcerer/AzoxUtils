package com.azox.utils.core.message;

import java.io.File;
import java.util.HashMap;
import java.util.Map;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * Loads {@code messages.yml} and renders MiniMessage strings to Adventure {@link Component}s.
 * Placeholders use MiniMessage tag syntax, e.g. {@code <name>}, resolved via {@link #ph}.
 */
public final class Messages {

    private final MiniMessage mm = MiniMessage.miniMessage();
    private final Map<String, String> raw = new HashMap<>();
    private Component prefix = Component.empty();

    public Messages(File pluginDataFolder) {
        reload(pluginDataFolder);
    }

    public void reload(File pluginDataFolder) {
        raw.clear();
        File file = new File(pluginDataFolder, "messages.yml");
        if (file.exists()) {
            YamlConfiguration cfg = YamlConfiguration.loadConfiguration(file);
            for (String key : cfg.getKeys(true)) {
                if (cfg.isString(key)) {
                    raw.put(key, cfg.getString(key));
                }
            }
        }
        prefix = mm.deserialize(raw.getOrDefault("prefix", ""));
    }

    /** Convenience placeholder factory. */
    public static TagResolver ph(String key, String value) {
        return Placeholder.unparsed(key, value);
    }

    /** Renders a raw MiniMessage string (not a key). */
    public Component render(String miniMessage, TagResolver... placeholders) {
        return mm.deserialize(miniMessage, placeholders);
    }

    /** Renders a keyed message from messages.yml, falling back to the key itself if missing. */
    public Component get(String key, TagResolver... placeholders) {
        return mm.deserialize(raw.getOrDefault(key, key), placeholders);
    }

    /** Sends a keyed message with the plugin prefix. */
    public void send(CommandSender to, String key, TagResolver... placeholders) {
        to.sendMessage(prefix.append(get(key, placeholders)));
    }

    /** Sends a raw MiniMessage string with the plugin prefix. */
    public void sendRaw(CommandSender to, String miniMessage, TagResolver... placeholders) {
        to.sendMessage(prefix.append(render(miniMessage, placeholders)));
    }

    /** Sends an error-styled raw string with prefix. */
    public void error(CommandSender to, String miniMessage, TagResolver... placeholders) {
        to.sendMessage(prefix.append(render("<red>" + miniMessage + "</red>", placeholders)));
    }

    public Component prefix() {
        return prefix;
    }
}
