package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyBitSetCodec;
import io.netty.buffer.ByteBuf;
import java.util.BitSet;
import net.minecraft.network.codec.StreamCodec;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(targets = "net.minecraft.network.chat.FilterMask$Type")
public abstract class FilterMaskTypeMixin {

    @Redirect(method = "*", at = @At(value = "FIELD", target = "Lnet/minecraft/network/codec/ByteBufCodecs;BIT_SET:Lnet/minecraft/network/codec/StreamCodec;", opcode = Opcodes.GETSTATIC))
    private static StreamCodec<ByteBuf, BitSet> txversionspoof$legacyAwareMask() {
        return LegacyBitSetCodec.INSTANCE;
    }
}
