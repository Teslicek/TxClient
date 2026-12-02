package com.teslicek.txoptimizations;

public interface CutoutPipeline {

    int UNKNOWN  = 0;
    int DISCARDS = 1;
    int KEEPS    = 2;

    int txoptimizations$cutoutState();

    void txoptimizations$setCutoutState(int state);
}
