package com.teslicek.txoptimizations;

import net.minecraft.client.model.Model;
import org.jspecify.annotations.Nullable;

public interface ModelTwin {

    @Nullable Model<?> txoptimizations$twin();

    boolean txoptimizations$isCopy();

    void txoptimizations$setTwin(@Nullable Model<?> twin, boolean copy);
}
