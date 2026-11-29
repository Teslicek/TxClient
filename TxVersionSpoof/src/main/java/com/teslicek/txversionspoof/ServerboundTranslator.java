package com.teslicek.txversionspoof;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.protocol.PacketFlow;

public final class ServerboundTranslator extends ChannelOutboundHandlerAdapter {

    public static final String NAME = "txversionspoof_serverbound";

    private final SpoofSession session;

    public ServerboundTranslator(SpoofSession session) {
        this.session = session;
    }

    @Override
    public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
        if (!(message instanceof ByteBuf frame)) {
            context.write(message, promise);
            return;
        }

        List<ByteBuf> frames = new ArrayList<>();

        try {
            FrameTranslator.translate(this.session, PacketFlow.SERVERBOUND, context.alloc(), frame, frames);
        } catch (RuntimeException exception) {
            frames.forEach(ByteBuf::release);
            promise.setFailure(exception);
            return;
        } finally {
            frame.release();
        }

        if (frames.isEmpty()) {
            promise.setSuccess();
            return;
        }

        for (int index = 0; index < frames.size() - 1; index ++)
            context.write(frames.get(index), context.voidPromise());

        context.write(frames.getLast(), promise);
    }
}
