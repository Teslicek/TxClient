package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.IdRemap;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.SpoofSession;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import net.minecraft.core.Registry;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagNetworkSerialization;

final class TagRewriter {

    private TagRewriter() {
    }

    static void rewriteConfiguration(PacketContext context) {
        Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> tags = decode(context);

        tags.forEach(context.session()::markTagsSent);
        encode(context, tags);
    }

    static void rewritePlay(PacketContext context) {
        Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> tags = decode(context);

        tags.forEach((registry, registryTags) -> {
            Map<Identifier, IntList> vanilla = VanillaData.staticTags().get(registry);

            if (vanilla != null)
                vanilla.forEach(registryTags::putIfAbsent);
        });
        encode(context, tags);
    }

    static Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> configurationFills(SpoofSession session) {
        Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> fills = new IdentityHashMap<>();

        VanillaData.staticTags().forEach((registry, vanilla) -> fill(fills, session, registry, vanilla));

        for (ResourceKey<? extends Registry<?>> registry : VanillaData.synchronizedRegistries()) {
            Map<Identifier, IntList> empty = new HashMap<>();

            VanillaData.tagNames(registry).forEach(name -> empty.put(name, IntList.of()));
            session.requiredTags(registry).forEach(name -> empty.put(name, IntList.of()));
            fill(fills, session, registry, empty);
        }

        return fills;
    }

    private static void fill(Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> fills, SpoofSession session, ResourceKey<? extends Registry<?>> registry, Map<Identifier, IntList> missing) {
        Map<Identifier, IntList> sent   = session.sentTags(registry);
        Map<Identifier, IntList> merged = new HashMap<>(sent);

        missing.forEach(merged::putIfAbsent);

        if (merged.size() != sent.size())
            fills.put(registry, new TagNetworkSerialization.NetworkPayload(merged));
    }

    private static Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> decode(PacketContext context) {
        Map<ResourceKey<? extends Registry<?>>, IdRemap>                  remaps = context.session().tables().registries();
        Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> tags   = new IdentityHashMap<>();

        ClientboundUpdateTagsPacket.STREAM_CODEC.decode(context.input()).tags().forEach((registry, payload) -> {
            IdRemap remap = remaps.get(registry);

            tags.put(registry, remap == null ? new HashMap<>(payload.tags()) : remap(payload, remap));
        });

        return tags;
    }

    private static void encode(PacketContext context, Map<ResourceKey<? extends Registry<?>>, Map<Identifier, IntList>> tags) {
        Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> payloads = new IdentityHashMap<>();

        tags.forEach((registry, registryTags) -> payloads.put(registry, new TagNetworkSerialization.NetworkPayload(registryTags)));
        ClientboundUpdateTagsPacket.STREAM_CODEC.encode(context.output(), new ClientboundUpdateTagsPacket(payloads));
    }

    private static Map<Identifier, IntList> remap(TagNetworkSerialization.NetworkPayload payload, IdRemap remap) {
        Map<Identifier, IntList> tags = new HashMap<>();

        payload.tags().forEach((tag, legacyIds) -> {
            IntList ids = new IntArrayList(legacyIds.size());

            legacyIds.forEach(legacy -> {
                int current = remap.toCurrentOrMissing(legacy);

                if (current != IdRemap.MISSING)
                    ids.add(current);
            });

            tags.put(tag, ids);
        });

        return tags;
    }
}
