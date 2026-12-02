package com.teslicek.txoptimizations;

import java.util.concurrent.atomic.AtomicInteger;

public interface SplitModel {

    AtomicInteger OWNERSHIP = new AtomicInteger();

    long txoptimizations$splitGroup();

    int txoptimizations$splitSlot();

    void txoptimizations$setSplitSlot(long group, int slot);

    int txoptimizations$aloneVersion();

    boolean txoptimizations$alone();

    void txoptimizations$setAlone(int version, boolean alone);
}
