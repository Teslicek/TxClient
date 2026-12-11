package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.IdRemap;
import com.teslicek.txversionspoof.LegacyTables;
import com.teslicek.txversionspoof.LegacyVersion;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import it.unimi.dsi.fastutil.objects.ReferenceLinkedOpenHashSet;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SequencedSet;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.component.TypedDataComponent;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.chicken.ChickenVariant;
import net.minecraft.world.entity.animal.nautilus.ZombieNautilusVariant;
import net.minecraft.world.item.Instrument;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.JukeboxPlayable;
import net.minecraft.world.item.JukeboxSong;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.DamageResistant;
import net.minecraft.world.item.component.DeathProtection;
import net.minecraft.world.item.component.InstrumentComponent;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.component.UseRemainder;
import net.minecraft.world.item.consume_effects.ConsumeEffect;
import net.minecraft.world.item.consume_effects.TeleportRandomlyConsumeEffect;
import net.minecraft.world.item.equipment.EquipmentAssets;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.item.equipment.trim.ArmorTrim;
import net.minecraft.world.item.equipment.trim.TrimMaterial;
import net.minecraft.world.item.equipment.trim.TrimPattern;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.PotDecorations;

public final class LegacyComponents {

    private static final Identifier SWING_ANIMATION = Identifier.withDefaultNamespace("swing_animation");
    private static final Identifier MAP_COLOR       = Identifier.withDefaultNamespace("map_color");
    private static final int        MAX_CONTAINER   = 256;
    private static final int        POT_SIDES       = 4;

    private LegacyComponents() {
    }

    static DataComponentPatch decodePatch(RegistryFriendlyByteBuf input, boolean delimited) {
        int added   = input.readVarInt();
        int removed = input.readVarInt();

        if (added == 0 && removed == 0)
            return DataComponentPatch.EMPTY;

        DataComponentPatch.Builder builder = DataComponentPatch.builder();

        for (int component = 0; component < added; component ++) {
            int                     legacy = input.readVarInt();
            RegistryFriendlyByteBuf value  = delimited ? new RegistryFriendlyByteBuf(input.readSlice(input.readVarInt()), input.registries(), input.ids()) : input;

            readComponent(legacy, value, builder);

            if (delimited && value.isReadable())
                throw new DecoderException(LegacyVersion.NAME + " component " + legacyName(legacy) + " left " + value.readableBytes() + " bytes unread");
        }

        for (int component = 0; component < removed; component ++)
            removeComponent(input.readVarInt(), builder);

        return builder.build();
    }

    private static void readComponent(int legacy, RegistryFriendlyByteBuf input, DataComponentPatch.Builder builder) {
        Identifier name = legacyName(legacy);

        if (name.equals(SWING_ANIMATION)) {
            SwingAnimation animation = SwingAnimation.STREAM_CODEC.decode(input);

            builder.set(DataComponents.ATTACK_ANIMATION, animation);
            builder.set(DataComponents.INTERACT_ANIMATION, animation);
            return;
        }

        if (name.equals(MAP_COLOR)) {
            input.readInt();
            return;
        }

        set(builder, currentType(legacy, name), input);
    }

    private static <T> void set(DataComponentPatch.Builder builder, DataComponentType<T> type, RegistryFriendlyByteBuf input) {
        builder.set(type, codec(type).decode(input));
    }

    private static void removeComponent(int legacy, DataComponentPatch.Builder builder) {
        Identifier name = legacyName(legacy);

        if (name.equals(SWING_ANIMATION)) {
            builder.remove(DataComponents.ATTACK_ANIMATION);
            builder.remove(DataComponents.INTERACT_ANIMATION);
            return;
        }

        if (!name.equals(MAP_COLOR))
            builder.remove(currentType(legacy, name));
    }

    static void encodePatch(RegistryFriendlyByteBuf output, DataComponentPatch patch, boolean delimited) {
        DataComponentPatch.SplitResult split   = patch.split();
        List<TypedDataComponent<?>>    added   = new ArrayList<>();
        List<Integer>                  removed = new ArrayList<>();

        for (TypedDataComponent<?> component : split.added()) {
            if (component.type() == DataComponents.INTERACT_ANIMATION && split.added().has(DataComponents.ATTACK_ANIMATION))
                continue;

            if (legacyId(component.type()) != IdRemap.MISSING)
                added.add(component);
        }

        for (DataComponentType<?> type : split.removed()) {
            if (type == DataComponents.INTERACT_ANIMATION && split.removed().contains(DataComponents.ATTACK_ANIMATION))
                continue;

            int legacy = legacyId(type);

            if (legacy != IdRemap.MISSING)
                removed.add(legacy);
        }

        output.writeVarInt(added.size());
        output.writeVarInt(removed.size());

        for (TypedDataComponent<?> component : added) {
            output.writeVarInt(legacyId(component.type()));

            if (delimited) {
                RegistryFriendlyByteBuf value = new RegistryFriendlyByteBuf(output.alloc().buffer(), output.registries(), output.ids());

                try {
                    write(value, component);
                    output.writeVarInt(value.readableBytes());
                    output.writeBytes(value);
                } finally {
                    value.release();
                }
            } else {
                write(output, component);
            }
        }

        for (int legacy : removed)
            output.writeVarInt(legacy);
    }

    private static <T> void write(RegistryFriendlyByteBuf output, TypedDataComponent<T> component) {
        codec(component.type()).encode(output, component.value());
    }

    @SuppressWarnings("unchecked")
    private static <T> StreamCodec<RegistryFriendlyByteBuf, T> codec(DataComponentType<T> type) {
        StreamCodec<RegistryFriendlyByteBuf, ?> legacy = CODECS.get(type);

        return legacy == null ? type.streamCodec().cast() : (StreamCodec<RegistryFriendlyByteBuf, T>) legacy;
    }

    private static int legacyId(DataComponentType<?> type) {
        if (type == DataComponents.ATTACK_ANIMATION || type == DataComponents.INTERACT_ANIMATION)
            return LegacyTables.get().legacyId(Registries.DATA_COMPONENT_TYPE, SWING_ANIMATION);

        return remap().toLegacyOrMissing(BuiltInRegistries.DATA_COMPONENT_TYPE.getId(type));
    }

    private static DataComponentType<?> currentType(int legacy, Identifier name) {
        int current = remap().toCurrentOrMissing(legacy);

        if (current == IdRemap.MISSING)
            throw new DecoderException(LegacyVersion.NAME + " component " + name + " has no 26.4 equivalent");

        return BuiltInRegistries.DATA_COMPONENT_TYPE.byIdOrThrow(current);
    }

    private static Identifier legacyName(int legacy) {
        return LegacyTables.get().legacyName(Registries.DATA_COMPONENT_TYPE, legacy);
    }

    private static IdRemap remap() {
        return LegacyTables.get().registry(Registries.DATA_COMPONENT_TYPE);
    }

    private static Map<DataComponentType<?>, StreamCodec<RegistryFriendlyByteBuf, ?>> codecs() {
        Map<DataComponentType<?>, StreamCodec<RegistryFriendlyByteBuf, ?>> codecs = new IdentityHashMap<>();

        codecs.put(DataComponents.JUKEBOX_PLAYABLE, eitherHolder(Registries.JUKEBOX_SONG, JukeboxSong.STREAM_CODEC).map(JukeboxPlayable::new, JukeboxPlayable::song));
        codecs.put(DataComponents.INSTRUMENT, eitherHolder(Registries.INSTRUMENT, Instrument.STREAM_CODEC).map(InstrumentComponent::new, InstrumentComponent::instrument));
        codecs.put(DataComponents.PROVIDES_TRIM_MATERIAL, eitherHolder(Registries.TRIM_MATERIAL, TRIM_MATERIAL));
        codecs.put(DataComponents.TRIM, StreamCodec.composite(TRIM_MATERIAL, ArmorTrim::material, TrimPattern.STREAM_CODEC, ArmorTrim::pattern, ArmorTrim::new));
        codecs.put(DataComponents.CHICKEN_VARIANT, eitherHolder(Registries.CHICKEN_VARIANT, ChickenVariant.STREAM_CODEC));
        codecs.put(DataComponents.ZOMBIE_NAUTILUS_VARIANT, eitherHolder(Registries.ZOMBIE_NAUTILUS_VARIANT, ZombieNautilusVariant.STREAM_CODEC));
        codecs.put(DataComponents.DAMAGE_TYPE, eitherHolder(Registries.DAMAGE_TYPE, DamageType.STREAM_CODEC));
        codecs.put(DataComponents.PROVIDES_BANNER_PATTERNS, LegacyTags.tag(Registries.BANNER_PATTERN));
        codecs.put(DataComponents.DAMAGE_RESISTANT, LegacyTags.<DamageType>tag(Registries.DAMAGE_TYPE).map(DamageResistant::new, DamageResistant::types));
        codecs.put(DataComponents.BLOCKS_ATTACKS, BLOCKS_ATTACKS);
        codecs.put(DataComponents.POT_DECORATIONS, POT_DECORATIONS);
        codecs.put(DataComponents.BUNDLE_CONTENTS, LegacyItems.STACK.apply(ByteBufCodecs.list()).map(stacks -> new BundleContents(templates(stacks)), contents -> stacks(contents.items())));
        codecs.put(DataComponents.CHARGED_PROJECTILES, LegacyItems.STACK.apply(ByteBufCodecs.list()).map(stacks -> new ChargedProjectiles(templates(stacks)), projectiles -> stacks(projectiles.items())));
        codecs.put(DataComponents.USE_REMAINDER, LegacyItems.STACK.map(stack -> new UseRemainder(ItemStackTemplate.fromNonEmptyStack(stack)), remainder -> remainder.convertInto().create()));
        codecs.put(DataComponents.CONTAINER, LegacyItems.OPTIONAL_STACK.apply(ByteBufCodecs.list(MAX_CONTAINER)).map(ItemContainerContents::fromItems, contents -> contents.itemCopies().toList()));
        codecs.put(DataComponents.CONSUMABLE, CONSUMABLE);
        codecs.put(DataComponents.EQUIPPABLE, EQUIPPABLE);
        codecs.put(DataComponents.TOOLTIP_DISPLAY, TOOLTIP_DISPLAY);
        codecs.put(DataComponents.DEATH_PROTECTION, CONSUME_EFFECTS.map(DeathProtection::new, DeathProtection::deathEffects));

        return codecs;
    }

    private static final StreamCodec<RegistryFriendlyByteBuf, Holder<TrimMaterial>> TRIM_MATERIAL = StreamCodec.of(
        (output, material) -> output.writeVarInt(output.ids().idHolderMapOrThrow(Registries.TRIM_MATERIAL).getIdOrThrow(material) + 1),
        input -> {
            int id = input.readVarInt();

            if (id == 0)
                throw new DecoderException(LegacyVersion.NAME + " inline trim materials have no 26.4 equivalent");

            return input.ids().idHolderMapOrThrow(Registries.TRIM_MATERIAL).byIdOrThrow(id - 1);
        }
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, ConsumeEffect> CONSUME_EFFECT = StreamCodec.of(
        (output, effect) -> {
            ByteBufCodecs.registry(Registries.CONSUME_EFFECT_TYPE).encode(output, effect.getType());

            if (effect instanceof TeleportRandomlyConsumeEffect teleport)
                output.writeFloat(teleport.diameter());
            else
                encodeEffect(output, effect);
        },
        input -> {
            ConsumeEffect.Type<?> type = ByteBufCodecs.registry(Registries.CONSUME_EFFECT_TYPE).decode(input);

            return type == ConsumeEffect.Type.TELEPORT_RANDOMLY ? new TeleportRandomlyConsumeEffect(input.readFloat(), false) : type.streamCodec().decode(input);
        }
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, List<ConsumeEffect>> CONSUME_EFFECTS = CONSUME_EFFECT.apply(ByteBufCodecs.list());

    private static final StreamCodec<RegistryFriendlyByteBuf, Consumable> CONSUMABLE = StreamCodec.composite(
        ByteBufCodecs.FLOAT,
        Consumable::consumeSeconds,
        ItemUseAnimation.STREAM_CODEC,
        Consumable::animation,
        LegacySounds.OPTIONAL,
        Consumable::sound,
        ByteBufCodecs.BOOL,
        Consumable::hasConsumeParticles,
        CONSUME_EFFECTS,
        Consumable::onConsumeEffects,
        Consumable::new
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, Equippable> EQUIPPABLE = StreamCodec.composite(
        EquipmentSlot.STREAM_CODEC,
        Equippable::slot,
        LegacySounds.OPTIONAL,
        Equippable::equipSound,
        ResourceKey.streamCodec(EquipmentAssets.ROOT_ID).apply(ByteBufCodecs::optional),
        Equippable::assetId,
        Identifier.STREAM_CODEC.apply(ByteBufCodecs::optional),
        Equippable::cameraOverlay,
        ByteBufCodecs.holderSet(Registries.ENTITY_TYPE).apply(ByteBufCodecs::optional),
        Equippable::allowedEntities,
        ByteBufCodecs.BOOL,
        Equippable::dispensable,
        ByteBufCodecs.BOOL,
        Equippable::swappable,
        ByteBufCodecs.BOOL,
        Equippable::damageOnHurt,
        ByteBufCodecs.BOOL,
        Equippable::equipOnInteract,
        ByteBufCodecs.BOOL,
        Equippable::canBeSheared,
        LegacySounds.OPTIONAL,
        Equippable::shearingSound,
        Equippable::new
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, TooltipDisplay> TOOLTIP_DISPLAY = StreamCodec.composite(
        ByteBufCodecs.BOOL,
        TooltipDisplay::hideTooltip,
        DataComponentType.STREAM_CODEC.apply(ByteBufCodecs.collection(ReferenceLinkedOpenHashSet::new)),
        LegacyComponents::hiddenComponents,
        (hideTooltip, hiddenComponents) -> new TooltipDisplay(true, hideTooltip, hiddenComponents)
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, BlocksAttacks> BLOCKS_ATTACKS = StreamCodec.composite(
        ByteBufCodecs.FLOAT,
        BlocksAttacks::blockDelaySeconds,
        ByteBufCodecs.FLOAT,
        BlocksAttacks::disableCooldownScale,
        BlocksAttacks.DamageReduction.STREAM_CODEC.apply(ByteBufCodecs.list()),
        BlocksAttacks::damageReductions,
        BlocksAttacks.ItemDamageFunction.STREAM_CODEC,
        BlocksAttacks::itemDamage,
        LegacyTags.<DamageType>tag(Registries.DAMAGE_TYPE).apply(ByteBufCodecs::optional),
        BlocksAttacks::bypassedBy,
        SoundEvent.STREAM_CODEC.apply(ByteBufCodecs::optional),
        BlocksAttacks::blockSound,
        SoundEvent.STREAM_CODEC.apply(ByteBufCodecs::optional),
        BlocksAttacks::disableSound,
        BlocksAttacks::new
    );

    private static final StreamCodec<RegistryFriendlyByteBuf, PotDecorations> POT_DECORATIONS = Item.STREAM_CODEC.apply(ByteBufCodecs.list(POT_SIDES)).map(
        items -> new PotDecorations(decoration(items, 0), decoration(items, 1), decoration(items, 2), decoration(items, 3)),
        decorations -> List.of(item(decorations.back()), item(decorations.left()), item(decorations.right()), item(decorations.front()))
    );

    private static final Map<DataComponentType<?>, StreamCodec<RegistryFriendlyByteBuf, ?>> CODECS = codecs();

    private static <T> void encodeEffect(RegistryFriendlyByteBuf output, T effect) {
        @SuppressWarnings("unchecked")
        ConsumeEffect.Type<ConsumeEffect> type = (ConsumeEffect.Type<ConsumeEffect>) ((ConsumeEffect) effect).getType();

        type.streamCodec().encode(output, (ConsumeEffect) effect);
    }

    private static SequencedSet<DataComponentType<?>> hiddenComponents(TooltipDisplay display) {
        if (!display.splitLines())
            throw new EncoderException(LegacyVersion.NAME + " tooltips always split lines");

        return display.hiddenComponents();
    }

    private static Optional<ItemStackTemplate> decoration(List<Holder<Item>> items, int side) {
        if (side >= items.size() || items.get(side).value() == Items.BRICK)
            return Optional.empty();

        return Optional.of(new ItemStackTemplate(items.get(side), 1, DataComponentPatch.EMPTY));
    }

    private static Holder<Item> item(Optional<ItemStackTemplate> decoration) {
        return decoration.map(ItemStackTemplate::item).orElse(Items.BRICK.builtInRegistryHolder());
    }

    private static List<ItemStackTemplate> templates(List<ItemStack> stacks) {
        return stacks.stream().map(ItemStackTemplate::fromNonEmptyStack).toList();
    }

    private static List<ItemStack> stacks(List<ItemStackTemplate> templates) {
        return templates.stream().map(ItemStackTemplate::create).toList();
    }

    private static <T> StreamCodec<RegistryFriendlyByteBuf, Holder<T>> eitherHolder(ResourceKey<? extends Registry<T>> registry, StreamCodec<RegistryFriendlyByteBuf, Holder<T>> holder) {
        return StreamCodec.of(
            (output, value) -> {
                output.writeBoolean(true);
                holder.encode(output, value);
            },
            input -> {
                if (input.readBoolean())
                    return holder.decode(input);

                return input.registries().lookupOrThrow(registry).getOrThrow(ResourceKey.create(registry, Identifier.STREAM_CODEC.decode(input)));
            }
        );
    }
}
