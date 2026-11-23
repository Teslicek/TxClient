package com.teslicek.txmods.pingequalizer;

import com.mojang.logging.LogUtils;
import com.teslicek.txmods.TxModsConfig;
import com.teslicek.txmods.mixin.ConnectionAccess;
import io.netty.channel.Channel;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOption;
import io.netty.channel.ChannelPipeline;
import io.netty.channel.ChannelPromise;
import io.netty.channel.socket.ChannelInputShutdownEvent;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongConsumer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket;
import net.minecraft.util.Util;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;

public final class PingEqualizer extends ChannelDuplexHandler {

    private static final Logger LOGGER         = LogUtils.getLogger();
    private static final String NAME           = "txmods_ping_equalizer";
    private static final long   PROBE_INTERVAL = TimeUnit.MILLISECONDS.toNanos(250);
    private static final long   PROBE_TIMEOUT  = TimeUnit.SECONDS.toNanos(2);
    private static final int    WINDOW         = 15;

    private final Lane<Object>           inbound  = new Lane<>();
    private final Lane<Write>            outbound = new Lane<>();
    private final long[]                 samples  = new long[WINDOW];
    private final AtomicReference<Probe> probe    = new AtomicReference<>(new Probe(Util.getMillis(), Util.getNanos() - PROBE_INTERVAL, false));

    private volatile long         targetNanos;
    private ChannelHandlerContext context;
    private long                  baseNanos;
    private int                   sampleCount;
    private int                   sampleIndex;
    private boolean               warned;

    private PingEqualizer() {
    }

    public static void tick(ClientPacketListener listener) {
        Connection connection = listener.getConnection();

        if (connection.isMemoryConnection() || !connection.isConnected())
            return;

        long            target    = TimeUnit.MILLISECONDS.toNanos(TxModsConfig.pingTarget());
        ChannelPipeline pipeline  = channel(connection).pipeline();
        PingEqualizer   equalizer = pipeline.get(PingEqualizer.class);

        if (equalizer == null) {
            if (target == 0)
                return;

            equalizer = new PingEqualizer();
            pipeline.addFirst(NAME, equalizer);
        }

        equalizer.targetNanos = target;

        if (target > 0)
            equalizer.probe(listener);
    }

    public static void pong(ClientPacketListener listener, long time) {
        PingEqualizer equalizer = channel(listener.getConnection()).pipeline().get(PingEqualizer.class);

        if (equalizer != null)
            equalizer.answer(time);
    }

    @Override
    public void handlerAdded(ChannelHandlerContext ctx) {
        Channel channel = ctx.channel();

        if (!channel.config().setOption(ChannelOption.ALLOW_HALF_CLOSURE, true))
            throw new IllegalStateException("TxMods ping equalizer needs half-closed connections, which " + channel.getClass().getName() + " does not support");

        this.context = ctx;
    }

    @Override
    public void handlerRemoved(ChannelHandlerContext ctx) {
        this.releaseInbound(Long.MAX_VALUE);
        this.releaseOutbound(Long.MAX_VALUE);
    }

    @Override
    public void channelRead(ChannelHandlerContext ctx, Object message) {
        this.delayInbound(message);
    }

    @Override
    public void channelReadComplete(ChannelHandlerContext ctx) {
        if (this.inbound.isEmpty())
            ctx.fireChannelReadComplete();
    }

    @Override
    public void userEventTriggered(ChannelHandlerContext ctx, Object event) {
        if (event instanceof ChannelInputShutdownEvent) {
            this.delayInbound(event);
            return;
        }

        ctx.fireUserEventTriggered(event);
    }

    @Override
    public void exceptionCaught(ChannelHandlerContext ctx, Throwable cause) {
        this.delayInbound(new Failure(cause));
    }

    @Override
    public void channelInactive(ChannelHandlerContext ctx) {
        this.releaseInbound(Long.MAX_VALUE);
        this.releaseOutbound(Long.MAX_VALUE);
        ctx.fireChannelInactive();
    }

    @Override
    public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) {
        long delay = this.delayNanos() / 2;

        if (this.outbound.passes(delay)) {
            ctx.write(message, promise);
            return;
        }

        this.outbound.add(new Write(message, promise), delay);
        this.outbound.schedule(ctx, this::releaseOutbound);
    }

    @Override
    public void close(ChannelHandlerContext ctx, ChannelPromise promise) {
        this.releaseOutbound(Long.MAX_VALUE);
        ctx.close(promise);
    }

    private void probe(ClientPacketListener listener) {
        Probe last = this.probe.get();
        long  now  = Util.getNanos();

        if (now - last.sentNanos() < (last.waiting() ? PROBE_TIMEOUT : PROBE_INTERVAL))
            return;

        if (last.waiting() && !this.warned) {
            this.warned = true;
            LOGGER.warn("TxMods ping equalizer got no pong within {} ms; the server may not answer ping requests", TimeUnit.NANOSECONDS.toMillis(PROBE_TIMEOUT));
        }

        Probe next = new Probe(Util.getMillis(), now, true);

        this.probe.set(next);
        listener.send(new ServerboundPingRequestPacket(next.millis()));
    }

    private void answer(long time) {
        long  now  = Util.getNanos();
        Probe sent = this.probe.get();

        if (!sent.waiting() || sent.millis() != time)
            return;

        if (!this.probe.compareAndSet(sent, new Probe(sent.millis(), sent.sentNanos(), false)))
            return;

        this.sample(now - sent.sentNanos() - this.delayNanos());
    }

    private void sample(long base) {
        this.samples[this.sampleIndex] = base;
        this.sampleIndex               = (this.sampleIndex + 1) % WINDOW;
        this.sampleCount               = Math.min(this.sampleCount + 1, WINDOW);

        long[] sorted = Arrays.copyOf(this.samples, this.sampleCount);

        Arrays.sort(sorted);
        this.baseNanos = sorted[sorted.length / 2];
    }

    private long delayNanos() {
        if (this.sampleCount == 0)
            return 0;

        return Math.max(0, this.targetNanos - this.baseNanos);
    }

    private void delayInbound(Object event) {
        long delay = this.delayNanos();
        long late  = delay - delay / 2;

        if (this.inbound.passes(late)) {
            this.deliver(event);
            return;
        }

        this.inbound.add(event, late);
        this.inbound.schedule(this.context, this::releaseInbound);
    }

    private void releaseInbound(long now) {
        boolean released = false;

        for (Object event = this.inbound.poll(now); event != null; event = this.inbound.poll(now)) {
            this.deliver(event);
            released = true;
        }

        if (released)
            this.context.fireChannelReadComplete();

        this.inbound.schedule(this.context, this::releaseInbound);
    }

    private void releaseOutbound(long now) {
        boolean released = false;

        for (Write write = this.outbound.poll(now); write != null; write = this.outbound.poll(now)) {
            this.context.write(write.message(), write.promise());
            released = true;
        }

        if (released)
            this.context.flush();

        this.outbound.schedule(this.context, this::releaseOutbound);
    }

    private void deliver(Object event) {
        if (event instanceof Failure failure)
            this.context.fireExceptionCaught(failure.cause());
        else if (event instanceof ChannelInputShutdownEvent)
            this.context.close();
        else
            this.context.fireChannelRead(event);
    }

    private static Channel channel(Connection connection) {
        return ((ConnectionAccess) connection).txmods$channel();
    }

    private record Probe(long millis, long sentNanos, boolean waiting) {
    }

    private record Write(Object message, ChannelPromise promise) {
    }

    private record Failure(Throwable cause) {
    }

    private record Pending<T>(T event, long at) {
    }

    private static final class Lane<T> {

        private final ArrayDeque<Pending<T>> queue     = new ArrayDeque<>();
        private long                         last      = Long.MIN_VALUE;
        private boolean                      scheduled;

        private boolean isEmpty() {
            return this.queue.isEmpty();
        }

        private boolean passes(long delay) {
            return delay == 0 && this.queue.isEmpty();
        }

        private void add(T event, long delay) {
            this.last = Math.max(System.nanoTime() + delay, this.last);
            this.queue.addLast(new Pending<>(event, this.last));
        }

        private @Nullable T poll(long now) {
            Pending<T> first = this.queue.peekFirst();

            if (first == null || first.at() > now)
                return null;

            this.queue.pollFirst();

            return first.event();
        }

        private void schedule(ChannelHandlerContext context, LongConsumer release) {
            if (this.scheduled || this.queue.isEmpty())
                return;

            this.scheduled = true;
            context.executor().schedule(() -> {
                this.scheduled = false;
                release.accept(System.nanoTime());
            }, this.queue.getFirst().at() - System.nanoTime(), TimeUnit.NANOSECONDS);
        }
    }
}
