package com.teslicek.txoptimizations;

import java.util.List;
import org.jspecify.annotations.Nullable;

public interface BatchSlot {

    long WRITING = -1L;

    @Nullable List<?> txoptimizations$batchFor(long generation);

    void txoptimizations$setBatch(long generation, List<?> batch);
}
