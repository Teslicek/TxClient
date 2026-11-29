package com.teslicek.txversionspoof.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(ClientLevel.class)
public interface ClientLevelInvoker {

    @Invoker("playBreakingSound")
    void txversionspoof$playBreakingSound(BlockPos pos, BlockState state);
}
