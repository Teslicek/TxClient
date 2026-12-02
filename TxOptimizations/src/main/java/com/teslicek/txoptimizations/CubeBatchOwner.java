package com.teslicek.txoptimizations;

public interface CubeBatchOwner {

    GpuCubeBatch txoptimizations$cubes();

    GpuCubeBatch txoptimizations$splitCubes();
}
