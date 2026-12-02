package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.PoseStack;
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

    public static final int         NONE   = -1;
    public static final ModelReplay RENDER = new ModelReplay(ReplayState.RENDER);
    public static final ModelReplay SPLIT  = new ModelReplay(ReplayState.SPLIT);

    private static long submitFrame;

    private final int                lane;
    private int[]                    entries = new int[INITIAL * FIELDS];
    private PoseStack.Pose[]         poses   = new PoseStack.Pose[INITIAL];
    private Object[]                 models  = new Object[INITIAL];
    private int                      entryCount;
    private int[][]                  shapes  = new int[INITIAL][];
    private int[]                    slots   = new int[INITIAL];
    private int                      used;
    private long                     stamp   = 1L;
    private @Nullable GpuCubeBatch   batch;
    private long                     batchEpoch;
    private int                      generation;
    private boolean                  recording;
    private boolean                  broken;
    private int                      start;
    private @Nullable ReplayState    state;
    private @Nullable Object         model;
    private PoseStack.@Nullable Pose pose;
    private int                      light;
    private int                      overlay;
    private int                      color;

    private ModelReplay(int lane) {
        this.lane = lane;
    }

    public int replay(Object model, Object state, PoseStack.Pose pose, GpuCubeBatch target, int generation, int light, int overlay, int color) {
        if (!(state instanceof ReplayState replayState) || replayState.txoptimizations$replayStamp(this.lane) != this.stamp)
            return NONE;

        int entry = replayState.txoptimizations$replayEntry(this.lane);

        while (entry >= 0 && this.models[entry] != model)
            entry = this.entries[entry * FIELDS + NEXT];

        if (entry < 0)
            return NONE;

        this.sync(target, generation);

        if (replayState.txoptimizations$replayStamp(this.lane) != this.stamp)
            return NONE;

        int at = entry * FIELDS;

        if (this.entries[at + LIGHT] != light || this.entries[at + OVERLAY] != overlay || this.entries[at + COLOR] != color || !PoseBits.same(this.poses[entry], pose))
            return NONE;

        int from = this.entries[at + START];
        int to   = from + this.entries[at + COUNT];
        int refs = 0;

        for (int index = from; index < to; index ++) {
            target.addRefs(this.shapes[index], this.slots[index]);
            refs += this.shapes[index].length;
        }

        return refs;
    }

    public static void beginSubmissions() {
        submitFrame ++;
    }

    public static void countSubmit(Object state) {
        if (state instanceof ReplayState replayState)
            replayState.txoptimizations$countSubmit(submitFrame);
    }

    public void begin(Object model, Object state, PoseStack.Pose pose, GpuCubeBatch target, int generation, int light, int overlay, int color) {
        if (this.recording)
            throw new IllegalStateException("A model replay is already being recorded");

        if (!(state instanceof ReplayState replayState) || replayState.txoptimizations$submitCount() < 2)
            return;

        this.sync(target, generation);

        this.recording = true;
        this.broken    = false;
        this.start     = this.used;
        this.state     = replayState;
        this.model     = model;
        this.pose      = pose;
        this.light     = light;
        this.overlay   = overlay;
        this.color     = color;
    }

    public boolean isRecording() {
        return this.recording;
    }

    public void record(int[] partShapes, int slot) {
        if (this.used == this.slots.length) {
            this.shapes = Arrays.copyOf(this.shapes, this.used * 2);
            this.slots  = Arrays.copyOf(this.slots, this.used * 2);
        }

        this.shapes[this.used] = partShapes;
        this.slots[this.used]  = slot;
        this.used ++;
    }

    public void breakRecording() {
        this.broken = true;
    }

    public void end() {
        if (!this.recording)
            return;

        ReplayState    recorded     = this.state;
        Object         owner        = this.model;
        PoseStack.Pose recordedPose = this.pose;

        this.recording = false;
        this.state     = null;
        this.model     = null;
        this.pose      = null;

        if (this.broken) {
            this.used = this.start;

            return;
        }

        if (this.entryCount == this.poses.length) {
            this.poses   = Arrays.copyOf(this.poses, this.entryCount * 2);
            this.models  = Arrays.copyOf(this.models, this.entryCount * 2);
            this.entries = Arrays.copyOf(this.entries, this.entryCount * 2 * FIELDS);
        }

        int at = this.entryCount * FIELDS;

        this.poses[this.entryCount]  = recordedPose;
        this.models[this.entryCount] = owner;
        this.entries[at + LIGHT]     = this.light;
        this.entries[at + OVERLAY]   = this.overlay;
        this.entries[at + COLOR]     = this.color;
        this.entries[at + START]     = this.start;
        this.entries[at + COUNT]     = this.used - this.start;
        this.entries[at + NEXT]      = recorded.txoptimizations$replayStamp(this.lane) == this.stamp ? recorded.txoptimizations$replayEntry(this.lane) : -1;

        recorded.txoptimizations$setReplay(this.lane, this.stamp, this.entryCount);
        this.entryCount ++;
    }

    private void sync(GpuCubeBatch target, int current) {
        if (target == this.batch && target.epoch() == this.batchEpoch && current == this.generation)
            return;

        if (this.recording)
            throw new IllegalStateException("The GPU cube batch changed while a model replay was being recorded");

        this.batch      = target;
        this.batchEpoch = target.epoch();
        this.generation = current;
        this.used       = 0;
        this.entryCount = 0;
        this.stamp ++;
    }
}
