package com.teslicek.txoptimizations;

import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import java.nio.ShortBuffer;
import java.util.Arrays;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.renderer.chunk.SectionRenderDispatcher;
import net.minecraft.core.SectionPos;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;

final class OcclusionWorker {

    static final int CELL = 4;

    private static final int   LEVELS      = 3;
    private static final int   LEVEL_SHIFT = 2;
    private static final int   MAX_SPAN    = 12;
    private static final int   BOX_CORNERS = 8;
    private static final float NEAR_PLANE  = 0.1F;
    private static final float SLACK       = 1.002F;

    private static final Thread        THREAD = Thread.ofPlatform().name("TxOptimizations Occlusion").daemon().start(OcclusionWorker::work);
    private static final OcclusionView VIEW   = new OcclusionView();
    private static final short[][]     DEPTHS = new short[LEVELS][0];

    private static volatile Result                result = new Result(0, 0, 0.0, 0.0, 0.0, -1.0, 0);
    private static volatile @Nullable ShortBuffer pending;
    private static volatile @Nullable Throwable   failure;

    private static ReferenceOpenHashSet<int[]>             hidden   = new ReferenceOpenHashSet<>();
    private static ReferenceOpenHashSet<int[]>             next     = new ReferenceOpenHashSet<>();
    private static SectionRenderDispatcher.RenderSection[] sections = new SectionRenderDispatcher.RenderSection[0];
    private static int[][]                                 records  = new int[0][];
    private static int                                     size;
    private static int                                     columns;
    private static int                                     rows;
    private static float                                   halfWidth;
    private static float                                   halfHeight;
    private static double                                  reach;

    private OcclusionWorker() {
    }

    static Result result() {
        return result;
    }

    static boolean isBusy() {
        Throwable thrown = failure;

        if (thrown != null)
            throw new IllegalStateException("The terrain occlusion test failed", thrown);

        return pending != null;
    }

    static boolean hasSeen(OcclusionView view) {
        return VIEW.shows(view);
    }

    static void prepare(OcclusionView view, double movement, SectionRenderDispatcher.RenderSection[] visible, int[][] visibleRecords, int count, int width, int height) {
        if (sections.length < count) {
            sections = new SectionRenderDispatcher.RenderSection[visible.length];
            records  = new int[visible.length][];
        }

        System.arraycopy(visible, 0, sections, 0, count);
        System.arraycopy(visibleRecords, 0, records, 0, count);
        VIEW.copy(view);

        size       = count;
        columns    = Math.ceilDiv(width, CELL);
        rows       = Math.ceilDiv(height, CELL);
        halfWidth  = width * 0.5F / CELL;
        halfHeight = height * 0.5F / CELL;
        reach      = movement;
    }

    static void start(ShortBuffer depth) {
        pending = depth;
        LockSupport.unpark(THREAD);
    }

    private static void work() {
        while (true) {
            ShortBuffer depth = pending;

            if (depth == null) {
                LockSupport.park(OcclusionWorker.class);
                continue;
            }

            try {
                readDepth(depth);
                test();
            } catch (Throwable thrown) {
                failure = thrown;

                return;
            }

            pending = null;
        }
    }

    private static void readDepth(ShortBuffer depth) {
        int width  = columns;
        int height = rows;

        if (DEPTHS[0].length != width * height)
            DEPTHS[0] = new short[width * height];

        depth.get(0, DEPTHS[0]);

        for (int level = 1; level < LEVELS; level ++) {
            int nextWidth  = Math.ceilDiv(width, 1 << LEVEL_SHIFT);
            int nextHeight = Math.ceilDiv(height, 1 << LEVEL_SHIFT);

            if (DEPTHS[level].length != nextWidth * nextHeight)
                DEPTHS[level] = new short[nextWidth * nextHeight];

            reduce(DEPTHS[level - 1], width, height, DEPTHS[level], nextWidth);

            width  = nextWidth;
            height = nextHeight;
        }
    }

    private static void reduce(short[] source, int width, int height, short[] reduced, int reducedWidth) {
        Arrays.fill(reduced, Short.MAX_VALUE);

        for (int y = 0; y < height; y ++) {
            int row = (y >> LEVEL_SHIFT) * reducedWidth;

            for (int x = 0; x < width; x ++) {
                int   cell  = row + (x >> LEVEL_SHIFT);
                short value = source[y * width + x];

                if (value < reduced[cell])
                    reduced[cell] = value;
            }
        }
    }

    private static void test() {
        Result  previous = result;
        int     number   = previous.number + 1;
        boolean changed  = false;

        for (int index = 0; index < size; index ++) {
            int[] record = records[index];

            if (record == null || DrawRecords.drawable(DrawRecords.flags(record)) == 0 || !isHidden(record, sections[index].getSectionNode()))
                continue;

            next.add(record);

            if (hidden.remove(record))
                continue;

            DrawRecords.setHidden(record, number);
            changed = true;
        }

        for (int[] record : hidden) {
            DrawRecords.setHidden(record, 0);
            changed = true;
        }

        hidden.clear();

        ReferenceOpenHashSet<int[]> empty = hidden;

        hidden = next;
        next   = empty;

        Arrays.fill(sections, 0, size, null);
        Arrays.fill(records, 0, size, null);

        result = new Result(number, changed ? number : previous.revision, VIEW.eyeX, VIEW.eyeY, VIEW.eyeZ, reach, VIEW.occluderChanges);
    }

    private static boolean isHidden(int[] record, long node) {
        Matrix4f clip  = VIEW.clip;
        int      lower = DrawRecords.lowerBounds(record);
        int      upper = DrawRecords.upperBounds(record);
        float    x     = (float) (SectionPos.sectionToBlockCoord(SectionPos.x(node)) - VIEW.cameraX);
        float    y     = (float) (SectionPos.sectionToBlockCoord(SectionPos.y(node)) - VIEW.cameraY);
        float    z     = (float) (SectionPos.sectionToBlockCoord(SectionPos.z(node)) - VIEW.cameraZ);
        float    minX  = x + DrawRecords.lowerBound(lower, 0);
        float    minY  = y + DrawRecords.lowerBound(lower, 1);
        float    minZ  = z + DrawRecords.lowerBound(lower, 2);
        float    maxX  = x + DrawRecords.upperBound(upper, 0);
        float    maxY  = y + DrawRecords.upperBound(upper, 1);
        float    maxZ  = z + DrawRecords.upperBound(upper, 2);

        float left    = Float.POSITIVE_INFINITY;
        float right   = Float.NEGATIVE_INFINITY;
        float bottom  = Float.POSITIVE_INFINITY;
        float top     = Float.NEGATIVE_INFINITY;
        float nearest = Float.POSITIVE_INFINITY;

        for (int corner = 0; corner < BOX_CORNERS; corner ++) {
            float cornerX  = (corner & 1) == 0 ? minX : maxX;
            float cornerY  = (corner & 2) == 0 ? minY : maxY;
            float cornerZ  = (corner & 4) == 0 ? minZ : maxZ;
            float distance = clip.m03() * cornerX + clip.m13() * cornerY + clip.m23() * cornerZ + clip.m33();

            if (distance <= NEAR_PLANE)
                return false;

            float screenX = (clip.m00() * cornerX + clip.m10() * cornerY + clip.m20() * cornerZ + clip.m30()) / distance;
            float screenY = (clip.m01() * cornerX + clip.m11() * cornerY + clip.m21() * cornerZ + clip.m31()) / distance;

            left    = Math.min(left, screenX);
            right   = Math.max(right, screenX);
            bottom  = Math.min(bottom, screenY);
            top     = Math.max(top, screenY);
            nearest = Math.min(nearest, distance);
        }

        if (left < -1.0F || right > 1.0F || bottom < -1.0F || top > 1.0F)
            return false;

        int firstX = Math.max((int) ((left + 1.0F) * halfWidth) - 1, 0);
        int firstY = Math.max((int) ((bottom + 1.0F) * halfHeight) - 1, 0);
        int lastX  = Math.min((int) ((right + 1.0F) * halfWidth) + 1, columns - 1);
        int lastY  = Math.min((int) ((top + 1.0F) * halfHeight) + 1, rows - 1);

        return isCovered(firstX, firstY, lastX, lastY, Float.floatToFloat16((VIEW.projection.m32() / nearest - VIEW.projection.m22()) * SLACK));
    }

    private static boolean isCovered(int firstX, int firstY, int lastX, int lastY, short limit) {
        int level = 0;
        int width = columns;
        int span  = Math.max(lastX - firstX, lastY - firstY);

        while (span > MAX_SPAN && level < LEVELS - 1) {
            level ++;
            span  >>= LEVEL_SHIFT;
            width   = Math.ceilDiv(width, 1 << LEVEL_SHIFT);
        }

        int     shift = level * LEVEL_SHIFT;
        short[] depth = DEPTHS[level];

        for (int y = firstY >> shift; y <= lastY >> shift; y ++) {
            int row = y * width;

            for (int x = firstX >> shift; x <= lastX >> shift; x ++) {
                if (depth[row + x] <= limit)
                    return false;
            }
        }

        return true;
    }

    record Result(int number, int revision, double eyeX, double eyeY, double eyeZ, double reach, int occluderChanges) {

        boolean covers(OcclusionView view) {
            double moveX = view.eyeX - this.eyeX;
            double moveY = view.eyeY - this.eyeY;
            double moveZ = view.eyeZ - this.eyeZ;

            return this.reach > 0.0 && moveX * moveX + moveY * moveY + moveZ * moveZ <= this.reach * this.reach;
        }
    }
}
