package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.PoseStack;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

public final class SubmitArena {

    private static final int                INITIAL = 1 << 10;
    private static final PoseStack.Pose[][] POSES   = {new PoseStack.Pose[INITIAL], new PoseStack.Pose[INITIAL]};
    private static final int[]              USED    = new int[2];

    private static boolean                  active;
    private static int                      parity;
    private static PoseStack.@Nullable Pose last;

    private SubmitArena() {
    }

    public static void reset(int next) {
        if (active)
            throw new IllegalStateException("The submit arena of parity " + next + " was reset while features were being submitted");

        USED[next] = 0;
    }

    public static void begin() {
        if (active)
            throw new IllegalStateException("The submit arena was opened twice");

        active = true;
        parity = RenderStateBuffers.parity();
        last   = null;
    }

    public static void end() {
        active = false;
        last   = null;
    }

    public static boolean isOpen() {
        return RenderThreadStack.isMain() && active;
    }

    public static PoseStack.Pose pose(PoseStack.Pose source) {
        PoseStack.Pose previous = last;

        if (previous != null && PoseBits.same(previous, source))
            return previous;

        PoseStack.Pose[] row   = POSES[parity];
        int              index = USED[parity];

        if (index == row.length) {
            row           = Arrays.copyOf(row, index * 2);
            POSES[parity] = row;
        }

        USED[parity] = index + 1;

        PoseStack.Pose pose = row[index];

        if (pose == null) {
            pose       = source.copy();
            row[index] = pose;
        } else {
            pose.set(source);
        }

        last = pose;

        return pose;
    }
}
