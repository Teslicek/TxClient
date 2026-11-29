package com.teslicek.txmods.voicechat;

import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.util.ByteProcessor;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

final class VoicePackets {

    static final int  COMPATIBILITY_VERSION = 20;
    static final int  SAMPLE_RATE           = 48000;
    static final int  FRAME_SIZE            = 960;
    static final int  MAX_DATAGRAM          = 4096;
    static final byte PLAYER_SOUND          = 0x2;
    static final byte GROUP_SOUND           = 0x3;
    static final byte LOCATION_SOUND        = 0x4;
    static final byte AUTHENTICATE_ACK      = 0x6;
    static final byte PING                  = 0x7;
    static final byte KEEP_ALIVE            = 0x8;
    static final byte CONNECTION_CHECK_ACK  = 0xA;

    private static final byte   MIC              = 0x1;
    private static final byte   AUTHENTICATE     = 0x5;
    private static final byte   CONNECTION_CHECK = 0x9;
    private static final byte   MAGIC            = (byte) 0xFF;
    private static final int    KEY_SIZE         = 16;
    private static final int    IV_SIZE          = 12;
    private static final int    TAG_BITS         = 128;
    private static final int    MAX_OPUS_SIZE    = 1275;
    private static final int    MAX_PAYLOAD      = 2048;
    private static final int    MAX_NAME         = 32767;
    private static final int    MAX_CATEGORY     = 16;
    private static final int    HAS_CATEGORY     = 0b10;
    private static final String CIPHER           = "AES/GCM/NoPadding";

    private static final SecureRandom RANDOM = new SecureRandom();

    private VoicePackets() {
    }

    static byte[] requestSecret() {
        return write(buf -> buf.writeInt(COMPATIBILITY_VERSION));
    }

    static byte[] updateState(boolean disabled) {
        return write(buf -> buf.writeBoolean(disabled));
    }

    static byte[] register(List<Identifier> channels) {
        return channels.stream().map(Identifier::toString).collect(Collectors.joining("\0")).getBytes(StandardCharsets.UTF_8);
    }

    static Secret secret(byte[] data) {
        return read(data, buf -> {
            byte[] key = new byte[KEY_SIZE];

            buf.readBytes(key);

            int    port      = buf.readInt();
            UUID   player    = buf.readUUID();
            byte   codec     = buf.readByte();
            int    mtu       = buf.readInt();
            double distance  = buf.readDouble();
            int    keepAlive = buf.readInt();

            buf.readBoolean();

            String host = buf.readUtf(MAX_NAME);

            buf.readBoolean();

            if (codec < 0 || codec >= Codec.values().length)
                throw new IllegalStateException("Voice chat server announced codec " + codec + ", known codecs are 0 to " + (Codec.values().length - 1));

            if (keepAlive <= 0)
                throw new IllegalStateException("Voice chat server announced a keep alive interval of " + keepAlive + " ms");

            if (mtu <= 0)
                throw new IllegalStateException("Voice chat server announced an MTU of " + mtu + " bytes");

            return new Secret(new SecretKeySpec(key, "AES"), key, port, player, Codec.values()[codec], Math.min(mtu, MAX_OPUS_SIZE), (float) distance, keepAlive, host);
        });
    }

    static State state(byte[] data) {
        return read(data, VoicePackets::readState);
    }

    static List<State> states(byte[] data) {
        return read(data, buf -> {
            int count = buf.readInt();

            if (count < 0)
                throw new IllegalStateException("Voice chat server sent " + count + " player states");

            List<State> states = new ArrayList<>(count);

            for (int index = 0; index < count; index ++)
                states.add(readState(buf));

            return states;
        });
    }

    static UUID removedState(byte[] data) {
        return read(data, buf -> buf.readUUID());
    }

    static Endpoint endpoint(String voiceHost, String serverHost, int serverPort) {
        if (voiceHost.isEmpty())
            return new Endpoint(serverHost, port(serverPort, voiceHost));

        if (voiceHost.chars().allMatch(Character::isDigit))
            return new Endpoint(serverHost, port(Integer.parseInt(voiceHost), voiceHost));

        try {
            URI uri = new URI("voicechat://" + voiceHost);

            if (uri.getHost() == null)
                throw new IllegalStateException("Voice chat server announced the voice host '" + voiceHost + "' without a host name");

            return new Endpoint(uri.getHost(), port(uri.getPort() < 0 ? serverPort : uri.getPort(), voiceHost));
        }
        catch (URISyntaxException error) {
            throw new IllegalStateException("Voice chat server announced the voice host '" + voiceHost + "', which is not host or host:port", error);
        }
    }

    static byte[] authenticate(Secret secret) {
        return seal(secret, AUTHENTICATE, buf -> {
            buf.writeUUID(secret.player());
            buf.writeBytes(secret.keyBytes());
        });
    }

    static byte[] connectionCheck(Secret secret) {
        return seal(secret, CONNECTION_CHECK, buf -> {
        });
    }

    static byte[] keepAlive(Secret secret) {
        return seal(secret, KEEP_ALIVE, buf -> {
        });
    }

    static byte[] ping(Secret secret, FriendlyByteBuf ping) {
        UUID id   = ping.readUUID();
        long time = ping.readLong();

        return seal(secret, PING, buf -> {
            buf.writeUUID(id);
            buf.writeLong(time);
        });
    }

    static byte[] mic(Secret secret, byte[] opus, long sequence) {
        return seal(secret, MIC, buf -> {
            buf.writeByteArray(opus);
            buf.writeLong(sequence);
            buf.writeBoolean(false);
        });
    }

    static @Nullable FriendlyByteBuf open(Secret secret, byte[] datagram, int length) {
        byte[] payload;

        try {
            FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(datagram, 0, length));

            if (buf.readByte() != MAGIC)
                return null;

            payload = buf.readByteArray(MAX_PAYLOAD);
        }
        catch (DecoderException | IndexOutOfBoundsException malformed) {
            return null;
        }

        if (payload.length <= IV_SIZE)
            return null;

        try {
            Cipher cipher = Cipher.getInstance(CIPHER);

            cipher.init(Cipher.DECRYPT_MODE, secret.key(), new GCMParameterSpec(TAG_BITS, payload, 0, IV_SIZE));

            return new FriendlyByteBuf(Unpooled.wrappedBuffer(cipher.doFinal(payload, IV_SIZE, payload.length - IV_SIZE)));
        }
        catch (AEADBadTagException forged) {
            return null;
        }
        catch (GeneralSecurityException error) {
            throw new IllegalStateException("Could not decrypt a voice chat packet", error);
        }
    }

    static Sound sound(byte type, FriendlyByteBuf buf) {
        UUID   channel  = buf.readUUID();
        UUID   sender   = buf.readUUID();
        Vec3   location = type == LOCATION_SOUND ? new Vec3(buf.readDouble(), buf.readDouble(), buf.readDouble()) : null;
        byte[] opus     = buf.readByteArray(MAX_OPUS_SIZE);
        long   sequence = buf.readLong();
        float  distance = type == GROUP_SOUND ? 0.0F : buf.readFloat();
        byte   flags    = buf.readByte();

        if ((flags & HAS_CATEGORY) != 0)
            buf.readUtf(MAX_CATEGORY);

        if (buf.forEachByte(ByteProcessor.FIND_NON_NUL) != -1)
            throw new IllegalStateException("Voice chat sound packet " + type + " has " + buf.readableBytes() + " bytes after its last field that are not zero padding");

        return new Sound(type, channel, sender, opus, sequence, distance, location);
    }

    static String hex(byte[] data) {
        return ByteBufUtil.hexDump(data);
    }

    private static State readState(FriendlyByteBuf buf) {
        boolean disabled     = buf.readBoolean();
        boolean disconnected = buf.readBoolean();
        UUID    player       = buf.readUUID();
        String  name         = buf.readUtf(MAX_NAME);

        if (buf.readBoolean())
            buf.readUUID();

        return new State(player, name, disabled, disconnected);
    }

    private static int port(int port, String voiceHost) {
        if (port < 1 || port > 65535)
            throw new IllegalStateException("Voice chat server announced port " + port + " (voice host '" + voiceHost + "')");

        return port;
    }

    private static byte[] seal(Secret secret, byte type, Consumer<FriendlyByteBuf> body) {
        byte[] iv = new byte[IV_SIZE];

        RANDOM.nextBytes(iv);

        byte[] plain = write(buf -> {
            buf.writeByte(type);
            body.accept(buf);
        });

        try {
            Cipher cipher = Cipher.getInstance(CIPHER);

            cipher.init(Cipher.ENCRYPT_MODE, secret.key(), new GCMParameterSpec(TAG_BITS, iv));

            byte[] sealed  = cipher.doFinal(plain);
            byte[] payload = new byte[IV_SIZE + sealed.length];

            System.arraycopy(iv, 0, payload, 0, IV_SIZE);
            System.arraycopy(sealed, 0, payload, IV_SIZE, sealed.length);

            return write(buf -> {
                buf.writeByte(MAGIC);
                buf.writeUUID(secret.player());
                buf.writeByteArray(payload);
            });
        }
        catch (GeneralSecurityException error) {
            throw new IllegalStateException("Could not encrypt a voice chat packet", error);
        }
    }

    private static byte[] write(Consumer<FriendlyByteBuf> body) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());

        body.accept(buf);

        byte[] bytes = new byte[buf.readableBytes()];

        buf.readBytes(bytes);

        return bytes;
    }

    private static <T> T read(byte[] data, Function<FriendlyByteBuf, T> reader) {
        FriendlyByteBuf buf    = new FriendlyByteBuf(Unpooled.wrappedBuffer(data));
        T               result = reader.apply(buf);

        if (buf.isReadable())
            throw new IllegalStateException(buf.readableBytes() + " unread bytes after the voice chat packet");

        return result;
    }

    enum Codec {
        VOIP,
        AUDIO,
        RESTRICTED_LOWDELAY
    }

    record Secret(SecretKeySpec key, byte[] keyBytes, int port, UUID player, Codec codec, int mtu, float distance, int keepAlive, String host) {
    }

    record State(UUID player, String name, boolean disabled, boolean disconnected) {
    }

    record Endpoint(String host, int port) {
    }

    record Sound(byte type, UUID channel, UUID sender, byte[] opus, long sequence, float distance, @Nullable Vec3 location) {
    }
}
