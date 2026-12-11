package com.teslicek.txoptimizations;

import java.util.concurrent.atomic.AtomicInteger;

public final class DrawRecords {

    public static final int NO_BUFFER     = -1;
    public static final int VERTEX_BUFFER = 0;
    public static final int FIRST_VERTEX  = 1;
    public static final int INDEX_COUNT   = 2;
    public static final int BAKED_START   = 3;
    public static final int FACING        = 4;
    public static final int INDEX_FORMAT  = 4;
    public static final int INDEX_BUFFER  = 5;
    public static final int FIRST_INDEX   = 6;

    private static final int FLAGS            = 0;
    private static final int VERSION          = 1;
    private static final int HIDDEN           = 2;
    private static final int LOWER_BOUNDS     = 3;
    private static final int UPPER_BOUNDS     = 4;
    private static final int HEADER           = 5;
    private static final int MAX_LAYERS       = 3;
    private static final int LAYER_MASK       = (1 << MAX_LAYERS) - 1;
    private static final int DRAWABLE_SHIFT   = MAX_LAYERS;
    private static final int OFFSET_SHIFT     = 8;
    private static final int OFFSET_BITS      = 8;
    private static final int OFFSET_MASK      = (1 << OFFSET_BITS) - 1;
    private static final int OPAQUE_SIZE      = FACING + FacingCulling.RANGES;
    private static final int TRANSLUCENT_SIZE = FIRST_INDEX + 1;
    private static final int CUSTOM_INDEX     = 1;
    private static final int INDEX_TYPE_SHIFT = 1;
    private static final int BOUND_BITS       = 8;
    private static final int BOUND_MASK       = (1 << BOUND_BITS) - 1;
    private static final int BOUND_SHIFT      = 12;
    private static final int BOUND_STEP       = 1 << BOUND_SHIFT;
    private static final int ALL_BOUNDS       = (1 << BOUND_BITS * 3) - 1;

    private static final AtomicInteger GENERATION     = new AtomicInteger();
    private static final AtomicInteger RECORD_CHANGES = new AtomicInteger();

    private DrawRecords() {
    }

    public static int[] create(int rendered, boolean[] translucent) {
        if (translucent.length > MAX_LAYERS || (rendered & ~LAYER_MASK) != 0 || rendered == 0)
            throw new IllegalStateException("A draw record holds up to " + MAX_LAYERS + " layers but got layers " + Integer.toBinaryString(rendered) + " of " + translucent.length);

        int size  = HEADER;
        int flags = rendered;

        for (int layer = 0; layer < translucent.length; layer ++) {
            if ((rendered & 1 << layer) == 0)
                continue;

            flags |= size << OFFSET_SHIFT + layer * OFFSET_BITS;
            size  += translucent[layer] ? TRANSLUCENT_SIZE : OPAQUE_SIZE;
        }

        if (size > OFFSET_MASK)
            throw new IllegalStateException("A draw record of " + size + " ints does not fit its offsets");

        int[] record = new int[size];

        record[FLAGS]        = flags;
        record[UPPER_BOUNDS] = ALL_BOUNDS;

        return record;
    }

    public static boolean occludes(int[] record) {
        for (int layer = 0; layer < SectionLayers.TRANSLUCENT.length; layer ++) {
            if (!SectionLayers.TRANSLUCENT[layer] && rendered(record[FLAGS], layer))
                return true;
        }

        return false;
    }

    public static boolean isHidden(int[] record, int number) {
        return Integer.compareUnsigned(record[HIDDEN] - 1, number) < 0;
    }

    public static void setHidden(int[] record, int number) {
        record[HIDDEN] = number;
    }

    public static void beginBounds(int[] record) {
        record[LOWER_BOUNDS] = ALL_BOUNDS;
        record[UPPER_BOUNDS] = 0;
    }

    public static void includeBounds(int[] record, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        int lower = record[LOWER_BOUNDS];
        int upper = record[UPPER_BOUNDS];

        record[LOWER_BOUNDS] = Math.min(bound(lower, 0), minX >> BOUND_SHIFT) | Math.min(bound(lower, 1), minY >> BOUND_SHIFT) << BOUND_BITS | Math.min(bound(lower, 2), minZ >> BOUND_SHIFT) << BOUND_BITS * 2;
        record[UPPER_BOUNDS] = Math.max(bound(upper, 0), lastStep(maxX)) | Math.max(bound(upper, 1), lastStep(maxY)) << BOUND_BITS | Math.max(bound(upper, 2), lastStep(maxZ)) << BOUND_BITS * 2;
    }

    public static int lowerBounds(int[] record) {
        return record[LOWER_BOUNDS];
    }

    public static int upperBounds(int[] record) {
        return record[UPPER_BOUNDS];
    }

    public static float lowerBound(int bounds, int axis) {
        return bound(bounds, axis) * 0.125F - 8.0F;
    }

    public static float upperBound(int bounds, int axis) {
        return bound(bounds, axis) * 0.125F - 7.875F;
    }

    private static int bound(int bounds, int axis) {
        return bounds >>> axis * BOUND_BITS & BOUND_MASK;
    }

    private static int lastStep(int position) {
        return Math.max((position + BOUND_STEP - 1 >> BOUND_SHIFT) - 1, 0);
    }

    public static int generation() {
        return GENERATION.get();
    }

    public static void changed() {
        GENERATION.incrementAndGet();
    }

    public static int recordChanges() {
        return RECORD_CHANGES.get();
    }

    public static void recordReplaced() {
        RECORD_CHANGES.incrementAndGet();
    }

    public static int version(int[] record) {
        return record[VERSION];
    }

    public static int flags(int[] record) {
        return record[FLAGS];
    }

    public static boolean rendered(int flags, int layer) {
        return (flags & 1 << layer) != 0;
    }

    public static int drawable(int flags) {
        return flags >>> DRAWABLE_SHIFT & LAYER_MASK;
    }

    public static int block(int flags, int layer) {
        return flags >>> OFFSET_SHIFT + layer * OFFSET_BITS & OFFSET_MASK;
    }

    public static boolean customIndex(int format) {
        return (format & CUSTOM_INDEX) != 0;
    }

    public static int indexType(int format) {
        return format >>> INDEX_TYPE_SHIFT;
    }

    public static int facing(int[] record, int layer) {
        return requireBlock(record, layer) + FACING;
    }

    public static void setDraw(int[] record, int layer, boolean translucent, int indexCount, boolean customIndex, int indexType) {
        int block = requireBlock(record, layer);

        record[block + VERTEX_BUFFER] = NO_BUFFER;
        record[block + INDEX_COUNT]   = indexCount;

        if (!translucent) {
            if (customIndex)
                throw new IllegalStateException("Opaque section geometry of layer " + layer + " has its own index buffer, but its facing groups index the shared quad buffer");

            return;
        }

        record[block + INDEX_FORMAT] = (customIndex ? CUSTOM_INDEX : 0) | indexType << INDEX_TYPE_SHIFT;
        record[block + INDEX_BUFFER] = NO_BUFFER;
    }

    public static void setDrawable(int[] record, int layer, int vertexBuffer, int firstVertex, int bakedStart, int indexBuffer, int firstIndex, boolean translucent) {
        int block = requireBlock(record, layer);

        record[block + VERTEX_BUFFER] = vertexBuffer;
        record[block + FIRST_VERTEX]  = firstVertex;
        record[block + BAKED_START]   = bakedStart;

        if (translucent) {
            record[block + INDEX_BUFFER] = indexBuffer;
            record[block + FIRST_INDEX]  = firstIndex;
        } else if (indexBuffer != NO_BUFFER) {
            throw new IllegalStateException("Opaque section geometry of layer " + layer + " cannot use index buffer " + indexBuffer);
        }

        record[FLAGS] |= 1 << DRAWABLE_SHIFT + layer;
        record[VERSION] ++;
        recordReplaced();
    }

    public static void clearDrawable(int[] record, int layer) {
        requireBlock(record, layer);

        record[FLAGS] &= ~(1 << DRAWABLE_SHIFT + layer);
        record[VERSION] ++;
        recordReplaced();
    }

    private static int requireBlock(int[] record, int layer) {
        if (!rendered(record[FLAGS], layer))
            throw new IllegalStateException("The draw record holds no layer " + layer);

        return block(record[FLAGS], layer);
    }
}
