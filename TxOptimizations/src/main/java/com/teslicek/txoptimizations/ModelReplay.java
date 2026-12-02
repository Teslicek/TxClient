package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import org.jspecify.annotations.Nullable;

public final class ModelReplay {

    private static final int INITIAL = 1 << 12;
    private static final int FIELDS  = 6;
    private static final int LIGHT   = 0;
    private static final int OVERLAY = 1;
    private static final int COLOR   = 2;
    private static final int START   = 3;
    private static final int COUNT   = 4;
    private static final int NEXT    = 5;

    private static int[]                    entries = new int[INITIAL * FIELDS];
    private static PoseStack.Pose[]         poses   = new PoseStack.Pose[INITIAL];
    private static Object[]                 models  = new Object[INITIAL];
    private static int                      entryCount;
    private static int[][]                  shapes  = new int[INITIAL][];
    private static int[]                    slots   = new int[INITIAL];
    private static int                      used;
    private static long                     stamp   = 1L;
    private static @Nullable GpuCubeBatch   batch;
    private static long                     batchEpoch;
    private static int                      generation;
    private static boolean                  recording;
    private static boolean                  broken;
    private static int                      start;
    private static @Nullable ReplayState    state;
    private static @Nullable Object         model;
    private static PoseStack.@Nullable Pose pose;
    private static int                      light;
    private static int                      overlay;
    private static int                      color;
    private static long                     submitFrame;

    private ModelReplay() {
    }

    public static boolean replay(Object model, Object state, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        if (!(state instanceof ReplayState replayState) || replayState.txoptimizations$replayStamp() != stamp)
            return false;

        int entry = replayState.txoptimizations$replayEntry();

        while (entry >= 0 && models[entry] != model)
            entry = entries[entry * FIELDS + NEXT];

        if (entry < 0)
            return false;

        GpuCubeDraw draw = GpuCubes.modelDraw(buffer);

        if (draw == null)
            return false;

        GpuCubeBatch target = draw.txoptimizations$batch();

        sync(target);

        if (replayState.txoptimizations$replayStamp() != stamp)
            return false;

        int at = entry * FIELDS;

        if (entries[at + LIGHT] != light || entries[at + OVERLAY] != overlay || entries[at + COLOR] != color || !PoseBits.same(poses[entry], pose))
            return false;

        int count = entries[at + COUNT];

        if (count == 0)
            return true;

        int from  = entries[at + START];
        int raw   = GpuCubes.rawVertices(draw, buffer);
        int first = target.addRefs(shapes[from], slots[from]);
        int refs  = shapes[from].length;

        for (int index = from + 1; index < from + count; index ++) {
            target.addRefs(shapes[index], slots[index]);
            refs += shapes[index].length;
        }

        draw.txoptimizations$addRefs(GpuCubeDraw.CUBES, first, refs, raw);

        return true;
    }

    public static void beginSubmissions() {
        submitFrame ++;
    }

    public static void countSubmit(Object state) {
        if (state instanceof ReplayState replayState)
            replayState.txoptimizations$countSubmit(submitFrame);
    }

    public static void begin(Object model, Object state, PoseStack.Pose pose, VertexConsumer buffer, int light, int overlay, int color) {
        if (recording)
            throw new IllegalStateException("A model replay is already being recorded");

        if (!(state instanceof ReplayState replayState) || replayState.txoptimizations$submitCount() < 2)
            return;

        GpuCubeDraw draw = GpuCubes.modelDraw(buffer);

        if (draw == null)
            return;

        sync(draw.txoptimizations$batch());

        ModelReplay.recording = true;
        ModelReplay.broken    = false;
        ModelReplay.start     = used;
        ModelReplay.state     = replayState;
        ModelReplay.model     = model;
        ModelReplay.pose      = pose;
        ModelReplay.light     = light;
        ModelReplay.overlay   = overlay;
        ModelReplay.color     = color;
    }

    public static boolean isRecording() {
        return recording;
    }

    public static void record(int[] partShapes, int slot) {
        if (used == slots.length) {
            shapes = Arrays.copyOf(shapes, used * 2);
            slots  = Arrays.copyOf(slots, used * 2);
        }

        shapes[used] = partShapes;
        slots[used]  = slot;
        used ++;
    }

    public static void breakRecording() {
        broken = true;
    }

    public static void end() {
        if (!recording)
            return;

        ReplayState    recorded     = state;
        Object         owner        = model;
        PoseStack.Pose recordedPose = pose;

        recording = false;
        state     = null;
        model     = null;
        pose      = null;

        if (broken) {
            used = start;

            return;
        }

        if (entryCount == poses.length) {
            poses   = Arrays.copyOf(poses, entryCount * 2);
            models  = Arrays.copyOf(models, entryCount * 2);
            entries = Arrays.copyOf(entries, entryCount * 2 * FIELDS);
        }

        int at = entryCount * FIELDS;

        poses[entryCount]     = recordedPose;
        models[entryCount]    = owner;
        entries[at + LIGHT]   = light;
        entries[at + OVERLAY] = overlay;
        entries[at + COLOR]   = color;
        entries[at + START]   = start;
        entries[at + COUNT]   = used - start;
        entries[at + NEXT]    = recorded.txoptimizations$replayStamp() == stamp ? recorded.txoptimizations$replayEntry() : -1;

        recorded.txoptimizations$setReplay(stamp, entryCount);
        entryCount ++;
    }

    private static void sync(GpuCubeBatch target) {
        int current = GpuCubes.generation();

        if (target == batch && target.epoch() == batchEpoch && current == generation)
            return;

        if (recording)
            throw new IllegalStateException("The GPU cube batch changed while a model replay was being recorded");

        batch      = target;
        batchEpoch = target.epoch();
        generation = current;
        used       = 0;
        entryCount = 0;
        stamp ++;
    }
}
