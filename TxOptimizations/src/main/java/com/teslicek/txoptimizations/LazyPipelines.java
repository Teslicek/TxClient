package com.teslicek.txoptimizations;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.teslicek.txoptimizations.hud.HudTileMask;
import com.teslicek.txoptimizations.mixin.PipelineCacheAccessor;
import com.teslicek.txoptimizations.mixin.RenderSystemPipelineCacheAccessor;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.Nullable;

public final class LazyPipelines {

    private static volatile List<PipelineCache.Key> remembered = List.of();
    private static volatile @Nullable Compiled      compiled;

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

    public static List<PipelineCache.Key> lazy(List<PipelineCache.Key> required, ShaderSource shaders) {
        Set<PipelineCache.Key>  lazy  = new LinkedHashSet<>(remembered);
        List<PipelineCache.Key> cubes = GpuCubes.variants(required, shaders);

        lazy.add(HudTileMask.pipelineKey());
        lazy.addAll(cubes);
        lazy.addAll(WornHats.variants(required, shaders));
        lazy.addAll(WornHats.variants(cubes, shaders));
        required.forEach(lazy::remove);
        remembered = List.of();

        return List.copyOf(lazy);
    }

    public static void compiled(List<PipelineCache.Key> keys, List<@Nullable CompiledRenderPipeline> pipelines) {
        if (keys.size() != pipelines.size())
            throw new IllegalStateException(keys.size() + " lazily compiled pipelines came back as " + pipelines.size());

        Compiled previous = compiled;

        if (previous != null)
            previous.close();

        compiled = new Compiled(keys, pipelines);
    }

    public static void insert(PipelineCache cache) {
        Compiled pending = compiled;

        if (pending == null)
            throw new IllegalStateException("The shader reload applied its pipelines without the lazily compiled ones");

        compiled = null;

        for (int index = 0; index < pending.keys().size(); index ++) {
            CompiledRenderPipeline pipeline = pending.pipelines().get(index);

            if (pipeline != null)
                cache.insert(pending.keys().get(index), pipeline);
        }
    }

    private record Compiled(List<PipelineCache.Key> keys, List<@Nullable CompiledRenderPipeline> pipelines) {

        private void close() {
            for (CompiledRenderPipeline pipeline : this.pipelines) {
                if (pipeline != null)
                    pipeline.close();
            }
        }
    }
}
