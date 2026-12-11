package com.teslicek.txoptimizations.hud;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.BlendFactor;
import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.textures.FilterMode;
import java.util.Optional;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.BindGroupLayouts;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.resources.Identifier;

record HudBlit(RenderTarget target, HudBlitAreas areas) implements GuiElementRenderState {

    private static final int COLOR_WRITE_MASK = 7;

    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
        .withLocation(Identifier.fromNamespaceAndPath("txoptimizations", "hud_blit"))
        .withBindGroupLayout(BindGroupLayouts.DYNAMIC_TRANSFORMS)
        .withBindGroupLayout(BindGroupLayouts.GLOBALS)
        .withBindGroupLayout(BindGroupLayouts.SAMPLER0)
        .withBindGroupLayout(BindGroupLayouts.PROJECTION)
        .withVertexBinding(0, DefaultVertexFormat.POSITION_TEX)
        .withColorTargetState(new ColorTargetState(Optional.of(new BlendFunction(BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA, BlendFactor.ONE, BlendFactor.ONE_MINUS_SRC_ALPHA)), COLOR_WRITE_MASK))
        .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
        .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
        .withVertexShader(Identifier.fromNamespaceAndPath("txoptimizations", "shaderc/hud_rect"))
        .withFragmentShader(Identifier.fromNamespaceAndPath("txoptimizations", "shaderc/hud_blit"))
        .build();

    private static final GuiPipeline GUI_PIPELINE = GuiPipeline.of(() -> PIPELINE);

    @Override
    public void buildVertices(VertexConsumer vertices) {
        float[] edges = this.areas.edges();

        for (int index = 0; index < edges.length; index += HudBlitAreas.EDGES) {
            float left   = edges[index];
            float top    = edges[index + 1];
            float right  = edges[index + 2];
            float bottom = edges[index + 3];

            vertices.addVertex(left, top, 0.0F).setUv(0.0F, 0.0F);
            vertices.addVertex(left, bottom, 0.0F).setUv(0.0F, 0.0F);
            vertices.addVertex(right, bottom, 0.0F).setUv(0.0F, 0.0F);
            vertices.addVertex(right, bottom, 0.0F).setUv(0.0F, 0.0F);
            vertices.addVertex(right, top, 0.0F).setUv(0.0F, 0.0F);
            vertices.addVertex(left, top, 0.0F).setUv(0.0F, 0.0F);
        }
    }

    @Override
    public GuiPipeline pipeline() {
        return GUI_PIPELINE;
    }

    @Override
    public TextureSetup textureSetup() {
        return TextureSetup.singleTexture(this.target.getColorTextureView(), RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
    }

    @Override
    public ScreenRectangle bounds() {
        return this.areas.bounds();
    }

    @Override
    public ScreenRectangle scissorArea() {
        return null;
    }

}
