package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import com.teslicek.txversionspoof.LegacyVersion;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;

public final class LegacyTags {

    private LegacyTags() {
    }

    public static <T> StreamCodec<RegistryFriendlyByteBuf, HolderSet<T>> tag(ResourceKey<? extends Registry<T>> registry) {
        return StreamCodec.of(
            (output, set) -> Identifier.STREAM_CODEC.encode(output, set.unwrapKey().orElseThrow(() -> new EncoderException(LegacyVersion.NAME + " only accepts tags for " + registry.identifier())).location()),
            input -> input.registryAccess().lookupOrThrow(registry).getOrThrow(TagKey.create(registry, Identifier.STREAM_CODEC.decode(input)))
        );
    }

    public static <T> StreamCodec<RegistryFriendlyByteBuf, HolderSet<T>> tagWhenLegacy(StreamCodec<RegistryFriendlyByteBuf, HolderSet<T>> current, ResourceKey<? extends Registry<T>> registry) {
        StreamCodec<RegistryFriendlyByteBuf, HolderSet<T>> legacy = tag(registry);

        return new StreamCodec<>() {
            @Override
            public HolderSet<T> decode(RegistryFriendlyByteBuf input) {
                return LegacyRegistryAccess.isLegacy(input) ? legacy.decode(input) : current.decode(input);
            }

            @Override
            public void encode(RegistryFriendlyByteBuf output, HolderSet<T> set) {
                if (LegacyRegistryAccess.isLegacy(output))
                    legacy.encode(output, set);
                else
                    current.encode(output, set);
            }
        };
    }
}
