package com.teslicek.txoptimizations;

import java.util.List;
import org.jspecify.annotations.Nullable;

public interface BatchSlot {

    @Nullable List<?> txoptimizations$batchFor(Object owner, long generation);

    void txoptimizations$setBatch(Object owner, long generation, List<?> batch);
}
