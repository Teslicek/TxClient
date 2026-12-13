package com.teslicek.txoptimizations.mixin.cull;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.monster.Shulker;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Shulker.class)
public interface ShulkerTickAccess {

    @Invoker("updatePeekAmount")
    boolean txoptimizations$updatePeekAmount();

    @Invoker("onPeekAmountChange")
    void txoptimizations$onPeekAmountChange();

    @Accessor("clientSideTeleportInterpolation")
    int txoptimizations$getClientSideTeleportInterpolation();

    @Accessor("clientSideTeleportInterpolation")
    void txoptimizations$setClientSideTeleportInterpolation(int interpolation);

    @Accessor("clientOldAttachPosition")
    void txoptimizations$setClientOldAttachPosition(@Nullable BlockPos position);
}
