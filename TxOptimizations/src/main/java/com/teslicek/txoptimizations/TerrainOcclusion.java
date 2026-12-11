package com.teslicek.txoptimizations;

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
import com.mojang.renderpearl.api.pipeline.RenderPassLayout;
import com.mojang.renderpearl.api.pipeline.UniformType;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.nio.ByteOrder;
import java.util.Optional;
import java.util.OptionalDouble;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

public final class TerrainOcclusion {

    private static final int              MIN_SECTIONS   = 1500;
    private static final int              NEAREST_BLOCKS = 32;
    private static final int              CORNERS        = 3;
    private static final double           SECTION_CENTER = 8.0;
    private static final double           SECTION_SPREAD = 32.0;
    private static final Supplier<String> DEPTH_LABEL    = () -> "TxOptimizations terrain depth";
    private static final Supplier<String> REST_LABEL     = () -> "TxOptimizations main pass after terrain";
    private static final RenderPipeline   PIPELINE       = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("txoptimizations", "pipeline/terrain_depth"))
        .withVertexShader(Identifier.fromNamespaceAndPath("txoptimizations", "shaderc/hud_tiles"))
        .withFragmentShader(Identifier.fromNamespaceAndPath("txoptimizations", "shaderc/terrain_depth"))
        .withBindGroupLayout(BindGroupLayout.builder().withUniform("Depth", UniformType.COMBINED_IMAGE_SAMPLER).build())
        .withShaderDefine("CELL", OcclusionWorker.CELL)
        .withShaderDefine("NEAREST_BLOCKS", (float) NEAREST_BLOCKS)
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withColorTargetState(new ColorTargetState(Optional.empty(), ColorTargetState.WRITE_RED))
        .build();
    private static final RenderPassLayout LAYOUT         = RenderPassLayout.simple("TxOptimizations terrain depth", GpuFormat.R16_FLOAT, 1);

    private static final OcclusionView VIEW = new OcclusionView();

    private static SectionRenderDispatcher.RenderSection[] sections = new SectionRenderDispatcher.RenderSection[0];
    private static int[][]                                 records  = new int[0][];
    private static int                                     size;
    private static int                                     drawable;
    private static int                                     hidden;
    private static int                                     textureChanges;
    private static double                                  unchangedSquared;
    private static boolean                                 active;
    private static boolean                                 copying;

    private static @Nullable RenderTarget              target;
    private static @Nullable GpuBuffer                 readback;
    private static GpuBufferSlice.@Nullable MappedView mapped;

    private TerrainOcclusion() {
    }

    public static long beginFrame(CameraRenderState camera, boolean wireframe) {
        active = drawable >= MIN_SECTIONS && !wireframe;
        hidden = 0;

        if (!active)
            return 0L;

        VIEW.read(camera, textureChanges);

        OcclusionWorker.Result result = OcclusionWorker.result();

        if (!result.covers(VIEW))
            return 0L;

        double unchanged = Math.max(Math.sqrt(OccluderChanges.nearestSquared(result.occluderChanges(), VIEW.cameraX, VIEW.cameraY, VIEW.cameraZ)) - SECTION_SPREAD, 0.0);

        hidden           = result.number();
        unchangedSquared = unchanged * unchanged;

        return (long) result.revision() << Integer.SIZE | Float.floatToRawIntBits((float) unchanged);
    }

    public static boolean isHidden(int[] record, int originX, int originY, int originZ) {
        if (!DrawRecords.isHidden(record, hidden))
            return false;

        double awayX = originX + SECTION_CENTER - VIEW.cameraX;
        double awayY = originY + SECTION_CENTER - VIEW.cameraY;
        double awayZ = originZ + SECTION_CENTER - VIEW.cameraZ;

        return awayX * awayX + awayY * awayY + awayZ * awayZ <= unchangedSquared;
    }

    public static void built(SectionRenderDispatcher.RenderSection[] builtSections, int[][] builtRecords, int builtSize, int drawableSections) {
        sections = builtSections;
        records  = builtRecords;
        size     = builtSize;
        drawable = drawableSections;
    }

    public static void forget() {
        drawable = 0;
        active   = false;
    }

    public static void texturesChanged() {
        textureChanges ++;
    }

    public static RenderPass capture(RenderPass pass, RenderTarget main, GpuTextureView waterMask) {
        if (!active || copying || OcclusionWorker.isBusy() || OcclusionWorker.hasSeen(VIEW))
            return pass;

        OcclusionWorker.prepare(VIEW, VIEW.reach(OcclusionWorker.CELL, NEAREST_BLOCKS, main.width, main.height), sections, records, size, main.width, main.height);

        GpuBuffer buffer = prepareReadback(Math.ceilDiv(main.width, OcclusionWorker.CELL), Math.ceilDiv(main.height, OcclusionWorker.CELL));

        pass.close();

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

        try (RenderPass depth = encoder.createRenderPass(DEPTH_LABEL, LAYOUT, target.getColorTextureView(), Optional.empty())) {
            depth.setPipeline(RenderSystem.getCompiledPipeline(PIPELINE, depth.activeSubpass()));
            depth.setUniform("Depth", main.getDepthTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            depth.draw(CORNERS, 1, 0, 0);
        }

        copying = true;
        encoder.copyTextureToBuffer(target.getColorTexture(), buffer, 0L, 0);
        RenderSystem.queueFencedTask(() -> read(buffer));

        RenderPass rest = encoder.createRenderPass(REST_LABEL, RenderPassLayouts.COLOR_DEPTH, main.getColorTextureView(), Optional.empty(), main.getDepthTextureView(), OptionalDouble.empty());

        RenderSystem.bindDefaultUniforms(rest);
        rest.setUniform("WaterMaskSampler", waterMask, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));

        return rest;
    }

    private static GpuBuffer prepareReadback(int columns, int rows) {
        if (mapped != null) {
            mapped.close();
            mapped = null;
        }

        if (target == null)
            target = new TextureTarget("txoptimizations_terrain_depth", columns, rows, GpuFormat.R16_FLOAT, null);

        if (readback != null && target.width == columns && target.height == rows)
            return readback;

        if (readback != null)
            readback.close();

        target.resize(columns, rows);
        readback = RenderSystem.getDevice().createBuffer(DEPTH_LABEL, GpuBuffer.USAGE_MAP_READ | GpuBuffer.USAGE_COPY_DST, (long) columns * rows * Short.BYTES);

        return readback;
    }

    private static void read(GpuBuffer buffer) {
        copying = false;
        mapped  = buffer.map(true, false);
        OcclusionWorker.start(mapped.data().order(ByteOrder.nativeOrder()).asShortBuffer());
    }
}
