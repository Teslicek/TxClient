package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import net.minecraft.network.protocol.status.ServerStatus;

public final class HandshakeRewriters {

    private HandshakeRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.serverbound(ConnectionProtocol.HANDSHAKING, "minecraft:intention", HandshakeRewriters::intention);
        rewriters.clientbound(ConnectionProtocol.STATUS, "minecraft:status_response", HandshakeRewriters::statusResponse);
        rewriters.clientbound(ConnectionProtocol.LOGIN, "minecraft:login_finished", HandshakeRewriters::loginFinished);
    }

    private static void intention(PacketContext context) {
        ClientIntentionPacket packet = ClientIntentionPacket.STREAM_CODEC.decode(context.input());

        if (packet.protocolVersion() != LegacyVersion.PROTOCOL)
            throw new IllegalStateException("Handshake announces protocol " + packet.protocolVersion() + " instead of " + LegacyVersion.PROTOCOL);

        ClientIntentionPacket.STREAM_CODEC.encode(context.output(), packet);

        ConnectionProtocol next = switch (packet.intention()) {
            case STATUS -> ConnectionProtocol.STATUS;
            case LOGIN, TRANSFER -> ConnectionProtocol.LOGIN;
        };

        context.session().setProtocol(PacketFlow.CLIENTBOUND, next);
        context.session().setProtocol(PacketFlow.SERVERBOUND, next);
    }

    private static void statusResponse(PacketContext context) {
        ServerStatus status = ClientboundStatusResponsePacket.STREAM_CODEC.decode(context.input()).status();

        if (status.version().isPresent() && status.version().get().protocol() == LegacyVersion.PROTOCOL)
            status = new ServerStatus(status.description(), status.players(), Optional.of(new ServerStatus.Version(status.version().get().name(), SharedConstants.getProtocolVersion())), status.favicon(), status.enforcesSecureChat());

        ClientboundStatusResponsePacket.STREAM_CODEC.encode(context.output(), new ClientboundStatusResponsePacket(status));
    }

    private static void loginFinished(PacketContext context) {
        ByteBufCodecs.GAME_PROFILE.encode(context.output(), ByteBufCodecs.GAME_PROFILE.decode(context.input()));
        UUIDUtil.STREAM_CODEC.encode(context.output(), UUID.randomUUID());
    }
}
