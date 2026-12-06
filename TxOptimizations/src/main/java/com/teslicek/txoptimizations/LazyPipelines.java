package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.teslicek.txoptimizations.hud.HudTileMask;
import com.teslicek.txoptimizations.mixin.PipelineCacheAccessor;
import com.teslicek.txoptimizations.mixin.RenderSystemPipelineCacheAccessor;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import net.minecraft.client.renderer.RenderPipelines;

public final class LazyPipelines {

    private static final List<RenderPipeline> REPLACED = List.of(RenderPipelines.ITEM_CUTOUT, RenderPipelines.ITEM_CUTOUT_GLINT, RenderPipelines.ITEM_TRANSLUCENT_GLINT);

    private static volatile List<RenderPipeline> remembered = List.of();

    private LazyPipelines() {
    }

    public static void remember() {
        PipelineCache cache = RenderSystemPipelineCacheAccessor.txoptimizations$currentPipelineCache();

        if (cache == null) {
            remembered = List.of();

            return;
        }

        remembered = List.copyOf(((PipelineCacheAccessor) cache).txoptimizations$cache().keySet());
    }

    public static List<RenderPipeline> withLazy(List<RenderPipeline> optional, ShaderSource shaders) {
        List<RenderPipeline> required = RenderPipelines.requiredPipelines();
        Set<RenderPipeline>  lazy     = Collections.newSetFromMap(new IdentityHashMap<>());

        lazy.addAll(remembered);
        lazy.addAll(REPLACED);
        lazy.add(HudTileMask.pipeline());
        lazy.addAll(GpuCubes.variants(required, shaders));
        lazy.addAll(GpuCubes.variants(REPLACED, shaders));
        required.forEach(lazy::remove);
        optional.forEach(lazy::remove);
        remembered = List.of();

        List<RenderPipeline> pipelines = new ArrayList<>(optional);

        pipelines.addAll(lazy);

        return pipelines;
    }
}
