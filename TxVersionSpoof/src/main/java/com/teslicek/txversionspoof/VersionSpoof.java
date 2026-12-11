package com.teslicek.txversionspoof;

import com.teslicek.txversionspoof.mixin.ConnectionAccessor;
import io.netty.channel.Channel;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPipeline;
import io.netty.handler.flow.FlowControlHandler;
import net.minecraft.network.Connection;

public final class VersionSpoof {

    private static final String PREPENDER = "prepender";

    private VersionSpoof() {
    }

    public static boolean active(Connection connection) {
        return SpoofSession.of(((ConnectionAccessor) connection).txversionspoof$channel()) != null;
    }

    public static void install(Connection connection) {
        Channel               channel     = ((ConnectionAccessor) connection).txversionspoof$channel();
        SpoofSession          session     = new SpoofSession(connection);
        ChannelPipeline       pipeline    = channel.pipeline();
        ChannelHandlerContext flowControl = pipeline.context(FlowControlHandler.class);

        if (flowControl == null)
            throw new IllegalStateException("Connection pipeline has no flow control handler: " + pipeline.names());

        if (pipeline.context(PREPENDER) == null)
            throw new IllegalStateException("Connection pipeline has no " + PREPENDER + ": " + pipeline.names());

        session.attach(channel);
        pipeline.addAfter(flowControl.name(), ClientboundTranslator.NAME, new ClientboundTranslator(session));
        pipeline.addAfter(PREPENDER, ServerboundTranslator.NAME, new ServerboundTranslator(session));
    }
}
