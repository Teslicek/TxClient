package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.teslicek.txoptimizations.TextureUniformBinding;
import com.teslicek.txoptimizations.UniformIds;
import com.teslicek.txoptimizations.WholeBufferSlice;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;
import org.spongepowered.asm.mixin.Unique;

@Mixin(RenderSystem.class)
public abstract class RenderSystemDefaultUniformsMixin {

    @Unique
    private static final int PROJECTION = UniformIds.id("Projection");

    @Unique
    private static final int FOG = UniformIds.id("Fog");

    @Unique
    private static final int GLOBALS = UniformIds.id("Globals");

    @Unique
    private static final int LIGHTING = UniformIds.id("Lighting");

    @Unique
    private static @Nullable WholeBufferSlice txoptimizations$globals;

    @Overwrite
    public static void bindDefaultUniforms(RenderPass renderPass) {
        TextureUniformBinding binding    = (TextureUniformBinding) renderPass;
        GpuBufferSlice        projection = RenderSystem.getProjectionMatrixBuffer();

        if (projection != null)
            binding.txoptimizations$setUniform(PROJECTION, projection);

        GpuBufferSlice fog = RenderSystem.getShaderFog();

        if (fog != null)
            binding.txoptimizations$setUniform(FOG, fog);

        GpuBuffer globals = RenderSystem.getGlobalSettingsUniform();

        if (globals != null)
            binding.txoptimizations$setUniform(GLOBALS, txoptimizations$globalsSlice(globals));

        GpuBufferSlice lights = RenderSystem.getShaderLights();

        if (lights != null)
            binding.txoptimizations$setUniform(LIGHTING, lights);
    }

    @Unique
    private static GpuBufferSlice txoptimizations$globalsSlice(GpuBuffer buffer) {
        WholeBufferSlice cached = txoptimizations$globals;

        if (cached != null && cached.buffer() == buffer)
            return cached.slice();

        WholeBufferSlice whole = new WholeBufferSlice(buffer, buffer.slice());

        txoptimizations$globals = whole;

        return whole.slice();
    }
}
