package com.teslicek.txversionspoof.rewrite;

import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.Collectors;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.TagLoader;

final class VanillaData {

    private static final VanillaData INSTANCE = new VanillaData();

    private final Map<ResourceKey<? extends Registry<?>>, SortedMap<Identifier, Tag>> elements   = new HashMap<>();
    private final Map<ResourceKey<? extends Registry<?>>, Set<Identifier>>            tagNames   = new HashMap<>();
    private final Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>>   staticTags = new HashMap<>();

    private VanillaData() {
        try (MultiPackResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources()))) {
            for (RegistryDataLoader.RegistryData<?> data : RegistryDataLoader.SYNCHRONIZED_REGISTRIES) {
                FileToIdConverter          files    = FileToIdConverter.registry(data.key());
                FileToIdConverter          tags     = FileToIdConverter.json(Registries.tagsDirPath(data.key()));
                SortedMap<Identifier, Tag> elements = new TreeMap<>();

                files.listMatchingResources(resources).forEach((file, resource) -> elements.put(files.fileToId(file), element(resource)));
                this.elements.put(data.key(), elements);
                this.tagNames.put(data.key(), tags.listMatchingResources(resources).keySet().stream().map(tags::fileToId).collect(Collectors.toUnmodifiableSet()));
            }

            for (Registry<?> registry : BuiltInRegistries.REGISTRY) {
                Map<Identifier, IntList> tags = tagIds(resources, registry);

                if (!tags.isEmpty())
                    this.staticTags.put(registry.key(), tags);
            }
        }
    }

    static List<Identifier> entries(ResourceKey<? extends Registry<?>> registry) {
        return List.copyOf(elements(registry).keySet());
    }

    static Optional<CompoundTag> element(ResourceKey<? extends Registry<?>> registry, Identifier id) {
        Tag element = elements(registry).get(id);

        if (element == null)
            return Optional.empty();

        if (!(element instanceof CompoundTag compound))
            throw new IllegalStateException("Vanilla " + registry.identifier() + " element " + id + " is not an object: " + element);

        return Optional.of(compound.copy());
    }

    static Iterable<ResourceKey<? extends Registry<?>>> synchronizedRegistries() {
        return INSTANCE.elements.keySet();
    }

    static Set<Identifier> tagNames(ResourceKey<? extends Registry<?>> registry) {
        Set<Identifier> names = INSTANCE.tagNames.get(registry);

        if (names == null)
            throw new IllegalStateException("Registry " + registry.identifier() + " is not synchronized by this client");

        return names;
    }

    static Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> staticTags() {
        return INSTANCE.staticTags;
    }

    private static SortedMap<Identifier, Tag> elements(ResourceKey<? extends Registry<?>> registry) {
        SortedMap<Identifier, Tag> elements = INSTANCE.elements.get(registry);

        if (elements == null)
            throw new IllegalStateException("Registry " + registry.identifier() + " is not synchronized by this client");

        return elements;
    }

    private static Tag element(Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            return JsonOps.INSTANCE.convertTo(NbtOps.INSTANCE, JsonParser.parseReader(reader));
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private static <T> Map<Identifier, IntList> tagIds(ResourceManager resources, Registry<T> registry) {
        Map<TagKey<T>, List<Holder<T>>> tags = TagLoader.loadTagsForRegistry(resources, registry.key(), (id, required) -> registry.get(id));
        Map<Identifier, IntList>        ids  = new HashMap<>();

        tags.forEach((tag, holders) -> {
            IntList values = new IntArrayList(holders.size());

            holders.forEach(holder -> values.add(registry.getIdOrThrow(holder.value())));
            ids.put(tag.location(), values);
        });

        return ids;
    }
}
