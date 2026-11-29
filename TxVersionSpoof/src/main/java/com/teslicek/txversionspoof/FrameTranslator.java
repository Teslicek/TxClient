package com.teslicek.txversionspoof;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.VarInt;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;

final class FrameTranslator {

    private static final String DUMP_DIRECTORY = "debug";

    private FrameTranslator() {
    }

    static void translate(SpoofSession session, PacketFlow flow, ByteBufAllocator allocator, ByteBuf frame, List<? super ByteBuf> out) {
        ConnectionProtocol protocol = session.protocol(flow);
        PacketTable        table    = session.tables().packets(protocol, flow);
        int                start    = frame.readerIndex();
        int                id       = VarInt.read(frame);
        Identifier         type     = flow == PacketFlow.CLIENTBOUND ? table.legacyType(id) : table.currentType(id);
        PacketRewriter     rewriter = Rewriters.get(flow, protocol, type);

        try {
            if (rewriter == null)
                out.add(renumber(allocator, frame, start, id, flow == PacketFlow.CLIENTBOUND ? table.currentId(type) : table.legacyId(type)));
            else
                rewrite(session, flow, protocol, allocator, type, frame, rewriter, out);
        } catch (RuntimeException exception) {
            Path dump = dump(flow, protocol, type, ByteBufUtil.getBytes(frame, start, frame.writerIndex() - start));

            throw new IllegalStateException("Failed to translate " + flow.id() + " " + protocol.id() + " packet " + type + " (" + exception + "), frame saved to " + dump, exception);
        }

        advance(session, flow, protocol, type);
    }

    private static Path dump(PacketFlow flow, ConnectionProtocol protocol, Identifier type, byte[] frame) {
        Path file = FabricLoader.getInstance().getGameDir().resolve(DUMP_DIRECTORY).resolve("txversionspoof-" + flow.id() + "-" + protocol.id() + "-" + type.getPath() + "-" + System.currentTimeMillis() + ".bin");

        try {
            Files.createDirectories(file.getParent());
            Files.write(file, frame);
        } catch (IOException exception) {
            throw new UncheckedIOException("Failed to save untranslatable frame to " + file, exception);
        }

        return file;
    }

    private static ByteBuf renumber(ByteBufAllocator allocator, ByteBuf frame, int start, int id, int target) {
        if (target == id)
            return frame.readerIndex(start).retain();

        ByteBuf result = allocator.buffer(VarInt.getByteSize(target) + frame.readableBytes());

        VarInt.write(result, target);
        result.writeBytes(frame);

        return result;
    }

    private static void rewrite(SpoofSession session, PacketFlow flow, ConnectionProtocol protocol, ByteBufAllocator allocator, Identifier type, ByteBuf frame, PacketRewriter rewriter, List<? super ByteBuf> out) {
        ByteBuf       body    = allocator.buffer();
        PacketContext context = new PacketContext(session, flow, protocol, allocator, type, frame, body);

        try {
            rewriter.rewrite(context);

            if (!context.cancelled())
                context.passthrough();
        } catch (RuntimeException exception) {
            body.release();
            context.before().forEach(ByteBuf::release);
            context.after().forEach(ByteBuf::release);
            throw exception;
        }

        out.addAll(context.before());

        if (context.cancelled()) {
            body.release();
            out.addAll(context.after());
            return;
        }

        int     target = context.targetId(context.type());
        ByteBuf result = allocator.buffer(VarInt.getByteSize(target) + body.readableBytes());

        VarInt.write(result, target);
        result.writeBytes(body);
        body.release();
        out.add(result);
        out.addAll(context.after());
    }

    private static void advance(SpoofSession session, PacketFlow flow, ConnectionProtocol protocol, Identifier type) {
        String name = type.toString();

        ConnectionProtocol next = switch (protocol) {
            case LOGIN -> name.equals(flow == PacketFlow.CLIENTBOUND ? "minecraft:login_finished" : "minecraft:login_acknowledged") ? ConnectionProtocol.CONFIGURATION : protocol;
            case CONFIGURATION -> name.equals("minecraft:finish_configuration") ? ConnectionProtocol.PLAY : protocol;
            case PLAY -> name.equals(flow == PacketFlow.CLIENTBOUND ? "minecraft:start_configuration" : "minecraft:configuration_acknowledged") ? ConnectionProtocol.CONFIGURATION : protocol;
            case HANDSHAKING, STATUS -> protocol;
        };

        if (next != protocol)
            session.setProtocol(flow, next);
    }
}
