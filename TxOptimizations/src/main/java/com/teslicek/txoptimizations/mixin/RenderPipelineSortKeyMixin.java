package com.teslicek.txoptimizations.mixin;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.teslicek.txoptimizations.PipelineSortKey;
import java.util.concurrent.atomic.AtomicInteger;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(RenderPipeline.class)
public abstract class RenderPipelineSortKeyMixin implements PipelineSortKey {

    @Unique
    private static final AtomicInteger NEXT_SORT_KEY = new AtomicInteger();

    @Unique
    private int txoptimizations$sortKey;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void txoptimizations$assignSortKey(CallbackInfo ci) {
        this.txoptimizations$sortKey = NEXT_SORT_KEY.getAndIncrement();
    }

    @Override
    public int txoptimizations$sortKey() {
        return this.txoptimizations$sortKey;
    }
}
