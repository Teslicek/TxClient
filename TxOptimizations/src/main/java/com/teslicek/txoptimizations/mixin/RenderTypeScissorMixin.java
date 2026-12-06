package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.systems.ScissorState;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RenderType.class)
public abstract class RenderTypeScissorMixin {

    @Unique
    private static volatile ScissorState txoptimizations$lastScissor;

    @WrapOperation(method = "prepare", at = @At(value = "NEW", target = "(Lcom/mojang/blaze3d/systems/ScissorState;)Lcom/mojang/blaze3d/systems/ScissorState;"), require = 1)
    private ScissorState txoptimizations$shareScissor(ScissorState current, Operation<ScissorState> original) {
        ScissorState last = txoptimizations$lastScissor;

        if (last != null && last.equals(current))
            return last;

        ScissorState copy = original.call(current);

        txoptimizations$lastScissor = copy;

        return copy;
    }
}
