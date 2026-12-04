package com.teslicek.txoptimizations.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.teslicek.txoptimizations.CutoutPipeline;
import com.teslicek.txoptimizations.GpuCubePipeline;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(RenderPipeline.class)
public abstract class RenderPipelineGpuCubesMixin implements GpuCubePipeline, CutoutPipeline {

    @Unique
    private int txoptimizations$cutoutState;

    @Override
    public int txoptimizations$cutoutState() {
        return this.txoptimizations$cutoutState;
    }

    @Override
    public void txoptimizations$setCutoutState(int state) {
        this.txoptimizations$cutoutState = state;
    }

    @Unique
    private @Nullable RenderPipeline txoptimizations$cubePipeline;

    @Override
    public @Nullable RenderPipeline txoptimizations$cubePipeline() {
        return this.txoptimizations$cubePipeline;
    }

    @Override
    public void txoptimizations$setCubePipeline(RenderPipeline pipeline) {
        this.txoptimizations$cubePipeline = pipeline;
    }

    @Unique
    private int txoptimizations$cubeGeneration;

    @Unique
    private @Nullable RenderPipeline txoptimizations$cubeVariant;

    @Override
    public int txoptimizations$cubeGeneration() {
        return this.txoptimizations$cubeGeneration;
    }

    @Override
    public @Nullable RenderPipeline txoptimizations$cubeVariant() {
        return this.txoptimizations$cubeVariant;
    }

    @Override
    public void txoptimizations$setCubeVariant(int generation, @Nullable RenderPipeline variant) {
        this.txoptimizations$cubeGeneration = generation;
        this.txoptimizations$cubeVariant    = variant;
    }
}
