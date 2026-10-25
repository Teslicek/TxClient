package com.teslicek.txmods.mixin;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import com.teslicek.txmods.GuiQuadWriter;
import org.joml.Matrix3x2fc;
import org.joml.Vector2f;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Mixin(BufferBuilder.class)
public abstract class BufferBuilderGuiQuadMixin implements GuiQuadWriter {

    @Unique
    private static final int POSITION = 0;

    @Unique
    private static final int COLOR = 1;

    @Unique
    private static final int UV0 = 2;

    @Unique
    private static final int GUI_ELEMENTS = 1 << COLOR | 1 << UV0;

    @Unique
    private static final int QUAD_VERTICES = 4;

    @Unique
    private static final int MAX_VERTICES = 16777215;

    @Shadow
    @Final
    private ByteBufferBuilder buffer;

    @Shadow
    @Final
    private PrimitiveTopology primitiveTopology;

    @Shadow
    private long vertexPointer;

    @Shadow
    private int vertices;

    @Shadow
    @Final
    private int vertexSize;

    @Shadow
    @Final
    private int initialElementsToFill;

    @Shadow
    private int elementsToFill;

    @Shadow
    @Final
    private VertexFormatElement[] elements;

    @Shadow
    private static void putRgba(long pointer, int argb) {
        throw new AssertionError();
    }

    @Shadow
    private static void putVec3f(long pointer, float x, float y, float z) {
        throw new AssertionError();
    }

    @Shadow
    protected abstract void ensureBuilding();

    @Shadow
    protected abstract void endLastVertex();

    @Override
    public void txmods$addGuiQuad(Matrix3x2fc pose, Vector2f corner, float x0, float y0, float x1, float y1, float u0, float u1, float v0, float v1, int color) {
        if (this.initialElementsToFill != GUI_ELEMENTS)
            throw new IllegalStateException("GUI quads are written as position, texture and color, but the vertex format fills elements " + Integer.toBinaryString(this.initialElementsToFill));

        if (this.primitiveTopology != PrimitiveTopology.QUADS)
            throw new IllegalStateException("GUI quads are written as quads, but the buffer builds " + this.primitiveTopology);

        this.ensureBuilding();
        this.endLastVertex();

        if (this.vertices > MAX_VERTICES - QUAD_VERTICES)
            throw new IllegalStateException("Trying to write too many vertices (>" + MAX_VERTICES + ") into BufferBuilder");

        long pointer = this.buffer.reserve(this.vertexSize * QUAD_VERTICES);

        this.txmods$putGuiVertex(pointer, pose, corner, x0, y0, u0, v0, color);
        this.txmods$putGuiVertex(pointer + this.vertexSize, pose, corner, x0, y1, u0, v1, color);
        this.txmods$putGuiVertex(pointer + 2L * this.vertexSize, pose, corner, x1, y1, u1, v1, color);
        this.txmods$putGuiVertex(pointer + 3L * this.vertexSize, pose, corner, x1, y0, u1, v0, color);
        this.vertices      += QUAD_VERTICES;
        this.vertexPointer  = pointer + 3L * this.vertexSize;
        this.elementsToFill = 0;
    }

    @Unique
    private void txmods$putGuiVertex(long vertex, Matrix3x2fc pose, Vector2f corner, float x, float y, float u, float v, int color) {
        pose.transformPosition(x, y, corner);
        putVec3f(vertex + this.elements[POSITION].offset(), corner.x(), corner.y(), 0.0F);

        long uv = vertex + this.elements[UV0].offset();

        MemoryUtil.memPutFloat(uv, u);
        MemoryUtil.memPutFloat(uv + 4L, v);
        putRgba(vertex + this.elements[COLOR].offset(), color);
    }
}
