package com.teslicek.txoptimizations;

import net.minecraft.core.SectionPos;

public final class OccluderChanges {

    private static final int    CAPACITY = 4096;
    private static final int    MASK     = CAPACITY - 1;
    private static final double CENTER   = 8.0;
    private static final long[] NODES    = new long[CAPACITY];

    private static volatile int count;

    private OccluderChanges() {
    }

    public static int count() {
        return count;
    }

    public static synchronized void add(long sectionNode) {
        NODES[count & MASK] = sectionNode;
        count ++;
    }

    static double nearestSquared(int since, double x, double y, double z) {
        int    end     = count;
        double nearest = Double.POSITIVE_INFINITY;

        if (end - since > CAPACITY / 2)
            return 0.0;

        for (int index = since; index != end; index ++) {
            long   node  = NODES[index & MASK];
            double awayX = SectionPos.sectionToBlockCoord(SectionPos.x(node)) + CENTER - x;
            double awayY = SectionPos.sectionToBlockCoord(SectionPos.y(node)) + CENTER - y;
            double awayZ = SectionPos.sectionToBlockCoord(SectionPos.z(node)) + CENTER - z;

            nearest = Math.min(nearest, awayX * awayX + awayY * awayY + awayZ * awayZ);
        }

        return nearest;
    }
}
