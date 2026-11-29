package com.teslicek.txversionspoof.rewrite;

import com.google.gson.JsonElement;
import com.mojang.serialization.Codec;
import com.mojang.serialization.JsonOps;
import io.netty.buffer.Unpooled;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Optional;
import java.util.function.BiConsumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.RegistrySynchronization;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.configuration.ClientboundRegistryDataPacket;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.resources.RegistryOps;

public final class RegistryReplay {

    private RegistryReplay() {
    }

    public static int replay(Path dump, BiConsumer<JsonElement, JsonElement> diff) throws IOException {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.wrappedBuffer(Files.readAllBytes(dump)));

        buffer.readVarInt();

        ClientboundRegistryDataPacket      packet      = ClientboundRegistryDataPacket.STREAM_CODEC.decode(buffer);
        RegistryDataLoader.RegistryData<?> data        = RegistryDataLoader.SYNCHRONIZED_REGISTRIES.stream().filter(registry -> registry.key().equals(packet.registry())).findFirst().orElseThrow();
        RegistryOps<Tag>                   nbt         = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY).createSerializationContext(NbtOps.INSTANCE);
        RegistryOps<JsonElement>           json        = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY).createSerializationContext(JsonOps.INSTANCE);
        int                                differences = 0;

        if (buffer.isReadable())
            throw new IllegalStateException(buffer.readableBytes() + " trailing bytes in " + dump);

        System.out.println("[harness] replaying " + packet.entries().size() + " " + packet.registry().identifier() + " entries");

        for (RegistrySynchronization.PackedRegistryEntry entry : packet.entries()) {
            RegistrySynchronization.PackedRegistryEntry upgraded = LegacyRegistryData.upgrade(packet.registry(), entry, new HashSet<>());
            Optional<CompoundTag>                       vanilla  = VanillaData.element(packet.registry(), entry.id());
            JsonElement                                 actual   = normalize(data.elementCodec(), nbt, json, upgraded.data().orElseThrow());

            if (vanilla.isEmpty()) {
                System.out.println("[harness] replay " + entry.id() + " has no 26.3 vanilla entry, parsed fine");
                continue;
            }

            JsonElement wanted = normalize(data.elementCodec(), nbt, json, vanilla.get());

            if (wanted.equals(actual))
                continue;

            differences ++;
            System.out.println("[harness] replay " + entry.id() + " differs from 26.3 vanilla");
            diff.accept(wanted, actual);
        }

        return differences;
    }

    private static <T> JsonElement normalize(Codec<T> codec, RegistryOps<Tag> nbt, RegistryOps<JsonElement> json, Tag tag) {
        return codec.encodeStart(json, codec.parse(nbt, tag).getOrThrow()).getOrThrow();
    }
}
