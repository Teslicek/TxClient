package com.teslicek.txversionspoof;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.handler.codec.MessageToMessageDecoder;
import java.util.List;
import net.minecraft.network.protocol.PacketFlow;

public final class ClientboundTranslator extends MessageToMessageDecoder<ByteBuf> {

    public static final String NAME = "txversionspoof_clientbound";

    private final SpoofSession session;

    public ClientboundTranslator(SpoofSession session) {
        this.session = session;
    }

    @Override
    protected void decode(ChannelHandlerContext context, ByteBuf frame, List<Object> out) {
        FrameTranslator.translate(this.session, PacketFlow.CLIENTBOUND, context.alloc(), frame, out);
    }
}
