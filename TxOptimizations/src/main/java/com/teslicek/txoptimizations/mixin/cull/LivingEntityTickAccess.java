package com.teslicek.txoptimizations.mixin.cull;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(LivingEntity.class)
public interface LivingEntityTickAccess {

    @Accessor("swingState")
    LivingEntity.SwingState txoptimizations$getSwingState();

    @Invoker("tickDeath")
    void txoptimizations$tickDeath();

    @Invoker("tickEffects")
    void txoptimizations$tickEffects();

    @Invoker("refreshDirtyAttributes")
    void txoptimizations$refreshDirtyAttributes();
}
