package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import com.teslicek.txversionspoof.SpoofSession;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.network.protocol.configuration.ClientboundSelectKnownPacks;
import net.minecraft.network.protocol.configuration.ServerboundSelectKnownPacks;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.packs.repository.KnownPack;
import net.minecraft.tags.TagNetworkSerialization;

public final class ConfigurationRewriters {

    private static final String     VANILLA_NAMESPACE = "minecraft";
    private static final String     CORE_PACK         = "core";
    private static final Identifier MOD_LIST          = Identifier.withDefaultNamespace("mod_list");
    private static final int        NO_PROPERTIES     = 0;

    private ConfigurationRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.clientbound(ConnectionProtocol.CONFIGURATION, "minecraft:select_known_packs", ConfigurationRewriters::offerPacks);
        rewriters.serverbound(ConnectionProtocol.CONFIGURATION, "minecraft:select_known_packs", ConfigurationRewriters::selectPacks);
        rewriters.clientbound(ConnectionProtocol.CONFIGURATION, "minecraft:registry_data", ConfigurationRewriters::registryData);
        rewriters.clientbound(ConnectionProtocol.CONFIGURATION, "minecraft:update_tags", TagRewriter::rewriteConfiguration);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:update_tags", TagRewriter::rewritePlay);
        rewriters.clientbound(ConnectionProtocol.CONFIGURATION, "minecraft:finish_configuration", ConfigurationRewriters::finishConfiguration);
        rewriters.clientbound(ConnectionProtocol.CONFIGURATION, "minecraft:transfer", ConfigurationRewriters::transfer);
        rewriters.clientbound(ConnectionProtocol.PLAY, "minecraft:transfer", ConfigurationRewriters::transfer);
        rewriters.serverbound(ConnectionProtocol.CONFIGURATION, "minecraft:custom_payload", ConfigurationRewriters::customPayload);
    }

    private static void transfer(PacketContext context) {
        context.passthrough();
        context.output().writeVarInt(NO_PROPERTIES);
    }

    private static void customPayload(PacketContext context) {
        Identifier channel = Identifier.STREAM_CODEC.decode(context.input());

        if (channel.equals(MOD_LIST)) {
            context.cancel();
            return;
        }

        Identifier.STREAM_CODEC.encode(context.output(), channel);
    }

    private static void offerPacks(PacketContext context) {
        List<KnownPack> offered = ClientboundSelectKnownPacks.STREAM_CODEC.decode(context.input()).knownPacks();
        List<KnownPack> shown   = new ArrayList<>(offered.stream().map(pack -> retag(pack, LegacyVersion.NAME, currentVersion())).toList());

        if (!shown.contains(KnownPack.vanilla(CORE_PACK)))
            shown.add(KnownPack.vanilla(CORE_PACK));

        context.session().setOfferedPacks(offered);
        ClientboundSelectKnownPacks.STREAM_CODEC.encode(context.output(), new ClientboundSelectKnownPacks(shown));
    }

    private static void selectPacks(PacketContext context) {
        List<KnownPack> offered  = context.session().offeredPacks();
        List<KnownPack> selected = ServerboundSelectKnownPacks.STREAM_CODEC.decode(context.input()).knownPacks().stream().map(pack -> retag(pack, currentVersion(), LegacyVersion.NAME)).filter(offered::contains).toList();

        ServerboundSelectKnownPacks.STREAM_CODEC.encode(context.output(), new ServerboundSelectKnownPacks(selected));
    }

    private static void registryData(PacketContext context) {
        ClientboundRegistryDataPacket                     packet     = ClientboundRegistryDataPacket.STREAM_CODEC.decode(context.input());
        Set<Identifier>                                   sent       = packet.entries().stream().map(RegistrySynchronization.PackedRegistryEntry::id).collect(Collectors.toSet());
        Set<Identifier>                                   damageTags = new HashSet<>();
        List<RegistrySynchronization.PackedRegistryEntry> entries    = new ArrayList<>(packet.entries().stream().map(entry -> LegacyRegistryData.upgrade(packet.registry(), entry, damageTags)).toList());

        for (Identifier id : VanillaData.entries(packet.registry())) {
            if (!sent.contains(id))
                entries.add(knownEntry(id));
        }

        context.session().markRegistrySent(packet.registry());
        context.session().requireTags(Registries.DAMAGE_TYPE, damageTags);
        ClientboundRegistryDataPacket.STREAM_CODEC.encode(context.output(), new ClientboundRegistryDataPacket(packet.registry(), entries));
    }

    private static void finishConfiguration(PacketContext context) {
        SpoofSession session = context.session();

        for (ResourceKey<? extends Registry<?>> registry : VanillaData.synchronizedRegistries()) {
            if (session.registrySent(registry))
                continue;

            List<RegistrySynchronization.PackedRegistryEntry> entries = VanillaData.entries(registry).stream().map(ConfigurationRewriters::knownEntry).toList();

            context.sendBefore("minecraft:registry_data", buffer -> ClientboundRegistryDataPacket.STREAM_CODEC.encode(buffer, new ClientboundRegistryDataPacket(registry, entries)));
        }

        Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> fills = TagRewriter.configurationFills(session);

        if (!fills.isEmpty())
            context.sendBefore("minecraft:update_tags", buffer -> ClientboundUpdateTagsPacket.STREAM_CODEC.encode(buffer, new ClientboundUpdateTagsPacket(fills)));

        session.endConfiguration();
    }

    private static RegistrySynchronization.PackedRegistryEntry knownEntry(Identifier id) {
        return new RegistrySynchronization.PackedRegistryEntry(id, Optional.empty());
    }

    private static KnownPack retag(KnownPack pack, String from, String to) {
        if (!pack.namespace().equals(VANILLA_NAMESPACE) || !pack.version().equals(from))
            return pack;

        return new KnownPack(pack.namespace(), pack.id(), to);
    }

    private static String currentVersion() {
        return SharedConstants.getCurrentVersion().id();
    }
}
