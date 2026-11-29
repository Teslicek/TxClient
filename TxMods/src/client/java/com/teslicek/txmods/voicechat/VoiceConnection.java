package com.teslicek.txmods.voicechat;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketException;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;

final class VoiceConnection {

    static final int MAX_ATTEMPTS = 10;

    private static final long RETRY_MILLIS   = 250;
    private static final int  TIMEOUT_FACTOR = 10;

    private final VoicePackets.Secret            secret;
    private final VoicePackets.Endpoint          endpoint;
    private final Consumer<VoicePackets.Sound>   sounds;
    private final Thread                         keeper;
    private volatile @Nullable DatagramSocket    socket;
    private volatile @Nullable InetSocketAddress server;
    private volatile boolean                     authenticated;
    private volatile boolean                     connected;
    private volatile boolean                     closed;
    private volatile long                        lastKeepAlive;
    private volatile int                         attempts;

    VoiceConnection(VoicePackets.Secret secret, VoicePackets.Endpoint endpoint, Consumer<VoicePackets.Sound> sounds) {
        this.secret   = secret;
        this.endpoint = endpoint;
        this.sounds   = sounds;
        this.keeper   = Thread.ofPlatform().daemon().name("TxMods Voice Chat Connection").unstarted(this::keep);
        this.keeper.start();
    }

    VoicePackets.Endpoint endpoint() {
        return this.endpoint;
    }

    VoicePackets.Secret secret() {
        return this.secret;
    }

    boolean connected() {
        return this.connected && !this.closed;
    }

    int attempts() {
        return this.attempts;
    }

    void sendMic(byte[] opus, long sequence) {
        this.send(VoicePackets.mic(this.secret, opus, sequence));
    }

    void close() {
        this.closed = true;
        this.keeper.interrupt();

        DatagramSocket open = this.socket;

        if (open != null)
            open.close();
    }

    private void keep() {
        try {
            this.server = new InetSocketAddress(this.endpoint.host(), this.endpoint.port());

            if (this.server.isUnresolved())
                throw new IllegalStateException("Could not resolve the voice chat server " + this.endpoint.host());

            this.socket = new DatagramSocket();

            if (this.closed) {
                this.socket.close();

                return;
            }

            Thread.ofPlatform().daemon().name("TxMods Voice Chat Receiver").start(this::receive);

            while (!this.closed) {
                if (this.connected) {
                    if (Util.getMillis() - this.lastKeepAlive > (long) this.secret.keepAlive() * TIMEOUT_FACTOR) {
                        VoiceChat.lost(this);

                        return;
                    }
                }
                else if (this.attempts == MAX_ATTEMPTS) {
                    throw new IllegalStateException("no answer after " + MAX_ATTEMPTS + " attempts");
                }
                else {
                    this.attempts ++;
                    this.send(this.authenticated ? VoicePackets.connectionCheck(this.secret) : VoicePackets.authenticate(this.secret));
                }

                Thread.sleep(RETRY_MILLIS);
            }
        }
        catch (InterruptedException interrupted) {
            if (!this.closed)
                VoiceChat.failed(this, "The voice chat connection thread was interrupted", interrupted);
        }
        catch (RuntimeException | IOException error) {
            if (!this.closed)
                VoiceChat.failed(this, "Could not connect to the voice chat server " + this.endpoint.host() + ":" + this.endpoint.port(), error);
        }
    }

    private void receive() {
        byte[]         buffer = new byte[VoicePackets.MAX_DATAGRAM];
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);

        try {
            while (!this.closed) {
                this.socket.receive(packet);

                FriendlyByteBuf plain = VoicePackets.open(this.secret, buffer, packet.getLength());

                if (plain != null)
                    this.handle(plain);
            }
        }
        catch (SocketException closedSocket) {
            if (!this.closed)
                VoiceChat.failed(this, "The voice chat socket closed unexpectedly", closedSocket);
        }
        catch (RuntimeException | IOException error) {
            if (!this.closed)
                VoiceChat.failed(this, "Could not read from the voice chat server " + this.endpoint.host() + ":" + this.endpoint.port(), error);
        }
    }

    private void handle(FriendlyByteBuf plain) {
        byte type = plain.readByte();

        switch (type) {
            case VoicePackets.AUTHENTICATE_ACK -> {
                if (!this.authenticated) {
                    this.authenticated = true;
                    this.send(VoicePackets.connectionCheck(this.secret));
                }
            }
            case VoicePackets.CONNECTION_CHECK_ACK -> {
                if (this.authenticated && !this.connected) {
                    this.lastKeepAlive = Util.getMillis();
                    this.connected     = true;
                    VoiceChat.established(this);
                }
            }
            case VoicePackets.KEEP_ALIVE -> {
                this.lastKeepAlive = Util.getMillis();
                this.send(VoicePackets.keepAlive(this.secret));
            }
            case VoicePackets.PING -> this.send(VoicePackets.ping(this.secret, plain));
            case VoicePackets.PLAYER_SOUND, VoicePackets.GROUP_SOUND, VoicePackets.LOCATION_SOUND -> this.sounds.accept(VoicePackets.sound(type, plain));
            default -> throw new IllegalStateException("Voice chat server sent the unknown packet type " + type);
        }
    }

    private void send(byte[] datagram) {
        DatagramSocket open = this.socket;

        if (open == null || this.closed)
            return;

        try {
            open.send(new DatagramPacket(datagram, datagram.length, this.server));
        }
        catch (IOException error) {
            if (!this.closed)
                throw new IllegalStateException("Could not send to the voice chat server " + this.endpoint.host() + ":" + this.endpoint.port(), error);
        }
    }
}
