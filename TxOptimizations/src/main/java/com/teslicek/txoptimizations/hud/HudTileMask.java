package com.teslicek.txoptimizations.hud;

import com.mojang.blaze3d.pipeline.PipelineCache;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.teslicek.txoptimizations.RenderWorker;
import java.nio.ByteBuffer;
import java.util.Arrays;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class HudTileMask {

    private static final int              TILE       = 16;
    private static final int              TILE_BYTES = 4;
    private static final int              CORNERS    = 3;
    private static final int              AREAS      = 16;
    private static final Supplier<String> LABEL      = () -> "TxOptimizations HUD tiles";
    private static final RenderPipeline   PIPELINE   = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("txoptimizations", "pipeline/hud_tiles"))
        .withVertexShader(Identifier.fromNamespaceAndPath("txoptimizations", "shaderc/hud_tiles"))
        .withFragmentShader(Identifier.fromNamespaceAndPath("txoptimizations", "shaderc/hud_tiles"))
        .withBindGroupLayout(BindGroupLayout.builder().withUniform("Hud", UniformType.COMBINED_IMAGE_SAMPLER).build())
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withColorTargetState(ColorTargetState.DEFAULT)
        .build();

    private final RenderTarget target = new TextureTarget("txoptimizations_hud_tiles", 1, 1, GpuFormat.RGBA8_UNORM, null);

    private @Nullable GpuBuffer     readback;
    private @Nullable GpuBuffer     reading;
    private volatile @Nullable Mask published;
    private int[]                   runStart = new int[0];
    private int[]                   runEnd   = new int[0];
    private int[]                   runLast  = new int[0];
    private float[]                 edges    = new float[AREAS * HudBlitAreas.EDGES];
    private int                     edgeCount;
    private int                     columns;
    private int                     rows;
    private int                     width;
    private int                     height;
    private int                     guiScale;

    @Nullable HudBlitAreas areas(int serial) {
        Mask mask = this.published;

        if (mask == null || mask.serial != serial)
            return null;

        return mask.areas;
    }

    void render(RenderTarget source, int serial, int scale) {
        if (!RenderWorker.isCurrent())
            throw new IllegalStateException("HUD tiles were rendered outside the render worker");

        if (!HudShaderOverrides.isMoved())
            return;

        if (source.width != this.width || source.height != this.height || scale != this.guiScale)
            this.resize(source.width, source.height, scale);

        if (this.reading == this.readback)
            return;

        GpuBuffer      buffer  = this.readback;
        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        if (buffer == null)
            throw new IllegalStateException("HUD tiles were rendered before the first resize");

        try (RenderPass pass = encoder.createRenderPass(LABEL, RenderPassLayouts.COLOR_ONLY, this.target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, pass.activeSubpass()));
            pass.setUniform("Hud", source.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(CORNERS, 1, 0, 0);
        }

        this.reading = buffer;
        encoder.copyTextureToBuffer(this.target.getColorTexture(), buffer, 0L, 0);
        RenderSystem.queueFencedTask(() -> this.publish(buffer, serial));
    }

    private void resize(int width, int height, int scale) {
        if (width <= 0 || height <= 0 || scale <= 0)
            throw new IllegalStateException("HUD tiles were resized to " + width + "x" + height + " at GUI scale " + scale);

        this.width     = width;
        this.height    = height;
        this.guiScale  = scale;
        this.columns   = Math.ceilDiv(width, TILE);
        this.rows      = Math.ceilDiv(height, TILE);
        this.runStart  = new int[this.columns];
        this.runEnd    = new int[this.columns];
        this.runLast   = new int[this.columns];
        this.published = null;
        this.target.resize(this.columns, this.rows);

        if (this.readback != null && this.readback != this.reading)
            this.readback.close();

        this.readback = RenderSystem.getDevice().createBuffer(LABEL, GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) this.columns * this.rows * TILE_BYTES);
    }

    private void publish(GpuBuffer buffer, int serial) {
        if (this.reading == buffer)
            this.reading = null;

        if (buffer != this.readback) {
            buffer.close();
            return;
        }

        this.edgeCount = 0;

        try (GpuBufferSlice.MappedView view = buffer.map(true, false)) {
            ByteBuffer data = view.data();

            for (int row = 0; row < this.rows; row ++)
                this.includeRow(data, row);
        }

        for (int column = 0; column < this.columns; column ++) {
            if (this.runEnd[column] != 0)
                this.emit(column);
        }

        this.published = new Mask(serial, HudBlitAreas.of(Arrays.copyOf(this.edges, this.edgeCount)));
    }

    private void includeRow(ByteBuffer data, int row) {
        int first = -1;

        for (int column = 0; column <= this.columns; column ++) {
            boolean filled = column < this.columns && data.get((row * this.columns + column) * TILE_BYTES) != 0;

            if (filled && first < 0)
                first = column;

            if (filled || first < 0)
                continue;

            this.includeRun(first, column, row);
            first = -1;
        }
    }

    private void includeRun(int first, int end, int row) {
        if (this.runEnd[first] == end && this.runLast[first] == row - 1) {
            this.runLast[first] = row;
            return;
        }

        if (this.runEnd[first] != 0)
            this.emit(first);

        this.runStart[first] = row;
        this.runEnd[first]   = end;
        this.runLast[first]  = row;
    }

    private void emit(int first) {
        if (this.edgeCount == this.edges.length)
            this.edges = Arrays.copyOf(this.edges, this.edges.length * 2);

        float scale = this.guiScale;

        this.edges[this.edgeCount ++] = first * TILE / scale;
        this.edges[this.edgeCount ++] = (this.height - Math.min((this.runLast[first] + 1) * TILE, this.height)) / scale;
        this.edges[this.edgeCount ++] = Math.min(this.runEnd[first] * TILE, this.width) / scale;
        this.edges[this.edgeCount ++] = (this.height - this.runStart[first] * TILE) / scale;
        this.runEnd[first]            = 0;
    }

    public static PipelineCache.Key pipelineKey() {
        return new PipelineCache.Key(PIPELINE, RenderPassLayouts.COLOR_ONLY.subpass(0));
    }

    private record Mask(int serial, HudBlitAreas areas) {
    }
}
