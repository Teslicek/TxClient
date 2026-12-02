package com.teslicek.txoptimizations;

import org.jspecify.annotations.Nullable;

public interface ReplayState {

    long txoptimizations$replayStamp();

    @Nullable Object txoptimizations$replayModel();

    int txoptimizations$replayEntry();

    void txoptimizations$setReplay(long stamp, Object model, int entry);
}
