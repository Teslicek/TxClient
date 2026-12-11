package com.teslicek.txversionspoof.mixin;

import com.teslicek.txversionspoof.legacy.LegacyBlockStateCodec;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.level.block.state.BlockState;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(BlockParticleOption.class)
public abstract class BlockParticleOptionMixin {

    @Redirect(method = "streamCodec", at = @At(value = "FIELD", target = "Lnet/minecraft/world/level/block/Block;BLOCK_STATE_REGISTRY_STREAM_CODEC:Lnet/minecraft/network/codec/StreamCodec;", opcode = Opcodes.GETSTATIC))
    private static StreamCodec<RegistryFriendlyByteBuf, BlockState> txversionspoof$legacyAwareStates() {
        return LegacyBlockStateCodec.INSTANCE;
    }
}
