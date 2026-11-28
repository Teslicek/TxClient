package com.teslicek.txmods.mixin;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LivingEntity.class)
public interface LivingEntityJumpDelayAccessor {

    @Accessor("noJumpDelay")
    int txmods$getNoJumpDelay();
}
