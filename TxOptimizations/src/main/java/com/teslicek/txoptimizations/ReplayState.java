package com.teslicek.txoptimizations;

public interface ReplayState {

    int RENDER = 0;
    int SPLIT  = 1;

    long txoptimizations$replayStamp(int lane);

    int txoptimizations$replayEntry(int lane);

    void txoptimizations$setReplay(int lane, long stamp, int entry);

    void txoptimizations$countSubmit(long frame);

    int txoptimizations$submitCount();
}
