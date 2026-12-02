package com.teslicek.txoptimizations;

public interface ReplayState {

    long txoptimizations$replayStamp();

    int txoptimizations$replayEntry();

    void txoptimizations$setReplay(long stamp, int entry);

    void txoptimizations$countSubmit(long frame);

    int txoptimizations$submitCount();
}
