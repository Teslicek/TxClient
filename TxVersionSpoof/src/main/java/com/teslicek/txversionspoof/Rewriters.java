package com.teslicek.txversionspoof;

import com.teslicek.txversionspoof.rewrite.ConfigurationRewriters;
import com.teslicek.txversionspoof.rewrite.ContentRewriters;
import com.teslicek.txversionspoof.rewrite.EntityRewriters;
import com.teslicek.txversionspoof.rewrite.HandshakeRewriters;
import com.teslicek.txversionspoof.rewrite.ServerboundRewriters;
import com.teslicek.txversionspoof.rewrite.WorldRewriters;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class Rewriters {

    private static final Rewriters INSTANCE = create();

    private final Map<String, PacketRewriter> rewriters = new HashMap<>();

    private Rewriters() {
    }

    public void clientbound(ConnectionProtocol protocol, String type, PacketRewriter rewriter) {
        this.register(PacketFlow.CLIENTBOUND, protocol, Identifier.parse(type), rewriter);
    }

    public void serverbound(ConnectionProtocol protocol, String type, PacketRewriter rewriter) {
        this.register(PacketFlow.SERVERBOUND, protocol, Identifier.parse(type), rewriter);
    }

    private void register(PacketFlow flow, ConnectionProtocol protocol, Identifier type, PacketRewriter rewriter) {
        if (this.rewriters.putIfAbsent(key(flow, protocol, type), rewriter) != null)
            throw new IllegalStateException("Duplicate " + flow.id() + " " + protocol.id() + " rewriter for " + type);
    }

    static @Nullable PacketRewriter get(PacketFlow flow, ConnectionProtocol protocol, Identifier type) {
        return INSTANCE.rewriters.get(key(flow, protocol, type));
    }

    private static String key(PacketFlow flow, ConnectionProtocol protocol, Identifier type) {
        return flow.id() + " " + protocol.id() + " " + type;
    }

    private static Rewriters create() {
        Rewriters rewriters = new Rewriters();

        HandshakeRewriters.register(rewriters);
        ConfigurationRewriters.register(rewriters);
        EntityRewriters.register(rewriters);
        WorldRewriters.register(rewriters);
        ContentRewriters.register(rewriters);
        ServerboundRewriters.register(rewriters);

        return rewriters;
    }
}
