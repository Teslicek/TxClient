package com.teslicek.txoptimizations;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.phys.shapes.ArrayVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;

public final class BlockStateCacheDedup {

    private static final Map<ShapeKey, ArrayVoxelShape> COLLISION_SHAPES = new ConcurrentHashMap<>();
    private static final Map<SturdyKey, boolean[]>      FACE_STURDY      = new ConcurrentHashMap<>();

    private BlockStateCacheDedup() {
    }

    public static void deduplicate(BlockBehaviour.BlockStateBase.Cache cache) {
        cache.faceSturdy = FACE_STURDY.computeIfAbsent(new SturdyKey(cache.faceSturdy), SturdyKey::faces);

        if (!(cache.collisionShape instanceof ArrayVoxelShape shape))
            return;

        ArrayVoxelShape kept = COLLISION_SHAPES.computeIfAbsent(new ShapeKey(shape), ShapeKey::shape);

        if (kept == shape)
            return;

        shape.xs             = kept.xs;
        shape.ys             = kept.ys;
        shape.zs             = kept.zs;
        shape.shape          = kept.shape;
        shape.faces          = kept.faces;
        cache.collisionShape = kept;
    }

    private static final class SturdyKey {

        private final boolean[] faces;
        private final int       hash;

        private SturdyKey(boolean[] faces) {
            this.faces = faces;
            this.hash  = Arrays.hashCode(faces);
        }

        private boolean[] faces() {
            return this.faces;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof SturdyKey that && Arrays.equals(this.faces, that.faces);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }
    }

    private static final class ShapeKey {

        private final ArrayVoxelShape shape;
        private final int             hash;

        private ShapeKey(ArrayVoxelShape shape) {
            this.shape = shape;
            this.hash  = shapeHash(shape);
        }

        private ArrayVoxelShape shape() {
            return this.shape;
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof ShapeKey that))
                return false;

            ArrayVoxelShape a = this.shape;
            ArrayVoxelShape b = that.shape;

            return a == b || a.xs.equals(b.xs) && a.ys.equals(b.ys) && a.zs.equals(b.zs) && sameOccupancy(a.shape, b.shape);
        }

        @Override
        public int hashCode() {
            return this.hash;
        }

        private static int shapeHash(ArrayVoxelShape shape) {
            int hash = shape.xs.hashCode();
            hash = 31 * hash + shape.ys.hashCode();
            hash = 31 * hash + shape.zs.hashCode();

            return 31 * hash + occupancyHash(shape.shape);
        }

        private static int occupancyHash(DiscreteVoxelShape shape) {
            int hash = shape.getXSize();
            hash = 31 * hash + shape.getYSize();
            hash = 31 * hash + shape.getZSize();

            for (int x = 0; x < shape.getXSize(); x ++)
                for (int y = 0; y < shape.getYSize(); y ++)
                    for (int z = 0; z < shape.getZSize(); z ++)
                        hash = 31 * hash + (shape.isFull(x, y, z) ? 1 : 0);

            return hash;
        }

        private static boolean sameOccupancy(DiscreteVoxelShape a, DiscreteVoxelShape b) {
            if (a.getXSize() != b.getXSize() || a.getYSize() != b.getYSize() || a.getZSize() != b.getZSize())
                return false;

            for (int x = 0; x < a.getXSize(); x ++)
                for (int y = 0; y < a.getYSize(); y ++)
                    for (int z = 0; z < a.getZSize(); z ++)
                        if (a.isFull(x, y, z) != b.isFull(x, y, z))
                            return false;

            return true;
        }
    }
}
