package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PulledFormats;
import com.mojang.blaze3d.vertex.SectionBufferBuilder;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.lwjgl.system.MemoryUtil;

public final class TerrainFaces {

    public static final int CORNERS = PrimitiveTopology.QUADS.primitiveLength;

    private static final double POSITION_BIAS  = 8.0;
    private static final double POSITION_SCALE = 32768.0;
    private static final int    POSITION_BITS  = 20;
    private static final int    POSITION_MAX   = (1 << POSITION_BITS) - 1;
    private static final int    CHANNEL_BITS   = 8;

    private final long base;
    private final int  faces;
    private final int  faceSize;
    private final long bakedBase;
    private final int  bakedSize;
    private final int  cornerSize;

    public TerrainFaces(MeshData mesh, ChunkSectionLayer layer) {
        MeshData.DrawState state = mesh.drawState();

        if (state.primitiveTopology() != PrimitiveTopology.QUADS)
            throw new IllegalStateException("Expected section geometry made of quads but got " + state.primitiveTopology());

        if (state.vertexCount() % CORNERS != 0)
            throw new IllegalStateException(state.vertexCount() + " section vertices do not form whole faces");

        ByteBuffer buffer = mesh.vertexBuffer();

        this.faces      = state.vertexCount() / CORNERS;
        this.faceSize   = layer.vertexBufferFaceSize();
        this.bakedSize  = layer.vertexBufferBakedFaceSize();
        this.cornerSize = this.bakedSize / CORNERS;
        this.base       = MemoryUtil.memAddress(buffer);
        this.bakedBase  = this.base + (long) this.faces * this.faceSize;

        long bakedBytes = buffer.remaining() - (long) this.faces * this.faceSize;

        if (bakedBytes < 0 || bakedBytes % this.bakedSize != 0)
            throw new IllegalStateException(this.faces + " faces of " + this.faceSize + " bytes and baked quads of " + this.bakedSize + " bytes do not fill " + buffer.remaining() + " bytes");

        if ((long) this.faces * PrimitiveTopology.QUADS.indexCount(CORNERS) != state.indexCount())
            throw new IllegalStateException(this.faces + " faces do not match the mesh's " + state.indexCount() + " indices");
    }

    public int faces() {
        return this.faces;
    }

    public int faceSize() {
        return this.faceSize;
    }

    public long faceAddress(int face) {
        return this.base + (long) face * this.faceSize;
    }

    public void corners(int face, float[] target) {
        long  record = this.faceAddress(face);
        int   packed = MemoryUtil.memGetInt(record + PulledFormats.TERRAIN_FACE_POSITION_OFFSET);
        float faceX  = SectionBufferBuilder.unpackPositionChannel(packed);
        float faceY  = SectionBufferBuilder.unpackPositionChannel(packed >> CHANNEL_BITS);
        float faceZ  = SectionBufferBuilder.unpackPositionChannel(packed >> CHANNEL_BITS * 2);
        long  baked  = this.bakedBase + (long) MemoryUtil.memGetInt(record + PulledFormats.TERRAIN_FACE_BAKED_QUAD_INDEX_OFFSET) * this.bakedSize;

        for (int corner = 0; corner < CORNERS; corner ++) {
            long position = baked + (long) corner * this.cornerSize;

            target[corner * 3]     = MemoryUtil.memGetFloat(position + PulledFormats.TERRAIN_BAKED_QUAD_VERTEX_X_OFFSET) + faceX;
            target[corner * 3 + 1] = MemoryUtil.memGetFloat(position + PulledFormats.TERRAIN_BAKED_QUAD_VERTEX_Y_OFFSET) + faceY;
            target[corner * 3 + 2] = MemoryUtil.memGetFloat(position + PulledFormats.TERRAIN_BAKED_QUAD_VERTEX_Z_OFFSET) + faceZ;
        }
    }

    public void includeBounds(int[] record) {
        float[] corners = new float[CORNERS * 3];
        int     minX    = POSITION_MAX;
        int     minY    = POSITION_MAX;
        int     minZ    = POSITION_MAX;
        int     maxX    = 0;
        int     maxY    = 0;
        int     maxZ    = 0;

        for (int face = 0; face < this.faces; face ++) {
            this.corners(face, corners);

            for (int corner = 0; corner < CORNERS; corner ++) {
                int x = position(corners[corner * 3]);
                int y = position(corners[corner * 3 + 1]);
                int z = position(corners[corner * 3 + 2]);

                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                minZ = Math.min(minZ, z);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
                maxZ = Math.max(maxZ, z);
            }
        }

        if (this.faces > 0)
            DrawRecords.includeBounds(record, minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static int position(float value) {
        double steps = (value + POSITION_BIAS) * POSITION_SCALE + 0.5;

        if (steps < 0.0 || steps >= POSITION_MAX + 1.0)
            throw new IllegalStateException("Terrain face corner " + value + " is outside the range of -8 to 24 blocks around its section");

        return (int) steps;
    }
}
