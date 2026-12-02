package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.teslicek.txoptimizations.mixin.ByteBufferBuilderAccessor;
import com.teslicek.txoptimizations.mixin.ByteBufferResultAccessor;
import com.teslicek.txoptimizations.mixin.StagedVertexBufferDrawAccessor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.StagedVertexBuffer;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

public final class GpuCubeBatch implements AutoCloseable {

    private static final int      INITIAL_POSES = 256;
    private static final int      INITIAL_REFS  = 1024;
    private static final int      QUAD_INDICES  = 6;
    private static final int      FACES         = CubeVertices.FACES;
    private static final long     ALIGNMENT     = 256L;
    private static final int      STRIDE        = VertexBytes.ENTITY_STRIDE;
    private static final Matrix4f MATRIX        = new Matrix4f();
    private static final int[]    NORMALS       = new int[FACES];
    private static final int      POSE_MATRIX   = UniformIds.id("TxPoseMatrix");
    private static final int      POSE_INFO     = UniformIds.id("TxPoseInfo");
    private static final int      POSE_COORDS   = UniformIds.id("TxPoseCoords");
    private static final int      POSE_COLOR    = UniformIds.id("TxPoseColor");
    private static final int      POSE_NORMAL   = UniformIds.id("TxPoseNormal");
    private static final int      CUBE_REFS     = UniformIds.id("TxCubeRefs");

    private final String                 label;
    private final int @Nullable []       normals;
    private final @Nullable GpuCubeBatch appended;
    private final GpuBufferRing          texels;
    private final GpuBufferRing          sorted;
    private final List<GpuCubeDraw>      sortedDraws = new ArrayList<>();
    private final List<SortedCubes>      spareSorted = new ArrayList<>();

    private long                poses        = MemoryUtil.nmemAlloc((long) INITIAL_POSES * GpuCubes.POSE_BYTES);
    private int                 poseCapacity = INITIAL_POSES;
    private int                 poseCount;
    private long                refs         = MemoryUtil.nmemAlloc((long) INITIAL_REFS * GpuCubes.REF_BYTES);
    private int                 refCapacity  = INITIAL_REFS;
    private int                 refCount;
    private int                 longestRun;
    private long                epoch;
    private int                 appendedRefBase;
    private int                 appendedPoseBase;

    private @Nullable GpuBuffer      current;
    private @Nullable GpuBufferSlice poseSlice;
    private @Nullable GpuBufferSlice refSlice;
    private @Nullable GpuBuffer      sortedBuffer;
    private long                     half;
    private GpuBufferSlice.@Nullable MappedView copyView;
    private boolean             copyQueued;
    private boolean[]           hiddenQuads  = new boolean[0];

    public GpuCubeBatch(String label, boolean packsNormals, @Nullable GpuCubeBatch appended) {
        if (this.poses == MemoryUtil.NULL || this.refs == MemoryUtil.NULL)
            throw new OutOfMemoryError("Could not allocate GPU cube records for " + label);

        this.label    = label;
        this.normals  = packsNormals ? new int[FACES] : null;
        this.appended = appended;
        this.texels   = new GpuBufferRing("TxOptimizations GPU cubes of " + label, GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER | GpuBuffer.USAGE_MAP_WRITE);
        this.sorted   = new GpuBufferRing("TxOptimizations sorted GPU cubes of " + label, GpuBuffer.USAGE_INDEX | GpuBuffer.USAGE_VERTEX | GpuBuffer.USAGE_MAP_WRITE);
    }

    public int pose(PoseStack.Pose pose, int light, int overlay, int color) {
        if (this.poseCount == this.poseCapacity) {
            this.poseCapacity *= 2;
            this.poses         = reallocate(this.poses, (long) this.poseCapacity * GpuCubes.POSE_BYTES);
        }

        GpuCubes.writePose(this.poses + (long) this.poseCount * GpuCubes.POSE_BYTES, pose, light, overlay, color, this.normals);

        return this.poseCount ++;
    }

    public int addRef(int cube, int pose) {
        if (this.refCount == this.refCapacity) {
            this.refCapacity *= 2;
            this.refs         = reallocate(this.refs, (long) this.refCapacity * GpuCubes.REF_BYTES);
        }

        MemoryUtil.memPutLong(this.refs + (long) this.refCount * GpuCubes.REF_BYTES, shapeBits(cube) | poseBits(pose));

        return this.refCount ++;
    }

    public int addRefs(int[] shapes, int pose) {
        return this.addRefs(shapes, 0, shapes.length, pose);
    }

    public int addRefs(int[] shapes, int from, int to, int pose) {
        int first = this.refCount;
        int count = to - from;

        if (first + count > this.refCapacity) {
            this.refCapacity = Math.max(this.refCapacity * 2, first + count);
            this.refs        = reallocate(this.refs, (long) this.refCapacity * GpuCubes.REF_BYTES);
        }

        long at       = this.refs + (long) first * GpuCubes.REF_BYTES;
        long poseBits = poseBits(pose);

        for (int index = from; index < to; index ++) {
            MemoryUtil.memPutLong(at, shapeBits(shapes[index]) | poseBits);
            at += GpuCubes.REF_BYTES;
        }

        this.refCount = first + count;

        return first;
    }

    public int refCount() {
        return this.refCount;
    }

    public void noteRun(int indices) {
        this.longestRun = Math.max(this.longestRun, indices);
    }

    public void addSortedDraw(GpuCubeDraw draw) {
        this.sortedDraws.add(draw);
    }

    public SortedCubes growSorted(@Nullable SortedCubes current, int cubes) {
        int         capacity = Math.max(16, cubes * 2);
        SortedCubes spare    = this.spareSorted.isEmpty() ? null : this.spareSorted.removeLast();
        SortedCubes grown    = spare != null && spare.refs().length >= capacity ? spare : new SortedCubes(new int[capacity], new int[capacity * FACES], new byte[capacity]);

        if (current == null)
            return grown;

        System.arraycopy(current.refs(), 0, grown.refs(), 0, cubes);
        System.arraycopy(current.keys(), 0, grown.keys(), 0, cubes * FACES);
        System.arraycopy(current.hiddenFaces(), 0, grown.hiddenFaces(), 0, cubes);
        this.spareSorted.add(current);

        return grown;
    }

    public void upload(GpuDevice device) {
        GpuCubeBatch appended = this.appendedBatch();

        if (this.current != null || this.refCount + appended.refCount == 0)
            return;

        long poseBytes = (long) (this.poseCount + appended.poseCount) * GpuCubes.POSE_BYTES;
        long refBytes  = (long) (this.refCount + appended.refCount) * GpuCubes.REF_BYTES;

        this.current          = this.texels.acquire(device, 2L * Math.max(poseBytes, refBytes));
        this.half             = this.current.size() / 2L;
        this.poseSlice        = this.current.slice(this.half, this.half);
        this.refSlice         = this.current.slice(0L, this.half);
        this.appendedRefBase  = this.refCount;
        this.appendedPoseBase = this.poseCount;

        if (this.copyQueued) {
            try (GpuBufferSlice.MappedView view = this.current.slice(0L, this.half + poseBytes).map(false, true)) {
                this.copyInto(MemoryUtil.memAddress(view.data()));
            }
        } else {
            this.copyView = this.current.slice(0L, this.half + poseBytes).map(false, true);
        }

        GpuCubes.uploadStatic(device);
        GpuCubes.requestIndices(this.longestRun);

        if (!this.sortedDraws.isEmpty())
            this.uploadSorted(device);
    }

    public void queueCopies(VertexCopy copies) {
        if (this.copyView == null || this.copyQueued)
            return;

        GpuCubeBatch appended = this.appendedBatch();
        long         target   = MemoryUtil.memAddress(this.copyView.data());

        copies.add(this.refs, target, this.refCount * GpuCubes.REF_BYTES);
        copies.add(appended.refs, target + (long) this.refCount * GpuCubes.REF_BYTES, appended.refCount * GpuCubes.REF_BYTES);
        copies.add(this.poses, target + this.half, this.poseCount * GpuCubes.POSE_BYTES);
        copies.add(appended.poses, target + this.half + (long) this.poseCount * GpuCubes.POSE_BYTES, appended.poseCount * GpuCubes.POSE_BYTES);

        this.copyQueued = true;
    }

    public void copyUnqueued() {
        if (this.copyView == null || this.copyQueued)
            return;

        this.copyInto(MemoryUtil.memAddress(this.copyView.data()));
        this.copyView.close();
        this.copyView = null;
    }

    public void finishCopies() {
        if (!this.copyQueued)
            return;

        this.copyView.close();
        this.copyView   = null;
        this.copyQueued = false;
    }

    public int appendedRefBase() {
        return this.appendedRefBase;
    }

    public int appendedPoseBase() {
        return this.appendedPoseBase;
    }

    public void bind(RenderPass renderPass) {
        GpuBufferSlice poses = this.poseSlice;
        GpuBufferSlice refs  = this.refSlice;

        if (poses == null || refs == null)
            throw new IllegalStateException("GPU cubes of " + this.label + " are drawn before they were uploaded");

        TextureUniformBinding binding = (TextureUniformBinding) renderPass;

        binding.txoptimizations$setUniform(POSE_MATRIX, poses);
        binding.txoptimizations$setUniform(POSE_INFO, poses);
        binding.txoptimizations$setUniform(POSE_COORDS, poses);
        binding.txoptimizations$setUniform(POSE_COLOR, poses);
        binding.txoptimizations$setUniform(POSE_NORMAL, poses);
        binding.txoptimizations$setUniform(CUBE_REFS, refs);
    }

    public GpuBuffer sortedBuffer() {
        GpuBuffer buffer = this.sortedBuffer;

        if (buffer == null)
            throw new IllegalStateException("Sorted GPU cubes of " + this.label + " are drawn before they were uploaded");

        return buffer;
    }

    public long epoch() {
        return this.epoch;
    }

    public void reset() {
        this.epoch ++;
        this.poseCount    = 0;
        this.refCount     = 0;
        this.longestRun   = 0;
        this.current      = null;
        this.poseSlice    = null;
        this.refSlice     = null;
        this.sortedBuffer = null;

        for (GpuCubeDraw draw : this.sortedDraws)
            this.spareSorted.add(draw.txoptimizations$releaseSorted());

        this.sortedDraws.clear();
    }

    @Override
    public void close() {
        this.texels.close();
        this.sorted.close();
        MemoryUtil.nmemFree(this.poses);
        MemoryUtil.nmemFree(this.refs);
        this.poses = MemoryUtil.NULL;
        this.refs  = MemoryUtil.NULL;
    }

    private GpuCubeBatch appendedBatch() {
        GpuCubeBatch appended = this.appended;

        if (appended == null)
            throw new IllegalStateException("GPU cubes of " + this.label + " are uploaded without the batch appended to them");

        return appended;
    }

    private void copyInto(long target) {
        GpuCubeBatch appended  = this.appendedBatch();
        long         refBytes  = (long) this.refCount * GpuCubes.REF_BYTES;
        long         poseBytes = (long) this.poseCount * GpuCubes.POSE_BYTES;

        MemoryUtil.memCopy(this.refs, target, refBytes);
        MemoryUtil.memCopy(appended.refs, target + refBytes, (long) appended.refCount * GpuCubes.REF_BYTES);
        MemoryUtil.memCopy(this.poses, target + this.half, poseBytes);
        MemoryUtil.memCopy(appended.poses, target + this.half + poseBytes, (long) appended.poseCount * GpuCubes.POSE_BYTES);
    }

    private void uploadSorted(GpuDevice device) {
        long indexBytes  = 0L;
        long vertexBytes = 0L;

        for (GpuCubeDraw draw : this.sortedDraws) {
            draw.txoptimizations$finishSegments();

            int raw   = draw.txoptimizations$rawVertices();
            int quads = draw.txoptimizations$sortedCubes() * FACES + raw / 4;

            if (raw % 4 != 0)
                throw new IllegalStateException("A sorted draw with GPU cubes has " + raw + " vertices, not whole quads");

            indexBytes += (long) quads * QUAD_INDICES * Integer.BYTES;

            if (raw > 0)
                vertexBytes += ((long) draw.txoptimizations$sortedCubes() * GpuCubes.CUBE_VERTICES + raw) * STRIDE;
        }

        long vertexStart = (indexBytes + ALIGNMENT - 1L) / ALIGNMENT * ALIGNMENT;

        this.sortedBuffer = this.sorted.acquire(device, vertexStart + vertexBytes);

        try (GpuBufferSlice.MappedView view = this.sortedBuffer.slice(0L, vertexStart + vertexBytes).map(false, true)) {
            long base       = MemoryUtil.memAddress(view.data());
            int  firstIndex = 0;
            long vertexAt   = vertexStart;

            for (GpuCubeDraw draw : this.sortedDraws) {
                int raw   = draw.txoptimizations$rawVertices();
                int cubes = draw.txoptimizations$sortedCubes();
                int quads = cubes * FACES + raw / 4;
                int visible;

                if (raw == 0) {
                    SortedCubes sorted = draw.txoptimizations$sortedStore();

                    visible = writeCubeIndices(base + (long) firstIndex * Integer.BYTES, QuadSort.sort(sorted.keys(), quads), sorted.refs(), sorted.hiddenFaces());
                    draw.txoptimizations$setSortedDraw(false, firstIndex, visible * QUAD_INDICES, 0L, 0L);
                } else {
                    long bytes = ((long) cubes * GpuCubes.CUBE_VERTICES + raw) * STRIDE;

                    visible = this.expand(draw, base + vertexAt, base + (long) firstIndex * Integer.BYTES, quads);
                    draw.txoptimizations$setSortedDraw(true, firstIndex, visible * QUAD_INDICES, vertexAt, bytes);
                    vertexAt += bytes;
                }

                firstIndex += visible * QUAD_INDICES;
            }
        }
    }

    private int expand(GpuCubeDraw draw, long target, long indices, int quads) {
        if (this.hiddenQuads.length < quads)
            this.hiddenQuads = new boolean[Math.max(quads, this.hiddenQuads.length * 2)];

        boolean[] hiddenQuads = this.hiddenQuads;
        int[]     sortedRefs  = draw.txoptimizations$sortedStore().refs();
        byte[]    hiddenFaces = draw.txoptimizations$sortedStore().hiddenFaces();

        Arrays.fill(hiddenQuads, 0, quads, false);

        long vertices = MemoryUtil.nmemAlloc((long) quads * 4 * STRIDE);

        if (vertices == MemoryUtil.NULL)
            throw new OutOfMemoryError("Could not expand a sorted draw of " + quads + " quads");

        try {
            long at   = vertices;
            int  cube = 0;

            for (int segment = 0; segment < draw.txoptimizations$segments(); segment ++) {
                int start  = draw.txoptimizations$segmentStart(segment);
                int length = draw.txoptimizations$segmentLength(segment);

                int kind = draw.txoptimizations$segmentKind(segment);

                if (kind != GpuCubeDraw.RAW && kind != GpuCubeDraw.CUBES)
                    throw new IllegalStateException("A sorted draw holds GPU shapes of kind " + kind + ", which are only drawn unsorted");

                if (kind == GpuCubeDraw.RAW) {
                    copyRaw((StagedVertexBuffer.Draw) draw, start, length, at);
                    at += (long) length * STRIDE;
                    continue;
                }

                for (int ref = start; ref < start + length; ref ++) {
                    if (sortedRefs[cube] != ref)
                        throw new IllegalStateException("A sorted draw expanded GPU cube reference " + ref + " where its sorted cube " + cube + " is reference " + sortedRefs[cube]);

                    int firstQuad = (int) ((at - vertices) / STRIDE / 4);

                    for (int face = 0; face < FACES; face ++)
                        hiddenQuads[firstQuad + face] = (hiddenFaces[cube] >> face & 1) != 0;

                    this.putCube(at, ref);
                    at += (long) GpuCubes.CUBE_VERTICES * STRIDE;
                    cube ++;
                }
            }

            if (cube != draw.txoptimizations$sortedCubes())
                throw new IllegalStateException("A sorted draw expanded " + cube + " GPU cubes instead of " + draw.txoptimizations$sortedCubes());

            if (at != vertices + (long) quads * 4 * STRIDE)
                throw new IllegalStateException("A sorted draw expanded to " + (at - vertices) / STRIDE + " vertices instead of " + quads * 4);

            int[] keys = QuadSort.keys(quads);

            DistanceSorting.fillOriginKeys(vertices, STRIDE, quads, keys, 0);

            int visible = writeQuadIndices(indices, QuadSort.sort(keys, quads), hiddenQuads);

            MemoryUtil.memCopy(vertices, target, (long) quads * 4 * STRIDE);

            return visible;
        } finally {
            MemoryUtil.nmemFree(vertices);
        }
    }

    private void putCube(long target, int ref) {
        long refAt  = this.refs + (long) ref * GpuCubes.REF_BYTES;
        int  shape  = MemoryUtil.memGetInt(refAt);
        long poseAt = this.poses + (long) MemoryUtil.memGetInt(refAt + 4L) * GpuCubes.POSE_BYTES;

        MATRIX.setFromAddress(poseAt).assume(MemoryUtil.memGetInt(poseAt + 64L));
        GpuCubes.readNormals(poseAt, NORMALS);

        CubeVertices.putShape(target, MATRIX, GpuCubes.shapes(), shape * GpuCubes.shapeFloats(), MemoryUtil.memGetInt(poseAt + 76L), MemoryUtil.memGetLong(poseAt + 68L), NORMALS);
    }

    private static int writeCubeIndices(long pointer, int[] order, int[] refs, byte[] hiddenFaces) {
        int visible = 0;

        for (int quad : order) {
            int cube = quad / FACES;
            int face = quad - cube * FACES;

            if ((hiddenFaces[cube] >> face & 1) != 0)
                continue;

            putQuad(pointer + (long) visible * QUAD_INDICES * Integer.BYTES, refs[cube] * GpuCubes.CUBE_VERTICES + face * 4);
            visible ++;
        }

        return visible;
    }

    private static int writeQuadIndices(long pointer, int[] order, boolean[] hiddenQuads) {
        int visible = 0;

        for (int quad : order) {
            if (hiddenQuads[quad])
                continue;

            putQuad(pointer + (long) visible * QUAD_INDICES * Integer.BYTES, quad * 4);
            visible ++;
        }

        return visible;
    }

    private static void putQuad(long pointer, int first) {
        MemoryUtil.memPutInt(pointer, first);
        MemoryUtil.memPutInt(pointer + 4L, first + 1);
        MemoryUtil.memPutInt(pointer + 8L, first + 2);
        MemoryUtil.memPutInt(pointer + 12L, first + 2);
        MemoryUtil.memPutInt(pointer + 16L, first + 3);
        MemoryUtil.memPutInt(pointer + 20L, first);
    }

    private static void copyRaw(StagedVertexBuffer.Draw draw, int start, int length, long target) {
        long skip      = (long) start * STRIDE;
        long remaining = (long) length * STRIDE;

        for (ByteBufferBuilder.Result slice : ((StagedVertexBufferDrawAccessor) draw).txoptimizations$vertexBufferSlices()) {
            long size = slice.size();

            if (skip >= size) {
                skip -= size;
                continue;
            }

            ByteBufferResultAccessor  result  = (ByteBufferResultAccessor) slice;
            ByteBufferBuilderAccessor builder = (ByteBufferBuilderAccessor) result.txoptimizations$builder();

            if (!builder.txoptimizations$isValid(result.txoptimizations$generation()))
                throw new IllegalStateException("The vertices of a sorted draw were freed before it was expanded");

            long count = Math.min(size - skip, remaining);

            MemoryUtil.memCopy(builder.txoptimizations$pointer() + result.txoptimizations$offset() + skip, target, count);
            target    += count;
            remaining -= count;
            skip       = 0L;

            if (remaining == 0L)
                return;
        }

        throw new IllegalStateException("A sorted draw has " + remaining + " fewer vertex bytes than its segments");
    }

    private static long reallocate(long address, long bytes) {
        long moved = MemoryUtil.nmemRealloc(address, bytes);

        if (moved == MemoryUtil.NULL)
            throw new OutOfMemoryError("Could not grow GPU cube records to " + bytes + " bytes");

        return moved;
    }

    private static long shapeBits(int shape) {
        return VertexBytes.LITTLE_ENDIAN ? shape & 0xFFFFFFFFL : (long) shape << 32;
    }

    private static long poseBits(int pose) {
        return VertexBytes.LITTLE_ENDIAN ? (long) pose << 32 : pose & 0xFFFFFFFFL;
    }

    public record SortedCubes(int[] refs, int[] keys, byte[] hiddenFaces) {
    }
}
