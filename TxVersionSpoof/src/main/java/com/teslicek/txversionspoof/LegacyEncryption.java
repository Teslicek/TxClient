package com.teslicek.txversionspoof;

import com.mojang.logging.LogUtils;
import com.teslicek.txversionspoof.mixin.ClientHandshakePacketListenerImplAccessor;
import com.teslicek.txversionspoof.mixin.ConnectionAccessor;
import io.netty.buffer.ByteBuf;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.IvParameterSpec;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.Connection;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.PacketListener;
import net.minecraft.network.VarInt;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import net.minecraft.util.crypto.CryptException;
import net.minecraft.util.crypto.StreamCryptoUtils;
import org.slf4j.Logger;

public final class LegacyEncryption {

    private static final Logger     LOGGER           = LogUtils.getLogger();
    private static final Identifier KEY              = Identifier.withDefaultNamespace("key");
    private static final Component  AUTHORIZING      = Component.translatable("connect.authorizing");
    private static final Component  ENCRYPTING       = Component.translatable("connect.encrypting");
    private static final String     SECRET_ALGORITHM = "AES";
    private static final int        SECRET_BITS      = 128;
    private static final String     KEY_ALGORITHM    = "RSA";
    private static final String     DIGEST_ALGORITHM = "SHA-1";
    private static final int        HEX              = 16;

    private LegacyEncryption() {
    }

    public static void start(SpoofSession session, String serverId, byte[] publicKey, byte[] challenge, boolean authenticate) {
        Connection                                connection = session.connection();
        ClientHandshakePacketListenerImplAccessor listener   = listener(connection);

        listener.txversionspoof$updateStatus().accept(AUTHORIZING);

        SecretKey secret;
        String    digest;
        byte[]    encryptedSecret;
        byte[]    encryptedChallenge;
        Cipher    decrypt;
        Cipher    encrypt;

        try {
            PublicKey     key       = KeyFactory.getInstance(KEY_ALGORITHM).generatePublic(new X509EncodedKeySpec(publicKey));
            KeyGenerator  generator = KeyGenerator.getInstance(SECRET_ALGORITHM);
            MessageDigest sha1      = MessageDigest.getInstance(DIGEST_ALGORITHM);

            generator.init(SECRET_BITS);
            secret = generator.generateKey();
            sha1.update(serverId.getBytes(StandardCharsets.ISO_8859_1));
            sha1.update(secret.getEncoded());
            sha1.update(key.getEncoded());
            digest             = new BigInteger(sha1.digest()).toString(HEX);
            encryptedSecret    = encryptWith(key, secret.getEncoded());
            encryptedChallenge = encryptWith(key, challenge);
            decrypt            = StreamCryptoUtils.getCipher(Cipher.DECRYPT_MODE, secret, new IvParameterSpec(secret.getEncoded()));
            encrypt            = StreamCryptoUtils.getCipher(Cipher.ENCRYPT_MODE, secret, new IvParameterSpec(secret.getEncoded()));
        } catch (GeneralSecurityException | CryptException exception) {
            throw new IllegalStateException("Failed to answer the " + LegacyVersion.NAME + " encryption request", exception);
        }

        if (!authenticate) {
            sendKey(session, listener, encryptedSecret, encryptedChallenge, decrypt, encrypt);
            return;
        }

        Util.ioPool().execute(() -> {
            Component error = listener.txversionspoof$authenticateServer(digest);

            if (error != null) {
                ServerData server = listener.txversionspoof$serverData();

                if (server == null || !server.isLan()) {
                    connection.disconnect(error);
                    return;
                }

                LOGGER.warn("Authentication failed: {}", error.getString());
            }

            sendKey(session, listener, encryptedSecret, encryptedChallenge, decrypt, encrypt);
        });
    }

    private static void sendKey(SpoofSession session, ClientHandshakePacketListenerImplAccessor listener, byte[] encryptedSecret, byte[] encryptedChallenge, Cipher decrypt, Cipher encrypt) {
        Connection            connection  = session.connection();
        Channel               channel     = ((ConnectionAccessor) connection).txversionspoof$channel();
        ChannelHandlerContext serverbound = channel.pipeline().context(ServerboundTranslator.NAME);

        if (serverbound == null)
            throw new IllegalStateException("Connection pipeline has no " + ServerboundTranslator.NAME + ": " + channel.pipeline().names());

        ByteBuf         frame  = serverbound.alloc().buffer();
        FriendlyByteBuf packet = new FriendlyByteBuf(frame);

        VarInt.write(frame, session.tables().packets(ConnectionProtocol.LOGIN, PacketFlow.SERVERBOUND).legacyId(KEY));
        packet.writeByteArray(encryptedSecret);
        packet.writeByteArray(encryptedChallenge);
        listener.txversionspoof$updateStatus().accept(ENCRYPTING);
        serverbound.writeAndFlush(frame).addListener(future -> {
            if (!future.isSuccess()) {
                channel.pipeline().fireExceptionCaught(future.cause());
                return;
            }

            connection.setEncryptionKey(decrypt, encrypt);
            session.setEncrypted(true);
        });
    }

    private static byte[] encryptWith(PublicKey key, byte[] data) throws GeneralSecurityException {
        Cipher cipher = Cipher.getInstance(KEY_ALGORITHM);

        cipher.init(Cipher.ENCRYPT_MODE, key);

        return cipher.doFinal(data);
    }

    private static ClientHandshakePacketListenerImplAccessor listener(Connection connection) {
        PacketListener listener = connection.getPacketListener();

        if (!(listener instanceof ClientHandshakePacketListenerImplAccessor handshake))
            throw new IllegalStateException(LegacyVersion.NAME + " encryption needs the vanilla login listener, the connection has " + listener);

        return handshake;
    }
}
