package com.teslicek.txoptimizations;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.pipeline.PrimitiveTopology;
import java.util.Arrays;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;

public final class FacingCulling {

    public static final int GROUPS   = 11;
    public static final int RANGES   = GROUPS * 2;
    public static final int OCCUPIED = RANGES - 1;

    private static final int    NORTH             = 0;
    private static final int    NORTH_WEST        = 1;
    private static final int    WEST              = 2;
    private static final int    SOUTH_WEST        = 3;
    private static final int    UP                = 4;
    private static final int    SOUTH             = 5;
    private static final int    SOUTH_EAST        = 6;
    private static final int    EAST              = 7;
    private static final int    NORTH_EAST        = 8;
    private static final int    DOWN              = 9;
    private static final int    UNASSIGNED        = 10;
    private static final int    DIAGONALS         = 1 << NORTH_WEST | 1 << SOUTH_WEST | 1 << SOUTH_EAST | 1 << NORTH_EAST;
    private static final int    ALL_GROUPS        = (1 << GROUPS) - 1;
    private static final int    PLANES            = GROUPS;
    private static final int    VERTICES_PER_QUAD = TerrainFaces.CORNERS;
    private static final int    INDICES_PER_QUAD  = PrimitiveTopology.QUADS.indexCount(VERTICES_PER_QUAD);
    private static final int    QUAD_BITS         = 27;
    private static final int    QUAD_MASK         = (1 << QUAD_BITS) - 1;
    private static final int    GROUP_SHIFT       = QUAD_BITS + Integer.SIZE;
    private static final float  PLANE_STEPS       = 1024.0F;
    private static final double MARGIN            = 3.0;
    private static final double DIAGONAL_MARGIN   = MARGIN * Math.sqrt(2.0);
    private static final double OFF_AXIS          = 0.5 / 127.0;

    private static final int[] NORMAL_X = {0, -1, -1, -1, 0, 0, 1, 1, 1, 0};
    private static final int[] NORMAL_Y = {0, 0, 0, 0, 1, 0, 0, 0, 0, -1};
    private static final int[] NORMAL_Z = {-1, -1, 0, 1, 0, 1, 1, 0, -1, 0};

    private static double cameraX;
    private static double cameraY;
    private static double cameraZ;
    private static double eyeEast;
    private static double eyeUp;
    private static double eyeSouth;
    private static double eyeNorth;
    private static double eyeDown;
    private static double eyeWest;
    private static double eyeSouthEast;
    private static double eyeSouthWest;
    private static double eyeNorthEast;
    private static double eyeNorthWest;

    private FacingCulling() {
    }

    public static void groupFaces(TerrainFaces faces, int[] target, int offset) {
        int quads = faces.faces();

        if (quads > QUAD_MASK + 1)
            throw new IllegalStateException(quads + " faces do not fit the " + QUAD_BITS + " bit face numbers of the face direction order");

        long[]  order        = new long[quads];
        int[]   destinations = new int[quads];
        int[]   ranges       = new int[RANGES];
        float[] planes       = new float[GROUPS];
        float[] corners      = new float[VERTICES_PER_QUAD * 3];

        Arrays.fill(planes, Float.POSITIVE_INFINITY);

        for (int quad = 0; quad < quads; quad ++) {
            faces.corners(quad, corners);

            int group = classify(corners);
            int depth = 0;

            ranges[group] ++;

            if (group != UNASSIGNED) {
                float plane = signedPlane(corners, group);

                planes[group] = Math.min(planes[group], plane);
                depth         = Math.round(plane * PLANE_STEPS) ^ Integer.MAX_VALUE;
            }

            order[quad] = (long) group << GROUP_SHIFT | (depth & 0xFFFFFFFFL) << QUAD_BITS | quad;
        }

        int end      = 0;
        int occupied = 0;

        for (int group = 0; group < GROUPS; group ++) {
            if (ranges[group] != 0)
                occupied |= 1 << group;

            end                   += ranges[group];
            ranges[group]          = end;
            ranges[PLANES + group] = Float.floatToRawIntBits(planes[group]);
        }

        ranges[OCCUPIED] = occupied;

        Arrays.sort(order);

        for (int position = 0; position < quads; position ++)
            destinations[(int) (order[position] & QUAD_MASK)] = position;

        permute(faces.faceAddress(0), faces.faceSize(), destinations);
        System.arraycopy(ranges, 0, target, offset, RANGES);
    }

    public static void beginFrame(Vec3 camera) {
        RenderSystem.assertOnRenderThread();

        cameraX = camera.x;
        cameraY = camera.y;
        cameraZ = camera.z;
    }

    public static void prepareSection(int originX, int originY, int originZ) {
        double eyeX = cameraX - originX;
        double eyeY = cameraY - originY;
        double eyeZ = cameraZ - originZ;

        eyeEast  = eyeX + MARGIN;
        eyeUp    = eyeY + MARGIN;
        eyeSouth = eyeZ + MARGIN;
        eyeNorth = MARGIN - eyeZ;
        eyeDown  = MARGIN - eyeY;
        eyeWest  = MARGIN - eyeX;

        eyeSouthEast = DIAGONAL_MARGIN + eyeX + eyeZ;
        eyeSouthWest = DIAGONAL_MARGIN - eyeX + eyeZ;
        eyeNorthEast = DIAGONAL_MARGIN + eyeX - eyeZ;
        eyeNorthWest = DIAGONAL_MARGIN - eyeX - eyeZ;
    }

    public static int visibleGroups(int[] ranges, int offset) {
        int occupied = ranges[offset + OCCUPIED];
        int culled   = behind(ranges, offset, WEST, eyeWest) | behind(ranges, offset, DOWN, eyeDown) | behind(ranges, offset, NORTH, eyeNorth) | behind(ranges, offset, EAST, eyeEast) | behind(ranges, offset, UP, eyeUp) | behind(ranges, offset, SOUTH, eyeSouth);

        if ((occupied & DIAGONALS) != 0)
            culled |= behind(ranges, offset, SOUTH_EAST, eyeSouthEast) | behind(ranges, offset, SOUTH_WEST, eyeSouthWest) | behind(ranges, offset, NORTH_EAST, eyeNorthEast) | behind(ranges, offset, NORTH_WEST, eyeNorthWest);

        return occupied & ~culled;
    }

    public static void addDraws(SectionDrawList draws, int drawGroup, int[] ranges, int offset, int visibleGroups, int sectionInfo) {
        int kept = ALL_GROUPS & ~(ranges[offset + OCCUPIED] & ~visibleGroups);

        while (kept != 0) {
            int first = Integer.numberOfTrailingZeros(kept);
            int after = first + Integer.numberOfTrailingZeros(~(kept >>> first));
            int start = first == 0 ? 0 : ranges[offset + first - 1];
            int end   = ranges[offset + after - 1];

            if (end != start)
                draws.add(drawGroup, (end - start) * INDICES_PER_QUAD, start * INDICES_PER_QUAD, 0, sectionInfo);

            kept &= -1 << after;
        }
    }

    private static int behind(int[] ranges, int offset, int group, double signedEye) {
        return Float.intBitsToFloat(ranges[offset + PLANES + group]) >= signedEye ? 1 << group : 0;
    }

    private static int classify(float[] corners) {
        double ax     = corners[6] - corners[0];
        double ay     = corners[7] - corners[1];
        double az     = corners[8] - corners[2];
        double bx     = corners[9] - corners[3];
        double by     = corners[10] - corners[4];
        double bz     = corners[11] - corners[5];
        double nx     = ay * bz - az * by;
        double ny     = az * bx - ax * bz;
        double nz     = ax * by - ay * bx;
        double length = Math.sqrt(nx * nx + ny * ny + nz * nz);

        if (!(length > 0.0))
            return UNASSIGNED;

        double limit = OFF_AXIS * length;

        if (Math.abs(ny) < limit && Math.abs(nz) < limit)
            return nx > 0.0 ? EAST : WEST;

        if (Math.abs(nx) < limit && Math.abs(nz) < limit)
            return ny > 0.0 ? UP : DOWN;

        if (Math.abs(nx) < limit && Math.abs(ny) < limit)
            return nz > 0.0 ? SOUTH : NORTH;

        if (Math.abs(ny) < limit && Math.abs(Math.abs(nx) - Math.abs(nz)) < limit)
            return nx > 0.0 ? nz > 0.0 ? SOUTH_EAST : NORTH_EAST : nz > 0.0 ? SOUTH_WEST : NORTH_WEST;

        return UNASSIGNED;
    }

    private static float signedPlane(float[] corners, int group) {
        float plane = Float.POSITIVE_INFINITY;

        for (int vertex = 0; vertex < VERTICES_PER_QUAD; vertex ++)
            plane = Math.min(plane, corners[vertex * 3] * NORMAL_X[group] + corners[vertex * 3 + 1] * NORMAL_Y[group] + corners[vertex * 3 + 2] * NORMAL_Z[group]);

        return plane;
    }

    private static void permute(long base, int quadSize, int[] destinations) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long carried   = stack.nmalloc(quadSize);
            long displaced = stack.nmalloc(quadSize);

            for (int start = 0; start < destinations.length; start ++) {
                if (destinations[start] == start)
                    continue;

                MemoryUtil.memCopy(base + (long) start * quadSize, carried, quadSize);

                int current = start;

                do {
                    int  target  = destinations[current];
                    long address = base + (long) target * quadSize;

                    destinations[current] = current;

                    if (target != start)
                        MemoryUtil.memCopy(address, displaced, quadSize);

                    MemoryUtil.memCopy(carried, address, quadSize);

                    long swap = carried;

                    carried   = displaced;
                    displaced = swap;
                    current   = target;
                } while (current != start);
            }
        }
    }
}
