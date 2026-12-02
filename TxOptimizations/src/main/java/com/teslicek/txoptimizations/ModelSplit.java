package com.teslicek.txoptimizations;

import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.StagedVertexBuffer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import org.jspecify.annotations.Nullable;

public final class ModelSplit {

    private static final int           MIN_SUBMITS    = 64;
    private static final int           INITIAL_MODELS = 64;
    private static final byte          IN_PLACE       = 0;
    private static final byte          OWN            = 1;
    private static final byte          HELPER         = 2;
    private static final long          SUBMIT_COST    = 8L;
    private static final long          COMPILE_FACTOR = 2L;
    private static final long          STITCH_COST    = 2L;
    private static final long          START_COST     = 1024L;
    private static final long          HELPER_PERCENT = 115L;
    private static final AtomicInteger PROGRESS       = new AtomicInteger();
    private static final Thread        WORKER         = Thread.ofPlatform().name("TxOptimizations Model Worker").daemon().priority(Thread.MAX_PRIORITY).start(ModelSplit::work);

    private static volatile boolean   posted;
    private static volatile boolean   busy;
    private static volatile boolean   parked;
    private static volatile Throwable failure;

    private static boolean splitting;
    private static long    group;
    private static long    total;
    private static int     ownership;
    private static int     generation;
    private static int     models;
    private static int     runSlot;
    private static int     helped;
    private static int     seen;

    private static StagedVertexBuffer.Draw[] draws        = new StagedVertexBuffer.Draw[MIN_SUBMITS];
    private static byte[]                    modes        = new byte[MIN_SUBMITS];
    private static int[]                     slots        = new int[MIN_SUBMITS];
    private static int[]                     positions    = new int[MIN_SUBMITS];
    private static int[]                     order        = new int[MIN_SUBMITS];
    private static int[]                     ownStarts    = new int[MIN_SUBMITS];
    private static int[]                     ownLengths   = new int[MIN_SUBMITS];
    private static int[]                     starts       = new int[MIN_SUBMITS];
    private static int[]                     lengths      = new int[MIN_SUBMITS];
    private static int[]                     parents      = new int[INITIAL_MODELS];
    private static int[]                     submitCounts = new int[INITIAL_MODELS];
    private static int[]                     fragments    = new int[INITIAL_MODELS];
    private static long[]                    loads        = new long[INITIAL_MODELS];
    private static long[]                    ranking      = new long[INITIAL_MODELS];
    private static boolean[]                 eligible     = new boolean[INITIAL_MODELS];
    private static boolean[]                 helping      = new boolean[INITIAL_MODELS];

    private static @Nullable List<ModelFeatureRenderer.Submit<?>> submits;
    private static @Nullable GpuCubeBatch                          ownBatch;
    private static @Nullable GpuCubeBatch                          helperBatch;

    private ModelSplit() {
    }

    public static boolean splits(int size) {
        return size >= MIN_SUBMITS && RenderWorker.isCurrent();
    }

    public static void begin(int size) {
        if (busy)
            throw new IllegalStateException("A model split began while " + WORKER.getName() + " still built the previous one");

        if (draws.length < size)
            growSubmits(Integer.highestOneBit(size - 1) << 1);

        total      = 0L;
        ownership  = SplitModel.OWNERSHIP.get();
        generation = GpuCubes.generation();
        models     = 0;
        runSlot    = -1;
        splitting  = false;
        group ++;
    }

    public static void classify(int index, ModelFeatureRenderer.Submit<?> submit, VertexConsumer builder) {
        GpuCubeDraw drawn = ((GpuCubeBuilder) builder).txoptimizations$cubeDraw();

        if (drawn == null)
            throw new IllegalStateException("A model submit got a vertex builder without a staged draw");

        StagedVertexBuffer.Draw draw       = (StagedVertexBuffer.Draw) drawn;
        ModelPart               root       = submit.model().root();
        int                     weight     = ((ModelPartTree) (Object) root).txoptimizations$splitWeight();
        boolean                 recordable = weight >= 0 && submit.sheetedDecalPose() == null && submit.uvMapping() == null && GpuCubes.modelDraw(builder) != null;
        long                    cost       = (recordable ? weight : Math.abs(weight) * COMPILE_FACTOR) + SUBMIT_COST;

        if (index == 0 || draws[index - 1] != draw)
            runSlot = -1;

        draws[index] = draw;
        modes[index] = IN_PLACE;
        slots[index] = -1;
        total       += cost;

        if (!(((ModelPartOwner) (Object) root).txoptimizations$owner() instanceof Model<?> owner))
            return;

        int slot = slot(owner);

        slots[index] = slot;
        loads[slot] += cost;
        submitCounts[slot] ++;

        if (!recordable)
            eligible[slot] = false;

        if (runSlot < 0)
            runSlot = slot;
        else
            union(slot, runSlot);
    }

    public static void start(StagedVertexBuffer staged, List<ModelFeatureRenderer.Submit<?>> list) {
        int size = list.size();

        for (int slot = 0; slot < models; slot ++) {
            int root = find(slot);

            fragments[slot] = 0;
            helping[slot]   = false;

            if (root == slot)
                continue;

            loads[root]        += loads[slot];
            submitCounts[root] += submitCounts[slot];
            eligible[root]     &= eligible[slot];
        }

        for (int index = 1; index < size; index ++) {
            if (draws[index] != draws[index - 1] || slots[index] < 0 == slots[index - 1] < 0)
                continue;

            fragments[parents[Math.max(slots[index], slots[index - 1])]] ++;
        }

        int  candidates = 0;
        long stitched   = 0L;

        for (int slot = 0; slot < models; slot ++) {
            if (parents[slot] != slot || !eligible[slot] || fragments[slot] != 0)
                continue;

            ranking[candidates ++] = loads[slot] << Integer.SIZE | slot;
            stitched              += submitCounts[slot];
        }

        Arrays.sort(ranking, 0, candidates);

        long helperLoad = 0L;
        long best       = total;

        for (int at = candidates - 1; at >= 0; at --) {
            int  slot = (int) ranking[at];
            long load = helperLoad + loads[slot];
            long cost = Math.max(total - load + STITCH_COST * stitched, load * HELPER_PERCENT / 100L + START_COST);

            if (cost >= best)
                continue;

            best          = cost;
            helperLoad    = load;
            helping[slot] = true;
        }

        if (helperLoad == 0L)
            return;

        int count = 0;

        for (int index = 0; index < size; index ++) {
            int slot = slots[index];

            if (slot < 0)
                continue;

            int root = parents[slot];

            if (helping[root]) {
                modes[index]     = HELPER;
                order[count]     = index;
                positions[index] = count;
                count ++;
                continue;
            }

            if (eligible[root] && fragments[root] == 0)
                modes[index] = OWN;
        }

        submits     = list;
        ownBatch    = ((CubeBatchOwner) staged).txoptimizations$cubes();
        helperBatch = ((CubeBatchOwner) staged).txoptimizations$splitCubes();
        helped      = count;
        seen        = 0;
        splitting   = true;

        PROGRESS.set(0);
        busy   = true;
        posted = true;

        if (parked)
            LockSupport.unpark(WORKER);
    }

    public static void recordOwn(List<ModelFeatureRenderer.Submit<?>> list) {
        if (!splitting)
            return;

        GpuCubeBatch batch = ownBatch;

        if (batch == null)
            throw new IllegalStateException("A model split records its own submits without a GPU cube batch");

        int size = list.size();
        int sum  = 0;

        for (int index = 0; index < size; index ++) {
            if (modes[index] != OWN)
                continue;

            sum += SubmitTouch.model(list, index);

            int start = batch.refCount();

            record(list.get(index), batch, ModelReplay.RENDER, generation);

            ownStarts[index]  = start;
            ownLengths[index] = batch.refCount() - start;
        }

        SubmitTouch.publish(sum);
    }

    public static StagedVertexBuffer.Draw draw(int index) {
        return draws[index];
    }

    public static boolean isRecorded(int index) {
        return splitting && modes[index] != IN_PLACE;
    }

    public static void stitch(int index, VertexConsumer builder) {
        GpuCubeDraw draw = (GpuCubeDraw) draws[index];

        if (modes[index] == OWN) {
            append(draw, GpuCubeDraw.CUBES, ownStarts[index], ownLengths[index], builder);

            return;
        }

        int position = positions[index];

        await(position);
        append(draw, GpuCubeDraw.SPLIT, starts[position], lengths[position], builder);
    }

    public static void finish(int size) {
        Arrays.fill(draws, 0, size, null);

        if (!splitting)
            return;

        while (busy) {
            WorkerTextureLoads.serve();
            Thread.onSpinWait();
        }

        splitting   = false;
        submits     = null;
        ownBatch    = null;
        helperBatch = null;

        Throwable thrown = failure;

        if (thrown == null)
            return;

        failure = null;

        throw new IllegalStateException("Building models on " + WORKER.getName() + " failed", thrown);
    }

    private static void append(GpuCubeDraw draw, int kind, int start, int length, VertexConsumer builder) {
        if (length > 0)
            draw.txoptimizations$addRefs(kind, start, length, GpuCubes.rawVertices(draw, builder));
    }

    private static void growSubmits(int capacity) {
        draws      = new StagedVertexBuffer.Draw[capacity];
        modes      = new byte[capacity];
        slots      = new int[capacity];
        positions  = new int[capacity];
        order      = new int[capacity];
        ownStarts  = new int[capacity];
        ownLengths = new int[capacity];
        starts     = new int[capacity];
        lengths    = new int[capacity];
    }

    private static void growModels(int capacity) {
        parents      = Arrays.copyOf(parents, capacity);
        submitCounts = Arrays.copyOf(submitCounts, capacity);
        fragments    = Arrays.copyOf(fragments, capacity);
        loads        = Arrays.copyOf(loads, capacity);
        ranking      = Arrays.copyOf(ranking, capacity);
        eligible     = Arrays.copyOf(eligible, capacity);
        helping      = Arrays.copyOf(helping, capacity);
    }

    private static int slot(Model<?> owner) {
        SplitModel split = (SplitModel) owner;

        if (split.txoptimizations$splitGroup() == group)
            return split.txoptimizations$splitSlot();

        if (models == parents.length)
            growModels(models * 2);

        int slot = models ++;

        parents[slot]      = slot;
        submitCounts[slot] = 0;
        loads[slot]        = 0L;
        eligible[slot]     = alone(owner);

        split.txoptimizations$setSplitSlot(group, slot);

        return slot;
    }

    private static boolean alone(Model<?> model) {
        SplitModel split = (SplitModel) model;

        if (split.txoptimizations$aloneVersion() == ownership)
            return split.txoptimizations$alone();

        boolean alone = !((ModelPartOwner) (Object) model.root()).txoptimizations$parented() && ownsAll(model);

        split.txoptimizations$setAlone(ownership, alone);

        return alone;
    }

    private static boolean ownsAll(Model<?> model) {
        for (ModelPart part : model.allParts()) {
            if (((ModelPartOwner) (Object) part).txoptimizations$owner() != model)
                return false;
        }

        return true;
    }

    private static int find(int slot) {
        int root = slot;

        while (parents[root] != root)
            root = parents[root];

        while (parents[slot] != root) {
            int next = parents[slot];

            parents[slot] = root;
            slot          = next;
        }

        return root;
    }

    private static void union(int first, int second) {
        int left  = find(first);
        int right = find(second);

        if (left < right)
            parents[right] = left;
        else
            parents[left] = right;
    }

    private static void await(int position) {
        if (position < seen)
            return;

        int progress = PROGRESS.getAcquire();

        while (progress <= position) {
            Throwable thrown = failure;

            if (thrown != null)
                throw new IllegalStateException("Building models on " + WORKER.getName() + " failed", thrown);

            WorkerTextureLoads.serve();
            Thread.onSpinWait();
            progress = PROGRESS.getAcquire();
        }

        seen = progress;
    }

    private static void work() {
        while (true) {
            if (!posted) {
                park();
                continue;
            }

            posted = false;

            try {
                run();
            } catch (Throwable thrown) {
                failure = thrown;
            } finally {
                busy = false;
            }
        }
    }

    private static void park() {
        parked = true;

        if (!posted)
            LockSupport.park(ModelSplit.class);

        parked = false;
    }

    private static void run() {
        List<ModelFeatureRenderer.Submit<?>> list  = submits;
        GpuCubeBatch                         batch = helperBatch;

        if (list == null || batch == null)
            throw new IllegalStateException(WORKER.getName() + " started without submits or a split GPU cube batch");

        int[] work  = order;
        int[] first = starts;
        int[] runs  = lengths;
        int   count = helped;
        int   frame = generation;

        for (int position = 0; position < count; position ++) {
            int start = batch.refCount();

            record(list.get(work[position]), batch, ModelReplay.SPLIT, frame);

            first[position] = start;
            runs[position]  = batch.refCount() - start;

            PROGRESS.setRelease(position + 1);
        }
    }

    private static <S> void record(ModelFeatureRenderer.Submit<S> submit, GpuCubeBatch batch, ModelReplay replay, int frame) {
        Model<? super S> model = submit.model();

        if (replay.replay(model, submit.state(), submit.pose(), batch, frame, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor()) != ModelReplay.NONE)
            return;

        replay.begin(model, submit.state(), submit.pose(), batch, frame, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());
        model.setupAnim(submit.state());
        ((ModelPartTree) (Object) model.root()).txoptimizations$renderInto(submit.pose(), batch, replay, frame, submit.lightCoords(), submit.overlayCoords(), submit.tintedColor());
        replay.end();
    }
}
