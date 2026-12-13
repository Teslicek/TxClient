package com.teslicek.txoptimizations.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.teslicek.txoptimizations.BlockEntityLight;
import com.teslicek.txoptimizations.CachedEntityLight;
import com.teslicek.txoptimizations.RenderThreadStack;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererLightCacheMixin {

    @WrapOperation(method = {"getSkyLightLevel", "getBlockLightLevel"}, at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;getBrightness(Lnet/minecraft/world/level/LightLayer;Lnet/minecraft/core/BlockPos;)I"), require = 2)
    private int txoptimizations$cachedBrightness(Level level, LightLayer layer, BlockPos pos, Operation<Integer> original, @Local(argsOnly = true) Entity entity) {
        if (!RenderThreadStack.isMain() || !BlockEntityLight.cacheable(level))
            return original.call(level, layer, pos);

        CachedEntityLight cache      = (CachedEntityLight) entity;
        long              position   = pos.asLong();
        int               generation = BlockEntityLight.generation();
        int               brightness = cache.txoptimizations$cachedBrightness(layer, position, generation);

        if (brightness != BlockEntityLight.NOT_CACHED)
            return brightness;

        brightness = original.call(level, layer, pos);
        cache.txoptimizations$cacheBrightness(layer, position, generation, brightness);

        return brightness;
    }
}
