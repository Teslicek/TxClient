package com.teslicek.txoptimizations.mixin;

import com.teslicek.txoptimizations.BatchSlot;
import java.util.List;
import net.minecraft.client.renderer.rendertype.RenderType;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(RenderType.class)
public abstract class RenderTypeBatchSlotMixin implements BatchSlot {

    @Unique
    private volatile long txoptimizations$batchGeneration = WRITING;

    @Unique
    private volatile @Nullable List<?> txoptimizations$batch;

    @Override
    public @Nullable List<?> txoptimizations$batchFor(long generation) {
        if (this.txoptimizations$batchGeneration != generation)
            return null;

        List<?> batch = this.txoptimizations$batch;

        return this.txoptimizations$batchGeneration == generation ? batch : null;
    }

    @Override
    public void txoptimizations$setBatch(long generation, List<?> batch) {
        this.txoptimizations$batchGeneration = WRITING;
        this.txoptimizations$batch           = batch;
        this.txoptimizations$batchGeneration = generation;
    }
}
