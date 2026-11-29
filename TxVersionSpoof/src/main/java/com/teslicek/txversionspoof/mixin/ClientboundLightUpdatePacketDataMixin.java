package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyBitSetCodec;
import io.netty.buffer.ByteBuf;
import java.util.BitSet;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.game.ClientboundLightUpdatePacketData;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(ClientboundLightUpdatePacketData.class)
public abstract class ClientboundLightUpdatePacketDataMixin {

    @Redirect(method = "<clinit>", at = @At(value = "FIELD", target = "Lnet/minecraft/network/codec/ByteBufCodecs;BIT_SET:Lnet/minecraft/network/codec/StreamCodec;", opcode = Opcodes.GETSTATIC), require = 4)
    private static StreamCodec<ByteBuf, BitSet> txversionspoof$legacyAwareMasks() {
        return LegacyBitSetCodec.INSTANCE;
    }
}
