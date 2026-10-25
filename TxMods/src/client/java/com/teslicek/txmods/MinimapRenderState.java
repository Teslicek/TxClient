package com.teslicek.txmods;

import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import java.util.Arrays;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;

final class MinimapRenderState implements GuiElementRenderState {

    private static final int RECT_VALUES = 5;
    private static final int UV_VALUES   = 4;
    private static final int WHITE       = 0xFFFFFFFF;

    private final Matrix3x2f pose   = new Matrix3x2f();
    private final Vector2f   corner = new Vector2f();
    private ScreenRectangle  bounds;
    private int[]            rects  = new int[0];
    private float[]          uvs    = new float[0];
    private int              quads;

    MinimapRenderState begin(Matrix3x2fc pose, ScreenRectangle area, int expectedQuads) {
        this.pose.set(pose);
        this.bounds = area.transformMaxBounds(this.pose);
        this.quads  = 0;

        if (this.rects.length < expectedQuads * RECT_VALUES) {
            this.rects = new int[expectedQuads * RECT_VALUES];
            this.uvs   = new float[expectedQuads * UV_VALUES];
        }

        return this;
    }

    void fill(int x0, int y0, int x1, int y1, int color) {
        int left = Math.min(x0, x1);
        int top  = Math.min(y0, y1);

        this.add(left, top, Math.max(x0, x1), Math.max(y0, y1), MinimapHeads.WHITE_U, MinimapHeads.WHITE_V, 1, color);
    }

    void outline(int x, int y, int width, int height, int color) {
        this.fill(x, y, x + width, y + 1, color);
        this.fill(x, y + height - 1, x + width, y + height, color);
        this.fill(x, y + 1, x + 1, y + height - 1, color);
        this.fill(x + width - 1, y + 1, x + width, y + height - 1, color);
    }

    void blit(int x, int y, int size, int u, int v) {
        this.add(x, y, x + size, y + size, u, v, size, WHITE);
    }

    @Override
    public void buildVertices(VertexConsumer vertices) {
        if (!(vertices instanceof GuiQuadWriter writer))
            throw new IllegalStateException("The minimap writes its quads straight into a buffer builder, but got " + vertices.getClass().getName());

        for (int quad = 0; quad < this.quads; quad ++) {
            int   rect  = quad * RECT_VALUES;
            int   uv    = quad * UV_VALUES;
            int   x0    = this.rects[rect];
            int   y0    = this.rects[rect + 1];
            int   x1    = this.rects[rect + 2];
            int   y1    = this.rects[rect + 3];
            int   color = this.rects[rect + 4];
            float u0    = this.uvs[uv];
            float u1    = this.uvs[uv + 1];
            float v0    = this.uvs[uv + 2];
            float v1    = this.uvs[uv + 3];

            writer.txmods$addGuiQuad(this.pose, this.corner, x0, y0, x1, y1, u0, u1, v0, v1, color);
        }
    }

    @Override
    public RenderPipeline pipeline() {
        return RenderPipelines.GUI_TEXTURED;
    }

    @Override
    public TextureSetup textureSetup() {
        return MinimapHeads.textureSetup();
    }

    @Override
    public ScreenRectangle scissorArea() {
        return null;
    }

    @Override
    public ScreenRectangle bounds() {
        return this.bounds;
    }

    private void add(int x0, int y0, int x1, int y1, int u, int v, int texels, int color) {
        if (this.quads * RECT_VALUES == this.rects.length) {
            this.rects = Arrays.copyOf(this.rects, this.rects.length * 2);
            this.uvs   = Arrays.copyOf(this.uvs, this.uvs.length * 2);
        }

        int rect = this.quads * RECT_VALUES;
        int uv   = this.quads * UV_VALUES;

        this.rects[rect]     = x0;
        this.rects[rect + 1] = y0;
        this.rects[rect + 2] = x1;
        this.rects[rect + 3] = y1;
        this.rects[rect + 4] = color;
        this.uvs[uv]         = (u + 0.0F) / MinimapHeads.SIZE;
        this.uvs[uv + 1]     = (u + (float) texels) / MinimapHeads.SIZE;
        this.uvs[uv + 2]     = (v + 0.0F) / MinimapHeads.SIZE;
        this.uvs[uv + 3]     = (v + (float) texels) / MinimapHeads.SIZE;
        this.quads ++;
    }
}
