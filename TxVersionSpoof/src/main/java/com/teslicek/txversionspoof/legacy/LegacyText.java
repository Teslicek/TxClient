package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import io.netty.buffer.Unpooled;
import java.util.List;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

public final class LegacyText {

    private static final String                           ID                 = "id";
    private static final String                           COMPONENTS         = "components";
    private static final String                           REMOVED            = "!";
    private static final String                           POT_DECORATIONS    = "minecraft:pot_decorations";
    private static final String                           SWING_ANIMATION    = "minecraft:swing_animation";
    private static final String                           ATTACK_ANIMATION   = "minecraft:attack_animation";
    private static final String                           INTERACT_ANIMATION = "minecraft:interact_animation";
    private static final String                           MAP_COLOR          = "minecraft:map_color";
    private static final String                           BRICK              = "minecraft:brick";
    private static final String                           EMPTY_SOUND        = "minecraft:intentionally_empty";
    private static final List<String>                     POT_SIDES          = List.of("back", "left", "right", "front");
    private static final Map<String, Map<String, String>> DEFAULT_SOUNDS     = Map.of(
        "minecraft:consumable", Map.of("sound", "minecraft:entity.generic.eat"),
        "minecraft:equippable", Map.of("equip_sound", "minecraft:item.armor.equip_generic", "shearing_sound", "minecraft:item.shears.snip")
    );

    private LegacyText() {
    }

    public static StreamCodec<RegistryFriendlyByteBuf, Component> wrap(StreamCodec<RegistryFriendlyByteBuf, Component> current) {
        return new StreamCodec<>() {
            @Override
            public Component decode(RegistryFriendlyByteBuf input) {
                if (!LegacyRegistryAccess.isLegacy(input))
                    return current.decode(input);

                RegistryFriendlyByteBuf upgraded = new RegistryFriendlyByteBuf(Unpooled.buffer(), input.registries(), input.ids());

                try {
                    ByteBufCodecs.TRUSTED_TAG.encode(upgraded, upgrade(ByteBufCodecs.TRUSTED_TAG.decode(input)));

                    return current.decode(upgraded);
                } finally {
                    upgraded.release();
                }
            }

            @Override
            public void encode(RegistryFriendlyByteBuf output, Component component) {
                current.encode(output, component);
            }
        };
    }

    private static Tag upgrade(Tag tag) {
        if (tag instanceof ListTag list) {
            list.replaceAll(LegacyText::upgrade);
            return list;
        }

        if (!(tag instanceof CompoundTag compound))
            return tag;

        for (String key : List.copyOf(compound.keySet()))
            compound.put(key, upgrade(compound.get(key)));

        if (compound.get(ID) instanceof StringTag && compound.get(COMPONENTS) instanceof CompoundTag components)
            upgradeComponents(components);

        return compound;
    }

    private static void upgradeComponents(CompoundTag components) {
        if (components.get(POT_DECORATIONS) instanceof ListTag sides)
            components.put(POT_DECORATIONS, potDecorations(sides));

        Tag swing = components.get(SWING_ANIMATION);

        if (swing != null) {
            components.remove(SWING_ANIMATION);
            components.put(ATTACK_ANIMATION, swing.copy());
            components.put(INTERACT_ANIMATION, swing.copy());
        }

        Tag swingRemoved = components.get(REMOVED + SWING_ANIMATION);

        if (swingRemoved != null) {
            components.remove(REMOVED + SWING_ANIMATION);
            components.put(REMOVED + ATTACK_ANIMATION, swingRemoved.copy());
            components.put(REMOVED + INTERACT_ANIMATION, swingRemoved.copy());
        }

        components.remove(MAP_COLOR);
        components.remove(REMOVED + MAP_COLOR);

        DEFAULT_SOUNDS.forEach((component, sounds) -> {
            if (components.get(component) instanceof CompoundTag data)
                sounds.forEach((key, sound) -> upgradeSound(data, key, sound));
        });
    }

    private static void upgradeSound(CompoundTag component, String key, String legacyDefault) {
        if (!component.contains(key)) {
            component.putString(key, legacyDefault);
            return;
        }

        if (component.get(key) instanceof StringTag(String sound) && sound.equals(EMPTY_SOUND))
            component.remove(key);
    }

    private static CompoundTag potDecorations(ListTag sides) {
        CompoundTag decorations = new CompoundTag();

        for (int side = 0; side < sides.size() && side < POT_SIDES.size(); side ++) {
            String item = sides.getStringOr(side, BRICK);

            if (!item.equals(BRICK))
                decorations.putString(POT_SIDES.get(side), item);
        }

        return decorations;
    }
}
