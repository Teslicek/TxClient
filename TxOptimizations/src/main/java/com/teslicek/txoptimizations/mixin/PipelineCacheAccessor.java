package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import java.util.Map;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(PipelineCache.class)
public interface PipelineCacheAccessor {

    @Accessor("cache")
    Map<PipelineCache.Key, CompiledRenderPipeline> txoptimizations$cache();

    @Accessor("shaderSource")
    ShaderSource txoptimizations$shaderSource();
}
