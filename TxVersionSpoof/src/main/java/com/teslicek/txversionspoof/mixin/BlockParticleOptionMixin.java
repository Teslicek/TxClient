package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyBlockStateCodec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.IdMap;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BlockParticleOption.class)
public abstract class BlockParticleOptionMixin {

    @Redirect(method = "streamCodec", at = @At(value = "INVOKE", target = "Lnet/minecraft/network/codec/ByteBufCodecs;idMapper(Lnet/minecraft/core/IdMap;)Lnet/minecraft/network/codec/StreamCodec;"))
    private static StreamCodec<ByteBuf, BlockState> txversionspoof$legacyAwareStates(IdMap<BlockState> states) {
        return LegacyBlockStateCodec.INSTANCE;
    }
}
