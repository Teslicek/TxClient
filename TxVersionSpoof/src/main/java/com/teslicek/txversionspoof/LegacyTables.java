package com.teslicek.txversionspoof;

import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.configuration.ConfigurationProtocols;
import net.minecraft.network.protocol.game.GameProtocols;
import net.minecraft.network.protocol.handshake.HandshakeProtocols;
import net.minecraft.network.protocol.login.LoginProtocols;
import net.minecraft.network.protocol.status.StatusProtocols;
import net.minecraft.network.syncher.EntityDataSerializer;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public final class LegacyTables {

    private static final String              ROOT          = "/assets/txversionspoof/legacy/";
    private static final String              SECTION       = "@ ";
    private static final String              TABLE_ID      = "%s %s";
    private static final Map<String, String> STATE_ALIASES = Map.of(
        "minecraft:jukebox[has_record=false]", "minecraft:jukebox[has_record=false,playlist_mode=false]",
        "minecraft:jukebox[has_record=true]", "minecraft:jukebox[has_record=true,playlist_mode=false]"
    );

    private final Map<String, PacketTable>                                   packets     = new HashMap<>();
    private final Map<ResourceKey<? extends Registry<?>>, IdRemap>           registries  = new LinkedHashMap<>();
    private final Map<ResourceKey<? extends Registry<?>>, List<Identifier>> legacyNames = new HashMap<>();
    private final Int2ObjectMap<int[]>                                       entityData  = new Int2ObjectOpenHashMap<>();
    private final EntityDataSerializer<?>[]                                  serializers;
    private final IdRemap                                                    blockStates;

    private LegacyTables() {
        Map<String, ProtocolInfo.Details> current = Stream.of(HandshakeProtocols.SERVERBOUND_TEMPLATE, StatusProtocols.CLIENTBOUND_TEMPLATE, StatusProtocols.SERVERBOUND_TEMPLATE, LoginProtocols.CLIENTBOUND_TEMPLATE, LoginProtocols.SERVERBOUND_TEMPLATE, ConfigurationProtocols.CLIENTBOUND_TEMPLATE, ConfigurationProtocols.SERVERBOUND_TEMPLATE, GameProtocols.CLIENTBOUND_TEMPLATE, GameProtocols.SERVERBOUND_TEMPLATE)
            .map(ProtocolInfo.DetailsProvider::details)
            .collect(Collectors.toMap(details -> tableId(details.id(), details.flow()), details -> details));

        sections("packets.txt").forEach((id, names) -> {
            ProtocolInfo.Details details = current.get(id);

            if (details == null)
                throw new IllegalStateException("This client has no protocol " + id);

            this.packets.put(id, new PacketTable(id, names.stream().map(Identifier::parse).toList(), details));
        });

        sections("registries.txt").forEach((id, names) -> {
            Registry<?> registry = BuiltInRegistries.REGISTRY.getValue(Identifier.parse(id));

            if (registry == null)
                throw new IllegalStateException("This client has no registry " + id);

            this.registries.put(registry.key(), IdRemap.of(id, names, name -> currentId(registry, name), registry.size()));
            this.legacyNames.put(registry.key(), names.stream().map(Identifier::parse).toList());
        });

        for (String line : lines("entity_data.txt")) {
            String[] parts = line.split(" ");

            this.entityData.put(this.legacyId(Registries.ENTITY_TYPE, Identifier.parse(parts[0])), Arrays.stream(parts, 1, parts.length).mapToInt(Integer::parseInt).toArray());
        }

        this.serializers = lines("entity_data_serializers.txt").stream().map(LegacyTables::serializer).toArray(EntityDataSerializer<?>[]::new);

        Map<String, Integer> states = new HashMap<>();

        for (BlockState state : Block.BLOCK_STATE_REGISTRY)
            states.put(stateKey(state), Block.getId(state));

        this.blockStates = IdRemap.of("block_state", lines("block_states.txt"), key -> states.getOrDefault(STATE_ALIASES.getOrDefault(key, key), IdRemap.MISSING), Block.BLOCK_STATE_REGISTRY.size());
    }

    public PacketTable packets(ConnectionProtocol protocol, PacketFlow flow) {
        PacketTable table = this.packets.get(tableId(protocol, flow));

        if (table == null)
            throw new IllegalStateException(LegacyVersion.NAME + " has no " + flow.id() + " packets in " + protocol.id());

        return table;
    }

    public Map<ResourceKey<? extends Registry<?>>, IdRemap> registries() {
        return this.registries;
    }

    public IdRemap registry(ResourceKey<? extends Registry<?>> key) {
        IdRemap remap = this.registries.get(key);

        if (remap == null)
            throw new IllegalStateException("Registry " + key.identifier() + " has the same ids in " + LegacyVersion.NAME);

        return remap;
    }

    public int legacyId(ResourceKey<? extends Registry<?>> key, Identifier name) {
        int id = this.legacyNames(key).indexOf(name);

        if (id == IdRemap.MISSING)
            throw new IllegalStateException(LegacyVersion.NAME + " has no " + key.identifier() + " entry " + name);

        return id;
    }

    public boolean hasLegacyName(ResourceKey<? extends Registry<?>> key, Identifier name) {
        return this.legacyNames(key).contains(name);
    }

    public Identifier legacyName(ResourceKey<? extends Registry<?>> key, int id) {
        List<Identifier> names = this.legacyNames(key);

        if (id < 0 || id >= names.size())
            throw new IllegalStateException(LegacyVersion.NAME + " has no " + key.identifier() + " id " + id);

        return names.get(id);
    }

    public int[] entityDataIndices(int legacyEntityType) {
        return this.entityData.get(legacyEntityType);
    }

    public EntityDataSerializer<?> serializer(int legacyId) {
        if (legacyId < 0 || legacyId >= this.serializers.length)
            throw new IllegalStateException(LegacyVersion.NAME + " has no entity data serializer " + legacyId);

        return this.serializers[legacyId];
    }

    public IdRemap blockStates() {
        return this.blockStates;
    }

    public static LegacyTables get() {
        return Holder.TABLES;
    }

    private List<Identifier> legacyNames(ResourceKey<? extends Registry<?>> key) {
        List<Identifier> names = this.legacyNames.get(key);

        if (names == null)
            throw new IllegalStateException("Registry " + key.identifier() + " has the same ids in " + LegacyVersion.NAME);

        return names;
    }

    private static String tableId(ConnectionProtocol protocol, PacketFlow flow) {
        return TABLE_ID.formatted(protocol.id(), flow.id());
    }

    private static <T> int currentId(Registry<T> registry, String name) {
        return registry.get(Identifier.parse(name)).map(reference -> registry.getId(reference.value())).orElse(IdRemap.MISSING);
    }

    private static EntityDataSerializer<?> serializer(String field) {
        try {
            return (EntityDataSerializer<?>) EntityDataSerializers.class.getField(field).get(null);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("This client has no entity data serializer " + field, exception);
        }
    }

    private static String stateKey(BlockState state) {
        String properties = state.getValues().map(Property.Value::toString).sorted().collect(Collectors.joining(","));

        return BuiltInRegistries.BLOCK.getKey(state.getBlock()) + "[" + properties + "]";
    }

    private static Map<String, List<String>> sections(String file) {
        Map<String, List<String>> sections = new LinkedHashMap<>();
        List<String>              section  = null;

        for (String line : lines(file)) {
            if (line.startsWith(SECTION)) {
                section = new ArrayList<>();
                sections.put(line.substring(SECTION.length()), section);
                continue;
            }

            if (section == null)
                throw new IllegalStateException(file + " has entries before its first section");

            section.add(line);
        }

        return sections;
    }

    private static List<String> lines(String file) {
        InputStream stream = LegacyTables.class.getResourceAsStream(ROOT + file);

        if (stream == null)
            throw new IllegalStateException("Missing table " + ROOT + file);

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            return reader.lines().filter(line -> !line.isEmpty()).toList();
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to read table " + ROOT + file, exception);
        }
    }

    private static final class Holder {

        private static final LegacyTables TABLES = new LegacyTables();
    }
}
