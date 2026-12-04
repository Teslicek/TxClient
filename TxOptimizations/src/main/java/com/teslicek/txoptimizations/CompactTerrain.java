package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.vertex.VertexFormat;
import com.mojang.renderpearl.api.vertex.VertexFormatElement;
import com.teslicek.txoptimizations.mixin.ByteBufferResultAccessor;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import org.lwjgl.system.MemoryUtil;

public final class CompactTerrain {

    private static final VertexFormat OPAQUE      = VertexFormat.builder(0).addAttribute("TerrainData", GpuFormat.RGBA32_UINT).build();
    private static final VertexFormat TRANSLUCENT = VertexFormat.builder(0).addAttribute("TerrainData", GpuFormat.RGBA32_UINT).addAttribute("Color", GpuFormat.RGBA8_UNORM).build();

    private static final int    SOURCE_SIZE    = 28;
    private static final int    COLOR_OFFSET   = 12;
    private static final int    UV_OFFSET      = 16;
    private static final int    LIGHT_OFFSET   = 24;
    private static final double POSITION_BIAS  = 8.0;
    private static final double POSITION_SCALE = 32768.0;
    private static final int    POSITION_BITS  = 20;
    private static final int    POSITION_MAX   = (1 << POSITION_BITS) - 1;
    private static final int    POSITION_SPLIT = 12;
    private static final int    POSITION_HIGH  = 8;
    private static final double UV_SCALE       = 8388608.0;
    private static final int    UV_MAX         = 1 << 23;
    private static final int    LIGHT_SHIFT    = 24;
    private static final int    LIGHT_MAX      = 255;
    private static final int    SHORT_BITS     = 16;
    private static final int    SHORT_MASK     = (1 << SHORT_BITS) - 1;
    private static final int    BYTE_MASK      = 255;
    private static final int    RGB_MASK       = (1 << 24) - 1;
    private static final int    GRAY           = 0x010101;
    private static final int    ALPHA_SHIFT    = 24;
    private static final int    KIND_SHIFT     = 30;
    private static final int    FINE_FLAT      = 1;
    private static final int    FINE_GRAY      = 2;
    private static final int    TRANSPARENT    = 3;
    private static final int    FRACTION_BITS  = 4;
    private static final int    FRACTION_MASK  = (1 << FRACTION_BITS) - 1;
    private static final int    TEXTURE_BITS   = 7;

    private static final int TEXTURE_FRACTION = (1 << TEXTURE_BITS) - 1;
    private static final int FINE_TEXTURE_MAX = (1 << 20) - 1;

    private static volatile boolean active;

    private CompactTerrain() {
    }

    public static boolean active() {
        return active;
    }

    public static VertexFormat format(ChunkSectionLayer layer) {
        return layer.translucent() ? TRANSLUCENT : OPAQUE;
    }

    public static int bufferAlignment(ChunkSectionLayer layer, int vanillaVertexSize) {
        active = PackedTerrain.isPackedSource();

        return active ? format(layer).getVertexSize() : vanillaVertexSize;
    }

    public static int vertexSize(ChunkSectionLayer layer) {
        return (active ? format(layer) : layer.pipeline(false).getVertexFormatBinding(0)).getVertexSize();
    }

    public static void encode(ChunkSectionLayer layer, MeshData mesh, int[] record) {
        VertexFormat format = mesh.drawState().format();

        requireElement(format, "Position", GpuFormat.RGB32_FLOAT, 0);
        requireElement(format, "Color", GpuFormat.RGBA8_UNORM, COLOR_OFFSET);
        requireElement(format, "UV0", GpuFormat.RG32_FLOAT, UV_OFFSET);
        requireElement(format, "UV2", GpuFormat.RG16_SINT, LIGHT_OFFSET);

        if (format.getVertexSize() != SOURCE_SIZE)
            throw new IllegalStateException("Terrain vertices are " + format.getVertexSize() + " bytes instead of " + SOURCE_SIZE + " in " + format);

        int        vertices = mesh.drawState().vertexCount();
        ByteBuffer buffer   = mesh.vertexBuffer();

        if ((long) vertices * SOURCE_SIZE != buffer.remaining())
            throw new IllegalStateException(vertices + " terrain vertices of " + SOURCE_SIZE + " bytes do not fill " + buffer.remaining() + " bytes");

        int vertexSize = format(layer).getVertexSize();

        encodeVertices(MemoryUtil.memAddress(buffer), vertices, vertexSize, layer.translucent(), record);
        ((ByteBufferResultAccessor) mesh.vertexBufferSlice()).txoptimizations$setSize(vertices * vertexSize);
    }

    private static void encodeVertices(long base, int vertices, int vertexSize, boolean translucent, int[] record) {
        int minX = POSITION_MAX;
        int minY = POSITION_MAX;
        int minZ = POSITION_MAX;
        int maxX = 0;
        int maxY = 0;
        int maxZ = 0;

        for (int vertex = 0; vertex < vertices; vertex ++) {
            long source = base + (long) vertex * SOURCE_SIZE;
            int  x      = position(MemoryUtil.memGetFloat(source));
            int  y      = position(MemoryUtil.memGetFloat(source + 4L));
            int  z      = position(MemoryUtil.memGetFloat(source + 8L));
            int  color  = MemoryUtil.memGetInt(source + COLOR_OFFSET);
            int  u      = uv(MemoryUtil.memGetFloat(source + UV_OFFSET));
            int  v      = uv(MemoryUtil.memGetFloat(source + UV_OFFSET + 4L));
            int  light  = MemoryUtil.memGetInt(source + LIGHT_OFFSET);
            int  block  = light((short) light);
            int  sky    = light((short) (light >> SHORT_BITS));
            long target = base + (long) vertex * vertexSize;

            if (x < minX)
                minX = x;

            if (y < minY)
                minY = y;

            if (z < minZ)
                minZ = z;

            if (x > maxX)
                maxX = x;

            if (y > maxY)
                maxY = y;

            if (z > maxZ)
                maxZ = z;

            if (!translucent) {
                putOpaque(target, x, y, z, color, u, v, block, sky);
                continue;
            }

            MemoryUtil.memPutInt(target, x | y << POSITION_BITS);
            MemoryUtil.memPutInt(target + 4L, y >>> POSITION_SPLIT | z << POSITION_HIGH);
            MemoryUtil.memPutInt(target + 8L, u | block << LIGHT_SHIFT);
            MemoryUtil.memPutInt(target + 12L, v | sky << LIGHT_SHIFT);
            MemoryUtil.memPutInt(target + 16L, color);
        }

        DrawRecords.includeBounds(record, minX, minY, minZ, maxX, maxY, maxZ);
    }

    private static void putOpaque(long target, int x, int y, int z, int color, int u, int v, int block, int sky) {
        int     red      = color & BYTE_MASK;
        int     rgb      = color & RGB_MASK;
        int     alpha    = color >>> ALPHA_SHIFT;
        int     light    = block | sky << 8;
        int     fraction = x & FRACTION_MASK | (y & FRACTION_MASK) << FRACTION_BITS | (z & FRACTION_MASK) << FRACTION_BITS * 2;
        boolean fine     = alpha == BYTE_MASK && (fraction | (u | v) & TEXTURE_FRACTION) != 0;

        if (fine && rgb == red * GRAY) {
            int fineU = Math.min(rounded(u, TEXTURE_BITS - FRACTION_BITS), FINE_TEXTURE_MAX);
            int fineV = Math.min(rounded(v, TEXTURE_BITS - FRACTION_BITS), FINE_TEXTURE_MAX);

            putVertex(target, x >> FRACTION_BITS, y >> FRACTION_BITS, z >> FRACTION_BITS, light, red | fraction << 8 | (fineU & FRACTION_MASK) << 20 | (fineV & FRACTION_MASK) << ALPHA_SHIFT | FINE_GRAY << KIND_SHIFT, fineU >> FRACTION_BITS, fineV >> FRACTION_BITS);
            return;
        }

        if (fine && ((block | sky) & FRACTION_MASK) == 0) {
            putVertex(target, x >> FRACTION_BITS, y >> FRACTION_BITS, z >> FRACTION_BITS, fraction | block << 8, rgb | sky >> FRACTION_BITS << ALPHA_SHIFT | FINE_FLAT << KIND_SHIFT, texture(u), texture(v));
            return;
        }

        putVertex(target, gridded(x), gridded(y), gridded(z), light, alpha == BYTE_MASK ? rgb : rgb | alpha >>> 2 << ALPHA_SHIFT | TRANSPARENT << KIND_SHIFT, texture(u), texture(v));
    }

    private static void putVertex(long target, int x, int y, int z, int extra, int color, int u, int v) {
        MemoryUtil.memPutInt(target, x | y << SHORT_BITS);
        MemoryUtil.memPutInt(target + 4L, z | extra << SHORT_BITS);
        MemoryUtil.memPutInt(target + 8L, color);
        MemoryUtil.memPutInt(target + 12L, u | v << SHORT_BITS);
    }

    private static int gridded(int position) {
        return Math.min(rounded(position, FRACTION_BITS), SHORT_MASK);
    }

    private static int texture(int value) {
        return Math.min(rounded(value, TEXTURE_BITS), SHORT_MASK);
    }

    private static int rounded(int value, int bits) {
        return value + (1 << bits - 1) >> bits;
    }

    private static int position(float value) {
        double steps = (value + POSITION_BIAS) * POSITION_SCALE + 0.5;

        if (steps < 0.0 || steps >= POSITION_MAX + 1.0)
            throw new IllegalStateException("Terrain vertex coordinate " + value + " is outside the compact range of -8 to 24 blocks around its section");

        return (int) steps;
    }

    private static int uv(float value) {
        double steps = value * UV_SCALE + 0.5;

        if (steps < 0.0 || steps >= UV_MAX + 1.0)
            throw new IllegalStateException("Terrain texture coordinate " + value + " is outside the atlas");

        return (int) steps;
    }

    private static int light(short value) {
        if (value < 0 || value > LIGHT_MAX)
            throw new IllegalStateException("Terrain light coordinate " + value + " does not fit in a byte");

        return value;
    }

    private static void requireElement(VertexFormat format, String name, GpuFormat expected, int offset) {
        VertexFormatElement element = format.getElement(name);

        if (element == null || element.format() != expected || element.offset() != offset)
            throw new IllegalStateException("Terrain vertex format " + format + " has " + name + " as " + element + " instead of " + expected + " at byte " + offset);
    }
}
