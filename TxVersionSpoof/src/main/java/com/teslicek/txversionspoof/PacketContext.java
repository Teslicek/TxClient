package com.teslicek.txversionspoof;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;

public final class PacketContext {

    private final SpoofSession            session;
    private final PacketFlow              flow;
    private final ConnectionProtocol      protocol;
    private final ByteBufAllocator        allocator;
    private final RegistryFriendlyByteBuf input;
    private final RegistryFriendlyByteBuf output;
    private final List<ByteBuf>           before = new ArrayList<>();
    private final List<ByteBuf>           after  = new ArrayList<>();
    private Identifier                    type;
    private boolean                       cancelled;

    PacketContext(SpoofSession session, PacketFlow flow, ConnectionProtocol protocol, ByteBufAllocator allocator, Identifier type, ByteBuf input, ByteBuf output) {
        this.session   = session;
        this.flow      = flow;
        this.protocol  = protocol;
        this.allocator = allocator;
        this.type      = type;
        this.input     = new RegistryFriendlyByteBuf(input, session.registriesOrEmpty());
        this.output    = new RegistryFriendlyByteBuf(output, session.registriesOrEmpty());
    }

    public SpoofSession session() {
        return this.session;
    }

    public RegistryFriendlyByteBuf input() {
        return this.input;
    }

    public RegistryFriendlyByteBuf output() {
        return this.output;
    }

    public Identifier type() {
        return this.type;
    }

    public void retype(String type) {
        this.type = Identifier.parse(type);
    }

    public void cancel() {
        this.cancelled = true;
    }

    public boolean cancelled() {
        return this.cancelled;
    }

    public void sendBefore(String type, Consumer<RegistryFriendlyByteBuf> writer) {
        this.before.add(this.frame(type, writer));
    }

    public void sendAfter(String type, Consumer<RegistryFriendlyByteBuf> writer) {
        this.after.add(this.frame(type, writer));
    }

    public void passthrough() {
        this.output.writeBytes(this.input);
    }

    List<ByteBuf> before() {
        return this.before;
    }

    List<ByteBuf> after() {
        return this.after;
    }

    private ByteBuf frame(String type, Consumer<RegistryFriendlyByteBuf> writer) {
        ByteBuf frame = this.allocator.buffer();

        try {
            RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(frame, this.session.registriesOrEmpty());

            buffer.writeVarInt(this.targetId(Identifier.parse(type)));
            writer.accept(buffer);
        } catch (RuntimeException exception) {
            frame.release();
            throw exception;
        }

        return frame;
    }

    int targetId(Identifier type) {
        PacketTable table = this.session.tables().packets(this.protocol, this.flow);

        return this.flow == PacketFlow.CLIENTBOUND ? table.currentId(type) : table.legacyId(type);
    }
}
