package com.teslicek.txversionspoof.harness;

import com.teslicek.txversionspoof.SpoofSession;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Registry;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.VarInt;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.common.ClientboundUpdateTagsPacket;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagNetworkSerialization;

final class RegistryStrip extends MessageToMessageDecoder<ByteBuf> {

    static final String NAME = "harness_strip";

    private static final Identifier REGISTRY_DATA = Identifier.withDefaultNamespace("registry_data");
    private static final Identifier UPDATE_TAGS   = Identifier.withDefaultNamespace("update_tags");

    private final SpoofSession                            session;
    private final Set<ResourceKey<? extends Registry<?>>> registries;

    RegistryStrip(SpoofSession session, Set<ResourceKey<? extends Registry<?>>> registries) {
        this.session    = session;
        this.registries = registries;
    }

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf frame, List<Object> out) {
        if (this.session.protocol(PacketFlow.CLIENTBOUND) != ConnectionProtocol.CONFIGURATION) {
            out.add(frame.retain());
            return;
        }

        int        start = frame.readerIndex();
        int        id    = VarInt.read(frame);
        Identifier type  = this.session.tables().packets(ConnectionProtocol.CONFIGURATION, PacketFlow.CLIENTBOUND).legacyType(id);

        if (type.equals(REGISTRY_DATA)) {
            ClientboundRegistryDataPacket packet = ClientboundRegistryDataPacket.STREAM_CODEC.decode(new FriendlyByteBuf(frame));

            if (this.registries.contains(packet.registry())) {
                System.out.println("[harness] stripped registry data of " + packet.registry().identifier());
                return;
            }
        } else if (type.equals(UPDATE_TAGS)) {
            Map<ResourceKey<? extends Registry<?>>, TagNetworkSerialization.NetworkPayload> tags = new IdentityHashMap<>(ClientboundUpdateTagsPacket.STREAM_CODEC.decode(frame).tags());
            ByteBuf                                                                         kept = context.alloc().buffer();

            this.registries.forEach(registry -> {
                if (tags.remove(registry) != null)
                    System.out.println("[harness] stripped tags of " + registry.identifier());
            });
            VarInt.write(kept, id);
            ClientboundUpdateTagsPacket.STREAM_CODEC.encode(kept, new ClientboundUpdateTagsPacket(tags));
            out.add(kept);
            return;
        }

        out.add(frame.readerIndex(start).retain());
    }
}
