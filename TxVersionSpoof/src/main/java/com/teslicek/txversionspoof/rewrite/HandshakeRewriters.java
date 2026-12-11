package com.teslicek.txversionspoof.rewrite;

import com.teslicek.txversionspoof.LegacyEncryption;
import com.teslicek.txversionspoof.LegacyVersion;
import com.teslicek.txversionspoof.PacketContext;
import com.teslicek.txversionspoof.Rewriters;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.ServerConnectionDetails;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.handshake.ClientIntentionPacket;
import net.minecraft.network.protocol.login.ConnectionOptionsPacket;
import net.minecraft.network.protocol.status.ClientboundStatusResponsePacket;
import net.minecraft.network.protocol.status.ServerStatus;

public final class HandshakeRewriters {

    private static final int  SERVER_ID_LENGTH = 20;
    private static final byte NO_OPTIONS       = 0;

    private HandshakeRewriters() {
    }

    public static void register(Rewriters rewriters) {
        rewriters.serverbound(ConnectionProtocol.HANDSHAKING, "minecraft:intention", HandshakeRewriters::intention);
        rewriters.clientbound(ConnectionProtocol.STATUS, "minecraft:status_response", HandshakeRewriters::statusResponse);
        rewriters.clientbound(ConnectionProtocol.LOGIN, "minecraft:hello", HandshakeRewriters::hello);
        rewriters.clientbound(ConnectionProtocol.LOGIN, "minecraft:login_compression", HandshakeRewriters::loginCompression);
        rewriters.clientbound(ConnectionProtocol.LOGIN, "minecraft:login_finished", HandshakeRewriters::loginFinished);
        rewriters.serverbound(ConnectionProtocol.LOGIN, "minecraft:options_applied", PacketContext::cancel);
    }

    private static void intention(PacketContext context) {
        ClientIntentionPacket packet = ClientIntentionPacket.STREAM_CODEC.decode(context.input());

        if (packet.protocolVersion() != LegacyVersion.PROTOCOL)
            throw new IllegalStateException("Handshake announces protocol " + packet.protocolVersion() + " instead of " + LegacyVersion.PROTOCOL);

        ClientIntentionPacket.STREAM_CODEC.encode(context.output(), new ClientIntentionPacket(packet.protocolVersion(), ServerConnectionDetails.fromIntentPacket(packet).host(), packet.port(), packet.intention()));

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
            status = new ServerStatus(status.description(), status.players(), Optional.of(new ServerStatus.Version(status.version().get().name(), SharedConstants.getProtocolVersion())), status.favicon(), status.enforcesSecureChat(), status.contact());

        ClientboundStatusResponsePacket.STREAM_CODEC.encode(context.output(), new ClientboundStatusResponsePacket(status));
    }

    private static void hello(PacketContext context) {
        RegistryFriendlyByteBuf input        = context.input();
        String                  serverId     = input.readUtf(SERVER_ID_LENGTH);
        byte[]                  publicKey    = input.readByteArray();
        byte[]                  challenge    = input.readByteArray();
        boolean                 authenticate = input.readBoolean();

        context.cancel();
        LegacyEncryption.start(context.session(), serverId, publicKey, challenge, authenticate);
    }

    private static void loginCompression(PacketContext context) {
        context.retype("minecraft:setup_compression");
        context.sendAfter("minecraft:apply_options", output -> output.writeByte(ConnectionOptionsPacket.FLAG_COMPRESSION));
    }

    private static void loginFinished(PacketContext context) {
        ByteBufCodecs.GAME_PROFILE.encode(context.output(), ByteBufCodecs.GAME_PROFILE.decode(context.input()));
        UUIDUtil.STREAM_CODEC.encode(context.output(), UUID.randomUUID());
        context.output().writeByte(NO_OPTIONS);
    }
}
