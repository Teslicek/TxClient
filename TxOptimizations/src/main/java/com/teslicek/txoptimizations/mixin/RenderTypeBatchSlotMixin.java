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
    private @Nullable Object txoptimizations$batchOwner;

    @Unique
    private long txoptimizations$batchGeneration;

    @Unique
    private @Nullable List<?> txoptimizations$batch;

    @Override
    public @Nullable List<?> txoptimizations$batchFor(Object owner, long generation) {
        return this.txoptimizations$batchOwner == owner && this.txoptimizations$batchGeneration == generation ? this.txoptimizations$batch : null;
    }

    @Override
    public void txoptimizations$setBatch(Object owner, long generation, List<?> batch) {
        this.txoptimizations$batchOwner      = owner;
        this.txoptimizations$batchGeneration = generation;
        this.txoptimizations$batch           = batch;
    }
}
