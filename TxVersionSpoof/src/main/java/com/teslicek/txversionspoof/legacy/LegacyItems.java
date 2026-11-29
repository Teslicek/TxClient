package com.teslicek.txversionspoof.legacy;

import com.teslicek.txversionspoof.LegacyRegistryAccess;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

public final class LegacyItems {

    public static final StreamCodec<RegistryFriendlyByteBuf, ItemStack> STACK          = StreamCodec.of(LegacyItems::writeStack, LegacyItems::readStack);
    public static final StreamCodec<RegistryFriendlyByteBuf, ItemStack> OPTIONAL_STACK = StreamCodec.of(LegacyItems::writeOptionalStack, LegacyItems::readOptionalStack);

    private LegacyItems() {
    }

    public static StreamCodec<RegistryFriendlyByteBuf, ItemStackTemplate> template(StreamCodec<RegistryFriendlyByteBuf, ItemStackTemplate> current) {
        return new StreamCodec<>() {
            @Override
            public ItemStackTemplate decode(RegistryFriendlyByteBuf input) {
                if (!LegacyRegistryAccess.isLegacy(input))
                    return current.decode(input);

                int count = readCount(input);

                return new ItemStackTemplate(Item.STREAM_CODEC.decode(input), count, DataComponentPatch.STREAM_CODEC.decode(input));
            }

            @Override
            public void encode(RegistryFriendlyByteBuf output, ItemStackTemplate template) {
                if (!LegacyRegistryAccess.isLegacy(output)) {
                    current.encode(output, template);
                    return;
                }

                output.writeVarInt(template.count());
                Item.STREAM_CODEC.encode(output, template.item());
                DataComponentPatch.STREAM_CODEC.encode(output, template.components());
            }
        };
    }

    private static ItemStack readStack(RegistryFriendlyByteBuf input) {
        int count = readCount(input);

        return new ItemStack(Item.STREAM_CODEC.decode(input), count, DataComponentPatch.STREAM_CODEC.decode(input));
    }

    private static ItemStack readOptionalStack(RegistryFriendlyByteBuf input) {
        int count = input.readVarInt();

        if (count <= 0)
            return ItemStack.EMPTY;

        return new ItemStack(Item.STREAM_CODEC.decode(input), count, DataComponentPatch.STREAM_CODEC.decode(input));
    }

    private static void writeStack(RegistryFriendlyByteBuf output, ItemStack stack) {
        if (stack.isEmpty())
            throw new EncoderException("Empty ItemStack not allowed");

        writeOptionalStack(output, stack);
    }

    private static void writeOptionalStack(RegistryFriendlyByteBuf output, ItemStack stack) {
        if (stack.isEmpty()) {
            output.writeVarInt(0);
            return;
        }

        output.writeVarInt(stack.getCount());
        Item.STREAM_CODEC.encode(output, stack.typeHolder());
        DataComponentPatch.STREAM_CODEC.encode(output, stack.getComponentsPatch());
    }

    private static int readCount(RegistryFriendlyByteBuf input) {
        int count = input.readVarInt();

        if (count <= 0)
            throw new DecoderException("Empty ItemStack not allowed");

        return count;
    }
}
