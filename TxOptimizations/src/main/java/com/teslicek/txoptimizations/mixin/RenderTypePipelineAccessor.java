package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(RenderType.class)
public interface RenderTypePipelineAccessor {

    @Accessor("nonOitPipeline")
    RenderPipeline txoptimizations$pipeline();
}
