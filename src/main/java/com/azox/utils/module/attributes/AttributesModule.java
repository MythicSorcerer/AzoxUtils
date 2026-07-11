package com.azox.utils.module.attributes;

import com.azox.utils.core.AzoxModule;
import com.azox.utils.core.Services;
import com.azox.utils.core.message.Messages;
import com.azox.utils.core.ui.MenuSpec;
import io.papermc.paper.command.brigadier.BasicCommand;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.ActionButton;
import io.papermc.paper.registry.data.dialog.DialogBase;
import io.papermc.paper.registry.data.dialog.action.DialogAction;
import io.papermc.paper.registry.data.dialog.action.DialogActionCallback;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import io.papermc.paper.registry.data.dialog.type.DialogType;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import net.kyori.adventure.text.event.ClickCallback;
import org.bukkit.Bukkit;
import org.bukkit.Keyed;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Registry;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.attribute.AttributeModifier;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

public final class AttributesModule implements AzoxModule {

    private Services services;

    record AttrDef(String key, String displayName, double min, double max, double step, double defaultValue) {}

    private static final List<AttrDef> ATTRIBUTES = List.of(
        new AttrDef("minecraft:attack_damage", "Attack Damage", 0, 2048, 1, 1),
        new AttrDef("minecraft:attack_speed", "Attack Speed", 0, 1024, 0.1, 4),
        new AttrDef("minecraft:attack_knockback", "Attack Knockback", 0, 5, 0.1, 0),
        new AttrDef("minecraft:entity_interaction_range", "Entity Interaction Range", 0, 64, 0.5, 3),
        new AttrDef("minecraft:block_interaction_range", "Block Interaction Range", 0, 64, 0.5, 4.5),
        new AttrDef("minecraft:movement_speed", "Movement Speed", 0, 100, 0.01, 0.1),
        new AttrDef("minecraft:flying_speed", "Flying Speed", 0, 1024, 0.1, 0.4),
        new AttrDef("minecraft:max_health", "Max Health", 1, 1024, 1, 20),
        new AttrDef("minecraft:max_absorption", "Max Absorption", 0, 2048, 1, 0),
        new AttrDef("minecraft:armor", "Armor", 0, 30, 1, 0),
        new AttrDef("minecraft:armor_toughness", "Armor Toughness", 0, 20, 1, 0),
        new AttrDef("minecraft:knockback_resistance", "Knockback Resistance", -2, 1, 0.01, 0),
        new AttrDef("minecraft:explosion_knockback_resistance", "Explosion Knockback Resistance", 0, 1, 0.01, 0),
        new AttrDef("minecraft:luck", "Luck", -1024, 1024, 1, 0),
        new AttrDef("minecraft:jump_strength", "Jump Strength", 0, 32, 0.1, 0.42),
        new AttrDef("minecraft:fall_damage_multiplier", "Fall Damage Multiplier", 0, 100, 0.1, 1),
        new AttrDef("minecraft:gravity", "Gravity", -1, 1, 0.01, 0.08),
        new AttrDef("minecraft:safe_fall_distance", "Safe Fall Distance", 0, 100, 1, 3),
        new AttrDef("minecraft:scale", "Scale", 0.1, 10, 0.1, 1),
        new AttrDef("minecraft:step_height", "Step Height", 0, 10, 0.1, 0.6),
        new AttrDef("minecraft:block_break_speed", "Block Break Speed", 0, 1024, 0.5, 1),
        new AttrDef("minecraft:mining_efficiency", "Mining Efficiency", 0, 1024, 0.5, 1),
        new AttrDef("minecraft:sneaking_speed", "Sneaking Speed", 0, 10, 0.01, 0.3),
        new AttrDef("minecraft:swimming_speed", "Swimming Speed", 0, 10, 0.01, 0.1),
        new AttrDef("minecraft:submerged_mining_speed", "Submerged Mining Speed", 0, 1024, 0.5, 1),
        new AttrDef("minecraft:burning_time", "Burning Time", 0, 1024, 0.1, 1),
        new AttrDef("minecraft:oxygen_bonus", "Oxygen Bonus", 0, 100, 1, 0),
        new AttrDef("minecraft:water_movement_efficiency", "Water Movement Efficiency", 0, 10, 0.01, 0),
        new AttrDef("minecraft:air_drag_modifier", "Air Drag Modifier", 0, 2048, 0.1, 1),
        new AttrDef("minecraft:friction_modifier", "Friction Modifier", 0, 2048, 0.1, 1),
        new AttrDef("minecraft:bounciness", "Bounciness", 0, 1, 0.01, 0),
        new AttrDef("minecraft:camera_distance", "Camera Distance", 0, 32, 0.5, 4),
        new AttrDef("minecraft:sweeping_damage_ratio", "Sweeping Damage Ratio", 0, 1, 0.01, 0),
        new AttrDef("minecraft:name_tag_distance", "Name Tag Distance", 0, 2048, 1, 64),
        new AttrDef("minecraft:below_name_distance", "Nameplate Score Distance", 0, 512, 1, 10),
        new AttrDef("minecraft:follow_range", "Follow Range", 0, 2048, 1, 32),
        new AttrDef("minecraft:tempt_range", "Tempt Range", 0, 2048, 1, 10),
        new AttrDef("minecraft:zombie_reinforcements", "Zombie Reinforcements", 0, 1, 0.01, 0),
        new AttrDef("minecraft:waypoint_receive_range", "Waypoint Receive Range", 0, 2048, 1, 16),
        new AttrDef("minecraft:waypoint_transmit_range", "Waypoint Transmit Range", 0, 2048, 1, 32)
    );

    @Override
    public String id() {
        return "attributes";
    }

    @Override
    public void onEnable(Services services) {
        this.services = services;
    }

    @Override
    public void registerCommands(Commands commands, Services services) {
        Messages msg = services.messages();

        commands.register("attb", "Edit attributes with sliders", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can use this.");
                    return;
                }
                LivingEntity target = resolveEntity(sender, args, 0);
                if (target == null) return;
                openAttributePicker(player, target, target == player ? "your" : name(target));
            }

            @Override
            public String permission() {
                return null;
            }
        });

        commands.register("potion", "Apply potion effects", List.of(), new BasicCommand() {
            @Override
            public void execute(CommandSourceStack source, String[] args) {
                CommandSender sender = source.getSender();
                if (!(sender instanceof Player player)) {
                    msg.error(sender, "Only players can use this.");
                    return;
                }
                LivingEntity target = resolveEntity(sender, args, 0);
                if (target == null) return;
                openPotionPicker(player, target, target == player ? "your" : name(target));
            }

            @Override
            public String permission() {
                return null;
            }
        });
    }

    // ---- target resolution -----------------------------------------------

    private LivingEntity resolveEntity(CommandSender sender, String[] args, int index) {
        Messages msg = services.messages();
        if (args.length <= index) {
            if (sender instanceof Player p) return p;
            msg.error(sender, "Specify a player or entity selector.");
            return null;
        }
        if (args[index].startsWith("@")) {
            List<Entity> entities = Bukkit.selectEntities(sender, args[index]);
            if (entities.isEmpty()) {
                msg.error(sender, "No entities matched: " + args[index]);
                return null;
            }
            if (entities.get(0) instanceof LivingEntity le) return le;
            msg.error(sender, "That entity is not a living entity.");
            return null;
        }
        Player exact = services.plugin().getServer().getPlayerExact(args[index]);
        if (exact != null) return exact;
        List<Entity> entities = Bukkit.selectEntities(sender, args[index]);
        if (!entities.isEmpty() && entities.get(0) instanceof LivingEntity le) return le;
        msg.error(sender, "No player or entity found: " + args[index]);
        return null;
    }

    private static String name(Entity entity) {
        String custom = entity.customName() != null
                ? net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer.plainText().serialize(entity.customName())
                : null;
        return custom != null ? custom : entity.getType().getKey().getKey();
    }

    // ---- Attribute UI ----------------------------------------------------

    private void openAttributePicker(Player admin, LivingEntity target, String targetName) {
        Messages msg = services.messages();
        if (target instanceof Player) {
            MenuSpec spec = new MenuSpec(id(), "<gold>Attributes: " + targetName + "</gold>");
            for (AttrDef attr : ATTRIBUTES) {
                spec.button("<aqua>" + attr.displayName() + "</aqua>",
                        "<gray>Click to adjust</gray>",
                        Material.ENCHANTED_BOOK, p -> openAttributeSlider(admin, target, attr, targetName));
            }
            services.ui().openMenu(admin, spec);
        } else {
            // For non-player entities, always use dialog
            var actions = ATTRIBUTES.stream().map(attr -> ActionButton.builder(
                    msg.render("<aqua>" + attr.displayName() + "</aqua>"))
                    .width(150)
                    .action(DialogAction.customClick((DialogActionCallback) (response, audience) ->
                            openAttributeSlider(admin, target, attr, targetName),
                            ClickCallback.Options.builder().build()))
                    .build()).collect(Collectors.toList());
            Dialog dialog = Dialog.create(factory -> {
                var builder = factory.empty();
                builder.base(DialogBase.builder(
                        msg.render("<gold>Attributes: " + targetName + "</gold>"))
                        .canCloseWithEscape(true)
                        .build());
                builder.type(io.papermc.paper.registry.data.dialog.type.DialogType.multiAction(actions, null, 1));
            });
            admin.showDialog(dialog);
        }
    }

    private void openAttributeSlider(Player admin, LivingEntity target, AttrDef attr, String targetName) {
        String attrKey = attr.key();
        float current = (float) currentAttrValue(target, attr);
        ActionButton apply = ActionButton.builder(
                services.messages().render("<green>Apply</green>"))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (response, audience) ->
                        applyAttribute(admin, target, targetName, attrKey, response.getFloat(attrKey)),
                        ClickCallback.Options.builder().build()))
                .build();
        Dialog dialog = Dialog.create(factory -> {
            var builder = factory.empty();
            builder.base(DialogBase.builder(
                    services.messages().render("<gold>" + targetName + ": " + attr.displayName() + "</gold>"))
                    .inputs(List.of(DialogInput.numberRange(attrKey,
                            services.messages().render(attr.displayName()), (float) attr.min(), (float) attr.max())
                            .step((float) attr.step())
                            .initial(current)
                            .build()))
                    .build());
            builder.type(DialogType.notice(apply));
        });
        admin.showDialog(dialog);
    }

    private void applyAttribute(Player admin, LivingEntity target, String targetName, String attrKey, float value) {
        Bukkit.getScheduler().runTask(services.plugin(), () -> {
            NamespacedKey key = NamespacedKey.fromString(attrKey);
            if (key == null) return;
            Attribute attribute = Registry.ATTRIBUTE.get(key);
            if (attribute == null) return;
            AttributeInstance instance = target.getAttribute(attribute);
            if (instance == null) return;
            UUID modId = UUID.nameUUIDFromBytes(("azox:attr:" + attrKey).getBytes());
            instance.removeModifier(modId);
            instance.addTransientModifier(new AttributeModifier(modId, attrKey, value - instance.getBaseValue(), AttributeModifier.Operation.ADD_NUMBER));
            services.messages().sendRaw(admin, "<green>Set <white><name></white> on <white><target></white> to <white><value></white>.</green>",
                    Messages.ph("name", attrKey), Messages.ph("target", targetName), Messages.ph("value", String.valueOf(value)));
        });
    }

    private static double currentAttrValue(LivingEntity entity, AttrDef attr) {
        NamespacedKey key = NamespacedKey.fromString(attr.key());
        if (key == null) return attr.defaultValue();
        Attribute attribute = Registry.ATTRIBUTE.get(key);
        if (attribute == null) return attr.defaultValue();
        AttributeInstance instance = entity.getAttribute(attribute);
        if (instance == null) return attr.defaultValue();
        return instance.getDefaultValue();
    }

    // ---- Potion UI -------------------------------------------------------

    private void openPotionPicker(Player admin, LivingEntity target, String targetName) {
        Messages msg = services.messages();
        if (target instanceof Player) {
            MenuSpec spec = new MenuSpec(id(), "<gold>Potion Effects: " + targetName + "</gold>");
            for (PotionEffectType type : Registry.EFFECT) {
                String name = type.getKey().getKey();
                spec.button("<aqua>" + name + "</aqua>", "<gray>Click to configure</gray>",
                        Material.POTION, p -> openPotionSlider(admin, target, type, targetName));
            }
            services.ui().openMenu(admin, spec);
        } else {
            var actions = Registry.EFFECT.stream().map(type -> {
                String n = type.getKey().getKey();
                return ActionButton.builder(msg.render("<aqua>" + n + "</aqua>"))
                        .width(150)
                        .action(DialogAction.customClick((DialogActionCallback) (response, audience) ->
                                openPotionSlider(admin, target, type, targetName),
                                ClickCallback.Options.builder().build()))
                        .build();
            }).collect(Collectors.toList());
            Dialog dialog = Dialog.create(factory -> {
                var builder = factory.empty();
                builder.base(DialogBase.builder(
                        msg.render("<gold>Potion Effects: " + targetName + "</gold>"))
                        .canCloseWithEscape(true)
                        .build());
                builder.type(io.papermc.paper.registry.data.dialog.type.DialogType.multiAction(actions, null, 1));
            });
            admin.showDialog(dialog);
        }
    }

    private void openPotionSlider(Player admin, LivingEntity target, PotionEffectType type, String targetName) {
        String effectId = type.getKey().asMinimalString();
        ActionButton apply = ActionButton.builder(
                services.messages().render("<green>Apply</green>"))
                .width(150)
                .action(DialogAction.customClick((DialogActionCallback) (response, audience) -> {
                    float amplifier = response.getFloat(effectId + ".amplifier");
                    float duration = response.getFloat(effectId + ".duration");
                    int amp = Math.max(0, Math.round(amplifier));
                    int dur = Math.max(1, Math.round(duration));
                    Bukkit.getScheduler().runTask(services.plugin(), () -> {
                        target.addPotionEffect(new PotionEffect(type, dur * 20, amp, true, true, true));
                        services.messages().sendRaw(admin, "<green>Applied <white><effect> <level></white> on <white><target></white> for <white><dur>s</white>.</green>",
                                Messages.ph("effect", effectId),
                                Messages.ph("level", String.valueOf(amp + 1)),
                                Messages.ph("dur", String.valueOf(dur)),
                                Messages.ph("target", targetName));
                    });
                }, ClickCallback.Options.builder().build()))
                .build();
        Dialog dialog = Dialog.create(factory -> {
            var builder = factory.empty();
            builder.base(DialogBase.builder(
                    services.messages().render("<gold>" + targetName + ": " + effectId + "</gold>"))
                    .inputs(List.of(
                            DialogInput.numberRange(effectId + ".amplifier",
                                    services.messages().render("Amplifier"), 0f, 255f)
                                    .step(1f).initial(0f).build(),
                            DialogInput.numberRange(effectId + ".duration",
                                    services.messages().render("Duration (seconds)"), 1f, 6000f)
                                    .step(1f).initial(30f).build()
                    ))
                    .build());
            builder.type(DialogType.notice(apply));
        });
        admin.showDialog(dialog);
    }
}
