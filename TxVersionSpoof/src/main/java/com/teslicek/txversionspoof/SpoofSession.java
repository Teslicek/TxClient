package com.teslicek.txversionspoof;

import com.teslicek.txversionspoof.rewrite.LegacyBiomes;
import io.netty.channel.Channel;
import io.netty.util.AttributeKey;
import it.unimi.dsi.fastutil.ints.Int2ByteMap;
import it.unimi.dsi.fastutil.ints.Int2ByteOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2IntMap;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.repository.KnownPack;
import org.jspecify.annotations.Nullable;

public final class SpoofSession {

    private static final AttributeKey<SpoofSession> KEY = AttributeKey.valueOf("txversionspoof:session");

    private final Connection                                                        connection;
    private final LegacyTables                                                      tables         = LegacyTables.get();
    private final Set<ResourceKey<? extends Registry<?>>>                           sentRegistries = new HashSet<>();
    private final Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> sentTags       = new HashMap<>();
    private final Map<ResourceKey<? extends Registry<?>>, Set<Identifier>>          requiredTags   = new HashMap<>();
    private final Int2IntMap                                                        entityTypes    = new Int2IntOpenHashMap();
    private final Int2ByteMap                                                       headRotations  = new Int2ByteOpenHashMap();
    private final LegacyBiomes                                                      biomes         = new LegacyBiomes();
    private ConnectionProtocol                                                      clientbound    = ConnectionProtocol.HANDSHAKING;
    private ConnectionProtocol                                                      serverbound    = ConnectionProtocol.HANDSHAKING;
    private @Nullable LegacyRegistryAccess                                          registries;
    private List<KnownPack>                                                         offeredPacks   = List.of();
    private boolean                                                                 encrypted;
    private boolean                                                                 sneaking;
    private int                                                                     playerId       = IdRemap.MISSING;

    public SpoofSession(Connection connection) {
        this.connection = connection;

        this.entityTypes.defaultReturnValue(IdRemap.MISSING);
    }

    public Connection connection() {
        return this.connection;
    }

    public LegacyTables tables() {
        return this.tables;
    }

    public LegacyBiomes biomes() {
        return this.biomes;
    }

    public List<KnownPack> offeredPacks() {
        return this.offeredPacks;
    }

    public void setOfferedPacks(List<KnownPack> offeredPacks) {
        this.offeredPacks = List.copyOf(offeredPacks);
    }

    public boolean registrySent(ResourceKey<? extends Registry<?>> registry) {
        return this.sentRegistries.contains(registry);
    }

    public void markRegistrySent(ResourceKey<? extends Registry<?>> registry) {
        this.sentRegistries.add(registry);
    }

    public Map<Identifier, IntList> sentTags(ResourceKey<? extends Registry<?>> registry) {
        Map<Identifier, IntList> tags = this.sentTags.get(registry);

        return tags == null ? Map.of() : tags;
    }

    public void markTagsSent(ResourceKey<? extends Registry<?>> registry, Map<Identifier, IntList> tags) {
        this.sentTags.put(registry, Map.copyOf(tags));
    }

    public Set<Identifier> requiredTags(ResourceKey<? extends Registry<?>> registry) {
        Set<Identifier> tags = this.requiredTags.get(registry);

        return tags == null ? Set.of() : tags;
    }

    public void requireTags(ResourceKey<? extends Registry<?>> registry, Collection<Identifier> tags) {
        this.requiredTags.computeIfAbsent(registry, key -> new HashSet<>()).addAll(tags);
    }

    public void endConfiguration() {
        this.sentRegistries.clear();
        this.sentTags.clear();
        this.requiredTags.clear();
    }

    public boolean encrypted() {
        return this.encrypted;
    }

    public void setEncrypted(boolean encrypted) {
        this.encrypted = encrypted;
    }

    public boolean sneaking() {
        return this.sneaking;
    }

    public void setSneaking(boolean sneaking) {
        this.sneaking = sneaking;
    }

    public int playerId() {
        if (this.playerId == IdRemap.MISSING)
            throw new IllegalStateException("The server has not sent the login packet");

        return this.playerId;
    }

    public void setPlayerId(int playerId) {
        this.playerId = playerId;
    }

    public int entityType(int entityId) {
        return this.entityTypes.get(entityId);
    }

    public boolean hasHeadRotation(int entityId) {
        return this.headRotations.containsKey(entityId);
    }

    public byte headRotation(int entityId) {
        if (!this.headRotations.containsKey(entityId))
            throw new IllegalStateException("Entity " + entityId + " has no head rotation");

        return this.headRotations.get(entityId);
    }

    public void trackEntity(int entityId, int legacyType) {
        this.entityTypes.put(entityId, legacyType);
    }

    public void trackEntity(int entityId, int legacyType, byte headRotation) {
        this.entityTypes.put(entityId, legacyType);
        this.headRotations.put(entityId, headRotation);
    }

    public void rotateHead(int entityId, byte headRotation) {
        if (this.entityTypes.containsKey(entityId))
            this.headRotations.put(entityId, headRotation);
    }

    public void untrackEntity(int entityId) {
        this.entityTypes.remove(entityId);
        this.headRotations.remove(entityId);
    }

    public void clearEntities() {
        this.entityTypes.clear();
        this.headRotations.clear();
    }

    public ConnectionProtocol protocol(PacketFlow flow) {
        return flow == PacketFlow.CLIENTBOUND ? this.clientbound : this.serverbound;
    }

    public void setProtocol(PacketFlow flow, ConnectionProtocol protocol) {
        if (flow == PacketFlow.CLIENTBOUND)
            this.clientbound = protocol;
        else
            this.serverbound = protocol;
    }

    public RegistryAccess registriesOrEmpty() {
        return this.registries == null ? RegistryAccess.EMPTY : this.registries;
    }

    public LegacyRegistryAccess registries() {
        if (this.registries == null)
            throw new IllegalStateException("Registries are not synchronized yet");

        return this.registries;
    }

    public LegacyRegistryAccess bindRegistries(RegistryAccess.Frozen current) {
        if (this.registries != null && this.registries.current() == current)
            return this.registries;

        this.registries = new LegacyRegistryAccess(current);

        return this.registries;
    }

    public void attach(Channel channel) {
        if (!channel.attr(KEY).compareAndSet(null, this))
            throw new IllegalStateException("Channel " + channel + " already has a version spoof session");
    }

    public static @Nullable SpoofSession of(Channel channel) {
        return channel.attr(KEY).get();
    }
}
