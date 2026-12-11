package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.LegacyTables;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NumericTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;

final class LegacyRegistryData {

    private static final String                                            EMPTY_SOUND        = "minecraft:intentionally_empty";
    private static final List<String>                                      DROPPED_ATTRIBUTES = List.of("visual/ambient_light_color", "visual/block_light_tint", "visual/night_vision_color", "visual/has_sky_occluder");
    private static final List<String>                                      WOLF_SOUNDS        = List.of("ambient_sound", "death_sound", "growl_sound", "hurt_sound", "pant_sound", "whine_sound");
    private static final Map<String, String>                               PROVIDER_TYPES     = Map.of(
        "simple_state_provider", "simple",
        "weighted_state_provider", "weighted",
        "noise_threshold_provider", "noise_threshold",
        "noise_provider", "noise",
        "dual_noise_provider", "dual_noise",
        "rotated_block_provider", "rotated",
        "randomized_int_state_provider", "randomized_int",
        "rule_based_state_provider", "rule_based"
    );
    private static final Map<String, String>                               TYPE_SPECIFIC      = Map.of(
        "lightning", "type_specific/lightning",
        "fishing_hook", "type_specific/fishing_hook",
        "player", "type_specific/player",
        "slime", "type_specific/cube_mob",
        "raider", "type_specific/raider",
        "sheep", "type_specific/sheep"
    );
    private static final Map<ResourceKey<? extends Registry<?>>, Upgrader> UPGRADERS          = Map.of(
        Registries.CAT_VARIANT, (id, tag, vanilla) -> {
            tag.putString("asset_id", string(tag, "asset_id").replace("cat/", "cat/cat_"));
            addBabyAsset(tag);
        },
        Registries.CHICKEN_VARIANT, (id, tag, vanilla) -> swapAffixWithBaby(tag, "chicken"),
        Registries.COW_VARIANT, (id, tag, vanilla) -> swapAffixWithBaby(tag, "cow"),
        Registries.PIG_VARIANT, (id, tag, vanilla) -> swapAffixWithBaby(tag, "pig"),
        Registries.FROG_VARIANT, (id, tag, vanilla) -> swapAffix(tag, "frog"),
        Registries.WOLF_VARIANT, (id, tag, vanilla) -> upgradeWolfVariant(tag),
        Registries.WOLF_SOUND_VARIANT, LegacyRegistryData::upgradeWolfSounds,
        Registries.TRIM_MATERIAL, (id, tag, vanilla) -> upgradeTrimMaterial(tag),
        Registries.DIMENSION_TYPE, LegacyRegistryData::upgradeDimensionType,
        Registries.TIMELINE, LegacyRegistryData::upgradeTimeline
    );

    private LegacyRegistryData() {
    }

    static RegistrySynchronization.PackedRegistryEntry upgrade(ResourceKey<? extends Registry<?>> registry, RegistrySynchronization.PackedRegistryEntry entry, Set<Identifier> damageTags) {
        if (entry.data().isEmpty())
            return entry;

        if (!(entry.data().get() instanceof CompoundTag data))
            throw new IllegalStateException("Registry " + registry.identifier() + " entry " + entry.id() + " is not a compound: " + entry.data().get());

        CompoundTag           tag      = data.copy();
        Optional<CompoundTag> vanilla  = VanillaData.element(registry, entry.id());
        Upgrader              upgrader = UPGRADERS.get(registry);

        if (registry == Registries.ENCHANTMENT)
            upgradeEnchantment(tag, damageTags);
        else if (registry == Registries.BIOME)
            upgradeAttributes(tag, vanilla);

        if (upgrader != null)
            upgrader.upgrade(entry.id(), tag, vanilla);

        vanilla.ifPresent(element -> restoreSounds(tag, element));
        return new RegistrySynchronization.PackedRegistryEntry(entry.id(), Optional.of(tag));
    }

    private static Tag restoreSounds(Tag server, Tag vanilla) {
        if (vanilla instanceof StringTag(String sound) && isNewSound(sound) && isSubstitutedSound(server))
            return vanilla.copy();

        if (server instanceof CompoundTag serverCompound && vanilla instanceof CompoundTag vanillaCompound) {
            for (String key : serverCompound.keySet()) {
                if (vanillaCompound.contains(key))
                    serverCompound.put(key, restoreSounds(required(serverCompound, key), required(vanillaCompound, key)));
            }
        } else if (server instanceof ListTag serverList && vanilla instanceof ListTag vanillaList && serverList.size() == vanillaList.size()) {
            for (int index = 0; index < serverList.size(); index ++)
                serverList.set(index, restoreSounds(serverList.get(index), vanillaList.get(index)));
        }

        return server;
    }

    private static boolean isNewSound(String sound) {
        Identifier id = Identifier.tryParse(sound);

        return id != null && BuiltInRegistries.SOUND_EVENT.containsKey(id) && !LegacyTables.get().hasLegacyName(Registries.SOUND_EVENT, id);
    }

    private static boolean isSubstitutedSound(Tag server) {
        if (server instanceof CompoundTag custom)
            return custom.size() == 1 && custom.getString("sound_id").filter(EMPTY_SOUND::equals).isPresent();

        if (!(server instanceof StringTag(String sound)))
            return false;

        Identifier id = Identifier.tryParse(sound);

        return id != null && LegacyTables.get().hasLegacyName(Registries.SOUND_EVENT, id);
    }

    private static void swapAffixWithBaby(CompoundTag tag, String entity) {
        swapAffix(tag, entity);
        addBabyAsset(tag);
    }

    private static void swapAffix(CompoundTag tag, String entity) {
        String asset  = string(tag, "asset_id");
        String suffix = "_" + entity;

        if (asset.endsWith(suffix))
            tag.putString("asset_id", asset.substring(0, asset.length() - suffix.length()).replace(entity + "/", entity + "/" + entity + "_"));
    }

    private static void addBabyAsset(CompoundTag tag) {
        if (!tag.contains("baby_asset_id"))
            tag.putString("baby_asset_id", string(tag, "asset_id") + "_baby");
    }

    private static void upgradeWolfVariant(CompoundTag tag) {
        if (tag.contains("baby_assets"))
            return;

        CompoundTag assets = compound(tag, "assets");
        CompoundTag baby   = new CompoundTag();

        for (String key : assets.keySet())
            baby.putString(key, string(assets, key) + "_baby");

        tag.put("baby_assets", baby);
    }

    private static void upgradeWolfSounds(Identifier id, CompoundTag tag, Optional<CompoundTag> vanilla) {
        CompoundTag adult = tag.contains("adult_sounds") ? compound(tag, "adult_sounds") : legacyWolfSounds(tag);
        CompoundTag baby  = vanilla.map(element -> compound(element, "baby_sounds")).orElseGet(adult::copy);

        WOLF_SOUNDS.forEach(tag::remove);
        tag.put("adult_sounds", adult);

        if (!tag.contains("baby_sounds"))
            tag.put("baby_sounds", baby);
    }

    private static CompoundTag legacyWolfSounds(CompoundTag tag) {
        CompoundTag sounds = new CompoundTag();

        for (String key : WOLF_SOUNDS)
            sounds.put(key, required(tag, key));

        sounds.putString("step_sound", "minecraft:entity.wolf.step");
        return sounds;
    }

    private static void upgradeTrimMaterial(CompoundTag tag) {
        tag.remove("override_armor_assets");

        if (tag.contains("palette_id"))
            return;

        tag.putString("palette_id", Identifier.withDefaultNamespace("trim/" + string(tag, "asset_name")).toString());
        tag.remove("asset_name");
    }

    private static void upgradeDimensionType(Identifier id, CompoundTag tag, Optional<CompoundTag> vanilla) {
        if (!tag.contains("has_ender_dragon_fight"))
            tag.putBoolean("has_ender_dragon_fight", vanilla.map(element -> element.getBooleanOr("has_ender_dragon_fight", false)).orElse(false));

        if (!tag.contains("default_clock"))
            vanilla.flatMap(element -> element.getString("default_clock")).ifPresent(clock -> tag.putString("default_clock", clock));

        if (!tag.contains("attributes"))
            tag.put("attributes", new CompoundTag());

        upgradeAttributes(tag, vanilla);

        if (vanilla.isPresent())
            return;

        CompoundTag attributes = compound(tag, "attributes");

        if (attribute(attributes, "visual/has_sky_occluder").isEmpty())
            attributes.putBoolean("minecraft:visual/has_sky_occluder", tag.getStringOr("skybox", "overworld").equals("overworld"));

        if (attribute(attributes, "visual/ambient_light_color").isPresent())
            return;

        int light = Math.clamp(Math.round(10 + tag.getFloatOr("ambient_light", 0.0F) * 245), 10, 255);

        attributes.putInt("minecraft:visual/ambient_light_color", 0xFF000000 | light << 16 | light << 8 | light);
    }

    private static void upgradeTimeline(Identifier id, CompoundTag tag, Optional<CompoundTag> vanilla) {
        if (!tag.contains("clock"))
            tag.putString("clock", vanilla.flatMap(element -> element.getString("clock")).orElse("minecraft:overworld"));

        if (!tag.contains("time_markers"))
            vanilla.flatMap(element -> element.getCompound("time_markers")).ifPresent(markers -> tag.put("time_markers", markers));

        if (!tag.contains("tracks"))
            tag.put("tracks", new CompoundTag());

        CompoundTag tracks = compound(tag, "tracks");

        for (String name : DROPPED_ATTRIBUTES) {
            if (attribute(tracks, name).isEmpty())
                vanilla.flatMap(element -> element.getCompound("tracks")).flatMap(vanillaTracks -> attribute(vanillaTracks, name)).ifPresent(track -> tracks.put("minecraft:" + name, track));
        }

        attribute(tracks, "visual/ambient_particles").map(track -> list((CompoundTag) track, "keyframes")).ifPresent(keyframes -> keyframes.forEach(keyframe -> upgradeAmbientParticles(required((CompoundTag) keyframe, "value"))));
    }

    private static void upgradeAttributes(CompoundTag tag, Optional<CompoundTag> vanilla) {
        if (!tag.contains("attributes")) {
            if (vanilla.flatMap(element -> element.getCompound("attributes")).isEmpty())
                return;

            tag.put("attributes", new CompoundTag());
        }

        CompoundTag attributes = compound(tag, "attributes");

        for (String name : DROPPED_ATTRIBUTES) {
            if (attribute(attributes, name).isEmpty())
                vanilla.flatMap(element -> element.getCompound("attributes")).flatMap(vanillaAttributes -> attribute(vanillaAttributes, name)).ifPresent(value -> attributes.put("minecraft:" + name, value));
        }

        attribute(attributes, "visual/ambient_particles").ifPresent(value -> upgradeAmbientParticles(value instanceof CompoundTag modifier && modifier.contains("argument") ? required(modifier, "argument") : value));
        attribute(attributes, "visual/default_dripstone_particle").ifPresent(value -> upgradeParticle((CompoundTag) (value instanceof CompoundTag modifier && modifier.contains("argument") ? required(modifier, "argument") : value)));
    }

    private static void upgradeAmbientParticles(Tag particles) {
        if (!(particles instanceof ListTag list))
            throw new IllegalStateException("Ambient particles are not a list: " + particles);

        list.forEach(entry -> upgradeParticle(compound((CompoundTag) entry, "particle")));
    }

    private static void upgradeParticle(CompoundTag particle) {
        if (particle.get("block_state") instanceof CompoundTag state)
            upgradeBlockState(state);
    }

    private static void upgradeEnchantment(CompoundTag tag, Set<Identifier> damageTags) {
        if (!tag.contains("effects"))
            return;

        compound(tag, "effects").forEach((component, value) -> {
            if (value instanceof ListTag list)
                list.forEach(entry -> upgradeConditionalEffect(entry, damageTags));
            else
                upgradeConditionalEffect(value, damageTags);
        });
    }

    private static void upgradeConditionalEffect(Tag value, Set<Identifier> damageTags) {
        if (!(value instanceof CompoundTag effect))
            return;

        if (effect.get("effect") instanceof CompoundTag inner)
            upgradeEffect(inner);

        if (effect.get("requirements") instanceof CompoundTag requirements)
            upgradeCondition(requirements, damageTags);
    }

    private static void upgradeEffect(CompoundTag effect) {
        String type = effect.getString("type").map(LegacyRegistryData::path).orElse("");

        switch (type) {
            case "all_of" -> list(effect, "effects").forEach(inner -> upgradeEffect((CompoundTag) inner));
            case "replace_disk", "replace_block" -> upgradeBlockStateProvider(compound(effect, "block_state"));
            case "spawn_particles" -> upgradeParticle(compound(effect, "particle"));
            case "explode" -> {
                upgradeParticle(compound(effect, "small_particle"));
                upgradeParticle(compound(effect, "large_particle"));
            }
            default -> {
            }
        }
    }

    private static void upgradeBlockStateProvider(CompoundTag provider) {
        if (!provider.contains("type")) {
            upgradeBlockState(provider);
            return;
        }

        String type    = path(string(provider, "type"));
        String renamed = PROVIDER_TYPES.get(type);

        if (renamed == null)
            throw new IllegalStateException("Unknown block state provider type " + type);

        provider.putString("type", "minecraft:" + renamed);

        switch (renamed) {
            case "simple" -> upgradeBlockState(compound(provider, "state"));
            case "rotated" -> upgradeBlockStateProvider(compound(provider, "state"));
            case "weighted" -> list(provider, "entries").forEach(entry -> upgradeBlockState(compound((CompoundTag) entry, "data")));
            case "noise_threshold" -> {
                upgradeBlockState(compound(provider, "default_state"));
                list(provider, "low_states").forEach(state -> upgradeBlockState((CompoundTag) state));
                list(provider, "high_states").forEach(state -> upgradeBlockState((CompoundTag) state));
            }
            case "noise", "dual_noise" -> list(provider, "states").forEach(state -> upgradeBlockState((CompoundTag) state));
            case "randomized_int" -> upgradeBlockStateProvider(compound(provider, "source"));
            case "rule_based" -> {
                if (provider.get("fallback") instanceof CompoundTag fallback)
                    upgradeBlockStateProvider(fallback);

                list(provider, "rules").forEach(rule -> upgradeBlockStateProvider(compound((CompoundTag) rule, "then")));
            }
            default -> throw new IllegalStateException("Unhandled block state provider type " + renamed);
        }
    }

    private static void upgradeBlockState(CompoundTag state) {
        if (!state.contains("Name"))
            return;

        state.put("id", state.remove("Name"));

        if (state.contains("Properties"))
            state.put("properties", state.remove("Properties"));
    }

    private static void upgradeCondition(CompoundTag term, Set<Identifier> damageTags) {
        String condition = path(string(term, "condition"));

        switch (condition) {
            case "inverted" -> upgradeCondition(compound(term, "term"), damageTags);
            case "all_of", "any_of" -> list(term, "terms").forEach(inner -> upgradeCondition((CompoundTag) inner, damageTags));
            case "entity_properties" -> {
                if (term.get("predicate") instanceof CompoundTag predicate)
                    upgradeEntityPredicate(predicate);
            }
            case "damage_source_properties" -> {
                if (term.get("predicate") instanceof CompoundTag predicate)
                    upgradeDamageSourcePredicate(predicate, damageTags);
            }
            case "time_check" -> {
                if (!term.contains("clock"))
                    term.putString("clock", "minecraft:overworld");

                convert(term, "value", "value", LegacyRegistryData::upgradeIntRange);
            }
            case "value_check" -> {
                condition = "int_value_check";
                convert(term, "value", "value", LegacyRegistryData::toIntProvider);
                convert(term, "range", "test", LegacyRegistryData::upgradeIntRange);
            }
            case "random_chance" -> convert(term, "chance", "chance", LegacyRegistryData::toFloatProvider);
            case "block_state_property" -> {
                condition = "match_block";
                convert(term, "block", "blocks", UnaryOperator.identity());
                convert(term, "properties", "state", UnaryOperator.identity());
            }
            default -> {
            }
        }

        term.remove("condition");
        term.putString("type", "minecraft:" + condition);
    }

    private static void upgradeDamageSourcePredicate(CompoundTag predicate, Set<Identifier> damageTags) {
        if (predicate.get("source_entity") instanceof CompoundTag source)
            upgradeEntityPredicate(source);

        if (predicate.get("direct_entity") instanceof CompoundTag direct)
            upgradeEntityPredicate(direct);

        if (!predicate.contains("tags"))
            return;

        for (Tag entry : list(predicate, "tags")) {
            CompoundTag tag  = (CompoundTag) entry;
            String      id   = string(tag, "id");
            String      name = id.startsWith("#") ? id.substring(1) : id;

            tag.putString("id", "#" + name);
            damageTags.add(Identifier.parse(name));
        }
    }

    private static void upgradeEntityPredicate(CompoundTag predicate) {
        if (predicate.get("type_specific") instanceof CompoundTag typeSpecific) {
            predicate.remove("type_specific");

            String type = path(string(typeSpecific, "type"));
            String key  = TYPE_SPECIFIC.get(type);

            if (key == null)
                throw new IllegalStateException("Unknown entity sub predicate type " + type);

            typeSpecific.remove("type");
            predicate.put(key, typeSpecific);
        }

        if (predicate.contains("type"))
            predicate.put("entity_type", predicate.remove("type"));

        for (String nested : List.of("vehicle", "passenger", "targeted_entity")) {
            if (predicate.get(nested) instanceof CompoundTag inner)
                upgradeEntityPredicate(inner);
        }
    }

    private static Tag upgradeIntRange(Tag range) {
        if (range instanceof CompoundTag bounds) {
            convert(bounds, "min", "min", LegacyRegistryData::toIntProvider);
            convert(bounds, "max", "max", LegacyRegistryData::toIntProvider);
        }

        return range;
    }

    private static Tag toIntProvider(Tag tag) {
        if (tag instanceof NumericTag number)
            return IntTag.valueOf(Math.round(number.floatValue()));

        if (tag instanceof CompoundTag provider) {
            String type = provider.getString("type").map(LegacyRegistryData::path).orElse("");

            if (type.equals("binomial")) {
                convert(provider, "n", "n", LegacyRegistryData::toIntProvider);
                convert(provider, "p", "p", LegacyRegistryData::toFloatProvider);
                return provider;
            }

            if (type.equals("score") && provider.getFloatOr("scale", 1.0F) == 1.0F) {
                provider.remove("scale");
                return provider;
            }
        }

        return unary("from_float", unary("round", toFloatProvider(tag)));
    }

    private static Tag toFloatProvider(Tag tag) {
        if (!(tag instanceof CompoundTag provider))
            return tag;

        switch (path(provider.getStringOr("type", "uniform"))) {
            case "uniform" -> {
                provider.putString("type", "minecraft:uniform");
                convert(provider, "min", "min", LegacyRegistryData::toFloatProvider);
                convert(provider, "max", "max", LegacyRegistryData::toFloatProvider);
            }
            case "sum" -> {
                provider.putString("type", "minecraft:add");
                convert(provider, "summands", "inputs", summands -> {
                    ListTag inputs = new ListTag();

                    for (Tag summand : (ListTag) summands)
                        inputs.add(toFloatProviderCompound(summand));

                    return inputs;
                });
            }
            case "binomial" -> {
                return unary("from_int", toIntProvider(provider));
            }
            case "score" -> {
                Tag         scale = provider.remove("scale");
                CompoundTag score = unary("from_int", provider);

                if (scale == null)
                    return score;

                ListTag inputs = new ListTag();

                inputs.add(score);
                inputs.add(toFloatProviderCompound(scale));

                CompoundTag product = new CompoundTag();

                product.putString("type", "minecraft:mul");
                product.put("inputs", inputs);
                return product;
            }
            default -> {
            }
        }

        return provider;
    }

    private static CompoundTag toFloatProviderCompound(Tag tag) {
        if (toFloatProvider(tag) instanceof CompoundTag provider)
            return provider;

        if (!(tag instanceof NumericTag number))
            throw new IllegalStateException("Number provider is neither a number nor an object: " + tag);

        CompoundTag constant = new CompoundTag();

        constant.putString("type", "minecraft:constant");
        constant.put("value", FloatTag.valueOf(number.floatValue()));
        return constant;
    }

    private static CompoundTag unary(String type, Tag input) {
        CompoundTag provider = new CompoundTag();

        provider.putString("type", "minecraft:" + type);
        provider.put("input", input);
        return provider;
    }

    private static void convert(CompoundTag tag, String key, String renamed, UnaryOperator<Tag> converter) {
        Tag value = tag.remove(key);

        if (value != null)
            tag.put(renamed, converter.apply(value));
    }

    private static Optional<Tag> attribute(CompoundTag attributes, String name) {
        Tag value = attributes.get("minecraft:" + name);

        return Optional.ofNullable(value == null ? attributes.get(name) : value);
    }

    private static String path(String id) {
        Identifier identifier = Identifier.parse(id);

        if (!identifier.getNamespace().equals(Identifier.DEFAULT_NAMESPACE))
            throw new IllegalStateException("Unexpected non-vanilla type " + id);

        return identifier.getPath();
    }

    private static Tag required(CompoundTag tag, String key) {
        Tag value = tag.get(key);

        if (value == null)
            throw new IllegalStateException("Missing " + key + " in " + tag);

        return value;
    }

    private static String string(CompoundTag tag, String key) {
        if (!(required(tag, key) instanceof StringTag(String value)))
            throw new IllegalStateException(key + " is not a string in " + tag);

        return value;
    }

    private static CompoundTag compound(CompoundTag tag, String key) {
        if (!(required(tag, key) instanceof CompoundTag value))
            throw new IllegalStateException(key + " is not a compound in " + tag);

        return value;
    }

    private static ListTag list(CompoundTag tag, String key) {
        if (!(required(tag, key) instanceof ListTag value))
            throw new IllegalStateException(key + " is not a list in " + tag);

        return value;
    }

    @FunctionalInterface
    private interface Upgrader {

        void upgrade(Identifier id, CompoundTag tag, Optional<CompoundTag> vanilla);
    }
}
